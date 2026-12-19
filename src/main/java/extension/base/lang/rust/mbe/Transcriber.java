package extension.base.lang.rust.mbe;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import extension.base.lang.rust.Edition;
import extension.base.lang.rust.RustcLexer;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.mbe.Bindings.Binding;
import extension.base.lang.rust.mbe.Bindings.Fragment;
import extension.base.lang.rust.mbe.MetaTemplate.Concat;
import extension.base.lang.rust.mbe.MetaTemplate.ConcatElement;
import extension.base.lang.rust.mbe.MetaTemplate.Count;
import extension.base.lang.rust.mbe.MetaTemplate.IdentOp;
import extension.base.lang.rust.mbe.MetaTemplate.Ignore;
import extension.base.lang.rust.mbe.MetaTemplate.Index;
import extension.base.lang.rust.mbe.MetaTemplate.Len;
import extension.base.lang.rust.mbe.MetaTemplate.LiteralOp;
import extension.base.lang.rust.mbe.MetaTemplate.Op;
import extension.base.lang.rust.mbe.MetaTemplate.PunctOp;
import extension.base.lang.rust.mbe.MetaTemplate.Repeat;
import extension.base.lang.rust.mbe.MetaTemplate.RepeatKind;
import extension.base.lang.rust.mbe.MetaTemplate.Separator;
import extension.base.lang.rust.mbe.MetaTemplate.SubtreeOp;
import extension.base.lang.rust.mbe.MetaTemplate.Var;
import extension.base.lang.rust.tt.Delimiter;
import extension.base.lang.rust.tt.DelimiterKind;
import extension.base.lang.rust.tt.Ident;
import extension.base.lang.rust.tt.IdentKind;
import extension.base.lang.rust.tt.Leaf;
import extension.base.lang.rust.tt.LitKind;
import extension.base.lang.rust.tt.Literal;
import extension.base.lang.rust.tt.Punct;
import extension.base.lang.rust.tt.Spacing;
import extension.base.lang.rust.tt.Span;
import extension.base.lang.rust.tt.SubtreeView;
import extension.base.lang.rust.tt.TokenTreesView;
import extension.base.lang.rust.tt.TopSubtree;
import extension.base.lang.rust.tt.TopSubtreeBuilder;
import extension.base.lang.rust.tt.TtElement;
import extension.base.lang.rust.tt.TtElement.LeafElement;
import extension.base.lang.rust.tt.TtIter;

/**
 * The transcriber of a template with the bindings of a match: fn $ident() {} with $ident => foo gives fn foo() {}. Ported from
 * rust-analyzer crates/mbe/src/expander/transcriber.rs (MIT OR Apache-2.0).
 */
final class Transcriber {
	private Transcriber() {
	}

	/** An error that stops the transcription of a metavariable, as Rust's ?. */
	private static final class Failure extends Exception {
		private static final long serialVersionUID = 1L;
		final ExpandError error;

		Failure(ExpandError error) {
			super(null, null, false, false);
			this.error = error;
		}
	}

	/** The state of a repetition: the round, whether a variable was used, and whether the values ran out. */
	private static final class NestingState {
		int idx;
		boolean hit;
		boolean atEnd;
	}

	private static final class ExpandCtx {
		final Bindings bindings;
		final List<NestingState> nesting = new ArrayList<>();
		final Span callSite;

		ExpandCtx(Bindings bindings, Span callSite) {
			this.bindings = bindings;
			this.callSite = callSite;
		}
	}

	private static Binding get(Bindings bindings, String name, Span span) throws Failure {
		Binding binding = bindings.inner.get(name);
		if(binding == null) {
			throw new Failure(ExpandError.unresolvedBinding(span, name));
		}
		return binding;
	}

	private static Fragment getFragment(Bindings bindings, String name, Span span, List<NestingState> nesting, UnaryOperator<Span> marker) throws Failure {
		Binding b = get(bindings, name, span);
		for(NestingState nestingState : nesting) {
			nestingState.hit = true;
			if(b instanceof Bindings.FragmentBinding) {
				break;
			}
			if(b instanceof Bindings.Missing) {
				nestingState.atEnd = true;
				break;
			}
			if(b instanceof Bindings.Nested nested) {
				if(nestingState.idx >= nested.bindings().size()) {
					nestingState.atEnd = true;
					throw new Failure(ExpandError.bindingError(span, "could not find nested binding `" + name + "`"));
				}
				b = nested.bindings().get(nestingState.idx);
			}
			else {
				nestingState.atEnd = true;
				throw new Failure(ExpandError.bindingError(span, "could not find empty binding `" + name + "`"));
			}
		}
		if(b instanceof Bindings.FragmentBinding fragment) {
			return fragment.fragment();
		}
		if(b instanceof Bindings.Missing missing) {
			//a reasonable default for a missing binding, which recovers better than $fragment-name verbatim
			span = marker.apply(span);
			TopSubtreeBuilder builder = new TopSubtreeBuilder(Delimiter.invisibleSpanned(span));
			switch(missing.kind()) {
			case STMT:
				builder.push(new Punct(';', Spacing.ALONE, span));
				break;
			case BLOCK:
				builder.open(DelimiterKind.BRACE, span);
				builder.close(span);
				break;
			case META:
			case ITEM:
			case TT:
			case VIS:
				break;
			case LIFETIME:
				builder.push(new Punct('\'', Spacing.JOINT, span));
				builder.push(new Ident("missing", span, IdentKind.NORMAL));
				break;
			default:
				builder.push(new Ident("missing", span, IdentKind.NORMAL));
				break;
			}
			return new Bindings.TokensOwned(builder.build());
		}
		if(b instanceof Bindings.Nested) {
			throw new Failure(ExpandError.bindingError(span, "expected simple binding, found nested binding `" + name + "`"));
		}
		throw new Failure(ExpandError.bindingError(span, "expected simple binding, found empty binding `" + name + "`"));
	}

	static ExpandResult<TopSubtree> transcribe(MetaTemplate template, Bindings bindings, UnaryOperator<Span> marker, Span callSite) {
		ExpandCtx ctx = new ExpandCtx(bindings, callSite);
		TopSubtreeBuilder builder = new TopSubtreeBuilder(Delimiter.invisibleSpanned(callSite));
		ExpandError err = expandSubtree(ctx, template, builder, marker);
		return new ExpandResult<>(builder.build(), err);
	}

	private static ExpandError expandSubtreeWithDelimiter(ExpandCtx ctx, MetaTemplate template, TopSubtreeBuilder builder, Delimiter delimiter,
			UnaryOperator<Span> marker) {
		if(delimiter == null) {
			delimiter = Delimiter.invisibleSpanned(ctx.callSite);
		}
		builder.open(delimiter.kind(), delimiter.open());
		ExpandError result = expandSubtree(ctx, template, builder, marker);
		builder.close(delimiter.close());
		return result;
	}

	private static Literal integer(int value, Span span) {
		return Literal.noSuffix(String.valueOf(value), span, LitKind.INTEGER);
	}

	/** The transcription of the ops, and the first error. */
	private static ExpandError expandSubtree(ExpandCtx ctx, MetaTemplate template, TopSubtreeBuilder builder, UnaryOperator<Span> marker) {
		ExpandError err = null;
		ops: for(Op op : template.ops) {
			if(op instanceof LiteralOp literal) {
				Literal it = literal.literal();
				builder.push(new Literal(it.textAndSuffix(), marker.apply(it.span()), it.kind(), it.suffixLength()));
			}
			else if(op instanceof IdentOp ident) {
				Ident it = ident.ident();
				builder.push(new Ident(it.sym(), marker.apply(it.span()), it.kind()));
			}
			else if(op instanceof PunctOp puncts) {
				for(Punct punct : puncts.puncts()) {
					builder.push(new Punct(punct.ch(), punct.spacing(), marker.apply(punct.span())));
				}
			}
			else if(op instanceof SubtreeOp subtree) {
				Delimiter d = subtree.delimiter();
				Delimiter delimiter = new Delimiter(marker.apply(d.open()), marker.apply(d.close()), d.kind());
				ExpandError e = expandSubtreeWithDelimiter(ctx, subtree.tokens(), builder, delimiter, marker);
				err = err != null ? err : e;
			}
			else if(op instanceof Var var) {
				ExpandError e = expandVar(ctx, var.name(), var.id(), builder, marker);
				err = err != null ? err : e;
			}
			else if(op instanceof Repeat repeat) {
				ExpandError e = expandRepeat(ctx, repeat.tokens(), repeat.kind(), repeat.separator(), builder, marker);
				err = err != null ? err : e;
			}
			else if(op instanceof Ignore ignore) {
				//the variable is expanded, without its result, which counts the rounds of the repetition
				try {
					getFragment(ctx.bindings, ignore.name(), ignore.id(), ctx.nesting, marker);
				}
				catch(Failure e) {
					err = err != null ? err : e.error;
				}
			}
			else if(op instanceof Index index) {
				int i = ctx.nesting.size() - 1 - index.depth();
				builder.push(integer(i >= 0 && i < ctx.nesting.size() ? ctx.nesting.get(i).idx : 0, ctx.callSite));
			}
			else if(op instanceof Len) {
				//to be implemented in rust-analyzer: always 0
				builder.push(integer(0, ctx.callSite));
			}
			else if(op instanceof Count count) {
				Binding binding;
				try {
					binding = get(ctx.bindings, count.name(), ctx.callSite);
				}
				catch(Failure e) {
					err = err != null ? err : e.error;
					continue;
				}
				for(NestingState state : ctx.nesting) {
					state.hit = true;
					if(binding instanceof Bindings.FragmentBinding || binding instanceof Bindings.Missing) {
						//count() reports an error
						break;
					}
					if(binding instanceof Bindings.Nested nested) {
						if(state.idx < nested.bindings().size()) {
							binding = nested.bindings().get(state.idx);
						}
						else {
							state.atEnd = true;
							continue ops;
						}
					}
					else {
						state.atEnd = true;
						break;
					}
				}
				builder.push(integer(count(binding, 0, count.depth()), ctx.callSite));
			}
			else {
				err = expandConcat(ctx, (Concat)op, builder, marker, err);
			}
		}
		return err;
	}

	private static ExpandError expandConcat(ExpandCtx ctx, Concat concat, TopSubtreeBuilder builder, UnaryOperator<Span> marker, ExpandError err) {
		StringBuilder concatenated = new StringBuilder();
		for(ConcatElement element : concat.elements()) {
			if(element.literal() != null) {
				//not right for escapes, as in rustc
				concatenated.append(element.literal().text());
			}
			else if(!element.isVar()) {
				concatenated.append(element.ident().sym());
			}
			else {
				//repetitions in ${concat} are an error, as their handling is not fleshed out in rustc
				Fragment value;
				try {
					value = getFragment(ctx.bindings, element.ident().sym(), element.ident().span(), ctx.nesting, marker);
				}
				catch(Failure e) {
					if(err == null) {
						err = e.error;
					}
					continue;
				}
				List<TtElement> elements = null;
				if(value instanceof Bindings.Tokens tokens) {
					elements = firstElements(tokens.tree().iter(), 2);
				}
				else if(value instanceof Bindings.TokensOwned tokens) {
					elements = firstElements(tokens.tree().iter(), 2);
				}
				String text = null;
				if(elements != null && elements.size() == 1 && elements.get(0) instanceof LeafElement leaf) {
					if(leaf.leaf() instanceof Ident ident) {
						text = ident.sym();
					}
					else if(leaf.leaf() instanceof Literal lit) {
						text = lit.text();
					}
				}
				if(text == null) {
					if(err == null) {
						err = ExpandError.bindingError(element.ident().span(), "metavariables of `${concat(..)}` must be of type `ident`, `literal` or `tt`");
					}
					continue;
				}
				concatenated.append(text);
			}
		}
		//the span of ${concat} comes from the macro
		Span resultSpan = marker.apply(concat.span());
		String result = concatenated.toString();
		if(!RustcLexer.isIdent(result)) {
			if(err == null) {
				err = ExpandError.bindingError(concat.span(), "`${concat(..)}` is not generating a valid identifier");
			}
			//a dummy identifier for a better parse
			result = "__ra_concat_dummy";
		}
		boolean needsRaw = SyntaxKind.fromKeyword(result, Edition.LATEST) != null;
		builder.push(new Ident(result, resultSpan, needsRaw ? IdentKind.RAW : IdentKind.NORMAL));
		return err;
	}

	/** The first elements of an iterator, at most max + 1 of them (enough to tell whether there are exactly max). */
	private static List<TtElement> firstElements(TtIter iter, int max) {
		List<TtElement> elements = new ArrayList<>();
		TtElement element;
		while(elements.size() <= max && (element = iter.next()) != null) {
			elements.add(element);
		}
		return elements;
	}

	private static ExpandError expandVar(ExpandCtx ctx, String v, Span id, TopSubtreeBuilder builder, UnaryOperator<Span> marker) {
		Fragment fragment;
		try {
			fragment = getFragment(ctx.bindings, v, id, ctx.nesting, marker);
		}
		catch(Failure e) {
			if(e.error.kind() == ExpandError.Kind.UNRESOLVED_BINDING) {
				//a $var of a macro inside the macro, which is not bound: normal tokens
				builder.push(new Punct('$', Spacing.ALONE, id));
				builder.push(new Ident(v, id, IdentKind.NORMAL));
				return null;
			}
			return e.error;
		}
		//a metavariable is never joined with what follows it (rust-analyzer's spacing is that of proc macros)
		if(fragment instanceof Bindings.Tokens tokens) {
			builder.extendWithTtAlone(tokens.origin() == Bindings.TokensOrigin.RAW ? tokens.tree().stripInvisible() : tokens.tree());
		}
		else if(fragment instanceof Bindings.TokensOwned tokens) {
			builder.extendWithTtAlone(tokens.tree().view().stripInvisible());
		}
		else if(fragment instanceof Bindings.Expr expr) {
			TokenTreesView sub = expr.tree().stripInvisible();
			Span span = marker.apply(id);
			List<TtElement> elements = firstElements(sub.iter(), 2);
			//a negative literal (MINUS and LITERAL) is not wrapped in parentheses
			boolean isNegativeLiteral = elements.size() == 2 && elements.get(0) instanceof LeafElement first && first.leaf() instanceof Punct punct
					&& punct.ch() == '-' && elements.get(1) instanceof LeafElement second && second.leaf() instanceof Literal;
			boolean isSingleLeaf = elements.size() == 1 && elements.get(0) instanceof LeafElement;
			SubtreeView subtree = sub.tryIntoSubtree();
			boolean wrapInParens = !isNegativeLiteral && !isSingleLeaf
					&& (subtree == null || subtree.topSubtree().delimiter().kind() == DelimiterKind.INVISIBLE);
			if(wrapInParens) {
				builder.open(DelimiterKind.PARENTHESIS, span);
			}
			builder.extendWithTtAlone(sub);
			if(wrapInParens) {
				builder.close(span);
			}
		}
		else if(fragment instanceof Bindings.Path path) {
			fixUpAndPushPathTt(ctx, builder, path.tree());
		}
		return null;
	}

	private static ExpandError expandRepeat(ExpandCtx ctx, MetaTemplate template, RepeatKind kind, Separator separator, TopSubtreeBuilder builder,
			UnaryOperator<Span> marker) {
		NestingState nestingState = new NestingState();
		ctx.nesting.add(nestingState);
		//a dirty hack of rust-analyzer to make the expansion terminate
		int limit = 65536;
		int counter = 0;
		ExpandError err = null;
		TopSubtreeBuilder.RestorePoint initialRestorePoint = builder.restorePoint();
		TopSubtreeBuilder.RestorePoint restorePoint = builder.restorePoint();
		while(true) {
			ExpandError e = expandSubtreeWithDelimiter(ctx, template, builder, null, marker);
			if(nestingState.atEnd || !nestingState.hit) {
				break;
			}
			nestingState.idx++;
			nestingState.hit = false;
			builder.removeLastSubtreeIfInvisible();
			restorePoint = builder.restorePoint();
			counter++;
			if(counter == limit) {
				//rust-analyzer issue 18910: the nodes are dropped, to avoid a stack overflow later
				builder.restore(initialRestorePoint);
				err = ExpandError.of(ctx.callSite, ExpandError.Kind.LIMIT_EXCEEDED);
				break;
			}
			if(e != null) {
				err = err != null ? err : e;
				continue;
			}
			if(separator instanceof MetaTemplate.IdentSeparator ident) {
				builder.push(ident.ident());
			}
			else if(separator instanceof MetaTemplate.LiteralSeparator literal) {
				builder.push(literal.literal());
			}
			else if(separator instanceof MetaTemplate.PunctsSeparator puncts) {
				for(Punct punct : puncts.puncts()) {
					builder.push(punct);
				}
			}
			else if(separator instanceof MetaTemplate.LifetimeSeparator lifetime) {
				builder.push(lifetime.quote());
				builder.push(lifetime.ident());
			}
			if(kind == RepeatKind.ZERO_OR_ONE) {
				break;
			}
		}
		//without the last separator and the round after the end
		builder.restore(restorePoint);
		ctx.nesting.remove(ctx.nesting.size() - 1);
		if(kind == RepeatKind.ONE_OR_MORE && counter == 0 && err == null) {
			err = ExpandError.of(ctx.callSite, ExpandError.Kind.UNEXPECTED_TOKEN);
		}
		return err;
	}

	/**
	 * Pushes a path with :: between an identifier and its generic arguments, as a path matched in a type may lack it, which an
	 * expression needs. Only the top-level token trees need it.
	 */
	private static void fixUpAndPushPathTt(ExpandCtx ctx, TopSubtreeBuilder builder, TokenTreesView subtree) {
		boolean prevWasIdent = false;
		TtIter iter = subtree.iter();
		TokenTreesView tt;
		while((tt = iter.nextAsView()) != null) {
			List<TtElement> elements = firstElements(tt.iter(), 1);
			if(prevWasIdent) {
				//(T) -> U of FnOnce(T) -> U cannot be a top-level expression path, so it needs no ::
				if(elements.size() == 1 && elements.get(0) instanceof LeafElement leaf && leaf.leaf() instanceof Punct punct && punct.ch() == '<') {
					List<Leaf> colons = List.of(new Punct(':', Spacing.JOINT, ctx.callSite), new Punct(':', Spacing.ALONE, ctx.callSite));
					builder.extend(colons);
				}
			}
			prevWasIdent = elements.size() == 1 && elements.get(0) instanceof LeafElement leaf && leaf.leaf() instanceof Ident;
			builder.extendWithTt(tt);
		}
	}

	/** ${count(t, depth)}: depthCurr is the recursion depth, depthMax the depth of the expression. */
	private static int count(Binding binding, int depthCurr, int depthMax) {
		if(binding instanceof Bindings.Nested nested) {
			if(depthCurr == depthMax) {
				return nested.bindings().size();
			}
			int sum = 0;
			for(Binding b : nested.bindings()) {
				sum += count(b, depthCurr + 1, depthMax);
			}
			return sum;
		}
		return binding instanceof Bindings.Empty ? 0 : 1;
	}
}
