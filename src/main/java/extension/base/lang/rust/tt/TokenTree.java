package extension.base.lang.rust.tt;

/**
 * A token tree, the input and output of macros: a leaf, or a subtree whose children follow it in the flat storage of the tree.
 * Ported from rust-analyzer crates/tt/src/lib.rs (MIT OR Apache-2.0).
 */
public sealed interface TokenTree permits Leaf, Subtree {
	/** The span of the leaf, or of the opening delimiter of the subtree. */
	Span firstSpan();
}
