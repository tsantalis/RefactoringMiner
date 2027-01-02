package gr.uom.java.xmi.decomposition;

import java.util.Comparator;
import gr.uom.java.xmi.decomposition.replacement.JsxElementReplacement;
import gr.uom.java.xmi.diff.JsxElementDiff;
import static gr.uom.java.xmi.decomposition.CodeBlockBetweenComments.generateCodeBlock;
import static gr.uom.java.xmi.decomposition.OperationInvocation.PRIMITIVE_WRAPPER_CLASS_MAP;
import static gr.uom.java.xmi.decomposition.StringBasedHeuristics.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.commons.lang3.tuple.Pair;
import org.apache.commons.lang3.StringUtils;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringMinerTimedOutException;
import org.refactoringminer.util.PathFileUtils;

import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.StreamOperation;
import gr.uom.java.xmi.LeafType;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.decomposition.AbstractCall.StatementCoverageType;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper.ReplacementInfo;
import gr.uom.java.xmi.decomposition.replacement.ClassInstanceCreationWithMethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.CompositeReplacement;
import gr.uom.java.xmi.decomposition.replacement.InitializerReplacement;
import gr.uom.java.xmi.decomposition.replacement.IntersectionReplacement;
import gr.uom.java.xmi.decomposition.replacement.MergeVariableReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationWithClassInstanceCreationReplacement;
import gr.uom.java.xmi.decomposition.replacement.ObjectCreationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.SplitVariableReplacement;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation.Direction;
import gr.uom.java.xmi.diff.ExtractOperationRefactoring;
import gr.uom.java.xmi.diff.ExtractVariableRefactoring;
import gr.uom.java.xmi.diff.InlineVariableRefactoring;
import gr.uom.java.xmi.diff.InvertConditionRefactoring;
import gr.uom.java.xmi.diff.ReplaceAnonymousWithLambdaRefactoring;
import gr.uom.java.xmi.diff.StringDistance;
import gr.uom.java.xmi.diff.TryWithResourcesRefactoring;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLAnonymousClassDiff;
import gr.uom.java.xmi.diff.UMLClassBaseDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;

public class ReplacementAlgorithm {
	private static final int MAXIMUM_NUMBER_OF_COMPARED_STRINGS = 100;

	private static String stringEndingWithDotVariable(Set<String> set, String variable) {
		for(String s : set) {
			if(s.endsWith("."+variable)) {
				String prefix = s.substring(0, s.indexOf("."+variable));
				if(set.contains(prefix)) {
					return s;
				}
			}
		}
		return null;
	}

	private static String argumentEndingWithDotVariable(AbstractCodeFragment statement, Set<String> variables, String variable) {
		for(LeafExpression argument : statement.getArguments()) {
			String s = argument.getString();
			if(s.endsWith("."+variable) && variables.contains(s.substring(0, s.length() - variable.length() - 1))) {
				return s;
			}
		}
		return null;
	}

	//the calls followed by the property (field) accesses of the statement, i.e., leakTrace.referencePath.last().originObject for leakTrace.referencePath.last()
	private static Set<String> invocationsWithPropertyAccess(Set<String> invocations, AbstractCodeFragment statement) {
		Set<String> result = new LinkedHashSet<>();
		String s = statement.getString();
		for(String invocation : invocations) {
			String extended = invocation;
			boolean found = true;
			while(found) {
				found = false;
				for(LeafExpression variable : statement.getVariables()) {
					String candidate = extended + "." + variable.getString();
					int index = s.indexOf(candidate);
					if(index != -1 && (index + candidate.length() == s.length() || !Character.isJavaIdentifierPart(s.charAt(index + candidate.length())))) {
						extended = candidate;
						found = true;
						break;
					}
				}
			}
			if(!extended.equals(invocation)) {
				result.add(extended);
			}
		}
		return result;
	}

	private static Pair<AbstractExpression, AbstractExpression> sameConditionInIfAndWhenEntry(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
				statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY)) {
			List<AbstractExpression> conditions1 = ((CompositeStatementObject)statement1).getExpressions();
			List<AbstractExpression> conditions2 = ((CompositeStatementObject)statement2).getExpressions().stream()
					.filter(e -> e.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY_CONDITION)).toList();
			//the Java bitwise operators are Kotlin infix functions, i.e., if((b & 0x40) == 0x40) -> b and 0x40 == 0x40 -> {...}
			if(conditions1.size() == 1 && conditions2.size() == 1 &&
					javaBitwiseOperatorsToKotlin(conditions1.get(0).getString(), conditions2.get(0).getString(), conditions1.get(0)).equals(conditions2.get(0).getString())) {
				return Pair.of(conditions1.get(0), conditions2.get(0));
			}
		}
		return null;
	}

	//the subject of a when is replaced with a subject variable and the entries keep their conditions, i.e., when (graphObject) { is GraphInstanceRecord -> ... } -> when (val objectRecord = graph.findObjectByObjectId(instanceId)) { is GraphInstanceRecord -> ... }
	private static boolean whenSubjectReplacedWithSubjectVariable(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		if(!statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_STATEMENT) ||
				!statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_STATEMENT)) {
			return false;
		}
		if(statement1.getVariableDeclarations().isEmpty() == statement2.getVariableDeclarations().isEmpty()) {
			return false;
		}
		//the same conditions, since a nested when with the subject variable may test a subset of the conditions, i.e., when (val record = graphObject.readRecord()) { is BooleanArrayDump -> ... }
		List<String> conditions1 = whenEntryConditions((CompositeStatementObject)statement1);
		List<String> conditions2 = whenEntryConditions((CompositeStatementObject)statement2);
		return !conditions1.isEmpty() && conditions1.size() == conditions2.size() && conditions1.containsAll(conditions2);
	}

	private static List<String> whenEntryConditions(CompositeStatementObject when) {
		List<String> conditions = new ArrayList<String>();
		for(AbstractStatement statement : when.getStatements()) {
			if(statement instanceof CompositeStatementObject entry && entry.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY)) {
				for(AbstractExpression expression : entry.getExpressions()) {
					if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY_CONDITION)) {
						conditions.add(expression.getString());
					}
				}
			}
		}
		return conditions;
	}

	//the statements of the Java switch case are nested under the block of the Kotlin when entry, i.e., switch(x) { case A: return null; } -> when(x) { A -> { return null } }
	private static boolean switchCaseStatementInWhenEntry(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		CompositeStatementObject parent2 = statement2.getParent();
		return statement1.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT) &&
				parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && parent2.getParent() != null &&
				parent2.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY);
	}

	private static boolean advancedAssertJTypeNarrowingConversion(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			Map<String, List<AbstractCall>> methodInvocationMap1, Map<String, List<AbstractCall>> methodInvocationMap2,
			AbstractCall invocationCoveringTheEntireStatement1, AbstractCall invocationCoveringTheEntireStatement2,
			VariableDeclarationContainer container1, VariableDeclarationContainer container2, ReplacementInfo replacementInfo) {
		if(invocationCoveringTheEntireStatement1 == null || invocationCoveringTheEntireStatement2 == null) {
			return false;
		}
		AbstractCall assertThatInvocation1 = singleArgumentInvocation(methodInvocationMap1, "assertThat");
		AbstractCall assertThatInvocation2 = singleArgumentInvocation(methodInvocationMap2, "assertThat");
		AbstractCall asInstanceOfInvocation2 = singleArgumentInvocation(methodInvocationMap2, "asInstanceOf");
		if(assertThatInvocation1 == null || assertThatInvocation2 == null || asInstanceOfInvocation2 == null ||
				assertThatInvocation2.arguments().size() != 1) {
			return false;
		}
		String assertThatArgument1 = assertThatInvocation1.arguments().get(0);
		String baseArgument2 = assertThatInvocation2.arguments().get(0);
		String asInstanceOfText = asInstanceOfInvocation2.actualString();
		if(matchCollapsedAssertJTypeCheck(statement1, statement2, invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2,
				assertThatArgument1, baseArgument2, asInstanceOfText, container1, container2, replacementInfo)) {
			return true;
		}
		return matchCollapsedAssertJCastAssertion(statement1, statement2, invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2,
				assertThatArgument1, baseArgument2, asInstanceOfText, container1, container2, replacementInfo);
	}

	//the variable initialized with the other call is inlined as the first call of a chain, i.e., List<String> altNames = getSubjectAltNames(certificate, ALT_DNS_NAME) and return getSubjectAltNames(certificate, ALT_DNS_NAME).any {...}
	//the call of a Rust statement, whose ignored value is checked by a condition in the other version,
	//i.e., out.insert(column, value); -> if let Some(previous) = out.insert(column.clone(), value) { … } (nushell 60c9ed74)
	private static AbstractCall callCheckedByLetCondition(AbstractCodeFragment condition, AbstractCodeFragment statement) {
		if(condition.getLANG().equals(Constants.RUST) && condition.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT_CONDITION) && condition.getString().startsWith(Constants.RUST_LET) &&
				statement.getLocationInfo().getCodeElementType().equals(CodeElementType.EXPRESSION_STATEMENT)) {
			return coveringCall(condition, initializer(condition));
		}
		return null;
	}

	private static AbstractCall inlinedVariableInitializer(AbstractCodeFragment statement, AbstractCall invocationCoveringTheEntireStatement, AbstractCall otherInvocationCoveringTheEntireStatement) {
		if(invocationCoveringTheEntireStatement != null && otherInvocationCoveringTheEntireStatement != null &&
				otherInvocationCoveringTheEntireStatement.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL) &&
				!invocationCoveringTheEntireStatement.getName().equals(otherInvocationCoveringTheEntireStatement.getName())) {
			AbstractCall firstCall = statement.firstCallOfChainCoveringEntireFragment(invocationCoveringTheEntireStatement);
			if(firstCall != null && firstCall.getName().equals(otherInvocationCoveringTheEntireStatement.getName())) {
				return firstCall;
			}
		}
		return invocationCoveringTheEntireStatement;
	}

	private static boolean matchCollapsedAssertJTypeCheck(AbstractCodeFragment statement1, AbstractCodeFragment statement2, AbstractCall invocationCoveringTheEntireStatement1,
			AbstractCall invocationCoveringTheEntireStatement2, String assertThatArgument1, String baseArgument2, String asInstanceOfText,
			VariableDeclarationContainer container1, VariableDeclarationContainer container2, ReplacementInfo replacementInfo) {
		if(!invocationCoveringTheEntireStatement1.getName().equals("isTrue")) {
			return false;
		}
		String assertThatArgument = assertThatArgument1;
		if(assertThatArgument == null) {
			return false;
		}
		AbstractCodeFragment typeCheckExpression = null;
		String typeCheckString = assertThatArgument;
		if(!typeCheckString.contains(" instanceof ")) {
			VariableDeclaration declaration = statement1.searchVariableDeclaration(assertThatArgument);
			if(declaration == null || declaration.getInitializer() == null) {
				return false;
			}
			typeCheckExpression = declaration.getInitializer();
			typeCheckString = typeCheckExpression.getString();
		}
		if(!matchesAssertJTypeNarrowing(typeCheckString, baseArgument2, asInstanceOfText)) {
			return false;
		}
		if(typeCheckExpression == null) {
			List<LeafExpression> matches = statement1.findExpression(typeCheckString);
			if(matches.size() == 1) {
				typeCheckExpression = matches.get(0);
			}
		}
		addAssertionConversionReplacement(replacementInfo, invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2);
		addAssertJTypeNarrowingSubExpressionMapping(replacementInfo, typeCheckExpression, asInstanceOfText, statement2,
				container1, container2);
		return true;
	}

	private static boolean matchCollapsedAssertJCastAssertion(AbstractCodeFragment statement1, AbstractCodeFragment statement2, AbstractCall invocationCoveringTheEntireStatement1,
			AbstractCall invocationCoveringTheEntireStatement2, String assertThatArgument1, String baseArgument2, String asInstanceOfText,
			VariableDeclarationContainer container1, VariableDeclarationContainer container2, ReplacementInfo replacementInfo) {
		if(!isCompatibleAssertJTypeNarrowingTerminal(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2)) {
			return false;
		}
		String assertThatArgument = assertThatArgument1;
		if(assertThatArgument == null || !matchesAssertJCastNarrowing(assertThatArgument, baseArgument2, asInstanceOfText)) {
			return false;
		}
		addAssertionConversionReplacement(replacementInfo, invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2);
		List<LeafExpression> castExpressions = statement1.findExpression(assertThatArgument);
		if(castExpressions.size() == 1) {
			addAssertJTypeNarrowingSubExpressionMapping(replacementInfo, castExpressions.get(0), asInstanceOfText,
					statement2, container1, container2);
		}
		AbstractCodeFragment typeCheckExpression = relatedAssertJTypeCheckExpression(statement1, container1, baseArgument2, asInstanceOfText);
		addAssertJTypeNarrowingSubExpressionMapping(replacementInfo, typeCheckExpression, asInstanceOfText,
				statement2, container1, container2);
		return true;
	}

	private static void addAssertionConversionReplacement(ReplacementInfo replacementInfo,
			AbstractCall invocationCoveringTheEntireStatement1, AbstractCall invocationCoveringTheEntireStatement2) {
		Replacement replacement = new MethodInvocationReplacement(
				invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
				invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
		replacementInfo.addReplacement(replacement);
	}

	private static void addAssertJTypeNarrowingSubExpressionMapping(ReplacementInfo replacementInfo, AbstractCodeFragment expression1,
			String asInstanceOfText, AbstractCodeFragment statement2,
			VariableDeclarationContainer container1, VariableDeclarationContainer container2) {
		if(expression1 == null) {
			return;
		}
		List<LeafExpression> typeNarrowingExpressions = statement2.findExpression(asInstanceOfText);
		if(typeNarrowingExpressions.size() == 1) {
			replacementInfo.addSubExpressionMapping(new LeafMapping(expression1, typeNarrowingExpressions.get(0), container1, container2));
		}
	}

	private static boolean isCompatibleAssertJTypeNarrowingTerminal(AbstractCall invocationCoveringTheEntireStatement1,
			AbstractCall invocationCoveringTheEntireStatement2) {
		if(invocationCoveringTheEntireStatement1.getName().equals(invocationCoveringTheEntireStatement2.getName())) {
			return invocationCoveringTheEntireStatement1.equalArguments(invocationCoveringTheEntireStatement2);
		}
		if(invocationCoveringTheEntireStatement1.getName().equals("isEqualTo") &&
				(invocationCoveringTheEntireStatement2.getName().equals("containsExactly") ||
						invocationCoveringTheEntireStatement2.getName().equals("containsOnly") ||
						invocationCoveringTheEntireStatement2.getName().equals("containsExactlyInAnyOrder"))) {
			return invocationCoveringTheEntireStatement1.equalArguments(invocationCoveringTheEntireStatement2);
		}
		return false;
	}

	//the size of hasSize is the value asserted for the size of the collection, i.e., numElements of assertEquals(numElements, map.size()) and assertThat(map).hasSize(numElements),
	//or 2 of assertThat(list.size(), is(2)) and assertThat(list).hasSize(2), but not i + 1 of assertEquals(i + 1, map.size()) and assertThat(map).hasSize(numElements) (flink 62f44e01)
	private static boolean assertsSize(AbstractCall assertion, AbstractCall hasSize) {
		if(hasSize.arguments().size() == 1) {
			String size = hasSize.arguments().get(0);
			for(String argument : assertion.arguments()) {
				if(argument.equals(size) || argument.endsWith("(" + size + ")")) {
					return true;
				}
			}
		}
		return false;
	}

	//the comparison operator asserted by a fluent assertion, i.e., " < " for assertThat(x).isLessThan(y)
	private static String comparisonOperatorOfAssertion(String name) {
		switch(name) {
			case "isLessThan": return " < ";
			case "isGreaterThan": return " > ";
			case "isLessThanOrEqualTo": return " <= ";
			case "isGreaterThanOrEqualTo": return " >= ";
			default: return null;
		}
	}

	//the expected and actual value of assertThat() with the corresponding arguments of assertEquals(), or an empty map when they assert different values,
	//i.e., expected -> expected and content -> mock.getBody() for assertThat("content", content, equalTo(expected)) and assertEquals("content", expected, mock.getBody()), where content is inlined
	private static Map<String, String> valuesOfEqualityAssertions(AbstractCall assertThat, AbstractCall assertEquals, Map<String, List<AbstractCall>> assertThatInvocationMap,
			AbstractCodeFragment assertThatStatement, AbstractCodeFragment assertEqualsStatement) {
		Map<String, String> values = new LinkedHashMap<>();
		int size = assertThat.arguments().size();
		if(assertThat.getName().equals("assertThat") && size >= 2 && (assertEquals.getName().equals("assertEquals") || assertEquals.getName().equals("assertArrayEquals"))) {
			String expected = valueOfEqualityMatcher(assertThat.arguments().get(size - 1), assertThatInvocationMap);
			String actual = assertThat.arguments().get(size - 2);
			if(expected != null) {
				int expectedIndex = indexOfValue(expected, assertThatStatement, assertEquals.arguments(), assertEqualsStatement);
				int actualIndex = indexOfValue(actual, assertThatStatement, assertEquals.arguments(), assertEqualsStatement);
				if(expectedIndex != -1 && actualIndex != -1 && expectedIndex != actualIndex) {
					values.put(expected, assertEquals.arguments().get(expectedIndex));
					values.put(actual, assertEquals.arguments().get(actualIndex));
				}
			}
		}
		return values;
	}

	//the value of a Hamcrest matcher, i.e., x for equalTo(x), Matchers.is(x) and is(equalTo(x)), or null for another matcher
	private static String valueOfEqualityMatcher(String matcher, Map<String, List<AbstractCall>> methodInvocationMap) {
		for(List<AbstractCall> invocations : methodInvocationMap.values()) {
			for(AbstractCall invocation : invocations) {
				if(invocation.actualString().equals(matcher) && invocation.arguments().size() == 1 && (invocation.getName().equals("equalTo") || invocation.getName().equals("is"))) {
					String argument = invocation.arguments().get(0);
					String value = invocation.getName().equals("is") ? valueOfEqualityMatcher(argument, methodInvocationMap) : null;
					return value != null ? value : argument;
				}
			}
		}
		return null;
	}

	//the index of the argument with the given value, which can be the initializer of a variable inlined in or extracted from the argument
	private static int indexOfValue(String value, AbstractCodeFragment statement, List<String> arguments, AbstractCodeFragment argumentStatement) {
		int index = arguments.indexOf(value);
		if(index != -1) {
			return index;
		}
		String initializer = initializerOfVariable(value, statement);
		for(int i=0; i<arguments.size(); i++) {
			if(arguments.get(i).equals(initializer) || value.equals(initializerOfVariable(arguments.get(i), argumentStatement))) {
				return i;
			}
		}
		return -1;
	}

	private static String initializerOfVariable(String variable, AbstractCodeFragment statement) {
		VariableDeclaration declaration = statement.searchVariableDeclaration(variable);
		return declaration != null && declaration.getInitializer() != null ? declaration.getInitializer().getString() : null;
	}

	private static AbstractCall singleArgumentInvocation(Map<String, List<AbstractCall>> methodInvocationMap, String name) {
		for(List<AbstractCall> invocations : methodInvocationMap.values()) {
			for(AbstractCall invocation : invocations) {
				if(invocation.getName().equals(name) && invocation.arguments().size() == 1) {
					return invocation;
				}
			}
		}
		return null;
	}

	private static boolean matchesAssertJTypeNarrowing(String typeCheckString, String baseArgument2, String asInstanceOfText) {
		if(typeCheckString == null || !typeCheckString.contains(" instanceof ")) {
			return false;
		}
		String before = typeCheckString.substring(0, typeCheckString.indexOf(" instanceof ")).trim();
		String after = typeCheckString.substring(typeCheckString.indexOf(" instanceof ") + " instanceof ".length()).trim();
		return before.equals(baseArgument2) && asInstanceOfText.contains(after + ".class");
	}

	private static boolean matchesAssertJCastNarrowing(String castExpression, String baseArgument2, String asInstanceOfText) {
		String castType = castType(castExpression);
		String strippedExpression = stripCast(castExpression);
		return castType != null && strippedExpression != null && strippedExpression.equals(baseArgument2) &&
				asInstanceOfText.contains(castType + ".class");
	}

	private static AbstractCodeFragment relatedAssertJTypeCheckExpression(AbstractCodeFragment statement1,
			VariableDeclarationContainer container1, String baseArgument2, String asInstanceOfText) {
		for(VariableDeclaration declaration : container1.getAllVariableDeclarations()) {
			if(declaration.getInitializer() != null &&
					matchesAssertJTypeNarrowing(declaration.getInitializer().getString(), baseArgument2, asInstanceOfText)) {
				return declaration.getInitializer();
			}
		}
		for(LeafExpression expression : statement1.getInstanceofExpressions()) {
			if(matchesAssertJTypeNarrowing(expression.getString(), baseArgument2, asInstanceOfText)) {
				return expression;
			}
		}
		return null;
	}

	private static String stripCast(String castExpression) {
		if(castExpression == null) {
			return null;
		}
		String trimmed = castExpression.trim();
		if(trimmed.startsWith("(")) {
			int closingParenthesis = trimmed.indexOf(')');
			if(closingParenthesis > 0 && closingParenthesis < trimmed.length() - 1) {
				return trimmed.substring(closingParenthesis + 1).trim();
			}
		}
		return trimmed;
	}

	private static String castType(String castExpression) {
		if(castExpression == null) {
			return null;
		}
		String trimmed = castExpression.trim();
		if(trimmed.startsWith("(")) {
			int closingParenthesis = trimmed.indexOf(')');
			if(closingParenthesis > 1) {
				return trimmed.substring(1, closingParenthesis).trim();
			}
		}
		return null;
	}

	private static final Pattern IN_SUB_CONDITION = Pattern.compile("(.+?) (!?in) (.+)");

	//the Java contains call replaced with the Kotlin in/!in operator, i.e., !c.contains(x) -> x !in c, c.contains(x) -> x in c
	//the Kotlin collection may be cast to accept null elements, i.e., c.contains(null) -> null !in (c as List<T?>)
	//the receiver and argument of the call are updated with the replacements already applied to s1, i.e., renamed variables and getters replaced with properties
	//the Kotlin collection may be a renamed variable, which is added to renames, i.e., protocols = new ArrayList<>(protocols); protocols.contains(x) -> val protocolsCopy = protocols.toMutableList(); x in protocolsCopy
	private static Replacement containsReplacedWithInOperator(String s1, String s2, AbstractCall call, AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			Set<Replacement> replacements, Set<Replacement> renames, Constants LANG1) {
		if(!call.getName().equals("contains") || call.arguments().size() != 1 || call.getExpression() == null)
			return null;
		String receiver = call.getExpression();
		String argument = call.arguments().get(0);
		for(Replacement r : replacements) {
			receiver = ReplacementUtil.performReplacement(receiver, r.getBefore(), r.getAfter());
			argument = ReplacementUtil.performReplacement(argument, r.getBefore(), r.getAfter());
		}
		String before = receiver + ".contains(" + argument + ")";
		if(!s1.contains(before))
			return null;
		boolean negated1 = s1.contains(LANG1.NOT + before);
		boolean plain1 = s1.replace(LANG1.NOT + before, "").contains(before);
		//the Kotlin in/!in checks of the same element are compared as whole infix expressions, so that x !in protocols is not found in x !in protocolsCopy
		for(LeafExpression infix2 : statement2.getInfixExpressions()) {
			Matcher m2 = IN_SUB_CONDITION.matcher(infix2.getString());
			if(!m2.matches() || !m2.group(1).equals(argument) || !s2.contains(infix2.getString()))
				continue;
			String variable2 = collectionVariable2(m2.group(3));
			boolean renamed = !variable2.equals(receiver);
			if(renamed && !(isVariable(receiver, statement1) && isVariable(variable2, statement2)))
				continue;
			if(renamed) {
				renames.add(new Replacement(receiver, variable2, ReplacementType.VARIABLE_NAME));
			}
			boolean notIn2 = m2.group(2).equals("!in");
			//the same condition, i.e., !c.contains(x) -> x !in c, c.contains(x) -> x in c,
			//otherwise the inverted condition, i.e., if (c.contains(x)) throw ... -> require(x !in c)
			boolean inverted = !(notIn2 ? negated1 : plain1);
			String before1 = notIn2 != inverted ? LANG1.NOT + before : before;
			return new Replacement(before1, infix2.getString(), inverted ? ReplacementType.INVERT_CONDITIONAL : ReplacementType.VARIABLE_NAME);
		}
		return null;
	}

	private static boolean isVariable(String name, AbstractCodeFragment statement) {
		for(LeafExpression variable : statement.getVariables()) {
			if(variable.getString().equals(name))
				return true;
		}
		return false;
	}

	//the Kotlin collection variable of an in/!in check, which may be cast to accept null elements, i.e., (c as List<T?>) -> c
	private static String collectionVariable2(String collection2) {
		if(collection2.startsWith("(") && collection2.endsWith(")"))
			collection2 = collection2.substring(1, collection2.length() - 1);
		if(collection2.contains(" as "))
			collection2 = collection2.substring(0, collection2.indexOf(" as "));
		return collection2;
	}

	//the fragment is only an attribute initialized with the call
	private static boolean attributeWithInitializer(AbstractCodeFragment statement, List<UMLAttribute> attributes, AbstractCall call) {
		if(statement.getVariables().size() == 1 && statement.getString().equals(statement.getVariables().get(0).getString())) {
			for(UMLAttribute attribute : attributes) {
				AbstractExpression initializer = attribute.getVariableDeclaration().getInitializer();
				if(attribute.getName().equals(statement.getString()) && initializer != null && initializer.getString().equals(call.actualString())) {
					return true;
				}
			}
		}
		return false;
	}

	private static Replacement callReplacedWithAttribute(AbstractCall call, String before, String after, Direction direction) {
		if(call instanceof ObjectCreation) {
			return new Replacement(before, after, ReplacementType.VARIABLE_REPLACED_WITH_CLASS_INSTANCE_CREATION);
		}
		return new VariableReplacementWithMethodInvocation(before, after, call, direction);
	}

	protected static Set<Replacement> findReplacementsWithExactMatching(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			Map<String, String> parameterToArgumentMap, ReplacementInfo replacementInfo, boolean equalNumberOfAssertions, UMLOperationBodyMapper operationBodyMapper, boolean isomorphic) throws RefactoringMinerTimedOutException {
		if(branchOfIfExpressionReplacingTernary(statement2, operationBodyMapper)) {
			return null;
		}
		if(returnedValueIsTailExpression(statement1, statement2, operationBodyMapper)) {
			return replacementInfo.getReplacements();
		}
		Set<Replacement> replacements = exactMatchingReplacements(statement1, statement2, parameterToArgumentMap, replacementInfo, equalNumberOfAssertions, operationBodyMapper, isomorphic);
		if(replacements != null && fieldOfAnotherObjectReplaced(statement1, replacements, operationBodyMapper)) {
			return null;
		}
		return replacements;
	}

	private static void replaceDestructuredVariablesWithMembers(AbstractCodeFragment statement1, AbstractCodeFragment statement2, ReplacementInfo replacementInfo, Set<String> variables1, Set<String> variables2) {
		for(CompositeStatementObject for1 = enclosingEnhancedFor(statement1); for1 != null; for1 = enclosingEnhancedFor(for1.getParent())) {
			for(CompositeStatementObject for2 = enclosingEnhancedFor(statement2); for2 != null; for2 = enclosingEnhancedFor(for2.getParent())) {
				if(destructuredIntoMembers(for1, for2)) {
					AbstractExpression destructuring = destructuringDeclaration(for1);
					String variable = for2.getVariableDeclarations().get(0).getVariableName();
					Set<String> destructuredVariables = variableNames(for1);
					if(statement1 == for1 && statement2 == for2) {
						replacementInfo.setArgumentizedString1(replacementInfo.getArgumentizedString1().replace(destructuring.getString(), variable));
						replacementInfo.addReplacement(new MergeVariableReplacement(destructuredVariables, variable));
						variables1.removeAll(destructuredVariables);
						variables2.remove(variable);
					}
					else if(statement1 != for1 && statement2 != for2) {
						for(String destructuredVariable : destructuredVariables) {
							Pattern variablePattern = variablePattern(destructuredVariable);
							if(variablePattern.matcher(replacementInfo.getArgumentizedString1()).find() && memberPattern(variable, destructuredVariable).matcher(statement2.getString()).find()) {
								String member = variable + "." + destructuredVariable;
								replacementInfo.setArgumentizedString1(variablePattern.matcher(replacementInfo.getArgumentizedString1()).replaceAll(Matcher.quoteReplacement(member)));
								replacementInfo.addReplacement(new Replacement(destructuredVariable, member, ReplacementType.VARIABLE_NAME));
								variables1.remove(destructuredVariable);
								variables2.remove(variable);
							}
						}
					}
					return;
				}
				if(destructuredIntoMembers(for2, for1)) {
					AbstractExpression destructuring = destructuringDeclaration(for2);
					String variable = for1.getVariableDeclarations().get(0).getVariableName();
					Set<String> destructuredVariables = variableNames(for2);
					if(statement1 == for1 && statement2 == for2) {
						replacementInfo.setArgumentizedString1(variablePattern(variable).matcher(replacementInfo.getArgumentizedString1()).replaceFirst(Matcher.quoteReplacement(destructuring.getString())));
						replacementInfo.addReplacement(new SplitVariableReplacement(variable, destructuredVariables));
						variables1.remove(variable);
						variables2.removeAll(destructuredVariables);
					}
					else if(statement1 != for1 && statement2 != for2) {
						for(String destructuredVariable : destructuredVariables) {
							Pattern memberPattern = memberPattern(variable, destructuredVariable);
							if(memberPattern.matcher(replacementInfo.getArgumentizedString1()).find() && variablePattern(destructuredVariable).matcher(statement2.getString()).find()) {
								String member = variable + "." + destructuredVariable;
								replacementInfo.setArgumentizedString1(memberPattern.matcher(replacementInfo.getArgumentizedString1()).replaceAll(Matcher.quoteReplacement(destructuredVariable)));
								replacementInfo.addReplacement(new Replacement(member, destructuredVariable, ReplacementType.VARIABLE_NAME));
								variables1.remove(variable);
								variables2.remove(destructuredVariable);
							}
						}
					}
					return;
				}
			}
		}
	}

	//the variable of a declaration replaced with the variables destructured from its initializer, or the reverse, before the other replacements, which are those of the initializers,
	//i.e., let value = clean(item, cfg.config); -> let (text, style) = clean(item, config);
	private static void replaceVariableWithDestructuredVariables(AbstractCodeFragment statement1, AbstractCodeFragment statement2, ReplacementInfo replacementInfo, Set<String> variables1, Set<String> variables2) {
		if(!(destructuresInitializer(statement1) && declaresVariableWithInitializer(statement2)) && !(declaresVariableWithInitializer(statement1) && destructuresInitializer(statement2))) {
			return;
		}
		int index1 = statement1.getString().indexOf(statement1.getLANG().ASSIGNMENT);
		int index2 = statement2.getString().indexOf(statement2.getLANG().ASSIGNMENT);
		if(index1 == -1 || index2 == -1) {
			return;
		}
		String declaration1 = statement1.getString().substring(0, index1);
		String declaration2 = statement2.getString().substring(0, index2);
		String argumentized1 = replacementInfo.getArgumentizedString1();
		if(argumentized1.startsWith(declaration1) && sameInitializerCall(statement1, statement2)) {
			String initializer1 = argumentized1.substring(index1);
			String initializer2 = statement2.getString().substring(index2);
			replacementInfo.setArgumentizedString1(declaration2 + initializer1);
			replacementInfo.addReplacement(new Replacement(declaration1, declaration2, ReplacementType.VARIABLE_DECLARATION));
			//a variable used in its own initializer, i.e., let value = wrap(value);, is still replaced there
			variables1.removeIf(variable -> variableNames(statement1).contains(variable) && !ReplacementUtil.contains(initializer1, variable));
			variables2.removeIf(variable -> variableNames(statement2).contains(variable) && !ReplacementUtil.contains(initializer2, variable));
		}
	}

	//the variables of a destructuring declaration have no initializer of their own, since the initializer is of the whole pattern
	private static boolean destructuresInitializer(AbstractCodeFragment statement) {
		List<VariableDeclaration> declarations = statement.getVariableDeclarations();
		return statement.getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT) &&
				declarations.size() > 1 && declarations.stream().allMatch(declaration -> declaration.getInitializer() == null);
	}

	private static boolean declaresVariableWithInitializer(AbstractCodeFragment statement) {
		List<VariableDeclaration> declarations = statement.getVariableDeclarations();
		return statement.getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT) &&
				declarations.size() == 1 && declarations.get(0).getInitializer() != null;
	}

	private static boolean sameInitializerCall(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		String initializer1 = initializer(statement1);
		String initializer2 = initializer(statement2);
		if(initializer1.equals(initializer2)) {
			return true;
		}
		AbstractCall call1 = coveringCall(statement1, initializer1);
		AbstractCall call2 = coveringCall(statement2, initializer2);
		return call1 != null && call2 != null && call1.getName().equals(call2.getName());
	}

	//clean(item) of let (text, style) = clean(item)?; and const { text, style } = await clean(item);
	private static String initializer(AbstractCodeFragment statement) {
		Constants LANG = statement.getLANG();
		String initializer = statement.getString().substring(statement.getString().indexOf(LANG.ASSIGNMENT) + LANG.ASSIGNMENT.length()).trim();
		initializer = StringUtils.removeEnd(initializer, LANG.STATEMENT_TERMINATION.trim());
		if(LANG.equals(Constants.RUST)) {
			initializer = StringUtils.removeEnd(StringUtils.removeEnd(initializer, Constants.RUST_TRY), Constants.RUST_AWAIT);
		}
		return StringUtils.removeStart(initializer, AbstractCodeFragment.AWAIT);
	}

	private static AbstractCall coveringCall(AbstractCodeFragment statement, String expression) {
		for(AbstractCall call : statement.getMethodInvocations()) {
			if(call.getString().equals(expression)) {
				return call;
			}
		}
		return null;
	}

	//the statement itself or its closest enclosing enhanced for loop
	private static CompositeStatementObject enclosingEnhancedFor(AbstractCodeFragment statement) {
		AbstractCodeFragment current = statement;
		while(current != null) {
			if(current instanceof CompositeStatementObject composite && composite.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
				return composite;
			}
			current = current.getParent();
		}
		return null;
	}

	private static AbstractExpression destructuringDeclaration(CompositeStatementObject enhancedFor) {
		for(AbstractExpression expression : enhancedFor.getExpressions()) {
			if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT_DESTRUCTURING_DECLARATION)) {
				return expression;
			}
		}
		return null;
	}

	private static Set<String> variableNames(AbstractCodeFragment statement) {
		Set<String> names = new LinkedHashSet<String>();
		for(VariableDeclaration declaration : statement.getVariableDeclarations()) {
			names.add(declaration.getVariableName());
		}
		return names;
	}

	//the loop with the destructuring declaration and the loop with a single variable, which has all destructured variables as its members in the body of its loop
	private static boolean destructuredIntoMembers(CompositeStatementObject destructuringFor, CompositeStatementObject variableFor) {
		if(destructuringDeclaration(destructuringFor) == null || destructuringFor.getVariableDeclarations().isEmpty() ||
				destructuringDeclaration(variableFor) != null || variableFor.getVariableDeclarations().size() != 1) {
			return false;
		}
		List<AbstractCodeFragment> body = new ArrayList<AbstractCodeFragment>(variableFor.getLeaves());
		body.addAll(variableFor.getInnerNodes());
		body.remove(variableFor);
		return allUsedAsMembers(variableNames(destructuringFor), variableFor.getVariableDeclarations().get(0).getVariableName(), body);
	}

	private static boolean allUsedAsMembers(Set<String> destructuredVariables, String variable, Collection<AbstractCodeFragment> fragments) {
		for(String destructuredVariable : destructuredVariables) {
			Pattern memberPattern = memberPattern(variable, destructuredVariable);
			if(fragments.stream().noneMatch(fragment -> memberPattern.matcher(fragment.getString()).find())) {
				return false;
			}
		}
		return true;
	}

	//a variable replaced with the variables destructured from its initializer, which were used as its members, or the reverse,
	//i.e., let envelope = read_frame(&mut stream)?; -> let (token, request) = read_envelope(&mut stream)?; with envelope.token -> token and envelope.request -> request
	private static Set<Replacement> variableReplacedWithDestructuredMembers(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		boolean split = destructuredFromInitializer(statement2, statement1);
		if(!split && !destructuredFromInitializer(statement1, statement2)) {
			return Set.of();
		}
		Set<Replacement> replacements = new LinkedHashSet<Replacement>();
		AbstractCodeFragment variableStatement = split ? statement1 : statement2;
		AbstractCodeFragment destructuringStatement = split ? statement2 : statement1;
		String initializer = variableStatement.getVariableDeclarations().get(0).getInitializer().getString();
		if(!isInitializedWith(destructuringStatement, initializer)) {
			MethodInvocationReplacement renamedCall = renamedCallOfInitializer(statement1, statement2, initializer, split);
			if(renamedCall == null) {
				return Set.of();
			}
			replacements.add(renamedCall);
		}
		String variable = variableStatement.getVariableDeclarations().get(0).getVariableName();
		Set<String> destructuredVariables = variableNames(destructuringStatement);
		replacements.add(split ? new SplitVariableReplacement(variable, destructuredVariables) : new MergeVariableReplacement(destructuredVariables, variable));
		return replacements;
	}

	private static boolean destructuredFromInitializer(AbstractCodeFragment destructuringStatement, AbstractCodeFragment variableStatement) {
		if(!destructuresInitializer(destructuringStatement) || !declaresVariableWithInitializer(variableStatement)) {
			return false;
		}
		VariableDeclaration variable = variableStatement.getVariableDeclarations().get(0);
		return allUsedAsMembers(variableNames(destructuringStatement), variable.getVariableName(), variable.getStatementsInScopeUsingVariable());
	}

	private static boolean isInitializedWith(AbstractCodeFragment destructuringStatement, String initializer) {
		Constants LANG = destructuringStatement.getLANG();
		String s = destructuringStatement.getString();
		return s.endsWith(LANG.ASSIGNMENT + initializer) || s.endsWith(LANG.ASSIGNMENT + initializer + LANG.STATEMENT_TERMINATION);
	}

	//the call with a different name and the same receiver and arguments, which makes the initializers the same
	private static MethodInvocationReplacement renamedCallOfInitializer(AbstractCodeFragment statement1, AbstractCodeFragment statement2, String initializer, boolean split) {
		for(AbstractCall call1 : statement1.getMethodInvocations()) {
			for(AbstractCall call2 : statement2.getMethodInvocations()) {
				if(!call1.arguments().isEmpty() && call1.identicalExpression(call2) && call1.equalArguments(call2)) {
					String renamed = split ? initializer.replace(call1.actualString(), call2.actualString()) : initializer.replace(call2.actualString(), call1.actualString());
					if(isInitializedWith(split ? statement2 : statement1, renamed)) {
						return new MethodInvocationReplacement(call1.getName(), call2.getName(), call1, call2, ReplacementType.METHOD_INVOCATION_NAME);
					}
				}
			}
		}
		return null;
	}

	//the variable, which is not a member of another variable or a qualified name, i.e., executable in executable.ok(), but not in candidate.executable.ok()
	private static Pattern variablePattern(String variable) {
		return Pattern.compile("(?<![\\w.>:])" + Pattern.quote(variable) + "(?!\\w)");
	}

	private static Pattern memberPattern(String variable, String member) {
		return Pattern.compile("(?<![\\w.>:])" + Pattern.quote(variable) + "(\\.|->)" + Pattern.quote(member) + "(?!\\w)");
	}

	private static Set<Replacement> exactMatchingReplacements(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			Map<String, String> parameterToArgumentMap, ReplacementInfo replacementInfo, boolean equalNumberOfAssertions, UMLOperationBodyMapper operationBodyMapper, boolean isomorphic) throws RefactoringMinerTimedOutException {
		Replacement valueReplacement = valueReplacedWithInitializer(statement1, statement2, operationBodyMapper);
		if(valueReplacement != null) {
			replacementInfo.addReplacement(valueReplacement);
			return replacementInfo.getReplacements();
		}
		Set<Replacement> destructuringReplacements = variableReplacedWithDestructuredMembers(statement1, statement2);
		if(!destructuringReplacements.isEmpty()) {
			replacementInfo.addReplacements(destructuringReplacements);
			return replacementInfo.getReplacements();
		}
		if(nothingInCommon(statement1, statement2, replacementInfo) || onlyChangedVariableInCommon(statement1, statement2, operationBodyMapper)) {
			return null;
		}
		if(conditionInCalledOperation(statement1, statement2, operationBodyMapper)) {
			return null;
		}
		return new ExactMatching(statement1, statement2, parameterToArgumentMap, replacementInfo, equalNumberOfAssertions, operationBodyMapper, isomorphic).match();
	}

	//the condition of the second statement is a variable initialized with the condition of the first statement, i.e., if(_xmlReader.getEventType() == XMLStreamReader.START_ELEMENT) ->
	//final boolean startElementNext = _xmlReader.getEventType() == XMLStreamReader.START_ELEMENT; if(startElementNext) (Defects4J JacksonXml 2 XmlTokenStream.java)
	protected static boolean conditionExtractedToVariable(AbstractCodeFragment statement1, AbstractCodeFragment statement2, VariableDeclarationContainer container2) {
		if(statement1 instanceof CompositeStatementObject composite1 && statement2 instanceof CompositeStatementObject composite2 &&
				composite1.getExpressions().size() == 1 && composite2.getExpressions().size() == 1) {
			String condition1 = composite1.getExpressions().get(0).getString();
			String condition2 = composite2.getExpressions().get(0).getString();
			for(VariableDeclaration declaration : container2.getVariableDeclarationsInScope(composite2.getLocationInfo())) {
				if(declaration.getVariableName().equals(condition2) && declaration.getInitializer() != null && declaration.getInitializer().getString().equals(condition1)) {
					return true;
				}
			}
		}
		return false;
	}

	//the state of exactMatchingReplacements for a pair of statements, split in methods small enough to be compiled by the JIT
	private static final class ExactMatching {
		private final AbstractCodeFragment statement1;
		private final AbstractCodeFragment statement2;
		private final Map<String, String> parameterToArgumentMap;
		private final ReplacementInfo replacementInfo;
		private final boolean equalNumberOfAssertions;
		private final UMLOperationBodyMapper operationBodyMapper;
		private final boolean isomorphic;
		private VariableDeclarationContainer container1;
		private VariableDeclarationContainer container2;
		private Constants LANG1;
		private Constants LANG2;
		private CodeBlockBetweenComments codeBlock1;
		private CodeBlockBetweenComments codeBlock2;
		private boolean betweenSameComments;
		private UMLOperationBodyMapper parentMapper;
		private Set<AbstractCodeMapping> mappings;
		private UMLAbstractClassDiff classDiff;
		private UMLModelDiff modelDiff;
		private List<String> parameterNameList1;
		private List<String> parameterNameList2;
		private List<VariableDeclaration> variableDeclarations1;
		private List<VariableDeclaration> variableDeclarations2;
		private VariableDeclaration variableDeclarationWithArrayInitializer1;
		private VariableDeclaration variableDeclarationWithArrayInitializer2;
		private Replacement checkMacro;
		private Replacement assignOrReturn;
		private AbstractCall invocationCoveringEntireFragment1;
		private AbstractCall invocationCoveringEntireFragment2;
		private AbstractCall invocationCoveringTheEntireStatement1;
		private AbstractCall invocationCoveringTheEntireStatement2;
		private AbstractCall assignmentInvocationCoveringTheEntireStatement1;
		private AbstractCall assignmentInvocationCoveringTheEntireStatement2;
		private AbstractCall temp1;
		private ObjectCreation creationCoveringTheEntireStatement1;
		private AbstractCall temp2;
		private ObjectCreation creationCoveringTheEntireStatement2;
		private AbstractCall assignmentCreationCoveringTheEntireStatement1;
		private AbstractCall assignmentCreationCoveringTheEntireStatement2;
		private Map<String, List<AbstractCall>> methodInvocationMap1;
		private Map<String, List<AbstractCall>> methodInvocationMap2;
		private List<AnonymousClassDeclarationObject> anonymousClassDeclarations1;
		private List<AnonymousClassDeclarationObject> anonymousClassDeclarations2;
		private List<LambdaExpressionObject> lambdas1;
		private List<LambdaExpressionObject> lambdas2;
		private Set<String> lambdaParameterNames1;
		private Set<String> lambdaParameterNames2;
		private Set<String> variables1;
		private Set<String> variables2;
		private Set<String> variableIntersection;
		private Set<String> variablesToBeRemovedFromTheIntersection;
		private Set<String> variablesBeforeArguments1;
		private Set<String> variablesBeforeArguments2;
		private Set<String> argumentsMatchedByArgumentization;
		private Set<String> methodInvocations1;
		private Set<String> methodInvocations2;
		private Map<String, List<AbstractCall>> creationMap1;
		private Map<String, List<AbstractCall>> creationMap2;
		private Set<String> creations1;
		private Set<String> creations2;
		private Set<String> arguments1;
		private Set<String> arguments2;
		private Map<String, String> map;
		private Set<Replacement> replacementsToBeRemoved;
		private Set<Replacement> replacementsToBeAdded;
		private boolean variableReturn2;
		private boolean returnMatch2;
		private boolean variableReturn1;
		private boolean returnMatch1;
		private Set<String> methodInvocationIntersection;
		private Set<String> methodInvocationsToBeRemovedFromTheIntersection;
		private Set<String> variablesAndMethodInvocations1;
		private Set<String> variablesAndMethodInvocations2;
		private Set<String> types1;
		private Set<String> types2;
		private Set<String> creationIntersection;
		private Set<String> stringLiterals1;
		private Set<String> stringLiterals2;
		private Set<String> charLiterals1;
		private Set<String> charLiterals2;
		private Set<String> typeLiterals1;
		private Set<String> typeLiterals2;
		private Set<String> numberLiterals1;
		private Set<String> numberLiterals2;
		private boolean skipRemoval;
		private Set<String> booleanLiterals1;
		private Set<String> booleanLiterals2;
		private Set<String> infixOperators1;
		private Set<String> infixOperators2;
		private Set<String> arrayAccesses1;
		private Set<String> arrayAccesses2;
		private Set<String> prefixExpressions1;
		private Set<String> prefixExpressions2;
		private Set<String> parenthesizedExpressions1;
		private Set<String> parenthesizedExpressions2;
		private Set<String> castExpressions1;
		private Set<String> castExpressions2;
		private Set<String> textBlocks1;
		private Set<String> textBlocks2;
		private Set<String> variablesToBeConsidered1;
		private Set<String> objectLiterals1;
		private Set<String> objectLiterals2;
		private String s1;
		private String s2;
		private int refactoringsBefore;
		private boolean isEqualWithReplacement;
		private int refactoringsAfter;
		private List<Refactoring> orderedRefactorings;
		private Set<Refactoring> newRefactorings;
		private Set<Replacement> replacements;
		private Pair<AbstractExpression, AbstractExpression> sameConditions;
		private boolean varArgsParameter;
		private List<Replacement> rightHandSideReplacements;
		private List<TernaryOperatorExpression> ternaryOperatorExpressions1;
		private List<TernaryOperatorExpression> ternaryOperatorExpressions2;
		private boolean variableReturnQualified1;
		private boolean variableReturnAsLastStatement1;
		private boolean variableReturnQualified2;
		private boolean variableReturnAsLastStatement2;
		private boolean numberLiteralReturn1;
		private boolean numberLiteralReturn2;
		private boolean singleReturnStatement;
		private boolean lastStatement;
		private boolean possibleExtract;

		private ExactMatching(AbstractCodeFragment statement1, AbstractCodeFragment statement2, Map<String, String> parameterToArgumentMap, ReplacementInfo replacementInfo, boolean equalNumberOfAssertions, UMLOperationBodyMapper operationBodyMapper, boolean isomorphic) {
			this.statement1 = statement1;
			this.statement2 = statement2;
			this.parameterToArgumentMap = parameterToArgumentMap;
			this.replacementInfo = replacementInfo;
			this.equalNumberOfAssertions = equalNumberOfAssertions;
			this.operationBodyMapper = operationBodyMapper;
			this.isomorphic = isomorphic;
		}

		//return c ? a : b; -> return v; where v is declared with the initializer b (or a), which the replacements turn into v,
		//i.e., the returned default value of the ternary operator is extracted to the variable that the new code returns
		private boolean returnedVariableInitializedWithTernaryComponent() {
			if(parentMapper != null) {
				return false;
			}
			if(!statement1.getString().startsWith(LANG1.RETURN_SPACE) || !statement2.getString().startsWith(LANG2.RETURN_SPACE)) {
				return false;
			}
			if(statement1.getTernaryOperatorExpressions().size() != 1 || statement2.getVariables().size() != 1) {
				return false;
			}
			TernaryOperatorExpression ternary = statement1.getTernaryOperatorExpressions().get(0);
			String variable = statement2.getVariables().get(0).getString();
			if(!statement1.getString().equals(LANG1.RETURN_SPACE + ternary.getString() + LANG1.STATEMENT_TERMINATION) ||
					!statement2.getString().equals(LANG2.RETURN_SPACE + variable + LANG2.STATEMENT_TERMINATION)) {
				return false;
			}
			VariableDeclaration declaration = container2.getVariableDeclaration(variable);
			if(declaration == null || declaration.getInitializer() == null) {
				return false;
			}
			String initializer = declaration.getInitializer().getString();
			if(!ternary.getElseExpression().getString().equals(initializer) && !ternary.getThenExpression().getString().equals(initializer)) {
				return false;
			}
			for(Replacement r : replacementInfo.getReplacements()) {
				if(r.getBefore().equals(initializer) && r.getAfter().equals(variable)) {
					return true;
				}
			}
			return false;
		}

		private Set<Replacement> match() throws RefactoringMinerTimedOutException {
			container1 = operationBodyMapper.getContainer1();
			container2 = operationBodyMapper.getContainer2();
			LANG1 = operationBodyMapper.LANG1;
			LANG2 = operationBodyMapper.LANG2;
			codeBlock1 = container1.hasTestAnnotation() ? generateCodeBlock(statement1, container1) : null;
			codeBlock2 = container2.hasTestAnnotation() ? generateCodeBlock(statement2, container2) : null;
			betweenSameComments = codeBlock1 != null && codeBlock2 != null && (codeBlock1.compatible(codeBlock2) || codeBlock1.compatibleWithAfterEnd(codeBlock2));
			parentMapper = operationBodyMapper.getParentMapper();
			mappings = operationBodyMapper.getMappings();
			classDiff = operationBodyMapper.getClassDiff();
			modelDiff = operationBodyMapper.getModelDiff();
			parameterNameList1 = operationBodyMapper.getParameterNameList1();
			parameterNameList2 = operationBodyMapper.getParameterNameList2();
			variableDeclarations1 = new ArrayList<VariableDeclaration>(statement1.getVariableDeclarations());
			variableDeclarations2 = new ArrayList<VariableDeclaration>(statement2.getVariableDeclarations());
			variableDeclarationWithArrayInitializer1 = declarationWithArrayInitializer(variableDeclarations1);
			variableDeclarationWithArrayInitializer2 = declarationWithArrayInitializer(variableDeclarations2);
			if(parentMapper != null && variableDeclarations1.size() > 0) {
				for(Refactoring r : parentMapper.getRefactoringsAfterPostProcessing()) {
					if(r instanceof InlineVariableRefactoring) {
						InlineVariableRefactoring inline = (InlineVariableRefactoring)r;
						if(!inline.isInsideExtractedOrInlinedMethod() && inline.getVariableDeclaration().equals(variableDeclarations1.get(0)) &&
								!(operationBodyMapper.inlinedOnlyInCallSite(inline) && variableNames(statement2).contains(inline.getVariableDeclaration().getVariableName()))) {
							return null;
						}
					}
				}
			}
			//a C++ check macro replacing the return of an error in an if statement, i.e., if (x.empty()) { return absl::InternalError("..."); } -> TF_RET_CHECK(!x.empty()) << "...";
			checkMacro = CppStatusMacros.conditionalReturnReplacedWithCheckMacro(statement1, statement2);
			if(checkMacro != null) {
				replacementInfo.addReplacement(checkMacro);
				return replacementInfo.getReplacements();
			}
			//a C++ assign-or-return macro replacing the declaration of a checked StatusOr, i.e., auto x_or = f(); if (!x_or.ok()) {...} T x = std::move(x_or).value(); -> ASSIGN_OR_RETURN(T x, f());
			assignOrReturn = CppStatusMacros.statusOrDeclarationReplacedWithAssignOrReturn(statement1, statement2);
			if(assignOrReturn != null) {
				replacementInfo.addReplacement(assignOrReturn);
				return replacementInfo.getReplacements();
			}
			invocationCoveringEntireFragment1 = statement1.invocationCoveringEntireFragment();
			invocationCoveringEntireFragment2 = statement2.invocationCoveringEntireFragment();
			if(invocationCoveringEntireFragment1 == null) {
				invocationCoveringEntireFragment1 = callCheckedByLetCondition(statement1, statement2);
			}
			if(invocationCoveringEntireFragment2 == null) {
				invocationCoveringEntireFragment2 = callCheckedByLetCondition(statement2, statement1);
			}
			invocationCoveringTheEntireStatement1 = inlinedVariableInitializer(statement1, invocationCoveringEntireFragment1, invocationCoveringEntireFragment2);
			invocationCoveringTheEntireStatement2 = inlinedVariableInitializer(statement2, invocationCoveringEntireFragment2, invocationCoveringEntireFragment1);
			assignmentInvocationCoveringTheEntireStatement1 = invocationCoveringTheEntireStatement1 == null ? statement1.assignmentInvocationCoveringEntireStatement() : invocationCoveringTheEntireStatement1;
			assignmentInvocationCoveringTheEntireStatement2 = invocationCoveringTheEntireStatement2 == null ? statement2.assignmentInvocationCoveringEntireStatement() : invocationCoveringTheEntireStatement2;
			//the variable assigned with a call on an inlined variable is assigned with the Kotlin run returning the call, i.e., payload = buffer.readByteString() and payload = Buffer().run {...; readByteString()}
			if(invocationCoveringTheEntireStatement1 == null && invocationCoveringTheEntireStatement2 == null &&
					assignmentInvocationCoveringTheEntireStatement1 != null && assignmentInvocationCoveringTheEntireStatement2 != null &&
					statement1.getString().contains(LANG1.ASSIGNMENT) && statement2.getString().contains(LANG2.ASSIGNMENT) &&
					statement1.getString().substring(0, statement1.getString().indexOf(LANG1.ASSIGNMENT)).equals(statement2.getString().substring(0, statement2.getString().indexOf(LANG2.ASSIGNMENT))) &&
					matchCallOnInlinedVariableWithRun(assignmentInvocationCoveringTheEntireStatement1, assignmentInvocationCoveringTheEntireStatement2, statement2, replacementInfo, container1, container2)) {
				Replacement replacement = new MethodInvocationReplacement(assignmentInvocationCoveringTheEntireStatement1.actualString(), assignmentInvocationCoveringTheEntireStatement2.actualString(), assignmentInvocationCoveringTheEntireStatement1, assignmentInvocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
				replacementInfo.addReplacement(replacement);
				return replacementInfo.getReplacements();
			}
			temp1 = statement1.creationCoveringEntireFragment();
			creationCoveringTheEntireStatement1 = temp1 instanceof ObjectCreation ? (ObjectCreation)temp1 : null;
			temp2 = statement2.creationCoveringEntireFragment();
			creationCoveringTheEntireStatement2 = temp2 instanceof ObjectCreation ? (ObjectCreation)temp2 : null;
			assignmentCreationCoveringTheEntireStatement1 = creationCoveringTheEntireStatement1 == null ? statement1.assignmentCreationCoveringEntireStatement() : creationCoveringTheEntireStatement1;
			assignmentCreationCoveringTheEntireStatement2 = creationCoveringTheEntireStatement2 == null ? statement2.assignmentCreationCoveringEntireStatement() : creationCoveringTheEntireStatement2;
			//the call forming one fragment is the initializer of the attribute forming the other fragment, i.e., val adapter = ConcatAdapter(config) into private val mAdapter = ConcatAdapter(config) and val adapter get() = mAdapter
			if(classDiff != null) {
				AbstractCall call1 = invocationCoveringEntireFragment1 != null ? invocationCoveringEntireFragment1 : creationCoveringTheEntireStatement1;
				if(call1 != null && statement1.getString().equals(call1.actualString()) && attributeWithInitializer(statement2, classDiff.getAddedAttributes(), call1)) {
					replacementInfo.addReplacement(callReplacedWithAttribute(call1, call1.actualString(), statement2.getString(), Direction.INVOCATION_TO_VARIABLE));
					return replacementInfo.getReplacements();
				}
				AbstractCall call2 = invocationCoveringEntireFragment2 != null ? invocationCoveringEntireFragment2 : creationCoveringTheEntireStatement2;
				if(call2 != null && statement2.getString().equals(call2.actualString()) && attributeWithInitializer(statement1, classDiff.getRemovedAttributes(), call2)) {
					replacementInfo.addReplacement(callReplacedWithAttribute(call2, statement1.getString(), call2.actualString(), Direction.VARIABLE_TO_INVOCATION));
					return replacementInfo.getReplacements();
				}
			}
			methodInvocationMap1 = convertToMap(statement1.getMethodInvocations());
			methodInvocationMap2 = convertToMap(statement2.getMethodInvocations());
			anonymousClassDeclarations1 = statement1.getAnonymousClassDeclarations();
			anonymousClassDeclarations2 = statement2.getAnonymousClassDeclarations();
			lambdas1 = statement1.getLambdas();
			lambdas2 = statement2.getLambdas();
			Set<Replacement> result = matchAssignedCallChains();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			lambdaParameterNames1 = new LinkedHashSet<>();
			for(LambdaExpressionObject lambda : lambdas1) {
				lambdaParameterNames1.addAll(lambda.getParameterNameList());
			}
			lambdaParameterNames2 = new LinkedHashSet<>();
			for(LambdaExpressionObject lambda : lambdas2) {
				lambdaParameterNames2.addAll(lambda.getParameterNameList());
			}
			removeCommonElements(lambdaParameterNames1, lambdaParameterNames2);
			findReplacements(lambdaParameterNames1, lambdaParameterNames2, replacementInfo, ReplacementType.VARIABLE_DECLARATION, container1, container2, classDiff);
			variables1 = convertToStringSet(statement1.getVariables());
			variables2 = convertToStringSet(statement2.getVariables());
			variableIntersection = new LinkedHashSet<String>(variables1);
			variableIntersection.retainAll(variables2);
			// ignore the variables in the intersection that also appear with "this." prefix in the sets of variables
			// ignore the variables in the intersection that also appear with "OtherVar." prefix in the sets of variables
			// ignore the variables in the intersection that are static fields
			// ignore the variables in the intersection that are array accesses
			// ignore the variables in the intersection that one of them is a variable declaration and the other is not
			// ignore the variables in the intersection that one of them is part of a method invocation, but the same method invocation does not appear on the other side
			variablesToBeRemovedFromTheIntersection = new LinkedHashSet<String>();
			removeCommonVariables();
			
			// replace variables with the corresponding arguments
			variablesBeforeArguments1 = new LinkedHashSet<String>(variables1);
			variablesBeforeArguments2 = new LinkedHashSet<String>(variables2);
			replaceVariablesWithArguments(variables1, parameterToArgumentMap);
			replaceVariablesWithArguments(variables2, parameterToArgumentMap);
			// the arguments replacing the parameters, which are in the same places of both argumentized statements, are not replaced with other variables,
			// i.e., event.repository.id in (event.repository.id,) -> (github_repository_id,) is not replaced with query in "SELECT ..." -> query
			argumentsMatchedByArgumentization = new LinkedHashSet<String>();
			for(String variable : variables2) {
				if(!variablesBeforeArguments2.contains(variable) && variablesBeforeArguments1.contains(variable) && sameOccurrencesInArgumentizedStrings(variable, replacementInfo))
					argumentsMatchedByArgumentization.add(variable);
			}
			for(String variable : variables1) {
				if(!variablesBeforeArguments1.contains(variable) && variablesBeforeArguments2.contains(variable) && sameOccurrencesInArgumentizedStrings(variable, replacementInfo))
					argumentsMatchedByArgumentization.add(variable);
			}
			variables1.removeAll(argumentsMatchedByArgumentization);
			variables2.removeAll(argumentsMatchedByArgumentization);
			
			methodInvocations1 = new LinkedHashSet<String>(methodInvocationMap1.keySet());
			methodInvocations2 = new LinkedHashSet<String>(methodInvocationMap2.keySet());
			
			creationMap1 = convertToMap(statement1.getCreations());
			creationMap2 = convertToMap(statement2.getCreations());
			creations1 = new LinkedHashSet<String>(creationMap1.keySet());
			creations2 = new LinkedHashSet<String>(creationMap2.keySet());
			
			arguments1 = convertToStringSet(statement1.getArguments());
			arguments2 = convertToStringSet(statement2.getArguments());
			removeCommonArguments();
			
			map = new LinkedHashMap<String, String>();
			replacementsToBeRemoved = new LinkedHashSet<Replacement>();
			replacementsToBeAdded = new LinkedHashSet<Replacement>();
			for(Replacement r : replacementInfo.getReplacements()) {
				map.put(r.getBefore(), r.getAfter());
				if(methodInvocationMap1.containsKey(r.getBefore())) {
					Replacement replacement = new VariableReplacementWithMethodInvocation(r.getBefore(), r.getAfter(), methodInvocationMap1.get(r.getBefore()).get(0), Direction.INVOCATION_TO_VARIABLE);
					replacementsToBeAdded.add(replacement);
					replacementsToBeRemoved.add(r);
				}
			}
			replacementInfo.getReplacements().removeAll(replacementsToBeRemoved);
			replacementInfo.getReplacements().addAll(replacementsToBeAdded);
			
			// replace variables with the corresponding arguments in method invocations
			replaceVariablesWithArguments(methodInvocationMap1, methodInvocations1, parameterToArgumentMap, LANG1);
			replaceVariablesWithArguments(methodInvocationMap2, methodInvocations2, parameterToArgumentMap, LANG2);
			
			replaceVariablesWithArguments(methodInvocationMap1, methodInvocations1, map, LANG1);
			
			//remove methodInvocation covering the entire statement
			variableReturn2 = statement2.getVariables().size() > 0 && statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getVariables().get(0).getString() + LANG2.STATEMENT_TERMINATION);
			returnMatch2 = false;
			matchCallsWithReturnedVariable2();
			variableReturn1 = statement1.getVariables().size() > 0 && statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getVariables().get(0).getString() + LANG1.STATEMENT_TERMINATION);
			returnMatch1 = false;
			matchCallsWithReturnedVariable1();
			methodInvocationIntersection = new LinkedHashSet<String>(methodInvocations1);
			methodInvocationIntersection.retainAll(methodInvocations2);
			methodInvocationsToBeRemovedFromTheIntersection = new LinkedHashSet<String>();
			removeCommonMethodInvocations();
			
			variablesAndMethodInvocations1 = new LinkedHashSet<String>();
			//variablesAndMethodInvocations1.addAll(methodInvocations1);
			//variablesAndMethodInvocations1.addAll(variables1);
			
			variablesAndMethodInvocations2 = new LinkedHashSet<String>();
			variablesAndMethodInvocations2.addAll(methodInvocations2);
			variablesAndMethodInvocations2.addAll(variables2);
			
			types1 = new LinkedHashSet<String>(statement1.getTypes());
			for(AnonymousClassDeclarationObject anonymous1 : statement1.getAnonymousClassDeclarations()) {
				types1.addAll(anonymous1.getTypes());
			}
			types2 = new LinkedHashSet<String>(statement2.getTypes());
			removeCommonAnonymousClassesAndTypes();
			creationIntersection = new LinkedHashSet<String>(creations1);
			creationIntersection.retainAll(creations2);
			// remove common creations from the two sets
			creations1.removeAll(creationIntersection);
			creations2.removeAll(creationIntersection);
			
			stringLiterals1 = convertToStringSet(statement1.getStringLiterals());
			stringLiterals2 = convertToStringSet(statement2.getStringLiterals());
			removeCommonElements(stringLiterals1, stringLiterals2);
			
			charLiterals1 = convertToStringSet(statement1.getCharLiterals());
			charLiterals2 = convertToStringSet(statement2.getCharLiterals());
			removeCommonElements(charLiterals1, charLiterals2);
			
			typeLiterals1 = convertToStringSet(statement1.getTypeLiterals());
			typeLiterals2 = convertToStringSet(statement2.getTypeLiterals());
			removeCommonElements(typeLiterals1, typeLiterals2);
			
			numberLiterals1 = convertToStringSet(statement1.getNumberLiterals());
			numberLiterals2 = convertToStringSet(statement2.getNumberLiterals());
			skipRemoval = numberLiterals1.equals(numberLiterals2) && statement1.getNumberLiterals().size() != statement2.getNumberLiterals().size();
			if(!skipRemoval)
				removeCommonElements(numberLiterals1, numberLiterals2);
			
			booleanLiterals1 = convertToStringSet(statement1.getBooleanLiterals());
			booleanLiterals2 = convertToStringSet(statement2.getBooleanLiterals());
			removeCommonElements(booleanLiterals1, booleanLiterals2);
			
			infixOperators1 = new LinkedHashSet<String>(statement1.getInfixOperators());
			infixOperators2 = new LinkedHashSet<String>(statement2.getInfixOperators());
			removeCommonElements(infixOperators1, infixOperators2);
			
			arrayAccesses1 = convertToStringSet(statement1.getArrayAccesses());
			arrayAccesses2 = convertToStringSet(statement2.getArrayAccesses());
			removeCommonElements(arrayAccesses1, arrayAccesses2);
			
			prefixExpressions1 = convertToStringSet(statement1.getPrefixExpressions());
			prefixExpressions2 = convertToStringSet(statement2.getPrefixExpressions());
			removeCommonElements(prefixExpressions1, prefixExpressions2);
			
			parenthesizedExpressions1 = convertToStringSet(statement1.getParenthesizedExpressions());
			parenthesizedExpressions2 = convertToStringSet(statement2.getParenthesizedExpressions());
			removeCommonElements(parenthesizedExpressions1, parenthesizedExpressions2);
			
			castExpressions1 = convertToStringSet(statement1.getCastExpressions());
			castExpressions2 = convertToStringSet(statement2.getCastExpressions());
			removeCommonElements(castExpressions1, castExpressions2);
			
			textBlocks1 = convertToStringSet(statement1.getTextBlocks());
			textBlocks2 = convertToStringSet(statement2.getTextBlocks());
			findTypeAndOperatorReplacements();

			//exclude the variables that are on the left side of an assignment
			variablesToBeConsidered1 = new LinkedHashSet<>(variables1);
			result = findVariableAndCallReplacements();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			//a dict or object literal extracted to or inlined from a variable, i.e., return {"id": 100} -> return payload
			objectLiterals1 = objectLiterals(statement1);
			objectLiterals2 = objectLiterals(statement2);
			findExpressionReplacements();

			result = findTernaryAndComprehensionReplacements();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			result = findArgumentReplacements();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			
			s1 = operationBodyMapper.preprocessInput1(statement1, statement2);
			s2 = operationBodyMapper.preprocessInput2(statement1, statement2);
			findNestedReplacements();
			refactoringsBefore = operationBodyMapper.getRefactoringsAfterPostProcessing().size();
			isEqualWithReplacement = s1.equals(s2) || (s1 + LANG1.STATEMENT_TERMINATION).equals(s2) || (s2 + LANG2.STATEMENT_TERMINATION).equals(s1) || ("final " + s1 + LANG1.STATEMENT_TERMINATION).equals(s2) || ("final " + s2 + LANG2.STATEMENT_TERMINATION).equals(s1) || replacementInfo.getArgumentizedString1().equals(replacementInfo.getArgumentizedString2()) || equalAfterParenthesisElimination(s1, s2, replacementInfo, LANG1, LANG2) ||
					multiAssignmentWithReorderedVariables(s1, s2, LANG1, LANG2) || arrayAccessDimensionChange(statement1.getString(), statement2.getString(), LANG1, LANG2) ||
					differOnlyInFinalModifier(s1, s2, variableDeclarations1, variableDeclarations2, replacementInfo) || differOnlyInThis(s1, s2, LANG1, LANG2) || differOnlyInThrow(s1, s2, LANG1, LANG2) || matchAsLambdaExpressionArgument(s1, s2, parameterToArgumentMap, replacementInfo, statement1, container2, operationBodyMapper) || differOnlyInDefaultInitializer(s1, s2, variableDeclarations1, variableDeclarations2, statement1, statement2, operationBodyMapper.getClassDiff()) ||
					differOnlyInPatternInstanceExpressions(s1, s2, statement1, statement2, replacementInfo) ||
					oneIsVariableDeclarationTheOtherIsVariableAssignment(s1, s2, variableDeclarations1, variableDeclarations2, replacementInfo, LANG1, LANG2) || identicalVariableDeclarationsWithDifferentNames(s1, s2, variableDeclarations1, variableDeclarations2, replacementInfo) ||
					oneIsVariableDeclarationTheOtherIsReturnStatement(s1, s2, variableDeclarations1, variableDeclarations2, replacementInfo, LANG1, LANG2) || oneIsVariableDeclarationTheOtherIsReturnStatement(statement1.getString(), statement2.getString(), variableDeclarations1, variableDeclarations2, replacementInfo, LANG1, LANG2) ||
					oneIsVariableDeclarationTheOtherIsReturnStatement(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(), variableDeclarations1, variableDeclarations2, replacementInfo, LANG1, LANG2) ||
					(invocationCoveringTheEntireStatement1 == null && invocationCoveringTheEntireStatement2 == null && creationCoveringTheEntireStatement1 == null && creationCoveringTheEntireStatement2 == null && wrapInMethodCall(s1, s2, methodInvocationMap1, replacementInfo)) ||
					(containsValidOperatorReplacements(replacementInfo, LANG1, LANG2) && (equalAfterInfixExpressionExpansion(s1, s2, replacementInfo, statement1.getInfixExpressions()) ||
					//the if and the when entry with the same condition are matched as a whole later, not by their sub-conditions, i.e., if(b == 0x10 || b == 0) -> b == 0x10 || b == 0 -> {...}
					(sameConditionInIfAndWhenEntry(statement1, statement2) == null && commonConditional(s1, s2, parameterToArgumentMap, replacementInfo, statement1, statement2, operationBodyMapper, isomorphic)))) ||
					differOnlyInCastExpressionOrPrefixOperatorOrInfixOperand(s1, s2, methodInvocationMap1, methodInvocationMap2, statement1, statement2, variableDeclarations1, variableDeclarations2, replacementInfo, operationBodyMapper) ||
					equalAfterArgumentMerge(s1, s2, replacementInfo, LANG1, LANG2) ||
					equalAfterNewArgumentAdditions(s1, s2, replacementInfo, operationBodyMapper) ||
					(validStatementForConcatComparison(statement1, statement2) && commonConcat(s1, s2, parameterToArgumentMap, replacementInfo, statement1, statement2, operationBodyMapper)) ||
					partiallyUndoParameterToArgumentMap(s1, s2, parameterToArgumentMap) ||
					javaToKotlin(s1, s2, statement1, statement2, replacementInfo, LANG1, LANG2) ||
					multipleVariableDeclarationMatch(variableDeclarations1, variableDeclarations2) ||
					returnedVariableInitializedWithTernaryComponent() ||
					returnedTryReplacedWithItsValue(statement1, statement2, LANG1, LANG2);
			refactoringsAfter = operationBodyMapper.getRefactoringsAfterPostProcessing().size();
			orderedRefactorings = new ArrayList<>(operationBodyMapper.getRefactoringsAfterPostProcessing());
			newRefactorings = new LinkedHashSet<>();
			result = matchEqualWithReplacements();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			replacements = processAnonymousAndLambdas(statement1, statement2, parameterToArgumentMap, replacementInfo,
					assignmentInvocationCoveringTheEntireStatement1 != null ? assignmentInvocationCoveringTheEntireStatement1 : assignmentCreationCoveringTheEntireStatement1,
					assignmentInvocationCoveringTheEntireStatement2 != null ? assignmentInvocationCoveringTheEntireStatement2 : assignmentCreationCoveringTheEntireStatement2,
					methodInvocationMap1, methodInvocationMap2,	anonymousClassDeclarations1, anonymousClassDeclarations2, lambdas1, lambdas2, operationBodyMapper);
			result = matchConditionalStatements();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			//match if with when entry having the same condition, i.e., if(x > 0) -> x > 0 -> {...}
			sameConditions = sameConditionInIfAndWhenEntry(statement1, statement2);
			result = matchLoops();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			result = matchLoopsAndTryStatements();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			result = matchAssignedCallsWithChanges();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			result = matchCallsWithChangedArguments();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			result = matchCallsWithinCoveringCall();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			//method invocation has only changes in the arguments (different number of arguments)
			varArgsParameter = container1.hasVarargsParameter() || container2.hasVarargsParameter();
			result = matchCallsWithDifferentArguments();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			//check if the argument of the method call in the first statement is returned in the second statement
			Replacement r;
			result = matchReturnedArguments();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			//check if the argument of the method call in the second statement is the right hand side of the declaration in the first statement, with its arguments replaced with their values,
			//i.e., auto x = std::make_unique<T>(hlo, tile); -> xs.push_back(std::make_unique<T>(&operand.instruction(), tiles[i])) with hlo inlined and tile the element of tiles at index i
			rightHandSideReplacements = CppRangeAdaptors.rightHandSideWithReplacedArguments(statement1, statement2, invocationCoveringTheEntireStatement2, container1);
			result = matchAssignedArguments();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			result = matchAssertionConversions();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			result = matchCreationsWithCalls();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			result = matchCreationsWithChangedArguments();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			result = matchCollectionLiterals();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			ternaryOperatorExpressions1 = statement1.getTernaryOperatorExpressions();
			ternaryOperatorExpressions2 = statement2.getTernaryOperatorExpressions();
			result = matchConditionalExpressionsAndCreations();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			result = matchCreationsCallsAndMethodReferences();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			variableReturnQualified1 = false;
			if(variableReturn1 && statement1.getVariables().get(0).getString().contains(".")) {
				variableReturnQualified1 = true;
			}
			variableReturnAsLastStatement1 = variableReturn1 && statement1.isLastStatement();
			variableReturnQualified2 = false;
			if(variableReturn2 && statement2.getVariables().get(0).getString().contains(".")) {
				variableReturnQualified2 = true;
			}
			variableReturnAsLastStatement2 = variableReturn2 && statement2.isLastStatement();
			numberLiteralReturn1 = statement1.getNumberLiterals().size() > 0 && statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getNumberLiterals().get(0).getString() + LANG1.STATEMENT_TERMINATION) && statement1.isLastStatementInParentBlock();
			numberLiteralReturn2 = statement2.getNumberLiterals().size() > 0 && statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getNumberLiterals().get(0).getString() + LANG2.STATEMENT_TERMINATION) && statement2.isLastStatementInParentBlock();
			singleReturnStatement = container1.singleReturnStatement() != null && container2.singleReturnStatement() != null;
			lastStatement = (statement1.isLastStatement() && statement2.isLastStatement()) || 
					lastStatementInParentBlockWithSameParentType(statement1, statement2);
			//the possible extract and inline of the returned variable scan the statements, so they are checked after the other conditions
			possibleExtract = false;
			result = matchReturnStatements();
			if(result != CONTINUE_MATCHING) {
				return result;
			}
			if(anonymousArgumentReplacedWithLambdaInParentMapper(statement1, statement2, replacementInfo, operationBodyMapper)) {
				return replacementInfo.getReplacements();
			}
			if(declarationInlinedToObjectAttribute(statement1, statement2, replacementInfo, operationBodyMapper)) {
				return replacementInfo.getReplacements();
			}
			if(jsxElementsReplaced(statement1, statement2, replacementInfo)) {
				return replacementInfo.getReplacements();
			}
			if(sameVariableAssignedWithAnotherCallOnTheSameValue()) {
				return replacementInfo.getReplacements();
			}
			if(samePropertyOfArrayElementAssignedToSameVariable()) {
				return replacementInfo.getReplacements();
			}
			if(sameCallAssignedInSameBranch()) {
				return replacementInfo.getReplacements();
			}
			if(onlyTryOperatorAdded()) {
				return replacementInfo.getReplacements();
			}
			return null;
		}

		//i.e., self.flush() -> self.flush()?; (nushell 85aae22d). A statement matched in the parent mapper is not extracted as a whole, i.e.,
		//let value = collect(data, *span, false)?; -> let value = try_collect(data, *span)?; (nushell f3cc9332), and moved code should not cross
		//two calls, that remain in place, i.e., queue_write(&writes, &shutdown, bytes)?; -> queue_write(&writes, &shutdown, bytes) (opencode 9b860751)
		private boolean onlyTryOperatorAdded() {
			return replacementInfo.getReplacements().isEmpty() && !operationBodyMapper.isMoveCode() &&
					!operationBodyMapper.parentMapperContainsMapping(statement1) && !operationBodyMapper.parentMapperContainsMapping(statement2) &&
					valueKeptInStatement(statement1, statement2, s1, s2);
		}

		//the only statements of two branches with the same condition assign the result of the same call with the same arguments, which can be wrapped in another call,
		//i.e., Ok(bytes) => { self.fine_bytes = Some(fine_bytes.saturating_add(bytes)); } -> Ok(bytes) => { *total = total.saturating_add(bytes); } (uv 70ef902c)
		private boolean sameCallAssignedInSameBranch() {
			if(!statement1.getString().contains(LANG1.ASSIGNMENT) || !statement2.getString().contains(LANG2.ASSIGNMENT) || !onlyStatementsOfSameBranch(statement1, statement2)) {
				return false;
			}
			for(AbstractCall call1 : statement1.getMethodInvocations()) {
				for(AbstractCall call2 : statement2.getMethodInvocations()) {
					if((isAssigned(call1, statement1) || isAssigned(call2, statement2)) && call1.arguments().size() > 0 && call1.identicalName(call2) && call1.equalArguments(call2)) {
						replacementInfo.addReplacement(new MethodInvocationReplacement(call1.actualString(), call2.actualString(), call1, call2, ReplacementType.METHOD_INVOCATION_EXPRESSION));
						return true;
					}
				}
			}
			return false;
		}

		private static boolean isAssigned(AbstractCall call, AbstractCodeFragment statement) {
			Constants LANG = statement.getLANG();
			return statement.getString().endsWith(LANG.ASSIGNMENT + call.getString() + LANG.STATEMENT_TERMINATION);
		}

		private static boolean onlyStatementsOfSameBranch(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
			if(!LeafMapping.onlyStatement(statement1) || !LeafMapping.onlyStatement(statement2)) {
				return false;
			}
			CompositeStatementObject branch1 = statement1.getParent();
			CompositeStatementObject branch2 = statement2.getParent();
			if(branch1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && branch2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				CompositeStatementObject parent1 = branch1.getParent();
				CompositeStatementObject parent2 = branch2.getParent();
				if(parent1 == null || parent2 == null || parent1.getStatements().indexOf(branch1) != parent2.getStatements().indexOf(branch2)) {
					return false;
				}
				branch1 = parent1;
				branch2 = parent2;
			}
			return branch1.getExpressions().size() > 0 && branch1.getString().equals(branch2.getString());
		}

		//the same variable is assigned with another call transforming the same value, its first argument, which is a call itself,
		//i.e., masks = tf.tile(tf.expand_dims(tril, 0), [tf.shape(outputs)[0], 1, 1]) -> masks = tf.expand_dims(tf.expand_dims(tril, 0), 1)
		private boolean sameVariableAssignedWithAnotherCallOnTheSameValue() {
			if(assignmentInvocationCoveringTheEntireStatement1 instanceof OperationInvocation call1 && assignmentInvocationCoveringTheEntireStatement2 instanceof OperationInvocation call2 &&
					statement1.getString().contains(LANG1.ASSIGNMENT) && statement2.getString().contains(LANG2.ASSIGNMENT) &&
					statement1.getString().substring(0, statement1.getString().indexOf(LANG1.ASSIGNMENT)).equals(statement2.getString().substring(0, statement2.getString().indexOf(LANG2.ASSIGNMENT))) &&
					!call1.getName().equals(call2.getName()) && Objects.equals(call1.getExpression(), call2.getExpression()) &&
					call1.arguments().size() > 0 && call2.arguments().size() > 0) {
				String value1 = call1.arguments().get(0);
				String value2 = call2.arguments().get(0);
				if(value1.equals(value2) && value1.contains("(")) {
					replacementInfo.addReplacement(new MethodInvocationReplacement(call1.actualString(), call2.actualString(), call1, call2, ReplacementType.METHOD_INVOCATION_NAME_AND_ARGUMENT));
					return true;
				}
			}
			return false;
		}

		//the same variable is assigned with the same property, which is read from an element of an array or list instead of a variable, or the opposite,
		//i.e., val parentClassName = classObj.superClassObj.className -> val parentClassName = instance.classHierarchy[1].className
		private boolean samePropertyOfArrayElementAssignedToSameVariable() {
			String string1 = statement1.getString();
			String string2 = statement2.getString();
			int index1 = string1.indexOf(LANG1.ASSIGNMENT);
			int index2 = string2.indexOf(LANG2.ASSIGNMENT);
			if(index1 == -1 || index2 == -1 || !string1.substring(0, index1).equals(string2.substring(0, index2))) {
				return false;
			}
			String value1 = string1.substring(index1 + LANG1.ASSIGNMENT.length());
			String value2 = string2.substring(index2 + LANG2.ASSIGNMENT.length());
			int property1 = value1.lastIndexOf(".");
			int property2 = value2.lastIndexOf(".");
			if(property1 == -1 || property2 == -1 || !value1.substring(property1).equals(value2.substring(property2))) {
				return false;
			}
			String object1 = value1.substring(0, property1);
			String object2 = value2.substring(0, property2);
			if((containsExpression(statement1.getVariables(), object1) && containsExpression(statement2.getArrayAccesses(), object2)) ||
					(containsExpression(statement1.getArrayAccesses(), object1) && containsExpression(statement2.getVariables(), object2))) {
				//the parts of the objects have been replaced one by one, i.e., classObj -> instance
				replacementInfo.removeReplacements(new LinkedHashSet<>(replacementInfo.getReplacements()));
				replacementInfo.addReplacement(new Replacement(object1, object2, ReplacementType.VARIABLE_REPLACED_WITH_ARRAY_ACCESS));
				return true;
			}
			return false;
		}

		private static boolean containsExpression(List<LeafExpression> expressions, String string) {
			return expressions.stream().anyMatch(expression -> expression.getString().equals(string));
		}

		private Set<Replacement> matchAssignedCallChains() throws RefactoringMinerTimedOutException {
			if(assignmentInvocationCoveringTheEntireStatement1 instanceof OperationInvocation && assignmentInvocationCoveringTheEntireStatement2 instanceof OperationInvocation) {
				OperationInvocation inv1 = (OperationInvocation)assignmentInvocationCoveringTheEntireStatement1;
				OperationInvocation inv2 = (OperationInvocation)assignmentInvocationCoveringTheEntireStatement2;
				if(inv1.numberOfSubExpressions() == inv2.numberOfSubExpressions() && inv1.numberOfSubExpressions() > 3) {
					Set<String> callChainIntersection = inv1.callChainIntersection(inv2);
					double ratio = (double)callChainIntersection.size()/(double)inv1.numberOfSubExpressions();
					if(ratio >= 0.6) {
						processAnonymousAndLambdas(statement1, statement2, parameterToArgumentMap, replacementInfo,
								assignmentInvocationCoveringTheEntireStatement1 != null ? assignmentInvocationCoveringTheEntireStatement1 : assignmentCreationCoveringTheEntireStatement1,
								assignmentInvocationCoveringTheEntireStatement2 != null ? assignmentInvocationCoveringTheEntireStatement2 : assignmentCreationCoveringTheEntireStatement2,
								methodInvocationMap1, methodInvocationMap2,	anonymousClassDeclarations1, anonymousClassDeclarations2, lambdas1, lambdas2, operationBodyMapper);
						return replacementInfo.getReplacements();
					}
				}
				else if(inv1.numberOfSubExpressions() == inv2.numberOfSubExpressions() && inv1.numberOfSubExpressions() >= 3) {
					Set<String> callChainIntersection = inv1.callChainIntersection(inv2);
					double ratio = (double)callChainIntersection.size()/(double)inv1.numberOfSubExpressions();
					if(ratio == 1) {
						boolean streamToStreamMigrationFound = false;
						List<LeafExpression> leafExpressions1 = statement1.findExpression(inv1.getExpression());
						List<LeafExpression> leafExpressions2 = statement2.findExpression(inv2.getExpression());
						if(leafExpressions1.size() == leafExpressions2.size()) {
							for(int i=0; i<leafExpressions1.size(); i++) {
								LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), leafExpressions2.get(i), container1, container2);
								replacementInfo.addSubExpressionMapping(leafMapping);
							}
						}
						if(inv1.getName().equals("forEach") && inv2.getName().equals("collect")) {
							List<LambdaExpressionObject> nestedLambdas1 = new ArrayList<>();
							for(LambdaExpressionObject lambda : lambdas1) {
								if(inv1.arguments().size() > 0 && inv1.arguments().get(0).contains(lambda.getString())) {
									nestedLambdas1.add(lambda);
								}
							}
							List<LambdaExpressionObject> nestedLambdas2 = new ArrayList<>();
							for(LambdaExpressionObject lambda : lambdas2) {
								if(inv2.arguments().size() > 0 && inv2.arguments().get(0).contains(lambda.getString())) {
									nestedLambdas2.add(lambda);
								}
							}
							for(LambdaExpressionObject lambda1 : nestedLambdas1) {
								List<AbstractCall> calls = lambda1.getAllOperationInvocations();
								for(AbstractCall call : calls) {
									if(call.getName().equals("put")) {
										for(String arg : call.arguments()) {
											for(LambdaExpressionObject lambda2 : nestedLambdas2) {
												if(lambda2.getExpression() != null && lambda2.getParameters().size() > 0) {
													String s = lambda2.getExpression().getString();
													String lambdaParameterName = lambda2.getParameters().get(0).getVariableName();
													if(s.contains(lambdaParameterName)) {
														s = s.replace(lambdaParameterName, "");
													}
													if(arg.contains(s)) {
														List<LeafExpression> expr1 = statement1.findExpression(arg);
														if(expr1.size() == 1) {
															LeafMapping leafMapping = new LeafMapping(expr1.get(0), lambda2.getExpression(), container1, container2);
															replacementInfo.addSubExpressionMapping(leafMapping);
															streamToStreamMigrationFound = true;
															break;
														}
													}
												}
											}
										}
									}
								}
							}
						}
						if(streamToStreamMigrationFound) {
							processAnonymousAndLambdas(statement1, statement2, parameterToArgumentMap, replacementInfo,
									assignmentInvocationCoveringTheEntireStatement1 != null ? assignmentInvocationCoveringTheEntireStatement1 : assignmentCreationCoveringTheEntireStatement1,
									assignmentInvocationCoveringTheEntireStatement2 != null ? assignmentInvocationCoveringTheEntireStatement2 : assignmentCreationCoveringTheEntireStatement2,
									methodInvocationMap1, methodInvocationMap2,	anonymousClassDeclarations1, anonymousClassDeclarations2, lambdas1, lambdas2, operationBodyMapper);
							return replacementInfo.getReplacements();
						}
					}
				}
				else if(inv1.numberOfSubExpressions() > inv2.numberOfSubExpressions() && inv1.numberOfSubExpressions() >= 3 &&
						variableDeclarations1.size() == variableDeclarations2.size() && !(statement1 instanceof AbstractExpression) && !(statement2 instanceof AbstractExpression)) {
					Set<String> callChainIntersection = inv1.callChainIntersection(inv2);
					int size = callChainIntersection.size();
					double ratio = (double)size/(double)inv2.numberOfSubExpressions();
					String argumentizedInv1Expression = inv1.getExpression();
					if(parameterNameList1.size() == parameterNameList2.size() && inv1.getExpression() != null && parameterNameList1.size() == 1) {
						argumentizedInv1Expression = ReplacementUtil.performReplacement(argumentizedInv1Expression, parameterNameList1.get(0), parameterNameList2.get(0));
					}
					if(ratio == 1 && size > 1) {
						processAnonymousAndLambdas(statement1, statement2, parameterToArgumentMap, replacementInfo,
								assignmentInvocationCoveringTheEntireStatement1 != null ? assignmentInvocationCoveringTheEntireStatement1 : assignmentCreationCoveringTheEntireStatement1,
								assignmentInvocationCoveringTheEntireStatement2 != null ? assignmentInvocationCoveringTheEntireStatement2 : assignmentCreationCoveringTheEntireStatement2,
								methodInvocationMap1, methodInvocationMap2,	anonymousClassDeclarations1, anonymousClassDeclarations2, lambdas1, lambdas2, operationBodyMapper);
						return replacementInfo.getReplacements();
					}
					if(inv1.equalArguments(inv2) && inv1.identicalName(inv2) && size > 0 && (double)(size+1)/(double)inv2.numberOfSubExpressions() >= 0.6) {
						processAnonymousAndLambdas(statement1, statement2, parameterToArgumentMap, replacementInfo,
								assignmentInvocationCoveringTheEntireStatement1 != null ? assignmentInvocationCoveringTheEntireStatement1 : assignmentCreationCoveringTheEntireStatement1,
								assignmentInvocationCoveringTheEntireStatement2 != null ? assignmentInvocationCoveringTheEntireStatement2 : assignmentCreationCoveringTheEntireStatement2,
								methodInvocationMap1, methodInvocationMap2,	anonymousClassDeclarations1, anonymousClassDeclarations2, lambdas1, lambdas2, operationBodyMapper);
						return replacementInfo.getReplacements();
					}
					else if(inv1.getExpression() != null && (inv1.getExpression().startsWith(inv2.actualString()) || argumentizedInv1Expression.startsWith(inv2.actualString()))) {
						processAnonymousAndLambdas(statement1, statement2, parameterToArgumentMap, replacementInfo,
								assignmentInvocationCoveringTheEntireStatement1 != null ? assignmentInvocationCoveringTheEntireStatement1 : assignmentCreationCoveringTheEntireStatement1,
								assignmentInvocationCoveringTheEntireStatement2 != null ? assignmentInvocationCoveringTheEntireStatement2 : assignmentCreationCoveringTheEntireStatement2,
								methodInvocationMap1, methodInvocationMap2,	anonymousClassDeclarations1, anonymousClassDeclarations2, lambdas1, lambdas2, operationBodyMapper);
						return replacementInfo.getReplacements();
					}
				}
			}
			else if(assignmentCreationCoveringTheEntireStatement1 != null && assignmentInvocationCoveringTheEntireStatement2 != null &&
					assignmentCreationCoveringTheEntireStatement1.arguments().size() > 20 && assignmentInvocationCoveringTheEntireStatement2.arguments().size() > 20) {
				Set<String> argumentIntersection = creationCoveringTheEntireStatement1.argumentIntersection(invocationCoveringTheEntireStatement2);
				if(argumentIntersection.size() > Math.max(assignmentCreationCoveringTheEntireStatement1.arguments().size(), assignmentInvocationCoveringTheEntireStatement2.arguments().size())/2.0) {
					processAnonymousAndLambdas(statement1, statement2, parameterToArgumentMap, replacementInfo,
							assignmentInvocationCoveringTheEntireStatement1 != null ? assignmentInvocationCoveringTheEntireStatement1 : assignmentCreationCoveringTheEntireStatement1,
							assignmentInvocationCoveringTheEntireStatement2 != null ? assignmentInvocationCoveringTheEntireStatement2 : assignmentCreationCoveringTheEntireStatement2,
							methodInvocationMap1, methodInvocationMap2,	anonymousClassDeclarations1, anonymousClassDeclarations2, lambdas1, lambdas2, operationBodyMapper);
					return replacementInfo.getReplacements();
				}
			}
			return CONTINUE_MATCHING;
		}

		private void removeCommonVariables() throws RefactoringMinerTimedOutException {
			for(String variable : variableIntersection) {
				List<LeafExpression> arrayAccesses1 = statement1.getArrayAccesses();
				int index1 = -1;
				for(int i=0; i<arrayAccesses1.size(); i++) {
					LeafExpression exp1 = arrayAccesses1.get(i);
					if(exp1.getString().startsWith(variable)) {
						index1 = i;
						break;
					}
				}
				List<LeafExpression> arrayAccesses2 = statement2.getArrayAccesses();
				int index2 = -1;
				for(int i=0; i<arrayAccesses2.size(); i++) {
					LeafExpression exp2 = arrayAccesses2.get(i);
					if(exp2.getString().startsWith(variable)) {
						index2 = i;
						break;
					}
				}
				if(index1 != -1 && index2 != -1 && index1 != index2) {
					variablesToBeRemovedFromTheIntersection.add(variable);
				}
				if(!variable.startsWith(LANG1.THIS_DOT) && !variable.startsWith(LANG2.THIS_DOT) && !variableIntersection.contains(LANG1.THIS_DOT+variable) && !variableIntersection.contains(LANG2.THIS_DOT+variable) &&
						(variables1.contains(LANG1.THIS_DOT+variable) || variables2.contains(LANG2.THIS_DOT+variable))) {
					variablesToBeRemovedFromTheIntersection.add(variable);
				}
				String s1 = stringEndingWithDotVariable(variables1, variable);
				String s2 = stringEndingWithDotVariable(variables2, variable);
				if(!variable.contains(".") && stringEndingWithDotVariable(variableIntersection, variable) == null && (s1 != null || s2 != null)) {
					if(s1 != null && !variables2.contains(s1))
						variablesToBeRemovedFromTheIntersection.add(variable);
					else if(s2 != null && !variables1.contains(s2))
						variablesToBeRemovedFromTheIntersection.add(variable);
				}
				else if(!variable.contains(".") && s1 == null && s2 == null) {
					//Kotlin records a property access only as an argument, i.e., the index refWithNoPath.key in analysisResults[refWithNoPath.key]
					String a1 = LANG1.equals(Constants.KOTLIN) ? argumentEndingWithDotVariable(statement1, variables1, variable) : null;
					String a2 = LANG2.equals(Constants.KOTLIN) ? argumentEndingWithDotVariable(statement2, variables2, variable) : null;
					if(a1 != null && a2 == null && !variables2.contains(a1.substring(0, a1.lastIndexOf("."))))
						variablesToBeRemovedFromTheIntersection.add(variable);
					else if(a2 != null && a1 == null && !variables1.contains(a2.substring(0, a2.lastIndexOf("."))))
						variablesToBeRemovedFromTheIntersection.add(variable);
				}
				if(s1 != null && s2 != null) {
					if(statement1.getString().endsWith(LANG1.ASSIGNMENT + variable + LANG1.STATEMENT_TERMINATION) &&
							!statement2.getString().endsWith(LANG2.ASSIGNMENT + variable + LANG2.STATEMENT_TERMINATION)) {
						variablesToBeRemovedFromTheIntersection.add(variable);
					}
					else if(!statement1.getString().endsWith(LANG1.ASSIGNMENT + variable + LANG1.STATEMENT_TERMINATION) &&
							statement2.getString().endsWith(LANG2.ASSIGNMENT + variable + LANG2.STATEMENT_TERMINATION)) {
						variablesToBeRemovedFromTheIntersection.add(variable);
					}
				}
				if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
						invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2)) {
					if(!containsInArguments(invocationCoveringTheEntireStatement1, variable) &&
							containsInArguments(invocationCoveringTheEntireStatement2, variable)) {
						for(String argument : invocationCoveringTheEntireStatement1.arguments()) {
							String argumentNoWhiteSpace = argument.replaceAll("\\s","");
							if(argument.contains(variable) && !argument.equals(variable) && !argumentNoWhiteSpace.contains("+" + variable + "+") &&
									!argumentNoWhiteSpace.contains(variable + "+") && !argumentNoWhiteSpace.contains("+" + variable) &&
									!nonMatchedStatementUsesVariableInArgument(replacementInfo.getStatements1(), variable, argument)) {
								variablesToBeRemovedFromTheIntersection.add(variable);
							}
						}
					}
					else if(containsInArguments(invocationCoveringTheEntireStatement1, variable) &&
							!containsInArguments(invocationCoveringTheEntireStatement2, variable)) {
						for(String argument : invocationCoveringTheEntireStatement2.arguments()) {
							String argumentNoWhiteSpace = argument.replaceAll("\\s","");
							if(argument.contains(variable) && !argument.equals(variable) && !argumentNoWhiteSpace.contains("+" + variable + "+") &&
									!argumentNoWhiteSpace.contains(variable + "+") && !argumentNoWhiteSpace.contains("+" + variable) &&
									!nonMatchedStatementUsesVariableInArgument(replacementInfo.getStatements2(), variable, argument)) {
								variablesToBeRemovedFromTheIntersection.add(variable);
							}
						}
					}
				}
				if(variable.toUpperCase().equals(variable) && !ReplacementUtil.sameCharsBeforeAfter(statement1.getString(), statement2.getString(), variable)) {
					variablesToBeRemovedFromTheIntersection.add(variable);
				}
				boolean foundInDeclaration1 = false;
				boolean foundInInitializer1 = false;
				for(VariableDeclaration declaration : variableDeclarations1) {
					if(declaration.getVariableName().equals(variable)) {
						foundInDeclaration1 = true;
						AbstractExpression initializer = declaration.getInitializer();
						if(initializer != null && LANG1.isAccessToMember(initializer.getString(), declaration.getVariableName())) {
							variablesToBeRemovedFromTheIntersection.add(variable);
						}
						break;
					}
					AbstractExpression initializer = declaration.getInitializer();
					if(initializer != null && LANG1.isAccessToMember(initializer.getString(), variable)) {
						foundInInitializer1 = true;
					}
				}
				boolean foundInDeclaration2 = false;
				boolean foundInInitializer2 = false;
				for(VariableDeclaration declaration : variableDeclarations2) {
					if(declaration.getVariableName().equals(variable)) {
						foundInDeclaration2 = true;
						AbstractExpression initializer = declaration.getInitializer();
						if(initializer != null && LANG2.isAccessToMember(initializer.getString(), declaration.getVariableName())) {
							variablesToBeRemovedFromTheIntersection.add(variable);
						}
						break;
					}
					AbstractExpression initializer = declaration.getInitializer();
					if(initializer != null && LANG2.isAccessToMember(initializer.getString(), variable)) {
						foundInInitializer2 = true;
					}
				}
				if(foundInDeclaration1 != foundInDeclaration2 || foundInInitializer1 != foundInInitializer2) {
					variablesToBeRemovedFromTheIntersection.add(variable);
				}
				else if(!variable.contains(".")) {
					boolean foundInInvocation1 = false;
					for(String key : methodInvocationMap1.keySet()) {
						if(key.startsWith(variable + ".")) {
							foundInInvocation1 = true;
							break;
						}
					}
					boolean foundInInvocation2 = false;
					for(String key : methodInvocationMap2.keySet()) {
						if(key.startsWith(variable + ".")) {
							foundInInvocation2 = true;
							break;
						}
					}
					boolean sameCoverageInvocations = invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
							invocationCoveringTheEntireStatement1.getCoverage().equals(invocationCoveringTheEntireStatement2.getCoverage());
					boolean sameCoverageCreations = creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null &&
							creationCoveringTheEntireStatement1.getCoverage().equals(creationCoveringTheEntireStatement2.getCoverage());
					if((sameCoverageInvocations || sameCoverageCreations) && foundInInvocation1 != foundInInvocation2) {
						variablesToBeRemovedFromTheIntersection.add(variable);
					}
					else if(methodInvocationMap1.isEmpty() && !methodInvocationMap2.isEmpty() && foundInInvocation1 != foundInInvocation2) {
						variablesToBeRemovedFromTheIntersection.add(variable);
					}
					else if(!methodInvocationMap1.isEmpty() && methodInvocationMap2.isEmpty() && foundInInvocation1 != foundInInvocation2) {
						variablesToBeRemovedFromTheIntersection.add(variable);
					}
				}
			}
			variableIntersection.removeAll(variablesToBeRemovedFromTheIntersection);
			// remove common variables from the two sets
			variables1.removeAll(variableIntersection);
			variables2.removeAll(variableIntersection);
			//the destructuring declaration of a loop replaced with a variable having the destructured variables as its members, and the destructured variables with the members, before the other replacements,
			//i.e., for (auto& [config, executable] : results) {... executable.ok() ...} -> for (auto& result : results) {... result.executable.ok() ...}
			replaceDestructuredVariablesWithMembers(statement1, statement2, replacementInfo, variables1, variables2);
			replaceVariableWithDestructuredVariables(statement1, statement2, replacementInfo, variables1, variables2);
	
			if(LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN)) {
				//the Java contains calls replaced with the Kotlin in/!in checks before the other replacements, i.e., !c.contains(x) -> x !in c,
				//so that the contains calls are not replaced with Kotlin variables, and the Kotlin in/!in operators with Java operators
				//the renamed collections are not applied to the receivers of the next contains calls, which are still in the argumentized string
				Set<Replacement> previousReplacements = new LinkedHashSet<Replacement>(replacementInfo.getReplacements());
				Set<Replacement> renames = new LinkedHashSet<Replacement>();
				for(AbstractCall call1 : statement1.getMethodInvocations()) {
					Replacement containsReplacement = containsReplacedWithInOperator(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(),
							call1, statement1, statement2, previousReplacements, renames, LANG1);
					if(containsReplacement != null) {
						replacementInfo.addReplacement(containsReplacement);
						replacementInfo.setArgumentizedString1(replacementInfo.getArgumentizedString1().replace(containsReplacement.getBefore(), containsReplacement.getAfter()));
						methodInvocationMap1.values().removeIf(calls -> calls.contains(call1));
					}
				}
				//the renamed collections are applied to their remaining occurrences, i.e., protocols.size() -> protocolsCopy.size()
				for(Replacement rename : renames) {
					replacementInfo.addReplacement(rename);
					replacementInfo.setArgumentizedString1(ReplacementUtil.performReplacement(replacementInfo.getArgumentizedString1(), rename.getBefore(), rename.getAfter()));
					variables1.remove(rename.getBefore());
					variables2.remove(rename.getAfter());
				}
			}
		}

		private void removeCommonArguments() throws RefactoringMinerTimedOutException {
			removeCommonElements(arguments1, arguments2);
			
			if(!argumentsWithIdenticalMethodCalls(arguments1, arguments2, variables1, variables2)) {
				boolean argsAreMethodCalls = false;
				if(arguments1.size() == arguments2.size()) {
					Iterator<String> it1 = arguments1.iterator();
					Iterator<String> it2 = arguments2.iterator();
					for(int i=0; i<arguments1.size(); i++) {
						String arg1 = it1.next();
						String arg2 = it2.next();
						if(methodInvocationMap1.containsKey(arg1) && methodInvocationMap2.containsKey(arg2)) {
							List<? extends AbstractCall> calls1 = methodInvocationMap1.get(arg1);
							List<? extends AbstractCall> calls2 = methodInvocationMap2.get(arg2);
							if(calls1.get(0).getName().equals(calls2.get(0).getName())) {
								argsAreMethodCalls = true;
								break;
							}
						}
						else {
							String matchingKey1 = null;
							for(String key1 : methodInvocationMap1.keySet()) {
								if(arg1.contains(key1)) {
									matchingKey1 = key1;
									break;
								}
							}
							String matchingKey2 = null;
							for(String key2 : methodInvocationMap2.keySet()) {
								if(arg2.contains(key2)) {
									matchingKey2 = key2;
									break;
								}
							}
							if(matchingKey1 != null && matchingKey2 != null) {
								List<? extends AbstractCall> calls1 = methodInvocationMap1.get(matchingKey1);
								List<? extends AbstractCall> calls2 = methodInvocationMap2.get(matchingKey2);
								if(calls1.get(0).getName().equals(calls2.get(0).getName())) {
									argsAreMethodCalls = true;
									break;
								}
							}
						}
					}
				}
				boolean assignmentInArguments1 = false;
				boolean assignmentInArguments2 = false;
				if(creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null) {
					for(String arg1 : creationCoveringTheEntireStatement1.arguments()) {
						if(arg1.contains(LANG1.ASSIGNMENT)) {
							assignmentInArguments1 = true;
							break;
						}
					}
					for(String arg2 : creationCoveringTheEntireStatement2.arguments()) {
						if(arg2.contains(LANG2.ASSIGNMENT)) {
							assignmentInArguments2 = true;
							break;
						}
					}
				}
				for(String arg1 : arguments1) {
					if(methodInvocationMap1.containsKey(arg1) && (arg1.contains(LANG1.METHOD_REFERENCE) || arg1.contains(LANG1.LAMBDA_ARROW))) {
						argsAreMethodCalls = true;
					}
				}
				if(!argsAreMethodCalls && assignmentInArguments1 == assignmentInArguments2) {
					findReplacements(arguments1, variables2, replacementInfo, ReplacementType.ARGUMENT_REPLACED_WITH_VARIABLE, container1, container2, classDiff);
				}
			}
		}

		private void matchCallsWithReturnedVariable2() throws RefactoringMinerTimedOutException {
			if(variableReturn2 && invocationCoveringTheEntireStatement1 != null) {
				for(AbstractCodeFragment f2 : replacementInfo.getStatements2()) {
					if(f2.getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration2 = f2.getVariableDeclarations().get(0);
						if(declaration2.getVariableName().equals(statement2.getVariables().get(0).getString()) &&
								declaration2.getInitializer() != null) {
							if(declaration2.getInitializer().getString().equals(invocationCoveringTheEntireStatement1.actualString())) {
								returnMatch2 = true;
								break;
							}
						}
					}
					AbstractCall assignmentInvocation2 = f2.assignmentInvocationCoveringEntireStatement();
					if(assignmentInvocation2 != null) {
						if(assignmentInvocation2.actualString().equals(invocationCoveringTheEntireStatement1.actualString())) {
							returnMatch2 = true;
							break;
						}
					}
				}
			}
			//the getter covering a declaration or assignment stays a candidate, when the other statement accesses its property instead,
			//i.e., var progress = context.GetProgress(); -> var progress = context.Progress;
			if(invocationCoveringTheEntireStatement1 != null && !returnMatch2 && !getterReplacedWithAttribute(invocationCoveringTheEntireStatement1, statement2)) {
				for(String methodInvocation1 : methodInvocationMap1.keySet()) {
					for(AbstractCall call : methodInvocationMap1.get(methodInvocation1)) {
						if(invocationCoveringTheEntireStatement1.getLocationInfo().equals(call.getLocationInfo())) {
							methodInvocations1.remove(methodInvocation1);
						}
					}
				}
			}
		}

		private void matchCallsWithReturnedVariable1() throws RefactoringMinerTimedOutException {
			if(variableReturn1 && invocationCoveringTheEntireStatement2 != null) {
				for(AbstractCodeFragment f1 : replacementInfo.getStatements1()) {
					if(f1.getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration1 = f1.getVariableDeclarations().get(0);
						if(declaration1.getVariableName().equals(statement1.getVariables().get(0).getString()) &&
								declaration1.getInitializer() != null) {
							if(declaration1.getInitializer().getString().equals(invocationCoveringTheEntireStatement2.actualString())) {
								returnMatch1 = true;
								break;
							}
						}
					}
					AbstractCall assignmentInvocation1 = f1.assignmentInvocationCoveringEntireStatement();
					if(assignmentInvocation1 != null) {
						if(assignmentInvocation1.actualString().equals(invocationCoveringTheEntireStatement2.actualString())) {
							returnMatch1 = true;
							break;
						}
					}
				}
			}
			if(invocationCoveringTheEntireStatement2 != null && !returnMatch1 && !getterReplacedWithAttribute(invocationCoveringTheEntireStatement2, statement1)) {
				for(String methodInvocation2 : methodInvocationMap2.keySet()) {
					for(AbstractCall call : methodInvocationMap2.get(methodInvocation2)) {
						if(invocationCoveringTheEntireStatement2.getLocationInfo().equals(call.getLocationInfo())) {
							methodInvocations2.remove(methodInvocation2);
						}
					}
				}
			}
		}

		private void removeCommonMethodInvocations() throws RefactoringMinerTimedOutException {
			for(String methodInvocation : methodInvocationIntersection) {
				if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
						invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2)) {
					if(!invocationCoveringTheEntireStatement1.arguments().contains(methodInvocation) &&
							invocationCoveringTheEntireStatement2.arguments().contains(methodInvocation)) {
						methodInvocationsToBeRemovedFromTheIntersection.add(methodInvocation);
					}
					else if(invocationCoveringTheEntireStatement1.arguments().contains(methodInvocation) &&
							!invocationCoveringTheEntireStatement2.arguments().contains(methodInvocation)) {
						methodInvocationsToBeRemovedFromTheIntersection.add(methodInvocation);
					}
				}
				for(String key : methodInvocationMap1.keySet()) {
					if(key.startsWith(methodInvocation + ".") && !methodInvocationMap2.containsKey(key)) {
						methodInvocationsToBeRemovedFromTheIntersection.add(methodInvocation);
					}
				}
				for(String key : methodInvocationMap2.keySet()) {
					if(key.startsWith(methodInvocation + ".") && !methodInvocationMap1.containsKey(key)) {
						methodInvocationsToBeRemovedFromTheIntersection.add(methodInvocation);
					}
				}
			}
			methodInvocationIntersection.removeAll(methodInvocationsToBeRemovedFromTheIntersection);
			// remove common methodInvocations from the two sets
			methodInvocations1.removeAll(methodInvocationIntersection);
			methodInvocations2.removeAll(methodInvocationIntersection);
		}

		private void removeCommonAnonymousClassesAndTypes() throws RefactoringMinerTimedOutException {
			for(AnonymousClassDeclarationObject anonymous2 : statement2.getAnonymousClassDeclarations()) {
				types2.addAll(anonymous2.getTypes());
			}
			removeCommonTypes(types1, types2, statement1.getTypes(), statement2.getTypes());
			
			// replace variables with the corresponding arguments in object creations
			replaceVariablesWithArguments(creationMap1, creations1, parameterToArgumentMap, LANG1);
			replaceVariablesWithArguments(creationMap2, creations2, parameterToArgumentMap, LANG2);
			
			replaceVariablesWithArguments(creationMap1, creations1, map, LANG1);
			
			//remove objectCreation covering the entire statement
			if(variableReturn2 && creationCoveringTheEntireStatement1 != null) {
				for(AbstractCodeFragment f2 : replacementInfo.getStatements2()) {
					if(f2.getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration2 = f2.getVariableDeclarations().get(0);
						if(declaration2.getVariableName().equals(statement2.getVariables().get(0).getString()) &&
								declaration2.getInitializer() != null) {
							if(declaration2.getInitializer().getString().equals(creationCoveringTheEntireStatement1.actualString())) {
								returnMatch2 = true;
								break;
							}
						}
					}
					AbstractCall assignmentCreation2 = f2.assignmentCreationCoveringEntireStatement();
					if(assignmentCreation2 != null) {
						if(assignmentCreation2.actualString().equals(creationCoveringTheEntireStatement1.actualString())) {
							returnMatch2 = true;
							break;
						}
					}
				}
			}
			if(!returnMatch2) {
				for(String objectCreation1 : creationMap1.keySet()) {
					for(AbstractCall creation1 : creationMap1.get(objectCreation1)) {
						if(creationCoveringTheEntireStatement1 != null && 
								creationCoveringTheEntireStatement1.getLocationInfo().equals(creation1.getLocationInfo())) {
							creations1.remove(objectCreation1);
						}
						if(creation1 instanceof ObjectCreation && ((ObjectCreation)creation1).getAnonymousClassDeclaration() != null) {
							creations1.remove(objectCreation1);
						}
					}
				}
			}
			if(variableReturn1 && creationCoveringTheEntireStatement2 != null) {
				for(AbstractCodeFragment f1 : replacementInfo.getStatements1()) {
					if(f1.getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration1 = f1.getVariableDeclarations().get(0);
						if(declaration1.getVariableName().equals(statement1.getVariables().get(0).getString()) &&
								declaration1.getInitializer() != null) {
							if(declaration1.getInitializer().getString().equals(creationCoveringTheEntireStatement2.actualString())) {
								returnMatch1 = true;
								break;
							}
						}
					}
					AbstractCall assignmentCreation1 = f1.assignmentCreationCoveringEntireStatement();
					if(assignmentCreation1 != null) {
						if(assignmentCreation1.actualString().equals(creationCoveringTheEntireStatement2.actualString())) {
							returnMatch1 = true;
							break;
						}
					}
				}
			}
			if(!returnMatch1) {
				for(String objectCreation2 : creationMap2.keySet()) {
					for(AbstractCall creation2 : creationMap2.get(objectCreation2)) {
						if(creationCoveringTheEntireStatement2 != null &&
								creationCoveringTheEntireStatement2.getLocationInfo().equals(creation2.getLocationInfo())) {
							creations2.remove(objectCreation2);
						}
						if(creation2 instanceof ObjectCreation && ((ObjectCreation)creation2).getAnonymousClassDeclaration() != null) {
							creations2.remove(objectCreation2);
						}
					}
				}
			}
		}

		private void findTypeAndOperatorReplacements() throws RefactoringMinerTimedOutException {
			removeCommonElements(textBlocks1, textBlocks2);
			
			//perform type replacements
			findReplacements(types1, types2, replacementInfo, ReplacementType.TYPE, container1, container2, classDiff);
	
			if(statement1.getLocationInfo().getCodeElementType().equals(statement2.getLocationInfo().getCodeElementType())) {
				findReplacements(parenthesizedExpressions1, variables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_PARENTHESIZED_EXPRESSION, container1, container2, classDiff);
				findReplacements(variables1, parenthesizedExpressions2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_PARENTHESIZED_EXPRESSION, container1, container2, classDiff);
			}
			if(statement1.getLocationInfo().getCodeElementType().equals(statement2.getLocationInfo().getCodeElementType())) {
				Set<String> infixExpressions1 = convertToStringSet(statement1.getInfixExpressions());
				String infixExpressionCoveringTheEntireFragment = statement1.infixExpressionCoveringTheEntireFragment();
				if(infixExpressionCoveringTheEntireFragment != null) {
					boolean skip = false;
					if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) || statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.WHILE_STATEMENT)) {
						if(infixExpressionCoveringTheEntireFragment.contains(LANG1.OR) || infixExpressionCoveringTheEntireFragment.contains(LANG1.AND) ||
								infixExpressionCoveringTheEntireFragment.contains(" ||\n") || infixExpressionCoveringTheEntireFragment.contains(" &&\n") ||
								conditionExtractedToVariable(statement1, statement2, container2)) {
							skip = true;
						}
					}
					if(!skip) {
						infixExpressions1.remove(infixExpressionCoveringTheEntireFragment);
					}
				}
				Set<String> infixExpressions2 = convertToStringSet(statement2.getInfixExpressions());
				Set<String> tmpVariables2 = new LinkedHashSet<>(variables2);
				Set<String> variablesToBeRemoved = new LinkedHashSet<String>();
				for(String infix : infixExpressions2) {
					for(String variable : tmpVariables2) {
						if(ReplacementUtil.contains(infix, variable) &&
								(infix.contains(variable + " > ") || infix.contains(variable + " < ") || infix.contains(variable + " + ") ||
										infix.contains(variable + " >= ") || infix.contains(variable + " <= ") ||
										infix.contains(variable + " != ") || infix.contains(variable + " == "))) {
							variablesToBeRemoved.add(variable);
						}
					}
				}
				tmpVariables2.removeAll(variablesToBeRemoved);
				infixExpressions2.remove(statement2.infixExpressionCoveringTheEntireFragment());
				removeCommonElements(infixExpressions1, infixExpressions2);
				
				if(infixExpressions1.size() != infixExpressions2.size()) {
					List<String> infixExpressions1AsList = new ArrayList<>(infixExpressions1);
					Collections.reverse(infixExpressions1AsList);
					Set<String> reverseInfixExpressions1 = new LinkedHashSet<String>(infixExpressions1AsList);
					findReplacements(reverseInfixExpressions1, tmpVariables2, replacementInfo, ReplacementType.INFIX_EXPRESSION, container1, container2, classDiff);
				}
			}
			//perform operator replacements
			findReplacements(infixOperators1, infixOperators2, replacementInfo, ReplacementType.INFIX_OPERATOR, container1, container2, classDiff);
			
			//apply existing replacements on method invocations
			for(String methodInvocation1 : methodInvocations1) {
				String temp = new String(methodInvocation1);
				for(Replacement replacement : replacementInfo.getReplacements()) {
					if(!replacement.getBefore().equals(methodInvocation1) || operationBodyMapper.getParentMapper() != null)
						temp = ReplacementUtil.performReplacement(temp, replacement.getBefore(), replacement.getAfter());
				}
				if(!temp.equals(methodInvocation1)) {
					variablesAndMethodInvocations1.add(temp);
					methodInvocationMap1.put(temp, methodInvocationMap1.get(methodInvocation1));
				}
			}
			//add updated method invocation to the original list of invocations
			methodInvocations1.addAll(variablesAndMethodInvocations1);
			variablesAndMethodInvocations1.addAll(methodInvocations1);
			variablesAndMethodInvocations1.addAll(variables1);
			//perform creation replacements
			findReplacements(creations1, creations2, replacementInfo, ReplacementType.CLASS_INSTANCE_CREATION, container1, container2, classDiff);
			//a creation of the same type has its arguments replaced one by one, when they explain the whole replacement,
			//i.e., name -> fieldName in LeakReference(STATIC_FIELD, name, stringValue) -> LeakReference(STATIC_FIELD, fieldName, hydratedClass.record.staticFields[index].value)
			for(Replacement replacement : replacementInfo.getReplacements(ReplacementType.CLASS_INSTANCE_CREATION)) {
				if(creationMap1.containsKey(replacement.getBefore()) && creationMap2.containsKey(replacement.getAfter())) {
					Set<Replacement> argumentReplacements = argumentReplacements(creationMap1.get(replacement.getBefore()).get(0), creationMap2.get(replacement.getAfter()).get(0));
					if(argumentReplacements != null) {
						replacementInfo.removeReplacements(Set.of(replacement));
						replacementInfo.addReplacements(argumentReplacements);
					}
				}
			}
		}

		private Set<Replacement> argumentReplacements(AbstractCall creation1, AbstractCall creation2) {
			if(!creation1.identicalName(creation2) || creation1.arguments().size() != creation2.arguments().size() || creation1.arguments().size() == 0) {
				return null;
			}
			Set<Replacement> replacements = new LinkedHashSet<Replacement>();
			String temp = creation1.actualString();
			for(int i=0; i<creation1.arguments().size(); i++) {
				String argument1 = creation1.arguments().get(i);
				String argument2 = creation2.arguments().get(i);
				if(!argument1.equals(argument2)) {
					temp = ReplacementUtil.performReplacement(temp, argument1, argument2);
					if(variables1.contains(argument1) && variables2.contains(argument2)) {
						replacements.add(new Replacement(argument1, argument2, ReplacementType.VARIABLE_NAME));
					}
					else if(variables1.contains(argument1) && methodInvocationMap2.containsKey(argument2)) {
						replacements.add(new VariableReplacementWithMethodInvocation(argument1, argument2, methodInvocationMap2.get(argument2).get(0), Direction.VARIABLE_TO_INVOCATION));
					}
					else if(methodInvocationMap1.containsKey(argument1) && variables2.contains(argument2)) {
						replacements.add(new VariableReplacementWithMethodInvocation(argument1, argument2, methodInvocationMap1.get(argument1).get(0), Direction.INVOCATION_TO_VARIABLE));
					}
					else if(methodInvocationMap1.containsKey(argument1) && methodInvocationMap2.containsKey(argument2)) {
						replacements.add(new MethodInvocationReplacement(argument1, argument2, methodInvocationMap1.get(argument1).get(0), methodInvocationMap2.get(argument2).get(0), ReplacementType.METHOD_INVOCATION));
					}
					else if((variables1.contains(argument1) && stringLiterals2.contains(argument2)) || (stringLiterals1.contains(argument1) && variables2.contains(argument2))) {
						replacements.add(new Replacement(argument1, argument2, ReplacementType.VARIABLE_REPLACED_WITH_STRING_LITERAL));
					}
					else if((variables1.contains(argument1) && numberLiterals2.contains(argument2)) || (numberLiterals1.contains(argument1) && variables2.contains(argument2))) {
						replacements.add(new Replacement(argument1, argument2, ReplacementType.VARIABLE_REPLACED_WITH_NUMBER_LITERAL));
					}
					else if((variables1.contains(argument1) && argument2.equals(LANG2.NULL)) || (argument1.equals(LANG1.NULL) && variables2.contains(argument2))) {
						replacements.add(new Replacement(argument1, argument2, ReplacementType.VARIABLE_REPLACED_WITH_NULL_LITERAL));
					}
					else if(stringLiterals1.contains(argument1) && stringLiterals2.contains(argument2)) {
						replacements.add(new Replacement(argument1, argument2, ReplacementType.STRING_LITERAL));
					}
					else if(numberLiterals1.contains(argument1) && numberLiterals2.contains(argument2)) {
						replacements.add(new Replacement(argument1, argument2, ReplacementType.NUMBER_LITERAL));
					}
					else {
						replacements.add(new Replacement(argument1, argument2, ReplacementType.ARGUMENT));
					}
				}
			}
			return temp.equals(creation2.actualString()) ? replacements : null;
		}

		//the creations within a call extracted to a variable of the second statement are replaced with the call as a whole, not with the variable,
		//i.e., sql.Identifier(name) in admin.execute(sql.SQL("CREATE DATABASE {}").format(sql.Identifier(name))) -> admin.execute(query),
		//where query = sql.SQL("CREATE DATABASE {}").format(sql.Identifier(name))
		//a statement declaring a variable whose initializer starts the first statement and whose name starts the second statement
		private boolean overlappingExtractVariable() {
			for(AbstractCodeFragment fragment2 : replacementInfo.getStatements2()) {
				if(fragment2.getVariableDeclarations().size() > 0) {
					VariableDeclaration variableDeclaration = fragment2.getVariableDeclarations().get(0);
					AbstractExpression initializer = variableDeclaration.getInitializer();
					if(initializer != null && statement1.getString().startsWith(initializer.getString()) && statement2.getString().startsWith(variableDeclaration.getVariableName())) {
						return true;
					}
				}
			}
			return false;
		}

		private Set<String> creationsNotNestedInExtractedCall(Set<String> creations) {
			if(creations.isEmpty()) {
				return creations;
			}
			Set<String> extractedCalls = new LinkedHashSet<>();
			for(AbstractCodeFragment fragment2 : replacementInfo.getStatements2()) {
				for(VariableDeclaration declaration : fragment2.getVariableDeclarations()) {
					if(declaration.getInitializer() != null && variables2.contains(declaration.getVariableName()) &&
							methodInvocations1.contains(declaration.getInitializer().getString())) {
						extractedCalls.add(declaration.getInitializer().getString());
					}
				}
			}
			if(extractedCalls.isEmpty()) {
				return creations;
			}
			Set<String> filtered = new LinkedHashSet<>();
			for(String creation : creations) {
				boolean nested = false;
				for(String call : extractedCalls) {
					if(!call.equals(creation) && call.contains(creation)) {
						nested = true;
						break;
					}
				}
				if(!nested) {
					filtered.add(creation);
				}
			}
			return filtered;
		}

		//the variables and calls that were only inside a lambda replaced with a variable are replaced along with it, i.e., engine_state in
		//move || ClosureEval::new(engine_state, stack, closure.clone()) replaced with closure_eval (nushell cfeea823)
		private void removeVariablesAndCallsOfReplacedLambdas() {
			for(Replacement replacement : replacementInfo.getReplacements(ReplacementType.VARIABLE_REPLACED_WITH_LAMBDA)) {
				variablesAndMethodInvocations1.removeIf(s -> replacement.getBefore().contains(s) && !replacementInfo.getArgumentizedString1().contains(s));
			}
		}

		private Set<Replacement> findVariableAndCallReplacements() throws RefactoringMinerTimedOutException {
			for(String s : variables1) {
				if(statement1.getString().startsWith(s + LANG1.ASSIGNMENT)) {
					variablesToBeConsidered1.remove(s);
				}
			}
			findReplacements(creations1, convertLambdasToStringSet(lambdas2), replacementInfo, ReplacementType.CLASS_INSTANCE_CREATION_REPLACED_WITH_LAMBDA, container1, container2, classDiff);
			findReplacements(variablesToBeConsidered1, withScopeFunctionsOnReceiver(statement2, creations2, creationMap2), replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_CLASS_INSTANCE_CREATION, container1, container2, classDiff);
			findReplacements(creationsNotNestedInExtractedCall(withScopeFunctionsOnReceiver(statement1, creations1, creationMap1)), variables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_CLASS_INSTANCE_CREATION, container1, container2, classDiff);
			findReplacements(variables1, convertLambdasToStringSet(lambdas2), replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_LAMBDA, container1, container2, classDiff);
			findReplacements(convertLambdasToStringSet(lambdas1), variables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_LAMBDA, container1, container2, classDiff);
			removeVariablesAndCallsOfReplacedLambdas();
			if(statement1.getString().startsWith(LANG1.THROW_SPACE) && statement2.getString().startsWith(LANG2.THROW_SPACE) && creationCoveringTheEntireStatement2 != null && creations2.isEmpty()) {
				findReplacements(variables1, Set.of(creationCoveringTheEntireStatement2.actualString()), replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_CLASS_INSTANCE_CREATION, container1, container2, classDiff);
			}
			if(charLiterals1.size() > 0 && charLiterals2.isEmpty() && stringLiterals2.size() > 0) {
				findReplacements(charLiterals1, stringLiterals2, replacementInfo, ReplacementType.STRING_LITERAL_REPLACED_WITH_CHAR_LITERAL, container1, container2, classDiff);
			}
			if(charLiterals2.size() > 0 && charLiterals1.isEmpty() && stringLiterals1.size() > 0) {
				findReplacements(stringLiterals1, charLiterals2, replacementInfo, ReplacementType.STRING_LITERAL_REPLACED_WITH_CHAR_LITERAL, container1, container2, classDiff);
			}
			if(variablesAndMethodInvocations1.size() > MAXIMUM_NUMBER_OF_COMPARED_STRINGS || variablesAndMethodInvocations2.size() > MAXIMUM_NUMBER_OF_COMPARED_STRINGS) {
				return null;
			}
			if (replacementInfo.getRawDistance() > 0) {
				for(String s1 : variablesAndMethodInvocations1) {
					TreeMap<Double, Replacement> replacementMap = new TreeMap<Double, Replacement>();
					int minDistance = replacementInfo.getRawDistance();
					for(String s2 : variablesAndMethodInvocations2) {
						if(Thread.interrupted()) {
							throw new RefactoringMinerTimedOutException();
						}
						String temp = ReplacementUtil.performReplacement(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(), s1, s2, LANG1, LANG2);
						int distanceRaw = StringDistance.editDistance(temp, replacementInfo.getArgumentizedString2(), minDistance);
						boolean prefixMatch = false;
						if(distanceRaw == -1 && replacementInfo.getArgumentizedString2().endsWith(")" + LANG2.STATEMENT_TERMINATION)) {
							String prefix2 = replacementInfo.getArgumentizedString2().substring(0, replacementInfo.getArgumentizedString2().length() - 1 - LANG2.STATEMENT_TERMINATION.length());
							if(temp.startsWith(prefix2)) {
								prefixMatch = true;
							}
						}
						boolean typeContainsVariableName = false;
						//not when statement2 assigns the variable statement1 declares, i.e., Map<..,NodeResources> resources = e; -> resources = e'; (drill 2800c579)
						if(variableDeclarations1.size() > 0 && !s1.equals(s2) &&
								!(s2.equals(variableDeclarations1.get(0).getVariableName()) && statement2.getString().startsWith(s2 + LANG2.ASSIGNMENT))) {
							VariableDeclaration variableDeclaration = variableDeclarations1.get(0);
							UMLType variableType = variableDeclaration.getType();
							if(variableType != null) {
								String typeTolowerCase = variableType.toString().toLowerCase();
								if(typeTolowerCase.contains(variableDeclaration.getVariableName().toLowerCase()) &&	typeTolowerCase.contains(s2.toLowerCase())) {
									typeContainsVariableName = true;
								}
								if(!typeContainsVariableName && statement1.getString().contains(s1 + LANG1.ASSIGNMENT) && statement2.getString().contains(s2 + LANG2.ASSIGNMENT)) {
									String[] tokens1 = LeafType.splitCamelCase(variableType.toString());
									String[] tokens2 = LeafType.splitCamelCase(s2);
									int commonTokens = 0;
									for(String token1 : tokens1) {
										for(String token2 : tokens2) {
											if(token1.toLowerCase().equals(token2.toLowerCase()) || 
													token1.toLowerCase().startsWith(token2.toLowerCase()) ||
													token2.toLowerCase().startsWith(token1.toLowerCase())) {
												commonTokens++;
											}
										}
									}
									if(commonTokens > 1) {
										typeContainsVariableName = true;
									}
								}
							}
						}
						//countInstances is evaluated last, because it is more expensive than the other conditions, and at most once
						int instances = -1;
						if(distanceRaw == -1 && (typeContainsVariableName || prefixMatch || (instances = ReplacementUtil.countInstances(temp, s2)) > 1)) {
							distanceRaw = StringDistance.editDistance(temp, replacementInfo.getArgumentizedString2());
						}
						boolean allowReplacementIncreasingDistance = (!s1.equals(s2) && Math.abs(s1.length() - s2.length()) == Math.abs(distanceRaw - minDistance) && (instances != -1 ? instances : ReplacementUtil.countInstances(temp, s2)) > 1) || typeContainsVariableName || prefixMatch;
						if(distanceRaw >= 0 && (distanceRaw < replacementInfo.getRawDistance() || allowReplacementIncreasingDistance)) {
							minDistance = distanceRaw;
							Replacement replacement = null;
							if(variables1.contains(s1) && variables2.contains(s2) && variablesStartWithSameCase(s1, s2, container1, container2, replacementInfo, LANG1, LANG2)) {
								replacement = new Replacement(s1, s2, ReplacementType.VARIABLE_NAME);
								if(s1.startsWith("(") && s2.startsWith("(") && s1.contains(")") && s2.contains(")")) {
									String prefix1 = s1.substring(0, s1.indexOf(")")+1);
									String prefix2 = s2.substring(0, s2.indexOf(")")+1);
									if(prefix1.equals(prefix2)) {
										String suffix1 = s1.substring(prefix1.length(), s1.length());
										String suffix2 = s2.substring(prefix2.length(), s2.length());
										replacement = new Replacement(suffix1, suffix2, ReplacementType.VARIABLE_NAME);
									}
								}
								VariableDeclaration v1 = statement1.searchVariableDeclaration(s1);
								if(v1 == null && container1 != null) {
									for(VariableDeclaration declaration : container1.getParameterDeclarationList()) {
										if(declaration.getVariableName().equals(s1)) {
											v1 = declaration;
											break;
										}
									}
								}
								VariableDeclaration v2 = statement2.searchVariableDeclaration(s2);
								if(v2 == null && container2 != null) {
									for(VariableDeclaration declaration : container2.getParameterDeclarationList()) {
										if(declaration.getVariableName().equals(s2)) {
											v2 = declaration;
											break;
										}
									}
								}
								if(unrelatedDeclarators(statement1, statement2, v1, v2)) {
									replacement = null;
								}
								else if(!betweenSameComments && (inconsistentVariableMappingCount(statement1, statement2, v1, v2, mappings) > 1 || mappingsForStatementsInScope(statement1, statement2, v1, v2, mappings) == 0 ||
										(v2 != null && passedToAnotherParameter(s1, s2, v1, parameterToArgumentMap, operationBodyMapper))) &&
										!existsVariableDeclarationForV2InitializedWithV1(v1, v2, replacementInfo) && !existsVariableDeclarationForV1InitializedWithV2(v1, v2, replacementInfo) &&
										!isExtractedVariable(v2, mappings) && !containsRightHandSideReplacementWithAppendChange(statement1, statement2, replacementInfo, replacement) &&
										container2 != null && container2.loopWithVariables(v1.getVariableName(), v2.getVariableName()) == null) {
									replacement = null;
								}
							}
							else if(variables1.contains(s1) && methodInvocations2.contains(s2)) {
								//not a call that statement1 has too, i.e., doc.diagnostics() (helix e42c1e7d)
								if(!methodInvocations1.contains(s2)) {
									AbstractCall invokedOperationAfter = methodInvocationMap2.get(s2).get(0);
									replacement = new VariableReplacementWithMethodInvocation(s1, s2, invokedOperationAfter, Direction.VARIABLE_TO_INVOCATION);
								}
							}
							else if(methodInvocations1.contains(s1) && methodInvocations2.contains(s2)) {
								AbstractCall invokedOperationBefore = methodInvocationMap1.get(s1).get(0);
								AbstractCall invokedOperationAfter = methodInvocationMap2.get(s2).get(0);
								if(invokedOperationBefore.compatibleExpression(invokedOperationAfter)) {
									if(invokedOperationBefore.identicalExpression(invokedOperationAfter) && invokedOperationBefore.equalArguments(invokedOperationAfter)) {
										replacement = new MethodInvocationReplacement(s1, s2, invokedOperationBefore, invokedOperationAfter, ReplacementType.METHOD_INVOCATION_NAME);
									}
									else {
										replacement = new MethodInvocationReplacement(s1, s2, invokedOperationBefore, invokedOperationAfter, ReplacementType.METHOD_INVOCATION);
									}
								}
							}
							else if(methodInvocations1.contains(s1) && variables2.contains(s2)) {
								AbstractCall invokedOperationBefore = methodInvocationMap1.get(s1).get(0);
								replacement = new VariableReplacementWithMethodInvocation(s1, s2, invokedOperationBefore, Direction.INVOCATION_TO_VARIABLE);
							}
							if(replacement != null) {
								double distancenormalized = (double)distanceRaw/(double)Math.max(temp.length(), replacementInfo.getArgumentizedString2().length());
								replacementMap.put(distancenormalized, replacement);
							}
							if(distanceRaw == 0 && !replacementInfo.getReplacements().isEmpty()) {
								break;
							}
						}
					}
					if(!replacementMap.isEmpty()) {
						Replacement replacement = replacementMap.firstEntry().getValue();
						if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
								invocationCoveringTheEntireStatement1.methodNameContainsArgumentName() &&
								invocationCoveringTheEntireStatement2.methodNameContainsArgumentName() &&
								replacement.getType().equals(ReplacementType.VARIABLE_NAME)) {
							for(Replacement r : replacementMap.values()) {
								if(!replacement.equals(r) && r.getType().equals(ReplacementType.VARIABLE_NAME) &&
										invocationCoveringTheEntireStatement1.getName().toLowerCase().endsWith(r.getBefore().toLowerCase()) &&
										invocationCoveringTheEntireStatement2.getName().toLowerCase().endsWith(r.getAfter().toLowerCase())) {
									replacement = r;
									break;
								}
							}
						}
						replacementInfo.addReplacement(replacement);
						replacementInfo.setArgumentizedString1(ReplacementUtil.performReplacement(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(), replacement.getBefore(), replacement.getAfter(), LANG1, LANG2));
						if(replacementMap.firstEntry().getKey() == 0) {
							break;
						}
					}
				}
			}
			if(replacementInfo.getReplacements().size() > 0 && replacementInfo.getReplacements(ReplacementType.VARIABLE_NAME).size() == 0) {
				boolean atLeastOneUpperCaseVariable1 = false;
				for(String variable1 : variables1) {
					if(variable1.length() > 0 && Character.isUpperCase(variable1.charAt(0))) {
						boolean foundInReplacement = false;
						for(Replacement r : replacementInfo.getReplacements()) {
							if(r.getBefore().contains(variable1) && !r.getBefore().equals(variable1)) {
								foundInReplacement = true;
							}
						}
						if(!foundInReplacement) {
							atLeastOneUpperCaseVariable1 = true;
						}
					}
				}
				boolean atLeastOneUpperCaseVariable2 = false;
				for(String variable2 : variables2) {
					if(variable2.length() > 0 && Character.isUpperCase(variable2.charAt(0))) {
						boolean foundInReplacement = false;
						for(Replacement r : replacementInfo.getReplacements()) {
							if(r.getAfter().contains(variable2) && !r.getAfter().equals(variable2)) {
								foundInReplacement = true;
							}
						}
						if(!foundInReplacement) {
							atLeastOneUpperCaseVariable2 = true;
						}
					}
				}
				if(atLeastOneUpperCaseVariable1 != atLeastOneUpperCaseVariable2) {
					findReplacements(variables1, variables2, replacementInfo, ReplacementType.VARIABLE_NAME, container1, container2, classDiff);
				}
			}
			findReplacements(parenthesizedExpressions1, parenthesizedExpressions2, replacementInfo, ReplacementType.PARENTHESIZED_EXPRESSION, container1, container2, classDiff);
			
			//perform literal replacements
			if(textBlocks1.size() == textBlocks2.size()) {
				Iterator<String> it1 = textBlocks1.iterator();
				Iterator<String> it2 = textBlocks2.iterator();
				while(it1.hasNext() && it2.hasNext()) {
					String s1 = it1.next();
					String s2 = it2.next();
					String strippedText1 = Arrays.stream(s1.split("\\R"))
							.map(String::stripLeading)
							.collect(Collectors.joining("\n"));
					String strippedText2 = Arrays.stream(s2.split("\\R"))
							.map(String::stripLeading)
							.collect(Collectors.joining("\n"));
					if(strippedText1.equals(strippedText2)) {
						Replacement replacement = new Replacement(s1, s2, ReplacementType.TEXT_BLOCK);
						replacementInfo.addReplacement(replacement);
						replacementInfo.setArgumentizedString1(ReplacementUtil.performReplacement(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(), replacement.getBefore(), replacement.getAfter(), LANG1, LANG2));
					}
				}
			}
			//the whole initializers of two attributes are string literals, i.e., "DURATION_MILLIS" -> "EVENT_BYTES" in private const val EVENT_BYTES = "EVENT_BYTES"
			//of leakcanary 34d50237, where the literal is replaced although no special character follows or precedes it
			if(container1 instanceof UMLAttribute && container2 instanceof UMLAttribute && stringLiterals1.size() == 1 && stringLiterals2.size() == 1) {
				String literal1 = stringLiterals1.iterator().next();
				String literal2 = stringLiterals2.iterator().next();
				if(replacementInfo.getArgumentizedString1().equals(literal1) && replacementInfo.getArgumentizedString2().equals(literal2)) {
					replacementInfo.addReplacement(new Replacement(literal1, literal2, ReplacementType.STRING_LITERAL));
					replacementInfo.setArgumentizedString1(literal2);
				}
			}
			findReplacements(stringLiterals1, stringLiterals2, replacementInfo, ReplacementType.STRING_LITERAL, container1, container2, classDiff);
			findReplacements(charLiterals1, charLiterals2, replacementInfo, ReplacementType.CHAR_LITERAL, container1, container2, classDiff);
			findReplacements(numberLiterals1, numberLiterals2, replacementInfo, ReplacementType.NUMBER_LITERAL, container1, container2, classDiff);
			if(!statement1.containsInitializerOfVariableDeclaration(numberLiterals1) && !statement2.containsInitializerOfVariableDeclaration(variables2) &&
					(!statement1.getString().endsWith(LANG1.ASSIGNMENT + "0" + LANG1.STATEMENT_TERMINATION) || (statement1.getString().endsWith(LANG1.ASSIGNMENT + "0" + LANG1.STATEMENT_TERMINATION) && statement2.getString().endsWith(".length" + LANG2.STATEMENT_TERMINATION)))) {
				findReplacements(numberLiterals1, variables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_NUMBER_LITERAL, container1, container2, classDiff);
				if(variables1.size() > 0 && numberLiterals2.size() > 0 && statement1.getString().contains(LANG1.ASSIGNMENT + variables1.iterator().next()) && statement2.getString().contains(LANG2.ASSIGNMENT + numberLiterals2.iterator().next()) &&
						!statement2.getString().endsWith(LANG2.ASSIGNMENT + numberLiterals2.iterator().next() + LANG2.STATEMENT_TERMINATION)) {
					findReplacements(variables1, numberLiterals2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_NUMBER_LITERAL, container1, container2, classDiff);
				}
			}
			findReplacements(variables1, arrayAccesses2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_ARRAY_ACCESS, container1, container2, classDiff);
			findReplacements(arrayAccesses1, variables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_ARRAY_ACCESS, container1, container2, classDiff);
			return CONTINUE_MATCHING;
		}

		private void findExpressionReplacements() throws RefactoringMinerTimedOutException {
			findReplacements(variablesInitializedWith(variables1, objectLiterals2, container1), objectLiterals2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_OBJECT_LITERAL, container1, container2, classDiff);
			Set<String> initializedVariables2 = variablesInitializedWith(variables2, objectLiterals1, container2);
			if(initializedVariables2.isEmpty() && operationBodyMapper.getCallSiteOperation() != null && operationBodyMapper.getParameterToArgumentMap2().isPresent() &&
					operationBodyMapper.getParameterToArgumentMap2().get().size() > 0) {
				//the arguments replacing the parameters of the extracted method are variables of the call site, i.e., setup(location) in setup(coords) { mock({ coords }); }
				Set<String> arguments2 = new LinkedHashSet<>(variables2);
				arguments2.retainAll(operationBodyMapper.getParameterToArgumentMap2().get().values());
				//the call can be in a lambda of the call site, i.e., in the test it('...', () => {...}) of a test suite
				AbstractCall call = operationBodyMapper.getOperationInvocation();
				VariableDeclarationContainer callContainer = call != null && call.getContainer() instanceof LambdaExpressionObject lambda ? lambda : operationBodyMapper.getCallSiteOperation();
				initializedVariables2 = variablesInitializedWith(arguments2, objectLiterals1, callContainer);
			}
			findReplacements(objectLiterals1, initializedVariables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_OBJECT_LITERAL, container1, container2, classDiff);
			
			findReplacements(methodInvocations1, arrayAccesses2, replacementInfo, ReplacementType.ARRAY_ACCESS_REPLACED_WITH_METHOD_INVOCATION, container1, container2, classDiff);
			findReplacements(arrayAccesses1, methodInvocations2, replacementInfo, ReplacementType.ARRAY_ACCESS_REPLACED_WITH_METHOD_INVOCATION, container1, container2, classDiff);
			//the element is replaced by a property of the call result, i.e., leakTrace.elements[elementIndex(position - 1)] -> leakTrace.referencePath.last().originObject
			if(!arrayAccesses2.isEmpty()) {
				findReplacements(invocationsWithPropertyAccess(methodInvocations1, statement1), arrayAccesses2, replacementInfo, ReplacementType.ARRAY_ACCESS_REPLACED_WITH_METHOD_INVOCATION, container1, container2, classDiff);
			}
			if(!arrayAccesses1.isEmpty()) {
				findReplacements(arrayAccesses1, invocationsWithPropertyAccess(methodInvocations2, statement2), replacementInfo, ReplacementType.ARRAY_ACCESS_REPLACED_WITH_METHOD_INVOCATION, container1, container2, classDiff);
			}
			
			findReplacements(variables1, prefixExpressions2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_PREFIX_EXPRESSION, container1, container2, classDiff);
			findReplacements(prefixExpressions1, variables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_PREFIX_EXPRESSION, container1, container2, classDiff);
			if(prefixExpressions1.size() == 1 && prefixExpressions1.iterator().next().startsWith(LANG1.NOT) && booleanLiterals1.isEmpty()) {
				findReplacements(prefixExpressions1, booleanLiterals2, replacementInfo, ReplacementType.BOOLEAN_REPLACED_WITH_PREFIX_EXPRESSION, container1, container2, classDiff);
			}
			if(prefixExpressions2.size() == 1 && prefixExpressions2.iterator().next().startsWith(LANG2.NOT) && booleanLiterals2.isEmpty()) {
				findReplacements(booleanLiterals1, prefixExpressions2, replacementInfo, ReplacementType.BOOLEAN_REPLACED_WITH_PREFIX_EXPRESSION, container1, container2, classDiff);
			}
			if(statement2.getThisExpressions().size() > 0 && !statement2.getString().equals(LANG2.RETURN_THIS)) {
				findReplacements(variables1, Set.of(LANG2.THIS), replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_THIS_EXPRESSION, container1, container2, classDiff);
			}
			if(statement1.getThisExpressions().size() > 0 && !statement1.getString().equals(LANG1.RETURN_THIS)) {
				findReplacements(Set.of(LANG1.THIS), variables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_THIS_EXPRESSION, container1, container2, classDiff);
			}
			if(!container1.isGetter() && !container2.isGetter() && !container1.isSetter() && !container2.isSetter()) {
				findReplacements(stringLiterals1, variables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_STRING_LITERAL, container1, container2, classDiff);
				findReplacements(variables1, stringLiterals2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_STRING_LITERAL, container1, container2, classDiff);
				findReplacements(castExpressions1, variables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_CAST_EXPRESSION, container1, container2, classDiff);
				findReplacements(variables1, castExpressions2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_CAST_EXPRESSION, container1, container2, classDiff);
			}
			findReplacements(methodInvocations1, stringLiterals2, replacementInfo, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_STRING_LITERAL, container1, container2, classDiff);
			if(stringLiterals1.size() > 0 && methodInvocationMap2.size() > 0) {
				//the expressions of the literals are searched only for the matching ones, since searching them for every literal is quadratic in the number of literals,
				//i.e., var dictionary = ["aa", "aah", ...] of 80,000 words (compass 51c82b9a)
				for(String stringLiteral1 : stringLiterals1) {
					String value1 = stringLiteral1.startsWith("\"") && stringLiteral1.endsWith("\"") && stringLiteral1.length() > 1 ? stringLiteral1.substring(1, stringLiteral1.length()-1) : stringLiteral1;
					if(!value1.isEmpty()) {
						for(AbstractCall call2 : statement2.getMethodInvocations()) {
							String expression = call2.getExpression();
							if(expression != null && methodInvocations2.contains(call2.actualString())) {
								if(expression.startsWith("\"") && expression.endsWith("\"")) {
									String value2 = expression.substring(1, expression.length()-1);
									if(!value2.isEmpty() && (value1.contains(value2) || value2.contains(value1))) {
										Set<String> set1 = Set.of(stringLiteral1);
										Set<String> set2 = Set.of(call2.actualString());
										findReplacements(set1, set2, replacementInfo, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_STRING_LITERAL, container1, container2, classDiff);
										List<LeafExpression> leafExpressions1 = statement1.findExpression(stringLiteral1);
										List<LeafExpression> leafExpressions2 = statement2.findExpression(expression);
										if(leafExpressions1.size() == leafExpressions2.size()) {
											for(int i=0; i<leafExpressions1.size(); i++) {
												LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), leafExpressions2.get(i), container1, container2);
												replacementInfo.addSubExpressionMapping(leafMapping);
											}
										}
										break;
									}
									else if(value1.endsWith(".") && value2.contains(value1.substring(0, value1.length()-1))) {
										Set<String> set1 = Set.of(stringLiteral1);
										Set<String> set2 = Set.of(call2.actualString());
										findReplacements(set1, set2, replacementInfo, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_STRING_LITERAL, container1, container2, classDiff);
										List<LeafExpression> leafExpressions1 = statement1.findExpression(stringLiteral1);
										List<LeafExpression> leafExpressions2 = statement2.findExpression(expression);
										if(leafExpressions1.size() == leafExpressions2.size()) {
											for(int i=0; i<leafExpressions1.size(); i++) {
												LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), leafExpressions2.get(i), container1, container2);
												replacementInfo.addSubExpressionMapping(leafMapping);
											}
										}
										break;
									}
								}
							}
						}
					}
				}
			}
			if((statement1.getNullLiterals().isEmpty() && !statement2.getNullLiterals().isEmpty()) ||
					bothContainNullInDifferentIndexes(invocationCoveringTheEntireStatement1 != null ? invocationCoveringTheEntireStatement1 : creationCoveringTheEntireStatement1,
							invocationCoveringTheEntireStatement2 != null ? invocationCoveringTheEntireStatement2 : creationCoveringTheEntireStatement2, LANG1, LANG2)) {
				Set<String> nullLiterals2 = Set.of(LANG2.NULL);
				for(String parameter : parameterToArgumentMap.keySet()) { 
					String argument = parameterToArgumentMap.get(parameter); 
					if(!parameter.equals(argument) && variables1.contains(parameter)) {
						variables1.add(argument);
					}
				}
				findReplacements(variables1, nullLiterals2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_NULL_LITERAL, container1, container2, classDiff);
				if(invocationCoveringTheEntireStatement1 != null) {
					String expression = invocationCoveringTheEntireStatement1.getExpression();
					if(expression != null && expression.equals("Optional") && invocationCoveringTheEntireStatement1.getName().equals("empty") &&
							invocationCoveringTheEntireStatement1.arguments().size() == 0) {
						Set<String> invocations1 = new LinkedHashSet<String>();
						invocations1.add(invocationCoveringTheEntireStatement1.actualString());
						findReplacements(invocations1, nullLiterals2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_OPTIONAL_EMPTY, container1, container2, classDiff);
					}
				}
				if(methodInvocations1.contains("Optional.empty()")) {
					findReplacements(methodInvocations1, nullLiterals2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_OPTIONAL_EMPTY, container1, container2, classDiff);
				}
				if(!creations1.isEmpty()) {
					findReplacements(creations1, nullLiterals2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_CREATION, container1, container2, classDiff);
				}
				if(!stringLiterals1.isEmpty()) {
					findReplacements(stringLiterals1, nullLiterals2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_STRING_LITERAL, container1, container2, classDiff);
				}
				if(!typeLiterals1.isEmpty()) {
					findReplacements(typeLiterals1, nullLiterals2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_TYPE_LITERAL, container1, container2, classDiff);
				}
			}
			if((!statement1.getNullLiterals().isEmpty() && statement2.getNullLiterals().isEmpty()) ||
					bothContainNullInDifferentIndexes(invocationCoveringTheEntireStatement1 != null ? invocationCoveringTheEntireStatement1 : creationCoveringTheEntireStatement1,
							invocationCoveringTheEntireStatement2 != null ? invocationCoveringTheEntireStatement2 : creationCoveringTheEntireStatement2, LANG1, LANG2)) {
				Set<String> nullLiterals1 = Set.of(LANG1.NULL);
				for(String parameter : parameterToArgumentMap.keySet()) { 
					String argument = parameterToArgumentMap.get(parameter); 
					if(!parameter.equals(argument) && variables2.contains(parameter)) {
						variables2.add(argument);
					}
				}
				findReplacements(nullLiterals1, variables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_NULL_LITERAL, container1, container2, classDiff);
				if(invocationCoveringTheEntireStatement2 != null) {
					String expression = invocationCoveringTheEntireStatement2.getExpression();
					if(expression != null && expression.equals("Optional") && invocationCoveringTheEntireStatement2.getName().equals("empty") &&
							invocationCoveringTheEntireStatement2.arguments().size() == 0) {
						Set<String> invocations2 = new LinkedHashSet<String>();
						invocations2.add(invocationCoveringTheEntireStatement2.actualString());
						findReplacements(nullLiterals1, invocations2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_OPTIONAL_EMPTY, container1, container2, classDiff);
					}
				}
				if(methodInvocations2.contains("Optional.empty()")) {
					findReplacements(nullLiterals1, methodInvocations2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_OPTIONAL_EMPTY, container1, container2, classDiff);
				}
				if(!creations2.isEmpty()) {
					findReplacements(nullLiterals1, creations2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_CREATION, container1, container2, classDiff);
				}
				if(!stringLiterals2.isEmpty()) {
					findReplacements(nullLiterals1, stringLiterals2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_STRING_LITERAL, container1, container2, classDiff);
				}
				if(!typeLiterals2.isEmpty()) {
					findReplacements(nullLiterals1, typeLiterals2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_TYPE_LITERAL, container1, container2, classDiff);
				}
				if(parentMapper == null && variableDeclarations1.size() > 0 && variableDeclarations2.size() > 0 &&
						variableDeclarations1.get(0).getType() != null && variableDeclarations2.get(0).getType() != null &&
						variableDeclarations1.get(0).getType().equals(variableDeclarations2.get(0).getType()) &&
						statement1.getString().endsWith("=null;\n") && invocationCoveringTheEntireStatement2 != null) {
					findReplacements(nullLiterals1, Set.of(invocationCoveringTheEntireStatement2.actualString()), replacementInfo, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_NULL_LITERAL, container1, container2, classDiff);
				}
			}
		}

		//whether the call with the ternary as its only argument, i.e., f(c ? a : b), has become one branch of the other ternary, i.e., c ? f(a) : b2,
		//with the same condition and the other branch kept or replaced, where reversed means that the call is in the second statement
		private boolean callMovedIntoTernaryBranch(AbstractCall wrappingCall, TernaryOperatorExpression wrappedTernary, TernaryOperatorExpression coveringTernary, boolean reversed) {
			if(wrappingCall == null || wrappingCall.arguments().size() != 1) {
				return false;
			}
			String argument = wrappingCall.arguments().get(0);
			String wrapped = wrappedTernary.getString();
			if(!argument.equals(wrapped) && !argument.equals("(" + wrapped + ")")) {
				return false;
			}
			if(!wrappedTernary.getCondition().getString().equals(coveringTernary.getCondition().getString())) {
				return false;
			}
			return (branchIsWrappingCall(coveringTernary.getThenExpression(), wrappingCall, wrappedTernary.getThenExpression()) &&
					keptOrReplaced(wrappedTernary.getElseExpression(), coveringTernary.getElseExpression(), reversed)) ||
					(branchIsWrappingCall(coveringTernary.getElseExpression(), wrappingCall, wrappedTernary.getElseExpression()) &&
					keptOrReplaced(wrappedTernary.getThenExpression(), coveringTernary.getThenExpression(), reversed));
		}

		//whether the branch is the wrapping call with the corresponding branch of the wrapped ternary as its argument, i.e., f(a)
		private boolean branchIsWrappingCall(AbstractCodeFragment branch, AbstractCall wrappingCall, AbstractCodeFragment wrappedBranch) {
			for(AbstractCall call : branch.getMethodInvocations()) {
				if(call.actualString().equals(branch.getString()) && call.identicalName(wrappingCall) && call.identicalExpression(wrappingCall) &&
						call.arguments().size() == 1 && call.arguments().get(0).equals(wrappedBranch.getString())) {
					return true;
				}
			}
			return false;
		}

		//whether the other branch is the same, or replaced by an earlier replacement, or a literal replaced by another literal, i.e., "unknown" -> null
		private boolean keptOrReplaced(AbstractCodeFragment wrappedBranch, AbstractCodeFragment coveringBranch, boolean reversed) {
			String before = reversed ? coveringBranch.getString() : wrappedBranch.getString();
			String after = reversed ? wrappedBranch.getString() : coveringBranch.getString();
			if(before.equals(after) || (isLiteral(wrappedBranch) && isLiteral(coveringBranch))) {
				return true;
			}
			for(Replacement r : replacementInfo.getReplacements()) {
				if(r.getBefore().equals(before) && r.getAfter().equals(after)) {
					return true;
				}
			}
			return false;
		}

		//whether the expression is a single literal, i.e., "unknown", 0, null or true
		private static boolean isLiteral(AbstractCodeFragment expression) {
			if(expression instanceof AbstractExpression e) {
				List<LeafExpression> literals = new ArrayList<>();
				literals.addAll(e.getStringLiterals());
				literals.addAll(e.getCharLiterals());
				literals.addAll(e.getNumberLiterals());
				literals.addAll(e.getNullLiterals());
				literals.addAll(e.getBooleanLiterals());
				return literals.size() == 1 && literals.get(0).getString().equals(e.getString());
			}
			return false;
		}

		//whether the condition is inverted and the branches are swapped, i.e., x == null ? null : x.get() -> x != null ? x.get() : null,
		//with the replacements of the swapped parts, i.e., null -> x.get(), replaced with the replacement of the condition
		private boolean invertedWithSwappedBranches(TernaryOperatorExpression ternary1, TernaryOperatorExpression ternary2) {
			List<Replacement> renames = replacementInfo.getReplacements(ReplacementType.VARIABLE_NAME);
			if(!equalAfterRenames(ternary1.getThenExpression(), ternary2.getElseExpression(), renames) ||
					!equalAfterRenames(ternary1.getElseExpression(), ternary2.getThenExpression(), renames) ||
					!invertedCondition(ternary1.getCondition(), ternary2.getCondition(), renames)) {
				return false;
			}
			Set<Replacement> crossing = new LinkedHashSet<>();
			for(Replacement r : replacementInfo.getReplacements()) {
				if(!renames.contains(r) && ternary1.getString().contains(r.getBefore()) && ternary2.getString().contains(r.getAfter())) {
					crossing.add(r);
				}
			}
			replacementInfo.removeReplacements(crossing);
			replacementInfo.addReplacement(new Replacement(ternary1.getCondition().getString(), ternary2.getCondition().getString(), ReplacementType.INVERT_CONDITIONAL));
			return true;
		}

		private static boolean equalAfterRenames(AbstractCodeFragment expression1, AbstractCodeFragment expression2, List<Replacement> renames) {
			return expression1.getString().equals(expression2.getString()) || afterRenames(expression1, renames).equals(expression2.getString());
		}

		private static String afterRenames(AbstractCodeFragment expression, List<Replacement> renames) {
			String s = expression.getString();
			for(Replacement r : renames) {
				s = ReplacementUtil.performReplacement(s, r.getBefore(), r.getAfter());
			}
			return s;
		}

		//whether one condition is the negation of the other, i.e., x.isEmpty() -> !x.isEmpty(), or their only comparison is inverted, i.e., x < 3 -> x >= 3
		private boolean invertedCondition(AbstractExpression condition1, AbstractExpression condition2, List<Replacement> renames) {
			String c1 = afterRenames(condition1, renames);
			String c2 = condition2.getString();
			if(c1.equals(LANG1.NOT + "(" + c2 + ")") || c2.equals(LANG2.NOT + "(" + c1 + ")")) {
				return true;
			}
			//the negation belongs only to the first operand of an operator, i.e., !a && b
			if(condition1.getInfixOperators().isEmpty() && condition2.getInfixOperators().isEmpty()) {
				return c1.equals(LANG1.NOT + c2) || c2.equals(LANG2.NOT + c1);
			}
			String comparison = null;
			for(String operator : condition1.getInfixOperators()) {
				if(Constants.inverseComparison(operator) != null) {
					if(comparison != null) {
						return false;
					}
					comparison = operator;
				}
			}
			return comparison != null && !c1.contains(LANG1.AND) && !c1.contains(LANG1.OR) &&
					c1.replace(" " + comparison + " ", " " + Constants.inverseComparison(comparison) + " ").equals(c2);
		}

		//the branch of the conditional expression that is a string literal of the other statement,
		//i.e., expect_value_eq("hello world") -> expect_value_eq(if reparses { "hello world" } else { "hello" }) (nushell de4d33d4)
		private static ReplacementType branchWithStringLiteral(TernaryOperatorExpression ternary, AbstractCodeFragment statement) {
			Set<String> stringLiterals = convertToStringSet(statement.getStringLiterals());
			if(stringLiterals.contains(ternary.getThenExpression().getString())) {
				return ReplacementType.EXPRESSION_REPLACED_WITH_TERNARY_THEN;
			}
			return stringLiterals.contains(ternary.getElseExpression().getString()) ? ReplacementType.EXPRESSION_REPLACED_WITH_TERNARY_ELSE : null;
		}

		private static String branch(TernaryOperatorExpression ternary, ReplacementType type) {
			return type.equals(ReplacementType.EXPRESSION_REPLACED_WITH_TERNARY_THEN) ? ternary.getThenExpression().getString() : ternary.getElseExpression().getString();
		}

		private Set<Replacement> findTernaryAndComprehensionReplacements() throws RefactoringMinerTimedOutException {
			if(statement1.getTernaryOperatorExpressions().isEmpty() && !statement2.getTernaryOperatorExpressions().isEmpty()) {
				for(TernaryOperatorExpression ternary : statement2.getTernaryOperatorExpressions()) {
					ReplacementType type = branchWithStringLiteral(ternary, statement1);
					if(type != null) {
						findReplacements(Set.of(branch(ternary, type)), Set.of(ternary.getExpression()), replacementInfo, type, container1, container2, classDiff);
					}
				}
				if(!statement1.getNullLiterals().isEmpty()) {
					Set<String> nullLiterals1 = new LinkedHashSet<String>();
					nullLiterals1.add(LANG1.NULL);
					Set<String> ternaryExpressions2 = new LinkedHashSet<String>();
					for(TernaryOperatorExpression ternary : statement2.getTernaryOperatorExpressions()) {
						ternaryExpressions2.add(ternary.getExpression());	
					}
					findReplacements(nullLiterals1, ternaryExpressions2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_CONDITIONAL_EXPRESSION, container1, container2, classDiff);
				}
				if(methodInvocations1.size() > methodInvocations2.size() && !containsMethodSignatureOfAnonymousClass(statement1.getString(), LANG1)) {
					Set<String> ternaryExpressions2 = new LinkedHashSet<String>();
					for(TernaryOperatorExpression ternary : statement2.getTernaryOperatorExpressions()) {
						ternaryExpressions2.add(ternary.getExpression());	
					}
					Set<String> newMethodInvocations1 = new LinkedHashSet<>(methodInvocations1);
					if(assignmentInvocationCoveringTheEntireStatement1 != null)
						newMethodInvocations1.remove(assignmentInvocationCoveringTheEntireStatement1.actualString());
					findReplacements(newMethodInvocations1, ternaryExpressions2, replacementInfo, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_CONDITIONAL_EXPRESSION, container1, container2, classDiff);
				}
				Set<String> ternaryExpressions2 = new LinkedHashSet<String>();
				Set<String> tmpVariables1 = new LinkedHashSet<String>();
				for(TernaryOperatorExpression ternary : statement2.getTernaryOperatorExpressions()) {
					List<LeafExpression> thenVariables = ternary.getThenExpression().getVariables();
					List<LeafExpression> elseVariables = ternary.getElseExpression().getVariables();
					if((thenVariables.size() > 0 && ternary.getThenExpression().getExpression().equals(thenVariables.get(0).getString())) ||
							(elseVariables.size() > 0 && ternary.getElseExpression().getString().equals(elseVariables.get(0).getString()))) {
						ternaryExpressions2.add(ternary.getExpression());
						tmpVariables1.addAll(convertToStringSet(ternary.getCondition().getVariables()));
						tmpVariables1.addAll(convertToStringSet(ternary.getThenExpression().getVariables()));
						tmpVariables1.addAll(convertToStringSet(ternary.getElseExpression().getVariables()));
					}
				}
				findReplacements(tmpVariables1, ternaryExpressions2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_CONDITIONAL_EXPRESSION, container1, container2, classDiff);
				if(variableDeclarations1.size() > 0 && variableDeclarations2.size() > 0 && variableDeclarations1.toString().equals(variableDeclarations2.toString()) &&
						variableDeclarations2.get(0).getInitializer() != null && variableDeclarations2.get(0).getInitializer().getString().equals(statement2.getTernaryOperatorExpressions().get(0).getString()) &&
						variableDeclarations1.get(0).getInitializer() != null && variables1.contains(variableDeclarations1.get(0).getInitializer().getString())) {
					findReplacements(variables1, ternaryExpressions2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_CONDITIONAL_EXPRESSION, container1, container2, classDiff);
				}
			}
			else if(!statement1.getTernaryOperatorExpressions().isEmpty() && statement2.getTernaryOperatorExpressions().isEmpty()) {
				for(TernaryOperatorExpression ternary : statement1.getTernaryOperatorExpressions()) {
					ReplacementType type = branchWithStringLiteral(ternary, statement2);
					if(type != null) {
						findReplacements(Set.of(ternary.getExpression()), Set.of(branch(ternary, type)), replacementInfo, type, container1, container2, classDiff);
					}
				}
				if(!statement2.getNullLiterals().isEmpty()) {
					Set<String> nullLiterals2 = new LinkedHashSet<String>();
					nullLiterals2.add(LANG2.NULL);
					Set<String> ternaryExpressions1 = new LinkedHashSet<String>();
					for(TernaryOperatorExpression ternary : statement1.getTernaryOperatorExpressions()) {
						ternaryExpressions1.add(ternary.getExpression());	
					}
					findReplacements(ternaryExpressions1, nullLiterals2, replacementInfo, ReplacementType.NULL_LITERAL_REPLACED_WITH_CONDITIONAL_EXPRESSION, container1, container2, classDiff);
				}
				if(methodInvocations2.size() > methodInvocations1.size() && !containsMethodSignatureOfAnonymousClass(statement2.getString(), LANG2)) {
					Set<String> ternaryExpressions1 = new LinkedHashSet<String>();
					for(TernaryOperatorExpression ternary : statement1.getTernaryOperatorExpressions()) {
						ternaryExpressions1.add(ternary.getExpression());	
					}
					findReplacements(ternaryExpressions1, methodInvocations2, replacementInfo, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_CONDITIONAL_EXPRESSION, container1, container2, classDiff);
				}
				Set<String> ternaryExpressions1 = new LinkedHashSet<String>();
				Set<String> tmpVariables2 = new LinkedHashSet<String>();
				for(TernaryOperatorExpression ternary : statement1.getTernaryOperatorExpressions()) {
					List<LeafExpression> thenVariables = ternary.getThenExpression().getVariables();
					List<LeafExpression> elseVariables = ternary.getElseExpression().getVariables();
					if((thenVariables.size() > 0 && ternary.getThenExpression().getExpression().equals(thenVariables.get(0).getString())) ||
							(elseVariables.size() > 0 && ternary.getElseExpression().getString().equals(elseVariables.get(0).getString()))) {
						ternaryExpressions1.add(ternary.getExpression());
						tmpVariables2.addAll(convertToStringSet(ternary.getCondition().getVariables()));
						tmpVariables2.addAll(convertToStringSet(thenVariables));
						tmpVariables2.addAll(convertToStringSet(elseVariables));
					}
				}
				findReplacements(ternaryExpressions1, tmpVariables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_CONDITIONAL_EXPRESSION, container1, container2, classDiff);
				if(variableDeclarations1.size() > 0 && variableDeclarations2.size() > 0 && variableDeclarations1.toString().equals(variableDeclarations2.toString()) &&
						variableDeclarations1.get(0).getInitializer() != null && variableDeclarations1.get(0).getInitializer().getString().equals(statement1.getTernaryOperatorExpressions().get(0).getString()) &&
						variableDeclarations2.get(0).getInitializer() != null && variables2.contains(variableDeclarations2.get(0).getInitializer().getString())) {
					findReplacements(ternaryExpressions1, variables2, replacementInfo, ReplacementType.VARIABLE_REPLACED_WITH_CONDITIONAL_EXPRESSION, container1, container2, classDiff);
				}
			}
			else if(!statement1.getTernaryOperatorExpressions().isEmpty() && !statement2.getTernaryOperatorExpressions().isEmpty() &&
					statement1.getTernaryOperatorExpressions().size() == statement2.getTernaryOperatorExpressions().size() &&
					statement1.ternaryOperatorCoveringEntireFragment() != null && statement2.ternaryOperatorCoveringEntireFragment() != null &&
					statement1.getAnonymousClassDeclarations().isEmpty() && statement2.getAnonymousClassDeclarations().isEmpty()) {
				TernaryOperatorExpression ternary1 = statement1.getTernaryOperatorExpressions().get(0);
				TernaryOperatorExpression ternary2 = statement2.getTernaryOperatorExpressions().get(0);
				int matches = 0;
				int exactMatches = 0;
				if(ternary1.getCondition().getString().equals(ternary2.getCondition().getString())) {
					matches++;
					exactMatches++;
				}
				if(ternary1.getThenExpression().getString().equals(ternary2.getThenExpression().getString())) {
					matches++;
					exactMatches++;
				}
				else {
					for(Replacement r : replacementInfo.getReplacements()) {
						if(r.getBefore().equals(ternary1.getThenExpression().getString()) || r.getAfter().equals(ternary2.getThenExpression().getString())) {
							matches++;
							break;
						}
					}
				}
				if(ternary1.getElseExpression().getString().equals(ternary2.getElseExpression().getString())) {
					matches++;
					exactMatches++;
				}
				else {
					for(Replacement r : replacementInfo.getReplacements()) {
						if(r.getBefore().equals(ternary1.getElseExpression().getString()) || r.getAfter().equals(ternary2.getElseExpression().getString())) {
							matches++;
							break;
						}
					}
				}
				if(matches == 3) {
					return replacementInfo.getReplacements();
				}
				else if (exactMatches == 2 && !ternary1.getCondition().getString().equals(ternary2.getCondition().getString())) {
					Replacement r = new Replacement(ternary1.getCondition().getString(), ternary2.getCondition().getString(), ReplacementType.VARIABLE_REPLACED_WITH_CONDITIONAL_EXPRESSION);
					replacementInfo.addReplacement(r);
					return replacementInfo.getReplacements();
				}
				else if(invertedWithSwappedBranches(ternary1, ternary2)) {
					return replacementInfo.getReplacements();
				}
			}
			//a call around a ternary moved into one of its branches, i.e., f(c ? a : b) -> c ? f(a) : b2, or the opposite
			if(statement1.getTernaryOperatorExpressions().size() == 1 && statement2.getTernaryOperatorExpressions().size() == 1 &&
					statement1.getAnonymousClassDeclarations().isEmpty() && statement2.getAnonymousClassDeclarations().isEmpty()) {
				TernaryOperatorExpression ternary1 = statement1.getTernaryOperatorExpressions().get(0);
				TernaryOperatorExpression ternary2 = statement2.getTernaryOperatorExpressions().get(0);
				if((statement2.ternaryOperatorCoveringEntireFragment() != null && callMovedIntoTernaryBranch(invocationCoveringTheEntireStatement1, ternary1, ternary2, false)) ||
						(statement1.ternaryOperatorCoveringEntireFragment() != null && callMovedIntoTernaryBranch(invocationCoveringTheEntireStatement2, ternary2, ternary1, true))) {
					String before = statement2.ternaryOperatorCoveringEntireFragment() != null ? invocationCoveringTheEntireStatement1.actualString() : ternary1.getString();
					String after = statement2.ternaryOperatorCoveringEntireFragment() != null ? ternary2.getString() : invocationCoveringTheEntireStatement2.actualString();
					replacementInfo.addReplacement(new Replacement(before, after, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_CONDITIONAL_EXPRESSION));
					return replacementInfo.getReplacements();
				}
			}
			if(!statement1.getComprehensions().isEmpty() && !statement2.getComprehensions().isEmpty() &&
					statement1.getComprehensions().size() == statement2.getComprehensions().size() &&
					statement1.comprehensionCoveringEntireFragment() != null && statement2.comprehensionCoveringEntireFragment() != null &&
					statement1.getAnonymousClassDeclarations().isEmpty() && statement2.getAnonymousClassDeclarations().isEmpty()) {
				ComprehensionExpression comprehension1 = statement1.getComprehensions().get(0);
				ComprehensionExpression comprehension2 = statement2.getComprehensions().get(0);
				int matches = 0;
				int exactMatches = 0;
				if(comprehension1.getExpression() != null && comprehension2.getExpression() != null) {
					if(comprehension1.equalExpression(comprehension2)) {
						matches++;
						exactMatches++;
					}
					else {
						for(Replacement r : replacementInfo.getReplacements()) {
							if(r.getBefore().equals(comprehension1.getExpression().getString()) || r.getAfter().equals(comprehension2.getExpression().getString())) {
								matches++;
								break;
							}
						}
					}
				}
				if(comprehension1.getKeyExpression() != null && comprehension2.getKeyExpression() != null) {
					if(comprehension1.equalKeyExpression(comprehension2)) {
						matches++;
						exactMatches++;
					}
					else {
						for(Replacement r : replacementInfo.getReplacements()) {
							if(r.getBefore().equals(comprehension1.getKeyExpression().getString()) || r.getAfter().equals(comprehension2.getKeyExpression().getString())) {
								matches++;
								break;
							}
						}
					}
				}
				if(comprehension1.getValueExpression() != null && comprehension2.getValueExpression() != null) {
					if(comprehension1.equalValueExpression(comprehension2)) {
						matches++;
						exactMatches++;
					}
					else {
						for(Replacement r : replacementInfo.getReplacements()) {
							if(r.getBefore().equals(comprehension1.getValueExpression().getString()) || r.getAfter().equals(comprehension2.getValueExpression().getString())) {
								matches++;
								break;
							}
						}
					}
				}
				if(matches > 0) {
					if(comprehension1.equalClauses(comprehension2)) {
						return replacementInfo.getReplacements();
					}
					else if(comprehension1.getClauses().size() == comprehension2.getClauses().size()) {
						List<ComprehensionClause> clauses1 = comprehension1.getClauses();
						List<ComprehensionClause> clauses2 = comprehension2.getClauses();
						for(int i=0; i<clauses1.size(); i++) {
							ComprehensionClause clause1 = clauses1.get(i);
							ComprehensionClause clause2 = clauses2.get(i);
							if(!clause1.getString().equals(clause2.getString())) {
								Replacement r = new Replacement(clause1.getString(), clause2.getString(), ReplacementType.COMPREHENSION_CLAUSE);
								replacementInfo.addReplacement(r);
							}
						}
						return replacementInfo.getReplacements();
					}
				}
			}
			if(!statement1.getString().endsWith("=true;\n") && !statement1.getString().endsWith("=false;\n")) {
				findReplacements(booleanLiterals1, arguments2, replacementInfo, ReplacementType.BOOLEAN_REPLACED_WITH_ARGUMENT, container1, container2, classDiff);
				findReplacements(booleanLiterals1, variables2, replacementInfo, ReplacementType.BOOLEAN_REPLACED_WITH_VARIABLE, container1, container2, classDiff);
				if(booleanLiterals1.isEmpty() && statement1.getBooleanLiterals().size() != statement2.getBooleanLiterals().size()) {
					Set<String> literals1 = convertToStringSet(statement1.getBooleanLiterals());
					Set<String> literals2 = convertToStringSet(statement2.getBooleanLiterals());
					if(literals1.equals(literals2) ||
							matchingArgument(literals1, arguments2, invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2) ||
							matchingArgument(literals1, arguments2, creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2)) {
						findReplacements(literals1, arguments2, replacementInfo, ReplacementType.BOOLEAN_REPLACED_WITH_ARGUMENT, container1, container2, classDiff);
					}
					if(literals1.equals(literals2) ||
							matchingArgument(literals1, variables2, invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2) ||
							matchingArgument(literals1, variables2, creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2)) {
						findReplacements(literals1, variables2, replacementInfo, ReplacementType.BOOLEAN_REPLACED_WITH_VARIABLE, container1, container2, classDiff);
					}
				}
			}
			if(!statement2.getString().endsWith("=true;\n") && !statement2.getString().endsWith("=false;\n")) {
				if(statement1.getBooleanLiterals().size() != statement2.getBooleanLiterals().size()) {
					Set<String> literals1 = convertToStringSet(statement1.getBooleanLiterals());
					Set<String> literals2 = convertToStringSet(statement2.getBooleanLiterals());
					if(literals1.equals(literals2) ||
							matchingArgument(arguments1, literals2, invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2) ||
							matchingArgument(arguments1, literals2, creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2)) {
						findReplacements(arguments1, literals2, replacementInfo, ReplacementType.BOOLEAN_REPLACED_WITH_ARGUMENT, container1, container2, classDiff);
					}
					if(literals1.equals(literals2) ||
							matchingArgument(variables1, literals2, invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2) ||
							matchingArgument(variables1, literals2, creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2)) {
						findReplacements(variables1, literals2, replacementInfo, ReplacementType.BOOLEAN_REPLACED_WITH_VARIABLE, container1, container2, classDiff);
					}
				}
			}
			//i.e., selectionToolButton.activeTool = currentToolIsSelect; and selectionToolButton.activeTool = false; (EditorXR 88be3bab)
			boolean sameAssignedVariable = LeafMapping.sameAssignedVariable(statement1, statement2);
			if((statement2.getString().endsWith("true;\n") && statement1.getString().endsWith("Boolean.TRUE;\n")) ||
					(statement2.getString().endsWith("false;\n") && statement1.getString().endsWith("Boolean.FALSE;\n")) || sameAssignedVariable) {
				findReplacements(variables1, booleanLiterals2, replacementInfo, ReplacementType.BOOLEAN_REPLACED_WITH_VARIABLE, container1, container2, classDiff);
			}
			if((statement1.getString().endsWith("true;\n") && statement2.getString().endsWith("Boolean.TRUE;\n")) ||
					(statement1.getString().endsWith("false;\n") && statement2.getString().endsWith("Boolean.FALSE;\n")) || sameAssignedVariable) {
				findReplacements(booleanLiterals1, variables2, replacementInfo, ReplacementType.BOOLEAN_REPLACED_WITH_VARIABLE, container1, container2, classDiff);
			}
			if((statement1.getString().endsWith("true;\n") && statement2.getString().endsWith("false;\n")) ||
					(statement1.getString().endsWith("false;\n") && statement2.getString().endsWith("true;\n"))) {
				findReplacements(booleanLiterals1, booleanLiterals2, replacementInfo, ReplacementType.BOOLEAN_LITERAL, container1, container2, classDiff);
			}
			return CONTINUE_MATCHING;
		}

		private Set<Replacement> findArgumentReplacements() throws RefactoringMinerTimedOutException {
			if(statement1.getString().contains(" != null") || statement1.getString().contains(" == null")) {
				for(String key : methodInvocationMap2.keySet()) {
					List<? extends AbstractCall> calls2 = methodInvocationMap2.get(key);
					for(AbstractCall call : calls2) {
						if(call.getName().equals("isPresent") && call.getExpression() != null) {
							String checkIfNull = call.getExpression() + " == null";
							String checkIfNotNull = call.getExpression() + " != null";
							if(statement1.getString().contains(checkIfNotNull)) {
								Set<String> set1 = Set.of(checkIfNotNull);
								Set<String> set2 = Set.of(call.actualString());
								findReplacements(set1, set2, replacementInfo, ReplacementType.NULL_LITERAL_CHECK_REPLACED_WITH_OPTIONAL_IS_PRESENT_CHECK, container1, container2, classDiff);
							}
							else if(statement1.getString().contains(checkIfNull)) {
								Set<String> set1 = Set.of(checkIfNull);
								Set<String> set2 = Set.of(LANG2.NOT + call.actualString());
								findReplacements(set1, set2, replacementInfo, ReplacementType.NULL_LITERAL_CHECK_REPLACED_WITH_OPTIONAL_IS_PRESENT_CHECK, container1, container2, classDiff);
							}
						}
						else if(call.getName().equals("isEmpty") && call.getExpression() != null) {
							String checkIfNull = call.getExpression() + " == null";
							String checkIfNotNull = call.getExpression() + " != null";
							if(statement1.getString().contains(checkIfNotNull)) {
								Set<String> set1 = Set.of(checkIfNotNull);
								Set<String> set2 = Set.of(LANG2.NOT + call.actualString());
								findReplacements(set1, set2, replacementInfo, ReplacementType.NULL_LITERAL_CHECK_REPLACED_WITH_OPTIONAL_IS_EMPTY_CHECK, container1, container2, classDiff);
							}
							else if(statement1.getString().contains(checkIfNull)) {
								Set<String> set1 = Set.of(checkIfNull);
								Set<String> set2 = Set.of(call.actualString());
								findReplacements(set1, set2, replacementInfo, ReplacementType.NULL_LITERAL_CHECK_REPLACED_WITH_OPTIONAL_IS_EMPTY_CHECK, container1, container2, classDiff);
							}
						}
					}
				}
			}
			if(variableDeclarations1.toString().equals(variableDeclarations2.toString()) && castExpressions1.size() == castExpressions2.size() && castExpressions1.size() > 0) {
				findReplacements(castExpressions1, castExpressions2, replacementInfo, ReplacementType.CAST_EXPRESSION, container1, container2, classDiff);
			}
			if(!argumentsWithIdenticalMethodCalls(arguments1, arguments2, methodInvocations1, methodInvocations2)) {
				boolean anonymousArgument1 = false;
				int lambdaArgumentCount1 = 0;
				for(String s : arguments1) {
					if(containsMethodSignatureOfAnonymousClass(s, LANG1)) {
						anonymousArgument1 = true;
					}
					if(s.contains(LANG1.LAMBDA_ARROW) || s.contains(LANG1.METHOD_REFERENCE)) {
						lambdaArgumentCount1++;
					}
				}
				boolean anonymousArgument2 = false;
				int lambdaArgumentCount2 = 0;
				for(String s : arguments2) {
					if(containsMethodSignatureOfAnonymousClass(s, LANG2)) {
						anonymousArgument2 = true;
					}
					if(s.contains(LANG2.LAMBDA_ARROW) || s.contains(LANG2.METHOD_REFERENCE)) {
						lambdaArgumentCount2++;
					}
				}
				boolean singleAnonymousArgument1 = arguments1.size() == 1 && anonymousArgument1;
				boolean singleAnonymousArgument2 = arguments2.size() == 1 && anonymousArgument2;
				boolean allLambdaArguments1 = arguments1.size() > 0 && arguments1.size() == lambdaArgumentCount1;
				boolean allLambdaArguments2 = arguments2.size() > 0 && arguments2.size() == lambdaArgumentCount2;
				boolean xorLambdaArguments = allLambdaArguments1 ^ allLambdaArguments2;
				if(!singleAnonymousArgument1 && !singleAnonymousArgument2 && !xorLambdaArguments) {
					findReplacements(arguments1, methodInvocations2, replacementInfo, ReplacementType.ARGUMENT_REPLACED_WITH_METHOD_INVOCATION, container1, container2, classDiff);
					findReplacements(methodInvocations1, arguments2, replacementInfo, ReplacementType.ARGUMENT_REPLACED_WITH_METHOD_INVOCATION, container1, container2, classDiff);
					findReplacements(arguments1, arguments2, replacementInfo, ReplacementType.ARGUMENT, container1, container2, classDiff);
				}
			}
			if(parentMapper != null && statement1.getParent() != null && statement2.getParent() != null &&
					statement1.getParent().getLocationInfo().getCodeElementType().equals(statement2.getParent().getLocationInfo().getCodeElementType())) {
				if(statement1.getString().equals(LANG1.RETURN_STATEMENT) && statement2.getString().equals(LANG2.RETURN_NULL)) {
					return replacementInfo.getReplacements();
				}
				else if(statement1.getString().equals(LANG1.RETURN_NULL) && statement2.getString().equals(LANG2.RETURN_STATEMENT)) {
					return replacementInfo.getReplacements();
				}
				if(statement1.getString().equals(LANG1.RETURN_FALSE) && statement2.getString().equals(LANG2.RETURN_NULL)) {
					return replacementInfo.getReplacements();
				}
				else if(statement1.getString().equals(LANG1.RETURN_NULL) && statement2.getString().equals(LANG2.RETURN_FALSE)) {
					return replacementInfo.getReplacements();
				}
			}
			else if(parentMapper == null && statement1.getParent() != null && statement2.getParent() != null &&
					statement1.getParent().getLocationInfo().getCodeElementType().equals(statement2.getParent().getLocationInfo().getCodeElementType())) {
				if(container1 instanceof UMLOperation && container2 instanceof UMLOperation) {
					UMLParameter returnParameter1 = ((UMLOperation)container1).getReturnParameter();
					UMLParameter returnParameter2 = ((UMLOperation)container2).getReturnParameter();
					if(returnParameter1 != null && returnParameter2 != null) {
						UMLType returnType1 = returnParameter1.getType();
						UMLType returnType2 = returnParameter2.getType();
						if(returnType1.getClassType().equals("void") && returnType2.getClassType().equals("boolean")) {
							if(statement1.getString().equals(LANG1.RETURN_STATEMENT) && statement2.getString().equals(LANG2.RETURN_FALSE)) {
								return replacementInfo.getReplacements();
							}
							if(statement1.getString().equals(LANG1.RETURN_STATEMENT) && statement2.getString().equals(LANG2.RETURN_TRUE)) {
								return replacementInfo.getReplacements();
							}
						}
						else if(returnType1.getClassType().equals("boolean") && returnType2.getClassType().equals("void")) {
							if(statement2.getString().equals(LANG2.RETURN_STATEMENT) && statement1.getString().equals(LANG1.RETURN_FALSE)) {
								return replacementInfo.getReplacements();
							}
							if(statement2.getString().equals(LANG2.RETURN_STATEMENT) && statement1.getString().equals(LANG1.RETURN_TRUE)) {
								return replacementInfo.getReplacements();
							}
						}
						if(returnType1.getClassType().equals("void") && !returnType2.getClassType().equals("void")) {
							if(statement1.getString().equals(LANG1.RETURN_STATEMENT) && statement2.getVariables().size() > 0 && statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getVariables().get(0).getString() + LANG2.STATEMENT_TERMINATION)) {
								VariableDeclaration variableDeclaration2 = container2.getVariableDeclaration(statement2.getVariables().get(0).getString());
								if(variableDeclaration2 != null && variableDeclaration2.getType() != null && variableDeclaration2.getType().equals(returnType2)) {
									return replacementInfo.getReplacements();
								}
							}
						}
						else if(!returnType1.getClassType().equals("void") && returnType2.getClassType().equals("void")) {
							if(statement2.getString().equals(LANG2.RETURN_STATEMENT) && statement1.getVariables().size() > 0 && statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getVariables().get(0).getString() + LANG1.STATEMENT_TERMINATION)) {
								VariableDeclaration variableDeclaration1 = container1.getVariableDeclaration(statement1.getVariables().get(0).getString());
								if(variableDeclaration1 != null && variableDeclaration1.getType() != null && variableDeclaration1.getType().equals(returnType1)) {
									return replacementInfo.getReplacements();
								}
							}
						}
						//match break with already matched return
						if(statement1.getString().equals(LANG1.BREAK_STATEMENT)) {
							Set<AbstractCodeMapping> mappingsToBeAdded = new LinkedHashSet<>();
							for(AbstractCodeMapping mapping : mappings) {
								AbstractCodeFragment fragment2 = mapping.getFragment2();
								if(fragment2.getParent() != null && fragment2.getString().startsWith(LANG2.RETURN_SPACE)) {
									CompositeStatementObject parent1 = statement1.getParent();
									CompositeStatementObject parent2 = fragment2.getParent();
									String signature1 = parent1.getSignature();
									String signature2 = parent2.getSignature();
									if(signature1.equals(signature2)) {
										LeafMapping leafMapping = operationBodyMapper.createLeafMapping(statement1, fragment2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
										mappingsToBeAdded.add(leafMapping);
										break;
									}
								}
							}
							for(AbstractCodeMapping mapping : mappingsToBeAdded) {
								operationBodyMapper.addMapping(mapping);
							}
						}
					}
				}
			}
			
			if(variableDeclarations1.size() > 1 && variableDeclarations2.size() > 1) {
				List<String> declarations1 = variableDeclarations1.stream().map(d -> d.toString()).toList();
				List<String> declarations2 = variableDeclarations2.stream().map(d -> d.toString()).toList();
				boolean subset = declarations1.size() != declarations2.size() && (declarations1.containsAll(declarations2) || declarations2.containsAll(declarations1));
				if(subset || sameDeclarationOnlyList(declarations1, declarations2)) {
					Set<Replacement> replacements = processAnonymousAndLambdas(statement1, statement2, parameterToArgumentMap, replacementInfo,
							assignmentInvocationCoveringTheEntireStatement1 != null ? assignmentInvocationCoveringTheEntireStatement1 : assignmentCreationCoveringTheEntireStatement1,
							assignmentInvocationCoveringTheEntireStatement2 != null ? assignmentInvocationCoveringTheEntireStatement2 : assignmentCreationCoveringTheEntireStatement2,
							methodInvocationMap1, methodInvocationMap2,	anonymousClassDeclarations1, anonymousClassDeclarations2, lambdas1, lambdas2, operationBodyMapper);
					return replacementInfo.getReplacements();
				}
			}
			return CONTINUE_MATCHING;
		}

		//statements only declaring variables without initializers, i.e., the hoisted var a, b; of generated JavaScript, are the same list
		//when they share declarations, as the other declarations are renamed, removed or added temporaries, including chained renames
		//like var a, b, b2; -> var a, x, b; where no variable replacement is found for the names on both sides and the reused name b
		//can move in the list, which follows the order of first use (babel dc2cf48c parenthesized-member-call/output.js)
		private boolean sameDeclarationOnlyList(List<String> declarations1, List<String> declarations2) {
			//only declaration statements, as loop headers declare several variables without initializers too, i.e., for a, b in items:
			if(!statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT) ||
					!statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT)) {
				return false;
			}
			//no initializer for the statement either, as destructuring declarations have one only for the whole pattern, i.e., const [a, setA] = useState(0);
			if(!variableDeclarations1.stream().allMatch(d -> d.getInitializer() == null) || !variableDeclarations2.stream().allMatch(d -> d.getInitializer() == null) ||
					statement1.getString().contains(LANG1.ASSIGNMENT) || statement2.getString().contains(LANG2.ASSIGNMENT)) {
				return false;
			}
			return declarations1.stream().anyMatch(declarations2::contains);
		}

		private void findNestedReplacements() throws RefactoringMinerTimedOutException {
			replacementsToBeRemoved = new LinkedHashSet<Replacement>();
			replacementsToBeAdded = new LinkedHashSet<Replacement>();
			for(Replacement replacement : replacementInfo.getReplacements()) {
				s1 = ReplacementUtil.performReplacement(s1, s2, replacement.getBefore(), replacement.getAfter(), LANG1, LANG2);
				//an element replaced by a property of a call result is not decomposed, i.e., keys[0] -> pq.top().current().key is not keys -> pq.top()
				boolean propertyOfCallResult = replacement.getType().equals(ReplacementType.ARRAY_ACCESS_REPLACED_WITH_METHOD_INVOCATION) &&
						!methodInvocations1.contains(replacement.getBefore()) && !methodInvocations2.contains(replacement.getAfter());
				//find method invocation replacements within method invocation replacements, the boolean value indicates if the remaining part of the original replacement is identical or not
				Map<Replacement, Boolean> nestedReplacementMap = propertyOfCallResult ? new LinkedHashMap<>() : replacementsWithinMethodInvocations(replacement.getBefore(), replacement.getAfter(), methodInvocations1, methodInvocations2, methodInvocationMap1, methodInvocationMap2, LANG1);
				if(!propertyOfCallResult) {
					nestedReplacementMap.putAll(replacementsWithinMethodInvocations(replacement.getBefore(), replacement.getAfter(), creations1, creations2, creationMap1, creationMap2, LANG1));
				}
				if(!nestedReplacementMap.isEmpty()) {
					if(!nestedReplacementMap.values().contains(false)) {
						replacementsToBeRemoved.add(replacement);
					}
					replacementsToBeAdded.addAll(nestedReplacementMap.keySet());
				}
				//find variable-to-method-invocation replacements within method invocation replacements, the boolean value indicates if the remaining part of the original replacement is identical or not
				if(nestedReplacementMap.isEmpty() && !propertyOfCallResult) {
					nestedReplacementMap.putAll(replacementsWithinMethodInvocations(replacement.getBefore(), replacement.getAfter(), variables1, methodInvocations2, methodInvocationMap2, Direction.VARIABLE_TO_INVOCATION, LANG1));
					nestedReplacementMap.putAll(replacementsWithinMethodInvocations(replacement.getBefore(), replacement.getAfter(), methodInvocations1, variables2, methodInvocationMap1, Direction.INVOCATION_TO_VARIABLE, LANG1));
				}
				if(!nestedReplacementMap.isEmpty()) {
					if(!nestedReplacementMap.values().contains(false)) {
						replacementsToBeRemoved.add(replacement);
					}
					replacementsToBeAdded.addAll(nestedReplacementMap.keySet());
				}
				boolean methodInvocationReplacementWithDifferentNumberOfArguments = false;
				if(replacement instanceof MethodInvocationReplacement) {
					MethodInvocationReplacement methodInvocationReplacement = (MethodInvocationReplacement)replacement;
					AbstractCall invokedOperationBefore = methodInvocationReplacement.getInvokedOperationBefore();
					AbstractCall invokedOperationAfter = methodInvocationReplacement.getInvokedOperationAfter();
					if(invokedOperationBefore.arguments().size() != invokedOperationAfter.arguments().size()) {
						methodInvocationReplacementWithDifferentNumberOfArguments = true;
					}
				}
				if(!methodInvocationReplacementWithDifferentNumberOfArguments) {
					Set<Replacement> r = variableReplacementWithinMethodInvocations(replacement.getBefore(), replacement.getAfter(), variables1, variables2, operationBodyMapper.getParameterToArgumentMap1(), LANG1, LANG2);
					if(!r.isEmpty()) {
						replacementsToBeRemoved.add(replacement);
						replacementsToBeAdded.addAll(r);
					}
					Set<Replacement> r2 = variableReplacementWithinMethodInvocations(replacement.getBefore(), replacement.getAfter(), stringLiterals1, variables2, operationBodyMapper.getParameterToArgumentMap1(), LANG1, LANG2);
					if(!r2.isEmpty()) {
						replacementsToBeRemoved.add(replacement);
						replacementsToBeAdded.addAll(r2);
					}
					Set<Replacement> r3 = variableReplacementWithinMethodInvocations(replacement.getBefore(), replacement.getAfter(), numberLiterals1, variables2, operationBodyMapper.getParameterToArgumentMap1(), LANG1, LANG2);
					if(!r3.isEmpty()) {
						replacementsToBeRemoved.add(replacement);
						replacementsToBeAdded.addAll(r3);
					}
				}
			}
			replacementInfo.removeReplacements(replacementsToBeRemoved);
			replacementInfo.addReplacements(replacementsToBeAdded);
		}

		private Set<Replacement> matchEqualWithReplacements() throws RefactoringMinerTimedOutException {
			if(refactoringsAfter > refactoringsBefore) {
				for(int i=refactoringsAfter-1; i>=0 && i>=refactoringsBefore; i--) {
					newRefactorings.add(orderedRefactorings.get(i));
				}
			}
			if(isEqualWithReplacement) {
				if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) {
					List<Replacement> typeReplacements = replacementInfo.getReplacements(ReplacementType.TYPE);
					for(Replacement typeReplacement : typeReplacements) {
						if(invocationCoveringTheEntireStatement1.getName().contains(typeReplacement.getBefore()) && invocationCoveringTheEntireStatement2.getName().contains(typeReplacement.getAfter())) {
							if(invocationCoveringTheEntireStatement1.identicalExpression(invocationCoveringTheEntireStatement2) && invocationCoveringTheEntireStatement1.equalArguments(invocationCoveringTheEntireStatement2)) {
								Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.getName(),
										invocationCoveringTheEntireStatement2.getName(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME);
								replacementInfo.addReplacement(replacement);
							}
							else {
								Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
										invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
								replacementInfo.addReplacement(replacement);
							}
							break;
						}
					}
					if(invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2) &&
							invocationCoveringTheEntireStatement1.staticInvokerExpressionReplaced(invocationCoveringTheEntireStatement2, replacementInfo.getReplacements()) &&
							invocationCoveringTheEntireStatement1.allArgumentsReplaced(invocationCoveringTheEntireStatement2, replacementInfo.getReplacements())) {
						Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
								invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
						replacementInfo.addReplacement(replacement);
					}
					for(Replacement r : replacementInfo.getReplacements()) {
						if(r instanceof VariableReplacementWithMethodInvocation) {
							VariableReplacementWithMethodInvocation replacement = (VariableReplacementWithMethodInvocation)r;
							AbstractCall call = replacement.getInvokedOperation();
							if(call.getName().equals("of") || call.getName().equals("asList")) {
								if(replacement.getDirection().equals(Direction.VARIABLE_TO_INVOCATION)) {
									for(String argument2 : call.arguments()) {
										for(AbstractCodeFragment fragment1 : replacementInfo.getStatements1()) {
											AbstractCall invocation1 = fragment1.invocationCoveringEntireFragment();
											if(invocation1 != null && invocation1.getExpression() != null && invocation1.getExpression().equals(replacement.getBefore())) {
												boolean argumentMatched = false;
												for(String argument1 : invocation1.arguments()) {
													if(argument1.equals(argument2)) {
														List<LeafExpression> leafExpressions1 = fragment1.findExpression(argument1);
														List<LeafExpression> leafExpressions2 = statement2.findExpression(argument2);
														if(leafExpressions1.size() == 1 && leafExpressions2.size() == 1) {
															LeafMapping mapping = operationBodyMapper.createLeafMapping(leafExpressions1.get(0), leafExpressions2.get(0), parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
															operationBodyMapper.addMapping(mapping);
														}
														argumentMatched = true;
														break;
													}
												}
												if(argumentMatched) {
													break;
												}
											}
										}
									}
								}
							}
						}
					}
				}
				if(variableDeclarationsWithEverythingReplaced(variableDeclarations1, variableDeclarations2, replacementInfo, LANG1, LANG2, container1, container2, classDiff) &&
						!statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
						!statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
						!statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
						!statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
					return null;
				}
				if(variableAssignmentWithEverythingReplaced(statement1, statement2, replacementInfo, operationBodyMapper)) {
					return null;
				}
				if(classInstanceCreationWithEverythingReplaced(statement1, statement2, replacementInfo, parameterToArgumentMap)) {
					return null;
				}
				if(operatorExpressionWithEverythingReplaced(statement1, statement2, replacementInfo, parameterToArgumentMap, newRefactorings, operationBodyMapper.isLambdaBodyMapper())) {
					return null;
				}
				if(thisConstructorCallWithEverythingReplaced(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, replacementInfo)) {
					return null;
				}
				if(invocationWithEverythingReplaced(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, replacementInfo)) {
					return null;
				}
				if(statement1.getString().startsWith(LANG1.RETURN_SPACE) && statement2.getString().startsWith(LANG2.RETURN_SPACE) &&
						(statement1.commonReturnStatement() || statement2.commonReturnStatement()) &&
						statement1.getParent() != null && statement2.getParent() != null &&
						!statement1.getParent().getLocationInfo().getCodeElementType().equals(statement2.getParent().getLocationInfo().getCodeElementType()) &&
						!switchCaseStatementInWhenEntry(statement1, statement2)) {
					if(!(statement1.isLastStatementInParentBlock() && statement1.getParent() instanceof TryStatementObject && statement2.isLastStatement()) &&
							!(statement2.isLastStatementInParentBlock() && statement2.getParent() instanceof TryStatementObject && statement1.isLastStatement())) {
						return null;
					}
				}
				if(!anonymousClassDeclarations1.isEmpty() && !anonymousClassDeclarations2.isEmpty()) {
					Set<Replacement> replacementsInsideAnonymous = new LinkedHashSet<Replacement>();
					for(Replacement replacement : replacementInfo.getReplacements()) {
						if(replacement instanceof MethodInvocationReplacement) {
							MethodInvocationReplacement methodInvocationReplacement = (MethodInvocationReplacement)replacement;
							for(int i=0; i<anonymousClassDeclarations1.size(); i++) {
								for(int j=0; j<anonymousClassDeclarations2.size(); j++) {
									AnonymousClassDeclarationObject anonymousClassDeclaration1 = anonymousClassDeclarations1.get(i);
									AnonymousClassDeclarationObject anonymousClassDeclaration2 = anonymousClassDeclarations2.get(j);
									if(anonymousClassDeclaration1.getMethodInvocations().contains(methodInvocationReplacement.getInvokedOperationBefore()) &&
											anonymousClassDeclaration2.getMethodInvocations().contains(methodInvocationReplacement.getInvokedOperationAfter())) {
										replacementsInsideAnonymous.add(replacement);
										break;
									}
								}
								if(replacementsInsideAnonymous.contains(replacement)) {
									break;
								}
							}
						}
					}
					for(Replacement replacement : replacementsInsideAnonymous) {
						equalAfterNewArgumentAdditions(replacement.getBefore(), replacement.getAfter(), replacementInfo, operationBodyMapper);
					}
				}
				processAnonymousAndLambdas(statement1, statement2, parameterToArgumentMap, replacementInfo,
						assignmentInvocationCoveringTheEntireStatement1 != null ? assignmentInvocationCoveringTheEntireStatement1 : assignmentCreationCoveringTheEntireStatement1,
						assignmentInvocationCoveringTheEntireStatement2 != null ? assignmentInvocationCoveringTheEntireStatement2 : assignmentCreationCoveringTheEntireStatement2,
						methodInvocationMap1, methodInvocationMap2,	anonymousClassDeclarations1, anonymousClassDeclarations2, lambdas1, lambdas2, operationBodyMapper);
				if(s1.equals(s2) && replacementInfo.containsOnlyReplacement(ReplacementType.INFIX_OPERATOR) && containsValidOperatorReplacements(replacementInfo, LANG1, LANG2)) {
					//an assertion is not a conditional, i.e., assert a is not b -> assert a is b
					if(!statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ASSERT_STATEMENT) && invertedOperators(replacementInfo, statement1, LANG1, LANG2)) {
						if(statement1 instanceof AbstractExpression) {
							CompositeStatementObject owner = ((AbstractExpression)statement1).getOwner();
							if(owner != null) {
								InvertConditionRefactoring invert = new InvertConditionRefactoring(owner, statement2, container1, container2);
								operationBodyMapper.getRefactoringsAfterPostProcessing().add(invert);
							}
						}
						else {
							InvertConditionRefactoring invert = new InvertConditionRefactoring(statement1, statement2, container1, container2);
							operationBodyMapper.getRefactoringsAfterPostProcessing().add(invert);
						}
					}
				}
				return replacementInfo.getReplacements();
			}
			return CONTINUE_MATCHING;
		}

		private Set<Replacement> matchConditionalStatements() throws RefactoringMinerTimedOutException {
			if(replacements != null) {
				return replacements;
			}
			//match if with switch
			if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
					statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT)) {
				CompositeStatementObject if1 = (CompositeStatementObject)statement1;
				CompositeStatementObject switch2 = (CompositeStatementObject)statement2;
				List<AbstractExpression> expressions1 = if1.getExpressions();
				List<AbstractExpression> expressions2 = switch2.getExpressions();
				Set<CompositeStatementObject> elseIfChain = new LinkedHashSet<CompositeStatementObject>();
				elseIfChain.add(if1);
				CompositeStatementObject current = if1;
				while(current != null) {
					current = getElseIfParent(current);
					if(current != null) {
						elseIfChain.add(current);
					}
				}
				current = if1;
				while(current != null) {
					current = getElseIfBranch(current);
					if(current != null) {
						elseIfChain.add(current);
					}
				}
				Set<AbstractStatement> switchCases = new LinkedHashSet<AbstractStatement>(); 
				for(AbstractStatement statement : switch2.getStatements()) {
					if(statement.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_CASE) && !statement.getString().equals("default:")) {
						switchCases.add(statement);
					}
				}
				List<LeafExpression> switchLeafExpression = switch2.findExpression(switch2.getExpressions().get(0).getString());
				Set<LeafMapping> caseLeafMappings = new LinkedHashSet<LeafMapping>();
				Set<LeafMapping> switchExpressionLeafMappings = new LinkedHashSet<LeafMapping>(); 
				for(AbstractStatement switchCase : switchCases) {
					String string = switchCase.getString();
					if(string.startsWith("case ")) {
						String caseExpression = string.substring(5, string.length()-1);
						List<LeafExpression> leafExpressions2 = switchCase.findExpression(caseExpression);
						for(CompositeStatementObject ifStatement : elseIfChain) {
							List<LeafExpression> leafExpressions1 = ifStatement.findExpression(caseExpression);
							if(leafExpressions1.size() > 0 && leafExpressions2.size() == leafExpressions1.size()) {
								for(int i=0; i<leafExpressions1.size(); i++) {
									LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), leafExpressions2.get(i), container1, container2);
									caseLeafMappings.add(leafMapping);
								}
							}
							if(switchLeafExpression.size() == 1) {
								leafExpressions1 = ifStatement.findExpression(switch2.getExpressions().get(0).getString());
								if(leafExpressions1.size() == 1) {
									for(int i=0; i<leafExpressions1.size(); i++) {
										LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), switchLeafExpression.get(i), container1, container2);
										switchExpressionLeafMappings.add(leafMapping);
									}
								}
							}
						}
					}
				}
				if(caseLeafMappings.size() == Math.min(elseIfChain.size(), switchCases.size()) ||
						switchExpressionLeafMappings.size() == Math.min(elseIfChain.size(), switchCases.size())) {
					for(LeafMapping leafMapping : caseLeafMappings) {
						replacementInfo.addSubExpressionMapping(leafMapping);
					}
					for(LeafMapping leafMapping : switchExpressionLeafMappings) {
						replacementInfo.addSubExpressionMapping(leafMapping);
					}
					return replacementInfo.getReplacements();
				}
				if(expressions1.size() == 1 && expressions2.size() == 1 && expressions1.get(0).getString().equals(expressions2.get(0).getString())) {
					return replacementInfo.getReplacements();
				}
			}
			//match switch with if
			if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT) &&
					statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
				CompositeStatementObject switch1 = (CompositeStatementObject)statement1;
				CompositeStatementObject if2 = (CompositeStatementObject)statement2;
				List<AbstractExpression> expressions1 = switch1.getExpressions();
				List<AbstractExpression> expressions2 = if2.getExpressions();
				if(expressions1.size() == 1 && expressions2.size() == 1 && expressions1.get(0).getString().equals(expressions2.get(0).getString())) {
					return replacementInfo.getReplacements();
				}
			}
			//match when with when having a subject variable in place of the subject and the same entry conditions
			if(whenSubjectReplacedWithSubjectVariable(statement1, statement2)) {
				return replacementInfo.getReplacements();
			}
			return CONTINUE_MATCHING;
		}

		private Set<Replacement> matchLoops() throws RefactoringMinerTimedOutException {
			if(sameConditions != null) {
				replacementInfo.addSubExpressionMapping(new LeafMapping(sameConditions.getLeft(), sameConditions.getRight(), container1, container2));
				return replacementInfo.getReplacements();
			}
			//match traditional for with enhanced for
			if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) &&
					statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
				CompositeStatementObject for1 = (CompositeStatementObject)statement1;
				CompositeStatementObject for2 = (CompositeStatementObject)statement2;
				List<AbstractExpression> expressions2 = for2.getExpressions();
				AbstractExpression enhancedForExpression = expressions2.get(expressions2.size()-1);
				VariableDeclaration inlinedVariableDeclaration = null;
				for(AbstractCodeFragment fragment1 : replacementInfo.getStatements1()) {
					for(VariableDeclaration variableDeclaration : fragment1.getVariableDeclarations()) {
						if(variableDeclaration.getInitializer() != null && variableDeclaration.getInitializer().getString().equals(enhancedForExpression.getString())) {
							inlinedVariableDeclaration = variableDeclaration;
							break;
						}
					}
					if(fragment1.getVariableDeclarations().toString().equals(for2.getVariableDeclarations().toString())) {
						for(int i=0; i<fragment1.getVariableDeclarations().size(); i++) {
							//VariableDeclaration declaration1 = fragment1.getVariableDeclarations().get(i);
							VariableDeclaration declaration2 = for2.getVariableDeclarations().get(i);
							LeafMapping leafMapping = new LeafMapping(fragment1, declaration2.asLeafExpression(), container1, container2);
							replacementInfo.addSubExpressionMapping(leafMapping);
						}
					}
				}
				//search for previous variable declaration mappings having these for loops in their scope
				String renamedVariable = null;
				for(AbstractCodeMapping previousMapping : mappings) {
					if(previousMapping.getFragment1().getVariableDeclarations().size() > 0 && previousMapping.getFragment2().getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration1 = previousMapping.getFragment1().getVariableDeclarations().get(0);
						VariableDeclaration declaration2 = previousMapping.getFragment2().getVariableDeclarations().get(0);
						if(declaration1.getScope().subsumes(for1.getLocationInfo()) && declaration2.getScope().subsumes(for2.getLocationInfo())) {
							if(declaration2.getVariableName().equals(enhancedForExpression.getString())) {
								renamedVariable = declaration1.getVariableName();
								break;
							}
						}
					}
				}
				for(AbstractExpression expression1 : for1.getExpressions()) {
					if(expression1.getString().contains(enhancedForExpression.getString() + ".length") ||
							expression1.getString().contains(enhancedForExpression.getString() + ".size()") ||
							expression1.getString().contains(enhancedForExpression.getString() + ".iterator()") ||
							expression1.getString().contains(enhancedForExpression.getString() + ".listIterator()") ||
							expression1.getString().contains(enhancedForExpression.getString() + ".descendingIterator()")) {
						return replacementInfo.getReplacements();
					}
					if(renamedVariable != null) {
						if(expression1.getString().contains(renamedVariable + ".length") ||
								expression1.getString().contains(renamedVariable + ".size()") ||
								expression1.getString().contains(renamedVariable + ".iterator()") ||
								expression1.getString().contains(renamedVariable + ".listIterator()") ||
								expression1.getString().contains(renamedVariable + ".descendingIterator()")) {
							return replacementInfo.getReplacements();
						}
					}
					if(inlinedVariableDeclaration != null) {
						if(expression1.getString().contains(inlinedVariableDeclaration.getVariableName() + ".length") ||
								expression1.getString().contains(inlinedVariableDeclaration.getVariableName() + ".size()") ||
								expression1.getString().contains(inlinedVariableDeclaration.getVariableName() + ".iterator()") ||
								expression1.getString().contains(inlinedVariableDeclaration.getVariableName() + ".listIterator()") ||
								expression1.getString().contains(inlinedVariableDeclaration.getVariableName() + ".descendingIterator()")) {
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			if(statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) &&
					statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
				CompositeStatementObject for1 = (CompositeStatementObject)statement1;
				CompositeStatementObject for2 = (CompositeStatementObject)statement2;
				List<AbstractExpression> expressions1 = for1.getExpressions();
				AbstractExpression enhancedForExpression = expressions1.get(expressions1.size()-1);
				//search for previous variable declaration mappings having these for loops in their scope
				String renamedVariable = null;
				for(AbstractCodeMapping previousMapping : mappings) {
					if(previousMapping.getFragment1().getVariableDeclarations().size() > 0 && previousMapping.getFragment2().getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration1 = previousMapping.getFragment1().getVariableDeclarations().get(0);
						VariableDeclaration declaration2 = previousMapping.getFragment2().getVariableDeclarations().get(0);
						if(declaration1.getScope().subsumes(for1.getLocationInfo()) && declaration2.getScope().subsumes(for2.getLocationInfo())) {
							if(declaration1.getVariableName().equals(enhancedForExpression.getString())) {
								renamedVariable = declaration2.getVariableName();
								break;
							}
						}
					}
				}
				for(AbstractExpression expression2 : for2.getExpressions()) {
					if(expression2.getString().contains(enhancedForExpression.getString() + ".length") ||
							expression2.getString().contains(enhancedForExpression.getString() + ".size()") ||
							expression2.getString().contains(enhancedForExpression.getString() + ".iterator()") ||
							expression2.getString().contains(enhancedForExpression.getString() + ".listIterator()") ||
							expression2.getString().contains(enhancedForExpression.getString() + ".descendingIterator()")) {
						return replacementInfo.getReplacements();
					}
					if(renamedVariable != null) {
						if(expression2.getString().contains(renamedVariable + ".length") ||
								expression2.getString().contains(renamedVariable + ".size()") ||
								expression2.getString().contains(renamedVariable + ".iterator()") ||
								expression2.getString().contains(renamedVariable + ".listIterator()") ||
								expression2.getString().contains(renamedVariable + ".descendingIterator()")) {
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			if(statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
					statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
				CompositeStatementObject for1 = (CompositeStatementObject)statement1;
				CompositeStatementObject for2 = (CompositeStatementObject)statement2;
				List<AbstractExpression> expressions1 = for1.getExpressions();
				AbstractExpression enhancedForExpression1 = expressions1.get(expressions1.size()-1);
				List<AbstractExpression> expressions2 = for2.getExpressions();
				AbstractExpression enhancedForExpression2 = expressions2.get(expressions2.size()-1);
				if(enhancedForExpression1.getString().startsWith(enhancedForExpression2.getString() + ".") ||
						enhancedForExpression2.getString().startsWith(enhancedForExpression1.getString() + ".")) {
					return replacementInfo.getReplacements();
				}
				if(for1.getVariableDeclarations().size() != for2.getVariableDeclarations().size()) {
					int matchingVariableDeclarations = 0;
					for(VariableDeclaration v1 : for1.getVariableDeclarations()) {
						for(VariableDeclaration v2 : for2.getVariableDeclarations()) {
							if(v1.equalType(v2) && v1.getVariableName().equals(v2.getVariableName())) {
								matchingVariableDeclarations++;
							}
						}
					}
					if(matchingVariableDeclarations > 0 && 
							(enhancedForExpression2.getString().contains(enhancedForExpression1.getString()) ||
							enhancedForExpression1.getString().contains(enhancedForExpression2.getString()))) {
						return replacementInfo.getReplacements();
					}
				}
			}
			//match while with enhanced for
			if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.WHILE_STATEMENT) &&
					statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
				CompositeStatementObject for2 = (CompositeStatementObject)statement2;
				Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<>();
				List<AbstractExpression> expressions2 = for2.getExpressions();
				AbstractExpression enhancedForExpression = expressions2.get(expressions2.size()-1);
				VariableDeclaration iteratorDeclaration1 = null;
				for(AbstractCodeFragment codeFragment : replacementInfo.getStatements1()) {
					AbstractCall invocation = codeFragment.invocationCoveringEntireFragment();
					if(invocation != null && invocation.getExpression() != null) {
						if(invocation.getExpression().equals(enhancedForExpression.getString())) {
							List<VariableDeclaration> variableDeclarations = codeFragment.getVariableDeclarations();
							if(variableDeclarations.size() == 1 && codeFragment.getLocationInfo().before(statement1.getLocationInfo())) {
								boolean iteratorDeclarationFound = false;
								for(String key : methodInvocationMap1.keySet()) {
									for(AbstractCall call : methodInvocationMap1.get(key)) {
										if(call.getExpression() != null && call.getExpression().equals(variableDeclarations.get(0).getVariableName())) {
											iteratorDeclarationFound = true;
											break;
										}
									}
								}
								if(iteratorDeclarationFound) {
									iteratorDeclaration1 = variableDeclarations.get(0);
									additionallyMatchedStatements1.add(codeFragment);
								}
							}
						}
						else if(iteratorDeclaration1 != null && invocation.getExpression().equals(iteratorDeclaration1.getVariableName())) {
							List<VariableDeclaration> variableDeclarations = codeFragment.getVariableDeclarations();
							if(variableDeclarations.size() == 1 && variableDeclarations2.size() == 1 && statement1.getLocationInfo().subsumes(codeFragment.getLocationInfo())) {
								//check if variable name and type are the same with the enhanced-for parameter
								VariableDeclaration v1 = variableDeclarations.get(0);
								VariableDeclaration v2 = variableDeclarations2.get(0);
								if(v1.getVariableName().equals(v2.getVariableName()) && v1.getType() != null && v1.getType().equals(v2.getType())) {
									additionallyMatchedStatements1.add(codeFragment);
								}
							}
						}
					}
				}
				if(additionallyMatchedStatements1.size() > 0) {
					Replacement composite = new CompositeReplacement(statement1.getString(), statement2.getString(), additionallyMatchedStatements1, new LinkedHashSet<AbstractCodeFragment>());
					replacementInfo.addReplacement(composite);
					return replacementInfo.getReplacements();
				}
			}
			//match loops where the if-break guard at the start of the body is merged into the loop condition as appended operands, or the reverse
			if(breakGuardMergedIntoLoopCondition(statement1, statement2, true) || breakGuardMergedIntoLoopCondition(statement2, statement1, false)) {
				return replacementInfo.getReplacements();
			}
			if(statement1 instanceof CompositeStatementObject loop1 && statement2 instanceof CompositeStatementObject loop2 && sameLoopTraversal(loop1, loop2, container1, container2, LANG1, LANG2)) {
				String index1 = loop1.getVariableDeclarations().get(0).getVariableName();
				String index2 = loop2.getVariableDeclarations().get(0).getVariableName();
				replacementInfo.removeReplacements(new LinkedHashSet<>(replacementInfo.getReplacements()));
				if(!index1.equals(index2)) {
					replacementInfo.addReplacement(new Replacement(index1, index2, ReplacementType.VARIABLE_NAME));
				}
				return replacementInfo.getReplacements();
			}
			return CONTINUE_MATCHING;
		}

		//i.e., for(i=s; i < a.length; i++) { if(i + b.length > a.length) { break; } ... } -> for(i=s; i < c.length - d.length + 1; i++) { ... }
		//with the operands mapped as sub-expressions, a.length -> c.length in the conditions and b.length -> d.length from the guard to the appended operands
		private boolean breakGuardMergedIntoLoopCondition(AbstractCodeFragment loopWithGuard, AbstractCodeFragment loopWithMergedCondition, boolean guardInFirst) {
			if(!(loopWithGuard instanceof CompositeStatementObject loop1) || !(loopWithMergedCondition instanceof CompositeStatementObject loop2))
				return false;
			CodeElementType type = loop1.getLocationInfo().getCodeElementType();
			if(!type.equals(loop2.getLocationInfo().getCodeElementType()) || (!type.equals(CodeElementType.FOR_STATEMENT) && !type.equals(CodeElementType.WHILE_STATEMENT)))
				return false;
			CompositeStatementObject guard = leadingBreakGuard(loop1);
			if(guard == null || leadingBreakGuard(loop2) != null)
				return false;
			AbstractExpression guardCondition = guard.getExpressions().get(0);
			List<String> parts1 = loopHeaderParts(loop1.getString(), type);
			List<String> parts2 = loopHeaderParts(loop2.getString(), type);
			if(parts1 == null || parts2 == null || parts1.size() != parts2.size())
				return false;
			int conditionIndex = type.equals(CodeElementType.FOR_STATEMENT) ? 1 : 0;
			AbstractExpression conditionExpression1 = loopConditionExpression(loop1, parts1.get(conditionIndex));
			AbstractExpression conditionExpression2 = loopConditionExpression(loop2, parts2.get(conditionIndex));
			if(conditionExpression1 == null || conditionExpression2 == null)
				return false;
			String condition1 = conditionExpression1.getString();
			String condition2 = conditionExpression2.getString();
			//the merged condition is the condition of the other loop followed by the appended operands, i.e., i < buffer.length - searchbuffer.length + 1
			Matcher additive = ADDITIVE_OPERATOR.matcher(condition2);
			while(additive.find()) {
				String prefix = condition2.substring(0, additive.start());
				String tail = condition2.substring(additive.start());
				Map<String, String> renames = new LinkedHashMap<>();
				if(!sameTokensWithRenames(condition1, prefix, renames))
					continue;
				boolean headersMatch = true;
				for(int i=0; i<parts1.size(); i++) {
					if(i != conditionIndex && !sameTokensWithRenames(parts1.get(i), parts2.get(i), renames)) {
						headersMatch = false;
						break;
					}
				}
				if(!headersMatch)
					continue;
				List<String> operandPairs = guardExplainsAppendedOperands(guardCondition.getString(), condition1, tail);
				if(operandPairs == null)
					continue;
				//the variable replacements found in the loop headers replace the conflicting ones, i.e., array -> searchbuffer
				Set<Replacement> conflicting = new LinkedHashSet<>();
				for(Replacement r : replacementInfo.getReplacements()) {
					String before = guardInFirst ? r.getBefore() : r.getAfter();
					String after = guardInFirst ? r.getAfter() : r.getBefore();
					if((renames.containsKey(before) && !renames.get(before).equals(after)) || (renames.containsValue(after) && !after.equals(renames.get(before)))) {
						conflicting.add(r);
					}
				}
				replacementInfo.removeReplacements(conflicting);
				for(Map.Entry<String, String> rename : renames.entrySet()) {
					if(rename.getKey().equals(rename.getValue()))
						continue;
					Replacement r = guardInFirst ? new Replacement(rename.getKey(), rename.getValue(), ReplacementType.VARIABLE_NAME) : new Replacement(rename.getValue(), rename.getKey(), ReplacementType.VARIABLE_NAME);
					if(!replacementInfo.getReplacements().contains(r)) {
						replacementInfo.addReplacement(r);
					}
				}
				String appended = tail.trim();
				replacementInfo.addReplacement(guardInFirst ? new Replacement(guardCondition.getString(), appended, ReplacementType.BREAK_GUARD_MERGED_INTO_LOOP_CONDITION) :
					new Replacement(appended, guardCondition.getString(), ReplacementType.BREAK_GUARD_MERGED_INTO_LOOP_CONDITION));
				//the renamed operands of the conditions, i.e., array.length -> buffer.length
				List<String> operands1 = Arrays.asList(LOOP_CONDITION_OPERATOR.split(condition1.trim()));
				List<String> operands2 = Arrays.asList(LOOP_CONDITION_OPERATOR.split(prefix.trim()));
				for(int i=0; i<operands1.size() && i<operands2.size(); i++) {
					if(!operands1.get(i).equals(operands2.get(i))) {
						addOperandMapping(conditionExpression1, operands1.get(i), conditionExpression2, operands2.get(i), guardInFirst);
					}
				}
				//the guard operands explaining the appended operands, i.e., subarray.length -> searchbuffer.length
				for(int i=0; i<operandPairs.size(); i+=2) {
					addOperandMapping(guardCondition, operandPairs.get(i), conditionExpression2, operandPairs.get(i+1), guardInFirst);
				}
				return true;
			}
			return false;
		}

		private void addOperandMapping(AbstractExpression expressionWithGuard, String operandWithGuard, AbstractExpression mergedExpression, String mergedOperand, boolean guardInFirst) {
			List<LeafExpression> leaves1 = expressionWithGuard.findExpression(operandWithGuard);
			List<LeafExpression> leaves2 = mergedExpression.findExpression(mergedOperand);
			if(leaves1.size() == 1 && leaves2.size() == 1) {
				LeafMapping leafMapping = guardInFirst ? new LeafMapping(leaves1.get(0), leaves2.get(0), container1, container2) : new LeafMapping(leaves2.get(0), leaves1.get(0), container1, container2);
				replacementInfo.addSubExpressionMapping(leafMapping);
			}
		}

		private Set<Replacement> matchLoopsAndTryStatements() throws RefactoringMinerTimedOutException {
			//match traditional for with while
			if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) &&
					statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.WHILE_STATEMENT)) {
				CompositeStatementObject for1 = (CompositeStatementObject)statement1;
				CompositeStatementObject while2 = (CompositeStatementObject)statement2;
				List<AbstractExpression> expressions2 = while2.getExpressions();
				AbstractExpression whileExpression = expressions2.get(expressions2.size()-1);
				boolean conditionMatched = false;
				VariableDeclaration forDeclaration = null;
				AbstractExpression forDeclarationExpression1 = null;
				for(AbstractExpression expression1 : for1.getExpressions()) {
					if(expression1.getString().equals(whileExpression.getString())) {
						LeafMapping leafMapping = new LeafMapping(expression1, whileExpression, container1, container2);
						replacementInfo.addSubExpressionMapping(leafMapping);
						conditionMatched = true;
						break;
					}
					if(forDeclaration != null && forDeclaration.getInitializer() != null) {
						List<AbstractCall> calls1 = expression1.getMethodInvocations();
						List<AbstractCall> calls2 = whileExpression.getMethodInvocations();
						if(calls1.size() == calls2.size() && calls1.size() > 0) {
							int equalCalls = 0;
							//the declaration of the while condition variable before the while, having the same initializer with the for declaration,
							//i.e., for(Iterator<Socket> s = openClientSockets.iterator(); s.hasNext(); ) -> val openClientSocket = openClientSockets.iterator(); while(openClientSocket.hasNext())
							AbstractCodeFragment whileDeclaration2 = null;
							for(int i=0; i<calls1.size(); i++) {
								if(calls1.get(i).equals(calls2.get(i))) {
									equalCalls++;
									if(whileDeclaration2 == null && forDeclaration.getVariableName().equals(calls1.get(i).getExpression())) {
										whileDeclaration2 = findDeclarationWithInitializer(replacementInfo.getStatements2(), calls2.get(i).getExpression(), forDeclaration.getInitializer().getString());
									}
								}
							}
							if(equalCalls == calls1.size() && whileDeclaration2 != null) {
								LeafMapping leafMapping = new LeafMapping(expression1, whileExpression, container1, container2);
								replacementInfo.addSubExpressionMapping(leafMapping);
								LeafMapping declarationMapping = new LeafMapping(forDeclarationExpression1, whileDeclaration2, container1, container2);
								replacementInfo.addSubExpressionMapping(declarationMapping);
								Set<AbstractCodeFragment> additionallyMatchedStatements2 = new LinkedHashSet<AbstractCodeFragment>();
								additionallyMatchedStatements2.add(whileDeclaration2);
								Replacement composite = new CompositeReplacement(statement1.getString(), statement2.getString(), new LinkedHashSet<AbstractCodeFragment>(), additionallyMatchedStatements2);
								replacementInfo.addReplacement(composite);
								conditionMatched = true;
								break;
							}
						}
					}
					if(expression1.getVariableDeclarations().size() > 0) {
						forDeclaration = expression1.getAllVariableDeclarations().get(0);
						forDeclarationExpression1 = expression1;
					}
				}
				if(conditionMatched) {
					for(AbstractExpression expression1 : for1.getExpressions()) {
						for(AbstractCodeFragment fragment2 : replacementInfo.getStatements2()) {
							if(expression1.getVariableDeclarations().size() == 1 && fragment2.getVariableDeclarations().size() == 1) {
								VariableDeclaration v1 = expression1.getVariableDeclarations().get(0);
								VariableDeclaration v2 = fragment2.getVariableDeclarations().get(0);
								if(v1.getVariableName().equals(v2.getVariableName())) {
									LeafMapping leafMapping = new LeafMapping(expression1, fragment2, container1, container2);
									replacementInfo.addSubExpressionMapping(leafMapping);
									break;
								}
							}
						}
					}
					for(AbstractCodeFragment fragment1 : replacementInfo.getStatements1()) {
						for(AbstractCodeFragment fragment2 : replacementInfo.getStatements2()) {
							if(fragment1.getVariableDeclarations().size() == 1 && fragment2.getVariableDeclarations().size() == 1) {
								VariableDeclaration v1 = fragment1.getVariableDeclarations().get(0);
								VariableDeclaration v2 = fragment2.getVariableDeclarations().get(0);
								if(v1.getVariableName().equals(v2.getVariableName())) {
									//check if there exist statement mappings within the variable scopes
									boolean matchFound = false;
									for(AbstractCodeMapping mapping : mappings) {
										if(v1.getStatementsInScopeUsingVariable().contains(mapping.getFragment1()) &&
												v2.getStatementsInScopeUsingVariable().contains(mapping.getFragment2())) {
											matchFound = true;
											break;
										}
									}
									if(matchFound) {
										LeafMapping leafMapping = new LeafMapping(fragment1, fragment2, container1, container2);
										replacementInfo.addSubExpressionMapping(leafMapping);
										break;
									}
								}
							}
						}
					}
					return replacementInfo.getReplacements();
				}
			}
			//match while with if
			/*if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.WHILE_STATEMENT) &&
					statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
				CompositeStatementObject while1 = (CompositeStatementObject)statement1;
				CompositeStatementObject if2 = (CompositeStatementObject)statement2;
				if(while1.getExpressions().size() == if2.getExpressions().size()) {
					int matches = 0;
					for(int i=0; i< while1.getExpressions().size(); i++) {
						AbstractExpression expr1 = while1.getExpressions().get(i);
						AbstractExpression expr2 = if2.getExpressions().get(i);
						if(expr1.getString().equals(expr2.getString())) {
							matches++;
						}
					}
					if(matches > 0 && matches == while1.getExpressions().size()) {
						return replacementInfo.getReplacements();
					}
				}
			}*/
			//match try-with-resources with regular try
			if(statement1 instanceof TryStatementObject && statement2 instanceof TryStatementObject) {
				TryStatementObject try1 = (TryStatementObject)statement1;
				TryStatementObject try2 = (TryStatementObject)statement2;
				if(!try1.isTryWithResources() && try2.isTryWithResources()) {
					List<AbstractStatement> tryStatements1 = try1.getStatements();
					List<AbstractStatement> tryStatements2 = new ArrayList<>(try2.getStatements());
					//python handling for nested with statement
					for(AbstractStatement statement : try2.getStatements()) {
						if(statement.getLocationInfo().getCodeElementType().equals(CodeElementType.WITH_STATEMENT)) {
							CompositeStatementObject withStatement = (CompositeStatementObject)statement;
							if(withStatement.getStatements().size() > 0 && withStatement.getStatements().get(0).getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
								CompositeStatementObject withBlock = (CompositeStatementObject) withStatement.getStatements().get(0);
								tryStatements2.addAll(withBlock.getAllStatements());
							}
						}
					}
					List<AbstractCodeFragment> matchedChildStatements1 = new ArrayList<>();
					List<AbstractCodeFragment> matchedChildStatements2 = new ArrayList<>();
					for(AbstractCodeMapping mapping : mappings) {
						if(tryStatements1.contains(mapping.getFragment1()) && tryStatements2.contains(mapping.getFragment2())) {
							matchedChildStatements1.add(mapping.getFragment1());
							matchedChildStatements2.add(mapping.getFragment2());
						}
					}
					if(matchedChildStatements1.size() > 0 && matchedChildStatements2.size() > 0) {
						List<AbstractStatement> unmatchedStatementsTry1 = new ArrayList<>();
						for(AbstractStatement tryStatement1 : tryStatements1) {
							if(!matchedChildStatements1.contains(tryStatement1)) {
								unmatchedStatementsTry1.add(tryStatement1);
							}
						}
						for(AbstractCodeFragment fragment : replacementInfo.getStatements1()) {
							if(fragment.getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT)) {
								if(!matchedChildStatements1.contains(fragment)) {
									unmatchedStatementsTry1.add((AbstractStatement) fragment);
								}
							}
						}
						List<AbstractExpression> unmatchedExpressionsTry2 = new ArrayList<>();
						for(AbstractExpression tryExpression2 : try2.getExpressions()) {
							unmatchedExpressionsTry2.add(tryExpression2);
						}
						operationBodyMapper.processLeaves(unmatchedStatementsTry1, unmatchedExpressionsTry2, parameterToArgumentMap, false);
						Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<AbstractCodeFragment>();
						for(CompositeStatementObject catchClause1 : try1.getCatchClauses()) {
							additionallyMatchedStatements1.add(catchClause1);
						}
						Replacement composite = new CompositeReplacement(statement1.getString(), statement2.getString(), additionallyMatchedStatements1, new LinkedHashSet<AbstractCodeFragment>());
						replacementInfo.addReplacement(composite);
						TryWithResourcesRefactoring ref = new TryWithResourcesRefactoring(try1, try2, container1, container2);
						operationBodyMapper.getRefactoringsAfterPostProcessing().add(ref);
						return replacementInfo.getReplacements();
					}
				}
				else if(try1.isTryWithResources() && try2.isTryWithResources()) {
					if((creationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) ||
							(invocationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null) ||
							(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) ||
							(creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null)) {
						List<AbstractStatement> tryStatements1 = try1.getStatements();
						List<AbstractStatement> tryStatements2 = try2.getStatements();
						List<AbstractCodeFragment> matchedChildStatements1 = new ArrayList<>();
						List<AbstractCodeFragment> matchedChildStatements2 = new ArrayList<>();
						for(AbstractCodeMapping mapping : mappings) {
							if(tryStatements1.contains(mapping.getFragment1()) && tryStatements2.contains(mapping.getFragment2())) {
								matchedChildStatements1.add(mapping.getFragment1());
								matchedChildStatements2.add(mapping.getFragment2());
							}
						}
						if(matchedChildStatements1.size() > 0 && matchedChildStatements1.size() == matchedChildStatements2.size() &&
								(tryStatements1.size() == matchedChildStatements1.size() || tryStatements2.size() == matchedChildStatements2.size())) {
							List<VariableDeclaration> declarations1 = try1.getVariableDeclarations();
							List<VariableDeclaration> declarations2 = try2.getVariableDeclarations();
							if(declarations1.size() < declarations2.size()) {
								for(int i=0; i<declarations1.size(); i++) {
									VariableDeclaration d1 = declarations1.get(i);
									for(int j=0; j<declarations2.size(); j++) {
										VariableDeclaration d2 = declarations2.get(j);
										if(d1.equalType(d2) && d1.getVariableName().equals(d2.getVariableName())) {
											LeafMapping leafMapping = new LeafMapping(try1.getExpressions().get(i), try2.getExpressions().get(j), container1, container2);
											replacementInfo.addSubExpressionMapping(leafMapping);
										}
									}
								}
							}
							else if(declarations1.size() > declarations2.size()) {
								for(int j=0; j<declarations2.size(); j++) {
									VariableDeclaration d2 = declarations2.get(j);
									for(int i=0; i<declarations1.size(); i++) {
										VariableDeclaration d1 = declarations1.get(i);
										if(d1.equalType(d2) && d1.getVariableName().equals(d2.getVariableName())) {
											LeafMapping leafMapping = new LeafMapping(try1.getExpressions().get(i), try2.getExpressions().get(j), container1, container2);
											replacementInfo.addSubExpressionMapping(leafMapping);
										}
									}
								}
							}
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			return CONTINUE_MATCHING;
		}

		private Set<Replacement> matchAssignedCallsWithChanges() throws RefactoringMinerTimedOutException {
			//method invocation is identical
			if(assignmentInvocationCoveringTheEntireStatement1 != null && assignmentInvocationCoveringTheEntireStatement2 != null) {
				for(String key1 : methodInvocationMap1.keySet()) {
					for(AbstractCall invocation1 : methodInvocationMap1.get(key1)) {
						if(invocation1.identical(assignmentInvocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, replacementInfo.getLambdaMappers()) &&
								(!containsInArguments(assignmentInvocationCoveringTheEntireStatement1, key1) || operationBodyMapper.parentMapperContainsMapping(statement1))) {
							if(variableDeclarationsWithEverythingReplaced(variableDeclarations1, variableDeclarations2, replacementInfo, LANG1, LANG2, container1, container2, classDiff) &&
									!statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
									!statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
								return null;
							}
							String expression1 = assignmentInvocationCoveringTheEntireStatement1.getExpression();
							if(expression1 == null || !expression1.contains(key1)) {
								return replacementInfo.getReplacements();
							}
						}
						else if(invocation1.identicalName(assignmentInvocationCoveringTheEntireStatement2) && invocation1.equalArguments(assignmentInvocationCoveringTheEntireStatement2) &&
								(!containsInArguments(assignmentInvocationCoveringTheEntireStatement1, key1) || statement2 instanceof AbstractExpression) && assignmentInvocationCoveringTheEntireStatement2.getExpression() != null) {
							boolean expressionMatched = false;
							Set<AbstractCodeFragment> additionallyMatchedStatements2 = new LinkedHashSet<AbstractCodeFragment>();
							Map<VariableDeclaration, AbstractCodeFragment> variableDeclarationsInUnmatchedStatements2 = new LinkedHashMap<VariableDeclaration, AbstractCodeFragment>();
							for(AbstractCodeFragment codeFragment : replacementInfo.getStatements2()) {
								for(VariableDeclaration variableDeclaration : codeFragment.getVariableDeclarations()) {
									variableDeclarationsInUnmatchedStatements2.put(variableDeclaration, codeFragment);
								}
							}
							for(AbstractCodeFragment codeFragment : replacementInfo.getStatements2()) {
								VariableDeclaration variableDeclaration = codeFragment.getVariableDeclaration(assignmentInvocationCoveringTheEntireStatement2.getExpression());
								AbstractCall invocationCoveringEntireCodeFragment = codeFragment.invocationCoveringEntireFragment();
								if(variableDeclaration != null && variableDeclaration.getInitializer() != null) {
									String initializer = variableDeclaration.getInitializer().getString();
									if(invocation1.getExpression() != null && invocation1.getExpression().equals(initializer)) {
										Replacement r = new Replacement(invocation1.getExpression(), variableDeclaration.getVariableName(), ReplacementType.VARIABLE_REPLACED_WITH_EXPRESSION_OF_METHOD_INVOCATION);
										replacementInfo.getReplacements().add(r);
										additionallyMatchedStatements2.add(codeFragment);
										expressionMatched = true;
									}
									else if(invocation1.getExpression() != null) {
										String temp = initializer;
										Set<VariableDeclaration> matchingDeclarations = new LinkedHashSet<>();
										for(VariableDeclaration decl : variableDeclarationsInUnmatchedStatements2.keySet()) {
											if(temp.contains(decl.getVariableName() + ".") && decl.getInitializer() != null) {
												temp = ReplacementUtil.performReplacement(temp, decl.getVariableName(), decl.getInitializer().getString());
												matchingDeclarations.add(decl);
											}
										}
										if(invocation1.getExpression().equals(temp)) {
											expressionMatched = true;
											additionallyMatchedStatements2.add(codeFragment);
											for(VariableDeclaration decl : matchingDeclarations) {
												additionallyMatchedStatements2.add(variableDeclarationsInUnmatchedStatements2.get(decl));
											}
										}
										else if(invocation1.getExpression().startsWith(temp + ".")) {
											additionallyMatchedStatements2.add(codeFragment);
											for(VariableDeclaration decl : matchingDeclarations) {
												additionallyMatchedStatements2.add(variableDeclarationsInUnmatchedStatements2.get(decl));
											}
											for(AbstractCodeFragment codeFragment2 : replacementInfo.getStatements2()) {
												AbstractCall invocationCoveringEntireCodeFragment2 = codeFragment2.invocationCoveringEntireFragment();
												if(invocationCoveringEntireCodeFragment2 != null) {
													String extendedTemp = temp + "." + invocationCoveringEntireCodeFragment2.actualString().substring(
															invocationCoveringEntireCodeFragment2.getExpression() != null ? invocationCoveringEntireCodeFragment2.getExpression().length()+1 : 0);
													if(invocation1.getExpression().startsWith(extendedTemp)) {
														additionallyMatchedStatements2.add(codeFragment2);
														temp = extendedTemp;
													}
												}
											}
											if(invocation1.getExpression().equals(temp)) {
												expressionMatched = true;
											}
										}
									}
								}
								if(invocationCoveringEntireCodeFragment != null && assignmentInvocationCoveringTheEntireStatement1.identicalName(invocationCoveringEntireCodeFragment) &&
										assignmentInvocationCoveringTheEntireStatement1.equalArguments(invocationCoveringEntireCodeFragment)) {
									additionallyMatchedStatements2.add(codeFragment);
								}
							}
							if(classDiff != null) {
								boolean removedAttributeMatched = false;
								for(UMLAttribute removedAttribute : classDiff.getRemovedAttributes()) {
									if(removedAttribute.getName().equals(assignmentInvocationCoveringTheEntireStatement1.getExpression())) {
										removedAttributeMatched = true;
										break;
									}
								}
								boolean addedAttributeMatched = false;
								for(UMLAttribute addedAttribute : classDiff.getAddedAttributes()) {
									if(addedAttribute.getName().equals(assignmentInvocationCoveringTheEntireStatement2.getExpression())) {
										addedAttributeMatched = true;
										break;
									}
								}
								if(removedAttributeMatched && addedAttributeMatched) {
									expressionMatched = true;
									Replacement r = new Replacement(assignmentInvocationCoveringTheEntireStatement1.getExpression(), assignmentInvocationCoveringTheEntireStatement2.getExpression(), ReplacementType.VARIABLE_NAME);
									replacementInfo.addReplacement(r);
								}
							}
							for(AbstractCodeMapping mapping : mappings) {
								for(Replacement r : mapping.getReplacements()) {
									if(r.getBefore().equals(assignmentInvocationCoveringTheEntireStatement1.getExpression()) &&
											r.getAfter().equals(assignmentInvocationCoveringTheEntireStatement2.getExpression())) {
										expressionMatched = true;
										replacementInfo.addReplacement(r);
										break;
									}
								}
								if(expressionMatched) {
									break;
								}
							}
							if(expressionMatched) {
								if(additionallyMatchedStatements2.size() > 0) {
									Replacement r = new CompositeReplacement(statement1.getString(), statement2.getString(), new LinkedHashSet<AbstractCodeFragment>(), additionallyMatchedStatements2);
									replacementInfo.getReplacements().add(r);
								}
								return replacementInfo.getReplacements();
							}
						}
					}
				}
			}
			//method invocation is identical with a difference in the expression call chain
			if(assignmentInvocationCoveringTheEntireStatement1 != null && assignmentInvocationCoveringTheEntireStatement2 != null &&
					assignmentInvocationCoveringTheEntireStatement1 instanceof OperationInvocation && assignmentInvocationCoveringTheEntireStatement2 instanceof OperationInvocation) {
				if(((OperationInvocation)assignmentInvocationCoveringTheEntireStatement1).identicalWithExpressionCallChainDifference((OperationInvocation)assignmentInvocationCoveringTheEntireStatement2)) {
					List<? extends AbstractCall> invokedOperationsBefore = methodInvocationMap1.get(assignmentInvocationCoveringTheEntireStatement1.getExpression());
					List<? extends AbstractCall> invokedOperationsAfter = methodInvocationMap2.get(assignmentInvocationCoveringTheEntireStatement2.getExpression());
					if(invokedOperationsBefore != null && invokedOperationsBefore.size() > 0 && invokedOperationsAfter != null && invokedOperationsAfter.size() > 0) {
						AbstractCall invokedOperationBefore = invokedOperationsBefore.get(0);
						AbstractCall invokedOperationAfter = invokedOperationsAfter.get(0);
						Replacement replacement = new MethodInvocationReplacement(assignmentInvocationCoveringTheEntireStatement1.getExpression(), assignmentInvocationCoveringTheEntireStatement2.getExpression(), invokedOperationBefore, invokedOperationAfter, ReplacementType.METHOD_INVOCATION_EXPRESSION);
						replacementInfo.addReplacement(replacement);
						boolean skipCompositeReplacementCheck = false;
						if(variableDeclarations1.size() > 0 && variableDeclarations1.get(0).getType() != null && invokedOperationBefore.actualString().startsWith(variableDeclarations1.get(0).getType().getClassType()) &&
								variableDeclarations2.size() > 0 && variableDeclarations2.get(0).getType() != null && invokedOperationAfter.actualString().startsWith(variableDeclarations2.get(0).getType().getClassType())) {
							skipCompositeReplacementCheck = true;
						}
						if(!skipCompositeReplacementCheck) {
							Set<AbstractCodeFragment> additionallyMatchedStatements1 = additionallyMatchedStatements(variableDeclarations2, replacementInfo.getStatements1());
							Set<AbstractCodeFragment> additionallyMatchedStatements2 = additionallyMatchedStatements(variableDeclarations1, replacementInfo.getStatements2());
							if(additionallyMatchedStatements1.size() > 0 || additionallyMatchedStatements2.size() > 0) {
								Replacement r = new CompositeReplacement(statement1.getString(), statement2.getString(), additionallyMatchedStatements1, additionallyMatchedStatements2);
								replacementInfo.getReplacements().add(r);
							}
						}
						return replacementInfo.getReplacements();
					}
					else if(invokedOperationsBefore != null && invokedOperationsBefore.size() > 0) {
						AbstractCall invokedOperationBefore = invokedOperationsBefore.get(0);
						Replacement replacement = new VariableReplacementWithMethodInvocation(assignmentInvocationCoveringTheEntireStatement1.getExpression(), assignmentInvocationCoveringTheEntireStatement2.getExpression(), invokedOperationBefore, Direction.INVOCATION_TO_VARIABLE);
						replacementInfo.addReplacement(replacement);
						return replacementInfo.getReplacements();
					}
					else if(invokedOperationsAfter != null && invokedOperationsAfter.size() > 0) {
						AbstractCall invokedOperationAfter = invokedOperationsAfter.get(0);
						Replacement replacement = new VariableReplacementWithMethodInvocation(assignmentInvocationCoveringTheEntireStatement1.getExpression(), assignmentInvocationCoveringTheEntireStatement2.getExpression(), invokedOperationAfter, Direction.VARIABLE_TO_INVOCATION);
						replacementInfo.addReplacement(replacement);
						return replacementInfo.getReplacements();
					}
					if(((OperationInvocation)assignmentInvocationCoveringTheEntireStatement1).numberOfSubExpressions() == ((OperationInvocation)assignmentInvocationCoveringTheEntireStatement2).numberOfSubExpressions() &&
							assignmentInvocationCoveringTheEntireStatement1.getExpression().contains(".") == assignmentInvocationCoveringTheEntireStatement2.getExpression().contains(".") &&
									assignmentInvocationCoveringTheEntireStatement1.getCoverage().equals(assignmentInvocationCoveringTheEntireStatement2.getCoverage())) {
						return replacementInfo.getReplacements();
					}
				}
				else if(((OperationInvocation)assignmentInvocationCoveringTheEntireStatement1).identicalPipeline((OperationInvocation)assignmentInvocationCoveringTheEntireStatement2)) {
					Replacement replacement = new MethodInvocationReplacement(assignmentInvocationCoveringTheEntireStatement1.actualString(), assignmentInvocationCoveringTheEntireStatement2.actualString(), assignmentInvocationCoveringTheEntireStatement1, assignmentInvocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				String expression1 = assignmentInvocationCoveringTheEntireStatement1.getExpression();
				String expression2 = assignmentInvocationCoveringTheEntireStatement2.getExpression();
				boolean addedParameter = expression1 == null && expression2 != null && container1 != null && container2 != null && parameterNameList2.contains(expression2) && !parameterNameList1.contains(expression2);
				boolean removedParameter = expression1 != null && expression2 == null && container1 != null && container2 != null && parameterNameList1.contains(expression1) && !parameterNameList2.contains(expression1);
				boolean staticVSNonStatic = (expression1 == null && expression2 != null && container1 != null && container1.getClassName().endsWith("." + expression2)) ||
						(expression1 != null && expression2 == null && container2 != null && container2.getClassName().endsWith("." + expression1));
				if(!staticVSNonStatic && modelDiff != null) {
					if(assignmentInvocationCoveringTheEntireStatement1.identicalName(assignmentInvocationCoveringTheEntireStatement2)) {
						if(expression1 != null && expression1.length() > 0 && Character.isUpperCase(expression1.charAt(0)) &&
								expression2 != null && expression2.startsWith(LANG2.THIS_DOT)) {
							staticVSNonStatic = true;
						}
						else if(expression2 != null && expression2.length() > 0 && Character.isUpperCase(expression2.charAt(0)) &&
								expression1 != null && expression1.startsWith(LANG1.THIS_DOT)) {
							staticVSNonStatic = true;
						}
					}
					//the expression of the single call with an expression, which is a static call of an added class
					String staticCallExpression = expression1 == null && expression2 != null && container1 != null ? expression2 :
						expression1 != null && expression2 == null && container2 != null ? expression1 : null;
					if(staticCallExpression != null) {
						String suffix = "." + staticCallExpression;
						for(UMLClass addedClass : modelDiff.getAddedClasses()) {
							if(addedClass.getName().endsWith(suffix)) {
								staticVSNonStatic = true;
								break;
							}
						}
					}
				}
				boolean additionalCaller = assignmentInvocationCoveringTheEntireStatement1.actualString().endsWith("." + assignmentInvocationCoveringTheEntireStatement2.actualString()) ||
						assignmentInvocationCoveringTheEntireStatement2.actualString().endsWith("." + assignmentInvocationCoveringTheEntireStatement1.actualString()) ||
						s2.endsWith("." + s1) || s1.endsWith("." + s2);
				//the statements are scanned for an overlapping extracted variable only when the other conditions do not decide
				if((assignmentInvocationCoveringTheEntireStatement1.identicalName(assignmentInvocationCoveringTheEntireStatement2) || assignmentInvocationCoveringTheEntireStatement1.compatibleName(assignmentInvocationCoveringTheEntireStatement2, false)) &&
						(staticVSNonStatic || additionalCaller || addedParameter || removedParameter || overlappingExtractVariable()) && assignmentInvocationCoveringTheEntireStatement1.identicalOrReplacedArguments(assignmentInvocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap)) {
					Replacement replacement = new MethodInvocationReplacement(assignmentInvocationCoveringTheEntireStatement1.actualString(), assignmentInvocationCoveringTheEntireStatement2.actualString(), assignmentInvocationCoveringTheEntireStatement1, assignmentInvocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			//method invocation is identical if arguments are replaced
			if(assignmentInvocationCoveringTheEntireStatement1 != null && assignmentInvocationCoveringTheEntireStatement2 != null &&
					assignmentInvocationCoveringTheEntireStatement1.identicalExpression(assignmentInvocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap) &&
					assignmentInvocationCoveringTheEntireStatement1.identicalName(assignmentInvocationCoveringTheEntireStatement2) ) {
				for(String key : methodInvocationMap2.keySet()) {
					for(AbstractCall invocation2 : methodInvocationMap2.get(key)) {
						if(invocation2.arguments().size() > 0 && (assignmentInvocationCoveringTheEntireStatement1.identicalOrReplacedArguments(invocation2, replacementInfo, parameterToArgumentMap) || assignmentInvocationCoveringTheEntireStatement1.arguments().size() == 0)) {
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			//method invocation is identical if expression and one arguments are swapped
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					invocationCoveringTheEntireStatement1.identicalWithExpressionArgumentSwap(invocationCoveringTheEntireStatement2)) {
				Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
						invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_EXPRESSION_ARGUMENT_SWAPPED);
				replacementInfo.addReplacement(replacement);
				return replacementInfo.getReplacements();
			}
			//JavaScript str.match(regex) replaced with regex.exec(str), with the crossing replacements of the receiver and the argument replaced by the swap,
			//and the regex literal replaced with its extracted constant, if any
			if(assignmentInvocationCoveringTheEntireStatement1 != null && assignmentInvocationCoveringTheEntireStatement2 != null &&
					assignmentInvocationCoveringTheEntireStatement1.regexMatchSwappedWithExec(assignmentInvocationCoveringTheEntireStatement2)) {
				AbstractCall call1 = assignmentInvocationCoveringTheEntireStatement1;
				AbstractCall call2 = assignmentInvocationCoveringTheEntireStatement2;
				String temp = statement1.getString().replace(call1.actualString(), call2.actualString());
				if(temp.equals(statement2.getString())) {
					Set<Replacement> crossing = new LinkedHashSet<>();
					for(Replacement r : replacementInfo.getReplacements()) {
						if(call1.actualString().contains(r.getBefore()) && call2.actualString().contains(r.getAfter())) {
							crossing.add(r);
						}
					}
					replacementInfo.removeReplacements(crossing);
					String regex1 = call1.getName().equals("match") ? call1.arguments().get(0) : call1.getExpression();
					String regex2 = call2.getName().equals("exec") ? call2.getExpression() : call2.arguments().get(0);
					if(!regex1.equals(regex2)) {
						replacementInfo.addReplacement(new Replacement(regex1, regex2, ReplacementType.VARIABLE_REPLACED_WITH_STRING_LITERAL));
					}
					replacementInfo.addReplacement(new MethodInvocationReplacement(call1.actualString(), call2.actualString(), call1, call2, ReplacementType.METHOD_INVOCATION_EXPRESSION_ARGUMENT_SWAPPED));
					return replacementInfo.getReplacements();
				}
			}
			//Kotlin extension call is identical with the static call having the receiver as first argument, i.e., source.buffer() -> Okio.buffer(source)
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					invocationCoveringTheEntireStatement1.identicalWithExpressionMovedToStaticCallArgument(invocationCoveringTheEntireStatement2, statement1.getMethodInvocations(), statement2.getMethodInvocations())) {
				Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
						invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_EXPRESSION_MOVED_TO_STATIC_CALL_ARGUMENT);
				replacementInfo.addReplacement(replacement);
				return replacementInfo.getReplacements();
			}
			return CONTINUE_MATCHING;
		}

		private Set<Replacement> matchCallsWithChangedArguments() throws RefactoringMinerTimedOutException {
			//method invocation is identical if arguments are wrapped or concatenated
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					invocationCoveringTheEntireStatement1.identicalExpression(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap) &&
					invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2) ) {
				for(String key : methodInvocationMap2.keySet()) {
					for(AbstractCall invocation2 : methodInvocationMap2.get(key)) {
						if(invocationCoveringTheEntireStatement1.identicalOrWrappedArguments(invocation2)) {
							Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
									invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_ARGUMENT_WRAPPED);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
						if(invocationCoveringTheEntireStatement1.identicalOrConcatenatedArguments(invocation2, parameterToArgumentMap)) {
							Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
									invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_ARGUMENT_CONCATENATED);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			//the boolean assertion is inverted and its subject changed with the other replacements, i.e., assertThat(w.isEmpty).isFalse() -> assertThat(w.hasRetainedReferences).isTrue()
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					invertedBooleanAssertionWithReplacedSubject(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, replacementInfo, LANG1, LANG2)) {
				Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.getName(),
						invocationCoveringTheEntireStatement2.getName(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME);
				replacementInfo.addReplacement(replacement);
				return replacementInfo.getReplacements();
			}
			//method invocation has been renamed but the expression and arguments are identical
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null && statement1.getClass().equals(statement2.getClass()) &&
					invocationCoveringTheEntireStatement1.renamedWithIdenticalExpressionAndArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, UMLClassBaseDiff.MAX_OPERATION_NAME_DISTANCE,
							() -> matchPairOfRemovedAddedOperationsWithIdenticalBody(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, operationBodyMapper), argumentsWithVariableDeclarationMapping(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, mappings))) {
				boolean variableDeclarationMatch = true;
				if(variableDeclarations1.size() > 0  && variableDeclarations2.size() > 0 && !variableDeclarations1.toString().equals(variableDeclarations2.toString()) && !invocationCoveringTheEntireStatement1.arguments().equals(invocationCoveringTheEntireStatement2.arguments()) &&
						!argumentsWithVariableDeclarationMapping(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, mappings)) {
					variableDeclarationMatch = false;
				}
				if(variableDeclarations1.size() > 0  && variableDeclarations2.size() > 0 &&
						invocationCoveringTheEntireStatement1.arguments().isEmpty() &&
						!variableDeclarations1.get(0).equalType(variableDeclarations2.get(0)) &&
						!variableDeclarations1.get(0).getVariableName().equals(variableDeclarations2.get(0).getVariableName()) &&
						variableDeclarations1.get(0).getInitializer() != null && variableDeclarations2.get(0).getInitializer() != null &&
						!variableDeclarations1.get(0).getInitializer().getString().equals(variableDeclarations2.get(0).getInitializer().getString())) {
					variableDeclarationMatch = false;
				}
				if(variableDeclarationMatch) {
					Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.getName(),
							invocationCoveringTheEntireStatement2.getName(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			//a call of an operation renamed or moved to another level, whose result is assigned on one side only,
			//i.e., this.maybeReplace(result, obj, key, node); -> flatten = replaceNode(obj, key, node, result); (babel f9480b52)
			if(assignmentInvocationCoveringTheEntireStatement1 != null && assignmentInvocationCoveringTheEntireStatement2 != null &&
					((invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement1.getCoverage().equals(StatementCoverageType.ONLY_CALL) && invocationCoveringTheEntireStatement2 == null) ||
					(invocationCoveringTheEntireStatement2 != null && invocationCoveringTheEntireStatement2.getCoverage().equals(StatementCoverageType.ONLY_CALL) && invocationCoveringTheEntireStatement1 == null)) &&
					variableDeclarations1.isEmpty() && variableDeclarations2.isEmpty() &&
					assignmentInvocationCoveringTheEntireStatement1.renamedWithIdenticalExpressionAndArguments(assignmentInvocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, UMLClassBaseDiff.MAX_OPERATION_NAME_DISTANCE, () -> true, false) &&
					matchPairOfRemovedAddedOperationsWithIdenticalBody(assignmentInvocationCoveringTheEntireStatement1, assignmentInvocationCoveringTheEntireStatement2, operationBodyMapper)) {
				Replacement replacement = new MethodInvocationReplacement(assignmentInvocationCoveringTheEntireStatement1.getName(),
						assignmentInvocationCoveringTheEntireStatement2.getName(), assignmentInvocationCoveringTheEntireStatement1, assignmentInvocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME);
				replacementInfo.addReplacement(replacement);
				return replacementInfo.getReplacements();
			}
			if(invocationCoveringTheEntireStatement1 == null && invocationCoveringTheEntireStatement2 == null && statement1.getLocationInfo().getCodeElementType().equals(statement2.getLocationInfo().getCodeElementType()) && creationMap1.size() == 0 && creationMap2.size() == 0 &&
					methodInvocationMap1.size() == methodInvocationMap2.size() && methodInvocationMap1.size() == 1 && methodInvocations1.size() == methodInvocations2.size() && methodInvocations1.size() == 1) {
				AbstractCall invocation1 = methodInvocationMap1.get(methodInvocations1.iterator().next()).get(0);
				AbstractCall invocation2 = methodInvocationMap2.get(methodInvocations2.iterator().next()).get(0);
				if(invocation1.renamedWithIdenticalExpressionAndArguments(invocation2, replacementInfo, parameterToArgumentMap, UMLClassBaseDiff.MAX_OPERATION_NAME_DISTANCE, () -> matchPairOfRemovedAddedOperationsWithIdenticalBody(invocation1, invocation2, operationBodyMapper), argumentsWithVariableDeclarationMapping(invocation1, invocation2, mappings))) {
					Replacement replacement = new MethodInvocationReplacement(invocation1.getName(),
							invocation2.getName(), invocation1, invocation2, ReplacementType.METHOD_INVOCATION_NAME);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			//handle AbstractExpression
			if(invocationCoveringTheEntireStatement1 == null && statement1 instanceof AbstractExpression && invocationCoveringTheEntireStatement2 != null) {
				for(String key : methodInvocationMap1.keySet()) {
					for(AbstractCall invocation1 : methodInvocationMap1.get(key)) {
						if(invocation1.arguments().size() > 0 && invocationCoveringTheEntireStatement2.arguments().size() > 0 &&
								invocation1.renamedWithIdenticalExpressionAndArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, UMLClassBaseDiff.MAX_OPERATION_NAME_DISTANCE, () -> matchPairOfRemovedAddedOperationsWithIdenticalBody(invocation1, invocationCoveringTheEntireStatement2, operationBodyMapper), argumentsWithVariableDeclarationMapping(invocation1, invocationCoveringTheEntireStatement2, mappings))) {
							Replacement replacement = new MethodInvocationReplacement(invocation1.getName(),
									invocationCoveringTheEntireStatement2.getName(), invocation1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			//method invocation has been renamed and the expression is different but the arguments are identical, and the variable declarations are identical
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					variableDeclarations1.size() > 0 && variableDeclarations1.toString().equals(variableDeclarations2.toString()) &&
					invocationCoveringTheEntireStatement1.variableDeclarationInitializersRenamedWithIdenticalArguments(invocationCoveringTheEntireStatement2)) {
				Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
						invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME_AND_EXPRESSION);
				replacementInfo.addReplacement(replacement);
				return replacementInfo.getReplacements();
			}
			//method invocation has been renamed but the expressions are null and arguments are identical
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					invocationCoveringTheEntireStatement1.renamedWithIdenticalArgumentsAndNoExpression(invocationCoveringTheEntireStatement2, UMLClassBaseDiff.MAX_OPERATION_NAME_DISTANCE, replacementInfo.getLambdaMappers())) {
				Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.getName(),
						invocationCoveringTheEntireStatement2.getName(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME);
				replacementInfo.addReplacement(replacement);
				return replacementInfo.getReplacements();
			}
			//method invocation has been renamed (one name contains the other), one expression is null, but the other is not null, and arguments are identical
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					invocationCoveringTheEntireStatement1.renamedWithDifferentExpressionAndIdenticalArguments(invocationCoveringTheEntireStatement2, replacementInfo.getReplacements(), parameterToArgumentMap)) {
				boolean variableDeclarationInitializer1 =  invocationCoveringTheEntireStatement1.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL);
				boolean variableDeclarationInitializer2 =  invocationCoveringTheEntireStatement2.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL);
				boolean logStatement1 = invocationCoveringTheEntireStatement1.isLog();
				boolean logStatement2 = invocationCoveringTheEntireStatement2.isLog();
				boolean setMatch = (invocationCoveringTheEntireStatement1.getName().equals("set") && !invocationCoveringTheEntireStatement2.getName().equals("set")) ||
						(!invocationCoveringTheEntireStatement1.getName().equals("set") && invocationCoveringTheEntireStatement2.getName().equals("set"));
				boolean getMatch = (invocationCoveringTheEntireStatement1.getName().equals("get") && !invocationCoveringTheEntireStatement2.getName().equals("get")) ||
						(!invocationCoveringTheEntireStatement1.getName().equals("get") && invocationCoveringTheEntireStatement2.getName().equals("get"));
				boolean addMatch = (replacementInfo.containsReplacement(ReplacementType.VARIABLE_REPLACED_WITH_METHOD_INVOCATION) || replacementInfo.containsReplacement(ReplacementType.METHOD_INVOCATION)) &&
						((invocationCoveringTheEntireStatement1.getName().equals("add") && !invocationCoveringTheEntireStatement2.getName().equals("add")) ||
						(!invocationCoveringTheEntireStatement1.getName().equals("add") && invocationCoveringTheEntireStatement2.getName().equals("add")));
				boolean callToAddedOperation = false;
				boolean callToDeletedOperation = false;
				if(classDiff != null) {
					callToAddedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement2, classDiff.getAddedOperations(), container2) != null;
					callToDeletedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement1, classDiff.getRemovedOperations(), container1) != null;
				}
				if(variableDeclarationInitializer1 == variableDeclarationInitializer2 && logStatement1 == logStatement2 && !setMatch && !getMatch && !addMatch && callToAddedOperation == callToDeletedOperation) {
					Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
							invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME_AND_EXPRESSION);
					replacementInfo.addReplacement(replacement);
					if(variableAssignmentWithEverythingReplaced(statement1, statement2, replacementInfo, operationBodyMapper)) {
						return null;
					}
					return replacementInfo.getReplacements();
				}
			}
			//method invocation has been renamed (one name contains the other), both expressions are null, and one contains all the arguments of the other
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					invocationCoveringTheEntireStatement1.renamedWithNoExpressionAndArgumentIntersection(invocationCoveringTheEntireStatement2, replacementInfo.getReplacements(), parameterToArgumentMap,
							classDiff != null ? classDiff.matchesPairOfRemovedAddedOperations(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, container1, container2) : false)) {
				boolean callToAddedOperation = false;
				boolean callToDeletedOperation = false;
				if(classDiff != null && !invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2)) {
					UMLOperation matchedAddedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement2, classDiff.getAddedOperations(), container2);
					if(matchedAddedOperation != null) {
						callToAddedOperation = true;
						for(UMLOperation removedOperation : classDiff.getRemovedOperations()) {
							if(removedOperation.getName().equals(matchedAddedOperation.getName())) {
								callToAddedOperation = false;
								break;
							}
						}
					}
					UMLOperation matchedRemovedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement1, classDiff.getRemovedOperations(), container1);
					if(matchedRemovedOperation != null) {
						callToDeletedOperation = true;
						for(UMLOperation addedOperation : classDiff.getAddedOperations()) {
							if(addedOperation.getName().equals(matchedRemovedOperation.getName())) {
								callToDeletedOperation = false;
								break;
							}
						}
					}
				}
				if(callToAddedOperation == callToDeletedOperation) {
					if(invocationCoveringTheEntireStatement1.inlinedStatementBecomesAdditionalArgument(invocationCoveringTheEntireStatement2, replacementInfo.getReplacements(), statement1, replacementInfo.getStatements1())) {
						Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
								invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_ARGUMENT);
						replacementInfo.addReplacement(replacement);
						return replacementInfo.getReplacements();
					}
					Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
							invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME_AND_ARGUMENT);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			//method invocation has been renamed and arguments changed, but the expressions are identical
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					invocationCoveringTheEntireStatement1.renamedWithIdenticalExpressionAndDifferentArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, UMLClassBaseDiff.MAX_OPERATION_NAME_DISTANCE, replacementInfo.getLambdaMappers(),
							() -> matchPairOfRemovedAddedOperationsWithIdenticalBody(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, operationBodyMapper) ||
							(modelDiff != null && modelDiff.matchesPairOfRemovedAddedOperationsWithIdenticalBody(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, container1, container2, classDiff)))) {
				ReplacementType type = invocationCoveringTheEntireStatement1.getName().equals(invocationCoveringTheEntireStatement2.getName()) ? ReplacementType.METHOD_INVOCATION_ARGUMENT : ReplacementType.METHOD_INVOCATION_NAME_AND_ARGUMENT;
				Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
						invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, type);
				replacementInfo.addReplacement(replacement);
				//calls on receivers identical only after replacements are not the same call evolving, when the declared variables have also everything replaced,
				//i.e., String sha512 = Util.getSHA512(x) -> String[] parts = IdentityMemo.get(x, Block::statementParts), but not boolean result = UriUtil.routeMatchesUri(r, u) -> CloudRoute route = UriUtil.matchRoute(l, s)
				if(!invocationCoveringTheEntireStatement1.identicalExpression(invocationCoveringTheEntireStatement2) &&
						variableDeclarationsWithEverythingReplaced(variableDeclarations1, variableDeclarations2, replacementInfo, LANG1, LANG2, container1, container2, classDiff)) {
					return null;
				}
				if(invocationCoveringTheEntireStatement2.arguments().size() > 0) {
					for(String argument2 : invocationCoveringTheEntireStatement2.arguments()) {
						LeafExpression matchingVariable = null;
						for(LeafExpression variable : statement2.getVariables()) {
							if(argument2.startsWith(variable.getString())) {
								matchingVariable = variable;
								break;
							}
						}
						if(matchingVariable != null) {
							for(AbstractCodeFragment codeFragment : replacementInfo.getStatements2()) {
								if(codeFragment.getString().startsWith(matchingVariable.getString() + "." + "add")) {
									for(String argument1 : invocationCoveringTheEntireStatement1.arguments()) {
										List<LeafExpression> leafExpressions2 = codeFragment.findExpression(argument1);
										if(leafExpressions2.size() == 1) {
											List<LeafExpression> leafExpressions1 = statement1.findExpression(argument1);
											if(leafExpressions1.size() == 1) {
												LeafMapping leafMapping = operationBodyMapper.createLeafMapping(leafExpressions1.get(0), leafExpressions2.get(0), parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
												operationBodyMapper.addMapping(leafMapping);
											}
										}
									}
								}
							}
						}
					}
				}
				invocationCoveringTheEntireStatement1.inlinedStatementBecomesAdditionalArgument(invocationCoveringTheEntireStatement2, replacementInfo.getReplacements(), statement1, replacementInfo.getStatements1());
				return replacementInfo.getReplacements();
			}
			return CONTINUE_MATCHING;
		}

		private Set<Replacement> matchCallsWithinCoveringCall() throws RefactoringMinerTimedOutException {
			if(!methodInvocations1.isEmpty() && invocationCoveringTheEntireStatement2 != null) {
				boolean variableDeclarationMatchedWithNonVariableDeclaration = false;
				if(invocationCoveringTheEntireStatement2.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL)) {
					if(invocationCoveringTheEntireStatement1 != null) {
						if(!invocationCoveringTheEntireStatement1.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL)) {
							variableDeclarationMatchedWithNonVariableDeclaration = true;
						}
						else if(!variableDeclarations1.get(0).getVariableName().equals(variableDeclarations2.get(0).getVariableName()) &&
								!variableDeclarations1.get(0).equalType(variableDeclarations2.get(0))) {
							variableDeclarationMatchedWithNonVariableDeclaration = true;
						}
					}
					else if(creationCoveringTheEntireStatement1 != null) {
						if(!creationCoveringTheEntireStatement1.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL)) {
							variableDeclarationMatchedWithNonVariableDeclaration = true;
						}
						else if(!variableDeclarations1.get(0).getVariableName().equals(variableDeclarations2.get(0).getVariableName()) &&
								!variableDeclarations1.get(0).equalType(variableDeclarations2.get(0))) {
							variableDeclarationMatchedWithNonVariableDeclaration = true;
						}
					}
				}
				// TODO we need further analysis on matching method calls followed by array access
				// length = tf.shape(inputs)[1]
				// https://github.com/asyml/texar/commit/b5b06c0f262413ef62c4bfff996f3189673507b1
				// texar/core/layers.py
				// the code that follows is a temporary solution
				boolean endsWithArrayAccess1 = statement1.getString().endsWith("[0]"+LANG1.STATEMENT_TERMINATION) ||
						statement1.getString().endsWith("[1]"+LANG1.STATEMENT_TERMINATION) ||
						statement1.getString().endsWith("[2]"+LANG1.STATEMENT_TERMINATION);
				boolean endsWithArrayAccess2 = statement2.getString().endsWith("[0]"+LANG2.STATEMENT_TERMINATION) ||
						statement2.getString().endsWith("[1]"+LANG2.STATEMENT_TERMINATION) ||
						statement2.getString().endsWith("[2]"+LANG2.STATEMENT_TERMINATION);
				for(String methodInvocation1 : methodInvocations1) {
					for(AbstractCall operationInvocation1 : methodInvocationMap1.get(methodInvocation1)) {
						if(operationInvocation1.renamedWithIdenticalExpressionAndDifferentArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, UMLClassBaseDiff.MAX_OPERATION_NAME_DISTANCE, replacementInfo.getLambdaMappers()) &&
								!isExpressionOfAnotherMethodInvocation(operationInvocation1, methodInvocationMap1) &&
								!variableDeclarationMatchedWithNonVariableDeclaration &&
								endsWithArrayAccess1 == endsWithArrayAccess2) {
							boolean skip = false;
							int index = statement1.getString().indexOf(methodInvocation1);
							if(index != -1 && statement1.getString().length() > index + methodInvocation1.length()) {
								char nextChar = statement1.getString().charAt(index + methodInvocation1.length());
								if(nextChar == '[') {
									skip = true;
								}
							}
							if(!skip) {
								ReplacementType type = operationInvocation1.getName().equals(invocationCoveringTheEntireStatement2.getName()) ? ReplacementType.METHOD_INVOCATION_ARGUMENT : ReplacementType.METHOD_INVOCATION_NAME_AND_ARGUMENT;
								Replacement replacement = new MethodInvocationReplacement(operationInvocation1.actualString(),
										invocationCoveringTheEntireStatement2.actualString(), operationInvocation1, invocationCoveringTheEntireStatement2, type);
								replacementInfo.addReplacement(replacement);
								return replacementInfo.getReplacements();
							}
						}
					}
				}
			}
			return CONTINUE_MATCHING;
		}

		private Set<Replacement> matchCallsWithDifferentArguments() throws RefactoringMinerTimedOutException {
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) {
				if(invocationCoveringTheEntireStatement1.identicalWithMergedArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, varArgsParameter)) {
					return replacementInfo.getReplacements();
				}
				else if(invocationCoveringTheEntireStatement1.identicalWithDifferentNumberOfArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, varArgsParameter)) {
					Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
							invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_ARGUMENT);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				else if(LANG1.equals(Constants.CPP) && LANG2.equals(Constants.CPP) &&
						StringBasedHeuristics.differOnlyInLastInitializerListElements(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2())) {
					//the fields removed from (or added to) an aggregate initialized by a braced list, i.e., results.push_back({std::move(config), Failure{...}, absl::ZeroDuration(), 0});
					//-> compilation_failures.push_back({std::move(maybe_candidate.config), Tuner::Failure{...}}); whose elements are positional
					Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
							invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_ARGUMENT);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				else if(invocationCoveringTheEntireStatement1.inlinedStatementBecomesAdditionalArgument(invocationCoveringTheEntireStatement2, replacementInfo.getReplacements(), statement1, replacementInfo.getStatements1())) {
					Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
							invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_ARGUMENT);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			if(assignmentInvocationCoveringTheEntireStatement1 != null && assignmentInvocationCoveringTheEntireStatement2 != null) {
				if(assignmentInvocationCoveringTheEntireStatement1.identicalWithDifferentNumberOfArguments(assignmentInvocationCoveringTheEntireStatement2)) {
					Replacement replacement = new MethodInvocationReplacement(assignmentInvocationCoveringTheEntireStatement1.actualString(),
							assignmentInvocationCoveringTheEntireStatement2.actualString(), assignmentInvocationCoveringTheEntireStatement1, assignmentInvocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_ARGUMENT);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				if(classDiff != null) {
					AbstractCall fieldAssignmentInvocationCoveringTheEntireStatement1 = statement1.fieldAssignmentInvocationCoveringEntireStatement(classDiff);
					AbstractCall fieldAssignmentInvocationCoveringTheEntireStatement2 = statement2.fieldAssignmentInvocationCoveringEntireStatement(classDiff);
					if(fieldAssignmentInvocationCoveringTheEntireStatement1 != null && fieldAssignmentInvocationCoveringTheEntireStatement2 != null) {
						String assignedField1 = statement1.getString().substring(0, statement1.getString().indexOf(LANG1.ASSIGNMENT));
						String assignedField2 = statement2.getString().substring(0, statement2.getString().indexOf(LANG2.ASSIGNMENT));
						if(assignedField1.equals(assignedField2) && fieldAssignmentInvocationCoveringTheEntireStatement1.identicalName(fieldAssignmentInvocationCoveringTheEntireStatement2)) {
							Replacement replacement = new MethodInvocationReplacement(fieldAssignmentInvocationCoveringTheEntireStatement1.actualString(),
									fieldAssignmentInvocationCoveringTheEntireStatement2.actualString(), fieldAssignmentInvocationCoveringTheEntireStatement1, fieldAssignmentInvocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_ARGUMENT);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			if(!methodInvocations1.isEmpty() && invocationCoveringTheEntireStatement2 != null) {
				for(String methodInvocation1 : methodInvocations1) {
					for(AbstractCall operationInvocation1 : methodInvocationMap1.get(methodInvocation1)) {
						if(operationInvocation1.identicalWithMergedArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, varArgsParameter)) {
							return replacementInfo.getReplacements();
						}
						else if(operationInvocation1.identicalWithDifferentNumberOfArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, varArgsParameter)) {
							Replacement replacement = new MethodInvocationReplacement(operationInvocation1.actualString(),
									invocationCoveringTheEntireStatement2.actualString(), operationInvocation1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_ARGUMENT);
							replacementInfo.addReplacement(replacement);
							//a call nested in the initializer of a renamed variable is not the initializer of the other declaration, as the call around it is dropped,
							//i.e., storyEstimatesSchema = object({ ..., state: literal("open", "closed"), ... }) -> boardFieldSchema = literal("story_points", "priority", "risk")
							if(variableDeclarationsWithEverythingReplaced(variableDeclarations1, variableDeclarations2, replacementInfo, LANG1, LANG2, container1, container2, classDiff)) {
								return null;
							}
							return replacementInfo.getReplacements();
						}
						else if(operationInvocation1.inlinedStatementBecomesAdditionalArgument(invocationCoveringTheEntireStatement2, replacementInfo.getReplacements(), statement1, replacementInfo.getStatements1())) {
							Replacement replacement = new MethodInvocationReplacement(operationInvocation1.actualString(),
									invocationCoveringTheEntireStatement2.actualString(), operationInvocation1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_ARGUMENT);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					invocationCoveringTheEntireStatement1.getName().equals("add") && invocationCoveringTheEntireStatement2.getName().equals("setWidget") &&
					invocationCoveringTheEntireStatement1.getExpression() != null && invocationCoveringTheEntireStatement2.getExpression() != null &&
					invocationCoveringTheEntireStatement1.argumentIntersection(invocationCoveringTheEntireStatement2).size() > 0) {
				if(invocationCoveringTheEntireStatement1.identicalExpression(invocationCoveringTheEntireStatement2)) {
					Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
							invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				for(Replacement r : replacementInfo.getReplacements()) {
					if(invocationCoveringTheEntireStatement1.getExpression().equals(r.getBefore()) && invocationCoveringTheEntireStatement2.getExpression().equals(r.getAfter())) {
						Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
								invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME_AND_EXPRESSION);
						replacementInfo.addReplacement(replacement);
						return replacementInfo.getReplacements();
					}
				}
			}
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					invocationCoveringTheEntireStatement1.getExpression() != null && invocationCoveringTheEntireStatement2.getExpression() != null &&
					invocationCoveringTheEntireStatement1.getExpression().toLowerCase().contains("log") && invocationCoveringTheEntireStatement2.getExpression().toLowerCase().contains("log")) {
				//check for added inner class, which requires the model diff, otherwise match the camel case tokens of the new logger method with the old logger arguments
				UMLClass addedInnerClass = null;
				List<UMLClass> addedClasses = modelDiff != null ? modelDiff.getAddedClasses() : Collections.emptyList();
				for(UMLClass c : addedClasses) {
					if(c.getName().startsWith(container1.getClassName() + ".") && c.getName().startsWith(container2.getClassName() + ".")) {
						addedInnerClass = c;
						break;
					}
				}
				if(addedInnerClass != null) {
					for(UMLOperation operation : addedInnerClass.getOperations()) {
						if(invocationCoveringTheEntireStatement2.matchesOperation(operation, container2, classDiff, modelDiff)) {
							String[] tokens = LeafType.splitCamelCase(invocationCoveringTheEntireStatement2.getName());
							boolean match = false;
							for(String argument1 : invocationCoveringTheEntireStatement1.arguments()) {
								String arg = argument1.toLowerCase();
								int matchingTokens = 0;
								for(String token : tokens) {
									if(arg.contains(token.toLowerCase())) {
										matchingTokens++;
									}
								}
								int matchingArguments = 0;
								for(String arg2 : invocationCoveringTheEntireStatement2.arguments()) {
									if(argument1.contains(arg2) || containsInArguments(invocationCoveringTheEntireStatement1, arg2)) {
										matchingArguments++;
									}
									else if(arg2.contains(".")) {
										String prefix = arg2.substring(0, arg2.indexOf("."));
										if(argument1.contains(prefix) || containsInArguments(invocationCoveringTheEntireStatement1, prefix)) {
											matchingArguments++;
										}
									}
								}
								if(tokens.length == matchingTokens && matchingArguments == invocationCoveringTheEntireStatement2.arguments().size()) {
									match = true;
									break;
								}
							}
							if(match) {
								Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
										invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
								replacementInfo.addReplacement(replacement);
								return replacementInfo.getReplacements();
							}
						}
					}
				}
				else {
					String[] tokens = LeafType.splitCamelCase(invocationCoveringTheEntireStatement2.getName());
					boolean match = false;
					for(String argument1 : invocationCoveringTheEntireStatement1.arguments()) {
						String arg = argument1.toLowerCase();
						int matchingTokens = 0;
						for(String token : tokens) {
							if(arg.contains(token.toLowerCase())) {
								matchingTokens++;
							}
						}
						int matchingArguments = 0;
						for(String arg2 : invocationCoveringTheEntireStatement2.arguments()) {
							if(argument1.contains(arg2) || containsInArguments(invocationCoveringTheEntireStatement1, arg2)) {
								matchingArguments++;
							}
							else if(arg2.contains(".")) {
								String prefix = arg2.substring(0, arg2.indexOf("."));
								if(argument1.contains(prefix) || containsInArguments(invocationCoveringTheEntireStatement1, prefix)) {
									matchingArguments++;
								}
							}
						}
						if(tokens.length == matchingTokens && matchingArguments == invocationCoveringTheEntireStatement2.arguments().size()) {
							match = true;
							break;
						}
					}
					if(match) {
						Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
								invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
						replacementInfo.addReplacement(replacement);
						return replacementInfo.getReplacements();
					}
				}
			}
			return CONTINUE_MATCHING;
		}

		private Set<Replacement> matchReturnedArguments() throws RefactoringMinerTimedOutException {
			Replacement r;
			if(invocationCoveringTheEntireStatement1 != null && (r = invocationCoveringTheEntireStatement1.makeReplacementForReturnedArgument(replacementInfo.getArgumentizedString2())) != null) {
				replacementInfo.addReplacement(r);
				addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
				return replacementInfo.getReplacements();
			}
			else if(invocationCoveringTheEntireStatement1 != null && (r = invocationCoveringTheEntireStatement1.makeReplacementForReturnedArgument(statement2.getString())) != null) {
				replacementInfo.addReplacement(r);
				addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
				return replacementInfo.getReplacements();
			}
			else if(invocationCoveringTheEntireStatement1 != null && (r = invocationCoveringTheEntireStatement1.makeReplacementForAllArgumentsReturned(statement2.getString(), container2)) != null) {
				replacementInfo.addReplacement(r);
				addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
				return replacementInfo.getReplacements();
			}
			for(String methodInvocation1 : methodInvocations1) {
				for(AbstractCall operationInvocation1 : methodInvocationMap1.get(methodInvocation1)) {
					if((statement1.getString().endsWith(methodInvocation1 + LANG1.STATEMENT_TERMINATION) || statement1.getString().startsWith(methodInvocation1 + ".")) && (r = operationInvocation1.makeReplacementForReturnedArgument(replacementInfo.getArgumentizedString2())) != null) {
						if(!variableReturn2) {
							replacementInfo.addReplacement(r);
							addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
							return replacementInfo.getReplacements();
						}
					}
					else if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT) && (r = operationInvocation1.makeReplacementForReturnedArgument(replacementInfo.getArgumentizedString2())) != null) {
						if(!variableReturn2) {
							replacementInfo.addReplacement(r);
							addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			//check if the argument of the method call in the second statement is returned in the first statement
			if(invocationCoveringTheEntireStatement2 != null && (r = invocationCoveringTheEntireStatement2.makeReplacementForWrappedCall(replacementInfo.getArgumentizedString1(), replacementInfo)) != null) {
				replacementInfo.addReplacement(r);
				addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
				return replacementInfo.getReplacements();
			}
			if(invocationCoveringTheEntireStatement2 != null && (r = invocationCoveringTheEntireStatement2.makeReplacementForWrappedLambda(replacementInfo.getArgumentizedString1())) != null) {
				replacementInfo.addReplacement(r);
				return replacementInfo.getReplacements();
			}
			for(String methodInvocation2 : methodInvocations2) {
				for(AbstractCall operationInvocation2 : methodInvocationMap2.get(methodInvocation2)) {
					if((statement2.getString().endsWith(methodInvocation2 + LANG2.STATEMENT_TERMINATION) || statement2.getString().startsWith(methodInvocation2 + ".")) && (r = operationInvocation2.makeReplacementForWrappedCall(replacementInfo.getArgumentizedString1(), replacementInfo)) != null) {
						if(!variableReturn1) {
							replacementInfo.addReplacement(r);
							addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			return CONTINUE_MATCHING;
		}

		//the elements of a list are only added or only removed, i.e., const m: T[] = ['a', 'b']; -> const m: T[] = ['a', 'b', 'c'];
		private Set<Replacement> matchCollectionLiterals() {
			if(!(statement1 instanceof AbstractStatement) || !(statement2 instanceof AbstractStatement)) {
				return CONTINUE_MATCHING;
			}
			for(CollectionLiteral literal1 : statement1.getCollectionLiterals()) {
				for(CollectionLiteral literal2 : statement2.getCollectionLiterals()) {
					if(!literal1.getString().equals(literal2.getString()) && literal1.containsOrIsContainedIn(literal2) &&
							(initializesSameVariable(literal1, literal2) || sameCodeAround(literal1, literal2))) {
						replacementInfo.addReplacement(new Replacement(literal1.getString(), literal2.getString(), ReplacementType.COLLECTION_LITERAL));
						return replacementInfo.getReplacements();
					}
				}
			}
			return CONTINUE_MATCHING;
		}

		//the type of the variable may change, i.e., const m: Exclude<T, 'c'>[] = ['a', 'b']; -> const m: T[] = ['a', 'b', 'c'];
		private boolean initializesSameVariable(CollectionLiteral literal1, CollectionLiteral literal2) {
			return variableDeclarations1.size() == 1 && variableNames(variableDeclarations1).equals(variableNames(variableDeclarations2)) &&
					isInitializer(variableDeclarations1.get(0), literal1) && isInitializer(variableDeclarations2.get(0), literal2);
		}

		private static boolean isInitializer(VariableDeclaration declaration, CollectionLiteral literal) {
			return declaration.getInitializer() != null && declaration.getInitializer().getString().equals(literal.getString());
		}

		//the statements differ only in the literal, i.e., return [x, y]; -> return [x, y, z];
		//but not the values of a variable declared before, which may be assigned many times, i.e., argv = {"binary_name", "--no-mmap"};
		private boolean sameCodeAround(CollectionLiteral literal1, CollectionLiteral literal2) {
			if(!statement1.getAssignments().isEmpty() || !statement2.getAssignments().isEmpty()) {
				return false;
			}
			String s1 = statement1.getString();
			String s2 = statement2.getString();
			int start = s1.lastIndexOf(literal1.getString());
			return start > 0 && start == s2.lastIndexOf(literal2.getString()) && s1.substring(0, start).equals(s2.substring(0, start)) &&
					s1.substring(start + literal1.getString().length()).equals(s2.substring(start + literal2.getString().length()));
		}

		private Set<Replacement> matchAssignedArguments() throws RefactoringMinerTimedOutException {
			Replacement r;
			if(rightHandSideReplacements != null) {
				replacementInfo.addReplacements(new LinkedHashSet<>(rightHandSideReplacements));
				return replacementInfo.getReplacements();
			}
			//check if the argument of the method call in the second statement is the right hand side of an assignment in the first statement
			if(invocationCoveringTheEntireStatement2 != null &&
					(r = invocationCoveringTheEntireStatement2.makeReplacementForAssignedArgument(replacementInfo.getArgumentizedString1())) != null &&
					(methodInvocationMap1.containsKey(r.getBefore()) || methodInvocationMap1.containsKey(r.getAfter()))) {
				replacementInfo.addReplacement(r);
				return replacementInfo.getReplacements();
			}
			//check if the expression of the method call in the second statement is the right hand side of an assignment in the first statement
			//the type of the variable may change with the call, i.e., Map<K, Collection<A>> m = b.asMap(); -> Map<N, List<A>> m = b;
			boolean sameVariables = variableDeclarations1.size() > 0 && variableNames(variableDeclarations1).equals(variableNames(variableDeclarations2));
			if(invocationCoveringTheEntireStatement2 != null && sameVariables &&
					(r = invocationCoveringTheEntireStatement2.makeReplacementForAssignedExpression(replacementInfo.getArgumentizedString1())) != null) {
				replacementInfo.addReplacement(r);
				return replacementInfo.getReplacements();
			}
			//check if the expression of the method call in the first statement is the right hand side of an assignment in the second statement
			if(invocationCoveringTheEntireStatement1 != null && sameVariables &&
					(r = invocationCoveringTheEntireStatement1.makeReplacementForAssignedExpression(replacementInfo.getArgumentizedString2())) != null) {
				replacementInfo.addReplacement(new Replacement(r.getAfter(), r.getBefore(), r.getType()));
				return replacementInfo.getReplacements();
			}
			//check if the method call in the second statement is the expression (or sub-expression) of the method invocation in the first statement
			if(invocationCoveringTheEntireStatement2 != null) {
				for(String key1 : methodInvocationMap1.keySet()) {
					for(AbstractCall invocation1 : methodInvocationMap1.get(key1)) {
						if(statement1.getString().endsWith(key1 + LANG1.STATEMENT_TERMINATION)) {
							if(methodInvocationMap2.keySet().contains(invocation1.getExpression())) {
								Replacement replacement = new MethodInvocationReplacement(invocation1.actualString(),
										invocationCoveringTheEntireStatement2.actualString(), invocation1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
								replacementInfo.addReplacement(replacement);
								if(variableDeclarationsWithEverythingReplaced(variableDeclarations1, variableDeclarations2, replacementInfo, LANG1, LANG2, container1, container2, classDiff) &&
										invocationCoveringTheEntireStatement2.arguments().contains(invocation1.getExpression()) &&
										!statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
										!statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
									return null;
								}
								if(statement1.isLogCall() == statement2.isLogCall()) {
									return replacementInfo.getReplacements();
								}
							}
							if(invocation1 instanceof OperationInvocation) {
								Set<AbstractCodeFragment> additionallyMatchedStatements2 = new LinkedHashSet<AbstractCodeFragment>();
								for(String subExpression1 : ((OperationInvocation)invocation1).getSubExpressions()) {
									if(methodInvocationMap2.keySet().contains(subExpression1)) {
										AbstractCall subOperationInvocation1 = null;
										for(String key : methodInvocationMap1.keySet()) {
											if(key.endsWith(subExpression1)) {
												subOperationInvocation1 = methodInvocationMap1.get(key).get(0);
												break;
											}
										}
										if(additionallyMatchedStatements2.size() > 0) {
											CompositeReplacement composite = new CompositeReplacement(subExpression1,
													invocationCoveringTheEntireStatement2.actualString(), new LinkedHashSet<>(), additionallyMatchedStatements2);
											replacementInfo.addReplacement(composite);
										}
										Replacement replacement = new MethodInvocationReplacement(subExpression1,
												invocationCoveringTheEntireStatement2.actualString(), subOperationInvocation1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
										replacementInfo.addReplacement(replacement);
										return replacementInfo.getReplacements();
									}
									for(AbstractCodeFragment codeFragment : replacementInfo.getStatements2()) {
										AbstractCall invocationCoveringEntireCodeFragment = codeFragment.invocationCoveringEntireFragment();
										if(invocationCoveringEntireCodeFragment != null && subExpression1.equals(invocationCoveringEntireCodeFragment.actualString())) {
											additionallyMatchedStatements2.add(codeFragment);
										}
									}
								}
							}
						}
						else if(statement1 instanceof AbstractExpression && invocation1.getName().equals("isPresent") && invocation1.getExpression() != null &&
								(invocationCoveringTheEntireStatement2.getName().equals("ifPresent") || invocationCoveringTheEntireStatement2.getName().equals("ifPresentOrElse")) &&
								invocationCoveringTheEntireStatement2.arguments().size() >= 1) {
							if(invocationCoveringTheEntireStatement2.arguments().get(0).startsWith(invocation1.getExpression() + LANG2.LAMBDA_ARROW)) {
								Replacement replacement = new MethodInvocationReplacement(invocation1.actualString(),
										invocationCoveringTheEntireStatement2.actualString(), invocation1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
								replacementInfo.addReplacement(replacement);
								return replacementInfo.getReplacements();
							}
							else if(invocationCoveringTheEntireStatement2.getExpression() != null && invocationCoveringTheEntireStatement2.getExpression().equals(invocation1.getExpression()) &&
									invocationCoveringTheEntireStatement2.arguments().get(0).contains(LANG2.LAMBDA_ARROW)) {
								Replacement replacement = new MethodInvocationReplacement(invocation1.actualString(),
										invocationCoveringTheEntireStatement2.actualString(), invocation1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
								replacementInfo.addReplacement(replacement);
								return replacementInfo.getReplacements();
							}
						}
					}
				}
			}
			//check if the method call in the first statement is the expression (or sub-expression) of the method invocation in the second statement
			if(invocationCoveringTheEntireStatement1 != null) {
				for(String key2 : methodInvocationMap2.keySet()) {
					for(AbstractCall invocation2 : methodInvocationMap2.get(key2)) {
						if(statement2.getString().endsWith(key2 + LANG2.STATEMENT_TERMINATION)) {
							if(methodInvocationMap1.keySet().contains(invocation2.getExpression())) {
								Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
										invocation2.actualString(), invocationCoveringTheEntireStatement1, invocation2, ReplacementType.METHOD_INVOCATION);
								replacementInfo.addReplacement(replacement);
								if(variableDeclarationsWithEverythingReplaced(variableDeclarations1, variableDeclarations2, replacementInfo, LANG1, LANG2, container1, container2, classDiff) &&
										invocationCoveringTheEntireStatement1.arguments().contains(invocation2.getExpression()) &&
										!statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
										!statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
									return null;
								}
								return replacementInfo.getReplacements();
							}
							if(invocation2 instanceof OperationInvocation) {
								Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<AbstractCodeFragment>();
								for(String subExpression2 : ((OperationInvocation)invocation2).getSubExpressions()) {
									if(methodInvocationMap1.keySet().contains(subExpression2)) {
										AbstractCall subOperationInvocation2 = null;
										for(String key : methodInvocationMap2.keySet()) {
											if(key.endsWith(subExpression2)) {
												subOperationInvocation2 = methodInvocationMap2.get(key).get(0);
												break;
											}
										}
										if(additionallyMatchedStatements1.size() > 0) {
											CompositeReplacement composite = new CompositeReplacement(invocationCoveringTheEntireStatement1.actualString(),
													subExpression2, additionallyMatchedStatements1, new LinkedHashSet<>());
											replacementInfo.addReplacement(composite);
										}
										if(subOperationInvocation2 != null) {
											Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
													subExpression2, invocationCoveringTheEntireStatement1, subOperationInvocation2, ReplacementType.METHOD_INVOCATION);
											replacementInfo.addReplacement(replacement);
											return replacementInfo.getReplacements();
										}
									}
									for(AbstractCodeFragment codeFragment : replacementInfo.getStatements1()) {
										AbstractCall invocationCoveringEntireCodeFragment = codeFragment.invocationCoveringEntireFragment();
										if(invocationCoveringEntireCodeFragment != null && subExpression2.equals(invocationCoveringEntireCodeFragment.actualString())) {
											additionallyMatchedStatements1.add(codeFragment);
										}
									}
								}
							}
						}
					}
				}
			}
			return CONTINUE_MATCHING;
		}

		private Set<Replacement> matchAssertionConversions() throws RefactoringMinerTimedOutException {
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) {
				//assertTrue() to fluid assertThat().isTrue() conversion
				//assertSame() to fluid assertThat().isSameAs()
				//assertFalse() to fluid assertThat().isFalse() conversion
				//assertEquals() to fluid assertThat().isEqualTo()
				//assertArrayEquals() to fluid assertThat().isEqualTo()
				//assertEquals() to fluid assertThat().hasValue()
				//assertNull() to fluid assertThat().isNull()
				//assertNotNull() to fluid assertThat().isNotNull()
				//assertThat(empty()) to fluid assertThat().isEmpty()
				//assertThat(equalTo(false)) to assertThat().isFalse()
				//assertThat(equalTo(x)) to assertThat().isEqualTo(x)
				//assertThat(containsInAnyOrder()) to fluid assertThat().containsExactlyInAnyOrder()
				//assertThat(contains()) to fluid assertThat().containsExactly()
				//assertThat(lessThanOrEqualTo()) to fluid assertThat().isLessThanOrEqualTo()
				//assertThat(greaterThanOrEqualTo()) to fluid assertThat().isGreaterThanOrEqualTo()
				//assertThat(instanceOf()) to fluid assertThat().isInstanceOf()
				//assertTrue(isEmpty()) to fluid assertThat().isEmpty()
				//assertTrue(instanceof) to fluid assertThat().isInstanceOf()
				//assertThat(is()) to fluid assertThat().is()
				//assertTrue(>0) to fluid assertThat().isPositive()
				//assertTrue(<0) to fluid assertThat().isNegative()
				//assertTrue(==0) to fluid assertThat().isZero()
				//assertTrue(x < y) to fluid assertThat(x).isLessThan(y), and similarly for >, <=, >=
				//assertEquals(y, x.size()) to assertThat(x).hasSize(y)
				//assertThat(x.size(), is(y)) to assertThat(x).hasSize(y), where the Kotlin matcher is `is`(y)
				if((invocationCoveringTheEntireStatement1.getName().equals("assertTrue") && invocationCoveringTheEntireStatement2.getName().equals("isTrue")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertSame") && invocationCoveringTheEntireStatement2.getName().equals("isSameAs")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertFalse") && invocationCoveringTheEntireStatement2.getName().equals("isFalse")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertNull") && invocationCoveringTheEntireStatement2.getName().equals("isNull")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertNotNull") && invocationCoveringTheEntireStatement2.getName().equals("isNotNull")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertEquals") && invocationCoveringTheEntireStatement2.getName().equals("isEqualTo")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertNotEquals") && invocationCoveringTheEntireStatement2.getName().equals("isNotEqualTo")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertArrayEquals") && invocationCoveringTheEntireStatement2.getName().equals("isEqualTo")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertEquals") && invocationCoveringTheEntireStatement2.getName().equals("hasValue")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertEquals") && invocationCoveringTheEntireStatement2.getName().equals("hasSize") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.arguments().get(1).contains("size()")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertThat") && invocationCoveringTheEntireStatement2.getName().equals("hasSize") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && (invocationCoveringTheEntireStatement1.arguments().get(1).contains("equalTo(") || invocationCoveringTheEntireStatement1.arguments().get(1).contains("is(") || invocationCoveringTheEntireStatement1.arguments().get(1).contains("`is`("))) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertEquals") && invocationCoveringTheEntireStatement2.getName().equals("isZero") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 0 && invocationCoveringTheEntireStatement1.arguments().get(0).startsWith("0")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertEquals") && invocationCoveringTheEntireStatement2.getName().equals("isOne") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 0 && invocationCoveringTheEntireStatement1.arguments().get(0).startsWith("1")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertEquals") && (invocationCoveringTheEntireStatement2.getName().equals("containsExactly") || invocationCoveringTheEntireStatement2.getName().equals("containsOnly")) &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.arguments().get(1).contains(".of(")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertThat") && invocationCoveringTheEntireStatement2.getName().equals("isEmpty") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.arguments().get(1).contains("empty()")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertThat") && invocationCoveringTheEntireStatement2.getName().equals("isFalse") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.arguments().get(1).contains("equalTo(false)")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertThat") && invocationCoveringTheEntireStatement2.getName().equals("isTrue") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.arguments().get(1).contains("equalTo(true)")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertThat") && invocationCoveringTheEntireStatement2.getName().equals("isEqualTo") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && (invocationCoveringTheEntireStatement1.arguments().get(1).contains("equalTo(") || invocationCoveringTheEntireStatement1.arguments().get(1).contains("is("))) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertThat") && (invocationCoveringTheEntireStatement2.getName().equals("containsExactlyInAnyOrder") || invocationCoveringTheEntireStatement2.getName().equals("containsExactly")) &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.arguments().get(1).contains("containsInAnyOrder(")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertThat") && invocationCoveringTheEntireStatement2.getName().equals("containsExactly") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.arguments().get(1).contains("contains(")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertThat") && invocationCoveringTheEntireStatement2.getName().equals("isGreaterThanOrEqualTo") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.arguments().get(1).contains("greaterThanOrEqualTo(")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertThat") && invocationCoveringTheEntireStatement2.getName().equals("isLessThanOrEqualTo") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.arguments().get(1).contains("lessThanOrEqualTo(")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertThat") && invocationCoveringTheEntireStatement2.getName().equals("isInstanceOf") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.arguments().get(1).contains("instanceOf(")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertThat") && invocationCoveringTheEntireStatement2.getName().equals("is") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.arguments().get(1).contains("is(")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertTrue") && invocationCoveringTheEntireStatement2.getName().equals("isEmpty") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 0 && invocationCoveringTheEntireStatement1.arguments().get(0).contains("isEmpty()")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertTrue") && invocationCoveringTheEntireStatement2.getName().equals("isInstanceOf") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 0 && invocationCoveringTheEntireStatement1.arguments().get(0).contains(" instanceof ")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertTrue") && invocationCoveringTheEntireStatement2.getName().equals("isPositive") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 0 && invocationCoveringTheEntireStatement1.arguments().get(0).contains(" > 0")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertTrue") && invocationCoveringTheEntireStatement2.getName().equals("isNegative") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 0 && invocationCoveringTheEntireStatement1.arguments().get(0).contains(" < 0")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertTrue") && invocationCoveringTheEntireStatement2.getName().equals("isZero") &&
								invocationCoveringTheEntireStatement1.arguments().size() > 0 && invocationCoveringTheEntireStatement1.arguments().get(0).contains(" == 0")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("assertTrue") && comparisonOperatorOfAssertion(invocationCoveringTheEntireStatement2.getName()) != null &&
								invocationCoveringTheEntireStatement1.arguments().size() > 0 && invocationCoveringTheEntireStatement1.arguments().get(invocationCoveringTheEntireStatement1.arguments().size()-1).contains(comparisonOperatorOfAssertion(invocationCoveringTheEntireStatement2.getName())))) {
					for(String key2 : methodInvocationMap2.keySet()) {
						for(AbstractCall invocation2 : methodInvocationMap2.get(key2)) {
							if(invocation2.getName().equals("assertThat")) {
								List<String> arguments = invocation2.arguments();
								if(arguments.size() == 1) {
									for(String arg : invocationCoveringTheEntireStatement1.arguments()) {
										if(operationBodyMapper.getArgumentizedString(statement2).contains(arg)) {
											Replacement replacement = new MethodInvocationReplacement(
													invocationCoveringTheEntireStatement1.actualString(), invocation2.actualString(),
													invocationCoveringTheEntireStatement1, invocation2, ReplacementType.ASSERTION_CONVERSION);
											replacementInfo.addReplacement(replacement);
											return replacementInfo.getReplacements();
										}
										else if(arg.contains(".")) {
											String trim = arg.substring(arg.indexOf(".") + 1, arg.length());
											if(operationBodyMapper.getArgumentizedString(statement2).contains(trim)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocationCoveringTheEntireStatement1.actualString(), invocation2.actualString(),
														invocationCoveringTheEntireStatement1, invocation2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										if(arg.contains(" instanceof ")) {
											String before = arg.substring(0, arg.indexOf(" instanceof "));
											String after = arg.substring(arg.indexOf(" instanceof ") + " instanceof ".length(), arg.length());
											if(operationBodyMapper.getArgumentizedString(statement2).contains(before) && operationBodyMapper.getArgumentizedString(statement2).contains(after)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocationCoveringTheEntireStatement1.actualString(), invocation2.actualString(),
														invocationCoveringTheEntireStatement1, invocation2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(comparisonOperatorOfAssertion(invocationCoveringTheEntireStatement2.getName()) != null && arg.contains(comparisonOperatorOfAssertion(invocationCoveringTheEntireStatement2.getName()))) {
											String operator = comparisonOperatorOfAssertion(invocationCoveringTheEntireStatement2.getName());
											String before = arg.substring(0, arg.indexOf(operator));
											String after = arg.substring(arg.indexOf(operator) + operator.length(), arg.length());
											if(arguments.get(0).equals(before) && invocationCoveringTheEntireStatement2.arguments().size() == 1 && invocationCoveringTheEntireStatement2.arguments().get(0).equals(after)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocationCoveringTheEntireStatement1.actualString(), invocation2.actualString(),
														invocationCoveringTheEntireStatement1, invocation2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(arg.contains(" > 0")) {
											String before = arg.substring(0, arg.indexOf(" > 0"));
											if(operationBodyMapper.getArgumentizedString(statement2).contains(before)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocationCoveringTheEntireStatement1.actualString(), invocation2.actualString(),
														invocationCoveringTheEntireStatement1, invocation2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(arg.contains(" < 0")) {
											String before = arg.substring(0, arg.indexOf(" < 0"));
											if(operationBodyMapper.getArgumentizedString(statement2).contains(before)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocationCoveringTheEntireStatement1.actualString(), invocation2.actualString(),
														invocationCoveringTheEntireStatement1, invocation2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(arg.contains(" == 0")) {
											String before = arg.substring(0, arg.indexOf(" == 0"));
											if(operationBodyMapper.getArgumentizedString(statement2).contains(before)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocationCoveringTheEntireStatement1.actualString(), invocation2.actualString(),
														invocationCoveringTheEntireStatement1, invocation2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(arg.endsWith(".isEmpty()")) {
											String before = arg.substring(0, arg.indexOf(".isEmpty()"));
											if(operationBodyMapper.getArgumentizedString(statement2).contains(before)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocationCoveringTheEntireStatement1.actualString(), invocation2.actualString(),
														invocationCoveringTheEntireStatement1, invocation2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(arg.endsWith(".size()") || arg.endsWith(".size")) {
											String before = arg.substring(0, arg.lastIndexOf(".size"));
											if(operationBodyMapper.getArgumentizedString(statement2).contains(before) && assertsSize(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocationCoveringTheEntireStatement1.actualString(), invocation2.actualString(),
														invocationCoveringTheEntireStatement1, invocation2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else {
											for(AbstractCodeFragment fragment2 : replacementInfo.getStatements2()) {
												VariableDeclaration variableDeclaration = fragment2.getVariableDeclaration(arguments.get(0));
												if(variableDeclaration != null && variableDeclaration.getInitializer() != null &&
														variableDeclaration.getInitializer().getString().equals(arg)) {
													Replacement replacement = new MethodInvocationReplacement(
															invocationCoveringTheEntireStatement1.actualString(), invocation2.actualString(),
															invocationCoveringTheEntireStatement1, invocation2, ReplacementType.ASSERTION_CONVERSION);
													replacementInfo.addReplacement(replacement);
													return replacementInfo.getReplacements();
												}
											}
										}
									}
								}
							}
						}
						}
					}
					else if(advancedAssertJTypeNarrowingConversion(statement1, statement2, methodInvocationMap1, methodInvocationMap2,
							invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, container1, container2, replacementInfo)) {
						return replacementInfo.getReplacements();
					}
					//fluid assertThat().isTrue() to assertTrue() conversion
					else if((invocationCoveringTheEntireStatement1.getName().equals("isTrue") && invocationCoveringTheEntireStatement2.getName().equals("assertTrue")) ||
							(invocationCoveringTheEntireStatement1.getName().equals("isSameAs") && invocationCoveringTheEntireStatement2.getName().equals("assertSame")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("isFalse") && invocationCoveringTheEntireStatement2.getName().equals("assertFalse")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("isNull") && invocationCoveringTheEntireStatement2.getName().equals("assertNull")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("isNotNull") && invocationCoveringTheEntireStatement2.getName().equals("assertNotNull")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("isEqualTo") && invocationCoveringTheEntireStatement2.getName().equals("assertEquals")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("isNotEqualTo") && invocationCoveringTheEntireStatement2.getName().equals("assertNotEquals")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("isEqualTo") && invocationCoveringTheEntireStatement2.getName().equals("assertArrayEquals")) ||
						(invocationCoveringTheEntireStatement1.getName().equals("hasValue") && invocationCoveringTheEntireStatement2.getName().equals("assertEquals")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertEquals") && invocationCoveringTheEntireStatement1.getName().equals("hasSize") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && invocationCoveringTheEntireStatement2.arguments().get(1).contains("size()")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertThat") && invocationCoveringTheEntireStatement1.getName().equals("hasSize") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && (invocationCoveringTheEntireStatement2.arguments().get(1).contains("equalTo(") || invocationCoveringTheEntireStatement2.arguments().get(1).contains("is(") || invocationCoveringTheEntireStatement2.arguments().get(1).contains("`is`("))) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertEquals") && invocationCoveringTheEntireStatement1.getName().equals("isZero") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 0 && invocationCoveringTheEntireStatement2.arguments().get(0).startsWith("0")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertEquals") && invocationCoveringTheEntireStatement1.getName().equals("isOne") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 0 && invocationCoveringTheEntireStatement2.arguments().get(0).startsWith("1")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertEquals") && (invocationCoveringTheEntireStatement1.getName().equals("containsExactly") || invocationCoveringTheEntireStatement1.getName().equals("containsOnly")) &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && invocationCoveringTheEntireStatement2.arguments().get(1).contains(".of(")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertThat") && invocationCoveringTheEntireStatement1.getName().equals("isEmpty") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && invocationCoveringTheEntireStatement2.arguments().get(1).contains("empty()")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertThat") && invocationCoveringTheEntireStatement1.getName().equals("isFalse") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && invocationCoveringTheEntireStatement2.arguments().get(1).contains("equalTo(false)")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertThat") && invocationCoveringTheEntireStatement1.getName().equals("isTrue") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && invocationCoveringTheEntireStatement2.arguments().get(1).contains("equalTo(true)")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertThat") && invocationCoveringTheEntireStatement1.getName().equals("isEqualTo") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && (invocationCoveringTheEntireStatement2.arguments().get(1).contains("equalTo(") || invocationCoveringTheEntireStatement2.arguments().get(1).contains("is("))) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertThat") && (invocationCoveringTheEntireStatement1.getName().equals("containsExactlyInAnyOrder") || invocationCoveringTheEntireStatement1.getName().equals("containsExactly")) &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && invocationCoveringTheEntireStatement2.arguments().get(1).contains("containsInAnyOrder(")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertThat") && invocationCoveringTheEntireStatement1.getName().equals("containsExactly") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && invocationCoveringTheEntireStatement2.arguments().get(1).contains("contains(")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertThat") && invocationCoveringTheEntireStatement1.getName().equals("isGreaterThanOrEqualTo") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && invocationCoveringTheEntireStatement2.arguments().get(1).contains("greaterThanOrEqualTo(")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertThat") && invocationCoveringTheEntireStatement1.getName().equals("isLessThanOrEqualTo") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && invocationCoveringTheEntireStatement2.arguments().get(1).contains("lessThanOrEqualTo(")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertThat") && invocationCoveringTheEntireStatement1.getName().equals("isInstanceOf") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && invocationCoveringTheEntireStatement2.arguments().get(1).contains("instanceOf(")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertThat") && invocationCoveringTheEntireStatement1.getName().equals("is") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 1 && invocationCoveringTheEntireStatement2.arguments().get(1).contains("is(")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertTrue") && invocationCoveringTheEntireStatement1.getName().equals("isEmpty") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 0 && invocationCoveringTheEntireStatement2.arguments().get(0).contains("isEmpty()")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertTrue") && invocationCoveringTheEntireStatement1.getName().equals("isInstanceOf") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 0 && invocationCoveringTheEntireStatement2.arguments().get(0).contains(" instanceof ")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertTrue") && invocationCoveringTheEntireStatement1.getName().equals("isPositive") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 0 && invocationCoveringTheEntireStatement2.arguments().get(0).contains(" > 0")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertTrue") && invocationCoveringTheEntireStatement1.getName().equals("isNegative") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 0 && invocationCoveringTheEntireStatement2.arguments().get(0).contains(" < 0")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertTrue") && invocationCoveringTheEntireStatement1.getName().equals("isZero") &&
								invocationCoveringTheEntireStatement2.arguments().size() > 0 && invocationCoveringTheEntireStatement2.arguments().get(0).contains(" == 0")) ||
						(invocationCoveringTheEntireStatement2.getName().equals("assertTrue") && comparisonOperatorOfAssertion(invocationCoveringTheEntireStatement1.getName()) != null &&
								invocationCoveringTheEntireStatement2.arguments().size() > 0 && invocationCoveringTheEntireStatement2.arguments().get(invocationCoveringTheEntireStatement2.arguments().size()-1).contains(comparisonOperatorOfAssertion(invocationCoveringTheEntireStatement1.getName())))) {
					for(String key1 : methodInvocationMap1.keySet()) {
						for(AbstractCall invocation1 : methodInvocationMap1.get(key1)) {
							if(invocation1.getName().equals("assertThat")) {
								List<String> arguments = invocation1.arguments();
								if(arguments.size() == 1) {
									for(String arg : invocationCoveringTheEntireStatement2.arguments()) {
										if(operationBodyMapper.getArgumentizedString(statement1).contains(arg)) {
											Replacement replacement = new MethodInvocationReplacement(
													invocation1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
													invocation1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
											replacementInfo.addReplacement(replacement);
											return replacementInfo.getReplacements();
										}
										else if(arg.contains(".")) {
											String trim = arg.substring(arg.indexOf(".") + 1, arg.length());
											if(operationBodyMapper.getArgumentizedString(statement1).contains(trim)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocation1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
														invocation1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										if(arg.contains(" instanceof ")) {
											String before = arg.substring(0, arg.indexOf(" instanceof "));
											String after = arg.substring(arg.indexOf(" instanceof ") + " instanceof ".length(), arg.length());
											if(operationBodyMapper.getArgumentizedString(statement1).contains(before) && operationBodyMapper.getArgumentizedString(statement1).contains(after)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocation1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
														invocation1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(comparisonOperatorOfAssertion(invocationCoveringTheEntireStatement1.getName()) != null && arg.contains(comparisonOperatorOfAssertion(invocationCoveringTheEntireStatement1.getName()))) {
											String operator = comparisonOperatorOfAssertion(invocationCoveringTheEntireStatement1.getName());
											String before = arg.substring(0, arg.indexOf(operator));
											String after = arg.substring(arg.indexOf(operator) + operator.length(), arg.length());
											if(arguments.get(0).equals(before) && invocationCoveringTheEntireStatement1.arguments().size() == 1 && invocationCoveringTheEntireStatement1.arguments().get(0).equals(after)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocation1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
														invocation1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(arg.contains(" > 0")) {
											String before = arg.substring(0, arg.indexOf(" > 0"));
											if(operationBodyMapper.getArgumentizedString(statement1).contains(before)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocation1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
														invocation1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(arg.contains(" < 0")) {
											String before = arg.substring(0, arg.indexOf(" < 0"));
											if(operationBodyMapper.getArgumentizedString(statement1).contains(before)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocation1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
														invocation1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(arg.contains(" == 0")) {
											String before = arg.substring(0, arg.indexOf(" == 0"));
											if(operationBodyMapper.getArgumentizedString(statement1).contains(before)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocation1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
														invocation1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(arg.endsWith(".isEmpty()")) {
											String before = arg.substring(0, arg.indexOf(".isEmpty()"));
											if(operationBodyMapper.getArgumentizedString(statement1).contains(before)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocation1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
														invocation1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
										else if(arg.endsWith(".size()") || arg.endsWith(".size")) {
											String before = arg.substring(0, arg.lastIndexOf(".size"));
											if(operationBodyMapper.getArgumentizedString(statement1).contains(before) && assertsSize(invocationCoveringTheEntireStatement2, invocationCoveringTheEntireStatement1)) {
												Replacement replacement = new MethodInvocationReplacement(
														invocation1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
														invocation1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
												replacementInfo.addReplacement(replacement);
												return replacementInfo.getReplacements();
											}
										}
									}
								}
							}
						}
					}
				}
				//assertTrue() to assertEquals() conversion
				if(invocationCoveringTheEntireStatement1.getName().equals("assertTrue") && invocationCoveringTheEntireStatement2.getName().equals("assertEquals")) {
					for(String key1 : methodInvocationMap1.keySet()) {
						for(AbstractCall invocation1 : methodInvocationMap1.get(key1)) {
							if(invocation1.getName().startsWith("is")) {
								List<String> arguments = invocation1.arguments();
								if(arguments.size() == 1) {
									for(String arg : invocationCoveringTheEntireStatement2.arguments()) {
										if(arg.equals(arguments.get(0))) {
											Replacement replacement = new MethodInvocationReplacement(
													invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
													invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
											replacementInfo.addReplacement(replacement);
											return replacementInfo.getReplacements();
										}
										else if(StringDistance.editDistance(arg, arguments.get(0)) == 1) {
											Replacement replacement = new MethodInvocationReplacement(
													invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
													invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
											replacementInfo.addReplacement(replacement);
											return replacementInfo.getReplacements();
										}
									}
								}
							}
						}
					}
					int size1 = invocationCoveringTheEntireStatement1.arguments().size();
					if(size1 <= 2 && invocationCoveringTheEntireStatement1.arguments().get(size1 - 1).contains(" == ")) {
						String assertTrueArgument = invocationCoveringTheEntireStatement1.arguments().get(size1 - 1);
						String arg1 = assertTrueArgument.substring(0, assertTrueArgument.indexOf(" == "));
						String arg2 = assertTrueArgument.substring(assertTrueArgument.indexOf(" == ") + " == ".length(), assertTrueArgument.length());
						int index1 = invocationCoveringTheEntireStatement2.arguments().indexOf(arg1);
						int index2 = invocationCoveringTheEntireStatement2.arguments().indexOf(arg2);
						if(index1 != -1 && index2 != -1 && index1 != index2) {
							Replacement replacement = new MethodInvocationReplacement(
									invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
									invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
					else if(size1 <= 2 && invocationCoveringTheEntireStatement1.arguments().get(size1 - 1).contains(".equals(")) {
						String assertTrueArgument = invocationCoveringTheEntireStatement1.arguments().get(size1 - 1);
						String arg1 = assertTrueArgument.substring(0, assertTrueArgument.indexOf(".equals("));
						String arg2 = assertTrueArgument.substring(assertTrueArgument.indexOf(".equals(") + ".equals(".length(), assertTrueArgument.length()-1); // -1 to exclude the closing parenthesis
						int index1 = invocationCoveringTheEntireStatement2.arguments().indexOf(arg1);
						int index2 = invocationCoveringTheEntireStatement2.arguments().indexOf(arg2);
						if(index1 != -1 && index2 != -1 && index1 != index2) {
							Replacement replacement = new MethodInvocationReplacement(
									invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
									invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
				}
				//assertThat(equalTo()) to assertEquals() conversion, and the other way around
				if(equalityAssertionsMatched()) {
					return replacementInfo.getReplacements();
				}
				//assertTrue() to assertNull() conversion
				if(invocationCoveringTheEntireStatement1.getName().equals("assertTrue") && invocationCoveringTheEntireStatement2.getName().equals("assertNull")) {
					if(invocationCoveringTheEntireStatement1.arguments().size() == 1 && invocationCoveringTheEntireStatement1.arguments().get(0).contains(" == null") && invocationCoveringTheEntireStatement2.arguments().size() == 1) {
						String assertTrueArgument = invocationCoveringTheEntireStatement1.arguments().get(0);
						String assertNullArgument = invocationCoveringTheEntireStatement2.arguments().get(0);
						String arg1 = assertTrueArgument.substring(0, assertTrueArgument.indexOf(" == null"));
						if(arg1.equals(assertNullArgument)) {
							Replacement replacement = new MethodInvocationReplacement(
									invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
									invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
				}
				//assertEquals() to assertNull() conversion
				if(invocationCoveringTheEntireStatement1.getName().equals("assertEquals") && invocationCoveringTheEntireStatement2.getName().equals("assertNull")) {
					if(invocationCoveringTheEntireStatement1.arguments().size() == 2 && invocationCoveringTheEntireStatement1.arguments().contains(LANG1.NULL) && invocationCoveringTheEntireStatement2.arguments().size() == 1) {
						String assertNullArgument = invocationCoveringTheEntireStatement2.arguments().get(0);
						if(invocationCoveringTheEntireStatement1.arguments().contains(assertNullArgument)) {
							Replacement replacement = new MethodInvocationReplacement(
									invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
									invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
				}
				//assertTrue(instanceof) to assertThat(instanceOf())
				if(invocationCoveringTheEntireStatement1.getName().equals("assertTrue") && invocationCoveringTheEntireStatement2.getName().equals("assertThat")) {
					String before = null;
					String after = null;
					for(String arg : invocationCoveringTheEntireStatement1.arguments()) {
						if(arg.contains(" instanceof ")) {
							before = arg.substring(0, arg.indexOf(" instanceof "));
							after = arg.substring(arg.indexOf(" instanceof ") + " instanceof ".length(), arg.length());
						}
					}
					if(before != null && after != null) {
						for(String arg : invocationCoveringTheEntireStatement2.arguments()) {
							if(arg.startsWith("instanceOf(" + after)) {
								Replacement replacement = new MethodInvocationReplacement(
										invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
										invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION);
								replacementInfo.addReplacement(replacement);
								return replacementInfo.getReplacements();
							}
						}
					}
				}
			}
			return CONTINUE_MATCHING;
		}

		//i.e., assertThat("content", content, equalTo(expected)) -> assertEquals("content", expected, mock.getBody()), where content is inlined
		private boolean equalityAssertionsMatched() {
			Map<String, String> assertedValues = valuesOfEqualityAssertions(invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, methodInvocationMap1, statement1, statement2);
			if(assertedValues.isEmpty()) {
				for(Map.Entry<String, String> entry : valuesOfEqualityAssertions(invocationCoveringTheEntireStatement2, invocationCoveringTheEntireStatement1, methodInvocationMap2, statement2, statement1).entrySet()) {
					assertedValues.put(entry.getValue(), entry.getKey());
				}
			}
			if(!assertedValues.isEmpty()) {
				//the values are in a different order, so the replacements of the arguments are crossing, i.e., equalTo(expected) -> mock.getBody()
				Set<Replacement> crossing = new LinkedHashSet<>();
				for(Replacement r : replacementInfo.getReplacements()) {
					if(invocationCoveringTheEntireStatement1.actualString().contains(r.getBefore()) && invocationCoveringTheEntireStatement2.actualString().contains(r.getAfter())) {
						crossing.add(r);
					}
				}
				replacementInfo.removeReplacements(crossing);
				for(Map.Entry<String, String> entry : assertedValues.entrySet()) {
					String value1 = entry.getKey();
					String value2 = entry.getValue();
					if(!value1.equals(value2) && methodInvocationMap2.containsKey(value2)) {
						replacementInfo.addReplacement(new VariableReplacementWithMethodInvocation(value1, value2, methodInvocationMap2.get(value2).get(0), Direction.VARIABLE_TO_INVOCATION));
					}
					else if(!value1.equals(value2) && methodInvocationMap1.containsKey(value1)) {
						replacementInfo.addReplacement(new VariableReplacementWithMethodInvocation(value1, value2, methodInvocationMap1.get(value1).get(0), Direction.INVOCATION_TO_VARIABLE));
					}
				}
				replacementInfo.addReplacement(new MethodInvocationReplacement(
						invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
						invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.ASSERTION_CONVERSION));
				return true;
			}
			return false;
		}

		private Set<Replacement> matchCreationsWithCalls() throws RefactoringMinerTimedOutException {
			//check if the class instance creation in the first statement is the expression of the method invocation in the second statement
			if(creationCoveringTheEntireStatement1 != null) {
				for(String key2 : methodInvocationMap2.keySet()) {
					for(AbstractCall invocation2 : methodInvocationMap2.get(key2)) {
						if(statement2.getString().endsWith(key2 + LANG2.STATEMENT_TERMINATION) && invocation2.getExpression() != null &&
								invocation2.getExpression().startsWith(creationCoveringTheEntireStatement1.actualString())) {
							Replacement replacement = new ClassInstanceCreationWithMethodInvocationReplacement(creationCoveringTheEntireStatement1.getName(),
									invocation2.getName(), creationCoveringTheEntireStatement1, invocation2, ReplacementType.CLASS_INSTANCE_CREATION_REPLACED_WITH_METHOD_INVOCATION);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			//check if the argument of the class instance creation in the second statement is the class instance creation of the first statement
			if(creationCoveringTheEntireStatement2 != null) {
				for(String key1 : creationMap1.keySet()) {
					for(AbstractCall creation1 : creationMap1.get(key1)) {
						if(statement1.getString().endsWith(key1 + LANG1.STATEMENT_TERMINATION) &&
								creationCoveringTheEntireStatement2.arguments().contains(creation1.actualString())) {
							if(variableDeclarations1.size() > 0) {
								VariableDeclaration declaration1 = variableDeclarations1.get(0);
								for(AbstractCodeFragment fragment1 : replacementInfo.getStatements1()) {
									for(AbstractCall fragmentCreation1 : fragment1.getCreations()) {
										if(fragmentCreation1.arguments().contains(declaration1.getVariableName()) &&
												creationCoveringTheEntireStatement2.identicalName(fragmentCreation1)) {
											Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<AbstractCodeFragment>();
											additionallyMatchedStatements1.add(fragment1);
											Replacement replacement = new CompositeReplacement(statement1.getString(), statement2.getString(), additionallyMatchedStatements1, new LinkedHashSet<AbstractCodeFragment>());
											replacementInfo.addReplacement(replacement);
											return replacementInfo.getReplacements();
										}
									}
								}
							}
							Replacement replacement = new ObjectCreationReplacement(creation1.actualString(),
									creationCoveringTheEntireStatement2.actualString(), creation1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_ARGUMENT);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			//check if the argument of the returned class instance creation in one statement is the call assigned in the other statement,
			//i.e., let renderer = CStr::from_ptr(ptr); -> Ok(CStr::from_ptr(ptr)) (alacritty 1a047d44). When both statements are declarations, the argument is
			//extracted to a new variable, i.e., Hunspell h = new Hunspell(load(file)); -> Dictionary d = load(file); (lucene-solr 42da2b45)
			if(variableDeclarations1.isEmpty() || variableDeclarations2.isEmpty()) {
				Replacement r;
				if(creationCoveringTheEntireStatement2 != null && invocationCoveringTheEntireStatement1 != null &&
						(r = creationCoveringTheEntireStatement2.makeReplacementForAssignedArgument(replacementInfo.getArgumentizedString1())) != null) {
					replacementInfo.addReplacement(r);
					return replacementInfo.getReplacements();
				}
				if(creationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
						(r = creationCoveringTheEntireStatement1.makeReplacementForAssignedArgument(replacementInfo.getArgumentizedString2())) != null) {
					replacementInfo.addReplacement(new Replacement(r.getAfter(), r.getBefore(), r.getType()));
					return replacementInfo.getReplacements();
				}
			}
			//builder call chain in the first statement is replaced with class instance creation in the second statement
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement1.getName().equals("build")) {
				if(creationCoveringTheEntireStatement2 != null) {
					int commonArguments = 0;
					for(String key1 : methodInvocationMap1.keySet()) {
						if(invocationCoveringTheEntireStatement1.actualString().startsWith(key1)) {
							for(AbstractCall invocation1 : methodInvocationMap1.get(key1)) {
								Set<String> argumentIntersection = invocation1.argumentIntersection(creationCoveringTheEntireStatement2);
								commonArguments += argumentIntersection.size();
							}
						}
					}
					if(commonArguments > 0) {
						Replacement replacement = new MethodInvocationWithClassInstanceCreationReplacement(invocationCoveringTheEntireStatement1.getName(),
								creationCoveringTheEntireStatement2.getName(), invocationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.BUILDER_REPLACED_WITH_CLASS_INSTANCE_CREATION);
						replacementInfo.addReplacement(replacement);
						return replacementInfo.getReplacements();
					}
				}
				if(invocationCoveringTheEntireStatement2 != null) {
					int commonArguments = 0;
					Set<AbstractCodeFragment> additionallyMatchedStatements2 = new LinkedHashSet<AbstractCodeFragment>(); 
					for(String key1 : methodInvocationMap1.keySet()) {
						if(invocationCoveringTheEntireStatement1.actualString().startsWith(key1)) {
							for(AbstractCall invocation1 : methodInvocationMap1.get(key1)) {
								if(invocation1.equalArguments(invocationCoveringTheEntireStatement2)) {
									commonArguments += invocation1.arguments().size();
								}
								else {
									Set<String> argumentIntersection = invocation1.argumentIntersection(invocationCoveringTheEntireStatement2);
									int threshold = Math.max(invocation1.arguments().size(), invocationCoveringTheEntireStatement2.arguments().size())/2;
									if(argumentIntersection.size() > threshold) {
										commonArguments += argumentIntersection.size();
									}
								}
								for(AbstractCodeFragment codeFragment : replacementInfo.getStatements2()) { 
									AbstractCall invocation = codeFragment.invocationCoveringEntireFragment(); 
									//a statement with its own builder call chain is the counterpart of the first statement, not a step merged into its chain
									if(invocation != null && !invocation.getName().equals(invocationCoveringTheEntireStatement1.getName())) { 
										if(invocation.identical(invocation1, replacementInfo, parameterToArgumentMap, replacementInfo.getLambdaMappers())) { 
											additionallyMatchedStatements2.add(codeFragment); 
										} 
										if((invocation.getExpression() != null && invocation.getExpression().equals(invocation1.actualString())) ||
												invocation.callChainIntersection(invocation1).size() > 0) {
											additionallyMatchedStatements2.add(codeFragment); 
										} 
									} 
								}
							}
						}
					}
					if(commonArguments > 0) {
						if(additionallyMatchedStatements2.size() > 0) { 
							Replacement composite = new CompositeReplacement(statement1.getString(), statement2.getString(), new LinkedHashSet<AbstractCodeFragment>(), additionallyMatchedStatements2); 
							replacementInfo.addReplacement(composite); 
						}
						else {
							Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
									invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
							replacementInfo.addReplacement(replacement);
						}
						return replacementInfo.getReplacements();
					}
				}
			}
			//class instance creation in the first statement is replaced with builder call chain in the second statement
			if(invocationCoveringTheEntireStatement2 != null && invocationCoveringTheEntireStatement2.getName().equals("build")) {
				if(creationCoveringTheEntireStatement1 != null) {
					int commonArguments = 0;
					for(String key2 : methodInvocationMap2.keySet()) {
						if(invocationCoveringTheEntireStatement2.actualString().startsWith(key2)) {
							for(AbstractCall invocation2 : methodInvocationMap2.get(key2)) {
								Set<String> argumentIntersection = invocation2.argumentIntersection(creationCoveringTheEntireStatement1);
								commonArguments += argumentIntersection.size();
							}
						}
					}
					if(commonArguments > 0) {
						Replacement replacement = new ClassInstanceCreationWithMethodInvocationReplacement(creationCoveringTheEntireStatement1.getName(),
								invocationCoveringTheEntireStatement2.getName(), creationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.BUILDER_REPLACED_WITH_CLASS_INSTANCE_CREATION);
						replacementInfo.addReplacement(replacement);
						return replacementInfo.getReplacements();
					}
				}
				if(invocationCoveringTheEntireStatement1 != null) {
					int commonArguments = 0;
					Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<AbstractCodeFragment>();
					for(String key2 : methodInvocationMap2.keySet()) {
						if(invocationCoveringTheEntireStatement2.actualString().startsWith(key2)) {
							for(AbstractCall invocation2 : methodInvocationMap2.get(key2)) {
								if(invocation2.equalArguments(invocationCoveringTheEntireStatement1)) {
									commonArguments += invocation2.arguments().size();
								}
								else {
									Set<String> argumentIntersection = invocation2.argumentIntersection(invocationCoveringTheEntireStatement1);
									int threshold = Math.max(invocation2.arguments().size(), invocationCoveringTheEntireStatement1.arguments().size())/2;
									if(argumentIntersection.size() > threshold) {
										commonArguments += argumentIntersection.size();
									}
								}
								for(AbstractCodeFragment codeFragment : replacementInfo.getStatements1()) {
									AbstractCall invocation = codeFragment.invocationCoveringEntireFragment();
									//a statement with its own builder call chain is the counterpart of the second statement, not a step merged into its chain,
									//i.e., new Http2Connection.Builder(false).socket(socket).listener(handler).build() -> Http2Connection.Builder(false).socket(socket).listener(handler).build()
									if(invocation != null && !invocation.getName().equals(invocationCoveringTheEntireStatement2.getName())) {
										if(invocation.identical(invocation2, replacementInfo, parameterToArgumentMap, replacementInfo.getLambdaMappers())) {
											additionallyMatchedStatements1.add(codeFragment);
										}
										if((invocation.getExpression() != null && invocation.getExpression().equals(invocation2.actualString())) ||
												invocation.callChainIntersection(invocation2).size() > 0) {
											additionallyMatchedStatements1.add(codeFragment);
										}
									}
								}
							}
						}
					}
					if(commonArguments > 0) {
						if(additionallyMatchedStatements1.size() > 0) {
							Replacement composite = new CompositeReplacement(statement1.getString(), statement2.getString(), additionallyMatchedStatements1, new LinkedHashSet<AbstractCodeFragment>());
							replacementInfo.addReplacement(composite);
						}
						else {
							Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(),
									invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
							replacementInfo.addReplacement(replacement);
						}
						return replacementInfo.getReplacements();
					}
				}
			}
			//check if direct field access is replaced with getter
			if(assignmentInvocationCoveringTheEntireStatement2 != null && assignmentInvocationCoveringTheEntireStatement1 == null && variableDeclarations1.size() == 1 && variableDeclarations2.size() == 1 &&
					variableDeclarations1.toString().equals(variableDeclarations2.toString())) {
				VariableDeclaration v1 = variableDeclarations1.get(0);
				String initializer1 = v1.getInitializer() != null ? v1.getInitializer().getString() : null;
				if(initializer1 != null && initializer1.endsWith(assignmentInvocationCoveringTheEntireStatement2.getName())) {
					return replacementInfo.getReplacements();
				}
			}
			if(assignmentInvocationCoveringTheEntireStatement1 != null && assignmentInvocationCoveringTheEntireStatement2 == null && variableDeclarations1.size() == 1 && variableDeclarations2.size() == 1 &&
					variableDeclarations1.toString().equals(variableDeclarations2.toString())) {
				VariableDeclaration v2 = variableDeclarations2.get(0);
				String initializer2 = v2.getInitializer() != null ? v2.getInitializer().getString() : null;
				if(initializer2 != null && initializer2.endsWith(assignmentInvocationCoveringTheEntireStatement1.getName())) {
					return replacementInfo.getReplacements();
				}
			}
			//object creation is identical
			if(creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null &&
					creationCoveringTheEntireStatement1.identical(creationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, replacementInfo.getLambdaMappers())) {
				boolean identicalArrayInitializer = true;
				if(creationCoveringTheEntireStatement1.isArray() && creationCoveringTheEntireStatement2.isArray()) {
					identicalArrayInitializer = creationCoveringTheEntireStatement1.identicalArrayInitializer(creationCoveringTheEntireStatement2);
				}
				if(identicalArrayInitializer) {
					String anonymousClassDeclaration1 = creationCoveringTheEntireStatement1.getAnonymousClassDeclaration();
					String anonymousClassDeclaration2 = creationCoveringTheEntireStatement2.getAnonymousClassDeclaration();
					if(anonymousClassDeclaration1 != null && anonymousClassDeclaration2 != null && !anonymousClassDeclaration1.equals(anonymousClassDeclaration2)) {
						Replacement replacement = new Replacement(anonymousClassDeclaration1, anonymousClassDeclaration2, ReplacementType.ANONYMOUS_CLASS_DECLARATION);
						replacementInfo.addReplacement(replacement);
					}
					return replacementInfo.getReplacements();
				}
			}
			//check for reordered arguments in argumentized strings
			if(creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null &&
					creationCoveringTheEntireStatement1.identicalName(creationCoveringTheEntireStatement2) &&
					creationCoveringTheEntireStatement1.identicalExpression(creationCoveringTheEntireStatement2)) {
				String string1 = replacementInfo.getArgumentizedString1();
				String string2 = replacementInfo.getArgumentizedString2();
				String name1 = creationCoveringTheEntireStatement1.getName() + "(";
				String name2 = creationCoveringTheEntireStatement2.getName() + "(";
				if(string1.contains(name1) && string2.contains(name2) &&
						string1.contains(")") && string2.contains(")")) {
					String args1 = string1.substring(string1.indexOf(name1) + name1.length(), string1.lastIndexOf(")"));
					String args2 = string2.substring(string2.indexOf(name2) + name2.length(), string2.lastIndexOf(")"));
					List<String> argumentList1 = Arrays.asList(args1.split(","));
					List<String> argumentList2 = Arrays.asList(args2.split(","));
					if(argumentList1.containsAll(argumentList2) && argumentList2.containsAll(argumentList1)) {
						Replacement replacement = new ObjectCreationReplacement(creationCoveringTheEntireStatement1.getName(),
								creationCoveringTheEntireStatement2.getName(), creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION);
						replacementInfo.addReplacement(replacement);
						return replacementInfo.getReplacements();
					}
					else if(creationCoveringTheEntireStatement1.argumentIntersection(creationCoveringTheEntireStatement2).size() > 0) {
						Replacement replacement = new ObjectCreationReplacement(creationCoveringTheEntireStatement1.getName(),
								creationCoveringTheEntireStatement2.getName(), creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION);
						replacementInfo.addReplacement(replacement);
						return replacementInfo.getReplacements();
					}
				}
			}
			//object creation has identical arguments, but different type
			if(creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null &&
					(
					(creationCoveringTheEntireStatement1.arguments().size() > 0 && creationCoveringTheEntireStatement1.equalArguments(creationCoveringTheEntireStatement2)) ||
					(creationCoveringTheEntireStatement1.arguments().size() == 0 && creationCoveringTheEntireStatement2.arguments().size() == 0 && sameTypeChangeInUnmatchedStatements(creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, replacementInfo)) ||
					(createChangedReturnType(container1, container2, creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2) && creationCoveringTheEntireStatement1.argumentIntersection(creationCoveringTheEntireStatement2).size() > 0)
					)) {
				Replacement replacement = new ObjectCreationReplacement(creationCoveringTheEntireStatement1.getName(),
						creationCoveringTheEntireStatement2.getName(), creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION);
				replacementInfo.addReplacement(replacement);
				return replacementInfo.getReplacements();
			}
			return CONTINUE_MATCHING;
		}

		private Set<Replacement> matchCreationsWithChangedArguments() throws RefactoringMinerTimedOutException {
			Replacement r;
			if(creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null &&
					creationCoveringTheEntireStatement1.arguments().size() > 0 && 
					(compatibleExceptionType(creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2) ||
					creationCoveringTheEntireStatement1.getType().pluralClassType(creationCoveringTheEntireStatement2.getType()))) {
				Set<String> argumentIntersection = creationCoveringTheEntireStatement1.argumentIntersection(creationCoveringTheEntireStatement2);
				if(argumentIntersection.size() > 0 && argumentIntersection.size() == Math.min(creationCoveringTheEntireStatement1.arguments().size(), creationCoveringTheEntireStatement2.arguments().size())) {
					Replacement replacement = new ObjectCreationReplacement(creationCoveringTheEntireStatement1.actualString(),
							creationCoveringTheEntireStatement2.actualString(), creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				if(creationCoveringTheEntireStatement1.getType().equals(creationCoveringTheEntireStatement2.getType())) {
					CompositeStatementObject parent1 = statement1.getParent();
					CompositeStatementObject parent2 = statement2.getParent();
					while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
						parent1 = parent1.getParent(); 
					}
					while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
						parent2 = parent2.getParent(); 
					}
					if(parent1 != null && parent2 != null && parent1.getString().equals(parent2.getString())) {
						Replacement replacement = new ObjectCreationReplacement(creationCoveringTheEntireStatement1.actualString(),
								creationCoveringTheEntireStatement2.actualString(), creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION);
						replacementInfo.addReplacement(replacement);
						return replacementInfo.getReplacements();
					}
				}
			}
			//object creation has only changes in the arguments
			if(creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null) {
				if(creationCoveringTheEntireStatement1.identicalWithMergedArguments(creationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, varArgsParameter)) {
					return replacementInfo.getReplacements();
				}
				else if(creationCoveringTheEntireStatement1.reorderedArguments(creationCoveringTheEntireStatement2)) {
					Replacement replacement = new ObjectCreationReplacement(creationCoveringTheEntireStatement1.actualString(),
							creationCoveringTheEntireStatement2.actualString(), creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_ARGUMENT);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				else if(creationCoveringTheEntireStatement1.identicalWithDifferentNumberOfArguments(creationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, varArgsParameter)) {
					Replacement replacement = new ObjectCreationReplacement(creationCoveringTheEntireStatement1.actualString(),
							creationCoveringTheEntireStatement2.actualString(), creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_ARGUMENT);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				else if(creationCoveringTheEntireStatement1.compatible(creationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap) && variableDeclarations1.size() > 0 && variableDeclarations2.size() > 0 && variableDeclarations1.get(0).getVariableName().equals(variableDeclarations2.get(0).getVariableName())) {
					Replacement replacement = new ObjectCreationReplacement(creationCoveringTheEntireStatement1.actualString(),
							creationCoveringTheEntireStatement2.actualString(), creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				else if(creationCoveringTheEntireStatement1.inlinedStatementBecomesAdditionalArgument(creationCoveringTheEntireStatement2, replacementInfo.getReplacements(), statement1, replacementInfo.getStatements1())) {
					Replacement replacement = new ObjectCreationReplacement(creationCoveringTheEntireStatement1.actualString(),
							creationCoveringTheEntireStatement2.actualString(), creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_ARGUMENT);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				else if(creationCoveringTheEntireStatement1.identicalName(creationCoveringTheEntireStatement2) &&
						creationCoveringTheEntireStatement1.arguments().size() > 0 && creationCoveringTheEntireStatement2.arguments().size() > 0 &&
						creationCoveringTheEntireStatement1.identicalOrConcatenatedArguments(creationCoveringTheEntireStatement2, parameterToArgumentMap)) {
					Replacement replacement = new ObjectCreationReplacement(creationCoveringTheEntireStatement1.actualString(),
							creationCoveringTheEntireStatement2.actualString(), creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_ARGUMENT);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			//check if the argument lists are identical after replacements
			if(creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null &&
					creationCoveringTheEntireStatement1.identicalName(creationCoveringTheEntireStatement2) &&
					creationCoveringTheEntireStatement1.identicalExpression(creationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap) &&
					!creationCoveringTheEntireStatement1.allArgumentsReplaced(creationCoveringTheEntireStatement2, replacementInfo.getReplacements())) {
				if(creationCoveringTheEntireStatement1.isArray() && creationCoveringTheEntireStatement2.isArray() && s1.contains("[") && s2.contains("[") &&
						s1.substring(s1.indexOf("[")+1, s1.lastIndexOf("]")).equals(s2.substring(s2.indexOf("[")+1, s2.lastIndexOf("]"))) &&
						s1.substring(s1.indexOf("[")+1, s1.lastIndexOf("]")).length() > 0) {
					return replacementInfo.getReplacements();
				}
				if(!creationCoveringTheEntireStatement1.isArray() && !creationCoveringTheEntireStatement2.isArray() && s1.contains("(") && s2.contains("(") &&
						s1.substring(s1.indexOf("(")+1, s1.lastIndexOf(")")).equals(s2.substring(s2.indexOf("(")+1, s2.lastIndexOf(")"))) &&
						s1.substring(s1.indexOf("(")+1, s1.lastIndexOf(")")).length() > 0) {
					return replacementInfo.getReplacements();
				}
			}
			//check if array creation is replaced with data structure creation
			if(creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null &&
					variableDeclarations1.size() == 1 && variableDeclarations2.size() == 1) {
				VariableDeclaration v1 = variableDeclarations1.get(0);
				VariableDeclaration v2 = variableDeclarations2.get(0);
				String initializer1 = v1.getInitializer() != null ? v1.getInitializer().getString() : null;
				String initializer2 = v2.getInitializer() != null ? v2.getInitializer().getString() : null;
				UMLType v1Type = v1.getType();
				UMLType v2Type = v2.getType();
				if(v1Type != null && v2Type != null) {
					if(v1Type.getArrayDimension() == 1 && v2Type.containsTypeArgument(v1Type.getClassType()) &&
							creationCoveringTheEntireStatement1.isArray() && !creationCoveringTheEntireStatement2.isArray() &&
							initializer1 != null && initializer2 != null && initializer1.contains("[") && initializer1.contains("]") &&
							initializer1.substring(initializer1.indexOf("[")+1, initializer1.lastIndexOf("]")).equals(initializer2.substring(initializer2.indexOf("(")+1, initializer2.lastIndexOf(")")))) {
						r = new ObjectCreationReplacement(initializer1, initializer2,
								creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.ARRAY_CREATION_REPLACED_WITH_DATA_STRUCTURE_CREATION);
						replacementInfo.addReplacement(r);
						return replacementInfo.getReplacements();
					}
					if(v2Type.getArrayDimension() == 1 && v1Type.containsTypeArgument(v2Type.getClassType()) &&
							!creationCoveringTheEntireStatement1.isArray() && creationCoveringTheEntireStatement2.isArray() &&
							initializer1 != null && initializer2 != null && initializer2.contains("[") && initializer2.contains("]") &&
							initializer1.substring(initializer1.indexOf("(")+1, initializer1.lastIndexOf(")")).equals(initializer2.substring(initializer2.indexOf("[")+1, initializer2.lastIndexOf("]")))) {
						r = new ObjectCreationReplacement(initializer1, initializer2,
								creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.ARRAY_CREATION_REPLACED_WITH_DATA_STRUCTURE_CREATION);
						replacementInfo.addReplacement(r);
						return replacementInfo.getReplacements();
					}
				}
			}
			if(!creations1.isEmpty() && creationCoveringTheEntireStatement2 != null) {
				for(String creation1 : creations1) {
					for(AbstractCall objectCreation1 : creationMap1.get(creation1)) {
						if(objectCreation1.identicalWithMergedArguments(creationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, varArgsParameter)) {
							return replacementInfo.getReplacements();
						}
						else if(objectCreation1.reorderedArguments(creationCoveringTheEntireStatement2)) {
							Replacement replacement = new ObjectCreationReplacement(objectCreation1.actualString(),
									creationCoveringTheEntireStatement2.actualString(), objectCreation1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_ARGUMENT);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
						else if(objectCreation1.identicalWithDifferentNumberOfArguments(creationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, varArgsParameter)) {
							Replacement replacement = new ObjectCreationReplacement(objectCreation1.actualString(),
									creationCoveringTheEntireStatement2.actualString(), objectCreation1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_ARGUMENT);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
						else if(objectCreation1.inlinedStatementBecomesAdditionalArgument(creationCoveringTheEntireStatement2, replacementInfo.getReplacements(), statement1, replacementInfo.getStatements1())) {
							Replacement replacement = new ObjectCreationReplacement(objectCreation1.actualString(),
									creationCoveringTheEntireStatement2.actualString(), objectCreation1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_ARGUMENT);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
						else if(objectCreation1.compatibleName(creationCoveringTheEntireStatement2, false) && objectCreation1.equalArguments(creationCoveringTheEntireStatement2) && objectCreation1.identicalExpression(creationCoveringTheEntireStatement2) &&
								variableDeclarations1.size() == variableDeclarations2.size()) {
							Replacement replacement = new ObjectCreationReplacement(objectCreation1.actualString(),
									creationCoveringTheEntireStatement2.actualString(), objectCreation1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
						//check if the argument lists are identical after replacements
						if(objectCreation1.identicalName(creationCoveringTheEntireStatement2) &&
								objectCreation1.identicalExpression(creationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap)) {
							if(objectCreation1 instanceof ObjectCreation && ((ObjectCreation)objectCreation1).isArray() && creationCoveringTheEntireStatement2.isArray() && s1.contains("[") && s2.contains("[") &&
									s1.substring(s1.indexOf("[")+1, s1.lastIndexOf("]")).equals(s2.substring(s2.indexOf("[")+1, s2.lastIndexOf("]"))) &&
									s1.substring(s1.indexOf("[")+1, s1.lastIndexOf("]")).length() > 0) {
								return replacementInfo.getReplacements();
							}
							if(objectCreation1 instanceof ObjectCreation && !((ObjectCreation)objectCreation1).isArray() && !creationCoveringTheEntireStatement2.isArray() && s1.contains("(") && s2.contains("(") &&
									s1.substring(s1.indexOf("(")+1, s1.lastIndexOf(")")).equals(s2.substring(s2.indexOf("(")+1, s2.lastIndexOf(")"))) &&
									s1.substring(s1.indexOf("(")+1, s1.lastIndexOf(")")).length() > 0) {
								return replacementInfo.getReplacements();
							}
						}
					}
				}
			}
			if(creationCoveringTheEntireStatement1 != null && (r = creationCoveringTheEntireStatement1.makeReplacementForReturnedArgument(replacementInfo.getArgumentizedString2())) != null) {
				replacementInfo.addReplacement(r);
				return replacementInfo.getReplacements();
			}
			for(String creation1 : creations1) {
				for(AbstractCall objectCreation1 : creationMap1.get(creation1)) {
					if(statement1.getString().endsWith(creation1 + LANG1.STATEMENT_TERMINATION) && (r = objectCreation1.makeReplacementForReturnedArgument(replacementInfo.getArgumentizedString2())) != null) {
						replacementInfo.addReplacement(r);
						return replacementInfo.getReplacements();
					}
				}
			}
			if(variableDeclarationWithArrayInitializer1 != null && invocationCoveringTheEntireStatement2 != null && !(invocationCoveringTheEntireStatement2 instanceof MethodReference) && variableDeclarations2.isEmpty() &&
					!containsMethodSignatureOfAnonymousClass(statement1.getString(), LANG1) && !containsMethodSignatureOfAnonymousClass(statement2.getString(), LANG2) && s2.contains("(") && s2.contains(")") && s2.indexOf("(") < s2.lastIndexOf(")") &&
					s1.contains(LANG1.OPEN_ARRAY_INITIALIZER) && s1.contains(LANG1.CLOSE_ARRAY_INITIALIZER)) {
				String args1 = s1.substring(s1.indexOf(LANG1.OPEN_ARRAY_INITIALIZER)+1, s1.lastIndexOf(LANG1.CLOSE_ARRAY_INITIALIZER));
				String args2 = s2.substring(s2.indexOf("(")+1, s2.lastIndexOf(")"));
				//empty elements match empty arguments of any call, i.e., const defaultContext = {}; and finishWaitingForOwnResult();
				if(args1.equals(args2) && !args1.isEmpty()) {
					r = new Replacement(args1, args2, ReplacementType.ARRAY_INITIALIZER_REPLACED_WITH_METHOD_INVOCATION_ARGUMENTS);
					replacementInfo.addReplacement(r);
					return replacementInfo.getReplacements();
				}
			}
			if(creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement1.getAnonymousClassDeclaration() != null && invocationCoveringTheEntireStatement2 != null && !(invocationCoveringTheEntireStatement2 instanceof MethodReference) && variableDeclarations2.isEmpty() &&
					!containsMethodSignatureOfAnonymousClass(statement1.getString(), LANG1) && !containsMethodSignatureOfAnonymousClass(statement2.getString(), LANG2) && s2.contains("(") && s2.contains(")") && s2.indexOf("(") < s2.lastIndexOf(")")) {
				String arrayInitializer = creationCoveringTheEntireStatement1.getAnonymousClassDeclaration();
				String args1 = arrayInitializer.substring(arrayInitializer.indexOf(LANG1.OPEN_ARRAY_INITIALIZER)+1, arrayInitializer.lastIndexOf(LANG1.CLOSE_ARRAY_INITIALIZER));
				String args2 = s2.substring(s2.indexOf("(")+1, s2.lastIndexOf(")"));
				//empty elements match empty arguments of any call, i.e., const defaultContext = {}; and finishWaitingForOwnResult();
				if(args1.equals(args2) && !args1.isEmpty()) {
					r = new Replacement(args1, args2, ReplacementType.ARRAY_INITIALIZER_REPLACED_WITH_METHOD_INVOCATION_ARGUMENTS);
					replacementInfo.addReplacement(r);
					return replacementInfo.getReplacements();
				}
			}
			if(variableDeclarationWithArrayInitializer2 != null && invocationCoveringTheEntireStatement1 != null && !(invocationCoveringTheEntireStatement1 instanceof MethodReference) && variableDeclarations1.isEmpty() &&
					!containsMethodSignatureOfAnonymousClass(statement1.getString(), LANG1) && !containsMethodSignatureOfAnonymousClass(statement2.getString(), LANG2) && s1.contains("(") && s1.contains(")") && s1.indexOf("(") < s1.lastIndexOf(")") &&
					s2.contains(LANG1.OPEN_ARRAY_INITIALIZER) && s2.contains(LANG1.CLOSE_ARRAY_INITIALIZER)) {
				String args1 = s1.substring(s1.indexOf("(")+1, s1.lastIndexOf(")"));
				String args2 = s2.substring(s2.indexOf(LANG2.OPEN_ARRAY_INITIALIZER)+1, s2.lastIndexOf(LANG2.CLOSE_ARRAY_INITIALIZER));
				//empty elements match empty arguments of any call, i.e., const defaultContext = {}; and finishWaitingForOwnResult();
				if(args1.equals(args2) && !args1.isEmpty()) {
					r = new Replacement(args1, args2, ReplacementType.ARRAY_INITIALIZER_REPLACED_WITH_METHOD_INVOCATION_ARGUMENTS);
					replacementInfo.addReplacement(r);
					return replacementInfo.getReplacements();
				}
			}
			if(creationCoveringTheEntireStatement2 != null && creationCoveringTheEntireStatement2.getAnonymousClassDeclaration() != null && invocationCoveringTheEntireStatement1 != null && !(invocationCoveringTheEntireStatement1 instanceof MethodReference) && variableDeclarations1.isEmpty() &&
					!containsMethodSignatureOfAnonymousClass(statement1.getString(), LANG1) && !containsMethodSignatureOfAnonymousClass(statement2.getString(), LANG2) && s1.contains("(") && s1.contains(")") && s1.indexOf("(") < s1.lastIndexOf(")")) {
				String args1 = s1.substring(s1.indexOf("(")+1, s1.lastIndexOf(")"));
				String arrayInitializer = creationCoveringTheEntireStatement2.getAnonymousClassDeclaration();
				String args2 = arrayInitializer.substring(arrayInitializer.indexOf(LANG2.OPEN_ARRAY_INITIALIZER)+1, arrayInitializer.lastIndexOf(LANG2.CLOSE_ARRAY_INITIALIZER));
				//empty elements match empty arguments of any call, i.e., const defaultContext = {}; and finishWaitingForOwnResult();
				if(args1.equals(args2) && !args1.isEmpty()) {
					r = new Replacement(args1, args2, ReplacementType.ARRAY_INITIALIZER_REPLACED_WITH_METHOD_INVOCATION_ARGUMENTS);
					replacementInfo.addReplacement(r);
					return replacementInfo.getReplacements();
				}
			}
			return CONTINUE_MATCHING;
		}

		//the variable assigned to the target that the other statement assigns the conditional expression to,
		//i.e., pbr.MetallicFactor = (metallicGlossMap != null) ? 1.0 : material.GetFloat("_Metallic"); -> pbr.MetallicFactor = tempFactor; (cvr-sdk-unity f0a0c3a1)
		private static String variableAssignedToTargetOfTernary(AbstractCodeFragment variableStatement, Constants variableLang, AbstractCodeFragment ternaryStatement, Constants ternaryLang, TernaryOperatorExpression ternary) {
			String value = ternaryLang.ASSIGNMENT + ternary.getExpression() + ternaryLang.STATEMENT_TERMINATION;
			if(ternaryStatement.getVariableDeclarations().size() > 0 || !ternaryStatement.getString().endsWith(value)) {
				return null;
			}
			String target = ternaryStatement.getString().substring(0, ternaryStatement.getString().length() - value.length());
			for(LeafExpression variable : variableStatement.getVariables()) {
				if(variableStatement.getString().equals(target + variableLang.ASSIGNMENT + variable.getString() + variableLang.STATEMENT_TERMINATION)) {
					return variable.getString();
				}
			}
			return null;
		}

		private Set<Replacement> matchConditionalExpressionsAndCreations() throws RefactoringMinerTimedOutException {
			Replacement r;
			if(ternaryOperatorExpressions1.isEmpty() && ternaryOperatorExpressions2.size() == 1) {
				TernaryOperatorExpression ternary = ternaryOperatorExpressions2.get(0);
				String variable = variableAssignedToTargetOfTernary(statement1, LANG1, statement2, LANG2, ternary);
				if(variable != null) {
					replacementInfo.removeReplacements(replacementInfo.getReplacements());
					replacementInfo.addReplacement(new Replacement(variable, ternary.getExpression(), ReplacementType.VARIABLE_REPLACED_WITH_CONDITIONAL_EXPRESSION));
					return replacementInfo.getReplacements();
				}
				for(String creation : creationIntersection) {
					if((r = ternary.makeReplacementWithTernaryOnTheRight(creation, parameterToArgumentMap)) != null) {
						replacementInfo.addReplacement(r);
						addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
						return replacementInfo.getReplacements();
					}
				}
				for(String methodInvocation : methodInvocationIntersection) {
					if((r = ternary.makeReplacementWithTernaryOnTheRight(methodInvocation, parameterToArgumentMap)) != null) {
						replacementInfo.addReplacement(r);
						addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
						return replacementInfo.getReplacements();
					}
				}
				if(invocationCoveringTheEntireStatement1 != null && (r = ternary.makeReplacementWithTernaryOnTheRight(invocationCoveringTheEntireStatement1.actualString(), parameterToArgumentMap)) != null) {
					replacementInfo.addReplacement(r);
					addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
					return replacementInfo.getReplacements();
				}
				if(creationCoveringTheEntireStatement1 != null && (r = ternary.makeReplacementWithTernaryOnTheRight(creationCoveringTheEntireStatement1.actualString(), parameterToArgumentMap)) != null) {
					replacementInfo.addReplacement(r);
					addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
					return replacementInfo.getReplacements();
				}
				for(String creation2 : creations2) {
					if((r = ternary.makeReplacementWithTernaryOnTheRight(creation2, parameterToArgumentMap)) != null) {
						for(AbstractCall c2 : creationMap2.get(creation2)) {
							for(String creation1 : creations1) {
								for(AbstractCall c1 : creationMap1.get(creation1)) {
									if(c1 instanceof ObjectCreation && c2 instanceof ObjectCreation && ((ObjectCreation)c1).getType().compatibleTypes(((ObjectCreation)c2).getType()) && c1.equalArguments(c2)) {
										replacementInfo.addReplacement(r);
										addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
										return replacementInfo.getReplacements();
									}
								}
							}
						}
					}
				}
			}
			if(ternaryOperatorExpressions1.size() == 1 && ternaryOperatorExpressions2.isEmpty()) {
				TernaryOperatorExpression ternary = ternaryOperatorExpressions1.get(0);
				String variable = variableAssignedToTargetOfTernary(statement2, LANG2, statement1, LANG1, ternary);
				if(variable != null) {
					replacementInfo.removeReplacements(replacementInfo.getReplacements());
					replacementInfo.addReplacement(new Replacement(ternary.getExpression(), variable, ReplacementType.VARIABLE_REPLACED_WITH_CONDITIONAL_EXPRESSION));
					return replacementInfo.getReplacements();
				}
				for(String creation : creationIntersection) {
					if((r = ternary.makeReplacementWithTernaryOnTheLeft(creation, parameterToArgumentMap)) != null) {
						replacementInfo.addReplacement(r);
						addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
						return replacementInfo.getReplacements();
					}
				}
				for(String methodInvocation : methodInvocationIntersection) {
					if((r = ternary.makeReplacementWithTernaryOnTheLeft(methodInvocation, parameterToArgumentMap)) != null) {
						replacementInfo.addReplacement(r);
						addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
						return replacementInfo.getReplacements();
					}
				}
				if(invocationCoveringTheEntireStatement2 != null && (r = ternary.makeReplacementWithTernaryOnTheLeft(invocationCoveringTheEntireStatement2.actualString(), parameterToArgumentMap)) != null) {
					replacementInfo.addReplacement(r);
					addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
					return replacementInfo.getReplacements();
				}
				if(creationCoveringTheEntireStatement2 != null && (r = ternary.makeReplacementWithTernaryOnTheLeft(creationCoveringTheEntireStatement2.actualString(), parameterToArgumentMap)) != null) {
					replacementInfo.addReplacement(r);
					addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
					return replacementInfo.getReplacements();
				}
				for(String creation1 : creations1) {
					if((r = ternary.makeReplacementWithTernaryOnTheLeft(creation1, parameterToArgumentMap)) != null) {
						for(AbstractCall c1 : creationMap1.get(creation1)) {
							for(String creation2 : creations2) {
								for(AbstractCall c2 : creationMap2.get(creation2)) {
									if(c1 instanceof ObjectCreation && c2 instanceof ObjectCreation && ((ObjectCreation)c1).getType().compatibleTypes(((ObjectCreation)c2).getType()) && c1.equalArguments(c2)) {
										replacementInfo.addReplacement(r);
										addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
										return replacementInfo.getReplacements();
									}
								}
							}
						}
					}
				}
			}
			if(invocationCoveringTheEntireStatement2 != null && statement2.getString().equals(invocationCoveringTheEntireStatement2.actualString() + LANG2.STATEMENT_TERMINATION) &&
					invocationCoveringTheEntireStatement2.arguments().size() == 1 && statement1.getString().endsWith(LANG1.ASSIGNMENT + invocationCoveringTheEntireStatement2.arguments().get(0) + LANG1.STATEMENT_TERMINATION) &&
					invocationCoveringTheEntireStatement2.expressionIsNullOrThis() && invocationCoveringTheEntireStatement2.getName().startsWith("set")) {
				String prefix1 = statement1.getString().substring(0, statement1.getString().lastIndexOf(LANG1.ASSIGNMENT));
				if(variables1.contains(prefix1)) {
					String before = prefix1 + LANG1.ASSIGNMENT + invocationCoveringTheEntireStatement2.arguments().get(0);
					String after = invocationCoveringTheEntireStatement2.actualString();
					r = new Replacement(before, after, ReplacementType.FIELD_ASSIGNMENT_REPLACED_WITH_SETTER_METHOD_INVOCATION);
					replacementInfo.addReplacement(r);
					return replacementInfo.getReplacements();
				}
			}
			if(creationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
					(variableDeclarations1.size() == variableDeclarations2.size() || (variableDeclarations1.size() > 0 && statement2.getString().startsWith(LANG2.RETURN_SPACE)))) {
				if(invocationCoveringTheEntireStatement2.getName().equals("of") && variableDeclarations1.size() > 0) {
					Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<>();
					for(String argument2 : invocationCoveringTheEntireStatement2.arguments()) {
						for(AbstractCodeFragment fragment1 : replacementInfo.getStatements1()) {
							AbstractCall invocation1 = fragment1.invocationCoveringEntireFragment();
							if(invocation1 != null && invocation1.getExpression() != null && invocation1.getExpression().equals(variableDeclarations1.get(0).getVariableName())) {
								boolean argumentMatched = false;
								for(String argument1 : invocation1.arguments()) {
									if(argument1.equals(argument2)) {
										List<LeafExpression> leafExpressions1 = fragment1.findExpression(argument1);
										List<LeafExpression> leafExpressions2 = statement2.findExpression(argument2);
										if(leafExpressions1.size() == 1 && leafExpressions2.size() == 1) {
											LeafMapping mapping = operationBodyMapper.createLeafMapping(leafExpressions1.get(0), leafExpressions2.get(0), parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
											operationBodyMapper.addMapping(mapping);
											additionallyMatchedStatements1.add(fragment1);
										}
										argumentMatched = true;
										break;
									}
								}
								if(argumentMatched) {
									break;
								}
							}
						}
					}
					if(additionallyMatchedStatements1.size() > 0) {
						return replacementInfo.getReplacements();
					}
				}
				if(creationCoveringTheEntireStatement1.equalArguments(invocationCoveringTheEntireStatement2) && creationCoveringTheEntireStatement1.arguments().size() > 0) {
					Replacement replacement = new ClassInstanceCreationWithMethodInvocationReplacement(creationCoveringTheEntireStatement1.getName(),
							invocationCoveringTheEntireStatement2.getName(), creationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_REPLACED_WITH_METHOD_INVOCATION);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				else if(invocationCoveringTheEntireStatement2.arguments().size() == 1 && invocationCoveringTheEntireStatement2.arguments().contains(creationCoveringTheEntireStatement1.actualString())) {
					Replacement replacement = new ClassInstanceCreationWithMethodInvocationReplacement(creationCoveringTheEntireStatement1.getName(),
							invocationCoveringTheEntireStatement2.getName(), creationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_WRAPPED_IN_METHOD_INVOCATION);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			else if(creationCoveringTheEntireStatement1 == null && invocationCoveringTheEntireStatement2 == null) {
				for(String key1 : creationMap1.keySet()) {
					for(AbstractCall creation1 : creationMap1.get(key1)) {
						if(statement1.getString().endsWith(key1 + LANG1.STATEMENT_TERMINATION)) {
							for(String key2 : methodInvocationMap2.keySet()) {
								for(AbstractCall invocation2 : methodInvocationMap2.get(key2)) {
									if(statement2.getString().endsWith(key2 + LANG2.STATEMENT_TERMINATION)) {
										if(invocation2.getName().equals("of")) {
											String assignedVariable = null;
											if(assignmentCreationCoveringTheEntireStatement1 != null) {
												assignedVariable = statement1.getString().substring(0, statement1.getString().indexOf(LANG1.ASSIGNMENT));
											}
											Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<>();
											for(String argument2 : invocation2.arguments()) {
												for(AbstractCodeFragment fragment1 : replacementInfo.getStatements1()) {
													AbstractCall invocation1 = fragment1.invocationCoveringEntireFragment();
													if(invocation1 != null && invocation1.getExpression() != null && invocation1.getExpression().equals(assignedVariable)) {
														boolean argumentMatched = false;
														for(String argument1 : invocation1.arguments()) {
															if(argument1.equals(argument2)) {
																List<LeafExpression> leafExpressions1 = fragment1.findExpression(argument1);
																List<LeafExpression> leafExpressions2 = statement2.findExpression(argument2);
																if(leafExpressions1.size() == 1 && leafExpressions2.size() == 1) {
																	LeafMapping mapping = operationBodyMapper.createLeafMapping(leafExpressions1.get(0), leafExpressions2.get(0), parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
																	operationBodyMapper.addMapping(mapping);
																	additionallyMatchedStatements1.add(fragment1);
																}
																argumentMatched = true;
																break;
															}
														}
														if(argumentMatched) {
															break;
														}
													}
												}
											}
											if(additionallyMatchedStatements1.size() > 0) {
												return replacementInfo.getReplacements();
											}
										}
										if(creation1.equalArguments(invocation2) && creation1.arguments().size() > 0) {
											Replacement replacement = new ClassInstanceCreationWithMethodInvocationReplacement(creation1.getName(),
													invocation2.getName(), creation1, invocation2, ReplacementType.CLASS_INSTANCE_CREATION_REPLACED_WITH_METHOD_INVOCATION);
											replacementInfo.addReplacement(replacement);
											return replacementInfo.getReplacements();
										}
										else if(invocation2.arguments().size() == 1 && invocation2.arguments().contains(creation1.actualString())) {
											Replacement replacement = new ClassInstanceCreationWithMethodInvocationReplacement(creation1.getName(),
													invocation2.getName(), creation1, invocation2, ReplacementType.CLASS_INSTANCE_CREATION_WRAPPED_IN_METHOD_INVOCATION);
											replacementInfo.addReplacement(replacement);
											return replacementInfo.getReplacements();
										}
									}
								}
							}
						}
					}
				}
			}
			if(invocationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null &&
					variableDeclarations1.size() == variableDeclarations2.size()) {
				if(invocationCoveringTheEntireStatement1.equalArguments(creationCoveringTheEntireStatement2) && invocationCoveringTheEntireStatement1.arguments().size() > 0) {
					Replacement replacement = new MethodInvocationWithClassInstanceCreationReplacement(invocationCoveringTheEntireStatement1.getName(),
							creationCoveringTheEntireStatement2.getName(), invocationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_CLASS_INSTANCE_CREATION);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				else if(creationCoveringTheEntireStatement2.arguments().size() == 1 && creationCoveringTheEntireStatement2.arguments().contains(invocationCoveringTheEntireStatement1.actualString())) {
					Replacement replacement = new MethodInvocationWithClassInstanceCreationReplacement(invocationCoveringTheEntireStatement1.getName(),
							creationCoveringTheEntireStatement2.getName(), invocationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_WRAPPED_IN_CLASS_INSTANCE_CREATION);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			else if(invocationCoveringTheEntireStatement1 == null && creationCoveringTheEntireStatement2 == null) {
				for(String key1 : methodInvocationMap1.keySet()) {
					for(AbstractCall invocation1 : methodInvocationMap1.get(key1)) {
						if(statement1.getString().endsWith(key1 + LANG1.STATEMENT_TERMINATION)) {
							for(String key2 : creationMap2.keySet()) {
								for(AbstractCall creation2 : creationMap2.get(key2)) {
									if(statement2.getString().endsWith(key2 + LANG2.STATEMENT_TERMINATION)) {
										if(invocation1.equalArguments(creation2) && invocation1.arguments().size() > 0) {
											Replacement replacement = new MethodInvocationWithClassInstanceCreationReplacement(invocation1.getName(),
													creation2.getName(), invocation1, creation2, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_CLASS_INSTANCE_CREATION);
											replacementInfo.addReplacement(replacement);
											return replacementInfo.getReplacements();
										}
										else if(creation2.arguments().size() == 1 && creation2.arguments().contains(invocation1.actualString())) {
											Replacement replacement = new MethodInvocationWithClassInstanceCreationReplacement(invocation1.getName(),
													creation2.getName(), invocation1, creation2, ReplacementType.METHOD_INVOCATION_WRAPPED_IN_CLASS_INSTANCE_CREATION);
											replacementInfo.addReplacement(replacement);
											return replacementInfo.getReplacements();
										}
									}
								}
							}
						}
					}
				}
			}
			return CONTINUE_MATCHING;
		}

		private Set<Replacement> matchCreationsCallsAndMethodReferences() throws RefactoringMinerTimedOutException {
			Replacement r;
			if(creationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) {
				if(creationCoveringTheEntireStatement1.arguments().size() > 1 && creationCoveringTheEntireStatement1.argumentIntersection(invocationCoveringTheEntireStatement2).size() > 0 &&
						creationCoveringTheEntireStatement1.getCoverage().equals(invocationCoveringTheEntireStatement2.getCoverage()) &&
						creationCoveringTheEntireStatement1.identicalOrReplacedArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap)) {
					Replacement replacement = new ClassInstanceCreationWithMethodInvocationReplacement(creationCoveringTheEntireStatement1.getName(),
							invocationCoveringTheEntireStatement2.getName(), creationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_REPLACED_WITH_METHOD_INVOCATION);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			if(invocationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null) {
				if(invocationCoveringTheEntireStatement1.arguments().size() > 1 && invocationCoveringTheEntireStatement1.argumentIntersection(creationCoveringTheEntireStatement2).size() > 0 &&
						invocationCoveringTheEntireStatement1.getCoverage().equals(creationCoveringTheEntireStatement2.getCoverage()) &&
						invocationCoveringTheEntireStatement1.identicalOrReplacedArguments(creationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap)) {
					Replacement replacement = new MethodInvocationWithClassInstanceCreationReplacement(invocationCoveringTheEntireStatement1.getName(),
							creationCoveringTheEntireStatement2.getName(), invocationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_CLASS_INSTANCE_CREATION);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
				for(String creation1 : creations1) {
					List<AbstractCall> creationCalls = creationMap1.get(creation1);
					AbstractCall call1 = creationCalls.get(0);
					if(invocationCoveringTheEntireStatement1.getLocationInfo().subsumes(call1.getLocationInfo())) {
						if((r = call1.makeReplacementForReturnedArgument(replacementInfo.getArgumentizedString2())) != null) {
							replacementInfo.addReplacement(r);
							addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
							return replacementInfo.getReplacements();
						}
						else if((r = call1.makeReplacementForReturnedArgument(statement2.getString())) != null) {
							replacementInfo.addReplacement(r);
							addLeafMappings(statement1, statement2, r, replacementInfo, container1, container2);
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			if(invocationCoveringTheEntireStatement1 instanceof OperationInvocation && invocationCoveringTheEntireStatement2 instanceof MethodReference) {
				if(invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2)) {
					Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
							invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_METHOD_REFERENCE);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			else if(invocationCoveringTheEntireStatement1 instanceof MethodReference && invocationCoveringTheEntireStatement2 instanceof OperationInvocation) {
				if(invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2)) {
					Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
							invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_METHOD_REFERENCE);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			if(classDiff != null && statement1.assignmentInvocationCoveringEntireStatement() != null && statement2.assignmentInvocationCoveringEntireStatement() != null) {
				String assignedVariable1 = statement1.getString().substring(0, statement1.getString().indexOf(statement1.getLANG().ASSIGNMENT));
				String assignedVariable2 = statement2.getString().substring(0, statement2.getString().indexOf(statement2.getLANG().ASSIGNMENT));
				//a call to an added method is not the replacement of the removed method, but the call of code extracted from its caller,
				//i.e., node = this.maybeReplace(result, obj, key, node) inside if (opts.enter) extracted to enterNode, and node = this.enterNode(obj, key, node, opts.enter, ...) (babel ddb1c718)
				if(assignedVariable1.equals(assignedVariable2) && classDiff.matchesOperation(assignmentInvocationCoveringTheEntireStatement2, classDiff.getAddedOperations(), container2) == null) {
					for(UMLOperation removedOperation : classDiff.getRemovedOperations()) {
						if(assignmentInvocationCoveringTheEntireStatement1.matchesOperation(removedOperation, container1, classDiff, modelDiff)) {
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			//check if replacement is wrapped in creation within the first statement
			if(replacementInfo.getReplacements().size() == 1 && creations1.size() > 0) {
				for(String objectCreation1 : creationMap1.keySet()) {
					for(AbstractCall creation1 : creationMap1.get(objectCreation1)) {
						for(Replacement replacement : replacementInfo.getReplacements()) {
							if(creation1.arguments().contains(replacement.getBefore())) {
								String creationAfterReplacement = ReplacementUtil.performArgumentReplacement(creation1.actualString(), replacement.getBefore(), replacement.getAfter());
								String temp = ReplacementUtil.performReplacement(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(), creationAfterReplacement, replacement.getAfter(), LANG1, LANG2);
								int distanceRaw = StringDistance.editDistance(temp, replacementInfo.getArgumentizedString2(), replacementInfo.getRawDistance());
								if(distanceRaw == 0) {
									if(replacement instanceof MethodInvocationReplacement) {
										MethodInvocationReplacement methodInvocationReplacement = (MethodInvocationReplacement)replacement;
										AbstractCall invokedOperationAfter = methodInvocationReplacement.getInvokedOperationAfter();
										r = new ClassInstanceCreationWithMethodInvocationReplacement(creation1.actualString(), invokedOperationAfter.actualString(),
												creation1, invokedOperationAfter, ReplacementType.CLASS_INSTANCE_CREATION_REPLACED_WITH_METHOD_INVOCATION);
										replacementInfo.addReplacement(r);
										return replacementInfo.getReplacements();
									}
									else if(replacement instanceof VariableReplacementWithMethodInvocation) {
										VariableReplacementWithMethodInvocation methodInvocationReplacement = (VariableReplacementWithMethodInvocation)replacement;
										if(methodInvocationReplacement.getDirection().equals(Direction.VARIABLE_TO_INVOCATION)) {
											AbstractCall invokedOperationAfter = methodInvocationReplacement.getInvokedOperation();
											r = new ClassInstanceCreationWithMethodInvocationReplacement(creation1.actualString(), invokedOperationAfter.actualString(),
													creation1, invokedOperationAfter, ReplacementType.CLASS_INSTANCE_CREATION_REPLACED_WITH_METHOD_INVOCATION);
											replacementInfo.addReplacement(r);
											return replacementInfo.getReplacements();
										}
									}
								}
							}
						}
					}
				}
			}
			if(variableDeclarations1.size() > 0  && variableDeclarations2.size() > 0 && variableDeclarations1.toString().equals(variableDeclarations2.toString()) &&
					invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null && (parentMapper == null || operationBodyMapper.isTestCallbackMapper())) {
				//the same call initializes both declarations, thus only a declaration with the same type can be the counterpart of one of them,
				//i.e., HttpClientRequest r1 = client.get(...) with a changed callback, and not Async async = context.async(); (enmasse 5e0e6835)
				boolean sameCall = invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2) &&
						invocationCoveringTheEntireStatement1.getExpression() != null && invocationCoveringTheEntireStatement1.getExpression().equals(invocationCoveringTheEntireStatement2.getExpression());
				int variableDeclarationsInOtherStatements1 = 0;
				for(AbstractCodeFragment fragment1 : replacementInfo.getStatements1()) {
					for(VariableDeclaration variableDeclaration : fragment1.getVariableDeclarations()) {
						if(variableDeclarations1.get(0).getScope().overlaps(variableDeclaration.getScope()) && (!sameCall || variableDeclarations1.get(0).equalType(variableDeclaration))) {
							variableDeclarationsInOtherStatements1++;
						}
					}
				}
				int variableDeclarationsInOtherStatements2 = 0;
				for(AbstractCodeFragment fragment2 : replacementInfo.getStatements2()) {
					for(VariableDeclaration variableDeclaration : fragment2.getVariableDeclarations()) {
						if(variableDeclarations2.get(0).getScope().overlaps(variableDeclaration.getScope()) && (!sameCall || variableDeclarations2.get(0).equalType(variableDeclaration))) {
							variableDeclarationsInOtherStatements2++;
						}
					}
				}
				if(variableDeclarationsInOtherStatements1 == 0 && variableDeclarationsInOtherStatements2 == 0) {
					Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(), invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION);
					replacementInfo.addReplacement(replacement);
					return replacementInfo.getReplacements();
				}
			}
			if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) {
				boolean variableDeclarationInitializer1 =  invocationCoveringTheEntireStatement1.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL);
				boolean variableDeclarationInitializer2 =  invocationCoveringTheEntireStatement2.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL);
				if(variableDeclarationInitializer1 && variableDeclarationInitializer2) {
					if(variableDeclarations1.size() > 0 && (variableDeclarations1.toString().equals(variableDeclarations2.toString()) || renamedVariableInitializedWithWrapperCall())) {
						boolean callToAddedOperation = false;
						boolean callToDeletedOperation = false;
						boolean statementIsExtracted = false;
						if(classDiff != null) {
							UMLOperation addedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement2, classDiff.getAddedOperations(), container2);
							statementIsExtracted = checkIfStatementIsExtracted(statement1, statement2, addedOperation, operationBodyMapper);
							callToAddedOperation = addedOperation != null;
							callToDeletedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement1, classDiff.getRemovedOperations(), container1) != null;
						}
						if(callToAddedOperation != callToDeletedOperation && !statementIsExtracted) {
							Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
									invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME_AND_EXPRESSION);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
					else if(variableDeclarations1.get(0).getVariableName().equals(variableDeclarations2.get(0).getVariableName()) && replacementInfo.getReplacements(ReplacementType.TYPE).size() > 0) {
						boolean callToAddedOperation = false;
						boolean callToDeletedOperation = false;
						if(classDiff != null) {
							boolean superCall2 = invocationCoveringTheEntireStatement2.getExpression() != null && invocationCoveringTheEntireStatement2.getExpression().equals("super");
							if(!superCall2) {
								callToAddedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement2, classDiff.getNextClass().getOperations(), container2) != null;
							}
							boolean superCall1 = invocationCoveringTheEntireStatement1.getExpression() != null && invocationCoveringTheEntireStatement1.getExpression().equals("super");
							if(!superCall1) {
								callToDeletedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement1, classDiff.getOriginalClass().getOperations(), container1) != null;
							}
						}
						if(callToAddedOperation != callToDeletedOperation) {
							Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
									invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_NAME_AND_EXPRESSION);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			else if(creationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) {
				boolean variableDeclarationInitializer1 =  creationCoveringTheEntireStatement1.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL);
				boolean variableDeclarationInitializer2 =  invocationCoveringTheEntireStatement2.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL);
				if(variableDeclarationInitializer1 && variableDeclarationInitializer2) {
					if(variableDeclarations1.toString().equals(variableDeclarations2.toString()) && variableDeclarations1.size() > 0) {
						boolean callToAddedOperation = false;
						boolean callToDeletedOperation = false;
						if(classDiff != null) {
							boolean superCall2 = invocationCoveringTheEntireStatement2.getExpression() != null && invocationCoveringTheEntireStatement2.getExpression().equals("super");
							if(!superCall2) {
								callToAddedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement2, classDiff.getNextClass().getOperations(), container2) != null;
							}
						}
						if(callToAddedOperation != callToDeletedOperation) {
							Replacement replacement = new ClassInstanceCreationWithMethodInvocationReplacement(creationCoveringTheEntireStatement1.actualString(),
									invocationCoveringTheEntireStatement2.actualString(), creationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_REPLACED_WITH_METHOD_INVOCATION);
							replacementInfo.addReplacement(replacement);
							return replacementInfo.getReplacements();
						}
					}
				}
			}
			else if(invocationCoveringTheEntireStatement1 == null && invocationCoveringTheEntireStatement2 == null && methodInvocationMap2.size() > 0) {
				if(variableDeclarations1.toString().equals(variableDeclarations2.toString()) && variableDeclarations1.size() > 0 &&
						variableDeclarations1.get(0).getInitializer() != null && variableDeclarations2.get(0).getInitializer() != null) {
					boolean callToAddedOperation = false;
					boolean statementIsExtracted = false;
					if(classDiff != null) {
						for(String key : methodInvocationMap2.keySet()) {
							AbstractCall call = methodInvocationMap2.get(key).get(0);
							UMLOperation addedOperation = classDiff.matchesOperation(call, classDiff.getAddedOperations(), container2);
							statementIsExtracted = checkIfStatementIsExtracted(statement1, statement2, addedOperation, operationBodyMapper);
							callToAddedOperation = addedOperation != null;
							if(callToAddedOperation) {
								break;
							}
						}
					}
					if(callToAddedOperation && !statementIsExtracted) {
						Replacement replacement = new InitializerReplacement(variableDeclarations1.get(0).getInitializer(), variableDeclarations2.get(0).getInitializer());
						replacementInfo.addReplacement(replacement);
						return replacementInfo.getReplacements();
					}
				}
			}
			return CONTINUE_MATCHING;
		}

		//the returned attribute is replaced with a getter on the same receiver, i.e., return self.ops.base -> return self.ops.get_base(numerical)
		//a getter without arguments, whose receiver and name are those of an attribute the other statement accesses, i.e., context.GetProgress() and context.Progress
		private static boolean getterReplacedWithAttribute(AbstractCall getter, AbstractCodeFragment other) {
			if(getter.getExpression() == null || !getter.arguments().isEmpty()) {
				return false;
			}
			for(LeafExpression variable : other.getVariables()) {
				String attribute = variable.getString();
				int index = attribute.lastIndexOf(".");
				if(index > 0 && attribute.substring(0, index).equals(getter.getExpression())) {
					String name = attribute.substring(index + 1);
					if(getter.getName().equalsIgnoreCase(name) || getter.getName().equalsIgnoreCase("get" + name)) {
						return true;
					}
				}
			}
			return false;
		}

		private boolean attributeReturnReplacedWithGetter() {
			if(variableReturnQualified1 && invocationCoveringTheEntireStatement2 != null && invocationCoveringTheEntireStatement2.getExpression() != null) {
				String attribute = statement1.getVariables().get(0).getString();
				int index = attribute.lastIndexOf(".");
				String qualifier = attribute.substring(0, index);
				String name = attribute.substring(index + 1);
				return qualifier.equals(invocationCoveringTheEntireStatement2.getExpression()) &&
						invocationCoveringTheEntireStatement2.getName().toLowerCase().contains(name.toLowerCase());
			}
			if(variableReturnQualified2 && invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement1.getExpression() != null) {
				String attribute = statement2.getVariables().get(0).getString();
				int index = attribute.lastIndexOf(".");
				String qualifier = attribute.substring(0, index);
				String name = attribute.substring(index + 1);
				return qualifier.equals(invocationCoveringTheEntireStatement1.getExpression()) &&
						invocationCoveringTheEntireStatement1.getName().toLowerCase().contains(name.toLowerCase());
			}
			return false;
		}

		//the variable is renamed, and the call initializing it is replaced with a call to an added operation, which passes its parameters to that call,
		//i.e., Block nestedBlockAfter = Block.of(fragment, container, currentVersion) -> Block blockAfter = blockOf(statement, container, currentVersion),
		//where blockOf(statement, container, version) returns Block.of((StatementObject) statement, container, version) (code-tracker 6969d61a)
		private boolean renamedVariableInitializedWithWrapperCall() {
			if(classDiff == null || variableDeclarations1.size() != 1 || variableDeclarations2.size() != 1 || !variableDeclarations1.get(0).equalType(variableDeclarations2.get(0))) {
				return false;
			}
			String name1 = variableDeclarations1.get(0).getVariableName();
			String name2 = variableDeclarations2.get(0).getVariableName();
			if(replacementInfo.getReplacements(ReplacementType.VARIABLE_NAME).stream().noneMatch(r -> r.getBefore().equals(name1) && r.getAfter().equals(name2)) ||
					!invocationCoveringTheEntireStatement1.identicalOrReplacedArguments(invocationCoveringTheEntireStatement2, replacementInfo.getReplacements(), Collections.emptyList(), Collections.emptyList(), parameterToArgumentMap)) {
				return false;
			}
			UMLOperation addedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement2, classDiff.getAddedOperations(), container2);
			return addedOperation != null && !invocationCoveringTheEntireStatement1.sameCallsPassingParametersOf(addedOperation).isEmpty();
		}

		private Set<Replacement> matchReturnStatements() throws RefactoringMinerTimedOutException {
			boolean attributeGetter = false;
			if(parentMapper == null && ((!numberLiteralReturn1 && !numberLiteralReturn2) || singleReturnStatement) && statement1.getString().startsWith(LANG1.RETURN_SPACE) && statement2.getString().startsWith(LANG2.RETURN_SPACE) && lastStatement &&
					(variableReturnQualified1 == variableReturnQualified2 || (attributeGetter = attributeReturnReplacedWithGetter())) && container1 instanceof UMLOperation && container2 instanceof UMLOperation &&
					(!variableReturnAsLastStatement1 || attributeGetter || declaresSingleVariable(replacementInfo.getStatements1(), statement1)) &&
					(attributeGetter || (possibleExtract = declaresSingleVariable(replacementInfo.getStatements2(), statement2)) || !variableReturnAsLastStatement2) &&
					compatibleSignatureForFinalReturnStatement(operationBodyMapper) &&
					(statement1.getLambdas().size() == statement2.getLambdas().size() || possibleExtract)) {
				boolean callToAddedOperation = false;
				boolean callToDeletedOperation = false;
				boolean isMovedMethod = !container1.getClassName().equals(container2.getClassName());
				int replacementCount = replacementInfo.getReplacements().size();
				if(classDiff != null) {
					if(!container1.getClassName().equals(container2.getClassName()) && modelDiff != null) {
						boolean pushDown = false;
						UMLClassBaseDiff container2Diff = modelDiff.getUMLClassDiff(container2.getClassName());
						if(container2Diff != null && container2Diff.getSuperclass() != null) {
							UMLType superclass = container2Diff.getSuperclass();
							if(container1.getClassName().endsWith("." + superclass.getClassType())) {
								pushDown = true;
							}
						}
						boolean pullUp = false;
						UMLClassBaseDiff container1Diff = modelDiff.getUMLClassDiff(container1.getClassName());
						if(container1Diff != null && container1Diff.getSuperclass() != null) {
							UMLType superclass = container1Diff.getSuperclass();
							if(container2.getClassName().endsWith("." + superclass.getClassType())) {
								pullUp = true;
							}
						}
						if(pullUp || pushDown) {
							isMovedMethod = false;
						}
					}
					Set<String> thisReferences = Set.of(LANG2.THIS, "INSTANCE");
					if(invocationCoveringTheEntireStatement2 != null) {
						Set<String> thisReferences2 = new LinkedHashSet<>();
						Map<String, Set<VariableDeclaration>> variableDeclarationMap2 = container2.variableDeclarationMap();
						for(String key : variableDeclarationMap2.keySet()) {
							for(VariableDeclaration v : variableDeclarationMap2.get(key)) {
								if(v.getType() != null && container2.getClassName().endsWith("." + v.getType().getClassType())) {
									thisReferences2.add(key);
								}
							}
						}
						thisReferences2.addAll(thisReferences);
						boolean superCall2 = invocationCoveringTheEntireStatement2.getExpression() != null && invocationCoveringTheEntireStatement2.getExpression().equals("super");
						boolean thisCall2 = (invocationCoveringTheEntireStatement2.getExpression() != null && thisReferences2.contains(invocationCoveringTheEntireStatement2.getExpression())) || invocationCoveringTheEntireStatement2.getExpression() == null;
						if(!superCall2) {
							List<UMLOperation> addedOperations = classDiff.matchesAllOperation(invocationCoveringTheEntireStatement2, classDiff.getNextClass().getOperations(), container2);
							for(UMLOperation addedOperation : addedOperations) {
								if(!addedOperation.equals(container2) && thisCall2) {
									callToAddedOperation = true;
									break;
								}
							}
							if(callToAddedOperation == false) {
								if(invocationCoveringTheEntireStatement2.getExpression() != null) {
									List<AbstractCall> methodInvocations = methodInvocationMap2.get(invocationCoveringTheEntireStatement2.getExpression());
									if(methodInvocations != null) {
										for(AbstractCall invocation : methodInvocations) {
											boolean thisCall = (invocation.getExpression() != null && thisReferences2.contains(invocation.getExpression())) || invocation.getExpression() == null;
											if(thisCall && classDiff.matchesOperation(invocation, classDiff.getNextClass().getOperations(), container2) != null) {
												callToAddedOperation = true;
												break;
											}
										}
									}
								}
							}
						}
					}
					if(invocationCoveringTheEntireStatement1 != null) {
						Set<String> thisReferences1 = new LinkedHashSet<>();
						Map<String, Set<VariableDeclaration>> variableDeclarationMap1 = container1.variableDeclarationMap();
						for(String key : variableDeclarationMap1.keySet()) {
							for(VariableDeclaration v : variableDeclarationMap1.get(key)) {
								if(v.getType() != null && container1.getClassName().endsWith("." + v.getType().getClassType())) {
									thisReferences1.add(key);
								}
							}
						}
						thisReferences1.addAll(thisReferences);
						boolean superCall1 = invocationCoveringTheEntireStatement1.getExpression() != null && invocationCoveringTheEntireStatement1.getExpression().equals("super");
						boolean thisCall1 = (invocationCoveringTheEntireStatement1.getExpression() != null && thisReferences1.contains(invocationCoveringTheEntireStatement1.getExpression())) || invocationCoveringTheEntireStatement1.getExpression() == null;
						if(!superCall1) {
							List<UMLOperation> removedOperations = classDiff.matchesAllOperation(invocationCoveringTheEntireStatement1, classDiff.getOriginalClass().getOperations(), container1);
							for(UMLOperation removedOperation : removedOperations) {
								if(!removedOperation.equals(container1) && thisCall1) {
									callToDeletedOperation = true;
									break;
								}
							}
							if(callToDeletedOperation == false) {
								if(invocationCoveringTheEntireStatement1.getExpression() != null) {
									List<AbstractCall> methodInvocations = methodInvocationMap1.get(invocationCoveringTheEntireStatement1.getExpression());
									if(methodInvocations != null) {
										for(AbstractCall invocation : methodInvocations) {
											boolean thisCall = (invocation.getExpression() != null && thisReferences1.contains(invocation.getExpression())) || invocation.getExpression() == null;
											if(thisCall && classDiff.matchesOperation(invocation, classDiff.getOriginalClass().getOperations(), container1) != null) {
												callToDeletedOperation = true;
												break;
											}
										}
									}
								}
							}
						}
					}
				}
				if(callToAddedOperation == callToDeletedOperation && !isMovedMethod) {
					if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) {
						ReplacementType replacementType = !invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2) ? ReplacementType.METHOD_INVOCATION_NAME : ReplacementType.METHOD_INVOCATION;
						Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
								invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, replacementType);
						replacementInfo.addReplacement(replacement);
					}
					else if(invocationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null) {
						Replacement replacement = new MethodInvocationWithClassInstanceCreationReplacement(invocationCoveringTheEntireStatement1.actualString(),
								creationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.METHOD_INVOCATION_REPLACED_WITH_CLASS_INSTANCE_CREATION);
						replacementInfo.addReplacement(replacement);
					}
					else if(creationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) {
						Replacement replacement = new ClassInstanceCreationWithMethodInvocationReplacement(creationCoveringTheEntireStatement1.actualString(),
								invocationCoveringTheEntireStatement2.actualString(), creationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION_REPLACED_WITH_METHOD_INVOCATION);
						replacementInfo.addReplacement(replacement);
					}
					else if(creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement2 != null) {
						Replacement replacement = new MethodInvocationReplacement(creationCoveringTheEntireStatement1.actualString(),
								creationCoveringTheEntireStatement2.actualString(), creationCoveringTheEntireStatement1, creationCoveringTheEntireStatement2, ReplacementType.CLASS_INSTANCE_CREATION);
						replacementInfo.addReplacement(replacement);
					}
					else if(methodInvocationMap1.size() > 0 && invocationCoveringTheEntireStatement2 != null) {
						AbstractCall invocation1 = null;
						for(String key : methodInvocationMap1.keySet()) {
							List<AbstractCall> calls = methodInvocationMap1.get(key);
							for(AbstractCall call : calls) {
								if(statement1.getString().endsWith(call.actualString() + LANG1.STATEMENT_TERMINATION)) {
									invocation1 = call;
									break;
								}
							}
							if(invocation1 != null) {
								break;
							}
						}
						if(invocation1 != null) {
							ReplacementType replacementType = !invocation1.identicalName(invocationCoveringTheEntireStatement2) ? ReplacementType.METHOD_INVOCATION_NAME : ReplacementType.METHOD_INVOCATION;
							Replacement replacement = new MethodInvocationReplacement(invocation1.actualString(),
									invocationCoveringTheEntireStatement2.actualString(), invocation1, invocationCoveringTheEntireStatement2, replacementType);
							replacementInfo.addReplacement(replacement);
						}
					}
					else if(methodInvocationMap2.size() > 0 && invocationCoveringTheEntireStatement1 != null) {
						AbstractCall invocation2 = null;
						for(String key : methodInvocationMap2.keySet()) {
							List<AbstractCall> calls = methodInvocationMap2.get(key);
							for(AbstractCall call : calls) {
								if(statement2.getString().endsWith(call.actualString() + LANG2.STATEMENT_TERMINATION)) {
									invocation2 = call;
									break;
								}
							}
							if(invocation2 != null) {
								break;
							}
						}
						if(invocation2 != null) {
							ReplacementType replacementType = !invocationCoveringTheEntireStatement1.identicalName(invocation2) ? ReplacementType.METHOD_INVOCATION_NAME : ReplacementType.METHOD_INVOCATION;
							Replacement replacement = new MethodInvocationReplacement(invocationCoveringTheEntireStatement1.actualString(),
									invocation2.actualString(), invocationCoveringTheEntireStatement1, invocation2, replacementType);
							replacementInfo.addReplacement(replacement);
						}
					}
					else if(invocationCoveringTheEntireStatement1 != null && variableReturn2) {
						VariableReplacementWithMethodInvocation replacement = new VariableReplacementWithMethodInvocation(invocationCoveringTheEntireStatement1.actualString(), statement2.getVariables().get(0).getString(), invocationCoveringTheEntireStatement1, Direction.INVOCATION_TO_VARIABLE);
						replacementInfo.addReplacement(replacement);
					}
					else if(invocationCoveringTheEntireStatement2 != null && variableReturn1) {
						VariableReplacementWithMethodInvocation replacement = new VariableReplacementWithMethodInvocation(statement1.getVariables().get(0).getString(), invocationCoveringTheEntireStatement2.actualString(), invocationCoveringTheEntireStatement2, Direction.VARIABLE_TO_INVOCATION);
						replacementInfo.addReplacement(replacement);
					}
					else if(creationCoveringTheEntireStatement1 != null && variableReturn2) {
						VariableReplacementWithMethodInvocation replacement = new VariableReplacementWithMethodInvocation(creationCoveringTheEntireStatement1.actualString(), statement2.getVariables().get(0).getString(), creationCoveringTheEntireStatement1, Direction.INVOCATION_TO_VARIABLE);
						replacementInfo.addReplacement(replacement);
					}
					else if(creationCoveringTheEntireStatement2 != null && variableReturn1) {
						VariableReplacementWithMethodInvocation replacement = new VariableReplacementWithMethodInvocation(statement1.getVariables().get(0).getString(), creationCoveringTheEntireStatement2.actualString(), creationCoveringTheEntireStatement2, Direction.VARIABLE_TO_INVOCATION);
						replacementInfo.addReplacement(replacement);
					}
					if(invocationCoveringTheEntireStatement1 != null && booleanLiterals2.size() == 1 &&
							statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getBooleanLiterals().get(0).getString() + LANG2.STATEMENT_TERMINATION)) {
						Replacement replacement = new Replacement(invocationCoveringTheEntireStatement1.actualString(), statement2.getBooleanLiterals().get(0).getString(), ReplacementType.METHOD_INVOCATION_REPLACED_WITH_BOOLEAN_LITERAL);
						replacementInfo.addReplacement(replacement);
					}
					if(invocationCoveringTheEntireStatement2 != null && booleanLiterals1.size() == 1 &&
							statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getBooleanLiterals().get(0).getString() + LANG1.STATEMENT_TERMINATION)) {
						Replacement replacement = new Replacement(statement1.getBooleanLiterals().get(0).getString(), invocationCoveringTheEntireStatement2.actualString(), ReplacementType.METHOD_INVOCATION_REPLACED_WITH_BOOLEAN_LITERAL);
						replacementInfo.addReplacement(replacement);
					}
					if(invocationCoveringTheEntireStatement1 != null && numberLiterals2.size() == 1 &&
							statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getNumberLiterals().get(0).getString() + LANG2.STATEMENT_TERMINATION)) {
						Replacement replacement = new Replacement(invocationCoveringTheEntireStatement1.actualString(), statement2.getNumberLiterals().get(0).getString(), ReplacementType.METHOD_INVOCATION_REPLACED_WITH_NUMBER_LITERAL);
						replacementInfo.addReplacement(replacement);
					}
					if(invocationCoveringTheEntireStatement2 != null && numberLiterals1.size() == 1 &&
							statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getNumberLiterals().get(0).getString() + LANG1.STATEMENT_TERMINATION)) {
						Replacement replacement = new Replacement(statement1.getNumberLiterals().get(0).getString(), invocationCoveringTheEntireStatement2.actualString(), ReplacementType.METHOD_INVOCATION_REPLACED_WITH_NUMBER_LITERAL);
						replacementInfo.addReplacement(replacement);
					}
					if(invocationCoveringTheEntireStatement1 != null && statement2.getInfixExpressions().size() >= 1 &&
							(statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getInfixExpressions().get(0).getString() + LANG2.STATEMENT_TERMINATION) ||
							statement2.getString().startsWith(LANG2.RETURN_SPACE + statement2.getInfixExpressions().get(0).getString() + LANG2.TERNARY_CONDITION))) {
						Replacement replacement = new Replacement(invocationCoveringTheEntireStatement1.actualString(), statement2.getInfixExpressions().get(0).getString(), ReplacementType.METHOD_INVOCATION_REPLACED_WITH_INFIX);
						replacementInfo.addReplacement(replacement);
					}
					if(invocationCoveringTheEntireStatement2 != null && statement1.getInfixExpressions().size() >= 1 &&
							(statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getInfixExpressions().get(0).getString() + LANG1.STATEMENT_TERMINATION) ||
							statement1.getString().startsWith(LANG1.RETURN_SPACE + statement1.getInfixExpressions().get(0).getString() + LANG1.TERNARY_CONDITION))) {
						Replacement replacement = new Replacement(statement1.getInfixExpressions().get(0).getString(), invocationCoveringTheEntireStatement2.actualString(), ReplacementType.METHOD_INVOCATION_REPLACED_WITH_INFIX);
						replacementInfo.addReplacement(replacement);
					}
					if(invocationCoveringTheEntireStatement1 != null && statement2.getArrayAccesses().size() == 1 &&
							statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getArrayAccesses().get(0).getString() + LANG2.STATEMENT_TERMINATION)) {
						Replacement replacement = new Replacement(invocationCoveringTheEntireStatement1.actualString(), statement2.getArrayAccesses().get(0).getString(), ReplacementType.METHOD_INVOCATION_REPLACED_WITH_ARRAY_ACCESS);
						replacementInfo.addReplacement(replacement);
					}
					if(invocationCoveringTheEntireStatement2 != null && statement1.getArrayAccesses().size() == 1 &&
							statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getArrayAccesses().get(0).getString() + LANG1.STATEMENT_TERMINATION)) {
						Replacement replacement = new Replacement(statement1.getArrayAccesses().get(0).getString(), invocationCoveringTheEntireStatement2.actualString(), ReplacementType.METHOD_INVOCATION_REPLACED_WITH_ARRAY_ACCESS);
						replacementInfo.addReplacement(replacement);
					}
					if(invocationCoveringTheEntireStatement1 != null && statement2.getParenthesizedExpressions().size() == 1 &&
							statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getParenthesizedExpressions().get(0).getString() + LANG2.STATEMENT_TERMINATION)) {
						Replacement replacement = new Replacement(invocationCoveringTheEntireStatement1.actualString(), statement2.getParenthesizedExpressions().get(0).getString(), ReplacementType.METHOD_INVOCATION_REPLACED_WITH_PARENTHESIZED_EXPRESSION);
						replacementInfo.addReplacement(replacement);
					}
					if(invocationCoveringTheEntireStatement2 != null && statement1.getParenthesizedExpressions().size() == 1 &&
							statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getParenthesizedExpressions().get(0).getString() + LANG1.STATEMENT_TERMINATION)) {
						Replacement replacement = new Replacement(statement1.getParenthesizedExpressions().get(0).getString(), invocationCoveringTheEntireStatement2.actualString(), ReplacementType.METHOD_INVOCATION_REPLACED_WITH_PARENTHESIZED_EXPRESSION);
						replacementInfo.addReplacement(replacement);
					}
					if(variableReturn1 && statement2.getParenthesizedExpressions().size() == 1 &&
							statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getParenthesizedExpressions().get(0).getString() + LANG2.STATEMENT_TERMINATION)) {
						Replacement replacement = new Replacement(statement1.getVariables().get(0).getString(), statement2.getParenthesizedExpressions().get(0).getString(), ReplacementType.VARIABLE_REPLACED_WITH_PARENTHESIZED_EXPRESSION);
						replacementInfo.addReplacement(replacement);
					}
					if(variableReturn2 && statement1.getParenthesizedExpressions().size() == 1 &&
							statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getParenthesizedExpressions().get(0).getString() + LANG1.STATEMENT_TERMINATION)) {
						Replacement replacement = new Replacement(statement1.getParenthesizedExpressions().get(0).getString(), statement2.getVariables().get(0).getString(), ReplacementType.VARIABLE_REPLACED_WITH_PARENTHESIZED_EXPRESSION);
						replacementInfo.addReplacement(replacement);
					}
					if(lambdas1.size() > 0 && lambdas2.size() > 0) {
						boolean lambdaWithBody1 = lambdas1.get(0).getBody() != null;
						boolean lambdaWithBody2 = lambdas2.get(0).getBody() != null;
						if(lambdaWithBody1 != lambdaWithBody2) {
							Replacement replacement = new Replacement(lambdas1.get(0).toString(), lambdas2.get(0).toString(), ReplacementType.LAMBDA_WITH_BODY_REPLACED_LAMBDA_WITH_EXPRESSION);
							replacementInfo.addReplacement(replacement);
						}
					}
					if(booleanLiterals1.size() == 1 && statement2.getInfixExpressions().size() >= 1) {
						boolean returnBoolean1 = statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getBooleanLiterals().get(0).getString() + LANG1.STATEMENT_TERMINATION);
						boolean returnInfix2 = statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getInfixExpressions().get(0).getString() + LANG2.STATEMENT_TERMINATION);
						if(returnBoolean1 && returnInfix2) {
							Replacement replacement = new Replacement(statement1.getBooleanLiterals().get(0).getString(), statement2.getInfixExpressions().get(0).getString(), ReplacementType.BOOLEAN_REPLACED_WITH_INFIX_EXPRESSION);
							replacementInfo.addReplacement(replacement);
						}
					}
					if(booleanLiterals2.size() == 1 && statement1.getInfixExpressions().size() >= 1) {
						boolean returnBoolean2 = statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getBooleanLiterals().get(0).getString() + LANG2.STATEMENT_TERMINATION);
						boolean returnInfix1 = statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getInfixExpressions().get(0).getString() + LANG1.STATEMENT_TERMINATION);
						if(returnBoolean2 && returnInfix1) {
							Replacement replacement = new Replacement(statement1.getInfixExpressions().get(0).getString(), statement2.getBooleanLiterals().get(0).getString(), ReplacementType.BOOLEAN_REPLACED_WITH_INFIX_EXPRESSION);
							replacementInfo.addReplacement(replacement);
						}
					}
					if(statement1.getInfixExpressions().size() >= 1 && statement2.getInfixExpressions().size() >= 1) {
						boolean returnInfix1 = statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getInfixExpressions().get(0).getString() + LANG1.STATEMENT_TERMINATION);
						boolean returnInfix2 = statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getInfixExpressions().get(0).getString() + LANG2.STATEMENT_TERMINATION);
						if(returnInfix1 && returnInfix2) {
							Replacement replacement = new Replacement(statement1.getInfixExpressions().get(0).getString(), statement2.getInfixExpressions().get(0).getString(), ReplacementType.INFIX_EXPRESSION);
							replacementInfo.addReplacement(replacement);
						}
					}
					if(statement1.getInfixExpressions().size() >= 1 && statement2.getInfixExpressions().size() == 0 && statement2.getVariables().size() == 1) {
						boolean returnInfix1 = statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getInfixExpressions().get(0).getString() + LANG1.STATEMENT_TERMINATION) &&
								!statement1.getInfixExpressions().get(0).getString().contains(LANG1.STRING_CONCATENATION);
						boolean returnVariable2 = statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getVariables().get(0).getString() + LANG2.STATEMENT_TERMINATION);
						if(returnInfix1 && returnVariable2) {
							Replacement replacement = new Replacement(statement1.getInfixExpressions().get(0).getString(), statement2.getVariables().get(0).getString(), ReplacementType.VARIABLE_REPLACED_WITH_INFIX_EXPRESSION);
							replacementInfo.addReplacement(replacement);
						}
					}
					if(statement2.getInfixExpressions().size() >= 1 && statement1.getInfixExpressions().size() == 0 && statement1.getVariables().size() == 1) {
						boolean returnInfix2 = statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getInfixExpressions().get(0).getString() + LANG2.STATEMENT_TERMINATION) &&
								!statement2.getInfixExpressions().get(0).getString().contains(LANG2.STRING_CONCATENATION);
						boolean returnVariable1 = statement1.getString().equals(LANG1.RETURN_SPACE + statement1.getVariables().get(0).getString() + LANG1.STATEMENT_TERMINATION);
						if(returnInfix2 && returnVariable1) {
							Replacement replacement = new Replacement(statement1.getVariables().get(0).getString(), statement2.getInfixExpressions().get(0).getString(), ReplacementType.VARIABLE_REPLACED_WITH_INFIX_EXPRESSION);
							replacementInfo.addReplacement(replacement);
						}
					}
					if(replacementInfo.getReplacements().size() > replacementCount) {
						//check if a replacement overlaps a pre-existing one
						List<Replacement> rs = new ArrayList<>(replacementInfo.getReplacements());
						for(int i=replacementCount; i<replacementInfo.getReplacements().size(); i++) {
							Replacement newReplacement = rs.get(i);
							for(int j=0; j<replacementCount; j++) {
								Replacement oldReplacement = rs.get(j);
								if(oldReplacement.getBefore().equals(newReplacement.getBefore()) &&
										!oldReplacement.getAfter().equals(newReplacement.getAfter())) {
									if(newReplacement.getAfter().contains(oldReplacement.getAfter())) {
										replacementInfo.moveLast(oldReplacement);
									}
								}
								if(oldReplacement.getAfter().equals(newReplacement.getAfter()) &&
										!oldReplacement.getBefore().equals(newReplacement.getBefore())) {
									if(newReplacement.getBefore().contains(oldReplacement.getBefore())) {
										replacementInfo.moveLast(oldReplacement);
									}
								}
							}
						}
						return replacementInfo.getReplacements();
					}
				}
			}
			return CONTINUE_MATCHING;
		}
	}

	//returned by the checks of ExactMatching that found no match, to continue with the next check
	private static final Set<Replacement> CONTINUE_MATCHING = Collections.unmodifiableSet(new LinkedHashSet<>());


	//the declared variable became an attribute with the same name and initializer in an object literal,
	//i.e., const routeStartsAndEndsSameFloor = startNode.floor === endNode.floor -> const context = { ..., routeStartsAndEndsSameFloor: startNode.floor === endNode.floor }
	//the statements differ only in corresponding JSX elements, i.e., resizeDrag = (<Draggable onStop={handleStop} zIndex={999}>...</Draggable>)
	//-> resizeDrag = (<Draggable onStop={(e, data) => handleStop(...)}>...</Draggable>), where each pair of different elements is a JSX element replacement
	//holding their diff, and the replacements already found within the elements are kept (i.e., handleStop -> the lambda)
	private static boolean jsxElementsReplaced(AbstractCodeFragment statement1, AbstractCodeFragment statement2, ReplacementInfo replacementInfo) {
		List<JsxElement> elements1 = outermostJsxElements(statement1.getJsxElements());
		List<JsxElement> elements2 = outermostJsxElements(statement2.getJsxElements());
		if(elements1.isEmpty() || elements1.size() != elements2.size()) {
			return false;
		}
		String s1 = statement1.getString();
		List<JsxElementDiff> diffs = new ArrayList<>();
		for(int i=0; i<elements1.size(); i++) {
			JsxElement element1 = elements1.get(i);
			JsxElement element2 = elements2.get(i);
			if(element1.getString().equals(element2.getString())) {
				continue;
			}
			JsxElementDiff diff = new JsxElementDiff(element1, element2);
			if(!diff.isCounterpart()) {
				return false;
			}
			int index = s1.indexOf(element1.getString());
			if(index < 0) {
				return false;
			}
			s1 = s1.substring(0, index) + element2.getString() + s1.substring(index + element1.getString().length());
			diffs.add(diff);
		}
		if(diffs.isEmpty() || !s1.equals(statement2.getString())) {
			return false;
		}
		Set<Replacement> outsideElements = new LinkedHashSet<>();
		for(Replacement replacement : replacementInfo.getReplacements()) {
			boolean withinElements = false;
			for(JsxElementDiff diff : diffs) {
				if(diff.getElement1().getString().contains(replacement.getBefore()) && diff.getElement2().getString().contains(replacement.getAfter())) {
					withinElements = true;
					break;
				}
			}
			if(!withinElements) {
				outsideElements.add(replacement);
			}
		}
		replacementInfo.removeReplacements(outsideElements);
		for(JsxElementDiff diff : diffs) {
			replacementInfo.addReplacement(new JsxElementReplacement(diff));
		}
		return true;
	}

	//the JSX elements not nested in another element of the same statement, in source order
	private static List<JsxElement> outermostJsxElements(List<JsxElement> elements) {
		List<JsxElement> outermost = new ArrayList<>();
		for(JsxElement element : elements) {
			boolean nested = false;
			for(JsxElement other : elements) {
				if(other != element && other.getLocationInfo().subsumes(element.getLocationInfo())) {
					nested = true;
					break;
				}
			}
			if(!nested) {
				outermost.add(element);
			}
		}
		outermost.sort(Comparator.comparingInt(e -> e.getLocationInfo().getStartOffset()));
		return outermost;
	}

	private static boolean declarationInlinedToObjectAttribute(AbstractCodeFragment statement1, AbstractCodeFragment statement2, ReplacementInfo replacementInfo, UMLOperationBodyMapper operationBodyMapper) {
		if(statement1.getVariableDeclarations().size() == 1 && statement1.getVariableDeclarations().get(0).getInitializer() != null) {
			VariableDeclaration declaration1 = statement1.getVariableDeclarations().get(0);
			AbstractExpression initializer1 = declaration1.getInitializer();
			for(AnonymousClassDeclarationObject anonymousClassDeclaration2 : statement2.getAnonymousClassDeclarations()) {
				UMLAnonymousClass anonymousClass2 = anonymousClassDeclaration2.getAnonymousClass();
				if(anonymousClass2 != null) {
					for(UMLAttribute attribute2 : anonymousClass2.getAttributes()) {
						AbstractExpression initializer2 = attribute2.getVariableDeclaration().getInitializer();
						if(attribute2.getName().equals(declaration1.getVariableName()) && initializer2 != null && initializer2.getString().equals(initializer1.getString())) {
							IntersectionReplacement replacement = new IntersectionReplacement(statement1.getString(), statement2.getString(), ReplacementType.CONCATENATION);
							replacementInfo.addReplacement(replacement);
							for(LeafExpression expression1 : statement1.findExpression(initializer1.getString())) {
								for(LeafExpression expression2 : statement2.findExpression(initializer2.getString())) {
									if(expression1.getLocationInfo().equals(initializer1.getLocationInfo()) && expression2.getLocationInfo().equals(initializer2.getLocationInfo())) {
										LeafMapping leafMapping = new LeafMapping(expression1, expression2, operationBodyMapper.getContainer1(), operationBodyMapper.getContainer2());
										replacementInfo.addSubExpressionMapping(leafMapping);
									}
								}
							}
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	//inlined method, whose parameter is passed as argument to a call, and the argument at the call site is an anonymous class replaced with lambda in the parent mapper,
	//i.e., pushExecutorExecute(new NamedRunnable(...) {...}) inlined as pushExecutor.execute(...) {...}, where pushExecutorExecute(namedRunnable) calls pushExecutor.execute(namedRunnable)
	private static boolean anonymousArgumentReplacedWithLambdaInParentMapper(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			ReplacementInfo replacementInfo, UMLOperationBodyMapper operationBodyMapper) {
		UMLOperationBodyMapper parentMapper = operationBodyMapper.getParentMapper();
		AbstractCall callSiteInvocation = operationBodyMapper.getOperationInvocation();
		if(parentMapper == null || callSiteInvocation == null)
			return false;
		AbstractCall invocation1 = statement1.invocationCoveringEntireFragment();
		AbstractCall invocation2 = statement2.invocationCoveringEntireFragment();
		if(invocation1 == null || invocation2 == null || invocation1.getExpression() == null || !invocation1.getExpression().equals(invocation2.getExpression()))
			return false;
		Optional<Map<String, String>> parameterToArgumentMap2 = operationBodyMapper.getParameterToArgumentMap2();
		if(parameterToArgumentMap2.isPresent() && anonymousArgumentReplacedWithLambdaInExtractedMethod(statement1, invocation1, invocation2, callSiteInvocation, parameterToArgumentMap2.get(), parentMapper, replacementInfo)) {
			return true;
		}
		Optional<Map<String, String>> parameterToArgumentMap = operationBodyMapper.getParameterToArgumentMap1();
		if(parameterToArgumentMap.isEmpty())
			return false;
		for(Refactoring r : parentMapper.getRefactoringsAfterPostProcessing()) {
			if(r instanceof ReplaceAnonymousWithLambdaRefactoring) {
				ReplaceAnonymousWithLambdaRefactoring ref = (ReplaceAnonymousWithLambdaRefactoring)r;
				if(ref.getLambdaOwner().equals(statement2) && callSiteInvocation.getLocationInfo().subsumes(ref.getAnonymousClass().getLocationInfo())) {
					for(String argument1 : invocation1.arguments()) {
						String callSiteArgument = parameterToArgumentMap.get().get(argument1);
						if(callSiteArgument != null && callSiteInvocation.arguments().contains(callSiteArgument)) {
							replacementInfo.addReplacement(new Replacement(argument1, ref.getLambda().toString(), ReplacementType.VARIABLE_REPLACED_WITH_LAMBDA));
							if(!invocation1.getName().equals(invocation2.getName())) {
								replacementInfo.addReplacement(new Replacement(invocation1.getName(), invocation2.getName(), ReplacementType.METHOD_INVOCATION_NAME));
							}
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	//extracted method, whose parameter is passed as argument to a call, and the argument at the call site is a lambda replacing an anonymous class in the parent mapper,
	//i.e., pushExecutor.execute(new NamedRunnable(...) {...}) extracted as pushExecutorExecute(...) {...}, where pushExecutorExecute(name, block) calls pushExecutor.execute(name, block)
	private static boolean anonymousArgumentReplacedWithLambdaInExtractedMethod(AbstractCodeFragment statement1, AbstractCall invocation1, AbstractCall invocation2,
			AbstractCall callSiteInvocation, Map<String, String> parameterToArgumentMap2, UMLOperationBodyMapper parentMapper, ReplacementInfo replacementInfo) {
		List<String> callSiteArguments = callSiteInvocation.arguments();
		if(callSiteArguments.isEmpty())
			return false;
		for(Refactoring r : parentMapper.getRefactoringsAfterPostProcessing()) {
			if(r instanceof ReplaceAnonymousWithLambdaRefactoring) {
				ReplaceAnonymousWithLambdaRefactoring ref = (ReplaceAnonymousWithLambdaRefactoring)r;
				if(ref.getAnonymousOwner().equals(statement1) && callSiteInvocation.getLocationInfo().subsumes(ref.getLambda().getLocationInfo())) {
					//the lambda is the trailing (last) argument of the call site
					boolean trailingLambda = callSiteInvocation.getLocationInfo().getEndOffset() == ref.getLambda().getLocationInfo().getEndOffset();
					String lambdaArgument = trailingLambda ? callSiteArguments.get(callSiteArguments.size() - 1) : ref.getLambda().toString();
					for(String argument2 : invocation2.arguments()) {
						String callSiteArgument = parameterToArgumentMap2.get(argument2);
						if(callSiteArgument != null && callSiteArgument.equals(lambdaArgument)) {
							//the argument of statement1 containing the anonymous class declaration replaced with the lambda
							String anonymousArgument1 = null;
							for(AnonymousClassDeclarationObject anonymous : statement1.getAnonymousClassDeclarations()) {
								if(anonymous.getLocationInfo().equals(ref.getAnonymousClass().getLocationInfo())) {
									for(String argument1 : invocation1.arguments()) {
										if(argument1.contains(anonymous.toString())) {
											anonymousArgument1 = argument1;
											break;
										}
									}
									break;
								}
							}
							if(anonymousArgument1 == null)
								return false;
							replacementInfo.addReplacement(new Replacement(anonymousArgument1, argument2, ReplacementType.ANONYMOUS_CLASS_DECLARATION_REPLACED_WITH_LAMBDA));
							if(!invocation1.getName().equals(invocation2.getName())) {
								replacementInfo.addReplacement(new Replacement(invocation1.getName(), invocation2.getName(), ReplacementType.METHOD_INVOCATION_NAME));
							}
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private static boolean multipleVariableDeclarationMatch(List<VariableDeclaration> variableDeclarations1, List<VariableDeclaration> variableDeclarations2) {
		if(variableDeclarations1.size() > 1 && variableDeclarations2.size() > 1) {
			if(variableDeclarations1.toString().equals(variableDeclarations2.toString()))
				return true;
			if(variableDeclarations1.size() == variableDeclarations2.size()) {
				int matches = 0;
				for(int i=0; i<variableDeclarations1.size(); i++) {
					VariableDeclaration v1 = variableDeclarations1.get(i);
					VariableDeclaration v2 = variableDeclarations2.get(i);
					if(v1.getInitializer() != null && v2.getInitializer() != null &&
							v1.getInitializer().getString().equals(v2.getInitializer().getString())) {
						matches++;
					}
					else if(v1.getInitializer() == null && v2.getInitializer() == null && v1.getVariableName().equals(v2.getVariableName())) {
						matches++;
					}
					else if(v1.getVariableName().equals(v2.getVariableName())) {
						matches++;
					}
				}
				if(matches >= variableDeclarations1.size()-1) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean sameTypeChangeInUnmatchedStatements(ObjectCreation creationCoveringTheEntireStatement1, ObjectCreation creationCoveringTheEntireStatement2, ReplacementInfo info) {
		if(creationCoveringTheEntireStatement1.isArray() && creationCoveringTheEntireStatement1.getAnonymousClassDeclaration() != null) {
			return false;
		}
		if(creationCoveringTheEntireStatement2.isArray() && creationCoveringTheEntireStatement2.getAnonymousClassDeclaration() != null) {
			return false;
		}
		boolean match1 = false;
		for(AbstractCodeFragment fragment1 : info.getStatements1()) {
			AbstractCall call = fragment1.creationCoveringEntireFragment();
			if(call != null) {
				if(call.identicalName(creationCoveringTheEntireStatement1)) {
					match1 = true;
					break;
				}
			}
		}
		boolean match2 = false;
		for(AbstractCodeFragment fragment2 : info.getStatements2()) {
			AbstractCall call = fragment2.creationCoveringEntireFragment();
			if(call != null) {
				if(call.identicalName(creationCoveringTheEntireStatement2)) {
					match2 = true;
					break;
				}
			}
		}
		return match1 && match2;
	}

	//the return type of the function changed, and the created type changed with it, i.e.,
	//fn pipe(script: &str) -> CreateTerminal { CreateTerminal { .. } } changed to fn pipe(script: &str, output: &Path) -> CreatePipe { CreatePipe { .. } }
	//but not in anonymous classes, as many of them override the same method with their own return type, i.e., StoreSinglePropertyCursor create() and StoreSingleRelationshipCursor create() (neo4j 021d17c8)
	private static boolean createChangedReturnType(VariableDeclarationContainer container1, VariableDeclarationContainer container2, ObjectCreation creation1, ObjectCreation creation2) {
		if(container1 instanceof UMLOperation operation1 && container2 instanceof UMLOperation operation2 && operation1.getName().equals(operation2.getName()) &&
				operation1.getAnonymousClassContainer().isEmpty() && operation2.getAnonymousClassContainer().isEmpty()) {
			UMLParameter returnParameter1 = operation1.getReturnParameter();
			UMLParameter returnParameter2 = operation2.getReturnParameter();
			return returnParameter1 != null && returnParameter2 != null && !returnParameter1.getType().equals(returnParameter2.getType()) &&
					returnParameter1.getType().equals(creation1.getType()) && returnParameter2.getType().equals(creation2.getType());
		}
		return false;
	}

	private static boolean compatibleExceptionType(ObjectCreation creationCoveringTheEntireStatement1, ObjectCreation creationCoveringTheEntireStatement2) {
		return creationCoveringTheEntireStatement1.getType().equalsWithSubType(creationCoveringTheEntireStatement2.getType()) &&
		creationCoveringTheEntireStatement1.getType().getClassType().endsWith("Exception") &&
		creationCoveringTheEntireStatement2.getType().getClassType().endsWith("Exception");
	}

	private static boolean containsInArguments(AbstractCall call, String key) {
		for(String arg : call.arguments()) {
			if(arg.equals(key) || arg.contains("(" + key) || arg.contains(key + ")") || arg.contains("," + key) || arg.contains(key + ",") || arg.contains(key + ".")) {
				return true;
			}
		}
		return false;
	}

	private static boolean invertedBooleanAssertionWithReplacedSubject(AbstractCall invocation1, AbstractCall invocation2, ReplacementInfo replacementInfo, Constants LANG1, Constants LANG2) {
		boolean inverted = (invocation1.getName().equals("isTrue") && invocation2.getName().equals("isFalse")) ||
				(invocation1.getName().equals("isFalse") && invocation2.getName().equals("isTrue"));
		String expression1 = invocation1.getExpression();
		String expression2 = invocation2.getExpression();
		if(!inverted || !invocation1.arguments().isEmpty() || !invocation2.arguments().isEmpty() || expression1 == null || expression2 == null ||
				expression1.equals(expression2) || !expression1.startsWith("assertThat(") || !expression2.startsWith("assertThat(")) {
			return false;
		}
		for(Replacement replacement : replacementInfo.getReplacements()) {
			expression1 = ReplacementUtil.performReplacement(expression1, expression2, replacement.getBefore(), replacement.getAfter(), LANG1, LANG2);
		}
		return expression1.equals(expression2);
	}

	//whether one of the statements declares the single variable of the statement, i.e., a possible extract or inline of the returned variable
	private static boolean declaresSingleVariable(List<? extends AbstractCodeFragment> statements, AbstractCodeFragment statement) {
		if(statement.getVariables().size() != 1) {
			return false;
		}
		String variable = statement.getVariables().get(0).getString();
		for(AbstractCodeFragment fragment : statements) {
			if(fragment.getVariableDeclaration(variable) != null) {
				return true;
			}
		}
		return false;
	}

	private static boolean compatibleSignatureForFinalReturnStatement(UMLOperationBodyMapper operationBodyMapper) {
		if(operationBodyMapper.getOperation1().equalSignature(operationBodyMapper.getOperation2())) {
			return true;
		}
		List<UMLType> parameterTypeList1 = operationBodyMapper.getOperation1().getParameterTypeList();
		List<UMLType> parameterTypeList2 = operationBodyMapper.getOperation2().getParameterTypeList();
		if(operationBodyMapper.getOperation1().getName().equals(operationBodyMapper.getOperation2().getName()) && operationBodyMapper.getOperation1().compatibleReturnParameter(operationBodyMapper.getOperation2()) &&
				parameterTypeList1.size() > 0 && parameterTypeList2.size() > 0) {
			boolean parameterTypeCompatible = parameterTypeList1.containsAll(parameterTypeList2) ||
					parameterTypeList2.containsAll(parameterTypeList1);
			List<String> parameterNameList1 = operationBodyMapper.getParameterNameList1();
			List<String> parameterNameList2 = operationBodyMapper.getParameterNameList2();
			boolean parameterNameCompatible = parameterNameList1.containsAll(parameterNameList2) ||
					parameterNameList2.containsAll(parameterNameList1);
			Set<UMLType> typeIntersection = new LinkedHashSet<UMLType>(parameterTypeList1);
			typeIntersection.retainAll(parameterTypeList2);
			Set<String> nameIntersection = new LinkedHashSet<String>(parameterNameList1);
			nameIntersection.retainAll(parameterNameList2);
			return (parameterTypeCompatible && parameterNameCompatible) || (typeIntersection.size() >= 2 && nameIntersection.size() >= 2);
		}
		//the parameters differ only by parameters with default values, so the existing calls remain valid, i.e., def get_base(self) -> def get_base(self, numerical=False)
		if(operationBodyMapper.getOperation1().getName().equals(operationBodyMapper.getOperation2().getName()) && operationBodyMapper.getOperation1().compatibleReturnParameter(operationBodyMapper.getOperation2()) &&
				onlyParametersWithDefaultValuesDiffer(operationBodyMapper.getOperation1(), operationBodyMapper.getOperation2())) {
			return true;
		}
		if(operationBodyMapper.getOperation1().getName().contains(operationBodyMapper.getOperation2().getName()) || operationBodyMapper.getOperation2().getName().contains(operationBodyMapper.getOperation1().getName())) {
			return parameterTypeList1.equals(parameterTypeList2) && operationBodyMapper.getOperation1().compatibleReturnParameter(operationBodyMapper.getOperation2());
		}
		return false;
	}

	private static boolean onlyParametersWithDefaultValuesDiffer(UMLOperation operation1, UMLOperation operation2) {
		List<UMLParameter> parameters1 = operation1.getParametersWithoutReturnType();
		List<UMLParameter> parameters2 = operation2.getParametersWithoutReturnType();
		if(parameters1.size() == parameters2.size()) {
			return false;
		}
		List<UMLParameter> fewer = parameters1.size() < parameters2.size() ? parameters1 : parameters2;
		List<UMLParameter> more = parameters1.size() < parameters2.size() ? parameters2 : parameters1;
		for(int i=0; i<more.size(); i++) {
			UMLParameter parameter = more.get(i);
			if(i < fewer.size()) {
				if(!parameter.getName().equals(fewer.get(i).getName())) {
					return false;
				}
			}
			else if(parameter.getVariableDeclaration() == null || parameter.getVariableDeclaration().getInitializer() == null) {
				return false;
			}
		}
		return true;
	}

	private static boolean wrapInMethodCall(String s1, String s2, Map<String, List<AbstractCall>> methodInvocationMap1, ReplacementInfo info) {
		for(String key : methodInvocationMap1.keySet()) {
			List<AbstractCall> calls = methodInvocationMap1.get(key);
			AbstractCall call = calls.get(0);
			if(call.arguments().size() == 1) {
				String argument = new String(call.arguments().get(0));
				for(Replacement replacement : info.getReplacements()) {
					argument = ReplacementUtil.performReplacement(argument, replacement.getBefore(), replacement.getAfter());
				}
				if(s2.contains(argument)) {
					StringBuilder callBuilder = new StringBuilder();
					if(call.getExpression() != null) {
						callBuilder.append(call.getExpression()).append(".");
					}
					callBuilder.append(call.getName());
					callBuilder.append("(");
					callBuilder.append(argument);
					callBuilder.append(")");
					String updatedS2 = s2.replace(argument, callBuilder.toString());
					if(updatedS2.equals(s1)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	//the initialized declarators of statements with several declarators are counterparts only if they share the name or the initializer,
	//i.e., Instance = require('./instance') is not BelongsTo = require('./associations/belongs-to') in var Utils = require('./utils'), Instance = ..., ...; (sequelize d2545644 model.js)
	private static boolean unrelatedDeclarators(AbstractCodeFragment statement1, AbstractCodeFragment statement2, VariableDeclaration v1, VariableDeclaration v2) {
		if(v1 == null || v2 == null || statement1.getVariableDeclarations().size() < 2 || statement2.getVariableDeclarations().size() < 2 ||
				!statement1.getVariableDeclarations().contains(v1) || !statement2.getVariableDeclarations().contains(v2)) {
			return false;
		}
		AbstractExpression initializer1 = v1.getInitializer();
		AbstractExpression initializer2 = v2.getInitializer();
		//the variables unpacked from the same initializer are not declarators with their own initializers, i.e., de2idx, idx2de = load_de_vocab() (texar 3fab8378)
		return initializer1 != null && initializer2 != null && !initializer1.getString().equals(initializer2.getString()) &&
				ownInitializer(statement1, initializer1) && ownInitializer(statement2, initializer2);
	}

	private static boolean ownInitializer(AbstractCodeFragment statement, AbstractExpression initializer) {
		int count = 0;
		for(VariableDeclaration declaration : statement.getVariableDeclarations()) {
			if(declaration.getInitializer() != null && declaration.getInitializer().getString().equals(initializer.getString())) {
				count++;
			}
		}
		return count == 1;
	}

	private static boolean existsVariableDeclarationForV2InitializedWithV1(VariableDeclaration v1, VariableDeclaration v2, ReplacementInfo info) {
		UMLOperationBodyMapper.StatementListQueries queries2 = info.getQueries2();
		if(queries2 != null && v1.getVariableName() != null && v2.getVariableName() != null) {
			return existsVariableDeclarationForV2InitializedWithV1(v1, v2, queries2, info.getExcludedStatement2());
		}
		for(AbstractCodeFragment fragment2 : info.getStatements2()) {
			Constants LANG2 = PathFileUtils.getLang(fragment2.getLocationInfo().getFilePath());
			if(fragment2.getVariableDeclarations().contains(v2)) {
				AbstractExpression initializer = v2.getInitializer();
				if(initializer != null) {
					for(LeafExpression variable : initializer.getVariables()) {
						if(variable.getString().equals(v1.getVariableName()) || variable.getString().equals(LANG2.THIS_DOT + v1.getVariableName())) {
							return true;
						}
					}
				}
				
			}
			if(fragment2.getString().equals(v2.getVariableName() + LANG2.ASSIGNMENT + v1.getVariableName() + LANG2.STATEMENT_TERMINATION)) {
				return true;
			}
			VariableDeclaration v1DeclarationInFragment2 = fragment2.getVariableDeclaration(v1.getVariableName());
			if(v1DeclarationInFragment2 != null) {
				AbstractExpression initializer = v1DeclarationInFragment2.getInitializer();
				if(initializer != null) {
					for(LeafExpression variable : initializer.getVariables()) {
						if(variable.getString().equals(v2.getVariableName())) {
							return true;
						}
					}
				}
			}
			if(fragment2.getString().equals(v1.getVariableName() + LANG2.ASSIGNMENT + v2.getVariableName() + LANG2.STATEMENT_TERMINATION)) {
				return true;
			}
		}
		return false;
	}

	//the checks of each statement through the statements declaring v2, the statements with a declaration of v1, and the statements assigning one variable to the other,
	//found once for the pairs of statements of a matching loop, which compare the same statements
	private static boolean existsVariableDeclarationForV2InitializedWithV1(VariableDeclaration v1, VariableDeclaration v2, UMLOperationBodyMapper.StatementListQueries queries2, AbstractCodeFragment excluded2) {
		for(Object[] entry : queries2.query(List.of("declares", v2), fragment2 -> fragment2.getVariableDeclarations().contains(v2) ? Boolean.TRUE : null)) {
			if(entry[0] != excluded2) {
				Constants LANG2 = PathFileUtils.getLang(((AbstractCodeFragment)entry[0]).getLocationInfo().getFilePath());
				AbstractExpression initializer = v2.getInitializer();
				if(initializer != null) {
					for(LeafExpression variable : initializer.getVariables()) {
						if(variable.getString().equals(v1.getVariableName()) || variable.getString().equals(LANG2.THIS_DOT + v1.getVariableName())) {
							return true;
						}
					}
				}
			}
		}
		String v1Name = v1.getVariableName();
		String v2Name = v2.getVariableName();
		for(Object[] entry : queries2.query(List.of("assignment", v1Name, v2Name), fragment2 -> {
				Constants LANG2 = PathFileUtils.getLang(fragment2.getLocationInfo().getFilePath());
				return fragment2.getString().equals(v2Name + LANG2.ASSIGNMENT + v1Name + LANG2.STATEMENT_TERMINATION) ||
						fragment2.getString().equals(v1Name + LANG2.ASSIGNMENT + v2Name + LANG2.STATEMENT_TERMINATION) ? Boolean.TRUE : null; })) {
			if(entry[0] != excluded2) {
				return true;
			}
		}
		for(Object[] entry : queries2.query(List.of("declaration", v1Name), fragment2 -> fragment2.getVariableDeclaration(v1Name))) {
			if(entry[0] != excluded2) {
				AbstractExpression initializer = ((VariableDeclaration)entry[1]).getInitializer();
				if(initializer != null) {
					for(LeafExpression variable : initializer.getVariables()) {
						if(variable.getString().equals(v2Name)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private static boolean existsVariableDeclarationForV1InitializedWithV2(VariableDeclaration v1, VariableDeclaration v2, ReplacementInfo info) {
		for(AbstractCodeFragment fragment1 : info.getStatements1()) {
			Constants LANG1 = PathFileUtils.getLang(fragment1.getLocationInfo().getFilePath());
			if(fragment1.getVariableDeclarations().contains(v1)) {
				AbstractExpression initializer = v1.getInitializer();
				if(initializer != null) {
					for(LeafExpression variable : initializer.getVariables()) {
						if(variable.getString().equals(v2.getVariableName()) || variable.getString().equals(LANG1.THIS_DOT + v2.getVariableName())) {
							return true;
						}
					}
				}
				
			}
			if(fragment1.getString().equals(v1.getVariableName() + LANG1.ASSIGNMENT + v2.getVariableName() + LANG1.STATEMENT_TERMINATION)) {
				return true;
			}
			VariableDeclaration v2DeclarationInFragment1 = fragment1.getVariableDeclaration(v2.getVariableName());
			if(v2DeclarationInFragment1 != null) {
				AbstractExpression initializer = v2DeclarationInFragment1.getInitializer();
				if(initializer != null) {
					for(LeafExpression variable : initializer.getVariables()) {
						if(variable.getString().equals(v1.getVariableName())) {
							return true;
						}
					}
				}
			}
			if(fragment1.getString().equals(v2.getVariableName() + LANG1.ASSIGNMENT + v1.getVariableName() + LANG1.STATEMENT_TERMINATION)) {
				return true;
			}
		}
		return false;
	}

	private static int mappingsForStatementsInScope(AbstractCodeFragment statement1, AbstractCodeFragment statement2, VariableDeclaration v1, VariableDeclaration v2, Set<AbstractCodeMapping> mappings) {
		boolean increment = v1 != null && v2 != null && statement1.getString().startsWith(v1.getVariableName() + "+=") && statement2.getString().startsWith(v2.getVariableName() + "+=");
		boolean decrement = v1 != null && v2 != null && statement1.getString().startsWith(v1.getVariableName() + "-=") && statement2.getString().startsWith(v2.getVariableName() + "-=");
		if(v1 != null && v2 != null && (increment || decrement) && !mappings.isEmpty()) {
			int count = 0;
			Set<AbstractCodeFragment> statementsInScope1 = v1.getScope().getStatementsInScopeUsingVariable();
			Set<AbstractCodeFragment> statementsInScope2 = v2.getScope().getStatementsInScopeUsingVariable();
			for(AbstractCodeMapping mapping : mappings) {
				if(statementsInScope1.contains(mapping.getFragment1()) && statementsInScope2.contains(mapping.getFragment2())) {
					count++;
				}
				if(mapping.getFragment1().getVariableDeclarations().contains(v1) && mapping.getFragment2().getVariableDeclarations().contains(v2)) {
					count++;
				}
			}
			return count;
		}
		return -1;
	}

	//in an extracted method, variable s1 of the source method is passed as argument to a parameter other than s2,
	//i.e., return (eyeError, lipError); -> return (eyeEnabled, lipEnabled); in HandleSrErrors(eyeError, lipError) called with HandleSrErrors(eyeError, lipError) (VRCFaceTracking 1cc6dae2)
	private static boolean passedToAnotherParameter(String s1, String s2, VariableDeclaration v1, Map<String, String> parameterToArgumentMap, UMLOperationBodyMapper operationBodyMapper) {
		if(v1 == null || operationBodyMapper == null) {
			return false;
		}
		UMLOperationBodyMapper parentMapper = operationBodyMapper.getParentMapper();
		if(parentMapper == null || parentMapper.getContainer1() != operationBodyMapper.getContainer1()) {
			return false;
		}
		boolean passed = false;
		for(Map.Entry<String, String> entry : parameterToArgumentMap.entrySet()) {
			if(sameVariableInParentMapper(s1, v1, entry.getValue(), parentMapper)) {
				if(entry.getKey().equals(s2)) {
					return false;
				}
				passed = true;
			}
		}
		return passed;
	}

	//argument2 of the source method after the extraction is variable v1 of the source method before the extraction, kept with the same name
	private static boolean sameVariableInParentMapper(String s1, VariableDeclaration v1, String argument2, UMLOperationBodyMapper parentMapper) {
		if(!s1.equals(argument2)) {
			return false;
		}
		if(v1.isParameter()) {
			if(parentMapper.getContainer2() != null) {
				for(VariableDeclaration parameter : parentMapper.getContainer2().getParameterDeclarationList()) {
					if(parameter.getVariableName().equals(argument2)) {
						return true;
					}
				}
			}
			return false;
		}
		for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
			if(mapping.getFragment1().getVariableDeclarations().contains(v1)) {
				for(VariableDeclaration declaration : mapping.getFragment2().getVariableDeclarations()) {
					if(declaration.getVariableName().equals(argument2)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static int inconsistentVariableMappingCount(AbstractCodeFragment statement1, AbstractCodeFragment statement2, VariableDeclaration v1, VariableDeclaration v2, Set<AbstractCodeMapping> mappings) {
		int count = 0;
		if(v1 != null && v2 != null) {
			boolean variableDeclarationMismatch = false;
			for(AbstractCodeMapping mapping : mappings) {
				boolean functionLevelScope = mapping.getOperation1().getBody() != null && mapping.getOperation2().getBody() != null &&
						!v1.isParameter() && !v2.isParameter() &&
						statement1.getLANG().equals(Constants.PYTHON) && statement2.getLANG().equals(Constants.PYTHON) &&
						v1.getLocationInfo().getFilePath().equals(v2.getLocationInfo().getFilePath()) &&
						v1.getScope().getEndOffset() == mapping.getOperation1().getBody().getCompositeStatement().getLocationInfo().getEndOffset() &&
						v2.getScope().getEndOffset() == mapping.getOperation2().getBody().getCompositeStatement().getLocationInfo().getEndOffset();
				List<VariableDeclaration> variableDeclarations1 = mapping.getFragment1().getVariableDeclarations();
				List<VariableDeclaration> variableDeclarations2 = mapping.getFragment2().getVariableDeclarations();
				if(variableDeclarations1.contains(v1) &&
						variableDeclarations2.size() > 0 &&
						!variableDeclarations2.contains(v2)) {
					variableDeclarationMismatch = true;
					count++;
				}
				if(variableDeclarations2.contains(v2) &&
						variableDeclarations1.size() > 0 &&
						!variableDeclarations1.contains(v1)) {
					variableDeclarationMismatch = true;
					count++;
				}
				if(mapping.isExact()) {
					boolean containsMapping = true;
					if(statement1 instanceof CompositeStatementObject && statement2 instanceof CompositeStatementObject &&
							statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
						CompositeStatementObject comp1 = (CompositeStatementObject)statement1;
						CompositeStatementObject comp2 = (CompositeStatementObject)statement2;
						containsMapping = comp1.contains(mapping.getFragment1()) && comp2.contains(mapping.getFragment2());
					}
					if(containsMapping && !functionLevelScope) {
						if(VariableReplacementAnalysis.bothFragmentsUseVariable(v1, mapping)) {
							VariableDeclaration otherV1 = mapping.getFragment1().getVariableDeclaration(v1.getVariableName());
							if(otherV1 != null) {
								VariableScope otherV1Scope = otherV1.getScope();
								VariableScope v1Scope = v1.getScope();
								if(otherV1Scope.overlaps(v1Scope)) {
									count++;
								}
							}
							else if(v1.getStatementsInScopeUsingVariable().contains(mapping.getFragment1())) {
								count++;
							}
						}
						if(VariableReplacementAnalysis.bothFragmentsUseVariable(v2, mapping)) {
							VariableDeclaration otherV2 = mapping.getFragment2().getVariableDeclaration(v2.getVariableName());
							if(otherV2 != null) {
								VariableScope otherV2Scope = otherV2.getScope();
								VariableScope v2Scope = v2.getScope();
								if(otherV2Scope.overlaps(v2Scope)) {
									count++;
								}
							}
							else /*if(v2.getStatementsInScopeUsingVariable().contains(mapping.getFragment2()))*/ {
								count++;
							}
						}
					}
				}
				else if(variableDeclarationMismatch && !variableDeclarations1.contains(v1) && !variableDeclarations2.contains(v2)) {
					for(Replacement r : mapping.getReplacements()) {
						if(r.getBefore().equals(v1.getVariableName()) && !r.getAfter().equals(v2.getVariableName())) {
							count++;
						}
						else if(!r.getBefore().equals(v1.getVariableName()) && r.getAfter().equals(v2.getVariableName())) {
							count++;
						}
					}
				}
			}
		}
		return count;
	}

	private static void removeCommonElements(Set<String> strings1, Set<String> strings2) {
		Set<String> intersection = new LinkedHashSet<String>(strings1);
		intersection.retainAll(strings2);
		strings1.removeAll(intersection);
		strings2.removeAll(intersection);
	}

	private static void removeCommonTypes(Set<String> strings1, Set<String> strings2, List<String> types1, List<String> types2) {
		if(types1.size() == types2.size()) {
			Set<String> removeFromIntersection = new LinkedHashSet<String>();
			for(int i=0; i<types1.size(); i++) {
				String type1 = types1.get(i);
				String type2 = types2.get(i);
				if(!type1.equals(type2)) {
					removeFromIntersection.add(type1);
					removeFromIntersection.add(type2);
				}
			}
			Set<String> intersection = new LinkedHashSet<String>(strings1);
			intersection.retainAll(strings2);
			intersection.removeAll(removeFromIntersection);
			strings1.removeAll(intersection);
			strings2.removeAll(intersection);
		}
		else {
			removeCommonElements(strings1, strings2);
		}
	}

	//the creation followed by a Kotlin scope function returning its receiver replaces a variable as a whole, i.e., buf and Buffer().apply {...}
	private static Set<String> withScopeFunctionsOnReceiver(AbstractCodeFragment statement, Set<String> creations, Map<String, List<AbstractCall>> creationMap) {
		Set<String> result = new LinkedHashSet<String>();
		for(String creation : creations) {
			result.add(creation);
			if(creationMap.containsKey(creation)) {
				for(AbstractCall call : creationMap.get(creation)) {
					String string = call.getString();
					if(string != null) {
						String withScopeFunctions = statement.withScopeFunctionsOnReceiver(call);
						if(!withScopeFunctions.equals(string)) {
							result.add(creation + withScopeFunctions.substring(string.length()));
						}
					}
				}
			}
		}
		return result;
	}

	//the Kotlin run on the creation initializing the variable of the call returns the call as its last statement, i.e., buffer.readByteString() with Buffer buffer = new Buffer() and Buffer().run {...; readByteString()},
	//and the creations and the calls are mapped as sub-expressions
	private static boolean matchCallOnInlinedVariableWithRun(AbstractCall invocation1, AbstractCall invocation2, AbstractCodeFragment statement2, ReplacementInfo replacementInfo,
			VariableDeclarationContainer container1, VariableDeclarationContainer container2) {
		if(!invocation2.getName().equals("run") || invocation2.arguments().size() != 1 || invocation2.getExpression() == null || invocation1.getExpression() == null) {
			return false;
		}
		AbstractCall lastCall = null;
		for(LambdaExpressionObject lambda : statement2.getLambdas()) {
			if(lambda.getString().equals(invocation2.arguments().get(0)) && lambda.getBody() != null) {
				List<AbstractStatement> statements = lambda.getBody().getCompositeStatement().getStatements();
				if(statements.size() > 0) {
					lastCall = statements.get(statements.size()-1).invocationCoveringEntireFragment();
				}
			}
		}
		if(lastCall == null || lastCall.getExpression() != null || !lastCall.getName().equals(invocation1.getName()) || !lastCall.equalArguments(invocation1)) {
			return false;
		}
		AbstractCall creation2 = null;
		for(AbstractCall creation : statement2.getCreations()) {
			if(creation.getString().equals(invocation2.getExpression()) && creation.getLocationInfo().getStartOffset() == invocation2.getLocationInfo().getStartOffset()) {
				creation2 = creation;
			}
		}
		if(creation2 instanceof ObjectCreation) {
			for(AbstractCodeFragment fragment1 : replacementInfo.getStatements1()) {
				VariableDeclaration declaration = fragment1.getVariableDeclaration(invocation1.getExpression());
				if(declaration != null && declaration.getInitializer() != null) {
					AbstractCall creation1 = fragment1.creationCoveringEntireFragment();
					if(creation1 instanceof ObjectCreation && ((ObjectCreation)creation1).getType().equals(((ObjectCreation)creation2).getType())) {
						replacementInfo.addSubExpressionMapping(new LeafMapping(creation1, creation2, container1, container2));
						replacementInfo.addSubExpressionMapping(new LeafMapping(invocation1, lastCall, container1, container2));
						return true;
					}
				}
			}
		}
		return false;
	}

	private static Map<String, List<AbstractCall>> convertToMap(List<AbstractCall> calls) {
		Map<String, List<AbstractCall>> methodInvocationMap = new LinkedHashMap<>();
		for(AbstractCall invocation : calls) {
			String methodInvocation = invocation.getString();
			if(methodInvocationMap.containsKey(methodInvocation)) {
				methodInvocationMap.get(methodInvocation).add(invocation);
			}
			else {
				List<AbstractCall> list = new ArrayList<AbstractCall>();
				list.add(invocation);
				methodInvocationMap.put(methodInvocation, list);
			}
		}
		return methodInvocationMap;
	}

	private static Set<String> convertToStringSet(List<? extends LeafExpression> expressions) {
		Set<String> set = new LinkedHashSet<>();
		for(LeafExpression expression : expressions) {
			set.add(expression.getString());
		}
		return set;
	}

	private static Set<String> convertLambdasToStringSet(List<LambdaExpressionObject> expressions) {
		Set<String> set = new LinkedHashSet<>();
		for(LambdaExpressionObject expression : expressions) {
			set.add(expression.getString());
		}
		return set;
	}

	private static boolean sameOccurrencesInArgumentizedStrings(String variable, ReplacementInfo replacementInfo) {
		int occurrences1 = ReplacementUtil.countInstances(replacementInfo.getArgumentizedString1(), variable);
		int occurrences2 = ReplacementUtil.countInstances(replacementInfo.getArgumentizedString2(), variable);
		return occurrences1 > 0 && occurrences1 == occurrences2 &&
				ReplacementUtil.sameCharsBeforeAfter(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(), variable);
	}

	private static void replaceVariablesWithArguments(Set<String> variables, Map<String, String> parameterToArgumentMap) {
		for(String parameter : parameterToArgumentMap.keySet()) {
			String argument = parameterToArgumentMap.get(parameter);
			if(variables.contains(parameter)) {
				if(!StringDistance.isNumeric(argument)) {
					variables.add(argument);
				}
				if(argument.contains("(") && argument.contains(")")) {
					int indexOfOpeningParenthesis = argument.indexOf("(");
					int indexOfClosingParenthesis = argument.lastIndexOf(")");
					boolean openingParenthesisInsideSingleQuotes = ReplacementUtil.isInsideSingleQuotes(argument, indexOfOpeningParenthesis);
					boolean closingParenthesisInsideSingleQuotes = ReplacementUtil.isInsideSingleQuotes(argument, indexOfClosingParenthesis);
					boolean openingParenthesisInsideDoubleQuotes = ReplacementUtil.isInsideDoubleQuotes(argument, indexOfOpeningParenthesis);
					boolean closingParenthesisIndideDoubleQuotes = ReplacementUtil.isInsideDoubleQuotes(argument, indexOfClosingParenthesis);
					if(indexOfOpeningParenthesis < indexOfClosingParenthesis &&
							!openingParenthesisInsideSingleQuotes && !closingParenthesisInsideSingleQuotes &&
							!openingParenthesisInsideDoubleQuotes && !closingParenthesisIndideDoubleQuotes) {
						String arguments = argument.substring(indexOfOpeningParenthesis+1, indexOfClosingParenthesis);
						if(!arguments.isEmpty() && !arguments.contains(",") && !arguments.contains("(") && !arguments.contains(")") && !StringDistance.isNumeric(arguments)) {
							variables.add(arguments);
						}
					}
				}
			}
		}
	}

	private static void replaceVariablesWithArguments(Map<String, List<AbstractCall>> callMap,
			Set<String> calls, Map<String, String> parameterToArgumentMap, Constants LANG) {
		if(isCallChain(callMap.values())) {
			for(String parameter : parameterToArgumentMap.keySet()) {
				String argument = parameterToArgumentMap.get(parameter);
				if(!parameter.equals(argument)) {
					Set<String> toBeAdded = new LinkedHashSet<String>();
					for(String call : calls) {
						String afterReplacement = replaceParameterWithArgument(call, parameter, argument, LANG);
						if(!call.equals(afterReplacement)) {
							toBeAdded.add(afterReplacement);
							List<? extends AbstractCall> oldCalls = callMap.get(call);
							List<AbstractCall> newCalls = new ArrayList<AbstractCall>();
							for(AbstractCall oldCall : oldCalls) {
								AbstractCall newCall = oldCall.update(parameter, argument);
								newCalls.add(newCall);
							}
							callMap.put(afterReplacement, newCalls);
						}
					}
					calls.addAll(toBeAdded);
				}
			}
		}
		else {
			Set<String> finalNewCalls = new LinkedHashSet<String>();
			for(String parameter : parameterToArgumentMap.keySet()) {
				String argument = parameterToArgumentMap.get(parameter);
				if(!parameter.equals(argument)) {
					Set<String> toBeAdded = new LinkedHashSet<String>();
					for(String call : calls) {
						String afterReplacement = replaceParameterWithArgument(call, parameter, argument, LANG);
						if(!call.equals(afterReplacement)) {
							toBeAdded.add(afterReplacement);
							List<? extends AbstractCall> oldCalls = callMap.get(call);
							List<AbstractCall> newCalls = new ArrayList<AbstractCall>();
							for(AbstractCall oldCall : oldCalls) {
								AbstractCall newCall = oldCall.update(parameter, argument);
								newCalls.add(newCall);
							}
							callMap.put(afterReplacement, newCalls);
						}
					}
					finalNewCalls.addAll(toBeAdded);
				}
			}
			calls.addAll(finalNewCalls);
		}
	}

	//the variable that a Rust argument is a reference to is the receiver, where a member of the parameter is accessed,
	//i.e., dst.push(x) is dequeued.push(x) with the argument &mut dequeued, while store(dst) is store(&mut dequeued)
	private static String replaceParameterWithArgument(String call, String parameter, String argument, Constants LANG) {
		String afterReplacement = ReplacementUtil.performArgumentReplacement(call, parameter, argument);
		String value = LANG.referencedValue(argument);
		if(value.equals(argument) || afterReplacement.equals(call)) {
			return afterReplacement;
		}
		return afterReplacement.replace(argument + ".", value + ".");
	}

	private static boolean isCallChain(Collection<List<AbstractCall>> calls) {
		if(calls.size() > 1) {
			AbstractCall previous = null;
			AbstractCall current = null;
			int chainLength = 0;
			for(List<? extends AbstractCall> list : calls) {
				previous = current;
				current = list.get(0);
				if(current != null && previous != null) {
					if(previous.getExpression() != null && previous.getExpression().equals(current.actualString())) {
						chainLength++;
					}
					else {
						return false;
					}
				}
			}
			if(chainLength == calls.size()-1) {
				return true;
			}
		}
		return false;
	}

	//in an extract and move scenario, the fields of the receiver of the call are accessed directly in the extracted method,
	//so the same field of another local object cannot be replaced with code not accessing that object, i.e., (CsmToken)kept.element -> (CsmToken)element,
	//or ((CsmToken)kept.element) -> csmToken, when removed.isWhiteSpace() is extracted to the class of removed declaring element,
	//unless the other object holds an instance of the target class, i.e., assembly.flowControl -> flowControl, when assembly.publication is the receiver before the move
	private static boolean fieldOfAnotherObjectReplaced(AbstractCodeFragment statement1, Set<Replacement> replacements, UMLOperationBodyMapper operationBodyMapper) {
		AbstractCall callSiteInvocation = operationBodyMapper.getOperationInvocation();
		UMLOperationBodyMapper parentMapper = operationBodyMapper.getParentMapper();
		UMLModelDiff modelDiff = operationBodyMapper.getModelDiff();
		if(callSiteInvocation == null || callSiteInvocation.getExpression() == null || parentMapper == null || modelDiff == null ||
				!operationBodyMapper.getContainer1().equals(parentMapper.getContainer1()) ||
				operationBodyMapper.getContainer2().getClassName().equals(operationBodyMapper.getCallSiteOperation().getClassName()))
			return false;
		UMLAbstractClass targetClass = modelDiff.findClassInChildModel(operationBodyMapper.getContainer2().getClassName());
		if(targetClass == null)
			return false;
		String receiver = callSiteInvocation.getExpression();
		for(LeafExpression variable : statement1.getVariables()) {
			String variable1 = variable.getString();
			int dot = variable1.indexOf(".");
			if(dot > 0 && dot == variable1.lastIndexOf(".")) {
				String object1 = variable1.substring(0, dot);
				VariableDeclaration declaration1 = operationBodyMapper.getContainer1().getVariableDeclaration(object1);
				if(!receiver.equals(object1) && !receiver.startsWith(object1 + ".") && declaration1 != null &&
						targetClass.containsAttributeWithName(variable1.substring(dot + 1)) && !holdsInstanceOf(declaration1, targetClass, modelDiff)) {
					for(Replacement replacement : replacements) {
						if(replacement.getBefore().contains(variable1) && !replacement.getAfter().contains(object1 + ".")) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private static boolean holdsInstanceOf(VariableDeclaration declaration, UMLAbstractClass targetClass, UMLModelDiff modelDiff) {
		//a declaration without a type, i.e., a lambda parameter, gives no evidence
		if(!declaration.hasDeclaredType()) {
			return false;
		}
		UMLAbstractClass declarationClass = modelDiff.findClassInParentModel(declaration.getType().getClassType());
		return declarationClass != null && !declarationClass.attributesOfType(targetClass.getName()).isEmpty();
	}

	//the variables declared in the container with one of the object literals as initializer
	private static Set<String> variablesInitializedWith(Set<String> variables, Set<String> objectLiterals, VariableDeclarationContainer container) {
		Set<String> initializedVariables = new LinkedHashSet<>();
		if(!objectLiterals.isEmpty() && container != null) {
			for(String variable : variables) {
				VariableDeclaration declaration = container.getVariableDeclaration(variable);
				if(declaration != null && declaration.getInitializer() != null && objectLiterals.contains(declaration.getInitializer().getString())) {
					initializedVariables.add(variable);
				}
			}
		}
		return initializedVariables;
	}

	private static List<String> variableNames(List<VariableDeclaration> variableDeclarations) {
		return variableDeclarations.stream().map(VariableDeclaration::getVariableName).toList();
	}

	private static Set<String> objectLiterals(AbstractCodeFragment statement) {
		Set<String> objectLiterals = new LinkedHashSet<>();
		for(AnonymousClassDeclarationObject anonymous : statement.getAnonymousClassDeclarations()) {
			if(anonymous.isObjectLiteral()) {
				objectLiterals.add(anonymous.toString());
			}
		}
		return objectLiterals;
	}

	private static void findReplacements(Set<String> strings1, Set<String> strings2, ReplacementInfo replacementInfo, ReplacementType type,
			VariableDeclarationContainer container1, VariableDeclarationContainer container2, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		if(strings1.size() > MAXIMUM_NUMBER_OF_COMPARED_STRINGS || strings2.size() > MAXIMUM_NUMBER_OF_COMPARED_STRINGS ||
				strings1.size()*strings2.size() > MAXIMUM_NUMBER_OF_COMPARED_STRINGS*10 ||
				strings2.size() > 10*strings1.size() || strings1.size() > 10*strings2.size()) {
			return;
		}
		Constants LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		Constants LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		TreeMap<Double, Set<Replacement>> globalReplacementMap = new TreeMap<Double, Set<Replacement>>();
		TreeMap<Double, Set<Replacement>> replacementCache = new TreeMap<Double, Set<Replacement>>();
		if(strings1.size() <= strings2.size()) {
			for(String s1 : strings1) {
				TreeMap<Double, Replacement> replacementMap = new TreeMap<Double, Replacement>();
				for(String s2 : strings2) {
					if(Thread.interrupted()) {
						throw new RefactoringMinerTimedOutException();
					}
					boolean containsMethodSignatureOfAnonymousClass1 = containsMethodSignatureOfAnonymousClass(s1, LANG1);
					boolean containsMethodSignatureOfAnonymousClass2 = containsMethodSignatureOfAnonymousClass(s2, LANG2);
					if(containsMethodSignatureOfAnonymousClass1 != containsMethodSignatureOfAnonymousClass2 &&
							container1 != null && container2 != null &&
							container1.getVariableDeclaration(s1) == null && container2.getVariableDeclaration(s2) == null &&
							classDiff != null && !classDiff.getOriginalClass().containsAttributeWithName(s1) && !classDiff.getNextClass().containsAttributeWithName(s2)) {
						continue;
					}
					String temp = ReplacementUtil.performReplacement(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(), s1, s2, LANG1, LANG2);
					int distanceRaw = StringDistance.editDistance(temp, replacementInfo.getArgumentizedString2());
					if(distanceRaw >= 0 && distanceRaw < replacementInfo.getRawDistance()) {
						Replacement replacement = new Replacement(s1, s2, type);
						double distancenormalized = (double)distanceRaw/(double)Math.max(temp.length(), replacementInfo.getArgumentizedString2().length());
						replacementMap.put(distancenormalized, replacement);
						if(replacementCache.containsKey(distancenormalized)) {
							replacementCache.get(distancenormalized).add(replacement);
						}
						else {
							Set<Replacement> r = new LinkedHashSet<Replacement>();
							r.add(replacement);
							replacementCache.put(distancenormalized, r);
						}
						if(distanceRaw == 0) {
							break;
						}
					}
				}
				if(!replacementMap.isEmpty()) {
					Double distancenormalized = replacementMap.firstEntry().getKey();
					Replacement replacement = replacementMap.firstEntry().getValue();
					if(globalReplacementMap.containsKey(distancenormalized)) {
						globalReplacementMap.get(distancenormalized).add(replacement);
					}
					else {
						Set<Replacement> r = new LinkedHashSet<Replacement>();
						r.add(replacement);
						globalReplacementMap.put(distancenormalized, r);
					}
					if(distancenormalized == 0) {
						break;
					}
				}
			}
		}
		else {
			for(String s2 : strings2) {
				TreeMap<Double, Replacement> replacementMap = new TreeMap<Double, Replacement>();
				for(String s1 : strings1) {
					if(Thread.interrupted()) {
						throw new RefactoringMinerTimedOutException();
					}
					boolean containsMethodSignatureOfAnonymousClass1 = containsMethodSignatureOfAnonymousClass(s1, LANG1);
					boolean containsMethodSignatureOfAnonymousClass2 = containsMethodSignatureOfAnonymousClass(s2, LANG2);
					if(containsMethodSignatureOfAnonymousClass1 != containsMethodSignatureOfAnonymousClass2 &&
							container1 != null && container2 != null &&
							container1.getVariableDeclaration(s1) == null && container2.getVariableDeclaration(s2) == null &&
							classDiff != null && !classDiff.getOriginalClass().containsAttributeWithName(s1) && !classDiff.getNextClass().containsAttributeWithName(s2)) {
						continue;
					}
					String temp = ReplacementUtil.performReplacement(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(), s1, s2, LANG1, LANG2);
					int distanceRaw = StringDistance.editDistance(temp, replacementInfo.getArgumentizedString2());
					if(distanceRaw >= 0 && distanceRaw < replacementInfo.getRawDistance()) {
						Replacement replacement = new Replacement(s1, s2, type);
						double distancenormalized = (double)distanceRaw/(double)Math.max(temp.length(), replacementInfo.getArgumentizedString2().length());
						replacementMap.put(distancenormalized, replacement);
						if(replacementCache.containsKey(distancenormalized)) {
							replacementCache.get(distancenormalized).add(replacement);
						}
						else {
							Set<Replacement> r = new LinkedHashSet<Replacement>();
							r.add(replacement);
							replacementCache.put(distancenormalized, r);
						}
						if(distanceRaw == 0) {
							break;
						}
					}
				}
				if(!replacementMap.isEmpty()) {
					Double distancenormalized = replacementMap.firstEntry().getKey();
					Replacement replacement = replacementMap.firstEntry().getValue();
					if(globalReplacementMap.containsKey(distancenormalized)) {
						globalReplacementMap.get(distancenormalized).add(replacement);
					}
					else {
						Set<Replacement> r = new LinkedHashSet<Replacement>();
						r.add(replacement);
						globalReplacementMap.put(distancenormalized, r);
					}
					if(replacementMap.firstEntry().getKey() == 0) {
						break;
					}
				}
			}
		}
		if(!globalReplacementMap.isEmpty()) {
			Double distancenormalized = globalReplacementMap.firstEntry().getKey();
			if(distancenormalized == 0) {
				Set<Replacement> replacements = globalReplacementMap.firstEntry().getValue();
				for(Replacement replacement : replacements) {
					replacementInfo.addReplacement(replacement);
					replacementInfo.setArgumentizedString1(ReplacementUtil.performReplacement(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(), replacement.getBefore(), replacement.getAfter(), LANG1, LANG2));
				}
			}
			else {
				Set<Replacement> conflictingReplacements = conflictingReplacements(globalReplacementMap, replacementCache);
				Set<String> processedBefores = new LinkedHashSet<String>();
				for(Set<Replacement> replacements : globalReplacementMap.values()) {
					for(Replacement replacement : replacements) {
						if(!conflictingReplacements.contains(replacement)) {
							if(!processedBefores.contains(replacement.getBefore())) {
								replacementInfo.addReplacement(replacement);
								replacementInfo.setArgumentizedString1(ReplacementUtil.performReplacement(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(), replacement.getBefore(), replacement.getAfter(), LANG1, LANG2));
								processedBefores.add(replacement.getBefore());
							}
							else {
								//find the next best match for replacement.getAfter() from the replacement cache
								for(Set<Replacement> replacements2 : replacementCache.values()) {
									boolean found = false;
									for(Replacement replacement2 : replacements2) {
										if(replacement2.getAfter().equals(replacement.getAfter()) && !replacement2.equals(replacement)) {
											replacementInfo.addReplacement(replacement2);
											replacementInfo.setArgumentizedString1(ReplacementUtil.performReplacement(replacementInfo.getArgumentizedString1(), replacementInfo.getArgumentizedString2(), replacement2.getBefore(), replacement2.getAfter(), LANG1, LANG2));
											processedBefores.add(replacement2.getBefore());
											found = true;
											break;
										}
									}
									if(found) {
										break;
									}
								}
							}
						}
					}
				}
			}
		}
	}

	private static Set<Replacement> conflictingReplacements(TreeMap<Double, Set<Replacement>> globalReplacementMap, TreeMap<Double, Set<Replacement>> replacementCache) {
		Map<String, Set<Replacement>> map = new LinkedHashMap<String, Set<Replacement>>();
		for(Map.Entry<Double, Set<Replacement>> entry : globalReplacementMap.entrySet()) {
			Set<Replacement> replacements = entry.getValue();
			Double score = entry.getKey();
			for(Replacement replacement : replacements) {
				String after = replacement.getAfter();
				if(map.containsKey(after)) {
					map.get(after).add(replacement);
				}
				else {
					Set<Replacement> set = new LinkedHashSet<Replacement>();
					set.add(replacement);
					map.put(after, set);
				}
			}
			if(replacementCache.containsKey(score)) {
				Set<Replacement> replacements2 = replacementCache.get(score);
				if(replacements2.size() > 1) {
					for(Replacement replacement : replacements2) {
						String after = replacement.getAfter();
						if(map.containsKey(after)) {
							map.get(after).add(replacement);
						}
					}
				}
			}
		}
		Set<Replacement> conflictingReplacements = new LinkedHashSet<Replacement>();
		for(String key : map.keySet()) {
			Set<Replacement> replacements = map.get(key);
			if(replacements.size() > 1) {
				conflictingReplacements.add(replacements.iterator().next());
			}
		}
		return conflictingReplacements;
	}

	private static Set<Replacement> variableReplacementWithinMethodInvocations(String s1, String s2, Set<String> variables1, Set<String> variables2, Optional<Map<String, String>> parameterToArgumentMap1, Constants LANG1, Constants LANG2) {
		Set<Replacement> tempReplacements = new LinkedHashSet<Replacement>();
		for(String variable1 : variables1) {
			String originalVariable1 = variable1;
			if(parameterToArgumentMap1.isPresent() && parameterToArgumentMap1.get().containsKey(variable1) && !parameterToArgumentMap1.get().get(variable1).equals(variable1)) {
				variable1 = parameterToArgumentMap1.get().get(variable1);
			}
			if((ReplacementUtil.contains(s1, variable1) || s1.endsWith(variable1)) && !s1.equals(variable1) && !s1.equals(LANG1.THIS_DOT + variable1) && !s1.equals("_" + variable1)) {
				int startIndex1 = s1.indexOf(variable1);
				String substringBeforeIndex1 = s1.substring(0, startIndex1);
				String substringAfterIndex1 = s1.substring(startIndex1 + variable1.length(), s1.length());
				for(String variable2 : variables2) {
					if(variable2.endsWith(substringAfterIndex1) && substringAfterIndex1.length() > 1) {
						variable2 = variable2.substring(0, variable2.indexOf(substringAfterIndex1));
					}
					if((ReplacementUtil.contains(s2, variable2) || s2.endsWith(variable2)) && !s2.equals(variable2)) {
						int startIndex2 = s2.indexOf(variable2);
						String substringBeforeIndex2 = s2.substring(0, startIndex2);
						String substringAfterIndex2 = s2.substring(startIndex2 + variable2.length(), s2.length());
						boolean suffixMatch = substringAfterIndex1.equals(substringAfterIndex2) && !substringAfterIndex1.isEmpty();
						if(!suffixMatch && !tempReplacements.isEmpty() && !substringAfterIndex1.isEmpty()) {
							for(Replacement r : tempReplacements) {
								String tmp1 = substringAfterIndex1.replace(r.getBefore(), r.getAfter());
								if(tmp1.equals(substringAfterIndex2)) {
									suffixMatch = true;
									break;
								}
							}
						}
						boolean prefixMatch = substringBeforeIndex1.equals(substringBeforeIndex2) && !substringBeforeIndex1.isEmpty();
						if(!prefixMatch && !tempReplacements.isEmpty() && !substringBeforeIndex1.isEmpty()) {
							for(Replacement r : tempReplacements) {
								String tmp1 = substringBeforeIndex1.replace(r.getBefore(), r.getAfter());
								if(tmp1.equals(substringBeforeIndex2)) {
									prefixMatch = true;
									break;
								}
							}
						}
						if(prefixMatch || suffixMatch) {
							Replacement r = new Replacement(originalVariable1, variable2, ReplacementType.VARIABLE_NAME);
							tempReplacements.add(r);
						}
					}
				}
			}
		}
		String tmp1 = new String(s1);
		Set<Replacement> finalReplacements = new LinkedHashSet<Replacement>();
		for(Replacement replacement : tempReplacements) {
			tmp1 = ReplacementUtil.performReplacement(tmp1, s2, replacement.getBefore(), replacement.getAfter(), LANG1, LANG2);
			finalReplacements.add(replacement);
			if(tmp1.equals(s2)) {
				return finalReplacements;
			}
		}
		if(tmp1.equals(s2)) {
			return finalReplacements;
		}
		else {
			return Collections.emptySet();
		}
	}

	private static Map<Replacement, Boolean> replacementsWithinMethodInvocations(String s1, String s2, Set<String> set1, Set<String> set2, Map<String, List<AbstractCall>> methodInvocationMap1, Map<String, List<AbstractCall>> methodInvocationMap2, Constants LANG) {
		Map<Replacement, Boolean> replacements = new LinkedHashMap<Replacement, Boolean>();
		for(String element1 : set1) {
			if(s1.contains(element1) && !s1.equals(element1) && !s1.equals(LANG.THIS_DOT + element1) && !s1.equals("_" + element1)) {
				int startIndex1 = s1.indexOf(element1);
				String substringBeforeIndex1 = s1.substring(0, startIndex1);
				String substringAfterIndex1 = s1.substring(startIndex1 + element1.length(), s1.length());
				for(String element2 : set2) {
					if(element2.endsWith(substringAfterIndex1) && substringAfterIndex1.length() > 1) {
						element2 = element2.substring(0, element2.indexOf(substringAfterIndex1));
					}
					if(s2.contains(element2) && !s2.equals(element2) && !element1.equals(element2)) {
						int startIndex2 = s2.indexOf(element2);
						String substringBeforeIndex2 = s2.substring(0, startIndex2);
						String substringAfterIndex2 = s2.substring(startIndex2 + element2.length(), s2.length());
						List<? extends AbstractCall> methodInvocationList1 = methodInvocationMap1.get(element1);
						List<? extends AbstractCall> methodInvocationList2 = methodInvocationMap2.get(element2);
						if(substringBeforeIndex1.equals(substringBeforeIndex2) && !substringAfterIndex1.isEmpty() && !substringAfterIndex2.isEmpty() && methodInvocationList1 != null && methodInvocationList2 != null) {
							boolean skip = false;
							if(substringAfterIndex1.length() > substringAfterIndex2.length()) {
								skip = s2.contains(substringAfterIndex1);
								if(substringAfterIndex1.startsWith(".") && !substringAfterIndex1.startsWith(".<")) {
									skip = s2.contains(substringAfterIndex1.substring(1));
								}
								else if(substringAfterIndex1.startsWith(".<") && substringAfterIndex1.contains(">")) {
									skip = s2.contains(substringAfterIndex1.substring(substringAfterIndex1.indexOf(">")+1));
								}
							}
							else if(substringAfterIndex1.length() < substringAfterIndex2.length()) {
								skip = s1.contains(substringAfterIndex2);
								if(substringAfterIndex2.startsWith(".") && !substringAfterIndex2.startsWith(".<")) {
									skip = s1.contains(substringAfterIndex2.substring(1));
								}
								else if(substringAfterIndex2.startsWith(".<") && substringAfterIndex2.contains(">")) {
									skip = s1.contains(substringAfterIndex2.substring(substringAfterIndex2.indexOf(">")+1));
								}
							}
							if(!skip) {
								for(Replacement old : replacements.keySet()) {
									if(old.getBefore().equals(element1) && !old.getAfter().equals(element2)) {
										skip = true;
										break;
									}
									else if(!old.getBefore().equals(element1) && old.getAfter().equals(element2)) {
										skip = true;
										break;
									}
								}
								if(!skip) {
									Replacement r = new MethodInvocationReplacement(element1, element2, methodInvocationList1.get(0), methodInvocationList2.get(0), ReplacementType.METHOD_INVOCATION);
									replacements.put(r, substringAfterIndex1.equals(substringAfterIndex2));
								}
							}
						}
						else if(substringAfterIndex1.equals(substringAfterIndex2) && !substringBeforeIndex1.isEmpty() && !substringBeforeIndex2.isEmpty() && methodInvocationList1 != null && methodInvocationList2 != null) {
							boolean skip = false;
							if(substringBeforeIndex1.length() > substringBeforeIndex2.length()) {
								skip = s2.contains(substringBeforeIndex1);
							}
							else if(substringBeforeIndex1.length() < substringBeforeIndex2.length()) {
								skip = s1.contains(substringBeforeIndex2);
							}
							if(!skip) {
								for(Replacement old : replacements.keySet()) {
									if(old.getBefore().equals(element1) && !old.getAfter().equals(element2)) {
										skip = true;
										break;
									}
									else if(!old.getBefore().equals(element1) && old.getAfter().equals(element2)) {
										skip = true;
										break;
									}
								}
								if(!skip) {
									Replacement r = new MethodInvocationReplacement(element1, element2, methodInvocationList1.get(0), methodInvocationList2.get(0), ReplacementType.METHOD_INVOCATION);
									replacements.put(r, substringBeforeIndex1.equals(substringBeforeIndex2));
								}
							}
						}
					}
				}
			}
		}
		//remove subsumed replacements
		if(replacements.values().contains(true) && replacements.values().contains(false)) {
			Replacement trueReplacement = null;
			for(Replacement key : replacements.keySet()) {
				if(replacements.get(key) == true) {
					trueReplacement = key;
					break;
				}
			}
			Set<Replacement> toBeRemoved = new LinkedHashSet<Replacement>();
			for(Replacement key : replacements.keySet()) {
				if(replacements.get(key) == false) {
					if(key.getBefore().equals(trueReplacement.getBefore()) && trueReplacement.getAfter().contains(key.getAfter())) {
						toBeRemoved.add(key);
					}
					else if(key.getAfter().equals(trueReplacement.getAfter()) && trueReplacement.getBefore().contains(key.getBefore())) {
						toBeRemoved.add(key);
					}
				}
			}
			for(Replacement r : toBeRemoved) {
				replacements.remove(r);
			}
		}
		return replacements;
	}

	private static Map<Replacement, Boolean> replacementsWithinMethodInvocations(String s1, String s2, Set<String> set1, Set<String> set2, Map<String, List<AbstractCall>> methodInvocationMap, Direction direction, Constants LANG) {
		Map<Replacement, Boolean> replacements = new LinkedHashMap<Replacement, Boolean>();
		for(String element1 : set1) {
			if(s1.contains(element1) && !s1.equals(element1) && !s1.equals(LANG.THIS_DOT + element1) && !s1.equals("_" + element1)) {
				int startIndex1 = s1.indexOf(element1);
				String substringBeforeIndex1 = s1.substring(0, startIndex1);
				String substringAfterIndex1 = s1.substring(startIndex1 + element1.length(), s1.length());
				for(String element2 : set2) {
					if(element2.endsWith(substringAfterIndex1) && substringAfterIndex1.length() > 1) {
						element2 = element2.substring(0, element2.indexOf(substringAfterIndex1));
					}
					if(s2.contains(element2) && !s2.equals(element2) && !element1.equals(element2)) {
						int startIndex2 = s2.indexOf(element2);
						String substringBeforeIndex2 = s2.substring(0, startIndex2);
						String substringAfterIndex2 = s2.substring(startIndex2 + element2.length(), s2.length());
						List<? extends AbstractCall> methodInvocationList = null;
						if(direction.equals(Direction.VARIABLE_TO_INVOCATION))
							methodInvocationList = methodInvocationMap.get(element2);
						else if(direction.equals(Direction.INVOCATION_TO_VARIABLE))
							methodInvocationList = methodInvocationMap.get(element1);
						if(substringBeforeIndex1.equals(substringBeforeIndex2) && !substringAfterIndex1.isEmpty() && !substringAfterIndex2.isEmpty() && methodInvocationList != null) {
							boolean skip = false;
							if(substringAfterIndex1.length() > substringAfterIndex2.length()) {
								skip = s2.contains(substringAfterIndex1);
								if(substringAfterIndex1.startsWith(".") && !substringAfterIndex1.startsWith(".<")) {
									skip = s2.contains(substringAfterIndex1.substring(1));
								}
								else if(substringAfterIndex1.startsWith(".<") && substringAfterIndex1.contains(">")) {
									skip = s2.contains(substringAfterIndex1.substring(substringAfterIndex1.indexOf(">")+1));
								}
							}
							else if(substringAfterIndex1.length() < substringAfterIndex2.length()) {
								skip = s1.contains(substringAfterIndex2);
								if(substringAfterIndex2.startsWith(".") && !substringAfterIndex2.startsWith(".<")) {
									skip = s1.contains(substringAfterIndex2.substring(1));
								}
								else if(substringAfterIndex2.startsWith(".<") && substringAfterIndex2.contains(">")) {
									skip = s1.contains(substringAfterIndex2.substring(substringAfterIndex2.indexOf(">")+1));
								}
							}
							if(!skip) {
								Replacement r = new VariableReplacementWithMethodInvocation(element1, element2, methodInvocationList.get(0), direction);
								replacements.put(r, substringAfterIndex1.equals(substringAfterIndex2));
							}
						}
						else if(substringAfterIndex1.equals(substringAfterIndex2) && !substringBeforeIndex1.isEmpty() && !substringBeforeIndex2.isEmpty() && methodInvocationList != null) {
							boolean skip = false;
							if(substringBeforeIndex1.length() > substringBeforeIndex2.length()) {
								skip = s2.contains(substringBeforeIndex1);
							}
							else if(substringBeforeIndex1.length() < substringBeforeIndex2.length()) {
								skip = s1.contains(substringBeforeIndex2);
							}
							if(!skip) {
								Replacement r = new VariableReplacementWithMethodInvocation(element1, element2, methodInvocationList.get(0), direction);
								replacements.put(r, substringBeforeIndex1.equals(substringBeforeIndex2));
							}
						}
					}
				}
			}
		}
		//remove subsumed replacements
		if(replacements.values().contains(true) && replacements.values().contains(false)) {
			Replacement trueReplacement = null;
			for(Replacement key : replacements.keySet()) {
				if(replacements.get(key) == true) {
					trueReplacement = key;
					break;
				}
			}
			Set<Replacement> toBeRemoved = new LinkedHashSet<Replacement>();
			for(Replacement key : replacements.keySet()) {
				if(replacements.get(key) == false) {
					if(key.getBefore().equals(trueReplacement.getBefore()) && trueReplacement.getAfter().contains(key.getAfter())) {
						toBeRemoved.add(key);
					}
					else if(key.getAfter().equals(trueReplacement.getAfter()) && trueReplacement.getBefore().contains(key.getBefore())) {
						toBeRemoved.add(key);
					}
				}
			}
			for(Replacement r : toBeRemoved) {
				replacements.remove(r);
			}
		}
		return replacements;
	}

	private static boolean variablesStartWithSameCase(String s1, String s2, VariableDeclarationContainer container1, VariableDeclarationContainer container2, ReplacementInfo replacementInfo, Constants LANG1, Constants LANG2) {
		if(s1.length() > 0 && s2.length() > 0) {
			StatementObject statement1 = container1.singleReturnStatement();
			StatementObject statement2 = container2.singleReturnStatement();
			boolean bothSingleReturnStatement = statement1 != null && statement2 != null;
			if((s1.contains(".") || s2.contains(".")) && !s1.contains("."+s2) && !s2.contains("."+s1) && !bothSingleReturnStatement && (replacementInfo.getArgumentizedString1().equals(LANG1.RETURN_SPACE + s1 + LANG1.STATEMENT_TERMINATION) ||
					replacementInfo.getArgumentizedString2().equals(LANG2.RETURN_SPACE + s2 + LANG2.STATEMENT_TERMINATION))) {
				return false;
			}
			else if(PRIMITIVE_WRAPPER_CLASS_MAP.values().contains(s1) != PRIMITIVE_WRAPPER_CLASS_MAP.values().contains(s2) &&
					Character.isUpperCase(s1.charAt(0)) != Character.isUpperCase(s2.charAt(0))) {
				return false;
			}
		}
		return true;
	}

	private static boolean nonMatchedStatementUsesVariableInArgument(List<? extends AbstractCodeFragment> statements, String variable, String otherArgument) {
		for(AbstractCodeFragment statement : statements) {
			AbstractCall invocation = statement.invocationCoveringEntireFragment();
			if(invocation != null) {
				for(String argument : invocation.arguments()) {
					String argumentNoWhiteSpace = argument.replaceAll("\\s","");
					if(argument.contains(variable) && !argument.equals(variable) && !argumentNoWhiteSpace.contains("+" + variable + "+") &&
							!argumentNoWhiteSpace.contains(variable + "+") && !argumentNoWhiteSpace.contains("+" + variable) && !argument.equals(otherArgument)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static boolean containsRightHandSideReplacementWithAppendChange(AbstractCodeFragment statement1, AbstractCodeFragment statement2, ReplacementInfo info, Replacement candidateReplacement) {
		Constants LANG1 = PathFileUtils.getLang(statement1.getLocationInfo().getFilePath());
		Constants LANG2 = PathFileUtils.getLang(statement2.getLocationInfo().getFilePath());
		for(Replacement r : info.getReplacements()) {
			if(statement1.getString().endsWith(LANG1.ASSIGNMENT + r.getBefore() + LANG1.STATEMENT_TERMINATION) &&
					statement2.getString().endsWith(LANG2.ASSIGNMENT + r.getAfter() + LANG2.STATEMENT_TERMINATION) &&
					(r.getAfter().startsWith(r.getBefore()) ||
					r.getBefore().startsWith(r.getAfter()))) {
				return true;
			}
		}
		if(statement1.getString().endsWith(LANG1.ASSIGNMENT + candidateReplacement.getBefore() + LANG1.STATEMENT_TERMINATION) &&
				statement2.getString().endsWith(LANG2.ASSIGNMENT + candidateReplacement.getAfter() + LANG2.STATEMENT_TERMINATION)) {
			if(statement1.getString().contains("." + candidateReplacement.getAfter() + LANG1.ASSIGNMENT) && statement2.getString().contains("." + candidateReplacement.getAfter() + LANG2.ASSIGNMENT))
				return true;
			if(statement1.getString().contains("." + candidateReplacement.getBefore() + LANG1.ASSIGNMENT) && statement2.getString().contains("." + candidateReplacement.getBefore() + LANG2.ASSIGNMENT))
				return true;
		}
		if(statement1.getString().startsWith(candidateReplacement.getBefore() + LANG1.ASSIGNMENT) &&
				statement2.getString().startsWith(candidateReplacement.getAfter() + LANG2.ASSIGNMENT) &&
				statement1.getString().endsWith(LANG1.STATEMENT_TERMINATION) && statement2.getString().endsWith(LANG2.STATEMENT_TERMINATION)) {
			String suffix1 = statement1.getString().substring(statement1.getString().indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length(), statement1.getString().lastIndexOf(LANG1.STATEMENT_TERMINATION));
			String suffix2 = statement2.getString().substring(statement2.getString().indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), statement2.getString().lastIndexOf(LANG2.STATEMENT_TERMINATION));
			if(suffix1.startsWith(suffix2) || suffix2.startsWith(suffix1)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isExtractedVariable(VariableDeclaration v2, Set<AbstractCodeMapping> mappings) {
		for(AbstractCodeMapping mapping : mappings) {
			for(Refactoring ref : mapping.getRefactorings()) {
				if(ref instanceof ExtractVariableRefactoring) {
					ExtractVariableRefactoring extract = (ExtractVariableRefactoring)ref;
					if(extract.getVariableDeclaration().equals(v2)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static boolean argumentsWithVariableDeclarationMapping(AbstractCall invocation1, AbstractCall invocation2, Set<AbstractCodeMapping> mappings) {
		if(invocation1.arguments().size() == invocation2.arguments().size()) {
			int differentArguments = 0;
			int matchedArguments = 0;
			for(int i=0; i<invocation1.arguments().size(); i++) {
				String argument1 = invocation1.arguments().get(i);
				String argument2 = invocation2.arguments().get(i);
				if(!argument1.equals(argument2)) {
					differentArguments++;
					for(AbstractCodeMapping mapping : mappings) {
						if(mapping.getFragment1().getVariableDeclaration(argument1) != null && mapping.getFragment2().getVariableDeclaration(argument2) != null) {
							matchedArguments++;
							break;
						}
					}
				}
			}
			return differentArguments == matchedArguments && matchedArguments > 0;
		}
		return false;
	}

	private static boolean lastStatementInParentBlockWithSameParentType(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		if(statement1.isLastStatementInParentBlock() && statement2.isLastStatementInParentBlock()) {
			CompositeStatementObject parent1 = statement1.getParent();
			CompositeStatementObject parent2 = statement2.getParent();
			while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
				parent1 = parent1.getParent(); 
			}
			while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
				parent2 = parent2.getParent(); 
			}
			if(parent1 != null && parent2 != null && parent1.getLocationInfo().getCodeElementType().equals(parent2.getLocationInfo().getCodeElementType())) {
				// check if one is simple if and the other if-else-if
				boolean isBlock1 = statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK);
				boolean isWithinIfBranch1 = isBlock1 ? isIfBranch(statement1, statement1.getParent()) : isIfBranch(statement1.getParent(), statement1.getParent().getParent());
				if(!isWithinIfBranch1 && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && parent1.getStatements().size() == 1 && parent1.getStatements().contains(statement1)) {
					isWithinIfBranch1 = true;
				}
				boolean isWithinElseBranch1 = isBlock1 ? isElseBranch(statement1, statement1.getParent()) : isElseBranch(statement1.getParent(), statement1.getParent().getParent());
				boolean isWithinElseIfBranch1 = false;
				CompositeStatementObject grandGrandParent1 = statement1.getParent().getParent() != null ? statement1.getParent().getParent().getParent() : null;
				if(grandGrandParent1 != null) {
					isWithinElseIfBranch1 = isBlock1 ? isElseIfBranch(statement1.getParent(), statement1.getParent().getParent()) : isElseIfBranch(statement1.getParent().getParent(), grandGrandParent1);
				}
				boolean hasElseIfBranch1 = hasElseIfBranch(parent1);
				//boolean hasElseBranch1 = hasElseBranch(parent1);
				
				boolean isBlock2 = statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK);
				boolean isWithinIfBranch2 = isBlock2 ? isIfBranch(statement2, statement2.getParent()) : isIfBranch(statement2.getParent(), statement2.getParent().getParent());
				if(!isWithinIfBranch2 && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && parent2.getStatements().size() == 1 && parent2.getStatements().contains(statement2)) {
					isWithinIfBranch2 = true;
				}
				boolean isWithinElseBranch2 = isBlock2 ? isElseBranch(statement2, statement2.getParent()) : isElseBranch(statement2.getParent(), statement2.getParent().getParent());
				boolean isWithinElseIfBranch2 = false;
				CompositeStatementObject grandGrandParent2 = statement2.getParent().getParent() != null ? statement2.getParent().getParent().getParent() : null;
				if(grandGrandParent2 != null) {
					isWithinElseIfBranch2 = isBlock2 ? isElseIfBranch(statement2.getParent(), statement2.getParent().getParent()) : isElseIfBranch(statement2.getParent().getParent(), grandGrandParent2);
				}
				boolean hasElseIfBranch2 = hasElseIfBranch(parent2);
				//boolean hasElseBranch2 = hasElseBranch(parent2);
				if(isWithinIfBranch1 == isWithinIfBranch2 && isWithinElseBranch1 == isWithinElseBranch2 && isWithinElseIfBranch1 == isWithinElseIfBranch2 &&
						hasElseIfBranch1 == hasElseIfBranch2 /*&& hasElseBranch1 == hasElseBranch2*/) {
					return true;
				}
			}
			if(parent1 != null && parent2 == null && statement2.getParent() != null) {
				List<AbstractStatement> statements2 = statement2.getParent().getAllStatements();
				if(statements2.size() > 0) {
					AbstractStatement first = statements2.get(0);
					Constants LANG2 = PathFileUtils.getLang(first.getLocationInfo().getFilePath());
					if(first.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
						CompositeStatementObject comp = (CompositeStatementObject)first;
						List<AbstractCodeFragment> leaves = comp.getLeaves();
						if(leaves.size() > 0) {
							AbstractCodeFragment lastLeaf = leaves.get(leaves.size()-1);
							if(lastLeaf.getString().equals(LANG2.RETURN_STATEMENT) || lastLeaf.getString().startsWith(LANG2.RETURN_SPACE)) {
								return true;
							}
						}
					}
				}
			}
		}
		return false;
	}

	private static void addLeafMappings(AbstractCodeFragment statement1, AbstractCodeFragment statement2, Replacement r, ReplacementInfo replacementInfo, VariableDeclarationContainer container1, VariableDeclarationContainer container2) {
		List<LeafExpression> leafExpressions1 = statement1.findExpression(r.getBefore());
		List<LeafExpression> leafExpressions2 = statement2.findExpression(r.getAfter());
		if(statement1.getVariables().containsAll(leafExpressions1) && statement2.getVariables().containsAll(leafExpressions2)) {
			return;
		}
		if(leafExpressions1.size() == leafExpressions2.size()) {
			for(int i=0; i<leafExpressions1.size(); i++) {
				LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), leafExpressions2.get(i), container1, container2);
				replacementInfo.addSubExpressionMapping(leafMapping);
			}
		}
	}

	//the condition of a statement is a call to an added operation, which has the other statement, or a statement enclosing it, in its body, thus the other statement is extracted (or inlined, when the operation is removed),
	//i.e., if(anonymousClass.getLocationInfo().equals(anonymousClassDeclaration.getLocationInfo())) is not matched with if(isAddedInAnonymousClass(composite, ...)) (code-tracker 6969d61a)
	private static boolean conditionInCalledOperation(AbstractCodeFragment statement1, AbstractCodeFragment statement2, UMLOperationBodyMapper operationBodyMapper) {
		UMLAbstractClassDiff classDiff = operationBodyMapper.getClassDiff();
		return classDiff != null && (conditionCallsOperationWithStatement(statement2, statement1, classDiff.getAddedOperations(), operationBodyMapper.getContainer2(), classDiff) ||
				conditionCallsOperationWithStatement(statement1, statement2, classDiff.getRemovedOperations(), operationBodyMapper.getContainer1(), classDiff));
	}

	private static boolean conditionCallsOperationWithStatement(AbstractCodeFragment caller, AbstractCodeFragment statement, List<UMLOperation> operations,
			VariableDeclarationContainer container, UMLAbstractClassDiff classDiff) {
		if(operations.isEmpty() || !(statement instanceof CompositeStatementObject) || !(caller instanceof CompositeStatementObject composite) || composite.getExpressions().size() != 1) {
			return false;
		}
		AbstractCall call = composite.getExpressions().get(0).invocationCoveringEntireFragment();
		UMLOperation operation = call != null ? classDiff.matchesOperation(call, operations, container) : null;
		if(operation == null || operation.equals(container) || operation.getBody() == null) {
			return false;
		}
		Set<String> statements = new HashSet<>();
		for(CompositeStatementObject innerNode : operation.getBody().getCompositeStatement().getInnerNodes()) {
			if(!innerNode.getExpressions().isEmpty()) {
				statements.add(innerNode.getString());
			}
		}
		//a statement nested in an extracted statement is also extracted, i.e., if(equalOperator.test(nestedBlockAfter)) nested in the if statement above
		for(AbstractCodeFragment parent = statement; parent != null; parent = parent.getParent()) {
			if(statements.contains(parent.getString())) {
				return true;
			}
		}
		return false;
	}

	private static boolean checkIfStatementIsExtracted(AbstractCodeFragment statement1, AbstractCodeFragment statement2, UMLOperation addedOperation, UMLOperationBodyMapper operationBodyMapper) {
		boolean nested = operationBodyMapper.isNested();
		UMLAbstractClassDiff classDiff = operationBodyMapper.getClassDiff();
		if(classDiff != null) { 
			AbstractCall invocationCoveringTheEntireStatement2 = statement1.invocationCoveringEntireFragment();
			if(invocationCoveringTheEntireStatement2 != null) {
				if(addedOperation != null && addedOperation.getBody() != null) {
					for(AbstractCodeFragment fragment : addedOperation.getBody().getCompositeStatement().getLeaves()) {
						if(fragment.getString().equals(statement1.getString())) {
							return true;
						}
						if(fragment.getVariableDeclarations().size() > 0 && fragment.getVariableDeclarations().toString().equals(statement1.getVariableDeclarations().toString())) {
							return true;
						}
						Constants LANG2 = PathFileUtils.getLang(fragment.getLocationInfo().getFilePath());
						if(statement1.getVariableDeclarations().size() > 0 && statement1.getVariableDeclarations().get(0).getInitializer() != null &&
								fragment.getString().equals(LANG2.RETURN_SPACE + statement1.getVariableDeclarations().get(0).getInitializer().getString() + LANG2.STATEMENT_TERMINATION) &&
								(!fragment.getParent().equals(addedOperation.getBody().getCompositeStatement()) || nested)) {
							return true;
						}
						for(AnonymousClassDeclarationObject anonymous : fragment.getAnonymousClassDeclarations()) {
							UMLAnonymousClass anonymousClass = addedOperation.findAnonymousClass(anonymous);
							if(anonymousClass != null) {
								for(UMLOperation anonymousOperation : anonymousClass.getOperations()) {
									if(anonymousOperation.getBody() != null) {
										for(AbstractCodeFragment anonymousFragment : anonymousOperation.getBody().getCompositeStatement().getLeaves()) {
											if(anonymousFragment.getString().equals(statement1.getString())) {
												return true;
											}
										}
									}
								}
							}
						}
					}
				}
			}
		}
		return false;
	}

	private static boolean bothContainNullInDifferentIndexes(AbstractCall call1, AbstractCall call2, Constants LANG1, Constants LANG2) {
		if(call1 != null && call2 != null && call1.arguments().contains(LANG1.NULL) && call2.arguments().contains(LANG2.NULL)) {
			int index1 = call1.arguments().indexOf(LANG1.NULL);
			int index2 = call2.arguments().indexOf(LANG2.NULL);
			return index1 != index2;
		}
		return false;
	}

	private static boolean matchingArgument(Set<String> variables1, Set<String> literals2, AbstractCall call1, AbstractCall call2) {
		if(call1 != null && call2 != null && call1.arguments().size() == call2.arguments().size()) {
			for(int i=0; i<call1.arguments().size(); i++) {
				String arg1 = call1.arguments().get(i);
				String arg2 = call2.arguments().get(i);
				if(variables1.contains(arg1) && literals2.contains(arg2)) {
					return true;
				}
			}
		}
		return false;
	}

	private static Set<AbstractCodeFragment> additionallyMatchedStatements(List<VariableDeclaration> variableDeclarations, List<? extends AbstractCodeFragment> unmatchedStatements) {
		Set<AbstractCodeFragment> additionallyMatchedStatements = new LinkedHashSet<AbstractCodeFragment>();
		if(!variableDeclarations.isEmpty()) {
			for(AbstractCodeFragment codeFragment : unmatchedStatements) {
				for(VariableDeclaration variableDeclaration : codeFragment.getVariableDeclarations()) {
					if(variableDeclaration.getVariableName().equals(variableDeclarations.get(0).getVariableName()) &&
							variableDeclaration.equalType(variableDeclarations.get(0))) {
						additionallyMatchedStatements.add(codeFragment);
						break;
					}
				}
			}
		}
		return additionallyMatchedStatements;
	}

	private static boolean matchAsLambdaExpressionArgument(String s1, String s2, Map<String, String> parameterToArgumentMap, ReplacementInfo replacementInfo, AbstractCodeFragment statement1, VariableDeclarationContainer container2, UMLOperationBodyMapper operationBodyMapper) {
		UMLOperationBodyMapper parentMapper = operationBodyMapper.getParentMapper();
		Constants LANG2 = PathFileUtils.getLang(operationBodyMapper.getContainer2().getLocationInfo().getFilePath());
		if(parentMapper != null && s2.contains(LANG2.LAMBDA_ARROW)) {
			for(String parameterName : parameterToArgumentMap.keySet()) {
				String argument = parameterToArgumentMap.get(parameterName);
				if(!parameterName.equals(argument) && !argument.isEmpty() && s2.contains(argument)) {
					for(VariableDeclaration parameter : container2.getParameterDeclarationList()) {
						if(parameterName.equals(parameter.getVariableName())) {
							String lambdaArrow = "()" + LANG2.LAMBDA_ARROW;
							String supplierGet = ".get()";
							UMLType parameterType = parameter.getType();
							if(parameterType != null && parameterType.getClassType().equals("Supplier") && s2.contains(supplierGet) && s2.contains(lambdaArrow)) {
								String tmp = s2.replace(supplierGet, "");
								tmp = tmp.replace(lambdaArrow, "");
								if(s1.equals(tmp)) {
									for(AbstractCodeFragment nonMappedLeafT2 : parentMapper.getNonMappedLeavesT2()) {
										List<AbstractCall> methodInvocations = nonMappedLeafT2.getMethodInvocations();
										if(methodInvocations.contains(operationBodyMapper.getOperationInvocation())) {
											List<LambdaExpressionObject> lambdas = nonMappedLeafT2.getLambdas();
											for(LambdaExpressionObject lambda : lambdas) {
												AbstractExpression lambdaExpression = lambda.getExpression();
												if(lambdaExpression != null && lambda.toString().equals(argument)) {
													List<VariableDeclaration> variableDeclarations = statement1.getVariableDeclarations();
													for(VariableDeclaration variableDeclaration : variableDeclarations) {
														AbstractExpression initializer = variableDeclaration.getInitializer();
														if(initializer != null && initializer.getString().equals(lambdaExpression.getString())) {
															LeafMapping mapping = operationBodyMapper.createLeafMapping(initializer, lambdaExpression, parameterToArgumentMap, false, false);
															operationBodyMapper.addMapping(mapping);
															String before = argument.substring(lambdaArrow.length());
															String after = parameterName + supplierGet;
															Replacement r = new Replacement(before, after, ReplacementType.LAMBDA_EXPRESSION_ARGUMENT);
															replacementInfo.addReplacement(r);
															return true;
														}
													}
												}
											}
										}
									}
								}
							}
						}
					}
				}
			}
		}
		return false;
	}

	private static boolean isExpressionOfAnotherMethodInvocation(AbstractCall invocation, Map<String, List<AbstractCall>> invocationMap) {
		for(String key : invocationMap.keySet()) {
			List<? extends AbstractCall> invocations = invocationMap.get(key);
			for(AbstractCall call : invocations) {
				if(!call.equals(invocation) && call.getExpression() != null && call.getExpression().equals(invocation.actualString())) {
					for(String argument : call.arguments()) {
						if(invocationMap.containsKey(argument)) {
							List<? extends AbstractCall> argumentInvocations = invocationMap.get(argument);
							for(AbstractCall argumentCall : argumentInvocations) {
								if(argumentCall.identicalName(invocation) && argumentCall.equalArguments(invocation)) {
									return true;
								}
							}
						}
					}
				}
			}
		}
		return false;
	}

	private static boolean matchPairOfRemovedAddedOperationsWithIdenticalBody(AbstractCall call1, AbstractCall call2, UMLOperationBodyMapper operationBodyMapper) {
		VariableDeclarationContainer container1 = operationBodyMapper.getContainer1();
		VariableDeclarationContainer container2 = operationBodyMapper.getContainer2();
		UMLAbstractClassDiff classDiff = operationBodyMapper.getClassDiff();
		UMLModelDiff modelDiff = operationBodyMapper.getModelDiff();
		if(classDiff != null) {
			for(UMLOperation removedOperation : classDiff.getRemovedOperations()) {
				if(call1.matchesOperation(removedOperation, container1, classDiff, modelDiff)) {
					for(UMLOperation addedOperation : classDiff.getAddedOperations()) {
						if(call2.matchesOperation(addedOperation, container2, classDiff, modelDiff)) {
							if(equivalentBodies(removedOperation, addedOperation)) {
								return true;
							}
						}
					}
				}
			}
			//a class method replaced by a module function of the same file, or the reverse,
			//i.e., this.maybeReplace(result, obj, key, node) -> replaceNode(obj, key, node, result) (babel f9480b52 TraversalContext.prototype.maybeReplace -> function replaceNode)
			if(modelDiff != null) {
				UMLClass moduleClass1 = modelDiff.getParentModuleClass(classDiff.getOriginalClass().getSourceFile());
				UMLClass moduleClass2 = modelDiff.getChildModuleClass(classDiff.getNextClass().getSourceFile());
				if(moduleClass1 != null && moduleClass2 != null) {
					for(UMLOperation removedOperation : modelDiff.getRemovedOperationsInFile(classDiff.getOriginalClass().getSourceFile())) {
						if(call1.matchesOperation(removedOperation, container1, classDiff, modelDiff)) {
							boolean removedModuleFunction = moduleClass1.getOperations().contains(removedOperation);
							for(UMLOperation addedOperation : modelDiff.getAddedOperationsInFile(classDiff.getNextClass().getSourceFile())) {
								if(call2.matchesOperation(addedOperation, container2, classDiff, modelDiff) &&
										removedModuleFunction != moduleClass2.getOperations().contains(addedOperation) && equivalentBodies(removedOperation, addedOperation)) {
									return true;
								}
							}
						}
					}
				}
			}
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				if(mapper.getContainer1().getBodyHashCode() == mapper.getContainer2().getBodyHashCode() &&
						call1.matchesOperation(mapper.getContainer1(), container1, classDiff, modelDiff) &&
						call2.matchesOperation(mapper.getContainer2(), container2, classDiff, modelDiff)) {
					return true;
				}
			}
		}
		return false;
	}

	public static boolean equivalentBodies(UMLOperation removedOperation, UMLOperation addedOperation) {
		if(removedOperation.getBodyHashCode() == addedOperation.getBodyHashCode()) {
			return true;
		}
		List<String> removed = removedOperation.stringRepresentation();
		List<String> added = addedOperation.stringRepresentation();
		// 3 corresponds to the opening and closing bracket of a method + a single statement
		if(added.size() > 3 && removed.size() > 3) {
			if(added.containsAll(removed) || removed.containsAll(added)) {
				return true;
			}
			return sameControlStructure(removedOperation.getBody(), addedOperation.getBody());
		}
		return false;
	}

	//bodies differing only in leaf statements, with the same conditionals and loops in the same order and a common leaf statement,
	//i.e., node = obj[key] = result; ... this.flatten(); -> obj[key] = result; ... return true; under the same four if statements (babel f9480b52 maybeReplace -> replaceNode)
	private static boolean sameControlStructure(OperationBody body1, OperationBody body2) {
		if(body1 == null || body2 == null) {
			return false;
		}
		List<String> innerNodes1 = new ArrayList<String>();
		for(CompositeStatementObject innerNode : body1.getCompositeStatement().getInnerNodes()) {
			if(innerNode != body1.getCompositeStatement()) {
				innerNodes1.add(innerNode.getString());
			}
		}
		List<String> innerNodes2 = new ArrayList<String>();
		for(CompositeStatementObject innerNode : body2.getCompositeStatement().getInnerNodes()) {
			if(innerNode != body2.getCompositeStatement()) {
				innerNodes2.add(innerNode.getString());
			}
		}
		boolean nonBlockInnerNode = false;
		for(CompositeStatementObject innerNode : body1.getCompositeStatement().getInnerNodes()) {
			if(innerNode != body1.getCompositeStatement() && !innerNode.isBlock()) {
				nonBlockInnerNode = true;
				break;
			}
		}
		if(!nonBlockInnerNode || !innerNodes1.equals(innerNodes2)) {
			return false;
		}
		Set<String> leaves2 = new HashSet<String>();
		for(AbstractCodeFragment leaf : body2.getCompositeStatement().getLeaves()) {
			leaves2.add(leaf.getString());
		}
		for(AbstractCodeFragment leaf : body1.getCompositeStatement().getLeaves()) {
			if(leaves2.contains(leaf.getString())) {
				return true;
			}
		}
		return false;
	}

	//a lambda inside an anonymous class declaration of its own statement, i.e., (s) => {...} in a method of { displayName: ..., withMockServices() {...} },
	//belongs to the body of the anonymous class, which is matched with the anonymous class of the other side (compass 63036d30)
	private static boolean withinAnonymousClassDeclaration(LambdaExpressionObject lambda, List<AnonymousClassDeclarationObject> anonymousClassDeclarations) {
		for(AnonymousClassDeclarationObject anonymous : anonymousClassDeclarations) {
			if(anonymous.getLocationInfo().subsumes(lambda.getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	//a lambda returning an anonymous class declaration, i.e., listener -> new Parser.Listener.Wrapper(listener) {...}, wraps the anonymous class replacing or replaced by
	//the anonymous class of the other side, which is matched as anonymous class, and not its body (jetty.project 420ec7cc)
	private static boolean wrapsAnonymousClassDeclaration(LambdaExpressionObject lambda) {
		return lambda.getBody() == null && lambda.getExpression() != null && !lambda.getExpression().getAnonymousClassDeclarations().isEmpty();
	}

	//an anonymous class matched with an anonymous class of the other side, i.e., the unchanged tap({ subscribe: () => {...} }) object literal, is not replaced by or replacing a lambda (apollo-client c3fceda8)
	private static boolean matchedAnonymousClass(UMLAnonymousClass anonymousClass, UMLOperationBodyMapper operationBodyMapper, boolean originalSide) {
		if(anonymousClass != null) {
			for(UMLAnonymousClassDiff anonymousClassDiff : operationBodyMapper.getAnonymousClassDiffs()) {
				UMLAbstractClass matched = originalSide ? anonymousClassDiff.getOriginalClass() : anonymousClassDiff.getNextClass();
				if(matched.getLocationInfo().equals(anonymousClass.getLocationInfo())) {
					return true;
				}
			}
		}
		return false;
	}

	private static Set<Replacement> processAnonymousAndLambdas(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			Map<String, String> parameterToArgumentMap, ReplacementInfo replacementInfo,
			AbstractCall invocationCoveringTheEntireStatement1,
			AbstractCall invocationCoveringTheEntireStatement2,
			Map<String, List<AbstractCall>> methodInvocationMap1,
			Map<String, List<AbstractCall>> methodInvocationMap2,
			List<AnonymousClassDeclarationObject> anonymousClassDeclarations1,
			List<AnonymousClassDeclarationObject> anonymousClassDeclarations2,
			List<LambdaExpressionObject> lambdas1,
			List<LambdaExpressionObject> lambdas2,
			UMLOperationBodyMapper operationBodyMapper)
			throws RefactoringMinerTimedOutException {
		VariableDeclarationContainer container1 = operationBodyMapper.getContainer1();
		VariableDeclarationContainer container2 = operationBodyMapper.getContainer2();
		UMLOperationBodyMapper parentMapper = operationBodyMapper.getParentMapper();
		List<UMLOperationBodyMapper> lambdaMappers = replacementInfo.getLambdaMappers();
		boolean replacementAdded = false;
		if(!anonymousClassDeclarations1.isEmpty() && !anonymousClassDeclarations2.isEmpty() && container1 != null && container2 != null) {
			TextsBeforeAnonymousClasses textsBeforeAnonymousClasses = new TextsBeforeAnonymousClasses(statement1, statement2, anonymousClassDeclarations1, anonymousClassDeclarations2, container1, container2);
			if(anonymousClassDeclarations1.size() == anonymousClassDeclarations2.size()) {
				for(int i=0; i<anonymousClassDeclarations1.size(); i++) {
					AnonymousClassDeclarationObject anonymousClassDeclaration1 = anonymousClassDeclarations1.get(i);
					AnonymousClassDeclarationObject anonymousClassDeclaration2 = anonymousClassDeclarations2.get(i);
					UMLAnonymousClass anonymousClass1 = anonymousClassDeclaration1.getAnonymousClass();
					UMLAnonymousClass anonymousClass2 = anonymousClassDeclaration2.getAnonymousClass();
					boolean anonymousClassDiffFound = false;
					for(UMLAnonymousClassDiff anonymousClassDiff : operationBodyMapper.getAnonymousClassDiffs()) {
						//by location, since the anonymous classes of TypeScript object literals with the same code path are equal by name,
						//i.e., the prompt: { start, retry } objects of the elements of args: [...]
						if((anonymousClass1 != null && anonymousClassDiff.getOriginalClass().getLocationInfo().equals(anonymousClass1.getLocationInfo())) ||
								(anonymousClass2 != null && anonymousClassDiff.getNextClass().getLocationInfo().equals(anonymousClass2.getLocationInfo()))) {
							anonymousClassDiffFound = true;
							break;
						}
					}
					if(!anonymousClassDiffFound) {
						replacementAdded = processAnonymous(statement1, statement2, parameterToArgumentMap, replacementInfo,
								invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2,
								replacementAdded, anonymousClassDeclaration1, anonymousClassDeclaration2, textsBeforeAnonymousClasses, i, i, lambdaMappers, operationBodyMapper, true);
					}
				}
			}
			else {
				//the nested data objects are matched through the attributes of the objects containing them, and never by processAnonymous,
				//which adds a diff for data objects only when neither is nested, so their pairs are skipped, i.e., the 5,056 and 5,156 nested
				//object literals of var fbTestFixture = {...} compared pairwise through the texts before them (babel 0abd34f7 test/acorn/tests-flow.js)
				boolean[] nestedDataObject1 = nestedDataObjects(statement1, anonymousClassDeclarations1);
				boolean[] nestedDataObject2 = nestedDataObjects(statement2, anonymousClassDeclarations2);
				for(int i=0; i<anonymousClassDeclarations1.size(); i++) {
					for(int j=0; j<anonymousClassDeclarations2.size(); j++) {
						AnonymousClassDeclarationObject anonymousClassDeclaration1 = anonymousClassDeclarations1.get(i);
						AnonymousClassDeclarationObject anonymousClassDeclaration2 = anonymousClassDeclarations2.get(j);
						if((nestedDataObject1[i] || nestedDataObject2[j]) && dataObject(anonymousClassDeclaration1) && dataObject(anonymousClassDeclaration2)) {
							continue;
						}
						replacementAdded = processAnonymous(statement1, statement2, parameterToArgumentMap, replacementInfo,
								invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2,
								replacementAdded, anonymousClassDeclaration1, anonymousClassDeclaration2, textsBeforeAnonymousClasses, i, j, lambdaMappers, operationBodyMapper, false);
					}
				}
			}
		}
		else if(anonymousClassDeclarations1.size() == 0 && anonymousClassDeclarations2.size() == 1 && container2 != null && parentMapper == null) {
			AnonymousClassDeclarationObject anonymousClassDeclaration2 = anonymousClassDeclarations2.get(0);
			UMLAnonymousClass anonymousClass2 = anonymousClassDeclaration2.getAnonymousClass();
			if(anonymousClass2 != null && anonymousClass2.getOperations().size() == 1) {
				UMLOperation anonymousClass2Operation = anonymousClass2.getOperations().get(0);
				if(anonymousClass2Operation.getBody() != null) {
					List<AbstractStatement> statements = anonymousClass2Operation.getBody().getCompositeStatement().getStatements();
					if(statements.size() == 1) {
						AbstractStatement statement = statements.get(0);
						AbstractCall invocation2 = statement.invocationCoveringEntireFragment();
						if(invocation2 != null) {
							for(String key1 : methodInvocationMap1.keySet()) {
								for(AbstractCall invocation1 : methodInvocationMap1.get(key1)) {
									if(invocation1.identical(invocation2, replacementInfo, parameterToArgumentMap, Collections.emptyList())) {
										Replacement replacement = new MethodInvocationReplacement(invocation1.actualString(),
												invocation2.actualString(), invocation1, invocation2, ReplacementType.METHOD_INVOCATION_WRAPPED_IN_ANONYMOUS_CLASS_DECLARATION);
										replacementInfo.addReplacement(replacement);
										return replacementInfo.getReplacements();
									}
								}
							}
						}
					}
				}
			}
		}
		else if(anonymousClassDeclarations1.size() == 1 && anonymousClassDeclarations2.size() == 0 && container1 != null && parentMapper == null) {
			AnonymousClassDeclarationObject anonymousClassDeclaration1 = anonymousClassDeclarations1.get(0);
			UMLAnonymousClass anonymousClass1 = anonymousClassDeclaration1.getAnonymousClass();
			if(anonymousClass1 != null && anonymousClass1.getOperations().size() == 1) {
				UMLOperation anonymousClass1Operation = anonymousClass1.getOperations().get(0);
				if(anonymousClass1Operation.getBody() != null) {
					List<AbstractCodeFragment> statements = anonymousClass1Operation.getBody().getCompositeStatement().getLeaves();
					for(AbstractCodeFragment statement : statements) {
						AbstractCall invocation1 = statement.invocationCoveringEntireFragment();
						if(invocation1 != null) {
							for(String key2 : methodInvocationMap2.keySet()) {
								for(AbstractCall invocation2 : methodInvocationMap2.get(key2)) {
									if(invocation1.identical(invocation2, replacementInfo, parameterToArgumentMap, Collections.emptyList()) ||
											invocation1.identicalWithInlinedStatements(invocation2, replacementInfo, parameterToArgumentMap, statements)) {
										Replacement replacement = new MethodInvocationReplacement(invocation1.actualString(),
												invocation2.actualString(), invocation1, invocation2, ReplacementType.METHOD_INVOCATION_WRAPPED_IN_ANONYMOUS_CLASS_DECLARATION);
										replacementInfo.addReplacement(replacement);
										return replacementInfo.getReplacements();
									}
								}
							}
						}
					}
				}
			}
		}
		if(!lambdas1.isEmpty() && !lambdas2.isEmpty()) {
			if(lambdas1.size() == lambdas2.size()) {
				for(int i=0; i<lambdas1.size(); i++) {
					LambdaExpressionObject lambda1 = lambdas1.get(i);
					LambdaExpressionObject lambda2 = lambdas2.get(i);
					processLambdas(lambda1, lambda2, replacementInfo, operationBodyMapper, true);
				}
			}
			else {
				int numberOfMappings = operationBodyMapper.getMappings().size();
				if(lambdas1.size() < lambdas2.size()) {
					for(int i=0; i<lambdas1.size(); i++) {
						LambdaExpressionObject lambda1 = lambdas1.get(i);
						List<LambdaExpressionObject> filtered2 = sameLambdas(lambda1, lambdas2);
						if(filtered2.size() == 1) {
							processLambdas(lambda1, filtered2.get(0), replacementInfo, operationBodyMapper, false);
						}
						else if(filtered2.size() > 1 && lambda1.getBody() == null && filtered2.get(0).getString().equals(lambda1.getString())) {
							processLambdas(lambda1, filtered2.get(Math.min(sameTextOccurrence(lambda1, lambdas1), filtered2.size()-1)), replacementInfo, operationBodyMapper, false);
						}
						else {
							for(int j=0; j<lambdas2.size(); j++) {
								LambdaExpressionObject lambda2 = lambdas2.get(j);
								if(lambda1.getSwitchExpressionCase().isPresent() && lambda2.getSwitchExpressionCase().isPresent()) {
									if(operationBodyMapper.containsMapping(lambda1.getSwitchExpressionCase().get(), lambda2.getSwitchExpressionCase().get())) {
										processLambdas(lambda1, lambda2, replacementInfo, operationBodyMapper, false);
									}
								}
								else {
									processLambdas(lambda1, lambda2, replacementInfo, operationBodyMapper, false);
								}
							}
						}
					}
				}
				else {
					for(int j=0; j<lambdas2.size(); j++) {
						LambdaExpressionObject lambda2 = lambdas2.get(j);
						List<LambdaExpressionObject> filtered1 = sameLambdas(lambda2, lambdas1);
						if(filtered1.size() == 1) {
							processLambdas(filtered1.get(0), lambda2, replacementInfo, operationBodyMapper, false);
						}
						else if(filtered1.size() > 1 && lambda2.getBody() == null && filtered1.get(0).getString().equals(lambda2.getString())) {
							processLambdas(filtered1.get(Math.min(sameTextOccurrence(lambda2, lambdas2), filtered1.size()-1)), lambda2, replacementInfo, operationBodyMapper, false);
						}
						else {
							for(int i=0; i<lambdas1.size(); i++) {
								LambdaExpressionObject lambda1 = lambdas1.get(i);
								if(lambda1.getSwitchExpressionCase().isPresent() && lambda2.getSwitchExpressionCase().isPresent()) {
									if(operationBodyMapper.containsMapping(lambda1.getSwitchExpressionCase().get(), lambda2.getSwitchExpressionCase().get())) {
										processLambdas(lambda1, lambda2, replacementInfo, operationBodyMapper, false);
									}
								}
								else {
									processLambdas(lambda1, lambda2, replacementInfo, operationBodyMapper, false);
								}
							}
						}
					}
				}
				List<AbstractCodeMapping> mappings = new ArrayList<>(operationBodyMapper.getMappings());
				Set<AbstractCodeMapping> nonIdentical = new LinkedHashSet<>();
				Set<AbstractCodeMapping> identical = new LinkedHashSet<>();
				for(int i = numberOfMappings; i < mappings.size(); i++) {
					AbstractCodeMapping mapping = mappings.get(i);
					if(mapping.getFragment1() instanceof AbstractExpression && mapping.getFragment2() instanceof AbstractExpression) {
						if(mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
							identical.add(mapping);
						}
						else {
							nonIdentical.add(mapping);
						}
					}
				}
				if(identical.size() == 1 && nonIdentical.size() > 0) {
					operationBodyMapper.removeAllMappings(nonIdentical);
				}
				else if((identical.size() == lambdas1.size() || identical.size() == lambdas2.size()) && nonIdentical.size() > 0) {
					operationBodyMapper.removeAllMappings(nonIdentical);
				}
			}
		}
		if(anonymousClassDeclarations1.size() >= 1 && container1 != null && lambdas2.size() >= 1 &&
				lambdas1.size() != lambdas2.size() &&
				!lambdas1.stream().map(l -> l.toString()).collect(Collectors.toList()).containsAll(lambdas2.stream().map(l -> l.toString()).collect(Collectors.toList()))) {
			for(int i=0; i<anonymousClassDeclarations1.size(); i++) {
				AnonymousClassDeclarationObject anonymousClassDeclaration1 = anonymousClassDeclarations1.get(i);
				UMLAnonymousClass anonymousClass1 = anonymousClassDeclaration1.getAnonymousClass();
				if(matchedAnonymousClass(anonymousClass1, operationBodyMapper, true)) {
					continue;
				}
				for(UMLOperation anonymousClass1Operation : anonymousClass1.getOperations()) {
					for(int j=0; j<lambdas2.size(); j++) {
						LambdaExpressionObject lambda2 = lambdas2.get(j);
						if(wrapsAnonymousClassDeclaration(lambda2)) {
							continue;
						}
						UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(anonymousClass1Operation, lambda2, operationBodyMapper);
						int mappings = mapper.mappingsWithoutBlocks();
						if(mappings > 0) {
							int nonMappedElementsT1 = mapper.nonMappedElementsT1();
							int nonMappedElementsT2 = mapper.nonMappedElementsT2();
							if((mappings > nonMappedElementsT1 && mappings > nonMappedElementsT2) ||
									nonMappedElementsT1 == 0 || nonMappedElementsT2 == 0) {
								operationBodyMapper.addAllMappings(mapper.getMappings());
								operationBodyMapper.getNonMappedInnerNodesT1().addAll(mapper.getNonMappedInnerNodesT1());
								operationBodyMapper.getNonMappedInnerNodesT2().addAll(mapper.getNonMappedInnerNodesT2());
								operationBodyMapper.getNonMappedLeavesT1().addAll(mapper.getNonMappedLeavesT1());
								operationBodyMapper.getNonMappedLeavesT2().addAll(mapper.getNonMappedLeavesT2());
								if(operationBodyMapper.getContainer1() != null && operationBodyMapper.getContainer2() != null) {
									ReplaceAnonymousWithLambdaRefactoring ref = new ReplaceAnonymousWithLambdaRefactoring(anonymousClass1, anonymousClass1Operation, lambda2, statement1, statement2, container1, container2, mapper);
									operationBodyMapper.getRefactoringsAfterPostProcessing().add(ref);
									operationBodyMapper.getRefactoringsAfterPostProcessing().addAll(mapper.getRefactorings());
								}
								Replacement replacement = new Replacement(anonymousClassDeclaration1.toString(), lambda2.toString(), ReplacementType.ANONYMOUS_CLASS_DECLARATION_REPLACED_WITH_LAMBDA);
								replacementInfo.addReplacement(replacement);
								replacementAdded = true;
								replacementInfo.addLambdaMapper(mapper);
							}
						}
					}
				}
			}
		}
		//the mirror of the anonymous class declaration replaced with a lambda, i.e., a lambda passed as argument replaced with an object literal holding the lambda as method,
		//this.cache.performTransaction((cache) => {...}) -> this.cache.batch({ update: (cache) => {...}, ... }) (apollo-client c3fceda8)
		if(anonymousClassDeclarations2.size() >= 1 && container2 != null && lambdas1.size() >= 1 &&
				lambdas1.size() != lambdas2.size() &&
				!lambdas2.stream().map(l -> l.toString()).collect(Collectors.toList()).containsAll(lambdas1.stream().map(l -> l.toString()).collect(Collectors.toList()))) {
			for(int i=0; i<anonymousClassDeclarations2.size(); i++) {
				AnonymousClassDeclarationObject anonymousClassDeclaration2 = anonymousClassDeclarations2.get(i);
				UMLAnonymousClass anonymousClass2 = anonymousClassDeclaration2.getAnonymousClass();
				if(matchedAnonymousClass(anonymousClass2, operationBodyMapper, false)) {
					continue;
				}
				for(UMLOperation anonymousClass2Operation : anonymousClass2.getOperations()) {
					for(int j=0; j<lambdas1.size(); j++) {
						LambdaExpressionObject lambda1 = lambdas1.get(j);
						if(wrapsAnonymousClassDeclaration(lambda1) || withinAnonymousClassDeclaration(lambda1, anonymousClassDeclarations1)) {
							continue;
						}
						UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(lambda1, anonymousClass2Operation, operationBodyMapper);
						int mappings = mapper.mappingsWithoutBlocks();
						if(mappings > 0) {
							int nonMappedElementsT1 = mapper.nonMappedElementsT1();
							int nonMappedElementsT2 = mapper.nonMappedElementsT2();
							if((mappings > nonMappedElementsT1 && mappings > nonMappedElementsT2) ||
									nonMappedElementsT1 == 0 || nonMappedElementsT2 == 0) {
								operationBodyMapper.addAllMappings(mapper.getMappings());
								operationBodyMapper.getNonMappedInnerNodesT1().addAll(mapper.getNonMappedInnerNodesT1());
								operationBodyMapper.getNonMappedInnerNodesT2().addAll(mapper.getNonMappedInnerNodesT2());
								operationBodyMapper.getNonMappedLeavesT1().addAll(mapper.getNonMappedLeavesT1());
								operationBodyMapper.getNonMappedLeavesT2().addAll(mapper.getNonMappedLeavesT2());
								if(operationBodyMapper.getContainer1() != null && operationBodyMapper.getContainer2() != null) {
									operationBodyMapper.getRefactoringsAfterPostProcessing().addAll(mapper.getRefactorings());
								}
								Replacement replacement = new Replacement(lambda1.toString(), anonymousClassDeclaration2.toString(), ReplacementType.LAMBDA_REPLACED_WITH_ANONYMOUS_CLASS_DECLARATION);
								replacementInfo.addReplacement(replacement);
								replacementAdded = true;
								replacementInfo.addLambdaMapper(mapper);
							}
						}
					}
				}
			}
		}
		if(replacementAdded) {
			return replacementInfo.getReplacements();
		}
		if(lambdaMappers.size() > 0 && lambdaMappers.size() == lambdas1.size() && lambdaMappers.size() == lambdas2.size()) {
			return replacementInfo.getReplacements();
		}
		else if(lambdaMappers.size() > 0 && lambdaMappers.size() == lambdas1.size()-1 && lambdaMappers.size() == lambdas2.size()-1) {
			return replacementInfo.getReplacements();
		}
		else if(lambdaMappers.size() > 0) {
			for(AbstractCodeMapping mapping : lambdaMappers.get(0).getMappings()) {
				if(mapping.getLambdaMappers().size() == lambdas1.size()-1 && mapping.getLambdaMappers().size() == lambdas2.size()-1) {
					return replacementInfo.getReplacements();
				}
			}
		}
		if(lambdaMappers.size() > 0 && lambdas1.size() != lambdas2.size() && (lambdaMappers.size() == lambdas1.size() || lambdaMappers.size() == lambdas2.size())) {
			if(lambdas1.size() > lambdaMappers.size() && statement1.getTypes().size() > 0) {
				int followedByAs = 0;
				for(LambdaExpressionObject lambda1 : lambdas1) {
					if(statement1.getString().contains(lambda1.getString() + " as " + statement1.getTypes().get(statement1.getTypes().size()-1))) {
						followedByAs++;
					}
				}
				if(lambdas1.size() == lambdaMappers.size() + followedByAs) {
					return replacementInfo.getReplacements();
				}
			}
		}
		return null;
	}

	//lambdas without a block body, i.e., method references and expression lambdas, all have the same body hash code,
	//so those with the same text are preferred, i.e., PlanNamedTypes::writeAggregateExec is paired with the identical reference
	//and not with every other method reference of the statement
	private static List<LambdaExpressionObject> sameLambdas(LambdaExpressionObject lambda, List<LambdaExpressionObject> others) {
		if(lambda.getBody() == null) {
			List<LambdaExpressionObject> sameText = others.stream().filter(l -> l.getBody() == null && l.getString().equals(lambda.getString())).collect(Collectors.toList());
			if(sameText.size() > 0) {
				return sameText;
			}
		}
		return others.stream().filter(l -> l.getBodyHashCode() == lambda.getBodyHashCode()).collect(Collectors.toList());
	}

	//the position of the lambda among the lambdas of its statement with the same text, so that repeated identical method references are paired in order
	private static int sameTextOccurrence(LambdaExpressionObject lambda, List<LambdaExpressionObject> lambdas) {
		int occurrence = 0;
		for(LambdaExpressionObject other : lambdas) {
			if(other == lambda) {
				break;
			}
			if(other.getBody() == null && other.getString().equals(lambda.getString())) {
				occurrence++;
			}
		}
		return occurrence;
	}

	protected static void processLambdas(LambdaExpressionObject lambda1, LambdaExpressionObject lambda2,
			ReplacementInfo replacementInfo, UMLOperationBodyMapper operationBodyMapper, boolean sameNumberOfLambdas) throws RefactoringMinerTimedOutException {
		if(operationBodyMapper.withinMatchedAnonymousClasses(lambda1, lambda2)) {
			return;
		}
		boolean methodReference1 = lambda1.getLocationInfo().getCodeElementType().equals(CodeElementType.METHOD_REFERENCE);
		boolean methodReference2 = lambda2.getLocationInfo().getCodeElementType().equals(CodeElementType.METHOD_REFERENCE);
		UMLAbstractClassDiff classDiff = operationBodyMapper.getClassDiff();
		boolean alreadyMatched = false;
		if(!sameNumberOfLambdas) {
			for(UMLOperationBodyMapper previousLambdaMapper : replacementInfo.getLambdaMappers()) {
				for(AbstractCodeMapping mapping : previousLambdaMapper.getMappings()) {
					if(mapping.getFragment1().getLocationInfo().subsumes(lambda1.getLocationInfo())) {
						alreadyMatched = true;
						break;
					}
				}
				if(alreadyMatched)
					break;
			}
		}
		if(alreadyMatched) {
			return;
		}
		UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(lambda1, lambda2, operationBodyMapper);
		int mappings = mapper.mappingsWithoutBlocks();
		if(mappings > 0) {
			int nonMappedElementsT1 = mapper.nonMappedElementsT1();
			int nonMappedElementsT2 = mapper.nonMappedElementsT2();
			List<AbstractCall> invocations1 = streamAPICalls(mapper.getNonMappedLeavesT1());
			List<AbstractCall> invocations2 = streamAPICalls(mapper.getNonMappedLeavesT2());
			if(invocations1.size() > 0 && invocations2.size() == 0) {
				nonMappedElementsT2 = nonMappedElementsT2 - ignoredNonMappedElements(invocations1, mapper.getNonMappedLeavesT2(), mapper.getNonMappedInnerNodesT2());
			}
			else if(invocations1.size() == 0 && invocations2.size() > 0) {
				nonMappedElementsT1 = nonMappedElementsT1 - ignoredNonMappedElements(invocations2, mapper.getNonMappedLeavesT1(), mapper.getNonMappedInnerNodesT1());
			}
			for(CompositeStatementObject comp1 : mapper.getNonMappedInnerNodesT1()) {
				if(comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) || nestedInLeaf(comp1, mapper.getNonMappedLeavesT1())) {
					nonMappedElementsT1--;
				}
			}
			for(CompositeStatementObject comp2 : mapper.getNonMappedInnerNodesT2()) {
				if(comp2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) || nestedInLeaf(comp2, mapper.getNonMappedLeavesT2())) {
					nonMappedElementsT2--;
				}
			}
			AbstractCodeFragment parentStatement1 = null;
			if(operationBodyMapper.getContainer1().getBody() != null) {
				for(AbstractCodeFragment leaf1 : operationBodyMapper.getContainer1().getBody().getCompositeStatement().getLeaves()) {
					if(leaf1.getLocationInfo().subsumes(lambda1.getLocationInfo())) {
						parentStatement1 = leaf1;
						break;
					}
				}
			}
			AbstractCodeFragment parentStatement2 = null;
			if(operationBodyMapper.getContainer2().getBody() != null) {
				for(AbstractCodeFragment leaf2 : operationBodyMapper.getContainer2().getBody().getCompositeStatement().getLeaves()) {
					if(leaf2.getLocationInfo().subsumes(lambda2.getLocationInfo())) {
						parentStatement2 = leaf2;
						break;
					}
				}
			}
			UMLComment previousComment1 = null;
			if(parentStatement1 != null) {
				for(UMLComment comment : operationBodyMapper.getContainer1().getComments()) {
					if(parentStatement1.getLocationInfo().nextLine(comment.getLocationInfo())) {
						previousComment1 = comment;
						break;
					}
				}
			}
			UMLComment previousComment2 = null;
			if(parentStatement2 != null) {
				for(UMLComment comment : operationBodyMapper.getContainer2().getComments()) {
					if(parentStatement2.getLocationInfo().nextLine(comment.getLocationInfo())) {
						previousComment2 = comment;
						break;
					}
				}
			}
			boolean identicalPreviousComment = previousComment1 != null && previousComment2 != null && previousComment1.getText().equals(previousComment2.getText());
			//callbacks with different parameters, whose only mappings are returns of entirely different expressions, share nothing but their shape,
			//i.e., (connectionInfo) => { return (<Sidebar ... />); } and (connection) => { return (connection.status === 'connected' || ...); } (compass 00209272),
			//unlike function MockPluginWithContext(props: T) { return (...); } whose returned element is wrapped in another element (compass 63036d30)
			boolean sameParameters = !lambda1.getParameterNameList().isEmpty() && lambda1.getParameterNameList().equals(lambda2.getParameterNameList());
			boolean onlyReplacedReturns = !sameParameters && onlyReturnsOfReplacedExpressions(mapper);
			if((!onlyReplacedReturns && ((mappings >= nonMappedElementsT1 && mappings >= nonMappedElementsT2) ||
					(nonMappedElementsT1 == 0 && !methodReference1) || (nonMappedElementsT2 == 0 && !methodReference2))) || identicalPreviousComment ||
					(classDiff != null && (classDiff.isPartOfMethodExtracted(lambda1, lambda2) || classDiff.isPartOfMethodInlined(lambda1, lambda2) || isPartOfLambdaMovedToParentMapper(mapper)))) {
				operationBodyMapper.addAllMappings(mapper.getMappings());
				operationBodyMapper.getNonMappedInnerNodesT1().addAll(mapper.getNonMappedInnerNodesT1());
				operationBodyMapper.getNonMappedInnerNodesT2().addAll(mapper.getNonMappedInnerNodesT2());
				operationBodyMapper.getNonMappedLeavesT1().addAll(mapper.getNonMappedLeavesT1());
				operationBodyMapper.getNonMappedLeavesT2().addAll(mapper.getNonMappedLeavesT2());
				if(operationBodyMapper.getContainer1() != null && operationBodyMapper.getContainer2() != null) {
					operationBodyMapper.getRefactoringsAfterPostProcessing().addAll(mapper.getRefactorings());
				}
				replacementInfo.addLambdaMapper(mapper);
			}
		}
		//the entire body of the lambda was extracted into a function the other lambda calls, so the bodies have no mappings,
		//i.e., function(label) { var labelMoment = me.parseTime(label); ... } -> function(label) { appendLabel(scaleLabelMoments, label); }
		else if(classDiff != null && !methodReference1 && !methodReference2 && !lambda1.hasEmptyBody() && onlyCalls(lambda2) && classDiff.isPartOfMethodExtracted(lambda1, lambda2)) {
			operationBodyMapper.getNonMappedInnerNodesT1().addAll(mapper.getNonMappedInnerNodesT1());
			operationBodyMapper.getNonMappedInnerNodesT2().addAll(mapper.getNonMappedInnerNodesT2());
			operationBodyMapper.getNonMappedLeavesT1().addAll(mapper.getNonMappedLeavesT1());
			operationBodyMapper.getNonMappedLeavesT2().addAll(mapper.getNonMappedLeavesT2());
			replacementInfo.addLambdaMapper(mapper);
		}
		if(replacementInfo.getLambdaMappers().stream().noneMatch(lambdaMapper -> lambdaMapper == mapper)) {
			operationBodyMapper.removeAnonymousClassDiffs(mapper);
		}
		if(mappings == 0 && lambda1.hasEmptyBody() && lambda2.hasEmptyBody()) {
			if(mapper.getOperationSignatureDiff().isPresent()) {
				operationBodyMapper.getRefactoringsAfterPostProcessing().addAll(mapper.getOperationSignatureDiff().get().getRefactorings());
			}
		}
	}

	//the mappings of the statements, apart from the blocks, are returns whose entire expression is replaced, i.e., return hookResult; -> return !!wrapperState.connectionsStore...;
	private static boolean onlyReturnsOfReplacedExpressions(UMLOperationBodyMapper mapper) {
		int returns = 0;
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			String fragment1 = mapping.getFragment1().getString();
			if(fragment1.equals(mapper.LANG1.OPEN_BLOCK)) {
				continue;
			}
			if(!UMLOperationBodyMapper.returnOfReplacedExpression(mapping, mapper.LANG1, mapper.LANG2)) {
				return false;
			}
			returns++;
		}
		return returns > 0;
	}

	//the body of the lambda consists only of call statements, i.e., function(label) { appendLabel(scaleLabelMoments, label); }
	private static boolean onlyCalls(LambdaExpressionObject lambda) {
		if(lambda.getBody() == null) {
			return false;
		}
		CompositeStatementObject composite = lambda.getBody().getCompositeStatement();
		List<AbstractCodeFragment> leaves = composite.getLeaves();
		if(leaves.isEmpty() || composite.getInnerNodes().size() > 1) {
			return false;
		}
		for(AbstractCodeFragment leaf : leaves) {
			AbstractCall call = leaf.invocationCoveringEntireFragment();
			if(call == null || !call.getCoverage().equals(StatementCoverageType.ONLY_CALL)) {
				return false;
			}
		}
		return true;
	}

	//a composite nested in a statement is part of that statement, i.e., the when of val shallowSize = when (...) { ... } and its entries
	private static boolean nestedInLeaf(CompositeStatementObject composite, List<AbstractCodeFragment> leaves) {
		for(AbstractCodeFragment leaf : leaves) {
			if(leaf.getLocationInfo().subsumes(composite.getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private static AbstractCodeFragment findDeclarationWithInitializer(List<? extends AbstractCodeFragment> statements, String variableName, String initializer) {
		for(AbstractCodeFragment statement : statements) {
			List<VariableDeclaration> declarations = statement.getVariableDeclarations();
			if(declarations.size() == 1 && declarations.get(0).getVariableName().equals(variableName) &&
					declarations.get(0).getInitializer() != null && declarations.get(0).getInitializer().getString().equals(initializer)) {
				return statement;
			}
		}
		return null;
	}

	private static boolean isPartOfLambdaMovedToParentMapper(UMLOperationBodyMapper lambdaMapper) {
		UMLOperationBodyMapper parentMapper = lambdaMapper.getParentMapper();
		if(parentMapper.getContainer2().getBody() != null) {
			List<AbstractCodeFragment> leaves2 = parentMapper.getContainer2().getBody().getCompositeStatement().getLeaves();
			Set<AbstractCodeFragment> matched = new LinkedHashSet<>();
			for(AbstractCodeFragment fragment1 : lambdaMapper.getNonMappedLeavesT1()) {
				for(AbstractCodeFragment fragment2 : leaves2) {
					if(!parentMapper.alreadyMatched2(fragment2)) {
						if(fragment1.getString().equals(fragment2.getString())) {
							matched.add(fragment1);
							break;
						}
					}
				}
			}
			return matched.size() > 0;
		}
		return false;
	}

	protected static boolean isStreamOperation(AbstractCall call, StreamOperation operation) {
		return call.getLANG().isStreamOperation(call.getName(), operation);
	}

	protected static boolean isStreamAPICall(AbstractCall call) {
		return call.getLANG().isStreamAPIName(call.getName());
	}

	protected static List<AbstractCall> streamAPICalls(AbstractCodeFragment leaf) {
		List<AbstractCodeFragment> list = new ArrayList<>();
		list.add(leaf);
		return streamAPICalls(list);
	}

	private static List<AbstractCall> streamAPICalls(List<AbstractCodeFragment> leaves) {
		List<AbstractCall> streamAPICalls = new ArrayList<AbstractCall>();
		for(AbstractCodeFragment statement : leaves) {
			Constants LANG = PathFileUtils.getLang(statement.getLocationInfo().getFilePath());
			AbstractCall invocation = statement.invocationCoveringEntireFragment();
			if(invocation == null) {
				invocation = statement.assignmentInvocationCoveringEntireStatement();
			}
			if(invocation != null && (invocation.actualString().contains(LANG.LAMBDA_ARROW) ||
					invocation.actualString().contains(" ->\n") ||
					invocation.actualString().contains(LANG.METHOD_REFERENCE) ||
					(LANG.lambdaWithoutArrow() && statement.getLambdas().size() > 0))) {
				for(AbstractCall inv : statement.getMethodInvocations()) {
					if(isStreamAPICall(inv)) {
						streamAPICalls.add(inv);
					}
				}
				/*for(LambdaExpressionObject lambda : statement.getLambdas()) {
					if(lambda.getExpression() != null) {
						for(AbstractCall inv : lambda.getExpression().getAllOperationInvocations()) {
							if(isStreamAPICall(inv)) {
								streamAPICalls.add(inv);
							}
						}
					}
				}*/
			}
		}
		return streamAPICalls;
	}

	private static int ignoredNonMappedElements(List<AbstractCall> invocations, List<AbstractCodeFragment> nonMappedLeaves, List<CompositeStatementObject> nonMappedInnerNodes) {
		int counter = 0;
		for(AbstractCall inv : invocations) {
			if(isStreamOperation(inv, StreamOperation.FOR_EACH)) {
				for(CompositeStatementObject comp : nonMappedInnerNodes) {
					if(comp.getLocationInfo().getCodeElementType().equals(CodeElementType.WHILE_STATEMENT) ||
							comp.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) ||
							comp.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) ||
							comp.getLocationInfo().getCodeElementType().equals(CodeElementType.DO_STATEMENT)) {
						counter++;
					}
				}
				for(AbstractCodeFragment statement : nonMappedLeaves) {
					for(AbstractCall statementInvocation : statement.getMethodInvocations()) {
						if(isStreamOperation(statementInvocation, StreamOperation.ITERATOR) || isStreamOperation(statementInvocation, StreamOperation.NEXT)) {
							counter++;
						}
					}
					for(VariableDeclaration declaration : statement.getVariableDeclarations()) {
						if(declaration.getInitializer() != null) {
							for(LeafExpression numberLiteral : declaration.getInitializer().getNumberLiterals()) {
								if(numberLiteral.getString().equals(declaration.getInitializer().getExpression())) {
									counter++;
									break;
								}
							}
						}
					}
				}
			}
			else if(isStreamOperation(inv, StreamOperation.FILTER)) {
				for(CompositeStatementObject comp : nonMappedInnerNodes) {
					if(comp.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
						counter++;
					}
				}
			}
		}
		return counter;
	}

	//the code path of the anonymous class within its container, i.e., the variable, key and call names between them:
	//"" for return {...} and "encoder" for the dictionary of the key "encoder" in default_hparams(), create.eventTitleText in styles = StyleSheet.create({ eventTitleText: {...} })
	private static String nameInContainer(UMLAnonymousClass anonymousClass, VariableDeclarationContainer container) {
		while(container instanceof LambdaExpressionObject lambda && lambda.getOwner() != null) {
			container = lambda.getOwner();
		}
		String codePath = anonymousClass.getCodePath();
		String name = container.getName();
		if(name == null || name.isEmpty()) {
			return codePath;
		}
		if(codePath.equals(name)) {
			return "";
		}
		int index = codePath.lastIndexOf(name + ".");
		if(index == 0 || (index > 0 && codePath.charAt(index - 1) == '.')) {
			return codePath.substring(index + name.length() + 1);
		}
		return codePath;
	}

	static boolean nestedInAnotherAnonymousClass(AbstractCodeFragment statement, AnonymousClassDeclarationObject anonymousClassDeclaration) {
		for(AnonymousClassDeclarationObject other : statement.getAnonymousClassDeclarations()) {
			if(other != anonymousClassDeclaration && other.getLocationInfo().subsumes(anonymousClassDeclaration.getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private static boolean processAnonymous(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			Map<String, String> parameterToArgumentMap, ReplacementInfo replacementInfo,
			AbstractCall invocationCoveringTheEntireStatement1, AbstractCall invocationCoveringTheEntireStatement2,
			boolean replacementAdded, AnonymousClassDeclarationObject anonymousClassDeclaration1,
			AnonymousClassDeclarationObject anonymousClassDeclaration2, TextsBeforeAnonymousClasses textsBeforeAnonymousClasses, int index1, int index2,
			List<UMLOperationBodyMapper> lambdaMappers, UMLOperationBodyMapper operationBodyMapper, boolean pairedByPosition) throws RefactoringMinerTimedOutException {
		Constants LANG1 = operationBodyMapper.LANG1;
		Constants LANG2 = operationBodyMapper.LANG2;
		VariableDeclarationContainer container1 = operationBodyMapper.getContainer1();
		VariableDeclarationContainer container2 = operationBodyMapper.getContainer2();
		boolean varArgsParameter = container1.hasVarargsParameter() || container2.hasVarargsParameter();
		UMLAbstractClassDiff classDiff = operationBodyMapper.getClassDiff();
		UMLModelDiff modelDiff = operationBodyMapper.getModelDiff();
		UMLOperationBodyMapper parentMapper = operationBodyMapper.getParentMapper();
		if(operationBodyMapper.anonymousClassMatchedByParentMapper(anonymousClassDeclaration1, anonymousClassDeclaration2)) {
			return replacementAdded;
		}
		if(operationBodyMapper.skipsDataObjectDiffs()) {
			UMLAnonymousClass anonymousClass1 = anonymousClassDeclaration1.getAnonymousClass();
			UMLAnonymousClass anonymousClass2 = anonymousClassDeclaration2.getAnonymousClass();
			if(dataObjects(anonymousClass1, anonymousClass2)) {
				//the data objects of tests are not diffed but matched within their statements, so the objects matched through their names
				//are replaced without comparing the statements around them, i.e., each of the expected calls { name: 'lineTo', args: [...] }
				if(matchedThroughNames(statement1, statement2, anonymousClassDeclaration1, anonymousClassDeclaration2, anonymousClass1, anonymousClass2, container1, container2) &&
						!anonymousClassDeclaration1.toString().replaceAll("\\s+", "").equals(anonymousClassDeclaration2.toString().replaceAll("\\s+", ""))) {
					Replacement replacement = new Replacement(anonymousClassDeclaration1.toString(), anonymousClassDeclaration2.toString(), ReplacementType.ANONYMOUS_CLASS_DECLARATION);
					replacementInfo.addReplacement(replacement);
					replacementAdded = true;
				}
				return replacementAdded;
			}
		}
		//the texts before the declarations are created only when compared by content
		if(replacementInfo.getRawDistance() == 0 || textsBeforeAnonymousClasses.equalTexts(index1, index2) || anonymousClassDeclaration1.toString().equals(anonymousClassDeclaration2.toString()) ||
				identicalOperationBodies(anonymousClassDeclaration1.getAnonymousClass(), anonymousClassDeclaration2.getAnonymousClass()) ||
				(textsBeforeAnonymousClasses.replacedCodeInText1(index1, replacementInfo.getReplacements(), LANG1, LANG2) &&
				identicalAfterVariableAndTypeReplacements(textsBeforeAnonymousClasses.text1(index1), textsBeforeAnonymousClasses.text2(index2), replacementInfo.getReplacements(), LANG1, LANG2)) ||
				(variableDeclaredOnlyInStatement2(statement1, statement2) &&
				extractedToVariable(textsBeforeAnonymousClasses.text1(index1), textsBeforeAnonymousClasses.text2(index2), statement1, statement2, replacementInfo)) ||
				(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
				(onlyDifferentInvoker(textsBeforeAnonymousClasses.text1(index1), textsBeforeAnonymousClasses.text2(index2), invocationCoveringTheEntireStatement1, invocationCoveringTheEntireStatement2) ||
				invocationCoveringTheEntireStatement1.identical(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, lambdaMappers) ||
				invocationCoveringTheEntireStatement1.identicalWithOnlyChangesInAnonymousClassArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap) ||
				invocationCoveringTheEntireStatement1.identicalWithMergedArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, varArgsParameter) ||
				invocationCoveringTheEntireStatement1.identicalWithDifferentNumberOfArguments(invocationCoveringTheEntireStatement2, replacementInfo, parameterToArgumentMap, varArgsParameter) ||
				invocationCoveringTheEntireStatement1.makeReplacementForReturnedArgument(replacementInfo.getArgumentizedString2()) != null ||
				(invocationCoveringTheEntireStatement1 instanceof ObjectCreation && invocationCoveringTheEntireStatement2 instanceof ObjectCreation && invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2))))) {
			UMLAnonymousClass anonymousClass1 = anonymousClassDeclaration1.getAnonymousClass();
			UMLAnonymousClass anonymousClass2 = anonymousClassDeclaration2.getAnonymousClass();
			UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(anonymousClass1, anonymousClass2, classDiff, modelDiff);
			anonymousClassDiff.process();
			List<UMLOperationBodyMapper> matchedOperationMappers = anonymousClassDiff.getOperationBodyMapperList();
			if(matchedOperationMappers.size() > 0) {
				for(UMLOperationBodyMapper mapper : matchedOperationMappers) {
					operationBodyMapper.addAllMappings(mapper.getMappings());
					operationBodyMapper.getNonMappedInnerNodesT1().addAll(mapper.getNonMappedInnerNodesT1());
					operationBodyMapper.getNonMappedInnerNodesT2().addAll(mapper.getNonMappedInnerNodesT2());
					operationBodyMapper.getNonMappedLeavesT1().addAll(mapper.getNonMappedLeavesT1());
					operationBodyMapper.getNonMappedLeavesT2().addAll(mapper.getNonMappedLeavesT2());
				}
				List<Refactoring> anonymousClassDiffRefactorings = anonymousClassDiff.getRefactorings();
				for(Refactoring r : anonymousClassDiffRefactorings) {
					if(r instanceof ExtractOperationRefactoring) {
						UMLOperationBodyMapper childMapper = ((ExtractOperationRefactoring)r).getBodyMapper();
						operationBodyMapper.addAllMappings(childMapper.getMappings());
					}
				}
				operationBodyMapper.getRefactoringsAfterPostProcessing().addAll(anonymousClassDiffRefactorings);
				operationBodyMapper.addAnonymousClassDiff(anonymousClassDiff);
				if(parentMapper != null && statement1 instanceof AbstractExpression && statement2 instanceof AbstractExpression) {
					parentMapper.addAnonymousClassDiff(anonymousClassDiff);
				}
				if(classDiff != null) {
					classDiff.anonymousClassesMatched(anonymousClass1, anonymousClass2);
				}
				if(!anonymousClassDeclaration1.toString().equals(anonymousClassDeclaration2.toString())) {
					Replacement replacement = new Replacement(anonymousClassDeclaration1.toString(), anonymousClassDeclaration2.toString(), ReplacementType.ANONYMOUS_CLASS_DECLARATION);
					replacementInfo.addReplacement(replacement);
				}
				replacementAdded = true;
			}
			else if(matchedThroughNames(statement1, statement2, anonymousClassDeclaration1, anonymousClassDeclaration2, anonymousClass1, anonymousClass2, container1, container2)) {
				//anonymous classes without operations, i.e., Python dictionaries, with the same variable, key and call names are diffs only if the statement pair is mapped
				addPendingAnonymousClassDiff(statement1, statement2, anonymousClassDiff, operationBodyMapper, parentMapper);
				//identical anonymous classes, apart from their indentation, do not need a replacement to match the statements
				if(!anonymousClassDeclaration1.toString().replaceAll("\\s+", "").equals(anonymousClassDeclaration2.toString().replaceAll("\\s+", ""))) {
					Replacement replacement = new Replacement(anonymousClassDeclaration1.toString(), anonymousClassDeclaration2.toString(), ReplacementType.ANONYMOUS_CLASS_DECLARATION);
					replacementInfo.addReplacement(replacement);
					replacementAdded = true;
				}
			}
		}
		else if(pairedByPosition) {
			//the statement differs in other anonymous classes, i.e., the objects of args: [{...}, {...}], so the anonymous classes without operations
			//with the same names at the same position are diffs, if the statement pair is mapped without them
			UMLAnonymousClass anonymousClass1 = anonymousClassDeclaration1.getAnonymousClass();
			UMLAnonymousClass anonymousClass2 = anonymousClassDeclaration2.getAnonymousClass();
			if(!operationBodyMapper.skipsDataObjectDiffs() &&
					matchedThroughNames(statement1, statement2, anonymousClassDeclaration1, anonymousClassDeclaration2, anonymousClass1, anonymousClass2, container1, container2)) {
				UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(anonymousClass1, anonymousClass2, classDiff, modelDiff);
				anonymousClassDiff.process();
				addPendingAnonymousClassDiff(statement1, statement2, anonymousClassDiff, operationBodyMapper, parentMapper);
			}
		}
		return replacementAdded;
	}

	//the operations have the same bodies in the same order regardless of their names, i.e., new Registrar() { void register(Ctx wac) {...} } ->
	//new Initializer<Ctx>() { void initialize(Ctx wac) {...} }, bodies without calls, i.e., return null; are common in unrelated anonymous classes (issue #1286)
	private static boolean identicalOperationBodies(UMLAnonymousClass anonymousClass1, UMLAnonymousClass anonymousClass2) {
		if(anonymousClass1 == null || anonymousClass2 == null || anonymousClass1.getOperations().isEmpty() ||
				anonymousClass1.getOperations().size() != anonymousClass2.getOperations().size()) {
			return false;
		}
		for(int i=0; i<anonymousClass1.getOperations().size(); i++) {
			OperationBody body1 = anonymousClass1.getOperations().get(i).getBody();
			OperationBody body2 = anonymousClass2.getOperations().get(i).getBody();
			if(body1 == null || body2 == null || (body1.getAllOperationInvocations().isEmpty() && body1.getAllCreations().isEmpty()) ||
					!body1.stringRepresentation().equals(body2.stringRepresentation())) {
				return false;
			}
		}
		return true;
	}

	//the data objects without initializers nested in other anonymous classes of the statement, or in its JSX elements, whose diff pairs the objects of
	//the corresponding attributes, i.e., the repeated <Text style={[styles.title, { color: colors.text }]}> (SOEN390-Mini-Cap-Project 017d0e72)
	private static boolean[] nestedDataObjects(AbstractCodeFragment statement, List<AnonymousClassDeclarationObject> anonymousClassDeclarations) {
		boolean[] nestedDataObjects = new boolean[anonymousClassDeclarations.size()];
		for(int i=0; i<anonymousClassDeclarations.size(); i++) {
			AnonymousClassDeclarationObject anonymousClassDeclaration = anonymousClassDeclarations.get(i);
			nestedDataObjects[i] = dataObject(anonymousClassDeclaration) && (nestedInAnotherAnonymousClass(statement, anonymousClassDeclaration) ||
					statement.getJsxElements().stream().anyMatch(element -> element.getLocationInfo().subsumes(anonymousClassDeclaration.getLocationInfo())));
		}
		return nestedDataObjects;
	}

	//without operations and initializers, the diff of the anonymous classes has no operation mappers
	private static boolean dataObject(AnonymousClassDeclarationObject anonymousClassDeclaration) {
		UMLAnonymousClass anonymousClass = anonymousClassDeclaration.getAnonymousClass();
		return anonymousClass != null && anonymousClass.getOperations().isEmpty() && anonymousClass.getInitializers().isEmpty();
	}

	//objects without operations, i.e., TypeScript object literals and Python dictionaries holding data
	private static boolean dataObjects(UMLAnonymousClass anonymousClass1, UMLAnonymousClass anonymousClass2) {
		return anonymousClass1 != null && anonymousClass2 != null && anonymousClass1.getOperations().isEmpty() && anonymousClass2.getOperations().isEmpty();
	}

	private static boolean matchedThroughNames(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			AnonymousClassDeclarationObject anonymousClassDeclaration1, AnonymousClassDeclarationObject anonymousClassDeclaration2,
			UMLAnonymousClass anonymousClass1, UMLAnonymousClass anonymousClass2, VariableDeclarationContainer container1, VariableDeclarationContainer container2) {
		return anonymousClass1 != null && anonymousClass2 != null &&
				anonymousClass1.getOperations().isEmpty() && anonymousClass2.getOperations().isEmpty() &&
				//the nested anonymous classes are matched through the attributes of the anonymous classes containing them
				!nestedInAnotherAnonymousClass(statement1, anonymousClassDeclaration1) && !nestedInAnotherAnonymousClass(statement2, anonymousClassDeclaration2) &&
				nameInContainer(anonymousClass1, container1).equals(nameInContainer(anonymousClass2, container2));
	}

	private static void addPendingAnonymousClassDiff(AbstractCodeFragment statement1, AbstractCodeFragment statement2, UMLAnonymousClassDiff anonymousClassDiff,
			UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper parentMapper) {
		operationBodyMapper.addPendingAnonymousClassDiff(anonymousClassDiff, statement1, statement2);
		if(parentMapper != null && statement1 instanceof AbstractExpression && statement2 instanceof AbstractExpression) {
			parentMapper.addPendingAnonymousClassDiff(anonymousClassDiff, statement1, statement2);
		}
	}

	private static final Pattern LOOP_CONDITION_TOKEN = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*|\\d+|\\S");
	private static final Pattern LOOP_CONDITION_OPERATOR = Pattern.compile("\\s(<=|>=|<|>|\\+|-)\\s");
	private static final Pattern ADDITIVE_OPERATOR = Pattern.compile("\\s[+-]\\s");
	private static final Pattern SIMPLE_OPERAND = Pattern.compile("\\d+|[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*");

	//the if statement without else containing only a break, preceded in the loop body only by variable declarations the guard does not use,
	//i.e., boolean found = true; if(i + subarray.length > array.length) { break; }
	private static CompositeStatementObject leadingBreakGuard(CompositeStatementObject loop) {
		List<AbstractStatement> body = loop.getStatements();
		if(body.size() == 1 && body.get(0).getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			body = ((CompositeStatementObject)body.get(0)).getStatements();
		}
		int index = 0;
		while(index < body.size() && body.get(index).getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT))
			index++;
		if(index == body.size() || !(body.get(index) instanceof CompositeStatementObject guard) || !guard.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT))
			return null;
		Set<String> guardVariables = new LinkedHashSet<>();
		for(LeafExpression variable : guard.getExpressions().get(0).getVariables())
			guardVariables.add(variable.getString());
		for(int i=0; i<index; i++) {
			for(VariableDeclaration declaration : body.get(i).getVariableDeclarations()) {
				if(guardVariables.contains(declaration.getVariableName()))
					return null;
			}
		}
		List<AbstractCodeFragment> leaves = guard.getLeaves();
		if(guard.getExpressions().size() != 1 || guard.getStatements().size() != 1 || leaves.size() != 1 ||
				!leaves.get(0).getLocationInfo().getCodeElementType().equals(CodeElementType.BREAK_STATEMENT))
			return null;
		return guard;
	}

	//the initializers, condition and updaters of a for loop, or the condition of a while loop
	private static List<String> loopHeaderParts(String loop, CodeElementType type) {
		String keyword = type.equals(CodeElementType.FOR_STATEMENT) ? "for(" : "while(";
		if(!loop.startsWith(keyword) || !loop.endsWith(")"))
			return null;
		String header = loop.substring(keyword.length(), loop.length()-1);
		if(type.equals(CodeElementType.WHILE_STATEMENT))
			return List.of(header.trim());
		String[] parts = header.split(";", -1);
		if(parts.length != 3)
			return null;
		List<String> result = new ArrayList<>();
		for(String part : parts)
			result.add(part.trim());
		return result;
	}

	//the same tokens, except for identifiers consistently renamed, i.e., i < array.length -> i < buffer.length with array -> buffer
	private static boolean sameTokensWithRenames(String s1, String s2, Map<String, String> renames) {
		List<String> tokens1 = loopConditionTokens(s1);
		List<String> tokens2 = loopConditionTokens(s2);
		if(tokens1.size() != tokens2.size())
			return false;
		for(int i=0; i<tokens1.size(); i++) {
			String t1 = tokens1.get(i);
			String t2 = tokens2.get(i);
			boolean identifiers = Character.isJavaIdentifierStart(t1.charAt(0)) && Character.isJavaIdentifierStart(t2.charAt(0));
			boolean memberAccess = i > 0 && tokens1.get(i-1).equals(".");
			if(!identifiers || memberAccess) {
				if(!t1.equals(t2))
					return false;
				continue;
			}
			//unchanged identifiers are kept as identity pairs, so that no other identifier is renamed to them
			if(renames.containsKey(t1)) {
				if(!renames.get(t1).equals(t2))
					return false;
			}
			else if(renames.containsValue(t2)) {
				return false;
			}
			else {
				renames.put(t1, t2);
			}
		}
		return true;
	}

	private static List<String> loopConditionTokens(String s) {
		List<String> tokens = new ArrayList<>();
		Matcher m = LOOP_CONDITION_TOKEN.matcher(s);
		while(m.find())
			tokens.add(m.group());
		return tokens;
	}

	//the operands of the guard not in the loop condition explain the appended operands one by one (the same member accesses, i.e., subarray.length -> searchbuffer.length),
	//while the integer literals account for the strict and non-strict comparison change, i.e., i + n > m -> i < m - n + 1
	//returns the guard and appended operands as consecutive pairs, or null
	private static List<String> guardExplainsAppendedOperands(String guardCondition, String condition, String tail) {
		List<String> guardOperands = Arrays.asList(LOOP_CONDITION_OPERATOR.split(guardCondition.trim()));
		List<String> conditionOperands = Arrays.asList(LOOP_CONDITION_OPERATOR.split(condition.trim()));
		if(guardOperands.size() < 2 || !guardOperands.containsAll(conditionOperands))
			return null;
		List<String> extraOperands = new ArrayList<>(guardOperands);
		for(String operand : conditionOperands)
			extraOperands.remove(operand);
		List<String> appendedOperands = new ArrayList<>();
		for(String operand : ADDITIVE_OPERATOR.split(tail.trim().substring(1).trim())) {
			String trimmed = operand.trim();
			if(!SIMPLE_OPERAND.matcher(trimmed).matches())
				return null;
			if(!Character.isDigit(trimmed.charAt(0)))
				appendedOperands.add(trimmed);
		}
		if(appendedOperands.isEmpty() || appendedOperands.size() != extraOperands.size())
			return null;
		List<String> pairs = new ArrayList<>();
		for(int i=0; i<appendedOperands.size(); i++) {
			String extra = extraOperands.get(i);
			String appended = appendedOperands.get(i);
			String memberAccess1 = extra.contains(".") ? extra.substring(extra.indexOf(".")) : "";
			String memberAccess2 = appended.contains(".") ? appended.substring(appended.indexOf(".")) : "";
			if(!SIMPLE_OPERAND.matcher(extra).matches() || !memberAccess1.equals(memberAccess2))
				return null;
			pairs.add(extra);
			pairs.add(appended);
		}
		return pairs;
	}

	//the loops have the same start, step and bound, with a possibly renamed index, a bound extracted to or inlined from a variable, and additional sub-conditions,
	//i.e., for(var idx = 0; idx < unitDefinition.steps.length; ++idx) -> for(var i = 0; i < numSteps && sizeInUnits > maxTicks; i++)
	//with var numSteps = unitDefinition.steps.length (Chart.js 35dcfe00 scale.time.js)
	protected static boolean sameLoopTraversal(CompositeStatementObject loop1, CompositeStatementObject loop2, VariableDeclarationContainer container1, VariableDeclarationContainer container2, Constants LANG1, Constants LANG2) {
		if(!loop1.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) || !loop2.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT))
			return false;
		AbstractExpression initializer1 = onlyExpression(loop1, CodeElementType.FOR_STATEMENT_INITIALIZER);
		AbstractExpression initializer2 = onlyExpression(loop2, CodeElementType.FOR_STATEMENT_INITIALIZER);
		AbstractExpression condition1 = onlyExpression(loop1, CodeElementType.FOR_STATEMENT_CONDITION);
		AbstractExpression condition2 = onlyExpression(loop2, CodeElementType.FOR_STATEMENT_CONDITION);
		AbstractExpression updater1 = onlyExpression(loop1, CodeElementType.FOR_STATEMENT_UPDATER);
		AbstractExpression updater2 = onlyExpression(loop2, CodeElementType.FOR_STATEMENT_UPDATER);
		if(initializer1 == null || initializer2 == null || condition1 == null || condition2 == null || updater1 == null || updater2 == null ||
				initializer1.getVariableDeclarations().size() != 1 || initializer2.getVariableDeclarations().size() != 1)
			return false;
		VariableDeclaration index1 = initializer1.getVariableDeclarations().get(0);
		VariableDeclaration index2 = initializer2.getVariableDeclarations().get(0);
		if(index1.getInitializer() == null || index2.getInitializer() == null || !index1.getInitializer().getString().equals(index2.getInitializer().getString()))
			return false;
		String name1 = index1.getVariableName();
		String name2 = index2.getVariableName();
		if(!sameExceptIndex(postfixUpdater(updater1.getString()), postfixUpdater(updater2.getString()), name1, name2))
			return false;
		for(String bound1 : condition1.getString().split(Pattern.quote(LANG1.AND))) {
			if(!loopConditionTokens(bound1).contains(name1))
				continue;
			for(String bound2 : condition2.getString().split(Pattern.quote(LANG2.AND))) {
				if(sameExceptIndex(bound1, bound2, name1, name2) ||
						sameExceptIndex(bound1, withVariableInitializers(bound2, loop2, name2, container2), name1, name2) ||
						sameExceptIndex(withVariableInitializers(bound1, loop1, name1, container1), bound2, name1, name2))
					return true;
			}
		}
		return false;
	}

	private static AbstractExpression onlyExpression(CompositeStatementObject loop, CodeElementType type) {
		AbstractExpression found = null;
		for(AbstractExpression expression : loop.getExpressions()) {
			if(expression.getLocationInfo().getCodeElementType().equals(type)) {
				if(found != null)
					return null;
				found = expression;
			}
		}
		return found;
	}

	//the value of ++i and --i is not used in an updater, i.e., ++i -> i++
	protected static String postfixUpdater(String updater) {
		return updater.startsWith("++") || updater.startsWith("--") ? updater.substring(2) + updater.substring(0, 2) : updater;
	}

	private static boolean sameExceptIndex(String s1, String s2, String index1, String index2) {
		Map<String, String> renames = new LinkedHashMap<>();
		renames.put(index1, index2);
		if(!sameTokensWithRenames(s1, s2, renames))
			return false;
		renames.remove(index1);
		return renames.entrySet().stream().allMatch(rename -> rename.getKey().equals(rename.getValue()));
	}

	//the condition with the variables declared before the loop replaced with their initializers, i.e., i < numSteps -> i < unitDefinition.steps.length
	private static String withVariableInitializers(String condition, CompositeStatementObject loop, String index, VariableDeclarationContainer container) {
		List<String> tokens = loopConditionTokens(condition);
		for(VariableDeclaration declaration : container.getVariableDeclarationsInScope(loop.getLocationInfo())) {
			if(declaration.getInitializer() != null && !index.equals(declaration.getVariableName())) {
				for(int i=0; i<tokens.size(); i++) {
					if(tokens.get(i).equals(declaration.getVariableName()) && (i == 0 || !tokens.get(i-1).equals("."))) {
						tokens.set(i, declaration.getInitializer().getString());
					}
				}
			}
		}
		return String.join(" ", tokens);
	}

	//the expression of the loop condition, i.e., i < array.length in for(int i=startIndex; i < array.length; i++)
	private static AbstractExpression loopConditionExpression(CompositeStatementObject loop, String condition) {
		for(AbstractExpression expression : loop.getExpressions()) {
			if(expression.getString().equals(condition))
				return expression;
		}
		return null;
	}

}
