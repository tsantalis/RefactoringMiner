package extension.base.lang.rust.mbe;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import extension.base.lang.rust.Edition;
import extension.base.lang.rust.tt.Delimiter;
import extension.base.lang.rust.tt.DelimiterKind;
import extension.base.lang.rust.tt.Ident;
import extension.base.lang.rust.tt.IdentKind;
import extension.base.lang.rust.tt.Leaf;
import extension.base.lang.rust.tt.Literal;
import extension.base.lang.rust.tt.Punct;
import extension.base.lang.rust.tt.Span;
import extension.base.lang.rust.tt.SyntaxContext;
import extension.base.lang.rust.tt.TtElement;
import extension.base.lang.rust.tt.TtElement.LeafElement;
import extension.base.lang.rust.tt.TtElement.SubtreeElement;
import extension.base.lang.rust.tt.TtIter;

/**
 * A side of a rule of a declarative macro: the pattern, left of =>, which is matched with the input, or the template, right of
 * it, which makes the output. It has the shape of a token tree, with $var and $(repeat)* recognized. Ported from rust-analyzer
 * crates/mbe/src/parser.rs (MIT OR Apache-2.0).
 */
final class MetaTemplate {
	final List<Op> ops;

	private MetaTemplate(List<Op> ops) {
		this.ops = ops;
	}

	enum Mode {
		PATTERN, TEMPLATE
	}

	enum RepeatKind {
		ZERO_OR_MORE, ONE_OR_MORE, ZERO_OR_ONE
	}

	/** The fragment specifier of a metavariable; EXPR matches with the rules of edition 2024, EXPR_2021 with the earlier ones. */
	enum MetaVarKind {
		PATH, TY, PAT, PAT_PARAM, STMT, BLOCK, META, ITEM, VIS, EXPR, EXPR_2021, IDENT, TT, LIFETIME, LITERAL
	}

	sealed interface Op {
	}

	/** $name:kind; kind is null in a template, or for an unknown specifier. */
	record Var(String name, MetaVarKind kind, Span id) implements Op {
	}

	record Ignore(String name, Span id) implements Op {
	}

	record Index(int depth) implements Op {
	}

	record Len(int depth) implements Op {
	}

	record Count(String name, int depth) implements Op {
	}

	record Concat(List<ConcatElement> elements, Span span) implements Op {
	}

	/** $( tokens ) separator kind; separator is null if there is none. */
	record Repeat(MetaTemplate tokens, RepeatKind kind, Separator separator) implements Op {
	}

	record SubtreeOp(MetaTemplate tokens, Delimiter delimiter) implements Op {
	}

	record LiteralOp(Literal literal) implements Op {
	}

	/** One to three glued punctuations. */
	record PunctOp(List<Punct> puncts) implements Op {
	}

	record IdentOp(Ident ident) implements Op {
	}

	/** An element of ${concat(...)}: an identifier, a $variable or a literal. */
	record ConcatElement(Ident ident, boolean isVar, Literal literal) {
	}

	/** The separator of a repetition; two separators are equal if their texts are. */
	sealed interface Separator {
		boolean sameText(Separator other);
	}

	record LiteralSeparator(Literal literal) implements Separator {
		public boolean sameText(Separator other) {
			return other instanceof LiteralSeparator o && o.literal.textAndSuffix().equals(literal.textAndSuffix());
		}
	}

	record IdentSeparator(Ident ident) implements Separator {
		public boolean sameText(Separator other) {
			return other instanceof IdentSeparator o && o.ident.sym().equals(ident.sym());
		}
	}

	record PunctsSeparator(List<Punct> puncts) implements Separator {
		public boolean sameText(Separator other) {
			return other instanceof PunctsSeparator o && chars(o.puncts).equals(chars(puncts));
		}
	}

	record LifetimeSeparator(Punct quote, Ident ident) implements Separator {
		public boolean sameText(Separator other) {
			return other instanceof LifetimeSeparator o && o.ident.sym().equals(ident.sym());
		}
	}

	static String chars(List<Punct> puncts) {
		StringBuilder sb = new StringBuilder();
		for(Punct punct : puncts) {
			sb.append(punct.ch());
		}
		return sb.toString();
	}

	static MetaTemplate parsePattern(Function<SyntaxContext, Edition> edition, TtIter pattern) throws ParseError {
		return parse(edition, pattern, Mode.PATTERN);
	}

	static MetaTemplate parseTemplate(Function<SyntaxContext, Edition> edition, TtIter template) throws ParseError {
		return parse(edition, template, Mode.TEMPLATE);
	}

	private static MetaTemplate parse(Function<SyntaxContext, Edition> edition, TtIter src, Mode mode) throws ParseError {
		List<Op> result = new ArrayList<>();
		TtElement first;
		while((first = src.peek()) != null) {
			result.add(nextOp(edition, first, src, mode));
		}
		return new MetaTemplate(result);
	}

	/** An optional unsafe, then attr() or derive() before the pattern of a rule. */
	static MacroCallStyle parseRuleStyle(TtIter src) throws ParseError {
		if(src.peek() instanceof LeafElement leaf && leaf.leaf() instanceof Ident ident && ident.sym().equals("unsafe")) {
			src.next();
		}
		if(src.peek() instanceof LeafElement leaf && leaf.leaf() instanceof Ident ident) {
			if(ident.sym().equals("attr") || ident.sym().equals("derive")) {
				src.next();
				//attr(..) rules with attribute arguments are not supported, as in rust-analyzer
				if(src.expectSubtree() == null) {
					throw ParseError.expected("expected `()`");
				}
				return ident.sym().equals("attr") ? MacroCallStyle.ATTR : MacroCallStyle.DERIVE;
			}
		}
		return MacroCallStyle.FN_LIKE;
	}

	private static Op nextOp(Function<SyntaxContext, Edition> edition, TtElement firstPeeked, TtIter src, Mode mode) throws ParseError {
		if(firstPeeked instanceof LeafElement leafElement) {
			Leaf leaf = leafElement.leaf();
			if(leaf instanceof Punct p && p.ch() == '$') {
				src.next();
				//the $ itself is a valid token inside macro_rules
				TtElement second = src.next();
				if(second == null) {
					return new PunctOp(List.of(p));
				}
				if(second instanceof SubtreeElement subtree) {
					switch(subtree.subtree().delimiter().kind()) {
					case PARENTHESIS: {
						Object[] repeat = parseRepeat(src);
						MetaTemplate tokens = parse(edition, subtree.children().iter(), mode);
						return new Repeat(tokens, (RepeatKind)repeat[1], (Separator)repeat[0]);
					}
					case BRACE:
						if(mode == Mode.TEMPLATE) {
							Op op = parseMetavarExpr(subtree.children().iter());
							if(op == null) {
								throw ParseError.unexpected("invalid metavariable expression");
							}
							return op;
						}
						throw ParseError.unexpected("`${}` metavariable expressions are not allowed in matchers");
					default:
						throw ParseError.expected("expected `$()` repetition or `${}` expression");
					}
				}
				Leaf secondLeaf = ((LeafElement)second).leaf();
				if(secondLeaf instanceof Ident ident) {
					if(ident.sym().equals("crate")) {
						//$crate is resolved when the path is lowered
						return new IdentOp(new Ident("$crate", ident.span(), IdentKind.NORMAL));
					}
					MetaVarKind kind = eatFragmentKind(edition, src, mode);
					return new Var(ident.sym(), kind, ident.span());
				}
				if(secondLeaf instanceof Literal lit && isBooleanLiteral(lit)) {
					MetaVarKind kind = eatFragmentKind(edition, src, mode);
					return new Var(lit.textAndSuffix(), kind, lit.span());
				}
				if(secondLeaf instanceof Punct punct && punct.ch() == '$') {
					if(mode == Mode.PATTERN) {
						throw ParseError.unexpected("`$$` is not allowed on the pattern side");
					}
					return new PunctOp(List.of(punct));
				}
				throw ParseError.expected("expected ident");
			}
			if(leaf instanceof Literal literal) {
				src.next();
				return new LiteralOp(literal);
			}
			if(leaf instanceof Ident ident) {
				src.next();
				return new IdentOp(ident);
			}
			//there is at least one punctuation
			return new PunctOp(src.expectGluedPunct());
		}
		SubtreeElement subtree = (SubtreeElement)firstPeeked;
		src.next();
		MetaTemplate tokens = parse(edition, subtree.children().iter(), mode);
		return new SubtreeOp(tokens, subtree.subtree().delimiter());
	}

	private static MetaVarKind eatFragmentKind(Function<SyntaxContext, Edition> edition, TtIter src, Mode mode) throws ParseError {
		if(mode != Mode.PATTERN) {
			return null;
		}
		if(!src.expectChar(':')) {
			throw ParseError.unexpected("missing fragment specifier");
		}
		Ident ident = src.expectIdent();
		if(ident == null) {
			throw ParseError.unexpected("missing fragment specifier");
		}
		switch(ident.sym()) {
		case "path": return MetaVarKind.PATH;
		case "ty": return MetaVarKind.TY;
		case "pat": return edition.apply(ident.span().ctx()).atLeast2021() ? MetaVarKind.PAT : MetaVarKind.PAT_PARAM;
		case "pat_param": return MetaVarKind.PAT_PARAM;
		case "stmt": return MetaVarKind.STMT;
		case "block": return MetaVarKind.BLOCK;
		case "meta": return MetaVarKind.META;
		case "item": return MetaVarKind.ITEM;
		case "vis": return MetaVarKind.VIS;
		case "expr": return edition.apply(ident.span().ctx()).atLeast2024() ? MetaVarKind.EXPR : MetaVarKind.EXPR_2021;
		case "expr_2021": return MetaVarKind.EXPR_2021;
		case "ident": return MetaVarKind.IDENT;
		case "tt": return MetaVarKind.TT;
		case "lifetime": return MetaVarKind.LIFETIME;
		case "literal": return MetaVarKind.LITERAL;
		default: return null;
		}
	}

	private static boolean isBooleanLiteral(Literal lit) {
		return lit.textAndSuffix().equals("true") || lit.textAndSuffix().equals("false");
	}

	/** The separator (null if none) and the kind of a repetition, after its parentheses. */
	private static Object[] parseRepeat(TtIter src) throws ParseError {
		Separator separator = new PunctsSeparator(new ArrayList<>());
		TtElement tt;
		while((tt = src.next()) != null) {
			if(!(tt instanceof LeafElement leafElement)) {
				throw ParseError.invalidRepeat();
			}
			Leaf leaf = leafElement.leaf();
			boolean hasSep = !(separator instanceof PunctsSeparator puncts) || !puncts.puncts().isEmpty();
			if(leaf instanceof Ident ident) {
				if(separator instanceof PunctsSeparator puncts && puncts.puncts().isEmpty()) {
					separator = new IdentSeparator(ident);
				}
				else if(separator instanceof PunctsSeparator puncts && puncts.puncts().size() == 1 && puncts.puncts().get(0).ch() == '\'') {
					separator = new LifetimeSeparator(puncts.puncts().get(0), ident);
				}
				else {
					throw ParseError.invalidRepeat();
				}
			}
			else if(leaf instanceof Literal lit) {
				if(hasSep) {
					throw ParseError.invalidRepeat();
				}
				separator = new LiteralSeparator(lit);
			}
			else {
				Punct punct = (Punct)leaf;
				RepeatKind kind;
				switch(punct.ch()) {
				case '*': kind = RepeatKind.ZERO_OR_MORE; break;
				case '+': kind = RepeatKind.ONE_OR_MORE; break;
				case '?': kind = RepeatKind.ZERO_OR_ONE; break;
				default:
					if(separator instanceof PunctsSeparator puncts && puncts.puncts().size() < 3) {
						puncts.puncts().add(punct);
						continue;
					}
					throw ParseError.invalidRepeat();
				}
				if(separator instanceof PunctsSeparator puncts) {
					separator = new PunctsSeparator(List.copyOf(puncts.puncts()));
				}
				return new Object[] {hasSep ? separator : null, kind};
			}
		}
		throw ParseError.invalidRepeat();
	}

	/** ${ignore($x)}, ${index(d)}, ${len(d)}, ${count($x, d)} or ${concat(...)}; null if invalid. */
	private static Op parseMetavarExpr(TtIter src) {
		Ident func = src.expectIdent();
		if(func == null) {
			return null;
		}
		SubtreeElement args = src.expectSubtree();
		if(args == null || args.subtree().delimiter().kind() != DelimiterKind.PARENTHESIS) {
			return null;
		}
		TtIter argsIter = args.children().iter();
		Op op;
		switch(func.sym()) {
		case "ignore": {
			if(!argsIter.expectDollar()) {
				return null;
			}
			Ident ident = argsIter.expectIdent();
			if(ident == null) {
				return null;
			}
			op = new Ignore(ident.sym(), ident.span());
			break;
		}
		case "index":
		case "len": {
			int depth = parseDepth(argsIter);
			if(depth < 0) {
				return null;
			}
			op = func.sym().equals("index") ? new Index(depth) : new Len(depth);
			break;
		}
		case "count": {
			if(!argsIter.expectDollar()) {
				return null;
			}
			Ident ident = argsIter.expectIdent();
			if(ident == null) {
				return null;
			}
			int depth = 0;
			if(tryEat(argsIter, ',')) {
				depth = parseDepth(argsIter);
				if(depth < 0) {
					return null;
				}
			}
			op = new Count(ident.sym(), depth);
			break;
		}
		case "concat": {
			List<ConcatElement> elements = new ArrayList<>();
			TtElement next;
			while((next = argsIter.peek()) != null) {
				if(next instanceof LeafElement leaf && leaf.leaf() instanceof Literal lit) {
					argsIter.next();
					elements.add(new ConcatElement(null, false, lit));
				}
				else {
					boolean isVar = tryEat(argsIter, '$');
					Ident ident = argsIter.expectIdentOrUnderscore();
					if(ident == null) {
						return null;
					}
					elements.add(new ConcatElement(ident, isVar, null));
				}
				if(!argsIter.isEmpty() && !argsIter.expectComma()) {
					return null;
				}
			}
			if(elements.size() < 2) {
				return null;
			}
			op = new Concat(elements, func.span());
			break;
		}
		default:
			return null;
		}
		if(argsIter.next() != null) {
			return null;
		}
		return op;
	}

	/** The depth of a metavariable expression, 0 if there is none, -1 if invalid. */
	private static int parseDepth(TtIter src) {
		if(src.isEmpty()) {
			return 0;
		}
		Leaf leaf = src.expectLiteral();
		//suffixes are not allowed
		if(leaf instanceof Literal lit && lit.suffix().isEmpty()) {
			try {
				int depth = Integer.parseInt(lit.text());
				return depth < 0 ? -1 : depth;
			}
			catch(NumberFormatException e) {
				return -1;
			}
		}
		return -1;
	}

	private static boolean tryEat(TtIter src, char ch) {
		if(src.peek() instanceof LeafElement leaf && leaf.leaf() instanceof Punct punct && punct.ch() == ch) {
			src.next();
			return true;
		}
		return false;
	}
}
