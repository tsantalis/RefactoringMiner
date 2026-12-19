package extension.base.lang.rust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import extension.base.lang.rust.Grammar.TopEntryPoint;

/**
 * Compares the parser with the tree dumps of rust-analyzer's parser tests (crates/parser/src/tests.rs), from the rust-analyzer
 * clone named by the environment variable RUST_ANALYZER; skipped without it.
 */
public class RustParserTest {
	private static final Pattern INLINE_EDITION = Pattern.compile("^// (20\\d\\d)\n");

	@TestFactory
	Stream<DynamicTest> parseOk() throws IOException {
		return cases("parser/ok", false, false);
	}

	@TestFactory
	Stream<DynamicTest> parseErr() throws IOException {
		return cases("parser/err", true, false);
	}

	@TestFactory
	Stream<DynamicTest> parseInlineOk() throws IOException {
		return cases("parser/inline/ok", false, true);
	}

	@TestFactory
	Stream<DynamicTest> parseInlineErr() throws IOException {
		return cases("parser/inline/err", true, true);
	}

	private static Stream<DynamicTest> cases(String folder, boolean withErrors, boolean inline) throws IOException {
		Path testData = RustLexerTest.TEST_DATA;
		assumeTrue(testData != null && Files.isDirectory(testData), "RUST_ANALYZER does not name a rust-analyzer clone");
		List<Path> files;
		try(Stream<Path> stream = Files.list(testData.resolve(folder))) {
			files = stream.filter(p -> p.toString().endsWith(".rs")).sorted().collect(Collectors.toList());
		}
		assertTrue(!files.isEmpty());
		return files.stream().map(rs -> DynamicTest.dynamicTest(rs.getFileName().toString(), () -> {
			String text = RustLexerTest.read(rs);
			Path rast = rs.resolveSibling(rs.getFileName().toString().replaceAll("\\.rs$", ".rast"));
			Edition edition = Edition.CURRENT;
			if(inline) {
				//the edition of an inline test is in its first line, i.e., // 2015
				Matcher matcher = INLINE_EDITION.matcher(text);
				if(matcher.find()) {
					edition = Edition.of(matcher.group(1));
				}
			}
			List<String> errors = new ArrayList<>();
			String actual = dump(text, edition, errors);
			assertEquals(withErrors, !errors.isEmpty(), withErrors ? "no errors in an ERR file" : "errors in an OK file");
			assertEquals(RustLexerTest.read(rast), actual);
		}));
	}

	/** The dump of parse in tests.rs: the indented tree, then the errors, with byte offsets of the UTF-8 text. */
	static String dump(String text, Edition edition, List<String> errors) {
		LexedStr lexed = LexedStr.lex(text, edition);
		Output output = RustParser.parseTokens(lexed, edition, TopEntryPoint.SOURCE_FILE);
		StringBuilder result = new StringBuilder();
		StringBuilder indent = new StringBuilder();
		int[] length = new int[1];
		Shortcuts.intersperseTrivia(lexed, output, new Shortcuts.Sink() {
			@Override
			public void token(SyntaxKind kind, int start, int end) {
				length[0] = end;
				result.append(indent).append(kind).append(' ').append(RustLexerTest.debug(text.substring(start, end))).append('\n');
			}

			@Override
			public void enter(SyntaxKind kind) {
				result.append(indent).append(kind).append('\n');
				indent.append("  ");
			}

			@Override
			public void exit() {
				indent.setLength(indent.length() - 2);
			}

			@Override
			public void error(String message, int position) {
				//rust-analyzer reports the token index of an illegal float literal, not a text offset
				int offset = message.equals("illegal float literal") ? position : utf8Offset(text, position);
				errors.add("error " + offset + ": " + message + "\n");
			}
		});
		assertEquals(text.length(), length[0], "didn't parse all text");
		for(int k = 0; k < lexed.errorCount(); k++) {
			errors.add("error " + utf8Offset(text, lexed.textStart(lexed.errorToken(k))) + ": " + lexed.errorMessage(k) + "\n");
		}
		for(String error : errors) {
			result.append(error);
		}
		return result.toString();
	}

	static int utf8Offset(String text, int utf16Offset) {
		return text.substring(0, utf16Offset).getBytes(StandardCharsets.UTF_8).length;
	}
}
