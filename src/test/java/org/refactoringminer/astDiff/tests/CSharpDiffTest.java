package org.refactoringminer.astDiff.tests;

import com.github.gumtreediff.tree.Tree;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.models.ProjectASTDiff;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The AST diff of C# files, whose trees have the raw tree-sitter shape (see CSharpTreeGenerator).
 * The declarations of csharp-diffs/declarations change only in a field type argument, a parameter type and an added + 1, so every other node is mapped:
 * the keywords and punctuation (CSharpTokenMatcher), the method names before the parameter lists, the attributes and modifiers, the directives and the /// documentation.
 */
public class CSharpDiffTest {
	private static final Path DIR = Path.of(System.getProperty("user.dir"), "src/test/resources/csharp-diffs");

	@Test
	public void declarationsAreMappedExceptTheirChanges() {
		ProjectASTDiff projectASTDiff = new GitHistoryRefactoringMinerImpl().diffAtDirectories(DIR.resolve("declarations/v1"), DIR.resolve("declarations/v2"));
		Assertions.assertEquals(1, projectASTDiff.getDiffSet().size());
		ASTDiff diff = projectASTDiff.getDiffSet().iterator().next();
		List<String> unmapped1 = new ArrayList<>();
		for (Tree tree : diff.src.getRoot().preOrder()) {
			if (!diff.getAllMappings().isSrcMapped(tree)) {
				unmapped1.add(tree.getType() + ":" + tree.getLabel());
			}
		}
		List<String> unmapped2 = new ArrayList<>();
		for (Tree tree : diff.dst.getRoot().preOrder()) {
			if (!diff.getAllMappings().isDstMapped(tree)) {
				unmapped2.add(tree.getType() + ":" + tree.getLabel());
			}
		}
		Assertions.assertEquals(List.of(), unmapped1);
		//count += item.Length; -> count += item.Length + 1;
		Assertions.assertEquals(List.of("binary_expression:", "+:+", "integer_literal:1"), unmapped2);
	}
}
