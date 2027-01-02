package org.refactoringminer.test;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;
import org.refactoringminer.test.RefactoringPopulator.Refactorings;

//the Java, Python and C# commits of the sem-jiff benchmark (https://github.com/plannotator/sem-jiff) labeled for extracted and inlined methods
//its Rust commits are tested for all refactoring types in TestRustDatasetRefactorings
//not run in the GitHub CI, which sets CI=true
@DisabledIfEnvironmentVariable(named = "CI", matches = "true")
public class TestSemJiffDatasetRefactorings {
	private static final String REPOS = System.getProperty("user.dir") + "/src/test/resources/oracle/commits";

	@Test
	public void testAllRefactorings() throws Exception {
		GitHistoryRefactoringMinerImpl detector = new GitHistoryRefactoringMinerImpl();
		BigInteger types =
					Refactorings.ExtractMethod.getValue()
					.or(Refactorings.ExtractAndMoveMethod.getValue())
					.or(Refactorings.InlineMethod.getValue())
					.or(Refactorings.MoveAndInlineMethod.getValue());
		TestBuilder test = new TestBuilder(detector, REPOS, types);
		RefactoringPopulator.prepareSemJiffRefactorings(test, types);
		test.assertExpectationsWithGitHubAPI(531, 49, 43);
	}
}
