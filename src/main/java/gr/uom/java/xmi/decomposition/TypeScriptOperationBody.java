package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.refactoringminer.util.PathFileUtils;

import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstAssignProp;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstAutoAccessor;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstClass;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstClassMethod;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstClassProp;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstStaticBlock;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstComputedPropName;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstConstructor;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstFunction;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstGetterProp;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstKeyValueProp;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstMethodProp;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstPrivateMethod;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstPrivateProp;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstSetterProp;
import com.caoccao.javet.swc4j.ast.enums.Swc4jAstAccessibility;
import com.caoccao.javet.swc4j.ast.enums.Swc4jAstAssignOp;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstArrowExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstAssignExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstCallExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstClassExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstExprOrSpread;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstFnExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstIdent;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstIdentName;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstMemberExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstParenExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstSpreadElement;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstTsAsExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstTsConstAssertion;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstTsSatisfiesExpr;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstBigInt;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstNumber;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstObjectLit;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstStr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAst;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstAssignTarget;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstBlockStmtOrExpr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstClassMember;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstDecl;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstDefaultDecl;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstExportSpecifier;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstExpr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstForHead;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstImportSpecifier;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstModuleExportName;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstModuleItem;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstPat;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstParamOrTsParamProp;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstProp;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstPropName;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstPropOrSpread;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstStmt;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsEnumMemberId;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsFnParam;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsModuleName;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsNamespaceBody;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsType;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsTypeElement;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstVarDeclOrExpr;
import com.caoccao.javet.swc4j.ast.miscs.Swc4jAstCatchClause;
import com.caoccao.javet.swc4j.ast.miscs.Swc4jAstSwitchCase;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstExportAll;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstExportDecl;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstExportDefaultDecl;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstExportDefaultExpr;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstExportDefaultSpecifier;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstExportNamedSpecifier;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstExportNamespaceSpecifier;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstImportDecl;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstImportDefaultSpecifier;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstImportNamedSpecifier;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstImportStarAsSpecifier;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstNamedExport;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstTsImportEqualsDecl;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstTsModuleBlock;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstTsNamespaceDecl;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstArrayPat;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstBindingIdent;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstObjectPat;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstRestPat;
import com.caoccao.javet.swc4j.ast.program.Swc4jAstModule;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstBlockStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstBreakStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstClassDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstContinueStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstDebuggerStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstDoWhileStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstEmptyStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstExprStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstFnDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstForInStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstForOfStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstForStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstIfStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstLabeledStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstReturnStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstSwitchStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstThrowStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstTryStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstTsEnumDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstTsInterfaceDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstTsModuleDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstTsTypeAliasDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstUsingDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstVarDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstVarDeclarator;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstWhileStmt;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstWithStmt;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsCallSignatureDecl;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsConstructSignatureDecl;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsEnumMember;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsExprWithTypeArgs;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsGetterSignature;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsIndexSignature;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsInterfaceBody;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsIntersectionType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsMethodSignature;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsPropertySignature;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsSetterSignature;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeAnn;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsParamProp;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeLit;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeRef;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeParam;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeParamDecl;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsUnionType;

import gr.uom.java.xmi.CommentProvider;
import gr.uom.java.xmi.InferredType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.ModuleContainer;
import gr.uom.java.xmi.TypeScriptFileProcessor;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLEnumConstant;
import gr.uom.java.xmi.UMLImport;
import gr.uom.java.xmi.UMLInitializer;
import gr.uom.java.xmi.UMLNamedExport;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.UMLTypeAlias;
import gr.uom.java.xmi.UMLTypeParameter;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.Visibility;
import gr.uom.java.xmi.LocationInfo.CodeElementType;

public class TypeScriptOperationBody extends OperationBody {
	private static final List<String> jsExtension = List.of("extend", "inherits", "register");
	//the classes and type aliases of the module, which the statements of its functions refer to, i.e., Foo in Foo.foo or the type of action: IsColumnstoreAction
	private List<UMLClass> moduleClasses;
	//the ES5 classes of the module by name, the function declarations whose prototype is assigned methods
	private final Map<String, UMLClass> es5Classes = new HashMap<>();

	public TypeScriptOperationBody(Swc4jAstModule module, String sourceFolder, String filePath, List<? extends ISwc4jAstModuleItem> statements, VariableDeclarationContainer container, String fileContent) {
		this.compositeStatement = new CompositeStatementObject(sourceFolder, filePath, module, 0, CodeElementType.BLOCK, fileContent);
		this.compositeStatement.setOwner(container);
		this.comments = commentList(container);
		this.container = container;
		this.moduleClasses = container instanceof ModuleContainer moduleContainer ? moduleContainer.getNestedClasses() : Collections.emptyList();
		this.bodyHashCode = statements.stream()
				.map(statement -> fileContent.substring(statement.getSpan().getStart(), statement.getSpan().getEnd()))
				.collect(Collectors.joining()).hashCode();
		this.activeVariableDeclarations = new HashMap<>();
		for(ISwc4jAstModuleItem statement : statements) {
			processStatement(sourceFolder, filePath, compositeStatement, statement, fileContent);
		}
		this.activeVariableDeclarations = null;
	}

	public TypeScriptOperationBody(String sourceFolder, String filePath, Swc4jAstBlockStmt block, VariableDeclarationContainer container, Map<String,Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		this.compositeStatement = new CompositeStatementObject(sourceFolder, filePath, block, 0, CodeElementType.BLOCK, fileContent);
		this.compositeStatement.setOwner(container);
		this.comments = commentList(container);
		this.container = container;
		this.bodyHashCode = fileContent.substring(block.getSpan().getStart(), block.getSpan().getEnd()).hashCode();
		this.moduleClasses = typeDeclarations;
		this.activeVariableDeclarations = new HashMap<>(activeVariableDeclarations);
		addAllInActiveVariableDeclarations(container != null ? container.getParameterDeclarationList() : Collections.emptyList());
		for(ISwc4jAstStmt statement : block.getStmts()) {
			processStatement(sourceFolder, filePath, compositeStatement, statement, fileContent);
		}
		this.activeVariableDeclarations = null;
	}

	//a class declared in the body of a function is visible to the statements following it, like the classes of the module,
	//i.e., Foo in (function () { class Foo {...} _class = Foo; }), where babel extracts Foo to _class (babel 3caeeb18)
	private void addToVisibleClasses(UMLClass umlClass) {
		for(UMLClass moduleClass : moduleClasses) {
			if(moduleClass == umlClass) {
				return;
			}
		}
		//the list is shared with the module and the enclosing functions, where the class is not visible
		moduleClasses = new ArrayList<>(moduleClasses);
		moduleClasses.add(umlClass);
	}

	private void processStatement(String sourceFolder, String filePath, CompositeStatementObject parent,
			ISwc4jAstModuleItem statement, String fileContent) {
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
		List<UMLClass> typeDeclarations = moduleClasses;
		if(statement instanceof Swc4jAstBlockStmt block) {
			List<ISwc4jAstStmt> blockStatements = block.getStmts();
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, block, parent.getDepth()+1, CodeElementType.BLOCK, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			for(ISwc4jAstStmt blockStatement : blockStatements) {
				processStatement(sourceFolder, filePath, child, blockStatement, fileContent);
			}
		}
		else if(statement instanceof Swc4jAstBreakStmt breakStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, breakStatement, parent.getDepth()+1, CodeElementType.BREAK_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof Swc4jAstContinueStmt continueStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, continueStatement, parent.getDepth()+1, CodeElementType.CONTINUE_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof Swc4jAstEmptyStmt emptyStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, emptyStatement, parent.getDepth()+1, CodeElementType.EMPTY_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof Swc4jAstReturnStmt returnStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, returnStatement, parent.getDepth()+1, CodeElementType.RETURN_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof Swc4jAstExprStmt expressionStatement) {
			UMLClass es5Class = null;
			if((es5Class = es5Classes.get(prototypeClassName(expressionStatement.getExpr()))) != null) {
				//the object literals given to the prototype of an ES5 class, i.e., MemoryStore.prototype = {...} or utils.extend(MatrixEvent.prototype, {...})
				for(Swc4jAstObjectLit objectLiteral : prototypeObjectLiterals(expressionStatement.getExpr())) {
					addPrototypeMethods(sourceFolder, filePath, objectLiteral, es5Class, fileContent, typeDeclarations);
				}
			}
			else if(expressionStatement.getExpr() instanceof Swc4jAstAssignExpr chain && functionAssignment(chain) instanceof Swc4jAstAssignExpr assignment &&
					assignment.getRight() instanceof Swc4jAstFnExpr functionExpr && (es5Class = es5Classes.get(es5ClassName(assignment.getLeft(), false))) != null) {
				//the function assigned to the prototype of an ES5 class (or to the class itself, like a static method) is a method of the class named after the property,
				//i.e., encryptMessage for OlmEncryption.prototype.encryptMessage = async function(...) {...} and fromStorage for DeviceInfo.fromStorage = function(...) {...},
				//also the last of chained assignments, i.e., findOrBuild for Model.prototype.findOrInitialize = Model.prototype.findOrBuild = function(options) {...} (sequelize d2545644)
				LocationInfo location = new LocationInfo(sourceFolder, filePath, functionExpr, CodeElementType.METHOD_DECLARATION, fileContent);
				String name = ((Swc4jAstIdentName)((Swc4jAstMemberExpr)assignment.getLeft()).getProp()).getSym();
				UMLOperation operation = new UMLOperation(name, location, es5Class.getName());
				operation.setVisibility(Visibility.PUBLIC);
				TypeScriptFileProcessor.processFunction(sourceFolder, filePath, functionExpr.getFunction(), activeVariableDeclarations, fileContent, operation, comments, typeDeclarations);
				es5Class.addOperation(operation);
			}
			else if(expressionStatement.getExpr() instanceof Swc4jAstAssignExpr assignment && assignment.getOp() == Swc4jAstAssignOp.Assign &&
					!(assignment.getRight() instanceof Swc4jAstArrowExpr) && es5ClassName(assignment.getLeft(), true) == null &&
					(es5Class = es5Classes.get(es5ClassName(assignment.getLeft(), false))) != null) {
				//the value assigned to an ES5 class itself is a static attribute of the class, like a static class property (not marked static, like the TypeScript class members),
				//i.e., DeviceVerification for DeviceInfo.DeviceVerification = { VERIFIED: 1, UNVERIFIED: 0, BLOCKED: -1 }; (matrix-js-sdk 17dc1bda deviceinfo.js)
				VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, assignment, container, activeVariableDeclarations, fileContent, typeDeclarations);
				UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), vd.getLocationInfo(), es5Class.getName());
				attribute.setVariableDeclaration(vd);
				attribute.setVisibility(Visibility.PUBLIC);
				if(!es5Class.containsAttributeWithTheSameName(attribute)) {
					es5Class.addAttribute(attribute);
				}
			}
			else if(expressionStatement.getExpr() instanceof Swc4jAstAssignExpr chain && functionAssignment(chain) instanceof Swc4jAstAssignExpr assignment &&
					assignment.getRight() instanceof Swc4jAstFnExpr functionExpr) {
				LocationInfo location = new LocationInfo(sourceFolder, filePath, functionExpr, CodeElementType.METHOD_DECLARATION, fileContent);
				ISwc4jAstAssignTarget assignTarget = assignment.getLeft();
				String assignTargetString = fileContent.substring(assignTarget.getSpan().getStart(), assignTarget.getSpan().getEnd());
				String name = functionExpr.getIdent().isPresent() ? functionExpr.getIdent().get().getSym() : assignTargetString;
				String className = container.getClassName();
				UMLOperation nested = new UMLOperation(name, location, className);
				nested.setVisibility(Visibility.PUBLIC);
				Swc4jAstFunction function = functionExpr.getFunction();
				TypeScriptFileProcessor.processFunction(sourceFolder, filePath, function, activeVariableDeclarations, fileContent, nested, comments, typeDeclarations);
				if(container instanceof UMLOperation) {
					((UMLOperation)container).addNestedOperation(nested);
				}
				else if(container instanceof LambdaExpressionObject lambda) {
					lambda.addNestedOperation(nested);
					if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
						((UMLOperation)lambda.getOwner()).addNestedOperation(nested);
					}
				}
				else if(container instanceof ModuleContainer) {
					((ModuleContainer)container).addNestedOperation(nested);
				}
			}
			else if(expressionStatement.getExpr() instanceof Swc4jAstCallExpr callExpr && callExpr.getCallee() instanceof Swc4jAstParenExpr parenExpr && parenExpr.getExpr() instanceof Swc4jAstFnExpr functionExpr) {
				LocationInfo location = new LocationInfo(sourceFolder, filePath, functionExpr, CodeElementType.METHOD_DECLARATION, fileContent);
				String name = functionExpr.getIdent().isPresent() ? functionExpr.getIdent().get().getSym() : container.getName();
				String className = container.getClassName();
				UMLOperation nested = new UMLOperation(name, location, className);
				nested.setVisibility(Visibility.PUBLIC);
				Swc4jAstFunction function = functionExpr.getFunction();
				TypeScriptFileProcessor.processFunction(sourceFolder, filePath, function, activeVariableDeclarations, fileContent, nested, comments, typeDeclarations);
				if(container instanceof UMLOperation) {
					((UMLOperation)container).addNestedOperation(nested);
				}
				else if(container instanceof LambdaExpressionObject lambda) {
					lambda.addNestedOperation(nested);
					if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
						((UMLOperation)lambda.getOwner()).addNestedOperation(nested);
					}
				}
				else if(container instanceof ModuleContainer) {
					((ModuleContainer)container).addNestedOperation(nested);
				}
			}
			else if(expressionStatement.getExpr() instanceof Swc4jAstAssignExpr assignment && assignment.getRight() instanceof Swc4jAstCallExpr callExpr && callExpr.getCallee() instanceof Swc4jAstMemberExpr memberExpr &&
					memberExpr.getProp() instanceof Swc4jAstIdentName ident && jsExtension.contains(ident.getSym()) && objectLiteralArgument(callExpr)) {
				//jQuery: $.extend(target, object); merges object into target.
				for(Swc4jAstExprOrSpread arg : callExpr.getArgs()) {
					if(arg.getExpr() instanceof Swc4jAstObjectLit objectLiteral && objectLiteral.getProps().size() > 0) {
						createAnonymousClass(objectLiteral, sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations);
					}
				}
			}
			else if(expressionStatement.getExpr() instanceof Swc4jAstCallExpr callExpr && callExpr.getCallee() instanceof Swc4jAstMemberExpr memberExpr &&
					memberExpr.getProp() instanceof Swc4jAstIdentName ident && jsExtension.contains(ident.getSym()) && objectLiteralArgument(callExpr)) {
				//jQuery: $.extend(target, object); merges object into target.
				for(Swc4jAstExprOrSpread arg : callExpr.getArgs()) {
					if(arg.getExpr() instanceof Swc4jAstObjectLit objectLiteral && objectLiteral.getProps().size() > 0) {
						createAnonymousClass(objectLiteral, sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations);
					}
				}
			}
			else if(expressionStatement.getExpr() instanceof Swc4jAstAssignExpr assignment && assignment.getRight() instanceof Swc4jAstObjectLit objectLiteral && objectLiteral.getProps().size() > 0) {
				UMLAnonymousClass anonymous = createAnonymousClass(objectLiteral, sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations);
				if(anonymous.getOperations().isEmpty()) {
					StatementObject child = new StatementObject(sourceFolder, filePath, expressionStatement, parent.getDepth()+1, CodeElementType.EXPRESSION_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
					parent.addStatement(child);
					addStatementInVariableScopes(child);
				}
			}
			else if(expressionStatement.getExpr() instanceof Swc4jAstCallExpr callExpr && callExpr.getCallee() instanceof Swc4jAstMemberExpr memberExpr &&
					memberExpr.getProp() instanceof Swc4jAstIdentName ident && ident.getSym().equals("_set") && callExpr.getArgs().size() == 2 &&
					callExpr.getArgs().get(0).getExpr() instanceof Swc4jAstStr && callExpr.getArgs().get(1).getExpr() instanceof Swc4jAstObjectLit objectLiteral && objectLiteral.getProps().size() > 0) {
				//object._set('name', {...}) is processed like object.name = {...}
				UMLAnonymousClass anonymous = createAnonymousClass(objectLiteral, sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations);
				if(anonymous.getOperations().isEmpty()) {
					StatementObject child = new StatementObject(sourceFolder, filePath, expressionStatement, parent.getDepth()+1, CodeElementType.EXPRESSION_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
					parent.addStatement(child);
					addStatementInVariableScopes(child);
				}
			}
			else {
				StatementObject child = new StatementObject(sourceFolder, filePath, expressionStatement, parent.getDepth()+1, CodeElementType.EXPRESSION_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
				parent.addStatement(child);
				addStatementInVariableScopes(child);
			}
		}
		else if(statement instanceof Swc4jAstDebuggerStmt debuggerStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, debuggerStatement, parent.getDepth()+1, CodeElementType.DEBUGGER_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof Swc4jAstThrowStmt throwStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, throwStatement, parent.getDepth()+1, CodeElementType.THROW_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof Swc4jAstDoWhileStmt doWhileStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, doWhileStatement, parent.getDepth()+1, CodeElementType.DO_STATEMENT, fileContent);
			parent.addStatement(child);
			AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, doWhileStatement.getTest(), CodeElementType.DO_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent, typeDeclarations);
			child.addExpression(abstractExpression);
			addStatementInVariableScopes(child);
			processStatement(sourceFolder, filePath, child, doWhileStatement.getBody(), fileContent);
		}
		else if(statement instanceof Swc4jAstLabeledStmt labeledStatement) {
			Swc4jAstIdent label = labeledStatement.getLabel();
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, labeledStatement, parent.getDepth()+1, CodeElementType.LABELED_STATEMENT, fileContent);
			child.setLabel(label.getSym());
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			processStatement(sourceFolder, filePath, child, labeledStatement.getBody(), fileContent);
		}
		else if(statement instanceof Swc4jAstForInStmt forInStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, forInStatement, parent.getDepth()+1, CodeElementType.ENHANCED_FOR_STATEMENT, fileContent);
			parent.addStatement(child);
			ISwc4jAstForHead forHead = forInStatement.getLeft();
			if(forHead instanceof Swc4jAstVarDecl varDecl) {
				processForHead(sourceFolder, filePath, fileContent, child, varDecl.getDecls(), typeDeclarations);
			}
			AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, forInStatement.getRight(), CodeElementType.ENHANCED_FOR_STATEMENT_EXPRESSION, container, activeVariableDeclarations, fileContent, typeDeclarations);
			child.addExpression(abstractExpression);
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			processStatement(sourceFolder, filePath, child, forInStatement.getBody(), fileContent);
			removeAllFromActiveVariableDeclarations(variableDeclarations);
		}
		else if(statement instanceof Swc4jAstForOfStmt forOfStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, forOfStatement, parent.getDepth()+1, CodeElementType.ENHANCED_FOR_STATEMENT, fileContent);
			parent.addStatement(child);
			ISwc4jAstForHead forHead = forOfStatement.getLeft();
			if(forHead instanceof Swc4jAstVarDecl varDecl) {
				processForHead(sourceFolder, filePath, fileContent, child, varDecl.getDecls(), typeDeclarations);
			}
			//for (using x of resources) and for (await using x of resources)
			else if(forHead instanceof Swc4jAstUsingDecl usingDecl) {
				processForHead(sourceFolder, filePath, fileContent, child, usingDecl.getDecls(), typeDeclarations);
			}
			AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, forOfStatement.getRight(), CodeElementType.ENHANCED_FOR_STATEMENT_EXPRESSION, container, activeVariableDeclarations, fileContent, typeDeclarations);
			child.addExpression(abstractExpression);
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			processStatement(sourceFolder, filePath, child, forOfStatement.getBody(), fileContent);
			removeAllFromActiveVariableDeclarations(variableDeclarations);
		}
		else if(statement instanceof Swc4jAstForStmt forStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, forStatement, parent.getDepth()+1, CodeElementType.FOR_STATEMENT, fileContent);
			parent.addStatement(child);
			Optional<ISwc4jAstVarDeclOrExpr> initializer = forStatement.getInit();
			if(initializer.isPresent()) {
				if(initializer.get() instanceof Swc4jAstVarDecl varDecl) {
					processForHead(sourceFolder, filePath, fileContent, child, varDecl.getDecls(), typeDeclarations);
				}
				else if(initializer.get() instanceof ISwc4jAstExpr expr) {
					AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, expr, CodeElementType.FOR_STATEMENT_INITIALIZER, container, activeVariableDeclarations, fileContent, typeDeclarations);
					child.addExpression(abstractExpression);
				}
			}
			Optional<ISwc4jAstExpr> expression = forStatement.getTest();
			if(expression.isPresent()) {
				AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, expression.get(), CodeElementType.FOR_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent, typeDeclarations);
				child.addExpression(abstractExpression);
			}
			Optional<ISwc4jAstExpr> updater = forStatement.getUpdate();
			if(updater.isPresent()) {
				AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, updater.get(), CodeElementType.FOR_STATEMENT_UPDATER, container, activeVariableDeclarations, fileContent, typeDeclarations);
				child.addExpression(abstractExpression);
			}
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			processStatement(sourceFolder, filePath, child, forStatement.getBody(), fileContent);
			removeAllFromActiveVariableDeclarations(variableDeclarations);
		}
		else if(statement instanceof Swc4jAstIfStmt ifStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, ifStatement, parent.getDepth()+1, CodeElementType.IF_STATEMENT, fileContent);
			parent.addStatement(child);
			AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, ifStatement.getTest(), CodeElementType.IF_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent, typeDeclarations);
			child.addExpression(abstractExpression);
			addStatementInVariableScopes(child);
			processStatement(sourceFolder, filePath, child, ifStatement.getCons(), fileContent);
			if(ifStatement.getAlt().isPresent()) {
				processStatement(sourceFolder, filePath, child, ifStatement.getAlt().get(), fileContent);
			}
		}
		else if(statement instanceof Swc4jAstSwitchStmt switchStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, switchStatement, parent.getDepth()+1, CodeElementType.SWITCH_STATEMENT, fileContent);
			parent.addStatement(child);
			AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, switchStatement.getDiscriminant(), CodeElementType.SWITCH_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent, typeDeclarations);
			child.addExpression(abstractExpression);
			addStatementInVariableScopes(child);
			List<Swc4jAstSwitchCase> switchCases = switchStatement.getCases();
			for(Swc4jAstSwitchCase switchCase : switchCases) {
				CompositeStatementObject child2 = new CompositeStatementObject(sourceFolder, filePath, switchCase, parent.getDepth()+1, CodeElementType.SWITCH_CASE, fileContent);
				child.addStatement(child2);
				if(switchCase.getTest().isPresent()) {
					AbstractExpression expression = new AbstractExpression(sourceFolder, filePath, switchCase.getTest().get(), CodeElementType.SWITCH_CASE_TEST, container, activeVariableDeclarations, fileContent, typeDeclarations);
					child2.addExpression(expression);
				}
				addStatementInVariableScopes(child2);
				for(ISwc4jAstStmt stmt : switchCase.getCons()) {
					processStatement(sourceFolder, filePath, child2, stmt, fileContent);
				}
			}
		}
		else if(statement instanceof Swc4jAstTryStmt tryStatement) {
			TryStatementObject child = new TryStatementObject(sourceFolder, filePath, tryStatement, parent.getDepth()+1, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			processStatement(sourceFolder, filePath, child, tryStatement.getBlock(), fileContent);
			removeAllFromActiveVariableDeclarations(variableDeclarations);
			Optional<Swc4jAstCatchClause> catchClause = tryStatement.getHandler();
			if(catchClause.isPresent()) {
				CompositeStatementObject catchClauseStatementObject = new CompositeStatementObject(sourceFolder, filePath, catchClause.get(), parent.getDepth()+1, CodeElementType.CATCH_CLAUSE, fileContent);
				child.addCatchClause(catchClauseStatementObject);
				parent.addStatement(catchClauseStatementObject);
				catchClauseStatementObject.setTryContainer(child);
				Optional<ISwc4jAstPat> param = catchClause.get().getParam();
				if(param.isPresent()) {
					ISwc4jAstPat pat = param.get();
					List<Swc4jAstBindingIdent> identifiers = VariableDeclaration.extractVariables(pat);
					Swc4jAstTsTypeAnn typeAnnotation = VariableDeclaration.extractTypeAnnotation(pat);
					for(Swc4jAstBindingIdent identifier : identifiers) {
						//the exception name without its type annotation, as in the AST, i.e., queryError in catch (queryError: any)
						VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, typeAnnotation, identifier, identifier.getId(), CodeElementType.VARIABLE_DECLARATION_EXPRESSION, container, activeVariableDeclarations, fileContent);
						catchClauseStatementObject.addVariableDeclaration(vd);
						AbstractExpression variableDeclarationName = new AbstractExpression(sourceFolder, filePath, identifier.getId(), CodeElementType.CATCH_CLAUSE_EXCEPTION_NAME, container, activeVariableDeclarations, fileContent, typeDeclarations);
						catchClauseStatementObject.addExpression(variableDeclarationName);
					}
				}
				addStatementInVariableScopes(catchClauseStatementObject);
				List<VariableDeclaration> catchClauseVariableDeclarations = catchClauseStatementObject.getVariableDeclarations();
				addAllInActiveVariableDeclarations(catchClauseVariableDeclarations);
				processStatement(sourceFolder, filePath, catchClauseStatementObject, catchClause.get().getBody(), fileContent);
				removeAllFromActiveVariableDeclarations(catchClauseVariableDeclarations);
			}
			Optional<Swc4jAstBlockStmt> finallyClause = tryStatement.getFinalizer();
			if(finallyClause.isPresent()) {
				CompositeStatementObject finallyBlockStatementObject = new CompositeStatementObject(sourceFolder, filePath, finallyClause.get(), parent.getDepth()+1, CodeElementType.FINALLY_BLOCK, fileContent);
				child.setFinallyClause(finallyBlockStatementObject);
				parent.addStatement(finallyBlockStatementObject);
				finallyBlockStatementObject.setTryContainer(child);
				//the statements of the finally block, like in Java, i.e., decoratorFinishedRef.v = true; in finally { decoratorFinishedRef.v = true; }
				addStatementInVariableScopes(finallyBlockStatementObject);
				for(ISwc4jAstStmt blockStatement : finallyClause.get().getStmts()) {
					processStatement(sourceFolder, filePath, finallyBlockStatementObject, blockStatement, fileContent);
				}
			}
		}
		else if(statement instanceof Swc4jAstWhileStmt whileStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, whileStatement, parent.getDepth()+1, CodeElementType.WHILE_STATEMENT, fileContent);
			parent.addStatement(child);
			AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, whileStatement.getTest(), CodeElementType.WHILE_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent, typeDeclarations);
			child.addExpression(abstractExpression);
			addStatementInVariableScopes(child);
			processStatement(sourceFolder, filePath, child, whileStatement.getBody(), fileContent);
		}
		else if(statement instanceof Swc4jAstWithStmt withStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, withStatement, parent.getDepth()+1, CodeElementType.WITH_STATEMENT, fileContent);
			parent.addStatement(child);
			AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, withStatement.getObj(), CodeElementType.VARIABLE_DECLARATION_EXPRESSION, container, activeVariableDeclarations, fileContent, typeDeclarations);
			child.addExpression(abstractExpression);
			addStatementInVariableScopes(child);
			processStatement(sourceFolder, filePath, child, withStatement.getBody(), fileContent);
		}
		else if(statement instanceof Swc4jAstVarDecl variableDecl && container instanceof ModuleContainer module && es5ClassConstructor(variableDecl)) {
			//the function expression of the declaration of an ES5 class is its constructor, and the declaration is the class,
			//i.e., export const MatrixEvent = function(...) {...} with utils.extend(MatrixEvent.prototype, {...}) (matrix-js-sdk 17dc1bda event.js)
			Swc4jAstFnExpr functionExpr = (Swc4jAstFnExpr)variableDecl.getDecls().get(0).getInit().get();
			processEs5Class(sourceFolder, filePath, es5ConstructorName(variableDecl), variableDecl, functionExpr, functionExpr.getFunction(), module, fileContent, typeDeclarations);
		}
		else if(statement instanceof Swc4jAstVarDecl variableDecl) {
			for(Swc4jAstVarDeclarator declarator : variableDecl.getDecls()) {
				if(declarator.getInit().isPresent()) {
					if(declarator.getInit().get() instanceof Swc4jAstArrowExpr arrowExpr) {
						List<Swc4jAstBindingIdent> identifiers = VariableDeclaration.extractVariables(declarator.getName());
						Swc4jAstTsTypeAnn typeAnnotation = VariableDeclaration.extractTypeAnnotation(declarator.getName());
						//Arrow function declaration style
						LocationInfo location = new LocationInfo(sourceFolder, filePath, variableDecl, CodeElementType.METHOD_DECLARATION, fileContent);
						String append = "";
						if(container instanceof UMLOperation) {
							append = "." + ((UMLOperation)container).getName();
						}
						else if(container instanceof LambdaExpressionObject lambda) {
							if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
								append = "." + ((UMLOperation)lambda.getOwner()).getName();
							}
						}
						UMLOperation operation = new UMLOperation(identifiers.get(0).getId().getSym(), location, container.getClassName() + append);
						if(variableDecl.getParent() instanceof Swc4jAstExportDecl) {
							operation.setVisibility(Visibility.PUBLIC);
						}
						else {
							operation.setVisibility(Visibility.PRIVATE);
						}
						//a function declared in a statement of an operation does not take the comment in the line before the statement, like in Java
						processArrowExpression(sourceFolder, filePath, activeVariableDeclarations, fileContent, typeDeclarations, arrowExpr, typeAnnotation, operation, comments, container instanceof ModuleContainer);
						int startSignatureOffset = variableDecl.getSpan().getStart();
						int endSignatureOffset = arrowExpr.getBody().getSpan().getStart();
						String text = fileContent.substring(startSignatureOffset, endSignatureOffset);
						operation.setActualSignature(text);
						if(container instanceof UMLOperation) {
							((UMLOperation)container).addNestedOperation(operation);
						}
						else if(container instanceof LambdaExpressionObject lambda) {
							lambda.addNestedOperation(operation);
							if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
								((UMLOperation)lambda.getOwner()).addNestedOperation(operation);
							}
							else if(lambda.getOwner() instanceof ModuleContainer module) {
								//a function declared in a callback of the module, i.e., a helper in describe('...', () => {...}) of a test file
								module.addNestedOperation(operation);
							}
						}
						else if(container instanceof ModuleContainer) {
							((ModuleContainer)container).addNestedOperation(operation);
						}
						return;
					}
					else if(functionInitializer(declarator.getInit().get()) instanceof Swc4jAstFnExpr functionExpr) {
						List<Swc4jAstBindingIdent> identifiers = VariableDeclaration.extractVariables(declarator.getName());
						//function expression declaration style
						LocationInfo location = new LocationInfo(sourceFolder, filePath, variableDecl, CodeElementType.METHOD_DECLARATION, fileContent);
						String append = "";
						if(container instanceof UMLOperation) {
							append = "." + ((UMLOperation)container).getName();
						}
						else if(container instanceof LambdaExpressionObject lambda) {
							if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
								append = "." + ((UMLOperation)lambda.getOwner()).getName();
							}
						}
						UMLOperation operation = new UMLOperation(identifiers.get(0).getId().getSym(), location, container.getClassName() + append);
						if(variableDecl.getParent() instanceof Swc4jAstExportDecl) {
							operation.setVisibility(Visibility.PUBLIC);
						}
						else {
							operation.setVisibility(Visibility.PRIVATE);
						}
						Swc4jAstFunction function = functionExpr.getFunction();
						//a function declared in a statement of an operation does not take the comment in the line before the statement, like in Java
						TypeScriptFileProcessor.processFunction(sourceFolder, filePath, function, activeVariableDeclarations, fileContent, operation, comments, container instanceof ModuleContainer, typeDeclarations);
						if(container instanceof UMLOperation) {
							((UMLOperation)container).addNestedOperation(operation);
						}
						else if(container instanceof LambdaExpressionObject lambda) {
							lambda.addNestedOperation(operation);
							if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
								((UMLOperation)lambda.getOwner()).addNestedOperation(operation);
							}
							else if(lambda.getOwner() instanceof ModuleContainer module) {
								//a function declared in a callback of the module, i.e., a helper in describe('...', () => {...}) of a test file
								module.addNestedOperation(operation);
							}
						}
						else if(container instanceof ModuleContainer) {
							((ModuleContainer)container).addNestedOperation(operation);
						}
					}
					//an object literal assigned to a pattern without names, i.e., var [] = { [Symbol.iterator]: () => {} }, is not a named class, but an anonymous class of the statement
					else if(withoutTypeAssertions(declarator.getInit().get()) instanceof Swc4jAstObjectLit objectLiteral && objectLiteral.getProps().size() > 0 &&
							!VariableDeclaration.extractVariables(declarator.getName()).isEmpty()) {
						//the class is the object literal, as in the AST; the declaration is a statement of the container
						LocationInfo location = new LocationInfo(sourceFolder, filePath, objectLiteral, CodeElementType.TYPE_DECLARATION, fileContent);
						List<UMLImport> imports = new ArrayList<>();
						String codePath = getAnonymousCodePath(objectLiteral, fileContent);
						UMLClass umlClass = new UMLClass(container.getClassName(), codePath, location, true, imports);
						umlClass.setObject(true);
						umlClass.setVisibility(Visibility.PUBLIC);
						processObjectLiteral(sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations, comments, objectLiteral, umlClass,
								new LocationInfo(sourceFolder, filePath, variableDecl, CodeElementType.VARIABLE_DECLARATION_STATEMENT, fileContent));
						//the object literals declared in the callbacks of the module statements are not classes (see addToContainer), so they remain statements,
						//and the declarations with more declarators remain statements, i.e., var _Symbol$iterator = {...}, _Symbol$iterator2 = slicedToArray(_Symbol$iterator, 0);
						if(PathFileUtils.isJavaScriptFile(umlClass.getSourceFile()) && umlClass.getOperations().size() > 0 && !declaredInModuleCallback(container) &&
								variableDecl.getDecls().size() == 1) {
							addToContainer(container, umlClass);
						}
						else {
							addToContainer(container, umlClass);
							StatementObject child = new StatementObject(sourceFolder, filePath, variableDecl, parent.getDepth()+1, CodeElementType.VARIABLE_DECLARATION_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
							parent.addStatement(child);
							addStatementInVariableScopes(child);
							addAllInActiveVariableDeclarations(child.getVariableDeclarations());
							addModuleAttribute(container, child);
						}
						return;
					}
					else if(declarator.getInit().get() instanceof Swc4jAstAssignExpr assignExpr && withoutTypeAssertions(assignExpr.getRight()) instanceof Swc4jAstObjectLit objectLiteral && objectLiteral.getProps().size() > 0 &&
							!VariableDeclaration.extractVariables(declarator.getName()).isEmpty()) {
						LocationInfo location = new LocationInfo(sourceFolder, filePath, objectLiteral, CodeElementType.TYPE_DECLARATION, fileContent);
						List<UMLImport> imports = new ArrayList<>();
						String codePath = getAnonymousCodePath(objectLiteral, fileContent);
						UMLClass umlClass = new UMLClass(container.getClassName(), codePath, location, true, imports);
						umlClass.setObject(true);
						umlClass.setVisibility(Visibility.PUBLIC);
						processObjectLiteral(sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations, comments, objectLiteral, umlClass,
								new LocationInfo(sourceFolder, filePath, variableDecl, CodeElementType.VARIABLE_DECLARATION_STATEMENT, fileContent));
						addToContainer(container, umlClass);
						StatementObject child = new StatementObject(sourceFolder, filePath, variableDecl, parent.getDepth()+1, CodeElementType.VARIABLE_DECLARATION_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
						parent.addStatement(child);
						addStatementInVariableScopes(child);
						addAllInActiveVariableDeclarations(child.getVariableDeclarations());
						addModuleAttribute(container, child);
						return;
					}
					else if(declarator.getInit().get() instanceof Swc4jAstCallExpr callExpr && callExpr.getCallee() instanceof Swc4jAstMemberExpr memberExpr &&
							memberExpr.getProp() instanceof Swc4jAstIdentName ident && jsExtension.contains(ident.getSym()) && objectLiteralArgument(callExpr)) {
						//jQuery: $.extend(target, object); merges object into target.
						for(Swc4jAstExprOrSpread arg : callExpr.getArgs()) {
							if(arg.getExpr() instanceof Swc4jAstObjectLit objectLiteral && objectLiteral.getProps().size() > 0) {
								createAnonymousClass(objectLiteral, sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations);
							}
						}
						return;
					}
					else if(declarator.getInit().get() instanceof Swc4jAstCallExpr callExpr && callExpr.getCallee() instanceof Swc4jAstIdent ident && ident.getSym().equals("useCallback") &&
							callExpr.getArgs().size() > 0 && callExpr.getArgs().get(0).getExpr() instanceof Swc4jAstArrowExpr arrowExpr) {
						List<Swc4jAstBindingIdent> identifiers = VariableDeclaration.extractVariables(declarator.getName());
						Swc4jAstTsTypeAnn typeAnnotation = VariableDeclaration.extractTypeAnnotation(declarator.getName());
						//Arrow function declaration style
						LocationInfo location = new LocationInfo(sourceFolder, filePath, variableDecl, CodeElementType.METHOD_DECLARATION, fileContent);
						String append = "";
						if(container instanceof UMLOperation) {
							append = "." + ((UMLOperation)container).getName();
						}
						else if(container instanceof LambdaExpressionObject lambda) {
							if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
								append = "." + ((UMLOperation)lambda.getOwner()).getName();
							}
						}
						UMLOperation operation = new UMLOperation(identifiers.get(0).getId().getSym(), location, container.getClassName() + append);
						if(variableDecl.getParent() instanceof Swc4jAstExportDecl) {
							operation.setVisibility(Visibility.PUBLIC);
						}
						else {
							operation.setVisibility(Visibility.PRIVATE);
						}
						//a function declared in a statement of an operation does not take the comment in the line before the statement, like in Java
						processArrowExpression(sourceFolder, filePath, activeVariableDeclarations, fileContent, typeDeclarations, arrowExpr, typeAnnotation, operation, comments, container instanceof ModuleContainer);
						int startSignatureOffset = variableDecl.getSpan().getStart();
						int endSignatureOffset = arrowExpr.getBody().getSpan().getStart();
						String text = fileContent.substring(startSignatureOffset, endSignatureOffset);
						operation.setActualSignature(text);
						if(container instanceof UMLOperation) {
							((UMLOperation)container).addNestedOperation(operation);
						}
						else if(container instanceof LambdaExpressionObject lambda) {
							lambda.addNestedOperation(operation);
							if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
								((UMLOperation)lambda.getOwner()).addNestedOperation(operation);
							}
							else if(lambda.getOwner() instanceof ModuleContainer module) {
								//a function declared in a callback of the module, i.e., a helper in describe('...', () => {...}) of a test file
								module.addNestedOperation(operation);
							}
						}
						else if(container instanceof ModuleContainer) {
							((ModuleContainer)container).addNestedOperation(operation);
						}
						return;
					}
				}
			}
			StatementObject child = new StatementObject(sourceFolder, filePath, variableDecl, parent.getDepth()+1, CodeElementType.VARIABLE_DECLARATION_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			addAllInActiveVariableDeclarations(child.getVariableDeclarations());
			addModuleAttribute(container, child);
		}
		//using x = ...; and await using x = ...; dispose the value at the end of the scope
		else if(statement instanceof Swc4jAstUsingDecl usingDecl) {
			StatementObject child = new StatementObject(sourceFolder, filePath, usingDecl, parent.getDepth()+1, CodeElementType.VARIABLE_DECLARATION_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			addAllInActiveVariableDeclarations(child.getVariableDeclarations());
			addModuleAttribute(container, child);
		}
		else if(statement instanceof Swc4jAstFnDecl functionDecl && container instanceof ModuleContainer module && es5ClassConstructor(functionDecl)) {
			//the function declaration of an ES5 class is its constructor, like the constructor of a class declaration,
			//i.e., function OlmEncryption(params) {...} with OlmEncryption.prototype.encryptMessage = async function(...) {...} (matrix-js-sdk 17dc1bda olm.js)
			processEs5Class(sourceFolder, filePath, functionDecl.getIdent().getSym(), functionDecl, functionDecl, functionDecl.getFunction(), module, fileContent, typeDeclarations);
		}
		else if(statement instanceof Swc4jAstFnDecl functionDecl) {
			String className = container.getClassName();
			UMLOperation nested = TypeScriptFileProcessor.processFunctionDeclaration(sourceFolder, filePath, functionDecl, activeVariableDeclarations, fileContent, className, comments, typeDeclarations);
			if(functionDecl.getParent() instanceof Swc4jAstExportDecl || container.getName().contains("exports")) {
				nested.setVisibility(Visibility.PUBLIC);
			}
			if(container instanceof UMLOperation) {
				((UMLOperation)container).addNestedOperation(nested);
			}
			else if(container instanceof LambdaExpressionObject lambda) {
				lambda.addNestedOperation(nested);
				if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
					((UMLOperation)lambda.getOwner()).addNestedOperation(nested);
				}
			}
			else if(container instanceof ModuleContainer) {
				((ModuleContainer)container).addNestedOperation(nested);
			}
		}
		else if(statement instanceof Swc4jAstTsInterfaceDecl interfaceDecl) {
			String typeName = interfaceDecl.getId().getSym();
			LocationInfo location = new LocationInfo(sourceFolder, filePath, interfaceDecl, CodeElementType.TYPE_DECLARATION, fileContent);
			List<UMLImport> imports = new ArrayList<>();
			UMLClass umlClass = new UMLClass(namespacePackage(container, interfaceDecl), typeName, location, true, imports);
			processComments(comments, umlClass);
			if(interfaceDecl.getParent() instanceof Swc4jAstExportDecl) {
				umlClass.setVisibility(Visibility.PUBLIC);
			}
			else {
				umlClass.setVisibility(Visibility.PRIVATE);
			}
			umlClass.setInterface(true);
			Swc4jAstTsInterfaceBody interfaceBody = interfaceDecl.getBody();
			List<ISwc4jAstTsTypeElement> typeElements = interfaceBody.getBody();
			processTypeElements(sourceFolder, filePath, fileContent, umlClass, typeElements);
			List<Swc4jAstTsExprWithTypeArgs> interfaces = interfaceDecl.getExtends();
			for(Swc4jAstTsExprWithTypeArgs inter : interfaces) {
				UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, inter);
				if(type != null) {
					umlClass.addImplementedInterface(type);
				}
			}
			Optional<Swc4jAstTsTypeParamDecl> typeParams = interfaceDecl.getTypeParams();
			if(typeParams.isPresent()) {
				List<Swc4jAstTsTypeParam> list = typeParams.get().getParams();
				for(Swc4jAstTsTypeParam param : list) {
					UMLTypeParameter umlTypeParameter = new UMLTypeParameter(sourceFolder, filePath, fileContent, param);
					umlClass.addTypeParameter(umlTypeParameter);
				}
			}
			addToContainer(container, umlClass);
		}
		else if(statement instanceof Swc4jAstTsModuleDecl moduleDecl) {
			ISwc4jAstTsModuleName moduleId = moduleDecl.getId();
			String typeName = null;
			if(moduleId instanceof Swc4jAstIdent ident) {
				typeName = ident.getSym();
			}
			else if(moduleId instanceof Swc4jAstStr str) {
				typeName = str.getValue();
			}
			LocationInfo location = new LocationInfo(sourceFolder, filePath, moduleDecl, CodeElementType.MODULE_DECLARATION, fileContent);
			List<UMLImport> imports = new ArrayList<>();
			UMLClass umlClass = new UMLClass(container.getClassName(), typeName, location, true, imports);
			if(moduleDecl.getParent() instanceof Swc4jAstExportDecl) {
				umlClass.setVisibility(Visibility.PUBLIC);
			}
			else {
				umlClass.setVisibility(Visibility.PRIVATE);
			}
			Optional<ISwc4jAstTsNamespaceBody> body = moduleDecl.getBody();
			if(body.isPresent()) {
				ISwc4jAstTsNamespaceBody namespaceBody = body.get();
				if(namespaceBody instanceof Swc4jAstTsModuleBlock moduleBlock) {
					CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, moduleBlock, 0, CodeElementType.BLOCK, fileContent);
					List<ISwc4jAstModuleItem> moduleItems = moduleBlock.getBody();
					for(ISwc4jAstModuleItem moduleItem : moduleItems) {
						processStatement(sourceFolder, filePath, child, moduleItem, fileContent);
					}
				}
				//the declarations of a dotted namespace, i.e., namespace a.b {...}, are in the block of its innermost namespace
				else if(namespaceBody instanceof Swc4jAstTsNamespaceDecl namespaceDecl) {
					ISwc4jAstTsNamespaceBody innerBody = namespaceDecl.getBody();
					while(innerBody instanceof Swc4jAstTsNamespaceDecl innerNamespaceDecl) {
						innerBody = innerNamespaceDecl.getBody();
					}
					if(innerBody instanceof Swc4jAstTsModuleBlock moduleBlock) {
						CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, moduleBlock, 0, CodeElementType.BLOCK, fileContent);
						for(ISwc4jAstModuleItem moduleItem : moduleBlock.getBody()) {
							processStatement(sourceFolder, filePath, child, moduleItem, fileContent);
						}
					}
				}
			}
		}
		else if(statement instanceof Swc4jAstClassDecl classDecl) {
			String typeName = classDecl.getIdent().getSym();
			LocationInfo location = new LocationInfo(sourceFolder, filePath, classDecl, CodeElementType.TYPE_DECLARATION, fileContent);
			List<UMLImport> imports = new ArrayList<>();
			UMLClass umlClass = new UMLClass(namespacePackage(container, classDecl), typeName, location, true, imports);
			if(classDecl.getParent() instanceof Swc4jAstExportDecl) {
				umlClass.setVisibility(Visibility.PUBLIC);
			}
			else {
				umlClass.setVisibility(Visibility.PRIVATE);
			}
			Swc4jAstClass clazz = classDecl.getClazz();
			Optional<Swc4jAstTsTypeParamDecl> typeParams = clazz.getTypeParams();
			if(typeParams.isPresent()) {
				List<Swc4jAstTsTypeParam> list = typeParams.get().getParams();
				for(Swc4jAstTsTypeParam param : list) {
					UMLTypeParameter umlTypeParameter = new UMLTypeParameter(sourceFolder, filePath, fileContent, param);
					umlClass.addTypeParameter(umlTypeParameter);
				}
			}
			processTypeScriptClass(sourceFolder, filePath, fileContent, typeDeclarations, umlClass, clazz, comments);
			addToContainer(container, umlClass);
			addToVisibleClasses(umlClass);
			if(container instanceof ModuleContainer) {
				umlClass.getImportedTypes().addAll(((ModuleContainer)container).getNestedImports());
			}
		}
		else if(statement instanceof Swc4jAstTsEnumDecl enumDecl) {
			String typeName = enumDecl.getId().getSym();
			LocationInfo location = new LocationInfo(sourceFolder, filePath, enumDecl, CodeElementType.ENUM_DECLARATION, fileContent);
			List<UMLImport> imports = new ArrayList<>();
			UMLClass umlClass = new UMLClass(namespacePackage(container, enumDecl), typeName, location, true, imports);
			//the comments of the enum and of its members, like the comments of an object literal and of its properties
			processComments(comments, umlClass);
			if(enumDecl.getParent() instanceof Swc4jAstExportDecl) {
				umlClass.setVisibility(Visibility.PUBLIC);
			}
			else {
				umlClass.setVisibility(Visibility.PRIVATE);
			}
			umlClass.setEnum(true);
			List<Swc4jAstTsEnumMember> members = enumDecl.getMembers();
			UMLType enumConstantType = UMLType.extractTypeObject(umlClass.getName(), PathFileUtils.getLang(filePath));
			for(Swc4jAstTsEnumMember member : members) {
				ISwc4jAstTsEnumMemberId id = member.getId();
				Optional<ISwc4jAstExpr> initializer = member.getInit();
				if(id instanceof Swc4jAstIdent ident) {
					VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, null, ident, container, activeVariableDeclarations, fileContent);
					vd.setEnumConstant(true);
					if(initializer.isPresent()) {
						AbstractExpression expr = new AbstractExpression(sourceFolder, filePath, initializer.get(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent, typeDeclarations);
						vd.setInitializer(expr);
					}
					LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, member, CodeElementType.ENUM_CONSTANT_DECLARATION, fileContent);
					UMLEnumConstant attribute = new UMLEnumConstant(vd.getVariableName(), enumConstantType, locationInfo, umlClass.getName());
					attribute.setVariableDeclaration(vd);
					attribute.setVisibility(Visibility.PRIVATE);
					umlClass.addEnumConstant(attribute);
				}
				else if(id instanceof Swc4jAstStr str) {
					VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, null, str, container, activeVariableDeclarations, fileContent);
					vd.setEnumConstant(true);
					if(initializer.isPresent()) {
						AbstractExpression expr = new AbstractExpression(sourceFolder, filePath, initializer.get(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent, typeDeclarations);
						vd.setInitializer(expr);
					}
					LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, member, CodeElementType.ENUM_CONSTANT_DECLARATION, fileContent);
					UMLEnumConstant attribute = new UMLEnumConstant(vd.getVariableName(), enumConstantType, locationInfo, umlClass.getName());
					attribute.setVariableDeclaration(vd);
					attribute.setVisibility(Visibility.PRIVATE);
					umlClass.addEnumConstant(attribute);
				}
			}
			addToContainer(container, umlClass);
		}
		else if(statement instanceof Swc4jAstExportDecl exportDecl) {
			ISwc4jAstDecl decl = exportDecl.getDecl();
			processStatement(sourceFolder, filePath, parent, decl, fileContent);
		}
		else if(statement instanceof Swc4jAstNamedExport namedExport) {
			List<LeafExpression> specifiers = new ArrayList<>();
			for(ISwc4jAstExportSpecifier specifier : namedExport.getSpecifiers()) {
				if(specifier instanceof Swc4jAstExportNamedSpecifier namedSpecifier) {
					ISwc4jAstModuleExportName moduleExportName = namedSpecifier.getOrig();
					if(moduleExportName instanceof Swc4jAstIdent ident) {
						LeafExpression name = new LeafExpression(sourceFolder, filePath, ident, CodeElementType.SIMPLE_NAME, container, fileContent);
						specifiers.add(name);
					}
					else if(moduleExportName instanceof Swc4jAstStr str) {
						LeafExpression name = new LeafExpression(sourceFolder, filePath, str, CodeElementType.STRING_LITERAL, container, fileContent);
						specifiers.add(name);
					}
				}
				else if(specifier instanceof Swc4jAstExportNamespaceSpecifier namespaceSpecifier) {
					ISwc4jAstModuleExportName moduleExportName = namespaceSpecifier.getName();
					if(moduleExportName instanceof Swc4jAstIdent ident) {
						LeafExpression name = new LeafExpression(sourceFolder, filePath, ident, CodeElementType.SIMPLE_NAME, container, fileContent);
						specifiers.add(name);
					}
					else if(moduleExportName instanceof Swc4jAstStr str) {
						LeafExpression name = new LeafExpression(sourceFolder, filePath, str, CodeElementType.STRING_LITERAL, container, fileContent);
						specifiers.add(name);
					}
				}
				else if(specifier instanceof Swc4jAstExportDefaultSpecifier defaultSpecifier) {
					Swc4jAstIdent ident = defaultSpecifier.getExported();
					LeafExpression name = new LeafExpression(sourceFolder, filePath, ident, CodeElementType.SIMPLE_NAME, container, fileContent);
					specifiers.add(name);
				}
			}
			LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, namedExport, CodeElementType.NAMED_EXPORT, fileContent);
			UMLNamedExport export = new UMLNamedExport(locationInfo, specifiers);
			if(namedExport.getSrc().isPresent()) {
				Swc4jAstStr str = namedExport.getSrc().get();
				LeafExpression source = new LeafExpression(sourceFolder, filePath, str, CodeElementType.STRING_LITERAL, container, fileContent);
				export.setSource(source);
			}
			if(container instanceof ModuleContainer) {
				((ModuleContainer)container).addNamedExport(export);
			}
		}
		//export * from "./checks", a re-export of all names of the source module, i.e., a named export without specifiers
		else if(statement instanceof Swc4jAstExportAll exportAll) {
			LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, exportAll, CodeElementType.NAMED_EXPORT, fileContent);
			UMLNamedExport export = new UMLNamedExport(locationInfo, new ArrayList<>());
			LeafExpression source = new LeafExpression(sourceFolder, filePath, exportAll.getSrc(), CodeElementType.STRING_LITERAL, container, fileContent);
			export.setSource(source);
			if(container instanceof ModuleContainer) {
				((ModuleContainer)container).addNamedExport(export);
			}
		}
		else if(statement instanceof Swc4jAstExportDefaultDecl exportDefaultDecl) {
			ISwc4jAstDefaultDecl defaultDecl = exportDefaultDecl.getDecl();
			if(defaultDecl instanceof Swc4jAstFnExpr functionExpr) {
				LocationInfo location = new LocationInfo(sourceFolder, filePath, functionExpr, CodeElementType.METHOD_DECLARATION, fileContent);
				String name = functionExpr.getIdent().isPresent() ? functionExpr.getIdent().get().getSym() : "";
				String className = container.getClassName();
				UMLOperation nested = new UMLOperation(name, location, className);
				nested.setVisibility(Visibility.PUBLIC);
				Swc4jAstFunction function = functionExpr.getFunction();
				TypeScriptFileProcessor.processFunction(sourceFolder, filePath, function, activeVariableDeclarations, fileContent, nested, comments, typeDeclarations);
				if(container instanceof UMLOperation) {
					((UMLOperation)container).addNestedOperation(nested);
				}
				else if(container instanceof LambdaExpressionObject lambda) {
					lambda.addNestedOperation(nested);
					if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
						((UMLOperation)lambda.getOwner()).addNestedOperation(nested);
					}
				}
				else if(container instanceof ModuleContainer) {
					((ModuleContainer)container).addNestedOperation(nested);
				}
			}
			else if(defaultDecl instanceof Swc4jAstClassExpr classExpr) {
				String typeName = classExpr.getIdent().isPresent() ? classExpr.getIdent().get().getSym() : "";
				LocationInfo location = new LocationInfo(sourceFolder, filePath, classExpr, CodeElementType.TYPE_DECLARATION, fileContent);
				List<UMLImport> imports = new ArrayList<>();
				UMLClass umlClass = new UMLClass(namespacePackage(container, classExpr), typeName, location, true, imports);
				umlClass.setVisibility(Visibility.PUBLIC);
				Swc4jAstClass clazz = classExpr.getClazz();
				Optional<Swc4jAstTsTypeParamDecl> typeParams = clazz.getTypeParams();
				if(typeParams.isPresent()) {
					List<Swc4jAstTsTypeParam> list = typeParams.get().getParams();
					for(Swc4jAstTsTypeParam param : list) {
						UMLTypeParameter umlTypeParameter = new UMLTypeParameter(sourceFolder, filePath, fileContent, param);
						umlClass.addTypeParameter(umlTypeParameter);
					}
				}
				processTypeScriptClass(sourceFolder, filePath, fileContent, typeDeclarations, umlClass, clazz, comments);
				addToContainer(container, umlClass);
				if(container instanceof ModuleContainer) {
					umlClass.getImportedTypes().addAll(((ModuleContainer)container).getNestedImports());
				}
			}
			else if(defaultDecl instanceof Swc4jAstTsInterfaceDecl interfaceDecl) {
				processStatement(sourceFolder, filePath, parent, interfaceDecl, fileContent);
			}
		}
		else if(statement instanceof Swc4jAstExportDefaultExpr exportDefaultExpr) {
			StatementObject child = new StatementObject(sourceFolder, filePath, exportDefaultExpr, parent.getDepth()+1, CodeElementType.EXPORT_STATEMENT, container, activeVariableDeclarations, fileContent, typeDeclarations);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof Swc4jAstTsTypeAliasDecl typeAliasDecl && !declaresMembers(typeAliasDecl.getTypeAnn())) {
			//a type alias without an object type is a type alias, like in the other languages, i.e., type Kind = 'a' | 'b', type Handler = (e: Event) => void,
			//while a type alias of an object type is a class, as it is interchangeable with an interface, i.e., type P = { a: A } and interface P { a: A };
			//a type alias declared in a function or a callback belongs to it, like a class declared there
			String typeName = typeAliasDecl.getId().getSym();
			LocationInfo location = new LocationInfo(sourceFolder, filePath, typeAliasDecl, CodeElementType.TYPE_DECLARATION, fileContent);
			UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeAliasDecl.getTypeAnn(), 0);
			UMLTypeAlias typeAlias = new UMLTypeAlias(typeName, type, location);
			processComments(comments, typeAlias);
			typeAlias.setVisibility(typeAliasDecl.getParent() instanceof Swc4jAstExportDecl ? Visibility.PUBLIC : Visibility.PRIVATE);
			Optional<Swc4jAstTsTypeParamDecl> typeParams = typeAliasDecl.getTypeParams();
			if(typeParams.isPresent()) {
				for(Swc4jAstTsTypeParam param : typeParams.get().getParams()) {
					typeAlias.addTypeParameter(new UMLTypeParameter(sourceFolder, filePath, fileContent, param));
				}
			}
			if(container instanceof ModuleContainer module) {
				//the namespaces of the type alias, which the module class prefixes with its package, like the type declarations
				typeAlias.setPackageName(namespaces(typeAliasDecl));
				module.addTypeAlias(typeAlias);
			}
			else {
				typeAlias.setPackageName(container.getClassName());
				addToContainer(container, typeAlias);
			}
		}
		else if(statement instanceof Swc4jAstTsTypeAliasDecl typeAliasDecl) {
			String typeName = typeAliasDecl.getId().getSym();
			LocationInfo location = new LocationInfo(sourceFolder, filePath, typeAliasDecl, CodeElementType.TYPE_DECLARATION, fileContent);
			List<UMLImport> imports = new ArrayList<>();
			UMLClass umlClass = new UMLClass(namespacePackage(container, typeAliasDecl), typeName, location, true, imports);
			processComments(comments, umlClass);
			if(typeAliasDecl.getParent() instanceof Swc4jAstExportDecl) {
				umlClass.setVisibility(Visibility.PUBLIC);
			}
			else {
				umlClass.setVisibility(Visibility.PRIVATE);
			}
			umlClass.setTypeAlias(true);
			ISwc4jAstTsType typeAnnotation = typeAliasDecl.getTypeAnn();
			if(typeAnnotation instanceof Swc4jAstTsTypeLit typeLiteral) {
				processTypeLiteral(sourceFolder, filePath, fileContent, umlClass, typeLiteral);
			}
			else if(typeAnnotation instanceof Swc4jAstTsIntersectionType intersectionType) {
				for(ISwc4jAstTsType type : intersectionType.getTypes()) {
					Swc4jAstTsTypeLit typeLiteral = memberTypeLiteral(type);
					if(typeLiteral != null) {
						processTypeLiteral(sourceFolder, filePath, fileContent, umlClass, typeLiteral);
					}
				}
				UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeAnnotation, 0);
				umlClass.setFunctionType(type);
			}
			else if(typeAnnotation instanceof Swc4jAstTsUnionType unionType) {
				int unionMember = 0;
				for(ISwc4jAstTsType type : unionType.getTypes()) {
					Swc4jAstTsTypeLit typeLiteral = memberTypeLiteral(type);
					if(typeLiteral != null) {
						int attributes = umlClass.getAttributes().size();
						processTypeLiteral(sourceFolder, filePath, fileContent, umlClass, typeLiteral);
						//the attributes of each member of the union keep their member, since several members declare attributes with the same name
						for(int i=attributes; i<umlClass.getAttributes().size(); i++) {
							umlClass.getAttributes().get(i).setUnionMember(unionMember);
						}
						unionMember++;
					}
				}
				UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeAnnotation, 0);
				umlClass.setFunctionType(type);
			}
			else {
				UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeAnnotation, 0);
				umlClass.setFunctionType(type);
			}
			Optional<Swc4jAstTsTypeParamDecl> typeParams = typeAliasDecl.getTypeParams();
			if(typeParams.isPresent()) {
				List<Swc4jAstTsTypeParam> list = typeParams.get().getParams();
				for(Swc4jAstTsTypeParam param : list) {
					UMLTypeParameter umlTypeParameter = new UMLTypeParameter(sourceFolder, filePath, fileContent, param);
					umlClass.addTypeParameter(umlTypeParameter);
				}
			}
			addToContainer(container, umlClass);
		}
		else if(statement instanceof Swc4jAstImportDecl importDecl) {
			String source = importDecl.getSrc().getValue();
			for(ISwc4jAstImportSpecifier specifier : importDecl.getSpecifiers()) {
				UMLImport umlImport = null;
				if(specifier instanceof Swc4jAstImportDefaultSpecifier defaultSpecifier) {
					Swc4jAstIdent ident = defaultSpecifier.getLocal();
					LocationInfo location = new LocationInfo(sourceFolder, filePath, ident, CodeElementType.IMPORT_DECLARATION, fileContent);
					umlImport = new UMLImport(source + "." + ident.getSym(), false, false, location);
				}
				else if(specifier instanceof Swc4jAstImportNamedSpecifier namedSpecifier) {
					Swc4jAstIdent ident = namedSpecifier.getLocal();
					Optional<ISwc4jAstModuleExportName> imported = namedSpecifier.getImported();
					LocationInfo location = new LocationInfo(sourceFolder, filePath, ident, CodeElementType.IMPORT_DECLARATION, fileContent);
					umlImport = new UMLImport(source + "." + ident.getSym(), false, true, location);
				}
				else if(specifier instanceof Swc4jAstImportStarAsSpecifier star) {
					Swc4jAstIdent ident = star.getLocal();
					LocationInfo location = new LocationInfo(sourceFolder, filePath, ident, CodeElementType.IMPORT_DECLARATION, fileContent);
					umlImport = new UMLImport(source + "." + ident.getSym(), true, false, location);
				}
				if(container instanceof ModuleContainer) {
					((ModuleContainer)container).addNestedImport(umlImport);
				}
			}
		}
		else if(statement instanceof Swc4jAstTsImportEqualsDecl importDecl) {
			Swc4jAstIdent ident = importDecl.getId();
			LocationInfo location = new LocationInfo(sourceFolder, filePath, importDecl, CodeElementType.IMPORT_DECLARATION, fileContent);
			UMLImport umlImport = new UMLImport(ident.getSym(), false, false, location);
			if(container instanceof ModuleContainer) {
				((ModuleContainer)container).addNestedImport(umlImport);
			}
		}
	}

	private static void processArrowExpression(String sourceFolder, String filePath, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent,
			List<UMLClass> typeDeclarations, Swc4jAstArrowExpr arrowExpr, Swc4jAstTsTypeAnn typeAnnotation,
			UMLOperation operation, List<UMLComment> comments) {
		processArrowExpression(sourceFolder, filePath, activeVariableDeclarations, fileContent, typeDeclarations, arrowExpr, typeAnnotation, operation, comments, true);
	}

	private static void processArrowExpression(String sourceFolder, String filePath, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent,
			List<UMLClass> typeDeclarations, Swc4jAstArrowExpr arrowExpr, Swc4jAstTsTypeAnn typeAnnotation,
			UMLOperation operation, List<UMLComment> comments, boolean leadingComment) {
		processComments(comments, operation, leadingComment);
		if(arrowExpr.getReturnType().isPresent()) {
			UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, arrowExpr.getReturnType().get().getTypeAnn(), 0);
			UMLParameter returnParameter = new UMLParameter("return", type, "return", false);
			operation.addParameter(returnParameter);
		}
		else if(typeAnnotation != null) {
			UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeAnnotation.getTypeAnn(), 0);
			UMLParameter returnParameter = new UMLParameter("return", type, "return", false);
			operation.addParameter(returnParameter);
		}
		Optional<Swc4jAstTsTypeParamDecl> typeParams = arrowExpr.getTypeParams();
		if(typeParams.isPresent()) {
			List<Swc4jAstTsTypeParam> list = typeParams.get().getParams();
			for(Swc4jAstTsTypeParam param : list) {
				UMLTypeParameter umlTypeParameter = new UMLTypeParameter(sourceFolder, filePath, fileContent, param);
				operation.addTypeParameter(umlTypeParameter);
			}
		}
		List<ISwc4jAstPat> params = arrowExpr.getParams();
		for(ISwc4jAstPat param : params) {
			List<Swc4jAstBindingIdent> identifiers = VariableDeclaration.extractVariables(param);
			List<UMLAttribute> attributes = new ArrayList<>();
			Swc4jAstTsTypeAnn typeAnnotation2 = VariableDeclaration.extractTypeAnnotation(param);
			if(typeAnnotation2 != null) {
				UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeAnnotation2.getTypeAnn(), 0);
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
					parameter = new VariableDeclaration(sourceFolder, filePath, attributes.get(index).getType(), identifier, true, operation, activeVariableDeclarations, fileContent);
				}
				else {
					parameter = new VariableDeclaration(sourceFolder, filePath, typeAnnotation2, identifier, true, operation, activeVariableDeclarations, fileContent);
				}
				if(parameter.getType() != null) {
					UMLParameter umlParameter = new UMLParameter(parameter.getVariableName(), parameter.getType(), "in", false);
					parameter.setParameter(true);
					umlParameter.setVariableDeclaration(parameter);
					operation.addParameter(umlParameter);
				}
				else {
					UMLParameter umlParameter = new UMLParameter(parameter.getVariableName(), new InferredType(), "in", false);
					parameter.setParameter(true);
					umlParameter.setVariableDeclaration(parameter);
					operation.addParameter(umlParameter);
				}
				index++;
			}
		}
		ISwc4jAstBlockStmtOrExpr body = arrowExpr.getBody();
		if(body instanceof Swc4jAstBlockStmt blockStmt) {
			OperationBody operationBody = new TypeScriptOperationBody(sourceFolder, filePath, blockStmt, operation, activeVariableDeclarations, fileContent, typeDeclarations);
			operation.setBody(operationBody);
		}
		else if(body instanceof ISwc4jAstExpr expr) {
			for(VariableDeclaration v : operation.getParameterDeclarationList()) {
				if(activeVariableDeclarations.containsKey(v.getVariableName())) {
					activeVariableDeclarations.get(v.getVariableName()).add(v);
				}
				else {
					Set<VariableDeclaration> set = new HashSet<VariableDeclaration>();
					set.add(v);
					activeVariableDeclarations.put(v.getVariableName(), set);
				}
			}
			AbstractExpression bodyExpr = new AbstractExpression(sourceFolder, filePath, expr, CodeElementType.FUNCTION_INITIALIZER_EXPRESSION, operation, activeVariableDeclarations, fileContent, typeDeclarations);
			operation.setDefaultExpression(bodyExpr);
		}
	}

	//the expression of an expression that only adds type information, so that an object literal is the class of its declaration also with a type,
	//i.e., export const fixtures = { ... } satisfies Fixture (uwazi 5a33259d), { ... } as const and { ... } as Type
	private static ISwc4jAstExpr withoutTypeAssertions(ISwc4jAstExpr expression) {
		while(true) {
			if(expression instanceof Swc4jAstTsSatisfiesExpr satisfiesExpr) {
				expression = satisfiesExpr.getExpr();
			}
			else if(expression instanceof Swc4jAstTsConstAssertion constAssertion) {
				expression = constAssertion.getExpr();
			}
			else if(expression instanceof Swc4jAstTsAsExpr asExpr) {
				expression = asExpr.getExpr();
			}
			else {
				return expression;
			}
		}
	}

	private static boolean objectLiteralArgument(Swc4jAstCallExpr callExpr) {
		for(Swc4jAstExprOrSpread arg : callExpr.getArgs()) {
			if(arg.getExpr() instanceof Swc4jAstObjectLit objectLiteral && objectLiteral.getProps().size() > 0)
				return true;
		}
		return false;
	}

	//the getters and setters of object literals, which are operations named after their properties, like the accessors of classes,
	//i.e., get length() { return Object.keys(this.data).length; } in MockStorageApi.prototype = { ... } (matrix-js-sdk 17dc1bda)
	private static UMLOperation processAccessorProp(String sourceFolder, String filePath, ISwc4jAst accessor, ISwc4jAstPropName key, Optional<Swc4jAstTsTypeAnn> returnType,
			ISwc4jAstPat param, Optional<Swc4jAstBlockStmt> body, UMLAbstractClass umlClass, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent,
			List<UMLComment> comments, List<UMLClass> typeDeclarations) {
		LocationInfo location = new LocationInfo(sourceFolder, filePath, accessor, CodeElementType.METHOD_DECLARATION, fileContent);
		UMLOperation operation = new UMLOperation(extractString(key, fileContent), location, umlClass.getName());
		if(umlClass instanceof UMLAnonymousClass anonymous) {
			operation.setAnonymousClassContainer(anonymous);
		}
		operation.setVisibility(Visibility.PUBLIC);
		processComments(comments, operation, true);
		if(returnType.isPresent()) {
			UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, returnType.get().getTypeAnn(), 0);
			operation.addParameter(new UMLParameter("return", type, "return", false));
		}
		if(param != null) {
			Swc4jAstTsTypeAnn typeAnnotation = VariableDeclaration.extractTypeAnnotation(param);
			for(Swc4jAstBindingIdent identifier : VariableDeclaration.extractVariables(param)) {
				VariableDeclaration parameter = new VariableDeclaration(sourceFolder, filePath, typeAnnotation, identifier, true, operation, activeVariableDeclarations, fileContent);
				parameter.setParameter(true);
				if(parameter.getType() != null) {
					UMLParameter umlParameter = new UMLParameter(parameter.getVariableName(), parameter.getType(), "in", false);
					umlParameter.setVariableDeclaration(parameter);
					operation.addParameter(umlParameter);
				}
			}
		}
		if(body.isPresent()) {
			operation.setBody(new TypeScriptOperationBody(sourceFolder, filePath, body.get(), operation, activeVariableDeclarations, fileContent, typeDeclarations));
		}
		int startSignatureOffset = accessor.getSpan().getStart();
		int endSignatureOffset = body.isPresent() ? body.get().getSpan().getStart() + 1 : accessor.getSpan().getEnd();
		operation.setActualSignature(fileContent.substring(startSignatureOffset, endSignatureOffset));
		return operation;
	}

	public static void processObjectLiteral(String sourceFolder, String filePath, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent,
			List<UMLClass> typeDeclarations, List<UMLComment> comments, Swc4jAstObjectLit objectLiteral, UMLAbstractClass umlClass, LocationInfo declaration) {
		//the comment in the line before the declaration of the object literal, wherever its braces start,
		//i.e., // Actions before const actions: ... = { ... } and const actions: ... =\n { ... } (pf2e 4a785a63 vehicle/sheet.ts)
		processComments(comments, umlClass, declaration);
		//the members take their comments from the object literal
		comments = umlClass.getComments();
		List<ISwc4jAstPropOrSpread> props = objectLiteral.getProps();
		for(ISwc4jAstPropOrSpread prop : props) {
			if(prop instanceof ISwc4jAstProp astProp) {
				if(astProp instanceof Swc4jAstAssignProp assignProp) {
					Swc4jAstIdent key = assignProp.getKey();
					VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, null, key, container, activeVariableDeclarations, fileContent);
					vd.setAttribute(true);
					LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, assignProp, CodeElementType.FIELD_DECLARATION, fileContent);
					UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), locationInfo, umlClass.getName());
					attribute.setVariableDeclaration(vd);
					attribute.setVisibility(Visibility.PRIVATE);
					ISwc4jAstExpr expr = assignProp.getValue();
					vd.setInitializer(new AbstractExpression(sourceFolder, filePath, expr, CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent, typeDeclarations));
					if(umlClass instanceof UMLAnonymousClass anonymous) {
						attribute.setAnonymousClassContainer(anonymous);
					}
					umlClass.addAttribute(attribute);
				}
				else if(astProp instanceof Swc4jAstGetterProp getterProp) {
					umlClass.addOperation(processAccessorProp(sourceFolder, filePath, getterProp, getterProp.getKey(), getterProp.getTypeAnn(), null, getterProp.getBody(),
							umlClass, activeVariableDeclarations, fileContent, comments, typeDeclarations));
				}
				else if(astProp instanceof Swc4jAstSetterProp setterProp) {
					umlClass.addOperation(processAccessorProp(sourceFolder, filePath, setterProp, setterProp.getKey(), Optional.empty(), setterProp.getParam(), setterProp.getBody(),
							umlClass, activeVariableDeclarations, fileContent, comments, typeDeclarations));
				}
				else if(astProp instanceof Swc4jAstMethodProp methodProp) {
					ISwc4jAstPropName key = methodProp.getKey();
					LocationInfo location = new LocationInfo(sourceFolder, filePath, methodProp, CodeElementType.METHOD_DECLARATION, fileContent);
					String name = extractString(key, fileContent);
					UMLOperation nested = new UMLOperation(name, location, umlClass.getName());
					if(umlClass instanceof UMLAnonymousClass anonymous) {
						nested.setAnonymousClassContainer(anonymous);
					}
					nested.setVisibility(Visibility.PUBLIC);
					Swc4jAstFunction function = methodProp.getFunction();
					TypeScriptFileProcessor.processFunction(sourceFolder, filePath, function, activeVariableDeclarations, fileContent, nested, comments, typeDeclarations);
					umlClass.addOperation(nested);
				}
				else if(astProp instanceof Swc4jAstKeyValueProp keyValueProp) {
					ISwc4jAstPropName key = keyValueProp.getKey();
					String name = extractString(key, fileContent);
					ISwc4jAstExpr expr = keyValueProp.getValue();
					if(expr instanceof Swc4jAstArrowExpr arrowExpr) {
						LocationInfo location = new LocationInfo(sourceFolder, filePath, keyValueProp, CodeElementType.METHOD_DECLARATION, fileContent);
						UMLOperation operation = new UMLOperation(name, location, umlClass.getName());
						if(umlClass instanceof UMLAnonymousClass anonymous) {
							operation.setAnonymousClassContainer(anonymous);
						}
						operation.setVisibility(Visibility.PUBLIC);
						processArrowExpression(sourceFolder, filePath, activeVariableDeclarations, fileContent, typeDeclarations, arrowExpr, null, operation, comments);
						int startSignatureOffset = keyValueProp.getSpan().getStart();
						int endSignatureOffset = arrowExpr.getBody().getSpan().getStart();
						String text = fileContent.substring(startSignatureOffset, endSignatureOffset);
						operation.setActualSignature(text);
						umlClass.addOperation(operation);
					}
					else if(expr instanceof Swc4jAstFnExpr functionExpr) {
						LocationInfo location = new LocationInfo(sourceFolder, filePath, functionExpr, CodeElementType.METHOD_DECLARATION, fileContent);
						UMLOperation operation = new UMLOperation(name, location, container.getClassName());
						operation.setVisibility(Visibility.PUBLIC);
						if(umlClass instanceof UMLAnonymousClass anonymous) {
							operation.setAnonymousClassContainer(anonymous);
						}
						Swc4jAstFunction function = functionExpr.getFunction();
						TypeScriptFileProcessor.processFunction(sourceFolder, filePath, function, activeVariableDeclarations, fileContent, operation, comments, typeDeclarations);
						umlClass.addOperation(operation);
					}
					else if (key instanceof Swc4jAstIdentName identName) {
						VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, null, identName, container, activeVariableDeclarations, fileContent);
						vd.setAttribute(true);
						LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, keyValueProp, CodeElementType.FIELD_DECLARATION, fileContent);
						UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), locationInfo, umlClass.getName());
						attribute.setVariableDeclaration(vd);
						attribute.setVisibility(Visibility.PRIVATE);
						vd.setInitializer(new AbstractExpression(sourceFolder, filePath, expr, CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent, typeDeclarations));
						for(UMLAnonymousClass anonymousClass : container.getAnonymousClassList()) {
							if(locationInfo.subsumes(anonymousClass.getLocationInfo())) {
								attribute.addAnonymousClass(anonymousClass);
								anonymousClass.addParentContainer(attribute);
							}
						}
						if(umlClass instanceof UMLAnonymousClass anonymous) {
							attribute.setAnonymousClassContainer(anonymous);
						}
						umlClass.addAttribute(attribute);
					}
				}
				else if(astProp instanceof Swc4jAstIdent ident) {
					VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, null, ident, container, activeVariableDeclarations, fileContent);
					vd.setAttribute(true);
					LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, ident, CodeElementType.FIELD_DECLARATION, fileContent);
					UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), locationInfo, umlClass.getName());
					attribute.setVariableDeclaration(vd);
					attribute.setVisibility(Visibility.PRIVATE);
					if(umlClass instanceof UMLAnonymousClass anonymous) {
						attribute.setAnonymousClassContainer(anonymous);
					}
					umlClass.addAttribute(attribute);
				}
			}
			else if(prop instanceof Swc4jAstSpreadElement spread) {
				if(spread.getExpr() instanceof Swc4jAstIdent ident) {
					VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, null, ident, container, activeVariableDeclarations, fileContent);
					vd.setAttribute(true);
					LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, spread, CodeElementType.FIELD_DECLARATION, fileContent);
					UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), locationInfo, umlClass.getName());
					attribute.setVariableDeclaration(vd);
					attribute.setVisibility(Visibility.PRIVATE);
					if(umlClass instanceof UMLAnonymousClass anonymous) {
						attribute.setAnonymousClassContainer(anonymous);
					}
					umlClass.addAttribute(attribute);
				}
			}
		}
	}

	//like in the other languages, a comment belongs only to the innermost code element containing it,
	//so the comments of a code element are moved from the comment list of its enclosing code element
	public static void processComments(List<UMLComment> comments, CommentProvider operation) {
		processComments(comments, operation, true);
	}

	//leadingComment: whether the code element takes the comment in the line before it
	public static void processComments(List<UMLComment> comments, CommentProvider operation, boolean leadingComment) {
		processComments(comments, operation, leadingComment ? operation.getLocationInfo() : null);
	}

	//leadingLocation: the code element whose line before holds the comment the code element takes, or null when it takes none
	private static void processComments(List<UMLComment> comments, CommentProvider operation, LocationInfo leadingLocation) {
		List<UMLComment> movedComments = new ArrayList<UMLComment>();
		//like in Java, anonymous classes (object literals) do not take the comment in the line before them
		boolean anonymousClass = operation.getLocationInfo().getCodeElementType().equals(CodeElementType.ANONYMOUS_CLASS_DECLARATION);
		for(UMLComment comment : comments) {
			//the comment in the line before is alone on its line, and not the end-of-line comment of the code before, i.e., of the signature f(): Promise<any> { // TODO: Types
			//for the object literal const params = {...} in the next line (matrix-js-sdk 17dc1bda)
			if(operation.getLocationInfo().subsumes(comment.getLocationInfo()) || (leadingLocation != null && !anonymousClass && !comment.isEndOfLine() && leadingLocation.nextLine(comment.getLocationInfo()))) {
				operation.getComments().add(comment);
				movedComments.add(comment);
				if(comment.getText().contains("@private") && leadingLocation != null && leadingLocation.nextLine(comment.getLocationInfo())) {
					if(operation instanceof UMLOperation op) {
						op.setVisibility(Visibility.PRIVATE);
					}
				}
			}
		}
		if(!movedComments.isEmpty()) {
			comments.removeAll(movedComments);
		}
	}

	//lambdas do not own comments, they expose the comments of their owner within their range
	private static List<UMLComment> commentList(VariableDeclarationContainer container) {
		while(container instanceof LambdaExpressionObject lambda && lambda.getOwner() != null) {
			container = lambda.getOwner();
		}
		return container.getComments();
	}

	//a variable declared in the module is an attribute of the module, also when its object literal initializer is an object class,
	//i.e., const uninitialized: ApolloQueryResult<any> = { loading: true, ... };
	private static void addModuleAttribute(VariableDeclarationContainer container, StatementObject child) {
		if(container instanceof ModuleContainer && child.getVariableDeclarations().size() > 0) {
			VariableDeclaration vd = child.getVariableDeclarations().get(0);
			vd.setAttribute(true);
			UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), vd.getLocationInfo(), container.getName());
			attribute.setVariableDeclaration(vd);
			attribute.setVisibility(Visibility.PRIVATE);
			//like the classes, type aliases and functions of the module, the attribute takes its leading comment from the module,
			//i.e., /** The `detail.code` of each error ... */ export const ERROR_CODES = { ... }
			processComments(container.getComments(), attribute);
			for(UMLAnonymousClass anonymousClass : container.getAnonymousClassList()) {
				if(attribute.getLocationInfo().subsumes(anonymousClass.getLocationInfo())) {
					attribute.addAnonymousClass(anonymousClass);
					anonymousClass.addParentContainer(attribute);
				}
			}
			((ModuleContainer)container).addNestedAttribute(attribute);
		}
	}

	private static boolean declaredInModuleCallback(VariableDeclarationContainer container) {
		return container instanceof LambdaExpressionObject lambda && !(lambda.getOwner() instanceof UMLOperation);
	}

	//the aliased type declares members: an object type, or an intersection or union with an object type member
	private static boolean declaresMembers(ISwc4jAstTsType typeAnnotation) {
		if(typeAnnotation instanceof Swc4jAstTsTypeLit) {
			return true;
		}
		if(typeAnnotation instanceof Swc4jAstTsIntersectionType intersectionType) {
			return intersectionType.getTypes().stream().anyMatch(type -> memberTypeLiteral(type) != null);
		}
		if(typeAnnotation instanceof Swc4jAstTsUnionType unionType) {
			return unionType.getTypes().stream().anyMatch(type -> memberTypeLiteral(type) != null);
		}
		return false;
	}

	//like the C++ namespaces, the namespaces and modules enclosing a type declaration form its package, i.e., helpers.d.foundry.utils
	//for interface MergeObjectOptions in declare global { module foundry { module utils {...} } } of helpers.d.ts, without the global
	//declarations and the modules named by strings, i.e., declare module "@actor" {...}
	private static String namespacePackage(VariableDeclarationContainer container, ISwc4jAst declaration) {
		String namespaces = namespaces(declaration);
		return namespaces.isEmpty() ? container.getClassName() : container.getClassName() + "." + namespaces;
	}

	//the dotted names of the namespaces and modules enclosing a declaration, i.e., foundry.utils
	private static String namespaces(ISwc4jAst declaration) {
		List<String> names = new ArrayList<>();
		for(ISwc4jAst parent = declaration.getParent(); parent != null; parent = parent.getParent()) {
			if(parent instanceof Swc4jAstTsModuleDecl moduleDecl) {
				if(!moduleDecl.isGlobal() && moduleDecl.getId() instanceof Swc4jAstIdent ident) {
					names.add(0, ident.getSym());
				}
			}
			else if(parent instanceof Swc4jAstTsNamespaceDecl namespaceDecl) {
				names.add(0, namespaceDecl.getId().getSym());
			}
			else if(!(parent instanceof Swc4jAstTsModuleBlock) && !(parent instanceof Swc4jAstExportDecl)) {
				break;
			}
		}
		return String.join(".", names);
	}

	private static void addToContainer(VariableDeclarationContainer container, UMLClass umlClass) {
		if(container instanceof UMLOperation) {
			((UMLOperation)container).addNestedClass(umlClass);
		}
		else if(container instanceof LambdaExpressionObject lambda) {
			if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
				((UMLOperation)lambda.getOwner()).addNestedClass(umlClass);
			}
			else if(!umlClass.isObject()) {
				//the types declared in the callbacks of the module statements, i.e., in describe('...', () => {...}), at any depth of nested callbacks
				//(not the object literals, whose differences are not computed in the callbacks of the tests)
				VariableDeclarationContainer owner = lambda.getOwner();
				while(owner instanceof LambdaExpressionObject ownerLambda) {
					owner = ownerLambda.getOwner();
				}
				if(owner instanceof ModuleContainer module) {
					module.addNestedClassDeclaredInCallback(umlClass, lambda);
				}
			}
		}
		else if(container instanceof ModuleContainer) {
			((ModuleContainer)container).addNestedClass(umlClass);
		}
	}

	//like the classes, the type aliases declared in a function belong to it, and the ones declared in the callbacks of the module statements to the module or to the callbacks
	private static void addToContainer(VariableDeclarationContainer container, UMLTypeAlias typeAlias) {
		if(container instanceof UMLOperation operation) {
			operation.addTypeAlias(typeAlias);
		}
		else if(container instanceof LambdaExpressionObject lambda) {
			if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation operation) {
				operation.addTypeAlias(typeAlias);
			}
			else {
				VariableDeclarationContainer owner = lambda.getOwner();
				while(owner instanceof LambdaExpressionObject ownerLambda) {
					owner = ownerLambda.getOwner();
				}
				if(owner instanceof ModuleContainer module) {
					module.addTypeAliasDeclaredInCallback(typeAlias, lambda);
				}
			}
		}
	}

	//a class expression is an anonymous class of the statement, like an object literal, i.e., return class { static {...} }, _decorated_class;
	public static UMLAnonymousClass createAnonymousClass(Swc4jAstClassExpr node, String sourceFolder, String filePath, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		LocationInfo location = new LocationInfo(sourceFolder, filePath, node, CodeElementType.ANONYMOUS_CLASS_DECLARATION, fileContent);
		for(UMLAnonymousClass anonymous : container.getAnonymousClassList()) {
			if(anonymous.getLocationInfo().equals(location)) {
				return anonymous;
			}
		}
		String codePath = node.getIdent().isPresent() ? node.getIdent().get().getSym() : getAnonymousCodePath(node, fileContent);
		UMLAnonymousClass anonymousClass = new UMLAnonymousClass(container.getClassName(), codePath, codePath, location, new ArrayList<>());
		processClassMembers(sourceFolder, filePath, fileContent, anonymousClass, node.getClazz().getBody(), typeDeclarations, commentList(container), container, activeVariableDeclarations);
		//registered like the anonymous classes of the object literals
		if(container instanceof LambdaExpressionObject lambda) {
			VariableDeclarationContainer owner = lambda.getOwner();
			owner.getAnonymousClassList().add(anonymousClass);
			while(owner instanceof LambdaExpressionObject parentLambda && parentLambda.getOwner() != null) {
				parentLambda.getOwner().getAnonymousClassList().add(anonymousClass);
				owner = parentLambda.getOwner();
			}
		}
		else {
			container.getAnonymousClassList().add(anonymousClass);
		}
		anonymousClass.addParentContainer(container);
		return anonymousClass;
	}

	public static UMLAnonymousClass createAnonymousClass(Swc4jAstObjectLit node, String sourceFolder, String filePath, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		LocationInfo location = new LocationInfo(sourceFolder, filePath, node, CodeElementType.ANONYMOUS_CLASS_DECLARATION, fileContent);
		UMLAnonymousClass anonymousClass = null;
		boolean alreadyAdded = false;
		for(UMLAnonymousClass anonymous : container.getAnonymousClassList()) {
			if(anonymous.getLocationInfo().equals(location)) {
				alreadyAdded = true;
				anonymousClass = anonymous;
				break;
			}
		}
		if(anonymousClass == null) {
			List<UMLImport> imports = new ArrayList<>();
			String codePath = getAnonymousCodePath(node, fileContent);
			anonymousClass = new UMLAnonymousClass(container.getClassName(), codePath, codePath, location, imports);
			processObjectLiteral(sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations, commentList(container), node, anonymousClass, anonymousClass.getLocationInfo());
		}
		if(container instanceof LambdaExpressionObject lambda) {
			VariableDeclarationContainer owner = lambda.getOwner();
			owner.getAnonymousClassList().add(anonymousClass);
			while(owner instanceof LambdaExpressionObject parentLambda && parentLambda.getOwner() != null) {
				parentLambda.getOwner().getAnonymousClassList().add(anonymousClass);
				owner = parentLambda.getOwner();
			}
		}
		else if(!alreadyAdded) {
			container.getAnonymousClassList().add(anonymousClass);
		}
		if(!anonymousClass.getParentContainers().contains(container))
			anonymousClass.addParentContainer(container);
		return anonymousClass;
	}

	private static String getAnonymousCodePath(ISwc4jAst node, String fileContent) {
		String name = "";
		ISwc4jAst parent = node.getParent();
		while(parent != null) {
			//the constructor function of an ES5 class adds no name, like a constructor
			if(parent instanceof Swc4jAstFnDecl function && es5ClassConstructor(function)) {
			}
			else if(parent instanceof Swc4jAstVarDeclarator declarator && declarator.getParent() instanceof Swc4jAstVarDecl variableDecl && es5ClassConstructor(variableDecl)) {
			}
			//the statement giving the object literals to the prototype of an ES5 class adds no name, like a class body, only their methods do,
			//i.e., getId for utils.extend(MatrixEvent.prototype, { getId: function() {...} })
			else if(parent instanceof ISwc4jAstExpr expr && es5PrototypeStatement(expr)) {
			}
			else if(parent instanceof Swc4jAstFnDecl function) {
				String methodName = function.getIdent().getSym();
				if(name.isEmpty()) {
					name = methodName;
				}
				else {
					name = methodName + "." + name;
				}
			}
			else if(parent instanceof Swc4jAstClassMethod function) {
				String methodName = TypeScriptFileProcessor.memberName(function.getKey(), fileContent);
				if(name.isEmpty()) {
					name = methodName;
				}
				else {
					name = methodName + "." + name;
				}
			}
			else if(parent instanceof Swc4jAstVarDeclarator declarator) {
				List<Swc4jAstBindingIdent> identifiers = VariableDeclaration.extractVariables(declarator.getName());
				if(!identifiers.isEmpty()) {
					String fieldName = identifiers.get(0).getId().getSym();
					if(name.isEmpty()) {
						name = fieldName;
					}
					else {
						name = fieldName + "." + name;
					}
				}
			}
			else if(parent instanceof Swc4jAstKeyValueProp keyValueProp) {
				ISwc4jAstPropName key = keyValueProp.getKey();
				String keyValue = extractString(key, fileContent);
				if(name.isEmpty()) {
					name = keyValue;
				}
				else {
					name = keyValue + "." + name;
				}
			}
			else if(parent instanceof Swc4jAstCallExpr callExpr && callExpr.getCallee() instanceof Swc4jAstMemberExpr memberExpr && memberExpr.getProp() instanceof Swc4jAstIdentName ident) {
				String callName = ident.getSym();
				if(name.isEmpty()) {
					name = callName;
				}
				else {
					name = callName + "." + name;
				}
			}
			else if(parent instanceof Swc4jAstCallExpr callExpr && callExpr.getCallee() instanceof Swc4jAstIdent ident) {
				String callName = ident.getSym();
				if((callName.equals("it") || callName.equals("describe")) && callExpr.getArgs().size() > 0) {
					Swc4jAstExprOrSpread firstArg = callExpr.getArgs().get(0);
					String firstArgString = fileContent.substring(firstArg.getSpan().getStart(), firstArg.getSpan().getEnd());
					callName = callName + "(" + firstArgString + ")";
				}
				if(name.isEmpty()) {
					name = callName;
				}
				else {
					name = callName + "." + name;
				}
			}
			else if(parent instanceof Swc4jAstAssignExpr assignExpr && assignExpr.getLeft() instanceof Swc4jAstMemberExpr memberExpr) {
				//a method of an ES5 class adds its name, like a class method, i.e., buildRunnerSetters for SystemFormatter.prototype.buildRunnerSetters = function (...) {...}
				String leftName = es5ClassMethod(assignExpr) ? ((Swc4jAstIdentName)memberExpr.getProp()).getSym() : fileContent.substring(memberExpr.getSpan().getStart(), memberExpr.getSpan().getEnd());
				if(name.isEmpty()) {
					name = leftName;
				}
				else {
					name = leftName + "." + name;
				}
			}
			else if(parent instanceof Swc4jAstAssignExpr assignExpr && assignExpr.getLeft() instanceof Swc4jAstIdent ident) {
				String leftName = ident.getSym();
				if(name.isEmpty()) {
					name = leftName;
				}
				else {
					name = leftName + "." + name;
				}
			}
			else if(parent instanceof Swc4jAstExprOrSpread spread && spread.getParent() instanceof Swc4jAstCallExpr callExpr &&
					callExpr.getCallee() instanceof Swc4jAstMemberExpr memberExpr && memberExpr.getProp() instanceof Swc4jAstIdentName identName && identName.getSym().equals("_set") &&
					callExpr.getArgs().size() > 0) {
				Swc4jAstExprOrSpread firstArg = callExpr.getArgs().get(0);
				ISwc4jAstExpr expr = firstArg.getExpr();
				if(expr instanceof Swc4jAstStr str) {
					String firstArgString = str.getValue();
					if(name.isEmpty()) {
						name = firstArgString;
					}
					else {
						name = firstArgString + "." + name;
					}
				}
			}
			parent = parent.getParent();
		}
		return name.toString();
	}

	private static String extractString(ISwc4jAstPropName propName, String fileContent) {
		if(propName instanceof Swc4jAstBigInt bigInt) {
			return bigInt.asString();
		}
		else if(propName instanceof Swc4jAstComputedPropName computed) {
			ISwc4jAstExpr expr = computed.getExpr();
			String text = fileContent.substring(expr.getSpan().getStart(), expr.getSpan().getEnd());
			return text;
		}
		else if(propName instanceof Swc4jAstIdentName identName) {
			return identName.getSym();
		}
		else if(propName instanceof Swc4jAstNumber number) {
			return number.asString();
		}
		else if(propName instanceof Swc4jAstStr str) {
			return str.getValue();
		}
		return "";
	}

	private void processTypeScriptClass(String sourceFolder, String filePath, String fileContent,
			List<UMLClass> typeDeclarations, UMLClass umlClass, Swc4jAstClass clazz, List<UMLComment> comments) {
		processComments(comments, umlClass);
		umlClass.setAbstract(clazz.isAbstract());
		Optional<ISwc4jAstExpr> superclass = clazz.getSuperClass();
		if(superclass.isPresent()) {
			ISwc4jAstExpr expr = superclass.get();
			if(expr instanceof Swc4jAstIdent ident) {
				UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, ident, 0);
				umlClass.setSuperclass(type);
			}
			else if(expr instanceof Swc4jAstMemberExpr memberExpr) {
				String text = fileContent.substring(memberExpr.getSpan().getStart(), memberExpr.getSpan().getEnd());
				LocationInfo location = new LocationInfo(sourceFolder, filePath, memberExpr, CodeElementType.TYPE, fileContent);
				UMLType type = UMLType.extractTypeObject(text, "<", ">", location, PathFileUtils.getLang(filePath));
				umlClass.setSuperclass(type);
			}
		}
		List<Swc4jAstTsExprWithTypeArgs> interfaces = clazz.getImplements();
		for(Swc4jAstTsExprWithTypeArgs inter : interfaces) {
			UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, inter);
			if(type != null) {
				umlClass.addImplementedInterface(type);
			}
		}
		Optional<Swc4jAstTsTypeParamDecl> typeParams = clazz.getTypeParams();
		if(typeParams.isPresent()) {
			List<Swc4jAstTsTypeParam> list = typeParams.get().getParams();
			for(Swc4jAstTsTypeParam param : list) {
				UMLTypeParameter umlTypeParameter = new UMLTypeParameter(sourceFolder, filePath, fileContent, param);
				umlClass.addTypeParameter(umlTypeParameter);
			}
		}
		List<ISwc4jAstClassMember> typeElements = clazz.getBody();
		//the members take their comments from the class
		processClassMembers(sourceFolder, filePath, fileContent, umlClass, typeElements, typeDeclarations, umlClass.getComments());
	}

	//the utility types that keep the properties of their type literal as members, only optional, required or read-only
	private static final Set<String> MEMBER_UTILITY_TYPES = Set.of("Partial", "Required", "Readonly");

	//the type literal whose properties are members of the type alias, i.e., { namespace: string } and { sourceName: string; ... }
	//in type ConfigureStoreOptions = { namespace: string } & Partial<{ sourceName: string; ... }>
	private static Swc4jAstTsTypeLit memberTypeLiteral(ISwc4jAstTsType type) {
		if(type instanceof Swc4jAstTsTypeLit typeLiteral) {
			return typeLiteral;
		}
		if(type instanceof Swc4jAstTsTypeRef typeRef && typeRef.getTypeName() instanceof Swc4jAstIdent ident && MEMBER_UTILITY_TYPES.contains(ident.getSym()) &&
				typeRef.getTypeParams().isPresent() && typeRef.getTypeParams().get().getParams().size() == 1 &&
				typeRef.getTypeParams().get().getParams().get(0) instanceof Swc4jAstTsTypeLit typeLiteral) {
			return typeLiteral;
		}
		return null;
	}

	private void processTypeLiteral(String sourceFolder, String filePath, String fileContent, UMLClass umlClass,
			Swc4jAstTsTypeLit typeLiteral) {
		List<ISwc4jAstTsTypeElement> members = typeLiteral.getMembers();
		processTypeElements(sourceFolder, filePath, fileContent, umlClass, members);
	}

	private void processTypeElements(String sourceFolder, String filePath, String fileContent, UMLClass umlClass,
			List<ISwc4jAstTsTypeElement> members) {
		Map<UMLAttribute, Swc4jAstTsPropertySignature> propertySignatures = new IdentityHashMap<>();
		for(ISwc4jAstTsTypeElement member : members) {
			if(member instanceof Swc4jAstTsPropertySignature signature) {
				ISwc4jAstExpr key = signature.getKey();
				if(key instanceof Swc4jAstIdent ident && signature.getTypeAnn().isPresent()) {
					VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, signature.getTypeAnn().get(), ident, container, activeVariableDeclarations, fileContent);
					vd.setAttribute(true);
					LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, member, CodeElementType.FIELD_DECLARATION, fileContent);
					UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), locationInfo, umlClass.getName());
					attribute.setVariableDeclaration(vd);
					attribute.setVisibility(Visibility.PRIVATE);
					umlClass.addAttribute(attribute);
					propertySignatures.put(attribute, signature);
				}
				else if(key instanceof Swc4jAstStr string) {
					VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, signature.getTypeAnn().get(), string, container, activeVariableDeclarations, fileContent);
					vd.setAttribute(true);
					LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, member, CodeElementType.FIELD_DECLARATION, fileContent);
					UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), locationInfo, umlClass.getName());
					attribute.setVariableDeclaration(vd);
					attribute.setVisibility(Visibility.PRIVATE);
					umlClass.addAttribute(attribute);
					propertySignatures.put(attribute, signature);
				}
			}
			//the signatures belong to the declaring type, like its properties, so that a signature moved to another type is a moved operation,
			//i.e., onChange?(sort: SortValue): void of interface SortProps -> type CustomProps = { ...; onChange?(sort: SortValue): void } (start-ui-web e94236ec)
			else if(member instanceof Swc4jAstTsMethodSignature methodSignature) {
				UMLOperation operation = TypeScriptFileProcessor.processFunctionSignature(sourceFolder, filePath, methodSignature, activeVariableDeclarations, fileContent, umlClass.getName());
				umlClass.addOperation(operation);
			}
			else if(member instanceof Swc4jAstTsCallSignatureDecl callSignature) {
				UMLOperation operation = TypeScriptFileProcessor.processCallSignature(sourceFolder, filePath, callSignature, activeVariableDeclarations, fileContent, umlClass.getName());
				umlClass.addOperation(operation);
			}
			else if(member instanceof Swc4jAstTsConstructSignatureDecl constructSignature) {
				UMLOperation operation = TypeScriptFileProcessor.processConstructSignature(sourceFolder, filePath, constructSignature, activeVariableDeclarations, fileContent, umlClass.getName());
				umlClass.addOperation(operation);
			}
			else if(member instanceof Swc4jAstTsSetterSignature setterSignature) {
				UMLOperation operation = TypeScriptFileProcessor.processSetterSignature(sourceFolder, filePath, setterSignature, activeVariableDeclarations, fileContent, umlClass.getName());
				umlClass.addOperation(operation);
			}
			else if(member instanceof Swc4jAstTsGetterSignature getterSignature) {
				UMLOperation operation = TypeScriptFileProcessor.processGetterSignature(sourceFolder, filePath, getterSignature, activeVariableDeclarations, fileContent, umlClass.getName());
				umlClass.addOperation(operation);
			}
			else if(member instanceof Swc4jAstTsIndexSignature indexSignature) {
				List<ISwc4jAstTsFnParam> parameters = indexSignature.getParams();
				if(parameters.size() == 1 && indexSignature.getTypeAnn().isPresent()) {
					ISwc4jAstTsFnParam param = parameters.get(0);
					ISwc4jAstPat pat = null;
					if(param instanceof Swc4jAstArrayPat arrayPat) {
						pat = arrayPat;
					}
					else if(param instanceof Swc4jAstObjectPat objectPat) {
						pat = objectPat;
					}
					else if(param instanceof Swc4jAstRestPat restPat) {
						pat = restPat;
					}
					else if(param instanceof Swc4jAstBindingIdent identifier) {
						//the type of an index signature is the type of its values, i.e., unknown of [key: string]: unknown, not string of its key,
						//so the index signatures of different value types are not the same member (pf2e 4a785a63 CombatantFlags and TokenFlagsPF2e)
						Swc4jAstTsTypeAnn typeAnnotation = indexSignature.getTypeAnn().get();
						//the key of an index signature has no AST node of its own, the attribute is the index signature
						VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, typeAnnotation, identifier, member, CodeElementType.FIELD_DECLARATION, container, activeVariableDeclarations, fileContent);
						vd.setAttribute(true);
						LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, member, CodeElementType.FIELD_DECLARATION, fileContent);
						UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), locationInfo, umlClass.getName());
						attribute.setVariableDeclaration(vd);
						attribute.setVisibility(Visibility.PRIVATE);
						umlClass.addAttribute(attribute);
					}
					if(pat != null) {
						Swc4jAstTsTypeAnn typeAnnotation = VariableDeclaration.extractTypeAnnotation(pat);
						List<Swc4jAstBindingIdent> identifiers = VariableDeclaration.extractVariables(pat);
						for(Swc4jAstBindingIdent identifier : identifiers) {
							VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, typeAnnotation, identifier, member, CodeElementType.FIELD_DECLARATION, container, activeVariableDeclarations, fileContent);
							vd.setAttribute(true);
							LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, member, CodeElementType.FIELD_DECLARATION, fileContent);
							UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), locationInfo, umlClass.getName());
							attribute.setVariableDeclaration(vd);
							attribute.setVisibility(Visibility.PRIVATE);
							umlClass.addAttribute(attribute);
						}
					}
				}
			}
			else if(member instanceof Swc4jAstTsCallSignatureDecl callSignatureDecl) {

			}
			else if(member instanceof Swc4jAstTsConstructSignatureDecl constructSignatureDecl) {

			}
		}
		//like the class members, the members of an interface or type literal take their comments from it
		for(UMLAttribute attribute : umlClass.getAttributes()) {
			processComments(umlClass.getComments(), attribute);
			if(propertySignatures.containsKey(attribute) && !attribute.getComments().isEmpty()) {
				assignKeyPaths(propertySignatures.get(attribute), attribute.getName(), attribute.getComments(), attribute.getLocationInfo().getSourceFolder(), attribute.getLocationInfo().getFilePath(), fileContent);
			}
		}
		for(UMLOperation operation : umlClass.getOperations()) {
			processComments(umlClass.getComments(), operation);
		}
	}

	//the members of the type literals nested in a member are not code elements, i.e., schemas: { TeamMember: { /** Role */ role: ... } },
	//so a comment records the keys of the members enclosing it, which tell apart the comments with the same text in different nested members
	private static void assignKeyPaths(ISwc4jAst node, String keyPath, List<UMLComment> comments, String sourceFolder, String filePath, String fileContent) {
		for(ISwc4jAst child : node.getChildNodes()) {
			String childKeyPath = keyPath;
			if(child instanceof Swc4jAstTsPropertySignature signature) {
				LocationInfo location = new LocationInfo(sourceFolder, filePath, signature, CodeElementType.FIELD_DECLARATION, fileContent);
				List<UMLComment> nestedComments = new ArrayList<UMLComment>();
				for(UMLComment comment : comments) {
					if(location.subsumes(comment.getLocationInfo())) {
						nestedComments.add(comment);
					}
				}
				if(nestedComments.isEmpty()) {
					continue;
				}
				childKeyPath = keyPath + "." + keyName(signature.getKey());
				for(UMLComment comment : nestedComments) {
					comment.setKeyPath(childKeyPath);
				}
			}
			assignKeyPaths(child, childKeyPath, comments, sourceFolder, filePath, fileContent);
		}
	}

	private static String keyName(ISwc4jAstExpr key) {
		if(key instanceof Swc4jAstIdent ident) {
			return ident.getSym();
		}
		else if(key instanceof Swc4jAstStr str) {
			return str.getValue();
		}
		else if(key instanceof Swc4jAstNumber number) {
			return number.asString();
		}
		return key.toString();
	}

	//the class of an ES5 constructor function, located at its declaration, with the constructor located at the function
	private void processEs5Class(String sourceFolder, String filePath, String typeName, ISwc4jAst declaration, ISwc4jAst constructorNode, Swc4jAstFunction function,
			ModuleContainer module, String fileContent, List<UMLClass> typeDeclarations) {
		LocationInfo location = new LocationInfo(sourceFolder, filePath, declaration, CodeElementType.TYPE_DECLARATION, fileContent);
		UMLClass umlClass = new UMLClass(namespacePackage(container, declaration), typeName, location, true, new ArrayList<>());
		umlClass.setVisibility(declaration.getParent() instanceof Swc4jAstExportDecl ? Visibility.PUBLIC : Visibility.PRIVATE);
		processComments(comments, umlClass);
		LocationInfo constructorLocation = new LocationInfo(sourceFolder, filePath, constructorNode, CodeElementType.METHOD_DECLARATION, fileContent);
		UMLOperation constructor = new UMLOperation("constructor", constructorLocation, umlClass.getName());
		constructor.setConstructor(true);
		constructor.setVisibility(Visibility.PUBLIC);
		TypeScriptFileProcessor.processFunction(sourceFolder, filePath, function, activeVariableDeclarations, fileContent, constructor, umlClass.getComments(), typeDeclarations);
		addAttributesAssignedInConstructor(constructor, umlClass);
		umlClass.addOperation(constructor);
		umlClass.getImportedTypes().addAll(module.getNestedImports());
		addToContainer(container, umlClass);
		es5Classes.put(typeName, umlClass);
	}

	//the methods of the object literals given to the prototype of an ES5 class are methods of the class, like the functions assigned to the prototype,
	//i.e., getId for utils.extend(MatrixEvent.prototype, { getId: function() {...} }) and getSyncToken for MemoryStore.prototype = { getSyncToken: function() {...} }
	private void addPrototypeMethods(String sourceFolder, String filePath, Swc4jAstObjectLit objectLiteral, UMLClass es5Class, String fileContent, List<UMLClass> typeDeclarations) {
		for(ISwc4jAstPropOrSpread prop : objectLiteral.getProps()) {
			if(prop instanceof Swc4jAstGetterProp getterProp) {
				es5Class.addOperation(processAccessorProp(sourceFolder, filePath, getterProp, getterProp.getKey(), getterProp.getTypeAnn(), null, getterProp.getBody(),
						es5Class, activeVariableDeclarations, fileContent, comments, typeDeclarations));
			}
			else if(prop instanceof Swc4jAstSetterProp setterProp) {
				es5Class.addOperation(processAccessorProp(sourceFolder, filePath, setterProp, setterProp.getKey(), Optional.empty(), setterProp.getParam(), setterProp.getBody(),
						es5Class, activeVariableDeclarations, fileContent, comments, typeDeclarations));
			}
			else {
				ISwc4jAstPropName key = prop instanceof Swc4jAstMethodProp methodProp ? methodProp.getKey() : ((Swc4jAstKeyValueProp)prop).getKey();
				ISwc4jAst node = prop instanceof Swc4jAstMethodProp methodProp ? methodProp : ((Swc4jAstKeyValueProp)prop).getValue();
				Swc4jAstFunction function = prop instanceof Swc4jAstMethodProp methodProp ? methodProp.getFunction() : ((Swc4jAstFnExpr)((Swc4jAstKeyValueProp)prop).getValue()).getFunction();
				LocationInfo location = new LocationInfo(sourceFolder, filePath, node, CodeElementType.METHOD_DECLARATION, fileContent);
				UMLOperation operation = new UMLOperation(extractString(key, fileContent), location, es5Class.getName());
				operation.setVisibility(Visibility.PUBLIC);
				TypeScriptFileProcessor.processFunction(sourceFolder, filePath, function, activeVariableDeclarations, fileContent, operation, comments, typeDeclarations);
				es5Class.addOperation(operation);
			}
		}
	}

	private void processClassMembers(String sourceFolder, String filePath, String fileContent, UMLClass umlClass,
			List<ISwc4jAstClassMember> members, List<UMLClass> typeDeclarations, List<UMLComment> comments) {
		processClassMembers(sourceFolder, filePath, fileContent, umlClass, members, typeDeclarations, comments, container, activeVariableDeclarations);
	}

	//a function declaration of the module whose prototype is assigned a function is the constructor of an ES5 class,
	//i.e., function OlmEncryption(params) {...} with OlmEncryption.prototype.encryptMessage = async function(...) {...}
	public static boolean es5ClassConstructor(Swc4jAstFnDecl functionDecl) {
		ISwc4jAst parent = functionDecl.getParent() instanceof Swc4jAstExportDecl exportDecl ? exportDecl.getParent() : functionDecl.getParent();
		return parent instanceof Swc4jAstModule module && hasPrototypeMethods(module, functionDecl.getIdent().getSym());
	}

	//a function expression declared as the only variable of a module declaration is the constructor of an ES5 class too,
	//i.e., export const MatrixEvent = function(...) {...} with utils.extend(MatrixEvent.prototype, {...}) (matrix-js-sdk 17dc1bda event.js)
	public static boolean es5ClassConstructor(Swc4jAstVarDecl variableDecl) {
		ISwc4jAst parent = variableDecl.getParent() instanceof Swc4jAstExportDecl exportDecl ? exportDecl.getParent() : variableDecl.getParent();
		String name = es5ConstructorName(variableDecl);
		return name != null && parent instanceof Swc4jAstModule module && hasPrototypeMethods(module, name);
	}

	//the function of the constructor of an ES5 class, declared as a function or as a variable
	public static boolean es5ClassConstructor(Swc4jAstFunction function) {
		if(function.getParent() instanceof Swc4jAstFnDecl functionDecl) {
			return es5ClassConstructor(functionDecl);
		}
		return function.getParent() instanceof Swc4jAstFnExpr functionExpr && functionExpr.getParent() instanceof Swc4jAstVarDeclarator declarator &&
				declarator.getParent() instanceof Swc4jAstVarDecl variableDecl && es5ClassConstructor(variableDecl);
	}

	//the name of the only variable of a declaration initialized with a function expression, i.e., MatrixEvent for const MatrixEvent = function(...) {...}
	private static String es5ConstructorName(Swc4jAstVarDecl variableDecl) {
		if(variableDecl.getDecls().size() == 1) {
			Swc4jAstVarDeclarator declarator = variableDecl.getDecls().get(0);
			if(declarator.getName() instanceof Swc4jAstBindingIdent identifier && declarator.getInit().isPresent() && declarator.getInit().get() instanceof Swc4jAstFnExpr) {
				return identifier.getId().getSym();
			}
		}
		return null;
	}

	//a statement of the module adds methods to the prototype of the class with the name
	private static boolean hasPrototypeMethods(Swc4jAstModule module, String name) {
		for(ISwc4jAstModuleItem item : module.getBody()) {
			if(item instanceof Swc4jAstExprStmt statement) {
				if(statement.getExpr() instanceof Swc4jAstAssignExpr assignment && assignment.getRight() instanceof Swc4jAstFnExpr && name.equals(es5ClassName(assignment.getLeft(), true))) {
					return true;
				}
				if(name.equals(prototypeClassName(statement.getExpr()))) {
					return true;
				}
			}
		}
		return false;
	}

	//the assignment of a function, also the last of chained assignments, whose target names the function,
	//i.e., Model.prototype[hook] = function(...) {...} or Model[hook] = Model.prototype[hook] = function(...) {...} (sequelize d2545644 hooks.js)
	private static ISwc4jAstExpr functionAssignment(Swc4jAstAssignExpr assignment) {
		Swc4jAstAssignExpr last = assignment;
		while(last.getOp() == Swc4jAstAssignOp.Assign && last.getRight() instanceof Swc4jAstAssignExpr next) {
			last = next;
		}
		return last.getRight() instanceof Swc4jAstFnExpr && (last == assignment || last.getOp() == Swc4jAstAssignOp.Assign) ? last : null;
	}

	//the function initializing a variable, also through chained assignments, i.e., var expandIncludeAll = Model.$expandIncludeAll = function(options) {...} (sequelize d2545644)
	private static ISwc4jAstExpr functionInitializer(ISwc4jAstExpr initializer) {
		if(initializer instanceof Swc4jAstAssignExpr chain && functionAssignment(chain) instanceof Swc4jAstAssignExpr assignment) {
			return assignment.getRight();
		}
		return initializer;
	}

	//the class whose prototype is given methods with object literals, i.e., MemoryStore for MemoryStore.prototype = {...},
	//or MatrixEvent for utils.extend(MatrixEvent.prototype, {...}), whatever function mixes the object literals in, like Object.assign
	private static String prototypeClassName(ISwc4jAstExpr expr) {
		return prototypeObjectLiterals(expr).isEmpty() ? null : prototypeOf(expr instanceof Swc4jAstAssignExpr assignment ? assignment.getLeft() : ((Swc4jAstCallExpr)expr).getArgs().get(0).getExpr());
	}

	private static List<Swc4jAstObjectLit> prototypeObjectLiterals(ISwc4jAstExpr expr) {
		List<Swc4jAstObjectLit> objectLiterals = new ArrayList<>();
		if(expr instanceof Swc4jAstAssignExpr assignment && assignment.getOp() == Swc4jAstAssignOp.Assign && prototypeOf(assignment.getLeft()) != null &&
				assignment.getRight() instanceof Swc4jAstObjectLit objectLiteral && onlyMethods(objectLiteral)) {
			objectLiterals.add(objectLiteral);
		}
		else if(expr instanceof Swc4jAstCallExpr call && call.getArgs().size() > 1 && call.getArgs().get(0).getSpread().isEmpty() && prototypeOf(call.getArgs().get(0).getExpr()) != null) {
			for(int i=1; i<call.getArgs().size(); i++) {
				Swc4jAstExprOrSpread argument = call.getArgs().get(i);
				if(argument.getSpread().isPresent() || !(argument.getExpr() instanceof Swc4jAstObjectLit objectLiteral) || !onlyMethods(objectLiteral)) {
					return Collections.emptyList();
				}
				objectLiterals.add(objectLiteral);
			}
		}
		return objectLiterals;
	}

	//the class of a prototype, i.e., MatrixEvent for MatrixEvent.prototype
	private static String prototypeOf(ISwc4jAst expr) {
		if(expr instanceof Swc4jAstMemberExpr member && member.getProp() instanceof Swc4jAstIdentName prototypeName && prototypeName.getSym().equals("prototype") &&
				member.getObj() instanceof Swc4jAstIdent className) {
			return className.getSym();
		}
		return null;
	}

	//the properties of an object literal given to a prototype are all methods, i.e., getId: function() {...}, getId() {...} or get length() {...}
	private static boolean onlyMethods(Swc4jAstObjectLit objectLiteral) {
		if(objectLiteral.getProps().isEmpty()) {
			return false;
		}
		for(ISwc4jAstPropOrSpread prop : objectLiteral.getProps()) {
			if(!(prop instanceof Swc4jAstMethodProp || prop instanceof Swc4jAstGetterProp || prop instanceof Swc4jAstSetterProp ||
					(prop instanceof Swc4jAstKeyValueProp keyValueProp && keyValueProp.getValue() instanceof Swc4jAstFnExpr))) {
				return false;
			}
		}
		return true;
	}

	//the statement giving methods to the prototype of an ES5 class of the module with object literals
	private static boolean es5PrototypeStatement(ISwc4jAstExpr expr) {
		String className = prototypeClassName(expr);
		if(className != null && expr.getParent() instanceof Swc4jAstExprStmt statement && statement.getParent() instanceof Swc4jAstModule module) {
			for(ISwc4jAstModuleItem item : module.getBody()) {
				ISwc4jAst decl = item instanceof Swc4jAstExportDecl exportDecl ? exportDecl.getDecl() : item;
				if(decl instanceof Swc4jAstFnDecl functionDecl && functionDecl.getIdent().getSym().equals(className) && es5ClassConstructor(functionDecl)) {
					return true;
				}
				if(decl instanceof Swc4jAstVarDecl variableDecl && className.equals(es5ConstructorName(variableDecl)) && es5ClassConstructor(variableDecl)) {
					return true;
				}
			}
		}
		return false;
	}

	//a function assigned to the prototype of an ES5 class of the module, or to the class itself
	private static boolean es5ClassMethod(Swc4jAstAssignExpr assignment) {
		String className = es5ClassName(assignment.getLeft(), false);
		if(className != null && assignment.getRight() instanceof Swc4jAstFnExpr && assignment.getParent() instanceof Swc4jAstExprStmt statement && statement.getParent() instanceof Swc4jAstModule module) {
			for(ISwc4jAstModuleItem item : module.getBody()) {
				ISwc4jAst decl = item instanceof Swc4jAstExportDecl exportDecl ? exportDecl.getDecl() : item;
				if(decl instanceof Swc4jAstFnDecl functionDecl && functionDecl.getIdent().getSym().equals(className) && es5ClassConstructor(functionDecl)) {
					return true;
				}
				if(decl instanceof Swc4jAstVarDecl variableDecl && className.equals(es5ConstructorName(variableDecl)) && es5ClassConstructor(variableDecl)) {
					return true;
				}
			}
		}
		return false;
	}

	//the class of the property a function is assigned to, i.e., OlmEncryption for OlmEncryption.prototype.encryptMessage,
	//or, unless only prototypes are accepted, DeviceInfo for DeviceInfo.fromStorage
	private static String es5ClassName(ISwc4jAstAssignTarget target, boolean prototypeOnly) {
		if(target instanceof Swc4jAstMemberExpr member && member.getProp() instanceof Swc4jAstIdentName) {
			if(member.getObj() instanceof Swc4jAstMemberExpr prototype && prototype.getProp() instanceof Swc4jAstIdentName prototypeName &&
					prototypeName.getSym().equals("prototype") && prototype.getObj() instanceof Swc4jAstIdent className) {
				return className.getSym();
			}
			if(!prototypeOnly && member.getObj() instanceof Swc4jAstIdent className) {
				return className.getSym();
			}
		}
		return null;
	}

	//JavaScript is a dynamically typed language, assigning a value to a property using this.propertyName inside the constructor automatically creates and initializes that property on the object instance.
	private static void addAttributesAssignedInConstructor(UMLOperation constructor, UMLAbstractClass umlClass) {
		if(constructor.getBody() != null) {
			for(VariableDeclaration vd : constructor.getBody().getAllVariableDeclarations()) {
				if(vd.isAttribute()) {
					UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), vd.getLocationInfo(), umlClass.getName());
					attribute.setVariableDeclaration(vd);
					attribute.setVisibility(Visibility.PUBLIC);
					if(!umlClass.containsAttributeWithTheSameName(attribute)) {
						umlClass.addAttribute(attribute);
					}
					for(UMLAnonymousClass anonymousClass : constructor.getAnonymousClassList()) {
						if(vd.getLocationInfo().subsumes(anonymousClass.getLocationInfo())) {
							attribute.addAnonymousClass(anonymousClass);
							anonymousClass.addParentContainer(attribute);
						}
					}
				}
			}
		}
	}

	private static Visibility visibility(Optional<Swc4jAstAccessibility> accessibility) {
		if(accessibility.isPresent()) {
			if(accessibility.get().equals(Swc4jAstAccessibility.Private)) {
				return Visibility.PRIVATE;
			}
			else if(accessibility.get().equals(Swc4jAstAccessibility.Protected)) {
				return Visibility.PROTECTED;
			}
		}
		return Visibility.PUBLIC;
	}

	//the members of a class declaration or of a class expression (an anonymous class of the statement, i.e., return class { static {...} })
	private static void processClassMembers(String sourceFolder, String filePath, String fileContent, UMLAbstractClass umlClass,
			List<ISwc4jAstClassMember> members, List<UMLClass> typeDeclarations, List<UMLComment> comments,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations) {
		for(ISwc4jAstClassMember member : members) {
			if(member instanceof Swc4jAstClassMethod classMethod) {
				UMLOperation nested = TypeScriptFileProcessor.processFunctionDeclaration(sourceFolder, filePath, classMethod, activeVariableDeclarations, fileContent, umlClass.getName(), comments, typeDeclarations);
				//a method without an access modifier is public, i.e., isBlocked() in class DeviceInfo (matrix-js-sdk 17dc1bda)
				nested.setVisibility(visibility(classMethod.getAccessibility()));
				umlClass.addOperation(nested);
			}
			else if(member instanceof Swc4jAstConstructor constructor) {
				UMLOperation nested = TypeScriptFileProcessor.processConstructor(sourceFolder, filePath, constructor, activeVariableDeclarations, fileContent, umlClass.getName(), comments, typeDeclarations);
				nested.setVisibility(visibility(constructor.getAccessibility()));
				//the parameter properties are both parameters of the constructor and attributes of the class, like the val/var parameters of Kotlin primary constructors,
				//i.e., constructor(private readonly cryptoStore: CryptoStore) in DeviceList (matrix-js-sdk 17dc1bda)
				for(ISwc4jAstParamOrTsParamProp param : constructor.getParams()) {
					if(param instanceof Swc4jAstTsParamProp paramProp && paramProp.getParam() instanceof ISwc4jAstPat pat) {
						for(Swc4jAstBindingIdent identifier : VariableDeclaration.extractVariables(pat)) {
							for(VariableDeclaration vd : nested.getParameterDeclarationList()) {
								if(vd.getVariableName().equals(identifier.getId().getSym())) {
									vd.setAttribute(true);
									UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), vd.getLocationInfo(), umlClass.getName());
									attribute.setVariableDeclaration(vd);
									attribute.setVisibility(visibility(paramProp.getAccessibility()));
									if(!umlClass.containsAttributeWithTheSameName(attribute)) {
										umlClass.addAttribute(attribute);
									}
									break;
								}
							}
						}
					}
				}
				addAttributesAssignedInConstructor(nested, umlClass);
				umlClass.addOperation(nested);
			}
			else if(member instanceof Swc4jAstClassProp classProperty) {
				if(classProperty.getValue().isPresent() && classProperty.getValue().get() instanceof Swc4jAstArrowExpr arrowExpr) {
					LocationInfo location = new LocationInfo(sourceFolder, filePath, classProperty, CodeElementType.METHOD_DECLARATION, fileContent);
					String append = "";
					if(container instanceof UMLOperation) {
						append = "." + ((UMLOperation)container).getName();
					}
					else if(container instanceof LambdaExpressionObject lambda) {
						if(lambda.getOwner() != null && lambda.getOwner() instanceof UMLOperation) {
							append = "." + ((UMLOperation)lambda.getOwner()).getName();
						}
					}
					ISwc4jAstPropName key = classProperty.getKey();
					Optional<Swc4jAstTsTypeAnn> typeAnn = classProperty.getTypeAnn();
					Swc4jAstTsTypeAnn typeAnnotation = typeAnn.isPresent() ? typeAnn.get() : null;
					UMLOperation operation = new UMLOperation(TypeScriptFileProcessor.memberName(key, fileContent), location, container.getClassName() + append);
					operation.setVisibility(Visibility.PUBLIC);
					processArrowExpression(sourceFolder, filePath, activeVariableDeclarations, fileContent, typeDeclarations, arrowExpr, typeAnnotation, operation, comments);
					int startSignatureOffset = classProperty.getSpan().getStart();
					int endSignatureOffset = arrowExpr.getBody().getSpan().getStart();
					String text = fileContent.substring(startSignatureOffset, endSignatureOffset);
					operation.setActualSignature(text);
					umlClass.addOperation(operation);
				}
				else {
					VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, classProperty, container, activeVariableDeclarations, fileContent, typeDeclarations);
					vd.setAttribute(true);
					LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, member, CodeElementType.FIELD_DECLARATION, fileContent);
					UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), locationInfo, umlClass.getName());
					attribute.setVariableDeclaration(vd);
					attribute.setVisibility(visibility(classProperty.getAccessibility()));
					for(UMLAnonymousClass anonymousClass : container.getAnonymousClassList()) {
						if(locationInfo.subsumes(anonymousClass.getLocationInfo())) {
							attribute.addAnonymousClass(anonymousClass);
							anonymousClass.addParentContainer(attribute);
						}
					}
					umlClass.addAttribute(attribute);
				}
			}
			else if(member instanceof Swc4jAstStaticBlock staticBlock) {
				//static { ... } is a static initializer of the class, like in Java
				LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, staticBlock, CodeElementType.INITIALIZER, fileContent);
				UMLInitializer initializer = new UMLInitializer(umlClass.getNonQualifiedName(), locationInfo, umlClass.getName());
				initializer.setStatic(true);
				initializer.setBody(new TypeScriptOperationBody(sourceFolder, filePath, staticBlock.getBody(), initializer, activeVariableDeclarations, fileContent, typeDeclarations));
				umlClass.addInitializer(initializer);
			}
			else if(member instanceof Swc4jAstPrivateProp privateProp) {
				VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, privateProp, container, activeVariableDeclarations, fileContent, typeDeclarations);
				vd.setAttribute(true);
				LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, member, CodeElementType.FIELD_DECLARATION, fileContent);
				UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), locationInfo, umlClass.getName());
				attribute.setVariableDeclaration(vd);
				attribute.setVisibility(Visibility.PRIVATE);
				for(UMLAnonymousClass anonymousClass : container.getAnonymousClassList()) {
					if(locationInfo.subsumes(anonymousClass.getLocationInfo())) {
						attribute.addAnonymousClass(anonymousClass);
						anonymousClass.addParentContainer(attribute);
					}
				}
				umlClass.addAttribute(attribute);
			}
			else if(member instanceof Swc4jAstAutoAccessor autoAccessor) {
				VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, autoAccessor, container, activeVariableDeclarations, fileContent, typeDeclarations);
				vd.setAttribute(true);
				LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, member, CodeElementType.FIELD_DECLARATION, fileContent);
				UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), locationInfo, umlClass.getName());
				attribute.setVariableDeclaration(vd);
				attribute.setVisibility(Visibility.PRIVATE);
				for(UMLAnonymousClass anonymousClass : container.getAnonymousClassList()) {
					if(locationInfo.subsumes(anonymousClass.getLocationInfo())) {
						attribute.addAnonymousClass(anonymousClass);
						anonymousClass.addParentContainer(attribute);
					}
				}
				umlClass.addAttribute(attribute);
			}
			else if(member instanceof Swc4jAstPrivateMethod privateMethod) {
				UMLOperation nested = TypeScriptFileProcessor.processFunctionDeclaration(sourceFolder, filePath, privateMethod, activeVariableDeclarations, fileContent, umlClass.getName(), comments, typeDeclarations);
				umlClass.addOperation(nested);
			}
		}
	}

	private void processForHead(String sourceFolder, String filePath, String fileContent,
			CompositeStatementObject child, List<Swc4jAstVarDeclarator> declarators, List<UMLClass> typeDeclarations) {
		for(Swc4jAstVarDeclarator variableDeclaration : declarators) {
			List<Swc4jAstBindingIdent> identifiers = VariableDeclaration.extractVariables(variableDeclaration.getName());
			if(identifiers.size() == 1) {
				VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, variableDeclaration, container, activeVariableDeclarations, fileContent, typeDeclarations);
				child.addVariableDeclaration(vd);
				if(variableDeclaration.getName() instanceof Swc4jAstBindingIdent binding) {
					AbstractExpression variableDeclarationName = new AbstractExpression(sourceFolder, filePath, binding.getId(), CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME, container, activeVariableDeclarations, fileContent, typeDeclarations);
					child.addExpression(variableDeclarationName);
				}
			}
			else {
				Swc4jAstTsTypeAnn typeAnnotation = VariableDeclaration.extractTypeAnnotation(variableDeclaration.getName());
				for(Swc4jAstBindingIdent identifier : identifiers) {
					VariableDeclaration vd = new VariableDeclaration(sourceFolder, filePath, typeAnnotation, identifier, container, activeVariableDeclarations, fileContent);
					child.addVariableDeclaration(vd);
					AbstractExpression variableDeclarationName = new AbstractExpression(sourceFolder, filePath, identifier, CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME, container, activeVariableDeclarations, fileContent, typeDeclarations);
					child.addExpression(variableDeclarationName);
				}
			}
		}
	}
}
