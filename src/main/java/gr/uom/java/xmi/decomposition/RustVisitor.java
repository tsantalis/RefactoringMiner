package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.ast.RustAst;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;

//the elements of a Rust statement or expression (step 3 of the Rust model spike), collected as the Java visitor collects them:
//calls a.f(x), T::f(x) and f(x) with their receivers, macro calls name!(…) with their arguments when these parse as expressions (D7),
//struct expressions and tuple struct calls as creations, names, self, literals, operators, casts, closures and async and gen blocks as lambdas; patterns declare variables
//and are not variables themselves, and the items declared in a body are not visited
public class RustVisitor implements ExpressionElements {
	private final String sourceFolder;
	private final String filePath;
	private final VariableDeclarationContainer container;
	private final Map<String, Set<VariableDeclaration>> activeVariableDeclarations;
	private final String fileContent;
	private final RustItems items;
	private final List<LeafExpression> variables = new ArrayList<>();
	private final List<String> types = new ArrayList<>();
	private final List<VariableDeclaration> variableDeclarations = new ArrayList<>();
	private final List<AbstractCall> methodInvocations = new ArrayList<>();
	private final List<AnonymousClassDeclarationObject> anonymousClassDeclarations = new ArrayList<>();
	private final List<LeafExpression> textBlocks = new ArrayList<>();
	private final List<LeafExpression> stringLiterals = new ArrayList<>();
	private final List<LeafExpression> charLiterals = new ArrayList<>();
	private final List<LeafExpression> numberLiterals = new ArrayList<>();
	private final List<LeafExpression> nullLiterals = new ArrayList<>();
	private final List<LeafExpression> booleanLiterals = new ArrayList<>();
	private final List<LeafExpression> typeLiterals = new ArrayList<>();
	private final List<AbstractCall> creations = new ArrayList<>();
	private final List<LeafExpression> infixExpressions = new ArrayList<>();
	private final List<LeafExpression> assignments = new ArrayList<>();
	private final List<String> infixOperators = new ArrayList<>();
	private final List<LeafExpression> arrayAccesses = new ArrayList<>();
	private final List<LeafExpression> prefixExpressions = new ArrayList<>();
	private final List<LeafExpression> postfixExpressions = new ArrayList<>();
	private final List<LeafExpression> thisExpressions = new ArrayList<>();
	private final List<LeafExpression> arguments = new ArrayList<>();
	private final List<LeafExpression> parenthesizedExpressions = new ArrayList<>();
	private final List<LeafExpression> castExpressions = new ArrayList<>();
	private final List<LeafExpression> instanceofExpressions = new ArrayList<>();
	private final List<LeafExpression> patternInstanceofExpressions = new ArrayList<>();
	private final List<CollectionLiteral> collectionLiterals = new ArrayList<>();
	private final List<TernaryOperatorExpression> ternaryOperatorExpressions = new ArrayList<>();
	private final List<LambdaExpressionObject> lambdas = new ArrayList<>();
	private final List<ComprehensionExpression> comprehensions = new ArrayList<>();
	//the variables declared within the visited node, i.e., x of |x| f(x), which are not active variables of its statement
	private final Set<String> declaredNames = new HashSet<>();

	private static final Set<SyntaxKind> ASSIGNMENT_OPERATORS = EnumSet.of(SyntaxKind.EQ, SyntaxKind.PLUSEQ, SyntaxKind.MINUSEQ, SyntaxKind.STAREQ,
			SyntaxKind.SLASHEQ, SyntaxKind.PERCENTEQ, SyntaxKind.AMPEQ, SyntaxKind.PIPEEQ, SyntaxKind.CARETEQ, SyntaxKind.SHLEQ, SyntaxKind.SHREQ);
	//the items a body may declare, which are not visited as parts of its statements
	static final Set<SyntaxKind> ITEMS = EnumSet.of(SyntaxKind.FN, SyntaxKind.STRUCT, SyntaxKind.ENUM, SyntaxKind.UNION, SyntaxKind.TRAIT, SyntaxKind.IMPL,
			SyntaxKind.USE, SyntaxKind.TYPE_ALIAS, SyntaxKind.MODULE, SyntaxKind.MACRO_RULES, SyntaxKind.MACRO_DEF,
			SyntaxKind.EXTERN_BLOCK, SyntaxKind.EXTERN_CRATE);

	public RustVisitor(String sourceFolder, String filePath, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations,
			String fileContent, RustItems items) {
		this.sourceFolder = sourceFolder;
		this.items = items;
		this.filePath = filePath;
		this.container = container;
		this.activeVariableDeclarations = activeVariableDeclarations;
		this.fileContent = fileContent;
	}

	//an expression of a statement, i.e., the condition of an if, modeled with its own visitor
	public static AbstractExpression expression(String sourceFolder, String filePath, RustSyntaxNode node, CodeElementType codeElementType,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, RustItems items) {
		RustVisitor visitor = new RustVisitor(sourceFolder, filePath, container, activeVariableDeclarations, fileContent, items);
		visitor.visit(node);
		return new AbstractExpression(new LocationInfo(sourceFolder, filePath, node, codeElementType, fileContent), RustFlattener.flatten(node, fileContent), visitor);
	}

	public void visit(RustSyntaxNode node) {
		if(node == null || node.isToken()) {
			return;
		}
		SyntaxKind kind = node.kind();
		if(kind == SyntaxKind.ATTR || kind == SyntaxKind.DOC_COMMENT || ITEMS.contains(kind)) {
			return;
		}
		switch(kind) {
			case CLOSURE_EXPR -> closure(node);
			case CONST, STATIC -> constant(node);
			case BLOCK_EXPR -> {
				if(isLambdaBlock(node)) {
					lambdaBlock(node);
				}
				else {
					visitChildren(node);
				}
			}
			case IF_EXPR -> {
				TernaryOperatorExpression ternary = node.parent() != null && node.parent().kind() == SyntaxKind.ARG_LIST ? ternary(node) : null;
				if(ternary != null) {
					ternaryOperatorExpressions.add(ternary);
				}
				visitChildren(node);
			}
			case MACRO_CALL -> macroCall(node);
			case CALL_EXPR -> call(node);
			case METHOD_CALL_EXPR -> methodCall(node);
			case PATH_EXPR -> path(node);
			case FIELD_EXPR -> field(node);
			case LITERAL -> literal(node);
			case BIN_EXPR -> binary(node);
			case PREFIX_EXPR, REF_EXPR -> {
				prefixExpressions.add(leaf(node, CodeElementType.PREFIX_EXPRESSION));
				visitChildren(node);
			}
			case TRY_EXPR -> {
				postfixExpressions.add(leaf(node, CodeElementType.POSTFIX_EXPRESSION));
				visitChildren(node);
			}
			case CAST_EXPR -> {
				castExpressions.add(leaf(node, CodeElementType.CAST_EXPRESSION));
				visitChildren(node);
			}
			case PAREN_EXPR -> {
				parenthesizedExpressions.add(leaf(node, CodeElementType.PARENTHESIZED_EXPRESSION));
				visitChildren(node);
			}
			case INDEX_EXPR -> {
				arrayAccesses.add(leaf(node, CodeElementType.ARRAY_ACCESS));
				visitChildren(node);
			}
			case TUPLE_EXPR -> {
				collectionLiterals.add(new CollectionLiteral(RustFlattener.flatten(node, fileContent), location(node, CodeElementType.EXPRESSION), container,
						node.children().stream().map(element -> RustFlattener.flatten(element, fileContent)).toList()));
				visitChildren(node);
			}
			case RECORD_EXPR -> record(node);
			default -> {
				if(isType(kind)) {
					types.add(typeText(node));
				}
				else if(isPattern(kind)) {
					pattern(node);
				}
				else {
					visitChildren(node);
				}
			}
		}
	}

	//an if given as an argument is the conditional expression of the other languages when its branches are only values, i.e., f(if c { a } else { b }) as f(c ? a : b),
	//while an if in statement position, or initializing a let, is a composite (see RustOperationBody.processValue)
	private TernaryOperatorExpression ternary(RustSyntaxNode node) {
		RustAst.IfExpr ifExpr = RustAst.cast(node, RustAst.IfExpr.class);
		if(ifExpr.condition() == null || ifExpr.elseBranch() == null) {
			return null;
		}
		AbstractExpression thenExpression = branchValue(ifExpr.thenBranch(), CodeElementType.TERNARY_OPERATOR_THEN_EXPRESSION);
		AbstractCodeFragment elseExpression = ifExpr.elseBranch() instanceof RustAst.BlockExpr elseBlock ?
				branchValue(elseBlock, CodeElementType.TERNARY_OPERATOR_ELSE_EXPRESSION) : ternary(ifExpr.elseBranch().syntax());
		if(thenExpression == null || elseExpression == null) {
			return null;
		}
		return new TernaryOperatorExpression(RustFlattener.flatten(node, fileContent), location(node, CodeElementType.TERNARY_OPERATOR), container,
				expression(sourceFolder, filePath, ifExpr.condition().syntax(), CodeElementType.TERNARY_OPERATOR_CONDITION, container, activeVariableDeclarations, fileContent, items),
				thenExpression, elseExpression);
	}

	//the value of a branch without statements, i.e., a of { a }
	private AbstractExpression branchValue(RustAst.BlockExpr block, CodeElementType codeElementType) {
		RustAst.Expr value = block != null && block.statements().isEmpty() ? RustOperationBody.expressionTail(block, fileContent) : null;
		return value != null ? expression(sourceFolder, filePath, value.syntax(), codeElementType, container, activeVariableDeclarations, fileContent, items) : null;
	}

	private void visitChildren(RustSyntaxNode node) {
		for(RustSyntaxNode child : node.children()) {
			visit(child);
		}
	}

	static boolean isType(SyntaxKind kind) {
		return kind.name().endsWith("_TYPE") && kind != SyntaxKind.RETURN_TYPE_SYNTAX;
	}

	static boolean isPattern(SyntaxKind kind) {
		return kind.name().endsWith("_PAT");
	}

	//a pattern declares variables, and holds literals and the paths of constants and variants, i.e., Some(1) and Kind::A(n); the variables it declares
	//are names of its statement, as Java's declared names are, i.e., doubled of let doubled = x * 2, so that a renamed declaration is a variable replacement
	private void pattern(RustSyntaxNode node) {
		if(RustOperationBody.isBinding(node, fileContent)) {
			declaredNames.add(RustOperationBody.bindingName(node, fileContent));
			for(RustSyntaxNode child : node.children()) {
				if(child.kind() == SyntaxKind.NAME) {
					variables.add(leaf(child, CodeElementType.SIMPLE_NAME));
				}
			}
		}
		if(node.kind() == SyntaxKind.LITERAL_PAT || node.kind() == SyntaxKind.RANGE_PAT) {
			visitChildren(node);
			return;
		}
		for(RustSyntaxNode child : node.children()) {
			if(!child.isToken() && (isPattern(child.kind()) || child.kind() == SyntaxKind.LITERAL || child.kind() == SyntaxKind.RECORD_PAT_FIELD_LIST || child.kind() == SyntaxKind.RECORD_PAT_FIELD)) {
				visit(child);
			}
		}
	}

	//a const or static declared in a body, with its name as a variable, as for the binding of a let
	private void constant(RustSyntaxNode node) {
		for(RustSyntaxNode child : node.children()) {
			if(child.kind() == SyntaxKind.NAME) {
				variables.add(leaf(child, CodeElementType.SIMPLE_NAME));
			}
		}
		visitChildren(node);
	}

	private void closure(RustSyntaxNode node) {
		LambdaExpressionObject lambda = new LambdaExpressionObject(sourceFolder, filePath, node, container, activeVariableDeclarations, fileContent, items);
		lambdas.add(lambda);
		for(VariableDeclaration parameter : lambda.getParameters()) {
			declaredNames.add(parameter.getVariableName());
		}
		RustAst.ClosureExpr closure = RustAst.cast(node, RustAst.ClosureExpr.class);
		if(closure.body() != null) {
			visit(closure.body().syntax());
		}
	}

	//an async or gen block, which is a lambda without parameters, since its body runs only when the future or iterator it makes is polled, i.e., spawn(async move { … }),
	//as a closure || { … } runs when it is called
	static boolean isLambdaBlock(RustSyntaxNode node) {
		if(node.kind() != SyntaxKind.BLOCK_EXPR) {
			return false;
		}
		RustAst.BlockExpr block = RustAst.cast(node, RustAst.BlockExpr.class);
		return block.asyncToken() != null || block.genToken() != null;
	}

	private void lambdaBlock(RustSyntaxNode node) {
		lambdas.add(new LambdaExpressionObject(sourceFolder, filePath, node, container, activeVariableDeclarations, fileContent, items));
		visitChildren(node);
	}

	//a macro call, named with its !, i.e., assert_eq! and vec!, whose arguments are expressions when its token tree parses as a list of them
	private void macroCall(RustSyntaxNode node) {
		RustAst.MacroCall macroCall = RustAst.cast(node, RustAst.MacroCall.class);
		if(macroCall.path() == null) {
			return;
		}
		RustAst.Path path = macroCall.path();
		String name = (path.segment() != null ? RustFlattener.flatten(path.segment().syntax(), fileContent) : "") + "!";
		String expression = path.qualifier() != null ? RustFlattener.flatten(path.qualifier().syntax(), fileContent) : null;
		RustMacroArguments macroArguments = RustMacroArguments.of(node, fileContent);
		List<RustSyntaxNode> argumentNodes = new ArrayList<>();
		if(macroArguments != null) {
			argumentNodes.addAll(macroArguments.arguments());
			if(macroArguments.repeat() != null) {
				argumentNodes.add(macroArguments.repeat());
			}
			//the condition of the guard is an argument, as n > 1 of matches!(x, Some(n) if n > 1)
			RustAst.MatchGuard guard = RustAst.cast(macroArguments.guard(), RustAst.MatchGuard.class);
			if(guard != null && guard.condition() != null) {
				argumentNodes.add(guard.condition().syntax());
			}
		}
		OperationInvocation invocation = new OperationInvocation(RustFlattener.flatten(node, fileContent), location(node, CodeElementType.METHOD_INVOCATION), container,
				name, expression, RustFlattener.flatten(argumentNodes, fileContent), List.of(), List.of());
		methodInvocations.add(invocation);
		for(RustSyntaxNode argument : argumentNodes) {
			//a block given to a macro is a lambda without parameters, as the block of Kotlin's withLock(lock) { … }, since the macro decides when and how often it runs
			if(RustMacroArguments.isBlock(argument)) {
				lambdaBlock(argument);
			}
			else {
				visit(argument);
			}
		}
	}

	//f(x), T::f(x) and Self::f(x) as calls with the receiver T or Self, i.e., static calls, and the calls of tuple structs and variants, i.e., Meters(1.0) and Some(x), as creations
	private void call(RustSyntaxNode node) {
		RustAst.CallExpr call = RustAst.cast(node, RustAst.CallExpr.class);
		List<RustSyntaxNode> argumentNodes = new ArrayList<>();
		if(call.argList() != null) {
			for(RustAst.Expr argument : call.argList().args()) {
				argumentNodes.add(argument.syntax());
			}
		}
		List<String> argumentTexts = RustFlattener.flatten(argumentNodes, fileContent);
		String text = RustFlattener.flatten(node, fileContent);
		if(call.expr() instanceof RustAst.PathExpr pathExpr && pathExpr.path() != null && pathExpr.path().segment() != null && pathExpr.path().segment().nameRef() != null) {
			RustAst.Path path = pathExpr.path();
			String name = RustFlattener.flatten(path.segment().nameRef().syntax(), fileContent);
			String qualifier = path.qualifier() != null ? RustFlattener.flatten(path.qualifier().syntax(), fileContent) : null;
			List<UMLType> typeArguments = new ArrayList<>();
			if(path.segment().genericArgList() != null) {
				for(RustAst.GenericArg argument : path.segment().genericArgList().genericArgs()) {
					if(argument instanceof RustAst.TypeArg typeArg && typeArg.ty() != null) {
						typeArguments.add(UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeArg.ty()));
					}
				}
			}
			if(qualifier != null && startsUpperCase(lastSegment(qualifier))) {
				types.add(qualifier);
			}
			if(startsUpperCase(name) && !name.equals(name.toUpperCase())) {
				String typeName = (qualifier != null ? qualifier + "::" : "") + name;
				creations.add(new ObjectCreation(text, location(node, CodeElementType.CLASS_INSTANCE_CREATION), container,
						UMLType.extractTypeObject(sourceFolder, filePath, fileContent, path), argumentTexts));
				types.add(typeName);
			}
			else {
				methodInvocations.add(new OperationInvocation(text, location(node, CodeElementType.METHOD_INVOCATION), container, name, qualifier,
						argumentTexts, List.of(), typeArguments));
			}
		}
		else if(call.expr() != null) {
			methodInvocations.add(new OperationInvocation(text, location(node, CodeElementType.METHOD_INVOCATION), container,
					RustFlattener.flatten(call.expr().syntax(), fileContent), null, argumentTexts, List.of(), List.of()));
			visit(call.expr().syntax());
		}
		for(RustSyntaxNode argument : argumentNodes) {
			visit(argument);
		}
	}

	//a.f(x) with the receiver a; the receiver of a chain has the sub-expressions after the variable starting it, i.e., [iter()] for v.iter() in v.iter().map(f)
	private void methodCall(RustSyntaxNode node) {
		RustAst.MethodCallExpr call = RustAst.cast(node, RustAst.MethodCallExpr.class);
		if(call.nameRef() == null) {
			visitChildren(node);
			return;
		}
		List<RustSyntaxNode> argumentNodes = new ArrayList<>();
		if(call.argList() != null) {
			for(RustAst.Expr argument : call.argList().args()) {
				argumentNodes.add(argument.syntax());
			}
		}
		String receiverText = call.receiver() != null ? RustFlattener.flatten(call.receiver().syntax(), fileContent) : null;
		List<String> subExpressions = new ArrayList<>();
		for(RustAst.Expr receiver = call.receiver(); receiver != null; ) {
			RustAst.Expr next = receiver instanceof RustAst.MethodCallExpr methodCall ? methodCall.receiver() : receiver instanceof RustAst.FieldExpr fieldExpr ? fieldExpr.expr() : null;
			if(next == null) {
				break;
			}
			String whole = RustFlattener.flatten(receiver.syntax(), fileContent);
			String start = RustFlattener.flatten(next.syntax(), fileContent);
			if(whole.startsWith(start + ".")) {
				subExpressions.add(0, whole.substring(start.length() + 1));
			}
			receiver = next;
		}
		List<UMLType> typeArguments = new ArrayList<>();
		if(call.genericArgList() != null) {
			for(RustAst.GenericArg argument : call.genericArgList().genericArgs()) {
				if(argument instanceof RustAst.TypeArg typeArg && typeArg.ty() != null) {
					typeArguments.add(UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeArg.ty()));
				}
			}
		}
		methodInvocations.add(new OperationInvocation(RustFlattener.flatten(node, fileContent), location(node, CodeElementType.METHOD_INVOCATION), container,
				RustFlattener.flatten(call.nameRef().syntax(), fileContent), receiverText, RustFlattener.flatten(argumentNodes, fileContent), subExpressions, typeArguments));
		if(call.receiver() != null) {
			visit(call.receiver().syntax());
		}
		for(RustSyntaxNode argument : argumentNodes) {
			visit(argument);
		}
	}

	//a name, i.e., x, or a path, i.e., Color::Red and Self::MAX, whose type qualifier is a type; self is the this expression and None the null literal
	private void path(RustSyntaxNode node) {
		String text = RustFlattener.flatten(node, fileContent);
		if(text.equals("self")) {
			thisExpressions.add(leaf(node, CodeElementType.THIS_EXPRESSION));
		}
		else if(text.equals("None")) {
			nullLiterals.add(leaf(node, CodeElementType.NULL_LITERAL));
		}
		else if(text.contains("::")) {
			String qualifier = text.substring(0, text.lastIndexOf("::"));
			if(startsUpperCase(lastSegment(qualifier))) {
				types.add(qualifier);
			}
			variables.add(leaf(node, CodeElementType.QUALIFIED_NAME));
		}
		else if(!text.equals("Self")) {
			variables.add(leaf(node, CodeElementType.SIMPLE_NAME));
		}
		if(functionPassedAsArgument(node, text)) {
			RustAst.Path path = RustAst.cast(node, RustAst.PathExpr.class).path();
			methodInvocations.add(new MethodReference(text, location(node, CodeElementType.METHOD_REFERENCE), container, lastSegment(text),
					path.qualifier() != null ? RustFlattener.flatten(path.qualifier().syntax(), fileContent) : null));
		}
	}

	//a function passed by its name or path to a call, i.e., is_unmatched_paren in error.is_some_and(is_unmatched_paren), which is not a variable in scope;
	//the names of constants, statics, types and variants start with an upper case letter
	private boolean functionPassedAsArgument(RustSyntaxNode node, String text) {
		return node.parent() != null && node.parent().kind() == SyntaxKind.ARG_LIST && !text.equals("self") && !text.startsWith("<") &&
				!startsUpperCase(lastSegment(text)) && !activeVariableDeclarations.containsKey(text) && !declaredNames.contains(text);
	}

	//a field of a chain of names, i.e., self.items and a.b.c, is one variable, as a Java field access or qualified name; a field of a call is visited through the call
	private void field(RustSyntaxNode node) {
		RustAst.FieldExpr field = RustAst.cast(node, RustAst.FieldExpr.class);
		if(isNameChain(field)) {
			variables.add(leaf(node, CodeElementType.FIELD_ACCESS));
			RustAst.Expr base = field;
			while(base instanceof RustAst.FieldExpr fieldExpr) {
				base = fieldExpr.expr();
			}
			if(base instanceof RustAst.PathExpr && RustFlattener.flatten(base.syntax(), fileContent).equals("self")) {
				thisExpressions.add(leaf(base.syntax(), CodeElementType.THIS_EXPRESSION));
			}
		}
		else {
			visitChildren(node);
		}
	}

	private static boolean isNameChain(RustAst.Expr expr) {
		if(expr instanceof RustAst.FieldExpr field) {
			return isNameChain(field.expr());
		}
		return expr instanceof RustAst.PathExpr;
	}

	private void literal(RustSyntaxNode node) {
		RustAst.Literal literal = RustAst.cast(node, RustAst.Literal.class);
		RustSyntaxNode token = literal.token();
		if(token == null) {
			return;
		}
		switch(token.kind()) {
			case STRING, BYTE_STRING, C_STRING -> stringLiterals.add(leaf(node, CodeElementType.STRING_LITERAL));
			case CHAR, BYTE -> charLiterals.add(leaf(node, CodeElementType.CHAR_LITERAL));
			case INT_NUMBER, FLOAT_NUMBER -> numberLiterals.add(leaf(node, CodeElementType.NUMBER_LITERAL));
			case TRUE_KW, FALSE_KW -> booleanLiterals.add(leaf(node, CodeElementType.BOOLEAN_LITERAL));
			default -> {}
		}
	}

	private void binary(RustSyntaxNode node) {
		RustAst.BinExpr binary = RustAst.cast(node, RustAst.BinExpr.class);
		RustSyntaxNode operator = binary.opToken();
		if(operator != null && ASSIGNMENT_OPERATORS.contains(operator.kind())) {
			assignments.add(leaf(node, CodeElementType.ASSIGNMENT));
		}
		else {
			infixExpressions.add(leaf(node, CodeElementType.INFIX_EXPRESSION));
			if(operator != null) {
				infixOperators.add(fileContent.substring(operator.start(), operator.end()));
			}
		}
		visitChildren(node);
	}

	//a struct expression, i.e., Point { x, y: 0 }, a creation of its type with the fields as arguments; a shorthand field x uses the variable x
	private void record(RustSyntaxNode node) {
		RustAst.RecordExpr record = RustAst.cast(node, RustAst.RecordExpr.class);
		List<String> fields = new ArrayList<>();
		if(record.recordExprFieldList() != null) {
			for(RustAst.RecordExprField field : record.recordExprFieldList().fields()) {
				fields.add(RustFlattener.flatten(field.syntax(), fileContent));
				if(field.expr() != null) {
					visit(field.expr().syntax());
				}
				else if(field.nameRef() != null) {
					variables.add(leaf(field.nameRef().syntax(), CodeElementType.SIMPLE_NAME));
				}
			}
			if(record.recordExprFieldList().spread() != null) {
				visit(record.recordExprFieldList().spread().syntax());
			}
		}
		String typeName = record.path() != null ? RustFlattener.flatten(record.path().syntax(), fileContent) : "";
		creations.add(new ObjectCreation(RustFlattener.flatten(node, fileContent), location(node, CodeElementType.CLASS_INSTANCE_CREATION), container,
				record.path() != null ? UMLType.extractTypeObject(sourceFolder, filePath, fileContent, record.path()) : UMLType.syntheticType("", Constants.RUST), fields));
		if(!typeName.isEmpty()) {
			types.add(typeName);
		}
	}

	private String typeText(RustSyntaxNode node) {
		return RustFlattener.flatten(node, fileContent).replace("::", ".");
	}

	private static String lastSegment(String path) {
		int index = path.lastIndexOf("::");
		String last = index >= 0 ? path.substring(index + 2) : path;
		int generic = last.indexOf('<');
		return generic >= 0 ? last.substring(0, generic) : last;
	}

	private static boolean startsUpperCase(String name) {
		return !name.isEmpty() && Character.isUpperCase(name.charAt(0));
	}

	private LeafExpression leaf(RustSyntaxNode node, CodeElementType codeElementType) {
		return new LeafExpression(RustFlattener.flatten(node, fileContent), location(node, codeElementType), container);
	}

	private LocationInfo location(RustSyntaxNode node, CodeElementType codeElementType) {
		return new LocationInfo(sourceFolder, filePath, node, codeElementType, fileContent);
	}

	@Override public List<LeafExpression> getVariables() { return variables; }
	@Override public List<String> getTypes() { return types; }
	@Override public List<VariableDeclaration> getVariableDeclarations() { return variableDeclarations; }
	@Override public List<AbstractCall> getMethodInvocations() { return methodInvocations; }
	@Override public List<AnonymousClassDeclarationObject> getAnonymousClassDeclarations() { return anonymousClassDeclarations; }
	@Override public List<LeafExpression> getTextBlocks() { return textBlocks; }
	@Override public List<LeafExpression> getStringLiterals() { return stringLiterals; }
	@Override public List<LeafExpression> getCharLiterals() { return charLiterals; }
	@Override public List<LeafExpression> getNumberLiterals() { return numberLiterals; }
	@Override public List<LeafExpression> getNullLiterals() { return nullLiterals; }
	@Override public List<LeafExpression> getBooleanLiterals() { return booleanLiterals; }
	@Override public List<LeafExpression> getTypeLiterals() { return typeLiterals; }
	@Override public List<AbstractCall> getCreations() { return creations; }
	@Override public List<LeafExpression> getInfixExpressions() { return infixExpressions; }
	@Override public List<LeafExpression> getAssignments() { return assignments; }
	@Override public List<String> getInfixOperators() { return infixOperators; }
	@Override public List<LeafExpression> getArrayAccesses() { return arrayAccesses; }
	@Override public List<LeafExpression> getPrefixExpressions() { return prefixExpressions; }
	@Override public List<LeafExpression> getPostfixExpressions() { return postfixExpressions; }
	@Override public List<LeafExpression> getThisExpressions() { return thisExpressions; }
	@Override public List<LeafExpression> getArguments() { return arguments; }
	@Override public List<LeafExpression> getParenthesizedExpressions() { return parenthesizedExpressions; }
	@Override public List<LeafExpression> getCastExpressions() { return castExpressions; }
	@Override public List<LeafExpression> getInstanceofExpressions() { return instanceofExpressions; }
	@Override public List<LeafExpression> getPatternInstanceofExpressions() { return patternInstanceofExpressions; }
	@Override public List<CollectionLiteral> getCollectionLiterals() { return collectionLiterals; }
	@Override public List<TernaryOperatorExpression> getTernaryOperatorExpressions() { return ternaryOperatorExpressions; }
	@Override public List<LambdaExpressionObject> getLambdas() { return lambdas; }
	@Override public List<ComprehensionExpression> getComprehensions() { return comprehensions; }
}
