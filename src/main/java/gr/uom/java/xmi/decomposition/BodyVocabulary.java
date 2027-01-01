package gr.uom.java.xmi.decomposition;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import gr.uom.java.xmi.UMLOperation;

//the names used in the body of an operation, i.e., called methods, variables, types, created objects and string literals, and its statements,
//to find whether two bodies have anything in common without mapping their statements
//the number literals are not included, as a common 0 or 1 does not relate two bodies
public class BodyVocabulary {
	private final Set<String> names = new HashSet<>();
	private final Set<String> statements = new HashSet<>();

	public BodyVocabulary(UMLOperation operation) {
		String thisDot = operation.getLANG().THIS_DOT;
		CompositeStatementObject body = operation.getBody().getCompositeStatement();
		for(AbstractCodeFragment leaf : body.getLeaves()) {
			statements.add(leaf.getString());
			addNames(leaf, thisDot);
		}
		for(CompositeStatementObject composite : body.getInnerNodes()) {
			addNames(composite, thisDot);
		}
	}

	private BodyVocabulary(AbstractCodeFragment fragment, String thisDot) {
		statements.add(fragment.getString());
		addNames(fragment, thisDot);
	}

	public static boolean haveNothingInCommon(AbstractCodeMapping mapping) {
		return new BodyVocabulary(mapping.getFragment1(), mapping.getOperation1().getLANG().THIS_DOT).hasNothingInCommonWith(
				new BodyVocabulary(mapping.getFragment2(), mapping.getOperation2().getLANG().THIS_DOT));
	}

	private void addNames(AbstractCodeFragment fragment, String thisDot) {
		for(AbstractCall call : fragment.getMethodInvocations()) {
			names.add(call.getName());
		}
		for(AbstractCall creation : fragment.getCreations()) {
			names.add(creation.getName());
		}
		for(LeafExpression variable : fragment.getVariables()) {
			String name = variable.getString();
			names.add(name.startsWith(thisDot) ? name.substring(thisDot.length()) : name);
		}
		for(VariableDeclaration declaration : fragment.getVariableDeclarations()) {
			names.add(declaration.getVariableName());
		}
		names.addAll(fragment.getTypes());
		for(LeafExpression literal : fragment.getStringLiterals()) {
			names.add(literal.getString());
		}
	}

	public boolean hasNothingInCommonWith(BodyVocabulary other) {
		return Collections.disjoint(names, other.names) && Collections.disjoint(statements, other.statements);
	}
}
