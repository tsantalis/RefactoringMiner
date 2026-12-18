package org.refactoringminer.test;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;
import org.refactoringminer.test.RefactoringPopulator.Refactorings;

//the C# commits of the VRRefMiner benchmark (Unity VR projects), validated at the refactoring instance level
//not run in the GitHub CI, which sets CI=true
@DisabledIfEnvironmentVariable(named = "CI", matches = "true")
public class TestCSharpDatasetRefactorings {
	private static final String REPOS = System.getProperty("user.dir") + "/src/test/resources/oracle/commits";

	@Test
	public void testAllRefactorings() throws Exception {
		GitHistoryRefactoringMinerImpl detector = new GitHistoryRefactoringMinerImpl();
		BigInteger types =
					Refactorings.AddAttributeAnnotation.getValue()
					.or(Refactorings.AddAttributeModifier.getValue())
					.or(Refactorings.AddClassAnnotation.getValue())
					.or(Refactorings.AddClassModifier.getValue())
					.or(Refactorings.AddMethodAnnotation.getValue())
					.or(Refactorings.AddMethodModifier.getValue())
					.or(Refactorings.AddParameter.getValue())
					.or(Refactorings.ChangeAttributeAccessModifier.getValue())
					.or(Refactorings.ChangeAttributeType.getValue())
					.or(Refactorings.ChangeClassAccessModifier.getValue())
					.or(Refactorings.ChangeMethodAccessModifier.getValue())
					.or(Refactorings.ChangeParameterType.getValue())
					.or(Refactorings.ChangeReturnType.getValue())
					.or(Refactorings.ChangeTypeDeclarationKind.getValue())
					.or(Refactorings.ChangeVariableType.getValue())
					.or(Refactorings.EncapsulateAttribute.getValue())
					.or(Refactorings.ExtractAndMoveMethod.getValue())
					.or(Refactorings.ExtractAttribute.getValue())
					.or(Refactorings.ExtractClass.getValue())
					.or(Refactorings.ExtractInterface.getValue())
					.or(Refactorings.ExtractMethod.getValue())
					.or(Refactorings.ExtractPartialClass.getValue())
					.or(Refactorings.ExtractSubclass.getValue())
					.or(Refactorings.ExtractSuperclass.getValue())
					.or(Refactorings.ExtractVariable.getValue())
					.or(Refactorings.InlineAttribute.getValue())
					.or(Refactorings.InlineMethod.getValue())
					.or(Refactorings.InlinePartialClass.getValue())
					.or(Refactorings.InlineVariable.getValue())
					.or(Refactorings.InvertCondition.getValue())
					.or(Refactorings.LocalizeParameter.getValue())
					.or(Refactorings.MergeAttribute.getValue())
					.or(Refactorings.MergeClass.getValue())
					.or(Refactorings.MergeConditional.getValue())
					.or(Refactorings.MergeParameter.getValue())
					.or(Refactorings.MergeVariable.getValue())
					.or(Refactorings.ModifyAttributeAnnotation.getValue())
					.or(Refactorings.ModifyClassAnnotation.getValue())
					.or(Refactorings.ModifyMethodAnnotation.getValue())
					.or(Refactorings.MoveAndInlineMethod.getValue())
					.or(Refactorings.MoveAndRenameAttribute.getValue())
					.or(Refactorings.MoveAndRenameClass.getValue())
					.or(Refactorings.MoveAndRenameMethod.getValue())
					.or(Refactorings.MoveAttribute.getValue())
					.or(Refactorings.MoveClass.getValue())
					.or(Refactorings.MoveCode.getValue())
					.or(Refactorings.MoveMethod.getValue())
					.or(Refactorings.MoveSourceFolder.getValue())
					.or(Refactorings.ParameterizeAttribute.getValue())
					.or(Refactorings.ParameterizeVariable.getValue())
					.or(Refactorings.PullUpAttribute.getValue())
					.or(Refactorings.PullUpMethod.getValue())
					.or(Refactorings.PushDownAttribute.getValue())
					.or(Refactorings.PushDownMethod.getValue())
					.or(Refactorings.RemoveAttributeAnnotation.getValue())
					.or(Refactorings.RemoveAttributeModifier.getValue())
					.or(Refactorings.RemoveClassAnnotation.getValue())
					.or(Refactorings.RemoveClassModifier.getValue())
					.or(Refactorings.RemoveMethodAnnotation.getValue())
					.or(Refactorings.RemoveMethodModifier.getValue())
					.or(Refactorings.RemoveParameter.getValue())
					.or(Refactorings.RenameAttribute.getValue())
					.or(Refactorings.RenameClass.getValue())
					.or(Refactorings.RenameMethod.getValue())
					.or(Refactorings.RenameParameter.getValue())
					.or(Refactorings.RenameVariable.getValue())
					.or(Refactorings.ReorderParameter.getValue())
					.or(Refactorings.ReplaceAttribute.getValue())
					.or(Refactorings.ReplaceAttributeWithVariable.getValue())
					.or(Refactorings.ReplaceConditionalWithTernary.getValue())
					.or(Refactorings.ReplaceLoopWithPipeline.getValue())
					.or(Refactorings.ReplaceMethodWithProperty.getValue())
					.or(Refactorings.ReplacePropertyWithMethod.getValue())
					.or(Refactorings.ReplaceVariableWithAttribute.getValue())
					.or(Refactorings.SplitClass.getValue())
					.or(Refactorings.SplitConditional.getValue());
		TestBuilder test = new TestBuilder(detector, REPOS, types);
		RefactoringPopulator.prepareCSharpRefactorings(test, types);
		test.assertExpectationsWithGitHubAPI(2570, 182, 202);
	}
}
