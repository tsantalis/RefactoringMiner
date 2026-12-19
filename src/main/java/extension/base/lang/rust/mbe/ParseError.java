package extension.base.lang.rust.mbe;

/**
 * An error in the rules of a declarative macro. Ported from rust-analyzer crates/mbe/src/lib.rs (MIT OR Apache-2.0); an exception,
 * so that the parsing of the rules stops at the first error as Rust's ? does.
 */
public final class ParseError extends Exception {
	private static final long serialVersionUID = 1L;

	public enum Kind {
		UNEXPECTED_TOKEN, EXPECTED, INVALID_REPEAT, REPETITION_EMPTY_TOKEN_TREE
	}

	private final Kind kind;

	private ParseError(Kind kind, String message) {
		super(message, null, false, false);
		this.kind = kind;
	}

	static ParseError expected(String message) {
		return new ParseError(Kind.EXPECTED, message);
	}

	static ParseError unexpected(String message) {
		return new ParseError(Kind.UNEXPECTED_TOKEN, message);
	}

	static ParseError invalidRepeat() {
		return new ParseError(Kind.INVALID_REPEAT, "invalid repeat");
	}

	static ParseError repetitionEmptyTokenTree() {
		return new ParseError(Kind.REPETITION_EMPTY_TOKEN_TREE, "empty token tree in repetition");
	}

	public Kind kind() {
		return kind;
	}

	@Override
	public String toString() {
		return getMessage();
	}
}
