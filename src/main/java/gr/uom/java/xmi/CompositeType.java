package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.List;

public class CompositeType extends UMLType {
	private UMLType leftType;
	private LeafType rightType;

	public CompositeType(UMLType leftType, LeafType rightType) {
		this.leftType = leftType;
		this.rightType = rightType;
	}

	public CompositeType(UMLType leftType, LeafType rightType, Constants LANG) {
		super(LANG);
		this.leftType = leftType;
		this.rightType = rightType;
	}

	public UMLType getLeftType() {
		return leftType;
	}

	public LeafType getRightType() {
		return rightType;
	}

	//the hash code is computed as in LeafType, so that the CompositeType has the same hash code with an equal LeafType of another language (see LeafType.equalsCompositeTypeInOtherLanguage)
	@Override
	protected List<UMLType> components() {
		List<UMLType> components = new ArrayList<>();
		if(leftType != null)
			components.add(leftType);
		if(rightType != null)
			components.add(rightType);
		return components;
	}

	@Override
	public int hashCode() {
		int result = 17;
		result = 37*result + qualifiedClassType().hashCode();
		if(rightType != null && rightType.isParameterized())
			result = 37*result + rightType.getTypeArguments().hashCode();
		result = 37*result + arrayDimensionIncludingRightType();
		return result;
	}

	//the dot-separated qualified name of the type, without the type arguments of the right type, i.e., MockResponse.Builder
	String qualifiedClassType() {
		return (leftType == null ? "" : leftType.toQualifiedString() + ".") + (rightType == null ? "" : rightType.getClassType());
	}

	int arrayDimensionIncludingRightType() {
		return getArrayDimension() + (rightType == null ? 0 : rightType.getArrayDimension());
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (obj instanceof LeafType leafType)
			return leafType.equalsCompositeTypeInOtherLanguage(this);
		if (getClass() != obj.getClass())
			return false;
		CompositeType other = (CompositeType) obj;
		if (leftType == null) {
			if (other.leftType != null)
				return false;
		} else if (!leftType.equals(other.leftType))
			return false;
		if (rightType == null) {
			if (other.rightType != null)
				return false;
		} else if (!rightType.equals(other.rightType))
			return false;
		return equalOperatorsForMatching(other);
	}

	@Override
	public boolean equalsQualified(UMLType type) {
		if (type instanceof LeafType leafType)
			return leafType.equalsCompositeTypeInOtherLanguage(this);
		return super.equalsQualified(type);
	}

	@Override
	public String toString() {
		if(LANG == Constants.RUST || LANG == Constants.CSHARP || LANG == Constants.CPP || LANG == Constants.KOTLIN || LANG == Constants.TYPESCRIPT)
			return withOperators(leftType.toString() + "." + rightType.toString());
		return leftType.toString() + "." + rightType.toString() + arrayDimensionToString();
	}

	@Override
	public String toQualifiedString() {
		if(LANG == Constants.RUST || LANG == Constants.CSHARP || LANG == Constants.CPP || LANG == Constants.KOTLIN || LANG == Constants.TYPESCRIPT)
			return withOperators(leftType.toQualifiedString() + "." + rightType.toQualifiedString());
		return leftType.toQualifiedString() + "." + rightType.toQualifiedString() + arrayDimensionToString();
	}

	//the array dimension of the qualified type as a whole, i.e., foundry.abstract.Document[] in TypeScript or java.util.Map.Entry[] in Java
	private String arrayDimensionToString() {
		return "[]".repeat(getArrayDimension());
	}

	@Override
	public String getClassType() {
		return rightType.getClassType();
	}
}
