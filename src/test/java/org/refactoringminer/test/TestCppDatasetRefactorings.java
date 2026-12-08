package org.refactoringminer.test;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;
import org.refactoringminer.test.RefactoringPopulator.Refactorings;

//the C/C++ commits of the srcMove thesis (N. Stafford, Kent State University) labeled for function-level moves
//not run in the GitHub CI, which sets CI=true
@DisabledIfEnvironmentVariable(named = "CI", matches = "true")
public class TestCppDatasetRefactorings {
	private static final String REPOS = System.getProperty("user.dir") + "/src/test/resources/oracle/commits";

	@Test
	public void testAllRefactorings() throws Exception {
		GitHistoryRefactoringMinerImpl detector = new GitHistoryRefactoringMinerImpl();
		BigInteger types =
					Refactorings.MoveMethod.getValue()
					.or(Refactorings.MoveAndRenameMethod.getValue())
					.or(Refactorings.PullUpMethod.getValue())
					.or(Refactorings.ExtractMethod.getValue())
					.or(Refactorings.ExtractAndMoveMethod.getValue())
					.or(Refactorings.InlineMethod.getValue())
					.or(Refactorings.MoveAndInlineMethod.getValue())
					.or(Refactorings.MoveCode.getValue());
		TestBuilder test = new TestBuilder(detector, REPOS, types);
		RefactoringPopulator.prepareCppRefactorings(test, types);
		test.assertExpectationsWithGitHubAPI(312, 41, 35);
	}
}
