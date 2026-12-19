package extension.base.lang.rust.syntaxbridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import extension.base.lang.rust.Edition;
import extension.base.lang.rust.RustParser;
import extension.base.lang.rust.RustParser.Parse;
import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxTreeBuilder;
import extension.base.lang.rust.TopEntryPoint;
import extension.base.lang.rust.syntaxbridge.SyntaxBridge.DocCommentDesugarMode;
import extension.base.lang.rust.syntaxbridge.SyntaxBridge.ExpansionParse;
import extension.base.lang.rust.tt.Cursor;
import extension.base.lang.rust.tt.Punct;
import extension.base.lang.rust.tt.Spacing;
import extension.base.lang.rust.tt.TokenTree;
import extension.base.lang.rust.tt.TopSubtree;

/**
 * The tests of rust-analyzer's syntax-bridge crate (step 6 of documentation/rust-parser-spike.md): tests.rs and the tests of
 * prettify_macro_expansion.rs, read from a clone of rust-analyzer named by the environment variable RUST_ANALYZER (skipped
 * without it), and a round trip that needs no outside data.
 */
public class SyntaxBridgeTest {
	private static final Path CRATE = System.getenv("RUST_ANALYZER") == null ? null
			: Paths.get(System.getenv("RUST_ANALYZER"), "crates", "syntax-bridge", "src");

	private static String read(String file) throws IOException {
		assumeTrue(CRATE != null && Files.isDirectory(CRATE), "RUST_ANALYZER does not name a rust-analyzer clone");
		return new String(Files.readAllBytes(CRATE.resolve(file)), StandardCharsets.UTF_8);
	}

	/** The raw string literal r#"…"# that follows the marker in the Rust source. */
	private static String rawStringAfter(String source, String marker) {
		int start = source.indexOf(marker);
		assertTrue(start >= 0, marker);
		int open = source.indexOf("r#\"", start) + 3;
		return source.substring(open, source.indexOf("\"#", open));
	}

	/** stdx::trim_indent: without the first newline and the common indentation of the non-blank lines. */
	static String trimIndent(String text) {
		if(text.startsWith("\n")) {
			text = text.substring(1);
		}
		int indent = Integer.MAX_VALUE;
		for(String line : text.split("\n", -1)) {
			if(!line.trim().isEmpty()) {
				indent = Math.min(indent, line.length() - line.stripLeading().length());
			}
		}
		if(indent == Integer.MAX_VALUE) {
			indent = 0;
		}
		StringBuilder sb = new StringBuilder();
		String[] lines = text.split("(?<=\n)");
		for(String line : lines) {
			String content = line.endsWith("\n") ? line.substring(0, line.length() - 1) : line;
			if(content.length() <= indent) {
				sb.append(line.replaceFirst("^ +", ""));
			}
			else {
				sb.append(line.substring(indent));
			}
		}
		return sb.toString();
	}

	/**
	 * test_utils::extract_annotations for the ^ markers: an annotation //  ^ text refers to the columns of its carets in the last
	 * line above it that is long enough.
	 */
	static Map<Integer, String> extractAnnotations(String text) {
		Map<Integer, String> result = new HashMap<>();
		TreeMap<Integer, Integer> lineStartMap = new TreeMap<>();
		int lineStart = 0;
		for(String line : text.split("(?<=\n)")) {
			int lineLength;
			int slashes = line.indexOf("//");
			if(slashes >= 0) {
				int annotationOffset = slashes + 2;
				String suffix = line.substring(annotationOffset).replaceAll("\n$", "");
				int offset = 0;
				int idx;
				while((idx = suffix.indexOf('^', offset)) >= 0) {
					int len = 0;
					while(idx + len < suffix.length() && suffix.charAt(idx + len) == '^') {
						len++;
					}
					int next = suffix.indexOf('^', idx + len);
					String content = suffix.substring(idx + len, next < 0 ? suffix.length() : next).trim();
					int rangeStart = annotationOffset + idx;
					int rangeEnd = rangeStart + len;
					int start = lineStartMap.ceilingEntry(rangeEnd).getValue();
					result.put(start + rangeStart, content);
					offset = next < 0 ? suffix.length() : next;
				}
				lineLength = annotationOffset;
			}
			else {
				lineLength = line.length();
			}
			TreeMap<Integer, Integer> kept = new TreeMap<>(lineStartMap.tailMap(lineLength, true));
			lineStartMap = kept;
			lineStartMap.put(lineLength, lineStart);
			lineStart += line.length();
		}
		return result;
	}

	@Test
	public void punctSpacing() throws IOException {
		String fixture = rawStringAfter(read("tests.rs"), "fn punct_spacing()");
		Parse parse = RustParser.parse(fixture, Edition.CURRENT);
		TopSubtree subtree = SyntaxBridge.syntaxNodeToTokenTree(parse.root, parse.text, SyntaxBridge.DUMMY_TEST_SPAN_MAP, SyntaxBridge.DUMMY,
				DocCommentDesugarMode.MBE);
		Map<Integer, String> annotations = extractAnnotations(fixture);
		assertEquals(24, annotations.size());
		Cursor cursor = subtree.asTokenTrees().cursor();
		while(!cursor.eof()) {
			TokenTree tokenTree;
			while((tokenTree = cursor.tokenTree()) != null) {
				if(tokenTree instanceof Punct punct) {
					String expected = annotations.remove(punct.span().start());
					if(expected != null) {
						assertEquals(expected.equals("Alone") ? Spacing.ALONE : Spacing.JOINT, punct.spacing(), "at " + punct.span());
					}
				}
				cursor.bump();
			}
			cursor.bumpOrEnd();
		}
		assertTrue(annotations.isEmpty(), "unchecked annotations: " + annotations);
	}

	@Test
	public void scientificNotationFieldAccessRecovers() throws IOException {
		String source = read("tests.rs");
		String fixture = rawStringAfter(source, "fn scientific_notation_field_access_recovers()");
		String expected = trimIndent(rawStringAfter(source.substring(source.indexOf("fn scientific_notation_field_access_recovers()")), "expect![["));
		TopSubtree tt = SyntaxBridge.parseToTokenTreeStaticSpan(Edition.CURRENT, SyntaxBridge.DUMMY, fixture);
		assertNotNull(tt);
		ExpansionParse parse = SyntaxBridge.tokenTreeToSyntaxNode(tt, TopEntryPoint.SOURCE_FILE, ctx -> Edition.CURRENT);
		assertEquals(expected, parse.parse().debugDump());
	}

	/** The check_pretty cases of prettify_macro_expansion.rs: the fixture and the expected text. */
	@TestFactory
	Stream<DynamicTest> prettify() throws IOException {
		String source = read("prettify_macro_expansion.rs");
		Pattern pattern = Pattern.compile("fn (test_\\w+)\\(\\)|check_pretty\\(\\s*r#\"(.*?)\"#,\\s*expect!\\[\\[r#\"(.*?)\"#\\]\\]", Pattern.DOTALL);
		Matcher matcher = pattern.matcher(source);
		List<DynamicTest> tests = new ArrayList<>();
		String name = null;
		int index = 0;
		while(matcher.find()) {
			if(matcher.group(1) != null) {
				name = matcher.group(1);
				index = 0;
				continue;
			}
			String fixture = trimIndent(matcher.group(2));
			String expected = trimIndent(matcher.group(3));
			tests.add(DynamicTest.dynamicTest(name + (index++ == 0 ? "" : "#" + index), () -> {
				Parse parse = removeWhitespaces(RustParser.parse(fixture, Edition.CURRENT));
				String pretty = PrettifyMacroExpansion.prettifyMacroExpansion(parse, token -> null);
				if(pretty.contains("\n")) {
					pretty += "\n";
				}
				assertEquals(expected, pretty);
			}));
		}
		assertEquals(9, tests.size());
		return tests.stream();
	}

	/** The tree without its trivia tokens. */
	private static Parse removeWhitespaces(Parse parse) {
		SyntaxTreeBuilder builder = new SyntaxTreeBuilder();
		copy(parse, parse.root, builder);
		return builder.finish();
	}

	private static void copy(Parse parse, RustSyntaxNode node, SyntaxTreeBuilder builder) {
		if(node.isToken()) {
			if(!node.kind().isTrivia()) {
				builder.token(node.kind(), parse.text(node));
			}
			return;
		}
		builder.startNode(node.kind());
		for(RustSyntaxNode child : node.children()) {
			copy(parse, child, builder);
		}
		builder.finishNode();
	}

	/**
	 * A text to a token tree and back to a syntax tree: the tokens are the same, except the doc comment, which becomes an
	 * attribute, and the whitespace between adjoint punctuations that are not joint.
	 */
	@Test
	public void roundTrip() {
		String text = "/// Doc \"x\"\nfn f<'a>(x: &'a str) -> u8 { let y = x.0.1 + 1e3; a::b!(c, d); y >> 2; 'l: loop {} }";
		TopSubtree tt = SyntaxBridge.parseToTokenTree(Edition.CURRENT, SyntaxBridge.DUMMY_ANCHOR, SyntaxBridge.DUMMY.ctx(), text);
		assertNotNull(tt);
		ExpansionParse parse = SyntaxBridge.tokenTreeToSyntaxNode(tt, TopEntryPoint.SOURCE_FILE, ctx -> Edition.CURRENT);
		//no whitespace between the tokens, except between two punctuations of which the first is alone (x: &'a)
		assertEquals("#[doc=\" Doc \\\"x\\\"\"]fnf<'a>(x: &'astr)->u8{lety=x.0.1+1e3;a::b!(c,d);y>>2;'l:loop{}}", parse.parse().text);
		assertTrue(parse.parse().errors.isEmpty(), parse.parse().errors.toString());
		//the span of a token of the expansion is the span of the token of the text
		int fn = parse.parse().text.indexOf("fn");
		assertEquals(text.indexOf("fn"), parse.spanMap().spanAt(fn).start());
		assertEquals("SOURCE_FILE", parse.parse().root.kind().toString());
		//in the tree of a text, the float of a field access x.0.1 is already split into 0 . 1
		TopSubtree back = SyntaxBridge.syntaxNodeToTokenTree(RustParser.parse(text).root, text, SyntaxBridge.SpanMapper.absolute(0, Edition.CURRENT),
				SyntaxBridge.DUMMY, DocCommentDesugarMode.MBE);
		assertEquals("# [doc = r#\" Doc \"x\"\"#] fn f <'a > (x : &'a str) -> u8 {let y = x . 0 . 1 + 1e3 ; a :: b ! (c , d) ; y >> 2 ; 'l : loop {}}",
				back.toString());
	}
}
