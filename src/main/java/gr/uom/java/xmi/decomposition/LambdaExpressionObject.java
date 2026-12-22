package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.eclipse.cdt.core.dom.ast.IASTCompoundStatement;
import org.eclipse.cdt.core.dom.ast.IASTParameterDeclaration;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTFunctionDeclarator;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTLambdaExpression;
import org.eclipse.jdt.core.dom.Block;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.core.dom.Expression;
import org.eclipse.jdt.core.dom.ExpressionMethodReference;
import org.eclipse.jdt.core.dom.LambdaExpression;
import org.eclipse.jdt.core.dom.SingleVariableDeclaration;
import org.eclipse.jdt.core.dom.Statement;
import org.eclipse.jdt.core.dom.SuperMethodReference;
import org.eclipse.jdt.core.dom.Type;
import org.eclipse.jdt.core.dom.TypeMethodReference;
import org.eclipse.jdt.core.dom.VariableDeclarationFragment;
import org.eclipse.jdt.core.dom.YieldStatement;
import org.jetbrains.kotlin.psi.KtBlockExpression;
import org.jetbrains.kotlin.psi.KtDestructuringDeclarationEntry;
import org.jetbrains.kotlin.psi.KtFile;
import org.jetbrains.kotlin.psi.KtLambdaExpression;
import org.jetbrains.kotlin.psi.KtParameter;
import org.refactoringminer.util.PathFileUtils;

import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstFunction;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstParam;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstArrowExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstFnExpr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstBlockStmtOrExpr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstExpr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstPat;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstBindingIdent;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstBlockStmt;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeAnn;

import extension.ast.node.LangASTNode;
import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.ast.RustAst;
import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.expression.LangExpression;
import extension.ast.node.expression.LangLambdaExpression;
import extension.ast.node.statement.LangBlock;
import extension.ast.node.unit.LangCompilationUnit;
import extension.ast.visitor.LangVisitor;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.CppFileProcessor;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.diff.CodeRange;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLTypeAlias;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;

public class LambdaExpressionObject implements VariableDeclarationContainer {
	private LocationInfo locationInfo;
	private OperationBody body;
	private AbstractExpression expression;
	private List<VariableDeclaration> parameters = new ArrayList<VariableDeclaration>();
	private List<UMLParameter> umlParameters = new ArrayList<UMLParameter>();
	private boolean hasParentheses = false;
	private VariableDeclarationContainer owner;
	private Optional<StatementObject> switchExpressionCase = Optional.empty();
	private String asString;
	//the functions declared in the body of a TypeScript lambda, which are modeled as nested operations instead of statements
	private List<UMLOperation> nestedOperations = new ArrayList<UMLOperation>();
	private List<UMLClass> nestedClasses = List.of();
	private List<UMLTypeAlias> typeAliases = List.of();
	private final Constants LANG;

	public LambdaExpressionObject(LangCompilationUnit cu, String sourceFolder, String filePath, LangLambdaExpression lambda, VariableDeclarationContainer owner, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.owner = owner;
		this.asString = LangVisitor.stringify(lambda);
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, lambda, CodeElementType.LAMBDA_EXPRESSION);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		for (LangASTNode param : lambda.getParameters()) {
			if(param instanceof LangSingleVariableDeclaration) {
				VariableDeclaration parameter = new VariableDeclaration(cu, sourceFolder, filePath, (LangSingleVariableDeclaration)param, this, activeVariableDeclarations, fileContent);
				parameters.add(parameter);
				//like an untyped Java lambda parameter, an implicitly typed C# lambda parameter has no UMLParameter
				if(parameter.getType() != null) {
					UMLParameter umlParameter = new UMLParameter(parameter.getVariableName(), parameter.getType(), "in", ((LangSingleVariableDeclaration)param).isVarArgs());
					umlParameter.setVariableDeclaration(parameter);
					umlParameters.add(umlParameter);
				}
			}
		}
		if(lambda.getBody() instanceof LangBlock) {
			this.body = new LangOperationBody(cu, sourceFolder, filePath, (LangBlock)lambda.getBody(), this, activeVariableDeclarations, fileContent);
		}
		else if(lambda.getBody() instanceof LangExpression) {
			for(VariableDeclaration v : parameters) {
				if(activeVariableDeclarations.containsKey(v.getVariableName())) {
					activeVariableDeclarations.get(v.getVariableName()).add(v);
				}
				else {
					Set<VariableDeclaration> set = new HashSet<VariableDeclaration>();
					set.add(v);
					activeVariableDeclarations.put(v.getVariableName(), set);
				}
			}
			this.expression = new AbstractExpression(cu, sourceFolder, filePath, (LangExpression)lambda.getBody(), CodeElementType.LAMBDA_EXPRESSION_BODY, this, activeVariableDeclarations, fileContent);
			this.expression.setLambdaOwner(this);
			for(VariableDeclaration parameter : parameters) {
				parameter.addStatementInScope(expression, false);
			}
		}
	}

	public LambdaExpressionObject(CompilationUnit cu, String sourceFolder, String filePath, LambdaExpression lambda, VariableDeclarationContainer owner, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		this.owner = owner;
		this.asString = lambda.toString();
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, lambda, CodeElementType.LAMBDA_EXPRESSION);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.hasParentheses = lambda.hasParentheses();
		List<org.eclipse.jdt.core.dom.VariableDeclaration> params = lambda.parameters();
		for(org.eclipse.jdt.core.dom.VariableDeclaration param : params) {
			VariableDeclaration parameter = null;
			if(param instanceof VariableDeclarationFragment) {
				parameter = new VariableDeclaration(cu, sourceFolder, filePath, (VariableDeclarationFragment)param, this, activeVariableDeclarations, javaFileContent);
			}
			else if(param instanceof SingleVariableDeclaration) {
				parameter = new VariableDeclaration(cu, sourceFolder, filePath, (SingleVariableDeclaration)param, this, activeVariableDeclarations, javaFileContent);
				Type parameterType = ((SingleVariableDeclaration)param).getType();
				String parameterName = param.getName().getFullyQualifiedName();
				UMLType type = UMLType.extractTypeObject(cu, sourceFolder, filePath, parameterType, param.getExtraDimensions(), javaFileContent);
				if(((SingleVariableDeclaration)param).isVarargs()) {
					type.setVarargs();
				}
				UMLParameter umlParameter = new UMLParameter(parameterName, type, "in", ((SingleVariableDeclaration)param).isVarargs());
				umlParameter.setVariableDeclaration(parameter);
				umlParameters.add(umlParameter);
			}
			this.parameters.add(parameter);
		}
		if(lambda.getBody() instanceof Block) {
			this.body = new JavaOperationBody(cu, sourceFolder, filePath, (Block)lambda.getBody(), this, activeVariableDeclarations, javaFileContent);
		}
		else if(lambda.getBody() instanceof Expression) {
			for(VariableDeclaration v : parameters) {
				if(activeVariableDeclarations.containsKey(v.getVariableName())) {
					activeVariableDeclarations.get(v.getVariableName()).add(v);
				}
				else {
					Set<VariableDeclaration> set = new HashSet<VariableDeclaration>();
					set.add(v);
					activeVariableDeclarations.put(v.getVariableName(), set);
				}
			}
			this.expression = new AbstractExpression(cu, sourceFolder, filePath, (Expression)lambda.getBody(), CodeElementType.LAMBDA_EXPRESSION_BODY, this, activeVariableDeclarations, javaFileContent);
			this.expression.setLambdaOwner(this);
			for(VariableDeclaration parameter : parameters) {
				parameter.addStatementInScope(expression, false);
			}
		}
	}

	public LambdaExpressionObject(CompilationUnit cu, String sourceFolder, String filePath, Statement switchCaseBody, VariableDeclarationContainer owner, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		this.owner = owner;
		this.hasParentheses = false;
		this.asString = switchCaseBody.toString();
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, switchCaseBody, CodeElementType.LAMBDA_EXPRESSION);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		if(switchCaseBody instanceof Block) {
			this.body = new JavaOperationBody(cu, sourceFolder, filePath, (Block)switchCaseBody, this, activeVariableDeclarations, javaFileContent);
		}
		else if(switchCaseBody instanceof YieldStatement) {
			this.owner = owner;
			this.asString = ((YieldStatement)switchCaseBody).getExpression().toString();
			this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, ((YieldStatement)switchCaseBody).getExpression(), CodeElementType.YIELD_EXPRESSION);
			this.expression = new AbstractExpression(cu, sourceFolder, filePath, ((YieldStatement)switchCaseBody).getExpression(), CodeElementType.LAMBDA_EXPRESSION, this, activeVariableDeclarations, javaFileContent);
		}
		else {
			//TODO find a way to support switch-case with a single statement
			//this.expression = new AbstractExpression(cu, filePath, (Expression)lambda.getBody(), CodeElementType.LAMBDA_EXPRESSION_BODY, this);
			//this.expression.setLambdaOwner(this);
		}
	}

	public void setSwitchExpressionCase(StatementObject s) {
		this.switchExpressionCase = Optional.of(s);
	}

	public Optional<StatementObject> getSwitchExpressionCase() {
		return switchExpressionCase;
	}

	public LambdaExpressionObject(CompilationUnit cu, String sourceFolder, String filePath, ExpressionMethodReference reference, VariableDeclarationContainer owner, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		this.owner = owner;
		this.asString = reference.toString();
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, reference, CodeElementType.METHOD_REFERENCE);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.expression = new AbstractExpression(cu, sourceFolder, filePath, reference, CodeElementType.LAMBDA_EXPRESSION_BODY, this, activeVariableDeclarations, javaFileContent);
	}

	public LambdaExpressionObject(CompilationUnit cu, String sourceFolder, String filePath, SuperMethodReference reference, VariableDeclarationContainer owner, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		this.owner = owner;
		this.asString = reference.toString();
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, reference, CodeElementType.METHOD_REFERENCE);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.expression = new AbstractExpression(cu, sourceFolder, filePath, reference, CodeElementType.LAMBDA_EXPRESSION_BODY, this, activeVariableDeclarations, javaFileContent);
	}

	public LambdaExpressionObject(CompilationUnit cu, String sourceFolder, String filePath, TypeMethodReference reference, VariableDeclarationContainer owner, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		this.owner = owner;
		this.asString = reference.toString();
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, reference, CodeElementType.METHOD_REFERENCE);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.expression = new AbstractExpression(cu, sourceFolder, filePath, reference, CodeElementType.LAMBDA_EXPRESSION_BODY, this, activeVariableDeclarations, javaFileContent);
	}

	//a Rust closure |a, (b, c): (u8, u8)| e or move || { … }, whose parameters declare the bindings of their patterns, or an async or gen block, a lambda without parameters
	//whose block is its body, i.e., async move { let r = fetch(url).await; r.len() }
	public LambdaExpressionObject(String sourceFolder, String filePath, RustSyntaxNode closure, VariableDeclarationContainer owner, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, RustItems items) {
		this.owner = owner;
		this.asString = RustFlattener.flatten(closure, fileContent);
		this.locationInfo = new LocationInfo(sourceFolder, filePath, closure, CodeElementType.LAMBDA_EXPRESSION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		RustAst.ClosureExpr closureExpr = closure.kind() == SyntaxKind.CLOSURE_EXPR ? RustAst.cast(closure, RustAst.ClosureExpr.class) : null;
		if(closureExpr != null && closureExpr.paramList() != null) {
			for(RustAst.Param param : closureExpr.paramList().params()) {
				if(param.pat() == null) {
					continue;
				}
				UMLType type = param.ty() != null ? UMLType.extractRustTypeObject(RustFlattener.flatten(param.ty().syntax(), fileContent).replace("::", "."),
						new LocationInfo(sourceFolder, filePath, param.ty().syntax(), CodeElementType.TYPE, fileContent)) : null;
				for(VariableDeclaration parameter : RustOperationBody.declarations(sourceFolder, filePath, param.pat().syntax(), type, closure.end(),
						CodeElementType.LAMBDA_EXPRESSION_PARAMETER, fileContent)) {
					parameter.setParameter(true);
					this.parameters.add(parameter);
					UMLParameter umlParameter = new UMLParameter(parameter.getVariableName(), parameter.getType(), "in", false);
					umlParameter.setVariableDeclaration(parameter);
					this.umlParameters.add(umlParameter);
				}
			}
		}
		RustAst.Expr body = closureExpr != null ? closureExpr.body() : RustAst.cast(closure, RustAst.BlockExpr.class);
		if(body != null) {
			Map<String, Set<VariableDeclaration>> active = new HashMap<>(activeVariableDeclarations);
			for(VariableDeclaration parameter : this.parameters) {
				active.computeIfAbsent(parameter.getVariableName(), k -> new HashSet<>()).add(parameter);
			}
			//a block is the body of the closure, and its tail expression the closure's expression, which it has with its body, i.e., s of |y: u32| { let s = y + 1; s },
			//while a block that is only a tail expression, i.e., |y: u32| { y + 1 }, is the expression of the closure, as for a function; an async or gen block that is the
			//body of a closure is its expression, holding the lambda of the block, i.e., async { fetch() } of || async { fetch() }; a body without braces is modelled as the
			//same body with braces, i.e., the match of |x| match x { … } is a composite of the closure's body, as for |x| { match x { … } }
			RustAst.BlockExpr block = closureExpr == null ? (RustAst.BlockExpr)body :
				body instanceof RustAst.BlockExpr blockExpr && blockExpr.label() == null && !RustVisitor.isLambdaBlock(blockExpr.syntax()) ? blockExpr : null;
			RustAst.Expr expressionBody = block == null ? (RustOperationBody.isExpression(body.syntax()) ? body : null) : (block.statements().isEmpty() ?
					(closureExpr == null ? RustOperationBody.tail(block) : RustOperationBody.expressionTail(block)) : null);
			if(expressionBody != null) {
				this.expression = RustVisitor.expression(sourceFolder, filePath, expressionBody.syntax(), CodeElementType.LAMBDA_EXPRESSION_BODY, this, active, fileContent, items);
			}
			else {
				RustOperationBody rustBody = new RustOperationBody(sourceFolder, filePath, body.syntax(), this, activeVariableDeclarations, fileContent, items,
						CodeElementType.LAMBDA_EXPRESSION_BODY);
				this.body = rustBody;
				this.expression = rustBody.getTailExpression();
			}
			if(this.expression != null) {
				this.expression.setLambdaOwner(this);
			}
		}
	}

	public LambdaExpressionObject(KtFile ktFile, String sourceFolder, String filePath, KtLambdaExpression lambda, VariableDeclarationContainer owner, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.owner = owner;
		this.asString = KotlinFlattener.flatten(lambda);
		this.locationInfo = new LocationInfo(ktFile, sourceFolder, filePath, lambda, CodeElementType.LAMBDA_EXPRESSION);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		List<KtParameter> parameters = lambda.getValueParameters();
		for(KtParameter p : parameters) {
			if(p.getDestructuringDeclaration() != null) {
				List<KtDestructuringDeclarationEntry> entries = p.getDestructuringDeclaration().getEntries();
				for (KtDestructuringDeclarationEntry entry : entries) {
					VariableDeclaration vd = new VariableDeclaration(ktFile, sourceFolder, filePath, entry, this, activeVariableDeclarations, fileContent, this.locationInfo);
					this.parameters.add(vd);
				}
			}
			else {
				VariableDeclaration parameter = new VariableDeclaration(ktFile, sourceFolder, filePath, p, this, activeVariableDeclarations, fileContent, this.locationInfo);
				this.parameters.add(parameter);
			}
		}
		KtBlockExpression lambdaBody = lambda.getBodyExpression();
		if(lambdaBody != null) {
			this.body = new KotlinOperationBody(ktFile, sourceFolder, filePath, lambdaBody, this, activeVariableDeclarations, fileContent);
		}
	}

	public LambdaExpressionObject(String sourceFolder, String filePath, Swc4jAstArrowExpr arrowExpression, VariableDeclarationContainer owner, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		this.owner = owner;
		this.asString = TypeScriptVisitor.text(fileContent, arrowExpression);
		this.locationInfo = new LocationInfo(sourceFolder, filePath, arrowExpression, CodeElementType.LAMBDA_EXPRESSION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		List<ISwc4jAstPat> params = arrowExpression.getParams();
		for(ISwc4jAstPat param : params) {
			List<Swc4jAstBindingIdent> identifiers = VariableDeclaration.extractVariables(param);
			List<UMLAttribute> attributes = new ArrayList<>();
			Swc4jAstTsTypeAnn typeAnnotation = VariableDeclaration.extractTypeAnnotation(param);
			if(typeAnnotation != null) {
				UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeAnnotation.getTypeAnn(), 0);
				for(UMLClass typeDeclaration : typeDeclarations) {
					if(type.getClassType().equals(typeDeclaration.getNonQualifiedName())) {
						attributes = new ArrayList<>(typeDeclaration.getAttributes());
						break;
					}
				}
			}
			int index = 0;
			for(Swc4jAstBindingIdent identifier : identifiers) {
				VariableDeclaration parameter = null;
				if(identifiers.size() == attributes.size()) {
					parameter = new VariableDeclaration(sourceFolder, filePath, attributes.get(index).getType(), identifier, true, this, activeVariableDeclarations, fileContent);
				}
				else {
					parameter = new VariableDeclaration(sourceFolder, filePath, typeAnnotation, identifier, true, this, activeVariableDeclarations, fileContent);
				}
				this.parameters.add(parameter);
				if(parameter.getType() != null) {
					UMLParameter umlParameter = new UMLParameter(parameter.getVariableName(), parameter.getType(), "in", false);
					parameter.setParameter(true);
					umlParameter.setVariableDeclaration(parameter);
					umlParameters.add(umlParameter);
				}
				index++;
			}
		}
		ISwc4jAstBlockStmtOrExpr body = arrowExpression.getBody();
		if(body instanceof ISwc4jAstExpr expr) {
			for(VariableDeclaration v : parameters) {
				if(activeVariableDeclarations.containsKey(v.getVariableName())) {
					activeVariableDeclarations.get(v.getVariableName()).add(v);
				}
				else {
					Set<VariableDeclaration> set = new HashSet<VariableDeclaration>();
					set.add(v);
					activeVariableDeclarations.put(v.getVariableName(), set);
				}
			}
			this.expression = new AbstractExpression(sourceFolder, filePath, expr, CodeElementType.LAMBDA_EXPRESSION_BODY, this, activeVariableDeclarations, fileContent, typeDeclarations);
			this.expression.setLambdaOwner(this);
			for(VariableDeclaration parameter : parameters) {
				parameter.addStatementInScope(expression, false);
			}
		}
		else if(body instanceof Swc4jAstBlockStmt blockStatement) {
			this.body = new TypeScriptOperationBody(sourceFolder, filePath, blockStatement, this, activeVariableDeclarations, fileContent, typeDeclarations);
		}
	}

	public LambdaExpressionObject(String sourceFolder, String filePath, Swc4jAstFnExpr functionExpression, VariableDeclarationContainer owner, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		this.owner = owner;
		this.asString = TypeScriptVisitor.text(fileContent, functionExpression);
		this.locationInfo = new LocationInfo(sourceFolder, filePath, functionExpression, CodeElementType.LAMBDA_EXPRESSION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		Swc4jAstFunction function = functionExpression.getFunction();
		List<Swc4jAstParam> params = function.getParams();
		for(Swc4jAstParam param : params) {
			ISwc4jAstPat pat = param.getPat();
			List<Swc4jAstBindingIdent> identifiers = VariableDeclaration.extractVariables(pat);
			List<UMLAttribute> attributes = new ArrayList<>();
			Swc4jAstTsTypeAnn typeAnnotation = VariableDeclaration.extractTypeAnnotation(pat);
			if(typeAnnotation != null) {
				UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeAnnotation.getTypeAnn(), 0);
				for(UMLClass typeDeclaration : typeDeclarations) {
					if(type.getClassType().equals(typeDeclaration.getNonQualifiedName())) {
						attributes = new ArrayList<>(typeDeclaration.getAttributes());
						break;
					}
				}
			}
			int index = 0;
			for(Swc4jAstBindingIdent identifier : identifiers) {
				VariableDeclaration parameter = null;
				if(identifiers.size() == attributes.size()) {
					parameter = new VariableDeclaration(sourceFolder, filePath, attributes.get(index).getType(), identifier, true, this, activeVariableDeclarations, fileContent);
				}
				else {
					parameter = new VariableDeclaration(sourceFolder, filePath, typeAnnotation, identifier, true, this, activeVariableDeclarations, fileContent);
				}
				this.parameters.add(parameter);
				if(parameter.getType() != null) {
					UMLParameter umlParameter = new UMLParameter(parameter.getVariableName(), parameter.getType(), "in", false);
					parameter.setParameter(true);
					umlParameter.setVariableDeclaration(parameter);
					umlParameters.add(umlParameter);
				}
				index++;
			}
		}
		Optional<Swc4jAstBlockStmt> body = function.getBody();
		if(body.isPresent()) {
			this.body = new TypeScriptOperationBody(sourceFolder, filePath, body.get(), this, activeVariableDeclarations, fileContent, typeDeclarations);
		}
	}

	public LambdaExpressionObject(String sourceFolder, String filePath, ICPPASTLambdaExpression lambdaExpression, VariableDeclarationContainer owner, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.owner = owner;
		this.asString = CppVisitor.singleLine(lambdaExpression.getRawSignature());
		this.locationInfo = new LocationInfo(sourceFolder, filePath, lambdaExpression, CodeElementType.LAMBDA_EXPRESSION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		ICPPASTFunctionDeclarator functionDeclarator = lambdaExpression.getDeclarator();
		if(functionDeclarator != null) {
			int index = 0;
			for(IASTParameterDeclaration parameter : functionDeclarator.getParameters()) {
				if(UMLType.cleanTypeText(parameter.getDeclSpecifier().getRawSignature()).equals("void") && functionDeclarator.getParameters().length == 1) {
					continue;
				}
				String parameterName = CppFileProcessor.extractParameterName(parameter, index);
				UMLType parameterType = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, parameter.getDeclSpecifier(), parameter.getDeclarator(), 0);
				UMLParameter umlParameter = new UMLParameter(parameterName, parameterType, "in", false);
				VariableDeclaration variableDeclaration = new VariableDeclaration(sourceFolder, filePath, parameter, parameter.getDeclSpecifier(), this, activeVariableDeclarations, fileContent);
				umlParameter.setVariableDeclaration(variableDeclaration);
				this.parameters.add(variableDeclaration);
				this.umlParameters.add(umlParameter);
				index++;
			}
		}
		IASTCompoundStatement body = lambdaExpression.getBody();
		if(body != null) {
			this.body = new CppOperationBody(sourceFolder, filePath, body, this, activeVariableDeclarations, fileContent);
		}
	}

	public Constants getLANG() {
		return LANG;
	}

	public VariableDeclarationContainer getOwner() {
		return owner;
	}

	public OperationBody getBody() {
		return body;
	}

	public AbstractExpression getDefaultExpression() {
		return getExpression();
	}

	public AbstractExpression getExpression() {
		return expression;
	}

	public List<VariableDeclaration> getParameters() {
		return parameters;
	}

	public List<UMLParameter> getUmlParameters() {
		return umlParameters;
	}

	public List<String> getParameterNameList() {
		List<String> parameterNameList = new ArrayList<String>();
		for(VariableDeclaration parameter : parameters) {
			parameterNameList.add(parameter.getVariableName());
		}
		return parameterNameList;
	}

	public List<UMLType> getParameterTypeList() {
		List<UMLType> parameterTypeList = new ArrayList<UMLType>();
		for(UMLParameter parameter : umlParameters) {
			parameterTypeList.add(parameter.getType());
		}
		return parameterTypeList;
	}

	public int getNumberOfNonVarargsParameters() {
		int counter = 0;
		for(UMLParameter parameter : umlParameters) {
			if(!parameter.isVarargs()) {
				counter++;
			}
		}
		return counter;
	}

	public boolean hasVarargsParameter() {
		for(UMLParameter parameter : umlParameters) {
			if(parameter.isVarargs()) {
				return true;
			}
		}
		return false;
	}

	@Override
	public LocationInfo getLocationInfo() {
		return locationInfo;
	}

	public CodeRange codeRange() {
		return locationInfo.codeRange();
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((locationInfo == null) ? 0 : locationInfo.hashCode());
		return result;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		LambdaExpressionObject other = (LambdaExpressionObject) obj;
		if (locationInfo == null) {
			if (other.locationInfo != null)
				return false;
		} else if (!locationInfo.equals(other.locationInfo))
			return false;
		return true;
	}

	public String toString() {
		Constants LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		StringBuilder sb = new StringBuilder();
		if(hasParentheses) {
			sb.append("(");
		}
		for(int i=0; i<parameters.size(); i++) {
			sb.append(parameters.get(i).getVariableName());
			if(i < parameters.size()-1)
				sb.append(", ");
		}
		if(hasParentheses) {
			sb.append(")");
		}
		if(parameters.size() > 0 || hasParentheses) {
			sb.append(LANG.LAMBDA_ARROW);
		}
		//the tail expression of a Rust closure body, its expression, is printed before the closing bracket of the body
		if(body != null) {
			List<String> statements = body.stringRepresentation();
			for(int i = 0; i < statements.size(); i++) {
				if(expression != null && i == statements.size() - 1) {
					sb.append(expression.getString());
				}
				sb.append(statements.get(i));
			}
		}
		else if(expression != null) {
			sb.append(expression.getString());
		}
		appendNestedOperations(sb, nestedOperations);
		return sb.toString();
	}

	//names only, like the parameters of the lambda, so that added type annotations do not make two lambdas differ
	private static void appendNestedOperations(StringBuilder sb, List<UMLOperation> operations) {
		for(UMLOperation operation : operations) {
			sb.append(operation.getName()).append("(").append(String.join(", ", operation.getParameterNameList())).append(")");
			if(operation.getBody() != null) {
				for(String statement : operation.getBody().stringRepresentation()) {
					sb.append(statement);
				}
			}
			else if(operation.getDefaultExpression() != null) {
				sb.append(operation.getDefaultExpression().getString());
			}
			appendNestedOperations(sb, operation.getNestedOperations());
		}
	}

	public void addNestedOperation(UMLOperation operation) {
		nestedOperations.add(operation);
	}

	public List<UMLOperation> getNestedOperations() {
		return nestedOperations;
	}

	//the types declared in the lambda, when they are not classes of the module (see ModuleContainer.addNestedClassesDeclaredInCallbacks)
	public void addNestedClass(UMLClass nestedClass) {
		if(nestedClasses.isEmpty()) {
			nestedClasses = new ArrayList<UMLClass>();
		}
		nestedClasses.add(nestedClass);
	}

	public List<UMLClass> getNestedClasses() {
		return nestedClasses;
	}

	//the type aliases declared in the lambda, when they are not type aliases of the module (see ModuleContainer.addNestedClassesDeclaredInCallbacks)
	public void addTypeAlias(UMLTypeAlias typeAlias) {
		if(typeAliases.isEmpty()) {
			typeAliases = new ArrayList<UMLTypeAlias>();
		}
		typeAliases.add(typeAlias);
	}

	public List<UMLTypeAlias> getTypeAliases() {
		return typeAliases;
	}

	public String getString() {
		return asString;
	}

	//a lambda with code, unlike a method reference, i.e., x -> f(x) or the function expression function(x) { f(x); } of TypeScript, but not String::length,
	//and every Kotlin lambda, since a Kotlin lambda without parameters has no arrow, i.e., with(QueryBuilder(true)) { ... }, and Kotlin callable references are not lambdas
	public boolean hasCode() {
		return asString.contains(LANG.LAMBDA_ARROW) || LANG.equals(Constants.TYPESCRIPT) || LANG.equals(Constants.KOTLIN);
	}

	public LeafExpression asLeafExpression() {
		return new LeafExpression(getString(), getLocationInfo());
	}

	@Override
	public List<VariableDeclaration> getParameterDeclarationList() {
		return getParameters();
	}

	@Override
	public List<UMLParameter> getParametersWithoutReturnType() {
		return getUmlParameters();
	}

	@Override
	public List<UMLAnonymousClass> getAnonymousClassList() {
		if(owner != null) {
			List<UMLAnonymousClass> anonymousClassList = new ArrayList<>();
			for(UMLAnonymousClass anonymousClass : owner.getAnonymousClassList()) {
				if(this.locationInfo.subsumes(anonymousClass.getLocationInfo())) {
					anonymousClassList.add(anonymousClass);
				}
			}
			return anonymousClassList;
		}
		return Collections.emptyList();
	}

	//the elements of the body and of the expression, which a Rust closure has with its body as the tail expression of the body
	private static <T> List<T> combine(List<T> bodyElements, List<T> expressionElements) {
		if(expressionElements == null)
			return bodyElements != null ? bodyElements : Collections.emptyList();
		if(bodyElements == null)
			return expressionElements;
		List<T> elements = new ArrayList<>(bodyElements);
		elements.addAll(expressionElements);
		return elements;
	}

	@Override
	public List<LambdaExpressionObject> getAllLambdas() {
		return combine(body != null ? body.getAllLambdas() : null, expression != null ? expression.getLambdas() : null);
	}

	@Override
	public List<AbstractCall> getAllOperationInvocations() {
		return combine(body != null ? body.getAllOperationInvocations() : null, expression != null ? new ArrayList<>(expression.getAllOperationInvocations()) : null);
	}

	public List<LeafExpression> getAllStringLiterals() {
		return combine(body != null ? body.getAllStringLiterals() : null, expression != null ? new ArrayList<>(expression.getAllStringLiterals()) : null);
	}

	@Override
	public List<AbstractCall> getAllCreations() {
		return combine(body != null ? body.getAllCreations() : null, expression != null ? new ArrayList<>(expression.getCreations()) : null);
	}

	@Override
	public List<String> getAllVariables() {
		List<String> variables = null;
		if(expression != null) {
			variables = new ArrayList<>();
			for(LeafExpression variable : expression.getVariables()) {
				variables.add(variable.getString());
			}
		}
		return combine(body != null ? body.getAllVariables() : null, variables);
	}

	@Override
	public List<UMLComment> getComments() {
		if(owner != null) {
			List<UMLComment> comments = new ArrayList<>();
			for(UMLComment comment : owner.getComments()) {
				if(this.locationInfo.subsumes(comment.getLocationInfo())) {
					comments.add(comment);
				}
			}
			return comments;
		}
		return Collections.emptyList();
	}

	@Override
	public String getName() {
		return "";
	}

	@Override
	public String getElementType() {
		return "method";
	}

	@Override
	public String getNonQualifiedClassName() {
		if(owner != null) {
			String className = owner.getClassName();
			return className.contains(".") ? className.substring(className.lastIndexOf(".")+1, className.length()) : className;
		}
		return null;
	}

	@Override
	public String getClassName() {
		if(owner != null) {
			return owner.getClassName();
		}
		return null;
	}

	@Override
	public String toQualifiedString() {
		if(owner != null) {
			return owner.toQualifiedString()/* + " -> @" + locationInfo*/;
		}
		return null;
	}

	@Override
	public Map<String, Set<VariableDeclaration>> variableDeclarationMap() {
		Map<String, Set<VariableDeclaration>> variableDeclarationMap = new LinkedHashMap<String, Set<VariableDeclaration>>();
		for(VariableDeclaration declaration : getAllVariableDeclarations()) {
			if(variableDeclarationMap.containsKey(declaration.getVariableName())) {
				variableDeclarationMap.get(declaration.getVariableName()).add(declaration);
			}
			else {
				Set<VariableDeclaration> variableDeclarations = new LinkedHashSet<VariableDeclaration>();
				variableDeclarations.add(declaration);
				variableDeclarationMap.put(declaration.getVariableName(), variableDeclarations);
			}
		}
		return variableDeclarationMap;
	}
}
