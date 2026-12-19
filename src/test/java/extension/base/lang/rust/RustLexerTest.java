package extension.base.lang.rust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Compares the lexer with the token dumps of rust-analyzer's lexer tests. The test data is not in the repository: the
 * environment variable RUST_ANALYZER names a clone of rust-analyzer at the commit pinned in documentation/rust-parser-spike.md,
 * and the test is skipped without it.
 */
public class RustLexerTest {
	/** The folder crates/parser/test_data of the rust-analyzer clone, or null. */
	static final Path TEST_DATA = System.getenv("RUST_ANALYZER") == null ? null
			: Paths.get(System.getenv("RUST_ANALYZER"), "crates", "parser", "test_data");

	@TestFactory
	Stream<DynamicTest> lexOk() throws IOException {
		return cases("lexer/ok");
	}

	@TestFactory
	Stream<DynamicTest> lexErr() throws IOException {
		return cases("lexer/err");
	}

	static Stream<DynamicTest> cases(String folder) throws IOException {
		assumeTrue(TEST_DATA != null && Files.isDirectory(TEST_DATA), "RUST_ANALYZER does not name a rust-analyzer clone");
		List<Path> files;
		try(Stream<Path> stream = Files.list(TEST_DATA.resolve(folder))) {
			files = stream.filter(p -> p.toString().endsWith(".rs")).sorted().collect(Collectors.toList());
		}
		assertTrue(!files.isEmpty());
		return files.stream().map(rs -> DynamicTest.dynamicTest(rs.getFileName().toString(), () -> {
			String text = read(rs);
			Path rast = rs.resolveSibling(rs.getFileName().toString().replaceAll("\\.rs$", ".rast"));
			assertEquals(read(rast), lex(text, inferEdition(text)));
		}));
	}

	static String read(Path path) throws IOException {
		return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
	}

	/** The edition of a test case: //@ edition: NNNN at the start, otherwise the current one. */
	static Edition inferEdition(String text) {
		String directive = "//@ edition: ";
		if(text.startsWith(directive)) {
			return Edition.of(text.substring(directive.length(), directive.length() + 4));
		}
		return Edition.CURRENT;
	}

	static String lex(String text, Edition edition) {
		LexedStr lexed = LexedStr.lex(text, edition);
		StringBuilder result = new StringBuilder();
		for(int i = 0; i < lexed.length(); i++) {
			result.append(lexed.kind(i)).append(' ').append(debug(lexed.text(i)));
			String error = lexed.error(i);
			if(error != null) {
				result.append(" error: ").append(error);
			}
			result.append('\n');
		}
		return result.toString();
	}

	/** The Debug format of a Rust string: in quotes, with the escapes of char::escape_debug. */
	static String debug(String text) {
		StringBuilder result = new StringBuilder("\"");
		for(int i = 0; i < text.length(); ) {
			int c = text.codePointAt(i);
			i += Character.charCount(c);
			switch(c) {
			case '\t': result.append("\\t"); break;
			case '\r': result.append("\\r"); break;
			case '\n': result.append("\\n"); break;
			case '\\': result.append("\\\\"); break;
			case '"': result.append("\\\""); break;
			case 0: result.append("\\0"); break;
			default:
				if(printable(c)) {
					result.appendCodePoint(c);
				}
				else {
					result.append("\\u{").append(Integer.toHexString(c)).append('}');
				}
			}
		}
		return result.append('"').toString();
	}

	private static boolean printable(int c) {
		switch(Character.getType(c)) {
		case Character.CONTROL:
		case Character.FORMAT:
		case Character.UNASSIGNED:
		case Character.PRIVATE_USE:
		case Character.SURROGATE:
		case Character.LINE_SEPARATOR:
		case Character.PARAGRAPH_SEPARATOR:
			return false;
		case Character.SPACE_SEPARATOR:
			return c == ' ';
		default:
			return true;
		}
	}
}
