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

	//the node without the attributes and doc comments at its start, which are nodes before it in the trees of the AST diff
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
			if(child.isToken() && child.kind().isTrivia()) {
				continue;
			}
			start = false;
			print(child, false);
		}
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
		token(arguments.open());
		for(int i = 0; i < arguments.arguments().size(); i++) {
			if(i > 0) {
				text(",", SyntaxKind.COMMA);
			}
			print(arguments.arguments().get(i), false);
		}
		if(arguments.repeat() != null) {
			text(";", SyntaxKind.SEMICOLON);
			print(arguments.repeat(), false);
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
		//a trailing comma before a closing bracket, i.e., f(a, b,) and S { a, b, }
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
		if(lastKind == SyntaxKind.COMMA || lastKind == SyntaxKind.SEMICOLON || lastKind == SyntaxKind.COLON) {
			return kind == SyntaxKind.R_CURLY || !CLOSING.contains(kind);
		}
		if(lastKind == SyntaxKind.L_CURLY) {
			return kind != SyntaxKind.R_CURLY;
		}
		if(kind == SyntaxKind.R_CURLY) {
			return true;
		}
		//a match arm or a statement after a block, i.e., } _ => {}
		if(lastKind == SyntaxKind.R_CURLY) {
			return !NO_SPACE_BEFORE.contains(kind);
		}
		//a keyword after a bracket, i.e., for (i, v) in it and Kind::A(n) if n > 0, or before one, i.e., for (i, v) and match (a, b)
		if(keyword(kind) && CLOSING.contains(lastKind)) {
			return true;
		}
		if(keyword(lastKind) && lastKind != SyntaxKind.FN_KW && kind == SyntaxKind.L_PAREN) {
			return true;
		}
		if(kind == SyntaxKind.L_CURLY) {
			return !OPENING.contains(lastKind) && lastKind != SyntaxKind.BANG && lastKind != SyntaxKind.COLON2;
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
		//an operator between operands in an unparsed token tree, i.e., a + b in custom!(a + b)
		return parent.kind() == SyntaxKind.TOKEN_TREE && kind == SyntaxKind.PLUS;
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
			return CLOSING.contains(next.kind());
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
