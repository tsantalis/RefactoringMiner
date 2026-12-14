package extension.ast.builder.csharp.component;

import extension.ast.builder.csharp.CSharpASTBuilder;
import extension.ast.node.LangASTNode;
import extension.ast.node.LangASTNodeFactory;
import extension.base.lang.csharp.CSharpParser;
import extension.base.lang.csharp.CSharpParserBaseVisitor;

/**
 * Basic C# expression-related AST building.
 */
public class CSharpExpressionASTBuilder extends CSharpParserBaseVisitor<LangASTNode> {

    protected final CSharpASTBuilder mainBuilder;

    public CSharpExpressionASTBuilder(CSharpASTBuilder mainBuilder) {
        this.mainBuilder = mainBuilder;
    }

    @Override
    public LangASTNode visitSimpleNameExpression(CSharpParser.SimpleNameExpressionContext ctx) {
        String name = ctx.identifier() != null ? ctx.identifier().getText() : ctx.getText();
        return LangASTNodeFactory.createSimpleName(name, ctx);
    }

    @Override
    public LangASTNode visitLiteralExpression(CSharpParser.LiteralExpressionContext ctx) {
        String text = ctx.literal().getText();
        if ("null".equals(text)) {
            return LangASTNodeFactory.createNullLiteral(ctx);
        }
        if ("true".equals(text) || "false".equals(text)) {
            return LangASTNodeFactory.createBooleanLiteral(ctx, text.equalsIgnoreCase("true"));
        }
        if (text.startsWith("\"") || text.startsWith("@\"")) {
            return LangASTNodeFactory.createStringLiteral(ctx, text);
        }
        return LangASTNodeFactory.createNumberLiteral(ctx, text);
    }

    //an assignment is a conditional expression followed by an assignment operator, i.e., x = y, x += y, x ??= y, x = ref y
    @Override
    public LangASTNode visitExpression(CSharpParser.ExpressionContext ctx) {
        if (ctx.assignment_operator() == null && ctx.OP_COALESCING_ASSIGNMENT() == null) {
            return mainBuilder.visitChildren(ctx);
        }
        LangASTNode left = mainBuilder.visit(ctx.conditional_expression());
        String op = ctx.assignment_operator() != null ? ctx.assignment_operator().getText() : ctx.OP_COALESCING_ASSIGNMENT().getText();
        LangASTNode right = null;
        if (ctx.expression() != null) {
            right = mainBuilder.visit(ctx.expression());
        } else if (ctx.non_assignment_expression() != null) {
            right = mainBuilder.visit(ctx.non_assignment_expression());
        } else if (ctx.throwable_expression() != null) {
            right = mainBuilder.visit(ctx.throwable_expression());
        }
        return LangASTNodeFactory.createAssignment(op, left, right, ctx);
    }

    //the arithmetic operators of the left-recursive shift_expression rule, i.e., a + b * c
    @Override
    public LangASTNode visitShift_expression(CSharpParser.Shift_expressionContext ctx) {
        boolean arithmetic = ctx.PLUS() != null || ctx.MINUS() != null || ctx.STAR() != null || ctx.DIV() != null || ctx.PERCENT() != null;
        if (!arithmetic || ctx.shift_expression().size() != 2) {
            return mainBuilder.visitChildren(ctx);
        }
        LangASTNode left = mainBuilder.visit(ctx.shift_expression(0));
        LangASTNode right = mainBuilder.visit(ctx.shift_expression(1));
        String operatorSymbol = ctx.getChild(1).getText();
        return LangASTNodeFactory.createInfixExpression(left, right, operatorSymbol, ctx);
    }

    @Override
    public LangASTNode visitMember_access(CSharpParser.Member_accessContext ctx) {
        String name = ctx.identifier() != null ? ctx.identifier().getText() : ctx.getText();
        return LangASTNodeFactory.createSimpleName(name, ctx);
    }

    @Override
    public LangASTNode visitMethod_invocation(CSharpParser.Method_invocationContext ctx) {
        var call = LangASTNodeFactory.createMethodInvocation(ctx);
        CSharpParser.Argument_listContext al = ctx.argument_list();
        if (al != null) {
            for (CSharpParser.ArgumentContext a : al.argument()) {
                LangASTNode argExpr = a.expression() != null ? mainBuilder.visit(a.expression()) : null;
                if (argExpr != null) {
                    call.addChild(argExpr);
                }
            }
        }
        return call;
    }
}
