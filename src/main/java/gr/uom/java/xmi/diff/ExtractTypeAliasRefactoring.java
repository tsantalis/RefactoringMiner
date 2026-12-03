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
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.UMLTypeDeclaration;
import gr.uom.java.xmi.VariableDeclarationContainer;

//an inline type replaced by a new type alias in the declarations of an operation or in an attribute, i.e., the parameter type { options: PlanningSessionOptions; canPlan: boolean; ... }
//of PlanningSessionOptionsList -> type OptionsListProps = { options: PlanningSessionOptions; canPlan: boolean; viewerId: string; ... } (NikolAI pull request 271), and
//exclusionsFactory: (HprofParser) -> List<Exclusion> of findPaths -> typealias ExclusionsFactory = (HprofParser) -> List<Exclusion> (leakcanary 01210bbb);
//the type changes of the declarations are reported too
public class ExtractTypeAliasRefactoring extends AbstractRefactoring {
	private UMLTypeDeclaration extractedTypeAlias;
	//the operations, or the attributes, declaring the replaced types
	private VariableDeclarationContainer operationBefore;
	private VariableDeclarationContainer operationAfter;
	//the changes of a parameter, variable, return or attribute type
	private Set<ChangeTypeRefactoring> typeChanges;

	public ExtractTypeAliasRefactoring(UMLTypeDeclaration extractedTypeAlias, VariableDeclarationContainer operationBefore, VariableDeclarationContainer operationAfter,
			Set<ChangeTypeRefactoring> typeChanges) {
		this.extractedTypeAlias = extractedTypeAlias;
		this.operationBefore = operationBefore;
		this.operationAfter = operationAfter;
		this.typeChanges = typeChanges;
	}

	public UMLTypeDeclaration getExtractedTypeAlias() {
		return extractedTypeAlias;
	}

	public VariableDeclarationContainer getOperationBefore() {
		return operationBefore;
	}

	public VariableDeclarationContainer getOperationAfter() {
		return operationAfter;
	}

	public Set<ChangeTypeRefactoring> getTypeChanges() {
		return typeChanges;
	}

	//the replaced type of a type change, or null for other refactorings
	public static UMLType originalType(Refactoring typeChange) {
		if(typeChange instanceof ChangeVariableTypeRefactoring changeVariableType)
			return changeVariableType.getOriginalVariable().getType();
		if(typeChange instanceof ChangeReturnTypeRefactoring changeReturnType)
			return changeReturnType.getOriginalType();
		if(typeChange instanceof ChangeAttributeTypeRefactoring changeAttributeType)
			return changeAttributeType.getAttributeBefore().getType();
		return null;
	}

	public static UMLType changedType(Refactoring typeChange) {
		if(typeChange instanceof ChangeVariableTypeRefactoring changeVariableType)
			return changeVariableType.getChangedTypeVariable().getType();
		if(typeChange instanceof ChangeReturnTypeRefactoring changeReturnType)
			return changeReturnType.getChangedType();
		if(typeChange instanceof ChangeAttributeTypeRefactoring changeAttributeType)
			return changeAttributeType.getAttributeAfter().getType();
		return null;
	}

	//the operation, or the attribute, declaring the type before and after the change
	public static VariableDeclarationContainer containerBefore(Refactoring typeChange) {
		if(typeChange instanceof ChangeVariableTypeRefactoring changeVariableType)
			return changeVariableType.getOperationBefore();
		if(typeChange instanceof ChangeReturnTypeRefactoring changeReturnType)
			return changeReturnType.getOperationBefore();
		if(typeChange instanceof ChangeAttributeTypeRefactoring changeAttributeType)
			return changeAttributeType.getAttributeBefore();
		return null;
	}

	public static VariableDeclarationContainer containerAfter(Refactoring typeChange) {
		if(typeChange instanceof ChangeVariableTypeRefactoring changeVariableType)
			return changeVariableType.getOperationAfter();
		if(typeChange instanceof ChangeReturnTypeRefactoring changeReturnType)
			return changeReturnType.getOperationAfter();
		if(typeChange instanceof ChangeAttributeTypeRefactoring changeAttributeType)
			return changeAttributeType.getAttributeAfter();
		return null;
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
		for(ChangeTypeRefactoring typeChange : typeChanges) {
			UMLType originalType = originalType(typeChange);
			if(originalType.getLocationInfo() != null) {
				ranges.add(originalType.codeRange()
						.setDescription("original inline type")
						.setCodeElement(originalType.toString()));
			}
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
