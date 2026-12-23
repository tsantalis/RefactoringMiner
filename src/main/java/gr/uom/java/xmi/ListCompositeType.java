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
	//the names of the members of a TypeScript type literal or tuple with their modifiers, i.e., readonly a? in { readonly a?: A }, or an empty text for a member without a name
	private List<String> memberNames = List.of();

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

	void setMemberNames(List<String> memberNames) {
		this.memberNames = memberNames;
	}

	//a member of two TypeScript type literals has the same type and modifiers, i.e., a and b in { a?: A, x: X } and { b?: A, x: Y }
	public boolean unchangedMember(String name, ListCompositeType other, String otherName) {
		Member member = member(name);
		Member otherMember = other.member(otherName);
		return member != null && otherMember != null && member.readonly == otherMember.readonly && member.optional == otherMember.optional &&
				member.type.unchanged(otherMember.type);
	}

	//the type of a variable destructured from this type, i.e., A for a and B|undefined for b in { a: A, b?: B }, or null for a name that is not a member
	public UMLType destructuredType(String name) {
		Member member = member(name);
		if(member == null) {
			return null;
		}
		UMLType undefined = new LeafType(UNDEFINED, Constants.TYPESCRIPT);
		if(!member.optional || (member.type instanceof ListCompositeType union && union.kind.equals(Kind.UNION) && union.types.contains(undefined))) {
			return member.type;
		}
		return new ListCompositeType(List.of(member.type, undefined), Kind.UNION, Constants.TYPESCRIPT);
	}

	private static final String UNDEFINED = "undefined";

	private record Member(UMLType type, boolean readonly, boolean optional) { }

	//the member of a type literal, or of the type literals of an intersection, i.e., a in { a: A } & Props
	private Member member(String name) {
		for(int i=0; i<types.size(); i++) {
			if(kind.equals(Kind.LITERAL)) {
				String member = memberNames.get(i);
				String key = member.replaceFirst("^readonly ", "").replaceFirst("\\?$", "");
				if(key.equals(name) || key.equals("'" + name + "'") || key.equals("\"" + name + "\"")) {
					return new Member(types.get(i), member.startsWith("readonly "), member.endsWith("?"));
				}
			}
			else if(kind.equals(Kind.INTERSECTION) && types.get(i) instanceof ListCompositeType operand && operand.member(name) != null) {
				return operand.member(name);
			}
		}
		return null;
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
		if(LANG == Constants.TYPESCRIPT) {
			return typeScriptString(types.stream().map(UMLType::toString).toList());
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
		if(LANG == Constants.TYPESCRIPT) {
			return typeScriptString(types.stream().map(UMLType::toQualifiedString).toList());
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

	//i.e., {a: A;b?: B}, [x: A,...B[]] and A|((B) -> C)
	private String typeScriptString(List<String> types) {
		List<String> members = new ArrayList<>();
		for(int i=0; i<types.size(); i++) {
			String name = memberNames.isEmpty() ? "" : memberNames.get(i);
			String type = parenthesizedMember(this.types.get(i)) ? "(" + types.get(i) + ")" : types.get(i);
			members.add(name.isEmpty() ? type : name + ": " + type);
		}
		String s = String.join(kind.operand, members);
		return withOperators(kind.equals(Kind.LITERAL) ? "{" + s + "}" : kind.equals(Kind.TUPLE) ? "[" + s + "]" : s);
	}

	private boolean parenthesizedMember(UMLType member) {
		if(!parenthesizedBeforeOperator() || !member.getOperators().isEmpty()) {
			return false;
		}
		return member instanceof FunctionType || member instanceof ConditionalType ||
				(kind.equals(Kind.INTERSECTION) && member instanceof ListCompositeType list && list.kind.equals(Kind.UNION));
	}

	@Override
	boolean parenthesizedBeforeOperator() {
		return LANG == Constants.TYPESCRIPT && (kind.equals(Kind.UNION) || kind.equals(Kind.INTERSECTION));
	}

	//the names of the members are not part of equality, but their changes are reported, i.e., { a?: A } to { a: A }
	@Override
	public boolean equalOperators(UMLType type) {
		return super.equalOperators(type) && (!(type instanceof ListCompositeType other) || memberNames.equals(other.memberNames));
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
