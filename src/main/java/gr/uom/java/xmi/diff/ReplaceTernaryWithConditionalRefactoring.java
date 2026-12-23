package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;

/**
 * A statement with a ternary operator replaced by a single if statement, and the statements with the values of the ternary operator,
 * i.e., return rules.isEmpty() ? statement : new RunRules(statement); to if(rules.isEmpty()) { return statement; }
 */
public class ReplaceTernaryWithConditionalRefactoring extends SplitConditionalRefactoring {

	public ReplaceTernaryWithConditionalRefactoring(AbstractCodeFragment ternaryConditional,
			Set<AbstractCodeFragment> conditionalAndValues, VariableDeclarationContainer operationBefore,
			VariableDeclarationContainer operationAfter) {
		super(ternaryConditional, conditionalAndValues, operationBefore, operationAfter);
	}

	public static boolean isTernaryReplacedWithConditional(AbstractCodeFragment originalConditional, Set<AbstractCodeFragment> splitConditionals) {
		if(isConditional(originalConditional) || originalConditional.getTernaryOperatorExpressions().isEmpty()) {
			return false;
		}
		int conditionals = 0;
		for(AbstractCodeFragment splitConditional : splitConditionals) {
			if(splitConditional.getTernaryOperatorExpressions().size() > 0) {
				return false;
			}
			if(isConditional(splitConditional)) {
				conditionals++;
			}
		}
		return conditionals == 1;
	}

	private static boolean isConditional(AbstractCodeFragment fragment) {
		return fragment.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT);
	}

	public AbstractCodeFragment getNewConditional() {
		for(AbstractCodeFragment fragment : getSplitConditionals()) {
			if(isConditional(fragment)) {
				return fragment;
			}
		}
		return null;
	}

	@Override
	public String getTemplateParameterAfter() {
		String conditionalString = getNewConditional().getString();
		return conditionalString.contains("\n") ? conditionalString.substring(0, conditionalString.indexOf("\n")) : conditionalString;
	}

	@Override
	public List<CodeRange> leftSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(getOriginalConditional().codeRange()
				.setDescription("ternary conditional")
				.setCodeElement(getOriginalConditional().toString()));
		String elementType = getOperationBefore().getElementType();
		ranges.add(getOperationBefore().codeRange()
				.setDescription("original " + elementType + " declaration")
				.setCodeElement(getOperationBefore().toString()));
		return ranges;
	}

	@Override
	public List<CodeRange> rightSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		for(AbstractCodeFragment fragment : getSplitConditionals()) {
			ranges.add(fragment.codeRange()
					.setDescription(isConditional(fragment) ? "new conditional" : "statement with ternary value")
					.setCodeElement(fragment.toString()));
		}
		String elementType = getOperationAfter().getElementType();
		ranges.add(getOperationAfter().codeRange()
				.setDescription(elementType + " declaration with new conditional")
				.setCodeElement(getOperationAfter().toString()));
		return ranges;
	}

	@Override
	public RefactoringType getRefactoringType() {
		return RefactoringType.REPLACE_TERNARY_WITH_CONDITIONAL;
	}
}
