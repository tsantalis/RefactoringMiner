package extension.base.lang.csharp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;
import org.junit.jupiter.api.Test;

import extension.base.Utf16CharStream;

class CSharpGrammarTest {
	private static final Path EXAMPLES = Paths.get("src/test/resources/csharp-grammar");

	private record Parse(CommonTokenStream tokens, List<String> errors) {}

	private static Parse parse(String content, List<String> symbols, boolean noSemantics) {
		List<String> errors = new ArrayList<>();
		BaseErrorListener listener = new BaseErrorListener() {
			@Override
			public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
				errors.add(line + ":" + charPositionInLine + " " + msg);
			}
		};
		CSharpLexer lexer = new CSharpLexer(new Utf16CharStream(content));
		symbols.forEach(lexer::addSymbol);
		lexer.removeErrorListeners();
		lexer.addErrorListener(listener);
		CommonTokenStream tokens = new CommonTokenStream(lexer);
		CSharpParser parser = new CSharpParser(tokens);
		parser.setNoSemantics(noSemantics);
		parser.removeErrorListeners();
		parser.addErrorListener(listener);
		parser.compilation_unit();
		return new Parse(tokens, errors);
	}

	private static String skippedText(Parse parse, String content) {
		StringBuilder skipped = new StringBuilder();
		for (Token token : parse.tokens().getTokens()) {
			if (token.getType() == CSharpLexer.SKIPPED_SECTION) {
				skipped.append(content, token.getStartIndex(), token.getStopIndex() + 1);
			}
		}
		return skipped.toString();
	}

	@Test
	void parsesTheGrammarExamplesWithoutErrors() throws IOException {
		List<Path> files;
		try (Stream<Path> stream = Files.list(EXAMPLES)) {
			files = stream.filter(p -> p.toString().endsWith(".cs")).sorted().collect(Collectors.toList());
		}
		assertEquals(25, files.size());
		for (Path file : files) {
			Parse parse = parse(Files.readString(file), List.of(), false);
			assertEquals(List.of(), parse.errors(), file.getFileName().toString());
		}
	}

	@Test
	void conditionalCompilationSymbolsSelectTheActiveBranch() {
		String content = """
				#if DEBUG
				class Debug { }
				#else
				class Release { }
				#endif
				""";
		Parse withoutSymbol = parse(content, List.of(), false);
		assertEquals(List.of(), withoutSymbol.errors());
		assertTrue(skippedText(withoutSymbol, content).contains("class Debug"));
		assertTrue(!skippedText(withoutSymbol, content).contains("class Release"));

		Parse withSymbol = parse(content, List.of("DEBUG"), false);
		assertEquals(List.of(), withSymbol.errors());
		assertTrue(skippedText(withSymbol, content).contains("class Release"));
		assertTrue(!skippedText(withSymbol, content).contains("class Debug"));
	}

	@Test
	void tokenOffsetsAreUtf16Offsets() {
		//the emoji is a surrogate pair, i.e., two UTF-16 offsets
		String content = "class A { string s = \"😀\"; int after; }";
		Parse parse = parse(content, List.of(), false);
		assertEquals(List.of(), parse.errors());
		Token after = parse.tokens().getTokens().stream().filter(t -> t.getText().equals("after")).findFirst().orElseThrow();
		assertEquals(content.indexOf("after"), after.getStartIndex());
		assertEquals(content.indexOf("after") + "after".length() - 1, after.getStopIndex());
	}

	@Test
	void corpusProbeReportsSyntaxErrors() {
		//the probe parses with SLL first and reports the errors of the LL fallback
		CSharpCorpusProbe.FileResult broken = CSharpCorpusProbe.parse(null, "class A { void M() { int x = ; } }");
		assertTrue(broken.llFallback());
		assertEquals(1, broken.errors().size());
		CSharpCorpusProbe.FileResult valid = CSharpCorpusProbe.parse(null, "class A { void M() { int x = 1; } }");
		assertEquals(List.of(), valid.errors());
	}

	@Test
	void semanticChecksCanBeTurnedOff() {
		//an implicitly typed local with more than one declarator is CS0819, which the grammar reports while parsing
		String content = "class A { void M() { var a = 1, b = 2; } }";
		assertTrue(!parse(content, List.of(), false).errors().isEmpty());
		assertEquals(List.of(), parse(content, List.of(), true).errors());
	}
}
