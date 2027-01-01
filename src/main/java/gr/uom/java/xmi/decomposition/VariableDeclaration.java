package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.eclipse.cdt.core.dom.ast.IASTCompositeTypeSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTDeclSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTEnumerationSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTEnumerationSpecifier.IASTEnumerator;
import org.eclipse.cdt.core.dom.ast.IASTDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTName;
import org.eclipse.cdt.core.dom.ast.IASTNode;
import org.eclipse.cdt.core.dom.ast.IASTParameterDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTSimpleDeclaration;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTCatchHandler;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTForStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTIfStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTLinkageSpecification;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTRangeBasedForStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTSwitchStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTTemplateDeclaration;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTWhileStatement;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTCompositeTypeSpecifier;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTDeclarationStatement;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTForStatement;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTFunctionDeclarator;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTIfStatement;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTParameterDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTSimpleDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTSwitchStatement;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTTranslationUnit;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTWhileStatement;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTCompositeTypeSpecifier;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTDeclarationStatement;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTFunctionDeclarator;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTNamespaceDefinition;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTParameterDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTSimpleDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTTranslationUnit;
import org.eclipse.jdt.core.dom.ASTNode;
import org.eclipse.jdt.core.dom.Annotation;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.core.dom.ClassInstanceCreation;
import org.eclipse.jdt.core.dom.EnumConstantDeclaration;
import org.eclipse.jdt.core.dom.EnumDeclaration;
import org.eclipse.jdt.core.dom.FieldDeclaration;
import org.eclipse.jdt.core.dom.IExtendedModifier;
import org.eclipse.jdt.core.dom.IfStatement;
import org.eclipse.jdt.core.dom.InfixExpression;
import org.eclipse.jdt.core.dom.LambdaExpression;
import org.eclipse.jdt.core.dom.Modifier;
import org.eclipse.jdt.core.dom.ParenthesizedExpression;
import org.eclipse.jdt.core.dom.PatternInstanceofExpression;
import org.eclipse.jdt.core.dom.PrefixExpression;
import org.eclipse.jdt.core.dom.SingleVariableDeclaration;
import org.eclipse.jdt.core.dom.Statement;
import org.eclipse.jdt.core.dom.Type;
import org.eclipse.jdt.core.dom.TypePattern;
import org.eclipse.jdt.core.dom.VariableDeclarationExpression;
import org.eclipse.jdt.core.dom.VariableDeclarationFragment;
import org.eclipse.jdt.core.dom.VariableDeclarationStatement;
import org.eclipse.jdt.core.dom.WhileStatement;
import org.jetbrains.kotlin.com.intellij.psi.PsiElement;
import org.jetbrains.kotlin.psi.KtAnnotationEntry;
import org.jetbrains.kotlin.psi.KtClass;
import org.jetbrains.kotlin.psi.KtClassBody;
import org.jetbrains.kotlin.psi.KtDestructuringDeclarationEntry;
import org.jetbrains.kotlin.psi.KtEnumEntry;
import org.jetbrains.kotlin.psi.KtFile;
import org.jetbrains.kotlin.psi.KtModifierList;
import org.jetbrains.kotlin.psi.KtFunctionLiteral;
import org.jetbrains.kotlin.psi.KtParameter;
import org.jetbrains.kotlin.psi.KtProperty;
import org.jetbrains.kotlin.psi.KtTypeReference;

import static org.jetbrains.kotlin.lexer.KtTokens.*;
import org.refactoringminer.util.PathFileUtils;

import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstAutoAccessor;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstClass;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstClassProp;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstConstructor;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstFunction;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstPrivateName;
import com.caoccao.javet.swc4j.ast.clazz.Swc4jAstPrivateProp;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstArrowExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstAssignExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstIdent;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstIdentName;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstMemberExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstThisExpr;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstObjectLit;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstStr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAst;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstExpr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstAssignTarget;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstForHead;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstKey;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstMemberProp;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstObjectPatProp;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstPat;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstPropName;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsType;
import com.caoccao.javet.swc4j.ast.miscs.Swc4jAstCatchClause;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstArrayPat;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstAssignPat;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstAssignPatProp;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstBindingIdent;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstKeyValuePatProp;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstObjectPat;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstRestPat;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstTsEnumDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstTsInterfaceDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstTsTypeAliasDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstUsingDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstVarDecl;
import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstVarDeclarator;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsParamProp;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeAnn;

import extension.ast.node.LangASTNode;
import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.declaration.LangTypeDeclaration;
import extension.ast.node.expression.LangAssignment;
import extension.ast.node.expression.LangFieldAccess;
import extension.ast.node.expression.LangSimpleName;
import extension.ast.node.metadata.LangAnnotation;
import extension.ast.node.statement.LangBlock;
import extension.ast.node.statement.LangExpressionStatement;
import extension.ast.node.statement.LangIfStatement;
import extension.ast.node.unit.LangCompilationUnit;
import gr.uom.java.xmi.AnnotationProvider;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.InferredType;
import gr.uom.java.xmi.KotlinFileProcessor;
import gr.uom.java.xmi.ListCompositeType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.LocationInfoProvider;
import gr.uom.java.xmi.TypeScriptFileProcessor;
import gr.uom.java.xmi.UMLAnnotation;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLJavadoc;
import gr.uom.java.xmi.UMLModifier;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.VariableDeclarationProvider;
import gr.uom.java.xmi.diff.CodeRange;

public class VariableDeclaration implements LocationInfoProvider, VariableDeclarationProvider, AnnotationProvider {
	private String variableName;
	private AbstractExpression initializer;
	private UMLType type;
	private boolean varargsParameter;
	//a TypeScript parameter that a call may omit, i.e., token?: string
	private boolean optionalParameter;
	private LocationInfo locationInfo;
	private boolean isParameter;
	private boolean isAttribute;
	private boolean isEnumConstant;
	private VariableScope scope;
	private boolean isFinal;
	private List<UMLAnnotation> annotations;
	private Optional<UMLJavadoc> javadoc = Optional.empty();
	private List<UMLModifier> modifiers;
	private String actualSignature;
	private final Constants LANG;
	private boolean declaredInIfElseStatement;
	//the printed type annotation following the declared name in TypeScript, i.e., ": Promise<any>[]"
	private String typeAnnotation;
	//the offset of the object pattern of a parameter destructured from it, i.e., {a, b: c} in f({a, b: c}: Props), otherwise -1
	private int objectPatternOffset = -1;
	//the property of the object pattern destructured into the parameter, i.e., b for c in f({a, b: c}: Props), null for ...rest
	private String objectPatternProperty;

	//the initializer of a class member or of a condition declaration is a sibling of the declarator in the AST, i.e., bool m_flag = false; and if(auto x = f())
	public static boolean initializerOutsideDeclarator(IASTDeclarator declarator) {
		if(!(declarator.getParent() instanceof IASTSimpleDeclaration declaration)) {
			return false;
		}
		IASTNode parent = declaration.getParent();
		return parent instanceof IASTCompositeTypeSpecifier ||
				parent instanceof ICPPASTIfStatement ifStatement && ifStatement.getConditionDeclaration() == declaration ||
				parent instanceof ICPPASTWhileStatement whileStatement && whileStatement.getConditionDeclaration() == declaration ||
				parent instanceof ICPPASTSwitchStatement switchStatement && switchStatement.getControllerDeclaration() == declaration;
	}

	public VariableDeclaration(String sourceFolder, String filePath, IASTParameterDeclaration parameter, IASTDeclSpecifier declSpecifier,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		IASTDeclarator declarator = parameter.getDeclarator();
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, parameter, CodeElementType.SINGLE_VARIABLE_DECLARATION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		IASTName name = declaratorName(declarator);
		this.variableName = name.toString();
		if(declarator.getInitializer() != null) {
			this.initializer = new AbstractExpression(sourceFolder, filePath, declarator.getInitializer(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent);
		}
		this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, declSpecifier, declarator, 0);
		this.varargsParameter = false;
		//IASTNode scopeNode = getScopeNode(declarator);
		int startOffset = locationInfo.getStartOffset();
		int endOffset = container != null ? container.getLocationInfo().getEndOffset() : locationInfo.getEndOffset();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
		this.actualSignature = parameter.getRawSignature();
	}

	//the name of a declarator, which is the name of its nested declarator for a pointer to a function, i.e., init in void (*init)(void)
	public static IASTName declaratorName(IASTDeclarator declarator) {
		while(declarator.getName().toString().isEmpty() && declarator.getNestedDeclarator() != null) {
			declarator = declarator.getNestedDeclarator();
		}
		return declarator.getName();
	}

	//a parameter of a K&R function definition, i.e., b in int f(a, b) int a; char *b; { ... }, located at its declaration after the names of the parameters,
	//or at its name when no declaration declares it, i.e., c in f(c) { ... }, which makes it an int
	public VariableDeclaration(String sourceFolder, String filePath, IASTNode location, String name, IASTDeclSpecifier declSpecifier, IASTDeclarator declarator,
			VariableDeclarationContainer container, String fileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, location, CodeElementType.SINGLE_VARIABLE_DECLARATION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = name;
		this.type = declSpecifier != null ? UMLType.extractTypeObject(sourceFolder, filePath, fileContent, declSpecifier, declarator, 0) : UMLType.syntheticType("int", LANG);
		this.varargsParameter = false;
		int startOffset = locationInfo.getStartOffset();
		int endOffset = container != null ? container.getLocationInfo().getEndOffset() : locationInfo.getEndOffset();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
		this.actualSignature = fileContent.substring(locationInfo.getStartOffset(), locationInfo.getEndOffset());
	}

	public VariableDeclaration(String sourceFolder, String filePath, IASTDeclarator declarator, IASTDeclSpecifier declSpecifier,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, declarator, CodeElementType.VARIABLE_DECLARATION_STATEMENT, fileContent, initializerOutsideDeclarator(declarator));
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		IASTName name = declaratorName(declarator);
		this.variableName = name.toString();
		if(declarator.getInitializer() != null) {
			this.initializer = new AbstractExpression(sourceFolder, filePath, declarator.getInitializer(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent);
		}
		this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, declSpecifier, declarator, 0);
		//IScope scope = CPPVisitor.getContainingScope(declarator);
		IASTNode scopeNode = getScopeNode(declarator);
		int startOffset = declarator.getFileLocation().getNodeOffset();
		int endOffset = scopeNode.getFileLocation().getNodeOffset() + scopeNode.getFileLocation().getNodeLength();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
		this.actualSignature = declarator.getRawSignature();
	}

	public VariableDeclaration(String sourceFolder, String filePath, IASTName name, IASTDeclSpecifier declSpecifier,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, name, CodeElementType.VARIABLE_DECLARATION_STATEMENT, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = name.toString();
		this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, declSpecifier, null, 0);
		//parent is CPPASTStructuredBindingDeclaration, in a declaration statement, a range-based for, a class, a namespace or the translation unit
		IASTNode scopeNode = getScopeNode(name);
		if(scopeNode == null) {
			scopeNode = name.getParent().getParent();
		}
		int startOffset = name.getFileLocation().getNodeOffset();
		int endOffset = scopeNode.getFileLocation().getNodeOffset() + scopeNode.getFileLocation().getNodeLength();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
		this.actualSignature = name.getRawSignature();
	}

	//a C++20 concept, which is a variable template of type concept located from its concept keyword, i.e., concept C = true; in template<typename T> concept C = true;
	public VariableDeclaration(String filePath, IASTName name, UMLType type, LocationInfo locationInfo) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = locationInfo;
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = name.toString();
		this.type = type;
		//the scope of a concept is its translation unit or namespace, i.e., the parent of its template declaration
		IASTNode scopeNode = name.getParent().getParent() != null && name.getParent().getParent().getParent() != null ? name.getParent().getParent().getParent() : name.getParent();
		int startOffset = locationInfo.getStartOffset();
		int endOffset = scopeNode.getFileLocation().getNodeOffset() + scopeNode.getFileLocation().getNodeLength();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
		this.actualSignature = name.getRawSignature();
	}

	//a Rust parameter, field or constant, typed and located by RustFileProcessor, whose scope ends at the end offset,
	//i.e., the end of its function for a parameter and of its type or module for a field
	public VariableDeclaration(String filePath, String name, UMLType type, LocationInfo locationInfo, int scopeEndOffset, boolean isFinal,
			List<UMLAnnotation> annotations, List<UMLModifier> modifiers) {
		this(filePath, name, type, locationInfo, locationInfo.getStartOffset(), scopeEndOffset, isFinal, annotations, modifiers);
	}

	//a Rust local variable, located at its entire let, whose scope starts from its name, i.e., x of let x = 1;
	public VariableDeclaration(String filePath, String name, UMLType type, LocationInfo locationInfo, int scopeStartOffset, int scopeEndOffset, boolean isFinal,
			List<UMLAnnotation> annotations, List<UMLModifier> modifiers) {
		this.annotations = annotations;
		this.modifiers = modifiers;
		this.locationInfo = locationInfo;
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = name;
		this.type = type;
		this.isFinal = isFinal;
		this.scope = new VariableScope(filePath, scopeStartOffset, scopeEndOffset);
		this.actualSignature = name;
	}

	public VariableDeclaration(String sourceFolder, String filePath, IASTEnumerator enumerator, IASTEnumerationSpecifier enumSpecifier,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, enumerator, CodeElementType.ENUM_CONSTANT_DECLARATION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = enumerator.getName().toString();
		this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, enumSpecifier, null, 0);
		int startOffset = enumSpecifier.getFileLocation().getNodeOffset();
		int endOffset = enumSpecifier.getFileLocation().getNodeOffset() + enumSpecifier.getFileLocation().getNodeLength();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
		this.actualSignature = enumerator.getName().getRawSignature();
		this.isEnumConstant = true;
	}

	//the scope of the variable declared by the declarator, or by the name of a structured binding, which has no declarators, using the declaration they belong to
	private IASTNode getScopeNode(IASTNode declarator) {
		if(declarator.getParent() instanceof CPPASTSimpleDeclaration) {
			if(declarator.getParent().getParent() instanceof CPPASTDeclarationStatement) {
				return declarator.getParent().getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof CPPASTTranslationUnit) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof CPPASTCompositeTypeSpecifier) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof CPPASTNamespaceDefinition) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof ICPPASTRangeBasedForStatement) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof ICPPASTCatchHandler) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof ICPPASTForStatement) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof ICPPASTIfStatement) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof ICPPASTSwitchStatement) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof ICPPASTWhileStatement) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof ICPPASTTemplateDeclaration templateDeclaration) {
				return templateDeclaration.getParent();
			}
			else if(declarator.getParent().getParent() instanceof ICPPASTLinkageSpecification) {
				return declarator.getParent().getParent();
			}
		}
		else if(declarator.getParent() instanceof CPPASTParameterDeclaration && declarator.getParent().getParent() instanceof CPPASTFunctionDeclarator) {
			return declarator.getParent().getParent().getParent();
		}
		else if(declarator.getParent() instanceof CASTParameterDeclaration && declarator.getParent().getParent() instanceof CASTFunctionDeclarator) {
			return declarator.getParent().getParent().getParent();
		}
		else if(declarator.getParent() instanceof CASTSimpleDeclaration) {
			if(declarator.getParent().getParent() instanceof CASTDeclarationStatement) {
				return declarator.getParent().getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof CASTTranslationUnit) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof CASTCompositeTypeSpecifier) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof CASTForStatement) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof CASTIfStatement) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof CASTSwitchStatement) {
				return declarator.getParent().getParent();
			}
			else if(declarator.getParent().getParent() instanceof CASTWhileStatement) {
				return declarator.getParent().getParent();
			}
		}
		//TODO Handle more scenarios of variable declarations
		return null;
	}

	//an attribute assigned in a method without a declaration in the model, i.e., self._dataset = ... in a Python method other than __init__
	public VariableDeclaration(LeafExpression attributeAccess, String attributeName, UMLType type, VariableDeclarationContainer container) {
		this.variableName = attributeName;
		this.locationInfo = attributeAccess.getLocationInfo();
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.type = type;
		this.isAttribute = true;
		this.annotations = new ArrayList<>();
		this.modifiers = new ArrayList<>();
		LocationInfo containerLocation = container.getLocationInfo();
		this.scope = new VariableScope((LangCompilationUnit)null, containerLocation.getFilePath(), containerLocation.getStartOffset(), containerLocation.getEndOffset());
	}

	public VariableDeclaration(LangCompilationUnit cu, String sourceFolder, String filePath,
							   LangSingleVariableDeclaration param, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.variableName = param.getLangSimpleName().getIdentifier();
		//the fields and enum members of a typed language are declarations of their own, i.e., private int count; in C#
		LocationInfo.CodeElementType codeElementType = param.isEnumConstant() ? LocationInfo.CodeElementType.ENUM_CONSTANT_DECLARATION :
				(param.isAttribute() ? LocationInfo.CodeElementType.FIELD_DECLARATION : LocationInfo.CodeElementType.SINGLE_VARIABLE_DECLARATION);
		boolean csharp = cu != null && cu.getLanguage() == extension.base.LangSupportedEnum.CSHARP;
		if (csharp && !param.isAttribute() && !param.isEnumConstant()) {
			codeElementType = csharpDeclarationType(param);
		}
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, param, codeElementType);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		// Extract type from parameter
		if (param.getType() != null) {
			this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, param.getType());
		} else if (param.isEnumConstant() && container instanceof UMLAttribute enumConstant) {
			this.type = enumConstant.getType();
		} else {
			this.type = new InferredType();
		}

		this.varargsParameter = param.isVarArgs();

		// Extract annotations and modifiers using existing processors
		List<LangAnnotation> langAnnotations = param.getAnnotations();

		this.annotations = new ArrayList<>();
		for (LangAnnotation langAnnotation : langAnnotations) {
			UMLAnnotation umlAnnotation = new UMLAnnotation(
					langAnnotation.getRootCompilationUnit(),
					sourceFolder,
					filePath,
					langAnnotation,
					container,
					fileContent);
			annotations.add(umlAnnotation);
		}

		modifiers = new ArrayList<>();
		// Handle varargs parameters (*args, **kwargs)
		if (param.isVarArgs()) {
			UMLModifier varargsModifier = new UMLModifier(
					param.getRootCompilationUnit(),
					sourceFolder,
					filePath,
					"varargs",
					param
			);
			modifiers.add(varargsModifier);
		}

		//the written modifiers of a typed language, i.e., static readonly in C#
		for (extension.ast.node.expression.LangSimpleName modifier : param.getModifiers()) {
			modifiers.add(new UMLModifier(param.getRootCompilationUnit(), sourceFolder, filePath, modifier.getIdentifier(), modifier));
		}

		if(param.getDefaultValue() != null) {
			this.initializer = new AbstractExpression(
					param.getRootCompilationUnit(),
					sourceFolder,
					filePath,
					param.getDefaultValue(),
					LocationInfo.CodeElementType.EXPRESSION,
					container,
					activeVariableDeclarations,
					fileContent
			);
		}

		// Set characteristics directly from parameter
		this.isAttribute = param.isAttribute();
		this.isParameter = param.isParameter();
		this.isEnumConstant = param.isEnumConstant();
		this.isFinal = param.isFinal();

		int startOffset = param.getStartChar();
		LangASTNode scopeNode = csharp && !param.isAttribute() && !param.isEnumConstant() ? csharpScope(param) : param.getParent();
		int endOffset = scopeNode.getStartChar() + scopeNode.getLength();
		if(endOffset > fileContent.length()) {
			endOffset = fileContent.length();
		}
		this.scope = new VariableScope(cu, filePath, startOffset, endOffset);
		StringBuilder signature = new StringBuilder();
		if (varargsParameter) {
			if (variableName.startsWith("**")) {
				signature.append(variableName); // **kwargs
			} else if (variableName.startsWith("*")) {
				signature.append(variableName); // *args
			} else {
				signature.append("*").append(variableName); // *param
			}
		} else {
			signature.append(variableName);
		}
		if (type != null && !(type instanceof InferredType)) {
			signature.append(": ").append(type.toString());
		}
		this.actualSignature = signature.toString();
	}

	//the C# declarations follow the Java ones: a local of a statement, a local of a for or using header, a foreach variable, a lambda parameter,
	//and the variables declared by patterns and out arguments, i.e., s in o is string s, which are single variable declarations like the Java pattern variables
	private static CodeElementType csharpDeclarationType(LangSingleVariableDeclaration declaration) {
		LangASTNode parent = declaration.getParent();
		if (parent instanceof extension.ast.node.statement.LangVariableDeclarationStatement statement) {
			return statement.getParent() instanceof extension.ast.node.statement.LangWithStatement ? CodeElementType.VARIABLE_DECLARATION_EXPRESSION : CodeElementType.VARIABLE_DECLARATION_STATEMENT;
		}
		if (parent instanceof extension.ast.node.statement.LangForStatement forStatement && !Boolean.TRUE.equals(forStatement.getEnhanced())) {
			return CodeElementType.VARIABLE_DECLARATION_EXPRESSION;
		}
		if (parent instanceof extension.ast.node.expression.LangLambdaExpression) {
			return CodeElementType.LAMBDA_EXPRESSION_PARAMETER;
		}
		return CodeElementType.SINGLE_VARIABLE_DECLARATION;
	}

	//the node whose end ends the scope of a C# variable: the block of a local, the statement of a for, foreach, using or catch variable,
	//the lambda or method of a parameter, and the block of a variable declared by a pattern or an out argument
	private static LangASTNode csharpScope(LangSingleVariableDeclaration declaration) {
		LangASTNode node = declaration.getParent();
		if (node instanceof extension.ast.node.statement.LangVariableDeclarationStatement && node.getParent() != null) {
			node = node.getParent();
		}
		while (node.getParent() != null && !(node instanceof extension.ast.node.statement.LangBlock || node instanceof extension.ast.node.statement.LangForStatement ||
				node instanceof extension.ast.node.statement.LangWithStatement || node instanceof extension.ast.node.statement.LangCatchClause ||
				node instanceof extension.ast.node.statement.LangSwitchStatement || node instanceof extension.ast.node.expression.LangLambdaExpression ||
				node instanceof extension.ast.node.declaration.LangMethodDeclaration)) {
			node = node.getParent();
		}
		return node;
	}

	//the exception variable of a Python except clause, typed with the caught exception types and scoped to the clause, i.e., e : ValueError in except ValueError as e
	public VariableDeclaration(LangCompilationUnit cu, String sourceFolder, String filePath, LangSimpleName name, UMLType type, LangASTNode catchClause, String fileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, name, CodeElementType.SINGLE_VARIABLE_DECLARATION);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = name.getIdentifier();
		this.type = type;
		this.scope = new VariableScope(cu, filePath, name.getStartChar(), Math.min(catchClause.getEndChar(), fileContent.length()));
	}

	//the key of a dictionary entry declares an attribute of the anonymous class of the dictionary, i.e., "batch_size": 64, named after the key like a TypeScript string key
	public VariableDeclaration(LangCompilationUnit cu, String sourceFolder, String filePath, LangASTNode key, int scopeEndOffset, String fileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, key, CodeElementType.VARIABLE_DECLARATION_EXPRESSION);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = fileContent.substring(key.getStartChar(), key.getEndChar());
		this.type = new InferredType();
		this.scope = new VariableScope(filePath, key.getStartChar(), scopeEndOffset);
	}

	//the variable is assigned in every branch of the if-elif-else chain, which ends with an else
	private static boolean definedInAllBranches(LangIfStatement ifStatement, String variableName) {
		LangIfStatement current = ifStatement;
		while(true) {
			if(!assignedInBlock(current.getBody(), variableName)) {
				return false;
			}
			LangASTNode elseBody = current.getElseBody();
			if(elseBody instanceof LangIfStatement elif) {
				current = elif;
			}
			else {
				return elseBody != null && assignedInBlock(elseBody, variableName);
			}
		}
	}

	private static boolean assignedInBlock(LangASTNode block, String variableName) {
		if(block != null) {
			for(LangASTNode child : block.getChildren()) {
				if(child instanceof LangExpressionStatement expressionStatement &&
						expressionStatement.getExpression() instanceof LangAssignment assignment &&
						assignment.getLeftSide() instanceof LangSimpleName simpleName &&
						simpleName.getIdentifier().equals(variableName)) {
					return true;
				}
			}
		}
		return false;
	}

	public VariableDeclaration(LangCompilationUnit cu, String sourceFolder, String filePath,
							   LangAssignment assignment, VariableDeclarationContainer container,
							   String variableName, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.variableName = variableName;
		this.varargsParameter = false;

		// Determine element type based on assignment context
		LocationInfo.CodeElementType elementType;
		LangASTNode leftSide = assignment.getLeftSide();
		if (leftSide instanceof LangFieldAccess) {
			elementType = LocationInfo.CodeElementType.FIELD_DECLARATION; // self.attr = value
			LangASTNode parent = assignment;
			while(parent != null && !(parent instanceof LangTypeDeclaration)) {
				parent = parent.getParent();
			}
			if(parent != null) {
				LangASTNode scopeNode = parent;
				// the scope starts from the start of the parent type declaration, until the end of the parent type declaration
				int startOffset = scopeNode.getStartChar();
				int endOffset = scopeNode.getStartChar() + scopeNode.getLength();
				if(endOffset > fileContent.length()) {
					endOffset = fileContent.length();
				}
				this.scope = new VariableScope(cu, filePath, startOffset, endOffset);
			}
		} else {
			elementType = LocationInfo.CodeElementType.VARIABLE_DECLARATION_STATEMENT; // var = value
			LangASTNode parent = assignment;
			while(parent != null && !(parent instanceof LangBlock) && !(parent instanceof LangTypeDeclaration) && !(parent instanceof LangCompilationUnit)) {
				parent = parent.getParent();
			}
			if(parent != null) {
				// the scope starts from the declaration of the variable, until the end of the parent block
				int startOffset = assignment.getStartChar();
				if(parent instanceof LangTypeDeclaration) {
					elementType = LocationInfo.CodeElementType.FIELD_DECLARATION; // class-level assignment
					startOffset = parent.getStartChar(); // the scope starts from the start of the parent type declaration
				}
				LangASTNode scopeNode = parent;
				int endOffset = scopeNode.getStartChar() + scopeNode.getLength();
				if(scopeNode instanceof LangBlock && scopeNode.getParent() instanceof LangIfStatement ifStatement) {
					//a variable defined in a branch of an if-elif-else chain is visible after the chain, from its definition until the end of the block enclosing the chain,
					//where an elif is an if statement nested as the else of the previous one
					LangIfStatement outermostIfStatement = ifStatement;
					while(outermostIfStatement.getParent() instanceof LangIfStatement previous && previous.getElseBody() == outermostIfStatement) {
						outermostIfStatement = previous;
					}
					scopeNode = outermostIfStatement.getParent();
					endOffset = scopeNode.getStartChar() + scopeNode.getLength();
					if(!activeVariableDeclarations.containsKey(variableName) && definedInAllBranches(outermostIfStatement, variableName)) {
						declaredInIfElseStatement = true;
					}
				}
				if(endOffset > fileContent.length()) {
					endOffset = fileContent.length();
				}
				this.scope = new VariableScope(cu, filePath, startOffset, endOffset);
			}
		}
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, assignment, elementType);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.type = new InferredType();

		// No annotations or modifiers for simple assignments
		this.annotations = new ArrayList<>();
		this.modifiers = new ArrayList<>();

		// Extract the right-hand side of the assignment as the initializer, which a declaration without a value does not have, i.e., id: int
		if(assignment.getRightSide() != null) {
			this.initializer = new AbstractExpression(
					assignment.getRootCompilationUnit(),
					sourceFolder,
					filePath,
					assignment.getRightSide(),
					LocationInfo.CodeElementType.EXPRESSION,
					container,
					activeVariableDeclarations,
					fileContent
			);
			AbstractCall creationCoveringEntireFragment = initializer.creationCoveringEntireFragment();
			if(creationCoveringEntireFragment != null ) {
				this.type = ((ObjectCreation)creationCoveringEntireFragment).getType();
			}
		}
		if(assignment.getDeclaredType() != null) {
			this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, assignment.getDeclaredType());
		}

		this.isAttribute = false;
		this.isParameter = false;
		this.isEnumConstant = false;
		this.isFinal = false;

		if (leftSide instanceof LangFieldAccess fieldAccess) {
			// Check if it's self.attribute
			if (fieldAccess.getExpression() instanceof LangSimpleName simpleName) {
				this.isAttribute = "self".equals(simpleName.getIdentifier());
			}
		}

		if (leftSide instanceof LangSingleVariableDeclaration singleVariableDeclaration) {
			this.isParameter = singleVariableDeclaration.isParameter();
			this.isEnumConstant = singleVariableDeclaration.isEnumConstant();
			this.isFinal = singleVariableDeclaration.isFinal();
		}

		StringBuilder signature = new StringBuilder();
		signature.append(variableName);
		if (!(type instanceof InferredType)) {
			signature.append(": ").append(type.toString());
		}
		this.actualSignature = signature.toString();
	}

	public VariableDeclaration(CompilationUnit cu, String sourceFolder, String filePath, VariableDeclarationFragment fragment, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		this(cu, sourceFolder, filePath, fragment, javaFileContent);
		this.initializer = fragment.getInitializer() != null ? new AbstractExpression(cu, sourceFolder, filePath, fragment.getInitializer(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, javaFileContent) : null;
	}

	//without the initializer, which for an attribute is created after the anonymous classes in it
	public VariableDeclaration(CompilationUnit cu, String sourceFolder, String filePath, VariableDeclarationFragment fragment, String javaFileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		List<IExtendedModifier> extendedModifiers = null;
		if(fragment.getParent() instanceof VariableDeclarationStatement) {
			VariableDeclarationStatement parent = (VariableDeclarationStatement)fragment.getParent();
			extendedModifiers = parent.modifiers();
			int modifiers = parent.getModifiers();
			if((modifiers & Modifier.FINAL) != 0) {
				this.isFinal = true;
			}
		}
		else if(fragment.getParent() instanceof VariableDeclarationExpression) {
			VariableDeclarationExpression parent = (VariableDeclarationExpression)fragment.getParent();
			extendedModifiers = parent.modifiers();
			int modifiers = parent.getModifiers();
			if((modifiers & Modifier.FINAL) != 0) {
				this.isFinal = true;
			}
		}
		else if(fragment.getParent() instanceof FieldDeclaration) {
			FieldDeclaration parent = (FieldDeclaration)fragment.getParent();
			extendedModifiers = parent.modifiers();
			int modifiers = parent.getModifiers();
			if((modifiers & Modifier.FINAL) != 0) {
				this.isFinal = true;
			}
		}
		int startSignatureOffset = -1;
		if(extendedModifiers != null) {
			for(IExtendedModifier extendedModifier : extendedModifiers) {
				if(extendedModifier.isAnnotation()) {
					Annotation annotation = (Annotation)extendedModifier;
					this.annotations.add(new UMLAnnotation(cu, sourceFolder, filePath, annotation, javaFileContent));
				}
				else if(extendedModifier.isModifier()) {
					Modifier modifier = (Modifier)extendedModifier;
					this.modifiers.add(new UMLModifier(cu, sourceFolder, filePath, modifier));
					if(startSignatureOffset == -1) {
						startSignatureOffset = modifier.getStartPosition();
					}
				}
			}
		}
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, fragment, extractVariableDeclarationType(fragment));
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = fragment.getName().getIdentifier();
		Type astType = extractType(fragment);
		if(astType != null) {
			this.type = UMLType.extractTypeObject(cu, sourceFolder, filePath, astType, fragment.getExtraDimensions(), javaFileContent);
			if(startSignatureOffset == -1) {
				startSignatureOffset = astType.getStartPosition();
			}
		}
		//a lambda parameter without a type, i.e., x in x -> x + 1
		else {
			this.type = new InferredType();
		}
		if(startSignatureOffset == -1) {
			startSignatureOffset = fragment.getName().getStartPosition();
		}
		ASTNode scopeNode = getScopeNode(fragment);
		int startOffset = 0;
		if(locationInfo.getCodeElementType().equals(CodeElementType.FIELD_DECLARATION)) {
			//field declarations have the entire type declaration as scope, regardless of the location they are declared
			startOffset = scopeNode.getStartPosition();
		}
		else {
			startOffset = fragment.getStartPosition();
		}
		int endOffset = scopeNode.getStartPosition() + scopeNode.getLength();
		this.scope = new VariableScope(cu, filePath, startOffset, endOffset);
		boolean anonymousClassInitializer = fragment.getInitializer() instanceof ClassInstanceCreation && ((ClassInstanceCreation)fragment.getInitializer()).getAnonymousClassDeclaration() != null;
		int endSignatureOffset = anonymousClassInitializer ?
				((ClassInstanceCreation)fragment.getInitializer()).getAnonymousClassDeclaration().getStartPosition() + 1 :
					fragment.getStartPosition() + fragment.getLength();
		this.actualSignature = javaFileContent.substring(startSignatureOffset, endSignatureOffset);
	}

	public VariableDeclaration(CompilationUnit cu, String sourceFolder, String filePath, SingleVariableDeclaration fragment, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		int modifiers = fragment.getModifiers();
		if((modifiers & Modifier.FINAL) != 0) {
			this.isFinal = true;
		}
		List<IExtendedModifier> extendedModifiers = fragment.modifiers();
		for(IExtendedModifier extendedModifier : extendedModifiers) {
			if(extendedModifier.isAnnotation()) {
				Annotation annotation = (Annotation)extendedModifier;
				this.annotations.add(new UMLAnnotation(cu, sourceFolder, filePath, annotation, javaFileContent));
			}
			else if(extendedModifier.isModifier()) {
				Modifier modifier = (Modifier)extendedModifier;
				this.modifiers.add(new UMLModifier(cu, sourceFolder, filePath, modifier));
			}
		}
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, fragment, extractVariableDeclarationType(fragment));
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = fragment.getName().getIdentifier();
		this.initializer = fragment.getInitializer() != null ? new AbstractExpression(cu, sourceFolder, filePath, fragment.getInitializer(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, javaFileContent) : null;
		Type astType = extractType(fragment);
		this.type = UMLType.extractTypeObject(cu, sourceFolder, filePath, astType, fragment.getExtraDimensions(), javaFileContent);
		int startOffset = fragment.getStartPosition();
		ASTNode scopeNode = getScopeNode(fragment);
		int endOffset = scopeNode.getStartPosition() + scopeNode.getLength();
		this.scope = new VariableScope(cu, filePath, startOffset, endOffset);
	}

	public VariableDeclaration(CompilationUnit cu, String sourceFolder, String filePath, SingleVariableDeclaration fragment, VariableDeclarationContainer container, boolean varargs, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		this(cu, sourceFolder, filePath, fragment, container, activeVariableDeclarations, javaFileContent);
		this.varargsParameter = varargs;
		if(varargs) {
			this.type.setVarargs();
		}
	}

	public VariableDeclaration(CompilationUnit cu, String sourceFolder, String filePath, EnumConstantDeclaration fragment, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		int modifiers = fragment.getModifiers();
		if((modifiers & Modifier.FINAL) != 0) {
			this.isFinal = true;
		}
		this.isEnumConstant = true;
		int startSignatureOffset = -1;
		List<IExtendedModifier> extendedModifiers = fragment.modifiers();
		for(IExtendedModifier extendedModifier : extendedModifiers) {
			if(extendedModifier.isAnnotation()) {
				Annotation annotation = (Annotation)extendedModifier;
				this.annotations.add(new UMLAnnotation(cu, sourceFolder, filePath, annotation, javaFileContent));
			}
			else if(extendedModifier.isModifier()) {
				Modifier modifier = (Modifier)extendedModifier;
				this.modifiers.add(new UMLModifier(cu, sourceFolder, filePath, modifier));
				if(startSignatureOffset == -1) {
					startSignatureOffset = modifier.getStartPosition();
				}
			}
		}
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, fragment, CodeElementType.ENUM_CONSTANT_DECLARATION);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = fragment.getName().getIdentifier();
		this.initializer = null;
		if(startSignatureOffset == -1) {
			startSignatureOffset = fragment.getName().getStartPosition();
		}
		if(fragment.getParent() instanceof EnumDeclaration) {
			EnumDeclaration enumDeclaration = (EnumDeclaration)fragment.getParent();
			this.type = UMLType.syntheticType(enumDeclaration.getName().getIdentifier(), LANG);
		}
		ASTNode scopeNode = fragment.getParent();
		int startOffset = scopeNode.getStartPosition();
		int endOffset = scopeNode.getStartPosition() + scopeNode.getLength();
		this.scope = new VariableScope(cu, filePath, startOffset, endOffset);
		int endSignatureOffset = fragment.getAnonymousClassDeclaration() != null ?
				fragment.getAnonymousClassDeclaration().getStartPosition() + 1 :
				fragment.getStartPosition() + fragment.getLength();
		this.actualSignature = javaFileContent.substring(startSignatureOffset, endSignatureOffset);
	}

	public String getActualSignature() {
		return actualSignature;
	}

	public LeafExpression asLeafExpression() {
		String asString = type != null ? type.toQualifiedString() : "" + variableName;
		return new LeafExpression(asString, getLocationInfo());
	}

	public String getVariableName() {
		return variableName;
	}

	public AbstractExpression getInitializer() {
		return initializer;
	}

	public void setInitializer(AbstractExpression initializer) {
		this.initializer = initializer;
	}

	public UMLType getType() {
		return type;
	}

	String getTypeAnnotation() {
		return typeAnnotation;
	}

	public VariableScope getScope() {
		return scope;
	}

	public Constants getLANG() {
		return LANG;
	}

	public boolean isLocalVariable() {
		return !isParameter && !isAttribute && !isEnumConstant;
	}

	public boolean isParameter() {
		return isParameter;
	}

	public void setParameter(boolean isParameter) {
		this.isParameter = isParameter;
	}

	public boolean isAttribute() {
		return isAttribute;
	}

	public void setAttribute(boolean isAttribute) {
		this.isAttribute = isAttribute;
	}

	public boolean isEnumConstant() {
		return isEnumConstant;
	}

	public void setEnumConstant(boolean isEnumConstant) {
		this.isEnumConstant = isEnumConstant;
	}

	public boolean isOptionalParameter() {
		return optionalParameter;
	}

	//the first parameter of a C# extension method, i.e., this MemberMap memberMap
	public boolean isExtensionReceiver() {
		return isParameter && LANG.equals(Constants.CSHARP) && modifiers.stream().anyMatch(modifier -> modifier.getKeyword().equals(LANG.THIS));
	}

	public boolean isVarargsParameter() {
		return varargsParameter;
	}

	public boolean isFinal() {
		return isFinal;
	}

	public List<UMLAnnotation> getAnnotations() {
		return annotations;
	}

	public Optional<UMLJavadoc> getJavadoc() {
		return javadoc;
	}

	public List<UMLModifier> getModifiers() {
		return modifiers;
	}

	public boolean isDeclaredInIfElseStatement() {
		return declaredInIfElseStatement;
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((scope == null) ? 0 : scope.hashCode());
		result = prime * result + ((variableName == null) ? 0 : variableName.hashCode());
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
		VariableDeclaration other = (VariableDeclaration) obj;
		if (scope == null) {
			if (other.scope != null)
				return false;
		} else if (!scope.equals(other.scope))
			return false;
		if (variableName == null) {
			if (other.variableName != null)
				return false;
		} else if (!variableName.equals(other.variableName))
			return false;
		return true;
	}

	public boolean sameKind(VariableDeclaration other) {
		return this.isParameter == other.isParameter && this.isEnumConstant == other.isEnumConstant && this.isAttribute == other.isAttribute;
	}

	public String toString() {
		StringBuilder sb = new StringBuilder();
        sb.append(variableName);
        if(LANG.equals(Constants.PYTHON) && type instanceof InferredType) {
        	return sb.toString();
        }
        sb.append(" : ");
        if(varargsParameter && LANG.equals(Constants.JAVA)) {
        	sb.append(type.toString().substring(0, type.toString().lastIndexOf("[]")));
        	sb.append("...");
        }
        else {
        	sb.append(reportedType());
        }
        return sb.toString();
	}

	public String toQualifiedString() {
		StringBuilder sb = new StringBuilder();
        sb.append(variableName);
        if(LANG.equals(Constants.PYTHON) && type instanceof InferredType) {
        	return sb.toString();
        }
        sb.append(" : ");
        if(varargsParameter && LANG.equals(Constants.JAVA)) {
        	sb.append(type.toQualifiedString().substring(0, type.toQualifiedString().lastIndexOf("[]")));
        	sb.append("...");
        }
        else {
        	sb.append(reportedType().toQualifiedString());
        }
        return sb.toString();
	}

	//the type of the member for a variable destructured from an object pattern annotated with a type literal, i.e., string for name in { name }: { name: string, age: number }
	public UMLType reportedType() {
		if(objectPatternProperty != null && type instanceof ListCompositeType literal) {
			UMLType memberType = literal.destructuredType(objectPatternProperty);
			if(memberType != null) {
				return memberType;
			}
		}
		return type;
	}

	public LocationInfo getLocationInfo() {
		return locationInfo;
	}

	public CodeRange codeRange() {
		return locationInfo.codeRange();
	}

	private static ASTNode getScopeNode(org.eclipse.jdt.core.dom.VariableDeclaration variableDeclaration) {
		if(variableDeclaration instanceof SingleVariableDeclaration) {
			if(variableDeclaration.getParent() instanceof TypePattern) {
				ASTNode grandParent = variableDeclaration.getParent().getParent();
				if(grandParent instanceof PatternInstanceofExpression) {
					ASTNode grandGrandParent = grandParent.getParent();
					if(grandGrandParent instanceof IfStatement || grandParent instanceof WhileStatement) {
						return grandGrandParent;
					}
					else if(grandGrandParent instanceof ParenthesizedExpression) {
						ASTNode p = grandGrandParent.getParent();
						if(p instanceof PrefixExpression && ((PrefixExpression)p).getOperator().equals(PrefixExpression.Operator.NOT)) {
							// The scope of a pattern variable can extend beyond the statement that introduced it
							// https://docs.oracle.com/en/java/javase/23/language/pattern-matching-instanceof.html#GUID-E8F57F2F-C14C-4822-9C70-7C76033D4331
							if(p.getParent() instanceof Statement)
								return p.getParent().getParent();
						}
					}
					else if(grandGrandParent instanceof InfixExpression) {
						return grandGrandParent.getParent();
					}
				}
			}
			return variableDeclaration.getParent();
		}
		else if(variableDeclaration instanceof VariableDeclarationFragment) {
			return variableDeclaration.getParent().getParent();
		}
		return null;
	}

	private static CodeElementType extractVariableDeclarationType(org.eclipse.jdt.core.dom.VariableDeclaration variableDeclaration) {
		if(variableDeclaration instanceof SingleVariableDeclaration) {
			return CodeElementType.SINGLE_VARIABLE_DECLARATION;
		}
		else if(variableDeclaration instanceof VariableDeclarationFragment) {
			VariableDeclarationFragment fragment = (VariableDeclarationFragment)variableDeclaration;
			if(fragment.getParent() instanceof VariableDeclarationStatement) {
				return CodeElementType.VARIABLE_DECLARATION_STATEMENT;
			}
			else if(fragment.getParent() instanceof VariableDeclarationExpression) {
				return CodeElementType.VARIABLE_DECLARATION_EXPRESSION;
			}
			else if(fragment.getParent() instanceof FieldDeclaration) {
				return CodeElementType.FIELD_DECLARATION;
			}
			else if(fragment.getParent() instanceof LambdaExpression) {
				return CodeElementType.LAMBDA_EXPRESSION_PARAMETER;
			}
		}
		return null;
	}

	private static CodeElementType extractVariableDeclarationType(Swc4jAstVarDeclarator variableDeclaration) {
		//TODO handle field declaration and parameter declaration cases
		ISwc4jAst parent = variableDeclaration.getParent();
		if(parent instanceof Swc4jAstVarDecl || parent instanceof Swc4jAstUsingDecl) {
			if(parent instanceof ISwc4jAstForHead) {
				return CodeElementType.VARIABLE_DECLARATION_EXPRESSION;
			}
			else {
				return CodeElementType.VARIABLE_DECLARATION_STATEMENT;
			}
		}
		return null;
	}

	private static Type extractType(org.eclipse.jdt.core.dom.VariableDeclaration variableDeclaration) {
		Type returnedVariableType = null;
		if(variableDeclaration instanceof SingleVariableDeclaration) {
			SingleVariableDeclaration singleVariableDeclaration = (SingleVariableDeclaration)variableDeclaration;
			returnedVariableType = singleVariableDeclaration.getType();
		}
		else if(variableDeclaration instanceof VariableDeclarationFragment) {
			VariableDeclarationFragment fragment = (VariableDeclarationFragment)variableDeclaration;
			if(fragment.getParent() instanceof VariableDeclarationStatement) {
				VariableDeclarationStatement variableDeclarationStatement = (VariableDeclarationStatement)fragment.getParent();
				returnedVariableType = variableDeclarationStatement.getType();
			}
			else if(fragment.getParent() instanceof VariableDeclarationExpression) {
				VariableDeclarationExpression variableDeclarationExpression = (VariableDeclarationExpression)fragment.getParent();
				returnedVariableType = variableDeclarationExpression.getType();
			}
			else if(fragment.getParent() instanceof FieldDeclaration) {
				FieldDeclaration fieldDeclaration = (FieldDeclaration)fragment.getParent();
				returnedVariableType = fieldDeclaration.getType();
			}
		}
		return returnedVariableType;
	}

	public boolean equalVariableDeclarationKind(VariableDeclaration other) {
		return this.locationInfo.getCodeElementType().equals(other.locationInfo.getCodeElementType());
	}

	public boolean equalInitializer(VariableDeclaration other) {
		if(this.getInitializer() == null && other.getInitializer() == null) {
			return true;
		}
		else if(this.getInitializer() != null && other.getInitializer() != null) {
			return this.getInitializer().getString().equals(other.getInitializer().getString());
		}
		return false;
	}

	public boolean equalType(VariableDeclaration other) {
		if(this.getType() == null && other.getType() == null) {
			return true;
		}
		else if(this.getType() != null && other.getType() != null) {
			return this.getType().equals(other.getType());
		}
		return false;
	}

	//the type is written in the code, unlike the inferred type of an unannotated TypeScript, Kotlin or Python parameter
	public boolean hasDeclaredType() {
		return type != null && !(type instanceof InferredType);
	}

	public boolean equalQualifiedType(VariableDeclaration other) {
		if(this.getType() == null && other.getType() == null) {
			return true;
		}
		else if(this.getType() != null && other.getType() != null) {
			return this.getType().equalsQualified(other.getType());
		}
		return false;
	}

	public VariableDeclaration getVariableDeclaration() {
		return this;
	}

	public void addStatementInScope(AbstractCodeFragment statement, boolean fieldWithOverwrittenScopeByLocalVariable) {
		if(scope.subsumes(statement.getLocationInfo())) {
			List<LeafExpression> variables = statement.getVariables();
			boolean matchFound = false;
			for(LeafExpression variable : variables) {
				if(fieldWithOverwrittenScopeByLocalVariable) {
					if(variable.getString().equals(LANG.THIS_DOT + variableName)) {
						scope.addStatementUsingVariable(statement);
						matchFound = true;
						break;
					}
				}
				else if(variable.getString().equals(variableName) || (isAttribute && variable.getString().equals(LANG.THIS_DOT + variableName))) {
					boolean isDeclarationVariable = false;
					//This is a python-specific handling to avoid considering variable declarations/assignments as variable accesses
					for(VariableDeclaration vd : statement.getVariableDeclarations()) {
						if(vd.getLocationInfo().getStartOffset() == variable.getLocationInfo().getStartOffset()) {
							isDeclarationVariable = true;
							break;
						}
					}
					if(!isDeclarationVariable) {
						scope.addStatementUsingVariable(statement);
						matchFound = true;
						break;
					}
				}
			}
			if(!matchFound) {
				for(LeafExpression variable : variables) {
					if(fieldWithOverwrittenScopeByLocalVariable) {
						if(variable.getString().equals(LANG.THIS_DOT + variableName + ".")) {
							scope.addStatementUsingVariable(statement);
							break;
						}
					}
					else if(variable.getString().startsWith(variableName + ".")) {
						scope.addStatementUsingVariable(statement);
						break;
					}
				}
			}
		}
	}

	public String getThisDot() {
		return LANG.THIS_DOT;
	}

	//the variable names a statement may use according to addStatementInScope: x for x, this.x, this.x. and for x.y (any prefix before a dot)
	public static Set<String> namesUsedInScope(AbstractCodeFragment statement, String thisDot) {
		Set<String> names = new HashSet<>();
		for(LeafExpression variable : statement.getVariables()) {
			String s = variable.getString();
			names.add(s);
			if(s.startsWith(thisDot)) {
				names.add(s.substring(thisDot.length()));
				if(s.endsWith(".") && s.length() > thisDot.length()) {
					names.add(s.substring(thisDot.length(), s.length()-1));
				}
			}
			for(int i = s.indexOf('.'); i >= 0; i = s.indexOf('.', i+1)) {
				names.add(s.substring(0, i));
			}
		}
		return names;
	}

	public Set<AbstractCodeFragment> getStatementsInScopeUsingVariable() {
		return scope.getStatementsInScopeUsingVariable();
	}

	public VariableDeclaration(KtFile ktFile, String sourceFolder, String filePath, KtProperty property, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, LocationInfo parentLocation) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(ktFile, sourceFolder, filePath, property, CodeElementType.FIELD_DECLARATION);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		KtModifierList modifierList = property.getModifierList();
		if(modifierList != null) {
			for (PsiElement modifier : modifierList.getChildren()) {
				if (modifier instanceof KtAnnotationEntry annotationEntry) {
					annotations.add(new UMLAnnotation(ktFile, sourceFolder, filePath, annotationEntry, fileContent));
				}
			}
			if (modifierList.hasModifier(PUBLIC_KEYWORD)) {
				UMLModifier modifier = new UMLModifier(ktFile, sourceFolder, filePath, modifierList.getModifier(PUBLIC_KEYWORD));
				modifiers.add(modifier);
			}
			if (modifierList.hasModifier(PROTECTED_KEYWORD)) {
				UMLModifier modifier = new UMLModifier(ktFile, sourceFolder, filePath, modifierList.getModifier(PROTECTED_KEYWORD));
				modifiers.add(modifier);
			}
			if (modifierList.hasModifier(PRIVATE_KEYWORD)) {
				UMLModifier modifier = new UMLModifier(ktFile, sourceFolder, filePath, modifierList.getModifier(PRIVATE_KEYWORD));
				modifiers.add(modifier);
			}
			if (modifierList.hasModifier(INTERNAL_KEYWORD)) {
				UMLModifier modifier = new UMLModifier(ktFile, sourceFolder, filePath, modifierList.getModifier(INTERNAL_KEYWORD));
				modifiers.add(modifier);
			}
			if (modifierList.hasModifier(OPEN_KEYWORD)) {
				UMLModifier modifier = new UMLModifier(ktFile, sourceFolder, filePath, modifierList.getModifier(OPEN_KEYWORD));
				modifiers.add(modifier);
			}
			if (modifierList.hasModifier(OVERRIDE_KEYWORD)) {
				UMLModifier modifier = new UMLModifier(ktFile, sourceFolder, filePath, modifierList.getModifier(OVERRIDE_KEYWORD));
				modifiers.add(modifier);
			}
		}
		this.variableName = property.getName();
		this.initializer = property.getInitializer() != null ? new AbstractExpression(ktFile, sourceFolder, filePath, property.getInitializer(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent) : null;
		if(property.getInitializer() == null)
			this.initializer = property.getDelegate() != null ? new AbstractExpression(ktFile, sourceFolder, filePath, property.getDelegate().getExpression(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent) : null;
		KtTypeReference type = property.getTypeReference();
		this.type = UMLType.extractTypeObject(ktFile, sourceFolder, filePath, fileContent, type, 0);
		this.scope = new VariableScope(ktFile, filePath, parentLocation.getStartOffset(), parentLocation.getEndOffset());
	}

	public VariableDeclaration(KtFile ktFile, String sourceFolder, String filePath, KtParameter parameter, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, LocationInfo parentLocation) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		//an untyped lambda parameter is a lambda expression parameter, as in Java, i.e., detectedLeak in detectedLeaks.forEach { detectedLeak -> ... }
		boolean lambdaExpressionParameter = parameter.getParent() != null && parameter.getParent().getParent() instanceof KtFunctionLiteral && parameter.getTypeReference() == null;
		this.locationInfo = new LocationInfo(ktFile, sourceFolder, filePath, parameter, lambdaExpressionParameter ? CodeElementType.LAMBDA_EXPRESSION_PARAMETER : CodeElementType.SINGLE_VARIABLE_DECLARATION);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		//the KDoc of the parameter, i.e., class A(/** doc */ val x: Int)
		this.javadoc = Optional.ofNullable(KotlinFileProcessor.generateDocComment(ktFile, sourceFolder, filePath, fileContent, parameter.getDocComment()));
		KtModifierList modifierList = parameter.getModifierList();
		if(modifierList != null) {
			for (PsiElement modifier : modifierList.getChildren()) {
				if (modifier instanceof KtAnnotationEntry annotationEntry) {
					annotations.add(new UMLAnnotation(ktFile, sourceFolder, filePath, annotationEntry, fileContent));
				}
			}
		}
		this.variableName = parameter.getName();
		this.initializer = parameter.getDefaultValue() != null ? new AbstractExpression(ktFile, sourceFolder, filePath, parameter.getDefaultValue(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent) : null;
		KtTypeReference type = parameter.getTypeReference();
		this.type = UMLType.extractTypeObject(ktFile, sourceFolder, filePath, fileContent, type, 0);
		this.varargsParameter = parameter.isVarArg();
		if(parameter.isVarArg()) {
			this.type.setVarargs();
		}
		this.scope = new VariableScope(ktFile, filePath, this.locationInfo.getStartOffset(), parentLocation.getEndOffset());
	}

	public VariableDeclaration(KtFile ktFile, String sourceFolder, String filePath, KtDestructuringDeclarationEntry parameter, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, LocationInfo parentLocation) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(ktFile, sourceFolder, filePath, parameter, CodeElementType.SINGLE_VARIABLE_DECLARATION);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		KtModifierList modifierList = parameter.getModifierList();
		if(modifierList != null) {
			for (PsiElement modifier : modifierList.getChildren()) {
				if (modifier instanceof KtAnnotationEntry annotationEntry) {
					annotations.add(new UMLAnnotation(ktFile, sourceFolder, filePath, annotationEntry, fileContent));
				}
			}
		}
		this.variableName = parameter.getName();
		this.initializer = parameter.getInitializer() != null ? new AbstractExpression(ktFile, sourceFolder, filePath, parameter.getInitializer(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent) : null;
		KtTypeReference type = parameter.getTypeReference();
		this.type = UMLType.extractTypeObject(ktFile, sourceFolder, filePath, fileContent, type, 0);
		this.scope = new VariableScope(ktFile, filePath, this.locationInfo.getStartOffset(), parentLocation.getEndOffset());
	}

	public VariableDeclaration(KtFile ktFile, String sourceFolder, String filePath, KtEnumEntry enumConstant, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, LocationInfo parentLocation) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(ktFile, sourceFolder, filePath, enumConstant, CodeElementType.ENUM_CONSTANT_DECLARATION);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		KtModifierList modifierList = enumConstant.getModifierList();
		if(modifierList != null) {
			for (PsiElement modifier : modifierList.getChildren()) {
				if (modifier instanceof KtAnnotationEntry annotationEntry) {
					annotations.add(new UMLAnnotation(ktFile, sourceFolder, filePath, annotationEntry, fileContent));
				}
			}
		}
		this.variableName = enumConstant.getName();
		if(enumConstant.getParent() instanceof KtClassBody classBody && classBody.getParent() instanceof KtClass enumClass) {
			this.type = UMLType.syntheticType(enumClass.getName(), LANG);
		}
		this.scope = new VariableScope(ktFile, filePath, this.locationInfo.getStartOffset(), parentLocation.getEndOffset());
	}

	public VariableDeclaration(String sourceFolder, String filePath, Swc4jAstVarDeclarator fragment, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, fragment, extractVariableDeclarationType(fragment), fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		ISwc4jAstPat namePat = fragment.getName();
		Swc4jAstTsTypeAnn typeAnnotation = extractTypeAnnotation(namePat);
		if(typeAnnotation != null) {
			ISwc4jAstTsType type = typeAnnotation.getTypeAnn();
			this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, type, 0);
			this.typeAnnotation = TypeScriptFlattener.flatten(typeAnnotation, fileContent);
		}
		else {
			this.type = new InferredType();
		}
		List<String> variableNames = extractVariableNames(namePat);
		if(variableNames.size() == 1) {
			this.variableName = variableNames.get(0);
		}
		this.initializer = fragment.getInit().isPresent() ? new AbstractExpression(sourceFolder, filePath, fragment.getInit().get(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent, typeDeclarations) : null;
		//first parent is Swc4jAstVarDecl, next parent is either a block, module root, or a composite statement
		ISwc4jAst scopeNode = getScopeNode(fragment);
		int startOffset = fragment.getSpan().getStart();
		int endOffset = scopeNode.getSpan().getEnd();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
	}


	public VariableDeclaration(String sourceFolder, String filePath, Swc4jAstAssignExpr assignment, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, assignment.getParent(), CodeElementType.FIELD_DECLARATION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		ISwc4jAstAssignTarget assignTarget = assignment.getLeft();
		//this.x = value; in a constructor, or C.X = value; for the static attribute X of the ES5 class C
		if(assignTarget instanceof Swc4jAstMemberExpr memberExpr && (memberExpr.getObj() instanceof Swc4jAstThisExpr || memberExpr.getObj() instanceof Swc4jAstIdent)) {
			ISwc4jAstMemberProp prop = memberExpr.getProp();
			this.variableName = fileContent.substring(prop.getSpan().getStart(), prop.getSpan().getEnd());
			this.isAttribute = true;
		}
		this.type = new InferredType();
		this.initializer = new AbstractExpression(sourceFolder, filePath, assignment.getRight(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent, typeDeclarations);
		ISwc4jAst scopeNode = getScopeNode(assignment.getParent());
		if(scopeNode instanceof Swc4jAstConstructor) {
			scopeNode = scopeNode.getParent();
		}
		//the static attribute of an ES5 class assigned at module level is in the scope of the module
		if(scopeNode == null) {
			scopeNode = assignment;
			while(scopeNode.getParent() != null) {
				scopeNode = scopeNode.getParent();
			}
		}
		int startOffset = scopeNode.getSpan().getStart();
		int endOffset = scopeNode.getSpan().getEnd();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
	}

	public VariableDeclaration(String sourceFolder, String filePath, Swc4jAstClassProp classProperty, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, classProperty, CodeElementType.FIELD_DECLARATION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.isAttribute = true;
		ISwc4jAstPropName key = classProperty.getKey();
		Optional<Swc4jAstTsTypeAnn> typeAnnotation = classProperty.getTypeAnn();
		if(typeAnnotation.isPresent()) {
			ISwc4jAstTsType type = typeAnnotation.get().getTypeAnn();
			this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, type, 0);
		}
		else {
			this.type = new InferredType();
		}
		this.variableName = TypeScriptFileProcessor.memberName(key, fileContent);
		this.initializer = classProperty.getValue().isPresent() ? new AbstractExpression(sourceFolder, filePath, classProperty.getValue().get(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent, typeDeclarations) : null;
		ISwc4jAst scopeNode = getScopeNode(classProperty);
		int startOffset = scopeNode.getSpan().getStart();
		int endOffset = scopeNode.getSpan().getEnd();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
	}

	public VariableDeclaration(String sourceFolder, String filePath, Swc4jAstPrivateProp classProperty, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, classProperty, CodeElementType.FIELD_DECLARATION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.isAttribute = true;
		Swc4jAstPrivateName key = classProperty.getKey();
		Optional<Swc4jAstTsTypeAnn> typeAnnotation = classProperty.getTypeAnn();
		if(typeAnnotation.isPresent()) {
			ISwc4jAstTsType type = typeAnnotation.get().getTypeAnn();
			this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, type, 0);
		}
		else {
			this.type = new InferredType();
		}
		this.variableName = key.getName();
		this.initializer = classProperty.getValue().isPresent() ? new AbstractExpression(sourceFolder, filePath, classProperty.getValue().get(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent, typeDeclarations) : null;
		ISwc4jAst scopeNode = getScopeNode(classProperty);
		int startOffset = scopeNode.getSpan().getStart();
		int endOffset = scopeNode.getSpan().getEnd();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
	}

	public VariableDeclaration(String sourceFolder, String filePath, Swc4jAstAutoAccessor classProperty, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, classProperty, CodeElementType.FIELD_DECLARATION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.isAttribute = true;
		ISwc4jAstKey key = classProperty.getKey();
		Optional<Swc4jAstTsTypeAnn> typeAnnotation = classProperty.getTypeAnn();
		if(typeAnnotation.isPresent()) {
			ISwc4jAstTsType type = typeAnnotation.get().getTypeAnn();
			this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, type, 0);
		}
		else {
			this.type = new InferredType();
		}
		this.variableName = key.toString();
		this.initializer = classProperty.getValue().isPresent() ? new AbstractExpression(sourceFolder, filePath, classProperty.getValue().get(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent, typeDeclarations) : null;
		ISwc4jAst scopeNode = getScopeNode(classProperty);
		int startOffset = scopeNode.getSpan().getStart();
		int endOffset = scopeNode.getSpan().getEnd();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
	}

	public VariableDeclaration(String sourceFolder, String filePath, Swc4jAstTsTypeAnn typeAnnotation, Swc4jAstBindingIdent fragment, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this(sourceFolder, filePath, typeAnnotation, fragment, false, container, activeVariableDeclarations, fileContent);
	}

	//a parameter entry is located at its entry in the parameter pattern and has its default value as initializer
	public VariableDeclaration(String sourceFolder, String filePath, Swc4jAstTsTypeAnn typeAnnotation, Swc4jAstBindingIdent fragment, boolean parameterEntry,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this(sourceFolder, filePath, typeAnnotation, fragment, parameterEntry ? parameterEntry(fragment) : fragment, CodeElementType.VARIABLE_DECLARATION_EXPRESSION, container, activeVariableDeclarations, fileContent);
		if(parameterEntry) {
			this.initializer = parameterInitializer(sourceFolder, filePath, fragment, container, activeVariableDeclarations, fileContent);
			this.optionalParameter = fragment.getId().isOptional();
		}
		if(parameterEntry) {
			setObjectPatternProperty(fragment);
		}
	}

	//the declaration located at another AST node than its binding identifier, i.e., the index signature of its key,
	//or the name without the type annotation of a catch clause parameter
	public VariableDeclaration(String sourceFolder, String filePath, Swc4jAstTsTypeAnn typeAnnotation, Swc4jAstBindingIdent fragment, ISwc4jAst location, CodeElementType codeElementType,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, location, codeElementType, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = fragment.getId().getSym();
		if(typeAnnotation != null) {
			ISwc4jAstTsType type = typeAnnotation.getTypeAnn();
			this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, type, 0);
		}
		else {
			this.type = new InferredType();
		}
		//this.initializer = fragment.getInit().isPresent() ? new AbstractExpression(sourceFolder, filePath, fragment.getInit().get(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent) : null;
		ISwc4jAst scopeNode = getScopeNode(fragment);
		int startOffset = fragment.getSpan().getStart();
		int endOffset = scopeNode.getSpan().getEnd();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
	}

	public VariableDeclaration(String sourceFolder, String filePath, UMLType typeAnnotation, Swc4jAstBindingIdent fragment, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this(sourceFolder, filePath, typeAnnotation, fragment, false, container, activeVariableDeclarations, fileContent);
	}

	//a parameter entry is located at its entry in the parameter pattern and has its default value as initializer
	public VariableDeclaration(String sourceFolder, String filePath, UMLType typeAnnotation, Swc4jAstBindingIdent fragment, boolean parameterEntry,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, parameterEntry ? parameterEntry(fragment) : fragment, CodeElementType.VARIABLE_DECLARATION_EXPRESSION, fileContent);
		if(parameterEntry) {
			this.initializer = parameterInitializer(sourceFolder, filePath, fragment, container, activeVariableDeclarations, fileContent);
			this.optionalParameter = fragment.getId().isOptional();
		}
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = fragment.getId().getSym();
		this.type = typeAnnotation;
		if(parameterEntry) {
			setObjectPatternProperty(fragment);
		}
		//this.initializer = fragment.getInit().isPresent() ? new AbstractExpression(sourceFolder, filePath, fragment.getInit().get(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent) : null;
		ISwc4jAst scopeNode = getScopeNode(fragment);
		int startOffset = fragment.getSpan().getStart();
		int endOffset = scopeNode.getSpan().getEnd();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
	}

	public VariableDeclaration(String sourceFolder, String filePath, Swc4jAstTsTypeAnn typeAnnotation, Swc4jAstIdent fragment, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, fragment, CodeElementType.VARIABLE_DECLARATION_EXPRESSION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = fragment.getSym();
		if(typeAnnotation != null) {
			ISwc4jAstTsType type = typeAnnotation.getTypeAnn();
			this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, type, 0);
		}
		else {
			this.type = new InferredType();
		}
		//this.initializer = fragment.getInit().isPresent() ? new AbstractExpression(sourceFolder, filePath, fragment.getInit().get(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent) : null;
		ISwc4jAst scopeNode = getScopeNode(fragment);
		int startOffset = fragment.getSpan().getStart();
		int endOffset = scopeNode.getSpan().getEnd();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
	}

	public VariableDeclaration(String sourceFolder, String filePath, Swc4jAstTsTypeAnn typeAnnotation, Swc4jAstIdentName fragment, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, fragment, CodeElementType.VARIABLE_DECLARATION_EXPRESSION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = fragment.getSym();
		if(typeAnnotation != null) {
			ISwc4jAstTsType type = typeAnnotation.getTypeAnn();
			this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, type, 0);
		}
		else {
			this.type = new InferredType();
		}
		//this.initializer = fragment.getInit().isPresent() ? new AbstractExpression(sourceFolder, filePath, fragment.getInit().get(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent) : null;
		ISwc4jAst scopeNode = getScopeNode(fragment);
		int startOffset = fragment.getSpan().getStart();
		int endOffset = scopeNode.getSpan().getEnd();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
	}

	public VariableDeclaration(String sourceFolder, String filePath, Swc4jAstTsTypeAnn typeAnnotation, Swc4jAstStr fragment, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.annotations = new ArrayList<UMLAnnotation>();
		this.modifiers = new ArrayList<UMLModifier>();
		this.locationInfo = new LocationInfo(sourceFolder, filePath, fragment, CodeElementType.VARIABLE_DECLARATION_EXPRESSION, fileContent);
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		this.variableName = fragment.getRaw().isPresent() ? fragment.getRaw().get() : fragment.getValue();
		if(typeAnnotation != null) {
			ISwc4jAstTsType type = typeAnnotation.getTypeAnn();
			this.type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, type, 0);
		}
		else {
			this.type = new InferredType();
		}
		//this.initializer = fragment.getInit().isPresent() ? new AbstractExpression(sourceFolder, filePath, fragment.getInit().get(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent) : null;
		ISwc4jAst scopeNode = getScopeNode(fragment);
		int startOffset = fragment.getSpan().getStart();
		int endOffset = scopeNode.getSpan().getEnd();
		this.scope = new VariableScope(filePath, startOffset, endOffset);
	}

	private ISwc4jAst getScopeNode(ISwc4jAst node) {
		ISwc4jAst parent = node.getParent();
		while(parent != null) {
			if(parent instanceof Swc4jAstVarDecl || parent instanceof Swc4jAstUsingDecl) {
				return parent.getParent();
			}
			else if(parent instanceof Swc4jAstFunction) {
				return parent;
			}
			else if(parent instanceof Swc4jAstConstructor) {
				return parent;
			}
			else if(parent instanceof Swc4jAstTsTypeAliasDecl) {
				return parent;
			}
			else if(parent instanceof Swc4jAstTsInterfaceDecl) {
				return parent;
			}
			else if(parent instanceof Swc4jAstTsEnumDecl) {
				return parent;
			}
			else if(parent instanceof Swc4jAstClass) {
				return parent;
			}
			else if(parent instanceof Swc4jAstArrowExpr) {
				return parent;
			}
			else if(parent instanceof Swc4jAstCatchClause) {
				return parent;
			}
			else if(parent instanceof Swc4jAstObjectLit) {
				return parent;
			}
			parent = parent.getParent();
		}
		return null;
	}

	public static Swc4jAstTsTypeAnn extractTypeAnnotation(ISwc4jAstPat namePat) {
		Swc4jAstTsTypeAnn typeAnnotation = null;
		if(namePat instanceof Swc4jAstArrayPat array) {
			if(array.getTypeAnn().isPresent())
				typeAnnotation =  array.getTypeAnn().get();
		}
		else if(namePat instanceof Swc4jAstAssignPat assignPat) {
			typeAnnotation = extractTypeAnnotation(assignPat.getLeft());
		}
		else if(namePat instanceof Swc4jAstBindingIdent binding) {
			if(binding.getTypeAnn().isPresent())
				typeAnnotation =  binding.getTypeAnn().get();
		}
		else if(namePat instanceof Swc4jAstObjectPat object) {
			if(object.getTypeAnn().isPresent())
				typeAnnotation =  object.getTypeAnn().get();
		}
		else if(namePat instanceof Swc4jAstRestPat rest) {
			if(rest.getTypeAnn().isPresent())
				typeAnnotation =  rest.getTypeAnn().get();
		}
		return typeAnnotation;
	}

	//the entry of a parameter in its pattern, whose default value is the initializer, i.e., port = 0, selectedAriaKey = 'aria-selected',
	//onFocus: onFocusCallback, ...other and private round: number in f(port = 0, { selectedAriaKey = 'aria-selected', onFocus: onFocusCallback, ...other })
	private static ISwc4jAst parameterEntry(Swc4jAstBindingIdent identifier) {
		ISwc4jAst entry = identifier;
		ISwc4jAst parent = identifier.getParent();
		if(parent instanceof Swc4jAstAssignPat assignPat && assignPat.getLeft() == identifier) {
			entry = assignPat;
			parent = assignPat.getParent();
		}
		else if(parent instanceof Swc4jAstAssignPatProp assignPatProp && assignPatProp.getKey() == identifier) {
			entry = assignPatProp;
			parent = assignPatProp.getParent();
		}
		if(parent instanceof Swc4jAstKeyValuePatProp keyValuePatProp && keyValuePatProp.getValue() == entry) {
			entry = keyValuePatProp;
		}
		else if(parent instanceof Swc4jAstRestPat restPat && restPat.getArg() == entry) {
			entry = restPat;
		}
		//the parameter property with its modifiers, as in the AST, i.e., private round: number
		if(entry.getParent() instanceof Swc4jAstTsParamProp paramProp) {
			entry = paramProp;
		}
		return entry;
	}

	//the parameter destructured from the object pattern, which is the entire parameter, i.e., a and c in f({a, b: c}: Props) or f({a, b: c} = {})
	private void setObjectPatternProperty(Swc4jAstBindingIdent identifier) {
		ISwc4jAst entry = parameterEntry(identifier);
		if(entry instanceof Swc4jAstTsParamProp) {
			return;
		}
		ISwc4jAst objectPattern = entry.getParent();
		if(!(objectPattern instanceof Swc4jAstObjectPat)) {
			return;
		}
		ISwc4jAst parent = objectPattern.getParent();
		if(parent instanceof Swc4jAstAssignPat assignPat && assignPat.getLeft() == objectPattern) {
			parent = assignPat.getParent();
		}
		//a nested pattern, but not an arrow function, which is also a pattern in swc4j, i.e., ({ x, y }) => x + y
		if((parent instanceof ISwc4jAstPat && !(parent instanceof Swc4jAstArrowExpr)) || parent instanceof ISwc4jAstObjectPatProp) {
			return;
		}
		this.objectPatternOffset = objectPattern.getSpan().getStart();
		if(entry instanceof Swc4jAstAssignPatProp) {
			this.objectPatternProperty = identifier.getId().getSym();
		}
		else if(entry instanceof Swc4jAstKeyValuePatProp keyValuePatProp) {
			ISwc4jAstPropName key = keyValuePatProp.getKey();
			if(key instanceof Swc4jAstIdentName identName) {
				this.objectPatternProperty = identName.getSym();
			}
			else if(key instanceof Swc4jAstStr str) {
				this.objectPatternProperty = str.getValue();
			}
		}
	}

	public boolean isDestructuredFromObjectPattern() {
		return objectPatternOffset != -1;
	}

	public boolean sameObjectPattern(VariableDeclaration other) {
		return objectPatternOffset != -1 && objectPatternOffset == other.objectPatternOffset &&
				locationInfo.getFilePath().equals(other.locationInfo.getFilePath());
	}

	public String getObjectPatternProperty() {
		return objectPatternProperty;
	}

	//the variables destructured from object patterns annotated with type literals, whose own members did not change, although other members changed,
	//i.e., track in { track, showAlbum }: { track: MediaItem, showAlbum: boolean } -> { track, showAlbum }: { track: MediaItem, showAlbum?: boolean } (Musish eadddbcd)
	//or a variable destructured on one side only, i.e., track in { track }: { track: MediaItem } -> track: MediaItem
	public boolean unchangedObjectPatternMember(VariableDeclaration other) {
		if((objectPatternProperty != null) != (other.objectPatternProperty != null)) {
			return type != null && other.type != null && reportedType().unchanged(other.reportedType());
		}
		return objectPatternProperty != null && other.objectPatternProperty != null &&
				type instanceof ListCompositeType literal && other.type instanceof ListCompositeType otherLiteral &&
				literal.unchangedMember(objectPatternProperty, otherLiteral, other.objectPatternProperty);
	}

	private static ISwc4jAstExpr parameterDefaultValue(Swc4jAstBindingIdent identifier) {
		ISwc4jAst parent = identifier.getParent();
		if(parent instanceof Swc4jAstAssignPat assignPat && assignPat.getLeft() == identifier) {
			return assignPat.getRight();
		}
		if(parent instanceof Swc4jAstAssignPatProp assignPatProp && assignPatProp.getKey() == identifier) {
			return assignPatProp.getValue().orElse(null);
		}
		return null;
	}

	private AbstractExpression parameterInitializer(String sourceFolder, String filePath, Swc4jAstBindingIdent identifier, VariableDeclarationContainer container,
			Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		ISwc4jAstExpr defaultValue = parameterDefaultValue(identifier);
		return defaultValue != null ? new AbstractExpression(sourceFolder, filePath, defaultValue, CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent, new ArrayList<>()) : null;
	}

	public static List<Swc4jAstBindingIdent> extractVariables(ISwc4jAstPat namePat) {
		List<Swc4jAstBindingIdent> variables = new ArrayList<>();
		if(namePat instanceof Swc4jAstArrayPat array) {
			List<Optional<ISwc4jAstPat>> elements = array.getElems();
			for(Optional<ISwc4jAstPat> element : elements) {
				if(element.isPresent()) {
					variables.addAll(extractVariables(element.get()));
				}
			}
		}
		else if(namePat instanceof Swc4jAstAssignPat assignPat) {
			ISwc4jAstPat pat = assignPat.getLeft();
			variables.addAll(extractVariables(pat));
			//ISwc4jAstExpr expr = assignPat.getRight();
		}
		else if(namePat instanceof Swc4jAstBindingIdent binding) {
			variables.add(binding);
		}
		else if(namePat instanceof Swc4jAstObjectPat object) {
			for(ISwc4jAstObjectPatProp prop : object.getProps()) {
				if(prop instanceof Swc4jAstAssignPatProp assignPatProp) {
					variables.addAll(extractVariables(assignPatProp.getKey()));
				}
				else if(prop instanceof Swc4jAstKeyValuePatProp keyValuePatProp) {
					//ISwc4jAstPropName key = keyValuePatProp.getKey();
					ISwc4jAstPat value = keyValuePatProp.getValue();
					variables.addAll(extractVariables(value));
				}
				else if(prop instanceof Swc4jAstRestPat restPat) {
					ISwc4jAstPat pat = restPat.getArg();
					variables.addAll(extractVariables(pat));
				}
			}
		}
		else if(namePat instanceof Swc4jAstRestPat rest) {
			ISwc4jAstPat pat = rest.getArg();
			variables.addAll(extractVariables(pat));
		}
		return variables;
	}

	private static List<String> extractVariableNames(ISwc4jAstPat namePat) {
		List<String> names = new ArrayList<>();
		if(namePat instanceof Swc4jAstArrayPat array) {
			List<Optional<ISwc4jAstPat>> elements = array.getElems();
			for(Optional<ISwc4jAstPat> element : elements) {
				if(element.isPresent()) {
					names.addAll(extractVariableNames(element.get()));
				}
			}
		}
		else if(namePat instanceof Swc4jAstAssignPat assignPat) {
			ISwc4jAstPat pat = assignPat.getLeft();
			names.addAll(extractVariableNames(pat));
			//ISwc4jAstExpr expr = assignPat.getRight();
		}
		else if(namePat instanceof Swc4jAstBindingIdent binding) {
			names.add(binding.getId().getSym());
		}
		else if(namePat instanceof Swc4jAstObjectPat object) {
			for(ISwc4jAstObjectPatProp prop : object.getProps()) {
				if(prop instanceof Swc4jAstAssignPatProp assignPatProp) {
					names.addAll(extractVariableNames(assignPatProp.getKey()));
				}
				else if(prop instanceof Swc4jAstKeyValuePatProp keyValuePatProp) {
					//ISwc4jAstPropName key = keyValuePatProp.getKey();
					ISwc4jAstPat value = keyValuePatProp.getValue();
					names.addAll(extractVariableNames(value));
				}
				else if(prop instanceof Swc4jAstRestPat restPat) {
					ISwc4jAstPat pat = restPat.getArg();
					names.addAll(extractVariableNames(pat));
				}
			}
		}
		else if(namePat instanceof Swc4jAstRestPat rest) {
			ISwc4jAstPat pat = rest.getArg();
			names.addAll(extractVariableNames(pat));
		}
		return names;
	}
}
