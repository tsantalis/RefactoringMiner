package gr.uom.java.xmi.diff;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.refactoringminer.api.RefactoringMinerTimedOutException;

import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.CompositeStatementObjectMapping;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.LeafMapping;
import gr.uom.java.xmi.decomposition.ReplacementUtil;
import gr.uom.java.xmi.decomposition.StatementObject;
import gr.uom.java.xmi.decomposition.TernaryOperatorExpression;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.decomposition.replacement.Replacement;

public class InlineOperationDetection {
	private UMLOperationBodyMapper mapper;
	private List<UMLOperation> removedOperations;
	private UMLAbstractClassDiff classDiff;
	private UMLModelDiff modelDiff;
	private List<AbstractCall> operationInvocations;
	private Map<CallTreeNode, CallTree> callTreeMap = new LinkedHashMap<CallTreeNode, CallTree>();
	private Map<UMLOperation, List<AbstractCall>> callCountMap = null;
	private final Constants LANG1;
	private final Constants LANG2;
	
	public InlineOperationDetection(UMLOperationBodyMapper mapper, List<UMLOperation> removedOperations, UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff) {
		this.LANG1 = mapper.LANG1;
		this.LANG2 = mapper.LANG2;
		this.mapper = mapper;
		this.removedOperations = removedOperations;
		this.classDiff = classDiff;
		this.modelDiff = modelDiff;
		this.operationInvocations = getInvocationsInTargetOperationBeforeInline(mapper);
	}

	public List<UMLOperation> getRemovedOperationsSortedByCalls() {
		this.callCountMap = new LinkedHashMap<>();
		List<UMLOperation> sorted = new ArrayList<>();
		List<Integer> counts = new ArrayList<>();
		for(UMLOperation removedOperation : removedOperations) {
			List<AbstractCall> matchingInvocations = matchingInvocations(removedOperation, operationInvocations, mapper.getContainer1());
			if(!matchingInvocations.isEmpty()) {
				callCountMap.put(removedOperation, matchingInvocations);
				int count = matchingInvocations.size();
				if(sorted.isEmpty()) {
					sorted.add(removedOperation);
					counts.add(count);
				}
				else {
					boolean inserted = false;
					for(int i=0; i<counts.size(); i++) {
						if(count > counts.get(i)) {
							sorted.add(i, removedOperation);
							counts.add(i, count);
							inserted = true;
							break;
						}
					}
					if(!inserted) {
						sorted.add(counts.size(), removedOperation);
						counts.add(counts.size(), count);
					}
				}
			}
		}
		return sorted;
	}

	public List<InlineOperationRefactoring> check(UMLOperation removedOperation) throws RefactoringMinerTimedOutException {
		List<InlineOperationRefactoring> refactorings = new ArrayList<InlineOperationRefactoring>();
		if(!mapper.getNonMappedLeavesT2().isEmpty() || !mapper.getNonMappedInnerNodesT2().isEmpty() ||
			!mapper.getReplacementsInvolvingMethodInvocationForInline().isEmpty() || mapper.containsCompositeMappingWithoutReplacements()) {
			List<AbstractCall> removedOperationInvocations = callCountMap != null ? callCountMap.get(removedOperation) : matchingInvocations(removedOperation, operationInvocations, mapper.getContainer1());
			if(removedOperationInvocations.size() > 0 && !invocationMatchesWithAddedOperation(removedOperationInvocations.get(0), mapper.getContainer1(), mapper.getContainer2().getAllOperationInvocations()) &&
					!invocationMatchesWithOperationHavingDefaultParameterValues(removedOperationInvocations.get(0), mapper.getContainer2().getAllOperationInvocations())) {
				int otherAddedMethodsCalled = 0;
				int otherAddedMethodsCalledWithSameOrMoreCallSites = 0;
				for(UMLOperation removedOperation1 : this.removedOperations) {
					if(!removedOperation.equals(removedOperation1)) {
						List<AbstractCall> removedOperationInvocations1 = callCountMap != null ? callCountMap.get(removedOperation1) : matchingInvocations(removedOperation1, operationInvocations, mapper.getContainer1());
						if(removedOperationInvocations1 != null && removedOperationInvocations1.size() > 0) {
							otherAddedMethodsCalled++;
						}
						if(removedOperationInvocations1 != null && removedOperationInvocations1.size() >= removedOperationInvocations.size()) {
							otherAddedMethodsCalledWithSameOrMoreCallSites++;
						}
					}
				}
				if(otherAddedMethodsCalledWithSameOrMoreCallSites == 0 && (otherAddedMethodsCalled == 0 || mapper.getContainer2().stringRepresentation().size() > removedOperationInvocations.size() * removedOperation.stringRepresentation().size())) {
					for(AbstractCall removedOperationInvocation : removedOperationInvocations) {
						processRemovedOperation(removedOperation, refactorings, removedOperationInvocations, removedOperationInvocation, removedOperationInvocations.size() == 1);
					}
				}
				else {
					//like ExtractOperationDetection, the call under the composite statement matched with the highest score, i.e., isStartMin() in
					//return isStartMin() && end + 1 >= range.start; under if(range.isEndMax()), and not in the condition if(range.isStartMin()) (commons-lang 13e38e1f)
					AbstractCall removedOperationInvocation = removedOperationInvocations.get(0);
					if(removedOperationInvocations.size() > 1) {
						double maxScore = 0;
						for(AbstractCall invocation : removedOperationInvocations) {
							if(findParentMapping(invocation) instanceof CompositeStatementObjectMapping compositeMapping) {
								double score = compositeMapping.getCompositeChildMatchingScore();
								if(score > maxScore && score > 0.5) {
									removedOperationInvocation = invocation;
									maxScore = score;
								}
							}
						}
					}
					processRemovedOperation(removedOperation, refactorings, removedOperationInvocations, removedOperationInvocation, true);
				}
			}
		}
		//a removed operation moved to another class keeping its unique name is not inlined, like it is not renamed (UMLAbstractClassDiff.movedKeepingUniqueName)
		for(Iterator<InlineOperationRefactoring> refIterator = refactorings.iterator(); classDiff != null && refIterator.hasNext();) {
			if(classDiff.movedKeepingUniqueName(refIterator.next().getBodyMapper())) {
				refIterator.remove();
			}
		}
		return refactorings;
	}

	private void processRemovedOperation(UMLOperation removedOperation, List<InlineOperationRefactoring> refactorings,
			List<AbstractCall> removedOperationInvocations, AbstractCall removedOperationInvocation, boolean allCallSites)
			throws RefactoringMinerTimedOutException {
		if(removedOperationInvocation.isSuperCall()) {
			return;
		}
		CallTreeNode root = new CallTreeNode(mapper.getContainer1(), removedOperation, removedOperationInvocation);
		CallTree callTree = null;
		if(callTreeMap.containsKey(root)) {
			callTree = callTreeMap.get(root);
		}
		else {
			callTree = new CallTree(root);
			generateCallTree(removedOperation, root, callTree);
			callTreeMap.put(root, callTree);
		}
		UMLOperationBodyMapper operationBodyMapper = createMapperForInlinedMethod(mapper, removedOperation, removedOperationInvocation, false);
		if(operationBodyMapper != null) {
			ExtractOperationDetection.removeMappingsAssigningReturnedExpressionToAnotherVariable(operationBodyMapper, mapper, removedOperationInvocation, false);
		}
		StatementObject singleReturnStatement = removedOperation.singleReturnStatement();
		if(operationBodyMapper != null && (operationBodyMapper.getMappings().isEmpty() || containsRefactoringWithIdenticalMappings(refactorings, operationBodyMapper)) && singleReturnStatement != null) {
			String s = singleReturnStatement.getString();
			String expression = s.substring(LANG1.RETURN_SPACE.length(), s.length()-LANG1.STATEMENT_TERMINATION.length());
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				for(Replacement r : mapping.getReplacements()) {
					if(r.getBefore().contains(removedOperation.getName() + "(")) {
						if(expression.equals(r.getAfter())) {
							List<LeafExpression> expressions2 = mapping.getFragment2().findExpression(r.getAfter());
							List<LeafExpression> expressions1 = singleReturnStatement.findExpression(expression);
							if(expressions1.size() == 1) {
								for(LeafExpression expression2 : expressions2) {
									LeafMapping newMapping = new LeafMapping(expressions1.get(0), expression2, removedOperation, mapper.getContainer2());
									operationBodyMapper.addMapping(newMapping);
								}
							}
						}
						else if(operationBodyMapper.getParameterToArgumentMap1().isPresent()) {
							Map<String, String> parameterToArgumentMap = operationBodyMapper.getParameterToArgumentMap1().get();
							String after = r.getAfter();
							for(String key : parameterToArgumentMap.keySet()) {
								String value = parameterToArgumentMap.get(key);
								if(!key.equals(value)) {
									after = ReplacementUtil.performReplacement(after, value, key);
								}
							}
							if(expression.equals(after)) {
								List<LeafExpression> expressions2 = mapping.getFragment2().findExpression(r.getAfter());
								List<LeafExpression> expressions1 = singleReturnStatement.findExpression(expression);
								if(expressions1.size() == 1) {
									for(LeafExpression expression2 : expressions2) {
										LeafMapping newMapping = new LeafMapping(expressions1.get(0), expression2, removedOperation, mapper.getContainer2());
										operationBodyMapper.addMapping(newMapping);
									}
								}
							}
						}
					}
				}
			}
		}
		if(operationBodyMapper != null && !containsRefactoringWithIdenticalMappings(refactorings, operationBodyMapper)) {
			List<CallTreeNode> nodesInBreadthFirstOrder = callTree.getNodesInBreadthFirstOrder();
			for(int i=1; i<nodesInBreadthFirstOrder.size(); i++) {
				CallTreeNode node = nodesInBreadthFirstOrder.get(i);
				//if(matchingInvocations(node.getInvokedOperation(), operationInvocations, mapper.getContainer1()).size() == 0) {
					processNestedMapper(operationBodyMapper, operationBodyMapper, refactorings, node);
				//}
			}
			if(inlineMatchCondition(operationBodyMapper, mapper)) {
				InlineOperationRefactoring inlineOperationRefactoring =	new InlineOperationRefactoring(operationBodyMapper, mapper.getContainer1(), removedOperationInvocations);
				//a refactoring created for one of several calls covers that call, and a refactoring created for the call representing all calls covers all of them
				inlineOperationRefactoring.mapReturnedExpressionAtCallSites(allCallSites ? removedOperationInvocations : List.of(removedOperationInvocation));
				refactorings.add(inlineOperationRefactoring);
			}
			else {
				//add any mappings back to parent mapper as non-mapped statements
				for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
					AbstractCodeFragment fragment2 = mapping.getFragment2();
					if(fragment2 instanceof CompositeStatementObject) {
						if(!mapper.getNonMappedInnerNodesT2().contains(fragment2)) {
							mapper.getNonMappedInnerNodesT2().add((CompositeStatementObject)fragment2);
						}
					}
					else {
						if(!mapper.getNonMappedLeavesT2().contains(fragment2)) {
							mapper.getNonMappedLeavesT2().add(fragment2);
						}
					}
				}
			}
		}
	}

	private void processNestedMapper(UMLOperationBodyMapper mapper,
			UMLOperationBodyMapper operationBodyMapper, List<InlineOperationRefactoring> refactorings, CallTreeNode node) throws RefactoringMinerTimedOutException {
		for(InlineOperationRefactoring inline : refactorings) {
			if(inline.getBodyMapper().getContainer1().equals(node.getInvokedOperation()) && inline.getBodyMapper().getContainer2().equals(mapper.getContainer2())) {
				return;
			}
		}
		UMLOperationBodyMapper nestedMapper = createMapperForInlinedMethod(mapper, node.getInvokedOperation(), node.getInvocation(), true);
		if(inlineMatchCondition(nestedMapper, mapper)) {
			List<AbstractCall> nestedMatchingInvocations = matchingInvocations(node.getInvokedOperation(), node.getOriginalOperation().getAllOperationInvocations(), node.getOriginalOperation());
			InlineOperationRefactoring nestedRefactoring = new InlineOperationRefactoring(nestedMapper, mapper.getContainer1(), nestedMatchingInvocations);
			refactorings.add(nestedRefactoring);
			operationBodyMapper.addChildMapper(nestedMapper);
		}
		else {
			//add any mappings back to parent mapper as non-mapped statements
			for(AbstractCodeMapping mapping : nestedMapper.getMappings()) {
				AbstractCodeFragment fragment2 = mapping.getFragment2();
				if(fragment2 instanceof CompositeStatementObject) {
					if(!mapper.getNonMappedInnerNodesT2().contains(fragment2)) {
						mapper.getNonMappedInnerNodesT2().add((CompositeStatementObject)fragment2);
					}
				}
				else {
					if(!mapper.getNonMappedLeavesT2().contains(fragment2)) {
						mapper.getNonMappedLeavesT2().add(fragment2);
					}
				}
			}
		}
	}

	private boolean containsRefactoringWithIdenticalMappings(List<InlineOperationRefactoring> refactorings, UMLOperationBodyMapper mapper) {
		Set<AbstractCodeMapping> newMappings = mapper.getMappings();
		for(InlineOperationRefactoring ref : refactorings) {
			Set<AbstractCodeMapping> oldMappings = ref.getBodyMapper().getMappings();
			if(oldMappings.containsAll(newMappings)) {
				return true;
			}
		}
		return false;
	}

	private List<AbstractCall> matchingInvocations(UMLOperation removedOperation, List<AbstractCall> operationInvocations, VariableDeclarationContainer callerOperation) {
		List<AbstractCall> removedOperationInvocations = new ArrayList<AbstractCall>();
		for(AbstractCall invocation : operationInvocations) {
			if(invocation.matchesOperation(removedOperation, callerOperation, classDiff, modelDiff)) {
				removedOperationInvocations.add(invocation);
			}
		}
		return removedOperationInvocations;
	}

	//like ExtractOperationDetection.findParentMapping, the mapping of the composite statement containing the statement with the call in the target method before the inline
	private AbstractCodeMapping findParentMapping(AbstractCall operationInvocation) {
		AbstractCodeFragment statementContainingOperationInvocation = null;
		for(AbstractCodeFragment leaf : mapper.getNonMappedLeavesT1()) {
			if(leaf.getLocationInfo().subsumes(operationInvocation.getLocationInfo())) {
				statementContainingOperationInvocation = leaf;
				break;
			}
		}
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(mapping instanceof LeafMapping) {
				if(mapping.getFragment1().getLocationInfo().subsumes(operationInvocation.getLocationInfo())) {
					statementContainingOperationInvocation = mapping.getFragment1();
				}
			}
			if(statementContainingOperationInvocation != null) {
				if(mapping.getFragment1().equals(statementContainingOperationInvocation.getParent())) {
					return mapping;
				}
				if(statementContainingOperationInvocation.getParent() != null && statementContainingOperationInvocation.getParent().getParent() != null &&
						statementContainingOperationInvocation.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
						mapping.getFragment1().equals(statementContainingOperationInvocation.getParent().getParent())) {
					return mapping;
				}
				if(operationInvocation.getContainer() instanceof LambdaExpressionObject && mapping.getFragment1().getLambdas().contains(operationInvocation.getContainer())) {
					return mapping;
				}
			}
		}
		return null;
	}

	private UMLOperationBodyMapper createMapperForInlinedMethod(UMLOperationBodyMapper mapper,
			UMLOperation removedOperation, AbstractCall removedOperationInvocation, boolean nested) throws RefactoringMinerTimedOutException {
		Map<String, String> parameterToArgumentMap = removedOperationInvocation.parameterToArgumentMap(removedOperation.getParametersWithoutReturnType());
		UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, mapper, parameterToArgumentMap, new LinkedHashMap<String, String>(), classDiff, removedOperationInvocation, nested);
		return operationBodyMapper;
	}

	//the calls are added in breadth-first order, the order in which the nodes are processed, so that a call reachable on several paths is kept on the shortest one
	private void generateCallTree(UMLOperation operation, CallTreeNode parent, CallTree callTree) {
		Deque<CallTreeNode> queue = new ArrayDeque<CallTreeNode>();
		queue.add(parent);
		while(!queue.isEmpty()) {
			CallTreeNode current = queue.poll();
			UMLOperation caller = current == parent ? operation : current.getInvokedOperation();
			List<AbstractCall> invocations = caller.getAllOperationInvocations();
			for(UMLOperation removedOperation : removedOperations) {
				for(AbstractCall invocation : invocations) {
					if(invocation.matchesOperation(removedOperation, caller, classDiff, modelDiff)) {
						if(!callTree.containsInPathToRootOrSibling(current, removedOperation)) {
							CallTreeNode node = new CallTreeNode(current, caller, removedOperation, invocation);
							if(callTree.addChild(current, node)) {
								queue.add(node);
							}
						}
					}
				}
			}
		}
	}

	private List<AbstractCall> getInvocationsInTargetOperationBeforeInline(UMLOperationBodyMapper mapper) {
		List<AbstractCall> operationInvocations = mapper.getContainer1().getAllOperationInvocations();
		for(AbstractCodeFragment statement : mapper.getNonMappedLeavesT1()) {
			ExtractOperationDetection.addStatementInvocations(operationInvocations, statement);
			if(classDiff != null) {
				for(UMLAnonymousClass anonymousClass : classDiff.getRemovedAnonymousClasses()) {
					if(statement.getLocationInfo().subsumes(anonymousClass.getLocationInfo())) {
						for(UMLOperation anonymousOperation : anonymousClass.getOperations()) {
							for(AbstractCall anonymousInvocation : anonymousOperation.getAllOperationInvocations()) {
								if(!ExtractOperationDetection.containsInvocation(operationInvocations, anonymousInvocation)) {
									operationInvocations.add(anonymousInvocation);
								}
							}
						}
					}
				}
			}
		}
		return operationInvocations;
	}

	private boolean inlineMatchCondition(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper parentMapper) {
		if(operationBodyMapper.getContainer1().getBody() != null) {
			List<AbstractStatement> statements = operationBodyMapper.getContainer1().getBody().getCompositeStatement().getStatements();
			if(statements.size() == 1 && statements.get(0) instanceof StatementObject) {
				StatementObject statement = (StatementObject)statements.get(0);
				if(statement.getVariables().size() == 1) {
					String variable = statement.getVariables().get(0).getString();
					if(statement.getString().equals(LANG1.RETURN_SPACE + variable + LANG1.STATEMENT_TERMINATION)) {
						return false;
					}
				}
			}
		}
		int delegateStatements = 0;
		for(AbstractCodeFragment statement : operationBodyMapper.getNonMappedLeavesT1()) {
			AbstractCall invocation = statement.invocationCoveringEntireFragment();
			if(invocation != null && invocation.matchesOperation(operationBodyMapper.getContainer1(), parentMapper.getContainer1(), classDiff, modelDiff)) {
				delegateStatements++;
			}
		}
		int mappings = operationBodyMapper.mappingsWithoutBlocks();
		int nonMappedElementsT1 = operationBodyMapper.nonMappedElementsT1()+operationBodyMapper.nonMappedLambdaElementsT1()-delegateStatements;
		int nonMappedElementsT2 = operationBodyMapper.nonMappedElementsT2();
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			List<VariableDeclaration> variableDeclarations = mapping.getFragment1().getVariableDeclarations();
			if(variableDeclarations.size() > 0) {
				for(VariableDeclaration variableDeclaration : variableDeclarations) {
					for(AbstractCodeFragment leaf1 : operationBodyMapper.getNonMappedLeavesT1()) {
						if(leaf1.countableStatement() && leaf1.getString().equals(LANG1.RETURN_SPACE + variableDeclaration.getVariableName() + LANG1.STATEMENT_TERMINATION)) {
							nonMappedElementsT1--;
							break;
						}
					}
	 			}
			}
			if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) ||
					mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK)) {
				CompositeStatementObjectMapping compositeMapping = (CompositeStatementObjectMapping)mapping;
				int nestedMappings = operationBodyMapper.mappingsNestedUnderCompositeExcludingBlocks(compositeMapping);
				if(nestedMappings == 0) {
					mappings--;
				}
			}
			if(mapping.getFragment1() instanceof StatementObject && mapping.getFragment2() instanceof AbstractExpression &&
					mapping.getFragment2().getString().endsWith("++")) {
				mappings--;
			}
		}
		for(VariableDeclaration variableDeclaration : operationBodyMapper.getContainer1().getParameterDeclarationList()) {
			for(AbstractCodeFragment leaf1 : operationBodyMapper.getNonMappedLeavesT1()) {
				if(leaf1.countableStatement() && leaf1.getString().equals(LANG1.RETURN_SPACE + variableDeclaration.getVariableName() + LANG1.STATEMENT_TERMINATION)) {
					nonMappedElementsT1--;
					break;
				}
			}
		}
		if(nonMappedElementsT1 == 1) {
			for(AbstractCodeFragment fragment1 : operationBodyMapper.getNonMappedLeavesT1()) {
				List<VariableDeclaration> variableDeclarations = fragment1.getVariableDeclarations();
				if(variableDeclarations.size() > 0) {
					for(VariableDeclaration variableDeclaration : variableDeclarations) {
						for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
							boolean matchingReplacementFound = false;
							for(Replacement r : mapping.getReplacements()) {
								if(r.getBefore().equals(variableDeclaration.getVariableName())) {
									matchingReplacementFound = true;
								}
							}
							for(TernaryOperatorExpression exp : mapping.getFragment1().getTernaryOperatorExpressions()) {
								if(exp.getThenExpression().getString().equals(variableDeclaration.getVariableName()) ||
										exp.getElseExpression().getString().equals(variableDeclaration.getVariableName())) {
									matchingReplacementFound = true;
								}
							}
							if(matchingReplacementFound) {
								nonMappedElementsT1--;
								break;
							}
						}
		 			}
				}
			}
		}
		List<AbstractCodeMapping> exactMatchList = operationBodyMapper.getExactMatches();
		boolean exactMatchForInt = exactMatchList.size() == 1 && exactMatchList.get(0).getFragment1().getString().startsWith("for(int i=0;");
		List<AbstractCodeMapping> exactMatchListWithoutMatchesInNestedContainers = operationBodyMapper.getExactMatchesWithoutMatchesInNestedContainers();
		int exactMatches = exactMatchList.size();
		int exactMatchesWithoutMatchesInNestedContainers = exactMatchListWithoutMatchesInNestedContainers.size();
		return mappings > 0 && (mappings > nonMappedElementsT1 ||
				(exactMatches >= mappings && !exactMatchForInt && nonMappedElementsT2 == 0) ||
				(exactMatchesWithoutMatchesInNestedContainers == 1 && !exactMatchListWithoutMatchesInNestedContainers.get(0).getFragment1().throwsNewException() && nonMappedElementsT1-exactMatchesWithoutMatchesInNestedContainers < 10) ||
				(exactMatches > 1 && nonMappedElementsT1-exactMatches < 20));
	}

	//the call of the removed overload resolves to an operation with default parameter values, i.e., start() -> fun start(port: Int = 0)
	private boolean invocationMatchesWithOperationHavingDefaultParameterValues(AbstractCall removedOperationInvocation, List<AbstractCall> operationInvocationsInNewMethod) {
		if(classDiff != null && operationInvocationsInNewMethod.contains(removedOperationInvocation)) {
			for(UMLOperation operation : classDiff.getNextClass().getOperations()) {
				if(operation.getName().equals(removedOperationInvocation.getName()) && operation.hasDefaultParameterValuesAfter(removedOperationInvocation.arguments().size())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean invocationMatchesWithAddedOperation(AbstractCall removedOperationInvocation, VariableDeclarationContainer callerOperation, List<AbstractCall> operationInvocationsInNewMethod) {
		if(operationInvocationsInNewMethod.contains(removedOperationInvocation)) {
			if(classDiff != null) {
				for(UMLOperation addedOperation : classDiff.getAddedOperations()) {
					if(removedOperationInvocation.matchesOperation(addedOperation, callerOperation, classDiff, modelDiff)) {
						return true;
					}
				}
			}
		}
		return false;
	}
}
