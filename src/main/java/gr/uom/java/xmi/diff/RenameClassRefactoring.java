package gr.uom.java.xmi.diff;

import gr.uom.java.xmi.UMLClass;

import org.refactoringminer.api.RefactoringType;

public class RenameClassRefactoring extends RenameTypeDeclarationRefactoring<UMLClass> {

	public RenameClassRefactoring(UMLClass originalClass,  UMLClass renamedClass) {
		super(originalClass, renamedClass);
	}

	public RefactoringType getRefactoringType() {
		return RefactoringType.RENAME_CLASS;
	}

	public String getOriginalClassName() {
		return originalDeclaration.getName();
	}

	public String getRenamedClassName() {
		return renamedDeclaration.getName();
	}

	public UMLClass getOriginalClass() {
		return originalDeclaration;
	}

	public UMLClass getRenamedClass() {
		return renamedDeclaration;
	}
}
