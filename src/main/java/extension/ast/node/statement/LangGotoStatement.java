package extension.ast.node.statement;

import java.util.ArrayList;
import java.util.List;

import extension.ast.node.LangASTNode;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.visitor.LangASTVisitor;

/**
 * A C# goto statement, i.e., goto retry;, goto case 1; or goto default;
 */
public class LangGotoStatement extends LangStatement {
    //the label, or case with its expression, or default
    private final String target;
    private final LangASTNode caseExpression;

    public LangGotoStatement(PositionInfo positionInfo, String target, LangASTNode caseExpression) {
        super(NodeTypeEnum.GOTO_STATEMENT, positionInfo);
        this.target = target;
        this.caseExpression = caseExpression;
        if (caseExpression != null) addChild(caseExpression);
    }

    public String getTarget() {
        return target;
    }

    public LangASTNode getCaseExpression() {
        return caseExpression;
    }

    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    @Override
    public String toString() {
        return "LangGotoStatement{target=" + target + ", caseExpression=" + caseExpression + "}";
    }
}
