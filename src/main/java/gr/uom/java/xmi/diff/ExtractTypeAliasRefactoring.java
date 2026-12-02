package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.apache.commons.lang3.tuple.ImmutablePair;
import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.AnnotationProvider;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.VariableDeclarationContainer;

//an inline type literal replaced by a new type alias declaring its members, i.e., the parameter type { options: PlanningSessionOptions; canPlan: boolean; ... }
//of PlanningSessionOptionsList -> type OptionsListProps = { options: PlanningSessionOptions; canPlan: boolean; viewerId: string; ... }
public class ExtractTypeAliasRefactoring extends AbstractRefactoring {
	private UMLClass extractedTypeAlias;
	private VariableDeclarationContainer operationBefore;
	private VariableDeclarationContainer operationAfter;
	private Set<ChangeVariableTypeRefactoring> typeChanges;

	public ExtractTypeAliasRefactoring(UMLClass extractedTypeAlias, VariableDeclarationContainer operationBefore, VariableDeclarationContainer operationAfter,
			Set<ChangeVariableTypeRefactoring> typeChanges) {
		this.extractedTypeAlias = extractedTypeAlias;
		this.operationBefore = operationBefore;
		this.operationAfter = operationAfter;
		this.typeChanges = typeChanges;
	}

	public UMLClass getExtractedTypeAlias() {
		return extractedTypeAlias;
	}

	public VariableDeclarationContainer getOperationBefore() {
		return operationBefore;
	}

	public VariableDeclarationContainer getOperationAfter() {
		return operationAfter;
	}

	public Set<ChangeVariableTypeRefactoring> getTypeChanges() {
		return typeChanges;
	}

	@Override
	public AnnotationProvider getProviderBefore() {
		return operationBefore;
	}

	@Override
	public AnnotationProvider getProviderAfter() {
		return operationAfter;
	}

	@Override
	public Optional<String> getTemplateParameterBefore() {
		return Optional.empty();
	}

	@Override
	public String getTemplateParameterAfter() {
		return extractedTypeAlias.getNonQualifiedName();
	}

	@Override
	public RefactoringType getRefactoringType() {
		return RefactoringType.EXTRACT_TYPE_ALIAS;
	}

	@Override
	public String getName() {
		return this.getRefactoringType().getDisplayName();
	}

	@Override
	public Set<ImmutablePair<String, String>> getInvolvedClassesBeforeRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(operationBefore.getLocationInfo().getFilePath(), operationBefore.getClassName()));
		return pairs;
	}

	@Override
	public Set<ImmutablePair<String, String>> getInvolvedClassesAfterRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(operationAfter.getLocationInfo().getFilePath(), operationAfter.getClassName()));
		//a type alias declared in the file of the operation belongs to the same module, so that the AST diff of the file processes the extraction
		if(!extractedTypeAlias.getLocationInfo().getFilePath().equals(operationAfter.getLocationInfo().getFilePath())) {
			pairs.add(new ImmutablePair<String, String>(extractedTypeAlias.getLocationInfo().getFilePath(), extractedTypeAlias.getName()));
		}
		return pairs;
	}

	@Override
	public List<CodeRange> leftSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		for(ChangeVariableTypeRefactoring typeChange : typeChanges) {
			ranges.add(typeChange.getOriginalVariable().getType().codeRange()
					.setDescription("original inline type")
					.setCodeElement(typeChange.getOriginalVariable().getType().toString()));
			break;
		}
		ranges.add(operationBefore.codeRange()
				.setDescription("original " + operationBefore.getElementType() + " declaration")
				.setCodeElement(operationBefore.toString()));
		return ranges;
	}

	@Override
	public List<CodeRange> rightSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(extractedTypeAlias.codeRange()
				.setDescription("extracted type alias declaration")
				.setCodeElement(extractedTypeAlias.getNonQualifiedName()));
		ranges.add(operationAfter.codeRange()
				.setDescription(operationAfter.getElementType() + " declaration using the extracted type alias")
				.setCodeElement(operationAfter.toString()));
		return ranges;
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((extractedTypeAlias == null) ? 0 : extractedTypeAlias.hashCode());
		result = prime * result + ((operationAfter == null) ? 0 : operationAfter.hashCode());
		result = prime * result + ((operationBefore == null) ? 0 : operationBefore.hashCode());
		return result;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null || getClass() != obj.getClass())
			return false;
		ExtractTypeAliasRefactoring other = (ExtractTypeAliasRefactoring) obj;
		return extractedTypeAlias.equals(other.extractedTypeAlias) && operationBefore.equals(other.operationBefore) && operationAfter.equals(other.operationAfter);
	}
}
