package extension.ast.node.declaration;

import java.util.ArrayList;
import java.util.List;

import extension.ast.node.expression.LangSimpleName;

import extension.ast.node.LangASTNode;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;

public abstract class LangDeclaration extends LangASTNode {
    //the modifier keywords with their positions, i.e., public static readonly (C#); Python declarations have none
    private final List<LangSimpleName> modifiers = new ArrayList<>();
    public LangDeclaration(NodeTypeEnum nodeType) {
        super(nodeType);
    }

    public LangDeclaration(NodeTypeEnum nodeType, PositionInfo positionInfo) {
        super(nodeType, positionInfo);
    }

    public LangDeclaration(NodeTypeEnum nodeType, int startLine, int startChar, int endLine, int endChar, int startColumn, int endColumn) {
        super(nodeType, startLine, startChar, endLine, endChar, startColumn, endColumn);
    }
    public List<LangSimpleName> getModifiers() {
        return modifiers;
    }

    public void addModifier(LangSimpleName modifier) {
        modifiers.add(modifier);
    }

    public boolean hasModifier(String keyword) {
        for (LangSimpleName modifier : modifiers) {
            if (modifier.getIdentifier().equals(keyword)) {
                return true;
            }
        }
        return false;
    }
}
