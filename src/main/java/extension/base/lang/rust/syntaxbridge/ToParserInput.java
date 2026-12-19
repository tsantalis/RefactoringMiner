package extension.base.lang.rust.syntaxbridge;

import static extension.base.lang.rust.SyntaxKind.*;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import extension.base.lang.rust.Edition;
import extension.base.lang.rust.Input;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.tt.Cursor;
import extension.base.lang.rust.tt.Ident;
import extension.base.lang.rust.tt.Literal;
import extension.base.lang.rust.tt.Punct;
import extension.base.lang.rust.tt.Spacing;
import extension.base.lang.rust.tt.Subtree;
import extension.base.lang.rust.tt.SyntaxContext;
import extension.base.lang.rust.tt.TokenTree;
import extension.base.lang.rust.tt.TokenTreesView;

/**
 * The input of the parser from token trees, i.e., from a macro expansion: each token with the edition of its hygiene context.
 * Ported from rust-analyzer crates/syntax-bridge/src/to_parser_input.rs (MIT OR Apache-2.0).
 */
public final class ToParserInput {
	private ToParserInput() {
	}

	public static Input toParserInput(TokenTreesView buffer, Function<SyntaxContext, Edition> spanToEdition) {
		Input result = new Input(buffer.len());
		Cursor current = buffer.cursor();
		Map<SyntaxContext, Edition> cache = new HashMap<>();
		Function<SyntaxContext, Edition> ctxEdition = ctx -> cache.computeIfAbsent(ctx, spanToEdition);
		while(!current.eof()) {
			TokenTree tt = current.tokenTree();
			//a lifetime is a quote and an identifier
			if(tt instanceof Punct punct && punct.ch() == '\'') {
				current.bump();
				if(current.tokenTree() instanceof Ident ident) {
					result.push(LIFETIME_IDENT, ctxEdition.apply(ident.span().ctx()));
					current.bump();
					continue;
				}
				throw new IllegalStateException("Next token must be ident");
			}
			if(tt instanceof Literal literal) {
				SyntaxKind kind;
				switch(literal.kind().tag()) {
				case BYTE: kind = BYTE; break;
				case CHAR: kind = CHAR; break;
				case INTEGER: kind = INT_NUMBER; break;
				case FLOAT: kind = FLOAT_NUMBER; break;
				case STR: case STR_RAW: kind = STRING; break;
				case BYTE_STR: case BYTE_STR_RAW: kind = BYTE_STRING; break;
				case C_STR: case C_STR_RAW: kind = C_STRING; break;
				default: kind = ERROR; break;
				}
				result.push(kind, ctxEdition.apply(literal.span().ctx()));
				//a float with a fractional part is joint, which tells the parser how to split it in a field access
				if(kind == FLOAT_NUMBER && !literal.text().endsWith(".")) {
					result.wasJoint();
				}
				current.bump();
			}
			else if(tt instanceof Ident ident) {
				Edition edition = ctxEdition.apply(ident.span().ctx());
				String text = ident.sym();
				if(text.equals("_")) {
					result.push(UNDERSCORE, edition);
				}
				else if(text.startsWith("'")) {
					result.push(LIFETIME_IDENT, edition);
				}
				else {
					switch(ident.kind()) {
					case NORMAL: {
						SyntaxKind keyword = SyntaxKind.fromKeyword(text, edition);
						if(keyword != null) {
							result.push(keyword, edition);
						}
						else {
							SyntaxKind contextual = SyntaxKind.fromContextualKeyword(text, edition);
							result.pushIdent(contextual != null ? contextual : IDENT, edition);
						}
						break;
					}
					case RAW:
						result.push(IDENT, edition);
						break;
					default: {
						SyntaxKind keyword = SyntaxKind.fromAnyKeyword(text);
						result.push(keyword != null ? keyword : ERROR, edition);
						break;
					}
					}
				}
				current.bump();
			}
			else if(tt instanceof Punct punct) {
				SyntaxKind kind = SyntaxKind.fromChar(punct.ch());
				if(kind == null) {
					throw new IllegalStateException(punct.debug() + " is not a valid punct");
				}
				result.push(kind, ctxEdition.apply(punct.span().ctx()));
				if(punct.spacing() == Spacing.JOINT) {
					result.wasJoint();
				}
				current.bump();
			}
			else if(tt instanceof Subtree subtree) {
				SyntaxKind kind;
				switch(subtree.delimiter().kind()) {
				case PARENTHESIS: kind = L_PAREN; break;
				case BRACE: kind = L_CURLY; break;
				case BRACKET: kind = L_BRACK; break;
				default: kind = null; break;
				}
				if(kind != null) {
					result.push(kind, ctxEdition.apply(subtree.delimiter().open().ctx()));
				}
				current.bump();
			}
			else {
				Subtree subtree = current.end();
				SyntaxKind kind;
				switch(subtree.delimiter().kind()) {
				case PARENTHESIS: kind = R_PAREN; break;
				case BRACE: kind = R_CURLY; break;
				case BRACKET: kind = R_BRACK; break;
				default: kind = null; break;
				}
				if(kind != null) {
					result.push(kind, ctxEdition.apply(subtree.delimiter().close().ctx()));
				}
			}
		}
		return result;
	}
}
