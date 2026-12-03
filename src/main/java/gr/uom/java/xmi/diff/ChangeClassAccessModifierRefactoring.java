package gr.uom.java.xmi.diff;

import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLModifier;
import gr.uom.java.xmi.Visibility;

public class ChangeClassAccessModifierRefactoring extends ChangeTypeDeclarationAccessModifierRefactoring<UMLAbstractClass> implements ClassLevelRefactoring {

	public ChangeClassAccessModifierRefactoring(Visibility originalAccessModifier, Visibility changedAccessModifier,
			UMLAbstractClass classBefore, UMLAbstractClass classAfter) {
		super(originalAccessModifier, changedAccessModifier, classBefore, classAfter);
	}

	public UMLModifier getOldModifier() {
		for(UMLModifier m : declarationBefore.getModifiers()) {
			if(m.getKeyword().equals(getOriginalAccessModifier().toString())) {
				return m;
			}
		}
		return null;
	}

	public UMLModifier getNewModifier() {
		for(UMLModifier m : declarationAfter.getModifiers()) {
			if(m.getKeyword().equals(getChangedAccessModifier().toString())) {
				return m;
			}
		}
		return null;
	}

	public UMLAbstractClass getClassBefore() {
		return declarationBefore;
	}

	public UMLAbstractClass getClassAfter() {
		return declarationAfter;
	}

	@Override
	protected String kindDescription() {
		return "class";
	}

	@Override
	public RefactoringType getRefactoringType() {
		return RefactoringType.CHANGE_CLASS_ACCESS_MODIFIER;
	}
}
