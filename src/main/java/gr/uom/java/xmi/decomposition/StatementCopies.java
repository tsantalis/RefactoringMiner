package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import gr.uom.java.xmi.VariableDeclarationContainer;

//the statements of a container grouped by their text, to find the copies of a statement or a block without searching the entire container each time
class StatementCopies {
	private final Map<String, List<AbstractCodeFragment>> leavesByText = new HashMap<>();
	private final Map<List<String>, List<CompositeStatementObject>> compositesByText = new HashMap<>();
	private final Map<CompositeStatementObject, List<AbstractCodeFragment>> leavesOfComposite = new IdentityHashMap<>();
	private final Map<CompositeStatementObject, List<CompositeStatementObject>> copiesOfComposite = new IdentityHashMap<>();

	StatementCopies(VariableDeclarationContainer container) {
		if(container.getBody() != null) {
			CompositeStatementObject body = container.getBody().getCompositeStatement();
			for(AbstractCodeFragment leaf : leavesOf(body)) {
				leavesByText.computeIfAbsent(leaf.getString(), key -> new ArrayList<>()).add(leaf);
			}
			for(CompositeStatementObject composite : body.getInnerNodes()) {
				compositesByText.computeIfAbsent(textOf(composite), key -> new ArrayList<>()).add(composite);
			}
		}
	}

	List<AbstractCodeFragment> leavesOf(CompositeStatementObject composite) {
		return leavesOfComposite.computeIfAbsent(composite, CompositeStatementObject::getLeaves);
	}

	List<AbstractCodeFragment> leavesWithText(String text) {
		return leavesByText.getOrDefault(text, List.of());
	}

	//the other composites having the same leaves
	List<CompositeStatementObject> copiesOf(CompositeStatementObject composite) {
		return copiesOfComposite.computeIfAbsent(composite, key -> compositesByText.getOrDefault(textOf(key), List.of()).stream().filter(copy -> copy != key).toList());
	}

	private List<String> textOf(CompositeStatementObject composite) {
		return leavesOf(composite).stream().map(AbstractCodeFragment::getString).toList();
	}
}
