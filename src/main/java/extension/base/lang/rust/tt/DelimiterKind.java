package extension.base.lang.rust.tt;

/** The kind of delimiter of a subtree; an invisible delimiter groups the tokens of a metavariable in an expansion; ported from rust-analyzer crates/tt/src/leaf_types.rs (MIT OR Apache-2.0). */
public enum DelimiterKind {
	PARENTHESIS("(", ")", "()"), BRACE("{", "}", "{}"), BRACKET("[", "]", "[]"), INVISIBLE("", "", "$$");

	private final String open;
	private final String close;
	private final String debugView;

	DelimiterKind(String open, String close, String debugView) {
		this.open = open;
		this.close = close;
		this.debugView = debugView;
	}

	public String open() {
		return open;
	}

	public String close() {
		return close;
	}

	/** The form of the dumps: () {} [] or $$. */
	public String debugView() {
		return debugView;
	}
}
