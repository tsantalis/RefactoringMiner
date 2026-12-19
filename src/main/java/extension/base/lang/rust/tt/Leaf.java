package extension.base.lang.rust.tt;

/** A token of a token tree: a literal, a punctuation character or an identifier (keywords and lifetimes' names included); ported from rust-analyzer crates/tt/src/leaf_types.rs (MIT OR Apache-2.0). */
public sealed interface Leaf extends TokenTree permits Literal, Punct, Ident {
	Span span();

	@Override
	default Span firstSpan() {
		return span();
	}

	/** The text of an identifier or a literal (with its suffix), null for a punctuation. */
	default String symbol() {
		return null;
	}

	/** The form of print_debug: LITERAL Str abc 1:Root[0000, 0]@0..5#ROOT2024, PUNCT   ; [alone] …, IDENT   foo …. */
	String debug();
}
