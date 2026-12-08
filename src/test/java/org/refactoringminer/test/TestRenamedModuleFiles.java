package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringHandler;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

//a renamed file of a language with a module class named after the file is a Rename Class, even when its contents are identical or only its comments change (issue #1250)
public class TestRenamedModuleFiles {
	private static final String REPOS = System.getProperty("user.dir") + "/src/test/resources/oracle/commits";

	//https://github.com/torvalds/linux/commit/8b759b84c8b3c27ccc8dd787294636297b3ebb40 kernel/power/{disk.c => hibernate.c} with header comment changes
	@Test
	public void testRenamedCFileWithCommentChanges() {
		List<String> refactorings = new ArrayList<>();
		new GitHistoryRefactoringMinerImpl().detectAtCommitWithGitHubAPI("https://github.com/torvalds/linux.git", "8b759b84c8b3c27ccc8dd787294636297b3ebb40", new File(REPOS), new RefactoringHandler() {
			@Override
			public void handle(String commitId, List<Refactoring> refactoringsAtRevision) {
				for(Refactoring refactoring : refactoringsAtRevision) {
					refactorings.add(refactoring.toString());
				}
			}
		});
		assertEquals(List.of("Rename Class\tdisk renamed to hibernate"), refactorings);
	}

	//the identical renamed module is diffed on its own
	@Test
	public void testRenamedPythonModuleWithIdenticalContents() throws Exception {
		String source = """
				def resume():
				    return 1
				""";
		assertEquals(List.of("Move Class\tdisk.__module__ moved to hibernate.__module__"), renamedModuleRefactorings("pkg/disk.py", "pkg/hibernate.py", source));
	}

	//a Java class is not named after its file, so the identical renamed file is skipped
	@Test
	public void testRenamedJavaFileWithIdenticalContents() throws Exception {
		String source = """
				package pkg;
				class Helper {
				  int resume() { return 1; }
				}
				""";
		assertEquals(List.of(), renamedModuleRefactorings("pkg/Disk.java", "pkg/Hibernate.java", source));
	}

	private static List<String> renamedModuleRefactorings(String fileBefore, String fileCurrent, String source) throws Exception {
		Map<String, String> before = new LinkedHashMap<>(Map.of(fileBefore, source));
		Map<String, String> current = new LinkedHashMap<>(Map.of(fileCurrent, source));
		Set<String> directories = Set.of("pkg");
		List<Refactoring> renamedModuleRefactorings = new ArrayList<>();
		GitHistoryRefactoringMinerImpl.processIdenticalFiles(before, current, Map.of(fileBefore, fileCurrent), false, directories, directories, renamedModuleRefactorings);
		assertTrue(before.isEmpty());
		assertTrue(current.isEmpty());
		List<String> refactorings = new ArrayList<>();
		for(Refactoring refactoring : renamedModuleRefactorings) {
			refactorings.add(refactoring.toString());
		}
		return refactorings;
	}
}
