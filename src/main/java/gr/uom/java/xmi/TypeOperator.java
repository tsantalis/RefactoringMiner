package gr.uom.java.xmi;

import java.io.Serializable;

/**
 * A unary operator applied on a type, i.e., [] in String[], ? in the Kotlin String?, or & in the Rust &str.
 * A {@link UMLType} has the operators applied on it as a list, from the outermost to the innermost one.
 * @param kind the kind of the operator
 * @param text the operator as it is printed, which is the text before the type, except for the brackets of an array, i.e., [; 4] in the Rust [u8; 4]
 * @param locationInfo the location of the type with the operator applied on it, i.e., &str for the & of &str, or null if it is not known
 */
public record TypeOperator(Kind kind, String text, LocationInfo locationInfo) implements Serializable {
	public enum Kind {
		//the operators that decide whether two types are equal, since they also separate the overloads of a function, i.e., f(A&) and f(A*) in C++
		ARRAY(true), REFERENCE(true), POINTER(true), QUALIFIER(true),
		//the operators that do not separate two types when matching program elements, but their changes are reported as type changes
		NULLABLE(false),
		//a keyword of the type that does not separate two types either, i.e., suspend, in and out in Kotlin, and keyof and readonly in TypeScript
		MODIFIER(false);

		private final boolean partOfEquality;

		private Kind(boolean partOfEquality) {
			this.partOfEquality = partOfEquality;
		}

		public boolean isPartOfEquality() {
			return partOfEquality;
		}
	}

	static final TypeOperator ARRAY_DIMENSION = new TypeOperator(Kind.ARRAY, "[]", null);

	//a keyword, i.e., const A&, or the ... of an element of a TypeScript tuple, i.e., [A, ...B[]], which is written after the type in C++
	boolean isPrefix() {
		return text.endsWith(" ") || kind == Kind.MODIFIER;
	}

	boolean sameOperator(TypeOperator other) {
		return kind == other.kind && text.equals(other.text);
	}
}
