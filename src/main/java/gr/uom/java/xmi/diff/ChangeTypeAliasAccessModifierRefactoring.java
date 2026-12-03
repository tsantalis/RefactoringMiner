package gr.uom.java.xmi.diff;

import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.UMLTypeAlias;
import gr.uom.java.xmi.Visibility;

//the access modifier of a type alias changed, i.e., type Accept = ... -> export type Accept = ..., or typealias Handler -> private typealias Handler
public class ChangeTypeAliasAccessModifierRefactoring extends ChangeTypeDeclarationAccessModifierRefactoring<UMLTypeAlias> {

	public ChangeTypeAliasAccessModifierRefactoring(Visibility originalAccessModifier, Visibility changedAccessModifier,
			UMLTypeAlias typeAliasBefore, UMLTypeAlias typeAliasAfter) {
		super(originalAccessModifier, changedAccessModifier, typeAliasBefore, typeAliasAfter);
	}

	public UMLTypeAlias getTypeAliasBefore() {
		return declarationBefore;
	}

	public UMLTypeAlias getTypeAliasAfter() {
		return declarationAfter;
	}

	@Override
	protected String kindDescription() {
		return "type alias";
	}

	@Override
	public RefactoringType getRefactoringType() {
		return RefactoringType.CHANGE_TYPE_ALIAS_ACCESS_MODIFIER;
	}
}
