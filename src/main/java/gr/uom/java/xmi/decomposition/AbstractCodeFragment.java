package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.refactoringminer.util.PathFileUtils;

import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.LocationInfoProvider;
import gr.uom.java.xmi.decomposition.AbstractCall.StatementCoverageType;
import gr.uom.java.xmi.diff.CodeRange;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;

public abstract class AbstractCodeFragment implements LocationInfoProvider {
	protected static final String AWAIT = "await ";
	private int depth;
	private int index;
	//the call covering the entire fragment, computed once, as the string and the calls of a fragment are set by its constructor,
	//while a statement of a builder call chain has dozens of calls with strings almost as long as the statement (OpenTripPlanner 2206c054, Issue #622);
	//the call is written before the volatile flag, so a thread reading the flag as set also reads the call
	private AbstractCall coveringInvocation;
	private volatile boolean coveringInvocationComputed;
	protected LocationInfo locationInfo;
	/**
	 * Most statements and expressions have no literals, lambdas, casts, etc.
	 * Sharing one immutable empty list for all of them avoids millions of empty ArrayLists in large models (Issue #1220).
	 */
	protected static <T> List<T> compact(List<T> list) {
		return list.isEmpty() ? Collections.emptyList() : list;
	}

	protected final Constants LANG;

	public AbstractCodeFragment(LocationInfo location) {
		this.LANG = PathFileUtils.getLang(location.getFilePath());
		this.locationInfo = location;
	}

	public Constants getLANG() {
		return LANG;
	}

	@Override
	public LocationInfo getLocationInfo() {
		return locationInfo;
	}

	@Override
	public CodeRange codeRange() {
		return locationInfo.codeRange();
	}

    public int getDepth() {
		return depth;
	}

	public void setDepth(int depth) {
		this.depth = depth;
	}

	public int getIndex() {
		return index;
	}

	public void setIndex(int index) {
		this.index = index;
	}
	
	public abstract CompositeStatementObject getParent();
	public abstract String getString();
	public abstract List<LeafExpression> getVariables();
	public abstract List<String> getTypes();
	public abstract List<VariableDeclaration> getVariableDeclarations();
	public abstract List<AbstractCall> getMethodInvocations();
	public abstract List<AnonymousClassDeclarationObject> getAnonymousClassDeclarations();
	public abstract List<LeafExpression> getTextBlocks();
	public abstract List<LeafExpression> getStringLiterals();
	public abstract List<LeafExpression> getCharLiterals();
	public abstract List<LeafExpression> getNumberLiterals();
	public abstract List<LeafExpression> getNullLiterals();
	public abstract List<LeafExpression> getBooleanLiterals();
	public abstract List<LeafExpression> getTypeLiterals();
	public abstract List<AbstractCall> getCreations();
	//the JSX elements and fragments of JavaScript and TypeScript, including the nested ones
	public List<JsxElement> getJsxElements() {
		return List.of();
	}
	public abstract List<LeafExpression> getInfixExpressions();
	public abstract List<LeafExpression> getAssignments();
	public abstract List<String> getInfixOperators();
	public abstract List<LeafExpression> getArrayAccesses();
	public abstract List<LeafExpression> getPrefixExpressions();
	public abstract List<LeafExpression> getPostfixExpressions();
	public abstract List<LeafExpression> getThisExpressions();
	public abstract List<LeafExpression> getArguments();
	public abstract List<LeafExpression> getParenthesizedExpressions();
	public abstract List<LeafExpression> getCastExpressions();
	public abstract List<LeafExpression> getInstanceofExpressions();
	public abstract List<LeafExpression> getPatternInstanceofExpressions();
	public abstract List<CollectionLiteral> getCollectionLiterals();
	public abstract List<TernaryOperatorExpression> getTernaryOperatorExpressions();
	public abstract List<LambdaExpressionObject> getLambdas();
	public abstract List<ComprehensionExpression> getComprehensions();
	public abstract VariableDeclaration searchVariableDeclaration(String variableName);
	public abstract VariableDeclaration getVariableDeclaration(String variableName);

	//the fragment, or a statement in the body of one of its lambdas, declares the same variable with the same initializer
	public boolean declaresVariableWithSameInitializer(VariableDeclaration variable) {
		if(variable.getInitializer() == null) {
			return false;
		}
		List<VariableDeclaration> declarations = new ArrayList<>(getVariableDeclarations());
		for(LambdaExpressionObject lambda : getLambdas()) {
			declarations.addAll(lambda.getAllVariableDeclarations());
		}
		for(VariableDeclaration declaration : declarations) {
			if(declaration.getVariableName().equals(variable.getVariableName()) && declaration.getInitializer() != null &&
					declaration.getInitializer().getString().equals(variable.getInitializer().getString())) {
				return true;
			}
		}
		return false;
	}

	public List<LeafExpression> findExpression(String s) {
		Set<LocationInfo> locations = new HashSet<>();
		List<LeafExpression> matchingExpressions = new ArrayList<>();
		for(LeafExpression expression : getVariables()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(AbstractCall expression : getMethodInvocations()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression.asLeafExpression());
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getStringLiterals()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getNumberLiterals()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getNullLiterals()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getBooleanLiterals()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getTypeLiterals()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getCharLiterals()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(AbstractCall expression : getCreations()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression.asLeafExpression());
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getInfixExpressions()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getAssignments()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getArrayAccesses()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getPrefixExpressions()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getPostfixExpressions()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getThisExpressions()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getCastExpressions()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getInstanceofExpressions()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getPatternInstanceofExpressions()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		//lists are not searched by their text, because short ones, i.e., [], appear in many places
		for(LeafExpression expression : getCollectionLiterals()) {
			if(!expression.getLocationInfo().getCodeElementType().equals(CodeElementType.LIST_LITERAL) && expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(LeafExpression expression : getParenthesizedExpressions()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
				locations.add(expression.getLocationInfo());
			}
		}
		for(TernaryOperatorExpression expression : getTernaryOperatorExpressions()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression.asLeafExpression());
				locations.add(expression.getLocationInfo());
			}
		}
		for(LambdaExpressionObject expression : getLambdas()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression.asLeafExpression());
				locations.add(expression.getLocationInfo());
			}
			if(expression.getExpression() != null) {
				matchingExpressions.addAll(expression.getExpression().findExpression(s));
			}
			if(expression.getBody() != null) {
				List<AbstractCodeFragment> statements = expression.getBody().getCompositeStatement().getAllChildren();
				for(AbstractCodeFragment statement : statements) {
					matchingExpressions.addAll(statement.findExpression(s));
				}
			}
		}
		for(ComprehensionExpression expression : getComprehensions()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression.asLeafExpression());
				locations.add(expression.getLocationInfo());
			}
			for(ComprehensionClause clause : expression.getClauses()) {
				if(clause.getString().equals(s)) {
					if(!locations.contains(clause.getLocationInfo()))
						matchingExpressions.add(clause.asLeafExpression());
					locations.add(clause.getLocationInfo());
				}
				matchingExpressions.addAll(clause.findExpression(s));
			}
		}
		for(LeafExpression expression : getArguments()) {
			if(expression.getString().equals(s)) {
				if(!locations.contains(expression.getLocationInfo()))
					matchingExpressions.add(expression);
			}
		}
		return matchingExpressions;
	}

	public boolean isKeyword() {
		String statement = getString();
		return statement.equals(LANG.RETURN_STATEMENT) ||
				statement.equals(LANG.BREAK_STATEMENT) ||
				statement.equals(LANG.CONTINUE_STATEMENT);
	}

	public boolean isLogCall() {
		AbstractCall call = invocationCoveringEntireFragment();
		if(call != null && call.isLog()) {
			return true;
		}
		return false;
	}

	public boolean isAssertCall() {
		AbstractCall call = invocationCoveringEntireFragment();
		if(call != null && call.getName().startsWith("assert")) {
			return true;
		}
		return false;
	}

	public String replaceParametersWithArguments(Map<String, String> parameterToArgumentMap) {
		String afterReplacements = getString();
		Set<String> anonymousClassMethodDeclarationLines = new LinkedHashSet<>();
		if(StringBasedHeuristics.containsMethodSignatureOfAnonymousClass(afterReplacements, LANG)) {
			String[] lines = afterReplacements.split("\n");
			for(String line : lines) {
				line = VariableReplacementAnalysis.prepareLine(line);
				if(Visitor.METHOD_SIGNATURE_PATTERN.matcher(line).matches()) {
					anonymousClassMethodDeclarationLines.add(line);
				}
			}
		}
		for(String parameter : parameterToArgumentMap.keySet()) {
			String argument = parameterToArgumentMap.get(parameter);
			if(!parameter.equals(argument)) {
				//the name of a declared variable hiding the parameter is not a use of the parameter, i.e., let mut config = (*config).clone(); (alacritty 2f097dac)
				int endOfDeclaredName = getVariableDeclaration(parameter) != null ? afterReplacements.indexOf(LANG.ASSIGNMENT) : -1;
				StringBuilder sb = new StringBuilder();
				Pattern p = Pattern.compile(Pattern.quote(parameter));
				Matcher m = p.matcher(afterReplacements);
				while(m.find()) {
					//check if the matched string is an argument
					//previous character should be "(" or "," or " " or there is no previous character
					int start = m.start();
					boolean isArgument = false;
					boolean isInsideStringLiteral = false;
					if(start >= 1) {
						String previousChar = afterReplacements.substring(start-1, start);
						if(previousChar.equals("(") || previousChar.equals(",") || previousChar.equals(" ") || previousChar.equals(LANG.ASSIGNMENT)) {
							int indexOfNextChar = start + parameter.length();
							if(afterReplacements.length() > indexOfNextChar) {
								char nextChar = afterReplacements.charAt(indexOfNextChar);
								if(!Character.isLetterOrDigit(nextChar)) {
									isArgument = true;
								}
							}
							if(parameter.endsWith(".")) {
								isArgument = true;
							}
						}
						String beforeMatch = afterReplacements.substring(0, start);
						String afterMatch = afterReplacements.substring(start+parameter.length(), afterReplacements.length());
						if(quoteBefore(beforeMatch) && quoteAfter(afterMatch)) {
							isInsideStringLiteral = true;
						}
					}
					else if(start == 0 && !afterReplacements.startsWith(LANG.RETURN_SPACE)) {
						int indexOfNextChar = start + parameter.length();
						if(afterReplacements.length() > indexOfNextChar) {
							char nextChar = afterReplacements.charAt(indexOfNextChar);
							if(!Character.isLetterOrDigit(nextChar)) {
								isArgument = true;
							}
						}
						if(parameter.endsWith(".")) {
							isArgument = true;
						}
					}
					boolean isWithinMethodSignature = false;
					for(String methodSignatureLine : anonymousClassMethodDeclarationLines) {
						int methodSignatureStart = getString().indexOf(methodSignatureLine);
						if(methodSignatureStart != -1 && methodSignatureStart < start && methodSignatureStart + methodSignatureLine.length() > start) {
							isWithinMethodSignature = true;
							break;
						}
					}
					if(isArgument && !isInsideStringLiteral && !isWithinMethodSignature && start >= endOfDeclaredName) {
						if(LANG.equals(Constants.TYPESCRIPT) && shorthandProperty(afterReplacements, start, start + parameter.length())) {
							//the shorthand property { coords } is the property coords with the parameter coords as value, i.e., { coords: argument }
							m.appendReplacement(sb, Matcher.quoteReplacement(parameter + ": " + argument));
						}
						else {
							m.appendReplacement(sb, Matcher.quoteReplacement(argumentAt(argument, afterReplacements, start + parameter.length())));
						}
					}
				}
				m.appendTail(sb);
				afterReplacements = sb.toString();
			}
		}
		return afterReplacements;
	}

	//the text replacing a parameter, which is the variable that a Rust argument is a reference to when the parameter is followed by a member or an index, i.e.,
	//dequeued.push(x) for dst.push(x) with the argument &mut dequeued, since the reference is dereferenced there, while store(dst) is store(&mut dequeued)
	private String argumentAt(String argument, String s, int parameterEnd) {
		boolean dereferenced = parameterEnd < s.length() && (s.charAt(parameterEnd) == '.' || s.charAt(parameterEnd) == '[');
		return dereferenced ? LANG.referencedValue(argument) : argument;
	}

	//the identifier at [start, end) is a shorthand property of an object literal, i.e., coords in { coords } or { a, coords, b }
	private static boolean shorthandProperty(String s, int start, int end) {
		int previous = start - 1;
		while(previous >= 0 && s.charAt(previous) == ' ') {
			previous--;
		}
		int next = end;
		while(next < s.length() && s.charAt(next) == ' ') {
			next++;
		}
		if(previous < 0 || next >= s.length() || (s.charAt(previous) != '{' && s.charAt(previous) != ',') || (s.charAt(next) != '}' && s.charAt(next) != ',')) {
			return false;
		}
		//the innermost bracket enclosing the identifier is a brace
		int depth = 0;
		for(int i=start-1; i>=0; i--) {
			char c = s.charAt(i);
			if(c == ')' || c == ']' || c == '}') {
				depth++;
			}
			else if(c == '(' || c == '[' || c == '{') {
				if(depth == 0) {
					return c == '{';
				}
				depth--;
			}
		}
		return false;
	}

	private static boolean quoteBefore(String beforeMatch) {
		if(beforeMatch.contains("\"")) {
			if(beforeMatch.contains("+")) {
				int indexOfQuote = beforeMatch.lastIndexOf("\"");
				int indexOfPlus = beforeMatch.lastIndexOf("+");
				if(indexOfPlus > indexOfQuote) {
					return false;
				}
				else {
					return true;
				}
			}
			else {
				return true;
			}
		}
		return false;
	}

	private static boolean quoteAfter(String afterMatch) {
		if(afterMatch.contains("\"")) {
			if(afterMatch.contains("+")) {
				int indexOfQuote = afterMatch.indexOf("\"");
				int indexOfPlus = afterMatch.indexOf("+");
				if(indexOfPlus < indexOfQuote) {
					return false;
				}
				else {
					return true;
				}
			}
			else {
				return true;
			}
		}
		return false;
	}

	public boolean equalFragment(AbstractCodeFragment other, String argumentizedString) {
		if(this.getString().equals(other.getString())) {
			return true;
		}
		else if(this.getString().contains(other.getString())) {
			return true;
		}
		else if(other.getString().contains(this.getString())) {
			return true;
		}
		return argumentizedString.equals(other.getString());
	}

	public String infixExpressionCoveringTheEntireFragment() {
		String statement = getString();
		for(LeafExpression infixExpression : getInfixExpressions()) {
			String infix = infixExpression.getString();
			if((infix + LANG.STATEMENT_TERMINATION).equals(statement) || infix.equals(statement)) {
				return infix;
			}
			else if((LANG.RETURN_SPACE + infix + LANG.STATEMENT_TERMINATION).equals(statement)) {
				return infix;
			}
			else if(expressionIsTheInitializerOfVariableDeclaration(infix)) {
				return infix;
			}
			else if(("if(" + infix + ")").equals(statement)) {
				return infix;
			}
			else if(("while(" + infix + ")").equals(statement)) {
				return infix;
			}
		}
		return null;
	}

	public AbstractCall creationCoveringEntireFragment() {
		String statement = getString();
		for(AbstractCall creation : getCreations()) {
			String objectCreation = withScopeFunctionsOnReceiver(creation);
			if((objectCreation + LANG.STATEMENT_TERMINATION).equals(statement) || objectCreation.equals(statement)) {
				creation.coverage = StatementCoverageType.ONLY_CALL;
				return creation;
			}
			else if((LANG.RETURN_SPACE + objectCreation + LANG.STATEMENT_TERMINATION).equals(statement)) {
				creation.coverage = StatementCoverageType.RETURN_CALL;
				return creation;
			}
			//the expression has no statement termination, i.e., the Kotlin when entry else -> throw IOException("a")
			else if((LANG.THROW_SPACE + objectCreation + LANG.STATEMENT_TERMINATION).equals(statement) ||
					(this instanceof AbstractExpression && (LANG.THROW_SPACE + objectCreation).equals(statement))) {
				creation.coverage = StatementCoverageType.THROW_CALL;
				return creation;
			}
			else if(expressionIsTheInitializerOfVariableDeclaration(objectCreation)) {
				creation.coverage = StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL;
				return creation;
			}
		}
		return null;
	}

	//the Kotlin scope functions returning their receiver cover the same statement as the receiver, i.e., GregorianCalendar(UTC).apply {...} and GregorianCalendar(UTC)
	String withScopeFunctionsOnReceiver(AbstractCall creation) {
		String string = creation.getString();
		if(LANG.equals(Constants.KOTLIN)) {
			for(AbstractCall invocation : getMethodInvocations()) {
				if((invocation.getName().equals("apply") || invocation.getName().equals("also")) && string.equals(invocation.getExpression()) &&
						invocation.getLocationInfo().getStartOffset() == creation.getLocationInfo().getStartOffset()) {
					string = invocation.getString();
				}
			}
		}
		return string;
	}

	//the first call of a Kotlin chain followed only by calls with a lambda argument, i.e., getSubjectAltNames(certificate, ALT_DNS_NAME) in return getSubjectAltNames(certificate, ALT_DNS_NAME).any {...}
	public AbstractCall firstCallOfChainCoveringEntireFragment(AbstractCall invocationCoveringEntireFragment) {
		if(LANG.equals(Constants.KOTLIN)) {
			for(AbstractCall invocation : getMethodInvocations()) {
				if(invocation != invocationCoveringEntireFragment && invocation.getExpression() == null &&
						invocation.getLocationInfo().getStartOffset() == invocationCoveringEntireFragment.getLocationInfo().getStartOffset()) {
					String string = invocation.getString();
					for(AbstractCall call : getMethodInvocations()) {
						if(call.arguments().size() == 1 && isLambda(call.arguments().get(0)) && string.equals(call.getExpression()) &&
								call.getLocationInfo().getStartOffset() == invocation.getLocationInfo().getStartOffset()) {
							string = call.getString();
						}
					}
					if(string.equals(invocationCoveringEntireFragment.getString())) {
						invocation.coverage = invocationCoveringEntireFragment.coverage;
						return invocation;
					}
				}
			}
		}
		return null;
	}

	private boolean isLambda(String argument) {
		for(LambdaExpressionObject lambda : getLambdas()) {
			if(lambda.getString().equals(argument))
				return true;
		}
		return false;
	}

	public AbstractCall invocationCoveringEntireFragment() {
		if(!coveringInvocationComputed) {
			coveringInvocation = findInvocationCoveringEntireFragment();
			coveringInvocationComputed = true;
		}
		return coveringInvocation;
	}

	private AbstractCall findInvocationCoveringEntireFragment() {
		String statement = getString();
		//the cast covering the entire fragment in TypeScript and Kotlin, i.e., field.get(null) as Listener
		if((LANG.equals(Constants.TYPESCRIPT) || LANG.equals(Constants.KOTLIN)) && getLambdas().size() == 0) {
			String termination = statement.endsWith(LANG.STATEMENT_TERMINATION) ? LANG.STATEMENT_TERMINATION : "";
			statement = withoutCoveringCast(statement.substring(0, statement.length() - termination.length()), getCastExpressions()) + termination;
		}
		if(LANG.equals(Constants.RUST)) {
			statement = withoutLetTryAndAwait(statement);
		}
		for(AbstractCall invocation : getMethodInvocations()) {
			String methodInvocation = invocation.getString();
			if((methodInvocation + LANG.STATEMENT_TERMINATION).equals(statement) || methodInvocation.equals(statement) || (LANG.NOT + methodInvocation).equals(statement)) {
				invocation.coverage = StatementCoverageType.ONLY_CALL;
				return invocation;
			}
			else if((LANG.RETURN_SPACE + methodInvocation + LANG.STATEMENT_TERMINATION).equals(statement)) {
				invocation.coverage = StatementCoverageType.RETURN_CALL;
				return invocation;
			}
			else if((LANG.RETURN_SPACE + "(" + AWAIT + methodInvocation + ")").equals(statement)) {
				invocation.coverage = StatementCoverageType.RETURN_CALL;
				return invocation;
			}
			else if((LANG.RETURN_SPACE + AWAIT + methodInvocation + LANG.STATEMENT_TERMINATION).equals(statement)) {
				invocation.coverage = StatementCoverageType.RETURN_CALL;
				return invocation;
			}
			else if(LANG.equals(Constants.TYPESCRIPT) && (LANG.RETURN_SPACE + methodInvocation + "!" + LANG.STATEMENT_TERMINATION).equals(statement)) {
				invocation.coverage = StatementCoverageType.RETURN_CALL;
				return invocation;
			}
			else if(isCastExpressionCoveringEntireFragment(methodInvocation)) {
				invocation.coverage = StatementCoverageType.CAST_CALL;
				return invocation;
			}
			else if(expressionIsTheInitializerOfVariableDeclaration(methodInvocation)) {
				invocation.coverage = StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL;
				return invocation;
			}
			else if(invocation.getLocationInfo().getCodeElementType().equals(CodeElementType.SUPER_CONSTRUCTOR_INVOCATION) ||
					invocation.getLocationInfo().getCodeElementType().equals(CodeElementType.CONSTRUCTOR_INVOCATION)) {
				invocation.coverage = StatementCoverageType.ONLY_CALL;
				return invocation;
			}
			else if(getParent() != null && getParent().getOwner().isPresent() && getParent().getOwner().get() instanceof LambdaExpressionObject lambda && lambda.getOwner() != null) {
				// Kotlin specific return@withContext
				for(AbstractCall call : lambda.getOwner().getAllOperationInvocations()) {
					if(("return@" + call.getName() + " " + methodInvocation + LANG.STATEMENT_TERMINATION).equals(statement)) {
						invocation.coverage = StatementCoverageType.RETURN_CALL;
						return invocation;
					}
				}
			}
		}
		return null;
	}

	public AbstractCall assignmentCreationCoveringEntireStatement() {
		for(AbstractCall creation : getCreations()) {
			if(expressionIsTheRightHandSideOfAssignment(creation.getString())) {
				return creation;
			}
		}
		return null;
	}

	public AbstractCall assignmentInvocationCoveringEntireStatement() {
		for(AbstractCall invocation : getMethodInvocations()) {
			if(expressionIsTheRightHandSideOfAssignment(invocation.getString())) {
				return invocation;
			}
		}
		return null;
	}

	public LeafExpression arrayAccessCoveringEntireFragment() {
		String statement = getString();
		for(LeafExpression arrayAccess : getArrayAccesses()) {
			String arrayAccessString = arrayAccess.getString();
			if((arrayAccessString + LANG.STATEMENT_TERMINATION).equals(statement) || arrayAccessString.equals(statement)) {
				return arrayAccess;
			}
		}
		return null;
	}

	public TernaryOperatorExpression ternaryOperatorCoveringEntireFragment() {
		String statement = getString();
		for(TernaryOperatorExpression ternary : getTernaryOperatorExpressions()) {
			String methodInvocation = ternary.getString();
			if((methodInvocation + LANG.STATEMENT_TERMINATION).equals(statement) || methodInvocation.equals(statement) || (LANG.NOT + methodInvocation).equals(statement)) {
				return ternary;
			}
			else if((LANG.RETURN_SPACE + methodInvocation + LANG.STATEMENT_TERMINATION).equals(statement) ||
					(LANG.RETURN_SPACE + "(" + methodInvocation + ")" + LANG.STATEMENT_TERMINATION).equals(statement)) {
				return ternary;
			}
			else if(isCastExpressionCoveringEntireFragment(methodInvocation)) {
				return ternary;
			}
			else if(expressionIsTheInitializerOfVariableDeclaration(methodInvocation)) {
				return ternary;
			}
			else if(expressionIsTheRightHandSideOfAssignment(methodInvocation)) {
				return ternary;
			}
			else if(ternary.getLocationInfo().getCodeElementType().equals(CodeElementType.SUPER_CONSTRUCTOR_INVOCATION) ||
					ternary.getLocationInfo().getCodeElementType().equals(CodeElementType.CONSTRUCTOR_INVOCATION)) {
				return ternary;
			}
		}
		return null;
	}

	public ComprehensionExpression comprehensionCoveringEntireFragment() {
		String statement = getString();
		for(ComprehensionExpression comprehension : getComprehensions()) {
			String methodInvocation = comprehension.getString();
			if((methodInvocation + LANG.STATEMENT_TERMINATION).equals(statement) || methodInvocation.equals(statement) || (LANG.NOT + methodInvocation).equals(statement)) {
				return comprehension;
			}
			else if((LANG.RETURN_SPACE + methodInvocation + LANG.STATEMENT_TERMINATION).equals(statement)) {
				return comprehension;
			}
			else if(isCastExpressionCoveringEntireFragment(methodInvocation)) {
				return comprehension;
			}
			else if(expressionIsTheInitializerOfVariableDeclaration(methodInvocation)) {
				return comprehension;
			}
			else if(comprehension.getLocationInfo().getCodeElementType().equals(CodeElementType.SUPER_CONSTRUCTOR_INVOCATION) ||
					comprehension.getLocationInfo().getCodeElementType().equals(CodeElementType.CONSTRUCTOR_INVOCATION)) {
				return comprehension;
			}
		}
		return null;
	}

	public TernaryOperatorExpression assignmentTernaryOperatorCoveringEntireStatement() {
		for(TernaryOperatorExpression invocation : getTernaryOperatorExpressions()) {
			if(expressionIsTheRightHandSideOfAssignment(invocation.getString())) {
				return invocation;
			}
		}
		return null;
	}

	public AbstractCall fieldAssignmentInvocationCoveringEntireStatement(UMLAbstractClassDiff classDiff) {
		for(AbstractCall invocation : getMethodInvocations()) {
			if(expressionIsTheRightHandSideOfAssignmentAndLeftHandSideIsField(invocation.getString(), classDiff)) {
				return invocation;
			}
			for(AbstractCall creation : getCreations()) {
				if(creation.arguments().contains(invocation.actualString())) {
					if(expressionIsTheRightHandSideOfAssignmentAndLeftHandSideIsField(creation.getString(), classDiff)) {
						return invocation;
					}
				}
			}
		}
		return null;
	}

	private boolean isCastExpressionCoveringEntireFragment(String expression) {
		String statement = getString();
		int index = -1;
		if(statement.endsWith(LANG.STATEMENT_TERMINATION)) {
			index = statement.indexOf(expression + LANG.STATEMENT_TERMINATION);
		}
		else {
			index = statement.indexOf(expression);
		}
		if(index != -1) {
			String prefix = statement.substring(0, index);
			if(prefix.contains("(") && prefix.contains(")")) {
				int indexOfOpeningParenthesis = prefix.indexOf("(");
				int indexOfClosingParenthesis = prefix.indexOf(")");
				if(indexOfOpeningParenthesis < indexOfClosingParenthesis) {
					String casting = prefix.substring(indexOfOpeningParenthesis, indexOfClosingParenthesis+1);
					boolean castCoversStatement = statement.endsWith(LANG.STATEMENT_TERMINATION) ?
							(LANG.RETURN_SPACE + casting + expression + LANG.STATEMENT_TERMINATION).equals(statement) :
							(casting + expression).equals(statement);
					//the parentheses in quotes are checked only for a cast covering the statement, as they scan the prefix
					if(castCoversStatement &&
							!ReplacementUtil.isInsideSingleQuotes(prefix, indexOfOpeningParenthesis) && !ReplacementUtil.isInsideSingleQuotes(prefix, indexOfClosingParenthesis) &&
							!ReplacementUtil.isInsideDoubleQuotes(prefix, indexOfOpeningParenthesis) && !ReplacementUtil.isInsideDoubleQuotes(prefix, indexOfClosingParenthesis)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	protected boolean containsInitializerOfVariableDeclaration(Set<String> expressions) {
		List<VariableDeclaration> variableDeclarations = getVariableDeclarations();
		if(variableDeclarations.size() == 1 && variableDeclarations.get(0).getInitializer() != null) {
			String initializer = variableDeclarations.get(0).getInitializer().toString();
			if(expressions.contains(initializer) && !getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT)) {
				return true;
			}
		}
		return false;
	}

	//the call of a Rust statement without the operator returning early its error, and without the let declaring no variable, i.e., tester.run::<()>(code)?; and let () = tester.run(code)?; (nushell de4d33d4),
	//or the call whose error is handled by a condition instead, i.e., let Err(e) = task_repo::set_bookmark(self.conn, id, &bookmark) (overseer eada56e9)
	private String withoutLetTryAndAwait(String statement) {
		if(statement.startsWith(Constants.RUST_UNIT_LET)) {
			statement = statement.substring(Constants.RUST_UNIT_LET.length());
		}
		else if(this instanceof AbstractExpression && statement.startsWith(Constants.RUST_LET_ERROR) && statement.contains(LANG.ASSIGNMENT)) {
			statement = statement.substring(statement.indexOf(LANG.ASSIGNMENT) + LANG.ASSIGNMENT.length());
		}
		String suffix = Constants.RUST_TRY + LANG.STATEMENT_TERMINATION;
		if(statement.endsWith(suffix)) {
			statement = statement.substring(0, statement.length() - suffix.length()) + LANG.STATEMENT_TERMINATION;
		}
		//the awaited call, i.e., asyncify(task).await; or asyncify(task).await as the value of a block (tokio c637f6e7)
		String termination = statement.endsWith(LANG.STATEMENT_TERMINATION) ? LANG.STATEMENT_TERMINATION : "";
		suffix = Constants.RUST_AWAIT + termination;
		return statement.endsWith(suffix) ? statement.substring(0, statement.length() - suffix.length()) + termination : statement;
	}

	//the expression of the cast that covers the entire expression, i.e., field.get(null) for field.get(null) as Listener, otherwise the expression itself
	private static String withoutCoveringCast(String expression, List<LeafExpression> castExpressions) {
		for(LeafExpression cast : castExpressions) {
			String castString = cast.getString();
			if(castString.equals(expression) && castString.contains(" as ")) {
				return castString.substring(0, castString.lastIndexOf(" as "));
			}
		}
		return expression;
	}

	private boolean expressionIsTheInitializerOfVariableDeclaration(String expression) {
		List<VariableDeclaration> variableDeclarations = getVariableDeclarations();
		if(variableDeclarations.size() > 0 && variableDeclarations.get(0).getInitializer() != null) {
			String initializer = variableDeclarations.get(0).getInitializer().toString();
			//the cast follows the expression in TypeScript and Kotlin, i.e., HeapAnalyzer(listener).checkForLeaks(heapDump) as HeapAnalysisSuccess
			if((LANG.equals(Constants.TYPESCRIPT) || LANG.equals(Constants.KOTLIN)) && variableDeclarations.get(0).getInitializer().getCastExpressions().size() > 0 && initializer.contains(" as ") && variableDeclarations.get(0).getInitializer().getLambdas().size() == 0) {
				int index = initializer.lastIndexOf(" as ");
				initializer = initializer.substring(0, index);
			}
			if(initializer.equals(expression))
				return true;
			if(initializer.equals(AWAIT + expression)) {
				return true;
			}
			if(LANG.equals(Constants.RUST) && initializer.equals(expression + Constants.RUST_AWAIT)) {
				return true;
			}
			//the TypeScript non-null assertion is erased at runtime, i.e., this.getLast("result")!
			if(LANG.equals(Constants.TYPESCRIPT) && initializer.equals(expression + "!")) {
				return true;
			}
			if(initializer.startsWith("(")) {
				//ignore casting
				String initializerWithoutCasting = initializer.substring(initializer.indexOf(")")+1,initializer.length());
				if(initializerWithoutCasting.equals(expression))
					return true;
			}
			if(initializer.startsWith("(") && initializer.endsWith(")")) {
				//ignore parenthesized
				String initializerWithoutParenthesis = initializer.substring(1,initializer.length()-1);
				if(initializerWithoutParenthesis.equals(expression) || initializerWithoutParenthesis.equals(AWAIT + expression))
					return true;
			}
		}
		return false;
	}

	public boolean expressionIsWrappedInTheInitializerOfVariableDeclaration(String expression) {
		List<VariableDeclaration> variableDeclarations = getVariableDeclarations();
		if(variableDeclarations.size() > 0 && variableDeclarations.get(0).getInitializer() != null) {
			String initializer = variableDeclarations.get(0).getInitializer().toString();
			if(initializer.startsWith("new ")) {
				return false;
			}
			if(initializer.contains(LANG.TERNARY_CONDITION) && initializer.contains(LANG.TERNARY_ELSE)) {
				return false;
			}
			if(initializer.contains("(" + expression + ")") ||
					initializer.contains("," + expression + ")") ||
					initializer.contains("," + expression + ",") ||
					initializer.contains("(" + expression + ",")) {
				return true;
			}
		}
		return false;
	}

	private boolean expressionIsTheRightHandSideOfAssignment(String expression) {
		String statement = getString();
		if(statement.contains(LANG.ASSIGNMENT)) {
			List<LeafExpression> variables = getVariables();
			if(variables.size() > 0) {
				String s = variables.get(0).getString() + LANG.ASSIGNMENT + expression + LANG.STATEMENT_TERMINATION;
				String sWithAwait = variables.get(0).getString() + LANG.ASSIGNMENT + AWAIT + expression + LANG.STATEMENT_TERMINATION;
				if(statement.equals(s) || statement.equals(sWithAwait)) {
					return true;
				}
				if(variables.size() > 1 && variables.get(1).getString().contains(".")) {
					s = variables.get(1).getString() + LANG.ASSIGNMENT + expression + LANG.STATEMENT_TERMINATION;
					if(statement.equals(s)) {
						return true;
					}
				}
				if(statement.startsWith(variables.get(0).getString() + LANG.ASSIGNMENT)) {
					String suffix = statement.substring(statement.indexOf(LANG.ASSIGNMENT) + LANG.ASSIGNMENT.length());
					if(suffix.endsWith(expression + LANG.STATEMENT_TERMINATION)) {
						int index = suffix.indexOf(expression + LANG.STATEMENT_TERMINATION);
						String prefix = suffix.substring(0, index);
						if(prefix.startsWith("(") && prefix.endsWith(")")) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private boolean expressionIsTheRightHandSideOfAssignmentAndLeftHandSideIsField(String expression, UMLAbstractClassDiff classDiff) {
		String statement = getString();
		if(statement.contains(LANG.ASSIGNMENT)) {
			List<LeafExpression> variables = getVariables();
			if(variables.size() > 0) {
				String variable = variables.get(0).getString();
				String s = variable + LANG.ASSIGNMENT + expression + LANG.STATEMENT_TERMINATION;
				if(statement.equals(s) && (variable.startsWith(LANG.THIS_DOT) || classDiff.getOriginalClass().getFieldDeclarationMap().containsKey(variable) ||
						classDiff.getNextClass().getFieldDeclarationMap().containsKey(variable))) {
					return true;
				}
				String beforeAssignment = statement.substring(0, statement.indexOf(LANG.ASSIGNMENT));
				if(variables.size() >= 2) {
					if(beforeAssignment.equals(variable + "." + variables.get(1).getString())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public boolean throwsNewException() {
		if(LANG.equals(Constants.PYTHON))
			return getString().startsWith(LANG.THROW_SPACE);
		return getString().startsWith(LANG.THROW_SPACE + "new ");
	}

	public boolean isLastStatementWithReturn() {
		if(isLastStatement()) {
			return getString().startsWith(LANG.RETURN_SPACE);
		}
		return false;
	}

	public boolean isLastStatementWithBooleanReturn() {
		if(isLastStatement()) {
			return getString().equals(LANG.RETURN_TRUE) || getString().equals(LANG.RETURN_FALSE);
		}
		return false;
	}

	public boolean isLastStatement() {
		if(this instanceof AbstractExpression) {
			return false;
		}
		CompositeStatementObject parent = getParent();
		if(parent != null && parent.getParent() == null) {
			return index == parent.getStatements().size() - 1;
		}
		return false;
	}

	public boolean isLastStatementInParentBlock() {
		if(this instanceof AbstractExpression) {
			return isBlockTailExpression();
		}
		CompositeStatementObject parent = getParent();
		if(parent != null /*&& parent.getParent() != null*/) {
			if(parent.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT)) {
				if(parent.getStatements().size() > index + 1) {
					AbstractStatement next = parent.getStatements().get(index + 1);
					if(next.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_CASE)) {
						return true;
					}
				}
			}
			return index == parent.getStatements().size() - 1;
		}
		return false;
	}

	//the last expression of a block, which is the value of the block and part of its content like a statement, i.e., doubled of { let doubled = x * 2; doubled }
	public boolean isBlockTailExpression() {
		return getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK_TAIL_EXPRESSION);
	}

	public boolean commonReturnStatement() {
		return getString().equals(LANG.RETURN_STATEMENT) ||
				getString().equals(LANG.RETURN_TRUE) ||
				getString().equals(LANG.RETURN_FALSE) ||
				getString().equals(LANG.RETURN_NULL);
	}

	public boolean countableStatement() {
		String statement = getString();
		//covers the cases of lambda expressions having an expression as their body
		if(this instanceof AbstractExpression) {
			return true;
		}
		//covers the cases of methods with only one statement in their body
		if(this instanceof AbstractStatement && ((AbstractStatement)this).getParent() != null &&
				((AbstractStatement)this).getParent().statementCount() == 1 && ((AbstractStatement)this).getParent().getParent() == null) {
			return true;
		}
		return !statement.equals(LANG.OPEN_BLOCK) && !statement.startsWith("catch(") && !statement.startsWith(LANG.CASE_SPACE) &&
				!statement.equals(LANG.RETURN_TRUE) && !statement.equals(LANG.RETURN_FALSE) && !statement.equals(LANG.RETURN_THIS) && !statement.equals(LANG.RETURN_NULL) && !statement.equals(LANG.RETURN_STATEMENT);
	}

	public boolean ownedByLambda() {
		boolean ownedByLambda = false;
		CompositeStatementObject parent = getParent();
		while(parent != null) {
			if(parent.getOwner().isPresent() && parent.getOwner().get() instanceof LambdaExpressionObject) {
				ownedByLambda = true;
			}
			parent = parent.getParent();
		}
		return ownedByLambda;
	}
}
