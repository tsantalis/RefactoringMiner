package extension.base.lang.rust.tt;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * A stateful iteration over the flat token trees of a view, entering the subtrees: the source of the tokens of the parser when
 * it parses a token tree. Ported from rust-analyzer crates/tt/src/buffer.rs (MIT OR Apache-2.0).
 */
public final class Cursor {
	private final TokenTree[] tokenTrees;
	private final int origin;
	private final int len;
	/** The number of calls of advance, which is also the index of next. */
	private int advancesCount;
	private TokenTree next;
	/** The open subtrees, with their indices. */
	private final Deque<OpenSubtree> subtreesStack = new ArrayDeque<>();

	private record OpenSubtree(int index, Subtree subtree) {
	}

	Cursor(TokenTreesView origin) {
		this.tokenTrees = origin.tokenTrees;
		this.origin = origin.start;
		this.len = origin.len;
		this.next = len >= 1 ? tokenTrees[this.origin] : null;
	}

	/** Whether the cursor is at the end. */
	public boolean eof() {
		return next == null && subtreesStack.isEmpty();
	}

	/** Whether the cursor is in no subtree. */
	public boolean isRoot() {
		return subtreesStack.isEmpty();
	}

	TokenTreesView remaining() {
		return new TokenTreesView(tokenTrees, origin + advancesCount, len - advancesCount);
	}

	private boolean atEndOfLastSubtree() {
		if(subtreesStack.isEmpty()) {
			return false;
		}
		//+1 because the len of a subtree excludes the subtree itself
		OpenSubtree last = subtreesStack.peek();
		return last.index + last.subtree.len() + 1 == advancesCount;
	}

	/** Leaves the subtree whose end the cursor is at, and returns it. */
	public Subtree end() {
		if(subtreesStack.isEmpty()) {
			throw new IllegalStateException("called `Cursor::end()` without an open subtree");
		}
		if(!atEndOfLastSubtree()) {
			throw new IllegalStateException("called `Cursor::end()` without finishing a subtree");
		}
		return subtreesStack.pop().subtree;
	}

	/** The token tree at the cursor, null if the cursor is at the end of a subtree or of the view. */
	public TokenTree tokenTree() {
		if(atEndOfLastSubtree()) {
			return null;
		}
		return next;
	}

	private void advance() {
		if(advancesCount >= len) {
			return;
		}
		if(next instanceof Subtree subtree) {
			subtreesStack.push(new OpenSubtree(advancesCount, subtree));
		}
		advancesCount++;
		next = advancesCount < len ? tokenTrees[origin + advancesCount] : null;
	}

	/** Moves to the next token tree, into the subtree if the cursor is on one. */
	public void bump() {
		if(atEndOfLastSubtree()) {
			throw new IllegalStateException("called `Cursor::bump()` when at the end of a subtree");
		}
		advance();
	}

	/** Leaves the subtree if the cursor is at its end, and moves to the next token tree otherwise. */
	public void bumpOrEnd() {
		if(atEndOfLastSubtree()) {
			subtreesStack.pop();
			return;
		}
		advance();
	}

	/** The punctuation at the cursor, null if there is none. */
	public Punct punct() {
		return tokenTree() instanceof Punct punct ? punct : null;
	}

	/** The token trees passed over; the cursor must be in no subtree. */
	public TokenTreesView crossed() {
		if(!isRoot()) {
			throw new IllegalStateException("the cursor is in a subtree");
		}
		return new TokenTreesView(tokenTrees, origin, advancesCount);
	}
}
