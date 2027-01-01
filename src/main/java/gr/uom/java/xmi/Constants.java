package gr.uom.java.xmi;

import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public enum Constants {
	JAVA(";\n", "return ", "return;\n", "return true;\n", "return false;\n", "return null;\n", "return this;\n", "=", "break;\n", "continue;\n",
			" -> ", "::", " + ", "throw ", "case ", "try", "{", "}", "{", "}", "this", "this.", "this;\n", " ? ", " : ", "assertThrows", "assertThatThrownBy", " && ", " || ", "!", "null", "true", "false"),
	
	PYTHON("\n", "return ", "return\n", "return true\n", "return false\n", "return None\n", "return self\n", "=", "break\n", "continue\n",
			" -> ", "::", " + ", "raise ", "case ", "try", "{", "}", "{", "}", "self", "self.", "self\n", " if ", " else ", "assertRaises", "assertRaises", " and ", " or ", "not ", "None", "True", "False"),
	
	KOTLIN("\n", "return ", "return\n", "return true\n", "return false\n", "return null\n", "return this\n", " = ", "break\n", "continue\n",
			" -> ", "::", " + ", "throw ", "case ", "try", "{", "}", "{", "}", "this", "this.", "this\n", " if ", " else ", "assertThrows", "assertThatThrownBy", " && ", " || ", "!", "null", "true", "false"),
	
	TYPESCRIPT(";\n", "return ", "return;\n", "return true;\n", "return false;\n", "return null;\n", "return this;\n", " = ", "break;\n", "continue;\n",
			" => ", "::", " + ", "throw ", "case ", "try", "{", "}", "{", "}", "this", "this.", "this;\n", " ? ", " : ", "assertThrows", "assertThatThrownBy", " && ", " || ", "!", "null", "true", "false"),

	CPP(";\n", "return ", "return;\n", "return true;\n", "return false;\n", "return nullptr;\n", "return this;\n", " = ", "break;\n", "continue;\n",
			" -> ", "::", " + ", "throw ", "case ", "try", "{", "}", "{", "}", "this", "this.", "this;\n", " ? ", " : ", "assertThrows", "assertThatThrownBy", " && ", " || ", "!", "nullptr", "true", "false"),

	CSHARP(";\n", "return ", "return;\n", "return true;\n", "return false;\n", "return null;\n", "return this;\n", " = ", "break;\n", "continue;\n",
			" => ", "::", " + ", "throw ", "case ", "try", "{", "}", "{", "}", "this", "this.", "this;\n", " ? ", " : ", "Assert.Throws", "Assert.ThrowsAsync", " && ", " || ", "!", "null", "true", "false"),

	//Rust statement strings keep the Rust syntax (a::b, |x| x + 1), so the method reference and lambda arrow are values that never occur
	//in them, and the heuristics on Java method references and lambda arrows stay off for Rust, as for Python (decision D8 of the Rust model spike)
	RUST(";\n", "return ", "return;\n", "return true;\n", "return false;\n", "return None;\n", "return self;\n", " = ", "break;\n", "continue;\n",
			"\u0000->\u0000", "\u0000::\u0000", " + ", "throw ", "case ", "try", "{", "}", "[", "]", "self", "self.", "self;\n", " ? ", " : ", "catch_unwind", "catch_unwind", " && ", " || ", "!", "None", "true", "false");

	public static final String CLASS_KEYWORD = "class";

	public final String STATEMENT_TERMINATION;
	public final String RETURN_SPACE;
	public final String RETURN_STATEMENT;
	public final String RETURN_TRUE;
	public final String RETURN_FALSE;
	public final String RETURN_NULL;
	public final String RETURN_THIS;
	public final String ASSIGNMENT;
	public final String BREAK_STATEMENT;
	public final String CONTINUE_STATEMENT;
	public final String LAMBDA_ARROW;
	public final Pattern LAMBDA_ARROW_PATTERN;
	public final String METHOD_REFERENCE;
	public final String STRING_CONCATENATION;
	public final String THROW_SPACE;
	public final String CASE_SPACE;
	public final String TRY;
	public final String OPEN_BLOCK;
	public final String CLOSE_BLOCK;
	public final String OPEN_ARRAY_INITIALIZER;
	public final String CLOSE_ARRAY_INITIALIZER;
	public final String THIS;
	public final String THIS_DOT;
	public final String THIS_STATEMENT_TERMINATION;
	public final String TERNARY_CONDITION;
	public final String TERNARY_ELSE;
	public final String ASSERT_THROWS;
	public final String ASSERT_THAT_THROWN_BY;
	public final String AND;
	public final String OR;
	public final String NOT;
	public final String NULL;
	public final String TRUE;
	public final String FALSE;
	
	Constants(
			String STATEMENT_TERMINATION,
			String RETURN_SPACE,
			String RETURN_STATEMENT,
			String RETURN_TRUE,
			String RETURN_FALSE,
			String RETURN_NULL,
			String RETURN_THIS,
			String ASSIGNMENT,
			String BREAK_STATEMENT,
			String CONTINUE_STATEMENT,
			String LAMBDA_ARROW,
			String METHOD_REFERENCE,
			String STRING_CONCATENATION,
			String THROW_SPACE,
			String CASE_SPACE,
			String TRY,
			String OPEN_BLOCK,
			String CLOSE_BLOCK,
			String OPEN_ARRAY_INITIALIZER,
			String CLOSE_ARRAY_INITIALIZER,
			String THIS,
			String THIS_DOT,
			String THIS_STATEMENT_TERMINATION,
			String TERNARY_CONDITION,
			String TERNARY_ELSE,
			String ASSERT_THROWS,
			String ASSERT_THAT_THROWN_BY,
			String AND,
			String OR,
			String NOT,
			String NULL,
			String TRUE,
			String FALSE) {
		this.STATEMENT_TERMINATION = STATEMENT_TERMINATION;
		this.RETURN_SPACE = RETURN_SPACE;
		this.RETURN_STATEMENT = RETURN_STATEMENT;
		this.RETURN_TRUE = RETURN_TRUE;
		this.RETURN_FALSE = RETURN_FALSE;
		this.RETURN_NULL = RETURN_NULL;
		this.RETURN_THIS = RETURN_THIS;
		this.ASSIGNMENT = ASSIGNMENT;
		this.BREAK_STATEMENT = BREAK_STATEMENT;
		this.CONTINUE_STATEMENT = CONTINUE_STATEMENT;
		this.LAMBDA_ARROW = LAMBDA_ARROW;
		this.LAMBDA_ARROW_PATTERN = Pattern.compile(LAMBDA_ARROW);
		this.METHOD_REFERENCE = METHOD_REFERENCE;
		this.STRING_CONCATENATION = STRING_CONCATENATION;
		this.THROW_SPACE = THROW_SPACE;
		this.CASE_SPACE = CASE_SPACE;
		this.TRY = TRY;
		this.OPEN_BLOCK = OPEN_BLOCK;
		this.CLOSE_BLOCK = CLOSE_BLOCK;
		this.OPEN_ARRAY_INITIALIZER = OPEN_ARRAY_INITIALIZER;
		this.CLOSE_ARRAY_INITIALIZER = CLOSE_ARRAY_INITIALIZER;
		this.THIS = THIS;
		this.THIS_DOT = THIS_DOT;
		this.THIS_STATEMENT_TERMINATION = THIS_STATEMENT_TERMINATION;
		this.TERNARY_CONDITION = TERNARY_CONDITION;
		this.TERNARY_ELSE = TERNARY_ELSE;
		this.ASSERT_THROWS = ASSERT_THROWS;
		this.ASSERT_THAT_THROWN_BY = ASSERT_THAT_THROWN_BY;
		this.AND = AND;
		this.OR = OR;
		this.NOT = NOT;
		this.NULL = NULL;
		this.TRUE = TRUE;
		this.FALSE = FALSE;
	}

	/**
	 * Whether a call name plays the given collection pipeline role in this language:
	 * Java streams, Kotlin collections and sequences, TypeScript arrays, Python builtins, C++ algorithms, C# LINQ and List methods.
	 */
	public boolean isStreamOperation(String name, StreamOperation operation) {
		if(this == CPP && name.contains("::")) {
			//std::for_each, std::ranges::transform
			name = name.substring(name.lastIndexOf("::") + 2);
		}
		switch(this) {
			case KOTLIN:
				switch(operation) {
					case STREAM: return name.equals("stream") || name.equals("asSequence") || name.equals("asStream");
					case FOR_EACH: return name.startsWith("forEach") || name.equals("onEach");
					case FILTER: return name.equals("filter") || name.equals("filterNot");
					case MAP: return name.equals("map") || name.equals("mapNotNull");
					case FLAT_MAP: return name.equals("flatMap");
					case COLLECT: return name.equals("collect") || name.equals("toList") || name.equals("toSet") || name.equals("toMutableList") || name.equals("toMutableSet");
					case REMOVE_IF: return name.equals("removeIf") || name.equals("removeAll");
					case IF_PRESENT: return name.equals("ifPresent");
					case IF_PRESENT_OR_ELSE: return name.equals("ifPresentOrElse");
					case ITERATOR: return name.equals("iterator");
					case NEXT: return name.equals("next");
					default: return false;
				}
			case TYPESCRIPT:
				switch(operation) {
					case FOR_EACH: return name.equals("forEach");
					case FILTER: return name.equals("filter");
					case MAP: return name.equals("map");
					case FLAT_MAP: return name.equals("flatMap");
					case ITERATOR: return name.equals("values") || name.equals("entries");
					case NEXT: return name.equals("next");
					default: return false;
				}
			case PYTHON:
				switch(operation) {
					case FILTER: return name.equals("filter");
					case MAP: return name.equals("map");
					case COLLECT: return name.equals("list") || name.equals("set") || name.equals("tuple");
					case ITERATOR: return name.equals("iter");
					case NEXT: return name.equals("next");
					default: return false;
				}
			case CPP:
				switch(operation) {
					case FOR_EACH: return name.equals("for_each") || name.equals("for_each_n");
					case FILTER: return name.equals("copy_if") || name.equals("filter");
					case MAP: return name.equals("transform");
					case REMOVE_IF: return name.equals("remove_if") || name.equals("erase_if");
					case ITERATOR: return name.equals("begin");
					case NEXT: return name.equals("next");
					default: return false;
				}
			case CSHARP:
				switch(operation) {
					case FOR_EACH: return name.startsWith("ForEach");
					case FILTER: return name.equals("Where");
					case MAP: return name.equals("Select");
					case FLAT_MAP: return name.equals("SelectMany");
					case COLLECT: return name.equals("ToList") || name.equals("ToArray");
					case REMOVE_IF: return name.equals("RemoveAll");
					case ITERATOR: return name.equals("GetEnumerator");
					case NEXT: return name.equals("MoveNext");
					default: return false;
				}
			case RUST:
				switch(operation) {
					case STREAM: return name.equals("iter") || name.equals("into_iter") || name.equals("iter_mut");
					case FOR_EACH: return name.equals("for_each");
					case FILTER: return name.equals("filter");
					case MAP: return name.equals("map");
					case FLAT_MAP: return name.equals("flat_map");
					case COLLECT: return name.equals("collect");
					case ITERATOR: return name.equals("iter");
					case NEXT: return name.equals("next");
					default: return false;
				}
			default:
				switch(operation) {
					case STREAM: return name.equals("stream");
					case FOR_EACH: return name.startsWith("forEach");
					case FILTER: return name.equals("filter");
					case MAP: return name.equals("map");
					case FLAT_MAP: return name.equals("flatMap");
					case COLLECT: return name.equals("collect");
					case REMOVE_IF: return name.equals("removeIf");
					case IF_PRESENT: return name.equals("ifPresent");
					case IF_PRESENT_OR_ELSE: return name.equals("ifPresentOrElse");
					case ITERATOR: return name.equals("iterator");
					case NEXT: return name.equals("next");
					default: return false;
				}
		}
	}

	private static final Set<String> JAVA_KEYWORDS = Set.of("return", "if", "else", "for", "while", "break", "continue", "new", "this", "do", "switch", "case",
			"try", "catch", "finally", "throw", "final", "static", "var", "instanceof", "synchronized", "assert", "default");
	private static final Set<String> KOTLIN_KEYWORDS = Set.of("return", "if", "else", "for", "while", "break", "continue", "this", "do", "when",
			"try", "throw", "val", "var", "fun", "in", "is", "as", "object");
	private static final Set<String> PYTHON_KEYWORDS = Set.of("return", "if", "elif", "else", "for", "while", "break", "continue", "self",
			"try", "except", "finally", "raise", "in", "is", "not", "and", "or", "as", "await", "async", "yield", "lambda", "with", "del", "assert", "pass");
	private static final Set<String> TYPESCRIPT_KEYWORDS = Set.of("return", "if", "else", "for", "while", "break", "continue", "new", "this", "do", "switch", "case",
			"try", "catch", "finally", "throw", "var", "let", "const", "instanceof", "typeof", "await", "yield", "in", "function", "delete", "void", "default");
	private static final Set<String> CSHARP_KEYWORDS = Set.of("return", "if", "else", "for", "foreach", "while", "break", "continue", "new", "this", "do", "switch", "case",
			"try", "catch", "finally", "throw", "var", "const", "static", "readonly", "is", "as", "in", "out", "ref", "await", "using", "lock", "default");
	private static final Set<String> RUST_KEYWORDS = Set.of("return", "if", "else", "for", "while", "break", "continue", "self", "let", "mut", "match", "loop",
			"in", "as", "await", "ref", "fn", "move");

	/** Whether the word is a keyword of the statements of this language, which is neither a name nor a literal. */
	public boolean isKeyword(String word) {
		switch(this) {
			case JAVA: return JAVA_KEYWORDS.contains(word);
			case KOTLIN: return KOTLIN_KEYWORDS.contains(word);
			case PYTHON: return PYTHON_KEYWORDS.contains(word);
			case TYPESCRIPT: return TYPESCRIPT_KEYWORDS.contains(word);
			case CPP: return CppFileProcessor.KEYWORDS.contains(word) && !word.equals(NULL) && !word.equals(TRUE) && !word.equals(FALSE);
			case CSHARP: return CSHARP_KEYWORDS.contains(word);
			case RUST: return RUST_KEYWORDS.contains(word);
			default: return false;
		}
	}

	/** Whether the lambdas of this language have no arrow to find in the code: Python lambda x: ..., C++ [](auto x) {...}, Rust |x| ... */
	public boolean lambdaWithoutArrow() {
		return this == PYTHON || this == CPP || this == RUST;
	}

	/** Whether a call name starts or continues a collection pipeline (Java stream, C# LINQ). */
	public boolean isStreamAPIName(String name) {
		return isStreamOperation(name, StreamOperation.STREAM) || isStreamOperation(name, StreamOperation.FILTER) ||
				isStreamOperation(name, StreamOperation.FOR_EACH) || isStreamOperation(name, StreamOperation.COLLECT) ||
				isStreamOperation(name, StreamOperation.MAP) || isStreamOperation(name, StreamOperation.FLAT_MAP) ||
				isStreamOperation(name, StreamOperation.REMOVE_IF) || isStreamOperation(name, StreamOperation.IF_PRESENT) ||
				isStreamOperation(name, StreamOperation.IF_PRESENT_OR_ELSE);
	}

	//the comparison operators with the operator of the inverse comparison, i.e., x == y -> x != y, where the Python operators have no space in the model
	private static final Map<String, String> INVERSE_COMPARISONS = Map.ofEntries(
			Map.entry("==", "!="), Map.entry("!=", "=="),
			Map.entry("===", "!=="), Map.entry("!==", "==="),
			Map.entry("<", ">="), Map.entry(">=", "<"),
			Map.entry(">", "<="), Map.entry("<=", ">"),
			Map.entry("is", "isnot"), Map.entry("isnot", "is"),
			Map.entry("in", "notin"), Map.entry("notin", "in"));

	/**
	 * The operator of the inverse comparison, i.e., != for ==, or null if the operator is not a comparison.
	 */
	public static String inverseComparison(String operator) {
		return INVERSE_COMPARISONS.get(operator);
	}

	private static final String MEMBER_ACCESS = ".";
	private static final String POINTER_MEMBER_ACCESS = "->";
	private static final String REFERENCE = "&";
	//the predefined types of TypeScript
	public static final String TYPESCRIPT_ANY = "any";
	public static final String TYPESCRIPT_UNKNOWN = "unknown";
	public static final String TYPESCRIPT_STRING = "string";
	public static final String TYPESCRIPT_NUMBER = "number";
	public static final String TYPESCRIPT_OBJECT = "object";
	//the base type of all C# types
	public static final String CSHARP_OBJECT = "object";
	//the operator returning early the error of a Rust expression, i.e., self.flush()?;
	public static final String RUST_TRY = "?";
	//the operator waiting for the result of an async call, i.e., asyncify(task).await
	public static final String RUST_AWAIT = ".await";
	//the Rust let that declares no variable, but only states that its value is the unit value, i.e., let () = tester.run(code)?;
	public static final String RUST_UNIT_LET = "let () = ";
	//the Rust condition handling only the error of its value, i.e., if let Err(e) = task_repo::set_bookmark(id, &bookmark)
	public static final String RUST_LET_ERROR = "let Err(";
	//the Rust let of a statement or condition, i.e., if let Some(previous) = out.insert(name, value)
	public static final String RUST_LET = "let ";
	//the path of an enum variant or associated item, i.e., KeyCode::Backspace
	public static final String RUST_PATH_SEPARATOR = "::";
	private static final String MUTABLE_REFERENCE = "&mut ";
	//the macro of the Rust standard library that selects code by configuration, i.e., cfg_select! { unix => { … } _ => { … } }
	public static final String CFG_SELECT = "cfg_select";

	/**
	 * The value that a Rust argument is a reference to, i.e., dequeued of &mut dequeued and &dequeued, or the argument itself.
	 */
	public String referencedValue(String argument) {
		if(this != RUST || !argument.startsWith(REFERENCE)) {
			return argument;
		}
		return argument.substring(argument.startsWith(MUTABLE_REFERENCE) ? MUTABLE_REFERENCE.length() : REFERENCE.length());
	}

	//the expression is an access to the member with the given name, i.e., it.enc, and it->enc in C/C++
	public boolean isAccessToMember(String expression, String memberName) {
		return expression.endsWith(MEMBER_ACCESS + memberName) || (this == CPP && expression.endsWith(POINTER_MEMBER_ACCESS + memberName));
	}
}
