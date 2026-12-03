package gr.uom.java.xmi.diff;

import gr.uom.java.xmi.UMLClass;

import org.refactoringminer.api.RefactoringType;

public class MoveAndRenameClassRefactoring extends RenameClassRefactoring implements PackageLevelRefactoring {
	
	public MoveAndRenameClassRefactoring(UMLClass originalClass,  UMLClass renamedClass) {
		super(originalClass, renamedClass);
	}

	public RenamePattern getRenamePattern() {
		return getPackageRenamePattern();
	}

	public RefactoringType getRefactoringType() {
		return RefactoringType.MOVE_RENAME_CLASS;
	}

	public String getMovedClassName() {
		return getRenamedClassName();
	}

	public UMLClass getMovedClass() {
		return getRenamedClass();
	}

	@Override
	protected String renamedDescription() {
		return "moved and renamed type declaration";
	}
}
