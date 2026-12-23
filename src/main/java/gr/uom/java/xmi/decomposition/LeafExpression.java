package gr.uom.java.xmi.decomposition;

import static gr.uom.java.xmi.decomposition.Visitor.stringify;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.eclipse.cdt.core.dom.ast.IASTNode;
import org.eclipse.jdt.core.dom.ASTNode;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.jetbrains.kotlin.psi.KtElement;
import org.jetbrains.kotlin.psi.KtFile;
import org.jetbrains.kotlin.psi.KtObjectDeclaration;
import org.jetbrains.kotlin.psi.KtSuperTypeList;

import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAst;

import extension.ast.node.LangASTNode;
import extension.ast.node.unit.LangCompilationUnit;
import extension.ast.visitor.LangVisitor;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LocationInfo.CodeElementType;

public class LeafExpression extends AbstractCodeFragment {
	private String string;
	protected VariableDeclarationContainer container;

	public LeafExpression(LangCompilationUnit cu, String sourceFolder, String filePath, LangASTNode expression, CodeElementType codeElementType, VariableDeclarationContainer container) {
		super(new LocationInfo(cu, sourceFolder, filePath, expression, codeElementType));
		this.string = LangVisitor.stringify(expression);
		this.container = container;
	}

	public LeafExpression(CompilationUnit cu, String sourceFolder, String filePath, ASTNode expression, CodeElementType codeElementType, VariableDeclarationContainer container) {
		super(new LocationInfo(cu, sourceFolder, filePath, expression, codeElementType));
		this.string = stringify(expression);
		this.container = container;
	}

	public LeafExpression(KtFile cu, String sourceFolder, String filePath, KtElement expression, CodeElementType codeElementType, VariableDeclarationContainer container) {
		super(new LocationInfo(cu, sourceFolder, filePath, expression, codeElementType));
		this.string = KotlinFlattener.flatten(expression);
		if(expression.getParent() instanceof KtSuperTypeList parent && parent.getParent() instanceof KtObjectDeclaration anonymous) {
			this.string = KotlinFlattener.flatten(anonymous);
		}
		this.container = container;
	}

	public LeafExpression(String sourceFolder, String filePath, ISwc4jAst expression, CodeElementType codeElementType, VariableDeclarationContainer container, String fileContent) {
		super(new LocationInfo(sourceFolder, filePath, expression, codeElementType, fileContent));
		this.string = TypeScriptVisitor.text(fileContent, expression);
		this.container = container;
	}

	public LeafExpression(String sourceFolder, String filePath, IASTNode expression, CodeElementType codeElementType, VariableDeclarationContainer container, String fileContent) {
		super(new LocationInfo(sourceFolder, filePath, expression, codeElementType, fileContent));
		this.string = CppVisitor.singleLine(expression.getRawSignature());
		this.container = container;
	}

	public LeafExpression(String string, LocationInfo locationInfo) {
		super(locationInfo);
		this.string = string;
	}

	public LeafExpression(String string, LocationInfo locationInfo, VariableDeclarationContainer container) {
		super(locationInfo);
		this.string = string;
		this.container = container;
	}

	protected LeafExpression(LocationInfo locationInfo) {
		super(locationInfo);
	}

	public VariableDeclarationContainer getContainer() {
		return container;
	}

	@Override
	public CompositeStatementObject getParent() {
		return null;
	}

	@Override
	public String getString() {
		return string;
	}

	@Override
	public List<LeafExpression> getVariables() {
		return Collections.emptyList();
	}

	@Override
	public List<String> getTypes() {
		return Collections.emptyList();
	}

	@Override
	public List<VariableDeclaration> getVariableDeclarations() {
		return Collections.emptyList();
	}

	@Override
	public List<AbstractCall> getMethodInvocations() {
		return Collections.emptyList();
	}

	@Override
	public List<AnonymousClassDeclarationObject> getAnonymousClassDeclarations() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getTextBlocks() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getStringLiterals() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getCharLiterals() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getNumberLiterals() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getNullLiterals() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getBooleanLiterals() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getTypeLiterals() {
		return Collections.emptyList();
	}

	@Override
	public List<AbstractCall> getCreations() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getInfixExpressions() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getAssignments() {
		return Collections.emptyList();
	}

	@Override
	public List<String> getInfixOperators() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getArrayAccesses() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getPrefixExpressions() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getPostfixExpressions() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getThisExpressions() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getArguments() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getParenthesizedExpressions() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getCastExpressions() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getInstanceofExpressions() {
		return Collections.emptyList();
	}

	@Override
	public List<LeafExpression> getPatternInstanceofExpressions() {
		return Collections.emptyList();
	}

	@Override
	public List<CollectionLiteral> getCollectionLiterals() {
		return Collections.emptyList();
	}

	@Override
	public List<TernaryOperatorExpression> getTernaryOperatorExpressions() {
		return Collections.emptyList();
	}

	@Override
	public List<LambdaExpressionObject> getLambdas() {
		return Collections.emptyList();
	}

	@Override
	public List<ComprehensionExpression> getComprehensions() {
		return Collections.emptyList();
	}

	@Override
	public VariableDeclaration searchVariableDeclaration(String variableName) {
		return null;
	}

	@Override
	public VariableDeclaration getVariableDeclaration(String variableName) {
		return null;
	}

	@Override
	public int hashCode() {
		return Objects.hash(locationInfo, string);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		LeafExpression other = (LeafExpression) obj;
		return Objects.equals(locationInfo, other.locationInfo) && Objects.equals(string, other.string);
	}
}
