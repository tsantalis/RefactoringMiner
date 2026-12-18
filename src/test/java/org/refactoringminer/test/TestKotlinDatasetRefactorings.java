package org.refactoringminer.test;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;
import org.refactoringminer.test.RefactoringPopulator.Refactorings;

public class TestKotlinDatasetRefactorings {
	private static final String REPOS = System.getProperty("user.dir") + "/src/test/resources/oracle/commits";

	@Test
	public void testAllRefactorings() throws Exception {
		GitHistoryRefactoringMinerImpl detector = new GitHistoryRefactoringMinerImpl();
		BigInteger types = 
					Refactorings.ExtractMethod.getValue()
					.or(Refactorings.InlineMethod.getValue())
					.or(Refactorings.RenameMethod.getValue())
					.or(Refactorings.RenameParameter.getValue())
					.or(Refactorings.ChangeParameterType.getValue())
					.or(Refactorings.ReorderParameter.getValue())
					.or(Refactorings.AddParameter.getValue())
					.or(Refactorings.RemoveParameter.getValue())
					.or(Refactorings.RemoveParameterAnnotation.getValue())
					.or(Refactorings.RemoveVariableAnnotation.getValue())
					.or(Refactorings.MoveAndRenameClass.getValue())
					.or(Refactorings.MoveAndRenameAttribute.getValue())
					.or(Refactorings.RenameClass.getValue())
					.or(Refactorings.ChangeVariableType.getValue())
					.or(Refactorings.RenameVariable.getValue())
					.or(Refactorings.ExtractVariable.getValue())
					.or(Refactorings.InlineVariable.getValue())
					.or(Refactorings.MoveAttribute.getValue())
					.or(Refactorings.PushDownAttribute.getValue())
					.or(Refactorings.PushDownMethod.getValue())
					.or(Refactorings.ExtractSubclass.getValue())
					.or(Refactorings.RenameAttribute.getValue())
					.or(Refactorings.MoveMethod.getValue())
					.or(Refactorings.MoveAndRenameMethod.getValue())
					.or(Refactorings.MoveClass.getValue())
					.or(Refactorings.ExtractClass.getValue())
					.or(Refactorings.ExtractInterface.getValue())
					.or(Refactorings.ExtractSuperclass.getValue())
					.or(Refactorings.ExtractAndMoveMethod.getValue())
					.or(Refactorings.AddClassAnnotation.getValue())
					.or(Refactorings.AddClassModifier.getValue())
					.or(Refactorings.RemoveClassAnnotation.getValue())
					.or(Refactorings.MoveCode.getValue())
					.or(Refactorings.AddMethodAnnotation.getValue())
					.or(Refactorings.RemoveMethodAnnotation.getValue())
					.or(Refactorings.AddAttributeAnnotation.getValue())
					.or(Refactorings.RemoveAttributeAnnotation.getValue())
					.or(Refactorings.SplitConditional.getValue())
					.or(Refactorings.MergeConditional.getValue())
					.or(Refactorings.PullUpAttribute.getValue())
					.or(Refactorings.PullUpMethod.getValue())
					.or(Refactorings.ReplaceVariableWithAttribute.getValue())
					.or(Refactorings.ReplaceAttributeWithVariable.getValue())
					.or(Refactorings.ReplaceLoopWithPipeline.getValue())
					.or(Refactorings.ReplacePipelineWithLoop.getValue())
					.or(Refactorings.LocalizeParameter.getValue())
					.or(Refactorings.ParameterizeAttribute.getValue())
					.or(Refactorings.ParameterizeVariable.getValue())
					.or(Refactorings.EncapsulateAttribute.getValue())
					.or(Refactorings.InvertCondition.getValue())
					.or(Refactorings.SplitParameter.getValue())
					.or(Refactorings.ChangeMethodAccessModifier.getValue())
					.or(Refactorings.ChangeAttributeAccessModifier.getValue())
					.or(Refactorings.ChangeAttributeType.getValue())
					.or(Refactorings.ChangeTypeDeclarationKind.getValue())
					.or(Refactorings.InlineAttribute.getValue())
					.or(Refactorings.ExtractAttribute.getValue())
					.or(Refactorings.ChangeReturnType.getValue())
					.or(Refactorings.RenamePackage.getValue())
					.or(Refactorings.MovePackage.getValue())
					.or(Refactorings.MoveAndInlineMethod.getValue())
					.or(Refactorings.AddParameterAnnotation.getValue())
					.or(Refactorings.AddParameterModifier.getValue())
					.or(Refactorings.MergeClass.getValue())
					.or(Refactorings.RemoveThrownExceptionType.getValue())
					.or(Refactorings.ChangeClassAccessModifier.getValue())
					.or(Refactorings.RemoveMethodModifier.getValue())
					.or(Refactorings.RemoveClassModifier.getValue())
					.or(Refactorings.RemoveVariableModifier.getValue())
					.or(Refactorings.MergeParameter.getValue())
					.or(Refactorings.MergeAttribute.getValue())
					.or(Refactorings.ExtractTypeAlias.getValue())
					.or(Refactorings.MoveTypeAlias.getValue())
					.or(Refactorings.RenameTypeAlias.getValue())
					.or(Refactorings.MoveAndRenameTypeAlias.getValue())
					.or(Refactorings.ChangeTypeAliasAccessModifier.getValue())
					.or(Refactorings.ReplaceMethodWithProperty.getValue())
					.or(Refactorings.ReplacePropertyWithMethod.getValue());
		TestBuilder test = new TestBuilder(detector, REPOS, types);
		RefactoringPopulator.prepareKotlinRefactorings(test, types);
		test.assertExpectationsWithGitHubAPI(2142, 3, 0);
	}
}
