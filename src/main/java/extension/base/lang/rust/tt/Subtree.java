package extension.base.lang.rust.tt;

/**
 * A delimited group of token trees, which are the len token trees that follow it in the flat storage (not counting itself,
 * nested subtrees and their children included). Ported from rust-analyzer crates/tt/src/lib.rs (MIT OR Apache-2.0).
 */
public record Subtree(Delimiter delimiter, int len) implements TokenTree {
	@Override
	public Span firstSpan() {
		return delimiter.open();
	}
}
