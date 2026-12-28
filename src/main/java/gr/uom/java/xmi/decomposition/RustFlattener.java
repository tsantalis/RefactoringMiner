package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;

//the text of a Rust node on one line, from its tokens, with a canonical spacing, so that a formatting change (rustfmt, line breaks, trailing commas)
//does not change it, i.e., foo(a, b) for foo(\n    a,\n    b,\n); the statement strings keep the Rust syntax (decision D8 of the Rust model spike),
//and a macro call whose arguments parse as expressions prints them as expressions, i.e., assert_eq!(a + 1, b) for assert_eq!(a+1,b)
public class RustFlattener {
	private final String fileContent;
	private final StringBuilder sb = new StringBuilder();
	private RustSyntaxNode previous;

	private RustFlattener(String fileContent) {
		this.fileContent = fileContent;
	}

	public static String flatten(RustSyntaxNode node, String fileContent) {
		RustFlattener flattener = new RustFlattener(fileContent);
		flattener.print(node, true);
		return flattener.sb.toString();
	}

	//the operators spaced on both sides wherever they are, and the binary operators spaced in a binary expression
	private static final Set<SyntaxKind> SPACED = EnumSet.of(SyntaxKind.FAT_ARROW, SyntaxKind.THIN_ARROW, SyntaxKind.EQ, SyntaxKind.PLUSEQ, SyntaxKind.MINUSEQ,
			SyntaxKind.STAREQ, SyntaxKind.SLASHEQ, SyntaxKind.PERCENTEQ, SyntaxKind.AMPEQ, SyntaxKind.PIPEEQ, SyntaxKind.CARETEQ, SyntaxKind.SHLEQ, SyntaxKind.SHREQ,
			SyntaxKind.EQ2, SyntaxKind.NEQ, SyntaxKind.LTEQ, SyntaxKind.GTEQ, SyntaxKind.AMP2, SyntaxKind.PIPE2);
	private static final Set<SyntaxKind> BINARY = EnumSet.of(SyntaxKind.PLUS, SyntaxKind.MINUS, SyntaxKind.STAR, SyntaxKind.SLASH, SyntaxKind.PERCENT,
			SyntaxKind.SHL, SyntaxKind.SHR, SyntaxKind.CARET, SyntaxKind.PIPE, SyntaxKind.AMP, SyntaxKind.L_ANGLE, SyntaxKind.R_ANGLE);
	private static final Set<SyntaxKind> OPENING = EnumSet.of(SyntaxKind.L_PAREN, SyntaxKind.L_BRACK);
	private static final Set<SyntaxKind> CLOSING = EnumSet.of(SyntaxKind.R_PAREN, SyntaxKind.R_BRACK, SyntaxKind.R_CURLY);
	private static final Set<SyntaxKind> NO_SPACE_BEFORE = EnumSet.of(SyntaxKind.R_PAREN, SyntaxKind.R_BRACK, SyntaxKind.L_PAREN, SyntaxKind.L_BRACK,
			SyntaxKind.DOT, SyntaxKind.COLON2, SyntaxKind.QUESTION, SyntaxKind.COMMA, SyntaxKind.SEMICOLON, SyntaxKind.COLON, SyntaxKind.DOT2, SyntaxKind.DOT2EQ);

	//the node without the attributes and doc comments at its start, which are nodes before it in the trees of the AST diff, also when they belong to the expression
	//it starts with, i.e., #[cfg(unix)] log(p); and without the #[cfg] in it, i.e., of a match arm, which are the preprocessor statements of the class (D9)
	private void print(RustSyntaxNode node, boolean top) {
		if(node.isToken()) {
			token(node);
			return;
		}
		if(node.kind() == SyntaxKind.MACRO_CALL && macroCall(node)) {
			return;
		}
		boolean start = top;
		for(RustSyntaxNode child : node.children()) {
			if(start && !child.isToken() && (child.kind() == SyntaxKind.ATTR || child.kind() == SyntaxKind.DOC_COMMENT)) {
				continue;
			}
			if((child.isToken() && child.kind().isTrivia()) || isCfg(child)) {
				continue;
			}
			print(child, start);
			start = false;
		}
	}

	private static boolean isCfg(RustSyntaxNode node) {
		return node.kind() == SyntaxKind.ATTR && node.children().stream().anyMatch(child -> child.kind() == SyntaxKind.CFG_META);
	}

	//a macro call whose arguments parse as expressions, printed with the arguments as expressions, i.e., vec![1, 2] and println!("{}", x)
	private boolean macroCall(RustSyntaxNode macroCall) {
		RustMacroArguments arguments = RustMacroArguments.of(macroCall, fileContent);
		if(arguments == null) {
			return false;
		}
		for(RustSyntaxNode child : macroCall.children()) {
			if(child.kind() == SyntaxKind.TOKEN_TREE) {
				break;
			}
			if(!(child.isToken() && child.kind().isTrivia()) && child.kind() != SyntaxKind.ATTR && child.kind() != SyntaxKind.DOC_COMMENT) {
				print(child, false);
			}
		}
		if(arguments.open() == null) {
			print(arguments.arguments().get(0), false);
			return true;
		}
		token(arguments.open());
		for(int i = 0; i < arguments.arguments().size(); i++) {
			if(i > 0) {
				text(",", SyntaxKind.COMMA);
			}
			if(RustMacroArguments.isInlineSnapshot(arguments.arguments().get(i).start(), fileContent)) {
				text(i > 0 ? " @" : "@", SyntaxKind.AT);
			}
			print(arguments.arguments().get(i), false);
		}
		if(arguments.repeat() != null) {
			text(";", SyntaxKind.SEMICOLON);
			print(arguments.repeat(), false);
		}
		if(arguments.guard() != null) {
			print(arguments.guard(), false);
		}
		token(arguments.close());
		return true;
	}

	private void text(String text, SyntaxKind kind) {
		sb.append(text);
		previous = null;
		lastKind = kind;
	}

	private SyntaxKind lastKind;

	private void token(RustSyntaxNode token) {
		SyntaxKind kind = token.kind();
		if(kind.isTrivia() || kind == SyntaxKind.OUTER_DOC_COMMENT || kind == SyntaxKind.INNER_DOC_COMMENT) {
			return;
		}
		//a trailing comma before a closing bracket, i.e., f(a, b,), S { a, b, } and Iterator<Item = T,>
		if(kind == SyntaxKind.COMMA && nextIsClosing(token)) {
			return;
		}
		String text = fileContent.substring(token.start(), token.end());
		if(lastKind != null && space(token, kind, text)) {
			sb.append(' ');
		}
		sb.append(text);
		previous = token;
		lastKind = kind;
	}

	private boolean space(RustSyntaxNode token, SyntaxKind kind, String text) {
		String last = sb.length() > 0 ? String.valueOf(sb.charAt(sb.length() - 1)) : "";
		SyntaxKind lastKind = this.lastKind;
		//two tokens of a token tree that does not parse, i.e., info_span!("parse", ?self) and quote! { #a + 1 }, spaced as in the source, since rustfmt keeps it as it is;
		//a line break after an opening bracket, before a closing one or before a . or ? of a chain, i.e., quote! { Builder::new()\n.build() }, is not a space
		if(previous != null && token.parent().kind() == SyntaxKind.TOKEN_TREE && previous.parent().kind() == SyntaxKind.TOKEN_TREE) {
			if(previous.end() == token.start() || OPENING.contains(lastKind) || (CLOSING.contains(kind) && kind != SyntaxKind.R_CURLY)) {
				return false;
			}
			return !((kind == SyntaxKind.DOT || kind == SyntaxKind.QUESTION) && fileContent.substring(previous.end(), token.start()).contains("\n"));
		}
		//the braces of a use tree list, i.e., use std::{fmt, io}
		if((lastKind == SyntaxKind.L_CURLY && previous != null && previous.parent().kind() == SyntaxKind.USE_TREE_LIST) ||
				(kind == SyntaxKind.R_CURLY && token.parent().kind() == SyntaxKind.USE_TREE_LIST)) {
			return false;
		}
		if(lastKind == SyntaxKind.COMMA || lastKind == SyntaxKind.SEMICOLON || lastKind == SyntaxKind.COLON) {
			return kind == SyntaxKind.R_CURLY || !CLOSING.contains(kind);
		}
		if(lastKind == SyntaxKind.L_CURLY) {
			return kind != SyntaxKind.R_CURLY;
		}
		if(kind == SyntaxKind.R_CURLY) {
			return true;
		}
		//the closing bar of closure parameters, i.e., |&S { a, .. }| a
		if(kind == SyntaxKind.PIPE && closureParameters(token) && token == lastSignificantChild(token.parent())) {
			return false;
		}
		//after a lifetime or a label, i.e., &'a [u8], &'a &'b T and break 'search *v, but not before a closing bracket or a separator, i.e., Ref<'a>
		if(lastKind == SyntaxKind.LIFETIME_IDENT) {
			return (OPENING.contains(kind) || !NO_SPACE_BEFORE.contains(kind)) && kind != SyntaxKind.R_ANGLE;
		}
		//the generic parameters of a for binder or an impl, i.e., for<'b> FnMut(&'b T) and impl<T> Trait for S<T>, and the captures of use<'a>
		if(kind == SyntaxKind.L_ANGLE && token.parent() != null &&
				(token.parent().kind() == SyntaxKind.GENERIC_PARAM_LIST || token.parent().kind() == SyntaxKind.USE_BOUND_GENERIC_ARGS)) {
			return false;
		}
		if(lastKind == SyntaxKind.R_ANGLE && previous != null && previous.parent().kind() == SyntaxKind.GENERIC_PARAM_LIST &&
				previous.parent().parent() != null && (previous.parent().parent().kind() == SyntaxKind.FOR_BINDER || previous.parent().parent().kind() == SyntaxKind.IMPL)) {
			return !NO_SPACE_BEFORE.contains(kind);
		}
		//a match arm or a statement after a block, i.e., } _ => {} and } (a, b) => {}, but not the arguments of a call or an index
		if(lastKind == SyntaxKind.R_CURLY) {
			if(OPENING.contains(kind)) {
				return token.parent().kind() != SyntaxKind.ARG_LIST && token.parent().kind() != SyntaxKind.INDEX_EXPR;
			}
			return !NO_SPACE_BEFORE.contains(kind);
		}
		//after an attribute, i.e., #[cfg(unix)] #[inline] f()
		if(lastKind == SyntaxKind.R_BRACK && previous != null && previous.parent().kind() == SyntaxKind.ATTR) {
			return !NO_SPACE_BEFORE.contains(kind);
		}
		//macro_rules! m and pub(crate) x
		if(kind == SyntaxKind.BANG && token.parent().kind() == SyntaxKind.MACRO_RULES) {
			return false;
		}
		if(previous != null && ((lastKind == SyntaxKind.BANG && previous.parent().kind() == SyntaxKind.MACRO_RULES) ||
				(lastKind == SyntaxKind.R_PAREN && previous.parent().kind() == SyntaxKind.VISIBILITY_INNER))) {
			return !NO_SPACE_BEFORE.contains(kind);
		}
		//a keyword after a bracket, a type or a ?, i.e., for (i, v) in it, Kind::A(n) if n > 0, p as *const Cell<T> as usize and f()? else { … },
		//or before a bracket, i.e., for (i, v), match (a, b), let [a, b] and &mut [u8]
		if(keyword(kind) && (CLOSING.contains(lastKind) || lastKind == SyntaxKind.R_ANGLE || lastKind == SyntaxKind.QUESTION)) {
			return true;
		}
		if(keyword(lastKind) && lastKind != SyntaxKind.FN_KW && lastKind != SyntaxKind.PUB_KW && lastKind != SyntaxKind.CFG_KW &&
				lastKind != SyntaxKind.CFG_ATTR_KW && OPENING.contains(kind)) {
			return true;
		}
		//a brace after a macro name is spaced, i.e., thread_local! { … }, as rustfmt keeps it in most code
		//but not after a prefix operator, i.e., &{ … }
		if(kind == SyntaxKind.L_CURLY) {
			boolean prefix = previous != null && (previous.parent().kind() == SyntaxKind.REF_EXPR || previous.parent().kind() == SyntaxKind.PREFIX_EXPR) && !keyword(lastKind);
			return !OPENING.contains(lastKind) && lastKind != SyntaxKind.COLON2 && !prefix;
		}
		if(spaced(token, kind) || (previous != null && spaced(previous, lastKind))) {
			return true;
		}
		//the parameters of a closure, i.e., move |x| x + 1
		if(kind == SyntaxKind.PIPE && closureParameters(token) && token == token.parent().firstChild()) {
			return word(last);
		}
		if(previous != null && lastKind == SyntaxKind.PIPE && closureParameters(previous) && previous == lastSignificantChild(previous.parent())) {
			return true;
		}
		if(NO_SPACE_BEFORE.contains(kind) || OPENING.contains(lastKind) || lastKind == SyntaxKind.DOT || lastKind == SyntaxKind.COLON2 ||
				lastKind == SyntaxKind.POUND || lastKind == SyntaxKind.DOT2 || lastKind == SyntaxKind.DOT2EQ) {
			return false;
		}
		//a keyword before an operator or a bracket, i.e., return -x, &mut [u8] and in &v; the call of self(…) or Self(…) is not spaced
		if(keyword(lastKind)) {
			return true;
		}
		return word(last) && !text.isEmpty() && word(text.substring(0, 1));
	}

	//an operator spaced at its place: a binary operator of a binary expression, a + in type bounds, or an operator spaced everywhere
	private static boolean spaced(RustSyntaxNode token, SyntaxKind kind) {
		if(SPACED.contains(kind)) {
			return true;
		}
		RustSyntaxNode parent = token.parent();
		if(parent == null) {
			return false;
		}
		if(BINARY.contains(kind) && parent.kind() == SyntaxKind.BIN_EXPR) {
			return true;
		}
		if(kind == SyntaxKind.PLUS && (parent.kind() == SyntaxKind.TYPE_BOUND_LIST)) {
			return true;
		}
		//the alternatives of a pattern and a binding of a subpattern, i.e., A(_) | B and x @ 1..=9
		if((kind == SyntaxKind.PIPE && parent.kind() == SyntaxKind.OR_PAT) || (kind == SyntaxKind.AT && parent.kind() == SyntaxKind.IDENT_PAT)) {
			return true;
		}
		return false;
	}

	private static boolean closureParameters(RustSyntaxNode token) {
		RustSyntaxNode parent = token.parent();
		return parent != null && parent.kind() == SyntaxKind.PARAM_LIST && parent.parent() != null && parent.parent().kind() == SyntaxKind.CLOSURE_EXPR;
	}

	private static RustSyntaxNode lastSignificantChild(RustSyntaxNode node) {
		List<RustSyntaxNode> children = node.children();
		for(int i = children.size() - 1; i >= 0; i--) {
			if(!(children.get(i).isToken() && children.get(i).kind().isTrivia())) {
				return children.get(i);
			}
		}
		return null;
	}

	private static boolean nextIsClosing(RustSyntaxNode token) {
		for(RustSyntaxNode next = token.nextToken(); next != null; next = next.nextToken()) {
			if(next.kind().isTrivia()) {
				continue;
			}
			return CLOSING.contains(next.kind()) || (next.kind() == SyntaxKind.R_ANGLE &&
					(next.parent().kind() == SyntaxKind.GENERIC_ARG_LIST || next.parent().kind() == SyntaxKind.GENERIC_PARAM_LIST));
		}
		return false;
	}

	private static boolean keyword(SyntaxKind kind) {
		return kind != null && kind.name().endsWith("_KW") && kind != SyntaxKind.SELF_KW && kind != SyntaxKind.SELF_TYPE_KW &&
				kind != SyntaxKind.SUPER_KW && kind != SyntaxKind.CRATE_KW && kind != SyntaxKind.TRUE_KW && kind != SyntaxKind.FALSE_KW;
	}

	private static boolean word(String s) {
		if(s.isEmpty()) {
			return false;
		}
		char c = s.charAt(0);
		return Character.isLetterOrDigit(c) || c == '_' || c == '\'' || c == '"' || c == '#';
	}

	//the texts of the arguments of a list of nodes, i.e., the arguments of a call
	static List<String> flatten(List<RustSyntaxNode> nodes, String fileContent) {
		List<String> texts = new ArrayList<>();
		for(RustSyntaxNode node : nodes) {
			texts.add(flatten(node, fileContent));
		}
		return texts;
	}
}
