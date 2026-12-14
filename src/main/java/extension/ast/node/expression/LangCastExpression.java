package extension.ast.node.expression;

import java.util.ArrayList;
import java.util.List;

import extension.ast.node.LangASTNode;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.visitor.LangASTVisitor;

/**
 * A C# cast (T)e, or a conversion e as T
 */
public class LangCastExpression extends LangExpression {
    private final String typeName;
    private final LangASTNode expression;
    //e as T gives null instead of throwing
    private final boolean as;

    public LangCastExpression(PositionInfo positionInfo, String typeName, LangASTNode expression, boolean as) {
        super(NodeTypeEnum.CAST_EXPRESSION, positionInfo);
        this.typeName = typeName;
        this.expression = expression;
        this.as = as;
        if (expression != null) addChild(expression);
    }

    public String getTypeName() {
        return typeName;
    }

    public LangASTNode getExpression() {
        return expression;
    }

    public boolean isAs() {
        return as;
    }

    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    @Override
    public String toString() {
        return "LangCastExpression{typeName=" + typeName + ", expression=" + expression + ", as=" + as + "}";
    }
}
