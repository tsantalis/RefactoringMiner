package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

//the pairs of call statements found without a match in a matching loop, by the kinds of the statements, which are the statements without the values of their literals,
//i.e., after st.executeUpdate("create table a(id int)") is compared with insertTable(it, 1), st.executeUpdate("create table b(id int)") is not compared with insertTable(it, 2),
//since the loop compares each statement of a function with each of the thousands of statements of another (derby 76a3df4a OrderByAndSortAvoidance.java)
class FailedCallComparisons {
	private static final char LITERAL = '\u0000';
	private final Map<AbstractCodeFragment, CallStatement> statements = new IdentityHashMap<>();
	private final Map<String, Set<String>> failedKinds = new HashMap<>();
	private final Map<String, String> parameterToArgumentMap;

	FailedCallComparisons(Map<String, String> parameterToArgumentMap) {
		this.parameterToArgumentMap = parameterToArgumentMap;
	}

	private record CallStatement(AbstractCall call, String kind, Set<String> literals) {}

	void add(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		CallStatement statement1 = callStatement(leaf1);
		CallStatement statement2 = callStatement(leaf2);
		if(statement1.kind() != null && statement2.kind() != null && nothingInCommon(statement1, statement2)) {
			failedKinds.computeIfAbsent(statement1.kind(), kind -> new HashSet<>()).add(statement2.kind());
		}
	}

	//a pair of the same kinds has no match, and the statements have no call, argument, or literal in common
	boolean contains(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		if(failedKinds.isEmpty()) {
			return false;
		}
		CallStatement statement1 = callStatement(leaf1);
		Set<String> kinds2 = failedKinds.get(statement1.kind());
		if(kinds2 == null) {
			return false;
		}
		CallStatement statement2 = callStatement(leaf2);
		return kinds2.contains(statement2.kind()) && nothingInCommon(statement1, statement2);
	}

	private static boolean nothingInCommon(CallStatement statement1, CallStatement statement2) {
		return Collections.disjoint(statement1.literals(), statement2.literals()) && statement1.call().differentExpressionNameAndArguments(statement2.call());
	}

	private CallStatement callStatement(AbstractCodeFragment leaf) {
		return statements.computeIfAbsent(leaf, this::createCallStatement);
	}

	private CallStatement createCallStatement(AbstractCodeFragment leaf) {
		AbstractCall call = leaf.invocationCoveringEntireFragment();
		//the statements within lambdas and anonymous classes are also compared with each other
		if(call == null || !leaf.getLambdas().isEmpty() || !leaf.getAnonymousClassDeclarations().isEmpty()) {
			return new CallStatement(call, null, Set.of());
		}
		List<LeafExpression> literals = new ArrayList<>(leaf.getStringLiterals());
		literals.addAll(leaf.getTextBlocks());
		literals.addAll(leaf.getCharLiterals());
		literals.addAll(leaf.getNumberLiterals());
		literals.sort(Comparator.comparingInt(literal -> literal.getLocationInfo().getStartOffset()));
		Set<String> values = new HashSet<>();
		for(LeafExpression literal : literals) {
			values.add(literal.getString());
		}
		//the literals passed to the parameters of an extracted operation, i.e., 16 and 700 for chunkSize and minimumSeek in isOrderedDisjoint(input, chunkSize, minimumSeek),
		//which is extracted from isOrderedDisjoint(input, 16, 700), but not from isOrderedDisjoint(input, 100, 800) (hadoop 87fb9777 TestVectoredReadUtils.java)
		for(LeafExpression variable : leaf.getVariables()) {
			String argument = parameterToArgumentMap.get(variable.getString());
			if(argument != null) {
				values.add(argument);
			}
		}
		return new CallStatement(call, kind(leaf.getString(), literals), values);
	}

	//the statement with a placeholder in the place of each literal, or null if a literal is not found
	private static String kind(String statement, List<LeafExpression> literals) {
		StringBuilder kind = new StringBuilder();
		int start = 0;
		for(LeafExpression literal : literals) {
			String value = literal.getString();
			int index = statement.indexOf(value, start);
			//the digits of a name are not a literal, i.e., 1 in table1
			while(index > 0 && Character.isJavaIdentifierPart(statement.charAt(index - 1))) {
				index = statement.indexOf(value, index + 1);
			}
			if(index == -1) {
				return null;
			}
			kind.append(statement, start, index).append(LITERAL);
			start = index + value.length();
		}
		return kind.append(statement, start, statement.length()).toString();
	}
}
