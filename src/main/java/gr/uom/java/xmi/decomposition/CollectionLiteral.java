package gr.uom.java.xmi.decomposition;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstArrayLit;

import org.eclipse.cdt.core.dom.ast.IASTInitializerList;

import extension.ast.node.LangASTNode;
import extension.ast.node.unit.LangCompilationUnit;
import extension.ast.visitor.LangVisitor;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.VariableDeclarationContainer;

/**
 * A literal listing its elements, i.e., ['a', 'b'] in TypeScript, Python and C#, (x, y) and {x, y} in Python, and {x, y} in C++.
 */
public class CollectionLiteral extends LeafExpression {
	private final List<String> elements;

	public CollectionLiteral(LangCompilationUnit cu, String sourceFolder, String filePath, LangASTNode literal, List<LangASTNode> elements, CodeElementType codeElementType, VariableDeclarationContainer container) {
		super(cu, sourceFolder, filePath, literal, codeElementType, container);
		this.elements = elements.stream().map(LangVisitor::stringify).toList();
	}

	public CollectionLiteral(String sourceFolder, String filePath, Swc4jAstArrayLit literal, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, literal, CodeElementType.LIST_LITERAL, container, fileContent);
		this.elements = literal.getElems().stream().flatMap(Optional::stream).map(element -> TypeScriptVisitor.text(fileContent, element)).toList();
	}

	public CollectionLiteral(String sourceFolder, String filePath, IASTInitializerList literal, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, literal, CodeElementType.LIST_LITERAL, container, fileContent);
		this.elements = Arrays.stream(literal.getClauses()).map(element -> CppVisitor.singleLine(element.getRawSignature())).toList();
	}

	public CollectionLiteral(String string, LocationInfo locationInfo, VariableDeclarationContainer container, List<String> elements) {
		super(string, locationInfo, container);
		this.elements = elements;
	}

	public List<String> getElements() {
		return elements;
	}

	//elements are only added or only removed, i.e., ['a', 'b'] -> ['a', 'b', 'c']
	public boolean containsOrIsContainedIn(CollectionLiteral other) {
		return !elements.isEmpty() && !other.elements.isEmpty() && (elements.containsAll(other.elements) || other.elements.containsAll(elements));
	}
}
