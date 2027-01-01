package gr.uom.java.xmi.decomposition;

import static gr.uom.java.xmi.decomposition.ReplacementUtil.isDefaultValue;
import static gr.uom.java.xmi.decomposition.StringBasedHeuristics.containsAnonymousClass;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringMinerTimedOutException;
import org.refactoringminer.api.RefactoringType;
import org.refactoringminer.util.PathFileUtils;
import org.refactoringminer.util.PrefixSuffixUtils;

import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.LocationInfoProvider;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.LeafType;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.replacement.ClassInstanceCreationWithMethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.CompositeReplacement;
import gr.uom.java.xmi.decomposition.replacement.IntersectionReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationWithClassInstanceCreationReplacement;
import gr.uom.java.xmi.decomposition.replacement.ObjectCreationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation.Direction;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation;
import gr.uom.java.xmi.diff.ExtractVariableRefactoring;
import gr.uom.java.xmi.diff.InlineVariableRefactoring;
import gr.uom.java.xmi.diff.LeafMappingProvider;
import gr.uom.java.xmi.diff.RenameOperationRefactoring;
import gr.uom.java.xmi.diff.ReplaceConditionalWithTernaryRefactoring;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLAnonymousClassDiff;

public abstract class AbstractCodeMapping implements LeafMappingProvider {

	private AbstractCodeFragment fragment1;
	private AbstractCodeFragment fragment2;
	private VariableDeclarationContainer operation1;
	private VariableDeclarationContainer operation2;
	private Set<Replacement> replacements;
	private List<LeafMapping> subExpressionMappings;
	private boolean identicalWithExtractedVariable;
	private boolean identicalWithInlinedVariable;
	private boolean isSplitVariableDeclaration;
	private boolean isMergedVariableDeclaration;
	private boolean isSwappedVariableDeclaration;
	private Set<Refactoring> refactorings = new LinkedHashSet<Refactoring>();
	private int matchingArgumentsWithOperationInvocation;
	private boolean matchedWithNullReplacements;
	private Set<UMLAnonymousClassDiff> anonymousClassDiffs = new LinkedHashSet<UMLAnonymousClassDiff>();
	private List<UMLOperationBodyMapper> lambdaMappers = new ArrayList<UMLOperationBodyMapper>();
	private Argumentization argumentization;
	protected final Constants LANG1;
	protected final Constants LANG2;
	
	public AbstractCodeMapping(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2,
			VariableDeclarationContainer operation1, VariableDeclarationContainer operation2) {
		this.fragment1 = fragment1;
		this.fragment2 = fragment2;
		this.operation1 = operation1;
		this.operation2 = operation2;
		this.replacements = new LinkedHashSet<Replacement>();
		this.subExpressionMappings = new ArrayList<LeafMapping>();
		this.LANG1 = PathFileUtils.getLang(fragment1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(fragment2.getLocationInfo().getFilePath());
	}

	public abstract double editDistance();

	public Argumentization getArgumentization() {
		return argumentization;
	}

	public void setArgumentization(Argumentization argumentization) {
		this.argumentization = argumentization;
	}

	public String getArgumentizedString(AbstractCodeFragment fragment) {
		return argumentization != null ? argumentization.get(fragment) : fragment.getString();
	}

	public String getArgumentizedString1() {
		return getArgumentizedString(fragment1);
	}

	public String getArgumentizedString2() {
		return getArgumentizedString(fragment2);
	}

	public boolean equalContainer() {
		return operation1.equals(operation2);
	}

	public AbstractCodeFragment getFragment1() {
		return fragment1;
	}

	public AbstractCodeFragment getFragment2() {
		return fragment2;
	}

	public VariableDeclarationContainer getOperation1() {
		return operation1;
	}

	public VariableDeclarationContainer getOperation2() {
		return operation2;
	}

	public void setIdenticalWithExtractedVariable(boolean identicalWithExtractedVariable) {
		this.identicalWithExtractedVariable = identicalWithExtractedVariable;
	}

	public void setIdenticalWithInlinedVariable(boolean identicalWithInlinedVariable) {
		this.identicalWithInlinedVariable = identicalWithInlinedVariable;
	}

	public boolean isIdenticalWithExtractedVariable() {
		return identicalWithExtractedVariable;
	}

	public boolean isIdenticalWithInlinedVariable() {
		return identicalWithInlinedVariable;
	}

	public boolean isSplitVariableDeclaration() {
		return isSplitVariableDeclaration;
	}

	public void setSplitVariableDeclaration(boolean isSplitVariableDeclaration) {
		this.isSplitVariableDeclaration = isSplitVariableDeclaration;
	}

	public boolean isMergedVariableDeclaration() {
		return isMergedVariableDeclaration;
	}

	public void setMergedVariableDeclaration(boolean isMergedVariableDeclaration) {
		this.isMergedVariableDeclaration = isMergedVariableDeclaration;
	}

	public boolean isSwappedVariableDeclaration() {
		return isSwappedVariableDeclaration;
	}

	public void setSwappedVariableDeclaration(boolean isSwappedVariableDeclaration) {
		this.isSwappedVariableDeclaration = isSwappedVariableDeclaration;
	}

	public void addRefactoring(Refactoring r) {
		refactorings.add(r);
	}

	public Set<Refactoring> getRefactorings() {
		return refactorings;
	}

	public Set<UMLAnonymousClassDiff> getAnonymousClassDiffs() {
		return anonymousClassDiffs;
	}

	public void addLambdaMappers(List<UMLOperationBodyMapper> mappers) {
		lambdaMappers.addAll(mappers);
	}

	public List<UMLOperationBodyMapper> getLambdaMappers() {
		return lambdaMappers;
	}

	public boolean containsMappingInLambdaMappersForFragment2(AbstractCodeFragment fragment2) {
		for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
			if(lambdaMapper.alreadyMatched2(fragment2))
				return true;
		}
		return false;
	}

	public boolean containsMappingInLambdaMappersForFragment1(AbstractCodeFragment fragment1) {
		for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
			if(lambdaMapper.alreadyMatched1(fragment1))
				return true;
		}
		return false;
	}

	public boolean containsRefactoringOfType(RefactoringType type) {
		for(Refactoring r : refactorings) {
			if(r.getRefactoringType().equals(type)) {
				return true;
			}
		}
		return false;
	}

	public int getMatchingArgumentsWithOperationInvocation() {
		return matchingArgumentsWithOperationInvocation;
	}

	public void setMatchingArgumentsWithOperationInvocation(int matchingArgumentsWithOperationInvocation) {
		this.matchingArgumentsWithOperationInvocation = matchingArgumentsWithOperationInvocation;
	}

	public boolean isExact() {
		return isExact(getArgumentizedString1(), getArgumentizedString2());
	}

	public boolean isExact(String argumentizedString1, String argumentizedString2) {
		return  !fragment1.isKeyword() && (argumentizedStringExact(argumentizedString1, argumentizedString2) || argumentizedStringExactAfterTypeReplacement(argumentizedString1, argumentizedString2) ||
				fragment1.getString().equals(fragment2.getString()) || isExactAfterAbstraction() || containsIdenticalOrCompositeReplacement() || callChainMatch(argumentizedString1, argumentizedString2));
	}

	private boolean argumentizedStringExact(String s1, String s2) {
		return s1.equals(s2) ||
				s1.equals(LANG2.THIS_DOT + s2) ||
				s2.equals(LANG1.THIS_DOT + s1) ||
				s1.equals("val " + s2) ||
				s2.equals("val " + s1);
	}

	private boolean callChainMatch(String s1, String s2) {
		String longestCommonPrefix = PrefixSuffixUtils.longestCommonPrefix(s1, s2);
		String longestCommonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
		if(longestCommonSuffix.startsWith(").")) {
			longestCommonSuffix = longestCommonSuffix.substring(2);
		}
		if(longestCommonPrefix.endsWith(".") && !longestCommonPrefix.contains(LANG1.ASSIGNMENT) && !longestCommonPrefix.contains(LANG2.ASSIGNMENT) && !longestCommonPrefix.startsWith("if(") &&
				!longestCommonSuffix.startsWith(longestCommonPrefix) &&
				(s1.equals(longestCommonPrefix + longestCommonSuffix) || s2.equals(longestCommonPrefix + longestCommonSuffix))) {
			return true;
		}
		if(s1.equals(longestCommonPrefix + LANG1.STATEMENT_TERMINATION)) {
			if(s2.length() > longestCommonPrefix.length() && s2.charAt(longestCommonPrefix.length()) == '.')
				return true;
		}
		if(s2.equals(longestCommonPrefix + LANG2.STATEMENT_TERMINATION)) {
			if(s1.length() > longestCommonPrefix.length() && s1.charAt(longestCommonPrefix.length()) == '.')
				return true;
		}
		return false;
	}

	private boolean argumentizedStringExactAfterTypeReplacement(String s1, String s2) {
		int numberLiteralExactMatches = 0;
		for(Replacement r : replacements) {
			if(r.getType().equals(ReplacementType.TYPE)) {
				if(s1.startsWith(r.getBefore()) && s2.startsWith(r.getAfter())) {
					String temp = s2.replace(r.getAfter(), r.getBefore());
					if(s1.equals(temp) || (s1 + LANG2.STATEMENT_TERMINATION).equals(temp)) {
						return true;
					}
				}
				else if(s1.contains(r.getBefore() + ".class") && s2.contains(r.getAfter() + ".class") &&
						!s1.contains("<" + r.getBefore() + ">") && !s2.contains("<" + r.getAfter() + ">")) {
					String temp = s2.replace(r.getAfter(), r.getBefore());
					if(s1.equals(temp) || (s1 + LANG2.STATEMENT_TERMINATION).equals(temp)) {
						return true;
					}
				}
			}
			else if(r.getType().equals(ReplacementType.NUMBER_LITERAL)) {
				if(r.getBefore().startsWith(r.getAfter()) || r.getAfter().startsWith(r.getBefore())) {
					numberLiteralExactMatches++;
				}
			}
		}
		if(numberLiteralExactMatches > 0) {
			return numberLiteralExactMatches == replacements.size();
		}
		return false;
	}

	private boolean isExactAfterAbstraction() {
		AbstractCall invocation1 = fragment1.invocationCoveringEntireFragment();
		AbstractCall invocation2 = fragment2.invocationCoveringEntireFragment();
		if(invocation1 != null && invocation2 != null) {
			return invocation1.actualString().equals(invocation2.actualString());
		}
		AbstractCall creation1 = fragment1.creationCoveringEntireFragment();
		AbstractCall creation2 = fragment2.creationCoveringEntireFragment();
		if(creation1 != null && creation2 != null) {
			return creation1.actualString().equals(creation2.actualString());
		}
		return false;
	}

	public void addSubExpressionMapping(LeafMapping newLeafMapping) {
		boolean alreadyPresent = false; 
		for(LeafMapping oldLeafMapping : subExpressionMappings) { 
			if(oldLeafMapping.getFragment1().getLocationInfo().equals(newLeafMapping.getFragment1().getLocationInfo()) && 
					oldLeafMapping.getFragment2().getLocationInfo().equals(newLeafMapping.getFragment2().getLocationInfo())) { 
				alreadyPresent = true; 
				break; 
			} 
		} 
		if(!alreadyPresent) { 
			subExpressionMappings.add(newLeafMapping); 
		}
	}

	public void addSubExpressionMappings(List<LeafMapping> leafMappings) {
		for(LeafMapping leafMapping : leafMappings) {
			addSubExpressionMapping(leafMapping);
		}
	}

	public List<LeafMapping> getSubExpressionMappings() {
		return subExpressionMappings;
	}

	private boolean containsIdenticalOrCompositeReplacement() {
		for(Replacement r : replacements) {
			if(r.getType().equals(ReplacementType.ARRAY_INITIALIZER_REPLACED_WITH_METHOD_INVOCATION_ARGUMENTS) &&
					r.getBefore().equals(r.getAfter())) {
				return true;
			}
			else if(r.getType().equals(ReplacementType.COMPOSITE)) {
				return true;
			}
		}
		return false;
	}

	public CompositeReplacement containsCompositeReplacement() {
		for(Replacement r : replacements) {
			if(r.getType().equals(ReplacementType.COMPOSITE)) {
				return (CompositeReplacement)r;
			}
		}
		return null;
	}

	public void addReplacement(Replacement replacement) {
		//eliminate cyclic replacements
		Replacement toRemove = null;
		for(Replacement r : replacements) {
			if(r.getBefore().equals(replacement.getAfter()) && r.getAfter().equals(replacement.getBefore()) && 
					!r.getType().equals(ReplacementType.COMPOSITE) && !replacement.getType().equals(ReplacementType.COMPOSITE)) {
				toRemove = r;
				break;
			}
		}
		if(toRemove != null) {
			this.replacements.remove(toRemove);
		}
		else {
			this.replacements.add(replacement);
		}
	}

	public void addReplacements(Set<Replacement> replacements) {
		if(replacements != null) {
			for(Replacement r : replacements) {
				addReplacement(r);
			}
		}
		else {
			matchedWithNullReplacements = true;
		}
	}

	public boolean isMatchedWithNullReplacements() {
		return matchedWithNullReplacements;
	}

	public Set<Replacement> getReplacements() {
		return replacements;
	}

	private List<Replacement> getNonOverlappingReplacements() {
		List<Replacement> rs = new ArrayList<>(replacements);
		List<Replacement> overlapping = new ArrayList<>();
		for(int i=0; i<rs.size(); i++) {
			Replacement newReplacement = rs.get(i);
			for(int j=i+1; j<rs.size(); j++) {
				Replacement oldReplacement = rs.get(j);
				if(oldReplacement.getBefore().equals(newReplacement.getBefore()) &&
						!oldReplacement.getAfter().equals(newReplacement.getAfter())) {
					if(newReplacement.getAfter().contains(oldReplacement.getAfter())) {
						overlapping.add(oldReplacement);
					}
				}
				if(oldReplacement.getAfter().equals(newReplacement.getAfter()) &&
						!oldReplacement.getBefore().equals(newReplacement.getBefore())) {
					if(newReplacement.getBefore().contains(oldReplacement.getBefore())) {
						overlapping.add(oldReplacement);
					}
				}
				if(oldReplacement instanceof MethodInvocationReplacement mReplacement) {
					AbstractCall callBefore = mReplacement.getInvokedOperationBefore();
					AbstractCall callAfter = mReplacement.getInvokedOperationAfter();
					if(callBefore.arguments().size() == 1 && callAfter.arguments().size() == 1 &&
							callAfter.arguments().contains(newReplacement.getAfter()) && callBefore.arguments().contains(newReplacement.getBefore())) {
						overlapping.add(newReplacement);
					}
				}
			}
		}
		rs.removeAll(overlapping);
		return rs;
	}

	public boolean containsReplacement(ReplacementType type) {
		for(Replacement replacement : replacements) {
			if(replacement.getType().equals(type)) {
				return true;
			}
		}
		return false;
	}

	public boolean containsOnlyReplacement(ReplacementType type) {
		for(Replacement replacement : replacements) {
			if(!replacement.getType().equals(type)) {
				return false;
			}
		}
		return replacements.size() > 0;
	}

	public Set<ReplacementType> getReplacementTypes() {
		Set<ReplacementType> types = new LinkedHashSet<ReplacementType>();
		for(Replacement replacement : replacements) {
			types.add(replacement.getType());
		}
		return types;
	}

	public String toString() {
		return fragment1.toString() + fragment2.toString();
	}

	public boolean isReturnWithObjectLiteralCoveringEntireBody() {
		if(fragment1.getString().startsWith("return {") && fragment2.getString().startsWith("return {") &&
				operation1.getBody() != null && operation2.getBody() != null &&
				operation1.getBody().getCompositeStatement().getStatements().size() > 0 &&
				operation2.getBody().getCompositeStatement().getStatements().size() > 0) {
			AbstractStatement statement1 = operation1.getBody().getCompositeStatement().getStatements().get(0);
			AbstractStatement statement2 = operation2.getBody().getCompositeStatement().getStatements().get(0);
			if(fragment1.equals(statement1) && fragment2.equals(statement2)) {
				return true;
			}
		}
		return false;
	}

	public boolean isFieldAssignmentWithParameter() {
		boolean fieldAssignmentWithParameter1 = false;
		for(String parameterName : operation1.getParameterNameList()) {
			if(fragment1.getString().equals(LANG1.THIS_DOT + parameterName + LANG1.ASSIGNMENT + parameterName + LANG1.STATEMENT_TERMINATION)) {
				fieldAssignmentWithParameter1 = true;
				break;
			}
		}
		boolean fieldAssignmentWithParameter2 = false;
		for(String parameterName : operation2.getParameterNameList()) {
			if(fragment2.getString().equals(LANG2.THIS_DOT + parameterName + LANG2.ASSIGNMENT + parameterName + LANG2.STATEMENT_TERMINATION)) {
				fieldAssignmentWithParameter2 = true;
				break;
			}
		}
		return fieldAssignmentWithParameter1 && fieldAssignmentWithParameter2;
	}

	public boolean isFieldAssignmentWithParameterHavingSameType() {
		boolean fieldAssignmentWithParameter1 = false;
		UMLType type1 = null;
		for(UMLParameter parameter : operation1.getParametersWithoutReturnType()) {
			String parameterName = parameter.getName();
			if(fragment1.getString().equals(LANG1.THIS_DOT + parameterName + LANG1.ASSIGNMENT + parameterName + LANG1.STATEMENT_TERMINATION)) {
				fieldAssignmentWithParameter1 = true;
				type1 = parameter.getType();
				break;
			}
		}
		boolean fieldAssignmentWithParameter2 = false;
		UMLType type2 = null;
		for(UMLParameter parameter : operation2.getParametersWithoutReturnType()) {
			String parameterName = parameter.getName();
			if(fragment2.getString().equals(LANG2.THIS_DOT + parameterName + LANG2.ASSIGNMENT + parameterName + LANG2.STATEMENT_TERMINATION)) {
				fieldAssignmentWithParameter2 = true;
				type2 = parameter.getType();
				break;
			}
		}
		return fieldAssignmentWithParameter1 && fieldAssignmentWithParameter2 && type1.equals(type2);
	}

	public void temporaryVariableAssignment(Set<Refactoring> refactorings, List<? extends AbstractCodeFragment> nonMappedLeavesT2, boolean insideExtractedOrInlinedMethod) {
		if(this instanceof LeafMapping && getFragment1() instanceof AbstractExpression
				&& getFragment2() instanceof StatementObject) {
			StatementObject statement = (StatementObject) getFragment2();
			List<VariableDeclaration> variableDeclarations = statement.getVariableDeclarations();
			boolean validReplacements = true;
			for(Replacement replacement : getReplacements()) {
				if(replacement instanceof MethodInvocationReplacement || replacement instanceof ObjectCreationReplacement) {
					validReplacements = false;
					break;
				}
				//the expression is passed unchanged as an argument of the initializer, so it is not replaced by the variable,
				//i.e., for outcome in outcomes -> alphabets = _construct_alphabets(outcomes)
				if(replacement.getType().equals(ReplacementType.ARGUMENT_REPLACED_WITH_EXPRESSION) && replacement.getBefore().equals(replacement.getAfter()) &&
						replacement.getBefore().equals(getFragment1().getString())) {
					validReplacements = false;
					break;
				}
			}
			if(getFragment1().getVariableDeclarations().size() == 0 && variableDeclarations.size() == 1 && variableDeclarations.get(0).getInitializer() != null && validReplacements) {
				VariableDeclaration variableDeclaration = variableDeclarations.get(0);
				ExtractVariableRefactoring ref = new ExtractVariableRefactoring(variableDeclaration, operation1, operation2, insideExtractedOrInlinedMethod);
				LeafMapping leafMapping = new LeafMapping(getFragment1(), variableDeclaration.getInitializer(), operation1, operation2);
				ref.addSubExpressionMapping(leafMapping);
				processExtractVariableRefactoring(ref, refactorings);
				checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
				identicalWithExtractedVariable = true;
			}
		}
	}

	private void checkForNestedExtractVariable(ExtractVariableRefactoring parentRefactoring, Set<Refactoring> refactorings, List<? extends AbstractCodeFragment> nonMappedLeavesT2, boolean insideExtractedOrInlinedMethod) {
		for(AbstractCodeFragment leaf2 : nonMappedLeavesT2) {
			List<VariableDeclaration> variableDeclarations = leaf2.getVariableDeclarations();
			if(variableDeclarations.size() == 1) {
				VariableDeclaration variableDeclaration = variableDeclarations.get(0);
				if(variableDeclaration.getInitializer() != null) {
					String initializer = variableDeclaration.getInitializer().getString();
					List<LeafExpression> leafExpressions1 = getFragment1().findExpression(initializer);
					if(leafExpressions1.isEmpty() && !leaf2.equals(getFragment2())) {
						for(AbstractCall invocation : getFragment1().getMethodInvocations()) {
							String invocationActualString = invocation.actualString();
							if(initializer.startsWith(invocationActualString) || initializer.endsWith(invocationActualString)) {
								leafExpressions1 = getFragment1().findExpression(invocationActualString);
							}
							else {
								String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(initializer, invocationActualString);
								String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(initializer, invocationActualString);
								if(commonPrefix.length() > 2 && commonSuffix.length() > 2) {
									int beginIndexS1 = initializer.indexOf(commonPrefix) + commonPrefix.length();
									int endIndexS1 = initializer.lastIndexOf(commonSuffix);
									String diff1 = beginIndexS1 > endIndexS1 ? "" :	initializer.substring(beginIndexS1, endIndexS1);
									int beginIndexS2 = invocationActualString.indexOf(commonPrefix) + commonPrefix.length();
									int endIndexS2 = invocationActualString.lastIndexOf(commonSuffix);
									String diff2 = beginIndexS2 > endIndexS2 ? "" :	invocationActualString.substring(beginIndexS2, endIndexS2);
									if(diff1.length() < commonPrefix.length() + commonSuffix.length() &&
											diff2.length() < commonPrefix.length() + commonSuffix.length()) {
										leafExpressions1 = getFragment1().findExpression(invocationActualString);
										break;
									}
								}
							}
						}
					}
					if(leafExpressions1.size() > 0 && isVariableReferenced(parentRefactoring, variableDeclaration) && variableDeclaration.getScope().subsumes(getFragment2().getLocationInfo())) {
						ExtractVariableRefactoring ref2 = new ExtractVariableRefactoring(variableDeclaration, operation1, operation2, insideExtractedOrInlinedMethod);
						if(!ref2.equals(parentRefactoring)) {
							for(LeafExpression subExpression : leafExpressions1) {
								LeafMapping leafMapping2 = new LeafMapping(subExpression, variableDeclaration.getInitializer(), operation1, operation2);
								ref2.addSubExpressionMapping(leafMapping2);
							}
							processExtractVariableRefactoring(ref2, refactorings);
						}
					}
				}
			}
		}
	}

	private boolean isVariableReferenced(ExtractVariableRefactoring parentRefactoring, VariableDeclaration variableDeclaration) {
		if(parentRefactoring.getVariableDeclaration().getInitializer() != null && parentRefactoring.getVariableDeclaration().getInitializer().findExpression(variableDeclaration.getVariableName()).size() > 0) {
			return true;
		}
		if(parentRefactoring.getVariableDeclaration().isAttribute()) {
			for(LeafMapping mapping : parentRefactoring.getSubExpressionMappings()) {
				if(ReplacementUtil.contains(mapping.getFragment2().getString(), variableDeclaration.getVariableName())) {
					return true;
				}
			}
		}
		for(AbstractCodeMapping mapping : parentRefactoring.getReferences()) {
			if(variableDeclaration.getScope().subsumes(mapping.getFragment2().getLocationInfo()) && mapping.getFragment2().findExpression(variableDeclaration.getVariableName()).size() > 0 &&
					mapping.getFragment1().findExpression(variableDeclaration.getVariableName()).size() == 0) {
				return true;
			}
		}
		return false;
	}

	private void checkForAliasedVariable(AbstractExpression initializer, Replacement replacement,
			List<? extends AbstractCodeFragment> nonMappedLeavesT2, UMLAbstractClassDiff classDiff, boolean insideExtractedOrInlinedMethod) {
		VariableDeclaration aliasedWithVariable = operation2.getVariableDeclaration(initializer.getString());
		if(aliasedWithVariable != null && aliasedWithVariable.getInitializer() != null) {
			String rightHandSide = aliasedWithVariable.getInitializer().getString();
			if(replacement instanceof VariableReplacementWithMethodInvocation) {
				VariableReplacementWithMethodInvocation r = (VariableReplacementWithMethodInvocation)replacement;
				for(AbstractCall call : aliasedWithVariable.getInitializer().getMethodInvocations()) {
					if(call.equals(r.getInvokedOperation())) {
						ExtractVariableRefactoring ref = new ExtractVariableRefactoring(aliasedWithVariable, operation1, operation2, insideExtractedOrInlinedMethod);
						LeafMapping leafMapping = new LeafMapping(r.getInvokedOperation(), call, operation1, operation2);
						ref.addSubExpressionMapping(leafMapping);
						processExtractVariableRefactoring(ref, refactorings);
						checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
						if(identical(classDiff)) {
							identicalWithExtractedVariable = true;
						}
						break;
					}
				}
			}
			else if(replacement.getBefore().equals(rightHandSide)) {
				ExtractVariableRefactoring ref = new ExtractVariableRefactoring(aliasedWithVariable.getVariableDeclaration(), operation1, operation2, insideExtractedOrInlinedMethod);
				List<LeafExpression> leafExpressions1 = getFragment1().findExpression(rightHandSide);
				List<LeafExpression> leafExpressions2 = aliasedWithVariable.getInitializer().findExpression(rightHandSide);
				if(leafExpressions1.size() == leafExpressions2.size()) {
					for(int i=0; i<leafExpressions1.size(); i++) {
						LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), leafExpressions2.get(i), operation1, operation2);
						ref.addSubExpressionMapping(leafMapping);
					}
				}
				processExtractVariableRefactoring(ref, refactorings);
				checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
				if(identical(classDiff)) {
					identicalWithExtractedVariable = true;
				}
			}
		}
		else if(classDiff != null) {
			UMLAttribute aliasedWithAttribute = null;
			if(classDiff.getNextClass().containsAttributeWithName(initializer.getString())) {
				for(UMLAttribute attribute : classDiff.getNextClass().getAttributes()) {
					if(attribute.getName().equals(initializer.getString())) {
						aliasedWithAttribute = attribute;
						break;
					}
				}
			}
			if (classDiff.getModelDiff() != null) {
				UMLClass addedClass = classDiff.getModelDiff().getAddedClass(operation2.getClassName());
				if(addedClass != null && addedClass.containsAttributeWithName(initializer.getString())) {
					for(UMLAttribute attribute : addedClass.getAttributes()) {
						if(attribute.getName().equals(initializer.getString())) {
							aliasedWithAttribute = attribute;
							break;
						}
					}
				}
			}
			if(aliasedWithAttribute != null) {
				for(AbstractCodeFragment leaf2 : nonMappedLeavesT2) {
					if(leaf2.getString().startsWith(initializer.getString() + LANG2.ASSIGNMENT)) {
						String rightHandSide = null;
						if(leaf2.getString().endsWith(LANG2.STATEMENT_TERMINATION)) {
							rightHandSide = leaf2.getString().substring(leaf2.getString().indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), leaf2.getString().length()-LANG2.STATEMENT_TERMINATION.length());
						}
						else {
							rightHandSide = leaf2.getString().substring(leaf2.getString().indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), leaf2.getString().length());
						}
						if(replacement instanceof VariableReplacementWithMethodInvocation) {
							VariableReplacementWithMethodInvocation r = (VariableReplacementWithMethodInvocation)replacement;
							for(AbstractCall call : leaf2.getMethodInvocations()) {
								if(call.equals(r.getInvokedOperation())) {
									ExtractVariableRefactoring ref = new ExtractVariableRefactoring(aliasedWithAttribute.getVariableDeclaration(), operation1, operation2, insideExtractedOrInlinedMethod);
									LeafMapping leafMapping = new LeafMapping(r.getInvokedOperation(), call, operation1, operation2);
									ref.addSubExpressionMapping(leafMapping);
									processExtractVariableRefactoring(ref, refactorings);
									checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
									if(identical(classDiff)) {
										identicalWithExtractedVariable = true;
									}
									break;
								}
							}
						}
						else if(replacement.getBefore().equals(rightHandSide)) {
							ExtractVariableRefactoring ref = new ExtractVariableRefactoring(aliasedWithAttribute.getVariableDeclaration(), operation1, operation2, insideExtractedOrInlinedMethod);
							List<LeafExpression> leafExpressions1 = getFragment1().findExpression(rightHandSide);
							List<LeafExpression> leafExpressions2 = leaf2.findExpression(rightHandSide);
							if(leafExpressions1.size() == leafExpressions2.size()) {
								for(int i=0; i<leafExpressions1.size(); i++) {
									LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), leafExpressions2.get(i), operation1, operation2);
									ref.addSubExpressionMapping(leafMapping);
								}
							}
							processExtractVariableRefactoring(ref, refactorings);
							checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
							if(identical(classDiff)) {
								identicalWithExtractedVariable = true;
							}
						}
						break;
					}
				}
			}
		}
	}

	public void temporaryVariableAssignment(AbstractCodeFragment statement,
			List<? extends AbstractCodeFragment> nonMappedLeavesT2, UMLAbstractClassDiff classDiff, boolean insideExtractedOrInlinedMethod, Set<AbstractCodeMapping> currentMappings) throws RefactoringMinerTimedOutException {
		if(statement.getVariableDeclarations().size() > 1) {
			String variableDeclarations = statement.getVariableDeclarations().toString();
			variableDeclarations = variableDeclarations.replace("[", "(").replace("]", ")");
			//avoid processing extract variable, when multiple variables are assigned in statement
			if(statement.getString().startsWith(variableDeclarations + LANG2.ASSIGNMENT)) {
				return;
			}
		}
		for(VariableDeclaration declaration : statement.getVariableDeclarations()) {
			String variableName = declaration.getVariableName();
			AbstractExpression initializer = declaration.getInitializer();
			if(!insideExtractedOrInlinedMethod && !declaration.getScope().subsumes(this.getFragment2().getLocationInfo())) {
				continue;
			}
			//the variable already exists in the statement, i.e., in the body of a lambda
			if(getFragment1().declaresVariableWithSameInitializer(declaration)) {
				continue;
			}
			Set<Replacement> replacements = new LinkedHashSet<>();
			for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
				for(AbstractCodeMapping mapping : lambdaMapper.getMappings()) {
					replacements.addAll(mapping.getReplacements());
				}
			}
			replacements.addAll(getReplacements());
			for(Replacement replacement : replacements) {
				String after = replacement.getAfter();
				String before = replacement.getBefore();
				//the variable did not replace anything, i.e., Ok(url) -> url (uv fcfdb197)
				if(before.equals(after)) {
					continue;
				}
				if(replacement.getType().equals(ReplacementType.PARENTHESIZED_EXPRESSION) ||
						replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_PARENTHESIZED_EXPRESSION)) {
					if(after.startsWith("(") && after.endsWith(")")) {
						after = after.substring(1, after.length()-1);
					}
					if(before.startsWith("(") && before.endsWith(")")) {
						before = before.substring(1, before.length()-1);
					}
				}
				if(replacement.getType().equals(ReplacementType.CAST_EXPRESSION)) {
					String cast1 = null;
					String cast2 = null;
					if(after.startsWith("(") && after.contains(")")) {
						cast1 = after.substring(0, after.indexOf(")")+1);
					}
					if(before.startsWith("(") && before.contains(")")) {
						cast2 = before.substring(0, before.indexOf(")")+1);
					}
					if(cast1 != null && cast2 != null && cast1.equals(cast2)) {
						after = after.substring(after.indexOf(")")+1, after.length());
						before = before.substring(before.indexOf(")")+1, before.length());
					}
				}
				if(replacement instanceof MethodInvocationReplacement) {
					MethodInvocationReplacement r = (MethodInvocationReplacement)replacement;
					AbstractCall callBefore = r.getInvokedOperationBefore();
					AbstractCall callAfter = r.getInvokedOperationAfter();
					int indexOfArgument2 = callAfter.arguments().indexOf(variableName);
					if(indexOfArgument2 != -1 && (callBefore.arguments().size() == callAfter.arguments().size() ||
							indexOfArgument2 < Math.min(callBefore.arguments().size(), callAfter.arguments().size())) &&
							!callAfter.arguments().contains(callBefore.arguments().get(indexOfArgument2))) {
						boolean matchesAddedOperation = classDiff != null && classDiff.matchesOperation(callAfter, classDiff.getAddedOperations(), operation2) != null;
						boolean matchesRemovedOperation = classDiff != null && classDiff.matchesOperation(callBefore, classDiff.getRemovedOperations(), operation1) != null;
						if(matchesAddedOperation == matchesRemovedOperation) {
							after = variableName;
							before = callBefore.arguments().get(indexOfArgument2);
						}
					}
					if(callBefore.identicalName(callAfter) && callBefore.equalArguments(callAfter) && !callBefore.identicalExpression(callAfter) &&
							callBefore.getExpression() != null && callAfter.getExpression() != null) {
						before = callBefore.getExpression();
						after = callAfter.getExpression();
						if(after.startsWith("(") && after.endsWith(")")) {
							after = after.substring(1, after.length()-1);
						}
						if(before.startsWith("(") && before.endsWith(")")) {
							before = before.substring(1, before.length()-1);
						}
					}
				}
				String lambdaArrow1 = "()" + LANG1.LAMBDA_ARROW;
				String lambdaArrow2 = "()" + LANG2.LAMBDA_ARROW;
				if(before.startsWith(lambdaArrow1) && after.startsWith(lambdaArrow2)) {
					before = before.substring(lambdaArrow1.length());
					after = after.substring(lambdaArrow2.length());
				}
				if(after.startsWith(variableName + ".")) {
					String suffixAfter = after.substring(variableName.length(), after.length());
					if(before.endsWith(suffixAfter) || before.contains(suffixAfter)) {
						String prefixBefore = before.substring(0, before.indexOf(suffixAfter));
						if(initializer != null) {
							if(initializer.toString().equals(prefixBefore) ||
									overlappingExtractVariable(initializer, prefixBefore, nonMappedLeavesT2, insideExtractedOrInlinedMethod, refactorings)) {
								ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
								addSubExpressionMappingsForExtract(initializer, prefixBefore, ref, replacement);
								processExtractVariableRefactoring(ref, refactorings);
								checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
								if(identical(classDiff)) {
									identicalWithExtractedVariable = true;
								}
								return;
							}
						}
					}
					else if(initializer != null && (initializer.toString().equals(before) || branchValue(statement, before) != null)) {
						ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
						addSubExpressionMappingsForExtract(initializer, before, ref, replacement);
						processExtractVariableRefactoring(ref, refactorings);
						checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
						if(identical(classDiff)) {
							identicalWithExtractedVariable = true;
						}
						return;
					}
				}
				else if(after.startsWith("()" + LANG2.LAMBDA_ARROW + variableName + ".")) {
					int extraLength = "()".length() + LANG2.LAMBDA_ARROW.length();
					String suffixAfter = after.substring(extraLength + variableName.length(), after.length());
					if(before.endsWith(suffixAfter) || before.contains(suffixAfter)) {
						String prefixBefore = before.substring(0, before.indexOf(suffixAfter));
						if(prefixBefore.startsWith("()" + LANG1.LAMBDA_ARROW)) {
							prefixBefore = prefixBefore.substring(extraLength);
						}
						if(initializer != null) {
							if(initializer.toString().equals(prefixBefore)) {
								ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
								addSubExpressionMappingsForExtract(initializer, prefixBefore, ref, replacement);
								processExtractVariableRefactoring(ref, refactorings);
								checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
								if(identical(classDiff)) {
									identicalWithExtractedVariable = true;
								}
								return;
							}
						}
					}
				}
				else if(after.startsWith(variableName + " ") && initializer != null) {
					if(initializer.toString().contains(before)) {
						ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
						addSubExpressionMappingsForExtract(initializer, before, ref, replacement);
						processExtractVariableRefactoring(ref, refactorings);
						checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
						//if(identical()) {
							identicalWithExtractedVariable = true;
						//}
						return;
					}
				}
				boolean comprehensionMatch = false;
				if(after.contains(variableName) && initializer != null) {
					ComprehensionExpression comprehension = initializer.comprehensionCoveringEntireFragment();
					if(comprehension != null) {
						if(ReplacementUtil.contains(comprehension.getString(), before)) {
							comprehensionMatch = true;
						}
					}
				}
				if((variableName.equals(after) && initializer != null) || comprehensionMatch) {
					checkForAliasedVariable(initializer, replacement, nonMappedLeavesT2, classDiff, insideExtractedOrInlinedMethod);
					if(comprehensionMatch || initializer.toString().equals(before) || initializer.toString().replace("\s", "").equals(before.replace("\s", "")) ||
							initializer.toString().equals(LANG2.THIS_DOT + before) ||
							nonNullAssertionMatch(initializer, before, LANG2) ||
							overlappingExtractVariable(initializer, before, nonMappedLeavesT2, insideExtractedOrInlinedMethod, refactorings) ||
							initializer.toString().equals("(" + declaration.getType() + ")" + before) ||
							ternaryMatch(initializer, before) ||
							branchValue(statement, before) != null ||
							matchWithEnclosingRenames(before, initializer.getString(), enclosingRenames(this, currentMappings)) ||
							callChainMatch(initializer, before) ||
							fieldAccessReplacedWithGetter(initializer, before) ||
							infixOperandMatch(initializer, before) ||
							wrappedAsArgument(initializer, before) ||
							stringConcatMatch(initializer, before) ||
							diamondClassInstanceCreationMatch(initializer, before) ||
							classInstanceCreationWithAdditionalArgumentsMatch(initializer, before) ||
							reservedTokenMatch(initializer, replacement, before) ||
							classInstanceCreationToCreationReference(initializer, before) ||
							anonymousWithMethodSignatureChange(initializer, before, classDiff)) {
						ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
						addSubExpressionMappingsForExtract(initializer, before, ref, replacement);
						if(infixOperandMatch(initializer, before)) {
							List<LeafExpression> infixExpressions = initializer.getInfixExpressions();
							for(LeafExpression infixExpression : infixExpressions) {
								if(infixExpression.getString().contains(LANG2.STRING_CONCATENATION)) {
									List<String> operands = Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(infixExpression.getString()));
									for(String operand : operands) {
										List<LeafExpression> leafExpressions2 = initializer.findExpression(operand);
										List<LeafExpression> leafExpressions1 = fragment1.findExpression(operand);
										if(leafExpressions1.size() == leafExpressions2.size()) {
											for(int i=0; i<leafExpressions1.size(); i++) {
												LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), leafExpressions2.get(i), operation1, operation2);
												ref.addSubExpressionMapping(leafMapping);
											}
										}
									}
								}
							}
						}
						else if(stringConcatMatch(initializer, before)) {
							if(initializer.getString().contains(LANG2.STRING_CONCATENATION) && !before.contains(LANG1.STRING_CONCATENATION)) {
								List<String> operands = Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(initializer.getString()));
								List<LeafMapping> leafMappings = new ArrayList<LeafMapping>();
								StringBuilder concatenated = new StringBuilder();
								for(String operand : operands) {
									List<LeafExpression> leafExpressions2 = initializer.findExpression(operand);
									List<LeafExpression> leafExpressions1 = fragment1.findExpression(before);
									if(leafExpressions1.size() == leafExpressions2.size() && leafExpressions1.size() == 1) {
										LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(0), leafExpressions2.get(0), operation1, operation2);
										leafMappings.add(leafMapping);
									}
									if(operand.startsWith("\"") && operand.endsWith("\"")) {
										concatenated.append(operand.substring(1, operand.length()-1));
									}
									else {
										concatenated.append(operand);
									}
								}
								if(before.contains(concatenated)) {
									for(LeafMapping leafMapping : leafMappings) {
										ref.addSubExpressionMapping(leafMapping);
									}
								}
							}
						}
						processExtractVariableRefactoring(ref, refactorings);
						int size = refactorings.size();
						checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
						if(identical(classDiff) || refactorings.size() > size) {
							identicalWithExtractedVariable = true;
						}
						return;
					}
				}
				if(after.startsWith(LANG2.RETURN_SPACE) && after.endsWith(LANG2.STATEMENT_TERMINATION)) {
					after = after.substring(LANG2.RETURN_SPACE.length(), after.length()-LANG2.STATEMENT_TERMINATION.length());
				}
				if(variableName.equals(after) && statement.getPatternInstanceofExpressions().size() > 0) {
					for(LeafExpression expression2 : statement.getPatternInstanceofExpressions()) {
						String beforeWithoutCast = null;
						if(before.startsWith("(") && before.contains(")")) {
							beforeWithoutCast = before.substring(before.indexOf(")") + 1);
						}
						if(expression2.getString().endsWith(" " + variableName)) {
							if(expression2.getString().contains(before)) {
								ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
								List<LeafExpression> expressions1 = fragment1.findExpression(before);
								for(LeafExpression expression1 : expressions1) {
									LeafMapping leafMapping = new LeafMapping(expression1, expression2, operation1, operation2);
									ref.addSubExpressionMapping(leafMapping);
								}
								processExtractVariableRefactoring(ref, refactorings);
								//if(identical()) {
									identicalWithInlinedVariable = true;
								//}
								return;
							}
							else if(beforeWithoutCast != null && expression2.getString().contains(beforeWithoutCast)) {
								ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
								List<LeafExpression> expressions1 = fragment1.findExpression(beforeWithoutCast);
								for(LeafExpression expression1 : expressions1) {
									LeafMapping leafMapping = new LeafMapping(expression1, expression2, operation1, operation2);
									ref.addSubExpressionMapping(leafMapping);
								}
								processExtractVariableRefactoring(ref, refactorings);
								//if(identical()) {
									identicalWithInlinedVariable = true;
								//}
								return;
							}
						}
					}
				}
				if(after.contains(before) && initializer != null && fragment1.getPatternInstanceofExpressions().size() > 0) {
					for(LeafExpression expression1 : fragment1.getPatternInstanceofExpressions()) {
						if(expression1.getString().endsWith(" " + variableName)) {
							ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
							LeafMapping leafMapping = new LeafMapping(expression1, initializer, operation1, operation2);
							ref.addSubExpressionMapping(leafMapping);
							processExtractVariableRefactoring(ref, refactorings);
							//if(identical()) {
								identicalWithInlinedVariable = true;
							//}
							return;
						}
					}
				}
			}
			if(!fragment1.getString().equals(fragment2.getString()) && initializer != null && fragment1.getVariableDeclaration(variableName) == null &&
					!isDefaultValue(initializer.toString(), LANG2) && !isVariableReference(initializer.toString(), fragment2.getVariables())) {
				if(getFragment1().getString().contains(initializer.getString()) && getFragment2().findExpression(variableName).size() > 0 &&
						!getFragment2().getString().equals(LANG2.RETURN_SPACE + variableName + LANG2.STATEMENT_TERMINATION)) {
					boolean mappingFound = false;
					for(AbstractCodeMapping m : currentMappings) {
						if(m.getFragment2().equalFragment(statement, m.getArgumentizedString2())) {
							mappingFound = true;
							break;
						}
					}
					boolean compositeVariableReplacement = false;
					if(isVariableReference(initializer.toString(), statement.getVariables()) && !(this instanceof CompositeStatementObjectMapping)) {
						for(Replacement r : replacements) {
							if(r.getAfter().contains(".") && r.getAfter().contains(variableName + ".")) {
								compositeVariableReplacement = true;
							}
						}
					}
					if(!mappingFound && !compositeVariableReplacement) {
						ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
						List<LeafExpression> subExpressions = getFragment1().findExpression(initializer.getString());
						for(LeafExpression subExpression : subExpressions) {
							LeafMapping leafMapping = new LeafMapping(subExpression, initializer, operation1, operation2);
							ref.addSubExpressionMapping(leafMapping);
						}
						processExtractVariableRefactoring(ref, refactorings);
						checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
						if(getReplacements().size() > 0 && identical(classDiff)) {
							identicalWithExtractedVariable = true;
						}
						return;
					}
				}
			}
			if(classDiff != null && initializer != null) {
				AbstractCall invocation = initializer.invocationCoveringEntireFragment();
				if(invocation != null) {
					for(Refactoring refactoring : classDiff.getRefactoringsBeforePostProcessing()) {
						if(refactoring instanceof RenameOperationRefactoring) {
							RenameOperationRefactoring rename = (RenameOperationRefactoring)refactoring;
							if(invocation.getName().equals(rename.getRenamedOperation().getName())) {
								String initializerBeforeRename = initializer.getString().replace(rename.getRenamedOperation().getName(), rename.getOriginalOperation().getName());
								if(getFragment1().getString().contains(initializerBeforeRename) && getFragment2().getString().contains(variableName)) {
									ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
									List<LeafExpression> subExpressions = getFragment1().findExpression(initializerBeforeRename);
									for(LeafExpression subExpression : subExpressions) {
										LeafMapping leafMapping = new LeafMapping(subExpression, initializer, operation1, operation2);
										ref.addSubExpressionMapping(leafMapping);
									}
									processExtractVariableRefactoring(ref, refactorings);
									checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
									return;
								}
							}
						}
					}
				}
			}
			if(classDiff != null && getFragment1().getVariableDeclarations().size() > 0 && initializer != null && getFragment1().getVariableDeclarations().toString().equals(getFragment2().getVariableDeclarations().toString())) {
				VariableDeclaration variableDeclaration1 = getFragment1().getVariableDeclarations().get(0);
				if(variableDeclaration1.getInitializer() != null && variableDeclaration1.getInitializer().toString().contains(initializer.toString()) && !isDefaultValue(variableDeclaration1.getInitializer().toString(), LANG1)) {
					boolean callToAddedOperation = false;
					boolean callToDeletedOperation = false;
					AbstractCall invocationCoveringTheEntireStatement1 = getFragment1().invocationCoveringEntireFragment();
					if(invocationCoveringTheEntireStatement1 != null) {
						callToDeletedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement1, classDiff.getRemovedOperations(), operation1) != null;
					}
					AbstractCall invocationCoveringTheEntireStatement2 = getFragment2().invocationCoveringEntireFragment();
					if(invocationCoveringTheEntireStatement2 != null) {
						callToAddedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement2, classDiff.getAddedOperations(), operation2) != null;
					}
					boolean equalInvocations = invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
							(invocationCoveringTheEntireStatement1.equals(invocationCoveringTheEntireStatement2) || containsOnlyReplacement(ReplacementType.METHOD_INVOCATION_NAME));
					if(callToAddedOperation != callToDeletedOperation && !equalInvocations) {
						ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
						List<LeafExpression> subExpressions = getFragment1().findExpression(initializer.toString());
						for(LeafExpression subExpression : subExpressions) {
							LeafMapping leafMapping = new LeafMapping(subExpression, initializer, operation1, operation2);
							ref.addSubExpressionMapping(leafMapping);
						}
						processExtractVariableRefactoring(ref, refactorings);
						checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
						return;
					}
				}
			}
		}
		if(getFragment2().getVariableDeclarations().size() > 0 && getFragment2().getVariableDeclarations().get(0).getInitializer() != null && replacements.size() == 1) {
			checkForAliasedVariable(getFragment2().getVariableDeclarations().get(0).getInitializer(), replacements.iterator().next(), nonMappedLeavesT2, classDiff, insideExtractedOrInlinedMethod);
		}
		String argumentizedString = getArgumentizedString(statement);
		if(argumentizedString.contains(LANG2.ASSIGNMENT) && !getFragment1().getString().equals(LANG2.THIS_DOT + statement.getString())  && (statement.getLocationInfo().before(fragment2.getLocationInfo()) || fragment2.getLocationInfo().getCodeElementType().equals(CodeElementType.DO_STATEMENT))) {
			String beforeAssignment = argumentizedString.substring(0, argumentizedString.indexOf(LANG2.ASSIGNMENT));
			String[] tokens = beforeAssignment.split("\\s");
			String variable = tokens[tokens.length-1];
			String initializer = null;
			if(argumentizedString.endsWith(LANG2.STATEMENT_TERMINATION)) {
				initializer = argumentizedString.substring(argumentizedString.indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), argumentizedString.length()-LANG2.STATEMENT_TERMINATION.length());
			}
			else {
				initializer = argumentizedString.substring(argumentizedString.indexOf(LANG2.ASSIGNMENT) + LANG2.ASSIGNMENT.length(), argumentizedString.length());
			}
			AbstractCall initializerCall = null;
			for(AbstractCall call : statement.getMethodInvocations()) {
				if(initializer.equals(call.actualString())) {
					initializerCall = call;
					break;
				}
			}
			List<AbstractCall> matchingCalls = new ArrayList<AbstractCall>();
			for(AbstractCall call : statement.getCreations()) {
				if(initializer.equals(call.actualString())) {
					initializerCall = call;
					break;
				}
				if(initializer.contains(call.actualString())) {
					matchingCalls.add(call);
				}
			}
			for(Replacement replacement : getReplacements()) {
				boolean creationMatch = false;
				boolean variableReplacementInExtactedOrInlinedMethod = replacement instanceof VariableReplacementWithMethodInvocation r && r.getDirection().equals(Direction.VARIABLE_TO_INVOCATION) && insideExtractedOrInlinedMethod;
				if(variableReplacementInExtactedOrInlinedMethod)
					continue;
				if(replacement.getBefore().startsWith("new ") && initializerCall != null && initializerCall instanceof ObjectCreation && statement.getVariableDeclarations().isEmpty() &&
						!replacement.getType().equals(ReplacementType.CLASS_INSTANCE_CREATION) && !replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_CLASS_INSTANCE_CREATION)) {
					ObjectCreation creation = (ObjectCreation)initializerCall;
					if(replacement.getBefore().startsWith("new " + creation.getType())) {
						if(replacement instanceof VariableReplacementWithMethodInvocation) {
							VariableReplacementWithMethodInvocation r = (VariableReplacementWithMethodInvocation)replacement;
							if(r.getInvokedOperation() instanceof ObjectCreation) {
								creationMatch = true;
							}
						}
						else {
							creationMatch = true;
						}
					}
				}
				else if(matchingCalls.size() > 0 && statement.getVariableDeclarations().isEmpty() &&
						!replacement.getType().equals(ReplacementType.CLASS_INSTANCE_CREATION) && !replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_CLASS_INSTANCE_CREATION)) {
					int matches = 0;
					for(AbstractCall matchingCall : matchingCalls) {
						if(replacement.getBefore().contains(matchingCall.actualString())) {
							matches++;
						}
					}
					creationMatch = matches == matchingCalls.size();
				}
				if((variable.endsWith(replacement.getAfter()) || replacement.getAfter().endsWith(variable + ")")) && (initializer.equals(replacement.getBefore()) ||
						initializer.contains(": " + replacement.getBefore()) || initializer.contains("? " + replacement.getBefore()) || creationMatch)) {
					List<VariableDeclaration> variableDeclarations = operation2.getVariableDeclarationsInScope(fragment2.getLocationInfo());
					for(VariableDeclaration declaration : variableDeclarations) {
						if(declaration.getVariableName().equals(variable)) {
							boolean declarationMappingFound = false;
							for(AbstractCodeMapping currentMapping : currentMappings) {
								if(currentMapping.getFragment2().getVariableDeclarations().contains(declaration) &&
										currentMapping.getFragment1().getVariableDeclaration(variable) != null) {
									declarationMappingFound = true;
									break;
								}
							}
							boolean skip = false;
							if(statement.getVariableDeclarations().size() > 0 && !statement.getVariableDeclarations().get(0).getScope().subsumes(getFragment2().getLocationInfo())) {
								skip = true;
							}
							if(declaration.isParameter() && replacement.getType().equals(ReplacementType.VARIABLE_NAME)) {
								skip = true;
							}
							//the assignment already exists in the original method, i.e., return false; -> return reuseSocket, when reuseSocket = false exists before and after
							if(statement.getVariableDeclarations().isEmpty() && assignmentExistsInOperation1(variable, initializer)) {
								skip = true;
							}
							if(!declarationMappingFound && !skip) {
								ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
								List<LeafExpression> subExpressions = getFragment1().findExpression(replacement.getBefore());
								for(LeafExpression subExpression : subExpressions) {
									List<LeafExpression> initializerSubExpressions = statement.findExpression(initializer);
									if(initializerSubExpressions.size() > 0) {
										LeafMapping leafMapping = new LeafMapping(subExpression, initializerSubExpressions.get(0), operation1, operation2);
										ref.addSubExpressionMapping(leafMapping);
									}
								}
								processExtractVariableRefactoring(ref, refactorings);
								checkForNestedExtractVariable(ref, refactorings, nonMappedLeavesT2, insideExtractedOrInlinedMethod);
								if(identical(classDiff)) {
									identicalWithExtractedVariable = true;
								}
								return;
							}
						}
					}
				}
			}
		}
	}

	private boolean assignmentExistsInOperation1(String variable, String initializer) {
		if(operation1.getBody() == null)
			return false;
		String assignment = variable + LANG1.ASSIGNMENT + initializer + LANG1.STATEMENT_TERMINATION;
		for(AbstractCodeFragment leaf : operation1.getBody().getCompositeStatement().getLeaves()) {
			if(leaf.getString().equals(assignment)) {
				return true;
			}
		}
		return false;
	}

	private static List<LeafExpression> findExpression(AbstractCodeFragment fragment, String expression, Replacement replacement) {
		List<LeafExpression> subExpressions = fragment.findExpression(expression);
		if(subExpressions.isEmpty() && replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_OBJECT_LITERAL)) {
			//a dict or object literal, i.e., return {"id": 100} -> return payload
			for(AnonymousClassDeclarationObject anonymous : fragment.getAnonymousClassDeclarations()) {
				if(anonymous.isObjectLiteral() && anonymous.toString().equals(expression)) {
					subExpressions.add(new LeafExpression(anonymous.toString(), anonymous.getLocationInfo()));
				}
			}
		}
		return subExpressions;
	}

	private void addSubExpressionMappingsForExtract(AbstractExpression initializer, String before,
			ExtractVariableRefactoring ref, Replacement replacement) {
		boolean foundInLambdaMapper = false;
		for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
			for(AbstractCodeMapping mapping : lambdaMapper.getMappings()) {
				if(mapping.getReplacements().contains(replacement)) {
					List<LeafExpression> subExpressions = findExpression(mapping.getFragment1(), before, replacement);
					for(LeafExpression subExpression : subExpressions) {
						LeafMapping leafMapping = new LeafMapping(subExpression, initializer, operation1, operation2);
						ref.addSubExpressionMapping(leafMapping);
					}
					foundInLambdaMapper = true;
				}
			}
		}
		if(!foundInLambdaMapper) {
			List<LeafExpression> subExpressions = findExpression(getFragment1(), before, replacement);
			for(LeafExpression subExpression : subExpressions) {
				LeafMapping leafMapping = new LeafMapping(subExpression, initializer, operation1, operation2);
				ref.addSubExpressionMapping(leafMapping);
			}
		}
	}

	private boolean anonymousWithMethodSignatureChange(AbstractExpression initializer, String before, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		if(initializer.getAnonymousClassDeclarations().size() > 0) {
			for(AnonymousClassDeclarationObject anonymousDeclaration : initializer.getAnonymousClassDeclarations()) {
				UMLAnonymousClass anonymousClass = operation1.findAnonymousClass(anonymousDeclaration);
				if(anonymousClass == null) {
					anonymousClass = operation2.findAnonymousClass(anonymousDeclaration);
					//check if operation1 has anonymous with equal signature
					if(anonymousClass != null) {
						for(UMLAnonymousClass otherAnonymousClass : operation1.getAnonymousClassList()) {
							if(!declaredInReplacedExpression(otherAnonymousClass, getFragment1(), before)) {
								continue;
							}
							UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(otherAnonymousClass, anonymousClass, classDiff, classDiff != null ? classDiff.getModelDiff() : null);
							anonymousClassDiff.process();
							List<UMLOperationBodyMapper> matchedOperationMappers = anonymousClassDiff.getOperationBodyMapperList();
							if(matchedOperationMappers.size() > 0) {
								anonymousClassDiffs.add(anonymousClassDiff);
								return true;
							}
						}
					}
				}
				else {
					//check if operation2 has anonymous with equal signature
					for(UMLAnonymousClass otherAnonymousClass : operation2.getAnonymousClassList()) {
						if(!declaredInReplacedExpression(otherAnonymousClass, getFragment2(), before)) {
							continue;
						}
						UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(anonymousClass, otherAnonymousClass, classDiff, classDiff != null ? classDiff.getModelDiff() : null);
						anonymousClassDiff.process();
						List<UMLOperationBodyMapper> matchedOperationMappers = anonymousClassDiff.getOperationBodyMapperList();
						if(matchedOperationMappers.size() > 0) {
							anonymousClassDiffs.add(anonymousClassDiff);
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	//the anonymous class matched with the one of the variable initializer must be declared in the replaced expression of the mapped statement,
	//i.e., Runnable r = new Runnable() {...}; exec(r); -> exec(new Runnable() {...}), never in another statement of the container
	private static boolean declaredInReplacedExpression(UMLAnonymousClass anonymousClass, AbstractCodeFragment fragment, String replacedExpression) {
		for(AnonymousClassDeclarationObject anonymousDeclaration : fragment.getAnonymousClassDeclarations()) {
			if(anonymousDeclaration.getLocationInfo().equals(anonymousClass.getLocationInfo()) && replacedExpression.contains(anonymousDeclaration.toString())) {
				return true;
			}
		}
		return false;
	}

	private boolean isVariableReference(String argument, List<LeafExpression> variables) {
		for(LeafExpression expr : variables) {
			if(expr.getString().equals(argument)) {
				return true;
			}
		}
		return false;
	}

	public void inlinedVariableAssignment(AbstractCodeFragment statement,
			List<? extends AbstractCodeFragment> nonMappedLeavesT2, UMLAbstractClassDiff classDiff, boolean insideExtractedOrInlinedMethod) throws RefactoringMinerTimedOutException {
		inlinedVariableAssignment(statement, nonMappedLeavesT2, classDiff, insideExtractedOrInlinedMethod, Set.of());
	}

	//the first statement uses a variable with the same name declared in an inner scope, i.e., the parameter of |node| self.restrict_by(node, f), and not let node = self.shared.node(i); (uv 536f217c)
	private boolean usesShadowingVariable(VariableDeclaration declaration) {
		Set<VariableDeclaration> declarationsWithSameName = new LinkedHashSet<>();
		for(VariableDeclaration other : operation1.getVariableDeclarationsInScope(getFragment1().getLocationInfo())) {
			if(other.getVariableName().equals(declaration.getVariableName())) {
				declarationsWithSameName.add(other);
			}
		}
		return OperationBody.shadowed(declaration, declarationsWithSameName, getFragment1().getLocationInfo());
	}

	//the lambdas of the first statement having a parameter with the same name as the variable declared before them, i.e., node.children.map(i, |node| self.restrict_by(node, f))
	private List<LambdaExpressionObject> lambdasShadowing(VariableDeclaration declaration) {
		return getFragment1().getLambdas().stream()
				.filter(lambda -> lambda.getParameterNameList().contains(declaration.getVariableName()) && !lambda.getLocationInfo().subsumes(declaration.getLocationInfo()))
				.toList();
	}

	private static boolean isWithin(LocationInfoProvider code, List<LambdaExpressionObject> lambdas) {
		return lambdas.stream().anyMatch(lambda -> lambda.getLocationInfo().subsumes(code.getLocationInfo()));
	}

	//the replaced code appears only within the given lambdas
	private boolean isWithin(Replacement replacement, List<LambdaExpressionObject> lambdas) {
		if(lambdas.isEmpty()) {
			return false;
		}
		List<? extends LocationInfoProvider> replaced = replacement instanceof MethodInvocationReplacement r ? List.of(r.getInvokedOperationBefore()) : getFragment1().findExpression(replacement.getBefore());
		return !replaced.isEmpty() && replaced.stream().allMatch(code -> isWithin(code, lambdas));
	}

	//the initializer of the variable moved to an extracted method, whose call replaced the variable, so the initializer does not appear in this statement,
	//i.e., val arrayRecord = graph.readObjectRecord(objectId) as ObjectArrayDumpRecord; for(wrapperId in arrayRecord.elementIds) -> for(wrapperId in graphObject.readRecord().elementIds) (leakcanary 9e84be45)
	public void inlinedVariableReplacedWithCallOfExtractedMethod(VariableDeclaration declaration, AbstractCall call, Set<Refactoring> refactorings) {
		if(declaration.getInitializer() == null || !declaration.getScope().subsumes(getFragment1().getLocationInfo())) {
			return;
		}
		for(Replacement replacement : getReplacements()) {
			if(replacement.getBefore().equals(declaration.getVariableName()) && replacement instanceof VariableReplacementWithMethodInvocation r &&
					r.getInvokedOperation().getLocationInfo().equals(call.getLocationInfo())) {
				InlineVariableRefactoring ref = new InlineVariableRefactoring(declaration, operation1, operation2, false);
				addSubExpressionMappingsForInline(declaration.getInitializer(), replacement.getAfter(), ref, replacement);
				processInlineVariableRefactoring(ref, refactorings);
			}
		}
	}

	//the current mappings give the variable renames of the mappings enclosing this mapping, which the inlined initializer may contain,
	//i.e., final byte b=subarray[j]; if(a != b) -> if(buffer[i + l] != searchbuffer[l]) within for(int j...) -> for(int l...) with j -> l, subarray -> searchbuffer
	public void inlinedVariableAssignment(AbstractCodeFragment statement,
			List<? extends AbstractCodeFragment> nonMappedLeavesT2, UMLAbstractClassDiff classDiff, boolean insideExtractedOrInlinedMethod,
			Set<AbstractCodeMapping> currentMappings) throws RefactoringMinerTimedOutException {
		for(VariableDeclaration declaration : statement.getVariableDeclarations()) {
			AbstractExpression initializer = declaration.getInitializer();
			String variableName = declaration.getVariableName();
			//like Extract Variable, a statement outside the scope of the declaration cannot use the inlined variable, i.e., same-name variables declared in different if/when branches,
			//unless the declaration is nested in the statement, i.e., in the body of an anonymous class or lambda of the statement, or the language has function-scoped variables (Python)
			if(!insideExtractedOrInlinedMethod && !LANG1.equals(Constants.PYTHON) && !declaration.getScope().subsumes(this.getFragment1().getLocationInfo()) &&
					!this.getFragment1().getLocationInfo().subsumes(declaration.getLocationInfo())) {
				continue;
			}
			//the variable still exists in the statement, i.e., in the body of a lambda
			if(getFragment2().declaresVariableWithSameInitializer(declaration)) {
				continue;
			}
			Set<Replacement> replacements = new LinkedHashSet<>();
			List<LambdaExpressionObject> shadowingLambdas = lambdasShadowing(declaration);
			for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
				for(AbstractCodeMapping mapping : lambdaMapper.getMappings()) {
					if(!isWithin(mapping.getFragment1(), shadowingLambdas)) {
						replacements.addAll(mapping.getReplacements());
					}
				}
			}
			for(Replacement replacement : getReplacements()) {
				if(!isWithin(replacement, shadowingLambdas)) {
					replacements.add(replacement);
				}
			}
			if(!replacements.isEmpty() && usesShadowingVariable(declaration)) {
				continue;
			}
			for(Replacement replacement : replacements) {
				String after = replacement.getAfter();
				String before = replacement.getBefore();
				if(replacement.getType().equals(ReplacementType.PARENTHESIZED_EXPRESSION) ||
						replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_PARENTHESIZED_EXPRESSION)) {
					if(after.startsWith("(") && after.endsWith(")")) {
						after = after.substring(1, after.length()-1);
					}
					if(before.startsWith("(") && before.endsWith(")")) {
						before = before.substring(1, before.length()-1);
					}
				}
				if(replacement.getType().equals(ReplacementType.CAST_EXPRESSION)) {
					String cast1 = null;
					String cast2 = null;
					if(after.startsWith("(") && after.contains(")")) {
						cast1 = after.substring(0, after.indexOf(")")+1);
					}
					if(before.startsWith("(") && before.contains(")")) {
						cast2 = before.substring(0, before.indexOf(")")+1);
					}
					if(cast1 != null && cast2 != null && cast1.equals(cast2)) {
						after = after.substring(after.indexOf(")")+1, after.length());
						before = before.substring(before.indexOf(")")+1, before.length());
					}
				}
				if(replacement instanceof MethodInvocationReplacement) {
					MethodInvocationReplacement r = (MethodInvocationReplacement)replacement;
					AbstractCall callBefore = r.getInvokedOperationBefore();
					AbstractCall callAfter = r.getInvokedOperationAfter();
					int indexOfArgument1 = callBefore.arguments().indexOf(variableName);
					if(indexOfArgument1 != -1 && (callBefore.arguments().size() == callAfter.arguments().size() ||
							indexOfArgument1 < Math.min(callBefore.arguments().size(), callAfter.arguments().size())) &&
							!callBefore.arguments().contains(callAfter.arguments().get(indexOfArgument1))) {
						boolean matchesAddedOperation = classDiff != null && classDiff.matchesOperation(callAfter, classDiff.getAddedOperations(), operation2) != null;
						boolean matchesRemovedOperation = classDiff != null && classDiff.matchesOperation(callBefore, classDiff.getRemovedOperations(), operation1) != null;
						if(matchesAddedOperation == matchesRemovedOperation) {
							before = variableName;
							after = callAfter.arguments().get(indexOfArgument1);
						}
					}
					if(callBefore.identicalName(callAfter) && callBefore.equalArguments(callAfter) && !callBefore.identicalExpression(callAfter) &&
							callBefore.getExpression() != null && callAfter.getExpression() != null) {
						before = callBefore.getExpression();
						after = callAfter.getExpression();
						if(after.startsWith("(") && after.endsWith(")")) {
							after = after.substring(1, after.length()-1);
						}
						if(before.startsWith("(") && before.endsWith(")")) {
							before = before.substring(1, before.length()-1);
						}
					}
				}
				//the call taking the variable as argument is replaced with an argument of the initializer, i.e., val s = HeapDumpScreen(id); f(app, arrayListOf(HeapDumpsScreen(), s)) -> g(app, id)
				if(initializer != null && replacement instanceof VariableReplacementWithMethodInvocation r && r.getDirection().equals(Direction.INVOCATION_TO_VARIABLE) &&
						r.getInvokedOperation().arguments().contains(variableName) && wrappedAsArgument(initializer, after)) {
					before = variableName;
				}
				if(initializer != null && replacement.getType().equals(ReplacementType.CLASS_INSTANCE_CREATION)) {
					if(after.contains("(" + initializer.getString()) && before.contains("(" + variableName)) {
						before = variableName;
						after = initializer.getString();
					}
					else if(LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN) && initializer.getString().contains(".")) {
						String temp = new String(initializer.getString());
						temp = temp.replaceFirst("\\.", "!!\\.");
						if(after.contains("(" + temp) && before.contains("(" + variableName)) {
							before = variableName;
							after = initializer.getString();
						}
					}
					if(LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN)) {
						String temp = kotlinPropertyAccesses(initializer);
						if(after.contains("(" + temp) && before.contains("(" + variableName)) {
							before = variableName;
							after = initializer.getString();
						}
					}
				}
				String lambdaArrow1 = "()" + LANG1.LAMBDA_ARROW;
				String lambdaArrow2 = "()" + LANG2.LAMBDA_ARROW;
				if(before.startsWith(lambdaArrow1) && after.startsWith(lambdaArrow2)) {
					before = before.substring(lambdaArrow1.length());
					after = after.substring(lambdaArrow2.length());
				}
				if(replacement instanceof CompositeReplacement) {
					CompositeReplacement r = (CompositeReplacement)replacement;
					if(r.getAdditionallyMatchedStatements1().contains(statement) &&
							declaration.getScope().subsumes(getFragment1().getLocationInfo())) {
						before = variableName;
					}
				}
				if(before.startsWith(variableName + ".")) {
					String suffixBefore = before.substring(variableName.length(), before.length());
					if(after.endsWith(suffixBefore) || after.contains(suffixBefore)) {
						String prefixAfter = after.substring(0, after.indexOf(suffixBefore));
						if(initializer != null) {
							if(initializer.toString().equals(prefixAfter) ||
									overlappingExtractVariable(initializer, prefixAfter, nonMappedLeavesT2, insideExtractedOrInlinedMethod, refactorings)) {
								InlineVariableRefactoring ref = new InlineVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
								addSubExpressionMappingsForInline(initializer, prefixAfter, ref, replacement);
								processInlineVariableRefactoring(ref, refactorings);
								if(identical(classDiff)) {
									identicalWithInlinedVariable = true;
								}
								return;
							}
						}
					}
					else if(initializer != null && initializer.toString().equals(after)) {
						InlineVariableRefactoring ref = new InlineVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
						addSubExpressionMappingsForInline(initializer, after, ref, replacement);
						processInlineVariableRefactoring(ref, refactorings);
						if(identical(classDiff)) {
							identicalWithInlinedVariable = true;
						}
						return;
					}
				}
				else if(before.startsWith("()" + LANG1.LAMBDA_ARROW + variableName + ".")) {
					int extraLength = "()".length() + LANG1.LAMBDA_ARROW.length();
					String suffixBefore = before.substring(extraLength + variableName.length(), before.length());
					if(after.endsWith(suffixBefore) || after.contains(suffixBefore)) {
						String prefixAfter = after.substring(0, after.indexOf(suffixBefore));
						if(prefixAfter.startsWith("()" + LANG2.LAMBDA_ARROW)) {
							prefixAfter = prefixAfter.substring(extraLength);
						}
						if(initializer != null) {
							if(initializer.toString().equals(prefixAfter)) {
								InlineVariableRefactoring ref = new InlineVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
								addSubExpressionMappingsForInline(initializer, prefixAfter, ref, replacement);
								processInlineVariableRefactoring(ref, refactorings);
								if(identical(classDiff)) {
									identicalWithInlinedVariable = true;
								}
								return;
							}
						}
					}
				}
				if(variableName.equals(before) && initializer != null) {
					if(initializer.toString().equals(after) ||
							initializer.toString().equals(LANG1.THIS_DOT + after) ||
							nonNullAssertionMatch(initializer, after, LANG1) ||
							(LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN) && kotlinPropertyAccesses(initializer).equals(after)) ||
							overlappingExtractVariable(initializer, after, nonMappedLeavesT2, insideExtractedOrInlinedMethod, refactorings) ||
							initializer.toString().equals("(" + declaration.getType() + ")" + after) ||
							ternaryMatch(initializer, after) ||
							matchWithEnclosingRenames(initializer.getString(), after, enclosingRenames(this, currentMappings)) ||
							callChainMatch(initializer, after) ||
							fieldAccessReplacedWithGetter(initializer, after) ||
							infixOperandMatch(initializer, after) ||
							wrappedAsArgument(initializer, after) ||
							stringConcatMatch(initializer, after) ||
							diamondClassInstanceCreationMatch(initializer, after) ||
							reservedTokenMatch(initializer, replacement, after) ||
							classInstanceCreationToCreationReference(initializer, after) ||
							anonymousWithMethodSignatureChange(initializer, after, classDiff)) {
						InlineVariableRefactoring ref = new InlineVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
						addSubExpressionMappingsForInline(initializer, after, ref, replacement);
						if(infixOperandMatch(initializer, after)) {
							List<LeafExpression> infixExpressions = initializer.getInfixExpressions();
							for(LeafExpression infixExpression : infixExpressions) {
								if(infixExpression.getString().contains(LANG1.STRING_CONCATENATION)) {
									List<String> operands = Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(infixExpression.getString()));
									for(String operand : operands) {
										List<LeafExpression> leafExpressions1 = initializer.findExpression(operand);
										List<LeafExpression> leafExpressions2 = fragment2.findExpression(operand);
										if(leafExpressions1.size() == leafExpressions2.size()) {
											for(int i=0; i<leafExpressions1.size(); i++) {
												LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(i), leafExpressions2.get(i), operation1, operation2);
												ref.addSubExpressionMapping(leafMapping);
											}
										}
									}
								}
							}
						}
						else if(stringConcatMatch(initializer, after)) {
							if(initializer.getString().contains(LANG1.STRING_CONCATENATION) && !after.contains(LANG1.STRING_CONCATENATION)) {
								List<String> operands = Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(initializer.getString()));
								List<LeafMapping> leafMappings = new ArrayList<LeafMapping>();
								StringBuilder concatenated = new StringBuilder();
								for(String operand : operands) {
									List<LeafExpression> leafExpressions1 = initializer.findExpression(operand);
									List<LeafExpression> leafExpressions2 = fragment2.findExpression(after);
									if(leafExpressions1.size() == leafExpressions2.size() && leafExpressions1.size() == 1) {
										LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(0), leafExpressions2.get(0), operation1, operation2);
										leafMappings.add(leafMapping);
									}
									if(operand.startsWith("\"") && operand.endsWith("\"")) {
										concatenated.append(operand.substring(1, operand.length()-1));
									}
									else {
										concatenated.append(operand);
									}
								}
								if(after.contains(concatenated)) {
									for(LeafMapping leafMapping : leafMappings) {
										ref.addSubExpressionMapping(leafMapping);
									}
								}
							}
						}
						processInlineVariableRefactoring(ref, refactorings);
						if(identical(classDiff)) {
							identicalWithInlinedVariable = true;
						}
						return;
					}
				}
				if(before.startsWith(LANG1.RETURN_SPACE) && before.endsWith(LANG1.STATEMENT_TERMINATION)) {
					before = before.substring(LANG1.RETURN_SPACE.length(), before.length()-LANG1.STATEMENT_TERMINATION.length());
				}
				if(after.contains(before) && initializer != null && fragment2.getPatternInstanceofExpressions().size() > 0) {
					for(LeafExpression expression2 : fragment2.getPatternInstanceofExpressions()) {
						if(expression2.getString().endsWith(" " + variableName)) {
							InlineVariableRefactoring ref = new InlineVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
							LeafMapping leafMapping = new LeafMapping(initializer, expression2, operation1, operation2);
							ref.addSubExpressionMapping(leafMapping);
							processInlineVariableRefactoring(ref, refactorings);
							//if(identical()) {
								identicalWithInlinedVariable = true;
							//}
							return;
						}
					}
				}
			}
			if(classDiff != null && getFragment1().getVariableDeclarations().size() > 0 && initializer != null && getFragment1().getVariableDeclarations().toString().equals(getFragment2().getVariableDeclarations().toString())) {
				VariableDeclaration variableDeclaration2 = getFragment2().getVariableDeclarations().get(0);
				if(variableDeclaration2.getInitializer() != null && variableDeclaration2.getInitializer().toString().contains(initializer.toString())) {
					boolean callToAddedOperation = false;
					boolean callToDeletedOperation = false;
					AbstractCall invocationCoveringTheEntireStatement1 = getFragment1().invocationCoveringEntireFragment();
					if(invocationCoveringTheEntireStatement1 != null) {
						callToDeletedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement1, classDiff.getRemovedOperations(), operation1) != null;
					}
					AbstractCall invocationCoveringTheEntireStatement2 = getFragment2().invocationCoveringEntireFragment();
					if(invocationCoveringTheEntireStatement2 != null) {
						callToAddedOperation = classDiff.matchesOperation(invocationCoveringTheEntireStatement2, classDiff.getAddedOperations(), operation2) != null;
					}
					boolean equalInvocations = invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null &&
							(invocationCoveringTheEntireStatement1.equals(invocationCoveringTheEntireStatement2) || containsOnlyReplacement(ReplacementType.METHOD_INVOCATION_NAME));
					if(callToAddedOperation != callToDeletedOperation && !equalInvocations) {
						InlineVariableRefactoring ref = new InlineVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
						List<LeafExpression> subExpressions = getFragment2().findExpression(initializer.toString());
						for(LeafExpression subExpression : subExpressions) {
							LeafMapping leafMapping = new LeafMapping(initializer, subExpression, operation1, operation2);
							ref.addSubExpressionMapping(leafMapping);
						}
						processInlineVariableRefactoring(ref, refactorings);
						return;
					}
				}
			}
		}
		String argumentizedString = getArgumentizedString(statement);
		if(argumentizedString.contains(LANG1.ASSIGNMENT) && !getFragment2().getString().equals(LANG1.THIS_DOT + statement.getString()) && (statement.getLocationInfo().before(fragment1.getLocationInfo()) || fragment1.getLocationInfo().getCodeElementType().equals(CodeElementType.DO_STATEMENT))) {
			String beforeAssignment = argumentizedString.substring(0, argumentizedString.indexOf(LANG1.ASSIGNMENT));
			String[] tokens = beforeAssignment.split("\\s");
			String variable = tokens[tokens.length-1];
			String initializer = null;
			if(argumentizedString.endsWith(LANG1.STATEMENT_TERMINATION)) {
				initializer = argumentizedString.substring(argumentizedString.indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length(), argumentizedString.length()-LANG1.STATEMENT_TERMINATION.length());
			}
			else {
				initializer = argumentizedString.substring(argumentizedString.indexOf(LANG1.ASSIGNMENT) + LANG1.ASSIGNMENT.length(), argumentizedString.length());
			}
			AbstractCall initializerCall = null;
			for(AbstractCall call : statement.getMethodInvocations()) {
				if(initializer.equals(call.actualString())) {
					initializerCall = call;
					break;
				}
			}
			for(AbstractCall call : statement.getCreations()) {
				if(initializer.equals(call.actualString())) {
					initializerCall = call;
					break;
				}
			}
			for(Replacement replacement : getReplacements()) {
				boolean creationMatch = false;
				if(replacement.getAfter().startsWith("new ") && initializerCall != null && initializerCall instanceof ObjectCreation && statement.getVariableDeclarations().isEmpty() &&
						!replacement.getType().equals(ReplacementType.CLASS_INSTANCE_CREATION) && !replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_CLASS_INSTANCE_CREATION)) {
					ObjectCreation creation = (ObjectCreation)initializerCall;
					if(replacement.getAfter().startsWith("new " + creation.getType())) {
						if(replacement instanceof VariableReplacementWithMethodInvocation) {
							VariableReplacementWithMethodInvocation r = (VariableReplacementWithMethodInvocation)replacement;
							if(r.getInvokedOperation() instanceof ObjectCreation) {
								creationMatch = true;
							}
						}
						else {
							creationMatch = true;
						}
					}
				}
				if(variable.endsWith(replacement.getBefore()) && (initializer.equals(replacement.getAfter()) ||
						initializer.contains(": " + replacement.getAfter()) || initializer.contains("? " + replacement.getAfter()) || creationMatch)) {
					List<VariableDeclaration> variableDeclarations = operation1.getVariableDeclarationsInScope(fragment1.getLocationInfo());
					for(VariableDeclaration declaration : variableDeclarations) {
						if(declaration.getVariableName().equals(variable)) {
							InlineVariableRefactoring ref = new InlineVariableRefactoring(declaration, operation1, operation2, insideExtractedOrInlinedMethod);
							List<LeafExpression> subExpressions = getFragment2().findExpression(replacement.getAfter());
							for(LeafExpression subExpression : subExpressions) {
								List<LeafExpression> initializerSubExpressions = statement.findExpression(initializer);
								if(initializerSubExpressions.size() > 0) {
									LeafMapping leafMapping = new LeafMapping(initializerSubExpressions.get(0), subExpression, operation1, operation2);
									ref.addSubExpressionMapping(leafMapping);
								}
							}
							processInlineVariableRefactoring(ref, refactorings);
							if(identical(classDiff)) {
								identicalWithInlinedVariable = true;
							}
							return;
						}
					}
				}
			}
		}
	}

	private void addSubExpressionMappingsForInline(AbstractExpression initializer, String after,
			InlineVariableRefactoring ref, Replacement replacement) {
		boolean foundInLambdaMapper = false;
		for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
			for(AbstractCodeMapping mapping : lambdaMapper.getMappings()) {
				if(mapping.getReplacements().contains(replacement)) {
					List<LeafExpression> subExpressions = findExpression(mapping.getFragment2(), after, replacement);
					for(LeafExpression subExpression : subExpressions) {
						LeafMapping leafMapping = new LeafMapping(initializer, subExpression, operation1, operation2);
						ref.addSubExpressionMapping(leafMapping);
					}
					foundInLambdaMapper = true;
				}
			}
		}
		if(!foundInLambdaMapper) {
			List<LeafExpression> subExpressions = findExpression(getFragment2(), after, replacement);
			if(subExpressions.isEmpty() && LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN)) {
				if(initializer.getString().contains(".")) {
					String temp = new String(initializer.getString());
					temp = temp.replaceFirst("\\.", "!!\\.");
					subExpressions = getFragment2().findExpression(temp);
				}
				if(subExpressions.isEmpty()) {
					List<AbstractCall> methodInvocations1 = initializer.getMethodInvocations();
					List<AbstractCall> methodInvocations2 = getFragment2().getMethodInvocations();
					String temp = new String(initializer.getString());
					for(AbstractCall call : methodInvocations1) {
						if(initializer.getString().contains(call.toString()) && call.arguments().size() == 0 && !methodInvocations2.contains(call)) {
							String fieldName = call.getName();
							if(call.getName().startsWith("get") && call.getName().length() > "get".length()) {
								fieldName = call.getName().substring(3, call.getName().length());
								fieldName = Character.toLowerCase(fieldName.charAt(0)) + fieldName.substring(1, fieldName.length());
							}
							temp = ReplacementUtil.performReplacement(temp, call.getName() + "()", fieldName);
						}
					}
					subExpressions = getFragment2().findExpression(temp);
				}
			}
			for(LeafExpression subExpression : subExpressions) {
				LeafMapping leafMapping = new LeafMapping(initializer, subExpression, operation1, operation2);
				ref.addSubExpressionMapping(leafMapping);
			}
		}
	}

	//the expression replaced with the variable became the initializer of the variable, i.e., g(a, c) -> g(a, c, True) for x = g(a, c, True) in return x, y
	private boolean replacedWithInitializer(String expression, String initializer) {
		for(Replacement r : replacements) {
			if(r.getBefore().equals(expression) && r.getAfter().equals(initializer)) {
				return true;
			}
		}
		return false;
	}

	private boolean identical(UMLAbstractClassDiff classDiff) {
		//a JSX element replacement hides any number of differences, i.e., <View><ActivityIndicator/></View> -> <View style={cardStyle}>...</View>,
		//even when the then or else expression of the extracted cardStyle = [styles.card, isDark ? styles.cardDark : styles.cardLight] is found in the statement
		if(getReplacements().stream().anyMatch(r -> r.getType().equals(ReplacementType.JSX_ELEMENT))) {
			return false;
		}
		if((getReplacements().size() == 1 || getNonOverlappingReplacements().size() == 1) && fragment1.getVariableDeclarations().size() == fragment2.getVariableDeclarations().size()) {
			return true;
		}
		if(fragment1.getVariableDeclarations().size() == fragment2.getVariableDeclarations().size() && fragment2.getTernaryOperatorExpressions().size() > 0) {
			TernaryOperatorExpression ternary = fragment2.getTernaryOperatorExpressions().get(0);
			AbstractExpression thenExpression = ternary.getThenExpression();
			AbstractCodeFragment elseExpression = ternary.getElseExpression();
			String temp = new String(fragment1.getString());
			if(replacements.size() > 0) {
				Replacement r = replacements.iterator().next();
				for(Refactoring ref : refactorings) {
					if(ref instanceof ExtractVariableRefactoring) {
						ExtractVariableRefactoring extract = (ExtractVariableRefactoring)ref;
						if(extract.getVariableDeclaration().getInitializer() != null &&
								extract.getVariableDeclaration().getInitializer().getString().equals(r.getBefore())) {
							temp = ReplacementUtil.performReplacement(temp, r.getBefore(), r.getAfter());
							if(temp.endsWith(elseExpression.getString() + LANG1.STATEMENT_TERMINATION)) {
								return true;
							}
							if(temp.endsWith(thenExpression.getString() + LANG1.STATEMENT_TERMINATION)) {
								return true;
							}
						}
					}
				}
			}
		}
		int stringLiteralReplacents = 0;
		for(Replacement r : replacements) {
			if((r.getBefore().startsWith("\"") && r.getBefore().endsWith("\"")) || (r.getAfter().startsWith("\"") && r.getAfter().endsWith("\""))) {
				stringLiteralReplacents++;
			}
		}
		if(stringLiteralReplacents == replacements.size()) {
			return true;
		}
		if(refactorings.size() > 1) {
			String temp = new String(fragment1.getString());
			for(Refactoring ref : refactorings) {
				if(ref instanceof InlineVariableRefactoring) {
					InlineVariableRefactoring inline = (InlineVariableRefactoring)ref;
					for(Replacement r : replacements) {
						if(inline.getVariableDeclaration().getInitializer() != null &&
								inline.getVariableDeclaration().getInitializer().getString().equals(r.getAfter())) {
							if(r.getBefore().equals(inline.getVariableDeclaration().getVariableName())) {
								temp = ReplacementUtil.performReplacement(temp, inline.getVariableDeclaration().getVariableName(), r.getAfter());
							}
							else {
								temp = ReplacementUtil.performReplacement(temp, inline.getVariableDeclaration().getVariableName(), r.getBefore());
							}
						}
					}
				}
				if(ref instanceof ExtractVariableRefactoring extract) {
					for(Replacement r : replacements) {
						if(extract.getVariableDeclaration().getInitializer() != null &&
								(extract.getVariableDeclaration().getInitializer().getString().equals(r.getBefore()) ||
										replacedWithInitializer(r.getBefore(), extract.getVariableDeclaration().getInitializer().getString()))) {
							if(r.getAfter().equals(extract.getVariableDeclaration().getVariableName())) {
								temp = ReplacementUtil.performReplacement(temp, r.getBefore(), extract.getVariableDeclaration().getVariableName());
							}
						}
					}
				}
			}
			if(temp.equals(fragment2.getString())) {
				return true;
			}
		}
		if(refactorings.size() == 1) {
			Refactoring ref = refactorings.iterator().next();
			if(ref instanceof ExtractVariableRefactoring) {
				ExtractVariableRefactoring extract = (ExtractVariableRefactoring)ref;
				AbstractExpression initializer = extract.getVariableDeclaration().getInitializer();
				if(initializer != null && initializer.getTernaryOperatorExpressions().size() > 0) {
					TernaryOperatorExpression ternary = initializer.getTernaryOperatorExpressions().get(0);
					AbstractExpression thenExpression = ternary.getThenExpression();
					AbstractCodeFragment elseExpression = ternary.getElseExpression();
					if(fragment1.findExpression(thenExpression.getString()).size() > 0 ||
							fragment1.findExpression(elseExpression.getString()).size() > 0) {
						return true;
					}
				}
				else if(initializer != null && initializer.comprehensionCoveringEntireFragment() != null) {
					return true;
				}
				else if(initializer != null && initializer.getLambdas().size() > 0) {
					boolean methodReference = false;
					if(initializer.getLambdas().size() == 1 && initializer.getLambdas().get(0).getLocationInfo().getCodeElementType().equals(CodeElementType.METHOD_REFERENCE)) {
						methodReference = true;
					}
					if(!methodReference) {
						return true;
					}
				}
			}
		}
		if(getReplacements().size() == 2 && (fragment1.getVariableDeclarations().size() == fragment2.getVariableDeclarations().size() || fragment1.getTernaryOperatorExpressions().size() > 0 || fragment2.getTernaryOperatorExpressions().size() > 0)) {
			boolean listToArrayConversion = false;
			boolean identicalCallWithExtraArguments = false;
			boolean thisDotAdded = false;
			for(Replacement r : replacements) {
				if(r instanceof VariableReplacementWithMethodInvocation) {
					VariableReplacementWithMethodInvocation replacement = (VariableReplacementWithMethodInvocation)r;
					AbstractCall call = replacement.getInvokedOperation();
					if(call.getName().equals("toArray") && call.getExpression() != null) {
						if(replacement.getDirection().equals(Direction.VARIABLE_TO_INVOCATION) && call.getExpression().equals(r.getBefore())) {
							listToArrayConversion = true;
						}
						else if(replacement.getDirection().equals(Direction.INVOCATION_TO_VARIABLE) && call.getExpression().equals(r.getAfter())) {
							listToArrayConversion = true;
						}
					}
				}
				else if(r instanceof MethodInvocationReplacement) {
					MethodInvocationReplacement replacement = (MethodInvocationReplacement)r;
					AbstractCall before = replacement.getInvokedOperationBefore();
					AbstractCall after = replacement.getInvokedOperationAfter();
					if(before.identicalName(after)) {
						identicalCallWithExtraArguments = true;
					}
				}
				else if(r.getBefore().equals(LANG1.THIS_DOT + r.getAfter()) || r.getAfter().equals(LANG2.THIS_DOT + r.getBefore())) {
					thisDotAdded = true;
				}
				if(classDiff != null) {
					for(UMLAttribute attribute : classDiff.getNextClass().getAttributes()) {
						if(r.getAfter().equals(attribute.getName()) && attribute.getVariableDeclaration().getInitializer() != null &&
								attribute.getVariableDeclaration().getInitializer().getString().equals(r.getBefore())) {
							return true;
						}
					}
				}
			}
			if(listToArrayConversion || identicalCallWithExtraArguments || thisDotAdded) {
				return true;
			}
		}
		return false;
	}

	private boolean wrappedAsArgument(AbstractExpression initializer, String replacedExpression) {
		int replacementCount = 0;
		for(Replacement r : replacements) {
			if(r.getBefore().equals(replacedExpression) || r.getAfter().equals(replacedExpression)) {
				replacementCount++;
			}
		}
		if(replacementCount > 2) {
			return false;
		}
		AbstractCall invocation = initializer.invocationCoveringEntireFragment();
		if(invocation != null) {
			if(invocation.arguments().contains(replacedExpression)) {
				return true;
			}
			String expression = invocation.getExpression();
			if(expression != null && (expression.equals(replacedExpression) || ReplacementUtil.contains(expression, replacedExpression))) {
				boolean subExpressionIsCallToSameMethod = false;
				if(invocation instanceof OperationInvocation) {
					String subExpression = ((OperationInvocation)invocation).subExpressionIsCallToSameMethod();
					if(subExpression != null && ReplacementUtil.contains(subExpression, replacedExpression)) {
						subExpressionIsCallToSameMethod = true;
					}
				}
				if(!subExpressionIsCallToSameMethod && !ReplacementUtil.contains(expression, replacedExpression + "()")) {
					return true;
				}
			}
		}
		AbstractCall creation = initializer.creationCoveringEntireFragment();
		if(creation != null) {
			if(creation.arguments().contains(replacedExpression)) {
				return true;
			}
			if(replacedExpression.startsWith("new " + creation.getName()) && replacedExpression.endsWith(")")) {
				if(creation.arguments().size() > 0) {
					List<String> literals1 = new ArrayList<>();
					for(String arg : creation.arguments()) {
						if(arg.startsWith("\"") && arg.endsWith("\"")) {
							literals1.add(arg.substring(1, arg.length()-1));
						}
					}
					String arguments = replacedExpression.substring(replacedExpression.indexOf("(")+1, replacedExpression.indexOf(")"));
					List<String> literals2 = new ArrayList<>();
					if(arguments.startsWith("\"") && arguments.endsWith("\"")) {
						literals2.add(arguments.substring(1, arguments.length()-1));
					}
					if(literals2.isEmpty()) {
						arguments = replacedExpression.substring(replacedExpression.indexOf("(")+1, replacedExpression.lastIndexOf(")"));
						if(arguments.startsWith("\"") && arguments.endsWith("\"")) {
							literals2.add(arguments.substring(1, arguments.length()-1));
						}
					}
					if(literals1.size() == literals2.size() && literals1.size() > 0) {
						int matchCount = 0;
						for(int i=0; i<literals1.size(); i++) {
							String s1 = literals1.get(i);
							String s2 = literals2.get(i);
							List<String> words1 = List.of(s1.split("\\s+"));
							List<String> words2 = List.of(s2.split("\\s+"));
							for(String word : words1) {
								if(words2.contains(word)) {
									matchCount++;
									break;
								}
							}
						}
						if(matchCount == 0) {
							return false;
						}
					}
				}
				return true;
			}
		}
		return false;
	}

	//the old code with the variable renames of the enclosing mappings applied is the new code, i.e., subarray[j] -> searchbuffer[l] with j -> l, subarray -> searchbuffer,
	//for an inlined initializer and the expression replacing the variable, or for the expression replaced by the variable and an extracted initializer
	private static boolean matchWithEnclosingRenames(String oldCode, String newCode, Set<Replacement> enclosingRenames) {
		String temp = oldCode;
		boolean renamed = false;
		for(Replacement rename : enclosingRenames) {
			if(ReplacementUtil.contains(temp, rename.getBefore())) {
				temp = ReplacementUtil.performReplacement(temp, rename.getBefore(), rename.getAfter());
				renamed = true;
			}
		}
		return renamed && temp.equals(newCode);
	}

	//the variable renames of the composite mappings enclosing the given mapping
	public static Set<Replacement> enclosingRenames(AbstractCodeMapping mapping, Set<AbstractCodeMapping> mappings) {
		Set<Replacement> renames = new LinkedHashSet<>();
		for(AbstractCodeMapping enclosing : mappings) {
			if(enclosing != mapping && enclosing instanceof CompositeStatementObjectMapping &&
					enclosing.getFragment1().getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) &&
					enclosing.getFragment2().getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
				for(Replacement r : enclosing.getReplacements()) {
					if(r.getType().equals(ReplacementType.VARIABLE_NAME)) {
						renames.add(r);
					}
				}
			}
		}
		return renames;
	}

	private boolean infixOperandMatch(AbstractExpression initializer, String replacedExpression) {
		List<LeafExpression> infixExpressions = initializer.getInfixExpressions();
		for(LeafExpression infixExpression : infixExpressions) {
			String infix = infixExpression.getString();
			if(infix.startsWith(replacedExpression) || infix.endsWith(replacedExpression)) {
				return true;
			}
			String[] tokens = infix.split("\s");
			int count = 0;
			for(String token : tokens) {
				if(replacedExpression.contains(token)) {
					count++;
				}
			}
			if(tokens.length == count) {
				return true;
			}
		}
		return false;
	}

	//the Java initializer with its getter calls migrated to Kotlin property accesses, i.e., connection.getInputStream() -> connection.inputStream
	private String kotlinPropertyAccesses(AbstractExpression initializer) {
		List<AbstractCall> methodInvocations1 = initializer.getMethodInvocations();
		List<AbstractCall> methodInvocations2 = getFragment2().getMethodInvocations();
		String temp = new String(initializer.getString());
		for(AbstractCall call : methodInvocations1) {
			if(initializer.getString().contains(call.toString()) && call.arguments().size() == 0 && !methodInvocations2.contains(call)) {
				String fieldName = call.getName();
				if(call.getName().startsWith("get") && call.getName().length() > "get".length()) {
					fieldName = call.getName().substring(3, call.getName().length());
					fieldName = Character.toLowerCase(fieldName.charAt(0)) + fieldName.substring(1, fieldName.length());
				}
				temp = ReplacementUtil.performReplacement(temp, call.getName() + "()", fieldName);
			}
		}
		return temp;
	}

	//the object whose field is accessed or method is called, i.e., self.damage_tracker of self.damage_tracker.shape_damage(self.size), and self of self.damage_rects
	private static String receiver(String access) {
		int arguments = access.indexOf("(", access.indexOf("."));
		String name = arguments != -1 ? access.substring(0, arguments) : access;
		return name.substring(0, name.lastIndexOf("."));
	}

	private boolean fieldAccessReplacedWithGetter(AbstractExpression initializer, String replacedExpression) {
		String[] tokens1 = LeafType.splitCamelCase(initializer.getString());
		String[] tokens2 = LeafType.splitCamelCase(replacedExpression);
		if(tokens1.length == tokens2.length) {
			int matchingTokens = 0;
			for(int i=0; i<tokens1.length; i++) {
				String token1 = tokens1[i];
				String token2 = tokens2[i];
				if(token1.equals(token2)) {
					matchingTokens++;
				}
				else if(token1.contains(".") && token2.contains(".") && !(token1.contains("(") && token2.contains("("))) {
					if(receiver(token1).equals(receiver(token2))) {
						matchingTokens++;
					}
				}
				else if(token1.endsWith("()")) {
					String prefix1 = token1.substring(0, token1.length()-2);
					if(prefix1.equals(token2)) {
						matchingTokens++;
					}
				}
				else if(token2.endsWith("()")) {
					String prefix2 = token2.substring(0, token2.length()-2);
					if(prefix2.equals(token1)) {
						matchingTokens++;
					}
				}
			}
			if(matchingTokens == tokens1.length) {
				return true;
			}
		}
		return false;
	}

	private boolean callChainMatch(AbstractExpression initializer, String replacedExpression) {
		if(initializer.getString().contains(".") && replacedExpression.contains(".") && !containsAnonymousClass(replacedExpression)) {
			List<String> tokens1 = List.of(initializer.getString().split("\\."));
			List<String> tokens2 = List.of(replacedExpression.split("\\."));
			if(tokens1.size() > 1 && tokens2.size() > 1) {
				Set<String> intersection = new LinkedHashSet<>(tokens1);
				intersection.retainAll(tokens2);
				if(intersection.size() == 1 && intersection.iterator().next().equals(tokens1.get(0))) {
					return false;
				}
				if(intersection.size() == 1 && (intersection.iterator().next().equals(LANG1.THIS) || intersection.iterator().next().equals(LANG2.THIS))) {
					return false;
				}
				//the class literals of different types have only the keyword in common, i.e., AClass.class.getField("dClass").getGenericType() and Integer[].class (commons-lang 84b475ae)
				if(intersection.size() == 1 && intersection.contains(Constants.CLASS_KEYWORD)) {
					return false;
				}
				int minTokens = Math.min(tokens1.size(), tokens2.size());
				if(intersection.size() > 1 && intersection.size() >= minTokens - 2) {
					return true;
				}
				if(intersection.size() >= minTokens - 1) {
					return true;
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
			if(replacedExpression.startsWith(type + LANG2.METHOD_REFERENCE + "new")) {
				return true;
			}
		}
		return false;
	}

	//the non-null assertion is erased at runtime, i.e., dynamicTable[j] -> val toEvict = dynamicTable[j]!! in Kotlin, or expr -> const x = expr! in TypeScript
	private static boolean nonNullAssertionMatch(AbstractExpression initializer, String replacedExpression, Constants lang) {
		if(lang.equals(Constants.KOTLIN)) {
			return initializer.toString().equals(replacedExpression + "!!");
		}
		if(lang.equals(Constants.TYPESCRIPT)) {
			return initializer.toString().equals(replacedExpression + "!");
		}
		return false;
	}

	//the replaced expression is the value of a branch of the composite initializing the variable, i.e., col of let name = if ok { format!("{column}_{col}") } else { col };
	private static AbstractExpression branchValue(AbstractCodeFragment statement, String replacedExpression) {
		CompositeStatementObject composite = UMLOperationBodyMapper.valueComposite(statement);
		//the replaced variable with the name of the declared one is its old version, i.e., record -> record.item of let record = if let Some(record) = arg { record } else { … }; (nushell 7b893cba)
		if(composite != null && statement.getVariableDeclaration(replacedExpression) == null) {
			for(AbstractExpression value : composite.getBranchValues()) {
				if(value.getString().strip().equals(replacedExpression)) {
					return value;
				}
			}
		}
		return null;
	}

	private boolean ternaryMatch(AbstractExpression initializer, String replacedExpression) {
		List<TernaryOperatorExpression> ternaryList = initializer.getTernaryOperatorExpressions();
		for(TernaryOperatorExpression ternary : ternaryList) {
			if(ternary.getThenExpression().toString().equals(replacedExpression) || ternary.getElseExpression().toString().equals(replacedExpression)) {
				return true;
			}
			//ignore differences in spaces within string literals
			if(ternary.getThenExpression().toString().replaceAll("\\s", "").equals(replacedExpression.replaceAll("\\s", "")) ||
					ternary.getElseExpression().toString().replaceAll("\\s", "").equals(replacedExpression.replaceAll("\\s", ""))) {
				return true;
			}
		}
		return false;
	}

	private boolean diamondClassInstanceCreationMatch(AbstractExpression initializer, String replacedExpression) {
		if(initializer.getString().startsWith("new ") && replacedExpression.startsWith("new ")) {
			if(initializer.getString().contains("<") && replacedExpression.contains("<")) {
				String type1 = initializer.getString().substring(0, initializer.getString().indexOf("<"));
				String type2 = replacedExpression.substring(0, replacedExpression.indexOf("<"));
				if(type1.equals(type2)) {
					return true;
				}
			}
		}
		if(initializer.getString().contains("Map.of(") && replacedExpression.contains("Collections.singletonMap(")) {
			String tmp = initializer.getString().replace("Map.of(", "Collections.singletonMap(");
			if(tmp.equals(replacedExpression)) {
				return true;
			}
		}
		else if(initializer.getString().contains("Collections.singletonMap(") && replacedExpression.contains("Map.of(")) {
			String tmp = initializer.getString().replace("Collections.singletonMap(", "Map.of(");
			if(tmp.equals(replacedExpression)) {
				return true;
			}
		}
		return false;
	}

	//new A(x) extracted as new B(x, y, z): all arguments of the replaced creation are kept and new ones are added
	private boolean classInstanceCreationWithAdditionalArgumentsMatch(AbstractExpression initializer, String replacedExpression) {
		AbstractCall creation1 = null;
		for(AbstractCall creation : fragment1.getCreations()) {
			if(creation.actualString().equals(replacedExpression)) {
				creation1 = creation;
				break;
			}
		}
		AbstractCall creation2 = null;
		for(AbstractCall creation : initializer.getCreations()) {
			if(creation.actualString().equals(initializer.getString())) {
				creation2 = creation;
				break;
			}
		}
		if(creation1 != null && creation2 != null) {
			List<String> arguments1 = creation1.arguments();
			List<String> arguments2 = creation2.arguments();
			if(arguments1.size() > 0 && arguments2.size() > arguments1.size() && arguments2.containsAll(arguments1)) {
				//the arguments added to the extracted creation, like for the calls in reservedTokenMatch
				this.replacements.add(new ObjectCreationReplacement(creation1.actualString(), creation2.actualString(), creation1, creation2, ReplacementType.CLASS_INSTANCE_CREATION_ARGUMENT));
				return true;
			}
		}
		return false;
	}

	private boolean stringConcatMatch(AbstractExpression initializer, String replacedExpression) {
		String s1 = initializer.getString();
		String s2 = replacedExpression;
		if(s1.contains(LANG1.STRING_CONCATENATION) && s2.contains(LANG2.STRING_CONCATENATION)) {
			Set<String> tokens1 = new LinkedHashSet<String>(Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(s1)));
			Set<String> tokens2 = new LinkedHashSet<String>(Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(s2)));
			Set<String> intersection = new LinkedHashSet<String>(tokens1);
			intersection.retainAll(tokens2);
			return intersection.size() == Math.min(tokens1.size(), tokens2.size());
		}
		else if(s1.contains(LANG1.STRING_CONCATENATION) && !s2.contains(LANG2.STRING_CONCATENATION)) {
			List<String> tokens1 = Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(s1));
			StringBuilder concatenated = new StringBuilder();
			for(int i=0; i<tokens1.size(); i++) {
				String token = tokens1.get(i);
				if(token.startsWith("\"") && token.endsWith("\"") && token.length() >= 2) {
					concatenated.append(token.substring(1, token.length()-1));
				}
				else {
					concatenated.append(token);
				}
			}
			if(s2.contains(concatenated)) {
				return true;
			}
			if(tokens1.contains(s2)) {
				return true;
			}
		}
		else if(!s1.contains(LANG1.STRING_CONCATENATION) && s2.contains(LANG2.STRING_CONCATENATION)) {
			List<String> tokens2 = Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(s2));
			StringBuilder concatenated = new StringBuilder();
			for(int i=0; i<tokens2.size(); i++) {
				String token = tokens2.get(i);
				if(token.startsWith("\"") && token.endsWith("\"") && token.length() >= 2) {
					concatenated.append(token.substring(1, token.length()-1));
				}
				else {
					concatenated.append(token);
				}
			}
			if(s1.contains(concatenated)) {
				return true;
			}
			if(tokens2.contains(s1)) {
				return true;
			}
		}
		return false;
	}

	private boolean reservedTokenMatch(AbstractExpression initializer, Replacement replacement, String replacedExpression) {
		AbstractCall initializerInvocation = initializer.invocationCoveringEntireFragment();
		AbstractCall replacementInvocation = replacement instanceof VariableReplacementWithMethodInvocation ? ((VariableReplacementWithMethodInvocation)replacement).getInvokedOperation() : null;
		boolean methodInvocationMatch = true;
		if(initializerInvocation != null && replacementInvocation != null) {
			if(!initializerInvocation.getName().equals(replacementInvocation.getName())) {
				methodInvocationMatch = false;
			}
			if(initializerInvocation.identicalName(replacementInvocation) && initializerInvocation.identicalExpression(replacementInvocation)) {
				MethodInvocationReplacement r = new MethodInvocationReplacement(replacementInvocation.actualString(), initializerInvocation.actualString(), replacementInvocation, initializerInvocation, ReplacementType.METHOD_INVOCATION_ARGUMENT);
				this.replacements.add(r);
				return true;
			}
			if(initializerInvocation.identicalExpression(replacementInvocation) && initializerInvocation.equalArguments(replacementInvocation) && !initializerInvocation.getName().equals(replacementInvocation.getName())) {
				String[] tokens1 = LeafType.splitCamelCase(initializerInvocation.getName());
				String[] tokens2 = LeafType.splitCamelCase(replacementInvocation.getName());
				Set<String> commonTokens = new LinkedHashSet<>();
				for(String token1 : tokens1) {
					for(String token2 : tokens2) {
						if(token1.equals(token2) || token1.toLowerCase().equals(token2.toLowerCase())) {
							commonTokens.add(token1);
						}
					}
				}
				if(commonTokens.size() == 1) {
					String common = commonTokens.iterator().next();
					if(common.equals("get") || common.equals("set")) {
						return false;
					}
					if(tokens1.length != tokens2.length && !replacementInvocation.getName().equals(replacement.getAfter())) {
						return false;
					}
				}
				if(commonTokens.size() > 0) {
					return true;
				}
			}
		}
		else if(initializerInvocation != null && replacementInvocation == null) {
			methodInvocationMatch = false;
		}
		else if(initializerInvocation == null && replacementInvocation != null) {
			methodInvocationMatch = false;
		}
		AbstractCall initializerCreation = initializer.creationCoveringEntireFragment();
		String replacementCreation = replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_CLASS_INSTANCE_CREATION) ? replacement.getAfter() : null;
		if(initializerCreation != null && replacementCreation != null) {
			if(replacementCreation.startsWith("new " + initializerCreation.getName())) {
				List<String> arguments = initializerCreation.arguments();
				int matchingArguments = 0;
				for(String argument : arguments) {
					if(replacementCreation.contains(argument)) {
						matchingArguments++;
					}
				}
				if(matchingArguments == arguments.size()) {
					return true;
				}
			}
		}
		String initializerReservedTokens = ReplacementUtil.keepReservedTokens(initializer.toString());
		String replacementReservedTokens = ReplacementUtil.keepReservedTokens(replacedExpression);
		return methodInvocationMatch && !initializerReservedTokens.isEmpty() && !initializerReservedTokens.equals(".") && !initializerReservedTokens.equals("[]") && !initializerReservedTokens.equals(".()") && !initializerReservedTokens.equals(" ()") && initializerReservedTokens.equals(replacementReservedTokens);
	}

	private void processInlineVariableRefactoring(InlineVariableRefactoring ref, Set<Refactoring> refactorings) {
		if(!refactorings.contains(ref)) {
			ref.addReference(this);
			refactorings.add(ref);
		}
		else {
			for(Refactoring refactoring : refactorings) {
				if(refactoring.equals(ref)) {
					InlineVariableRefactoring inlineVariableRefactoring = (InlineVariableRefactoring)refactoring;
					inlineVariableRefactoring.addReference(this);
					for(LeafMapping newLeafMapping : ref.getSubExpressionMappings()) {
						inlineVariableRefactoring.addSubExpressionMapping(newLeafMapping);
					}
					break;
				}
			}
		}
	}

	private void processExtractVariableRefactoring(ExtractVariableRefactoring ref, Set<Refactoring> refactorings) {
		if(!refactorings.contains(ref)) {
			boolean skip = false;
			for(Refactoring r : refactorings) {
				if(r instanceof ReplaceConditionalWithTernaryRefactoring ternary) {
					for(LeafMapping leafMapping : ref.getSubExpressionMappings()) {
						if(ternary.getTernaryConditional().getLocationInfo().subsumes(leafMapping.getFragment2().getLocationInfo()) &&
								operation1.variableDeclarationMap().containsKey(ref.getVariableDeclaration().getVariableName())) {
							skip = true;
							break;
						}
					}
				}
			}
			if(!skip) {
				ref.addReference(this);
				refactorings.add(ref);
			}
		}
		else {
			for(Refactoring refactoring : refactorings) {
				if(refactoring.equals(ref)) {
					ExtractVariableRefactoring extractVariableRefactoring = (ExtractVariableRefactoring)refactoring;
					extractVariableRefactoring.addReference(this);
					for(LeafMapping newLeafMapping : ref.getSubExpressionMappings()) {
						extractVariableRefactoring.addSubExpressionMapping(newLeafMapping);
					}
					break;
				}
			}
		}
	}

	private boolean overlappingExtractVariable(AbstractExpression initializer, String input, List<? extends AbstractCodeFragment> nonMappedLeavesT2,
			boolean insideExtractedOrInlinedMethod, Set<Refactoring> refactorings) {
		String output = input;
		for(Refactoring ref : refactorings) {
			if(ref instanceof ExtractVariableRefactoring) {
				ExtractVariableRefactoring extractVariable = (ExtractVariableRefactoring)ref;
				VariableDeclaration declaration = extractVariable.getVariableDeclaration();
				if(declaration.getInitializer() != null && input.contains(declaration.getInitializer().toString())) {
					output = ReplacementUtil.performReplacement(output, declaration.getInitializer().toString(), declaration.getVariableName());
				}
			}
		}
		if(initializer.toString().equals(output)) {
			return true;
		}
		String longestCommonSuffix = PrefixSuffixUtils.longestCommonSuffix(initializer.toString(), input);
		if(!longestCommonSuffix.isEmpty() && longestCommonSuffix.startsWith(".")) {
			String prefix1 = initializer.toString().substring(0, initializer.toString().indexOf(longestCommonSuffix));
			String prefix2 = input.substring(0, input.indexOf(longestCommonSuffix));
			//skip static variable prefixes
			if(prefix1.equals(prefix2) || (!prefix1.toUpperCase().equals(prefix1) && !prefix2.toUpperCase().equals(prefix2))) {
				return true;
			}
		}
		String longestCommonPrefix = PrefixSuffixUtils.longestCommonPrefix(initializer.toString(), input);
		if(!longestCommonSuffix.isEmpty() && !longestCommonPrefix.isEmpty() &&
				!longestCommonPrefix.equals(initializer.toString()) && !longestCommonPrefix.equals(input) &&
				!longestCommonSuffix.equals(initializer.toString()) && !longestCommonSuffix.equals(input) &&
				longestCommonPrefix.length() + longestCommonSuffix.length() < input.length() &&
				longestCommonPrefix.length() + longestCommonSuffix.length() < initializer.toString().length()) {
			String s1 = input.substring(longestCommonPrefix.length(), input.lastIndexOf(longestCommonSuffix));
			String s2 = initializer.toString().substring(longestCommonPrefix.length(), initializer.toString().lastIndexOf(longestCommonSuffix));
			for(AbstractCodeFragment statement : nonMappedLeavesT2) {
				VariableDeclaration variable = statement.getVariableDeclaration(s2);
				if(variable != null) {
					if(variable.getInitializer() != null && variable.getInitializer().toString().equals(s1)) {
						ExtractVariableRefactoring ref = new ExtractVariableRefactoring(variable, operation1, operation2, insideExtractedOrInlinedMethod);
						List<LeafExpression> subExpressions = getFragment1().findExpression(s1);
						for(LeafExpression subExpression : subExpressions) {
							LeafMapping leafMapping = new LeafMapping(subExpression, variable.getInitializer(), operation1, operation2);
							ref.addSubExpressionMapping(leafMapping);
						}
						processExtractVariableRefactoring(ref, refactorings);
						return true;
					}
					List<TernaryOperatorExpression> ternaryOperators = statement.getTernaryOperatorExpressions();
					for(TernaryOperatorExpression ternaryOperator : ternaryOperators) {
						if(ternaryOperator.getThenExpression().toString().equals(s1) ||
								ternaryOperator.getElseExpression().toString().equals(s1)) {
							ExtractVariableRefactoring ref = new ExtractVariableRefactoring(variable, operation1, operation2, insideExtractedOrInlinedMethod);
							List<LeafExpression> subExpressions = getFragment1().findExpression(s1);
							for(LeafExpression subExpression : subExpressions) {
								AbstractCodeFragment initializerSubExpression =
										ternaryOperator.getThenExpression().toString().equals(s1) ?
										ternaryOperator.getThenExpression() : ternaryOperator.getElseExpression();
								LeafMapping leafMapping = new LeafMapping(subExpression, initializerSubExpression, operation1, operation2);
								ref.addSubExpressionMapping(leafMapping);
							}
							processExtractVariableRefactoring(ref, refactorings);
							return true;
						}
					}
				}
			}
		}
		for(AbstractCodeFragment leaf2 : nonMappedLeavesT2) {
			List<VariableDeclaration> variableDeclarations = leaf2.getVariableDeclarations();
			if(variableDeclarations.size() == 1) {
				VariableDeclaration variableDeclaration = variableDeclarations.get(0);
				//a variable initialized with the variable it shadows does not refer to itself, i.e., let closure = eval(closure);
				if(variableDeclaration.getInitializer() != null && variableDeclaration.getInitializer() != initializer &&
						initializer.findExpression(variableDeclaration.getVariableName()).size() > 0) {
					List<LeafExpression> leafExpressions1 = getFragment1().findExpression(input);
					if(leafExpressions1.size() > 0 && variableDeclaration.getInitializer().findExpression(input).size() > 0 && !variableDeclaration.getVariableName().equals(input)) {
						ExtractVariableRefactoring ref = new ExtractVariableRefactoring(variableDeclaration, operation1, operation2, insideExtractedOrInlinedMethod);
						boolean found = false;
						for(Refactoring r : refactorings) {
							if(r instanceof ExtractVariableRefactoring) {
								ExtractVariableRefactoring old = (ExtractVariableRefactoring)r;
								if(old.getVariableDeclaration().equals(ref.getVariableDeclaration()) ||
										old.getVariableDeclaration().getVariableName().equals(ref.getVariableDeclaration().getVariableName())) {
									found = true;
								}
							}
						}
						if(!found) {
							//the variable is not between the replaced variable and the initializer, when the initializer uses the replaced variable directly, i.e.,
							//let safe_position = line.floor_char_boundary(position); let sliced_line = &line[..safe_position]; with line -> sliced_line, unlike
							//let module = InitModuleName::from_package(name); let module_name = module.as_str(); with name -> module_name
							if(isVariableReference(input, getFragment1().getVariables()) && initializer.findExpression(input).size() > 0 &&
									getFragment2().findExpression(variableDeclaration.getVariableName()).isEmpty()) {
								return true;
							}
							for(LeafExpression subExpression : leafExpressions1) {
								LeafMapping leafMapping = new LeafMapping(subExpression, variableDeclaration.getInitializer(), operation1, operation2);
								ref.addSubExpressionMapping(leafMapping);
							}
							processExtractVariableRefactoring(ref, refactorings);
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	public Set<Replacement> commonReplacements(AbstractCodeMapping other) {
		Set<Replacement> intersection = new LinkedHashSet<Replacement>(this.replacements);
		intersection.retainAll(other.replacements);
		return intersection;
	}

	public Set<Replacement> getReplacementsInvolvingMethodInvocation() {
		Set<Replacement> replacements = new LinkedHashSet<Replacement>();
		for(Replacement replacement : getReplacements()) {
			if(involvesMethodInvocation(replacement)) {
				replacements.add(replacement);
			}
		}
		return replacements;
	}

	public Pair<CompositeStatementObject, CompositeStatementObject> nestedUnderCatchBlock() {
		CompositeStatementObject parent1 = fragment1.getParent();
		CompositeStatementObject parent2 = fragment2.getParent();
		while(parent1 != null && parent2 != null) {
			if(parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
					parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
				return Pair.of(parent1, parent2);
			}
			else if(parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) &&
					parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK)) {
				return Pair.of(parent1, parent2);
			}
			parent1 = parent1.getParent();
			parent2 = parent2.getParent();
		}
		return null;
	}

	private static boolean involvesMethodInvocation(Replacement replacement) {
		return replacement instanceof MethodInvocationReplacement ||
				replacement instanceof VariableReplacementWithMethodInvocation ||
				replacement instanceof ClassInstanceCreationWithMethodInvocationReplacement ||
				replacement instanceof MethodInvocationWithClassInstanceCreationReplacement ||
				replacement.getType().equals(ReplacementType.ARGUMENT_REPLACED_WITH_RIGHT_HAND_SIDE_OF_ASSIGNMENT_EXPRESSION) ||
				replacement.getType().equals(ReplacementType.ARGUMENT_REPLACED_WITH_RETURN_EXPRESSION) ||
				replacement.getType().equals(ReplacementType.ARGUMENT_REPLACED_WITH_METHOD_INVOCATION) ||
				replacement.getType().equals(ReplacementType.METHOD_INVOCATION_REPLACED_WITH_CONDITIONAL_EXPRESSION) ||
				replacement.getType().equals(ReplacementType.METHOD_INVOCATION_REPLACED_WITH_INFIX) ||
				replacement instanceof IntersectionReplacement ||
				replacement.getType().equals(ReplacementType.ANONYMOUS_CLASS_DECLARATION) ||
				replacement.getType().equals(ReplacementType.LAMBDA_WITH_BODY_REPLACED_LAMBDA_WITH_EXPRESSION);
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((fragment1 == null) ? 0 : fragment1.hashCode());
		result = prime * result + ((fragment2 == null) ? 0 : fragment2.hashCode());
		result = prime * result + ((operation1 == null) ? 0 : operation1.hashCode());
		result = prime * result + ((operation2 == null) ? 0 : operation2.hashCode());
		return result;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		AbstractCodeMapping other = (AbstractCodeMapping) obj;
		if (fragment1 == null) {
			if (other.fragment1 != null)
				return false;
		} else if (!fragment1.equals(other.fragment1))
			return false;
		if (fragment2 == null) {
			if (other.fragment2 != null)
				return false;
		} else if (!fragment2.equals(other.fragment2))
			return false;
		if (operation1 == null) {
			if (other.operation1 != null)
				return false;
		} else if (!operation1.equals(other.operation1))
			return false;
		if (operation2 == null) {
			if (other.operation2 != null)
				return false;
		} else if (!operation2.equals(other.operation2))
			return false;
		return true;
	}
}
