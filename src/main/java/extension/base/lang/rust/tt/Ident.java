package extension.base.lang.rust.tt;

/** An identifier or a keyword, without its r# or k# prefix, which is its kind; ported from rust-analyzer crates/tt/src/leaf_types.rs (MIT OR Apache-2.0). */
public record Ident(String sym, Span span, IdentKind kind) implements Leaf {
	/** The identifier of a text, i.e., the raw identifier type for r#type. */
	public static Ident of(String text, Span span) {
		return new Ident(IdentKind.stripPrefix(text), span, IdentKind.ofText(text));
	}

	@Override
	public String symbol() {
		return sym;
	}

	@Override
	public String toString() {
		return kind.prefix() + sym;
	}

	@Override
	public String debug() {
		return "IDENT   " + kind.prefix() + sym + " " + span;
	}
}
