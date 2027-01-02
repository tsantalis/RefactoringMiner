package gr.uom.java.xmi.decomposition;

import org.refactoringminer.util.BoundedCache;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.refactoringminer.api.Refactoring;
import org.refactoringminer.util.PathFileUtils;
import org.refactoringminer.util.PrefixSuffixUtils;

import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.InferredType;
import gr.uom.java.xmi.LeafType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.decomposition.AbstractCall.StatementCoverageType;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper.ReplacementInfo;
import gr.uom.java.xmi.decomposition.replacement.AddVariableReplacement;
import gr.uom.java.xmi.decomposition.replacement.CompositeReplacement;
import gr.uom.java.xmi.decomposition.replacement.IntersectionReplacement;
import gr.uom.java.xmi.decomposition.replacement.MergeVariableReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.SplitVariableReplacement;
import gr.uom.java.xmi.decomposition.replacement.SwapArgumentReplacement;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation.Direction;
import gr.uom.java.xmi.diff.ExtractVariableRefactoring;
import gr.uom.java.xmi.diff.InvertConditionRefactoring;
import gr.uom.java.xmi.diff.LeafMappingProvider;
import gr.uom.java.xmi.diff.MergeConditionalRefactoring;
import gr.uom.java.xmi.diff.ReplaceConditionalWithTernaryRefactoring;
import gr.uom.java.xmi.diff.ReplaceTernaryWithConditionalRefactoring;
import gr.uom.java.xmi.diff.SplitConditionalRefactoring;
import gr.uom.java.xmi.diff.StringDistance;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLClassBaseDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;
import gr.uom.java.xmi.diff.UMLOperationDiff;
import gr.uom.java.xmi.diff.UMLParameterDiff;

public class StringBasedHeuristics {
	protected static final Pattern SPLIT_CONDITIONAL_PATTERN_JAVA = Pattern.compile("( \\|\\| )|( && )|( \\? )|( : )");
	protected static final Pattern SPLIT_CONDITIONAL_PATTERN_PYTHON = Pattern.compile("( or )|( and )|( if )|( else )");
	protected static final Pattern SPLIT_CONCAT_STRING_PATTERN = Pattern.compile("(\\s)*( \\+ )(\\s)*");
	private static final Pattern TEMPLATE_VARIABLE = Pattern.compile("\\$\\{(\\w+)\\}");
	protected static final Pattern SPLIT_COMMA_PATTERN = Pattern.compile("(\\s)*(\\,)(\\s)*");
	//a variable accessed through other variables, i.e., vs.lineHeight or pdoc->lines
	private static final Pattern QUALIFIED_VARIABLE_PATTERN = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*((\\.|->)[A-Za-z_][A-Za-z0-9_]*)+");
	protected static final Pattern SPLIT_TAB_PATTERN = Pattern.compile("(\\s)*(\\\\t)(\\s)*");

	//the receiver of the Kotlin apply scope function, whose lambda contains the statement, i.e., RealCall(x) in RealCall(x).apply { y = z }
	private static String applyReceiver(AbstractCodeFragment statement) {
		for(CompositeStatementObject parent = statement.getParent(); parent != null; parent = parent.getParent()) {
			if(parent.getOwner().isPresent() && parent.getOwner().get() instanceof LambdaExpressionObject lambda) {
				if(lambda.getOwner() == null)
					return null;
				for(AbstractCall call : lambda.getOwner().getAllOperationInvocations()) {
					if(call.getName().equals("apply") && call.getExpression() != null && call.getLocationInfo().subsumes(lambda.getLocationInfo())) {
						return call.getExpression();
					}
				}
				return null;
			}
		}
		return null;
	}

	private static String withoutNewAndWhitespace(String expression) {
		return expression.replace("new ", "").replaceAll("\\s", "");
	}

	//Kotlin does not allow assignments in expressions, so the Java while condition assignment becomes a variable declaration followed by an if-break in the Kotlin while(true) body,
	//i.e., while((header = source.readUtf8LineStrict()).length() != 0) {...} -> while(true) { val header = source.readUtf8LineStrict(); if(header.isEmpty()) { break } ...}
	private static boolean whileConditionAssignmentMovedToBody(AbstractCodeFragment statement1, AbstractCodeFragment statement2, ReplacementInfo info) {
		if(!(statement1 instanceof CompositeStatementObject comp1) || !(statement2 instanceof CompositeStatementObject comp2))
			return false;
		if(!comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.WHILE_STATEMENT) ||
				!comp2.getLocationInfo().getCodeElementType().equals(CodeElementType.WHILE_STATEMENT))
			return false;
		if(comp1.getExpressions().size() != 1 || comp2.getExpressions().size() != 1 || !comp2.getExpressions().get(0).getString().equals("true"))
			return false;
		List<AbstractStatement> body2 = comp2.getStatements();
		if(body2.size() == 1 && body2.get(0).getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			body2 = ((CompositeStatementObject)body2.get(0)).getStatements();
		}
		if(body2.size() < 2)
			return false;
		List<VariableDeclaration> declarations2 = body2.get(0).getVariableDeclarations();
		if(declarations2.size() != 1 || declarations2.get(0).getInitializer() == null)
			return false;
		VariableDeclaration declaration2 = declarations2.get(0);
		String condition1 = comp1.getExpressions().get(0).getString();
		if(!condition1.startsWith("(" + declaration2.getVariableName() + "=" + declaration2.getInitializer().getString() + ")"))
			return false;
		if(!(body2.get(1) instanceof CompositeStatementObject if2) || !if2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT))
			return false;
		for(AbstractCodeFragment leaf2 : if2.getLeaves()) {
			if(leaf2.getLocationInfo().getCodeElementType().equals(CodeElementType.BREAK_STATEMENT)) {
				info.addReplacement(new Replacement(condition1, comp2.getExpressions().get(0).getString(), ReplacementType.WHILE_CONDITION_MOVED_TO_BODY));
				return true;
			}
		}
		return false;
	}

	private static boolean throwReplacedWithRequireOrCheckMessage(String s1, String s2, AbstractCodeFragment statement1, AbstractCodeFragment statement2, Constants LANG1) {
		//Java thrown exception message replaced with the message of Kotlin require/check, i.e., if (x) throw new IllegalStateException("a" + b); -> check(!x) { "a$b" }
		CompositeStatementObject parent2 = statement2.getParent();
		if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.THROW_STATEMENT) &&
				statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.EXPRESSION_STATEMENT) &&
				parent2 != null && parent2.getParent() != null && parent2.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
				statement1.getCreations().size() == 1 && statement1.getCreations().get(0).arguments().size() == 1) {
			String message2 = s2.strip();
			String prefix1 = "throw new ";
			String suffix1 = ")" + LANG1.STATEMENT_TERMINATION;
			if(message2.startsWith("\"") && message2.endsWith("\"") && s1.startsWith(prefix1) && s1.endsWith(suffix1) && s1.contains("(")) {
				//s1 includes the variable replacements, i.e., renamed variables in the message
				String message1 = s1.substring(s1.indexOf("(") + 1, s1.length() - suffix1.length());
				String template1 = concatenationToTemplate(message1);
				String template2 = message2.replaceAll("\\$(\\w+)", "\\${$1}");
				if(template1.equals(template2)) {
					return true;
				}
				//identical message with renamed variables, i.e., "a: " + protocols -> "a: $protocolsCopy"
				List<String> names1 = new ArrayList<>();
				List<String> names2 = new ArrayList<>();
				Matcher matcher1 = TEMPLATE_VARIABLE.matcher(template1);
				while(matcher1.find()) {
					names1.add(matcher1.group(1));
				}
				Matcher matcher2 = TEMPLATE_VARIABLE.matcher(template2);
				while(matcher2.find()) {
					names2.add(matcher2.group(1));
				}
				if(names1.size() > 0 && names1.size() == names2.size() &&
						TEMPLATE_VARIABLE.matcher(template1).replaceAll("\\${}").equals(TEMPLATE_VARIABLE.matcher(template2).replaceAll("\\${}"))) {
					Set<String> variables1 = convertToStringSet(statement1.getVariables());
					Set<String> variables2 = convertToStringSet(statement2.getVariables());
					for(int i=0; i<names1.size(); i++) {
						if(!names1.get(i).equals(names2.get(i)) && (!variables1.contains(names1.get(i)) || !variables2.contains(names2.get(i)))) {
							return false;
						}
					}
					return true;
				}
			}
		}
		return false;
	}

	//the Kotlin code without the L suffix of its long literals that are written without it in the Java code, i.e., 0L -> 0 when the Java code has 0
	private static String withoutKotlinLongSuffix(AbstractCodeFragment fragment2, String javaCode) {
		String code2 = fragment2.getString();
		for(LeafExpression numberLiteral2 : fragment2.getNumberLiterals()) {
			String l = numberLiteral2.getString();
			if(l.endsWith("L") && !javaCode.contains(l)) {
				code2 = code2.replaceAll(l, l.substring(0, l.length()-1));
			}
		}
		return code2;
	}

	private static String kotlinIfExpression(TernaryOperatorExpression ternary) {
		return "if (" + ternary.getCondition().getString() + ") " + ternary.getThenExpression().getString() + " else " + ternary.getElseExpression().getString();
	}

	//a branch of the Kotlin if expression replacing a Java ternary operator is not matched on its own, since the statement having the if expression as its value
	//matches the statement with the ternary operator, i.e., newline = newline != -1 ? newline : length; -> newline = if (newline != -1) newline else length
	protected static boolean branchOfIfExpressionReplacingTernary(AbstractCodeFragment statement2, UMLOperationBodyMapper mapper) {
		if(!mapper.LANG1.equals(Constants.JAVA) || !mapper.LANG2.equals(Constants.KOTLIN) || mapper.getContainer1().getBody() == null) {
			return false;
		}
		CompositeStatementObject ifStatement = statement2.getParent();
		while(ifStatement != null && !ifStatement.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			ifStatement = ifStatement.getParent();
		}
		if(ifStatement == null || ifStatement.getParent() == null) {
			return false;
		}
		for(AbstractStatement statement : ifStatement.getParent().getStatements()) {
			if(statement != ifStatement && statement.getLocationInfo().subsumes(ifStatement.getLocationInfo())) {
				String statementWithValue = statement.getString().replaceAll("\\s+", " ");
				for(AbstractCodeFragment leaf1 : mapper.getContainer1().getBody().getCompositeStatement().getLeaves()) {
					for(TernaryOperatorExpression ternary : leaf1.getTernaryOperatorExpressions()) {
						if(statementWithValue.contains(kotlinIfExpression(ternary))) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private static boolean sameVariableAndInitializerInKotlin(VariableDeclaration declaration1, VariableDeclaration declaration2) {
		return declaration1.getInitializer() != null && declaration2.getInitializer() != null &&
				declaration1.getVariableName().equals(declaration2.getVariableName()) &&
				withoutSpaceAfterComma(javaBitwiseOperatorsToKotlin(declaration1.getInitializer().getString(), declaration2.getInitializer().getString(), declaration1.getInitializer()))
					.equals(withoutSpaceAfterComma(withoutKotlinLongSuffix(declaration2.getInitializer(), declaration1.getInitializer().getString())));
	}

	//the Java arguments have no space after the comma, i.e., formatFlags(type,flags) and formatFlags(type, flags)
	private static String withoutSpaceAfterComma(String s) {
		return s.replaceAll(",\\s*", ",");
	}

	//the statements have the same text, or are the same statement in the syntax of the two languages, i.e., sink.write(CRLF); and sink.write(CRLF) in Java to Kotlin
	protected static boolean identicalText(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		return statement1.getString().equals(statement2.getString()) || sameStatementInKotlin(statement1, statement2) != null;
	}

	//the replacements of the Java concatenations with Kotlin templates, if the statements are otherwise the same, or null if they are different statements,
	//i.e., logger.log("--> END " + request.method()); and logger.log("--> END ${request.method()}")
	protected static Set<Replacement> sameStatementInKotlin(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		Constants LANG1 = statement1.getLANG();
		Constants LANG2 = statement2.getLANG();
		if(!LANG1.equals(Constants.JAVA) || !LANG2.equals(Constants.KOTLIN)) {
			return null;
		}
		if(statement1.getVariableDeclarations().size() == 1 && statement2.getVariableDeclarations().size() == 1) {
			return sameVariableAndInitializerInKotlin(statement1.getVariableDeclarations().get(0), statement2.getVariableDeclarations().get(0)) ? new LinkedHashSet<>() : null;
		}
		Set<Replacement> replacements = new LinkedHashSet<>();
		//a Kotlin assignment is not an expression, i.e., return selected = protocol; is split into selected = protocol and return selected
		String assignment1 = statement1.getString().strip();
		String assignment2 = statement2.getString().strip();
		if(assignment1.startsWith(LANG1.RETURN_SPACE)) {
			assignment1 = assignment1.substring(LANG1.RETURN_SPACE.length());
		}
		int index1 = assignment1.indexOf(LANG1.ASSIGNMENT);
		int index2 = assignment2.indexOf(LANG2.ASSIGNMENT);
		if(index1 > 0 && index2 > 0 && assignment1.endsWith(LANG1.STATEMENT_TERMINATION.strip()) && assignment1.substring(0, index1).equals(assignment2.substring(0, index2)) &&
				sameExpressionInKotlin(assignment1.substring(index1 + LANG1.ASSIGNMENT.length(), assignment1.length() - LANG1.STATEMENT_TERMINATION.strip().length()),
						assignment2.substring(index2 + LANG2.ASSIGNMENT.length()), LANG1, replacements)) {
			return replacements;
		}
		AbstractCall call1 = statement1.invocationCoveringEntireFragment();
		AbstractCall call2 = statement2.invocationCoveringEntireFragment();
		if(call1 == null || call2 == null || !call1.identicalName(call2) || call1.arguments().size() != call2.arguments().size() ||
				!Objects.equals(call1.getExpression(), withoutNonNullAssertion(call2.getExpression()))) {
			return null;
		}
		for(int i=0; i<call1.arguments().size(); i++) {
			if(!sameExpressionInKotlin(call1.arguments().get(i), call2.arguments().get(i), LANG1, replacements)) {
				return null;
			}
		}
		return replacements;
	}

	//i.e., sink!! -> sink
	private static String withoutNonNullAssertion(String expression) {
		return expression != null ? expression.replace("!!", "") : null;
	}

	private static boolean sameExpressionInKotlin(String expression1, String expression2, Constants LANG1, Set<Replacement> replacements) {
		String s1 = withoutSpaceAfterComma(expression1);
		String s2 = withoutSpaceAfterComma(withoutNonNullAssertion(expression2));
		if(s1.equals(s2)) {
			return true;
		}
		if(s1.contains(LANG1.STRING_CONCATENATION) && concatenationToTemplate(s1).equals(s2.replaceAll("\\$(\\w+)", "\\${$1}"))) {
			replacements.add(new Replacement(expression1, expression2, ReplacementType.CONCATENATION));
			return true;
		}
		return false;
	}

	//i.e., "a" + b.c() -> "a${b.c()}"
	private static String concatenationToTemplate(String concatenation) {
		StringBuilder template = new StringBuilder("\"");
		for(String token : SPLIT_CONCAT_STRING_PATTERN.split(concatenation)) {
			if(token.startsWith("\"") && token.endsWith("\"") && token.length() > 1) {
				template.append(token.substring(1, token.length()-1));
			}
			else {
				template.append("${" + token + "}");
			}
		}
		return template.append("\"").toString();
	}

	protected static boolean javaToKotlin(String s1, String s2, AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			ReplacementInfo info, Constants LANG1, Constants LANG2) {
		if(LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN)) {
			if(whileConditionAssignmentMovedToBody(statement1, statement2, info)) {
				return true;
			}
			if(throwReplacedWithRequireOrCheckMessage(s1, s2, statement1, statement2, LANG1)) {
				return true;
			}
			List<AbstractCall> methodInvocations1 = statement1.getMethodInvocations();
			List<AbstractCall> methodInvocations2 = statement2.getMethodInvocations();
			List<LeafExpression> castExpressions1 = statement1.getCastExpressions();
			List<LeafExpression> castExpressions2 = statement2.getCastExpressions();
			List<VariableDeclaration> variableDeclarations1 = statement1.getVariableDeclarations();
			List<VariableDeclaration> variableDeclarations2 = statement2.getVariableDeclarations();
			if(variableDeclarations1.size() == 1 && variableDeclarations2.size() == 1) {
				//Java variable declaration without initializer replaced with Kotlin variable declaration with explicit type, i.e., Socket socket; -> val socket: Socket
				VariableDeclaration declaration1 = variableDeclarations1.get(0);
				VariableDeclaration declaration2 = variableDeclarations2.get(0);
				if(declaration1.getInitializer() == null && declaration2.getInitializer() == null &&
						declaration1.getVariableName().equals(declaration2.getVariableName()) && declaration1.equalType(declaration2)) {
					return true;
				}
				//Java variable declaration replaced with Kotlin variable declaration with the same initializer, i.e., int b1 = 0; -> var b1 = 0, long delta = 0; -> var delta = 0L, boolean b = (x & 0x80) == 0x80; -> val b = x and 0x80 == 0x80
				if(sameVariableAndInitializerInKotlin(declaration1, declaration2)) {
					return true;
				}
			}
			//Java initializer replaced with the same Kotlin initializer with long literals, i.e., long x = 0; -> var x = 0L in a field declaration
			if(statement1 instanceof AbstractExpression && statement2 instanceof AbstractExpression &&
					statement1.getString().equals(withoutKotlinLongSuffix(statement2, statement1.getString()))) {
				return true;
			}
			String temp = new String(s1);
			Set<Replacement> appliedReplacements = new LinkedHashSet<>();
			for(TernaryOperatorExpression ternary1 : statement1.getTernaryOperatorExpressions()) {
				//Java ternary operator replaced with Kotlin if expression, i.e., x != null ? a : b -> if (x != null) a else b
				String before = ternary1.getString();
				String after = kotlinIfExpression(ternary1);
				if(temp.contains(before) && s2.replaceAll("\\s+", " ").contains(after)) {
					temp = temp.replace(before, after);
					appliedReplacements.add(new Replacement(before, after, ReplacementType.VARIABLE_NAME));
				}
			}
			//Java bitwise operators replaced with Kotlin infix functions, i.e., int b = value & 0x7f; -> val b = value and 0x7f
			temp = javaBitwiseOperatorsToKotlin(temp, s2, statement1);
			for(AbstractCall call : methodInvocations1) {
				if((s1.contains(call.actualString()) || statement1.getString().contains(call.actualString())) && call.arguments.size() == 0 && !methodInvocations2.contains(call) &&
						call.getName().equals("isEmpty") && s2.contains(".isNotEmpty()")) {
					temp = temp.replace("isEmpty", "isNotEmpty");
					if(temp.equals(s2)) {
						return true;
					}
					else if(temp.equals(LANG1.NOT + s2)) {
						return true;
					}
				}
				if((s1.contains(call.actualString()) || statement1.getString().contains(call.actualString())) && call.arguments().size() == 0 && !methodInvocations2.contains(call)) {
					String fieldName = call.getName();
					if(call.getName().startsWith("get") && call.getName().length() > "get".length()) {
						fieldName = call.getName().substring(3, call.getName().length());
						fieldName = Character.toLowerCase(fieldName.charAt(0)) + fieldName.substring(1, fieldName.length());
					}
					String before = call.getName() + "()";
					temp = ReplacementUtil.performReplacement(temp, before, fieldName);
					appliedReplacements.add(new Replacement(before, fieldName, ReplacementType.VARIABLE_NAME));
				}
				else if((s1.contains(call.actualString()) || statement1.getString().contains(call.actualString())) && call.arguments.size() == 1 && !methodInvocations2.contains(call) &&
						call.getName().startsWith("set") && call.getName().length() > "set".length()) {
					String fieldName = call.getName().substring(3, call.getName().length());
					fieldName = Character.toLowerCase(fieldName.charAt(0)) + fieldName.substring(1, fieldName.length());
					temp = ReplacementUtil.performReplacement(temp, call.getName() + "(", fieldName + " = ");
					if(temp.endsWith(");\n")) {
						temp = temp.replace(");\n", ";\n");
					}
				}
				else if((s1.contains(call.actualString()) || statement1.getString().contains(call.actualString())) && call.arguments.size() == 1 && !methodInvocations2.contains(call) &&
						call.getName().equals("equalsIgnoreCase")) {
					//i.e., s.equalsIgnoreCase(x) -> s.equals(x, ignoreCase = true)
					String before = ".equalsIgnoreCase(" + call.arguments.get(0) + ")";
					String after = ".equals(" + call.arguments.get(0) + ",ignoreCase = true)";
					temp = ReplacementUtil.performReplacement(temp, before, after);
					appliedReplacements.add(new Replacement(before, after, ReplacementType.VARIABLE_NAME));
				}
				else if((s1.contains(call.actualString()) || statement1.getString().contains(call.actualString())) && call.arguments.size() == 1 && !methodInvocations2.contains(call) &&
						call.getName().startsWith("equals")) {
					String before = ".equals(" + call.arguments.get(0) + ")";
					String after = " == " + call.arguments.get(0);
					temp = ReplacementUtil.performReplacement(temp, before, after);
					appliedReplacements.add(new Replacement(before, after, ReplacementType.VARIABLE_NAME));
				}
				else if((s1.contains(call.actualString()) || statement1.getString().contains(call.actualString())) && call.arguments.size() == 1 && !methodInvocations2.contains(call) &&
						call.getName().equals("toArray")) {
					String before = ".toArray(" + call.arguments.get(0) + ")";
					String after = ".toTypedArray()";
					temp = ReplacementUtil.performReplacement(temp, before, after);
					appliedReplacements.add(new Replacement(before, after, ReplacementType.VARIABLE_NAME));
				}
				else if((s1.contains(call.actualString()) || statement1.getString().contains(call.actualString())) && call.arguments.size() == 1 && !methodInvocations2.contains(call) &&
						call.getName().equals("parseLong")) {
					String before = "parseLong(" + call.arguments.get(0) + ")";
					if(call.getExpression() != null) {
						before = call.getExpression() + "." + before;
					}
					String after = call.arguments.get(0);
					temp = ReplacementUtil.performReplacement(temp, before, after);
					appliedReplacements.add(new Replacement(before, after, ReplacementType.VARIABLE_NAME));
				}
				else if((s1.contains(call.actualString()) || statement1.getString().contains(call.actualString())) && call.arguments.size() == 0 && !methodInvocations2.contains(call) &&
						call.getName().equals("values")) {
					String before = ".values()";
					String after = ".values";
					temp = ReplacementUtil.performReplacement(temp, before, after);
					appliedReplacements.add(new Replacement(before, after, ReplacementType.VARIABLE_NAME));
				}
				else if((s1.contains(call.actualString()) || statement1.getString().contains(call.actualString())) && call.arguments.size() == 2 && !methodInvocations2.contains(call) &&
						call.getName().startsWith("min")) {
					//Math.min is replaced with the Kotlin minOf, or with min, if kotlin.math.min is imported
					temp = ReplacementUtil.performReplacement(temp, "Math.min", s2.contains("minOf(") || !s2.contains("min(") ? "minOf" : "min");
				}
				else if((s1.contains(call.actualString()) || statement1.getString().contains(call.actualString())) && call.arguments.size() == 2 && !methodInvocations2.contains(call) &&
						call.getName().startsWith("put")) {
					String before = ".put(" + call.arguments.get(0) + "," + call.arguments.get(1) + ")";
					String after = "[" + call.arguments.get(0) + "]" + LANG2.ASSIGNMENT + call.arguments.get(1);
					temp = ReplacementUtil.performReplacement(temp, before, after);
					appliedReplacements.add(new Replacement(before, after, ReplacementType.VARIABLE_NAME));
				}
				else if((s1.contains(call.actualString()) || statement1.getString().contains(call.actualString())) && call.arguments.size() == 1 && !methodInvocations2.contains(call) &&
						call.getName().equals("get")) {
					//Map.get() replaced with square bracket []
					String before = ".get(" + call.arguments().get(0) + ")";
					String after = "[" + call.arguments().get(0) + "]";
					if(temp.contains(before) && !s2.contains(before)) {
						temp = temp.replace(before, after);
						appliedReplacements.add(new Replacement(before, after, ReplacementType.VARIABLE_NAME));
					}
				}
			}
			for(LeafExpression thisExpression1 : statement1.getThisExpressions()) {
				//Java qualified this replaced with Kotlin labeled this, i.e., RealCall.this -> this@RealCall
				String before = thisExpression1.getString();
				if(before.endsWith(".this")) {
					String after = "this@" + before.substring(0, before.length() - ".this".length());
					if(temp.contains(before) && !temp.contains(after) && s2.contains(after)) {
						temp = ReplacementUtil.performReplacement(temp, before, after);
						appliedReplacements.add(new Replacement(before, after, ReplacementType.VARIABLE_NAME));
					}
				}
			}
			String applyReceiver2 = applyReceiver(statement2);
			if(applyReceiver2 != null && statement1 instanceof AbstractStatement abstractStatement1) {
				//the Java variable initialized with the receiver of the Kotlin apply, i.e., RealCall call = new RealCall(x); call.y = z; -> RealCall(x).apply { y = z }
				for(LeafExpression variable1 : statement1.getVariables()) {
					String variableName = variable1.getString();
					VariableDeclaration declaration1 = abstractStatement1.searchVariableDeclaration(variableName);
					if(declaration1 != null && declaration1.getInitializer() != null &&
							withoutNewAndWhitespace(declaration1.getInitializer().getString()).equals(withoutNewAndWhitespace(applyReceiver2))) {
						//the field accesses and method calls on the variable have the implicit apply receiver, while the variable itself becomes this
						temp = temp.replaceAll("(?<![\\w.])" + Pattern.quote(variableName) + "\\.", "");
						temp = temp.replaceAll("(?<![\\w.])" + Pattern.quote(variableName) + "(?![\\w(])", "this");
						appliedReplacements.add(new Replacement(variableName, "this", ReplacementType.VARIABLE_REPLACED_WITH_THIS_EXPRESSION));
						break;
					}
				}
			}
			if(temp.equals(statement2.getString()) || temp.equals(s2) ) {
				return true;
			}
			if(statement2.getLambdas().size() > 0 && statement1.getLambdas().size() == 0 && methodInvocations2.size() > 0 &&
					methodInvocations2.get(0).getName().equals("let")) {
				LambdaExpressionObject lambda2 = statement2.getLambdas().get(0);
				if(lambda2.getBody() != null) {
					List<AbstractStatement> statements = lambda2.getBody().getCompositeStatement().getAllStatements();
					for(AbstractStatement statement : statements) {
						if(statement1.getString().contains(statement.getString())) {
							return true;
						}
						else if(methodInvocations2.get(0).getExpression() != null && statement.getString().contains("it")) {
							String letExpression = methodInvocations2.get(0).getExpression();
							String tmp = new String(statement.getString());
							tmp = ReplacementUtil.performReplacement(tmp, "it", letExpression);
							//eliminate formatting differences
							tmp = tmp.replaceAll("\\R\\s*", "");
							if(tmp.contains(", ")) {
								tmp = tmp.replaceAll(",\\s*", ",");
							}
							if(statement1.getString().contains(tmp)) {
								return true;
							}
						}
					}
				}
			}
			if(temp.endsWith(LANG1.STATEMENT_TERMINATION) && (s2.endsWith(LANG2.STATEMENT_TERMINATION) || statement2 instanceof AbstractExpression)) {
				String ss1 = temp.substring(0, temp.length()-LANG1.STATEMENT_TERMINATION.length());
				String ss2 = s2.endsWith(LANG2.STATEMENT_TERMINATION) ? s2.substring(0, s2.length()-LANG2.STATEMENT_TERMINATION.length()) : s2;
				//the Kotlin code is entirely the result of a replacement, i.e., return headerList; -> "$key: $value" with headerList -> "$key: $value"
				boolean replacedKotlinCode = info.getReplacements().stream().map(Replacement::getAfter).anyMatch(ss2::equals);
				for(Replacement r : info.getReplacements()) {
					//the replacement brings the formatting of the Kotlin statement, i.e., "Upgrade".equals(request.getHeader("Connection"),\n ignoreCase = true)
					if(r.getType().equals(ReplacementType.CLASS_INSTANCE_CREATION_REPLACED_WITH_LAMBDA) || r.getAfter().contains("\n")) {
						ss1 = ss1.replaceAll("\\R\\s*", "");
						break;
					}
				}
				//eliminate formatting differences, keeping the space after a logical operator, i.e., x &&\n y -> x && y
				ss2 = ss2.replaceAll("(&&|\\|\\|)\\R\\s*", "$1 ");
				ss2 = ss2.replaceAll("\\R\\s*", "");
				if(variableDeclarations1.size() == 1 && variableDeclarations2.size() == 1) {
					//Kotlin redundant parentheses around the initializer, i.e., boolean b = x && y; -> val b = (x && y)
					AbstractExpression initializer1 = variableDeclarations1.get(0).getInitializer();
					AbstractExpression initializer2 = variableDeclarations2.get(0).getInitializer();
					if(initializer1 != null && initializer2 != null && !initializer1.getString().startsWith("(") && ss2.endsWith(")") &&
							statement2.getParenthesizedExpressions().stream().anyMatch(p -> p.getString().equals(initializer2.getString()))) {
						int index = ss2.indexOf(LANG2.ASSIGNMENT + "(");
						if(index != -1) {
							ss2 = ss2.substring(0, index) + LANG2.ASSIGNMENT + ss2.substring(index + LANG2.ASSIGNMENT.length() + 1, ss2.length() - 1);
						}
					}
				}
				if(!ss1.contains(", ") && ss2.contains(", ")) {
					ss2 = ss2.replaceAll(",\\s*", ",");
				}
				else if(ss1.contains(", ") && ss2.contains(", ")) {
					ss1 = ss1.replaceAll(",\\s*", ",");
					ss2 = ss2.replaceAll(",\\s*", ",");
				}
				if(!ss1.contains("!!") && ss2.contains("!!")) {
					ss2 = ss2.replace("!!", "");
				}
				if(!ss1.contains(" -= ") && ss2.contains(" -= ")) {
					ss2 = ss2.replace(" -= ", "-=");
				}
				if(!ss1.contains(" += ") && ss2.contains(" += ")) {
					ss2 = ss2.replaceAll(" += ", "+=");
				}
				//the Java compound assignment with a bitwise operator is an assignment with a Kotlin infix function, i.e., b1 |= x; -> b1 = b1 or x, value >>>= 7; -> value = value ushr 7
				Matcher bitwiseAssignment2 = Pattern.compile("^(\\S+) = \\1 (or|and|xor|shl|shr|ushr) (.+)$").matcher(ss2);
				if(bitwiseAssignment2.matches()) {
					String operator = KOTLIN_TO_JAVA_BITWISE_OPERATORS.get(bitwiseAssignment2.group(2));
					if(ss1.startsWith(bitwiseAssignment2.group(1) + operator + "=")) {
						ss2 = bitwiseAssignment2.group(1) + operator + "=" + bitwiseAssignment2.group(3);
					}
				}
				if(ss1.contains("(int)") && !ss2.contains("(int)")) {
					ss1 = ss1.replaceAll("\\(int\\)", "");
				}
				if(ss1.contains("new ") && !ss2.contains("new ")) {
					ss1 = ss1.replace("new ", "");
				}
				if(ss2.endsWith(".toInt()") && !ss1.endsWith(".toInt()")) {
					ss2 = ss2.substring(0, ss2.length() - ".toInt()".length());
				}
				if(ss2.endsWith(".toLong()") && !ss1.endsWith(".toLong()")) {
					ss2 = ss2.substring(0, ss2.length() - ".toLong()".length());
				}
				if(ss2.contains(".toLong()") && !ss1.contains(".toLong()")) {
					ss2 = ss2.replaceAll(".toLong\\(\\)", "");
				}
				for(LeafExpression numberLiteral2 : statement2.getNumberLiterals()) {
					String l = numberLiteral2.getString();
					if(l.endsWith("L") && !ss1.contains(l)) {
						ss2 = ss2.replaceAll(l, l.substring(0, l.length()-1));
					}
				}
				if(ss1.equals(ss2)) {
					return true;
				}
				if(!replacedKotlinCode && equalAfterParenthesisElimination(ss1, ss2, info, LANG1, LANG2)) {
					return true;
				}
				String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(ss1, ss2);
				String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(ss1, ss2);
				if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty()) {
					int beginIndexS1 = ss1.indexOf(commonPrefix) + commonPrefix.length();
					int endIndexS1 = ss1.lastIndexOf(commonSuffix);
					String diff1 = beginIndexS1 > endIndexS1 ? "" :	ss1.substring(beginIndexS1, endIndexS1);
					int beginIndexS2 = ss2.indexOf(commonPrefix) + commonPrefix.length();
					int endIndexS2 = ss2.lastIndexOf(commonSuffix);
					String diff2 = beginIndexS2 > endIndexS2 ? "" :	ss2.substring(beginIndexS2, endIndexS2);
					if(compatibleDiffs(s1, s2, info, diff1, diff2)) {
						return true;
					}
					if(diff1.isEmpty() && !diff2.isEmpty()) {
						for(Replacement r : info.getReplacements()) {
							for(Replacement applied : appliedReplacements) {
								if(r.getBefore().contains(applied.getBefore())) {
									if(diff2.equals(applied.getAfter()) || diff2.equals("." + applied.getAfter())) {
										return true;
									}
								}
							}
						}
					}
					if(diff2.contains("$")) {
						//check for string template
						String tmp = new String(diff1);
						for(LeafExpression variable : statement1.getVariables()) {
							String replacement = "$" + variable.getString();
							if(diff2.contains(replacement)) {
								//3 scenarios: front, middle, end
								String middle = "\" + " + variable.getString() + " + \"";
								String end = "\" + " + variable.getString();
								String start = variable.getString() + " + \"";
								if(tmp.contains(middle)) {
									tmp = tmp.replace(middle, replacement);
								}
								else if(tmp.contains(end)) {
									tmp = tmp.replace(end, replacement);
								}
								else if(tmp.contains(start)) {
									tmp = tmp.replace(start, replacement);
								}
							}
						}
						if(tmp.equals(diff2)) {
							return true;
						}
						if(equalAfterParenthesisElimination(tmp, diff2, info, LANG1, LANG2)) {
							return true;
						}
					}
				}
				else if(!commonSuffix.isEmpty() && commonSuffix.length() > 1 && commonPrefix.isEmpty()) {
					int endIndexS2 = ss2.lastIndexOf(commonSuffix);
					String diff2 = ss2.substring(0, endIndexS2);
					if(variableDeclarations1.size() > 0 && variableDeclarations2.size() > 0 && (diff2.endsWith("=") || diff2.endsWith("= "))) {
						if(variableDeclarations1.get(0).getVariableName().equals(variableDeclarations2.get(0).getVariableName()))
							return true;
						for(Replacement r : info.getReplacements()) {
							if(r.getBefore().equals(variableDeclarations1.get(0).getVariableName()) &&
									r.getAfter().equals(variableDeclarations2.get(0).getVariableName())) {
								return true;
							}
						}
					}
					//the Java field assignment becomes a Kotlin local variable declaration, i.e., http2Connection = x; -> val http2Connection = x
					//a Java local variable has its own declaration as counterpart, i.e., boolean readBody = true; -> var readBody = true
					if(variableDeclarations1.isEmpty() && variableDeclarations2.size() > 0 && (diff2.endsWith("=") || diff2.endsWith("= "))) {
						String diff1 = ss1.substring(0, ss1.lastIndexOf(commonSuffix));
						String name2 = variableDeclarations2.get(0).getVariableName();
						if((diff1.equals(name2 + LANG1.ASSIGNMENT) || diff1.equals(LANG1.THIS_DOT + name2 + LANG1.ASSIGNMENT)) && statement1.searchVariableDeclaration(name2) == null) {
							return true;
						}
					}
					if(diff2.endsWith(".") && !diff2.contains(LANG2.ASSIGNMENT)) {
						return true;
					}
					//the Kotlin code is the right-hand side of the Java assignment, i.e., this.x = foo; -> val x = foo
					if(diff2.isEmpty() && !replacedKotlinCode) {
						return true;
					}
				}
				else if(!commonPrefix.isEmpty() && commonPrefix.length() > 1 && commonSuffix.isEmpty()) {
					int beginIndexS2 = ss2.indexOf(commonPrefix) + commonPrefix.length();
					String diff2 = ss2.substring(beginIndexS2, ss2.length());
					if(diff2.equals(".toLong()") || diff2.endsWith(".toInt()")) {
						return true;
					}
					if(diff2.startsWith(" as ")) {
						return true;
					}
				}
				if(variableDeclarations1.size() == variableDeclarations2.size() && variableDeclarations1.size() > 0) {
					VariableDeclaration vd1 = variableDeclarations1.get(0);
					VariableDeclaration vd2 = variableDeclarations2.get(0);
					if(vd1.getVariableName().equals(vd2.getVariableName()) && vd2.getInitializer() != null) {
						String initializer = vd2.getInitializer().getString();
						if(initializer.startsWith(CodeElementType.TRY_STATEMENT.getName()) ||
								initializer.startsWith(CodeElementType.WHEN_STATEMENT.getName()) ||
								initializer.startsWith(CodeElementType.IF_STATEMENT.getName())) {
							return true;
						}
					}
				}
				if(castExpressions1.size() > 0 && castExpressions2.size() > 0 && castExpressions1.size() == castExpressions2.size()) {
					String cast1 = castExpressions1.get(0).getString();
					String cast2 = castExpressions2.get(0).getString();
					String type1 = null;
					String expression1 = null;
					if(cast1.startsWith("(") && cast1.contains(")")) {
						type1 = cast1.substring(1, cast1.indexOf(")"));
						expression1 = cast1.substring(cast1.indexOf(")") + 1, cast1.length());
					}
					String type2 = null;
					String expression2 = null;
					if(cast2.contains(" as ")) {
						type2 = cast2.substring(cast2.indexOf(" as ") + " as ".length(), cast2.length());
						expression2 = cast2.substring(0, cast2.indexOf(" as "));
					}
					else if(cast2.contains(" as? ")) {
						type2 = cast2.substring(cast2.indexOf(" as? ") + " as? ".length(), cast2.length());
						expression2 = cast2.substring(0, cast2.indexOf(" as? "));
					}
					if(type1 != null && type2 != null && expression1 != null && expression2 != null) {
						if(type1.equals(type2)) {
							if(expression1.equals(expression2)) {
								return true;
							}
							else {
								commonPrefix = PrefixSuffixUtils.longestCommonPrefix(expression1, expression2);
								commonSuffix = PrefixSuffixUtils.longestCommonSuffix(expression1, expression2);
								if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty()) {
									int beginIndexS1 = ss1.indexOf(commonPrefix) + commonPrefix.length();
									int endIndexS1 = ss1.lastIndexOf(commonSuffix);
									String diff1 = beginIndexS1 > endIndexS1 ? "" :	ss1.substring(beginIndexS1, endIndexS1);
									int beginIndexS2 = ss2.indexOf(commonPrefix) + commonPrefix.length();
									int endIndexS2 = ss2.lastIndexOf(commonSuffix);
									String diff2 = beginIndexS2 > endIndexS2 ? "" :	ss2.substring(beginIndexS2, endIndexS2);
									if(compatibleDiffs(expression1, expression2, info, diff1, diff2)) {
										return true;
									}
								}
							}
						}
					}
				}
			}
			if(methodInvocations1.size() > 0 && methodInvocations2.size() > 0 && methodInvocations1.size() == methodInvocations2.size()) {
				int matches = 0;
				for(AbstractCall call1 : methodInvocations1) {
					for(AbstractCall call2 : methodInvocations2) {
						boolean expressionMatch = (call1.getExpression() != null) == (call2.getExpression() != null);
						if(call1.toString().equals(call2.toString()) && expressionMatch) {
							matches++;
							break;
						}
					}
				}
				if(matches == methodInvocations1.size()) {
					return true;
				}
			}
		}
		return false;
	}

	public static Set<String> convertToStringSet(List<? extends LeafExpression> expressions) {
		Set<String> set = new LinkedHashSet<>();
		for(LeafExpression expression : expressions) {
			String withoutQuotes = expression.getString();
			if(withoutQuotes.startsWith("\""))
				withoutQuotes = withoutQuotes.substring(1);
			if(withoutQuotes.endsWith("\""))
				withoutQuotes = withoutQuotes.substring(0, withoutQuotes.length()-1);
			set.add(withoutQuotes.strip());
		}
		return set;
	}

	public static List<String> convertToStringList(List<? extends LeafExpression> expressions) {
		List<String> list = new ArrayList<>();
		for(LeafExpression expression : expressions) {
			String withoutQuotes = expression.getString();
			if(withoutQuotes.startsWith("\""))
				withoutQuotes = withoutQuotes.substring(1);
			if(withoutQuotes.endsWith("\""))
				withoutQuotes = withoutQuotes.substring(0, withoutQuotes.length()-1);
			list.add(withoutQuotes.strip());
		}
		return list;
	}

	//the Java bitwise operators and their Kotlin infix functions, the longer shift operators first
	private static final Map<String, String> KOTLIN_TO_JAVA_BITWISE_OPERATORS = new LinkedHashMap<>();
	static {
		KOTLIN_TO_JAVA_BITWISE_OPERATORS.put("ushr", ">>>");
		KOTLIN_TO_JAVA_BITWISE_OPERATORS.put("shr", ">>");
		KOTLIN_TO_JAVA_BITWISE_OPERATORS.put("shl", "<<");
		KOTLIN_TO_JAVA_BITWISE_OPERATORS.put("and", "&");
		KOTLIN_TO_JAVA_BITWISE_OPERATORS.put("or", "|");
		KOTLIN_TO_JAVA_BITWISE_OPERATORS.put("xor", "^");
	}

	//the Java bitwise operators written as Kotlin infix functions, when the Kotlin code uses the infix function, i.e., (b & 0x80) == 0x80 -> b and 0x80 == 0x80
	//the parentheses around a Java bitwise expression are dropped, when the Kotlin code has the expression without them, since an infix function binds tighter than a comparison
	protected static String javaBitwiseOperatorsToKotlin(String s1, String s2, AbstractCodeFragment fragment1) {
		String temp = javaBitwiseOperatorsToKotlin(s1, s2);
		if(temp.equals(s1)) {
			return s1;
		}
		for(LeafExpression parenthesized1 : fragment1.getParenthesizedExpressions()) {
			String withParentheses = javaBitwiseOperatorsToKotlin(parenthesized1.getString(), s2);
			String withoutParentheses = withParentheses.substring(1, withParentheses.length() - 1);
			if(!withParentheses.equals(parenthesized1.getString()) && temp.contains(withParentheses) && !s2.contains(withParentheses) && s2.contains(withoutParentheses)) {
				temp = temp.replace(withParentheses, withoutParentheses);
			}
		}
		return temp;
	}

	private static String javaBitwiseOperatorsToKotlin(String s1, String s2) {
		String temp = s1;
		for(Map.Entry<String, String> entry : KOTLIN_TO_JAVA_BITWISE_OPERATORS.entrySet()) {
			String javaOperator = " " + entry.getValue() + " ";
			String kotlinOperator = " " + entry.getKey() + " ";
			if(temp.contains(javaOperator) && s2.contains(kotlinOperator)) {
				temp = temp.replace(javaOperator, kotlinOperator);
			}
		}
		return temp;
	}

	private static boolean compatibleDiffs(String s1, String s2, ReplacementInfo info, String diff1, String diff2) {
		if(diff1.isEmpty() && diff2.isBlank() && !diff2.isEmpty()) {
			return true;
		}
		if(diff1.isEmpty() && diff2.equals("!!")) {
			return true;
		}
		if(diff1.isEmpty() && diff2.startsWith("@")) {
			return true;
		}
		if(diff1.isEmpty() && diff2.equals("toU")) {
			//url() becomes toUrl()
			return true;
		}
		if(diff1.isEmpty() && diff2.equals(".toInt(")) {
			//toInt is appended
			return true;
		}
		if(diff1.isEmpty() && diff2.equals(".toLong(")) {
			//toLong is appended
			return true;
		}
		if(diff1.equals("asList") && diff2.equals("listOf")) {
			return true;
		}
		if(diff1.equals("=") && diff2.equals(" = ")) {
			return true;
		}
		if(diff1.equals("-=") && diff2.equals(" -= ")) {
			return true;
		}
		if(diff1.equals("+=") && diff2.equals(" += ")) {
			return true;
		}
		if(diff1.equals("new") && diff2.isEmpty()) {
			return true;
		}
		if(diff1.equals("ne") && diff2.isEmpty() && s1.startsWith("throw ") && s2.startsWith("throw ")) {
			return true;
		}
		if(diff1.toLowerCase().equals(diff2.toLowerCase())) {
			return true;
		}
		if(diff1.isEmpty() && diff2.equals(".code")) {
			CompositeReplacement r = new CompositeReplacement(s1, s2, Collections.emptySet(), Collections.emptySet());
			info.addReplacement(r);
			return true;
		}
		if(diff1.endsWith("()") && diff2.startsWith("!!")) {
			String d1 = diff1.substring(0, diff1.length()-2);
			String d2 = diff2.substring(2, diff2.length());
			if(d1.equals(d2)) {
				return true;
			}
		}
		if(diff1.equals("get")) {
			return true;
		}
		if(diff1.isEmpty() && diff2.endsWith(".")) {
			return true;
		}
		return false;
	}

	protected static boolean partiallyUndoParameterToArgumentMap(String s1, String s2, Map<String, String> parameterToArgumentMap) {
		for(String key : parameterToArgumentMap.keySet()) {
			String value = parameterToArgumentMap.get(key);
			if(s2.contains(value)) {
				String tmp = ReplacementUtil.performReplacement(s2, value, key);
				if(tmp.equals(s1)) {
					return true;
				}
			}
		}
		return false;
	}

	protected static boolean arrayAccessDimensionChange(String s1, String s2, Constants LANG1, Constants LANG2) {
		if(s1.endsWith(LANG1.STATEMENT_TERMINATION) && s2.endsWith(LANG2.STATEMENT_TERMINATION)) {
			String prefix1 = s1.substring(0, s1.length()-LANG1.STATEMENT_TERMINATION.length());
			String prefix2 = s2.substring(0, s2.length()-LANG2.STATEMENT_TERMINATION.length());
			if(s2.startsWith(prefix1) && !prefix1.equals("return")) {
				String suffix2 = prefix2.substring(prefix1.length());
				if(suffix2.length() > 0 && suffix2.startsWith("[") && suffix2.endsWith("]"))
					return true;
			}
			if(s1.startsWith(prefix2) && !prefix2.equals("return")) {
				String suffix1 = prefix1.substring(prefix2.length());
				if(suffix1.length() > 0 && suffix1.startsWith("[") && suffix1.endsWith("]"))
					return true;
			}
		}
		return false;
	}

	//the same statement strings are checked repeatedly, e.g., by ReplacementUtil.performReplacement for every pair of compared variables and method invocations
	private static final BoundedCache<StringAndLanguage, Boolean> ANONYMOUS_CLASS_SIGNATURE_CACHE = new BoundedCache<>();
	//the language ordinal is used, because Enum.hashCode() is an identity hash code and computing it shifts the identity hash codes of other objects
	private record StringAndLanguage(String s, int language) {}

	//the names and the literals of a statement
	//i.e., days and leapDays for days += leapDays;
	private static final Pattern COMPOUND_ASSIGNMENT = Pattern.compile("([\\w.]+)\\s*[-+*/%&|^]=\\s*(.+?);?\\s*");
	private static final Pattern NAME_OR_LITERAL = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*|\\d[\\w.]*|\"\"|''");
	//the words of a name without its underscores and digits, i.e., child and initializer in childInitializer2 and CHILD_INITIALIZER
	private static final Pattern WORD_OF_NAME = Pattern.compile("[A-Z]+(?![a-z])|[A-Z]?[a-z]+");
	private static final BoundedCache<StringAndLanguage, Set<String>> WORDS_CACHE = new BoundedCache<>();

	//the words of the names and the literals in the code of a statement
	private static Set<String> words(String s, Constants LANG) {
		StringAndLanguage key = new StringAndLanguage(s, LANG.ordinal());
		Set<String> cached = WORDS_CACHE.get(key);
		if(cached != null) {
			return cached;
		}
		Set<String> words = new HashSet<>();
		Matcher matcher = NAME_OR_LITERAL.matcher(s);
		while(matcher.find()) {
			String token = matcher.group();
			if(LANG.isKeyword(token)) {
				continue;
			}
			Matcher wordMatcher = WORD_OF_NAME.matcher(token);
			boolean name = !Character.isDigit(token.charAt(0)) && wordMatcher.find();
			if(!name) {
				words.add(token);
				continue;
			}
			do {
				words.add(wordMatcher.group().toLowerCase());
			} while(wordMatcher.find());
		}
		WORDS_CACHE.put(key, words, 2L * s.length());
		return words;
	}

	private static boolean isLoop(AbstractCodeFragment statement) {
		return statement instanceof CompositeStatementObject composite && composite.isLoop();
	}

	//statements of different types without a common word in their names and without a common literal cannot be matched with replacements,
	//i.e., return result; and listener.close();, while loops of different types can, and break; has no name or literal to have in common
	protected static boolean nothingInCommon(AbstractCodeFragment statement1, AbstractCodeFragment statement2, ReplacementInfo info) {
		if(statement1.getLocationInfo().getCodeElementType().equals(statement2.getLocationInfo().getCodeElementType()) || (isLoop(statement1) && isLoop(statement2))) {
			return false;
		}
		Set<String> words1 = words(statement1.getString(), statement1.getLANG());
		Set<String> words2 = words(statement2.getString(), statement2.getLANG());
		if(onlyReceiverInCommon(statement1, statement2, words1, words2)) {
			return true;
		}
		if(words1.isEmpty() || words2.isEmpty() || !Collections.disjoint(words1, words2)) {
			return false;
		}
		//the parameters are replaced with the arguments of the call in the code of an extracted or inlined operation
		Set<String> argumentizedWords1 = words(info.getArgumentizedString1(), statement1.getLANG());
		Set<String> argumentizedWords2 = words(info.getArgumentizedString2(), statement2.getLANG());
		return Collections.disjoint(words1, argumentizedWords2) && Collections.disjoint(argumentizedWords1, words2) &&
				Collections.disjoint(argumentizedWords1, argumentizedWords2);
	}

	//the value of a body or a block is a variable, and the value of the other one is the initializer of the variable,
	//i.e., { let doubled = x * 2; doubled } -> { x * 2 } in Rust, or { val doubled = x * 2; return doubled } -> = x * 2 in Kotlin
	protected static Replacement valueReplacedWithInitializer(AbstractCodeFragment statement1, AbstractCodeFragment statement2, UMLOperationBodyMapper mapper) {
		if(!isValueExpression(statement1) && !isValueExpression(statement2)) {
			return null;
		}
		String value1 = value(statement1);
		String value2 = value(statement2);
		if(value1 == null || value2 == null || value1.equals(value2) ||
				(!isInitializerOfVariable(value2, value1, statement1, mapper.getContainer1()) && !isInitializerOfVariable(value1, value2, statement2, mapper.getContainer2()))) {
			return null;
		}
		return new Replacement(value1, value2, ReplacementType.VARIABLE_DECLARATION_INITIALIZER);
	}

	//the expression that is the value of a function, a lambda or a block
	private static boolean isValueExpression(AbstractCodeFragment fragment) {
		CodeElementType type = fragment.getLocationInfo().getCodeElementType();
		return type.equals(CodeElementType.FUNCTION_INITIALIZER_EXPRESSION) || type.equals(CodeElementType.LAMBDA_EXPRESSION_BODY) || type.equals(CodeElementType.BLOCK_TAIL_EXPRESSION);
	}

	private static String value(AbstractCodeFragment fragment) {
		Constants LANG = fragment.getLANG();
		String s = fragment.getString();
		if(!isValueExpression(fragment)) {
			if(!s.startsWith(LANG.RETURN_SPACE)) {
				return null;
			}
			s = s.substring(LANG.RETURN_SPACE.length());
		}
		return s.endsWith(LANG.STATEMENT_TERMINATION) ? s.substring(0, s.length() - LANG.STATEMENT_TERMINATION.length()) : s;
	}

	private static boolean isInitializerOfVariable(String initializer, String variable, AbstractCodeFragment fragment, VariableDeclarationContainer container) {
		if(fragment.getVariables().size() != 1 || !fragment.getVariables().get(0).getString().equals(variable)) {
			return false;
		}
		VariableDeclaration lastDeclaration = lastDeclarationInScope(variable, fragment, container);
		return lastDeclaration != null && lastDeclaration.getInitializer() != null && lastDeclaration.getInitializer().getString().equals(initializer) &&
				!isChanged(lastDeclaration, fragment);
	}

	private static VariableDeclaration lastDeclarationInScope(String variable, AbstractCodeFragment fragment, VariableDeclarationContainer container) {
		VariableDeclaration lastDeclaration = null;
		for(VariableDeclaration declaration : container.getVariableDeclarationsInScope(fragment.getLocationInfo())) {
			if(declaration.getVariableName().equals(variable)) {
				lastDeclaration = declaration;
			}
		}
		return lastDeclaration;
	}

	//a mutable Rust variable starting with an empty value is filled later, so the same empty value in another statement is not related to the variable,
	//i.e., let mut ret = Vec::new(); and None => (None, Vec::new(), None, None) (nushell b6671f5c)
	protected static boolean isFilledLater(VariableDeclaration declaration, Constants LANG) {
		AbstractExpression initializer = declaration.getInitializer();
		return LANG.equals(Constants.RUST) && !declaration.isFinal() && initializer.getVariables().isEmpty() && initializer.getMethodInvocations().size() == 1 &&
				initializer.getMethodInvocations().get(0).arguments().isEmpty() && initializer.invocationCoveringEntireFragment() != null;
	}

	//the value of the variable is no longer its initializer, i.e., { let mut res = Vec::new(); for arg in argv { res.push(arg); } res } (nushell b6671f5c)
	private static boolean isChanged(VariableDeclaration declaration, AbstractCodeFragment value) {
		//a Rust variable can be changed only if it is declared as mutable
		if(value.getLANG().equals(Constants.RUST)) {
			return !declaration.isFinal();
		}
		//a statement starting with the variable changes it, i.e., list.add(x), sum += x, or array[0] = x
		Pattern variableAtStart = Pattern.compile(Pattern.quote(declaration.getVariableName()) + "(?!\\w)");
		for(AbstractCodeFragment statement : declaration.getStatementsInScopeUsingVariable()) {
			if(statement instanceof StatementObject && variableAtStart.matcher(statement.getString()).lookingAt()) {
				return true;
			}
		}
		return false;
	}

	//the call that is the value of a function, a lambda or a block is followed by other statements, and its error is returned early,
	//i.e., Self::new(display, config) -> let mut window_context = Self::new(display, config)?; (alacritty 2f097dac), or self.flush() -> self.flush()?; (nushell 85aae22d)
	protected static boolean valueKeptInStatement(AbstractCodeFragment statement1, AbstractCodeFragment statement2, String s1, String s2) {
		if(isValueExpression(statement1) == isValueExpression(statement2)) {
			return false;
		}
		return isValueExpression(statement1) ? isValueOfStatement(statement1, s1, statement2, s2) : isValueOfStatement(statement2, s2, statement1, s1);
	}

	private static boolean isValueOfStatement(AbstractCodeFragment value, String valueString, AbstractCodeFragment statement, String statementString) {
		if(value.getMethodInvocations().isEmpty() && value.getCreations().isEmpty()) {
			return false;
		}
		String expression = statement.getVariableDeclarations().size() == 1 ? assignedExpression(statementString, statement.getLANG()) : statementString;
		return (valueString + Constants.RUST_TRY + statement.getLANG().STATEMENT_TERMINATION).equals(expression);
	}

	//two tail expressions with the same text, a common word in their names, a common literal, or a renamed variable, whose declarations are mapped,
	//unlike "" and "\n│$referenceLine" (leakcanary 50b3d175), or GetPriorityClass(handle) and Ok(()) of two unsafe blocks (nushell b6671f5c)
	protected static boolean somethingInCommon(AbstractExpression tail1, AbstractExpression tail2, Set<AbstractCodeMapping> mappings) {
		if(tail1.getString().equals(tail2.getString()) || !Collections.disjoint(words(tail1.getString(), tail1.getLANG()), words(tail2.getString(), tail2.getLANG()))) {
			return true;
		}
		for(AbstractCodeMapping mapping : mappings) {
			if(usesVariableDeclaredIn(tail1, mapping.getFragment1()) && usesVariableDeclaredIn(tail2, mapping.getFragment2())) {
				return true;
			}
		}
		return false;
	}

	//a variable of the tail expression is initialized with a variable of the other one, i.e., Ok(terminals) -> handles.into_iter().map(...).collect()
	//with let mut terminals = Vec::with_capacity(handles.len()); (opencode 9b860751)
	protected static boolean usesVariableInitializedWith(AbstractExpression tail, AbstractExpression otherTail, VariableDeclarationContainer container) {
		Set<String> otherVariables = convertToStringSet(otherTail.getVariables());
		for(LeafExpression variable : tail.getVariables()) {
			VariableDeclaration declaration = lastDeclarationInScope(variable.getString(), tail, container);
			if(declaration != null && declaration.getInitializer() != null &&
					!Collections.disjoint(convertToStringSet(declaration.getInitializer().getVariables()), otherVariables)) {
				return true;
			}
		}
		return false;
	}

	//the variables declared in the body of a composite statement are not declared by the composite statement itself
	private static boolean usesVariableDeclaredIn(AbstractExpression tail, AbstractCodeFragment statement) {
		for(VariableDeclaration declaration : statement.getVariableDeclarations()) {
			for(LeafExpression variable : tail.getVariables()) {
				if(variable.getString().equals(declaration.getVariableName())) {
					return true;
				}
			}
		}
		return false;
	}

	//a variable changed many times is changed by a local variable and an unrelated call, i.e., days += leapDays; and days += start.get(Calendar.DAY_OF_YEAR); (commons-lang 4f514d5e)
	protected static boolean onlyChangedVariableInCommon(AbstractCodeFragment statement1, AbstractCodeFragment statement2, UMLOperationBodyMapper mapper) {
		Matcher change1 = COMPOUND_ASSIGNMENT.matcher(statement1.getString());
		Matcher change2 = COMPOUND_ASSIGNMENT.matcher(statement2.getString());
		if(!change1.matches() || !change2.matches() || !change1.group(1).equals(change2.group(1))) {
			return false;
		}
		return (variableUnrelatedToCall(change1.group(2), statement1, mapper.getContainer1(), change2.group(2), statement2) ||
				variableUnrelatedToCall(change2.group(2), statement2, mapper.getContainer2(), change1.group(2), statement1)) &&
				changedManyTimes(change1.group(1), mapper.getContainer1()) && changedManyTimes(change2.group(1), mapper.getContainer2());
	}

	private static boolean variableUnrelatedToCall(String variable, AbstractCodeFragment statement, VariableDeclarationContainer container, String call, AbstractCodeFragment otherStatement) {
		VariableDeclaration declaration = lastDeclarationInScope(variable, statement, container);
		if(declaration == null || declaration.isParameter() || otherStatement.getMethodInvocations().stream().noneMatch(invocation -> invocation.actualString().equals(call))) {
			return false;
		}
		Set<String> wordsOfCall = words(call, otherStatement.getLANG());
		return Collections.disjoint(words(variable, statement.getLANG()), wordsOfCall) &&
				(declaration.getInitializer() == null || Collections.disjoint(words(declaration.getInitializer().getString(), statement.getLANG()), wordsOfCall));
	}

	private static boolean changedManyTimes(String variable, VariableDeclarationContainer container) {
		return container.getBody() != null && container.getBody().getCompositeStatement().getLeaves().stream().map(leaf -> COMPOUND_ASSIGNMENT.matcher(leaf.getString()))
				.filter(change -> change.matches() && change.group(1).equals(variable)).count() > 1;
	}

	//different calls on the same object, i.e., throwIt.remove(); and final ExceptionInfo ei = (ExceptionInfo)throwIt.next(); (checkstyle 4e1f8ef9)
	private static boolean onlyReceiverInCommon(AbstractCodeFragment statement1, AbstractCodeFragment statement2, Set<String> words1, Set<String> words2) {
		if(statement1.getMethodInvocations().size() != 1 || statement2.getMethodInvocations().size() != 1) {
			return false;
		}
		AbstractCall call1 = statement1.getMethodInvocations().get(0);
		AbstractCall call2 = statement2.getMethodInvocations().get(0);
		if(call1.getExpression() == null || !call1.getExpression().equals(call2.getExpression()) || call1.identicalName(call2)) {
			return false;
		}
		Set<String> common = new HashSet<>(words1);
		common.retainAll(words2);
		return words(call1.getExpression(), statement1.getLANG()).containsAll(common);
	}

	protected static boolean containsMethodSignatureOfAnonymousClass(String s, Constants LANG) {
		StringAndLanguage key = new StringAndLanguage(s, LANG.ordinal());
		Boolean cached = ANONYMOUS_CLASS_SIGNATURE_CACHE.get(key);
		if(cached != null) {
			return cached;
		}
		boolean result = computeContainsMethodSignatureOfAnonymousClass(s, LANG);
		ANONYMOUS_CLASS_SIGNATURE_CACHE.put(key, result, s.length());
		return result;
	}

	private static boolean computeContainsMethodSignatureOfAnonymousClass(String s, Constants LANG) {
		String[] lines = s.split("\n");
		if(s.contains(LANG.LAMBDA_ARROW)) {
			if(lines.length > 1)
				return true;
			else if(lines.length == 1 && s.endsWith(LANG.STATEMENT_TERMINATION))
				return true;
		}
		for(String line : lines) {
			line = VariableReplacementAnalysis.prepareLine(line);
			if(Visitor.METHOD_SIGNATURE_PATTERN.matcher(line).matches()) {
				return true;
			}
		}
		return false;
	}

	//the conditionals within the operations of anonymous classes, i.e., object literals with functions, are matched by the anonymous class diffs
	private static boolean containsAnonymousClassWithOperations(AbstractCodeFragment statement) {
		for(AnonymousClassDeclarationObject anonymousClassDeclaration : statement.getAnonymousClassDeclarations()) {
			UMLAnonymousClass anonymousClass = anonymousClassDeclaration.getAnonymousClass();
			if(anonymousClass != null && !anonymousClass.getOperations().isEmpty()) {
				return true;
			}
		}
		return false;
	}

	protected static boolean containsAnonymousClass(String s) {
		String[] lines = s.split("\n");
		for(String line : lines) {
			line = VariableReplacementAnalysis.prepareLine(line);
			if(Visitor.METHOD_SIGNATURE_PATTERN.matcher(line).matches()) {
				return true;
			}
		}
		return false;
	}

	protected static boolean argumentsWithIdenticalMethodCalls(Set<String> arguments1, Set<String> arguments2,
			Set<String> variables1, Set<String> variables2) {
		int identicalMethodCalls = 0;
		if(arguments1.size() == arguments2.size()) {
			Iterator<String> it1 = arguments1.iterator();
			Iterator<String> it2 = arguments2.iterator();
			while(it1.hasNext() && it2.hasNext()) {
				String arg1 = it1.next();
				String arg2 = it2.next();
				if(arg1.contains("(") && arg2.contains("(") && arg1.contains(")") && arg2.contains(")")) {
					int indexOfOpeningParenthesis1 = arg1.indexOf("(");
					int indexOfClosingParenthesis1 = arg1.lastIndexOf(")");
					boolean openingParenthesisInsideSingleQuotes1 = ReplacementUtil.isInsideSingleQuotes(arg1, indexOfOpeningParenthesis1);
					boolean openingParenthesisInsideDoubleQuotes1 = ReplacementUtil.isInsideDoubleQuotes(arg1, indexOfOpeningParenthesis1);
					boolean closingParenthesisInsideSingleQuotes1 = ReplacementUtil.isInsideSingleQuotes(arg1, indexOfClosingParenthesis1);
					boolean closingParenthesisInsideDoubleQuotes1 = ReplacementUtil.isInsideDoubleQuotes(arg1, indexOfClosingParenthesis1);
					int indexOfOpeningParenthesis2 = arg2.indexOf("(");
					int indexOfClosingParenthesis2 = arg2.lastIndexOf(")");
					boolean openingParenthesisInsideSingleQuotes2 = ReplacementUtil.isInsideSingleQuotes(arg2, indexOfOpeningParenthesis2);
					boolean openingParenthesisInsideDoubleQuotes2 = ReplacementUtil.isInsideDoubleQuotes(arg2, indexOfOpeningParenthesis2);
					boolean closingParenthesisInsideSingleQuotes2 = ReplacementUtil.isInsideSingleQuotes(arg2, indexOfClosingParenthesis2);
					boolean closingParenthesisInsideDoubleQuotes2 = ReplacementUtil.isInsideDoubleQuotes(arg2, indexOfClosingParenthesis2);
					if(!openingParenthesisInsideSingleQuotes1 && !closingParenthesisInsideSingleQuotes1 &&
							!openingParenthesisInsideDoubleQuotes1 && !closingParenthesisInsideDoubleQuotes1 &&
							!openingParenthesisInsideSingleQuotes2 && !closingParenthesisInsideSingleQuotes2 &&
							!openingParenthesisInsideDoubleQuotes2 && !closingParenthesisInsideDoubleQuotes2) {
						String s1 = arg1.substring(0, indexOfOpeningParenthesis1);
						String s2 = arg2.substring(0, indexOfOpeningParenthesis2);
						if(s1.equals(s2) && s1.length() > 0) {
							String args1 = arg1.substring(indexOfOpeningParenthesis1+1, indexOfClosingParenthesis1);
							String args2 = arg2.substring(indexOfOpeningParenthesis2+1, indexOfClosingParenthesis2);
							if(variables1.contains(args1) && variables2.contains(args2)) {
								identicalMethodCalls++;
							}
						}
					}
				}
			}
		}
		return identicalMethodCalls == arguments1.size() && arguments1.size() > 0;
	}

	protected static boolean equalAfterParenthesisElimination(String s1, String s2, ReplacementInfo info, Constants LANG1, Constants LANG2) {
		String updatedS1 = s1.replace("(", "");
		updatedS1 = updatedS1.replace(")", "");
		String updatedS2 = s2.replace("(", "");
		updatedS2 = updatedS2.replace(")", "");
		if(updatedS1.equals(updatedS2) || updatedS1.equals(LANG1.RETURN_SPACE + updatedS2) || updatedS2.equals(LANG2.RETURN_SPACE + updatedS1)) {
			return true;
		}
		if(updatedS2.equals(updatedS1 + "\"") || updatedS2.equals("\"" + updatedS1) || updatedS2.equals("\"" + updatedS1 + "\"")) {
			return true;
		}
		String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(updatedS1, updatedS2);
		String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(updatedS1, updatedS2);
		if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty()) {
			int beginIndexS1 = updatedS1.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS1 = updatedS1.lastIndexOf(commonSuffix);
			String diff1 = beginIndexS1 > endIndexS1 ? "" :	updatedS1.substring(beginIndexS1, endIndexS1);
			int beginIndexS2 = updatedS2.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS2 = updatedS2.lastIndexOf(commonSuffix);
			String diff2 = beginIndexS2 > endIndexS2 ? "" :	updatedS2.substring(beginIndexS2, endIndexS2);
			if(diff1.isEmpty() && diff2.isBlank() && !diff2.isEmpty()) {
				return true;
			}
			if(diff2.isEmpty() && diff1.isBlank() && !diff1.isEmpty()) {
				return true;
			}
			if(LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN) && compatibleDiffs(s1, s2, info, diff1, diff2)) {
				return true;
			}
		}
		return false;
	}

	protected static boolean differOnlyInCastExpressionOrPrefixOperatorOrInfixOperand(String s1, String s2, Map<String, List<AbstractCall>> methodInvocationMap1, Map<String, List<AbstractCall>> methodInvocationMap2,
			AbstractCodeFragment fragment1, AbstractCodeFragment fragment2, List<VariableDeclaration> variableDeclarations1, List<VariableDeclaration> variableDeclarations2, ReplacementInfo info, UMLOperationBodyMapper mapper) {
		Constants LANG1 = mapper.LANG1;
		Constants LANG2 = mapper.LANG2;
		VariableDeclarationContainer container1 = mapper.getContainer1();
		VariableDeclarationContainer container2 = mapper.getContainer2();
		List<LeafExpression> infixExpressions1 = fragment1.getInfixExpressions();
		List<LeafExpression> infixExpressions2 = fragment2.getInfixExpressions();
		String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(s1, s2);
		String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
		if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty()) {
			int beginIndexS1 = s1.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS1 = s1.lastIndexOf(commonSuffix);
			String diff1 = beginIndexS1 > endIndexS1 ? "" :	s1.substring(beginIndexS1, endIndexS1);
			int beginIndexS2 = s2.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS2 = s2.lastIndexOf(commonSuffix);
			String diff2 = beginIndexS2 > endIndexS2 ? "" :	s2.substring(beginIndexS2, endIndexS2);
			if(diff1.isEmpty() && diff2.equals(LANG2.THIS_DOT)) {
				return true;
			}
			else if(diff2.isEmpty() && diff1.equals(LANG1.THIS_DOT)) {
				return true;
			}
			if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT) &&
					(differOnlyInTypeAssertion(s1, s2, fragment2) || differOnlyInTypeAssertion(s2, s1, fragment1))) {
				return true;
			}
			if(LANG1.equals(Constants.CPP) && LANG2.equals(Constants.CPP) &&
					(differOnlyInNamedCast(s1, s2, fragment2) || differOnlyInNamedCast(s2, s1, fragment1))) {
				return true;
			}
			if(!diff1.isEmpty() && StringDistance.isNumeric(diff1) && !diff2.isEmpty() && StringDistance.isNumeric(diff2) &&
					!commonSuffix.startsWith("=") && !commonSuffix.startsWith(LANG1.ASSIGNMENT)) {
				boolean skip = false;
				List<LeafExpression> variables1 = fragment1.getVariables();
				List<LeafExpression> variables2 = fragment2.getVariables();
				if(variables1.size() > 0 && variables1.get(0).getString().startsWith(commonPrefix) && variables2.size() > 0 && variables2.get(0).getString().startsWith(commonPrefix)) {
					skip = true;
				}
				if(!skip) {
					return true;
				}
			}
			List<String> parameterNameList1 = mapper.getParameterNameList1();
			List<String> parameterNameList2 = mapper.getParameterNameList2();
			if(diff1.isEmpty() && parameterNameList2.contains(diff2)) {
				boolean skip = false;
				for(Replacement r : info.getReplacements()) {
					if(parameterNameList1.contains(r.getBefore())) {
						skip = true;
					}
				}
				if(!skip)
					return true;
			}
			else if(diff2.isEmpty() && parameterNameList1.contains(diff1)) {
				boolean skip = false;
				for(Replacement r : info.getReplacements()) {
					if(parameterNameList2.contains(r.getAfter())) {
						skip = true;
					}
				}
				if(!skip)
					return true;
			}
			if(diff1.isEmpty() && (diff2.equals("+") || diff2.equals("-")) && (commonSuffix.startsWith(LANG1.ASSIGNMENT) || commonSuffix.startsWith(LANG2.ASSIGNMENT))) {
				return true;
			}
			else if(diff2.isEmpty() && (diff1.equals("+") || diff1.equals("-")) && (commonSuffix.startsWith(LANG1.ASSIGNMENT) || commonSuffix.startsWith(LANG2.ASSIGNMENT))) {
				return true;
			}
			if(!diff1.isEmpty() && !diff2.isEmpty() && diff1.equals("/") && diff2.equals("*")) {
				return true;
			}
			else if(!diff1.isEmpty() && !diff2.isEmpty() && diff1.equals("*") && diff2.equals("/")) {
				return true;
			}
			if(commonPrefix.equals("for(") && commonSuffix.equals(")") && diff1.contains(";") && diff2.contains(";")) {
				String[] expressions1 = diff1.split(";");
				String[] expressions2 = diff2.split(";");
				if(expressions1.length == expressions2.length) {
					int matches = 0;
					Set<AbstractCodeFragment> matchingVariableDeclarations1 = new LinkedHashSet<AbstractCodeFragment>();
					Set<AbstractCodeFragment> matchingVariableDeclarations2 = new LinkedHashSet<AbstractCodeFragment>();
					for(int i=0; i<expressions1.length; i++) {
						String e1 = expressions1[i].trim();
						String e2 = expressions2[i].trim();
						if(e1.equals(e2)) {
							matches++;
						}
						else if(e1.endsWith(e2)) {
							matches++;
							for(AbstractCodeFragment statement2 : info.getStatements2()) {
								if(statement2.getVariableDeclarations().size() > 0) {
									VariableDeclaration variableDeclaration = statement2.getVariableDeclarations().get(0);
									if(e2.startsWith(variableDeclaration.getVariableName() + LANG2.ASSIGNMENT) && variableDeclaration.getType() != null && e1.startsWith(variableDeclaration.getType() + " " + variableDeclaration.getVariableName() + LANG1.ASSIGNMENT)) {
										matchingVariableDeclarations2.add(statement2);
									}
								}
							}
						}
						else if(e2.endsWith(e1)) {
							matches++;
							for(AbstractCodeFragment statement1 : info.getStatements1()) {
								if(statement1.getVariableDeclarations().size() > 0) {
									VariableDeclaration variableDeclaration = statement1.getVariableDeclarations().get(0);
									if(e1.startsWith(variableDeclaration.getVariableName() + LANG1.ASSIGNMENT) && variableDeclaration.getType() != null && e2.startsWith(variableDeclaration.getType() + " " + variableDeclaration.getVariableName() + LANG2.ASSIGNMENT)) {
										matchingVariableDeclarations1.add(statement1);
									}
								}
							}
						}
						else if(e1.length() > 2 && e2.length() > 2 && e1.endsWith("++") && e2.startsWith("++")) {
							String var1 = e1.substring(0, e1.length() - 2);
							String var2 = e2.substring(2, e2.length());
							if(var1.equals(var2)) {
								matches++;
							}
						}
						else if(e1.length() > 2 && e2.length() > 2 && e2.endsWith("++") && e1.startsWith("++")) {
							String var2 = e2.substring(0, e2.length() - 2);
							String var1 = e1.substring(2, e1.length());
							if(var1.equals(var2)) {
								matches++;
							}
						}
					}
					if(matches == expressions1.length) {
						if(matchingVariableDeclarations1.size() == 1 && fragment2 instanceof CompositeStatementObject) {
							CompositeStatementObject comp2 = (CompositeStatementObject)fragment2;
							if(comp2.getExpressions().size() > 0) {
								LeafMapping leafMapping = new LeafMapping(matchingVariableDeclarations1.iterator().next(), comp2.getExpressions().get(0), container1, container2);
								info.addSubExpressionMapping(leafMapping);
							}
						}
						if(matchingVariableDeclarations2.size() == 1 && fragment1 instanceof CompositeStatementObject) {
							CompositeStatementObject comp1 = (CompositeStatementObject)fragment1;
							if(comp1.getExpressions().size() > 0) {
								LeafMapping leafMapping = new LeafMapping(comp1.getExpressions().get(0), matchingVariableDeclarations2.iterator().next(), container1, container2);
								info.addSubExpressionMapping(leafMapping);
							}
						}
						return true;
					}
				}
			}
			if(!diff1.isEmpty() && !diff2.isEmpty() && diff1.length() > 2 && diff2.length() > 2 && diff1.endsWith("++") && diff2.startsWith("++")) {
				String var1 = diff1.substring(0, diff1.length() - 2);
				String var2 = diff2.substring(2, diff2.length());
				if(var1.equals(var2)) {
					return true;
				}
				for(Replacement r : info.getReplacements()) {
					if(r.getBefore().equals(var1) && r.getAfter().equals(var2)) {
						return true;
					}
				}
			}
			else if(!diff1.isEmpty() && !diff2.isEmpty() && diff1.length() > 2 && diff2.length() > 2 && diff2.endsWith("++") && diff1.startsWith("++")) {
				String var2 = diff2.substring(0, diff2.length() - 2);
				String var1 = diff1.substring(2, diff1.length());
				if(var1.equals(var2)) {
					return true;
				}
				for(Replacement r : info.getReplacements()) {
					if(r.getBefore().equals(var1) && r.getAfter().equals(var2)) {
						return true;
					}
				}
			}
			if(cast(diff1, diff2)) {
				for(Replacement r : info.getReplacements()) {
					if(r.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_ARRAY_ACCESS) && s2.startsWith(r.getAfter() + LANG2.ASSIGNMENT)) {
						if(variableDeclarations1.size() == 0 && !r.getBefore().contains("[") && !r.getBefore().contains("]")) {
							if(r.getAfter().contains("[") && r.getAfter().contains("]") && variableDeclarations2.size() == 0) {
								String arrayName = r.getAfter().substring(0, r.getAfter().indexOf("["));
								for(AbstractCodeFragment statement2 : info.getStatements2()) {
									if(statement2.getVariableDeclarations().size() > 0 && statement2.getVariableDeclarations().get(0).getVariableName().equals(arrayName)) {
										return false;
									}
								}
							}
						}
						else if(variableDeclarations2.size() == 0 && !r.getAfter().contains("[") && !r.getAfter().contains("]")) {
							if(r.getBefore().contains("[") && r.getBefore().contains("]") && variableDeclarations1.size() == 0) {
								String arrayName = r.getBefore().substring(0, r.getBefore().indexOf("["));
								for(AbstractCodeFragment statement1 : info.getStatements1()) {
									if(statement1.getVariableDeclarations().size() > 0 && statement1.getVariableDeclarations().get(0).getVariableName().equals(arrayName)) {
										return false;
									}
								}
							}
						}
					}
				}
				return true;
			}
			if(cast(diff2, diff1)) {
				for(Replacement r : info.getReplacements()) {
					if(r.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_ARRAY_ACCESS) && s2.startsWith(r.getAfter() + LANG2.ASSIGNMENT)) {
						if(variableDeclarations1.size() == 0 && !r.getBefore().contains("[") && !r.getBefore().contains("]")) {
							if(r.getAfter().contains("[") && r.getAfter().contains("]") && variableDeclarations2.size() == 0) {
								String arrayName = r.getAfter().substring(0, r.getAfter().indexOf("["));
								for(AbstractCodeFragment statement2 : info.getStatements2()) {
									if(statement2.getVariableDeclarations().size() > 0 && statement2.getVariableDeclarations().get(0).getVariableName().equals(arrayName)) {
										return false;
									}
								}
							}
						}
						else if(variableDeclarations2.size() == 0 && !r.getAfter().contains("[") && !r.getAfter().contains("]")) {
							if(r.getBefore().contains("[") && r.getBefore().contains("]") && variableDeclarations1.size() == 0) {
								String arrayName = r.getBefore().substring(0, r.getBefore().indexOf("["));
								for(AbstractCodeFragment statement1 : info.getStatements1()) {
									if(statement1.getVariableDeclarations().size() > 0 && statement1.getVariableDeclarations().get(0).getVariableName().equals(arrayName)) {
										return false;
									}
								}
							}
						}
					}
				}
				return true;
			}
			if(diff1.isEmpty()) {
				if(diff2.equals(LANG2.NOT) || diff2.equals("~")) {
					Replacement r = new Replacement(s1, s2, ReplacementType.INVERT_CONDITIONAL);
					info.addReplacement(r);
					return true;
				}
				String operand2 = addedText(s1, s2, commonPrefix, commonSuffix);
				if(infixExpressions2.size() - infixExpressions1.size() == 1 && !operand2.isEmpty() && countOperators(operand2) == 1) {
					for(LeafExpression infixExpression : infixExpressions2) {
						String infix = infixExpression.getString();
						if(!infix.equals(operand2) && (infix.startsWith(operand2) || infix.endsWith(operand2))) {
							if(!variableDeclarationNameReplaced(variableDeclarations1, variableDeclarations2, info.getReplacements()) && !returnExpressionReplaced(s1, s2, info.getReplacements(), LANG1, LANG2)) {
								return true;
							}
						}
					}
				}
				if(variableDeclarations1.isEmpty() && variableDeclarations2.size() == 1 && variableDeclarations2.get(0).getType() != null && s1.startsWith("for(") && s2.startsWith("for(")) {
					String updatedS1 = "for(" + variableDeclarations2.get(0).getType().toString() + " " + commonSuffix;
					if(updatedS1.equals(s2)) {
						return true;
					}
				}
				if(variableDeclarations1.size() == 1 && variableDeclarations2.isEmpty() && variableDeclarations1.get(0).getType() != null && s1.startsWith("for(") && s2.startsWith("for(")) {
					String updatedS2 = "for(" + variableDeclarations1.get(0).getType().toString() + " " + commonSuffix;
					if(updatedS2.equals(s1)) {
						return true;
					}
				}
			}
			if(diff2.isEmpty()) {
				if(diff1.equals(LANG1.NOT) || diff1.equals("~")) {
					Replacement r = new Replacement(s1, s2, ReplacementType.INVERT_CONDITIONAL);
					info.addReplacement(r);
					return true;
				}
				String operand1 = addedText(s2, s1, commonPrefix, commonSuffix);
				if(infixExpressions1.size() - infixExpressions2.size() == 1 && !operand1.isEmpty() && countOperators(operand1) == 1) {
					for(LeafExpression infixExpression : infixExpressions1) {
						String infix = infixExpression.getString();
						if(!infix.equals(operand1) && (infix.startsWith(operand1) || infix.endsWith(operand1))) {
							if(!variableDeclarationNameReplaced(variableDeclarations1, variableDeclarations2, info.getReplacements()) && !returnExpressionReplaced(s1, s2, info.getReplacements(), LANG1, LANG2)) {
								return true;
							}
						}
					}
				}
			}
			for(String key1 : methodInvocationMap1.keySet()) {
				for(AbstractCall invocation1 : methodInvocationMap1.get(key1)) {
					if(invocation1.actualString().equals(diff1) && invocation1.arguments().contains(diff2) &&
							(invocation1.arguments().size() == 1 || (diff2.contains(LANG2.TERNARY_CONDITION) && diff2.contains(LANG2.TERNARY_ELSE)))) {
						if(!variableDeclarationNameReplaced(variableDeclarations1, variableDeclarations2, info.getReplacements()) && !returnExpressionReplaced(s1, s2, info.getReplacements(), LANG1, LANG2)) {
							Replacement r = new VariableReplacementWithMethodInvocation(diff1, diff2, invocation1, Direction.INVOCATION_TO_VARIABLE);
							info.addReplacement(r);
							return true;
						}
					}
				}
			}
			for(String key2 : methodInvocationMap2.keySet()) {
				for(AbstractCall invocation2 : methodInvocationMap2.get(key2)) {
					if(invocation2.actualString().equals(diff2) && invocation2.arguments().contains(diff1) &&
							(invocation2.arguments().size() == 1 || (diff1.contains(LANG1.TERNARY_CONDITION) && diff1.contains(LANG1.TERNARY_ELSE)))) {
						if(!variableDeclarationNameReplaced(variableDeclarations1, variableDeclarations2, info.getReplacements()) && !returnExpressionReplaced(s1, s2, info.getReplacements(), LANG1, LANG2)) {
							Replacement r = new VariableReplacementWithMethodInvocation(diff1, diff2, invocation2, Direction.VARIABLE_TO_INVOCATION);
							info.addReplacement(r);
							return true;
						}
					}
				}
			}
			for(LeafExpression infixExpression2 : infixExpressions2) {
				String infix = infixExpression2.getString();
				if(infix.equals(diff1) || infix.equals("(" + diff1) || infix.equals(diff1 + ")")) {
					for(Replacement r : info.getReplacements()) {
						if(diff1.contains(r.getAfter())) {
							return false;
						}
					}
					IntersectionReplacement r = new IntersectionReplacement(s1, s2, ReplacementType.CONCATENATION);
					LeafExpression infixExpression1 = null;
					for(LeafExpression expression : infixExpressions1) {
						if(expression.getString().equals(infix)) {
							infixExpression1 = expression;
							break;
						}
					}
					if(infixExpression1 != null) {
						LeafMapping leafMapping = new LeafMapping(infixExpression1, infixExpression2, container1, container2);
						r.addSubExpressionMapping(leafMapping);
						info.getReplacements().add(r);
						return true;
					}
				}
			}
		}
		return false;
	}

	//the common prefix and suffix may overlap in the shorter string, i.e., x += a.max(DAY); and x += a.max(DAY) - a.get(DAY);
	//differ in - a.get(DAY), and not in - a.get (commons-lang 4f514d5e)
	private static String addedText(String shorter, String longer, String commonPrefix, String commonSuffix) {
		if(longer.length() <= shorter.length()) {
			return "";
		}
		int suffixLength = Math.min(commonSuffix.length(), shorter.length() - commonPrefix.length());
		return longer.substring(commonPrefix.length(), longer.length() - suffixLength);
	}

	private static int countOperators(String input) {
		int count = 0;
		for(int i=0; i<input.length(); i++) {
			char c = input.charAt(i);
			if(c == '+' || c == '-') {
				count++;
			}
		}
		return count;
	}

	private static boolean returnExpressionReplaced(String s1, String s2, Set<Replacement> replacements, Constants LANG1, Constants LANG2) {
		if(s1.startsWith(LANG1.RETURN_SPACE) && s2.startsWith(LANG2.RETURN_SPACE)) {
			for(Replacement r : replacements) {
				if(s1.equals(LANG1.RETURN_SPACE + r.getAfter() + LANG1.STATEMENT_TERMINATION) || s2.equals(LANG2.RETURN_SPACE + r.getAfter() + LANG2.STATEMENT_TERMINATION)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean variableDeclarationNameReplaced(List<VariableDeclaration> variableDeclarations1, List<VariableDeclaration> variableDeclarations2, Set<Replacement> replacements) {
		if(variableDeclarations1.size() == variableDeclarations2.size() && variableDeclarations1.size() == 1) {
			VariableDeclaration declaration1 = variableDeclarations1.get(0);
			VariableDeclaration declaration2 = variableDeclarations2.get(0);
			for(Replacement r : replacements) {
				if(r.getBefore().equals(declaration1.getVariableName()) && r.getAfter().equals(declaration2.getVariableName())) {
					return true;
				}
			}
		}
		return false;
	}

	//the TypeScript type assertion added to an expression, i.e., return JSON.parse(s); -> return JSON.parse(s) as Strategy;
	private static boolean differOnlyInTypeAssertion(String s1, String s2, AbstractCodeFragment fragment2) {
		for(LeafExpression cast : fragment2.getCastExpressions()) {
			String castString = cast.getString();
			int index = castString.lastIndexOf(" as ");
			if(index > 0 && s2.contains(castString)) {
				String operand = castString.substring(0, index);
				if(s2.replace(castString, operand).equals(s1)) {
					return true;
				}
			}
		}
		return false;
	}

	//the C++ named cast added to an expression, i.e., struct limit_info *lip = p; -> struct limit_info *lip = static_cast<limit_info *>(p);
	private static boolean differOnlyInNamedCast(String s1, String s2, AbstractCodeFragment fragment2) {
		for(LeafExpression cast : fragment2.getCastExpressions()) {
			String castString = cast.getString();
			if(NAMED_CAST.matcher(castString).lookingAt() && castString.endsWith(")") && s2.contains(castString)) {
				int open = castString.indexOf("(", castString.indexOf(">"));
				if(open > 0) {
					String operand = castString.substring(open + 1, castString.length() - 1);
					if(s2.replace(castString, operand).equals(s1)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static final Pattern NAMED_CAST = Pattern.compile("(static|dynamic|const|reinterpret)_cast\\s*<");

	private static boolean cast(String diff1, String diff2) {
		return (diff1.isEmpty() && diff2.startsWith("(") && diff2.endsWith(")")) || diff2.equals("(" + diff1 + ")");
	}

	protected static boolean differOnlyInThrow(String s1, String s2, Constants LANG1, Constants LANG2) {
		return differOnlyInPrefix(s1, s2, "", LANG1.THROW_SPACE, LANG2.THROW_SPACE);
	}

	protected static boolean differOnlyInFinalModifier(String s1, String s2, List<VariableDeclaration> variableDeclarations1, List<VariableDeclaration> variableDeclarations2, ReplacementInfo replacementInfo) {
		return differOnlyInPrefix(s1, s2, "for(", "for(final ", "for(final ") ||
				differOnlyInPrefix(s1, s2, "catch(", "catch(final ", "catch(final ") ||
				variableDeclarationDifferInFinalModifer(s1, s2, variableDeclarations1, variableDeclarations2, replacementInfo) ||
				catchDifferInFinalModifierAndExceptionName(s1, s2, variableDeclarations1, variableDeclarations2, replacementInfo) ||
				enhancedForDifferInFinalModifierAndFormalParameterName(s1, s2, variableDeclarations1, variableDeclarations2, replacementInfo);
	}

	protected static boolean differOnlyInPatternInstanceExpressions(String s1, String s2, AbstractCodeFragment statement1, AbstractCodeFragment statement2, ReplacementInfo replacementInfo) {
		if(statement1.getInstanceofExpressions().size() > 0 && statement2.getPatternInstanceofExpressions().size() > 0 &&
				statement1.getInstanceofExpressions().size() == statement2.getPatternInstanceofExpressions().size()) {
			String tmp = new String(s1);
			Set<Replacement> replacements = new LinkedHashSet<>();
			for(int i=0; i<statement1.getInstanceofExpressions().size(); i++) {
				LeafExpression expr1 = statement1.getInstanceofExpressions().get(i);
				LeafExpression expr2 = statement2.getPatternInstanceofExpressions().get(i);
				tmp = ReplacementUtil.performReplacement(tmp, expr1.getString(), expr2.getString());
				Replacement r = new Replacement(expr1.getString(), expr2.getString(), ReplacementType.PATTERN_INSTANCE);
				replacements.add(r);
			}
			if(tmp.equals(s2)) {
				replacementInfo.addReplacements(replacements);
				return true;
			}
		}
		return false;
	}

	//the declaration keywords of JavaScript/TypeScript, i.e., let data = req.body; and const data = req.body;
	private static final List<String> DECLARATION_KEYWORDS = List.of("var ", "let ", "const ");

	private static boolean variableDeclarationDifferInFinalModifer(String s1, String s2, List<VariableDeclaration> variableDeclarations1, List<VariableDeclaration> variableDeclarations2, ReplacementInfo replacementInfo) {
		if(differOnlyInPrefix(s1, s2, "", "final ", "final ") ||
				(differOnlyInDeclarationKeyword(s1, s2) && !reassignedWithOriginalInitializer(variableDeclarations1, replacementInfo))) {
			if(variableDeclarations1.size() > 0 && variableDeclarations1.size() == variableDeclarations2.size()) {
				VariableDeclaration v1 = variableDeclarations1.get(0);
				VariableDeclaration v2 = variableDeclarations2.get(0);
				if(v1.getType().equals(v2.getType())) {
					return true;
				}
			}
		}
		return false;
	}

	//the declaration is split into a declaration with another initializer and a later assignment of the original initializer,
	//i.e., const startFloor = resolvedFloor; and let startFloor = preferredStartFloor; ... startFloor = resolvedFloor;
	private static boolean reassignedWithOriginalInitializer(List<VariableDeclaration> variableDeclarations1, ReplacementInfo replacementInfo) {
		if(variableDeclarations1.size() == 1 && variableDeclarations1.get(0).getInitializer() != null && !replacementInfo.getReplacements().isEmpty()) {
			VariableDeclaration declaration = variableDeclarations1.get(0);
			String assignment = declaration.getVariableName() + " = " + declaration.getInitializer().getString() + ";";
			for(AbstractCodeFragment statement : replacementInfo.getStatements2()) {
				if(statement.getString().strip().equals(assignment)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean differOnlyInDeclarationKeyword(String s1, String s2) {
		for(String keyword1 : DECLARATION_KEYWORDS) {
			for(String keyword2 : DECLARATION_KEYWORDS) {
				if(!keyword1.equals(keyword2) && s1.startsWith(keyword1) && s2.startsWith(keyword2) &&
						s1.substring(keyword1.length()).equals(s2.substring(keyword2.length()))) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean enhancedForDifferInFinalModifierAndFormalParameterName(String s1, String s2, List<VariableDeclaration> variableDeclarations1, List<VariableDeclaration> variableDeclarations2, ReplacementInfo replacementInfo) {
		if(s1.startsWith("for(") && s2.startsWith("for(")) {
			if(variableDeclarations1.size() > 0 && variableDeclarations1.size() == variableDeclarations2.size()) {
				VariableDeclaration v1 = variableDeclarations1.get(0);
				VariableDeclaration v2 = variableDeclarations2.get(0);
				if(v1.getType().equals(v2.getType())) {
					if(s1.startsWith("for(final ") && s2.startsWith("for(")) {
						String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
						String constructedS1 = "for(final " + v1.getVariableName() + commonSuffix;
						String constructedS2 = "for(" + v2.getVariableName() + commonSuffix;
						if(constructedS1.equals(s1) && constructedS2.equals(s2)) {
							return true;
						}
					}
					else if(s1.startsWith("for(") && s2.startsWith("for(final ")) {
						String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
						String constructedS1 = "for(" + v1.getVariableName() + commonSuffix;
						String constructedS2 = "for(final " + v2.getVariableName() + commonSuffix;
						if(constructedS1.equals(s1) && constructedS2.equals(s2)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private static boolean catchDifferInFinalModifierAndExceptionName(String s1, String s2, List<VariableDeclaration> variableDeclarations1, List<VariableDeclaration> variableDeclarations2, ReplacementInfo replacementInfo) {
		if(s1.startsWith("catch(") && s2.startsWith("catch(")) {
			if(variableDeclarations1.size() > 0 && variableDeclarations1.size() == variableDeclarations2.size()) {
				VariableDeclaration v1 = variableDeclarations1.get(0);
				VariableDeclaration v2 = variableDeclarations2.get(0);
				if(v1.getType().equals(v2.getType())) {
					if((s1.startsWith("catch(final ") && s2.startsWith("catch(")) || (s1.startsWith("catch(") && s2.startsWith("catch(final "))) {
						if(!v1.getVariableName().equals(v2.getVariableName())) {
							Replacement r = new Replacement(v1.getVariableName(), v2.getVariableName(), ReplacementType.VARIABLE_NAME);
							replacementInfo.addReplacement(r);
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	public static boolean differOnlyInThis(String s1, String s2, Constants LANG1, Constants LANG2) {
		if(differOnlyInPrefix(s1, s2, "", LANG1.THIS_DOT, LANG2.THIS_DOT)) {
			return true;
		}
		if(s1.startsWith("(") && s1.endsWith(")") && !s2.startsWith("(") && !s2.endsWith(")")) {
			s1 = s1.substring(1, s1.length()-1);
		}
		else if(s2.startsWith("(") && s2.endsWith(")") && !s1.startsWith("(") && !s1.endsWith(")")) {
			s2 = s2.substring(1, s2.length()-1);
		}
		String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(s1, s2);
		String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
		if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty()) {
			int beginIndexS1 = s1.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS1 = s1.lastIndexOf(commonSuffix);
			String diff1 = beginIndexS1 > endIndexS1 ? "" :	s1.substring(beginIndexS1, endIndexS1);
			int beginIndexS2 = s2.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS2 = s2.lastIndexOf(commonSuffix);
			String diff2 = beginIndexS2 > endIndexS2 ? "" :	s2.substring(beginIndexS2, endIndexS2);
			if(diff1.isEmpty() && diff2.equals(LANG2.THIS_DOT)) {
				return true;
			}
			else if(diff2.isEmpty() && diff1.equals(LANG1.THIS_DOT)) {
				return true;
			}
			else if(diff1.isEmpty() && diff2.equals(LANG2.THIS_DOT + "_")) {
				return true;
			}
			else if(diff2.isEmpty() && diff1.equals(LANG1.THIS_DOT + "_")) {
				return true;
			}
			else if(diff1.isEmpty() && diff2.equals("!= null")) {
				return true;
			}
			else if(diff2.isEmpty() && diff1.equals("!= null")) {
				return true;
			}
			else if(diff1.isEmpty() && diff2.equals("== null")) {
				return true;
			}
			else if(diff2.isEmpty() && diff1.equals("== null")) {
				return true;
			}
			else if(diff1.isEmpty() && diff2.equals("!!")) {
				//not-null assertion operator is added, i.e., x -> x!!
				return true;
			}
			else if(diff2.isEmpty() && diff1.equals("!!")) {
				return true;
			}
			else if(diff1.isEmpty() && diff2.startsWith("@")) {
				return true;
			}
			else if(diff2.isEmpty() && diff1.startsWith("@")) {
				return true;
			}
			else if(diff1.isEmpty() && diff2.isBlank() && !diff2.isEmpty()) {
				return true;
			}
			else if(diff2.isEmpty() && diff1.isBlank() && !diff1.isEmpty()) {
				return true;
			}
			else if(diff1.isEmpty() && s2.startsWith(s1) && !diff2.startsWith(LANG2.TERNARY_CONDITION)) {
				return true;
			}
			else if(diff2.isEmpty() && s1.startsWith(s2) && !diff1.startsWith(LANG1.TERNARY_CONDITION)) {
				return true;
			}
			else if(!diff1.isEmpty() && !diff2.isEmpty() && diff1.strip().equals(diff2.strip())) {
				return true;
			}
			else if(diff1.isEmpty() && diff2.isEmpty() && (commonPrefix.endsWith("=") || commonPrefix.matches(".*=\\s*\\z"))) {
				return true;
			}
			else if(diff1.isEmpty() && diff2.endsWith(":") && !diff2.endsWith(" :")) {
				//check AbstractCall.makeReplacementForAllArgumentsReturned() && AbstractCall.match(UMLType returnType, String diff)
				return true;
			}
			else if(diff2.isEmpty() && diff1.endsWith(":") && !diff1.endsWith(" :")) {
				return true;
			}
			else if(diff1.isEmpty() && diff2.equals("?")) {
				return true;
			}
			else if(diff2.isEmpty() && diff1.equals("?")) {
				return true;
			}
			else if(diff1.equals("...") && diff2.equals("::")) {
				//Python-specific
				//a = np.ravel(a)[..., np.newaxis] vs. a = np.ravel(a)[:, np.newaxis]
				return true;
			}
			else if(diff1.equals("::") && diff2.equals("...")) {
				return true;
			}
			else if(diff1.equals(".") && diff2.equals("->")) {
				return true;
			}
			else if(diff1.equals("->") && diff2.equals(".")) {
				return true;
			}
			else {
				String replaceWhitespace1 = s1.replace("\s", "").replace("\n", "").replace(",", "");
				String replaceWhitespace2 = s2.replace("\s", "").replace("\n", "").replace(",", "");
				if(replaceWhitespace1.equals(replaceWhitespace2)) {
					return true;
				}
			}
		}
		if(commonSuffix.equals(s1) && commonPrefix.isEmpty()) {
			int beginIndexS2 = s2.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS2 = s2.lastIndexOf(commonSuffix);
			String diff2 = beginIndexS2 > endIndexS2 ? "" :	s2.substring(beginIndexS2, endIndexS2);
			if(diff2.equals("val ") || diff2.equals("var ") || diff2.equals("let") || diff2.equals("const")) {
				return true;
			}
		}
		else if(commonSuffix.equals(s2) && commonPrefix.isEmpty()) {
			int beginIndexS1 = s1.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS1 = s1.lastIndexOf(commonSuffix);
			String diff1 = beginIndexS1 > endIndexS1 ? "" :	s1.substring(beginIndexS1, endIndexS1);
			if(diff1.equals("val ") || diff1.equals("var ") || diff1.equals("let") || diff1.equals("const")) {
				return true;
			}
		}
		if(commonSuffix.length() > 0 && commonPrefix.isEmpty()) {
			int beginIndexS1 = s1.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS1 = s1.lastIndexOf(commonSuffix);
			String diff1 = beginIndexS1 > endIndexS1 ? "" :	s1.substring(beginIndexS1, endIndexS1);
			int beginIndexS2 = s2.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS2 = s2.lastIndexOf(commonSuffix);
			String diff2 = beginIndexS2 > endIndexS2 ? "" :	s2.substring(beginIndexS2, endIndexS2);
			if(diff1.equals("auto") && diff2.equals("const auto&")) {
				return true;
			}
			else if(diff1.equals("const auto&") && diff2.equals("auto")) {
				return true;
			}
		}
		if((s1.contains("+=") && s2.contains("+=")) || (s1.contains("-=") && s2.contains("-="))) {
			if(s1.equals(commonPrefix + LANG1.STATEMENT_TERMINATION) && commonSuffix.equals(LANG1.STATEMENT_TERMINATION)) {
				return true;
			}
			else if(s2.equals(commonPrefix + LANG2.STATEMENT_TERMINATION) && commonSuffix.equals(LANG2.STATEMENT_TERMINATION)) {
				return true;
			}
		}
		return false;
	}

	protected static boolean differOnlyInDefaultInitializer(String s1, String s2, List<VariableDeclaration> variableDeclarations1, List<VariableDeclaration> variableDeclarations2,
			AbstractCodeFragment statement1, AbstractCodeFragment statement2, UMLAbstractClassDiff classDiff) {
		if(variableDeclarations1.size() > 0 && variableDeclarations1.toString().equals(variableDeclarations2.toString())) {
			Constants LANG1 = PathFileUtils.getLang(variableDeclarations1.get(0).getLocationInfo().getFilePath());
			Constants LANG2 = PathFileUtils.getLang(variableDeclarations2.get(0).getLocationInfo().getFilePath());
			StringBuilder tmpS1 = new StringBuilder();
			StringBuilder tmpS2 = new StringBuilder();
			int defaultInitializers = 0;
			for(int i=0; i<variableDeclarations1.size(); i++) {
				VariableDeclaration variableDeclaration1 = variableDeclarations1.get(i);
				tmpS1.append(variableDeclarationAsString(variableDeclaration1));
				VariableDeclaration variableDeclaration2 = variableDeclarations2.get(i);
				tmpS2.append(variableDeclarationAsString(variableDeclaration2));
				if(i < variableDeclarations1.size()-1) {
					tmpS1.append(", ");
					tmpS2.append(", ");
				}
				if(variableDeclaration1.getInitializer() == null && variableDeclaration2.getInitializer() != null &&
						(variableDeclaration2.getInitializer().getExpression().equals(LANG2.NULL) ||
						variableDeclaration2.getInitializer().getExpression().equals("0") ||
						variableDeclaration2.getInitializer().getExpression().equals(LANG2.FALSE) ||
						numberLiteralInitializer(variableDeclaration2))) {
					defaultInitializers++;
				}
				else if(variableDeclaration2.getInitializer() == null && variableDeclaration1.getInitializer() != null &&
						(variableDeclaration1.getInitializer().getExpression().equals(LANG1.NULL) ||
						variableDeclaration1.getInitializer().getExpression().equals("0") ||
						variableDeclaration1.getInitializer().getExpression().equals(LANG1.FALSE) ||
						numberLiteralInitializer(variableDeclaration1))) {
					defaultInitializers++;
				}
			}
			tmpS1.append(LANG1.STATEMENT_TERMINATION);
			tmpS2.append(LANG2.STATEMENT_TERMINATION);
			if(s1.equals(tmpS1.toString()) && s2.equals(tmpS2.toString()) && defaultInitializers == variableDeclarations1.size()) {
				return true;
			}
		}
		String string1 = statement1.getString();
		String string2 = statement2.getString();
		Constants LANG1 = statement1.getLANG();
		Constants LANG2 = statement2.getLANG();
		if(string1.contains(LANG1.ASSIGNMENT) && string2.contains(LANG2.ASSIGNMENT) && LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT)) {
			String variableName1 = string1.substring(0, string1.indexOf(LANG1.ASSIGNMENT));
			String variableName2 = string2.substring(0, string2.indexOf(LANG2.ASSIGNMENT));
			if(variableName1.equals(variableName2) && variableName1.contains(".")) {
				return true;
			}
			//the same attribute renamed by the class, i.e., this._filter = opts.filter || null; and this.filter = opts.filter; for _filter renamed to filter (matrix-js-sdk 17dc1bda event-timeline-set.js)
			if(variableName1.startsWith(LANG1.THIS_DOT) && variableName2.startsWith(LANG2.THIS_DOT) &&
					renamedAttribute(variableName1.substring(LANG1.THIS_DOT.length()), variableName2.substring(LANG2.THIS_DOT.length()), classDiff)) {
				return true;
			}
		}
		return false;
	}

	private static String withoutLeadingUnderscore(String name) {
		return name.startsWith("_") ? name.substring(1) : name;
	}

	//the attribute whose leading underscore, the JavaScript private marker, became a modifier, i.e., _filter and private filter,
	//as only the original class has the first name and only the next class has the second one (the removed and added attributes are not known yet when the operation bodies are mapped)
	private static boolean renamedAttribute(String attributeName1, String attributeName2, UMLAbstractClassDiff classDiff) {
		if(classDiff == null || attributeName1.equals(attributeName2))
			return false;
		if(!withoutLeadingUnderscore(attributeName1).equals(withoutLeadingUnderscore(attributeName2)))
			return false;
		List<UMLAttribute> attributes1 = classDiff.getOriginalClass().getAttributes();
		List<UMLAttribute> attributes2 = classDiff.getNextClass().getAttributes();
		return attributes1.stream().anyMatch(a -> a.getName().equals(attributeName1)) && attributes2.stream().noneMatch(a -> a.getName().equals(attributeName1)) &&
				attributes2.stream().anyMatch(a -> a.getName().equals(attributeName2)) && attributes1.stream().noneMatch(a -> a.getName().equals(attributeName2));
	}

	private static boolean numberLiteralInitializer(VariableDeclaration variableDeclaration) {
		return variableDeclaration.getInitializer().getNumberLiterals().size() > 0 && variableDeclaration.getInitializer().getExpression().equals(variableDeclaration.getInitializer().getNumberLiterals().get(0).getString());
	}

	private static String variableDeclarationAsString(VariableDeclaration variableDeclaration) {
		Constants LANG = PathFileUtils.getLang(variableDeclaration.getLocationInfo().getFilePath());
		StringBuilder sb = new StringBuilder();
		sb.append(variableDeclaration.getType());
		sb.append(" ");
		sb.append(variableDeclaration.getVariableName());
		if(variableDeclaration.getInitializer() != null) {
			sb.append(LANG.ASSIGNMENT).append(variableDeclaration.getInitializer());
		}
		return sb.toString();
	}

	private static boolean differOnlyInPrefix(String s1, String s2, String prefixWithout, String prefixWith1, String prefixWith2) {
		if(s1.startsWith(prefixWithout) && s2.startsWith(prefixWith2)) {
			String suffix1 = s1.substring(prefixWithout.length(), s1.length());
			String suffix2 = s2.substring(prefixWith2.length(), s2.length());
			if(suffix1.equals(suffix2)) {
				return true;
			}
		}
		if(s1.startsWith(prefixWith1) && s2.startsWith(prefixWithout)) {
			String suffix1 = s1.substring(prefixWith1.length(), s1.length());
			String suffix2 = s2.substring(prefixWithout.length(), s2.length());
			if(suffix1.equals(suffix2)) {
				return true;
			}
		}
		return false;
	}

	protected static boolean identicalVariableDeclarationsWithDifferentNames(String s1, String s2, List<VariableDeclaration> variableDeclarations1, List<VariableDeclaration> variableDeclarations2, ReplacementInfo replacementInfo) {
		if(variableDeclarations1.size() == variableDeclarations2.size() && variableDeclarations1.size() == 1) {
			VariableDeclaration declaration1 = variableDeclarations1.get(0);
			VariableDeclaration declaration2 = variableDeclarations2.get(0);
			if(!declaration1.getVariableName().equals(declaration2.getVariableName())) {
				String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
				String composedString1 = null;
				String composedString2 = null;
				if(s1.startsWith("catch(final ") && s2.startsWith("catch(final ") && declaration1.equalType(declaration2)) {
					composedString1 = "catch(final " + declaration1.getVariableName() + ")";
					composedString2 = "catch(final " + declaration2.getVariableName() + ")";
				}
				else if(s1.startsWith("catch(") && s2.startsWith("catch(") && declaration1.equalType(declaration2)) {
					composedString1 = "catch(" + declaration1.getVariableName() + ")";
					composedString2 = "catch(" + declaration2.getVariableName() + ")";
				}
				else {
					composedString1 = declaration1.getType() + " " + declaration1.getVariableName() + commonSuffix;
					composedString2 = declaration2.getType() + " " + declaration2.getVariableName() + commonSuffix;
				}
				if(s1.equals(composedString1) && s2.equals(composedString2)) {
					Replacement replacement = new Replacement(declaration1.getVariableName(), declaration2.getVariableName(), ReplacementType.VARIABLE_NAME);
					replacementInfo.addReplacement(replacement);
					return true;
				}
				if(s1.startsWith("catch(") && s2.startsWith("catch(") && !declaration1.equalType(declaration2)) {
					boolean containsAnotherUnmatchedCatch1 = false;
					for(AbstractCodeFragment statement1 : replacementInfo.getStatements1()) {
						if(statement1.getString().startsWith("catch(")) {
							containsAnotherUnmatchedCatch1 = true;
							break;
						}
					}
					boolean containsAnotherUnmatchedCatch2 = false;
					for(AbstractCodeFragment statement2 : replacementInfo.getStatements2()) {
						if(statement2.getString().startsWith("catch(")) {
							containsAnotherUnmatchedCatch2 = true;
							break;
						}
					}
					if(!containsAnotherUnmatchedCatch1 && !containsAnotherUnmatchedCatch2) {
						if(!declaration1.getVariableName().equals(declaration2.getVariableName())) {
							Replacement replacement = new Replacement(declaration1.getVariableName(), declaration2.getVariableName(), ReplacementType.VARIABLE_NAME);
							replacementInfo.addReplacement(replacement);
						}
						Replacement replacement = new Replacement(declaration1.getType().toString(), declaration2.getType().toString(), ReplacementType.TYPE);
						replacementInfo.addReplacement(replacement);
						return true;
					}
				}
			}
			else if(declaration1.getLANG().equals(Constants.CPP) && declaration2.getLANG().equals(Constants.CPP) &&
					!declaration1.equalType(declaration2) && declaration1.equalInitializer(declaration2)) {
				Replacement replacement = new Replacement(declaration1.getType().toString(), declaration2.getType().toString(), ReplacementType.TYPE);
				replacementInfo.addReplacement(replacement);
				return true;
			}
		}
		return false;
	}

	protected static boolean oneIsVariableDeclarationTheOtherIsVariableAssignment(String s1, String s2, List<VariableDeclaration> variableDeclarations1, List<VariableDeclaration> variableDeclarations2,
			ReplacementInfo replacementInfo, Constants LANG1, Constants LANG2) {
		if(variableDeclarations1.size() > 0 && variableDeclarations2.size() > 0) {
			String name1 = variableDeclarations1.get(0).getVariableName();
			String name2 = variableDeclarations2.get(0).getVariableName();
			AbstractExpression initializer1 = variableDeclarations1.get(0).getInitializer();
			AbstractExpression initializer2 = variableDeclarations2.get(0).getInitializer();
			if(initializer1 != null && initializer2 != null && !name1.equals(name2) && !initializer1.getString().equals(initializer2.getString())) {
				return false;
			}
		}
		String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
		if(s1.contains(LANG1.ASSIGNMENT) && s2.contains(LANG2.ASSIGNMENT)) {
			if(s1.equals(commonSuffix) || s2.equals(commonSuffix)) {
				if(replacementInfo.getReplacements().size() == 2) {
					StringBuilder sb = new StringBuilder();
					int counter = 0;
					for(Replacement r : replacementInfo.getReplacements()) {
						sb.append(r.getAfter());
						if(counter == 0) {
							sb.append(LANG2.ASSIGNMENT);
						}
						else if(counter == 1) {
							sb.append(LANG2.STATEMENT_TERMINATION);
						}
						counter++;
					}
					if(commonSuffix.equals(sb.toString())) {
						return false;
					}
				}
				else if(replacementInfo.getReplacements().size() == 1 && commonSuffix.endsWith("=false;\n")) {
					StringBuilder sb = new StringBuilder();
					for(Replacement r : replacementInfo.getReplacements()) {
						sb.append(r.getAfter());
					}
					sb.append("=false;\n");
					if(commonSuffix.equals(sb.toString())) {
						return false;
					}
				}
				else if(replacementInfo.getReplacements().size() == 1 && commonSuffix.endsWith("=true;\n")) {
					StringBuilder sb = new StringBuilder();
					for(Replacement r : replacementInfo.getReplacements()) {
						sb.append(r.getAfter());
					}
					sb.append("=true;\n");
					if(commonSuffix.equals(sb.toString())) {
						return false;
					}
				}
				else {
					String prefix = null;
					if(s1.equals(commonSuffix)) {
						prefix = s2.substring(0, s2.indexOf(commonSuffix));
					}
					else {
						prefix = s1.substring(0, s1.indexOf(commonSuffix));
					}
					int numberOfSpaces = 0;
					for(int i=0; i<prefix.length(); i++) {
						if(prefix.charAt(i) == ' ') {
							numberOfSpaces++;
						}
					}
					//allow final modifier and type
					if(numberOfSpaces > 2) {
						return false;
					}
				}
				for(Replacement r : replacementInfo.getReplacements()) {
					if(variableDeclarations1.size() > 0 && r.getBefore().equals(variableDeclarations1.get(0).getVariableName())) {
						if(r.getAfter().contains("[") && r.getAfter().contains("]") && variableDeclarations2.size() == 0) {
							String arrayName = r.getAfter().substring(0, r.getAfter().indexOf("["));
							for(AbstractCodeFragment statement2 : replacementInfo.getStatements2()) {
								if(statement2.getVariableDeclarations().size() > 0 && statement2.getVariableDeclarations().get(0).getVariableName().equals(arrayName)) {
									return false;
								}
							}
						}
					}
					else if(variableDeclarations2.size() > 0 && r.getAfter().equals(variableDeclarations2.get(0).getVariableName())) {
						if(r.getBefore().contains("[") && r.getBefore().contains("]") && variableDeclarations1.size() == 0) {
							String arrayName = r.getBefore().substring(0, r.getBefore().indexOf("["));
							for(AbstractCodeFragment statement1 : replacementInfo.getStatements1()) {
								if(statement1.getVariableDeclarations().size() > 0 && statement1.getVariableDeclarations().get(0).getVariableName().equals(arrayName)) {
									return false;
								}
							}
						}
					}
				}
				return true;
			}
			if((commonSuffix.contains(LANG1.ASSIGNMENT) || commonSuffix.contains(LANG2.ASSIGNMENT)) && replacementInfo.getReplacements().size() == 0) {
				for(AbstractCodeFragment fragment1 : replacementInfo.getStatements1()) {
					for(VariableDeclaration variableDeclaration : fragment1.getVariableDeclarations()) {
						if(s1.equals(variableDeclaration.getVariableName() + "." + commonSuffix)) {
							String prefix = s2.substring(0, s2.indexOf(commonSuffix));
							int numberOfSpaces = 0;
							for(int i=0; i<prefix.length(); i++) {
								if(prefix.charAt(i) == ' ') {
									numberOfSpaces++;
								}
							}
							//allow final modifier and type
							if(numberOfSpaces <= 2) {
								return true;
							}
						}
					}
				}
				for(AbstractCodeFragment fragment2 : replacementInfo.getStatements2()) {
					for(VariableDeclaration variableDeclaration : fragment2.getVariableDeclarations()) {
						if(s2.equals(variableDeclaration.getVariableName() + "." + commonSuffix)) {
							String prefix = s1.substring(0, s1.indexOf(commonSuffix));
							int numberOfSpaces = 0;
							for(int i=0; i<prefix.length(); i++) {
								if(prefix.charAt(i) == ' ') {
									numberOfSpaces++;
								}
							}
							//allow final modifier and type
							if(numberOfSpaces <= 2) {
								return true;
							}
						}
					}
				}
			}
		}
		return false;
	}

	//the returned expression is the assigned expression, i.e., TypeMap typeMap = resolve(request); -> return resolve(request);
	protected static boolean oneIsVariableDeclarationTheOtherIsReturnStatement(String s1, String s2, List<VariableDeclaration> variableDeclarations1, List<VariableDeclaration> variableDeclarations2, ReplacementInfo replacementInfo, Constants LANG1, Constants LANG2) {
		boolean return1 = s1.startsWith(LANG1.RETURN_SPACE);
		boolean return2 = s2.startsWith(LANG2.RETURN_SPACE);
		if(return1 == return2) {
			return false;
		}
		String expression1 = return1 ? s1.substring(LANG1.RETURN_SPACE.length()) : assignedExpression(s1, LANG1);
		String expression2 = return2 ? s2.substring(LANG2.RETURN_SPACE.length()) : assignedExpression(s2, LANG2);
		if(expression1 == null || !expression1.equals(expression2)) {
			return false;
		}
		for(Replacement replacement : replacementInfo.getReplacements()) {
			if(expression2.equals(replacement.getAfter() + LANG2.STATEMENT_TERMINATION)) {
				return false;
			}
		}
		if(expression2.equals("0;\n")) {
			return variableDeclarations1.size() == 0 && variableDeclarations2.size() == 0;
		}
		return !expression2.equals("null;\n") && !expression2.equals("true;\n") && !expression2.equals("false;\n");
	}

	private static String assignedExpression(String s, Constants LANG) {
		int index = s.indexOf(LANG.ASSIGNMENT);
		return index != -1 ? s.substring(index + LANG.ASSIGNMENT.length()) : null;
	}

	//the strings differ only in the last elements of a braced initializer list, which one of them has more of, i.e., {a, b, c, 0}) and {a, b}),
	//where the different part starts with a comma and is followed by the closing brace of the list
	protected static boolean differOnlyInLastInitializerListElements(String s1, String s2) {
		if(s1.equals(s2)) {
			return false;
		}
		String longer = s1.length() > s2.length() ? s1 : s2;
		String shorter = s1.length() > s2.length() ? s2 : s1;
		String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(longer, shorter);
		String suffix = shorter.substring(commonPrefix.length());
		if(!suffix.startsWith("}") || !longer.endsWith(suffix)) {
			return false;
		}
		String elements = longer.substring(commonPrefix.length(), longer.length() - suffix.length());
		return elements.startsWith(",") && balancedBrackets(elements);
	}

	//the brackets, parentheses and braces of the code are balanced
	private static boolean balancedBrackets(String code) {
		int depth = 0;
		for(char c : code.toCharArray()) {
			if(c == '(' || c == '[' || c == '{') {
				depth++;
			}
			else if(c == ')' || c == ']' || c == '}') {
				depth--;
				if(depth < 0) {
					return false;
				}
			}
		}
		return depth == 0;
	}

	//the arguments added to the call of a variable holding a function are not split from the variable,
	//i.e., callback(); -> resolve(snapshot); with callback and resolve parameters of lambdas (webpack 07d61d99)
	private static boolean invokedVariable(Replacement replacement, String s1, String s2) {
		int characterIndex1 = s1.indexOf(replacement.getAfter()) + replacement.getAfter().length();
		int characterIndex2 = s2.indexOf(replacement.getAfter()) + replacement.getAfter().length();
		return characterIndex1 < s1.length() && s1.charAt(characterIndex1) == '(' &&
				characterIndex2 < s2.length() && s2.charAt(characterIndex2) == '(';
	}

	protected static boolean equalAfterNewArgumentAdditions(String s1, String s2, ReplacementInfo replacementInfo,
			UMLOperationBodyMapper operationBodyMapper) {
		VariableDeclarationContainer container1 = operationBodyMapper.getContainer1();
		VariableDeclarationContainer container2 = operationBodyMapper.getContainer2();
		List<String> parameterNameList1 = operationBodyMapper.getParameterNameList1();
		List<String> parameterNameList2 = operationBodyMapper.getParameterNameList2();
		UMLAbstractClassDiff classDiff = operationBodyMapper.getClassDiff();
		Optional<UMLOperationDiff> operationSignatureDiff = operationBodyMapper.getOperationSignatureDiff();
		
		Constants LANG1 = operationBodyMapper.LANG1;
		Constants LANG2 = operationBodyMapper.LANG2;
		String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(s1, s2);
		String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
		if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty() && !commonPrefix.equals(LANG1.RETURN_SPACE) && !commonPrefix.equals(LANG2.RETURN_SPACE)) {
			int beginIndexS1 = s1.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS1 = s1.lastIndexOf(commonSuffix);
			String diff1 = beginIndexS1 > endIndexS1 ? "" :	s1.substring(beginIndexS1, endIndexS1);
			int beginIndexS2 = s2.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS2 = s2.lastIndexOf(commonSuffix);
			String diff2 = beginIndexS2 > endIndexS2 ? "" :	s2.substring(beginIndexS2, endIndexS2);
			if(beginIndexS1 > endIndexS1) {
				diff2 = diff2 + commonSuffix.substring(0, beginIndexS1 - endIndexS1);
				if(diff2.charAt(diff2.length()-1) == ',') {
					diff2 = diff2.substring(0, diff2.length()-1);
				}
			}
			String characterAfterCommonPrefix = s1.equals(commonPrefix) ? "" : Character.toString(s1.charAt(commonPrefix.length())); 
			if(commonPrefix.contains(",") && commonPrefix.lastIndexOf(",") < commonPrefix.length()-1 &&
					!characterAfterCommonPrefix.equals(",") && !characterAfterCommonPrefix.equals(")")) {
				String prepend = commonPrefix.substring(commonPrefix.lastIndexOf(",")+1, commonPrefix.length());
				diff1 = prepend + diff1;
				diff2 = prepend + diff2;
			}
			//check for argument swap
			if(diff1.contains(",") && diff2.contains(",")) {
				String beforeComma1 = diff1.substring(0, diff1.indexOf(","));
				String afterComma1 = diff1.substring(diff1.indexOf(",") + 1, diff1.length());
				String beforeComma2 = diff2.substring(0, diff2.indexOf(","));
				String afterComma2 = diff2.substring(diff2.indexOf(",") + 1, diff2.length());
				if(beforeComma1.equals(afterComma2) && beforeComma2.equals(afterComma1)) {
					boolean conflictReplacement = false;
					for(Replacement r : replacementInfo.getReplacements()) {
						if(r.getAfter().equals(beforeComma2)) {
							conflictReplacement = true;
							break;
						}
					}
					if(!conflictReplacement) {
						SwapArgumentReplacement r = new SwapArgumentReplacement(beforeComma1, beforeComma2);
						replacementInfo.getReplacements().add(r);
						return true;
					}
				}
			}
			//if there is a variable replacement diff1 should be empty, otherwise diff1 should include a single variable
			if(diff1.isEmpty() ||
					(parameterNameList1.contains(diff1) && !parameterNameList2.contains(diff1) && !containsMethodSignatureOfAnonymousClass(diff2, LANG2)) ||
					(classDiff != null && classDiff.getOriginalClass().containsAttributeWithName(diff1) && !classDiff.getNextClass().containsAttributeWithName(diff1) && !containsMethodSignatureOfAnonymousClass(diff2, LANG2))) {
				List<VariableDeclaration> matchingAddedParameters = new ArrayList<VariableDeclaration>();
				List<VariableDeclaration> addedParameters = operationSignatureDiff.isPresent() ? operationSignatureDiff.get().getAddedParameters() : Collections.emptyList();
				for(VariableDeclaration addedParameter : addedParameters) {
					if(diff2.contains(addedParameter.getVariableName())) {
						matchingAddedParameters.add(addedParameter);
					}
				}
				if(matchingAddedParameters.size() > 0) {
					Replacement matchingReplacement = null;
					for(Replacement replacement : replacementInfo.getReplacements()) {
						if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) && !invokedVariable(replacement, s1, s2)) {
							List<UMLParameterDiff> parameterDiffList = operationSignatureDiff.isPresent() ? operationSignatureDiff.get().getParameterDiffList() : Collections.emptyList();
							for(UMLParameterDiff parameterDiff : parameterDiffList) {
								if(parameterDiff.isNameChanged() &&
										replacement.getBefore().equals(parameterDiff.getRemovedParameter().getVariableName()) &&
										replacement.getAfter().equals(parameterDiff.getAddedParameter().getVariableName())) {
									matchingReplacement = replacement;
									break;
								}
							}
						}
						if(matchingReplacement != null) {
							break;
						}
					}
					if(matchingReplacement != null) {
						Set<String> splitVariables = new LinkedHashSet<String>();
						splitVariables.add(matchingReplacement.getAfter());
						StringBuilder concat = new StringBuilder();
						int counter = 0;
						for(VariableDeclaration addedParameter : matchingAddedParameters) {
							splitVariables.add(addedParameter.getVariableName());
							concat.append(addedParameter.getVariableName());
							if(counter < matchingAddedParameters.size()-1) {
								concat.append(",");
							}
							counter++;
						}
						SplitVariableReplacement split = new SplitVariableReplacement(matchingReplacement.getBefore(), splitVariables);
						boolean skip = splitVariables.size() == 1 && splitVariables.contains(diff2);
						if(!split.getSplitVariables().contains(split.getBefore()) && concat.toString().equals(diff2) && !skip) {
							replacementInfo.getReplacements().remove(matchingReplacement);
							replacementInfo.getReplacements().add(split);
							return true;
						}
					}
					else if(diff1.isEmpty() && replacementInfo.getReplacements().isEmpty()) {
						Set<String> addedVariables = new LinkedHashSet<String>();
						StringBuilder concat = new StringBuilder();
						int counter = 0;
						for(VariableDeclaration addedParameter : matchingAddedParameters) {
							addedVariables.add(addedParameter.getVariableName());
							concat.append(addedParameter.getVariableName());
							if(counter < matchingAddedParameters.size()-1) {
								concat.append(",");
							}
							counter++;
						}
						if(concat.toString().equals(diff2)) {
							AddVariableReplacement r = new AddVariableReplacement(addedVariables);
							replacementInfo.getReplacements().add(r);
							return true;
						}
					}
					if(parameterNameList1.contains(diff1)) {
						Set<String> splitVariables = new LinkedHashSet<String>();
						StringBuilder concat = new StringBuilder();
						int counter = 0;
						for(VariableDeclaration addedParameter : matchingAddedParameters) {
							splitVariables.add(addedParameter.getVariableName());
							concat.append(addedParameter.getVariableName());
							if(counter < matchingAddedParameters.size()-1) {
								concat.append(",");
							}
							counter++;
						}
						SplitVariableReplacement split = new SplitVariableReplacement(diff1, splitVariables);
						if(!split.getSplitVariables().contains(split.getBefore()) && concat.toString().equals(diff2)) {
							replacementInfo.getReplacements().add(split);
							return true;
						}
					}
				}
				if(classDiff != null) {
					List<UMLAttribute> matchingAttributes = new ArrayList<UMLAttribute>();
					for(UMLAttribute attribute : classDiff.getNextClass().getAttributes()) {
						if(diff2.contains(attribute.getName())) {
							matchingAttributes.add(attribute);
						}
					}
					if(matchingAttributes.size() > 0) {
						Replacement matchingReplacement = null;
						for(Replacement replacement : replacementInfo.getReplacements()) {
							if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) && !invokedVariable(replacement, s1, s2)) {
								if(classDiff.getOriginalClass().containsAttributeWithName(replacement.getBefore()) &&
										classDiff.getNextClass().containsAttributeWithName(replacement.getAfter())) {
									matchingReplacement = replacement;
									break;
								}
							}
						}
						if(matchingReplacement != null) {
							Set<String> splitVariables = new LinkedHashSet<String>();
							splitVariables.add(matchingReplacement.getAfter());
							StringBuilder concat = new StringBuilder();
							int counter = 0;
							for(UMLAttribute attribute : matchingAttributes) {
								splitVariables.add(attribute.getName());
								concat.append(attribute.getName());
								if(counter < matchingAttributes.size()-1) {
									concat.append(",");
								}
								counter++;
							}
							SplitVariableReplacement split = new SplitVariableReplacement(matchingReplacement.getBefore(), splitVariables);
							boolean skip = splitVariables.size() == 1 && splitVariables.contains(diff2);
							if(!split.getSplitVariables().contains(split.getBefore()) && concat.toString().equals(diff2) && !skip) {
								replacementInfo.getReplacements().remove(matchingReplacement);
								replacementInfo.getReplacements().add(split);
								return true;
							}
						}
						else if(diff1.isEmpty() && replacementInfo.getReplacements().isEmpty()) {
							Set<String> addedVariables = new LinkedHashSet<String>();
							StringBuilder concat = new StringBuilder();
							int counter = 0;
							for(UMLAttribute attribute : matchingAttributes) {
								addedVariables.add(attribute.getName());
								concat.append(attribute.getName());
								if(counter < matchingAttributes.size()-1) {
									concat.append(",");
								}
								counter++;
							}
							if(concat.toString().equals(diff2)) {
								AddVariableReplacement r = new AddVariableReplacement(addedVariables);
								replacementInfo.getReplacements().add(r);
								return true;
							}
						}
						if(classDiff.getOriginalClass().containsAttributeWithName(diff1)) {
							Set<String> splitVariables = new LinkedHashSet<String>();
							StringBuilder concat = new StringBuilder();
							int counter = 0;
							for(UMLAttribute attribute : matchingAttributes) {
								splitVariables.add(attribute.getName());
								concat.append(attribute.getName());
								if(counter < matchingAttributes.size()-1) {
									concat.append(",");
								}
								counter++;
							}
							SplitVariableReplacement split = new SplitVariableReplacement(diff1, splitVariables);
							if(!split.getSplitVariables().contains(split.getBefore()) && concat.toString().equals(diff2)) {
								replacementInfo.getReplacements().add(split);
								return true;
							}
						}
					}
				}
				List<VariableDeclaration> matchingVariableDeclarations = new ArrayList<VariableDeclaration>();
				for(VariableDeclaration declaration : container2.getAllVariableDeclarations()) {
					if(diff2.contains(declaration.getVariableName())) {
						matchingVariableDeclarations.add(declaration);
					}
				}
				if(matchingVariableDeclarations.size() > 0) {
					Replacement matchingReplacement = null;
					for(Replacement replacement : replacementInfo.getReplacements()) {
						if(replacement.getType().equals(ReplacementType.VARIABLE_NAME)) {
							int indexOf1 = s1.indexOf(replacement.getAfter());
							int indexOf2 = s2.indexOf(replacement.getAfter());
							int characterIndex1 = indexOf1 + replacement.getAfter().length();
							int characterIndex2 = indexOf2 + replacement.getAfter().length();
							boolean isVariableDeclarationReplacement =
									characterIndex1 < s1.length() && (s1.charAt(characterIndex1) == '=' || s1.charAt(characterIndex1) == '.') &&
									characterIndex2 < s2.length() && (s2.charAt(characterIndex2) == '=' || s2.charAt(characterIndex2) == '.');
							boolean isCastExpression =
									indexOf1 > 0 && s1.charAt(indexOf1-1) == ')' &&
									indexOf2 > 0 && s2.charAt(indexOf2-1) == ')';
							if(!isVariableDeclarationReplacement && !isCastExpression && !invokedVariable(replacement, s1, s2) &&
									container1.getVariableDeclaration(replacement.getBefore()) != null &&
									container2.getVariableDeclaration(replacement.getAfter()) != null) {
								matchingReplacement = replacement;
								break;
							}
						}
					}
					if(matchingReplacement != null) {
						Set<String> splitVariables = new LinkedHashSet<String>();
						splitVariables.add(matchingReplacement.getAfter());
						StringBuilder concat = new StringBuilder();
						int counter = 0;
						for(VariableDeclaration declaration : matchingVariableDeclarations) {
							splitVariables.add(declaration.getVariableName());
							concat.append(declaration.getVariableName());
							if(counter < matchingVariableDeclarations.size()-1) {
								concat.append(",");
							}
							counter++;
						}
						SplitVariableReplacement split = new SplitVariableReplacement(matchingReplacement.getBefore(), splitVariables);
						boolean skip = splitVariables.size() == 1 && splitVariables.contains(diff2);
						if(!split.getSplitVariables().contains(split.getBefore()) && concat.toString().equals(diff2) && !skip) {
							replacementInfo.getReplacements().remove(matchingReplacement);
							replacementInfo.getReplacements().add(split);
							return true;
						}
					}
					else if(diff1.isEmpty() && replacementInfo.getReplacements().isEmpty()) {
						Set<String> addedVariables = new LinkedHashSet<String>();
						StringBuilder concat = new StringBuilder();
						int counter = 0;
						for(VariableDeclaration declaration : matchingVariableDeclarations) {
							addedVariables.add(declaration.getVariableName());
							concat.append(declaration.getVariableName());
							if(counter < matchingVariableDeclarations.size()-1) {
								concat.append(",");
							}
							counter++;
						}
						if(concat.toString().equals(diff2)) {
							AddVariableReplacement r = new AddVariableReplacement(addedVariables);
							replacementInfo.getReplacements().add(r);
							return true;
						}
					}
					if(container1.getVariableDeclaration(diff1) != null) {
						Set<String> splitVariables = new LinkedHashSet<String>();
						StringBuilder concat = new StringBuilder();
						int counter = 0;
						for(VariableDeclaration declaration : matchingVariableDeclarations) {
							splitVariables.add(declaration.getVariableName());
							concat.append(declaration.getVariableName());
							if(counter < matchingVariableDeclarations.size()-1) {
								concat.append(",");
							}
							counter++;
						}
						SplitVariableReplacement split = new SplitVariableReplacement(diff1, splitVariables);
						if(!split.getSplitVariables().contains(split.getBefore()) && concat.toString().equals(diff2)) {
							replacementInfo.getReplacements().add(split);
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	protected static boolean equalAfterArgumentMerge(String s1, String s2, ReplacementInfo replacementInfo, Constants LANG1, Constants LANG2) {
		Map<String, Set<Replacement>> commonVariableReplacementMap = new LinkedHashMap<String, Set<Replacement>>();
		boolean mergeFound = false;
		for(Replacement replacement : replacementInfo.getReplacements()) {
			if(replacement.getType().equals(ReplacementType.VARIABLE_NAME)) {
				String key = replacement.getAfter();
				if(commonVariableReplacementMap.containsKey(key)) {
					commonVariableReplacementMap.get(key).add(replacement);
					int index = s1.indexOf(key);
					if(index != -1) {
						if(!s1.endsWith(key) && s1.charAt(index+key.length()) == ',') {
							s1 = s1.substring(0, index) + s1.substring(index+key.length()+1, s1.length());
						}
						else if(index > 0 && s1.charAt(index-1) == ',') {
							s1 = s1.substring(0, index-1) + s1.substring(index+key.length(), s1.length());
						}
					}
				}
				else {
					Set<Replacement> replacements = new LinkedHashSet<Replacement>();
					replacements.add(replacement);
					commonVariableReplacementMap.put(key, replacements);
				}
				if(s1.equals(s2)) {
					mergeFound = true;
				}
			}
			else if(replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_ARRAY_ACCESS)) {
				String key = replacement.getAfter();
				int index = s1.indexOf(key);
				if(index != -1) {
					if(!s1.endsWith(key) && s1.charAt(index+key.length()) == ',') {
						s1 = s1.substring(0, index) + s1.substring(index+key.length()+1, s1.length());
					}
					else if(index > 0 && s1.charAt(index-1) == ',') {
						s1 = s1.substring(0, index-1) + s1.substring(index+key.length(), s1.length());
					}
					String reservedTokens1 = ReplacementUtil.keepReservedTokens(s1);
					String reservedTokens2 = ReplacementUtil.keepReservedTokens(s2);
					boolean containsArrayAccess2 = reservedTokens2.contains("([])") || reservedTokens2.contains("(.[])");
					boolean containsArrayAccess1 = reservedTokens1.contains("([])") || reservedTokens1.contains("(.[])") || reservedTokens1.contains("[]");
					if(containsArrayAccess2 && !containsArrayAccess1 &&
							reservedTokens1.contains("(") && reservedTokens1.contains(")")) {
						Set<Replacement> replacements = new LinkedHashSet<Replacement>();
						replacements.add(replacement);
						commonVariableReplacementMap.put(key, replacements);
						int indexOfOpen = s1.indexOf("(");
						int lastIndexOfClose = s1.lastIndexOf(")");
						if(indexOfOpen != -1 && lastIndexOfClose != -1 && indexOfOpen < s1.length()-1 && indexOfOpen < lastIndexOfClose) {
							String args = s1.substring(indexOfOpen + 1, lastIndexOfClose);
							if(args.contains(",")) {
								String[] arguments = args.split(",");
								for(String arg : arguments) {
									Replacement r = new Replacement(arg, key, replacement.getType());
									replacements.add(r);
								}
							}
							else {
								Replacement r = new Replacement(args, key, replacement.getType());
								replacements.add(r);
							}
							mergeFound = true;
						}
					}
				}
			}
			else if(replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_THIS_EXPRESSION)) {
				String key = replacement.getAfter();
				int index = s1.indexOf(key);
				if(index != -1) {
					if(!s1.endsWith(key) && s1.charAt(index+key.length()) == ',') {
						s1 = s1.substring(0, index) + s1.substring(index+key.length()+1, s1.length());
						String reservedTokens1 = ReplacementUtil.keepReservedTokens(s1);
						String reservedTokens2 = ReplacementUtil.keepReservedTokens(s2);
						if(compatibleReservedTokens(reservedTokens1, reservedTokens2)) {
							Set<Replacement> replacements = new LinkedHashSet<Replacement>();
							replacements.add(replacement);
							commonVariableReplacementMap.put(key, replacements);
							if(s1.contains(LANG1.ASSIGNMENT) && !s2.contains(LANG2.ASSIGNMENT) && !s1.startsWith(LANG1.RETURN_SPACE) && s2.startsWith(LANG2.RETURN_SPACE)) {
								s1 = s1.substring(s1.indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length());
								s2 = s2.substring(LANG2.RETURN_SPACE.length());
							}
							String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(s1, s2);
							String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
							if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty()) {
								int beginIndexS1 = s1.indexOf(commonPrefix) + commonPrefix.length();
								int endIndexS1 = s1.lastIndexOf(commonSuffix);
								String diff1 = beginIndexS1 > endIndexS1 ? "" :	s1.substring(beginIndexS1, endIndexS1);
								int beginIndexS2 = s2.indexOf(commonPrefix) + commonPrefix.length();
								int endIndexS2 = s2.lastIndexOf(commonSuffix);
								String diff2 = beginIndexS2 > endIndexS2 ? "" :	s2.substring(beginIndexS2, endIndexS2);
								if(!diff1.isEmpty() && !diff2.isEmpty() && diff2.equals(key)) {
									Replacement r = new Replacement(diff1, diff2, replacement.getType());
									commonVariableReplacementMap.get(key).add(r);
									mergeFound = true;
								}
							}
						}
					}
					else if(index > 0 && s1.charAt(index-1) == ',') {
						s1 = s1.substring(0, index-1) + s1.substring(index+key.length(), s1.length());
						String reservedTokens1 = ReplacementUtil.keepReservedTokens(s1);
						String reservedTokens2 = ReplacementUtil.keepReservedTokens(s2);
						if(compatibleReservedTokens(reservedTokens1, reservedTokens2)) {
							Set<Replacement> replacements = new LinkedHashSet<Replacement>();
							replacements.add(replacement);
							commonVariableReplacementMap.put(key, replacements);
							if(s1.contains(LANG1.ASSIGNMENT) && !s2.contains(LANG2.ASSIGNMENT) && !s1.startsWith(LANG1.RETURN_SPACE) && s2.startsWith(LANG2.RETURN_SPACE)) {
								s1 = s1.substring(s1.indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length());
								s2 = s2.substring(LANG2.RETURN_SPACE.length());
							}
							String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(s1, s2);
							String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
							if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty()) {
								int beginIndexS1 = s1.indexOf(commonPrefix) + commonPrefix.length();
								int endIndexS1 = s1.lastIndexOf(commonSuffix);
								String diff1 = beginIndexS1 > endIndexS1 ? "" :	s1.substring(beginIndexS1, endIndexS1);
								int beginIndexS2 = s2.indexOf(commonPrefix) + commonPrefix.length();
								int endIndexS2 = s2.lastIndexOf(commonSuffix);
								String diff2 = beginIndexS2 > endIndexS2 ? "" :	s2.substring(beginIndexS2, endIndexS2);
								if(!diff1.isEmpty() && !diff2.isEmpty() && diff2.equals(key)) {
									Replacement r = new Replacement(diff1, diff2, replacement.getType());
									commonVariableReplacementMap.get(key).add(r);
									mergeFound = true;
								}
							}
						}
					}
				}
			}
		}
		if(mergeFound) {
			for(String key : commonVariableReplacementMap.keySet()) {
				Set<Replacement> replacements = commonVariableReplacementMap.get(key);
				if(replacements.size() > 1) {
					replacementInfo.getReplacements().removeAll(replacements);
					Set<String> mergedVariables = new LinkedHashSet<String>();
					for(Replacement replacement : replacements) {
						mergedVariables.add(replacement.getBefore());
					}
					MergeVariableReplacement merge = new MergeVariableReplacement(mergedVariables, key);
					replacementInfo.getReplacements().add(merge);
				}
			}
			return true;
		}
		return false;
	}

	private static boolean compatibleReservedTokens(String reservedTokens1, String reservedTokens2) {
		if(reservedTokens1.equals(reservedTokens2)) {
			return true;
		}
		else if(reservedTokens1.contains("(") && reservedTokens2.contains("(")) {
			String s1 = reservedTokens1.substring(reservedTokens1.indexOf("("));
			String s2 = reservedTokens2.substring(reservedTokens2.indexOf("("));
			return s1.equals(s2);
		}
		return false;
	}

	protected static boolean validStatementForConcatComparison(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		Constants LANG1 = PathFileUtils.getLang(statement1.getLocationInfo().getFilePath());
		Constants LANG2 = PathFileUtils.getLang(statement2.getLocationInfo().getFilePath());
		List<VariableDeclaration> variableDeclarations1 = statement1.getVariableDeclarations();
		List<VariableDeclaration> variableDeclarations2 = statement2.getVariableDeclarations();
		if(variableDeclarations1.size() == variableDeclarations2.size()) {
			return true;
		}
		else {
			if(variableDeclarations1.size() > 0 && variableDeclarations2.size() == 0 && statement2.getString().startsWith(LANG2.RETURN_SPACE)) {
				return true;
			}
			else if(variableDeclarations1.size() == 0 && variableDeclarations2.size() > 0 && statement1.getString().startsWith(LANG1.RETURN_SPACE)) {
				return true;
			}
		}
		return false;
	}

	protected static boolean containsValidOperatorReplacements(ReplacementInfo replacementInfo, Constants LANG1, Constants LANG2) {
		String AND1 = LANG1.AND.strip();
		String OR1 = LANG1.OR.strip();
		String AND2 = LANG2.AND.strip();
		String OR2 = LANG2.OR.strip();
		List<Replacement> operatorReplacements = replacementInfo.getReplacements(ReplacementType.INFIX_OPERATOR);
		for(Replacement replacement : operatorReplacements) {
			if(replacement.getBefore().equals("==") && !replacement.getAfter().equals("!="))
				return false;
			if(replacement.getBefore().equals("!=") && !replacement.getAfter().equals("=="))
				return false;
			if(replacement.getBefore().equals(AND1) && !replacement.getAfter().equals(OR2))
				return false;
			if(replacement.getBefore().equals(OR1) && !replacement.getAfter().equals(AND2))
				return false;
		}
		return true;
	}

	//whether an operator of the condition is replaced with its inverse, i.e., && -> ||, == -> !=, < -> >=, but not when all comparisons are inverted
	//and the operator joining them remains, i.e., x == null || y == null -> x != null || y != null, where the inverse is x != null && y != null
	protected static boolean invertedOperators(ReplacementInfo replacementInfo, AbstractCodeFragment statement1, Constants LANG1, Constants LANG2) {
		String AND1 = LANG1.AND.strip();
		String OR1 = LANG1.OR.strip();
		String AND2 = LANG2.AND.strip();
		String OR2 = LANG2.OR.strip();
		Set<String> invertedComparisons = new LinkedHashSet<>();
		for(Replacement r : replacementInfo.getReplacements(ReplacementType.INFIX_OPERATOR)) {
			if((r.getBefore().equals(AND1) && r.getAfter().equals(OR2)) || (r.getBefore().equals(OR1) && r.getAfter().equals(AND2))) {
				return true;
			}
			if(r.getAfter().equals(Constants.inverseComparison(r.getBefore()))) {
				invertedComparisons.add(r.getBefore());
			}
		}
		List<String> comparisons = statement1.getInfixOperators().stream().filter(operator -> Constants.inverseComparison(operator) != null).toList();
		return !invertedComparisons.isEmpty() && !(comparisons.size() > 1 && invertedComparisons.containsAll(comparisons));
	}

	//the conditions are the same, or one is the inverse of the other, i.e., x != null -> x == null, isEmpty -> !isEmpty
	protected static boolean equalOrInvertedConditions(CompositeStatementObject statement1, CompositeStatementObject statement2, Constants LANG1, Constants LANG2) {
		if(statement1.getExpressions().size() != 1 || statement2.getExpressions().size() != 1) {
			return false;
		}
		AbstractExpression expression1 = statement1.getExpressions().get(0);
		AbstractExpression expression2 = statement2.getExpressions().get(0);
		String condition1 = expression1.getString();
		String condition2 = expression2.getString();
		if(condition1.equals(condition2) || condition1.equals(LANG1.NOT + condition2) || condition2.equals(LANG2.NOT + condition1)) {
			return true;
		}
		List<String> operators1 = expression1.getInfixOperators();
		List<String> operators2 = expression2.getInfixOperators();
		return operators1.size() == 1 && operators2.size() == 1 && operators2.get(0).equals(Constants.inverseComparison(operators1.get(0))) &&
				condition1.replace(" " + operators1.get(0) + " ", " " + operators2.get(0) + " ").equals(condition2);
	}

	//the operator joining the pieces of a string, which is << in the C++ stream insertion chains, i.e., VLOG(1) << "Compiled " << n << " configs.";
	private static String concatenationOperator(String s, Constants LANG) {
		return streamInsertionChain(s, LANG) ? STREAM_INSERTION : LANG.STRING_CONCATENATION;
	}

	private static Pattern concatenationPattern(String s, Constants LANG) {
		return streamInsertionChain(s, LANG) ? SPLIT_STREAM_INSERTION_PATTERN : SPLIT_CONCAT_STRING_PATTERN;
	}

	//whether the code is a C++ stream insertion chain, which starts with a stream, i.e., a logging or check macro call like VLOG(1) and TF_RET_CHECK(x) or std::cout,
	//and contains string literals, unlike a shift like 1 << n
	private static boolean streamInsertionChain(String s, Constants LANG) {
		if(!LANG.equals(Constants.CPP) || !s.contains(STREAM_INSERTION)) {
			return false;
		}
		String[] tokens = SPLIT_STREAM_INSERTION_PATTERN.split(s);
		if(tokens.length < 2 || !STREAM.matcher(tokens[0].strip()).matches()) {
			return false;
		}
		for(int i=1; i<tokens.length; i++) {
			if(tokens[i].strip().startsWith("\"")) {
				return true;
			}
		}
		return false;
	}

	private static final String STREAM_INSERTION = " << ";
	private static final Pattern SPLIT_STREAM_INSERTION_PATTERN = Pattern.compile("(\\s)*( << )(\\s)*");
	private static final Pattern STREAM = Pattern.compile("[A-Za-z_][\\w:]*\\(.*\\)|(std::)?(cout|cerr|clog)");

	protected static boolean commonConcat(String s1, String s2, Map<String, String> parameterToArgumentMap, ReplacementInfo info, AbstractCodeFragment statement1, AbstractCodeFragment statement2, UMLOperationBodyMapper mapper) {
		Constants LANG1 = mapper.LANG1;
		Constants LANG2 = mapper.LANG2;
		VariableDeclarationContainer container1 = mapper.getContainer1();
		VariableDeclarationContainer container2 = mapper.getContainer2();
		AbstractCall call1 = statement1.creationCoveringEntireFragment();
		ObjectCreation creationCoveringTheEntireStatement1 = call1 instanceof ObjectCreation ? (ObjectCreation)call1 : null;
		AbstractCall call2 = statement2.creationCoveringEntireFragment();
		ObjectCreation creationCoveringTheEntireStatement2 = call2 instanceof ObjectCreation ? (ObjectCreation)call2 : null;
		boolean arrayCreation1 = creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement1.isArray();
		boolean arrayCreation2 = creationCoveringTheEntireStatement2 != null && creationCoveringTheEntireStatement2.isArray();
		if(!arrayCreation1 && !arrayCreation2 && !containsMethodSignatureOfAnonymousClass(s1, LANG1) && !containsMethodSignatureOfAnonymousClass(s2, LANG2)) {
			if(s1.contains(LANG1.STRING_CONCATENATION) && s2.contains(LANG2.STRING_CONCATENATION) && statement1.getTextBlocks().size() == 0 && statement2.getTextBlocks().size() > 0) {
				boolean result = stringConcatTextBlock(s1, s2, info, statement1, statement2, container1, container2);
				if(result) {
					return true;
				}
			}
			else if(s1.contains(concatenationOperator(s1, LANG1)) && s2.contains(concatenationOperator(s2, LANG2))) {
				Set<String> tokens1 = new LinkedHashSet<String>(Arrays.asList(concatenationPattern(s1, LANG1).split(s1)));
				Set<String> tokens2 = new LinkedHashSet<String>(Arrays.asList(concatenationPattern(s2, LANG2).split(s2)));
				Set<String> intersection = new LinkedHashSet<String>();
				for(String token1 : tokens1) {
					for(String token2 : tokens2) {
						if(token1.equals(token2)) {
							intersection.add(token1);
						}
						else if(token1.equals(token2 + LANG1.STATEMENT_TERMINATION)) {
							intersection.add(token2);
						}
						else if(token2.equals(token1 + LANG2.STATEMENT_TERMINATION)) {
							intersection.add(token1);
						}
						else if(token2.endsWith("+=" + token1)) {
							intersection.add(token1);
						}
						else if(token1.endsWith("+=" + token2)) {
							intersection.add(token2);
						}
						else if(token1.endsWith(")" + LANG1.STATEMENT_TERMINATION) && token2.endsWith(LANG2.STATEMENT_TERMINATION)) {
							String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(token1, token2);
							int suffixLength1 = LANG1.STATEMENT_TERMINATION.length()+1;
							if(commonPrefix.length() == token1.length()-suffixLength1 && commonPrefix.length() == token2.length()-LANG2.STATEMENT_TERMINATION.length()) {
								intersection.add(commonPrefix);
							}
						}
						else if(token1.endsWith("," + token2)) {
							intersection.add(token2);
						}
						else if(token2.endsWith("," + token1)) {
							intersection.add(token1);
						}
						else if(token1.endsWith(token2 + ")" + LANG1.STATEMENT_TERMINATION)) {
							intersection.add(token2);
						}
						else if(token2.endsWith(token1 + ")" + LANG2.STATEMENT_TERMINATION)) {
							intersection.add(token1);
						}
					}
				}
				Set<String> filteredIntersection = new LinkedHashSet<String>();
				for(String common : intersection) {
					boolean foundInReplacements = false;
					for(Replacement r : info.getReplacements()) {
						if(r.getBefore().contains(common) || r.getAfter().contains(common)) {
							foundInReplacements = true;
							break;
						}
					}
					if(!foundInReplacements) {
						filteredIntersection.add(common);
					}
				}
				Set<LeafMapping> subExpressionMappings = new LinkedHashSet<LeafMapping>();
				for(String key : filteredIntersection) {
					if(key.endsWith(LANG1.STATEMENT_TERMINATION)) {
						key = key.substring(0, key.length()-LANG1.STATEMENT_TERMINATION.length());
					}
					else if(key.endsWith(LANG2.STATEMENT_TERMINATION)) {
						key = key.substring(0, key.length()-LANG2.STATEMENT_TERMINATION.length());
					}
					List<LeafExpression> expressions1 = statement1.findExpression(key);
					List<LeafExpression> expressions2 = statement2.findExpression(key);
					if(expressions1.size() == expressions2.size()) {
						for(int i=0; i<expressions1.size(); i++) {
							LeafMapping leafMapping = new LeafMapping(expressions1.get(i), expressions2.get(i), container1, container2);
							subExpressionMappings.add(leafMapping);
						}
					}
				}
				int size = filteredIntersection.size();
				if(mapper.getClassDiff() != null) {
					for(AbstractCall call : statement2.getMethodInvocations()) {
						for(UMLOperation operation : mapper.getClassDiff().getOriginalClass().getOperations()) {
							StatementObject returnedStatement = null;
							if((returnedStatement = operation.singleReturnStatement()) != null && call.matchesOperation(operation, mapper.getContainer1(), mapper.getClassDiff(), mapper.getModelDiff())) {
								String string = returnedStatement.getString();
								String returnedExpression = string.substring(LANG1.RETURN_SPACE.length(), string.length()-LANG1.STATEMENT_TERMINATION.length());
								if(statement1.getString().contains(returnedExpression + LANG1.STRING_CONCATENATION) || statement1.getString().contains(LANG1.STRING_CONCATENATION + returnedExpression)) {
									size++;
									break;
								}
							}
						}
					}
				}
				int threshold = Math.max(tokens1.size(), tokens2.size()) - size;
				if((size > 0 && size > threshold) || (size > 1 && size >= threshold) || (size > 1 && subExpressionMappings.size() == size) || (size > 1 && intersection.size() == Math.min(tokens1.size(), tokens2.size()))) {
					List<String> tokens1AsList = new ArrayList<>(tokens1);
					List<String> tokens2AsList = new ArrayList<>(tokens2);
					int counter = 0;
					boolean allTokensMatchInTheSameOrder = true;
					for(String s : filteredIntersection) {
						if(!tokens1AsList.get(counter).equals(s)) {
							allTokensMatchInTheSameOrder = false;
							break;
						}
						if(!tokens2AsList.get(counter).equals(s)) {
							allTokensMatchInTheSameOrder = false;
							break;
						}
						counter++;
					}
					if(allTokensMatchInTheSameOrder && tokens1.size() == size+1 && tokens2.size() == size+1) {
						return false;
					}
					IntersectionReplacement r = new IntersectionReplacement(s1, s2, ReplacementType.CONCATENATION);
					for(LeafMapping m : subExpressionMappings) {
						r.addSubExpressionMapping(m);
					}
					info.getReplacements().add(r);
					return true;
				}
			}
			else if(s1.contains(LANG1.STRING_CONCATENATION) && !s2.contains(LANG2.STRING_CONCATENATION) && statement1.getTextBlocks().size() == 0 && statement2.getTextBlocks().size() > 0) {
				boolean result = stringConcatTextBlock(s1, s2, info, statement1, statement2, container1, container2);
				if(result) {
					return true;
				}
			}
			else if(s1.contains(LANG1.STRING_CONCATENATION) && !s2.contains(LANG2.STRING_CONCATENATION) && noCommaS1(s1, statement1, statement2) && s2.contains(",")) {
				List<String> tokens1 = Arrays.asList(SPLIT_CONCAT_STRING_PATTERN.split(s1));
				List<String> tokens2 = Arrays.asList(SPLIT_COMMA_PATTERN.split(s2));
				List<String> commonTokens = new ArrayList<>();
				for(String token1 : tokens1) {
					if(tokens2.contains(token1)) {
						commonTokens.add(token1);
					}
					else {
						for(String token2 : tokens2) {
							if(token2.endsWith(");\n") && token2.length() > 3) {
								String t2 = token2.substring(0, token2.length()-3);
								if(token1.equals(t2)) {
									commonTokens.add(token1);
								}
							}
						}
					}
				}
				Set<String> filteredIntersection = new LinkedHashSet<>();
				for(String common : commonTokens) {
					boolean foundInReplacements = false;
					String commonWithoutClosing = common.replaceFirst("[);\\s]+$", "");
					for(Replacement r : info.getReplacements()) {
						if(r.getBefore().contains(commonWithoutClosing) || r.getAfter().contains(commonWithoutClosing)) {
							foundInReplacements = true;
							break;
						}
					}
					if(!foundInReplacements) {
						filteredIntersection.add(common);
					}
				}
				if(filteredIntersection.size() > 0) {
					boolean singleVariableIntersection = false;
					if(filteredIntersection.size() == 1 && !(statement1.isLogCall() && statement2.isLogCall())) {
						String next = filteredIntersection.iterator().next();
						//the last token of both statements ends with the parentheses closing the calls and the statement termination,
						//i.e., vs.lineHeight);\n of CandForm.rcArea.bottom = static_cast<int>(pos.y + vs.lineHeight); and imc.SetCandidateWindowPos(PointMainCaret(), GetTextRectangle(), vs.lineHeight); (notepad-plus-plus e85c3541)
						String nextWithoutClosing = next.replaceFirst("[);\\s]+$", "");
						List<LeafExpression> variables1 = statement1.getVariables();
						for(LeafExpression variable : variables1) {
							if(variable.getString().equals(next) || variable.getString().equals(nextWithoutClosing)) {
								singleVariableIntersection = true;
								break;
							}
						}
						//a field access of C/C++, whose names are separate variables, i.e., vs and lineHeight of vs.lineHeight
						if(!singleVariableIntersection && QUALIFIED_VARIABLE_PATTERN.matcher(nextWithoutClosing).matches()) {
							Set<String> variableNames1 = new HashSet<>();
							for(LeafExpression variable : variables1) {
								variableNames1.add(variable.getString());
							}
							singleVariableIntersection = variableNames1.containsAll(Arrays.asList(nextWithoutClosing.split("\\.|->")));
						}
					}
					if(!singleVariableIntersection) {
						IntersectionReplacement r = new IntersectionReplacement(s1, s2, ReplacementType.CONCATENATION);
						int notFoundSubExpressionsInBothSides = 0;
						for(String key : filteredIntersection) {
							List<LeafExpression> expressions1 = statement1.findExpression(key);
							List<LeafExpression> expressions2 = statement2.findExpression(key);
							if(expressions1.size() == expressions2.size()) {
								for(int i=0; i<expressions1.size(); i++) {
									LeafMapping leafMapping = new LeafMapping(expressions1.get(i), expressions2.get(i), container1, container2);
									r.addSubExpressionMapping(leafMapping);
								}
							}
							else if(expressions1.size() == 0 && expressions2.size() > 0) {
								notFoundSubExpressionsInBothSides++;
							}
							else if(expressions1.size() > 0 && expressions2.size() == 0) {
								notFoundSubExpressionsInBothSides++;
							}
						}
						if(notFoundSubExpressionsInBothSides == filteredIntersection.size()) {
							return false;
						}
						processStringLiterals(statement1, statement2, container1, container2, r);
						info.getReplacements().add(r);
						return true;
					}
				}
			}
			else if((s1.contains(LANG1.STRING_CONCATENATION) ^ s2.contains(LANG2.STRING_CONCATENATION)) && s1.contains(",") && s2.contains(",")) {
				List<String> tokens1 = Arrays.asList(SPLIT_COMMA_PATTERN.split(s1));
				List<String> tokens2 = Arrays.asList(SPLIT_COMMA_PATTERN.split(s2));
				List<String> commonTokens = new ArrayList<>();
				for(String token1 : tokens1) {
					String token1WithoutDoubleQuotes = token1.replace("\"", "");
					if(tokens2.contains(token1)) {
						commonTokens.add(token1);
					}
					else {
						for(String token2 : tokens2) {
							String token2WithoutDoubleQuotes = token2.replace("\"", "");
							if(token2WithoutDoubleQuotes.contains(token1WithoutDoubleQuotes)) {
								commonTokens.add(token1);
								break;
							}
							else if(token1WithoutDoubleQuotes.contains(token2WithoutDoubleQuotes)) {
								commonTokens.add(token2);
								break;
							}
						}
					}
				}
				Set<String> filteredIntersection = new LinkedHashSet<>();
				for(String common : commonTokens) {
					boolean foundInReplacements = false;
					for(Replacement r : info.getReplacements()) {
						if(r.getBefore().contains(common) || r.getAfter().contains(common) ||
								common.contains(r.getBefore()) || common.contains(r.getAfter())) {
							foundInReplacements = true;
							break;
						}
					}
					if(!foundInReplacements) {
						filteredIntersection.add(common);
					}
				}
				if(filteredIntersection.size() == Math.min(tokens1.size(), tokens2.size())) {
					IntersectionReplacement r = new IntersectionReplacement(s1, s2, ReplacementType.CONCATENATION);
					for(String key : filteredIntersection) {
						List<LeafExpression> expressions1 = statement1.findExpression(key);
						List<LeafExpression> expressions2 = statement2.findExpression(key);
						if(expressions1.size() == expressions2.size()) {
							for(int i=0; i<expressions1.size(); i++) {
								LeafMapping leafMapping = new LeafMapping(expressions1.get(i), expressions2.get(i), container1, container2);
								r.addSubExpressionMapping(leafMapping);
							}
						}
					}
					processStringLiterals(statement1, statement2, container1, container2, r);
					info.getReplacements().add(r);
					return true;
				}
			}
			else if(s1.contains("\\t") && !s2.contains("\\t") && !s1.contains(",") && s2.contains(",")) {
				List<String> tokens1 = Arrays.asList(SPLIT_TAB_PATTERN.split(s1));
				List<String> tokens2 = Arrays.asList(SPLIT_COMMA_PATTERN.split(s2));
				List<String> commonTokens = new ArrayList<>();
				for(String token1 : tokens1) {
					if(!token1.isEmpty()) {
						String token1WithoutDoubleQuotes = token1.replace("\"", "");
						if(tokens2.contains(token1)) {
							commonTokens.add(token1);
						}
						else {
							for(String token2 : tokens2) {
								String token2WithoutDoubleQuotes = token2.replace("\"", "");
								if(token2WithoutDoubleQuotes.contains(token1WithoutDoubleQuotes)) {
									commonTokens.add(token1);
									break;
								}
								else if(token1WithoutDoubleQuotes.contains(token2WithoutDoubleQuotes)) {
									commonTokens.add(token2);
									break;
								}
							}
						}
					}
				}
				Set<String> filteredIntersection = new LinkedHashSet<>();
				for(String common : commonTokens) {
					boolean foundInReplacements = false;
					for(Replacement r : info.getReplacements()) {
						if(r.getBefore().contains(common) || r.getAfter().contains(common) ||
								common.contains(r.getBefore()) || common.contains(r.getAfter())) {
							foundInReplacements = true;
							break;
						}
					}
					if(!foundInReplacements) {
						filteredIntersection.add(common);
					}
				}
				if(filteredIntersection.size() >= Math.min(tokens1.size(), tokens2.size()) - 1) {
					IntersectionReplacement r = new IntersectionReplacement(s1, s2, ReplacementType.CONCATENATION);
					for(String key : filteredIntersection) {
						List<LeafExpression> expressions1 = statement1.findExpression(key);
						List<LeafExpression> expressions2 = statement2.findExpression(key);
						if(expressions1.size() == expressions2.size()) {
							for(int i=0; i<expressions1.size(); i++) {
								LeafMapping leafMapping = new LeafMapping(expressions1.get(i), expressions2.get(i), container1, container2);
								r.addSubExpressionMapping(leafMapping);
							}
						}
					}
					info.getReplacements().add(r);
					return true;
				}
			}
			else if(s1.contains(",") && s1.contains("(") && s1.contains(")") && !s2.contains(",") && !s2.contains("(") && !s2.contains(")")) {
				List<LeafExpression> variables1 = statement1.getVariables();
				List<LeafExpression> variables2 = statement2.getVariables();
				List<VariableDeclaration> variableDeclarations1 = statement1.getVariableDeclarations();
				List<VariableDeclaration> variableDeclarations2 = statement2.getVariableDeclarations();
				if((variableDeclarations1.size() > 0 && variableDeclarations2.size() > 0 &&
						variableDeclarations1.toString().equals(variableDeclarations2.toString()) &&
						declarationWithArrayInitializer(variableDeclarations1) == null &&
						declarationWithArrayInitializer(variableDeclarations2) == null) ||
						(variables1.size() > 0 && variables2.size() > 0 &&
						statement1.getString().startsWith(variables1.get(0).getString() + LANG1.ASSIGNMENT) &&
						statement2.getString().startsWith(variables2.get(0).getString() + LANG2.ASSIGNMENT) &&
						variables1.get(0).getString().equals(variables2.get(0).getString()))) {
					List<String> tokens1 = Arrays.asList(SPLIT_COMMA_PATTERN.split(s1.substring(s1.indexOf("(") + 1, s1.lastIndexOf(")"))));
					int count = 0;
					for(String token1 : tokens1) {
						if(token1.startsWith("-")) {
							//add space between - and the string that follows
							token1 = "- " + token1.substring(1);
						}
						if(ReplacementUtil.contains(s2, token1)) {
							count++;
						}
					}
					if(count > 1 && count == tokens1.size()) {
						IntersectionReplacement r = new IntersectionReplacement(s1, s2, ReplacementType.CONCATENATION);
						for(String key : tokens1) {
							List<LeafExpression> expressions1 = statement1.findExpression(key);
							List<LeafExpression> expressions2 = statement2.findExpression(key);
							if(expressions1.size() == expressions2.size()) {
								for(int i=0; i<expressions1.size(); i++) {
									LeafMapping leafMapping = new LeafMapping(expressions1.get(i), expressions2.get(i), container1, container2);
									r.addSubExpressionMapping(leafMapping);
								}
							}
						}
						info.getReplacements().add(r);
						return true;
					}
				}
			}
			else if(statement1.getStringLiterals().size() > 0 && statement1.getTextBlocks().size() == 0 && statement2.getTextBlocks().size() > 0) {
				boolean result = stringConcatTextBlock(s1, s2, info, statement1, statement2, container1, container2);
				if(result) {
					return true;
				}
			}
			List<String> arguments1 = null;
			AbstractCall invocation1 = null;
			if(creationCoveringTheEntireStatement1 != null) {
				arguments1 = creationCoveringTheEntireStatement1.arguments();
			}
			else if((invocation1 = statement1.invocationCoveringEntireFragment()) != null) {
				arguments1 = invocation1.arguments();
			}
			else if((invocation1 = statement1.assignmentInvocationCoveringEntireStatement()) != null) {
				arguments1 = invocation1.arguments();
			}
			List<String> arguments2 = null;
			AbstractCall invocation2 = null;
			if(creationCoveringTheEntireStatement2 != null) {
				arguments2 = creationCoveringTheEntireStatement2.arguments();
			}
			else if((invocation2 = statement2.invocationCoveringEntireFragment()) != null) {
				arguments2 = invocation2.arguments();
			}
			else if((invocation2 = statement2.assignmentInvocationCoveringEntireStatement()) != null) {
				arguments2 = invocation2.arguments();
			}
			if(arguments1 != null && arguments2 != null && sameCallOrReplacedName(invocation1, invocation2, info)) {
				Set<Replacement> concatReplacements = new LinkedHashSet<>();
				int equalArguments = 0;
				int concatenatedArguments = 0;
				int replacedArguments = 0;
				int minSize = Math.min(arguments1.size(), arguments2.size());
				for(int i=0; i<minSize; i++) {
					String arg1 = arguments1.get(i);
					String arg2 = arguments2.get(i);
					if(arg1.equals(arg2)) {
						equalArguments++;
					}
					else if(!arg1.contains(LANG1.STRING_CONCATENATION) && arg2.contains(LANG2.STRING_CONCATENATION)) {
						boolean tokenMatchesArgument = false;
						Set<String> tokens2 = new LinkedHashSet<String>(Arrays.asList(SPLIT_CONCAT_STRING_PATTERN.split(arg2)));
						StringBuilder sb = new StringBuilder();
						sb.append("\"");
						for(String token : tokens2) {
							if(arguments1.contains(token) && arguments1.size() == arguments2.size() && tokens2.size() <= 2) {
								tokenMatchesArgument = true;
							}
							if(token.startsWith("\"") && token.endsWith("\"") && token.length() > 1) {
								sb.append(token.substring(1, token.length()-1));
							}
							else if(parameterToArgumentMap.containsKey(token)) {
								sb.append(parameterToArgumentMap.get(token));
							}
							else {
								sb.append(token);
							}
						}
						sb.append("\"");
						String concatenatedString = sb.toString();
						if(concatenatedString.equals(arg1)) {
							concatReplacements.add(new Replacement(arg1, arg2, ReplacementType.CONCATENATION));
							concatenatedArguments++;
						}
						else if(StringDistance.editDistance(concatenatedString, arg1) < tokens2.size()) {
							concatReplacements.add(new Replacement(arg1, arg2, ReplacementType.CONCATENATION));
							concatenatedArguments++;
						}
						if(tokenMatchesArgument) {
							concatReplacements.add(new Replacement(arg1, arg2, ReplacementType.CONCATENATION));
							concatenatedArguments++;
						}
					}
					else if(!arg2.contains(LANG2.STRING_CONCATENATION) && arg1.contains(LANG1.STRING_CONCATENATION)) {
						boolean tokenMatchesArgument = false;
						Set<String> tokens1 = new LinkedHashSet<String>(Arrays.asList(SPLIT_CONCAT_STRING_PATTERN.split(arg1)));
						StringBuilder sb = new StringBuilder();
						//Kotlin string template, i.e., "a" + b.c() -> "a${b.c()}"
						StringBuilder template = new StringBuilder();
						sb.append("\"");
						template.append("\"");
						for(String token : tokens1) {
							if(arguments2.contains(token) && arguments1.size() == arguments2.size() && tokens1.size() <= 2) {
								tokenMatchesArgument = true;
							}
							if(token.startsWith("\"") && token.endsWith("\"") && token.length() > 1) {
								sb.append(token.substring(1, token.length()-1));
								template.append(token.substring(1, token.length()-1));
							}
							else if(parameterToArgumentMap.containsKey(token)) {
								sb.append(parameterToArgumentMap.get(token));
								template.append("${" + parameterToArgumentMap.get(token) + "}");
							}
							else {
								sb.append(token);
								template.append("${" + token + "}");
							}
						}
						sb.append("\"");
						template.append("\"");
						String concatenatedString = sb.toString();
						if(LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN) && template.toString().equals(arg2.replaceAll("\\$(\\w+)", "\\${$1}"))) {
							concatReplacements.add(new Replacement(arg1, arg2, ReplacementType.CONCATENATION));
							concatenatedArguments++;
						}
						else if(concatenatedString.equals(arg2)) {
							concatReplacements.add(new Replacement(arg1, arg2, ReplacementType.CONCATENATION));
							concatenatedArguments++;
						}
						else if(StringDistance.editDistance(concatenatedString, arg2) < tokens1.size()) {
							concatReplacements.add(new Replacement(arg1, arg2, ReplacementType.CONCATENATION));
							concatenatedArguments++;
						}
						if(tokenMatchesArgument) {
							concatReplacements.add(new Replacement(arg1, arg2, ReplacementType.CONCATENATION));
							concatenatedArguments++;
						}
					}
					else {
						for(Replacement replacement : info.getReplacements()) {
							if(replacement.getBefore().equals(arg1) &&	replacement.getAfter().equals(arg2)) {
								replacedArguments++;
								break;
							}
						}
					}
				}
				if(equalArguments + replacedArguments + concatenatedArguments == minSize && concatenatedArguments > 0) {
					info.getReplacements().addAll(concatReplacements);
					return true;
				}
			}
		}
		return false;
	}

	//the arguments of two calls are comparable only if the calls have the same name, their names are replaced, or they have the same receiver,
	//i.e., LOG.refreshing(x) -> LOG.trace("Refreshing " + x) of an inlined logger message, but not hprofFile.writeRecords(records) -> assertThat(readRecords).hasSameSizeAs(records + HeapDumpEndRecord)
	private static boolean sameCallOrReplacedName(AbstractCall invocation1, AbstractCall invocation2, ReplacementInfo info) {
		if(invocation1 == null || invocation2 == null || invocation1.getName().equals(invocation2.getName())) {
			return true;
		}
		if(invocation1.getExpression() != null && invocation1.getExpression().equals(invocation2.getExpression())) {
			return true;
		}
		for(Replacement replacement : info.getReplacements()) {
			if(replacement instanceof MethodInvocationReplacement methodInvocationReplacement &&
					methodInvocationReplacement.getInvokedOperationBefore().getName().equals(invocation1.getName()) &&
					methodInvocationReplacement.getInvokedOperationAfter().getName().equals(invocation2.getName())) {
				return true;
			}
		}
		return false;
	}

	private static boolean stringConcatTextBlock(String s1, String s2, ReplacementInfo info,
			AbstractCodeFragment statement1, AbstractCodeFragment statement2, VariableDeclarationContainer container1,
			VariableDeclarationContainer container2) {
		StringBuilder sb = new StringBuilder();
		for(LeafExpression leaf1 : statement1.getStringLiterals()) {
			String literal = leaf1.getString();
			if(literal.startsWith("\"") && literal.endsWith("\""))
				sb.append(literal.substring(1, literal.length()-1));
		}
		String concatenated = sb.toString().replaceAll("\\s+","").replace("\\\"", "\"");
		for(LeafExpression leaf2 : statement2.getTextBlocks()) {
			String literal = leaf2.getString();
			//remove 3 opening/closing double quotes
			String s = literal.substring(3, literal.length()-3);
			String lines[] = s.split("\\r?\\n");
			Set<String> comments = new LinkedHashSet<String>();
			for(String line : lines) {
				if(line.contains("%")) {
					String comment = line.substring(line.indexOf("%"), line.length());
					comments.add(comment);
				}
			}
			for(String comment : comments) {
				s = s.replace(comment, "");
			}
			String formatted = s.replaceAll("\\s+","");
			if(formatted.equals(concatenated)) {
				IntersectionReplacement r = new IntersectionReplacement(s1, s2, ReplacementType.CONCATENATION);
				for(LeafExpression leaf1 : statement1.getStringLiterals()) {
					LeafMapping leafMapping = new LeafMapping(leaf1, leaf2, container1, container2);
					r.addSubExpressionMapping(leafMapping);
				}
				info.getReplacements().add(r);
				return true;
			}
			else {
				int distance = StringDistance.editDistance(concatenated, formatted);
				double normalized = (double)distance/(double)Math.max(concatenated.length(), formatted.length());
				if(normalized < 0.1) {
					IntersectionReplacement r = new IntersectionReplacement(s1, s2, ReplacementType.CONCATENATION);
					for(LeafExpression leaf1 : statement1.getStringLiterals()) {
						LeafMapping leafMapping = new LeafMapping(leaf1, leaf2, container1, container2);
						r.addSubExpressionMapping(leafMapping);
					}
					info.getReplacements().add(r);
					return true;
				}
				else {
					//identical match if one line is removed
					for(String line : lines) {
						if(!line.isBlank()) {
							String tmp = s.replace(line, "");
							String tmpFormatted = tmp.replaceAll("\\s+","");
							if(tmpFormatted.equals(concatenated)) {
								IntersectionReplacement r = new IntersectionReplacement(s1, s2, ReplacementType.CONCATENATION);
								for(LeafExpression leaf1 : statement1.getStringLiterals()) {
									LeafMapping leafMapping = new LeafMapping(leaf1, leaf2, container1, container2);
									r.addSubExpressionMapping(leafMapping);
								}
								info.getReplacements().add(r);
								return true;
							}
						}
					}
				}
			}
		}
		return false;
	}

	private static boolean noCommaS1(String s1, AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		if(!s1.contains(",")) {
			return true;
		}
		List<AbstractCall> calls1 = statement1.getMethodInvocations();
		List<AbstractCall> calls2 = statement2.getMethodInvocations();
		if(calls1.size() == calls2.size()) {
			String tempS1 = new String(s1);
			for(int i=0; i<calls1.size(); i++) {
				AbstractCall call1 = calls1.get(i);
				AbstractCall call2 = calls2.get(i);
				if(call1.actualString().equals(call2.actualString()) && call1.actualString().contains(",")) {
					tempS1 = tempS1.replace(call1.actualString(), "");
				}
			}
			if(!tempS1.contains(",")) {
				return true;
			}
		}
		return false;
	}

	private static void processStringLiterals(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			VariableDeclarationContainer container1, VariableDeclarationContainer container2,
			IntersectionReplacement r) {
		if(statement1.getStringLiterals().size() > 0 && statement2.getStringLiterals().size() > 0) {
			if(statement1.getStringLiterals().size() <= statement2.getStringLiterals().size()) {
				for(LeafExpression expr1 : statement1.getStringLiterals()) {
					String token1 = expr1.getString();
					String token1WithoutDoubleQuotes = token1.replace("\"", "").trim();
					for(LeafExpression expr2 : statement2.getStringLiterals()) {
						String token2 = expr2.getString();
						if(!token1.equals(token2)) {
							String token2WithoutDoubleQuotes = token2.replace("\"", "").trim();
							if(token1WithoutDoubleQuotes.contains(token2WithoutDoubleQuotes) || token2WithoutDoubleQuotes.contains(token1WithoutDoubleQuotes)) {
								LeafMapping leafMapping = new LeafMapping(expr1, expr2, container1, container2);
								r.addSubExpressionMapping(leafMapping);
							}
						}
					}
				}
			}
			else {
				for(LeafExpression expr2 : statement2.getStringLiterals()) {
					String token2 = expr2.getString();
					String token2WithoutDoubleQuotes = token2.replace("\"", "").trim();
					for(LeafExpression expr1 : statement1.getStringLiterals()) {
						String token1 = expr1.getString();
						if(!token1.equals(token2)) {
							String token1WithoutDoubleQuotes = token1.replace("\"", "").trim();
							if(token1WithoutDoubleQuotes.contains(token2WithoutDoubleQuotes) || token2WithoutDoubleQuotes.contains(token1WithoutDoubleQuotes)) {
								LeafMapping leafMapping = new LeafMapping(expr1, expr2, container1, container2);
								r.addSubExpressionMapping(leafMapping);
							}
						}
					}
				}
			}
		}
	}

	protected static boolean equalAfterInfixExpressionExpansion(String s1, String s2, ReplacementInfo replacementInfo, List<LeafExpression> infixExpressions1) {
		Set<Replacement> replacementsToBeRemoved = new LinkedHashSet<Replacement>();
		Set<Replacement> replacementsToBeAdded = new LinkedHashSet<Replacement>();
		String originalArgumentizedString1 = replacementInfo.getArgumentizedString1();
		for(Replacement replacement : replacementInfo.getReplacements()) {
			String before = replacement.getBefore();
			for(LeafExpression infixExpression1 : infixExpressions1) {
				String infix = infixExpression1.getString();
				if(infix.startsWith(before)) {
					String suffix = infix.substring(before.length(), infix.length());
					String after = replacement.getAfter();
					if(s1.contains(after + suffix)) {
						String temp = ReplacementUtil.performReplacement(replacementInfo.getArgumentizedString1(), after + suffix, after);
						int distanceRaw = StringDistance.editDistance(temp, replacementInfo.getArgumentizedString2());
						if(distanceRaw >= 0 && distanceRaw < replacementInfo.getRawDistance()) {
							replacementsToBeRemoved.add(replacement);
							Replacement newReplacement = new Replacement(infix, after, ReplacementType.INFIX_EXPRESSION);
							replacementsToBeAdded.add(newReplacement);
							replacementInfo.setArgumentizedString1(temp);
						}
					}
				}
			}
		}
		if(replacementInfo.getRawDistance() == 0) {
			replacementInfo.removeReplacements(replacementsToBeRemoved);
			replacementInfo.addReplacements(replacementsToBeAdded);
			return true;
		}
		else {
			replacementInfo.setArgumentizedString1(originalArgumentizedString1);
			return false;
		}
	}

	protected static boolean invocationWithEverythingReplaced(AbstractCall invocationCoveringTheEntireStatement1, AbstractCall invocationCoveringTheEntireStatement2,
			ReplacementInfo replacementInfo) {
		if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
				invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2) &&
				invocationCoveringTheEntireStatement1.getExpression() != null &&
				invocationCoveringTheEntireStatement2.getExpression() != null) {
			Constants LANG1 = PathFileUtils.getLang(invocationCoveringTheEntireStatement1.getLocationInfo().getFilePath());
			Constants LANG2 = PathFileUtils.getLang(invocationCoveringTheEntireStatement2.getLocationInfo().getFilePath());
			List<String> arguments1 = invocationCoveringTheEntireStatement1.arguments();
			List<String> arguments2 = invocationCoveringTheEntireStatement2.arguments();
			String expression1 = invocationCoveringTheEntireStatement1.getExpression();
			String expression2 = invocationCoveringTheEntireStatement2.getExpression();
			int minArguments = Math.min(arguments1.size(), arguments2.size());
			int replacedArguments = 0;
			boolean expressionReplaced = false;
			for(Replacement replacement : replacementInfo.getReplacements()) {
				if(replacement.getBefore().contains(LANG1.LAMBDA_ARROW) != replacement.getAfter().contains(LANG2.LAMBDA_ARROW)) {
					if(arguments1.contains(replacement.getBefore()) && arguments2.contains(replacement.getAfter())) {
						replacedArguments++;
					}
					if(expression1.equals(replacement.getBefore()) && expression2.equals(replacement.getAfter())) {
						expressionReplaced = true;
					}
				}
			}
			if(replacedArguments == minArguments && minArguments > 0 && expressionReplaced) {
				return true;
			}
		}
		else if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
				!invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2)) {
			Constants LANG1 = PathFileUtils.getLang(invocationCoveringTheEntireStatement1.getLocationInfo().getFilePath());
			Constants LANG2 = PathFileUtils.getLang(invocationCoveringTheEntireStatement2.getLocationInfo().getFilePath());
			List<String> arguments1 = invocationCoveringTheEntireStatement1.arguments();
			List<String> arguments2 = invocationCoveringTheEntireStatement2.arguments();
			String expression1 = invocationCoveringTheEntireStatement1.getExpression();
			String expression2 = invocationCoveringTheEntireStatement2.getExpression();
			int minArguments = Math.min(arguments1.size(), arguments2.size());
			int replacedArguments = 0;
			boolean expressionReplaced = false;
			if(expression1 == null && expression2 != null)
				expressionReplaced = true;
			else if(expression1 != null && expression2 == null)
				expressionReplaced = true;
			for(Replacement replacement : replacementInfo.getReplacements()) {
				if(replacement.getBefore().contains(LANG1.LAMBDA_ARROW) != replacement.getAfter().contains(LANG2.LAMBDA_ARROW)) {
					if(arguments1.contains(replacement.getBefore()) && arguments2.contains(replacement.getAfter())) {
						replacedArguments++;
					}
					if(expression1 != null && expression2 != null && expression1.equals(replacement.getBefore()) && expression2.equals(replacement.getAfter())) {
						expressionReplaced = true;
					}
				}
			}
			if(replacedArguments == minArguments && minArguments > 0 && expressionReplaced) {
				return true;
			}
		}
		return false;
	}

	protected static boolean thisConstructorCallWithEverythingReplaced(AbstractCall invocationCoveringTheEntireStatement1, AbstractCall invocationCoveringTheEntireStatement2,
			ReplacementInfo replacementInfo) {
		if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) {
			Constants LANG1 = PathFileUtils.getLang(invocationCoveringTheEntireStatement1.getLocationInfo().getFilePath());
			Constants LANG2 = PathFileUtils.getLang(invocationCoveringTheEntireStatement2.getLocationInfo().getFilePath());
			if(invocationCoveringTheEntireStatement1.getName().equals(LANG1.THIS) && invocationCoveringTheEntireStatement2.getName().equals(LANG2.THIS)) {
				List<String> arguments1 = invocationCoveringTheEntireStatement1.arguments();
				List<String> arguments2 = invocationCoveringTheEntireStatement2.arguments();
				Set<String> argumentIntersection = invocationCoveringTheEntireStatement1.argumentIntersection(invocationCoveringTheEntireStatement2);
				int minArguments = Math.min(arguments1.size(), arguments2.size());
				int replacedArguments = 0;
				for(Replacement replacement : replacementInfo.getReplacements()) {
					if(arguments1.contains(replacement.getBefore()) && arguments2.contains(replacement.getAfter())) {
						replacedArguments++;
					}
				}
				if(replacedArguments == minArguments || replacedArguments > argumentIntersection.size()) {
					return true;
				}
			}
		}
		return false;
	}

	protected static boolean multiAssignmentWithReorderedVariables(String string1, String string2, Constants LANG1, Constants LANG2) {
		if(string1.contains(LANG1.ASSIGNMENT) && string2.contains(LANG2.ASSIGNMENT)) {
			String assignment1 = string1.substring(string1.indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length(), string1.length());
			String assignment2 = string2.substring(string2.indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), string2.length());
			if(assignment1.equals(assignment2)) {
				String assignedVariables1 = string1.substring(0, string1.indexOf(LANG1.ASSIGNMENT));
				String assignedVariables2 = string2.substring(0, string2.indexOf(LANG2.ASSIGNMENT));
				List<String> variables1 = Arrays.asList(SPLIT_COMMA_PATTERN.split(assignedVariables1));
				List<String> variables2 = Arrays.asList(SPLIT_COMMA_PATTERN.split(assignedVariables2));
				if(variables1.size() > 1 && variables1.containsAll(variables2) && variables2.containsAll(variables1)) {
					return true;
				}
			}
		}
		return false;
	}

	protected static boolean classInstanceCreationWithEverythingReplaced(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap) {
		Constants LANG1 = PathFileUtils.getLang(statement1.getLocationInfo().getFilePath());
		Constants LANG2 = PathFileUtils.getLang(statement2.getLocationInfo().getFilePath());
		String string1 = statement1.getString();
		String string2 = statement2.getString();
		if(containsMethodSignatureOfAnonymousClass(string1, LANG1) && string1.contains("\n")) {
			string1 = string1.substring(0, string1.indexOf("\n"));
		}
		if(containsMethodSignatureOfAnonymousClass(string2, LANG2) && string2.contains("\n")) {
			string2 = string2.substring(0, string2.indexOf("\n"));
		}
		if(string1.contains(LANG1.ASSIGNMENT) && string1.endsWith(LANG1.STATEMENT_TERMINATION) && string2.startsWith(LANG2.RETURN_SPACE) && string2.endsWith(LANG2.STATEMENT_TERMINATION)) {
			boolean typeReplacement = false, compatibleTypes = false, classInstanceCreationReplacement = false;
			String assignment1 = string1.substring(string1.indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length(), string1.lastIndexOf(LANG1.STATEMENT_TERMINATION));
			String assignment2 = string2.substring(LANG2.RETURN_SPACE.length(), string2.lastIndexOf(LANG2.STATEMENT_TERMINATION));
			UMLType type1 = null, type2 = null;
			ObjectCreation objectCreation1 = null, objectCreation2 = null;
			Map<String, String> argumentToParameterMap = new LinkedHashMap<String, String>();
			List<AbstractCall> creations1 = statement1.getCreations();
			for(AbstractCall creation1 : creations1) {
				if(creation1.getString().equals(assignment1) && creation1 instanceof ObjectCreation) {
					objectCreation1 = (ObjectCreation)creation1;
					type1 = objectCreation1.getType();
				}
			}
			List<AbstractCall> creations2 = statement2.getCreations();
			for(AbstractCall creation2 : creations2) {
				if(creation2.getString().equals(assignment2) && creation2 instanceof ObjectCreation) {
					objectCreation2 = (ObjectCreation)creation2;
					type2 = objectCreation2.getType();
					for(String argument : objectCreation2.arguments()) {
						if(parameterToArgumentMap.containsKey(argument)) {
							argumentToParameterMap.put(parameterToArgumentMap.get(argument), argument);
						}
					}
				}
			}
			int minArguments = 0;
			if(type1 != null && type2 != null) {
				compatibleTypes = type1.compatibleTypes(type2);
				minArguments = Math.min(objectCreation1.arguments().size(), objectCreation2.arguments().size());
			}
			int replacedArguments = 0;
			for(Replacement replacement : replacementInfo.getReplacements()) {
				if(replacement.getType().equals(ReplacementType.TYPE)) {
					typeReplacement = true;
					if(string1.contains("new " + replacement.getBefore() + "(") && string2.contains("new " + replacement.getAfter() + "("))
						classInstanceCreationReplacement = true;
				}
				else if(objectCreation1 != null && objectCreation2 != null &&
						objectCreation1.arguments().contains(replacement.getBefore()) &&
						(objectCreation2.arguments().contains(replacement.getAfter()) || objectCreation2.arguments().contains(argumentToParameterMap.get(replacement.getAfter())))) {
					replacedArguments++;
				}
				else if(replacement.getType().equals(ReplacementType.CLASS_INSTANCE_CREATION) &&
						assignment1.equals(replacement.getBefore()) &&
						assignment2.equals(replacement.getAfter()))
					classInstanceCreationReplacement = true;
			}
			if(typeReplacement && !compatibleTypes && replacedArguments == minArguments && classInstanceCreationReplacement) {
				return true;
			}
		}
		else if(string1.startsWith(LANG1.RETURN_SPACE) && string1.endsWith(LANG1.STATEMENT_TERMINATION) && string2.contains(LANG2.ASSIGNMENT) && string2.endsWith(LANG2.STATEMENT_TERMINATION)) {
			boolean typeReplacement = false, compatibleTypes = false, classInstanceCreationReplacement = false;
			String assignment1 = string1.substring(LANG1.RETURN_SPACE.length(), string1.lastIndexOf(LANG1.STATEMENT_TERMINATION));
			String assignment2 = string2.substring(string2.indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), string2.lastIndexOf(LANG2.STATEMENT_TERMINATION));
			UMLType type1 = null, type2 = null;
			ObjectCreation objectCreation1 = null, objectCreation2 = null;
			Map<String, String> argumentToParameterMap = new LinkedHashMap<String, String>();
			List<AbstractCall> creations1 = statement1.getCreations();
			for(AbstractCall creation1 : creations1) {
				if(creation1.getString().equals(assignment1) && creation1 instanceof ObjectCreation) {
					objectCreation1 = (ObjectCreation)creation1;
					type1 = objectCreation1.getType();
				}
			}
			List<AbstractCall> creations2 = statement2.getCreations();
			for(AbstractCall creation2 : creations2) {
				if(creation2.getString().equals(assignment2) && creation2 instanceof ObjectCreation) {
					objectCreation2 = (ObjectCreation)creation2;
					type2 = objectCreation2.getType();
					for(String argument : objectCreation2.arguments()) {
						if(parameterToArgumentMap.containsKey(argument)) {
							argumentToParameterMap.put(parameterToArgumentMap.get(argument), argument);
						}
					}
				}
			}
			int minArguments = 0;
			if(type1 != null && type2 != null) {
				compatibleTypes = type1.compatibleTypes(type2);
				minArguments = Math.min(objectCreation1.arguments().size(), objectCreation2.arguments().size());
			}
			int replacedArguments = 0;
			for(Replacement replacement : replacementInfo.getReplacements()) {
				if(replacement.getType().equals(ReplacementType.TYPE)) {
					typeReplacement = true;
					if(string1.contains("new " + replacement.getBefore() + "(") && string2.contains("new " + replacement.getAfter() + "("))
						classInstanceCreationReplacement = true;
				}
				else if(objectCreation1 != null && objectCreation2 != null &&
						objectCreation1.arguments().contains(replacement.getBefore()) &&
						(objectCreation2.arguments().contains(replacement.getAfter()) || objectCreation2.arguments().contains(argumentToParameterMap.get(replacement.getAfter())))) {
					replacedArguments++;
				}
				else if(replacement.getType().equals(ReplacementType.CLASS_INSTANCE_CREATION) &&
						assignment1.equals(replacement.getBefore()) &&
						assignment2.equals(replacement.getAfter()))
					classInstanceCreationReplacement = true;
			}
			if(typeReplacement && !compatibleTypes && replacedArguments == minArguments && classInstanceCreationReplacement) {
				return true;
			}
		}
		return false;
	}

	//the string literal is replaced with a constant initialized with the same literal, i.e., x = ""; becomes x = EMPTY;
	private static boolean literalReplacedWithConstant(String assignment1, String assignment2, UMLAbstractClassDiff classDiff) {
		if(classDiff != null) {
			UMLAttribute attribute2 = classDiff.findAttributeInNextClass(assignment2);
			if(attribute2 != null && attribute2.getVariableDeclaration().getInitializer() != null &&
					attribute2.getVariableDeclaration().getInitializer().getString().equals(assignment1)) {
				return true;
			}
			UMLAttribute attribute1 = classDiff.findAttributeInOriginalClass(assignment1);
			if(attribute1 != null && attribute1.getVariableDeclaration().getInitializer() != null &&
					attribute1.getVariableDeclaration().getInitializer().getString().equals(assignment2)) {
				return true;
			}
		}
		return false;
	}

	//the assigned fields of the same object are different fields, unless a class renames the first field to the second,
	//i.e., mapping.id and mapping.startPosition, but not state.group_idx_list and state.group_index for the renamed group_idx_list
	private static boolean differentFieldsOfTheSameObject(String variableName1, String variableName2, Replacement replacement, UMLOperationBodyMapper mapper) {
		String suffix1 = "." + replacement.getBefore();
		String suffix2 = "." + replacement.getAfter();
		if(!variableName1.endsWith(suffix1) || !variableName2.endsWith(suffix2))
			return false;
		String qualifier1 = variableName1.substring(0, variableName1.length() - suffix1.length());
		String qualifier2 = variableName2.substring(0, variableName2.length() - suffix2.length());
		return !qualifier1.isEmpty() && qualifier1.equals(qualifier2) && !renamedField(replacement, mapper.getModelDiff());
	}

	//this.x = x; and this.y = y; in two constructors have the same shape for every field, so when more than one field is removed or added,
	//a pair with another type needs more evidence than the shape, i.e., most tokens of the field names in common
	private static boolean differentFieldsInitializedWithParameters(String variableName1, String variableName2, String assignment1, String assignment2, UMLOperationBodyMapper mapper) {
		String name1 = variableName1.startsWith(mapper.LANG1.THIS_DOT) ? variableName1.substring(mapper.LANG1.THIS_DOT.length()) : variableName1;
		String name2 = variableName2.startsWith(mapper.LANG2.THIS_DOT) ? variableName2.substring(mapper.LANG2.THIS_DOT.length()) : variableName2;
		List<String> parameters1 = mapper.getParameterNameList1();
		List<String> parameters2 = mapper.getParameterNameList2();
		if(!parameters1.contains(assignment1) || !parameters2.contains(assignment2)) {
			return false;
		}
		UMLAbstractClassDiff classDiff = mapper.getClassDiff();
		if(classDiff == null) {
			return false;
		}
		UMLAttribute attribute1 = classDiff.findAttributeInOriginalClass(name1);
		UMLAttribute attribute2 = classDiff.findAttributeInNextClass(name2);
		if(attribute1 == null || attribute2 == null || attribute1.getType() == null || attribute2.getType() == null ||
				attribute1.getType().equalClassType(attribute2.getType())) {
			return false;
		}
		long removed = classDiff.getOriginalClass().getAttributes().stream().map(UMLAttribute::getName)
				.filter(n -> parameters1.contains(n) && classDiff.findAttributeInNextClass(n) == null).count();
		long added = classDiff.getNextClass().getAttributes().stream().map(UMLAttribute::getName)
				.filter(n -> parameters2.contains(n) && classDiff.findAttributeInOriginalClass(n) == null).count();
		if(removed <= 1 && added <= 1) {
			return false;
		}
		List<String> tokens1 = Arrays.asList(LeafType.splitCamelCase(name1));
		List<String> tokens2 = Arrays.asList(LeafType.splitCamelCase(name2));
		long commonTokens = tokens1.stream().filter(tokens2::contains).count();
		return commonTokens <= Math.max(tokens1.size(), tokens2.size()) / 2.0;
	}

	//a class diff removes the field before and adds the field after
	private static boolean renamedField(Replacement replacement, UMLModelDiff modelDiff) {
		if(modelDiff == null)
			return false;
		List<UMLClassBaseDiff> classDiffs = new ArrayList<>(modelDiff.getCommonClassDiffList());
		classDiffs.addAll(modelDiff.getClassMoveDiffList());
		classDiffs.addAll(modelDiff.getInnerClassMoveDiffList());
		classDiffs.addAll(modelDiff.getClassRenameDiffList());
		for(UMLClassBaseDiff classDiff : classDiffs) {
			if(classDiff.getRemovedAttributes().stream().anyMatch(a -> a.getName().equals(replacement.getBefore())) &&
					classDiff.getAddedAttributes().stream().anyMatch(a -> a.getName().equals(replacement.getAfter())))
				return true;
		}
		return false;
	}

	private static boolean variableReplacedWithElementOfAnotherArray(String variableName1, String variableName2, ReplacementInfo replacementInfo) {
		for(Replacement replacement : replacementInfo.getReplacements()) {
			if(replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_ARRAY_ACCESS) &&
					variableName1.equals(replacement.getBefore()) && variableName2.equals(replacement.getAfter()) &&
					!variableName2.startsWith(variableName1 + "[")) {
				return true;
			}
		}
		return false;
	}

	//the statements read properties of different objects without having any name in common, although their names are replaced one by one,
	//i.e., classObj = classObj.superClassObj and val parentClassName = instance.classHierarchy[1].className
	private static boolean propertiesOfDifferentObjects(AbstractCodeFragment statement1, AbstractCodeFragment statement2, String assignment1, String assignment2) {
		int property1 = assignment1.lastIndexOf(".");
		int property2 = assignment2.lastIndexOf(".");
		return property1 != -1 && property2 != -1 && !assignment1.substring(property1).equals(assignment2.substring(property2)) &&
				onlyVariables(statement1) && onlyVariables(statement2) && Collections.disjoint(variableNames(statement1), variableNames(statement2));
	}

	private static boolean onlyVariables(AbstractCodeFragment statement) {
		return statement.getMethodInvocations().isEmpty() && statement.getCreations().isEmpty() && statement.getInfixExpressions().isEmpty() &&
				statement.getTernaryOperatorExpressions().isEmpty() && statement.getStringLiterals().isEmpty() && statement.getLambdas().isEmpty();
	}

	//the names in the variables and field accesses of the statement, i.e., me, chart and data for me.chart.data
	//the name of a called C++ function is also a variable, i.e., _mm_and_si128
	private static Set<String> variableNames(AbstractCodeFragment statement) {
		Set<String> names = new LinkedHashSet<>();
		for(LeafExpression variable : statement.getVariables()) {
			if(statement.getMethodInvocations().stream().noneMatch(call -> call.getName().equals(variable.getString()))) {
				names.addAll(Arrays.asList(variable.getString().split("\\.")));
			}
		}
		return names;
	}

	protected static boolean variableAssignmentWithEverythingReplaced(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			ReplacementInfo replacementInfo, UMLOperationBodyMapper mapper) {
		Constants LANG1 = mapper.LANG1;
		Constants LANG2 = mapper.LANG2;
		String string1 = statement1.getString();
		String string2 = statement2.getString();
		boolean containsMethodSignatureOfAnonymousClass1 = containsMethodSignatureOfAnonymousClass(string1, LANG1);
		if(containsMethodSignatureOfAnonymousClass1 && string1.contains("\n")) {
			string1 = string1.substring(0, string1.indexOf("\n"));
		}
		boolean containsMethodSignatureOfAnonymousClass2 = containsMethodSignatureOfAnonymousClass(string2, LANG2);
		if(containsMethodSignatureOfAnonymousClass2 && string2.contains("\n")) {
			string2 = string2.substring(0, string2.indexOf("\n"));
		}
		if(string1.contains(LANG1.ASSIGNMENT) && string1.endsWith(LANG1.STATEMENT_TERMINATION) && string2.contains(LANG2.ASSIGNMENT) && string2.endsWith(LANG2.STATEMENT_TERMINATION)) {
			boolean typeReplacement = false, compatibleTypes = false, variableRename = false, classInstanceCreationReplacement = false, equalArguments = false, rightHandSideReplacement = false, typeParameterRename = false;
			String variableName1 = string1.substring(0, string1.indexOf(LANG1.ASSIGNMENT));
			String variableName2 = string2.substring(0, string2.indexOf(LANG2.ASSIGNMENT));
			String assignment1 = string1.substring(string1.indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length(), string1.lastIndexOf(LANG1.STATEMENT_TERMINATION));
			String assignment2 = string2.substring(string2.indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), string2.lastIndexOf(LANG2.STATEMENT_TERMINATION));
			boolean fieldInitializationWithParemeter1 = false;
			boolean fieldInitializationWithParemeter2 = false;
			if(mapper.getContainer1().isConstructor() && mapper.getContainer2().isConstructor() && mapper.getClassDiff() != null) {
				for(UMLAttribute removedAttribute : mapper.getClassDiff().getOriginalClass().getAttributes()) {
					if(variableName1.equals(removedAttribute.getName()) || variableName1.equals(LANG1.THIS_DOT + removedAttribute.getName())) {
						for(String parameterName : mapper.getParameterNameList1()) {
							if(assignment1.equals(parameterName) || assignment1.contains(parameterName + ".")) {
								fieldInitializationWithParemeter1 = true;
								break;
							}
						}
						if(fieldInitializationWithParemeter1) {
							break;
						}
					}
				}
				for(UMLAttribute addedAttribute : mapper.getClassDiff().getNextClass().getAttributes()) {
					if((variableName2.equals(addedAttribute.getName()) || variableName2.equals(LANG2.THIS_DOT + addedAttribute.getName()))) {
						for(String parameterName : mapper.getParameterNameList2()) {
							if(assignment2.equals(parameterName) || assignment2.contains(parameterName + ".")) {
								fieldInitializationWithParemeter2 = true;
								break;
							}
						}
						if(fieldInitializationWithParemeter2) {
							break;
						}
					}
				}
			}
			UMLType type1 = null, type2 = null;
			AbstractCall inv1 = null, inv2 = null;
			List<AbstractCall> creations1 = statement1.getCreations();
			for(AbstractCall creation1 : creations1) {
				if(creation1.getString().equals(assignment1) && creation1 instanceof ObjectCreation) {
					ObjectCreation objectCreation = (ObjectCreation)creation1;
					type1 = objectCreation.getType();
					inv1 = objectCreation;
				}
			}
			List<AbstractCall> creations2 = statement2.getCreations();
			for(AbstractCall creation2 : creations2) {
				if(creation2.getString().equals(assignment2) && creation2 instanceof ObjectCreation) {
					ObjectCreation objectCreation = (ObjectCreation)creation2;
					type2 = objectCreation.getType();
					inv2 = objectCreation;
				}
			}
			if(type1 != null && type2 != null) {
				compatibleTypes = type1.compatibleTypes(type2);
			}
			for(AbstractCall invocation1 : statement1.getMethodInvocations()) {
				if(invocation1.getString().equals(assignment1)) {
					inv1 = invocation1;
				}
			}
			for(AbstractCall invocation2 : statement2.getMethodInvocations()) {
				if(invocation2.getString().equals(assignment2)) {
					inv2 = invocation2;
				}
			}
			Map<String, String> map = new LinkedHashMap<>();
			if(mapper.getContainer1().getTypeParameters().size() == mapper.getContainer2().getTypeParameters().size() && mapper.getContainer1().getTypeParameters().size() > 0 && !mapper.getContainer1().getTypeParameters().equals(mapper.getContainer2().getTypeParameters())) {
				//check for consistent type parameter rename
				for(int i=0; i<mapper.getContainer1().getTypeParameters().size(); i++) {
					map.put(mapper.getContainer1().getTypeParameters().get(i).toString(), mapper.getContainer2().getTypeParameters().get(i).toString());
				}
			}
			//in extracted or inlined code the replacements contain the arguments instead of the parameters, i.e., measureLabelSize(this.ctx, ...) instead of
			//textSize = measureLabelSize(scale.ctx, ...); when fitWithPointLabels(scale) is called with this (Chart.js 7e5e29e3),
			//unlike this.speed = speed; whose value is the argument of the call ghosts[i].SetSpeed(ghosts[i].GetMovingSpeed()) (vr-pacman 5ec895d3)
			String argumentizedAssignment1 = mapper.getParameterNameList1().contains(assignment1) ? null : rightHandSide(mapper.getArgumentizedString(statement1), LANG1);
			String argumentizedAssignment2 = mapper.getParameterNameList2().contains(assignment2) ? null : rightHandSide(mapper.getArgumentizedString(statement2), LANG2);
			for(Replacement replacement : replacementInfo.getReplacements()) {
				boolean rightHandSideReplaced = (assignment1.equals(replacement.getBefore()) || replacement.getBefore().equals(argumentizedAssignment1)) &&
						(assignment2.equals(replacement.getAfter()) || replacement.getAfter().equals(argumentizedAssignment2));
				if(replacement.getType().equals(ReplacementType.TYPE)) {
					typeReplacement = true;
					if(string1.contains("new " + replacement.getBefore() + "(") && string2.contains("new " + replacement.getAfter() + "("))
						classInstanceCreationReplacement = true;
					//the type of a variable declaration is a renamed type parameter, i.e., T total = initial; and Element result = seed;
					if(map.containsKey(replacement.getBefore()) && map.get(replacement.getBefore()).equals(replacement.getAfter()))
						typeParameterRename = true;
				}
				else if((replacement.getType().equals(ReplacementType.VARIABLE_NAME) || replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_ARRAY_ACCESS)) &&
						(variableName1.equals(replacement.getBefore()) || variableName1.endsWith(" " + replacement.getBefore()) || variableName1.equals(LANG1.THIS_DOT + replacement.getBefore())) &&
						(variableName2.equals(replacement.getAfter()) || variableName2.endsWith(" " + replacement.getAfter()) || variableName2.equals(LANG2.THIS_DOT + replacement.getAfter())) &&
						!variableName1.equals(LANG1.THIS_DOT + variableName2) && !variableName2.equals(LANG2.THIS_DOT + variableName1))
					variableRename = true;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) && differentFieldsOfTheSameObject(variableName1, variableName2, replacement, mapper))
					variableRename = true;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) &&
						rightHandSideReplaced &&
						!mapper.getContainer1().isConstructor() && !mapper.getContainer2().isConstructor() && !mapper.getContainer1().getName().equals(mapper.getContainer2().getName()) &&
						zeroCallsToExtractedMethodsOrParentMapperWithNonIdenticalSignature(mapper))
					rightHandSideReplacement = true;
				//an assignment to a variable and a store into the element of another array are not two renames, i.e., defaultInters = NULL_INTERCEPTOR_ARRAY; and result[index++] = inter;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) &&
						rightHandSideReplaced &&
						variableReplacedWithElementOfAnotherArray(variableName1, variableName2, replacementInfo))
					rightHandSideReplacement = true;
				//an assignment and the declaration of another variable with another right-hand side, i.e., roundedStart = me.firstTick; and var dataMin = me.dataMin;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) &&
						statement1.getVariableDeclarations().size() != statement2.getVariableDeclarations().size() &&
						rightHandSideReplaced)
					rightHandSideReplacement = true;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_NULL_LITERAL) &&
						rightHandSideReplaced)
					rightHandSideReplacement = true;
				//a field and a local variable assigned the opposite boolean literal, i.e., this.waitForOwnResult = false; and synchronouslyEmitted = true;
				//two local variables can be renamed with the opposite meaning, i.e., boolean useDt = false; and boolean anchorPresent = true;
				else if(replacement.getType().equals(ReplacementType.BOOLEAN_LITERAL) &&
						rightHandSideReplaced &&
						variableName1.strip().startsWith(LANG1.THIS_DOT) != variableName2.strip().startsWith(LANG2.THIS_DOT))
					rightHandSideReplacement = true;
				//an assignment of a boolean literal and the declaration of another variable, i.e., major = true; and var options = me.options;
				//two assignments or two declarations can migrate a flag to an enum, i.e., params.use_mmap = false; and params.load_mode = LLAMA_LOAD_MODE_NONE;
				else if(replacement.getType().equals(ReplacementType.BOOLEAN_REPLACED_WITH_VARIABLE) &&
						statement1.getVariableDeclarations().size() != statement2.getVariableDeclarations().size() &&
						rightHandSideReplaced)
					rightHandSideReplacement = true;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_STRING_LITERAL) &&
						rightHandSideReplaced &&
						!literalReplacedWithConstant(assignment1, assignment2, mapper.getClassDiff()))
					rightHandSideReplacement = true;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_PARENTHESIZED_EXPRESSION) &&
						rightHandSideReplaced)
					rightHandSideReplacement = true;
				else if(replacement.getType().equals(ReplacementType.INFIX_EXPRESSION) &&
						rightHandSideReplaced)
					rightHandSideReplacement = true;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_CAST_EXPRESSION) &&
						rightHandSideReplaced)
					rightHandSideReplacement = true;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_ARRAY_ACCESS) &&
						rightHandSideReplaced)
					rightHandSideReplacement = true;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_CLASS_INSTANCE_CREATION) &&
						rightHandSideReplaced &&
						!referencedParameterForClassInstanceCreationReplacement(replacement, mapper.getContainer1(), mapper.getContainer2()))
					rightHandSideReplacement = true;
				else if(replacement instanceof VariableReplacementWithMethodInvocation &&
						rightHandSideReplaced &&
						!assignment1.startsWith(assignment2) && !assignment2.startsWith(assignment1) &&
						!referencedParameter((VariableReplacementWithMethodInvocation)replacement, mapper.getContainer1(), mapper.getContainer2()))
					rightHandSideReplacement = true;
				else if(replacement.getType().equals(ReplacementType.CLASS_INSTANCE_CREATION) &&
						rightHandSideReplaced)
					classInstanceCreationReplacement = true;
				else if(replacement instanceof MethodInvocationReplacement) {
					AbstractCall invocationBefore = ((MethodInvocationReplacement)replacement).getInvokedOperationBefore();
					AbstractCall invocationAfter = ((MethodInvocationReplacement)replacement).getInvokedOperationAfter();
					if((assignment1.equals(replacement.getBefore()) || assignment1.equals(invocationBefore.actualString())) &&
							(assignment2.equals(replacement.getAfter()) || assignment2.equals(invocationAfter.actualString()))) {
						//the C++ calls of the same function template with other template arguments, i.e., std::make_unique<A>(x) and std::make_unique<B>(), call the same function
						String name1 = withoutTemplateArguments(invocationBefore.getName());
						String name2 = withoutTemplateArguments(invocationAfter.getName());
						if(!name1.contains(name2) && !name2.contains(name1)) {
							rightHandSideReplacement = true;
						}
						//the name, the expression and all the arguments are replaced, i.e., self._to_internal(questions[qid]) -> int(att[row:row + nrows].sum())
						else if(replacement.getType().equals(ReplacementType.METHOD_INVOCATION_NAME_AND_EXPRESSION) && invocationBefore.argumentIntersection(invocationAfter).isEmpty()) {
							rightHandSideReplacement = true;
						}
					}
				}
				else if(replacementInfo.containsReplacement(ReplacementType.CONDITIONAL) &&
						rightHandSideReplaced)
					rightHandSideReplacement = true;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) && map.containsKey(replacement.getBefore()) && map.get(replacement.getBefore()).equals(replacement.getAfter())) {
					typeParameterRename = true;
				}
			}
			if(statement1.ternaryOperatorCoveringEntireFragment() != null && statement2.ternaryOperatorCoveringEntireFragment() == null) {
				TernaryOperatorExpression ternary = statement1.ternaryOperatorCoveringEntireFragment();
				if(!ternary.getThenExpression().getString().equals(assignment2) && !ternary.getElseExpression().getString().equals(assignment2))
					rightHandSideReplacement = true;
			}
			else if(statement2.ternaryOperatorCoveringEntireFragment() != null && statement1.ternaryOperatorCoveringEntireFragment() == null) {
				TernaryOperatorExpression ternary = statement2.ternaryOperatorCoveringEntireFragment();
				if(!ternary.getThenExpression().getString().equals(assignment1) && !ternary.getElseExpression().getString().equals(assignment1))
					rightHandSideReplacement = true;
			}
			if(statement1.getVariableDeclarations().size() == 1 && statement2.getVariableDeclarations().size() == 0 &&
					!statement1.getVariableDeclarations().get(0).getVariableName().equals(variableName2)) {
				variableRename = true;
			}
			else if(statement2.getVariableDeclarations().size() == 1 && statement1.getVariableDeclarations().size() == 0 &&
					!statement2.getVariableDeclarations().get(0).getVariableName().equals(variableName1)) {
				variableRename = true;
			}
			if(inv1 != null && inv2 != null) {
				equalArguments = inv1.equalArguments(inv2) && inv1.arguments().size() > 0;
			}
			//an assignment and the declaration of another variable
			if(statement1.getVariableDeclarations().size() != statement2.getVariableDeclarations().size() && variableRename &&
					propertiesOfDifferentObjects(statement1, statement2, assignment1, assignment2)) {
				rightHandSideReplacement = true;
			}
			//an assignment and the declaration of another variable calling the same function without any variable in common,
			//i.e., const __m128i b1_lo = _mm_and_si128(b0_lo, rgb_mask); and all_alphas16 = _mm_and_si128(all_alphas16, a0); (opencv 3eb143cc),
			//unlike int nodeIndex = allHtml.indexOf(startText); and index = nodes.indexOf(startTable.getTableNode()); under if(startTable != null) (fitnesse 62c8fe4f)
			if(statement1.getVariableDeclarations().size() != statement2.getVariableDeclarations().size() && variableRename &&
					inv1 instanceof OperationInvocation && inv2 instanceof OperationInvocation && inv1.arguments().size() > 0 && inv2.arguments().size() > 0 &&
					inv1.argumentIntersection(inv2).isEmpty() && (inv1.getExpression() == null || !inv1.getExpression().equals(inv2.getExpression())) &&
					!(inv1.arguments().contains(variableName1) && inv2.arguments().contains(variableName2)) &&
					Collections.disjoint(variableNames(statement1), variableNames(statement2)) &&
					!LeafMapping.identicalEnclosingStatement(statement1, statement2)) {
				rightHandSideReplacement = true;
			}
			if(typeReplacement && !compatibleTypes && variableRename && classInstanceCreationReplacement && !equalArguments) {
				return true;
			}
			if(statement1.getVariableDeclarations().size() != statement2.getVariableDeclarations().size() && variableRename && !compatibleTypes &&
					ReplacementUtil.isDefaultValue(assignment1, LANG1) && ReplacementUtil.isDefaultValue(assignment2, LANG2)) {
				return true;
			}
			if(statement1.getVariableDeclarations().size() == 0 && statement2.getVariableDeclarations().size() == 0 && variableRename && variableName1.startsWith("_") != variableName2.startsWith("_")) {
				return true;
			}
			if(mapper.getClassDiff() != null && variableRename) {
				UMLAttribute attr1 = mapper.getClassDiff().findAttributeInOriginalClass(variableName1);
				UMLAttribute attr2 = mapper.getClassDiff().findAttributeInNextClass(variableName2);
				if(attr1 != null && attr2 != null && attr1.getType() != null && attr2.getType() != null &&
						map.containsKey(attr1.getType().toString()) && map.get(attr1.getType().toString()).equals(attr2.getType().toString())) {
					typeParameterRename = true;
				}
			}
			if(variableRename && rightHandSideReplacement && !typeParameterRename) {
				String[] tokens1 = LeafType.splitCamelCase(variableName1);
				String[] tokens2 = LeafType.splitCamelCase(variableName2);
				int commonTokens = 0;
				for(String token1 : tokens1) {
					for(String token2 : tokens2) {
						if(token1.equals(token2)) {
							commonTokens++;
						}
					}
				}
				if(commonTokens < Math.max(tokens1.length, tokens2.length)/2.0) {
					return true;
				}
				for(AbstractCodeFragment fragment : replacementInfo.getStatements2()) {
					if(fragment.getString().startsWith(variableName1 + LANG2.ASSIGNMENT)) {
						return true;
					}
				}
			}
			//without declared types, the initializer is the only evidence, so the same call initialized with a constant instead of a value, or the opposite, is another variable,
			//i.e., const previousWatchQueryOptionsRef = useRef(watchQueryOptions); and const didPreviouslySuspend = useRef(false);
			//unlike arguments replaced with other values, i.e., var pointLabeFont = helpers.fontString(pointLabelFontSize, ...); and var font = helpers.fontString(fontSize, ...);
			//a declared type is evidence of its own, i.e., LogRotationControl logRotationControl = mock(LogRotationControl.class); and StoreFlusher storeFlusher = mock(StoreFlusher.class);
			if(variableRename && inv1 instanceof OperationInvocation && inv2 instanceof OperationInvocation &&
					untypedDeclaration(statement1) && untypedDeclaration(statement2) &&
					inv1.getName().equals(inv2.getName()) && Objects.equals(inv1.getExpression(), inv2.getExpression()) &&
					argumentsReplacedBetweenValueAndConstant(inv1, inv2, statement1, statement2)) {
				return true;
			}
			if(variableRename && inv1 != null && inv2 != null && inv1.differentExpressionNameAndArguments(inv2)) {
				if(inv1.arguments().size() > inv2.arguments().size()) {
					for(String argument : inv1.arguments()) {
						for(AbstractCall invocation1 : statement1.getMethodInvocations()) {
							if(invocation1.getString().equals(argument) && !invocation1.differentExpressionNameAndArguments(inv2)) {
								return false;
							}
						}
					}
				}
				else if(inv1.arguments().size() < inv2.arguments().size()) {
					for(String argument : inv2.arguments()) {
						for(AbstractCall invocation2 : statement2.getMethodInvocations()) {
							if(invocation2.getString().equals(argument) && !inv1.differentExpressionNameAndArguments(invocation2)) {
								return false;
							}
						}
					}
				}
				return true;
			}
			if(variableRename && fieldInitializationWithParemeter1 != fieldInitializationWithParemeter2 && inv2 == null) {
				return true;
			}
			if(variableRename && fieldInitializationWithParemeter1 && fieldInitializationWithParemeter2 &&
					differentFieldsInitializedWithParameters(variableName1, variableName2, assignment1, assignment2, mapper)) {
				return true;
			}
			//the attribute assigned by the first constructor is declared by a parameter property of the second constructor, which is its counterpart,
			//i.e., this.room = room; and this.filter = opts.filter; for constructor(public readonly room: Room, ...) (matrix-js-sdk 17dc1bda event-timeline-set.js)
			if(variableRename && variableName1.startsWith(LANG1.THIS_DOT) && variableName2.startsWith(LANG2.THIS_DOT) && mapper.getContainer2().isConstructor()) {
				String attributeName1 = variableName1.substring(LANG1.THIS_DOT.length());
				String attributeName2 = variableName2.substring(LANG2.THIS_DOT.length());
				if(!attributeName1.equals(attributeName2) &&
						mapper.getContainer2().getParameterDeclarationList().stream().anyMatch(p -> p.isAttribute() && p.getVariableName().equals(attributeName1))) {
					return true;
				}
			}
		}
		else if(string1.contains(LANG1.ASSIGNMENT) && statement1.getString().endsWith(LANG1.STATEMENT_TERMINATION) && string2.contains(LANG2.ASSIGNMENT) && statement2.getString().endsWith(LANG2.STATEMENT_TERMINATION) && containsMethodSignatureOfAnonymousClass1 != containsMethodSignatureOfAnonymousClass2) {
			boolean variableRename = false, rightHandSideReplacement = false;
			String variableName1 = string1.substring(0, string1.indexOf(LANG1.ASSIGNMENT));
			String variableName2 = string2.substring(0, string2.indexOf(LANG2.ASSIGNMENT));
			String assignment1 = statement1.getString().substring(statement1.getString().indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length(), statement1.getString().lastIndexOf(LANG1.STATEMENT_TERMINATION));
			String assignment2 = statement2.getString().substring(statement2.getString().indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), statement2.getString().lastIndexOf(LANG2.STATEMENT_TERMINATION));
			for(Replacement replacement : replacementInfo.getReplacements()) {
				if((replacement.getType().equals(ReplacementType.VARIABLE_NAME) || replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_ARRAY_ACCESS)) &&
						(variableName1.equals(replacement.getBefore()) || variableName1.endsWith(" " + replacement.getBefore()) || variableName1.equals(LANG1.THIS_DOT + replacement.getBefore())) &&
						(variableName2.equals(replacement.getAfter()) || variableName2.endsWith(" " + replacement.getAfter()) || variableName2.equals(LANG2.THIS_DOT + replacement.getAfter())) &&
						!variableName1.equals(LANG1.THIS_DOT + variableName2) && !variableName2.equals(LANG2.THIS_DOT + variableName1))
					variableRename = true;
				else if(assignment1.equals(replacement.getBefore()) && assignment2.equals(replacement.getAfter()))
					rightHandSideReplacement = true;
			}
			if(variableRename && rightHandSideReplacement) {
				return true;
			}
		}
		return false;
	}
	private static String rightHandSide(String assignment, Constants LANG) {
		int start = assignment.indexOf(LANG.ASSIGNMENT);
		int end = assignment.lastIndexOf(LANG.STATEMENT_TERMINATION);
		return start != -1 && end > start ? assignment.substring(start + LANG.ASSIGNMENT.length(), end) : null;
	}


	//the declared variable has no written type, as in JavaScript/TypeScript, Kotlin and Python, or Java var
	private static boolean untypedDeclaration(AbstractCodeFragment statement) {
		if(statement.getVariableDeclarations().size() != 1) {
			return false;
		}
		UMLType type = statement.getVariableDeclarations().get(0).getType();
		return type == null || type.isInferred();
	}

	//every argument is a literal on exactly one side, i.e., useRef(watchQueryOptions) and useRef(false)
	private static boolean argumentsReplacedBetweenValueAndConstant(AbstractCall call1, AbstractCall call2, AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		List<String> arguments1 = call1.arguments();
		List<String> arguments2 = call2.arguments();
		if(arguments1.isEmpty() || arguments1.size() != arguments2.size()) {
			return false;
		}
		for(int i=0; i<arguments1.size(); i++) {
			if(isLiteral(arguments1.get(i), statement1) == isLiteral(arguments2.get(i), statement2)) {
				return false;
			}
		}
		return true;
	}

	public static boolean isLiteral(String expression, AbstractCodeFragment statement) {
		for(List<LeafExpression> literals : List.of(statement.getStringLiterals(), statement.getCharLiterals(), statement.getNumberLiterals(), statement.getNullLiterals(), statement.getBooleanLiterals())) {
			for(LeafExpression literal : literals) {
				if(literal.getString().equals(expression)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean zeroCallsToExtractedMethodsOrParentMapperWithNonIdenticalSignature(UMLOperationBodyMapper mapper) {
		if(mapper.getCallsToExtractedMethod() == 0) {
			return true;
		}
		else if(mapper.getParentMapper() != null) {
			return !mapper.getParentMapper().getContainer1().equals(mapper.getParentMapper().getContainer2());
		}
		return false;
	}

	private static boolean referencedParameterForClassInstanceCreationReplacement(Replacement replacement, VariableDeclarationContainer container1, VariableDeclarationContainer container2) {
		int index1 = -1;
		UMLType type1 = null;
		int index2 = -1;
		UMLType type2 = null;
		if(replacement.getAfter().contains("new ")) {
			int counter = 0;
			for(VariableDeclaration parameter : container1.getParameterDeclarationList()) {
				if(parameter.getVariableName().equals(replacement.getBefore())) {
					index1 = counter;
					type1 = parameter.getType();
				}
				counter++;
			}
			counter = 0;
			for(VariableDeclaration parameter : container2.getParameterDeclarationList()) {
				if(replacement.getAfter().contains(parameter.getVariableName())) {
					index2 = counter;
					type2 = parameter.getType();
				}
				counter++;
			}
		}
		else if(replacement.getBefore().contains("new ")) {
			int counter = 0;
			for(VariableDeclaration parameter : container1.getParameterDeclarationList()) {
				if(replacement.getBefore().contains(parameter.getVariableName())) {
					index1 = counter;
					type1 = parameter.getType();
				}
				counter++;
			}
			counter = 0;
			for(VariableDeclaration parameter : container2.getParameterDeclarationList()) {
				if(parameter.getVariableName().equals(replacement.getAfter())) {
					index2 = counter;
					type2 = parameter.getType();
				}
				counter++;
			}
		}
		if(type1 != null && type2 != null && type1.equals(type2) && index1 == index2) {
			return true;
		}
		return false;
	}

	private static boolean referencedParameter(VariableReplacementWithMethodInvocation replacement, VariableDeclarationContainer container1, VariableDeclarationContainer container2) {
		int index1 = -1;
		UMLType type1 = null;
		int index2 = -1;
		UMLType type2 = null;
		if(replacement.getDirection().equals(Direction.VARIABLE_TO_INVOCATION)) {
			int counter = 0;
			for(VariableDeclaration parameter : container1.getParameterDeclarationList()) {
				if(parameter.getVariableName().equals(replacement.getBefore())) {
					index1 = counter;
					type1 = parameter.getType();
				}
				counter++;
			}
			counter = 0;
			for(VariableDeclaration parameter : container2.getParameterDeclarationList()) {
				if(replacement.getAfter().contains(parameter.getVariableName())) {
					index2 = counter;
					type2 = parameter.getType();
				}
				counter++;
			}
		}
		else if(replacement.getDirection().equals(Direction.INVOCATION_TO_VARIABLE)) {
			int counter = 0;
			for(VariableDeclaration parameter : container1.getParameterDeclarationList()) {
				if(replacement.getBefore().contains(parameter.getVariableName())) {
					index1 = counter;
					type1 = parameter.getType();
				}
				counter++;
			}
			counter = 0;
			for(VariableDeclaration parameter : container2.getParameterDeclarationList()) {
				if(parameter.getVariableName().equals(replacement.getAfter())) {
					index2 = counter;
					type2 = parameter.getType();
				}
				counter++;
			}
		}
		if(type1 != null && type2 != null && type1.equals(type2) && index1 == index2) {
			return true;
		}
		return false;
	}

	protected static boolean operatorExpressionWithEverythingReplaced(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap, Set<Refactoring> newRefactorings, boolean lambdaBodyMapper) {
		Constants LANG1 = PathFileUtils.getLang(statement1.getLocationInfo().getFilePath());
		Constants LANG2 = PathFileUtils.getLang(statement2.getLocationInfo().getFilePath());
		if(!lambdaBodyMapper) {
			for(Refactoring r : newRefactorings) {
				if(r instanceof InvertConditionRefactoring invert) {
					if(invert.getOriginalConditional().getLocationInfo().subsumes(statement1.getLocationInfo()) &&
							invert.getInvertedConditional().getLocationInfo().equals(statement2.getLocationInfo())) {
						return false;
					}
				}
			}
		}
		String string1 = statement1.getString();
		String string2 = statement2.getString();
		if(containsMethodSignatureOfAnonymousClass(string1, LANG1) && string1.contains("\n")) {
			string1 = string1.substring(0, string1.indexOf("\n"));
		}
		if(containsMethodSignatureOfAnonymousClass(string2, LANG2) && string2.contains("\n")) {
			string2 = string2.substring(0, string2.indexOf("\n"));
		}
		List<String> operators1 = statement1.getInfixOperators();
		List<String> operators2 = statement2.getInfixOperators();
		if(operators1.size() == 1 && operators2.size() == 1) {
			String operator1 = operators1.get(0);
			String operator2 = operators2.get(0);
			int indexOfOperator1 = string1.indexOf(operator1);
			int indexOfOperator2 = string2.indexOf(operator2);
			if(indexOfOperator1 != -1 && indexOfOperator2 != -1) {
				String leftOperand1 = string1.substring(0, indexOfOperator1);
				String leftOperand2 = string2.substring(0, indexOfOperator2);
				String rightOperand1 = string1.substring(indexOfOperator1 + operator1.length(), string1.length());
				String rightOperand2 = string2.substring(indexOfOperator2 + operator2.length(), string2.length());
				boolean operatorReplacement = false;
				boolean leftOperandReplacement = false;
				boolean rightOperandReplacement = false;
				for(Replacement replacement : replacementInfo.getReplacements()) {
					if(parameterToArgumentMap.containsValue(replacement.getAfter())) {
						for(String key : parameterToArgumentMap.keySet()) {
							if(parameterToArgumentMap.get(key).equals(replacement.getAfter())) {
								if(leftOperand1.contains(replacement.getBefore()) && leftOperand2.contains(key)) {
									leftOperandReplacement = true;
								}
								if(rightOperand1.contains(replacement.getBefore()) && rightOperand2.contains(key)) {
									rightOperandReplacement = true;
								}
								break;
							}
						}
					}
					if(replacement.getType().equals(ReplacementType.INFIX_OPERATOR)) {
						if(replacement.getBefore().equals(operator1) && replacement.getAfter().equals(operator2)) {
							operatorReplacement = true;
						}
					}
					else if(leftOperand1.contains(replacement.getBefore()) && leftOperand2.contains(replacement.getAfter())) {
						leftOperandReplacement = true;
					}
					else if(rightOperand1.contains(replacement.getBefore()) && rightOperand2.contains(replacement.getAfter())) {
						rightOperandReplacement = true;
					}
				}
				if(operatorReplacement && leftOperandReplacement && rightOperandReplacement) {
					return true;
				}
			}
		}
		else if(replacementInfo.getReplacements().size() > 1) {
			StringBuilder stringBefore = new StringBuilder();
			StringBuilder stringAfter = new StringBuilder();
			for(Replacement replacement : replacementInfo.getReplacements()) {
				if(replacement.getType().equals(ReplacementType.INFIX_OPERATOR)) {
					stringBefore.append(" " + replacement.getBefore() + " ");
					stringAfter.append(" " + replacement.getAfter() + " ");
				}
				else {
					stringBefore.append(replacement.getBefore());
					stringAfter.append(replacement.getAfter());
				}
			}
			if(statement1.getString().startsWith(LANG1.RETURN_SPACE) && statement2.getString().startsWith(LANG2.RETURN_SPACE)) {
				return statement1.getString().equals(LANG1.RETURN_SPACE + stringBefore + LANG1.STATEMENT_TERMINATION) && statement2.getString().equals(LANG2.RETURN_SPACE + stringAfter + LANG2.STATEMENT_TERMINATION);
			}
			else if(statement1.getString().startsWith("if(") && statement2.getString().startsWith("if(")) {
				return statement1.getString().equals("if(" + stringBefore + ")") && statement2.getString().equals("if(" + stringAfter + ")");
			}
			else if(statement1.getString().startsWith("while(") && statement2.getString().startsWith("while(")) {
				return statement1.getString().equals("while(" + stringBefore + ")") && statement2.getString().equals("while(" + stringAfter + ")");
			}
		}
		return false;
	}

	protected static boolean variableDeclarationsWithEverythingReplaced(List<VariableDeclaration> variableDeclarations1,
			List<VariableDeclaration> variableDeclarations2, ReplacementInfo replacementInfo, Constants LANG1, Constants LANG2, VariableDeclarationContainer container1, VariableDeclarationContainer container2, UMLAbstractClassDiff classDiff) {
		if(variableDeclarations1.size() == 1 && variableDeclarations2.size() == 1) {
			boolean typeReplacement = false, variableRename = false, initializerReplacement = false, nullInitializer = false, zeroArgumentClassInstantiation = false, classInstantiationArgumentReplacement = false;
			VariableDeclaration v1 = variableDeclarations1.get(0);
			VariableDeclaration v2 = variableDeclarations2.get(0);
			UMLType type1 = v1.getType();
			UMLType type2 = v2.getType();
			AbstractExpression initializer1 = v1.getInitializer();
			AbstractExpression initializer2 = v2.getInitializer();
			if(initializer1 == null && initializer2 == null) {
				nullInitializer = true;
			}
			else if(initializer1 != null && initializer2 != null) {
				nullInitializer = initializer1.getExpression().equals(LANG1.NULL) || initializer2.getExpression().equals(LANG2.NULL);
				if(initializer1.getCreations().size() == 1 && initializer2.getCreations().size() == 1) {
					AbstractCall creation1 = initializer1.getCreations().get(0);
					AbstractCall creation2 = initializer2.getCreations().get(0);
					if(creation1.arguments().size() == 0 && creation2.arguments().size() == 0) {
						zeroArgumentClassInstantiation = !kotlinCreationsOfSameOrReplacedClass(creation1, creation2, LANG1, LANG2, classDiff);
					}
					else if(creation1.arguments().size() == 1 && creation2.arguments().size() == 1) {
						String argument1 = creation1.arguments().get(0);
						String argument2 = creation2.arguments().get(0);
						for(Replacement replacement : replacementInfo.getReplacements()) {
							if(replacement.getBefore().equals(argument1) && replacement.getAfter().equals(argument2)) {
								classInstantiationArgumentReplacement = true;
								break;
							}
						}
					}
				}
				AbstractCall invocation1 = initializer1.invocationCoveringEntireFragment();
				AbstractCall invocation2 = initializer2.invocationCoveringEntireFragment();
				//a cast added to or removed from the same call keeps the initializer, i.e., Analysis x = analyzer.check(d) -> Success y = (Success) analyzer.check(d),
				//unless a variable is still declared on the other side, as the call result is then unwrapped differently into it,
				//i.e., String dataStore = (String) getAnnotationValue(repo, "dataStore") -> AnnotationValue dataStoreValue = getAnnotationValue(repo, "dataStore"); String dataStore = dataStoreValue.getValue().toString();
				boolean sameCallWithCastChange = invocation1 != null && invocation2 != null && invocation1.actualString().equals(invocation2.actualString()) &&
						container1.getVariableDeclaration(v2.getVariableName()) == null && container2.getVariableDeclaration(v1.getVariableName()) == null;
				if(invocation1 != null && invocation2 != null && invocation1.getCoverage().equals(StatementCoverageType.CAST_CALL) != invocation2.getCoverage().equals(StatementCoverageType.CAST_CALL) &&
						!sameCallWithCastChange) {
					initializerReplacement = true;
				}
			}
			for(Replacement replacement : replacementInfo.getReplacements()) {
				if(replacement.getType().equals(ReplacementType.TYPE) &&
						type1 != null && type1.toQualifiedString().equals(replacement.getBefore()) &&
						type2 != null && type2.toQualifiedString().equals(replacement.getAfter()))
					typeReplacement = true;
				else if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) &&
						v1.getVariableName().equals(replacement.getBefore()) &&
						v2.getVariableName().equals(replacement.getAfter()))
					variableRename = true;
				else if(initializer1 != null && initializer1.getExpression().equals(replacement.getBefore()) &&
						initializer2 != null && initializer2.getExpression().equals(replacement.getAfter())) {
					initializerReplacement = true;
				}
				//a changed call nested in one initializer stands for the other entire initializer, as the call around it is dropped,
				//i.e., storyEstimatesSchema = object({ ..., state: literal("open", "closed"), ... }) -> boardFieldSchema = literal("story_points", "priority", "risk")
				else if(initializer1 != null && initializer2 != null &&
						(nestedCallReplacedWithEntireInitializer(replacement.getBefore(), replacement.getAfter(), initializer1, initializer2) ||
						nestedCallReplacedWithEntireInitializer(replacement.getAfter(), replacement.getBefore(), initializer2, initializer1))) {
					initializerReplacement = true;
				}
			}
			//without declared types (Python, or JavaScript/TypeScript declarations with inferred types), the type cannot support the match
			boolean python = LANG1.equals(Constants.PYTHON) || LANG2.equals(Constants.PYTHON);
			boolean untyped = python || (type1 instanceof InferredType && type2 instanceof InferredType);
			//the initializers keep only literals and operators in common, i.e., paddings = tf.ones_like(outputs) * (-1e9) -> key_attention_bias = keys_padding * -1e9
			if(untyped && variableRename && !initializerReplacement && initializer1 != null && initializer2 != null &&
					onlyLiteralsKept(initializer1, initializer2, v1, v2, replacementInfo, container1, container2)) {
				initializerReplacement = true;
			}
			if(untyped && variableRename && (initializerReplacement || nullInitializer || zeroArgumentClassInstantiation || classInstantiationArgumentReplacement)) {
				boolean thisInitializer = initializer1 != null && initializer1.getExpression().startsWith(LANG1.THIS_DOT) &&
						initializer2 != null && initializer2.getExpression().startsWith(LANG2.THIS_DOT);
				boolean functionLevelScope = container1.getBody() != null && container2.getBody() != null &&
						!v1.isParameter() && !v2.isParameter() &&
						v1.getLocationInfo().getFilePath().equals(v2.getLocationInfo().getFilePath()) &&
						v1.getScope().getEndOffset() == container1.getBody().getCompositeStatement().getLocationInfo().getEndOffset() &&
						v2.getScope().getEndOffset() == container2.getBody().getCompositeStatement().getLocationInfo().getEndOffset();
				//only Python declares every variable at function level, i.e., var declarations of JavaScript at function level are not exempted
				if(!thisInitializer && (!functionLevelScope || !python)) {
					return true;
				}
			}
			//the type is written only in one of the declarations, and thus it cannot support the match of declarations having everything replaced,
			//i.e., var shiftHeld = Input.GetKey(KeyCode.LeftShift) || Input.GetKey(KeyCode.RightShift); and bool shouldDragNotes = (timeline.selectedNotes.Count > 0) || iconUnderMouse; (NotReaper 086df417)
			//but not when a JavaScript declaration, which cannot have a type, is migrated to TypeScript, i.e., const disallowed_values = self[not_name]; and const disallowedValues: string[] = this.filterJson[notName]; (matrix-js-sdk 17dc1bda)
			if(type1.isInferred() != type2.isInferred() && PathFileUtils.isJavaScriptFile(v1.getLocationInfo().getFilePath()) == PathFileUtils.isJavaScriptFile(v2.getLocationInfo().getFilePath()) && variableRename && initializer1 != null && initializer2 != null &&
					!LeafMapping.commonNames(initializer1, initializer2)) {
				return true;
			}
			//a scalar and an array of the same class type are different types, i.e., String sha512 = Util.getSHA512(x) -> String[] parts = IdentityMemo.get(x, Block::statementParts)
			if(typeReplacement && (!type1.compatibleTypes(type2) || type1.getArrayDimension() != type2.getArrayDimension()) && variableRename && (initializerReplacement || nullInitializer || zeroArgumentClassInstantiation || classInstantiationArgumentReplacement)) {
				return true;
			}
			if(type1.equals(type2) && type1.getClassType().equals("int") && variableRename && initializerReplacement) {
				return true;
			}
		}
		return false;
	}

	//the type of a Kotlin variable declared without a type is the class it is initialized with, so the type supports the match,
	//i.e., val fieldsBuffer = Buffer() -> val valuesBuffer = Buffer()
	//or val emptySource = FakeDataSource() -> val emptyRemoteSource = FakeNetworkDataSource(), when FakeDataSource is removed and FakeNetworkDataSource is added,
	//as the renamed classes are not known yet, when the methods of the common classes are matched
	private static boolean kotlinCreationsOfSameOrReplacedClass(AbstractCall call1, AbstractCall call2, Constants LANG1, Constants LANG2, UMLAbstractClassDiff classDiff) {
		if(LANG1.equals(Constants.KOTLIN) && LANG2.equals(Constants.KOTLIN) && call1 instanceof ObjectCreation creation1 && call2 instanceof ObjectCreation creation2) {
			String class1 = creation1.getType().getClassType();
			String class2 = creation2.getType().getClassType();
			UMLModelDiff modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
			return class1.equals(class2) || (modelDiff != null && containsClass(modelDiff.getRemovedClasses(), class1) && containsClass(modelDiff.getAddedClasses(), class2));
		}
		return false;
	}

	private static boolean containsClass(List<UMLClass> classes, String nonQualifiedName) {
		return classes.stream().anyMatch(umlClass -> umlClass.getNonQualifiedName().equals(nonQualifiedName));
	}


	private static boolean nestedCallReplacedWithEntireInitializer(String nested, String entire, AbstractExpression initializer1, AbstractExpression initializer2) {
		AbstractCall call1 = initializer1.invocationCoveringEntireFragment();
		AbstractCall call2 = initializer2.invocationCoveringEntireFragment();
		if(call1 == null || call2 == null || call1.getName().equals(call2.getName()) || !entire.equals(call2.actualString())) {
			return false;
		}
		for(AbstractCall call : initializer1.getMethodInvocations()) {
			if(call != call1 && call.actualString().equals(nested)) {
				return true;
			}
		}
		return false;
	}

	private static boolean onlyLiteralsKept(AbstractExpression initializer1, AbstractExpression initializer2, VariableDeclaration v1, VariableDeclaration v2, ReplacementInfo replacementInfo,
			VariableDeclarationContainer container1, VariableDeclarationContainer container2) {
		List<String> replaced1 = new ArrayList<>();
		List<String> replaced2 = new ArrayList<>();
		for(Replacement replacement : replacementInfo.getReplacements()) {
			if(replacement.getBefore().equals(v1.getVariableName()) && replacement.getAfter().equals(v2.getVariableName())) {
				continue;
			}
			//the same call with a changed receiver or arguments is kept, i.e., -first.objective(first._optima) -> -nimi.objective(nimi._optima)
			if(replacement instanceof MethodInvocationReplacement invocationReplacement &&
					invocationReplacement.getInvokedOperationBefore().getName().equals(invocationReplacement.getInvokedOperationAfter().getName())) {
				return false;
			}
			//a variable replaced with its own initializer is the same value, i.e., inputs_shape -> inputs.get_shape() with inputs_shape = inputs.get_shape()
			if(sameValueByDeclaration(replacement.getBefore(), replacement.getAfter(), container1, container2)) {
				return false;
			}
			if(initializer1.getString().contains(replacement.getBefore()) && initializer2.getString().contains(replacement.getAfter())) {
				replaced1.add(replacement.getBefore());
				replaced2.add(replacement.getAfter());
			}
		}
		if(replaced1.isEmpty()) {
			return false;
		}
		return allNamesReplaced(initializer1, replaced1) && allNamesReplaced(initializer2, replaced2);
	}

	private static boolean sameValueByDeclaration(String before, String after, VariableDeclarationContainer container1, VariableDeclarationContainer container2) {
		for(VariableDeclaration declaration : container1.getAllVariableDeclarations()) {
			if(declaration.getVariableName().equals(before) && declaration.getInitializer() != null && declaration.getInitializer().getString().equals(after)) {
				return true;
			}
		}
		for(VariableDeclaration declaration : container2.getAllVariableDeclarations()) {
			if(declaration.getVariableName().equals(after) && declaration.getInitializer() != null && declaration.getInitializer().getString().equals(before)) {
				return true;
			}
		}
		return false;
	}

	private static boolean allNamesReplaced(AbstractExpression initializer, List<String> replaced) {
		List<String> names = new ArrayList<>();
		for(LeafExpression variable : initializer.getVariables()) {
			names.add(variable.getString());
		}
		for(AbstractCall call : initializer.getMethodInvocations()) {
			names.add(call.actualString());
		}
		for(AbstractCall creation : initializer.getCreations()) {
			names.add(creation.actualString());
		}
		if(names.isEmpty()) {
			return false;
		}
		for(String name : names) {
			boolean covered = false;
			for(String r : replaced) {
				if(r.contains(name)) {
					covered = true;
					break;
				}
			}
			if(!covered) {
				return false;
			}
		}
		return true;
	}

	static String withoutTemplateArguments(String name) {
		int index = name.indexOf('<');
		return index > 0 && name.endsWith(">") ? name.substring(0, index) : name;
	}

	protected static String statementWithoutAnonymous(AbstractCodeFragment statement, AnonymousClassDeclarationObject anonymousClassDeclaration, VariableDeclarationContainer operation) {
		int index = statement.getString().indexOf(anonymousClassDeclaration.toString());
		if(index != -1) {
			return statement.getString().substring(0, index);
		}
		else {
			for(LambdaExpressionObject lambda : statement.getLambdas()) {
				OperationBody body = lambda.getBody();
				if(body != null) {
					List<AbstractCodeFragment> leaves = body.getCompositeStatement().getLeaves();
					for(AbstractCodeFragment leaf : leaves) {
						for(AnonymousClassDeclarationObject anonymousObject : leaf.getAnonymousClassDeclarations()) {
							if(anonymousObject.getLocationInfo().equals(anonymousClassDeclaration.getLocationInfo())) {
								String statementWithoutAnonymous = statementWithoutAnonymous(leaf, anonymousClassDeclaration, operation);
								if(statementWithoutAnonymous != null) {
									return statementWithoutAnonymous;
								}
							}
						}
					}
				}
			}
			List<UMLOperation> anonymousOperations = new ArrayList<UMLOperation>();
			for(AnonymousClassDeclarationObject anonymousObject : statement.getAnonymousClassDeclarations()) {
				for(UMLAnonymousClass anonymousClass : operation.getAnonymousClassList()) {
					if(anonymousClass.getLocationInfo().equals(anonymousObject.getLocationInfo())) {
						anonymousOperations.addAll(anonymousClass.getOperations());
					}
				}
			}
			for(UMLOperation anonymousOperation : anonymousOperations) {
				OperationBody body = anonymousOperation.getBody();
				if(body != null) {
					List<AbstractCodeFragment> leaves = body.getCompositeStatement().getLeaves();
					for(AbstractCodeFragment leaf : leaves) {
						for(AnonymousClassDeclarationObject anonymousObject : leaf.getAnonymousClassDeclarations()) {
							if(anonymousObject.getLocationInfo().equals(anonymousClassDeclaration.getLocationInfo()) ||
									anonymousObject.getLocationInfo().subsumes(anonymousClassDeclaration.getLocationInfo())) {
								return statementWithoutAnonymous(leaf, anonymousClassDeclaration, anonymousOperation);
							}
						}
					}
				}
			}
			for(AbstractCall creation : statement.getCreations()) {
				if(creation instanceof ObjectCreation) {
					ObjectCreation objectCreation = (ObjectCreation)creation;
					if(objectCreation.getAnonymousClassDeclaration() != null &&
							objectCreation.getAnonymousClassDeclaration().equals(anonymousClassDeclaration.toString())) {
						return objectCreation.actualString();
					}
				}
			}
			//check if it is a second anonymous in the argument list
			if(statement.getAnonymousClassDeclarations().indexOf(anonymousClassDeclaration) > 0) {
				String[] anonymousLines = anonymousClassDeclaration.toString().split("\\R");
				if(anonymousLines.length > 1) {
					String methodDeclaration = anonymousLines[1].trim().replaceAll("\\s*final", "final");
					index = statement.getString().indexOf(methodDeclaration);
					if(index != -1) {
						//-2 for new line and curly bracket, might need -3 for CRLF
						return statement.getString().substring(0, index-2);
					}
				}
			}
		}
		return null;
	}

	protected static boolean onlyDifferentInvoker(String s1, String s2,
			AbstractCall invocationCoveringTheEntireStatement1, AbstractCall invocationCoveringTheEntireStatement2) {
		Constants LANG1 = PathFileUtils.getLang(invocationCoveringTheEntireStatement1.getLocationInfo().getFilePath());
		Constants LANG2 = PathFileUtils.getLang(invocationCoveringTheEntireStatement2.getLocationInfo().getFilePath());
		if(invocationCoveringTheEntireStatement1.identicalName(invocationCoveringTheEntireStatement2)) {
			if(invocationCoveringTheEntireStatement1.getExpression() == null && invocationCoveringTheEntireStatement2.getExpression() != null) {
				int index = s1.indexOf(invocationCoveringTheEntireStatement1.getName());
				String s1AfterReplacement = s1.substring(0, index) + invocationCoveringTheEntireStatement2.getExpression() + "." + s1.substring(index);
				if(s1AfterReplacement.equals(s2)) {
					return true;
				}
			}
			else if(invocationCoveringTheEntireStatement1.getExpression() != null && invocationCoveringTheEntireStatement2.getExpression() == null) {
				int index = s2.indexOf(invocationCoveringTheEntireStatement2.getName());
				String s2AfterReplacement = s2.substring(0, index) + invocationCoveringTheEntireStatement1.getExpression() + "." + s2.substring(index);
				if(s2AfterReplacement.equals(s1)) {
					return true;
				}
			}
			else if(invocationCoveringTheEntireStatement1.getExpression() != null && invocationCoveringTheEntireStatement2.getExpression() != null) {
				String s1AfterReplacement = ReplacementUtil.performReplacement(s1, s2, invocationCoveringTheEntireStatement1.getExpression(), invocationCoveringTheEntireStatement2.getExpression(), LANG1, LANG2);
				if(s1AfterReplacement.equals(s2)) {
					return true;
				}
			}
		}
		return false;
	}

	//the statement assigning an expression to a variable, while the other statement uses the expression, i.e., the anonymous class extracted to a variable
	protected static boolean variableDeclaredOnlyInStatement2(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		return statement2.getVariableDeclarations().size() > 0 && statement1.getVariableDeclarations().size() == 0;
	}

	protected static boolean extractedToVariable(String s1, String s2, AbstractCodeFragment statement1, AbstractCodeFragment statement2, ReplacementInfo info) {
		Constants LANG1 = PathFileUtils.getLang(statement1.getLocationInfo().getFilePath());
		String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
		if(!commonSuffix.isEmpty() && commonSuffix.startsWith("new ")) {
			if(variableDeclaredOnlyInStatement2(statement1, statement2)) {
				String prefix1 = s1.substring(0, s1.indexOf(commonSuffix));
				if(!prefix1.isEmpty()) {
					if(prefix1.startsWith(LANG1.RETURN_SPACE)) {
						prefix1 = prefix1.substring(LANG1.RETURN_SPACE.length());
					}
					for(AbstractCodeFragment fragment2 : info.getStatements2()) {
						if(fragment2.getString().contains(prefix1) && fragment2.getString().contains(statement2.getVariableDeclarations().get(0).getVariableName())) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	protected static boolean identicalAfterVariableAndTypeReplacements(String s1, String s2, Set<Replacement> replacements, Constants LANG1, Constants LANG2) {
		String s1AfterReplacements = new String(s1);
		for(Replacement replacement : replacements) {
			String[] replacedCode = replacedCode(replacement, LANG1, LANG2);
			s1AfterReplacements = ReplacementUtil.performReplacement(s1AfterReplacements, s2, replacedCode[0], replacedCode[1], LANG1, LANG2);
		}
		if(s1AfterReplacements.equals(s2)) {
			return true;
		}
		return false;
	}

	//the code before and after a replacement, or their first lines, when the replacement spans several lines, i.e., the signatures of replaced anonymous class declarations
	static String[] replacedCode(Replacement replacement, Constants LANG1, Constants LANG2) {
		String before = replacement.getBefore();
		String after = replacement.getAfter();
		if(before.contains("\n") && after.contains("\n")) {
			before = before.substring(0, before.indexOf("\n"));
			after = after.substring(0, after.indexOf("\n"));
			if(before.endsWith(LANG1.OPEN_BLOCK) && after.endsWith(LANG2.OPEN_BLOCK)) {
				before = before.substring(0, before.length()-1);
				after = after.substring(0, after.length()-1);
			}
		}
		return new String[] {before, after};
	}

	//the declarations of the same position whose type annotations are added, removed or changed, i.e., const survivors = [] -> const survivors: { member: GuildMember, error: Error }[] = []
	protected static List<VariableDeclaration[]> changedTypeAnnotations(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		List<VariableDeclaration[]> changed = new ArrayList<>();
		List<VariableDeclaration> declarations1 = fragment1.getVariableDeclarations();
		List<VariableDeclaration> declarations2 = fragment2.getVariableDeclarations();
		if(declarations1.size() == declarations2.size() &&
				PathFileUtils.getLang(fragment1.getLocationInfo().getFilePath()).equals(PathFileUtils.getLang(fragment2.getLocationInfo().getFilePath()))) {
			for(int i=0; i<declarations1.size(); i++) {
				VariableDeclaration declaration1 = declarations1.get(i);
				VariableDeclaration declaration2 = declarations2.get(i);
				if(declaration1.getType() != null && declaration2.getType() != null && !declaration1.getType().equals(declaration2.getType()) &&
						(typeAnnotation(fragment1, declaration1) != null || typeAnnotation(fragment2, declaration2) != null)) {
					changed.add(new VariableDeclaration[] {declaration1, declaration2});
				}
			}
		}
		return changed;
	}

	//the type annotation following the declared name, i.e., ": Promise<any>[]" in const promises: Promise<any>[] = []
	private static String typeAnnotation(AbstractCodeFragment fragment, VariableDeclaration declaration) {
		String printedAnnotation = declaration.getTypeAnnotation();
		if(printedAnnotation != null) {
			//TypeScript statements are printed, so the source offsets do not index their strings
			String s = fragment.getString();
			String name = declaration.getVariableName();
			if(name != null && (s.contains(name + printedAnnotation) || s.contains(name + "?" + printedAnnotation))) {
				return printedAnnotation;
			}
			return null;
		}
		LocationInfo typeLocation = declaration.getType().getLocationInfo();
		if(typeLocation == null || declaration.getVariableName() == null || !typeLocation.getFilePath().equals(fragment.getLocationInfo().getFilePath())) {
			return null;
		}
		String s = fragment.getString();
		int start = typeLocation.getStartOffset() - fragment.getLocationInfo().getStartOffset();
		int end = typeLocation.getEndOffset() - fragment.getLocationInfo().getStartOffset();
		if(start <= 0 || end > s.length() || start >= end) {
			return null;
		}
		//the name, an optional ?, and the colon with optional whitespace precede the type
		int index = start;
		while(index > 0 && Character.isWhitespace(s.charAt(index - 1))) {
			index--;
		}
		if(index == 0 || s.charAt(index - 1) != ':') {
			return null;
		}
		index--;
		while(index > 0 && Character.isWhitespace(s.charAt(index - 1))) {
			index--;
		}
		int annotationStart = index;
		if(index > 0 && s.charAt(index - 1) == '?') {
			index--;
		}
		if(!s.startsWith(declaration.getVariableName(), index - declaration.getVariableName().length())) {
			return null;
		}
		return s.substring(annotationStart, end);
	}

	protected static String withoutChangedTypeAnnotations(String s, AbstractCodeFragment fragment, AbstractCodeFragment otherFragment) {
		List<VariableDeclaration[]> changed = changedTypeAnnotations(fragment, otherFragment);
		for(VariableDeclaration[] pair : changed) {
			String annotation = typeAnnotation(fragment, pair[0]);
			if(annotation != null) {
				String name = pair[0].getVariableName();
				int index = s.indexOf(name + annotation);
				if(index == -1) {
					index = s.indexOf(name + "?" + annotation);
					if(index != -1) {
						name = name + "?";
					}
				}
				if(index != -1) {
					s = s.substring(0, index + name.length()) + s.substring(index + name.length() + annotation.length());
				}
			}
		}
		return s;
	}

	protected static VariableDeclaration declarationWithArrayInitializer(List<VariableDeclaration> declarations) {
		for(VariableDeclaration declaration : declarations) {
			Constants LANG = PathFileUtils.getLang(declaration.getLocationInfo().getFilePath());
			AbstractExpression initializer = declaration.getInitializer();
			if(initializer != null && initializer.getString().startsWith(LANG.OPEN_ARRAY_INITIALIZER) && initializer.getString().endsWith(LANG.CLOSE_ARRAY_INITIALIZER)) {
				return declaration;
			}
		}
		return null;
	}

	protected static Set<String> subConditionIntersection(List<String> subConditionsAsList1, List<String> subConditionsAsList2, ReplacementInfo info, Constants LANG1, Constants LANG2) {
		Set<String> intersection = new LinkedHashSet<String>();
		//the sub-conditions of the second list with the initializers of variables inlined, computed once for all the sub-conditions of the first list
		Map<String, Set<String>> initializerReplacements = new HashMap<String, Set<String>>();
		for(String c1 : subConditionsAsList1) {
			for(String c2 : subConditionsAsList2) {
				if(c1.equals(c2)) {
					intersection.add(c1);
					break;
				}
				else if(c1.equals("(" + c2)) {
					intersection.add(c2);
					break;
				}
				else if(c1.equals(c2 + ")")) {
					intersection.add(c2);
					break;
				}
				else if(c1.equals(LANG1.NOT + c2) || c1.equals(LANG1.NOT + "(" + c2 + ")")) {
					intersection.add(c2);
					break;
				}
				else if(c2.equals("(" + c1)) {
					intersection.add(c1);
					break;
				}
				else if(c2.equals(c1 + ")")) {
					intersection.add(c1);
					break;
				}
				else if(c2.equals(LANG2.NOT + c1) || c2.equals(LANG2.NOT + "(" + c1 + ")")) {
					intersection.add(c1);
					break;
				}
				else if(c1.contains(" < ") && c2.contains(" < ")) {
					String prefix1 = c1.substring(0, c1.indexOf(" < "));
					String prefix2 = c2.substring(0, c2.indexOf(" < "));
					String suffix1 = c1.substring(c1.indexOf(" < ") + 3);
					String suffix2 = c2.substring(c2.indexOf(" < ") + 3);
					if(prefix1.equals(prefix2) || suffix1.equals(suffix2)) {
						intersection.add(c1);
						break;
					}
				}
				else if(c1.contains("!=") && c2.contains("==")) {
					String prefix1 = c1.substring(0, c1.indexOf("!="));
					String prefix2 = c2.substring(0, c2.indexOf("=="));
					String suffix1 = c1.substring(c1.indexOf("!=")+2);
					String suffix2 = c2.substring(c2.indexOf("==")+2);
					if(prefix1.equals(prefix2) && suffix1.equals(suffix2)) {
						intersection.add(c1);
						break;
					}
				}
				else if(c1.contains("==") && c2.contains("!=")) {
					String prefix1 = c1.substring(0, c1.indexOf("=="));
					String prefix2 = c2.substring(0, c2.indexOf("!="));
					String suffix1 = c1.substring(c1.indexOf("==")+2);
					String suffix2 = c2.substring(c2.indexOf("!=")+2);
					if(prefix1.equals(prefix2) && suffix1.equals(suffix2)) {
						intersection.add(c1);
						break;
					}
				}
				else if(c1.contains(".equals(") && c1.endsWith(")") && c2.contains(".equals(") && c2.endsWith(")")) {
					//check for invoker-argument swap
					String arg1 = c1.substring(c1.indexOf(".equals(") + 8, c1.lastIndexOf(")"));
					String arg2 = c2.substring(c2.indexOf(".equals(") + 8, c2.lastIndexOf(")"));
					String prefix1 = c1.substring(0, c1.indexOf(".equals("));
					String prefix2 = c2.substring(0, c2.indexOf(".equals("));
					if(arg2.equals(prefix1)) {
						boolean pass = false;
						if(arg1.equals(prefix2)) {
							pass = true;
						}
						else {
							if(arg1.startsWith(LANG1.NOT)) {
								arg1 = arg1.substring(1);
							}
							if(prefix2.startsWith(LANG2.NOT)) {
								prefix2 = prefix2.substring(1);
							}
							String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(arg1, prefix2);
							String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(arg1, prefix2);
							if(!commonPrefix.isEmpty() && ! commonSuffix.isEmpty()) {
								pass = true;
							}
						}
						if(pass) {
							intersection.add(arg2);
							break;
						}
					}
					if(arg1.equals(prefix2)) {
						boolean pass = false;
						if(arg2.equals(prefix1)) {
							pass = true;
						}
						else {
							if(arg2.startsWith(LANG2.NOT)) {
								arg2 = arg2.substring(1);
							}
							if(prefix1.startsWith(LANG1.NOT)) {
								prefix1 = prefix1.substring(1);
							}
							String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(arg2, prefix1);
							String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(arg2, prefix1);
							if(!commonPrefix.isEmpty() && ! commonSuffix.isEmpty()) {
								pass = true;
							}
						}
						if(pass) {
							intersection.add(arg1);
							break;
						}
					}
				}
				else if(info != null) {
					if(initializerReplacements.computeIfAbsent(c2, c -> inlinedInitializers(c, info)).contains(c1)) {
						intersection.add(c1);
					}
				}
			}
		}
		return intersection;
	}

	//c2 with a variable declared with an initializer in the statements of the second container replaced by the initializer
	private static Set<String> inlinedInitializers(String c2, ReplacementInfo info) {
		List<Object> shared = info.query2(List.of("inlinedInitializers", c2), fragment2 -> {
			List<String> replaced = inlinedInitializers(c2, fragment2);
			return replaced.isEmpty() ? null : replaced;
		});
		Set<String> result = new HashSet<String>();
		if(shared != null) {
			for(Object replaced : shared) {
				for(Object s : (List<?>)replaced) {
					result.add((String)s);
				}
			}
			return result;
		}
		for(AbstractCodeFragment fragment2 : info.getStatements2()) {
			result.addAll(inlinedInitializers(c2, fragment2));
		}
		return result;
	}

	private static List<String> inlinedInitializers(String c2, AbstractCodeFragment fragment2) {
		List<String> result = new ArrayList<String>();
		for(VariableDeclaration vd : fragment2.getVariableDeclarations()) {
			if(vd.getInitializer() != null && ReplacementUtil.contains(c2, vd.getVariableName())) {
				result.add(ReplacementUtil.performReplacement(c2, vd.getVariableName(), vd.getInitializer().getString()));
			}
		}
		return result;
	}

	private static int checkForInvertedConditionals(List<String> subConditionsAsList1, List<String> subConditionsAsList2, ReplacementInfo info, Constants LANG1, Constants LANG2) {
		int invertedConditionals = 0;
		for(String subCondition1 : subConditionsAsList1) {
			for(String subCondition2 : subConditionsAsList2) {
				if(subCondition1.equals(LANG1.NOT + subCondition2) || subCondition1.equals(LANG1.NOT + "(" + subCondition2 + ")")) {
					Replacement r2 = new Replacement(subCondition1, subCondition2, ReplacementType.INVERT_CONDITIONAL);
					info.addReplacement(r2);
					invertedConditionals++;
					break;
				}
				if(subCondition2.equals(LANG2.NOT + subCondition1) || subCondition2.equals(LANG2.NOT + "(" + subCondition1 + ")")) {
					Replacement r2 = new Replacement(subCondition1, subCondition2, ReplacementType.INVERT_CONDITIONAL);
					info.addReplacement(r2);
					invertedConditionals++;
					break;
				}
				if(subCondition1.contains("==") && subCondition2.contains("!=")) {
					String prefix1 = subCondition1.substring(0, subCondition1.indexOf("==")).trim();
					String prefix2 = subCondition2.substring(0, subCondition2.indexOf("!=")).trim();
					String suffix1 = subCondition1.substring(subCondition1.indexOf("==")+2).trim();
					String suffix2 = subCondition2.substring(subCondition2.indexOf("!=")+2).trim();
					boolean prefixReplaced = false;
					boolean suffixReplaced = false;
					for(Replacement r : info.getReplacements()) {
						if(!r.getBefore().equals(r.getAfter())) {
							if(r.getAfter().equals(prefix1) && r.getAfter().equals(prefix2)) {
								prefixReplaced = true;
							}
							if(r.getAfter().equals(suffix1) && r.getAfter().equals(suffix2)) {
								suffixReplaced = true;
							}
						}
					}
					boolean bothPrefixAndSuffixReplaced = prefixReplaced && suffixReplaced;
					if(prefix1.equals(prefix2) && suffix1.equals(suffix2) && !bothPrefixAndSuffixReplaced) {
						Replacement r2 = new Replacement(subCondition1, subCondition2, ReplacementType.INVERT_CONDITIONAL);
						info.addReplacement(r2);
						invertedConditionals++;
						break;
					}
				}
				else if(subCondition1.contains("!=") && subCondition2.contains("==")) {
					String prefix1 = subCondition1.substring(0, subCondition1.indexOf("!=")).trim();
					String prefix2 = subCondition2.substring(0, subCondition2.indexOf("==")).trim();
					String suffix1 = subCondition1.substring(subCondition1.indexOf("!=")+2).trim();
					String suffix2 = subCondition2.substring(subCondition2.indexOf("==")+2).trim();
					boolean prefixReplaced = false;
					boolean suffixReplaced = false;
					for(Replacement r : info.getReplacements()) {
						if(!r.getBefore().equals(r.getAfter())) {
							if(r.getAfter().equals(prefix1) && r.getAfter().equals(prefix2)) {
								prefixReplaced = true;
							}
							if(r.getAfter().equals(suffix1) && r.getAfter().equals(suffix2)) {
								suffixReplaced = true;
							}
						}
					}
					boolean bothPrefixAndSuffixReplaced = prefixReplaced && suffixReplaced;
					if(prefix1.equals(prefix2) && suffix1.equals(suffix2) && !bothPrefixAndSuffixReplaced) {
						Replacement r2 = new Replacement(subCondition1, subCondition2, ReplacementType.INVERT_CONDITIONAL);
						info.addReplacement(r2);
						invertedConditionals++;
						break;
					}
				}
				else if(subCondition1.contains(".equals(") && subCondition1.endsWith(")") && subCondition2.contains(".equals(") && subCondition2.endsWith(")")) {
					//check for invoker-argument swap
					String arg1 = subCondition1.substring(subCondition1.indexOf(".equals(") + 8, subCondition1.lastIndexOf(")"));
					String arg2 = subCondition2.substring(subCondition2.indexOf(".equals(") + 8, subCondition2.lastIndexOf(")"));
					String prefix1 = subCondition1.substring(0, subCondition1.indexOf(".equals("));
					String prefix2 = subCondition2.substring(0, subCondition2.indexOf(".equals("));
					if(arg2.equals(prefix1)) {
						if(!arg1.equals(prefix2)) {
							int invertCount = 0;
							if(arg1.startsWith(LANG1.NOT)) {
								arg1 = arg1.substring(1);
								invertCount++;
							}
							if(prefix2.startsWith(LANG2.NOT)) {
								prefix2 = prefix2.substring(1);
								invertCount++;
							}
							String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(arg1, prefix2);
							String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(arg1, prefix2);
							if(!commonPrefix.isEmpty() && ! commonSuffix.isEmpty() && invertCount == 1) {
								Replacement r2 = new Replacement(subCondition1, subCondition2, ReplacementType.INVERT_CONDITIONAL);
								info.addReplacement(r2);
								invertedConditionals++;
								break;
							}
						}
					}
					if(arg1.equals(prefix2)) {
						if(!arg2.equals(prefix1)) {
							int invertCount = 0;
							if(arg2.startsWith(LANG2.NOT)) {
								arg2 = arg2.substring(1);
								invertCount++;
							}
							if(prefix1.startsWith(LANG1.NOT)) {
								prefix1 = prefix1.substring(1);
								invertCount++;
							}
							String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(arg2, prefix1);
							String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(arg2, prefix1);
							if(!commonPrefix.isEmpty() && ! commonSuffix.isEmpty() && invertCount == 1) {
								Replacement r2 = new Replacement(subCondition1, subCondition2, ReplacementType.INVERT_CONDITIONAL);
								info.addReplacement(r2);
								invertedConditionals++;
								break;
							}
						}
					}
				}
			}
		}
		return invertedConditionals;
	}

	private static String prepareConditional(String s, Constants LANG) {
		String conditional = s;
		if(s.startsWith("if(") && s.endsWith(")")) {
			conditional = s.substring(3, s.length()-1);
		}
		if(s.startsWith("do(") && s.endsWith(")")) {
			conditional = s.substring(3, s.length()-1);
		}
		if(s.startsWith("while(") && s.endsWith(")")) {
			conditional = s.substring(6, s.length()-1);
		}
		if(s.startsWith(LANG.RETURN_SPACE) && s.endsWith(LANG.STATEMENT_TERMINATION)) {
			conditional = s.substring(LANG.RETURN_SPACE.length(), s.length()-LANG.STATEMENT_TERMINATION.length());
		}
		int indexOfEquals = s.indexOf(LANG.ASSIGNMENT);
		if(indexOfEquals > 0 && s.charAt(indexOfEquals+1) != '=' && s.charAt(indexOfEquals-1) != '!' && s.endsWith(LANG.STATEMENT_TERMINATION)) {
			conditional = s.substring(indexOfEquals+1, s.length()-LANG.STATEMENT_TERMINATION.length());
		}
		return conditional;
	}

	//the ! in a string literal or a JSX text is not a negation, i.e., <Text>See you tomorrow!</Text>;
	//only the literals and texts containing a negation are removed, since removing the others cannot remove one, and removing every literal
	//rewrites the whole statement once per literal, which is quadratic in its size, i.e., var dictionary = ["aa", "aah", ...] of 80,000 words (compass 51c82b9a)
	private static boolean containsNotOperator(String s, AbstractCodeFragment statement, Constants LANG) {
		if(!containsNegation(s, LANG)) {
			return false;
		}
		String code = s;
		for(LeafExpression literal : statement.getStringLiterals()) {
			if(containsNegation(literal.getString(), LANG)) {
				code = code.replace(literal.getString(), "");
			}
		}
		for(JsxElement element : statement.getJsxElements()) {
			for(JsxElement.JsxChild child : element.getChildren()) {
				if(!child.isElement() && !child.string().startsWith("{") && containsNegation(child.string(), LANG)) {
					code = code.replace(child.string(), "");
				}
			}
		}
		return containsNegation(code, LANG);
	}

	private static boolean containsNegation(String s, Constants LANG) {
		return s.contains(LANG.NOT) || s.contains("!");
	}

	protected static boolean commonConditional(String s1, String s2, Map<String, String> parameterToArgumentMap, ReplacementInfo info, AbstractCodeFragment statement1, AbstractCodeFragment statement2, UMLOperationBodyMapper mapper, boolean isomorphic) {
		Constants LANG1 = mapper.LANG1;
		Constants LANG2 = mapper.LANG2;
		Pattern SPLIT_CONDITIONAL_PATTERN = LANG1.equals(Constants.PYTHON) || LANG2.equals(Constants.PYTHON) ? SPLIT_CONDITIONAL_PATTERN_PYTHON : SPLIT_CONDITIONAL_PATTERN_JAVA;
		Set<Replacement> initialReplacements = info.getReplacements();
		Set<Refactoring> refactorings = mapper.getRefactoringsAfterPostProcessing();
		VariableDeclarationContainer container1 = mapper.getContainer1();
		VariableDeclarationContainer container2 = mapper.getContainer2();
		Set<AbstractCodeMapping> mappings = mapper.getMappings();
		UMLOperationBodyMapper parentMapper = mapper.getParentMapper();
		AbstractCall call1 = statement1.creationCoveringEntireFragment();
		ObjectCreation creationCoveringTheEntireStatement1 = call1 instanceof ObjectCreation ? (ObjectCreation)call1 : null;
		AbstractCall call2 = statement2.creationCoveringEntireFragment();
		ObjectCreation creationCoveringTheEntireStatement2 = call2 instanceof ObjectCreation ? (ObjectCreation)call2 : null;
		boolean arrayCreation1 = creationCoveringTheEntireStatement1 != null && creationCoveringTheEntireStatement1.isArray();
		boolean arrayCreation2 = creationCoveringTheEntireStatement2 != null && creationCoveringTheEntireStatement2.isArray();
		if(!arrayCreation1 && !arrayCreation2 && !containsMethodSignatureOfAnonymousClass(s1, LANG1) && !containsMethodSignatureOfAnonymousClass(s2, LANG2) &&
				!containsAnonymousClassWithOperations(statement1) && !containsAnonymousClassWithOperations(statement2)) {
			List<String> ternaryConditionals1 = new ArrayList<>();
			for(TernaryOperatorExpression ternary : statement1.getTernaryOperatorExpressions()) {
				String condition = ternary.getCondition().getString();
				String temp0 = ReplacementUtil.performReplacements(condition, info.getReplacements());
				ternaryConditionals1.add(temp0);
				String thenExpression = ternary.getThenExpression().getString();
				String temp1 = ReplacementUtil.performReplacements(thenExpression, info.getReplacements());
				ternaryConditionals1.add(temp1);
				String elseExpression = ternary.getElseExpression().getString();
				String temp2 = ReplacementUtil.performReplacements(elseExpression, info.getReplacements());
				ternaryConditionals1.add(temp2);
			}
			List<String> ternaryConditionals2 = new ArrayList<>();
			for(TernaryOperatorExpression ternary : statement2.getTernaryOperatorExpressions()) {
				ternaryConditionals2.add(ternary.getCondition().getString());
				ternaryConditionals2.add(ternary.getThenExpression().getString());
				ternaryConditionals2.add(ternary.getElseExpression().getString());
			}
			//the condition of an if statement compared with a statement whose expression became a ternary operator with a condition sharing a variable through a replacement,
			//i.e., the variable assigned in the if statement replaced with the ternary operator, is a candidate conditional replaced with a ternary
			boolean ifConditionOfStatement1 = statement1 instanceof AbstractExpression expression1 && expression1.getOwner() != null &&
					expression1.getOwner().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT);
			boolean containsTernaryOperatorReplacement = false;
			for(Replacement replacement : info.getReplacements()) {
				if(replacement.getAfter().contains(LANG2.TERNARY_CONDITION) && replacement.getAfter().contains(LANG2.TERNARY_ELSE) &&
						!(ifConditionOfStatement1 && !replacement.getBefore().contains(LANG1.TERNARY_CONDITION) && ternaryConditionSharesVariable(statement1, statement2))) {
					containsTernaryOperatorReplacement = true;
				}
			}
			boolean ternaryConditions = !containsTernaryOperatorReplacement && ternaryConditionals1.isEmpty() != ternaryConditionals2.isEmpty() &&
					(statement1.getLocationInfo().getCodeElementType().equals(statement2.getLocationInfo().getCodeElementType()) || statement1 instanceof AbstractExpression);
			if(!ternaryConditions) {
				List<VariableDeclaration> v1 = statement1.getVariableDeclarations();
				List<VariableDeclaration> v2 = statement2.getVariableDeclarations();
				boolean compatibleVariableDeclarations = false;
				if(v1.size() > 0 && v2.size() == 0) {
					if(statement2.getString().startsWith(v1.get(0).getVariableName() + LANG2.ASSIGNMENT)) {
						compatibleVariableDeclarations = true;
					}
				}
				else if(v1.size() == 0 && v2.size() > 0) {
					if(statement1.getString().startsWith(v2.get(0).getVariableName() + LANG1.ASSIGNMENT)) {
						compatibleVariableDeclarations = true;
					}
				}
				else if(v1.size() > 0 && v2.size() > 0) {
					if(v1.toString().equals(v2.toString())) {
						compatibleVariableDeclarations = true;
					}
				}
				ternaryConditions = statement1.getTernaryOperatorExpressions().size() != statement2.getTernaryOperatorExpressions().size() && compatibleVariableDeclarations;
			}
			String AND1 = LANG1.AND.strip();
			String OR1 = LANG1.OR.strip();
			String AND2 = LANG2.AND.strip();
			String OR2 = LANG2.OR.strip();
			//statement1 only declares variables without initializers, i.e., the hoisted var a, b; of generated JavaScript,
			//so the sub-conditions of s1 come only from its variables replaced with conditional expressions
			List<VariableDeclaration> declarations1 = statement1.getVariableDeclarations();
			if(!declarations1.isEmpty() && declarations1.stream().allMatch(v -> v.getInitializer() == null) &&
					(s1.contains(OR1) || s1.contains(AND1)) && !statement1.getString().contains(OR1) && !statement1.getString().contains(AND1)) {
				return false;
			}
			boolean containLogicalOperator = s1.contains(OR1) || s1.contains(AND1) || s2.contains(OR2) || s2.contains(AND2);
			boolean containsNotOperator = containsNotOperator(s1, statement1, LANG1) != containsNotOperator(s2, statement2, LANG2);
			if(call1 == null)
				call1 = statement1.invocationCoveringEntireFragment();
			if(call2 == null)
				call2 = statement2.invocationCoveringEntireFragment();
			if(call1 != null && call2 != null) {
				boolean logicalOperatorInArgs1 = false;
				for(String arg : call1.arguments()) {
					if(arg.contains(OR1) || arg.contains(AND1)) {
						logicalOperatorInArgs1 = true;
						break;
					}
				}
				boolean logicalOperatorInArgs2 = false;
				for(String arg : call2.arguments()) {
					if(arg.contains(OR2) || arg.contains(AND2)) {
						logicalOperatorInArgs2 = true;
						break;
					}
				}
				if(logicalOperatorInArgs1 || logicalOperatorInArgs2) {
					containLogicalOperator = false;
				}
			}
			if(containLogicalOperator || ternaryConditions || containsNotOperator) {
				List<String> subConditionsAsList1 = new ArrayList<String>();
				List<String> subConditionsAsList2 = new ArrayList<String>();
				Map<String, List<LeafExpression>> subConditionMap1 = new LinkedHashMap<>();
				Map<String, List<LeafExpression>> subConditionMap2 = new LinkedHashMap<>();
				Map<String, List<LeafExpression>> subConditionMap = null;
				collectSubConditions(s1, s2, statement1, statement2, ternaryConditionals1, ternaryConditionals2, ternaryConditions, containLogicalOperator, SPLIT_CONDITIONAL_PATTERN, LANG1, LANG2,
						subConditionsAsList1, subConditionsAsList2, subConditionMap1, subConditionMap2);
				Set<String> intersection = subConditionIntersection(subConditionsAsList1, subConditionsAsList2, info, LANG1, LANG2);
				Set<String> intersection2 = null;
				int matches = conditionOnlyFromReplacements(s1, statement1, subConditionsAsList2, LANG1) ? 0 : matchCount(intersection, info, statement1, statement2, LANG1, LANG2);
				boolean pass = pass(subConditionsAsList1, subConditionsAsList2, intersection, matches, LANG1, LANG2);
				int invertedConditionals = 0;
				boolean booleanReturn = statement1.isLastStatementWithBooleanReturn() || statement2.isLastStatementWithBooleanReturn();
				if((pass && info.getReplacements(ReplacementType.TYPE).isEmpty() && validMethodInvocationReplacement(info)) || booleanReturn) {
					IntersectionReplacement r = new IntersectionReplacement(s1, s2, ReplacementType.CONDITIONAL);
					if(!booleanReturn) {
						createLeafMappings(container1, container2, subConditionMap1, subConditionMap2, intersection, r, LANG1, LANG2);
						info.addReplacement(r);
					}
					if(statement1.getVariableDeclarations().size() == 1 && statement2.getVariableDeclarations().size() == 1) {
						String before = statement1.getVariableDeclarations().get(0).getVariableName();
						String after = statement2.getVariableDeclarations().get(0).getVariableName();
						if(!before.equals(after)) {
							Replacement replacement = new Replacement(before, after, ReplacementType.VARIABLE_NAME);
							info.addReplacement(replacement);
						}
					}
					CompositeStatementObject root1 = statement1.getParent();
					CompositeStatementObject root2 = statement2.getParent();
					Set<CompositeStatementObject> ifNodes1 = new LinkedHashSet<>(), ifNodes2 = new LinkedHashSet<>();
					if(root1 != null && root1.getParent() != null && root1.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && !mapper.alreadyMatched1(root1.getParent())) {
						ifNodes1.add(root1.getParent());
						if(hasElseIfBranch(root1.getParent())) {
							ifNodes1.add((CompositeStatementObject)root1.getParent().getStatements().get(1));
						}
					}
					if(root2 != null && root2.getParent() != null && root2.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && !mapper.alreadyMatched2(root2.getParent())) {
						ifNodes2.add(root2.getParent());
						if(hasElseIfBranch(root2.getParent())) {
							ifNodes2.add((CompositeStatementObject)root2.getParent().getStatements().get(1));
						}
					}
					if(root1 != null && root1.getParent() == null && statement1 instanceof CompositeStatementObject && root2 != null && root2.getParent() == null && statement2 instanceof CompositeStatementObject) {
						root1 = (CompositeStatementObject)statement1;
						root2 = (CompositeStatementObject)statement2;
					}
					if(root1 != null && root2 != null) {
						for(CompositeStatementObject innerNode : root1.getInnerNodes()) {
							if(innerNode.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && !mapper.alreadyMatched1(innerNode)) {
								ifNodes1.add(innerNode);
							}
						}
						if(root1.getParent() != null && parentMapper == null) {
							for(CompositeStatementObject innerNode : root1.getParent().getInnerNodes()) {
								if(innerNode.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && !mapper.alreadyMatched1(innerNode)) {
									ifNodes1.add(innerNode);
								}
							}
						}
						for(CompositeStatementObject innerNode : root2.getInnerNodes()) {
							if(innerNode.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && !mapper.alreadyMatched2(innerNode)) {
								ifNodes2.add(innerNode);
							}
						}
						if(root2.getParent() != null && parentMapper == null) {
							for(CompositeStatementObject innerNode : root2.getParent().getInnerNodes()) {
								if(innerNode.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && !mapper.alreadyMatched2(innerNode)) {
									ifNodes2.add(innerNode);
								}
							}
						}
					}
					int identicalIfNodes1 = 0;
					int identicalIfNodes2 = 0;
					if(ifNodes1.size() == ifNodes2.size() && container1.getBody() != null && container2.getBody() != null) {
						List<CompositeStatementObject> innerNodes1 = container1.getBody().getCompositeStatement().getInnerNodes();
						List<CompositeStatementObject> innerNodes2 = container2.getBody().getCompositeStatement().getInnerNodes();
						for(CompositeStatementObject ifNode1 : ifNodes1) {
							if(identicalCompositeInTheOtherContainer(ifNode1, innerNodes2, mapper)) {
								identicalIfNodes1++;
							}
						}
						for(CompositeStatementObject ifNode2 : ifNodes2) {
							if(identicalCompositeInTheOtherContainer(ifNode2, innerNodes1, mapper)) {
								identicalIfNodes2++;
							}
						}
					}
					boolean isomorphicControlStructureCheck = statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && isomorphic;
					if(ifNodes1.size() - identicalIfNodes1 <= ifNodes2.size() - identicalIfNodes2 && ifNodes2.size() - identicalIfNodes2 > 0 && !isomorphicControlStructureCheck) {
						boolean splitConditional = false;
						List<LeafMapping> inferredLeafMappings = new ArrayList<LeafMapping>();
						for(CompositeStatementObject ifNode2 : ifNodes2) {
							List<AbstractExpression> expressions2 = ifNode2.getExpressions();
							if(expressions2.size() > 0 && !statement2.equals(ifNode2) && !ifNode2.getExpressions().contains(statement2) && !containsIdenticalIfNode(ifNodes1, ifNode2) && sequentiallySplitConditional(statement1, ifNode2, statement2, mappings)) {
								AbstractExpression ifExpression2 = expressions2.get(0);
								String conditional = ifExpression2.getString();
								String[] subConditions = SPLIT_CONDITIONAL_PATTERN.split(conditional);
								List<String> subConditionsAsList = new ArrayList<String>();
								subConditionMap = new LinkedHashMap<>();
								for(String s : subConditions) {
									String trimmed = s.trim();
									subConditionsAsList.add(trimmed);
									List<LeafExpression> leafExpressions = ifNode2.findExpression(trimmed);
									if(leafExpressions.size() > 0) {
										subConditionMap.put(trimmed, leafExpressions);
									}
								}
								intersection2 = subConditionIntersection(subConditionsAsList1, subConditionsAsList, info, LANG1, LANG2);
								if(intersection2.isEmpty()) {
									for(AbstractCodeFragment f2 : info.getStatements2()) {
										if(f2.getVariableDeclarations().size() > 0) {
											for(String subCondition : new ArrayList<>(subConditionsAsList)) {
												VariableDeclaration variableDeclaration = f2.getVariableDeclarations().get(0);
												if(subCondition.equals(variableDeclaration.getVariableName()) ||
														subCondition.equals(LANG2.NOT + variableDeclaration.getVariableName())) {
													if(variableDeclaration.getInitializer() != null && !statement2.getString().contains(variableDeclaration.getVariableName())) {
														String cond = variableDeclaration.getInitializer().getString();
														String[] subCond = SPLIT_CONDITIONAL_PATTERN.split(cond);
														for(String s : subCond) {
															String trimmed = s.trim();
															subConditionsAsList.add(trimmed);
															List<LeafExpression> leafExpressions = f2.findExpression(trimmed);
															if(leafExpressions.size() > 0) {
																subConditionMap.put(trimmed, leafExpressions);
															}
														}
														List<LeafExpression> leafExpressions2 = null;
														if(subCondition.startsWith(LANG2.NOT)) {
															leafExpressions2 = ifExpression2.findExpression(subCondition.substring(1));
															leafExpressions2.addAll(ifExpression2.findExpression(subCondition));
														}
														else {
															leafExpressions2 = ifExpression2.findExpression(subCondition);
														}
														if(leafExpressions2.size() > 0) {
															List<LeafExpression> leafExpressions1 = new ArrayList<LeafExpression>();
															for(CompositeStatementObject ifNode1 : ifNodes1) {
																leafExpressions1.addAll(ifNode1.findExpression(cond));
																//add possible parent prefix expressions
																leafExpressions1.addAll(ifNode1.findExpression(LANG1.NOT + cond));
																leafExpressions1.addAll(ifNode1.findExpression(LANG1.NOT + "(" + cond + ")"));
															}
															if(leafExpressions1.isEmpty()) {
																String newCond = cond;
																for(AbstractCodeFragment f : info.getStatements2()) {
																	if(!f.equals(f2) && f.getVariableDeclarations().size() > 0) {
																		for(String s : subCond) {
																			VariableDeclaration variable = f.getVariableDeclarations().get(0);
																			if(s.equals(variable.getVariableName()) && variable.getInitializer() != null) {
																				newCond = newCond.replace(variable.getVariableName(), variable.getInitializer().getString());
																			}
																		}
																	}
																}
																for(CompositeStatementObject ifNode1 : ifNodes1) {
																	leafExpressions1.addAll(ifNode1.findExpression(newCond));
																	//add possible parent prefix expressions
																	leafExpressions1.addAll(ifNode1.findExpression(LANG1.NOT + newCond));
																	leafExpressions1.addAll(ifNode1.findExpression(LANG1.NOT + "(" + newCond + ")"));
																}
															}
															if(leafExpressions1.size() == leafExpressions2.size()) {
																for(int i=0; i<leafExpressions1.size(); i++) {
																	LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), leafExpressions2.get(i), container1, container2);
																	inferredLeafMappings.add(leafMapping);
																}
															}
															if(leafExpressions1.size() > 0) {
																leafExpressions2 = f2.findExpression(cond);
																if(leafExpressions2.size() > 0) {
																	LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(0), leafExpressions2.get(0), container1, container2);
																	inferredLeafMappings.add(leafMapping);
																}
															}
														}
													}
												}
											}
										}
									}
									intersection2 = subConditionIntersection(subConditionsAsList1, subConditionsAsList, info, LANG1, LANG2);
								}
								int matches2 = matchCount(intersection2, info, statement1, statement2, LANG1, LANG2);
								boolean pass2 = pass(subConditionsAsList1, subConditionsAsList, intersection2, matches2, LANG1, LANG2);
								if(pass2 && !intersection.containsAll(intersection2)) {
									Set<AbstractCodeFragment> additionallyMatchedStatements2 = new LinkedHashSet<>();
									additionallyMatchedStatements2.add(ifNode2);
									CompositeReplacement composite = new CompositeReplacement(statement1.getString(), ifNode2.getString(), new LinkedHashSet<>(), additionallyMatchedStatements2);
									info.addReplacement(composite);
									splitConditional = true;
									invertedConditionals = checkForInvertedConditionals(subConditionsAsList1, subConditionsAsList, info, LANG1, LANG2);
								}
								else if(statement1 instanceof CompositeStatementObject) {
									CompositeStatementObject composite1 = (CompositeStatementObject)statement1;
									for(AbstractExpression expression : composite1.getExpressions()) {
										String originalConditional1 = prepareConditional(expression.getString(), LANG1);
										String[] originalSubConditions1 = SPLIT_CONDITIONAL_PATTERN.split(originalConditional1);
										List<String> originalSubConditionsAsList1 = new ArrayList<String>();
										for(String s : originalSubConditions1) {
											originalSubConditionsAsList1.add(s.trim());
										}
										for(LeafMapping commonElement : r.getSubExpressionMappings()) {
											originalSubConditionsAsList1.remove(commonElement.getFragment1().getString());
										}
										for(String subCondition1 : originalSubConditionsAsList1) {
											for(String subCondition2 : subConditionsAsList) {
												if(subCondition1.equals(subCondition2)) {
													boolean replacementFound = false;
													for(Replacement initialReplacement : initialReplacements) {
														if(subCondition1.contains(initialReplacement.getBefore())) {
															replacementFound = true;
															break;
														}
													}
													if(!replacementFound) {
														Set<AbstractCodeFragment> additionallyMatchedStatements2 = new LinkedHashSet<>();
														additionallyMatchedStatements2.add(ifNode2);
														CompositeReplacement composite = new CompositeReplacement(statement1.getString(), ifNode2.getString(), new LinkedHashSet<>(), additionallyMatchedStatements2);
														info.addReplacement(composite);
														splitConditional = true;
													}
												}
												if((subCondition1.endsWith(" != null") && subCondition2.endsWith(" != null")) ||
														(subCondition1.endsWith(" == null") && subCondition2.endsWith(" == null"))) {
													String prefix1 = subCondition1.substring(0, subCondition1.length() - 8);
													String prefix2 = subCondition2.substring(0, subCondition2.length() - 8);
													for(AbstractCodeMapping mapping : mappings) {
														VariableDeclaration variableDeclaration1 = mapping.getFragment1().getVariableDeclaration(prefix1);
														VariableDeclaration variableDeclaration2 = mapping.getFragment2().getVariableDeclaration(prefix1);
														if(variableDeclaration1 != null && variableDeclaration2 != null) {
															boolean relatedVariables = false;
															if(variableDeclaration1.getInitializer() != null && variableDeclaration1.getInitializer().getExpression().startsWith(prefix2 + ".")) {
																relatedVariables = true;
															}
															if(variableDeclaration2.getInitializer() != null && variableDeclaration2.getInitializer().getExpression().startsWith(prefix2 + ".")) {
																relatedVariables = true;
															}
															if(relatedVariables) {
																Set<AbstractCodeFragment> additionallyMatchedStatements2 = new LinkedHashSet<>();
																additionallyMatchedStatements2.add(ifNode2);
																CompositeReplacement composite = new CompositeReplacement(statement1.getString(), ifNode2.getString(), new LinkedHashSet<>(), additionallyMatchedStatements2);
																info.addReplacement(composite);
																splitConditional = true;
																break;
															}
														}
													}
												}
												String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(subCondition1, subCondition2);
												String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(subCondition1, subCondition2);
												if(commonPrefix.isEmpty() && !commonSuffix.isEmpty()) {
													int endIndexS1 = subCondition1.lastIndexOf(commonSuffix);
													String diff1 = subCondition1.substring(0, endIndexS1);
													int endIndexS2 = subCondition2.lastIndexOf(commonSuffix);
													String diff2 = subCondition2.substring(0, endIndexS2);
													for(AbstractCodeFragment fragment2 : info.getStatements2()) {
														if(fragment2.getVariableDeclarations().size() > 0) {
															VariableDeclaration variableDeclaration = fragment2.getVariableDeclarations().get(0);
															if(variableDeclaration.getVariableName().equals(diff2) && variableDeclaration.getInitializer() != null &&
																	variableDeclaration.getInitializer().getString().equals(diff1)) {
																Set<AbstractCodeFragment> additionallyMatchedStatements2 = new LinkedHashSet<>();
																additionallyMatchedStatements2.add(ifNode2);
																CompositeReplacement composite = new CompositeReplacement(statement1.getString(), ifNode2.getString(), new LinkedHashSet<>(), additionallyMatchedStatements2);
																info.addReplacement(composite);
																splitConditional = true;
																ExtractVariableRefactoring extract = new ExtractVariableRefactoring(variableDeclaration, container1, container2, parentMapper != null);
																List<LeafExpression> subExpressions = expression.findExpression(variableDeclaration.getInitializer().getString());
																for(LeafExpression subExpression : subExpressions) {
																	LeafMapping leafMapping = new LeafMapping(subExpression, variableDeclaration.getInitializer(), container1, container2);
																	extract.addSubExpressionMapping(leafMapping);
																}
																refactorings.add(extract);
																break;
															}
														}
													}
												}
												else if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty()) {
													int beginIndexS1 = subCondition1.indexOf(commonPrefix) + commonPrefix.length();
													int endIndexS1 = subCondition1.lastIndexOf(commonSuffix);
													String diff1 = beginIndexS1 > endIndexS1 ? "" :	subCondition1.substring(beginIndexS1, endIndexS1);
													int beginIndexS2 = subCondition2.indexOf(commonPrefix) + commonPrefix.length();
													int endIndexS2 = subCondition2.lastIndexOf(commonSuffix);
													String diff2 = beginIndexS2 > endIndexS2 ? "" :	subCondition2.substring(beginIndexS2, endIndexS2);
													for(Replacement replacement : info.getReplacements()) {
														if(diff1.contains(replacement.getBefore()) && diff2.contains(replacement.getAfter())) {
															String tmp = diff2.replace(replacement.getAfter(), replacement.getBefore());
															if(tmp.equals(diff1) || (tmp.length() == diff1.length() && StringDistance.editDistance(diff1, tmp) <= 1)) {
																Set<AbstractCodeFragment> additionallyMatchedStatements2 = new LinkedHashSet<>();
																additionallyMatchedStatements2.add(ifNode2);
																CompositeReplacement composite = new CompositeReplacement(statement1.getString(), ifNode2.getString(), new LinkedHashSet<>(), additionallyMatchedStatements2);
																info.addReplacement(composite);
																splitConditional = true;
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
						}
						boolean equalIfNodeNumberWithInvertedConditional = ifNodes1.size() == ifNodes2.size() && invertedConditionals > 0;
						if(splitConditional && !equalIfNodeNumberWithInvertedConditional) {
							List<Replacement> compositeReplacements = info.getReplacements(ReplacementType.COMPOSITE);
							Set<AbstractCodeFragment> splitConditionals = new LinkedHashSet<>();
							if(statement2 instanceof AbstractExpression) {
								CompositeStatementObject owner = ((AbstractExpression)statement2).getOwner();
								if(owner != null)
									splitConditionals.add(owner);
							}
							else {
								splitConditionals.add(statement2);
							}
							for(Replacement compositeReplacement : compositeReplacements) {
								splitConditionals.addAll(((CompositeReplacement)compositeReplacement).getAdditionallyMatchedStatements2());
							}
							if(sequentiallySplitConditionals(statement1, splitConditionals, mappings, info)) {
								SplitConditionalRefactoring split = ReplaceTernaryWithConditionalRefactoring.isTernaryReplacedWithConditional(statement1, splitConditionals) ?
										new ReplaceTernaryWithConditionalRefactoring(statement1, splitConditionals, container1, container2) :
										new SplitConditionalRefactoring(statement1, splitConditionals, container1, container2);
								//special handling for conflicting split conditionals
								boolean splitConditionalConflict = false;
								Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<Refactoring>();
								for(Refactoring refactoring : refactorings) {
									if(refactoring instanceof SplitConditionalRefactoring) {
										SplitConditionalRefactoring oldSplit = (SplitConditionalRefactoring)refactoring;
										if(split.getOriginalConditional().equals(oldSplit.getOriginalConditional()) && !split.equals(oldSplit)) {
											splitConditionalConflict = true;
											refactoringsToBeRemoved.add(refactoring);
											break;
										}
									}
								}
								refactorings.removeAll(refactoringsToBeRemoved);
								if(!splitConditionalConflict) {
									refactorings.add(split);
									createLeafMappings(container1, container2, subConditionMap1, subConditionMap2, intersection, split, LANG1, LANG2);
									createLeafMappings(container1, container2, subConditionMap1, subConditionMap, intersection2, split, LANG1, LANG2);
									for(LeafMapping leafMapping : inferredLeafMappings) {
										split.addSubExpressionMapping(leafMapping);
									}
								}
							}
						}
						checkForMergeConditionals(statement1, statement2, mapper, refactorings, container1, container2,
								mappings, subConditionsAsList2, subConditionMap1, subConditionMap2, subConditionMap,
								intersection, intersection2, ifNodes1, ifNodes2, info, parameterToArgumentMap, LANG1, LANG2);
					}
					else if(ifNodes1.size() > ifNodes2.size()) {
						checkForMergeConditionals(statement1, statement2, mapper, refactorings, container1, container2,
								mappings, subConditionsAsList2, subConditionMap1, subConditionMap2, subConditionMap,
								intersection, intersection2, ifNodes1, ifNodes2, info, parameterToArgumentMap, LANG1, LANG2);
						if(ternaryConditionals2.size() > 0 && ternaryConditionals1.size() == 0) {
							for(CompositeStatementObject comp1 : ifNodes1) {
								List<AbstractCodeFragment> leaves1 = comp1.getLeaves();
								for(AbstractCodeFragment leaf1 : leaves1) {
									for(String s : subConditionMap2.keySet()) {
										List<LeafExpression> leafExpressions1 = leaf1.findExpression(s);
										List<LeafExpression> leafExpressions2 = subConditionMap2.get(s);
										if(leafExpressions1.size() == leafExpressions2.size()) {
											for(int i=0; i<leafExpressions1.size(); i++) {
												LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), leafExpressions2.get(i), container1, container2);
												r.addSubExpressionMapping(leafMapping);
											}
											break;
										}
									}
								}
							}
						}
					}
				}
				invertedConditionals = checkForInvertedConditionals(subConditionsAsList1, subConditionsAsList2, info, LANG1, LANG2);
				boolean onlyInfixOperatorReplacementsFound = false;
				if(matches == 0 && invertedConditionals == 0 && intersection.size() > 0) {
					int count = 0;
					boolean invalidReplacement = false;
					for(Replacement r : initialReplacements) {
						if(!r.getType().equals(ReplacementType.CONDITIONAL) && !r.getType().equals(ReplacementType.INVERT_CONDITIONAL) &&
								!r.getType().equals(ReplacementType.NULL_LITERAL_CHECK_REPLACED_WITH_OPTIONAL_IS_EMPTY_CHECK) &&
								!r.getType().equals(ReplacementType.NULL_LITERAL_CHECK_REPLACED_WITH_OPTIONAL_IS_PRESENT_CHECK) &&
								!r.getType().equals(ReplacementType.NULL_LITERAL_REPLACED_WITH_OPTIONAL_EMPTY)) {
							count++;
							if((r.getBefore().equals("<") && r.getAfter().equals("!=")) ||
									(r.getBefore().equals(">") && r.getAfter().equals("!=")) ||
									(r.getBefore().equals("<=") && r.getAfter().equals("!=")) ||
									(r.getBefore().equals(">=") && r.getAfter().equals("!=")) ||
									(r.getBefore().equals("<") && r.getAfter().equals("==")) ||
									(r.getBefore().equals(">") && r.getAfter().equals("==")) ||
									(r.getBefore().equals("<=") && r.getAfter().equals("==")) ||
									(r.getBefore().equals(">=") && r.getAfter().equals("=="))) {
								invalidReplacement = true;
							}
						}
					}
					boolean singleNullCheck = false;
					if(intersection.size() == 1) {
						String element = intersection.iterator().next();
						if(element.contains("== null") || element.contains("!= null")) {
							singleNullCheck = true;
						}
					}
					if(count > 0 && !singleNullCheck && !invalidReplacement && info.getReplacements(ReplacementType.INFIX_OPERATOR).size() == count) {
						boolean elseIf1 = isElseIfBranch(statement1, statement1.getParent());
						boolean elseIf2 = isElseIfBranch(statement2, statement2.getParent());
						if(elseIf1 == elseIf2)
							onlyInfixOperatorReplacementsFound = true;
					}
				}
				if((invertedConditionals > 0 || matches > 0 || onlyInfixOperatorReplacementsFound) && info.getReplacements(ReplacementType.TYPE).isEmpty() && validMethodInvocationReplacement(info) && !includesLocalVariable(statement1, statement2, intersection, container1, container2, LANG1, LANG2)) {
					boolean booleanOperatorReversed = invertedOperators(info, statement1, LANG1, LANG2);
					if(matches == invertedConditionals && (booleanOperatorReversed || !containLogicalOperator)) {
						if(statement1 instanceof AbstractExpression) {
							CompositeStatementObject owner = ((AbstractExpression)statement1).getOwner();
							if(owner != null) {
								InvertConditionRefactoring invert = new InvertConditionRefactoring(owner, statement2, container1, container2);
								refactorings.add(invert);
							}
						}
						//a call statement is not a conditional, i.e., latch.await(2, TimeUnit.SECONDS) -> if(!latch.await(time, timeUnit)) (architecture-samples 515e82c9)
						else if(!(statement2 instanceof AbstractExpression && statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.EXPRESSION_STATEMENT))) {
							InvertConditionRefactoring invert = new InvertConditionRefactoring(statement1, statement2, container1, container2);
							refactorings.add(invert);
						}
					}
					if(ternaryConditions) {
						if(statement1 instanceof AbstractExpression) {
							CompositeStatementObject owner = ((AbstractExpression)statement1).getOwner();
							if(owner != null && owner.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
								ReplaceConditionalWithTernaryRefactoring replace = new ReplaceConditionalWithTernaryRefactoring(owner, statement2, container1, container2);
								for(Replacement r : info.getReplacements()) {
									if(r instanceof IntersectionReplacement) {
										IntersectionReplacement intersectionReplacent = (IntersectionReplacement)r;
										for(LeafMapping leafMapping : intersectionReplacent.getSubExpressionMappings()) {
											replace.addSubExpressionMapping(leafMapping);
										}
									}
								}
								refactorings.add(replace);
							}
						}
					}
					return true;
				}
				if(!pass && statement1 instanceof AbstractExpression && !(statement2 instanceof AbstractExpression)) {
					AbstractCall invocation1 = statement1.invocationCoveringEntireFragment();
					if(invocation1 != null) {
						for(AbstractCall invocation2 : statement2.getMethodInvocations()) {
							if(invocation1.compatibleName(invocation2, true) && invocation1.arguments().size() == invocation2.arguments().size()) {
								if(subConditionsAsList2.size() > 1) {
									IntersectionReplacement r = new IntersectionReplacement(s1, s2, ReplacementType.CONDITIONAL);
									LeafMapping leafMapping = new LeafMapping(invocation1, invocation2, container1, container2);
									r.addSubExpressionMapping(leafMapping);
									info.addReplacement(r);
								}
								if(statement1.getString().contains(LANG1.NOT + invocation1.actualString()) && !statement2.getString().contains(LANG2.NOT + invocation2.actualString())) {
									Replacement r2 = new Replacement(LANG1.NOT + invocation1.actualString(), invocation2.actualString(), ReplacementType.INVERT_CONDITIONAL);
									info.addReplacement(r2);
								}
								else if(!statement1.getString().contains(LANG1.NOT + invocation1.actualString()) && statement2.getString().contains(LANG2.NOT + invocation2.actualString())) {
									Replacement r2 = new Replacement(invocation1.actualString(), LANG2.NOT + invocation2.actualString(), ReplacementType.INVERT_CONDITIONAL);
									info.addReplacement(r2);
								}
								return true;
							}
						}
					}
				}
			}
			if(s1.contains(" >= ") && s2.contains(" <= ")) {
				Replacement r = invertConditionalDirection(s1, s2, " >= ", " <= ");
				if(r != null) {
					info.addReplacement(r);
					return true;
				}
			}
			if(s1.contains(" <= ") && s2.contains(" >= ")) {
				Replacement r = invertConditionalDirection(s1, s2, " <= ", " >= ");
				if(r != null) {
					info.addReplacement(r);
					return true;
				}
			}
			if(s1.contains(" > ") && s2.contains(" < ")) {
				Replacement r = invertConditionalDirection(s1, s2, " > ", " < ");
				if(r != null) {
					info.addReplacement(r);
					return true;
				}
			}
			if(s1.contains(" < ") && s2.contains(" > ")) {
				Replacement r = invertConditionalDirection(s1, s2, " < ", " > ");
				if(r != null) {
					info.addReplacement(r);
					return true;
				}
			}
		}
		return false;
	}

	//statement1 has no logical operators and none of the sub-conditions of statement2, thus their common sub-conditions exist only in an expression of statement2 replacing a variable or
	//an argument of statement1, i.e., if(equal(this.variables, variables)) -> if(!useDisposableObservable && (fromLink || !this.linkSubscription)), when variables is replaced with
	//(fromLink || !this.linkSubscription) (apollo-client 6aa6fd31 ObservableQuery.ts), unlike onBattery = plugType == NONE; -> onBattery = plugType == NONE && (...); (android 910397f2)
	private static boolean conditionOnlyFromReplacements(String s1, AbstractCodeFragment statement1, List<String> subConditionsAsList2, Constants LANG1) {
		String original = statement1.getString();
		return (s1.contains(LANG1.OR) || s1.contains(LANG1.AND)) && !original.contains(LANG1.OR) && !original.contains(LANG1.AND) &&
				subConditionsAsList2.stream().noneMatch(original::contains);
	}

	//the sub-conditions of the two statements, split at the logical and ternary operators, and the expressions of each statement matching them;
	//separate from commonConditional to keep it under the 8000-byte limit of JIT compilation
	private static void collectSubConditions(String s1, String s2, AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			List<String> ternaryConditionals1, List<String> ternaryConditionals2, boolean ternaryConditions, boolean containLogicalOperator,
			Pattern SPLIT_CONDITIONAL_PATTERN, Constants LANG1, Constants LANG2, List<String> subConditionsAsList1, List<String> subConditionsAsList2,
			Map<String, List<LeafExpression>> subConditionMap1, Map<String, List<LeafExpression>> subConditionMap2) {
		if(ternaryConditions && (!containLogicalOperator || statement1 instanceof AbstractExpression)) {
			if((ternaryConditionals1.isEmpty() && ternaryConditionals2.size() > 0) || statement1.getTernaryOperatorExpressions().size() < statement2.getTernaryOperatorExpressions().size()) {
				String conditional1 = prepareConditional(s1, LANG1);
				if(statement1.getTernaryOperatorExpressions().size() > 0) {
					List<LeafExpression> leafExpressions = statement1.findExpression(conditional1);
					if(leafExpressions.size() > 0) {
						subConditionMap1.put(conditional1, leafExpressions);
						subConditionsAsList1.add(conditional1);
					}
				}
				String[] subConditions1 = SPLIT_CONDITIONAL_PATTERN.split(conditional1);
				for(String s : subConditions1) {
					String trimmed = s.trim();
					subConditionsAsList1.add(trimmed);
					List<LeafExpression> leafExpressions = statement1.findExpression(trimmed);
					if(leafExpressions.size() > 0) {
						subConditionMap1.put(trimmed, leafExpressions);
					}
				}
				if(statement1.getTernaryOperatorExpressions().size() > 0) {
					for(TernaryOperatorExpression expr2 : statement2.getTernaryOperatorExpressions()) {
						String conditional2 = prepareConditional(expr2.getString(), LANG2);
						List<LeafExpression> leafExpressions = statement2.findExpression(conditional2);
						if(leafExpressions.size() > 0) {
							subConditionMap2.put(conditional2, leafExpressions);
							subConditionsAsList2.add(conditional2);
						}
					}
				}
				for(String ternaryConditional : ternaryConditionals2) {
					String conditional2 = prepareConditional(ternaryConditional, LANG2);
					String[] subConditions2 = SPLIT_CONDITIONAL_PATTERN.split(conditional2);
					for(String s : subConditions2) {
						String trimmed = s.trim();
						subConditionsAsList2.add(trimmed);
						List<LeafExpression> leafExpressions = statement2.findExpression(trimmed);
						LeafExpression expressionMatchingTernaryComponent = null;
						int matchCount = 0;
						for(LeafExpression l : leafExpressions) {
							for(TernaryOperatorExpression ternary : statement2.getTernaryOperatorExpressions()) {
								if(l.getLocationInfo().equals(ternary.getCondition().getLocationInfo())) {
									expressionMatchingTernaryComponent = l;
									matchCount++;
								}
								if(l.getLocationInfo().equals(ternary.getThenExpression().getLocationInfo())) {
									expressionMatchingTernaryComponent = l;
									matchCount++;
								}
								if(l.getLocationInfo().equals(ternary.getElseExpression().getLocationInfo())) {
									expressionMatchingTernaryComponent = l;
									matchCount++;
								}
							}
						}
						if(leafExpressions.size() > 0) {
							if(matchCount == 1) {
								subConditionMap2.put(trimmed, List.of(expressionMatchingTernaryComponent));
							}
							else {
								subConditionMap2.put(trimmed, leafExpressions);
							}
						}
					}
				}
			}
			else if((ternaryConditionals2.isEmpty() && ternaryConditionals1.size() > 0) || statement1.getTernaryOperatorExpressions().size() > statement2.getTernaryOperatorExpressions().size()) {
				if(statement2.getTernaryOperatorExpressions().size() > 0) {
					for(TernaryOperatorExpression expr1 : statement1.getTernaryOperatorExpressions()) {
						String conditional1 = prepareConditional(expr1.getString(), LANG1);
						List<LeafExpression> leafExpressions = statement1.findExpression(conditional1);
						if(leafExpressions.size() > 0) {
							subConditionMap1.put(conditional1, leafExpressions);
							subConditionsAsList1.add(conditional1);
						}
					}
				}
				for(String ternaryConditional : ternaryConditionals1) {
					String conditional1 = prepareConditional(ternaryConditional, LANG1);
					String[] subConditions1 = SPLIT_CONDITIONAL_PATTERN.split(conditional1);
					for(String s : subConditions1) {
						String trimmed = s.trim();
						subConditionsAsList1.add(trimmed);
						List<LeafExpression> leafExpressions = statement1.findExpression(trimmed);
						LeafExpression expressionMatchingTernaryComponent = null;
						int matchCount = 0;
						for(LeafExpression l : leafExpressions) {
							for(TernaryOperatorExpression ternary : statement1.getTernaryOperatorExpressions()) {
								if(l.getLocationInfo().equals(ternary.getCondition().getLocationInfo())) {
									expressionMatchingTernaryComponent = l;
									matchCount++;
								}
								if(l.getLocationInfo().equals(ternary.getThenExpression().getLocationInfo())) {
									expressionMatchingTernaryComponent = l;
									matchCount++;
								}
								if(l.getLocationInfo().equals(ternary.getElseExpression().getLocationInfo())) {
									expressionMatchingTernaryComponent = l;
									matchCount++;
								}
							}
						}
						if(leafExpressions.size() > 0) {
							if(matchCount == 1) {
								subConditionMap1.put(trimmed, List.of(expressionMatchingTernaryComponent));
							}
							else {
								subConditionMap1.put(trimmed, leafExpressions);
							}
						}
					}
				}
				String conditional2 = prepareConditional(s2, LANG2);
				if(statement2.getTernaryOperatorExpressions().size() > 0) {
					List<LeafExpression> leafExpressions = statement2.findExpression(conditional2);
					if(leafExpressions.size() > 0) {
						subConditionMap2.put(conditional2, leafExpressions);
						subConditionsAsList2.add(conditional2);
					}
				}
				String[] subConditions2 = SPLIT_CONDITIONAL_PATTERN.split(conditional2);
				for(String s : subConditions2) {
					String trimmed = s.trim();
					subConditionsAsList2.add(trimmed);
					List<LeafExpression> leafExpressions = statement2.findExpression(trimmed);
					if(leafExpressions.size() > 0) {
						subConditionMap2.put(trimmed, leafExpressions);
					}
				}
			}
		}
		else {
			String conditional1 = prepareConditional(s1, LANG1);
			String conditional2 = prepareConditional(s2, LANG2);
			String[] subConditions1 = SPLIT_CONDITIONAL_PATTERN.split(conditional1);
			String[] subConditions2 = SPLIT_CONDITIONAL_PATTERN.split(conditional2);
			for(String s : subConditions1) {
				String trimmed = s.trim();
				subConditionsAsList1.add(trimmed);
				List<LeafExpression> leafExpressions = statement1.findExpression(trimmed);
				if(leafExpressions.size() > 0) {
					subConditionMap1.put(trimmed, leafExpressions);
				}
			}
			for(String s : subConditions2) {
				String trimmed = s.trim();
				subConditionsAsList2.add(trimmed);
				List<LeafExpression> leafExpressions = statement2.findExpression(trimmed);
				if(leafExpressions.size() > 0) {
					subConditionMap2.put(trimmed, leafExpressions);
				}
			}
		}
	}

	private static boolean identicalCompositeInTheOtherContainer(CompositeStatementObject innerNode1,
			List<CompositeStatementObject> innerNodes2, UMLOperationBodyMapper mapper) {
		List<AbstractCodeFragment> leaves1 = innerNode1.getLeaves();
		for(CompositeStatementObject innerNode2 : innerNodes2) {
			if(innerNode2.getString().equals(innerNode1.getString())) {
				return true;
			}
			List<AbstractCodeFragment> leaves2 = innerNode2.getLeaves();
			if(leaves1.size() == leaves2.size() && leaves1.size() > 0) {
				int matches = 0;
				for(AbstractCodeMapping mapping : mapper.getMappings()) {
					if(leaves1.contains(mapping.getFragment1()) && leaves2.contains(mapping.getFragment2())) {
						matches++;
					}
					else if(leaves2.contains(mapping.getFragment1()) && leaves1.contains(mapping.getFragment2())) {
						matches++;
					}
				}
				if(matches == leaves1.size()) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean validMethodInvocationReplacement(ReplacementInfo info) {
		List<Replacement> replacements = info.getReplacements(ReplacementType.METHOD_INVOCATION);
		if(replacements.isEmpty()) {
			return true;
		}
		else if(replacements.size() == 1) {
			MethodInvocationReplacement r = (MethodInvocationReplacement)replacements.get(0);
			AbstractCall before = r.getInvokedOperationBefore();
			AbstractCall after = r.getInvokedOperationAfter();
			if(before.identicalName(after) && before.identicalWithExpressionArgumentSwap(after)) {
				return true;
			}
		}
		return false;
	}

	private static void checkForMergeConditionals(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			UMLOperationBodyMapper mapper, Set<Refactoring> refactorings, VariableDeclarationContainer container1,
			VariableDeclarationContainer container2, Set<AbstractCodeMapping> mappings,
			List<String> subConditionsAsList2, Map<String, List<LeafExpression>> subConditionMap1,
			Map<String, List<LeafExpression>> subConditionMap2, Map<String, List<LeafExpression>> subConditionMap,
			Set<String> intersection, Set<String> intersection2, Set<CompositeStatementObject> ifNodes1,
			Set<CompositeStatementObject> ifNodes2, ReplacementInfo info, Map<String, String> parameterToArgumentMap, Constants LANG1, Constants LANG2) {
		Pattern SPLIT_CONDITIONAL_PATTERN = LANG1.equals(Constants.PYTHON) || LANG2.equals(Constants.PYTHON) ? SPLIT_CONDITIONAL_PATTERN_PYTHON : SPLIT_CONDITIONAL_PATTERN_JAVA;
		boolean mergeConditional = false;
		for(CompositeStatementObject ifNode1 : ifNodes1) {
			List<AbstractExpression> expressions1 = ifNode1.getExpressions();
			if(expressions1.size() > 0 && !statement1.equals(ifNode1) && !ifNode1.getExpressions().contains(statement1) && !containsIdenticalIfNode(ifNodes2, ifNode1) && sequentiallyMergedConditional(ifNode1, statement1, statement2, mappings) &&
					!contradictsEnclosingElseBranch(ifNode1, statement2) && !contradictsEnclosingElseBranch(statement1, statement2)) {
				AbstractExpression ifExpression1 = expressions1.get(0);
				String conditional = ifExpression1.getString();
				String[] subConditions = SPLIT_CONDITIONAL_PATTERN.split(conditional);
				List<String> subConditionsAsList = new ArrayList<String>();
				subConditionMap = new LinkedHashMap<>();
				List<Replacement> nonIntersectionReplacements = new ArrayList<>();
				for(Replacement replacement : info.getReplacements()) {
					if(!(replacement instanceof IntersectionReplacement)) {
						nonIntersectionReplacements.add(replacement);
					}
				}
				for(String s : subConditions) {
					String trimmed = s.trim();
					List<LeafExpression> leafExpressions = ifNode1.findExpression(trimmed);
					String temp1 = ReplacementUtil.performReplacements(trimmed, nonIntersectionReplacements);
					subConditionsAsList.add(temp1);
					if(leafExpressions.size() > 0) {
						subConditionMap.put(temp1, leafExpressions);
					}
				}
				intersection2 = subConditionIntersection(subConditionsAsList, subConditionsAsList2, info, LANG1, LANG2);
				int matches2 = matchCount(intersection2, info, statement1, statement2, LANG1, LANG2);
				boolean pass2 = pass(subConditionsAsList, subConditionsAsList2, intersection2, matches2, LANG1, LANG2);
				if(pass2 && !intersection.containsAll(intersection2)) {
					boolean subsume = statement1 instanceof StatementObject && statement1.getLocationInfo().subsumes(ifNode1.getLocationInfo());
					if(!subsume) {
						Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<>();
						additionallyMatchedStatements1.add(ifNode1);
						CompositeReplacement composite = new CompositeReplacement(ifNode1.getString(), statement2.getString(), additionallyMatchedStatements1, new LinkedHashSet<>());
						info.addReplacement(composite);
						mergeConditional = true;
					}
				}
			}
		}
		if(mergeConditional) {
			List<Replacement> compositeReplacements = info.getReplacements(ReplacementType.COMPOSITE);
			Set<AbstractCodeFragment> mergedConditionals = new LinkedHashSet<>();
			if(statement1 instanceof AbstractExpression && !statement1.isBlockTailExpression()) {
				CompositeStatementObject owner = ((AbstractExpression)statement1).getOwner();
				if(owner != null)
					mergedConditionals.add(owner);
			}
			else {
				mergedConditionals.add(statement1);
			}
			for(Replacement compositeReplacement : compositeReplacements) {
				mergedConditionals.addAll(((CompositeReplacement)compositeReplacement).getAdditionallyMatchedStatements1());
			}
			if(sequentiallyMergedConditionals(mergedConditionals, statement2, mappings, info)) {
				MergeConditionalRefactoring merge = new MergeConditionalRefactoring(mergedConditionals, statement2, container1, container2);
				//special handling for conflicting merge conditionals
				boolean mergeConditionalsConflict = false;
				Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<Refactoring>();
				for(Refactoring refactoring : refactorings) {
					if(refactoring instanceof MergeConditionalRefactoring) {
						MergeConditionalRefactoring oldMerge = (MergeConditionalRefactoring)refactoring;
						if(merge.getMergedConditionals().equals(oldMerge.getMergedConditionals()) && !merge.equals(oldMerge)) {
							mergeConditionalsConflict = true;
							refactoringsToBeRemoved.add(refactoring);
							break;
						}
					}
				}
				refactorings.removeAll(refactoringsToBeRemoved);
				if(!mergeConditionalsConflict) {
					refactorings.add(merge);
					createLeafMappings(container1, container2, subConditionMap1, subConditionMap2, intersection, merge, LANG1, LANG2);
					createLeafMappings(container1, container2, subConditionMap, subConditionMap2, intersection2, merge, LANG1, LANG2);
					mapper.createMultiMappingsForDuplicatedStatements(mergedConditionals, statement2, parameterToArgumentMap);
				}
			}
		}
	}

	//statement1 is in the else branch of an if statement, whose condition is required by statement2,
	//i.e., if(isContained) { ... } else { if(miniWorldRay.wasContained) ... } and if(isContained && !miniWorldRay.wasContained) (EditorXR 32ebfdc9),
	//unlike if(append) { ... } else { if(delete) ... } and if(!append && delete)
	static boolean contradictsEnclosingElseBranch(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		if(!(statement2 instanceof CompositeStatementObject composite2) || composite2.getExpressions().size() != 1) {
			return false;
		}
		List<String> subConditions2 = Arrays.stream(composite2.getExpressions().get(0).getString().split(Pattern.quote(statement2.getLANG().AND))).map(String::trim).toList();
		for(CompositeStatementObject parent = statement1.getParent(); parent != null; parent = parent.getParent()) {
			if(parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && parent.getStatements().size() > 1 &&
					parent.getStatements().get(1).getLocationInfo().subsumes(statement1.getLocationInfo()) && subConditions2.contains(parent.getExpressions().get(0).getString())) {
				return true;
			}
		}
		return false;
	}

	private static void createLeafMappings(VariableDeclarationContainer container1,
			VariableDeclarationContainer container2, Map<String, List<LeafExpression>> subConditionMap1,
			Map<String, List<LeafExpression>> subConditionMap2, Set<String> intersection, LeafMappingProvider provider, Constants LANG1, Constants LANG2) {
		for(String key : intersection) {
			List<LeafExpression> leaf1 = subConditionMap1.get(key);
			if(leaf1 == null)
				leaf1 = subConditionMap1.get(LANG1.NOT + key);
			if(leaf1 == null)
				leaf1 = subConditionMap1.get(LANG1.NOT + "(" + key + ")");
			
			List<LeafExpression> leaf2 = subConditionMap2.get(key);
			if(leaf2 == null)
				leaf2 = subConditionMap2.get(LANG2.NOT + key);
			if(leaf2 == null)
				leaf2 = subConditionMap2.get(LANG2.NOT + "(" + key + ")");
			//only for leaf2
			if(leaf2 == null && key.contains("==")) {
				String prefix = key.substring(0, key.indexOf("=="));
				String suffix = key.substring(key.indexOf("==")+2);
				leaf2 = subConditionMap2.get(prefix + "!=" + suffix);
			}
			if(leaf2 == null && key.contains("!=")) {
				String prefix = key.substring(0, key.indexOf("!="));
				String suffix = key.substring(key.indexOf("!=")+2);
				leaf2 = subConditionMap2.get(prefix + "==" + suffix);
			}
			if(leaf1 != null && leaf2 != null) {
				for(LeafExpression l1 : leaf1) {
					for(LeafExpression l2 : leaf2) {
						LeafMapping leafMapping = new LeafMapping(l1, l2, container1, container2);
						provider.addSubExpressionMapping(leafMapping);
					}
				}
			}
		}
	}

	private static int matchCount(Set<String> intersection, ReplacementInfo info, AbstractCodeFragment statement1, AbstractCodeFragment statement2, Constants LANG1, Constants LANG2) {
		int matches = 0;
		if(!intersection.isEmpty()) {
			for(String element : intersection) {
				boolean replacementFound = false;
				for(Replacement r : info.getReplacements()) {
					boolean getterReplacement = false;
					if(r instanceof VariableReplacementWithMethodInvocation) {
						getterReplacement = ((VariableReplacementWithMethodInvocation)r).getterReplacement();
					}
					if(element.equals(r.getAfter()) || element.equals("(" + r.getAfter()) || element.equals(r.getAfter() + ")")) {
						replacementFound = true;
						break;
					}
					if(element.equals(LANG1.NOT + r.getAfter()) || element.equals(LANG2.NOT + r.getAfter())) {
						replacementFound = true;
						break;
					}
					if(r.getType().equals(ReplacementType.INFIX_OPERATOR) && element.contains(r.getAfter())) {
						replacementFound = true;
						break;
					}
					if(r.getType().equals(ReplacementType.INFIX_EXPRESSION) && element.contains(r.getAfter())) {
						replacementFound = true;
						break;
					}
					if(!getterReplacement && ReplacementUtil.contains(element, r.getAfter()) && element.startsWith(r.getAfter()) &&
							(element.endsWith(" != null") || element.endsWith(" == null") || element.endsWith(" != 0") || element.endsWith(" == 0"))) {
						replacementFound = true;
						break;
					}
				}
				if(!replacementFound || (statement1.getString().contains(element) && statement2.getString().contains(element))) {
					matches++;
				}
			}
		}
		return matches;
	}

	private static boolean pass(List<String> subConditionsAsList1, List<String> subConditionsAsList2, Set<String> intersection,
			int matches, Constants LANG1, Constants LANG2) {
		boolean pass = false;
		if(matches == 1 && intersection.size() == 1 && (intersection.iterator().next().endsWith(LANG1.NULL) || intersection.iterator().next().endsWith(LANG2.NULL))) {
			pass = matches == Math.min(subConditionsAsList1.size(), subConditionsAsList2.size());
		}
		else {
			pass = matches > 0;
		}
		return pass;
	}

	private static boolean includesLocalVariable(AbstractCodeFragment statement1, AbstractCodeFragment statement2, Set<String> intersection, VariableDeclarationContainer container1, VariableDeclarationContainer container2, Constants LANG1, Constants LANG2) {
		if(statement1 instanceof AbstractExpression && statement2.getTernaryOperatorExpressions().size() == 0) {
			for(String commonString : intersection) {
				if((statement1.getString().equals(commonString) || statement1.getString().equals(LANG1.NOT + commonString)) &&
						container1.getVariableDeclaration(commonString) != null) {
					return true;
				}
			}
		}
		if(statement2 instanceof AbstractExpression && statement1.getTernaryOperatorExpressions().size() == 0) {
			for(String commonString : intersection) {
				if((statement2.getString().equals(commonString) || statement2.getString().equals(LANG2.NOT + commonString)) &&
						container2.getVariableDeclaration(commonString) != null) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean containsIdenticalIfNode(Set<CompositeStatementObject> ifNodes1, CompositeStatementObject ifNode2) {
		for(CompositeStatementObject ifNode1 : ifNodes1) {
			if(ifNode1.getString().equals(ifNode2.getString())) {
				return true;
			}
		}
		return false;
	}

	private static Replacement invertConditionalDirection(String s1, String s2, String operator1, String operator2) {
		int indexS1 = s1.indexOf(operator1);
		int indexS2 = s2.indexOf(operator2);
		//s1 goes right, s2 goes left
		int i = indexS1 + operator1.length();
		int j = indexS2 - 1;
		StringBuilder sb1 = new StringBuilder();
		StringBuilder sb2 = new StringBuilder();
		while(i < s1.length() && j >= 0) {
			sb1.append(s1.charAt(i));
			sb2.insert(0, s2.charAt(j));
			if(sb1.toString().equals(sb2.toString())) {
				String subCondition1 = operator1 + sb1.toString();
				String subCondition2 = sb2.toString() + operator2;
				Replacement r = new Replacement(subCondition1, subCondition2, ReplacementType.INVERT_CONDITIONAL);
				return r;
			}
			i++;
			j--;
		}
		//s1 goes left, s2 goes right
		i = indexS1 - 1;
		j = indexS2 + operator2.length();
		sb1 = new StringBuilder();
		sb2 = new StringBuilder();
		while(i >= 0 && j < s2.length()) {
			sb1.insert(0, s1.charAt(i));
			sb2.append(s2.charAt(j));
			if(sb1.toString().equals(sb2.toString())) {
				String subCondition1 = sb1.toString() + operator1;
				String subCondition2 = operator2 + sb2.toString();
				Replacement r = new Replacement(subCondition1, subCondition2, ReplacementType.INVERT_CONDITIONAL);
				return r;
			}
			i--;
			j++;
		}
		return null;
	}

	private static boolean sequentiallyMergedConditionals(Set<AbstractCodeFragment> mergedConditionals, AbstractCodeFragment statement2, Set<AbstractCodeMapping> mappings, ReplacementInfo info) {
		Constants LANG1 = PathFileUtils.getLang(mergedConditionals.iterator().next().getLocationInfo().getFilePath());
		Constants LANG2 = PathFileUtils.getLang(statement2.getLocationInfo().getFilePath());
		Pattern SPLIT_CONDITIONAL_PATTERN = LANG1.equals(Constants.PYTHON) || LANG2.equals(Constants.PYTHON) ? SPLIT_CONDITIONAL_PATTERN_PYTHON : SPLIT_CONDITIONAL_PATTERN_JAVA;
		for(AbstractCodeMapping mapping : mappings) {
			int nestedFragment1 = 0;
			for(AbstractCodeFragment mergedConditional : mergedConditionals) {
				if(mergedConditional.getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) || subsumedByOther(mergedConditionals, mergedConditional)) {
					nestedFragment1++;
				}
			}
			boolean nestedFragment2 = statement2.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo()) || statement2.getTernaryOperatorExpressions().size() > 0;
			if(nestedFragment1 == mergedConditionals.size() && nestedFragment2) {
				return true;
			}
		}
		boolean leafConditional1 = false;
		for(AbstractCodeFragment mergedConditional : mergedConditionals) {
			if(mergedConditional instanceof StatementObject || mergedConditional.isBlockTailExpression()) {
				leafConditional1 = true;
				break;
			}
		}
		boolean leafConditional2 = statement2 instanceof StatementObject;
		if(leafConditional1 && leafConditional2) {
			return true;
		}
		//check if all mergedConditionals have inverted conditions
		if(statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			List<String> subConditionsAsList2 = new ArrayList<String>();
			CompositeStatementObject comp2 = (CompositeStatementObject)statement2;
			String conditional2 = prepareConditional(comp2.getExpressions().get(0).getString(), LANG2);
			String[] subConditions2 = SPLIT_CONDITIONAL_PATTERN.split(conditional2);
			for(String s : subConditions2) {
				subConditionsAsList2.add(s.trim());
			}
			int invertedMergedConditionals = 0;
			for(AbstractCodeFragment mergedConditional : mergedConditionals) {
				List<String> subConditionsAsList1 = new ArrayList<String>();
				if(mergedConditional.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
					CompositeStatementObject comp1 = (CompositeStatementObject)mergedConditional;
					String conditional1 = prepareConditional(comp1.getExpressions().get(0).getString(), LANG1);
					String[] subConditions1 = SPLIT_CONDITIONAL_PATTERN.split(conditional1);
					for(String s : subConditions1) {
						subConditionsAsList1.add(s.trim());
					}
				}
				Set<String> intersection = subConditionIntersection(subConditionsAsList1, subConditionsAsList2, info, LANG1, LANG2);
				int invertedConditions = 0;
				for(String intersectionElement : intersection) {
					if(!subConditionsAsList2.contains(intersectionElement)) {
						invertedConditions++;
					}
				}
				if(invertedConditions == intersection.size()) {
					invertedMergedConditionals++;
				}
			}
			if(invertedMergedConditionals == mergedConditionals.size()) {
				for(AbstractCodeFragment leaf : comp2.getLeaves()) {
					if((leaf.isKeyword() || leaf.getString().equals(LANG2.RETURN_FALSE) || leaf.getString().equals(LANG2.RETURN_TRUE)) &&
							(statement2.getLocationInfo().subsumes(leaf.getLocationInfo()) || statement2.getLocationInfo().before(leaf.getLocationInfo()))) {
						return true;
					}
				}
			}
		}
		if(conditionalsUnderTheSameParent(mergedConditionals)) {
			return true;
		}
		return false;
	}

	private static boolean sequentiallyMergedConditional(AbstractCodeFragment mergedConditional, AbstractCodeFragment statement1, AbstractCodeFragment statement2, Set<AbstractCodeMapping> mappings) {
		for(AbstractCodeMapping mapping : mappings) {
			Constants LANG1 = PathFileUtils.getLang(mapping.getFragment1().getLocationInfo().getFilePath());
			boolean nestedFragment1 = false;
			if(mergedConditional.getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo())) {
				nestedFragment1 = true;
			}
			else if(mergedConditional instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)mergedConditional;
				for(AbstractCodeFragment leaf : composite.getLeaves()) {
					if((leaf.isKeyword() || leaf.getString().equals(LANG1.RETURN_FALSE) || leaf.getString().equals(LANG1.RETURN_TRUE)) &&
							(statement1.getLocationInfo().subsumes(leaf.getLocationInfo()) || statement1.getLocationInfo().before(leaf.getLocationInfo()))) {
						nestedFragment1 = true;
						break;
					}
				}
			}
			Constants LANG2 = PathFileUtils.getLang(mapping.getFragment2().getLocationInfo().getFilePath());
			boolean nestedFragment2 = false;
			if(statement2.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
				nestedFragment2 = true;
			}
			else if(statement2 instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)statement2;
				for(AbstractCodeFragment leaf : composite.getLeaves()) {
					if((leaf.isKeyword() || leaf.getString().equals(LANG2.RETURN_FALSE) || leaf.getString().equals(LANG2.RETURN_TRUE)) &&
							(statement2.getLocationInfo().subsumes(leaf.getLocationInfo()) || statement2.getLocationInfo().before(leaf.getLocationInfo()))) {
						nestedFragment2 = true;
						break;
					}
				}
			}
			if(nestedFragment1 && nestedFragment2) {
				return true;
			}
		}
		if(mergedConditional instanceof StatementObject || statement2 instanceof StatementObject) {
			return true;
		}
		return false;
	}

	private static boolean sequentiallySplitConditionals(AbstractCodeFragment statement1, Set<AbstractCodeFragment> splitConditionals, Set<AbstractCodeMapping> mappings, ReplacementInfo info) {
		Constants LANG1 = PathFileUtils.getLang(statement1.getLocationInfo().getFilePath());
		Constants LANG2 = PathFileUtils.getLang(splitConditionals.iterator().next().getLocationInfo().getFilePath());
		Pattern SPLIT_CONDITIONAL_PATTERN = LANG1.equals(Constants.PYTHON) || LANG2.equals(Constants.PYTHON) ? SPLIT_CONDITIONAL_PATTERN_PYTHON : SPLIT_CONDITIONAL_PATTERN_JAVA;
		for(AbstractCodeMapping mapping : mappings) {
			int nestedFragment2 = 0;
			for(AbstractCodeFragment splitConditional : splitConditionals) {
				if(splitConditional.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo()) || subsumedByOther(splitConditionals, splitConditional)) {
					nestedFragment2++;
				}
			}
			boolean nestedFragment1 = statement1.getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) || statement1.getTernaryOperatorExpressions().size() > 0;
			if(nestedFragment2 == splitConditionals.size() && nestedFragment1) {
				return true;
			}
		}
		boolean leafConditional2 = false;
		for(AbstractCodeFragment splitConditional : splitConditionals) {
			if(splitConditional instanceof StatementObject) {
				leafConditional2 = true;
				break;
			}
		}
		boolean leafConditional1 = statement1 instanceof StatementObject;
		if(leafConditional1 && leafConditional2) {
			return true;
		}
		//check if all splitConditionals have inverted conditions
		if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			List<String> subConditionsAsList1 = new ArrayList<String>();
			CompositeStatementObject comp1 = (CompositeStatementObject)statement1;
			String conditional1 = prepareConditional(comp1.getExpressions().get(0).getString(), LANG1);
			String[] subConditions1 = SPLIT_CONDITIONAL_PATTERN.split(conditional1);
			for(String s : subConditions1) {
				subConditionsAsList1.add(s.trim());
			}
			int invertedSplitConditionals = 0;
			for(AbstractCodeFragment splitConditional : splitConditionals) {
				List<String> subConditionsAsList2 = new ArrayList<String>();
				if(splitConditional.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
					CompositeStatementObject comp2 = (CompositeStatementObject)splitConditional;
					String conditional2 = prepareConditional(comp2.getExpressions().get(0).getString(), LANG2);
					String[] subConditions2 = SPLIT_CONDITIONAL_PATTERN.split(conditional2);
					for(String s : subConditions2) {
						subConditionsAsList2.add(s.trim());
					}
				}
				Set<String> intersection = subConditionIntersection(subConditionsAsList2, subConditionsAsList1, info, LANG1, LANG2);
				int invertedConditions = 0;
				for(String intersectionElement : intersection) {
					if(!subConditionsAsList1.contains(intersectionElement)) {
						invertedConditions++;
					}
				}
				if(invertedConditions == intersection.size()) {
					invertedSplitConditionals++;
				}
			}
			if(invertedSplitConditionals == splitConditionals.size()) {
				for(AbstractCodeFragment leaf : comp1.getLeaves()) {
					if((leaf.isKeyword() || leaf.getString().equals(LANG1.RETURN_FALSE) || leaf.getString().equals(LANG1.RETURN_TRUE)) &&
							(statement1.getLocationInfo().subsumes(leaf.getLocationInfo()) || statement1.getLocationInfo().before(leaf.getLocationInfo()))) {
						return true;
					}
				}
			}
		}
		if(conditionalsUnderTheSameParent(splitConditionals)) {
			return true;
		}
		return false;
	}

	private static boolean sequentiallySplitConditional(AbstractCodeFragment statement1, AbstractCodeFragment splitConditional, AbstractCodeFragment statement2, Set<AbstractCodeMapping> mappings) {
		for(AbstractCodeMapping mapping : mappings) {
			Constants LANG2 = PathFileUtils.getLang(mapping.getFragment2().getLocationInfo().getFilePath());
			boolean nestedFragment2 = false;
			if(splitConditional.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
				nestedFragment2 = true;
			}
			else if(splitConditional instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)splitConditional;
				for(AbstractCodeFragment leaf : composite.getLeaves()) {
					if((leaf.isKeyword() || leaf.getString().equals(LANG2.RETURN_FALSE) || leaf.getString().equals(LANG2.RETURN_TRUE)) &&
							(statement2.getLocationInfo().subsumes(leaf.getLocationInfo()) || statement2.getLocationInfo().before(leaf.getLocationInfo()))) {
						nestedFragment2 = true;
						break;
					}
				}
			}
			Constants LANG1 = PathFileUtils.getLang(mapping.getFragment1().getLocationInfo().getFilePath());
			boolean nestedFragment1 = false;
			if(statement1.getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo())) {
				nestedFragment1 = true;
			}
			else if(statement1 instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)statement1;
				for(AbstractCodeFragment leaf : composite.getLeaves()) {
					if((leaf.isKeyword() || leaf.getString().equals(LANG1.RETURN_FALSE) || leaf.getString().equals(LANG1.RETURN_TRUE)) &&
							(statement1.getLocationInfo().subsumes(leaf.getLocationInfo()) || statement1.getLocationInfo().before(leaf.getLocationInfo()))) {
						nestedFragment1 = true;
						break;
					}
				}
			}
			if(nestedFragment2 && nestedFragment1) {
				return true;
			}
		}
		if(statement1 instanceof StatementObject || splitConditional instanceof StatementObject) {
			return true;
		}
		return false;
	}

	private static boolean conditionalsUnderTheSameParent(Set<AbstractCodeFragment> conditionals) {
		CompositeStatementObject parent = null;
		int commonParentCount = 0;
		for(AbstractCodeFragment fragment : conditionals) {
			if(parent == null) {
				parent = fragment.getParent();
				commonParentCount++;
			}
			else if(parent != null && parent.equals(fragment.getParent())) {
				commonParentCount++;
			}
		}
		return conditionals.size() > 1 && commonParentCount == conditionals.size();
	}

	private static boolean subsumedByOther(Set<AbstractCodeFragment> conditionals, AbstractCodeFragment conditional) {
		for(AbstractCodeFragment otherConditional : conditionals) {
			if(!otherConditional.equals(conditional)) {
				if(otherConditional.getLocationInfo().subsumes(conditional.getLocationInfo()) ||
						otherConditional.getLocationInfo().startsAtTheEndLineOf(conditional.getLocationInfo()) ||
						conditional.getLocationInfo().startsAtTheEndLineOf(otherConditional.getLocationInfo()) ||
						otherConditional.getLocationInfo().nextLine(conditional.getLocationInfo()) ||
						conditional.getLocationInfo().nextLine(otherConditional.getLocationInfo())) {
					return true;
				}
				if(conditional.getParent() != null && isElseIfBranch(conditional, conditional.getParent()) && conditional.getParent().getLocationInfo().subsumes(otherConditional.getLocationInfo())) {
					return true;
				}
			}
		}
		return false;
	}

	protected static boolean hasElseBranch(CompositeStatementObject parent) {
		if(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			return parent.getStatements().size() == 2 && parent.getStatements().get(1).getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK);
		}
		return false;
	}

	protected static boolean hasElseIfBranch(CompositeStatementObject parent) {
		if(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			return parent.getStatements().size() == 2 && parent.getStatements().get(1).getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT);
		}
		return false;
	}

	protected static CompositeStatementObject getElseIfParent(CompositeStatementObject parent) {
		if(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && parent.getParent() != null && parent.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			if(parent.getParent().getStatements().size() == 2 && parent.getParent().getStatements().get(1).equals(parent)) {
				return parent.getParent();
			}
		}
		return null;
	}

	protected static CompositeStatementObject getElseIfBranch(CompositeStatementObject parent) {
		if(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			if(parent.getStatements().size() == 2 && parent.getStatements().get(1).getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
				return (CompositeStatementObject)parent.getStatements().get(1);
			}
		}
		return null;
	}

	protected static boolean isElseIfBranch(AbstractCodeFragment child, CompositeStatementObject parent) {
		return parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
				child.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
				parent.getStatements().size() == 2 && parent.getStatements().indexOf(child) == 1;
	}

	protected static boolean isIfBranch(AbstractCodeFragment child, CompositeStatementObject parent) {
		return parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
				child.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
				parent.getStatements().size() >= 1 && parent.getStatements().indexOf(child) == 0;
	}

	protected static boolean isElseBranch(AbstractCodeFragment child, CompositeStatementObject parent) {
		return parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
				child.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
				parent.getStatements().size() == 2 && parent.getStatements().indexOf(child) == 1;
	}

	private static boolean ternaryConditionSharesVariable(AbstractCodeFragment ifCondition, AbstractCodeFragment statement2) {
		Set<String> variables1 = new HashSet<>();
		for(LeafExpression variable : ifCondition.getVariables()) {
			variables1.add(variable.getString());
		}
		for(TernaryOperatorExpression ternary : statement2.getTernaryOperatorExpressions()) {
			for(LeafExpression variable : ternary.getCondition().getVariables()) {
				if(variables1.contains(variable.getString())) {
					return true;
				}
			}
		}
		return false;
	}

	//a returned Kotlin try expression replaced with the value of its try block, or an argument of it, or the reverse, i.e.,
	//return@withContext try { Success(tasksDao.getTasks()) } catch (e: Exception) { Error(e) } -> return@withContext tasksDao.getTasks()
	protected static boolean returnedTryReplacedWithItsValue(AbstractCodeFragment statement1, AbstractCodeFragment statement2, Constants LANG1, Constants LANG2) {
		return LANG1.equals(Constants.KOTLIN) && LANG2.equals(Constants.KOTLIN) &&
				(returnedTryWithValue(statement1, statement2) || returnedTryWithValue(statement2, statement1));
	}

	private static boolean returnedTryWithValue(AbstractCodeFragment statementWithTry, AbstractCodeFragment statement) {
		if(!statementWithTry.getString().startsWith("return") || !statement.getString().startsWith("return") || statementWithTry.getParent() == null) {
			return false;
		}
		//the returned try is a composite placed before the return statement
		for(AbstractStatement sibling : statementWithTry.getParent().getStatements()) {
			if(sibling instanceof TryStatementObject tryStatement && statementWithTry.getLocationInfo().subsumes(tryStatement.getLocationInfo()) && !tryStatement.getChildren().isEmpty()) {
				int start = statementWithTry.getString().indexOf("try");
				AbstractCodeFragment lastStatement = tryStatement.getChildren().get(tryStatement.getChildren().size()-1);
				if(start == -1 || !statement.getString().startsWith(statementWithTry.getString().substring(0, start))) {
					return false;
				}
				String returned = statement.getString().substring(start).strip();
				if(lastStatement.getString().strip().equals(returned)) {
					return true;
				}
				AbstractCall value = lastStatement.invocationCoveringEntireFragment();
				return value != null && value.arguments().contains(returned);
			}
		}
		return false;
	}

	//a returned value became the tail expression of a branch used as a value, or the other way around, i.e., return builder -> builder of
	//titleView.text = when { position < count - 1 -> { val builder = ...; builder } }, when the statements of the method moved to the branch (leakcanary 50b3d175)
	protected static boolean returnedValueIsTailExpression(AbstractCodeFragment statement1, AbstractCodeFragment statement2, UMLOperationBodyMapper mapper) {
		if(!returnedTailExpression(statement1, statement2)) {
			return false;
		}
		//a returned variable corresponds to the variable with the same name, only if their declarations correspond to each other
		AbstractCodeFragment tail = statement1.isBlockTailExpression() ? statement1 : statement2;
		String value = tail.getString().strip();
		if(tail.getVariables().size() == 1 && tail.getVariables().get(0).getString().equals(value)) {
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				if(mapping.getFragment1().getVariableDeclaration(value) != null && mapping.getFragment2().getVariableDeclaration(value) != null) {
					return true;
				}
			}
			return false;
		}
		return true;
	}

	//one of the statements returns the value of the other one, which is the tail expression of a branch, i.e., return builder and builder
	public static boolean returnedTailExpression(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		boolean tail1 = statement1.isBlockTailExpression();
		if(tail1 == statement2.isBlockTailExpression()) {
			return false;
		}
		AbstractCodeFragment returned = tail1 ? statement2 : statement1;
		AbstractCodeFragment tail = tail1 ? statement1 : statement2;
		Constants LANG = PathFileUtils.getLang(returned.getLocationInfo().getFilePath());
		return returned.getString().equals(LANG.RETURN_SPACE + tail.getString().strip() + LANG.STATEMENT_TERMINATION);
	}
}
