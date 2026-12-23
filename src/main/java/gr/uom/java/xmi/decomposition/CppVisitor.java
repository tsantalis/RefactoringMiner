package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.cdt.core.dom.ast.IASTPointerOperator;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorMacroExpansion;
import org.eclipse.cdt.core.dom.ast.IASTNode;
import org.eclipse.cdt.core.dom.ast.IASTNodeLocation;
import org.eclipse.cdt.core.dom.ast.IASTMacroExpansionLocation;
import org.eclipse.cdt.core.dom.ast.IASTIdExpression;
import org.eclipse.cdt.core.dom.ast.IASTInitializerClause;
import org.eclipse.cdt.core.dom.ast.IFunction;
import org.eclipse.cdt.core.dom.ast.ASTVisitor;
import org.eclipse.cdt.core.dom.ast.IASTBinaryExpression;
import org.eclipse.cdt.core.dom.ast.IASTConditionalExpression;
import org.eclipse.cdt.core.dom.ast.IASTDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTExpression;
import org.eclipse.cdt.core.dom.ast.IASTDeclarationStatement;
import org.eclipse.cdt.core.dom.ast.IASTFileLocation;
import org.eclipse.cdt.core.dom.ast.IASTFunctionCallExpression;
import org.eclipse.cdt.core.dom.ast.IASTLiteralExpression;
import org.eclipse.cdt.core.dom.ast.IASTName;
import org.eclipse.cdt.core.dom.ast.IASTProblemStatement;
import org.eclipse.cdt.core.dom.ast.IASTSimpleDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTSimpleDeclSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTQualifiedName;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTStructuredBindingDeclaration;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTLambdaExpression;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTNewExpression;
import org.eclipse.cdt.core.dom.ast.IASTCastExpression;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTConstructorInitializer;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTInitializerList;
import org.eclipse.cdt.core.dom.ast.IASTEqualsInitializer;
import org.eclipse.cdt.core.dom.ast.IASTInitializer;
import org.eclipse.cdt.core.dom.ast.IASTInitializerList;
import org.eclipse.cdt.core.dom.ast.IASTFunctionDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTArrayDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTNamedTypeSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTDeclSpecifier;
import org.refactoringminer.util.PathFileUtils;

import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.VariableDeclarationContainer;

public class CppVisitor extends ASTVisitor implements ExpressionElements {
	private static final Pattern WITHOUT_INVOKER = Pattern.compile("(::)?\\b(?!if|while|for|switch|catch|return\\b)[a-zA-Z_][a-zA-Z0-9_]*\\s*\\(");
	private static final Pattern WITH_INVOKER = Pattern.compile("(\\b[a-zA-Z_][a-zA-Z0-9_]*|::)(\\.|->|::)([a-zA-Z_][a-zA-Z0-9_]*)\\s*\\(");
	private String sourceFolder;
	private String filePath;
	private VariableDeclarationContainer container;
	private Map<String, Set<VariableDeclaration>> activeVariableDeclarations;
	private final String fileContent;
	
	private List<LeafExpression> variables = new ArrayList<>();
	private List<String> types = new ArrayList<>();
	private List<AbstractCall> methodInvocations = new ArrayList<>();
	private List<VariableDeclaration> variableDeclarations = new ArrayList<VariableDeclaration>();
	private List<AnonymousClassDeclarationObject> anonymousClassDeclarations = new ArrayList<AnonymousClassDeclarationObject>();
	private List<LeafExpression> textBlocks = new ArrayList<>();
	private List<LeafExpression> stringLiterals = new ArrayList<>();
	private List<LeafExpression> charLiterals = new ArrayList<>();
	private List<LeafExpression> numberLiterals = new ArrayList<>();
	private List<LeafExpression> nullLiterals = new ArrayList<>();
	private List<LeafExpression> booleanLiterals = new ArrayList<>();
	private List<LeafExpression> typeLiterals = new ArrayList<>();
	private List<AbstractCall> creations = new ArrayList<>();
	private List<LeafExpression> infixExpressions = new ArrayList<>();
	private List<LeafExpression> assignments = new ArrayList<>();
	private List<String> infixOperators = new ArrayList<>();
	private List<LeafExpression> arrayAccesses = new ArrayList<>();
	private List<LeafExpression> prefixExpressions = new ArrayList<>();
	private List<LeafExpression> postfixExpressions = new ArrayList<>();
	private List<LeafExpression> thisExpressions = new ArrayList<>();
	private List<LeafExpression> arguments = new ArrayList<>();
	private List<LeafExpression> parenthesizedExpressions = new ArrayList<>();
	private List<LeafExpression> castExpressions = new ArrayList<>();
	private List<LeafExpression> instanceofExpressions = new ArrayList<>();
	private List<LeafExpression> patternInstanceofExpressions = new ArrayList<>();
	private List<CollectionLiteral> collectionLiterals = new ArrayList<>();
	private List<TernaryOperatorExpression> ternaryOperatorExpressions = new ArrayList<TernaryOperatorExpression>();
	private List<LambdaExpressionObject> lambdas = new ArrayList<LambdaExpressionObject>();
	private List<ComprehensionExpression> comprehensions = new ArrayList<ComprehensionExpression>();

	public CppVisitor(String sourceFolder, String filePath, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.sourceFolder = sourceFolder;
		this.filePath = filePath;
		this.container = container;
		this.activeVariableDeclarations = activeVariableDeclarations;
		this.fileContent = fileContent;
		this.shouldVisitDeclarations = true;
		this.shouldVisitStatements = true;
		this.shouldVisitDeclarators = true;
		this.shouldVisitExpressions = true;
		this.shouldVisitProblems = true;
		this.shouldVisitNames = true;
		this.shouldVisitInitializers = true;
	}

	public int visit(IASTDeclaration declaration) {
		if(declaration instanceof IASTSimpleDeclaration simpleDeclaration) {
			String type = declaredType(simpleDeclaration);
			if(type != null) {
				types.add(type);
			}
			//the bound variables of a structured binding are names, as it has no declarators, i.e., tile and operand in auto& [tile, operand] = tile_and_operand;
			if(simpleDeclaration instanceof ICPPASTStructuredBindingDeclaration structuredBindingDeclaration) {
				for(IASTName name : structuredBindingDeclaration.getNames()) {
					variableDeclarations.add(new VariableDeclaration(sourceFolder, filePath, name, structuredBindingDeclaration.getDeclSpecifier(), container, activeVariableDeclarations, fileContent));
				}
			}
			IASTDeclarator[] declarators = simpleDeclaration.getDeclarators();
			for(IASTDeclarator declarator : declarators) {
				VariableDeclaration variableDeclaration = new VariableDeclaration(sourceFolder, filePath, declarator, simpleDeclaration.getDeclSpecifier(), container, activeVariableDeclarations, fileContent);
				variableDeclarations.add(variableDeclaration);
				ObjectCreation creation = construction(declarator, simpleDeclaration.getDeclSpecifier(), variableDeclaration);
				if(creation != null) {
					creations.add(creation);
				}
			}
		}
		return super.visit(declaration);
	}

	//the type of the first declared variable as written, without the storage classes, i.e., const std::vector<int>& in static const std::vector<int>& x = y;
	private static String declaredType(IASTSimpleDeclaration declaration) {
		IASTDeclSpecifier declSpecifier = declaration.getDeclSpecifier();
		if(!(declSpecifier instanceof IASTNamedTypeSpecifier) && !(declSpecifier instanceof IASTSimpleDeclSpecifier)) {
			return null;
		}
		String type = declSpecifier.getRawSignature();
		//the pointer and reference operators belong to the declarator, i.e., * in A* x;
		if(declaration.getDeclarators().length > 0) {
			IASTPointerOperator[] operators = declaration.getDeclarators()[0].getPointerOperators();
			if(operators.length > 0) {
				IASTFileLocation start = declSpecifier.getFileLocation();
				IASTFileLocation end = operators[operators.length-1].getFileLocation();
				if(start != null && end != null) {
					int offset = declaration.getFileLocation().getNodeOffset();
					type = declaration.getRawSignature().substring(start.getNodeOffset() - offset, end.getNodeOffset() + end.getNodeLength() - offset);
				}
			}
		}
		type = STORAGE_CLASSES.matcher(singleLine(type)).replaceFirst("");
		return type.isEmpty() ? null : type;
	}

	private static final Pattern STORAGE_CLASSES = Pattern.compile("^((static|constexpr|inline|extern|mutable|thread_local|register)\\b\\s*)+");

	//the construction of a variable of a class type with arguments, i.e., T x(a, b), T x{a, b} and T x = {a, b}, but not int x{0} or int x[] = {1, 2}
	private ObjectCreation construction(IASTDeclarator declarator, IASTDeclSpecifier declSpecifier, VariableDeclaration variableDeclaration) {
		if(!(declSpecifier instanceof IASTNamedTypeSpecifier) || declarator instanceof IASTArrayDeclarator || declarator instanceof IASTFunctionDeclarator) {
			return null;
		}
		IASTInitializer initializer = declarator.getInitializer();
		//the creation of T x = {a, b} includes =, like the initializer of the variable declaration, so that it covers the initializer
		if(initializer instanceof IASTEqualsInitializer equalsInitializer && equalsInitializer.getInitializerClause() instanceof ICPPASTInitializerList list) {
			return new ObjectCreation(sourceFolder, filePath, equalsInitializer, list.getClauses(), variableDeclaration.getType(), container, fileContent);
		}
		if(initializer instanceof ICPPASTInitializerList list) {
			return new ObjectCreation(sourceFolder, filePath, list, list.getClauses(), variableDeclaration.getType(), container, fileContent);
		}
		if(initializer instanceof ICPPASTConstructorInitializer constructorInitializer) {
			return new ObjectCreation(sourceFolder, filePath, constructorInitializer, constructorInitializer.getArguments(), variableDeclaration.getType(), container, fileContent);
		}
		return null;
	}

	private static boolean calledFunctionName(IASTName name) {
		return name.getParent() instanceof IASTIdExpression id && id.getParent() instanceof IASTFunctionCallExpression call && call.getFunctionNameExpression() == id;
	}

	public int visit(IASTInitializer initializer) {
		if(initializer instanceof IASTInitializerList list) {
			collectionLiterals.add(new CollectionLiteral(sourceFolder, filePath, list, container, fileContent));
		}
		return PROCESS_CONTINUE;
	}

	public int visit(IASTName name) {
		//the segments of a qualified name, which is not the name of a called function, are not variables, the qualified name is, i.e., CDesktopAnimationManager::ANIMATION_TYPE_IN
		if(!(name.getParent() instanceof ICPPASTQualifiedName qualifiedName) || calledFunctionName(qualifiedName)) {
			LeafExpression leafExpression = new LeafExpression(sourceFolder, filePath, name, CodeElementType.SIMPLE_NAME, container, fileContent);
			variables.add(leafExpression);
		}
		if(functionPassedAsArgument(name)) {
			methodInvocations.add(new MethodReference(sourceFolder, filePath, name, fileContent));
		}
		return super.visit(name);
	}

	//a function passed by its name to a call, i.e., thread_stack_free_rcu in call_rcu(rh, thread_stack_free_rcu), which is not a variable in scope
	private boolean functionPassedAsArgument(IASTName name) {
		if(name.getParent() instanceof IASTIdExpression id && id.getParent() instanceof IASTFunctionCallExpression call && call.getFunctionNameExpression() != id &&
				!activeVariableDeclarations.containsKey(name.toString())) {
			for(IASTInitializerClause argument : call.getArguments()) {
				if(argument == id) {
					return name.resolveBinding() instanceof IFunction;
				}
			}
		}
		return false;
	}

	private Map<String, OperationInvocation> extractAllMethodCalls(int startOffset, String input, Pattern pattern) {
		Map<String, OperationInvocation> results = new LinkedHashMap<>();
		if (input == null || input.isEmpty()) return results;
		Matcher matcher = pattern.matcher(input);

		int searchIdx = 0;
		while (matcher.find(searchIdx)) {
			int startOfCall = matcher.start();
			int openParenIdx = matcher.end() - 1; // Index of the opening '('
			String beforeParenthesis = singleLine(input.substring(startOfCall, openParenIdx));

			// Find the true matching closing parenthesis
			int closeParenIdx = findMatchingParenthesis(input, openParenIdx);

			if (closeParenIdx != -1) {
				// Extract the full method call
				String fullCall = singleLine(input.substring(startOfCall, closeParenIdx + 1));
				int start = startOffset + startOfCall;
				int end = startOffset + closeParenIdx + 1;
				int length = end - start;
				LocationInfo location = new LocationInfo(sourceFolder, filePath, start, length, end, CodeElementType.METHOD_INVOCATION, fileContent);
				String expression = null;
				String name = beforeParenthesis;
				if(beforeParenthesis.contains("::")) {
					expression = beforeParenthesis.substring(0, beforeParenthesis.lastIndexOf("::"));
					name = beforeParenthesis.substring(beforeParenthesis.lastIndexOf("::") + 2, beforeParenthesis.length());
				}
				else if(beforeParenthesis.contains("->")) {
					expression = beforeParenthesis.substring(0, beforeParenthesis.lastIndexOf("->"));
					name = beforeParenthesis.substring(beforeParenthesis.lastIndexOf("->") + 2, beforeParenthesis.length());
				}
				else if(beforeParenthesis.contains(".")) {
					expression = beforeParenthesis.substring(0, beforeParenthesis.lastIndexOf("."));
					name = beforeParenthesis.substring(beforeParenthesis.lastIndexOf(".") + 1, beforeParenthesis.length());
				}
				String arguments = singleLine(input.substring(openParenIdx + 1, closeParenIdx)).strip();
				String[] args = arguments.length() > 0 ? arguments.split("\\s*,\\s*") : new String[] {};
				OperationInvocation invocation = new OperationInvocation(fullCall, location, container, name, expression, args);
				results.put(fullCall, invocation);
				// Advance search index just past the opening token to catch nested calls inside this one
				searchIdx = matcher.start() + 1;
			} else {
				searchIdx = matcher.end();
			}
		}
		return results;
	}

	private static int findMatchingParenthesis(String str, int openIdx) {
		int counter = 0;
		for (int i = openIdx; i < str.length(); i++) {
			if (str.charAt(i) == '(') {
				counter++;
			} else if (str.charAt(i) == ')') {
				counter--;
				if (counter == 0) {
					return i; // Found the matching closing parenthesis
				}
			}
		}
		return -1; // Unmatched parenthesis
	}

	//the line breaks and the indentation of a construct written on several lines as one space, or as nothing after ( and [ and before ) ] , . and ->,
	//so that the code is compared like the code written on one line, i.e., f(\n    a,\n    b) as f(a, b)
	//whether the code opens more parentheses than it closes, outside string and character literals and comments, i.e., ASSIGN_OR_RETURN(auto x, f({{a, b}}
	public static boolean unbalancedParentheses(String code) {
		int depth = 0;
		for(int i = 0; i < code.length(); i++) {
			char c = code.charAt(i);
			if(c == '"' || c == '\'') {
				for(i++; i < code.length() && code.charAt(i) != c; i++) {
					if(code.charAt(i) == '\\') {
						i++;
					}
				}
			}
			else if(c == '/' && i + 1 < code.length() && code.charAt(i + 1) == '/') {
				int end = code.indexOf('\n', i);
				i = end < 0 ? code.length() : end;
			}
			else if(c == '/' && i + 1 < code.length() && code.charAt(i + 1) == '*') {
				int end = code.indexOf("*/", i + 2);
				i = end < 0 ? code.length() : end + 1;
			}
			else if(c == '(') {
				depth++;
			}
			else if(c == ')') {
				depth--;
			}
		}
		return depth > 0;
	}

	private static final Pattern LOOP_MACRO_HEADER = Pattern.compile("[A-Za-z_]\\w*\\s*\\(.*\\)", Pattern.DOTALL);

	//a macro used as a loop header without braces, which CDT parses as a declaration without semicolon followed by the problem it reports again at its end,
	//i.e., for_each_possible_cpu(cpu) followed by total += per_cpu(process_counts, cpu);, so that it is the call followed by the statement it repeats,
	//like for_each_thread(leader, parent) followed by a block, which CDT parses as a call without semicolon
	public static boolean loopMacroHeader(IASTStatement statement, IASTStatement next, String fileContent) {
		if(!(statement instanceof IASTDeclarationStatement) || !(next instanceof IASTProblemStatement)) {
			return false;
		}
		IASTFileLocation location = statement.getFileLocation();
		IASTFileLocation problem = next.getFileLocation();
		if(location == null || problem == null) {
			return false;
		}
		int start = location.getNodeOffset();
		int end = start + location.getNodeLength();
		return problem.getNodeOffset() >= start && problem.getNodeOffset() + problem.getNodeLength() <= end && end <= fileContent.length() &&
				LOOP_MACRO_HEADER.matcher(fileContent.substring(start, end)).matches();
	}

	//the parts are visited once, by this visitor, and modeled from what it collected for each of them, since modeling them with their own visitors
	//while this visitor also visits them doubles the work at each nesting level, i.e., a0 ? b0 : a1 ? b1 : ... (issue #1267);
	//the ternary operator precedes the elements of its parts, and GNU a ?: b has no positive result expression and means a ? a : b
	private int visitConditionalExpression(IASTConditionalExpression expression) {
		int[] start = ExpressionElements.sizes(this);
		expression.getLogicalConditionExpression().accept(this);
		int[] afterCondition = ExpressionElements.sizes(this);
		if(expression.getPositiveResultExpression() != null) {
			expression.getPositiveResultExpression().accept(this);
		}
		int[] afterThen = ExpressionElements.sizes(this);
		expression.getNegativeResultExpression().accept(this);
		int[] end = ExpressionElements.sizes(this);
		AbstractExpression condition = part(expression.getLogicalConditionExpression(), CodeElementType.TERNARY_OPERATOR_CONDITION, start, afterCondition);
		AbstractExpression thenExpression = expression.getPositiveResultExpression() == null ? condition :
			part(expression.getPositiveResultExpression(), CodeElementType.TERNARY_OPERATOR_THEN_EXPRESSION, afterCondition, afterThen);
		TernaryOperatorExpression ternary = new TernaryOperatorExpression(sourceFolder, filePath, expression, container, fileContent, condition, thenExpression,
				part(expression.getNegativeResultExpression(), CodeElementType.TERNARY_OPERATOR_ELSE_EXPRESSION, afterThen, end));
		ternaryOperatorExpressions.add(start[ExpressionElements.TERNARY_OPERATOR_EXPRESSIONS], ternary);
		return PROCESS_SKIP;
	}

	private AbstractExpression part(IASTExpression part, CodeElementType codeElementType, int[] from, int[] to) {
		return new AbstractExpression(new LocationInfo(sourceFolder, filePath, part, codeElementType, fileContent), singleLine(part.getRawSignature()), ExpressionElements.slice(this, from, to));
	}

	//the name of an identifier that CDT took from an argument of a macro expanded in the file, whose raw signature is the whole macro call,
	//i.e., ScharrDerivInvoker_SIMD and src in CV_CPU_DISPATCH(ScharrDerivInvoker_SIMD, (src, dst, range), CV_CPU_DISPATCH_MODES_ALL) of opencv 00833f98,
	//found in the arguments of the macro call, since the image locations of the names are not computed without the AST diff
	public static String rawSignature(IASTNode node) {
		IASTNodeLocation[] locations = node.getNodeLocations();
		if(node instanceof IASTIdExpression id && locations.length == 1 && locations[0] instanceof IASTMacroExpansionLocation expansionLocation) {
			IASTPreprocessorMacroExpansion expansion = expansionLocation.getExpansion();
			String name = id.getName().toString();
			String call = expansion.getRawSignature();
			int arguments = call.indexOf('(');
			if(!name.isEmpty() && arguments > 0 && containsIdentifier(call, name, arguments)) {
				return name;
			}
		}
		return node.getRawSignature();
	}

	//the identifier occurs in the code after the index as a whole identifier, not qualified by a scope, i.e., src in (src, dst, range) but not in src_ or cv::src
	private static boolean containsIdentifier(String code, String identifier, int from) {
		for(int index = code.indexOf(identifier, from); index >= 0; index = code.indexOf(identifier, index + 1)) {
			int end = index + identifier.length();
			boolean startsIdentifier = index == 0 || !(isIdentifierPart(code.charAt(index - 1)) || code.charAt(index - 1) == ':');
			boolean endsIdentifier = end == code.length() || !isIdentifierPart(code.charAt(end));
			if(startsIdentifier && endsIdentifier) {
				return true;
			}
		}
		return false;
	}

	private static boolean isIdentifierPart(char c) {
		return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_';
	}

	public static String singleLine(String code) {
		if(code.indexOf('/') >= 0) {
			code = withoutComments(code);
		}
		if(code.indexOf('\n') < 0) {
			return code;
		}
		Matcher matcher = LINE_BREAK.matcher(code);
		StringBuilder sb = new StringBuilder();
		int last = 0;
		while(matcher.find()) {
			sb.append(code, last, matcher.start());
			char previous = matcher.start() > 0 ? code.charAt(matcher.start() - 1) : ' ';
			String next = code.substring(matcher.end());
			boolean join = previous == '(' || previous == '[' || previous == '{' || next.startsWith(")") || next.startsWith("]") || next.startsWith("}") || next.startsWith(",") || next.startsWith(".") || next.startsWith("->");
			if(!join && matcher.end() < code.length() && matcher.start() > 0) {
				sb.append(' ');
			}
			last = matcher.end();
		}
		sb.append(code, last, code.length());
		return sb.toString();
	}

	private static final Pattern LINE_BREAK = Pattern.compile("[ \\t]*(\\\\)?\\r?\\n\\s*");

	//the code without its comments outside string and character literals, like the code of Java statements, i.e., {/*config=*/std::move(config), /*failure=*/ Failure{...}}
	//as {std::move(config), Failure{...}}; a comment is removed with the spaces after it, and a space is kept between the names it separated, i.e., int/*x*/y as int y
	static String withoutComments(String code) {
		if(!code.contains("/*") && !code.contains("//")) {
			return code;
		}
		StringBuilder sb = new StringBuilder(code.length());
		char quote = 0;
		int i = 0;
		while(i < code.length()) {
			char c = code.charAt(i);
			if(quote != 0) {
				sb.append(c);
				if(c == '\\' && i + 1 < code.length()) {
					sb.append(code.charAt(i + 1));
					i += 2;
					continue;
				}
				if(c == quote) {
					quote = 0;
				}
				i++;
				continue;
			}
			if(c == '"' || c == '\'') {
				quote = c;
				sb.append(c);
				i++;
				continue;
			}
			boolean block = c == '/' && i + 1 < code.length() && code.charAt(i + 1) == '*';
			boolean line = c == '/' && i + 1 < code.length() && code.charAt(i + 1) == '/';
			if(!block && !line) {
				sb.append(c);
				i++;
				continue;
			}
			int end;
			if(block) {
				int close = code.indexOf("*/", i + 2);
				end = close < 0 ? code.length() : close + 2;
			}
			else {
				int lineEnd = code.indexOf('\n', i);
				end = lineEnd < 0 ? code.length() : lineEnd;
			}
			while(end < code.length() && (code.charAt(end) == ' ' || code.charAt(end) == '\t')) {
				end++;
			}
			if(sb.length() > 0 && end < code.length() && Character.isJavaIdentifierPart(sb.charAt(sb.length() - 1)) && Character.isJavaIdentifierPart(code.charAt(end))) {
				sb.append(' ');
			}
			i = end;
		}
		return sb.toString();
	}

	public int visit(IASTStatement statement) {
		if(statement instanceof IASTProblemStatement problem) {
			IASTFileLocation fileLocation = problem.getFileLocation();
			int startOffset = fileLocation.getNodeOffset();
			if(problem.getRawSignature().startsWith("new->") && PathFileUtils.isCFile(filePath)) {
				LocationInfo location = new LocationInfo(sourceFolder, filePath, startOffset, 3, startOffset+3, CodeElementType.SIMPLE_NAME, fileContent);
				LeafExpression leafExpression = new LeafExpression("new", location);
				variables.add(leafExpression);
			}
			Map<String, OperationInvocation> calls = extractAllMethodCalls(startOffset, problem.getRawSignature(), WITH_INVOKER);
			Map<String, OperationInvocation> callsWithout = extractAllMethodCalls(startOffset, problem.getRawSignature(), WITHOUT_INVOKER);
			Map<String, OperationInvocation> toAdd = new LinkedHashMap<>();
			for(String call : callsWithout.keySet()) {
				boolean found = false;
				for(String previous : calls.keySet()) {
					if(previous.contains(call)) {
						found = true;
						break;
					}
				}
				if(!found) {
					toAdd.put(call, callsWithout.get(call));
				}
			}
			methodInvocations.addAll(calls.values());
			methodInvocations.addAll(toAdd.values());
		}
		return super.visit(statement);
	}

	public int visit(IASTExpression expression) {
		if (expression instanceof IASTFunctionCallExpression functionCall) {
			OperationInvocation invocation = new OperationInvocation(sourceFolder, filePath, functionCall, container, fileContent);
			methodInvocations.add(invocation);
		}
		else if(expression instanceof IASTBinaryExpression binaryExpression) {
			if(binaryExpression.getOperator() == IASTBinaryExpression.op_assign) {
				LeafExpression leafExpression = new LeafExpression(sourceFolder, filePath, binaryExpression, CodeElementType.ASSIGNMENT, container, fileContent);
				assignments.add(leafExpression);
			}
			else {
				LeafExpression leafExpression = new LeafExpression(sourceFolder, filePath, binaryExpression, CodeElementType.INFIX_EXPRESSION, container, fileContent);
				infixExpressions.add(leafExpression);
				infixOperators.add(getOperatorString(binaryExpression));
			}
		}
		else if(expression instanceof ICPPASTLambdaExpression lambdaExpression) {
			LambdaExpressionObject lambda = new LambdaExpressionObject(sourceFolder, filePath, lambdaExpression, container, activeVariableDeclarations, fileContent);
			lambdas.add(lambda);
			//like Java and TypeScript, the body of a lambda is modeled by the lambda, not by the statement containing it, since visiting it again
			//models every nested lambda twice and doubles the work at each nesting level, i.e., [&]() { return [&]() { return ...; }(); }() (issue #1267)
			return PROCESS_SKIP;
		}
		else if(expression instanceof ICPPASTNewExpression newExpression) {
			ObjectCreation invocation = new ObjectCreation(sourceFolder, filePath, newExpression, container, fileContent);
			creations.add(invocation);
		}
		else if(expression instanceof IASTCastExpression castExpression) {
			LeafExpression leafExpression = new LeafExpression(sourceFolder, filePath, castExpression, CodeElementType.CAST_EXPRESSION, container, fileContent);
			castExpressions.add(leafExpression);
		}
		else if(expression instanceof IASTConditionalExpression conditionalExpression) {
			return visitConditionalExpression(conditionalExpression);
		}
		else if(expression instanceof IASTLiteralExpression literal) {
			if(literal.getKind() == IASTLiteralExpression.lk_string_literal) {
				LeafExpression leafExpression = new LeafExpression(sourceFolder, filePath, literal, CodeElementType.STRING_LITERAL, container, fileContent);
				stringLiterals.add(leafExpression);
			}
			else if(literal.getKind() == IASTLiteralExpression.lk_integer_constant || literal.getKind() == IASTLiteralExpression.lk_float_constant) {
				LeafExpression leafExpression = new LeafExpression(sourceFolder, filePath, literal, CodeElementType.NUMBER_LITERAL, container, fileContent);
				numberLiterals.add(leafExpression);
			}
			else if(literal.getKind() == IASTLiteralExpression.lk_false || literal.getKind() == IASTLiteralExpression.lk_true) {
				LeafExpression leafExpression = new LeafExpression(sourceFolder, filePath, literal, CodeElementType.BOOLEAN_LITERAL, container, fileContent);
				booleanLiterals.add(leafExpression);
			}
			else if(literal.getKind() == IASTLiteralExpression.lk_char_constant) {
				LeafExpression leafExpression = new LeafExpression(sourceFolder, filePath, literal, CodeElementType.CHAR_LITERAL, container, fileContent);
				charLiterals.add(leafExpression);
			}
			else if(literal.getKind() == IASTLiteralExpression.lk_this) {
				LeafExpression leafExpression = new LeafExpression(sourceFolder, filePath, literal, CodeElementType.THIS_EXPRESSION, container, fileContent);
				thisExpressions.add(leafExpression);
			}
			else if(literal.getKind() == IASTLiteralExpression.lk_nullptr) {
				LeafExpression leafExpression = new LeafExpression(sourceFolder, filePath, literal, CodeElementType.NULL_LITERAL, container, fileContent);
				nullLiterals.add(leafExpression);
			}
		}
		return super.visit(expression);
	}

	public static String getOperatorString(IASTBinaryExpression binaryExpr) {
		switch (binaryExpr.getOperator()) {
			case IASTBinaryExpression.op_plus:               return "+";
			case IASTBinaryExpression.op_minus:              return "-";
			case IASTBinaryExpression.op_multiply:           return "*";
			case IASTBinaryExpression.op_divide:             return "/";
			case IASTBinaryExpression.op_modulo:             return "%";
			case IASTBinaryExpression.op_assign:             return "=";
			case IASTBinaryExpression.op_equals:             return "==";
			case IASTBinaryExpression.op_notequals:          return "!=";
			case IASTBinaryExpression.op_greaterThan:        return ">";
			case IASTBinaryExpression.op_greaterEqual:       return ">=";
			case IASTBinaryExpression.op_lessThan:           return "<";
			case IASTBinaryExpression.op_lessEqual:          return "<=";
			case IASTBinaryExpression.op_binaryAnd:          return "&";
			case IASTBinaryExpression.op_binaryAndAssign:    return "&=";
			case IASTBinaryExpression.op_binaryOr:           return "|";
			case IASTBinaryExpression.op_binaryOrAssign:     return "|=";
			case IASTBinaryExpression.op_binaryXor:          return "^";
			case IASTBinaryExpression.op_binaryXorAssign:    return "^=";
			case IASTBinaryExpression.op_logicalAnd:         return "&&";
			case IASTBinaryExpression.op_logicalOr:          return "||";
			case IASTBinaryExpression.op_shiftLeft:          return "<<";
			case IASTBinaryExpression.op_shiftRight:         return ">>";
			case IASTBinaryExpression.op_shiftLeftAssign:    return "<<=";
			case IASTBinaryExpression.op_shiftRightAssign:   return ">>=";
			case IASTBinaryExpression.op_plusAssign:         return "+=";
			case IASTBinaryExpression.op_minusAssign:        return "-=";
			case IASTBinaryExpression.op_multiplyAssign:     return "*=";
			case IASTBinaryExpression.op_divideAssign:       return "/=";
			case IASTBinaryExpression.op_moduloAssign:       return "%=";
			case IASTBinaryExpression.op_pmdot:              return ".**";
			case IASTBinaryExpression.op_pmarrow:            return "->*";
			case IASTBinaryExpression.op_ellipses:           return "...";
			case IASTBinaryExpression.op_max:                return ">?";
			case IASTBinaryExpression.op_min:                return ">?";
			default:                                         return "unknown";
		}
	}

	public List<LeafExpression> getVariables() {
		return variables;
	}

	public List<String> getTypes() {
		return types;
	}

	public List<AbstractCall> getMethodInvocations() {
		return methodInvocations;
	}

	public List<VariableDeclaration> getVariableDeclarations() {
		return variableDeclarations;
	}

	public List<AnonymousClassDeclarationObject> getAnonymousClassDeclarations() {
		return anonymousClassDeclarations;
	}

	public List<LeafExpression> getTextBlocks() {
		return textBlocks;
	}

	public List<LeafExpression> getStringLiterals() {
		return stringLiterals;
	}

	public List<LeafExpression> getCharLiterals() {
		return charLiterals;
	}

	public List<LeafExpression> getNumberLiterals() {
		return numberLiterals;
	}

	public List<LeafExpression> getNullLiterals() {
		return nullLiterals;
	}

	public List<LeafExpression> getBooleanLiterals() {
		return booleanLiterals;
	}

	public List<LeafExpression> getTypeLiterals() {
		return typeLiterals;
	}

	public List<AbstractCall> getCreations() {
		return creations;
	}

	public List<LeafExpression> getInfixExpressions() {
		return infixExpressions;
	}

	public List<LeafExpression> getAssignments() {
		return assignments;
	}

	public List<String> getInfixOperators() {
		return infixOperators;
	}

	public List<LeafExpression> getArrayAccesses() {
		return arrayAccesses;
	}

	public List<LeafExpression> getPrefixExpressions() {
		return prefixExpressions;
	}

	public List<LeafExpression> getPostfixExpressions() {
		return postfixExpressions;
	}

	public List<LeafExpression> getThisExpressions() {
		return thisExpressions;
	}

	public List<LeafExpression> getArguments() {
		return arguments;
	}

	public List<LeafExpression> getParenthesizedExpressions() {
		return parenthesizedExpressions;
	}

	public List<LeafExpression> getCastExpressions() {
		return castExpressions;
	}

	public List<LeafExpression> getInstanceofExpressions() {
		return instanceofExpressions;
	}

	public List<LeafExpression> getPatternInstanceofExpressions() {
		return patternInstanceofExpressions;
	}

	public List<CollectionLiteral> getCollectionLiterals() {
		return collectionLiterals;
	}

	public List<TernaryOperatorExpression> getTernaryOperatorExpressions() {
		return ternaryOperatorExpressions;
	}

	public List<LambdaExpressionObject> getLambdas() {
		return lambdas;
	}

	public List<ComprehensionExpression> getComprehensions() {
		return comprehensions;
	}
}
