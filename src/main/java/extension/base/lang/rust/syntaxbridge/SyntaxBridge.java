package extension.base.lang.rust.syntaxbridge;

import static extension.base.lang.rust.SyntaxKind.*;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

import extension.base.lang.rust.Edition;
import extension.base.lang.rust.LexedStr;
import extension.base.lang.rust.Output;
import extension.base.lang.rust.Preorder;
import extension.base.lang.rust.RustParser;
import extension.base.lang.rust.RustParser.Parse;
import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.SyntaxTreeBuilder;
import extension.base.lang.rust.TopEntryPoint;
import extension.base.lang.rust.tt.Cursor;
import extension.base.lang.rust.tt.Delimiter;
import extension.base.lang.rust.tt.DelimiterKind;
import extension.base.lang.rust.tt.ErasedFileAstId;
import extension.base.lang.rust.tt.Ident;
import extension.base.lang.rust.tt.IdentKind;
import extension.base.lang.rust.tt.Leaf;
import extension.base.lang.rust.tt.LitKind;
import extension.base.lang.rust.tt.Literal;
import extension.base.lang.rust.tt.Punct;
import extension.base.lang.rust.tt.Spacing;
import extension.base.lang.rust.tt.Span;
import extension.base.lang.rust.tt.SpanAnchor;
import extension.base.lang.rust.tt.SpanMap;
import extension.base.lang.rust.tt.Subtree;
import extension.base.lang.rust.tt.SyntaxContext;
import extension.base.lang.rust.tt.TokenTree;
import extension.base.lang.rust.tt.TokenTreesView;
import extension.base.lang.rust.tt.TopSubtree;
import extension.base.lang.rust.tt.TopSubtreeBuilder;
import extension.base.lang.rust.tt.Tt;

/**
 * The conversions between syntax trees and token trees: ported from rust-analyzer crates/syntax-bridge/src/lib.rs (MIT OR
 * Apache-2.0). A syntax node or a text becomes a token tree with spans, and a token tree (a macro expansion) becomes a syntax
 * tree through the parser, with a span map from the offsets of its text to the spans of its tokens.
 */
public final class SyntaxBridge {
	private SyntaxBridge() {
	}

	/** Gives the span of a range of a text. */
	public interface SpanMapper {
		Span spanFor(int start, int end);

		/** The span map as a mapper: the span at the start of the range. */
		static SpanMapper of(SpanMap map) {
			return (start, end) -> map.spanAt(start);
		}

		/** Spans with the absolute ranges of a file, anchored at its root, with the root context of its edition. */
		static SpanMapper absolute(int fileId, Edition edition) {
			SpanAnchor anchor = new SpanAnchor(fileId, edition, ErasedFileAstId.ROOT);
			SyntaxContext ctx = SyntaxContext.root(edition);
			return (start, end) -> new Span(start, end, anchor, ctx);
		}
	}

	/** The span and span mapper of tests where spans do not matter (dummy_test_span_utils). */
	public static final SpanAnchor DUMMY_ANCHOR = new SpanAnchor(0xe4e4e, Edition.CURRENT, ErasedFileAstId.ROOT);
	public static final Span DUMMY = new Span(0, 0, DUMMY_ANCHOR, SyntaxContext.root(Edition.CURRENT));
	public static final SpanMapper DUMMY_TEST_SPAN_MAP = (start, end) -> new Span(start, end, DUMMY_ANCHOR, SyntaxContext.root(Edition.CURRENT));

	/** How doc comments become doc attributes: a raw string for declarative macros, a string for procedural macros. */
	public enum DocCommentDesugarMode {
		MBE, PROC_MACRO
	}

	/** What the event handler of syntaxNodeToTokenTreeModified says: whether to keep the event, and leaves to insert. */
	public record EventAction(boolean keep, List<Leaf> insert) {
		public static final EventAction KEEP = new EventAction(true, Collections.emptyList());
	}

	/** A token tree converted back to a syntax tree, with the spans of the offsets of its text. */
	public record ExpansionParse(Parse parse, SpanMap spanMap) {
	}

	/** The token tree of a syntax node of a text, with the spans of the span mapper. */
	public static TopSubtree syntaxNodeToTokenTree(RustSyntaxNode node, String text, SpanMapper map, Span span, DocCommentDesugarMode mode) {
		Converter converter = new Converter(node, text, map, new IdentityHashMap<>(), Collections.newSetFromMap(new IdentityHashMap<>()), span, mode,
				(preorder, event) -> EventAction.KEEP);
		return convertTokens(converter);
	}

	/**
	 * The token tree of a syntax node, with the leaves of append inserted after the elements, the elements of remove left out,
	 * and an event handler, which can keep or drop each event of the walk and insert leaves.
	 */
	public static TopSubtree syntaxNodeToTokenTreeModified(RustSyntaxNode node, String text, SpanMapper map, Map<RustSyntaxNode, List<Leaf>> append,
			Set<RustSyntaxNode> remove, Span callSite, DocCommentDesugarMode mode, BiFunction<Preorder, Preorder.WalkEvent, EventAction> onEvent) {
		Map<RustSyntaxNode, List<Leaf>> appendCopy = new IdentityHashMap<>(append);
		return convertTokens(new Converter(node, text, map, appendCopy, remove, callSite, mode, onEvent));
	}

	/** The syntax tree of a token tree from the entry point, and the spans of the offsets of its text. */
	public static ExpansionParse tokenTreeToSyntaxNode(TopSubtree tt, TopEntryPoint entryPoint, Function<SyntaxContext, Edition> spanToEdition) {
		TokenTreesView buffer = tt.view().stripInvisible();
		Output output = RustParser.parse(ToParserInput.toParserInput(buffer, spanToEdition), entryPoint);
		TtTreeSink treeSink = new TtTreeSink(buffer.cursor());
		for(int i = 0; i < output.length(); i++) {
			switch(output.type(i)) {
			case Output.TOKEN:
				treeSink.token(output.kind(i), output.inputTokens(i));
				break;
			case Output.FLOAT_SPLIT:
				treeSink.floatSplit(output.endsInDot(i));
				break;
			case Output.ENTER:
				treeSink.startNode(output.kind(i));
				break;
			case Output.EXIT:
				treeSink.finishNode();
				break;
			default:
				treeSink.error(output.errorMessage(i));
				break;
			}
		}
		return treeSink.finish();
	}

	/** The token tree of a text, its spans anchored at the anchor with the context; null if the text has lexer errors. */
	public static TopSubtree parseToTokenTree(Edition edition, SpanAnchor anchor, SyntaxContext ctx, String text) {
		LexedStr lexed = LexedStr.lex(text, edition);
		if(lexed.errorCount() > 0) {
			return null;
		}
		return convertTokens(new RawConverter(lexed, DocCommentDesugarMode.PROC_MACRO) {
			@Override
			public Span spanFor(int start, int end) {
				return new Span(start, end, anchor, ctx);
			}

			@Override
			public Span callSite() {
				return new Span(0, 0, anchor, ctx);
			}
		});
	}

	/** The token tree of a text, with the span for all its spans; null if the text has lexer errors. */
	public static TopSubtree parseToTokenTreeStaticSpan(Edition edition, Span span, String text) {
		LexedStr lexed = LexedStr.lex(text, edition);
		if(lexed.errorCount() > 0) {
			return null;
		}
		return convertTokens(new RawConverter(lexed, DocCommentDesugarMode.PROC_MACRO) {
			@Override
			public Span spanFor(int start, int end) {
				return span;
			}

			@Override
			public Span callSite() {
				return span;
			}
		});
	}

	/** A token of a converter and its range. */
	private record Bumped<T>(T token, int start, int end) {
	}

	/** The source of the tokens of convertTokens (TokenConverter and SrcToken). */
	private interface TokenConverter<T> {
		void convertDocComment(T token, boolean isInner, Span span, TopSubtreeBuilder builder);

		Bumped<T> bump();

		T peek();

		Span spanFor(int start, int end);

		Span callSite();

		SyntaxKind kind(T token);

		/** The character of a single character token, 0 if there is none. */
		char toChar(T token);

		String toText(T token);

		/** The leaf of a token that is already a leaf, null otherwise. */
		default Leaf asLeaf(T token) {
			return null;
		}
	}

	private static <T> TopSubtree convertTokens(TokenConverter<T> conv) {
		TopSubtreeBuilder builder = new TopSubtreeBuilder(Delimiter.invisibleSpanned(conv.callSite()));
		Bumped<T> bumped;
		while((bumped = conv.bump()) != null) {
			T token = bumped.token;
			Leaf leaf = conv.asLeaf(token);
			Leaf tt;
			if(leaf instanceof Punct punct && "(){}[]".indexOf(punct.ch()) >= 0) {
				//these delimiters are not valid punctuations, but syntax fixups make them
				char ch = punct.ch();
				int found = findExpectedDelimiter(builder, ch == ')', ch == '}', ch == ']');
				if(found >= 0) {
					for(int i = 0; i <= found; i++) {
						builder.close(punct.span());
					}
					continue;
				}
				DelimiterKind delimiter;
				switch(ch) {
				case '(': delimiter = DelimiterKind.PARENTHESIS; break;
				case '{': delimiter = DelimiterKind.BRACE; break;
				case '[': delimiter = DelimiterKind.BRACKET; break;
				default: throw new IllegalStateException("unmatched closing delimiter from syntax fixup");
				}
				builder.open(delimiter, punct.span());
				continue;
			}
			else if(leaf != null) {
				tt = leaf;
			}
			else {
				SyntaxKind kind = conv.kind(token);
				if(kind == INNER_DOC_COMMENT || kind == OUTER_DOC_COMMENT) {
					//doc comments become doc attributes
					Span span = conv.spanFor(bumped.start, bumped.end);
					conv.convertDocComment(token, kind == INNER_DOC_COMMENT, span, builder);
					continue;
				}
				else if(kind.isPunct() && kind != UNDERSCORE) {
					//a closing delimiter that is expected ends the subtree, and the inner subtrees that miss their delimiters
					int found = findExpectedDelimiter(builder, kind == R_PAREN, kind == R_CURLY, kind == R_BRACK);
					if(found >= 0) {
						for(int i = 0; i <= found; i++) {
							builder.close(conv.spanFor(bumped.start, bumped.end));
						}
						continue;
					}
					DelimiterKind delimiter = kind == L_PAREN ? DelimiterKind.PARENTHESIS : kind == L_CURLY ? DelimiterKind.BRACE : kind == L_BRACK ? DelimiterKind.BRACKET : null;
					if(delimiter != null) {
						builder.open(delimiter, conv.spanFor(bumped.start, bumped.end));
						continue;
					}
					T next = conv.peek();
					Spacing spacing = next != null && isSingleTokenOp(conv.kind(next)) ? Spacing.JOINT : Spacing.ALONE;
					char ch = conv.toChar(token);
					if(ch == 0) {
						throw new IllegalStateException("Token from lexer must be single char: token = " + token);
					}
					tt = new Punct(ch, spacing, conv.spanFor(bumped.start, bumped.end));
				}
				else if(kind.isAnyIdentifier()) {
					tt = Ident.of(conv.toText(token), conv.spanFor(bumped.start, bumped.end));
				}
				else if(kind == UNDERSCORE) {
					tt = new Ident(conv.toText(token), conv.spanFor(bumped.start, bumped.end), IdentKind.NORMAL);
				}
				else if(kind.isLiteral()) {
					tt = Tt.literalFromStrOrErr(conv.toText(token), conv.spanFor(bumped.start, bumped.end));
				}
				else if(kind == LIFETIME_IDENT) {
					//a lifetime is a joint quote and an identifier
					builder.push(new Punct('\'', Spacing.JOINT, conv.spanFor(bumped.start, bumped.start + 1)));
					builder.push(new Ident(conv.toText(token).substring(1), conv.spanFor(bumped.start + 1, bumped.end), IdentKind.NORMAL));
					continue;
				}
				else {
					continue;
				}
			}
			builder.push(tt);
		}
		while(!builder.expectedDelimiters().isEmpty()) {
			builder.close(conv.callSite());
		}
		return builder.buildSkipTopSubtree();
	}

	/** The index among the open subtrees (the innermost first) of the first one that the closing delimiter closes, -1 if none. */
	private static int findExpectedDelimiter(TopSubtreeBuilder builder, boolean closesParenthesis, boolean closesBrace, boolean closesBracket) {
		List<DelimiterKind> expected = builder.expectedDelimiters();
		for(int i = 0; i < expected.size(); i++) {
			DelimiterKind delimiter = expected.get(i);
			if((delimiter == DelimiterKind.PARENTHESIS && closesParenthesis) || (delimiter == DelimiterKind.BRACE && closesBrace) ||
					(delimiter == DelimiterKind.BRACKET && closesBracket)) {
				return i;
			}
		}
		return -1;
	}

	private static boolean isSingleTokenOp(SyntaxKind kind) {
		switch(kind) {
		case EQ: case L_ANGLE: case R_ANGLE: case BANG: case AMP: case PIPE: case TILDE: case AT: case DOT: case COMMA: case SEMICOLON:
		case COLON: case POUND: case DOLLAR: case QUESTION: case PLUS: case MINUS: case STAR: case SLASH: case PERCENT: case CARET:
		//a lifetime is split into a quote and an identifier
		case LIFETIME_IDENT:
			return true;
		default:
			return false;
		}
	}

	/** The text of a doc comment without its opening (///, //!, /** or /*!) and closing characters, and the kind of the literal it becomes. */
	public record DocCommentText(String text, LitKind kind) {
	}

	/**
	 * The text of a doc comment as a literal: a raw string with enough # for declarative macros, an escaped string for
	 * procedural macros.
	 */
	public static DocCommentText desugarDocCommentText(String text, DocCommentDesugarMode mode) {
		if(mode == DocCommentDesugarMode.MBE) {
			int numOfHashes = 0;
			int count = 0;
			for(int i = 0; i < text.length(); i++) {
				char ch = text.charAt(i);
				if(ch == '"') {
					count = 1;
				}
				else if(ch == '#' && count > 0) {
					count++;
				}
				else {
					count = 0;
				}
				numOfHashes = Math.max(numOfHashes, count);
			}
			return new DocCommentText(text, LitKind.strRaw(numOfHashes));
		}
		return new DocCommentText(escapeDebug(text), LitKind.STR);
	}

	/** Rust's str::escape_debug: \0 \t \r \n \\ \' \" escaped, and the other control and format characters as \\u{…}. */
	static String escapeDebug(String text) {
		StringBuilder sb = new StringBuilder();
		for(int i = 0; i < text.length(); ) {
			int c = text.codePointAt(i);
			i += Character.charCount(c);
			switch(c) {
			case 0: sb.append("\\0"); break;
			case '\t': sb.append("\\t"); break;
			case '\r': sb.append("\\r"); break;
			case '\n': sb.append("\\n"); break;
			case '\\': sb.append("\\\\"); break;
			case '\'': sb.append("\\'"); break;
			case '"': sb.append("\\\""); break;
			default:
				int type = Character.getType(c);
				if(type == Character.CONTROL || type == Character.FORMAT || type == Character.UNASSIGNED || type == Character.SURROGATE ||
						type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR || type == Character.PRIVATE_USE) {
					sb.append("\\u{").append(Integer.toHexString(c)).append('}');
				}
				else {
					sb.appendCodePoint(c);
				}
			}
		}
		return sb.toString();
	}

	/** A doc comment as an attribute: #[doc = r"text"], or #![…] for an inner doc comment, all with the span of the comment. */
	static void convertDocComment(String commentText, boolean isInner, Span span, DocCommentDesugarMode mode, TopSubtreeBuilder builder) {
		int fromEnd = commentText.startsWith("/*") && commentText.endsWith("*/") ? 2 : 0;
		DocCommentText doc = desugarDocCommentText(commentText.substring(3, commentText.length() - fromEnd), mode);
		builder.push(new Punct('#', Spacing.ALONE, span));
		if(isInner) {
			builder.push(new Punct('!', Spacing.ALONE, span));
		}
		builder.open(DelimiterKind.BRACKET, span);
		builder.push(new Ident("doc", span, IdentKind.NORMAL));
		builder.push(new Punct('=', Spacing.ALONE, span));
		builder.push(new Literal(doc.text(), span, doc.kind(), 0));
		builder.close(span);
	}

	/** The tokens of the lexer, trivia included: RawConverter and StaticRawConverter, which differ in their spans. */
	private abstract static class RawConverter implements TokenConverter<Integer> {
		private final LexedStr lexed;
		private final DocCommentDesugarMode mode;
		private int pos;

		RawConverter(LexedStr lexed, DocCommentDesugarMode mode) {
			this.lexed = lexed;
			this.mode = mode;
		}

		@Override
		public void convertDocComment(Integer token, boolean isInner, Span span, TopSubtreeBuilder builder) {
			SyntaxBridge.convertDocComment(lexed.text(token), isInner, span, mode, builder);
		}

		@Override
		public Bumped<Integer> bump() {
			if(pos == lexed.length()) {
				return null;
			}
			int token = pos++;
			int start = lexed.textStart(token);
			return new Bumped<>(token, start, start + lexed.textLength(token));
		}

		@Override
		public Integer peek() {
			return pos == lexed.length() ? null : pos;
		}

		@Override
		public SyntaxKind kind(Integer token) {
			return lexed.kind(token);
		}

		@Override
		public char toChar(Integer token) {
			String text = lexed.text(token);
			return text.isEmpty() ? 0 : text.charAt(0);
		}

		@Override
		public String toText(Integer token) {
			return lexed.text(token);
		}
	}

	/** A token of a syntax node: a token, a character of a punctuation token, or a leaf to insert. */
	private static final class SynToken {
		final RustSyntaxNode token;
		/** The index of the character of a punctuation token, -1 for a token taken whole. */
		final int offset;
		final Leaf leaf;

		SynToken(RustSyntaxNode token, int offset, Leaf leaf) {
			this.token = token;
			this.offset = offset;
			this.leaf = leaf;
		}

		@Override
		public String toString() {
			return leaf != null ? "Leaf(" + leaf.debug() + ")" : offset >= 0 ? "Punct { token: " + token + ", offset: " + offset + " }" : "Ordinary(" + token + ")";
		}
	}

	/** The tokens of a syntax node, punctuation tokens split into their characters (Converter). */
	private static final class Converter implements TokenConverter<SynToken> {
		private final String text;
		private RustSyntaxNode current;
		private final Deque<Leaf> currentLeaves = new ArrayDeque<>();
		private final Preorder preorder;
		private final int rangeStart;
		private final int rangeEnd;
		/** The punctuation token being split, and the index of its character given last; null if none. */
		private RustSyntaxNode punctToken;
		private int punctOffset;
		private final SpanMapper map;
		private final Map<RustSyntaxNode, List<Leaf>> append;
		private final Set<RustSyntaxNode> remove;
		private final Span callSite;
		private final DocCommentDesugarMode mode;
		private final BiFunction<Preorder, Preorder.WalkEvent, EventAction> onEvent;

		Converter(RustSyntaxNode node, String text, SpanMapper map, Map<RustSyntaxNode, List<Leaf>> append, Set<RustSyntaxNode> remove, Span callSite,
				DocCommentDesugarMode mode, BiFunction<Preorder, Preorder.WalkEvent, EventAction> onEvent) {
			this.text = text;
			this.preorder = new Preorder(node);
			this.rangeStart = node.start();
			this.rangeEnd = node.end();
			this.map = map;
			this.append = append;
			this.remove = remove;
			this.callSite = callSite;
			this.mode = mode;
			this.onEvent = onEvent;
			this.current = nextToken();
		}

		private RustSyntaxNode nextToken() {
			Preorder.WalkEvent event;
			while((event = preorder.next()) != null) {
				EventAction action = onEvent.apply(preorder, event);
				currentLeaves.addAll(action.insert());
				if(!action.keep()) {
					continue;
				}
				RustSyntaxNode element = event.element();
				if(event.enter()) {
					if(remove.contains(element)) {
						if(element.isToken()) {
							continue;
						}
						preorder.skipSubtree();
						List<Leaf> leaves = append.remove(element);
						if(leaves != null) {
							currentLeaves.addAll(leaves);
							continue;
						}
					}
					else if(element.isToken()) {
						return element;
					}
				}
				else {
					List<Leaf> leaves = append.remove(element);
					if(leaves != null) {
						currentLeaves.addAll(leaves);
					}
				}
			}
			return null;
		}

		private String tokenText(RustSyntaxNode token) {
			return text.substring(token.start(), token.end());
		}

		@Override
		public void convertDocComment(SynToken token, boolean isInner, Span span, TopSubtreeBuilder builder) {
			SyntaxBridge.convertDocComment(tokenText(token.token), isInner, span, mode, builder);
		}

		@Override
		public Bumped<SynToken> bump() {
			if(punctToken != null && punctOffset + 1 < punctToken.end() - punctToken.start()) {
				punctOffset++;
				int start = punctToken.start() + punctOffset;
				return new Bumped<>(new SynToken(punctToken, punctOffset, null), start, start + 1);
			}
			Leaf leaf = currentLeaves.pollFirst();
			if(leaf != null) {
				return new Bumped<>(new SynToken(null, -1, leaf), 0, 0);
			}
			RustSyntaxNode curr = current;
			if(curr == null || !(rangeStart <= curr.start() && curr.end() <= rangeEnd)) {
				return null;
			}
			current = nextToken();
			if(curr.kind().isPunct()) {
				punctToken = curr;
				punctOffset = 0;
				return new Bumped<>(new SynToken(curr, 0, null), curr.start(), curr.start() + 1);
			}
			punctToken = null;
			return new Bumped<>(new SynToken(curr, -1, null), curr.start(), curr.end());
		}

		@Override
		public SynToken peek() {
			if(punctToken != null && punctOffset + 1 < punctToken.end() - punctToken.start()) {
				return new SynToken(punctToken, punctOffset + 1, null);
			}
			RustSyntaxNode curr = current;
			if(curr == null || !(rangeStart <= curr.start() && curr.end() <= rangeEnd)) {
				return null;
			}
			return curr.kind().isPunct() ? new SynToken(curr, 0, null) : new SynToken(curr, -1, null);
		}

		@Override
		public Span spanFor(int start, int end) {
			return map.spanFor(start, end);
		}

		@Override
		public Span callSite() {
			return callSite;
		}

		@Override
		public SyntaxKind kind(SynToken token) {
			if(token.leaf != null) {
				return ERROR;
			}
			if(token.offset >= 0) {
				return SyntaxKind.fromChar(tokenText(token.token).charAt(token.offset));
			}
			return token.token.kind();
		}

		@Override
		public char toChar(SynToken token) {
			if(token.leaf != null || token.offset < 0) {
				return 0;
			}
			return tokenText(token.token).charAt(token.offset);
		}

		@Override
		public String toText(SynToken token) {
			return token.leaf != null ? "" : tokenText(token.token);
		}

		@Override
		public Leaf asLeaf(SynToken token) {
			return token.leaf;
		}
	}

	/** The text of the delimiter of the kind, null for an invisible delimiter. */
	private static String delimiterText(DelimiterKind kind, boolean closing) {
		if(kind == DelimiterKind.INVISIBLE) {
			return null;
		}
		return closing ? kind.close() : kind.open();
	}

	/** Builds the syntax tree of a token tree from the steps of the parser, and the span map of its text. */
	private static final class TtTreeSink {
		private final StringBuilder buf = new StringBuilder();
		private final Cursor cursor;
		private int textPos;
		private final SyntaxTreeBuilder inner = new SyntaxTreeBuilder();
		private final SpanMap tokenMap = SpanMap.empty();

		TtTreeSink(Cursor cursor) {
			this.cursor = cursor;
		}

		ExpansionParse finish() {
			tokenMap.finish();
			return new ExpansionParse(inner.finish(), tokenMap);
		}

		/** A float literal read as one or two name references with a dot between them, as in a field access x.0.1. */
		void floatSplit(boolean hasPseudoDot) {
			TokenTree tokenTree = cursor.tokenTree();
			if(!(tokenTree instanceof Literal literal && literal.kind().equals(LitKind.FLOAT))) {
				throw new IllegalStateException(String.valueOf(tokenTree));
			}
			String text = literal.text();
			Span span = literal.span();
			int dot = text.indexOf('.');
			if(dot >= 0) {
				String left = text.substring(0, dot);
				String right = text.substring(dot + 1);
				inner.startNode(NAME_REF);
				inner.token(INT_NUMBER, left);
				inner.finishNode();
				tokenMap.push(textPos + left.length(), span);
				//the exit of the parser is moved up here, it was deleted when the float was split
				inner.finishNode();
				inner.token(DOT, ".");
				tokenMap.push(textPos + left.length() + 1, span);
				if(!hasPseudoDot) {
					inner.startNode(NAME_REF);
					inner.token(INT_NUMBER, right);
					tokenMap.push(textPos + text.length(), span);
					inner.finishNode();
					//the parser makes an unbalanced start node, closed here
					inner.finishNode();
				}
				textPos += text.length();
			}
			else {
				inner.startNode(ERROR);
				inner.token(FLOAT_NUMBER, text);
				tokenMap.push(textPos + text.length(), span);
				inner.finishNode();
				inner.finishNode();
				if(!hasPseudoDot) {
					inner.finishNode();
				}
				error("illegal float literal");
				textPos += text.length();
			}
			cursor.bump();
		}

		void token(SyntaxKind kind, int nTokens) {
			if(kind == LIFETIME_IDENT) {
				nTokens = 2;
			}
			Punct lastPunct = null;
			Span combinedSpan = null;
			for(int k = 0; k < nTokens; k++) {
				if(cursor.eof()) {
					break;
				}
				lastPunct = cursor.punct();
				String text;
				Span span;
				while(true) {
					TokenTree tokenTree = cursor.tokenTree();
					if(tokenTree instanceof Ident ident) {
						String prefix = ident.kind().prefix();
						buf.append(prefix).append(ident.sym());
						textPos += prefix.length() + ident.sym().length();
						combinedSpan = combinedSpan == null ? ident.span() : mergeSpans(combinedSpan, ident.span());
						cursor.bump();
						text = null;
						span = null;
						break;
					}
					else if(tokenTree instanceof Punct punct) {
						text = String.valueOf(punct.ch());
						span = punct.span();
						cursor.bump();
						break;
					}
					else if(tokenTree instanceof Literal literal) {
						String literalText = literal.toString();
						buf.append(literalText);
						textPos += literalText.length();
						combinedSpan = combinedSpan == null ? literal.span() : mergeSpans(combinedSpan, literal.span());
						cursor.bump();
						text = null;
						span = null;
						break;
					}
					else if(tokenTree instanceof Subtree subtree) {
						Delimiter delimiter = subtree.delimiter();
						cursor.bump();
						String open = delimiterText(delimiter.kind(), false);
						if(open == null) {
							continue;
						}
						text = open;
						span = delimiter.open();
						break;
					}
					else {
						Subtree parent = cursor.end();
						String close = delimiterText(parent.delimiter().kind(), true);
						if(close == null) {
							continue;
						}
						text = close;
						span = parent.delimiter().close();
						break;
					}
				}
				if(text == null) {
					continue;
				}
				buf.append(text);
				textPos += text.length();
				combinedSpan = combinedSpan == null ? span : mergeSpans(combinedSpan, span);
			}
			if(combinedSpan == null) {
				throw new IllegalStateException("expected at least one token");
			}
			tokenMap.push(textPos, combinedSpan);
			inner.token(kind, buf.toString());
			buf.setLength(0);
			//a whitespace between adjoint punctuations that are not joint; never after a semicolon, nor before the quote of a lifetime
			Punct next = cursor.punct();
			if(lastPunct != null && next != null) {
				if(lastPunct.spacing() == Spacing.ALONE && lastPunct.ch() != ';' && next.ch() != '\'') {
					inner.token(WHITESPACE, " ");
					textPos++;
					tokenMap.push(textPos, lastPunct.span());
				}
			}
		}

		void startNode(SyntaxKind kind) {
			inner.startNode(kind);
		}

		void finishNode() {
			inner.finishNode();
		}

		void error(String message) {
			inner.error(message, textPos);
		}

		/** The span covering both if they have the same context and anchor, the first otherwise (not what rustc does). */
		private static Span mergeSpans(Span a, Span b) {
			if(a.ctx().equals(b.ctx()) && a.anchor().equals(b.anchor())) {
				return new Span(Math.min(a.start(), b.start()), Math.max(a.end(), b.end()), a.anchor(), a.ctx());
			}
			return a;
		}
	}
}
