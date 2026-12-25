package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstClassMethod;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstConstructor;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstFunction;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstFnDecl;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstGetterProp;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstMethodProp;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstPrivateMethod;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstSetterProp;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstStaticBlock;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstKeyValueProp;
import com.caoccao.javet.swc4j.ast.enums.Swc4jAstBinaryOp;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstArrowExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstIdentName;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstAssignExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstBinExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstCallExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstCondExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstExprOrSpread;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstFnExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstIdent;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstClassExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstMemberExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstNewExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstOptChainExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstParenExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstThisExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstTpl;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstTsAsExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstUnaryExpr;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstBool;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstNull;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstNumber;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstArrayLit;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstObjectLit;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstJsxElement;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstJsxFragment;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstRegex;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstStr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAst;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstExpr;
import com.caoccao.javet.swc4j.ast.miscs.Swc4jAstOptCall;
import com.caoccao.javet.swc4j.ast.miscs.Swc4jAstTplElement;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstBindingIdent;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstBlockStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstExprStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstVarDeclarator;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsPropertySignature;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeAnn;
import com.caoccao.javet.swc4j.ast.visitors.Swc4jAstVisitor;
import com.caoccao.javet.swc4j.ast.visitors.Swc4jAstVisitorResponse;

import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.ModuleContainer;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLImport;
import gr.uom.java.xmi.UMLOperation;

public class TypeScriptVisitor extends Swc4jAstVisitor implements ExpressionElements {
	private String sourceFolder;
	private String filePath;
	private Map<String, Set<VariableDeclaration>> activeVariableDeclarations; 
	private final String fileContent;
	private VariableDeclarationContainer container;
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
	private List<JsxElement> jsxElements = new ArrayList<>();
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
	private List<UMLClass> typeDeclarations = new ArrayList<>();
	//the bodies of the operations of anonymous classes visited as part of the statement, by identity
	private Set<Swc4jAstBlockStmt> anonymousClassOperationBodies = Collections.newSetFromMap(new IdentityHashMap<>());

	public TypeScriptVisitor(String sourceFolder, String filePath, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.sourceFolder = sourceFolder;
		this.filePath = filePath;
		this.container = container;
		this.activeVariableDeclarations = activeVariableDeclarations;
		this.fileContent = fileContent;
	}

	public TypeScriptVisitor(String sourceFolder, String filePath, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		this.sourceFolder = sourceFolder;
		this.filePath = filePath;
		this.container = container;
		this.activeVariableDeclarations = activeVariableDeclarations;
		this.fileContent = fileContent;
		this.typeDeclarations = typeDeclarations;
	}

	public Swc4jAstVisitorResponse visitVarDeclarator(Swc4jAstVarDeclarator declarator) {
		List<Swc4jAstBindingIdent> identifiers = VariableDeclaration.extractVariables(declarator.getName());
		boolean declarationOfStatement = !insideAnonymousClassOperationBody(declarator);
		if(identifiers.size() == 1) {
			VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, declarator, container, activeVariableDeclarations, fileContent, typeDeclarations);
			if(declarationOfStatement)
				variableDeclarations.add(vd);
			//the identifier without its type annotation, i.e., promises in const promises: Promise<any>[] = []
			LeafExpression name = new LeafExpression(sourceFolder, filePath, identifiers.get(0).getId(), CodeElementType.SIMPLE_NAME, container, fileContent);
			variables.add(name);
		}
		else {
			Swc4jAstTsTypeAnn typeAnnotation = VariableDeclaration.extractTypeAnnotation(declarator.getName());
			for(Swc4jAstBindingIdent identifier : identifiers) {
				VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, typeAnnotation, identifier, container, activeVariableDeclarations, fileContent);
				if(declarationOfStatement)
					variableDeclarations.add(vd);
				LeafExpression name = new LeafExpression(sourceFolder, filePath, identifier.getId(), CodeElementType.SIMPLE_NAME, container, fileContent);
				variables.add(name);
			}
		}
		return super.visitVarDeclarator(declarator);
	}

	//like Java, the variables declared in the bodies of the methods, accessors, constructors and static blocks of object literals and class expressions
	//are declarations of the operations of their anonymous class, not of the statement containing them, i.e., const results = sync(...) in
	//return { invoke(args) { const results = sync(...) } } is not a declaration of the return statement (gatsby a5952f69)
	public Swc4jAstVisitorResponse visitBlockStmt(Swc4jAstBlockStmt node) {
		ISwc4jAst owner = node.getParent();
		if((owner instanceof Swc4jAstFunction function && (function.getParent() instanceof Swc4jAstMethodProp || function.getParent() instanceof Swc4jAstClassMethod || function.getParent() instanceof Swc4jAstPrivateMethod)) ||
				owner instanceof Swc4jAstGetterProp || owner instanceof Swc4jAstSetterProp || owner instanceof Swc4jAstConstructor || owner instanceof Swc4jAstStaticBlock) {
			anonymousClassOperationBodies.add(node);
		}
		return super.visitBlockStmt(node);
	}

	private boolean insideAnonymousClassOperationBody(ISwc4jAst node) {
		if(!anonymousClassOperationBodies.isEmpty()) {
			for(ISwc4jAst parent = node.getParent(); parent != null; parent = parent.getParent()) {
				if(parent instanceof Swc4jAstBlockStmt block && anonymousClassOperationBodies.contains(block)) {
					return true;
				}
			}
		}
		return false;
	}

	public Swc4jAstVisitorResponse visitMemberExpr(Swc4jAstMemberExpr node) {
		if(node.getParent() instanceof Swc4jAstMemberExpr) {
			ISwc4jAst parent = node.getParent().getParent();
			boolean keyValuePropParent = false;
			while(parent != null) {
				if(parent instanceof Swc4jAstKeyValueProp) {
					keyValuePropParent = true;
					break;
				}
				else if(parent instanceof Swc4jAstBlockStmt) {
					break;
				}
				parent = parent.getParent();
			}
			if(!keyValuePropParent) {
				LeafExpression name = new LeafExpression(sourceFolder, filePath, node, CodeElementType.QUALIFIED_NAME, container, fileContent);
				variables.add(name);
			}
		}
		else if(node.getParent() instanceof Swc4jAstAssignExpr assignExpr && assignExpr.getLeft() == node && node.getObj() instanceof Swc4jAstThisExpr && assignExpr.getParent() instanceof Swc4jAstExprStmt exprStatement &&
				exprStatement.getParent() instanceof Swc4jAstBlockStmt block && (block.getParent() instanceof Swc4jAstConstructor ||
				//the constructor function of an ES5 class, i.e., this._sessionPrepared = false; in function OlmEncryption(params) {...}
				(block.getParent() instanceof Swc4jAstFunction function && TypeScriptOperationBody.es5ClassConstructor(function)))) {
			VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, assignExpr, container, activeVariableDeclarations, fileContent, typeDeclarations);
			variableDeclarations.add(vd);
		}
		return super.visitMemberExpr(node);
	}

	public Swc4jAstVisitorResponse visitThisExpr(Swc4jAstThisExpr node) {
		//the callee of a call is not a variable, i.e., this.getLastError in this.getLastError(), like in Java
		boolean callee = node.getParent() instanceof Swc4jAstMemberExpr memberExpr && calledMember(memberExpr);
		if(node.getParent() instanceof Swc4jAstMemberExpr && !callee) {
			LeafExpression varDeclarator = new LeafExpression(sourceFolder, filePath, node.getParent(), CodeElementType.SIMPLE_NAME, container, fileContent);
			addVariable(varDeclarator);
		}
		return super.visitThisExpr(node);
	}

	//the member expression is the callee of a call, i.e., foo.bar in foo.bar(), foo?.bar() and foo.bar?.()
	private static boolean calledMember(Swc4jAstMemberExpr member) {
		return member.getParent() instanceof Swc4jAstOptChainExpr optChain ? callee(optChain.getParent()) == member : callee(member.getParent()) == member;
	}

	//the function called by a regular or optional call, i.e., foo in foo() and foo?.(), and foo.bar in foo?.bar()
	private static ISwc4jAst callee(ISwc4jAst call) {
		if(call instanceof Swc4jAstCallExpr callExpr) {
			return callExpr.getCallee();
		}
		if(call instanceof Swc4jAstOptCall optCall) {
			return optCall.getCallee() instanceof Swc4jAstOptChainExpr optChain && optChain.getBase() instanceof Swc4jAstMemberExpr member ? member : optCall.getCallee();
		}
		return null;
	}

	//a member expression inside another member expression is already added by visitMemberExpr, i.e., this.field in this.field.bar()
	private void addVariable(LeafExpression variable) {
		if(!variables.contains(variable)) {
			variables.add(variable);
		}
	}

	//a class referenced as a value, unlike the callee of new C() or C() and the name of the class declaration
	private static boolean classUsedAsValue(Swc4jAstIdent node) {
		ISwc4jAst parent = node.getParent();
		if(parent instanceof Swc4jAstNewExpr newExpr && newExpr.getCallee() == node) {
			return false;
		}
		if(callee(parent) == node) {
			return false;
		}
		return !(parent instanceof com.caoccao.javet.swc4j.ast.stmt.Swc4jAstClassDecl) && !(parent instanceof Swc4jAstClassExpr);
	}

	//the classes of the module declared before the statement, i.e., class Foo {...} before expect(Foo.foo).toBe(42);
	private boolean declaredClass(String name) {
		List<UMLClass> classes = !typeDeclarations.isEmpty() ? typeDeclarations : container instanceof ModuleContainer module ? module.getNestedClasses() : Collections.emptyList();
		for(UMLClass typeDeclaration : classes) {
			if(typeDeclaration.getNonQualifiedName().equals(name) && !typeDeclaration.isObject()) {
				return true;
			}
		}
		return false;
	}

	private static final Set<String> TYPESCRIPT_PRIMITIVE_TYPES = Set.of("Inferred", "string", "number", "boolean", "bigint", "symbol", "any", "unknown", "object", "void", "never", "undefined", "null");

	//the variable is declared with a type reference, i.e., action: IsColumnstoreAction, unlike a variable of an inferred, primitive or array type
	private boolean declaredWithTypeReference(String variable) {
		for(VariableDeclaration declaration : activeVariableDeclarations.get(variable)) {
			gr.uom.java.xmi.UMLType type = declaration.getType();
			if(type != null && !TYPESCRIPT_PRIMITIVE_TYPES.contains(type.getClassType()) && type.getArrayDimension() == 0) {
				return true;
			}
		}
		return false;
	}

	//the member expression of a receiver is a variable, like for a declared receiver, unless it is the callee of a call,
	//i.e., DeviceVerification.BLOCKED replaced by DeviceVerification.Blocked (matrix-js-sdk 17dc1bda deviceinfo.ts)
	private void addMemberExpressionOfReceiver(Swc4jAstIdent node) {
		if(node.getParent() instanceof Swc4jAstMemberExpr receiver && receiver.getObj() == node && !calledMember(receiver)) {
			LeafExpression memberExpr = new LeafExpression(sourceFolder, filePath, receiver, CodeElementType.SIMPLE_NAME, container, fileContent);
			addVariable(memberExpr);
		}
	}

	public Swc4jAstVisitorResponse visitIdent(Swc4jAstIdent node) {
		String identifier = node.getSym();
		//the key of a type literal member is not a variable, i.e., member in { member: GuildMember, error: Error }[]
		boolean typeLiteralKey = node.getParent() instanceof Swc4jAstTsPropertySignature signature && signature.getKey() == node;
		if(activeVariableDeclarations.containsKey(identifier) && !typeLiteralKey) {
			LeafExpression name = new LeafExpression(sourceFolder, filePath, node, CodeElementType.SIMPLE_NAME, container, fileContent);
			variables.add(name);
			if(node.getParent() instanceof Swc4jAstMemberExpr member && !calledMember(member)) {
				LeafExpression memberExpr = new LeafExpression(sourceFolder, filePath, node.getParent(), CodeElementType.SIMPLE_NAME, container, fileContent);
				addVariable(memberExpr);
				//the name of the property of a variable declared with a type reference, like the name of a field access in Java, i.e., isColumnstore in return action.isColumnstore
				//for action: IsColumnstoreAction, replaced by hasColumnstoreProjection when the property is renamed (compass 5f1e7cdb is-columnstore.ts)
				if(((Swc4jAstMemberExpr)node.getParent()).getProp() instanceof Swc4jAstIdentName propName && declaredWithTypeReference(identifier)) {
					LeafExpression property = new LeafExpression(sourceFolder, filePath, propName, CodeElementType.SIMPLE_NAME, container, fileContent);
					variables.add(property);
				}
			}
		}
		else if(declaredClass(identifier) && classUsedAsValue(node)) {
			//a class used as a value is like a variable, i.e., Foo in Foo.foo, which can be extracted to a variable (const oldFoo = Foo;),
			//or C in [C, C] and _class = C, where babel extracts C to _class (babel 3caeeb18)
			LeafExpression name = new LeafExpression(sourceFolder, filePath, node, CodeElementType.SIMPLE_NAME, container, fileContent);
			variables.add(name);
			addMemberExpressionOfReceiver(node);
		}
		else if(node.getParent() instanceof Swc4jAstMemberExpr receiver && receiver.getObj() == node) {
			//a receiver not declared in the file is a variable, like a simple name in Java, i.e., client in client.query() for import { client } or the global console in console.log()
			LeafExpression name = new LeafExpression(sourceFolder, filePath, node, CodeElementType.SIMPLE_NAME, container, fileContent);
			variables.add(name);
			addMemberExpressionOfReceiver(node);
		}
		else if(node.getParent() instanceof Swc4jAstExprOrSpread expr && callee(expr.getParent()) != null) {
			//identifier is argument of call
			if(callee(expr.getParent()) instanceof Swc4jAstMemberExpr memberExpr) {
				String propName = memberExpr.getProp().toString();
				if(propName.equals("flatMap") || propName.equals("map") || propName.equals("filter") || propName.equals("collect") || propName.equals("reduce")) {
					// the identifier is a function name
					// Direct Method Passing (Point-Free Style)
					OperationInvocation invocation = new OperationInvocation(sourceFolder, filePath, node, container, fileContent);
					methodInvocations.add(invocation);
				}
			}
			else if(callee(expr.getParent()) instanceof Swc4jAstIdent ident) {
				String name = ident.getSym();
				if(container instanceof ModuleContainer module) {
					for(UMLImport imp : module.getNestedImports()) {
						if(imp.getName().endsWith(name)) {
							// the identifier is a function name
							// Direct Method Passing (Point-Free Style)
							OperationInvocation invocation = new OperationInvocation(sourceFolder, filePath, node, container, fileContent);
							methodInvocations.add(invocation);
							break;
						}
					}
				}
				else if(container instanceof UMLOperation operation) {
					for(UMLImport imp : operation.getNestedImports()) {
						if(imp.getName().endsWith(name)) {
							// the identifier is a function name
							// Direct Method Passing (Point-Free Style)
							OperationInvocation invocation = new OperationInvocation(sourceFolder, filePath, node, container, fileContent);
							methodInvocations.add(invocation);
							break;
						}
					}
				}
			}
		}
		//the value of a key-value property or a shorthand property, i.e., { mockGlobal: mockGlobal } or { mockGlobal }
		else if((node.getParent() instanceof Swc4jAstKeyValueProp prop && prop.getValue().equals(node)) || node.getParent() instanceof Swc4jAstObjectLit) {
			String name = node.getSym();
			if(container instanceof ModuleContainer module) {
				for(UMLOperation op : module.getNestedOperations()) {
					if(op.getName().equals(name)) {
						// the identifier is a function name
						// Direct Method Passing (Point-Free Style)
						OperationInvocation invocation = new OperationInvocation(sourceFolder, filePath, node, container, fileContent);
						methodInvocations.add(invocation);
						break;
					}
				}
			}
			else if(container instanceof UMLOperation operation) {
				for(UMLOperation op : operation.getNestedOperations()) {
					if(op.getName().equals(name)) {
						// the identifier is a function name
						// Direct Method Passing (Point-Free Style)
						OperationInvocation invocation = new OperationInvocation(sourceFolder, filePath, node, container, fileContent);
						methodInvocations.add(invocation);
						break;
					}
				}
			}
		}
		return super.visitIdent(node);
	}

	//the parts are visited once, by this visitor, and modeled from what it collected for each of them, since modeling them with their own visitors
	//while this visitor also visits them doubles the work at each nesting level, i.e., a ? (b) : c => a ? (b) : c => ... (issue #1267, babel b7a56836);
	//swc4j visits alt, cons and test in this order, and the ternary operator precedes the elements of its parts
	public Swc4jAstVisitorResponse visitCondExpr(Swc4jAstCondExpr node) {
		int[] start = ExpressionElements.sizes(this);
		node.getAlt().visit(this);
		int[] afterAlt = ExpressionElements.sizes(this);
		node.getCons().visit(this);
		int[] afterCons = ExpressionElements.sizes(this);
		node.getTest().visit(this);
		int[] end = ExpressionElements.sizes(this);
		TernaryOperatorExpression ternary = new TernaryOperatorExpression(sourceFolder, filePath, node, container, fileContent,
				part(node.getTest(), CodeElementType.TERNARY_OPERATOR_CONDITION, afterCons, end),
				part(node.getCons(), CodeElementType.TERNARY_OPERATOR_THEN_EXPRESSION, afterAlt, afterCons),
				part(node.getAlt(), CodeElementType.TERNARY_OPERATOR_ELSE_EXPRESSION, start, afterAlt));
		ternaryOperatorExpressions.add(start[ExpressionElements.TERNARY_OPERATOR_EXPRESSIONS], ternary);
		return Swc4jAstVisitorResponse.OkAndBreak;
	}

	private AbstractExpression part(ISwc4jAstExpr part, CodeElementType codeElementType, int[] from, int[] to) {
		return new AbstractExpression(new LocationInfo(sourceFolder, filePath, part, codeElementType, fileContent), text(fileContent, part), ExpressionElements.slice(this, from, to));
	}

	public Swc4jAstVisitorResponse visitFnExpr(Swc4jAstFnExpr node) {
		LambdaExpressionObject lambda = new LambdaExpressionObject(sourceFolder, filePath, node, container, activeVariableDeclarations, fileContent, typeDeclarations);
		lambdas.add(lambda);
		//like Java, the body of a lambda is modeled by the lambda, not by the statement containing it
		return Swc4jAstVisitorResponse.OkAndBreak;
	}

	public Swc4jAstVisitorResponse visitArrowExpr(Swc4jAstArrowExpr node) {
		LambdaExpressionObject lambda = new LambdaExpressionObject(sourceFolder, filePath, node, container, activeVariableDeclarations, fileContent, typeDeclarations);
		lambdas.add(lambda);
		return Swc4jAstVisitorResponse.OkAndBreak;
	}

	public Swc4jAstVisitorResponse visitCallExpr(Swc4jAstCallExpr node) {
		OperationInvocation invocation = new OperationInvocation(sourceFolder, filePath, node, container, fileContent);
		methodInvocations.add(invocation);
		return super.visitCallExpr(node);
	}

	//an optional call is a method invocation, i.e., callRouter?.(calledName, captureMap['call']) (GitNexus 7999b6ba) and foo?.bar()
	public Swc4jAstVisitorResponse visitOptChainExpr(Swc4jAstOptChainExpr node) {
		if(node.getBase() instanceof Swc4jAstOptCall optCall) {
			OperationInvocation invocation = new OperationInvocation(sourceFolder, filePath, node, optCall, container, fileContent);
			methodInvocations.add(invocation);
		}
		return super.visitOptChainExpr(node);
	}

	public Swc4jAstVisitorResponse visitBinExpr(Swc4jAstBinExpr node) {
		LeafExpression infix = new LeafExpression(sourceFolder, filePath, node, CodeElementType.INFIX_EXPRESSION, container, fileContent);
		infixExpressions.add(infix);
		Swc4jAstBinaryOp operator = node.getOp();
		infixOperators.add(operator.getName());
		return super.visitBinExpr(node);
	}

	public Swc4jAstVisitorResponse visitStr(Swc4jAstStr node) {
		LeafExpression literal = new LeafExpression(sourceFolder, filePath, node, CodeElementType.STRING_LITERAL, container, fileContent);
		stringLiterals.add(literal);
		return super.visitStr(node);
	}

	public Swc4jAstVisitorResponse visitRegex(Swc4jAstRegex node) {
		LeafExpression literal = new LeafExpression(sourceFolder, filePath, node, CodeElementType.REGEX, container, fileContent);
		stringLiterals.add(literal);
		return super.visitRegex(node);
	}

	public Swc4jAstVisitorResponse visitNull(Swc4jAstNull node) {
		LeafExpression literal = new LeafExpression(sourceFolder, filePath, node, CodeElementType.NULL_LITERAL, container, fileContent);
		nullLiterals.add(literal);
		return super.visitNull(node);
	}

	public Swc4jAstVisitorResponse visitBool(Swc4jAstBool node) {
		LeafExpression literal = new LeafExpression(sourceFolder, filePath, node, CodeElementType.BOOLEAN_LITERAL, container, fileContent);
		booleanLiterals.add(literal);
		return super.visitBool(node);
	}

	public Swc4jAstVisitorResponse visitNumber(Swc4jAstNumber node) {
		LeafExpression literal = new LeafExpression(sourceFolder, filePath, node, CodeElementType.NUMBER_LITERAL, container, fileContent);
		numberLiterals.add(literal);
		return super.visitNumber(node);
	}

	public Swc4jAstVisitorResponse visitParenExpr(Swc4jAstParenExpr node) {
		LeafExpression expression = new LeafExpression(sourceFolder, filePath, node, CodeElementType.PARENTHESIZED_EXPRESSION, container, fileContent);
		parenthesizedExpressions.add(expression);
		return super.visitParenExpr(node);
	}

	public Swc4jAstVisitorResponse visitUnaryExpr(Swc4jAstUnaryExpr node) {
		LeafExpression expression = new LeafExpression(sourceFolder, filePath, node, CodeElementType.PREFIX_EXPRESSION, container, fileContent);
		prefixExpressions.add(expression);
		return super.visitUnaryExpr(node);
	}

	public Swc4jAstVisitorResponse visitAssignExpr(Swc4jAstAssignExpr node) {
		LeafExpression expression = new LeafExpression(sourceFolder, filePath, node, CodeElementType.ASSIGNMENT, container, fileContent);
		assignments.add(expression);
		return super.visitAssignExpr(node);
	}

	public Swc4jAstVisitorResponse visitTsAsExpr(Swc4jAstTsAsExpr node) {
		LeafExpression expression = new LeafExpression(sourceFolder, filePath, node, CodeElementType.CAST_EXPRESSION, container, fileContent);
		castExpressions.add(expression);
		return super.visitTsAsExpr(node);
	}

	public Swc4jAstVisitorResponse visitNewExpr(Swc4jAstNewExpr node) {
		ObjectCreation creation = new ObjectCreation(sourceFolder, filePath, node, container, fileContent);
		creations.add(creation);
		return super.visitNewExpr(node);
	}

	public Swc4jAstVisitorResponse visitJsxElement(Swc4jAstJsxElement node) {
		jsxElements.add(new JsxElement(sourceFolder, filePath, node, container, fileContent));
		return super.visitJsxElement(node);
	}

	public Swc4jAstVisitorResponse visitJsxFragment(Swc4jAstJsxFragment node) {
		jsxElements.add(new JsxElement(sourceFolder, filePath, node, container, fileContent));
		return super.visitJsxFragment(node);
	}

	public Swc4jAstVisitorResponse visitTpl(Swc4jAstTpl node) {
		//List<ISwc4jAstExpr> expressions = node.getExprs();
		List<Swc4jAstTplElement> quasis = node.getQuasis();
		for(Swc4jAstTplElement element : quasis) {
			LeafExpression literal = new LeafExpression(sourceFolder, filePath, element, CodeElementType.STRING_LITERAL, container, fileContent);
			stringLiterals.add(literal);
		}
		return super.visitTpl(node);
	}

	//a class expression is an anonymous class of the statement, like an object literal
	public Swc4jAstVisitorResponse visitClassExpr(Swc4jAstClassExpr node) {
		UMLAnonymousClass umlAnonymousClass = TypeScriptOperationBody.createAnonymousClass(node, sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations);
		AnonymousClassDeclarationObject anonymousClass = new AnonymousClassDeclarationObject(sourceFolder, filePath, node, fileContent);
		anonymousClass.setAnonymousClass(umlAnonymousClass);
		anonymousClassDeclarations.add(anonymousClass);
		return super.visitClassExpr(node);
	}

	public Swc4jAstVisitorResponse visitArrayLit(Swc4jAstArrayLit node) {
		collectionLiterals.add(new CollectionLiteral(sourceFolder, filePath, node, container, fileContent));
		return super.visitArrayLit(node);
	}

	public Swc4jAstVisitorResponse visitObjectLit(Swc4jAstObjectLit node) {
		if(node.getProps().isEmpty()) {
			return super.visitObjectLit(node);
		}
		UMLAnonymousClass anonymousClass = TypeScriptOperationBody.createAnonymousClass(node, sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations);
		AnonymousClassDeclarationObject anonymousObject = new AnonymousClassDeclarationObject(sourceFolder, filePath, node, fileContent);
		anonymousObject.setAnonymousClass(anonymousClass);
		anonymousClassDeclarations.add(anonymousObject);
		return super.visitObjectLit(node);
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

	//all the JSX elements and fragments, including the nested ones
	public List<JsxElement> getJsxElements() {
		return jsxElements;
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

	//the text of a node printed by TypeScriptFlattener, so that statements and expressions differing only in their formatting are equal
	public static String text(String fileContent, ISwc4jAst node) {
		return TypeScriptFlattener.flatten(node, fileContent);
	}
}
