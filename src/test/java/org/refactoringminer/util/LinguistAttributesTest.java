package org.refactoringminer.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.revwalk.RevCommit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

/**
 * The files a repository marks as generated or vendored in its .gitattributes files are not analyzed (issue #1268),
 * on a local repository created in a temporary directory, without network access.
 */
@DisabledIfEnvironmentVariable(named = "CI", matches = "true")
class LinguistAttributesTest {
	@TempDir
	Path repositoryPath;

	private void write(String path, String content) throws Exception {
		Path file = repositoryPath.resolve(path);
		Files.createDirectories(file.getParent());
		Files.writeString(file, content);
	}

	private RevCommit commit(Git git, String message) throws Exception {
		git.add().addFilepattern(".").call();
		return git.commit().setMessage(message).setAuthor("author", "author@example.com").setCommitter("author", "author@example.com").setSign(false).call();
	}

	@Test
	void generatedAndVendoredFilesAreSkipped() throws Exception {
		try (Git git = Git.init().setDirectory(repositoryPath.toFile()).setInitialBranch("main").call()) {
			//the rules of material-ui's .gitattributes, and a nested .gitattributes overriding the root one
			write(".gitattributes", "* text=auto eol=lf\n"
					+ "packages/**/*.d.ts -linguist-vendored\n"
					+ "packages/mui-icons-material/lib/** linguist-generated\n"
					+ "packages/mui-icons-material/legacy/** linguist-vendored\n"
					+ "test/bundling/scripts/packages.js linguist-generated\n"
					+ "*.gen.ts linguist-generated=true\n");
			write("packages/app/.gitattributes", "*.gen.ts linguist-generated=false\n");
			String[] files = {"packages/mui-icons-material/lib/index.js", "packages/mui-icons-material/lib/esm/Add.js",
					"packages/mui-icons-material/legacy/Add.js", "packages/mui-icons-material/src/Add.js",
					"test/bundling/scripts/packages.js", "test/bundling/scripts/other.js",
					"src/api.gen.ts", "packages/app/api.gen.ts", "packages/app/index.d.ts"};
			for (String file : files) {
				write(file, "export const a = 1;\n");
			}
			RevCommit parent = commit(git, "c1");
			for (String file : files) {
				write(file, "export const a = 2;\n");
			}
			RevCommit current = commit(git, "c2");
			Set<String> before = new LinkedHashSet<>(), after = new LinkedHashSet<>();
			Map<String, String> renamedFilesHint = new HashMap<>();
			new GitServiceImpl().fileTreeDiff(git.getRepository(), parent, current, before, after, renamedFilesHint);
			Set<String> expected = Set.of("packages/mui-icons-material/src/Add.js", "test/bundling/scripts/other.js",
					"packages/app/api.gen.ts", "packages/app/index.d.ts");
			assertEquals(expected, before);
			assertEquals(expected, after);
		}
	}
}
