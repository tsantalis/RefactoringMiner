package extension.ast.builder.csharp.component;

import java.util.ArrayList;
import java.util.List;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import extension.ast.builder.csharp.CSharpASTBuilder;
import extension.ast.node.LangASTNode;
import extension.ast.node.LangASTNodeFactory;
import extension.ast.node.PositionUtils;
import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.expression.LangSimpleName;
import extension.ast.node.expression.LangTokenExpression;
import extension.ast.node.statement.LangBlock;
import extension.ast.node.statement.LangCaseStatement;
import extension.ast.node.statement.LangCatchClause;
import extension.ast.node.statement.LangDoStatement;
import extension.ast.node.statement.LangForStatement;
import extension.ast.node.statement.LangGotoStatement;
import extension.ast.node.statement.LangIfStatement;
import extension.ast.node.statement.LangKeywordBlock;
import extension.ast.node.statement.LangLabeledStatement;
import extension.ast.node.statement.LangLockStatement;
import extension.ast.node.statement.LangSwitchStatement;
import extension.ast.node.statement.LangThrowStatement;
import extension.ast.node.statement.LangTryStatement;
import extension.ast.node.statement.LangVariableDeclarationStatement;
import extension.ast.node.statement.LangWhileStatement;
import extension.ast.node.statement.LangWithStatement;
import extension.ast.node.statement.LangYieldStatement;
import extension.base.lang.csharp.CSharpParser;

/**
 * Builds the LangAST of C# statements, following the Java model: a foreach is an enhanced for, a lock is a synchronized statement,
 * a using statement is a with statement whose resources are its context items, and the labels and statements of a switch are its children in order;
 * a checked, unchecked or unsafe block is a keyword block.
 */
public class CSharpStatementASTBuilder {

    protected final CSharpASTBuilder mainBuilder;

    public CSharpStatementASTBuilder(CSharpASTBuilder mainBuilder) {
        this.mainBuilder = mainBuilder;
    }

    private LangASTNode expression(ParseTree tree) {
        return mainBuilder.expression(tree);
    }

    public LangBlock block(CSharpParser.BlockContext ctx) {
        List<LangASTNode> statements = new ArrayList<>();
        if (ctx.statement_list() != null) {
            for (CSharpParser.StatementContext statement : ctx.statement_list().statement()) {
                LangASTNode node = statement(statement);
                if (node != null) {
                    statements.add(node);
                }
            }
        }
        return LangASTNodeFactory.createBlock(ctx, statements);
    }

    public LangASTNode statement(CSharpParser.StatementContext ctx) {
        if (ctx.labeled_Statement() != null) {
            CSharpParser.Labeled_StatementContext labeled = ctx.labeled_Statement();
            return new LangLabeledStatement(PositionUtils.getPositionInfo(labeled), labeled.identifier().getText(), statement(labeled.statement()));
        }
        if (ctx.declarationStatement() != null) {
            CSharpParser.DeclarationStatementContext declaration = ctx.declarationStatement();
            if (declaration.local_variable_declaration() != null) {
                return variableDeclaration(declaration.local_variable_declaration(), declaration);
            }
            if (declaration.local_constant_declaration() != null) {
                return constantDeclaration(declaration.local_constant_declaration(), declaration);
            }
            return mainBuilder.localFunction(declaration.local_function_declaration());
        }
        return embedded(ctx.embedded_statement());
    }

    private LangASTNode embedded(CSharpParser.Embedded_statementContext ctx) {
        if (ctx.block() != null) {
            return block(ctx.block());
        }
        return simple(ctx.simple_embedded_statement());
    }

    private LangASTNode ifBody(CSharpParser.If_bodyContext ctx) {
        return ctx.block() != null ? block(ctx.block()) : simple(ctx.simple_embedded_statement());
    }

    private LangASTNode simple(CSharpParser.Simple_embedded_statementContext ctx) {
        if (ctx instanceof CSharpParser.TheEmptyStatementContext empty) {
            return LangASTNodeFactory.createPassStatement(empty);
        }
        if (ctx instanceof CSharpParser.ExpressionStatementContext statement) {
            return LangASTNodeFactory.createExpressionStatement(expression(statement.expression()), statement);
        }
        if (ctx instanceof CSharpParser.IfStatementContext ifStatement) {
            LangASTNode elseBody = ifStatement.if_body().size() > 1 ? ifBody(ifStatement.if_body(1)) : null;
            return new LangIfStatement(expression(ifStatement.expression()), ifBody(ifStatement.if_body(0)), elseBody, PositionUtils.getPositionInfo(ifStatement));
        }
        if (ctx instanceof CSharpParser.SwitchStatementContext switchStatement) {
            return switchStatement(switchStatement);
        }
        if (ctx instanceof CSharpParser.WhileStatementContext whileStatement) {
            return new LangWhileStatement(expression(whileStatement.expression()), embedded(whileStatement.embedded_statement()), null, PositionUtils.getPositionInfo(whileStatement));
        }
        if (ctx instanceof CSharpParser.DoStatementContext doStatement) {
            return new LangDoStatement(PositionUtils.getPositionInfo(doStatement), embedded(doStatement.embedded_statement()), expression(doStatement.expression()));
        }
        if (ctx instanceof CSharpParser.ForStatementContext forStatement) {
            return forStatement(forStatement);
        }
        if (ctx instanceof CSharpParser.ForeachStatementContext foreach) {
            CSharpParser.Foreach_variableContext variable = foreach.foreach_variable();
            LangSingleVariableDeclaration declaration = LangASTNodeFactory.createSingleVariableDeclaration(variable.identifier().getText(), null, variable.identifier(), PositionUtils.getPositionInfo(variable));
            declaration.setTypeName(CSharpExpressionASTBuilder.typeText(variable.local_variable_type()), PositionUtils.getPositionInfo(variable.local_variable_type()));
            List<LangSingleVariableDeclaration> declarations = new ArrayList<>();
            declarations.add(declaration);
            return foreach(foreach, declarations, foreach.expression(), foreach.embedded_statement());
        }
        if (ctx instanceof CSharpParser.ForeachDeconstructStatementContext foreach) {
            //foreach (var (key, value) in map)
            List<LangSingleVariableDeclaration> declarations = new ArrayList<>();
            CSharpParser.Foreach_deconstructionContext deconstruction = foreach.foreach_deconstruction();
            if (deconstruction.parenthesized_variable_designation() != null) {
                LangTokenExpression designations = new LangTokenExpression(PositionUtils.getPositionInfo(deconstruction), CSharpExpressionASTBuilder.tokenText(deconstruction));
                mainBuilder.addPattern(designations, deconstruction.parenthesized_variable_designation());
                declarations.addAll(designations.getDeclarations());
            }
            else {
                LangASTNode tuple = expression(deconstruction.expression());
                collectDeclarations(tuple, declarations);
            }
            return foreach(foreach, declarations, foreach.expression(), foreach.embedded_statement());
        }
        if (ctx instanceof CSharpParser.BreakStatementContext breakStatement) {
            return LangASTNodeFactory.createBreakStatement(breakStatement);
        }
        if (ctx instanceof CSharpParser.ContinueStatementContext continueStatement) {
            return LangASTNodeFactory.createContinueStatement(continueStatement);
        }
        if (ctx instanceof CSharpParser.GotoStatementContext gotoStatement) {
            String target = gotoStatement.identifier() != null ? gotoStatement.identifier().getText() : (gotoStatement.CASE() != null ? "case" : "default");
            LangASTNode caseExpression = gotoStatement.expression() != null ? expression(gotoStatement.expression()) : null;
            return new LangGotoStatement(PositionUtils.getPositionInfo(gotoStatement), target, caseExpression);
        }
        if (ctx instanceof CSharpParser.ReturnStatementContext returnStatement) {
            return LangASTNodeFactory.createReturnStatement(expression(returnStatement.expression()), returnStatement);
        }
        if (ctx instanceof CSharpParser.ThrowStatementContext throwStatement) {
            List<LangASTNode> expressions = new ArrayList<>();
            if (throwStatement.expression() != null) {
                expressions.add(expression(throwStatement.expression()));
            }
            return new LangThrowStatement(PositionUtils.getPositionInfo(throwStatement), expressions);
        }
        if (ctx instanceof CSharpParser.TryStatementContext tryStatement) {
            return tryStatement(tryStatement);
        }
        if (ctx instanceof CSharpParser.CheckedStatementContext checkedStatement) {
            return new LangKeywordBlock(PositionUtils.getPositionInfo(checkedStatement), "checked", block(checkedStatement.block()));
        }
        if (ctx instanceof CSharpParser.UncheckedStatementContext uncheckedStatement) {
            return new LangKeywordBlock(PositionUtils.getPositionInfo(uncheckedStatement), "unchecked", block(uncheckedStatement.block()));
        }
        if (ctx instanceof CSharpParser.UnsafeStatementContext unsafeStatement) {
            return new LangKeywordBlock(PositionUtils.getPositionInfo(unsafeStatement), "unsafe", block(unsafeStatement.block()));
        }
        if (ctx instanceof CSharpParser.LockStatementContext lockStatement) {
            return new LangLockStatement(PositionUtils.getPositionInfo(lockStatement), expression(lockStatement.expression()), embedded(lockStatement.embedded_statement()));
        }
        if (ctx instanceof CSharpParser.UsingStatementContext usingStatement) {
            //using (var stream = Open()) { ... } and using (lock.Enter()) { ... }
            CSharpParser.Resource_acquisitionContext resource = usingStatement.resource_acquisition();
            List<LangASTNode> resources = new ArrayList<>();
            if (resource.local_variable_declaration() != null) {
                resources.add(variableDeclaration(resource.local_variable_declaration(), resource));
            }
            else {
                resources.add(expression(resource.expression()));
            }
            return new LangWithStatement(PositionUtils.getPositionInfo(usingStatement), resources, embedded(usingStatement.embedded_statement()));
        }
        if (ctx instanceof CSharpParser.YieldStatementContext yieldStatement) {
            //yield return x; and yield break;, which has no expression
            LangYieldStatement yield = LangASTNodeFactory.createYieldStatement(yieldStatement, yieldStatement.expression() != null ? expression(yieldStatement.expression()) : null);
            //the yield statement does not hold its expression as a child, which places the expression outside the compilation unit
            yield.addChild(yield.getExpression());
            return yield;
        }
        if (ctx instanceof CSharpParser.FixedStatementContext fixedStatement) {
            //fixed (byte* p = bytes) { ... }, whose pointers are its resources
            List<LangASTNode> resources = new ArrayList<>();
            LangVariableDeclarationStatement declaration = new LangVariableDeclarationStatement(PositionUtils.getPositionInfo(fixedStatement.pointer_type(), fixedStatement.fixed_pointer_declarators()),
                    List.of("fixed"), CSharpExpressionASTBuilder.typeText(fixedStatement.pointer_type()));
            for (CSharpParser.Fixed_pointer_declaratorContext declarator : fixedStatement.fixed_pointer_declarators().fixed_pointer_declarator()) {
                LangSingleVariableDeclaration variable = LangASTNodeFactory.createSingleVariableDeclaration(declarator.identifier().getText(), expression(declarator.fixed_pointer_initializer()),
                        declarator.identifier(), PositionUtils.getPositionInfo(declarator));
                variable.setTypeName(declaration.getTypeName(), PositionUtils.getPositionInfo(fixedStatement.pointer_type()));
                declaration.addDeclarator(variable);
            }
            resources.add(declaration);
            return new LangWithStatement(PositionUtils.getPositionInfo(fixedStatement), resources, embedded(fixedStatement.embedded_statement()));
        }
        return null;
    }

    private LangForStatement foreach(ParserRuleContext ctx, List<LangSingleVariableDeclaration> declarations, CSharpParser.ExpressionContext collection,
                                     CSharpParser.Embedded_statementContext body) {
        LangForStatement foreach = new LangForStatement(declarations, expression(collection), new ArrayList<>(), embedded(body), null, PositionUtils.getPositionInfo(ctx));
        foreach.setEnhanced(true);
        return foreach;
    }

    private LangForStatement forStatement(CSharpParser.ForStatementContext ctx) {
        List<LangSingleVariableDeclaration> declarations = new ArrayList<>();
        CSharpParser.For_initializerContext initializer = ctx.for_initializer();
        if (initializer != null && initializer.local_variable_declaration() != null) {
            LangVariableDeclarationStatement declaration = variableDeclaration(initializer.local_variable_declaration(), initializer);
            declarations.addAll(declaration.getDeclarators());
        }
        List<LangASTNode> updates = new ArrayList<>();
        if (ctx.for_iterator() != null) {
            for (CSharpParser.ExpressionContext update : ctx.for_iterator().expression()) {
                updates.add(expression(update));
            }
        }
        LangForStatement forStatement = new LangForStatement(declarations, expression(ctx.expression()), updates, embedded(ctx.embedded_statement()), null, PositionUtils.getPositionInfo(ctx));
        forStatement.setEnhanced(false);
        if (initializer != null && initializer.local_variable_declaration() == null) {
            for (CSharpParser.ExpressionContext expression : initializer.expression()) {
                forStatement.addInitializerExpression(expression(expression));
            }
        }
        return forStatement;
    }

    //the labels and statements of the sections in order, i.e., case 1: case 2 when x > 0: f(); break; default: g(); break;
    private LangSwitchStatement switchStatement(CSharpParser.SwitchStatementContext ctx) {
        CSharpParser.Switch_governing_expressionContext governing = ctx.switch_governing_expression();
        LangASTNode expression;
        if (governing.expression() != null) {
            expression = expression(governing.expression());
        }
        else {
            List<LangASTNode> elements = new ArrayList<>();
            for (CSharpParser.Tuple_element_expressionContext element : governing.tuple_element_expression()) {
                elements.add(expression(element.expression()));
            }
            expression = LangASTNodeFactory.createTupleLiteral(governing, elements);
        }
        LangSwitchStatement switchStatement = new LangSwitchStatement(PositionUtils.getPositionInfo(ctx), expression, new ArrayList<>());
        for (CSharpParser.Switch_sectionContext section : ctx.switch_section()) {
            for (CSharpParser.Switch_labelContext label : section.switch_label()) {
                LangASTNode pattern = null;
                if (label.switch_pattern() != null) {
                    pattern = switchPattern(label.switch_pattern());
                }
                LangASTNode guard = label.case_guard() != null ? expression(label.case_guard().expression()) : null;
                LangCaseStatement caseStatement = new LangCaseStatement(PositionUtils.getPositionInfo(label), pattern, guard, null);
                switchStatement.addSectionStatement(caseStatement);
            }
            for (CSharpParser.StatementContext statement : section.statement_list().statement()) {
                LangASTNode node = statement(statement);
                if (node != null) {
                    switchStatement.addSectionStatement(node);
                }
            }
        }
        return switchStatement;
    }

    //a constant pattern is its expression, i.e., 1 in case 1:, and other patterns are token expressions with their declarations, i.e., case int n:
    private LangASTNode switchPattern(CSharpParser.Switch_patternContext pattern) {
        if (pattern.switch_pattern_and().size() == 1 && pattern.switch_pattern_and(0).switch_pattern_not().size() == 1) {
            CSharpParser.Switch_pattern_notContext not = pattern.switch_pattern_and(0).switch_pattern_not(0);
            if (not.null_coalescing_expression() != null) {
                return expression(not.null_coalescing_expression());
            }
        }
        LangTokenExpression node = new LangTokenExpression(PositionUtils.getPositionInfo(pattern), CSharpExpressionASTBuilder.tokenText(pattern));
        mainBuilder.addPattern(node, pattern);
        return node;
    }

    private LangASTNode tryStatement(CSharpParser.TryStatementContext ctx) {
        List<LangCatchClause> catchClauses = new ArrayList<>();
        if (ctx.catch_clauses() != null) {
            for (CSharpParser.Specific_catch_clauseContext specific : ctx.catch_clauses().specific_catch_clause()) {
                LangCatchClause catchClause = new LangCatchClause(PositionUtils.getPositionInfo(specific));
                catchClause.addExceptionType(new LangSimpleName(specific.class_type().getText(), PositionUtils.getPositionInfo(specific.class_type())));
                if (specific.identifier() != null) {
                    catchClause.setExceptionVariable(new LangSimpleName(specific.identifier().getText(), PositionUtils.getPositionInfo(specific.identifier())));
                }
                if (specific.exception_filter() != null) {
                    catchClause.setFilter(expression(specific.exception_filter().expression()));
                }
                catchClause.setBody(block(specific.block()));
                catchClauses.add(catchClause);
            }
            CSharpParser.General_catch_clauseContext general = ctx.catch_clauses().general_catch_clause();
            if (general != null) {
                LangCatchClause catchClause = new LangCatchClause(PositionUtils.getPositionInfo(general));
                if (general.exception_filter() != null) {
                    catchClause.setFilter(expression(general.exception_filter().expression()));
                }
                catchClause.setBody(block(general.block()));
                catchClauses.add(catchClause);
            }
        }
        LangBlock finallyBlock = ctx.finally_clause() != null ? block(ctx.finally_clause().block()) : null;
        return new LangTryStatement(PositionUtils.getPositionInfo(ctx), block(ctx.block()), catchClauses, null, finallyBlock);
    }

    /** Declarations **/

    //int a = 1, b; var x = f(); using var stream = Open(); ref readonly int r = ref a;
    public LangVariableDeclarationStatement variableDeclaration(CSharpParser.Local_variable_declarationContext ctx, ParserRuleContext statement) {
        if (ctx.FIXED() != null) {
            LangVariableDeclarationStatement declaration = new LangVariableDeclarationStatement(PositionUtils.getPositionInfo(statement), List.of("fixed"), CSharpExpressionASTBuilder.typeText(ctx.pointer_type()));
            for (CSharpParser.Fixed_pointer_declaratorContext declarator : ctx.fixed_pointer_declarators().fixed_pointer_declarator()) {
                LangSingleVariableDeclaration variable = LangASTNodeFactory.createSingleVariableDeclaration(declarator.identifier().getText(), expression(declarator.fixed_pointer_initializer()),
                        declarator.identifier(), PositionUtils.getPositionInfo(declarator));
                variable.setTypeName(declaration.getTypeName(), PositionUtils.getPositionInfo(ctx.pointer_type()));
                declaration.addDeclarator(variable);
            }
            return declaration;
        }
        List<String> keywords = new ArrayList<>();
        for (ParseTree child : ctx.children) {
            if (child instanceof TerminalNode terminal) {
                keywords.add(terminal.getText());
            }
            else {
                break;
            }
        }
        String typeName = CSharpExpressionASTBuilder.typeText(ctx.local_variable_type());
        LangVariableDeclarationStatement declaration = new LangVariableDeclarationStatement(PositionUtils.getPositionInfo(statement), keywords, typeName);
        for (CSharpParser.Local_variable_declaratorContext declarator : ctx.local_variable_declarator()) {
            LangASTNode initializer = declarator.local_variable_initializer() != null ? expression(declarator.local_variable_initializer()) : null;
            LangSingleVariableDeclaration variable = LangASTNodeFactory.createSingleVariableDeclaration(declarator.identifier().getText(), initializer, declarator.identifier(), PositionUtils.getPositionInfo(declarator));
            variable.setTypeName(typeName, PositionUtils.getPositionInfo(ctx.local_variable_type()));
            for (String keyword : keywords) {
                variable.addModifier(new LangSimpleName(keyword, PositionUtils.getPositionInfo(ctx.getStart())));
            }
            declaration.addDeclarator(variable);
        }
        return declaration;
    }

    //const int Limit = 10;
    private LangVariableDeclarationStatement constantDeclaration(CSharpParser.Local_constant_declarationContext ctx, ParserRuleContext statement) {
        String typeName = CSharpExpressionASTBuilder.typeText(ctx.type_());
        LangVariableDeclarationStatement declaration = new LangVariableDeclarationStatement(PositionUtils.getPositionInfo(statement), List.of("const"), typeName);
        for (CSharpParser.Constant_declaratorContext declarator : ctx.constant_declarators().constant_declarator()) {
            LangSingleVariableDeclaration variable = LangASTNodeFactory.createSingleVariableDeclaration(declarator.identifier().getText(), expression(declarator.expression()),
                    declarator.identifier(), PositionUtils.getPositionInfo(declarator));
            variable.setTypeName(typeName, PositionUtils.getPositionInfo(ctx.type_()));
            variable.addModifier(new LangSimpleName("const", PositionUtils.getPositionInfo(ctx.CONST().getSymbol())));
            variable.setFinal(true);
            declaration.addDeclarator(variable);
        }
        return declaration;
    }

    //the variables declared in a tuple, i.e., a and b in foreach ((var a, var b) in pairs)
    private static void collectDeclarations(LangASTNode node, List<LangSingleVariableDeclaration> declarations) {
        if (node instanceof LangSingleVariableDeclaration declaration) {
            declarations.add(declaration);
            return;
        }
        if (node instanceof LangTokenExpression tokens) {
            declarations.addAll(tokens.getDeclarations());
        }
        for (LangASTNode child : node.getChildren()) {
            if (!(node instanceof LangTokenExpression)) {
                collectDeclarations(child, declarations);
            }
        }
    }
}
