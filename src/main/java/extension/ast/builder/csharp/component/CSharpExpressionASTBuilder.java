package extension.ast.builder.csharp.component;

import java.util.ArrayList;
import java.util.List;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import extension.ast.builder.csharp.CSharpASTBuilder;
import extension.ast.node.LangASTNode;
import extension.ast.node.LangASTNodeFactory;
import extension.ast.node.PositionInfo;
import extension.ast.node.PositionUtils;
import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.expression.LangAssignment;
import extension.ast.node.expression.LangCastExpression;
import extension.ast.node.expression.LangFieldAccess;
import extension.ast.node.expression.LangIndexAccess;
import extension.ast.node.expression.LangIsExpression;
import extension.ast.node.expression.LangLambdaExpression;
import extension.ast.node.expression.LangMethodInvocation;
import extension.ast.node.expression.LangObjectCreation;
import extension.ast.node.expression.LangSimpleName;
import extension.ast.node.expression.LangTokenExpression;
import extension.ast.node.literal.LangListLiteral;
import extension.ast.node.literal.LangTupleLiteral;
import extension.base.lang.csharp.CSharpLexer;
import extension.base.lang.csharp.CSharpParser;

/**
 * Builds the LangAST of C# expressions. The flat postfix chains of the grammar, i.e., a.b(c)[d], become nested
 * field accesses, calls and index accesses, like the Java AST. The constructs without a node of their own,
 * i.e., LINQ queries, with and switch expressions, become token expressions with their inner expressions as children.
 */
public class CSharpExpressionASTBuilder {

    protected final CSharpASTBuilder mainBuilder;

    public CSharpExpressionASTBuilder(CSharpASTBuilder mainBuilder) {
        this.mainBuilder = mainBuilder;
    }

    /** Dispatch **/

    public LangASTNode expression(ParseTree tree) {
        if (tree == null) {
            return null;
        }
        if (tree instanceof CSharpParser.ExpressionContext ctx) return expression(ctx);
        if (tree instanceof CSharpParser.Non_assignment_expressionContext ctx) return nonAssignment(ctx);
        if (tree instanceof CSharpParser.Throwable_expressionContext ctx) return throwable(ctx);
        if (tree instanceof CSharpParser.Conditional_expressionContext ctx) return conditional(ctx);
        if (tree instanceof CSharpParser.Null_coalescing_expressionContext ctx) return nullCoalescing(ctx);
        if (tree instanceof CSharpParser.Shift_expressionContext ctx) return shift(ctx);
        if (tree instanceof CSharpParser.Unary_expressionContext ctx) return unary(ctx);
        if (tree instanceof CSharpParser.Primary_expressionContext ctx) return primary(ctx);
        if (tree instanceof CSharpParser.Variable_initializerContext ctx) return ctx.expression() != null ? expression(ctx.expression()) : initializer(ctx.array_initializer());
        if (tree instanceof CSharpParser.Local_variable_initializerContext ctx) return ctx.expression() != null ? expression(ctx.expression()) : initializer(ctx.array_initializer());
        if (tree instanceof CSharpParser.Array_initializerContext ctx) return initializer(ctx);
        if (tree instanceof CSharpParser.Lambda_expressionContext ctx) return lambda(ctx);
        if (tree instanceof CSharpParser.Query_expressionContext ctx) return query(ctx);
        if (tree instanceof ParserRuleContext ctx) return tokens(ctx);
        return null;
    }

    public LangASTNode expression(CSharpParser.ExpressionContext ctx) {
        if (ctx.lambda_expression() != null) {
            return lambda(ctx.lambda_expression());
        }
        if (ctx.query_expression() != null) {
            return query(ctx.query_expression());
        }
        LangASTNode left = conditional(ctx.conditional_expression());
        String operator;
        LangASTNode right;
        if (ctx.assignment_operator() != null) {
            operator = ctx.assignment_operator().getText();
            if (operator.equals("=")) {
                LangASTNode deconstruction = varDeconstruction(ctx.conditional_expression());
                if (deconstruction != null) {
                    left = deconstruction;
                }
            }
            right = ctx.expression() != null ? expression(ctx.expression()) : nonAssignment(ctx.non_assignment_expression());
        }
        else if (ctx.throwable_expression() != null) {
            operator = "??=";
            right = throwable(ctx.throwable_expression());
        }
        else {
            return left;
        }
        LangAssignment assignment = LangASTNodeFactory.createAssignment(operator, left, right, ctx);
        return assignment;
    }

    private LangASTNode nonAssignment(CSharpParser.Non_assignment_expressionContext ctx) {
        if (ctx.lambda_expression() != null) return lambda(ctx.lambda_expression());
        if (ctx.query_expression() != null) return query(ctx.query_expression());
        return conditional(ctx.conditional_expression());
    }

    public LangASTNode throwable(CSharpParser.Throwable_expressionContext ctx) {
        if (ctx.expression() != null) {
            return expression(ctx.expression());
        }
        if (ctx.throw_expression() != null) {
            //throw e as an expression, i.e., x ?? throw new ArgumentNullException(nameof(x))
            return tokens(ctx.throw_expression(), ctx.throw_expression().null_coalescing_expression());
        }
        //ref e, i.e., c ? ref a : ref b
        return tokens(ctx, ctx.non_assignment_expression());
    }

    private LangASTNode conditional(CSharpParser.Conditional_expressionContext ctx) {
        LangASTNode condition = nullCoalescing(ctx.null_coalescing_expression());
        if (ctx.throwable_expression().isEmpty()) {
            return condition;
        }
        return LangASTNodeFactory.createTernaryExpression(ctx, condition, throwable(ctx.throwable_expression(0)), throwable(ctx.throwable_expression(1)));
    }

    private LangASTNode nullCoalescing(CSharpParser.Null_coalescing_expressionContext ctx) {
        if (ctx.shift_expression() != null) {
            return shift(ctx.shift_expression());
        }
        if (ctx.THROW() != null) {
            return tokens(ctx, ctx.null_coalescing_expression(0));
        }
        LangASTNode left = nullCoalescing(ctx.null_coalescing_expression(0));
        if (ctx.IS() != null) {
            return isExpression(ctx, left, ctx.pattern());
        }
        if (ctx.AS() != null) {
            return new LangCastExpression(PositionUtils.getPositionInfo(ctx), typeText(ctx.as_type().type_()), left, true);
        }
        LangASTNode right = nullCoalescing(ctx.null_coalescing_expression(1));
        return LangASTNodeFactory.createInfixExpression(left, right, operatorBetween(ctx, ctx.null_coalescing_expression(0), ctx.null_coalescing_expression(1)), ctx);
    }

    private LangASTNode shift(CSharpParser.Shift_expressionContext ctx) {
        if (ctx.SWITCH() != null) {
            //x switch { pattern when guard => result, ... }
            LangTokenExpression switchExpression = new LangTokenExpression(PositionUtils.getPositionInfo(ctx), tokenText(ctx));
            switchExpression.addExpression(shift(ctx.shift_expression(0)));
            for (CSharpParser.Switch_expression_armContext arm : ctx.switch_expression_arm()) {
                addPattern(switchExpression, arm.switch_pattern());
                if (arm.switch_expression_arm_guard() != null) {
                    switchExpression.addExpression(nullCoalescing(arm.switch_expression_arm_guard().null_coalescing_expression()));
                }
                switchExpression.addExpression(throwable(arm.throwable_expression()));
            }
            return switchExpression;
        }
        if (ctx.WITH() != null) {
            //p with { X = 1 }
            LangTokenExpression with = new LangTokenExpression(PositionUtils.getPositionInfo(ctx), tokenText(ctx));
            with.addExpression(shift(ctx.shift_expression(0)));
            if (ctx.member_initializer_list() != null) {
                addMemberInitializers(with, ctx.member_initializer_list());
            }
            return with;
        }
        if (ctx.shift_expression().size() == 2) {
            return LangASTNodeFactory.createInfixExpression(shift(ctx.shift_expression(0)), shift(ctx.shift_expression(1)),
                    operatorBetween(ctx, ctx.shift_expression(0), ctx.shift_expression(1)), ctx);
        }
        if (ctx.OP_RANGE() != null) {
            //a..b, and the open ranges ..b, a.. and ..
            List<CSharpParser.Unary_expressionContext> operands = ctx.unary_expression();
            boolean leading = ctx.getChild(0) instanceof TerminalNode;
            if (operands.size() == 2) {
                return LangASTNodeFactory.createInfixExpression(unary(operands.get(0)), unary(operands.get(1)), "..", ctx);
            }
            LangTokenExpression range = new LangTokenExpression(PositionUtils.getPositionInfo(ctx), leading ? ".." + (operands.isEmpty() ? "" : tokenText(operands.get(0))) : tokenText(ctx));
            for (CSharpParser.Unary_expressionContext operand : operands) {
                range.addExpression(unary(operand));
            }
            return range;
        }
        return unary(ctx.unary_expression(0));
    }

    private LangASTNode unary(CSharpParser.Unary_expressionContext ctx) {
        if (ctx.cast_expression() != null) {
            CSharpParser.Cast_expressionContext cast = ctx.cast_expression();
            return new LangCastExpression(PositionUtils.getPositionInfo(cast), typeText(cast.type_()), unary(cast.unary_expression()), false);
        }
        if (ctx.primary_expression() != null) {
            return primary(ctx.primary_expression());
        }
        LangASTNode operand = unary(ctx.unary_expression());
        if (ctx.AWAIT() != null) {
            return LangASTNodeFactory.createAwaitExpression(ctx, operand);
        }
        String operator = ctx.getChild(0).getText();
        if (operator.equals("&") || operator.equals("*")) {
            //the address-of and dereference operators of unsafe code
            return tokens(ctx, ctx.unary_expression());
        }
        return LangASTNodeFactory.createPrefixExpression(operand, operator, ctx);
    }

    /** Primary expressions **/

    //the start of the chain, then its postfix parts from left to right, i.e., a, a.b, a.b(c), a.b(c)[d]
    private LangASTNode primary(CSharpParser.Primary_expressionContext ctx) {
        Token start = ctx.getStart();
        LangASTNode current = primaryStart(ctx.primary_expression_start());
        List<ParseTree> parts = new ArrayList<>();
        for (int i = 1; i < ctx.getChildCount(); i++) {
            parts.add(ctx.getChild(i));
        }
        for (int i = 0; i < parts.size(); i++) {
            ParseTree part = parts.get(i);
            Token stop = stopToken(part);
            if (part instanceof CSharpParser.Member_accessContext member) {
                LangSimpleName name = new LangSimpleName(member.identifier().getText(), PositionUtils.getPositionInfo(member.identifier()));
                boolean invoked = i + 1 < parts.size() && parts.get(i + 1) instanceof CSharpParser.Method_invocationContext;
                if (!invoked && member.type_argument_list() != null) {
                    //a generic type in a chain, i.e., List<int>.Empty
                    name = new LangSimpleName(member.identifier().getText() + typeText(member.type_argument_list()), PositionUtils.getPositionInfo(member.identifier().getStart(), member.getStop()));
                }
                LangFieldAccess access = new LangFieldAccess(current, name, PositionUtils.getPositionInfo(start, stop));
                access.setNullConditional(member.getChild(0).getText().equals("?"));
                current = access;
                if (invoked) {
                    CSharpParser.Method_invocationContext invocation = (CSharpParser.Method_invocationContext) parts.get(++i);
                    LangMethodInvocation call = invocation(current, invocation, start);
                    if (member.type_argument_list() != null) {
                        call.setTypeArguments(typeText(member.type_argument_list()));
                    }
                    current = call;
                }
            }
            else if (part instanceof CSharpParser.Method_invocationContext invocation) {
                current = invocation(current, invocation, start);
            }
            else if (part instanceof CSharpParser.Bracket_expressionContext bracket) {
                List<LangASTNode> indexes = new ArrayList<>();
                for (CSharpParser.Indexer_argumentContext argument : bracket.indexer_argument()) {
                    indexes.add(expression(argument.expression()));
                }
                LangASTNode index = indexes.size() == 1 ? indexes.get(0) : tuple(bracket, indexes);
                LangIndexAccess access = new LangIndexAccess(PositionUtils.getPositionInfo(start, stop), current, index);
                access.setNullConditional(bracket.getChild(0).getText().equals("?"));
                current = access;
            }
            else if (part instanceof TerminalNode terminal) {
                String text = terminal.getText();
                if (text.equals("++") || text.equals("--") || text.equals("!")) {
                    extension.ast.node.expression.LangPostfixExpression postfix = new extension.ast.node.expression.LangPostfixExpression(PositionUtils.getPositionInfo(start, stop));
                    postfix.setOperand(current);
                    postfix.setOperator(extension.ast.node.OperatorEnum.fromSymbol(text));
                    current = postfix;
                }
                else if (text.equals("->") && i + 1 < parts.size()) {
                    //p->x of unsafe code
                    ParseTree identifier = parts.get(++i);
                    LangSimpleName name = new LangSimpleName(identifier.getText(), PositionUtils.getPositionInfo((ParserRuleContext) identifier));
                    current = new LangFieldAccess(current, name, PositionUtils.getPositionInfo(start, stopToken(identifier)));
                }
            }
        }
        return current;
    }

    private LangMethodInvocation invocation(LangASTNode callee, CSharpParser.Method_invocationContext invocation, Token start) {
        LangMethodInvocation call = new LangMethodInvocation(PositionUtils.getPositionInfo(start, invocation.getStop()));
        call.setExpression(callee);
        call.setArguments(new ArrayList<>());
        if (callee instanceof LangSimpleName simpleName) {
            call.setName(simpleName.getIdentifier());
        }
        else if (callee instanceof LangFieldAccess fieldAccess) {
            call.setName(fieldAccess.getName().getIdentifier());
        }
        addArguments(call, invocation.argument_list());
        return call;
    }

    //the arguments with their names and passing modes, i.e., f(name: x, ref y, out var z)
    private void addArguments(LangMethodInvocation call, CSharpParser.Argument_listContext arguments) {
        if (arguments == null) {
            return;
        }
        for (CSharpParser.ArgumentContext argument : arguments.argument()) {
            StringBuilder prefix = new StringBuilder();
            if (argument.identifier() != null) {
                prefix.append(argument.identifier().getText()).append(": ");
            }
            if (argument.refout != null) {
                prefix.append(argument.refout.getText()).append(" ");
            }
            LangASTNode value;
            if (argument.variable_designation() != null) {
                //out var x declares x
                String type = argument.VAR() != null ? "var" : typeText(argument.type_());
                value = designation(argument.variable_designation(), type, argument);
            }
            else {
                value = expression(argument.expression());
            }
            call.getArgumentPrefixes().add(prefix.toString());
            call.addArgument(value);
        }
    }

    private LangASTNode primaryStart(CSharpParser.Primary_expression_startContext ctx) {
        if (ctx instanceof CSharpParser.LiteralExpressionContext literal) {
            return literal(literal.literal());
        }
        if (ctx instanceof CSharpParser.SimpleNameExpressionContext simpleName) {
            //a generic name keeps its type arguments, i.e., List<int> in List<int>.Empty
            return new LangSimpleName(tokenText(simpleName), PositionUtils.getPositionInfo(simpleName));
        }
        if (ctx instanceof CSharpParser.ParenthesisExpressionsContext parenthesized) {
            return LangASTNodeFactory.createParenthesizedExpression(parenthesized, expression(parenthesized.expression()));
        }
        if (ctx instanceof CSharpParser.MemberAccessExpressionContext || ctx instanceof CSharpParser.LiteralAccessExpressionContext) {
            //int in int.MaxValue, global::System in global::System.Math
            return new LangSimpleName(tokenText(ctx), PositionUtils.getPositionInfo(ctx));
        }
        if (ctx instanceof CSharpParser.ThisReferenceExpressionContext) {
            return new LangSimpleName("this", PositionUtils.getPositionInfo(ctx));
        }
        if (ctx instanceof CSharpParser.BaseAccessExpressionContext base) {
            LangSimpleName baseName = new LangSimpleName("base", PositionUtils.getPositionInfo(base.BASE().getSymbol()));
            if (base.identifier() != null) {
                LangSimpleName name = new LangSimpleName(base.identifier().getText(), PositionUtils.getPositionInfo(base.identifier()));
                return new LangFieldAccess(baseName, name, PositionUtils.getPositionInfo(base));
            }
            List<LangASTNode> indexes = new ArrayList<>();
            for (CSharpParser.ExpressionContext index : base.expression_list().expression()) {
                indexes.add(expression(index));
            }
            LangIndexAccess access = LangASTNodeFactory.createIndexAccess(base, baseName, indexes.size() == 1 ? indexes.get(0) : tuple(base, indexes));
            return access;
        }
        if (ctx instanceof CSharpParser.ObjectCreationExpressionContext creation) {
            return creation(creation);
        }
        if (ctx instanceof CSharpParser.TupleExpressionContext tuple) {
            List<LangASTNode> elements = new ArrayList<>();
            for (CSharpParser.Tuple_element_expressionContext element : tuple.tuple_element_expression()) {
                elements.add(tupleElement(element));
            }
            return tuple(tuple, elements);
        }
        if (ctx instanceof CSharpParser.CheckedExpressionContext checkedExpression) {
            return tokens(checkedExpression, checkedExpression.expression());
        }
        if (ctx instanceof CSharpParser.UncheckedExpressionContext uncheckedExpression) {
            return tokens(uncheckedExpression, uncheckedExpression.expression());
        }
        if (ctx instanceof CSharpParser.AnonymousMethodExpressionContext anonymousMethod) {
            //delegate (int x) { ... } is a lambda with a block body
            List<LangASTNode> parameters = new ArrayList<>();
            if (anonymousMethod.explicit_anonymous_function_parameter_list() != null) {
                for (CSharpParser.Explicit_anonymous_function_parameterContext parameter : anonymousMethod.explicit_anonymous_function_parameter_list().explicit_anonymous_function_parameter()) {
                    parameters.add(lambdaParameter(parameter.identifier(), parameter.type_(), parameter));
                }
            }
            return new LangLambdaExpression(PositionUtils.getPositionInfo(anonymousMethod), parameters, mainBuilder.block(anonymousMethod.block()));
        }
        if (ctx instanceof CSharpParser.CollectionExpressionContext collection) {
            //[a, ..b]
            List<LangASTNode> elements = new ArrayList<>();
            for (CSharpParser.Collection_elementContext element : collection.collection_element()) {
                if (element.OP_RANGE() != null) {
                    elements.add(LangASTNodeFactory.createPrefixExpression(expression(element.expression()), "..", element));
                }
                else if (element.expression() != null) {
                    elements.add(expression(element.expression()));
                }
                else {
                    elements.add(tokens(element));
                }
            }
            return new LangListLiteral(PositionUtils.getPositionInfo(collection), elements);
        }
        //typeof(T), default(T), default, sizeof(T), stackalloc T[n]
        LangTokenExpression expression = new LangTokenExpression(PositionUtils.getPositionInfo(ctx), tokenText(ctx));
        addInnerExpressions(expression, ctx);
        return expression;
    }

    //(a, b), (name: a, b), and the declarations of a deconstruction, i.e., (var a, int b)
    private LangASTNode tupleElement(CSharpParser.Tuple_element_expressionContext element) {
        if (element.variable_designation() != null) {
            String type = element.VAR() != null ? "var" : typeText(element.type_());
            return designation(element.variable_designation(), type, element);
        }
        LangASTNode value = expression(element.expression());
        if (element.identifier() != null) {
            return tokens(element, element.expression());
        }
        return value;
    }

    private LangASTNode tuple(ParserRuleContext ctx, List<LangASTNode> elements) {
        return LangASTNodeFactory.createTupleLiteral(ctx, elements);
    }

    private LangASTNode creation(CSharpParser.ObjectCreationExpressionContext ctx) {
        PositionInfo position = PositionUtils.getPositionInfo(ctx);
        if (ctx.type_() == null) {
            if (ctx.anonymous_object_initializer() != null) {
                //new { A = 1, b.C }
                LangObjectCreation creation = new LangObjectCreation(position, null, null, false, "");
                LangTokenExpression initializer = new LangTokenExpression(PositionUtils.getPositionInfo(ctx.anonymous_object_initializer()), tokenText(ctx.anonymous_object_initializer()));
                if (ctx.anonymous_object_initializer().member_declarator_list() != null) {
                    for (CSharpParser.Member_declaratorContext member : ctx.anonymous_object_initializer().member_declarator_list().member_declarator()) {
                        initializer.addExpression(member.expression() != null ? expression(member.expression()) : primary(member.primary_expression()));
                    }
                }
                creation.setInitializer(initializer);
                return creation;
            }
            if (!ctx.rank_specifier().isEmpty()) {
                //new[] { 1, 2 }
                LangObjectCreation creation = new LangObjectCreation(position, null, null, true, tokenText(ctx.rank_specifier(0)));
                creation.setInitializer(initializer(ctx.array_initializer()));
                return creation;
            }
            //target-typed new(args)
            LangObjectCreation creation = new LangObjectCreation(position, null, null, false, "");
            addCreationArguments(creation, ctx.object_creation_expression());
            return creation;
        }
        String typeName = typeText(ctx.type_());
        PositionInfo typePosition = PositionUtils.getPositionInfo(ctx.type_());
        if (ctx.object_creation_expression() != null) {
            LangObjectCreation creation = new LangObjectCreation(position, typeName, typePosition, false, "");
            addCreationArguments(creation, ctx.object_creation_expression());
            return creation;
        }
        if (ctx.object_or_collection_initializer() != null) {
            //new T { A = 1 }
            LangObjectCreation creation = new LangObjectCreation(position, typeName, typePosition, false, "");
            creation.setInitializer(objectOrCollectionInitializer(ctx.object_or_collection_initializer()));
            return creation;
        }
        //new T[n], new T[n][], new T[] { ... }
        StringBuilder ranks = new StringBuilder();
        for (CSharpParser.Rank_specifierContext rank : ctx.rank_specifier()) {
            ranks.append(tokenText(rank));
        }
        LangObjectCreation creation = new LangObjectCreation(position, typeName, typePosition, true, ranks.toString());
        if (ctx.expression_list() != null) {
            for (CSharpParser.ExpressionContext dimension : ctx.expression_list().expression()) {
                creation.addDimension(expression(dimension));
            }
        }
        if (ctx.array_initializer() != null) {
            creation.setInitializer(initializer(ctx.array_initializer()));
        }
        return creation;
    }

    private void addCreationArguments(LangObjectCreation creation, CSharpParser.Object_creation_expressionContext ctx) {
        //the arguments are built like the arguments of a call, with their names and passing modes
        LangMethodInvocation call = new LangMethodInvocation(PositionUtils.getPositionInfo(ctx));
        call.setArguments(new ArrayList<>());
        addArguments(call, ctx.argument_list());
        for (LangASTNode argument : new ArrayList<>(call.getArguments())) {
            creation.addArgument(argument);
        }
        creation.getArgumentPrefixes().addAll(call.getArgumentPrefixes());
        if (ctx.object_or_collection_initializer() != null) {
            creation.setInitializer(objectOrCollectionInitializer(ctx.object_or_collection_initializer()));
        }
    }

    //{ A = 1, [k] = v } or { 1, 2 } or { { k, v } }
    private LangASTNode objectOrCollectionInitializer(CSharpParser.Object_or_collection_initializerContext ctx) {
        LangTokenExpression initializer = new LangTokenExpression(PositionUtils.getPositionInfo(ctx), tokenText(ctx));
        if (ctx.object_initializer() != null) {
            if (ctx.object_initializer().member_initializer_list() != null) {
                addMemberInitializers(initializer, ctx.object_initializer().member_initializer_list());
            }
        }
        else {
            for (CSharpParser.Element_initializerContext element : ctx.collection_initializer().element_initializer()) {
                if (element.non_assignment_expression() != null) {
                    initializer.addExpression(nonAssignment(element.non_assignment_expression()));
                }
                else {
                    for (CSharpParser.ExpressionContext value : element.expression_list().expression()) {
                        initializer.addExpression(expression(value));
                    }
                }
            }
        }
        return initializer;
    }

    private void addMemberInitializers(LangTokenExpression initializer, CSharpParser.Member_initializer_listContext members) {
        for (CSharpParser.Member_initializerContext member : members.member_initializer()) {
            if (member.expression() != null) {
                initializer.addExpression(expression(member.expression()));
            }
            CSharpParser.Initializer_valueContext value = member.initializer_value();
            if (value.expression() != null) {
                initializer.addExpression(expression(value.expression()));
            }
            else {
                initializer.addExpression(objectOrCollectionInitializer(value.object_or_collection_initializer()));
            }
        }
    }

    //an array initializer, i.e., { 1, 2 } in int[] a = { 1, 2 };
    public LangASTNode initializer(CSharpParser.Array_initializerContext ctx) {
        if (ctx == null) {
            return null;
        }
        LangTokenExpression initializer = new LangTokenExpression(PositionUtils.getPositionInfo(ctx), tokenText(ctx));
        for (CSharpParser.Variable_initializerContext element : ctx.variable_initializer()) {
            initializer.addExpression(expression(element));
        }
        return initializer;
    }

    private LangASTNode literal(CSharpParser.LiteralContext ctx) {
        if (ctx.boolean_literal() != null) {
            return LangASTNodeFactory.createBooleanLiteral(ctx, ctx.boolean_literal().TRUE() != null);
        }
        if (ctx.NULL_() != null) {
            return LangASTNodeFactory.createNullLiteral(ctx);
        }
        if (ctx.string_literal() != null) {
            CSharpParser.String_literalContext string = ctx.string_literal();
            if (string.interpolated_string() != null) {
                //$"a {x,5:N2} b" keeps its text as written, and its holes are its children
                LangTokenExpression interpolated = new LangTokenExpression(PositionUtils.getPositionInfo(string), sourceText(string));
                for (CSharpParser.InterpolationContext hole : string.interpolated_string().interpolation()) {
                    for (CSharpParser.ExpressionContext expression : hole.expression()) {
                        interpolated.addExpression(expression(expression));
                    }
                }
                return interpolated;
            }
            return LangASTNodeFactory.createStringLiteralWithRawStringValue(ctx, ctx.getText());
        }
        if (ctx.CHARACTER_LITERAL() != null) {
            return LangASTNodeFactory.createStringLiteralWithRawStringValue(ctx, ctx.getText());
        }
        return LangASTNodeFactory.createNumberLiteral(ctx, ctx.getText());
    }

    /** Lambdas and queries **/

    public LangLambdaExpression lambda(CSharpParser.Lambda_expressionContext ctx) {
        CSharpParser.Anonymous_function_signatureContext signature = ctx.anonymous_function_signature();
        List<LangASTNode> parameters = new ArrayList<>();
        if (signature.identifier() != null) {
            parameters.add(lambdaParameter(signature.identifier(), null, signature.identifier()));
        }
        else if (signature.explicit_anonymous_function_parameter_list() != null) {
            for (CSharpParser.Explicit_anonymous_function_parameterContext parameter : signature.explicit_anonymous_function_parameter_list().explicit_anonymous_function_parameter()) {
                parameters.add(lambdaParameter(parameter.identifier(), parameter.type_(), parameter));
            }
        }
        else if (signature.implicit_anonymous_function_parameter_list() != null) {
            for (CSharpParser.Implicit_anonymous_function_parameterContext parameter : signature.implicit_anonymous_function_parameter_list().implicit_anonymous_function_parameter()) {
                parameters.add(lambdaParameter(parameter.identifier(), null, parameter));
            }
        }
        CSharpParser.Anonymous_function_bodyContext body = ctx.anonymous_function_body();
        LangASTNode bodyNode;
        if (body.block() != null) {
            bodyNode = mainBuilder.block(body.block());
        }
        else if (body.throwable_expression() != null) {
            bodyNode = throwable(body.throwable_expression());
        }
        else {
            bodyNode = tokens(body, body.non_assignment_expression());
        }
        return new LangLambdaExpression(PositionUtils.getPositionInfo(ctx), parameters, bodyNode);
    }

    private LangSingleVariableDeclaration lambdaParameter(CSharpParser.IdentifierContext name, CSharpParser.Type_Context type, ParserRuleContext parameter) {
        LangSingleVariableDeclaration declaration = LangASTNodeFactory.createSingleVariableDeclaration(name.getText(), null, name, PositionUtils.getPositionInfo(parameter));
        declaration.setParameter(true);
        if (type != null) {
            declaration.setTypeName(typeText(type), PositionUtils.getPositionInfo(type));
        }
        return declaration;
    }

    //from x in xs where p(x) select f(x): the range variables are declarations, and the clauses' expressions are children
    private LangASTNode query(CSharpParser.Query_expressionContext ctx) {
        LangTokenExpression query = new LangTokenExpression(PositionUtils.getPositionInfo(ctx), tokenText(ctx));
        addQueryParts(query, ctx);
        return query;
    }

    private void addQueryParts(LangTokenExpression query, ParserRuleContext ctx) {
        for (ParseTree child : ctx.children) {
            if (child instanceof CSharpParser.ExpressionContext expression) {
                query.addExpression(expression(expression));
            }
            else if (child instanceof CSharpParser.IdentifierContext identifier &&
                    (ctx instanceof CSharpParser.From_clauseContext || ctx instanceof CSharpParser.Let_clauseContext ||
                     ctx instanceof CSharpParser.Combined_join_clauseContext || ctx instanceof CSharpParser.Query_continuationContext)) {
                LangSingleVariableDeclaration variable = LangASTNodeFactory.createSingleVariableDeclaration(identifier.getText(), null, identifier, PositionUtils.getPositionInfo(identifier));
                query.addDeclaration(variable);
            }
            else if (child instanceof ParserRuleContext rule && !(child instanceof CSharpParser.Type_Context)) {
                addQueryParts(query, rule);
            }
        }
    }

    /** Patterns **/

    //o is string s, o is null, o is > 0 and < 10, o is Point { X: 0 } p
    private LangASTNode isExpression(CSharpParser.Null_coalescing_expressionContext ctx, LangASTNode left, CSharpParser.PatternContext pattern) {
        String typeName = patternType(pattern);
        LangTokenExpression patternNode = new LangTokenExpression(PositionUtils.getPositionInfo(pattern), tokenText(pattern));
        addPattern(patternNode, pattern);
        LangIsExpression isExpression = new LangIsExpression(PositionUtils.getPositionInfo(ctx), left, patternNode, typeName);
        isExpression.getDeclarations().addAll(patternNode.getDeclarations());
        return isExpression;
    }

    //the type of a type or declaration pattern, i.e., string in o is string s, which is a Java instanceof
    private static String patternType(CSharpParser.PatternContext pattern) {
        if (pattern.pattern_and().size() == 1 && pattern.pattern_and(0).pattern_not().size() == 1) {
            CSharpParser.Pattern_notContext not = pattern.pattern_and(0).pattern_not(0);
            if (not.primary_pattern() != null && not.primary_pattern().type_() != null) {
                return typeText(not.primary_pattern().type_());
            }
        }
        return null;
    }

    //the expressions and declared variables of a pattern, i.e., 0 in o is 0, and s in o is string s
    public void addPattern(LangTokenExpression owner, ParserRuleContext pattern) {
        addPattern(owner, pattern, "var");
    }

    //the type of a declared variable is the type of its pattern, i.e., string of string s, and var otherwise, i.e., var x and (var a, var b)
    private void addPattern(LangTokenExpression owner, ParserRuleContext pattern, String type) {
        if (pattern instanceof CSharpParser.Primary_patternContext primaryPattern && primaryPattern.type_() != null) {
            type = typeText(primaryPattern.type_());
        }
        for (ParseTree child : pattern.children) {
            if (child instanceof CSharpParser.Shift_expressionContext constant) {
                owner.addExpression(shift(constant));
            }
            else if (child instanceof CSharpParser.Null_coalescing_expressionContext constant) {
                owner.addExpression(nullCoalescing(constant));
            }
            else if (child instanceof CSharpParser.Simple_designationContext designation) {
                if (!designation.getText().equals("_")) {
                    LangSingleVariableDeclaration variable = LangASTNodeFactory.createSingleVariableDeclaration(designation.getText(), null, designation, PositionUtils.getPositionInfo(designation));
                    variable.setTypeName(type, PositionUtils.getPositionInfo(designation));
                    owner.addDeclaration(variable);
                }
            }
            else if (child instanceof ParserRuleContext rule && !(child instanceof CSharpParser.Type_Context)) {
                addPattern(owner, rule, rule instanceof CSharpParser.Primary_patternContext || rule instanceof CSharpParser.SubpatternContext ? "var" : type);
            }
        }
    }

    //var (a, b) = e, which the grammar parses as a call of var, declares a and b; _ is a discard
    private LangASTNode varDeconstruction(CSharpParser.Conditional_expressionContext left) {
        CSharpParser.Primary_expressionContext primary = onlyPrimary(left);
        if (primary == null || primary.getChildCount() != 2 || !primary.getChild(0).getText().equals("var") ||
                !(primary.getChild(1) instanceof CSharpParser.Method_invocationContext invocation)) {
            return null;
        }
        LangTokenExpression deconstruction = new LangTokenExpression(PositionUtils.getPositionInfo(left), tokenText(left));
        addDeconstructed(deconstruction, invocation);
        return deconstruction;
    }

    //the names in the parentheses of var (a, (b, c)), at any depth
    private static void addDeconstructed(LangTokenExpression owner, ParserRuleContext ctx) {
        for (ParseTree child : ctx.children == null ? List.<ParseTree>of() : ctx.children) {
            if (child instanceof CSharpParser.IdentifierContext identifier) {
                if (!identifier.getText().equals("_")) {
                    LangSingleVariableDeclaration variable = LangASTNodeFactory.createSingleVariableDeclaration(identifier.getText(), null, identifier, PositionUtils.getPositionInfo(identifier));
                    variable.setTypeName("var", PositionUtils.getPositionInfo(identifier));
                    owner.addDeclaration(variable);
                }
            }
            else if (child instanceof ParserRuleContext rule) {
                addDeconstructed(owner, rule);
            }
        }
    }

    //the primary expression that is the whole of the expression, without operators
    private static CSharpParser.Primary_expressionContext onlyPrimary(ParserRuleContext ctx) {
        ParserRuleContext current = ctx;
        while (current != null && !(current instanceof CSharpParser.Primary_expressionContext)) {
            if (current.getChildCount() != 1 || !(current.getChild(0) instanceof ParserRuleContext next)) {
                return null;
            }
            current = next;
        }
        return (CSharpParser.Primary_expressionContext) current;
    }

    //the variables declared by out var x or var (a, b)
    private LangASTNode designation(CSharpParser.Variable_designationContext designation, String type, ParserRuleContext context) {
        if (designation.simple_designation() != null) {
            CSharpParser.Simple_designationContext simple = designation.simple_designation();
            LangSingleVariableDeclaration variable = LangASTNodeFactory.createSingleVariableDeclaration(simple.getText(), null, simple, PositionUtils.getPositionInfo(context));
            variable.setTypeName(type, PositionUtils.getPositionInfo(context.getStart(), context.getStart()));
            return variable;
        }
        LangTokenExpression deconstruction = new LangTokenExpression(PositionUtils.getPositionInfo(context), tokenText(context));
        addPattern(deconstruction, designation);
        return deconstruction;
    }

    /** Tokens **/

    //a construct without a node of its own, printed as its tokens, whose inner expressions are its children
    private LangTokenExpression tokens(ParserRuleContext ctx, ParserRuleContext... innerExpressions) {
        LangTokenExpression expression = new LangTokenExpression(PositionUtils.getPositionInfo(ctx), tokenText(ctx));
        for (ParserRuleContext inner : innerExpressions) {
            expression.addExpression(expression(inner));
        }
        return expression;
    }

    private LangTokenExpression tokens(ParserRuleContext ctx) {
        LangTokenExpression expression = new LangTokenExpression(PositionUtils.getPositionInfo(ctx), tokenText(ctx));
        addInnerExpressions(expression, ctx);
        return expression;
    }

    private void addInnerExpressions(LangTokenExpression owner, ParserRuleContext ctx) {
        for (ParseTree child : ctx.children == null ? List.<ParseTree>of() : ctx.children) {
            if (child instanceof CSharpParser.ExpressionContext expression) {
                owner.addExpression(expression(expression));
            }
            else if (child instanceof ParserRuleContext rule && !(child instanceof CSharpParser.Type_Context)) {
                addInnerExpressions(owner, rule);
            }
        }
    }

    private static String operatorBetween(ParserRuleContext ctx, ParserRuleContext left, ParserRuleContext right) {
        StringBuilder operator = new StringBuilder();
        boolean between = false;
        for (ParseTree child : ctx.children) {
            if (child == left) {
                between = true;
            }
            else if (child == right) {
                break;
            }
            else if (between) {
                operator.append(child.getText());
            }
        }
        return operator.toString();
    }

    //a type as text without spaces, i.e., Dictionary<string,int>
    public static String typeText(ParserRuleContext type) {
        return type.getText();
    }

    //the text of the source, as written, i.e., of an interpolated string
    private static String sourceText(ParserRuleContext ctx) {
        return ctx.getStart().getInputStream().getText(new org.antlr.v4.runtime.misc.Interval(ctx.getStart().getStartIndex(), ctx.getStop().getStopIndex()));
    }

    private static Token stopToken(ParseTree tree) {
        return tree instanceof TerminalNode terminal ? terminal.getSymbol() : ((ParserRuleContext) tree).getStop();
    }

    //the tokens with a canonical spacing that does not depend on the formatting, decided by the rules the tokens belong to:
    //no space inside brackets, before a comma, semicolon or closing bracket, around a dot, inside a type argument list,
    //between the tokens of => and >>, after a prefix operator, before a postfix operator or a call's opening bracket, and before the colon of a name
    public static String tokenText(ParserRuleContext ctx) {
        List<TerminalNode> tokens = new ArrayList<>();
        collectTokens(ctx, tokens);
        StringBuilder text = new StringBuilder();
        TerminalNode previous = null;
        for (TerminalNode token : tokens) {
            if (previous != null && spaceBetween(previous, token)) {
                text.append(' ');
            }
            text.append(token.getText());
            previous = token;
        }
        return text.toString();
    }

    private static void collectTokens(ParseTree tree, List<TerminalNode> tokens) {
        if (tree instanceof TerminalNode terminal) {
            if (terminal.getSymbol().getType() != Token.EOF) {
                tokens.add(terminal);
            }
            return;
        }
        for (int i = 0; i < tree.getChildCount(); i++) {
            collectTokens(tree.getChild(i), tokens);
        }
    }

    private static boolean spaceBetween(TerminalNode previousNode, TerminalNode tokenNode) {
        String before = previousNode.getText();
        String after = tokenNode.getText();
        ParseTree beforeRule = previousNode.getParent();
        ParseTree afterRule = tokenNode.getParent();
        //the tokens of one operator, i.e., = > of => and > > of >>
        if (beforeRule == afterRule && (afterRule instanceof CSharpParser.Right_arrowContext || afterRule instanceof CSharpParser.Right_shiftContext ||
                afterRule instanceof CSharpParser.Right_shift_assignmentContext || afterRule instanceof CSharpParser.Unsigned_right_shiftContext ||
                afterRule instanceof CSharpParser.Unsigned_right_shift_assignmentContext)) {
            return false;
        }
        if (before.equals("(") || before.equals("[") || before.equals(".") || before.equals("::") || before.equals("..") && isPrefix(previousNode)) {
            return false;
        }
        if (after.equals(")") || after.equals("]") || after.equals(",") || after.equals(";") || after.equals(".") || after.equals("::")) {
            return false;
        }
        if (isTypeBracket(tokenNode) || before.equals("<") && isTypeBracket(previousNode)) {
            //List<int>, Dictionary<string, int>
            return false;
        }
        if (after.equals("?") && (afterRule instanceof CSharpParser.Type_Context || afterRule instanceof CSharpParser.Member_accessContext || afterRule instanceof CSharpParser.Bracket_expressionContext)) {
            //a nullable type or a null-conditional access, i.e., int? or a?.b, as opposed to a ternary a ? b : c
            return false;
        }
        if (before.equals("?") && (beforeRule instanceof CSharpParser.Member_accessContext || beforeRule instanceof CSharpParser.Bracket_expressionContext)) {
            return false;
        }
        if (isPrefix(previousNode) || isPostfix(tokenNode)) {
            //-x, !x, ++i, i++, x!
            return false;
        }
        if ((after.equals("(") || after.equals("[")) && (afterRule instanceof CSharpParser.Method_invocationContext || afterRule instanceof CSharpParser.Bracket_expressionContext ||
                afterRule instanceof CSharpParser.Rank_specifierContext || isKeywordCall(before))) {
            return false;
        }
        if (after.equals(":") && (afterRule instanceof CSharpParser.ArgumentContext || afterRule instanceof CSharpParser.Tuple_element_expressionContext ||
                afterRule instanceof CSharpParser.SubpatternContext || afterRule instanceof CSharpParser.Indexer_argumentContext || afterRule instanceof CSharpParser.InterpolationContext)) {
            return false;
        }
        return true;
    }

    //a prefix operator, the first token of a unary expression or of an open range, i.e., - of -x, .. of ..x
    private static boolean isPrefix(TerminalNode token) {
        ParseTree rule = token.getParent();
        return (rule instanceof CSharpParser.Unary_expressionContext || rule instanceof CSharpParser.Shift_expressionContext && token.getText().equals("..") ||
                rule instanceof CSharpParser.Collection_elementContext && token.getText().equals("..") || rule instanceof CSharpParser.List_pattern_elementContext)
                && rule.getChild(0) == token && rule.getChildCount() > 1;
    }

    //a postfix operator of a primary expression, i.e., ++ of i++ and ! of x!
    private static boolean isPostfix(TerminalNode token) {
        String text = token.getText();
        return token.getParent() instanceof CSharpParser.Primary_expressionContext && (text.equals("++") || text.equals("--") || text.equals("!") || text.equals("->"));
    }

    //the angle brackets of type arguments and type parameters
    private static boolean isTypeBracket(TerminalNode token) {
        ParseTree rule = token.getParent();
        String text = token.getText();
        return (text.equals("<") || text.equals(">")) && (rule instanceof CSharpParser.Type_argument_listContext || rule instanceof CSharpParser.Type_parameter_listContext ||
                rule instanceof CSharpParser.Variant_type_parameter_listContext || rule instanceof CSharpParser.Generic_dimension_specifierContext);
    }

    //the keywords followed by a parenthesized operand, i.e., typeof(T), nameof(x), default(T)
    private static boolean isKeywordCall(String text) {
        return text.equals("typeof") || text.equals("default") || text.equals("sizeof") || text.equals("checked") || text.equals("unchecked") || text.equals("new") || text.equals("stackalloc");
    }
}
