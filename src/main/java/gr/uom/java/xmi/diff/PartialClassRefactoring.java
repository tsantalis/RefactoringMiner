package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.apache.commons.lang3.tuple.ImmutablePair;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.AnnotationProvider;
import gr.uom.java.xmi.UMLClass;

//a C# partial class part added with members moved from another part (Extract Partial Class), or removed with its members moved to another part (Inline Partial Class),
//i.e., Extract Partial Class src/Cart.Pricing.cs from class Shop.Core.Cart in src/Cart.cs, with the Move Method of the moved members reported as well
public class PartialClassRefactoring extends AbstractRefactoring {
	private final RefactoringType refactoringType;
	//the added part for Extract Partial Class, the removed part for Inline Partial Class
	private final UMLClass part;
	//the existing part the members were moved from (Extract) or to (Inline)
	private final UMLClassBaseDiff otherPartDiff;
	private final List<Refactoring> moves;

	public PartialClassRefactoring(RefactoringType refactoringType, UMLClass part, UMLClassBaseDiff otherPartDiff, List<Refactoring> moves) {
		this.refactoringType = refactoringType;
		this.part = part;
		this.otherPartDiff = otherPartDiff;
		this.moves = moves;
	}

	public UMLClass getPart() {
		return part;
	}

	public UMLClassBaseDiff getOtherPartDiff() {
		return otherPartDiff;
	}

	public List<Refactoring> getMoves() {
		return moves;
	}

	private boolean extract() {
		return refactoringType.equals(RefactoringType.EXTRACT_PARTIAL_CLASS);
	}

	@Override
	public RefactoringType getRefactoringType() {
		return refactoringType;
	}

	@Override
	public String getName() {
		return refactoringType.getDisplayName();
	}

	@Override
	public AnnotationProvider getProviderBefore() {
		return otherPartDiff.getOriginalClass();
	}

	@Override
	public AnnotationProvider getProviderAfter() {
		return otherPartDiff.getNextClass();
	}

	//the file of the added or removed part
	@Override
	public Optional<String> getTemplateParameterBefore() {
		return Optional.of(part.getLocationInfo().getFilePath());
	}

	@Override
	public String getTemplateParameterAfter() {
		return part.getName();
	}

	@Override
	public boolean addCodeElementDescription() {
		return false;
	}

	@Override
	public Set<ImmutablePair<String, String>> getInvolvedClassesBeforeRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(otherPartDiff.getOriginalClass().getLocationInfo().getFilePath(), otherPartDiff.getOriginalClass().getName()));
		if(!extract()) {
			pairs.add(new ImmutablePair<String, String>(part.getLocationInfo().getFilePath(), part.getName()));
		}
		return pairs;
	}

	@Override
	public Set<ImmutablePair<String, String>> getInvolvedClassesAfterRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(otherPartDiff.getNextClass().getLocationInfo().getFilePath(), otherPartDiff.getNextClass().getName()));
		if(extract()) {
			pairs.add(new ImmutablePair<String, String>(part.getLocationInfo().getFilePath(), part.getName()));
		}
		return pairs;
	}

	@Override
	public List<CodeRange> leftSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(otherPartDiff.getOriginalClass().codeRange()
				.setDescription(extract() ? "original partial type declaration" : "partial type declaration before inline")
				.setCodeElement(otherPartDiff.getOriginalClass().getName()));
		if(!extract()) {
			ranges.add(part.codeRange()
					.setDescription("inlined partial type declaration")
					.setCodeElement(part.getName()));
		}
		for(Refactoring move : moves) {
			ranges.addAll(move.leftSide());
		}
		return ranges;
	}

	@Override
	public List<CodeRange> rightSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(otherPartDiff.getNextClass().codeRange()
				.setDescription(extract() ? "partial type declaration after extraction" : "partial type declaration after inline")
				.setCodeElement(otherPartDiff.getNextClass().getName()));
		if(extract()) {
			ranges.add(part.codeRange()
					.setDescription("extracted partial type declaration")
					.setCodeElement(part.getName()));
		}
		for(Refactoring move : moves) {
			ranges.addAll(move.rightSide());
		}
		return ranges;
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = refactoringType.hashCode();
		result = prime * result + part.getLocationInfo().getFilePath().hashCode();
		result = prime * result + otherPartDiff.getOriginalClass().getLocationInfo().getFilePath().hashCode();
		return result;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (!(obj instanceof PartialClassRefactoring other))
			return false;
		return refactoringType.equals(other.refactoringType) && part.getName().equals(other.part.getName()) && part.getLocationInfo().getFilePath().equals(other.part.getLocationInfo().getFilePath()) &&
				otherPartDiff.getOriginalClass().getLocationInfo().getFilePath().equals(other.otherPartDiff.getOriginalClass().getLocationInfo().getFilePath());
	}
}
