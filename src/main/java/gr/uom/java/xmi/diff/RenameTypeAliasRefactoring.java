package gr.uom.java.xmi.diff;

import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.UMLTypeAlias;

//a renamed type alias, i.e., type IsColumnstoreState = boolean -> type HasColumnstoreProjectionState = boolean
public class RenameTypeAliasRefactoring extends RenameTypeDeclarationRefactoring<UMLTypeAlias> {

	public RenameTypeAliasRefactoring(UMLTypeAlias originalTypeAlias, UMLTypeAlias renamedTypeAlias) {
		super(originalTypeAlias, renamedTypeAlias);
	}

	public RefactoringType getRefactoringType() {
		return RefactoringType.RENAME_TYPE_ALIAS;
	}

	public UMLTypeAlias getOriginalTypeAlias() {
		return originalDeclaration;
	}

	public UMLTypeAlias getRenamedTypeAlias() {
		return renamedDeclaration;
	}
}
