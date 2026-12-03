package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.apache.commons.lang3.tuple.ImmutablePair;

import gr.uom.java.xmi.AnnotationProvider;
import gr.uom.java.xmi.UMLTypeDeclaration;
import gr.uom.java.xmi.Visibility;

//the access modifier of a type declaration changed, i.e., of a class (Change Class Access Modifier) or of a type alias (Change Type Alias Access Modifier)
public abstract class ChangeTypeDeclarationAccessModifierRefactoring<T extends UMLTypeDeclaration> extends ChangeAccessModifierRefactoring {
	private final Visibility originalAccessModifier;
	private final Visibility changedAccessModifier;
	protected final T declarationBefore;
	protected final T declarationAfter;

	protected ChangeTypeDeclarationAccessModifierRefactoring(Visibility originalAccessModifier, Visibility changedAccessModifier, T declarationBefore, T declarationAfter) {
		this.originalAccessModifier = originalAccessModifier;
		this.changedAccessModifier = changedAccessModifier;
		this.declarationBefore = declarationBefore;
		this.declarationAfter = declarationAfter;
	}

	@Override
	public AnnotationProvider getProviderBefore() {
		return declarationBefore;
	}

	@Override
	public AnnotationProvider getProviderAfter() {
		return declarationAfter;
	}

	@Override
	public Visibility getOriginalAccessModifier() {
		return originalAccessModifier;
	}

	@Override
	public Visibility getChangedAccessModifier() {
		return changedAccessModifier;
	}

	//the kind named in the descriptions of the code ranges, i.e., original class declaration
	protected abstract String kindDescription();

	@Override
	public List<CodeRange> leftSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(declarationBefore.codeRange()
				.setDescription("original " + kindDescription() + " declaration")
				.setCodeElement(declarationBefore.toString()));
		return ranges;
	}

	@Override
	public List<CodeRange> rightSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(declarationAfter.codeRange()
				.setDescription(kindDescription() + " declaration with changed access modifier")
				.setCodeElement(declarationAfter.toString()));
		return ranges;
	}

	@Override
	public String getName() {
		return this.getRefactoringType().getDisplayName();
	}

	@Override
	public Set<ImmutablePair<String, String>> getInvolvedClassesBeforeRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(declarationBefore.getLocationInfo().getFilePath(), declarationBefore.getName()));
		return pairs;
	}

	@Override
	public Set<ImmutablePair<String, String>> getInvolvedClassesAfterRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(declarationAfter.getLocationInfo().getFilePath(), declarationAfter.getName()));
		return pairs;
	}

	@Override
	public int hashCode() {
		return Objects.hash(changedAccessModifier, declarationAfter, declarationBefore, originalAccessModifier);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		ChangeTypeDeclarationAccessModifierRefactoring<?> other = (ChangeTypeDeclarationAccessModifierRefactoring<?>) obj;
		return Objects.equals(changedAccessModifier, other.changedAccessModifier) && Objects.equals(declarationAfter, other.declarationAfter) &&
				Objects.equals(declarationBefore, other.declarationBefore) && Objects.equals(originalAccessModifier, other.originalAccessModifier);
	}
}
