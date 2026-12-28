package org.refactoringminer.astDiff.tests;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.refactoringminer.astDiff.utils.RustTreeGenerator;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;

/**
 * The Rust trees have the node types and the structure of tree-sitter-rust after the gumtree rules (rules.yml).
 * Each .txt file in rust-trees is the tree of the .rs file of the same name, a line per node (depth, type, start, end and the label of a leaf),
 * whose types and ranges are those of the tree of tree-sitter-rust 0.24 after the gumtree rules,
 * except for the deviations listed in RustTreeGenerator, i.e., the nodes of the macro call arguments.
 */
public class RustTreeGeneratorTest {
	private static final Path DIR = Path.of("src/test/resources/rust-trees");

	static Stream<String> files() throws IOException {
		return Files.list(DIR).map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".rs")).sorted();
	}

	@ParameterizedTest
	@MethodSource("files")
	public void treeHasTheTreeSitterShape(String file) throws IOException {
		String content = Files.readString(DIR.resolve(file), StandardCharsets.UTF_8);
		String expected = Files.readString(DIR.resolve(file.replace(".rs", ".txt")), StandardCharsets.UTF_8);
		Assertions.assertEquals(expected, dump(RustTreeGenerator.generate(content)));
	}

	@Test
	public void leavesAreLabelledWithTheirText() {
		String content = "fn f() { let s = \"é😀\"; }";
		Tree root = RustTreeGenerator.generate(content).getRoot();
		Assertions.assertEquals("source_file", root.getType().name);
		StringBuilder leaves = new StringBuilder();
		for(Tree tree : root.preOrder()) {
			if(tree.isLeaf()) {
				leaves.append(tree.getType().name).append('=').append(tree.getLabel()).append('@').append(tree.getPos()).append(' ');
			}
		}
		Assertions.assertEquals("identifier=f@3 parameters=@4 let=let@9 identifier=s@13 ===@15 string_literal=\"é😀\"@17 ", leaves.toString());
	}

	@Test
	public void emptyFileHasAnEmptyRoot() {
		Assertions.assertEquals("empty_root", RustTreeGenerator.generate("").getRoot().getType().name);
	}

	public static String dump(TreeContext context) {
		StringBuilder sb = new StringBuilder();
		dump(context.getRoot(), 0, sb);
		return sb.toString();
	}

	private static void dump(Tree tree, int depth, StringBuilder sb) {
		sb.append(depth).append(' ').append(tree.getType().name).append(' ').append(tree.getPos()).append(' ').append(tree.getEndPos());
		if(tree.isLeaf()) {
			sb.append(' ').append(tree.getLabel().replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r"));
		}
		sb.append('\n');
		for(Tree child : tree.getChildren()) {
			dump(child, depth + 1, sb);
		}
	}
}
