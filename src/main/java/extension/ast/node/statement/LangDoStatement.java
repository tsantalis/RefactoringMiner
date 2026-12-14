package extension.ast.node.statement;

import java.util.ArrayList;
import java.util.List;

import extension.ast.node.LangASTNode;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.visitor.LangASTVisitor;

/**
 * A C# do statement, i.e., do { ... } while (condition);
 */
public class LangDoStatement extends LangStatement {
    private final LangASTNode body;
    private final LangASTNode condition;

    public LangDoStatement(PositionInfo positionInfo, LangASTNode body, LangASTNode condition) {
        super(NodeTypeEnum.DO_STATEMENT, positionInfo);
        this.body = body;
        this.condition = condition;
        if (body != null) addChild(body);
        if (condition != null) addChild(condition);
    }

    public LangASTNode getBody() {
        return body;
    }

    public LangASTNode getCondition() {
        return condition;
    }

    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    @Override
    public String toString() {
        return "LangDoStatement{body=" + body + ", condition=" + condition + "}";
    }
}
