package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.ast.RustAst;
import gr.uom.java.xmi.InferredType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.ModuleContainer;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;

//the body of a Rust function or closure (step 3 of the Rust model spike): blocks are BLOCK composites; let is a variable declaration statement declaring
//the bindings of its pattern, whose scope ends at the next let of the same name in the same block (D6); if, if let and let chains are if statements whose
//pattern bindings are declared for the then branch; match is a when statement with an entry per arm; while, while let and loop are while statements and for
//is an enhanced for; a label is a labeled statement; the tail expression of a function or closure body is the default expression of the function or the expression
//of the closure, which it has with its body, and the tail expression of another block is an expression statement (D5); an if, match, loop or block initializing a let or returned is a composite placed
//before its statement, as for Kotlin
public class RustOperationBody extends OperationBody {
	private final String sourceFolder;
	private final String filePath;
	private final String fileContent;
	private final RustItems items;
	private final CodeElementType tailExpressionType;
	private AbstractExpression tailExpression;

	public RustOperationBody(String sourceFolder, String filePath, RustSyntaxNode block, VariableDeclarationContainer container,
			Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, RustItems items) {
		this(sourceFolder, filePath, block, container, activeVariableDeclarations, fileContent, items, null);
	}

	//the macro calls outside the functions of a module, as its statements
	public RustOperationBody(String sourceFolder, String filePath, List<RustSyntaxNode> macroCalls, ModuleContainer module, LocationInfo locationInfo, String fileContent) {
		this.tailExpressionType = null;
		this.sourceFolder = sourceFolder;
		this.items = null;
		this.filePath = filePath;
		this.fileContent = fileContent;
		this.container = module;
		this.comments = module.getComments();
		this.compositeStatement = new CompositeStatementObject(locationInfo, 0, fileContent);
		this.compositeStatement.setOwner(module);
		this.bodyHashCode = RustFlattener.flatten(macroCalls, fileContent).hashCode();
		this.activeVariableDeclarations = new HashMap<>();
		for(RustSyntaxNode macroCall : macroCalls) {
			processStatement(compositeStatement, macroCall);
		}
		this.activeVariableDeclarations = null;
	}

	//with a tailExpressionType, the tail expression of the block is not a statement of the body, but its tail expression of this type, i.e., doubled of
	//fn double(x: u32) -> u32 { let doubled = x * 2; doubled }, the function's default expression, or s of |y: u32| { let s = y + 1; s }, the closure's expression
	public RustOperationBody(String sourceFolder, String filePath, RustSyntaxNode block, VariableDeclarationContainer container,
			Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, RustItems items, CodeElementType tailExpressionType) {
		this.tailExpressionType = tailExpressionType;
		this.sourceFolder = sourceFolder;
		this.items = items;
		this.filePath = filePath;
		this.fileContent = fileContent;
		this.container = container;
		this.comments = container.getComments();
		this.compositeStatement = new CompositeStatementObject(location(block, CodeElementType.BLOCK), 0, fileContent);
		this.compositeStatement.setOwner(container);
		this.bodyHashCode = RustFlattener.flatten(block, fileContent).hashCode();
		this.activeVariableDeclarations = new HashMap<>(activeVariableDeclarations);
		addAllInActiveVariableDeclarations(container.getParameterDeclarationList());
		RustAst.BlockExpr blockExpr = block.kind() == SyntaxKind.BLOCK_EXPR ? RustAst.cast(block, RustAst.BlockExpr.class) : null;
		if(blockExpr != null && blockExpr.label() == null) {
			processBlockStatements(compositeStatement, block);
		}
		else {
			//the body of a closure without braces is the only statement of its body, i.e., |x| match x { … }, as for |x| { match x { … } }
			processStatement(compositeStatement, block);
		}
		for(AbstractCall invocation : getAllOperationInvocations()) {
			if(invocation.isAssertion()) {
				containsAssertion = true;
				break;
			}
		}
		this.activeVariableDeclarations = null;
	}

	//the tail expression of the block, when it is not one of its statements
	public AbstractExpression getTailExpression() {
		return tailExpression;
	}

	//the tail expression of a block that is only a tail expression and can be the expression of its function or closure, i.e., not the tail of an unsafe,
	//const or try block, which the closure || unsafe { read(p) } returns as a whole
	public static RustAst.Expr expressionTail(RustAst.BlockExpr block, String fileContent) {
		if(block.unsafeToken() != null || block.asyncToken() != null || block.constToken() != null || block.genToken() != null || block.tryBlockModifier() != null) {
			return null;
		}
		return tail(block, fileContent);
	}

	//the tail expression of a block that can be an expression, i.e., not the if, match, block or loop composite of a block; a return, break or continue
	//is its statement, and an assignment of an if, match, block or loop is the statement placed after its composite, i.e., if done { return x } or
	//match y { A => { n = if c { 1 } else { 2 } } … }; the tails of labeled, unsafe, async, const, gen and try blocks are tail expressions, i.e., v of
	//'found: { if x { break 'found 0; } v } or p of unsafe { let p = ptr.add(1); p }; an async or gen block is a lambda, and can be a tail expression
	static RustAst.Expr tail(RustAst.BlockExpr block, String fileContent) {
		return block.tailExpr() != null && isExpression(block.tailExpr().syntax(), fileContent) ? block.tailExpr() : null;
	}

	//the last expression of a block, or the body of a closure without braces, is an expression, and not a statement or a composite, i.e., x + 1 of |x| x + 1, but
	//not match x { … } of |x| match x { … }
	static boolean isExpression(RustSyntaxNode value, String fileContent) {
		return switch(value.kind()) {
			case RETURN_EXPR, BREAK_EXPR, CONTINUE_EXPR -> false;
			case BIN_EXPR -> !assignedComposite(RustAst.cast(value, RustAst.BinExpr.class), fileContent);
			default -> !isComposite(value, fileContent);
		};
	}

	private static boolean assignedComposite(RustAst.BinExpr binary, String fileContent) {
		return binary.opToken() != null && binary.opToken().kind() == SyntaxKind.EQ && binary.rhs() != null && isComposite(binary.rhs().syntax(), fileContent);
	}

	//an if, match, block, loop or macro call with arms, also when followed by ?, which processValue makes a composite, while an async or gen block is a lambda
	private static boolean isComposite(RustSyntaxNode value, String fileContent) {
		return switch(value.kind()) {
			case TRY_EXPR -> {
				RustAst.Expr tried = RustAst.cast(value, RustAst.TryExpr.class).expr();
				yield tried != null && isComposite(tried.syntax(), fileContent);
			}
			case IF_EXPR, MATCH_EXPR, BLOCK_EXPR, LOOP_EXPR, WHILE_EXPR, FOR_EXPR -> !RustVisitor.isLambdaBlock(value);
			case MACRO_EXPR, MACRO_CALL -> !RustMacroArm.of(value, fileContent).isEmpty();
			default -> false;
		};
	}

	//the statements of a block and its tail expression; the bindings of a let are active until the end of the block, while a later let of the same name ends them
	private void processBlockStatements(CompositeStatementObject parent, RustSyntaxNode block) {
		RustAst.BlockExpr blockExpr = RustAst.cast(block, RustAst.BlockExpr.class);
		if(blockExpr == null) {
			return;
		}
		List<RustSyntaxNode> statements = new ArrayList<>();
		for(RustAst.Stmt statement : blockExpr.statements()) {
			statements.add(statement.syntax());
		}
		//the tail expression of the body of a function or closure is its default expression or expression, while the tail expression of an inner block is the tail
		//expression of its block composite, i.e., doubled of if ok { let doubled = x * 2; doubled } else { 0 }
		boolean bodyBlock = parent == compositeStatement;
		RustAst.Expr expressionTail = (bodyBlock && tailExpressionType != null) || (!bodyBlock && isBlock(parent)) ?
				tail(blockExpr, fileContent) : null;
		if(blockExpr.tailExpr() != null && expressionTail == null) {
			statements.add(blockExpr.tailExpr().syntax());
		}
		//the items of the block are declared before its statements run, i.e., an impl of a struct declared after it in the block
		List<RustSyntaxNode> blockItems = new ArrayList<>();
		for(RustSyntaxNode statement : statements) {
			if(RustVisitor.ITEMS.contains(statement.kind())) {
				blockItems.add(statement);
			}
		}
		if(!blockItems.isEmpty() && items != null) {
			items.process(blockItems, container);
		}
		int blockEnd = block.end();
		Map<String, List<VariableDeclaration>> declaredInBlock = new HashMap<>();
		for(int i = 0; i < statements.size(); i++) {
			RustSyntaxNode statement = statements.get(i);
			if(statement.kind() == SyntaxKind.LET_STMT) {
				List<VariableDeclaration> declarations = processLet(parent, statement, statements, i, blockEnd);
				for(VariableDeclaration declaration : declarations) {
					List<VariableDeclaration> shadowed = declaredInBlock.remove(declaration.getVariableName());
					if(shadowed != null) {
						removeAllFromActiveVariableDeclarations(shadowed);
					}
				}
				for(VariableDeclaration declaration : declarations) {
					declaredInBlock.computeIfAbsent(declaration.getVariableName(), k -> new ArrayList<>()).add(declaration);
				}
			}
			else if(statement.kind() == SyntaxKind.CONST || statement.kind() == SyntaxKind.STATIC) {
				VariableDeclaration declaration = processConstant(parent, statement, blockEnd);
				if(declaration != null) {
					declaredInBlock.computeIfAbsent(declaration.getVariableName(), k -> new ArrayList<>()).add(declaration);
				}
			}
			else {
				processStatement(parent, statement);
			}
		}
		//the tail expression is in the scope of the declarations of the block
		if(expressionTail != null) {
			processArgumentBlocks(parent, expressionTail.syntax());
			AbstractExpression tail = RustVisitor.expression(sourceFolder, filePath, expressionTail.syntax(), bodyBlock ? tailExpressionType : CodeElementType.BLOCK_TAIL_EXPRESSION,
					container, activeVariableDeclarations, fileContent, items);
			if(bodyBlock) {
				tailExpression = tail;
			}
			else {
				parent.setTailExpression(tail);
			}
			addStatementInVariableScopes(tail);
		}
		for(List<VariableDeclaration> declarations : declaredInBlock.values()) {
			removeAllFromActiveVariableDeclarations(declarations);
		}
	}

	//let p: T = e else { … }; with the composite of an initializer if, match, loop or block placed before it, and the else block after it
	private List<VariableDeclaration> processLet(CompositeStatementObject parent, RustSyntaxNode statement, List<RustSyntaxNode> statements, int index, int blockEnd) {
		assignComments(parent);
		RustAst.LetStmt let = RustAst.cast(statement, RustAst.LetStmt.class);
		if(let.initializer() != null) {
			processValue(parent, let.initializer().syntax());
			processArgumentBlocks(parent, let.initializer().syntax());
		}
		StatementObject child = leaf(parent, statement, CodeElementType.VARIABLE_DECLARATION_STATEMENT);
		List<VariableDeclaration> declarations = new ArrayList<>();
		if(let.pat() != null) {
			List<RustSyntaxNode> bindings = bindings(let.pat().syntax(), fileContent);
			boolean single = bindings.size() == 1 && bindings.get(0) == let.pat().syntax();
			for(RustSyntaxNode binding : bindings) {
				String name = bindingName(binding, fileContent);
				int scopeEnd = scopeEnd(name, statements, index, blockEnd);
				UMLType type = single && let.ty() != null ? UMLType.extractTypeObject(sourceFolder, filePath, fileContent, let.ty()) : new InferredType();
				//the location of a single variable is the entire let, as for a Kotlin property, since x = 1 of let x = 1; has no node in the tree
				LocationInfo locationInfo = single ? child.getLocationInfo() : location(binding, CodeElementType.VARIABLE_DECLARATION_STATEMENT);
				VariableDeclaration declaration = declaration(binding, name, type, locationInfo, scopeEnd);
				if(single && let.initializer() != null) {
					declaration.setInitializer(RustVisitor.expression(sourceFolder, filePath, let.initializer().syntax(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER,
							container, activeVariableDeclarations, fileContent, items));
				}
				child.addVariableDeclaration(declaration);
				declarations.add(declaration);
			}
		}
		addStatementInVariableScopes(child);
		addAllInActiveVariableDeclarations(declarations);
		if(let.letElse() != null && let.letElse().blockExpr() != null) {
			processStatement(parent, let.letElse().blockExpr().syntax());
		}
		return declarations;
	}

	//const MAX: usize = 10; or static mut COUNT: u32 = 0; in a body, a local variable, final unless static mut; const _: () = …; declares none
	private VariableDeclaration processConstant(CompositeStatementObject parent, RustSyntaxNode statement, int blockEnd) {
		assignComments(parent);
		RustAst.Const constant = RustAst.cast(statement, RustAst.Const.class);
		RustAst.Static staticItem = RustAst.cast(statement, RustAst.Static.class);
		RustAst.Name name = constant != null ? constant.name() : staticItem.name();
		RustAst.Type type = constant != null ? constant.ty() : staticItem.ty();
		RustAst.Expr initializer = constant != null ? constant.body() : staticItem.body();
		if(initializer != null) {
			processValue(parent, initializer.syntax());
			processArgumentBlocks(parent, initializer.syntax());
		}
		StatementObject child = leaf(parent, statement, CodeElementType.VARIABLE_DECLARATION_STATEMENT);
		VariableDeclaration declaration = null;
		if(name != null) {
			declaration = new VariableDeclaration(filePath, fileContent.substring(name.syntax().start(), name.syntax().end()),
					type != null ? UMLType.extractTypeObject(sourceFolder, filePath, fileContent, type) : new InferredType(),
					child.getLocationInfo(), name.syntax().start(), blockEnd, constant != null || staticItem.mutToken() == null, new ArrayList<>(), new ArrayList<>());
			if(initializer != null) {
				declaration.setInitializer(RustVisitor.expression(sourceFolder, filePath, initializer.syntax(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER,
						container, activeVariableDeclarations, fileContent, items));
			}
			child.addVariableDeclaration(declaration);
		}
		addStatementInVariableScopes(child);
		if(declaration != null) {
			addAllInActiveVariableDeclarations(List.of(declaration));
		}
		return declaration;
	}

	//the scope of a binding of the let at the index ends with the next let of the same name in the block, which is in its scope, i.e., let x = x + 1
	private int scopeEnd(String name, List<RustSyntaxNode> statements, int index, int blockEnd) {
		for(int i = index + 1; i < statements.size(); i++) {
			RustSyntaxNode statement = statements.get(i);
			if(statement.kind() == SyntaxKind.LET_STMT) {
				RustAst.LetStmt let = RustAst.cast(statement, RustAst.LetStmt.class);
				if(let.pat() != null) {
					for(RustSyntaxNode binding : bindings(let.pat().syntax(), fileContent)) {
						if(bindingName(binding, fileContent).equals(name)) {
							return statement.end();
						}
					}
				}
			}
		}
		return blockEnd;
	}

	private void processStatement(CompositeStatementObject parent, RustSyntaxNode statement) {
		assignComments(parent);
		if(RustVisitor.ITEMS.contains(statement.kind())) {
			//the items declared in a body, i.e., a nested fn or struct, are not statements, but nested operations and classes (RustItems)
			return;
		}
		RustSyntaxNode expression = statement;
		if(statement.kind() == SyntaxKind.EXPR_STMT) {
			RustAst.ExprStmt exprStmt = RustAst.cast(statement, RustAst.ExprStmt.class);
			if(exprStmt.expr() == null) {
				return;
			}
			expression = exprStmt.expr().syntax();
		}
		//an async or gen block is a lambda of its statement, i.e., async { work().await };
		if(RustVisitor.isLambdaBlock(expression)) {
			addStatementInVariableScopes(leaf(parent, statement, CodeElementType.EXPRESSION_STATEMENT));
			return;
		}
		processArgumentBlocks(parent, expression);
		switch(expression.kind()) {
			case BLOCK_EXPR, IF_EXPR, MATCH_EXPR, WHILE_EXPR, LOOP_EXPR, FOR_EXPR -> processValue(parent, expression);
			case RETURN_EXPR -> {
				RustAst.ReturnExpr returnExpr = RustAst.cast(expression, RustAst.ReturnExpr.class);
				if(returnExpr.expr() != null) {
					processValue(parent, returnExpr.expr().syntax());
				}
				addStatementInVariableScopes(leaf(parent, statement, CodeElementType.RETURN_STATEMENT));
			}
			case BREAK_EXPR -> {
				RustAst.BreakExpr breakExpr = RustAst.cast(expression, RustAst.BreakExpr.class);
				if(breakExpr.expr() != null) {
					processValue(parent, breakExpr.expr().syntax());
				}
				addStatementInVariableScopes(leaf(parent, statement, CodeElementType.BREAK_STATEMENT));
			}
			case CONTINUE_EXPR -> addStatementInVariableScopes(leaf(parent, statement, CodeElementType.CONTINUE_STATEMENT));
			case BIN_EXPR -> {
				//an assignment of an if or match, i.e., x = match y { … };
				RustAst.BinExpr binary = RustAst.cast(expression, RustAst.BinExpr.class);
				if(binary.opToken() != null && binary.opToken().kind() == SyntaxKind.EQ && binary.rhs() != null) {
					processValue(parent, binary.rhs().syntax());
				}
				addStatementInVariableScopes(leaf(parent, statement, CodeElementType.EXPRESSION_STATEMENT));
			}
			default -> {
				if(isComposite(expression, fileContent)) {
					processValue(parent, expression);
				}
				else {
					addStatementInVariableScopes(leaf(parent, statement, CodeElementType.EXPRESSION_STATEMENT));
				}
			}
		}
	}

	//an if, match, loop or block in statement position, or whose value initializes a let, is returned or assigned, as a composite before the statement;
	//a labeled block or loop is in a labeled statement in both positions, i.e., let found = 'search: { … };, while an async or gen block is a lambda of the statement,
	//i.e., let task = async move { … };
	private void processValue(CompositeStatementObject parent, RustSyntaxNode value) {
		if(RustVisitor.isLambdaBlock(value)) {
			return;
		}
		switch(value.kind()) {
			case IF_EXPR -> processIf(parent, value);
			case MATCH_EXPR -> processMatch(parent, value);
			//let output = match call { … }?; has the same composite as let output = match call { … };
			case TRY_EXPR -> {
				RustAst.Expr tried = RustAst.cast(value, RustAst.TryExpr.class).expr();
				if(tried != null) {
					processValue(parent, tried.syntax());
				}
			}
			case MACRO_EXPR, MACRO_CALL -> processMacroArms(parent, value);
			case WHILE_EXPR, LOOP_EXPR, FOR_EXPR -> {
				RustSyntaxNode label = labelOf(value);
				processLoop(label != null ? labeled(parent, value, RustAst.cast(label, RustAst.Label.class)) : parent, value);
			}
			case BLOCK_EXPR -> {
				RustAst.BlockExpr block = RustAst.cast(value, RustAst.BlockExpr.class);
				processBlock(block.label() != null ? labeled(parent, value, block.label()) : parent, value);
			}
			default -> {}
		}
	}

	//the blocks with statements given as arguments of the calls of a statement, as composites before the statement, since they run before the call, i.e.,
	//{ let jobs = state.jobs.clone(); … } of handlers.register({ let jobs = state.jobs.clone(); Box::new(move |action| kill(jobs)) }).expect("…");
	//the statements of closures and composites have the blocks of their own arguments
	private void processArgumentBlocks(CompositeStatementObject parent, RustSyntaxNode node) {
		if(node.isToken() || node.kind() == SyntaxKind.CLOSURE_EXPR || isComposite(node, fileContent) || RustVisitor.isLambdaBlock(node)) {
			return;
		}
		for(RustSyntaxNode child : node.children()) {
			RustAst.BlockExpr block = node.kind() == SyntaxKind.ARG_LIST ? RustAst.cast(child, RustAst.BlockExpr.class) : null;
			if(block != null && !block.statements().isEmpty()) {
				processValue(parent, child);
			}
			else {
				processArgumentBlocks(parent, child);
			}
		}
	}

	//the composites of blocks, whose tail expressions are their own: a plain or labeled block, and the unsafe, const and try blocks, which are blocks of their own kind
	private static boolean isBlock(CompositeStatementObject composite) {
		CodeElementType type = composite.getLocationInfo().getCodeElementType();
		return type.isBlockWithBraces() || type.equals(CodeElementType.TRY_STATEMENT);
	}

	//a block, or an unsafe { … }, const { … } or try { … } block as a composite of its kind, whose statements are its children, as for C#'s unsafe { … } and Java's try { … }
	private void processBlock(CompositeStatementObject parent, RustSyntaxNode block) {
		RustAst.BlockExpr blockExpr = RustAst.cast(block, RustAst.BlockExpr.class);
		CompositeStatementObject child;
		if(blockExpr.tryBlockModifier() != null) {
			child = new TryStatementObject(sourceFolder, filePath, block, parent.getDepth() + 1, fileContent);
			parent.addStatement(child);
		}
		else {
			child = composite(parent, block, blockExpr.unsafeToken() != null ? CodeElementType.UNSAFE_STATEMENT :
				blockExpr.constToken() != null ? CodeElementType.CONST_STATEMENT : CodeElementType.BLOCK);
		}
		addStatementInVariableScopes(child);
		processBlockStatements(child, block);
	}

	private CompositeStatementObject labeled(CompositeStatementObject parent, RustSyntaxNode node, RustAst.Label label) {
		CompositeStatementObject child = composite(parent, node, CodeElementType.LABELED_STATEMENT);
		if(label.lifetime() != null) {
			child.setLabel(fileContent.substring(label.lifetime().syntax().start(), label.lifetime().syntax().end()));
		}
		addStatementInVariableScopes(child);
		return child;
	}

	private static RustSyntaxNode labelOf(RustSyntaxNode loop) {
		for(RustSyntaxNode child : loop.children()) {
			if(child.kind() == SyntaxKind.LABEL) {
				return child;
			}
		}
		return null;
	}

	//if c { … } else if let Some(x) = o { … } else { … }; the bindings of the let expressions in the condition are declared for the then branch
	private void processIf(CompositeStatementObject parent, RustSyntaxNode node) {
		RustAst.IfExpr ifExpr = RustAst.cast(node, RustAst.IfExpr.class);
		CompositeStatementObject child = composite(parent, node, CodeElementType.IF_STATEMENT);
		List<VariableDeclaration> declarations = new ArrayList<>();
		if(ifExpr.condition() != null) {
			child.addExpression(RustVisitor.expression(sourceFolder, filePath, ifExpr.condition().syntax(), CodeElementType.IF_STATEMENT_CONDITION,
					container, activeVariableDeclarations, fileContent, items));
			int scopeEnd = ifExpr.thenBranch() != null ? ifExpr.thenBranch().syntax().end() : node.end();
			for(RustSyntaxNode let : letExpressions(ifExpr.condition().syntax())) {
				declarations.addAll(patternDeclarations(let, scopeEnd));
			}
		}
		for(VariableDeclaration declaration : declarations) {
			child.addVariableDeclaration(declaration);
		}
		addStatementInVariableScopes(child);
		addAllInActiveVariableDeclarations(declarations);
		if(ifExpr.thenBranch() != null) {
			processBlock(child, ifExpr.thenBranch().syntax());
		}
		removeAllFromActiveVariableDeclarations(declarations);
		RustSyntaxNode elseBranch = ifExpr.elseBranch() != null ? ifExpr.elseBranch().syntax() : null;
		if(elseBranch != null) {
			if(elseBranch.kind() == SyntaxKind.IF_EXPR) {
				processIf(child, elseBranch);
			}
			else {
				processBlock(child, elseBranch);
			}
		}
	}

	//the bindings of the pattern of a let expression, i.e., x of let Some(x) = o
	private List<VariableDeclaration> patternDeclarations(RustSyntaxNode let, int scopeEnd) {
		RustAst.LetExpr letExpr = RustAst.cast(let, RustAst.LetExpr.class);
		List<VariableDeclaration> declarations = new ArrayList<>();
		if(letExpr.pat() != null) {
			declarations.addAll(declarations(letExpr.pat().syntax(), null, scopeEnd, CodeElementType.SINGLE_VARIABLE_DECLARATION));
		}
		return declarations;
	}

	//the let expressions of a condition, i.e., both of let Some(a) = x && let Some(b) = y, without those of nested closures or blocks
	private static List<RustSyntaxNode> letExpressions(RustSyntaxNode condition) {
		List<RustSyntaxNode> lets = new ArrayList<>();
		if(condition.kind() == SyntaxKind.LET_EXPR) {
			lets.add(condition);
		}
		else if(condition.kind() == SyntaxKind.BIN_EXPR || condition.kind() == SyntaxKind.PAREN_EXPR) {
			for(RustSyntaxNode child : condition.children()) {
				if(!child.isToken()) {
					lets.addAll(letExpressions(child));
				}
			}
		}
		return lets;
	}

	//match e { p if g => e, p => { … } } as a when statement with the subject e, and an entry per arm, whose conditions are the pattern and the guard
	private void processMatch(CompositeStatementObject parent, RustSyntaxNode node) {
		RustAst.MatchExpr matchExpr = RustAst.cast(node, RustAst.MatchExpr.class);
		CompositeStatementObject child = composite(parent, node, CodeElementType.WHEN_STATEMENT);
		if(matchExpr.expr() != null) {
			child.addExpression(RustVisitor.expression(sourceFolder, filePath, matchExpr.expr().syntax(), CodeElementType.WHEN_SUBJECT_EXPRESSION,
					container, activeVariableDeclarations, fileContent, items));
		}
		addStatementInVariableScopes(child);
		if(matchExpr.matchArmList() == null) {
			return;
		}
		for(RustAst.MatchArm arm : matchExpr.matchArmList().arms()) {
			RustSyntaxNode pattern = arm.pat() != null ? arm.pat().syntax() : null;
			processArm(child, location(arm.syntax(), CodeElementType.WHEN_ENTRY), pattern != null ? List.of(pattern) : List.of(), pattern,
					arm.guard() != null && arm.guard().condition() != null ? arm.guard().condition().syntax() : null, arm.expr() != null ? arm.expr().syntax() : null);
		}
	}

	//tokio::select! { Some(event) = queue.next() => { … } } as a when statement with the name of the macro as its subject, and an entry per arm, as for a match
	private void processMacroArms(CompositeStatementObject parent, RustSyntaxNode value) {
		List<RustMacroArm> arms = RustMacroArm.of(value, fileContent);
		if(arms.isEmpty()) {
			return;
		}
		CompositeStatementObject child = composite(parent, value, CodeElementType.WHEN_STATEMENT);
		RustAst.MacroCall macroCall = RustAst.cast(RustMacroArm.macroCall(value), RustAst.MacroCall.class);
		child.addExpression(RustVisitor.expression(sourceFolder, filePath, macroCall.path().syntax(), CodeElementType.WHEN_SUBJECT_EXPRESSION,
				container, activeVariableDeclarations, fileContent, items));
		addStatementInVariableScopes(child);
		for(RustMacroArm arm : arms) {
			processArm(child, location(arm.start(), CodeElementType.WHEN_ENTRY).withEndOffset(arm.body().end(), fileContent), arm.conditions(), arm.pattern(), null, arm.body());
		}
	}

	//an arm with its conditions, a guard and a body, which are in the scope of the bindings of the pattern
	private void processArm(CompositeStatementObject parent, LocationInfo locationInfo, List<RustSyntaxNode> conditions, RustSyntaxNode pattern, RustSyntaxNode guard, RustSyntaxNode body) {
		assignComments(parent);
		CompositeStatementObject entry = new CompositeStatementObject(locationInfo, parent.getDepth() + 1, fileContent);
		parent.addStatement(entry);
		for(RustSyntaxNode condition : conditions) {
			entry.addExpression(RustVisitor.expression(sourceFolder, filePath, condition, CodeElementType.WHEN_ENTRY_CONDITION,
					container, activeVariableDeclarations, fileContent, items));
		}
		List<VariableDeclaration> declarations = pattern != null ? declarations(pattern, null, locationInfo.getEndOffset(), CodeElementType.SINGLE_VARIABLE_DECLARATION) : List.of();
		for(VariableDeclaration declaration : declarations) {
			entry.addVariableDeclaration(declaration);
		}
		addAllInActiveVariableDeclarations(declarations);
		if(guard != null) {
			entry.addExpression(RustVisitor.expression(sourceFolder, filePath, guard, CodeElementType.WHEN_ENTRY_CONDITION,
					container, activeVariableDeclarations, fileContent, items));
		}
		if(body != null) {
			if(body.kind() == SyntaxKind.BLOCK_EXPR && !RustVisitor.isLambdaBlock(body)) {
				addStatementInVariableScopes(entry);
				processValue(entry, body);
			}
			else {
				//an arm whose value is a match, an if or a loop, i.e., A => if c { … } else { … }, has its composite, while its expression is the value of the arm
				processValue(entry, body);
				entry.addExpression(RustVisitor.expression(sourceFolder, filePath, body, CodeElementType.WHEN_ENTRY_EXPRESSION,
						container, activeVariableDeclarations, fileContent, items));
				addStatementInVariableScopes(entry);
			}
		}
		else {
			addStatementInVariableScopes(entry);
		}
		removeAllFromActiveVariableDeclarations(declarations);
	}

	//while c { … } and while let p = e { … } as while statements, loop { … } as a while statement without a condition, for p in e { … } as an enhanced for
	private void processLoop(CompositeStatementObject parent, RustSyntaxNode node) {
		List<VariableDeclaration> declarations = new ArrayList<>();
		CompositeStatementObject child;
		RustSyntaxNode body;
		if(node.kind() == SyntaxKind.FOR_EXPR) {
			RustAst.ForExpr forExpr = RustAst.cast(node, RustAst.ForExpr.class);
			child = composite(parent, node, CodeElementType.ENHANCED_FOR_STATEMENT);
			if(forExpr.pat() != null) {
				declarations.addAll(declarations(forExpr.pat().syntax(), null, node.end(), CodeElementType.SINGLE_VARIABLE_DECLARATION));
				child.addExpression(RustVisitor.expression(sourceFolder, filePath, forExpr.pat().syntax(), CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME,
						container, activeVariableDeclarations, fileContent, items));
			}
			if(forExpr.iterable() != null) {
				child.addExpression(RustVisitor.expression(sourceFolder, filePath, forExpr.iterable().syntax(), CodeElementType.ENHANCED_FOR_STATEMENT_EXPRESSION,
						container, activeVariableDeclarations, fileContent, items));
			}
			body = loopBody(node);
		}
		else if(node.kind() == SyntaxKind.WHILE_EXPR) {
			RustAst.WhileExpr whileExpr = RustAst.cast(node, RustAst.WhileExpr.class);
			child = composite(parent, node, CodeElementType.WHILE_STATEMENT);
			if(whileExpr.condition() != null) {
				child.addExpression(RustVisitor.expression(sourceFolder, filePath, whileExpr.condition().syntax(), CodeElementType.WHILE_STATEMENT_CONDITION,
						container, activeVariableDeclarations, fileContent, items));
				for(RustSyntaxNode let : letExpressions(whileExpr.condition().syntax())) {
					declarations.addAll(patternDeclarations(let, node.end()));
				}
			}
			body = loopBody(node);
		}
		else {
			child = composite(parent, node, CodeElementType.WHILE_STATEMENT);
			body = loopBody(node);
		}
		for(VariableDeclaration declaration : declarations) {
			child.addVariableDeclaration(declaration);
		}
		addStatementInVariableScopes(child);
		addAllInActiveVariableDeclarations(declarations);
		if(body != null) {
			processBlock(child, body);
		}
		removeAllFromActiveVariableDeclarations(declarations);
	}

	//the body of a loop is its last block, after the iterable or condition, which can be a block, i.e., while { i += 1; i < n } {}
	private static RustSyntaxNode loopBody(RustSyntaxNode loop) {
		RustSyntaxNode body = null;
		for(RustSyntaxNode child : loop.children()) {
			if(child.kind() == SyntaxKind.BLOCK_EXPR) {
				body = child;
			}
		}
		return body;
	}

	//the variables a pattern binds, i.e., a and b of (a, mut b), x of Some(x), x and y of Point { x, y: y }, with their scope ending at the offset
	private List<VariableDeclaration> declarations(RustSyntaxNode pattern, UMLType type, int scopeEnd, CodeElementType codeElementType) {
		return declarations(sourceFolder, filePath, pattern, type, scopeEnd, codeElementType, fileContent);
	}

	//the parameters of a closure |(a, b), c: u8|, where one that is a single binding is located with its type, i.e., c: u8, as the parameter of a function
	static List<VariableDeclaration> closureParameters(String sourceFolder, String filePath, RustAst.Param param, UMLType type, int scopeEnd, String fileContent) {
		RustSyntaxNode pattern = param.pat().syntax();
		List<RustSyntaxNode> bindings = bindings(pattern, fileContent);
		if(bindings.size() == 1 && bindings.get(0) == pattern) {
			return List.of(declaration(filePath, pattern, bindingName(pattern, fileContent), type != null ? type : new InferredType(),
					new LocationInfo(sourceFolder, filePath, param.syntax(), CodeElementType.LAMBDA_EXPRESSION_PARAMETER, fileContent), scopeEnd));
		}
		return declarations(sourceFolder, filePath, pattern, type, scopeEnd, CodeElementType.LAMBDA_EXPRESSION_PARAMETER, fileContent);
	}

	//the variables a pattern binds; the type is the type of a pattern that is a single binding
	static List<VariableDeclaration> declarations(String sourceFolder, String filePath, RustSyntaxNode pattern, UMLType type, int scopeEnd,
			CodeElementType codeElementType, String fileContent) {
		List<VariableDeclaration> declarations = new ArrayList<>();
		for(RustSyntaxNode binding : bindings(pattern, fileContent)) {
			UMLType bindingType = type != null && binding == pattern ? type : new InferredType();
			declarations.add(declaration(filePath, binding, bindingName(binding, fileContent), bindingType,
					new LocationInfo(sourceFolder, filePath, binding, codeElementType, fileContent), scopeEnd));
		}
		return declarations;
	}

	private VariableDeclaration declaration(RustSyntaxNode binding, String name, UMLType type, LocationInfo locationInfo, int scopeEnd) {
		return declaration(filePath, binding, name, type, locationInfo, scopeEnd);
	}

	private static VariableDeclaration declaration(String filePath, RustSyntaxNode binding, String name, UMLType type, LocationInfo locationInfo, int scopeEnd) {
		RustAst.IdentPat identPat = RustAst.cast(binding, RustAst.IdentPat.class);
		boolean mutable = identPat != null && identPat.mutToken() != null;
		return new VariableDeclaration(filePath, name, type, locationInfo, binding.start(), scopeEnd, !mutable, new ArrayList<>(), new ArrayList<>());
	}

	//the variables a pattern binds: its identifier patterns, without those starting with an upper case letter, which name constants and unit variants, i.e., None and MAX
	static List<RustSyntaxNode> bindings(RustSyntaxNode pattern, String fileContent) {
		List<RustSyntaxNode> bindings = new ArrayList<>();
		collectBindings(pattern, bindings, fileContent);
		return bindings;
	}

	private static void collectBindings(RustSyntaxNode node, List<RustSyntaxNode> bindings, String fileContent) {
		if(node.isToken() || node.kind() == SyntaxKind.PATH || node.kind() == SyntaxKind.LITERAL || node.kind() == SyntaxKind.ATTR ||
				node.kind() == SyntaxKind.MACRO_CALL || node.kind() == SyntaxKind.CONST_BLOCK_PAT) {
			return;
		}
		if(isBinding(node, fileContent)) {
			bindings.add(node);
		}
		for(RustSyntaxNode child : node.children()) {
			collectBindings(child, bindings, fileContent);
		}
	}

	static boolean isBinding(RustSyntaxNode node, String fileContent) {
		if(node.kind() != SyntaxKind.IDENT_PAT) {
			return false;
		}
		RustAst.IdentPat identPat = RustAst.cast(node, RustAst.IdentPat.class);
		String name = bindingName(node, fileContent);
		return identPat.mutToken() != null || identPat.refToken() != null || identPat.atToken() != null ||
				(!name.isEmpty() && !Character.isUpperCase(name.charAt(0)));
	}

	static String bindingName(RustSyntaxNode identPat, String fileContent) {
		for(RustSyntaxNode child : identPat.children()) {
			if(child.kind() == SyntaxKind.NAME) {
				RustSyntaxNode token = child.firstToken();
				return token != null ? fileContent.substring(token.start(), token.end()) : "";
			}
		}
		return "";
	}

	private CompositeStatementObject composite(CompositeStatementObject parent, RustSyntaxNode node, CodeElementType codeElementType) {
		CompositeStatementObject child = new CompositeStatementObject(location(node, codeElementType), parent.getDepth() + 1, fileContent);
		parent.addStatement(child);
		return child;
	}

	private StatementObject leaf(CompositeStatementObject parent, RustSyntaxNode statement, CodeElementType codeElementType) {
		RustVisitor visitor = new RustVisitor(sourceFolder, filePath, container, activeVariableDeclarations, fileContent, items);
		visitor.visit(statement);
		StatementObject child = new StatementObject(location(statement, codeElementType), RustFlattener.flatten(statement, fileContent), visitor, parent.getDepth() + 1);
		parent.addStatement(child);
		return child;
	}

	private LocationInfo location(RustSyntaxNode node, CodeElementType codeElementType) {
		return new LocationInfo(sourceFolder, filePath, node, codeElementType, fileContent);
	}

	private void assignComments(CompositeStatementObject parent) {
		if(comments == null) {
			return;
		}
		for(UMLComment comment : comments) {
			if(comment.getParent() != null && comment.getParent().equals(parent))
				continue;
			if(parent.getLocationInfo().subsumes(comment.getLocationInfo())) {
				if(comment.getParent() != null) {
					if(!parent.getLocationInfo().subsumes(comment.getParent().getLocationInfo())) {
						comment.setParent(parent);
					}
				}
				else {
					comment.setParent(parent);
				}
			}
		}
	}
}
