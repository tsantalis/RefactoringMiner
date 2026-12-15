package org.refactoringminer.astDiff.tests;

import static org.junit.jupiter.api.Assertions.fail;
import static org.refactoringminer.astDiff.utils.ExportUtils.getFileNameFromDiff;
import static org.refactoringminer.astDiff.utils.ExportUtils.getFinalFilePath;
import static org.refactoringminer.astDiff.utils.ExportUtils.getFinalFolderPath;
import static org.refactoringminer.astDiff.utils.ExportUtils.isExpectedFileOfSource;
import static org.refactoringminer.astDiff.utils.UtilMethods.getCommitsMappingsPath;
import static org.refactoringminer.astDiff.utils.UtilMethods.getProjectDiffLocally;

import com.github.gumtreediff.tree.Tree;
import net.joshka.junit.json.params.JsonFileSource;
import org.apache.commons.io.FileUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.models.ProjectASTDiff;
import org.refactoringminer.astDiff.utils.CaseInfo;
import org.refactoringminer.astDiff.utils.MappingAssertions;
import org.refactoringminer.astDiff.utils.MappingExportModel;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The AST diff of C# files, whose trees have the raw tree-sitter shape (see CSharpTreeGenerator).
 * The declarations of csharp-diffs/declarations change only in a field type argument, a parameter type and an added + 1, so every other node is mapped:
 * the keywords and punctuation, the method names before the parameter lists, the attributes and modifiers, the directives (through the preprocessor statements of the model) and the /// documentation.
 * The code of csharp-diffs/conditional changes only in inactive #if branches, which the model and the tree have as code:
 * a variant of a method, a statement of a body, an else if in the middle of a chain, and an attribute before a method.
 * The commits of astDiff/commits/csharp.json are diffed whole, and only their listed files are checked against their expected mappings, as in CppDiffTest.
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

	@ParameterizedTest(name= "{index}: {0}")
	@JsonFileSource(resources = "/astDiff/commits/csharp.json")
	public void testSubTreeMappings(@ConvertWith(CaseInfo.CaseInfoConverter.class) CaseInfo info) throws Exception {
		String dir = getCommitsMappingsPath();
		MappingAssertions.Failures failures = new MappingAssertions.Failures();
		List<String> expectedFilesList = new ArrayList<>(List.of(Objects.requireNonNull(new File(getFinalFolderPath(dir, info.getRepo(), info.getCommit())).list())));
		boolean partial = info.getSrc_files() != null && !info.getSrc_files().isEmpty();
		//a case listing its files checks only their expected files, and diffs only their pairs, not the whole commit
		if (partial)
			expectedFilesList.removeIf(file -> info.getSrc_files().stream().noneMatch(s -> isExpectedFileOfSource(file, s)));
		Set<ASTDiff> astDiffs = partial ? getProjectDiffLocally(info) : getProjectDiffLocally(info.makeURL());
		boolean hit = false;
		for (ASTDiff astDiff : astDiffs) {
			if (partial && !info.getSrc_files().contains(astDiff.getSrcPath()))
				continue;
			hit = true;
			String finalFilePath = getFinalFilePath(astDiff, astDiffs, dir, info.getRepo(), info.getCommit());
			String calculated = MappingExportModel.exportString(astDiff.getAllMappings()).replaceAll("\\r\\n", "\n").replaceAll("\\r", "\n");
			String msg = String.format("Failed for %s/commit/%s , srcFileName: %s", info.getRepo().replace(".git", ""), info.getCommit(), astDiff.getSrcPath());
			String expected = null;
			try {
				expected = FileUtils.readFileToString(new File(finalFilePath), "utf-8");
			} catch (IOException e) {
				fail("File not found: " + finalFilePath + " for " + info.getRepo() + "/commit/" + info.getCommit() + " , srcFileName: " + astDiff.getSrcPath());
			}
			failures.check(expected, calculated, msg);
			expectedFilesList.remove(getFileNameFromDiff(astDiff, astDiffs));
		}
		failures.assertNone();
		for (String expectedButNotGeneratedFile : expectedFilesList)
			fail(expectedButNotGeneratedFile + " not generated");
		if (!hit)
			fail("No diff checked for " + info.getRepo() + "/commit/" + info.getCommit());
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
