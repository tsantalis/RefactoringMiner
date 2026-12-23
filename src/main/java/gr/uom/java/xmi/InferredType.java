package gr.uom.java.xmi;

/**
 * Represents the missing type of a variable, a property or a returned value, for which no type is written in the code, i.e.,
 * val PI = 3.14159 in Kotlin, const x = f() in TypeScript, def add(a, b) in Python
 */
public class InferredType extends UMLType {
	@Override
	public boolean equals(Object o) {
		return o instanceof InferredType;
	}

	@Override
	public int hashCode() {
		return toString().hashCode();
	}

	@Override
	public String toString() {
		return "Inferred";
	}

	@Override
	public String toQualifiedString() {
		return "Inferred";
	}

	@Override
	public String getClassType() {
		return "Inferred";
	}

	@Override
	public boolean isInferred() {
		return true;
	}

	//the type is not known, so it can be any type
	@Override
	public boolean compatibleTypes(UMLType type) {
		return true;
	}
}
