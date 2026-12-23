package gr.uom.java.xmi;

import java.util.List;

/**
 * A type with a name inside another type, i.e., Item = u8 in the Rust Iterator<Item = u8>, or x: u8 in fn(x: u8), int count in the C# tuple (int count, string name),
 * and x is A in the TypeScript function isA(x): x is A
 */
public class NamedType extends UMLType {
	private final String name;
	private final String separator;
	private final UMLType type;

	public NamedType(String name, String separator, UMLType type, Constants LANG) {
		super(LANG);
		this.name = name;
		this.separator = separator;
		this.type = type;
	}

	public String getName() {
		return name;
	}

	public UMLType getType() {
		return type;
	}

	@Override
	protected List<UMLType> components() {
		return List.of(type);
	}

	@Override
	public int hashCode() {
		return 31 * name.hashCode() + type.hashCode();
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		return obj instanceof NamedType other && name.equals(other.name) && separator.equals(other.separator) && type.equals(other.type);
	}

	@Override
	public String toString() {
		return withName(type.toString());
	}

	@Override
	public String toQualifiedString() {
		return withName(type.toQualifiedString());
	}

	//the name is written after the type in C#
	private String withName(String type) {
		return LANG == Constants.CSHARP ? type + separator + name : name + separator + type;
	}

	@Override
	public String getClassType() {
		return type.getClassType();
	}
}
