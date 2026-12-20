package extension.ast.node.statement;

import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.visitor.LangASTVisitor;

/**
 * A block introduced by a keyword, i.e., the C# checked { ... }, unchecked { ... } and unsafe { ... }
 */
public class LangKeywordBlock extends LangStatement {
    private final String keyword;
    private final LangBlock body;

    public LangKeywordBlock(PositionInfo positionInfo, String keyword, LangBlock body) {
        super(NodeTypeEnum.KEYWORD_BLOCK, positionInfo);
        this.keyword = keyword;
        this.body = body;
        if (body != null) addChild(body);
    }

    public String getKeyword() {
        return keyword;
    }

    public LangBlock getBody() {
        return body;
    }

    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    @Override
    public String toString() {
        return "LangKeywordBlock{keyword=" + keyword + ", body=" + body + "}";
    }
}
