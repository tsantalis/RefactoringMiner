package gr.uom.java.xmi.diff;

import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.UMLTypeDeclaration;

//a type alias moved to another file, i.e., export type NotFoundCode = ... moved from contract.ts to http.ts, also when one of its declarations
//is an object type, which is a class, i.e., export type AtlasUserConfig = { enabledAIFeature: boolean } moved from util.ts to user-config-store.ts as
//export type AtlasUserConfig = z.infer<typeof AtlasUserConfigSchema> (compass 63036d30)
public class MoveTypeAliasRefactoring extends MoveTypeDeclarationRefactoring<UMLTypeDeclaration> {

	public MoveTypeAliasRefactoring(UMLTypeDeclaration originalTypeAlias, UMLTypeDeclaration movedTypeAlias) {
		super(originalTypeAlias, movedTypeAlias);
	}

	public RefactoringType getRefactoringType() {
		return RefactoringType.MOVE_TYPE_ALIAS;
	}

	public UMLTypeDeclaration getOriginalTypeAlias() {
		return originalDeclaration;
	}

	public UMLTypeDeclaration getMovedTypeAlias() {
		return movedDeclaration;
	}
}
