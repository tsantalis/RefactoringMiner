package extension.umladapter.processor;

import java.util.LinkedHashMap;

import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.expression.LangAssignment;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.VariableDeclaration;

public class UMLAdapterVariableProcessor {

    public static void processVariableDeclarations(LangSingleVariableDeclaration param, UMLParameter umlParam, UMLType typeObject, String sourceFolder, String filePath, VariableDeclarationContainer container, String fileContent){
        umlParam.setVariableDeclaration(processParameter(param, sourceFolder, filePath, container, fileContent));
    }

    public static VariableDeclaration processParameter(LangSingleVariableDeclaration param, String sourceFolder, String filePath, VariableDeclarationContainer container, String fileContent) {
        VariableDeclaration vd = new VariableDeclaration(
                param.getRootCompilationUnit(),
                sourceFolder,
                filePath,
                param,
                container,
                new LinkedHashMap<>(),
                fileContent
        );

        vd.setAttribute(param.isAttribute());
        vd.setParameter(param.isParameter());

        return vd;
    }

    /**
     * Process assignment-based attribute declarations (self.attr = value)
     */
    public static VariableDeclaration processAttributeAssignment(LangAssignment assignment, String sourceFolder,
                                                                 String filePath, String attributeName,
                                                                 VariableDeclarationContainer container, String fileContent) {

        VariableDeclaration variableDeclaration = new VariableDeclaration(
                assignment.getRootCompilationUnit(),
                sourceFolder,
                filePath,
                assignment,
                container,
                attributeName,
                new LinkedHashMap<>(),
                fileContent
        );

        // Mark as attribute (this should already be set by the constructor)
        variableDeclaration.setAttribute(true);

        return variableDeclaration;
    }

}
