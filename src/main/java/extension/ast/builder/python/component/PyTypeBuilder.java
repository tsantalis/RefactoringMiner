package extension.ast.builder.python.component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.ParserRuleContext;

import extension.ast.node.LangType;
import extension.ast.node.PositionInfo;
import extension.ast.node.PositionUtils;
import extension.base.Utf16CharStream;
import extension.base.lang.python.PythonLexer;
import extension.base.lang.python.PythonParser;

/**
 * Builds the types of the annotations, base classes and type aliases, which are expressions in the Python grammar
 */
public class PyTypeBuilder {

    /**
     * @return the type of an expression, i.e., dict with the type arguments str and int for dict[str, int].
     * An expression without the structure of a type is a name, i.e., Depends(get_settings)
     */
    public static LangType type(ParserRuleContext expression) {
        ParserRuleContext ctx = expression;
        while (ctx.getChildCount() == 1 && ctx.getChild(0) instanceof ParserRuleContext child) {
            ctx = child;
        }
        PositionInfo position = PositionUtils.getPositionInfo(ctx);
        if (ctx instanceof PythonParser.Bitwise_orContext union) {
            List<LangType> types = new ArrayList<>();
            for (PythonParser.Bitwise_xorContext operand : union.bitwise_xor()) {
                LangType type = type(operand);
                //a parenthesized union is part of the outer one, i.e., (A | B) | C is A | B | C
                if (type.kind() == LangType.Kind.UNION) {
                    types.addAll(type.components());
                } else {
                    types.add(type);
                }
            }
            return new LangType(LangType.Kind.UNION, null, types, position);
        }
        if (ctx instanceof PythonParser.GroupContext group && group.named_expression() != null) {
            return type(group.named_expression()).withPosition(position);
        }
        if (ctx instanceof PythonParser.ListContext list) {
            List<LangType> types = new ArrayList<>();
            if (list.star_named_expressions_sequence() != null) {
                for (PythonParser.Star_named_expression_sequenceContext element : list.star_named_expressions_sequence().star_named_expression_sequence()) {
                    types.add(type(element.star_named_expression()));
                }
            }
            return new LangType(LangType.Kind.LIST, null, types, position);
        }
        if (ctx instanceof PythonParser.PrimaryContext primary && primary.slices() != null && isQualifiedName(primary.primary())) {
            List<LangType> typeArguments = new ArrayList<>();
            for (int i = 0; i < primary.slices().getChildCount(); i++) {
                if (primary.slices().getChild(i) instanceof ParserRuleContext typeArgument) {
                    typeArguments.add(type(typeArgument));
                }
            }
            return new LangType(LangType.Kind.NAMED, primary.primary().getText(), typeArguments, position);
        }
        ParserRuleContext unpacked = ctx instanceof PythonParser.Starred_expressionContext starred ? starred.expression() :
                ctx instanceof PythonParser.Star_expressionContext star ? star.bitwise_or() :
                ctx instanceof PythonParser.Star_named_expressionContext starNamed ? starNamed.bitwise_or() : null;
        if (unpacked != null) {
            return new LangType(LangType.Kind.QUALIFIER, "*", List.of(type(unpacked)), position);
        }
        return new LangType(LangType.Kind.NAMED, ctx.getText(), List.of(), position);
    }

    //i.e., List or typing.List
    private static boolean isQualifiedName(PythonParser.PrimaryContext primary) {
        while (primary.primary() != null) {
            if (primary.DOT() == null) {
                return false;
            }
            primary = primary.primary();
        }
        return primary.atom() != null && primary.atom().name() != null;
    }

    /**
     * @return the type of the value of a type alias, which may be a string, as a forward reference, also written as adjacent strings,
     * i.e., ContextT: TypeAlias = "ctx.TypeContext[AbstractMarshaller]" and ValueT: TypeAlias = ("int | " "list[ValueT]")
     */
    public static LangType aliasedType(ParserRuleContext value) {
        String contents = stringContents(value.getText());
        LangType forwardReference = contents != null ? forwardReference(contents) : null;
        return forwardReference != null ? forwardReference : type(value);
    }

    /**
     * @return the type in a call of the PEP 695 runtime constructor of a type alias, i.e., list[float] in TypeAliasType("Vector", list[float])
     */
    public static LangType typeAliasTypeArgument(ParserRuleContext call) {
        while (call.getChildCount() == 1 && call.getChild(0) instanceof ParserRuleContext child) {
            call = child;
        }
        PythonParser.ArgsContext args = ((PythonParser.PrimaryContext) call).arguments().args();
        if (args.expression().size() > 1) {
            return aliasedType(args.expression(1));
        }
        //i.e., TypeAliasType("Vector", value=list[float])
        return args.kwargs() != null && !args.kwargs().kwarg_or_starred().isEmpty() && args.kwargs().kwarg_or_starred(0).expression() != null ?
                aliasedType(args.kwargs().kwarg_or_starred(0).expression()) : null;
    }

    private static final Pattern STRING_LITERAL = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"|'((?:\\\\.|[^'\\\\])*)'");

    //the contents of a value made only of adjacent string literals, possibly parenthesized, or null, i.e., int | list[int] for ("int | " "list[int]")
    private static String stringContents(String value) {
        String strings = value.strip();
        while (strings.startsWith("(") && strings.endsWith(")")) {
            strings = strings.substring(1, strings.length() - 1).strip();
        }
        Matcher matcher = STRING_LITERAL.matcher(strings);
        StringBuilder contents = new StringBuilder();
        int end = 0;
        while (matcher.find()) {
            if (!strings.substring(end, matcher.start()).isBlank()) {
                return null;
            }
            contents.append(matcher.group(1) != null ? matcher.group(1) : matcher.group(2));
            end = matcher.end();
        }
        return end > 0 && strings.substring(end).isBlank() ? contents.toString() : null;
    }

    //the type written in the contents of a string, i.e., list[int] in "list[int]", or null if they are not an expression
    private static LangType forwardReference(String contents) {
        //the parentheses allow line breaks inside the type
        PythonLexer lexer = new PythonLexer(new Utf16CharStream("(" + contents + ")"));
        lexer.removeErrorListeners();
        PythonParser parser = new PythonParser(new CommonTokenStream(lexer));
        parser.removeErrorListeners();
        PythonParser.ExpressionContext expression = parser.expression();
        if (parser.getNumberOfSyntaxErrors() > 0 || PositionUtils.getPositionInfo(expression).getEndChar() != contents.length() + 1) {
            return null;
        }
        return withoutPositions(type(expression));
    }

    private static LangType withoutPositions(LangType type) {
        return new LangType(type.kind(), type.name(), type.components().stream().map(PyTypeBuilder::withoutPositions).toList(), null);
    }
}
