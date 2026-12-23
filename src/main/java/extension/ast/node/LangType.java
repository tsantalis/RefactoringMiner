package extension.ast.node;

import java.util.List;

/**
 * A type as it is written, i.e., the annotation dict[str, int] | None in Python and List<int>[] in C#, which has the structure of its parser nodes.
 * @param kind the kind of the type
 * @param name the name, also qualified, of a named type, the name of a tuple element, or the text of an operator
 * @param components the type arguments of a named type, the types of a union or a list, the outer and the nested type, or the type of a tuple element, or the one an operator is applied on
 * @param position the position of the type, or null if it is not written in the code as such, i.e., the types inside a string
 */
public record LangType(Kind kind, String name, List<LangType> components, PositionInfo position) {
    public enum Kind {
        //i.e., int, typing.List[int], None, ... and the literals 'a' and 1 in Literal['a', 1]
        NAMED,
        //i.e., int | None
        UNION,
        //the types in brackets, i.e., [int, str] in Callable[[int, str], bool], and the C# tuple (int, string)
        LIST,
        //a type with a name in a C# tuple, i.e., int count in (int count, string name)
        NAMED_ELEMENT,
        //a type nested in a generic type, i.e., List<int>.Enumerator
        NESTED,
        //the operators written after a type, i.e., [,] in int[,], ? in string? and * in byte*
        ARRAY, NULLABLE, POINTER,
        //the operators written before a type, i.e., * in *Ts, and ref in ref int
        QUALIFIER
    }

    public LangType withPosition(PositionInfo position) {
        return new LangType(kind, name, components, position);
    }
}
