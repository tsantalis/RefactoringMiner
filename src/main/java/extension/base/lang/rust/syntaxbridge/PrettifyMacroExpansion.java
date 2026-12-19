package extension.base.lang.rust.syntaxbridge;

import static extension.base.lang.rust.SyntaxKind.*;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import extension.base.lang.rust.Preorder;
import extension.base.lang.rust.RustParser.Parse;
import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;

/**
 * The text of a macro expansion with whitespace between the tokens that need it, newlines and indentation: ported from
 * rust-analyzer crates/syntax-bridge/src/prettify_macro_expansion.rs (MIT OR Apache-2.0). rust-analyzer inserts whitespace
 * tokens into a copy of the tree with its SyntaxEditor; the port gives the text of that tree. As in the editor, the
 * insertions at the same place come out in the reverse order of their making (each one goes next to the element), and an
 * insertion before an element is an insertion after its previous sibling, or at the start of its parent.
 */
public final class PrettifyMacroExpansion {
	private PrettifyMacroExpansion() {
	}

	/** The whitespace to insert. */
	private record Insert(boolean isSpace, int indent, boolean isNewline) {
		static Insert space() {
			return new Insert(true, 0, false);
		}

		static Insert indent(int indent) {
			return new Insert(false, indent, false);
		}

		static Insert newline() {
			return new Insert(false, 0, true);
		}

		String text() {
			return isSpace ? " " : isNewline ? "\n" : "    ".repeat(indent);
		}
	}

	private static final class Mods {
		/** The insertions after an element, in the order of their making. */
		final Map<RustSyntaxNode, List<Insert>> after = new IdentityHashMap<>();
		/** The insertions at the start of a node. */
		final Map<RustSyntaxNode, List<Insert>> firstChild = new IdentityHashMap<>();

		void after(RustSyntaxNode element, Insert insert) {
			if(insert.indent == 0 && !insert.isSpace && !insert.isNewline) {
				//Indent(0) inserts nothing
				return;
			}
			after.computeIfAbsent(element, e -> new ArrayList<>()).add(insert);
		}

		void before(RustSyntaxNode element, Insert insert) {
			if(insert.indent == 0 && !insert.isSpace && !insert.isNewline) {
				return;
			}
			RustSyntaxNode previous = element.prevSibling();
			if(previous != null) {
				after(previous, insert);
			}
			else {
				firstChild.computeIfAbsent(element.parent(), e -> new ArrayList<>()).add(insert);
			}
		}
	}

	/**
	 * The text of the tree with whitespace inserted. dollarCrateReplacement gives the text that replaces a $crate token, or null
	 * to keep it.
	 */
	public static String prettifyMacroExpansion(Parse parse, Function<RustSyntaxNode, String> dollarCrateReplacement) {
		RustSyntaxNode syn = parse.root;
		int indent = 0;
		SyntaxKind last = null;
		Mods mods = new Mods();
		Map<RustSyntaxNode, String> replacements = new IdentityHashMap<>();
		Preorder preorder = new Preorder(syn);
		Preorder.WalkEvent event;
		while((event = preorder.next()) != null) {
			RustSyntaxNode element = event.element();
			if(!event.enter() && !element.isToken()) {
				RustSyntaxNode parent = element.parent();
				//rowan's last_child is the last child node, tokens aside
				boolean isLastChild = parent != null && lastChildNode(parent) == element;
				boolean isAlwaysNewline = element.kind() == ATTR;
				boolean isNonLastNewline;
				switch(element.kind()) {
				case MATCH_ARM: case STRUCT: case ENUM: case UNION: case FN: case IMPL: case MACRO_RULES: case EXTERN_BLOCK: case EXTERN_CRATE: case MODULE:
					isNonLastNewline = true;
					break;
				case EXPR_STMT:
					RustSyntaxNode lastToken = element.lastToken();
					isNonLastNewline = lastToken != null && lastToken.kind() == R_CURLY;
					break;
				default:
					isNonLastNewline = false;
				}
				if((!isLastChild && isNonLastNewline) || isAlwaysNewline) {
					mods.after(element, Insert.indent(indent));
					if(parent != null) {
						mods.after(element, Insert.newline());
					}
				}
				continue;
			}
			if(!event.enter() || !element.isToken()) {
				continue;
			}
			RustSyntaxNode tok = element;
			String text = parse.text(tok);
			if(tok.kind() == IDENT && text.equals("$crate")) {
				String replacement = dollarCrateReplacement.apply(tok);
				if(replacement != null) {
					replacements.put(tok, replacement);
				}
			}
			RustSyntaxNode next = tok.nextToken();
			SyntaxKind kind = tok.kind();
			final SyntaxKind lastKind = last;
			Predicate<Predicate<SyntaxKind>> isNextOrFalse = f -> next != null && f.test(next.kind());
			if(isText(kind) && isNextOrFalse.test(it -> !it.isPunct() || it == UNDERSCORE || it == POUND || it == L_CURLY)) {
				mods.after(tok, Insert.space());
			}
			else if(kind == L_CURLY && (next == null || next.kind() != R_CURLY)) {
				indent++;
				mods.after(tok, Insert.indent(indent));
				mods.after(tok, Insert.newline());
			}
			else if(kind == R_CURLY && (lastKind == null || lastKind != L_CURLY)) {
				indent = Math.max(indent - 1, 0);
				mods.before(tok, Insert.indent(indent));
				mods.before(tok, Insert.newline());
			}
			else if(kind == R_CURLY && next != null && next.kind() == ELSE_KW) {
				mods.before(tok, Insert.indent(indent));
				mods.before(tok, Insert.newline());
			}
			else if(kind == LIFETIME_IDENT && (next == null || isText(next.kind()))) {
				mods.after(tok, Insert.space());
			}
			else if(kind == AS_KW || kind == DYN_KW || kind == IMPL_KW || kind == CONST_KW || kind == MUT_KW || kind == LET_KW || kind == MATCH_KW) {
				mods.after(tok, Insert.space());
			}
			else if(kind == SEMICOLON && (next == null || next.kind() != R_CURLY)) {
				mods.after(tok, Insert.indent(indent));
				if(tok.end() != syn.end()) {
					mods.after(tok, Insert.newline());
				}
			}
			else if(kind == EQ && lastKind != null && next != null) {
				//for => in macro_rules!, which is parsed as two symbols
				SyntaxKind nextKind = next.kind();
				if(lastKind == EQ || nextKind == EQ) {
				}
				else if(lastKind == BANG || lastKind == PERCENT || lastKind == AMP || lastKind == STAR || lastKind == PLUS || lastKind == MINUS ||
						lastKind == SLASH || lastKind == L_ANGLE || lastKind == R_ANGLE || lastKind == CARET || lastKind == PIPE || lastKind == DOT) {
					//..= += and so on
				}
				else if(nextKind == R_ANGLE) {
					mods.before(tok, Insert.space());
					mods.after(next, Insert.space());
				}
				else {
					mods.before(tok, Insert.space());
					mods.after(tok, Insert.space());
				}
			}
			else if(kind == THIN_ARROW || kind == FAT_ARROW) {
				mods.before(tok, Insert.space());
				mods.after(tok, Insert.space());
			}
			else if(kind == COLON && isNextOrFalse.test(it -> it != COLON) && lastKind != null && lastKind != COLON) {
				if(isNextOrFalse.test(it -> it != WHITESPACE)) {
					mods.after(tok, Insert.space());
				}
			}
			else if(kind == BANG && lastKind == MACRO_RULES_KW && isNextOrFalse.test(PrettifyMacroExpansion::isText)) {
				mods.after(tok, Insert.space());
			}
			else if(kind == COMMA && tok.parent() != null && tok.parent().kind() != MATCH_ARM) {
				if(isNextOrFalse.test(it -> it != R_BRACK && it != R_PAREN && it != R_CURLY && it != COMMA && it != WHITESPACE)) {
					mods.after(tok, Insert.space());
				}
			}
			last = kind;
		}
		RustSyntaxNode lastToken = syn.lastToken();
		RustSyntaxNode deleted = lastToken != null && lastToken.kind() == WHITESPACE ? lastToken : null;
		StringBuilder sb = new StringBuilder();
		render(sb, syn, parse, mods, replacements, deleted);
		return sb.toString();
	}

	private static void render(StringBuilder sb, RustSyntaxNode element, Parse parse, Mods mods, Map<RustSyntaxNode, String> replacements, RustSyntaxNode deleted) {
		if(element.isToken()) {
			if(element != deleted) {
				String replacement = replacements.get(element);
				sb.append(replacement != null ? replacement : parse.text(element));
			}
		}
		else {
			appendReversed(sb, mods.firstChild.get(element));
			for(RustSyntaxNode child : element.children()) {
				render(sb, child, parse, mods, replacements, deleted);
			}
		}
		appendReversed(sb, mods.after.get(element));
	}

	private static void appendReversed(StringBuilder sb, List<Insert> inserts) {
		if(inserts != null) {
			for(int i = inserts.size() - 1; i >= 0; i--) {
				sb.append(inserts.get(i).text());
			}
		}
	}

	private static RustSyntaxNode lastChildNode(RustSyntaxNode node) {
		List<RustSyntaxNode> children = node.children();
		for(int i = children.size() - 1; i >= 0; i--) {
			if(!children.get(i).isToken()) {
				return children.get(i);
			}
		}
		return null;
	}

	/** Identifiers, the keywords of all editions, literals and _. */
	private static boolean isText(SyntaxKind kind) {
		return kind.isAnyIdentifier() || kind.isLiteral() || kind == UNDERSCORE;
	}
}
