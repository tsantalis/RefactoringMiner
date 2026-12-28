package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import gr.uom.java.xmi.diff.CodeRange;

public class UMLPreprocessorStatement implements LocationInfoProvider {

	enum Directive {
		DEFINE("#define"),
		UNDEF("#undef"),
		INCLUDE("#include"),
		IF("#if"),
		IFDEF("#ifdef"),
		IFNDEF("#ifndef"),
		ELIF("#elif"),
		ELSE("#else"),
		ENDIF("#endif"),
		PRAGMA("#pragma"),
		ERROR("#error"),
		//C# directives, i.e., #region License ... #endregion, #nullable enable
		REGION("#region"),
		ENDREGION("#endregion"),
		WARNING("#warning"),
		NULLABLE("#nullable"),
		LINE("#line"),
		//the Rust attribute that makes a statement conditional, i.e., #[cfg(unix)] of #[cfg(unix)] log(p);
		CFG("#[cfg]");

		private String name;

		private Directive(String name) {
			this.name = name;
		}
	}
	private LocationInfo location;
	private Directive type;
	private Optional<String> value;
	private Optional<String> name;
	private Optional<UMLPreprocessorStatement> previous;
	private List<String> parentNamespaces = new ArrayList<String>();
	//the source text of a conditional directive and the block it controls, i.e., #if X ... #endif, which tells apart directives with the same condition
	private Optional<String> blockText = Optional.empty();
	//the name of the function whose body contains the directive, which tells apart the equal directives at file scope from those in function bodies
	private Optional<String> enclosingFunction = Optional.empty();
	//the function itself, which tells apart the directives in overloads, i.e., Remove(TKey key) and Remove(object key), when the class diff pairs the functions
	private UMLOperation enclosingOperation;

	public UMLPreprocessorStatement(LocationInfo location, Directive type) {
		this.location = location;
		this.type = type;
		this.name = Optional.empty();
		this.value = Optional.empty();
		this.previous = Optional.empty();
	}

	public UMLPreprocessorStatement(LocationInfo location, Directive type, String value) {
		this(location, type);
		this.value = value != null && !value.isEmpty() ? Optional.of(value) : Optional.empty();
	}

	public UMLPreprocessorStatement(LocationInfo location, Directive type, String value, String name) {
		this(location, type, value);
		this.name = name != null && !name.isEmpty() ? Optional.of(name) : Optional.empty();
	}

	public LocationInfo getLocationInfo() {
		return location;
	}

	public CodeRange codeRange() {
		return location.codeRange();
	}

	public void addNamespace(String name) {
		parentNamespaces.add(name);
	}

	public List<String> getParentNamespaces() {
		return parentNamespaces;
	}

	public Directive getType() {
		return type;
	}

	public Optional<String> getValue() {
		return value;
	}

	public Optional<String> getName() {
		return name;
	}

	public void setPreviousStatement(UMLPreprocessorStatement previous) {
		this.previous = Optional.of(previous);
	}

	public Optional<UMLPreprocessorStatement> getPrevious() {
		return previous;
	}

	public void setBlockText(String blockText) {
		this.blockText = Optional.ofNullable(blockText);
	}

	public Optional<String> getBlockText() {
		return blockText;
	}

	public void setEnclosingFunction(UMLOperation enclosingOperation) {
		this.enclosingOperation = enclosingOperation;
		this.enclosingFunction = Optional.ofNullable(enclosingOperation != null ? enclosingOperation.getName() : null);
	}

	public UMLOperation getEnclosingOperation() {
		return enclosingOperation;
	}

	public Optional<String> getEnclosingFunction() {
		return enclosingFunction;
	}

	public boolean isDefinition() {
		return type == Directive.DEFINE;
	}

	public boolean isOpeningConditional() {
		return type == Directive.IF || type == Directive.IFDEF || type == Directive.IFNDEF || type == Directive.CFG;
	}

	public boolean isConditional() {
		return isOpeningConditional() || type == Directive.ELIF || type == Directive.ELSE;
	}

	public String toString() {
		StringBuilder sb = new StringBuilder();
		sb.append(type.name);
		if(name.isPresent())
			sb.append(" ").append(name.get());
		if(value.isPresent())
			sb.append(" ").append(value.get());
		return sb.toString();
	}

	@Override
	public int hashCode() {
		return Objects.hash(name, type, value, previous);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		UMLPreprocessorStatement other = (UMLPreprocessorStatement) obj;
		return Objects.equals(name, other.name) && type == other.type && Objects.equals(value, other.value) && Objects.equals(previous, other.previous);
	}
}
