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
import org.refactoringminer.astDiff.utils.CSharpTreeGenerator;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;

/**
 * The C# trees have the node types and the structure of tree-sitter-c-sharp 0.24.
 * Each .txt file in csharp-trees is the tree of the .cs file of the same name, a line per node (depth, type, start, end and the label of a leaf),
 * which is the tree of tree-sitter-c-sharp, except for three deliberate deviations for the model, whose elements must have nodes:
 * a switch_section holds only its label, with the statements after it in the switch_body, as in the C++ trees,
 * a params parameter is a parameter node, and a checked_statement or unsafe_statement holds the braces and statements of its block,
 * as the model makes checked { ... }, unchecked { ... } and unsafe { ... } blocks of their own kind; and except where tree-sitter misparses or loses text:
 * in statements-and-patterns.cs, tree-sitter reads {@code not null and > 3} as {@code not (null and > 3)},
 * and the format text of an interpolation ({@code N2} in {@code {x:N2}}), which has no node in tree-sitter, is a string_content leaf.
 * conditional-compilation-unplaced.cs has #if groups that split a base list, a statement and an if statement, where tree-sitter gives ERROR nodes:
 * as in the C++ trees, the directives of a group that does not hold whole nodes are preproc_call nodes,
 * and the inactive branches that are not code on their own are preproc_arg leaves.
 * A group at the edge of a statement or declaration, the else clause of an if statement or the attribute lists of a declaration
 * (conditional-compilation-in-code.cs and conditional-compilation.cs), is not a preproc_if node either, also as in the C++ trees:
 * the code of its branches is in the statement or declaration, and its directives are preproc_call nodes,
 * so that the statement or declaration has the range of its code in the model, which parses the code of every branch;
 * an else after the else if of such a group is the else of that if statement, as when the branch is active.
 */
public class CSharpTreeGeneratorTest {
	private static final Path DIR = Path.of("src/test/resources/csharp-trees");

	static Stream<String> files() throws IOException {
		return Files.list(DIR).map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".cs")).sorted();
	}

	@ParameterizedTest
	@MethodSource("files")
	public void treeHasTheTreeSitterShape(String file) throws IOException {
		String content = Files.readString(DIR.resolve(file), StandardCharsets.UTF_8);
		String expected = Files.readString(DIR.resolve(file.replace(".cs", ".txt")), StandardCharsets.UTF_8);
		Assertions.assertEquals(expected, CSharpTreeGenerator.dump(content));
	}

	@Test
	public void leavesAreLabelledWithTheirText() {
		String content = "class C { string s = \"é😀\"; }";
		TreeContext context = CSharpTreeGenerator.generate(content);
		Tree root = context.getRoot();
		Assertions.assertEquals("compilation_unit", root.getType().name);
		StringBuilder leaves = new StringBuilder();
		for(Tree tree : root.preOrder()) {
			if(tree.isLeaf()) {
				leaves.append(tree.getType().name).append('=').append(tree.getLabel()).append('@').append(tree.getPos()).append(' ');
			}
		}
		Assertions.assertEquals("class=class@0 identifier=C@6 {={@8 predefined_type=string@10 identifier=s@17 ===@19 \"=\"@21 string_literal_content=é😀@22 \"=\"@25 ;=;@26 }=}@28 ",
				leaves.toString());
	}
}
