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
 * The code of csharp-diffs/conditional changes only in inactive #if branches, which the model and the tree have as code:
 * a variant of a method, a statement of a body, an else if in the middle of a chain, and an attribute before a method.
 */
public class CSharpDiffTest {
	private static final Path DIR = Path.of(System.getProperty("user.dir"), "src/test/resources/csharp-diffs");

	@Test
	public void declarationsAreMappedExceptTheirChanges() {
		ASTDiff diff = diff("declarations");
		Assertions.assertEquals(List.of(), unmapped(diff, true));
		//count += item.Length; -> count += item.Length + 1;
		Assertions.assertEquals(List.of("binary_expression:", "+:+", "integer_literal:1"), unmapped(diff, false));
	}

	@Test
	public void conditionalCodeIsMappedExceptItsChanges() {
		ASTDiff diff = diff("conditional");
		Assertions.assertEquals(List.of(), unmapped(diff, true));
		//var y = x * 2; -> var y = x * 2 + 1; in #if NET20, Log("kind", value); -> Log("kind", value, 1); in #if DEBUG,
		//return "long"; -> return "long" + 1; in the else if of #if HAVE_BIG_INTEGER
		Assertions.assertEquals(List.of("binary_expression:", "+:+", "integer_literal:1", ",:,", "argument:", "integer_literal:1",
				"binary_expression:", "+:+", "integer_literal:1"), unmapped(diff, false));
	}

	private static ASTDiff diff(String name) {
		ProjectASTDiff projectASTDiff = new GitHistoryRefactoringMinerImpl().diffAtDirectories(DIR.resolve(name + "/v1"), DIR.resolve(name + "/v2"));
		Assertions.assertEquals(1, projectASTDiff.getDiffSet().size());
		return projectASTDiff.getDiffSet().iterator().next();
	}

	private static List<String> unmapped(ASTDiff diff, boolean src) {
		List<String> unmapped = new ArrayList<>();
		for (Tree tree : (src ? diff.src : diff.dst).getRoot().preOrder()) {
			if (src ? !diff.getAllMappings().isSrcMapped(tree) : !diff.getAllMappings().isDstMapped(tree)) {
				unmapped.add(tree.getType() + ":" + tree.getLabel());
			}
		}
		return unmapped;
	}
}
