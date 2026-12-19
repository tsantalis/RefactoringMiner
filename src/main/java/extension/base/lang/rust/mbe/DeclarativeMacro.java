package extension.base.lang.rust.mbe;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import extension.base.lang.rust.Edition;
import extension.base.lang.rust.Output;
import extension.base.lang.rust.PrefixEntryPoint;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.mbe.MetaTemplate.Op;
import extension.base.lang.rust.mbe.MetaTemplate.Repeat;
import extension.base.lang.rust.mbe.MetaTemplate.RepeatKind;
import extension.base.lang.rust.mbe.MetaTemplate.SubtreeOp;
import extension.base.lang.rust.mbe.MetaTemplate.Var;
import extension.base.lang.rust.syntaxbridge.ToParserInput;
import extension.base.lang.rust.tt.Cursor;
import extension.base.lang.rust.tt.DelimSpan;
import extension.base.lang.rust.tt.Span;
import extension.base.lang.rust.tt.SyntaxContext;
import extension.base.lang.rust.tt.TokenTree;
import extension.base.lang.rust.tt.TokenTreesView;
import extension.base.lang.rust.tt.TopSubtree;
import extension.base.lang.rust.tt.TtElement;
import extension.base.lang.rust.tt.TtIter;

/**
 * A declarative macro (macro by example): its rules, each a pattern matched with the input and a template that makes the output,
 * which have the shape of token trees with $var and $(repeat)*. Ported from rust-analyzer crates/mbe/src/lib.rs (MIT OR
 * Apache-2.0).
 */
public final class DeclarativeMacro {
	/** A rule: its call style (fn-like, attr() or derive()), its pattern and its template. */
	record Rule(MacroCallStyle style, MetaTemplate lhs, MetaTemplate rhs) {
		static Rule parse(Function<SyntaxContext, Edition> edition, TtIter src) throws ParseError {
			MacroCallStyle style = MetaTemplate.parseRuleStyle(src);
			TtElement.SubtreeElement lhs = src.expectSubtree();
			if(lhs == null) {
				throw ParseError.expected("expected subtree");
			}
			if(!src.expectChar('=')) {
				throw ParseError.expected("expected `=`");
			}
			if(!src.expectChar('>')) {
				throw ParseError.expected("expected `>`");
			}
			TtElement.SubtreeElement rhs = src.expectSubtree();
			if(rhs == null) {
				throw ParseError.expected("expected subtree");
			}
			return new Rule(style, MetaTemplate.parsePattern(edition, lhs.children().iter()), MetaTemplate.parseTemplate(edition, rhs.children().iter()));
		}
	}

	private final List<Rule> rules;
	private final ParseError err;

	private DeclarativeMacro(List<Rule> rules, ParseError err) {
		this.rules = rules;
		this.err = err;
	}

	public static DeclarativeMacro fromErr(ParseError err) {
		return new DeclarativeMacro(List.of(), err);
	}

	/** The old macro_rules! m {} flavor: the token tree of the body, without its braces. */
	public static DeclarativeMacro parseMacroRules(TopSubtree tt, Function<SyntaxContext, Edition> ctxEdition) {
		//rust-analyzer parses the rules by hand, rather than by matching them with $($lhs:tt => $rhs:tt);*
		TtIter src = tt.iter();
		List<Rule> rules = new ArrayList<>();
		ParseError err = null;
		while(!src.isEmpty()) {
			try {
				rules.add(Rule.parse(ctxEdition, src));
			}
			catch(ParseError e) {
				err = e;
				break;
			}
			if(!src.expectChar(';')) {
				if(!src.isEmpty()) {
					err = ParseError.expected("expected `;`");
				}
				break;
			}
		}
		return new DeclarativeMacro(rules, validateAll(rules, err));
	}

	/** The new, unstable macro m {} flavor: with args, the body is the template of a single rule; without, a list of rules. */
	public static DeclarativeMacro parseMacro2(TopSubtree args, TopSubtree body, Function<SyntaxContext, Edition> ctxEdition) {
		List<Rule> rules = new ArrayList<>();
		ParseError err = null;
		if(args != null) {
			//the simple syntax: a function-like rule
			try {
				MetaTemplate lhs = MetaTemplate.parsePattern(ctxEdition, args.iter());
				MetaTemplate rhs = MetaTemplate.parseTemplate(ctxEdition, body.iter());
				rules.add(new Rule(MacroCallStyle.FN_LIKE, lhs, rhs));
			}
			catch(ParseError e) {
				err = e;
			}
		}
		else {
			TtIter src = body.iter();
			while(!src.isEmpty()) {
				try {
					rules.add(Rule.parse(ctxEdition, src));
				}
				catch(ParseError e) {
					err = e;
					break;
				}
				if(!src.expectAnyChar(';', ',')) {
					if(!src.isEmpty()) {
						err = ParseError.expected("expected `;` or `,` to delimit rules");
					}
					break;
				}
			}
		}
		return new DeclarativeMacro(rules, validateAll(rules, err));
	}

	private static ParseError validateAll(List<Rule> rules, ParseError err) {
		for(Rule rule : rules) {
			try {
				validate(rule.lhs);
			}
			catch(ParseError e) {
				return e;
			}
		}
		return err;
	}

	/** A repetition must not match an empty token tree (rustc's macro_rules.rs). */
	private static void validate(MetaTemplate pattern) throws ParseError {
		for(Op op : pattern.ops) {
			if(op instanceof SubtreeOp subtree) {
				validate(subtree.tokens());
			}
			else if(op instanceof Repeat repeat) {
				boolean lhsIsEmptySeq = repeat.separator() == null;
				if(lhsIsEmptySeq) {
					for(Op childOp : repeat.tokens().ops) {
						//vis is optional
						boolean empty = childOp instanceof Var var && var.kind() == MetaTemplate.MetaVarKind.VIS
								|| childOp instanceof Repeat childRepeat && (childRepeat.kind() == RepeatKind.ZERO_OR_MORE || childRepeat.kind() == RepeatKind.ZERO_OR_ONE);
						if(!empty) {
							lhsIsEmptySeq = false;
							break;
						}
					}
				}
				if(lhsIsEmptySeq) {
					throw ParseError.repetitionEmptyTokenTree();
				}
				validate(repeat.tokens());
			}
		}
	}

	/** The error in the rules, null if none; the rules before it are kept. */
	public ParseError err() {
		return err;
	}

	public int numRules() {
		return rules.size();
	}

	/** The call styles of the rules; fn-like if there is no rule. */
	public Set<MacroCallStyle> ruleStyles() {
		if(rules.isEmpty()) {
			return EnumSet.of(MacroCallStyle.FN_LIKE);
		}
		Set<MacroCallStyle> styles = EnumSet.noneOf(MacroCallStyle.class);
		for(Rule rule : rules) {
			styles.add(rule.style);
		}
		return styles;
	}

	/** The output of a call, and the index of the matched rule (null if none). */
	public record Expansion(TopSubtree tt, Integer matchedArm) {
	}

	/** The expansion of a call; marker changes the spans of the tokens of the macro definition (their hygiene context). */
	public ExpandResult<Expansion> expand(TopSubtree tt, UnaryOperator<Span> marker, MacroCallStyle callStyle, Span callSite) {
		ExpandResult<Expander.Expansion> result = Expander.expandRules(rules, tt, marker, callStyle, callSite);
		return new ExpandResult<>(new Expansion(result.value().tt(), result.value().matchedArm()), result.err());
	}

	/**
	 * The longest prefix of the token trees of the iterator that the parser reads as a fragment from the entry point; the
	 * iterator moves past it. An error if the parser reports one or stops inside a subtree.
	 */
	static ExpandResult<TokenTreesView> expectFragment(TtIter ttIter, PrefixEntryPoint entryPoint, DelimSpan delimSpan) {
		TokenTreesView buffer = ttIter.remaining();
		Output output = entryPoint.parse(ToParserInput.toParserInput(buffer, SyntaxContext::edition));
		Cursor cursor = buffer.cursor();
		boolean error = false;
		for(int i = 0; i < output.length(); i++) {
			switch(output.type(i)) {
			case Output.TOKEN: {
				int nInputTokens = output.inputTokens(i);
				if(output.kind(i) == SyntaxKind.LIFETIME_IDENT) {
					nInputTokens = 2;
				}
				for(int k = 0; k < nInputTokens; k++) {
					cursor.bumpOrEnd();
				}
				break;
			}
			case Output.FLOAT_SPLIT:
				//rust-analyzer does not split the tree here
				cursor.bumpOrEnd();
				break;
			case Output.ERROR:
				error = true;
				break;
			default:
				break;
			}
		}
		ExpandError err = null;
		if(error || !cursor.isRoot()) {
			TokenTree first = buffer.cursor().tokenTree();
			err = ExpandError.bindingError(first != null ? first.firstSpan() : delimSpan.close(), "expected " + entryPoint.debugName());
		}
		while(!cursor.isRoot()) {
			cursor.bumpOrEnd();
		}
		TokenTreesView result = cursor.crossed();
		ttIter.flatAdvanceTo(cursor);
		return new ExpandResult<>(result, err);
	}
}
