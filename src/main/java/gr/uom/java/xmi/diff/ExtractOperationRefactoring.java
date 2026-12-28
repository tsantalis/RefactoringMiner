package gr.uom.java.xmi.diff;

import static gr.uom.java.xmi.decomposition.ReplacementUtil.isDefaultValue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.tuple.ImmutablePair;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.AnnotationProvider;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.LeafMapping;
import gr.uom.java.xmi.decomposition.ObjectCreation;
import gr.uom.java.xmi.decomposition.OperationInvocation;
import gr.uom.java.xmi.decomposition.StatementObject;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.decomposition.replacement.Replacement;

public class ExtractOperationRefactoring extends ChangeTypeRefactoring {
	private VariableDeclarationContainer extractedOperation;
	private VariableDeclarationContainer sourceOperationBeforeExtraction;
	private VariableDeclarationContainer sourceOperationAfterExtraction;
	private List<AbstractCall> extractedOperationInvocations;
	private Set<Replacement> replacements;
	private Set<AbstractCodeFragment> extractedCodeFragmentsFromSourceOperation;
	private Set<AbstractCodeFragment> extractedCodeFragmentsToExtractedOperation;
	private UMLOperationBodyMapper bodyMapper;
	private Map<String, String> parameterToArgumentMap;
	private List<AbstractCodeMapping> argumentMappings;
	private final List<AbstractCodeMapping> replacedCallArgumentMappings = new ArrayList<AbstractCodeMapping>();
	private final Constants LANG1;
	private final Constants LANG2;

	private boolean extractedToAnotherPart;

	public ExtractOperationRefactoring(UMLOperationBodyMapper bodyMapper, VariableDeclarationContainer sourceOperationAfterExtraction, List<AbstractCall> operationInvocations) {
		this.LANG1 = bodyMapper.LANG1;
		this.LANG2 = bodyMapper.LANG2;
		this.bodyMapper = bodyMapper;
		this.extractedOperation = bodyMapper.getContainer2();
		this.sourceOperationBeforeExtraction = bodyMapper.getContainer1();
		this.sourceOperationAfterExtraction = sourceOperationAfterExtraction;
		this.extractedOperationInvocations = operationInvocations;
		this.replacements = bodyMapper.getReplacements();
		this.extractedCodeFragmentsFromSourceOperation = new LinkedHashSet<AbstractCodeFragment>();
		this.extractedCodeFragmentsToExtractedOperation = new LinkedHashSet<AbstractCodeFragment>();
		this.argumentMappings = new ArrayList<AbstractCodeMapping>();
		Optional<Map<String, String>> optionalMap = bodyMapper.getParameterToArgumentMap2();
		this.parameterToArgumentMap = optionalMap.isPresent() ? optionalMap.get() : Collections.emptyMap();
		for(AbstractCodeMapping mapping : bodyMapper.getMappings()) {
			this.extractedCodeFragmentsFromSourceOperation.add(mapping.getFragment1());
			this.extractedCodeFragmentsToExtractedOperation.add(mapping.getFragment2());
			createArgumentMappings(mapping);
			mapArgumentOfOuterCall(mapping);
			checkForMatchingCallChain(mapping);
		}
	}

	public ExtractOperationRefactoring(UMLOperationBodyMapper bodyMapper, UMLOperation extractedOperation,
			VariableDeclarationContainer sourceOperationBeforeExtraction, VariableDeclarationContainer sourceOperationAfterExtraction, List<AbstractCall> operationInvocations) {
		this.LANG1 = bodyMapper.LANG1;
		this.LANG2 = bodyMapper.LANG2;
		this.bodyMapper = bodyMapper;
		this.extractedOperation = extractedOperation;
		this.sourceOperationBeforeExtraction = sourceOperationBeforeExtraction;
		this.sourceOperationAfterExtraction = sourceOperationAfterExtraction;
		this.extractedOperationInvocations = operationInvocations;
		this.replacements = bodyMapper.getReplacements();
		this.extractedCodeFragmentsFromSourceOperation = new LinkedHashSet<AbstractCodeFragment>();
		this.extractedCodeFragmentsToExtractedOperation = new LinkedHashSet<AbstractCodeFragment>();
		this.argumentMappings = new ArrayList<AbstractCodeMapping>();
		Optional<Map<String, String>> optionalMap = bodyMapper.getParameterToArgumentMap2();
		this.parameterToArgumentMap = optionalMap.isPresent() ? optionalMap.get() : Collections.emptyMap();
		for(AbstractCodeMapping mapping : bodyMapper.getMappings()) {
			this.extractedCodeFragmentsFromSourceOperation.add(mapping.getFragment1());
			this.extractedCodeFragmentsToExtractedOperation.add(mapping.getFragment2());
			createArgumentMappings(mapping);
			mapArgumentOfOuterCall(mapping);
			checkForMatchingCallChain(mapping);
		}
	}

	@Override
	public AnnotationProvider getProviderBefore() {
		return sourceOperationBeforeExtraction;
	}

	@Override
	public AnnotationProvider getProviderAfter() {
		return extractedOperation;
	}

	public Optional<String> getTemplateParameterBefore() {
		return Optional.of(extractedOperation.toQualifiedString());
	}

	public String getTemplateParameterAfter() {
		return sourceOperationBeforeExtraction.toQualifiedString();
	}

	public CompositeStatementObject extractedFromSynchronizedBlock() {
		if(bodyMapper.getParentMapper() != null && extractedOperation.isSynchronized()) {
			for(CompositeStatementObject unmatched : bodyMapper.getParentMapper().getNonMappedInnerNodesT1()) {
				if(unmatched.getLocationInfo().getCodeElementType().equals(CodeElementType.SYNCHRONIZED_STATEMENT)) {
					int subsumed = 0;
					for(AbstractCodeMapping mapping : bodyMapper.getMappings()) {
						if(unmatched.getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo())) {
							subsumed++;
						}
					}
					if(subsumed == bodyMapper.getMappings().size()) {
						return unmatched;
					}
				}
			}
		}
		return null;
	}

	//the expression returned by the extracted method is mapped with the expression each of the given calls replaced, i.e., start == Character.MIN_VALUE in isStartMin()
	//with start == Character.MIN_VALUE for isStartMin() and range.start == Character.MIN_VALUE for range.isStartMin() (commons-lang e66ad3dd)
	public void mapReturnedExpressionAtCallSites(List<AbstractCall> calls) {
		UMLOperationBodyMapper parentMapper = bodyMapper.getParentMapper();
		if(parentMapper == null || !(extractedOperation instanceof UMLOperation operation)) {
			return;
		}
		StatementObject returnStatement = operation.singleReturnStatement();
		if(returnStatement == null) {
			return;
		}
		String statement = returnStatement.getString();
		if(!statement.startsWith(LANG2.RETURN_SPACE) || !statement.endsWith(LANG2.STATEMENT_TERMINATION)) {
			return;
		}
		String returnedExpression = statement.substring(LANG2.RETURN_SPACE.length(), statement.length() - LANG2.STATEMENT_TERMINATION.length());
		List<LeafExpression> expressions2 = returnStatement.findExpression(returnedExpression);
		if(expressions2.size() != 1) {
			return;
		}
		for(AbstractCall call : calls) {
			String expression1 = expressionAtCallSite(returnedExpression, returnStatement, operation, call, LANG2);
			if(expression1 == null) {
				continue;
			}
			for(AbstractCodeMapping parentMapping : parentMapper.getMappings()) {
				if(containsCall(parentMapping.getFragment2(), call) && !callsMethodNamed(parentMapping.getFragment1(), call.getName())) {
					for(LeafExpression leafExpression1 : parentMapping.getFragment1().findExpression(expression1)) {
						if(!containsMapping(leafExpression1, expressions2.get(0)) && !withinMappedStatement(leafExpression1)) {
							bodyMapper.addMapping(new LeafMapping(leafExpression1, expressions2.get(0), sourceOperationBeforeExtraction, extractedOperation));
							extractedCodeFragmentsFromSourceOperation.add(leafExpression1);
							extractedCodeFragmentsToExtractedOperation.add(expressions2.get(0));
						}
					}
				}
			}
		}
	}

	//the returned expression with the arguments of the call in place of the parameters, and the fields qualified with the receiver of the call
	static String expressionAtCallSite(String returnedExpression, StatementObject returnStatement, UMLOperation operation, AbstractCall call, Constants LANG) {
		List<String> parameterNames = operation.getParameterNameList();
		if(parameterNames.size() != call.arguments().size()) {
			return null;
		}
		String receiver = call.getExpression();
		Map<String, String> replacements = new LinkedHashMap<>();
		for(int i=0; i<parameterNames.size(); i++) {
			replacements.put(parameterNames.get(i), call.arguments().get(i));
		}
		if(receiver != null && !receiver.equals(LANG.THIS)) {
			//the parts of a qualified name are not fields, i.e., Character and MIN_VALUE in Character.MIN_VALUE
			Set<String> qualifiedNameParts = new LinkedHashSet<>();
			for(LeafExpression variable : returnStatement.getVariables()) {
				String name = variable.getString();
				if(name.contains(".") && !name.startsWith(LANG.THIS_DOT)) {
					qualifiedNameParts.addAll(List.of(name.split("\\.")));
				}
			}
			for(LeafExpression variable : returnStatement.getVariables()) {
				String name = variable.getString();
				if(name.startsWith(LANG.THIS_DOT)) {
					name = name.substring(LANG.THIS_DOT.length());
				}
				if(!parameterNames.contains(name) && !name.contains(".") && !qualifiedNameParts.contains(name) && operation.getVariableDeclaration(name) == null) {
					replacements.put(name, receiver + "." + name);
				}
			}
		}
		String expression = returnedExpression;
		for(Map.Entry<String, String> entry : replacements.entrySet()) {
			if(!entry.getKey().equals(entry.getValue())) {
				Pattern name = Pattern.compile("(?<![\\w.$])(" + Pattern.quote(LANG.THIS_DOT) + ")?" + Pattern.quote(entry.getKey()) + "(?![\\w$(])");
				expression = name.matcher(expression).replaceAll(Matcher.quoteReplacement(entry.getValue()));
			}
		}
		return expression;
	}

	//the statement already called the method before, so the call replaced no code, i.e., parameters = matchClause.resolveParameters(parameters)
	//with matchClause.resolveParameters(parameters) before, where resolveParameters returning parameters is added to MatchClause (spring-data-neo4j 4a8f404c)
	static boolean callsMethodNamed(AbstractCodeFragment fragment, String name) {
		for(AbstractCall invocation : fragment.getMethodInvocations()) {
			if(invocation.getName().equals(name)) {
				return true;
			}
		}
		return false;
	}

	static boolean containsCall(AbstractCodeFragment fragment, AbstractCall call) {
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

	//the expression is within a statement already mapped with the extracted code, whose leaves are matched through the statement mapping, i.e., session in
	//setStatus(session ? 'connected' : 'error') mapped with return currentSession ? 'connected' : 'error', which is the argument of getErrorStatus(session),
	//and not the expression itself mapped with the return statement, i.e., the condition range.start == Character.MIN_VALUE with return start == Character.MIN_VALUE;
	private boolean withinMappedStatement(LeafExpression expression) {
		for(AbstractCodeMapping mapping : bodyMapper.getMappings()) {
			if(!mapping.getFragment1().getLocationInfo().equals(expression.getLocationInfo()) && mapping.getFragment1().getLocationInfo().subsumes(expression.getLocationInfo())) {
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
		AbstractCall invocation1 = mapping.getFragment1().invocationCoveringEntireFragment();
		if(invocation1 == null) {
			invocation1 = mapping.getFragment1().assignmentInvocationCoveringEntireStatement();
		}
		if(invocation1 instanceof OperationInvocation && ((OperationInvocation)invocation1).numberOfSubExpressions() > 0 && this.bodyMapper.getParentMapper() != null) {
			for(AbstractCodeMapping m : this.bodyMapper.getParentMapper().getMappings()) {
				if(m.getFragment2().getLocationInfo().subsumes(this.bodyMapper.getOperationInvocation().getLocationInfo())) {
					AbstractCall invocation2 = m.getFragment2().invocationCoveringEntireFragment();
					if(invocation2 == null) {
						invocation2 = m.getFragment2().assignmentInvocationCoveringEntireStatement();
					}
					if(invocation2 != null && invocation1.equals(invocation2)) {
						LeafMapping leafMapping = new LeafMapping(invocation1, invocation2, this.sourceOperationBeforeExtraction, this.sourceOperationAfterExtraction);
						leafMappingsToBeAdded.add(leafMapping);
						break;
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
		this.extractedCodeFragmentsFromSourceOperation.clear();
		this.extractedCodeFragmentsToExtractedOperation.clear();
		for(AbstractCodeMapping mapping : bodyMapper.getMappings()) {
			this.extractedCodeFragmentsFromSourceOperation.add(mapping.getFragment1());
			this.extractedCodeFragmentsToExtractedOperation.add(mapping.getFragment2());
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
		if(extractedOperationInvocations.size() == 1) {
			return true;
		}
		return false;
	}

	private void createArgumentMappings(AbstractCodeMapping mapping) {
		boolean argumentMatchFound = false;
		for(AbstractCall call : extractedOperationInvocations) {
			for(String argument : call.arguments()) {
				if(!parameterToArgumentMap.containsKey(argument) && parameterToArgumentMap.containsValue(argument)) {
					Replacement replacementFound = null;
					//the argument itself replaced by an expression other than its parameter does not reach the extracted statement,
					//i.e., opts.enter in if(opts.enter) -> if(result) is not the argument opts.enter of enterNode(obj, key, node, opts.enter, ...) (babel ddb1c718)
					boolean replacedByOtherExpression = false;
					for(Replacement replacement : mapping.getReplacements()) {
						if(replacement.getBefore().equals(argument) && parameterToArgumentMap.containsKey(replacement.getAfter()) &&
								parameterToArgumentMap.get(replacement.getAfter()).equals(argument)) {
							replacementFound = replacement;
							break;
						}
						else if(replacement.getBefore().equals(argument)) {
							replacedByOtherExpression = true;
						}
					}
					if(replacementFound != null) {
						argumentMatchFound = processArgument(mapping, call, argument);
					}
					else if(!isDefaultValue(argument, LANG2) && !replacedByOtherExpression) {
						argumentMatchFound = processArgument(mapping, call, argument);
					}
				}
			}
		}
		if(!argumentMatchFound) {
			for(Replacement replacement : mapping.getReplacements()) {
				if(replacement.getBefore().equals(replacement.getAfter()) || replacement.getBefore().equals(LANG1.THIS_DOT + replacement.getAfter()) || replacement.getAfter().equals(LANG2.THIS_DOT + replacement.getBefore())) {
					List<LeafExpression> expressions1 = mapping.getFragment1().findExpression(replacement.getBefore());
					if(expressions1.size() > 0) {
						List<AbstractCodeFragment> leaves = sourceOperationAfterExtraction.getLeaves();
						for(AbstractCodeFragment leaf : leaves) {
							for(AbstractCall call : extractedOperationInvocations) {
								if(leaf.getLocationInfo().subsumes(call.getLocationInfo()) && isMappedInParent(leaf)) {
									List<LeafExpression> expressions2 = leaf.findExpression(replacement.getAfter());
									if(expressions2.size() == 1) {
										for(LeafExpression expression1 : expressions1) {
											LeafMapping expressionMapping = new LeafMapping(expression1, expressions2.get(0), sourceOperationBeforeExtraction, sourceOperationAfterExtraction);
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

	//the arguments of a call moved to the extracted operation are mapped with the arguments of the call replacing it, i.e., fragment and currentVersion in
	//Block.of(fragment, container, currentVersion) with statement and currentVersion in blockOf(statement, container, currentVersion) (code-tracker 6969d61a),
	//unless they are cast to the same type in the moved call, i.e., (StatementObject)fragment is mapped with (StatementObject)statement
	void mapArgumentsOfReplacedCall(AbstractCodeMapping callSite, AbstractCall replacedCall, AbstractCall invocation, AbstractCall movedCall) {
		for(int i=0; i<replacedCall.arguments().size() && i<invocation.arguments().size(); i++) {
			String castType = castType(replacedCall.arguments().get(i));
			if(castType != null && castType.equals(castType(movedCall.arguments().get(i)))) {
				continue;
			}
			LeafExpression argument1 = argument(callSite.getFragment1(), replacedCall, i);
			LeafExpression argument2 = argument(callSite.getFragment2(), invocation, i);
			if(argument1 != null && argument2 != null) {
				replacedCallArgumentMappings.add(new LeafMapping(argument1, argument2, callSite.getOperation1(), callSite.getOperation2()));
			}
		}
	}

	public List<AbstractCodeMapping> getReplacedCallArgumentMappings() {
		return replacedCallArgumentMappings;
	}

	private static LeafExpression argument(AbstractCodeFragment fragment, AbstractCall call, int index) {
		for(LeafExpression expression : fragment.findExpression(call.arguments().get(index))) {
			if(call.getLocationInfo().subsumes(expression.getLocationInfo())) {
				return expression;
			}
		}
		return null;
	}

	//the type to which the argument of a call is cast, i.e., StatementObject in (StatementObject)fragment
	static String castType(String argument) {
		return argument.startsWith("(") && argument.contains(")") ? argument.substring(1, argument.indexOf(")")) : null;
	}

	//an argument passed to the extracted operation by the operation calling it, which is extracted too, is mapped at the call of the outer operation,
	//i.e., dent.path() with is_hidden_path_only(dent.path()), when fn is_hidden_path_only(path) calls imp(path) (ripgrep 6e527e92)
	private void mapArgumentOfOuterCall(AbstractCodeMapping mapping) {
		UMLOperationBodyMapper outerMapper = bodyMapper.getParentMapper();
		if(outerMapper == null || outerMapper.getOperationInvocation() == null || outerMapper.getParameterToArgumentMap2().isEmpty() ||
				!outerMapper.getContainer2().getAllOperationInvocations().contains(bodyMapper.getOperationInvocation())) {
			return;
		}
		AbstractCall outerCall = outerMapper.getOperationInvocation();
		Map<String, String> outerParameterToArgumentMap = outerMapper.getParameterToArgumentMap2().get();
		for(Replacement replacement : mapping.getReplacements()) {
			String outerParameter = parameterToArgumentMap.get(replacement.getAfter());
			String argument = outerParameter != null ? outerParameterToArgumentMap.get(outerParameter) : null;
			if(argument == null || !argument.equals(replacement.getBefore())) {
				continue;
			}
			for(AbstractCodeFragment leaf : outerMapper.getCallSiteOperation().getLeaves()) {
				if(leaf.getLocationInfo().subsumes(outerCall.getLocationInfo())) {
					List<LeafExpression> expressions2 = leaf.findExpression(argument).stream().filter(e -> outerCall.getLocationInfo().subsumes(e.getLocationInfo())).toList();
					if(!expressions2.isEmpty()) {
						for(LeafExpression expression1 : mapping.getFragment1().findExpression(argument)) {
							argumentMappings.add(new LeafMapping(expression1, expressions2.get(0), sourceOperationBeforeExtraction, outerMapper.getCallSiteOperation()));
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
		List<LeafExpression> expressions1 = mapping.getFragment1().findExpression(argument);
		if(expressions1.isEmpty() && argument.contains(LANG2.LAMBDA_ARROW)) {
			String actualArgument = argument.substring(argument.indexOf(LANG2.LAMBDA_ARROW) + LANG2.LAMBDA_ARROW.length());
			expressions1 = mapping.getFragment1().findExpression(actualArgument);
		}
		if(expressions1.size() > 0) {
			List<AbstractCodeFragment> leaves = sourceOperationAfterExtraction.getLeaves();
			for(AbstractCodeFragment leaf : leaves) {
				if(leaf.getLocationInfo().subsumes(call.getLocationInfo()) && isMappedInParent(leaf)) {
					//the argument of the call, and not the same expression elsewhere in the statement, i.e., count in count = process(values, count)
					List<LeafExpression> expressions2 = leaf.findExpression(argument).stream().filter(e -> call.getLocationInfo().subsumes(e.getLocationInfo())).toList();
					if(expressions2.size() >= 1) {
						int occurrence = 0;
						for(LeafExpression expression1 : expressions1) {
							boolean equalArgument = false;
							if(invocation1 != null && invocation2 != null && invocation1.arguments().size() == invocation2.arguments().size()) {
								int index = indexInArguments(invocation1, expression1, occurrence);
								if(index != -1) {
									String argument2 = invocation2.arguments().get(index);
									if(argument2.equals(expression1.getString()) || argument2.equals(invocation1.arguments().get(index))) {
										equalArgument = true;
									}
								}
							}
							if(creation1 != null && creation2 != null && creation1.arguments().size() == creation2.arguments().size()) {
								int index = indexInArguments(creation1, expression1, occurrence);
								if(index != -1) {
									String argument2 = creation2.arguments().get(index);
									if(argument2.equals(expression1.getString()) || argument2.equals(creation1.arguments().get(index))) {
										equalArgument = true;
									}
								}
							}
							if(!equalArgument) {
								LeafMapping expressionMapping = new LeafMapping(expression1, expressions2.get(0), sourceOperationBeforeExtraction, sourceOperationAfterExtraction);
								argumentMappings.add(expressionMapping);
							}
							occurrence++;
						}
						return true;
					}
				}
			}
		}
		else {
			for(Refactoring r : mapping.getRefactorings()) {
				if(r instanceof InlineVariableRefactoring) {
					InlineVariableRefactoring inline = (InlineVariableRefactoring)r;
					if(inline.getReferences().contains(mapping) && bodyMapper.getParentMapper() != null) {
						for(AbstractCodeMapping parentMapping : bodyMapper.getParentMapper().getMappings()) {
							if(bodyMapper.containsExtractedOperationInvocation(parentMapping)) {
								List<LeafExpression> leafExpressions2 = parentMapping.getFragment2().findExpression(argument);
								AbstractExpression initializer = inline.getVariableDeclaration().getInitializer();
								if(leafExpressions2.size() >= 1 && initializer != null && classInstanceCreationToCreationReference(initializer, argument)) {
									LeafMapping expressionMapping = new LeafMapping(initializer, leafExpressions2.get(0), sourceOperationBeforeExtraction, sourceOperationAfterExtraction);
									argumentMappings.add(expressionMapping);
								}
							}
						}
					}
				}
			}
		}
		return false;
	}

	private boolean classInstanceCreationToCreationReference(AbstractExpression initializer, String replacedExpression) {
		AbstractCall creation = initializer.creationCoveringEntireFragment();
		if(creation instanceof ObjectCreation) {
			UMLType type = ((ObjectCreation)creation).getType();
			if(replacedExpression.startsWith(type + LANG1.METHOD_REFERENCE + "new")) {
				return true;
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

	public UMLOperationBodyMapper getBodyMapper() {
		return bodyMapper;
	}

	public VariableDeclarationContainer getExtractedOperation() {
		return extractedOperation;
	}

	public VariableDeclarationContainer getSourceOperationBeforeExtraction() {
		return sourceOperationBeforeExtraction;
	}

	public VariableDeclarationContainer getSourceOperationAfterExtraction() {
		return sourceOperationAfterExtraction;
	}

	public List<AbstractCall> getExtractedOperationInvocations() {
		return extractedOperationInvocations;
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

	public Set<AbstractCodeFragment> getExtractedCodeFragmentsFromSourceOperation() {
		return extractedCodeFragmentsFromSourceOperation;
	}

	public Set<AbstractCodeFragment> getExtractedCodeFragmentsToExtractedOperation() {
		return extractedCodeFragmentsToExtractedOperation;
	}

	/**
	 * @return the code range of the source method in the <b>parent</b> commit
	 */
	public CodeRange getSourceOperationCodeRangeBeforeExtraction() {
		return sourceOperationBeforeExtraction.codeRange();
	}

	/**
	 * @return the code range of the source method in the <b>child</b> commit
	 */
	public CodeRange getSourceOperationCodeRangeAfterExtraction() {
		return sourceOperationAfterExtraction.codeRange();
	}

	/**
	 * @return the code range of the extracted method in the <b>child</b> commit
	 */
	public CodeRange getExtractedOperationCodeRange() {
		return extractedOperation.codeRange();
	}

	/**
	 * @return the code range of the extracted code fragment from the source method in the <b>parent</b> commit
	 */
	public CodeRange getExtractedCodeRangeFromSourceOperation() {
		return CodeRange.computeRange(extractedCodeFragmentsFromSourceOperation);
	}

	/**
	 * @return the code range of the extracted code fragment to the extracted method in the <b>child</b> commit
	 */
	public CodeRange getExtractedCodeRangeToExtractedOperation() {
		return CodeRange.computeRange(extractedCodeFragmentsToExtractedOperation);
	}

	/**
	 * @return the code range(s) of the invocation(s) to the extracted method inside the source method in the <b>child</b> commit
	 */
	public Set<CodeRange> getExtractedOperationInvocationCodeRanges() {
		Set<CodeRange> codeRanges = new LinkedHashSet<CodeRange>();
		for(AbstractCall invocation : extractedOperationInvocations) {
			codeRanges.add(invocation.codeRange());
		}
		return codeRanges;
	}

	public String getName() {
		return this.getRefactoringType().getDisplayName();
	}

	//the extracted operation is in another part of the C# partial class of the source operation, i.e., another file, which is a move as for Move Method between parts
	public void setExtractedToAnotherPart() {
		this.extractedToAnotherPart = true;
	}

	public RefactoringType getRefactoringType() {
		if(extractedToAnotherPart || !getSourceOperationAfterExtraction().getClassName().equals(getExtractedOperation().getClassName()))
			return RefactoringType.EXTRACT_AND_MOVE_OPERATION;
		return RefactoringType.EXTRACT_OPERATION;
	}

	public Set<ImmutablePair<String, String>> getInvolvedClassesBeforeRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(getSourceOperationBeforeExtraction().getLocationInfo().getFilePath(), getSourceOperationBeforeExtraction().getClassName()));
		return pairs;
	}

	public Set<ImmutablePair<String, String>> getInvolvedClassesAfterRefactoring() {
		Set<ImmutablePair<String, String>> pairs = new LinkedHashSet<ImmutablePair<String, String>>();
		pairs.add(new ImmutablePair<String, String>(getSourceOperationAfterExtraction().getLocationInfo().getFilePath(), getSourceOperationAfterExtraction().getClassName()));
		pairs.add(new ImmutablePair<String, String>(getExtractedOperation().getLocationInfo().getFilePath(), getExtractedOperation().getClassName()));
		return pairs;
	}

	@Override
	public List<CodeRange> leftSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(getSourceOperationCodeRangeBeforeExtraction()
				.setDescription("source method declaration before extraction")
				.setCodeElement(sourceOperationBeforeExtraction.toString()));
		for(AbstractCodeFragment extractedCodeFragment : extractedCodeFragmentsFromSourceOperation) {
			ranges.add(extractedCodeFragment.codeRange().setDescription("extracted code from source method declaration"));
		}
		/*
		CodeRange extractedCodeRangeFromSourceOperation = getExtractedCodeRangeFromSourceOperation();
		ranges.add(extractedCodeRangeFromSourceOperation.setDescription("extracted code from source method declaration"));
		for(StatementObject statement : bodyMapper.getNonMappedLeavesT1()) {
			if(extractedCodeRangeFromSourceOperation.subsumes(statement.codeRange())) {
				ranges.add(statement.codeRange().
						setDescription("deleted statement in source method declaration"));
			}
		}
		for(CompositeStatementObject statement : bodyMapper.getNonMappedInnerNodesT1()) {
			if(extractedCodeRangeFromSourceOperation.subsumes(statement.codeRange()) ||
					extractedCodeRangeFromSourceOperation.subsumes(statement.getLeaves())) {
				ranges.add(statement.codeRange().
						setDescription("deleted statement in source method declaration"));
			}
		}
		*/
		return ranges;
	}

	@Override
	public List<CodeRange> rightSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		ranges.add(getExtractedOperationCodeRange()
				.setDescription("extracted method declaration")
				.setCodeElement(extractedOperation.toString()));
		//ranges.add(getExtractedCodeRangeToExtractedOperation().setDescription("extracted code to extracted method declaration"));
		for(AbstractCodeFragment extractedCodeFragment : extractedCodeFragmentsToExtractedOperation) {
			ranges.add(extractedCodeFragment.codeRange().setDescription("extracted code to extracted method declaration"));
		}
		ranges.add(getSourceOperationCodeRangeAfterExtraction()
				.setDescription("source method declaration after extraction")
				.setCodeElement(sourceOperationAfterExtraction.toString()));
		for(AbstractCall invocation : extractedOperationInvocations) {
			ranges.add(invocation.codeRange()
					.setDescription("extracted method invocation")
					.setCodeElement(invocation.actualString()));
		}
		for(AbstractCodeFragment statement : bodyMapper.getNonMappedLeavesT2()) {
			ranges.add(statement.codeRange().
					setDescription("added statement in extracted method declaration"));
		}
		for(CompositeStatementObject statement : bodyMapper.getNonMappedInnerNodesT2()) {
			ranges.add(statement.codeRange().
					setDescription("added statement in extracted method declaration"));
		}
		return ranges;
	}
}
