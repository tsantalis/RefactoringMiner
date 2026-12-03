package gr.uom.java.xmi.diff;

import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.UMLTypeAlias;

//a type alias moved to another file and renamed, i.e., IsColumnstoreState of is-columnstore.ts -> HasColumnstoreProjectionState of has-columnstore-projection.ts
public class MoveAndRenameTypeAliasRefactoring extends RenameTypeAliasRefactoring {

	public MoveAndRenameTypeAliasRefactoring(UMLTypeAlias originalTypeAlias, UMLTypeAlias renamedTypeAlias) {
		super(originalTypeAlias, renamedTypeAlias);
	}

	public RefactoringType getRefactoringType() {
		return RefactoringType.MOVE_RENAME_TYPE_ALIAS;
	}

	public RenamePattern getRenamePattern() {
		return getPackageRenamePattern();
	}

	@Override
	protected String renamedDescription() {
		return "moved and renamed type declaration";
	}
}
