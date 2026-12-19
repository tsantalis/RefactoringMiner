package extension.base.lang.rust.tt;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Function;

import extension.base.lang.rust.RustcLexer;
import extension.base.lang.rust.RustcLexer.LiteralKind;
import extension.base.lang.rust.RustcLexer.Token;
import extension.base.lang.rust.RustcLexer.TokenKind;

/**
 * The functions of the tt crate: ported from rust-analyzer crates/tt/src/lib.rs and leaf_types.rs (MIT OR Apache-2.0).
 */
public final class Tt {
	/** The largest number of punctuations glued into one token (..=, <<=, >>=). */
	public static final int MAX_GLUED_PUNCT_LEN = 3;

	private Tt() {
	}

	/** What transformTt does with a token tree: keep it, or replace it with token trees (none to remove it). */
	public static final class TransformTtAction {
		public static final TransformTtAction KEEP = new TransformTtAction(null);
		private final TokenTreesView replacement;

		private TransformTtAction(TokenTreesView replacement) {
			this.replacement = replacement;
		}

		public static TransformTtAction replaceWith(TokenTreesView replacement) {
			return new TransformTtAction(replacement);
		}

		public static TransformTtAction remove() {
			return new TransformTtAction(TokenTreesView.empty());
		}
	}

	/**
	 * The text of the token trees without the spaces after the joint punctuations, i.e., a::b for the tokens a : : b of which
	 * the first : is joint. Delimiters are put around subtrees.
	 */
	public static String pretty(TokenTreesView tokenTrees) {
		return prettyImpl(tokenTrees.iter());
	}

	private static String prettyImpl(TtIter tokens) {
		StringBuilder last = new StringBuilder();
		boolean lastToJoint = true;
		TtElement token;
		while((token = tokens.next()) != null) {
			if(!lastToJoint) {
				last.append(' ');
			}
			if(token instanceof TtElement.LeafElement leaf) {
				last.append(leaf.leaf());
			}
			else {
				TtElement.SubtreeElement subtree = (TtElement.SubtreeElement)token;
				DelimiterKind kind = subtree.subtree().delimiter().kind();
				last.append(kind.open()).append(prettyImpl(subtree.iter())).append(kind.close());
			}
			lastToJoint = token instanceof TtElement.LeafElement leaf && leaf.leaf() instanceof Punct punct && punct.spacing() == Spacing.JOINT;
		}
		return last.toString();
	}

	/**
	 * Calls the callback with each token tree of the top subtree (the top subtree itself first), and keeps the token tree or
	 * replaces it, as the callback says. The replacements are not visited, and the lengths of the enclosing subtrees follow.
	 */
	public static void transformTt(TopSubtree tt, Function<TokenTree, TransformTtAction> callback) {
		List<TokenTree> ttVec = new ArrayList<>(tt.asTokenTrees().flatTokens());
		//the open subtrees, which must be updated if the number of their items changes
		Deque<Integer> subtreesStack = new ArrayDeque<>();
		int i = 0;
		while(i < ttVec.size()) {
			while(!subtreesStack.isEmpty()) {
				int subtreeIndex = subtreesStack.peek();
				Subtree subtree = (Subtree)ttVec.get(subtreeIndex);
				if(i >= subtreeIndex + 1 + subtree.len()) {
					subtreesStack.pop();
				}
				else {
					break;
				}
			}
			TokenTree current = ttVec.get(i);
			TransformTtAction action = callback.apply(current);
			if(action.replacement == null) {
				if(current instanceof Subtree) {
					subtreesStack.push(i);
				}
				i++;
			}
			else {
				TokenTreesView replacement = action.replacement;
				int oldLength = 1 + (current instanceof Subtree subtree ? subtree.len() : 0);
				int lengthDiff = replacement.len() - oldLength;
				List<TokenTree> range = ttVec.subList(i, i + oldLength);
				range.clear();
				range.addAll(replacement.flatTokens());
				//the replacement is not visited
				i += replacement.len();
				for(int subtreeIndex : subtreesStack) {
					Subtree subtree = (Subtree)ttVec.get(subtreeIndex);
					ttVec.set(subtreeIndex, new Subtree(subtree.delimiter(), subtree.len() + lengthDiff));
				}
			}
		}
		tt.replaceAll(ttVec);
	}

	/**
	 * The literal of a token of the lexer: the text without the quotes and the prefix of its kind, and the suffix, which only
	 * numbers can have (a string with a suffix is an error literal, its whole text kept); a suffix _ is dropped.
	 */
	public static Literal literalFromLexer(String text, Span span, Token token) {
		LiteralKind literalKind = token.literalKind;
		int end = token.terminated ? 1 : 0;
		int hashes = token.validRaw ? rawHashes(text, literalKind) : 0;
		LitKind kind;
		int startOffset;
		int endOffset;
		switch(literalKind) {
		case INT: kind = LitKind.INTEGER; startOffset = 0; endOffset = 0; break;
		case FLOAT: kind = LitKind.FLOAT; startOffset = 0; endOffset = 0; break;
		case CHAR: kind = LitKind.CHAR; startOffset = 1; endOffset = end; break;
		case BYTE: kind = LitKind.BYTE; startOffset = 2; endOffset = end; break;
		case STR: kind = LitKind.STR; startOffset = 1; endOffset = end; break;
		case BYTE_STR: kind = LitKind.BYTE_STR; startOffset = 2; endOffset = end; break;
		case C_STR: kind = LitKind.C_STR; startOffset = 2; endOffset = end; break;
		case RAW_STR: kind = LitKind.strRaw(hashes); startOffset = 2 + hashes; endOffset = 1 + hashes; break;
		case RAW_BYTE_STR: kind = LitKind.byteStrRaw(hashes); startOffset = 3 + hashes; endOffset = 1 + hashes; break;
		default: kind = LitKind.cStrRaw(hashes); startOffset = 3 + hashes; endOffset = 1 + hashes; break;
		}
		String literal = text.substring(0, token.suffixStart);
		String suffix = text.substring(token.suffixStart);
		literal = literal.substring(startOffset, literal.length() - endOffset);
		if(suffix.isEmpty() || suffix.equals("_")) {
			suffix = "";
		}
		else if(kind.tag() != LitKind.Tag.INTEGER && kind.tag() != LitKind.Tag.FLOAT && kind.tag() != LitKind.Tag.ERR) {
			//ill-suffixed literal
			return Literal.noSuffix(text, span, LitKind.ERR);
		}
		return Literal.of(literal, span, kind, suffix);
	}

	/** The number of # of a raw string, i.e., 2 for r##"a"## (rustc_lexer's n_hashes). */
	private static int rawHashes(String text, LiteralKind kind) {
		int i = kind == LiteralKind.RAW_STR ? 1 : kind == LiteralKind.RAW_BYTE_STR || kind == LiteralKind.RAW_C_STR ? 2 : -1;
		if(i < 0) {
			return 0;
		}
		int hashes = 0;
		while(i < text.length() && text.charAt(i) == '#') {
			hashes++;
			i++;
		}
		return hashes;
	}

	/** The literal of a text that is one literal, or a minus and a number literal; null otherwise. */
	public static Literal literalFromStr(String text, Span span) {
		RustcLexer lexer = new RustcLexer(text, 0, false);
		Token minusOrLiteral = lexer.advanceToken();
		Token literal;
		if(minusOrLiteral.kind == TokenKind.MINUS) {
			literal = lexer.advanceToken();
			if(literal.kind != TokenKind.LITERAL || (literal.literalKind != LiteralKind.INT && literal.literalKind != LiteralKind.FLOAT)) {
				return null;
			}
			literal.suffixStart += minusOrLiteral.length;
		}
		else if(minusOrLiteral.kind == TokenKind.LITERAL) {
			literal = minusOrLiteral;
		}
		else {
			return null;
		}
		if(lexer.advanceToken().kind != TokenKind.EOF) {
			return null;
		}
		return literalFromLexer(text, span, literal);
	}

	/** The literal of a text, an error literal with the whole text if the text is not a literal. */
	public static Literal literalFromStrOrErr(String text, Span span) {
		Literal literal = literalFromStr(text, span);
		return literal != null ? literal : Literal.noSuffix(text, span, LitKind.ERR);
	}
}
