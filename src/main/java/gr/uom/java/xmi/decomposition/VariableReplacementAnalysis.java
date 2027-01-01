package gr.uom.java.xmi.decomposition;

import java.util.AbstractMap.SimpleEntry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringMinerTimedOutException;
import org.refactoringminer.util.PathFileUtils;
import org.refactoringminer.util.PrefixSuffixUtils;

import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LeafType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.UMLAnnotation;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.decomposition.replacement.ConsistentReplacementDetector;
import gr.uom.java.xmi.decomposition.replacement.MergeVariableReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.VariableDeclarationReplacement;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation.Direction;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;
import gr.uom.java.xmi.decomposition.replacement.SplitVariableReplacement;
import gr.uom.java.xmi.diff.AddVariableAnnotationRefactoring;
import gr.uom.java.xmi.diff.AddVariableModifierRefactoring;
import gr.uom.java.xmi.diff.CandidateAttributeRefactoring;
import gr.uom.java.xmi.diff.CandidateMergeVariableRefactoring;
import gr.uom.java.xmi.diff.CandidateSplitVariableRefactoring;
import gr.uom.java.xmi.diff.ChangeVariableTypeRefactoring;
import gr.uom.java.xmi.diff.ExtractAttributeRefactoring;
import gr.uom.java.xmi.diff.ExtractVariableRefactoring;
import gr.uom.java.xmi.diff.InlineAttributeRefactoring;
import gr.uom.java.xmi.diff.InlineVariableRefactoring;
import gr.uom.java.xmi.diff.MergeVariableRefactoring;
import gr.uom.java.xmi.diff.ModifyVariableAnnotationRefactoring;
import gr.uom.java.xmi.diff.MoveOperationRefactoring;
import gr.uom.java.xmi.diff.RemoveVariableAnnotationRefactoring;
import gr.uom.java.xmi.diff.RemoveVariableModifierRefactoring;
import gr.uom.java.xmi.diff.RenameVariableRefactoring;
import gr.uom.java.xmi.diff.ReplaceGenericWithDiamondRefactoring;
import gr.uom.java.xmi.diff.SplitVariableRefactoring;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLAnnotationDiff;
import gr.uom.java.xmi.diff.UMLAnonymousClassDiff;
import gr.uom.java.xmi.diff.UMLAnnotationListDiff;
import gr.uom.java.xmi.diff.UMLClassBaseDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;
import gr.uom.java.xmi.diff.UMLOperationDiff;
import gr.uom.java.xmi.diff.UMLParameterDiff;
import gr.uom.java.xmi.diff.UMLTypeParameterListDiff;

public class VariableReplacementAnalysis {
	private UMLOperationBodyMapper mapper;
	private Set<AbstractCodeMapping> mappings;
	private List<AbstractCodeFragment> nonMappedLeavesT1;
	private List<AbstractCodeFragment> nonMappedLeavesT2;
	private List<CompositeStatementObject> nonMappedInnerNodesT1;
	private List<CompositeStatementObject> nonMappedInnerNodesT2;
	private VariableDeclarationContainer operation1;
	private VariableDeclarationContainer operation2;
	private List<String> parameterNameList1;
	private List<String> parameterNameList2;
	private List<UMLOperationBodyMapper> childMappers;
	private Set<Refactoring> refactorings;
	private VariableDeclarationContainer callSiteOperation;
	private UMLOperationDiff operationDiff;
	private UMLAbstractClassDiff classDiff;
	private UMLModelDiff modelDiff;
	private Set<VariableDeclaration> removedVariables = new LinkedHashSet<>();
	private Set<VariableDeclaration> removedVariablesStoringTheReturnOfInlinedMethod = new LinkedHashSet<>();
	private Set<VariableDeclaration> removedVariablesInAnonymousClassDeclarations = new LinkedHashSet<>();
	private Map<VariableDeclaration, VariableDeclarationContainer> nestedScopesOfRemovedVariables = new LinkedHashMap<>();
    private Set<VariableDeclaration> addedVariables = new LinkedHashSet<>();
    private Set<VariableDeclaration> addedVariablesStoringTheReturnOfExtractedMethod = new LinkedHashSet<>();
    private Set<VariableDeclaration> addedVariablesInAnonymousClassDeclarations = new LinkedHashSet<>();
	private Map<VariableDeclaration, VariableDeclarationContainer> nestedScopesOfAddedVariables = new LinkedHashMap<>();
	private Map<VariableDeclarationContainer, VariableDeclarationContainer> matchedNestedScopes = new LinkedHashMap<>();
    private Set<Pair<VariableDeclaration, VariableDeclaration>> matchedVariables = new LinkedHashSet<>();
    private Set<Pair<VariableDeclaration, VariableDeclaration>> movedVariables = new LinkedHashSet<>();
	private Set<RenameVariableRefactoring> variableRenames = new LinkedHashSet<RenameVariableRefactoring>();
	private Set<MergeVariableRefactoring> variableMerges = new LinkedHashSet<MergeVariableRefactoring>();
	private Set<SplitVariableRefactoring> variableSplits = new LinkedHashSet<SplitVariableRefactoring>();
	private Set<CandidateAttributeRefactoring> candidateAttributeRenames = new LinkedHashSet<CandidateAttributeRefactoring>();
	private Set<CandidateMergeVariableRefactoring> candidateAttributeMerges = new LinkedHashSet<CandidateMergeVariableRefactoring>();
	private Set<CandidateSplitVariableRefactoring> candidateAttributeSplits = new LinkedHashSet<CandidateSplitVariableRefactoring>();
	private boolean insideExtractedOrInlinedMethod = false;
	private boolean moveCode = false;
	private Map<String, Set<String>> aliasedVariablesInOriginalMethod;
	private Map<String, Set<String>> aliasedVariablesInNextMethod;
	private final Constants LANG1;
	private final Constants LANG2;

	public VariableReplacementAnalysis(UMLOperationBodyMapper mapper, Set<Refactoring> refactorings, UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff,
			Set<Pair<VariableDeclaration, VariableDeclaration>> previouslyMatchedVariables) throws RefactoringMinerTimedOutException {
		this.LANG1 = mapper.LANG1;
		this.LANG2 = mapper.LANG2;
		this.mapper = mapper;
		this.mappings = mapper.getMappings();
		this.nonMappedLeavesT1 = mapper.getNonMappedLeavesT1();
		this.nonMappedLeavesT2 = mapper.getNonMappedLeavesT2();
		this.nonMappedInnerNodesT1 = mapper.getNonMappedInnerNodesT1();
		this.nonMappedInnerNodesT2 = mapper.getNonMappedInnerNodesT2();
		this.operation1 = mapper.getContainer1();
		this.operation2 = mapper.getContainer2();
		for(UMLAnonymousClassDiff anonymousClassDiff : mapper.getAnonymousClassDiffs()) {
			for(UMLOperationBodyMapper anonymousMapper : anonymousClassDiff.getOperationBodyMapperList()) {
				matchedNestedScopes.put(anonymousMapper.getContainer1(), anonymousMapper.getContainer2());
			}
		}
		collectMatchedLambdas(mapper.getLambdaMappers());
		collectLambdaParameters(operation1.getAllLambdas(), nestedScopesOfRemovedVariables);
		collectLambdaParameters(operation2.getAllLambdas(), nestedScopesOfAddedVariables);
		this.parameterNameList1 = mapper.getParameterNameList1();
		this.parameterNameList2 = mapper.getParameterNameList2();
		this.aliasedVariablesInOriginalMethod = operation1.aliasedVariables();
		this.aliasedVariablesInNextMethod = operation2.aliasedVariables();
		this.childMappers = new ArrayList<UMLOperationBodyMapper>();
		this.childMappers.addAll(mapper.getChildMappers());
		UMLOperationBodyMapper parentMapper = mapper.getParentMapper();
		if(parentMapper != null) {
			this.childMappers.addAll(parentMapper.getChildMappers());
		}
		this.refactorings = refactorings;
		this.callSiteOperation = mapper.getCallSiteOperation();
		this.operationDiff = mapper.getOperationSignatureDiff().isPresent() ? mapper.getOperationSignatureDiff().get() : null;
		this.classDiff = classDiff;
		this.modelDiff = modelDiff;
		//when the containers of the parent mapper are the same with those of the child mapper, then the child mapper is a nested lambda expression mapper
		if(parentMapper != null && !(parentMapper.getContainer1().equals(mapper.getContainer1()) && parentMapper.getContainer2().equals(mapper.getContainer2()))) {
			this.insideExtractedOrInlinedMethod = true;
		}
		if(mapper.isMoveCode()) {
			this.moveCode = true;
		}
		if(parentMapper != null) {
			this.removedVariables.addAll(operation1.getBody() != null ? operation1.getBody().getAllVariableDeclarations() : Collections.emptySet());
			this.addedVariables.addAll(operation2.getBody() != null ? operation2.getBody().getAllVariableDeclarations() : Collections.emptySet());
		}
		else {
			this.removedVariables.addAll(operation1.getAllVariableDeclarations());
			for(UMLAnonymousClass anonymous : operation1.getAnonymousClassList()) {
				for(UMLOperation operation : anonymous.getOperations()) {
					List<VariableDeclaration> allVariableDeclarations = operation.getAllVariableDeclarations();
					this.removedVariables.addAll(allVariableDeclarations);
					this.removedVariablesInAnonymousClassDeclarations.addAll(allVariableDeclarations);
					for(VariableDeclaration declaration : allVariableDeclarations) {
						nestedScopesOfRemovedVariables.put(declaration, operation);
					}
				}
			}
			this.addedVariables.addAll(operation2.getAllVariableDeclarations());
			for(UMLAnonymousClass anonymous : operation2.getAnonymousClassList()) {
				for(UMLOperation operation : anonymous.getOperations()) {
					List<VariableDeclaration> allVariableDeclarations = operation.getAllVariableDeclarations();
					this.addedVariables.addAll(allVariableDeclarations);
					this.addedVariablesInAnonymousClassDeclarations.addAll(allVariableDeclarations);
					for(VariableDeclaration declaration : allVariableDeclarations) {
						nestedScopesOfAddedVariables.put(declaration, operation);
					}
				}
			}
		}
		for(Pair<VariableDeclaration, VariableDeclaration> matchedVariable : previouslyMatchedVariables) {
			this.removedVariables.remove(matchedVariable.getLeft());
			this.addedVariables.remove(matchedVariable.getRight());
			this.matchedVariables.add(matchedVariable);
			Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(matchedVariable.getLeft(), matchedVariable.getRight(), mappings);
			RenameVariableRefactoring ref = null;
			if(!matchedVariable.getLeft().getVariableName().equals(matchedVariable.getRight().getVariableName())) {
				ref = new RenameVariableRefactoring(matchedVariable.getLeft(), matchedVariable.getRight(), operation1, operation2, variableReferences, insideExtractedOrInlinedMethod);
				variableRenames.add(ref);
			}
			//the type may change without a rename, i.e., for(String s : list) { g(s); } -> list.forEach(s -> g(s));
			getVariableRefactorings(matchedVariable.getLeft(), matchedVariable.getRight(), operation1, operation2, variableReferences, ref);
		}
		processIdenticalAnonymousAndLambdas();
		findVariableSplits();
		findVariableMerges();
		findConsistentVariableRenames();
		findAttributeExtractions();
		findTypeChanges();
		findMatchingVariablesWithoutVariableDeclarationMapping();
		findMovedVariablesToExtractedFromInlinedMethods();
		findMatchingVariablesWithoutReferenceMapping();
		findAttributeRenamesWithIdenticalPreviousAndNextFieldDeclarations(classDiff);
		if(modelDiff != null && classDiff != null) {
			for(UMLAbstractClassDiff diff : modelDiff.getCommonClassDiffList()) {
				if(classDiff.getOriginalClass().isInnerClass(diff.getOriginalClass()) || classDiff.getNextClass().isInnerClass(diff.getNextClass())) {
					findAttributeRenamesWithIdenticalPreviousAndNextFieldDeclarations(diff);
				}
				else if(diff.getOriginalClass().isInnerClass(classDiff.getOriginalClass()) || diff.getNextClass().isInnerClass(classDiff.getNextClass())) {
					findAttributeRenamesWithIdenticalPreviousAndNextFieldDeclarations(diff);
				}
			}
		}
		mergeRenamesOfPythonRedefinitions();
	}

	//the definitions of a Python variable are the same variable, so the renames of its definitions to the definitions of another variable are a single rename,
	//with the references of all of them, i.e., es1 = None; if ...: es1 = tuple(...) -> ss1 = None; if ...: ss1 = tuple(...)
	private void mergeRenamesOfPythonRedefinitions() {
		if(!LANG2.equals(Constants.PYTHON)) {
			return;
		}
		List<RenameVariableRefactoring> renames = new ArrayList<RenameVariableRefactoring>(variableRenames);
		Set<RenameVariableRefactoring> merged = new LinkedHashSet<RenameVariableRefactoring>();
		for(int i=0; i<renames.size(); i++) {
			RenameVariableRefactoring kept = renames.get(i);
			if(merged.contains(kept)) {
				continue;
			}
			for(int j=i+1; j<renames.size(); j++) {
				RenameVariableRefactoring other = renames.get(j);
				if(!merged.contains(other) && sameRenameOfPythonVariable(kept, other)) {
					kept.addReferences(other.getReferences());
					merged.add(other);
				}
			}
		}
		variableRenames.removeAll(merged);
		refactorings.removeAll(merged);
	}

	private static boolean sameRenameOfPythonVariable(RenameVariableRefactoring rename1, RenameVariableRefactoring rename2) {
		VariableDeclaration original1 = rename1.getOriginalVariable();
		VariableDeclaration original2 = rename2.getOriginalVariable();
		VariableDeclaration renamed1 = rename1.getRenamedVariable();
		VariableDeclaration renamed2 = rename2.getRenamedVariable();
		return rename1.getOperationBefore().equals(rename2.getOperationBefore()) && rename1.getOperationAfter().equals(rename2.getOperationAfter()) &&
				samePythonVariable(original1, original2, rename1.getOperationBefore()) && samePythonVariable(renamed1, renamed2, rename1.getOperationAfter());
	}

	//the same rename, already detected for another definition of the same Python variable, i.e., filename = kwargs.pop(...); if filename is None: filename = ... -> parameter filename
	private RenameVariableRefactoring renameOfAnotherPythonDefinition(RenameVariableRefactoring newRename) {
		if(!LANG2.equals(Constants.PYTHON)) {
			return null;
		}
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof RenameVariableRefactoring rename && rename.getRefactoringType().equals(newRename.getRefactoringType()) &&
					sameRenameOfPythonVariable(rename, newRename)) {
				return rename;
			}
		}
		return null;
	}

	//the same type change, already detected for another definition of the same Python variable, i.e., encoder = ForwardRNNEncoder(...) assigned twice in a function
	private ChangeVariableTypeRefactoring typeChangeOfAnotherPythonDefinition(ChangeVariableTypeRefactoring newTypeChange) {
		if(!LANG2.equals(Constants.PYTHON)) {
			return null;
		}
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof ChangeVariableTypeRefactoring typeChange &&
					typeChange.getOperationBefore().equals(newTypeChange.getOperationBefore()) && typeChange.getOperationAfter().equals(newTypeChange.getOperationAfter()) &&
					samePythonVariable(typeChange.getOriginalVariable(), newTypeChange.getOriginalVariable(), newTypeChange.getOperationBefore()) &&
					samePythonVariable(typeChange.getChangedTypeVariable(), newTypeChange.getChangedTypeVariable(), newTypeChange.getOperationAfter()) &&
					typeChange.getOriginalVariable().getType().equals(newTypeChange.getOriginalVariable().getType()) &&
					typeChange.getChangedTypeVariable().getType().equals(newTypeChange.getChangedTypeVariable().getType())) {
				return typeChange;
			}
		}
		return null;
	}

	//the same declaration, or another definition of the same Python variable
	static boolean samePythonVariable(VariableDeclaration variable1, VariableDeclaration variable2, VariableDeclarationContainer container) {
		return variable1.getVariableName().equals(variable2.getVariableName()) &&
				(variable1.equals(variable2) || pythonRedefinition(variable1, variable2, container));
	}

	private void findAttributeRenamesWithIdenticalPreviousAndNextFieldDeclarations(UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		//a class without both removed and added attributes has no candidates, checked before the conditions computed from the mappings
		if(classDiff == null || classDiff.getRemovedAttributes().isEmpty() || classDiff.getAddedAttributes().isEmpty()) {
			return;
		}
		boolean hasNonMappedElements = mapper.nonMappedElementsT1() > 0 && mapper.nonMappedElementsT2() > 0;
		boolean isGetter = mapper.getContainer1().isGetter() && mapper.getContainer2().isGetter();
		if((hasNonMappedElements || mapper.getReplacementsInvolvingMethodInvocation().size() > 0 || mapper.mappingsWithoutBlocks() != mapper.exactMatches()) || isGetter) {
			List<UMLAttribute> addedAttributes = new ArrayList<>();
			addedAttributes.addAll(classDiff.getAddedAttributes());
			List<UMLAttribute> removedAttributes = new ArrayList<>();
			removedAttributes.addAll(classDiff.getRemovedAttributes());
			if(removedAttributes.size() > 0 && addedAttributes.size() > 0) {
				if(removedAttributes.size() <= addedAttributes.size()) {
					for(UMLAttribute removedAttribute : removedAttributes) {
						List<UMLAttribute> previousClassAttributes = classDiff.getOriginalClass().getAttributes();
						int index2 = previousClassAttributes.indexOf(removedAttribute);
						if(index2 > 0 && index2 < previousClassAttributes.size()-1) {
							UMLAttribute beforeRemoved = previousClassAttributes.get(index2-1);
							UMLAttribute afterRemoved = previousClassAttributes.get(index2+1);
							for(UMLAttribute addedAttribute : addedAttributes) {
								List<UMLAttribute> nextClassAttributes = classDiff.getNextClass().getAttributes();
								int index1 = nextClassAttributes.indexOf(addedAttribute);
								if(index1 > 0 && index1 < nextClassAttributes.size()-1) {
									UMLAttribute beforeAdded = nextClassAttributes.get(index1-1);
									UMLAttribute afterAdded = nextClassAttributes.get(index1+1);
									if(beforeAdded.equals(beforeRemoved) && afterAdded.equals(afterRemoved)) {
										createCandidate(removedAttribute, addedAttribute);
									}
								}
							}
						}
						else if(index2 == 0 && index2 < previousClassAttributes.size()-1) {
							UMLAttribute afterRemoved = previousClassAttributes.get(index2+1);
							for(UMLAttribute addedAttribute : addedAttributes) {
								List<UMLAttribute> nextClassAttributes = classDiff.getNextClass().getAttributes();
								int index1 = nextClassAttributes.indexOf(addedAttribute);
								if(index1 == 0 && index1 < nextClassAttributes.size()-1) {
									UMLAttribute afterAdded = nextClassAttributes.get(index1+1);
									if(afterAdded.equals(afterRemoved)) {
										createCandidate(removedAttribute, addedAttribute);
									}
								}
							}
						}
						else if(index2 > 0 && index2 == previousClassAttributes.size()-1) {
							UMLAttribute beforeRemoved = previousClassAttributes.get(index2-1);
							for(UMLAttribute addedAttribute : addedAttributes) {
								List<UMLAttribute> nextClassAttributes = classDiff.getNextClass().getAttributes();
								int index1 = nextClassAttributes.indexOf(addedAttribute);
								if(index1 > 0 && index1 == nextClassAttributes.size()-1) {
									UMLAttribute beforeAdded = nextClassAttributes.get(index1-1);
									if(beforeAdded.equals(beforeRemoved)) {
										createCandidate(removedAttribute, addedAttribute);
									}
								}
							}
						}
					}
				}
				else {
					for(UMLAttribute addedAttribute : addedAttributes) {
						List<UMLAttribute> nextClassAttributes = classDiff.getNextClass().getAttributes();
						int index1 = nextClassAttributes.indexOf(addedAttribute);
						if(index1 > 0 && index1 < nextClassAttributes.size()-1) {
							UMLAttribute beforeAdded = nextClassAttributes.get(index1-1);
							UMLAttribute afterAdded = nextClassAttributes.get(index1+1);
							for(UMLAttribute removedAttribute : removedAttributes) {
								List<UMLAttribute> previousClassAttributes = classDiff.getOriginalClass().getAttributes();
								int index2 = previousClassAttributes.indexOf(removedAttribute);
								if(index2 > 0 && index2 < previousClassAttributes.size()-1) {
									UMLAttribute beforeRemoved = previousClassAttributes.get(index2-1);
									UMLAttribute afterRemoved = previousClassAttributes.get(index2+1);
									if(beforeAdded.equals(beforeRemoved) && afterAdded.equals(afterRemoved)) {
										createCandidate(removedAttribute, addedAttribute);
									}
								}
							}
						}
						else if(index1 == 0 && index1 < nextClassAttributes.size()-1) {
							UMLAttribute afterAdded = nextClassAttributes.get(index1+1);
							for(UMLAttribute removedAttribute : removedAttributes) {
								List<UMLAttribute> previousClassAttributes = classDiff.getOriginalClass().getAttributes();
								int index2 = previousClassAttributes.indexOf(removedAttribute);
								if(index2 == 0 && index2 < previousClassAttributes.size()-1) {
									UMLAttribute afterRemoved = previousClassAttributes.get(index2+1);
									if(afterAdded.equals(afterRemoved)) {
										createCandidate(removedAttribute, addedAttribute);
									}
								}
							}
						}
						else if(index1 > 0 && index1 == nextClassAttributes.size()-1) {
							UMLAttribute beforeAdded = nextClassAttributes.get(index1-1);
							for(UMLAttribute removedAttribute : removedAttributes) {
								List<UMLAttribute> previousClassAttributes = classDiff.getOriginalClass().getAttributes();
								int index2 = previousClassAttributes.indexOf(removedAttribute);
								if(index2 > 0 && index2 == previousClassAttributes.size()-1) {
									UMLAttribute beforeRemoved = previousClassAttributes.get(index2-1);
									if(beforeAdded.equals(beforeRemoved)) {
										createCandidate(removedAttribute, addedAttribute);
									}
								}
							}
						}
					}
				}	
			}
		}
	}

	private void createCandidate(UMLAttribute removedAttribute, UMLAttribute addedAttribute) {
		Set<AbstractCodeFragment> referencingStatements1 = new LinkedHashSet<AbstractCodeFragment>();
		for(AbstractCodeFragment f1 : mapper.getNonMappedLeavesT1()) {
			if(containsFieldAccess(removedAttribute, f1)) {
				referencingStatements1.add(f1);
			}
		}
		Set<AbstractCodeFragment> referencingStatements2 = new LinkedHashSet<AbstractCodeFragment>();
		for(AbstractCodeFragment f2 : mapper.getNonMappedLeavesT2()) {
			if(containsFieldAccess(addedAttribute, f2)) {
				referencingStatements2.add(f2);
			}
		}
		Set<AbstractCodeMapping> references = new LinkedHashSet<AbstractCodeMapping>();
		if(referencingStatements1.isEmpty() || referencingStatements2.isEmpty()) {
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				AbstractCodeFragment f1 = mapping.getFragment1();
				AbstractCodeFragment f2 = mapping.getFragment2();
				if(containsFieldAccess(removedAttribute, f1) && containsFieldAccess(addedAttribute, f2)) {
					referencingStatements1.add(f1);
					referencingStatements2.add(f2);
					references.add(mapping);
				}
			}
		}
		if(referencingStatements1.size() > 0 && referencingStatements2.size() > 0) {
			CandidateAttributeRefactoring candidate = new CandidateAttributeRefactoring(
					removedAttribute.getName(), addedAttribute.getName(), operation1, operation2,
					references);
			candidate.setOriginalAttribute(removedAttribute);
			candidate.setRenamedAttribute(addedAttribute);
			candidateAttributeRenames.add(candidate);
		}
		else if(mapper.getContainer1().isGetter() && mapper.getContainer2().isGetter()) {
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				for(Replacement r : mapping.getReplacements()) {
					if(r.getBefore().equals(removedAttribute.getName()) && r.getAfter().equals(addedAttribute.getName())) {
						CandidateAttributeRefactoring candidate = new CandidateAttributeRefactoring(
								removedAttribute.getName(), addedAttribute.getName(), operation1, operation2,
								references);
						candidate.setOriginalAttribute(removedAttribute);
						candidate.setRenamedAttribute(addedAttribute);
						candidateAttributeRenames.add(candidate);
						break;
					}
				}
			}
		}
	}

	private boolean containsFieldAccess(UMLAttribute attribute, AbstractCodeFragment fragment) {
		String variable = attribute.getName();
		String capitalizedFirstLetter = Character.toUpperCase(variable.charAt(0)) + variable.substring(1, variable.length());
		String getterCall = "get" + capitalizedFirstLetter + "()";
		return ReplacementUtil.contains(fragment.getString(), attribute.getName()) || ReplacementUtil.contains(fragment.getString(), getterCall);
	}

	private void processIdenticalAnonymousAndLambdas() {
		List<UMLAnonymousClass> anonymousClassList1 = operation1.getAnonymousClassList();
		List<UMLAnonymousClass> anonymousClassList2 = operation2.getAnonymousClassList();
		if(anonymousClassList1.size() == anonymousClassList2.size()) {
			for(int i=0; i<anonymousClassList1.size(); i++) {
				UMLAnonymousClass anonymous1 = anonymousClassList1.get(i);
				UMLAnonymousClass anonymous2 = anonymousClassList2.get(i);
				List<UMLOperation> operations1 = anonymous1.getOperations();
				List<UMLOperation> operations2 = anonymous2.getOperations();
				if(operations1.size() == operations2.size()) {
					for(int j=0; j<operations1.size(); j++) {
						UMLOperation op1 = operations1.get(j);
						UMLOperation op2 = operations2.get(j);
						OperationBody body1 = op1.getBody();
						OperationBody body2 = op2.getBody();
						if(body1 != null && body2 != null) {
							List<VariableDeclaration> declarations1 = op1.getParameterDeclarationList();
							List<VariableDeclaration> declarations2 = op2.getParameterDeclarationList();
							//the anonymous classes are paired by position, so the operations with the same parameters are also paired by name,
							//i.e., touchIllegally: (_, _v, _c) => ... is not paired with hasBeenIllegallyTouched: (_, _v, _c) => ... of another object literal
							if(declarations1.toString().equals(declarations2.toString()) && op1.getName().equals(op2.getName())) {
								processVariableDeclarationsInIdenticalOperations(declarations1, declarations2);
							}
							if(body1.getBodyHashCode() == body2.getBodyHashCode()) {
								processVariableDeclarationsInIdenticalOperations(body1.getAllVariableDeclarations(), body2.getAllVariableDeclarations());
							}
						}
					}
				}
			}
		}
		for(AbstractCodeMapping mapping : mappings) {
			List<LambdaExpressionObject> lambdas1 = mapping.getFragment1().getLambdas();
			List<LambdaExpressionObject> lambdas2 = mapping.getFragment2().getLambdas();
			if(lambdas1.size() == lambdas2.size()) {
				for(int i=0; i<lambdas1.size(); i++) {
					LambdaExpressionObject lambda1 = lambdas1.get(i);
					LambdaExpressionObject lambda2 = lambdas2.get(i);
					if(lambda1.getString().equals(lambda2.getString())) {
						processVariableDeclarationsInIdenticalOperations(lambda1.getAllVariableDeclarations(), lambda2.getAllVariableDeclarations());
					}
				}
			}
			if(mapping.getFragment1() instanceof TryStatementObject && mapping.getFragment2() instanceof TryStatementObject) {
				List<VariableDeclaration> declarations1 = mapping.getFragment1().getVariableDeclarations();
				List<VariableDeclaration> declarations2 = mapping.getFragment2().getVariableDeclarations();
				if(declarations1.toString().equals(declarations2.toString())) {
					processVariableDeclarationsInIdenticalOperations(declarations1, declarations2);
				}
			}
		}
	}

	private void processVariableDeclarationsInIdenticalOperations(List<VariableDeclaration> declarations1, List<VariableDeclaration> declarations2) {
		Iterator<VariableDeclaration> removedVariableIterator = declarations1.iterator();
		Iterator<VariableDeclaration> addedVariableIterator = declarations2.iterator();
		while(removedVariableIterator.hasNext() && addedVariableIterator.hasNext()) {
			VariableDeclaration removedVariable = removedVariableIterator.next();
			VariableDeclaration addedVariable = addedVariableIterator.next();
			Pair<VariableDeclaration, VariableDeclaration> pair = Pair.of(removedVariable, addedVariable);
			if(!matchedVariables.contains(pair) && removedVariable.getVariableName().equals(addedVariable.getVariableName())) {
				removedVariables.remove(removedVariable);
				addedVariables.remove(addedVariable);
				matchedVariables.add(pair);
			}
		}
	}

	private void findMatchingVariablesWithoutReferenceMapping() {
		Set<VariableDeclaration> removedVariablesToBeRemoved = new LinkedHashSet<>();
		Set<VariableDeclaration> addedVariablesToBeRemoved = new LinkedHashSet<>();
		if(removedVariables.toString().equals(addedVariables.toString())) {
			Iterator<VariableDeclaration> removedVariableIterator = removedVariables.iterator();
			Iterator<VariableDeclaration> addedVariableIterator = addedVariables.iterator();
			while(removedVariableIterator.hasNext() && addedVariableIterator.hasNext()) {
				VariableDeclaration removedVariable = removedVariableIterator.next();
				VariableDeclaration addedVariable = addedVariableIterator.next();
				Pair<VariableDeclaration, VariableDeclaration> pair = Pair.of(removedVariable, addedVariable);
				//the variables are listed in the same order of names, but not necessarily of scopes, i.e., (_, _v, _c) => ... of reordered callbacks
				if(!matchedVariables.contains(pair) && removedVariable.getVariableName().equals(addedVariable.getVariableName()) && !declaredInDifferentNestedScopes(removedVariable, addedVariable)) {
					removedVariablesToBeRemoved.add(removedVariable);
					addedVariablesToBeRemoved.add(addedVariable);
					matchedVariables.add(pair);
					getVariableRefactorings(removedVariable, addedVariable, operation1, operation2, Collections.emptySet(), null);
				}
			}
		}
		else if(operation1.getBody() != null && operation2.getBody() != null && operation1.getBodyHashCode() == operation2.getBodyHashCode()) {
			if(removedVariables.size() <= addedVariables.size()) {
				for(VariableDeclaration removedVariable : removedVariables) {
					if(!removedVariablesToBeRemoved.contains(removedVariable)) {
						for(VariableDeclaration addedVariable : addedVariables) {
							if(!addedVariablesToBeRemoved.contains(addedVariable)) {
								if(removedVariable.isParameter() != addedVariable.isParameter()) {
									if(addedVariable.isParameter() && operation1.getParameterNameList().contains(addedVariable.getVariableName())) {
										continue;
									}
									if(removedVariable.isParameter() && operation2.getParameterNameList().contains(removedVariable.getVariableName())) {
										continue;
									}
								}
								Pair<VariableDeclaration, VariableDeclaration> pair = Pair.of(removedVariable, addedVariable);
								if(!matchedVariables.contains(pair) && addedVariable.getVariableName().equals(removedVariable.getVariableName()) && equalType(removedVariable, addedVariable)) {
									removedVariablesToBeRemoved.add(removedVariable);
									addedVariablesToBeRemoved.add(addedVariable);
									matchedVariables.add(pair);
									getVariableRefactorings(removedVariable, addedVariable, operation1, operation2, Collections.emptySet(), null);
								}
							}
						}
					}
				}
			}
			else {
				for(VariableDeclaration addedVariable : addedVariables) {
					if(!addedVariablesToBeRemoved.contains(addedVariable)) {
						for(VariableDeclaration removedVariable : removedVariables) {
							if(!removedVariablesToBeRemoved.contains(removedVariable)) {
								if(removedVariable.isParameter() != addedVariable.isParameter()) {
									if(addedVariable.isParameter() && operation1.getParameterNameList().contains(addedVariable.getVariableName())) {
										continue;
									}
									if(removedVariable.isParameter() && operation2.getParameterNameList().contains(removedVariable.getVariableName())) {
										continue;
									}
								}
								Pair<VariableDeclaration, VariableDeclaration> pair = Pair.of(removedVariable, addedVariable);
								if(!matchedVariables.contains(pair) && addedVariable.getVariableName().equals(removedVariable.getVariableName()) && equalType(removedVariable, addedVariable)) {
									removedVariablesToBeRemoved.add(removedVariable);
									addedVariablesToBeRemoved.add(addedVariable);
									matchedVariables.add(pair);
									getVariableRefactorings(removedVariable, addedVariable, operation1, operation2, Collections.emptySet(), null);
								}
							}
						}
					}
				}
			}
		}
		else if(removedVariables.size() <= addedVariables.size()) {
			for(VariableDeclaration removedVariable : removedVariables) {
				if(!removedVariablesToBeRemoved.contains(removedVariable) && removedVariable.isParameter()) {
					for(VariableDeclaration addedVariable : addedVariables) {
						if(!addedVariablesToBeRemoved.contains(addedVariable) && !removedVariablesToBeRemoved.contains(removedVariable) && (addedVariable.isParameter() || (operation1.getParameterDeclarationList().contains(removedVariable) && !operation1.getParameterTypeList().equals(operation2.getParameterTypeList())))) {
							if(removedVariable.isParameter() != addedVariable.isParameter()) {
								if(addedVariable.isParameter() && operation1.getParameterNameList().contains(addedVariable.getVariableName())) {
									continue;
								}
								if(removedVariable.isParameter() && operation2.getParameterNameList().contains(removedVariable.getVariableName())) {
									continue;
								}
							}
							Pair<VariableDeclaration, VariableDeclaration> pair = Pair.of(removedVariable, addedVariable);
							if(!matchedVariables.contains(pair) && addedVariable.getVariableName().equals(removedVariable.getVariableName()) && equalType(removedVariable, addedVariable) && !declaredInDifferentNestedScopes(removedVariable, addedVariable)) {
								removedVariablesToBeRemoved.add(removedVariable);
								addedVariablesToBeRemoved.add(addedVariable);
								matchedVariables.add(pair);
								getVariableRefactorings(removedVariable, addedVariable, operation1, operation2, Collections.emptySet(), null);
							}
						}
					}
				}
			}
		}
		else if(removedVariables.size() >= addedVariables.size()) {
			for(VariableDeclaration addedVariable : addedVariables) {
				if(!addedVariablesToBeRemoved.contains(addedVariable) && addedVariable.isParameter()) {
					for(VariableDeclaration removedVariable : removedVariables) {
						if(!addedVariablesToBeRemoved.contains(addedVariable) && !removedVariablesToBeRemoved.contains(removedVariable) && (removedVariable.isParameter() || (operation2.getParameterDeclarationList().contains(addedVariable) && !operation1.getParameterTypeList().equals(operation2.getParameterTypeList())))) {
							if(removedVariable.isParameter() != addedVariable.isParameter()) {
								if(addedVariable.isParameter() && operation1.getParameterNameList().contains(addedVariable.getVariableName())) {
									continue;
								}
								if(removedVariable.isParameter() && operation2.getParameterNameList().contains(removedVariable.getVariableName())) {
									continue;
								}
							}
							Pair<VariableDeclaration, VariableDeclaration> pair = Pair.of(removedVariable, addedVariable);
							if(!matchedVariables.contains(pair) && addedVariable.getVariableName().equals(removedVariable.getVariableName()) && equalType(removedVariable, addedVariable) && !declaredInDifferentNestedScopes(removedVariable, addedVariable)) {
								removedVariablesToBeRemoved.add(removedVariable);
								addedVariablesToBeRemoved.add(addedVariable);
								matchedVariables.add(pair);
								getVariableRefactorings(removedVariable, addedVariable, operation1, operation2, Collections.emptySet(), null);
							}
						}
					}
				}
			}
		}
		else {
			for(VariableDeclaration addedVariable : addedVariables) {
				if(!addedVariablesToBeRemoved.contains(addedVariable) && addedVariable.isParameter()) {
					for(VariableDeclaration removedVariable : removedVariables) {
						if(!removedVariablesToBeRemoved.contains(removedVariable) && !addedVariablesToBeRemoved.contains(addedVariable) && removedVariable.isParameter()) {
							if(removedVariable.isParameter() != addedVariable.isParameter()) {
								if(addedVariable.isParameter() && operation1.getParameterNameList().contains(addedVariable.getVariableName())) {
									continue;
								}
								if(removedVariable.isParameter() && operation2.getParameterNameList().contains(removedVariable.getVariableName())) {
									continue;
								}
							}
							Pair<VariableDeclaration, VariableDeclaration> pair = Pair.of(removedVariable, addedVariable);
							if(!matchedVariables.contains(pair) && addedVariable.getVariableName().equals(removedVariable.getVariableName()) && equalType(removedVariable, addedVariable) && !declaredInDifferentNestedScopes(removedVariable, addedVariable)) {
								removedVariablesToBeRemoved.add(removedVariable);
								addedVariablesToBeRemoved.add(addedVariable);
								matchedVariables.add(pair);
								getVariableRefactorings(removedVariable, addedVariable, operation1, operation2, Collections.emptySet(), null);
							}
						}
					}
				}
			}
		}
		removedVariables.removeAll(removedVariablesToBeRemoved);
		addedVariables.removeAll(addedVariablesToBeRemoved);
	}

	private boolean equalType(VariableDeclaration removedVariable, VariableDeclaration addedVariable) {
		if(addedVariable.equalType(removedVariable)) {
			return true;
		}
		else if(addedVariable.getType() instanceof LeafType type2 && removedVariable.getType() instanceof LeafType type1 && type1.compatibleTypes(type2)) {
			return true;
		}
		if(classDiff instanceof UMLClassBaseDiff) {
			UMLTypeParameterListDiff listDiff = ((UMLClassBaseDiff)classDiff).getTypeParameterDiffList();
			if(listDiff != null && removedVariable.getType() != null && addedVariable.getType() != null &&
					removedVariable.getType().matchWithParentClassTypeParameterChange(addedVariable.getType(), listDiff.getTypeParameterDiffs())) {
				return true;
			}
		}
		return false;
	}

	private boolean existsMappingSubsumingRemovedVariable(UMLOperationBodyMapper mapper, VariableDeclaration removedVariable, AbstractCodeFragment statementContainingOperationInvocation) {
		if(statementContainingOperationInvocation.getParent() != null && statementContainingOperationInvocation.getParent().getParent() == null) {
			return true;
		}
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(mapping.getFragment1().getLocationInfo().subsumes(removedVariable.getLocationInfo()) && mapping.getFragment2().getLocationInfo().subsumes(statementContainingOperationInvocation.getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private boolean existsMappingSubsumingAddedVariable(UMLOperationBodyMapper mapper, AbstractCodeFragment statementContainingOperationInvocation, VariableDeclaration addedVariable) {
		if(statementContainingOperationInvocation.getParent().getParent() == null) {
			return true;
		}
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(mapping.getFragment1().getLocationInfo().subsumes(statementContainingOperationInvocation.getLocationInfo()) && mapping.getFragment2().getLocationInfo().subsumes(addedVariable.getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private String matchesWithOverlappingRenameVariable(UMLOperationBodyMapper mapper, AbstractExpression initializer, AbstractCodeFragment nonMappedLeaf2) {
		if(mapper != null) {
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				if(mapping.getFragment2().getLocationInfo().subsumes(nonMappedLeaf2.getLocationInfo())) {
					Set<Replacement> replacements = mapping.getReplacements();
					for(Replacement r : replacements) {
						if(r.getType().equals(ReplacementType.VARIABLE_NAME) && initializer.getString().contains(r.getBefore())) {
							String temp = initializer.getString();
							temp = ReplacementUtil.performReplacement(temp, r.getBefore(), r.getAfter());
							if(nonMappedLeaf2.getString().contains(temp)) {
								return temp;
							}
						}
					}
				}
			}
		}
		return null;
	}

	private void findMovedVariablesToExtractedFromInlinedMethods() {
		// check in removedVariables for variables moved to extracted methods
		Set<VariableDeclaration> removedVariablesToBeRemoved = new LinkedHashSet<>();
		for(VariableDeclaration removedVariable : removedVariables) {
			for(UMLOperationBodyMapper childMapper : childMappers) {
				Set<Pair<VariableDeclaration, VariableDeclaration>> pairs = childMapper.getMatchedVariables();
				for(Pair<VariableDeclaration, VariableDeclaration> pair : pairs) {
					if(removedVariable.equals(pair.getKey())) {
						removedVariablesToBeRemoved.add(removedVariable);
						movedVariables.add(pair);
						break;
					}
				}
				if(removedVariable.getInitializer() != null && childMapper.getOperationInvocation() != null) {
					for(VariableDeclaration addedVariable : childMapper.getContainer2().getParameterDeclarationList()) {
						Pair<VariableDeclaration, VariableDeclaration> pair = Pair.of(removedVariable, addedVariable);
						if(removedVariable.getVariableName().equals(addedVariable.getVariableName())) {
							boolean argumentMatch = false;
							for(String argument : childMapper.getOperationInvocation().arguments()) {
								String initializerAfterRename = matchesWithOverlappingRenameVariable(childMapper.getParentMapper(), removedVariable.getInitializer(), childMapper.getOperationInvocation());
								if(argument.equals(removedVariable.getInitializer().getString()) || argument.equals(initializerAfterRename)) {
									argumentMatch = true;
									if(childMapper.getParentMapper() != null) {
										AbstractCodeFragment statementContainingOperationInvocation = null;
										for(AbstractCodeFragment leaf : childMapper.getParentMapper().getNonMappedLeavesT2()) {
											if(leaf.getLocationInfo().subsumes(childMapper.getOperationInvocation().getLocationInfo())) {
												statementContainingOperationInvocation = leaf;
												break;
											}
										}
										for(AbstractCodeMapping mapping : childMapper.getParentMapper().getMappings()) {
											if(mapping instanceof LeafMapping) {
												if(mapping.getFragment2().getLocationInfo().subsumes(childMapper.getOperationInvocation().getLocationInfo())) {
													statementContainingOperationInvocation = mapping.getFragment2();
													break;
												}
											}
										}
										if(statementContainingOperationInvocation != null && existsMappingSubsumingRemovedVariable(childMapper.getParentMapper(), removedVariable, statementContainingOperationInvocation)) {
											List<LeafExpression> expressions2 = statementContainingOperationInvocation.findExpression(argument);
											if(expressions2.size() == 1) {
												LeafMapping expressionMapping = new LeafMapping(removedVariable.getInitializer(), expressions2.get(0), childMapper.getContainer1(), childMapper.getContainer2());
												mapper.addMapping(expressionMapping);
											}
										}
									}
									break;
								}
							}
							if(argumentMatch) {
								removedVariablesToBeRemoved.add(removedVariable);
								movedVariables.add(pair);
								getVariableRefactorings(removedVariable, addedVariable, childMapper.getContainer1(), childMapper.getContainer2(), Collections.emptySet(), null);
							}
							break;
						}
					}
				}
			}
		}
		removedVariables.removeAll(removedVariablesToBeRemoved);
		// check in addedVariables for variables moved from inlined methods
		Set<VariableDeclaration> addedVariablesToBeRemoved = new LinkedHashSet<>();
		for(VariableDeclaration addedVariable : addedVariables) {
			for(UMLOperationBodyMapper childMapper : childMappers) {
				Set<Pair<VariableDeclaration, VariableDeclaration>> pairs = childMapper.getMatchedVariables();
				for(Pair<VariableDeclaration, VariableDeclaration> pair : pairs) {
					if(addedVariable.equals(pair.getValue())) {
						addedVariablesToBeRemoved.add(addedVariable);
						movedVariables.add(pair);
						break;
					}
				}
				if(addedVariable.getInitializer() != null && childMapper.getOperationInvocation() != null) {
					for(VariableDeclaration removedVariable : childMapper.getContainer1().getParameterDeclarationList()) {
						Pair<VariableDeclaration, VariableDeclaration> pair = Pair.of(removedVariable, addedVariable);
						if(removedVariable.getVariableName().equals(addedVariable.getVariableName())) {
							boolean argumentMatch = false;
							for(String argument : childMapper.getOperationInvocation().arguments()) {
								if(argument.equals(addedVariable.getInitializer().getString())) {
									argumentMatch = true;
									if(childMapper.getParentMapper() != null) {
										AbstractCodeFragment statementContainingOperationInvocation = null;
										for(AbstractCodeFragment leaf : childMapper.getParentMapper().getNonMappedLeavesT1()) {
											if(leaf.getLocationInfo().subsumes(childMapper.getOperationInvocation().getLocationInfo())) {
												statementContainingOperationInvocation = leaf;
												break;
											}
										}
										for(AbstractCodeMapping mapping : childMapper.getParentMapper().getMappings()) {
											if(mapping instanceof LeafMapping) {
												if(mapping.getFragment1().getLocationInfo().subsumes(childMapper.getOperationInvocation().getLocationInfo())) {
													statementContainingOperationInvocation = mapping.getFragment1();
													break;
												}
											}
										}
										if(statementContainingOperationInvocation != null && existsMappingSubsumingAddedVariable(childMapper.getParentMapper(), statementContainingOperationInvocation, addedVariable)) {
											List<LeafExpression> expressions1 = statementContainingOperationInvocation.findExpression(argument);
											if(expressions1.size() == 1) {
												LeafMapping expressionMapping = new LeafMapping(expressions1.get(0), addedVariable.getInitializer(), childMapper.getContainer1(), childMapper.getContainer2());
												mapper.addMapping(expressionMapping);
											}
										}
									}
									break;
								}
							}
							if(argumentMatch) {
								addedVariablesToBeRemoved.add(addedVariable);
								movedVariables.add(pair);
								getVariableRefactorings(removedVariable, addedVariable, childMapper.getContainer1(), childMapper.getContainer2(), Collections.emptySet(), null);
							}
							break;
						}
					}
				}
			}
		}
		addedVariables.removeAll(addedVariablesToBeRemoved);
	}

	private void findMatchingVariablesWithoutVariableDeclarationMapping() {
		Set<VariableDeclaration> removedVariablesToBeRemoved = new LinkedHashSet<>();
		Set<VariableDeclaration> addedVariablesToBeRemoved = new LinkedHashSet<>();
		if(removedVariables.size() <= addedVariables.size()) {
			for(VariableDeclaration removedVariable : removedVariables) {
				if(!removedVariablesToBeRemoved.contains(removedVariable) && callsInlinedMethod(removedVariable)) {
					removedVariablesStoringTheReturnOfInlinedMethod.add(removedVariable);
					removedVariablesToBeRemoved.add(removedVariable);
				}
				for(VariableDeclaration addedVariable : addedVariables) {
					if(!addedVariablesToBeRemoved.contains(addedVariable) && callsExtractedMethod(addedVariable)) {
						addedVariablesStoringTheReturnOfExtractedMethod.add(addedVariable);
						addedVariablesToBeRemoved.add(addedVariable);
					}
					Pair<VariableDeclaration, VariableDeclaration> pair = Pair.of(removedVariable, addedVariable);
					if(!matchedVariables.contains(pair) && removedVariable.getVariableName().equals(addedVariable.getVariableName()) && !bothCatchExceptionVariables(removedVariable, addedVariable) &&
							!containerElementRelationship(removedVariable, addedVariable) && mappedStatementWithinVariableScopes(removedVariable, addedVariable)) {
						Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(removedVariable, addedVariable, mappings);
						removedVariablesToBeRemoved.add(removedVariable);
						addedVariablesToBeRemoved.add(addedVariable);
						matchedVariables.add(pair);
						getVariableRefactorings(removedVariable, addedVariable, operation1, operation2, variableReferences, null);
					}
				}
			}
		}
		else {
			for(VariableDeclaration addedVariable : addedVariables) {
				if(!addedVariablesToBeRemoved.contains(addedVariable) && callsExtractedMethod(addedVariable)) {
					addedVariablesStoringTheReturnOfExtractedMethod.add(addedVariable);
					addedVariablesToBeRemoved.add(addedVariable);
				}
				for(VariableDeclaration removedVariable : removedVariables) {
					if(!removedVariablesToBeRemoved.contains(removedVariable) && callsInlinedMethod(removedVariable)) {
						removedVariablesStoringTheReturnOfInlinedMethod.add(removedVariable);
						removedVariablesToBeRemoved.add(removedVariable);
					}
					Pair<VariableDeclaration, VariableDeclaration> pair = Pair.of(removedVariable, addedVariable);
					if(!matchedVariables.contains(pair) && removedVariable.getVariableName().equals(addedVariable.getVariableName()) && !bothCatchExceptionVariables(removedVariable, addedVariable) &&
							!containerElementRelationship(removedVariable, addedVariable) && mappedStatementWithinVariableScopes(removedVariable, addedVariable)) {
						Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(removedVariable, addedVariable, mappings);
						removedVariablesToBeRemoved.add(removedVariable);
						addedVariablesToBeRemoved.add(addedVariable);
						matchedVariables.add(pair);
						getVariableRefactorings(removedVariable, addedVariable, operation1, operation2, variableReferences, null);
					}
				}
			}
		}
		removedVariables.removeAll(removedVariablesToBeRemoved);
		addedVariables.removeAll(addedVariablesToBeRemoved);
	}

	private boolean containerElementRelationship(VariableDeclaration removedVariable, VariableDeclaration addedVariable) {
		UMLType type1 = removedVariable.getType();
		UMLType type2 = addedVariable.getType();
		if(type1 != null && type2 != null && !type1.equals(type2) && !removedVariable.sameKind(addedVariable)) {
			if(type1.equalClassType(type2) && type1.getArrayDimension() != type2.getArrayDimension()) {
				return true;
			}
		}
		return false;
	}
	private boolean bothCatchExceptionVariables(VariableDeclaration removedVariable, VariableDeclaration addedVariable) {
		boolean isRemovedVariableCatchException = false;
		for(CompositeStatementObject composite : nonMappedInnerNodesT1) {
			if(composite.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
					composite.getVariableDeclarations().contains(removedVariable)) {
				isRemovedVariableCatchException = true;
				break;
			}
		}
		boolean isAddedVariableCatchException = false;
		for(CompositeStatementObject composite : nonMappedInnerNodesT2) {
			if(composite.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
					composite.getVariableDeclarations().contains(addedVariable)) {
				isAddedVariableCatchException = true;
				break;
			}
		}
		return isRemovedVariableCatchException && isAddedVariableCatchException;
	}

	private void collectMatchedLambdas(Set<UMLOperationBodyMapper> lambdaMappers) {
		for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
			if(!matchedNestedScopes.containsKey(lambdaMapper.getContainer1())) {
				matchedNestedScopes.put(lambdaMapper.getContainer1(), lambdaMapper.getContainer2());
				collectMatchedLambdas(lambdaMapper.getLambdaMappers());
			}
		}
	}

	private static void collectLambdaParameters(List<LambdaExpressionObject> lambdas, Map<VariableDeclaration, VariableDeclarationContainer> nestedScopes) {
		for(LambdaExpressionObject lambda : lambdas) {
			for(VariableDeclaration parameter : lambda.getParameters()) {
				nestedScopes.putIfAbsent(parameter, lambda);
			}
			collectLambdaParameters(lambda.getAllLambdas(), nestedScopes);
		}
	}

	//the variables of nested scopes (operations of anonymous classes and lambdas) matched with other scopes are not matched by name,
	//i.e., index of getLabelForIndex(index, datasetIndex) is not matched with index of the next method tickFormatFunction(tick, index, ticks),
	//and message of the callback of addType('tag', ...) is not matched with message of the callback of addType('existingTag', ...),
	//but recoveryVersion of getLogFile(long recoveryVersion) is matched with that of the renamed getLogFiles(final long recoveryVersion)
	private boolean declaredInDifferentNestedScopes(VariableDeclaration removedVariable, VariableDeclaration addedVariable) {
		VariableDeclarationContainer scope1 = nestedScopesOfRemovedVariables.get(removedVariable);
		VariableDeclarationContainer scope2 = nestedScopesOfAddedVariables.get(addedVariable);
		//a parameter of a nested scope is not a parameter of the operation, when the operation has a nested parameter with its name too,
		//i.e., scope of enter: function (child, parent, scope) is not the added scope of ForStatement(node, parent, scope, context, file) (babel f9480b52 es6-constants.js)
		if(scope1 != null && scope2 == null && operation2.getParameterDeclarationList().contains(addedVariable)) {
			return nestedScopesOfAddedVariables.keySet().stream().anyMatch(v -> v.getVariableName().equals(addedVariable.getVariableName()));
		}
		if(scope1 == null && scope2 != null && operation1.getParameterDeclarationList().contains(removedVariable)) {
			return nestedScopesOfRemovedVariables.keySet().stream().anyMatch(v -> v.getVariableName().equals(removedVariable.getVariableName()));
		}
		if(scope1 == null || scope2 == null) {
			return false;
		}
		VariableDeclarationContainer matched2 = matchedNestedScopes.get(scope1);
		if(matched2 != null) {
			return !matched2.equals(scope2);
		}
		if(matchedNestedScopes.containsValue(scope2)) {
			return true;
		}
		//the operations an anonymous class diff reports as removed and added are different scopes,
		//i.e., chart of createEvent: function(e, chart) moved out of the object literal is not chart of the added addEventListener: function(chart, type, listener) (Chart.js 312773ba)
		for(UMLAnonymousClassDiff anonymousClassDiff : mapper.getAnonymousClassDiffs()) {
			if(anonymousClassDiff.getRemovedOperations().contains(scope1) && anonymousClassDiff.getAddedOperations().contains(scope2)) {
				return true;
			}
		}
		//the scopes are within mapped statements, whose counterparts do not contain the other scope,
		//i.e., the callbacks of this.commandHandler.resolver.addType('tag', ...) and addType('existingTag', ...)
		for(AbstractCodeMapping mapping : mappings) {
			boolean contains1 = mapping.getFragment1().getLocationInfo().subsumes(scope1.getLocationInfo());
			boolean contains2 = mapping.getFragment2().getLocationInfo().subsumes(scope2.getLocationInfo());
			if(contains1 != contains2) {
				return true;
			}
		}
		//the innermost container matched by a nested mapper, whose counterpart does not contain the other scope,
		//i.e., dataIdFromObject: (obj: any) => {...} in the object literals of different tests, matched by the mappers of the test callbacks of a module
		Pair<LocationInfo, LocationInfo> innermost = null;
		for(Pair<LocationInfo, LocationInfo> pair : nestedMatchedContainers()) {
			if(pair.getLeft().subsumes(scope1.getLocationInfo()) && (innermost == null || innermost.getLeft().subsumes(pair.getLeft()))) {
				innermost = pair;
			}
		}
		if(innermost != null && !innermost.getRight().subsumes(scope2.getLocationInfo())) {
			return true;
		}
		return false;
	}

	private List<Pair<LocationInfo, LocationInfo>> nestedMatchedContainers;

	//the containers matched by the lambda mappers of the mapper and of its mappings, and by the operation mappers of its anonymous class diffs, at any depth
	private List<Pair<LocationInfo, LocationInfo>> nestedMatchedContainers() {
		if(nestedMatchedContainers == null) {
			nestedMatchedContainers = new ArrayList<>();
			collectNestedMatchedContainers(mapper, Collections.newSetFromMap(new IdentityHashMap<>()));
		}
		return nestedMatchedContainers;
	}

	private void collectNestedMatchedContainers(UMLOperationBodyMapper parent, Set<UMLOperationBodyMapper> visited) {
		List<UMLOperationBodyMapper> nestedMappers = new ArrayList<>(parent.getLambdaMappers());
		for(AbstractCodeMapping mapping : parent.getMappings()) {
			nestedMappers.addAll(mapping.getLambdaMappers());
		}
		for(UMLAnonymousClassDiff anonymousClassDiff : parent.getAnonymousClassDiffs()) {
			nestedMappers.addAll(anonymousClassDiff.getOperationBodyMapperList());
		}
		for(UMLOperationBodyMapper nestedMapper : nestedMappers) {
			if(visited.add(nestedMapper)) {
				nestedMatchedContainers.add(Pair.of(nestedMapper.getContainer1().getLocationInfo(), nestedMapper.getContainer2().getLocationInfo()));
				collectNestedMatchedContainers(nestedMapper, visited);
			}
		}
	}

	private boolean mappedStatementWithinVariableScopes(VariableDeclaration removedVariable, VariableDeclaration addedVariable) {
		if(removedVariablesInAnonymousClassDeclarations.contains(removedVariable) && addedVariablesInAnonymousClassDeclarations.contains(addedVariable)) {
			return false;
		}
		if(removedVariablesInAnonymousClassDeclarations.contains(removedVariable) != addedVariablesInAnonymousClassDeclarations.contains(addedVariable)) {
			return false;
		}
		Set<AbstractCodeFragment> statementsInScope1 = removedVariable.getStatementsInScopeUsingVariable();
		Set<AbstractCodeFragment> statementsInScope2 = addedVariable.getStatementsInScopeUsingVariable();
		if(operation1 instanceof UMLOperation op1 && operation2 instanceof UMLOperation op2 &&
				op1.getNestedOperations().size() > 0 && op2.getNestedOperations().size() > 0) {
			for(UMLOperation nestedOp1 : op1.getNestedOperations()) {
				for(UMLOperation nestedOp2 : op2.getNestedOperations()) {
					if(nestedOp1.getBody() != null && nestedOp2.getBody() != null && nestedOp1.equalSignature(nestedOp2)) {
						List<AbstractStatement> allStatements1 = nestedOp1.getBody().getCompositeStatement().getAllStatements();
						List<AbstractStatement> allStatements2 = nestedOp2.getBody().getCompositeStatement().getAllStatements();
						boolean match1 = false;
						for(AbstractCodeFragment fragment1 : statementsInScope1) {
							if(allStatements1.contains(fragment1)) {
								match1 = true;
								break;
							}
						}
						boolean match2 = false;
						for(AbstractCodeFragment fragment2 : statementsInScope2) {
							if(allStatements2.contains(fragment2)) {
								match2 = true;
								break;
							}
						}
						if(match1 && match2) {
							return true;
						}
					}
				}
			}
		}
		for(AbstractCodeMapping mapping : mappings) {
			if(statementsInScope1.contains(mapping.getFragment1()) && statementsInScope2.contains(mapping.getFragment2())) {
				if(removedVariable.isParameter() != addedVariable.isParameter()) {
					if(addedVariable.isParameter() && operation1.getParameterNameList().contains(addedVariable.getVariableName())) {
						continue;
					}
					if(removedVariable.isParameter() && operation2.getParameterNameList().contains(removedVariable.getVariableName())) {
						continue;
					}
				}
				return true;
			}
			if(statementsInScope1.contains(mapping.getFragment1())) {
				for(Refactoring refactoring : refactorings) {
					if(refactoring instanceof ExtractVariableRefactoring) {
						ExtractVariableRefactoring ref = (ExtractVariableRefactoring)refactoring;
						boolean referenceFound = false;
						for(AbstractCodeMapping reference : ref.getReferences()) {
							if(mapping.equals(reference)) {
								referenceFound = true;
								break;
							}
						}
						boolean variableDeclarationFound = false;
						for(AbstractCodeFragment fragment : statementsInScope2) {
							if(fragment.getVariableDeclarations().contains(ref.getVariableDeclaration())) {
								variableDeclarationFound = true;
								break;
							}
						}
						if(referenceFound && variableDeclarationFound) {
							return true;
						}
					}
				}
			}
			if(statementsInScope2.contains(mapping.getFragment2())) {
				for(Refactoring refactoring : refactorings) {
					if(refactoring instanceof InlineVariableRefactoring) {
						InlineVariableRefactoring ref = (InlineVariableRefactoring)refactoring;
						boolean referenceFound = false;
						for(AbstractCodeMapping reference : ref.getReferences()) {
							if(mapping.equals(reference)) {
								referenceFound = true;
								break;
							}
						}
						boolean variableDeclarationFound = false;
						for(AbstractCodeFragment fragment : statementsInScope1) {
							if(fragment.getVariableDeclarations().contains(ref.getVariableDeclaration())) {
								variableDeclarationFound = true;
								break;
							}
						}
						if(referenceFound && variableDeclarationFound) {
							return true;
						}
					}
				}
			}
			boolean statementInScopeInsideLambda1 = statementInScopeInsideLambda(removedVariable, statementsInScope1, mapping.getFragment1());
			boolean statementInScopeInsideLambda2 = statementInScopeInsideLambda(addedVariable, statementsInScope2, mapping.getFragment2());
			if(statementInScopeInsideLambda1 && statementInScopeInsideLambda2) {
				return true;
			}
		}
		for(UMLOperationBodyMapper childMapper : childMappers) {
			for(AbstractCodeMapping mapping : childMapper.getMappings()) {
				if(mapping.getFragment1().getVariableDeclarations().contains(removedVariable) || mapping.getFragment2().getVariableDeclarations().contains(addedVariable)) {
					break;
				}
				//statementsInScope2 contains a call to an extracted method
				if(statementsInScope1.contains(mapping.getFragment1()) && containCallToOperation(statementsInScope2, childMapper.getContainer2(), this.operation2)) {
					return true;
				}
				//statementsInScope1 contains a call to an inlined method
				if(statementsInScope2.contains(mapping.getFragment2()) && containCallToOperation(statementsInScope1, childMapper.getContainer1(), this.operation1)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean containCallToOperation(Set<AbstractCodeFragment> statementsInScope, VariableDeclarationContainer calledOperation, VariableDeclarationContainer callerOperation) {
		for(AbstractCodeFragment statement : statementsInScope) {
			for(AbstractCall invocation : statement.getMethodInvocations()) {
				if(invocation.matchesOperation(calledOperation, callerOperation, classDiff, modelDiff)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean statementInScopeInsideLambda(VariableDeclaration variable,
			Set<AbstractCodeFragment> statementsInScope, AbstractCodeFragment fragment) {
		List<LambdaExpressionObject> lambdas = fragment.getLambdas();
		if(lambdas.size() > 0) {
			for(LambdaExpressionObject lambda : lambdas) {
				OperationBody lambdaBody = lambda.getBody();
				if(lambdaBody != null && lambdaBody.getAllVariableDeclarations().contains(variable)) {
					List<AbstractStatement> statements = lambdaBody.getCompositeStatement().getStatements();
					if(statements.containsAll(statementsInScope)) {
						return true;
					}
					//List<AbstractCodeFragment> allStatements = new ArrayList<>();
					//allStatements.addAll(lambdaBody.getCompositeStatement().getInnerNodes());
					//allStatements.addAll(lambdaBody.getCompositeStatement().getLeaves());
					//if(allStatements.containsAll(statementsInScope)) {
					//	return true;
					//}
				}
			}
		}
		return false;
	}

	private boolean callsExtractedMethod(VariableDeclaration addedVariable) {
		AbstractExpression initializer = addedVariable.getInitializer();
		if(initializer != null) {
			AbstractCall invocation = initializer.invocationCoveringEntireFragment();
			if(invocation != null) {
				for(UMLOperationBodyMapper childMapper : childMappers) {
					if(invocation.matchesOperation(childMapper.getContainer2(), operation2, classDiff, modelDiff)) {
						return true;
					}
				}
			}
			TernaryOperatorExpression ternary = initializer.ternaryOperatorCoveringEntireFragment();
			if(ternary != null) {
				invocation = ternary.getThenExpression().invocationCoveringEntireFragment();
				if(invocation != null) {
					for(UMLOperationBodyMapper childMapper : childMappers) {
						if(invocation.matchesOperation(childMapper.getContainer2(), operation2, classDiff, modelDiff)) {
							return true;
						}
					}
				}
				invocation = ternary.getElseExpression().invocationCoveringEntireFragment();
				if(invocation != null) {
					for(UMLOperationBodyMapper childMapper : childMappers) {
						if(invocation.matchesOperation(childMapper.getContainer2(), operation2, classDiff, modelDiff)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private boolean callsInlinedMethod(VariableDeclaration removedVariable) {
		AbstractExpression initializer = removedVariable.getInitializer();
		if(initializer != null) {
			AbstractCall invocation = initializer.invocationCoveringEntireFragment();
			if(invocation != null) {
				for(UMLOperationBodyMapper childMapper : childMappers) {
					if(invocation.matchesOperation(childMapper.getContainer1(), operation1, classDiff, modelDiff)) {
						return true;
					}
				}
			}
			TernaryOperatorExpression ternary = initializer.ternaryOperatorCoveringEntireFragment();
			if(ternary != null) {
				invocation = ternary.getThenExpression().invocationCoveringEntireFragment();
				if(invocation != null) {
					for(UMLOperationBodyMapper childMapper : childMappers) {
						if(invocation.matchesOperation(childMapper.getContainer1(), operation1, classDiff, modelDiff)) {
							return true;
						}
					}
				}
				invocation = ternary.getElseExpression().invocationCoveringEntireFragment();
				if(invocation != null) {
					for(UMLOperationBodyMapper childMapper : childMappers) {
						if(invocation.matchesOperation(childMapper.getContainer1(), operation1, classDiff, modelDiff)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private void findTypeChanges() {
		for(AbstractCodeMapping mapping : mappings) {
			for(Replacement r : mapping.getReplacements()) {
				if(r.getType().equals(ReplacementType.TYPE)) {
					if(r.getBefore().contains("<") && r.getBefore().contains(">") &&
							!r.getBefore().contains("<>") &&
							r.getAfter().contains("<>")) {
						AbstractCall matchedCreation1 = null;
						for(AbstractCall creation1 : mapping.getFragment1().getCreations()) {
							if(creation1.actualString().contains(r.getBefore())) {
								matchedCreation1 = creation1;
								break;
							}
						}
						AbstractCall matchedCreation2 = null;
						for(AbstractCall creation2 : mapping.getFragment2().getCreations()) {
							if(creation2.actualString().contains(r.getAfter())) {
								matchedCreation2 = creation2;
								break;
							}
						}
						if(matchedCreation1 != null && matchedCreation2 != null) {
							ReplaceGenericWithDiamondRefactoring refactoring =
									new ReplaceGenericWithDiamondRefactoring(mapping.getFragment1(), mapping.getFragment2(), matchedCreation1, matchedCreation2, operation1, operation2);
							refactorings.add(refactoring);
						}
					}
				}
			}
			AbstractCodeFragment fragment1 = mapping.getFragment1();
			AbstractCodeFragment fragment2 = mapping.getFragment2();
			List<VariableDeclaration> declarations1 = fragment1.getVariableDeclarations();
			List<VariableDeclaration> declarations2 = fragment2.getVariableDeclarations();
			if(declarations1.size() == declarations2.size()) {
				for(int i=0; i<declarations1.size(); i++) {
					VariableDeclaration declaration1 = declarations1.get(i);
					VariableDeclaration declaration2 = declarations2.get(i);
					if(declaration1.getVariableName().equals(declaration2.getVariableName())) {
						if(equalType(declaration2, declaration1) && declaration1.equalQualifiedType(declaration2)) {
							Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(declaration1, declaration2, mappings);
							removedVariables.remove(declaration1);
							addedVariables.remove(declaration2);
							matchedVariables.add(Pair.of(declaration1, declaration2));
							getVariableRefactorings(declaration1, declaration2, mapping.getOperation1(), mapping.getOperation2(), variableReferences, null);
						}
						else if(!containsVariableDeclarationWithSameNameAndType(declaration1, declarations2) &&
								!containsVariableDeclarationWithSameNameAndType(declaration2, declarations1)) {
							Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(declaration1, declaration2, mappings);
							removedVariables.remove(declaration1);
							addedVariables.remove(declaration2);
							matchedVariables.add(Pair.of(declaration1, declaration2));
							getVariableRefactorings(declaration1, declaration2, mapping.getOperation1(), mapping.getOperation2(), variableReferences, null);
						}
					}
				}
			}
			else if(declarations1.size() > 0 && declarations2.size() > 0) {
				VariableDeclaration declaration1 = declarations1.get(0);
				VariableDeclaration declaration2 = declarations2.get(0);
				if(declaration1.getVariableName().equals(declaration2.getVariableName())) {
					if(equalType(declaration2, declaration1) && declaration1.equalQualifiedType(declaration2)) {
						Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(declaration1, declaration2, mappings);
						removedVariables.remove(declaration1);
						addedVariables.remove(declaration2);
						matchedVariables.add(Pair.of(declaration1, declaration2));
						getVariableRefactorings(declaration1, declaration2, mapping.getOperation1(), mapping.getOperation2(), variableReferences, null);
					}
					else if(!containsVariableDeclarationWithSameNameAndType(declaration1, declarations2) &&
							!containsVariableDeclarationWithSameNameAndType(declaration2, declarations1)) {
						Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(declaration1, declaration2, mappings);
						removedVariables.remove(declaration1);
						addedVariables.remove(declaration2);
						matchedVariables.add(Pair.of(declaration1, declaration2));
						getVariableRefactorings(declaration1, declaration2, mapping.getOperation1(), mapping.getOperation2(), variableReferences, null);
					}
				}
			}
		}
	}

	private boolean containsVariableDeclarationWithSameNameAndType(VariableDeclaration declaration, List<VariableDeclaration> declarations) {
		for(VariableDeclaration d : declarations) {
			if(d.getVariableName().equals(declaration.getVariableName()) && equalType(declaration, d) && d.equalQualifiedType(declaration)) {
				return true;
			}
		}
		return false;
	}

	private void findAttributeExtractions() throws RefactoringMinerTimedOutException {
		//the code extracted and moved to an added class, i.e., a new Python module, has no class diff, so the class diff of the source operation is used
		UMLAbstractClassDiff classDiff = this.classDiff != null ? this.classDiff : (modelDiff != null ? modelDiff.getUMLClassDiff(operation1.getClassName()) : null);
		if(classDiff != null) {
			List<UMLAttribute> addedAttributes = new ArrayList<>();
			addedAttributes.addAll(classDiff.getAddedAttributes());
			List<UMLAttribute> removedAttributes = new ArrayList<>();
			removedAttributes.addAll(classDiff.getRemovedAttributes());
			
			Map<String, List<UMLAttribute>> attributesInAddedClasses = new LinkedHashMap<>();
			Map<String, List<UMLAttribute>> attributesInRemovedClasses = new LinkedHashMap<>();
			if(modelDiff != null) {
				for(UMLAbstractClassDiff otherClassDiff : modelDiff.getCommonClassDiffList()) {
					if(!otherClassDiff.equals(classDiff)) {
						addedAttributes.addAll(otherClassDiff.getAddedAttributes());
						removedAttributes.addAll(otherClassDiff.getRemovedAttributes());
					}
				}
				for(UMLClass addedClass : modelDiff.getAddedClasses()) {
					addedAttributes.addAll(addedClass.getAttributes());
					attributesInAddedClasses.put(addedClass.getName(), addedClass.getAttributes());
				}
				for(UMLClass removedClass : modelDiff.getRemovedClasses()) {
					removedAttributes.addAll(removedClass.getAttributes());
					attributesInRemovedClasses.put(removedClass.getName(), removedClass.getAttributes());
				}
			}
			for(AbstractCodeFragment fragment1 : mapper.getNonMappedLeavesT1()) {
				for(VariableDeclaration declaration1 : fragment1.getVariableDeclarations()) {
					for(UMLAttribute addedAttribute : addedAttributes) {
						VariableDeclaration declaration2 = addedAttribute.getVariableDeclaration();
						if(declaration1.getVariableName().equals(declaration2.getVariableName()) && equalType(declaration2, declaration1)) {
							Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(declaration1, declaration2, mappings);
							if(variableReferences.size() > 0) {
								RenameVariableRefactoring refactoring = new RenameVariableRefactoring(declaration1, declaration2, operation1, operation2, variableReferences, insideExtractedOrInlinedMethod);
								refactorings.add(refactoring);
								break;
							}
						}
					}
				}
			}
			if(mapper.getParentMapper() != null) {
				for(AbstractCodeFragment fragment1 : mapper.getParentMapper().getNonMappedLeavesT1()) {
					for(VariableDeclaration declaration1 : fragment1.getVariableDeclarations()) {
						for(UMLAttribute addedAttribute : addedAttributes) {
							VariableDeclaration declaration2 = addedAttribute.getVariableDeclaration();
							if(declaration1.getVariableName().equals(declaration2.getVariableName()) && equalType(declaration2, declaration1)) {
								Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(declaration1, declaration2, mappings);
								if(variableReferences.size() > 0) {
									RenameVariableRefactoring refactoring = new RenameVariableRefactoring(declaration1, declaration2, operation1, operation2, variableReferences, insideExtractedOrInlinedMethod);
									refactorings.add(refactoring);
									break;
								}
							}
						}
					}
				}
			}
			for(AbstractCodeFragment fragment2 : mapper.getNonMappedLeavesT2()) {
				for(VariableDeclaration declaration2 : fragment2.getVariableDeclarations()) {
					for(UMLAttribute removedAttribute : removedAttributes) {
						VariableDeclaration declaration1 = removedAttribute.getVariableDeclaration();
						if(declaration1.getVariableName().equals(declaration2.getVariableName()) && equalType(declaration2, declaration1)) {
							Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(declaration1, declaration2, mappings);
							if(variableReferences.size() > 0) {
								RenameVariableRefactoring refactoring = new RenameVariableRefactoring(declaration1, declaration2, operation1, operation2, variableReferences, insideExtractedOrInlinedMethod);
								refactorings.add(refactoring);
								break;
							}
						}
					}
				}
			}
			if(mapper.getParentMapper() != null) {
				for(AbstractCodeFragment fragment2 : mapper.getParentMapper().getNonMappedLeavesT2()) {
					for(VariableDeclaration declaration2 : fragment2.getVariableDeclarations()) {
						for(UMLAttribute removedAttribute : removedAttributes) {
							VariableDeclaration declaration1 = removedAttribute.getVariableDeclaration();
							if(declaration1.getVariableName().equals(declaration2.getVariableName()) && equalType(declaration2, declaration1)) {
								Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(declaration1, declaration2, mappings);
								if(variableReferences.size() > 0) {
									RenameVariableRefactoring refactoring = new RenameVariableRefactoring(declaration1, declaration2, operation1, operation2, variableReferences, insideExtractedOrInlinedMethod);
									refactorings.add(refactoring);
									break;
								}
							}
						}
					}
				}
			}
			Set<AbstractCodeMapping> mappingsToBeRemoved = new LinkedHashSet<>();
			for(AbstractCodeMapping mapping : mappings) {
				for(Replacement replacement : mapping.getReplacements()) {
					String argumentBefore = null;
					String argumentAfter = null;
					if(replacement instanceof MethodInvocationReplacement) {
						MethodInvocationReplacement r = (MethodInvocationReplacement)replacement;
						AbstractCall beforeCall = r.getInvokedOperationBefore();
						AbstractCall afterCall = r.getInvokedOperationAfter();
						//the arguments are paired by position also in a renamed call, i.e., .replace(/\s+/g, ' ') -> .replaceAll(WHITESPACE_PATTERN, ' ') in a call chain,
						//and the added attribute must be initialized with the replaced argument
						if(beforeCall.arguments().size() == afterCall.arguments().size()) {
							for(int i=0; i<beforeCall.arguments().size(); i++) {
								String arg1 = beforeCall.arguments().get(i);
								String arg2 = afterCall.arguments().get(i);
								if(!arg1.equals(arg2)) {
									argumentBefore = arg1;
									argumentAfter = arg2;
									break;
								}
							}
						}
					}
					else if(replacement.getType().equals(ReplacementType.CLASS_INSTANCE_CREATION)) {
						AbstractCall beforeCall = null;
						for(AbstractCall creation1 : mapping.getFragment1().getCreations()) {
							int argMatch = 0;
							for(String arg : creation1.arguments()) {
								if(replacement.getBefore().contains(arg)) {
									argMatch++;
								}
							}
							if(argMatch == creation1.arguments().size() && replacement.getBefore().contains(creation1.getName())) {
								beforeCall = creation1;
								break;
							}
						}
						AbstractCall afterCall = null;
						for(AbstractCall creation2 : mapping.getFragment2().getCreations()) {
							int argMatch = 0;
							for(String arg : creation2.arguments()) {
								if(replacement.getAfter().contains(arg)) {
									argMatch++;
								}
							}
							if(argMatch == creation2.arguments().size() && replacement.getAfter().contains(creation2.getName())) {
								afterCall = creation2;
								break;
							}
						}
						if(beforeCall != null && afterCall != null && beforeCall.identicalName(afterCall) && beforeCall.arguments().size() == afterCall.arguments().size()) {
							for(int i=0; i<beforeCall.arguments().size(); i++) {
								String arg1 = beforeCall.arguments().get(i);
								String arg2 = afterCall.arguments().get(i);
								if(!arg1.equals(arg2)) {
									argumentBefore = arg1;
									argumentAfter = arg2;
									break;
								}
							}
						}
					}
					if(replacement.involvesVariable() || argumentBefore != null) {
						String after = argumentAfter != null ? argumentAfter : replacement.getAfter();
						String before = argumentBefore != null ? argumentBefore : replacement.getBefore();
						for(UMLAttribute addedAttribute : addedAttributes) {
							VariableDeclaration declaration2 = addedAttribute.getVariableDeclaration();
							boolean attributeReplacesExpression = addedAttribute.getName().equals(after) || after.equals(addedAttribute.getNonQualifiedClassName() + "." + addedAttribute.getName());
							LeafExpression extractedPrefix = attributeReplacesExpression ? null : extractedPrefixOfStringLiteral(addedAttribute, after, before);
							if(attributeReplacesExpression || extractedPrefix != null) {
								boolean attributeInAddedClass = attributesInAddedClasses.containsKey(addedAttribute.getClassName()) && attributesInAddedClasses.get(addedAttribute.getClassName()).contains(addedAttribute);							
								LeafExpression leafExpression = extractedPrefix != null ? extractedPrefix : extractInlineCondition(declaration2, replacement, before, attributeInAddedClass);
								if(leafExpression != null && !classDiff.getOriginalClass().importsType(after) && !parameterNameList2.contains(after)) {
									UMLAbstractClass nextClass = modelDiff !=  null ? modelDiff.findClassInChildModel(addedAttribute.getClassName()) : classDiff.getNextClass();
									ExtractAttributeRefactoring refactoring = new ExtractAttributeRefactoring(addedAttribute, classDiff.getOriginalClass(), nextClass, insideExtractedOrInlinedMethod);
									if(refactorings.contains(refactoring)) {
										Iterator<Refactoring> it = refactorings.iterator();
										while(it.hasNext()) {
											Refactoring ref = it.next();
											if(ref.equals(refactoring)) {
												List<Refactoring> anonymousClassDiffRefactorings = ((ExtractAttributeRefactoring)ref).addReference(mapping, classDiff, modelDiff);
												refactorings.addAll(anonymousClassDiffRefactorings);
												List<LeafExpression> subExpressions = mapping.getFragment1().findExpression(before);
												for(LeafExpression subExpression : subExpressions) {
													LeafMapping leafMapping = new LeafMapping(subExpression, leafExpression, operation1, operation2);
													((ExtractAttributeRefactoring)ref).addSubExpressionMapping(leafMapping);
												}
												break;
											}
										}
									}
									else {
										List<Refactoring> anonymousClassDiffRefactorings = refactoring.addReference(mapping, classDiff, modelDiff);
										refactorings.add(refactoring);
										refactorings.addAll(anonymousClassDiffRefactorings);
										List<LeafExpression> subExpressions = mapping.getFragment1().findExpression(before);
										for(LeafExpression subExpression : subExpressions) {
											LeafMapping leafMapping = new LeafMapping(subExpression, leafExpression, operation1, operation2);
											refactoring.addSubExpressionMapping(leafMapping);
										}
									}
								}
							}
							else {
								for(VariableDeclaration declaration1 : mapping.getFragment1().getVariableDeclarations()) {
									if(declaration1.getVariableName().equals(declaration2.getVariableName()) && equalType(declaration2, declaration1)) {
										Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(declaration1, declaration2, mappings);
										if(variableReferences.size() > 0 && mapping.getFragment2().getVariableDeclaration(declaration1.getVariableName()) == null) {
											RenameVariableRefactoring refactoring = new RenameVariableRefactoring(declaration1, declaration2, operation1, operation2, variableReferences, insideExtractedOrInlinedMethod);
											refactorings.add(refactoring);
											mappingsToBeRemoved.add(mapping);
											break;
										}
									}
								}
							}
						}
						for(UMLAttribute removedAttribute : removedAttributes) {
							VariableDeclaration declaration1 = removedAttribute.getVariableDeclaration();
							if(removedAttribute.getName().equals(before)) {
								boolean attributeInRemovedClass = attributesInRemovedClasses.containsKey(removedAttribute.getClassName()) && attributesInRemovedClasses.get(removedAttribute.getClassName()).contains(removedAttribute);
								LeafExpression leafExpression = extractInlineCondition(declaration1, replacement, after, attributeInRemovedClass);
								if(leafExpression != null && !classDiff.getNextClass().importsType(before) && !parameterNameList1.contains(before)) {
									UMLAbstractClass originalClass = modelDiff !=  null ? modelDiff.findClassInParentModel(removedAttribute.getClassName()) : classDiff.getOriginalClass();
									InlineAttributeRefactoring refactoring = new InlineAttributeRefactoring(removedAttribute, originalClass, classDiff.getNextClass(), insideExtractedOrInlinedMethod);
									if(refactorings.contains(refactoring)) {
										Iterator<Refactoring> it = refactorings.iterator();
										while(it.hasNext()) {
											Refactoring ref = it.next();
											if(ref.equals(refactoring)) {
												((InlineAttributeRefactoring)ref).addReference(mapping);
												List<LeafExpression> subExpressions = mapping.getFragment2().findExpression(after);
												for(LeafExpression subExpression : subExpressions) {
													LeafMapping leafMapping = new LeafMapping(leafExpression, subExpression, operation1, operation2);
													((InlineAttributeRefactoring)ref).addSubExpressionMapping(leafMapping);
												}
												break;
											}
										}
									}
									else {
										refactoring.addReference(mapping);
										List<LeafExpression> subExpressions = mapping.getFragment2().findExpression(after);
										for(LeafExpression subExpression : subExpressions) {
											LeafMapping leafMapping = new LeafMapping(leafExpression, subExpression, operation1, operation2);
											refactoring.addSubExpressionMapping(leafMapping);
										}
										refactorings.add(refactoring);
									}
									//the reference is to one attribute, the one of the class first, and not also to a same-named attribute removed from another class,
									//i.e., Eye of EyeState replaced by eyeType in the EyeState constructor, and not the Eye of EyeExpressionState
									break;
								}
							}
							else {
								for(VariableDeclaration declaration2 : mapping.getFragment2().getVariableDeclarations()) {
									if(declaration1.getVariableName().equals(declaration2.getVariableName()) && equalType(declaration2, declaration1)) {
										Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(declaration1, declaration2, mappings);
										if(variableReferences.size() > 0 && mapping.getFragment1().getVariableDeclaration(declaration2.getVariableName()) == null) {
											RenameVariableRefactoring refactoring = new RenameVariableRefactoring(declaration1, declaration2, operation1, operation2, variableReferences, insideExtractedOrInlinedMethod);
											refactorings.add(refactoring);
											mappingsToBeRemoved.add(mapping);
											break;
										}
									}
								}
							}
						}
					}
				}
			}
			for(AbstractCodeMapping mapping : mappingsToBeRemoved) {
				mapper.removeMapping(mapping);
			}
		}
	}

	//the string literal replaced with a variable, whose initializer concatenates the added attribute with the rest of the literal, i.e., """SELECT ... FOR UPDATE OF r""" -> query,
	//where query = _ACTIVE_REPOSITORY_SQL + (" FOR UPDATE OF r" if lock else "") and _ACTIVE_REPOSITORY_SQL = """SELECT ...""", ignoring the line breaks and indentation of the literals
	private LeafExpression extractedPrefixOfStringLiteral(UMLAttribute addedAttribute, String variableName, String stringLiteral) {
		VariableDeclaration attributeDeclaration = addedAttribute.getVariableDeclaration();
		if(!isStringLiteral(stringLiteral) || attributeDeclaration == null || attributeDeclaration.getInitializer() == null)
			return null;
		String attributeLiteral = attributeDeclaration.getInitializer().getString();
		VariableDeclaration variableDeclaration = operation2.getVariableDeclaration(variableName);
		if(!isStringLiteral(attributeLiteral) || variableDeclaration == null || variableDeclaration.getInitializer() == null)
			return null;
		String initializer = variableDeclaration.getInitializer().getString();
		if(!initializer.startsWith(addedAttribute.getName()) || !initializer.substring(addedAttribute.getName().length()).trim().startsWith("+"))
			return null;
		String literal = normalizedContent(stringLiteral);
		String prefix = normalizedContent(attributeLiteral);
		if(prefix.isEmpty() || literal.length() <= prefix.length() || !literal.startsWith(prefix))
			return null;
		String suffix = literal.substring(prefix.length()).trim();
		for(LeafExpression suffixLiteral : variableDeclaration.getInitializer().getStringLiterals()) {
			if(normalizedContent(suffixLiteral.getString()).equals(suffix)) {
				List<LeafExpression> subExpressions = attributeDeclaration.getInitializer().findExpression(attributeLiteral);
				return subExpressions.isEmpty() ? null : subExpressions.get(0);
			}
		}
		return null;
	}

	private static boolean isStringLiteral(String s) {
		return s.length() > 1 && s.startsWith("\"") && s.endsWith("\"");
	}

	private static String normalizedContent(String stringLiteral) {
		return stringLiteral.substring(1, stringLiteral.length() - 1).replaceAll("\\s+", " ").trim();
	}

	private LeafExpression extractInlineCondition(VariableDeclaration variableDeclaration, Replacement replacement, String replacementAsString, boolean attributeInAddedOrRemovedClass) {
		if(variableDeclaration.getInitializer() != null) {
			if(variableDeclaration.getInitializer().getString().equals(replacementAsString)) {
				List<LeafExpression> subExpressions = variableDeclaration.getInitializer().findExpression(replacementAsString);
				if(subExpressions.size() > 0) {
					return subExpressions.get(0);
				}
			}
			//check for string concatenation with "."
			if(replacementAsString.startsWith("\"") && replacementAsString.endsWith("\"") &&
					variableDeclaration.getInitializer().getString().startsWith("\"") &&
					variableDeclaration.getInitializer().getString().endsWith("\"")) {
				String replacementAsStringWithoutDoubleQuotes = replacementAsString.substring(1, replacementAsString.length()-1);
				String initializerWithoutDoubleQuotes = variableDeclaration.getInitializer().getString().substring(1, variableDeclaration.getInitializer().getString().length()-1);
				if(replacementAsStringWithoutDoubleQuotes.equals(initializerWithoutDoubleQuotes + ".")) {
					List<LeafExpression> subExpressions = variableDeclaration.getInitializer().findExpression(variableDeclaration.getInitializer().getString());
					if(subExpressions.size() > 0) {
						return subExpressions.get(0);
					}
				}
				//the replaced literal is extracted with additions around it, i.e., "[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+" -> REPOSITORY_NAME_PATTERN = "^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$"
				String literal = normalizedContent(replacementAsString);
				if(!literal.isEmpty() && normalizedContent(variableDeclaration.getInitializer().getString()).contains(literal)) {
					List<LeafExpression> subExpressions = variableDeclaration.getInitializer().findExpression(variableDeclaration.getInitializer().getString());
					if(subExpressions.size() > 0) {
						return subExpressions.get(0);
					}
				}
			}
			if(!attributeInAddedOrRemovedClass && replacement instanceof VariableReplacementWithMethodInvocation) {
				VariableReplacementWithMethodInvocation r = (VariableReplacementWithMethodInvocation)replacement;
				for(AbstractCall call : variableDeclaration.getInitializer().getMethodInvocations()) {
					if(call.identicalName(r.getInvokedOperation())) {
						return call.asLeafExpression();
					}
				}
			}
		}
		else if(classDiff != null) {
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				boolean process = false;
				if(mapper.involvesSetUpMethods() || mapper.involvesTearDownMethods()) {
					process = true;
				}
				else if(mapper.getContainer1().isConstructor() && mapper.getContainer2().isConstructor()) {
					process = true;
				}
				if(process) {
					for(AbstractCodeFragment f1 : mapper.getNonMappedLeavesT1()) {
						if(f1.getString().startsWith(variableDeclaration.getVariableName() + LANG1.ASSIGNMENT) ||
								f1.getString().startsWith(LANG1.THIS_DOT + variableDeclaration.getVariableName() + LANG1.ASSIGNMENT)) {
							String rightHandSide = null;
							if(f1.getString().endsWith(LANG1.STATEMENT_TERMINATION)) {
								rightHandSide = f1.getString().substring(f1.getString().indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length(), f1.getString().length()-LANG1.STATEMENT_TERMINATION.length());
							}
							else {
								rightHandSide = f1.getString().substring(f1.getString().indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length(), f1.getString().length());
							}
							if(rightHandSide.equals(replacementAsString)) {
								List<LeafExpression> subExpressions = f1.findExpression(replacementAsString);
								if(subExpressions.size() > 0) {
									return subExpressions.get(0);
								}
							}
						}
					}
					for(AbstractCodeFragment f2 : mapper.getNonMappedLeavesT2()) {
						if(f2.getString().startsWith(variableDeclaration.getVariableName() + LANG2.ASSIGNMENT) ||
								f2.getString().startsWith(LANG2.THIS_DOT + variableDeclaration.getVariableName() + LANG2.ASSIGNMENT)) {
							String rightHandSide = null;
							if(f2.getString().endsWith(LANG2.STATEMENT_TERMINATION)) {
								rightHandSide = f2.getString().substring(f2.getString().indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), f2.getString().length()-LANG2.STATEMENT_TERMINATION.length());
							}
							else {
								rightHandSide = f2.getString().substring(f2.getString().indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), f2.getString().length());
							}
							if(rightHandSide.equals(replacementAsString)) {
								List<LeafExpression> subExpressions = f2.findExpression(replacementAsString);
								if(subExpressions.size() > 0) {
									return subExpressions.get(0);
								}
							}
						}
					}
				}
			}
		}
		return null;
	}
	public Set<RenameVariableRefactoring> getVariableRenames() {
		return variableRenames;
	}

	public Set<MergeVariableRefactoring> getVariableMerges() {
		return variableMerges;
	}

	public Set<SplitVariableRefactoring> getVariableSplits() {
		return variableSplits;
	}

	public Set<Pair<VariableDeclaration, VariableDeclaration>> getMatchedVariables() {
		return matchedVariables;
	}

	public Set<Pair<VariableDeclaration, VariableDeclaration>> getMovedVariables() {
		return movedVariables;
	}

	public Set<VariableDeclaration> getRemovedVariables() {
		return removedVariables;
	}

	public Set<VariableDeclaration> getRemovedVariablesStoringTheReturnOfInlinedMethod() {
		return removedVariablesStoringTheReturnOfInlinedMethod;
	}

	public Set<VariableDeclaration> getAddedVariables() {
		return addedVariables;
	}

	public Set<VariableDeclaration> getAddedVariablesStoringTheReturnOfExtractedMethod() {
		return addedVariablesStoringTheReturnOfExtractedMethod;
	}

	public Set<CandidateAttributeRefactoring> getCandidateAttributeRenames() {
		return candidateAttributeRenames;
	}

	public Set<CandidateMergeVariableRefactoring> getCandidateAttributeMerges() {
		return candidateAttributeMerges;
	}

	public Set<CandidateSplitVariableRefactoring> getCandidateAttributeSplits() {
		return candidateAttributeSplits;
	}

	private void findVariableSplits() {
		Map<SplitVariableReplacement, Set<AbstractCodeMapping>> splitMap = new LinkedHashMap<SplitVariableReplacement, Set<AbstractCodeMapping>>();
		Map<String, Map<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>>> variableInvocationExpressionMap = new LinkedHashMap<String, Map<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>>>();
		for(AbstractCodeMapping mapping : mappings) {
			for(Replacement replacement : mapping.getReplacements()) {
				if(replacement instanceof SplitVariableReplacement) {
					SplitVariableReplacement split = (SplitVariableReplacement)replacement;
					Set<String> splitVariables = split.getSplitVariables();
					int splitVariablesAppearingAsParametersInBothMethods = 0;
					for(String variable : splitVariables) {
						if(parameterNameList1.contains(variable) && parameterNameList2.contains(variable)) {
							splitVariablesAppearingAsParametersInBothMethods++;
						}
					}
					//check if a variable remains with the same initializer
					boolean variableRenamedWithSameInitializer = false;
					for(AbstractCodeMapping m : mappings) {
						VariableDeclaration v1 = m.getFragment1().getVariableDeclaration(replacement.getBefore());
						//the declaration of a split variable, which may not be the first one of a statement declaring several variables
						VariableDeclaration v2 = null;
						for(VariableDeclaration declaration : m.getFragment2().getVariableDeclarations()) {
							if(splitVariables.contains(declaration.getVariableName())) {
								v2 = declaration;
								break;
							}
						}
						if(v1 != null && v2 != null) {
							if(v1.getInitializer() != null && v2.getInitializer() != null) {
								if(v1.getInitializer().getString().equals(v2.getInitializer().getString()) && !ReplacementUtil.isDefaultValue(v1.getInitializer().getString(), LANG1)) {
									variableRenamedWithSameInitializer = true;
									break;
								}
							}
						}
					}
					if(splitVariables.size() != splitVariablesAppearingAsParametersInBothMethods && !variableRenamedWithSameInitializer) {
						if(splitMap.containsKey(split)) {
							splitMap.get(split).add(mapping);
						}
						else {
							Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
							mappings.add(mapping);
							splitMap.put(split, mappings);
						}
					}
				}
				else if(replacement instanceof VariableReplacementWithMethodInvocation) {
					VariableReplacementWithMethodInvocation variableReplacement = (VariableReplacementWithMethodInvocation)replacement;
					processVariableReplacementWithMethodInvocation(variableReplacement, mapping, variableInvocationExpressionMap, Direction.INVOCATION_TO_VARIABLE);
				}
				else if(replacement.getType().equals(ReplacementType.VARIABLE_NAME)) {
					for(AbstractCodeFragment statement : nonMappedLeavesT1) {
						VariableDeclaration variableDeclaration = statement.getVariableDeclaration(replacement.getBefore());
						if(variableDeclaration != null) {
							AbstractExpression initializer = variableDeclaration.getInitializer();
							if(initializer != null) {
								AbstractCall invocation = initializer.invocationCoveringEntireFragment();
								if(invocation != null) {
									VariableReplacementWithMethodInvocation variableReplacement = new VariableReplacementWithMethodInvocation(initializer.getString(), replacement.getAfter(), invocation, Direction.INVOCATION_TO_VARIABLE);
									processVariableReplacementWithMethodInvocation(variableReplacement, mapping, variableInvocationExpressionMap, Direction.INVOCATION_TO_VARIABLE);
								}
							}
						}
					}
				}
				else if(replacement instanceof MethodInvocationReplacement) {
					MethodInvocationReplacement invocationReplacement = (MethodInvocationReplacement)replacement;
					AbstractCall invocationBefore = invocationReplacement.getInvokedOperationBefore();
					AbstractCall invocationAfter = invocationReplacement.getInvokedOperationAfter();
					if(invocationBefore.identicalName(invocationAfter) && invocationBefore.identicalExpression(invocationAfter) && !invocationBefore.equalArguments(invocationAfter) &&
							!invocationBefore.getName().equals("of")) { // calls like List.of() or Option.of() are likely to have added argument without split
						Set<String> argumentIntersection = new LinkedHashSet<String>(invocationBefore.arguments());
						argumentIntersection.retainAll(invocationAfter.arguments());
						Set<String> arguments1WithoutCommon = new LinkedHashSet<String>(invocationBefore.arguments());
						arguments1WithoutCommon.removeAll(argumentIntersection);
						Set<String> arguments2WithoutCommon = new LinkedHashSet<String>(invocationAfter.arguments());
						arguments2WithoutCommon.removeAll(argumentIntersection);
						if(arguments2WithoutCommon.size() > arguments1WithoutCommon.size() && arguments1WithoutCommon.size() == 1) {
							SplitVariableReplacement split = new SplitVariableReplacement(arguments1WithoutCommon.iterator().next(), arguments2WithoutCommon);
							if(splitMap.containsKey(split)) {
								splitMap.get(split).add(mapping);
							}
							else {
								Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
								mappings.add(mapping);
								splitMap.put(split, mappings);
							}
						}
					}
				}
			}
		}
		Map<String, Set<VariableDeclaration>> arrayAccessMap = new LinkedHashMap<>();
		for(AbstractCodeFragment statement : nonMappedLeavesT1) {
			for(String parameterName : parameterNameList2) {
				VariableDeclaration variableDeclaration = statement.getVariableDeclaration(parameterName);
				if(variableDeclaration != null) {
					AbstractExpression initializer = variableDeclaration.getInitializer();
					if(initializer != null) {
						AbstractCall invocation = initializer.invocationCoveringEntireFragment();
						if(invocation != null) {
							String expression = invocation.getExpression();
							if(expression != null) {
								VariableReplacementWithMethodInvocation variableReplacement = new VariableReplacementWithMethodInvocation(initializer.getString(), parameterName, invocation, Direction.INVOCATION_TO_VARIABLE);
								processVariableReplacementWithMethodInvocation(variableReplacement, null, variableInvocationExpressionMap, Direction.INVOCATION_TO_VARIABLE);
							}
						}
						LeafExpression arrayAccess = initializer.arrayAccessCoveringEntireFragment();
						if(arrayAccess != null && initializer.getStringLiterals().size() > 0 && initializer.getVariables().size() > 0 &&
								arrayAccess.getString().startsWith(initializer.getVariables().get(0).getString() + "[")) {
							String arrayName = initializer.getVariables().get(0).getString();
							if(arrayAccessMap.containsKey(arrayName)) {
								arrayAccessMap.get(arrayName).add(variableDeclaration);
							}
							else {
								Set<VariableDeclaration> set = new LinkedHashSet<>();
								set.add(variableDeclaration);
								arrayAccessMap.put(arrayName, set);
							}
						}
					}
				}
			}
		}
		for(String key : variableInvocationExpressionMap.keySet()) {
			Map<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>> map = variableInvocationExpressionMap.get(key);
			Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
			Set<String> splitVariables = new LinkedHashSet<String>();
			for(VariableReplacementWithMethodInvocation replacement : map.keySet()) {
				if(!PrefixSuffixUtils.normalize(key, LANG1).equals(PrefixSuffixUtils.normalize(replacement.getAfter(), LANG2)) &&
						!PrefixSuffixUtils.normalize(key, LANG2).equals(PrefixSuffixUtils.normalize(replacement.getAfter(), LANG2))) {
					splitVariables.add(replacement.getAfter());
					mappings.addAll(map.get(replacement));
				}
			}
			if(splitVariables.size() > 0) {
				SplitVariableReplacement split = new SplitVariableReplacement(key, splitVariables);
				splitMap.put(split, mappings);
			}
		}
		for(String key : arrayAccessMap.keySet()) {
			Set<VariableDeclaration> variableDeclarations = arrayAccessMap.get(key);
			Set<String> splitVariables = new LinkedHashSet<String>();
			for(VariableDeclaration vd : variableDeclarations) {
				if(!PrefixSuffixUtils.normalize(key, LANG1).equals(PrefixSuffixUtils.normalize(vd.getVariableName(), LANG1))) {
					splitVariables.add(vd.getVariableName());
				}
			}
			if(splitVariables.size() > 0) {
				SplitVariableReplacement split = new SplitVariableReplacement(key, splitVariables);
				splitMap.put(split, Collections.emptySet());
			}
		}
		for(SplitVariableReplacement split : splitMap.keySet()) {
			Set<VariableDeclaration> splitVariables = new LinkedHashSet<VariableDeclaration>();
			Set<VariableDeclarationContainer> splitVariableOperations = new LinkedHashSet<VariableDeclarationContainer>();
			for(String variableName : split.getSplitVariables()) {
				SimpleEntry<VariableDeclaration,VariableDeclarationContainer> declaration = getVariableDeclaration2(split, variableName);
				if(declaration != null) {
					splitVariables.add(declaration.getKey());
					splitVariableOperations.add(declaration.getValue());
				}
			}
			Set<SimpleEntry<VariableDeclaration,VariableDeclarationContainer>> oldVariables = getVariableDeclaration1(split);
			SimpleEntry<VariableDeclaration,VariableDeclarationContainer> oldVariable = !oldVariables.isEmpty() ? oldVariables.iterator().next() : null;
			if(splitVariables.size() > 1 && splitVariables.size() == split.getSplitVariables().size() && oldVariable != null) {
				VariableDeclarationContainer operationAfter = splitVariableOperations.iterator().next();
				SplitVariableRefactoring refactoring = new SplitVariableRefactoring(oldVariable.getKey(), splitVariables, oldVariable.getValue(), operationAfter, splitMap.get(split), insideExtractedOrInlinedMethod);
				if(!existsConflictingExtractVariableRefactoring(refactoring) && !existsConflictingParameterRenameInOperationDiff(refactoring)) {
					for(VariableDeclaration removedVariable : removedVariables) {
						for(VariableDeclaration addedVariable : splitVariables) {
							if(removedVariable.getVariableName().equals(addedVariable.getVariableName()) && equalType(addedVariable, removedVariable)) {
								Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(removedVariable, addedVariable, mappings);
								matchedVariables.add(Pair.of(removedVariable, addedVariable));
								getVariableRefactorings(removedVariable, addedVariable, oldVariable.getValue(), operationAfter, variableReferences, null);
								break;
							}
						}
					}
					for(VariableDeclaration addedVariable : addedVariables) {
						VariableDeclaration removedVariable = oldVariable.getKey();
						if(removedVariable.getVariableName().equals(addedVariable.getVariableName()) && equalType(addedVariable, removedVariable)) {
							Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(removedVariable, addedVariable, mappings);
							matchedVariables.add(Pair.of(removedVariable, addedVariable));
							getVariableRefactorings(removedVariable, addedVariable, oldVariable.getValue(), operationAfter, variableReferences, null);
							break;
						}
					}
					variableSplits.add(refactoring);
					removedVariables.remove(oldVariable.getKey());
					addedVariables.removeAll(splitVariables);
				}
			}
			else {
				CandidateSplitVariableRefactoring candidate = new CandidateSplitVariableRefactoring(split.getBefore(), split.getSplitVariables(), operation1, operation2, splitMap.get(split));
				candidateAttributeSplits.add(candidate);
			}
		}
	}

	private void processVariableReplacementWithMethodInvocation(
			VariableReplacementWithMethodInvocation variableReplacement, AbstractCodeMapping mapping,
			Map<String, Map<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>>> variableInvocationExpressionMap, Direction direction) {
		String expression = variableReplacement.getInvokedOperation().getExpression();
		if(expression != null && variableReplacement.getDirection().equals(direction)) {
			if(variableInvocationExpressionMap.containsKey(expression)) {
				Map<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>> map = variableInvocationExpressionMap.get(expression);
				if(map.containsKey(variableReplacement)) {
					if(mapping != null) {
						map.get(variableReplacement).add(mapping);
					}
				}
				else {
					Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
					if(mapping != null) {
						mappings.add(mapping);
					}
					map.put(variableReplacement, mappings);
				}
			}
			else {
				Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
				if(mapping != null) {
					mappings.add(mapping);
				}
				Map<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>> map = new LinkedHashMap<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>>();
				map.put(variableReplacement, mappings);
				variableInvocationExpressionMap.put(expression, map);
			}
		}
	}

	private void findVariableMerges() {
		Map<MergeVariableReplacement, Set<AbstractCodeMapping>> mergeMap = new LinkedHashMap<MergeVariableReplacement, Set<AbstractCodeMapping>>();
		Map<String, Map<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>>> variableInvocationExpressionMap = new LinkedHashMap<String, Map<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>>>();
		Map<String, Map<Replacement, Set<AbstractCodeMapping>>> variableInvocationVariableMap = new LinkedHashMap<String, Map<Replacement, Set<AbstractCodeMapping>>>();
		for(AbstractCodeMapping mapping : mappings) {
			for(Replacement replacement : mapping.getReplacements()) {
				if(replacement instanceof MergeVariableReplacement) {
					MergeVariableReplacement merge = (MergeVariableReplacement)replacement;
					Set<String> mergedVariables = merge.getMergedVariables();
					int mergedVariablesAppearingAsParametersInBothMethods = 0;
					for(String variable : mergedVariables) {
						if(parameterNameList1.contains(variable) && parameterNameList2.contains(variable)) {
							mergedVariablesAppearingAsParametersInBothMethods++;
						}
					}
					if(mergedVariables.size() != mergedVariablesAppearingAsParametersInBothMethods) {
						if(mergeMap.containsKey(merge)) {
							mergeMap.get(merge).add(mapping);
						}
						else {
							Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
							mappings.add(mapping);
							mergeMap.put(merge, mappings);
						}
					}
				}
				else if(replacement instanceof VariableReplacementWithMethodInvocation) {
					VariableReplacementWithMethodInvocation variableReplacement = (VariableReplacementWithMethodInvocation)replacement;
					processVariableReplacementWithMethodInvocation(variableReplacement, mapping, variableInvocationExpressionMap, Direction.VARIABLE_TO_INVOCATION);
				}
				else if(replacement instanceof MethodInvocationReplacement) {
					MethodInvocationReplacement invocationReplacement = (MethodInvocationReplacement)replacement;
					AbstractCall invocationBefore = invocationReplacement.getInvokedOperationBefore();
					AbstractCall invocationAfter = invocationReplacement.getInvokedOperationAfter();
					if(invocationBefore.identicalName(invocationAfter) && invocationBefore.identicalExpression(invocationAfter) && !invocationBefore.equalArguments(invocationAfter)) {
						Set<String> argumentIntersection = new LinkedHashSet<String>(invocationBefore.arguments());
						argumentIntersection.retainAll(invocationAfter.arguments());
						Set<String> arguments1WithoutCommon = new LinkedHashSet<String>(invocationBefore.arguments());
						arguments1WithoutCommon.removeAll(argumentIntersection);
						Set<String> arguments2WithoutCommon = new LinkedHashSet<String>(invocationAfter.arguments());
						arguments2WithoutCommon.removeAll(argumentIntersection);
						if(arguments1WithoutCommon.size() > arguments2WithoutCommon.size() && arguments2WithoutCommon.size() == 1) {
							MergeVariableReplacement merge = new MergeVariableReplacement(arguments1WithoutCommon, arguments2WithoutCommon.iterator().next());
							if(mergeMap.containsKey(merge)) {
								mergeMap.get(merge).add(mapping);
							}
							else {
								Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
								mappings.add(mapping);
								mergeMap.put(merge, mappings);
							}
						}
					}
				}
				else if(replacement.getType().equals(ReplacementType.VARIABLE_NAME)) {
					for(AbstractCodeFragment statement : nonMappedLeavesT2) {
						VariableDeclaration variableDeclaration = statement.getVariableDeclaration(replacement.getBefore());
						if(variableDeclaration != null) {
							AbstractExpression initializer = variableDeclaration.getInitializer();
							if(initializer != null) {
								AbstractCall invocation = initializer.invocationCoveringEntireFragment();
								if(invocation != null) {
									VariableReplacementWithMethodInvocation variableReplacement = new VariableReplacementWithMethodInvocation(replacement.getBefore(), initializer.getString(), invocation, Direction.VARIABLE_TO_INVOCATION);
									processVariableReplacementWithMethodInvocation(variableReplacement, mapping, variableInvocationExpressionMap, Direction.VARIABLE_TO_INVOCATION);
								}
							}
						}
					}
					if(replacement.getAfter().contains(".") && !replacedWithAssignedValue(replacement, mapping)) {
						String compositeVariable = replacement.getAfter().substring(0, replacement.getAfter().indexOf("."));
						if(variableInvocationVariableMap.containsKey(compositeVariable)) {
							Map<Replacement, Set<AbstractCodeMapping>> map = variableInvocationVariableMap.get(compositeVariable);
							if(map.containsKey(replacement)) {
								if(mapping != null) {
									map.get(replacement).add(mapping);
								}
							}
							else {
								Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
								if(mapping != null) {
									mappings.add(mapping);
								}
								map.put(replacement, mappings);
							}
						}
						else {
							Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
							if(mapping != null) {
								mappings.add(mapping);
							}
							Map<Replacement, Set<AbstractCodeMapping>> map = new LinkedHashMap<Replacement, Set<AbstractCodeMapping>>();
							map.put(replacement, mappings);
							variableInvocationVariableMap.put(compositeVariable, map);
						}
					}
				}
			}
		}
		for(AbstractCodeFragment statement : nonMappedLeavesT2) {
			boolean matchingParameterFound = false;
			for(String parameterName : parameterNameList1) {
				VariableDeclaration variableDeclaration = statement.getVariableDeclaration(parameterName);
				if(variableDeclaration != null) {
					matchingParameterFound = true;
					AbstractExpression initializer = variableDeclaration.getInitializer();
					if(initializer != null) {
						AbstractCall invocation = initializer.invocationCoveringEntireFragment();
						if(invocation != null) {
							VariableReplacementWithMethodInvocation variableReplacement = new VariableReplacementWithMethodInvocation(parameterName, initializer.getString(), invocation, Direction.VARIABLE_TO_INVOCATION);
							processVariableReplacementWithMethodInvocation(variableReplacement, null, variableInvocationExpressionMap, Direction.VARIABLE_TO_INVOCATION);
						}
					}
				}
			}
			if(!matchingParameterFound && statement.getVariableDeclarations().size() > 0) {	
				VariableDeclaration variableDeclaration = statement.getVariableDeclarations().get(0);
				for(VariableDeclaration parameterDeclaration : operation1.getParameterDeclarationList()) {
					if(equalType(parameterDeclaration, variableDeclaration)) {
						AbstractExpression initializer = variableDeclaration.getInitializer();
						UMLType parameterType = parameterDeclaration.getType();
						if(initializer != null && parameterType != null && initializer.getString().startsWith("(" + parameterType + ")")) {
							AbstractCall invocation = initializer.invocationCoveringEntireFragment();
							if(invocation != null) {
								VariableReplacementWithMethodInvocation variableReplacement = new VariableReplacementWithMethodInvocation(parameterDeclaration.getVariableName(), initializer.getString(), invocation, Direction.VARIABLE_TO_INVOCATION);
								processVariableReplacementWithMethodInvocation(variableReplacement, null, variableInvocationExpressionMap, Direction.VARIABLE_TO_INVOCATION);
							}
						}
					}
				}
			}
		}
		for(String key : variableInvocationExpressionMap.keySet()) {
			Map<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>> map = variableInvocationExpressionMap.get(key);
			Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
			Set<String> mergedVariables = new LinkedHashSet<String>();
			for(VariableReplacementWithMethodInvocation replacement : map.keySet()) {
				if((!PrefixSuffixUtils.normalize(key, LANG1).equals(PrefixSuffixUtils.normalize(replacement.getBefore(), LANG1)) &&
						!PrefixSuffixUtils.normalize(key, LANG2).equals(PrefixSuffixUtils.normalize(replacement.getBefore(), LANG1))) ||
						replacement.getInvokedOperation().getCoverage().equals(AbstractCall.StatementCoverageType.CAST_CALL)) {
					mergedVariables.add(replacement.getBefore());
					mappings.addAll(map.get(replacement));
				}
			}
			if(mergedVariables.size() > 0) {
				MergeVariableReplacement merge = new MergeVariableReplacement(mergedVariables, key);
				mergeMap.put(merge, mappings);
			}
		}
		for(String key : variableInvocationVariableMap.keySet()) {
			Map<Replacement, Set<AbstractCodeMapping>> map = variableInvocationVariableMap.get(key);
			Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
			Set<String> mergedVariables = new LinkedHashSet<String>();
			for(Replacement replacement : map.keySet()) {
				if(!PrefixSuffixUtils.normalize(key, LANG2).equals(PrefixSuffixUtils.normalize(replacement.getBefore(), LANG1))) {
					mergedVariables.add(replacement.getBefore());
					mappings.addAll(map.get(replacement));
				}
			}
			if(mergedVariables.size() > 0) {
				MergeVariableReplacement merge = new MergeVariableReplacement(mergedVariables, key);
				mergeMap.put(merge, mappings);
			}
		}
		for(MergeVariableReplacement merge : mergeMap.keySet()) {
			Set<VariableDeclaration> mergedVariables = new LinkedHashSet<VariableDeclaration>();
			Set<VariableDeclarationContainer> mergedVariableOperations = new LinkedHashSet<VariableDeclarationContainer>();
			Set<VariableDeclaration> singleVariableDeclarations = new LinkedHashSet<>();
			for(String variableName : merge.getMergedVariables()) {
				SimpleEntry<VariableDeclaration,VariableDeclarationContainer> declaration = getVariableDeclaration1(merge, variableName);
				if(declaration != null) {
					if(declaration.getKey().getLocationInfo().getCodeElementType().equals(CodeElementType.SINGLE_VARIABLE_DECLARATION) && !declaration.getKey().isParameter()) {
						//variable is either enhanced for loop formal parameter or exception in catch
						singleVariableDeclarations.add(declaration.getKey());
					}
					mergedVariables.add(declaration.getKey());
					mergedVariableOperations.add(declaration.getValue());
				}
				else if(classDiff != null) {
					String normalizedVariableName = PrefixSuffixUtils.normalize(variableName, LANG1);
					for(UMLAttribute attribute : classDiff.getOriginalClass().getAttributes()) {
						if(attribute.getName().equals(normalizedVariableName)) {
							mergedVariables.add(attribute.getVariableDeclaration());
							mergedVariableOperations.add(operation1);
							break;
						}
					}
				}
			}
			int nestedVariablesUnderSingleVariableDeclaration = 0;
			if(singleVariableDeclarations.size() == 1) {
				VariableDeclaration single = singleVariableDeclarations.iterator().next();
				for(VariableDeclaration mergedVariable : mergedVariables) {
					if(!single.equals(mergedVariable) && single.getScope().subsumes(mergedVariable.getLocationInfo())) {
						nestedVariablesUnderSingleVariableDeclaration++;
					}
				}
			}
			boolean singleVariableDeclarationPass = singleVariableDeclarations.isEmpty() || singleVariableDeclarations.size() + nestedVariablesUnderSingleVariableDeclaration == mergedVariables.size();
			SimpleEntry<VariableDeclaration,VariableDeclarationContainer> newVariable = getVariableDeclaration2(merge);
			Set<AbstractCodeMapping> references = mergeMap.get(merge);
			if(mergedVariables.size() > 1 && mergedVariables.size() == merge.getMergedVariables().size() && newVariable != null && singleVariableDeclarationPass &&
					!removedAttributesReadThroughParameter(mergedVariables, newVariable.getKey())) {
				VariableDeclarationContainer operationBefore = mergedVariableOperations.iterator().next();
				Set<VariableDeclaration> foundVariableDeclarationsFromReferences = new LinkedHashSet<>();
				for(AbstractCodeMapping reference : references) {
					VariableDeclaration v = reference.getFragment2().getVariableDeclaration(newVariable.getKey().getVariableName());
					CompositeStatementObject parent = reference.getFragment2().getParent();
					while(v == null && parent != null) {
						v = parent.getVariableDeclaration(newVariable.getKey().getVariableName());
						parent = parent.getParent();
					}
					if(v != null) {
						foundVariableDeclarationsFromReferences.add(v);
					}
				}
				if(foundVariableDeclarationsFromReferences.size() <= 1) {
					MergeVariableRefactoring refactoring = new MergeVariableRefactoring(mergedVariables, newVariable.getKey(), operationBefore, newVariable.getValue(), references, insideExtractedOrInlinedMethod);
					if(!existsConflictingInlineVariableRefactoring(refactoring) && !existsConflictingParameterRenameInOperationDiff(refactoring, variableInvocationExpressionMap)) {
						for(VariableDeclaration removedVariable : removedVariables) {
							VariableDeclaration addedVariable = newVariable.getKey();
							if(removedVariable.getVariableName().equals(addedVariable.getVariableName()) && equalType(addedVariable, removedVariable)) {
								Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(removedVariable, addedVariable, mappings);
								matchedVariables.add(Pair.of(removedVariable, addedVariable));
								getVariableRefactorings(removedVariable, addedVariable, operationBefore, newVariable.getValue(), variableReferences, null);
								break;
							}
						}
						for(VariableDeclaration addedVariable : addedVariables) {
							for(VariableDeclaration removedVariable : mergedVariables) {
								if(removedVariable.getVariableName().equals(addedVariable.getVariableName()) && equalType(addedVariable, removedVariable)) {
									Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(removedVariable, addedVariable, mappings);
									matchedVariables.add(Pair.of(removedVariable, addedVariable));
									getVariableRefactorings(removedVariable, addedVariable, operationBefore, newVariable.getValue(), variableReferences, null);
									break;
								}
							}
						}
						variableMerges.add(refactoring);
						removedVariables.removeAll(mergedVariables);
						addedVariables.remove(newVariable.getKey());
						VariableDeclaration firstMergedVariable = null;
						boolean allMergedVariablesHaveEqualAnnotations = true;
						for(VariableDeclaration mergedVariable : mergedVariables) {
							if(firstMergedVariable == null) {
								firstMergedVariable = mergedVariable;
							}
							else if(!firstMergedVariable.getAnnotations().equals(mergedVariable.getAnnotations())) {
								allMergedVariablesHaveEqualAnnotations = false;
								break;
							}
						}
						if(allMergedVariablesHaveEqualAnnotations) {
							UMLAnnotationListDiff annotationListDiff = new UMLAnnotationListDiff(firstMergedVariable.getAnnotations(), newVariable.getKey().getAnnotations());
							for(UMLAnnotation annotation : annotationListDiff.getAddedAnnotations()) {
								AddVariableAnnotationRefactoring ref = new AddVariableAnnotationRefactoring(annotation, firstMergedVariable, newVariable.getKey(), operationBefore, newVariable.getValue(), insideExtractedOrInlinedMethod);
								refactorings.add(ref);
							}
							for(UMLAnnotation annotation : annotationListDiff.getRemovedAnnotations()) {
								RemoveVariableAnnotationRefactoring ref = new RemoveVariableAnnotationRefactoring(annotation, firstMergedVariable, newVariable.getKey(), operationBefore, newVariable.getValue(), insideExtractedOrInlinedMethod);
								refactorings.add(ref);
							}
							for(UMLAnnotationDiff annotationDiff : annotationListDiff.getAnnotationDiffs()) {
								ModifyVariableAnnotationRefactoring ref = new ModifyVariableAnnotationRefactoring(annotationDiff.getRemovedAnnotation(), annotationDiff.getAddedAnnotation(), firstMergedVariable, newVariable.getKey(), operationBefore, newVariable.getValue(), insideExtractedOrInlinedMethod);
								refactorings.add(ref);
							}
						}
					}
				}
			}
			else {
				CandidateMergeVariableRefactoring candidate = new CandidateMergeVariableRefactoring(merge.getMergedVariables(), merge.getAfter(), operation1, operation2, references);
				candidateAttributeMerges.add(candidate);
			}
		}
	}

	private void findConsistentVariableRenames() {
		Map<Replacement, Set<AbstractCodeMapping>> variableDeclarationReplacementOccurrenceMap = getVariableDeclarationReplacementOccurrenceMap();
		Set<Replacement> toBeExcluded = new LinkedHashSet<>();
		for(Replacement r : variableDeclarationReplacementOccurrenceMap.keySet()) {
			VariableDeclarationReplacement vR = (VariableDeclarationReplacement)r;
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping.getFragment1() instanceof StatementObject && mapping.getFragment2() instanceof StatementObject) {
					if(mapping.getFragment1().getVariableDeclarations().size() > 0 && mapping.getFragment2().getVariableDeclarations().size() == 0 && !mapping.isSplitVariableDeclaration()) {
						VariableDeclaration declaration = mapping.getFragment1().getVariableDeclaration(vR.getVariableDeclaration1().getVariableName());
						if(declaration != null && declaration.getScope().equals(vR.getVariableDeclaration1().getScope())) {
							toBeExcluded.add(r);
						}
					}
					else if(mapping.getFragment2().getVariableDeclarations().size() > 0 && mapping.getFragment1().getVariableDeclarations().size() == 0) {
						VariableDeclaration declaration = mapping.getFragment2().getVariableDeclaration(vR.getVariableDeclaration2().getVariableName());
						if(declaration != null && declaration.getScope().equals(vR.getVariableDeclaration2().getScope())) {
							toBeExcluded.add(r);
						}
					}
				}
			}
		}
		variableDeclarationReplacementOccurrenceMap.keySet().removeAll(toBeExcluded);
		Set<Replacement> allConsistentVariableDeclarationRenames = allConsistentRenames(variableDeclarationReplacementOccurrenceMap);
		for(Replacement replacement : allConsistentVariableDeclarationRenames) {
			VariableDeclarationReplacement vdReplacement = (VariableDeclarationReplacement)replacement;
			Set<AbstractCodeMapping> variableReferences = variableDeclarationReplacementOccurrenceMap.get(vdReplacement);
			VariableDeclaration variableDeclaration1 = vdReplacement.getVariableDeclaration1();
			VariableDeclaration variableDeclaration2 = vdReplacement.getVariableDeclaration2();
			VariableDeclarationContainer operation1 = vdReplacement.getOperation1();
			VariableDeclarationContainer operation2 = vdReplacement.getOperation2();
			//an unnamed lambda parameter cannot be referenced and is not renamed, i.e., _ in { _, requestBody, _, _ -> ... } -> { stream -> ... }
			boolean lambdaParameter = variableDeclaration1.getLocationInfo().getCodeElementType().equals(CodeElementType.LAMBDA_EXPRESSION_PARAMETER) &&
					variableDeclaration2.getLocationInfo().getCodeElementType().equals(CodeElementType.LAMBDA_EXPRESSION_PARAMETER) &&
					!variableDeclaration1.getVariableName().equals("_") && !variableDeclaration2.getVariableName().equals("_") &&
					!parameterOfEnclosingLambda(variableDeclaration1, variableDeclaration2);
			if((variableReferences.size() > 1 && consistencyCheck(variableDeclaration1, variableDeclaration2, variableReferences)) ||
					(variableReferences.size() == 1 && (replacementInLocalVariableDeclaration(vdReplacement.getVariableNameReplacement(), variableReferences) || lambdaParameter))) {
				Set<AbstractCodeMapping> additionalReferences = VariableReferenceExtractor.findReferences(variableDeclaration1, variableDeclaration2, mappings);
				Set<AbstractCodeMapping> allReferences = new LinkedHashSet<AbstractCodeMapping>();
				allReferences.addAll(variableReferences);
				allReferences.addAll(additionalReferences);
				RenameVariableRefactoring ref = new RenameVariableRefactoring(variableDeclaration1, variableDeclaration2, operation1, operation2, allReferences, insideExtractedOrInlinedMethod);
				if(!existsConflictingExtractVariableRefactoring(ref) && !existsConflictingMergeVariableRefactoring(ref) && !existsConflictingSplitVariableRefactoring(ref) && !existsConflictingParameter(ref) &&
						!parameterOfNestedFunction(variableDeclaration1, operation1)) {
					variableRenames.add(ref);
					removedVariables.remove(variableDeclaration1);
					addedVariables.remove(variableDeclaration2);
					getVariableRefactorings(variableDeclaration1, variableDeclaration2, operation1, operation2, allReferences, ref);
				}
			}
			else {
				RenameVariableRefactoring ref = new RenameVariableRefactoring(variableDeclaration1, variableDeclaration2, operation1, operation2, variableReferences, insideExtractedOrInlinedMethod);
				if(refactorings.contains(ref)) {
					refactorings.remove(ref);
				}
			}
		}
		Map<Replacement, Set<AbstractCodeMapping>> replacementOccurrenceMap = getReplacementOccurrenceMap(ReplacementType.VARIABLE_NAME);
		Set<Replacement> allConsistentRenames = allConsistentRenames(replacementOccurrenceMap);
		//a rename to a variable, whose same-name member replaces another variable, is not consistent,
		//i.e., computeRetainedSize -> heapDump in checkForLeaks, where heapDumpFile -> heapDump.heapDumpFile in heapDumpFile.exists() -> heapDump.heapDumpFile.exists()
		Set<Replacement> memberReplacements = replacementsWithMemberOfNewVariable();
		allConsistentRenames.removeIf(rename -> memberReplacements.stream().anyMatch(r -> r.getAfter().equals(rename.getAfter()) && !r.getBefore().equals(rename.getBefore())));
		findAttributeMergesAcrossStatements(replacementOccurrenceMap, allConsistentRenames);
		Map<Replacement, Set<AbstractCodeMapping>> finalConsistentRenames = new LinkedHashMap<Replacement, Set<AbstractCodeMapping>>();
		for(Replacement replacement : allConsistentRenames) {
			//a variable replaced with an access to itself keeps its name, i.e., stories -> stories[:MAX_USER_STORIES]
			if(replacement.getBefore().equals(replacement.getAfter())) {
				continue;
			}
			Set<SimpleEntry<VariableDeclaration, VariableDeclarationContainer>> v1s = getVariableDeclaration1(replacement);
			SimpleEntry<VariableDeclaration, VariableDeclarationContainer> v1 = !v1s.isEmpty() ? v1s.iterator().next() : null;
			SimpleEntry<VariableDeclaration, VariableDeclarationContainer> v2 = getVariableDeclaration2(replacement);
			Set<AbstractCodeMapping> set = replacementOccurrenceMap.get(replacement);
			if((set.size() > 1 && v1 != null && v2 != null && consistencyCheck(v1.getKey(), v2.getKey(), set)) ||
					potentialParameterRename(replacement, set) ||
					v1 == null || v2 == null ||
					(set.size() == 1 && replacementInLocalVariableDeclaration(replacement, set))) {
				finalConsistentRenames.put(replacement, set);
			}
			if(v1 != null && !v1.getKey().isParameter() && v2 != null && v2.getKey().isParameter() && consistencyCheck(v1.getKey(), v2.getKey(), set) &&
					!parameterNameList1.contains(v2.getKey().getVariableName())) {
				finalConsistentRenames.put(replacement, set);
			}
		}
		boolean incompatibleTestAnnotationMethodsInDifferentClasses = operation1.hasTestAnnotation() != operation2.hasTestAnnotation() && !operation1.getClassName().equals(operation2.getClassName());
		for(Replacement replacement : finalConsistentRenames.keySet()) {
			Set<SimpleEntry<VariableDeclaration, VariableDeclarationContainer>> v1s = getVariableDeclaration1(replacement);
			SimpleEntry<VariableDeclaration, VariableDeclarationContainer> v2 = getVariableDeclaration2(replacement);
			Set<AbstractCodeMapping> variableReferences = finalConsistentRenames.get(replacement);
			boolean replacedWithAttributeInScope = v2 == null && variableReplacedWithAttributeInScope(replacement, v1s);
			if(!v1s.isEmpty() && v2 != null) {
				for(SimpleEntry<VariableDeclaration, VariableDeclarationContainer> v1 : v1s) {
					VariableDeclaration variableDeclaration1 = v1.getKey();
					VariableDeclaration variableDeclaration2 = counterpartDeclaration(replacement, variableDeclaration1, v2.getKey());
					VariableDeclarationContainer operation1 = v1.getValue();
					VariableDeclarationContainer operation2 = v2.getValue();
					Set<AbstractCodeMapping> actualReferences = new LinkedHashSet<>();
					for(AbstractCodeMapping mapping : variableReferences) {
						if((variableDeclaration1.getScope().subsumes(mapping.getFragment1().getLocationInfo()) || mapping.getFragment1().getVariableDeclarations().contains(variableDeclaration1)) &&
								(variableDeclaration2.getScope().subsumes(mapping.getFragment2().getLocationInfo()) || mapping.getFragment2().getVariableDeclarations().contains(variableDeclaration2))) {
							actualReferences.add(mapping);
						}
					}
					Set<AbstractCodeMapping> additionalReferences = VariableReferenceExtractor.findReferences(variableDeclaration1, variableDeclaration2, mappings);
					actualReferences.addAll(additionalReferences);
					RenameVariableRefactoring ref = new RenameVariableRefactoring(variableDeclaration1, variableDeclaration2, operation1, operation2, actualReferences, insideExtractedOrInlinedMethod);
					if(!existsConflictingExtractVariableRefactoring(ref) && !existsConflictingMergeVariableRefactoring(ref) && !existsConflictingSplitVariableRefactoring(ref) && !existsConflictingParameter(ref) &&
							!replacedWithPreexistingParameterOfNestedFunction(variableDeclaration1, operation1, variableDeclaration2, operation2) && !parameterOfNestedFunction(variableDeclaration1, operation1) &&
							variableDeclaration1.isVarargsParameter() == variableDeclaration2.isVarargsParameter() && matchedEnhancedForLoopFormalParameter(variableDeclaration1, variableDeclaration2)) {
						variableRenames.add(ref);
						removedVariables.remove(variableDeclaration1);
						addedVariables.remove(variableDeclaration2);
						getVariableRefactorings(variableDeclaration1, variableDeclaration2, operation1, operation2, actualReferences, ref);
					}
				}
			}
			else if((!operation1.getAllVariables().contains(replacement.getAfter()) || cyclicRename(finalConsistentRenames.keySet(), replacement) || replacedWithAttributeInScope) &&
					(!operation2.getAllVariables().contains(replacement.getBefore()) || cyclicRename(finalConsistentRenames.keySet(), replacement) || replacedWithAttributeInScope) &&
					!fieldAssignmentWithPreviouslyExistingParameter(replacementOccurrenceMap.get(replacement)) &&
					!fieldAssignmentToPreviouslyExistingAttribute(replacementOccurrenceMap.get(replacement)) &&
					!(operation1.getName().equals("toString") && operation2.getName().equals("toString")) &&
					!incompatibleTestAnnotationMethodsInDifferentClasses) {
				CandidateAttributeRefactoring candidate = new CandidateAttributeRefactoring(
						replacement.getBefore(), replacement.getAfter(), operation1, operation2,
						replacementOccurrenceMap.get(replacement));
				SimpleEntry<VariableDeclaration, VariableDeclarationContainer> v1 = !v1s.isEmpty() ? v1s.iterator().next() : null;
				if(v1 != null)
					candidate.setOriginalVariableDeclaration(v1.getKey());
				if(v2 != null)
					candidate.setRenamedVariableDeclaration(v2.getKey());
				candidate.setVariableAssignedToAttribute(replacedWithAttributeInScope);
				ExtractVariableRefactoring conflictingExtractVariableRefactoring = existsConflictingExtractVariableRefactoring(candidate);
				if(conflictingExtractVariableRefactoring == null) {
					boolean skip = false;
					if(v1 != null && v2 == null && v1.getValue().isConstructor()) {
						skip = true;
					}
					if(!skip && !conflictWithChildMapperRefactoring(candidate)) {
						this.candidateAttributeRenames.add(candidate);
					}
				}
				else {
					for(LeafMapping mapping : conflictingExtractVariableRefactoring.getSubExpressionMappings()) {
						if(mapping.getFragment1().getString().equals(replacement.getBefore()) &&
								!mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
							CandidateAttributeRefactoring newCandidate = new CandidateAttributeRefactoring(
									replacement.getBefore(), mapping.getFragment2().getString(), operation1, operation2,
									replacementOccurrenceMap.get(replacement));
							this.candidateAttributeRenames.add(newCandidate);
						}
					}
				}
			}
		}
	}

	//the calls without receiver have the same arguments, and their names are attributes, not operations, of the classes of the mapped operations
	private boolean calledAttributeRenamed(MethodInvocationReplacement replacement) {
		AbstractCall call1 = replacement.getInvokedOperationBefore();
		AbstractCall call2 = replacement.getInvokedOperationAfter();
		if(classDiff == null || call1.getExpression() != null || call2.getExpression() != null || call1.getName().equals(call2.getName()) || !call1.arguments().equals(call2.arguments())) {
			return false;
		}
		UMLAbstractClass class1 = classDiff.getOriginalClass();
		UMLAbstractClass class2 = classDiff.getNextClass();
		if(!class1.containsAttributeWithName(call1.getName()) || !class2.containsAttributeWithName(call2.getName())) {
			return false;
		}
		for(UMLOperation operation : class1.getOperations()) {
			if(operation.getName().equals(call1.getName())) {
				return false;
			}
		}
		for(UMLOperation operation : class2.getOperations()) {
			if(operation.getName().equals(call2.getName())) {
				return false;
			}
		}
		return true;
	}

	//attributes replaced by the same attribute in different statements, which are inconsistent renames, i.e., params.use_mmap = value; params.use_direct_io = value; params.use_mlock = true;
	//-> params.load_mode = ...; in common_params_parser_init of llama.cpp e6dd0e29, where the three bools of common_params are merged into load_mode
	private void findAttributeMergesAcrossStatements(Map<Replacement, Set<AbstractCodeMapping>> replacementOccurrenceMap, Set<Replacement> allConsistentRenames) {
		if(insideExtractedOrInlinedMethod) {
			return;
		}
		Map<String, Set<String>> beforesByAfter = new LinkedHashMap<>();
		Map<String, Set<String>> aftersByBefore = new LinkedHashMap<>();
		for(Replacement replacement : replacementOccurrenceMap.keySet()) {
			beforesByAfter.computeIfAbsent(replacement.getAfter(), k -> new LinkedHashSet<>()).add(replacement.getBefore());
			aftersByBefore.computeIfAbsent(replacement.getBefore(), k -> new LinkedHashSet<>()).add(replacement.getAfter());
		}
		Set<String> variables1 = new LinkedHashSet<>(operation1.getAllVariables());
		Set<String> variables2 = new LinkedHashSet<>(operation2.getAllVariables());
		for(Map.Entry<String, Set<String>> entry : beforesByAfter.entrySet()) {
			String after = entry.getKey();
			Set<String> befores = entry.getValue();
			if(befores.size() < 2 || variables1.contains(after) || befores.contains(after)) {
				continue;
			}
			Set<AbstractCodeMapping> references = new LinkedHashSet<>();
			boolean allAttributes = true;
			for(String before : befores) {
				Replacement replacement = new Replacement(before, after, ReplacementType.VARIABLE_NAME);
				if(allConsistentRenames.contains(replacement) || aftersByBefore.get(before).size() > 1 || variables2.contains(before) ||
						!getVariableDeclaration1(replacement).isEmpty() || referenceMappedToOtherAddedAttribute(before, after)) {
					allAttributes = false;
					break;
				}
				references.addAll(replacementOccurrenceMap.get(replacement));
			}
			if(allAttributes && getVariableDeclaration2(new Replacement(befores.iterator().next(), after, ReplacementType.VARIABLE_NAME)) == null &&
					!fieldAssignmentWithPreviouslyExistingParameter(references) && !fieldAssignmentToPreviouslyExistingAttribute(references)) {
				candidateAttributeMerges.add(new CandidateMergeVariableRefactoring(befores, after, operation1, operation2, references));
			}
		}
	}

	//a removed attribute with a reference mapped to a reference of another added attribute is not merged into the after attribute, i.e., if(executionResult != null) -> if(!started)
	//in reportCompletion of NodeTestTask in junit5 c1d682ae, where the unchanged neighbour attributes supporting executionResult -> started are missing from partial models
	private boolean referenceMappedToOtherAddedAttribute(String before, String after) {
		if(classDiff == null) {
			return false;
		}
		String beforeName = before.startsWith(mapper.LANG1.THIS_DOT) ? before.substring(mapper.LANG1.THIS_DOT.length()) : before;
		String afterName = after.startsWith(mapper.LANG2.THIS_DOT) ? after.substring(mapper.LANG2.THIS_DOT.length()) : after;
		boolean removedAttribute = false;
		for(UMLAttribute attribute : classDiff.getRemovedAttributes()) {
			if(attribute.getName().equals(beforeName)) {
				removedAttribute = true;
				break;
			}
		}
		if(!removedAttribute) {
			return false;
		}
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			String s1 = mapping.getFragment1().getString();
			String s2 = mapping.getFragment2().getString();
			if(ReplacementUtil.contains(s1, beforeName) && !ReplacementUtil.contains(s2, beforeName) && !ReplacementUtil.contains(s2, afterName)) {
				for(UMLAttribute attribute : classDiff.getAddedAttributes()) {
					if(!attribute.getName().equals(afterName) && ReplacementUtil.contains(s2, attribute.getName()) && !ReplacementUtil.contains(s1, attribute.getName())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	//a local variable of a function nested in the mapped container replaced with a parameter the function already had is not a rename, i.e., chartEvent -> e
	//in eventHandler(e) of Chart.js 312773ba, where var chartEvent = Chart.platform.createEvent(e, me.chart); is inlined
	//a parameter of a function nested in the analysed container, which is a container of its own, is renamed by the mapper of the nested function,
	//i.e., context -> item in var Chart = function(context, config) {...} nested in module.exports = function() {...}
	private boolean parameterOfNestedFunction(VariableDeclaration variableDeclaration, VariableDeclarationContainer container) {
		return variableDeclaration.isParameter() && container.equals(this.operation1) && container instanceof UMLOperation operation &&
				parameterOfNestedOperation(variableDeclaration, operation);
	}

	private static boolean parameterOfNestedOperation(VariableDeclaration variableDeclaration, UMLOperation operation) {
		for(UMLOperation nestedOperation : operation.getNestedOperations()) {
			if(nestedOperation.getParameterDeclarationList().contains(variableDeclaration) || parameterOfNestedOperation(variableDeclaration, nestedOperation)) {
				return true;
			}
		}
		return false;
	}

	private boolean replacedWithPreexistingParameterOfNestedFunction(VariableDeclaration variableDeclaration1, VariableDeclarationContainer function1,
			VariableDeclaration variableDeclaration2, VariableDeclarationContainer function2) {
		return !variableDeclaration1.isParameter() && variableDeclaration2.isParameter() && !function2.equals(this.operation2) &&
				function1 != null && function1.getParameterNameList().contains(variableDeclaration2.getVariableName());
	}

	//the variable is replaced with an attribute in the scope of its replaced declarations, but still used before them, i.e., dataset = dataset.prefetch(...) -> self._dataset = self._dataset.prefetch(...)
	private boolean variableReplacedWithAttributeInScope(Replacement replacement, Set<SimpleEntry<VariableDeclaration, VariableDeclarationContainer>> v1s) {
		if(v1s.isEmpty() || !mapper.LANG1.equals(Constants.PYTHON) || !mapper.LANG2.equals(Constants.PYTHON) || !replacement.getAfter().startsWith(mapper.LANG2.THIS_DOT) ||
				replacement.getAfter().substring(mapper.LANG2.THIS_DOT.length()).contains(".")) {
			return false;
		}
		//the variable is assigned to the attribute before, i.e., self._dataset = dataset
		boolean variableAssignedToAttribute = false;
		if(operation1.getBody() != null) {
			String assignment = replacement.getAfter() + mapper.LANG1.ASSIGNMENT + replacement.getBefore() + mapper.LANG1.STATEMENT_TERMINATION;
			for(AbstractCodeFragment fragment1 : operation1.getBody().getCompositeStatement().getLeaves()) {
				if(fragment1.getString().equals(assignment)) {
					variableAssignedToAttribute = true;
					break;
				}
			}
		}
		if(!variableAssignedToAttribute) {
			return false;
		}
		for(AbstractCodeMapping mapping : mappings) {
			for(SimpleEntry<VariableDeclaration, VariableDeclarationContainer> v1 : v1s) {
				//a reference replacing the variable may still read its previous value, i.e., (self._dataset, self._decoder) = self._process_dataset(dataset)
				if(v1.getKey().getScope().subsumes(mapping.getFragment1().getLocationInfo()) && !mapping.getReplacements().contains(replacement)) {
					for(LeafExpression variable : mapping.getFragment2().getVariables()) {
						if(variable.getString().equals(replacement.getBefore())) {
							return false;
						}
					}
				}
			}
		}
		return true;
	}

	private boolean conflictWithChildMapperRefactoring(CandidateAttributeRefactoring candidate) {
		for(UMLOperationBodyMapper childMapper : mapper.getChildMappers()) {
			if(childMapper.isMoveCode()) {
				for(Refactoring r : childMapper.getRefactoringsAfterPostProcessing()) {
					if(r instanceof RenameVariableRefactoring rename) {
						if(candidate.getRenamedVariableDeclaration() != null && rename.getRenamedVariable().getVariableName().equals(candidate.getRenamedVariableDeclaration().getVariableName())) {
							if(!candidate.getOriginalVariableName().equals(rename.getOriginalVariable().getVariableName()))
								return true;
						}
						else if(candidate.getOriginalVariableDeclaration() != null && rename.getOriginalVariable().getVariableName().equals(candidate.getOriginalVariableDeclaration().getVariableName())) {
							if(!candidate.getRenamedVariableName().equals(rename.getRenamedVariable().getVariableName()))
								return true;
						}
					}
				}
			}
		}
		return false;
	}

	private void getVariableRefactorings(VariableDeclaration variableDeclaration1,
			VariableDeclaration variableDeclaration2, VariableDeclarationContainer operation1, VariableDeclarationContainer operation2,
			Set<AbstractCodeMapping> variableReferences, RenameVariableRefactoring ref) {
		for(UMLAnonymousClass anonymous : operation1.getAnonymousClassList()) {
			for(UMLOperation operation : anonymous.getOperations()) {
				int subsumedReferences = 0;
				for(AbstractCodeMapping mapping : variableReferences) {
					if(operation.getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo())) {
						subsumedReferences++;
					}
				}
				if(subsumedReferences > 0 && subsumedReferences == variableReferences.size() && operation.getAllVariableDeclarations().contains(variableDeclaration1)) {
					operation1 = operation;
					for(VariableDeclaration parameter : operation1.getParameterDeclarationList()) {
						if(parameter.equals(variableDeclaration1)) {
							variableDeclaration1 = parameter;
						}
					}
					break;
				}
			}
		}
		for(UMLAnonymousClass anonymous : operation2.getAnonymousClassList()) {
			for(UMLOperation operation : anonymous.getOperations()) {
				int subsumedReferences = 0;
				for(AbstractCodeMapping mapping : variableReferences) {
					if(operation.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
						subsumedReferences++;
					}
				}
				if(subsumedReferences > 0 && subsumedReferences == variableReferences.size() && operation.getAllVariableDeclarations().contains(variableDeclaration2)) {
					operation2 = operation;
					for(VariableDeclaration parameter : operation2.getParameterDeclarationList()) {
						if(parameter.equals(variableDeclaration2)) {
							variableDeclaration2 = parameter;
						}
					}
					break;
				}
			}
		}
		if(ref == null && variableDeclaration1.isParameter() != variableDeclaration2.isParameter()) {
			RenameVariableRefactoring refactoring = new RenameVariableRefactoring(variableDeclaration1, variableDeclaration2, operation1, operation2, variableReferences, insideExtractedOrInlinedMethod);
			RenameVariableRefactoring sameVariableRefactoring = renameOfAnotherPythonDefinition(refactoring);
			if(sameVariableRefactoring != null) {
				sameVariableRefactoring.addReferences(variableReferences);
			}
			else {
				refactorings.add(refactoring);
			}
		}
		if(variableDeclaration1.getType() != null && variableDeclaration2.getType() != null) {
			String typeArguments1 = variableDeclaration1.getType().typeArgumentsToString();
			String typeArguments2 = variableDeclaration2.getType().typeArgumentsToString();
			boolean skip = false;
			if((LANG1.equals(Constants.PYTHON) || LANG2.equals(Constants.PYTHON)) && variableDeclaration1.getInitializer() != null && variableDeclaration2.getInitializer() != null) {
				AbstractCall call1 = variableDeclaration1.getInitializer().creationCoveringEntireFragment();
				AbstractCall call2 = variableDeclaration2.getInitializer().creationCoveringEntireFragment();
				if(call1 != null && call2 == null) {
					skip = true;
				}
				else if(call1 == null && call2 != null) {
					skip = true;
				}
			}
			if(!skip && !variableDeclaration1.getType().bothInferred(variableDeclaration2.getType())) {
				if(!variableDeclaration1.unchangedObjectPatternMember(variableDeclaration2) &&
						(!equalType(variableDeclaration2, variableDeclaration1) || !variableDeclaration1.getType().unchanged(variableDeclaration2.getType()) || !typeArguments1.equals(typeArguments2))) {
					skip = variableDeclaration1.isParameter() && variableDeclaration2.isParameter() && !operation1.getParameterDeclarationList().contains(variableDeclaration1) && !operation2.getParameterDeclarationList().contains(variableDeclaration2);
					if(!skip) {
						ChangeVariableTypeRefactoring refactoring = new ChangeVariableTypeRefactoring(variableDeclaration1, variableDeclaration2, operation1, operation2, variableReferences, insideExtractedOrInlinedMethod);
						ChangeVariableTypeRefactoring sameVariableRefactoring = typeChangeOfAnotherPythonDefinition(refactoring);
						if(sameVariableRefactoring != null) {
							sameVariableRefactoring.addReferences(variableReferences);
							refactoring = sameVariableRefactoring;
						}
						else {
							refactorings.add(refactoring);
						}
						if(ref != null) {
							refactoring.addRelatedRefactoring(ref);
						}
					}
				}
			}
		}
		UMLAnnotationListDiff annotationListDiff = new UMLAnnotationListDiff(variableDeclaration1.getAnnotations(), variableDeclaration2.getAnnotations());
		for(UMLAnnotation annotation : annotationListDiff.getAddedAnnotations()) {
			AddVariableAnnotationRefactoring refactoring = new AddVariableAnnotationRefactoring(annotation, variableDeclaration1, variableDeclaration2, operation1, operation2, insideExtractedOrInlinedMethod);
			refactorings.add(refactoring);
		}
		for(UMLAnnotation annotation : annotationListDiff.getRemovedAnnotations()) {
			RemoveVariableAnnotationRefactoring refactoring = new RemoveVariableAnnotationRefactoring(annotation, variableDeclaration1, variableDeclaration2, operation1, operation2, insideExtractedOrInlinedMethod);
			refactorings.add(refactoring);
		}
		for(UMLAnnotationDiff annotationDiff : annotationListDiff.getAnnotationDiffs()) {
			ModifyVariableAnnotationRefactoring refactoring = new ModifyVariableAnnotationRefactoring(annotationDiff.getRemovedAnnotation(), annotationDiff.getAddedAnnotation(), variableDeclaration1, variableDeclaration2, operation1, operation2, insideExtractedOrInlinedMethod);
			refactorings.add(refactoring);
		}
		if(variableDeclaration1.isFinal() != variableDeclaration2.isFinal()) {
			if(variableDeclaration2.isFinal()) {
				AddVariableModifierRefactoring refactoring = new AddVariableModifierRefactoring("final", variableDeclaration1, variableDeclaration2, operation1, operation2, insideExtractedOrInlinedMethod);
				refactorings.add(refactoring);
			}
			else if(variableDeclaration1.isFinal()) {
				RemoveVariableModifierRefactoring refactoring = new RemoveVariableModifierRefactoring("final", variableDeclaration1, variableDeclaration2, operation1, operation2, insideExtractedOrInlinedMethod);
				refactorings.add(refactoring);
			}
		}
	}

	private boolean fieldAssignmentToPreviouslyExistingAttribute(Set<AbstractCodeMapping> mappings) {
		if(mappings.size() == 1) {
			AbstractCodeMapping mapping = mappings.iterator().next();
			String fragment1 = mapping.getFragment1().getString();
			String fragment2 = mapping.getFragment2().getString();
			if(fragment1.contains(LANG1.ASSIGNMENT) && fragment1.endsWith(LANG1.STATEMENT_TERMINATION) && fragment2.contains(LANG2.ASSIGNMENT) && fragment2.endsWith(LANG2.STATEMENT_TERMINATION)) {
				String value1 = fragment1.substring(fragment1.indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length(), fragment1.lastIndexOf(LANG1.STATEMENT_TERMINATION));
				String value2 = fragment2.substring(fragment2.indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), fragment2.lastIndexOf(LANG2.STATEMENT_TERMINATION));
				String attribute1 = PrefixSuffixUtils.normalize(fragment1.substring(0, fragment1.indexOf(LANG1.ASSIGNMENT)), LANG1);
				String attribute2 = PrefixSuffixUtils.normalize(fragment2.substring(0, fragment2.indexOf(LANG2.ASSIGNMENT)), LANG2);
				if(value1.equals(attribute1) && classDiff != null && classDiff.getOriginalClass().containsAttributeWithName(attribute1) && classDiff.getNextClass().containsAttributeWithName(attribute1)) {
					return true;
				}
				if(value2.equals(attribute2) && classDiff != null && classDiff.getOriginalClass().containsAttributeWithName(attribute2) && classDiff.getNextClass().containsAttributeWithName(attribute2)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean fieldAssignmentWithPreviouslyExistingParameter(Set<AbstractCodeMapping> mappings) {
		if(mappings.size() == 1) {
			AbstractCodeMapping mapping = mappings.iterator().next();
			String fragment1 = mapping.getFragment1().getString();
			String fragment2 = mapping.getFragment2().getString();
			if(fragment1.contains(LANG1.ASSIGNMENT) && fragment1.endsWith(LANG1.STATEMENT_TERMINATION) && fragment2.contains(LANG2.ASSIGNMENT) && fragment2.endsWith(LANG2.STATEMENT_TERMINATION)) {
				String value1 = fragment1.substring(fragment1.indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length(), fragment1.lastIndexOf(LANG1.STATEMENT_TERMINATION));
				String value2 = fragment2.substring(fragment2.indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), fragment2.lastIndexOf(LANG2.STATEMENT_TERMINATION));
				if(parameterNameList1.contains(value1) && parameterNameList2.contains(value1) && operationDiff != null) {
					for(VariableDeclaration addedParameter : operationDiff.getAddedParameters()) {
						if(addedParameter.getVariableName().equals(value2)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	//a variable replaced with the same-name member of another variable, as the receiver or as an argument in the same position of a call,
	//i.e., heapDumpFile -> heapDump in heapDumpFile.exists() -> heapDump.heapDumpFile.exists() and MemoryMappedFileBuffer(heapDumpFile) -> MemoryMappedFileBuffer(heapDump.heapDumpFile)
	private Set<Replacement> replacementsWithMemberOfNewVariable() {
		Set<Replacement> replacements = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : mappings) {
			for(Replacement replacement : mapping.getReplacements()) {
				if(replacement instanceof MethodInvocationReplacement methodInvocationReplacement) {
					replacements.addAll(replacementsWithMemberOfNewVariable(methodInvocationReplacement.getInvokedOperationBefore(), methodInvocationReplacement.getInvokedOperationAfter(),
							mapping.getFragment1().getVariables(), mapping.getFragment2().getVariables()));
				}
			}
		}
		return replacements;
	}

	private Set<Replacement> replacementsWithMemberOfNewVariable(AbstractCall invocation1, AbstractCall invocation2, List<LeafExpression> variables1, List<LeafExpression> variables2) {
		Set<Replacement> replacements = new LinkedHashSet<>();
		if(invocation1.getExpression() != null && invocation2.getExpression() != null) {
			Replacement replacement = replacementWithMemberOfNewVariable(invocation1.getExpression(), invocation2.getExpression(), variables1, variables2);
			if(replacement != null) {
				replacements.add(replacement);
			}
		}
		if(invocation1.identicalName(invocation2) && invocation1.arguments().size() == invocation2.arguments().size()) {
			for(int i=0; i<invocation1.arguments().size(); i++) {
				Replacement replacement = replacementWithMemberOfNewVariable(invocation1.arguments().get(i), invocation2.arguments().get(i), variables1, variables2);
				if(replacement != null) {
					replacements.add(replacement);
				}
			}
		}
		return replacements;
	}

	private Replacement replacementWithMemberOfNewVariable(String before, String after, List<LeafExpression> variables1, List<LeafExpression> variables2) {
		String suffix = "." + before;
		if(after.endsWith(suffix) && after.length() > suffix.length()) {
			String newVariable = after.substring(0, after.length() - suffix.length());
			if(!newVariable.equals(before) && variables1.stream().anyMatch(variable -> variable.getString().equals(before)) &&
					variables2.stream().anyMatch(variable -> variable.getString().equals(newVariable))) {
				return new Replacement(before, newVariable, ReplacementType.VARIABLE_NAME, true);
			}
		}
		return null;
	}

	private static boolean propertyOfCallResult(AbstractCodeMapping mapping, Replacement replacement) {
		return mapping.getFragment1().getMethodInvocations().stream().noneMatch(call -> call.actualString().equals(replacement.getBefore())) &&
				mapping.getFragment2().getMethodInvocations().stream().noneMatch(call -> call.actualString().equals(replacement.getAfter()));
	}

	private Map<Replacement, Set<AbstractCodeMapping>> getReplacementOccurrenceMap(ReplacementType type) {
		Map<Replacement, Set<AbstractCodeMapping>> map = new LinkedHashMap<Replacement, Set<AbstractCodeMapping>>();
		for(AbstractCodeMapping mapping : mappings) {
			List<LeafExpression> variables1 = mapping.getFragment1().getVariables();
			List<LeafExpression> variables2 = mapping.getFragment2().getVariables();
			for(Replacement replacement : mapping.getReplacements()) {
				if(replacement.getType().equals(type) && !returnVariableMapping(mapping, replacement) &&
						!containsMethodInvocationReplacementWithDifferentExpressionNameAndArguments(mapping.getReplacements()) &&
						replacementNotInsideMethodSignatureOfAnonymousClass(mapping, replacement)) {
					if(map.containsKey(replacement)) {
						map.get(replacement).add(mapping);
					}
					else {
						Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
						list.add(mapping);
						map.put(replacement, list);
					}
				}
				//an element replaced by a property of a call result is evidence for the array, i.e., keys -> pq.top().current().key in keys[0] -> pq.top().current().key
				else if(replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_ARRAY_ACCESS) ||
						(replacement.getType().equals(ReplacementType.ARRAY_ACCESS_REPLACED_WITH_METHOD_INVOCATION) && propertyOfCallResult(mapping, replacement))) {
					String before = replacement.getBefore().contains("[") ? replacement.getBefore().substring(0, replacement.getBefore().indexOf("[")) : replacement.getBefore();
					String after = replacement.getAfter().contains("[") ? replacement.getAfter().substring(0, replacement.getAfter().indexOf("[")) : replacement.getAfter();
					Replacement variableReplacement = new Replacement(before, after, ReplacementType.VARIABLE_NAME, true);
					if(!returnVariableMapping(mapping, replacement) &&
							!containsMethodInvocationReplacementWithDifferentExpressionNameAndArguments(mapping.getReplacements()) &&
							replacementNotInsideMethodSignatureOfAnonymousClass(mapping, replacement)) {
						if(map.containsKey(variableReplacement)) {
							map.get(variableReplacement).add(mapping);
						}
						else {
							Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
							list.add(mapping);
							map.put(variableReplacement, list);
						}
					}
				}
				//a call of a function-typed attribute, whose name changed, is a reference to the renamed attribute,
				//i.e., getLocked(newHoverGameObject) -> isLocked(newHoverGameObject) for the C# property Func<GameObject, bool> getLocked renamed to isLocked (EditorXR b5376c87)
				else if(type.equals(ReplacementType.VARIABLE_NAME) && replacement instanceof MethodInvocationReplacement methodInvocationReplacement &&
						calledAttributeRenamed(methodInvocationReplacement) &&
						!returnVariableMapping(mapping, replacement) && replacementNotInsideMethodSignatureOfAnonymousClass(mapping, replacement)) {
					Replacement variableReplacement = new Replacement(methodInvocationReplacement.getInvokedOperationBefore().getName(),
							methodInvocationReplacement.getInvokedOperationAfter().getName(), ReplacementType.VARIABLE_NAME, true);
					if(map.containsKey(variableReplacement)) {
						map.get(variableReplacement).add(mapping);
					}
					else {
						Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
						list.add(mapping);
						map.put(variableReplacement, list);
					}
				}
				else if(replacement instanceof MethodInvocationReplacement) {
					MethodInvocationReplacement methodInvocationReplacement = (MethodInvocationReplacement)replacement;
					AbstractCall invocation1 = methodInvocationReplacement.getInvokedOperationBefore();
					AbstractCall invocation2 = methodInvocationReplacement.getInvokedOperationAfter();
					boolean matchesMovedMethod = false;
					if(modelDiff != null && callSiteOperation != null) {
						for(Refactoring r : modelDiff.getDetectedRefactorings()) {
							if(r instanceof MoveOperationRefactoring move) {
								if(invocation2.matchesOperation(move.getMovedOperation(), callSiteOperation, classDiff, modelDiff)) {
									matchesMovedMethod = true;
									break;
								}
							}
						}
					}
					if((invocation1.getName().equals(invocation2.getName()) || matchesMovedMethod) && invocation1.arguments().size() == invocation2.arguments().size()) {
						Set<String> argumentIntersection = invocation1.argumentIntersection(invocation2);
						int argumentsInSamePosition = 0;
						for(String arg : argumentIntersection) {
							int index1 = invocation1.arguments().indexOf(arg);
							int index2 = invocation2.arguments().indexOf(arg);
							if(index1 == index2) {
								argumentsInSamePosition++;
							}
						}
						for(int i=0; i<invocation1.arguments().size(); i++) {
							String argument1 = invocation1.arguments().get(i);
							String argument2 = invocation2.arguments().get(i);
							if(argument1.contains("[") || argument2.contains("[")) {
								String before = argument1.contains("[") ? argument1.substring(0, argument1.indexOf("[")) : argument1;
								String after = argument2.contains("[") ? argument2.substring(0, argument2.indexOf("[")) : argument2;
								if(!before.equals(after)) {
									Replacement variableReplacement = new Replacement(before, after, ReplacementType.VARIABLE_NAME, true);
									if(!returnVariableMapping(mapping, replacement) &&
											!containsMethodInvocationReplacementWithDifferentExpressionNameAndArguments(mapping.getReplacements()) &&
											replacementNotInsideMethodSignatureOfAnonymousClass(mapping, replacement)) {
										if(map.containsKey(variableReplacement)) {
											map.get(variableReplacement).add(mapping);
										}
										else {
											Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
											list.add(mapping);
											map.put(variableReplacement, list);
										}
									}
								}
							}
							List<String> tokens1 = Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(argument1));
							List<String> tokens2 = Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(argument2));
							if(tokens1.size() > 0 && tokens2.size() > 0) {
								String first1 = tokens1.get(0);
								String first2 = tokens2.get(0);
								if(first1.startsWith(LANG1.THIS_DOT) && first2.startsWith(LANG2.THIS_DOT)) {
									String attribute1 = PrefixSuffixUtils.normalize(first1, LANG1);
									String attribute2 = PrefixSuffixUtils.normalize(first2, LANG2);
									Replacement variableReplacement = new Replacement(attribute1, attribute2, ReplacementType.VARIABLE_NAME, true);
									if(map.containsKey(variableReplacement)) {
										map.get(variableReplacement).add(mapping);
									}
									else {
										Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
										list.add(mapping);
										map.put(variableReplacement, list);
									}
								}
								else if(argumentsInSamePosition == invocation1.arguments().size()-1 &&
										tokens1.size() == 1 && tokens2.size() == 1 && !first1.equals(first2) &&
										!first1.contains(".") && !first2.contains(".") &&
										variables1.stream().anyMatch(variable -> variable.getString().equals(first1)) &&
										variables2.stream().anyMatch(variable -> variable.getString().equals(first2))) {
									Replacement variableReplacement = new Replacement(first1, first2, ReplacementType.VARIABLE_NAME, true);
									if(map.containsKey(variableReplacement)) {
										map.get(variableReplacement).add(mapping);
									}
									else {
										Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
										list.add(mapping);
										map.put(variableReplacement, list);
									}
								}
							}
						}
						if(!insideExtractedOrInlinedMethod && invocation1.getExpression() != null && invocation2.getExpression() != null && !invocation1.identicalExpression(invocation2) && invocation1.equalArguments(invocation2)) {
							String expression1 = invocation1.getExpression().endsWith("?") ? invocation1.getExpression().substring(0, invocation1.getExpression().length()-1) : invocation1.getExpression();
							String expression2 = invocation2.getExpression().endsWith("?") ? invocation2.getExpression().substring(0, invocation2.getExpression().length()-1) : invocation2.getExpression();
							if(variables1.stream().anyMatch(variable -> variable.getString().equals(expression1)) &&
									variables2.stream().anyMatch(variable -> variable.getString().equals(expression2))) {
								Replacement variableReplacement = new Replacement(expression1, expression2, ReplacementType.VARIABLE_NAME, true);
								if(map.containsKey(variableReplacement)) {
									map.get(variableReplacement).add(mapping);
								}
								else {
									Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
									list.add(mapping);
									map.put(variableReplacement, list);
								}
							}
						}
					}
					else if(replacement.getType().equals(ReplacementType.METHOD_INVOCATION_NAME)) {
						Replacement variableReplacement = new Replacement(replacement.getBefore(), replacement.getAfter(), ReplacementType.VARIABLE_NAME, true);
						if(map.containsKey(variableReplacement)) {
							map.get(variableReplacement).add(mapping);
						}
						else {
							Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
							list.add(mapping);
							map.put(variableReplacement, list);
						}
					}
					else if(invocation1.getExpression() != null && invocation1.identicalExpression(invocation2) && invocation1.arguments().size() == invocation2.arguments().size()) {
						//a variable passed in the same position of a call replaced on the same receiver joins the variables of the same statement replaced with the argument of the new call,
						//i.e., FILE_PATH -> EVENT_BYTES in dataBuilder.putString(FILE_PATH, file.absolutePath).putLong(DURATION_MILLIS, durationMillis).putString(REASON, reason) -> dataBuilder.putByteArray(EVENT_BYTES, toByteArray())
						for(int i=0; i<invocation1.arguments().size(); i++) {
							String argument1 = invocation1.arguments().get(i);
							String argument2 = invocation2.arguments().get(i);
							if(!argument1.equals(argument2) &&
									variables1.stream().anyMatch(variable -> variable.getString().equals(argument1)) &&
									variables2.stream().anyMatch(variable -> variable.getString().equals(argument2)) &&
									mapping.getReplacements().stream().anyMatch(r -> r.getType().equals(type) && r.getAfter().equals(argument2) && !r.getBefore().equals(argument1)) &&
									!returnVariableMapping(mapping, replacement) &&
									replacementNotInsideMethodSignatureOfAnonymousClass(mapping, replacement)) {
								Replacement variableReplacement = new Replacement(argument1, argument2, ReplacementType.VARIABLE_NAME, true);
								if(map.containsKey(variableReplacement)) {
									map.get(variableReplacement).add(mapping);
								}
								else {
									Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
									list.add(mapping);
									map.put(variableReplacement, list);
								}
							}
						}
					}
				}
				else if(replacement instanceof VariableReplacementWithMethodInvocation) {
					VariableReplacementWithMethodInvocation variableReplacedWithMethod = (VariableReplacementWithMethodInvocation)replacement;
					AbstractCall invocation = variableReplacedWithMethod.getInvokedOperation();
					String variable = null;
					if(variableReplacedWithMethod.getDirection().equals(Direction.VARIABLE_TO_INVOCATION)) {
						variable = variableReplacedWithMethod.getBefore();
					}
					else if(variableReplacedWithMethod.getDirection().equals(Direction.INVOCATION_TO_VARIABLE)) {
						variable = variableReplacedWithMethod.getAfter();
					}
					if(variable != null && variable.endsWith(".length")) {
						if((invocation.getName().equals("size") || invocation.getName().equals("length")) && invocation.arguments().size() == 0 && invocation.getExpression() != null) {
							Replacement variableReplacement = null;
							if(variableReplacedWithMethod.getDirection().equals(Direction.VARIABLE_TO_INVOCATION)) {
								String before = variable.substring(0, variable.indexOf(".length"));
								String after = invocation.getExpression();
								if(!before.equals(after)) {
									variableReplacement = new Replacement(before, after, ReplacementType.VARIABLE_NAME, true);
								}
							}
							else if(variableReplacedWithMethod.getDirection().equals(Direction.INVOCATION_TO_VARIABLE)) {
								String before = invocation.getExpression();
								String after = variable.substring(0, variable.indexOf(".length"));
								if(!before.equals(after)) {
									variableReplacement = new Replacement(before, after, ReplacementType.VARIABLE_NAME, true);
								}
							}
							if(variableReplacement != null && !returnVariableMapping(mapping, replacement) &&
									!containsMethodInvocationReplacementWithDifferentExpressionNameAndArguments(mapping.getReplacements()) &&
									replacementNotInsideMethodSignatureOfAnonymousClass(mapping, replacement)) {
								if(map.containsKey(variableReplacement)) {
									map.get(variableReplacement).add(mapping);
								}
								else {
									Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
									list.add(mapping);
									map.put(variableReplacement, list);
								}
							}
						}
					}
					String getPrefix = "get";
					//a getter name continues with the attribute name, i.e., getName() for name, and not get() in JavaScript (uwazi 6afa7f03)
					if(invocation.getName().startsWith(getPrefix) && invocation.getName().length() > getPrefix.length() && invocation.arguments().size() == 0 && (invocation.getExpression() == null || invocation.getExpression().equals(LANG1.THIS) || invocation.getExpression().equals(LANG2.THIS))) {
						Replacement variableReplacement = null;
						if(variableReplacedWithMethod.getDirection().equals(Direction.VARIABLE_TO_INVOCATION)) {
							String before = variable;
							String after = invocation.getName().substring(getPrefix.length());
							String lowerCaseFirstLetter = Character.toLowerCase(after.charAt(0)) + after.substring(1, after.length());
							String attributeNameAfter = null;
							if(modelDiff != null) {
								for(UMLAttribute attribute : modelDiff.getAddedAttributesInCommonClasses()) {
									if(attribute.getName().equals(lowerCaseFirstLetter) || attribute.getName().equals("_" + lowerCaseFirstLetter)) {
										attributeNameAfter = attribute.getName();
										break;
									}
								}
							}
							if(attributeNameAfter != null && !before.equals(attributeNameAfter)) {
								variableReplacement = new Replacement(before, attributeNameAfter, ReplacementType.VARIABLE_NAME, true);
							}
						}
						else if(variableReplacedWithMethod.getDirection().equals(Direction.INVOCATION_TO_VARIABLE)) {
							String before = invocation.getName().substring(getPrefix.length());
							String lowerCaseFirstLetter = Character.toLowerCase(before.charAt(0)) + before.substring(1, before.length());
							String after = variable;
							String attributeNameBefore = null;
							if(modelDiff != null) {
								for(UMLAttribute attribute : modelDiff.getRemovedAttributesInCommonClasses()) {
									if(attribute.getName().equals(lowerCaseFirstLetter) || attribute.getName().equals("_" + lowerCaseFirstLetter)) {
										attributeNameBefore = attribute.getName();
										break;
									}
								}
							}
							if(attributeNameBefore != null && !attributeNameBefore.equals(after)) {
								variableReplacement = new Replacement(attributeNameBefore, after, ReplacementType.VARIABLE_NAME, true);
							}
						}
						if(variableReplacement != null && !returnVariableMapping(mapping, replacement) &&
								!containsMethodInvocationReplacementWithDifferentExpressionNameAndArguments(mapping.getReplacements()) &&
								replacementNotInsideMethodSignatureOfAnonymousClass(mapping, replacement)) {
							if(map.containsKey(variableReplacement)) {
								map.get(variableReplacement).add(mapping);
							}
							else {
								Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
								list.add(mapping);
								map.put(variableReplacement, list);
							}
						}
					}
					if(invocation.getName().startsWith("to") && invocation.getExpression() != null && !variable.equals(invocation.getExpression())) {
						Replacement variableReplacement = new Replacement(variable, invocation.getExpression(), ReplacementType.VARIABLE_NAME, true);
						if(!returnVariableMapping(mapping, replacement) &&
								!containsMethodInvocationReplacementWithDifferentExpressionNameAndArguments(mapping.getReplacements()) &&
								replacementNotInsideMethodSignatureOfAnonymousClass(mapping, replacement)) {
							if(map.containsKey(variableReplacement)) {
								map.get(variableReplacement).add(mapping);
							}
							else {
								Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
								list.add(mapping);
								map.put(variableReplacement, list);
							}
						}
					}
				}
			}
			List<AbstractCall> methodInvocations1 = mapping.getFragment1().getMethodInvocations();
			List<AbstractCall> methodInvocations2 = mapping.getFragment2().getMethodInvocations();
			if(methodInvocations1.size() == methodInvocations2.size() && variables1.size() == variables2.size() && !insideExtractedOrInlinedMethod) {
				for(int i=0; i<methodInvocations1.size(); i++) {
					AbstractCall call1 = methodInvocations1.get(i);
					AbstractCall call2 = methodInvocations2.get(i);
					if(call1.arguments().size() == call2.arguments().size()) {
						for(int j=0; j<variables1.size(); j++) {
							LeafExpression variable1 = variables1.get(j);
							LeafExpression variable2 = variables2.get(j);
							String string1 = variable1.getString();
							String string2 = variable2.getString();
							if(call1.arguments().contains(string1) && call2.arguments().contains(string2) &&
									call1.arguments().indexOf(string1) == call2.arguments().indexOf(string2)) {
								if(!string1.equals(string2)) {
									Replacement variableReplacement = new Replacement(string1, string2, ReplacementType.VARIABLE_NAME, true);
									if(map.containsKey(variableReplacement)) {
										map.get(variableReplacement).add(mapping);
									}
									else {
										Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
										list.add(mapping);
										map.put(variableReplacement, list);
									}
									break;
								}
							}
						}
					}
				}
			}
		}
		return map;
	}

	private Map<Replacement, Set<AbstractCodeMapping>> getVariableDeclarationReplacementOccurrenceMap() {
		Map<Replacement, Set<AbstractCodeMapping>> map = new LinkedHashMap<Replacement, Set<AbstractCodeMapping>>();
		for(AbstractCodeMapping mapping : mappings) {
			for(Replacement replacement : mapping.getReplacements()) {
				if((replacement.getType().equals(ReplacementType.VARIABLE_NAME) || replacement.getType().equals(ReplacementType.VARIABLE_DECLARATION) || replacement.getType().equals(ReplacementType.METHOD_INVOCATION_NAME)) && !returnVariableMapping(mapping, replacement) &&
						!containsMethodInvocationReplacementWithDifferentExpressionNameAndArguments(mapping.getReplacements()) &&
						replacementNotInsideMethodSignatureOfAnonymousClass(mapping, replacement)) {
					String before = new String(replacement.getBefore());
					String after = new String(replacement.getAfter());
					if(before.contains(".") && after.contains(".")) {
						before = before.substring(0, before.indexOf("."));
						after = after.substring(0, after.indexOf("."));
					}
					SimpleEntry<VariableDeclaration, VariableDeclarationContainer> v1 = getVariableDeclaration1(before, replacement, mapping);
					SimpleEntry<VariableDeclaration, VariableDeclarationContainer> v2 = getVariableDeclaration2(after, replacement, mapping);
					if(v1 != null && v2 != null && !v1.getKey().getVariableName().equals(v2.getKey().getVariableName())) {
						VariableDeclarationReplacement r = new VariableDeclarationReplacement(v1.getKey(), v2.getKey(), v1.getValue(), v2.getValue());
						if(map.containsKey(r)) {
							map.get(r).add(mapping);
						}
						else {
							Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
							list.add(mapping);
							map.put(r, list);
						}
					}
				}
				else if(replacement instanceof MethodInvocationReplacement methodInvocationReplacement && 
						replacement.getType().equals(ReplacementType.METHOD_INVOCATION_NAME_AND_EXPRESSION) && !returnVariableMapping(mapping, replacement) && replacementNotInsideMethodSignatureOfAnonymousClass(mapping, replacement)) {
					AbstractCall call1 = methodInvocationReplacement.getInvokedOperationBefore();
					AbstractCall call2 = methodInvocationReplacement.getInvokedOperationAfter();
					for(Replacement r : map.keySet()) {
						VariableDeclarationReplacement var = (VariableDeclarationReplacement)r;
						if(call1.arguments().contains(var.getVariableDeclaration1().getVariableName()) && call2.getExpression() != null && call2.getExpression().startsWith(var.getVariableDeclaration2().getVariableName())) {
							map.get(var).add(mapping);
						}
					}
				}
			}
			if(mapping.getReplacements().isEmpty() && mapping.getFragment1().getVariableDeclarations().size() > 0 && mapping.getFragment2().getVariableDeclarations().size() > 0 && !traditionalForWithEnhancedFor(mapping)) {
				if(mapping.getFragment1().getVariableDeclarations().size() == 1 && mapping.getFragment2().getVariableDeclarations().size() == 1) {
					VariableDeclaration v1 = mapping.getFragment1().getVariableDeclarations().get(0);
					VariableDeclaration v2 = mapping.getFragment2().getVariableDeclarations().get(0);
					if(!v1.getVariableName().equals(v2.getVariableName())) {
						VariableDeclarationReplacement r = new VariableDeclarationReplacement(v1, v2, operation1, operation2);
						mapping.addReplacement(r.getVariableNameReplacement());
						if(map.containsKey(r)) {
							map.get(r).add(mapping);
						}
						else {
							Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
							list.add(mapping);
							map.put(r, list);
						}
					}
				}
				else {
					VariableDeclaration v1 = mapping.getFragment1().getVariableDeclarations().get(0);
					VariableDeclaration v2 = mapping.getFragment2().getVariableDeclarations().get(0);
					boolean matchFound = false;
					for(VariableDeclaration vd2 : mapping.getFragment2().getVariableDeclarations()) {
						if(vd2.getVariableName().equals(v1.getVariableName())) {
							matchFound = true;
						}
					}
					for(VariableDeclaration vd1 : mapping.getFragment1().getVariableDeclarations()) {
						if(vd1.getVariableName().equals(v2.getVariableName())) {
							matchFound = true;
						}
					}
					if(!matchFound && !v1.getVariableName().equals(v2.getVariableName())) {
						VariableDeclarationReplacement r = new VariableDeclarationReplacement(v1, v2, operation1, operation2);
						mapping.addReplacement(r.getVariableNameReplacement());
						if(map.containsKey(r)) {
							map.get(r).add(mapping);
						}
						else {
							Set<AbstractCodeMapping> list = new LinkedHashSet<AbstractCodeMapping>();
							list.add(mapping);
							map.put(r, list);
						}
					}
				}
			}
		}
		if(operationDiff != null) {
			List<UMLParameterDiff> allParameterDiffs = new ArrayList<UMLParameterDiff>();
			for(UMLParameterDiff parameterDiff : operationDiff.getParameterDiffList()) {
				if(parameterDiff.isNameChanged()) {
					allParameterDiffs.add(parameterDiff);
				}
			}
			List<UMLParameterDiff> matchedParameterDiffs = new ArrayList<UMLParameterDiff>();
			for(UMLParameterDiff parameterDiff : allParameterDiffs) {
				for(Replacement replacement : map.keySet()) {
					VariableDeclarationReplacement vdR = (VariableDeclarationReplacement)replacement;
					if(parameterDiff.getRemovedParameter().getVariableDeclaration().equals(vdR.getVariableDeclaration1()) &&
							parameterDiff.getAddedParameter().getVariableDeclaration().equals(vdR.getVariableDeclaration2())) {
						matchedParameterDiffs.add(parameterDiff);
						break;
					}
				}
			}
			Set<VariableDeclarationReplacement> keysToBeRemoved = new LinkedHashSet<VariableDeclarationReplacement>();
			for(UMLParameterDiff parameterDiff : matchedParameterDiffs) {
				for(Replacement replacement : map.keySet()) {
					VariableDeclarationReplacement vdR = (VariableDeclarationReplacement)replacement;
					if(parameterDiff.getRemovedParameter().getVariableDeclaration().equals(vdR.getVariableDeclaration1()) &&
							!parameterDiff.getAddedParameter().getVariableDeclaration().equals(vdR.getVariableDeclaration2())) {
						keysToBeRemoved.add(vdR);
					}
					else if(!parameterDiff.getRemovedParameter().getVariableDeclaration().equals(vdR.getVariableDeclaration1()) &&
							parameterDiff.getAddedParameter().getVariableDeclaration().equals(vdR.getVariableDeclaration2())) {
						keysToBeRemoved.add(vdR);
					}
				}
			}
			for(VariableDeclarationReplacement key : keysToBeRemoved) {
				map.remove(key);
			}
		}
		return map;
	}

	private boolean returnVariableMapping(AbstractCodeMapping mapping, Replacement replacement) {
		boolean constantReplacement = replacement.getBefore().toUpperCase().equals(replacement.getBefore()) &&
				replacement.getAfter().toUpperCase().equals(replacement.getAfter());
		if(!operation1.isDeclaredInAnonymousClass() && !operation2.isDeclaredInAnonymousClass() && (!operation1.equals(operation2) || identicalChildMapper()) && !constantReplacement) {
			return mapping.getFragment1().getString().equals(LANG1.RETURN_SPACE + replacement.getBefore() + LANG1.STATEMENT_TERMINATION) &&
					mapping.getFragment2().getString().equals(LANG2.RETURN_SPACE + replacement.getAfter() + LANG2.STATEMENT_TERMINATION);
		}
		return false;
	}

	private boolean identicalChildMapper() {
		if(mapper.getChildMappers().size() > 0) {
			UMLOperationBodyMapper childMapper = mapper.getChildMappers().iterator().next();
			if(childMapper.getContainer1().getBody() != null && childMapper.getContainer1().getBodyHashCode() == childMapper.getContainer2().getBodyHashCode()) {
				return true;
			}
		}
		return false;
	}

	private boolean containsMethodInvocationReplacementWithDifferentExpressionNameAndArguments(Set<Replacement> replacements) {
		for(Replacement replacement : replacements) {
			if(replacement instanceof MethodInvocationReplacement) {
				MethodInvocationReplacement r = (MethodInvocationReplacement)replacement;
				if(r.differentExpressionNameAndArguments())
					return true;
			}
		}
		return false;
	}

	private boolean replacementNotInsideMethodSignatureOfAnonymousClass(AbstractCodeMapping mapping, Replacement replacement) {
		AbstractCodeFragment fragment1 = mapping.getFragment1();
		AbstractCodeFragment fragment2 = mapping.getFragment2();
		List<AnonymousClassDeclarationObject> anonymousClassDeclarations1 = fragment1.getAnonymousClassDeclarations();
		List<AnonymousClassDeclarationObject> anonymousClassDeclarations2 = fragment2.getAnonymousClassDeclarations();
		if(anonymousClassDeclarations1.size() > 0 && anonymousClassDeclarations2.size() > 0) {
			boolean replacementBeforeNotFoundInMethodSignature = false;
			String[] lines1 = fragment1.getString().split("\n");
			for(String line : lines1) {
				line = prepareLine(line);
				if(!Visitor.METHOD_SIGNATURE_PATTERN.matcher(line).matches() &&
						ReplacementUtil.contains(line, replacement.getBefore())) {
					replacementBeforeNotFoundInMethodSignature = true;
					break;
				}
			}
			boolean replacementAfterNotFoundInMethodSignature = false;
			String[] lines2 = fragment2.getString().split("\n");
			for(String line : lines2) {
				line = prepareLine(line);
				if(!Visitor.METHOD_SIGNATURE_PATTERN.matcher(line).matches() &&
						ReplacementUtil.contains(line, replacement.getAfter())) {
					replacementAfterNotFoundInMethodSignature = true;
					break;
				}
			}
			return replacementBeforeNotFoundInMethodSignature && replacementAfterNotFoundInMethodSignature;
		}
		for(UMLOperationBodyMapper lambdaMapper : mapping.getLambdaMappers()) {
			if(lambdaMapper.getOperationSignatureDiff().isPresent()) {
				UMLOperationDiff signatureDiff = lambdaMapper.getOperationSignatureDiff().get();
				List<String> parameterNameList1 = signatureDiff.getRemovedOperation().getParameterNameList();
				int index1 = parameterNameList1.indexOf(replacement.getBefore());
				List<String> parameterNameList2 = signatureDiff.getAddedOperation().getParameterNameList();
				int index2 = parameterNameList2.indexOf(replacement.getAfter());
				if(index1 != -1 && index2 != -1 && index1 != index2 && parameterNameList1.size() == parameterNameList2.size()) {
					return false;
				}
			}
		}
		return true;
	}

	public static String prepareLine(String line) {
		line = line.trim();
		if(line.startsWith("@Nullable")) {
			line = line.substring(9, line.length());
			line = line.trim();
		}
		if(line.startsWith("@Override")) {
			line = line.substring(9, line.length());
			line = line.trim();
		}
		if(line.contains("throws ")) {
			line = line.substring(0, line.indexOf("throws "));
		}
		return line;
	}

	private static boolean cyclicRename(Set<Replacement> finalConsistentRenames, Replacement replacement) {
		for(Replacement r : finalConsistentRenames) {
			if(replacement.getAfter().equals(r.getBefore()))
				return true;
			if(replacement.getBefore().equals(r.getAfter()))
				return true;
		}
		return false;
	}

	private Set<Replacement> allConsistentRenames(Map<Replacement, Set<AbstractCodeMapping>> replacementOccurrenceMap) {
		boolean variableDeclarationMappingFound = false;
		Set<Replacement> enhancedForParameterReplacements = new LinkedHashSet<>();
		for(Replacement r : replacementOccurrenceMap.keySet()) {
			Set<AbstractCodeMapping> mappings = replacementOccurrenceMap.get(r);
			for(AbstractCodeMapping mapping : mappings) {
				AbstractCodeFragment fragment1 = mapping.getFragment1();
				AbstractCodeFragment fragment2 = mapping.getFragment2();
				if(fragment1.getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT) &&
						fragment2.getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT)) {
					variableDeclarationMappingFound = true;
				}
				if(fragment1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
						fragment2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
					CompositeStatementObject comp1 = (CompositeStatementObject)fragment1;
					CompositeStatementObject comp2 = (CompositeStatementObject)fragment2;
					if(comp1.getExpressions().size() == comp2.getExpressions().size() && comp1.getExpressions().size() == 2 &&
							comp1.getVariableDeclarations().size() == comp2.getVariableDeclarations().size()) {
						if(comp1.getExpressions().get(1).getString().equals(comp2.getExpressions().get(1).getString()) &&
								comp1.getVariableDeclarations().get(0).getType() != null &&
								comp1.getVariableDeclarations().get(0).getType().equals(comp2.getVariableDeclarations().get(0).getType())) {
							if(!variableDeclarationMappingFound) {
								enhancedForParameterReplacements.add(r);
							}
						}
					}
				}
			}
		}
		for(Replacement r : enhancedForParameterReplacements) {
			Set<Replacement> renamesToBeRemoved = new LinkedHashSet<>();
			for(Replacement rename : replacementOccurrenceMap.keySet()) {
				if(!r.equals(rename) && (r.getBefore().equals(rename.getBefore()) || r.getAfter().equals(rename.getAfter()))) {
					renamesToBeRemoved.add(rename);
				}
			}
			for(Replacement rename : renamesToBeRemoved) {
				replacementOccurrenceMap.remove(rename);
			}
		}
		Set<Replacement> renames = replacementOccurrenceMap.keySet();
		Set<Replacement> allConsistentRenames = new LinkedHashSet<Replacement>();
		Set<Replacement> allInconsistentRenames = new LinkedHashSet<Replacement>();
		ConsistentReplacementDetector.updateRenames(allConsistentRenames, allInconsistentRenames, aliasedVariablesInOriginalMethod, aliasedVariablesInNextMethod, renames);
		int maxSupport = 0;
		Replacement topReplacement = null;
		boolean foundWithLessSupport = false;
		Set<AbstractCodeMapping> references = null;
		if(allInconsistentRenames.size() > 1 && !insideExtractedOrInlinedMethod) {
			for(Replacement r : allInconsistentRenames) {
				Set<AbstractCodeMapping> set = replacementOccurrenceMap.get(r);
				int support = set.size();
				if(support > maxSupport) {
					maxSupport = support;
					topReplacement = r;
					references = set;
				}
				else if(support > 0 && support == maxSupport) {
					foundWithLessSupport = false;
					break;
				}
				else if(support < maxSupport && references.containsAll(set)) {
					foundWithLessSupport = true;
				}
			}
		}
		if(foundWithLessSupport && topReplacement != null) {
			allInconsistentRenames.remove(topReplacement);
		}
		allConsistentRenames.removeAll(allInconsistentRenames);
		return allConsistentRenames;
	}

	private boolean replacementInLocalVariableDeclaration(Replacement replacement, Set<AbstractCodeMapping> set) {
		VariableDeclaration v1 = null;
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getReplacements().contains(replacement)) {
				v1 = mapping.getFragment1().searchVariableDeclaration(replacement.getBefore());
				break;
			}
		}
		VariableDeclaration v2 = null;
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getReplacements().contains(replacement)) {
				v2 = mapping.getFragment2().searchVariableDeclaration(replacement.getAfter());
				break;
			}
		}
		Set<VariableDeclaration> allVariableDeclarations1 = new LinkedHashSet<VariableDeclaration>();
		Set<VariableDeclaration> allVariableDeclarations2 = new LinkedHashSet<VariableDeclaration>();
		boolean onlyOneFragmentIncludesDeclarationInReferences = false;
		for(AbstractCodeMapping referenceMapping : set) {
			AbstractCodeFragment statement1 = referenceMapping.getFragment1();
			AbstractCodeFragment statement2 = referenceMapping.getFragment2();
			if(set.size() == 1) {
				if(statement1.getVariableDeclarations().contains(v1) && !statement2.getVariableDeclarations().contains(v2)) {
					if(v2 != null && v2.getInitializer() == null && !referenceMapping.isSplitVariableDeclaration()) {
						onlyOneFragmentIncludesDeclarationInReferences = true;
					}
				}
				if(!statement1.getVariableDeclarations().contains(v1) && statement2.getVariableDeclarations().contains(v2)) {
					if(v1 != null && v1.getInitializer() == null) {
						onlyOneFragmentIncludesDeclarationInReferences = true;
					}
				}
			}
			if(statement1 instanceof CompositeStatementObject && statement2 instanceof CompositeStatementObject &&
					statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
				CompositeStatementObject comp1 = (CompositeStatementObject)statement1;
				CompositeStatementObject comp2 = (CompositeStatementObject)statement2;
				allVariableDeclarations1.addAll(comp1.getAllVariableDeclarations());
				allVariableDeclarations2.addAll(comp2.getAllVariableDeclarations());
			}
			else if(statement1 instanceof AbstractExpression && statement2 instanceof AbstractExpression &&
					statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.LAMBDA_EXPRESSION_BODY) &&
					statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.LAMBDA_EXPRESSION_BODY)) {
				AbstractExpression expr1 = (AbstractExpression)statement1;
				AbstractExpression expr2 = (AbstractExpression)statement2;
				if(expr1.getLambdaOwner() != null) {
					allVariableDeclarations1.addAll(expr1.getLambdaOwner().getParameters());
				}
				if(expr2.getLambdaOwner() != null) {
					allVariableDeclarations2.addAll(expr2.getLambdaOwner().getParameters());
				}
			}
			else {
				boolean parentMappingFound = false;
				for(AbstractCodeMapping mapping : mappings) {
					AbstractCodeFragment s1 = mapping.getFragment1();
					AbstractCodeFragment s2 = mapping.getFragment2();
					if(s1 instanceof CompositeStatementObject && s2 instanceof CompositeStatementObject) {
						CompositeStatementObject comp1 = (CompositeStatementObject)s1;
						CompositeStatementObject comp2 = (CompositeStatementObject)s2;
						if(comp1.getStatements().contains(statement1) && comp2.getStatements().contains(statement2)) {
							parentMappingFound = true;
							allVariableDeclarations1.addAll(comp1.getAllVariableDeclarations());
							allVariableDeclarations2.addAll(comp2.getAllVariableDeclarations());
							break;
						}
						if(s1 instanceof TryStatementObject && s2 instanceof TryStatementObject) {
							TryStatementObject try1 = (TryStatementObject)s1;
							TryStatementObject try2 = (TryStatementObject)s2;
							if(try1.getFinallyClause() != null && try2.getFinallyClause() != null &&
									try1.getFinallyClause().getStatements().contains(statement1) && try2.getFinallyClause().getStatements().contains(statement2)) {
								parentMappingFound = true;
								allVariableDeclarations1.addAll(try1.getFinallyClause().getAllVariableDeclarations());
								allVariableDeclarations2.addAll(try2.getFinallyClause().getAllVariableDeclarations());
								break;
							}
						}
					}
				}
				if(!parentMappingFound) {
					allVariableDeclarations1.addAll(operation1.getAllVariableDeclarations());
					allVariableDeclarations2.addAll(operation2.getAllVariableDeclarations());
					break;
				}
			}
		}
		return v1 != null && v2 != null &&
				v1.equalVariableDeclarationKind(v2) && !onlyOneFragmentIncludesDeclarationInReferences &&
				!containsVariableDeclarationWithName(v1, allVariableDeclarations1, v2) &&
				(!containsVariableDeclarationWithName(v2, allVariableDeclarations2, v1) || operation2.loopWithVariables(v1.getVariableName(), v2.getVariableName()) != null) &&
				consistencyCheck(v1, v2, set);
	}

	private boolean consistencyCheck(VariableDeclaration v1, VariableDeclaration v2, Set<AbstractCodeMapping> set) {
		return !parameterOfEnclosingLambda(v1, v2) &&
				!variableAppearsInExtractedMethod(v1, v2) &&
				!variableAppearsInTheInitializerOfTheOtherVariable(v1, v2) &&
				!inconsistentVariableMapping(v1, v2, set);
	}

	//a lambda parameter is not renamed to the parameter of a new nested lambda, when the lambda enclosing it still declares the parameter, i.e., value is not renamed to pty in
	//map(|value| value.cols != cols) -> map(|value| { value.pty.as_ref().is_none_or(|pty| pty.cols != cols) }) (opencode 9b860751), and the reverse
	private boolean parameterOfEnclosingLambda(VariableDeclaration v1, VariableDeclaration v2) {
		return enclosingLambdaDeclares(v1, nestedScopesOfRemovedVariables, v2, nestedScopesOfAddedVariables) ||
				enclosingLambdaDeclares(v2, nestedScopesOfAddedVariables, v1, nestedScopesOfRemovedVariables);
	}

	//the enclosing lambda is the counterpart of the lambda declaring the parameter only at the same nesting depth, i.e., err is renamed to sqlError in
	//catch((error) => { ... catch(err => reject(err)) }) -> catch((err) => { ... catch(sqlError => reject(sqlError)) }) (bhima 989d21dc)
	private static boolean enclosingLambdaDeclares(VariableDeclaration parameter, Map<VariableDeclaration, VariableDeclarationContainer> nestedScopes,
			VariableDeclaration otherParameter, Map<VariableDeclaration, VariableDeclarationContainer> otherNestedScopes) {
		VariableDeclarationContainer lambda = nestedScopes.get(parameter);
		VariableDeclarationContainer otherLambda = otherNestedScopes.get(otherParameter);
		if(lambda instanceof LambdaExpressionObject && otherLambda instanceof LambdaExpressionObject) {
			for(Map.Entry<VariableDeclaration, VariableDeclarationContainer> entry : otherNestedScopes.entrySet()) {
				if(entry.getKey().getVariableName().equals(parameter.getVariableName()) && isEnclosingLambda(entry.getValue(), otherLambda) &&
						numberOfEnclosingLambdas(entry.getValue(), otherNestedScopes) == numberOfEnclosingLambdas(lambda, nestedScopes)) {
					return true;
				}
			}
		}
		return false;
	}

	private static long numberOfEnclosingLambdas(VariableDeclarationContainer lambda, Map<VariableDeclaration, VariableDeclarationContainer> nestedScopes) {
		return nestedScopes.values().stream().filter(scope -> isEnclosingLambda(scope, lambda)).distinct().count();
	}

	private static boolean isEnclosingLambda(VariableDeclarationContainer scope, VariableDeclarationContainer lambda) {
		return scope instanceof LambdaExpressionObject && scope != lambda && scope.getLocationInfo().subsumes(lambda.getLocationInfo());
	}

	private boolean variableAppearsInTheInitializerOfTheOtherVariable(VariableDeclaration v1, VariableDeclaration v2) {
		if(v1.getInitializer() != null) {
			if(v1.getInitializer().getString().equals(v2.getVariableName())) {
				return true;
			}
			if(v1.getInitializer().getTernaryOperatorExpressions().size() == 1) {
				TernaryOperatorExpression ternary = v1.getInitializer().getTernaryOperatorExpressions().get(0);
				boolean containedInTernary = false;
				for(LeafExpression variable : ternary.getThenExpression().getVariables()) {
					if(variable.getString().equals(v2.getVariableName())) {
						containedInTernary = true;
						break;
					}
				}
				if(!containedInTernary) {
					for(LeafExpression variable : ternary.getElseExpression().getVariables()) {
						if(variable.getString().equals(v2.getVariableName())) {
							containedInTernary = true;
							break;
						}
					}
				}
				if(containedInTernary) {
					boolean v2InitializerContainsThisReference = false;
					if(v2.getInitializer() != null) {
						for(LeafExpression variable : v2.getInitializer().getVariables()) {
							if(variable.getString().equals(LANG2.THIS_DOT + v2.getVariableName())) {
								v2InitializerContainsThisReference = true;
								break;
							}
						}
					}
					if(!v2InitializerContainsThisReference) {
						boolean skip = false;
						if(operationDiff != null) {
							for(UMLParameterDiff paramDiff : operationDiff.getParameterDiffList()) {
								if(paramDiff.getRemovedParameter().getVariableName().equals(v2.getVariableName())) {
									skip = true;
									break;
								}
							}
						}
						if(!skip) {
							return true;
						}
					}
				}
			}
		}
		if(v2.getInitializer() != null) {
			if(v2.getInitializer().getString().equals(v1.getVariableName())) {
				return true;
			}
			if(v2.getInitializer().getTernaryOperatorExpressions().size() == 1) {
				TernaryOperatorExpression ternary = v2.getInitializer().getTernaryOperatorExpressions().get(0);
				boolean containedInTernary = false;
				for(LeafExpression variable : ternary.getThenExpression().getVariables()) {
					if(variable.getString().equals(v1.getVariableName())) {
						containedInTernary = true;
						break;
					}
				}
				if(!containedInTernary) {
					for(LeafExpression variable : ternary.getElseExpression().getVariables()) {
						if(variable.getString().equals(v1.getVariableName())) {
							containedInTernary = true;
							break;
						}
					}
				}
				if(containedInTernary) {
					boolean v1InitializerContainsThisReference = false;
					if(v1.getInitializer() != null) {
						for(LeafExpression variable : v1.getInitializer().getVariables()) {
							if(variable.getString().equals(LANG1.THIS_DOT + v1.getVariableName())) {
								v1InitializerContainsThisReference = true;
								break;
							}
						}
					}
					if(!v1InitializerContainsThisReference) {
						boolean skip = false;
						if(operationDiff != null) {
							for(UMLParameterDiff paramDiff : operationDiff.getParameterDiffList()) {
								if(paramDiff.getAddedParameter().getVariableName().equals(v1.getVariableName())) {
									skip = true;
									break;
								}
							}
						}
						if(!skip) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private boolean traditionalForToEnhancedForMapping(AbstractCodeMapping mapping) {
		if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
				mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT)) {
			return true;
		}
		else if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) &&
				mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
			return true;
		}
		return false;
	}

	private boolean nullDeclarationOrDifferentCodeElementType(AbstractCodeFragment fragment, String variableName, VariableDeclaration otherVariable) {
		VariableDeclaration thisVariable = fragment.getVariableDeclaration(variableName);
		if(thisVariable == null) {
			return true;
		}
		else if(!thisVariable.getLocationInfo().getCodeElementType().equals(otherVariable.getLocationInfo().getCodeElementType())) {
			return true;
		}
		return false;
	}

	//Python has no variable shadowing within a function: another assignment to a local variable of the same function is a redefinition of the same variable,
	//modeled as another declaration with an overlapping scope, i.e., ss1 = None ... if ss1 is None: ss1 = tuple(self.sample_space())
	private static boolean pythonRedefinition(VariableDeclaration variable, VariableDeclaration other, VariableDeclarationContainer container) {
		if(!PathFileUtils.isPythonFile(variable.getLocationInfo().getFilePath())) {
			return false;
		}
		if(variable.isParameter() || variable.isAttribute() || other.isParameter() || other.isAttribute()) {
			return false;
		}
		List<VariableDeclaration> declarations = container.getAllVariableDeclarations();
		return declarations.contains(variable) && declarations.contains(other) &&
				pythonLocalDefinition(variable, container) && pythonLocalDefinition(other, container);
	}

	//an assignment, or the target of a for loop, i.e., for dataset, data in zip(datasets, data_list), which also assigns a local variable of the function
	private static boolean pythonLocalDefinition(VariableDeclaration variable, VariableDeclarationContainer container) {
		if(variable.getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT)) {
			return true;
		}
		if(container.getBody() != null) {
			for(CompositeStatementObject composite : container.getBody().getCompositeStatement().getInnerNodes()) {
				if(composite.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
						composite.getVariableDeclarations().contains(variable)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean inconsistentVariableMapping(VariableDeclaration v1, VariableDeclaration v2, Set<AbstractCodeMapping> set) {
		if(v1 != null && v2 != null) {
			for(AbstractCodeMapping mapping : mappings) {
				List<VariableDeclaration> variableDeclarations1 = mapping.getFragment1().getVariableDeclarations();
				List<VariableDeclaration> variableDeclarations2 = mapping.getFragment2().getVariableDeclarations();
				//a variable that the matched statement still declares is not renamed, i.e., value is not renamed to pty in
				//if let Ok(mut value) = info.write() -> if let Ok(mut value) = info.write() && let Some(pty) = value.pty.as_mut() (opencode 9b860751)
				if(variableDeclarations1.contains(v1) && variableDeclarations2.contains(v2) &&
						(variableDeclarations2.stream().anyMatch(v -> v.getVariableName().equals(v1.getVariableName())) ||
						variableDeclarations1.stream().anyMatch(v -> v.getVariableName().equals(v2.getVariableName())))) {
					return true;
				}
				if(variableDeclarations1.contains(v1)) {
					if(variableDeclarations2.size() > 0 && !variableDeclarations2.contains(v2) && nullDeclarationOrDifferentCodeElementType(mapping.getFragment2(), v2.getVariableName(), v1)) {
						if(!traditionalForToEnhancedForMapping(mapping)) {
							return true;
						}
					}
					else if(variableDeclarations2.size() == 0 && v1.getInitializer() != null &&
							mapping.getFragment2().getString().startsWith(v1.getInitializer().getString())) {
						return true;
					}
				}
				if(variableDeclarations2.contains(v2)) {
					if(variableDeclarations1.size() > 0 && !variableDeclarations1.contains(v1) && nullDeclarationOrDifferentCodeElementType(mapping.getFragment1(), v1.getVariableName(), v2)) {
						if(!traditionalForToEnhancedForMapping(mapping)) {
							return true;
						}
					}
					else if(variableDeclarations1.size() == 0 && v2.getInitializer() != null &&
							mapping.getFragment1().getString().startsWith(v2.getInitializer().getString())) {
						return true;
					}
				}
				if(mapping.isExact()) {
					for(AbstractCodeMapping referenceMapping : set) {
						AbstractCodeFragment statement1 = referenceMapping.getFragment1();
						AbstractCodeFragment statement2 = referenceMapping.getFragment2();
						boolean containsMapping = true;
						if(statement1 instanceof CompositeStatementObject && statement2 instanceof CompositeStatementObject &&
								statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
							CompositeStatementObject comp1 = (CompositeStatementObject)statement1;
							CompositeStatementObject comp2 = (CompositeStatementObject)statement2;
							containsMapping = comp1.contains(mapping.getFragment1()) && comp2.contains(mapping.getFragment2());
						}
						if(containsMapping && operation2.loopWithVariables(v1.getVariableName(), v2.getVariableName()) == null) {
							if(bothFragmentsUseVariable(v1, mapping) && v1.getScope().subsumes(mapping.getFragment1().getLocationInfo())) {
								VariableDeclaration otherV1 = mapping.getFragment1().getVariableDeclaration(v1.getVariableName());
								if(otherV1 != null) {
									VariableScope otherV1Scope = otherV1.getScope();
									VariableScope v1Scope = v1.getScope();
									if(otherV1Scope.overlaps(v1Scope) && !pythonRedefinition(v1, otherV1, operation1)) {
										return true;
									}
								}
								else if(set.size() == 1) {
									boolean skip = false;
									if(statement1.getParent() != null && statement2.getParent() != null && 
											statement1.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) &&
											statement2.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK)) {
										if(!statement1.getParent().contains(mapping.getFragment1()) && !statement2.getParent().contains(mapping.getFragment2())) {
											skip = true;
										}
									}
									if(!skip) {
										boolean anotherDeclarationFound = false;
										if(statement2.getParent() != null) {
											for(VariableDeclaration vd : statement2.getParent().getAllVariableDeclarations()) {
												if(vd.getVariableName().equals(v1.getVariableName()) && vd.getScope().subsumes(mapping.getFragment2().getLocationInfo())) {
													boolean extracted = false;
													for(UMLOperationBodyMapper childMapper : childMappers) {
														for(AbstractCodeMapping m : childMapper.getMappings()) {
															if(m.getFragment2().getVariableDeclarations().contains(vd)) {
																extracted = true;
																break;
															}
														}
													}
													if(!extracted) {
														anotherDeclarationFound = true;
														break;
													}
												}
											}
										}
										if(!anotherDeclarationFound) {
											return true;
										}
									}
								}
							}
							if(bothFragmentsUseVariable(v2, mapping) && v2.getScope().subsumes(mapping.getFragment2().getLocationInfo())) {
								VariableDeclaration otherV2 = mapping.getFragment2().getVariableDeclaration(v2.getVariableName());
								if(otherV2 != null) {
									VariableScope otherV2Scope = otherV2.getScope();
									VariableScope v2Scope = v2.getScope();
									if(otherV2Scope.overlaps(v2Scope) && !pythonRedefinition(v2, otherV2, operation2)) {
										return true;
									}
								}
								else if(deletedDeclarationWithSameNameInScope(v1, v2, mapping)) {
									return true;
								}
								else if(set.size() == 1) {
									boolean skip = false;
									if(statement1.getParent() != null && statement2.getParent() != null && 
											statement1.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) &&
											statement2.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK)) {
										if(!statement1.getParent().contains(mapping.getFragment1()) && !statement2.getParent().contains(mapping.getFragment2())) {
											skip = true;
										}
									}
									if(!skip) {
										boolean anotherDeclarationFound = false;
										if(statement1.getParent() != null) {
											for(VariableDeclaration vd : statement1.getParent().getAllVariableDeclarations()) {
												if(vd.getVariableName().equals(v2.getVariableName()) && vd.getScope().subsumes(mapping.getFragment1().getLocationInfo())) {
													boolean extracted = false;
													for(UMLOperationBodyMapper childMapper : childMappers) {
														for(AbstractCodeMapping m : childMapper.getMappings()) {
															if(m.getFragment1().getVariableDeclarations().contains(vd)) {
																extracted = true;
																break;
															}
														}
													}
													if(!extracted) {
														anotherDeclarationFound = true;
														break;
													}
												}
											}
										}
										if(!anotherDeclarationFound) {
											return true;
										}
									}
								}
							}
						}
					}
				}
			}
		}
		return false;
	}

	//v2 is used in an exact mapping, because a deleted variable with the same name and type was already in scope where v1 is declared
	private boolean deletedDeclarationWithSameNameInScope(VariableDeclaration v1, VariableDeclaration v2, AbstractCodeMapping mapping) {
		if(v1.isParameter() || v2.isParameter() || insideExtractedOrInlinedMethod) {
			return false;
		}
		for(VariableDeclaration declaration2 : operation2.getVariableDeclarationsInScope(mapping.getFragment2().getLocationInfo())) {
			if(declaration2.getVariableName().equals(v1.getVariableName())) {
				return false;
			}
		}
		for(VariableDeclaration declaration1 : operation1.getVariableDeclarationsInScope(mapping.getFragment1().getLocationInfo())) {
			if(declaration1 != v1 && declaration1.getVariableName().equals(v2.getVariableName()) && declaration1.equalType(v2) &&
					declaration1.getScope().subsumes(v1.getLocationInfo())) {
				for(AbstractCodeFragment leaf1 : nonMappedLeavesT1) {
					if(leaf1.getVariableDeclarations().contains(declaration1)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public static boolean bothFragmentsUseVariable(VariableDeclaration v1, AbstractCodeMapping mapping) {
		boolean containedInFragment1 = false;
		for(LeafExpression variable : mapping.getFragment1().getVariables()) {
			if(variable.getString().equals(v1.getVariableName())) {
				containedInFragment1 = true;
				break;
			}
		}
		boolean containedInFragment2 = false;
		for(LeafExpression variable : mapping.getFragment2().getVariables()) {
			if(variable.getString().equals(v1.getVariableName())) {
				containedInFragment2 = true;
				break;
			}
		}
		return containedInFragment1 && containedInFragment2;
	}

	private static boolean containsVariableDeclarationWithName(VariableDeclaration variableDeclaration, Set<VariableDeclaration> variableDeclarations, VariableDeclaration other) {
		for(VariableDeclaration declaration : variableDeclarations) {
			if(declaration.getVariableName().equals(other.getVariableName()) && declaration.equalVariableDeclarationKind(other) && !invokingExpressionOrWrappedAsArgument(declaration.getInitializer(), variableDeclaration)) {
				return true;
			}
		}
		return false;
	}

	private static boolean invokingExpressionOrWrappedAsArgument(AbstractExpression initializer, VariableDeclaration variableDeclaration) {
		if(initializer != null) {
			AbstractCall invocation = initializer.invocationCoveringEntireFragment();
			if(invocation != null) {
				if(invocation.arguments().contains(variableDeclaration.getVariableName())) {
					return true;
				}
				if(invocation.getExpression() != null && invocation.getExpression().equals(variableDeclaration.getVariableName())) {
					return true;
				}
			}
			AbstractCall creation = initializer.creationCoveringEntireFragment();
			if(creation != null) {
				if(creation.arguments().contains(variableDeclaration.getVariableName())) {
					return true;
				}
			}
			List<LeafExpression> castExpressions = initializer.getCastExpressions();
			for(LeafExpression castExpression : castExpressions) {
				if(castExpression.getString().contains(variableDeclaration.getVariableName())) {
					return true;
				}
			}
		}
		return false;
	}

	//the declaration of the new name in the mappings whose statements use the declaration of the old name, i.e., String result of the second of
	//if(ok) { int doubled = x * 2; total = doubled; } if(opt != null) { String doubled = opt.trim(); name = doubled; } with both doubled renamed to result,
	//the counter of a traditional for and the variable of an enhanced for are different variables, i.e., i of
	//for(int i=0; i < arr.length; i++) { pack(arr[i]); } and item of for(short item : arr) { pack(item); }, whose counterpart is arr[i]
	private static boolean traditionalForWithEnhancedFor(AbstractCodeMapping mapping) {
		CodeElementType type1 = mapping.getFragment1().getLocationInfo().getCodeElementType();
		CodeElementType type2 = mapping.getFragment2().getLocationInfo().getCodeElementType();
		return (type1.equals(CodeElementType.FOR_STATEMENT) && type2.equals(CodeElementType.ENHANCED_FOR_STATEMENT)) ||
				(type1.equals(CodeElementType.ENHANCED_FOR_STATEMENT) && type2.equals(CodeElementType.FOR_STATEMENT));
	}

	//instead of the first declaration of result for both declarations of doubled
	private VariableDeclaration counterpartDeclaration(Replacement replacement, VariableDeclaration declaration1, VariableDeclaration defaultDeclaration2) {
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getReplacements().contains(replacement) || replacement.isInferred()) {
				if(declaration1.equals(mapping.getFragment1().searchVariableDeclaration(replacement.getBefore()))) {
					VariableDeclaration declaration2 = mapping.getFragment2().searchVariableDeclaration(replacement.getAfter());
					if(declaration2 != null) {
						return declaration2;
					}
				}
			}
		}
		return defaultDeclaration2;
	}

	private Set<SimpleEntry<VariableDeclaration, VariableDeclarationContainer>> getVariableDeclaration1(Replacement replacement) {
		Set<SimpleEntry<VariableDeclaration, VariableDeclarationContainer>> set = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getReplacements().contains(replacement) || replacement.isInferred()) {
				VariableDeclaration vd = mapping.getFragment1().searchVariableDeclaration(replacement.getBefore());
				if(vd != null) {
					set.add(new SimpleEntry<>(vd, mapping.getOperation1()));
				}
			}
		}
		//a parameter of the function declaring the statements of the replacement, which is nested in the mapped container (see getVariableDeclaration2)
		if(set.isEmpty()) {
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping.getReplacements().contains(replacement) && mapping.getOperation1() != null && !mapping.getOperation1().equals(operation1)) {
					for(VariableDeclaration parameter : mapping.getOperation1().getParameterDeclarationList()) {
						if(parameter.getVariableName().equals(replacement.getBefore())) {
							set.add(new SimpleEntry<>(parameter, mapping.getOperation1()));
						}
					}
				}
			}
		}
		for(VariableDeclaration parameter : operation1.getParameterDeclarationList()) {
			if(parameter.getVariableName().equals(replacement.getBefore())) {
				set.add(new SimpleEntry<>(parameter, operation1));
			}
		}
		if(callSiteOperation != null && !mapper.getContainer1().equals(mapper.getParentMapper().getContainer1()) && mapper.getContainer2().equals(mapper.getParentMapper().getContainer2())) {
			//inline method scenario
			for(VariableDeclaration parameter : callSiteOperation.getParameterDeclarationList()) {
				if(parameter.getVariableName().equals(replacement.getBefore())) {
					set.add(new SimpleEntry<>(parameter, callSiteOperation));
				}
			}
		}
		return set;
	}

	private SimpleEntry<VariableDeclaration, VariableDeclarationContainer> getVariableDeclaration1(MergeVariableReplacement replacement, String variableName) {
		for(AbstractCodeMapping mapping : mappings) {
			Set<String> foundMergedVariables = new LinkedHashSet<String>();
			for(Replacement r : mapping.getReplacements()) {
				if(replacement.getMergedVariables().contains(r.getBefore())) {
					foundMergedVariables.add(r.getBefore());
				}
			}
			if(mapping.getReplacements().contains(replacement) || foundMergedVariables.equals(replacement.getMergedVariables())) {
				VariableDeclaration vd = mapping.getFragment1().searchVariableDeclaration(variableName);
				if(vd != null) {
					return new SimpleEntry<>(vd, mapping.getOperation1());
				}
			}
		}
		for(VariableDeclaration parameter : operation1.getParameterDeclarationList()) {
			if(parameter.getVariableName().equals(variableName)) {
				return new SimpleEntry<>(parameter, operation1);
			}
		}
		if(callSiteOperation != null && !mapper.getContainer1().equals(mapper.getParentMapper().getContainer1()) && mapper.getContainer2().equals(mapper.getParentMapper().getContainer2())) {
			//inline method scenario
			for(VariableDeclaration parameter : callSiteOperation.getParameterDeclarationList()) {
				if(parameter.getVariableName().equals(variableName)) {
					return new SimpleEntry<>(parameter, callSiteOperation);
				}
			}
		}
		return null;
	}

	//the declaration of a variable in scope where the outermost lambda containing the fragment is declared, or null
	private static VariableDeclaration declarationInScopeOfEnclosingLambda(VariableDeclarationContainer operation, AbstractCodeFragment fragment, String variableName) {
		LambdaExpressionObject outermost = null;
		for(LambdaExpressionObject lambda : operation.getAllLambdas()) {
			if(lambda.getLocationInfo().subsumes(fragment.getLocationInfo()) && (outermost == null || lambda.getLocationInfo().subsumes(outermost.getLocationInfo()))) {
				outermost = lambda;
			}
		}
		if(outermost == null) {
			return null;
		}
		VariableDeclaration declaration = null;
		for(VariableDeclaration candidate : operation.getVariableDeclarationsInScope(outermost.getLocationInfo())) {
			if(candidate.getVariableName().equals(variableName)) {
				declaration = candidate;
			}
		}
		return declaration;
	}

	private SimpleEntry<VariableDeclaration, VariableDeclarationContainer> getVariableDeclaration2(Replacement replacement) {
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getReplacements().contains(replacement) || replacement.isInferred()) {
				VariableDeclaration vd = mapping.getFragment2().searchVariableDeclaration(replacement.getAfter());
				if(vd != null) {
					return new SimpleEntry<>(vd, mapping.getOperation2());
				}
			}
		}
		//a parameter of the function declaring the statements of the replacement, which is nested in the mapped container, i.e., options of the method
		//openFileChooser(options: FileChooserOptions) of an object literal in the lambda of compass 63036d30 createElectronFileInputBackend
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getReplacements().contains(replacement) && mapping.getOperation2() != null && !mapping.getOperation2().equals(operation2)) {
				for(VariableDeclaration parameter : mapping.getOperation2().getParameterDeclarationList()) {
					if(parameter.getVariableName().equals(replacement.getAfter())) {
						return new SimpleEntry<>(parameter, mapping.getOperation2());
					}
				}
			}
		}
		//a parameter localized into a variable of the method referenced only in a lambda, i.e., tableWidth -> newTableWidth,
		//where const newTableWidth = ... is declared in the method and the references are in fields.map((name, index) => {...}),
		//so the declaration is not found from the statements of the lambda body
		if(operation1.getParameterNameList().contains(replacement.getBefore()) && !operation2.getParameterNameList().contains(replacement.getAfter())) {
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping.getReplacements().contains(replacement)) {
					VariableDeclaration vd = declarationInScopeOfEnclosingLambda(operation2, mapping.getFragment2(), replacement.getAfter());
					if(vd != null) {
						return new SimpleEntry<>(vd, operation2);
					}
				}
			}
		}
		for(VariableDeclaration parameter : operation2.getParameterDeclarationList()) {
			if(parameter.getVariableName().equals(replacement.getAfter())) {
				return new SimpleEntry<>(parameter, operation2);
			}
		}
		if(callSiteOperation != null && mapper.getContainer1().equals(mapper.getParentMapper().getContainer1()) && !mapper.getContainer2().equals(mapper.getParentMapper().getContainer2())) {
			//extract method scenario
			for(VariableDeclaration parameter : callSiteOperation.getParameterDeclarationList()) {
				if(parameter.getVariableName().equals(replacement.getAfter())) {
					return new SimpleEntry<>(parameter, callSiteOperation);
				}
			}
		}
		return null;
	}

	private SimpleEntry<VariableDeclaration, VariableDeclarationContainer> getVariableDeclaration2(SplitVariableReplacement replacement, String variableName) {
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getReplacements().contains(replacement)) {
				Set<String> foundSplitVariables = new LinkedHashSet<String>();
				for(Replacement r : mapping.getReplacements()) {
					if(replacement.getSplitVariables().contains(r.getAfter())) {
						foundSplitVariables.add(r.getAfter());
					}
				}
				if(mapping.getReplacements().contains(replacement) || foundSplitVariables.equals(replacement.getSplitVariables())) {
					VariableDeclaration vd = mapping.getFragment2().searchVariableDeclaration(variableName);
					if(vd != null) {
						return new SimpleEntry<>(vd, mapping.getOperation2());
					}
				}
			}
		}
		for(VariableDeclaration parameter : operation2.getParameterDeclarationList()) {
			if(parameter.getVariableName().equals(variableName)) {
				return new SimpleEntry<>(parameter, operation2);
			}
		}
		if(callSiteOperation != null && mapper.getContainer1().equals(mapper.getParentMapper().getContainer1()) && !mapper.getContainer2().equals(mapper.getParentMapper().getContainer2())) {
			//extract method scenario
			for(VariableDeclaration parameter : callSiteOperation.getParameterDeclarationList()) {
				if(parameter.getVariableName().equals(variableName)) {
					return new SimpleEntry<>(parameter, callSiteOperation);
				}
			}
		}
		return null;
	}

	private SimpleEntry<VariableDeclaration, VariableDeclarationContainer> getVariableDeclaration2(MergeVariableReplacement replacement) {
		for(AbstractCodeMapping mapping : mappings) {
			Set<String> foundMergedVariables = new LinkedHashSet<String>();
			for(Replacement r : mapping.getReplacements()) {
				if(replacement.getMergedVariables().contains(r.getBefore())) {
					foundMergedVariables.add(r.getBefore());
				}
			}
			if(mapping.getReplacements().contains(replacement) || foundMergedVariables.equals(replacement.getMergedVariables())) {
				VariableDeclaration vd = mapping.getFragment2().searchVariableDeclaration(replacement.getAfter());
				if(vd != null) {
					return new SimpleEntry<>(vd, mapping.getOperation2());
				}
				else {
					for(Replacement r : mapping.getReplacements()) {
						if(r.getBefore().equals(replacement.getAfter())) {
							vd = mapping.getFragment2().searchVariableDeclaration(r.getAfter());
							if(vd != null) {
								return new SimpleEntry<>(vd, mapping.getOperation2());
							}
						}
					}
				}
			}
		}
		for(VariableDeclaration addedVariable : addedVariables) {
			if(addedVariable.getVariableName().equals(replacement.getAfter())) {
				return new SimpleEntry<>(addedVariable, operation2);
			}
		}
		for(VariableDeclaration parameter : operation2.getParameterDeclarationList()) {
			if(parameter.getVariableName().equals(replacement.getAfter())) {
				return new SimpleEntry<>(parameter, operation2);
			}
		}
		if(callSiteOperation != null && mapper.getContainer1().equals(mapper.getParentMapper().getContainer1()) && !mapper.getContainer2().equals(mapper.getParentMapper().getContainer2())) {
			//extract method scenario
			for(VariableDeclaration parameter : callSiteOperation.getParameterDeclarationList()) {
				if(parameter.getVariableName().equals(replacement.getAfter())) {
					return new SimpleEntry<>(parameter, callSiteOperation);
				}
			}
		}
		return null;
	}

	private boolean variableAppearsInExtractedMethod(VariableDeclaration v1, VariableDeclaration v2) {
		if(v1 != null) {
			for(UMLOperationBodyMapper mapper : childMappers) {
				if(!mapper.equals(this.mapper)) {
					for(AbstractCodeMapping mapping : mapper.getMappings()) {
						if(mapping.getFragment1().getVariableDeclarations().contains(v1)) {
							boolean identicalNonMappedStatementInParentMapper = false;
							for(AbstractCodeFragment fragment2 : nonMappedLeavesT2) {
								if(fragment2.getString().equals(mapping.getFragment2().getString())) {
									identicalNonMappedStatementInParentMapper = true;
									break;
								}
							}
							if(v2 != null && v2.getInitializer() != null) {
								VariableDeclarationContainer extractedMethod = mapper.getContainer2();
								for(AbstractCall invocation : v2.getInitializer().getMethodInvocations()) {
									if(invocation.matchesOperation(extractedMethod, operation2, classDiff, modelDiff)) {
										return false;
									}
									else {
										//check if the extracted method is called in the initializer of a variable used in the initializer of v2
										List<LeafExpression> initializerVariables = v2.getInitializer().getVariables();
										for(LeafExpression variable : initializerVariables) {
											for(VariableDeclaration declaration : operation2.getAllVariableDeclarations()) {
												if(declaration.getVariableName().equals(variable.getString()) && declaration.getInitializer() != null) {
													for(AbstractCall invocation2 : declaration.getInitializer().getMethodInvocations()) {
														if(invocation2.matchesOperation(extractedMethod, operation2, classDiff, modelDiff)) {
															return false;
														}
													}
												}
											}
										}
									}
								}
							}
							if(!identicalNonMappedStatementInParentMapper) {
								return true;
							}
						}
					}
					for(AbstractCodeFragment nonMappedStatement : mapper.getNonMappedLeavesT2()) {
						VariableDeclaration variableDeclaration2 = nonMappedStatement.getVariableDeclaration(v1.getVariableName());
						if(variableDeclaration2 != null && equalType(v1, variableDeclaration2)) {
							for(AbstractCodeMapping mapping : mapper.getMappings()) {
								if(mapping.getFragment2().equals(nonMappedStatement.getParent())) {
									if(mapping.getFragment1() instanceof CompositeStatementObject) {
										CompositeStatementObject composite1 = (CompositeStatementObject)mapping.getFragment1();
										List<AbstractCodeFragment> leaves1 = composite1.getLeaves();
										for(AbstractCodeFragment leaf1 : leaves1) {
											VariableDeclaration variableDeclaration1 = leaf1.getVariableDeclaration(variableDeclaration2.getVariableName());
											if(variableDeclaration1 != null) {
												return true;
											}
										}
									}
								}
							}
						}
					}
				}
			}
		}
		return false;
	}

	private boolean existsConflictingParameterRenameInOperationDiff(MergeVariableRefactoring ref, Map<String, Map<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>>> variableInvocationExpressionMap) {
		if(operationDiff != null) {
			for(UMLParameterDiff parameterDiff : operationDiff.getParameterDiffList()) {
				if(ref.getMergedVariables().contains(parameterDiff.getRemovedParameter().getVariableDeclaration()) &&
						ref.getNewVariable().equals(parameterDiff.getAddedParameter().getVariableDeclaration())) {
					boolean castInvocation = false;
					String variableName = ref.getNewVariable().getVariableName();
					if(variableInvocationExpressionMap.containsKey(variableName)) {
						Map<VariableReplacementWithMethodInvocation, Set<AbstractCodeMapping>> map = variableInvocationExpressionMap.get(variableName);
						for(VariableReplacementWithMethodInvocation replacement : map.keySet()) {
							if(replacement.getBefore().equals(variableName)) {
								if(replacement.getInvokedOperation().getCoverage().equals(AbstractCall.StatementCoverageType.CAST_CALL)) {
									castInvocation = true;
									break;
								}
							}
						}
					}
					if(!castInvocation) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean existsConflictingParameterRenameInOperationDiff(SplitVariableRefactoring ref) {
		if(operationDiff != null) {
			for(UMLParameterDiff parameterDiff : operationDiff.getParameterDiffList()) {
				if(ref.getSplitVariables().contains(parameterDiff.getAddedParameter().getVariableDeclaration()) &&
						ref.getOldVariable().equals(parameterDiff.getRemovedParameter().getVariableDeclaration())) {
					return true;
					
				}
			}
		}
		return false;
	}

	private ExtractVariableRefactoring existsConflictingExtractVariableRefactoring(CandidateAttributeRefactoring ref) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof ExtractVariableRefactoring) {
				ExtractVariableRefactoring extractVariableRef = (ExtractVariableRefactoring)refactoring;
				if(extractVariableRef.getVariableDeclaration().equals(ref.getRenamedVariableDeclaration())) {
					return extractVariableRef;
				}
			}
		}
		return null;
	}

	private boolean existsConflictingExtractVariableRefactoring(RenameVariableRefactoring ref) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof ExtractVariableRefactoring) {
				ExtractVariableRefactoring extractVariableRef = (ExtractVariableRefactoring)refactoring;
				if(extractVariableRef.getVariableDeclaration().equals(ref.getRenamedVariable()) &&
						extractVariableRef.getOperationAfter().equals(ref.getOperationAfter())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean existsConflictingExtractVariableRefactoring(SplitVariableRefactoring ref) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof ExtractVariableRefactoring) {
				ExtractVariableRefactoring extractVariableRef = (ExtractVariableRefactoring)refactoring;
				if(ref.getSplitVariables().contains(extractVariableRef.getVariableDeclaration())) {
					return true;
				}
			}
		}
		return false;
	}

	//the variable is replaced with the value assigned to it, and thus it is not merged to the variable, through which the value is read,
	//i.e., owner -> event.repository.owner.login with owner, repo = event.repository.owner.login, event.repository.name (NikolAI 5418880f)
	private static boolean replacedWithAssignedValue(Replacement replacement, AbstractCodeMapping mapping) {
		VariableDeclaration variable = mapping.getFragment1().searchVariableDeclaration(replacement.getBefore());
		if(variable == null || variable.getInitializer() == null) {
			return false;
		}
		AbstractExpression initializer = variable.getInitializer();
		if(initializer.getString().equals(replacement.getAfter())) {
			return true;
		}
		//the variables assigned together have the same initializer, which lists their values in order
		List<VariableDeclaration> assignedTogether = new ArrayList<>();
		for(VariableDeclaration declaration : mapping.getOperation1().getAllVariableDeclarations()) {
			if(declaration.getInitializer() != null && declaration.getInitializer().getLocationInfo().equals(initializer.getLocationInfo())) {
				assignedTogether.add(declaration);
			}
		}
		for(CollectionLiteral literal : initializer.getCollectionLiterals()) {
			if(literal.getString().equals(initializer.getString()) && literal.getElements().size() == assignedTogether.size() && assignedTogether.contains(variable)) {
				return literal.getElements().get(assignedTogether.indexOf(variable)).equals(replacement.getAfter());
			}
		}
		return false;
	}

	//removed attributes read through a parameter of the new code are not merged into the parameter, their values are passed to it,
	//i.e., TOOL_NAME and OUTPUT_KEY -> kind.tool_name and kind.output_key, with REFACTORING_RUNS = AnalysisKind(tool_name="RefactoringMiner", ...) passed as kind
	private boolean removedAttributesReadThroughParameter(Set<VariableDeclaration> mergedVariables, VariableDeclaration newVariable) {
		if(!newVariable.isParameter()) {
			return false;
		}
		for(VariableDeclaration mergedVariable : mergedVariables) {
			if(!mergedVariable.isAttribute()) {
				return false;
			}
			if(classDiff != null) {
				for(UMLAttribute attribute : classDiff.getNextClass().getAttributes()) {
					if(attribute.getName().equals(mergedVariable.getVariableName())) {
						return false;
					}
				}
			}
		}
		return true;
	}

	private boolean existsConflictingInlineVariableRefactoring(MergeVariableRefactoring ref) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof InlineVariableRefactoring) {
				InlineVariableRefactoring inlineVariableRef = (InlineVariableRefactoring)refactoring;
				if(ref.getMergedVariables().contains(inlineVariableRef.getVariableDeclaration())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean existsConflictingMergeVariableRefactoring(RenameVariableRefactoring ref) {
		for(MergeVariableRefactoring merge : variableMerges) {
			if(merge.getOperationBefore().equals(ref.getOperationBefore()) &&
					merge.getOperationAfter().equals(ref.getOperationAfter()) &&
					merge.getMergedVariables().contains(ref.getOriginalVariable()) &&
					merge.getNewVariable().equals(ref.getRenamedVariable())) {
				return true;
			}
		}
		return false;
	}

	private boolean existsConflictingSplitVariableRefactoring(RenameVariableRefactoring ref) {
		for(SplitVariableRefactoring split : variableSplits) {
			if(split.getOperationBefore().equals(ref.getOperationBefore()) &&
					split.getOperationAfter().equals(ref.getOperationAfter()) &&
					split.getSplitVariables().contains(ref.getRenamedVariable()) &&
					split.getOldVariable().equals(ref.getOriginalVariable())) {
				return true;
			}
		}
		return false;
	}

	private boolean existsConflictingParameter(RenameVariableRefactoring ref) {
		if(moveCode) {
			return false;
		}
		VariableDeclaration renamedVariable = ref.getRenamedVariable();
		if(renamedVariable.isParameter()) {
			for(VariableDeclaration parameter : operation1.getParameterDeclarationList()) {
				if(renamedVariable.getVariableName().equals(parameter.getVariableName()) &&
						equalType(parameter, renamedVariable)) {
					return true;
				}
			}
		}
		VariableDeclaration originalVariable = ref.getOriginalVariable();
		if(originalVariable.isParameter()) {
			for(VariableDeclaration parameter : operation2.getParameterDeclarationList()) {
				if(originalVariable.getVariableName().equals(parameter.getVariableName()) &&
						equalType(parameter, originalVariable)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean potentialParameterRename(Replacement replacement, Set<AbstractCodeMapping> set) {
		int index1 = parameterNameList1.indexOf(replacement.getBefore());
		if(index1 == -1 && callSiteOperation != null && !mapper.getContainer1().equals(mapper.getParentMapper().getContainer1()) && mapper.getContainer2().equals(mapper.getParentMapper().getContainer2())) {
			//inline method scenario
			index1 = callSiteOperation.getParameterNameList().indexOf(replacement.getBefore());
		}
		int index2 = parameterNameList2.indexOf(replacement.getAfter());
		if(index2 == -1 && callSiteOperation != null && mapper.getContainer1().equals(mapper.getParentMapper().getContainer1()) && !mapper.getContainer2().equals(mapper.getParentMapper().getContainer2())) {
			//extract method scenario
			index2 = callSiteOperation.getParameterNameList().indexOf(replacement.getAfter());
		}
		if(fieldAssignmentToPreviouslyExistingAttribute(set)) {
			return false;
		}
		if(fieldAssignmentWithPreviouslyExistingParameter(set)) {
			return false;
		}
		boolean lastParameter = index1 != -1 && index1 == parameterNameList1.size()-1 && index2 == parameterNameList2.size()-1;
		if(lastParameter && index1 < index2) {
			UMLType type1 = operation1.getParameterTypeList().get(index1);
			UMLType type2 = operation2.getParameterTypeList().get(index1);
			if(type1.equals(type2)) {
				UMLType type3 = operation2.getParameterTypeList().get(index2);
				if(!type1.equals(type3)) {
					lastParameter = false;
				}
			}
		}
		return index1 >= 0 && (index1 == index2 || lastParameter);
	}

	private boolean matchedEnhancedForLoopFormalParameter(VariableDeclaration v1, VariableDeclaration v2) {
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
					mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
				CompositeStatementObject comp1 = null;
				CompositeStatementObject comp2 = null;
				if(mapping.getFragment1().getVariableDeclarations().contains(v1)) {
					comp1 = (CompositeStatementObject) mapping.getFragment1();
				}
				if(mapping.getFragment2().getVariableDeclarations().contains(v2)) {
					comp2 = (CompositeStatementObject) mapping.getFragment2();
				}
				if(comp1 == null && comp2 != null) {
					return false;
				}
				else if(comp1 != null && comp2 == null) {
					return false;
				}
			}
		}
		return true;
	}

	private SimpleEntry<VariableDeclaration, VariableDeclarationContainer> getVariableDeclaration1(String before, Replacement replacement, AbstractCodeMapping mapping) {
		if(mapping.getReplacements().contains(replacement)) {
			VariableDeclaration vd = mapping.getFragment1().searchVariableDeclaration(before);
			if(vd != null) {
				return new SimpleEntry<>(vd, mapping.getOperation1());
			}
		}
		for(VariableDeclaration parameter : operation1.getParameterDeclarationList()) {
			if(parameter.getVariableName().equals(before)) {
				return new SimpleEntry<>(parameter, operation1);
			}
		}
		if(callSiteOperation != null && !mapper.getContainer1().equals(mapper.getParentMapper().getContainer1()) && mapper.getContainer2().equals(mapper.getParentMapper().getContainer2())) {
			//inline method scenario
			for(VariableDeclaration parameter : callSiteOperation.getParameterDeclarationList()) {
				if(parameter.getVariableName().equals(before)) {
					return new SimpleEntry<>(parameter, callSiteOperation);
				}
			}
		}
		return null;
	}

	private SimpleEntry<VariableDeclaration, VariableDeclarationContainer> getVariableDeclaration2(String after, Replacement replacement, AbstractCodeMapping mapping) {
		if(mapping.getReplacements().contains(replacement)) {
			VariableDeclaration vd = mapping.getFragment2().searchVariableDeclaration(after);
			if(vd != null) {
				return new SimpleEntry<>(vd, mapping.getOperation2());
			}
		}
		for(VariableDeclaration parameter : operation2.getParameterDeclarationList()) {
			if(parameter.getVariableName().equals(after)) {
				return new SimpleEntry<>(parameter, operation2);
			}
		}
		if(callSiteOperation != null && mapper.getContainer1().equals(mapper.getParentMapper().getContainer1()) && !mapper.getContainer2().equals(mapper.getParentMapper().getContainer2())) {
			//extract method scenario
			for(VariableDeclaration parameter : callSiteOperation.getParameterDeclarationList()) {
				if(parameter.getVariableName().equals(after)) {
					return new SimpleEntry<>(parameter, callSiteOperation);
				}
			}
		}
		return null;
	}
}
