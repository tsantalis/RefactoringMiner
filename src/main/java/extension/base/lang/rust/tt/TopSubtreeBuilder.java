package extension.base.lang.rust.tt;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a top subtree token by token, opening and closing the nested subtrees. Ported from rust-analyzer
 * crates/tt/src/storage.rs (MIT OR Apache-2.0), without the frequencies of spans and symbols of its compressed encoding.
 */
public final class TopSubtreeBuilder {
	/** A state of the builder to go back to. */
	public record RestorePoint(int unclosedSubtreeIndicesLength, int tokenTreesLength) {
	}

	private final List<Integer> unclosedSubtreeIndices = new ArrayList<>();
	private final List<TokenTree> tokenTrees = new ArrayList<>();
	/** The index of the subtree closed last, -1 if none. */
	private int lastClosedSubtree = -1;

	public TopSubtreeBuilder(Delimiter topDelimiter) {
		tokenTrees.add(new Subtree(topDelimiter, 0));
	}

	/** Opens a subtree, whose children are pushed until it is closed. */
	public void open(DelimiterKind delimiterKind, Span openSpan) {
		unclosedSubtreeIndices.add(tokenTrees.size());
		//the len is set when the subtree is closed
		tokenTrees.add(new Subtree(new Delimiter(openSpan, openSpan, delimiterKind), 0));
	}

	/** Closes the last open subtree. */
	public void close(Span closeSpan) {
		if(unclosedSubtreeIndices.isEmpty()) {
			throw new IllegalStateException("attempt to close a `tt::Subtree` when none is open");
		}
		int lastUnclosedIndex = unclosedSubtreeIndices.remove(unclosedSubtreeIndices.size() - 1);
		Subtree subtree = (Subtree)tokenTrees.get(lastUnclosedIndex);
		Delimiter delimiter = subtree.delimiter();
		tokenTrees.set(lastUnclosedIndex, new Subtree(new Delimiter(delimiter.open(), closeSpan, delimiter.kind()), tokenTrees.size() - lastUnclosedIndex - 1));
		lastClosedSubtree = lastUnclosedIndex;
	}

	/** Removes the subtree closed last (keeping its children) if its delimiters are invisible; only once after a close. */
	public void removeLastSubtreeIfInvisible() {
		if(lastClosedSubtree < 0) {
			return;
		}
		if(tokenTrees.get(lastClosedSubtree) instanceof Subtree subtree && subtree.delimiter().kind() == DelimiterKind.INVISIBLE) {
			tokenTrees.remove(lastClosedSubtree);
		}
		lastClosedSubtree = -1;
	}

	public void push(Leaf leaf) {
		tokenTrees.add(leaf);
	}

	public void extend(Iterable<? extends Leaf> leaves) {
		for(Leaf leaf : leaves) {
			push(leaf);
		}
	}

	/** Adds the token trees, which are complete (a subtree with all its children). */
	public void extendWithTt(TokenTreesView tt) {
		tokenTrees.addAll(tt.flatTokens());
	}

	/** Like extendWithTt, but the last token is not joint with what comes after it. */
	public void extendWithTtAlone(TokenTreesView tt) {
		extendWithTt(tt);
		if(!tt.isEmpty() && tokenTrees.get(tokenTrees.size() - 1) instanceof Punct punct) {
			tokenTrees.set(tokenTrees.size() - 1, punct.withSpacing(Spacing.ALONE));
		}
	}

	/** The kinds of the open subtrees, the innermost first. */
	public List<DelimiterKind> expectedDelimiters() {
		List<DelimiterKind> result = new ArrayList<>();
		for(int i = unclosedSubtreeIndices.size() - 1; i >= 0; i--) {
			result.add(((Subtree)tokenTrees.get(unclosedSubtreeIndices.get(i))).delimiter().kind());
		}
		return result;
	}

	/** Builds the top subtree, or its only child if the child is a subtree holding everything. */
	public TopSubtree buildSkipTopSubtree() {
		checkBalanced();
		int length = tokenTrees.size();
		if(length > 1 && tokenTrees.get(1) instanceof Subtree subtree && subtree.len() == length - 2) {
			return new TopSubtree(tokenTrees.subList(1, length).toArray(new TokenTree[0]));
		}
		return build();
	}

	public TopSubtree build() {
		checkBalanced();
		Subtree top = (Subtree)tokenTrees.get(0);
		tokenTrees.set(0, new Subtree(top.delimiter(), tokenTrees.size() - 1));
		return new TopSubtree(tokenTrees.toArray(new TokenTree[0]));
	}

	private void checkBalanced() {
		if(!unclosedSubtreeIndices.isEmpty()) {
			throw new IllegalStateException("attempt to build an unbalanced `TopSubtreeBuilder`");
		}
	}

	public RestorePoint restorePoint() {
		//restoring does not play well with removing the last subtree
		lastClosedSubtree = -1;
		return new RestorePoint(unclosedSubtreeIndices.size(), tokenTrees.size());
	}

	/** Goes back to the restore point; nothing if the builder is already there or before it. */
	public void restore(RestorePoint restorePoint) {
		if(restorePoint.tokenTreesLength >= tokenTrees.size()) {
			return;
		}
		if(restorePoint.unclosedSubtreeIndicesLength < unclosedSubtreeIndices.size()) {
			unclosedSubtreeIndices.subList(restorePoint.unclosedSubtreeIndicesLength, unclosedSubtreeIndices.size()).clear();
		}
		tokenTrees.subList(restorePoint.tokenTreesLength, tokenTrees.size()).clear();
		lastClosedSubtree = -1;
	}
}
