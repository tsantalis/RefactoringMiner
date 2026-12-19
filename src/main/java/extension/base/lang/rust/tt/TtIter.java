package extension.base.lang.rust.tt;

import java.util.ArrayList;
import java.util.List;

/**
 * An iterator over the token trees of a view, a subtree being one element with its children: the "parser" of token trees used
 * to read the definitions of declarative macros. Ported from rust-analyzer crates/tt/src/iter.rs (MIT OR Apache-2.0). The
 * expect methods return null where rust-analyzer returns Err(()), and, as there, consume the element they read even then.
 */
public final class TtIter {
	/** A position of an iterator, to get the token trees read since it. */
	public static final class Savepoint {
		private final TokenTreesView remaining;

		private Savepoint(TokenTreesView remaining) {
			this.remaining = remaining;
		}

		/** The token trees that remained at the savepoint. */
		public TokenTreesView remaining() {
			return remaining;
		}
	}

	private final TokenTree[] tokenTrees;
	private int start;
	private int len;

	TtIter(TokenTreesView view) {
		this.tokenTrees = view.tokenTrees;
		this.start = view.start;
		this.len = view.len;
	}

	/** An iterator at the same position, which advances on its own (rust-analyzer's clone). */
	public TtIter copy() {
		return new TtIter(remaining());
	}

	/** The next element, null at the end. */
	public TtElement next() {
		if(len == 0) {
			return null;
		}
		TokenTree tt = tokenTrees[start];
		if(tt instanceof Subtree subtree) {
			TokenTreesView children = new TokenTreesView(tokenTrees, start + 1, subtree.len());
			start += 1 + subtree.len();
			len -= 1 + subtree.len();
			return new TtElement.SubtreeElement(subtree, children);
		}
		start++;
		len--;
		return new TtElement.LeafElement((Leaf)tt);
	}

	/** The last element, after reading all elements (Iterator::last); null if there is none. */
	public TtElement last() {
		TtElement last = null;
		TtElement tt;
		while((tt = next()) != null) {
			last = tt;
		}
		return last;
	}

	/** The next element without reading it, null at the end. */
	public TtElement peek() {
		if(len == 0) {
			return null;
		}
		TokenTree tt = tokenTrees[start];
		if(tt instanceof Subtree subtree) {
			return new TtElement.SubtreeElement(subtree, new TokenTreesView(tokenTrees, start + 1, subtree.len()));
		}
		return new TtElement.LeafElement((Leaf)tt);
	}

	public boolean isEmpty() {
		return len == 0;
	}

	/** The span of the next element, null at the end. */
	public Span nextSpan() {
		TtElement next = peek();
		return next == null ? null : next.firstSpan();
	}

	/** The token trees not read yet. */
	public TokenTreesView remaining() {
		return new TokenTreesView(tokenTrees, start, len);
	}

	/** Moves the iterator to the position of the cursor; the position counts flat token trees (a subtree is 1 + its children). */
	public void flatAdvanceTo(Cursor upTo) {
		TokenTreesView remaining = upTo.remaining();
		start = remaining.start;
		len = remaining.len;
	}

	public Savepoint savepoint() {
		return new Savepoint(remaining());
	}

	/** The token trees read since the savepoint. */
	public TokenTreesView fromSavepoint(Savepoint savepoint) {
		return new TokenTreesView(tokenTrees, savepoint.remaining.start, savepoint.remaining.len - len);
	}

	/** The next element as a view (a subtree with its children), null at the end. */
	public TokenTreesView nextAsView() {
		Savepoint savepoint = savepoint();
		if(next() == null) {
			return null;
		}
		return fromSavepoint(savepoint);
	}

	public boolean expectChar(char ch) {
		return next() instanceof TtElement.LeafElement leaf && leaf.leaf() instanceof Punct punct && punct.ch() == ch;
	}

	public boolean expectAnyChar(char... chars) {
		if(next() instanceof TtElement.LeafElement leaf && leaf.leaf() instanceof Punct punct) {
			for(char ch : chars) {
				if(punct.ch() == ch) {
					return true;
				}
			}
		}
		return false;
	}

	public TtElement.SubtreeElement expectSubtree() {
		return next() instanceof TtElement.SubtreeElement subtree ? subtree : null;
	}

	public Leaf expectLeaf() {
		return next() instanceof TtElement.LeafElement leaf ? leaf.leaf() : null;
	}

	public boolean expectDollar() {
		return expectLeaf() instanceof Punct punct && punct.ch() == '$';
	}

	public boolean expectComma() {
		return expectLeaf() instanceof Punct punct && punct.ch() == ',';
	}

	/** An identifier other than _. */
	public Ident expectIdent() {
		return expectLeaf() instanceof Ident ident && !ident.sym().equals("_") ? ident : null;
	}

	public Ident expectIdentOrUnderscore() {
		return expectLeaf() instanceof Ident ident ? ident : null;
	}

	/** A literal, or the identifier true or false. */
	public Leaf expectLiteral() {
		Leaf leaf = expectLeaf();
		if(leaf instanceof Literal) {
			return leaf;
		}
		if(leaf instanceof Ident ident && (ident.sym().equals("true") || ident.sym().equals("false"))) {
			return leaf;
		}
		return null;
	}

	public Punct expectSinglePunct() {
		return expectLeaf() instanceof Punct punct ? punct : null;
	}

	/**
	 * The punctuations that can be glued into one token from here (at most 3), i.e., the three of ..= or the two of ::, null if
	 * the next element is not a punctuation. It may give a single quote, which is part of a lifetime in macro definitions.
	 */
	public List<Punct> expectGluedPunct() {
		if(!(next() instanceof TtElement.LeafElement leaf && leaf.leaf() instanceof Punct first)) {
			return null;
		}
		List<Punct> result = new ArrayList<>(Tt.MAX_GLUED_PUNCT_LEN);
		if(first.spacing() == Spacing.ALONE) {
			result.add(first);
			return result;
		}
		TokenTree peek1 = len >= 1 ? tokenTrees[start] : null;
		TokenTree peek2 = len >= 2 ? tokenTrees[start + 1] : null;
		Punct second;
		Punct third = null;
		if(peek1 instanceof Punct p2 && peek2 instanceof Punct p3 && p2.spacing() == Spacing.JOINT) {
			second = p2;
			third = p3;
		}
		else if(peek1 instanceof Punct p2) {
			second = p2;
		}
		else {
			result.add(first);
			return result;
		}
		char c1 = first.ch(), c2 = second.ch();
		char c3 = third == null ? 0 : third.ch();
		if((c1 == '.' && c2 == '.' && (c3 == '.' || c3 == '=')) || (c1 == '<' && c2 == '<' && c3 == '=') || (c1 == '>' && c2 == '>' && c3 == '=')) {
			next();
			next();
			result.add(first);
			result.add(second);
			result.add(third);
		}
		else if((c2 == '=' && "-!*/&%^+<=>|".indexOf(c1) >= 0) || (c2 == '>' && (c1 == '-' || c1 == '=' || c1 == '>')) ||
				(c1 == '<' && c2 == '-') || (c1 == ':' && c2 == ':') || (c1 == '.' && c2 == '.') || (c1 == '&' && c2 == '&') ||
				(c1 == '<' && c2 == '<') || (c1 == '|' && c2 == '|')) {
			next();
			result.add(first);
			result.add(second);
		}
		else {
			result.add(first);
		}
		return result;
	}

	@Override
	public String toString() {
		return "TtIter { remaining: " + remaining().debug() + " }";
	}
}
