package extension.ast.node.statement;

import java.util.ArrayList;
import java.util.List;

import extension.ast.node.LangASTNode;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.visitor.LangASTVisitor;

/**
 * A C# labeled statement, i.e., retry: x++;
 */
public class LangLabeledStatement extends LangStatement {
    private final String label;
    private final LangASTNode statement;

    public LangLabeledStatement(PositionInfo positionInfo, String label, LangASTNode statement) {
        super(NodeTypeEnum.LABELED_STATEMENT, positionInfo);
        this.label = label;
        this.statement = statement;
        if (statement != null) addChild(statement);
    }

    public String getLabel() {
        return label;
    }

    public LangASTNode getStatement() {
        return statement;
    }

    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    @Override
    public String toString() {
        return "LangLabeledStatement{label=" + label + ", statement=" + statement + "}";
    }
}
