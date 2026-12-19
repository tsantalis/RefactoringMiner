package extension.base.lang.rust.tt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A token tree with a subtree at its top, which holds all the other token trees: the token tree of a macro call or definition,
 * or of an expansion. Ported from rust-analyzer crates/tt/src/storage.rs (MIT OR Apache-2.0), without its compressed
 * encoding: the token trees are an array, which the setters replace, so that the views taken before stay as they were.
 */
public final class TopSubtree {
	private TokenTree[] tokenTrees;

	TopSubtree(TokenTree[] tokenTrees) {
		this.tokenTrees = tokenTrees;
	}

	/** A subtree with invisible delimiters and no children. */
	public static TopSubtree empty(DelimSpan span) {
		return new TopSubtree(new TokenTree[] {new Subtree(Delimiter.invisibleDelimSpanned(span), 0)});
	}

	/** A subtree with invisible delimiters around the leaves. */
	public static TopSubtree invisibleFromLeaves(Span delimSpan, Leaf... leaves) {
		TokenTree[] tokenTrees = new TokenTree[leaves.length + 1];
		tokenTrees[0] = new Subtree(Delimiter.invisibleSpanned(delimSpan), leaves.length);
		System.arraycopy(leaves, 0, tokenTrees, 1, leaves.length);
		return new TopSubtree(tokenTrees);
	}

	/** A subtree with the delimiter around the token trees. */
	public static TopSubtree fromTokenTrees(Delimiter delimiter, TokenTreesView tokenTrees) {
		TopSubtreeBuilder builder = new TopSubtreeBuilder(delimiter);
		builder.extendWithTt(tokenTrees);
		return builder.build();
	}

	/** The token trees in the order of the flat storage, the top subtree first. */
	public static TopSubtree fromSerialized(List<TokenTree> tokenTrees) {
		return new TopSubtree(tokenTrees.toArray(new TokenTree[0]));
	}

	public static TopSubtree fromSubtree(SubtreeView subtree) {
		TopSubtreeBuilder builder = new TopSubtreeBuilder(subtree.topSubtree().delimiter());
		builder.extendWithTt(subtree.tokenTrees());
		return builder.build();
	}

	public SubtreeView view() {
		return new SubtreeView(new TokenTreesView(tokenTrees, 0, tokenTrees.length));
	}

	/** An iterator over the children of the top subtree. */
	public TtIter iter() {
		return view().iter();
	}

	public Subtree topSubtree() {
		return (Subtree)tokenTrees[0];
	}

	public void setTopSubtreeDelimiterKind(DelimiterKind kind) {
		Delimiter delimiter = topSubtree().delimiter();
		setTop(new Delimiter(delimiter.open(), delimiter.close(), kind));
	}

	public void setTopSubtreeDelimiterSpan(DelimSpan span) {
		setTop(new Delimiter(span.open(), span.close(), topSubtree().delimiter().kind()));
	}

	private void setTop(Delimiter delimiter) {
		TokenTree[] copy = tokenTrees.clone();
		copy[0] = new Subtree(delimiter, topSubtree().len());
		tokenTrees = copy;
	}

	/** Replaces the leaf at the index of the flat storage. */
	public void setToken(int index, Leaf leaf) {
		if(!(tokenTrees[index] instanceof Leaf)) {
			throw new IllegalArgumentException("cannot change a subtree to a leaf");
		}
		TokenTree[] copy = tokenTrees.clone();
		copy[index] = leaf;
		tokenTrees = copy;
	}

	/** Replaces the token trees by others in the order of the flat storage, the top subtree first (transform_tt). */
	void replaceAll(List<TokenTree> serialized) {
		tokenTrees = serialized.toArray(new TokenTree[0]);
	}

	/** The children of the top subtree. */
	public TokenTreesView tokenTrees() {
		return view().tokenTrees();
	}

	/** The top subtree and its children. */
	public TokenTreesView asTokenTrees() {
		return view().asTokenTrees();
	}

	/** The token trees in the order of the flat storage, the top subtree first. */
	public List<TokenTree> serialized() {
		return new ArrayList<>(Arrays.asList(tokenTrees));
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof TopSubtree && Arrays.equals(tokenTrees, ((TopSubtree)o).tokenTrees);
	}

	@Override
	public int hashCode() {
		return Arrays.hashCode(tokenTrees);
	}

	@Override
	public String toString() {
		return view().toString();
	}

	public String debug() {
		return view().debug();
	}
}
