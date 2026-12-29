package extension.base.lang.rust;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Parses Rust text into a lossless syntax tree: the Java port of rust-analyzer's parser (documentation/rust-parser-spike.md).
 * The tree has rust-analyzer's node kinds; whitespace and comments are tokens of the tree, and syntax errors are reported with
 * their offsets, the tree recovering around them.
 */
public final class RustParser {
	/** A syntax error: its message and UTF-16 offset. */
	public static final class SyntaxError {
		public final String message;
		public final int offset;

		SyntaxError(String message, int offset) {
			this.message = message;
			this.offset = offset;
		}

		@Override
		public String toString() {
			return offset + ": " + message;
		}
	}

	/** The tree of a text with its errors: the parser errors in tree order, then the lexer errors. */
	public static final class Parse {
		public final RustSyntaxNode root;
		public final List<SyntaxError> errors;
		/** The text of the tree, which starts at the offset of its root. */
		public final String text;

		Parse(RustSyntaxNode root, List<SyntaxError> errors, String text) {
			this.root = root;
			this.errors = Collections.unmodifiableList(errors);
			this.text = text;
		}

		/** The text of a node or token of the tree. */
		public String text(RustSyntaxNode node) {
			return text.substring(node.start() - root.start(), node.end() - root.start());
		}

		/**
		 * The dump of rust-analyzer's Parse::debug_dump: one line per node (KIND@start..end) and token (KIND@start..end "text"),
		 * indented by two spaces per level, then one line per error (error start..end: message). The offsets are UTF-16 offsets.
		 */
		public String debugDump() {
			StringBuilder sb = new StringBuilder();
			dump(sb, root, 0);
			for(SyntaxError error : errors) {
				sb.append("error ").append(error.offset).append("..").append(error.offset).append(": ").append(error.message).append('\n');
			}
			return sb.toString();
		}

		private void dump(StringBuilder sb, RustSyntaxNode node, int level) {
			sb.append("  ".repeat(level)).append(node.kind()).append('@').append(node.start()).append("..").append(node.end());
			if(node.isToken()) {
				sb.append(' ').append(debugString(text(node)));
			}
			sb.append('\n');
			for(RustSyntaxNode child : node.children()) {
				dump(sb, child, level + 1);
			}
		}
	}

	/** The form of Rust's {:?} of a string: quoted, with \\, \", \n, \r, \t and the other control characters escaped. */
	public static String debugString(String text) {
		StringBuilder sb = new StringBuilder("\"");
		for(int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			switch(c) {
			case '\\': sb.append("\\\\"); break;
			case '"': sb.append("\\\""); break;
			case '\n': sb.append("\\n"); break;
			case '\r': sb.append("\\r"); break;
			case '\t': sb.append("\\t"); break;
			case '\0': sb.append("\\0"); break;
			default:
				if(c < 0x20 || c == 0x7F) {
					sb.append(String.format("\\u{%x}", (int)c));
				}
				else {
					sb.append(c);
				}
			}
		}
		return sb.append('"').toString();
	}

	private RustParser() {
	}

	public static Parse parse(String text) {
		return parse(text, Edition.CURRENT);
	}

	public static Parse parse(String text, Edition edition) {
		return parse(text, edition, 0);
	}

	/** The tree of a part of a file, whose nodes have the offsets of the file, where the text starts at the offset. */
	public static Parse parse(String text, int textOffset) {
		return parse(text, Edition.CURRENT, textOffset);
	}

	private static Parse parse(String text, Edition edition, int textOffset) {
		LexedStr lexed = LexedStr.lex(text, edition);
		Output output = parseTokens(lexed, edition, TopEntryPoint.SOURCE_FILE);
		List<SyntaxError> errors = new ArrayList<>();
		RustSyntaxNode[] root = new RustSyntaxNode[1];
		Shortcuts.intersperseTrivia(lexed, output, new Shortcuts.Sink() {
			private RustSyntaxNode current;
			/** The end of the last token. */
			private int offset = textOffset;

			@Override
			public void token(SyntaxKind kind, int start, int end) {
				current.add(new RustSyntaxNode(kind, true, textOffset + start, textOffset + end, current));
				offset = textOffset + end;
			}

			@Override
			public void enter(SyntaxKind kind) {
				RustSyntaxNode node = new RustSyntaxNode(kind, false, offset, offset, current);
				if(current == null) {
					root[0] = node;
				}
				else {
					current.add(node);
				}
				current = node;
			}

			@Override
			public void exit() {
				current.setEnd(offset);
				current = current.parent();
			}

			@Override
			public void error(String message, int position) {
				errors.add(new SyntaxError(message, textOffset + position));
			}
		});
		for(int k = 0; k < lexed.errorCount(); k++) {
			errors.add(new SyntaxError(lexed.errorMessage(k), textOffset + lexed.textStart(lexed.errorToken(k))));
		}
		return new Parse(root[0], errors, text);
	}

	/** The output of the parser for the input from an entry point: the steps of the tree without trivia. */
	public static Output parse(Input input, TopEntryPoint entryPoint) {
		Parser parser = new Parser(input);
		Grammar.parse(parser, entryPoint);
		return parser.finish();
	}

	/** The output of the parser for the lexed text from an entry point. */
	static Output parseTokens(LexedStr lexed, Edition edition, TopEntryPoint entryPoint) {
		Input input = Shortcuts.toInput(lexed, edition);
		Parser parser = new Parser(input);
		Grammar.parse(parser, entryPoint);
		return parser.finish();
	}
}
