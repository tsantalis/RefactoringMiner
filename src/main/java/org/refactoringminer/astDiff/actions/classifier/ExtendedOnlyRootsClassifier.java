package org.refactoringminer.astDiff.actions.classifier;

import com.github.gumtreediff.actions.model.*;
import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.actions.model.MoveIn;
import org.refactoringminer.astDiff.actions.model.MoveOut;
import org.refactoringminer.astDiff.actions.model.MultiMove;
import org.refactoringminer.astDiff.models.ASTDiff;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Partition only root (of a complete subtree) moved, inserted, updated or deleted nodes.
 * @author  Pourya Alikhani Fard pouryafard75@gmail.com
 */
public class ExtendedOnlyRootsClassifier extends ExtendedAbstractITreeClassifier {
	public ExtendedOnlyRootsClassifier(ASTDiff diff) {
		super(diff);
	}

	@Override
	public void classify() {
		ASTDiff astDiff = (ASTDiff)diff;
		Set<Tree> insertedDsts = new HashSet<>();
		for (Action a: diff.editScript)
			if (a instanceof Insert)
				insertedDsts.add(a.getNode());

		Set<Tree> deletedSrcs = new HashSet<>();
		for (Action a: diff.editScript)
			if (a instanceof Delete)
				deletedSrcs.add(a.getNode());

		for (Action a: diff.editScript) {
			if (a instanceof TreeDelete || a instanceof Delete || a instanceof Insert || a instanceof TreeInsert)
				continue;
			else if (a instanceof Update) {
				srcUpdTrees.add(a.getNode());
				dstUpdTrees.addAll(astDiff.getAllMappings().getDsts(a.getNode()));
			}
			else if (a instanceof Move) {
				srcMvTrees.add(a.getNode());
				dstMvTrees.addAll(astDiff.getAllMappings().getDsts(a.getNode()));
			}
            else if (a instanceof MultiMove)
            {
                srcMmTrees.computeIfAbsent(a.getNode(), k -> new ArrayList<>()).add(a);
                //the action of a multi-mapping belongs to its own destination, not to the other destinations of its source,
                //so a destination is marked updated only if its own mapping is
                dstMmTrees.computeIfAbsent(((MultiMove) a).getParent(), k -> new ArrayList<>()).add(a);
            }
            else if (a instanceof MoveIn)
            {
                Tree parent = ((MoveIn) a).getParent();
                dstMoveInTreeMap.computeIfAbsent(parent, k -> new ArrayList<>()).add(a);
            }
            else if (a instanceof MoveOut)
            {
                Tree node = a.getNode();
                srcMoveOutTreeMap.computeIfAbsent(node, k -> new ArrayList<>()).add(a);
            }
		}
		Set<Tree> movedDsts = new HashSet<>(dstMvTrees);
		movedDsts.addAll(dstMmTrees.keySet());
		movedDsts.addAll(dstMoveInTreeMap.keySet());
		Set<Tree> movedSrcs = new HashSet<>(srcMvTrees);
		movedSrcs.addAll(srcMmTrees.keySet());
		movedSrcs.addAll(srcMoveOutTreeMap.keySet());
		for (Action a: diff.editScript) {
			if (a instanceof TreeDelete)
				srcDelTrees.add(a.getNode());
			else if (a instanceof Delete) {
				Tree parent = a.getNode().getParent();
				boolean coveredByParent = deletedSrcs.containsAll(a.getNode().getDescendants()) && deletedSrcs.contains(parent) &&
						!holdsUnmovedMappedCode(parent, movedSrcs, true);
				if (!coveredByParent && !holdsUnmovedMappedCode(a.getNode(), movedSrcs, true))
					srcDelTrees.add(a.getNode());
			}
			else if (a instanceof Insert) {
				Tree parent = a.getNode().getParent();
				boolean coveredByParent = insertedDsts.containsAll(a.getNode().getDescendants()) && insertedDsts.contains(parent) &&
						!holdsUnmovedMappedCode(parent, movedDsts, false);
				if (!coveredByParent && !holdsUnmovedMappedCode(a.getNode(), movedDsts, false))
					dstAddTrees.add(a.getNode());
			}
			else if (a instanceof TreeInsert)
				dstAddTrees.add(a.getNode());
		}
	}

	//an inserted (deleted) node holding mapped code that is not moved, i.e., the added #ifdef CURL_HAVE_SHA256 wrapping the unmoved backends of curl ff18b2469c lib/sha256.c,
	//is not marked as a whole, since its range would cover that code, but its own inserted (deleted) parts are, i.e., its directives and its new #else branch
	private final Map<Tree, Boolean> holdsUnmovedMappedCode = new IdentityHashMap<>();

	private boolean holdsUnmovedMappedCode(Tree node, Set<Tree> moved, boolean src) {
		if (node == null)
			return false;
		Boolean known = holdsUnmovedMappedCode.get(node);
		if (known != null)
			return known;
		ASTDiff astDiff = (ASTDiff)diff;
		//post-order without recursion, since the trees of long expressions are deep
		ArrayDeque<Tree> stack = new ArrayDeque<>();
		ArrayDeque<Tree> order = new ArrayDeque<>();
		stack.push(node);
		while (!stack.isEmpty()) {
			Tree t = stack.pop();
			order.push(t);
			for (Tree child : t.getChildren())
				if (!holdsUnmovedMappedCode.containsKey(child))
					stack.push(child);
		}
		while (!order.isEmpty()) {
			Tree t = order.pop();
			boolean holds = false;
			for (Tree child : t.getChildren()) {
				if (moved.contains(child))
					continue;
				if ((src ? astDiff.getAllMappings().isSrcMapped(child) : astDiff.getAllMappings().isDstMapped(child)) || holdsUnmovedMappedCode.get(child)) {
					holds = true;
					break;
				}
			}
			holdsUnmovedMappedCode.put(t, holds);
		}
		return holdsUnmovedMappedCode.get(node);
	}
}
