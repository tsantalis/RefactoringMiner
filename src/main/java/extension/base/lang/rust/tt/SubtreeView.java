package extension.base.lang.rust.tt;

/**
 * A view that is one subtree with its children: ported from rust-analyzer crates/tt/src/lib.rs (MIT OR Apache-2.0).
 */
public final class SubtreeView {
	private final TokenTreesView view;

	SubtreeView(TokenTreesView view) {
		this.view = view;
	}

	/** The subtree and its children. */
	public TokenTreesView asTokenTrees() {
		return view;
	}

	public TtIter iter() {
		return tokenTrees().iter();
	}

	public Subtree topSubtree() {
		return (Subtree)view.at(0);
	}

	/** The children if the delimiters are invisible, the subtree with its children otherwise. */
	public TokenTreesView stripInvisible() {
		return topSubtree().delimiter().kind() == DelimiterKind.INVISIBLE ? tokenTrees() : view;
	}

	/** The children of the subtree. */
	public TokenTreesView tokenTrees() {
		return new TokenTreesView(view.tokenTrees, view.start + 1, view.len - 1);
	}

	@Override
	public String toString() {
		return view.toString();
	}

	public String debug() {
		return view.debug();
	}
}
