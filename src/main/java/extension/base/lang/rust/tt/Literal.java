package extension.base.lang.rust.tt;

/**
 * A literal: its text without quotes and prefix (escapes kept) followed by its suffix, the length of the suffix, its kind and
 * its span; ported from rust-analyzer crates/tt/src/leaf_types.rs (MIT OR Apache-2.0), with literal_from_lexer and literal_from_str.
 */
public record Literal(String textAndSuffix, Span span, LitKind kind, int suffixLength) implements Leaf {

	public static Literal of(String text, Span span, LitKind kind, String suffix) {
		return new Literal(text + suffix, span, kind, suffix.length());
	}

	public static Literal noSuffix(String text, Span span, LitKind kind) {
		return new Literal(text, span, kind, 0);
	}

	public String text() {
		return textAndSuffix.substring(0, textAndSuffix.length() - suffixLength);
	}

	public String suffix() {
		return textAndSuffix.substring(textAndSuffix.length() - suffixLength);
	}

	@Override
	public String symbol() {
		return textAndSuffix;
	}

	/** The literal as written: quotes, prefix and # put back around the text, then the suffix. */
	@Override
	public String toString() {
		String text = text();
		String result;
		switch(kind.tag()) {
		case BYTE: result = "b'" + text + "'"; break;
		case CHAR: result = "'" + text + "'"; break;
		case STR: result = "\"" + text + "\""; break;
		case BYTE_STR: result = "b\"" + text + "\""; break;
		case C_STR: result = "c\"" + text + "\""; break;
		case STR_RAW: result = raw("r", text); break;
		case BYTE_STR_RAW: result = raw("br", text); break;
		case C_STR_RAW: result = raw("cr", text); break;
		default: result = text; break;
		}
		return result + suffix();
	}

	private String raw(String prefix, String text) {
		String hashes = "#".repeat(kind.hashes());
		return prefix + hashes + "\"" + text + "\"" + hashes;
	}

	@Override
	public String debug() {
		return "LITERAL " + kind + " " + textAndSuffix + " " + span;
	}
}
