package gr.uom.java.xmi.diff;

import static gr.uom.java.xmi.decomposition.ReplacementUtil.isDefaultValue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.apache.commons.lang3.tuple.ImmutablePair;
import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.AnnotationProvider;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.LeafMapping;
import gr.uom.java.xmi.decomposition.OperationInvocation;
import gr.uom.java.xmi.decomposition.StatementObject;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.decomposition.replacement.Replacement;

public class InlineOperationRefactoring extends ChangeTypeRefactoring {
	private UMLOperation inlinedOperation;
	private VariableDeclarationContainer targetOperationAfterInline;
	private VariableDeclarationContainer targetOperationBeforeInline;
	private List<AbstractCall> inlinedOperationInvocations;
	private Set<Replacement> replacements;
	private Set<AbstractCodeFragment> inlinedCodeFragmentsFromInlinedOperation;
	private Set<AbstractCodeFragment> inlinedCodeFragmentsInTargetOperation;
	private UMLOperationBodyMapper bodyMapper;
	private Map<String, String> parameterToArgumentMap;
	private List<AbstractCodeMapping> argumentMappings;
	private final Constants LANG1;
	private final Constants LANG2;
	
	private boolean inlinedFromAnotherPart;

	public InlineOperationRefactoring(UMLOperationBodyMapper bodyMapper, VariableDeclarationContainer targetOperationBeforeInline,
			List<AbstractCall> operationInvocations) {
		this.LANG1 = bodyMapper.LANG1;
		this.LANG2 = bodyMapper.LANG2;
		this.bodyMapper = bodyMapper;
		this.inlinedOperation = bodyMapper.getOperation1();
		this.targetOperationAfterInline = bodyMapper.getContainer2();
		this.targetOperationBeforeInline = targetOperationBeforeInline;
		this.inlinedOperationInvocations = operationInvocations;
		this.replacements = bodyMapper.getReplacements();
		this.inlinedCodeFragmentsFromInlinedOperation = new LinkedHashSet<AbstractCodeFragment>();
		this.inlinedCodeFragmentsInTargetOperation = new LinkedHashSet<AbstractCodeFragment>();
		this.argumentMappings = new ArrayList<AbstractCodeMapping>();
		Optional<Map<String, String>> optionalMap = bodyMapper.getParameterToArgumentMap1();
		this.parameterToArgumentMap = optionalMap.isPresent() ? optionalMap.get() : Collections.emptyMap();
		for(AbstractCodeMapping mapping : bodyMapper.getMappings()) {
			this.inlinedCodeFragmentsFromInlinedOperation.add(mapping.getFragment1());
			this.inlinedCodeFragmentsInTargetOperation.add(mapping.getFragment2());
			createArgumentMappings(mapping);
			mapArgumentOfOuterCall(mapping);
			checkForMatchingCallChain(mapping);
		}
	}

	@Override
	public AnnotationProvider getProviderBefore() {
		return targetOperationAfterInline;
	}

	@Override
	public AnnotationProvider getProviderAfter() {
		return inlinedOperation;
	}

	public Optional<String> getTemplateParameterBefore() {
		return Optional.of(inlinedOperation.toQualifiedString());
	}

	public String getTemplateParameterAfter() {
		if(getRefactoringType().equals(RefactoringType.MOVE_AND_INLINE_OPERATION))
			return inlinedOperation.getClassName();
		return targetOperationAfterInline.toQualifiedString();
	}

	//like ExtractOperationRefactoring.mapReturnedExpressionAtCallSites, the expression returned by the inlined method is mapped with the expression replacing each of the given calls,
	//i.e., start == Character.MIN_VALUE in isStartMin() with start == Character.MIN_VALUE for isStartMin() and range.start == Character.MIN_VALUE for range.isStartMin() (commons-lang 13e38e1f)
	public void mapReturnedExpressionAtCallSites(List<AbstractCall> calls) {
		UMLOperationBodyMapper parentMapper = bodyMapper.getParentMapper();
		if(parentMapper == null || inlinedOperation == null) {
			return;
		}
		StatementObject returnStatement = inlinedOperation.singleReturnStatement();
		if(returnStatement == null) {
			return;
		}
		String statement = returnStatement.getString();
		if(!statement.startsWith(LANG1.RETURN_SPACE) || !statement.endsWith(LANG1.STATEMENT_TERMINATION)) {
			return;
		}
		String returnedExpression = statement.substring(LANG1.RETURN_SPACE.length(), statement.length() - LANG1.STATEMENT_TERMINATION.length());
		List<LeafExpression> expressions1 = returnStatement.findExpression(returnedExpression);
		if(expressions1.size() != 1) {
			return;
		}
		for(AbstractCall call : calls) {
			String expression2 = ExtractOperationRefactoring.expressionAtCallSite(returnedExpression, returnStatement, inlinedOperation, call, LANG1);
			if(expression2 == null) {
				continue;
			}
			for(AbstractCodeMapping parentMapping : parentMapper.getMappings()) {
				if(ExtractOperationRefactoring.containsCall(parentMapping.getFragment1(), call) && !ExtractOperationRefactoring.callsMethodNamed(parentMapping.getFragment2(), call.getName())) {
					for(LeafExpression leafExpression2 : parentMapping.getFragment2().findExpression(expression2)) {
						if(!containsMapping(expressions1.get(0), leafExpression2) && !withinMappedStatement(leafExpression2)) {
							bodyMapper.addMapping(new LeafMapping(expressions1.get(0), leafExpression2, inlinedOperation, targetOperationAfterInline));
							inlinedCodeFragmentsFromInlinedOperation.add(expressions1.get(0));
							inlinedCodeFragmentsInTargetOperation.add(leafExpression2);
						}
					}
				}
			}
		}
	}

	//like ExtractOperationRefactoring.withinMappedStatement, the expression is within a statement already mapped with the inlined code, whose leaves are matched through the statement mapping
	private boolean withinMappedStatement(LeafExpression expression) {
		for(AbstractCodeMapping mapping : bodyMapper.getMappings()) {
			if(!mapping.getFragment2().getLocationInfo().equals(expression.getLocationInfo()) && mapping.getFragment2().getLocationInfo().subsumes(expression.getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private boolean containsMapping(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		for(AbstractCodeMapping mapping : bodyMapper.getMappings()) {
			if(mapping.getFragment1().getLocationInfo().equals(fragment1.getLocationInfo()) && mapping.getFragment2().getLocationInfo().equals(fragment2.getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private void checkForMatchingCallChain(AbstractCodeMapping mapping) {
		Set<AbstractCodeMapping> leafMappingsToBeAdded = new LinkedHashSet<AbstractCodeMapping>();
		AbstractCall invocation2 = mapping.getFragment2().invocationCoveringEntireFragment();
		if(invocation2 == null) {
			invocation2 = mapping.getFragment2().assignmentInvocationCoveringEntireStatement();
		}
		if(invocation2 instanceof OperationInvocation && ((OperationInvocation)invocation2).numberOfSubExpressions() > 0) {
			for(AbstractCodeMapping m : this.bodyMapper.getParentMapper().getMappings()) {
				if(m.getFragment1().getLocationInfo().subsumes(this.bodyMapper.getOperationInvocation().getLocationInfo())) {
					AbstractCall invocation1 = m.getFragment1().invocationCoveringEntireFragment();
					if(invocation1 == null) {
						invocation1 = m.getFragment1().assignmentInvocationCoveringEntireStatement();
					}
					if(invocation1 != null && invocation1.equals(invocation2)) {
						LeafMapping leafMapping = new LeafMapping(invocation1, invocation2, this.targetOperationBeforeInline, this.targetOperationAfterInline);
						leafMappingsToBeAdded.add(leafMapping);
						break;
					}
				}
			}
		}
		else if(invocation2 instanceof OperationInvocation && invocation2.arguments().size() > 0) {
			for(AbstractCodeMapping m : this.bodyMapper.getParentMapper().getMappings()) {
				//the statement with the call must be mapped to the statement with the inlined code, otherwise the call is another call to a method with the same signature, i.e., remote.completeTask(taskId) when inlining local.completeTask(taskId)
				if(m.getFragment1().getLocationInfo().subsumes(this.bodyMapper.getOperationInvocation().getLocationInfo()) &&
						m.getFragment2().getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
					AbstractCall invocation1 = m.getFragment1().invocationCoveringEntireFragment();
					if(invocation1 == null) {
						invocation1 = m.getFragment1().assignmentInvocationCoveringEntireStatement();
					}
					if(invocation1 != null && invocation1.arguments().size() > 0) {
						for(String arg1 : invocation1.arguments()) {
							for(String arg2 : invocation2.arguments()) {
								if(arg1.startsWith(arg2)) {
									List<LeafExpression> expressions1 = m.getFragment1().findExpression(arg2);
									List<LeafExpression> expressions2 = mapping.getFragment2().findExpression(arg2);
									if(expressions1.size() == expressions2.size()) {
										for(int i=0; i<expressions1.size(); i++) {
											LeafMapping leafMapping = new LeafMapping(expressions1.get(i), expressions2.get(i), this.targetOperationBeforeInline, this.targetOperationAfterInline);
											leafMappingsToBeAdded.add(leafMapping);
										}
									}
								}
								else if(arg2.startsWith(arg1)) {
									List<LeafExpression> expressions1 = m.getFragment1().findExpression(arg1);
									List<LeafExpression> expressions2 = mapping.getFragment2().findExpression(arg1);
									if(expressions1.size() == expressions2.size()) {
										for(int i=0; i<expressions1.size(); i++) {
											LeafMapping leafMapping = new LeafMapping(expressions1.get(i), expressions2.get(i), this.targetOperationBeforeInline, this.targetOperationAfterInline);
											leafMappingsToBeAdded.add(leafMapping);
										}
									}
								}
							}
						}
					}
				}
			}
		}
		for(AbstractCodeMapping m : leafMappingsToBeAdded) {
			this.bodyMapper.getParentMapper().addMapping(m);
		}
	}

	public void updateMapperInfo() {
		this.replacements = bodyMapper.getReplacements();
		this.inlinedCodeFragmentsFromInlinedOperation.clear();
		this.inlinedCodeFragmentsInTargetOperation.clear();
		for(AbstractCodeMapping mapping : bodyMapper.getMappings()) {
			this.inlinedCodeFragmentsFromInlinedOperation.add(mapping.getFragment1());
			this.inlinedCodeFragmentsInTargetOperation.add(mapping.getFragment2());
		}
	}

	private boolean isMappedInParent(AbstractCodeFragment leaf) {
		if(bodyMapper.parentMapperContainsMapping(leaf)) {
			return true;
		}
		else if(leaf.getParent() != null && bodyMapper.parentMapperContainsMapping(leaf.getParent())) {
			return true;
		}
		else if(leaf.getParent() != null && leaf.getParent().getParent() == null) {
			return true;
		}
		if(inlinedOperationInvocations.size() == 1) {
			return true;
		}
		return false;
	}

	private void createArgumentMappings(AbstractCodeMapping mapping) {
		boolean argumentMatchFound = false;
		for(AbstractCall call : inlinedOperationInvocations) {
			for(String argument : call.arguments()) {
				if(!parameterToArgumentMap.containsKey(argument) && parameterToArgumentMap.containsValue(argument)) {
					Replacement replacementFound = null;
					for(Replacement replacement : mapping.getReplacements()) {
						if(replacement.getAfter().equals(argument) && parameterToArgumentMap.containsKey(replacement.getBefore()) &&
								parameterToArgumentMap.get(replacement.getBefore()).equals(argument)) {
							replacementFound = replacement;
							break;
						}
					}
					if(replacementFound != null) {
						argumentMatchFound = processArgument(mapping, call, argument);
					}
					else if(!isDefaultValue(argument, LANG1)) {
						argumentMatchFound = processArgument(mapping, call, argument);
					}
				}
			}
		}
		if(!argumentMatchFound) {
			for(Replacement replacement : mapping.getReplacements()) {
				if(replacement.getBefore().equals(replacement.getAfter()) || replacement.getBefore().equals(LANG1.THIS_DOT + replacement.getAfter()) || replacement.getAfter().equals(LANG2.THIS_DOT + replacement.getBefore())) {
					List<LeafExpression> expressions2 = mapping.getFragment2().findExpression(replacement.getAfter());
					if(expressions2.size() > 0) {
						List<AbstractCodeFragment> leaves = targetOperationBeforeInline.getLeaves();
						for(AbstractCodeFragment leaf : leaves) {
							for(AbstractCall call : inlinedOperationInvocations) {
								if(leaf.getLocationInfo().subsumes(call.getLocationInfo()) && isMappedInParent(leaf)) {
									List<LeafExpression> expressions1 = leaf.findExpression(replacement.getBefore());
									if(expressions1.size() == 1) {
										for(LeafExpression expression2 : expressions2) {
											LeafMapping expressionMapping = new LeafMapping(expressions1.get(0), expression2, targetOperationBeforeInline, targetOperationAfterInline);
											argumentMappings.add(expressionMapping);
										}
										break;
									}
								}
							}
						}
					}
				}
			}
		}
	}

	//like ExtractOperationRefactoring.mapArgumentOfOuterCall, an argument passed to the inlined operation by the operation calling it, which is inlined too,
	//is mapped at the call of the outer operation
	private void mapArgumentOfOuterCall(AbstractCodeMapping mapping) {
		UMLOperationBodyMapper outerMapper = bodyMapper.getParentMapper();
		if(outerMapper == null || outerMapper.getOperationInvocation() == null || outerMapper.getParameterToArgumentMap1().isEmpty() ||
				!outerMapper.getContainer1().getAllOperationInvocations().contains(bodyMapper.getOperationInvocation())) {
			return;
		}
		AbstractCall outerCall = outerMapper.getOperationInvocation();
		Map<String, String> outerParameterToArgumentMap = outerMapper.getParameterToArgumentMap1().get();
		for(Replacement replacement : mapping.getReplacements()) {
			String outerParameter = parameterToArgumentMap.get(replacement.getBefore());
			String argument = outerParameter != null ? outerParameterToArgumentMap.get(outerParameter) : null;
			if(argument == null || !argument.equals(replacement.getAfter())) {
				continue;
			}
			for(AbstractCodeFragment leaf : outerMapper.getCallSiteOperation().getLeaves()) {
				if(leaf.getLocationInfo().subsumes(outerCall.getLocationInfo())) {
					List<LeafExpression> expressions1 = leaf.findExpression(argument).stream().filter(e -> outerCall.getLocationInfo().subsumes(e.getLocationInfo())).toList();
					if(!expressions1.isEmpty()) {
						for(LeafExpression expression2 : mapping.getFragment2().findExpression(argument)) {
							argumentMappings.add(new LeafMapping(expressions1.get(0), expression2, outerMapper.getCallSiteOperation(), targetOperationAfterInline));
						}
						break;
					}
				}
			}
		}
	}

	private boolean processArgument(AbstractCodeMapping mapping, AbstractCall call, String argument) {
		for(AbstractCodeMapping m : bodyMapper.getMappings()) {
			VariableDeclaration variableDeclaration1 = m.getFragment1().getVariableDeclaration(argument);
			VariableDeclaration variableDeclaration2 = m.getFragment2().getVariableDeclaration(argument);
			if(variableDeclaration1 != null && variableDeclaration2 != null) {
				if(m.getFragment1().equals(mapping.getFragment1()) && m.getFragment2().equals(mapping.getFragment2())) {
					return false;
				}
				if(variableDeclaration1.getStatementsInScopeUsingVariable().contains(mapping.getFragment1()) &&
						variableDeclaration2.getStatementsInScopeUsingVariable().contains(mapping.getFragment2())) {
					return false;
				}
			}
		}
		AbstractCall invocation1 = mapping.getFragment1().invocationCoveringEntireFragment();
		if(invocation1 == null) {
			invocation1 = mapping.getFragment1().assignmentInvocationCoveringEntireStatement();
		}
		AbstractCall invocation2 = mapping.getFragment2().invocationCoveringEntireFragment();
		if(invocation2 == null) {
			invocation2 = mapping.getFragment2().assignmentInvocationCoveringEntireStatement();
		}
		AbstractCall creation1 = mapping.getFragment1().creationCoveringEntireFragment();
		if(creation1 == null) {
			creation1 = mapping.getFragment1().assignmentCreationCoveringEntireStatement();
		}
		AbstractCall creation2 = mapping.getFragment2().creationCoveringEntireFragment();
		if(creation2 == null) {
			creation2 = mapping.getFragment2().assignmentCreationCoveringEntireStatement();
		}
		List<LeafExpression> expressions2 = mapping.getFragment2().findExpression(argument);
		if(expressions2.isEmpty() && argument.contains(LANG2.LAMBDA_ARROW)) {
			String actualArgument = argument.substring(argument.indexOf(LANG2.LAMBDA_ARROW) + LANG2.LAMBDA_ARROW.length());
			expressions2 = mapping.getFragment2().findExpression(actualArgument);
		}
		if(expressions2.size() > 0) {
			List<AbstractCodeFragment> leaves = targetOperationBeforeInline.getLeaves();
			for(AbstractCodeFragment leaf : leaves) {
				if(leaf.getLocationInfo().subsumes(call.getLocationInfo()) && isMappedInParent(leaf)) {
					//the argument of the call, and not the same expression elsewhere in the statement, i.e., count in count = process(values, count)
					List<LeafExpression> expressions1 = leaf.findExpression(argument).stream().filter(e -> call.getLocationInfo().subsumes(e.getLocationInfo())).toList();
					if(expressions1.size() >= 1) {
						int occurrence = 0;
						for(LeafExpression expression2 : expressions2) {
							boolean equalArgument = false;
							if(invocation1 != null && invocation2 != null && invocation1.arguments().size() == invocation2.arguments().size()) {
								int index = indexInArguments(invocation2, expression2, occurrence);
								if(index != -1) {
									String argument1 = invocation1.arguments().get(index);
									if(argument1.equals(expression2.getString()) || argument1.equals(invocation2.arguments().get(index))) {
										equalArgument = true;
									}
								}
							}
							if(creation1 != null && creation2 != null && creation1.arguments().size() == creation2.arguments().size()) {
								int index = indexInArguments(creation2, expression2, occurrence);
								if(index != -1) {
									String argument1 = creation1.arguments().get(index);
									if(argument1.equals(expression2.getString()) || argument1.equals(creation2.arguments().get(index))) {
										equalArgument = true;
									}
								}
							}
							if(!equalArgument) {
								LeafMapping expressionMapping = new LeafMapping(expressions1.get(0), expression2, targetOperationBeforeInline, targetOperationAfterInline);
								argumentMappings.add(expressionMapping);
							}
							occurrence++;
						}
						return true;
					}
				}
			}
		}
		return false;
	}

	private int indexInArguments(AbstractCall call, LeafExpression expression, int occurrence) {
		int index = 0;
		int matches = 0;
		for(String argument : call.arguments()) {
			if(argument.equals(expression.getString()) || argument.contains(expression.getString())) {
				if(matches == occurrence) {
					return index;
				}
				matches++;
			}
			index++;
		}
		return -1;
	}

	public String getName() {
		return this.getRefactoringType().getDisplayName();
	}

	//a nested operation inlined to the operation declaring it is not moved, although its class name is the name of the declaring operation,
	//i.e., function mockGlobal() nested in the arrow function createSchemaFetch
	public boolean isInlinedToDeclaringOperation() {
		return getTargetOperationBeforeInline() instanceof UMLOperation operation && operation.getNestedOperations().contains(getInlinedOperation());
	}

	//the inlined operation was in another part of the C# partial class of the target operation, i.e., another file, which is a move as for Move Method between parts
	public void setInlinedFromAnotherPart() {
		this.inlinedFromAnotherPart = true;
	}

	public RefactoringType getRefactoringType() {
		if (isInlinedToDeclaringOperation())
			return RefactoringType.INLINE_OPERATION;
		if (inlinedFromAnotherPart || !getTargetOperationBeforeInline().getClassName().equals(getInlinedOperation().getClassName()))
			return RefactoringType.MOVE_AND_INLINE_OPERATION;
		if (bodyMapper.getClassDiff() != null) {
			//the top-level code of a module has the name of the module without the __module__ suffix of its class, i.e., plugin.spec of plugin.spec.__module__ (compass 00209272)
			String nextClassName = bodyMapper.getClassDiff().getNextClassName();
			String targetClassName = getTargetOperationAfterInline().getClassName();
			if(!nextClassName.equals(targetClassName) && !nextClassName.equals(targetClassName + ".__module__"))
				return RefactoringType.MOVE_AND_INLINE_OPERATION;
		}
		return RefactoringType.INLINE_OPERATION;
	}

	public UMLOperationBodyMapper getBodyMapper() {
		return bodyMapper;
	}

	public UMLOperation getInlinedOperation() {
		return inlinedOperation;
	}

	public VariableDeclarationContainer getTargetOperationAfterInline() {
		return targetOperationAfterInline;
	}

	public VariableDeclarationContainer getTargetOperationBeforeInline() {
		return targetOperationBeforeInline;
	}

	public List<AbstractCall> getInlinedOperationInvocations() {
		return inlinedOperationInvocations;
	}

	public Set<Replacement> getReplacements() {
		return replacements;
	}

	public List<AbstractCodeMapping> getArgumentMappings() {
		return argumentMappings;
	}

	public Map<String, String> getParameterToArgumentMap() {
		return parameterToArgumentMap;
	}

	public Set<AbstractCodeFragment> getInlinedCodeFragments() {
		return inlinedCodeFragmentsInTargetOperation;
	}

	/**
	 * @return the code range of the target method in the <b>parent</b> commit
	 */
	public CodeRange getTargetOperationCodeRangeBeforeInline() {
		return targetOperationBeforeInline.codeRange();
	}

	/**
	 * @return the code range of the target method in the <b>child</b> commit
	 */
	public CodeRange getTargetOperationCodeRangeAfterInline() {
		return targetOperationAfterInline.codeRange();
	}

	/**
	 * @return the code range of the inlined method in the <b>parent</b> commit
	 */
	public CodeRange getInlinedOperationCodeRange() {
		return inlinedOperation.codeRange();
	}

	/**
	 * @return the code range of the inlined code fragment from the inlined method in the <b>parent</b> commit
	 */
	public CodeRange getInlinedCodeRangeFromInlinedOperation() {
		return CodeRange.computeRange(inlinedCodeFragmentsFromInlinedOperation);
	}

	/**
	 * @return the code range of the inlined code fragment in the target method in the <b>child</b> commit
	 */
	public CodeRange getInlinedCodeRangeInTargetOperation() {
		return CodeRange.computeRange(inlinedCodeFragmentsInTargetOperation);
	}

	/**
	 * @return the code range(s) of the invocation(s) to the inlined method inside the target method in the <b>parent</b> commit
	 */
	public Set<CodeRange> getInlinedOperationInvocationCodeRanges() {
		Set<CodeRange> codeRanges = new LinkedHashSet<CodeRange>();
		for(AbstractCall invocation : inlinedOperationInvocations) {
			codeRanges.add(invocation.codeRange());
		}
		return codeRanges;
	}

	public Set<ImmutablePair<String, String>> getInvolvedClassesBeforeRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(getInlinedOperation().getLocationInfo().getFilePath(), getInlinedOperation().getClassName()));
		pairs.add(new ImmutablePair<String, String>(getTargetOperationBeforeInline().getLocationInfo().getFilePath(), getTargetOperationBeforeInline().getClassName()));
		return pairs;
	}

	public Set<ImmutablePair<String, String>> getInvolvedClassesAfterRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(getTargetOperationAfterInline().getLocationInfo().getFilePath(), getTargetOperationAfterInline().getClassName()));
		return pairs;
	}

	@Override
	public List<CodeRange> leftSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(getInlinedOperationCodeRange()
				.setDescription("inlined method declaration")
				.setCodeElement(inlinedOperation.toString()));
		//ranges.add(getInlinedCodeRangeFromInlinedOperation().setDescription("inlined code from inlined method declaration"));
		for(AbstractCodeFragment inlinedCodeFragment : inlinedCodeFragmentsFromInlinedOperation) {
			ranges.add(inlinedCodeFragment.codeRange().setDescription("inlined code from inlined method declaration"));
		}
		ranges.add(getTargetOperationCodeRangeBeforeInline()
				.setDescription("target method declaration before inline")
				.setCodeElement(targetOperationBeforeInline.toString()));
		for(AbstractCall invocation : inlinedOperationInvocations) {
			ranges.add(invocation.codeRange()
					.setDescription("inlined method invocation")
					.setCodeElement(invocation.actualString()));
		}
		for(AbstractCodeFragment statement : bodyMapper.getNonMappedLeavesT1()) {
			ranges.add(statement.codeRange().
					setDescription("deleted statement in inlined method declaration"));
		}
		for(CompositeStatementObject statement : bodyMapper.getNonMappedInnerNodesT1()) {
			ranges.add(statement.codeRange().
					setDescription("deleted statement in inlined method declaration"));
		}
		return ranges;
	}

	@Override
	public List<CodeRange> rightSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(getTargetOperationCodeRangeAfterInline()
				.setDescription("target method declaration after inline")
				.setCodeElement(targetOperationAfterInline.toString()));
		for(AbstractCodeFragment inlinedCodeFragment : inlinedCodeFragmentsInTargetOperation) {
			ranges.add(inlinedCodeFragment.codeRange().setDescription("inlined code in target method declaration"));
		}
		/*
		CodeRange inlinedCodeRangeInTargetOperation = getInlinedCodeRangeInTargetOperation();
		ranges.add(inlinedCodeRangeInTargetOperation.setDescription("inlined code in target method declaration"));
		for(StatementObject statement : bodyMapper.getNonMappedLeavesT2()) {
			if(inlinedCodeRangeInTargetOperation.subsumes(statement.codeRange())) {
				ranges.add(statement.codeRange().
						setDescription("added statement in target method declaration"));
			}
		}
		for(CompositeStatementObject statement : bodyMapper.getNonMappedInnerNodesT2()) {
			if(inlinedCodeRangeInTargetOperation.subsumes(statement.codeRange()) ||
					inlinedCodeRangeInTargetOperation.subsumes(statement.getLeaves())) {
				ranges.add(statement.codeRange().
						setDescription("added statement in target method declaration"));
			}
		}
		*/
		return ranges;
	}
}
