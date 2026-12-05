package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.AbstractMap.SimpleEntry;

import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.api.Refactoring;

import gr.uom.java.xmi.LeafType;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.ObjectCreation;
import gr.uom.java.xmi.decomposition.StringBasedHeuristics;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;

public class UMLParameterListDiff {
	private List<VariableDeclaration> addedParameters = new ArrayList<VariableDeclaration>();
	private List<VariableDeclaration> removedParameters = new ArrayList<VariableDeclaration>();
	private List<UMLParameterDiff> parameterDiffList = new ArrayList<UMLParameterDiff>();
	private Set<Pair<VariableDeclaration, VariableDeclaration>> commonParameters = new LinkedHashSet<>();
	private boolean parametersReordered;
	private Set<AbstractCodeMapping> mappings;
	private Set<Refactoring> refactorings;
	private UMLAbstractClassDiff classDiff;

	public UMLParameterListDiff(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation,
			Set<AbstractCodeMapping> mappings, Set<Refactoring> refactorings, UMLAbstractClassDiff classDiff) {
		this.mappings = mappings;
		this.refactorings = refactorings;
		this.classDiff = classDiff;
		processParameters(removedOperation, addedOperation);
	}

	private void processParameters(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation) {
		List<SimpleEntry<VariableDeclaration, VariableDeclaration>> matchedParameters = updateAddedRemovedParameters(removedOperation, addedOperation);
		for(SimpleEntry<VariableDeclaration, VariableDeclaration> matchedParameter : matchedParameters) {
			VariableDeclaration parameter1 = matchedParameter.getKey();
			VariableDeclaration parameter2 = matchedParameter.getValue();
			UMLParameterDiff parameterDiff = new UMLParameterDiff(parameter1, parameter2, removedOperation, addedOperation, mappings, refactorings, classDiff);
			if(!parameterDiff.isEmpty()) {
				parameterDiffList.add(parameterDiff);
			}
			else {
				commonParameters.add(Pair.of(parameter1, parameter2));
			}
		}
		int matchedParameterCount = matchedParameters.size()/2;
		List<String> parameterNames1 = new ArrayList<>(removedOperation.getParameterNameList());
		for(VariableDeclaration removedParameter : removedParameters) {
			parameterNames1.remove(removedParameter.getVariableName());
		}
		List<String> parameterNames2 = new ArrayList<>(addedOperation.getParameterNameList());
		for(VariableDeclaration addedParameter : addedParameters) {
			parameterNames2.remove(addedParameter.getVariableName());
		}
		if(matchedParameterCount == parameterNames1.size() && matchedParameterCount == parameterNames2.size() &&
				parameterNames1.size() == parameterNames2.size() && parameterNames1.size() > 1 && !parameterNames1.equals(parameterNames2)) {
			parametersReordered = true;
		}
		//first round match parameters with the same name
		for(Iterator<VariableDeclaration> removedParameterIterator = removedParameters.iterator(); removedParameterIterator.hasNext();) {
			VariableDeclaration removedParameter = removedParameterIterator.next();
			for(Iterator<VariableDeclaration> addedParameterIterator = addedParameters.iterator(); addedParameterIterator.hasNext();) {
				VariableDeclaration addedParameter = addedParameterIterator.next();
				if(removedParameter.getVariableName().equals(addedParameter.getVariableName())) {
					UMLParameterDiff parameterDiff = new UMLParameterDiff(removedParameter, addedParameter, removedOperation, addedOperation, mappings, refactorings, classDiff);
					if(!parameterDiff.isEmpty()) {
						parameterDiffList.add(parameterDiff);
					}
					addedParameterIterator.remove();
					removedParameterIterator.remove();
					break;
				}
			}
		}
		//second round match parameters with the same type
		List<UMLType> thisParameterTypeList = removedOperation.getParameterTypeList();
		List<UMLType> otherParameterTypeList = addedOperation.getParameterTypeList();
		Map<String, String> map = new LinkedHashMap<>();
		if(removedOperation.getTypeParameters().size() == addedOperation.getTypeParameters().size() && removedOperation.getTypeParameters().size() > 0 && !removedOperation.getTypeParameters().equals(addedOperation.getTypeParameters()) &&
				thisParameterTypeList.size() == otherParameterTypeList.size()) {
			//check for consistent type parameter rename
			for(int i=0; i<removedOperation.getTypeParameters().size(); i++) {
				map.put(removedOperation.getTypeParameters().get(i).toString(), addedOperation.getTypeParameters().get(i).toString());
			}
		}
		for(Iterator<VariableDeclaration> removedParameterIterator = removedParameters.iterator(); removedParameterIterator.hasNext();) {
			VariableDeclaration removedParameter = removedParameterIterator.next();
			for(Iterator<VariableDeclaration> addedParameterIterator = addedParameters.iterator(); addedParameterIterator.hasNext();) {
				VariableDeclaration addedParameter = addedParameterIterator.next();
				boolean typeParameterRename = removedParameter.getType() != null && addedParameter.getType() != null && map.containsKey(removedParameter.getType().toString()) && map.get(removedParameter.getType().toString()).equals(addedParameter.getType().toString());
				//a type that is not declared is weaker evidence than a rename in the body
				boolean declaredTypes = removedParameter.hasDeclaredType() && addedParameter.hasDeclaredType();
				//the parameters destructured from an object pattern are the properties of an object, so without declared types they must also be renamed in the body,
				//i.e., not the removed callback onTabChange and the added data collectionInfo of the destructured props of a React component
				boolean destructured = removedParameter.isDestructuredFromObjectPattern() && addedParameter.isDestructuredFromObjectPattern();
				if((removedParameter.equalQualifiedType(addedParameter) || typeParameterRename) && (declaredTypes ||
						(!renamedOtherwise(removedParameter, addedParameter) && (!destructured || renamedInBody(removedParameter, addedParameter)) &&
						!argumentReplacedWithLiteral(removedOperation, addedOperation, removedParameter, addedParameter)))) {
					if(!existsAnotherAddedParameterWithTheSameType(removedOperation, addedOperation, addedParameter)) {
						UMLParameterDiff parameterDiff = new UMLParameterDiff(removedParameter, addedParameter, removedOperation, addedOperation, mappings, refactorings, classDiff);
						if(!parameterDiff.isEmpty()) {
							parameterDiffList.add(parameterDiff);
						}
						addedParameterIterator.remove();
						removedParameterIterator.remove();
						break;
					}
					else if(removedParameters.size() == addedParameters.size()) {
						boolean matched = false;
						for(AbstractCodeMapping mapping : mappings) {
							Set<Replacement> replacements = mapping.getReplacements();
							for(Replacement r : replacements) {
								if(r.getType().equals(ReplacementType.VARIABLE_NAME) && r.getBefore().equals(removedParameter.getVariableName()) && r.getAfter().equals(addedParameter.getVariableName())) {
									UMLParameterDiff parameterDiff = new UMLParameterDiff(removedParameter, addedParameter, removedOperation, addedOperation, mappings, refactorings, classDiff);
									if(!parameterDiff.isEmpty()) {
										parameterDiffList.add(parameterDiff);
									}
									addedParameterIterator.remove();
									removedParameterIterator.remove();
									matched = true;
									break;
								}
							}
							if(matched) {
								break;
							}
						}
						if(matched) {
							break;
						}
					}
				}
			}
		}
		//third round match parameters with different type and name
		List<VariableDeclaration> removedParametersWithoutReturnType = removedOperation.getParameterDeclarationList();
		List<VariableDeclaration> addedParametersWithoutReturnType = addedOperation.getParameterDeclarationList();
		//this condition allows only for one unmatched parameter
		if(matchedParameterCount == removedParametersWithoutReturnType.size()-1 && matchedParameterCount == addedParametersWithoutReturnType.size()-1) {
			for(Iterator<VariableDeclaration> removedParameterIterator = removedParameters.iterator(); removedParameterIterator.hasNext();) {
				VariableDeclaration removedParameter = removedParameterIterator.next();
				int indexOfRemovedParameter = indexOfParameter(removedParametersWithoutReturnType, removedParameter);
				for(Iterator<VariableDeclaration> addedParameterIterator = addedParameters.iterator(); addedParameterIterator.hasNext();) {
					VariableDeclaration addedParameter = addedParameterIterator.next();
					int indexOfAddedParameter = indexOfParameter(addedParametersWithoutReturnType, addedParameter);
					if(indexOfRemovedParameter == indexOfAddedParameter &&
							usedParameters(removedOperation, addedOperation, removedParameter, addedParameter) &&
							!argumentReplacedWithLiteral(removedOperation, addedOperation, removedParameter, addedParameter)) {
						UMLParameterDiff parameterDiff = new UMLParameterDiff(removedParameter, addedParameter, removedOperation, addedOperation, mappings, refactorings, classDiff);
						if(!parameterDiff.isEmpty()) {
							parameterDiffList.add(parameterDiff);
						}
						addedParameterIterator.remove();
						removedParameterIterator.remove();
						break;
					}
				}
			}
		}
		else {
			for(Iterator<VariableDeclaration> removedParameterIterator = removedParameters.iterator(); removedParameterIterator.hasNext();) {
				VariableDeclaration removedParameter = removedParameterIterator.next();
				int indexOfRemovedParameter = indexOfParameter(removedParametersWithoutReturnType, removedParameter);
				for(Iterator<VariableDeclaration> addedParameterIterator = addedParameters.iterator(); addedParameterIterator.hasNext();) {
					VariableDeclaration addedParameter = addedParameterIterator.next();
					int indexOfAddedParameter = indexOfParameter(addedParametersWithoutReturnType, addedParameter);
					if(indexOfRemovedParameter == indexOfAddedParameter &&
							commonTokens(removedParameter.getVariableName(), addedParameter.getVariableName()) &&
							!argumentReplacedWithLiteral(removedOperation, addedOperation, removedParameter, addedParameter)) {
						UMLParameterDiff parameterDiff = new UMLParameterDiff(removedParameter, addedParameter, removedOperation, addedOperation, mappings, refactorings, classDiff);
						if(!parameterDiff.isEmpty()) {
							parameterDiffList.add(parameterDiff);
						}
						addedParameterIterator.remove();
						removedParameterIterator.remove();
						break;
					}
				}
			}
		}
	}

	private static boolean commonTokens(String name1, String name2) {
		String[] tokens1 = LeafType.splitCamelCase(name1);
		String[] tokens2 = LeafType.splitCamelCase(name2);
		if(tokens1.length == 1 && tokens2.length == 1 && tokens1[0].contains("_") && tokens2[0].contains("_")) {
			tokens1 = name1.split("_");
			tokens2 = name2.split("_");
		}
		int commonTokens = 0;
		for(String token1 : tokens1) {
			for(String token2 : tokens2) {
				if(token1.equals(token2)) {
					commonTokens++;
				}
			}
		}
		if(commonTokens == Math.min(tokens1.length, tokens2.length)) {
			return true;
		}
		return false;
	}

	private boolean usedParameters(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation,
			VariableDeclaration removedParameter, VariableDeclaration addedParameter) {
		List<String> removedOperationVariables = removedOperation.getAllVariables();
		List<String> addedOperationVariables = addedOperation.getAllVariables();
		if(removedOperationVariables.contains(removedParameter.getVariableName()) ==
				addedOperationVariables.contains(addedParameter.getVariableName())) {
			if(!removedOperation.isConstructor() && !addedOperation.isConstructor()) {
				return !removedOperationVariables.contains(addedParameter.getVariableName()) &&
						!addedOperationVariables.contains(removedParameter.getVariableName());
			}
			else {
				return true;
			}
		}
		return false;
	}

	private int indexOfParameter(List<VariableDeclaration> parameters, VariableDeclaration parameter) {
		int index = 0;
		for(VariableDeclaration p : parameters) {
			if(p.equalType(parameter) && p.getVariableName().equals(parameter.getVariableName())) {
				return index;
			}
			index++;
		}
		return -1;
	}

	//a statement of the body replaces the removed parameter with the added one
	private boolean renamedInBody(VariableDeclaration removedParameter, VariableDeclaration addedParameter) {
		for(AbstractCodeMapping mapping : mappings) {
			for(Replacement r : mapping.getReplacements()) {
				if(r.getType().equals(ReplacementType.VARIABLE_NAME) && r.getBefore().equals(removedParameter.getVariableName()) && r.getAfter().equals(addedParameter.getVariableName())) {
					return true;
				}
			}
		}
		return false;
	}

	//a mapped call passes a variable before and a literal after, or a literal before and a variable after, to parameters without declared types, so the added parameter receives another value,
	//i.e., raise Error(stream_spec, out, err) -> raise Error('ffmpeg', out, err) for Error.__init__(stream_spec, stdout, stderr) -> Error.__init__(cmd, stdout, stderr),
	//while declared types explain the other values passed by the calls, i.e., relationshipCreate(long startNodeId, ...) -> relationshipCreate(NodeItem startNode, ...)
	private boolean argumentReplacedWithLiteral(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation,
			VariableDeclaration removedParameter, VariableDeclaration addedParameter) {
		UMLModelDiff modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		if(modelDiff == null || (removedParameter.hasDeclaredType() && addedParameter.hasDeclaredType()) || !(removedOperation instanceof UMLOperation operation1) || !(addedOperation instanceof UMLOperation operation2)) {
			return false;
		}
		int index1 = parameterIndex(operation1.getParametersWithoutReturnType(), removedParameter);
		int index2 = parameterIndex(operation2.getParametersWithoutReturnType(), addedParameter);
		if(index1 == -1 || index2 == -1) {
			return false;
		}
		for(UMLClassDiff callerClassDiff : modelDiff.getCommonClassDiffList()) {
			for(UMLOperationBodyMapper mapper : callerClassDiff.getOperationBodyMapperList()) {
				for(AbstractCodeMapping mapping : mapper.getMappings()) {
					AbstractCodeFragment fragment1 = mapping.getFragment1();
					AbstractCodeFragment fragment2 = mapping.getFragment2();
					AbstractCall call1 = callTo(operation1, fragment1, mapper.getContainer1(), callerClassDiff, modelDiff);
					AbstractCall call2 = call1 != null ? callTo(operation2, fragment2, mapper.getContainer2(), callerClassDiff, modelDiff) : null;
					if(call2 != null) {
						List<String> arguments1 = call1.argumentsOfParameters(operation1.getParametersWithoutReturnType());
						List<String> arguments2 = call2.argumentsOfParameters(operation2.getParametersWithoutReturnType());
						String argument1 = arguments1.get(index1);
						String argument2 = arguments2.get(index2);
						if(argument1 != null && argument2 != null &&
								StringBasedHeuristics.isLiteral(argument1, fragment1) != StringBasedHeuristics.isLiteral(argument2, fragment2)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private static int parameterIndex(List<UMLParameter> parameters, VariableDeclaration parameter) {
		for(int i=0; i<parameters.size(); i++) {
			if(parameter.equals(parameters.get(i).getVariableDeclaration())) {
				return i;
			}
		}
		return -1;
	}

	//the call of the operation in the statement, or the creation of the class of a constructor, i.e., Error(...) for Error.__init__,
	//but not a call of a constructor by its name, which may call the constructor of the superclass, i.e., super(InputNode, self).__init__(...) does not call GlobalNode.__init__
	private static AbstractCall callTo(UMLOperation operation, AbstractCodeFragment fragment, VariableDeclarationContainer caller,
			UMLAbstractClassDiff callerClassDiff, UMLModelDiff modelDiff) {
		for(AbstractCall call : fragment.getMethodInvocations()) {
			if(operation.isConstructor() ? call.getName().equals(operation.getNonQualifiedClassName()) :
					call.getName().equals(operation.getName()) && call.matchesOperation(operation, caller, callerClassDiff, modelDiff)) {
				return call;
			}
		}
		if(operation.isConstructor()) {
			for(AbstractCall call : fragment.getCreations()) {
				if(call instanceof ObjectCreation creation && creation.getType().getClassType().equals(operation.getNonQualifiedClassName())) {
					return call;
				}
			}
		}
		return null;
	}

	//the body renames one of the parameters to, or from, another parameter, i.e., zero_pad=False, scope=s -> variable_scope=s renames scope
	private boolean renamedOtherwise(VariableDeclaration removedParameter, VariableDeclaration addedParameter) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof RenameVariableRefactoring rename) {
				VariableDeclaration original = rename.getOriginalVariable();
				VariableDeclaration renamed = rename.getRenamedVariable();
				if((original.equals(removedParameter) && !renamed.equals(addedParameter) && renamed.isParameter()) ||
						(renamed.equals(addedParameter) && !original.equals(removedParameter) && original.isParameter())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean existsAnotherAddedParameterWithTheSameType(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation, VariableDeclaration parameter) {
		if(removedOperation.hasTwoParametersWithTheSameType() && addedOperation.hasTwoParametersWithTheSameType()) {
			return false;
		}
		for(VariableDeclaration addedParameter : addedParameters) {
			if(!addedParameter.getVariableName().equals(parameter.getVariableName()) &&
					addedParameter.equalQualifiedType(parameter)) {
				return true;
			}
		}
		return false;
	}

	private List<SimpleEntry<VariableDeclaration, VariableDeclaration>> updateAddedRemovedParameters(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation) {
		List<SimpleEntry<VariableDeclaration, VariableDeclaration>> matchedParameters = new ArrayList<SimpleEntry<VariableDeclaration, VariableDeclaration>>();
		//a parameter is paired once, so that equal parameters, i.e., unnamed C parameters of the same type, are paired in order
		Set<VariableDeclaration> paired = new HashSet<>();
		for(VariableDeclaration parameter1 : removedOperation.getParameterDeclarationList()) {
			boolean found = false;
			for(VariableDeclaration parameter2 : addedOperation.getParameterDeclarationList()) {
				if(!paired.contains(parameter2) && parameter1.equalType(parameter2) && parameter1.getVariableName().equals(parameter2.getVariableName())) {
					matchedParameters.add(new SimpleEntry<VariableDeclaration, VariableDeclaration>(parameter1, parameter2));
					paired.add(parameter2);
					found = true;
					break;
				}
			}
			if(!found) {
				this.removedParameters.add(parameter1);
			}
		}
		paired.clear();
		for(VariableDeclaration parameter1 : addedOperation.getParameterDeclarationList()) {
			boolean found = false;
			for(VariableDeclaration parameter2 : removedOperation.getParameterDeclarationList()) {
				if(!paired.contains(parameter2) && parameter1.equalType(parameter2) && parameter1.getVariableName().equals(parameter2.getVariableName())) {
					matchedParameters.add(new SimpleEntry<VariableDeclaration, VariableDeclaration>(parameter2, parameter1));
					paired.add(parameter2);
					found = true;
					break;
				}
			}
			if(!found) {
				this.addedParameters.add(parameter1);
			}
		}
		return matchedParameters;
	}

	public List<VariableDeclaration> getAddedParameters() {
		return addedParameters;
	}

	public List<VariableDeclaration> getRemovedParameters() {
		return removedParameters;
	}

	public List<UMLParameterDiff> getParameterDiffList() {
		return parameterDiffList;
	}

	public Set<Pair<VariableDeclaration, VariableDeclaration>> getCommonParameters() {
		return commonParameters;
	}

	public boolean isParametersReordered() {
		return parametersReordered;
	}
}
