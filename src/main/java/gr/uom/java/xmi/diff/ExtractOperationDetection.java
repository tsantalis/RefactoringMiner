package gr.uom.java.xmi.diff;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringMinerTimedOutException;

import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.InferredType;
import gr.uom.java.xmi.ModuleContainer;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.BodyVocabulary;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.ComprehensionExpression;
import gr.uom.java.xmi.decomposition.CompositeStatementObjectMapping;
import gr.uom.java.xmi.decomposition.JsxElement;
import gr.uom.java.xmi.decomposition.JsxElementPairs;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.LeafMapping;
import gr.uom.java.xmi.decomposition.MethodReference;
import gr.uom.java.xmi.decomposition.ObjectCreation;
import gr.uom.java.xmi.decomposition.OperationInvocation;
import gr.uom.java.xmi.decomposition.ReplacementUtil;
import gr.uom.java.xmi.decomposition.StatementObject;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.decomposition.replacement.JsxElementReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;

public class ExtractOperationDetection {
	private UMLOperationBodyMapper mapper;
	private List<UMLOperation> addedOperations;
	private UMLAbstractClassDiff classDiff;
	private UMLModelDiff modelDiff;
	private List<AbstractCall> operationInvocations;
	private Map<CallTreeNode, CallTree> callTreeMap = new LinkedHashMap<CallTreeNode, CallTree>();
	private Map<UMLOperation, List<AbstractCall>> callCountMap = null;
	private List<UMLOperation> potentiallyMovedOperations = new ArrayList<UMLOperation>();
	private final Constants LANG1;
	private final Constants LANG2;

	public ExtractOperationDetection(UMLOperationBodyMapper mapper, List<UMLOperation> addedOperations, UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff, boolean invocationsFromOtherMappers) {
		this.LANG1 = mapper.LANG1;
		this.LANG2 = mapper.LANG2;
		this.mapper = mapper;
		this.addedOperations = addedOperations;
		this.classDiff = classDiff;
		this.modelDiff = modelDiff;
		if(invocationsFromOtherMappers) {
			addInvocationsFromOtherMappers();
		}
		else {
			this.operationInvocations = getInvocationsInSourceOperationAfterExtractionExcludingInvocationsInExactlyMappedStatements(mapper);
		}
	}

	public ExtractOperationDetection(UMLOperationBodyMapper mapper, List<UMLOperation> addedOperations, UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff) {
		this(mapper, addedOperations, classDiff, modelDiff, false);
	}

	public ExtractOperationDetection(UMLOperationBodyMapper mapper, List<UMLOperation> potentiallyMovedOperations, List<UMLOperation> addedOperations, UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff) {
		this(mapper, addedOperations, classDiff, modelDiff);
		this.potentiallyMovedOperations = potentiallyMovedOperations;
	}

	private void addInvocationsFromOtherMappers() {
		this.operationInvocations = new ArrayList<>();
		for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
			if(!mapper.equals(this.mapper)) {
				for(AbstractCodeFragment statement : mapper.getNonMappedLeavesT2()) {
					addStatementInvocations(operationInvocations, statement);
				}
				for(AbstractCodeMapping mapping : mapper.getMappings()) {
					if(!mapping.isExact()) {
						addStatementInvocations(operationInvocations, mapping.getFragment2());
					}
				}
			}
		}
	}

	public List<UMLOperation> getAddedOperationsSortedByCalls() {
		this.callCountMap = new LinkedHashMap<>();
		List<UMLOperation> sorted = new ArrayList<>();
		List<Integer> counts = new ArrayList<>();
		for(UMLOperation addedOperation : addedOperations) {
			List<AbstractCall> matchingInvocations = matchingInvocations(addedOperation, operationInvocations, mapper.getContainer2());
			if(!matchingInvocations.isEmpty()) {
				callCountMap.put(addedOperation, matchingInvocations);
				int count = matchingInvocations.size();
				if(sorted.isEmpty()) {
					sorted.add(addedOperation);
					counts.add(count);
				}
				else {
					boolean inserted = false;
					for(int i=0; i<counts.size(); i++) {
						if(count > counts.get(i)) {
							sorted.add(i, addedOperation);
							counts.add(i, count);
							inserted = true;
							break;
						}
					}
					if(!inserted) {
						sorted.add(counts.size(), addedOperation);
						counts.add(counts.size(), count);
					}
				}
			}
		}
		return sorted;
	}

	//an inline function replaced with the added function passed by its name, i.e., onStop={(e) => {...}} replaced with onStop={handleStop}
	private static boolean lambdaReplacedWithFunctionReference(UMLOperationBodyMapper mapper, UMLOperation addedOperation) {
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(!mapping.isExact() && mapping.getFragment1().getLambdas().size() > mapping.getFragment2().getLambdas().size()) {
				for(JsxElement element : mapping.getFragment2().getJsxElements()) {
					for(MethodReference reference : element.getFunctionReferences()) {
						if(reference.getName().equals(addedOperation.getName())) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	//a variant of a C/C++ function in a sibling preprocessor branch, whose other variants are matched, is called by the callers of the function before too,
	//i.e., alloc_thread_stack_node() of #ifdef CONFIG_X[1] called by dup_task_struct(), so it is extracted only from a variant of the function
	private boolean variantOfMappedFunctionCalledBefore(UMLOperation addedOperation) {
		if(addedOperation.getPreprocessorBranch() == null || mapper.getContainer1().getName().equals(addedOperation.getName())) {
			return false;
		}
		for(UMLOperationBodyMapper other : classDiff.getOperationBodyMapperList()) {
			if(other.getOperation2() != null && other.getOperation2() != addedOperation && other.getOperation2().getName().equals(addedOperation.getName()) &&
					other.getOperation2().getParameterTypeList().equals(addedOperation.getParameterTypeList())) {
				return true;
			}
		}
		return false;
	}

	//the call replaces a part of a statement, which is not a method invocation, i.e., return isEnabled() ? cAccentDark : cAccentLight; -> return getAccentColor(isEnabled());
	private boolean changedStatementContainsCall(UMLOperation addedOperation) {
		for(AbstractCall invocation : matchingInvocations(addedOperation, operationInvocations, mapper.getContainer2())) {
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				if(!mapping.getReplacements().isEmpty() && containsCall(mapping.getFragment2(), invocation)) {
					return true;
				}
			}
		}
		return false;
	}

	public List<ExtractOperationRefactoring> check(UMLOperation addedOperation) throws RefactoringMinerTimedOutException {
		List<ExtractOperationRefactoring> refactorings = new ArrayList<ExtractOperationRefactoring>();
		if(modelDiff != null && modelDiff.refactoringListContainsAnotherMoveRefactoringWithTheSameAddedOperation(addedOperation)) {
			return refactorings;
		}
		if(variantOfMappedFunctionCalledBefore(addedOperation)) {
			return refactorings;
		}
		if(!mapper.getNonMappedLeavesT1().isEmpty() || !mapper.getNonMappedInnerNodesT1().isEmpty() ||
			!mapper.getReplacementsInvolvingMethodInvocation().isEmpty() || mapper.containsCompositeMappingWithoutReplacements() || mapper.containsLambdaMapper() ||
			lambdaReplacedWithFunctionReference(mapper, addedOperation) || changedStatementContainsCall(addedOperation)) {
			List<AbstractCall> addedOperationInvocations = callCountMap != null ? callCountMap.get(addedOperation) : matchingInvocations(addedOperation, operationInvocations, mapper.getContainer2());
			if(addedOperationInvocations.size() > 0 && !invocationMatchesWithOperationHavingDefaultParameterValues(addedOperationInvocations.get(0), mapper.getContainer1().getAllOperationInvocations())) {
				int otherAddedMethodsCalled = 0;
				int otherAddedMethodsCalledWithSameOrMoreCallSites = 0;
				for(UMLOperation addedOperation2 : this.addedOperations) {
					if(!addedOperation.equals(addedOperation2)) {
						List<AbstractCall> addedOperationInvocations2 = callCountMap != null ? callCountMap.get(addedOperation2) : matchingInvocations(addedOperation2, operationInvocations, mapper.getContainer2());
						if(addedOperationInvocations2 != null && addedOperationInvocations2.size() > 0) {
							otherAddedMethodsCalled++;
						}
						if(addedOperationInvocations2 != null && addedOperationInvocations2.size() >= addedOperationInvocations.size()) {
							otherAddedMethodsCalledWithSameOrMoreCallSites++;
						}
					}
				}
				//check if the source method contains more statements than (addedOperationInvocations.size() * addedOperation statements)
				//the calls in the tests of a test suite describe('...', () => {...}) are in separate tests, like calls in separate methods
				boolean moduleWithTestSuites = mapper.getContainer1() instanceof ModuleContainer module && !module.getDescribeMap().isEmpty();
				//one call site stands for all only if all pass the same arguments, i.e., a single parameter-to-argument map fits each call site
				boolean callSitesWithDifferentArguments = false;
				for(AbstractCall invocation : addedOperationInvocations) {
					if(!invocation.arguments().equals(addedOperationInvocations.get(0).arguments())) {
						callSitesWithDifferentArguments = true;
						break;
					}
				}
				if((otherAddedMethodsCalledWithSameOrMoreCallSites == 0 || moduleWithTestSuites || callSitesWithDifferentArguments) &&(otherAddedMethodsCalled == 0 || mapper.getContainer1().stringRepresentation().size() > addedOperationInvocations.size() * addedOperation.stringRepresentation().size())) {
					List<AbstractCall> sortedInvocations = sortInvocationsBasedOnArgumentOccurrences(addedOperationInvocations);
					for(AbstractCall addedOperationInvocation : sortedInvocations) {
						processAddedOperation(addedOperation, refactorings, sortedInvocations, addedOperationInvocation, sortedInvocations.size() == 1);
						if(sortedInvocations.size() == 1 && addedOperationInvocation.arguments().size() == 1) {
							String argument = addedOperationInvocation.arguments().get(0);
							Set<VariableDeclaration> declarations = mapper.getContainer2().variableDeclarationMap().get(argument);
							if(declarations != null && declarations.size() == 1) {
								VariableDeclaration declaration = declarations.iterator().next();
								if(declaration.getInitializer() != null && declaration.getInitializer().getTernaryOperatorExpressions().size() == 1) {
									processAddedOperation(addedOperation, refactorings, sortedInvocations, addedOperationInvocation, sortedInvocations.size() == 1);
								}
							}
						}
					}
				}
				else {
					AbstractCall invocation = addedOperationInvocations.get(0);
					if(addedOperationInvocations.size() > 1) {
						double maxScore = 0;
						for(int i=0; i<addedOperationInvocations.size(); i++) {
							AbstractCodeMapping parentMapping = findParentMapping(mapper, addedOperationInvocations.get(i), addedOperation);
							if(parentMapping != null && parentMapping instanceof CompositeStatementObjectMapping) {
								CompositeStatementObjectMapping compositeMapping = (CompositeStatementObjectMapping)parentMapping;
								double score = compositeMapping.getCompositeChildMatchingScore();
								if(score > maxScore && score > 0.5) {
									invocation = addedOperationInvocations.get(i);
									maxScore = score;
								}
							}
						}
					}
					processAddedOperation(addedOperation, refactorings, addedOperationInvocations, invocation, true);
				}
			}
		}
		return refactorings;
	}

	private AbstractCodeMapping findParentMapping(UMLOperationBodyMapper parentMapper, AbstractCall operationInvocation, UMLOperation addedOperation) {
		AbstractCodeFragment statementContainingOperationInvocation = null; 
		for(AbstractCodeFragment leaf : parentMapper.getNonMappedLeavesT2()) { 
			if(leaf.getLocationInfo().subsumes(operationInvocation.getLocationInfo())) { 
				statementContainingOperationInvocation = leaf; 
				break; 
			} 
		}
		for(AbstractCodeMapping mapping : parentMapper.getMappings()) { 
			if(mapping instanceof LeafMapping) { 
				if(mapping.getFragment2().getLocationInfo().subsumes(operationInvocation.getLocationInfo())) { 
					statementContainingOperationInvocation = mapping.getFragment2(); 
				} 
			} 
			if(statementContainingOperationInvocation != null) { 
				if(mapping.getFragment2().equals(statementContainingOperationInvocation.getParent())) { 
					boolean extractedStatement = parentMapper.getExtractedStatements().containsKey(addedOperation) && parentMapper.getExtractedStatements().get(addedOperation).contains(mapping.getFragment1());
					if(!extractedStatement)
						return mapping; 
				} 
				if(statementContainingOperationInvocation.getParent() != null && statementContainingOperationInvocation.getParent().getParent() != null && 
						statementContainingOperationInvocation.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && 
						mapping.getFragment2().equals(statementContainingOperationInvocation.getParent().getParent())) { 
					return mapping; 
				} 
				if(operationInvocation.getContainer() instanceof LambdaExpressionObject && mapping.getFragment2().getLambdas().contains(operationInvocation.getContainer())) {
					return mapping;
				}
			}
		}
		return null;
	}

	private List<AbstractCall> sortInvocationsBasedOnArgumentOccurrences(List<AbstractCall> invocations) {
		if(invocations.size() > 1) {
			List<AbstractCall> sorted = new ArrayList<AbstractCall>();
			List<String> allVariables = new ArrayList<String>();
			for(CompositeStatementObject composite : mapper.getNonMappedInnerNodesT1()) {
				for(LeafExpression expression : composite.getVariables()) {
					allVariables.add(expression.getString());
				}
			}
			for(AbstractCodeFragment leaf : mapper.getNonMappedLeavesT1()) {
				for(LeafExpression expression : leaf.getVariables()) {
					allVariables.add(expression.getString());
				}
			}
			int max = 0;
			for(AbstractCall invocation : invocations) {
				List<String> arguments = invocation.arguments();
				int occurrences = 0;
				for(String argument : arguments) {
					if(argument.startsWith(LANG2.THIS_DOT) && !allVariables.contains(argument)) {
						String substringAfterThis = argument.substring(5);
						occurrences += Collections.frequency(allVariables, substringAfterThis);
					}
					else {
						occurrences += Collections.frequency(allVariables, argument);
					}
				}
				if(occurrences > max) {
					sorted.add(0, invocation);
					max = occurrences;
				}
				else {
					sorted.add(invocation);
				}
			}
			return sorted;
		}
		else {
			return invocations;
		}
	}

	private void processAddedOperation(UMLOperation addedOperation,
			List<ExtractOperationRefactoring> refactorings,
			List<AbstractCall> addedOperationInvocations, AbstractCall addedOperationInvocation, boolean allCallSites)
			throws RefactoringMinerTimedOutException {
		if(addedOperationInvocation.isSuperCall()) {
			return;
		}
		CallTreeNode root = new CallTreeNode(mapper.getContainer1(), addedOperation, addedOperationInvocation);
		CallTree callTree = null;
		if(callTreeMap.containsKey(root)) {
			callTree = callTreeMap.get(root);
		}
		else {
			callTree = new CallTree(root);
			generateCallTree(addedOperation, root, callTree);
			callTreeMap.put(root, callTree);
		}
		UMLOperationBodyMapper operationBodyMapper = createMapperForExtractedMethod(mapper, mapper.getContainer1(), addedOperation, addedOperationInvocation, false);
		if(operationBodyMapper != null) {
			removeMappingsAssigningReturnedExpressionToAnotherVariable(operationBodyMapper, mapper, addedOperationInvocation, true);
		}
		StatementObject singleReturnStatement = addedOperation.singleReturnStatement();
		if(operationBodyMapper != null && (operationBodyMapper.getMappings().isEmpty() || containsRefactoringWithIdenticalMappings(refactorings, operationBodyMapper)) && singleReturnStatement != null) {
			String s = singleReturnStatement.getString();
			String expression = s.substring(LANG2.RETURN_SPACE.length(), s.length()-LANG2.STATEMENT_TERMINATION.length());
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				for(Replacement r : mapping.getReplacements()) {
					if(r.getAfter().contains(addedOperation.getName() + "(")) {
						if(expression.equals(r.getBefore())) {
							List<LeafExpression> expressions1 = mapping.getFragment1().findExpression(r.getBefore());
							List<LeafExpression> expressions2 = singleReturnStatement.findExpression(expression);
							if(expressions2.size() == 1) {
								for(LeafExpression expression1 : expressions1) {
									LeafMapping newMapping = new LeafMapping(expression1, expressions2.get(0), mapper.getContainer1(), addedOperation);
									operationBodyMapper.addMapping(newMapping);
								}
							}
						}
						else if(operationBodyMapper.getParameterToArgumentMap2().isPresent()) {
							Map<String, String> parameterToArgumentMap = operationBodyMapper.getParameterToArgumentMap2().get();
							String before = r.getBefore();
							for(String key : parameterToArgumentMap.keySet()) {
								String value = parameterToArgumentMap.get(key);
								if(!key.equals(value)) {
									before = ReplacementUtil.performReplacement(before, value, key);
								}
							}
							if(expression.equals(before)) {
								List<LeafExpression> expressions1 = mapping.getFragment1().findExpression(r.getBefore());
								List<LeafExpression> expressions2 = singleReturnStatement.findExpression(expression);
								if(expressions2.size() == 1) {
									for(LeafExpression expression1 : expressions1) {
										LeafMapping newMapping = new LeafMapping(expression1, expressions2.get(0), mapper.getContainer1(), addedOperation);
										operationBodyMapper.addMapping(newMapping);
									}
								}
							}
						}
					}
				}
			}
		}
		if(operationBodyMapper != null) {
			JsxElementPairs.map(operationBodyMapper, mapper, root);
		}
		if(operationBodyMapper != null && operationBodyMapper.getMappings().isEmpty()) {
			mapReturnedExpressionReplacedWithCall(operationBodyMapper, mapper, addedOperation, addedOperationInvocation, null, true);
			if(operationBodyMapper.getMappings().isEmpty()) {
				mapRemovedCallWithinReturnedExpression(operationBodyMapper, mapper, addedOperation, addedOperationInvocation);
			}
		}
		if(operationBodyMapper != null) {
			removeUnrelatedCallsCopiedToOtherAddedOperation(operationBodyMapper, addedOperation);
		}
		boolean skip = operationBodyMapper != null && operationBodyMapper.hasAnonymousClassDiffNestedUnderLambda() && mapper.hasAnonymousClassDiffNestedUnderLambda() &&
				operationBodyMapper.getAnonymousClassDiffs().iterator().next().getOriginalClass().equals(mapper.getAnonymousClassDiffs().iterator().next().getOriginalClass());
		if(operationBodyMapper != null && (!containsRefactoringWithIdenticalMappings(refactorings, operationBodyMapper) || parentMapperContainsOperationInvocation(mapper, operationBodyMapper, addedOperationInvocation)) && !extractedThroughNestedCall(operationBodyMapper) && !skip) {
			List<AbstractCodeMapping> additionalExactMatches = new ArrayList<AbstractCodeMapping>();
			List<CallTreeNode> nodesInBreadthFirstOrder = callTree.getNodesInBreadthFirstOrder();
			for(int i=1; i<nodesInBreadthFirstOrder.size(); i++) {
				CallTreeNode node = nodesInBreadthFirstOrder.get(i);
				if(callTree.representedByCallWithoutExtractedCode(node, mapper.getContainer1())) {
					continue;
				}
				int refactoringsBefore = refactorings.size();
				//if(matchingInvocations(node.getInvokedOperation(), operationInvocations, mapper.getContainer2()).size() == 0) {
					processNestedMapper(operationBodyMapper, operationBodyMapper, refactorings, additionalExactMatches, node, addedOperationInvocations.size() > 1);
				//}
				if(refactorings.size() == refactoringsBefore) {
					callTree.addCallWithoutExtractedCode(node);
				}
			}
			UMLOperation delegateMethod = findDelegateMethod(mapper.getContainer1(), addedOperation, addedOperationInvocation);
			if(extractMatchCondition(operationBodyMapper, additionalExactMatches, false)) {
				ExtractOperationRefactoring extractOperationRefactoring = null;
				if(delegateMethod == null) {
					extractOperationRefactoring = new ExtractOperationRefactoring(operationBodyMapper, mapper.getContainer2(), addedOperationInvocations);
				}
				else {
					extractOperationRefactoring = new ExtractOperationRefactoring(operationBodyMapper, addedOperation,
							mapper.getContainer1(), mapper.getContainer2(), addedOperationInvocations);
				}
				//a refactoring created for one of several calls covers that call, and a refactoring created for the call representing all calls covers all of them
				extractOperationRefactoring.mapReturnedExpressionAtCallSites(allCallSites ? addedOperationInvocations : List.of(addedOperationInvocation));
				refactorings.add(extractOperationRefactoring);
			}
			else {
				//add any mappings back to parent mapper as non-mapped statements
				for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
					AbstractCodeFragment fragment1 = mapping.getFragment1();
					//the parent mapper still maps the statement, i.e., a statement the rejected candidate matched in addition to the parent
					if(mapsStatement(mapper, fragment1)) {
						continue;
					}
					if(fragment1 instanceof CompositeStatementObject) {
						if(!mapper.getNonMappedInnerNodesT1().contains(fragment1)) {
							mapper.getNonMappedInnerNodesT1().add((CompositeStatementObject)fragment1);
						}
					}
					else {
						if(!mapper.getNonMappedLeavesT1().contains(fragment1)) {
							mapper.getNonMappedLeavesT1().add(fragment1);
						}
					}
				}
			}
		}
	}

	//the call replaces a part of a statement, which the added operation returns, i.e., Math.min(channel.size(), end) -> Math.min(fileSize(position), end)
	//with return channel.size(); in fileSize(position)
	//receiver is the object, on which an operation of another class is called, i.e., pair.Value.Serialise() -> pair.Value.InternalSerialise()
	//with return Serialise(); in InternalSerialise() (VRCOSC 4eff3662), and null for an operation of the same class.
	//sharedFields is true, if the operation is declared in the class of the caller or its superclass, and thus returns a field of the same object
	static void mapReturnedExpressionReplacedWithCall(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper mapper, UMLOperation addedOperation, AbstractCall addedOperationInvocation, String receiver, boolean sharedFields) {
		Constants LANG2 = mapper.LANG2;
		AbstractExpression defaultExpression = addedOperation.getDefaultExpression();
		List<AbstractCodeFragment> leaves2 = addedOperation.getBody() != null ? addedOperation.getLeaves() :
			defaultExpression != null ? List.of(defaultExpression) : List.of();
		for(AbstractCodeFragment leaf2 : leaves2) {
			String s = leaf2.getString();
			boolean returnStatement = s.startsWith(LANG2.RETURN_SPACE) && s.endsWith(LANG2.STATEMENT_TERMINATION);
			//the default expression is returned without a return statement
			if((!returnStatement && leaf2 != defaultExpression) || constant(leaf2)) {
				continue;
			}
			String returnedExpression = returnStatement ? s.substring(LANG2.RETURN_SPACE.length(), s.length()-LANG2.STATEMENT_TERMINATION.length()) : s;
			List<LeafExpression> expressions2 = leaf2.findExpression(returnedExpression);
			if(!expressions2.isEmpty() && (sharedFields || usesOnlyParameters(leaf2, addedOperation))) {
				String expression = withArguments(returnedExpression, operationBodyMapper);
				for(AbstractCodeMapping mapping : mapper.getMappings()) {
					if(containsCall(mapping.getFragment2(), addedOperationInvocation)) {
						List<LeafExpression> expressions1 = findExpression(mapping.getFragment1(), expression);
						if(expressions1.size() > findExpression(mapping.getFragment2(), expression).size()) {
							addMappingOfReturnedPart(operationBodyMapper, new LeafMapping(expressions1.get(0), expressions2.get(0), mapper.getContainer1(), addedOperation));
							operationBodyMapper.getNonMappedLeavesT2().remove(leaf2);
							return;
						}
					}
				}
			}
			LeafMapping mapping = mapReturnedCallReplacedWithCall(operationBodyMapper, mapper, leaf2, addedOperation, addedOperationInvocation, receiver);
			if(mapping != null) {
				addMappingOfReturnedPart(operationBodyMapper, mapping);
				operationBodyMapper.getNonMappedLeavesT2().remove(leaf2);
				return;
			}
			mapping = mapExtendedExpressionReplacedWithCall(operationBodyMapper, mapper, leaf2, addedOperation, addedOperationInvocation);
			if(mapping != null && (sharedFields || usesOnlyParameters(leaf2, addedOperation))) {
				addMappingOfReturnedPart(operationBodyMapper, mapping);
				operationBodyMapper.getNonMappedLeavesT2().remove(leaf2);
				return;
			}
		}
		if(addedOperation.getBody() != null) {
			LeafMapping mapping = mapConditionReturningTrueReplacedWithCall(operationBodyMapper, mapper, addedOperation, addedOperationInvocation, sharedFields);
			if(mapping != null) {
				addMappingOfReturnedPart(operationBodyMapper, mapping);
			}
		}
	}

	//the call replaces another call, which is the condition of the added operation for returning true, possibly with swapped operands and for the elements of a collection,
	//i.e., if(!primaryKey.equalsIgnoreCase(colName)) -> if(!isPrimaryKey(colName, pKeys)) with for(String pKey : pKeys) if(colName.equalsIgnoreCase(pKey)) return true; in isPrimaryKey(colName, pKeys) (jfinal 881baed8)
	private static LeafMapping mapConditionReturningTrueReplacedWithCall(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper mapper, UMLOperation addedOperation, AbstractCall addedOperationInvocation, boolean sharedFields) {
		for(CompositeStatementObject composite : addedOperation.getBody().getCompositeStatement().getInnerNodes()) {
			if(!composite.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) || composite.getExpressions().size() != 1 ||
					composite.getLeaves().size() != 1 || !composite.getLeaves().get(0).getString().equals(mapper.LANG2.RETURN_TRUE)) {
				continue;
			}
			AbstractCall call2 = composite.getExpressions().get(0).invocationCoveringEntireFragment();
			//a call without receiver, and a variable which is not a parameter, belong to the other object
			if(call2 == null || (!sharedFields && (call2.getExpression() == null || !composite.getExpressions().get(0).getVariables().stream().allMatch(variable ->
					addedOperation.getParameterNameList().contains(variable.getString()) || loopVariable(variable.getString(), composite))))) {
				continue;
			}
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				if(containsCall(mapping.getFragment2(), addedOperationInvocation)) {
					AbstractCodeFragment replaced = expressionReplacedWithCall(mapping, addedOperationInvocation);
					if(replaced == null) {
						continue;
					}
					for(AbstractCall call1 : mapping.getFragment1().getMethodInvocations()) {
						if(call1.actualString().equals(replaced.getString()) && replaced.getLocationInfo().subsumes(call1.getLocationInfo()) &&
								call1.identicalName(call2) && sameOperands(call1, call2, composite, operationBodyMapper)) {
							LeafMapping conditionMapping = new LeafMapping(call1.asLeafExpression(), call2.asLeafExpression(), mapper.getContainer1(), addedOperation);
							if(call1.getExpression() != null && call2.arguments().contains(call1.getExpression()) || call2.getExpression() != null && call1.arguments().contains(call2.getExpression())) {
								conditionMapping.addReplacement(new MethodInvocationReplacement(call1.actualString(), call2.actualString(), call1, call2, ReplacementType.METHOD_INVOCATION_EXPRESSION_ARGUMENT_SWAPPED));
							}
							return conditionMapping;
						}
					}
				}
			}
		}
		return null;
	}

	//the receivers and arguments are the same in any order, where a loop variable of the second call stands for one operand of the first call
	private static boolean sameOperands(AbstractCall call1, AbstractCall call2, CompositeStatementObject condition2, UMLOperationBodyMapper operationBodyMapper) {
		List<String> operands1 = operands(call1);
		List<String> operands2 = operands(call2);
		if(operands1.size() != operands2.size()) {
			return false;
		}
		List<String> remaining2 = new ArrayList<>();
		for(String operand2 : operands2) {
			if(!operands1.remove(withArguments(operand2, operationBodyMapper))) {
				remaining2.add(operand2);
			}
		}
		return remaining2.isEmpty() || (remaining2.size() == 1 && operands2.size() > 1 && loopVariable(remaining2.get(0), condition2));
	}

	private static List<String> operands(AbstractCall call) {
		List<String> operands = new ArrayList<>(call.arguments());
		if(call.getExpression() != null) {
			operands.add(call.getExpression());
		}
		return operands;
	}

	private static boolean loopVariable(String name, CompositeStatementObject statement) {
		for(CompositeStatementObject parent = statement.getParent(); parent != null; parent = parent.getParent()) {
			if(parent.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
					parent.getVariableDeclarations().stream().anyMatch(declaration -> declaration.getVariableName().equals(name))) {
				return true;
			}
		}
		return false;
	}

	//the added operation returns everything in the expression replaced with its call, and possibly more, i.e., if((SysCommands)wParam == SC_KEYMENU) -> if(GetSysCommand(wParam) == SC_KEYMENU)
	//with (SysCommands)(ToInt32(wParam) & 0xfff0) in GetSysCommand(wParam) (Avalonia c9e7d755)
	private static LeafMapping mapExtendedExpressionReplacedWithCall(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper mapper, AbstractCodeFragment leaf2, UMLOperation addedOperation, AbstractCall addedOperationInvocation) {
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(containsCall(mapping.getFragment2(), addedOperationInvocation)) {
				AbstractCodeFragment replaced = expressionReplacedWithCall(mapping, addedOperationInvocation);
				if(replaced != null && keepsExpression(leaf2, replaced, mapping.getFragment1(), null, addedOperationInvocation, operationBodyMapper)) {
					return new LeafMapping(replaced, leaf2, mapper.getContainer1(), addedOperation);
				}
			}
		}
		//the statements assigning the same variable are not mapped, i.e., extrasLength = extras == null ? 0 : (byte) extras.readableBytes(); -> extrasLength = (byte) checkExtrasLength(extras); (netty 3bacc2d5)
		for(AbstractCodeFragment caller2 : mapper.getNonMappedLeavesT2()) {
			if(containsCall(caller2, addedOperationInvocation)) {
				for(AbstractCodeFragment caller1 : mapper.getNonMappedLeavesT1()) {
					AbstractCodeFragment replaced = valueAssignedToSameVariable(caller1, caller2);
					if(replaced != null && keepsExpression(leaf2, replaced, caller1, caller2, addedOperationInvocation, operationBodyMapper)) {
						return new LeafMapping(replaced, leaf2, mapper.getContainer1(), addedOperation);
					}
				}
			}
		}
		return null;
	}

	//the expression of the first statement at the position of the call in the second statement
	private static AbstractCodeFragment expressionReplacedWithCall(AbstractCodeMapping mapping, AbstractCall call) {
		for(Replacement replacement : mapping.getReplacements()) {
			if(replacement.getAfter().equals(call.actualString())) {
				List<LeafExpression> expressions = findExpression(mapping.getFragment1(), replacement.getBefore());
				if(!expressions.isEmpty()) {
					return expressions.get(0);
				}
			}
		}
		List<? extends AbstractCodeFragment> fragments1 = ownFragments(mapping.getFragment1());
		List<? extends AbstractCodeFragment> fragments2 = ownFragments(mapping.getFragment2());
		if(fragments1.size() == fragments2.size()) {
			for(int i=0; i<fragments1.size(); i++) {
				String s1 = fragments1.get(i).getString();
				String s2 = fragments2.get(i).getString();
				int start = s2.indexOf(call.actualString());
				if(start != -1) {
					String suffix = s2.substring(start + call.actualString().length());
					if(s1.length() > start + suffix.length() && s1.startsWith(s2.substring(0, start)) && s1.endsWith(suffix)) {
						String expression = s1.substring(start, s1.length() - suffix.length());
						List<LeafExpression> expressions = fragments1.get(i).findExpression(expression);
						return !expressions.isEmpty() ? expressions.get(0) : expression.equals(s1) ? fragments1.get(i) : null;
					}
				}
			}
		}
		return null;
	}

	private static AbstractCodeFragment valueAssignedToSameVariable(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		if(leaf1.getVariableDeclarations().size() == 1 && leaf2.getVariableDeclarations().size() == 1) {
			return leaf1.getVariableDeclarations().get(0).getVariableName().equals(leaf2.getVariableDeclarations().get(0).getVariableName()) ?
					leaf1.getVariableDeclarations().get(0).getInitializer() : null;
		}
		for(LeafExpression assignment1 : leaf1.getAssignments()) {
			for(LeafExpression assignment2 : leaf2.getAssignments()) {
				int index1 = assignment1.getString().indexOf(leaf1.getLANG().ASSIGNMENT);
				int index2 = assignment2.getString().indexOf(leaf2.getLANG().ASSIGNMENT);
				if(index1 != -1 && index1 == index2 && assignment1.getString().substring(0, index1).equals(assignment2.getString().substring(0, index2))) {
					List<LeafExpression> values = leaf1.findExpression(assignment1.getString().substring(index1 + leaf1.getLANG().ASSIGNMENT.length()));
					return values.isEmpty() ? null : values.get(0);
				}
			}
		}
		return null;
	}

	//every name, call, type and literal of the expression is in the returned expression, or it is an argument of the call, or it is still in the calling statement, if that is given.
	//An expression passed as an argument is not extracted, i.e., print(a.b()) -> print(format(a.b())),
	//and a call, which the added operation makes too, does not call the added operation, i.e., baseGraph.getNodes() with return baseGraph.getNodes(); in getNodes() (graphhopper 7f80425b)
	private static boolean keepsExpression(AbstractCodeFragment returned, AbstractCodeFragment expression, AbstractCodeFragment statement1, AbstractCodeFragment statement2, AbstractCall call, UMLOperationBodyMapper operationBodyMapper) {
		for(String argument : call.arguments()) {
			if(argument.contains(expression.getString())) {
				return false;
			}
		}
		for(AbstractCall returnedCall : returned.getMethodInvocations()) {
			if(returnedCall.actualString().equals(call.actualString())) {
				return false;
			}
			//a call on the replaced variable computes another value, i.e., nestedFilter -> toNestedFilterQuery(context) with return nestedFilter.toQuery(context); (hibernate-search a2024e11)
			if(expression.getString().equals(returnedCall.getExpression())) {
				return false;
			}
		}
		Set<String> returnedParts = names(returned, returned.getLocationInfo(), true);
		Map<String, String> parameterToArgumentMap = operationBodyMapper.getParameterToArgumentMap2().orElse(Map.of());
		Set<String> returnedNames = new HashSet<>();
		Set<String> arguments = new HashSet<>();
		for(String name : names(returned, returned.getLocationInfo(), false)) {
			if(parameterToArgumentMap.containsKey(name)) {
				arguments.add(parameterToArgumentMap.get(name));
			}
			else {
				//version.Major with the argument serverVersion of the parameter version is serverVersion.Major
				returnedNames.add(withArguments(name, operationBodyMapper));
			}
		}
		Set<String> callerParts = statement2 != null ? names(statement2, statement2.getLocationInfo(), true) : Set.of();
		boolean evidence = false;
		for(AbstractCodeFragment own : ownFragments(statement1)) {
			for(AbstractCall call1 : own.getMethodInvocations()) {
				if(expression.getLocationInfo().subsumes(call1.getLocationInfo())) {
					//the caller calls another overload, i.e., getMainThreadExecutor() -> getMainThreadExecutor(jobID) with return scopeToJob(jobID, getMainThreadExecutor()); (flink d6a4eb96)
					if(call1.actualString().equals(expression.getString()) && call1.identicalName(call) && Objects.equals(call1.getExpression(), call.getExpression())) {
						return false;
					}
					if(returned.getMethodInvocations().stream().noneMatch(call2 -> sameOperation(call1, call2, operationBodyMapper))) {
						return false;
					}
					evidence = true;
				}
			}
		}
		for(String part : names(statement1, expression.getLocationInfo(), true)) {
			if(returnedParts.contains(part)) {
				evidence = true;
			}
			else if(!callerParts.contains(part)) {
				return false;
			}
		}
		for(String name : names(statement1, expression.getLocationInfo(), false)) {
			if(returnedNames.contains(name)) {
				evidence = true;
			}
			else if(arguments.stream().noneMatch(argument -> containsAsName(argument, name))) {
				return false;
			}
		}
		return evidence;
	}

	//a call on another receiver is a different operation, i.e., getRootDir() and Jenkins.get().getRootDir() (jenkins cf080960), and so is a method reference,
	//i.e., toString(candidates) and Function::toString (cassandra 35668435)
	private static boolean sameOperation(AbstractCall call1, AbstractCall call2, UMLOperationBodyMapper operationBodyMapper) {
		String receiver2 = call2.getExpression() != null ? withArguments(call2.getExpression(), operationBodyMapper) : null;
		return !(call1 instanceof MethodReference) && !(call2 instanceof MethodReference) && call1.identicalName(call2) &&
				sameReceiver(call1.getExpression(), receiver2, operationBodyMapper.LANG1);
	}

	//the variables, or the created and cast types, and literals within the location
	private static Set<String> names(AbstractCodeFragment fragment, LocationInfo location, boolean parts) {
		Set<String> names = new LinkedHashSet<>();
		for(AbstractCodeFragment own : ownFragments(fragment)) {
			if(!parts) {
				addWithin(names, own.getVariables(), location);
				continue;
			}
			for(AbstractCall creation : own.getCreations()) {
				if(location.subsumes(creation.getLocationInfo())) {
					names.add(creation.getName());
				}
			}
			for(LeafExpression cast : own.getCastExpressions()) {
				if(location.subsumes(cast.getLocationInfo()) && cast.getString().startsWith("(")) {
					names.add(cast.getString().substring(0, cast.getString().indexOf(")") + 1));
				}
			}
			addWithin(names, own.getStringLiterals(), location);
			addWithin(names, own.getCharLiterals(), location);
			addWithin(names, own.getNumberLiterals(), location);
			addWithin(names, own.getBooleanLiterals(), location);
			addWithin(names, own.getNullLiterals(), location);
			addWithin(names, own.getTypeLiterals(), location);
		}
		return names;
	}

	private static void addWithin(Set<String> names, List<LeafExpression> expressions, LocationInfo location) {
		for(LeafExpression expression : expressions) {
			if(location.subsumes(expression.getLocationInfo())) {
				names.add(expression.getString());
			}
		}
	}

	//the part is identical when it differs only by the arguments of the call, like the statements argumentized by the mapper,
	//i.e., e.getMessage() -> ClassUtil.exceptionMessage(e) with return t.getMessage(); in exceptionMessage(t) (JacksonDatabind 103)
	private static void addMappingOfReturnedPart(UMLOperationBodyMapper operationBodyMapper, LeafMapping mapping) {
		operationBodyMapper.getParameterToArgumentMap2().ifPresent(map -> operationBodyMapper.getArgumentization().argumentize(mapping.getFragment2(), map));
		operationBodyMapper.addMapping(mapping);
	}

	//a variable, which is not a parameter, is a field of the other object, and not the variable of the caller with the same name,
	//i.e., return api; in MifosApplication.getApi() (android-client 4a66dec4)
	private static boolean usesOnlyParameters(AbstractCodeFragment leaf, UMLOperation operation) {
		return leaf.getVariables().stream().allMatch(variable -> operation.getParameterNameList().contains(variable.getString()));
	}

	//the call replaces a call or comprehension with other arguments or elements, which the added operation returns, i.e., this.offset = min(offset, data.length) -> this.offset = minPosLen(data, offset)
	//with return Math.min(defaultValue, data.length); in minPosLen(data, defaultValue) (commons-io c070fefb)
	private static LeafMapping mapReturnedCallReplacedWithCall(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper mapper, AbstractCodeFragment leaf2, UMLOperation addedOperation, AbstractCall addedOperationInvocation, String receiver) {
		AbstractCall creation = leaf2.creationCoveringEntireFragment();
		AbstractCall returnedCall = creation != null ? creation : leaf2.invocationCoveringEntireFragment();
		ComprehensionExpression returnedComprehension = leaf2.comprehensionCoveringEntireFragment();
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(containsCall(mapping.getFragment2(), addedOperationInvocation)) {
				if(returnedCall != null) {
					boolean calledOnReceiver = receiver != null && creation == null && returnedCall.expressionIsNullOrThis();
					String callerReceiver = calledOnReceiver ? receiver :
						returnedCall.getExpression() != null ? withArguments(returnedCall.getExpression(), operationBodyMapper) : null;
					List<AbstractCall> calls1 = findCalls(mapping.getFragment1(), returnedCall, callerReceiver);
					if(calledOnReceiver) {
						//another overload is a different operation, i.e., propBinder.bind() -> propBinder.makePropertyValueAndBind() with return bind(makePropertyAndValue()); (hibernate-orm 8577a68e)
						calls1.removeIf(call1 -> call1.arguments().size() != returnedCall.arguments().size());
					}
					if(calls1.size() > findCalls(mapping.getFragment2(), returnedCall, callerReceiver).size()) {
						return new LeafMapping(calls1.get(0).asLeafExpression(), returnedCall.asLeafExpression(), mapper.getContainer1(), addedOperation);
					}
				}
				if(returnedComprehension != null) {
					List<ComprehensionExpression> comprehensions1 = findComprehensions(mapping.getFragment1(), returnedComprehension);
					if(comprehensions1.size() > findComprehensions(mapping.getFragment2(), returnedComprehension).size()) {
						return new LeafMapping(comprehensions1.get(0).asLeafExpression(), returnedComprehension.asLeafExpression(), mapper.getContainer1(), addedOperation);
					}
				}
			}
		}
		return null;
	}

	//the declarations computing a value in steps are replaced with a single declaration of the same type calling the added operation, which returns the value computed from the same call,
	//i.e., String subsystemXml = getSubsystemXml(); KernelServices servicesA = super.installInController(subsystemXml); -> KernelServices services = buildKernelServices();
	//with return createKernelServicesBuilder(...).setSubsystemXml(this.getSubsystemXml()).build(); in buildKernelServices() (infinispan 8f446b6d)
	static void mapRemovedCallWithinReturnedExpression(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper mapper, UMLOperation addedOperation, AbstractCall addedOperationInvocation) {
		UMLType type = typeOfDeclarationInitializedWith(addedOperationInvocation, mapper);
		if(type == null || addedOperation.getBody() == null) {
			return;
		}
		List<AbstractCall> callerInvocations = mapper.getContainer2().getAllOperationInvocations();
		for(AbstractCodeFragment leaf2 : addedOperation.getLeaves()) {
			if(!leaf2.getString().startsWith(mapper.LANG2.RETURN_SPACE)) {
				continue;
			}
			for(AbstractCodeFragment leaf1 : mapper.getNonMappedLeavesT1()) {
				AbstractCall removedCall = leaf1.getVariableDeclarations().size() == 1 ? leaf1.invocationCoveringEntireFragment() : null;
				if(removedCall == null || !usedInDeclarationOfType(leaf1.getVariableDeclarations().get(0), type, mapper) || containsSameCall(callerInvocations, removedCall, operationBodyMapper)) {
					continue;
				}
				for(AbstractCall returnedCall : leaf2.getMethodInvocations()) {
					if(sameCall(removedCall, returnedCall, operationBodyMapper)) {
						addMappingOfReturnedPart(operationBodyMapper, new LeafMapping(removedCall.asLeafExpression(), returnedCall.asLeafExpression(), mapper.getContainer1(), addedOperation));
						return;
					}
				}
			}
		}
	}

	//the written type of the variable, which stores the result of the call in a non-mapped statement
	private static UMLType typeOfDeclarationInitializedWith(AbstractCall addedOperationInvocation, UMLOperationBodyMapper mapper) {
		for(AbstractCodeFragment leaf2 : mapper.getNonMappedLeavesT2()) {
			if(leaf2.getVariableDeclarations().size() == 1 && addedOperationInvocation.equals(leaf2.invocationCoveringEntireFragment())) {
				UMLType type = leaf2.getVariableDeclarations().get(0).getType();
				return type instanceof InferredType ? null : type;
			}
		}
		return null;
	}

	private static boolean usedInDeclarationOfType(VariableDeclaration variable, UMLType type, UMLOperationBodyMapper mapper) {
		for(AbstractCodeFragment leaf1 : mapper.getNonMappedLeavesT1()) {
			if(leaf1.getVariableDeclarations().size() == 1 && type.equals(leaf1.getVariableDeclarations().get(0).getType())) {
				VariableDeclaration declaration = leaf1.getVariableDeclarations().get(0);
				if(!declaration.equals(variable) && leaf1.getVariables().stream().anyMatch(v -> v.getString().equals(variable.getVariableName()))) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean containsSameCall(List<AbstractCall> calls, AbstractCall call, UMLOperationBodyMapper operationBodyMapper) {
		for(AbstractCall other : calls) {
			if(sameCall(call, other, operationBodyMapper)) {
				return true;
			}
		}
		return false;
	}

	private static boolean sameCall(AbstractCall call1, AbstractCall call2, UMLOperationBodyMapper operationBodyMapper) {
		String receiver2 = call2.getExpression() != null ? withArguments(call2.getExpression(), operationBodyMapper) : null;
		return call1.identicalName(call2) && sameReceiver(call1.getExpression(), receiver2, operationBodyMapper.LANG1) &&
				call1.arguments().equals(call2.arguments().stream().map(argument -> withArguments(argument, operationBodyMapper)).toList());
	}

	//the expression of the added operation with the arguments of its call in place of its parameters
	private static String withArguments(String expression, UMLOperationBodyMapper operationBodyMapper) {
		if(operationBodyMapper.getParameterToArgumentMap2().isPresent()) {
			for(Map.Entry<String, String> entry : operationBodyMapper.getParameterToArgumentMap2().get().entrySet()) {
				if(!entry.getKey().equals(entry.getValue())) {
					expression = ReplacementUtil.performReplacement(expression, entry.getKey(), entry.getValue());
				}
			}
		}
		return expression;
	}

	private static List<? extends AbstractCodeFragment> ownFragments(AbstractCodeFragment fragment) {
		return fragment instanceof CompositeStatementObject composite ? composite.getExpressions() : List.of(fragment);
	}

	private static List<AbstractCall> findCalls(AbstractCodeFragment fragment, AbstractCall call, String receiver) {
		List<AbstractCall> calls = new ArrayList<>();
		for(AbstractCodeFragment ownFragment : ownFragments(fragment)) {
			for(AbstractCall other : call instanceof ObjectCreation ? ownFragment.getCreations() : ownFragment.getMethodInvocations()) {
				if(other.identicalName(call) && sameReceiver(other.getExpression(), receiver, fragment.getLANG())) {
					calls.add(other);
				}
			}
		}
		return calls;
	}

	//this.cache and cache, or Math and the receiver omitted by a static import of min
	private static boolean sameReceiver(String receiver1, String receiver2, Constants LANG) {
		if(receiver1 == null || receiver2 == null) {
			String receiver = receiver1 == null ? receiver2 : receiver1;
			return receiver == null || receiver.equals(LANG.THIS) || (Character.isUpperCase(receiver.charAt(0)) && !receiver.contains("("));
		}
		return StringUtils.removeStart(receiver1, LANG.THIS_DOT).equals(StringUtils.removeStart(receiver2, LANG.THIS_DOT));
	}

	private static List<ComprehensionExpression> findComprehensions(AbstractCodeFragment fragment, ComprehensionExpression comprehension) {
		List<ComprehensionExpression> comprehensions = new ArrayList<>();
		for(AbstractCodeFragment ownFragment : ownFragments(fragment)) {
			for(ComprehensionExpression other : ownFragment.getComprehensions()) {
				if(other.equalClauses(comprehension)) {
					comprehensions.add(other);
				}
			}
		}
		return comprehensions;
	}

	private static boolean constant(AbstractCodeFragment fragment) {
		return fragment.getVariables().isEmpty() && fragment.getMethodInvocations().isEmpty() && fragment.getCreations().isEmpty();
	}

	//the statement contains the call, but not in the body of a composite statement
	private static boolean containsCall(AbstractCodeFragment fragment, AbstractCall call) {
		if(fragment instanceof CompositeStatementObject composite) {
			for(AbstractExpression expression : composite.getExpressions()) {
				if(expression.getLocationInfo().subsumes(call.getLocationInfo())) {
					return true;
				}
			}
			return false;
		}
		return fragment.getLocationInfo().subsumes(call.getLocationInfo());
	}

	private static List<LeafExpression> findExpression(AbstractCodeFragment fragment, String s) {
		if(fragment instanceof CompositeStatementObject composite) {
			List<LeafExpression> expressions = new ArrayList<LeafExpression>();
			for(AbstractExpression expression : composite.getExpressions()) {
				expressions.addAll(expression.findExpression(s));
			}
			return expressions;
		}
		return fragment.findExpression(s);
	}

	private static boolean mapsStatement(UMLOperationBodyMapper mapper, AbstractCodeFragment fragment1) {
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(mapping.getFragment1().equals(fragment1)) {
				return true;
			}
		}
		return false;
	}

	//a statement matched only by replacing its whole call with an unrelated call of the same name, while another added operation holds an identical copy of it,
	//i.e., await connection.execute("WITH team AS (INSERT ...") -> await admin.execute(sql.SQL("DROP DATABASE {}")...) in _drop_database,
	//while _build_template holds await connection.execute("WITH team AS (INSERT ...") unchanged
	private void removeUnrelatedCallsCopiedToOtherAddedOperation(UMLOperationBodyMapper operationBodyMapper, UMLOperation addedOperation) {
		for(AbstractCodeMapping mapping : new ArrayList<>(operationBodyMapper.getMappings())) {
			if(!(mapping instanceof LeafMapping) || mapping.getReplacements().size() != 1) {
				continue;
			}
			//the statements differ only in the replaced calls, i.e., await call1 -> await call2
			if(!(mapping.getReplacements().iterator().next() instanceof MethodInvocationReplacement replacement) ||
					!replacement.getType().equals(ReplacementType.METHOD_INVOCATION)) {
				continue;
			}
			AbstractCall call1 = replacement.getInvokedOperationBefore();
			AbstractCall call2 = replacement.getInvokedOperationAfter();
			if(call1.arguments().isEmpty() || !call1.argumentIntersection(call2).isEmpty()) {
				continue;
			}
			if(identicalStatementInOtherAddedOperation(mapping.getFragment1(), addedOperation)) {
				operationBodyMapper.removeMapping(mapping);
				operationBodyMapper.getNonMappedLeavesT1().add(mapping.getFragment1());
				operationBodyMapper.getNonMappedLeavesT2().add(mapping.getFragment2());
			}
		}
	}

	private boolean identicalStatementInOtherAddedOperation(AbstractCodeFragment fragment1, UMLOperation addedOperation) {
		for(UMLOperation operation : addedOperations) {
			if(operation != addedOperation && operation.getBody() != null) {
				for(AbstractCodeFragment leaf : operation.getBody().getCompositeStatement().getLeaves()) {
					if(leaf.getString().equals(fragment1.getString())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private void processNestedMapper(UMLOperationBodyMapper mapper, UMLOperationBodyMapper operationBodyMapper,
			List<ExtractOperationRefactoring> refactorings, List<AbstractCodeMapping> additionalExactMatches,
			CallTreeNode node, boolean severalCalls) throws RefactoringMinerTimedOutException {
		UMLOperationBodyMapper nestedMapper = createMapperForExtractedMethod(mapper, node.getOriginalOperation(), node.getInvokedOperation(), node.getInvocation(), true);
		if(nestedMapper != null) {
			JsxElementPairs.map(nestedMapper, this.mapper, node);
		}
		if(nestedMapper != null && !containsRefactoringWithIdenticalMappings(refactorings, nestedMapper)) {
			additionalExactMatches.addAll(nestedMapper.getExactMatches());
			if(extractMatchCondition(nestedMapper, new ArrayList<AbstractCodeMapping>(), true) && (extractMatchCondition(operationBodyMapper, additionalExactMatches, true) || node.getOriginalOperation().delegatesTo(node.getInvokedOperation(), classDiff, modelDiff) != null)) {
				addNestedRefactoring(nestedMapper, mapper, operationBodyMapper, refactorings, node);
				//each call of the extracted operation replaces another copy of the code, i.e., the second call of isAddedInAnonymousClass does not extract the first copy to addIfEqual again (code-tracker 6969d61a)
				if(severalCalls) {
					for(AbstractCodeMapping mapping : nestedMapper.getMappings()) {
						this.mapper.getNonMappedLeavesT1().remove(mapping.getFragment1());
					}
				}
			}
			else {
				//add any mappings back to parent mapper as non-mapped statements
				for(AbstractCodeMapping mapping : nestedMapper.getMappings()) {
					AbstractCodeFragment fragment1 = mapping.getFragment1();
					//the parent mapper still maps the statement, i.e., a statement the rejected candidate matched in addition to the parent
					if(mapsStatement(mapper, fragment1)) {
						continue;
					}
					if(fragment1 instanceof CompositeStatementObject) {
						if(!mapper.getNonMappedInnerNodesT1().contains(fragment1)) {
							mapper.getNonMappedInnerNodesT1().add((CompositeStatementObject)fragment1);
						}
					}
					else {
						if(!mapper.getNonMappedLeavesT1().contains(fragment1)) {
							mapper.getNonMappedLeavesT1().add(fragment1);
						}
					}
				}
				extractReplacedCall(nestedMapper, mapper, operationBodyMapper, refactorings, node);
			}
		}
	}

	private ExtractOperationRefactoring addNestedRefactoring(UMLOperationBodyMapper nestedMapper, UMLOperationBodyMapper mapper, UMLOperationBodyMapper operationBodyMapper,
			List<ExtractOperationRefactoring> refactorings, CallTreeNode node) throws RefactoringMinerTimedOutException {
		List<AbstractCall> nestedMatchingInvocations = matchingInvocations(node.getInvokedOperation(), callsIn(node.getOriginalOperation()), node.getOriginalOperation());
		ExtractOperationRefactoring nestedRefactoring = new ExtractOperationRefactoring(nestedMapper, mapper.getContainer2(), nestedMatchingInvocations);
		refactorings.add(nestedRefactoring);
		operationBodyMapper.addChildMapper(nestedMapper);
		return nestedRefactoring;
	}

	//the call in an extracted statement is replaced with the nested call, whose operation makes the replaced call,
	//i.e., Block.of(fragment, container, currentVersion) in the statement extracted to addIfEqual is replaced with blockOf(statement, container, currentVersion),
	//which returns Block.of((CompositeStatementObject) statement, container, version) (code-tracker 6969d61a)
	private void extractReplacedCall(UMLOperationBodyMapper nestedMapper, UMLOperationBodyMapper mapper, UMLOperationBodyMapper operationBodyMapper,
			List<ExtractOperationRefactoring> refactorings, CallTreeNode node) throws RefactoringMinerTimedOutException {
		List<UMLOperationBodyMapper> callerMappers = new ArrayList<>(operationBodyMapper.getChildMappers());
		callerMappers.add(operationBodyMapper);
		for(UMLOperationBodyMapper callerMapper : callerMappers) {
			if(!callerMapper.getContainer2().equals(node.getOriginalOperation())) {
				continue;
			}
			for(AbstractCodeMapping mapping : callerMapper.getMappings()) {
				for(Replacement r : mapping.getReplacements()) {
					if(r instanceof MethodInvocationReplacement replacement && replacement.getInvokedOperationAfter().getLocationInfo().equals(node.getInvocation().getLocationInfo())) {
						AbstractCall replacedCall = replacement.getInvokedOperationBefore();
						List<AbstractCall> movedCalls = replacedCall.sameCallsPassingParametersOf(node.getInvokedOperation());
						//each call is for another type of the argument, i.e., Block.of((CompositeStatementObject) statement, ...) and Block.of((StatementObject) statement, ...)
						if(movedCalls.size() > 1) {
							movedCalls.removeIf(call -> !sameArgumentTypes(replacedCall, mapper.getContainer1(), call, node.getInvokedOperation()));
						}
						if(movedCalls.size() == 1) {
							AbstractCall movedCall = movedCalls.get(0);
							for(AbstractCodeMapping nestedMapping : new ArrayList<>(nestedMapper.getMappings())) {
								nestedMapper.removeMapping(nestedMapping);
							}
							nestedMapper.addMapping(new LeafMapping(replacedCall.asLeafExpression(), movedCall.asLeafExpression(), mapper.getContainer1(), node.getInvokedOperation()));
							addNestedRefactoring(nestedMapper, mapper, operationBodyMapper, refactorings, node).mapArgumentsOfReplacedCall(mapping, replacedCall, node.getInvocation(), movedCall);
							return;
						}
					}
				}
			}
		}
	}

	private static boolean sameArgumentTypes(AbstractCall call1, VariableDeclarationContainer container1, AbstractCall call2, VariableDeclarationContainer container2) {
		for(int i=0; i<call1.arguments().size(); i++) {
			String type1 = argumentType(call1, i, container1);
			String type2 = argumentType(call2, i, container2);
			if(type1 != null && type2 != null && !type1.equals(type2)) {
				return false;
			}
		}
		return true;
	}

	//the type to which the argument is cast, or the type of the variable passed as argument
	private static String argumentType(AbstractCall call, int index, VariableDeclarationContainer container) {
		String argument = call.arguments().get(index);
		String castType = ExtractOperationRefactoring.castType(argument);
		if(castType != null) {
			return castType;
		}
		for(VariableDeclaration declaration : container.variableDeclarationMap().getOrDefault(argument, Set.of())) {
			if(declaration.getType() != null && declaration.getScope().subsumes(call.getLocationInfo())) {
				return declaration.getType().toString();
			}
		}
		return null;
	}

	//the call of the added overload resolved to an operation with default parameter values, i.e., fun start(port: Int = 0) -> start()
	private boolean invocationMatchesWithOperationHavingDefaultParameterValues(AbstractCall addedOperationInvocation, List<AbstractCall> operationInvocationsInOldMethod) {
		if(classDiff != null && operationInvocationsInOldMethod.contains(addedOperationInvocation)) {
			for(UMLOperation operation : classDiff.getOriginalClass().getOperations()) {
				if(operation.getName().equals(addedOperationInvocation.getName()) && operation.hasDefaultParameterValuesAfter(addedOperationInvocation.arguments().size())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean parentMapperContainsOperationInvocation(UMLOperationBodyMapper parentMapper, UMLOperationBodyMapper childMapper, AbstractCall addedOperationInvocation) {
		AbstractCodeMapping callerMapping = null;
		for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
			if(mapping.getFragment2().getLocationInfo().subsumes(addedOperationInvocation.getLocationInfo())) {
				callerMapping = mapping;
				break;
			}
		}
		if(callerMapping != null && (childMapper.getContainer2().isGetter() || childMapper.getContainer2().isSetter())) {
			for(AbstractCodeMapping mapping : childMapper.getMappings()) {
				if(mapping.getFragment1().equals(callerMapping.getFragment1())) {
					return true;
				}
			}
		}
		return false;
	}

	//the statements are already extracted to the same operation called by another extracted operation,
	//i.e., the call of addIfEqual in the new loop of isAdded extracts nothing more than its call in isAddedInAnonymousClass (code-tracker 6969d61a)
	private boolean extractedThroughNestedCall(UMLOperationBodyMapper operationBodyMapper) {
		for(UMLOperationBodyMapper childMapper : mapper.getChildMappers()) {
			if(childMapper.isNested() && childMapper.getContainer2().equals(operationBodyMapper.getContainer2()) && childMapper.getMappings().containsAll(operationBodyMapper.getMappings())) {
				return true;
			}
		}
		return false;
	}

	private boolean containsRefactoringWithIdenticalMappings(List<ExtractOperationRefactoring> refactorings, UMLOperationBodyMapper mapper) {
		Set<AbstractCodeMapping> newMappings = mapper.getMappings();
		for(ExtractOperationRefactoring ref : refactorings) {
			Set<AbstractCodeMapping> oldMappings = ref.getBodyMapper().getMappings();
			if(oldMappings.containsAll(newMappings)) {
				return true;
			}
		}
		return false;
	}

	private static List<AbstractCall> getInvocationsInSourceOperationAfterExtractionExcludingInvocationsInExactlyMappedStatements(UMLOperationBodyMapper mapper) {
		List<AbstractCall> operationInvocations = mapper.getContainer2().getAllOperationInvocations();
		if(mapper.getClassDiff() != null) {
			List<String> variableReferences = mapper.getContainer2().getAllVariables();
			List<UMLAttribute> attributes = new ArrayList<UMLAttribute>(mapper.getClassDiff().getNextClass().getAttributes());
			//a method of a class can also use the module-level variables of its file, i.e., traverse(file.ast, traverseOpts) in a method of class Transformer (babel ddb1c718)
			UMLModelDiff modelDiff = mapper.getClassDiff().getModelDiff();
			if(modelDiff != null && modelDiff.getChildModel() != null && mapper.getClassDiff().getNextClass() instanceof UMLClass nextClass && !nextClass.isModule()) {
				UMLClass moduleClass = modelDiff.getChildModuleClass(mapper.getClassDiff().getNextClass().getSourceFile());
				if(moduleClass != null) {
					attributes.addAll(moduleClass.getAttributes());
				}
			}
			for(UMLAttribute attribute : attributes) {
				//the module-level attributes are code of the module, i.e., app = create_app() in a Python module
				if((variableReferences.contains(attribute.getName()) || mapper.getContainer2() instanceof ModuleContainer) &&
						attribute.getVariableDeclaration() != null && attribute.getVariableDeclaration().getInitializer() != null) {
					List<AbstractCall> invocations = attribute.getVariableDeclaration().getInitializer().getAllOperationInvocations();
					for(AbstractCall invocation : invocations) {
						if(!operationInvocations.contains(invocation))
							operationInvocations.add(invocation);
					}
				}
			}
		}
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(exactlyMappedInvocations(mapping) || onlyAttributeRenamed(mapping, mapper.getClassDiff())) {
				for(AbstractCall invocation : mapping.getFragment2().getMethodInvocations()) {
					for(ListIterator<AbstractCall> iterator = operationInvocations.listIterator(); iterator.hasNext();) {
						AbstractCall matchingInvocation = iterator.next();
						if(invocation == matchingInvocation || invocation.actualString().equals(matchingInvocation.actualString())) {
							iterator.remove();
							break;
						}
					}
				}
			}
		}
		for(AbstractCodeFragment statement : mapper.getNonMappedLeavesT2()) {
			addStatementInvocations(operationInvocations, statement);
		}
		removeInvocationsInExactLambdaMappings(operationInvocations, mapper);
		addCallsInJsxElements(operationInvocations, mapper);
		addPytestFixtureParameters(operationInvocations, mapper);
		return operationInvocations;
	}

	//the expression returned by an extracted or inlined method replaces the call, so the caller assigns it to the variable the call is assigned to,
	//or to the variable that variable is renamed to, i.e., the call of currentBatch = emptyBatch(), whose currentBatch is renamed to currentBatches,
	//is not inlined to the new batchStartTimes = config.getCursors()...collect(Collectors.toMap(identity(), partition -> start)) (nakadi 25d26f5f)
	static void removeMappingsAssigningReturnedExpressionToAnotherVariable(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper parentMapper, AbstractCall invocation, boolean extract) {
		//the call of a delegate, i.e., services = this.buildKernelServices() calling buildKernelServices(xml), does not assign the value returned by the mapped method (infinispan 8f446b6d)
		VariableDeclarationContainer calledOperation = extract ? operationBodyMapper.getContainer2() : operationBodyMapper.getContainer1();
		if(!invocation.getName().equals(calledOperation.getName()) || invocation.arguments().size() != calledOperation.getParameterNameList().size()) {
			return;
		}
		VariableDeclarationContainer caller = extract ? parentMapper.getContainer2() : parentMapper.getContainer1();
		AbstractCodeFragment callStatement = statementContaining(caller, invocation);
		if(callStatement == null) {
			return;
		}
		String callVariable = assignedVariable(callStatement, invocation.actualString());
		if(callVariable == null) {
			return;
		}
		Set<String> renamedVariables = new HashSet<String>();
		for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
			for(Replacement r : mapping.getReplacements()) {
				if(r.getType().equals(ReplacementType.VARIABLE_NAME)) {
					if(extract && r.getAfter().equals(callVariable)) {
						renamedVariables.add(r.getBefore());
					}
					else if(!extract && r.getBefore().equals(callVariable)) {
						renamedVariables.add(r.getAfter());
					}
				}
			}
		}
		if(renamedVariables.isEmpty()) {
			return;
		}
		List<AbstractCodeMapping> contradictingStatementMappings = new ArrayList<AbstractCodeMapping>();
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			AbstractCodeFragment returnStatement = extract ? mapping.getFragment2() : mapping.getFragment1();
			AbstractCodeFragment callerStatement = extract ? mapping.getFragment1() : mapping.getFragment2();
			if(returnStatement.getLocationInfo().getCodeElementType().equals(CodeElementType.RETURN_STATEMENT)) {
				String variable = assignedVariable(callerStatement, null);
				if(variable != null && !variable.equals(callVariable) && !renamedVariables.contains(variable)) {
					contradictingStatementMappings.add(mapping);
				}
			}
		}
		List<AbstractCodeMapping> mappingsToRemove = new ArrayList<AbstractCodeMapping>();
		for(AbstractCodeMapping statementMapping : contradictingStatementMappings) {
			for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
				if(statementMapping.getFragment1().getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) &&
						statementMapping.getFragment2().getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
					mappingsToRemove.add(mapping);
				}
			}
		}
		for(AbstractCodeMapping mapping : mappingsToRemove) {
			operationBodyMapper.removeMapping(mapping);
		}
	}

	private static AbstractCodeFragment statementContaining(VariableDeclarationContainer container, AbstractCall invocation) {
		if(container.getBody() == null) {
			return null;
		}
		for(AbstractCodeFragment leaf : container.getBody().getCompositeStatement().getLeaves()) {
			if(leaf.getLocationInfo().subsumes(invocation.getLocationInfo())) {
				return leaf;
			}
		}
		return null;
	}

	private static final java.util.regex.Pattern ASSIGNMENT = java.util.regex.Pattern.compile("([\\w$.]+)\\s*=\\s*([^=].*)", java.util.regex.Pattern.DOTALL);

	//the variable a statement declares or assigns, with the given value when one is given
	private static String assignedVariable(AbstractCodeFragment statement, String value) {
		for(VariableDeclaration declaration : statement.getVariableDeclarations()) {
			if(declaration.getInitializer() != null && (value == null || declaration.getInitializer().getString().equals(value))) {
				return declaration.getVariableName();
			}
		}
		String s = statement.getString().trim();
		if(s.endsWith(";")) {
			s = s.substring(0, s.length()-1).trim();
		}
		java.util.regex.Matcher matcher = ASSIGNMENT.matcher(s);
		if(matcher.matches() && (value == null || matcher.group(2).equals(value))) {
			return matcher.group(1);
		}
		return null;
	}

	//the statement calls the same operations on a renamed attribute, i.e., _impl.LineTo(point, isStroked) -> _context.LineTo(point, isStroked) (Avalonia fd6f6fff)
	private static boolean onlyAttributeRenamed(AbstractCodeMapping mapping, UMLAbstractClassDiff classDiff) {
		if(classDiff == null || mapping.getReplacements().size() != 1) {
			return false;
		}
		Replacement replacement = mapping.getReplacements().iterator().next();
		if(!replacement.getType().equals(ReplacementType.VARIABLE_NAME)) {
			return false;
		}
		UMLAttribute before = attribute(classDiff.getOriginalClass(), replacement.getBefore());
		UMLAttribute after = attribute(classDiff.getNextClass(), replacement.getAfter());
		return before != null && after != null && before.getType() != null && before.getType().equals(after.getType()) &&
				attribute(classDiff.getNextClass(), replacement.getBefore()) == null && attribute(classDiff.getOriginalClass(), replacement.getAfter()) == null;
	}

	private static UMLAttribute attribute(UMLAbstractClass umlClass, String name) {
		for(UMLAttribute attribute : umlClass.getAttributes()) {
			if(attribute.getName().equals(name)) {
				return attribute;
			}
		}
		return null;
	}

	private static boolean exactlyMappedInvocations(AbstractCodeMapping mapping) {
		return mapping.isExact() && mapping.getReplacementsInvolvingMethodInvocation().isEmpty() && mapping.getFragment1().getLambdas().size() == mapping.getFragment2().getLambdas().size();
	}

	//the statements of nested callbacks are mapped by the lambda mappers, while the parent mapper may keep them (or the statement passing the callback)
	//in its non-mapped leaves, i.e., the unchanged socket = useSecureConnection ? tls.connect({...}) : net.createConnection(connectOptions)
	//in the callback of ws.on('message', async (data) => {...}), whose tls.connect({...}) is not a call to the extracted connect(connectionInfo) (compass 00209272)
	private static void removeInvocationsInExactLambdaMappings(List<AbstractCall> operationInvocations, UMLOperationBodyMapper mapper) {
		for(UMLOperationBodyMapper lambdaMapper : mapper.getLambdaMappers()) {
			for(AbstractCodeMapping mapping : lambdaMapper.getMappings()) {
				if(exactlyMappedInvocations(mapping)) {
					for(AbstractCall invocation : mapping.getFragment2().getMethodInvocations()) {
						operationInvocations.removeIf(i -> i.getLocationInfo().equals(invocation.getLocationInfo()));
					}
				}
			}
			removeInvocationsInExactLambdaMappings(operationInvocations, lambdaMapper);
		}
	}

	//the pytest fixtures requested by the new parameters of a test or fixture, which pytest calls before it,
	//i.e., database_url(empty_database_url) -> database_url(_migrated_template), where the fixture _migrated_template calls the function extracted from database_url
	private static void addPytestFixtureParameters(List<AbstractCall> operationInvocations, UMLOperationBodyMapper mapper) {
		if(mapper.getClassDiff() == null || !(mapper.getContainer2() instanceof UMLOperation operation2) || !operation2.getLANG().equals(Constants.PYTHON)) {
			return;
		}
		List<String> parameterNames1 = mapper.getContainer1().getParameterNameList();
		for(VariableDeclaration parameter : operation2.getParameterDeclarationList()) {
			String name = parameter.getVariableName();
			if(parameterNames1.contains(name)) {
				continue;
			}
			for(UMLOperation fixture : mapper.getClassDiff().getNextClass().getOperations()) {
				if(fixture.getName().equals(name) && fixture.isPytestFixture()) {
					operationInvocations.add(new MethodReference(parameter));
					break;
				}
			}
		}
	}

	//the JSX elements of components outside the exactly mapped statements, i.e., <ClassCard item={item} /> calling the extracted function ClassCard({ item }),
	//and the functions passed by their name to JSX elements, i.e., handleStop in <Draggable onStop={handleStop} />,
	//which call the function extracted from the replaced inline function <Draggable onStop={(e) => {...}} />
	private static void addCallsInJsxElements(List<AbstractCall> operationInvocations, UMLOperationBodyMapper mapper) {
		if(mapper.getContainer2().getBody() == null) {
			return;
		}
		Set<AbstractCodeFragment> exactlyMappedStatements = new HashSet<AbstractCodeFragment>();
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(mapping.isExact()) {
				exactlyMappedStatements.add(mapping.getFragment2());
			}
		}
		//a component used by the original caller too is not extracted from it, i.e., <QueryResultTable ... /> with the class QueryResultTable rewritten as a function (sqlectron 6d20036c)
		Set<String> usedComponents = new HashSet<String>();
		for(JsxElement element : JsxElementPairs.componentCalls(mapper.getContainer1())) {
			usedComponents.add(element.getTag());
		}
		CompositeStatementObject body = mapper.getContainer2().getBody().getCompositeStatement();
		List<AbstractCodeFragment> statements = new ArrayList<AbstractCodeFragment>(body.getLeaves());
		for(CompositeStatementObject innerNode : body.getInnerNodes()) {
			statements.addAll(innerNode.getExpressions());
		}
		for(AbstractCodeFragment statement : statements) {
			if(!exactlyMappedStatements.contains(statement)) {
				for(JsxElement element : JsxElementPairs.componentCalls(statement)) {
					if(!usedComponents.contains(element.getTag()) && !containsInvocation(operationInvocations, element)) {
						operationInvocations.add(element);
					}
				}
				for(JsxElement element : statement.getJsxElements()) {
					for(MethodReference reference : element.getFunctionReferences()) {
						if(!containsInvocation(operationInvocations, reference)) {
							operationInvocations.add(reference);
						}
					}
				}
			}
		}
	}

	public static List<AbstractCall> getInvocationsInSourceOperationAfterExtraction(UMLOperationBodyMapper mapper) {
		List<AbstractCall> operationInvocations = getInvocationsInSourceOperationAfterExtractionExcludingInvocationsInExactlyMappedStatements(mapper);
		if(operationInvocations.isEmpty()) {
			return operationInvocations;
		}
		List<AbstractCall> invocationsInSourceOperationBeforeExtraction = mapper.getContainer1().getAllOperationInvocations();
		for(AbstractCall invocation : invocationsInSourceOperationBeforeExtraction) {
			for(ListIterator<AbstractCall> iterator = operationInvocations.listIterator(); iterator.hasNext();) {
				AbstractCall matchingInvocation = iterator.next();
				if(invocation.getName().equals(matchingInvocation.getName())) {
					boolean matchingInvocationFound = false;
					for(String argument : invocation.arguments()) {
						if(argument.equals(matchingInvocation.getExpression())) {
							iterator.remove();
							matchingInvocationFound = true;
							break;
						}
					}
					if(matchingInvocationFound) {
						break;
					}
				}
			}
		}
		return operationInvocations;
	}

	public static void addStatementInvocations(List<AbstractCall> operationInvocations, AbstractCodeFragment statement) {
		for(AbstractCall statementInvocation : statement.getMethodInvocations()) {
			if(!containsInvocation(operationInvocations, statementInvocation)) {
				operationInvocations.add(statementInvocation);
			}
		}
		List<LambdaExpressionObject> lambdas = statement.getLambdas();
		for(LambdaExpressionObject lambda : lambdas) {
			for(AbstractCall statementInvocation : lambda.getAllOperationInvocations()) {
				if(!containsInvocation(operationInvocations, statementInvocation)) {
					operationInvocations.add(statementInvocation);
				}
			}
		}
	}

	//the calls in the body of the operation, including the elements calling a component, i.e., <ClassCard item={item} />
	static List<AbstractCall> callsIn(VariableDeclarationContainer operation) {
		List<AbstractCall> calls = new ArrayList<AbstractCall>(operation.getAllOperationInvocations());
		calls.addAll(JsxElementPairs.componentCalls(operation));
		return calls;
	}

	public static boolean containsInvocation(List<AbstractCall> operationInvocations, AbstractCall invocation) {
		for(AbstractCall operationInvocation : operationInvocations) {
			if(operationInvocation.getLocationInfo().equals(invocation.getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private List<AbstractCall> matchingInvocations(UMLOperation operation,
			List<AbstractCall> operationInvocations, VariableDeclarationContainer callerOperation) {
		List<AbstractCall> addedOperationInvocations = new ArrayList<AbstractCall>();
		for(AbstractCall invocation : operationInvocations) {
			if(invocation.matchesOperation(operation, callerOperation, classDiff, modelDiff)) {
				addedOperationInvocations.add(invocation);
			}
		}
		return addedOperationInvocations;
	}

	//the calls are added in breadth-first order, the order in which the nodes are processed, so that a call reachable on several paths is kept on the shortest one
	private void generateCallTree(UMLOperation operation, CallTreeNode parent, CallTree callTree) {
		Deque<CallTreeNode> queue = new ArrayDeque<CallTreeNode>();
		queue.add(parent);
		while(!queue.isEmpty()) {
			CallTreeNode current = queue.poll();
			UMLOperation caller = current == parent ? operation : current.getInvokedOperation();
			List<AbstractCall> invocations = callsIn(caller);
			for(UMLOperation addedOperation : addedOperations) {
				for(AbstractCall invocation : invocations) {
					if(invocation.matchesOperation(addedOperation, caller, classDiff, modelDiff)) {
						if(!callTree.containsInPathToRootOrSibling(current, addedOperation)) {
							CallTreeNode node = new CallTreeNode(current, caller, addedOperation, invocation);
							if(callTree.addChild(current, node)) {
								queue.add(node);
							}
						}
					}
				}
			}
		}
	}

	private UMLOperationBodyMapper createMapperForExtractedMethod(UMLOperationBodyMapper mapper,
			VariableDeclarationContainer originalOperation, UMLOperation addedOperation, AbstractCall addedOperationInvocation, boolean nested) throws RefactoringMinerTimedOutException {
		for(UMLOperation potentiallyMovedOperation : potentiallyMovedOperations) {
			if(potentiallyMovedOperation.equalSignature(addedOperation)) {
				return null;
			}
		}
		Map<String, String> parameterToArgumentMap = addedOperationInvocation.parameterToArgumentMap(addedOperation);
		UMLOperation delegateMethod = findDelegateMethod(originalOperation, addedOperation, addedOperationInvocation);
		return new UMLOperationBodyMapper(mapper,
				delegateMethod != null ? delegateMethod : addedOperation,
				extensionReceiverToImplicitReceiverMap(mapper, addedOperation, addedOperationInvocation), parameterToArgumentMap, classDiff, addedOperationInvocation, nested, Optional.empty(), Optional.empty());
	}

	//the receiver of a call to an extracted Kotlin extension function is the implicit receiver of its body, also when the original code casts it,
	//i.e., d.mode == Mode.Oracle or (d as H2Dialect).mode == Mode.Oracle extracted to fun Dialect.isOracle() = mode == Mode.Oracle called as d.isOracle()
	private static Map<String, String> extensionReceiverToImplicitReceiverMap(UMLOperationBodyMapper mapper, UMLOperation addedOperation, AbstractCall addedOperationInvocation) {
		Map<String, String> parameterToArgumentMap = new LinkedHashMap<String, String>();
		String receiver = addedOperationInvocation.getExpression();
		if(addedOperation.getReceiver().isPresent() && receiver != null) {
			List<AbstractCodeFragment> fragments1 = new ArrayList<AbstractCodeFragment>(mapper.getNonMappedLeavesT1());
			fragments1.addAll(mapper.getNonMappedInnerNodesT1());
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				fragments1.add(mapping.getFragment1());
			}
			for(AbstractCodeFragment fragment1 : fragments1) {
				for(LeafExpression cast : fragment1.getCastExpressions()) {
					if(cast.getString().startsWith(receiver + " as ")) {
						parameterToArgumentMap.put("(" + cast.getString() + ").", "");
					}
				}
			}
			parameterToArgumentMap.put(receiver + ".", "");
		}
		return parameterToArgumentMap;
	}

	//a returned expression extracted into a variable that is returned after more statements use it, i.e., return sign_in_problem_page(message, status) ->
	//page = sign_in_problem_page(message, status_code, sign_in_path); _clear_cookie(page, ...); return page in the extracted method,
	//so the statements between the declaration and the return using the variable complete the returned value
	private static int statementsUsingReturnedVariable(UMLOperationBodyMapper operationBodyMapper, AbstractCodeFragment declaration, AbstractCodeFragment returnStatement, String variableName) {
		int count = 0;
		for(AbstractCodeFragment leaf2 : operationBodyMapper.getNonMappedLeavesT2()) {
			if(leaf2 != returnStatement && leaf2.countableStatement() && leaf2.getVariableDeclarations().isEmpty() &&
					leaf2.getLocationInfo().getStartOffset() > declaration.getLocationInfo().getEndOffset() &&
					leaf2.getLocationInfo().getEndOffset() < returnStatement.getLocationInfo().getStartOffset()) {
				for(LeafExpression variable : leaf2.getVariables()) {
					if(variable.getString().equals(variableName)) {
						count++;
						break;
					}
				}
			}
		}
		return count;
	}

	//only a returned parameter is mapped, thus the entire expression remains in the call site as an argument and nothing is extracted,
	//i.e., mSites = sites; -> mSites = filteredSitesByTextIfInSearchMode(sites); with return sites; in the new method (WordPress-Android 3b95d109)
	static boolean onlyReturnedParameterExtracted(UMLOperationBodyMapper operationBodyMapper) {
		boolean returnedParameter = false;
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			if(UMLModelDiff.returnsVariable(mapping.getFragment2(), operationBodyMapper.LANG2) &&
					operationBodyMapper.getContainer2().getParameterNameList().contains(mapping.getFragment2().getVariables().get(0).getString())) {
				returnedParameter = true;
			}
			else if(!mapping.getFragment2().getString().equals(operationBodyMapper.LANG2.OPEN_BLOCK)) {
				return false;
			}
		}
		return returnedParameter;
	}

	private boolean extractMatchCondition(UMLOperationBodyMapper operationBodyMapper, List<AbstractCodeMapping> additionalExactMatches, boolean forNestedMapper) {
		if(onlyReturnedParameterExtracted(operationBodyMapper) || (modelDiff != null && modelDiff.switchedToAddedOverload(operationBodyMapper))) {
			return false;
		}
		if(operationBodyMapper.getMappings().size() == 1) {
			AbstractCodeMapping mapping = operationBodyMapper.getMappings().iterator().next();
			if(mapping.getFragment1() instanceof AbstractExpression) {
				for(AbstractCodeMapping parentMapping : operationBodyMapper.getParentMapper().getMappings()) {
					if(parentMapping instanceof CompositeStatementObjectMapping) {
						CompositeStatementObject parentComp1 = (CompositeStatementObject) parentMapping.getFragment1();
						CompositeStatementObject parentComp2 = (CompositeStatementObject) parentMapping.getFragment2();
						if(parentComp1.getExpressions().contains(mapping.getFragment1()) &&
								!parentComp2.getMethodInvocations().contains(operationBodyMapper.getOperationInvocation())) {
							return false;
						}
					}
				}
			}
			if(systemCallReplacedWithDelegation(operationBodyMapper)) {
				return false;
			}
			if(operationBodyMapper.isNested() && operationBodyMapper.getParentMapper() != null) {
				if(operationBodyMapper.getParentMapper().getMappings().size() == 1 &&
						operationBodyMapper.getParentMapper().getContainer1().isDelegate() != null &&
						operationBodyMapper.getParentMapper().getContainer2().isDelegate() != null) {
					return false;
				}
			}
		}
		int mappings = operationBodyMapper.mappingsWithoutBlocks() - operationBodyMapper.lambdaShellMappings();
		int nonMappedElementsT1 = operationBodyMapper.nonMappedElementsT1();
		int nonMappedElementsT2 = operationBodyMapper.nonMappedElementsT2();
		List<AbstractCodeMapping> exactMatchList = new ArrayList<AbstractCodeMapping>(operationBodyMapper.getExactMatches());
		boolean exceptionHandlingExactMatch = false;
		boolean throwsNewExceptionExactMatch = false;
		boolean synchronizedBlockExactMatch = false;
		//i.e., return 0. -> return 0 of two unrelated conditions (opencv 3eb143cc)
		boolean constantReturnExactMatch = !exactMatchList.isEmpty() && exactMatchList.stream().allMatch(mapping -> returnsConstant(mapping.getFragment1()));
		if(exactMatchList.size() == 1) {
			AbstractCodeMapping mapping = exactMatchList.get(0);
			if(mapping.getFragment1() instanceof StatementObject && mapping.getFragment2() instanceof StatementObject) {
				StatementObject statement1 = (StatementObject)mapping.getFragment1();
				StatementObject statement2 = (StatementObject)mapping.getFragment2();
				if(statement1.getParent().getString().startsWith("catch(") &&
						statement2.getParent().getString().startsWith("catch(")) {
					exceptionHandlingExactMatch = true;
				}
			}
			if(mapping.getFragment1().throwsNewException() && mapping.getFragment2().throwsNewException()) {
				throwsNewExceptionExactMatch = true;
			}
			if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.SYNCHRONIZED_STATEMENT) &&
					mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.SYNCHRONIZED_STATEMENT)) {
				synchronizedBlockExactMatch = true;
			}
		}
		boolean mappingOwnedByLambda = false;
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			for(Replacement r : mapping.getReplacements()) {
				if(r instanceof JsxElementReplacement elementReplacement && elementReplacement.getDiff().hasMoreCommonThanAddedParts()) {
					mappings += elementReplacement.getDiff().matchedNestedElements();
					nonMappedElementsT2 -= JsxElementPairs.variablesWithoutAddedCode(operationBodyMapper, elementReplacement.getDiff());
				}
			}
			if(mapping.getFragment1().ownedByLambda()) {
				mappingOwnedByLambda = true;
			}
			List<VariableDeclaration> variableDeclarations = mapping.getFragment2().getVariableDeclarations();
			if(variableDeclarations.size() > 0) {
				for(VariableDeclaration variableDeclaration : variableDeclarations) {
					for(AbstractCodeFragment leaf2 : operationBodyMapper.getNonMappedLeavesT2()) {
						if(leaf2.countableStatement() && leaf2.getString().equals(LANG2.RETURN_SPACE + variableDeclaration.getVariableName() + LANG2.STATEMENT_TERMINATION)) {
							nonMappedElementsT2--;
							if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.RETURN_STATEMENT)) {
								nonMappedElementsT2 -= statementsUsingReturnedVariable(operationBodyMapper, mapping.getFragment2(), leaf2, variableDeclaration.getVariableName());
							}
							break;
						}
					}
	 			}
			}
			for(Refactoring r : mapping.getRefactorings()) {
				if(r instanceof ExtractVariableRefactoring) {
					ExtractVariableRefactoring extract = (ExtractVariableRefactoring)r;
					boolean subsumeFound = false;
					for(LeafMapping leafMapping : extract.getSubExpressionMappings()) {
						for(AbstractCodeFragment leaf2 : operationBodyMapper.getNonMappedLeavesT2()) {
							if(leaf2.getLocationInfo().subsumes(leafMapping.getFragment2().getLocationInfo())) {
								subsumeFound = true;
							}
						}
					}
					if(subsumeFound) {
						nonMappedElementsT2--;
						mappings++;
						break;
					}
				}
			}
		}
		if(nonMappedElementsT2 == 1) {
			for(AbstractCodeFragment fragment2 : operationBodyMapper.getNonMappedLeavesT2()) {
				List<VariableDeclaration> variableDeclarations = fragment2.getVariableDeclarations();
				if(variableDeclarations.size() > 0) {
					for(VariableDeclaration variableDeclaration : variableDeclarations) {
						for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
							boolean matchingReplacementFound = false;
							for(Replacement r : mapping.getReplacements()) {
								if(r.getAfter().equals(variableDeclaration.getVariableName())) {
									matchingReplacementFound = true;
								}
							}
							if(matchingReplacementFound) {
								nonMappedElementsT2--;
								break;
							}
						}
		 			}
				}
			}
		}
		else {
			for(AbstractCodeFragment fragment2 : operationBodyMapper.getNonMappedLeavesT2()) {
				if(fragment2.getStringLiterals().size() == 1 && fragment2.getString().equals(LANG2.RETURN_SPACE + fragment2.getStringLiterals().get(0).getString() + LANG2.STATEMENT_TERMINATION)) {
					nonMappedElementsT2--;
				}
			}
		}
		exactMatchList.addAll(additionalExactMatches);
		int exactMatches = exactMatchList.size();
		if(exactMatches == 0 && operationBodyMapper.getMappings().size() >= 1 && operationBodyMapper.getMappings().size() <= 2) {
			int beforeAfterContains = 0;
			AbstractCodeMapping mapping = operationBodyMapper.getMappings().iterator().next();
			for(Replacement r : mapping.getReplacements()) {
				if(containsAsName(r.getAfter(), r.getBefore()) || containsAsName(r.getBefore(), r.getAfter())) {
					beforeAfterContains++;
				}
			}
			if(mappings == 0 && mapping.getFragment1().getString().equals(LANG1.RETURN_THIS) && !mapping.getFragment2().getString().equals(LANG2.RETURN_THIS) &&
					mapping.getFragment2().getString().startsWith(LANG2.RETURN_SPACE) && mapping.getFragment2().getString().endsWith(LANG2.THIS_STATEMENT_TERMINATION)) {
				mappings++;
			}
			if(!initializesUnmappedLoop(operationBodyMapper, mapping.getFragment1()) && !returnsConstant(mapping.getFragment2()) && (beforeAfterContains == mapping.getReplacements().size() || identicalInitializers(mapping))) {
				exactMatches++;
			}
		}
		if(mappings == 1 && exactMatches == 0 && onlyUnrelatedCallMapped(operationBodyMapper)) {
			return false;
		}
		int identicalMatches = 0;
		for(AbstractCodeMapping mapping : additionalExactMatches) {
			if(mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
				identicalMatches++;
			}
		}
		return (mappings > 0 || (forNestedMapper && identicalMatches > 1)) && (mappings > nonMappedElementsT2 || (mappings > 1 && mappings >= nonMappedElementsT2) ||
				(exactMatches >= mappings && nonMappedElementsT1 == 0) ||
				(exactMatches == 1 && !throwsNewExceptionExactMatch && !synchronizedBlockExactMatch && !constantReturnExactMatch && nonMappedElementsT2-exactMatches <= 10) ||
				(!exceptionHandlingExactMatch && !constantReturnExactMatch && exactMatches > 1 && additionalExactMatches.size() <= exactMatches && nonMappedElementsT2-exactMatches < 20) ||
				(mappings == 1 && mappings > operationBodyMapper.nonMappedLeafElementsT2()) ||
				(mappings >= 1 && mappingOwnedByLambda && mappings >= operationBodyMapper.nonMappedLeafElementsT2())) ||
				argumentExtractedWithDefaultReturnAdded(operationBodyMapper);
	}

	//a returned constant, like return true, is no evidence of extracted code, i.e., return {"ok": True} in a new Python method returning the same status as the original
	private static boolean returnsConstant(AbstractCodeFragment fragment) {
		return fragment.getLocationInfo().getCodeElementType().equals(CodeElementType.RETURN_STATEMENT) &&
				fragment.getVariables().isEmpty() && fragment.getMethodInvocations().isEmpty() && fragment.getCreations().isEmpty();
	}

	//the initializer of a loop is no evidence of extracted code without the loop, i.e., k = 0 of for(k = 0; k < m; k++) -> int k = 0 (opencv eca8ab30)
	private static boolean initializesUnmappedLoop(UMLOperationBodyMapper operationBodyMapper, AbstractCodeFragment fragment1) {
		CompositeStatementObject loop = fragment1.getParent();
		if(loop == null || !loop.isLoop() || mapsStatement(operationBodyMapper, loop)) {
			return false;
		}
		//the initializer of a C/C++ loop is a statement before its body
		int index = loop.getStatements().indexOf(fragment1);
		return fragment1.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT_INITIALIZER) || (index != -1 && index < loop.getStatements().size() - 1);
	}

	//the only mapped statement has a replaced call, and no name in common with the statement it is mapped to, i.e., store.getUserConfig('1234') -> fs.writeFile(filePath, JSON.stringify(data)) (compass 63036d30)
	private static boolean onlyUnrelatedCallMapped(UMLOperationBodyMapper operationBodyMapper) {
		boolean unrelatedCall = false;
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			if(mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
				//the braces of a block
				continue;
			}
			boolean replacedCall = !mapping.getFragment1().getMethodInvocations().isEmpty() && !mapping.getReplacementsInvolvingMethodInvocation().isEmpty();
			if(!(mapping.getFragment1() instanceof StatementObject) || !replacedCall || !BodyVocabulary.haveNothingInCommon(mapping)) {
				return false;
			}
			unrelatedCall = true;
		}
		return unrelatedCall;
	}

	//the declared variables have the same initializer, i.e., int idx = decodePrefixedInteger(in, 6) -> int i = decodePrefixedInteger(in, prefixLength) (netty e5263452)
	private boolean identicalInitializers(AbstractCodeMapping mapping) {
		if(mapping.getFragment1().getVariableDeclarations().size() != 1 || mapping.getFragment2().getVariableDeclarations().size() != 1 || constant(mapping.getFragment1())) {
			return false;
		}
		String s1 = mapping.getArgumentizedString1();
		String s2 = mapping.getArgumentizedString2();
		int index1 = s1.indexOf(LANG1.ASSIGNMENT);
		int index2 = s2.indexOf(LANG2.ASSIGNMENT);
		return index1 != -1 && index2 != -1 && s1.substring(index1 + LANG1.ASSIGNMENT.length()).equals(s2.substring(index2 + LANG2.ASSIGNMENT.length()));
	}

	//the text contains the part at the start of a name, i.e., x in this.x, w in word, or channel in channels[channelIndex], but not vm in stack_vm_area
	private static boolean containsAsName(String text, String part) {
		if(part.isEmpty() || !Character.isJavaIdentifierPart(part.charAt(0))) {
			return text.contains(part);
		}
		for(int index = text.indexOf(part); index != -1; index = text.indexOf(part, index + 1)) {
			if(index == 0 || !Character.isJavaIdentifierPart(text.charAt(index - 1))) {
				return true;
			}
		}
		return false;
	}

	//the added method only delegates to an overload, and its only mapped statement is a system call replaced with the delegation, i.e., System.arraycopy(args, 0, newArgs, 0, n) ->
	//arraycopy(source, sourcePos, allocator.get(), destPos, length) in arraycopy(source, sourcePos, destPos, length, allocator) added to ArrayUtils,
	//as in UMLOperationBodyMapper.containsOnlySystemCalls, while a replaced call of the project, i.e., parser.parse(X.class) -> parse(List.of(clazz)), is extracted
	static boolean systemCallReplacedWithDelegation(UMLOperationBodyMapper operationBodyMapper) {
		if(operationBodyMapper.getMappings().size() != 1)
			return false;
		AbstractCodeMapping mapping = operationBodyMapper.getMappings().iterator().next();
		AbstractCall delegateCall = operationBodyMapper.getContainer2().isDelegate();
		if(delegateCall != null && mapping.getFragment1().getString().startsWith("System.") && mapping.getFragment2().getMethodInvocations().contains(delegateCall)) {
			for(Replacement replacement : mapping.getReplacements()) {
				if(replacement.getType().equals(ReplacementType.METHOD_INVOCATION_NAME) || replacement.getType().equals(ReplacementType.METHOD_INVOCATION_EXPRESSION) ||
						replacement.getType().equals(ReplacementType.METHOD_INVOCATION_NAME_AND_EXPRESSION)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean argumentExtractedWithDefaultReturnAdded(UMLOperationBodyMapper operationBodyMapper) {
		List<AbstractCodeMapping> totalMappings = new ArrayList<AbstractCodeMapping>(operationBodyMapper.getMappings());
		List<CompositeStatementObject> nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>(operationBodyMapper.getNonMappedInnerNodesT2());
		ListIterator<CompositeStatementObject> iterator = nonMappedInnerNodesT2.listIterator();
		while(iterator.hasNext()) {
			if(iterator.next().getString().equals(LANG2.OPEN_BLOCK)) {
				iterator.remove();
			}
		}
		List<AbstractCodeFragment> nonMappedLeavesT2 = operationBodyMapper.getNonMappedLeavesT2();
		return totalMappings.size() == 1 && totalMappings.get(0).containsReplacement(ReplacementType.ARGUMENT_REPLACED_WITH_RETURN_EXPRESSION) &&
				nonMappedInnerNodesT2.size() == 1 && nonMappedInnerNodesT2.get(0).toString().startsWith("if") &&
				nonMappedLeavesT2.size() == 1 && nonMappedLeavesT2.get(0).toString().startsWith(LANG2.RETURN_SPACE);
	}

	private UMLOperation findDelegateMethod(VariableDeclarationContainer originalOperation, UMLOperation addedOperation, AbstractCall addedOperationInvocation) {
		AbstractCall delegateMethodInvocation = addedOperation.isDelegate();
		if(originalOperation.isDelegate() == null && delegateMethodInvocation != null && !originalOperation.getAllOperationInvocations().contains(addedOperationInvocation)) {
			for(UMLOperation operation : addedOperations) {
				if(delegateMethodInvocation.matchesOperation(operation, addedOperation, classDiff, modelDiff)) {
					return operation;
				}
			}
		}
		return null;
	}
}
