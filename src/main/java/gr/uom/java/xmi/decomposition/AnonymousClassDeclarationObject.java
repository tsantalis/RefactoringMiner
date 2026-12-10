package gr.uom.java.xmi.decomposition;

import static gr.uom.java.xmi.decomposition.Visitor.stringify;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.jdt.core.dom.AnonymousClassDeclaration;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.jetbrains.kotlin.psi.KtFile;
import org.jetbrains.kotlin.psi.KtObjectDeclaration;

import com.caoccao.javet.swc4j.ast.expr.Swc4jAstClassExpr;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstObjectLit;

import extension.ast.node.LangASTNode;
import extension.ast.node.unit.LangCompilationUnit;
import extension.ast.visitor.LangVisitor;

import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.diff.CodeRange;
import gr.uom.java.xmi.LocationInfoProvider;

public class AnonymousClassDeclarationObject implements LocationInfoProvider {
	private LocationInfo locationInfo;
	private AnonymousClassDeclaration astNode;
	private String astNodeString;
	//a TypeScript object literal or a Python dict literal, i.e., {"id": 100}
	private boolean objectLiteral;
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
	private List<TernaryOperatorExpression> ternaryOperatorExpressions = new ArrayList<TernaryOperatorExpression>();
	private List<LambdaExpressionObject> lambdas = new ArrayList<LambdaExpressionObject>();
	private List<ComprehensionExpression> comprehensions = new ArrayList<ComprehensionExpression>();
	//the anonymous class of the declaration, set where the model creates it, since the statements of the declaration may be mapped by the mapper of another container
	private UMLAnonymousClass anonymousClass;
	
	public AnonymousClassDeclarationObject(CompilationUnit cu, String sourceFolder, String filePath, AnonymousClassDeclaration anonymous) {
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, anonymous, CodeElementType.ANONYMOUS_CLASS_DECLARATION);
		this.astNode = anonymous;
		this.astNodeString = stringify(anonymous);
	}

	public AnonymousClassDeclarationObject(KtFile cu, String sourceFolder, String filePath, KtObjectDeclaration objectDeclaration) {
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, objectDeclaration, CodeElementType.ANONYMOUS_CLASS_DECLARATION);
		this.astNodeString = KotlinFlattener.flatten(objectDeclaration);
	}

	public AnonymousClassDeclarationObject(String sourceFolder, String filePath, Swc4jAstObjectLit objectLiteral, String fileContent) {
		this.locationInfo = new LocationInfo(sourceFolder, filePath, objectLiteral, CodeElementType.ANONYMOUS_CLASS_DECLARATION, fileContent);
		this.astNodeString = TypeScriptVisitor.text(fileContent, objectLiteral);
		this.objectLiteral = true;
	}

	//a class expression of JavaScript and TypeScript, i.e., class { static {...} } in return class { static {...} }, _decorated_class;
	public AnonymousClassDeclarationObject(String sourceFolder, String filePath, Swc4jAstClassExpr classExpression, String fileContent) {
		this.locationInfo = new LocationInfo(sourceFolder, filePath, classExpression, CodeElementType.ANONYMOUS_CLASS_DECLARATION, fileContent);
		this.astNodeString = TypeScriptVisitor.text(fileContent, classExpression);
	}

	public AnonymousClassDeclarationObject(LangCompilationUnit cu, String sourceFolder, String filePath, LangASTNode dictionary, String fileContent) {
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, dictionary, CodeElementType.ANONYMOUS_CLASS_DECLARATION);
		//flattened like the statements, which contain it
		this.astNodeString = LangVisitor.stringify(dictionary);
		this.objectLiteral = true;
	}

	public LocationInfo getLocationInfo() {
		return locationInfo;
	}

	public UMLAnonymousClass getAnonymousClass() {
		return anonymousClass;
	}

	public void setAnonymousClass(UMLAnonymousClass anonymousClass) {
		this.anonymousClass = anonymousClass;
	}

	public AnonymousClassDeclaration getAstNode() {
		return astNode;
	}

	public void setAstNode(AnonymousClassDeclaration node) {
		this.astNode = node;
	}
	
	public String toString() {
		return astNodeString;
	}

	public boolean isObjectLiteral() {
		return objectLiteral;
	}

	public List<AbstractCall> getMethodInvocations() {
		return methodInvocations;
	}

	public List<VariableDeclaration> getVariableDeclarations() {
		return variableDeclarations;
	}

	public List<String> getTypes() {
		return types;
	}

	public List<AnonymousClassDeclarationObject> getAnonymousClassDeclarationsRecursively() {
		List<AnonymousClassDeclarationObject> list = new ArrayList<AnonymousClassDeclarationObject>();
		for(AnonymousClassDeclarationObject anonymous : anonymousClassDeclarations) {
			list.add(anonymous);
			list.addAll(anonymous.getAnonymousClassDeclarationsRecursively());
		}
		return list;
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
		return this.arguments;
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

	public List<TernaryOperatorExpression> getTernaryOperatorExpressions() {
		return ternaryOperatorExpressions;
	}

	public List<LeafExpression> getVariables() {
		return variables;
	}

	public List<LambdaExpressionObject> getLambdas() {
		return lambdas;
	}

	public List<ComprehensionExpression> getComprehensions() {
		return comprehensions;
	}

	public CodeRange codeRange() {
		return locationInfo.codeRange();
	}
}
