package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.VariableDeclarationContainer;

public class CallTree {
	private CallTreeNode root;
	//the calls in the tree, each call of an operation from another operation once, since the subtree of a call does not depend on the path reaching it,
	//and expanding it on every path enumerates all paths of the call graph, exponentially many when the added operations call each other (issue #606)
	//a call is identified by its location, since calls with the same text at different locations are different calls, i.e., getProjectName(artifact) called twice in downloadArtifact (buck 7e104c3e)
	private Set<List<Object>> calls = new HashSet<List<Object>>();
	//the operations called by each node, for which a call was checked without finding extracted code
	private Map<CallTreeNode, Set<UMLOperation>> operationsWithoutExtractedCode = new IdentityHashMap<CallTreeNode, Set<UMLOperation>>();
	
	public CallTree(CallTreeNode root) {
		this.root = root;
		this.calls.add(key(root));
	}

	private static List<Object> key(CallTreeNode node) {
		return List.of(node.getOriginalOperation(), node.getInvokedOperation(), node.getInvocation().getLocationInfo());
	}

	//adds the call under the parent, unless the tree contains it already
	public boolean addChild(CallTreeNode parent, CallTreeNode node) {
		if(calls.add(key(node))) {
			parent.addChild(node);
			return true;
		}
		return false;
	}
	
	public void addCallWithoutExtractedCode(CallTreeNode node) {
		operationsWithoutExtractedCode.computeIfAbsent(node.getParent(), caller -> new HashSet<UMLOperation>()).add(node.getInvokedOperation());
	}

	//another call of the same operation by the same caller has no extracted code, and the original operation is smaller than the copies of the code of all calls made by the caller,
	//i.e., the 3008 calls of insertTable1, insertTable2 and updateTable2 in populateTestTables (derby 76a3df4a)
	public boolean representedByCallWithoutExtractedCode(CallTreeNode node, VariableDeclarationContainer originalOperation) {
		Set<UMLOperation> operations = operationsWithoutExtractedCode.get(node.getParent());
		if(operations == null || !operations.contains(node.getInvokedOperation())) {
			return false;
		}
		int size = originalOperation.stringRepresentation().size();
		int sizeOfCopies = 0;
		for(CallTreeNode sibling : node.getParent().getChildren()) {
			sizeOfCopies += sibling.getInvokedOperation().stringRepresentation().size();
			if(sizeOfCopies >= size) {
				return true;
			}
		}
		return false;
	}

	public List<CallTreeNode> getNodesInBreadthFirstOrder() {
		List<CallTreeNode> nodes = new ArrayList<CallTreeNode>();
		List<CallTreeNode> queue = new LinkedList<CallTreeNode>();
		nodes.add(root);
		queue.add(root);
		while(!queue.isEmpty()) {
			CallTreeNode node = queue.remove(0);
			nodes.addAll(node.getChildren());
			queue.addAll(node.getChildren());
		}
		return nodes;
	}
	
	public boolean containsInPathToRootOrSibling(CallTreeNode parent, UMLOperation invokedOperation) {
		CallTreeNode currentParent = parent;
		while(currentParent != null) {
			if(currentParent.getInvokedOperation().equals(invokedOperation)) {
				return true;
			}
			for(CallTreeNode sibling : currentParent.getChildren()) {
				if(sibling.getInvokedOperation().equals(invokedOperation)) {
					//checked once for the siblings calling the same operation, since it goes through all calls of the original operation
					if(currentParent.getOriginalOperation().isRecursive()) {
						return true;
					}
					break;
				}
			}
			currentParent = currentParent.getParent();
		}
		return false;
	}
}
