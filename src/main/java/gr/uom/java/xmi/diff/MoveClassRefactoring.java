package gr.uom.java.xmi.diff;

import gr.uom.java.xmi.UMLClass;

import org.refactoringminer.api.RefactoringType;

public class MoveClassRefactoring extends MoveTypeDeclarationRefactoring<UMLClass> implements PackageLevelRefactoring {

	public MoveClassRefactoring(UMLClass originalClass,  UMLClass movedClass) {
		super(originalClass, movedClass);
	}

	public RefactoringType getRefactoringType() {
		return RefactoringType.MOVE_CLASS;
	}

	public String getOriginalClassName() {
		return originalDeclaration.getName();
	}

	public String getMovedClassName() {
		return movedDeclaration.getName();
	}

	public UMLClass getOriginalClass() {
		return originalDeclaration;
	}

	public UMLClass getMovedClass() {
		return movedDeclaration;
	}
}
