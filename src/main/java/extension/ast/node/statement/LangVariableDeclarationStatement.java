package extension.ast.node.statement;

import java.util.ArrayList;
import java.util.List;

import extension.ast.node.LangASTNode;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.visitor.LangASTVisitor;

import extension.ast.node.declaration.LangSingleVariableDeclaration;

/**
 * A C# local variable or constant declaration with its declarators, i.e., var (a, b) = (1, 2);, int x = 1, y; or using var stream = Open();
 */
public class LangVariableDeclarationStatement extends LangStatement {
    private final List<String> keywords = new ArrayList<>();
    private final String typeName;
    private final List<LangSingleVariableDeclaration> declarators = new ArrayList<>();

    public LangVariableDeclarationStatement(PositionInfo positionInfo, List<String> keywords, String typeName) {
        super(NodeTypeEnum.VARIABLE_DECLARATION_STATEMENT, positionInfo);
        this.keywords.addAll(keywords);
        this.typeName = typeName;
    }

    public void addDeclarator(LangSingleVariableDeclaration declarator) {
        declarators.add(declarator);
        addChild(declarator);
    }

    //the keywords before the type, i.e., const, using, await using, ref readonly, scoped
    public List<String> getKeywords() {
        return keywords;
    }

    public String getTypeName() {
        return typeName;
    }

    public List<LangSingleVariableDeclaration> getDeclarators() {
        return declarators;
    }

    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    @Override
    public String toString() {
        return "LangVariableDeclarationStatement{keywords=" + keywords + ", typeName=" + typeName + ", declarators=" + declarators + "}";
    }
}
