package extension.ast.node.expression;

import java.util.ArrayList;
import java.util.List;

import extension.ast.node.LangASTNode;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.visitor.LangASTVisitor;

import extension.ast.node.declaration.LangSingleVariableDeclaration;

/**
 * A C# type test e is P, whose pattern can declare variables, i.e., o is string s, like a Java pattern instanceof
 */
public class LangIsExpression extends LangExpression {
    private final LangASTNode expression;
    private final LangASTNode pattern;
    //the type of a type or declaration pattern, i.e., string in o is string s
    private final String typeName;
    private final List<LangSingleVariableDeclaration> declarations = new ArrayList<>();

    public LangIsExpression(PositionInfo positionInfo, LangASTNode expression, LangASTNode pattern, String typeName) {
        super(NodeTypeEnum.IS_EXPRESSION, positionInfo);
        this.expression = expression;
        this.pattern = pattern;
        this.typeName = typeName;
        if (expression != null) addChild(expression);
        if (pattern != null) addChild(pattern);
    }

    public LangASTNode getExpression() {
        return expression;
    }

    public LangASTNode getPattern() {
        return pattern;
    }

    public String getTypeName() {
        return typeName;
    }

    public List<LangSingleVariableDeclaration> getDeclarations() {
        return declarations;
    }

    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    @Override
    public String toString() {
        return "LangIsExpression{expression=" + expression + ", pattern=" + pattern + "}";
    }
}
