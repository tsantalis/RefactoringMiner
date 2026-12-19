package extension.base.lang.rust.tt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import extension.base.lang.rust.Edition;

/**
 * Unit tests of the token trees (step 5 of documentation/rust-parser-spike.md). The expected values follow the Rust code of
 * rust-analyzer's tt crate; the dumps of the macro expansion tests check the port further in steps 6 to 8.
 */
public class TtTest {
	private static final SpanAnchor ANCHOR = new SpanAnchor(0, Edition.EDITION_2024, ErasedFileAstId.ROOT);
	private static final SyntaxContext ROOT = SyntaxContext.root(Edition.EDITION_2024);

	private static Span span(int start, int end) {
		return new Span(start, end, ANCHOR, ROOT);
	}

	private static Ident ident(String text, int start) {
		return Ident.of(text, span(start, start + text.length()));
	}

	private static Punct punct(char ch, Spacing spacing, int start) {
		return new Punct(ch, spacing, span(start, start + 1));
	}

	/** a (b, c); */
	private static TopSubtree call() {
		TopSubtreeBuilder builder = new TopSubtreeBuilder(Delimiter.invisibleSpanned(span(0, 0)));
		builder.push(ident("a", 0));
		builder.open(DelimiterKind.PARENTHESIS, span(2, 3));
		builder.push(ident("b", 3));
		builder.push(punct(',', Spacing.ALONE, 4));
		builder.push(ident("c", 6));
		builder.close(span(7, 8));
		builder.push(punct(';', Spacing.ALONE, 8));
		return builder.build();
	}

	@Test
	public void builderGivesLengths() {
		TopSubtree tt = call();
		assertEquals(6, tt.topSubtree().len());
		List<TokenTree> flat = tt.serialized();
		assertEquals(7, flat.size());
		Subtree paren = (Subtree)flat.get(2);
		assertEquals(3, paren.len());
		assertEquals(span(2, 3), paren.delimiter().open());
		assertEquals(span(7, 8), paren.delimiter().close());
		assertEquals(DelimiterKind.INVISIBLE, tt.topSubtree().delimiter().kind());
	}

	@Test
	public void displayAndPretty() {
		TopSubtree tt = call();
		assertEquals("a (b , c) ;", tt.toString());
		assertEquals("a (b , c) ;", Tt.pretty(tt.tokenTrees()));
		TopSubtreeBuilder builder = new TopSubtreeBuilder(Delimiter.invisibleSpanned(span(0, 0)));
		builder.push(ident("a", 0));
		builder.push(punct(':', Spacing.JOINT, 1));
		builder.push(punct(':', Spacing.ALONE, 2));
		builder.push(ident("b", 3));
		TopSubtree path = builder.build();
		assertEquals("a :: b", path.toString());
		assertEquals("a :: b", Tt.pretty(path.tokenTrees()));
	}

	@Test
	public void debugDump() {
		String expected = String.join("\n",
				"SUBTREE $$ 0:Root[0000, 0]@0..0#ROOT2024 0:Root[0000, 0]@0..0#ROOT2024",
				"  IDENT   a 0:Root[0000, 0]@0..1#ROOT2024",
				"  SUBTREE () 0:Root[0000, 0]@2..3#ROOT2024 0:Root[0000, 0]@7..8#ROOT2024",
				"    IDENT   b 0:Root[0000, 0]@3..4#ROOT2024",
				"    PUNCT   , [alone] 0:Root[0000, 0]@4..5#ROOT2024",
				"    IDENT   c 0:Root[0000, 0]@6..7#ROOT2024",
				"  PUNCT   ; [alone] 0:Root[0000, 0]@8..9#ROOT2024");
		assertEquals(expected, call().debug());
	}

	@Test
	public void iterator() {
		TopSubtree tt = call();
		TtIter iter = tt.iter();
		TtIter.Savepoint savepoint = iter.savepoint();
		assertEquals("a", ((TtElement.LeafElement)iter.next()).leaf().toString());
		TtElement.SubtreeElement paren = iter.expectSubtree();
		assertEquals(3, paren.subtree().len());
		assertEquals("b , c", paren.children().toString());
		assertEquals(5, iter.fromSavepoint(savepoint).len());
		assertEquals(span(8, 9), iter.nextSpan());
		assertTrue(iter.expectChar(';'));
		assertTrue(iter.isEmpty());
		assertNull(iter.next());
		TtIter args = paren.iter();
		assertEquals("b", args.expectIdent().sym());
		assertTrue(args.expectComma());
		//a failed expect consumes the element, as in rust-analyzer
		assertNull(args.expectSubtree());
		assertTrue(args.isEmpty());
		TokenTreesView view = tt.iter().copy().nextAsView();
		assertEquals("a", view.toString());
	}

	@Test
	public void gluedPunct() {
		TopSubtreeBuilder builder = new TopSubtreeBuilder(Delimiter.invisibleSpanned(span(0, 0)));
		builder.push(punct('.', Spacing.JOINT, 0));
		builder.push(punct('.', Spacing.JOINT, 1));
		builder.push(punct('=', Spacing.ALONE, 2));
		builder.push(punct('-', Spacing.JOINT, 4));
		builder.push(punct('>', Spacing.ALONE, 5));
		builder.push(punct('+', Spacing.JOINT, 7));
		builder.push(punct('+', Spacing.ALONE, 8));
		builder.push(punct('#', Spacing.ALONE, 10));
		TtIter iter = builder.build().iter();
		assertEquals("..=", glued(iter));
		assertEquals("->", glued(iter));
		assertEquals("+", glued(iter));
		assertEquals("+", glued(iter));
		assertEquals("#", glued(iter));
		assertNull(iter.expectGluedPunct());
	}

	private static String glued(TtIter iter) {
		return iter.expectGluedPunct().stream().map(Punct::toString).collect(Collectors.joining());
	}

	@Test
	public void cursor() {
		TopSubtree tt = call();
		Cursor cursor = tt.tokenTrees().cursor();
		assertEquals("a", cursor.tokenTree().toString());
		cursor.bump();
		Subtree paren = (Subtree)cursor.tokenTree();
		cursor.bump();
		assertFalse(cursor.isRoot());
		assertEquals("b", cursor.tokenTree().toString());
		cursor.bump();
		assertEquals(',', cursor.punct().ch());
		cursor.bump();
		cursor.bump();
		assertNull(cursor.tokenTree());
		assertEquals(paren, cursor.end());
		assertTrue(cursor.isRoot());
		assertEquals(';', cursor.punct().ch());
		cursor.bumpOrEnd();
		assertTrue(cursor.eof());
		assertEquals(6, cursor.crossed().len());
		TtIter iter = tt.iter();
		iter.flatAdvanceTo(cursor);
		assertTrue(iter.isEmpty());
	}

	@Test
	public void splitAndSpans() {
		TopSubtree tt = call();
		List<TokenTreesView> parts = tt.tokenTrees().split(t -> t instanceof TtElement.LeafElement leaf && leaf.leaf() instanceof Punct punct && punct.ch() == ';');
		assertEquals(2, parts.size());
		assertEquals("a (b , c)", parts.get(0).toString());
		assertTrue(parts.get(1).isEmpty());
		assertEquals(span(0, 1), tt.tokenTrees().firstSpan());
		assertEquals(span(8, 9), tt.tokenTrees().lastSpan());
		TopSubtreeBuilder builder = new TopSubtreeBuilder(Delimiter.invisibleSpanned(span(0, 0)));
		builder.push(ident("f", 0));
		builder.open(DelimiterKind.PARENTHESIS, span(1, 2));
		builder.close(span(2, 3));
		assertEquals(span(2, 3), builder.build().tokenTrees().lastSpan());
	}

	@Test
	public void buildSkipTopSubtreeAndRestore() {
		TopSubtreeBuilder builder = new TopSubtreeBuilder(Delimiter.invisibleSpanned(span(0, 0)));
		builder.open(DelimiterKind.BRACE, span(0, 1));
		builder.push(ident("x", 1));
		TopSubtreeBuilder.RestorePoint restorePoint = builder.restorePoint();
		builder.push(ident("y", 3));
		builder.open(DelimiterKind.BRACKET, span(5, 6));
		assertEquals(List.of(DelimiterKind.BRACKET, DelimiterKind.BRACE), builder.expectedDelimiters());
		builder.restore(restorePoint);
		builder.close(span(2, 3));
		TopSubtree tt = builder.buildSkipTopSubtree();
		assertEquals(DelimiterKind.BRACE, tt.topSubtree().delimiter().kind());
		assertEquals("{x}", tt.toString());
	}

	@Test
	public void removeLastSubtreeIfInvisible() {
		TopSubtreeBuilder builder = new TopSubtreeBuilder(Delimiter.invisibleSpanned(span(0, 0)));
		builder.open(DelimiterKind.INVISIBLE, span(0, 0));
		builder.push(ident("x", 0));
		builder.close(span(1, 1));
		builder.removeLastSubtreeIfInvisible();
		TopSubtree tt = builder.build();
		assertEquals(1, tt.topSubtree().len());
		assertEquals("x", tt.toString());
	}

	@Test
	public void transformTt() {
		TopSubtree tt = call();
		TopSubtree replacement = TopSubtree.invisibleFromLeaves(span(0, 0), ident("x", 10), ident("y", 12));
		Tt.transformTt(tt, t -> {
			if(t instanceof Ident ident && ident.sym().equals("b")) {
				return Tt.TransformTtAction.replaceWith(replacement.tokenTrees());
			}
			if(t instanceof Ident ident && ident.sym().equals("c")) {
				return Tt.TransformTtAction.remove();
			}
			return Tt.TransformTtAction.KEEP;
		});
		assertEquals("a (x y ,) ;", tt.toString());
		assertEquals(6, tt.topSubtree().len());
		assertEquals(3, ((Subtree)tt.serialized().get(2)).len());
	}

	@Test
	public void literals() {
		Literal str = Tt.literalFromStr("\"ab\"", span(0, 4));
		assertEquals(LitKind.STR, str.kind());
		assertEquals("ab", str.text());
		assertEquals("\"ab\"", str.toString());
		Literal raw = Tt.literalFromStr("r#\"x\"#", span(0, 6));
		assertEquals(LitKind.strRaw(1), raw.kind());
		assertEquals("x", raw.text());
		assertEquals("r#\"x\"#", raw.toString());
		assertEquals("LITERAL StrRaw(1) x 0:Root[0000, 0]@0..6#ROOT2024", raw.debug());
		Literal integer = Tt.literalFromStr("1u8", span(0, 3));
		assertEquals(LitKind.INTEGER, integer.kind());
		assertEquals("1", integer.text());
		assertEquals("u8", integer.suffix());
		Literal negative = Tt.literalFromStr("-1.5", span(0, 4));
		assertEquals(LitKind.FLOAT, negative.kind());
		assertEquals("-1.5", negative.text());
		Literal byteChar = Tt.literalFromStr("b'a'", span(0, 4));
		assertEquals(LitKind.BYTE, byteChar.kind());
		assertEquals("a", byteChar.text());
		Literal cStr = Tt.literalFromStr("cr##\"q\"##", span(0, 9));
		assertEquals(LitKind.cStrRaw(2), cStr.kind());
		assertEquals("q", cStr.text());
		Literal illSuffixed = Tt.literalFromStr("\"a\"x", span(0, 4));
		assertEquals(LitKind.ERR, illSuffixed.kind());
		assertEquals("\"a\"x", illSuffixed.text());
		assertEquals("Err(())", illSuffixed.kind().toString());
		assertNull(Tt.literalFromStr("1 ", span(0, 2)));
		assertNull(Tt.literalFromStr("x", span(0, 1)));
		assertNull(Tt.literalFromStr("-x", span(0, 2)));
		assertEquals(LitKind.ERR, Tt.literalFromStrOrErr("x", span(0, 1)).kind());
	}

	@Test
	public void identifiers() {
		Ident raw = ident("r#type", 0);
		assertEquals(IdentKind.RAW, raw.kind());
		assertEquals("type", raw.sym());
		assertEquals("r#type", raw.toString());
		assertEquals("IDENT   r#type 0:Root[0000, 0]@0..6#ROOT2024", raw.debug());
		assertEquals(IdentKind.NORMAL, ident("x", 0).kind());
	}
}
