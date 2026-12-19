package extension.base.lang.rust.mbe;

import static extension.base.lang.rust.SyntaxKind.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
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

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import extension.base.lang.rust.Edition;
import extension.base.lang.rust.RustParser;
import extension.base.lang.rust.RustParser.Parse;
import extension.base.lang.rust.RustParser.SyntaxError;
import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.TopEntryPoint;
import extension.base.lang.rust.syntaxbridge.SyntaxBridge;
import extension.base.lang.rust.syntaxbridge.SyntaxBridge.DocCommentDesugarMode;
import extension.base.lang.rust.syntaxbridge.SyntaxBridge.ExpansionParse;
import extension.base.lang.rust.tt.DelimSpan;
import extension.base.lang.rust.tt.Delimiter;
import extension.base.lang.rust.tt.DelimiterKind;
import extension.base.lang.rust.tt.ErasedFileAstId;
import extension.base.lang.rust.tt.Span;
import extension.base.lang.rust.tt.SpanAnchor;
import extension.base.lang.rust.tt.SyntaxContext;
import extension.base.lang.rust.tt.TopSubtree;

/**
 * Step 8 of documentation/rust-parser-spike.md: the macro_rules! cases of rust-analyzer's hir-def/src/macro_expansion_tests
 * (mbe.rs and mbe/), read from a clone of rust-analyzer named by the environment variable RUST_ANALYZER (skipped without it).
 * rust-analyzer's check expands the macro calls of the file after name resolution and puts the pretty-printed expansions in
 * place of the calls; here a call resolves textually to the last definition of its name before it (or else the last one of the
 * file), which is what a single file without modules needs. The cases that need more are aborted (reported as skipped) with
 * the reason: several files or crates, spans and hygiene contexts (+spans, +syntaxctxt, which print rust-analyzer's AST ids),
 * built-in macros, and calls without a macro_rules! of the file.
 */
public class MacroExpansionTest {
	private static final Path TESTS = System.getenv("RUST_ANALYZER") == null ? null
			: Paths.get(System.getenv("RUST_ANALYZER"), "crates", "hir-def", "src", "macro_expansion_tests");

	@TestFactory
	Stream<DynamicTest> mbe() throws IOException {
		assumeTrue(TESTS != null && Files.isDirectory(TESTS), "RUST_ANALYZER does not name a rust-analyzer clone");
		List<DynamicTest> tests = new ArrayList<>();
		for(String file : List.of("mbe.rs", "mbe/matching.rs", "mbe/meta_syntax.rs", "mbe/metavar_expr.rs", "mbe/regression.rs", "mbe/tt_conversion.rs")) {
			String source = new String(Files.readAllBytes(TESTS.resolve(file)), StandardCharsets.UTF_8);
			Pattern pattern = Pattern.compile("fn (\\w+)\\(\\)|\\bcheck\\(\\s*(?://[^\\n]*\\n\\s*)*r(#+)\"(.*?)\"\\2,\\s*(?://[^\\n]*\\n\\s*)*expect!\\[\\[r(#+)\"(.*?)\"\\4\\]\\]", Pattern.DOTALL);
			Matcher matcher = pattern.matcher(source);
			String name = null;
			int index = 0;
			while(matcher.find()) {
				if(matcher.group(1) != null) {
					name = matcher.group(1);
					index = 0;
					continue;
				}
				String fixture = MbeTest.trimIndent(matcher.group(3));
				String expected = MbeTest.trimIndent(matcher.group(5));
				String testName = file + " " + name + (index++ == 0 ? "" : "#" + index);
				tests.add(DynamicTest.dynamicTest(testName, () -> assertEquals(expected, check(fixture))));
			}
		}
		assertEquals(138, tests.size());
		return tests.stream();
	}

	private static void apart(String reason) {
		Assumptions.abort(reason);
	}

	/** A macro definition of the file. */
	private record Definition(String name, int start, DeclarativeMacro mac, boolean builtin) {
	}

	/** rust-analyzer's check for a file without modules and dependencies. */
	static String check(String fixture) {
		Edition edition = Edition.CURRENT;
		if(fixture.contains("//- ")) {
			Matcher meta = Pattern.compile("^//- /\\w+\\.rs( edition:(\\d+))?\\n").matcher(fixture);
			if(!meta.lookingAt() || fixture.indexOf("\n//- ") >= 0 || meta.group(0).contains("crate:")) {
				apart("several files or crates (name resolution)");
			}
			if(meta.group(2) != null) {
				edition = Edition.of(meta.group(2));
			}
			fixture = fixture.substring(meta.end());
		}
		if(fixture.contains("+spans") || fixture.contains("+syntaxctxt")) {
			apart("spans and hygiene contexts (rust-analyzer's AST ids)");
		}
		String text = fixture;
		Parse parse = RustParser.parse(text, edition);
		List<Definition> definitions = new ArrayList<>();
		List<RustSyntaxNode> calls = new ArrayList<>();
		collect(parse, parse.root, edition, definitions, calls);
		List<int[]> ranges = new ArrayList<>();
		List<String> texts = new ArrayList<>();
		List<String> modules = new ArrayList<>();
		//rust-analyzer expands all calls, then replaces them from the last
		for(RustSyntaxNode call : calls) {
			Definition definition = resolve(definitions, callName(parse, call), call.start());
			if(definition == null) {
				apart("a call of a macro that is not a macro_rules! of the file: " + callName(parse, call));
			}
			if(definition.builtin) {
				apart("built-in macro " + definition.name);
			}
			ranges.add(new int[] {call.start(), call.end()});
			texts.add(expandCall(parse, call, definition, edition, modules));
		}
		StringBuilder expanded = new StringBuilder(text);
		for(int i = ranges.size() - 1; i >= 0; i--) {
			expanded.replace(ranges.get(i)[0], ranges.get(i)[1], texts.get(i));
		}
		//the modules declared in expansions are printed again (rust-analyzer's check prints the modules of the def map whose
		//declaration is in a macro file)
		for(String module : modules) {
			expanded.append('\n').append(module);
		}
		return expanded.toString();
	}

	private static String expandCall(Parse parse, RustSyntaxNode call, Definition definition, Edition edition, List<String> modules) {
		boolean tree = false, expectErrors = false;
		for(RustSyntaxNode child : call.children()) {
			if(child.kind() == COMMENT) {
				tree |= parse.text(child).contains("+tree");
				expectErrors |= parse.text(child).contains("+errors");
			}
		}
		SpanAnchor anchor = new SpanAnchor(0, edition, ErasedFileAstId.ROOT);
		SyntaxContext root = SyntaxContext.root(edition);
		RustSyntaxNode path = child(call, PATH);
		RustSyntaxNode pathOrCall = path != null ? path : call;
		Span span = new Span(pathOrCall.start(), pathOrCall.end(), anchor, root);
		//macro_arg: the token tree with its delimiters; an unbalanced call is not expanded
		RustSyntaxNode tokenTree = child(call, TOKEN_TREE);
		TopSubtree arg;
		if(tokenTree == null) {
			arg = TopSubtree.fromTokenTrees(new Delimiter(span, span, DelimiterKind.INVISIBLE), TopSubtree.empty(DelimSpan.fromSingle(span)).tokenTrees());
		}
		else {
			SyntaxKind first = tokenTree.firstToken().kind();
			SyntaxKind last = tokenTree.lastToken().kind();
			boolean matched = first == L_PAREN && last == R_PAREN || first == L_BRACK && last == R_BRACK || first == L_CURLY && last == R_CURLY;
			if(!matched) {
				DelimiterKind kind = first == L_PAREN ? DelimiterKind.PARENTHESIS : first == L_BRACK ? DelimiterKind.BRACKET
						: first == L_CURLY ? DelimiterKind.BRACE : DelimiterKind.INVISIBLE;
				arg = TopSubtree.fromTokenTrees(new Delimiter(span, span, kind), TopSubtree.empty(DelimSpan.fromSingle(span)).tokenTrees());
			}
			else {
				arg = SyntaxBridge.syntaxNodeToTokenTree(tokenTree, parse.text, SyntaxBridge.SpanMapper.absolute(0, edition), span, DocCommentDesugarMode.MBE);
			}
		}
		StringBuilder expnText = new StringBuilder();
		TopSubtree output;
		ExpandError err;
		if(definition.mac.err() != null) {
			output = TopSubtree.empty(DelimSpan.fromSingle(span));
			err = null;
			expnText.append("/* error: macro definition has parse errors */");
		}
		else {
			ExpandResult<DeclarativeMacro.Expansion> result = definition.mac.expand(arg, s -> s, MacroCallStyle.FN_LIKE, span);
			output = result.value().tt();
			err = result.err();
			if(err != null) {
				expnText.append("/* error: ").append(err).append(" */");
			}
		}
		ExpansionParse expansion = SyntaxBridge.tokenTreeToSyntaxNode(output, expandTo(call), ctx -> ctx.edition());
		Parse expansionParse = expansion.parse();
		if(expectErrors) {
			assertTrue(!expansionParse.errors.isEmpty(), "no parse errors in expansion");
			for(SyntaxError e : expansionParse.errors) {
				expnText.append("/* parse error: ").append(e.message).append(" */\n");
			}
		}
		else {
			assertTrue(expansionParse.errors.isEmpty(), () -> "parse errors in expansion: " + expansionParse.debugDump());
		}
		expnText.append(reindent(indentLevel(parse, call), prettyPrint(expansionParse, expansionParse.root)));
		collectModules(expansionParse, expansionParse.root, modules);
		if(tree) {
			expnText.append('\n');
			String dump = expansionParse.debugDump();
			int errors = dump.indexOf("\nerror ");
			for(String line : (errors >= 0 ? dump.substring(0, errors + 1) : dump).split("(?<=\n)")) {
				expnText.append("// ").append(line);
			}
		}
		return expnText.toString();
	}

	private static void collectModules(Parse parse, RustSyntaxNode node, List<String> modules) {
		for(RustSyntaxNode child : node.children()) {
			//a module behind #[cfg(...)] is assumed configured out (no cfg is set in the test crate, as for feature = "std")
			if(child.kind() == MODULE && !hasCfg(parse, child)) {
				modules.add(prettyPrint(parse, child));
			}
			if(child.kind() == MODULE || child.kind() == ITEM_LIST) {
				collectModules(parse, child, modules);
			}
		}
	}

	private static boolean hasCfg(Parse parse, RustSyntaxNode item) {
		for(RustSyntaxNode child : item.children()) {
			if(child.kind() == ATTR && parse.text(child).replace(" ", "").startsWith("#[cfg(")) {
				return true;
			}
		}
		return false;
	}

	private static RustSyntaxNode child(RustSyntaxNode node, SyntaxKind kind) {
		for(RustSyntaxNode child : node.children()) {
			if(child.kind() == kind) {
				return child;
			}
		}
		return null;
	}

	/** The macro definitions and calls of the file, in the order of the text. */
	private static void collect(Parse parse, RustSyntaxNode node, Edition edition, List<Definition> definitions, List<RustSyntaxNode> calls) {
		if(node.isToken()) {
			return;
		}
		if(node.kind() == MACRO_RULES || node.kind() == MACRO_DEF) {
			RustSyntaxNode name = child(node, NAME);
			List<RustSyntaxNode> tokenTrees = new ArrayList<>();
			for(RustSyntaxNode child : node.children()) {
				if(child.kind() == TOKEN_TREE) {
					tokenTrees.add(child);
				}
			}
			SyntaxContext root = SyntaxContext.root(edition);
			SpanAnchor anchor = new SpanAnchor(0, edition, ErasedFileAstId.ROOT);
			Span span = new Span(node.start(), node.start(), anchor, root);
			DeclarativeMacro mac;
			if(node.kind() == MACRO_RULES) {
				mac = tokenTrees.isEmpty() ? DeclarativeMacro.fromErr(ParseError.expected("expected a token tree"))
						: DeclarativeMacro.parseMacroRules(tokenTree(parse, tokenTrees.get(0), edition, span), ctx -> ctx.edition());
			}
			else {
				TopSubtree args = tokenTrees.size() == 2 ? tokenTree(parse, tokenTrees.get(0), edition, span) : null;
				mac = DeclarativeMacro.parseMacro2(args, tokenTree(parse, tokenTrees.get(tokenTrees.size() - 1), edition, span), ctx -> ctx.edition());
			}
			if(name != null) {
				definitions.add(new Definition(stripRaw(parse.text(name)), node.start(), mac, parse.text(node).contains("rustc_builtin_macro")));
			}
			return;
		}
		if(node.kind() == MACRO_CALL) {
			calls.add(node);
		}
		for(RustSyntaxNode child : node.children()) {
			collect(parse, child, edition, definitions, calls);
		}
	}

	private static TopSubtree tokenTree(Parse parse, RustSyntaxNode node, Edition edition, Span span) {
		return SyntaxBridge.syntaxNodeToTokenTree(node, parse.text, SyntaxBridge.SpanMapper.absolute(0, edition), span, DocCommentDesugarMode.MBE);
	}

	private static String stripRaw(String name) {
		return name.startsWith("r#") ? name.substring(2) : name;
	}

	/** The name of the macro of a call: the last identifier of its path. */
	private static String callName(Parse parse, RustSyntaxNode call) {
		RustSyntaxNode path = child(call, PATH);
		String name = null;
		for(RustSyntaxNode token = path == null ? null : path.firstToken(); token != null && token.start() < path.end(); token = token.nextToken()) {
			if(token.kind() == IDENT) {
				name = stripRaw(parse.text(token));
			}
		}
		return name;
	}

	/** The last definition of the name before the call (textual scope), or else the last one of the file. */
	private static Definition resolve(List<Definition> definitions, String name, int callStart) {
		Definition before = null, any = null;
		for(Definition definition : definitions) {
			if(definition.name.equals(name)) {
				any = definition;
				if(definition.start < callStart) {
					before = definition;
				}
			}
		}
		return before != null ? before : any;
	}

	/** hir-expand's ExpandTo::from_call_site. */
	private static TopEntryPoint expandTo(RustSyntaxNode call) {
		RustSyntaxNode parent = call.parent();
		if(parent == null) {
			return TopEntryPoint.MACRO_STMTS;
		}
		//macros in statement position are expression statements; the grandparent tells what is valid
		if(parent.kind() == MACRO_EXPR && parent.parent() != null
				&& (parent.parent().kind() == EXPR_STMT || parent.parent().kind() == STMT_LIST || parent.parent().kind() == MACRO_STMTS)) {
			return TopEntryPoint.MACRO_STMTS;
		}
		switch(parent.kind()) {
		case MACRO_ITEMS: case SOURCE_FILE: case ITEM_LIST:
			return TopEntryPoint.MACRO_ITEMS;
		case MACRO_STMTS: case EXPR_STMT: case STMT_LIST:
			return TopEntryPoint.MACRO_STMTS;
		case MACRO_PAT:
			return TopEntryPoint.PATTERN;
		case MACRO_TYPE:
			return TopEntryPoint.TYPE;
		case ARG_LIST: case ARRAY_EXPR: case AWAIT_EXPR: case BIN_EXPR: case BREAK_EXPR: case CALL_EXPR: case CAST_EXPR: case CLOSURE_EXPR: case FIELD_EXPR:
		case FOR_EXPR: case IF_EXPR: case INDEX_EXPR: case LET_EXPR: case MATCH_ARM: case MATCH_EXPR: case MATCH_GUARD: case METHOD_CALL_EXPR:
		case PAREN_EXPR: case PATH_EXPR: case PREFIX_EXPR: case RANGE_EXPR: case RECORD_EXPR_FIELD: case REF_EXPR: case RETURN_EXPR: case TRY_EXPR:
		case TUPLE_EXPR: case WHILE_EXPR: case MACRO_EXPR:
			return TopEntryPoint.EXPR;
		default:
			//unknown: a guess
			return TopEntryPoint.MACRO_ITEMS;
		}
	}

	/** IndentLevel::from_node: the indentation of the last whitespace with a newline before the first token of the node. */
	private static int indentLevel(Parse parse, RustSyntaxNode node) {
		for(RustSyntaxNode token = node.firstToken(); token != null; token = token.prevToken()) {
			if(token.kind() == WHITESPACE) {
				String text = parse.text(token);
				int pos = text.lastIndexOf('\n');
				if(pos >= 0) {
					return text.substring(pos + 1).codePointCount(0, text.length() - pos - 1) / 4;
				}
			}
		}
		return 0;
	}

	private static String reindent(int indent, String pp) {
		if(!pp.contains("\n")) {
			return pp;
		}
		String[] lines = pp.split("(?<=\n)");
		StringBuilder res = new StringBuilder(lines[0]);
		for(int i = 1; i < lines.length; i++) {
			if(!lines[i].trim().isEmpty()) {
				res.append("    ".repeat(indent));
			}
			res.append(lines[i]);
		}
		return res.toString();
	}

	private static boolean isIdentLike(SyntaxKind kind) {
		return kind.isAnyIdentifier() || kind == LIFETIME_IDENT || kind.isLiteral();
	}

	/** pretty_print_macro_expansion of hir-def's tests, without spans. */
	static String prettyPrint(Parse parse, RustSyntaxNode expn) {
		StringBuilder res = new StringBuilder();
		SyntaxKind prevKind = EOF;
		int indentLevel = 0;
		for(RustSyntaxNode token = expn.firstToken(); token != null && token.start() < expn.end(); token = token.nextToken()) {
			SyntaxKind curr = token.kind();
			String space;
			if(prevKind.isTrivia() || curr.isTrivia()) {
				space = "";
			}
			else if(prevKind.isLiteral() && !curr.isPunct()) {
				space = " ";
			}
			else if(prevKind == L_CURLY && curr == R_CURLY) {
				space = "";
			}
			else if(prevKind == EQ || curr == EQ) {
				space = " ";
			}
			else if(curr == L_CURLY) {
				space = " ";
			}
			else if(prevKind == SEMICOLON || prevKind == L_CURLY || prevKind == R_CURLY) {
				space = "\n";
			}
			else if(curr == R_CURLY) {
				space = "\n";
			}
			else if(isIdentLike(prevKind) && isIdentLike(curr)) {
				space = " ";
			}
			else if(prevKind == R_ANGLE && curr == IDENT) {
				space = " ";
			}
			else if(prevKind == R_ANGLE && curr.isKeyword(Edition.CURRENT)) {
				space = " ";
			}
			else if(prevKind == THIN_ARROW || curr == THIN_ARROW) {
				space = " ";
			}
			else if(prevKind == AMP2 || curr == AMP2) {
				space = " ";
			}
			else if(prevKind == COMMA) {
				space = " ";
			}
			else if(prevKind == COLON && (curr == IDENT || curr == L_PAREN)) {
				space = " ";
			}
			else if(prevKind == COLON && curr.isKeyword(Edition.CURRENT)) {
				space = " ";
			}
			else if(prevKind == FN_KW && curr == L_PAREN) {
				space = "";
			}
			else if(prevKind == R_BRACK && curr.isKeyword(Edition.CURRENT)) {
				space = " ";
			}
			else if(prevKind == R_BRACK && curr == POUND) {
				space = "\n";
			}
			else if(prevKind == SELF_TYPE_KW && curr == COLON2) {
				space = "";
			}
			else if(prevKind.isKeyword(Edition.CURRENT)) {
				space = " ";
			}
			else {
				space = "";
			}
			if(prevKind == L_CURLY) {
				indentLevel++;
			}
			else if(prevKind == R_CURLY) {
				indentLevel--;
			}
			res.append(space);
			if(space.equals("\n")) {
				int level = curr == R_CURLY ? indentLevel - 1 : indentLevel;
				res.append("    ".repeat(Math.max(level, 0)));
			}
			prevKind = curr;
			res.append(parse.text(token));
		}
		return res.toString();
	}
}
