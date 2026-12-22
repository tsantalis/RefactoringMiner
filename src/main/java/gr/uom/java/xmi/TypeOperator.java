package gr.uom.java.xmi;

import java.io.Serializable;

/**
 * A unary operator applied on a type, i.e., [] in String[], ? in the Kotlin String?, or & in the Rust &str.
 * A {@link UMLType} has the operators applied on it as a list, from the outermost to the innermost one.
 * @param kind the kind of the operator
 * @param text the operator as it is printed
 * @param locationInfo the location of the operator, or null if it is not known
 */
public record TypeOperator(Kind kind, String text, LocationInfo locationInfo) implements Serializable {
	public enum Kind {
		//the dimensions of an array decide whether two types are equal
		ARRAY(true),
		//the other operators do not separate two types when matching program elements, but their changes are reported as type changes
		REFERENCE(false), POINTER(false), NULLABLE(false), QUALIFIER(false);

		private final boolean partOfEquality;

		private Kind(boolean partOfEquality) {
			this.partOfEquality = partOfEquality;
		}

		public boolean isPartOfEquality() {
			return partOfEquality;
		}
	}

	static final TypeOperator ARRAY_DIMENSION = new TypeOperator(Kind.ARRAY, "[]", null);

	boolean sameOperator(TypeOperator other) {
		return kind == other.kind && text.equals(other.text);
	}
}
