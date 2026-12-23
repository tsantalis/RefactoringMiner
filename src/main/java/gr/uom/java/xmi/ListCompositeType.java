package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.List;

import gr.uom.java.xmi.decomposition.LeafExpression;

public class ListCompositeType extends UMLType {
	public enum Kind {
		UNION("|"), INTERSECTION("&"), LITERAL(";"), TUPLE(",");
		private String operand;
		private Kind(String operand) {
			this.operand = operand;
		}
	}
	private List<LeafExpression> keys = new ArrayList<LeafExpression>();
	private List<UMLType> types = new ArrayList<UMLType>();
	private Kind kind;

	public ListCompositeType(List<UMLType> types, Kind kind) {
		this.types = types;
		this.kind = kind;
	}

	public ListCompositeType(List<UMLType> types, Kind kind, Constants LANG) {
		super(LANG);
		this.types = types;
		this.kind = kind;
	}

	@Override
	boolean isListOfBounds() {
		return kind == Kind.INTERSECTION && types.size() > 1;
	}

	public List<UMLType> getTypes() {
		return types;
	}

	public Kind getKind() {
		return kind;
	}

	public List<LeafExpression> getKeys() {
		return keys;
	}

	public void setKeys(List<LeafExpression> keys) {
		this.keys = keys;
	}

	@Override
	protected List<UMLType> components() {
		return types;
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((kind == null) ? 0 : kind.hashCode());
		result = prime * result + ((types == null) ? 0 : types.hashCode());
		return result;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		ListCompositeType other = (ListCompositeType) obj;
		if (kind != other.kind)
			return false;
		if (types == null) {
			if (other.types != null)
				return false;
		} else if (!types.equals(other.types))
			return false;
		return LANG == null || equalOperatorsForMatching(other);
	}

	@Override
	public String toString() {
		if(LANG == Constants.RUST) {
			return rustString(types.stream().map(UMLType::toString).toList());
		}
		if(LANG == Constants.CSHARP) {
			return withOperators("(" + String.join(",", types.stream().map(UMLType::toString).toList()) + ")");
		}
		if(LANG == Constants.KOTLIN) {
			return withOperators(String.join(kind.operand, types.stream().map(UMLType::toString).toList()));
		}
		StringBuilder sb = new StringBuilder();
		if(kind.equals(Kind.LITERAL)) {
			sb.append("{");
		}
		else if(kind.equals(Kind.TUPLE)) {
			sb.append("[");
		}
		for(int i = 0; i < types.size(); i++) {
			sb.append(types.get(i).toString());
			if(i < types.size() - 1)
				sb.append(kind.operand);
		}
		if(kind.equals(Kind.LITERAL)) {
			sb.append("}");
		}
		else if(kind.equals(Kind.TUPLE)) {
			sb.append("]");
		}
		return sb.toString();
	}

	@Override
	public String toQualifiedString() {
		if(LANG == Constants.RUST) {
			return rustString(types.stream().map(UMLType::toQualifiedString).toList());
		}
		if(LANG == Constants.CSHARP) {
			return withOperators("(" + String.join(",", types.stream().map(UMLType::toQualifiedString).toList()) + ")");
		}
		if(LANG == Constants.KOTLIN) {
			return withOperators(String.join(kind.operand, types.stream().map(UMLType::toQualifiedString).toList()));
		}
		StringBuilder sb = new StringBuilder();
		if(kind.equals(Kind.LITERAL)) {
			sb.append("{");
		}
		else if(kind.equals(Kind.TUPLE)) {
			sb.append("[");
		}
		for(int i = 0; i < types.size(); i++) {
			sb.append(types.get(i).toQualifiedString());
			if(i < types.size() - 1)
				sb.append(kind.operand);
		}
		if(kind.equals(Kind.LITERAL)) {
			sb.append("}");
		}
		else if(kind.equals(Kind.TUPLE)) {
			sb.append("]");
		}
		return sb.toString();
	}

	//a tuple, i.e., (A, B) and (A,), or a list of bounds, i.e., A + 'a
	private String rustString(List<String> types) {
		if(kind.equals(Kind.TUPLE)) {
			return withOperators("(" + String.join(", ", types) + (types.size() == 1 ? ",)" : ")"));
		}
		return withOperators(String.join(" + ", types));
	}

	@Override
	public String getClassType() {
		return types.size() > 0 ? types.get(types.size()-1).getClassType() : "";
	}
}
