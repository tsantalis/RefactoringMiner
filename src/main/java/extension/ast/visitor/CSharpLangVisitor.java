package extension.ast.visitor;

import java.util.Map;
import java.util.Set;

import extension.ast.node.unit.LangCompilationUnit;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.VariableDeclaration;

/**
 * Collects the code elements of C# statements with the semantics of Java, which are those of {@link LangVisitor}:
 * C# differs only in that this and base are the this expressions.
 */
public class CSharpLangVisitor extends LangVisitor {

    public CSharpLangVisitor(LangCompilationUnit cu, String sourceFolder, String filePath, VariableDeclarationContainer container,
                             Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
        super(cu, sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
    }

    @Override
    protected boolean isThisReference(String identifier) {
        return identifier.equals("this") || identifier.equals("base");
    }
}
