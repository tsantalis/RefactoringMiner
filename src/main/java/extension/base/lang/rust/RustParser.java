package extension.base.lang.rust;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import extension.base.lang.rust.Grammar.TopEntryPoint;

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

		Parse(RustSyntaxNode root, List<SyntaxError> errors) {
			this.root = root;
			this.errors = Collections.unmodifiableList(errors);
		}
	}

	private RustParser() {
	}

	public static Parse parse(String text) {
		return parse(text, Edition.CURRENT);
	}

	public static Parse parse(String text, Edition edition) {
		LexedStr lexed = LexedStr.lex(text, edition);
		Output output = parseTokens(lexed, edition, TopEntryPoint.SOURCE_FILE);
		List<SyntaxError> errors = new ArrayList<>();
		RustSyntaxNode[] root = new RustSyntaxNode[1];
		Shortcuts.intersperseTrivia(lexed, output, new Shortcuts.Sink() {
			private RustSyntaxNode current;
			/** The end of the last token. */
			private int offset;

			@Override
			public void token(SyntaxKind kind, int start, int end) {
				current.add(new RustSyntaxNode(kind, true, start, end, current));
				offset = end;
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
				errors.add(new SyntaxError(message, position));
			}
		});
		for(int k = 0; k < lexed.errorCount(); k++) {
			errors.add(new SyntaxError(lexed.errorMessage(k), lexed.textStart(lexed.errorToken(k))));
		}
		return new Parse(root[0], errors);
	}

	/** The output of the parser for the lexed text from an entry point. */
	static Output parseTokens(LexedStr lexed, Edition edition, TopEntryPoint entryPoint) {
		Input input = Shortcuts.toInput(lexed, edition);
		Parser parser = new Parser(input);
		Grammar.parse(parser, entryPoint);
		return parser.finish();
	}
}
