package extension.base.lang.rust.mbe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import extension.base.lang.rust.Edition;
import extension.base.lang.rust.TopEntryPoint;
import extension.base.lang.rust.syntaxbridge.PrettifyMacroExpansion;
import extension.base.lang.rust.syntaxbridge.SyntaxBridge;
import extension.base.lang.rust.tt.ErasedFileAstId;
import extension.base.lang.rust.tt.Span;
import extension.base.lang.rust.tt.SpanAnchor;
import extension.base.lang.rust.tt.SyntaxContext;
import extension.base.lang.rust.tt.TopSubtree;

/**
 * The tests of rust-analyzer's mbe crate (step 7 of documentation/rust-parser-spike.md): the check cases of mbe/src/tests.rs, read
 * from a clone of rust-analyzer named by the environment variable RUST_ANALYZER (skipped without it), and cases with no outside
 * data.
 */
public class MbeTest {
	private static final Path CRATE = System.getenv("RUST_ANALYZER") == null ? null : Paths.get(System.getenv("RUST_ANALYZER"), "crates", "mbe", "src");

	/** rust-analyzer's check_: the error, the debug form of the output token tree, and the prettified expansion. */
	static String check(Edition defEdition, Edition callEdition, String decl, String arg) {
		TopSubtree declTt = SyntaxBridge.parseToTokenTree(defEdition, new SpanAnchor(0, defEdition, ErasedFileAstId.ROOT),
				SyntaxContext.root(Edition.CURRENT), decl);
		assertNotNull(declTt);
		DeclarativeMacro mac = DeclarativeMacro.parseMacroRules(declTt, ctx -> defEdition);
		SpanAnchor callAnchor = new SpanAnchor(1, callEdition, ErasedFileAstId.ROOT);
		TopSubtree argTt = SyntaxBridge.parseToTokenTree(callEdition, callAnchor, SyntaxContext.root(Edition.CURRENT), arg);
		assertNotNull(argTt);
		ExpandResult<DeclarativeMacro.Expansion> res = mac.expand(argTt, span -> span, MacroCallStyle.FN_LIKE,
				new Span(0, arg.length(), callAnchor, SyntaxContext.root(Edition.CURRENT)));
		StringBuilder sb = new StringBuilder();
		if(res.err() != null) {
			sb.append(res.err().debug()).append("\n\n");
		}
		sb.append(res.value().tt().debug()).append("\n\n");
		SyntaxBridge.ExpansionParse parse = SyntaxBridge.tokenTreeToSyntaxNode(res.value().tt(), TopEntryPoint.SOURCE_FILE, ctx -> defEdition);
		sb.append(PrettifyMacroExpansion.prettifyMacroExpansion(parse.parse(), token -> null));
		return sb.toString();
	}

	static Edition edition(String name) {
		switch(name) {
		case "CURRENT": return Edition.CURRENT;
		case "Edition2015": return Edition.EDITION_2015;
		case "Edition2018": return Edition.EDITION_2018;
		case "Edition2021": return Edition.EDITION_2021;
		default: return Edition.EDITION_2024;
		}
	}

	/** expect-test's comparison: the expected text without its first newline and common indentation. */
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
		for(String line : text.split("(?<=\n)")) {
			String content = line.endsWith("\n") ? line.substring(0, line.length() - 1) : line;
			sb.append(content.length() <= indent ? line.replaceFirst("^ +", "") : line.substring(indent));
		}
		return sb.toString();
	}

	private static final String RAW = "r#\"(.*?)\"#";
	private static final String EXPECT = "expect!\\[\\[" + RAW + "\\]\\]";

	@TestFactory
	Stream<DynamicTest> tests() throws IOException {
		assumeTrue(CRATE != null && Files.isDirectory(CRATE), "RUST_ANALYZER does not name a rust-analyzer clone");
		String source = new String(Files.readAllBytes(CRATE.resolve("tests.rs")), StandardCharsets.UTF_8);
		//check(edition, edition, decl, arg, expect) and, in minus_belongs_to_literal, check(arg, expect) with the decl of the function
		Pattern pattern = Pattern.compile("fn (\\w+)\\(\\)|let decl = " + RAW + ";|check\\(\\s*Edition::(\\w+),\\s*Edition::(\\w+),\\s*" + RAW + ",\\s*" + RAW
				+ ",\\s*" + EXPECT + "|check\\(\\s*\"([^\"]*)\",\\s*" + EXPECT, Pattern.DOTALL);
		Matcher matcher = pattern.matcher(source);
		List<DynamicTest> tests = new ArrayList<>();
		String name = null;
		String decl = null;
		int index = 0;
		while(matcher.find()) {
			if(matcher.group(1) != null) {
				name = matcher.group(1);
				decl = null;
				index = 0;
				continue;
			}
			if(matcher.group(2) != null) {
				decl = matcher.group(2);
				continue;
			}
			String testName = name + (index++ == 0 ? "" : "#" + index);
			if(matcher.group(3) != null) {
				Edition defEdition = edition(matcher.group(3));
				Edition callEdition = edition(matcher.group(4));
				String testDecl = matcher.group(5);
				String arg = matcher.group(6);
				String expected = trimIndent(matcher.group(7));
				tests.add(DynamicTest.dynamicTest(testName, () -> assertEquals(expected, check(defEdition, callEdition, testDecl, arg))));
			}
			else {
				String testDecl = decl;
				String arg = matcher.group(8);
				String expected = trimIndent(matcher.group(9));
				tests.add(DynamicTest.dynamicTest(testName, () -> assertEquals(expected, check(Edition.CURRENT, Edition.CURRENT, testDecl, arg))));
			}
		}
		assertEquals(19, tests.size());
		return tests.stream();
	}

	/** The prettified expansion of a call, with no error. */
	private static String expand(String decl, String arg) {
		String result = check(Edition.CURRENT, Edition.CURRENT, decl, arg);
		assertTrue(!result.startsWith("ExpandError"), result);
		return result.substring(result.lastIndexOf("\n\n") + 2);
	}

	@Test
	public void repetitionsAndSeparators() {
		String decl = "($($name:ident = $value:expr),* $(,)?) => { $(let $name = $value;)* };";
		assertEquals("let a = 1;\nlet b = (2+3);", expand(decl, "a = 1, b = 2 + 3,"));
		assertEquals("", expand(decl, ""));
		//nested repetitions, ${count} and ${index}
		String nested = "($($i:ident $($e:expr),*);*) => { $(fn $i() -> usize { ${count($e)} + ${index()} })* };";
		assertEquals("fn foo() -> usize {\n    3+0\n}\nfn bar() -> usize {\n    1+1\n}", expand(nested, "foo 1, 2, 3; bar 4"));
	}

	//an optional group repeated for a variable with several values (rust-analyzer issue 20480)
	@Test
	public void optionalGroupWithSeveralValues() {
		String decl = "($( Foo $($t:ty)? ),+) => { $( $( impl Tr for $t {} )+ )? };";
		assertEquals("impl Tr for A {}\nimpl Tr for B {}", expand(decl, "Foo A, Foo B"));
	}

	@Test
	public void rulesAndFragments() {
		String decl = "(struct $name:ident { $($f:ident : $t:ty),* }) => { struct $name { $($f: $t),* } };"
				+ "($v:vis fn $name:ident) => { $v fn $name() {} };"
				+ "($p:path) => { let _ = $p; };";
		assertEquals("struct S {\n    a: u8, b: Vec<u8>\n}", expand(decl, "struct S { a: u8, b: Vec<u8> }"));
		//the prettifier puts no space after a closing parenthesis
		assertEquals("pub(crate)fn f(){}", expand(decl, "pub(crate) fn f"));
		//a path matched as a type gets :: before its generic arguments; the spaces are those of rust-analyzer's
		//test_type_path_is_transcribed_as_expr_path (let S:: <i32> ;)
		assertEquals("let _ = Vec:: <u8> ;", expand(decl, "Vec<u8>"));
	}

	@Test
	public void errors() {
		DeclarativeMacro mac = DeclarativeMacro.parseMacroRules(
				SyntaxBridge.parseToTokenTree(Edition.CURRENT, SyntaxBridge.DUMMY_ANCHOR, SyntaxBridge.DUMMY.ctx(), "($()*) => {};"), ctx -> Edition.CURRENT);
		assertEquals("empty token tree in repetition", mac.err().toString());
		mac = DeclarativeMacro.parseMacroRules(
				SyntaxBridge.parseToTokenTree(Edition.CURRENT, SyntaxBridge.DUMMY_ANCHOR, SyntaxBridge.DUMMY.ctx(), "($a:ident) => { $a } ($b:ident) => {}"),
				ctx -> Edition.CURRENT);
		assertEquals("expected `;`", mac.err().toString());
		assertEquals(1, mac.numRules());
		mac = DeclarativeMacro.parseMacroRules(
				SyntaxBridge.parseToTokenTree(Edition.CURRENT, SyntaxBridge.DUMMY_ANCHOR, SyntaxBridge.DUMMY.ctx(), "(a) => { 1 }; (b) => { 2 };"),
				ctx -> Edition.CURRENT);
		assertNull(mac.err());
		ExpandResult<DeclarativeMacro.Expansion> result = mac.expand(
				SyntaxBridge.parseToTokenTree(Edition.CURRENT, SyntaxBridge.DUMMY_ANCHOR, SyntaxBridge.DUMMY.ctx(), "c"), span -> span, MacroCallStyle.FN_LIKE,
				SyntaxBridge.DUMMY);
		assertEquals("unexpected token in input", result.err().toString());
		result = mac.expand(SyntaxBridge.parseToTokenTree(Edition.CURRENT, SyntaxBridge.DUMMY_ANCHOR, SyntaxBridge.DUMMY.ctx(), "b"), span -> span,
				MacroCallStyle.FN_LIKE, SyntaxBridge.DUMMY);
		assertNull(result.err());
		assertEquals(1, result.value().matchedArm());
	}
}
