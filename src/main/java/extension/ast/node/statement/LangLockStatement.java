package extension.ast.node.statement;

import java.util.ArrayList;
import java.util.List;

import extension.ast.node.LangASTNode;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.visitor.LangASTVisitor;

/**
 * A C# lock statement, i.e., lock (gate) { ... }, like a Java synchronized statement
 */
public class LangLockStatement extends LangStatement {
    private final LangASTNode expression;
    private final LangASTNode body;

    public LangLockStatement(PositionInfo positionInfo, LangASTNode expression, LangASTNode body) {
        super(NodeTypeEnum.LOCK_STATEMENT, positionInfo);
        this.expression = expression;
        this.body = body;
        if (expression != null) addChild(expression);
        if (body != null) addChild(body);
    }

    public LangASTNode getExpression() {
        return expression;
    }

    public LangASTNode getBody() {
        return body;
    }

    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    @Override
    public String toString() {
        return "LangLockStatement{expression=" + expression + ", body=" + body + "}";
    }
}
