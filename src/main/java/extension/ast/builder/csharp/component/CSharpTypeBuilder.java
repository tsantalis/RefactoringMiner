package extension.ast.builder.csharp.component;

import extension.ast.node.LangType;
import extension.ast.node.PositionInfo;
import extension.ast.node.PositionUtils;
import extension.base.lang.csharp.CSharpLexer;
import extension.base.lang.csharp.CSharpParser;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Makes the types of the C# declarations from the nodes of the parser
 */
public class CSharpTypeBuilder {

    private CSharpTypeBuilder() {
    }

    /**
     * @param ctx a type, i.e., a type_, return_type, local_variable_type, pointer_type, class_type or namespace_or_type_name
     */
    public static LangType type(ParserRuleContext ctx) {
        if (ctx instanceof CSharpParser.Namespace_or_type_nameContext name) {
            return name(name);
        }
        if (ctx instanceof CSharpParser.Tuple_typeContext tuple) {
            List<LangType> elements = new ArrayList<>();
            for (CSharpParser.Tuple_elementContext element : tuple.tuple_element()) {
                LangType type = type(element.type_());
                elements.add(element.identifier() == null ? type : new LangType(LangType.Kind.NAMED_ELEMENT, element.identifier().getText(), List.of(type), PositionUtils.getPositionInfo(element)));
            }
            return new LangType(LangType.Kind.LIST, null, elements, PositionUtils.getPositionInfo(tuple));
        }
        if (ctx instanceof CSharpParser.Function_pointer_typeContext functionPointer) {
            return functionPointer(functionPointer);
        }
        LangType type = null;
        for (int i = 0; i < ctx.getChildCount(); i++) {
            ParseTree child = ctx.getChild(i);
            if (type == null) {
                //void, var, object, string and the names of the simple types are tokens
                type = child instanceof ParserRuleContext rule ? type(rule) : named(child.getText(), List.of(), ctx.start, ctx.start);
            }
            else if (child instanceof CSharpParser.Rank_specifierContext rank) {
                type = array(type, rank, position(ctx.start, rank.stop));
            }
            else if (child instanceof TerminalNode terminal) {
                LangType.Kind kind = terminal.getSymbol().getType() == CSharpLexer.STAR ? LangType.Kind.POINTER : LangType.Kind.NULLABLE;
                type = new LangType(kind, terminal.getText(), List.of(type), position(ctx.start, terminal.getSymbol()));
            }
        }
        return type;
    }

    //the type returned by reference, i.e., ref readonly int
    public static LangType type(CSharpParser.Typed_member_declarationContext member) {
        LangType type = type(member.type_());
        if (member.REF() == null) {
            return type;
        }
        return qualified("ref " + (member.READONLY() != null ? "readonly " : ""), type, position(member.REF().getSymbol(), member.type_().stop));
    }

    //the type of a created array, whose rank specifiers are not part of its element type, i.e., int[,] in new int[,] { ... } and int[] in new int[n][],
    //where the size is not part of the type, which is located at the element type
    public static LangType arrayType(CSharpParser.ObjectCreationExpressionContext creation) {
        LangType type = type(creation.type_());
        for (CSharpParser.Rank_specifierContext rank : creation.rank_specifier()) {
            type = array(type, rank, creation.expression_list() == null ? position(creation.type_().start, rank.stop) : type.position());
        }
        return type;
    }

    //the inferred type of a variable
    public static LangType var(PositionInfo position) {
        return new LangType(LangType.Kind.NAMED, "var", List.of(), position);
    }

    private static LangType array(LangType type, CSharpParser.Rank_specifierContext rank, PositionInfo position) {
        return new LangType(LangType.Kind.ARRAY, rank.getText(), List.of(type), position);
    }

    //a qualified name is one name up to its type arguments, i.e., System.Collections.Generic.List<int>,
    //and a name after type arguments is a type nested in a generic type, i.e., Enumerator in List<int>.Enumerator
    private static LangType name(CSharpParser.Namespace_or_type_nameContext ctx) {
        LangType outer = null;
        StringBuilder name = new StringBuilder();
        Token start = ctx.start;
        for (int i = 0; i < ctx.getChildCount(); i++) {
            ParseTree child = ctx.getChild(i);
            ParserRuleContext rule = child instanceof ParserRuleContext context ? context : null;
            CSharpParser.Type_argument_listContext arguments = null;
            if (child instanceof CSharpParser.Qualified_alias_memberContext alias) {
                //global::List<int>
                name.append(alias.identifier(0).getText()).append("::").append(alias.identifier(1).getText());
                arguments = alias.type_argument_list();
            }
            else if (child instanceof CSharpParser.Type_argument_listContext list) {
                arguments = list;
            }
            else if (rule == null) {
                //the dot after the type arguments is not part of the nested name
                if (!name.isEmpty()) {
                    name.append(child.getText());
                }
                continue;
            }
            else {
                if (name.isEmpty()) {
                    start = rule.start;
                }
                name.append(rule.getText());
            }
            if (arguments != null) {
                List<LangType> types = new ArrayList<>();
                arguments.type_().forEach(argument -> types.add(type(argument)));
                outer = nested(outer, named(name.toString(), types, start, rule.stop));
                name.setLength(0);
            }
        }
        return name.isEmpty() ? outer : nested(outer, named(name.toString(), List.of(), start, ctx.stop));
    }

    private static LangType nested(LangType outer, LangType type) {
        if (outer == null) {
            return type;
        }
        return new LangType(LangType.Kind.NESTED, null, List.of(outer, type),
                new PositionInfo(outer.position().getStartLine(), type.position().getEndLine(), outer.position().getStartChar(), type.position().getEndChar(),
                        outer.position().getStartColumn(), type.position().getEndColumn()));
    }

    //the type arguments of a function pointer are its parameter types followed by its return type, i.e., delegate* unmanaged[Cdecl]<int, void>
    private static LangType functionPointer(CSharpParser.Function_pointer_typeContext ctx) {
        StringBuilder name = new StringBuilder();
        for (ParseTree child : ctx.children) {
            if (child instanceof TerminalNode terminal && terminal.getSymbol().getType() == CSharpLexer.LT) {
                break;
            }
            boolean convention = child instanceof TerminalNode terminal && (terminal.getSymbol().getType() == CSharpLexer.MANAGED || terminal.getSymbol().getType() == CSharpLexer.UNMANAGED);
            name.append(convention ? " " : "").append(child.getText());
        }
        List<LangType> types = new ArrayList<>();
        for (CSharpParser.Function_pointer_parameterContext parameter : ctx.function_pointer_parameter()) {
            LangType type = parameter.type_() != null ? type(parameter.type_()) : named("void", List.of(), parameter.stop, parameter.stop);
            StringBuilder modifiers = new StringBuilder();
            for (ParseTree child : parameter.children) {
                if (child instanceof TerminalNode terminal && terminal != parameter.VOID()) {
                    modifiers.append(terminal.getText()).append(" ");
                }
            }
            types.add(modifiers.isEmpty() ? type : qualified(modifiers.toString(), type, PositionUtils.getPositionInfo(parameter)));
        }
        return named(name.toString(), types, ctx.start, ctx.stop);
    }

    private static LangType qualified(String modifiers, LangType type, PositionInfo position) {
        return new LangType(LangType.Kind.QUALIFIER, modifiers, List.of(type), position);
    }

    private static LangType named(String name, List<LangType> typeArguments, Token start, Token stop) {
        return new LangType(LangType.Kind.NAMED, name, typeArguments, position(start, stop));
    }

    private static PositionInfo position(Token start, Token stop) {
        return PositionUtils.getPositionInfo(start, stop);
    }
}
