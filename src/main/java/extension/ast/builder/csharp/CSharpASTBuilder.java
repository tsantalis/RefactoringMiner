package extension.ast.builder.csharp;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.tree.TerminalNode;
import org.antlr.v4.runtime.tree.ParseTree;

import extension.ast.builder.LangASTBuilder;
import extension.ast.builder.csharp.component.CSharpDeclarationASTBuilder;
import extension.ast.builder.csharp.component.CSharpExpressionASTBuilder;
import extension.ast.builder.csharp.component.CSharpStatementASTBuilder;
import extension.ast.node.LangASTNode;
import extension.ast.node.declaration.LangMethodDeclaration;
import extension.ast.node.expression.LangTokenExpression;
import extension.ast.node.statement.LangBlock;
import extension.base.lang.csharp.CSharpParser;

/**
 * Builds the LangAST of a C# compilation unit from the ANTLR parse tree: the declarations top-down,
 * and the bodies and initializers through the statement and expression builders.
 */
public class CSharpASTBuilder implements LangASTBuilder<CSharpParser.Compilation_unitContext> {

    private final CSharpDeclarationASTBuilder declarationBuilder;
    private final CSharpExpressionASTBuilder expressionBuilder;
    private final CSharpStatementASTBuilder statementBuilder;

    public CSharpASTBuilder() {
        this.declarationBuilder = new CSharpDeclarationASTBuilder(this);
        this.expressionBuilder = new CSharpExpressionASTBuilder(this);
        this.statementBuilder = new CSharpStatementASTBuilder(this);
    }

    public LangASTNode build(CSharpParser.Compilation_unitContext ctx) {
        return declarationBuilder.buildCompilationUnit(ctx);
    }

    public LangASTNode expression(ParseTree tree) {
        return expressionBuilder.expression(tree);
    }

    public LangBlock block(CSharpParser.BlockContext ctx) {
        return statementBuilder.block(ctx);
    }

    public LangMethodDeclaration localFunction(CSharpParser.Local_function_declarationContext ctx) {
        return declarationBuilder.localFunction(ctx);
    }

    public void addPattern(LangTokenExpression owner, ParserRuleContext pattern) {
        expressionBuilder.addPattern(owner, pattern);
    }

    public void addDesignations(LangTokenExpression owner, CSharpParser.Parenthesized_variable_designationContext designations, TerminalNode var) {
        expressionBuilder.addDesignations(owner, designations, var);
    }
}
