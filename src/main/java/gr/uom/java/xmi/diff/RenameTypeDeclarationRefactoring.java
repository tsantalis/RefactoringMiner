package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.apache.commons.lang3.tuple.ImmutablePair;
import org.refactoringminer.util.PrefixSuffixUtils;

import gr.uom.java.xmi.AnnotationProvider;
import gr.uom.java.xmi.UMLTypeDeclaration;

//a renamed type declaration, i.e., a class (Rename Class, Move And Rename Class) or a type alias (Rename Type Alias, Move And Rename Type Alias)
public abstract class RenameTypeDeclarationRefactoring<T extends UMLTypeDeclaration> extends ChangeTypeRefactoring {
	protected final T originalDeclaration;
	protected final T renamedDeclaration;

	protected RenameTypeDeclarationRefactoring(T originalDeclaration, T renamedDeclaration) {
		this.originalDeclaration = originalDeclaration;
		this.renamedDeclaration = renamedDeclaration;
	}

	@Override
	public AnnotationProvider getProviderBefore() {
		return originalDeclaration;
	}

	@Override
	public AnnotationProvider getProviderAfter() {
		return renamedDeclaration;
	}

	public String getName() {
		return this.getRefactoringType().getDisplayName();
	}

	//the rename pattern of the packages of a moved and renamed declaration
	protected RenamePattern getPackageRenamePattern() {
		int separatorPos = PrefixSuffixUtils.separatorPosOfCommonSuffix('.', originalDeclaration.getPackageName(), renamedDeclaration.getPackageName());
		if (separatorPos == -1) {
			return new RenamePattern(originalDeclaration.getPackageName(), renamedDeclaration.getPackageName());
		}
		String originalPath = originalDeclaration.getName().substring(0, originalDeclaration.getName().length() - separatorPos);
		String movedPath = renamedDeclaration.getName().substring(0, renamedDeclaration.getName().length() - separatorPos);
		return new RenamePattern(originalPath, movedPath);
	}

	public Set<ImmutablePair<String, String>> getInvolvedClassesBeforeRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(originalDeclaration.getLocationInfo().getFilePath(), originalDeclaration.getName()));
		return pairs;
	}

	public Set<ImmutablePair<String, String>> getInvolvedClassesAfterRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(renamedDeclaration.getLocationInfo().getFilePath(), renamedDeclaration.getName()));
		return pairs;
	}

	//the description of the renamed declaration in the right side, i.e., renamed type declaration
	protected String renamedDescription() {
		return "renamed type declaration";
	}

	@Override
	public List<CodeRange> leftSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(originalDeclaration.codeRange()
				.setDescription("original type declaration")
				.setCodeElement(originalDeclaration.getName()));
		return ranges;
	}

	@Override
	public List<CodeRange> rightSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(renamedDeclaration.codeRange()
				.setDescription(renamedDescription())
				.setCodeElement(renamedDeclaration.getName()));
		return ranges;
	}

	@Override
	public int hashCode() {
		return Objects.hash(originalDeclaration, renamedDeclaration);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		RenameTypeDeclarationRefactoring<?> other = (RenameTypeDeclarationRefactoring<?>) obj;
		return Objects.equals(originalDeclaration, other.originalDeclaration) && Objects.equals(renamedDeclaration, other.renamedDeclaration);
	}
}
