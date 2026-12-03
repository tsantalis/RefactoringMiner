package gr.uom.java.xmi;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import gr.uom.java.xmi.diff.CodeRange;

public class UMLTypeAlias implements Serializable, UMLTypeDeclaration, TypeParameterProvider, CommentProvider {
	private LocationInfo locationInfo;
	private String name;
	//the qualified name of the module or class declaring the type alias, i.e., api for a type alias of api.ts
	private String packageName = "";
	private List<UMLTypeParameter> typeParameters = new ArrayList<>();
	private UMLType rightType;
	//the visibility of the type alias, i.e., private typealias in Kotlin, a using declaration in the private section of a C++ class,
	//or a TypeScript type alias that is not exported; public when the language has none (Python)
	private Visibility visibility = Visibility.PUBLIC;
	//the comments of the type alias, i.e., its doc comment /** The two requirement texts a course stores ... */ before type RequirementKind = ...
	private List<UMLComment> comments = new ArrayList<>();

	public UMLTypeAlias(String name, UMLType rightType, LocationInfo locationInfo) {
		this.name = name;
		this.rightType = rightType;
		this.locationInfo = locationInfo;
	}

	@Override
	public String getName() {
		return packageName.isEmpty() ? name : packageName + "." + name;
	}

	@Override
	public String getNonQualifiedName() {
		return name;
	}

	@Override
	public String getPackageName() {
		return packageName;
	}

	public void setPackageName(String packageName) {
		this.packageName = packageName;
	}

	@Override
	public String getSourceFile() {
		return locationInfo.getFilePath();
	}

	@Override
	public String getTypeDeclarationKind() {
		return "type alias";
	}

	@Override
	public List<UMLAnnotation> getAnnotations() {
		return List.of();
	}

	public UMLType getRightType() {
		return rightType;
	}

	public Visibility getVisibility() {
		return visibility;
	}

	public void setVisibility(Visibility visibility) {
		this.visibility = visibility;
	}

	@Override
	public List<UMLComment> getComments() {
		return comments;
	}

	public List<UMLTypeParameter> getTypeParameters() {
		return typeParameters;
	}

	public void addTypeParameter(UMLTypeParameter typeParameter) {
		typeParameters.add(typeParameter);
	}

	@Override
	public LocationInfo getLocationInfo() {
		return locationInfo;
	}

	@Override
	public CodeRange codeRange() {
		return locationInfo.codeRange();
	}

	public String toString() {
		StringBuilder sb = new StringBuilder();
		sb.append("typealias ");
		sb.append(name);
		if(typeParameters.size() > 0) {
			sb.append("<");
			for(int i = 0; i < typeParameters.size(); i++) {
				sb.append(typeParameters.get(i).toString());
				if(i < typeParameters.size() - 1)
					sb.append(",");
			}
			sb.append(">");
		}
		sb.append(" = ");
		sb.append(rightType);
		return sb.toString();
	}

	@Override
	public int hashCode() {
		return Objects.hash(name, rightType, typeParameters);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		UMLTypeAlias other = (UMLTypeAlias) obj;
		return Objects.equals(name, other.name) && Objects.equals(rightType, other.rightType)
				&& Objects.equals(typeParameters, other.typeParameters);
	}
}
