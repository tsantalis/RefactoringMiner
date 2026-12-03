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

//a type declaration moved to another package or file, i.e., a class (Move Class) or a type alias (Move Type Alias)
public abstract class MoveTypeDeclarationRefactoring<T extends UMLTypeDeclaration> extends AbstractMoveRefactoring {
	protected final T originalDeclaration;
	protected final T movedDeclaration;

	protected MoveTypeDeclarationRefactoring(T originalDeclaration, T movedDeclaration) {
		this.originalDeclaration = originalDeclaration;
		this.movedDeclaration = movedDeclaration;
	}

	@Override
	public AnnotationProvider getProviderBefore() {
		return originalDeclaration;
	}

	@Override
	public AnnotationProvider getProviderAfter() {
		return movedDeclaration;
	}

	public RenamePattern getRenamePattern() {
		int separatorPos = PrefixSuffixUtils.separatorPosOfCommonSuffix('.', originalDeclaration.getName(), movedDeclaration.getName());
		if (separatorPos == -1) {
			return new RenamePattern(originalDeclaration.getName(), movedDeclaration.getName());
		}
		String originalPath = originalDeclaration.getName().substring(0, originalDeclaration.getName().length() - separatorPos);
		String movedPath = movedDeclaration.getName().substring(0, movedDeclaration.getName().length() - separatorPos);
		return new RenamePattern(originalPath, movedPath);
	}

	public String getName() {
		return this.getRefactoringType().getDisplayName();
	}

	public Set<ImmutablePair<String, String>> getInvolvedClassesBeforeRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(originalDeclaration.getLocationInfo().getFilePath(), originalDeclaration.getName()));
		return pairs;
	}

	public Set<ImmutablePair<String, String>> getInvolvedClassesAfterRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(movedDeclaration.getLocationInfo().getFilePath(), movedDeclaration.getName()));
		return pairs;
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
		ranges.add(movedDeclaration.codeRange()
				.setDescription("moved type declaration")
				.setCodeElement(movedDeclaration.getName()));
		return ranges;
	}

	@Override
	public int hashCode() {
		return Objects.hash(movedDeclaration, originalDeclaration);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		MoveTypeDeclarationRefactoring<?> other = (MoveTypeDeclarationRefactoring<?>) obj;
		return Objects.equals(movedDeclaration, other.movedDeclaration) && Objects.equals(originalDeclaration, other.originalDeclaration);
	}
}
