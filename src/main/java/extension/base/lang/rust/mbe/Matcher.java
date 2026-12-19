package extension.base.lang.rust.mbe;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import extension.base.lang.rust.PrefixEntryPoint;
import extension.base.lang.rust.mbe.Bindings.Binding;
import extension.base.lang.rust.mbe.Bindings.Fragment;
import extension.base.lang.rust.mbe.Bindings.TokensOrigin;
import extension.base.lang.rust.mbe.MetaTemplate.IdentOp;
import extension.base.lang.rust.mbe.MetaTemplate.LiteralOp;
import extension.base.lang.rust.mbe.MetaTemplate.MetaVarKind;
import extension.base.lang.rust.mbe.MetaTemplate.Op;
import extension.base.lang.rust.mbe.MetaTemplate.PunctOp;
import extension.base.lang.rust.mbe.MetaTemplate.Repeat;
import extension.base.lang.rust.mbe.MetaTemplate.RepeatKind;
import extension.base.lang.rust.mbe.MetaTemplate.Separator;
import extension.base.lang.rust.mbe.MetaTemplate.SubtreeOp;
import extension.base.lang.rust.mbe.MetaTemplate.Var;
import extension.base.lang.rust.tt.DelimSpan;
import extension.base.lang.rust.tt.Delimiter;
import extension.base.lang.rust.tt.DelimiterKind;
import extension.base.lang.rust.tt.Ident;
import extension.base.lang.rust.tt.IdentKind;
import extension.base.lang.rust.tt.Leaf;
import extension.base.lang.rust.tt.Literal;
import extension.base.lang.rust.tt.Punct;
import extension.base.lang.rust.tt.Span;
import extension.base.lang.rust.tt.TopSubtree;
import extension.base.lang.rust.tt.TtElement;
import extension.base.lang.rust.tt.TtElement.LeafElement;
import extension.base.lang.rust.tt.TtElement.SubtreeElement;
import extension.base.lang.rust.tt.TtIter;

/**
 * The matcher of a pattern with the input of a macro call: an NFA-based parser ported from rustc's macro_parser.rs, which keeps
 * the positions ("dots") in the pattern that are consistent with the input read so far, and calls the Rust parser for the
 * fragments ($e:expr). Ported from rust-analyzer crates/mbe/src/expander/matcher.rs (MIT OR Apache-2.0); see there for the
 * algorithm.
 */
final class Matcher {
	private Matcher() {
	}

	static final class Match {
		Bindings bindings = new Bindings();
		/** The first error; the others are counted to compare matches. */
		ExpandError err;
		int errCount;
		/** How many top-level token trees were left to match. */
		int unmatchedTts;
		/** The number of bound variables. */
		int boundCount;

		void addErr(ExpandError error) {
			if(err == null) {
				err = error;
			}
			errCount++;
		}
	}

	static Match match(MetaTemplate pattern, TopSubtree input) {
		Match result = matchLoop(pattern, input);
		result.boundCount = count(result.bindings.inner.values());
		return result;
	}

	private static int count(Iterable<Binding> bindings) {
		int count = 0;
		for(Binding binding : bindings) {
			count += binding instanceof Bindings.Nested nested ? count(nested.bindings()) : 1;
		}
		return count;
	}

	// the bindings builder: the bindings of the threads, which share their prefixes

	private sealed interface BindingKind {
	}

	private record EmptyKind(String name) implements BindingKind {
	}

	private record OptionalKind(String name) implements BindingKind {
	}

	private record FragmentKind(String name, Fragment fragment) implements BindingKind {
	}

	private record MissingKind(String name, MetaVarKind kind) implements BindingKind {
	}

	private record NestedKind(int idx, int nestedIdx) implements BindingKind {
	}

	/** An element of a bindings list: a value, or the first len elements of another list. */
	private record Link<T>(T value, int parentIdx, int parentLen) {
		static <T> Link<T> node(T value) {
			return new Link<>(value, -1, 0);
		}

		boolean isParent() {
			return parentIdx >= 0;
		}
	}

	/** The index of the bindings of a thread in the nodes, and of the bindings of its finished rounds in the nested. */
	private record BindingsIdx(int nodes, int nested) {
	}

	private static final class BindingsBuilder {
		final List<List<Link<BindingKind>>> nodes = new ArrayList<>();
		final List<List<Link<Integer>>> nested = new ArrayList<>();

		BindingsIdx alloc() {
			int idx = nodes.size();
			nodes.add(new ArrayList<>());
			int nidx = nested.size();
			nested.add(new ArrayList<>());
			return new BindingsIdx(idx, nidx);
		}

		BindingsIdx copy(BindingsIdx bindings) {
			int idx = copyParent(bindings.nodes, nodes);
			int nidx = copyParent(bindings.nested, nested);
			return new BindingsIdx(idx, nidx);
		}

		private static <T> int copyParent(int idx, List<List<Link<T>>> target) {
			int newIdx = target.size();
			int len = target.get(idx).size();
			if(len < 4) {
				target.add(new ArrayList<>(target.get(idx)));
			}
			else {
				List<Link<T>> list = new ArrayList<>();
				list.add(new Link<>(null, idx, len));
				target.add(list);
			}
			return newIdx;
		}

		void pushEmpty(BindingsIdx idx, String var) {
			nodes.get(idx.nodes).add(Link.node(new EmptyKind(var)));
		}

		void pushOptional(BindingsIdx idx, String var) {
			nodes.get(idx.nodes).add(Link.node(new OptionalKind(var)));
		}

		void pushFragment(BindingsIdx idx, String var, Fragment fragment) {
			nodes.get(idx.nodes).add(Link.node(new FragmentKind(var, fragment)));
		}

		void pushMissing(BindingsIdx idx, String var, MetaVarKind kind) {
			nodes.get(idx.nodes).add(Link.node(new MissingKind(var, kind)));
		}

		void pushNested(BindingsIdx parent, BindingsIdx child) {
			BindingsIdx copy = copy(child);
			nodes.get(parent.nodes).add(Link.node(new NestedKind(copy.nodes, copy.nested)));
		}

		/** Finishes a round of a repetition: its bindings go to the nested, and the thread gets new bindings. */
		BindingsIdx pushDefault(BindingsIdx idx) {
			nested.get(idx.nested).add(Link.node(idx.nodes));
			int newIdx = nodes.size();
			nodes.add(new ArrayList<>());
			return new BindingsIdx(newIdx, idx.nested);
		}

		Bindings build(BindingsIdx idx) {
			return buildInner(nodes.get(idx.nodes));
		}

		private Bindings buildInner(List<Link<BindingKind>> linkNodes) {
			Bindings bindings = new Bindings();
			List<BindingKind> kinds = new ArrayList<>();
			collectNodes(linkNodes, kinds);
			for(BindingKind kind : kinds) {
				if(kind instanceof EmptyKind empty) {
					bindings.inner.put(empty.name, Bindings.EMPTY);
				}
				else if(kind instanceof OptionalKind optional) {
					bindings.inner.put(optional.name, new Bindings.FragmentBinding(Bindings.EMPTY_FRAGMENT));
				}
				else if(kind instanceof FragmentKind fragment) {
					bindings.inner.put(fragment.name, new Bindings.FragmentBinding(fragment.fragment));
				}
				else if(kind instanceof MissingKind missing) {
					bindings.inner.put(missing.name, new Bindings.Missing(missing.kind));
				}
				else {
					NestedKind nestedKind = (NestedKind)kind;
					List<Bindings> nestedBindings = new ArrayList<>();
					collectNested(nestedKind.idx, nestedKind.nestedIdx, nestedBindings);
					for(int i = 0; i < nestedBindings.size(); i++) {
						for(var entry : nestedBindings.get(i).inner.entrySet()) {
							Binding binding = bindings.inner.computeIfAbsent(entry.getKey(), k -> new Bindings.Nested(new ArrayList<>()));
							if(binding instanceof Bindings.Nested nested) {
								//empty nested bindings for the rounds before this one
								while(nested.bindings().size() < i) {
									nested.bindings().add(new Bindings.Nested(new ArrayList<>()));
								}
								nested.bindings().add(entry.getValue());
							}
						}
					}
				}
			}
			return bindings;
		}

		private void collectNestedRef(int id, int len, List<List<Link<BindingKind>>> nestedRefs) {
			List<Link<Integer>> list = nested.get(id);
			for(int i = 0; i < len && i < list.size(); i++) {
				Link<Integer> link = list.get(i);
				if(link.isParent()) {
					collectNestedRef(link.parentIdx, link.parentLen, nestedRefs);
				}
				else {
					nestedRefs.add(nodes.get(link.value));
				}
			}
		}

		private void collectNested(int idx, int nestedIdx, List<Bindings> result) {
			List<Link<BindingKind>> last = nodes.get(idx);
			List<List<Link<BindingKind>>> nestedRefs = new ArrayList<>();
			for(Link<Integer> link : nested.get(nestedIdx)) {
				if(link.isParent()) {
					collectNestedRef(link.parentIdx, link.parentLen, nestedRefs);
				}
				else {
					nestedRefs.add(nodes.get(link.value));
				}
			}
			nestedRefs.add(last);
			for(List<Link<BindingKind>> ref : nestedRefs) {
				result.add(buildInner(ref));
			}
		}

		private void collectNodesRef(int id, int len, List<BindingKind> result) {
			List<Link<BindingKind>> list = nodes.get(id);
			for(int i = 0; i < len && i < list.size(); i++) {
				Link<BindingKind> link = list.get(i);
				if(link.isParent()) {
					collectNodesRef(link.parentIdx, link.parentLen, result);
				}
				else {
					result.add(link.value);
				}
			}
		}

		private void collectNodes(List<Link<BindingKind>> linkNodes, List<BindingKind> result) {
			for(Link<BindingKind> link : linkNodes) {
				if(link.isParent()) {
					collectNodesRef(link.parentIdx, link.parentLen, result);
				}
				else {
					result.add(link.value);
				}
			}
		}
	}

	// the positions in the pattern

	/** The open or close delimiter of a subtree of the pattern, as a position of the dot. */
	private enum DelimiterPosition {
		OPEN, CLOSE
	}

	/** A dot in a list of ops, which has positions for the delimiters if they are visible. */
	private static final class OpDelimitedIter {
		final List<Op> inner;
		final Delimiter delimited;
		int idx;

		OpDelimitedIter(List<Op> inner, Delimiter delimited, int idx) {
			this.inner = inner;
			this.delimited = delimited;
			this.idx = idx;
		}

		OpDelimitedIter copy() {
			return new OpDelimitedIter(inner, delimited, idx);
		}

		private int len() {
			return inner.size() + (delimited.kind() != DelimiterKind.INVISIBLE ? 2 : 0);
		}

		boolean isEof() {
			return idx >= len();
		}

		/** An Op, a DelimiterPosition, or null at the end. */
		Object peek() {
			if(delimited.kind() == DelimiterKind.INVISIBLE) {
				return idx < inner.size() ? inner.get(idx) : null;
			}
			if(idx == 0) {
				return DelimiterPosition.OPEN;
			}
			if(idx == inner.size() + 1) {
				return DelimiterPosition.CLOSE;
			}
			return idx - 1 < inner.size() ? inner.get(idx - 1) : null;
		}

		void next() {
			idx++;
		}

		OpDelimitedIter reset() {
			return new OpDelimitedIter(inner, delimited, 0);
		}
	}

	private static OpDelimitedIter iterDelimited(MetaTemplate template, DelimSpan span) {
		return new OpDelimitedIter(template.ops, Delimiter.invisibleDelimSpanned(span), 0);
	}

	/** The iterator after the matched tokens, and the matched fragment (null for a punctuation or a separator). */
	private record MetaResult(TtIter iter, ExpandResult<Fragment> result) {
	}

	/** A thread of the matcher. */
	private static final class MatchState {
		/** The position of the dot. */
		OpDelimitedIter dot;
		/** The positions in the enclosing subtrees of the pattern, outermost first. */
		List<OpDelimitedIter> stack;
		/** The position just before the repetition the thread is in, null if none. */
		MatchState up;
		/** The separator of the repetition. */
		Separator sep;
		RepeatKind sepKind;
		/** Whether the separator was matched. */
		boolean sepMatched;
		BindingsIdx bindings;
		MetaResult metaResult;
		/** Whether an error occurred in this thread, passed to the up thread. */
		boolean isError;

		MatchState(OpDelimitedIter dot, MatchState up, Separator sep, RepeatKind sepKind, BindingsIdx bindings) {
			this.dot = dot;
			this.stack = new ArrayList<>();
			this.up = up;
			this.sep = sep;
			this.sepKind = sepKind;
			this.bindings = bindings;
		}

		/** A copy that advances on its own (rust-analyzer's clone); the up thread is shared, as it is copied before any change. */
		MatchState copy() {
			MatchState copy = new MatchState(dot.copy(), up, sep, sepKind, bindings);
			for(OpDelimitedIter frame : stack) {
				copy.stack.add(frame.copy());
			}
			copy.sepMatched = sepMatched;
			copy.metaResult = metaResult == null ? null : new MetaResult(metaResult.iter.copy(), metaResult.result);
			copy.isError = isError;
			return copy;
		}
	}

	private static void tryPush(List<MatchState> items, List<MatchState> errorItems, MatchState item) {
		if(item.isError) {
			errorItems.add(item);
		}
		else {
			items.add(item);
		}
	}

	private static MatchState pop(List<MatchState> items) {
		return items.remove(items.size() - 1);
	}

	/**
	 * Processes the threads of curItems until it is empty, which makes threads in nextItems (waiting for a token), eofItems (valid
	 * if the input ends here), bbItems (waiting for the black-box parser of a fragment) and errorItems (in error, for the recovery).
	 */
	private static void matchLoopInner(TtIter src, boolean stackEmpty, Match res, BindingsBuilder bindingsBuilder, List<MatchState> curItems,
			List<MatchState> bbItems, List<MatchState> nextItems, List<MatchState> eofItems, List<MatchState> errorItems, DelimSpan delimSpan) {
		while(!curItems.isEmpty()) {
			MatchState item = pop(curItems);
			while(item.dot.isEof()) {
				if(item.stack.isEmpty()) {
					break;
				}
				item.dot = item.stack.remove(item.stack.size() - 1);
				item.dot.next();
			}
			Object op = item.dot.peek();
			if(op == null) {
				//at or past the end of the matcher of the item
				if(item.up != null) {
					if(!item.sepMatched) {
						//the up thread gets the matches of this repetition, and its dot moves past the repetition
						MatchState newPos = item.up.copy();
						newPos.bindings = bindingsBuilder.copy(newPos.bindings);
						bindingsBuilder.pushNested(newPos.bindings, item.bindings);
						newPos.dot.next();
						newPos.isError = newPos.isError || item.isError;
						curItems.add(newPos);
					}
					if(item.sep != null && !item.sepMatched) {
						TtIter fork = expectSeparator(src.copy(), item.sep);
						if(fork != null) {
							//the iterator is passed back in metaResult, as it may have advanced several times
							item.metaResult = new MetaResult(fork, ExpandResult.ok(null));
							item.dot.next();
							item.sepMatched = true;
							tryPush(nextItems, errorItems, item);
						}
					}
					//no separator needed: the dot goes back to the start of the repetition, unless it may occur only once
					else if(item.sepKind != RepeatKind.ZERO_OR_ONE) {
						item.dot = item.dot.reset();
						item.sepMatched = false;
						item.bindings = bindingsBuilder.pushDefault(item.bindings);
						curItems.add(item);
					}
				}
				else {
					//out of any repetition, the end of the matcher is a possible end of the input
					tryPush(eofItems, errorItems, item);
				}
				continue;
			}
			//in the middle of a matcher
			if(op instanceof Repeat repeat) {
				if(repeat.kind() == RepeatKind.ZERO_OR_MORE || repeat.kind() == RepeatKind.ZERO_OR_ONE) {
					MatchState newItem = item.copy();
					newItem.bindings = bindingsBuilder.copy(newItem.bindings);
					newItem.dot.next();
					BindingsIdx newBindings = newItem.bindings;
					collectVars(s -> bindingsBuilder.pushEmpty(newBindings, s), repeat.tokens());
					curItems.add(newItem);
				}
				curItems.add(new MatchState(iterDelimited(repeat.tokens(), delimSpan), item, repeat.separator(), repeat.kind(), bindingsBuilder.alloc()));
			}
			else if(op instanceof SubtreeOp subtree) {
				SubtreeElement element = src.copy().expectSubtree();
				if(element != null && element.subtree().delimiter().kind() == subtree.delimiter().kind()) {
					item.stack.add(item.dot);
					item.dot = new OpDelimitedIter(subtree.tokens().ops, subtree.delimiter(), 0);
					curItems.add(item);
				}
			}
			else if(op instanceof Var var) {
				if(var.kind() != null) {
					TtIter fork = src.copy();
					ExpandResult<Fragment> matchRes = matchMetaVar(var.kind(), fork, delimSpan);
					if(matchRes.err() == null) {
						//some metavariables are optional (vis)
						if(!matchRes.value().isEmpty()) {
							item.metaResult = new MetaResult(fork, matchRes);
							tryPush(bbItems, errorItems, item);
						}
						else {
							bindingsBuilder.pushOptional(item.bindings, var.name());
							item.dot.next();
							curItems.add(item);
						}
					}
					else {
						res.addErr(matchRes.err());
						if(!matchRes.value().isEmpty()) {
							bindingsBuilder.pushFragment(item.bindings, var.name(), matchRes.value());
						}
						else {
							bindingsBuilder.pushMissing(item.bindings, var.name(), var.kind());
						}
						item.isError = true;
						errorItems.add(item);
					}
				}
			}
			else if(op instanceof LiteralOp lhs) {
				Leaf rhs = src.copy().expectLeaf();
				if(rhs != null) {
					if(rhs instanceof Literal lit && lit.textAndSuffix().equals(lhs.literal().textAndSuffix())) {
						item.dot.next();
					}
					else {
						res.addErr(ExpandError.of(rhs.firstSpan(), ExpandError.Kind.UNEXPECTED_TOKEN));
						item.isError = true;
					}
				}
				else {
					res.addErr(ExpandError.bindingError(nextSpan(src, delimSpan), "expected literal: `" + lhs.literal() + "`"));
					item.isError = true;
				}
				tryPush(nextItems, errorItems, item);
			}
			else if(op instanceof IdentOp lhs) {
				Leaf rhs = src.copy().expectLeaf();
				if(rhs != null) {
					if(rhs instanceof Ident ident && ident.sym().equals(lhs.ident().sym())) {
						item.dot.next();
					}
					else {
						res.addErr(ExpandError.of(rhs.firstSpan(), ExpandError.Kind.UNEXPECTED_TOKEN));
						item.isError = true;
					}
				}
				else {
					res.addErr(ExpandError.bindingError(nextSpan(src, delimSpan), "expected ident: `" + lhs.ident() + "`"));
					item.isError = true;
				}
				tryPush(nextItems, errorItems, item);
			}
			else if(op instanceof PunctOp lhs) {
				TtIter fork = src.copy();
				List<Punct> rhs = fork.expectGluedPunct();
				ExpandError error;
				if(rhs != null) {
					boolean firstIsSingleQuote = rhs.get(0).ch() == '\'';
					String lhsChars = MetaTemplate.chars(lhs.puncts());
					if(lhsChars.equals(MetaTemplate.chars(rhs))) {
						//the iterator is passed back in metaResult, as it may have advanced several times
						item.metaResult = new MetaResult(fork, ExpandResult.ok(null));
						item.dot.next();
						nextItems.add(item);
						continue;
					}
					if(firstIsSingleQuote) {
						//a single quote is a part of a lifetime, not a punctuation
						error = ExpandError.of(rhs.size() > 1 ? rhs.get(1).span() : rhs.get(0).span(), ExpandError.Kind.UNEXPECTED_TOKEN);
					}
					else {
						error = ExpandError.bindingError(rhs.get(0).span(), "expected punct: `" + lhsChars + "`");
					}
				}
				else {
					error = ExpandError.of(nextSpan(src, delimSpan), ExpandError.Kind.UNEXPECTED_TOKEN);
				}
				res.addErr(error);
				item.isError = true;
				errorItems.add(item);
			}
			else if(op == DelimiterPosition.OPEN) {
				if(src.peek() instanceof SubtreeElement) {
					item.dot.next();
					tryPush(nextItems, errorItems, item);
				}
			}
			else if(op == DelimiterPosition.CLOSE) {
				boolean isDelimClosed = src.isEmpty() && !stackEmpty;
				if(isDelimClosed) {
					item.dot.next();
					tryPush(nextItems, errorItems, item);
				}
			}
			//metavariable expressions are not in patterns
		}
	}

	/** The first span of the next token tree, or the closing delimiter at the end. */
	private static Span nextSpan(TtIter src, DelimSpan delimSpan) {
		TtElement next = src.copy().next();
		return next == null ? delimSpan.close() : next.firstSpan();
	}

	private static Match matchLoop(MetaTemplate pattern, TopSubtree input) {
		DelimSpan span = input.topSubtree().delimiter().delimSpan();
		TtIter src = input.iter();
		List<TtIter> stack = new ArrayList<>();
		Match res = new Match();
		BindingsIdx errorRecoverItem = null;
		BindingsBuilder bindingsBuilder = new BindingsBuilder();
		List<MatchState> curItems = new ArrayList<>();
		curItems.add(new MatchState(iterDelimited(pattern, span), null, null, null, bindingsBuilder.alloc()));
		List<MatchState> nextItems = new ArrayList<>();
		while(true) {
			List<MatchState> bbItems = new ArrayList<>();
			List<MatchState> eofItems = new ArrayList<>();
			List<MatchState> errorItems = new ArrayList<>();
			matchLoopInner(src.copy(), stack.isEmpty(), res, bindingsBuilder, curItems, bbItems, nextItems, eofItems, errorItems, span);
			if(!errorItems.isEmpty()) {
				errorRecoverItem = pop(errorItems).bindings;
			}
			else if(!eofItems.isEmpty()) {
				errorRecoverItem = eofItems.get(0).bindings;
			}
			//at the end of the input, there must be exactly one possible matcher
			if(src.isEmpty() && stack.isEmpty()) {
				if(eofItems.size() == 1) {
					//the correct answer: no errors
					res = new Match();
					res.bindings = bindingsBuilder.build(eofItems.get(0).bindings);
				}
				else {
					if(errorRecoverItem != null) {
						res.bindings = bindingsBuilder.build(errorRecoverItem);
					}
					res.addErr(ExpandError.of(span.open(), ExpandError.Kind.UNEXPECTED_TOKEN));
				}
				return res;
			}
			//no next position and no fragment to parse, or several of them: a syntax error
			boolean hasLeftoverTokens = (bbItems.isEmpty() && nextItems.isEmpty()) || !(bbItems.isEmpty() || nextItems.isEmpty()) || bbItems.size() > 1;
			if(hasLeftoverTokens) {
				res.unmatchedTts += src.remaining().len();
				res.addErr(ExpandError.of(span.open(), ExpandError.Kind.LEFTOVER_TOKENS));
				if(errorRecoverItem != null) {
					res.bindings = bindingsBuilder.build(errorRecoverItem);
				}
				return res;
			}
			if(!nextItems.isEmpty()) {
				MetaResult metaResult = nextItems.get(0).metaResult;
				if(metaResult != null) {
					//a (possibly glued) punctuation or a separator was matched, the same for all items; the iterator is past it
					src = metaResult.iter;
					for(MatchState item : nextItems) {
						item.metaResult = null;
					}
				}
				else {
					TtElement next = src.next();
					if(next instanceof SubtreeElement subtree) {
						stack.add(src.copy());
						src = subtree.children().iter();
					}
					else if(next == null && !stack.isEmpty()) {
						src = stack.remove(stack.size() - 1);
					}
				}
				curItems.addAll(nextItems);
				nextItems.clear();
			}
			else {
				//the black-box parser gave the fragment
				MatchState item = pop(bbItems);
				if(item.dot.peek() instanceof Var var) {
					MetaResult metaResult = item.metaResult;
					item.metaResult = null;
					ExpandResult<Fragment> matchRes = metaResult.result;
					if(matchRes.value() != null) {
						bindingsBuilder.pushFragment(item.bindings, var.name(), matchRes.value());
					}
					else if(matchRes.err() == null) {
						bindingsBuilder.pushOptional(item.bindings, var.name());
					}
					if(matchRes.err() != null) {
						res.addErr(matchRes.err());
					}
					src = metaResult.iter.copy();
					item.dot.next();
				}
				else {
					throw new IllegalStateException("a black-box item is not at a metavariable");
				}
				curItems.add(item);
			}
		}
	}

	private static ExpandResult<Fragment> matchMetaVar(MetaVarKind kind, TtIter input, DelimSpan delimSpan) {
		PrefixEntryPoint entryPoint;
		switch(kind) {
		case PATH: {
			ExpandResult<extension.base.lang.rust.tt.TokenTreesView> r = DeclarativeMacro.expectFragment(input, PrefixEntryPoint.PATH, delimSpan);
			return new ExpandResult<>(new Bindings.Path(r.value()), r.err());
		}
		case EXPR:
		case EXPR_2021: {
			//expr_2021 matches no _, let expression or inline const (backwards compatibility), expr no let expression; rustc checks
			//the next token as well
			if(input.peek() instanceof LeafElement leaf && leaf.leaf() instanceof Ident it) {
				boolean isErr;
				if(it.kind() != IdentKind.RAW && kind == MetaVarKind.EXPR_2021) {
					isErr = it.sym().equals("_") || it.sym().equals("let") || it.sym().equals("const");
				}
				else {
					isErr = it.sym().equals("let");
				}
				if(isErr) {
					return new ExpandResult<>(Bindings.EMPTY_FRAGMENT, ExpandError.of(it.span(), ExpandError.Kind.NO_MATCHING_RULE));
				}
			}
			ExpandResult<extension.base.lang.rust.tt.TokenTreesView> r = DeclarativeMacro.expectFragment(input, PrefixEntryPoint.EXPR, delimSpan);
			return new ExpandResult<>(new Bindings.Expr(r.value()), r.err());
		}
		case IDENT:
		case TT:
		case LIFETIME:
		case LITERAL: {
			Span span = input.nextSpan();
			Span errSpan = span != null ? span : delimSpan.close();
			TtIter.Savepoint savepoint = input.savepoint();
			ExpandError err = null;
			switch(kind) {
			case IDENT:
				if(input.expectIdent() == null) {
					err = ExpandError.bindingError(errSpan, "expected ident");
				}
				break;
			case TT:
				if(!expectTt(input)) {
					err = ExpandError.bindingError(errSpan, "expected token tree");
				}
				break;
			case LIFETIME:
				if(expectLifetime(input) == null) {
					err = ExpandError.bindingError(errSpan, "expected lifetime");
				}
				break;
			default:
				eatChar(input, '-');
				if(input.expectLiteral() == null) {
					err = ExpandError.bindingError(errSpan, "expected literal");
				}
				break;
			}
			Fragment value = err != null ? Bindings.EMPTY_FRAGMENT : new Bindings.Tokens(input.fromSavepoint(savepoint), TokensOrigin.RAW);
			return new ExpandResult<>(value, err);
		}
		case TY: entryPoint = PrefixEntryPoint.TY; break;
		case PAT: entryPoint = PrefixEntryPoint.PAT_TOP; break;
		case PAT_PARAM: entryPoint = PrefixEntryPoint.PAT; break;
		case STMT: entryPoint = PrefixEntryPoint.STMT; break;
		case BLOCK: entryPoint = PrefixEntryPoint.BLOCK; break;
		case META: entryPoint = PrefixEntryPoint.META_ITEM; break;
		case ITEM: entryPoint = PrefixEntryPoint.ITEM; break;
		default: entryPoint = PrefixEntryPoint.VIS; break;
		}
		ExpandResult<extension.base.lang.rust.tt.TokenTreesView> r = DeclarativeMacro.expectFragment(input, entryPoint, delimSpan);
		return new ExpandResult<>(new Bindings.Tokens(r.value(), TokensOrigin.AST), r.err());
	}

	private static void collectVars(Consumer<String> collector, MetaTemplate pattern) {
		for(Op op : pattern.ops) {
			if(op instanceof Var var) {
				collector.accept(var.name());
			}
			else if(op instanceof SubtreeOp subtree) {
				collectVars(collector, subtree.tokens());
			}
			else if(op instanceof Repeat repeat) {
				collectVars(collector, repeat.tokens());
			}
		}
	}

	/** The iterator after the separator, null if the separator is not next. */
	private static TtIter expectSeparator(TtIter fork, Separator separator) {
		boolean ok;
		if(separator instanceof MetaTemplate.IdentSeparator lhs) {
			Ident rhs = fork.expectIdentOrUnderscore();
			ok = rhs != null && rhs.sym().equals(lhs.ident().sym());
		}
		else if(separator instanceof MetaTemplate.LiteralSeparator lhs) {
			Leaf rhs = fork.expectLiteral();
			ok = rhs instanceof Literal lit ? lit.textAndSuffix().equals(lhs.literal().textAndSuffix())
					: rhs instanceof Ident ident && ident.sym().equals(lhs.literal().textAndSuffix());
		}
		else if(separator instanceof MetaTemplate.PunctsSeparator lhs) {
			List<Punct> rhs = fork.expectGluedPunct();
			ok = rhs != null && MetaTemplate.chars(lhs.puncts()).equals(MetaTemplate.chars(rhs));
		}
		else {
			Ident lifetime = expectLifetime(fork);
			ok = lifetime != null && lifetime.sym().equals(((MetaTemplate.LifetimeSeparator)separator).ident().sym());
		}
		return ok ? fork : null;
	}

	private static boolean expectTt(TtIter iter) {
		if(iter.peek() instanceof LeafElement leaf && leaf.leaf() instanceof Punct punct) {
			if(punct.ch() == '\'') {
				return expectLifetime(iter) != null;
			}
			return iter.expectGluedPunct() != null;
		}
		return iter.next() != null;
	}

	private static Ident expectLifetime(TtIter iter) {
		Punct punct = iter.expectSinglePunct();
		if(punct == null || punct.ch() != '\'') {
			return null;
		}
		return iter.expectIdentOrUnderscore();
	}

	private static void eatChar(TtIter iter, char c) {
		if(iter.peek() instanceof LeafElement leaf && leaf.leaf() instanceof Punct punct && punct.ch() == c) {
			iter.next();
		}
	}
}
