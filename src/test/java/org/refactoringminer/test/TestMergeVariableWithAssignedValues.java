package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringHandler;
import org.refactoringminer.api.RefactoringType;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

//variables replaced with the values assigned to them are not merged to the variable, through which the values are read
public class TestMergeVariableWithAssignedValues {

	//owner and repo are still declared in the original function, and their values are passed in the extracted one (NikolAI 5418880f)
	@Test
	public void testVariablesAssignedTogether() {
		assertMerged("report.py", """
				def report(event, number, label):
				    owner, repo = event.repository.owner.login, event.repository.name
				    raw = download(owner, repo, number)
				    if raw is None:
				        logger.warning("Run %d has no report", label)
				        return
				    post(owner, repo, raw)
				""", """
				def report(event, number, label):
				    owner, repo = event.repository.owner.login, event.repository.name
				    raw = read(event, number, label)
				    post(owner, repo, raw)
				
				def read(event, number, label):
				    raw = download(event.repository.owner.login, event.repository.name, number)
				    if raw is None:
				        logger.warning("Run %d has no report", label)
				        return None
				    return raw
				""");
	}

	@Test
	public void testVariablesAssignedSeparately() {
		assertMerged("report.py", """
				def report(event, number, label):
				    owner = event.repository.owner.login
				    repo = event.repository.name
				    raw = download(owner, repo, number)
				    if raw is None:
				        logger.warning("Run %d has no report", label)
				        return
				    post(owner, repo, raw)
				""", """
				def report(event, number, label):
				    owner = event.repository.owner.login
				    repo = event.repository.name
				    raw = read(event, number, label)
				    post(owner, repo, raw)
				
				def read(event, number, label):
				    raw = download(event.repository.owner.login, event.repository.name, number)
				    if raw is None:
				        logger.warning("Run %d has no report", label)
				        return None
				    return raw
				""");
	}

	//the parameters are really merged to the new parameter
	@Test
	public void testMergedParameters() {
		assertMerged("Report.java", """
				class Report {
					void report(String owner, String name, int number) {
						String raw = download(owner, name, number);
						post(owner, name, raw);
					}
				}
				""", """
				class Report {
					void report(Repository repository, int number) {
						String raw = download(repository.owner, repository.name, number);
						post(repository.owner, repository.name, raw);
					}
				}
				""", "repository");
	}

	private static void assertMerged(String file, String before, String after, String... mergedVariables) {
		List<String> merges = new ArrayList<>();
		new GitHistoryRefactoringMinerImpl().detectAtFileContents(Map.of(file, before), Map.of(file, after), new RefactoringHandler() {
			@Override
			public void handle(String commitId, List<Refactoring> refactorings) {
				for(Refactoring refactoring : refactorings) {
					if(refactoring.getRefactoringType().equals(RefactoringType.MERGE_VARIABLE) || refactoring.getRefactoringType().equals(RefactoringType.MERGE_PARAMETER)) {
						merges.add(refactoring.toString());
					}
				}
			}
		});
		assertEquals(mergedVariables.length, merges.size(), merges.toString());
		for(int i=0; i<mergedVariables.length; i++) {
			assertEquals(true, merges.get(i).contains("to " + mergedVariables[i]), merges.toString());
		}
	}
}
