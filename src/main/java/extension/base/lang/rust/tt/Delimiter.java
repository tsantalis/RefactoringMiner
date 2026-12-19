package extension.base.lang.rust.tt;

/** The delimiters of a subtree, with their spans; ported from rust-analyzer crates/tt/src/leaf_types.rs (MIT OR Apache-2.0). */
public record Delimiter(Span open, Span close, DelimiterKind kind) {
	public static Delimiter invisibleSpanned(Span span) {
		return new Delimiter(span, span, DelimiterKind.INVISIBLE);
	}

	public static Delimiter invisibleDelimSpanned(DelimSpan span) {
		return new Delimiter(span.open(), span.close(), DelimiterKind.INVISIBLE);
	}

	public DelimSpan delimSpan() {
		return new DelimSpan(open, close);
	}
}
