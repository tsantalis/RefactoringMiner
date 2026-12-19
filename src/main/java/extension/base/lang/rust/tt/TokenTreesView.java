package extension.base.lang.rust.tt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * A sequence of token trees: len token trees from the index start of a flat storage, in which a subtree is followed by its
 * children. Ported from rust-analyzer crates/tt/src/lib.rs (MIT OR Apache-2.0); rust-analyzer stores the token trees in a
 * compressed buffer (storage.rs), and here they are an array.
 */
public final class TokenTreesView {
	private static final TokenTree[] NONE = new TokenTree[0];
	private static final TokenTreesView EMPTY = new TokenTreesView(NONE, 0, 0);

	final TokenTree[] tokenTrees;
	final int start;
	final int len;

	TokenTreesView(TokenTree[] tokenTrees, int start, int len) {
		this.tokenTrees = tokenTrees;
		this.start = start;
		this.len = len;
	}

	public static TokenTreesView empty() {
		return EMPTY;
	}

	public TtIter iter() {
		return new TtIter(this);
	}

	public Cursor cursor() {
		return new Cursor(this);
	}

	/** The number of token trees, the children of the subtrees included. */
	public int len() {
		return len;
	}

	public boolean isEmpty() {
		return len == 0;
	}

	/** The view as a subtree, if it is one subtree with its children, null otherwise. */
	public SubtreeView tryIntoSubtree() {
		if(len > 0 && tokenTrees[start] instanceof Subtree subtree && subtree.len() == len - 1) {
			return new SubtreeView(this);
		}
		return null;
	}

	/** The children of the view if it is one subtree with invisible delimiters, the view otherwise. */
	public TokenTreesView stripInvisible() {
		SubtreeView subtree = tryIntoSubtree();
		return subtree != null ? subtree.stripInvisible() : this;
	}

	/**
	 * The parts of the view between the elements for which splitFn is true (the elements excluded); the view gives one part
	 * at least, and an element at the end gives an empty part after it.
	 */
	public List<TokenTreesView> split(Predicate<TtElement> splitFn) {
		List<TokenTreesView> result = new ArrayList<>();
		TtIter subtreeIter = iter();
		boolean needToYieldEvenIfEmpty = true;
		while(true) {
			if(subtreeIter.isEmpty() && !needToYieldEvenIfEmpty) {
				return result;
			}
			needToYieldEvenIfEmpty = false;
			TtIter.Savepoint savepoint = subtreeIter.savepoint();
			TokenTreesView part = subtreeIter.fromSavepoint(savepoint);
			TtElement tt;
			while((tt = subtreeIter.next()) != null) {
				if(splitFn.test(tt)) {
					needToYieldEvenIfEmpty = true;
					break;
				}
				part = subtreeIter.fromSavepoint(savepoint);
			}
			result.add(part);
		}
	}

	/** The span of the first token tree, null if the view is empty. */
	public Span firstSpan() {
		return len == 0 ? null : tokenTrees[start].firstSpan();
	}

	/** The span of the last token, or of the closing delimiter of the last subtree if it is empty; null if the view is empty. */
	public Span lastSpan() {
		TtIter iter = iter();
		while(true) {
			TtElement last = iter.last();
			if(last == null) {
				return null;
			}
			if(last instanceof TtElement.LeafElement leaf) {
				return leaf.leaf().span();
			}
			TtElement.SubtreeElement subtree = (TtElement.SubtreeElement)last;
			if(subtree.subtree().len() == 0) {
				return subtree.subtree().delimiter().close();
			}
			iter = subtree.iter();
		}
	}

	/** The token trees in the order of the flat storage: a subtree, then its children. */
	public List<TokenTree> flatTokens() {
		return Arrays.asList(tokenTrees).subList(start, start + len);
	}

	TokenTree at(int index) {
		return tokenTrees[start + index];
	}

	/**
	 * The text of the tokens, as rust-analyzer's Display: delimiters around the subtrees, a space between two token trees
	 * unless the first is a joint punctuation.
	 */
	@Override
	public String toString() {
		StringBuilder sb = new StringBuilder();
		display(sb, iter());
		return sb.toString();
	}

	private static void display(StringBuilder sb, TtIter iter) {
		boolean needsSpace = false;
		TtElement child;
		while((child = iter.next()) != null) {
			if(needsSpace) {
				sb.append(' ');
			}
			needsSpace = true;
			if(child instanceof TtElement.LeafElement leaf) {
				if(leaf.leaf() instanceof Punct punct) {
					needsSpace = punct.spacing() == Spacing.ALONE;
				}
				sb.append(leaf.leaf());
			}
			else {
				TtElement.SubtreeElement subtree = (TtElement.SubtreeElement)child;
				DelimiterKind kind = subtree.subtree().delimiter().kind();
				sb.append(kind.open());
				display(sb, subtree.iter());
				sb.append(kind.close());
			}
		}
	}

	/** The dump of the token trees, as rust-analyzer's Debug: one line per token tree, the children indented by two spaces. */
	public String debug() {
		StringBuilder sb = new StringBuilder();
		TtIter iter = iter();
		TtElement tt;
		while((tt = iter.next()) != null) {
			debugToken(sb, 0, tt);
			if(!iter.isEmpty()) {
				sb.append('\n');
			}
		}
		return sb.toString();
	}

	private static void debugToken(StringBuilder sb, int level, TtElement tt) {
		sb.append(" ".repeat(level * 2));
		if(tt instanceof TtElement.LeafElement leaf) {
			sb.append(leaf.leaf().debug());
		}
		else {
			TtElement.SubtreeElement subtree = (TtElement.SubtreeElement)tt;
			Delimiter delimiter = subtree.subtree().delimiter();
			sb.append("SUBTREE ").append(delimiter.kind().debugView()).append(' ').append(delimiter.open()).append(' ').append(delimiter.close());
			TtIter children = subtree.iter();
			TtElement child;
			while((child = children.next()) != null) {
				sb.append('\n');
				debugToken(sb, level + 1, child);
			}
		}
	}
}
