package gr.uom.java.xmi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.Test;

import com.github.gumtreediff.tree.Tree;

public class TypeScriptFileProcessorTest {

	@Test
	public void testMinifiedFileNamePattern() {
		// Matches -min.js and .min.js
		assertTrue(TypeScriptFileProcessor.isMinified("jquery-min.js", "var x = 1;"));
		assertTrue(TypeScriptFileProcessor.isMinified("bundle.min.js", "var x = 1;"));
		assertTrue(TypeScriptFileProcessor.isMinified("path/to/vendor-min.js", "console.log('test');"));
		assertTrue(TypeScriptFileProcessor.isMinified("path/to/vendor.min.js", "console.log('test');"));

		// Must not match without delimiter before 'min' (mirrors Linguist test: !sample_blob("foomin.css").vendored?)
		assertFalse(TypeScriptFileProcessor.isMinified("foomin.js", "var x = 1;"));
	}

	@Test
	public void testYarnPlugAndPlayFileIsMinified() {
		// The files Yarn Plug'n'Play generates on install (mirrors Linguist generated.rb generated_yarn_plugnplay?)
		assertTrue(TypeScriptFileProcessor.isMinified(".pnp.js", "var x = 1;"));
		assertTrue(TypeScriptFileProcessor.isMinified("path/to/.pnp.js", "var x = 1;"));
		assertTrue(TypeScriptFileProcessor.isMinified(".pnp.cjs", "var x = 1;"));
		assertTrue(TypeScriptFileProcessor.isMinified(".pnp.loader.mjs", "var x = 1;"));

		// Must not match a name merely containing pnp
		assertFalse(TypeScriptFileProcessor.isMinified("pnp.js", "var x = 1;"));
		assertFalse(TypeScriptFileProcessor.isMinified("src/my.pnp.js", "var x = 1;"));
	}

	@Test
	public void testLongLineJavaScriptFileIsMinified() {
		// Long-line JavaScript file (average line length > 110 characters)
		String longLine = "var a = 1; " + "x".repeat(300) + "\n";
		assertTrue(TypeScriptFileProcessor.isMinified("bundle.js", longLine));

		// Multi-line JavaScript file where average line length exceeds 110 characters
		String multiLineLong = "const a = 1;\n" + "x".repeat(500) + "\n";
		assertTrue(TypeScriptFileProcessor.isMinified("Makefile.js", multiLineLong));
	}

	@Test
	public void testNormalFileIsNotMinified() {
		// Normal JavaScript file with standard line lengths <= 110 characters
		String normalJs = String.join("\n",
				"function add(a, b) {",
				"    return a + b;",
				"}",
				"export default add;"
		);
		assertFalse(TypeScriptFileProcessor.isMinified("app.js", normalJs));

		// Edge cases: null or empty
		assertFalse(TypeScriptFileProcessor.isMinified("app.js", ""));
		assertFalse(TypeScriptFileProcessor.isMinified("app.js", null));
		assertFalse(TypeScriptFileProcessor.isMinified(null, normalJs));
	}

	@Test
	public void testTypeScriptAndTsxWithLongLinesAreNotMinified() {
		// Long line content (e.g. SVG path data d="..." or long string literals)
		String longLineContent = "export const Icon = () => (\n"
				+ "    <svg viewBox=\"0 0 100 100\">\n"
				+ "        <path d=\"" + "M0,0 L10,10 ".repeat(30) + "\" />\n"
				+ "    </svg>\n"
				+ ");\n";

		// Average line length rule must be restricted to .js files and not drop .ts, .tsx, or .jsx
		assertFalse(TypeScriptFileProcessor.isMinified("Icon.tsx", longLineContent));
		assertFalse(TypeScriptFileProcessor.isMinified("iconData.ts", longLineContent));
		assertFalse(TypeScriptFileProcessor.isMinified("Icon.jsx", longLineContent));
	}

	@Test
	public void testVendoredDirectories() {
		// Linguist vendor.yml directories (issue #1268)
		assertTrue(TypeScriptFileProcessor.isGeneratedOrVendored("vendor/yarn-1.15.2.js", "var x = 1;"));
		assertTrue(TypeScriptFileProcessor.isGeneratedOrVendored("app/vendors/lib.js", "var x = 1;"));
		assertTrue(TypeScriptFileProcessor.isGeneratedOrVendored("node_modules/a/index.js", "var x = 1;"));
		assertTrue(TypeScriptFileProcessor.isGeneratedOrVendored("static/bower_components/a.js", "var x = 1;"));
		assertFalse(TypeScriptFileProcessor.isGeneratedOrVendored("src/vendor.js", "var x = 1;"));
		assertFalse(TypeScriptFileProcessor.isGeneratedOrVendored("src/myvendor/a.js", "var x = 1;"));
		// library names of vendor.yml are not used, since a library's own repository holds its source
		assertFalse(TypeScriptFileProcessor.isGeneratedOrVendored("src/Chart.js", "var x = 1;"));
	}

	@Test
	public void testSourceMap() {
		// Linguist generated.rb has_source_map? (issue #1268), i.e., the rollup bundle static/bundle.js of vega-lite
		assertTrue(TypeScriptFileProcessor.isGeneratedOrVendored("static/bundle.js", "var x = 1;\n//# sourceMappingURL=bundle.js.map\n"));
		assertTrue(TypeScriptFileProcessor.isGeneratedOrVendored("lib/a.mjs", "var x = 1;\r\n//@ sourceMappingURL=a.mjs.map"));
		assertTrue(TypeScriptFileProcessor.isGeneratedOrVendored("lib/a.js", "var x = 1;\n/*# sourceMappingURL=a.js.map */"));
		assertTrue(TypeScriptFileProcessor.isGeneratedOrVendored("lib/a.js", "eval('x');\n//# sourceURL=webpack:///a.js\n"));
		// only in the last two lines, and not in TypeScript sources
		assertFalse(TypeScriptFileProcessor.isGeneratedOrVendored("lib/a.js", "//# sourceMappingURL=a.js.map\nvar x = 1;\nvar y = 2;\n"));
		assertFalse(TypeScriptFileProcessor.isGeneratedOrVendored("src/a.ts", "var x = 1;\n//# sourceMappingURL=a.js.map\n"));
		assertFalse(TypeScriptFileProcessor.isGeneratedOrVendored("lib/a.js", "var x = 1;\n"));
	}

	//the parser skips the byte order mark without counting it, so every position was one character before its code
	@Test
	public void testByteOrderMarkKeepsThePositions() {
		String code = "import { x } from './x';\nclass Tool {\n  use() { x(); }\n}\n";
		for(String path : List.of("src/Tool.ts", "src/Tool.js")) {
			String content = "\uFEFF" + code;
			UMLModel model = new UMLModelASTReader(Map.of(path, content), Set.of(), true).getUmlModel();
			UMLClass tool = model.getClassList().stream().filter(c -> c.getName().endsWith("Tool") && !c.isModule()).findFirst().orElseThrow();
			assertEquals(content.indexOf("class Tool"), tool.getLocationInfo().getStartOffset());
			assertEquals(leaves(new UMLModelASTReader(Map.of(path, code), Set.of(), true).getUmlModel(), path, code), leaves(model, path, content));
		}
	}

	private static List<String> leaves(UMLModel model, String path, String content) {
		return StreamSupport.stream(model.getTreeContextMap().get(path).getRoot().preOrder().spliterator(), false)
				.filter(Tree::isLeaf).map(leaf -> leaf.getType() + " " + content.substring(leaf.getPos(), leaf.getEndPos())).toList();
	}
}
