package extension.base.lang.rust.tt;

/** Whether an identifier is plain, raw (r#ident) or a forced keyword (k#ident); ported from rust-analyzer crates/tt/src/leaf_types.rs (MIT OR Apache-2.0). */
public enum IdentKind {
	NORMAL(""), RAW("r#"), FORCED_KEYWORD("k#");

	private final String prefix;

	IdentKind(String prefix) {
		this.prefix = prefix;
	}

	/** The prefix of the identifier: "", "r#" or "k#". */
	public String prefix() {
		return prefix;
	}

	/** The kind of an identifier from its text, i.e., RAW for r#type. */
	public static IdentKind ofText(String text) {
		if(text.startsWith("r#")) {
			return RAW;
		}
		if(text.startsWith("k#")) {
			return FORCED_KEYWORD;
		}
		return NORMAL;
	}

	/** The text without the prefix of the kind, i.e., type for r#type. */
	public static String stripPrefix(String text) {
		return ofText(text) == NORMAL ? text : text.substring(2);
	}
}
