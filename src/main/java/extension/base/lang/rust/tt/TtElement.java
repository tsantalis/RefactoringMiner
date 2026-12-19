package extension.base.lang.rust.tt;

/**
 * An element of an iteration over token trees: a leaf, or a subtree with an iterator over its children. Ported from
 * rust-analyzer crates/tt/src/iter.rs (MIT OR Apache-2.0).
 */
public sealed interface TtElement permits TtElement.LeafElement, TtElement.SubtreeElement {
	Span firstSpan();

	record LeafElement(Leaf leaf) implements TtElement {
		@Override
		public Span firstSpan() {
			return leaf.span();
		}
	}

	/** A subtree; iter is a new iterator over its children at each call. */
	record SubtreeElement(Subtree subtree, TokenTreesView children) implements TtElement {
		@Override
		public Span firstSpan() {
			return subtree.delimiter().open();
		}

		public TtIter iter() {
			return children.iter();
		}
	}
}
