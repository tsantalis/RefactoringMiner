package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.refactoringminer.api.Refactoring;

import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLTypeAlias;
import gr.uom.java.xmi.UMLTypeDeclaration;

//a class declared as a type alias with the same name in the same file, or the reverse, i.e., export interface Account extends User {} -> export type Account = User;
//or an object type alias moved to another file as a type alias, or the reverse, i.e., export type AtlasUserConfig = { enabledAIFeature: boolean } in util.ts ->
//export type AtlasUserConfig = z.infer<typeof AtlasUserConfigSchema> in user-config-store.ts (compass 63036d30)
//the members of the class are removed (or added), as a type alias declares none, and they may be moved to other classes
public class UMLClassTypeAliasDiff {
	private final UMLTypeDeclaration originalDeclaration;
	private final UMLTypeDeclaration nextDeclaration;
	private final UMLClass umlClass;
	private final boolean classToTypeAlias;
	//the comments of the class and the type alias, i.e., the same doc comment before interface Account and type Account = User
	private final UMLCommentListDiff commentListDiff;

	public UMLClassTypeAliasDiff(UMLClass originalClass, UMLTypeAlias nextTypeAlias) {
		this.originalDeclaration = originalClass;
		this.nextDeclaration = nextTypeAlias;
		this.umlClass = originalClass;
		this.classToTypeAlias = true;
		this.commentListDiff = new UMLCommentListDiff(originalClass.getComments(), nextTypeAlias.getComments());
	}

	public UMLClassTypeAliasDiff(UMLTypeAlias originalTypeAlias, UMLClass nextClass) {
		this.originalDeclaration = originalTypeAlias;
		this.nextDeclaration = nextClass;
		this.umlClass = nextClass;
		this.classToTypeAlias = false;
		this.commentListDiff = new UMLCommentListDiff(originalTypeAlias.getComments(), nextClass.getComments());
	}

	public UMLTypeDeclaration getOriginalDeclaration() {
		return originalDeclaration;
	}

	public UMLTypeDeclaration getNextDeclaration() {
		return nextDeclaration;
	}

	public UMLCommentListDiff getCommentListDiff() {
		return commentListDiff;
	}

	public boolean isClassToTypeAlias() {
		return classToTypeAlias;
	}

	public List<UMLAttribute> getRemovedAttributes() {
		return classToTypeAlias ? umlClass.getAttributes() : List.of();
	}

	public List<UMLAttribute> getAddedAttributes() {
		return classToTypeAlias ? List.of() : umlClass.getAttributes();
	}

	public List<UMLOperation> getRemovedOperations() {
		return classToTypeAlias ? umlClass.getOperations() : List.of();
	}

	public List<UMLOperation> getAddedOperations() {
		return classToTypeAlias ? List.of() : umlClass.getOperations();
	}

	public List<Refactoring> getRefactorings() {
		List<Refactoring> refactorings = new ArrayList<>();
		String originalKind = originalDeclaration.getTypeDeclarationKind();
		String nextKind = nextDeclaration.getTypeDeclarationKind();
		if(!originalKind.equals(nextKind)) {
			refactorings.add(new ChangeTypeDeclarationKindRefactoring(originalKind, nextKind, originalDeclaration, nextDeclaration));
		}
		if(!originalDeclaration.getLocationInfo().getFilePath().equals(nextDeclaration.getLocationInfo().getFilePath())) {
			refactorings.add(new MoveTypeAliasRefactoring(originalDeclaration, nextDeclaration));
		}
		return refactorings;
	}

	@Override
	public int hashCode() {
		return Objects.hash(originalDeclaration, nextDeclaration);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null || getClass() != obj.getClass())
			return false;
		UMLClassTypeAliasDiff other = (UMLClassTypeAliasDiff) obj;
		return Objects.equals(originalDeclaration, other.originalDeclaration) && Objects.equals(nextDeclaration, other.nextDeclaration);
	}

	@Override
	public String toString() {
		return originalDeclaration.getName() + "\t->\t" + nextDeclaration.getName();
	}
}
