package gr.uom.java.xmi.decomposition;

import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLImport;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLTypeParameter;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;

import static gr.uom.java.xmi.decomposition.StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN;
import static gr.uom.java.xmi.decomposition.StringBasedHeuristics.containsMethodSignatureOfAnonymousClass;
import static gr.uom.java.xmi.decomposition.Visitor.stringify;

import gr.uom.java.xmi.diff.ExtractOperationRefactoring;
import gr.uom.java.xmi.diff.StringDistance;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLClassBaseDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;

import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.cdt.core.dom.ast.IASTExpression;
import org.eclipse.cdt.core.dom.ast.IASTFieldReference;
import org.eclipse.cdt.core.dom.ast.IASTFunctionCallExpression;
import org.eclipse.cdt.core.dom.ast.IASTIdExpression;
import org.eclipse.cdt.core.dom.ast.IASTInitializerClause;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTArraySubscriptExpression;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTDeclSpecifier;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTFunctionCallExpression;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTLambdaExpression;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTSimpleTypeConstructorExpression;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTUnaryExpression;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTArraySubscriptExpression;
import org.eclipse.jdt.core.dom.ClassInstanceCreation;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.core.dom.ConstructorInvocation;
import org.eclipse.jdt.core.dom.Expression;
import org.eclipse.jdt.core.dom.MethodInvocation;
import org.eclipse.jdt.core.dom.SuperConstructorInvocation;
import org.eclipse.jdt.core.dom.SuperMethodInvocation;
import org.eclipse.jdt.core.dom.Type;
import org.jetbrains.kotlin.psi.KtBinaryExpression;
import org.jetbrains.kotlin.psi.KtCallExpression;
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression;
import org.jetbrains.kotlin.psi.KtExpression;
import org.jetbrains.kotlin.psi.KtFile;
import org.jetbrains.kotlin.psi.KtLambdaExpression;
import org.jetbrains.kotlin.psi.KtNameReferenceExpression;
import org.jetbrains.kotlin.psi.KtParenthesizedExpression;
import org.jetbrains.kotlin.psi.KtSafeQualifiedExpression;
import org.jetbrains.kotlin.psi.KtStringTemplateExpression;
import org.jetbrains.kotlin.psi.KtTypeProjection;
import org.jetbrains.kotlin.psi.KtValueArgument;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.util.PathFileUtils;
import org.refactoringminer.util.PrefixSuffixUtils;

import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstComputedPropName;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstPrivateName;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstSuper;
import com.caoccao.javet.swc4j.ast.enums.Swc4jAstImportPhase;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstArrowExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstCallExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstExprOrSpread;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstFnExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstIdent;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstIdentName;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstMemberExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstParenExpr;
import com.caoccao.javet.swc4j.ast.enums.Swc4jAstUnaryOp;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstCondExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstOptChainExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstSeqExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstTsAsExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstTsTypeAssertion;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstUnaryExpr;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstArrayLit;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstNull;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstBigInt;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstBool;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstNumber;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstStr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstTpl;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstSuperPropExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstTsNonNullExpr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstCallee;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstExpr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstMemberProp;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstSuperProp;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsType;
import com.caoccao.javet.swc4j.ast.miscs.Swc4jAstOptCall;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstImport;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeParamInstantiation;

import extension.ast.node.LangASTNode;
import extension.ast.node.expression.LangAssignment;
import extension.ast.node.expression.LangFieldAccess;
import extension.ast.node.expression.LangInfixExpression;
import extension.ast.node.expression.LangMethodInvocation;
import extension.ast.node.expression.LangSimpleName;
import extension.ast.node.unit.LangCompilationUnit;
import extension.ast.visitor.LangVisitor;

public class OperationInvocation extends AbstractCall {
	private String methodName;
	//C/C++ and TypeScript calls never have sub-expressions, the list is created when they are collected (Issue #1220)
	private List<String> subExpressions = Collections.emptyList();
	private volatile int hashCode = 0;
	private boolean directMethodPassing = false;
	public static Map<String, String> PRIMITIVE_WRAPPER_CLASS_MAP;
    private static Map<String, List<String>> PRIMITIVE_TYPE_WIDENING_MAP;
    private static Map<String, List<String>> PRIMITIVE_TYPE_NARROWING_MAP;
    private static List<String> PRIMITIVE_TYPE_LIST;
    private static final Set<String> RUST_INTEGER_TYPES = Set.of("i8", "i16", "i32", "i64", "i128", "isize", "u8", "u16", "u32", "u64", "u128", "usize", "c_int");
    //the type of a Rust slice literal, whose element type is not inferred
    private static final String RUST_SLICE_LITERAL_TYPE = "&[_]";
    //the lifetimes of a Rust type with their separators, i.e., 'a in &'a str, <'a> in Node<'a> and 'py, in Input<'py, T>
    private static final Pattern RUST_LIFETIME_PATTERN = Pattern.compile("<'\\w+(, '\\w+)*>|'\\w+,? ");

    static {
    	PRIMITIVE_TYPE_LIST = new ArrayList<>(Arrays.asList("byte", "short", "int", "long", "float", "double", "char", "boolean"));
    	
    	PRIMITIVE_WRAPPER_CLASS_MAP = new HashMap<>();
        PRIMITIVE_WRAPPER_CLASS_MAP.put("boolean", "Boolean");
        PRIMITIVE_WRAPPER_CLASS_MAP.put("byte", "Byte");
        PRIMITIVE_WRAPPER_CLASS_MAP.put("char", "Character");
        PRIMITIVE_WRAPPER_CLASS_MAP.put("float", "Float");
        PRIMITIVE_WRAPPER_CLASS_MAP.put("int", "Integer");
        PRIMITIVE_WRAPPER_CLASS_MAP.put("long", "Long");
        PRIMITIVE_WRAPPER_CLASS_MAP.put("short", "Short");
        PRIMITIVE_WRAPPER_CLASS_MAP.put("double", "Double");

        PRIMITIVE_WRAPPER_CLASS_MAP = Collections.unmodifiableMap(PRIMITIVE_WRAPPER_CLASS_MAP);

        PRIMITIVE_TYPE_WIDENING_MAP = new HashMap<>();
        PRIMITIVE_TYPE_WIDENING_MAP.put("byte", Arrays.asList("short", "int", "long", "float", "double"));
        PRIMITIVE_TYPE_WIDENING_MAP.put("short", Arrays.asList("int", "long", "float", "double"));
        PRIMITIVE_TYPE_WIDENING_MAP.put("char", Arrays.asList("int", "long", "float", "double"));
        PRIMITIVE_TYPE_WIDENING_MAP.put("int", Arrays.asList("long", "float", "double"));
        PRIMITIVE_TYPE_WIDENING_MAP.put("long", Arrays.asList("float", "double"));
        PRIMITIVE_TYPE_WIDENING_MAP.put("float", Arrays.asList("double"));

        PRIMITIVE_TYPE_WIDENING_MAP = Collections.unmodifiableMap(PRIMITIVE_TYPE_WIDENING_MAP);

        PRIMITIVE_TYPE_NARROWING_MAP = new HashMap<>();
        PRIMITIVE_TYPE_NARROWING_MAP.put("short", Arrays.asList("byte", "char"));
        PRIMITIVE_TYPE_NARROWING_MAP.put("char", Arrays.asList("byte", "short"));
        PRIMITIVE_TYPE_NARROWING_MAP.put("int", Arrays.asList("byte", "short", "char"));
        PRIMITIVE_TYPE_NARROWING_MAP.put("long", Arrays.asList("byte", "short", "char", "int"));
        PRIMITIVE_TYPE_NARROWING_MAP.put("float", Arrays.asList("byte", "short", "char", "int", "long"));
        PRIMITIVE_TYPE_NARROWING_MAP.put("double", Arrays.asList("byte", "short", "char", "int", "long", "float"));

        PRIMITIVE_TYPE_NARROWING_MAP = Collections.unmodifiableMap(PRIMITIVE_TYPE_NARROWING_MAP);
    }

	public OperationInvocation(CompilationUnit cu, String sourceFolder, String filePath, MethodInvocation invocation, VariableDeclarationContainer container, String javaFileContent) {
		super(cu, sourceFolder, filePath, invocation, CodeElementType.METHOD_INVOCATION, container);
		this.methodName = invocation.getName().getIdentifier();
		this.numberOfArguments = invocation.arguments().size();
		this.arguments = new ArrayList<String>();
		List<Type> typeArgs = invocation.typeArguments();
		for(Type typeArg : typeArgs) {
			addTypeArgument(UMLType.extractTypeObject(cu, sourceFolder, filePath, typeArg, 0, javaFileContent));
		}
		List<Expression> args = invocation.arguments();
		for(Expression argument : args) {
			this.arguments.add(stringify(argument));
		}
		if(invocation.getExpression() != null) {
			this.expression = stringify(invocation.getExpression());
			processExpression(invocation.getExpression(), newSubExpressions());
		}
	}

	public OperationInvocation(LangCompilationUnit cu, String sourceFolder, String filePath, LangMethodInvocation methodInvocation, VariableDeclarationContainer container, String fileContent) {
		super(cu, sourceFolder, filePath, methodInvocation, CodeElementType.METHOD_INVOCATION, container);
		this.methodName = "closure";
		if (methodInvocation.getExpression() instanceof LangSimpleName simpleName) {
			this.methodName = simpleName.getIdentifier();
		} else if (methodInvocation.getExpression() instanceof LangFieldAccess fieldAccess) {
			this.methodName = fieldAccess.getName().getIdentifier();
			this.expression = LangVisitor.stringify(fieldAccess.getExpression()); // "self"
			if (fieldAccess.getExpression() instanceof LangSimpleName simpleName) {
				// CORRECT: Set expression to just the object part
				this.expression = simpleName.getIdentifier(); // "self"
				// The method name is already set via this.methodName = methodInvocation.extractMethodName()
			}
		}
		// FIX: Handle null arguments list
		if (methodInvocation.getArguments() != null) {
			this.numberOfArguments = methodInvocation.getArguments().size();
		} else {
			this.numberOfArguments = 0;
		}
		this.arguments = new ArrayList<>();
		if (methodInvocation.getArguments() != null) {
			for (LangASTNode argument : methodInvocation.getArguments()) {
				String argString = LangVisitor.stringify(argument);
				this.arguments.add(argString);
			}
		}
		if (methodInvocation.getExpression() != null) {
			processExpression(methodInvocation.getExpression(), newSubExpressions());
		}
	}

	//a read of a Python property, i.e., self.model_call_budget_seconds for a @property method, is a call to it without arguments
	public OperationInvocation(LangCompilationUnit cu, String sourceFolder, String filePath, LangFieldAccess propertyRead, VariableDeclarationContainer container, String fileContent) {
		super(cu, sourceFolder, filePath, propertyRead, CodeElementType.METHOD_INVOCATION, container);
		this.methodName = propertyRead.getName().getIdentifier();
		this.expression = LangVisitor.stringify(propertyRead.getExpression());
		this.numberOfArguments = 0;
		this.arguments = new ArrayList<>();
	}

	private List<String> newSubExpressions() {
		this.subExpressions = new ArrayList<>();
		return this.subExpressions;
	}

	private void processExpression(LangASTNode node, List<String> subExpressions) {
		if (node instanceof LangMethodInvocation methodInvocation) {
			LangASTNode expr = methodInvocation.getExpression();
			if (expr != null) {
				String exprAsString = null;
				if(expr instanceof LangFieldAccess fieldAccess) {
					exprAsString = LangVisitor.stringify(fieldAccess.getExpression());
				}
				else {
					exprAsString = LangVisitor.stringify(methodInvocation);
				}
				String invocationAsString = LangVisitor.stringify(methodInvocation);

				// The suffix is the part after the receiver, including the operator (like ".add(x,y)")
				if (invocationAsString.length() > exprAsString.length() + 1) {
					String suffix = invocationAsString.substring(exprAsString.length() + 1);
					subExpressions.add(0, suffix);
				} else {
					subExpressions.add(0, invocationAsString);
				}

				// Process the expression, but handle field access specially
				processExpression(expr, subExpressions);
			} else {
				subExpressions.add(0, LangVisitor.stringify(methodInvocation));
			}
		}
		else if (node instanceof LangFieldAccess fieldAccess) {
			// For "self.add", add just "self" as a variable, not "self.add"
			LangASTNode expression = fieldAccess.getExpression();
			if (expression != null) {
				processExpression(expression, subExpressions);
			}
			// Don't add the field access itself - we already handled the method call above
		}
		else if (node instanceof LangSimpleName simpleName) {
			// Add simple names as variables (like "self", "x", "y")
			// add only if next character is "." and not if next character is "("
			String parentAsString = LangVisitor.stringify(node.getParent());
			if(parentAsString.contains(simpleName.getIdentifier() + ".") && !parentAsString.contains(simpleName.getIdentifier() + "(")) {
				subExpressions.add(0, simpleName.getIdentifier());
			}
		}
		else if (node instanceof LangAssignment assignment) {
			processExpression(assignment.getLeftSide(), subExpressions);
			processExpression(assignment.getRightSide(), subExpressions);
		}
		else if (node instanceof LangInfixExpression infixExpr) {
			processExpression(infixExpr.getLeft(), subExpressions);
			processExpression(infixExpr.getRight(), subExpressions);
		}
		// TODO: Add other node types as needed...
	}

	private void processExpression(Expression expression, List<String> subExpressions) {
		if(expression instanceof MethodInvocation) {
			MethodInvocation invocation = (MethodInvocation)expression;
			if(invocation.getExpression() != null) {
				String expressionAsString = stringify(invocation.getExpression());
				String invocationAsString = stringify(invocation);
				String suffix = invocationAsString.substring(expressionAsString.length() + 1, invocationAsString.length());
				subExpressions.add(0, suffix);
				processExpression(invocation.getExpression(), subExpressions);
			}
			else {
				subExpressions.add(0, stringify(invocation));
			}
		}
		else if(expression instanceof ClassInstanceCreation) {
			ClassInstanceCreation creation = (ClassInstanceCreation)expression;
			if(creation.getExpression() != null) {
				String expressionAsString = stringify(creation.getExpression());
				String invocationAsString = stringify(creation);
				String suffix = invocationAsString.substring(expressionAsString.length() + 1, invocationAsString.length());
				subExpressions.add(0, suffix);
				processExpression(creation.getExpression(), subExpressions);
			}
			else {
				subExpressions.add(0, stringify(creation));
			}
		}
	}

	public OperationInvocation(CompilationUnit cu, String sourceFolder, String filePath, SuperMethodInvocation invocation, VariableDeclarationContainer container, String javaFileContent) {
		super(cu, sourceFolder, filePath, invocation, CodeElementType.SUPER_METHOD_INVOCATION, container);
		this.methodName = invocation.getName().getIdentifier();
		this.numberOfArguments = invocation.arguments().size();
		this.arguments = new ArrayList<String>();
		List<Type> typeArgs = invocation.typeArguments();
		for(Type typeArg : typeArgs) {
			addTypeArgument(UMLType.extractTypeObject(cu, sourceFolder, filePath, typeArg, 0, javaFileContent));
		}
		this.expression = "super";
		newSubExpressions().add("super");
		List<Expression> args = invocation.arguments();
		for(Expression argument : args) {
			this.arguments.add(stringify(argument));
		}
	}

	public OperationInvocation(CompilationUnit cu, String sourceFolder, String filePath, SuperConstructorInvocation invocation, VariableDeclarationContainer container, String javaFileContent) {
		super(cu, sourceFolder, filePath, invocation, CodeElementType.SUPER_CONSTRUCTOR_INVOCATION, container);
		this.methodName = "super";
		this.numberOfArguments = invocation.arguments().size();
		this.arguments = new ArrayList<String>();
		List<Type> typeArgs = invocation.typeArguments();
		for(Type typeArg : typeArgs) {
			addTypeArgument(UMLType.extractTypeObject(cu, sourceFolder, filePath, typeArg, 0, javaFileContent));
		}
		List<Expression> args = invocation.arguments();
		for(Expression argument : args) {
			this.arguments.add(stringify(argument));
		}
		if(invocation.getExpression() != null) {
			this.expression = stringify(invocation.getExpression());
			processExpression(invocation.getExpression(), newSubExpressions());
		}
	}

	public OperationInvocation(CompilationUnit cu, String sourceFolder, String filePath, ConstructorInvocation invocation, VariableDeclarationContainer container) {
		super(cu, sourceFolder, filePath, invocation, CodeElementType.CONSTRUCTOR_INVOCATION, container);
		this.methodName = LANG.THIS;
		this.numberOfArguments = invocation.arguments().size();
		this.arguments = new ArrayList<String>();
		List<Expression> args = invocation.arguments();
		for(Expression argument : args) {
			this.arguments.add(stringify(argument));
		}
	}

	private OperationInvocation(LocationInfo locationInfo) {
		super(locationInfo);
	}

	private OperationInvocation(String string, LocationInfo locationInfo) {
		super(string, locationInfo);
	}

	public OperationInvocation update(String oldExpression, String newExpression) {
		OperationInvocation newOperationInvocation = new OperationInvocation(this.locationInfo);
		newOperationInvocation.methodName = this.methodName;
		update(newOperationInvocation, oldExpression, newExpression);
		newOperationInvocation.subExpressions = new ArrayList<String>();
		for(String argument : this.subExpressions) {
			newOperationInvocation.subExpressions.add(
				ReplacementUtil.performReplacement(argument, oldExpression, newExpression));
		}
		return newOperationInvocation;
	}

	public String getName() {
		return getMethodName();
	}

    public String getMethodName() {
		return methodName;
	}

    public List<String> getSubExpressions() {
		return subExpressions;
	}

	public int numberOfSubExpressions() {
    	return subExpressions.size();
    }

    public boolean matchesOperation(VariableDeclarationContainer operation, VariableDeclarationContainer callerOperation,
    		UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff) {
    	if(operation instanceof UMLOperation umlOperation && umlOperation.inSiblingPreprocessorBranch(callerOperation)) {
    		return false;
    	}
    	boolean constructorCall = false;
    	String operationName = operation.getName();
    	if(operationName.contains(".")) {
    		operationName = operationName.substring(operationName.lastIndexOf(".") + 1, operationName.length());
    	}
    	//a read of a Kotlin property with a custom getter calls the getter, i.e., response.context calls getContext() of val context get() = ...
    	if(operation instanceof UMLOperation umlOperation && umlOperation.getPropertyAccessor().isPresent() && umlOperation.getParametersWithoutReturnType().isEmpty() && this.numberOfArguments == 0) {
    		operationName = umlOperation.getPropertyAccessor().get().getName();
    	}
		if(this.methodName.equals(LANG.THIS) && operation.getClassName().equals(callerOperation.getClassName()) && operationName.equals(callerOperation.getName())) {
    		constructorCall = true;
    	}
    	//the explicit template arguments of a C++ call are not part of the name of the called function,
    	//i.e., magnitude<common::Sqrt32f<RVV_F32M8>>(x, y, dst, len) calls magnitude (opencv 547cef4e)
    	String methodName = withoutTemplateArguments(this.methodName);
    	boolean equalName = methodName.equals(operationName);
		if(methodName.contains("::") && !operationName.contains("::")) {
			String lastName = methodName.substring(methodName.lastIndexOf("::") + 2, methodName.length());
			if(operationName.equals(lastName))
				equalName = true;
		}
		else if(!methodName.contains("::") && operationName.contains("::")) {
			String lastName = operationName.substring(operationName.lastIndexOf("::") + 2, operationName.length());
			if(methodName.equals(lastName))
				equalName = true;
		}
		if(!equalName && !constructorCall) {
    		return false;
    	}
    	//a function of a TypeScript or JavaScript module is called on the property of an object only when the file of the caller imports it, i.e., this.props.toggleIsColumnstore(...)
    	//of a component connected to the imported toggleIsColumnstore (compass 5f1e7cdb), but result.current.connect(connectionInfo) calls the connect of the hook result,
    	//not the function connect of connections-store-redux.ts, which connections-store.spec.tsx does not import (compass 00209272)
    	if(expression != null && expression.contains(".") && moduleFunction(operation, modelDiff) && !importedByCallerFile(operation, callerOperation, modelDiff)) {
    		return false;
    	}
    	Map<String, Set<VariableDeclaration>> variableDeclarationMap = callerOperation.variableDeclarationMap();
    	Map<String, VariableDeclaration> parentFieldDeclarationMap = null;
    	Map<String, VariableDeclaration> childFieldDeclarationMap = null;
    	if(modelDiff != null) {
    		UMLAbstractClass parentCallerClass = modelDiff.findClassInParentModel(callerOperation.getClassName());
    		if(parentCallerClass != null) {
    			parentFieldDeclarationMap = parentCallerClass.getFieldDeclarationMap();
    		}
    		UMLAbstractClass childCallerClass = modelDiff.findClassInChildModel(callerOperation.getClassName());
    		if(childCallerClass != null) {
    			childFieldDeclarationMap = childCallerClass.getFieldDeclarationMap();
    		}
    	}
    	List<UMLType> inferredArgumentTypes = new ArrayList<UMLType>();
    	for(String arg : arguments) {
    		if(arg != null && arg.startsWith(LANG.THIS_DOT)) {
    			arg = arg.substring(LANG.THIS_DOT.length());
    		}
    		int indexOfOpeningParenthesis = arg.indexOf("(");
    		int indexOfOpeningSquareBracket = arg.indexOf("[");
    		boolean openingParenthesisBeforeSquareBracket = false;
    		boolean openingSquareBracketBeforeParenthesis = false;
    		if(indexOfOpeningParenthesis != -1 && indexOfOpeningSquareBracket != -1) {
    			if(indexOfOpeningParenthesis < indexOfOpeningSquareBracket) {
    				openingParenthesisBeforeSquareBracket = true;
    			}
    			else if(indexOfOpeningSquareBracket < indexOfOpeningParenthesis) {
    				openingSquareBracketBeforeParenthesis = true;
    			}
    		}
    		else if(indexOfOpeningParenthesis != -1 && indexOfOpeningSquareBracket == -1) {
    			openingParenthesisBeforeSquareBracket = true;
    		}
    		else if(indexOfOpeningParenthesis == -1 && indexOfOpeningSquareBracket != -1) {
    			openingSquareBracketBeforeParenthesis = true;
    		}
    		if(variableDeclarationMap.containsKey(arg)) {
    			Set<VariableDeclaration> variableDeclarations = variableDeclarationMap.get(arg);
    			for(VariableDeclaration variableDeclaration : variableDeclarations) {
    				if(variableDeclaration.getScope().subsumes(this.getLocationInfo())) {
    					//a variable destructured from an object pattern carries the type of the whole pattern, not its own,
    					//i.e., status in function NextClassModal({ nextClass, status }: NextClassModalProps)
    					inferredArgumentTypes.add(variableDeclaration.getType() != null && !variableDeclaration.isDestructuredFromObjectPattern() ? variableDeclaration.getType() : null);
    					break;
    				}
    			}
    		}
    		else if((parentFieldDeclarationMap != null && parentFieldDeclarationMap.containsKey(arg)) ||
    				(childFieldDeclarationMap != null && childFieldDeclarationMap.containsKey(arg))) {
    			boolean variableDeclarationFound = false;
    			if(parentFieldDeclarationMap != null && parentFieldDeclarationMap.containsKey(arg)) {
	    			VariableDeclaration variableDeclaration = parentFieldDeclarationMap.get(arg);
	    			if(variableDeclaration.getScope().subsumes(this.getLocationInfo())) {
						inferredArgumentTypes.add(variableDeclaration.getType() != null ? variableDeclaration.getType() : null);
						variableDeclarationFound = true;
					}
    			}
    			if(!variableDeclarationFound && childFieldDeclarationMap != null && childFieldDeclarationMap.containsKey(arg)) {
    				VariableDeclaration variableDeclaration = childFieldDeclarationMap.get(arg);
        			if(variableDeclaration.getScope().subsumes(this.getLocationInfo())) {
    					inferredArgumentTypes.add(variableDeclaration.getType() != null ? variableDeclaration.getType() : null);
    				}
    			}
    		}
    		else if(arg.startsWith("\"") && arg.endsWith("\"")) {
    			//the string and bool keywords of C# name the types of its literals, i.e., GetBooleanConfigValue(Keys.DONT_SHOW_ON_LOAD, false) calls GetBooleanConfigValue(string name, bool defaultValue)
    			if(LANG.equals(Constants.TYPESCRIPT) || LANG.equals(Constants.CSHARP)) {
    				inferredArgumentTypes.add(UMLType.syntheticType("string", LANG));
    			}
    			else {
    				inferredArgumentTypes.add(UMLType.syntheticType("String", LANG));
    			}
    		}
    		//a Rust slice literal with elements of unknown type, i.e., &[] in lex_file(contents, &[], &[], false)
    		else if(LANG.equals(Constants.RUST) && arg.startsWith("&[") && arg.endsWith("]")) {
    			inferredArgumentTypes.add(UMLType.syntheticType(RUST_SLICE_LITERAL_TYPE, LANG));
    		}
    		else if(StringDistance.isNumeric(arg)) {
    			inferredArgumentTypes.add(UMLType.syntheticType("int", LANG));
    		}
    		else if(arg.startsWith("\'") && arg.endsWith("\'")) {
    			if(LANG.equals(Constants.TYPESCRIPT)) {
    				inferredArgumentTypes.add(UMLType.syntheticType("string", LANG));
    			}
    			else {
    				inferredArgumentTypes.add(UMLType.syntheticType("char", LANG));
    			}
    		}
    		else if(arg.endsWith(".class")) {
    			inferredArgumentTypes.add(UMLType.syntheticType("Class", LANG));
    		}
    		//the boolean type of C# and C/C++ is bool, i.e., cellBitMasks.hammingDistanceToId(bytesList, m, true, currentRotation) calls hammingDistanceToId(const Mat& bytesList, int id, bool allRotations, int& rotation) (opencv 37f3c753)
    		else if(arg.equals(LANG.TRUE) || arg.equals(LANG.FALSE)) {
    			inferredArgumentTypes.add(UMLType.syntheticType(LANG.equals(Constants.CSHARP) || LANG.equals(Constants.CPP) ? "bool" : "boolean", LANG));
    		}
    		else if(arg.startsWith("new ") && arg.contains("(") && openingParenthesisBeforeSquareBracket) {
    			String type = arg.substring(4, arg.indexOf("("));
    			inferredArgumentTypes.add(UMLType.syntheticType(type, LANG));
    		}
    		else if(arg.startsWith("new ") && arg.contains("[") && openingSquareBracketBeforeParenthesis) {
    			String type = arg.substring(4, arg.indexOf("["));
    			for(int i=0; i<arg.length(); i++) {
    				if(arg.charAt(i) == '[') {
    					type = type + "[]";
    				}
    				else if(arg.charAt(i) == '\n' || arg.charAt(i) == '{') {
    					break;
    				}
    			}
    			inferredArgumentTypes.add(UMLType.syntheticType(type, LANG));
    		}
    		else if(indexOfOpeningParenthesis == 0 && arg.contains(")") && !arg.contains(LANG.LAMBDA_ARROW) && !arg.contains(LANG.METHOD_REFERENCE) && arg.indexOf(")") < arg.length() - 1) {
    			String cast = arg.substring(indexOfOpeningParenthesis + 1, arg.indexOf(")"));
    			if(cast.charAt(0) != '(') {
    				inferredArgumentTypes.add(UMLType.syntheticType(cast, LANG));
    			}
    			else {
    				inferredArgumentTypes.add(null);
    			}
    		}
    		else if(arg.endsWith(".getClassLoader()")) {
    			inferredArgumentTypes.add(UMLType.syntheticType("ClassLoader", LANG));
    		}
    		else if(arg.contains(LANG.STRING_CONCATENATION) && !containsMethodSignatureOfAnonymousClass(arg, LANG)) {
    			String[] tokens = SPLIT_CONCAT_STRING_PATTERN.split(arg);
    			if(tokens[0].startsWith("\"") && tokens[0].endsWith("\"")) {
    				inferredArgumentTypes.add(UMLType.syntheticType("String", LANG));
    			}
    			else {
    				inferredArgumentTypes.add(null);
    			}
    		}
    		else if(arg.contains("[") && openingSquareBracketBeforeParenthesis && arg.lastIndexOf("]") == arg.length() -1) {
    			//array access
    			String arrayVariable = arg.substring(0, indexOfOpeningSquareBracket);
    			if(variableDeclarationMap.containsKey(arrayVariable)) {
        			Set<VariableDeclaration> variableDeclarations = variableDeclarationMap.get(arrayVariable);
        			for(VariableDeclaration variableDeclaration : variableDeclarations) {
        				if(variableDeclaration.getScope().subsumes(this.getLocationInfo())) {
        					UMLType elementType = variableDeclaration.getType() != null ? UMLType.syntheticType(variableDeclaration.getType().getClassType(), LANG) : null;
        					inferredArgumentTypes.add(elementType);
        					break;
        				}
        			}
        		}
        		else if((parentFieldDeclarationMap != null && parentFieldDeclarationMap.containsKey(arrayVariable)) ||
        				(childFieldDeclarationMap != null && childFieldDeclarationMap.containsKey(arrayVariable))) {
        			boolean variableDeclarationFound = false;
        			if(parentFieldDeclarationMap != null && parentFieldDeclarationMap.containsKey(arrayVariable)) {
    	    			VariableDeclaration variableDeclaration = parentFieldDeclarationMap.get(arrayVariable);
    	    			if(variableDeclaration.getScope().subsumes(this.getLocationInfo())) {
    	    				UMLType elementType = variableDeclaration.getType() != null ? UMLType.syntheticType(variableDeclaration.getType().getClassType(), LANG) : null;
        					inferredArgumentTypes.add(elementType);
    						variableDeclarationFound = true;
    					}
        			}
        			if(!variableDeclarationFound && childFieldDeclarationMap != null && childFieldDeclarationMap.containsKey(arrayVariable)) {
        				VariableDeclaration variableDeclaration = childFieldDeclarationMap.get(arrayVariable);
            			if(variableDeclaration.getScope().subsumes(this.getLocationInfo())) {
            				UMLType elementType = variableDeclaration.getType() != null ? UMLType.syntheticType(variableDeclaration.getType().getClassType(), LANG) : null;
        					inferredArgumentTypes.add(elementType);
        				}
        			}
        		}
    		}
    		else {
    			String numberType = handleNumber(arg);
    			if(numberType != null) {
    				inferredArgumentTypes.add(UMLType.syntheticType(numberType, LANG));
    			}
    			else {
    				UMLType returnType = null;
    				if(classDiff != null) {
    					for(UMLOperation originalClassOperation : classDiff.getOriginalClass().getOperations()) {
    						if(arg.startsWith(originalClassOperation.getName() + "(") && originalClassOperation.getReturnParameter() != null &&
    								!originalClassOperation.getReturnParameter().getType().getClassType().equals("void")) {
    							returnType = originalClassOperation.getReturnParameter().getType();
    							break;
    						}
    					}
    				}
    				inferredArgumentTypes.add(returnType);
    			}
    		}
    	}
    	int i=0;
    	int originalExactlyMatchingArguments = 0;
    	int parametersWithDefaultValue = 0;
    	List<UMLParameter> parameters = operation.getParametersWithoutReturnType();
    	List<UMLParameter> positionalParameters = positionalParameters(parameters);
    	for(UMLParameter parameter : positionalParameters) {
    		// handle parameters with a default value, and the optional TypeScript parameters, i.e., this.peekPoll(this._peekRoom) calls peekPoll(peekRoom: Room, token?: string) (matrix-js-sdk 17dc1bda)
    		if(parameter.getVariableDeclaration().getInitializer() != null || parameter.getVariableDeclaration().isOptionalParameter()) {
    			parametersWithDefaultValue++;
    			continue;
    		}
    		UMLType parameterType = parameter.getType();
    		if(inferredArgumentTypes.size() > i && inferredArgumentTypes.get(i) != null) {
    			if(exactlyMatchingArgumentType(parameterType, inferredArgumentTypes.get(i))) {
    				originalExactlyMatchingArguments++;
    			}
    			if(!parameterType.getClassType().equals(inferredArgumentTypes.get(i).toString()) &&
    					!parameterType.toString().equals(inferredArgumentTypes.get(i).toString()) &&
    					!compatibleTypes(parameter, inferredArgumentTypes.get(i), classDiff, modelDiff) &&
    					!templateParameterType(parameterType, operation)) {
    				return false;
    			}
    		}
    		i++;
    	}
    	UMLType lastInferredArgumentType = inferredArgumentTypes.size() > 0 ? inferredArgumentTypes.get(inferredArgumentTypes.size()-1) : null;
		List<UMLType> parameterTypeList = operation.getParameterTypeList();
		if(positionalParameters.size() < parameters.size()) {
			parameterTypeList = new ArrayList<UMLType>();
			for(UMLParameter parameter : positionalParameters) {
				parameterTypeList.add(parameter.getType());
			}
		}
		boolean result = this.numberOfArguments == parameterTypeList.size() ||
				(parametersWithDefaultValue > 0 && this.numberOfArguments + parametersWithDefaultValue >= parameterTypeList.size()) ||
				(PathFileUtils.isJavaScriptFile(getLocationInfo().getFilePath()) && this.numberOfArguments + parametersWithDefaultValue == parameterTypeList.size() - 1) ||
				varArgsMatch(operation, lastInferredArgumentType, parameterTypeList);
		if(result && classDiff != null) {
			for(UMLOperation addedOperation : classDiff.getAddedOperations()) {
				if(!addedOperation.equals(operation) && addedOperation.getName().equals(operationName) && addedOperation.getParameterDeclarationList().size() == operation.getParameterDeclarationList().size()) {
					int j = 0;
					int exactlyMatchingArguments = 0;
					for(UMLParameter parameter : addedOperation.getParametersWithoutReturnType()) {
						UMLType parameterType = parameter.getType();
						if(inferredArgumentTypes.size() > j && inferredArgumentTypes.get(j) != null) {
							if(exactlyMatchingArgumentType(parameterType, inferredArgumentTypes.get(j))) {
								exactlyMatchingArguments++;
							}
						}
						j++;
					}
					if(exactlyMatchingArguments > originalExactlyMatchingArguments) {
						return false;
					}
				}
			}
			if(modelDiff != null) {
				for(Refactoring r : modelDiff.getDetectedRefactorings()) {
					if(r instanceof ExtractOperationRefactoring) {
						ExtractOperationRefactoring extract = (ExtractOperationRefactoring)r;
						VariableDeclarationContainer addedOperation = extract.getExtractedOperation();
						if(!addedOperation.equals(operation) && addedOperation.getName().equals(operationName) && addedOperation.getParameterDeclarationList().size() == operation.getParameterDeclarationList().size()) {
							int j = 0;
							int exactlyMatchingArguments = 0;
							for(UMLParameter parameter : addedOperation.getParametersWithoutReturnType()) {
								UMLType parameterType = parameter.getType();
								if(inferredArgumentTypes.size() > j && inferredArgumentTypes.get(j) != null) {
									if(exactlyMatchingArgumentType(parameterType, inferredArgumentTypes.get(j))) {
										exactlyMatchingArguments++;
									}
								}
								j++;
							}
							if(exactlyMatchingArguments > originalExactlyMatchingArguments) {
								return false;
							}
						}
					}
				}
			}
		}
		if(result && operation instanceof UMLOperation op && op.isStatic()) {
			if(expression != null) {
				if(callerOperation instanceof UMLOperation callerOp) {
					for(UMLImport imp : callerOp.getNestedImports()) {
						if(imp.getAlias().isPresent() && expression.equals(imp.getAlias().get()) && importMatch(imp, operation)) {
							return true;
						}
						if(importMatch(imp, operation)) {
							return true;
						}
					}
				}
				//Self names the type of a Rust impl, i.e., Self::parse(text) calls the associated function parse of the type implemented
				boolean rustSelfType = LANG.equals(Constants.RUST) && expression.equals("Self") && callerOperation.getClassName().equals(operation.getClassName());
				return operation.getClassName().endsWith("." + expression) || operation.getClassName().equals(expression) || expression.equals(LANG.THIS) || rustSelfType;
			}
			else if(classDiff != null) {
				if(classDiff.getNextClass().importsType(operation.getClassName() + "." + operationName)) {
					return true;
				}
				if(classDiff.getNextClass().getSuperclass() != null && modelDiff != null) {
					UMLClassBaseDiff superClassDiff = modelDiff.getUMLClassDiff(classDiff.getNextClass().getSuperclass());
					if(superClassDiff != null && superClassDiff.getNextClass().importsType(operation.getClassName())) {
						return true;
					}
				}
				return callerOperation.getClassName().equals(operation.getClassName()) || callerOperation.getClassName().startsWith(operation.getClassName());
			}
		}
		if(this.directMethodPassing) {
			return true;
		}
		return result;
	}

	private static boolean moduleFunction(VariableDeclarationContainer operation, UMLModelDiff modelDiff) {
		if(modelDiff == null || !(operation instanceof UMLOperation) || !PathFileUtils.isTypeScriptFile(operation.getLocationInfo().getFilePath())) {
			return false;
		}
		UMLAbstractClass childClass = modelDiff.findClassInChildModel(operation.getClassName());
		UMLAbstractClass parentClass = modelDiff.findClassInParentModel(operation.getClassName());
		return (childClass instanceof UMLClass class2 && class2.isModule() && class2.getOperations().contains(operation)) ||
				(parentClass instanceof UMLClass class1 && class1.isModule() && class1.getOperations().contains(operation));
	}

	private static boolean returnsType(UMLAbstractClass umlClass, String methodName, UMLType returnType) {
		if(umlClass != null) {
			for(UMLOperation op : umlClass.getOperations()) {
				if(op.getName().equals(methodName) && op.getReturnParameter() != null && op.getReturnParameter().getType().equals(returnType)) {
					return true;
				}
			}
		}
		return false;
	}

	//the function f of ReturnType<typeof f> is declared in the file of the type, or imported by it, not necessarily in the class of the class diff,
	//i.e., pairs: ReturnType<typeof textPairs> with textPairs imported from ./plans.js (uwazi 5a33259d)
	private static boolean typeofFunctionReturnsType(String functionName, UMLType type, UMLType returnType, UMLModelDiff modelDiff) {
		if(type.getLocationInfo() == null) {
			return false;
		}
		String filePath = type.getLocationInfo().getFilePath();
		return typeofFunctionReturnsType(functionName, filePath, returnType, modelDiff::getChildModuleClass) ||
				typeofFunctionReturnsType(functionName, filePath, returnType, modelDiff::getParentModuleClass);
	}

	private static boolean typeofFunctionReturnsType(String functionName, String filePath, UMLType returnType, Function<String, UMLClass> moduleClassOfFile) {
		UMLClass moduleClass = moduleClassOfFile.apply(filePath);
		if(moduleClass == null) {
			return false;
		}
		if(returnsType(moduleClass, functionName, returnType)) {
			return true;
		}
		for(UMLImport imp : moduleClass.getImportedTypes()) {
			String importName = imp.getName();
			if(importName.endsWith("." + functionName)) {
				String source = importName.substring(0, importName.length() - functionName.length() - 1);
				for(String importedFile : importedFilePaths(filePath, source)) {
					if(returnsType(moduleClassOfFile.apply(importedFile), functionName, returnType)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	//the files a relative import source may refer to, i.e., ./plans.js imported by app/x/apply.ts -> app/x/plans.ts
	private static List<String> importedFilePaths(String importingFilePath, String source) {
		List<String> paths = new ArrayList<String>();
		if(!source.startsWith(".")) {
			return paths;
		}
		String folder = importingFilePath.contains("/") ? importingFilePath.substring(0, importingFilePath.lastIndexOf("/") + 1) : "";
		String path = Paths.get(folder + source).normalize().toString().replace('\\', '/');
		String base = path.replaceFirst("\\.(m?js|jsx|ts|tsx)$", "");
		for(String extension : List.of(".ts", ".tsx", ".js", ".jsx", "/index.ts", "/index.tsx", "/index.js", "/index.jsx")) {
			paths.add(base + extension);
		}
		return paths;
	}

	private static boolean importedByCallerFile(VariableDeclarationContainer operation, VariableDeclarationContainer callerOperation, UMLModelDiff modelDiff) {
		String filePath = callerOperation.getLocationInfo().getFilePath();
		String importedName = operation.getClassName() + "." + operation.getName();
		for(UMLClass moduleClass : Arrays.asList(modelDiff.getParentModuleClass(filePath), modelDiff.getChildModuleClass(filePath))) {
			if(moduleClass != null) {
				for(UMLImport imp : moduleClass.getImportedTypes()) {
					if(imp.getName().equals(importedName) || imp.getName().endsWith("/" + importedName)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static boolean importMatch(UMLImport imp, VariableDeclarationContainer operation) {
		if(operation.getClassName().endsWith(".__module__")) {
			String classNameWithoutModule = operation.getClassName().substring(0, operation.getClassName().indexOf(".__module__"));
			if(imp.getName().endsWith("." + classNameWithoutModule)) {
				return true;
			}
		}
		else if(imp.getName().endsWith("." + operation.getClassName())) {
			return true;
		}
		return false;
	}

	private static boolean exactlyMatchingArgumentType(UMLType parameterType, UMLType argumentType) {
		return parameterType.getClassType().equals(argumentType.toString()) || parameterType.toString().equals(argumentType.toString())
				|| parameterType.toString().equals(argumentType.toString() + "&") || parameterType.toString().equals("const " + argumentType.toString() + "&") || parameterType.toString().equals("const " + argumentType.toString())
				|| argumentType.toString().equals(parameterType.toString() + "&") || argumentType.toString().equals("const " + parameterType.toString() + "&") || argumentType.toString().equals("const " + parameterType.toString());
	}

	private static String handleNumber(String argument) {
		try {
		    Integer.parseInt(argument);
		    return "int";
		} catch (NumberFormatException e) {}
		try {
		    Long.parseLong(argument);
		    return "long";
		} catch (NumberFormatException e) {}
		try {
		    Float.parseFloat(argument);
		    return "float";
		} catch (NumberFormatException e) {}
		try {
		    Double.parseDouble(argument);
		    return "double";
		} catch (NumberFormatException e) {}
		return null;
	}

    public static boolean compatibleTypes(UMLParameter parameter, UMLType type, UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff) {
    	//the annotation of a Python parameter is not checked, and does not separate overloaded functions, so any argument is compatible with it,
    	//i.e., settings: Annotated[Settings, Depends(get_settings)] passed to def _database_url(settings: Settings)
    	if(PathFileUtils.isPythonFile(parameter.getVariableDeclaration().getLocationInfo().getFilePath())) {
    		return true;
    	}
    	UMLType parameterType = parameter.getType();
    	boolean varargsParameter = parameter.isVarargs();
		return compatibleTypes(parameterType, type, classDiff, modelDiff, varargsParameter);
    }

	private static String withoutTemplateArguments(String name) {
		if(!name.endsWith(">")) {
			return name;
		}
		int depth = 0;
		for(int i=name.length()-1; i>0; i--) {
			char c = name.charAt(i);
			if(c == '>') {
				depth++;
			}
			else if(c == '<') {
				depth--;
				if(depth == 0) {
					return name.substring(0, i);
				}
			}
		}
		return name;
	}

	//a C/C++ parameter typed by a template parameter of the function, with its qualifiers and pointer or reference operators, deduced from any argument,
	//i.e., const T* x of template <typename SQRT_T, typename T> int magnitude(const T* x, ...) called with const float* x (opencv 547cef4e)
	private static boolean templateParameterType(UMLType parameterType, VariableDeclarationContainer operation) {
		if(!(operation instanceof UMLOperation umlOperation) || umlOperation.getTypeParameters().isEmpty()) {
			return false;
		}
		String baseType = parameterType.toString().replaceAll("\\b(const|volatile)\\b", "").replaceAll("[*&\\s]", "");
		for(UMLTypeParameter typeParameter : umlOperation.getTypeParameters()) {
			if(typeParameter.getName().equals(baseType)) {
				return true;
			}
		}
		return false;
	}

	public static boolean compatibleTypes(UMLType parameterType, UMLType type, UMLAbstractClassDiff classDiff,
			UMLModelDiff modelDiff, boolean varargsParameter) {
		String type1 = parameterType.toString();
    	String type2 = type.toString();
    	if(type.isInferred() || parameterType.isInferred())
    		return true;
    	if(parameterType.getClassType().length() == 1) {
    		return true;
    	}
    	if(parameterType.toString().equals(type.toString() + "&") || parameterType.toString().equals("const " + type.toString() + "&") || parameterType.toString().equals("const " + type.toString())) {
    		return true;
    	}
    	if(type.toString().equals(parameterType.toString() + "&") || type.toString().equals("const " + parameterType.toString() + "&") || type.toString().equals("const " + parameterType.toString())) {
    		return true;
    	}
    	if(type1.startsWith("int") && type2.startsWith("int")) {
    		return true;
    	}
    	//a C/C++ object pointer converts implicitly to a void pointer, i.e., set_uniq(&set->gen, set) calls set_uniq(set_rand_t *gen, const void *ptr) with set_t *set (zlib 40d05192)
    	if(type1.replaceAll("\\b(const|volatile)\\b|\\s", "").equals("void*") && type2.endsWith("*")) {
    		return true;
    	}
    	if(type.getLANG() == Constants.RUST && compatibleRustTypes(type1, type2)) {
    		return true;
    	}
    	if(collectionMatch(parameterType, type))
    		return true;
    	if(type1.equals("Throwable") && type2.endsWith("Exception"))
    		return true;
    	if(type1.equals("Exception") && type2.endsWith("Exception"))
    		return true;
    	if(type1.equals("Statement") && type2.equals("Fail"))
    		return true;
    	if(type1.equals("CharSequence") && type2.equals("String"))
    		return true;
    	else if(type2.equals("CharSequence") && type1.equals("String"))
    		return true;
    	if(isPrimitiveType(type1) && isPrimitiveType(type2)) {
            if(isWideningPrimitiveConversion(type2, type1))
                return true;
            else if(isNarrowingPrimitiveConversion(type2, type1))
                return true;
    	}
    	else if(isPrimitiveType(type1) && !isPrimitiveType(type2)) {
    		if(PRIMITIVE_WRAPPER_CLASS_MAP.get(type1).equals(type2))
    			return true;
    	}
    	else if(isPrimitiveType(type2) && !isPrimitiveType(type1)) {
    		if(PRIMITIVE_WRAPPER_CLASS_MAP.get(type2).equals(type1))
    			return true;
    	}
    	//https://docs.oracle.com/javase/specs/jls/se7/html/jls-10.html
    	//The direct superclass of an array type is Object
    	if(type.getArrayDimension() > 0 && type1.equals("Object")) {
    		return true;
    	}
		if(type.getClassType().equals("ReturnType") && type.getTypeArguments().size() > 0) {
			UMLType typeArgument = type.getTypeArguments().get(0);
			if(typeArgument.getClassType().startsWith("typeof ")) {
				String methodName = typeArgument.getClassType().substring("typeof ".length(), typeArgument.getClassType().length());
				if(classDiff != null && returnsType(classDiff.getNextClass(), methodName, parameterType)) {
					return true;
				}
				if(modelDiff != null && typeofFunctionReturnsType(methodName, type, parameterType, modelDiff)) {
					return true;
				}
			}
		}
		if(modelDiff != null) {
	    	UMLAbstractClass subClassInParentModel = modelDiff.findClassInParentModel(type2);
	    	if(!varargsParameter && subClassInParentModel instanceof UMLClass) {
	    		UMLClass subClass = (UMLClass)subClassInParentModel;
	    		if(subClass.getSuperclass() != null) {
	    			if(subClass.getSuperclass().equalClassType(parameterType))
	    				return true;
	    		}
				for(UMLType implementedInterface : subClass.getImplementedInterfaces()) {
	    			if(implementedInterface.equalClassType(parameterType))
	    				return true;
	    		}
	    	}
	    	UMLAbstractClass subClassInChildModel = modelDiff.findClassInChildModel(type2);
	    	if(!varargsParameter && subClassInChildModel instanceof UMLClass) {
	    		UMLClass subClass = (UMLClass)subClassInChildModel;
	    		if(subClass.getSuperclass() != null) {
	    			if(subClass.getSuperclass().equalClassType(parameterType))
	    				return true;
	    		}
				for(UMLType implementedInterface : subClass.getImplementedInterfaces()) {
	    			if(implementedInterface.equalClassType(parameterType))
	    				return true;
	    		}
	    	}
	    	UMLAbstractClass classInParentModel = modelDiff.findClassInParentModel(type1);
	    	if(classInParentModel != null && classInParentModel instanceof UMLClass umlClass && umlClass.isTypeAlias()) {
	    		return true;
	    	}
	    	UMLAbstractClass classInChildModel = modelDiff.findClassInChildModel(type1);
	    	if(classInChildModel != null && classInChildModel instanceof UMLClass umlClass && umlClass.isTypeAlias()) {
	    		return true;
	    	}
	    	if(modelDiff.isTypeAliasInParentModel(type1) || modelDiff.isTypeAliasInChildModel(type1)) {
	    		return true;
	    	}
    	}
    	//Kotlin Any is the root of the class hierarchy, like Java Object
    	if(!varargsParameter && (type1.endsWith("Object") || parameterType.getClassType().equals("Any")) && !type2.endsWith("Object"))
    		return true;
    	if(varargsParameter && type1.endsWith("Object[]") && (type2.equals("Throwable") || type2.endsWith("Exception") || isPrimitiveType(type2) || type2.equals("String")))
    		return true;
    	if(parameterType.equalsWithSubType(type))
    		return true;
    	if(parameterType.isParameterized() && type.isParameterized() &&
    			parameterType.getClassType().equals(type.getClassType()))
    		return true;
    	if(modelDiff != null && modelDiff.isSubclassOf(type.getClassType(), parameterType.getClassType())) {
    		return true;
    	}
    	// the super type is available in the modelDiff, but not the subclass type
    	UMLClassBaseDiff subclassDiff = getUMLClassDiff(modelDiff, type);
    	UMLClassBaseDiff superclassDiff = getUMLClassDiff(modelDiff, parameterType);
    	if(superclassDiff != null && subclassDiff == null) {
    		return true;
    	}
    	//two types imported from the same package might be related, although their hierarchy is not in the model, i.e., isAddedInAnonymousClass(AbstractCodeFragment newStatement, ...)
    	//called with CompositeStatementObject composite, both imported from gr.uom.java.xmi.decomposition (code-tracker 6969d61a), or in the partial models created by CodeTracker
    	if(classDiff != null) {
    		List<UMLImport> imports = classDiff.getNextClass().getImportedTypes();
			String qualifiedType1Prefix = null;
			String qualifiedType2Prefix = null;
			for(UMLImport umlImport : imports) {
				if(umlImport.getName().endsWith("." + type1)) {
					qualifiedType1Prefix = umlImport.getName().substring(0, umlImport.getName().indexOf("." + type1));
				}
				if(umlImport.getName().endsWith("." + type2)) {
					qualifiedType2Prefix = umlImport.getName().substring(0, umlImport.getName().indexOf("." + type2));
				}
			}
			if(qualifiedType1Prefix != null && qualifiedType2Prefix != null && qualifiedType1Prefix.equals(qualifiedType2Prefix)) {
				return true;
			}
    	}
    	return false;
	}

	//the argument types, which Rust converts implicitly to the type of the parameter; the literals have the types String, int, float, double and boolean
	private static boolean compatibleRustTypes(String parameterType, String type) {
		String type1 = RUST_LIFETIME_PATTERN.matcher(parameterType).replaceAll("");
		String type2 = RUST_LIFETIME_PATTERN.matcher(type).replaceAll("");
		//a reference to a vector or a string converts to a slice, i.e., &mut Vec<VarId> passed to &mut [VarId], and &String passed to &str
		String slice = type2.replaceFirst("^(&(?:mut )?)Vec<(.*)>$", "$1[$2]").replaceFirst("^(&(?:mut )?)String$", "$1str");
		//the same type with other lifetimes, i.e., &'a StateWorkingSet passed to &StateWorkingSet, or CompletionSite<'a> passed to CompletionSite
		if(type1.equals(type2) || type1.equals(slice)) {
			return true;
		}
		//a mutable reference converts to a shared one, but not the reverse, i.e., &mut Stack passed to &Stack
		if(type1.equals(type2.replaceFirst("^&mut ", "&")) || type1.equals(slice.replaceFirst("^&mut ", "&"))) {
			return true;
		}
		//an impl Trait parameter is an anonymous type parameter, i.e., "text" passed to impl Into<String>
		if(type1.replaceFirst("^&(mut )?\\(?", "").startsWith("impl ")) {
			return true;
		}
		return switch(type2) {
			case "String" -> type1.equals("&str");
			case "boolean" -> type1.equals("bool");
			//i.e., &[] passed to additional_whitespace: &[u8]
			case RUST_SLICE_LITERAL_TYPE -> type1.startsWith("&[");
			case "int", "long" -> RUST_INTEGER_TYPES.contains(type1);
			case "float", "double" -> type1.equals("f32") || type1.equals("f64");
			default -> false;
		};
	}

	private static boolean collectionMatch(UMLType parameterType, UMLType type) {
		if(parameterType.getClassType().equals("Iterable") || parameterType.getClassType().equals("Collection") ||
				parameterType.getClassType().equals("List") || parameterType.getClassType().equals("Set")) {
			if(type.getClassType().endsWith("List") || type.getClassType().endsWith("Set") || type.getClassType().endsWith("Collection")) {
				if(parameterType.getTypeArguments().equals(type.getTypeArguments()) || type.getTypeArguments().isEmpty()) {
					return true;
				}
				if(parameterType.getTypeArguments().size() == 1) {
					UMLType typeArgument = parameterType.getTypeArguments().get(0);
					if(typeArgument.toString().length() == 1 && Character.isUpperCase(typeArgument.toString().charAt(0))) {
						return true;
					}
					if(type.getTypeArguments().size() == 1) {
						UMLType typeArgument2 = type.getTypeArguments().get(0);
						if(typeArgument2.getClassType().equals(typeArgument.getClassType())) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

    private static boolean isWideningPrimitiveConversion(String type1, String type2) {
        return PRIMITIVE_TYPE_WIDENING_MAP.containsKey(type1) && PRIMITIVE_TYPE_WIDENING_MAP.get(type1).contains(type2);
    }

    private static boolean isNarrowingPrimitiveConversion(String type1, String type2) {
        return PRIMITIVE_TYPE_NARROWING_MAP.containsKey(type1) && PRIMITIVE_TYPE_NARROWING_MAP.get(type1).contains(type2);
    }

    private static boolean isPrimitiveType(String argumentTypeClassName) {
        return PRIMITIVE_TYPE_LIST.contains(argumentTypeClassName);
    }

    private static UMLClassBaseDiff getUMLClassDiff(UMLModelDiff modelDiff, UMLType type) {
    	UMLClassBaseDiff classDiff = null;
    	if(modelDiff != null) {
    		classDiff = modelDiff.getUMLClassDiff(type.getClassType());
    		if(classDiff == null) {
    			classDiff = modelDiff.getUMLClassDiff(type);
    		}
    	}
		return classDiff;
    }

    private boolean varArgsMatch(VariableDeclarationContainer operation, UMLType lastInferredArgumentType, List<UMLType> parameterTypeList) {
		//0 varargs arguments passed
		if(this.numberOfArguments == operation.getNumberOfNonVarargsParameters()) {
			return true;
		}
		//>=1 varargs arguments passed
		if(operation.hasVarargsParameter() && this.numberOfArguments > operation.getNumberOfNonVarargsParameters()) {
			UMLType lastParameterType = parameterTypeList.get(parameterTypeList.size()-1);
			if(lastParameterType.equals(lastInferredArgumentType)) {
				return true;
			}
			if(lastInferredArgumentType != null && lastParameterType.getClassType().equals(lastInferredArgumentType.getClassType())) {
				return true;
			}
			List<UMLParameter> params = operation.getParametersWithoutReturnType();
			if(lastInferredArgumentType != null && compatibleTypes(params.get(params.size()-1), lastInferredArgumentType, null, null)) {
				return true;
			}
		}
		return false;
    }

    public boolean compatibleExpression(OperationInvocation other) {
    	if(this.expression != null && other.expression != null) {
    		if(this.expression.startsWith("new ") && !other.expression.startsWith("new "))
    			return false;
    		if(!this.expression.startsWith("new ") && other.expression.startsWith("new "))
    			return false;
    	}
    	if(this.expression != null && this.expression.startsWith("new ") && other.expression == null)
    		return false;
    	if(other.expression != null && other.expression.startsWith("new ") && this.expression == null)
    		return false;
    	if(this.subExpressions.size() > 1 || other.subExpressions.size() > 1) {
    		Set<String> intersection = subExpressionIntersection(other);
    		int thisUnmatchedSubExpressions = this.subExpressions().size() - intersection.size();
    		int otherUnmatchedSubExpressions = other.subExpressions().size() - intersection.size();
    		if(thisUnmatchedSubExpressions > intersection.size() || otherUnmatchedSubExpressions > intersection.size())
    			return false;
    	}
    	return true;
    }

    public Set<String> callChainIntersection(OperationInvocation other) {
    	Set<String> s1 = new LinkedHashSet<String>(this.subExpressions);
    	s1.add(this.actualString());
    	Set<String> s2 = new LinkedHashSet<String>(other.subExpressions);
    	s2.add(other.actualString());

    	Set<String> intersection = new LinkedHashSet<String>(s1);
    	intersection.retainAll(s2);
    	return intersection;
    }

    private Set<String> subExpressionIntersection(OperationInvocation other) {
    	Set<String> subExpressions1 = this.subExpressions();
    	Set<String> subExpressions2 = other.subExpressions();
    	Set<String> intersection = new LinkedHashSet<String>(subExpressions1);
    	intersection.retainAll(subExpressions2);
    	if(subExpressions1.size() == subExpressions2.size()) {
    		Iterator<String> it1 = subExpressions1.iterator();
    		Iterator<String> it2 = subExpressions2.iterator();
    		while(it1.hasNext()) {
    			String subExpression1 = it1.next();
    			String subExpression2 = it2.next();
    			if(!intersection.contains(subExpression1) && differInThisDot(subExpression1, subExpression2)) {
    				intersection.add(subExpression1);
    			}
    		}
    	}
    	return intersection;
    }

	private boolean differInThisDot(String subExpression1, String subExpression2) {
		if(subExpression1.length() < subExpression2.length()) {
			String modified = subExpression1;
			String previousCommonPrefix = "";
			String commonPrefix = null;
			while((commonPrefix = PrefixSuffixUtils.longestCommonPrefix(modified, subExpression2)).length() > previousCommonPrefix.length()) {
				modified = commonPrefix + LANG.THIS_DOT + modified.substring(commonPrefix.length(), modified.length());
				if(modified.equals(subExpression2)) {
					return true;
				}
				previousCommonPrefix = commonPrefix;
			}
		}
		else if(subExpression1.length() > subExpression2.length()) {
			String modified = subExpression2;
			String previousCommonPrefix = "";
			String commonPrefix = null;
			while((commonPrefix = PrefixSuffixUtils.longestCommonPrefix(modified, subExpression1)).length() > previousCommonPrefix.length()) {
				modified = commonPrefix + LANG.THIS_DOT + modified.substring(commonPrefix.length(), modified.length());
				if(modified.equals(subExpression1)) {
					return true;
				}
				previousCommonPrefix = commonPrefix;
			}
		}
		return false;
	}

	private Set<String> subExpressions() {
		Set<String> subExpressions = new LinkedHashSet<String>(this.subExpressions);
		String thisExpression = this.expression;
		if(thisExpression != null) {
			if(thisExpression.contains(".")) {
				int start = 0;
				int indexOfDot = 0;
				while(start < thisExpression.length() && (indexOfDot = thisExpression.indexOf(".", start)) != -1) {
					String subString = thisExpression.substring(start, indexOfDot);
					if(!subExpressions.contains(subString) && !dotInsideArguments(indexOfDot, thisExpression)) {
						subExpressions.add(subString);
					}
					start = indexOfDot+1;
				}
			}
			else if(!subExpressions.contains(thisExpression)) {
				subExpressions.add(thisExpression);
			}
		}
		return subExpressions;
	}

	private static boolean dotInsideArguments(int indexOfDot, String thisExpression) {
		boolean openingParenthesisFound = false;
		for(int i=indexOfDot; i>=0; i--) {
			if(thisExpression.charAt(i) == '(') {
				openingParenthesisFound = true;
				break;
			}
		}
		boolean closingParenthesisFound = false;
		for(int i=indexOfDot; i<thisExpression.length(); i++) {
			if(thisExpression.charAt(i) == ')') {
				closingParenthesisFound = true;
				break;
			}
		}
		return openingParenthesisFound && closingParenthesisFound;
	}

	public double normalizedNameDistance(AbstractCall call) {
		String s1 = getMethodName().toLowerCase();
		String s2 = call.getName().toLowerCase();
		int distance = StringDistance.editDistance(s1, s2);
		double normalized = (double)distance/(double)Math.max(s1.length(), s2.length());
		return normalized;
	}

	public boolean equals(Object o) {
        if(this == o) {
            return true;
        }
        if (o instanceof OperationInvocation) {
        	OperationInvocation invocation = (OperationInvocation)o;
            return methodName.equals(invocation.methodName) &&
                numberOfArguments == invocation.numberOfArguments &&
                (this.expression != null) == (invocation.expression != null);
        }
        else if (o instanceof MethodReference) {
        	MethodReference invocation = (MethodReference)o;
            return methodName.equals(invocation.getMethodName()) &&
                numberOfArguments == invocation.numberOfArguments &&
                (this.expression != null) == (invocation.expression != null);
        }
        return false;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(methodName);
        sb.append("(");
        if(numberOfArguments > 0) {
            for(int i=0; i<numberOfArguments-1; i++)
                sb.append("arg" + i).append(", ");
            sb.append("arg" + (numberOfArguments-1));
        }
        sb.append(")");
        return sb.toString();
    }

    public int hashCode() {
    	if(hashCode == 0) {
    		int result = 17;
    		result = 37*result + expression != null ? 1 : 0;
    		result = 37*result + methodName.hashCode();
    		result = 37*result + numberOfArguments;
    		hashCode = result;
    	}
    	return hashCode;
    }

	public boolean identicalName(AbstractCall call) {
		return getMethodName().equals(call.getName());
	}

	public boolean typeInferenceMatch(UMLOperation operationToBeMatched, Map<String, UMLType> typeInferenceMapFromContext) {
		List<UMLParameter> parameters = operationToBeMatched.getParametersWithoutReturnType();
		if(operationToBeMatched.hasVarargsParameter()) {
			//we expect arguments to be =(parameters-1), or =parameters, or >parameters
			if(arguments().size() < parameters.size()) {
				int i = 0;
				for(String argument : arguments()) {
					if(typeInferenceMapFromContext.containsKey(argument)) {
						UMLType argumentType = typeInferenceMapFromContext.get(argument);
						UMLType paremeterType = parameters.get(i).getType();
						if(!argumentType.equals(paremeterType))
							return false;
					}
					i++;
				}
			}
			else {
				int i = 0;
				for(UMLParameter parameter : parameters) {
					String argument = arguments().get(i);
					if(typeInferenceMapFromContext.containsKey(argument)) {
						UMLType argumentType = typeInferenceMapFromContext.get(argument);
						UMLType paremeterType = parameter.isVarargs() ?
								UMLType.syntheticType(parameter.getType().getClassType(), LANG) :
								parameter.getType();
						if(!argumentType.equals(paremeterType))
							return false;
					}
					i++;
				}
			}
			
		}
		else {
			//we expect an equal number of parameters and arguments
			int i = 0;
			for(String argument : arguments()) {
				if(typeInferenceMapFromContext.containsKey(argument)) {
					UMLType argumentType = typeInferenceMapFromContext.get(argument);
					UMLType paremeterType = parameters.get(i).getType();
					if(!argumentType.equals(paremeterType))
						return false;
				}
				i++;
			}
		}
		return true;
	}

	private int subExpressionsWithStringLiteralArgument() {
		int count = 0;
		for(String subExpression : subExpressions) {
			if(subExpression.contains("(") && subExpression.contains(")")) {
				int startIndex = subExpression.indexOf("(") + 1;
				int endIndex = subExpression.lastIndexOf(")");
				String argument = subExpression.substring(startIndex, endIndex);
				if(isStringLiteral(argument)) {
					count++;
				}
			}
		}
		return count;
	}

	private Set<String> parametersUsedInSubExpressionArguments() {
		List<String> parameterNames = container.getParameterNameList();
		Set<String> matchedParameterNames = new LinkedHashSet<>();
		for(String subExpression : subExpressions) {
			if(subExpression.contains("(") && subExpression.contains(")")) {
				int startIndex = subExpression.indexOf("(") + 1;
				int endIndex = subExpression.lastIndexOf(")");
				String argument = subExpression.substring(startIndex, endIndex);
				if(!argument.isEmpty()) {
					boolean found = false;
					for(String parameterName : parameterNames) {
						if(argument.contains(parameterName)) {
							matchedParameterNames.add(parameterName);
							found = true;
							break;
						}
					}
					if(!found) {
						Map<String, Set<VariableDeclaration>> map = container.variableDeclarationMap();
						for(String variableName : map.keySet()) {
							if(argument.contains(variableName)) {
								Set<VariableDeclaration> variableDeclarations = map.get(variableName);
								for(VariableDeclaration variableDeclaration : variableDeclarations) {
									if(variableDeclaration.getInitializer() != null) {
										for(String parameterName : parameterNames) {
											if(variableDeclaration.getInitializer().getString().contains(parameterName)) {
												matchedParameterNames.add(parameterName);
												found = true;
												break;
											}
										}
										if(found) {
											break;
										}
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
		return matchedParameterNames;
	}

	public boolean identicalWithExpressionCallChainDifference(OperationInvocation other) {
		Set<String> subExpressionIntersection = subExpressionIntersection(other);
		if((identicalName(other) || compatibleName(other, false)) &&
				(equalArguments(other) || equalArgumentsExceptForStringLiterals(other)) &&
				subExpressionIntersection.size() > 0) {
			if(subExpressionIntersection.size() >= this.subExpressions.size() - this.subExpressionsWithStringLiteralArgument() ||
					subExpressionIntersection.size() >= other.subExpressions.size() - other.subExpressionsWithStringLiteralArgument()) {
				return true;
			}
			Set<String> parametersInArguments1 = this.parametersUsedInSubExpressionArguments();
			Set<String> parametersInArguments2 = other.parametersUsedInSubExpressionArguments();
			if(parametersInArguments1.equals(parametersInArguments2)) {
				if(subExpressionIntersection.size() >= this.subExpressions.size() - parametersInArguments1.size() ||
						subExpressionIntersection.size() >= other.subExpressions.size() - parametersInArguments2.size()) {
					return true;
				}
			}
		}
		return false;
	}

	public boolean identicalPipeline(OperationInvocation other) {
		if(this.expression != null && other.expression != null) {
			Matcher m1 = LANG.LAMBDA_ARROW_PATTERN.matcher(this.expression);
			Matcher m2 = LANG.LAMBDA_ARROW_PATTERN.matcher(other.expression);
			List<String> lambdaCalls1 = extractLambdaCalls(m1, this.expression);
			List<String> lambdaCalls2 = extractLambdaCalls(m2, other.expression);
			if(lambdaCalls1.equals(lambdaCalls2) && lambdaCalls1.size() > 0) {
				return true;
			}
		}
		return false;
	}

	private static List<String> extractLambdaCalls(Matcher m, String expression) {
		List<String> lambdaCalls = new ArrayList<String>();
		int start1 = 0;
		while (m.find()) {
		    int start = m.start();
		    String subString = expression.substring(start1, start);
		    if(subString.contains(".")) {
		    	String s = subString.substring(subString.lastIndexOf("."), subString.length());
		    	lambdaCalls.add(s);
		    }
		    start1 = m.end();
		}
		return lambdaCalls;
	}

	public String subExpressionIsCallToSameMethod() {
		for(String expression : subExpressions) {
			if(expression.startsWith(this.getName() + "(")) {
				return expression;
			}
		}
		return null;
	}

	public OperationInvocation(KtFile cu, String sourceFolder, String filePath, KtCallExpression invocation, VariableDeclarationContainer container, String fileContent) {
		super(cu, sourceFolder, filePath, input(invocation), CodeElementType.METHOD_INVOCATION, container);
		KtExpression calleeExpression = invocation.getCalleeExpression();
		if(calleeExpression instanceof KtNameReferenceExpression nameReference) {
			this.methodName = nameReference.getReferencedName();
		}
		else if(calleeExpression instanceof KtLambdaExpression) {
			this.methodName = "lambda";
		}
		else if(calleeExpression instanceof KtCallExpression) {
			//f()() is used to call a function that returns another function
			this.methodName = "";
		}
		else if(calleeExpression instanceof KtParenthesizedExpression parenthesized) {
			KtExpression expr = parenthesized.getExpression();
			if(expr instanceof KtBinaryExpression binaryExpr) {
				KtExpression left = binaryExpr.getLeft();
				KtExpression right = binaryExpr.getRight();
				if(left instanceof KtCallExpression leftCall && right instanceof KtCallExpression rightCall) {
					KtExpression leftCalleeExpression = leftCall.getCalleeExpression();
					KtExpression rightCalleeExpression = rightCall.getCalleeExpression();
					if(leftCalleeExpression instanceof KtNameReferenceExpression leftNameReference &&
							rightCalleeExpression instanceof KtNameReferenceExpression rightNameReference &&
							leftNameReference.getReferencedName().equals(rightNameReference.getReferencedName())) {
						this.methodName = leftNameReference.getReferencedName();
					}
				}
			}
			if(this.methodName == null)
				this.methodName = "";
		}
		else if(calleeExpression instanceof KtStringTemplateExpression templateExpression) {
			this.methodName = "";
		}
		this.numberOfArguments = invocation.getValueArguments().size();
		this.arguments = new ArrayList<String>();
		List<KtTypeProjection> typeArgs = invocation.getTypeArguments();
		for(KtTypeProjection typeArg : typeArgs) {
			addTypeArgument(UMLType.extractTypeObject(cu, sourceFolder, filePath, fileContent, typeArg, 0));
		}
		List<KtValueArgument> args = invocation.getValueArguments();
		for(KtValueArgument argument : args) {
			this.arguments.add(KotlinFlattener.flatten(argument));
		}
		//the receiver of the call is the receiver of the qualified expression the call is selected from, while the first call of a chain has no receiver, i.e., assertThat(x) in assertThat(x).isEqualTo(y)
		if(invocation.getParent() instanceof KtDotQualifiedExpression dotQualifiedExpression && dotQualifiedExpression.getSelectorExpression() == invocation) {
			KtExpression receiver = dotQualifiedExpression.getReceiverExpression();
			if(receiver != null) {
					this.expression = KotlinFlattener.flatten(receiver);
				processExpression(receiver, newSubExpressions());
			}
		}
		else if(invocation.getParent() instanceof KtSafeQualifiedExpression safeQualifiedExpression && safeQualifiedExpression.getSelectorExpression() == invocation) {
			KtExpression receiver = safeQualifiedExpression.getReceiverExpression();
			if(receiver != null) {
					this.expression = KotlinFlattener.flatten(receiver);
				processExpression(receiver, newSubExpressions());
			}
		}
	}

	public OperationInvocation(KtFile cu, String sourceFolder, String filePath, KtDotQualifiedExpression invocation, VariableDeclarationContainer container, String fileContent) {
		super(cu, sourceFolder, filePath, invocation, CodeElementType.METHOD_INVOCATION, container);
		this.methodName = KotlinFlattener.flatten(invocation.getSelectorExpression());
		this.numberOfArguments = 0;
		this.arguments = new ArrayList<String>();
		KtExpression receiver = invocation.getReceiverExpression();
		if(receiver != null) {
			this.expression = KotlinFlattener.flatten(receiver);
			processExpression(receiver, newSubExpressions());
		}
	}

	//a call selected from a receiver is located at the qualified expression, while the first call of a chain is located at itself, i.e., assertThat(x) in assertThat(x).isEqualTo(y)
	private static KtExpression input(KtCallExpression invocation) {
		if(invocation.getParent() instanceof KtDotQualifiedExpression dotQualifiedExpression && dotQualifiedExpression.getSelectorExpression() == invocation)
			return dotQualifiedExpression;
		if(invocation.getParent() instanceof KtSafeQualifiedExpression safeQualifiedExpression && safeQualifiedExpression.getSelectorExpression() == invocation)
			return safeQualifiedExpression;
		return invocation;
	}

	private void processExpression(KtExpression expression, List<String> subExpressions) {
		if(expression instanceof KtDotQualifiedExpression dotQualified && KotlinVisitor.isPackageQualifiedCreation(dotQualified)) {
			//a creation qualified with a package is a single sub-expression, like a Java creation, i.e., leakcanary.updated.HeapAnalyzer(listener)
			subExpressions.add(0, KotlinFlattener.flatten(expression));
		}
		else if(expression instanceof KtDotQualifiedExpression dotQualified) {
			String expressionAsString = KotlinFlattener.flatten(dotQualified.getReceiverExpression());
			String invocationAsString = KotlinFlattener.flatten(expression);
			String suffix = invocationAsString.substring(expressionAsString.length() + 1, invocationAsString.length());
			subExpressions.add(0, suffix);
			processExpression(dotQualified.getReceiverExpression(), subExpressions);
		}
		//the variable starting the chain is not a sub-expression, like in Java, i.e., [putString(FILE_PATH, path), build()] in dataBuilder.putString(FILE_PATH, path).build()
	}

	public OperationInvocation(String sourceFolder, String filePath, Swc4jAstIdent invocation, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, invocation, CodeElementType.METHOD_INVOCATION, container, fileContent);
		this.directMethodPassing = true;
		this.methodName = invocation.getSym();
		this.arguments = new ArrayList<String>();
		this.numberOfArguments = 0;
	}

	public OperationInvocation(String sourceFolder, String filePath, Swc4jAstCallExpr invocation, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, invocation, CodeElementType.METHOD_INVOCATION, container, fileContent);
		processCall(sourceFolder, filePath, invocation.getCallee(), invocation.getArgs(), invocation.getTypeArgs(), fileContent);
	}

	//the call of an optional chain, i.e., foo?.(args), foo?.bar(args) and foo.bar?.(args)
	public OperationInvocation(String sourceFolder, String filePath, Swc4jAstOptChainExpr optChain, Swc4jAstOptCall invocation, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, optChain, CodeElementType.METHOD_INVOCATION, container, fileContent);
		processCall(sourceFolder, filePath, invocation.getCallee(), invocation.getArgs(), invocation.getTypeArgs(), fileContent);
	}

	private void processCall(String sourceFolder, String filePath, ISwc4jAstCallee callee, List<Swc4jAstExprOrSpread> args, Optional<Swc4jAstTsTypeParamInstantiation> typeArgs, String fileContent) {
		if(callee instanceof Swc4jAstCallExpr callExpr) {
			callee = callExpr.getCallee();
		}
		//Function.prototype.call invokes the function with its first argument bound to this, so f.call(thisArg, args) is the call f(args),
		//i.e., opts.exit.call(this, node, parent, ourScope) -> exit(node, parent, scope, this, state) (babel f9480b52),
		//and Function.prototype.apply passes the elements of its second argument, so f.apply(thisArg, [a, b]) is f(a, b) and f.apply(thisArg, args) is f(...args),
		//except a method named call or apply with a primitive literal as first argument, which is no thisArg, i.e., Hooks.call("hotbarDrop", ...) (pf2e d95fafc9)
		String spreadArgument = null;
		if(callee instanceof Swc4jAstMemberExpr memberExpr && memberExpr.getProp() instanceof Swc4jAstIdentName ident &&
				!args.isEmpty() && args.get(0).getSpread().isEmpty() && !primitiveLiteral(args.get(0).getExpr())) {
			if(ident.getSym().equals("call")) {
				callee = memberExpr.getObj();
				args = args.subList(1, args.size());
			}
			else if(ident.getSym().equals("apply") && args.size() <= 2 && (args.size() == 1 || args.get(1).getSpread().isEmpty())) {
				callee = memberExpr.getObj();
				if(args.size() == 1) {
					args = List.of();
				}
				else if(args.get(1).getExpr() instanceof Swc4jAstArrayLit arrayLit) {
					args = arrayLit.getElems().stream().filter(Optional::isPresent).map(Optional::get).toList();
				}
				else {
					spreadArgument = "..." + TypeScriptVisitor.text(fileContent, args.get(1).getExpr());
					args = List.of();
				}
			}
		}
		//the function wrapped in parentheses, type assertions or the expressions of transpiled code is the function,
		//i.e., fn in (fn as any)(args), fn!(args) and (0, fn)(args), and m in (Foo == null ? void 0 : Foo.m)() and (plugins?.m)(args)
		boolean parenthesized = false;
		while(true) {
			if(callee instanceof Swc4jAstParenExpr parenExpr) {
				parenthesized = true;
				callee = parenExpr.getExpr();
			}
			else if(callee instanceof Swc4jAstTsAsExpr asExpr)
				callee = asExpr.getExpr();
			else if(callee instanceof Swc4jAstTsTypeAssertion assertion)
				callee = assertion.getExpr();
			else if(callee instanceof Swc4jAstTsNonNullExpr nonNullExpr)
				callee = nonNullExpr.getExpr();
			else if(callee instanceof Swc4jAstSeqExpr seqExpr && !seqExpr.getExprs().isEmpty())
				callee = seqExpr.getExprs().get(seqExpr.getExprs().size() - 1);
			else if(callee instanceof Swc4jAstOptChainExpr optChain && optChain.getBase() instanceof Swc4jAstMemberExpr memberExpr)
				callee = memberExpr;
			else if(callee instanceof Swc4jAstCondExpr condExpr && nullish(condExpr.getCons()))
				callee = condExpr.getAlt();
			else
				break;
		}
		if(callee instanceof Swc4jAstMemberExpr memberExpr) {
			ISwc4jAstMemberProp prop = memberExpr.getProp();
			if(prop instanceof Swc4jAstPrivateName privateName)
				this.methodName = privateName.getName();
			else if(prop instanceof Swc4jAstIdentName ident)
				this.methodName = ident.getSym();
			else if(prop instanceof Swc4jAstComputedPropName propName)
				this.methodName = TypeScriptVisitor.text(fileContent, propName.getExpr());
			ISwc4jAstExpr receiver = memberExpr.getObj();
			this.expression = TypeScriptVisitor.text(fileContent, receiver);
		}
		else if(callee instanceof Swc4jAstIdent ident) {
			this.methodName = ident.getSym();
		}
		else if(callee instanceof Swc4jAstArrowExpr || callee instanceof Swc4jAstCallExpr) {
			//self-invoking arrow function (also known as an Immediately Invoked Function Expression, or IIFE), and f()!() calling a function returned by a function
			this.methodName = "";
		}
		else if(callee instanceof Swc4jAstImport astImport) {
			Swc4jAstImportPhase phase = astImport.getPhase();
			this.methodName = phase.getName();
		}
		else if(callee instanceof Swc4jAstSuper superCall) {
			this.methodName = "super";
		}
		else if(callee instanceof Swc4jAstSuperPropExpr superPropExpr) {
			ISwc4jAstSuperProp superProp = superPropExpr.getProp();
			String propertyName = null;
			if(superProp instanceof Swc4jAstIdentName ident)
				propertyName = ident.getSym();
			else if(superProp instanceof Swc4jAstComputedPropName propName) {
				propertyName = TypeScriptVisitor.text(fileContent, propName.getExpr());
			}
			//a call of a superclass method has super as its receiver, like in Java, so that it matches the method it calls,
			//i.e., super.cancelSchedule(mute.id) calls cancelSchedule(id) of the superclass Scheduler (yuudachi e00f37b6)
			this.methodName = propertyName;
			this.expression = "super";
		}
		else if(callee instanceof Swc4jAstFnExpr functionExpr) {
			//f()() is used to call a function that returns another function
			this.methodName = "";
		}
		//any other function expression is named by its code, i.e., template.expression`BASE(REF, PROP)[PROP]` in template.expression`BASE(REF, PROP)[PROP]`({ ... }),
		//except in parentheses, i.e., (fn1 || fn2)(args)
		if(this.methodName == null) {
			this.methodName = parenthesized ? "" : TypeScriptVisitor.text(fileContent, callee);
		}
		this.arguments = new ArrayList<String>();
		for(Swc4jAstExprOrSpread arg : args) {
			ISwc4jAstExpr expression = arg.getExpr();
			String s = TypeScriptVisitor.text(fileContent, expression);
			if(arg.getSpread().isPresent()) {
				s = "..." + s;
			}
			this.arguments.add(s);
		}
		if(spreadArgument != null) {
			this.arguments.add(spreadArgument);
		}
		this.numberOfArguments = this.arguments.size();
		if(typeArgs.isPresent()) {
			List<ISwc4jAstTsType> typeArguments = typeArgs.get().getParams();
			for(ISwc4jAstTsType typeArgument : typeArguments) {
				UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeArgument, 0);
				addTypeArgument(type);
			}
		}
	}

	//undefined, null or void 0, i.e., the first branch of Foo == null ? void 0 : Foo.m in transpiled optional chaining
	private static boolean nullish(ISwc4jAstExpr expr) {
		return expr instanceof Swc4jAstUnaryExpr unary && unary.getOp() == Swc4jAstUnaryOp.Void
				|| expr instanceof Swc4jAstIdent ident && ident.getSym().equals("undefined")
				|| expr instanceof Swc4jAstNull;
	}

	private static boolean primitiveLiteral(ISwc4jAstExpr expr) {
		return expr instanceof Swc4jAstStr || expr instanceof Swc4jAstTpl || expr instanceof Swc4jAstNumber
				|| expr instanceof Swc4jAstBool || expr instanceof Swc4jAstBigInt;
	}

	public OperationInvocation(String sourceFolder, String filePath, IASTFunctionCallExpression invocation, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, invocation, CodeElementType.METHOD_INVOCATION, container, fileContent);
		IASTExpression nameExpr = invocation.getFunctionNameExpression();
		IASTInitializerClause[] arguments = invocation.getArguments();
		this.arguments = new ArrayList<String>();
		this.numberOfArguments = arguments.length;
		for(IASTInitializerClause arg : arguments) {
			this.arguments.add(CppVisitor.singleLine(CppVisitor.rawSignature(arg)));
		}
		if (nameExpr instanceof IASTIdExpression) {
			this.methodName = CppVisitor.singleLine(CppVisitor.rawSignature(nameExpr));
		}
		else if(nameExpr instanceof IASTFieldReference fieldReference) {
			IASTExpression expr = fieldReference.getFieldOwner();
			this.expression = CppVisitor.singleLine(expr.getRawSignature());
			this.methodName = fieldReference.getFieldName().toString();
		}
		else if(nameExpr instanceof ICPPASTFunctionCallExpression) {
			this.methodName = "";
		}
		else if(nameExpr instanceof ICPPASTSimpleTypeConstructorExpression constructorExpr) {
			ICPPASTDeclSpecifier declSpecifier = constructorExpr.getDeclSpecifier();
			this.methodName = CppVisitor.singleLine(declSpecifier.getRawSignature());
		}
		else if(nameExpr instanceof ICPPASTLambdaExpression) {
			this.methodName = "";
		}
		else if(nameExpr instanceof ICPPASTUnaryExpression unary) {
			this.methodName = CppVisitor.singleLine(unary.getOperand().getRawSignature());
		}
		else if(nameExpr instanceof ICPPASTArraySubscriptExpression arraySubscriptExpr) {
			IASTExpression baseArray = arraySubscriptExpr.getArrayExpression();
			this.methodName = CppVisitor.singleLine(baseArray.getRawSignature());
		}
		else if(nameExpr instanceof CASTArraySubscriptExpression arraySubscriptExpr) {
			IASTExpression baseArray = arraySubscriptExpr.getArrayExpression();
			this.methodName = CppVisitor.singleLine(baseArray.getRawSignature());
		}
		else {
			//the other called expressions are named by their code, i.e., the string literal of the asm operand "r" (x),
			//or the macro call IPW2100_FW_NAME("-i") expanded to string literals (Issue #1219)
			this.methodName = CppVisitor.singleLine(nameExpr.getRawSignature());
		}
	}

	//a call located and flattened by its parser, i.e., a Rust call v.iter().map(f), whose receiver v.iter() has the sub-expressions [iter()],
	//the calls of the chain after the variable starting it, as for the other languages
	public OperationInvocation(String fullCall, LocationInfo location, VariableDeclarationContainer container, String methodName, String expression,
			List<String> arguments, List<String> subExpressions, List<UMLType> typeArguments) {
		this(fullCall, location);
		this.container = container;
		this.methodName = methodName;
		this.expression = expression;
		this.arguments = new ArrayList<String>(arguments);
		this.numberOfArguments = arguments.size();
		this.subExpressions = subExpressions.isEmpty() ? Collections.emptyList() : new ArrayList<String>(subExpressions);
		for(UMLType typeArgument : typeArguments) {
			addTypeArgument(typeArgument);
		}
	}

	public OperationInvocation(String fullCall, LocationInfo location, VariableDeclarationContainer container, String methodName, String expression, String[] arguments) {
		this(fullCall, location);
		this.container = container;
		this.arguments = new ArrayList<String>();
		this.numberOfArguments = arguments.length;
		this.methodName = methodName;
		if(expression != null)
			this.expression = expression;
		for(String arg : arguments) {
			this.arguments.add(arg);
		}
	}
}
