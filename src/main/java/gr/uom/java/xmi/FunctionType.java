package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Wrapper for function types in Kotlin, and for the function pointers and Fn traits in Rust, which have a name, i.e., fn(A) -> B and FnMut(A), and possibly no return type.
 * The name of a C++ function pointer is its pointer, i.e., (*) for void (*)(int), and the name of a C++ function type is empty, i.e., void(int).
 * Examples of function types:
 * (Int) -> String
 * (Int, Int) -> String
 * () -> Unit
 */
public class FunctionType extends UMLType {
	private final String name;
	private final UMLType receiver;
	private final UMLType returnType;
	private final List<UMLType> parameterList;

	public FunctionType(UMLType receiver, UMLType returnType, List<UMLType> parameterList) {
		this.name = null;
		this.receiver = receiver;
		this.returnType = returnType;
		this.parameterList = parameterList;
	}

	public FunctionType(UMLType receiver, UMLType returnType, List<UMLType> parameterList, Constants LANG) {
		super(LANG);
		this.name = null;
		this.receiver = receiver;
		this.returnType = returnType;
		this.parameterList = parameterList;
	}

	public FunctionType(String name, UMLType returnType, List<UMLType> parameterList, Constants LANG) {
		super(LANG);
		this.name = name;
		this.receiver = null;
		this.returnType = returnType;
		this.parameterList = parameterList;
	}

	public String getName() {
		return name;
	}

	public UMLType getReturnType() {
		return returnType;
	}

	public UMLType getReceiver() {
		return receiver;
	}

	public List<UMLType> getParameterList() {
		return parameterList;
	}

	@Override
	protected List<UMLType> components() {
		List<UMLType> components = new ArrayList<>();
		if(receiver != null)
			components.add(receiver);
		components.addAll(parameterList);
		if(returnType != null)
			components.add(returnType);
		return components;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		FunctionType other = (FunctionType) obj;
		if (returnType == null) {
			if (other.returnType != null)
				return false;
		} else if (!returnType.equals(other.returnType))
			return false;
		if (receiver == null) {
			if (other.receiver != null)
				return false;
		} else if (!receiver.equals(other.receiver))
			return false;
		if (parameterList == null) {
			if (other.parameterList != null)
				return false;
		} else if (!parameterList.equals(other.parameterList))
			return false;
		return LANG == null || (Objects.equals(name, other.name) && equalOperatorsForMatching(other));
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((receiver == null) ? 0 : receiver.hashCode());
		result = prime * result + ((returnType == null) ? 0 : returnType.hashCode());
		result = prime * result + ((parameterList == null) ? 0 : parameterList.hashCode());
		return result;
	}

	@Override
	public String toString() {
		if(LANG == Constants.RUST) {
			return rustString(parameterList.stream().map(UMLType::toString).toList(), returnType != null ? returnType.toString() : null);
		}
		if(LANG == Constants.CPP) {
			return cppString(parameterList.stream().map(UMLType::toString).toList(), returnType.toString());
		}
		if(LANG == Constants.KOTLIN) {
			return kotlinString(receiver != null ? receiver.toString() : null, parameterList.stream().map(UMLType::toString).toList(), returnType.toString());
		}
		StringBuilder s = new StringBuilder();
		if(receiver != null) {
			s.append(receiver.toString()).append(".");
		}
		s.append("(");
		for (int i = 0; i < parameterList.size(); i++) {
			UMLType parameter = parameterList.get(i);
			s.append(parameter.toString());
			if (i < parameterList.size() - 1) {
				s.append(",");
			}
		}
		s.append(")").append(" -> ").append(returnType.toString());
		return s.toString();
	}

	@Override
	public String toQualifiedString() {
		if(LANG == Constants.RUST) {
			return rustString(parameterList.stream().map(UMLType::toQualifiedString).toList(), returnType != null ? returnType.toQualifiedString() : null);
		}
		if(LANG == Constants.CPP) {
			return cppString(parameterList.stream().map(UMLType::toQualifiedString).toList(), returnType.toQualifiedString());
		}
		if(LANG == Constants.KOTLIN) {
			return kotlinString(receiver != null ? receiver.toQualifiedString() : null, parameterList.stream().map(UMLType::toQualifiedString).toList(), returnType.toQualifiedString());
		}
		StringBuilder s = new StringBuilder();
		if(receiver != null) {
			s.append(receiver.toQualifiedString()).append(".");
		}
		s.append("(");
		for (int i = 0; i < parameterList.size(); i++) {
			UMLType parameter = parameterList.get(i);
			s.append(parameter.toQualifiedString());
			if (i < parameterList.size() - 1) {
				s.append(",");
			}
		}
		s.append(")").append(" -> ").append(returnType.toQualifiedString());
		return s.toString();
	}

	private String rustString(List<String> parameterTypes, String returnType) {
		String s = name + "(" + String.join(", ", parameterTypes) + ")";
		if(returnType != null) {
			//several bounds are parenthesized as a return type, i.e., Fn() -> (dyn Read + Send)
			s += " -> " + (this.returnType.printedAsListOfBounds() ? "(" + returnType + ")" : returnType);
		}
		return withOperators(s);
	}

	private String cppString(List<String> parameterTypes, String returnType) {
		return withOperators(returnType + (name.isEmpty() ? "" : " " + name) + "(" + String.join(", ", parameterTypes) + ")");
	}

	private String kotlinString(String receiver, List<String> parameterTypes, String returnType) {
		String s = "(" + String.join(",", parameterTypes) + ") -> " + returnType;
		if(receiver != null) {
			//a function type is parenthesized as a receiver, i.e., (() -> A).(B) -> C
			s = (this.receiver instanceof FunctionType && !receiver.endsWith("?") ? "(" + receiver + ")" : receiver) + "." + s;
		}
		return withOperators(s);
	}

	@Override
	boolean parenthesizedBeforeOperator() {
		return LANG == Constants.KOTLIN;
	}

	@Override
	public String getClassType() {
		if(name != null && !name.isEmpty()) {
			return name;
		}
		return returnType.getClassType();
	}
}
