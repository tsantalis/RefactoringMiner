package extension.ast.node;

import java.util.List;

/**
 * A type as it is written, i.e., the annotation dict[str, int] | None in Python, which has the structure of its parser nodes.
 * @param kind the kind of the type
 * @param name the name, also qualified, of a named type, or the text of an operator
 * @param components the type arguments of a named type, the types of a union or a list, or the type an operator is applied on
 * @param position the position of the type, or null if it is not written in the code as such, i.e., the types inside a string
 */
public record LangType(Kind kind, String name, List<LangType> components, PositionInfo position) {
    public enum Kind {
        //i.e., int, typing.List[int], None, ... and the literals 'a' and 1 in Literal['a', 1]
        NAMED,
        //i.e., int | None
        UNION,
        //the types in brackets, i.e., [int, str] in Callable[[int, str], bool]
        LIST,
        //i.e., * in *Ts
        OPERATOR
    }

    public LangType withPosition(PositionInfo position) {
        return new LangType(kind, name, components, position);
    }
}
