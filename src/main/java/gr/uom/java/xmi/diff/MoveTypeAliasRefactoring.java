package gr.uom.java.xmi.diff;

import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.UMLTypeAlias;

//a type alias moved to another file, i.e., export type NotFoundCode = ... moved from contract.ts to http.ts
public class MoveTypeAliasRefactoring extends MoveTypeDeclarationRefactoring<UMLTypeAlias> {

	public MoveTypeAliasRefactoring(UMLTypeAlias originalTypeAlias, UMLTypeAlias movedTypeAlias) {
		super(originalTypeAlias, movedTypeAlias);
	}

	public RefactoringType getRefactoringType() {
		return RefactoringType.MOVE_TYPE_ALIAS;
	}

	public UMLTypeAlias getOriginalTypeAlias() {
		return originalDeclaration;
	}

	public UMLTypeAlias getMovedTypeAlias() {
		return movedDeclaration;
	}
}
