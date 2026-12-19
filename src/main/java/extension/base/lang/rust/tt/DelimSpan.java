package extension.base.lang.rust.tt;

/** The spans of the opening and closing delimiters of a subtree; ported from rust-analyzer crates/tt/src/leaf_types.rs (MIT OR Apache-2.0). */
public record DelimSpan(Span open, Span close) {
	public static DelimSpan fromSingle(Span span) {
		return new DelimSpan(span, span);
	}

	public static DelimSpan fromPair(Span open, Span close) {
		return new DelimSpan(open, close);
	}
}
