package gr.uom.java.xmi;

import java.util.List;

public class IndexedAccessType extends UMLType {
	private UMLType objectType;
	private UMLType indexType;
	
	public IndexedAccessType(UMLType objectType, UMLType indexType) {
		super(Constants.TYPESCRIPT);
		this.objectType = objectType;
		this.indexType = indexType;
	}

	public UMLType getObjectType() {
		return objectType;
	}

	public UMLType getIndexType() {
		return indexType;
	}

	@Override
	protected List<UMLType> components() {
		return List.of(objectType, indexType);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		IndexedAccessType other = (IndexedAccessType) obj;
		if (objectType == null) {
			if (other.objectType != null)
				return false;
		} else if (!objectType.equals(other.objectType))
			return false;
		if (indexType == null) {
			if (other.indexType != null)
				return false;
		} else if (!indexType.equals(other.indexType))
			return false;
		return equalOperatorsForMatching(other);
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((objectType == null) ? 0 : objectType.hashCode());
		result = prime * result + ((indexType == null) ? 0 : indexType.hashCode());
		return result;
	}

	@Override
	public String toString() {
		return withOperators(objectType(objectType.toString()) + "[" + indexType + "]");
	}

	@Override
	public String toQualifiedString() {
		return withOperators(objectType(objectType.toQualifiedString()) + "[" + indexType.toQualifiedString() + "]");
	}

	//i.e., (A|B)['x'] and (keyof A)['x']
	private String objectType(String type) {
		boolean parenthesized = objectType.getOperators().isEmpty() ? objectType.parenthesizedBeforeOperator() : objectType.getOperators().get(0).isPrefix();
		return parenthesized ? "(" + type + ")" : type;
	}

	@Override
	public String getClassType() {
		return objectType.getClassType();
	}
}
