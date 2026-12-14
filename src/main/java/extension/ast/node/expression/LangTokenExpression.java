package extension.ast.node.expression;

import java.util.ArrayList;
import java.util.List;

import extension.ast.node.LangASTNode;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.visitor.LangASTVisitor;

import extension.ast.node.declaration.LangSingleVariableDeclaration;

/**
 * A C# expression or pattern without a node of its own, i.e., a LINQ query, a with expression or a switch expression.
 * It is printed as its tokens with canonical spacing, so that its text does not depend on the formatting,
 * and its children are the expressions and declarations inside it, so that the visitor finds their names and calls.
 */
public class LangTokenExpression extends LangExpression {
    private final String text;
    private final List<LangSingleVariableDeclaration> declarations = new ArrayList<>();

    public LangTokenExpression(PositionInfo positionInfo, String text) {
        super(NodeTypeEnum.TOKEN_EXPRESSION, positionInfo);
        this.text = text;
    }

    public void addExpression(LangASTNode expression) {
        if (expression != null) addChild(expression);
    }

    //the variables declared inside, i.e., x in from x in xs or n in a pattern int n of a switch expression arm
    public void addDeclaration(LangSingleVariableDeclaration declaration) {
        declarations.add(declaration);
        addChild(declaration);
    }

    public String getText() {
        return text;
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
        return "LangTokenExpression{text=" + text + "}";
    }
}
