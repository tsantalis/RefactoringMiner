package gr.uom.java.xmi.decomposition;

import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLInitializer;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.UMLTypeAlias;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.StreamOperation;
import gr.uom.java.xmi.LeafType;
import gr.uom.java.xmi.ListCompositeType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.ModuleContainer;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLAnnotation;

import static gr.uom.java.xmi.ModuleContainer.*;
import static gr.uom.java.xmi.decomposition.ReplacementAlgorithm.findReplacementsWithExactMatching;
import static gr.uom.java.xmi.decomposition.ReplacementAlgorithm.isStreamOperation;
import static gr.uom.java.xmi.decomposition.ReplacementAlgorithm.processLambdas;
import static gr.uom.java.xmi.decomposition.ReplacementAlgorithm.sameLoopTraversal;
import static gr.uom.java.xmi.decomposition.ReplacementUtil.isDefaultValue;
import static gr.uom.java.xmi.decomposition.StringBasedHeuristics.*;
import static gr.uom.java.xmi.diff.UMLClassBaseDiff.matchParamsWithReplacements;
import static gr.uom.java.xmi.diff.UMLClassBaseDiff.sanitizeStringLiteral;

import gr.uom.java.xmi.decomposition.replacement.CompositeReplacement;
import gr.uom.java.xmi.decomposition.replacement.IntersectionReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.ClassInstanceCreationWithMethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;
import gr.uom.java.xmi.diff.ParameterizeTestRefactoring;
import gr.uom.java.xmi.diff.UMLAnonymousClassDiff;
import gr.uom.java.xmi.diff.UMLClassBaseDiff;
import gr.uom.java.xmi.diff.AddParameterRefactoring;
import gr.uom.java.xmi.diff.AssertThrowsRefactoring;
import gr.uom.java.xmi.diff.AssertTimeoutRefactoring;
import gr.uom.java.xmi.diff.AssertionRefactoring;
import gr.uom.java.xmi.diff.CandidateAttributeRefactoring;
import gr.uom.java.xmi.diff.CandidateMergeVariableRefactoring;
import gr.uom.java.xmi.diff.CandidateSplitVariableRefactoring;
import gr.uom.java.xmi.diff.ChangeVariableTypeRefactoring;
import gr.uom.java.xmi.diff.ExtractOperationDetection;
import gr.uom.java.xmi.diff.ExtractOperationRefactoring;
import gr.uom.java.xmi.diff.AssumeRefactoring;
import gr.uom.java.xmi.diff.ExtractVariableRefactoring;
import gr.uom.java.xmi.diff.InlineOperationRefactoring;
import gr.uom.java.xmi.diff.InlineVariableRefactoring;
import gr.uom.java.xmi.diff.ReplaceConditionalWithTernaryRefactoring;
import gr.uom.java.xmi.diff.InvertConditionRefactoring;
import gr.uom.java.xmi.diff.LeafMappingProvider;
import gr.uom.java.xmi.diff.MergeCatchRefactoring;
import gr.uom.java.xmi.diff.MergeConditionalRefactoring;
import gr.uom.java.xmi.diff.MergeVariableRefactoring;
import gr.uom.java.xmi.diff.ReferenceBasedRefactoring;
import gr.uom.java.xmi.diff.RemoveParameterRefactoring;
import gr.uom.java.xmi.diff.RenameVariableRefactoring;
import gr.uom.java.xmi.diff.ReplaceAnonymousWithLambdaRefactoring;
import gr.uom.java.xmi.diff.ReplaceLoopWithPipelineRefactoring;
import gr.uom.java.xmi.diff.SplitConditionalRefactoring;
import gr.uom.java.xmi.diff.SplitVariableRefactoring;
import gr.uom.java.xmi.diff.StringDistance;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLClassMoveDiff;
import gr.uom.java.xmi.diff.UMLAttributeDiff;
import gr.uom.java.xmi.diff.UMLCommentListDiff;
import gr.uom.java.xmi.diff.UMLDocumentationDiffProvider;
import gr.uom.java.xmi.diff.UMLImportListDiff;
import gr.uom.java.xmi.diff.UMLJavadocDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;
import gr.uom.java.xmi.diff.UMLOperationDiff;
import gr.uom.java.xmi.diff.UMLParameterDiff;

import java.util.AbstractList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringMinerTimedOutException;
import org.refactoringminer.api.RefactoringType;
import org.refactoringminer.util.PathFileUtils;
import org.refactoringminer.util.PrefixSuffixUtils;

public class UMLOperationBodyMapper implements Comparable<UMLOperationBodyMapper>, UMLDocumentationDiffProvider {
	private VariableDeclarationContainer container1;
	private VariableDeclarationContainer container2;
	private List<String> parameterNameList1;
	private List<String> parameterNameList2;
	private Set<AbstractCodeMapping> mappings;
	private List<AbstractCodeFragment> nonMappedLeavesT1;
	private List<AbstractCodeFragment> nonMappedLeavesT2;
	private List<CompositeStatementObject> nonMappedInnerNodesT1;
	private List<CompositeStatementObject> nonMappedInnerNodesT2;
	private Set<AbstractCodeFragment> mappedFragmentsT1 = new HashSet<AbstractCodeFragment>();
	private Set<AbstractCodeFragment> mappedFragmentsT2 = new HashSet<AbstractCodeFragment>();
	private Set<Refactoring> refactorings = new LinkedHashSet<Refactoring>();
	Set<Pair<VariableDeclaration, VariableDeclaration>> matchedVariables = new LinkedHashSet<>();
	private Set<CandidateAttributeRefactoring> candidateAttributeRenames = new LinkedHashSet<CandidateAttributeRefactoring>();
	private Set<CandidateMergeVariableRefactoring> candidateAttributeMerges = new LinkedHashSet<CandidateMergeVariableRefactoring>();
	private Set<CandidateSplitVariableRefactoring> candidateAttributeSplits = new LinkedHashSet<CandidateSplitVariableRefactoring>();
	private Set<UMLAnonymousClassDiff> anonymousClassDiffs = new LinkedHashSet<UMLAnonymousClassDiff>();
	//anonymous classes without operations matched while evaluating a statement pair, which are diffs only if the statement pair is mapped
	private List<PendingAnonymousClassDiff> pendingAnonymousClassDiffs = new ArrayList<PendingAnonymousClassDiff>();
	private record PendingAnonymousClassDiff(UMLAnonymousClassDiff anonymousClassDiff, AbstractCodeFragment statement1, AbstractCodeFragment statement2) {}
	private Set<UMLOperationBodyMapper> childMappers = new LinkedHashSet<UMLOperationBodyMapper>();
	private UMLOperationBodyMapper parentMapper;
	private Argumentization argumentization = new Argumentization(null);
	private UMLOperationDiff operationSignatureDiff;
	private UMLAbstractClassDiff classDiff;
	private UMLModelDiff modelDiff;
	private VariableDeclarationContainer callSiteOperation;
	private Map<AbstractCodeFragment, VariableDeclarationContainer> codeFragmentOperationMap1 = new LinkedHashMap<AbstractCodeFragment, VariableDeclarationContainer>();
	Map<AbstractCodeFragment, VariableDeclarationContainer> codeFragmentOperationMap2 = new LinkedHashMap<AbstractCodeFragment, VariableDeclarationContainer>();
	private Set<VariableDeclaration> removedVariables;
	private Set<VariableDeclaration> addedVariables;
	private Set<Pair<VariableDeclaration, VariableDeclaration>> movedVariables;
	private int callsToExtractedMethod = 0;
	private int callsToInlinedMethod = 0;
	private List<Set<AbstractCodeMapping>> internalParameterizeTestMultiMappings = new ArrayList<Set<AbstractCodeMapping>>();
	private boolean nested;
	private boolean lambdaBodyMapper;
	//the mappers of test suites and of the tests in them do not diff the objects holding data (object literals, dictionaries)
	private boolean skipDataObjectDiffs;
	//the mappers of the callbacks of matched test suites describe('...', () => {...}) and tests it('...', () => {...})
	private boolean testCallbackMapper;
	//the mappers of the functions declared in the callbacks of matched test suites and tests, i.e., function Parent() {...} in it('...', () => {...})
	private List<UMLOperationBodyMapper> nestedOperationMappers = List.of();
	private List<gr.uom.java.xmi.diff.UMLClassDiff> nestedClassDiffs = List.of();
	//the type aliases declared in the matched functions or test callbacks, i.e., type Step = ... declared in a TypeScript function
	private gr.uom.java.xmi.diff.UMLTypeAliasListDiff typeAliasListDiff;
	private boolean identicalLambdaBodyMapper;
	private boolean moveCode;
	private Map<String, String> renamedParameters;
	private boolean anonymousCollapse;
	//the statements containing the lambdas expanded in the body, keyed by the root composite of the lambda body
	private Map<CompositeStatementObject, AbstractCodeFragment> expandedLambdaOwners = new LinkedHashMap<CompositeStatementObject, AbstractCodeFragment>();
	private transient AdvancedAssertionMigrationMatcher advancedAssertionMigrationMatcher;
	private AbstractCall operationInvocation;
	private Map<String, String> parameterToArgumentMap1;
	private Map<String, String> parameterToArgumentMap2;
	private Set<CompositeStatementObjectMapping> ifBecomingElseIf = new HashSet<>();
	private Set<CompositeStatementObjectMapping> ifAddingElseIf = new HashSet<>();
	private Map<UMLOperation, Set<AbstractCodeFragment>> extractedStatements = new LinkedHashMap<>();
	private List<AbstractCall> invocationsInSourceOperationAfterExtraction;
	private Optional<UMLJavadocDiff> javadocDiff = Optional.empty();
	private UMLCommentListDiff commentListDiff;
	private Set<Pair<AbstractCodeFragment, UMLComment>> commentedCode = new LinkedHashSet<>();
	private Set<Pair<UMLComment, AbstractCodeFragment>> unCommentedCode = new LinkedHashSet<>();
	//the statements of container1 commented out in container2, and the reverse, computed when they are first needed
	private CommentedOutStatements commentedOutStatements1;
	private CommentedOutStatements commentedOutStatements2;
	private StatementCopies statementCopies1;
	private StatementCopies statementCopies2;
	private UMLImportListDiff importListDiff;
	public final Constants LANG1;
	public final Constants LANG2;
	
	public List<AbstractCall> getInvocationsInSourceOperationAfterExtraction() {
		if(invocationsInSourceOperationAfterExtraction == null) {
			this.invocationsInSourceOperationAfterExtraction = ExtractOperationDetection.getInvocationsInSourceOperationAfterExtraction(this);
		}
		return invocationsInSourceOperationAfterExtraction;
	}

	private AdvancedAssertionMigrationMatcher advancedAssertionMigrationMatcher() {
		if(advancedAssertionMigrationMatcher == null) {
			advancedAssertionMigrationMatcher = new AdvancedAssertionMigrationMatcher(this);
		}
		return advancedAssertionMigrationMatcher;
	}

	public boolean sameFileExtension() {
		String ext1 = FilenameUtils.getExtension(container1.getLocationInfo().getFilePath());
		String ext2 = FilenameUtils.getExtension(container2.getLocationInfo().getFilePath());
		if(ext1 != null && ext2 != null)
			return ext1.equals(ext2);
		return false;
	}

	public boolean containsLeafExpressionMapping() {
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment1() instanceof LeafExpression && mapping.getFragment2() instanceof LeafExpression)
				return true;
		}
		return false;
	}

	public boolean isNested() {
		return nested;
	}

	public boolean skipsDataObjectDiffs() {
		return skipDataObjectDiffs;
	}

	public boolean isTestCallbackMapper() {
		return testCallbackMapper;
	}

	public List<UMLOperationBodyMapper> getNestedOperationMappers() {
		return nestedOperationMappers;
	}

	//the diffs of the types declared in the callbacks of test suites and tests, matched by their names
	public List<gr.uom.java.xmi.diff.UMLClassDiff> getNestedClassDiffs() {
		return nestedClassDiffs;
	}

	public boolean isLambdaBodyMapper() {
		return lambdaBodyMapper;
	}

	public boolean isMoveCode() {
		return moveCode;
	}

	public boolean isAnonymousCollapse() {
		return anonymousCollapse;
	}

	//Mappers for Move Code
	public UMLOperationBodyMapper(UMLOperationBodyMapper mapper1, UMLOperationBodyMapper mapper2, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		this.classDiff = classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.container1 = mapper1.getContainer1();
		this.container2 = mapper2.getContainer2();
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		this.moveCode = true;
		List<AbstractCodeFragment> leaves1 = new ArrayList<>(mapper1.getNonMappedLeavesT1());
		for(AbstractCodeMapping mapping : mapper1.getMappings()) {
			if(mapping instanceof LeafMapping && !mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
				leaves1.add(mapping.getFragment1());
			}
			if(mapping instanceof CompositeStatementObjectMapping) {
				break;
			}
		}
		List<AbstractCodeFragment> leaves2 = new ArrayList<>(mapper2.getNonMappedLeavesT2());
		//a returned value, which became the tail expression of a branch, is a candidate even when its mapping follows the block of a lambda,
		//i.e., return builder after element.labels.forEach { ... } -> builder (leakcanary 50b3d175)
		for(AbstractCodeMapping mapping : mapper1.getMappings()) {
			if(mapping instanceof LeafMapping && !leaves1.contains(mapping.getFragment1()) && !mapping.getFragment1().getString().equals(mapping.getFragment2().getString()) &&
					leaves2.stream().anyMatch(leaf2 -> StringBasedHeuristics.returnedTailExpression(mapping.getFragment1(), leaf2))) {
				leaves1.add(mapping.getFragment1());
			}
		}
		List<CompositeStatementObject> innerNodes1 = new ArrayList<>(mapper1.getNonMappedInnerNodesT1());
		List<CompositeStatementObject> innerNodes2 = new ArrayList<>(mapper2.getNonMappedInnerNodesT2());
		processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), false);
		processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, new LinkedHashMap<String, String>(), false, false);
		updateNonMappedLeavesT1(leaves1);
		updateNonMappedLeavesT2(leaves2);
		nonMappedInnerNodesT1.addAll(innerNodes1);
		nonMappedInnerNodesT2.addAll(innerNodes2);
		if(mapper1.commentListDiff != null && mapper2.commentListDiff != null) {
			checkUnmatchedStatementsBeingCommented(mapper1.commentListDiff.getDeletedComments(), mapper2.commentListDiff.getAddedComments());
			this.commentListDiff = new UMLCommentListDiff(mapper1.commentListDiff.getDeletedComments(), mapper2.commentListDiff.getAddedComments(), this);
		}
	}

	public UMLOperationBodyMapper(VariableDeclarationContainer removedOperation, UMLOperationBodyMapper mapper2, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		this(removedOperation, mapper2, classDiff, f -> false);
	}

	//the statements of mapper2 for which excluded2 holds are not matched, i.e., the statements declaring a class moved from another file
	public UMLOperationBodyMapper(VariableDeclarationContainer removedOperation, UMLOperationBodyMapper mapper2, UMLAbstractClassDiff classDiff, Predicate<AbstractCodeFragment> excluded2) throws RefactoringMinerTimedOutException {
		this.classDiff = classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.container1 = removedOperation;
		this.container2 = mapper2.getContainer2();
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		this.moveCode = true;
		OperationBody body1 = removedOperation.getBody();
		//the top-level statements of a deleted module, which has no body
		ModuleContainer module1 = removedOperation instanceof ModuleContainer m ? m : null;
		if(body1 != null || module1 != null) {
			List<AbstractCodeFragment> leaves1 = new ArrayList<>(body1 != null ? removedOperation.getLeaves() : module1.getLeaves());
			List<AbstractCodeFragment> leaves2 = new ArrayList<>(mapper2.getNonMappedLeavesT2());
			List<CompositeStatementObject> innerNodes1 = new ArrayList<>(body1 != null ? body1.getCompositeStatement().getInnerNodes() : module1.getInnerNodes());
			List<CompositeStatementObject> innerNodes2 = new ArrayList<>(mapper2.getNonMappedInnerNodesT2());
			List<AbstractCodeFragment> excludedLeaves2 = leaves2.stream().filter(excluded2).toList();
			List<CompositeStatementObject> excludedInnerNodes2 = innerNodes2.stream().filter(excluded2).toList();
			leaves2.removeAll(excludedLeaves2);
			innerNodes2.removeAll(excludedInnerNodes2);
			processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), false);
			processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, new LinkedHashMap<String, String>(), false, false);
			updateNonMappedLeavesT1(leaves1);
			updateNonMappedLeavesT2(leaves2);
			nonMappedLeavesT2.addAll(excludedLeaves2);
			nonMappedInnerNodesT1.addAll(innerNodes1);
			nonMappedInnerNodesT2.addAll(innerNodes2);
			nonMappedInnerNodesT2.addAll(excludedInnerNodes2);
			if(mapper2.commentListDiff != null) {
				checkUnmatchedStatementsBeingCommented(container1.getComments(), mapper2.commentListDiff.getAddedComments());
				this.commentListDiff = new UMLCommentListDiff(container1.getComments(), mapper2.commentListDiff.getAddedComments(), this);
			}
		}
	}

	public UMLOperationBodyMapper(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		this(removedOperation, addedOperation, classDiff, Map.of());
	}

	//the statements of removedOperation are compared after replacing the keys of parameterToArgumentMap1 with their values,
	//i.e., this.state.showCopied with showCopied when a React class component becomes a function component
	public UMLOperationBodyMapper(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation, UMLAbstractClassDiff classDiff,
			Map<String, String> parameterToArgumentMap1) throws RefactoringMinerTimedOutException {
		this.classDiff = classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.container1 = removedOperation;
		this.container2 = addedOperation;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		this.moveCode = true;
		OperationBody body1 = removedOperation.getBody();
		OperationBody body2 = addedOperation.getBody();
		if(body1 != null && body2 != null) {
			List<AbstractCodeFragment> leaves1 = new ArrayList<>(removedOperation.getLeaves());
			List<AbstractCodeFragment> leaves2 = new ArrayList<>(addedOperation.getLeaves());
			List<CompositeStatementObject> innerNodes1 = new ArrayList<>(body1.getCompositeStatement().getInnerNodes());
			List<CompositeStatementObject> innerNodes2 = new ArrayList<>(body2.getCompositeStatement().getInnerNodes());
			if(!parameterToArgumentMap1.isEmpty()) {
				argumentization.argumentize(leaves1, parameterToArgumentMap1);
				argumentization.argumentize(innerNodes1, parameterToArgumentMap1);
			}
			processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), false);
			processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, new LinkedHashMap<String, String>(), false, false);
			updateNonMappedLeavesT1(leaves1);
			updateNonMappedLeavesT2(leaves2);
			nonMappedInnerNodesT1.addAll(innerNodes1);
			nonMappedInnerNodesT2.addAll(innerNodes2);
		}
	}

	public UMLOperationBodyMapper(UMLOperationBodyMapper mapper1, VariableDeclarationContainer addedOperation, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		this.classDiff = classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.container1 = mapper1.getContainer1();
		this.container2 = addedOperation;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		this.moveCode = true;
		OperationBody body2 = addedOperation.getBody();
		if(body2 != null) {
			List<AbstractCodeFragment> leaves1 = new ArrayList<>(mapper1.getNonMappedLeavesT1());
			List<AbstractCodeFragment> leaves2 = new ArrayList<>(addedOperation.getLeaves());
			List<CompositeStatementObject> innerNodes1 = new ArrayList<>(mapper1.getNonMappedInnerNodesT1());
			List<CompositeStatementObject> innerNodes2 = new ArrayList<>(body2.getCompositeStatement().getInnerNodes());
			processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), false);
			processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, new LinkedHashMap<String, String>(), false, false);
			
			//match expressions in inner nodes from T1 with leaves from T2
			List<AbstractExpression> expressionsT1 = new ArrayList<AbstractExpression>();
			for(CompositeStatementObject composite : innerNodes1) {
				if(!nonMappedCompositeExistsIdenticalInExtractedMethod(composite)) {
					for(AbstractExpression expression : composite.getExpressions()) {
						expressionsT1.add(expression);
					}
				}
			}
			processLeaves(expressionsT1, leaves2, new LinkedHashMap<String, String>(), false);
			updateNonMappedLeavesT1(leaves1);
			updateNonMappedLeavesT2(leaves2);
			nonMappedInnerNodesT1.addAll(innerNodes1);
			nonMappedInnerNodesT2.addAll(innerNodes2);
			if(mapper1.commentListDiff != null) {
				checkUnmatchedStatementsBeingCommented(mapper1.commentListDiff.getDeletedComments(), container2.getComments());
				this.commentListDiff = new UMLCommentListDiff(mapper1.commentListDiff.getDeletedComments(), container2.getComments(), this);
			}
		}
	}

	private static boolean containsAll(LambdaExpressionObject bigLambda, List<LambdaExpressionObject> small) {
		int count = 0;
		for(LambdaExpressionObject lambda : small) {
			for(LambdaExpressionObject nestedLambda : bigLambda.getAllLambdas()) {
				if(nestedLambda.getString().equals(lambda.getString())) {
					count++;
					break;
				}
			}
		}
		return count == small.size();
	}

	private static boolean matchingParent(List<AbstractStatement> allStatements, AbstractStatement statement1, List<String> list1, int indexOfSubList) {
		CompositeStatementObject parent = statement1.getParent();
		int index = indexOfSubList;
		while(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent = parent.getParent();
			index--;
		}
		if(parent == null) {
			return true;
		}
		if(index > 2 && (parent.getString().equals(list1.get(index-1)) || parent.getString().equals(list1.get(index-2)))) {
			return true;
		}
		else {
			//return false, only if a next statement in allStatements has identical parent
			boolean currentFound = false;
			boolean nextFound = false;
			for(AbstractStatement statement : allStatements) {
				if(statement.equals(statement1)) {
					currentFound = true;
					continue;
				}
				if(currentFound && statement.getString().equals(statement1.getString())) {
					nextFound = true;
					parent = statement.getParent();
					index = indexOfSubList;
					while(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
						parent = parent.getParent();
						index--;
					}
					if(index > 1 && parent != null && parent.getString().equals(list1.get(index-1))) {
						return false;
					}
				}
			}
			if(!nextFound) {
				return true;
			}
		}
		return false;
	}

	public UMLOperationBodyMapper(UMLOperation operation1, UMLOperation operation2, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		this.classDiff = classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.container1 = operation1;
		this.container2 = operation2;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		this.operationSignatureDiff = new UMLOperationDiff(operation1, operation2, classDiff);
		OperationBody body1 = operation1.getBody();
		OperationBody body2 = operation2.getBody();
		if(body1 != null && body2 != null) {
			if(classDiff != null) {
				List<String> list1 = body1.stringRepresentation();
				for(UMLOperation addedOperation : classDiff.getAddedOperations()) {
					if(addedOperation.getBody() != null) {
						List<String> list2 = new ArrayList<>(addedOperation.getBody().stringRepresentation());
						if(list2.size() > 3) {
							//remove first and last blocks
							list2.remove(0);
							list2.remove(list2.size()-1);
							int indexOfSubList = Collections.indexOfSubList(list1, list2);
							List<String> originalList2 = new ArrayList<String>(list2);
							if(indexOfSubList >= 0) {
								while(list2.contains("}")) {
									list2.remove("}");
								}
								List<AbstractStatement> allStatements = body1.getCompositeStatement().getAllStatements();
								Set<AbstractCodeFragment> subSet = new LinkedHashSet<AbstractCodeFragment>();
								boolean firstFound = false;
								int index = 0;
								for(AbstractStatement statement1 : allStatements) {
									if(index == list2.size()) {
										firstFound = false;
										index = 0;
									}
									if(!firstFound) {
										if(statement1 instanceof CompositeStatementObject) {
											CompositeStatementObject comp1 = (CompositeStatementObject)statement1;
											if(comp1.toStringForStringRepresentation().equals(list1.get(indexOfSubList))) {
												firstFound = true;
												subSet.add(statement1);
												index++;
											}
										}
										else if(statement1.getString().equals(list1.get(indexOfSubList)) && matchingParent(allStatements, statement1, list1, indexOfSubList)) {
											firstFound = true;
											subSet.add(statement1);
											index++;
										}
									}
									else {
										if(statement1 instanceof CompositeStatementObject) {
											CompositeStatementObject comp1 = (CompositeStatementObject)statement1;
											if(comp1.toStringForStringRepresentation().equals(list2.get(index))) {
												subSet.add(statement1);
											}
										}
										else if(statement1.getString().equals(list2.get(index))) {
											subSet.add(statement1);
										}
										index++;
									}
									if(subSet.size() % list2.size() == 0) {
										List<String> subList1 = list1.subList(indexOfSubList+index, list1.size());
										int newIndexOfSubList = Collections.indexOfSubList(subList1, originalList2);
										if(newIndexOfSubList >= 0) {
											indexOfSubList = indexOfSubList+index+newIndexOfSubList;
										}
									}
								}
								addExtractedTailExpression(operation1, operation2, addedOperation, subSet);
								extractedStatements.put(addedOperation, subSet);
							}
							else if(list1.containsAll(list2) && list2.size() >= 10) {
								while(list2.contains("}")) {
									list2.remove("}");
								}
								List<AbstractStatement> allStatements = body1.getCompositeStatement().getAllStatements();
								Set<AbstractCodeFragment> subSet = new LinkedHashSet<AbstractCodeFragment>();
								boolean firstFound = false;
								int index = 0;
								for(AbstractStatement statement1 : allStatements) {
									if(statement1.isLastStatementWithReturn()) {
										break;
									}
									if(!firstFound) {
										if(statement1 instanceof CompositeStatementObject) {
											CompositeStatementObject comp1 = (CompositeStatementObject)statement1;
											if(comp1.toStringForStringRepresentation().equals(list2.get(0))) {
												firstFound = true;
												subSet.add(statement1);
												index++;
											}
										}
										else if(statement1.getString().equals(list2.get(0))) {
											firstFound = true;
											subSet.add(statement1);
											index++;
										}
									}
									else if(index < list2.size()) {
										if(statement1 instanceof CompositeStatementObject) {
											CompositeStatementObject comp1 = (CompositeStatementObject)statement1;
											if(comp1.toStringForStringRepresentation().equals(list2.get(index))) {
												subSet.add(statement1);
												index++;
											}
										}
										else if(statement1.getString().equals(list2.get(index))) {
											subSet.add(statement1);
											index++;
										}
										else {
											int tmpIndex = index + 1;
											//skip statements in extracted method
											for(int i=tmpIndex; i<list2.size(); i++) {
												if(statement1 instanceof CompositeStatementObject) {
													CompositeStatementObject comp1 = (CompositeStatementObject)statement1;
													if(comp1.toStringForStringRepresentation().equals(list2.get(i))) {
														subSet.add(statement1);
														index = i+1;
														break;
													}
												}
												else if(statement1.getString().equals(list2.get(i))) {
													subSet.add(statement1);
													index = i+1;
													break;
												}
											}
										}
									}
								}
								addExtractedTailExpression(operation1, operation2, addedOperation, subSet);
								extractedStatements.put(addedOperation, subSet);
							}
						}
					}
				}
			}
			List<AnonymousClassDeclarationObject> anonymous1 = body1.getAllAnonymousClassDeclarations();
			List<AnonymousClassDeclarationObject> nestedAnonymous1 = new ArrayList<AnonymousClassDeclarationObject>();
			int doubleBraceInitializations1 = 0;
			for(AnonymousClassDeclarationObject anonymous : anonymous1) {
				if(anonymous.toString().startsWith("{\n{")) {
					doubleBraceInitializations1++;
				}
				nestedAnonymous1.addAll(anonymous.getAnonymousClassDeclarationsRecursively());
			}
			List<AnonymousClassDeclarationObject> anonymous2 = body2.getAllAnonymousClassDeclarations();
			List<AnonymousClassDeclarationObject> nestedAnonymous2 = new ArrayList<AnonymousClassDeclarationObject>();
			int doubleBraceInitializations2 = 0;
			for(AnonymousClassDeclarationObject anonymous : anonymous2) {
				if(anonymous.toString().startsWith("{\n{")) {
					doubleBraceInitializations2++;
				}
				nestedAnonymous2.addAll(anonymous.getAnonymousClassDeclarationsRecursively());
			}
			List<LambdaExpressionObject> lambdas1 = body1.getAllLambdas();
			List<LambdaExpressionObject> nestedLambdas1 = new ArrayList<>();
			int lambdasWithBody1 = 0;
			for(LambdaExpressionObject lambda1 : lambdas1) {
				if(lambda1.getBody() != null) {
					lambdasWithBody1++;
					nestedAnonymous1.addAll(lambda1.getBody().getAllAnonymousClassDeclarations());
				}
				collectNestedLambdaExpressions(lambda1, nestedLambdas1);
				for(LambdaExpressionObject nestedLambda1 : nestedLambdas1) {
					if(nestedLambda1.getBody() != null)
						nestedAnonymous1.addAll(nestedLambda1.getBody().getAllAnonymousClassDeclarations());
				}
			}
			List<LambdaExpressionObject> lambdas2 = body2.getAllLambdas();
			List<LambdaExpressionObject> nestedLambdas2 = new ArrayList<>();
			int lambdasWithBody2 = 0;
			for(LambdaExpressionObject lambda2 : lambdas2) {
				if(lambda2.getBody() != null) {
					lambdasWithBody2++;
					nestedAnonymous2.addAll(lambda2.getBody().getAllAnonymousClassDeclarations());
				}
				collectNestedLambdaExpressions(lambda2, nestedLambdas2);
				for(LambdaExpressionObject nestedLambda2 : nestedLambdas2) {
					if(nestedLambda2.getBody() != null)
						nestedAnonymous2.addAll(nestedLambda2.getBody().getAllAnonymousClassDeclarations());
				}
			}
			CompositeStatementObject composite1 = body1.getCompositeStatement();
			CompositeStatementObject composite2 = body2.getCompositeStatement();
			//the leaves of a Rust body end with its tail expression, the default expression of its function
			List<AbstractCodeFragment> leaves1 = operation1.getLeaves();
			List<AbstractCodeFragment> leaves2 = operation2.getLeaves();
			List<CompositeStatementObject> innerNodes1 = composite1.getInnerNodes();
			if(composite1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK))
				innerNodes1.remove(composite1);
			List<CompositeStatementObject> innerNodes2 = composite2.getInnerNodes();
			if(composite2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK))
				innerNodes2.remove(composite2);
			int totalNodes1 = leaves1.size() + innerNodes1.size();
			int totalNodes2 = leaves2.size() + innerNodes2.size();
			int assertThrows1 = 0;
			int assertThatThrownBy1 = 0;
			for(AbstractCall call : container1.getAllOperationInvocations()) {
				if(call.getName().equals(LANG1.ASSERT_THROWS)) {
					assertThrows1++;
				}
				else if(call.getName().equals(LANG1.ASSERT_THAT_THROWN_BY)) {
					assertThatThrownBy1++;
				}
			}
			int assertThrows2 = 0;
			int assertThatThrownBy2 = 0;
			for(AbstractCall call : container2.getAllOperationInvocations()) {
				if(call.getName().equals(LANG2.ASSERT_THROWS)) {
					assertThrows2++;
				}
				else if(call.getName().equals(LANG2.ASSERT_THAT_THROWN_BY)) {
					assertThatThrownBy2++;
				}
			}
			if(operation1.getNestedOperations().size() == 0 && operation2.getNestedOperations().size() > 0) {
				for(UMLOperation nested : operation2.getNestedOperations()) {
					if(nested.getBody() != null) {
						innerNodes2.addAll(nested.getBody().getCompositeStatement().getInnerNodes());
						leaves2.addAll(nested.getBody().getCompositeStatement().getLeaves());
					}
				}
			}
			boolean anonymousCollapse = Math.abs(totalNodes1 - totalNodes2) > Math.min(totalNodes1, totalNodes2);
			if(!operation1.isDeclaredInAnonymousClass() && !operation2.isDeclaredInAnonymousClass() && anonymousCollapse) {
				if((anonymous1.size() == 1 && anonymous2.size() == 0) ||
						(anonymous1.size() == 1 && anonymous2.size() == 1 && anonymous1.get(0).getAnonymousClassDeclarations().size() > 0 && anonymous2.get(0).getAnonymousClassDeclarations().size() == 0) ||
						(anonymous1.size() + nestedAnonymous1.size() == anonymous2.size() + nestedAnonymous2.size() + 1 && anonymous1.size() > 0 && anonymous1.get(0).getAnonymousClassDeclarations().size() > 0)) {
					this.anonymousCollapse = true;
					AbstractCodeFragment anonymousFragment = null;
					for(AbstractCodeFragment leaf1 : leaves1) {
						if(leaf1.getAnonymousClassDeclarations().size() > 0) {
							anonymousFragment = leaf1;
							break;
						}
					}
					if(anonymousFragment != null) {
						expandAnonymousAndLambdas(anonymousFragment, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, operation1, true);
						if(leaves2.size() == 1 && lambdas2.size() > 0) {
							expandAnonymousAndLambdas(leaves2.get(0), leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, operation2, true);
							for(AbstractCodeFragment leaf1 : new ArrayList<>(leaves1)) {
								if(!leaf1.equals(anonymousFragment) && leaf1.getLambdas().size() > 0) {
									expandAnonymousAndLambdas(leaf1, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, operation1, true);
								}
							}
						}
					}
				}
				else if(anonymous2.size() == 0 && ((lambdas1.size() == 1 && lambdas2.size() == 0) || (lambdas1.size() == 1 && containsAll(lambdas1.get(0), lambdas2)))) {
					AbstractCodeFragment lambdaFragment = null;
					for(AbstractCodeFragment leaf1 : leaves1) {
						if(leaf1.getLambdas().size() > 0) {
							lambdaFragment = leaf1;
							break;
						}
					}
					if(lambdaFragment != null) {
						expandAnonymousAndLambdas(lambdaFragment, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, operation1, true);
					}
				}
				else if((anonymous1.size() == 0 && anonymous2.size() == 1) ||
						(anonymous1.size() == 1 && anonymous2.size() == 1 && anonymous1.get(0).getAnonymousClassDeclarations().size() == 0 && anonymous2.get(0).getAnonymousClassDeclarations().size() > 0) ||
						(anonymous1.size() + nestedAnonymous1.size() + 1 == anonymous2.size() + nestedAnonymous2.size() && anonymous2.size() > 0 && anonymous2.get(0).getAnonymousClassDeclarations().size() > 0)) {
					this.anonymousCollapse = true;
					AbstractCodeFragment anonymousFragment = null;
					for(AbstractCodeFragment leaf2 : leaves2) {
						if(leaf2.getAnonymousClassDeclarations().size() > 0) {
							anonymousFragment = leaf2;
							break;
						}
					}
					if(anonymousFragment != null) {
						expandAnonymousAndLambdas(anonymousFragment, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, operation2, true);
						if(leaves1.size() == 1 && lambdas1.size() > 0) {
							expandAnonymousAndLambdas(leaves1.get(0), leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, operation1, true);
							for(AbstractCodeFragment leaf2 : new ArrayList<>(leaves2)) {
								if(!leaf2.equals(anonymousFragment) && leaf2.getLambdas().size() > 0) {
									expandAnonymousAndLambdas(leaf2, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, operation2, true);
								}
							}
						}
					}
				}
				else if(anonymous1.size() == 0 && ((lambdas1.size() == 0 && lambdas2.size() == 1) || (lambdas2.size() == 1 && containsAll(lambdas2.get(0), lambdas1)))) {
					AbstractCodeFragment lambdaFragment = null;
					for(AbstractCodeFragment leaf2 : leaves2) {
						if(leaf2.getLambdas().size() > 0) {
							lambdaFragment = leaf2;
							break;
						}
					}
					if(lambdaFragment != null) {
						expandAnonymousAndLambdas(lambdaFragment, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, operation2, true);
					}
				}
				else if (assertThrows1 == 0 && assertThrows2 > 0) {
					handleAssertThrowsLambda(leaves1, leaves2, innerNodes2, lambdas2, operation2);
				}
				else if (assertThatThrownBy1 == 0 && assertThatThrownBy2 > 0) {
					handleAssertThrowsLambda(leaves1, leaves2, innerNodes2, lambdas2, operation2);
				}
			}
			else if(operation1.hasTestAnnotation() && operation2.hasTestAnnotation() && assertThrows2 > 0 &&
					(lambdas2.size() + nestedLambdas2.size() == lambdas1.size() + nestedLambdas1.size() + assertThrows2 ||
					lambdas2.size() == lambdas1.size() + assertThrows2 || assertThrows1 == 0)) {
				handleAssertThrowsLambda(leaves1, leaves2, innerNodes2, lambdas2, operation2);
			}
			else if(operation1.hasTestAnnotation() && operation2.hasTestAnnotation() && assertThatThrownBy2 > 0 &&
					(lambdas2.size() + nestedLambdas2.size() == lambdas1.size() + nestedLambdas1.size() + assertThatThrownBy2 ||
					lambdas2.size() == lambdas1.size() + assertThatThrownBy2 || assertThatThrownBy1 == 0)) {
				handleAssertThrowsLambda(leaves1, leaves2, innerNodes2, lambdas2, operation2);
			}
			else if(doubleBraceInitializations1 > 0 && doubleBraceInitializations2 == 0) {
				for(AbstractCodeFragment leaf1 : new ArrayList<>(leaves1)) {
					if(leaf1.getAnonymousClassDeclarations().size() > 0) {
						expandAnonymousAndLambdas(leaf1, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, operation1, true);
					}
				}
			}
			else if(doubleBraceInitializations1 == 0 && doubleBraceInitializations2 > 0) {
				for(AbstractCodeFragment leaf2 : new ArrayList<>(leaves2)) {
					if(leaf2.getAnonymousClassDeclarations().size() > 0) {
						expandAnonymousAndLambdas(leaf2, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, operation2, true);
					}
				}
			}
			else if(lambdasWithBody2 == 1 && lambdasWithBody1 == 0) {
				AbstractCodeFragment lambdaFragment = null;
				for(AbstractCodeFragment leaf2 : leaves2) {
					if(leaf2.getLambdas().size() > 0 && leaf2.getLambdas().get(0).getBody() != null) {
						lambdaFragment = leaf2;
						break;
					}
				}
				if(lambdaFragment != null) {
					expandAnonymousAndLambdas(lambdaFragment, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, operation2, true);
				}
			}
			//the body became the body of the only lambda of the other side, i.e., { const listeners = []; return {...}; } -> { return () => { const listeners = []; return {...}; }; }
			//of compass 63036d30 createElectronFileInputBackend, whose anonymous classes are in the lambda
			else if(leaves2.size() == 1 && innerNodes2.isEmpty() && lambdasWithBody2 == 1 && anonymous2.size() == 0 && anonymous1.size() > 0 && nestedAnonymous2.size() >= anonymous1.size() &&
					leaves2.get(0).getLambdas().size() == 1 && leaves2.get(0).getLambdas().get(0).getBody() != null) {
				expandAnonymousAndLambdas(leaves2.get(0), leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, operation2, true);
			}
			else if(leaves1.size() == 1 && innerNodes1.isEmpty() && lambdasWithBody1 == 1 && anonymous1.size() == 0 && anonymous2.size() > 0 && nestedAnonymous1.size() >= anonymous2.size() &&
					leaves1.get(0).getLambdas().size() == 1 && leaves1.get(0).getLambdas().get(0).getBody() != null) {
				expandAnonymousAndLambdas(leaves1.get(0), leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, operation1, true);
			}
			else if(anonymous1.size() != anonymous2.size() && nestedAnonymous1.size() != nestedAnonymous2.size()) {
				if(lambdas1.size() + nestedLambdas1.size() > lambdas2.size() + nestedLambdas2.size()) {
					for(LambdaExpressionObject lambda1 : lambdas1) {
						if(lambda1.getBody() != null) {
							for(AbstractCodeFragment leaf1 : lambda1.getBody().getCompositeStatement().getLeaves()) {
								if(leaf1.getAnonymousClassDeclarations().size() > 0) {
									expandAnonymousAndLambdas(leaf1, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, operation1, true);
								}
							}
						}
					}
					for(LambdaExpressionObject nestedLambda1 : nestedLambdas1) {
						if(nestedLambda1.getBody() != null) {
							for(AbstractCodeFragment leaf1 : nestedLambda1.getBody().getCompositeStatement().getLeaves()) {
								if(leaf1.getAnonymousClassDeclarations().size() > 0) {
									expandAnonymousAndLambdas(leaf1, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, operation1, true);
								}
							}
						}
					}
				}
			}
			addWhenEntryExpressionsWithStreamAPICalls(innerNodes1, leaves1, LANG1);
			addWhenEntryExpressionsWithStreamAPICalls(innerNodes2, leaves2, LANG2);
			Set<AbstractCodeFragment> streamAPIStatements1 = StreamAPIMatcher.statementsWithStreamAPICalls(leaves1, LANG1);
			Set<AbstractCodeFragment> streamAPIStatements2 = StreamAPIMatcher.statementsWithStreamAPICalls(leaves2, LANG2);
			boolean skip = false;
			if(streamAPIStatements1.size() > 0 && streamAPIStatements2.size() > 0) {
				skip = streamAPIStatements1.iterator().next().getString().equals(streamAPIStatements2.iterator().next().getString());
			}
			if((streamAPIStatements1.size() == 0 && streamAPIStatements2.size() > 0) || (!skip && streamAPIStatements2.size() == streamAPIStatements1.size() + 1)) {
				for(AbstractCodeFragment streamAPICall : streamAPIStatements2) {
					if(streamAPICall.getLambdas().size() > 0) {
						expandAnonymousAndLambdas(streamAPICall, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, operation2, false);
					}
				}
				for(AbstractCodeFragment leaf1 : new ArrayList<>(leaves1)) {
					if(leaf1.getLambdas().size() > 0) {
						expandAnonymousAndLambdas(leaf1, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, operation1, true);
					}
				}
			}
			else if((streamAPIStatements1.size() > 0 && streamAPIStatements2.size() == 0) || (!skip && streamAPIStatements1.size() == streamAPIStatements2.size() + 1)) {
				for(AbstractCodeFragment streamAPICall : streamAPIStatements1) {
					if(streamAPICall.getLambdas().size() > 0) {
						expandAnonymousAndLambdas(streamAPICall, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, operation1, false);
					}
				}
				for(AbstractCodeFragment leaf2 : new ArrayList<>(leaves2)) {
					if(leaf2.getLambdas().size() > 0) {
						expandAnonymousAndLambdas(leaf2, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, operation2, true);
					}
				}
			}
			if(lambdas1.size() == lambdas2.size() && (lambdasWithBody1 != lambdasWithBody2 || nestedLambdas1.size() != nestedLambdas2.size())) {
				for(AbstractCodeFragment leaf1 : new ArrayList<>(leaves1)) {
					if(leaf1.getLambdas().size() > 0) {
						expandAnonymousAndLambdas(leaf1, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, operation1, true);
					}
				}
				for(AbstractCodeFragment leaf2 : new ArrayList<>(leaves2)) {
					if(leaf2.getLambdas().size() > 0) {
						expandAnonymousAndLambdas(leaf2, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, operation2, true);
					}
				}
			}
			Map<String, String> parameterToArgumentMap1 = new LinkedHashMap<String, String>();
			Map<String, String> parameterToArgumentMap2 = new LinkedHashMap<String, String>();
			List<VariableDeclaration> addedParameters = operationSignatureDiff.getAddedParameters();
			if(addedParameters.size() == 1) {
				VariableDeclaration addedParameter = addedParameters.get(0);
				if(!operation1.isDeclaredInAnonymousClass() && UMLModelDiff.looksLikeSameType(addedParameter.getType().getClassType(), operation1.getClassName())) {
					parameterToArgumentMap1.put(LANG1.THIS_DOT, "");
					//replace "parameterName." with ""
					parameterToArgumentMap2.put(addedParameter.getVariableName() + ".", "");
				}
			}
			List<VariableDeclaration> removedParameters = operationSignatureDiff.getRemovedParameters();
			if(removedParameters.size() == 1) {
				VariableDeclaration removedParameter = removedParameters.get(0);
				if(!operation2.isDeclaredInAnonymousClass() && UMLModelDiff.looksLikeSameType(removedParameter.getType().getClassType(), operation2.getClassName())) {
					parameterToArgumentMap1.put(removedParameter.getVariableName() + ".", "");
					parameterToArgumentMap2.put(LANG2.THIS_DOT, "");
				}
			}
			List<UMLParameterDiff> parameterDiffList = operationSignatureDiff.getParameterDiffList();
			for(UMLParameterDiff parameterDiff : parameterDiffList) {
				VariableDeclaration addedParameter = parameterDiff.getAddedParameter();
				VariableDeclaration removedParameter = parameterDiff.getRemovedParameter();
				if(!operation1.isDeclaredInAnonymousClass() && !operation2.isDeclaredInAnonymousClass() &&
						UMLModelDiff.looksLikeSameType(addedParameter.getType().getClassType(), operation1.getClassName()) &&
						UMLModelDiff.looksLikeSameType(removedParameter.getType().getClassType(), operation2.getClassName())) {
					parameterToArgumentMap1.put(LANG1.THIS_DOT, "");
					parameterToArgumentMap2.put(addedParameter.getVariableName() + ".", "");
					parameterToArgumentMap1.put(removedParameter.getVariableName() + ".", "");
					parameterToArgumentMap2.put(LANG2.THIS_DOT, "");
				}
			}
			if(classDiff != null) {
				for(UMLAttribute attribute : classDiff.getOriginalClass().getAttributes()) {
					if(!operation2.isDeclaredInAnonymousClass() && attribute.getType() != null && UMLModelDiff.looksLikeSameType(attribute.getType().getClassType(), operation2.getClassName())) {
						parameterToArgumentMap1.put(attribute.getName() + ".", "");
						parameterToArgumentMap2.put(LANG2.THIS_DOT, "");
					}
				}
			}
			//replace parameters with arguments in leaves1
			argumentization.argumentize(leaves1, parameterToArgumentMap1);
			//replace parameters with arguments in leaves2
			argumentization.argumentize(leaves2, parameterToArgumentMap2);
			boolean isomorphic = isomorphicCompositeStructure(innerNodes1, innerNodes2);
			//check if it is possible to group statements based on comments, useful for junit tests
			if((operation1.hasTestAnnotation() || operation1.hasDataPointsAnnotation() || operation1.hasDataProviderAnnotation() || operation1.hasParametersAnnotation()) &&
					(operation2.hasTestAnnotation() || operation2.hasDataPointsAnnotation() || operation2.hasDataProviderAnnotation() || operation2.hasParametersAnnotation()) &&
					operation1.getBodyHashCode() != operation2.getBodyHashCode()) {
				List<CodeBlockBetweenComments> blocks1 = CodeBlockBetweenComments.generateCodeBlocks(leaves1, operation1);
				List<CodeBlockBetweenComments> blocks2 = CodeBlockBetweenComments.generateCodeBlocks(leaves2, operation2);
				if(blocks1.size() <= blocks2.size()) {
					List<CodeBlockBetweenComments> nonMatchedBlocks1 = new ArrayList<CodeBlockBetweenComments>();
					for(CodeBlockBetweenComments block1 : blocks1) {
						boolean matchFound = false;
						for(CodeBlockBetweenComments block2 : blocks2) {
							if(block1.compatible(block2)) {
								matchFound = true;
								processCodeBlocksBetweenComments(leaves1, leaves2, isomorphic, block1, block2);
								break;
							}
						}
						if(!matchFound) {
							for(CodeBlockBetweenComments block2 : blocks2) {
								if(block1.compatibleWithAfterEnd(block2)) {
									matchFound = true;
									processCodeBlocksBetweenComments(leaves1, leaves2, isomorphic, block1, block2);
									break;
								}
							}
						}
						if(!matchFound) {
							for(CodeBlockBetweenComments block2 : blocks2) {
								if(block1.identicalStartCommentAndCode(block2)) {
									matchFound = true;
									processCodeBlocksBetweenComments(leaves1, leaves2, isomorphic, block1, block2);
									break;
								}
							}
						}
						if(!matchFound) {
							for(CodeBlockBetweenComments block2 : blocks2) {
								if(block1.identicalEndCommentAndCode(block2)) {
									matchFound = true;
									processCodeBlocksBetweenComments(leaves1, leaves2, isomorphic, block1, block2);
									break;
								}
							}
						}
						if(!matchFound) {
							nonMatchedBlocks1.add(block1);
						}
					}
					for(CodeBlockBetweenComments block1 : nonMatchedBlocks1) {
						int index = blocks1.indexOf(block1);
						boolean previousMatched = index > 0 && !nonMatchedBlocks1.contains(blocks1.get(index-1));
						boolean nextMatched = index < blocks1.size()-1 && !nonMatchedBlocks1.contains(blocks1.get(index+1));
						if(previousMatched && nextMatched) {
							leaves1.removeAll(block1.getLeaves());
						}
					}
				}
				else {
					List<CodeBlockBetweenComments> nonMatchedBlocks2 = new ArrayList<CodeBlockBetweenComments>();
					for(CodeBlockBetweenComments block2 : blocks2) {
						boolean matchFound = false;
						for(CodeBlockBetweenComments block1 : blocks1) {
							if(block1.compatible(block2)) {
								matchFound = true;
								processCodeBlocksBetweenComments(leaves1, leaves2, isomorphic, block1, block2);
								break;
							}
						}
						if(!matchFound) {
							for(CodeBlockBetweenComments block1 : blocks1) {
								if(block1.compatibleWithAfterEnd(block2)) {
									matchFound = true;
									int index = blocks1.indexOf(block1);
									CodeBlockBetweenComments nextBlock1 = index < blocks1.size()-1 ? blocks1.get(index+1) : null;
									CodeBlockBetweenComments union = null;
									if(nextBlock1 != null && nextBlock1.equalEndComment(block2)) {
										union = CodeBlockBetweenComments.union(block1, nextBlock1);
									}
									processCodeBlocksBetweenComments(leaves1, leaves2, isomorphic, union != null ? union : block1, block2);
									break;
								}
							}
						}
						if(!matchFound) {
							for(CodeBlockBetweenComments block1 : blocks1) {
								if(block1.identicalStartCommentAndCode(block2)) {
									matchFound = true;
									processCodeBlocksBetweenComments(leaves1, leaves2, isomorphic, block1, block2);
									break;
								}
							}
						}
						if(!matchFound) {
							for(CodeBlockBetweenComments block1 : blocks1) {
								if(block1.identicalEndCommentAndCode(block2)) {
									matchFound = true;
									processCodeBlocksBetweenComments(leaves1, leaves2, isomorphic, block1, block2);
									break;
								}
							}
						}
						if(!matchFound) {
							nonMatchedBlocks2.add(block2);
						}
					}
					for(CodeBlockBetweenComments block2 : nonMatchedBlocks2) {
						int index = blocks2.indexOf(block2);
						boolean previousMatched = index > 0 && !nonMatchedBlocks2.contains(blocks2.get(index-1));
						boolean nextMatched = index < blocks2.size()-1 && !nonMatchedBlocks2.contains(blocks2.get(index+1));
						if(previousMatched && nextMatched) {
							leaves2.removeAll(block2.getLeaves());
						}
					}
				}
			}
			if(LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN)) {
				//add when expressions into leaves2
				for(CompositeStatementObject innerNode2 : innerNodes2) {
					if(innerNode2.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY)) {
						for(AbstractExpression expr : innerNode2.getExpressions()) {
							leaves2.add(expr);
						}
					}
				}
			}
			processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), isomorphic);
			
			//replace parameters with arguments in innerNodes1
			argumentization.argumentize(innerNodes1, parameterToArgumentMap1);
			//replace parameters with arguments in innerNodes2
			argumentization.argumentize(innerNodes2, parameterToArgumentMap2);
			boolean containsCallToExtractedMethod = containsCallToExtractedMethod(leaves2);
			processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, new LinkedHashMap<String, String>(), containsCallToExtractedMethod, isomorphic);
			
			if(streamAPIStatements1.size() == 0 && streamAPIStatements2.size() > 0) {
				new StreamAPIMatcher(this).processStreamAPIStatements(leaves1, leaves2, innerNodes1, streamAPIStatements2);
			}
			else if(streamAPIStatements1.size() > 0 && streamAPIStatements2.size() == 0) {
				new StreamAPIMatcher(this).processStreamAPIStatements(leaves1, leaves2, streamAPIStatements1, innerNodes2);
			}
			else if((streamAPIStatements1.size() > 1 || streamAPIStatements2.size() > 1) &&
					!streamAPIStatements1.stream().map(s -> s.getString()).collect(Collectors.toList()).equals(
					streamAPIStatements2.stream().map(s -> s.getString()).collect(Collectors.toList()))) {
				new StreamAPIMatcher(this).processStreamAPIStatements(leaves1, leaves2, innerNodes1, streamAPIStatements2);
			}
			else if(streamAPIStatements1.size() == 1 && streamAPIStatements2.size() == 1 && nestedLambdas1.size() != nestedLambdas2.size()) {
				new StreamAPIMatcher(this).processStreamAPIStatements(leaves1, leaves2, innerNodes1, streamAPIStatements2);
			}
			
			for(Refactoring r : this.refactorings) {
				if(r instanceof ReplaceLoopWithPipelineRefactoring) {
					ReplaceLoopWithPipelineRefactoring refactoring = (ReplaceLoopWithPipelineRefactoring)r;
					CompositeStatementObject parent1 = null;
					for(AbstractCodeFragment fragment : refactoring.getCodeFragmentsBefore()) {
						if(fragment.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) ||
								fragment.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) ||
								fragment.getLocationInfo().getCodeElementType().equals(CodeElementType.WHILE_STATEMENT) ||
								fragment.getLocationInfo().getCodeElementType().equals(CodeElementType.DO_STATEMENT)) {
							parent1 = fragment.getParent();
							break;
						}
					}
					CompositeStatementObject parent2 = null;
					for(AbstractCodeFragment fragment : refactoring.getCodeFragmentsAfter()) {
						parent2 = fragment.getParent();
						break;
					}
					if(parent1 != null && parent2 != null && parent1.getParent() != null && parent2.getParent() != null) {
						boolean parentMappingFound = false;
						for(AbstractCodeMapping mapping : this.mappings) {
							if(mapping.getFragment1().equals(parent1) && mapping.getFragment2().equals(parent2)) {
								parentMappingFound = true;
							}
						}
						if(!parentMappingFound) {
							List<CompositeStatementObject> nodes1 = new ArrayList<>();
							while(parent1.getParent() != null) {
								if(innerNodes1.contains(parent1)) {
									nodes1.add(parent1);
								}
								parent1 = parent1.getParent();
							}
							List<CompositeStatementObject> nodes2 = new ArrayList<>();
							while(parent2.getParent() != null) {
								if(innerNodes2.contains(parent2)) {
									nodes2.add(parent2);
								}
								parent2 = parent2.getParent();
							}
							processInnerNodes(nodes1, nodes2, leaves1, leaves2, new LinkedHashMap<String, String>(), false, false);
						}
					}
				}
			}
			//match expressions in inner nodes from T1 with leaves from T2
			List<AbstractExpression> expressionsT1 = new ArrayList<AbstractExpression>();
			int remainingUnmatchedIfStatements1 = 0;
			for(CompositeStatementObject composite : innerNodes1) {
				if(!nonMappedCompositeExistsIdenticalInExtractedMethod(composite)) {
					if(composite.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
						remainingUnmatchedIfStatements1++;
					}
					for(AbstractExpression expression : composite.getExpressions()) {
						argumentization.argumentize(expression, parameterToArgumentMap1);
						expressionsT1.add(expression);
					}
				}
			}
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping instanceof CompositeStatementObjectMapping && !equalFragments(mapping) && !mapping.isIdenticalWithExtractedVariable() && !mapping.isIdenticalWithInlinedVariable()) {
					CompositeStatementObject composite = (CompositeStatementObject)mapping.getFragment1();
					for(AbstractExpression expression : composite.getExpressions()) {
						if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME)) {
							boolean matchFound = false;
							VariableDeclaration v1 = mapping.getFragment1().getVariableDeclaration(expression.getString());
							if(v1 != null) {
								for(VariableDeclaration vd2 : mapping.getFragment2().getVariableDeclarations()) {
									if(vd2.getVariableName().equals(v1.getVariableName())) {
										matchFound = true;
									}
								}
							}
							if(matchFound) {
								continue;
							}
						}
						if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT_UPDATER)) {
							boolean matchFound = false;
							for(AbstractExpression expression2 : ((CompositeStatementObject)mapping.getFragment2()).getExpressions()) {
								if(expression2.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT_UPDATER)) {
									matchFound = true;
								}
							}
							if(matchFound) {
								continue;
							}
						}
						AbstractCall call1 = expression.invocationCoveringEntireFragment();
						if(call1 != null) {
							CompositeStatementObject comp2 = (CompositeStatementObject)mapping.getFragment2();
							if(comp2.getExpressions().size() == 1) {
								AbstractExpression expression2 = comp2.getExpressions().get(0);
								AbstractCall call2 = expression2.invocationCoveringEntireFragment();
								if(call2 != null && call1.identicalExpression(call2) && (call1.equalArguments(call2) ||
										call1.identicalOrReplacedArguments(call2, mapping.getReplacements(), Collections.emptyList(), Collections.emptyList(), Collections.emptyMap()))) {
									continue;
								}
							}
						}
						argumentization.argumentize(expression, parameterToArgumentMap1);
						expressionsT1.add(expression);
					}
				}
				if(remainingUnmatchedIfStatements1 > 0 && mapping instanceof LeafMapping && mapping.getFragment1().getTernaryOperatorExpressions().size() == 0 &&
						(mapping.getFragment2().getTernaryOperatorExpressions().size() > 0 || mapping.getFragment2().getString().contains(" == ") || mapping.getFragment2().getString().contains(" != ")) &&
						!leaves2.contains(mapping.getFragment2())) {
					leaves2.add(mapping.getFragment2());
					//remove from hashCodes, so that it can be re-matched
					mappedFragmentsT2.remove(mapping.getFragment2());
				}
			}
			//the text of let layout = match value { … }; is that of its match, whose own expressions are matched as the ones of a composite
			List<AbstractCodeFragment> candidates2 = leaves2.stream().filter(leaf -> !isParentLeaf(leaf)).toList();
			List<AbstractCodeFragment> unmatched2 = new ArrayList<>(candidates2);
			int numberOfMappings = mappings.size();
			processLeaves(expressionsT1, unmatched2, parameterToArgumentMap2, false);
			leaves2.removeIf(leaf -> candidates2.contains(leaf) && !unmatched2.contains(leaf));
			List<AbstractCodeMapping> mappings = new ArrayList<>(this.mappings);
			for(int i = numberOfMappings; i < mappings.size(); i++) {
				AbstractCodeMapping m = mappings.get(i);
				if(!isSplitConditionalExpression(m) && !enclosedInStatementMappedToSameFragment(m)) {
					m.temporaryVariableAssignment(refactorings, leaves2, parentMapper != null);
				}
				else {
					this.removeMapping(m);
					if(!leaves2.contains(m.getFragment2())) {
						leaves2.add(m.getFragment2());
					}
				}
			}
			
			processStatementsMovedToConditions(leaves1, leaves2, innerNodes2, parameterToArgumentMap2);
			
			if(container1.getBodyHashCode() != container2.getBodyHashCode() && containsCallToExtractedMethod) {
				Set<String> statementsOfCalledAddedOperations = null;
				for(Iterator<AbstractCodeMapping> mappingIterator = this.mappings.iterator(); mappingIterator.hasNext();) {
					AbstractCodeMapping mapping = mappingIterator.next();
					boolean ifChangedToElseIf = false;
					if(ifBecomingElseIf.contains(mapping)) {
						int mappedChildrenSize = 0;
						for(AbstractCodeMapping m : this.mappings) {
							if(!mapping.equals(m) && !m.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
									mapping.getFragment1().getLocationInfo().subsumes(m.getFragment1().getLocationInfo()) &&
									mapping.getFragment2().getLocationInfo().subsumes(m.getFragment2().getLocationInfo())) {
								mappedChildrenSize++;
							}
						}
						ifChangedToElseIf = mappedChildrenSize > 0;
					}
					if(!mapping.containsReplacement(ReplacementType.COMPOSITE) && !nestedUnderSplitConditional(mapping) && !ifChangedToElseIf) {
						AbstractCodeFragment child1 = mapping.getFragment1();
						AbstractCodeFragment child2 = mapping.getFragment2();
						CompositeStatementObject parent1 = child1.getParent();
						CompositeStatementObject parent2 = child2.getParent();
						boolean unmatchedParent = false;
						while(parent1 != null && parent2 != null) {
							if(parent1.getParent() == null || parent2.getParent() == null) {
								if(parent1 instanceof TryStatementObject) {
									break;
								}
								if(parent2 instanceof TryStatementObject) {
									break;
								}
								if(parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK)) {
									break;
								}
								if(parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK)) {
									break;
								}
								if(child1.getAnonymousClassDeclarations().size() > 0 && child2.getAnonymousClassDeclarations().size() > 0) {
									break;
								}
								if(parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) != parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
										!ifToSwitch(parent1, child2)) {
									unmatchedParent = true;
								}
								break;
							}
							if(alreadyMatched1(parent1) && alreadyMatched2(parent2) &&
									!parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
									!parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
								if(parent1.getString().equals(parent2.getString())) {
									break;
								}
								else if(containsMapping(parent1.getParent(), parent2)) {
									break;
								}
								else if(containsMapping(parent1, parent2.getParent())) {
									break;
								}
								else if(parent2.getStatements().size() > 0 && containsMapping(parent1.getParent(), parent2.getStatements().get(0))) {
									break;
								}
								else if(parent1.getStatements().size() > 0 && containsMapping(parent1.getStatements().get(0), parent2.getParent())) {
									break;
								}
							}
							if(!alreadyMatched1(parent1) || !alreadyMatched2(parent2)) {
								int indexOfChildInParent1 = parent1.getStatements().indexOf(child1);
								int indexOfChildInParent2 = parent2.getStatements().indexOf(child2);
								if(indexOfChildInParent1 != indexOfChildInParent2 &&
										!isElseBranch(child1, parent1) && !isElseBranch(child2, parent2) &&
										!elseWithoutBlockBecomingElseWithBlock(parent1, parent2) &&
										!isTryBlock(child1, parent1) && !isTryBlock(child2, parent2) &&
										!isFinallyBlock(child1, parent1) && !isFinallyBlock(child2, parent2) &&
										!ifAddingElseIf(parent1.getParent()) && !ifAddingElseIf(parent2.getParent()) &&
										!ifToSwitch(parent1, parent2)) {
									boolean additionalVariableDeclarationStatements = false;
									if(indexOfChildInParent1 > indexOfChildInParent2) {
										int referencedVariableDeclarationStatements = 0;
										int statementsWithoutCounterpartInParent2 = 0;
										for(int i=0; i<indexOfChildInParent1; i++) {
											AbstractStatement statement = parent1.getStatements().get(i);
											if(!mappedUnderParent(statement, parent2, true)) {
												statementsWithoutCounterpartInParent2++;
											}
											if(statement.getVariableDeclarations().size() > 0) {
												for(LeafExpression variableReference : child1.getVariables()) {
													if(statement.getVariableDeclarations().get(0).getVariableName().equals(variableReference.getString())) {
														referencedVariableDeclarationStatements++;
														break;
													}
												}
											}
										}
										if(referencedVariableDeclarationStatements == Math.abs(indexOfChildInParent1 - indexOfChildInParent2) ||
												(statementsWithoutCounterpartInParent2 == Math.abs(indexOfChildInParent1 - indexOfChildInParent2) &&
												container1.getName().equals(container2.getName()) &&
												stayedInMethod(mapping, statementsOfCalledAddedOperations = statementsOfCalledAddedOperations(statementsOfCalledAddedOperations, leaves2)))) {
											additionalVariableDeclarationStatements = true;
										}
									}
									else if(indexOfChildInParent2 > indexOfChildInParent1) {
										int referencedVariableDeclarationStatements = 0;
										int statementsWithoutCounterpartInParent1 = 0;
										for(int i=0; i<indexOfChildInParent2; i++) {
											AbstractStatement statement = parent2.getStatements().get(i);
											if(!mappedUnderParent(statement, parent1, false)) {
												statementsWithoutCounterpartInParent1++;
											}
											if(statement.getVariableDeclarations().size() > 0) {
												for(LeafExpression variableReference : child2.getVariables()) {
													if(statement.getVariableDeclarations().get(0).getVariableName().equals(variableReference.getString())) {
														referencedVariableDeclarationStatements++;
														break;
													}
												}
											}
										}
										if(referencedVariableDeclarationStatements == Math.abs(indexOfChildInParent1 - indexOfChildInParent2) ||
												(statementsWithoutCounterpartInParent1 == Math.abs(indexOfChildInParent1 - indexOfChildInParent2) &&
												container1.getName().equals(container2.getName()) &&
												stayedInMethod(mapping, statementsOfCalledAddedOperations = statementsOfCalledAddedOperations(statementsOfCalledAddedOperations, leaves2)))) {
											additionalVariableDeclarationStatements = true;
										}
									}
									if(!additionalVariableDeclarationStatements) {
										unmatchedParent = true;
									}
								}
								break;
							}
							child1 = parent1;
							child2 = parent2;
							parent1 = parent1.getParent();
							parent2 = parent2.getParent();
						}
						if(unmatchedParent) {
							mappingIterator.remove();
							if(mapping instanceof LeafMapping) {
								LeafMapping leafMapping = (LeafMapping)mapping;
								leaves1.add(leafMapping.getFragment1());
								leaves2.add(leafMapping.getFragment2());
								mappedFragmentsT1.remove(mapping.getFragment1());
								mappedFragmentsT2.remove(mapping.getFragment2());
							}
							else if(mapping instanceof CompositeStatementObjectMapping) {
								CompositeStatementObjectMapping compositeMapping = (CompositeStatementObjectMapping)mapping;
								innerNodes1.add((CompositeStatementObject)compositeMapping.getFragment1());
								innerNodes2.add((CompositeStatementObject)compositeMapping.getFragment2());
							}
						}
					}
				}
			}
			else if(container1.getBodyHashCode() != container2.getBodyHashCode() && !containsCallToExtractedMethod) {
				for(Iterator<AbstractCodeMapping> mappingIterator = this.mappings.iterator(); mappingIterator.hasNext();) {
					AbstractCodeMapping mapping = mappingIterator.next();
					if(mapping.getFragment1().isKeyword() && mapping.getFragment2().isKeyword()) {
						CompositeStatementObject parent1 = mapping.getFragment1().getParent();
						int unmatchedParents1 = 0;
						if(parent1 != null && !alreadyMatched1(parent1)) {
							unmatchedParents1++;
						}
						while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
							parent1 = parent1.getParent();
							if(parent1 != null && !alreadyMatched1(parent1)) {
								unmatchedParents1++;
							}
						}
						CompositeStatementObject parent2 = mapping.getFragment2().getParent();
						int unmatchedParents2 = 0;
						if(parent2 != null && !alreadyMatched2(parent2)) {
							unmatchedParents2++;
						}
						while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
							parent2 = parent2.getParent();
							if(parent2 != null && !alreadyMatched2(parent2)) {
								unmatchedParents2++;
							}
						}
						if(unmatchedParents1 > 1 || unmatchedParents2 > 1) {
							mappingIterator.remove();
							if(mapping instanceof LeafMapping) {
								LeafMapping leafMapping = (LeafMapping)mapping;
								leaves1.add(leafMapping.getFragment1());
								leaves2.add(leafMapping.getFragment2());
								mappedFragmentsT1.remove(mapping.getFragment1());
								mappedFragmentsT2.remove(mapping.getFragment2());
							}
						}
					}
				}
			}
			
			if(container1.getBodyHashCode() != container2.getBodyHashCode()) {
				repairDeclarationsReplacingAssignments(leaves1, leaves2, isomorphic);
			}
			mapTailExpressions(operation1, operation2, isomorphic);
			updateNonMappedLeavesT1(leaves1);
			updateNonMappedLeavesT2(leaves2);
			nonMappedInnerNodesT1.addAll(innerNodes1);
			nonMappedInnerNodesT2.addAll(innerNodes2);
			
			detectExtractVariableWithinUnmatchedStatements(operation1, operation2);
			detectInlineVariableWithinUnmatchedStatements(operation1, operation2);
			detectConditionalOverridingDefaultValue();
			processRemainingAnonymousClasses(classDiff, operation1.getAnonymousClassList(), body1.getAllAnonymousClassDeclarations(), operation2.getAnonymousClassList(), body2.getAllAnonymousClassDeclarations());
		}
		//the default expression of an operation with a body, the tail expression of a Rust body, is a leaf of its body
		AbstractExpression defaultExpression1 = operation1.getDefaultExpression();
		AbstractExpression defaultExpression2 = operation2.getDefaultExpression();
		if(defaultExpression1 != null && defaultExpression2 != null && body1 == null && body2 == null) {
			List<AbstractCodeFragment> leaves1 = new ArrayList<AbstractCodeFragment>();
			leaves1.add(defaultExpression1);
			List<AbstractCodeFragment> leaves2 = new ArrayList<AbstractCodeFragment>();
			leaves2.add(defaultExpression2);
			
			List<LambdaExpressionObject> lambdas1 = defaultExpression1.getLambdas();
			List<LambdaExpressionObject> nestedLambdas1 = new ArrayList<>();
			int lambdasWithBody1 = 0;
			for(LambdaExpressionObject lambda1 : lambdas1) {
				if(lambda1.getBody() != null)
					lambdasWithBody1++;
				collectNestedLambdaExpressions(lambda1, nestedLambdas1);
			}
			List<LambdaExpressionObject> lambdas2 = defaultExpression2.getLambdas();
			List<LambdaExpressionObject> nestedLambdas2 = new ArrayList<>();
			int lambdasWithBody2 = 0;
			for(LambdaExpressionObject lambda2 : lambdas2) {
				if(lambda2.getBody() != null)
					lambdasWithBody2++;
				collectNestedLambdaExpressions(lambda2, nestedLambdas2);
			}
			List<CompositeStatementObject> innerNodes1 = new ArrayList<>();
			List<CompositeStatementObject> innerNodes2 = new ArrayList<>();
			if(lambdasWithBody1 != lambdasWithBody2 || nestedLambdas1.size() != nestedLambdas2.size() || LANG1.equals(Constants.TYPESCRIPT) || LANG2.equals(Constants.TYPESCRIPT)) {
				for(LambdaExpressionObject lambda : lambdas1) {
					expandLambda(lambda, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), codeFragmentOperationMap1, operation1, true);
				}
				for(LambdaExpressionObject lambda : nestedLambdas1) {
					expandLambda(lambda, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), codeFragmentOperationMap1, operation1, true);
				}
				for(LambdaExpressionObject lambda : lambdas2) {
					expandLambda(lambda, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), codeFragmentOperationMap2, operation2, true);
				}
				for(LambdaExpressionObject lambda : nestedLambdas2) {
					expandLambda(lambda, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), codeFragmentOperationMap2, operation2, true);
				}
			}
			//the statements of an expanded lambda replace the expression holding it
			boolean expandedLambdas1 = leaves1.size() > 1 || !innerNodes1.isEmpty();
			boolean expandedLambdas2 = leaves2.size() > 1 || !innerNodes2.isEmpty();
			boolean isomorphic = isomorphicCompositeStructure(innerNodes1, innerNodes2);
			processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), isomorphic);
			boolean containsCallToExtractedMethod = containsCallToExtractedMethod(leaves2);
			processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, new LinkedHashMap<String, String>(), containsCallToExtractedMethod, isomorphic);
			if(expandedLambdas1)
				leaves1.remove(defaultExpression1);
			updateNonMappedLeavesT1(leaves1);
			if(expandedLambdas2)
				leaves2.remove(defaultExpression2);
			updateNonMappedLeavesT2(leaves2);
			nonMappedInnerNodesT1.addAll(innerNodes1);
			nonMappedInnerNodesT2.addAll(innerNodes2);
			detectExtractVariableWithinUnmatchedStatements(operation1, operation2);
			detectInlineVariableWithinUnmatchedStatements(operation1, operation2);
		}
		if(defaultExpression1 != null && body1 == null && body2 != null) {
			List<AbstractCodeFragment> leaves1 = new ArrayList<AbstractCodeFragment>();
			leaves1.add(defaultExpression1);
			CompositeStatementObject composite2 = body2.getCompositeStatement();
			List<AbstractCodeFragment> leaves2 = operation2.getLeaves();
			
			List<LambdaExpressionObject> lambdas1 = defaultExpression1.getLambdas();
			List<LambdaExpressionObject> lambdas2 = body2.getAllLambdas();
			List<CompositeStatementObject> innerNodes1 = new ArrayList<>();
			List<CompositeStatementObject> innerNodes2 = composite2.getInnerNodes();
			if(composite2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK))
				innerNodes2.remove(composite2);
			for(LambdaExpressionObject lambda : lambdas1) {
				expandLambda(lambda, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), codeFragmentOperationMap1, operation1, true);
			}
			for(LambdaExpressionObject lambda : lambdas2) {
				expandLambda(lambda, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), codeFragmentOperationMap2, operation2, true);
			}
			//the statements of an expanded lambda replace the expression holding it
			boolean expandedLambdas1 = leaves1.size() > 1 || !innerNodes1.isEmpty();
			boolean isomorphic = isomorphicCompositeStructure(innerNodes1, innerNodes2);
			processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), isomorphic);
			boolean containsCallToExtractedMethod = containsCallToExtractedMethod(leaves2);
			processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, new LinkedHashMap<String, String>(), containsCallToExtractedMethod, isomorphic);
			
			if(expandedLambdas1)
				leaves1.remove(defaultExpression1);
			updateNonMappedLeavesT1(leaves1);
			updateNonMappedLeavesT2(leaves2);
			nonMappedInnerNodesT1.addAll(innerNodes1);
			nonMappedInnerNodesT2.addAll(innerNodes2);
		}
		else if(defaultExpression2 != null && body2 == null && body1 != null) {
			CompositeStatementObject composite1 = body1.getCompositeStatement();
			List<AbstractCodeFragment> leaves1 = operation1.getLeaves();
			List<AbstractCodeFragment> leaves2 = new ArrayList<AbstractCodeFragment>();
			leaves2.add(defaultExpression2);
			
			List<LambdaExpressionObject> lambdas1 = body1.getAllLambdas();
			List<LambdaExpressionObject> lambdas2 = defaultExpression2.getLambdas();
			List<CompositeStatementObject> innerNodes1 = composite1.getInnerNodes();
			if(composite1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK))
				innerNodes1.remove(composite1);
			List<CompositeStatementObject> innerNodes2 = new ArrayList<>();
			for(LambdaExpressionObject lambda : lambdas1) {
				expandLambda(lambda, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), codeFragmentOperationMap1, operation1, true);
			}
			for(LambdaExpressionObject lambda : lambdas2) {
				expandLambda(lambda, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), codeFragmentOperationMap2, operation2, true);
			}
			//the statements of an expanded lambda replace the expression holding it
			boolean expandedLambdas2 = leaves2.size() > 1 || !innerNodes2.isEmpty();
			boolean isomorphic = isomorphicCompositeStructure(innerNodes1, innerNodes2);
			processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), isomorphic);
			boolean containsCallToExtractedMethod = containsCallToExtractedMethod(leaves2);
			processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, new LinkedHashMap<String, String>(), containsCallToExtractedMethod, isomorphic);
			
			updateNonMappedLeavesT1(leaves1);
			if(expandedLambdas2)
				leaves2.remove(defaultExpression2);
			updateNonMappedLeavesT2(leaves2);
			nonMappedInnerNodesT1.addAll(innerNodes1);
			nonMappedInnerNodesT2.addAll(innerNodes2);
		}
		if(operation1.getJavadoc() != null && operation2.getJavadoc() != null) {
			this.operationSignatureDiff = new UMLOperationDiff(this);
			UMLJavadocDiff diff = new UMLJavadocDiff(operation1.getJavadoc(), operation2.getJavadoc(), operationSignatureDiff);
			this.javadocDiff = Optional.of(diff);
		}
		checkUnmatchedStatementsBeingCommented(container1.getComments(), container2.getComments());
		this.commentListDiff = new UMLCommentListDiff(container1.getComments(), container2.getComments(), this);
		if(operation1.getNestedImports().size() > 0 || operation2.getNestedImports().size() > 0) {
			this.importListDiff = new UMLImportListDiff(operation1.getNestedImports(), operation2.getNestedImports());
		}
	}

	private static List<UMLAnonymousClass> filterBasedOnCodePathContaining(String nameContains, List<UMLAnonymousClass> anonymousClassList) {
		List<UMLAnonymousClass> filtered = new ArrayList<>();
		for(UMLAnonymousClass anonymous : anonymousClassList) {
			if(anonymous.getCodePath().contains(nameContains)) {
				filtered.add(anonymous);
			}
		}
		return filtered;
	}

	private static List<UMLAnonymousClass> filterBasedOnCodePathEnding(String nameEnds, List<UMLAnonymousClass> anonymousClassList) {
		List<UMLAnonymousClass> filtered = new ArrayList<>();
		for(UMLAnonymousClass anonymous : anonymousClassList) {
			if(anonymous.getCodePath().endsWith(nameEnds)) {
				filtered.add(anonymous);
			}
		}
		return filtered;
	}

	private static List<UMLAnonymousClass> filterBasedOnAttributeAndOperationSignatures(UMLAnonymousClass anonymousClass, List<UMLAnonymousClass> anonymousClassList) {
		List<UMLAnonymousClass> filtered = new ArrayList<>();
		for(UMLAnonymousClass anonymous : anonymousClassList) {
			if(anonymous.hasSameAttributesAndOperations(anonymousClass).isMatch()) {
				filtered.add(anonymous);
			}
		}
		return filtered;
	}

	private void processRemainingAnonymousClassesInRandomOrder(UMLAbstractClassDiff classDiff, List<UMLAnonymousClass> anonymousClassList1, List<UMLAnonymousClass> anonymousClassList2) throws RefactoringMinerTimedOutException {
		if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT) && anonymousClassList1.size() > 0 && anonymousClassList2.size() > 0) {
			String nameContains = "._set.";
			List<UMLAnonymousClass> setAnonymous1 = filterBasedOnCodePathContaining(nameContains, anonymousClassList1);
			List<UMLAnonymousClass> setAnonymous2 = filterBasedOnCodePathContaining(nameContains, anonymousClassList2);
			if(setAnonymous2.size() > 0 && setAnonymous1.isEmpty()) {
				for(UMLAnonymousClass anonymousClass2 : setAnonymous2) {
					String ending = anonymousClass2.getCodePath().substring(anonymousClass2.getCodePath().indexOf(nameContains) + nameContains.length());
					List<UMLAnonymousClass> matches = filterBasedOnCodePathEnding(ending, anonymousClassList1);
					if(matches.size() == 1) {
						UMLAnonymousClass anonymousClass1 = matches.get(0);
						boolean alreadyProcessed = false;
						for(UMLAnonymousClassDiff anonymousClassDiff : this.anonymousClassDiffs) {
							if(anonymousClassDiff.getOriginalClass().equals(anonymousClass1) && anonymousClassDiff.getNextClass().equals(anonymousClass2)) {
								alreadyProcessed = true;
								break;
							}
						}
						if(alreadyProcessed)
							continue;
						UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(anonymousClass1, anonymousClass2, classDiff, modelDiff);
						anonymousClassDiff.process();
						List<UMLOperationBodyMapper> matchedOperationMappers = anonymousClassDiff.getOperationBodyMapperList();
						this.refactorings.addAll(anonymousClassDiff.getRefactorings());
						this.anonymousClassDiffs.add(anonymousClassDiff);
						anonymousClassList1.remove(anonymousClass1);
						anonymousClassList2.remove(anonymousClass2);
						if(classDiff != null) {
							classDiff.anonymousClassesMatched(anonymousClass1, anonymousClass2);
						}
						for(UMLOperationBodyMapper mapper : matchedOperationMappers) {
							addAllMappings(mapper.mappings);
						}
					}
				}
			}
			else if(setAnonymous2.isEmpty() && setAnonymous1.size() > 0) {
				for(UMLAnonymousClass anonymousClass1 : setAnonymous1) {
					String ending = anonymousClass1.getCodePath().substring(anonymousClass1.getCodePath().indexOf(nameContains) + nameContains.length());
					List<UMLAnonymousClass> matches = filterBasedOnCodePathEnding(ending, anonymousClassList2);
					if(matches.size() == 1) {
						UMLAnonymousClass anonymousClass2 = matches.get(0);
						boolean alreadyProcessed = false;
						for(UMLAnonymousClassDiff anonymousClassDiff : this.anonymousClassDiffs) {
							if(anonymousClassDiff.getOriginalClass().equals(anonymousClass1) && anonymousClassDiff.getNextClass().equals(anonymousClass2)) {
								alreadyProcessed = true;
								break;
							}
						}
						if(alreadyProcessed)
							continue;
						UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(anonymousClass1, anonymousClass2, classDiff, modelDiff);
						anonymousClassDiff.process();
						List<UMLOperationBodyMapper> matchedOperationMappers = anonymousClassDiff.getOperationBodyMapperList();
						this.refactorings.addAll(anonymousClassDiff.getRefactorings());
						this.anonymousClassDiffs.add(anonymousClassDiff);
						anonymousClassList1.remove(anonymousClass1);
						anonymousClassList2.remove(anonymousClass2);
						if(classDiff != null) {
							classDiff.anonymousClassesMatched(anonymousClass1, anonymousClass2);
						}
						for(UMLOperationBodyMapper mapper : matchedOperationMappers) {
							addAllMappings(mapper.mappings);
						}
					}
				}
			}
			if(anonymousClassList1.toString().equals(anonymousClassList2.toString())) {
				return;
			}
			if(anonymousClassList1.size() <= anonymousClassList2.size()) {
				for(UMLAnonymousClass anonymousClass1 : anonymousClassList1) {
					List<UMLAnonymousClass> matches = filterBasedOnAttributeAndOperationSignatures(anonymousClass1, anonymousClassList2);
					if(matches.size() == 1) {
						UMLAnonymousClass anonymousClass2 = matches.get(0);
						boolean alreadyProcessed = false;
						for(UMLAnonymousClassDiff anonymousClassDiff : this.anonymousClassDiffs) {
							if(anonymousClassDiff.getOriginalClass().equals(anonymousClass1) && anonymousClassDiff.getNextClass().equals(anonymousClass2)) {
								alreadyProcessed = true;
								break;
							}
						}
						if(alreadyProcessed)
							continue;
						UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(anonymousClass1, anonymousClass2, classDiff, modelDiff);
						anonymousClassDiff.process();
						List<UMLOperationBodyMapper> matchedOperationMappers = anonymousClassDiff.getOperationBodyMapperList();
						this.refactorings.addAll(anonymousClassDiff.getRefactorings());
						this.anonymousClassDiffs.add(anonymousClassDiff);
						if(classDiff != null) {
							classDiff.anonymousClassesMatched(anonymousClass1, anonymousClass2);
						}
						for(UMLOperationBodyMapper mapper : matchedOperationMappers) {
							addAllMappings(mapper.mappings);
						}
					}
				}
			}
			else if(anonymousClassList1.size() > anonymousClassList2.size()) {
				for(UMLAnonymousClass anonymousClass2 : anonymousClassList2) {
					List<UMLAnonymousClass> matches = filterBasedOnAttributeAndOperationSignatures(anonymousClass2, anonymousClassList1);
					if(matches.size() == 1) {
						UMLAnonymousClass anonymousClass1 = matches.get(0);
						boolean alreadyProcessed = false;
						for(UMLAnonymousClassDiff anonymousClassDiff : this.anonymousClassDiffs) {
							if(anonymousClassDiff.getOriginalClass().equals(anonymousClass1) && anonymousClassDiff.getNextClass().equals(anonymousClass2)) {
								alreadyProcessed = true;
								break;
							}
						}
						if(alreadyProcessed)
							continue;
						UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(anonymousClass1, anonymousClass2, classDiff, modelDiff);
						anonymousClassDiff.process();
						List<UMLOperationBodyMapper> matchedOperationMappers = anonymousClassDiff.getOperationBodyMapperList();
						this.refactorings.addAll(anonymousClassDiff.getRefactorings());
						this.anonymousClassDiffs.add(anonymousClassDiff);
						if(classDiff != null) {
							classDiff.anonymousClassesMatched(anonymousClass1, anonymousClass2);
						}
						for(UMLOperationBodyMapper mapper : matchedOperationMappers) {
							addAllMappings(mapper.mappings);
						}
					}
				}
			}
		}
	}

	private void processRemainingAnonymousClasses(UMLAbstractClassDiff classDiff,
			List<UMLAnonymousClass> anonymousClassList1, List<AnonymousClassDeclarationObject> allAnonymousClassDeclarations1,
			List<UMLAnonymousClass> anonymousClassList2, List<AnonymousClassDeclarationObject> allAnonymousClassDeclarations2) throws RefactoringMinerTimedOutException {
		if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT) && anonymousClassList1.size() > 0 && anonymousClassList2.size() > 0) {
			if(anonymousClassList1.size() == anonymousClassList2.size() &&
					allAnonymousClassDeclarations1.size() < anonymousClassList1.size() && allAnonymousClassDeclarations2.size() < anonymousClassList2.size()) {
				for(int i=0; i<anonymousClassList1.size(); i++) {
					UMLAnonymousClass anonymousClass1 = anonymousClassList1.get(i);
					UMLAnonymousClass anonymousClass2 = anonymousClassList2.get(i);
					if(containsAnonymousClassDeclarationObjectForAnonymous(allAnonymousClassDeclarations1, anonymousClass1) ||
							containsAnonymousClassDeclarationObjectForAnonymous(allAnonymousClassDeclarations2, anonymousClass2)) {
						continue;
					}
					boolean alreadyProcessed = false;
					for(UMLAnonymousClassDiff anonymousClassDiff : this.anonymousClassDiffs) {
						if(anonymousClassDiff.getOriginalClass().equals(anonymousClass1) && anonymousClassDiff.getNextClass().equals(anonymousClass2)) {
							alreadyProcessed = true;
							break;
						}
					}
					if(alreadyProcessed)
						continue;
					UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(anonymousClass1, anonymousClass2, classDiff, modelDiff);
					anonymousClassDiff.process();
					List<UMLOperationBodyMapper> matchedOperationMappers = anonymousClassDiff.getOperationBodyMapperList();
					if(matchedOperationMappers.size() > 0 || anonymousClassDiff.getCommonAtrributes().size() > 0) {
						this.refactorings.addAll(anonymousClassDiff.getRefactorings());
						this.anonymousClassDiffs.add(anonymousClassDiff);
						if(classDiff != null) {
							classDiff.anonymousClassesMatched(anonymousClass1, anonymousClass2);
						}
						for(UMLOperationBodyMapper mapper : matchedOperationMappers) {
							addAllMappings(mapper.mappings);
						}
					}
				}
			}
			else if(anonymousClassList1.size() < anonymousClassList2.size() &&
					allAnonymousClassDeclarations1.size() < anonymousClassList1.size() && allAnonymousClassDeclarations2.size() < anonymousClassList2.size()) {
				Set<UMLAnonymousClass> matched1 = new HashSet<>();
				Set<UMLAnonymousClass> matched2 = new HashSet<>();
				collectMatchedAnonymousClasses(matched1, matched2);
				for(int i=0; i<anonymousClassList1.size(); i++) {
					UMLAnonymousClass anonymousClass1 = anonymousClassList1.get(i);
					if(matched1.contains(anonymousClass1)) {
						continue;
					}
					for(UMLAnonymousClass anonymousClass2 : preferInsideMappedStatements(anonymousClass1, anonymousClassList2, true)) {
						if(matched1.contains(anonymousClass1) || matched2.contains(anonymousClass2)) {
							continue;
						}
						if(containsAnonymousClassDeclarationObjectForAnonymous(allAnonymousClassDeclarations1, anonymousClass1) ||
								containsAnonymousClassDeclarationObjectForAnonymous(allAnonymousClassDeclarations2, anonymousClass2)) {
							continue;
						}
						String longestCommonPrefix = PrefixSuffixUtils.longestCommonPrefix(anonymousClass1.getName(), anonymousClass2.getName());
						String longestCommonSuffix = PrefixSuffixUtils.longestCommonSuffix(anonymousClass1.getName(), anonymousClass2.getName());
						String concat = longestCommonPrefix;
						if(longestCommonPrefix.endsWith(".") && longestCommonSuffix.startsWith(".")) {
							concat = concat + longestCommonSuffix.substring(1);
						}
						else {
							concat = concat + longestCommonSuffix;
						}
						if(anonymousClass1.getName().equals(anonymousClass2.getName()) ||
								((concat.equals(anonymousClass2.getName()) || concat.equals(anonymousClass1.getName())) &&
								!containsAnonymousWithName(anonymousClassList2, anonymousClass1.getName()) && !containsAnonymousWithName(anonymousClassList1, anonymousClass2.getName()))) {
							UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(anonymousClass1, anonymousClass2, classDiff, modelDiff);
							anonymousClassDiff.process();
							List<UMLOperationBodyMapper> matchedOperationMappers = anonymousClassDiff.getOperationBodyMapperList();
							if(matchedOperationMappers.size() > 0 || anonymousClassDiff.getCommonAtrributes().size() > 0) {
								this.refactorings.addAll(anonymousClassDiff.getRefactorings());
								this.anonymousClassDiffs.add(anonymousClassDiff);
								matched1.add(anonymousClass1);
								matched2.add(anonymousClass2);
								if(classDiff != null) {
									classDiff.anonymousClassesMatched(anonymousClass1, anonymousClass2);
								}
								for(UMLOperationBodyMapper mapper : matchedOperationMappers) {
									addAllMappings(mapper.mappings);
								}
							}
						}
					}
				}
			}
			else if(anonymousClassList1.size() > anonymousClassList2.size() &&
					allAnonymousClassDeclarations1.size() < anonymousClassList1.size() && allAnonymousClassDeclarations2.size() < anonymousClassList2.size()) {
				Set<UMLAnonymousClass> matched1 = new HashSet<>();
				Set<UMLAnonymousClass> matched2 = new HashSet<>();
				collectMatchedAnonymousClasses(matched1, matched2);
				for(int j=0; j<anonymousClassList2.size(); j++) {
					UMLAnonymousClass anonymousClass2 = anonymousClassList2.get(j);
					if(matched2.contains(anonymousClass2)) {
						continue;
					}
					for(UMLAnonymousClass anonymousClass1 : preferInsideMappedStatements(anonymousClass2, anonymousClassList1, false)) {
						if(matched1.contains(anonymousClass1) || matched2.contains(anonymousClass2)) {
							continue;
						}
						if(containsAnonymousClassDeclarationObjectForAnonymous(allAnonymousClassDeclarations1, anonymousClass1) ||
								containsAnonymousClassDeclarationObjectForAnonymous(allAnonymousClassDeclarations2, anonymousClass2)) {
							continue;
						}
						String longestCommonPrefix = PrefixSuffixUtils.longestCommonPrefix(anonymousClass1.getName(), anonymousClass2.getName());
						String longestCommonSuffix = PrefixSuffixUtils.longestCommonSuffix(anonymousClass1.getName(), anonymousClass2.getName());
						String concat = longestCommonPrefix;
						if(longestCommonPrefix.endsWith(".") && longestCommonSuffix.startsWith(".")) {
							concat = concat + longestCommonSuffix.substring(1);
						}
						else {
							concat = concat + longestCommonSuffix;
						}
						if(anonymousClass1.getName().equals(anonymousClass2.getName()) ||
								((concat.equals(anonymousClass2.getName()) || concat.equals(anonymousClass1.getName())) &&
								!containsAnonymousWithName(anonymousClassList2, anonymousClass1.getName()) && !containsAnonymousWithName(anonymousClassList1, anonymousClass2.getName()))) {
							UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(anonymousClass1, anonymousClass2, classDiff, modelDiff);
							anonymousClassDiff.process();
							List<UMLOperationBodyMapper> matchedOperationMappers = anonymousClassDiff.getOperationBodyMapperList();
							if(matchedOperationMappers.size() > 0 || anonymousClassDiff.getCommonAtrributes().size() > 0) {
								this.refactorings.addAll(anonymousClassDiff.getRefactorings());
								this.anonymousClassDiffs.add(anonymousClassDiff);
								matched1.add(anonymousClass1);
								matched2.add(anonymousClass2);
								if(classDiff != null) {
									classDiff.anonymousClassesMatched(anonymousClass1, anonymousClass2);
								}
								for(UMLOperationBodyMapper mapper : matchedOperationMappers) {
									addAllMappings(mapper.mappings);
								}
							}
						}
					}
				}
			}
		}
	}

	//the anonymous classes already matched by this mapper, i.e., through the mapped statements declaring them, are not matched again by their names
	private void collectMatchedAnonymousClasses(Set<UMLAnonymousClass> matched1, Set<UMLAnonymousClass> matched2) {
		for(UMLAnonymousClassDiff anonymousClassDiff : this.anonymousClassDiffs) {
			matched1.add((UMLAnonymousClass)anonymousClassDiff.getOriginalClass());
			matched2.add((UMLAnonymousClass)anonymousClassDiff.getNextClass());
		}
	}

	//the same-named anonymous classes declared in the statement mapped with the statement declaring the anonymous class come first,
	//i.e., the object literals of the same test, when several tests declare object literals with the same name
	private List<UMLAnonymousClass> preferInsideMappedStatements(UMLAnonymousClass anonymousClass, List<UMLAnonymousClass> candidates, boolean anonymousClassIsBefore) {
		List<UMLAnonymousClass> inside = new ArrayList<>();
		List<UMLAnonymousClass> others = new ArrayList<>();
		for(UMLAnonymousClass candidate : candidates) {
			UMLAnonymousClass anonymousClass1 = anonymousClassIsBefore ? anonymousClass : candidate;
			UMLAnonymousClass anonymousClass2 = anonymousClassIsBefore ? candidate : anonymousClass;
			boolean found = false;
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping.getFragment1().getLocationInfo().subsumes(anonymousClass1.getLocationInfo()) &&
						mapping.getFragment2().getLocationInfo().subsumes(anonymousClass2.getLocationInfo())) {
					found = true;
					break;
				}
			}
			if(found)
				inside.add(candidate);
			else
				others.add(candidate);
		}
		inside.addAll(others);
		return inside;
	}

	private boolean containsAnonymousClassDeclarationObjectForAnonymous(List<AnonymousClassDeclarationObject> list, UMLAnonymousClass anonymousClass) {
		for(AnonymousClassDeclarationObject object : list) {
			if(object.getLocationInfo().equals(anonymousClass.getLocationInfo()))
				return true;
		}
		return false;
	}

	//an anonymous class with a same-named counterpart is matched with it, never with a similarly named one,
	//i.e., api.teamSchema.object must not match api.teamDetailSchema.object, since api.team + Schema.object reproduces the first name
	private static boolean containsAnonymousWithName(List<UMLAnonymousClass> list, String name) {
		for(UMLAnonymousClass anonymousClass : list) {
			if(anonymousClass.getName().equals(name))
				return true;
		}
		return false;
	}

	//the variable exists in both versions, unless the unmatched statement uses it, i.e., hparams.update({"name": "model"}) merged into hparams = {"name": "model"} (texar 3201d1ad)
	private boolean variableInBothVersions(VariableDeclaration declaration, AbstractCodeFragment nonMappedLeaf, VariableDeclarationContainer container) {
		if(usesVariable(nonMappedLeaf, declaration)) {
			return false;
		}
		//let (model_dict, ...) = ... is in the scope of model_extra_dict_op = Some(PyDict::new(py)); matching let model_dict = PyDict::new(py); (pydantic 4c65dbda)
		if(variableInScope(nonMappedLeaf, declaration, container)) {
			return true;
		}
		//let child = ForegroundChild::spawn(command); and let child = if let ...; are used in the matched statements let mut child = child.map_err(...) (nushell 356e7bc0)
		Set<AbstractCodeFragment> statementsUsingVariable = declaration.getStatementsInScopeUsingVariable();
		for(AbstractCodeMapping mapping : mappings) {
			AbstractCodeFragment matched = statementsUsingVariable.contains(mapping.getFragment1()) ? mapping.getFragment2() :
				statementsUsingVariable.contains(mapping.getFragment2()) ? mapping.getFragment1() : null;
			if(matched != null && usesVariable(matched, declaration) && variableInScope(matched, declaration, container)) {
				return true;
			}
		}
		return false;
	}

	private static boolean usesVariable(AbstractCodeFragment statement, VariableDeclaration declaration) {
		return VariableDeclaration.namesUsedInScope(statement, declaration.getThisDot()).contains(declaration.getVariableName());
	}

	private static boolean variableInScope(AbstractCodeFragment statement, VariableDeclaration declaration, VariableDeclarationContainer container) {
		for(VariableDeclaration other : container.getVariableDeclarationsInScope(statement.getLocationInfo())) {
			if(other.getVariableName().equals(declaration.getVariableName()) && other.equalType(declaration)) {
				return true;
			}
		}
		return false;
	}

	private void detectExtractVariableWithinUnmatchedStatements(UMLOperation operation1, UMLOperation operation2)
			throws RefactoringMinerTimedOutException {
		Set<AbstractCodeFragment> leavesToBeRemovedT2 = new LinkedHashSet<>();
		for(AbstractCodeFragment statement : getNonMappedLeavesT2()) {
			temporaryVariableAssignment(statement, nonMappedLeavesT2);
			if(statement.getVariableDeclarations().size() > 0) {
				VariableDeclaration declaration = statement.getVariableDeclarations().get(0);
				AbstractExpression initializer = declaration.getInitializer();
				if(initializer != null && !StringBasedHeuristics.isFilledLater(declaration, LANG2) && (initializer.getMethodInvocations().size() > 0 || initializer.getCreations().size() > 0 || initializer.getTypeLiterals().size() > 0 ||
						initializer.getStringLiterals().size() > 0 || initializer.getCastExpressions().size() > 0 || initializer.getLambdas().size() > 0 || initializer.getInstanceofExpressions().size() > 0 || (initializer.getNumberLiterals().size() > 0 && !isDefaultValue(initializer.getString(), LANG2)))) {
					for(AbstractCodeFragment nonMappedLeaf1 : nonMappedLeavesT1) {
						boolean matchingVariableDeclaration = nonMappedLeaf1.declaresVariableWithSameInitializer(declaration);
						List<VariableDeclaration> declarations1 = nonMappedLeaf1.getVariableDeclarations();
						for(VariableDeclaration declaration1 : declarations1) {
							if(declaration1.getVariableName().equals(declaration.getVariableName()) && declaration1.equalType(declaration)) {
								matchingVariableDeclaration = true;
								break;
							}
						}
						String matchingString = null;
						if(!matchingVariableDeclaration && !containsAnonymousClass(nonMappedLeaf1.getString()) &&
								!nonMappedLeaf1.getString().endsWith(LANG1.ASSIGNMENT + initializer + LANG1.STATEMENT_TERMINATION) && !nonMappedLeaf1.getString().contains(LANG1.ASSIGNMENT + initializer + ".") &&
								(matchingString = matchingString(initializer, nonMappedLeaf1, LANG2)) != null &&
								!variableInBothVersions(declaration, nonMappedLeaf1, container1)) {
							UMLOperation inlinedOperation = callToInlinedMethod(nonMappedLeaf1);
							boolean matchingInlinedOperationLeaf = false;
							if(inlinedOperation != null) {
								List<AbstractCodeFragment> inlinedOperationLeaves = inlinedOperation.getBody().getCompositeStatement().getLeaves();
								for(AbstractCodeFragment inlinedOperationLeaf : inlinedOperationLeaves) {
									if(statement.getString().equals(inlinedOperationLeaf.getString())) {
										matchingInlinedOperationLeaf = true;
										break;
									}
								}
							}
							boolean anotherExtractVariableWithSameInitializer = false;
							for(Refactoring r : refactorings) {
								if(r instanceof ExtractVariableRefactoring) {
									ExtractVariableRefactoring extract = (ExtractVariableRefactoring)r;
									if(extract.getVariableDeclaration().getInitializer() != null && extract.getVariableDeclaration().getInitializer().getString().equals(initializer.getString()) &&
											!extract.getVariableDeclaration().getInitializer().getLocationInfo().equals(initializer.getLocationInfo())) {
										continue;
									}
									if(extract.getVariableDeclaration().getInitializer() != null && extract.getVariableDeclaration().getInitializer().getString().contains(initializer.getString())) {
										anotherExtractVariableWithSameInitializer = true;
										break;
									}
								}
							}
							if(!matchingInlinedOperationLeaf && !anotherExtractVariableWithSameInitializer) {
								ExtractVariableRefactoring ref = new ExtractVariableRefactoring(declaration, operation1, operation2, parentMapper != null);
								ref.addUnmatchedStatementReference(nonMappedLeaf1);
								List<LeafExpression> subExpressions = nonMappedLeaf1.findExpression(initializer.getString());
								if(subExpressions.isEmpty() && matchingString != null) {
									subExpressions = nonMappedLeaf1.findExpression(matchingString);
									if(subExpressions.isEmpty()) {
										subExpressions = nonMappedLeaf1.findExpression(matchingString + ".class");
									}
								}
								for(LeafExpression subExpression : subExpressions) {
									LeafMapping leafMapping = new LeafMapping(subExpression, initializer, operation1, operation2);
									ref.addSubExpressionMapping(leafMapping);
								}
								if(initializer.getString().contains(LANG2.STRING_CONCATENATION)) {
									String[] tokens = StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(initializer.getString());
									for(String token : tokens) {
										List<LeafExpression> concatenatedSubExpressions = nonMappedLeaf1.findExpression(token);
										for(LeafExpression subExpression : concatenatedSubExpressions) {
											LeafMapping leafMapping = new LeafMapping(subExpression, initializer, operation1, operation2);
											ref.addSubExpressionMapping(leafMapping);
										}
									}
								}
								if(!refactorings.contains(ref)) {
									refactorings.add(ref);
									leavesToBeRemovedT2.add(statement);
								}
							}
						}
					}
				}
			}
		}
		nonMappedLeavesT2.removeAll(leavesToBeRemovedT2);
	}

	//the default value assigned before the conditional overriding it and the overriding value merged into one conditional expression,
	//i.e., this._x = 7 * 24 * 3600 * 1000; if (params.config.x !== undefined) { this._x = params.config.x; } and this.x = params.config?.x ?? 7 * 24 * 3600 * 1000;
	//where the overriding assignment is mapped and the default value becomes an operand of the conditional expression (matrix-js-sdk 17dc1bda megolm.js)
	private void detectConditionalOverridingDefaultValue() {
		for(AbstractCodeMapping mapping : new ArrayList<>(mappings)) {
			if(!(mapping instanceof LeafMapping))
				continue;
			AbstractCodeFragment override1 = mapping.getFragment1();
			AbstractCodeFragment statement2 = mapping.getFragment2();
			CompositeStatementObject conditional1 = conditionalWithSoleStatement(override1);
			if(conditional1 == null || !nonMappedInnerNodesT1.contains(conditional1))
				continue;
			String[] assignment1 = assignmentParts(override1, LANG1);
			String[] assignment2 = assignmentParts(statement2, LANG2);
			if(assignment1 == null || assignment2 == null)
				continue;
			Set<String> defaultValues2 = defaultOperands(statement2, assignment2[1], LANG2);
			for(AbstractCodeFragment default1 : getNonMappedLeavesT1()) {
				String[] defaultAssignment1 = assignmentParts(default1, LANG1);
				if(defaultAssignment1 != null && default1.getParent() == conditional1.getParent() &&
						default1.getLocationInfo().getStartOffset() < conditional1.getLocationInfo().getStartOffset() &&
						defaultAssignment1[0].equals(assignment1[0]) && defaultValues2.contains(defaultAssignment1[1])) {
					List<LeafExpression> expressions1 = default1.findExpression(defaultAssignment1[1]);
					List<LeafExpression> expressions2 = statement2.findExpression(defaultAssignment1[1]);
					if(expressions1.size() == 1 && expressions2.size() == 1) {
						ReplaceConditionalWithTernaryRefactoring refactoring = new ReplaceConditionalWithTernaryRefactoring(conditional1, statement2, container1, container2);
						refactoring.addSubExpressionMapping(new LeafMapping(expressions1.get(0), expressions2.get(0), container1, container2));
						refactorings.add(refactoring);
						break;
					}
				}
			}
		}
	}

	//the if statement without else branch whose only statement is the given one
	private static CompositeStatementObject conditionalWithSoleStatement(AbstractCodeFragment statement) {
		CompositeStatementObject parent = statement.getParent();
		if(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && parent.getStatements().size() == 1) {
			parent = parent.getParent();
		}
		if(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && parent.getStatements().size() == 1) {
			return parent;
		}
		return null;
	}

	//the assigned variable and the assigned value of a statement that is a single assignment, including the attribute assignments declaring attributes, i.e., this.x = v;,
	//or a single declaration with initializer
	private static String[] assignmentParts(AbstractCodeFragment statement, Constants LANG) {
		if(statement.getAssignments().size() == 1) {
			String assignment = statement.getAssignments().get(0).getString();
			int index = assignment.indexOf(LANG.ASSIGNMENT);
			if(index > 0 && statement.getString().startsWith(assignment))
				return new String[] {assignment.substring(0, index).strip(), assignment.substring(index + LANG.ASSIGNMENT.length()).strip()};
			return null;
		}
		if(statement.getAssignments().isEmpty() && statement.getVariableDeclarations().size() == 1) {
			VariableDeclaration declaration = statement.getVariableDeclarations().get(0);
			if(declaration.getInitializer() != null)
				return new String[] {declaration.getVariableName(), declaration.getInitializer().getString()};
		}
		return null;
	}

	//the operands a conditional expression covering the value yields when its condition does not hold, i.e., d in v ?? d, or a branch of c ? v : d
	private static Set<String> defaultOperands(AbstractCodeFragment statement, String value, Constants LANG) {
		Set<String> operands = new LinkedHashSet<>();
		for(TernaryOperatorExpression ternary : statement.getTernaryOperatorExpressions()) {
			if(ternary.getExpression().equals(value)) {
				operands.add(ternary.getThenExpression().getString());
				operands.add(ternary.getElseExpression().getString());
			}
		}
		String nullishCoalescing = " ?? ";
		if(LANG.equals(Constants.TYPESCRIPT) && value.contains(nullishCoalescing)) {
			for(LeafExpression infix : statement.getInfixExpressions()) {
				if(infix.getString().equals(value)) {
					operands.add(value.substring(value.lastIndexOf(nullishCoalescing) + nullishCoalescing.length()));
				}
			}
		}
		return operands;
	}

	private void detectInlineVariableWithinUnmatchedStatements(UMLOperation operation1, UMLOperation operation2)
			throws RefactoringMinerTimedOutException {
		Set<AbstractCodeFragment> leavesToBeRemovedT1 = new LinkedHashSet<>();
		for(AbstractCodeFragment statement : getNonMappedLeavesT1()) {
			inlinedVariableAssignment(statement, nonMappedLeavesT2);
			if(statement.getVariableDeclarations().size() > 0) {
				VariableDeclaration declaration = statement.getVariableDeclarations().get(0);
				AbstractExpression initializer = declaration.getInitializer();
				if(initializer != null && !StringBasedHeuristics.isFilledLater(declaration, LANG1) && (initializer.getMethodInvocations().size() > 0 || initializer.getCreations().size() > 0 || initializer.getTypeLiterals().size() > 0 ||
						initializer.getStringLiterals().size() > 0 || initializer.getCastExpressions().size() > 0 || initializer.getLambdas().size() > 0 || initializer.getInstanceofExpressions().size() > 0 || (initializer.getNumberLiterals().size() > 0 && !isDefaultValue(initializer.getString(), LANG1)))) {
					List<Pair<AbstractCodeMapping, Replacement>> renames = variableRenamesInInitializer(initializer);
					for(AbstractCodeFragment nonMappedLeaf2 : nonMappedLeavesT2) {
						boolean matchingVariableDeclaration = nonMappedLeaf2.declaresVariableWithSameInitializer(declaration);
						List<VariableDeclaration> declarations2 = nonMappedLeaf2.getVariableDeclarations();
						for(VariableDeclaration declaration2 : declarations2) {
							if(declaration2.getVariableName().equals(declaration.getVariableName()) && declaration2.equalType(declaration)) {
								matchingVariableDeclaration = true;
								break;
							}
						}
						String initializerAfterRename = null;
						String matchingString = null;
						if(!matchingVariableDeclaration && !containsAnonymousClass(nonMappedLeaf2.getString()) &&
								!nonMappedLeaf2.getString().endsWith(LANG2.ASSIGNMENT + initializer + LANG2.STATEMENT_TERMINATION) && !nonMappedLeaf2.getString().contains(LANG2.ASSIGNMENT + initializer + ".") &&
								((matchingString = matchingString(initializer, nonMappedLeaf2, LANG1)) != null || (initializerAfterRename = matchesWithOverlappingRenameVariable(initializer, renames, nonMappedLeaf2)) != null) &&
								existsMappingSubsumingBoth(statement, nonMappedLeaf2) && !variableInBothVersions(declaration, nonMappedLeaf2, container2)) {
							UMLOperation extractedOperation = callToExtractedMethod(nonMappedLeaf2);
							boolean matchingExtractedOperationLeaf = false;
							if(extractedOperation != null) {
								List<AbstractCodeFragment> extractedOperationLeaves = extractedOperation.getBody().getCompositeStatement().getLeaves();
								for(AbstractCodeFragment extractedOperationLeaf : extractedOperationLeaves) {
									if(statement.getString().equals(extractedOperationLeaf.getString())) {
										matchingExtractedOperationLeaf = true;
										break;
									}
								}
							}
							boolean anotherInlineVariableWithSameInitializer = false;
							for(Refactoring r : refactorings) {
								if(r instanceof InlineVariableRefactoring) {
									InlineVariableRefactoring inline = (InlineVariableRefactoring)r;
									if(inline.getVariableDeclaration().getInitializer() != null && inline.getVariableDeclaration().getInitializer().getString().equals(initializer.getString()) &&
											!inline.getVariableDeclaration().getInitializer().getLocationInfo().equals(initializer.getLocationInfo())) {
										continue;
									}
									if(inline.getVariableDeclaration().getInitializer() != null && inline.getVariableDeclaration().getInitializer().getString().contains(initializer.getString())) {
										anotherInlineVariableWithSameInitializer = true;
										break;
									}
								}
							}
								if(!matchingExtractedOperationLeaf && !anotherInlineVariableWithSameInitializer) {
									InlineVariableRefactoring ref = new InlineVariableRefactoring(declaration, operation1, operation2, parentMapper != null);
									ref.addUnmatchedStatementReference(nonMappedLeaf2);
									String initializerString = initializerAfterRename != null ? initializerAfterRename : initializer.getString();
									List<LeafExpression> subExpressions = nonMappedLeaf2.findExpression(initializerString);
									if(subExpressions.isEmpty()) {
										subExpressions = advancedAssertionMigrationMatcher().findAssertJTypeNarrowingExpressions(nonMappedLeaf2, initializerString);
									}
									if(subExpressions.isEmpty() && matchingString != null) {
										subExpressions = nonMappedLeaf2.findExpression(matchingString);
										if(subExpressions.isEmpty()) {
											subExpressions = nonMappedLeaf2.findExpression(matchingString + ".class");
										}
									}
									for(LeafExpression subExpression : subExpressions) {
										LeafMapping leafMapping = new LeafMapping(initializer, subExpression, operation1, operation2);
										ref.addSubExpressionMapping(leafMapping);
									}
									if(!refactorings.contains(ref)) {
										refactorings.add(ref);
										leavesToBeRemovedT1.add(statement);
									}
								}
						}
					}
					for(Refactoring r : new ArrayList<>(refactorings)) {
						if(r instanceof ReplaceLoopWithPipelineRefactoring) {
							ReplaceLoopWithPipelineRefactoring pipeline = (ReplaceLoopWithPipelineRefactoring)r;
							for(AbstractCodeFragment nonMappedLeaf2 : pipeline.getCodeFragmentsAfter()) {
								boolean matchingVariableDeclaration = false;
								List<VariableDeclaration> declarations2 = nonMappedLeaf2.getVariableDeclarations();
								for(VariableDeclaration declaration2 : declarations2) {
									if(declaration2.getVariableName().equals(declaration.getVariableName()) && declaration2.equalType(declaration)) {
										matchingVariableDeclaration = true;
										break;
									}
								}
								String initializerAfterRename = null;
								String matchingString = null;
								if(!matchingVariableDeclaration &&
										!nonMappedLeaf2.getString().endsWith(LANG2.ASSIGNMENT + initializer + LANG2.STATEMENT_TERMINATION) &&
										((matchingString = matchingString(initializer, nonMappedLeaf2, LANG1)) != null || (initializerAfterRename = matchesWithOverlappingRenameVariable(initializer, renames, nonMappedLeaf2)) != null) &&
										existsMappingSubsumingBoth(statement, nonMappedLeaf2)) {
									boolean anotherInlineVariableWithSameInitializer = false;
									for(Refactoring r2 : refactorings) {
										if(r2 instanceof InlineVariableRefactoring) {
											InlineVariableRefactoring inline = (InlineVariableRefactoring)r2;
											if(inline.getVariableDeclaration().getInitializer().getString().equals(initializer.getString()) &&
													!inline.getVariableDeclaration().getInitializer().getLocationInfo().equals(initializer.getLocationInfo())) {
												continue;
											}
											if(inline.getVariableDeclaration().getInitializer().getString().contains(initializer.getString())) {
												anotherInlineVariableWithSameInitializer = true;
												break;
											}
										}
									}
									if(!anotherInlineVariableWithSameInitializer) {
										InlineVariableRefactoring ref = new InlineVariableRefactoring(declaration, operation1, operation2, parentMapper != null);
										ref.addUnmatchedStatementReference(nonMappedLeaf2);
										List<LeafExpression> subExpressions = nonMappedLeaf2.findExpression(initializerAfterRename != null ? initializerAfterRename : initializer.getString());
										if(subExpressions.isEmpty() && matchingString != null) {
											subExpressions = nonMappedLeaf2.findExpression(matchingString);
											if(subExpressions.isEmpty()) {
												subExpressions = nonMappedLeaf2.findExpression(matchingString + ".class");
											}
										}
										for(LeafExpression subExpression : subExpressions) {
											LeafMapping leafMapping = new LeafMapping(initializer, subExpression, operation1, operation2);
											ref.addSubExpressionMapping(leafMapping);
										}
										if(!refactorings.contains(ref)) {
											refactorings.add(ref);
											leavesToBeRemovedT1.add(statement);
										}
									}
								}
							}
						}
					}
				}
			}
		}
		nonMappedLeavesT1.removeAll(leavesToBeRemovedT1);
	}

	private String matchingString(AbstractExpression initializer, AbstractCodeFragment nonMappedLeaf, Constants LANG) {
		String string = initializer.getString();
		if(nonMappedLeaf.getString().contains(string)) {
			return string;
		}
		if(string.contains(LANG.ASSIGNMENT)) {
			String afterAssignment = string.substring(string.indexOf(LANG.ASSIGNMENT) + LANG.ASSIGNMENT.length(), string.length());
			String initializerLambdaParameter = null;
			if(string.contains(LANG.LAMBDA_ARROW)) {
				initializerLambdaParameter = string.substring(0, string.indexOf(LANG.LAMBDA_ARROW));
			}
			if(nonMappedLeaf.getString().contains(afterAssignment)) {
				return afterAssignment;
			}
			if(initializerLambdaParameter != null) {
				for(LambdaExpressionObject lambda : nonMappedLeaf.getLambdas()) {
					for(String lambdaParameterName : lambda.getParameterNameList()) {
						String temp = ReplacementUtil.performReplacement(afterAssignment, initializerLambdaParameter, lambdaParameterName);
						if(nonMappedLeaf.getString().contains(temp)) {
							boolean skip = false;
							for(Refactoring r : refactorings) {
								if(r instanceof InlineVariableRefactoring) {
									InlineVariableRefactoring inline = (InlineVariableRefactoring)r;
									for(LeafMapping leafMapping : inline.getSubExpressionMappings()) {
										if(leafMapping.getFragment2().getLocationInfo().equals(lambda.getLocationInfo())) {
											skip = true;
											break;
										}
									}
								}
							}
							if(!skip) {
								VariableDeclaration v1 = null;
								for(LambdaExpressionObject l : initializer.getLambdas()) {
									v1 = l.getVariableDeclaration(initializerLambdaParameter);
									if(v1 != null) {
										break;
									}
								}		
								VariableDeclaration v2 = nonMappedLeaf.getVariableDeclaration(lambdaParameterName);
								if(v1 != null && v2 != null && !v1.getVariableName().equals(v2.getVariableName()) &&
										container1.getLocationInfo().getFilePath().equals(v1.getLocationInfo().getFilePath()) &&
										container2.getLocationInfo().getFilePath().equals(v2.getLocationInfo().getFilePath())) {
									UMLParameterDiff parameterDiff = new UMLParameterDiff(v1, v2, container1, container2, mappings, refactorings, classDiff);
									if(!parameterDiff.isEmpty()) {
										refactorings.addAll(parameterDiff.getRefactorings());
									}
								}
								return lambda.getString();
							}
						}
					}
				}
			}
		}
		else if(string.contains(" instanceof ")) {
			String afterInstanceOf = string.substring(string.indexOf(" instanceof ") + " instanceof ".length(), string.length());
			if(nonMappedLeaf.getString().contains(afterInstanceOf)) {
				return afterInstanceOf;
			}
		}
		return null;
	}

	private void processCodeBlocksBetweenComments(List<AbstractCodeFragment> leaves1,
			List<AbstractCodeFragment> leaves2, boolean isomorphic, CodeBlockBetweenComments block1,
			CodeBlockBetweenComments block2) throws RefactoringMinerTimedOutException {
		List<AbstractCodeFragment> l1 = new ArrayList<AbstractCodeFragment>(block1.getLeaves());
		List<AbstractCodeFragment> l2 = new ArrayList<AbstractCodeFragment>(block2.getLeaves());
		int mappingCount = mappings.size();
		processLeaves(l1, l2, new LinkedHashMap<String, String>(), isomorphic);
		if(mappings.size() > mappingCount) {
			for(AbstractCodeFragment leaf1 : block1.getLeaves()) {
				if(alreadyMatched1(leaf1)) {
					leaves1.remove(leaf1);
				}
			}
			for(AbstractCodeFragment leaf2 : block2.getLeaves()) {
				if(alreadyMatched2(leaf2)) {
					leaves2.remove(leaf2);
				}
			}
		}
	}

	//the Java switch is replaced with the Kotlin when, i.e., switch(x) { case A: ... case B: ... } -> when(x) { A -> {...} B -> {...} },
	//where the switch cases are mapped to the conditions of the when entries with the same constant
	private void matchSwitchCasesWithWhenEntries(List<AbstractCodeFragment> leaves1, List<AbstractCodeFragment> leaves2) {
		for(AbstractCodeMapping whenMapping : new ArrayList<>(this.mappings)) {
			if(!(whenMapping instanceof CompositeStatementObjectMapping) ||
					!whenMapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT) ||
					!whenMapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_STATEMENT))
				continue;
			CompositeStatementObject switch1 = (CompositeStatementObject)whenMapping.getFragment1();
			CompositeStatementObject when2 = (CompositeStatementObject)whenMapping.getFragment2();
			for(AbstractStatement statement1 : switch1.getStatements()) {
				if(!statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_CASE) || !leaves1.contains(statement1) ||
						!statement1.getString().startsWith(LANG1.CASE_SPACE))
					continue;
				String caseExpression = statement1.getString().substring(LANG1.CASE_SPACE.length(), statement1.getString().lastIndexOf(":"));
				for(AbstractStatement statement2 : when2.getStatements()) {
					if(!statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY))
						continue;
					AbstractExpression condition2 = ((CompositeStatementObject)statement2).getExpressions().stream()
							.filter(e -> e.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY_CONDITION) && e.getString().equals(caseExpression))
							.findFirst().orElse(null);
					if(condition2 != null && leaves2.contains(condition2)) {
						addMapping(new LeafMapping(statement1, condition2, container1, container2));
						leaves1.remove(statement1);
						leaves2.remove(condition2);
						break;
					}
				}
			}
		}
	}

	//the unmatched entries of two mapped when statements are matched through their conditions, i.e., is ClassObj -> {...} and is ClassDumpRecord -> {...}
	private void matchWhenEntriesThroughConditions(List<CompositeStatementObject> innerNodes1, List<CompositeStatementObject> innerNodes2, Map<String, String> parameterToArgumentMap) throws RefactoringMinerTimedOutException {
		for(AbstractCodeMapping whenMapping : new ArrayList<>(this.mappings)) {
			if(!(whenMapping instanceof CompositeStatementObjectMapping) ||
					!whenMapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_STATEMENT) ||
					!whenMapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_STATEMENT))
				continue;
			Map<AbstractCodeFragment, CompositeStatementObject> entries1 = unmatchedWhenEntriesByCondition((CompositeStatementObject)whenMapping.getFragment1(), innerNodes1);
			Map<AbstractCodeFragment, CompositeStatementObject> entries2 = unmatchedWhenEntriesByCondition((CompositeStatementObject)whenMapping.getFragment2(), innerNodes2);
			if(entries1.isEmpty() || entries2.isEmpty())
				continue;
			List<AbstractCodeMapping> before = new ArrayList<>(this.mappings);
			processLeaves(new ArrayList<>(entries1.keySet()), new ArrayList<>(entries2.keySet()), parameterToArgumentMap, false);
			for(AbstractCodeMapping conditionMapping : new ArrayList<>(this.mappings)) {
				if(before.contains(conditionMapping))
					continue;
				CompositeStatementObject entry1 = entries1.get(conditionMapping.getFragment1());
				CompositeStatementObject entry2 = entries2.get(conditionMapping.getFragment2());
				if(entry1 != null && entry2 != null && innerNodes1.contains(entry1) && innerNodes2.contains(entry2)) {
					addMapping(createCompositeMapping(entry1, entry2, parameterToArgumentMap, 0));
					innerNodes1.remove(entry1);
					innerNodes2.remove(entry2);
				}
			}
		}
	}

	private static Map<AbstractCodeFragment, CompositeStatementObject> unmatchedWhenEntriesByCondition(CompositeStatementObject when, List<CompositeStatementObject> innerNodes) {
		Map<AbstractCodeFragment, CompositeStatementObject> entries = new LinkedHashMap<>();
		for(AbstractStatement statement : when.getStatements()) {
			if(statement instanceof CompositeStatementObject entry && entry.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY) && innerNodes.contains(entry)) {
				List<AbstractExpression> conditions = entry.getExpressions().stream()
						.filter(e -> e.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY_CONDITION)).toList();
				if(conditions.size() == 1) {
					entries.put(conditions.get(0), entry);
				}
			}
		}
		return entries;
	}

	//the Java if-else-if chain comparing the same expression with constants is replaced with the Kotlin when with subject, i.e.,
	//if(x == A) {...} else if(x == B) {...} -> when(x) { A -> {...} B -> {...} }, where the first if is mapped to the when,
	//the else-if statements are mapped to the when entries, and the constants are mapped to the conditions of the when entries
	private void matchElseIfChainWithWhenEntries(List<CompositeStatementObject> innerNodes1, List<CompositeStatementObject> innerNodes2, List<AbstractCodeFragment> leaves2,
			Map<String, String> parameterToArgumentMap) {
		for(AbstractCodeMapping whenMapping : new ArrayList<>(this.mappings)) {
			if(!(whenMapping instanceof CompositeStatementObjectMapping) ||
					!whenMapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) ||
					!whenMapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_STATEMENT))
				continue;
			CompositeStatementObject when2 = (CompositeStatementObject)whenMapping.getFragment2();
			if(when2.getExpressions().size() != 1)
				continue;
			String subject = when2.getExpressions().get(0).getString();
			CompositeStatementObject if1 = (CompositeStatementObject)whenMapping.getFragment1();
			while(if1 != null) {
				String condition1 = if1.getExpressions().size() == 1 ? if1.getExpressions().get(0).getString() : "";
				for(AbstractStatement statement2 : when2.getStatements()) {
					if(!(statement2 instanceof CompositeStatementObject entry2) || !entry2.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY))
						continue;
					List<AbstractExpression> conditions2 = entry2.getExpressions().stream()
							.filter(e -> e.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY_CONDITION)).collect(Collectors.toList());
					if(conditions2.size() != 1 || !leaves2.contains(conditions2.get(0)))
						continue;
					AbstractExpression condition2 = conditions2.get(0);
					String caseExpression = condition2.getString();
					if(!condition1.equals(subject + " == " + caseExpression) && !condition1.equals(caseExpression + " == " + subject))
						continue;
					if(if1 != whenMapping.getFragment1()) {
						if(!innerNodes2.contains(entry2))
							continue;
						CompositeStatementObjectMapping mapping = createCompositeMapping(if1, entry2, parameterToArgumentMap, 0);
						addMapping(mapping);
						innerNodes1.remove(if1);
						innerNodes2.remove(entry2);
					}
					//the condition of the when entry is the constant itself
					List<LeafExpression> subExpressions1 = if1.getExpressions().get(0).findExpression(caseExpression);
					if(subExpressions1.size() == 1) {
						addMapping(new LeafMapping(subExpressions1.get(0), condition2, container1, container2));
					}
					leaves2.remove(condition2);
					break;
				}
				//the else-if statement
				CompositeStatementObject elseIf1 = null;
				if(if1.getStatements().size() == 2 && if1.getStatements().get(1) instanceof CompositeStatementObject else1 &&
						else1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && innerNodes1.contains(else1)) {
					elseIf1 = else1;
				}
				if1 = elseIf1;
			}
		}
	}

	private boolean ifToSwitch(AbstractCodeFragment parent1, AbstractCodeFragment parent2) {
		if(parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT)) {
			return true;
		}
		else if(parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT) && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			return true;
		}
		return false;
	}

	private boolean elseWithoutBlockBecomingElseWithBlock(CompositeStatementObject parent1, CompositeStatementObject parent2) {
		if(parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			CompositeStatementObject grandParent2 = parent2.getParent();
			for(AbstractCodeMapping mapping : this.mappings) {
				if(mapping.getFragment1().equals(parent1) && mapping.getFragment2().equals(grandParent2)) {
					return true;
				}
			}
		}
		else if(parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			CompositeStatementObject grandParent1 = parent1.getParent();
			for(AbstractCodeMapping mapping : this.mappings) {
				if(mapping.getFragment1().equals(grandParent1) && mapping.getFragment2().equals(parent2)) {
					return true;
				}
			}
		}
		return false;
	}

	//runs before the comment diff, which uses the commented and uncommented statements; a comment with the same text in the other version is not commented or uncommented code
	private void checkUnmatchedStatementsBeingCommented(List<UMLComment> comments1, List<UMLComment> comments2) {
		//the comments are filtered only for the side with unmatched statements to compare with
		List<UMLComment> uniqueComments1 = nonMappedLeavesT2.size() > 0 ? commentsWithoutSameText(comments1, comments2) : Collections.emptyList();
		List<UMLComment> uniqueComments2 = nonMappedLeavesT1.size() > 0 ? commentsWithoutSameText(comments2, comments1) : Collections.emptyList();
		// check if unmatched statements from left side have been commented
		if(uniqueComments2.size() > 0 && nonMappedLeavesT1.size() > 0) {
			for(UMLComment comment : uniqueComments2) {
				Optional<String> code = comment.getCodeStatement();
				if(code.isPresent()) {
					String nodeAsString = code.get();
					Set<AbstractCodeFragment> matchingNodes1 = new LinkedHashSet<AbstractCodeFragment>();
					for(AbstractCodeFragment leaf1 : nonMappedLeavesT1) {
						if(leaf1.getString().equals(nodeAsString)) {
							matchingNodes1.add(leaf1);
						}
					}
					if(matchingNodes1.size() > 1) {
						matchingNodes1.removeIf(leaf1 -> !mappedParents(leaf1.getParent(), comment.getParent()));
					}
					if(matchingNodes1.size() == 1) {
						commentedCode.add(Pair.of(matchingNodes1.iterator().next(), comment));
					}
				}
			}
		}
		// check if unmatched statements from right side have been uncommented
		if(uniqueComments1.size() > 0 && nonMappedLeavesT2.size() > 0) {
			//List<ASTNode>
			for(UMLComment comment : uniqueComments1) {
				Optional<String> code = comment.getCodeStatement();
				if(code.isPresent()) {
					String nodeAsString = code.get();
					Set<AbstractCodeFragment> matchingNodes2 = new LinkedHashSet<AbstractCodeFragment>();
					for(AbstractCodeFragment leaf2 : nonMappedLeavesT2) {
						if(leaf2.getString().equals(nodeAsString)) {
							matchingNodes2.add(leaf2);
						}
					}
					if(matchingNodes2.size() > 1) {
						matchingNodes2.removeIf(leaf2 -> !mappedParents(comment.getParent(), leaf2.getParent()));
					}
					if(matchingNodes2.size() == 1) {
						unCommentedCode.add(Pair.of(comment, matchingNodes2.iterator().next()));
					}
				}
			}
		}
	}

	//identical unmatched statements are told apart by the position of the commented code, i.e., throw new PathIsExploredException(); commented out within the mapped if statement
	private boolean mappedParents(CompositeStatementObject parent1, CompositeStatementObject parent2) {
		if(parent1 == null || parent2 == null) {
			return false;
		}
		if(parent1.getParent() == null && parent2.getParent() == null) {
			return true;
		}
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment1().equals(parent1) && mapping.getFragment2().equals(parent2)) {
				return true;
			}
		}
		return false;
	}

	private static List<UMLComment> commentsWithoutSameText(List<UMLComment> comments, List<UMLComment> otherComments) {
		Set<String> otherTexts = new LinkedHashSet<String>();
		for(UMLComment otherComment : otherComments) {
			otherTexts.add(otherComment.getText());
		}
		List<UMLComment> uniqueComments = new ArrayList<UMLComment>();
		for(UMLComment comment : comments) {
			if(!otherTexts.contains(comment.getText())) {
				uniqueComments.add(comment);
			}
		}
		return uniqueComments;
	}

	private boolean existsMappingSubsumingBoth(AbstractCodeFragment nonMappedLeaf1, AbstractCodeFragment nonMappedLeaf2) {
		if((nonMappedLeaf1.getParent() != null && nonMappedLeaf1.getParent().getParent() == null) || (nonMappedLeaf2.getParent() != null && nonMappedLeaf2.getParent().getParent() == null)) {
			return true;
		}
		for(AbstractCodeMapping mapping : getMappings()) {
			if(mapping.getFragment1().getLocationInfo().subsumes(nonMappedLeaf1.getLocationInfo()) && mapping.getFragment2().getLocationInfo().subsumes(nonMappedLeaf2.getLocationInfo())) {
				if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_STATEMENT)) {
					CompositeStatementObject parent1 = nonMappedLeaf1.getParent();
					while(parent1 != null) {
						if(parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY)) {
							break;
						}
						parent1 = parent1.getParent();
					}
					CompositeStatementObject parent2 = nonMappedLeaf2.getParent();
					while(parent2 != null) {
						if(parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY)) {
							break;
						}
						parent2 = parent2.getParent();
					}
					if(!this.containsMapping(parent1, parent2)) {
						break;
					}
				}
				return true;
			}
		}
		return false;
	}

	//the variable renames of the mappings, whose original name appears in the initializer
	private List<Pair<AbstractCodeMapping, Replacement>> variableRenamesInInitializer(AbstractExpression initializer) {
		List<Pair<AbstractCodeMapping, Replacement>> renames = new ArrayList<>();
		for(AbstractCodeMapping mapping : getMappings()) {
			for(Replacement r : mapping.getReplacements()) {
				if(r.getType().equals(ReplacementType.VARIABLE_NAME) && initializer.getString().contains(r.getBefore())) {
					renames.add(Pair.of(mapping, r));
				}
			}
		}
		return renames;
	}

	private String matchesWithOverlappingRenameVariable(AbstractExpression initializer, List<Pair<AbstractCodeMapping, Replacement>> renames, AbstractCodeFragment nonMappedLeaf2) {
		for(Pair<AbstractCodeMapping, Replacement> rename : renames) {
			if(rename.getLeft().getFragment2().getLocationInfo().subsumes(nonMappedLeaf2.getLocationInfo())) {
				String temp = ReplacementUtil.performReplacement(initializer.getString(), rename.getRight().getBefore(), rename.getRight().getAfter());
				if(nonMappedLeaf2.getString().contains(temp)) {
					return temp;
				}
			}
		}
		return null;
	}

	private void handleAssertThrowsLambda(List<AbstractCodeFragment> leaves1, List<AbstractCodeFragment> leaves2,
			List<CompositeStatementObject> innerNodes2, List<LambdaExpressionObject> lambdas2, UMLOperation operation2) {
		Set<AbstractCodeFragment> lambdaFragments = new LinkedHashSet<AbstractCodeFragment>();
		if(lambdas2.size() == 1) {
			for(AbstractCodeFragment leaf2 : leaves2) {
				if(leaf2.getLambdas().size() > 0) {
					lambdaFragments.add(leaf2);
					break;
				}
			}
		}
		else {
			for(AbstractCodeFragment leaf2 : leaves2) {
				if(leaf2.getLambdas().size() > 0) {
					boolean identicalLeaf1Found = false;
					for(AbstractCodeFragment leaf1 : leaves1) {
						if(leaf1.getString().equals(leaf2.getString())) {
							identicalLeaf1Found = true;
							break;
						}
					}
					if(identicalLeaf1Found) {
						continue;
					}
					lambdaFragments.add(leaf2);
				}
			}
		}
		for(AbstractCodeFragment lambdaFragment : lambdaFragments) {
			expandAnonymousAndLambdas(lambdaFragment, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, operation2, true);
		}
	}

	private boolean isTryBlock(AbstractCodeFragment child, CompositeStatementObject parent) {
		return parent.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) &&
				parent.getStatements().indexOf(child) != -1;
	}

	private boolean isFinallyBlock(AbstractCodeFragment child, CompositeStatementObject parent) {
		return parent.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) &&
				parent.getStatements().indexOf(child) != -1;
	}

	private boolean ifAddingElseIf(CompositeStatementObject parent) {
		for(AbstractCodeMapping mapping : ifAddingElseIf) {
			if(mapping.getFragment1().equals(parent) || mapping.getFragment2().equals(parent)) {
				return true;
			}
		}
		return false;
	}

	private boolean ifAddingElseIf(AbstractCodeMapping mapping) {
		if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
				mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			boolean hasElseIfBranch1 = hasElseIfBranch((CompositeStatementObject)mapping.getFragment1());
			boolean hasElseIfBranch2 = hasElseIfBranch((CompositeStatementObject)mapping.getFragment2());
			return hasElseIfBranch1 != hasElseIfBranch2;
		}
		return false;
	}

	private boolean ifBecomingElseIf(AbstractCodeMapping mapping) {
		AbstractCodeFragment fragment1 = mapping.getFragment1();
		AbstractCodeFragment fragment2 = mapping.getFragment2();
		return ifBecomingElseIf(fragment1, fragment2);
	}

	private boolean ifBecomingElseIf(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		if(fragment1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
				fragment2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			boolean isElseIf1 = isElseIfBranch(fragment1, fragment1.getParent());
			boolean isElseIf2 = isElseIfBranch(fragment2, fragment2.getParent());
			return isElseIf1 != isElseIf2;
		}
		return false;
	}

	//the inner nodes of a recursive processInnerNodes call may already be mapped to other statements (openneuro 066066e0, PR #1259)
	private boolean mappedToAnotherStatement(AbstractCodeFragment fragment2, AbstractCodeFragment fragment1) {
		for(AbstractCodeMapping mapping : this.mappings) {
			if(mapping.getFragment2().equals(fragment2) && !mapping.getFragment1().equals(fragment1)) {
				return true;
			}
		}
		return false;
	}

	private boolean isInvolvedInSplitConditional(AbstractCodeMapping mapping) {
		for(Refactoring r : this.refactorings) {
			if(r instanceof SplitConditionalRefactoring) {
				SplitConditionalRefactoring split = (SplitConditionalRefactoring)r;
				if(split.getOriginalConditional().equals(mapping.getFragment1()) && split.getSplitConditionals().contains(mapping.getFragment2())) {
					return true;
				}
			}
		}
		return false;
	}

	//the condition is within a statement, which is already mapped to the same statement,
	//i.e., if all && vals.iter().all(...) within let retained_outer_columns = ...; (nushell 60c9ed74)
	private boolean enclosedInStatementMappedToSameFragment(AbstractCodeMapping mapping) {
		for(AbstractCodeMapping previousMapping : this.mappings) {
			if(previousMapping != mapping && previousMapping.getFragment2().equals(mapping.getFragment2()) &&
					previousMapping.getFragment1().getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private boolean isSplitConditionalExpression(AbstractCodeMapping mapping) {
		for(Refactoring r : this.refactorings) {
			if(r instanceof SplitConditionalRefactoring) {
				SplitConditionalRefactoring split = (SplitConditionalRefactoring)r;
				if(split.getOriginalConditional() instanceof CompositeStatementObject) {
					CompositeStatementObject comp = (CompositeStatementObject)split.getOriginalConditional();
					if(comp.getExpressions().contains(mapping.getFragment1())) {
						return true;
					}
				}
			}
			if(r instanceof MergeConditionalRefactoring) {
				MergeConditionalRefactoring merge = (MergeConditionalRefactoring)r;
				for(AbstractCodeFragment fragment : merge.getMergedConditionals()) {
					if(fragment instanceof CompositeStatementObject) {
						CompositeStatementObject comp = (CompositeStatementObject)fragment;
						if(comp.getExpressions().contains(mapping.getFragment1())) {
							return true;
						}
					}
				}
			}
		}
		for(AbstractCodeMapping previousMapping : this.mappings) {
			for(Refactoring r : previousMapping.getRefactorings()) {
				if(r instanceof ExtractVariableRefactoring) {
					ExtractVariableRefactoring extract = (ExtractVariableRefactoring)r;
					if(mapping.getFragment2().getVariableDeclarations().contains(extract.getVariableDeclaration())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean nestedUnderSplitConditional(AbstractCodeMapping mapping) {
		for(Refactoring r : this.refactorings) {
			if(r instanceof SplitConditionalRefactoring) {
				SplitConditionalRefactoring split = (SplitConditionalRefactoring)r;
				boolean fragmentSubsumed1 = split.getOriginalConditional().getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo());
				boolean fragmentSubsumed2 = false;
				for(AbstractCodeFragment conditional2 : split.getSplitConditionals()) {
					if(conditional2.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
						fragmentSubsumed2 = true;
						break;
					}
				}
				if(fragmentSubsumed1 && fragmentSubsumed2) {
					return true;
				}
			}
		}
		return false;
	}

	public UMLOperationBodyMapper(AbstractCodeFragment fragment2,
			VariableDeclarationContainer container1, VariableDeclarationContainer container2,
			UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff) throws RefactoringMinerTimedOutException {
		this.classDiff = classDiff;
		this.modelDiff = modelDiff;
		this.container1 = container1;
		this.container2 = container2;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		if(container1.getBody() != null && fragment2 != null) {
			List<AbstractCodeFragment> leaves1 = new ArrayList<>(container1.getLeaves());
			List<AbstractCodeFragment> leaves2 = new ArrayList<AbstractCodeFragment>();
			leaves2.add(fragment2);
			processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), false);
		}
	}

	public UMLOperationBodyMapper(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2,
			VariableDeclarationContainer container1, VariableDeclarationContainer container2,
			UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff) throws RefactoringMinerTimedOutException {
		this.classDiff = classDiff;
		this.modelDiff = modelDiff;
		this.container1 = container1;
		this.container2 = container2;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		if(fragment1 != null && fragment2 != null) {
			List<AbstractCodeFragment> leaves1 = new ArrayList<AbstractCodeFragment>();
			leaves1.add(fragment1);
			List<AbstractCodeFragment> leaves2 = new ArrayList<AbstractCodeFragment>();
			leaves2.add(fragment2);
			processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), false);
		}
	}

	public UMLOperationBodyMapper(UMLAttribute removedAttribute, UMLAttribute addedAttribute, UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff) throws RefactoringMinerTimedOutException {
		this.classDiff = classDiff;
		this.modelDiff = modelDiff;
		this.container1 = removedAttribute;
		this.container2 = addedAttribute;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		AbstractExpression expression1 = removedAttribute.getVariableDeclaration().getInitializer();
		AbstractExpression expression2 = addedAttribute.getVariableDeclaration().getInitializer();
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		if(expression1 != null && expression2 != null) {
			List<AbstractExpression> leaves1 = new ArrayList<AbstractExpression>();
			leaves1.add(expression1);
			List<AbstractExpression> leaves2 = new ArrayList<AbstractExpression>();
			leaves2.add(expression2);
			processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), false);
		}
	}

	public UMLOperationBodyMapper(UMLInitializer initializer1, UMLInitializer initializer2, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		this.classDiff = classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.container1 = initializer1;
		this.container2 = initializer2;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		CompositeStatementObject composite1 = initializer1.getBody().getCompositeStatement();
		CompositeStatementObject composite2 = initializer2.getBody().getCompositeStatement();
		processCompositeStatements(composite1.getLeaves(), composite2.getLeaves(), composite1.getInnerNodes(), composite2.getInnerNodes());
		if(initializer1.getJavadoc() != null && initializer2.getJavadoc() != null) {
			UMLJavadocDiff diff = new UMLJavadocDiff(initializer1.getJavadoc(), initializer2.getJavadoc());
			this.javadocDiff = Optional.of(diff);
		}
		checkUnmatchedStatementsBeingCommented(initializer1.getComments(), initializer2.getComments());
		this.commentListDiff = new UMLCommentListDiff(initializer1.getComments(), initializer2.getComments(), this);
	}

	public UMLOperationBodyMapper(ModuleContainer container1, ModuleContainer container2, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		this.classDiff = classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.container1 = container1;
		this.container2 = container2;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		this.commentListDiff = new UMLCommentListDiff();
		Map<String, AbstractStatement> describeMap1 = container1.getDescribeMap();
		Map<String, AbstractStatement> describeMap2 = container2.getDescribeMap();
		//the lambda mappers of the tests add their anonymous class diffs to this mapper
		Set<UMLAnonymousClassDiff> anonymousClassDiffsBeforeTestSuites = new LinkedHashSet<>(anonymousClassDiffs);
		if(describeMap1.size() <= describeMap2.size()) {
			for(String key : describeMap1.keySet()) {
				AbstractStatement statement1 = describeMap1.get(key);
				if(describeMap2.containsKey(key)) {
					AbstractStatement statement2 = describeMap2.get(key);
					new TestSuiteMatcher(this).addTestSuiteMapping(statement1, statement2);
				}
				else {
					Map<String, AbstractStatement> nestedDescribeMap1 = nestedDescribeMap(statement1);
					for(String key2 : describeMap2.keySet()) {
						AbstractStatement statement2 = describeMap2.get(key2);
						Map<String, AbstractStatement> nestedDescribeMap2 = nestedDescribeMap(statement2);
						if(!nestedDescribeMap1.keySet().isEmpty() && nestedDescribeMap1.keySet().equals(nestedDescribeMap2.keySet())) {
							new TestSuiteMatcher(this).addTestSuiteMapping(statement1, statement2);
							break;
						}
					}
				}
			}
		}
		else {
			for(String key : describeMap2.keySet()) {
				AbstractStatement statement2 = describeMap2.get(key);
				if(describeMap1.containsKey(key)) {
					AbstractStatement statement1 = describeMap1.get(key);
					new TestSuiteMatcher(this).addTestSuiteMapping(statement1, statement2);
				}
				else {
					Map<String, AbstractStatement> nestedDescribeMap2 = nestedDescribeMap(statement2);
					for(String key1 : describeMap1.keySet()) {
						AbstractStatement statement1 = describeMap1.get(key1);
						Map<String, AbstractStatement> nestedDescribeMap1 = nestedDescribeMap(statement1);
						if(!nestedDescribeMap1.keySet().isEmpty() && nestedDescribeMap1.keySet().equals(nestedDescribeMap2.keySet())) {
							new TestSuiteMatcher(this).addTestSuiteMapping(statement1, statement2);
							break;
						}
					}
				}
			}
		}
		anonymousClassDiffs.retainAll(anonymousClassDiffsBeforeTestSuites);
		processCompositeStatements(container1.getLeaves(), container2.getLeaves(), container1.getInnerNodes(), container2.getInnerNodes());
		if(container1.getJavadoc() != null && container2.getJavadoc() != null) {
			UMLJavadocDiff diff = new UMLJavadocDiff(container1.getJavadoc(), container2.getJavadoc());
			this.javadocDiff = Optional.of(diff);
		}
		if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT)) {
			if(describeMap1.isEmpty() && describeMap2.isEmpty()) {
				processRemainingAnonymousClasses(classDiff, container1.getAnonymousClassList(), Collections.emptyList(), container2.getAnonymousClassList(), Collections.emptyList());
				if(container1.getAnonymousClassList().isEmpty() || container2.getAnonymousClassList().isEmpty()) {
					processRemainingAnonymousClassesInRandomOrder(classDiff, container1.getAnonymousClassListIncludingNested(), container2.getAnonymousClassListIncludingNested());
				}
			}
		}
		List<UMLComment> comments1 = container1.getComments();
		List<UMLComment> comments2 = container2.getComments();
		if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT)) {
			//the comments not matched within the code elements of the module can be matched at the module level,
			//e.g., comments in object literals without an anonymous class diff, or comments in code moved between code elements
			Set<UMLComment> matchedComments = Collections.newSetFromMap(new IdentityHashMap<UMLComment, Boolean>());
			if(classDiff != null) {
				for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
					collectMatchedComments(mapper, matchedComments);
				}
				if(classDiff instanceof UMLClassBaseDiff classBaseDiff && classBaseDiff.getTypeAliasListDiff().isPresent()) {
					collectMatchedComments(classBaseDiff.getTypeAliasListDiff().get(), matchedComments);
				}
			}
			collectMatchedComments(this, matchedComments);
			if(modelDiff != null) {
				//the classes of the module can be common, moved, or renamed (e.g., when the file is renamed),
				//or moved from or to another file, i.e., an object literal of a deleted file merged into this file
				List<UMLClassBaseDiff> classDiffs = new ArrayList<UMLClassBaseDiff>();
				classDiffs.addAll(modelDiff.getCommonClassDiffList());
				classDiffs.addAll(modelDiff.getClassMoveDiffList());
				classDiffs.addAll(modelDiff.getInnerClassMoveDiffList());
				classDiffs.addAll(modelDiff.getClassRenameDiffList());
				for(UMLClassBaseDiff nestedClassDiff : classDiffs) {
					if(nestedClassDiff != classDiff && (nestedClassDiff.getOriginalClass().getSourceFile().equals(container1.getLocationInfo().getFilePath()) ||
							nestedClassDiff.getNextClass().getSourceFile().equals(container2.getLocationInfo().getFilePath()))) {
						collectMatchedComments(nestedClassDiff, matchedComments);
					}
				}
			}
			comments1 = unmatchedComments(container1.getAllComments(), matchedComments);
			comments2 = unmatchedComments(container2.getAllComments(), matchedComments);
		}
		checkUnmatchedStatementsBeingCommented(comments1, comments2);
		UMLCommentListDiff commentListDiff = new UMLCommentListDiff(comments1, comments2, this);
		this.commentListDiff.append(commentListDiff);
	}

	private static List<UMLComment> unmatchedComments(List<UMLComment> comments, Set<UMLComment> matchedComments) {
		List<UMLComment> unmatched = new ArrayList<UMLComment>();
		for(UMLComment comment : comments) {
			if(!matchedComments.contains(comment)) {
				unmatched.add(comment);
			}
		}
		return unmatched;
	}

	private static void collectMatchedComments(UMLAbstractClassDiff classDiff, Set<UMLComment> matchedComments) {
		addCommonComments(classDiff.getCommentListDiff(), matchedComments);
		//the comments of the matched attributes are matched within the attributes, i.e., the members of an interface
		for(UMLAttributeDiff attributeDiff : classDiff.getAttributeDiffList()) {
			addCommonComments(attributeDiff.getCommentListDiff(), matchedComments);
		}
		for(Pair<UMLAttribute, UMLAttribute> pair : classDiff.getCommonAtrributes()) {
			addCommonComments(new UMLCommentListDiff(pair.getLeft().getComments(), pair.getRight().getComments()), matchedComments);
		}
		if(classDiff instanceof UMLClassBaseDiff classBaseDiff && classBaseDiff.getTypeAliasListDiff().isPresent()) {
			collectMatchedComments(classBaseDiff.getTypeAliasListDiff().get(), matchedComments);
		}
		for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
			collectMatchedComments(mapper, matchedComments);
		}
	}

	//the comments of the matched type aliases are matched within the type aliases, i.e., // eslint-disable-next-line ... in type MetadataPermission = | ... | ((...args: any[]) => boolean);
	//(pf2e 4a785a63 common/abstract/document.d.ts), as the identical type alias declarations are matched with their comments
	private static void collectMatchedComments(gr.uom.java.xmi.diff.UMLTypeAliasListDiff typeAliasListDiff, Set<UMLComment> matchedComments) {
		for(Pair<UMLTypeAlias, UMLTypeAlias> pair : typeAliasListDiff.getCommonTypeAliases()) {
			addCommonComments(new UMLCommentListDiff(pair.getLeft().getComments(), pair.getRight().getComments()), matchedComments);
		}
		for(gr.uom.java.xmi.diff.UMLTypeAliasDiff typeAliasDiff : typeAliasListDiff.getTypeAliasDiffs()) {
			addCommonComments(new UMLCommentListDiff(typeAliasDiff.getRemovedTypeAlias().getComments(), typeAliasDiff.getAddedTypeAlias().getComments()), matchedComments);
		}
	}

	private static void collectMatchedComments(UMLOperationBodyMapper mapper, Set<UMLComment> matchedComments) {
		addCommonComments(mapper.commentListDiff, matchedComments);
		if(mapper.typeAliasListDiff != null) {
			collectMatchedComments(mapper.typeAliasListDiff, matchedComments);
		}
		for(UMLAnonymousClassDiff anonymousClassDiff : mapper.getAnonymousClassDiffs()) {
			collectMatchedComments(anonymousClassDiff, matchedComments);
		}
		for(UMLOperationBodyMapper childMapper : mapper.getChildMappers()) {
			collectMatchedComments(childMapper, matchedComments);
		}
	}

	private static void addCommonComments(UMLCommentListDiff commentListDiff, Set<UMLComment> matchedComments) {
		if(commentListDiff != null) {
			for(Pair<UMLComment, UMLComment> pair : commentListDiff.getCommonComments()) {
				matchedComments.add(pair.getLeft());
				matchedComments.add(pair.getRight());
			}
		}
	}

	//the tests it('...', () => {...}) of the test suites describe('...', () => {...}) calling the added functions, matched by their path of names,
	//whose unmatched statements can be extracted to the added functions (see TestSuiteMatcher)
	public void matchTestsCallingAddedOperations(List<UMLOperation> addedOperations) throws RefactoringMinerTimedOutException {
		new TestSuiteMatcher(this).matchTestsCallingAddedOperations(addedOperations);
	}

	//the tests of the test suites of the module matched by their names, with the mapper of the suite holding each of them,
	//so that matchTestsCallingAddedOperations can take a test over
	private Map<AbstractStatement, Pair<UMLOperationBodyMapper, AbstractCodeMapping>> testMappingsInSuites = new IdentityHashMap<>();

	Map<AbstractStatement, Pair<UMLOperationBodyMapper, AbstractCodeMapping>> getTestMappingsInSuites() {
		return testMappingsInSuites;
	}

	void setNestedOperationMappers(List<UMLOperationBodyMapper> nestedOperationMappers) {
		this.nestedOperationMappers = nestedOperationMappers;
	}

	void setNestedClassDiffs(List<gr.uom.java.xmi.diff.UMLClassDiff> nestedClassDiffs) {
		this.nestedClassDiffs = nestedClassDiffs;
	}

	public Optional<gr.uom.java.xmi.diff.UMLTypeAliasListDiff> getTypeAliasListDiff() {
		return Optional.ofNullable(typeAliasListDiff);
	}

	//pairs the type aliases declared in the two bodies, and reports the renamed ones whose aliased type is the same
	public void diffTypeAliases(List<UMLTypeAlias> typeAliases1, List<UMLTypeAlias> typeAliases2) {
		if(typeAliases1.isEmpty() && typeAliases2.isEmpty()) {
			return;
		}
		this.typeAliasListDiff = new gr.uom.java.xmi.diff.UMLTypeAliasListDiff(typeAliases1, typeAliases2);
		for(gr.uom.java.xmi.diff.UMLTypeAliasDiff typeAliasDiff : typeAliasListDiff.getTypeAliasDiffs()) {
			if(typeAliasDiff.isNameChanged() && !typeAliasDiff.isTypeChanged()) {
				refactorings.add(new gr.uom.java.xmi.diff.RenameTypeAliasRefactoring(typeAliasDiff.getRemovedTypeAlias(), typeAliasDiff.getAddedTypeAlias()));
			}
		}
	}

	//the comments of the tests are matched by the comment diff of the module
	void clearCommentListDiff() {
		this.commentListDiff = new UMLCommentListDiff();
	}

	//the mapper of the callback of a matched test suite, whose nested test suites, tests and other statements are matched by TestSuiteMatcher
	UMLOperationBodyMapper(AbstractStatement suite1, AbstractStatement suite2, UMLOperationBodyMapper parentMapper) throws RefactoringMinerTimedOutException {
		LambdaExpressionObject lambda1 = suite1.getLambdas().get(0);
		LambdaExpressionObject lambda2 = suite2.getLambdas().get(0);
		this.parentMapper = parentMapper;
		this.argumentization = new Argumentization(parentMapper.argumentization);
		this.classDiff = parentMapper.classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.container1 = parentMapper.container1;
		this.container2 = parentMapper.container2;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.operationSignatureDiff = new UMLOperationDiff(lambda1, lambda2, classDiff);
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		this.lambdaBodyMapper = true;
		this.skipDataObjectDiffs = true;
		this.testCallbackMapper = true;
		//the comments of the tests are matched by the comment diff of the module
		this.commentListDiff = new UMLCommentListDiff();
		new TestSuiteMatcher(this).matchSuiteCallback(suite1, suite2);
	}

	protected UMLOperationBodyMapper(LambdaExpressionObject lambda1, LambdaExpressionObject lambda2, UMLOperationBodyMapper parentMapper) throws RefactoringMinerTimedOutException {
		this(lambda1, lambda2, parentMapper, false);
	}

	//a mapper of two callbacks only to compare them, i.e., the callbacks of two tests that may be renamed, whose anonymous class diffs are not added to this mapper
	UMLOperationBodyMapper callbackMapperForComparison(LambdaExpressionObject lambda1, LambdaExpressionObject lambda2) throws RefactoringMinerTimedOutException {
		Set<UMLAnonymousClassDiff> anonymousClassDiffsBefore = new LinkedHashSet<>(anonymousClassDiffs);
		UMLOperationBodyMapper callbackMapper = new UMLOperationBodyMapper(lambda1, lambda2, this, false);
		anonymousClassDiffs.retainAll(anonymousClassDiffsBefore);
		return callbackMapper;
	}

	//testCallback: the lambdas are the callbacks of a test it('...', () => {...}), i.e., the bodies of the test, matched as the bodies of operations
	UMLOperationBodyMapper(LambdaExpressionObject lambda1, LambdaExpressionObject lambda2, UMLOperationBodyMapper parentMapper, boolean testCallback) throws RefactoringMinerTimedOutException {
		this.parentMapper = parentMapper;
		//the callbacks within the callback of a test (i.e., withMcpContext(async (response, context) => {...})) are parts of the body of the test
		this.testCallbackMapper = testCallback || parentMapper.isTestCallbackMapper();
		this.skipDataObjectDiffs = parentMapper.skipDataObjectDiffs;
		this.argumentization = new Argumentization(parentMapper.argumentization);
		this.classDiff = parentMapper.classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.container1 = parentMapper.container1;
		this.container2 = parentMapper.container2;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.operationSignatureDiff =  new UMLOperationDiff(lambda1, lambda2, classDiff);
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		//the expression of a lambda with a body, the tail expression of a Rust closure body, is a leaf of its body
		if(lambda1.getExpression() != null && lambda2.getExpression() != null && lambda1.getBody() == null && lambda2.getBody() == null) {
			if(lambda1.toString().equals(lambda2.toString())) {
				this.identicalLambdaBodyMapper = true;
			}
			List<AbstractExpression> leaves1 = new ArrayList<AbstractExpression>();
			leaves1.add(lambda1.getExpression());
			List<AbstractExpression> leaves2 = new ArrayList<AbstractExpression>();
			leaves2.add(lambda2.getExpression());
			int anonymousMappers = this.anonymousClassDiffs.size();
			processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), false);
			if(this.anonymousClassDiffs.size() > anonymousMappers && parentMapper != null) {
				parentMapper.anonymousClassDiffs.addAll(this.anonymousClassDiffs);
			}
		}
		else if(lambda1.getBody() != null && lambda2.getBody() != null) {
			CompositeStatementObject composite1 = lambda1.getBody().getCompositeStatement();
			CompositeStatementObject composite2 = lambda2.getBody().getCompositeStatement();
			if(composite1.getStatements().size() == 0 && composite2.getStatements().size() == 0 && lambda1.getExpression() == null && lambda2.getExpression() == null) {
				CompositeStatementObjectMapping mapping = createCompositeMapping(composite1, composite2, new LinkedHashMap<String, String>(), 0);
				addMapping(mapping);
			}
			else {
				this.lambdaBodyMapper = true;
				if(lambda1.toString().equals(lambda2.toString())) {
					this.identicalLambdaBodyMapper = true;
					if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT) && lambda1.getOwner().getAllLambdas().size() >= 20) {
						CompositeStatementObjectMapping mapping = createCompositeMapping(composite1, composite2, new LinkedHashMap<String, String>(), 1);
						addMapping(mapping);
					}
					else {
						processCompositeStatements(lambda1.getLeaves(), lambda2.getLeaves(), composite1.getInnerNodes(), composite2.getInnerNodes());
					}
				}
				else {
					processCompositeStatements(lambda1.getLeaves(), lambda2.getLeaves(), composite1.getInnerNodes(), composite2.getInnerNodes());
				}
				mapTailExpressions(lambda1, lambda2, false);
			}
		}
		else if(lambda1.getExpression() != null && lambda1.getBody() == null && lambda2.getBody() != null) {
			List<AbstractCodeFragment> leaves1 = new ArrayList<AbstractCodeFragment>();
			leaves1.add(lambda1.getExpression());
			CompositeStatementObject composite2 = lambda2.getBody().getCompositeStatement();
			this.lambdaBodyMapper = true;
			processCompositeStatements(leaves1, lambda2.getLeaves(), Collections.emptyList(), composite2.getInnerNodes());
		}
		else if(lambda1.getBody() != null && lambda2.getExpression() != null && lambda2.getBody() == null) {
			CompositeStatementObject composite1 = lambda1.getBody().getCompositeStatement();
			List<AbstractCodeFragment> leaves2 = new ArrayList<AbstractCodeFragment>();
			leaves2.add(lambda2.getExpression());
			this.lambdaBodyMapper = true;
			processCompositeStatements(lambda1.getLeaves(), leaves2, composite1.getInnerNodes(), Collections.emptyList());
		}
		if(testCallbackMapper) {
			TestSuiteMatcher testSuiteMatcher = new TestSuiteMatcher(this);
			testSuiteMatcher.diffDataObjectsOfMappedStatements();
			//the functions and types declared in the callbacks of tests, i.e., in it.each([...])('...', async (fetchPolicy) => {...})
			testSuiteMatcher.matchNestedOperations(lambda1, lambda2);
		}
		checkUnmatchedStatementsBeingCommented(lambda1.getComments(), lambda2.getComments());
		this.commentListDiff = new UMLCommentListDiff(lambda1.getComments(), lambda2.getComments(), this);
	}

	void processCompositeStatements(List<AbstractCodeFragment> leaves1, List<AbstractCodeFragment> leaves2, List<CompositeStatementObject> innerNodes1, List<CompositeStatementObject> innerNodes2)
			throws RefactoringMinerTimedOutException {
		//the bodies of the callbacks whose calls are removed from (or added to) the test, i.e., await waitFor(() => {...}) replaced with its statements,
		//which are matched after the statements of the test, so that the statements of the test keep their identical counterparts
		Set<AbstractCodeFragment> callbackLeaves1 = new LinkedHashSet<>(), callbackLeaves2 = new LinkedHashSet<>();
		Set<CompositeStatementObject> callbackInnerNodes1 = new LinkedHashSet<>(), callbackInnerNodes2 = new LinkedHashSet<>();
		if(testCallbackMapper) {
			expandCallbacksOfRemovedCalls(leaves1, innerNodes1, leaves2, callbackLeaves1, callbackInnerNodes1, anonymousClassList1(), codeFragmentOperationMap1, container1);
			expandCallbacksOfRemovedCalls(leaves2, innerNodes2, leaves1, callbackLeaves2, callbackInnerNodes2, anonymousClassList2(), codeFragmentOperationMap2, container2);
		}
		Set<AbstractCodeFragment> streamAPIStatements1 = StreamAPIMatcher.statementsWithStreamAPICalls(leaves1, LANG1);
		Set<AbstractCodeFragment> streamAPIStatements2 = StreamAPIMatcher.statementsWithStreamAPICalls(leaves2, LANG2);
		if(streamAPIStatements1.size() == 0 && streamAPIStatements2.size() > 0) {
			for(AbstractCodeFragment streamAPICall : streamAPIStatements2) {
				if(streamAPICall.getLambdas().size() > 0) {
					expandAnonymousAndLambdas(streamAPICall, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, container2, false);
				}
			}
		}
		else if(streamAPIStatements1.size() > 0 && streamAPIStatements2.size() == 0) {
			for(AbstractCodeFragment streamAPICall : streamAPIStatements1) {
				if(streamAPICall.getLambdas().size() > 0) {
					expandAnonymousAndLambdas(streamAPICall, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList1(), codeFragmentOperationMap1, container1, false);
				}
			}
		}
		boolean isomorphic = isomorphicCompositeStructure(innerNodes1, innerNodes2);
		int anonymousMappers = this.anonymousClassDiffs.size();
		processLeaves(leaves1, leaves2, new LinkedHashMap<String, String>(), isomorphic);
		if(this.anonymousClassDiffs.size() > anonymousMappers && parentMapper != null) {
			parentMapper.anonymousClassDiffs.addAll(this.anonymousClassDiffs);
		}
		
		processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, new LinkedHashMap<String, String>(), containsCallToExtractedMethod(leaves2), isomorphic);
		
		if(streamAPIStatements1.size() == 0 && streamAPIStatements2.size() > 0) {
			new StreamAPIMatcher(this).processStreamAPIStatements(leaves1, leaves2, innerNodes1, streamAPIStatements2);
		}
		else if(streamAPIStatements1.size() > 0 && streamAPIStatements2.size() == 0) {
			new StreamAPIMatcher(this).processStreamAPIStatements(leaves1, leaves2, streamAPIStatements1, innerNodes2);
		}
		if(!callbackLeaves1.isEmpty() || !callbackLeaves2.isEmpty()) {
			List<AbstractCodeFragment> remainingLeaves1 = new ArrayList<>(callbackLeaves1);
			List<AbstractCodeFragment> remainingLeaves2 = new ArrayList<>(callbackLeaves2);
			for(AbstractCodeFragment leaf1 : leaves1) {
				if(!alreadyMatched1(leaf1))
					remainingLeaves1.add(leaf1);
			}
			for(AbstractCodeFragment leaf2 : leaves2) {
				if(!alreadyMatched2(leaf2))
					remainingLeaves2.add(leaf2);
			}
			List<CompositeStatementObject> remainingInnerNodes1 = new ArrayList<>(callbackInnerNodes1);
			List<CompositeStatementObject> remainingInnerNodes2 = new ArrayList<>(callbackInnerNodes2);
			for(CompositeStatementObject innerNode1 : innerNodes1) {
				if(!alreadyMatched1(innerNode1))
					remainingInnerNodes1.add(innerNode1);
			}
			for(CompositeStatementObject innerNode2 : innerNodes2) {
				if(!alreadyMatched2(innerNode2))
					remainingInnerNodes2.add(innerNode2);
			}
			processLeaves(remainingLeaves1, remainingLeaves2, new LinkedHashMap<String, String>(), false);
			processInnerNodes(remainingInnerNodes1, remainingInnerNodes2, remainingLeaves1, remainingLeaves2, new LinkedHashMap<String, String>(), false, false);
			leaves1.addAll(callbackLeaves1);
			leaves2.addAll(callbackLeaves2);
			for(CompositeStatementObject innerNode1 : callbackInnerNodes1) {
				if(!alreadyMatched1(innerNode1))
					innerNodes1.add(innerNode1);
			}
			for(CompositeStatementObject innerNode2 : callbackInnerNodes2) {
				if(!alreadyMatched2(innerNode2))
					innerNodes2.add(innerNode2);
			}
			innerNodes1.removeIf(this::alreadyMatched1);
			innerNodes2.removeIf(this::alreadyMatched2);
		}
		
		updateNonMappedLeavesT1(leaves1);
		updateNonMappedLeavesT2(leaves2);
		nonMappedInnerNodesT1.addAll(innerNodes1);
		nonMappedInnerNodesT2.addAll(innerNodes2);
		
		for(AbstractCodeFragment statement : getNonMappedLeavesT2()) {
			temporaryVariableAssignment(statement, nonMappedLeavesT2);
		}
		for(AbstractCodeFragment statement : getNonMappedLeavesT1()) {
			inlinedVariableAssignment(statement, nonMappedLeavesT2);
		}
	}

	//the statements with a single callback with a body, whose (innermost) call is not called by any statement of the other side
	private void expandCallbacksOfRemovedCalls(List<AbstractCodeFragment> leaves, List<CompositeStatementObject> innerNodes, List<AbstractCodeFragment> otherLeaves,
			Set<AbstractCodeFragment> callbackLeaves, Set<CompositeStatementObject> callbackInnerNodes,
			List<UMLAnonymousClass> anonymousClassList, Map<AbstractCodeFragment, VariableDeclarationContainer> map, VariableDeclarationContainer container) {
		for(AbstractCodeFragment leaf : new ArrayList<>(leaves)) {
			if(leaf.getLambdas().size() != 1 || leaf.getLambdas().get(0).getBody() == null) {
				continue;
			}
			LambdaExpressionObject lambda = leaf.getLambdas().get(0);
			AbstractCall wrappingCall = null;
			for(AbstractCall call : leaf.getMethodInvocations()) {
				if(call.getLocationInfo().subsumes(lambda.getLocationInfo()) && (wrappingCall == null || wrappingCall.getLocationInfo().subsumes(call.getLocationInfo()))) {
					wrappingCall = call;
				}
			}
			if(wrappingCall == null) {
				continue;
			}
			//the calls of the other side, which may have type arguments, i.e., it.each<FetchPolicy>([...])("...", async () => {...})
			boolean called = false;
			for(AbstractCodeFragment otherLeaf : otherLeaves) {
				for(AbstractCall otherCall : otherLeaf.getMethodInvocations()) {
					if(otherCall.getName().equals(wrappingCall.getName())) {
						called = true;
						break;
					}
				}
				if(called) {
					break;
				}
			}
			if(!called) {
				//expanded into copies, as the statements of the callback are matched in a second pass
				expandAnonymousAndLambdas(leaf, new ArrayList<>(leaves), new ArrayList<>(innerNodes), callbackLeaves, callbackInnerNodes, anonymousClassList, map, container, true);
			}
		}
	}

	//the fragments of the second side matched by the mappers of test callbacks below the mapper (lambda mappers of the mapper and of its mappings, at any depth),
	//while the statements matched by the mappers of other lambdas can be the inlined code, i.e., ifPresent(throwable -> {...}) replacing ifPresent(this::pruneStackTrace)
	private static void collectFragmentsMatchedInLambdaMappers2(UMLOperationBodyMapper mapper, Set<AbstractCodeFragment> fragments, List<LocationInfo> identicallyMatchedStatements, Set<UMLOperationBodyMapper> visited) {
		List<UMLOperationBodyMapper> lambdaMappers = new ArrayList<>(mapper.getLambdaMappers());
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			lambdaMappers.addAll(mapping.getLambdaMappers());
		}
		for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
			if(visited.add(lambdaMapper)) {
				for(AbstractCodeMapping mapping : lambdaMapper.getMappings()) {
					if(lambdaMapper.isTestCallbackMapper()) {
						fragments.add(mapping.getFragment2());
					}
					//an identically mapped statement contains no inlined code, i.e., an unchanged it(...) test without a callback mapper
					if(mapping.getFragment2() instanceof StatementObject && mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
						identicallyMatchedStatements.add(mapping.getFragment2().getLocationInfo());
					}
				}
				collectFragmentsMatchedInLambdaMappers2(lambdaMapper, fragments, identicallyMatchedStatements, visited);
			}
		}
	}

	private List<UMLAnonymousClass> anonymousClassList1() {
		return container1.getAnonymousClassList();
	}

	private List<UMLAnonymousClass> anonymousClassList2() {
		return container2.getAnonymousClassList();
	}

	private void collectNestedLambdaExpressions(LambdaExpressionObject parentLambda, List<LambdaExpressionObject> nestedLambdas) {
		if(parentLambda.getExpression() != null) {
			nestedLambdas.addAll(parentLambda.getExpression().getLambdas());
			for(LambdaExpressionObject nestedLambda : parentLambda.getExpression().getLambdas()) {
				collectNestedLambdaExpressions(nestedLambda, nestedLambdas);
			}
		}
		if(parentLambda.getBody() != null) {
			CompositeStatementObject comp = parentLambda.getBody().getCompositeStatement();
			for(AbstractCodeFragment fragment : comp.getLeaves()) {
				nestedLambdas.addAll(fragment.getLambdas());
				for(LambdaExpressionObject nestedLambda : fragment.getLambdas()) {
					collectNestedLambdaExpressions(nestedLambda, nestedLambdas);
				}
			}
		}
	}

	protected UMLOperationBodyMapper(UMLOperation anonymousClassOperation, LambdaExpressionObject lambda2, UMLOperationBodyMapper parentMapper) throws RefactoringMinerTimedOutException {
		this.argumentization = new Argumentization(parentMapper.argumentization);
		this.classDiff = parentMapper.classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.container1 = parentMapper.container1;
		this.container2 = parentMapper.container2;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		//the parent mapper collapsing the anonymous class and lambda maps their statements with the operations declaring them,
		//the same mappings found here get the same operations, i.e., they are equal and not added twice to the parent mapper (jabref ConsistencyCheckAction)
		this.codeFragmentOperationMap1.putAll(parentMapper.codeFragmentOperationMap1);
		this.codeFragmentOperationMap2.putAll(parentMapper.codeFragmentOperationMap2);
		if(anonymousClassOperation.getBody() != null) {
			CompositeStatementObject composite1 = anonymousClassOperation.getBody().getCompositeStatement();
			if(lambda2.getBody() != null) {
				CompositeStatementObject composite2 = lambda2.getBody().getCompositeStatement();
				processCompositeStatements(composite1.getLeaves(), lambda2.getLeaves(), composite1.getInnerNodes(), composite2.getInnerNodes());
			}
			else if(lambda2.getExpression() != null) {
				List<AbstractCodeFragment> leaves2 = new ArrayList<AbstractCodeFragment>();
				leaves2.add(lambda2.getExpression());
				processCompositeStatements(composite1.getLeaves(), leaves2, composite1.getInnerNodes(), new ArrayList<CompositeStatementObject>());
			}
		}
		checkUnmatchedStatementsBeingCommented(anonymousClassOperation.getComments(), lambda2.getComments());
		this.commentListDiff = new UMLCommentListDiff(anonymousClassOperation.getComments(), lambda2.getComments(), this);
	}

	//the mirror of the anonymous class operation replaced with a lambda, i.e., a lambda passed as argument replaced with an object literal holding the lambda as method,
	//this.cache.performTransaction((cache) => {...}) -> this.cache.batch({ update: (cache) => {...}, ... }) (apollo-client c3fceda8)
	protected UMLOperationBodyMapper(LambdaExpressionObject lambda1, UMLOperation anonymousClassOperation, UMLOperationBodyMapper parentMapper) throws RefactoringMinerTimedOutException {
		this.argumentization = new Argumentization(parentMapper.argumentization);
		this.classDiff = parentMapper.classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.container1 = parentMapper.container1;
		this.container2 = parentMapper.container2;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		//the parent mapper collapsing the anonymous class and lambda maps their statements with the operations declaring them,
		//the same mappings found here get the same operations, i.e., they are equal and not added twice to the parent mapper (jabref ConsistencyCheckAction)
		this.codeFragmentOperationMap1.putAll(parentMapper.codeFragmentOperationMap1);
		this.codeFragmentOperationMap2.putAll(parentMapper.codeFragmentOperationMap2);
		if(anonymousClassOperation.getBody() != null) {
			CompositeStatementObject composite2 = anonymousClassOperation.getBody().getCompositeStatement();
			if(lambda1.getBody() != null) {
				CompositeStatementObject composite1 = lambda1.getBody().getCompositeStatement();
				processCompositeStatements(lambda1.getLeaves(), composite2.getLeaves(), composite1.getInnerNodes(), composite2.getInnerNodes());
			}
			else if(lambda1.getExpression() != null) {
				List<AbstractCodeFragment> leaves1 = new ArrayList<AbstractCodeFragment>();
				leaves1.add(lambda1.getExpression());
				processCompositeStatements(leaves1, composite2.getLeaves(), new ArrayList<CompositeStatementObject>(), composite2.getInnerNodes());
			}
		}
		checkUnmatchedStatementsBeingCommented(lambda1.getComments(), anonymousClassOperation.getComments());
		this.commentListDiff = new UMLCommentListDiff(lambda1.getComments(), anonymousClassOperation.getComments(), this);
	}

	private static boolean declaredInBody(AbstractCodeFragment statement, VariableDeclarationContainer container) {
		List<VariableDeclaration> declarations = statement.getVariableDeclarations();
		if(declarations.isEmpty() || container.getBody() == null) {
			return false;
		}
		for(VariableDeclaration declaration : declarations) {
			if(container.getBody().getVariableDeclaration(declaration.getVariableName()) == null) {
				return false;
			}
		}
		return true;
	}

	//the variable is not inlined in the statement calling the extracted method of this mapper, when its declaration moved to that method,
	//i.e., let mut config = (*self.config).clone(); ... self.config = Rc::new(config); -> self.config = self.window_config.override_config_rc(self.config.clone()); (alacritty 2f097dac)
	public boolean declaresInlinedVariable(Refactoring refactoring) {
		if(refactoring instanceof InlineVariableRefactoring inline && inlinedOnlyInCallSite(inline)) {
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping.getFragment1().getVariableDeclarations().contains(inline.getVariableDeclaration()) && !mapping.getFragment2().getVariableDeclarations().isEmpty()) {
					return true;
				}
			}
		}
		return false;
	}

	//the only statements, in which the variable is inlined, are those calling the extracted method of this mapper
	protected boolean inlinedOnlyInCallSite(InlineVariableRefactoring inline) {
		return operationInvocation != null && !inline.getReferences().isEmpty() &&
				inline.getReferences().stream().allMatch(mapping -> mapping.getFragment2().getLocationInfo().subsumes(operationInvocation.getLocationInfo()));
	}

	public void addChildMapper(UMLOperationBodyMapper mapper) throws RefactoringMinerTimedOutException {
		this.childMappers.add(mapper);
		mapCallSite(mapper);
		refactorings.removeIf(mapper::declaresInlinedVariable);
		//check for variable extracted in parentMapper, but referenced in childMapper
		UMLAbstractClassDiff classDiff = this.classDiff != null ? this.classDiff : parentMapper != null ? parentMapper.classDiff : null;
		for(AbstractCodeFragment statement : getNonMappedLeavesT2()) {
			//a variable declared in the body of the child method hides the variable of this method with the same name,
			//i.e., const cardStyle = ... in both renderStatusCard and its caller NextClassModal
			if(declaredInBody(statement, mapper.getContainer2())) {
				continue;
			}
			//the parameter of the child method is not the variable with the same name, whose scope does not include the call,
			//i.e., the parameter name of push_unique(record, col, val), and let name = ... in another loop of its caller (nushell 60c9ed74)
			if(mapper.getOperationInvocation() != null && statement.getVariableDeclarations().stream().noneMatch(declaration -> declaration.getScope().subsumes(mapper.getOperationInvocation().getLocationInfo()))) {
				continue;
			}
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				int refactoringCount = mapping.getRefactorings().size();
				mapping.temporaryVariableAssignment(statement, nonMappedLeavesT2, classDiff, true, mappings);
				if(refactoringCount < mapping.getRefactorings().size()) {
					for(Refactoring newRefactoring : mapping.getRefactorings()) {
						if(newRefactoring instanceof ExtractVariableRefactoring newExtractVariableRefactoring && mapper.getParentMapper() != null &&
								mapper.getOperationInvocation() != null && mapper.getOperationInvocation().arguments().contains(newExtractVariableRefactoring.getVariableDeclaration().getVariableName())) {
							newExtractVariableRefactoring.updateOperationAfter(mapper.getParentMapper().getContainer2());
						}
						addRefactoring(newRefactoring);
					}
				}
			}
		}
		for(AbstractCodeFragment statement : getNonMappedLeavesT1()) {
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				int refactoringCount = mapping.getRefactorings().size();
				mapping.inlinedVariableAssignment(statement, nonMappedLeavesT1, classDiff, true);
				if(refactoringCount < mapping.getRefactorings().size()) {
					for(Refactoring newRefactoring : mapping.getRefactorings()) {
						if(newRefactoring instanceof ExtractVariableRefactoring) {
							ExtractVariableRefactoring newExtractVariableRefactoring = (ExtractVariableRefactoring)newRefactoring;
							newExtractVariableRefactoring.updateOperationAfter(mapper.getParentMapper().getContainer2());
						}
						addRefactoring(newRefactoring);
					}
				}
			}
		}
	}

	public UMLAbstractClassDiff getClassDiff() {
		return classDiff;
	}

	public UMLModelDiff getModelDiff() {
		return modelDiff;
	}

	public Optional<UMLOperationDiff> getOperationSignatureDiff() {
		return Optional.ofNullable(operationSignatureDiff);
	}

	public Optional<Map<String, String>> getParameterToArgumentMap1() {
		return Optional.ofNullable(parameterToArgumentMap1);
	}

	public Optional<Map<String, String>> getParameterToArgumentMap2() {
		return Optional.ofNullable(parameterToArgumentMap2);
	}

	public Set<UMLOperationBodyMapper> getLambdaMappers() {
		Set<UMLOperationBodyMapper> lambdaMappers = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : mappings) {
			lambdaMappers.addAll(mapping.getLambdaMappers());
		}
		return lambdaMappers;
	}

	public Set<UMLOperationBodyMapper> getChildMappers() {
		return childMappers;
	}

	public UMLOperationBodyMapper getParentMapper() {
		return parentMapper;
	}

	public VariableDeclarationContainer getCallSiteOperation() {
		return callSiteOperation;
	}

	public int getCallsToExtractedMethod() {
		return callsToExtractedMethod;
	}

	public AbstractCall getOperationInvocation() {
		return operationInvocation;
	}

	public Map<UMLOperation, Set<AbstractCodeFragment>> getExtractedStatements() {
		return extractedStatements;
	}

	public void updateJavadocDiff(UMLJavadocDiff diff) {
		javadocDiff = Optional.of(diff);
	}

	public Optional<UMLJavadocDiff> getJavadocDiff() {
		return javadocDiff;
	}

	public UMLCommentListDiff getCommentListDiff() {
		return commentListDiff;
	}

	//the comments moved along with the code, i.e., Java constructor comments moved to the Kotlin property declarations
	public void processMovedComments() {
		checkUnmatchedStatementsBeingCommented(container1.getComments(), container2.getComments());
		this.commentListDiff = new UMLCommentListDiff(container1.getComments(), container2.getComments(), this);
	}

	public UMLImportListDiff getImportListDiff() {
		return importListDiff;
	}

	public Set<Pair<AbstractCodeFragment, UMLComment>> getCommentedCode() {
		return commentedCode;
	}

	public Set<Pair<UMLComment, AbstractCodeFragment>> getUnCommentedCode() {
		return unCommentedCode;
	}

	public Argumentization getArgumentization() {
		return argumentization;
	}

	public String getArgumentizedString(AbstractCodeFragment fragment) {
		return argumentization.get(fragment);
	}

	private boolean equalFragments(AbstractCodeMapping mapping) {
		return mapping.getFragment1().equalFragment(mapping.getFragment2(), getArgumentizedString(mapping.getFragment1()));
	}
	
	//a call replaced with a call of an added operation, i.e., apply_migrations(connection) -> _drop_database(admin_url, name),
	//but not a variable inlined to an expression calling added operations, i.e., return match -> return (matchByCanonicalName(...) ?? ...)
	private boolean callReplacedWithCallOfAddedOperation(AbstractCodeMapping mapping, VariableDeclarationContainer caller) {
		for(Replacement replacement : mapping.getReplacements()) {
			if(replacement instanceof MethodInvocationReplacement methodInvocationReplacement) {
				AbstractCall call = methodInvocationReplacement.getInvokedOperationAfter();
				for(UMLOperation operation : classDiff.getAddedOperations()) {
					if(call.matchesOperation(operation, caller, classDiff, modelDiff)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean returnWithVariableReplacement(AbstractCodeMapping mapping) {
		if(mapping.getReplacements().size() == 1) {
			Replacement r = mapping.getReplacements().iterator().next();
			if(r.getType().equals(ReplacementType.VARIABLE_NAME)) {
				String fragment1 = mapping.getFragment1().getString();
				String fragment2 = mapping.getFragment2().getString();
				if(fragment1.equals(LANG1.RETURN_SPACE + r.getBefore() + LANG1.STATEMENT_TERMINATION) && fragment2.equals(LANG2.RETURN_SPACE + r.getAfter() + LANG2.STATEMENT_TERMINATION)) {
					return true;
				}
			}
		}
		return false;
	}

	//a return whose entire expression is replaced, i.e., return hookResult; -> return !!wrapperState.connectionsStore.getState().connections.byId[info.id];
	public static boolean returnOfReplacedExpression(AbstractCodeMapping mapping, Constants LANG1, Constants LANG2) {
		String fragment1 = mapping.getFragment1().getString();
		String fragment2 = mapping.getFragment2().getString();
		if(mapping.getReplacements().size() != 1 || !fragment1.startsWith(LANG1.RETURN_SPACE) || !fragment2.startsWith(LANG2.RETURN_SPACE)) {
			return false;
		}
		Replacement replacement = mapping.getReplacements().iterator().next();
		return fragment1.equals(LANG1.RETURN_SPACE + replacement.getBefore() + LANG1.STATEMENT_TERMINATION) &&
				fragment2.equals(LANG2.RETURN_SPACE + replacement.getAfter() + LANG2.STATEMENT_TERMINATION);
	}

	public UMLOperationBodyMapper(UMLOperationBodyMapper operationBodyMapper, UMLOperation addedOperation,
			Map<String, String> parameterToArgumentMap1, Map<String, String> parameterToArgumentMap2, UMLAbstractClassDiff classDiff, AbstractCall operationInvocation, boolean nested, Optional<List<AbstractCodeFragment>> leaves1Sublist, Optional<UMLModelDiff> modelDiff) throws RefactoringMinerTimedOutException {
		this.parentMapper = operationBodyMapper;
		this.argumentization = new Argumentization(operationBodyMapper.argumentization);
		this.operationInvocation = operationInvocation;
		this.nested = nested;
		this.parameterToArgumentMap1 = parameterToArgumentMap1;
		this.parameterToArgumentMap2 = parameterToArgumentMap2;
		this.container1 = operationBodyMapper.container1;
		this.callSiteOperation = operationBodyMapper.container2;
		this.container2 = addedOperation;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.classDiff = classDiff;
		if(classDiff !=  null) {
			this.modelDiff = classDiff.getModelDiff();
		}
		else if(modelDiff.isPresent()) {
			this.modelDiff = modelDiff.get();
		}
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		OperationBody addedOperationBody = addedOperation.getBody();
		AbstractExpression addedOperationDefaultExpression = addedOperation.getDefaultExpression();
		if(addedOperationBody != null || addedOperationDefaultExpression != null) {
			List<AbstractCodeFragment> leavesT2 = new ArrayList<AbstractCodeFragment>();
			List<AbstractExpression> expressionsT2 = new ArrayList<AbstractExpression>();
			for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
				if(!mapping.getReplacements().isEmpty() || !equalFragments(mapping)) {
					AbstractCodeFragment fragment = mapping.getFragment2();
					if(fragment instanceof CompositeStatementObject) {
						CompositeStatementObject composite = (CompositeStatementObject)fragment;
						for(AbstractExpression expression : composite.getExpressions()) {
							if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME) &&
									mapping.getFragment1().getVariableDeclarations().toString().equals(mapping.getFragment2().getVariableDeclarations().toString())) {
								continue;
							}
							expressionsT2.add(expression);
						}
					}
					else {
						if(!leavesT2.contains(fragment))
							leavesT2.add(fragment);
					}
				}
			}
			leavesT2.addAll(operationBodyMapper.getNonMappedLeavesT2());
			for(CompositeStatementObject composite : operationBodyMapper.getNonMappedInnerNodesT2()) {
				for(AbstractExpression expression : composite.getExpressions()) {
					if(!expressionsT2.contains(expression))
						expressionsT2.add(expression);
				}
			}
			this.callsToExtractedMethod = callsToExtractedMethod(leavesT2);
			this.callsToExtractedMethod += callsToExtractedMethod(expressionsT2);
			if(operationBodyMapper.extractedStatements.containsKey(addedOperation)) {
				Set<AbstractCodeFragment> fragments = operationBodyMapper.extractedStatements.get(addedOperation);
				List<AbstractCodeFragment> leaves1 = new ArrayList<AbstractCodeFragment>();
				List<CompositeStatementObject> innerNodes1 = new ArrayList<CompositeStatementObject>();
				for(AbstractCodeFragment fragment : fragments) {
					if(fragment instanceof CompositeStatementObject) {
						innerNodes1.add((CompositeStatementObject) fragment);
					}
					else {
						leaves1.add(fragment);
					}
					expandAnonymousAndLambdas(fragment, leaves1, innerNodes1, new LinkedHashSet<>(), new LinkedHashSet<>(), operationBodyMapper.anonymousClassList1(), codeFragmentOperationMap1, container1, false);
				}
				CompositeStatementObject composite2 = addedOperationBody.getCompositeStatement();
				List<AbstractCodeFragment> leaves2 = addedOperation.getLeaves();
				List<CompositeStatementObject> innerNodes2 = composite2.getInnerNodes();
				for(AbstractCodeFragment statement : new ArrayList<>(leaves2)) {
					expandAnonymousAndLambdas(statement, leaves2, innerNodes2, new LinkedHashSet<>(), new LinkedHashSet<>(), anonymousClassList2(), codeFragmentOperationMap2, container2, false);
				}
				innerNodes2.remove(composite2);
				//replace parameters with arguments in leaves1
				argumentization.argumentize(leaves1, parameterToArgumentMap1);
				//replace parameters with arguments in leaves2
				argumentization.argumentize(leaves2, parameterToArgumentMap2);
				//replace parameters with arguments in innerNodes1
				argumentization.argumentize(innerNodes1, parameterToArgumentMap1);
				//replace parameters with arguments in innerNode2
				argumentization.argumentize(innerNodes2, parameterToArgumentMap2);
				//compare leaves from T1 with leaves from T2
				processLeaves(leaves1, leaves2, parameterToArgumentMap2, false);
				
				//compare inner nodes from T1 with inner nodes from T2
				processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, parameterToArgumentMap2, false, false);
				updateNonMappedLeavesT1(leaves1);
				updateNonMappedLeavesT2(leaves2);
				nonMappedInnerNodesT1.addAll(innerNodes1);
				nonMappedInnerNodesT2.addAll(innerNodes2);
				processCommentsAndJavadoc(addedOperation);
				return;
			}
			List<AbstractCodeFragment> leaves1 = leaves1Sublist.isPresent() ? leaves1Sublist.get() : operationBodyMapper.getNonMappedLeavesT1();
			List<CompositeStatementObject> innerNodes1 = leaves1Sublist.isPresent() ? new ArrayList<>() : operationBodyMapper.getNonMappedInnerNodesT1();
			List<AbstractCodeFragment> originalLeaves1 = new ArrayList<>(leaves1);
			List<CompositeStatementObject> originalInnerNodes1 = new ArrayList<>(innerNodes1);
			List<AbstractCodeFragment> excludedLeaves1 = new ArrayList<>();
			List<CompositeStatementObject> excludedInnerNodes1 = new ArrayList<>();
			for(Pair<AbstractCodeFragment, UMLComment> pair : operationBodyMapper.getCommentedCode()) {
				if(leaves1.contains(pair.getLeft())) {
					leaves1.remove(pair.getLeft());
				}
				if(innerNodes1.contains(pair.getLeft())) {
					innerNodes1.remove(pair.getLeft());
				}
			}
			//adding leaves that were mapped with replacements
			Set<AbstractCodeFragment> addedLeaves1 = new LinkedHashSet<AbstractCodeFragment>();
			Set<CompositeStatementObject> addedInnerNodes1 = new LinkedHashSet<CompositeStatementObject>();
			List<AbstractCodeFragment> leaves2 = addedOperationBody != null ? addedOperation.getLeaves() : new ArrayList<>(List.of(addedOperationDefaultExpression));
			List<String> leaves2AsStrings = new ArrayList<>();
			for(AbstractCodeFragment fragment2 : leaves2) {
				leaves2AsStrings.add(fragment2.getString());
			}
			if(leaves1Sublist.isPresent()) {
				for(AbstractCodeFragment nonMappedLeaf1 : new ArrayList<>(leaves1Sublist.get())) {
					expandAnonymousAndLambdas(nonMappedLeaf1, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, operationBodyMapper.anonymousClassList1(), codeFragmentOperationMap1, container1, false);
				}
			}
			else {
				for(AbstractCodeFragment nonMappedLeaf1 : new ArrayList<>(operationBodyMapper.getNonMappedLeavesT1())) {
					expandAnonymousAndLambdas(nonMappedLeaf1, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, operationBodyMapper.anonymousClassList1(), codeFragmentOperationMap1, container1, false);
				}
				for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
					if(!returnWithVariableReplacement(mapping) && (!mapping.getReplacements().isEmpty() || !equalFragments(mapping) ||
							!mapping.getFragment1().getClass().equals(mapping.getFragment2().getClass()))) {
						AbstractCodeFragment fragment = mapping.getFragment1();
						expandAnonymousAndLambdas(fragment, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, operationBodyMapper.anonymousClassList1(), codeFragmentOperationMap1, container1, false);
						if(fragment instanceof CompositeStatementObject) {
							CompositeStatementObject comp = (CompositeStatementObject)fragment;
							if(!innerNodes1.contains(comp)) {
								innerNodes1.add(comp);
								addedInnerNodes1.add(comp);
							}
							handleBlocks(comp, innerNodes1, addedInnerNodes1);
						}
					}
					else if(mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
						for(AbstractCodeFragment leaf2 : leaves2) {
							if(mapping.getFragment1().getString().equals(leaf2.getString())) {
								CompositeStatementObject parent1 = mapping.getFragment1().getParent();
								//the statement enclosing it is neither matched in the caller, nor already extracted for another call of the same operation, i.e., return true; in the first of the two loops extracted to isAddedInAnonymousClass (code-tracker 6969d61a)
								if(parent1 != null && parent1.getParent() != null && (availableForExtraction(parent1, operationBodyMapper, innerNodes1) || (parent1.isBlock() && availableForExtraction(parent1.getParent(), operationBodyMapper, innerNodes1)))) {
									AbstractCodeFragment fragment = mapping.getFragment1();
									expandAnonymousAndLambdas(fragment, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, operationBodyMapper.anonymousClassList1(), codeFragmentOperationMap1, container1, false);
									break;
								}
							}
						}
					}
				}
				if(nested && operationBodyMapper.getParentMapper() != null && operationBodyMapper.getParentMapper().getChildMappers().isEmpty()) {
					for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
						if(mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
							if(mapping.getFragment1().getString().equals(LANG1.RETURN_NULL)) {
								AbstractCodeFragment fragment = mapping.getFragment1();
								expandAnonymousAndLambdas(fragment, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, operationBodyMapper.anonymousClassList1(), codeFragmentOperationMap1, container1, false);
							}
						}
					}
					for(AbstractCodeMapping mapping : operationBodyMapper.getParentMapper().getMappings()) {
						if(mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
							//the last statement of the caller is not extracted to a nested statement, i.e., return false; in isAdded to return false; under the if statement in addIfEqual (code-tracker 6969d61a)
							if((mapping.getFragment1().getString().equals(LANG1.RETURN_TRUE) || mapping.getFragment1().getString().equals(LANG1.RETURN_FALSE)) && addedOperation.returnsType("boolean") &&
									(!LeafMapping.directlyWithinMethodBody(mapping.getFragment1()) || leaves2.stream().anyMatch(leaf2 -> LeafMapping.directlyWithinMethodBody(leaf2) && leaf2.getString().equals(mapping.getFragment1().getString())))) {
								AbstractCodeFragment fragment = mapping.getFragment1();
								expandAnonymousAndLambdas(fragment, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, operationBodyMapper.anonymousClassList1(), codeFragmentOperationMap1, container1, false);
							}
						}
						else if(!mapping.getReplacements().isEmpty() || !equalFragments(mapping)) {
							AbstractCodeFragment fragment = mapping.getFragment1();
							if(fragment instanceof CompositeStatementObject) {
								CompositeStatementObject statement = (CompositeStatementObject)fragment;
								if(!innerNodes1.contains(statement)) {
									innerNodes1.add(statement);
									addedInnerNodes1.add(statement);
								}
							}
						}
					}
				}
				//the statements the caller of the original operation mapped to a call of an added operation, which the extracted operation called through it holds,
				//i.e., await apply_migrations(connection) -> await _drop_database(admin_url, name) in database_url, extracted to _build_template called by the fixture _migrated_template
				if(nested && operationBodyMapper.getParentMapper() != null && classDiff != null) {
					for(AbstractCodeMapping mapping : operationBodyMapper.getParentMapper().getMappings()) {
						AbstractCodeFragment fragment = mapping.getFragment1();
						if(fragment instanceof CompositeStatementObject || leaves1.contains(fragment) || mapping.getReplacements().isEmpty()) {
							continue;
						}
						if(callReplacedWithCallOfAddedOperation(mapping, operationBodyMapper.getParentMapper().getContainer2())) {
							expandAnonymousAndLambdas(fragment, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, operationBodyMapper.getParentMapper().anonymousClassList1(), codeFragmentOperationMap1, container1, false);
						}
					}
				}
				for(UMLOperationBodyMapper childMapper : operationBodyMapper.childMappers) {
					if(childMapper.container1.getClassName().equals(addedOperation.getClassName()) || classDiff instanceof UMLClassMoveDiff || nested) {
						for(AbstractCodeMapping mapping : childMapper.getMappings()) {
							AbstractCodeFragment fragment = mapping.getFragment1();
							if(!returnWithVariableReplacement(mapping) && (leaves2AsStrings.contains(fragment.getString()) || !mapping.getReplacements().isEmpty() || !equalFragments(mapping))) {
								expandAnonymousAndLambdas(fragment, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, childMapper.anonymousClassList1(), codeFragmentOperationMap1, container1, false);
								if(fragment instanceof CompositeStatementObject) {
									CompositeStatementObject comp = (CompositeStatementObject)fragment;
									if(!innerNodes1.contains(comp)) {
										innerNodes1.add(comp);
										addedInnerNodes1.add(comp);
									}
									handleBlocks(comp, innerNodes1, addedInnerNodes1);
								}
							}
							else if(fragment instanceof TryStatementObject && ((TryStatementObject)fragment).identicalCatchOrFinallyBlocks((TryStatementObject)mapping.getFragment2())) {
								expandAnonymousAndLambdas(fragment, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, childMapper.anonymousClassList1(), codeFragmentOperationMap1, container1, false);
								if(fragment instanceof CompositeStatementObject) {
									CompositeStatementObject comp = (CompositeStatementObject)fragment;
									if(!innerNodes1.contains(comp)) {
										innerNodes1.add(comp);
										addedInnerNodes1.add(comp);
									}
									handleBlocks(comp, innerNodes1, addedInnerNodes1);
								}
							}
							else if(fragment.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
									!((CompositeStatementObject)fragment).stringRepresentation().equals(((CompositeStatementObject)mapping.getFragment2()).stringRepresentation())) {
								expandAnonymousAndLambdas(fragment, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, childMapper.anonymousClassList1(), codeFragmentOperationMap1, container1, false);
								if(fragment instanceof CompositeStatementObject) {
									CompositeStatementObject comp = (CompositeStatementObject)fragment;
									if(!innerNodes1.contains(comp)) {
										innerNodes1.add(comp);
										addedInnerNodes1.add(comp);
									}
									handleBlocks(comp, innerNodes1, addedInnerNodes1);
								}
							}
						}
						for(AbstractCodeFragment fragment : childMapper.getNonMappedLeavesT1()) {
							expandAnonymousAndLambdas(fragment, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, childMapper.anonymousClassList1(), codeFragmentOperationMap1, container1, false);
						}
					}
				}
			}
			
			List<CompositeStatementObject> innerNodes2 = addedOperationBody != null ? addedOperationBody.getCompositeStatement().getInnerNodes() : new ArrayList<>();
			Set<AbstractCodeFragment> addedLeaves2 = new LinkedHashSet<AbstractCodeFragment>();
			Set<CompositeStatementObject> addedInnerNodes2 = new LinkedHashSet<CompositeStatementObject>();
			for(AbstractCodeFragment statement : new ArrayList<>(leaves2)) {
				expandAnonymousAndLambdas(statement, leaves2, innerNodes2, addedLeaves2, addedInnerNodes2, anonymousClassList2(), codeFragmentOperationMap2, container2, false);
				if(LANG2.equals(Constants.KOTLIN) || LANG2.equals(Constants.TYPESCRIPT)) {
					for(LambdaExpressionObject lambda : statement.getLambdas()) {
						expandLambda(lambda, leaves2, innerNodes2, addedLeaves2, addedInnerNodes2, codeFragmentOperationMap2, container2, true);
					}
				}
			}
			//replace parameters with arguments in leaves1
			argumentization.argumentize(leaves1, parameterToArgumentMap1);
			//replace parameters with arguments in leaves2
			argumentization.argumentize(leaves2, parameterToArgumentMap2);
			
			//adding innerNodes that were mapped with replacements
			if(leaves1Sublist.isEmpty()) {
				for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
					if(!mapping.getReplacements().isEmpty() || !equalFragments(mapping)) {
						AbstractCodeFragment fragment = mapping.getFragment1();
						if(fragment instanceof CompositeStatementObject) {
							CompositeStatementObject statement = (CompositeStatementObject)fragment;
							if(!innerNodes1.contains(statement)) {
								innerNodes1.add(statement);
								addedInnerNodes1.add(statement);
							}
						}
					}
					else if(mapping instanceof CompositeStatementObjectMapping) {
						if(((CompositeStatementObjectMapping)mapping).getCompositeChildMatchingScore() <= 0.01) {
							AbstractCodeFragment fragment = mapping.getFragment1();
							if(fragment instanceof CompositeStatementObject) {
								CompositeStatementObject statement = (CompositeStatementObject)fragment;
								if(!innerNodes1.contains(statement)) {
									innerNodes1.add(statement);
									addedInnerNodes1.add(statement);
								}
							}
						}
						else {
							//search for leaf mappings being inexact
							int subsumedLeafMappings = 0;
							int inExactSubsumedLeafMappings = 0;
							for(AbstractCodeMapping mapping2 : operationBodyMapper.getMappings()) {
								if(mapping2.equals(mapping)) {
									break;
								}
								if((mapping.getFragment1().getLocationInfo().subsumes(mapping2.getFragment1().getLocationInfo()) ||
										mapping.getFragment2().getLocationInfo().subsumes(mapping2.getFragment2().getLocationInfo())) &&
										!mapping.getFragment1().equals(mapping2.getFragment1()) && !mapping.getFragment2().equals(mapping2.getFragment2())) {
									subsumedLeafMappings++;
									if(!mapping2.getReplacements().isEmpty() || !equalFragments(mapping2)) {
										inExactSubsumedLeafMappings++;
									}
								}
							}
							if(inExactSubsumedLeafMappings == subsumedLeafMappings && subsumedLeafMappings > 0) {
								AbstractCodeFragment fragment = mapping.getFragment1();
								if(fragment instanceof CompositeStatementObject) {
									CompositeStatementObject statement = (CompositeStatementObject)fragment;
									if(!innerNodes1.contains(statement)) {
										innerNodes1.add(statement);
										addedInnerNodes1.add(statement);
									}
								}
							}
						}
					}
				}
			}
			if(addedOperationBody != null) {
				innerNodes2.remove(addedOperationBody.getCompositeStatement());
			}
			innerNodes2.addAll(addedInnerNodes2);
			//replace parameters with arguments in innerNodes1
			argumentization.argumentize(innerNodes1, parameterToArgumentMap1);
			//replace parameters with arguments in innerNode2
			argumentization.argumentize(innerNodes2, parameterToArgumentMap2);
			//JavaScript: the statements of the matched anonymous class operations are excluded, as the extracted operation is detected for the anonymous class operations
			if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT)) {
				for(AbstractCodeFragment leaf1 : leaves1) {
					if(withinMatchedAnonymousClassOperation1(operationBodyMapper, leaf1)) {
						excludedLeaves1.add(leaf1);
					}
				}
				for(CompositeStatementObject innerNode1 : innerNodes1) {
					if(withinMatchedAnonymousClassOperation1(operationBodyMapper, innerNode1)) {
						excludedInnerNodes1.add(innerNode1);
					}
				}
				leaves1.removeAll(excludedLeaves1);
				innerNodes1.removeAll(excludedInnerNodes1);
			}
			//compare leaves from T1 with leaves from T2
			processLeaves(leaves1, leaves2, parameterToArgumentMap2, false);
			
			//compare inner nodes from T1 with inner nodes from T2
			processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, parameterToArgumentMap2, false, false);
			
			Set<AbstractCodeFragment> streamAPIStatements1 = StreamAPIMatcher.statementsWithStreamAPICalls(leaves1, LANG1);
			Set<AbstractCodeFragment> streamAPIStatements2 = StreamAPIMatcher.statementsWithStreamAPICalls(leaves2, LANG2);
			if(streamAPIStatements1.size() == 0 && streamAPIStatements2.size() > 0) {
				new StreamAPIMatcher(this).processStreamAPIStatements(leaves1, leaves2, innerNodes1, streamAPIStatements2);
			}
			else if(streamAPIStatements1.size() > 0 && streamAPIStatements2.size() == 0) {
				new StreamAPIMatcher(this).processStreamAPIStatements(leaves1, leaves2, streamAPIStatements1, innerNodes2);
			}
			else if(streamAPIStatements1.size() > 1 || streamAPIStatements2.size() > 1) {
				new StreamAPIMatcher(this).processStreamAPIStatements(leaves1, leaves2, innerNodes1, streamAPIStatements2);
			}
			
			//match expressions in inner nodes from T1 with leaves from T2
			List<AbstractExpression> expressionsT1 = new ArrayList<AbstractExpression>();
			for(CompositeStatementObject composite : operationBodyMapper.getNonMappedInnerNodesT1()) {
				if(!addedInnerNodes1.contains(composite)) {
					for(AbstractExpression expression : composite.getExpressions()) {
						argumentization.argumentize(expression, parameterToArgumentMap1);
						expressionsT1.add(expression);
					}
				}
			}
			for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
				if(mapping instanceof CompositeStatementObjectMapping && !equalFragments(mapping)) {
					CompositeStatementObject composite = (CompositeStatementObject)mapping.getFragment1();
					for(AbstractExpression expression : composite.getExpressions()) {
						if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME) &&
								mapping.getFragment1().getVariableDeclarations().toString().equals(mapping.getFragment2().getVariableDeclarations().toString())) {
							continue;
						}
						if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE_EXCEPTION_NAME)) {
							continue;
						}
						argumentization.argumentize(expression, parameterToArgumentMap1);
						expressionsT1.add(expression);
					}
				}
			}
			int numberOfMappings = mappings.size();
			for(AbstractCodeMapping mapping : this.mappings) {
				if(mapping instanceof LeafMapping) {
					AbstractCodeFragment fragment2 = mapping.getFragment2();
					if(fragment2 instanceof StatementObject) {
						addedLeaves2.add((StatementObject)fragment2);
						leaves2.add((StatementObject)fragment2);
					}
				}
			}
			processLeaves(expressionsT1, leaves2, parameterToArgumentMap2, false);
			List<AbstractCodeMapping> mappings = new ArrayList<>(this.mappings);
			for(int i = numberOfMappings; i < mappings.size(); i++) {
				mappings.get(i).temporaryVariableAssignment(refactorings, leaves2, parentMapper != null);
			}
			// TODO remove non-mapped inner nodes from T1 corresponding to mapped expressions
						
			//find exact mappings, whose parents are not mapped, because they were mapped in the parent mapper
			List<CompositeStatementObject> composites1 = new ArrayList<>();
			List<CompositeStatementObject> composites2 = new ArrayList<>();
			for(AbstractCodeMapping mapping : this.mappings) {
				AbstractCodeFragment fragment1 = mapping.getFragment1();
				AbstractCodeFragment fragment2 = mapping.getFragment2();
				if(mapping instanceof LeafMapping && fragment1.getString().equals(fragment2.getString())) {
					CompositeStatementObject parent1 = fragment1.getParent();
					CompositeStatementObject parent2 = fragment2.getParent();
					while(parent1 != null && parent2 != null && !composites1.contains(parent1) && !composites2.contains(parent2) &&
							!alreadyMatched2(parent2) && operationBodyMapper.alreadyMatched1(parent1) && addedOperationBody != null && !parent2.equals(addedOperationBody.getCompositeStatement()) && parent1.getString().equals(parent2.getString())) {
						composites2.add(parent2);
						composites1.add(parent1);
						parent2 = parent2.getParent();
						parent1 = parent1.getParent();
					}
				}
			}
			numberOfMappings = this.mappings.size();
			processInnerNodes(composites1, composites2, leaves1, leaves2, parameterToArgumentMap2, false, false);
			mappings = new ArrayList<>(this.mappings);
			for(int i = numberOfMappings; i < mappings.size(); i++) {
				innerNodes2.remove(mappings.get(i).getFragment2());
			}
			//remove the leaves that were mapped with replacement, if they are not mapped again for a second time
			leaves1.removeAll(addedLeaves1);
			leaves2.removeAll(addedLeaves2);
			//remove the innerNodes that were mapped with replacement, if they are not mapped again for a second time
			innerNodes1.removeAll(addedInnerNodes1);
			innerNodes2.removeAll(addedInnerNodes2);
			if(nested) {
				mapSplitTryStatements(operationBodyMapper, innerNodes1, innerNodes2);
			}
			updateNonMappedLeavesT1(leaves1);
			updateNonMappedLeavesT2(leaves2);
			nonMappedInnerNodesT1.addAll(innerNodes1);
			nonMappedInnerNodesT2.addAll(innerNodes2);
			//restore the excluded statements in their original order
			if(!excludedLeaves1.isEmpty()) {
				Set<AbstractCodeFragment> remainingLeaves1 = new LinkedHashSet<>(leaves1);
				leaves1.clear();
				for(AbstractCodeFragment leaf1 : originalLeaves1) {
					if(remainingLeaves1.contains(leaf1) || excludedLeaves1.contains(leaf1)) {
						leaves1.add(leaf1);
					}
				}
			}
			if(!excludedInnerNodes1.isEmpty()) {
				Set<CompositeStatementObject> remainingInnerNodes1 = new LinkedHashSet<>(innerNodes1);
				innerNodes1.clear();
				for(CompositeStatementObject innerNode1 : originalInnerNodes1) {
					if(remainingInnerNodes1.contains(innerNode1) || excludedInnerNodes1.contains(innerNode1)) {
						innerNodes1.add(innerNode1);
					}
				}
			}
			
			for(AbstractCodeFragment statement : getNonMappedLeavesT2()) {
				temporaryVariableAssignment(statement, nonMappedLeavesT2);
			}
			for(AbstractCodeFragment statement : getNonMappedLeavesT1()) {
				inlinedVariableAssignment(statement, nonMappedLeavesT2);
			}
			processCommentsAndJavadoc(addedOperation);
			if(parentMapper != null && parentMapper.importListDiff != null) {
				if(parentMapper.importListDiff.getRemovedImports().size() > 0 && addedOperation.getNestedImports().size() > 0) {
					this.importListDiff = new UMLImportListDiff(new ArrayList<>(parentMapper.importListDiff.getRemovedImports()), addedOperation.getNestedImports());
				}
			}
		}
	}

	//a try statement split between a nested extracted method and the extracted method calling it: the caller mapped the try with the part it kept,
	//and this method got the other part, so the try is mapped a second time here, with its catch clauses of the same exception types, i.e., the with
	//statement and except DatabaseError, TimeoutError, ValueError moved to _persist_pull_request, except RepositoryNotRegisteredError kept in
	//_handle_pull_request_delivery calling it
	private void mapSplitTryStatements(UMLOperationBodyMapper callerMapper, List<CompositeStatementObject> innerNodes1, List<CompositeStatementObject> innerNodes2) {
		for(CompositeStatementObject composite2 : new ArrayList<>(innerNodes2)) {
			if(!(composite2 instanceof TryStatementObject try2) || alreadyMatched2(try2)) {
				continue;
			}
			TryStatementObject try1 = splitTryStatement(callerMapper, try2);
			if(try1 == null) {
				continue;
			}
			addMapping(createCompositeMapping(try1, try2, parameterToArgumentMap2, mappedChildrenRatio(try1, try2)));
			innerNodes2.remove(try2);
			for(CompositeStatementObject catch2 : try2.getCatchClauses()) {
				for(CompositeStatementObject catch1 : try1.getCatchClauses()) {
					if(!alreadyMatched2(catch2) && innerNodes1.contains(catch1) && !alreadyMatched1(catch1) && catch1.getString().equals(catch2.getString())) {
						addMapping(createCompositeMapping(catch1, catch2, parameterToArgumentMap2, mappedChildrenRatio(catch1, catch2)));
						innerNodes1.remove(catch1);
						innerNodes2.remove(catch2);
					}
				}
			}
		}
	}

	//the try statement of the original method having a statement mapped into the given try statement, when the caller mapper already mapped it to another try statement
	private TryStatementObject splitTryStatement(UMLOperationBodyMapper callerMapper, TryStatementObject try2) {
		for(AbstractCodeMapping mapping : mappings) {
			if(try2.getChildren().contains(mapping.getFragment2()) && mapping.getFragment1().getParent() instanceof TryStatementObject try1 &&
					!alreadyMatched1(try1) && callerMapper.alreadyMatched1(try1)) {
				return try1;
			}
		}
		return null;
	}

	//the share of the children directly nested in the two composites that are mapped to each other
	private double mappedChildrenRatio(CompositeStatementObject composite1, CompositeStatementObject composite2) {
		int mapped = 0;
		for(AbstractCodeMapping mapping : mappings) {
			if(composite1.getChildren().contains(mapping.getFragment1()) && composite2.getChildren().contains(mapping.getFragment2())) {
				mapped++;
			}
		}
		return (double)mapped / Math.max(1, Math.max(composite1.getChildren().size(), composite2.getChildren().size()));
	}

	//whether at least two operations existing before call the added operation; counted only when the javadoc of the added operation needs it,
	//and only up to two, since counting the calls of all operations of the class for each extracted method mapper is quadratic in the size of the class (apache/hive ba8a99e1, issue #606)
	private boolean calledFromDifferentMethods(UMLOperation addedOperation) {
		int totalCallCountFromDifferentMethods = 0;
		if(classDiff != null) {
			for(UMLOperation operation : classDiff.getNextClass().getOperations()) {
				AbstractCall delegateCall = operation.isDelegate();
				for(AbstractCall call : operation.getAllOperationInvocations()) {
					if(delegateCall != null && call.equals(delegateCall) && operation.equals(container1)) {
						continue;
					}
					if(call.matchesOperation(addedOperation, operation, classDiff, modelDiff)) {
						if(classDiff.getOriginalClass().containsOperationWithTheSameSignature(operation) ||
								classDiff.getOriginalClass().containsOperationWithTheSameSignatureIgnoringTypeParameters(operation)) {
							totalCallCountFromDifferentMethods++;
							if(totalCallCountFromDifferentMethods > 1) {
								return true;
							}
							break;
						}
					}
				}
			}
		}
		return false;
	}

	private void processCommentsAndJavadoc(UMLOperation addedOperation) {
		if(parentMapper != null && parentMapper.commentListDiff != null) {
			AbstractCodeMapping parentMapping = findParentMappingContainingOperationInvocation();
			Set<UMLComment> deletedComments = new LinkedHashSet<UMLComment>();
			for(Pair<UMLComment, UMLComment> pair : parentMapper.commentListDiff.getCommonComments()) {
				if(!pair.getLeft().getText().equals(pair.getRight().getText())) {
					deletedComments.add(pair.getLeft());
				}
			}
			if(parentMapping != null) {
				boolean containsReturn = false;
				if(parentMapping.getFragment1() instanceof CompositeStatementObject) {
					CompositeStatementObject comp = (CompositeStatementObject)parentMapping.getFragment1();
					for(AbstractCodeFragment fragment : comp.getLeaves()) {
						if(fragment.commonReturnStatement()) {
							containsReturn = true;
							break;
						}
					}
					if(comp.getAllStatements().size() == 1 || (comp.getAllStatements().size() == 2 && comp.getAllStatements().get(0).getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK))) {
						containsReturn = true;
					}
				}
				if(!containsReturn) {
					for(UMLComment deletedComment : parentMapper.commentListDiff.getDeletedComments()) {
						if(parentMapping.getFragment1().getLocationInfo().subsumes(deletedComment.getLocationInfo())) {
							deletedComments.add(deletedComment);
						}
					}
				}
				else {
					populateDeletedCommentsWithAnonymousClassDiffs(deletedComments);
				}
			}
			else {
				populateDeletedCommentsWithAnonymousClassDiffs(deletedComments);
			}
			for(UMLOperationBodyMapper childMapper : parentMapper.getChildMappers()) {
				if(childMapper.commentListDiff != null)
					deletedComments.addAll(childMapper.commentListDiff.getDeletedComments());
			}
			checkUnmatchedStatementsBeingCommented(new ArrayList<>(deletedComments), container2.getComments());
			this.commentListDiff = new UMLCommentListDiff(new ArrayList<>(deletedComments), container2.getComments(), this);
		}
		if(parentMapper != null && parentMapper.javadocDiff.isPresent() && addedOperation.getJavadoc() != null) {
			if((parentMapper.javadocDiff.get().getDeletedTags().size() > 0 || parentMapper.javadocDiff.get().getDeletedDocElements().size() > 0) && !calledFromDifferentMethods(addedOperation)) {
				UMLJavadocDiff childJavadocDiff = new UMLJavadocDiff(parentMapper.container1.getJavadoc(), addedOperation.getJavadoc(), parentMapper.javadocDiff.get());
				if(childJavadocDiff.getCommonTags().size() > 0 || childJavadocDiff.getCommonDocElements().size() > 0) {
					this.javadocDiff = Optional.of(childJavadocDiff);
				}
			}
		}
	}

	private void populateDeletedCommentsWithAnonymousClassDiffs(Set<UMLComment> deletedComments) {
		deletedComments.addAll(parentMapper.commentListDiff.getDeletedComments());
		for(UMLAnonymousClassDiff anonymousDiff : parentMapper.getAnonymousClassDiffs()) {
			for(UMLOperationBodyMapper mapper : anonymousDiff.getOperationBodyMapperList()) {
				if(operationInvocation != null && mapper.getContainer2().getLocationInfo().subsumes(operationInvocation.getLocationInfo())) {
					if(mapper.commentListDiff != null)
						deletedComments.addAll(mapper.commentListDiff.getDeletedComments());
				}
			}
		}
	}

	private void handleBlocks(CompositeStatementObject comp, List<CompositeStatementObject> innerNodes,
			Set<CompositeStatementObject> addedInnerNodes) {
		if(comp.getStatements().size() == 1 && comp.getStatements().get(0).getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			if(!innerNodes.contains(comp.getStatements().get(0))) {
				innerNodes.add((CompositeStatementObject)comp.getStatements().get(0));
				addedInnerNodes.add((CompositeStatementObject)comp.getStatements().get(0));
			}
		}
		if(comp.getStatements().size() == 2 && comp.getStatements().get(0).getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
				comp.getStatements().get(1).getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			if(!innerNodes.contains(comp.getStatements().get(0))) {
				innerNodes.add((CompositeStatementObject)comp.getStatements().get(0));
				addedInnerNodes.add((CompositeStatementObject)comp.getStatements().get(0));
			}
			if(!innerNodes.contains(comp.getStatements().get(1))) {
				innerNodes.add((CompositeStatementObject)comp.getStatements().get(1));
				addedInnerNodes.add((CompositeStatementObject)comp.getStatements().get(1));
			}
		}
	}

	void expandAnonymousAndLambdas(AbstractCodeFragment fragment, List<AbstractCodeFragment> leaves, List<CompositeStatementObject> innerNodes,
			Set<AbstractCodeFragment> addedLeaves, Set<CompositeStatementObject> addedInnerNodes,
			List<UMLAnonymousClass> anonymousClassList, Map<AbstractCodeFragment, VariableDeclarationContainer> map, VariableDeclarationContainer parentOperation, boolean excludeRootBlock) {
		//statements and the expressions of when entries with lambdas, i.e., is ObjectArrayDumpRecord -> record.elementIds.forEachIndexed { index, objectId -> ... };
		//an expression is not a statement, so the caller decides whether it is a leaf. Other expressions, i.e., the body of an expression lambda, are not expanded
		if(fragment instanceof StatementObject || fragment.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY_EXPRESSION)) {
			AbstractCodeFragment statement = fragment;
			if(fragment instanceof StatementObject && !leaves.contains(statement)) {
				leaves.add(statement);
				addedLeaves.add(statement);
			}
			if(!statement.getAnonymousClassDeclarations().isEmpty()) {
				for(UMLAnonymousClass anonymous : anonymousClassList) {
					if(statement.getLocationInfo().subsumes(anonymous.getLocationInfo())) {
						for(UMLOperation anonymousOperation : anonymous.getOperations()) {
							if(anonymousOperation.getBody() != null) {
								boolean exclude = false;
								if(parentMapper != null) {
									for(UMLAnonymousClassDiff anonymousClassDiff : parentMapper.getAnonymousClassDiffs()) {
										for(UMLOperationBodyMapper anonymousMethodMapper : anonymousClassDiff.getOperationBodyMapperList()) {
											if(anonymousMethodMapper.getContainer1().equals(anonymousOperation) || anonymousMethodMapper.getContainer2().equals(anonymousOperation)) {
												if(anonymousMethodMapper.getContainer1().getBodyHashCode() == anonymousMethodMapper.getContainer2().getBodyHashCode() &&
														anonymousOperation.getBodyHashCode() == anonymousMethodMapper.getContainer1().getBodyHashCode()) {
													exclude = true;
													break;
												}
											}
										}
									}
								}
								if(!exclude) {
									List<AbstractCodeFragment> anonymousClassLeaves = anonymousOperation.getBody().getCompositeStatement().getLeaves();
									for(AbstractCodeFragment anonymousLeaf : anonymousClassLeaves) {
										if(!leaves.contains(anonymousLeaf)) {
											leaves.add(anonymousLeaf);
											addedLeaves.add(anonymousLeaf);
											map.put(anonymousLeaf, anonymousOperation);
										}
									}
									List<CompositeStatementObject> anonymousClassInnerNodes = anonymousOperation.getBody().getCompositeStatement().getInnerNodes();
									for(CompositeStatementObject anonymousInnerNode : anonymousClassInnerNodes) {
										if(excludeRootBlock && anonymousInnerNode.equals(anonymousOperation.getBody().getCompositeStatement())) {
											continue;
										}
										if(!innerNodes.contains(anonymousInnerNode)) {
											innerNodes.add(anonymousInnerNode);
											addedInnerNodes.add(anonymousInnerNode);
											map.put(anonymousInnerNode, anonymousOperation);
										}
									}
								}
							}
						}
						for(UMLInitializer initializer : anonymous.getInitializers()) {
							List<AbstractCodeFragment> anonymousClassLeaves = initializer.getBody().getCompositeStatement().getLeaves();
							for(AbstractCodeFragment anonymousLeaf : anonymousClassLeaves) {
								if(!leaves.contains(anonymousLeaf)) {
									leaves.add(anonymousLeaf);
									addedLeaves.add(anonymousLeaf);
									map.put(anonymousLeaf, initializer);
								}
							}
							List<CompositeStatementObject> anonymousClassInnerNodes = initializer.getBody().getCompositeStatement().getInnerNodes();
							for(CompositeStatementObject anonymousInnerNode : anonymousClassInnerNodes) {
								if(excludeRootBlock && anonymousInnerNode.equals(initializer.getBody().getCompositeStatement())) {
									continue;
								}
								if(!innerNodes.contains(anonymousInnerNode)) {
									innerNodes.add(anonymousInnerNode);
									addedInnerNodes.add(anonymousInnerNode);
									map.put(anonymousInnerNode, initializer);
								}
							}
						}
					}
				}
			}
			expandLambdas(statement, leaves, innerNodes, addedLeaves, addedInnerNodes, anonymousClassList, map, parentOperation, excludeRootBlock);
		}
		//the lambdas in the condition of a composite statement, i.e., if(entries.stream().anyMatch(e -> e.isMapped() || e.hasProps()))
		else if(fragment instanceof CompositeStatementObject) {
			expandLambdas(fragment, leaves, innerNodes, addedLeaves, addedInnerNodes, anonymousClassList, map, parentOperation, excludeRootBlock);
		}
	}

	private void expandLambdas(AbstractCodeFragment statement, List<AbstractCodeFragment> leaves, List<CompositeStatementObject> innerNodes,
			Set<AbstractCodeFragment> addedLeaves, Set<CompositeStatementObject> addedInnerNodes,
			List<UMLAnonymousClass> anonymousClassList, Map<AbstractCodeFragment, VariableDeclarationContainer> map, VariableDeclarationContainer parentOperation, boolean excludeRootBlock) {
		for(LambdaExpressionObject lambda : statement.getLambdas()) {
			List<LambdaExpressionObject> nestedLambdas = new ArrayList<LambdaExpressionObject>();
			collectNestedLambdaExpressions(lambda, nestedLambdas);
			if(!withinAnonymousClass(lambda, statement, anonymousClassList)) {
				expandLambda(lambda, leaves, innerNodes, addedLeaves, addedInnerNodes, map, parentOperation, excludeRootBlock);
				registerExpandedLambdaOwner(lambda, statement);
			}
			for(LambdaExpressionObject nestedLambda : nestedLambdas) {
				if(!withinAnonymousClass(nestedLambda, statement, anonymousClassList)) {
					expandLambda(nestedLambda, leaves, innerNodes, addedLeaves, addedInnerNodes, map, parentOperation, excludeRootBlock);
					AbstractCodeFragment owner = statement;
					for(AbstractCodeFragment leaf : leaves) {
						if(leaf != statement && leaf.getLambdas().contains(nestedLambda)) {
							owner = leaf;
							break;
						}
					}
					registerExpandedLambdaOwner(nestedLambda, owner);
				}
			}
		}
	}

	//the expressions of when entries calling stream APIs are statements, i.e., is ObjectArrayDumpRecord -> record.elementIds.forEachIndexed { index, objectId -> ... }
	private static void addWhenEntryExpressionsWithStreamAPICalls(List<CompositeStatementObject> innerNodes, List<AbstractCodeFragment> leaves, Constants LANG) {
		List<AbstractCodeFragment> expressions = new ArrayList<>();
		for(CompositeStatementObject innerNode : innerNodes) {
			if(innerNode.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY)) {
				for(AbstractExpression expression : innerNode.getExpressions()) {
					if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY_EXPRESSION) && !leaves.contains(expression)) {
						expressions.add(expression);
					}
				}
			}
		}
		leaves.addAll(StreamAPIMatcher.statementsWithStreamAPICalls(expressions, LANG));
	}

	//JavaScript: the functions of object literals are both lambdas and operations of anonymous classes,
	//the lambdas within the anonymous class operations of the statement are not expanded, as the anonymous class operations are already expanded
	private static boolean withinAnonymousClass(LambdaExpressionObject lambda, AbstractCodeFragment statement, List<UMLAnonymousClass> anonymousClassList) {
		if(statement.getAnonymousClassDeclarations().isEmpty()) {
			return false;
		}
		for(UMLAnonymousClass anonymous : anonymousClassList) {
			if(statement.getLocationInfo().subsumes(anonymous.getLocationInfo()) && anonymous.getLocationInfo().subsumes(lambda.getLocationInfo())) {
				for(UMLOperation anonymousOperation : anonymous.getOperations()) {
					if(anonymousOperation.getLocationInfo().subsumes(lambda.getLocationInfo())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private void registerExpandedLambdaOwner(LambdaExpressionObject lambda, AbstractCodeFragment owner) {
		if(lambda.getBody() != null) {
			expandedLambdaOwners.put(lambda.getBody().getCompositeStatement(), owner);
		}
	}

	//the depth of a statement of an expanded lambda in the body of the operation, i.e., the depth of the statement with the lambda plus the depth in the lambda
	private int depthInBody(AbstractCodeFragment fragment) {
		CompositeStatementObject root = fragment.getParent();
		if(root == null && fragment instanceof CompositeStatementObject composite) {
			root = composite;
		}
		while(root != null && root.getParent() != null) {
			root = root.getParent();
		}
		AbstractCodeFragment owner = root != null ? expandedLambdaOwners.get(root) : null;
		return owner != null ? depthInBody(owner) + fragment.getDepth() : fragment.getDepth();
	}

	private void expandLambda(LambdaExpressionObject lambda, List<AbstractCodeFragment> leaves,
			List<CompositeStatementObject> innerNodes, Set<AbstractCodeFragment> addedLeaves,
			Set<CompositeStatementObject> addedInnerNodes, Map<AbstractCodeFragment, VariableDeclarationContainer> map,
			VariableDeclarationContainer parentOperation, boolean excludeRootBlock) {
		if(lambda.getBody() != null) {
			List<AbstractCodeFragment> lambdaLeaves = lambda.getBody().getCompositeStatement().getLeaves();
			for(AbstractCodeFragment lambdaLeaf : lambdaLeaves) {
				if(!leaves.contains(lambdaLeaf)) {
					leaves.add(lambdaLeaf);
					addedLeaves.add(lambdaLeaf);
					map.put(lambdaLeaf, parentOperation);
				}
			}
			List<CompositeStatementObject> lambdaInnerNodes = lambda.getBody().getCompositeStatement().getInnerNodes();
			for(CompositeStatementObject lambdaInnerNode : lambdaInnerNodes) {
				if(excludeRootBlock && lambdaInnerNode.equals(lambda.getBody().getCompositeStatement())) {
					continue;
				}
				if(!innerNodes.contains(lambdaInnerNode)) {
					innerNodes.add(lambdaInnerNode);
					addedInnerNodes.add(lambdaInnerNode);
					map.put(lambdaInnerNode, parentOperation);
				}
			}
		}
		//the expression of a lambda, or the tail expression of a Rust closure body, which the closure has with its body
		if(lambda.getExpression() != null) {
			AbstractCodeFragment lambdaLeaf = lambda.getExpression();
			if(!leaves.contains(lambdaLeaf)) {
				leaves.add(lambdaLeaf);
				addedLeaves.add(lambdaLeaf);
				map.put(lambdaLeaf, parentOperation);
			}
		}
	}

	public UMLOperationBodyMapper(UMLOperation removedOperation, UMLOperationBodyMapper operationBodyMapper,
			Map<String, String> parameterToArgumentMap1, Map<String, String> parameterToArgumentMap2, UMLAbstractClassDiff classDiff, AbstractCall operationInvocation, boolean nested) throws RefactoringMinerTimedOutException {
		this.parentMapper = operationBodyMapper;
		this.argumentization = new Argumentization(operationBodyMapper.argumentization);
		this.operationInvocation = operationInvocation;
		this.nested = nested;
		this.parameterToArgumentMap1 = parameterToArgumentMap1;
		this.parameterToArgumentMap2 = parameterToArgumentMap2;
		this.container1 = removedOperation;
		this.container2 = operationBodyMapper.container2;
		this.LANG1 = PathFileUtils.getLang(container1.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(container2.getLocationInfo().getFilePath());
		this.callSiteOperation = operationBodyMapper.container1;
		this.classDiff = classDiff;
		this.modelDiff = classDiff != null ? classDiff.getModelDiff() : null;
		this.mappings = new MappingSet();
		this.nonMappedLeavesT1 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedLeavesT2 = new ArrayList<AbstractCodeFragment>();
		this.nonMappedInnerNodesT1 = new ArrayList<CompositeStatementObject>();
		this.nonMappedInnerNodesT2 = new ArrayList<CompositeStatementObject>();
		this.parameterNameList1 = container1.getParameterNameList();
		this.parameterNameList2 = container2.getParameterNameList();
		OperationBody removedOperationBody = removedOperation.getBody();
		AbstractExpression removedOperationDefaultExpression = removedOperation.getDefaultExpression();
		if(removedOperationBody != null || removedOperationDefaultExpression != null) {
			List<AbstractCodeFragment> leavesT1 = new ArrayList<AbstractCodeFragment>();
			List<AbstractExpression> expressionsT1 = new ArrayList<AbstractExpression>();
			for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
				if(!mapping.getReplacements().isEmpty() || !equalFragments(mapping)) {
					AbstractCodeFragment fragment = mapping.getFragment1();
					if(fragment instanceof CompositeStatementObject) {
						CompositeStatementObject composite = (CompositeStatementObject)fragment;
						for(AbstractExpression expression : composite.getExpressions()) {
							if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME) &&
									mapping.getFragment1().getVariableDeclarations().toString().equals(mapping.getFragment2().getVariableDeclarations().toString())) {
								continue;
							}
							expressionsT1.add(expression);
						}
					}
					else {
						if(!leavesT1.contains(fragment))
							leavesT1.add(fragment);
					}
				}
			}
			leavesT1.addAll(operationBodyMapper.getNonMappedLeavesT1());
			for(CompositeStatementObject composite : operationBodyMapper.getNonMappedInnerNodesT1()) {
				for(AbstractExpression expression : composite.getExpressions()) {
					if(!expressionsT1.contains(expression))
						expressionsT1.add(expression);
				}
			}
			this.callsToInlinedMethod = callsToInlinedMethod(leavesT1);
			this.callsToInlinedMethod += callsToInlinedMethod(expressionsT1);
			
			List<AbstractCodeFragment> leaves2 = operationBodyMapper.getNonMappedLeavesT2();
			List<CompositeStatementObject> innerNodes2 = operationBodyMapper.getNonMappedInnerNodesT2();
			//adding leaves that were mapped with replacements or are inexact matches
			Set<AbstractCodeFragment> addedLeaves2 = new LinkedHashSet<AbstractCodeFragment>();
			//adding innerNodes that were mapped with replacements or are inexact matches
			Set<CompositeStatementObject> addedInnerNodes2 = new LinkedHashSet<CompositeStatementObject>();
			for(AbstractCodeFragment statement : new ArrayList<>(operationBodyMapper.getNonMappedLeavesT2())) {
				expandAnonymousAndLambdas(statement, leaves2, innerNodes2, addedLeaves2, addedInnerNodes2, operationBodyMapper.anonymousClassList2(), codeFragmentOperationMap2, container2, false);
			}
			List<AbstractCodeFragment> leaves1 = removedOperationBody != null ? removedOperation.getLeaves() : new ArrayList<>(List.of(removedOperationDefaultExpression));
			for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
				if(!returnWithVariableReplacement(mapping) && (!mapping.getReplacements().isEmpty() || !equalFragments(mapping) ||
						!mapping.getFragment1().getClass().equals(mapping.getFragment2().getClass()))) {
					AbstractCodeFragment fragment = mapping.getFragment2();
					expandAnonymousAndLambdas(fragment, leaves2, innerNodes2, addedLeaves2, addedInnerNodes2, operationBodyMapper.anonymousClassList2(), codeFragmentOperationMap2, container2, false);
					if(fragment instanceof CompositeStatementObject) {
						CompositeStatementObject comp = (CompositeStatementObject)fragment;
						if(!innerNodes2.contains(comp)) {
							innerNodes2.add(comp);
							addedInnerNodes2.add(comp);
						}
						handleBlocks(comp, innerNodes2, addedInnerNodes2);
					}
				}
				else if(mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
					for(AbstractCodeFragment leaf1 : leaves1) {
						if(mapping.getFragment2().getString().equals(leaf1.getString())) {
							CompositeStatementObject parent2 = mapping.getFragment2().getParent();
							if(parent2 != null && parent2.getParent() != null && (!operationBodyMapper.alreadyMatched2(parent2) || (parent2.isBlock() && !operationBodyMapper.alreadyMatched2(parent2.getParent())))) {
								AbstractCodeFragment fragment = mapping.getFragment2();
								expandAnonymousAndLambdas(fragment, leaves2, innerNodes2, addedLeaves2, addedInnerNodes2, operationBodyMapper.anonymousClassList2(), codeFragmentOperationMap2, container2, false);
								break;
							}
						}
					}
				}
			}
			for(UMLOperationBodyMapper childMapper : operationBodyMapper.childMappers) {
				if(childMapper.container2.getClassName().equals(removedOperation.getClassName()) || classDiff instanceof UMLClassMoveDiff) {
					for(AbstractCodeMapping mapping : childMapper.getMappings()) {
						if(!returnWithVariableReplacement(mapping) && (!mapping.getReplacements().isEmpty() || !equalFragments(mapping))) {
							AbstractCodeFragment fragment = mapping.getFragment2();
							expandAnonymousAndLambdas(fragment, leaves2, innerNodes2, addedLeaves2, addedInnerNodes2, childMapper.anonymousClassList2(), codeFragmentOperationMap2, container2, false);
							if(fragment instanceof CompositeStatementObject) {
								CompositeStatementObject comp = (CompositeStatementObject)fragment;
								if(!innerNodes2.contains(comp)) {
									innerNodes2.add(comp);
									addedInnerNodes2.add(comp);
								}
								handleBlocks(comp, innerNodes2, addedInnerNodes2);
							}
						}
					}
					for(AbstractCodeFragment fragment : childMapper.getNonMappedLeavesT2()) {
						expandAnonymousAndLambdas(fragment, leaves2, innerNodes2, addedLeaves2, addedInnerNodes2, childMapper.anonymousClassList2(), codeFragmentOperationMap2, container2, false);
					}
				}
			}
			//the statements of the expanded test callbacks already matched by their mappers are not inlined code,
			//i.e., the statements of the test callbacks of a module, whose it(...) calls are mapped with replacements
			//as well as the fragments within the statements matched identically by them, whose lambdas have no mapper,
			//i.e., () => new Observable((o) => o.error(standardError)) in an unchanged const linkStub = jest.fn(...) of a test
			Set<AbstractCodeFragment> matchedInLambdaMappers2 = new HashSet<>();
			List<LocationInfo> identicallyMatchedStatements2 = new ArrayList<>();
			collectFragmentsMatchedInLambdaMappers2(operationBodyMapper, matchedInLambdaMappers2, identicallyMatchedStatements2, Collections.newSetFromMap(new IdentityHashMap<>()));
			if(!matchedInLambdaMappers2.isEmpty() || !identicallyMatchedStatements2.isEmpty()) {
				Predicate<AbstractCodeFragment> accountedFor = fragment -> matchedInLambdaMappers2.contains(fragment) ||
						identicallyMatchedStatements2.stream().anyMatch(location -> location.subsumes(fragment.getLocationInfo()));
				leaves2.removeIf(leaf -> addedLeaves2.contains(leaf) && accountedFor.test(leaf));
				innerNodes2.removeIf(node -> addedInnerNodes2.contains(node) && accountedFor.test(node));
				addedLeaves2.removeIf(accountedFor);
				addedInnerNodes2.removeIf(accountedFor);
			}
			List<CompositeStatementObject> innerNodes1 = removedOperationBody != null ? removedOperationBody.getCompositeStatement().getInnerNodes() : new ArrayList<>();
			Set<AbstractCodeFragment> addedLeaves1 = new LinkedHashSet<AbstractCodeFragment>();
			Set<CompositeStatementObject> addedInnerNodes1 = new LinkedHashSet<CompositeStatementObject>();
			for(AbstractCodeFragment statement : new ArrayList<>(leaves1)) {
				expandAnonymousAndLambdas(statement, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, anonymousClassList1(), codeFragmentOperationMap1, container1, false);
				if(LANG1.equals(Constants.KOTLIN) || LANG2.equals(Constants.TYPESCRIPT)) {
					for(LambdaExpressionObject lambda : statement.getLambdas()) {
						expandLambda(lambda, leaves1, innerNodes1, addedLeaves1, addedInnerNodes1, codeFragmentOperationMap1, container1, true);
					}
				}
			}
			//replace parameters with arguments in leaves1
			if(!parameterToArgumentMap1.isEmpty()) {
				//check for temporary variables that the argument might be assigned to
				for(AbstractCodeFragment leave2 : leaves2) {
					List<VariableDeclaration> variableDeclarations = leave2.getVariableDeclarations();
					for(VariableDeclaration variableDeclaration : variableDeclarations) {
						for(String parameter : parameterToArgumentMap1.keySet()) {
							String argument = parameterToArgumentMap1.get(parameter);
							if(variableDeclaration.getInitializer() != null && argument.equals(variableDeclaration.getInitializer().toString())) {
								parameterToArgumentMap1.put(parameter, variableDeclaration.getVariableName());
							}
						}
					}
				}
			}
			argumentization.argumentize(leaves1, parameterToArgumentMap1);
			//replace parameters with arguments in leaves2
			argumentization.argumentize(leaves2, parameterToArgumentMap2);
			
			for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
				if(!mapping.getReplacements().isEmpty() || !equalFragments(mapping)) {
					AbstractCodeFragment fragment = mapping.getFragment2();
					if(fragment instanceof CompositeStatementObject) {
						CompositeStatementObject statement = (CompositeStatementObject)fragment;
						if(!innerNodes2.contains(statement)) {
							innerNodes2.add(statement);
							addedInnerNodes2.add(statement);
						}
					}
				}
				else if(mapping instanceof CompositeStatementObjectMapping) {
					if(((CompositeStatementObjectMapping)mapping).getCompositeChildMatchingScore() <= 0.01) {
						AbstractCodeFragment fragment = mapping.getFragment2();
						if(fragment instanceof CompositeStatementObject) {
							CompositeStatementObject statement = (CompositeStatementObject)fragment;
							if(!innerNodes2.contains(statement)) {
								innerNodes2.add(statement);
								addedInnerNodes2.add(statement);
							}
						}
					}
					else {
						//search for leaf mappings being inexact
						int subsumedLeafMappings = 0;
						int inExactSubsumedLeafMappings = 0;
						for(AbstractCodeMapping mapping2 : operationBodyMapper.getMappings()) {
							if(mapping2.equals(mapping)) {
								break;
							}
							if((mapping.getFragment1().getLocationInfo().subsumes(mapping2.getFragment1().getLocationInfo()) ||
									mapping.getFragment2().getLocationInfo().subsumes(mapping2.getFragment2().getLocationInfo())) &&
									!mapping.getFragment1().equals(mapping2.getFragment1()) && !mapping.getFragment2().equals(mapping2.getFragment2())) {
								subsumedLeafMappings++;
								if(!mapping2.getReplacements().isEmpty() || !equalFragments(mapping2)) {
									inExactSubsumedLeafMappings++;
								}
							}
						}
						if(inExactSubsumedLeafMappings == subsumedLeafMappings && subsumedLeafMappings > 0) {
							AbstractCodeFragment fragment = mapping.getFragment2();
							if(fragment instanceof CompositeStatementObject) {
								CompositeStatementObject statement = (CompositeStatementObject)fragment;
								if(!innerNodes2.contains(statement)) {
									innerNodes2.add(statement);
									addedInnerNodes2.add(statement);
								}
							}
						}
					}
				}
			}
			if(removedOperationBody != null) {
				innerNodes1.remove(removedOperationBody.getCompositeStatement());
			}
			innerNodes1.addAll(addedInnerNodes1);
			//replace parameters with arguments in innerNodes1
			argumentization.argumentize(innerNodes1, parameterToArgumentMap1);
			//replace parameters with arguments in innerNode2
			argumentization.argumentize(innerNodes2, parameterToArgumentMap2);
			//compare leaves from T1 with leaves from T2
			processLeaves(leaves1, leaves2, parameterToArgumentMap1, false);
			
			//compare inner nodes from T1 with inner nodes from T2
			processInnerNodes(innerNodes1, innerNodes2, leaves1, leaves2, parameterToArgumentMap1, false, false);
			
			Set<AbstractCodeFragment> streamAPIStatements1 = StreamAPIMatcher.statementsWithStreamAPICalls(leaves1, LANG1);
			Set<AbstractCodeFragment> streamAPIStatements2 = StreamAPIMatcher.statementsWithStreamAPICalls(leaves2, LANG2);
			if(streamAPIStatements1.size() == 0 && streamAPIStatements2.size() > 0) {
				new StreamAPIMatcher(this).processStreamAPIStatements(leaves1, leaves2, innerNodes1, streamAPIStatements2);
			}
			else if(streamAPIStatements1.size() > 0 && streamAPIStatements2.size() == 0) {
				new StreamAPIMatcher(this).processStreamAPIStatements(leaves1, leaves2, streamAPIStatements1, innerNodes2);
			}
			
			//match expressions in inner nodes from T2 with leaves from T1
			List<AbstractExpression> expressionsT2 = new ArrayList<AbstractExpression>();
			for(CompositeStatementObject composite : operationBodyMapper.getNonMappedInnerNodesT2()) {
				if(!addedInnerNodes2.contains(composite)) {
					for(AbstractExpression expression : composite.getExpressions()) {
						argumentization.argumentize(expression, parameterToArgumentMap2);
						expressionsT2.add(expression);
					}
				}
			}
			for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
				if(mapping instanceof CompositeStatementObjectMapping && !equalFragments(mapping)) {
					CompositeStatementObject composite = (CompositeStatementObject)mapping.getFragment2();
					for(AbstractExpression expression : composite.getExpressions()) {
						if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME) &&
								mapping.getFragment1().getVariableDeclarations().toString().equals(mapping.getFragment2().getVariableDeclarations().toString())) {
							continue;
						}
						if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE_EXCEPTION_NAME)) {
							continue;
						}
						argumentization.argumentize(expression, parameterToArgumentMap2);
						expressionsT2.add(expression);
					}
				}
			}
			int numberOfMappings = mappings.size();
			for(AbstractCodeMapping mapping : this.mappings) {
				if(mapping instanceof LeafMapping) {
					AbstractCodeFragment fragment1 = mapping.getFragment1();
					if(fragment1 instanceof StatementObject) {
						addedLeaves1.add((StatementObject)fragment1);
						leaves1.add((StatementObject)fragment1);
					}
				}
			}
			processLeaves(leaves1, expressionsT2, parameterToArgumentMap1, false);
			List<AbstractCodeMapping> mappings = new ArrayList<>(this.mappings);
			for(int i = numberOfMappings; i < mappings.size(); i++) {
				mappings.get(i).temporaryVariableAssignment(refactorings, leaves2, parentMapper != null);
			}
			
			//remove the leaves that were mapped with replacement, if they are not mapped again for a second time
			leaves1.removeAll(addedLeaves1);
			leaves2.removeAll(addedLeaves2);
			//remove the innerNodes that were mapped with replacement, if they are not mapped again for a second time
			innerNodes1.removeAll(addedInnerNodes1);
			innerNodes2.removeAll(addedInnerNodes2);
			updateNonMappedLeavesT1(leaves1);
			updateNonMappedLeavesT2(leaves2);
			nonMappedInnerNodesT1.addAll(innerNodes1);
			nonMappedInnerNodesT2.addAll(innerNodes2);
			
			for(AbstractCodeFragment statement : getNonMappedLeavesT2()) {
				temporaryVariableAssignment(statement, nonMappedLeavesT2);
			}
			for(AbstractCodeFragment statement : getNonMappedLeavesT1()) {
				inlinedVariableAssignment(statement, nonMappedLeavesT2);
			}
			if(parentMapper != null && parentMapper.commentListDiff != null) {
				AbstractCodeMapping parentMapping = findParentMappingContainingOperationInvocation();
				Set<UMLComment> addedComments = new LinkedHashSet<UMLComment>();
				if(parentMapping != null) {
					boolean containsReturn = false;
					if(parentMapping.getFragment2() instanceof CompositeStatementObject) {
						CompositeStatementObject comp = (CompositeStatementObject)parentMapping.getFragment2();
						for(AbstractCodeFragment fragment : comp.getLeaves()) {
							if(fragment.getString().equals(LANG2.RETURN_STATEMENT)) {
								containsReturn = true;
								break;
							}
						}
						if(comp.getAllStatements().size() == 1 || (comp.getAllStatements().size() == 2 && comp.getAllStatements().get(0).getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK))) {
							containsReturn = true;
						}
					}
					if(!containsReturn) {
						for(UMLComment addedComment : parentMapper.commentListDiff.getAddedComments()) {
							if(parentMapping.getFragment2().getLocationInfo().subsumes(addedComment.getLocationInfo())) {
								addedComments.add(addedComment);
							}
						}
					}
					else {
						populateAddedCommentsWithAnonymousClassDiffs(addedComments);
					}
				}
				else {
					populateAddedCommentsWithAnonymousClassDiffs(addedComments);
				}
				for(UMLOperationBodyMapper childMapper : parentMapper.getChildMappers()) {
					if(childMapper.commentListDiff != null)
						addedComments.addAll(childMapper.commentListDiff.getAddedComments());
				}
				checkUnmatchedStatementsBeingCommented(container1.getComments(), new ArrayList<>(addedComments));
				this.commentListDiff = new UMLCommentListDiff(container1.getComments(), new ArrayList<>(addedComments), this);
			}
			if(parentMapper != null && parentMapper.importListDiff != null) {
				if(parentMapper.importListDiff.getAddedImports().size() > 0 && removedOperation.getNestedImports().size() > 0) {
					this.importListDiff = new UMLImportListDiff(removedOperation.getNestedImports(), new ArrayList<>(parentMapper.importListDiff.getAddedImports()));
				}
			}
		}
	}

	private void populateAddedCommentsWithAnonymousClassDiffs(Set<UMLComment> addedComments) {
		addedComments.addAll(parentMapper.commentListDiff.getAddedComments());
		for(UMLAnonymousClassDiff anonymousDiff : parentMapper.getAnonymousClassDiffs()) {
			for(UMLOperationBodyMapper mapper : anonymousDiff.getOperationBodyMapperList()) {
				if(operationInvocation != null && mapper.getContainer1().getLocationInfo().subsumes(operationInvocation.getLocationInfo())) {
					if(mapper.commentListDiff != null)
						addedComments.addAll(mapper.commentListDiff.getAddedComments());
				}
			}
		}
	}

	//the tail expressions of two bodies, the default expressions of operations or the expressions of closures with a body, are the values of their containers,
	//and the tail expressions of two mapped blocks the values of the blocks: they are mapped to each other when the statement matching left them unmapped,
	//i.e., doubled -> result of a variable renamed in a Rust function. The tail expressions should have something in common, unlike self.flush() and Ok(()) (nushell 85aae22d).
	//A container has a single value, while a block can be mapped to one of many blocks, so the initializers of its variables are not checked for blocks
	private void mapTailExpressions(VariableDeclarationContainer container1, VariableDeclarationContainer container2, boolean isomorphic) {
		AbstractExpression tail1 = container1.getBody() != null ? container1.getDefaultExpression() : null;
		AbstractExpression tail2 = container2.getBody() != null ? container2.getDefaultExpression() : null;
		if(tail1 != null && tail2 != null && (StringBasedHeuristics.somethingInCommon(tail1, tail2, mappings) ||
				StringBasedHeuristics.usesVariableInitializedWith(tail1, tail2, container1) || StringBasedHeuristics.usesVariableInitializedWith(tail2, tail1, container2))) {
			mapTailExpressions(tail1, tail2, isomorphic);
		}
		//the tail expressions of mapped blocks, i.e., doubled -> result of if ok { let doubled = x * 2; doubled } else { 0 }
		for(AbstractCodeMapping mapping : new ArrayList<>(mappings)) {
			if(mapping instanceof CompositeStatementObjectMapping && mapping.getFragment1() instanceof CompositeStatementObject block1 &&
					mapping.getFragment2() instanceof CompositeStatementObject block2) {
				AbstractExpression blockTail1 = block1.getTailExpression();
				AbstractExpression blockTail2 = block2.getTailExpression();
				if(blockTail1 != null && blockTail2 != null && StringBasedHeuristics.somethingInCommon(blockTail1, blockTail2, mappings)) {
					mapTailExpressions(blockTail1, blockTail2, isomorphic);
				}
			}
		}
	}

	//the tail expression of a Rust body is not one of its statements, so it is extracted with the last statement of the body, when the extracted operation has the same tail expression,
	//i.e., is_range of is_math_expression_like(), whose last statements are extracted to is_literal_like(), which it returns (nushell c302d6f4)
	private void addExtractedTailExpression(UMLOperation operation1, UMLOperation operation2, UMLOperation addedOperation, Set<AbstractCodeFragment> extractedFragments) {
		AbstractExpression tail1 = operation1.getDefaultExpression();
		AbstractExpression tail2 = operation2.getDefaultExpression();
		AbstractExpression addedTail = addedOperation.getDefaultExpression();
		if(tail1 == null || addedTail == null || !tail1.getString().equals(addedTail.getString()) || (tail2 != null && tail1.getString().equals(tail2.getString()))) {
			return;
		}
		List<AbstractStatement> statements = operation1.getBody().getCompositeStatement().getStatements();
		if(!statements.isEmpty() && extractedFragments.contains(statements.get(statements.size()-1))) {
			extractedFragments.add(tail1);
		}
	}

	private void mapTailExpressions(AbstractExpression tail1, AbstractExpression tail2, boolean isomorphic) {
		if(extractedStatements.values().stream().noneMatch(fragments -> fragments.contains(tail1)) && !mappedFragmentsT1.contains(tail1) && !mappedFragmentsT2.contains(tail2)) {
			addMapping(createLeafMapping(tail1, tail2, new LinkedHashMap<String, String>(), false, isomorphic));
			nonMappedLeavesT1.remove(tail1);
			nonMappedLeavesT2.remove(tail2);
		}
	}

	//a leaf of an expanded lambda body is already non-mapped when the lambda mapper of its statement left it unmapped,
	//i.e., the body of useEffect(() => {...}) expanded because its nested lambdas changed
	private void updateNonMappedLeavesT1(List<AbstractCodeFragment> leaves1) {
		for(AbstractCodeFragment leaf : leaves1) {
			if(!mappedFragmentsT1.contains(leaf) && !nonMappedLeavesT1.contains(leaf)) {
				nonMappedLeavesT1.add(leaf);
			}
		}
	}

	//a leaf of an expanded lambda body is already non-mapped when the lambda mapper of its statement left it unmapped,
	//i.e., the body of useEffect(() => {...}) expanded because its nested lambdas changed
	private void updateNonMappedLeavesT2(List<AbstractCodeFragment> leaves2) {
		for(AbstractCodeFragment leaf : leaves2) {
			if(!mappedFragmentsT2.contains(leaf) && !nonMappedLeavesT2.contains(leaf)) {
				nonMappedLeavesT2.add(leaf);
			}
		}
	}

	public VariableDeclarationContainer getContainer1() {
		return container1;
	}

	public VariableDeclarationContainer getContainer2() {
		return container2;
	}

	public List<String> getParameterNameList1() {
		return parameterNameList1;
	}

	public List<String> getParameterNameList2() {
		return parameterNameList2;
	}

	public UMLOperation getOperation1() {
		if(container1 instanceof UMLOperation op1)
			return op1;
		return null;
	}

	public UMLOperation getOperation2() {
		if(container2 instanceof UMLOperation op2)
			return op2;
		return null;
	}

	public Set<Pair<VariableDeclaration, VariableDeclaration>> getMatchedVariables() {
		//the parameters of empty bodies and of signatures without body, i.e., push(client: ApolloClient<any>): void in a type literal
		if(matchedVariables.isEmpty() && (container1.hasEmptyBody() || container1.getBody() == null) && (container2.hasEmptyBody() || container2.getBody() == null) && operationSignatureDiff != null) {
			return operationSignatureDiff.getCommonParameters();
		}
		return matchedVariables;
	}

	public Set<Refactoring> getRefactorings() throws RefactoringMinerTimedOutException {
		computeRefactoringsWithinBody();

		if(parentMapper == null && getOperation1() != null && getOperation2() != null) {
			this.operationSignatureDiff = new UMLOperationDiff(this);
			Set<Refactoring> temp = operationSignatureDiff.getRefactorings();
			for(Refactoring refactoring : refactorings) {
				//remove redundant Add/Remove Parameter refactorings
				Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<>();
				if(refactoring.getRefactoringType().equals(RefactoringType.SPLIT_PARAMETER)) {
					SplitVariableRefactoring split = (SplitVariableRefactoring)refactoring;
					for(Refactoring ref : temp) {
						if(ref instanceof RemoveParameterRefactoring) {
							RemoveParameterRefactoring removeParameter = (RemoveParameterRefactoring)ref;
							if(split.getOldVariable().equals(removeParameter.getParameter().getVariableDeclaration())) {
								refactoringsToBeRemoved.add(ref);
							}
						}
						else if(ref instanceof AddParameterRefactoring) {
							AddParameterRefactoring addParameter = (AddParameterRefactoring)ref;
							if(split.getSplitVariables().contains(addParameter.getParameter().getVariableDeclaration())) {
								refactoringsToBeRemoved.add(ref);
							}
						}
					}
				}
				else if(refactoring.getRefactoringType().equals(RefactoringType.MERGE_PARAMETER)) {
					MergeVariableRefactoring merge = (MergeVariableRefactoring)refactoring;
					for(Refactoring ref : temp) {
						if(ref instanceof RemoveParameterRefactoring) {
							RemoveParameterRefactoring removeParameter = (RemoveParameterRefactoring)ref;
							if(merge.getMergedVariables().contains(removeParameter.getParameter().getVariableDeclaration())) {
								refactoringsToBeRemoved.add(ref);
							}
						}
						else if(ref instanceof AddParameterRefactoring) {
							AddParameterRefactoring addParameter = (AddParameterRefactoring)ref;
							if(merge.getNewVariable().equals(addParameter.getParameter().getVariableDeclaration())) {
								refactoringsToBeRemoved.add(ref);
							}
						}
					}
				}
				temp.removeAll(refactoringsToBeRemoved);
			}
			for(Refactoring refactoring : temp) {
				if(refactoring.getRefactoringType().equals(RefactoringType.RENAME_PARAMETER)) {
					RenameVariableRefactoring rename = (RenameVariableRefactoring)refactoring;
					matchedVariables.add(Pair.of(rename.getOriginalVariable(), rename.getRenamedVariable()));
				}
			}
			//a test becoming a parameterized test, whichever step paired them, i.e., @Test f0_sfa() -> @ParameterizedTest(name = "[{arguments}]") @ArgumentsSource(DncTestArguments.class) f0_sfa(),
			//which reads the configuration injected through the constructor of its class (DNC 3783aea8), or @Test statisticsFile_containsExpectedStats(@TempDir File tempDir)
			//-> @ParameterizedTest @EnumSource(RepairStrategy.class) statisticsFile_containsExpectedStats(RepairStrategy repairStrategy, @TempDir File tempDir) (sorald ceb2aa42),
			//unless the parameterized test is already reported with its data provider, which an equal refactoring would replace;
			//a test moved between a removed and an added class has no class diff, so UMLModelDiff reports it, and the class diff its mapper is handed to, if the move is tentative
			UMLOperation operation1 = getOperation1();
			UMLOperation operation2 = getOperation2();
			if(classDiff != null && UMLAbstractClassDiff.parameterizedByPairing(operation1, operation2) && !classDiff.parameterizedTestReported(operation2)) {
				temp.add(new ParameterizeTestRefactoring(this, classDiff.migratedTest(operation1)));
			}
			//the removed tests calling the helper that became the parameterized test with their values as rows,
			//i.e., All() { this.All(Linq.singleton(0), isEvenFunc, true); ... } with All(source, predicate, expected) -> @ParameterizedTest @MethodSource("All_TestData") All(source, predicate, expected)
			if(classDiff != null) {
				temp.addAll(classDiff.testsParameterizedThroughHelper(this));
			}
			this.refactorings.addAll(temp);
		}
		return refactorings;
	}

	public void computeRefactoringsWithinBody() throws RefactoringMinerTimedOutException {
		advancedAssertionMigrationMatcher().postProcessBeforeRefactorings();
		VariableReplacementAnalysis analysis = new VariableReplacementAnalysis(this, refactorings, classDiff, modelDiff, matchedVariables);
		refactorings.addAll(analysis.getVariableRenames());
		refactorings.addAll(analysis.getVariableMerges());
		refactorings.addAll(analysis.getVariableSplits());
		matchedVariables.addAll(analysis.getMatchedVariables());
		candidateAttributeRenames.addAll(analysis.getCandidateAttributeRenames());
		candidateAttributeMerges.addAll(analysis.getCandidateAttributeMerges());
		candidateAttributeSplits.addAll(analysis.getCandidateAttributeSplits());

		removedVariables = analysis.getRemovedVariables();
		removedVariables.addAll(analysis.getRemovedVariablesStoringTheReturnOfInlinedMethod());
		addedVariables = analysis.getAddedVariables();
		addedVariables.addAll(analysis.getAddedVariablesStoringTheReturnOfExtractedMethod());
		movedVariables = analysis.getMovedVariables();
		int assertThrows1 = 0;
		int assertThatThrownBy1 = 0;
		int assertTimeout1 = 0;
		int assume1 = 0;
		for(AbstractCall call : container1.getAllOperationInvocations()) {
			if(call.getName().equals(LANG1.ASSERT_THROWS)) {
				assertThrows1++;
			}
			if(call.getName().equals(LANG1.ASSERT_THAT_THROWN_BY)) {
				assertThatThrownBy1++;
			}
			else if(call.getName().equals("assertTimeout")) {
				assertTimeout1++;
			}
			else if(call.isAssumeCall()) {
				assume1++;
			}
		}
		Map<String, Set<AbstractCodeMapping>> assertThrowsMappings = new LinkedHashMap<>();
		Map<String, Set<AbstractCodeMapping>> assertThatThrownByMappings = new LinkedHashMap<>();
		Map<String, Set<AbstractCodeMapping>> assertTimeoutMappings = new LinkedHashMap<>();
		Map<String, Set<AbstractCodeMapping>> assumeMappings = new LinkedHashMap<>();
		List<AbstractCall> assertThrowsCalls = new ArrayList<AbstractCall>();
		List<AbstractCall> assertTimeoutCalls = new ArrayList<AbstractCall>();
		List<AbstractCall> assertThatThrownByCalls = new ArrayList<AbstractCall>();
		List<AbstractCall> assumeCalls = new ArrayList<AbstractCall>();
		for(AbstractCall call : container2.getAllOperationInvocations()) {
			if(call.getName().equals(LANG2.ASSERT_THROWS)) {
				populate(call, assertThrowsCalls, assertThrowsMappings);
			}
			else if(call.getName().equals("assertTimeout")) {
				populate(call, assertTimeoutCalls, assertTimeoutMappings);
			}
			else if(call.getName().equals(LANG2.ASSERT_THAT_THROWN_BY)) {
				populate(call, assertThatThrownByCalls, assertThatThrownByMappings);
			}
			else if(call.isAssumeCall()) {
				populate(call, assumeCalls, assumeMappings);
			}
		}
		createAssertRefactorings(assertThrows1, assertThrowsMappings, assertThrowsCalls, (set, assertThrowsCall) -> new AssertThrowsRefactoring(set, assertThrowsCall, container1, container2));
		createAssertRefactorings(assertTimeout1, assertTimeoutMappings, assertTimeoutCalls, (set, assertTimeoutCall) -> new AssertTimeoutRefactoring(set, assertTimeoutCall, container1, container2));
		createAssertRefactorings(assertThatThrownBy1, assertThatThrownByMappings, assertThatThrownByCalls, (set, assertThrowsCall) -> new AssertThrowsRefactoring(set, assertThrowsCall, container1, container2));
		createAssertRefactorings(assume1, assumeMappings, assumeCalls, (set, assumeCall) -> new AssumeRefactoring(set, assumeCall, container1, container2));
	}

	private void createAssertRefactorings(int assertCountBefore, Map<String, Set<AbstractCodeMapping>> assertMappings,
			List<AbstractCall> assertCalls,
			BiFunction<Set<AbstractCodeMapping>, AbstractCall, AssertionRefactoring> assertionRefProvider) {
		if(assertCountBefore < assertCalls.size()) {
			for(AbstractCall assertCall : assertCalls) {
				Set<AbstractCodeMapping> set = assertMappings.get(assertCall.actualString());
				if(set != null && set.size() > 0) {
					AbstractCodeMapping firstMapping = set.iterator().next();
					AbstractCall call2 = firstMapping.getFragment2().invocationCoveringEntireFragment();
					if(call2 != null && call2.equals(assertCall)) {
						AbstractCall call1 = firstMapping.getFragment1().invocationCoveringEntireFragment();
						if(call1 != null && call1.equalArguments(call2) && !isAssumeRefactoring(call1, call2)) {
							continue;
						}
					}
					AssertionRefactoring ref = assertionRefProvider.apply(set, assertCall);
					refactorings.add(ref);
					if(ref instanceof AssertThrowsRefactoring assertThrows) {
						handleAdditionalAssertThrowMappings(firstMapping, assertThrows);
					}
				}
			}
		}
	}

	private static boolean isAssumeRefactoring(AbstractCall call1, AbstractCall call2) {
		return call2.isAssumeCall() && call1.isAssertCall() && removePrefix(call1).equals(removePrefix(call2));
	}

	private static String removePrefix(AbstractCall call1) {
		if (call1.isAssertCall()) return call1.getName().substring("assert".length());
		if (call1.isAssumeCall()) return call1.getName().substring("assume".length());
		return call1.getName();
	}

	private void populate(AbstractCall call, List<AbstractCall> calls, Map<String, Set<AbstractCodeMapping>> codeMappings) {
		calls.add(call);
		for(AbstractCodeMapping mapping : this.mappings) {
			if(call.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo()) || mapping.getFragment2().getLocationInfo().subsumes(call.getLocationInfo())) {
				if(parentMapper != null && parentMapper.getMappings().contains(mapping)) {
					continue;
				}
				if(codeMappings.containsKey(call.actualString())) {
					codeMappings.get(call.actualString()).add(mapping);
				}
				else {
					Set<AbstractCodeMapping> mappings = new LinkedHashSet<AbstractCodeMapping>();
					mappings.add(mapping);
					codeMappings.put(call.actualString(), mappings);
				}
			}
		}
	}

	void addCompositeReplacement(AbstractCodeMapping mapping, Set<AbstractCodeFragment> additionallyMatchedStatements1,
			Set<AbstractCodeFragment> additionallyMatchedStatements2) {
		CompositeReplacement compositeReplacement = mapping.containsCompositeReplacement();
		if(compositeReplacement != null) {
			compositeReplacement.getAdditionallyMatchedStatements1().addAll(additionallyMatchedStatements1);
			compositeReplacement.getAdditionallyMatchedStatements2().addAll(additionallyMatchedStatements2);
		}
		else {
			mapping.addReplacement(new CompositeReplacement(mapping.getFragment1().getString(), mapping.getFragment2().getString(),
					additionallyMatchedStatements1, additionallyMatchedStatements2));
		}
	}

	void addSubExpressionMappings(AbstractCodeMapping mapping, List<LeafMapping> newLeafMappings) {
		for(LeafMapping newLeafMapping : newLeafMappings) {
			mapping.addSubExpressionMapping(newLeafMapping);
			if(!mappings.contains(newLeafMapping)) {
				mappings.add(newLeafMapping);
				mappedFragmentsT1.add(newLeafMapping.getFragment1());
				mappedFragmentsT2.add(newLeafMapping.getFragment2());
			}
		}
	}

	List<LeafExpression> findExpressionsInMappings(String expression) {
		for(AbstractCodeMapping mapping : mappings) {
			List<LeafExpression> matches = mapping.getFragment2().findExpression(expression);
			if(!matches.isEmpty()) {
				return matches;
			}
		}
		return Collections.emptyList();
	}

	void removeMatchedVariables(AbstractCodeFragment fragment) {
		if(removedVariables == null) {
			return;
		}
		removedVariables.removeAll(fragment.getVariableDeclarations());
	}

	private void handleAdditionalAssertThrowMappings(AbstractCodeMapping firstMapping, AssertThrowsRefactoring ref) {
		UMLOperation operation1 = getOperation1();
		UMLOperation operation2 = getOperation2();
		if(operation1 != null && operation2 != null) {
			boolean expectedFound = false;
			for(UMLAnnotation annotation : operation1.getAnnotations()) {
				Map<String, AbstractExpression> memberValuePairs = annotation.getMemberValuePairs();
				if(memberValuePairs.containsKey("expected")) {
					expectedFound = true;
					AbstractExpression expectedException = memberValuePairs.get("expected");
					for(AbstractCodeFragment fragment2 : nonMappedLeavesT2) {
						List<LeafExpression> leafExpressions = fragment2.findExpression(expectedException.getString());
						if(leafExpressions.size() == 1) {
							LeafMapping leafMapping = new LeafMapping(expectedException, leafExpressions.get(0), operation1, operation2);
							ref.addSubExpressionMapping(leafMapping);
							break;
						}
						if(fragment2 instanceof AbstractExpression) {
							for(AbstractCodeMapping mapping : mappings) {
								if(mapping instanceof LeafMapping && !mapping.getFragment2().equals(fragment2) && mapping.getFragment2().getLocationInfo().subsumes(fragment2.getLocationInfo())) {
									leafExpressions = mapping.getFragment2().findExpression(expectedException.getString());
									if(leafExpressions.size() == 1) {
										LeafMapping leafMapping = new LeafMapping(expectedException, leafExpressions.get(0), operation1, operation2);
										ref.addSubExpressionMapping(leafMapping);
										break;
									}
								}
							}
						}
					}
					if(nonMappedLeavesT2.isEmpty()) {
						List<LeafExpression> leafExpressions = firstMapping.getFragment2().findExpression(expectedException.getString());
						if(leafExpressions.size() == 1) {
							LeafMapping leafMapping = new LeafMapping(expectedException, leafExpressions.get(0), operation1, operation2);
							ref.addSubExpressionMapping(leafMapping);
							break;
						}
					}
				}
			}
			if(!expectedFound) {
				List<LeafExpression> typeLiterals1 = new ArrayList<>();
				List<LeafExpression> stringLiterals1 = new ArrayList<>();
				for(AbstractCodeFragment fragment1 : nonMappedLeavesT1) {
					typeLiterals1.addAll(fragment1.getTypeLiterals());
					stringLiterals1.addAll(fragment1.getStringLiterals());
				}
				List<LeafExpression> typeLiterals2 = new ArrayList<>();
				List<LeafExpression> stringLiterals2 = new ArrayList<>();
				for(AbstractCodeFragment fragment2 : nonMappedLeavesT2) {
					typeLiterals2.addAll(fragment2.getTypeLiterals());
					stringLiterals2.addAll(fragment2.getStringLiterals());
				}
				if(typeLiterals1.size() == typeLiterals2.size()) {
					for(int i=0; i<typeLiterals1.size(); i++) {
						LeafExpression expr1 = typeLiterals1.get(i);
						LeafExpression expr2 = typeLiterals2.get(i);
						if(expr1.getString().equals(expr2.getString())) {
							LeafMapping leafMapping = new LeafMapping(expr1, expr2, operation1, operation2);
							ref.addSubExpressionMapping(leafMapping);
						}
					}
				}
				if(stringLiterals1.size() == stringLiterals2.size()) {
					for(int i=0; i<stringLiterals1.size(); i++) {
						LeafExpression expr1 = stringLiterals1.get(i);
						LeafExpression expr2 = stringLiterals2.get(i);
						if(expr1.getString().equals(expr2.getString())) {
							LeafMapping leafMapping = new LeafMapping(expr1, expr2, operation1, operation2);
							ref.addSubExpressionMapping(leafMapping);
						}
					}
				}
			}
		}
	}

	public Set<Refactoring> getRefactoringsAfterPostProcessing() {
		return refactorings;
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

	public Set<UMLAnonymousClassDiff> getAnonymousClassDiffs() {
		if(pendingAnonymousClassDiffs.isEmpty())
			return anonymousClassDiffs;
		Set<UMLAnonymousClassDiff> diffs = new LinkedHashSet<UMLAnonymousClassDiff>(anonymousClassDiffs);
		for(PendingAnonymousClassDiff pending : pendingAnonymousClassDiffs) {
			if(!diffs.contains(pending.anonymousClassDiff()) && isMapped(pending.statement1(), pending.statement2())) {
				diffs.add(pending.anonymousClassDiff());
			}
		}
		return diffs;
	}

	private boolean isMapped(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment1() == statement1 && mapping.getFragment2() == statement2) {
				return true;
			}
		}
		return false;
	}

	void addAnonymousClassDiff(UMLAnonymousClassDiff anonymousClassDiff) {
		anonymousClassDiffs.add(anonymousClassDiff);
	}

	//the anonymous classes without operations matched by their names, i.e., Python dictionaries and TypeScript object literals
	public boolean matchedThroughAttributes(UMLAnonymousClassDiff anonymousClassDiff) {
		for(PendingAnonymousClassDiff pending : pendingAnonymousClassDiffs) {
			if(pending.anonymousClassDiff() == anonymousClassDiff) {
				return true;
			}
		}
		return false;
	}

	void addPendingAnonymousClassDiff(UMLAnonymousClassDiff anonymousClassDiff, AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		pendingAnonymousClassDiffs.add(new PendingAnonymousClassDiff(anonymousClassDiff, statement1, statement2));
	}

	public Set<AbstractCodeMapping> getMappings() {
		return mappings;
	}

	public List<AbstractCodeFragment> getNonMappedLeavesT1() {
		return nonMappedLeavesT1;
	}

	public List<AbstractCodeFragment> getNonMappedLeavesT2() {
		return nonMappedLeavesT2;
	}

	public List<CompositeStatementObject> getNonMappedInnerNodesT1() {
		return nonMappedInnerNodesT1;
	}

	public List<CompositeStatementObject> getNonMappedInnerNodesT2() {
		return nonMappedInnerNodesT2;
	}

	public List<CompositeReplacement> getCompositeReplacements() {
		List<CompositeReplacement> composites = new ArrayList<>();
		for(AbstractCodeMapping mapping : getMappings()) {
			CompositeReplacement composite = mapping.containsCompositeReplacement();
			if(composite != null) {
				composites.add(composite);
			}
		}
		return composites;
	}

	public boolean containsOnlyBlockMappings() {
		int count = 0;
		for(AbstractCodeMapping mapping : getMappings()) {
			if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				count++;
			}
			else if(mapping.getFragment1().getVariables().size() == 1 && mapping.getFragment2().getVariables().size() == 1 &&
					mapping.getFragment1().getString().equals(LANG1.RETURN_SPACE + mapping.getFragment1().getVariables().get(0).getString() + LANG1.STATEMENT_TERMINATION) &&
					mapping.getFragment2().getString().equals(LANG2.RETURN_SPACE + mapping.getFragment2().getVariables().get(0).getString() + LANG2.STATEMENT_TERMINATION)) {
				count++;
			}
		}
		return count > 0 && count == getMappings().size();
	}

	public boolean containsOnlySystemCalls() {
		int count = 0;
		for(AbstractCodeMapping mapping : getMappings()) {
			if(mapping.getFragment1().getString().startsWith("System.") && mapping.getFragment2().getString().startsWith("System.") &&
					!mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
				count++;
			}
			else if(mapping.getFragment1().throwsNewException() && mapping.getFragment2().throwsNewException() &&
					!mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
				count++;
			}
			else if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				count++;
			}
			else if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) && mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK)) {
				count++;
			}
			else if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
					!mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
				count++;
			}
		}
		return count > 0 && count == getMappings().size();
	}

	public int mappingsWithoutBlocks() {
		int count = 0;
		Set<LeafMapping> subExpressionMappings = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : getMappings()) {
			subExpressionMappings.addAll(mapping.getSubExpressionMappings());
			if(mapping.getFragment1().countableStatement() && mapping.getFragment2().countableStatement() && !subExpressionMappings.contains(mapping))
				count++;
		}
		return count;
	}

	//the mappings of returns whose entire expression is replaced, when one of them returns from a function nested in the container, i.e., a callback or an object method,
	//which share only the return with the other statement, i.e., return queryStorage; of getStorage() -> return !!wrapperState...; of every((info) => {...}) (compass 00209272),
	//unlike the returns of the containers themselves, i.e., return !halt.get(); -> return firing; of the extracted isFiring() (drools 1bf2875e)
	public int nestedReplacedReturnMappings() {
		int count = 0;
		for(AbstractCodeMapping mapping : getMappings()) {
			if(returnOfReplacedExpression(mapping, LANG1, LANG2) &&
					(!ownStatement(container1, mapping.getFragment1()) || !ownStatement(container2, mapping.getFragment2()))) {
				count++;
			}
		}
		return count;
	}

	//a statement of the container itself, not of a function nested in it
	private static boolean ownStatement(VariableDeclarationContainer container, AbstractCodeFragment fragment) {
		if(container.getBody() != null) {
			return container.getBody().getCompositeStatement().getLeaves().contains(fragment);
		}
		if(container instanceof ModuleContainer module) {
			return module.getLeaves().contains(fragment);
		}
		return true;
	}

	//the mappings of statements calling lambdas with non-empty bodies, which share no other mapped statement than their nested shells and blocks,
	//i.e., useEffect(() => { return () => { suspenseCache.remove(query, variables); }; }, []); and useEffect(() => { clearTimeout(timeout); return () => { timeout = setTimeout(cleanup); }; }, []);
	public int lambdaShellMappings() {
		int count = 0;
		for(AbstractCodeMapping mapping : getMappings()) {
			if(mapping instanceof LeafMapping && mapping.getFragment1().countableStatement() && mapping.getFragment2().countableStatement() && lambdaShell(mapping))
				count++;
		}
		return count;
	}

	private boolean lambdaShell(AbstractCodeMapping mapping) {
		List<LambdaExpressionObject> lambdas1 = mapping.getFragment1().getLambdas().stream().filter(lambda -> lambda.getBody() != null).toList();
		List<LambdaExpressionObject> lambdas2 = mapping.getFragment2().getLambdas().stream().filter(lambda -> lambda.getBody() != null).toList();
		if(lambdas1.isEmpty() || lambdas2.isEmpty() || lambdas1.stream().allMatch(lambda -> lambda.getBody().getCompositeStatement().getStatements().isEmpty()))
			return false;
		for(AbstractCodeMapping other : getMappings()) {
			if(other != mapping && other.getFragment1().countableStatement() && other.getFragment2().countableStatement() &&
					lambdas1.stream().anyMatch(lambda -> lambda.getLocationInfo().subsumes(other.getFragment1().getLocationInfo())) &&
					lambdas2.stream().anyMatch(lambda -> lambda.getLocationInfo().subsumes(other.getFragment2().getLocationInfo())) &&
					!(other instanceof LeafMapping && lambdaShell(other)))
				return false;
		}
		return true;
	}

	public int nonMappedElementsT1() {
		int nonMappedInnerNodeCount = 0;
		for(CompositeStatementObject composite : getNonMappedInnerNodesT1()) {
			if(composite.countableStatement())
				nonMappedInnerNodeCount++;
		}
		int nonMappedLeafCount = 0;
		for(AbstractCodeFragment statement : getNonMappedLeavesT1()) {
			if(statement.countableStatement())
				nonMappedLeafCount++;
		}
		return nonMappedLeafCount + nonMappedInnerNodeCount;
	}

	//the statements within the lambdas of container1 left unmapped, which the non-mapped lists exclude after expanding the lambdas for matching,
	//while their mapped statements count as mappings, i.e., the useCallback callback of a React hook inlined to its caller
	public int nonMappedLambdaElementsT1() {
		Map<AbstractCodeFragment, AbstractCodeFragment> counterparts = new HashMap<>();
		for(AbstractCodeMapping mapping : mappings) {
			counterparts.put(mapping.getFragment1(), mapping.getFragment2());
		}
		return container1 != null && container1.getBody() != null ? nonMappedLambdaElements(container1.getBody().getCompositeStatement(), counterparts, nonMappedLeavesT1, nonMappedInnerNodesT1) : 0;
	}

	//the lambdas of an unmapped statement, i.e., return useSyncExternalStore(useCallback((forceUpdate) => {...}), ...),
	//of a statement mapped to one without lambdas, i.e., subscribeTimeoutRef.current = setTimeout(() => {...}) and previousVariables.current = variables,
	//and the lambdas without mapped statements (besides their body block) of a statement mapped to one with lambda bodies are not compared with the other side,
	//while the lambda of a statement mapped to another statement with lambdas is compared together with that statement, i.e., $(e).change((e1, param1) -> {...});
	//or replaced with a method reference, i.e., cart -> {...} and this::validateForm; the nested lambdas are checked in both cases
	private static int nonMappedLambdaElements(CompositeStatementObject body, Map<AbstractCodeFragment, AbstractCodeFragment> counterparts,
			List<AbstractCodeFragment> nonMappedLeaves, List<CompositeStatementObject> nonMappedInnerNodes) {
		Deque<Pair<LambdaExpressionObject, Boolean>> lambdas = new ArrayDeque<>();
		List<AbstractCodeFragment> statements = new ArrayList<>(body.getLeaves());
		statements.addAll(body.getInnerNodes());
		for(AbstractCodeFragment statement : statements) {
			addLambdas(statement, counterparts, lambdas);
		}
		int count = 0;
		Set<LambdaExpressionObject> visited = Collections.newSetFromMap(new IdentityHashMap<>());
		while(!lambdas.isEmpty()) {
			Pair<LambdaExpressionObject, Boolean> pair = lambdas.poll();
			LambdaExpressionObject lambda = pair.getLeft();
			if(!visited.add(lambda) || lambda.getBody() == null) {
				continue;
			}
			CompositeStatementObject lambdaBody = lambda.getBody().getCompositeStatement();
			List<AbstractCodeFragment> fragments = new ArrayList<>(lambdaBody.getLeaves());
			fragments.addAll(lambdaBody.getInnerNodes());
			fragments.remove(lambdaBody);
			for(AbstractCodeFragment fragment : fragments) {
				if(pair.getRight() && !counterparts.containsKey(fragment) && !nonMappedLeaves.contains(fragment) && !nonMappedInnerNodes.contains(fragment) && fragment.countableStatement()) {
					count++;
				}
				addLambdas(fragment, counterparts, lambdas);
			}
		}
		return count;
	}

	//each lambda of the fragment, with whether it is compared with the other side
	private static void addLambdas(AbstractCodeFragment fragment, Map<AbstractCodeFragment, AbstractCodeFragment> counterparts, Deque<Pair<LambdaExpressionObject, Boolean>> lambdas) {
		AbstractCodeFragment counterpart = counterparts.get(fragment);
		for(LambdaExpressionObject lambda : fragment.getLambdas()) {
			boolean uncompared = counterpart == null || counterpart.getLambdas().isEmpty() ||
					(lambda.getBody() != null && counterpart.getLambdas().stream().anyMatch(other -> other.getBody() != null) &&
					lambda.getBody().getCompositeStatement().getLeaves().stream().noneMatch(counterparts::containsKey) &&
					lambda.getBody().getCompositeStatement().getInnerNodes().stream().noneMatch(node -> node != lambda.getBody().getCompositeStatement() && counterparts.containsKey(node)));
			lambdas.add(Pair.of(lambda, uncompared));
		}
	}

	public int nonMappedLeafElementsT1() {
		int nonMappedLeafCount = 0;
		for(AbstractCodeFragment statement : getNonMappedLeavesT1()) {
			if(statement.countableStatement())
				nonMappedLeafCount++;
		}
		return nonMappedLeafCount;
	}

	public int nonMappedElementsT2() {
		int nonMappedInnerNodeCount = 0;
		for(CompositeStatementObject composite : getNonMappedInnerNodesT2()) {
			if(composite.countableStatement())
				nonMappedInnerNodeCount++;
		}
		int nonMappedLeafCount = 0;
		for(AbstractCodeFragment statement : getNonMappedLeavesT2()) {
			if(statement.countableStatement() && !isTemporaryVariableAssignment(statement))
				nonMappedLeafCount++;
		}
		return nonMappedLeafCount + nonMappedInnerNodeCount;
	}

	public int nonMappedLeafElementsT2() {
		int nonMappedLeafCount = 0;
		for(AbstractCodeFragment statement : getNonMappedLeavesT2()) {
			if(statement.countableStatement() && !isTemporaryVariableAssignment(statement))
				nonMappedLeafCount++;
		}
		return nonMappedLeafCount;
	}

	private boolean isTemporaryVariableAssignment(AbstractCodeFragment statement) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof ExtractVariableRefactoring) {
				ExtractVariableRefactoring extractVariable = (ExtractVariableRefactoring)refactoring;
				if(statement.getVariableDeclarations().contains(extractVariable.getVariableDeclaration())) {
					return true;
				}
			}
		}
		return false;
	}

	private void inlinedVariableAssignment(AbstractCodeFragment statement, List<AbstractCodeFragment> nonMappedLeavesT2) throws RefactoringMinerTimedOutException {
		UMLAbstractClassDiff classDiff = this.classDiff != null ? this.classDiff : parentMapper != null ? parentMapper.classDiff : null;
		for(AbstractCodeMapping mapping : getMappings()) {
			int refactoringCount = mapping.getRefactorings().size();
			mapping.inlinedVariableAssignment(statement, nonMappedLeavesT2, classDiff, parentMapper != null, getMappings());
			if(refactoringCount < mapping.getRefactorings().size()) {
				this.anonymousClassDiffs.addAll(mapping.getAnonymousClassDiffs());
				for(Refactoring newRefactoring : mapping.getRefactorings()) {
					addRefactoring(newRefactoring);
				}
			}
		}
	}

	private void temporaryVariableAssignment(AbstractCodeFragment statement, List<AbstractCodeFragment> nonMappedLeavesT2) throws RefactoringMinerTimedOutException {
		UMLAbstractClassDiff classDiff = this.classDiff != null ? this.classDiff : parentMapper != null ? parentMapper.classDiff : null;
		for(AbstractCodeMapping mapping : getMappings()) {
			int refactoringCount = mapping.getRefactorings().size();
			mapping.temporaryVariableAssignment(statement, nonMappedLeavesT2, classDiff, parentMapper != null, mappings);
			if(refactoringCount < mapping.getRefactorings().size()) {
				this.anonymousClassDiffs.addAll(mapping.getAnonymousClassDiffs());
				for(Refactoring newRefactoring : mapping.getRefactorings()) {
					addRefactoring(newRefactoring);
				}
			}
		}
	}

	public int nonMappedElementsT2CallingAddedOperation(List<? extends VariableDeclarationContainer> addedOperations) {
		int nonMappedInnerNodeCount = 0;
		for(CompositeStatementObject composite : getNonMappedInnerNodesT2()) {
			if(composite.countableStatement()) {
				for(AbstractCall invocation : composite.getMethodInvocations()) {
					for(VariableDeclarationContainer operation : addedOperations) {
						if(invocation.matchesOperation(operation, container2, classDiff, modelDiff)) {
							nonMappedInnerNodeCount++;
							break;
						}
					}
				}
			}
		}
		int nonMappedLeafCount = 0;
		for(AbstractCodeFragment statement : getNonMappedLeavesT2()) {
			if(statement.countableStatement()) {
				for(AbstractCall invocation : statement.getMethodInvocations()) {
					for(VariableDeclarationContainer operation : addedOperations) {
						if(invocation.matchesOperation(operation, container2, classDiff, modelDiff)) {
							nonMappedLeafCount++;
							break;
						}
					}
				}
			}
		}
		return nonMappedLeafCount + nonMappedInnerNodeCount;
	}

	public int mappedElementsT2CallingAddedOperation(List<? extends VariableDeclarationContainer> addedOperations) {
		int mappedNodeCount = 0;
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment2().countableStatement()) {
				for(AbstractCall invocation : mapping.getFragment2().getMethodInvocations()) {
					for(VariableDeclarationContainer operation : addedOperations) {
						if(invocation.matchesOperation(operation, container2, classDiff, modelDiff)) {
							mappedNodeCount++;
							break;
						}
					}
				}
			}
		}
		return mappedNodeCount;
	}

	public List<VariableDeclarationContainer> addedOperationsCalledByMappedElementsT2(List<? extends VariableDeclarationContainer> addedOperations) {
		List<VariableDeclarationContainer> calledOperations = new ArrayList<>();
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment2().countableStatement()) {
				for(AbstractCall invocation : mapping.getFragment2().getMethodInvocations()) {
					for(VariableDeclarationContainer operation : addedOperations) {
						if(invocation.matchesOperation(operation, container2, classDiff, modelDiff)) {
							calledOperations.add(operation);
							break;
						}
					}
				}
			}
		}
		return calledOperations;
	}

	public int nonMappedElementsT1CallingRemovedOperation(List<? extends VariableDeclarationContainer> removedOperations) {
		int nonMappedInnerNodeCount = 0;
		for(CompositeStatementObject composite : getNonMappedInnerNodesT1()) {
			if(composite.countableStatement()) {
				for(AbstractCall invocation : composite.getMethodInvocations()) {
					for(VariableDeclarationContainer operation : removedOperations) {
						if(invocation.matchesOperation(operation, container1, classDiff, modelDiff)) {
							nonMappedInnerNodeCount++;
							break;
						}
					}
				}
			}
		}
		int nonMappedLeafCount = 0;
		for(AbstractCodeFragment statement : getNonMappedLeavesT1()) {
			if(statement.countableStatement()) {
				for(AbstractCall invocation : statement.getMethodInvocations()) {
					for(VariableDeclarationContainer operation : removedOperations) {
						if(invocation.matchesOperation(operation, container1, classDiff, modelDiff)) {
							nonMappedLeafCount++;
							break;
						}
					}
				}
			}
		}
		return nonMappedLeafCount + nonMappedInnerNodeCount;
	}

	public int exactMatchesWithoutLeafExpressions() {
		int count = 0;
		Set<LeafMapping> subExpressionMappings = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : getMappings()) {
			if(mapping.getFragment1() instanceof LeafExpression && mapping.getFragment2() instanceof LeafExpression)
				continue;
			subExpressionMappings.addAll(mapping.getSubExpressionMappings());
			if(mapping.isExact() && mapping.getFragment1().countableStatement() && mapping.getFragment2().countableStatement() &&
					!mapping.getFragment1().getString().equals(LANG1.TRY) && !subExpressionMappings.contains(mapping))
				count++;
		}
		return count;
	}

	public int exactMatches() {
		int count = 0;
		Set<LeafMapping> subExpressionMappings = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : getMappings()) {
			subExpressionMappings.addAll(mapping.getSubExpressionMappings());
			if(mapping.isExact() && mapping.getFragment1().countableStatement() && mapping.getFragment2().countableStatement() &&
					!mapping.getFragment1().getString().equals(LANG1.TRY) && !subExpressionMappings.contains(mapping))
				count++;
		}
		return count;
	}

	public List<AbstractCodeMapping> getExactMatches() {
		List<AbstractCodeMapping> exactMatches = new ArrayList<AbstractCodeMapping>();
		Set<LeafMapping> subExpressionMappings = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : getMappings()) {
			subExpressionMappings.addAll(mapping.getSubExpressionMappings());
			if(mapping.isExact() && mapping.getFragment1().countableStatement() && mapping.getFragment2().countableStatement() &&
					!mapping.getFragment1().getString().equals(LANG1.TRY) && !subExpressionMappings.contains(mapping))
				exactMatches.add(mapping);
		}
		return exactMatches;
	}

	public List<AbstractCodeMapping> getExactMatchesIncludingVariableRenames() {
		List<AbstractCodeMapping> exactMatches = new ArrayList<AbstractCodeMapping>();
		Set<LeafMapping> subExpressionMappings = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : getMappings()) {
			subExpressionMappings.addAll(mapping.getSubExpressionMappings());
			if((mapping.isExact() || mapping.containsOnlyReplacement(ReplacementType.VARIABLE_NAME)) && mapping.getFragment1().countableStatement() && mapping.getFragment2().countableStatement() &&
					!mapping.getFragment1().getString().equals(LANG1.TRY) && !subExpressionMappings.contains(mapping))
				exactMatches.add(mapping);
		}
		return exactMatches;
	}

	public List<AbstractCodeMapping> getExactMatchesWithoutLoggingStatements() {
		List<AbstractCodeMapping> exactMatches = new ArrayList<AbstractCodeMapping>();
		Set<LeafMapping> subExpressionMappings = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : getMappings()) {
			subExpressionMappings.addAll(mapping.getSubExpressionMappings());
			if(mapping.isExact() && mapping.getFragment1().countableStatement() && mapping.getFragment2().countableStatement() &&
					!mapping.getFragment1().getString().equals(LANG1.TRY) && !subExpressionMappings.contains(mapping)) {
				boolean logCallFound = false;
				for(AbstractCall call : mapping.getFragment1().getMethodInvocations()) {
					if(call.isLog() || call.isLogGuard()) {
						logCallFound = true;
					}
				}
				if(!logCallFound) {
					exactMatches.add(mapping);
				}
			}
		}
		return exactMatches;
	}

	public List<AbstractCodeMapping> getExactMatchesWithoutMatchesInNestedContainers() {
		List<AbstractCodeMapping> exactMatches = new ArrayList<AbstractCodeMapping>();
		Set<LeafMapping> subExpressionMappings = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : getMappings()) {
			subExpressionMappings.addAll(mapping.getSubExpressionMappings());
			if(mapping.isExact() && mapping.getFragment1().countableStatement() && mapping.getFragment2().countableStatement() &&
					!mapping.getFragment1().getString().equals(LANG1.TRY) && !subExpressionMappings.contains(mapping) && mapping.getOperation1().equals(this.container1) && mapping.getOperation2().equals(this.container2))
				exactMatches.add(mapping);
		}
		return exactMatches;
	}

	public boolean allMappingsHaveSameDepthAndIndex() {
		if(this.nonMappedInnerNodesT1.isEmpty() && this.nonMappedInnerNodesT2.isEmpty() &&
				this.nonMappedLeavesT1.isEmpty() && this.nonMappedLeavesT2.isEmpty()) {
			int count = 0;
			int compositeCount = 0;
			int identicalCompositeCount = 0;
			int identicalLeafCount = 0;
			for(AbstractCodeMapping mapping : mappings) {
				AbstractCodeFragment f1 = mapping.getFragment1();
				AbstractCodeFragment f2 = mapping.getFragment2();
				if(f1.getDepth() == f2.getDepth() && f1.getIndex() == f2.getIndex()) {
					count++;
					if(mapping instanceof CompositeStatementObjectMapping) {
						compositeCount++;
						if(f1.getString().equals(f2.getString())) {
							identicalCompositeCount++;
						}
					}
					else if(f1 instanceof StatementObject && f2 instanceof StatementObject) {
						if(f1.getString().equals(f2.getString())) {
							identicalLeafCount++;
						}
					}
				}
			}
			if(count == mappings.size() && compositeCount == identicalCompositeCount && compositeCount > 0 && identicalLeafCount > 0) {
				return true;
			}
		}
		return false;
	}

	public boolean allMappingsAreIdentical() {
		int identical = 0;
		for(AbstractCodeMapping mapping : this.getMappings()) {
			if(mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
				identical++;
			}
			else {
				break;
			}
		}
		return identical == this.getMappings().size() && identical > 0;
	}

	public boolean allMappingsAreExactMatches() {
		int mappings = this.mappingsWithoutBlocks();
		int tryMappings = 0;
		int mappingsWithTypeReplacement = 0;
		int mappingsWithVariableReplacement = 0;
		int mappingsWithMethodInvocationRename = 0;
		for(AbstractCodeMapping mapping : this.getMappings()) {
			if(mapping.getFragment1().getString().equals(LANG1.TRY) && mapping.getFragment2().getString().equals(LANG2.TRY)) {
				tryMappings++;
			}
			if(mapping.containsOnlyReplacement(ReplacementType.TYPE)) {
				mappingsWithTypeReplacement++;
			}
			if(mapping.containsOnlyReplacement(ReplacementType.VARIABLE_NAME)) {
				mappingsWithVariableReplacement++;
			}
			if(mapping.containsOnlyReplacement(ReplacementType.METHOD_INVOCATION_NAME)) {
				mappingsWithMethodInvocationRename++;
			}
			if(mapping.getReplacements().size() == 2 && mapping.containsReplacement(ReplacementType.METHOD_INVOCATION_NAME_AND_ARGUMENT) &&
					mapping.containsReplacement(ReplacementType.VARIABLE_NAME)) {
				AbstractCall call1 = mapping.getFragment1().invocationCoveringEntireFragment();
				AbstractCall call2 = mapping.getFragment2().invocationCoveringEntireFragment();
				if(call1 != null && call2 != null) {
					for(Replacement r : mapping.getReplacements()) {
						if(r.getType().equals(ReplacementType.VARIABLE_NAME) && call1.arguments().contains(r.getBefore()) && call2.arguments().contains(r.getAfter())) {
							mappingsWithMethodInvocationRename++;
							break;
						}
					}
				}
			}
		}
		int exactMatches = this.exactMatches();
		if(mappings == exactMatches + tryMappings) {
			return true;
		}
		if(mappings == exactMatches + tryMappings + mappingsWithTypeReplacement && mappings > mappingsWithTypeReplacement) {
			return true;
		}
		if(mappings == exactMatches + tryMappings + mappingsWithVariableReplacement && mappings > mappingsWithVariableReplacement) {
			return true;
		}
		if(mappings == exactMatches + tryMappings + mappingsWithMethodInvocationRename && mappings > mappingsWithMethodInvocationRename) {
			return true;
		}
		return false;
	}

	private int editDistance() {
		int count = 0;
		for(AbstractCodeMapping mapping : getMappings()) {
			if(mapping.isIdenticalWithExtractedVariable() || mapping.isIdenticalWithInlinedVariable()) {
				continue;
			}
			String s1 = preprocessInput1(mapping.getFragment1(), mapping.getFragment2());
			String s2 = preprocessInput2(mapping.getFragment1(), mapping.getFragment2());
			if(!s1.equals(s2)) {
				count += StringDistance.editDistance(s1, s2);
			}
		}
		return count;
	}

	public double normalizedEditDistance() {
		double editDistance = 0;
		double maxLength = 0;
		for(AbstractCodeMapping mapping : getMappings()) {
			if(mapping.isIdenticalWithExtractedVariable() || mapping.isIdenticalWithInlinedVariable() ||
					mapping.containsReplacement(ReplacementType.METHOD_INVOCATION_EXPRESSION_ARGUMENT_SWAPPED)) {
				continue;
			}
			String s1 = preprocessInput1(mapping.getFragment1(), mapping.getFragment2());
			String s2 = preprocessInput2(mapping.getFragment1(), mapping.getFragment2());
			if(!s1.equals(s2)) {
				editDistance += StringDistance.editDistance(s1, s2);
				maxLength += Math.max(s1.length(), s2.length());
			}
		}
		if(maxLength == 0)
			return 0;
		return editDistance/maxLength;
	}

	public int operationNameEditDistance() {
		return StringDistance.editDistance(this.container1.getName(), this.container2.getName());
	}

	public int packageNameEditDistance() {
		String className1 = this.container1.getClassName();
		String className2 = this.container2.getClassName();
		if(className1 != null && className2 != null) {
			if(className1.contains(".") && className2.contains(".")) {
				String packageName1 = className1.substring(0, className1.lastIndexOf("."));
				String packageName2 = className2.substring(0, className2.lastIndexOf("."));
				return StringDistance.editDistance(packageName1, packageName2);
			}
			return StringDistance.editDistance(className1, className2);
		}
		return Integer.MAX_VALUE;
	}

	public Set<Replacement> getReplacements() {
		Set<Replacement> replacements = new LinkedHashSet<Replacement>();
		for(AbstractCodeMapping mapping : getMappings()) {
			replacements.addAll(mapping.getReplacements());
		}
		return replacements;
	}

	public Set<String> getRightSideReplacements() {
		Set<String> replacements = new LinkedHashSet<String>();
		for(AbstractCodeMapping mapping : getMappings()) {
			for(Replacement r : mapping.getReplacements()) {
				replacements.add(r.getAfter());
			}
		}
		return replacements;
	}

	public List<Set<AbstractCodeMapping>> getInternalParameterizeTestMultiMappings() {
		return internalParameterizeTestMultiMappings;
	}

	public int countMappingsForInternalParameterizedTest() {
		if(this.internalParameterizeTestMultiMappings.size() > 0) {
			int count = 0;
			Set<AbstractCodeMapping> processedMappings = new LinkedHashSet<AbstractCodeMapping>();
			for(Set<AbstractCodeMapping> set : internalParameterizeTestMultiMappings) {
				count++;
				processedMappings.addAll(set);
			}
			for(AbstractCodeMapping mapping : getMappings()) {
				if(!processedMappings.contains(mapping) && !(mapping.getFragment1() instanceof LeafExpression && mapping.getFragment2() instanceof LeafExpression)) {
					count++;
				}
			}
			return count;
		}
		int count = 0;
		for(AbstractCodeMapping mapping : getMappings()) {
			if(!(mapping.getFragment1() instanceof LeafExpression && mapping.getFragment2() instanceof LeafExpression)) {
				count++;
			}
		}
		return count;
	}

	public int countReplacementsForInternalParameterizedTest() {
		if(this.internalParameterizeTestMultiMappings.size() > 0) {
			int count = 0;
			Set<AbstractCodeMapping> processedMappings = new LinkedHashSet<AbstractCodeMapping>();
			for(Set<AbstractCodeMapping> set : internalParameterizeTestMultiMappings) {
				int localCount = 0;
				for(AbstractCodeMapping mapping : set) {
					localCount += mapping.getReplacements().size();
				}
				count += localCount/set.size();
				processedMappings.addAll(set);
			}
			for(AbstractCodeMapping mapping : getMappings()) {
				if(!processedMappings.contains(mapping)) {
					count += mapping.getReplacements().size();
				}
			}
			return count;
		}
		return getReplacements().size();
	}

	public Set<Replacement> getReplacementsOfType(ReplacementType type) {
		Set<Replacement> replacements = new LinkedHashSet<Replacement>();
		for(AbstractCodeMapping mapping : getMappings()) {
			for(Replacement r : mapping.getReplacements()) {
				if(r.getType().equals(type)) {
					replacements.add(r);
				}
			}
		}
		return replacements;
	}

	public boolean containsLambdaMapper() {
		for(AbstractCodeMapping mapping : getMappings()) {
			if(mapping.getLambdaMappers().size() > 0 && !mapping.getFragment1().getString().equals(mapping.getFragment2().getString()))
				return true;
		}
		return false;
	}

	public boolean containsCompositeMappingWithoutReplacements() {
		for(AbstractCodeMapping mapping : getMappings()) {
			if(mapping instanceof CompositeStatementObjectMapping && !equalFragments(mapping) && mapping.getReplacements().isEmpty()) {
				return true;
			}
		}
		return false;
	}

	public Set<Replacement> getReplacementsInvolvingMethodInvocationForInline() {
		Set<Replacement> replacements = new LinkedHashSet<Replacement>();
		for(AbstractCodeMapping mapping : getMappings()) {
			Set<Replacement> replacementsInvolvingMethodInvocation = mapping.getReplacementsInvolvingMethodInvocation();
			for(Replacement r : replacementsInvolvingMethodInvocation) {
				if(r instanceof MethodInvocationReplacement) {
					AbstractCall before = ((MethodInvocationReplacement)r).getInvokedOperationBefore();
					AbstractCall after = ((MethodInvocationReplacement)r).getInvokedOperationAfter();
					if(!before.identicalName(after)) {
						replacements.add(r);
					}
					else if(before.arguments().size() != after.arguments().size()) {
						replacements.add(r);
					}
				}
				else {
					replacements.add(r);
				}
			}
			if(replacementsInvolvingMethodInvocation.isEmpty() && !mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
				AbstractCall invocationCoveringEntireFragment1 = mapping.getFragment1().invocationCoveringEntireFragment();
				AbstractCall invocationCoveringEntireFragment2 = mapping.getFragment2().invocationCoveringEntireFragment();
				if(invocationCoveringEntireFragment1 != null && invocationCoveringEntireFragment2 != null) {
					String expression1 = invocationCoveringEntireFragment1.getExpression();
					String expression2 = invocationCoveringEntireFragment2.getExpression();
					if(expression1 != null && expression2 != null) {
						for(Replacement r : mapping.getReplacements()) {
							if(r.getBefore().equals(expression1) && r.getAfter().equals(expression2)) {
								if(Character.isUpperCase(expression1.charAt(0)) && Character.isUpperCase(expression2.charAt(0))) {
									replacements.add(r);
								}
							}
						}
					}
				}
				List<AbstractCall> methodInvocations1 = mapping.getFragment1().getMethodInvocations();
				List<AbstractCall> methodInvocations2 = mapping.getFragment2().getMethodInvocations();
				if(methodInvocations1.size() == methodInvocations2.size()) {
					for(int i=0; i<methodInvocations1.size(); i++) {
						AbstractCall call1 = methodInvocations1.get(i);
						AbstractCall call2 = methodInvocations2.get(i);
						if(!call1.equals(call2)) {
							MethodInvocationReplacement r = new MethodInvocationReplacement(call1.actualString(), call2.actualString(), call1, call2, ReplacementType.METHOD_INVOCATION);
							replacements.add(r);
						}
					}
				}
				List<LambdaExpressionObject> lambdas1 = mapping.getFragment1().getLambdas();
				List<LambdaExpressionObject> lambdas2 = mapping.getFragment2().getLambdas();
				if(lambdas1.size() == lambdas2.size()) {
					for(int j=0; j<lambdas1.size(); j++) {
						LambdaExpressionObject lambda1 = lambdas1.get(j);
						LambdaExpressionObject lambda2 = lambdas2.get(j);
						methodInvocations1 = lambda1.getAllOperationInvocations();
						methodInvocations2 = lambda2.getAllOperationInvocations();
						if(methodInvocations1.size() == methodInvocations2.size()) {
							for(int i=0; i<methodInvocations1.size(); i++) {
								AbstractCall call1 = methodInvocations1.get(i);
								AbstractCall call2 = methodInvocations2.get(i);
								if(!call1.equals(call2)) {
									MethodInvocationReplacement r = new MethodInvocationReplacement(call1.actualString(), call2.actualString(), call1, call2, ReplacementType.METHOD_INVOCATION);
									replacements.add(r);
								}
							}
						}
					}
				}
			}
		}
		return replacements;
	}

	public Set<Replacement> getReplacementsInvolvingMethodInvocation() {
		Set<Replacement> replacements = new LinkedHashSet<Replacement>();
		for(AbstractCodeMapping mapping : getMappings()) {
			Set<Replacement> replacementsInvolvingMethodInvocation = mapping.getReplacementsInvolvingMethodInvocation();
			replacements.addAll(replacementsInvolvingMethodInvocation);
			if(replacementsInvolvingMethodInvocation.isEmpty() && !mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
				AbstractCall invocationCoveringEntireFragment1 = mapping.getFragment1().invocationCoveringEntireFragment();
				AbstractCall invocationCoveringEntireFragment2 = mapping.getFragment2().invocationCoveringEntireFragment();
				if(invocationCoveringEntireFragment1 != null && invocationCoveringEntireFragment2 != null) {
					String expression1 = invocationCoveringEntireFragment1.getExpression();
					String expression2 = invocationCoveringEntireFragment2.getExpression();
					if(expression1 != null && expression2 != null) {
						for(Replacement r : mapping.getReplacements()) {
							if(r.getBefore().equals(expression1) && r.getAfter().equals(expression2)) {
								if(Character.isUpperCase(expression1.charAt(0)) && Character.isUpperCase(expression2.charAt(0))) {
									replacements.add(r);
								}
							}
						}
					}
				}
				List<AbstractCall> methodInvocations1 = mapping.getFragment1().getMethodInvocations();
				List<AbstractCall> methodInvocations2 = mapping.getFragment2().getMethodInvocations();
				if(methodInvocations1.size() == methodInvocations2.size()) {
					for(int i=0; i<methodInvocations1.size(); i++) {
						AbstractCall call1 = methodInvocations1.get(i);
						AbstractCall call2 = methodInvocations2.get(i);
						boolean unequalExpression = !call1.identicalExpression(call2) && call1.getExpression() != null && !call1.getExpression().equals(LANG1.THIS);
						boolean variableRenamed = false;
						if(unequalExpression) {
							for(Refactoring r : refactorings) {
								if(r instanceof ChangeVariableTypeRefactoring) {
									ChangeVariableTypeRefactoring change = (ChangeVariableTypeRefactoring)r;
									if(change.getOriginalVariable().getVariableName().equals(call1.getExpression()) && change.getChangedTypeVariable().getVariableName().equals(call2.getExpression())) {
										variableRenamed = true;
									}
								}
								else if(r instanceof RenameVariableRefactoring) {
									RenameVariableRefactoring change = (RenameVariableRefactoring)r;
									if(change.getOriginalVariable().getVariableName().equals(call1.getExpression()) && change.getRenamedVariable().getVariableName().equals(call2.getExpression())) {
										variableRenamed = true;
									}
								}
							}
						}
						if(!call1.equals(call2) || (unequalExpression && !variableRenamed)) {
							MethodInvocationReplacement r = new MethodInvocationReplacement(call1.actualString(), call2.actualString(), call1, call2, ReplacementType.METHOD_INVOCATION);
							replacements.add(r);
						}
					}
				}
				List<LambdaExpressionObject> lambdas1 = mapping.getFragment1().getLambdas();
				List<LambdaExpressionObject> lambdas2 = mapping.getFragment2().getLambdas();
				if(lambdas1.size() == lambdas2.size()) {
					for(int j=0; j<lambdas1.size(); j++) {
						LambdaExpressionObject lambda1 = lambdas1.get(j);
						LambdaExpressionObject lambda2 = lambdas2.get(j);
						methodInvocations1 = lambda1.getAllOperationInvocations();
						methodInvocations2 = lambda2.getAllOperationInvocations();
						if(methodInvocations1.size() == methodInvocations2.size()) {
							for(int i=0; i<methodInvocations1.size(); i++) {
								AbstractCall call1 = methodInvocations1.get(i);
								AbstractCall call2 = methodInvocations2.get(i);
								if(!call1.equals(call2)) {
									MethodInvocationReplacement r = new MethodInvocationReplacement(call1.actualString(), call2.actualString(), call1, call2, ReplacementType.METHOD_INVOCATION);
									replacements.add(r);
								}
							}
						}
						else if(methodInvocations2.size() > methodInvocations1.size()) {
							List<AbstractCall> creations1 = lambda1.getAllCreations();
							List<AbstractCall> creations2 = lambda2.getAllCreations();
							if(creations2.isEmpty() && creations1.size() == 1) {
								for(int i=0; i<methodInvocations2.size(); i++) {
									AbstractCall call2 = methodInvocations2.get(i);
									if(!methodInvocations1.contains(call2)) {
										ClassInstanceCreationWithMethodInvocationReplacement r = new ClassInstanceCreationWithMethodInvocationReplacement(
												creations1.get(0).actualString(), call2.actualString(), creations1.get(0), call2, ReplacementType.CLASS_INSTANCE_CREATION_REPLACED_WITH_METHOD_INVOCATION);
										replacements.add(r);
									}
								}
							}
						}
					}
				}
			}
		}
		if(replacements.isEmpty()) {
			for(UMLOperationBodyMapper childMapper : childMappers) {
				for(AbstractCodeMapping mapping : childMapper.getMappings()) {
					replacements.addAll(mapping.getReplacementsInvolvingMethodInvocation());
				}
			}
		}
		return replacements;
	}

	public Set<MethodInvocationReplacement> getMethodInvocationRenameReplacements() {
		Set<MethodInvocationReplacement> replacements = new LinkedHashSet<MethodInvocationReplacement>();
		for(AbstractCodeMapping mapping : getMappings()) {
			for(Replacement replacement : mapping.getReplacements()) {
				if(replacement.getType().equals(ReplacementType.METHOD_INVOCATION_NAME) ||
						replacement.getType().equals(ReplacementType.METHOD_INVOCATION_NAME_AND_ARGUMENT) ||
						replacement.getType().equals(ReplacementType.METHOD_INVOCATION_ARGUMENT)) {
					replacements.add((MethodInvocationReplacement) replacement);
				}
				if(replacement.getType().equals(ReplacementType.METHOD_INVOCATION)) {
					MethodInvocationReplacement invocationReplacement = (MethodInvocationReplacement) replacement;
					AbstractCall callBefore = invocationReplacement.getInvokedOperationBefore();
					AbstractCall callAfter = invocationReplacement.getInvokedOperationAfter();
					if(callBefore.getExpression() != null && callAfter.getExpression() != null &&
							Character.isUpperCase(callBefore.getExpression().charAt(0)) &&
							Character.isUpperCase(callAfter.getExpression().charAt(0))) {
						replacements.add(invocationReplacement);
					}
				}
			}
		}
		return replacements;
	}

	public boolean involvesConstructors() {
		return container1.isConstructor() && container2.isConstructor();
	}

	public boolean involvesTestMethods() {
		return container1.hasTestAnnotation() && container2.hasTestAnnotation();
	}

	//a pairing of code moved into or out of a test fixture is evidence of a move when one of its statement mappings is exact,
	//or differs only by replacements the move itself explains, unlike assertEquals(0, var) -> assertEquals(expected, actual) (jacoco 783aa63e)
	public boolean containsMovedCode() {
		for(AbstractCodeMapping mapping : mappings) {
			if(!(mapping instanceof LeafMapping) || mapping.getFragment1() instanceof AbstractExpression || mapping.getFragment2() instanceof AbstractExpression) {
				continue;
			}
			if(mapping.isExact()) {
				return true;
			}
			boolean explained = true;
			for(Replacement replacement : mapping.getReplacements()) {
				if(!replacementExplainedByMove(replacement, mapping)) {
					explained = false;
					break;
				}
			}
			//no replacement: an identical statement, or a local variable declaration that became the assignment of a field,
			//i.e., ZkServer zkServer = TestUtil.startZkServer(...); -> _zkServer = TestUtil.startZkServer(...); (zkclient ece5ae61)
			if(explained) {
				return true;
			}
		}
		return false;
	}

	private boolean replacementExplainedByMove(Replacement replacement, AbstractCodeMapping mapping) {
		String before = replacement.getBefore();
		String after = replacement.getAfter();
		//the same field, qualified or not, i.e., mockBackEnd.start(); -> this.mockBackEnd.start(); (spring-boot b4208edd)
		if(after.equals(LANG2.THIS_DOT + before) || before.equals(LANG1.THIS_DOT + after)) {
			return true;
		}
		//a local variable of the source that became a field of the target, i.e., zkServer.shutdown(); -> _zkServer.shutdown(); (zkclient ece5ae61),
		//or rtx.close(); -> holder.rtx.close(); (treetank 1f849b42)
		if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) && container1.getVariableDeclaration(before) != null) {
			String field = after.startsWith(LANG2.THIS_DOT) ? after.substring(LANG2.THIS_DOT.length()) : after;
			if(field.contains(".")) {
				field = field.substring(0, field.indexOf("."));
			}
			if(container2.getVariableDeclaration(field) == null && nextClassDeclaresAttribute(field)) {
				return true;
			}
		}
		//a field of the source that became a local variable of the target, as when a fixture is inlined into a test,
		//i.e., hTable.close(); in tearDown() -> table.close(); in testMajorCompactionFromAdmin() (hbase 587f5bc1)
		if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) && container1.getVariableDeclaration(before) == null &&
				originalClassDeclaresAttribute(before) && container2.getVariableDeclaration(after) != null) {
			return true;
		}
		//the class of a static call, i.e., UserTest.getTestUsers(...) -> RegisterServiceTest.getTestUsers(...) (alovoa 9c017939)
		if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) && modelDiff != null &&
				modelDiff.getParentModel().getClassList().stream().anyMatch(c -> c.getNonQualifiedName().equals(before)) &&
				modelDiff.getChildModel().getClassList().stream().anyMatch(c -> c.getNonQualifiedName().equals(after))) {
			return true;
		}
		//the same receiver calling another method, in statements that are only the call, i.e., Graphviz.useEngine(null); -> Graphviz.releaseEngine(); (graphviz-java afcc3e45)
		if(replacement instanceof MethodInvocationReplacement invocationReplacement) {
			AbstractCall call1 = invocationReplacement.getInvokedOperationBefore();
			AbstractCall call2 = invocationReplacement.getInvokedOperationAfter();
			if(call1.getExpression() != null && call1.getExpression().equals(call2.getExpression()) &&
					mapping.getFragment1().getString().equals(call1.getString() + LANG1.STATEMENT_TERMINATION) &&
					mapping.getFragment2().getString().equals(call2.getString() + LANG2.STATEMENT_TERMINATION)) {
				return true;
			}
		}
		//an expression wrapped in a call, i.e., toMap(x -> x, ...) -> toMap(x -> DrillNode.create(x), ...) (drill 2800c579)
		List<AbstractCall> calls2 = new ArrayList<>(mapping.getFragment2().getMethodInvocations());
		for(LambdaExpressionObject lambda : mapping.getFragment2().getLambdas()) {
			calls2.addAll(lambda.getAllOperationInvocations());
		}
		for(AbstractCall call : calls2) {
			String callString = call.getString();
			int index = after.indexOf(callString);
			if(index != -1) {
				for(String argument : call.arguments()) {
					if(before.equals(after.substring(0, index) + argument + after.substring(index + callString.length()))) {
						return true;
					}
				}
			}
		}
		//the same call qualified by the class its method moved to, i.e., addToSysPath(...) -> MontySolrSetup.addToSysPath(...) (montysolr 39fec1a6)
		if(replacement instanceof MethodInvocationReplacement invocationReplacement) {
			AbstractCall call1 = invocationReplacement.getInvokedOperationBefore();
			AbstractCall call2 = invocationReplacement.getInvokedOperationAfter();
			if(call1.getName().equals(call2.getName()) && call1.arguments().size() == call2.arguments().size() && call2.getExpression() != null && modelDiff != null &&
					modelDiff.getChildModel().getClassList().stream().anyMatch(c -> c.getNonQualifiedName().equals(call2.getExpression()))) {
				return true;
			}
		}
		return false;
	}

	//a statement of the target identical to a statement of another set-up or tear-down method of its class before comes from that fixture, and is not an edited version
	//of a statement of the source, i.e., admin.deleteTable(tableName); of tearDown() is not admin.createTable(desc, getSplitKeys()); of testMajorCompactionFromAdmin(),
	//which setUp() had, while table.close(); of the same test is hTable.close(); of tearDown(), although another test already had table.close(); (hbase 587f5bc1)
	public void removeMappingsToPreexistingStatements() {
		Set<String> statementsBefore = null;
		for(AbstractCodeMapping mapping : new ArrayList<>(mappings)) {
			if(mapping instanceof LeafMapping && !mapping.isExact()) {
				if(statementsBefore == null) {
					statementsBefore = fixtureStatementsOfTargetClassBefore();
				}
				if(statementsBefore.contains(mapping.getFragment2().getString())) {
					removeLeafMapping(mapping);
				}
			}
		}
	}

	//the statements of the mapping become unmatched
	public void removeLeafMapping(AbstractCodeMapping mapping) {
		removeMapping(mapping);
		nonMappedLeavesT1.add(mapping.getFragment1());
		nonMappedLeavesT2.add(mapping.getFragment2());
		//the variables extracted or inlined in the removed mapping go with it, i.e., Extract Variable desc in admin.createTable(desc, getSplitKeys());
		for(Iterator<Refactoring> iterator = refactorings.iterator(); iterator.hasNext();) {
			Refactoring r = iterator.next();
			Set<AbstractCodeMapping> references = r instanceof ExtractVariableRefactoring extract ? extract.getReferences() :
				r instanceof InlineVariableRefactoring inline ? inline.getReferences() : null;
			if(references != null && references.remove(mapping) && references.isEmpty()) {
				iterator.remove();
			}
		}
	}

	private Set<String> fixtureStatementsOfTargetClassBefore() {
		UMLAbstractClass classBefore = null;
		if(classDiff != null && container2.getClassName().equals(classDiff.getNextClass().getName())) {
			classBefore = classDiff.getOriginalClass();
		}
		else if(modelDiff != null) {
			for(UMLClass umlClass : modelDiff.getParentModel().getClassList()) {
				if(umlClass.getName().equals(container2.getClassName())) {
					classBefore = umlClass;
					break;
				}
			}
		}
		Set<String> statements = new HashSet<>();
		if(classBefore != null) {
			for(UMLOperation operation : classBefore.getOperations()) {
				if(operation.getBody() != null && (operation.isSetUpMethod() || operation.isTearDownMethod()) && !operation.equals(container1)) {
					for(AbstractCodeFragment leaf : operation.getBody().getCompositeStatement().getLeaves()) {
						statements.add(leaf.getString());
					}
				}
			}
		}
		return statements;
	}

	private boolean originalClassDeclaresAttribute(String name) {
		if(classDiff != null && container1.getClassName().equals(classDiff.getOriginalClass().getName())) {
			return classDiff.getOriginalClass().getAttributes().stream().anyMatch(a -> a.getName().equals(name));
		}
		if(modelDiff != null) {
			for(UMLClass umlClass : modelDiff.getParentModel().getClassList()) {
				if(umlClass.getName().equals(container1.getClassName())) {
					return umlClass.getAttributes().stream().anyMatch(a -> a.getName().equals(name));
				}
			}
		}
		return false;
	}

	private boolean nextClassDeclaresAttribute(String name) {
		if(classDiff != null && container2.getClassName().equals(classDiff.getNextClass().getName())) {
			return classDiff.getNextClass().getAttributes().stream().anyMatch(a -> a.getName().equals(name));
		}
		if(modelDiff != null) {
			for(UMLClass umlClass : modelDiff.getChildModel().getClassList()) {
				if(umlClass.getName().equals(container2.getClassName())) {
					return umlClass.getAttributes().stream().anyMatch(a -> a.getName().equals(name));
				}
			}
		}
		return false;
	}

	public boolean involvesSetUpMethods() {
		return container1.isSetUpMethod() && container2.isSetUpMethod();
	}

	public boolean involvesTearDownMethods() {
		return container1.isTearDownMethod() && container2.isTearDownMethod();
	}

	private void processInnerNodes(List<CompositeStatementObject> innerNodes1, List<CompositeStatementObject> innerNodes2,
			List<AbstractCodeFragment> leaves1, List<AbstractCodeFragment> leaves2,
			Map<String, String> parameterToArgumentMap, boolean containsCallToExtractedMethod, boolean isomorphic) throws RefactoringMinerTimedOutException {
		List<CompositeStatementObject> blocks1 = new ArrayList<>();
		List<CompositeStatementObject> nonBlocks1 = new ArrayList<>();
		Map<String, List<CompositeStatementObject>> map1 = new LinkedHashMap<>();
		for(CompositeStatementObject innerNode : innerNodes1) {
			if(innerNode.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				blocks1.add(innerNode);
			}
			else {
				nonBlocks1.add(innerNode);
				String key = innerNode.getString();
				if(map1.containsKey(key)) {
					map1.get(key).add(innerNode);
				}
				else {
					List<CompositeStatementObject> list = new ArrayList<>();
					list.add(innerNode);
					map1.put(key, list);
				}
			}
		}
		List<CompositeStatementObject> blocks2 = new ArrayList<>();
		List<CompositeStatementObject> nonBlocks2 = new ArrayList<>();
		Map<String, List<CompositeStatementObject>> map2 = new LinkedHashMap<>();
		for(CompositeStatementObject innerNode : innerNodes2) {
			if(innerNode.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				blocks2.add(innerNode);
			}
			else {
				nonBlocks2.add(innerNode);
				String key = innerNode.getString();
				if(map2.containsKey(key)) {
					map2.get(key).add(innerNode);
				}
				else {
					List<CompositeStatementObject> list = new ArrayList<>();
					list.add(innerNode);
					map2.put(key, list);
				}
			}
		}
		List<UMLOperation> removedOperations = classDiff != null ? classDiff.getRemovedOperations() : new ArrayList<UMLOperation>();
		List<UMLOperation> addedOperations = classDiff != null ? classDiff.getAddedOperations() : new ArrayList<UMLOperation>();
		int tryWithResources1 = tryWithResourcesCount(innerNodes1);
		int tryWithResources2 = tryWithResourcesCount(innerNodes2);
		boolean tryWithResourceMigration = (tryWithResources1 == 0 && tryWithResources2 > 0) || (tryWithResources1 > 0 && tryWithResources2 == 0);
		processInnerNodes(nonBlocks1, nonBlocks2, leaves1, leaves2, parameterToArgumentMap, removedOperations, addedOperations, tryWithResourceMigration, containsCallToExtractedMethod, isomorphic, map1, map2);
		for(AbstractCodeMapping mapping : new LinkedHashSet<>(mappings)) {
			if(mapping.getFragment1() instanceof CompositeStatementObject && mapping.getFragment2() instanceof CompositeStatementObject &&
					(innerNodes1.contains(mapping.getFragment1()) || duplicateMapping1(mapping)) && (innerNodes2.contains(mapping.getFragment2()) || duplicateMapping2(mapping))) {
				CompositeStatementObject comp1 = (CompositeStatementObject) mapping.getFragment1();
				CompositeStatementObject comp2 = (CompositeStatementObject) mapping.getFragment2();
				innerNodes1.remove(comp1);
				innerNodes2.remove(comp2);
				if(comp1.getStatements().size() == 1 && comp2.getStatements().size() == 1) {
					AbstractStatement block1 = comp1.getStatements().get(0);
					AbstractStatement block2 = comp2.getStatements().get(0);
					if(blocks1.contains(block1) && blocks2.contains(block2)) {
						double score = computeScore((CompositeStatementObject)block1, (CompositeStatementObject)block2, Optional.empty(), removedOperations, addedOperations, tryWithResourceMigration);
						CompositeStatementObjectMapping newMapping = createCompositeMapping((CompositeStatementObject)block1, (CompositeStatementObject)block2, parameterToArgumentMap, score);
						addMapping(newMapping);
						innerNodes1.remove(block1);
						innerNodes2.remove(block2);
					}
				}
				else if(comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
						comp2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
						comp1.getStatements().size() == 2 && comp2.getStatements().size() == 2) {
					for(int i=0; i<comp1.getStatements().size(); i++) {
						AbstractStatement block1 = comp1.getStatements().get(i);
						AbstractStatement block2 = comp2.getStatements().get(i);
						if(blocks1.contains(block1) && blocks2.contains(block2)) {
							double score = computeScore((CompositeStatementObject)block1, (CompositeStatementObject)block2, Optional.empty(), removedOperations, addedOperations, tryWithResourceMigration);
							CompositeStatementObjectMapping newMapping = createCompositeMapping((CompositeStatementObject)block1, (CompositeStatementObject)block2, parameterToArgumentMap, score);
							addMapping(newMapping);
							innerNodes1.remove(block1);
							innerNodes2.remove(block2);
						}
					}
				}
				else if(comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
						comp2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
						comp1.getStatements().size() == 2 && comp2.getStatements().size() == 1 &&
						comp1.getString().equals(comp2.getString())) {
					AbstractStatement block1 = comp1.getStatements().get(0);
					AbstractStatement block2 = comp2.getStatements().get(0);
					if(blocks1.contains(block1) && blocks2.contains(block2)) {
						double score = computeScore((CompositeStatementObject)block1, (CompositeStatementObject)block2, Optional.empty(), removedOperations, addedOperations, tryWithResourceMigration);
						CompositeStatementObjectMapping newMapping = createCompositeMapping((CompositeStatementObject)block1, (CompositeStatementObject)block2, parameterToArgumentMap, score);
						addMapping(newMapping);
						innerNodes1.remove(block1);
						innerNodes2.remove(block2);
					}
				}
				else if(comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
						comp2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
						comp1.getStatements().size() == 1 && comp2.getStatements().size() == 2 &&
						comp1.getString().equals(comp2.getString())) {
					AbstractStatement block1 = comp1.getStatements().get(0);
					AbstractStatement block2 = comp2.getStatements().get(0);
					if(blocks1.contains(block1) && blocks2.contains(block2)) {
						double score = computeScore((CompositeStatementObject)block1, (CompositeStatementObject)block2, Optional.empty(), removedOperations, addedOperations, tryWithResourceMigration);
						CompositeStatementObjectMapping newMapping = createCompositeMapping((CompositeStatementObject)block1, (CompositeStatementObject)block2, parameterToArgumentMap, score);
						addMapping(newMapping);
						innerNodes1.remove(block1);
						innerNodes2.remove(block2);
					}
				}
			}
			else if(mapping.getFragment1().getLambdas().size() > 0 && mapping.getFragment2().getLambdas().size() > 0) {
				LambdaExpressionObject lambda1 = mapping.getFragment1().getLambdas().get(0);
				LambdaExpressionObject lambda2 = mapping.getFragment2().getLambdas().get(0);
				if(lambda1.getBody() != null && blocks1.contains(lambda1.getBody().getCompositeStatement()) &&
						lambda2.getBody() != null && blocks2.contains(lambda2.getBody().getCompositeStatement())) {
					double score = computeScore(lambda1.getBody().getCompositeStatement(), lambda2.getBody().getCompositeStatement(), Optional.empty(), removedOperations, addedOperations, tryWithResourceMigration);
					CompositeStatementObjectMapping newMapping = createCompositeMapping(lambda1.getBody().getCompositeStatement(), lambda2.getBody().getCompositeStatement(), parameterToArgumentMap, score);
					addMapping(newMapping);
					innerNodes1.remove(lambda1.getBody().getCompositeStatement());
					innerNodes2.remove(lambda2.getBody().getCompositeStatement());
				}
			}
		}
		boolean forEach1 = false;
		for(AbstractCodeFragment leaf1 : leaves1) {
			for(AbstractCall call : leaf1.getMethodInvocations()) {
				if(isStreamOperation(call, StreamOperation.FOR_EACH)) {
					forEach1 = true;
					break;
				}
			}
		}
		boolean forEach2 = false;
		for(AbstractCodeFragment leaf2 : leaves2) {
			for(AbstractCall call : leaf2.getMethodInvocations()) {
				if(isStreamOperation(call, StreamOperation.FOR_EACH)) {
					forEach2 = true;
					break;
				}
			}
		}
		Set<CompositeStatementObject> blocksOfUnmatchedNonBlocks1 = new LinkedHashSet<>();
		for(CompositeStatementObject nonBlock1 : nonBlocks1) {
			//the merged conditional left unmapped keeps its block unmapped, although the block holds the conditional it is merged into,
			//i.e., the block of if(node.getNameDeclaration() != null && previousNameType == null) holding if(node.getNameDeclaration().getNode() instanceof TypeNode) L261 -> R296 (pmd 8cb053b7 ClassTypeResolver.java)
			boolean unmatchedMergedConditional = innerNodes1.contains(nonBlock1) && isInMergeConditionalRefactoring(nonBlock1);
			for(AbstractStatement statement : nonBlock1.getStatements()) {
				if(innerNodes1.contains(statement)) {
					CompositeStatementObject compStatement = (CompositeStatementObject) statement;
					if(unmatchedMergedConditional) {
						blocksOfUnmatchedNonBlocks1.add(compStatement);
						continue;
					}
					boolean skip = false;
					if(compStatement.getParent().isLoop() && forEach2) {
						skip = true;
					}
					if(compStatement.getChildren().isEmpty()) {
						skip = true;
					}
					if(!skip && parentMapper != null) {
						for(AbstractCodeMapping mapping : parentMapper.mappings) {
							if(mapping.isExact() && compStatement.getChildren().contains(mapping.getFragment1())) {
								skip = true;
								break;
							}
						}
					}
					if(!skip) {
						for(AbstractCodeMapping mapping : this.mappings) {
							if(compStatement.getChildren().contains(mapping.getFragment1())) {
								skip = true;
								break;
							}
						}
					}
					if(!skip) {
						blocksOfUnmatchedNonBlocks1.add(compStatement);
					}
				}
			}
		}
		Set<CompositeStatementObject> blocksOfUnmatchedNonBlocks2 = new LinkedHashSet<>();
		for(CompositeStatementObject nonBlock2 : nonBlocks2) {
			for(AbstractStatement statement : nonBlock2.getStatements()) {
				if(innerNodes2.contains(statement)) {
					CompositeStatementObject compStatement = (CompositeStatementObject) statement;
					boolean skip = false;
					if(compStatement.getParent().isLoop() && forEach1) {
						skip = true;
					}
					if(compStatement.getChildren().isEmpty()) {
						skip = true;
					}
					for(AbstractCodeFragment nestedStatement : compStatement.getChildren()) {
						AbstractCall call = nestedStatement.invocationCoveringEntireFragment();
						if(call == null) {
							call = nestedStatement.assignmentInvocationCoveringEntireStatement();
						}
						if(call != null && call.getName().equals("apply")) {
							skip = true;
							break;
						}
					}
					if(!skip && parentMapper != null) {
						for(AbstractCodeMapping mapping : parentMapper.mappings) {
							if(mapping.isExact() && compStatement.getChildren().contains(mapping.getFragment2())) {
								skip = true;
								break;
							}
						}
					}
					if(!skip) {
						for(AbstractCodeMapping mapping : this.mappings) {
							if(compStatement.getChildren().contains(mapping.getFragment2())) {
								skip = true;
								break;
							}
						}
					}
					if(!skip) {
						blocksOfUnmatchedNonBlocks2.add(compStatement);
					}
				}
			}
		}
		ArrayList<CompositeStatementObject> finalInnerNodes1 = new ArrayList<>(innerNodes1);
		finalInnerNodes1.removeAll(blocksOfUnmatchedNonBlocks1);
		ArrayList<CompositeStatementObject> finalInnerNodes2 = new ArrayList<>(innerNodes2);
		finalInnerNodes2.removeAll(blocksOfUnmatchedNonBlocks2);
		int numberOfMappings = mappings.size();
		processInnerNodes(finalInnerNodes1, finalInnerNodes2, leaves1, leaves2, parameterToArgumentMap, removedOperations, addedOperations, tryWithResourceMigration, containsCallToExtractedMethod, isomorphic, map1, map2);
		List<AbstractCodeMapping> mappings = new ArrayList<>(this.mappings);
		for(int i = numberOfMappings; i < mappings.size(); i++) {
			if(mappings.get(i).getFragment1() instanceof CompositeStatementObject comp1 && mappings.get(i).getFragment2() instanceof CompositeStatementObject comp2) {
				if(comp1.getStatements().size() > 0 && comp2.getStatements().size() > 0 && blocksOfUnmatchedNonBlocks1.containsAll(comp1.getStatements()) && blocksOfUnmatchedNonBlocks2.containsAll(comp2.getStatements())) {
					if(comp1.getStatements().size() == comp2.getStatements().size()) {
						for(int j=0; j< comp1.getStatements().size(); j++) {
							CompositeStatementObject block1 = (CompositeStatementObject) comp1.getStatements().get(j);
							CompositeStatementObject block2 = (CompositeStatementObject) comp2.getStatements().get(j);
							CompositeStatementObjectMapping newMapping = createCompositeMapping(block1, block2, parameterToArgumentMap, 1);
							addMapping(newMapping);
							innerNodes1.remove(block1);
							innerNodes2.remove(block2);
						}
					}
				}
			}
			innerNodes1.remove(mappings.get(i).getFragment1());
			innerNodes2.remove(mappings.get(i).getFragment2());
		}
		//in Kotlin, return when/if/try and val x = when/if/try are represented by the composite followed by a parent leaf containing the entire statement
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping instanceof CompositeStatementObjectMapping) {
				AbstractCodeFragment parentLeaf1 = parentLeaf((CompositeStatementObject)mapping.getFragment1());
				AbstractCodeFragment parentLeaf2 = parentLeaf((CompositeStatementObject)mapping.getFragment2());
				if(parentLeaf1 != null && parentLeaf2 != null && leaves1.contains(parentLeaf1) && leaves2.contains(parentLeaf2)) {
					addMapping(createLeafMapping(parentLeaf1, parentLeaf2, parameterToArgumentMap, false, isomorphic));
					leaves1.remove(parentLeaf1);
					leaves2.remove(parentLeaf2);
				}
			}
		}
	}

	//match the statements from T1 with the conditions of the unmatched if statements from T2,
	//i.e., out.insert(column, value); -> if let Some(previous) = out.insert(column.clone(), value) { … } (nushell 60c9ed74)
	private void processStatementsMovedToConditions(List<AbstractCodeFragment> leaves1, List<AbstractCodeFragment> leaves2, List<CompositeStatementObject> innerNodes2,
			Map<String, String> parameterToArgumentMap2) throws RefactoringMinerTimedOutException {
		List<AbstractExpression> conditions2 = new ArrayList<>();
		for(CompositeStatementObject composite : innerNodes2) {
			if(composite.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
				for(AbstractExpression expression : composite.getExpressions()) {
					argumentization.argumentize(expression, parameterToArgumentMap2);
					conditions2.add(expression);
				}
			}
		}
		List<AbstractCodeFragment> statements1 = new ArrayList<>();
		for(AbstractCodeFragment leaf : leaves1) {
			if(leaf.getLocationInfo().getCodeElementType().equals(CodeElementType.EXPRESSION_STATEMENT) && !isParentLeaf(leaf)) {
				statements1.add(leaf);
			}
		}
		//a statement matched only with the value of a variable is matched with the condition using the variable,
		//i.e., out.insert(col, val); -> let name = if ok { … } else { col }; if let Some(previous) = out.insert(name.clone(), val) { … }
		List<AbstractCodeMapping> valueMappings = new ArrayList<>();
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.EXPRESSION_STATEMENT) && mapping.getFragment2().isBlockTailExpression() &&
					valueOfVariableUsedInConditions(mapping.getFragment2(), leaves2, conditions2)) {
				valueMappings.add(mapping);
			}
		}
		for(AbstractCodeMapping mapping : valueMappings) {
			removeMapping(mapping);
			statements1.add(mapping.getFragment1());
		}
		conditions2.removeIf(condition -> statements1.stream().noneMatch(statement -> commonCall(statement, condition)));
		List<AbstractCodeFragment> unmatched1 = new ArrayList<>(statements1);
		int numberOfMappings = mappings.size();
		processLeaves(unmatched1, conditions2, new LinkedHashMap<String, String>(), false);
		leaves1.removeIf(leaf -> statements1.contains(leaf) && !unmatched1.contains(leaf));
		List<AbstractCodeMapping> newMappings = new ArrayList<>(mappings);
		for(int i = numberOfMappings; i < newMappings.size(); i++) {
			newMappings.get(i).temporaryVariableAssignment(refactorings, leaves2, parentMapper != null);
		}
		for(AbstractCodeMapping mapping : valueMappings) {
			if(unmatched1.contains(mapping.getFragment1())) {
				addMapping(mapping);
			}
		}
	}

	private static boolean commonCall(AbstractCodeFragment statement, AbstractCodeFragment condition) {
		for(AbstractCall call1 : statement.getMethodInvocations()) {
			for(AbstractCall call2 : condition.getMethodInvocations()) {
				if(call1.identicalName(call2)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean valueOfVariableUsedInConditions(AbstractCodeFragment value, List<AbstractCodeFragment> leaves, List<AbstractExpression> conditions) {
		for(AbstractCodeFragment leaf : leaves) {
			CompositeStatementObject composite = valueComposite(leaf);
			if(composite != null && composite.getBranchValues().contains(value)) {
				for(AbstractExpression condition : conditions) {
					for(LeafExpression variable : condition.getVariables()) {
						if(leaf.getVariableDeclaration(variable.getString()) != null) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	//the leaf containing the entire statement of the composite before it
	private static boolean isParentLeaf(AbstractCodeFragment leaf) {
		return valueComposite(leaf) != null;
	}

	//the composite, whose value is used by the leaf after it, i.e., the if of let x = if ok { a } else { b };
	protected static CompositeStatementObject valueComposite(AbstractCodeFragment leaf) {
		if(leaf.getParent() != null) {
			List<AbstractStatement> statements = leaf.getParent().getStatements();
			int index = statements.indexOf(leaf);
			if(index > 0 && statements.get(index-1) instanceof CompositeStatementObject composite && leaf.equals(parentLeaf(composite))) {
				return composite;
			}
		}
		return null;
	}

	private static AbstractCodeFragment parentLeaf(CompositeStatementObject composite) {
		if(composite.getParent() != null) {
			List<AbstractStatement> statements = composite.getParent().getStatements();
			int index = statements.indexOf(composite);
			if(index < statements.size()-1 && statements.get(index+1) instanceof StatementObject leaf && leaf.getLocationInfo().subsumes(composite.getLocationInfo())) {
				return leaf;
			}
		}
		return null;
	}

	//the merged conditional, whose sub-conditions are all identical sub-conditions of the conditional it is merged into,
	//i.e., if(node.getNameDeclaration() != null && previousNameType == null) merged with its nested if(node.getNameDeclaration().getNode() instanceof TypeNode) (pmd 8cb053b7 ClassTypeResolver.java)
	private boolean isInMergeConditionalRefactoring(CompositeStatementObject innerNode1) {
		if(innerNode1.getExpressions().isEmpty()) {
			return false;
		}
		AbstractExpression condition1 = innerNode1.getExpressions().get(0);
		Pattern splitConditionalPattern = LANG1.equals(Constants.PYTHON) ? SPLIT_CONDITIONAL_PATTERN_PYTHON : SPLIT_CONDITIONAL_PATTERN_JAVA;
		for(Refactoring r : refactorings) {
			if(r instanceof MergeConditionalRefactoring) {
				MergeConditionalRefactoring merge = (MergeConditionalRefactoring)r;
				if(merge.getMergedConditionals().contains(innerNode1)) {
					Set<String> identicalSubConditions1 = new HashSet<>();
					for(LeafMapping leafMapping : merge.getSubExpressionMappings()) {
						if(condition1.getLocationInfo().subsumes(leafMapping.getFragment1().getLocationInfo()) &&
								leafMapping.getFragment1().getString().equals(leafMapping.getFragment2().getString())) {
							identicalSubConditions1.add(leafMapping.getFragment1().getString());
						}
					}
					boolean allSubConditionsIdentical = true;
					for(String subCondition : splitConditionalPattern.split(condition1.getString())) {
						if(!identicalSubConditions1.contains(subCondition.trim())) {
							allSubConditionsIdentical = false;
							break;
						}
					}
					if(allSubConditionsIdentical) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean continueBecomesReturn(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		return firstStatementOfType(statement1, CodeElementType.CONTINUE_STATEMENT) && firstStatementOfType(statement2, CodeElementType.RETURN_STATEMENT);
	}

	//in an extracted method, a composite returns instead of leaving the extracted code or of doing what stayed in the caller,
	//i.e., if(len(comments) < 100) { break } -> if(len(comments) < _PAGE_SIZE) { return None },
	//or if(cond) { await mark_published(...); return True } -> if(cond) { return comment }, when the caller calls mark_published with the returned comment
	public boolean compositeMovedToExtractedMethod(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		return breakBecomesReturnInExtractedMethod(statement1, statement2) || bodyKeptInCaller(statement1, statement2);
	}

	private boolean extractedCompositeReturns(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		return parentMapper != null && operationInvocation != null && container1.equals(parentMapper.container1) &&
				!statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
				!statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
				firstStatementOfType(statement2, CodeElementType.RETURN_STATEMENT);
	}

	private boolean breakBecomesReturnInExtractedMethod(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		return extractedCompositeReturns(statement1, statement2) && firstStatementOfType(statement1, CodeElementType.BREAK_STATEMENT);
	}

	//the body stays in the caller, but not the composite itself, i.e., if(term == null) { ... } kept identical in the caller is copied, not moved
	private boolean bodyKeptInCaller(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		if(!extractedCompositeReturns(statement1, statement2) ||
				!(statement1.getString().equals(statement2.getString()) || getArgumentizedString(statement1).equals(getArgumentizedString(statement2))))
			return false;
		List<AbstractCodeFragment> leaves1 = statement1.getLeaves();
		if(leaves1.isEmpty())
			return false;
		for(AbstractCodeFragment leaf1 : leaves1) {
			if(!parentMapper.alreadyMatched1(leaf1))
				return false;
		}
		for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
			if(mapping.getFragment1().equals(statement1) && mapping.getFragment1().getString().equals(mapping.getFragment2().getString()))
				return false;
		}
		return true;
	}

	//the condition tests something else, when a replacement covers the entire condition, i.e., if(beeLine.isComment(sql)) -> if(tokens[0].equalsIgnoreCase("source")),
	//or replaces a variable, i.e., if(extra == null) -> if(cmd == null), but not if(len(comments) < 100) -> if(len(comments) < _PAGE_SIZE)
	private static boolean conditionReplaced(CompositeStatementObject statement1, CompositeStatementObject statement2, Set<Replacement> replacements) {
		Set<String> variables1 = new LinkedHashSet<String>();
		for(LeafExpression variable : statement1.getVariables()) {
			variables1.add(variable.getString());
		}
		for(Replacement replacement : replacements) {
			if(replacement.getBefore().equals(statement1.getString()) || replacement.getAfter().equals(statement2.getString()) || variables1.contains(replacement.getBefore()))
				return true;
			for(AbstractExpression expression1 : statement1.getExpressions()) {
				if(replacement.getBefore().equals(expression1.getString()))
					return true;
			}
			for(AbstractExpression expression2 : statement2.getExpressions()) {
				if(replacement.getAfter().equals(expression2.getString()))
					return true;
			}
		}
		return false;
	}

	private static boolean firstStatementOfType(CompositeStatementObject statement, CodeElementType type) {
		if(statement.getStatements().size() > 0) {
			AbstractStatement firstStatement = statement.getStatements().get(0);
			if(firstStatement.getLocationInfo().getCodeElementType().equals(type)) {
				return true;
			}
			else if(firstStatement.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				CompositeStatementObject comp = (CompositeStatementObject) firstStatement;
				return comp.getStatements().size() > 0 && comp.getStatements().get(0).getLocationInfo().getCodeElementType().equals(type);
			}
		}
		return false;
	}

	private void processInnerNodes(List<CompositeStatementObject> innerNodes1, List<CompositeStatementObject> innerNodes2, List<AbstractCodeFragment> leaves1, List<AbstractCodeFragment> leaves2,
			Map<String, String> parameterToArgumentMap, List<UMLOperation> removedOperations, List<UMLOperation> addedOperations, boolean tryWithResourceMigration, boolean containsCallToExtractedMethod, boolean isomorphic,
			Map<String, List<CompositeStatementObject>> map1, Map<String, List<CompositeStatementObject>> map2) throws RefactoringMinerTimedOutException {
		boolean sameNumberOfInnerNodesInMultiCalledExtractedMethod = innerNodes1.size() == innerNodes2.size() && multipleCallsToExtractedOrInlinedMethod();
		if(innerNodes1.size() <= innerNodes2.size() && !sameNumberOfInnerNodesInMultiCalledExtractedMethod) {
			//exact string matching - inner nodes - finds moves to another level
			Set<CompositeStatementObject> innerNodes1ToBeRemoved = new LinkedHashSet<>();
			for(ListIterator<CompositeStatementObject> innerNodeIterator1 = innerNodes1.listIterator(); innerNodeIterator1.hasNext();) {
				CompositeStatementObject statement1 = innerNodeIterator1.next();
				if(!alreadyMatched1(statement1)) {
					List<CompositeStatementObject> matchingInnerNodes1 = map1.get(statement1.getString());
					if(matchingInnerNodes1 == null) {
						matchingInnerNodes1 = Collections.emptyList();
					}
					List<CompositeStatementObject> matchingInnerNodes2 = map2.get(statement1.getString());
					if(matchingInnerNodes2 == null) {
						matchingInnerNodes2 = Collections.emptyList();
					}
					if(matchingInnerNodes1.size() > matchingInnerNodes2.size() && matchingInnerNodes2.size() > 0) {
						int numberOfMappings = mappings.size();
						processInnerNodes(matchingInnerNodes1, matchingInnerNodes2, leaves1, leaves2, parameterToArgumentMap, removedOperations, addedOperations, tryWithResourceMigration, containsCallToExtractedMethod, isomorphic, map1, map2);
						List<AbstractCodeMapping> mappings = new ArrayList<>(this.mappings);
						for(int i = numberOfMappings; i < mappings.size(); i++) {
							AbstractCodeMapping mapping = mappings.get(i);
							if(mapping instanceof CompositeStatementObjectMapping) {
								innerNodes2.remove(mapping.getFragment2());
								innerNodes1ToBeRemoved.add((CompositeStatementObject)mapping.getFragment1());
							}
						}
						continue;
					}
					TreeSet<CompositeStatementObjectMapping> mappingSet = new TreeSet<CompositeStatementObjectMapping>();
					for(ListIterator<CompositeStatementObject> innerNodeIterator2 = innerNodes2.listIterator(); innerNodeIterator2.hasNext();) {
						CompositeStatementObject statement2 = innerNodeIterator2.next();
						if(!alreadyMatched2(statement2)) {
							if(statement1.getString().equals(statement2.getString()) || getArgumentizedString(statement1).equals(getArgumentizedString(statement2)) || differOnlyInThis(statement1.getString(), statement2.getString(), LANG1, LANG2)) {
								ReplacementInfo replacementInfo = initializeReplacementInfo(statement1, statement2, matchingInnerNodes1, matchingInnerNodes2);
								double score = computeScore(statement1, statement2, Optional.of(replacementInfo), removedOperations, addedOperations, tryWithResourceMigration);
								if(score > 0 || statement1.getChildren().isEmpty() && statement2.getChildren().isEmpty()) {
									CompositeStatementObjectMapping mapping = createCompositeMapping(statement1, statement2, parameterToArgumentMap, score);
									mappingSet.add(mapping);
								}
								else if(score == 0 && (continueBecomesReturn(statement1, statement2) || compositeMovedToExtractedMethod(statement1, statement2))) {
									CompositeStatementObjectMapping mapping = createCompositeMapping(statement1, statement2, parameterToArgumentMap, score);
									mappingSet.add(mapping);
								}
							}
							else if(checkForAlternativeTryOrSynchronizedBlocks(statement1, statement2, tryWithResourceMigration)) {
								List<AbstractCodeFragment> allUnmatchedNodes1 = new ArrayList<>();
								allUnmatchedNodes1.addAll(innerNodes1);
								allUnmatchedNodes1.addAll(leaves1);
								List<AbstractCodeFragment> allUnmatchedNodes2 = new ArrayList<>();
								allUnmatchedNodes2.addAll(innerNodes2);
								allUnmatchedNodes2.addAll(leaves2);
								ReplacementInfo replacementInfo = initializeReplacementInfo(statement1, statement2, allUnmatchedNodes1, allUnmatchedNodes2);
								findReplacementsWithExactMatching(statement1, statement2, parameterToArgumentMap, replacementInfo, false, this, isomorphic);
								double score = computeScore(statement1, statement2, Optional.of(replacementInfo), removedOperations, addedOperations, tryWithResourceMigration);
								if(score > 0 || statement1.getChildren().isEmpty() && statement2.getChildren().isEmpty()) {
									CompositeStatementObjectMapping mapping = createCompositeMapping(statement1, statement2, parameterToArgumentMap, score);
									mappingSet.add(mapping);
								}
							}
						}
					}
					if(!mappingSet.isEmpty()) {
						Set<AbstractCodeMapping> movedInIfElseBranch = movedInIfElseIfBranch(mappingSet);
						if(movedInIfElseBranch.size() > 1 && multiMappingCondition(matchingInnerNodes1, matchingInnerNodes2)) {
							for(AbstractCodeMapping mapping : movedInIfElseBranch) {
								addMapping(mapping);
								innerNodes2.remove(mapping.getFragment2());
							}
							innerNodeIterator1.remove();
						}
						else {
							CompositeStatementObjectMapping oneTryBlockNestedUnderTheOther = oneTryBlockNestedUnderTheOther(mappingSet);
							Map<CompositeStatementObjectMapping, Boolean> mappingExistsIdenticalInExtractedMethod = new LinkedHashMap<>();
							if(parentMapper == null && containsCallToExtractedMethod && mappingSet.size() > 1) {
								for(CompositeStatementObjectMapping mapping : mappingSet) {
									mappingExistsIdenticalInExtractedMethod.put(mapping, mappingExistsIdenticalInExtractedMethod(mapping, leaves2, addedOperations));
								}
							}
							CompositeStatementObjectMapping minStatementMapping = null;
							if(oneTryBlockNestedUnderTheOther != null) {
								minStatementMapping = oneTryBlockNestedUnderTheOther;
							}
							else if(mappingExistsIdenticalInExtractedMethod.containsKey(mappingSet.first()) && mappingExistsIdenticalInExtractedMethod.get(mappingSet.first())) {
								for(CompositeStatementObjectMapping mapping : mappingSet) {
									if(!mappingExistsIdenticalInExtractedMethod.get(mapping)) {
										minStatementMapping = mapping;
										break;
									}
								}
								if(minStatementMapping == null) {
									minStatementMapping = mappingSet.first();
								}
							}
							else {
								minStatementMapping = mappingSet.first();
							}
							addMapping(minStatementMapping);
							innerNodes2.remove(minStatementMapping.getFragment2());
							innerNodeIterator1.remove();
						}
					}
				}
			}
			innerNodes1.removeAll(innerNodes1ToBeRemoved);
			
			// exact matching - inner nodes - with variable renames
			for(ListIterator<CompositeStatementObject> innerNodeIterator1 = innerNodes1.listIterator(); innerNodeIterator1.hasNext();) {
				CompositeStatementObject statement1 = innerNodeIterator1.next();
				if(!alreadyMatched1(statement1)) {
					if(isInMergeConditionalRefactoring(statement1)) {
						continue;
					}
					List<CompositeStatementObject> matchingInnerNodes1 = map1.get(statement1.getString());
					if(matchingInnerNodes1 == null) {
						matchingInnerNodes1 = Collections.emptyList();
					}
					TreeSet<CompositeStatementObjectMapping> mappingSet = new TreeSet<CompositeStatementObjectMapping>();
					//the composites matched only by their children, without replacements making the composites identical
					Set<CompositeStatementObjectMapping> childrenOnlyMappings = new LinkedHashSet<CompositeStatementObjectMapping>();
					for(ListIterator<CompositeStatementObject> innerNodeIterator2 = innerNodes2.listIterator(); innerNodeIterator2.hasNext();) {
						CompositeStatementObject statement2 = innerNodeIterator2.next();
						if(!alreadyMatched2(statement2) && !branchesMappedToEnclosingIf(statement1, statement2) && !entriesMappedToEnclosingWhen(statement1, statement2)) {
							List<AbstractCodeFragment> allUnmatchedNodes1 = new ArrayList<>();
							allUnmatchedNodes1.addAll(innerNodes1);
							allUnmatchedNodes1.addAll(leaves1);
							List<AbstractCodeFragment> allUnmatchedNodes2 = new ArrayList<>();
							allUnmatchedNodes2.addAll(innerNodes2);
							allUnmatchedNodes2.addAll(leaves2);
							ReplacementInfo replacementInfo = initializeReplacementInfo(statement1, statement2, allUnmatchedNodes1, allUnmatchedNodes2);
							Set<Replacement> replacements = findReplacementsWithExactMatching(statement1, statement2, parameterToArgumentMap, replacementInfo, false, this, isomorphic);
							
							double score = computeScore(statement1, statement2, Optional.of(replacementInfo), removedOperations, addedOperations, tryWithResourceMigration);
							if(score == 0 && replacements != null) {
								if(replacements.size() == 1 && (replacementInfo.getReplacements(ReplacementType.INFIX_OPERATOR).size() > 0 || replacementInfo.getReplacements(ReplacementType.INVERT_CONDITIONAL).size() > 0)) {
									//special handling when there is only an infix operator or invert conditional replacement, but no children mapped
									score = 0.99;
								}
								else if(replacements.size() <= 2 && replacementInfo.getReplacements(ReplacementType.INVERT_CONDITIONAL).size() > 0) {
									score = 0.99;
								}
								else if(containsInvertCondition(statement1, statement2)) {
									score = 0.99;
								}
								else if(replacementInfo.getReplacements(ReplacementType.COMPOSITE).size() > 0) {
									score = 0.99;
								}
								else if(replacementInfo.getReplacements(ReplacementType.PATTERN_INSTANCE).size() > 0) {
									score = 0.99;
								}
								else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
									//find if the corresponding try blocks are already matched
									for(AbstractCodeMapping mapping : mappings) {
										if(mapping.getFragment1() instanceof TryStatementObject && mapping.getFragment2() instanceof TryStatementObject) {
											TryStatementObject try1 = (TryStatementObject)mapping.getFragment1();
											TryStatementObject try2 = (TryStatementObject)mapping.getFragment2();
											if(try1.getCatchClauses().contains(statement1) && try2.getCatchClauses().contains(statement2)) {
												int count = 0;
												if(try1.getCatchClauses().size() == try2.getCatchClauses().size()) {
													for(int i=0; i<try1.getCatchClauses().size(); i++) {
														CompositeStatementObject catch1 = try1.getCatchClauses().get(i);
														CompositeStatementObject catch2 = try2.getCatchClauses().get(i);
														List<VariableDeclaration> variableDeclarations1 = catch1.getVariableDeclarations();
														List<VariableDeclaration> variableDeclarations2 = catch2.getVariableDeclarations();
														if(variableDeclarations1.size() > 0 && variableDeclarations1.size() == variableDeclarations2.size()) {
															VariableDeclaration v1 = variableDeclarations1.get(0);
															VariableDeclaration v2 = variableDeclarations2.get(0);
															if(v1.getType().equals(v2.getType())) {
																count++;
															}
														}
													}
												}
												boolean equalNumberOfCatchClausesWithSameExceptionTypes = count == try1.getCatchClauses().size();
												if(replacements.isEmpty() || (try1.getCatchClauses().size() == 1 && try2.getCatchClauses().size() == 1) || equalNumberOfCatchClausesWithSameExceptionTypes) {
													score = 0.99;
												}
												break;
											}
										}
									}
								}
								else if(identicalCommentsInBody(statement1, statement2)) {
									score = 0.99;
								}
								else if(breakBecomesReturnInExtractedMethod(statement1, statement2) && !conditionReplaced(statement1, statement2, replacements)) {
									score = 0.99;
								}
								else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
										!loopWithSiblingsMappedInAnotherBlock(statement1, statement2) && statement1.getVariableDeclarations().toString().equals(statement2.getVariableDeclarations().toString())) {
									score = 0.99;
								}
								else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
									List<AbstractExpression> expressions2 = statement2.getExpressions();
									AbstractExpression enhancedForExpression = expressions2.get(expressions2.size()-1);
									for(AbstractExpression expression1 : statement1.getExpressions()) {
										if(expression1.getString().contains(enhancedForExpression.getString() + ".length") ||
												expression1.getString().contains(enhancedForExpression.getString() + ".size()") ||
												expression1.getString().contains(enhancedForExpression.getString() + ".iterator()") ||
												expression1.getString().contains(enhancedForExpression.getString() + ".listIterator()") ||
												expression1.getString().contains(enhancedForExpression.getString() + ".descendingIterator()")) {
											score = 0.99;
											break;
										}
									}
								}
								else if(replacements.size() == 1 && replacementInfo.getReplacements(ReplacementType.TYPE).size() > 0) {
									List<Replacement> typeReplacements = replacementInfo.getReplacements(ReplacementType.TYPE);
									Replacement typeReplacement = typeReplacements.get(0);
									if(typeReplacement.getBefore().startsWith(typeReplacement.getAfter() + "<") || typeReplacement.getAfter().startsWith(typeReplacement.getBefore() + "<")) {
										score = 0.99;
									}
								}
								else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
										statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
										statement1.getParent() != null && statement2.getParent() != null &&
										statement1.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
										statement2.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
										((alreadyMatched1(statement1.getParent()) && alreadyMatched2(statement2.getParent())) ||
												compositeChildMatchingScore(statement1.getParent(), statement2.getParent(), Optional.of(replacementInfo), mappings, removedOperations, addedOperations) > 0)) {
									score = 0.99;
								}
								else if(replacements.isEmpty() && statement1.getLocationInfo().getCodeElementType().equals(statement2.getLocationInfo().getCodeElementType()) &&
										!statement1.getString().equals(statement2.getString())) {
									score = 0.99;
								}
								if(score == 0.99) {
									for(CompositeStatementObject matchingInnerNode1 : matchingInnerNodes1) {
										if(!matchingInnerNode1.equals(statement1)) {
											ReplacementInfo replacementInfo2 = initializeReplacementInfo(matchingInnerNode1, statement2, allUnmatchedNodes1, allUnmatchedNodes2);
											Set<Replacement> replacements2 = findReplacementsWithExactMatching(matchingInnerNode1, statement2, parameterToArgumentMap, replacementInfo2, false, this, isomorphic);
											
											double score2 = computeScore(matchingInnerNode1, statement2, Optional.of(replacementInfo2), removedOperations, addedOperations, tryWithResourceMigration);
											if(score2 > 0) {
												CompositeStatementObjectMapping mapping = createCompositeMapping(matchingInnerNode1, statement2, parameterToArgumentMap, score2);
												mapping.addReplacements(replacements2);
												mapping.addLambdaMappers(replacementInfo2.getLambdaMappers());
												mapping.addSubExpressionMappings(replacementInfo2.getSubExpressionMappings());
												mappingSet.add(mapping);
											}
										}
									}
								}
							}
							if(replacementsOrBodyMatch(replacements, statement1, statement2, parameterToArgumentMap, allUnmatchedNodes1, allUnmatchedNodes2, isomorphic) &&
									(score > 0 || statement1.getChildren().isEmpty() && statement2.getChildren().isEmpty())) {
								CompositeStatementObjectMapping mapping = createCompositeMapping(statement1, statement2, parameterToArgumentMap, score);
								if(replacements == null && statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
										statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
									if(statement1.getExpressions().size() == statement2.getExpressions().size()) {
										for(int i=0; i<statement1.getExpressions().size(); i++) {
											Replacement r = new Replacement(statement1.getExpressions().get(i).getString(), statement2.getExpressions().get(i).getString(), ReplacementType.ARGUMENT);
											mapping.addReplacement(r);
										}
									}
								}
								if(replacements == null) {
									addMovedConditionMapping(mapping, statement1, statement2);
								}
								mapping.addReplacements(replacements);
								mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
								mapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
								UMLAbstractClassDiff classDiff = this.classDiff != null ? this.classDiff : parentMapper != null ? parentMapper.classDiff : null;
								for(AbstractCodeFragment leaf : leaves2) {
									if(leaf.getLocationInfo().before(mapping.getFragment2().getLocationInfo())) {
										mapping.temporaryVariableAssignment(leaf, leaves2, classDiff, parentMapper != null, mappings);
										if(mapping.isIdenticalWithExtractedVariable()) {
											List<LambdaExpressionObject> lambdas1 = mapping.getFragment1().getLambdas();
											List<LambdaExpressionObject> lambdas2 = leaf.getLambdas();
											if(lambdas1.size() == lambdas2.size()) {
												for(int i=0; i<lambdas1.size(); i++) {
													LambdaExpressionObject lambda1 = lambdas1.get(i);
													LambdaExpressionObject lambda2 = lambdas2.get(i);
													processLambdas(lambda1, lambda2, replacementInfo, this, true);
												}
											}
											break;
										}
									}
								}
								for(AbstractExpression expression : statement2.getExpressions()) {
									if(expression.getPatternInstanceofExpressions().size() > 0) {
										mapping.temporaryVariableAssignment(expression, leaves2, classDiff, parentMapper != null, mappings);
									}
								}
								for(AbstractCodeFragment leaf : leaves1) {
									if(leaf.getLocationInfo().before(mapping.getFragment1().getLocationInfo())) {
										mapping.inlinedVariableAssignment(leaf, leaves2, classDiff, parentMapper != null);
										if(mapping.isIdenticalWithInlinedVariable()) {
											List<LambdaExpressionObject> lambdas1 = leaf.getLambdas();
											List<LambdaExpressionObject> lambdas2 = mapping.getFragment2().getLambdas();
											if(lambdas1.size() == lambdas2.size()) {
												for(int i=0; i<lambdas1.size(); i++) {
													LambdaExpressionObject lambda1 = lambdas1.get(i);
													LambdaExpressionObject lambda2 = lambdas2.get(i);
													processLambdas(lambda1, lambda2, replacementInfo, this, true);
												}
											}
											break;
										}
									}
								}
								mappingSet.add(mapping);
							}
							else if(replacements == null && !containsCallToExtractedMethod && statement1.getLocationInfo().getCodeElementType().equals(statement2.getLocationInfo().getCodeElementType()) && score > 0 && mappingSet.size() > 0 && score >= 2.0*mappingSet.first().getCompositeChildMatchingScore()) {
								CompositeStatementObjectMapping mapping = createCompositeMapping(statement1, statement2, parameterToArgumentMap, score);
								mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
								mapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
								childrenOnlyMappings.add(mapping);
								mappingSet.add(mapping);
							}
						}
					}
					if(!mappingSet.isEmpty()) {
						if(!duplicateMappingInParentMapper(mappingSet)) {
							CompositeStatementObjectMapping oneTryBlockNestedUnderTheOther = oneTryBlockNestedUnderTheOther(mappingSet);
							//checkForOtherPossibleMatchesForFragment2(innerNodes1, innerNodes2, statement1, mappingSet, parameterToArgumentMap, removedOperations, addedOperations, tryWithResourceMigration);
							CompositeStatementObjectMapping minStatementMapping = oneTryBlockNestedUnderTheOther != null ? oneTryBlockNestedUnderTheOther : headerMatchOfSplitBody(mappingSet, childrenOnlyMappings);
							addMapping(minStatementMapping);
							innerNodes2.remove(minStatementMapping.getFragment2());
							innerNodeIterator1.remove();
							Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<>();
							for(CompositeStatementObjectMapping mapping : mappingSet) {
								if(!mapping.equals(minStatementMapping)) {
									for(Refactoring r : this.refactorings) {
										if(r instanceof InvertConditionRefactoring invert) {
											if(invert.getOriginalConditional().equals(mapping.getFragment1()) && invert.getInvertedConditional().equals(mapping.getFragment2())) {
												refactoringsToBeRemoved.add(invert);
											}
										}
									}
								}
							}
							this.refactorings.removeAll(refactoringsToBeRemoved);
						}
					}
				}
			}
		}
		else {
			AbstractCodeMapping parentMapping = null;
			if(parentMapper != null && operationInvocation != null) {
				parentMapping = findParentMappingContainingOperationInvocation();
			}
			AbstractCodeMapping startMapping = null;
			AbstractCodeMapping endMapping = null;
			Set<VariableDeclaration> referencedVariableDeclarations1 = new LinkedHashSet<>();
			Set<VariableDeclaration> referencedVariableDeclarations2 = new LinkedHashSet<>();
			if(parentMapper != null) {
				for(AbstractCodeMapping mapping : this.mappings) {
					if(startMapping == null) {
						startMapping = mapping;
					}
					else if(mapping.getFragment1().getLocationInfo().getStartLine() < startMapping.getFragment1().getLocationInfo().getStartLine() &&
							mapping.getFragment2().getLocationInfo().getStartLine() < startMapping.getFragment2().getLocationInfo().getStartLine()) {
						startMapping = mapping;
					}
					if(endMapping == null) {
						endMapping = mapping;
					}
					else if(mapping.getFragment1().getLocationInfo().getStartLine() > endMapping.getFragment1().getLocationInfo().getStartLine() &&
							mapping.getFragment2().getLocationInfo().getStartLine() > endMapping.getFragment2().getLocationInfo().getStartLine()) {
						endMapping = mapping;
					}
				}
				if(startMapping != null && endMapping != null && startMapping.equals(endMapping)) {
					List<VariableDeclaration> variableDeclarationsInScope1 = container1.getVariableDeclarationsInScope(startMapping.getFragment1().getLocationInfo());
					for(LeafExpression variable : startMapping.getFragment1().getVariables()) {
						for(VariableDeclaration variableDeclaration : variableDeclarationsInScope1) {
							if(variable.getString().equals(variableDeclaration.getVariableName())) {
								referencedVariableDeclarations1.add(variableDeclaration);
							}
						}
					}
					List<VariableDeclaration> variableDeclarationsInScope2 = container2.getVariableDeclarationsInScope(startMapping.getFragment2().getLocationInfo());
					for(LeafExpression variable : startMapping.getFragment2().getVariables()) {
						for(VariableDeclaration variableDeclaration : variableDeclarationsInScope2) {
							if(variable.getString().equals(variableDeclaration.getVariableName())) {
								referencedVariableDeclarations2.add(variableDeclaration);
							}
						}
					}
				}
				if(this.mappings.isEmpty() && operationInvocation != null && parentMapping == null) {
					AbstractCodeFragment statementContainingOperationInvocation = null;
					for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
						if(mapping instanceof LeafMapping) {
							if(mapping.getFragment2().getLocationInfo().subsumes(operationInvocation.getLocationInfo())) {
								statementContainingOperationInvocation = mapping.getFragment2();
							}
						}
						if(statementContainingOperationInvocation != null && mapping.getFragment2().equals(statementContainingOperationInvocation)) {
							startMapping = mapping;
							endMapping = mapping;
							break;
						}
					}
				}
			}
			//exact string matching - inner nodes - finds moves to another level
			Set<CompositeStatementObject> innerNodes2ToBeRemoved = new LinkedHashSet<>();
			for(ListIterator<CompositeStatementObject> innerNodeIterator2 = innerNodes2.listIterator(); innerNodeIterator2.hasNext();) {
				CompositeStatementObject statement2 = innerNodeIterator2.next();
				if(!alreadyMatched2(statement2)) {
					List<CompositeStatementObject> matchingInnerNodes1 = map1.get(statement2.getString());
					if(matchingInnerNodes1 == null) {
						matchingInnerNodes1 = Collections.emptyList();
					}
					List<CompositeStatementObject> matchingInnerNodes2 = map2.get(statement2.getString());
					if(matchingInnerNodes2 == null) {
						matchingInnerNodes2 = Collections.emptyList();
					}
					if(matchingInnerNodes2.size() > matchingInnerNodes1.size() && matchingInnerNodes1.size() > 0) {
						int numberOfMappings = mappings.size();
						processInnerNodes(matchingInnerNodes1, matchingInnerNodes2, leaves1, leaves2, parameterToArgumentMap, removedOperations, addedOperations, tryWithResourceMigration, containsCallToExtractedMethod, isomorphic, map1, map2);
						List<AbstractCodeMapping> mappings = new ArrayList<>(this.mappings);
						for(int i = numberOfMappings; i < mappings.size(); i++) {
							AbstractCodeMapping mapping = mappings.get(i);
							innerNodes1.remove(mapping.getFragment1());
							innerNodes2ToBeRemoved.add((CompositeStatementObject)mapping.getFragment2());
						}
						continue;
					}
					TreeSet<CompositeStatementObjectMapping> mappingSet = parentMapping != null ? new TreeSet<CompositeStatementObjectMapping>(new ScopedCompositeMappingComparatorForExtract(parentMapping)) : new TreeSet<CompositeStatementObjectMapping>();
					for(ListIterator<CompositeStatementObject> innerNodeIterator1 = innerNodes1.listIterator(); innerNodeIterator1.hasNext();) {
						CompositeStatementObject statement1 = innerNodeIterator1.next();
						if(!alreadyMatched1(statement1)) {
							if(statement1.getString().equals(statement2.getString()) || getArgumentizedString(statement1).equals(getArgumentizedString(statement2)) || differOnlyInThis(statement1.getString(), statement2.getString(), LANG1, LANG2)) {
								ReplacementInfo replacementInfo = initializeReplacementInfo(statement1, statement2, matchingInnerNodes1, matchingInnerNodes2);
								double score = computeScore(statement1, statement2, Optional.of(replacementInfo), removedOperations, addedOperations, tryWithResourceMigration);
								if(score > 0 || statement1.getChildren().isEmpty() && statement2.getChildren().isEmpty()) {
									CompositeStatementObjectMapping mapping = createCompositeMapping(statement1, statement2, parameterToArgumentMap, score);
									mappingSet.add(mapping);
								}
								else if(score == 0 && (continueBecomesReturn(statement1, statement2) || compositeMovedToExtractedMethod(statement1, statement2))) {
									CompositeStatementObjectMapping mapping = createCompositeMapping(statement1, statement2, parameterToArgumentMap, score);
									mappingSet.add(mapping);
								}
							}
							else if(checkForAlternativeTryOrSynchronizedBlocks(statement1, statement2, tryWithResourceMigration)) {
								List<AbstractCodeFragment> allUnmatchedNodes1 = new ArrayList<>();
								allUnmatchedNodes1.addAll(innerNodes1);
								allUnmatchedNodes1.addAll(leaves1);
								List<AbstractCodeFragment> allUnmatchedNodes2 = new ArrayList<>();
								allUnmatchedNodes2.addAll(innerNodes2);
								allUnmatchedNodes2.addAll(leaves2);
								ReplacementInfo replacementInfo = initializeReplacementInfo(statement1, statement2, allUnmatchedNodes1, allUnmatchedNodes2);
								findReplacementsWithExactMatching(statement1, statement2, parameterToArgumentMap, replacementInfo, false, this, isomorphic);
								double score = computeScore(statement1, statement2, Optional.of(replacementInfo), removedOperations, addedOperations, tryWithResourceMigration);
								if(score > 0 || statement1.getChildren().isEmpty() && statement2.getChildren().isEmpty()) {
									CompositeStatementObjectMapping mapping = createCompositeMapping(statement1, statement2, parameterToArgumentMap, score);
									mappingSet.add(mapping);
								}
							}
						}
					}
					if(!mappingSet.isEmpty()) {
						if(isScopedMatch(startMapping, endMapping, parentMapping) && (mappingSet.size() > 1 || (mappingSet.size() == 1 && debatableMapping(parentMapping, mappingSet.first())))) {
							TreeSet<CompositeStatementObjectMapping> scopedMappingSet = parentMapping != null ? new TreeSet<CompositeStatementObjectMapping>(new ScopedCompositeMappingComparatorForExtract(parentMapping)) : new TreeSet<CompositeStatementObjectMapping>();
							for(CompositeStatementObjectMapping mapping : mappingSet) {
								if(isWithinScope(startMapping, endMapping, parentMapping, mapping, referencedVariableDeclarations1, referencedVariableDeclarations2)) {
									scopedMappingSet.add(mapping);
								}
							}
							if(!scopedMappingSet.isEmpty()) {
								CompositeStatementObjectMapping minStatementMapping = scopedMappingSet.first();
								addMapping(minStatementMapping);
								innerNodes1.remove(minStatementMapping.getFragment1());
								innerNodeIterator2.remove();
							}
						}
						else {
							Set<AbstractCodeMapping> movedOutOfIfElseBranch = movedOutOfIfElseIfBranch(mappingSet);
							boolean equalStringRepresentationForFirstMapping = !movedOutOfIfElseBranch.contains(mappingSet.first()) &&
									((CompositeStatementObject)mappingSet.first().getFragment1()).stringRepresentation().equals(((CompositeStatementObject)mappingSet.first().getFragment2()).stringRepresentation());
							if(movedOutOfIfElseBranch.size() > 1 && !equalStringRepresentationForFirstMapping) {
								for(AbstractCodeMapping mapping : movedOutOfIfElseBranch) {
									addMapping(mapping);
									innerNodes1.remove(mapping.getFragment1());
								}
								innerNodeIterator2.remove();
							}
							else {
								CompositeStatementObjectMapping oneTryBlockNestedUnderTheOther = oneTryBlockNestedUnderTheOther(mappingSet);
								Map<CompositeStatementObjectMapping, Boolean> mappingExistsIdenticalInExtractedMethod = new LinkedHashMap<>();
								if(parentMapper == null && containsCallToExtractedMethod && mappingSet.size() > 1) {
									for(CompositeStatementObjectMapping mapping : mappingSet) {
										mappingExistsIdenticalInExtractedMethod.put(mapping, mappingExistsIdenticalInExtractedMethod(mapping, leaves2, addedOperations));
									}
								}
								CompositeStatementObjectMapping minStatementMapping = null;
								if(oneTryBlockNestedUnderTheOther != null) {
									minStatementMapping = oneTryBlockNestedUnderTheOther;
								}
								else if(mappingExistsIdenticalInExtractedMethod.containsKey(mappingSet.first()) && mappingExistsIdenticalInExtractedMethod.get(mappingSet.first())) {
									for(CompositeStatementObjectMapping mapping : mappingSet) {
										if(!mappingExistsIdenticalInExtractedMethod.get(mapping)) {
											minStatementMapping = mapping;
											break;
										}
									}
									if(minStatementMapping == null) {
										minStatementMapping = mappingSet.first();
									}
								}
								else {
									minStatementMapping = mappingSet.first();
								}
								checkForCatchBlockMerge(mappingSet, parameterToArgumentMap);
								addMapping(minStatementMapping);
								innerNodes1.remove(minStatementMapping.getFragment1());
								innerNodeIterator2.remove();
							}
						}
					}
				}
			}
			innerNodes2.removeAll(innerNodes2ToBeRemoved);
			
			// exact matching - inner nodes - with variable renames
			for(ListIterator<CompositeStatementObject> innerNodeIterator2 = innerNodes2.listIterator(); innerNodeIterator2.hasNext();) {
				CompositeStatementObject statement2 = innerNodeIterator2.next();
				if(!alreadyMatched2(statement2)) {
					List<CompositeStatementObject> matchingInnerNodes2 = map2.get(statement2.getString());
					if(matchingInnerNodes2 == null) {
						matchingInnerNodes2 = Collections.emptyList();
					}
					//the composites matched only by their children, without replacements making the composites identical
					Set<CompositeStatementObjectMapping> childrenOnlyMappings = new LinkedHashSet<CompositeStatementObjectMapping>();
					TreeSet<CompositeStatementObjectMapping> mappingSet = parentMapping != null ? new TreeSet<CompositeStatementObjectMapping>(new ScopedCompositeMappingComparatorForExtract(parentMapping)) : new TreeSet<CompositeStatementObjectMapping>();
					for(ListIterator<CompositeStatementObject> innerNodeIterator1 = innerNodes1.listIterator(); innerNodeIterator1.hasNext();) {
						CompositeStatementObject statement1 = innerNodeIterator1.next();
						if(!alreadyMatched1(statement1) && !branchesMappedToEnclosingIf(statement1, statement2) && !entriesMappedToEnclosingWhen(statement1, statement2)) {
							List<AbstractCodeFragment> allUnmatchedNodes1 = new ArrayList<>();
							allUnmatchedNodes1.addAll(innerNodes1);
							allUnmatchedNodes1.addAll(leaves1);
							List<AbstractCodeFragment> allUnmatchedNodes2 = new ArrayList<>();
							allUnmatchedNodes2.addAll(innerNodes2);
							allUnmatchedNodes2.addAll(leaves2);
							ReplacementInfo replacementInfo = initializeReplacementInfo(statement1, statement2, allUnmatchedNodes1, allUnmatchedNodes2);
							Set<Replacement> replacements = findReplacementsWithExactMatching(statement1, statement2, parameterToArgumentMap, replacementInfo, false, this, isomorphic);
							
							double score = computeScore(statement1, statement2, Optional.of(replacementInfo), removedOperations, addedOperations, tryWithResourceMigration);
							if(score == 0 && replacements != null) {
								if(replacements.size() == 1 && (replacementInfo.getReplacements(ReplacementType.INFIX_OPERATOR).size() > 0 || replacementInfo.getReplacements(ReplacementType.INVERT_CONDITIONAL).size() > 0)) {
									//special handling when there is only an infix operator or invert conditional replacement, but no children mapped
									score = 0.99;
								}
								else if(replacements.size() <= 2 && replacementInfo.getReplacements(ReplacementType.INVERT_CONDITIONAL).size() > 0) {
									score = 0.99;
								}
								else if(containsInvertCondition(statement1, statement2)) {
									score = 0.99;
								}
								else if(replacementInfo.getReplacements(ReplacementType.COMPOSITE).size() > 0) {
									score = 0.99;
								}
								else if(replacementInfo.getReplacements(ReplacementType.PATTERN_INSTANCE).size() > 0) {
									score = 0.99;
								}
								else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
									//find if the corresponding try blocks are already matched
									for(AbstractCodeMapping mapping : mappings) {
										if(mapping.getFragment1() instanceof TryStatementObject && mapping.getFragment2() instanceof TryStatementObject) {
											TryStatementObject try1 = (TryStatementObject)mapping.getFragment1();
											TryStatementObject try2 = (TryStatementObject)mapping.getFragment2();
											if(try1.getCatchClauses().contains(statement1) && try2.getCatchClauses().contains(statement2)) {
												int count = 0;
												if(try1.getCatchClauses().size() == try2.getCatchClauses().size()) {
													for(int i=0; i<try1.getCatchClauses().size(); i++) {
														CompositeStatementObject catch1 = try1.getCatchClauses().get(i);
														CompositeStatementObject catch2 = try2.getCatchClauses().get(i);
														List<VariableDeclaration> variableDeclarations1 = catch1.getVariableDeclarations();
														List<VariableDeclaration> variableDeclarations2 = catch2.getVariableDeclarations();
														if(variableDeclarations1.size() > 0 && variableDeclarations1.size() == variableDeclarations2.size()) {
															VariableDeclaration v1 = variableDeclarations1.get(0);
															VariableDeclaration v2 = variableDeclarations2.get(0);
															if(v1.getType().equals(v2.getType())) {
																count++;
															}
														}
													}
												}
												boolean equalNumberOfCatchClausesWithSameExceptionTypes = count == try1.getCatchClauses().size();
												if(replacements.isEmpty() || (try1.getCatchClauses().size() == 1 && try2.getCatchClauses().size() == 1) || equalNumberOfCatchClausesWithSameExceptionTypes) {
													score = 0.99;
												}
												break;
											}
										}
									}
								}
								else if(identicalCommentsInBody(statement1, statement2)) {
									score = 0.99;
								}
								else if(breakBecomesReturnInExtractedMethod(statement1, statement2) && !conditionReplaced(statement1, statement2, replacements)) {
									score = 0.99;
								}
								else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
										!loopWithSiblingsMappedInAnotherBlock(statement1, statement2) && statement1.getVariableDeclarations().toString().equals(statement2.getVariableDeclarations().toString())) {
									score = 0.99;
								}
								else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
									List<AbstractExpression> expressions2 = statement2.getExpressions();
									AbstractExpression enhancedForExpression = expressions2.get(expressions2.size()-1);
									for(AbstractExpression expression1 : statement1.getExpressions()) {
										if(expression1.getString().contains(enhancedForExpression.getString() + ".length") ||
												expression1.getString().contains(enhancedForExpression.getString() + ".size()") ||
												expression1.getString().contains(enhancedForExpression.getString() + ".iterator()") ||
												expression1.getString().contains(enhancedForExpression.getString() + ".listIterator()") ||
												expression1.getString().contains(enhancedForExpression.getString() + ".descendingIterator()")) {
											score = 0.99;
											break;
										}
									}
								}
								else if(replacements.size() == 1 && replacementInfo.getReplacements(ReplacementType.TYPE).size() > 0) {
									List<Replacement> typeReplacements = replacementInfo.getReplacements(ReplacementType.TYPE);
									Replacement typeReplacement = typeReplacements.get(0);
									if(typeReplacement.getBefore().startsWith(typeReplacement.getAfter() + "<") || typeReplacement.getAfter().startsWith(typeReplacement.getBefore() + "<")) {
										score = 0.99;
									}
								}
								else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
										statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
										statement1.getParent() != null && statement2.getParent() != null &&
										statement1.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
										statement2.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
										((alreadyMatched1(statement1.getParent()) && alreadyMatched2(statement2.getParent())) ||
												compositeChildMatchingScore(statement1.getParent(), statement2.getParent(), Optional.of(replacementInfo), mappings, removedOperations, addedOperations) > 0)) {
									score = 0.99;
								}
								else if(replacements.isEmpty() && statement1.getLocationInfo().getCodeElementType().equals(statement2.getLocationInfo().getCodeElementType()) &&
										!statement1.getString().equals(statement2.getString())) {
									score = 0.99;
								}
								if(score == 0.99) {
									for(CompositeStatementObject matchingInnerNode2 : matchingInnerNodes2) {
										if(!matchingInnerNode2.equals(statement2)) {
											ReplacementInfo replacementInfo2 = initializeReplacementInfo(statement1, matchingInnerNode2, allUnmatchedNodes1, allUnmatchedNodes2);
											Set<Replacement> replacements2 = findReplacementsWithExactMatching(statement1, matchingInnerNode2, parameterToArgumentMap, replacementInfo2, false, this, isomorphic);
											
											double score2 = computeScore(statement1, matchingInnerNode2, Optional.of(replacementInfo2), removedOperations, addedOperations, tryWithResourceMigration);
											if(score2 > 0) {
												CompositeStatementObjectMapping mapping = createCompositeMapping(statement1, matchingInnerNode2, parameterToArgumentMap, score2);
												mapping.addReplacements(replacements2);
												mapping.addLambdaMappers(replacementInfo2.getLambdaMappers());
												mapping.addSubExpressionMappings(replacementInfo2.getSubExpressionMappings());
												mappingSet.add(mapping);
											}
										}
									}
								}
							}
							if(replacementsOrBodyMatch(replacements, statement1, statement2, parameterToArgumentMap, allUnmatchedNodes1, allUnmatchedNodes2, isomorphic) &&
									(score > 0 || statement1.getChildren().isEmpty() && statement2.getChildren().isEmpty())) {
								CompositeStatementObjectMapping mapping = createCompositeMapping(statement1, statement2, parameterToArgumentMap, score);
								if(replacements == null) {
									addMovedConditionMapping(mapping, statement1, statement2);
								}
								mapping.addReplacements(replacements);
								mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
								mapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
								UMLAbstractClassDiff classDiff = this.classDiff != null ? this.classDiff : parentMapper != null ? parentMapper.classDiff : null;
								for(AbstractCodeFragment leaf : leaves2) {
									if(leaf.getLocationInfo().before(mapping.getFragment2().getLocationInfo())) {
										mapping.temporaryVariableAssignment(leaf, leaves2, classDiff, parentMapper != null, mappings);
										if(mapping.isIdenticalWithExtractedVariable()) {
											List<LambdaExpressionObject> lambdas1 = mapping.getFragment1().getLambdas();
											List<LambdaExpressionObject> lambdas2 = leaf.getLambdas();
											if(lambdas1.size() == lambdas2.size()) {
												for(int i=0; i<lambdas1.size(); i++) {
													LambdaExpressionObject lambda1 = lambdas1.get(i);
													LambdaExpressionObject lambda2 = lambdas2.get(i);
													processLambdas(lambda1, lambda2, replacementInfo, this, true);
												}
											}
											break;
										}
									}
								}
								for(AbstractExpression expression : statement2.getExpressions()) {
									if(expression.getPatternInstanceofExpressions().size() > 0) {
										mapping.temporaryVariableAssignment(expression, leaves2, classDiff, parentMapper != null, mappings);
									}
								}
								for(AbstractCodeFragment leaf : leaves1) {
									if(leaf.getLocationInfo().before(mapping.getFragment1().getLocationInfo())) {
										mapping.inlinedVariableAssignment(leaf, leaves2, classDiff, parentMapper != null);
										if(mapping.isIdenticalWithInlinedVariable()) {
											break;
										}
									}
								}
								mappingSet.add(mapping);
							}
							else if(replacements == null && !containsCallToExtractedMethod && statement1.getLocationInfo().getCodeElementType().equals(statement2.getLocationInfo().getCodeElementType()) && score > 0 && mappingSet.size() > 0 && score >= 2.0*mappingSet.first().getCompositeChildMatchingScore()) {
								CompositeStatementObjectMapping mapping = createCompositeMapping(statement1, statement2, parameterToArgumentMap, score);
								mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
								mapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
								childrenOnlyMappings.add(mapping);
								mappingSet.add(mapping);
							}
						}
					}
					if(!mappingSet.isEmpty()) {
						if(isScopedMatch(startMapping, endMapping, parentMapping) && (mappingSet.size() > 1 || (mappingSet.size() == 1 && debatableMapping(parentMapping, mappingSet.first())))) {
							TreeSet<CompositeStatementObjectMapping> scopedMappingSet = parentMapping != null ? new TreeSet<CompositeStatementObjectMapping>(new ScopedCompositeMappingComparatorForExtract(parentMapping)) : new TreeSet<CompositeStatementObjectMapping>();
							for(CompositeStatementObjectMapping mapping : mappingSet) {
								if(isWithinScope(startMapping, endMapping, parentMapping, mapping, referencedVariableDeclarations1, referencedVariableDeclarations2)) {
									scopedMappingSet.add(mapping);
								}
							}
							if(!scopedMappingSet.isEmpty()) {
								CompositeStatementObjectMapping minStatementMapping = scopedMappingSet.first();
								addMapping(minStatementMapping);
								innerNodes1.remove(minStatementMapping.getFragment1());
								innerNodeIterator2.remove();
							}
						}
						else {
							Set<AbstractCodeMapping> movedOutOfIfElseBranch = movedOutOfIfElseIfBranch(mappingSet);
							if(movedOutOfIfElseBranch.size() > 1) {
								for(AbstractCodeMapping mapping : movedOutOfIfElseBranch) {
									addMapping(mapping);
									innerNodes1.remove(mapping.getFragment1());
								}
								innerNodeIterator2.remove();
							}
							else {
								CompositeStatementObjectMapping oneTryBlockNestedUnderTheOther = oneTryBlockNestedUnderTheOther(mappingSet);
								CompositeStatementObjectMapping minStatementMapping = oneTryBlockNestedUnderTheOther != null ? oneTryBlockNestedUnderTheOther : headerMatchOfSplitBody(mappingSet, childrenOnlyMappings);
								addMapping(minStatementMapping);
								innerNodes1.remove(minStatementMapping.getFragment1());
								innerNodeIterator2.remove();
								Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<>();
								for(CompositeStatementObjectMapping mapping : mappingSet) {
									if(!mapping.equals(minStatementMapping)) {
										for(Refactoring r : this.refactorings) {
											if(r instanceof InvertConditionRefactoring invert) {
												if(invert.getOriginalConditional().equals(mapping.getFragment1()) && invert.getInvertedConditional().equals(mapping.getFragment2())) {
													refactoringsToBeRemoved.add(invert);
												}
											}
										}
									}
								}
								this.refactorings.removeAll(refactoringsToBeRemoved);
							}
						}
					}
				}
			}
		}
		Set<CompositeStatementObject> switchStatements1 = new LinkedHashSet<>();
		Set<CompositeStatementObject> ifStatements1 = new LinkedHashSet<>();
		Set<AbstractCodeFragment> switchCases1 = new LinkedHashSet<>();
		for(CompositeStatementObject comp : innerNodes1) {
			if(comp.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT)) {
				switchStatements1.add(comp);
			}
			else if(comp.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
				ifStatements1.add(comp);
			}
		}
		for(AbstractCodeFragment leaf : leaves1) {
			if(leaf.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_CASE)) {
				switchCases1.add(leaf);
			}
		}
		
		Set<CompositeStatementObject> switchStatements2 = new LinkedHashSet<>();
		Set<CompositeStatementObject> ifStatements2 = new LinkedHashSet<>();
		Set<AbstractCodeFragment> switchCases2 = new LinkedHashSet<>();
		for(CompositeStatementObject comp : innerNodes2) {
			if(comp.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT)) {
				switchStatements2.add(comp);
			}
			else if(comp.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
				ifStatements2.add(comp);
			}
		}
		for(AbstractCodeFragment leaf : leaves2) {
			if(leaf.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_CASE)) {
				switchCases2.add(leaf);
			}
		}
		
		if(switchStatements1.size() == 0 && ifStatements1.size() > 0 && switchStatements2.size() > 0) {
			for(CompositeStatementObject switchStatement2 : switchStatements2) {
				AbstractExpression switchExpression = switchStatement2.getExpressions().get(0);
				for(CompositeStatementObject ifStatement1 : ifStatements1) {
					AbstractExpression ifExpression = ifStatement1.getExpressions().get(0);
					if(ifExpression.getString().contains(switchExpression.getString())) {
						for(AbstractCodeFragment switchCase2 : switchCases2) {
							if(switchCase2.getString().startsWith(LANG2.CASE_SPACE)) {
								String caseExpression = switchCase2.getString().substring(5, switchCase2.getString().length()-1);
								if(ifExpression.getString().contains(switchExpression.getString() + " == " + caseExpression) ||
										ifExpression.getString().contains(caseExpression + " == " + switchExpression.getString()) ||
										ifExpression.getString().contains(switchExpression.getString() + ".equals(" + caseExpression + ")") ||
										ifExpression.getString().contains(caseExpression + ".equals(" + switchExpression.getString() + ")")) {
									CompositeStatementObjectMapping mapping = createCompositeMapping(ifStatement1, switchStatement2, parameterToArgumentMap, 0);
									Set<AbstractCodeFragment> additionallyMatchedStatements2 = new LinkedHashSet<>();
									additionallyMatchedStatements2.add(switchCase2);
									CompositeReplacement composite = new CompositeReplacement(ifStatement1.getString(), switchStatement2.getString(), new LinkedHashSet<>(), additionallyMatchedStatements2);
									mapping.addReplacement(composite);
									addMapping(mapping);
									List<LeafExpression> subExpressions1 = ifExpression.findExpression(caseExpression);
									List<LeafExpression> subExpressions2 = switchCase2.findExpression(caseExpression);
									if(subExpressions1.size() == 1 && subExpressions2.size() == 1) {
										LeafMapping leafMapping = new LeafMapping(subExpressions1.get(0), subExpressions2.get(0), container1, container2);
										addMapping(leafMapping);
									}
									leaves2.remove(switchCase2);
									innerNodes1.remove(ifStatement1);
									innerNodes2.remove(switchStatement2);
								}
							}
						}
					}
				}
			}
		}
		if(switchStatements2.size() == 0 && ifStatements2.size() > 0 && switchStatements1.size() > 0) {
			for(CompositeStatementObject switchStatement1 : switchStatements1) {
				AbstractExpression switchExpression = switchStatement1.getExpressions().get(0);
				for(CompositeStatementObject ifStatement2 : ifStatements2) {
					AbstractExpression ifExpression = ifStatement2.getExpressions().get(0);
					if(ifExpression.getString().contains(switchExpression.getString())) {
						for(AbstractCodeFragment switchCase1 : switchCases1) {
							if(switchCase1.getString().startsWith(LANG1.CASE_SPACE)) {
								String caseExpression = switchCase1.getString().substring(5, switchCase1.getString().length()-1);
								if(ifExpression.getString().contains(switchExpression.getString() + " == " + caseExpression) ||
										ifExpression.getString().contains(caseExpression + " == " + switchExpression.getString()) ||
										ifExpression.getString().contains(switchExpression.getString() + ".equals(" + caseExpression + ")") ||
										ifExpression.getString().contains(caseExpression + ".equals(" + switchExpression.getString() + ")")) {
									CompositeStatementObjectMapping mapping = createCompositeMapping(switchStatement1, ifStatement2, parameterToArgumentMap, 0);
									Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<>();
									additionallyMatchedStatements1.add(switchCase1);
									CompositeReplacement composite = new CompositeReplacement(switchStatement1.getString(), ifStatement2.getString(), additionallyMatchedStatements1, new LinkedHashSet<>());
									mapping.addReplacement(composite);
									addMapping(mapping);
									List<LeafExpression> subExpressions1 = switchCase1.findExpression(caseExpression);
									List<LeafExpression> subExpressions2 = ifExpression.findExpression(caseExpression);
									if(subExpressions1.size() == 1 && subExpressions2.size() == 1) {
										LeafMapping leafMapping = new LeafMapping(subExpressions1.get(0), subExpressions2.get(0), container1, container2);
										addMapping(leafMapping);
									}
									leaves1.remove(switchCase1);
									innerNodes2.remove(ifStatement2);
									innerNodes1.remove(switchStatement1);
								}
							}
						}
					}
				}
			}
		}
		if(LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN)) {
			matchElseIfChainWithWhenEntries(innerNodes1, innerNodes2, leaves2, parameterToArgumentMap);
			matchSwitchCasesWithWhenEntries(leaves1, leaves2);
		}
		else if(LANG1.equals(Constants.KOTLIN) && LANG2.equals(Constants.KOTLIN)) {
			matchWhenEntriesThroughConditions(innerNodes1, innerNodes2, parameterToArgumentMap);
		}
		//check for possibly missed split conditional
		Set<AbstractCodeMapping> mappingsToBeRemoved = new LinkedHashSet<AbstractCodeMapping>();
		for(AbstractCodeMapping mapping : new LinkedHashSet<>(this.mappings)) {
			if(mapping.getFragment1() instanceof CompositeStatementObject && mapping.containsReplacement(ReplacementType.CONDITIONAL) && !isInvolvedInSplitConditional(mapping)) {
				String s1 = mapping.getFragment1().getString();
				for(CompositeStatementObject innerNode2 : innerNodes2) {
					if(!mappedToAnotherStatement(innerNode2, mapping.getFragment1()) && innerNode2.getExpressions().size() > 0 && s1.contains(innerNode2.getExpressions().get(0).getString()) &&
							!mapping.getFragment2().getString().contains(innerNode2.getExpressions().get(0).getString())) {
						String s2 = innerNode2.getString();
						List<AbstractCodeFragment> allUnmatchedNodes1 = new ArrayList<>();
						allUnmatchedNodes1.addAll(innerNodes1);
						allUnmatchedNodes1.addAll(leaves1);
						List<AbstractCodeFragment> allUnmatchedNodes2 = new ArrayList<>();
						allUnmatchedNodes2.addAll(innerNodes2);
						allUnmatchedNodes2.addAll(leaves2);
						ReplacementInfo replacementInfo = initializeReplacementInfo(mapping.getFragment1(), innerNode2, allUnmatchedNodes1, allUnmatchedNodes2);
						mappedFragmentsT2.remove(mapping.getFragment2());
						boolean commonConditional = commonConditional(s1, s2, parameterToArgumentMap, replacementInfo, mapping.getFragment1(), innerNode2, this, isomorphic);
						if(commonConditional) {
							double score = computeScore((CompositeStatementObject)mapping.getFragment1(), innerNode2, Optional.of(replacementInfo), removedOperations, addedOperations, tryWithResourceMigration);
							if(score > 0) {
								CompositeStatementObjectMapping newMapping = createCompositeMapping((CompositeStatementObject)mapping.getFragment1(), innerNode2, parameterToArgumentMap, score);
								newMapping.addReplacements(replacementInfo.getReplacements());
								mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
								newMapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
								addMapping(newMapping);
								mappingsToBeRemoved.add(mapping);
							}
						}
					}
				}
			}
		}
		for(AbstractCodeMapping mapping : mappingsToBeRemoved) {
			removeMapping(mapping);
		}
	}

	private boolean checkForAlternativeTryOrSynchronizedBlocks(CompositeStatementObject statement1,
			CompositeStatementObject statement2, boolean tryWithResourceMigration) {
		if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) &&
				statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) && tryWithResourceMigration) {
			return true;
		}
		if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.SYNCHRONIZED_STATEMENT) &&
				statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.SYNCHRONIZED_STATEMENT)) {
			List<AbstractExpression> expressions1 = statement1.getExpressions();
			List<AbstractExpression> expressions2 = statement2.getExpressions();
			if(expressions1.size() == expressions2.size() && expressions1.size() > 0) {
				AbstractExpression expression1 = expressions1.get(0);
				AbstractExpression expression2 = expressions2.get(0);
				if(expression1.getString().contains(expression2.getString()) || expression2.getString().contains(expression1.getString())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean nonMappedCompositeExistsIdenticalInExtractedMethod(CompositeStatementObject comp1) {
		if(classDiff != null && classDiff.getAddedOperations().size() > 0) {
			for(AbstractCodeMapping mapping : mappings) {
				if(!mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
					AbstractCodeFragment leaf2 = mapping.getFragment2();
					AbstractCall invocation = leaf2.invocationCoveringEntireFragment();
					if(invocation == null) {
						invocation = leaf2.assignmentInvocationCoveringEntireStatement();
					}
					UMLOperation matchingOperation = null;
					if(invocation != null && (matchingOperation = classDiff.matchesOperation(invocation, classDiff.getAddedOperations(), container2)) != null && matchingOperation.getBody() != null) {
						List<String> fragmentStringRepresentation = comp1.stringRepresentation();
						List<String> operationStringRepresentation = matchingOperation.stringRepresentation();
						for(int index = 0; index<operationStringRepresentation.size(); index++) {
							if(operationStringRepresentation.get(index).equals(fragmentStringRepresentation.get(0)) &&
									operationStringRepresentation.size() >= index + fragmentStringRepresentation.size()) {
								List<String> subList = operationStringRepresentation.subList(index, index + fragmentStringRepresentation.size());
								if(subList.equals(fragmentStringRepresentation)) {
									return true;
								}
							}
						}
					}
				}
			}
		}
		return false;
	}

	private boolean mappingExistsIdenticalInExtractedMethod(CompositeStatementObjectMapping mapping,
			List<AbstractCodeFragment> leaves2, List<UMLOperation> addedOperations) {
		if(addedOperations.size() > 0) {
			List<UMLOperation> calledOperations = leavesCallingAddedOperations(leaves2, addedOperations);
			if(calledOperations.isEmpty()) {
				return false;
			}
			List<String> fragmentStringRepresentation1 = ((CompositeStatementObject)mapping.getFragment1()).stringRepresentation();
			List<String> fragmentStringRepresentation2 = ((CompositeStatementObject)mapping.getFragment2()).stringRepresentation();
			if(fragmentStringRepresentation1.equals(fragmentStringRepresentation2)) {
				return false;
			}
			for(UMLOperation matchingOperation : calledOperations) {
				List<String> operationStringRepresentation = matchingOperation.stringRepresentation();
				for(int index = 0; index<operationStringRepresentation.size(); index++) {
					if(operationStringRepresentation.get(index).equals(fragmentStringRepresentation1.get(0)) &&
							operationStringRepresentation.size() >= index + fragmentStringRepresentation1.size()) {
						List<String> subList = operationStringRepresentation.subList(index, index + fragmentStringRepresentation1.size());
						if(subList.equals(fragmentStringRepresentation1)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	//the operations with a body called by the leaves, in the order of the leaves, computed once for the inner node pairs compared with the same leaves and added operations
	private Object[] leavesOfCalledOperations;
	private Object[] addedOperationsOfCalledOperations;
	private List<UMLOperation> calledOperations;

	private List<UMLOperation> leavesCallingAddedOperations(List<AbstractCodeFragment> leaves2, List<UMLOperation> addedOperations) {
		if(calledOperations != null && sameElements(leaves2, leavesOfCalledOperations) && sameElements(addedOperations, addedOperationsOfCalledOperations)) {
			return calledOperations;
		}
		List<UMLOperation> result = new ArrayList<>();
		for(AbstractCodeFragment leaf2 : leaves2) {
			AbstractCall invocation = leaf2.invocationCoveringEntireFragment();
			if(invocation == null) {
				invocation = leaf2.assignmentInvocationCoveringEntireStatement();
			}
			UMLOperation matchingOperation = null;
			if(invocation != null && (matchingOperation = classDiff.matchesOperation(invocation, addedOperations, container2)) != null && matchingOperation.getBody() != null) {
				result.add(matchingOperation);
			}
		}
		leavesOfCalledOperations = leaves2.toArray();
		addedOperationsOfCalledOperations = addedOperations.toArray();
		calledOperations = result;
		return result;
	}

	//the same objects in the same order
	static boolean sameElements(List<?> list, Object[] elements) {
		if(list.size() != elements.length) {
			return false;
		}
		for(int i=0; i<elements.length; i++) {
			if(list.get(i) != elements[i]) {
				return false;
			}
		}
		return true;
	}

	private void checkForCatchBlockMerge(TreeSet<CompositeStatementObjectMapping> mappingSet, Map<String, String> parameterToArgumentMap) {
		if(mappingSet.size() > 1) {
			int catchMappingCount = 0;
			for(CompositeStatementObjectMapping mapping : mappingSet) {
				if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
						mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
					catchMappingCount++;
				}
			}
			if(catchMappingCount == mappingSet.size()) {
				
			}
		}
		else if(mappingSet.size() == 1) {
			//check if the parent try block has another catch
			CompositeStatementObjectMapping mapping = mappingSet.first();
			CompositeStatementObject composite1 = (CompositeStatementObject) mapping.getFragment1();
			CompositeStatementObject composite2 = (CompositeStatementObject) mapping.getFragment2();
			if(composite1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
					composite2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
				TryStatementObject tryContainer1 = composite1.getTryContainer().isPresent() ? composite1.getTryContainer().get() : null;
				TryStatementObject tryContainer2 = composite2.getTryContainer().isPresent() ? composite2.getTryContainer().get() : null;
				if(tryContainer1 != null && tryContainer2 != null && tryContainer1.getCatchClauses().size() > tryContainer2.getCatchClauses().size()) {
					Set<AbstractCodeFragment> mergedCatchClauses = new LinkedHashSet<>();
					mergedCatchClauses.add(composite1);
					for(CompositeStatementObject comp1 : tryContainer1.getCatchClauses()) {
						if(!comp1.equals(composite1) && !alreadyMatched1(comp1) && comp1.getVariableDeclarations().size() > 0 && composite2.getVariableDeclarations().size() > 0) {
							VariableDeclaration exceptionDeclaration1 = comp1.getVariableDeclarations().get(0);
							VariableDeclaration exceptionDeclaration2 = composite2.getVariableDeclarations().get(0);
							if(exceptionDeclaration2.getType() instanceof ListCompositeType && ((ListCompositeType)exceptionDeclaration2.getType()).getTypes().contains(exceptionDeclaration1.getType())) {
								Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<>();
								additionallyMatchedStatements1.add(comp1);
								CompositeReplacement composite = new CompositeReplacement(comp1.getString(), composite2.getString(), additionallyMatchedStatements1, new LinkedHashSet<>());
								mapping.addReplacement(composite);
								mergedCatchClauses.add(comp1);
							}
						}
					}
					if(mergedCatchClauses.size() > 1) {
						MergeCatchRefactoring merge = new MergeCatchRefactoring(mergedCatchClauses, composite2, container1, container2);
						refactorings.add(merge);
						createMultiMappingsForDuplicatedStatements(mergedCatchClauses, composite2, parameterToArgumentMap);
					}
				}
			}
		}
	}

	private CompositeStatementObjectMapping oneTryBlockNestedUnderTheOther(TreeSet<CompositeStatementObjectMapping> mappingSet) {
		if(mappingSet.size() > 1) {
			CompositeStatementObjectMapping outermostNestedUseCall = outermostNestedUseCall(mappingSet);
			if(outermostNestedUseCall != null) {
				return outermostNestedUseCall;
			}
			int tryMappingCount = 0;
			Map<CompositeStatementObjectMapping, Boolean> identicalCatchFinallyBlocksMap = new LinkedHashMap<>();
			for(CompositeStatementObjectMapping mapping : mappingSet) {
				if(mapping.getFragment1() instanceof TryStatementObject && mapping.getFragment2() instanceof TryStatementObject) {
					boolean identicalCatchFinallyBlocks = ((TryStatementObject)mapping.getFragment1()).identicalCatchOrFinallyBlocks((TryStatementObject)mapping.getFragment2());
					identicalCatchFinallyBlocksMap.put(mapping, identicalCatchFinallyBlocks);
					tryMappingCount++;
				}
			}
			if(tryMappingCount == mappingSet.size()) {
				CompositeStatementObjectMapping minStatementMapping = mappingSet.first();
				for(CompositeStatementObjectMapping mapping : mappingSet) {
					if(!mapping.equals(minStatementMapping) &&
							(
							(mapping.getFragment1().getLocationInfo().subsumes(minStatementMapping.getFragment1().getLocationInfo()) && mapping.getFragment2().equals(minStatementMapping.getFragment2())) ||
							(mapping.getFragment2().getLocationInfo().subsumes(minStatementMapping.getFragment2().getLocationInfo()) && mapping.getFragment1().equals(minStatementMapping.getFragment1()))
							)) {
						if(identicalCatchFinallyBlocksMap.get(mapping) == true && identicalCatchFinallyBlocksMap.get(minStatementMapping) == false) {
							return mapping;
						}
					}
				}
			}
		}
		return null;
	}

	private CompositeStatementObjectMapping outermostNestedUseCall(TreeSet<CompositeStatementObjectMapping> mappingSet) {
		//try-with-resources with multiple resources migrated to Kotlin nested resource.use {} calls
		//select the outermost use call, which corresponds to the first resource and has the same position as the try statement
		AbstractCodeFragment try1 = mappingSet.first().getFragment1();
		if(!(try1 instanceof TryStatementObject)) {
			return null;
		}
		int resources1 = 0;
		for(AbstractExpression expression : ((TryStatementObject)try1).getExpressions()) {
			if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT_RESOURCE)) {
				resources1++;
			}
		}
		if(resources1 < mappingSet.size()) {
			return null;
		}
		CompositeStatementObjectMapping outermost = null;
		for(CompositeStatementObjectMapping mapping : mappingSet) {
			AbstractCodeFragment fragment2 = mapping.getFragment2();
			boolean useCall2 = fragment2.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) && !(fragment2 instanceof TryStatementObject);
			if(!mapping.getFragment1().equals(try1) || !useCall2) {
				return null;
			}
			if(outermost == null || fragment2.getLocationInfo().subsumes(outermost.getFragment2().getLocationInfo())) {
				outermost = mapping;
			}
			else if(!outermost.getFragment2().getLocationInfo().subsumes(fragment2.getLocationInfo())) {
				return null;
			}
		}
		return outermost;
	}

	//the mapping of the composite matched by replacements, when the children of the composite are split among more than one composite matched only by their children,
	//i.e., a loop split into several loops, where for (auto& [id, x] : llvm::enumerate(xs)) {a; b; c;} -> for (auto& [i, x] : llvm::enumerate(xs)) {a;} for (id : ids) {b;} for (r : roots) {c;}
	private CompositeStatementObjectMapping headerMatchOfSplitBody(TreeSet<CompositeStatementObjectMapping> mappingSet, Set<CompositeStatementObjectMapping> childrenOnlyMappings) {
		if(childrenOnlyMappings.size() > 1) {
			for(CompositeStatementObjectMapping mapping : mappingSet) {
				if(!childrenOnlyMappings.contains(mapping)) {
					return mapping;
				}
			}
		}
		return mappingSet.first();
	}

	//the statements of one of the identical composites are mapped to the statements of another composite of the same type, differing only in literals, which has only statements of that composite mapped,
	//i.e., the bodies of if (bits & 0x4u) {handle_->Clear();} and if (bits & 0x4u) {uuid_.Clear();} when the first body is mapped to if (bits & 0x8u) {handle_->Clear();},
	//but not when the other composite has the statements of its own counterpart, i.e., return null; moved from if (!valid) {return null;} into a previous if (end) {skip(); return null;}
	private boolean childrenMappedInAnotherComposite(CompositeStatementObject comp1, CompositeStatementObject comp2) {
		CodeElementType type = comp1.getLocationInfo().getCodeElementType();
		for(AbstractCodeMapping mapping : mappings) {
			AbstractCodeFragment fragment1 = mapping.getFragment1();
			AbstractCodeFragment fragment2 = mapping.getFragment2();
			boolean inside1 = fragment1 != comp1 && comp1.getLocationInfo().subsumes(fragment1.getLocationInfo());
			boolean inside2 = fragment2 != comp2 && comp2.getLocationInfo().subsumes(fragment2.getLocationInfo());
			if(inside1 && !inside2) {
				CompositeStatementObject other2 = anotherComposite(fragment2, type, comp2);
				if(other2 != null && sameExceptLiterals(comp1, other2) && onlyStatementsOf(comp1, other2, true)) {
					return true;
				}
			}
			if(inside2 && !inside1) {
				CompositeStatementObject other1 = anotherComposite(fragment1, type, comp1);
				if(other1 != null && sameExceptLiterals(comp2, other1) && onlyStatementsOf(comp2, other1, false)) {
					return true;
				}
			}
		}
		return false;
	}

	//the composites differ only in their number, string and character literals, i.e., if (bits & 0x00000004u) and if (bits & 0x00000008u)
	private static boolean sameExceptLiterals(CompositeStatementObject composite, CompositeStatementObject other) {
		return LITERAL.matcher(composite.getString()).replaceAll("#").equals(LITERAL.matcher(other.getString()).replaceAll("#"));
	}

	private static final Pattern LITERAL = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|\\b0[xX][0-9a-fA-F]+[uUlL]*\\b|\\b\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?[uUlLfFdD]*\\b");

	//the closest composite of the type enclosing the fragment, if it is not the composite and does not enclose it
	private static CompositeStatementObject anotherComposite(AbstractCodeFragment fragment, CodeElementType type, CompositeStatementObject composite) {
		CompositeStatementObject parent = fragment.getParent();
		while(parent != null && !parent.getLocationInfo().getCodeElementType().equals(type)) {
			parent = parent.getParent();
		}
		return parent != null && parent != composite && !parent.getLocationInfo().subsumes(composite.getLocationInfo()) ? parent : null;
	}

	//all mapped statements within the other composite are mapped to statements within the composite, on the other side
	private boolean onlyStatementsOf(CompositeStatementObject composite, CompositeStatementObject other, boolean compositeInT1) {
		for(AbstractCodeMapping mapping : mappings) {
			AbstractCodeFragment inOther = compositeInT1 ? mapping.getFragment2() : mapping.getFragment1();
			AbstractCodeFragment counterpart = compositeInT1 ? mapping.getFragment1() : mapping.getFragment2();
			if(inOther != other && other.getLocationInfo().subsumes(inOther.getLocationInfo()) &&
					(counterpart == composite || !composite.getLocationInfo().subsumes(counterpart.getLocationInfo()))) {
				return false;
			}
		}
		return true;
	}

	//the unmatched leaf declares a variable referenced by a matched statement of the same block,
	//i.e., var metallicGlossMap = ...; in the block of pbr.MetallicFactor = (metallicGlossMap != null) ? 1.0 : ...; -> pbr.MetallicFactor = tempFactor; (cvr-sdk-unity f0a0c3a1)
	private boolean declaresVariableOfMappedLeaf(AbstractCodeFragment leaf, CompositeStatementObject statement, CompositeStatementObject otherStatement, boolean left) {
		if(leaf.getVariableDeclarations().size() != 1) {
			return false;
		}
		String name = leaf.getVariableDeclarations().get(0).getVariableName();
		//the variable declared by the other composite is moved in the body, i.e., for(id in ids) -> for(i in 0 until array.size()) { val id = array.keyAt(i) } (BaseRecyclerViewAdapterHelper dbe23d12)
		for(VariableDeclaration declaration : otherStatement.getVariableDeclarations()) {
			if(declaration.getVariableName().equals(name)) {
				return false;
			}
		}
		for(AbstractCodeFragment other : statement.getLeaves()) {
			if(!other.equals(leaf) && other.getParent() == leaf.getParent() && (left ? alreadyMatched1(other) : alreadyMatched2(other))) {
				for(LeafExpression variable : other.getVariables()) {
					if(variable.getString().equals(name)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean allLeavesWithinBodyMapped(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		CodeElementType type1 = statement1.getLocationInfo().getCodeElementType();
		CodeElementType type2 = statement2.getLocationInfo().getCodeElementType();
		//blocks of different kinds have the same body, i.e., unsafe { ... } -> { ... }
		if(type1.equals(type2) || (type1.isBlockWithBraces() && type2.isBlockWithBraces())) {
			int allLeaves1 = 0;
			int mappedLeaves1 = 0;
			for(AbstractCodeFragment leaf1 : statement1.getLeaves()) {
				if(alreadyMatched1(leaf1)) {
					mappedLeaves1++;
				}
				else if(declaresVariableOfMappedLeaf(leaf1, statement1, statement2, true)) {
					continue;
				}
				allLeaves1++;
			}
			
			int allLeaves2 = 0;
			int mappedLeaves2 = 0;
			for(AbstractCodeFragment leaf2 : statement2.getLeaves()) {
				if(alreadyMatched2(leaf2)) {
					mappedLeaves2++;
				}
				else if(declaresVariableOfMappedLeaf(leaf2, statement2, statement1, false)) {
					continue;
				}
				allLeaves2++;
			}
			return allLeaves1 == allLeaves2 && allLeaves1 > 0 && allLeaves1 == mappedLeaves1 && allLeaves2 > 0 && allLeaves2 == mappedLeaves2;
		}
		return false;
	}

	//the mapping of another unmatched identical leaf at the same depth to the candidate of the mapping with the strongest surrounding statements, if they are stronger than those of the mapping
	private LeafMapping strongerIdenticalLeafMapping(LeafMapping mapping, List<? extends AbstractCodeFragment> leaves1,
			Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic) {
		AbstractCodeFragment leaf1 = mapping.getFragment1();
		AbstractCodeFragment leaf2 = mapping.getFragment2();
		LeafMapping strongest = null;
		for(AbstractCodeFragment other1 : leaves1) {
			if(other1 != leaf1 && !alreadyMatched1(other1) && other1.getDepth() == leaf1.getDepth() && other1.getString().equals(leaf1.getString()) && compatibleCatchClauses(other1, leaf2)) {
				LeafMapping other = createLeafMapping(other1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
				if(other.compareSurroundingStatements(strongest != null ? strongest : mapping) < 0) {
					strongest = other;
				}
			}
		}
		return strongest;
	}

	//identical comments in the same branches, i.e., a comment of the then branch is not evidence for the else branch of the other statement
	private boolean identicalCommentsInBody(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		List<UMLComment> commentsWithinStatement1 = commentsWithinStatement(statement1, container1);
		List<UMLComment> commentsWithinStatement2 = commentsWithinStatement(statement2, container2);
		if(commentsWithinStatement1.isEmpty() || commentsWithinStatement1.size() != commentsWithinStatement2.size()) {
			return false;
		}
		for(int i=0; i<commentsWithinStatement1.size(); i++) {
			UMLComment comment1 = commentsWithinStatement1.get(i);
			UMLComment comment2 = commentsWithinStatement2.get(i);
			if(!comment1.getFullText().equals(comment2.getFullText()) || branch(statement1, comment1) != branch(statement2, comment2)) {
				return false;
			}
		}
		return true;
	}

	//the number of statements of the composite ending before the comment, i.e., 0 for a comment before or in the then branch, and 1 for a comment of the else branch
	private static int branch(CompositeStatementObject statement, UMLComment comment) {
		int branch = 0;
		for(AbstractStatement child : statement.getStatements()) {
			if(child.getLocationInfo().getEndOffset() <= comment.getLocationInfo().getStartOffset()) {
				branch++;
			}
		}
		return branch;
	}

	//the same name with and without qualification, i.e., LeakTraceElement.Type.STATIC_FIELD and STATIC_FIELD
	private static boolean equalOrQualified(String s1, String s2) {
		return s1.equals(s2) || s1.endsWith("." + s2) || s2.endsWith("." + s1);
	}

	private static String whenEntryExpressions(CompositeStatementObject entry, CodeElementType type) {
		return entry.getExpressions().stream().filter(e -> e.getLocationInfo().getCodeElementType().equals(type)).map(AbstractExpression::getString).collect(Collectors.joining(", "));
	}

	private CommentedOutStatements getCommentedOutStatements1() {
		if(commentedOutStatements1 == null) {
			commentedOutStatements1 = new CommentedOutStatements(container1, commentsWithoutSameText(container2.getComments(), container1.getComments()));
		}
		return commentedOutStatements1;
	}

	private CommentedOutStatements getCommentedOutStatements2() {
		if(commentedOutStatements2 == null) {
			commentedOutStatements2 = new CommentedOutStatements(container2, commentsWithoutSameText(container1.getComments(), container2.getComments()));
		}
		return commentedOutStatements2;
	}

	private StatementCopies getStatementCopies1() {
		if(statementCopies1 == null) {
			statementCopies1 = new StatementCopies(container1);
		}
		return statementCopies1;
	}

	private StatementCopies getStatementCopies2() {
		if(statementCopies2 == null) {
			statementCopies2 = new StatementCopies(container2);
		}
		return statementCopies2;
	}

	private boolean matchedElsewhere(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		return commentedOut(leaf1, leaf2) || (!leaf1.getString().equals(leaf2.getString()) &&
				(leftoverOfMatchedBlock(leaf1, leaf2, getStatementCopies1(), getStatementCopies2(), this::alreadyMatched1, this::alreadyMatched2) ||
				leftoverOfMatchedBlock(leaf2, leaf1, getStatementCopies2(), getStatementCopies1(), this::alreadyMatched2, this::alreadyMatched1)));
	}

	//the leaf is left over from a block with matched statements, and the other leaf is in an unmatched copy of a matched block, thus it is a copy of a matched statement,
	//i.e., start.add(Calendar.YEAR, 1); and the second while(days < 0) { ... start.add(Calendar.MONTH, 1); } (commons-lang 4f514d5e),
	//or the leaf itself is a copy of a matched statement, and the other leaf is nested in an unmatched block, i.e., styler.ColourTo(startLine + i - 1, SCE_MAKE_DEFAULT); (notepad-plus-plus e85c3541)
	private static boolean leftoverOfMatchedBlock(AbstractCodeFragment leaf, AbstractCodeFragment other, StatementCopies copies, StatementCopies otherCopies,
			Predicate<AbstractCodeFragment> alreadyMatched, Predicate<AbstractCodeFragment> alreadyMatchedOther) {
		CompositeStatementObject parent = leaf.getParent();
		CompositeStatementObject otherParent = other.getParent();
		if(parent == null || otherParent == null) {
			return false;
		}
		List<AbstractCodeFragment> copiesOfLeaf = otherCopies.leavesWithText(leaf.getString());
		List<CompositeStatementObject> copiesOfOtherParent = otherCopies.copiesOf(otherParent);
		if(copiesOfLeaf.isEmpty() && copiesOfOtherParent.isEmpty()) {
			return false;
		}
		List<AbstractCodeFragment> otherLeaves = otherCopies.leavesOf(otherParent);
		if(otherLeaves.size() < 2 || otherLeaves.stream().anyMatch(alreadyMatchedOther)) {
			return false;
		}
		CompositeStatementObject block = enclosingBlock(parent);
		CompositeStatementObject otherBlock = enclosingBlock(otherParent);
		if(block != null && otherBlock != null && copiesOfLeaf.stream().anyMatch(alreadyMatchedOther) &&
				copies.leavesOf(block).stream().anyMatch(alreadyMatched) && otherCopies.leavesOf(otherBlock).stream().noneMatch(alreadyMatchedOther)) {
			return true;
		}
		return copiesOfOtherParent.stream().anyMatch(copy -> otherCopies.leavesOf(copy).stream().allMatch(alreadyMatchedOther)) &&
				copies.leavesOf(parent).stream().anyMatch(alreadyMatched);
	}

	private static CompositeStatementObject enclosingBlock(CompositeStatementObject composite) {
		CompositeStatementObject parent = composite.getParent();
		while(parent != null && !parent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent = parent.getParent();
		}
		return parent;
	}

	private boolean commentedOut(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		return getCommentedOutStatements1().commentedOutInsteadOf(leaf1, leaf2) || getCommentedOutStatements2().commentedOutInsteadOf(leaf2, leaf1);
	}

	//the composites match by their replacements, or by their bodies when the body of statement1 did not move into a composite added in the counterpart of statement1
	private boolean replacementsOrBodyMatch(Set<Replacement> replacements, CompositeStatementObject statement1, CompositeStatementObject statement2, Map<String, String> parameterToArgumentMap,
			List<AbstractCodeFragment> allUnmatchedNodes1, List<AbstractCodeFragment> allUnmatchedNodes2, boolean isomorphic) throws RefactoringMinerTimedOutException {
		boolean match = replacements != null ?
				parentMapper == null || ((!allOperandsReplaced(statement1, statement2, replacements) || identicalLeafWithinBody(statement1, statement2)) &&
				(!variableReplacedWithNegatedVariable(statement1, statement2, replacements) || mappedStatementWithinBody(statement1, statement2))) :
				(identicalBody(statement1, statement2) || allLeavesWithinBodyMapped(statement1, statement2) || branchesMapped(statement1, statement2)) &&
				!enclosingStatement2MatchesCondition(statement1, statement2, parameterToArgumentMap, allUnmatchedNodes1, allUnmatchedNodes2, isomorphic);
		return match && !getCommentedOutStatements1().commentedOutWithin(statement1, statement2) && !getCommentedOutStatements2().commentedOutWithin(statement2, statement1);
	}

	//statement2 has the body of statement1, but not its condition, which matches the condition of the unmatched composite enclosing statement2,
	//i.e., if(!(d.isInfinite() || (d.doubleValue() == 0.0D && !allZeros))) { return d; } ->
	//if(!d.isInfinite() && !(d.doubleValue() == 0.0D && !allZeros)) { ... if(b.compareTo(BigDecimal.valueOf(d)) == 0) { return d; } } (commons-lang 8d6bc0ca NumberUtils.java)
	private boolean enclosingStatement2MatchesCondition(CompositeStatementObject statement1, CompositeStatementObject statement2, Map<String, String> parameterToArgumentMap,
			List<AbstractCodeFragment> allUnmatchedNodes1, List<AbstractCodeFragment> allUnmatchedNodes2, boolean isomorphic) throws RefactoringMinerTimedOutException {
		CompositeStatementObject parent2 = statement2.getParent();
		if(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent2 = parent2.getParent();
		}
		if(parent2 == null || alreadyMatched2(parent2) || !parent2.getLocationInfo().getCodeElementType().equals(statement1.getLocationInfo().getCodeElementType())) {
			return false;
		}
		ReplacementInfo replacementInfo = initializeReplacementInfo(statement1, parent2, allUnmatchedNodes1, allUnmatchedNodes2);
		//the conditions share their sub-conditions, unlike a condition replaced as a whole, i.e., if(NodeUtil.mayHaveSideEffects(cArg, compiler)) -> if(hasArgs) (Closure 175 FunctionInjector.java)
		return findReplacementsWithExactMatching(statement1, parent2, parameterToArgumentMap, replacementInfo, false, this, isomorphic) != null &&
				(replacementInfo.getReplacements(ReplacementType.CONDITIONAL).size() > 0 || replacementInfo.getReplacements(ReplacementType.INVERT_CONDITIONAL).size() > 0);
	}

	//the conditions of extracted or inlined code have only their operators in common, i.e., if(matching_mode_ == KeyMatchingMode::kLoose) ->
	//if(env.codegen_version() == context_.codegen_version()) (tensorflow a2393f49 tiered_cache.cc), unlike the renamed operands
	//in if(this.concast && this.observer) -> if(this.linkObservable && this.linkSubscription) (apollo-client 6aa6fd31)
	private static boolean allOperandsReplaced(CompositeStatementObject statement1, CompositeStatementObject statement2, Set<Replacement> replacements) {
		if(replacements.isEmpty() || statement1.getInfixOperators().isEmpty() || statement2.getInfixOperators().isEmpty() ||
				statement1.getExpressions().size() != 1 || statement2.getExpressions().size() != 1) {
			return false;
		}
		String condition1 = statement1.getExpressions().get(0).getString();
		String condition2 = statement2.getExpressions().get(0).getString();
		for(Replacement replacement : replacements) {
			if(!replacement.getType().changesExpressionKind()) {
				return false;
			}
			condition1 = condition1.replace(replacement.getBefore(), "");
			condition2 = condition2.replace(replacement.getAfter(), "");
		}
		return condition1.chars().noneMatch(Character::isLetterOrDigit) && condition2.chars().noneMatch(Character::isLetterOrDigit);
	}

	//the conditions of extracted or inlined code have nothing in common, i.e., if(longNameHeuristicMatch) -> if(!code) (GitToCampus 8bbdd23d calendarRouteLocation.ts)
	private static boolean variableReplacedWithNegatedVariable(CompositeStatementObject statement1, CompositeStatementObject statement2, Set<Replacement> replacements) {
		if(replacements.size() != 1 || statement1.getExpressions().size() != 1 || statement2.getExpressions().size() != 1) {
			return false;
		}
		Replacement replacement = replacements.iterator().next();
		if(!replacement.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_PREFIX_EXPRESSION)) {
			return false;
		}
		String condition1 = statement1.getExpressions().get(0).getString();
		String condition2 = statement2.getExpressions().get(0).getString();
		return (replacement.getBefore().equals(condition1) && replacement.getAfter().equals(condition2)) ||
				(replacement.getBefore().equals(condition2) && replacement.getAfter().equals(condition1));
	}

	private boolean mappedStatementWithinBody(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		for(AbstractCodeMapping mapping : mappings) {
			if(!mapping.getFragment1().equals(statement1) && !mapping.getFragment2().equals(statement2) &&
					statement1.getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) &&
					statement2.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private boolean identicalLeafWithinBody(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping instanceof LeafMapping && mapping.getFragment1().getString().equals(mapping.getFragment2().getString()) &&
					statement1.getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) &&
					statement2.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private boolean identicalBody(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			return false;
		}
		else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT)) {
			return false;
		}
		else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
			return false;
		}
		else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT)) {
			return false;
		}
		else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			return false;
		}
		else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
			return false;
		}
		else if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY) && statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY)) {
			//the body of an entry without a block is its expression, i.e., else -> INSTANCE
			String expression1 = whenEntryExpressions(statement1, CodeElementType.WHEN_ENTRY_EXPRESSION);
			String expression2 = whenEntryExpressions(statement2, CodeElementType.WHEN_ENTRY_EXPRESSION);
			if(!expression1.isEmpty() && !expression2.isEmpty() && !equalOrQualified(expression1, expression2) &&
					!equalOrQualified(whenEntryExpressions(statement1, CodeElementType.WHEN_ENTRY_CONDITION), whenEntryExpressions(statement2, CodeElementType.WHEN_ENTRY_CONDITION))) {
				return false;
			}
		}
		List<String> bodyStringRepresentation1 = statement1.bodyStringRepresentation();
		List<String> bodyStringRepresentation2 = statement2.bodyStringRepresentation();
		int size1 = bodyStringRepresentation1.size();
		int size2 = bodyStringRepresentation2.size();
		if(bodyStringRepresentation1.equals(bodyStringRepresentation2)) {
			return true;
		}
		else if(Math.abs(size1 - size2) <= size2/4.0 && bodyStringRepresentation1.containsAll(bodyStringRepresentation2)) {
			return true;
		}
		else if(Math.abs(size1 - size2) <= size1/4.0 && bodyStringRepresentation2.containsAll(bodyStringRepresentation1)) {
			return true;
		}
		else if(size1 == size2) {
			int identicalStatements = 0;
			for(int i=0; i<size1; i++) {
				if(bodyStringRepresentation1.get(i).equals(bodyStringRepresentation2.get(i))) {
					identicalStatements++;
				}
			}
			if(Math.abs(size1 - identicalStatements) <= size1/4.0) {
				return true;
			}
		}
		else {
			int identicalStatements = 0;
			if(size1 < size2) {
				for(int i=0; i<size1; i++) {
					if(bodyStringRepresentation2.contains(bodyStringRepresentation1.get(i))) {
						identicalStatements++;
					}
				}
			}
			else {
				for(int i=0; i<size2; i++) {
					if(bodyStringRepresentation1.contains(bodyStringRepresentation2.get(i))) {
						identicalStatements++;
					}
				}
			}
			int maxSize = Math.max(size1, size2);
			if(Math.abs(maxSize - identicalStatements) <= maxSize/4.0) {
				return true;
			}
		}
		if(!bodyStringRepresentation1.contains(statement2.getString()) && !bodyStringRepresentation2.contains(statement1.getString())) {
			List<String> commentsWithinStatement1 = extractCommentsWithinStatement(statement1, container1);
			List<String> commentsWithinStatement2 = extractCommentsWithinStatement(statement2, container2);
			if(commentsWithinStatement1.size() > 0 && commentsWithinStatement2.size() > 0) {
				int numberOfCommentsWithinStatement1 = commentsWithinStatement1.size();
				int numberOfCommentsWithinStatement2 = commentsWithinStatement2.size();
				Set<String> intersection = new LinkedHashSet<>(commentsWithinStatement1);
				intersection.retainAll(commentsWithinStatement2);
				commentsWithinStatement1.removeAll(intersection);
				commentsWithinStatement2.removeAll(intersection);
				if(intersection.size() > 0) {
					for(String comment1 : commentsWithinStatement1) {
						for(String comment2 : commentsWithinStatement2) {
							String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(comment1, comment2);
							String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(comment1, comment2);
							if(!commonPrefix.isBlank() && !commonSuffix.isBlank()) {
								if(commonPrefix.endsWith(" ") && commonSuffix.startsWith(" ")) {
									commonPrefix = commonPrefix.trim();
								}
								if(comment1.equals(commonPrefix + commonSuffix)) {
									intersection.add(comment1);
								}
								else if(comment2.equals(commonPrefix + commonSuffix)) {
									intersection.add(comment2);
								}
							}
						}
					}
				}
				if(intersection.size() == numberOfCommentsWithinStatement1 || intersection.size() == numberOfCommentsWithinStatement2) {
					return true;
				}
			}
		}
		return false;
	}

	public static List<String> extractCommentsWithinStatement(CompositeStatementObject statement, VariableDeclarationContainer container) {
		List<String> commentsWithinStatement = new ArrayList<>();
		for(UMLComment comment : commentsWithinStatement(statement, container)) {
			commentsWithinStatement.add(comment.getFullText());
		}
		return commentsWithinStatement;
	}

	private static List<UMLComment> commentsWithinStatement(CompositeStatementObject statement, VariableDeclarationContainer container) {
		List<UMLComment> comments1 = container.getComments();
		List<UMLComment> commentsWithinStatement1 = new ArrayList<>();
		for(UMLComment comment1 : comments1) {
			if(statement.getLocationInfo().subsumes(comment1.getLocationInfo())) {
				commentsWithinStatement1.add(comment1);
			}
		}
		if(statement.getTryContainer() != null && statement.getTryContainer().isPresent() && commentsWithinStatement1.isEmpty()) {
			TryStatementObject tryStatement = statement.getTryContainer().get();
			for(UMLComment comment1 : comments1) {
				if(tryStatement.getLocationInfo().subsumes(comment1.getLocationInfo())) {
					commentsWithinStatement1.add(comment1);
				}
			}
		}
		return commentsWithinStatement1;
	}

	public boolean alreadyMatched1(AbstractCodeFragment fragment) {
		if(fragment instanceof AbstractExpression && !fragment.isBlockTailExpression()) {
			for(AbstractCodeMapping mapping : mappings) {
				if(!(mapping instanceof CompositeStatementObjectMapping) &&
						!mapping.getFragment1().getLambdas().contains(((AbstractExpression) fragment).getLambdaOwner()) &&
						mapping.getFragment1().getLocationInfo().subsumes(fragment.getLocationInfo())) {
					List<LambdaExpressionObject> nestedLambdas = new ArrayList<>();
					if(mapping.getFragment1().getLambdas().size() == 1) {
						collectNestedLambdaExpressions(mapping.getFragment1().getLambdas().get(0), nestedLambdas);
					}
					if(!nestedLambdas.contains(((AbstractExpression) fragment).getLambdaOwner())) {
						return true;
					}
				}
			}
			return false;
		}
		if(fragment.getLANG().equals(Constants.KOTLIN) && this.lambdaBodyMapper && parentMapper != null && parentMapper.operationInvocation == null) {
			if(parentMapper.mappedFragmentsT1.contains(fragment))
				return true;
		}
		return mappedFragmentsT1.contains(fragment);
	}

	public boolean alreadyMatched2(AbstractCodeFragment fragment) {
		if(fragment instanceof AbstractExpression && !fragment.isBlockTailExpression()) {
			for(AbstractCodeMapping mapping : mappings) {
				if(!(mapping instanceof CompositeStatementObjectMapping) &&
						!mapping.getFragment2().getLambdas().contains(((AbstractExpression) fragment).getLambdaOwner()) &&
						mapping.getFragment2().getLocationInfo().subsumes(fragment.getLocationInfo())) {
					List<LambdaExpressionObject> nestedLambdas = new ArrayList<>();
					if(mapping.getFragment2().getLambdas().size() == 1) {
						collectNestedLambdaExpressions(mapping.getFragment2().getLambdas().get(0), nestedLambdas);
					}
					if(!nestedLambdas.contains(((AbstractExpression) fragment).getLambdaOwner())) {
						return true;
					}
				}
			}
			return false;
		}
		if(fragment.getLANG().equals(Constants.KOTLIN) && this.lambdaBodyMapper && parentMapper != null && parentMapper.operationInvocation == null) {
			if(parentMapper.mappedFragmentsT2.contains(fragment))
				return true;
		}
		return mappedFragmentsT2.contains(fragment);
	}

	private static int tryWithResourcesCount(List<CompositeStatementObject> innerNodes) {
		int tryWithResources = 0;
		for(CompositeStatementObject comp1 : innerNodes) {
			if(comp1 instanceof TryStatementObject) {
				if(comp1.getExpressions().size() > 0) {
					tryWithResources++;
				}
			}
		}
		return tryWithResources;
	}

	private double computeScore(CompositeStatementObject statement1, CompositeStatementObject statement2, Optional<ReplacementInfo> replacementInfo,
			List<UMLOperation> removedOperations, List<UMLOperation> addedOperations, boolean tryWithResourceMigration) {
		if(statement1 instanceof TryStatementObject && statement2 instanceof TryStatementObject) {
			return compositeChildMatchingScore((TryStatementObject)statement1, (TryStatementObject)statement2, replacementInfo, mappings, removedOperations, addedOperations, tryWithResourceMigration);
		}
		if(statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
				statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping.getFragment1() instanceof TryStatementObject && mapping.getFragment2() instanceof TryStatementObject) {
					TryStatementObject try1 = (TryStatementObject)mapping.getFragment1();
					TryStatementObject try2 = (TryStatementObject)mapping.getFragment2();
					if(try1.getCatchClauses().contains(statement1) && try2.getCatchClauses().contains(statement2)) {
						return compositeChildMatchingScore(statement1, statement2, replacementInfo, mappings, removedOperations, addedOperations);
					}
				}
			}
			if(LANG1.equals(Constants.CPP) && LANG2.equals(Constants.CPP) &&
					statement1.getParent().equals(container1.getBody().getCompositeStatement()) && statement2.getParent().equals(container2.getBody().getCompositeStatement())) {
				return compositeChildMatchingScore(statement1, statement2, replacementInfo, mappings, removedOperations, addedOperations);
			}
			return -1;
		}
		return compositeChildMatchingScore(statement1, statement2, replacementInfo, mappings, removedOperations, addedOperations);
	}

	//finds the statements mapped in the branches executed when the conditions of the if statements hold, ignoring their else branches
	private void checkIfBranches(CompositeStatementObjectMapping ifMapping, CompositeStatementObject if1, CompositeStatementObject if2) {
		if(isIfStatement(if1) && isIfStatement(if2) && if1.getStatements().size() > 0 && if2.getStatements().size() > 0) {
			boolean mapped = false;
			boolean mappedElsewhere1 = false;
			boolean mappedElsewhere2 = false;
			for(AbstractCodeMapping mapping : mappings) {
				boolean inside1 = insideIfBranch(mapping.getFragment1(), if1);
				boolean inside2 = insideIfBranch(mapping.getFragment2(), if2);
				if(inside1 && inside2) {
					mapped = true;
				}
				else if(inside1) {
					mappedElsewhere1 |= insideBranchOfAnotherIf(mapping.getFragment2(), if2);
				}
				else if(inside2) {
					mappedElsewhere2 |= insideBranchOfAnotherIf(mapping.getFragment1(), if1);
				}
			}
			ifMapping.setIfBranchesMapped(mapped, mappedElsewhere1, mappedElsewhere2);
		}
	}

	//the branches of an if are mapped to the branches of the if enclosing the other one, which is a new check without mapped statements, i.e., the if with the lookup in
	//if(embedding != null) { x = lookup(); } else { x = inputs; } -> if(use) { if(embedding == null) { throw e; } x = lookup(); } else { x = inputs; }
	private boolean branchesMappedToEnclosingIf(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		if(!isIfStatement(statement1) || !isIfStatement(statement2)) {
			return false;
		}
		boolean enclosing = false;
		for(CompositeStatementObject parent = statement2.getParent(); parent != null && !enclosing; parent = parent.getParent()) {
			enclosing = branchesMapped(statement1, parent);
		}
		for(CompositeStatementObject parent = statement1.getParent(); parent != null && !enclosing; parent = parent.getParent()) {
			enclosing = branchesMapped(parent, statement2);
		}
		return enclosing && mappings.stream().noneMatch(mapping -> isWithin(mapping, statement1, statement2));
	}

	//an entry of a when is mapped to an entry of the when enclosing the other one, which is a new when within an entry, i.e., match &item { Value::List => ..., _ => text(item) } ->
	//match value { Value::List => ..., _ => match kind { CellKind::ListItem => text(value), ... } } (nushell f196eaf8)
	private boolean entriesMappedToEnclosingWhen(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		if(!isWhenStatement(statement1) || !isWhenStatement(statement2)) {
			return false;
		}
		boolean enclosing = false;
		for(CompositeStatementObject parent = statement2.getParent(); parent != null && !enclosing; parent = parent.getParent()) {
			enclosing = whenEntryMapped(statement1, parent);
		}
		for(CompositeStatementObject parent = statement1.getParent(); parent != null && !enclosing; parent = parent.getParent()) {
			enclosing = whenEntryMapped(parent, statement2);
		}
		return enclosing && !whenEntryMapped(statement1, statement2);
	}

	private boolean whenEntryMapped(CompositeStatementObject when1, CompositeStatementObject when2) {
		return isWhenStatement(when1) && isWhenStatement(when2) && mappings.stream().anyMatch(mapping ->
				when1.getStatements().contains(mapping.getFragment1()) && when2.getStatements().contains(mapping.getFragment2()));
	}

	private static boolean isWhenStatement(CompositeStatementObject statement) {
		return statement.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_STATEMENT);
	}

	//the condition of an if matched only by its branches moved to a new if within them, i.e., the condition of the if with the lookup in
	//if(embedding != null) { x = lookup(); } else { x = inputs; } -> if(use) { if(embedding == null) { throw e; } x = lookup(); } else { x = inputs; }
	private void addMovedConditionMapping(CompositeStatementObjectMapping mapping, CompositeStatementObject statement1, CompositeStatementObject statement2) {
		if(!branchesMapped(statement1, statement2)) {
			return;
		}
		for(CompositeStatementObject nested2 : statement2.getInnerNodes()) {
			if(isIfStatement(nested2) && !nested2.equals(statement2) && !alreadyMatched2(nested2) && equalOrInvertedConditions(statement1, nested2, LANG1, LANG2)) {
				mapping.addSubExpressionMapping(new LeafMapping(statement1.getExpressions().get(0), nested2.getExpressions().get(0), container1, container2));
				return;
			}
		}
		for(CompositeStatementObject nested1 : statement1.getInnerNodes()) {
			if(isIfStatement(nested1) && !nested1.equals(statement1) && !alreadyMatched1(nested1) && equalOrInvertedConditions(nested1, statement2, LANG1, LANG2)) {
				mapping.addSubExpressionMapping(new LeafMapping(nested1.getExpressions().get(0), statement2.getExpressions().get(0), container1, container2));
				return;
			}
		}
	}

	//all statements of one if are mapped to the same branches of the other one, which can have more statements
	private boolean branchesMapped(CompositeStatementObject if1, CompositeStatementObject if2) {
		return isIfStatement(if1) && isIfStatement(if2) && if1.getStatements().size() == 2 && if2.getStatements().size() == 2 &&
				branchMapped(if1.getStatements().get(0), if2.getStatements().get(0)) && branchMapped(if1.getStatements().get(1), if2.getStatements().get(1)) &&
				mappings.stream().noneMatch(mapping -> nestedStatementEnclosesOther(mapping.getFragment1(), if1, mapping.getFragment2(), if2) ||
						nestedStatementEnclosesOther(mapping.getFragment2(), if2, mapping.getFragment1(), if1));
	}

	//a composite nested in one if became the one enclosing the other if, which is only a part of it, i.e., the inner if in
	//if(generic) { if(canWrite()) { x = y; write(x); } } -> if(canWrite()) { x = y; if(converter != null) { write(x); } } (spring-framework 7dd8dc62)
	private static boolean nestedStatementEnclosesOther(AbstractCodeFragment fragment, CompositeStatementObject ifStatement, AbstractCodeFragment otherFragment, CompositeStatementObject otherIf) {
		if(!ifStatement.getLocationInfo().subsumes(fragment.getLocationInfo()) || otherIf.getLocationInfo().subsumes(otherFragment.getLocationInfo())) {
			return false;
		}
		CompositeStatementObject parent = fragment.getParent();
		if(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent = parent.getParent();
		}
		CompositeStatementObject otherParent = otherFragment.getParent();
		if(parent == null || parent.equals(ifStatement) || otherParent == null) {
			return false;
		}
		//an else if is not enclosed by the branch before it
		return isIfStatement(otherParent) ? insideIfBranch(otherIf, otherParent) : otherParent.getLocationInfo().subsumes(otherIf.getLocationInfo());
	}

	private boolean branchMapped(AbstractStatement branch1, AbstractStatement branch2) {
		Set<AbstractCodeFragment> mapped1 = new LinkedHashSet<>();
		Set<AbstractCodeFragment> mapped2 = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : mappings) {
			if(isWithin(mapping, branch1, branch2)) {
				mapped1.add(mapping.getFragment1());
				mapped2.add(mapping.getFragment2());
			}
		}
		return !mapped1.isEmpty() && (mapped1.containsAll(branch1.getLeaves()) || mapped2.containsAll(branch2.getLeaves()));
	}

	private static boolean isWithin(AbstractCodeMapping mapping, AbstractStatement statement1, AbstractStatement statement2) {
		return statement1.getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) && statement2.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo());
	}

	private static boolean isIfStatement(CompositeStatementObject composite) {
		return composite.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT);
	}

	private static boolean insideIfBranch(AbstractCodeFragment fragment, CompositeStatementObject ifStatement) {
		return ifStatement.getStatements().get(0).getLocationInfo().subsumes(fragment.getLocationInfo());
	}

	private static boolean insideBranchOfAnotherIf(AbstractCodeFragment fragment, CompositeStatementObject ifStatement) {
		CompositeStatementObject parent = fragment.getParent();
		while(parent != null && !isIfStatement(parent)) {
			parent = parent.getParent();
		}
		return parent != null && !parent.equals(ifStatement) && insideIfBranch(fragment, parent);
	}

	//one of the composites encloses a mapped composite, while the other one is nested in the match of that composite
	private boolean contradictsMappedComposite(CompositeStatementObject statement1, CompositeStatementObject statement2) {
		for(AbstractCodeMapping mapping : mappings) {
			AbstractCodeFragment fragment1 = mapping.getFragment1();
			AbstractCodeFragment fragment2 = mapping.getFragment2();
			if(mapping instanceof CompositeStatementObjectMapping && !fragment1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
					(encloses(statement1, fragment1) && encloses(fragment2, statement2) || encloses(fragment1, statement1) && encloses(statement2, fragment2))) {
				return true;
			}
		}
		return false;
	}

	private static boolean encloses(AbstractCodeFragment outer, AbstractCodeFragment inner) {
		return !outer.equals(inner) && outer.getLocationInfo().subsumes(inner.getLocationInfo());
	}

	private CompositeStatementObjectMapping createCompositeMapping(CompositeStatementObject statement1,
			CompositeStatementObject statement2, Map<String, String> parameterToArgumentMap, double score) {
		VariableDeclarationContainer container1 = codeFragmentOperationMap1.containsKey(statement1) ? codeFragmentOperationMap1.get(statement1) : this.container1;
		VariableDeclarationContainer container2 = codeFragmentOperationMap2.containsKey(statement2) ? codeFragmentOperationMap2.get(statement2) : this.container2;
		CompositeStatementObjectMapping mapping = new CompositeStatementObjectMapping(statement1, statement2, container1, container2, score, identicalCommentsInBody(statement1, statement2));
		mapping.setArgumentization(argumentization);
		checkIfBranches(mapping, statement1, statement2);
		mapping.setContradictsMappedComposite(contradictsMappedComposite(statement1, statement2));
		if(ifBecomingElseIf(mapping)) {
			ifBecomingElseIf.add(mapping);
		}
		if(ifAddingElseIf(mapping)) {
			ifAddingElseIf.add(mapping);
		}
		for(String key : parameterToArgumentMap.keySet()) {
			String value = parameterToArgumentMap.get(key);
			if(!ReplacementUtil.contains(statement1.getString(), value)) {
				//the variable behind the reference, i.e., dequeued.push(x) -> dst.push(x) with the argument &mut dequeued
				value = LANG1.referencedValue(value);
			}
			if(!key.equals(value) && ReplacementUtil.contains(statement2.getString(), key) && ReplacementUtil.contains(statement1.getString(), value)) {
				mapping.addReplacement(new Replacement(value, key, ReplacementType.VARIABLE_NAME));
			}
		}
		return mapping;
	}

	private boolean isomorphicCompositeStructure(List<CompositeStatementObject> innerNodes1, List<CompositeStatementObject> innerNodes2) {
		if(innerNodes1.size() == innerNodes2.size()) {
			for(int i=0; i<innerNodes1.size(); i++) {
				CompositeStatementObject comp1 = innerNodes1.get(i);
				CompositeStatementObject comp2 = innerNodes2.get(i);
				if(!sameCodeElementType(comp1, comp2)) {
					return false;
				}
			}
			return true;
		}
		else if(innerNodes1.size() < innerNodes2.size()) {
			if(innerNodes1.isEmpty() && !innerNodes2.isEmpty()) {
				return false;
			}
			for(int i=0; i<innerNodes1.size(); i++) {
				CompositeStatementObject comp1 = innerNodes1.get(i);
				CompositeStatementObject comp2 = innerNodes2.get(i);
				if(!identical(comp1, comp2)) {
					return false;
				}
			}
			return true;
		}
		else if(innerNodes1.size() > innerNodes2.size()) {
			if(innerNodes2.isEmpty() && !innerNodes1.isEmpty()) {
				return false;
			}
			for(int i=0; i<innerNodes2.size(); i++) {
				CompositeStatementObject comp1 = innerNodes1.get(i);
				CompositeStatementObject comp2 = innerNodes2.get(i);
				if(!identical(comp1, comp2)) {
					return false;
				}
			}
			return true;
		}
		return false;
	}

	private boolean sameCodeElementType(CompositeStatementObject comp1, CompositeStatementObject comp2) {
		if(comp1.getCodeElementName().equals(comp2.getCodeElementName())) {
			CompositeStatementObject parent1 = comp1.getParent();
			CompositeStatementObject parent2 = comp2.getParent();
			if(parent1 == null && parent2 != null) {
				return false;
			}
			else if(parent1 != null && parent2 == null) {
				return false;
			}
			else if(parent1 != null && parent2 != null) {
				if(!parent1.getCodeElementName().equals(parent2.getCodeElementName())) {
					return false;
				}
			}
			return true;
		}
		else {
			return false;
		}
	}

	private boolean identical(CompositeStatementObject comp1, CompositeStatementObject comp2) {
		boolean identical = comp1.getString().equals(comp2.getString());
		if(identical) {
			return true;
		}
		else if(comp1.getCodeElementName().equals(comp2.getCodeElementName())) {
			CompositeStatementObject parent1 = comp1.getParent();
			CompositeStatementObject parent2 = comp2.getParent();
			if(parent1 == null && parent2 != null) {
				return false;
			}
			else if(parent1 != null && parent2 == null) {
				return false;
			}
			else if(parent1 != null && parent2 != null) {
				if(parent1.getParent() == null && parent2.getParent() == null) {
					return false;
				}
				if(parent1.getParent() == null && parent2.getParent() != null) {
					return false;
				}
				if(parent1.getParent() != null && parent2.getParent() == null) {
					return false;
				}
				if(!parent1.getCodeElementName().equals(parent2.getCodeElementName())) {
					return false;
				}
			}
			return true;
		}
		else {
			return false;
		}
	}

	protected void processLeaves(List<? extends AbstractCodeFragment> leaves1, List<? extends AbstractCodeFragment> leaves2,
			Map<String, String> parameterToArgumentMap, boolean isomorphic) throws RefactoringMinerTimedOutException {
		List<TreeSet<LeafMapping>> postponedMappingSets = new ArrayList<TreeSet<LeafMapping>>();
		boolean leaves1LessThanLeaves2UnderComposites = true;
		int assertions1 = 0;
		int assertions2 = 0;
		if(leaves1.size() == leaves2.size() && !isomorphic) {
			Set<AbstractCodeFragment> leaves1NestedDirectlyUnderMethodBody = new LinkedHashSet<AbstractCodeFragment>();
			for(AbstractCodeFragment leaf1 : leaves1) {
				if(leaf1.getParent() != null && leaf1.getParent().getParent() == null) {
					leaves1NestedDirectlyUnderMethodBody.add(leaf1);
				}
			}
			Set<AbstractCodeFragment> leaves2NestedDirectlyUnderMethodBody = new LinkedHashSet<AbstractCodeFragment>();
			for(AbstractCodeFragment leaf2 : leaves2) {
				if(leaf2.getParent() != null && leaf2.getParent().getParent() == null) {
					leaves2NestedDirectlyUnderMethodBody.add(leaf2);
				}
			}
			int leaves1WithoutDirectlyNestedUnderMethodBody = leaves1.size() - leaves1NestedDirectlyUnderMethodBody.size();
			int leaves2WithoutDirectlyNestedUnderMethodBody = leaves2.size() - leaves2NestedDirectlyUnderMethodBody.size();
			leaves1LessThanLeaves2UnderComposites = leaves1WithoutDirectlyNestedUnderMethodBody <= leaves2WithoutDirectlyNestedUnderMethodBody;
		}
		else if(isomorphic && (container1.hasTestAnnotation() || container1.getName().startsWith("test")) && (container2.hasTestAnnotation() || container2.getName().startsWith("test"))) {
			for(AbstractCodeFragment leaf1 : leaves1) {
				if(leaf1.getParent() != null && leaf1.getParent().getParent() == null && leaf1.getString().startsWith("assert")) {
					assertions1++;
				}
			}
			for(AbstractCodeFragment leaf2 : leaves2) {
				if(leaf2.getParent() != null && leaf2.getParent().getParent() == null && leaf2.getString().startsWith("assert")) {
					assertions2++;
				}
			}
		}
		boolean leaves1LessThanLeaves2 = leaves1.size() <= leaves2.size() && leaves1LessThanLeaves2UnderComposites;
		boolean equalNumberOfAssertions = assertions1 == assertions2 && assertions1 > 0;
		if(leaves1LessThanLeaves2) {
			//exact string+depth matching - leaf nodes
			if(isomorphic) {
				Set<AbstractCodeFragment> matchedIdenticalLeaves1 = new LinkedHashSet<>();
				for(ListIterator<? extends AbstractCodeFragment> leafIterator1 = leaves1.listIterator(); leafIterator1.hasNext();) {
					AbstractCodeFragment leaf1 = leafIterator1.next();
					if(!alreadyMatched1(leaf1)) {
						List<AbstractCodeFragment> matchingLeaves1 = new ArrayList<>();
						Set<AbstractCodeFragment> parents1 = new HashSet<>();
						for(AbstractCodeFragment l1 : leaves1) {
							if(l1.getString().equals(leaf1.getString())) {
								matchingLeaves1.add(l1);
								parents1.add(l1.getParent());
							}
						}
						List<AbstractCodeFragment> matchingLeaves2 = new ArrayList<>();
						Set<AbstractCodeFragment> parents2 = new HashSet<>();
						for(AbstractCodeFragment l2 : leaves2) {
							if(l2.getString().equals(leaf1.getString())) {
								matchingLeaves2.add(l2);
								parents2.add(l2.getParent());
							}
						}
						boolean allMatchingLeaves1InMethodScope = parents1.size() == 1 && parents1.iterator().next() != null && parents1.iterator().next().getParent() == null;
						boolean allMatchingLeaves2InMethodScope = parents2.size() == 1 && parents2.iterator().next() != null && parents2.iterator().next().getParent() == null;
						if(matchingLeaves1.size() > matchingLeaves2.size() && matchingLeaves2.size() > 0 && !allMatchingLeaves1InMethodScope && !allMatchingLeaves2InMethodScope) {
							processLeaves(matchingLeaves1, matchingLeaves2, parameterToArgumentMap, isomorphic);
							continue;
						}
						TreeSet<LeafMapping> mappingSet = new TreeSet<LeafMapping>();
						int matchCount = 0;
						for(ListIterator<? extends AbstractCodeFragment> leafIterator2 = leaves2.listIterator(); leafIterator2.hasNext();) {
							AbstractCodeFragment leaf2 = leafIterator2.next();
							if(!alreadyMatched2(leaf2)) {
								String argumentizedString1 = preprocessInput1(leaf1, leaf2);
								String argumentizedString2 = preprocessInput2(leaf1, leaf2);
								if(leaf1.getString().equals(leaf2.getString()) || argumentizedString1.equals(argumentizedString2)) {
									matchCount++;
									if(leaf1.getDepth() == leaf2.getDepth() && compatibleCatchClauses(leaf1, leaf2)) {
										LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
										mappingSet.add(mapping);
									}
								}
								else if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT)) {
									matchCount = handleTypeScript(leaf1, leaf2, mappingSet, parameterToArgumentMap, equalNumberOfAssertions, isomorphic, matchCount);
								}
								else {
									LeafMapping mapping = sameStatementInKotlin(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
									if(mapping != null) {
										matchCount++;
										if(leaf1.getDepth() == leaf2.getDepth() && compatibleCatchClauses(leaf1, leaf2)) {
											mappingSet.add(mapping);
										}
									}
								}
							}
						}
						if(parentMapper != null && !this.lambdaBodyMapper && matchCount > 1) {
							Pair<CompositeStatementObject, CompositeStatementObject> switchParentEntry = multipleMappingsUnderTheSameSwitch(mappingSet);
							boolean identicalSwitch = false;
							if(switchParentEntry != null) {
								identicalSwitch = switchParentEntry.getLeft().stringRepresentation().equals(switchParentEntry.getRight().stringRepresentation());
							}
							if(!identicalSwitch) {
								continue;
							}
						}
						if(equalNumberOfAssertions && leaf1.isAssertCall() && mappingSet.size() > 0) {
							LeafMapping minStatementMapping = mappingSet.first();
							int index1 = leaves1.indexOf(minStatementMapping.getFragment1());
							int index2 = leaves2.indexOf(minStatementMapping.getFragment2());
							if(index1 != index2) {
								continue;
							}
						}
						if(!mappingSet.isEmpty()) {
							Pair<CompositeStatementObject, CompositeStatementObject> switchParentEntry = null;
							if((switchParentEntry = multipleMappingsUnderTheSameSwitch(mappingSet)) != null) {
								LeafMapping bestMapping = findBestMappingBasedOnMappedSwitchCases(switchParentEntry, mappingSet);
								addToMappings(bestMapping, mappingSet);
								leaves2.remove(bestMapping.getFragment2());
								leafIterator1.remove();
							}
							else {
								//an identical leaf with stronger surrounding statements for the same candidate takes it first,
								//i.e., a later identical leaf with identical previous and next statements, and the leaf continues with its next candidate
								LeafMapping minStatementMapping = mappingSet.first();
								LeafMapping strongerMapping;
								while((strongerMapping = strongerIdenticalLeafMapping(minStatementMapping, leaves1, parameterToArgumentMap, equalNumberOfAssertions, isomorphic)) != null) {
									addMapping(strongerMapping);
									processAnonymousClassDeclarationsInIdenticalStatements(strongerMapping);
									leaves2.remove(strongerMapping.getFragment2());
									matchedIdenticalLeaves1.add(strongerMapping.getFragment1());
									AbstractCodeFragment taken2 = strongerMapping.getFragment2();
									mappingSet.removeIf(m -> m.getFragment2() == taken2);
									minStatementMapping = mappingSet.isEmpty() ? null : mappingSet.first();
									if(minStatementMapping == null) {
										break;
									}
								}
								if(minStatementMapping != null) {
									addMapping(minStatementMapping);
									processAnonymousClassDeclarationsInIdenticalStatements(minStatementMapping);
									leaves2.remove(minStatementMapping.getFragment2());
									leafIterator1.remove();
								}
							}
						}
					}
				}
				leaves1.removeAll(matchedIdenticalLeaves1);
			}
			AbstractCodeMapping parentMapping = null;
			if(parentMapper != null && operationInvocation != null) {
				parentMapping = findParentMappingContainingOperationInvocation();
			}
			//exact string matching - leaf nodes - finds moves to another level
			for(AbstractCodeFragment leaf1 : statementsInMatchingOrder(leaves1, leaves2)) {
				if(!alreadyMatched1(leaf1)) {
					List<AbstractCodeFragment> matchingLeaves1 = new ArrayList<>();
					Set<AbstractCodeFragment> parents1 = new HashSet<>();
					for(AbstractCodeFragment l1 : leaves1) {
						if(l1.getString().equals(leaf1.getString())) {
							matchingLeaves1.add(l1);
							parents1.add(l1.getParent());
						}
					}
					List<AbstractCodeFragment> matchingLeaves2 = new ArrayList<>();
					Set<AbstractCodeFragment> parents2 = new HashSet<>();
					for(AbstractCodeFragment l2 : leaves2) {
						if(l2.getString().equals(leaf1.getString())) {
							matchingLeaves2.add(l2);
							parents2.add(l2.getParent());
						}
					}
					boolean foundInExtractedStatements = false;
					for(Set<AbstractCodeFragment> set : extractedStatements.values()) {
						if(set.contains(leaf1)) {
							foundInExtractedStatements = true;
							break;
						}
					}
					if(foundInExtractedStatements && !leaf1.isKeyword()) {
						continue;
					}
					boolean allMatchingLeaves1InMethodScope = parents1.size() == 1 && parents1.iterator().next() != null && parents1.iterator().next().getParent() == null;
					boolean allMatchingLeaves2InMethodScope = parents2.size() == 1 && parents2.iterator().next() != null && parents2.iterator().next().getParent() == null;
					if(matchingLeaves1.size() > matchingLeaves2.size() && matchingLeaves2.size() > 0 && !allMatchingLeaves1InMethodScope && !allMatchingLeaves2InMethodScope) {
						processLeaves(matchingLeaves1, matchingLeaves2, parameterToArgumentMap, isomorphic);
						boolean alreadyRemoved = false;
						for(AbstractCodeMapping mapping : this.mappings) {
							leaves2.remove(mapping.getFragment2());
							if(mapping.getFragment1().equals(leaf1) && !alreadyRemoved) {
								leaves1.remove(leaf1);
								alreadyRemoved = true;
							}
						}
						continue;
					}
					TreeSet<LeafMapping> mappingSet = initializeMappingSet(parentMapping);
					for(ListIterator<? extends AbstractCodeFragment> leafIterator2 = leaves2.listIterator(); leafIterator2.hasNext();) {
						AbstractCodeFragment leaf2 = leafIterator2.next();
						if((mappingSet.size() == 1 || mappings.size() == 1) && parentMapper != null && operationInvocation != null && this.callsToExtractedMethod > matchingLeaves1.size() && matchingLeaves1.size() > 0) {
							//find previous and next mapping in parentMapper
							AbstractCodeMapping mappingBefore = null;
							AbstractCodeMapping mappingAfter = null;
							AbstractCodeMapping first = mappings.size() == 1 ? mappings.iterator().next() : mappingSet.iterator().next();
							for(AbstractCodeMapping pMapping : parentMapper.mappings) {
								if(pMapping.getFragment1().getLocationInfo().getStartLine() <= first.getFragment1().getLocationInfo().getStartLine()) {
									mappingBefore = pMapping;
								}
								else if(pMapping.getFragment1().getLocationInfo().getStartLine() >= first.getFragment1().getLocationInfo().getStartLine()) {
									mappingAfter = pMapping;
									break;
								}
							}
							if(mappingBefore != null && mappingAfter != null) {
								int inBetween = 0;
								for(AbstractCodeFragment leafX1 : matchingLeaves1) {
									if(!leafX1.equals(leaf1)) {
										if(leafX1.getLocationInfo().getStartLine() >= mappingBefore.getFragment1().getLocationInfo().getStartLine() &&
												leafX1.getLocationInfo().getStartLine() <= mappingAfter.getFragment1().getLocationInfo().getStartLine()) {
											inBetween++;
										}
									}
								}
								if(inBetween == 0) {
									continue;
								}
							}
						}
						if(!alreadyMatched2(leaf2)) {
							String argumentizedString1 = preprocessInput1(leaf1, leaf2);
							String argumentizedString2 = preprocessInput2(leaf1, leaf2);
							if((leaf1.getString().equals(leaf2.getString()) || match(argumentizedString1, argumentizedString2)) && !withinScopeOfLaterCall(leaf1, leaf2, parentMapping)) {
								LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
								mappingSet.add(mapping);
							}
							else {
								LeafMapping mapping = sameStatementInKotlin(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
								if(mapping != null && !withinScopeOfLaterCall(leaf1, leaf2, parentMapping)) {
									mappingSet.add(mapping);
								}
							}
						}
					}
					if(equalNumberOfAssertions && leaf1.isAssertCall() && mappingSet.size() > 0) {
						LeafMapping minStatementMapping = mappingSet.first();
						int index1 = leaves1.indexOf(minStatementMapping.getFragment1());
						int index2 = leaves2.indexOf(minStatementMapping.getFragment2());
						if(index1 != index2) {
							continue;
						}
					}
					if(!mappingSet.isEmpty()) {
						boolean codeUnderIfMovedUnderElse = false;
						if(!leaf1.isKeyword()) {
							codeUnderIfMovedUnderElse = codeUnderIfMovedUnderElse(mappingSet);
						}
						boolean identicalPreviousAndNextStatement = mappingSet.first().hasDistinguishingSurroundingStatements();
						if(mappingSet.size() > 1 && (parentMapper != null || codeUnderIfMovedUnderElse) && mappings.size() > 1 && !identicalPreviousAndNextStatement) {
							LeafMapping bestMapping = parentMapper != null ? mappingSet.first() : firstWithoutBetterIdenticalMatch(mappingSet, true, leaves1, leaves2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
							if(bestMapping != null) {
								addMapping(bestMapping);
								processAnonymousClassDeclarationsInIdenticalStatements(bestMapping);
								leaves2.remove(bestMapping.getFragment2());
								leaves1.remove(leaf1);
							}
						}
						else {
							Set<AbstractCodeMapping> movedInIfElseBranch = movedInIfElseIfBranch(mappingSet);
							if(movedInIfElseBranch.size() > 1 && multiMappingCondition(matchingLeaves1, matchingLeaves2)) {
								for(AbstractCodeMapping mapping : movedInIfElseBranch) {
									addToMappings((LeafMapping) mapping, mappingSet);
									leaves2.remove(mapping.getFragment2());
								}
								leaves1.remove(leaf1);
								checkForMatchingSplitVariableDeclaration(leaf1, leaves2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
							}
							else {
								Pair<CompositeStatementObject, CompositeStatementObject> switchParentEntry = null;
								if((switchParentEntry = multipleMappingsUnderTheSameSwitch(mappingSet)) != null) {
									LeafMapping bestMapping = findBestMappingBasedOnMappedSwitchCases(switchParentEntry, mappingSet);
									addToMappings(bestMapping, mappingSet);
									leaves2.remove(bestMapping.getFragment2());
									leaves1.remove(leaf1);
								}
								else {
									LeafMapping minStatementMapping = firstWithoutBetterIdenticalMatch(mappingSet, true, leaves1, leaves2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
									if(minStatementMapping != null) {
										addMapping(minStatementMapping);
										processAnonymousClassDeclarationsInIdenticalStatements(minStatementMapping);
										leaves2.remove(minStatementMapping.getFragment2());
										leaves1.remove(leaf1);
									}
								}
							}
						}
					}
				}
			}
			
			boolean allIdenticalStatementsHaveSameIndex = false;
			boolean swappedVariableDeclarations = false;
			if(leaves1.size() == leaves2.size() && isomorphic) {
				int nonComposite = 0;
				int count = 0;
				int mappingsDirectlyNestedUnderMethodBody = 0;
				for(AbstractCodeMapping mapping : mappings) {
					if(!(mapping instanceof CompositeStatementObjectMapping)) {
						nonComposite++;
						AbstractCodeFragment f1 = mapping.getFragment1();
						AbstractCodeFragment f2 = mapping.getFragment2();
						if(f1.getIndex() == f2.getIndex()) {
							count++;
							if(nestedDirectlyUnderMethodBody(mapping)) {
								mappingsDirectlyNestedUnderMethodBody++;
							}
						}
					}
				}
				if(count == nonComposite && mappingsDirectlyNestedUnderMethodBody == nonComposite && count > 1) {
					List<String> declarationNames1 = new ArrayList<>();
					for(AbstractCodeFragment leaf1 : leaves1) {
						if(leaf1.getVariableDeclarations().size() > 0) {
							declarationNames1.add(leaf1.getVariableDeclarations().get(0).getVariableName());
						}
					}
					List<String> declarationNames2 = new ArrayList<>();
					for(AbstractCodeFragment leaf2 : leaves2) {
						if(leaf2.getVariableDeclarations().size() > 0) {
							declarationNames2.add(leaf2.getVariableDeclarations().get(0).getVariableName());
						}
					}
					if(declarationNames1.size() > 0 && declarationNames1.containsAll(declarationNames2) && declarationNames2.containsAll(declarationNames1) && !declarationNames1.equals(declarationNames2)) {
						swappedVariableDeclarations = true;
					}
					if(!swappedVariableDeclarations)
						allIdenticalStatementsHaveSameIndex = true;
				}
			}
			AbstractCodeMapping startMapping = null;
			AbstractCodeMapping endMapping = null;
			Set<VariableDeclaration> referencedVariableDeclarations1 = new LinkedHashSet<>();
			Set<VariableDeclaration> referencedVariableDeclarations2 = new LinkedHashSet<>();
			if(parentMapper != null) {
				if(this.mappings.size() > 1) {
					for(AbstractCodeMapping mapping : this.mappings) {
						if(startMapping == null) {
							startMapping = mapping;
						}
						else if(mapping.getFragment1().getLocationInfo().getStartLine() < startMapping.getFragment1().getLocationInfo().getStartLine() &&
								mapping.getFragment2().getLocationInfo().getStartLine() < startMapping.getFragment2().getLocationInfo().getStartLine()) {
							startMapping = mapping;
						}
						if(endMapping == null) {
							endMapping = mapping;
						}
						else if(mapping.getFragment1().getLocationInfo().getStartLine() > endMapping.getFragment1().getLocationInfo().getStartLine() &&
								mapping.getFragment2().getLocationInfo().getStartLine() > endMapping.getFragment2().getLocationInfo().getStartLine()) {
							endMapping = mapping;
						}
					}
				}
				if(startMapping != null && endMapping != null && startMapping.equals(endMapping)) {
					List<VariableDeclaration> variableDeclarationsInScope1 = container1.getVariableDeclarationsInScope(startMapping.getFragment1().getLocationInfo());
					for(LeafExpression variable : startMapping.getFragment1().getVariables()) {
						for(VariableDeclaration variableDeclaration : variableDeclarationsInScope1) {
							if(variable.getString().equals(variableDeclaration.getVariableName())) {
								referencedVariableDeclarations1.add(variableDeclaration);
							}
						}
					}
					List<VariableDeclaration> variableDeclarationsInScope2 = container2.getVariableDeclarationsInScope(startMapping.getFragment2().getLocationInfo());
					for(LeafExpression variable : startMapping.getFragment2().getVariables()) {
						for(VariableDeclaration variableDeclaration : variableDeclarationsInScope2) {
							if(variable.getString().equals(variableDeclaration.getVariableName())) {
								referencedVariableDeclarations2.add(variableDeclaration);
							}
						}
					}
				}
				if(this.mappings.isEmpty() && operationInvocation != null && parentMapping == null) {
					AbstractCodeFragment statementContainingOperationInvocation = null;
					for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
						if(mapping instanceof LeafMapping) {
							if(mapping.getFragment1().getLocationInfo().subsumes(operationInvocation.getLocationInfo())) {
								statementContainingOperationInvocation = mapping.getFragment1();
							}
						}
						if(statementContainingOperationInvocation != null && mapping.getFragment1().equals(statementContainingOperationInvocation)) {
							startMapping = mapping;
							endMapping = mapping;
							break;
						}
					}
				}
			}
			// exact matching with variable renames
			FailedCallComparisons failedComparisons = new FailedCallComparisons(parameterToArgumentMap);
			Map<AbstractCodeFragment, TreeSet<LeafMapping>> mappingSetsOfOutmatchedLeaves1 = new LinkedHashMap<>();
			Set<AbstractCodeFragment> leaves1ToBeRemoved = new LinkedHashSet<>();
			Set<AbstractCodeFragment> leaves2ToBeRemoved = new LinkedHashSet<>();
			for(ListIterator<? extends AbstractCodeFragment> leafIterator1 = leaves1.listIterator(); leafIterator1.hasNext();) {
				AbstractCodeFragment leaf1 = leafIterator1.next();
				if(!alreadyMatched1(leaf1)) {
					List<AbstractCodeFragment> matchingLeaves1 = new ArrayList<>();
					if(mappings.size() == 1) {
						for(AbstractCodeFragment l1 : leaves1) {
							if(l1.getString().equals(mappings.iterator().next().getFragment2().getString())) {
								matchingLeaves1.add(l1);
							}
						}
					}
					if(matchingLeaves1.size() > 0 && skipCurrentIteration(matchingLeaves1)) {
						continue;
					}
					TreeSet<LeafMapping> mappingSet = initializeMappingSet(parentMapping);
					for(ListIterator<? extends AbstractCodeFragment> leafIterator2 = leaves2.listIterator(); leafIterator2.hasNext();) {
						AbstractCodeFragment leaf2 = leafIterator2.next();
						if(!alreadyMatched2(leaf2) && equalCatchClauseExceptionTypes(leaf1, leaf2) && !matchedElsewhere(leaf1, leaf2) && !failedComparisons.contains(leaf1, leaf2)) {
							int mappingsBefore = mappings.size();
							int refactoringsBefore = refactorings.size();
							ReplacementInfo replacementInfo = initializeReplacementInfo(leaf1, leaf2, leaves1, leaves2);
							Set<Replacement> replacements = findReplacementsWithExactMatching(leaf1, leaf2, parameterToArgumentMap, replacementInfo, equalNumberOfAssertions, this, isomorphic);
							if (replacements != null) {
								LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
								if(leaf1.getVariableDeclarations().size() > 0 && leaf2.getVariableDeclarations().size() > 0 && swappedVariableDeclarations) {
									mapping.setSwappedVariableDeclaration(true);
								}
								mapping.addReplacements(replacements);
								mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
								mapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
								extractInlineVariableAnalysis(leaves1, leaves2, leaf1, leaf2, mapping, replacementInfo);
								mappingSet.add(mapping);
								if(allIdenticalStatementsHaveSameIndex && leaf1.getDepth() == leaf2.getDepth()) {
									break;
								}
							}
							else {
								failedComparisons.add(leaf1, leaf2);
								//removed any nested mappings
								List<AbstractCodeMapping> orderedMappings = new ArrayList<AbstractCodeMapping>(mappings);
								for(int i=orderedMappings.size()-1; i>=0 && i>=mappingsBefore; i--) {
									AbstractCodeMapping m = orderedMappings.get(i);
									if(leaf1.getLocationInfo().subsumes(m.getFragment1().getLocationInfo()) && leaf2.getLocationInfo().subsumes(m.getFragment2().getLocationInfo()) &&
											replacementInfo.lambdaMapperContainsMapping(m)) {
										removeMapping(m);
									}
									else {
										break;
									}
								}
								List<Refactoring> orderedRefactorings = new ArrayList<>(refactorings);
								for(int i=orderedRefactorings.size()-1; i>=0 && i>=refactoringsBefore; i--) {
									Refactoring r = orderedRefactorings.get(i);
									refactorings.remove(r);
								}
							}
						}
					}
					if(!mappingSet.isEmpty()) {
						Pair<CompositeStatementObject, CompositeStatementObject> switchParentEntry = null;
						Map<LeafMapping, Pair<CompositeStatementObject, CompositeStatementObject>> catchBlockMap = null;
						if(variableDeclarationMappingsWithSameReplacementTypes(mappingSet)) {
							//postpone mapping
							postponedMappingSets.add(mappingSet);
						}
						else if((switchParentEntry = multipleMappingsUnderTheSameSwitch(mappingSet)) != null) {
							LeafMapping bestMapping = findBestMappingBasedOnMappedSwitchCases(switchParentEntry, mappingSet);
							if(canBeAdded(bestMapping, parameterToArgumentMap)) {
								addToMappings(bestMapping, mappingSet);
								leaves2.remove(bestMapping.getFragment2());
								leafIterator1.remove();
							}
						}
						else if((catchBlockMap = allMappingsNestedUnderCatchBlocks(mappingSet)) != null) {
							LeafMapping bestMapping = findBestMappingBasedOnTryBlockMappings(catchBlockMap, mappingSet);
							if(canBeAdded(bestMapping, parameterToArgumentMap)) {
								addToMappings(bestMapping, mappingSet);
								leaves2.remove(bestMapping.getFragment2());
								leafIterator1.remove();
							}
						}
						else {
							if(isScopedMatch(startMapping, endMapping, parentMapping) && (mappingSet.size() > 1 || (mappingSet.size() == 1 && debatableMapping(parentMapping, mappingSet.first())))) {
								AbstractCodeMapping startMapping0 = startMapping, endMapping0 = endMapping, parentMapping0 = parentMapping;
								TreeSet<LeafMapping> scopedMappingSet = initializeMappingSet(parentMapping);
								for(LeafMapping mapping : mappingSet) {
									if(isWithinScope(startMapping, endMapping, parentMapping, mapping, referencedVariableDeclarations1, referencedVariableDeclarations2)) {
										scopedMappingSet.add(mapping);
									}
								}
								if(!scopedMappingSet.isEmpty()) {
									LeafMapping minStatementMapping = firstWithoutBetterMatch(scopedMappingSet, true, false, leaves1, leaves2,
											(l1, l2) -> candidateMapping(l1, l2, leaves1, leaves2, mapping -> isWithinScope(startMapping0, endMapping0, parentMapping0, mapping, referencedVariableDeclarations1, referencedVariableDeclarations2), parameterToArgumentMap, equalNumberOfAssertions, isomorphic));
									if(minStatementMapping != null && canBeAdded(minStatementMapping, parameterToArgumentMap)) {
										addToMappings(minStatementMapping, scopedMappingSet);
										leaves2.remove(minStatementMapping.getFragment2());
										leafIterator1.remove();
									}
								}
							}
							else {
								boolean mappingWithNestedLambdaMapper = mappingSet.first().getLambdaMappers().size() > 0/* && mappingSet.first().nestedLambdaMappers().size() > 0*/;
								if(!allIdenticalStatementsHaveSameIndex && !mappingWithNestedLambdaMapper)
									checkForOtherPossibleMatchesForFragment2(leaves1, leaves2, leaf1, mappingSet, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
								Set<AbstractCodeMapping> movedInIfElseBranch = movedInIfElseIfBranch(mappingSet);
								Set<AbstractCodeMapping> movedOutOfIfElseBranch = movedOutOfIfElseIfBranch(mappingSet);
								Set<AbstractCodeMapping> splitToMultipleAssignments = splitToMultipleAssignments(mappingSet);
								if(movedInIfElseBranch.size() > 1) {
									//a statement of a branch, which another statement matches better, is not a copy of leaf1,
									//i.e., width = dpiManager.scaleX(16); matches width = DPIManagerV2::scale(16, dpi); and not int width = dpiManager.scaleX(3); (notepad-plus-plus c6aa7f9e)
									Set<AbstractCodeMapping> copies = new LinkedHashSet<>();
									for(AbstractCodeMapping mapping : movedInIfElseBranch) {
										if(!hasBetterMatch((LeafMapping) mapping, mappingSet, true, false, leaves1,
												(l1, l2) -> candidateMapping(l1, l2, leaves1, leaves2, m -> true, parameterToArgumentMap, equalNumberOfAssertions, isomorphic))) {
											copies.add(mapping);
										}
									}
									movedInIfElseBranch = copies;
								}
								if(movedInIfElseBranch.size() > 1 && !mappingSet.first().hasDistinguishingSurroundingStatements()) {
									for(AbstractCodeMapping mapping : movedInIfElseBranch) {
										addToMappings((LeafMapping) mapping, mappingSet);
										leaves2.remove(mapping.getFragment2());
									}
									leafIterator1.remove();
									checkForMatchingSplitVariableDeclaration(leaf1, leaves2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
								}
								else if(movedOutOfIfElseBranch.size() > 1) {
									for(AbstractCodeMapping mapping : movedOutOfIfElseBranch) {
										addToMappings((LeafMapping) mapping, mappingSet);
										leaves2.remove(mapping.getFragment2());
										leaves1ToBeRemoved.add(mapping.getFragment1());
									}
									leafIterator1.remove();
								}
								else if(splitToMultipleAssignments.size() > 1) {
									for(AbstractCodeMapping mapping : splitToMultipleAssignments) {
										addToMappings((LeafMapping) mapping, mappingSet);
										leaves2.remove(mapping.getFragment2());
									}
									leafIterator1.remove();
								}
								else if(mappingSet.size() > 1 && internalParameterizeTest(mappingSet) && mappingsWithSameReplacementTypes(mappingSet)) {
									Set<AbstractCodeMapping> multiMappings = new LinkedHashSet<AbstractCodeMapping>();
									for(AbstractCodeMapping mapping : mappingSet) {
										multiMappings.add(mapping);
										addToMappings((LeafMapping) mapping, mappingSet);
										leaves2.remove(mapping.getFragment2());
									}
									addRowValueMappings(mappingSet);
									this.internalParameterizeTestMultiMappings.add(multiMappings);
									leafIterator1.remove();
								}
								else {
									LeafMapping minStatementMapping = mappingSet.size() > 1 ?
											firstWithoutBetterMatch(mappingSet, true, false, leaves1, leaves2,
											(l1, l2) -> candidateMapping(l1, l2, leaves1, leaves2, mapping -> true, parameterToArgumentMap, equalNumberOfAssertions, isomorphic)) : mappingSet.first();
									if(minStatementMapping != null && canBeAdded(minStatementMapping, parameterToArgumentMap)) {
										addToMappings(minStatementMapping, mappingSet);
										processAnonymousClassDeclarationsInStaticCallArgument(minStatementMapping);
										leaves2.remove(minStatementMapping.getFragment2());
										if(minStatementMapping.getFragment1().equals(leaf1)) {
											leafIterator1.remove();
										}
										else {
											leaves1ToBeRemoved.add(minStatementMapping.getFragment1());
											mappingSetsOfOutmatchedLeaves1.put(leaf1, mappingSet);
										}
										//the values of the selected mapping replaced by the values of a row of the parameterized test, not the values of the other candidates,
										//i.e., not false of when(readonlyFlag.isSet()).thenReturn(false) mapped to the row value false, when the candidate when(delegate.isReadOnly()).thenReturn(readonly)
										//is not selected, but when(readonlyFlag.isSet()).thenReturn(true) of testIsReadonlyWithReadonlyFlag(boolean readonly) (cryptofs 5741bccf)
										addRowValueMappings(Set.of(minStatementMapping));
										checkForSplitVariableDeclaration(minStatementMapping.getFragment1(), leaves1, leaves2, minStatementMapping, parameterToArgumentMap, equalNumberOfAssertions, isomorphic, leaves2ToBeRemoved);
										checkForMergedVariableDeclaration(minStatementMapping.getFragment2(), leaves1, minStatementMapping, parameterToArgumentMap, equalNumberOfAssertions, isomorphic, leaves1ToBeRemoved);
									}
								}
							}
						}
					}
				}
			}
			leaves1.removeAll(leaves1ToBeRemoved);
			leaves2.removeAll(leaves2ToBeRemoved);
			//a statement, whose best candidate matched better another statement, takes the candidate at its position, after all other statements took theirs
			for(Map.Entry<AbstractCodeFragment, TreeSet<LeafMapping>> entry : mappingSetsOfOutmatchedLeaves1.entrySet()) {
				LeafMapping remaining = remainingMappingOfFragment1(entry.getValue(), entry.getKey());
				if(remaining != null && canBeAdded(remaining, parameterToArgumentMap)) {
					addToMappings(remaining, entry.getValue());
					leaves1.remove(remaining.getFragment1());
					leaves2.remove(remaining.getFragment2());
				}
			}
		}
		else {
			//exact string+depth matching - leaf nodes
			if(isomorphic) {
				for(ListIterator<? extends AbstractCodeFragment> leafIterator2 = leaves2.listIterator(); leafIterator2.hasNext();) {
					AbstractCodeFragment leaf2 = leafIterator2.next();
					if(!alreadyMatched2(leaf2)) {
						List<AbstractCodeFragment> matchingLeaves1 = new ArrayList<>();
						Set<AbstractCodeFragment> parents1 = new HashSet<>();
						for(AbstractCodeFragment l1 : leaves1) {
							if(l1.getString().equals(leaf2.getString())) {
								matchingLeaves1.add(l1);
								parents1.add(l1.getParent());
							}
						}
						List<AbstractCodeFragment> matchingLeaves2 = new ArrayList<>();
						Set<AbstractCodeFragment> parents2 = new HashSet<>();
						for(AbstractCodeFragment l2 : leaves2) {
							if(l2.getString().equals(leaf2.getString())) {
								matchingLeaves2.add(l2);
								parents2.add(l2.getParent());
							}
						}
						boolean allMatchingLeaves1InMethodScope = parents1.size() == 1 && parents1.iterator().next() != null && parents1.iterator().next().getParent() == null;
						boolean allMatchingLeaves2InMethodScope = parents2.size() == 1 && parents2.iterator().next() != null && parents2.iterator().next().getParent() == null;
						if(matchingLeaves2.size() > matchingLeaves1.size() && matchingLeaves1.size() > 0 && !allMatchingLeaves1InMethodScope && !allMatchingLeaves2InMethodScope) {
							processLeaves(matchingLeaves1, matchingLeaves2, parameterToArgumentMap, isomorphic);
							continue;
						}
						TreeSet<LeafMapping> mappingSet = new TreeSet<LeafMapping>();
						int matchCount = 0;
						for(ListIterator<? extends AbstractCodeFragment> leafIterator1 = leaves1.listIterator(); leafIterator1.hasNext();) {
							AbstractCodeFragment leaf1 = leafIterator1.next();
							if(!alreadyMatched1(leaf1)) {
								String argumentizedString1 = preprocessInput1(leaf1, leaf2);
								String argumentizedString2 = preprocessInput2(leaf1, leaf2);
								if(leaf1.getString().equals(leaf2.getString()) || argumentizedString1.equals(argumentizedString2)) {
									matchCount++;
									if(leaf1.getDepth() == leaf2.getDepth() && compatibleCatchClauses(leaf1, leaf2)) {
										LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
										mappingSet.add(mapping);
									}
								}
								else if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT)) {
									matchCount = handleTypeScript(leaf1, leaf2, mappingSet, parameterToArgumentMap, equalNumberOfAssertions, isomorphic, matchCount);
								}
								else {
									LeafMapping mapping = sameStatementInKotlin(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
									if(mapping != null) {
										matchCount++;
										if(leaf1.getDepth() == leaf2.getDepth() && compatibleCatchClauses(leaf1, leaf2)) {
											mappingSet.add(mapping);
										}
									}
								}
							}
						}
						if(parentMapper != null && !this.lambdaBodyMapper && matchCount > 1) {
							Pair<CompositeStatementObject, CompositeStatementObject> switchParentEntry = multipleMappingsUnderTheSameSwitch(mappingSet);
							boolean identicalSwitch = false;
							if(switchParentEntry != null) {
								identicalSwitch = switchParentEntry.getLeft().stringRepresentation().equals(switchParentEntry.getRight().stringRepresentation());
							}
							if(!identicalSwitch) {
								continue;
							}
						}
						if(!mappingSet.isEmpty()) {
							Pair<CompositeStatementObject, CompositeStatementObject> switchParentEntry = null;
							if((switchParentEntry = multipleMappingsUnderTheSameSwitch(mappingSet)) != null) {
								LeafMapping bestMapping = findBestMappingBasedOnMappedSwitchCases(switchParentEntry, mappingSet);
								addToMappings(bestMapping, mappingSet);
								leaves1.remove(bestMapping.getFragment1());
								leafIterator2.remove();
							}
							else {
								LeafMapping minStatementMapping = mappingSet.first();
								addMapping(minStatementMapping);
								processAnonymousClassDeclarationsInIdenticalStatements(minStatementMapping);
								leaves1.remove(minStatementMapping.getFragment1());
								leafIterator2.remove();
							}
						}
					}
				}
			}
			AbstractCodeMapping parentMapping = null;
			if(parentMapper != null && operationInvocation != null) {
				parentMapping = findParentMappingContainingOperationInvocation();
			}
			//exact string matching - leaf nodes - finds moves to another level
			for(AbstractCodeFragment leaf2 : statementsInMatchingOrder(leaves2, leaves1)) {
				if(!alreadyMatched2(leaf2)) {
					List<AbstractCodeFragment> matchingLeaves1 = new ArrayList<>();
					Set<AbstractCodeFragment> parents1 = new HashSet<>();
					for(AbstractCodeFragment l1 : leaves1) {
						if(l1.getString().equals(leaf2.getString())) {
							matchingLeaves1.add(l1);
							parents1.add(l1.getParent());
						}
					}
					List<AbstractCodeFragment> matchingLeaves2 = new ArrayList<>();
					Set<AbstractCodeFragment> parents2 = new HashSet<>();
					for(AbstractCodeFragment l2 : leaves2) {
						if(l2.getString().equals(leaf2.getString())) {
							matchingLeaves2.add(l2);
							parents2.add(l2.getParent());
						}
					}
					boolean allMatchingLeaves1InMethodScope = parents1.size() == 1 && parents1.iterator().next() != null && parents1.iterator().next().getParent() == null;
					boolean allMatchingLeaves2InMethodScope = parents2.size() == 1 && parents2.iterator().next() != null && parents2.iterator().next().getParent() == null;
					if(matchingLeaves2.size() > matchingLeaves1.size() && matchingLeaves1.size() > 0 && !allMatchingLeaves1InMethodScope && !allMatchingLeaves2InMethodScope) {
						processLeaves(matchingLeaves1, matchingLeaves2, parameterToArgumentMap, isomorphic);
						boolean alreadyRemoved = false;
						for(AbstractCodeMapping mapping : this.mappings) {
							leaves1.remove(mapping.getFragment1());
							if(mapping.getFragment2().equals(leaf2) && !alreadyRemoved) {
								leaves2.remove(leaf2);
								alreadyRemoved = true;
							}
						}
						continue;
					}
					if(matchingLeaves1.size() > 1 && skipCurrentIteration(matchingLeaves1)) {
						continue;
					}
					TreeSet<LeafMapping> mappingSet = initializeMappingSet(parentMapping);
					for(ListIterator<? extends AbstractCodeFragment> leafIterator1 = leaves1.listIterator(); leafIterator1.hasNext();) {
						AbstractCodeFragment leaf1 = leafIterator1.next();
						boolean foundInExtractedStatements = false;
						for(Set<AbstractCodeFragment> set : extractedStatements.values()) {
							if(set.contains(leaf1)) {
								foundInExtractedStatements = true;
								break;
							}
						}
						if(foundInExtractedStatements && !leaf1.isKeyword()) {
							continue;
						}
						if(!alreadyMatched1(leaf1)) {
							String argumentizedString1 = preprocessInput1(leaf1, leaf2);
							String argumentizedString2 = preprocessInput2(leaf1, leaf2);
							if((leaf1.getString().equals(leaf2.getString()) || match(argumentizedString1, argumentizedString2)) && !withinScopeOfLaterCall(leaf1, leaf2, parentMapping)) {
								LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
								mappingSet.add(mapping);
							}
							else {
								LeafMapping mapping = sameStatementInKotlin(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
								if(mapping != null && !withinScopeOfLaterCall(leaf1, leaf2, parentMapping)) {
									mappingSet.add(mapping);
								}
							}
						}
					}
					if(!mappingSet.isEmpty()) {
						boolean identicalDepthAndIndex = false;
						for(AbstractCodeMapping m : mappingSet) {
							int index1 = m.getFragment1().getIndex();
							int index2 = m.getFragment2().getIndex();
							if(index1 != index2) {
								//check if parent includes try-catch and adjust the index
								int catchFinallyBlockCount1 = 0;
								if(m.getFragment1().getParent() != null) {
									for(AbstractStatement parentStatement : m.getFragment1().getParent().getStatements()) {
										if(parentStatement.equals(m.getFragment1())) {
											break;
										}
										if(parentStatement.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) ||
												parentStatement.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK)) {
											catchFinallyBlockCount1++;
										}
									}
								}
								index1 = index1 - catchFinallyBlockCount1;
								int catchFinallyBlockCount2 = 0;
								if(m.getFragment2().getParent() != null) {
									for(AbstractStatement parentStatement : m.getFragment2().getParent().getStatements()) {
										if(parentStatement.equals(m.getFragment2())) {
											break;
										}
										if(parentStatement.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) ||
												parentStatement.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK)) {
											catchFinallyBlockCount2++;
										}
									}
								}
								index2 = index2 - catchFinallyBlockCount2;
							}
							if(m.getFragment1().getDepth() == m.getFragment2().getDepth() && index1 == index2) {
								identicalDepthAndIndex = true;
								break;
							}
						}
						boolean identicalPreviousAndNextStatement = parentMapper == null && mappingSet.first().hasDistinguishingSurroundingStatements();
						if(mappingSet.size() > 1 && (parentMapper != null || (!identicalDepthAndIndex && !leaf2.isKeyword() && !leaf2.isLogCall())) && mappings.size() > 0 && !allMappingsAreKeywords() && !identicalPreviousAndNextStatement) {
							LeafMapping bestMapping = parentMapper != null ? mappingSet.first() : firstWithoutBetterIdenticalMatch(mappingSet, false, leaves1, leaves2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
							Set<AbstractCodeMapping> movedOutOfIfElseBranch = movedOutOfIfElseIfBranch(mappingSet);
							if(movedOutOfIfElseBranch.size() > 1 && multiMappingCondition(matchingLeaves1, matchingLeaves2)) {
								for(AbstractCodeMapping mapping : movedOutOfIfElseBranch) {
									addMapping(mapping);
									processAnonymousClassDeclarationsInIdenticalStatements((LeafMapping) mapping);
									leaves1.remove(mapping.getFragment1());
								}
								leaves2.remove(leaf2);
							}
							else {
								if(bestMapping != null && !duplicateMappingInParentMapper(mappingSet)) {
									addMapping(bestMapping);
									processAnonymousClassDeclarationsInIdenticalStatements(bestMapping);
									leaves1.remove(bestMapping.getFragment1());
									leaves2.remove(leaf2);
								}
							}
						}
						else {
							Pair<CompositeStatementObject, CompositeStatementObject> switchParentEntry = null;
							if((switchParentEntry = multipleMappingsUnderTheSameSwitch(mappingSet)) != null) {
								LeafMapping bestMapping = findBestMappingBasedOnMappedSwitchCases(switchParentEntry, mappingSet);
								addToMappings(bestMapping, mappingSet);
								leaves1.remove(bestMapping.getFragment1());
								leaves2.remove(leaf2);
							}
							else {
								if(parentMapping != null && parentOrSiblingMapperContainsMapping(mappingSet) != null) {
									TreeSet<LeafMapping> scopedMappingSet = initializeMappingSet(parentMapping);
									for(LeafMapping mapping : mappingSet) {
										if(parentMapping.getFragment1().getLocationInfo().subsumes(mappingSet.first().getFragment1().getLocationInfo()) &&
												parentMapping.getFragment2().getLocationInfo().subsumes(mappingSet.first().getFragment2().getLocationInfo())) {
											scopedMappingSet.add(mapping);
										}
									}
									if(!scopedMappingSet.isEmpty()) {
										if(allUnderTheSameParent(scopedMappingSet)) {
											LeafMapping minStatementMapping = scopedMappingSet.first();
											if(canBeAdded(minStatementMapping, parameterToArgumentMap)) {
												addToMappings(minStatementMapping, scopedMappingSet);
												leaves1.remove(minStatementMapping.getFragment1());
												leaves2.remove(leaf2);
											}
										}
									}
								}
								else {
									Set<AbstractCodeMapping> movedOutOfIfElseBranch = movedOutOfIfElseIfBranch(mappingSet);
									if(movedOutOfIfElseBranch.size() > 1 && multiMappingCondition(matchingLeaves1, matchingLeaves2)) {
										for(AbstractCodeMapping mapping : movedOutOfIfElseBranch) {
											addMapping(mapping);
											processAnonymousClassDeclarationsInIdenticalStatements((LeafMapping) mapping);
											leaves1.remove(mapping.getFragment1());
										}
										leaves2.remove(leaf2);
									}
									else {
										if(!duplicateMappingInParentMapper(mappingSet)) {
											LeafMapping minStatementMapping = mappingSet.first();
											addMapping(minStatementMapping);
											processAnonymousClassDeclarationsInIdenticalStatements(minStatementMapping);
											leaves1.remove(minStatementMapping.getFragment1());
											leaves2.remove(leaf2);
										}
									}
								}
							}
						}
					}
				}
			}
			boolean swappedVariableDeclarations = false;
			if(parentMapper == null) {
				List<String> declarationNames1 = new ArrayList<>();
				for(AbstractCodeFragment leaf1 : leaves1) {
					if(leaf1.getVariableDeclarations().size() > 0) {
						declarationNames1.add(leaf1.getVariableDeclarations().get(0).getVariableName());
					}
				}
				List<String> declarationNames2 = new ArrayList<>();
				for(AbstractCodeFragment leaf2 : leaves2) {
					if(leaf2.getVariableDeclarations().size() > 0) {
						declarationNames2.add(leaf2.getVariableDeclarations().get(0).getVariableName());
					}
				}
				if(declarationNames1.size() > 0 && declarationNames1.containsAll(declarationNames2) && declarationNames2.containsAll(declarationNames1) && !declarationNames1.equals(declarationNames2)) {
					swappedVariableDeclarations = true;
				}
				else if(declarationNames1.size() > 0 && declarationNames2.size() > 0 && declarationNames1.size() > declarationNames2.size() && declarationNames1.containsAll(declarationNames2) && !declarationNames2.contains(declarationNames1.get(0))) {
					swappedVariableDeclarations = true;
				}
			}
			AbstractCodeMapping startMapping = null;
			AbstractCodeMapping endMapping = null;
			Set<VariableDeclaration> referencedVariableDeclarations1 = new LinkedHashSet<>();
			Set<VariableDeclaration> referencedVariableDeclarations2 = new LinkedHashSet<>();
			if(parentMapper != null) {
				for(AbstractCodeMapping mapping : this.mappings) {
					if(startMapping == null) {
						startMapping = mapping;
					}
					else if(mapping.getFragment1().getLocationInfo().getStartLine() < startMapping.getFragment1().getLocationInfo().getStartLine() &&
							mapping.getFragment2().getLocationInfo().getStartLine() < startMapping.getFragment2().getLocationInfo().getStartLine()) {
						startMapping = mapping;
					}
					if(endMapping == null) {
						endMapping = mapping;
					}
					else if(mapping.getFragment1().getLocationInfo().getStartLine() > endMapping.getFragment1().getLocationInfo().getStartLine() &&
							mapping.getFragment2().getLocationInfo().getStartLine() > endMapping.getFragment2().getLocationInfo().getStartLine()) {
						endMapping = mapping;
					}
				}
				if(startMapping != null && endMapping != null && startMapping.equals(endMapping)) {
					List<VariableDeclaration> variableDeclarationsInScope1 = container1.getVariableDeclarationsInScope(startMapping.getFragment1().getLocationInfo());
					for(LeafExpression variable : startMapping.getFragment1().getVariables()) {
						for(VariableDeclaration variableDeclaration : variableDeclarationsInScope1) {
							if(variable.getString().equals(variableDeclaration.getVariableName())) {
								referencedVariableDeclarations1.add(variableDeclaration);
							}
						}
					}
					List<VariableDeclaration> variableDeclarationsInScope2 = container2.getVariableDeclarationsInScope(startMapping.getFragment2().getLocationInfo());
					for(LeafExpression variable : startMapping.getFragment2().getVariables()) {
						for(VariableDeclaration variableDeclaration : variableDeclarationsInScope2) {
							if(variable.getString().equals(variableDeclaration.getVariableName())) {
								referencedVariableDeclarations2.add(variableDeclaration);
							}
						}
					}
				}
				if(this.mappings.isEmpty() && operationInvocation != null && parentMapping == null) {
					AbstractCodeFragment statementContainingOperationInvocation = null;
					for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
						if(mapping instanceof LeafMapping) {
							if(mapping.getFragment2().getLocationInfo().subsumes(operationInvocation.getLocationInfo())) {
								statementContainingOperationInvocation = mapping.getFragment2();
							}
						}
						if(statementContainingOperationInvocation != null && mapping.getFragment2().equals(statementContainingOperationInvocation)) {
							startMapping = mapping;
							endMapping = mapping;
							break;
						}
					}
				}
			}
			// exact matching with variable renames
			FailedCallComparisons failedComparisons = new FailedCallComparisons(parameterToArgumentMap);
			Set<AbstractCodeFragment> leaves1ToBeRemoved = new LinkedHashSet<>();
			Set<AbstractCodeFragment> leaves2ToBeRemoved = new LinkedHashSet<>();
			for(ListIterator<? extends AbstractCodeFragment> leafIterator2 = leaves2.listIterator(); leafIterator2.hasNext();) {
				AbstractCodeFragment leaf2 = leafIterator2.next();
				if(!alreadyMatched2(leaf2)) {
					List<AbstractCodeFragment> matchingLeaves1 = new ArrayList<>();
					if(mappings.size() == 1) {
						for(AbstractCodeFragment l1 : leaves1) {
							if(l1.getString().equals(mappings.iterator().next().getFragment2().getString())) {
								matchingLeaves1.add(l1);
							}
						}
					}
					if(matchingLeaves1.size() > 1 && skipCurrentIteration(matchingLeaves1)) {
						continue;
					}
					TreeSet<LeafMapping> mappingSet = initializeMappingSet(parentMapping);
					for(ListIterator<? extends AbstractCodeFragment> leafIterator1 = leaves1.listIterator(); leafIterator1.hasNext();) {
						AbstractCodeFragment leaf1 = leafIterator1.next();
						if(!alreadyMatched1(leaf1) && equalCatchClauseExceptionTypes(leaf1, leaf2) && !matchedElsewhere(leaf1, leaf2) && !failedComparisons.contains(leaf1, leaf2)) {
							int mappingsBefore = mappings.size();
							int refactoringsBefore = refactorings.size();
							ReplacementInfo replacementInfo = initializeReplacementInfo(leaf1, leaf2, leaves1, leaves2);
							Set<Replacement> replacements = findReplacementsWithExactMatching(leaf1, leaf2, parameterToArgumentMap, replacementInfo, equalNumberOfAssertions, this, isomorphic);
							if (replacements != null) {
								LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
								if(leaf1.getVariableDeclarations().size() > 0 && leaf2.getVariableDeclarations().size() > 0 && swappedVariableDeclarations) {
									mapping.setSwappedVariableDeclaration(true);
								}
								mapping.addReplacements(replacements);
								mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
								mapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
								extractInlineVariableAnalysis(leaves1, leaves2, leaf1, leaf2, mapping, replacementInfo);
								mappingSet.add(mapping);
							}
							else {
								failedComparisons.add(leaf1, leaf2);
								//removed any nested mappings
								List<AbstractCodeMapping> orderedMappings = new ArrayList<AbstractCodeMapping>(mappings);
								for(int i=orderedMappings.size()-1; i>=0 && i>=mappingsBefore; i--) {
									AbstractCodeMapping m = orderedMappings.get(i);
									if(leaf1.getLocationInfo().subsumes(m.getFragment1().getLocationInfo()) && leaf2.getLocationInfo().subsumes(m.getFragment2().getLocationInfo()) &&
											replacementInfo.lambdaMapperContainsMapping(m)) {
										removeMapping(m);
									}
									else {
										break;
									}
								}
								List<Refactoring> orderedRefactorings = new ArrayList<>(refactorings);
								for(int i=orderedRefactorings.size()-1; i>=0 && i>=refactoringsBefore; i--) {
									Refactoring r = orderedRefactorings.get(i);
									refactorings.remove(r);
								}
							}
						}
					}
					if(!mappingSet.isEmpty()) {
						Pair<CompositeStatementObject, CompositeStatementObject> switchParentEntry = null;
						Map<LeafMapping, Pair<CompositeStatementObject, CompositeStatementObject>> catchBlockMap = null;
						if((switchParentEntry = multipleMappingsUnderTheSameSwitch(mappingSet)) != null) {
							LeafMapping bestMapping = findBestMappingBasedOnMappedSwitchCases(switchParentEntry, mappingSet);
							if(canBeAdded(bestMapping, parameterToArgumentMap)) {
								addToMappings(bestMapping, mappingSet);
								leaves1.remove(bestMapping.getFragment1());
								leafIterator2.remove();
							}
						}
						else if((catchBlockMap = allMappingsNestedUnderCatchBlocks(mappingSet)) != null) {
							LeafMapping bestMapping = findBestMappingBasedOnTryBlockMappings(catchBlockMap, mappingSet);
							if(canBeAdded(bestMapping, parameterToArgumentMap)) {
								addToMappings(bestMapping, mappingSet);
								leaves1.remove(bestMapping.getFragment1());
								leafIterator2.remove();
							}
						}
						else {
							if(isScopedMatch(startMapping, endMapping, parentMapping) && (mappingSet.size() > 1 || (mappingSet.size() == 1 && debatableMapping(parentMapping, mappingSet.first())))) {
								AbstractCodeMapping startMapping0 = startMapping, endMapping0 = endMapping, parentMapping0 = parentMapping;
								TreeSet<LeafMapping> scopedMappingSet = initializeMappingSet(parentMapping);
								for(LeafMapping mapping : mappingSet) {
									if(isWithinScope(startMapping, endMapping, parentMapping, mapping, referencedVariableDeclarations1, referencedVariableDeclarations2)) {
										scopedMappingSet.add(mapping);
									}
								}
								if(!scopedMappingSet.isEmpty()) {
									LeafMapping minStatementMapping = firstWithoutBetterMatch(scopedMappingSet, false, false, leaves1, leaves2,
											(l1, l2) -> candidateMapping(l1, l2, leaves1, leaves2, mapping -> isWithinScope(startMapping0, endMapping0, parentMapping0, mapping, referencedVariableDeclarations1, referencedVariableDeclarations2), parameterToArgumentMap, equalNumberOfAssertions, isomorphic));
									if(minStatementMapping != null && canBeAdded(minStatementMapping, parameterToArgumentMap)) {
										addToMappings(minStatementMapping, scopedMappingSet);
										leaves1.remove(minStatementMapping.getFragment1());
										leafIterator2.remove();
									}
								}
							}
							else {
								Set<AbstractCodeMapping> movedOutOfIfElseBranch = movedOutOfIfElseIfBranch(mappingSet);
								if(movedOutOfIfElseBranch.size() > 1) {
									for(AbstractCodeMapping mapping : movedOutOfIfElseBranch) {
										addToMappings((LeafMapping) mapping, mappingSet);
										leaves1.remove(mapping.getFragment1());
									}
									leafIterator2.remove();
									checkForMatchingMergedVariableDeclaration(leaf2, leaves1, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
									checkForSwitchExpressionMatches(movedOutOfIfElseBranch, leaves2);
								}
								else if(mappingSet.size() > 1 && internalParameterizeTest(mappingSet) && mappingsWithSameReplacementTypes(mappingSet)) {
									Set<AbstractCodeMapping> multiMappings = new LinkedHashSet<AbstractCodeMapping>();
									for(AbstractCodeMapping mapping : mappingSet) {
										multiMappings.add(mapping);
										addToMappings((LeafMapping) mapping, mappingSet);
										leaves1.remove(mapping.getFragment1());
									}
									addRowValueMappings(mappingSet);
									this.internalParameterizeTestMultiMappings.add(multiMappings);
									leafIterator2.remove();
								}
								else {
									//the values of each candidate removed statement are a row of the statement of the parameterized test, even if only one of them is mapped to it,
									//i.e., the assertions of testEncodePath() with the values of each row -> the assertion of testEncodePath(String rawPath, String expectedEncoded) (firefly 7e5821ef)
									if(mappingSet.size() > 1) {
										addRowValueMappings(mappingSet);
									}
									if(!duplicateMappingInParentMapper(mappingSet)) {
										AbstractCodeMapping alreadyMatched = null;
										boolean extractedInSibling = false;
										if(((alreadyMatched = parentOrSiblingMapperContainsMapping(mappingSet)) != null ||
												(extractedInSibling = (alreadyMatched = statementExtractedInSiblingMapper(mappingSet)) != null)) && mappingSet.size() > 1) {
											Iterator<LeafMapping> iterator = mappingSet.iterator();
											LeafMapping minStatementMapping = null;
											while(iterator.hasNext()) {
												LeafMapping next = iterator.next();
												if(!next.equals(alreadyMatched) && (!extractedInSibling || identicalCandidateNotExtracted(next, alreadyMatched))) {
													minStatementMapping = next;
													break;
												}
											}
											if(canBeAdded(minStatementMapping, parameterToArgumentMap)) {
												addToMappings(minStatementMapping, mappingSet);
												leaves1.remove(minStatementMapping.getFragment1());
												leafIterator2.remove();
											}
										}
										else {
											checkForOtherPossibleMatchesForFragment1(leaves1, leaves2, leaf2, mappingSet, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
											//i.e., ExportTextureTransform(pbr.MetallicRoughnessTexture, material, "_SpecGlossMap"); does not match the call for material.NormalTexture (cvr-sdk-unity f0a0c3a1)
											LeafMapping minStatementMapping = mappingSet.size() > 1 ?
													firstWithoutBetterMatch(mappingSet, false, false, leaves1, leaves2,
											(l1, l2) -> candidateMapping(l1, l2, leaves1, leaves2, mapping -> true, parameterToArgumentMap, equalNumberOfAssertions, isomorphic)) : mappingSet.first();
											if(minStatementMapping != null && canBeAdded(minStatementMapping, parameterToArgumentMap)) {
												boolean split = checkForSplitVariableDeclaration(minStatementMapping.getFragment1(), leaves1, leaves2, minStatementMapping, parameterToArgumentMap, equalNumberOfAssertions, isomorphic, leaves2ToBeRemoved);
												if(split) {
													addToMappings(minStatementMapping, mappingSet);
													processAnonymousClassDeclarationsInStaticCallArgument(minStatementMapping);
													leaves1.remove(minStatementMapping.getFragment1());
													if(minStatementMapping.getFragment2().equals(leaf2)) {
														leafIterator2.remove();
													}
													else {
														leaves2ToBeRemoved.add(minStatementMapping.getFragment2());
														//leaf2 takes its best remaining candidate, as the alternative of its best candidate won
														LeafMapping remaining = remainingMappingOfFragment2(mappingSet, minStatementMapping, leaf2);
														if(remaining != null && canBeAdded(remaining, parameterToArgumentMap)) {
															addToMappings(remaining, mappingSet);
															leaves1.remove(remaining.getFragment1());
															leafIterator2.remove();
														}
													}
												}
												checkForMergedVariableDeclaration(minStatementMapping.getFragment2(), leaves1, minStatementMapping, parameterToArgumentMap, equalNumberOfAssertions, isomorphic, leaves1ToBeRemoved);
											}
										}
									}
								}
							}
						}
					}
				}
			}
			leaves1.removeAll(leaves1ToBeRemoved);
			leaves2.removeAll(leaves2ToBeRemoved);
		}
		for(TreeSet<LeafMapping> postponed : postponedMappingSets) {
			Set<LeafMapping> mappingsToBeAdded = new LinkedHashSet<LeafMapping>();
			for(LeafMapping variableDeclarationMapping : postponed) {
				for(AbstractCodeMapping previousMapping : this.mappings) {
					Set<Replacement> intersection = variableDeclarationMapping.commonReplacements(previousMapping);
					if(!intersection.isEmpty()) {
						for(Replacement commonReplacement : intersection) {
							if(commonReplacement.getType().equals(ReplacementType.VARIABLE_NAME)) {
								if(variableDeclarationMapping.getFragment1().getVariableDeclaration(commonReplacement.getBefore()) != null &&
										variableDeclarationMapping.getFragment2().getVariableDeclaration(commonReplacement.getAfter()) != null) {
									mappingsToBeAdded.add(variableDeclarationMapping);
								}
								else if(existingMappingWithCommonParents(variableDeclarationMapping)) {
									mappingsToBeAdded.add(variableDeclarationMapping);
								}
							}
						}
					}
				}
			}
			if(mappingsToBeAdded.size() == 1) {
				LeafMapping minStatementMapping = mappingsToBeAdded.iterator().next();
				addToMappings(minStatementMapping, postponed);
				leaves1.remove(minStatementMapping.getFragment1());
				leaves2.remove(minStatementMapping.getFragment2());
			}
			else {
				if(!duplicateMappingInParentMapper(postponed)) {
					LeafMapping minStatementMapping = postponed.first();
					addToMappings(minStatementMapping, postponed);
					leaves1.remove(minStatementMapping.getFragment1());
					leaves2.remove(minStatementMapping.getFragment2());
				}
			}
		}
	}

	//the mapping of the same statement in the syntax of the two languages, or null if the statements are different,
	//i.e., String formattedFlags = formatFlags(type, flags); and val formattedFlags = formatFlags(type, flags)
	private LeafMapping sameStatementInKotlin(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2, Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic) {
		Set<Replacement> replacements = StringBasedHeuristics.sameStatementInKotlin(leaf1, leaf2);
		if(replacements == null) {
			return null;
		}
		LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
		mapping.addReplacements(replacements);
		return mapping;
	}

	private int handleTypeScript(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2,
			TreeSet<LeafMapping> mappingSet, Map<String, String> parameterToArgumentMap,
			boolean equalNumberOfAssertions, boolean isomorphic, int matchCount) {
		if(leaf1.getLambdas().size() == leaf2.getLambdas().size() && leaf1.getLambdas().size() > 0) {
			LambdaExpressionObject lambda1 = leaf1.getLambdas().get(0);
			LambdaExpressionObject lambda2 = leaf2.getLambdas().get(0);
			if((leaf1.getLocationInfo().getStartLine() == lambda1.getLocationInfo().getStartLine() || leaf1.getLocationInfo().getStartLine() == lambda1.getLocationInfo().getStartLine()-1) &&
					(leaf2.getLocationInfo().getStartLine() == lambda2.getLocationInfo().getStartLine() || leaf2.getLocationInfo().getStartLine() == lambda2.getLocationInfo().getStartLine()-1)) {
				if(lambda1.toString().equals(lambda2.toString())) {
					matchCount++;
					if(leaf1.getDepth() == leaf2.getDepth() && compatibleCatchClauses(leaf1, leaf2)) {
						LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
						mappingSet.add(mapping);
					}
				}
				else {
					List<String> repr1 = lambda1.stringRepresentation();
					List<String> repr2 = lambda2.stringRepresentation();
					int identical = 0;
					if(repr1.size() == repr2.size()) {
						for(int i=0; i<repr1.size(); i++) {
							String s1 = repr1.get(i);
							String s2 = repr2.get(i);
							if(s1.equals(s2)) {
								identical++;
							}
						}
					}
					if(identical >= repr1.size()-1 && identical > 0) {
						matchCount++;
						if(leaf1.getDepth() == leaf2.getDepth() && compatibleCatchClauses(leaf1, leaf2)) {
							LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
							mappingSet.add(mapping);
						}
					}
				}
			}
		}
		if(leaf1.getAnonymousClassDeclarations().size() == leaf2.getAnonymousClassDeclarations().size() && leaf1.getAnonymousClassDeclarations().size() > 0) {
			AnonymousClassDeclarationObject anonymous1 = leaf1.getAnonymousClassDeclarations().get(0);
			AnonymousClassDeclarationObject anonymous2 = leaf2.getAnonymousClassDeclarations().get(0);
			if((leaf1.getLocationInfo().getStartLine() == anonymous1.getLocationInfo().getStartLine() || leaf1.getLocationInfo().getStartLine() == anonymous1.getLocationInfo().getStartLine()-1) &&
					(leaf2.getLocationInfo().getStartLine() == anonymous2.getLocationInfo().getStartLine() || leaf2.getLocationInfo().getStartLine() == anonymous2.getLocationInfo().getStartLine()-1)) {
				if(anonymous1.toString().equals(anonymous2.toString())) {
					matchCount++;
					if(leaf1.getDepth() == leaf2.getDepth() && compatibleCatchClauses(leaf1, leaf2)) {
						LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
						mappingSet.add(mapping);
					}
				}
				else {
					String[] lines1 = anonymous1.toString().split("\\R");
					String[] lines2 = anonymous2.toString().split("\\R");
					int identical = 0;
					if(lines1.length == lines2.length) {
						for(int i=0; i<lines1.length; i++) {
							String s1 = lines1[i];
							String s2 = lines2[i];
							if(s1.equals(s2)) {
								identical++;
							}
						}
					}
					if(identical >= lines1.length-1 && identical > 0) {
						matchCount++;
						if(leaf1.getDepth() == leaf2.getDepth() && compatibleCatchClauses(leaf1, leaf2)) {
							LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
							mappingSet.add(mapping);
						}
					}
				}
			}
		}
		return matchCount;
	}

	//the string without its spaces and line feeds, like replaceAll("\s", "").replace("\n", ""), where \s is the space escape of Java, without the patterns
	private static String withoutSpacesAndNewlines(String s) {
		if(s.indexOf(' ') < 0 && s.indexOf('\n') < 0) {
			return s;
		}
		StringBuilder sb = new StringBuilder(s.length());
		for(int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if(c != ' ' && c != '\n') {
				sb.append(c);
			}
		}
		return sb.toString();
	}

	//the strings are equal without their spaces and line feeds, compared without creating the strings
	private static boolean equalWithoutSpacesAndNewlines(String s1, String s2) {
		int i = 0;
		int j = 0;
		while(true) {
			while(i < s1.length() && (s1.charAt(i) == ' ' || s1.charAt(i) == '\n')) {
				i++;
			}
			while(j < s2.length() && (s2.charAt(j) == ' ' || s2.charAt(j) == '\n')) {
				j++;
			}
			if(i == s1.length() || j == s2.length()) {
				return i == s1.length() && j == s2.length();
			}
			if(s1.charAt(i++) != s2.charAt(j++)) {
				return false;
			}
		}
	}

	private boolean match(String s1, String s2) {
		if(s1.equals(s2)) {
			return true;
		}
		if(equalWithoutSpacesAndNewlines(s1, s2)) {
			return true;
		}
		if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT)) {
			String removeWhitespace1 = withoutSpacesAndNewlines(s1);
			String removeWhitespace2 = withoutSpacesAndNewlines(s2);
			if(removeWhitespace2.startsWith("(") && removeWhitespace2.endsWith(")") &&
					!removeWhitespace1.startsWith("(") && !removeWhitespace1.endsWith(")")) {
				removeWhitespace2 = removeWhitespace2.substring(1, removeWhitespace2.length()-1);
			}
			else if(removeWhitespace1.startsWith("(") && removeWhitespace1.endsWith(")") &&
					!removeWhitespace2.startsWith("(") && !removeWhitespace2.endsWith(")")) {
				removeWhitespace1 = removeWhitespace1.substring(1, removeWhitespace1.length()-1);
			}
			String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(removeWhitespace1, removeWhitespace2);
			String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(removeWhitespace1, removeWhitespace2);
			if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty() && container2 instanceof UMLOperation operation && operation.getReturnParameter() != null) {
				int beginIndexS1 = removeWhitespace1.indexOf(commonPrefix) + commonPrefix.length();
				int endIndexS1 = removeWhitespace1.lastIndexOf(commonSuffix);
				String diff1 = beginIndexS1 > endIndexS1 ? "" :	removeWhitespace1.substring(beginIndexS1, endIndexS1);
				int beginIndexS2 = removeWhitespace2.indexOf(commonPrefix) + commonPrefix.length();
				int endIndexS2 = removeWhitespace2.lastIndexOf(commonSuffix);
				String diff2 = beginIndexS2 > endIndexS2 ? "" :	removeWhitespace2.substring(beginIndexS2, endIndexS2);
				UMLType returnType = operation.getReturnParameter().getType();
				if(returnType.getClassType().equals("Extract") || returnType.getClassType().equals("Exclude")) {
					// Extract<Type, Union> utility type in TypeScript constructs a new type by selecting only the members from Type that are assignable to Union
					// Exclude<UnionType, ExcludedMembers> utility type constructs a new type by removing all union members that are assignable to ExcludedMembers
					if(returnType.getTypeArguments().size() > 0) {
						returnType = returnType.getTypeArguments().get(0);
					}
				}
				if(diff1.isEmpty()) {
					if(match(returnType, diff2)) {
						return true;
					}
				}
				else if(diff2.isEmpty()) {
					if(match(returnType, diff1)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean match(UMLType returnType, String diff) {
		if(returnType instanceof ListCompositeType listType) {
			for(LeafExpression expr : listType.getKeys()) {
				if(diff.equals(expr.getString() + ":")) {
					return true;
				}
			}
			for(UMLType nestedType : listType.getTypes()) {
				if(match(nestedType, diff)) {
					return true;
				}
			}
		}
		else if(returnType instanceof LeafType leafType) {
			if(modelDiff != null) {
				UMLAbstractClass abstractClass = modelDiff.findClassInChildModel(leafType.getClassType());
				if(abstractClass != null) {
					for(UMLAttribute attr : abstractClass.getAttributes()) {
						if(diff.equals(attr.getName() + ":")) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private void checkForSwitchExpressionMatches(Set<AbstractCodeMapping> movedOutOfIfElseBranch,
			List<? extends AbstractCodeFragment> leaves2) {
		for(AbstractCodeFragment l : leaves2) {
			if(l.getString().contains("=switch (")) {
				for(AbstractCodeMapping mapping : movedOutOfIfElseBranch) {
					for(LeafExpression expression1 : mapping.getFragment1().getArguments()) {
						List<LeafExpression> expressions2 = l.findExpression(expression1.getString());
						for(int i=0; i<expressions2.size(); i++) {
							LeafMapping leafMapping = new LeafMapping(expression1, expressions2.get(i), container1, container2);
							addMapping(leafMapping);
						}
					}
				}
			}
		}
	}

	private boolean allMappingsAreKeywords() {
		int keywords = 0;
		for(AbstractCodeMapping mapping : this.mappings) {
			if(mapping.getFragment1().isKeyword()) {
				keywords++;
			}
		}
		return keywords == mappings.size() && keywords > 0;
	}

	private TreeSet<LeafMapping> initializeMappingSet(AbstractCodeMapping parentMapping) {
		if(parentMapping != null) {
			if(parentMapping instanceof CompositeStatementObjectMapping) {
				CompositeStatementObject comp1 = (CompositeStatementObject) parentMapping.getFragment1();
				CompositeStatementObject comp2 = (CompositeStatementObject) parentMapping.getFragment2();
				if(comp1.getExpressions().size() == 1 && comp2.getExpressions().size() == 1) {
					AbstractExpression expr1 = comp1.getExpressions().get(0);
					AbstractExpression expr2 = comp2.getExpressions().get(0);
					if(expr1.toString().equals(LANG1.NOT + expr2.toString()) || expr2.toString().equals(LANG2.NOT + expr1.toString())) {
						return new TreeSet<LeafMapping>();
					}
				}
			}
			//the scope of the call restricts the statements of the calling method, which are on the side of fragment1 for an extracted method, and on the side of fragment2 for an inlined method,
			//i.e., KnnByteVectorQuery query = new KnnByteVectorQuery(..., filter == null ? null : filter.toQuery(context)); belongs to the call prepareFilter(context) in if (vector instanceof byte[]) (hibernate-search a2024e11)
			boolean inlineScenario = callSiteOperation == parentMapper.container1;
			return new TreeSet<LeafMapping>(new ScopedLeafMappingComparator(parentMapping, parentMapper.getMappings(), inlineScenario));
		}
		return new TreeSet<LeafMapping>();
	}

	//the replacements of the mappings match the values of a row of the parameterized test
	private boolean internalParameterizeTest(Set<LeafMapping> mappingSet) {
		return rowValueMappings(mappingSet) != null;
	}

	//the values of a row of the parameterized test are mapped to the values they replace in the mappings
	private void addRowValueMappings(Collection<? extends AbstractCodeMapping> mappings) {
		List<LeafMapping> rowValueMappings = rowValueMappings(mappings);
		if(rowValueMappings != null) {
			for(LeafMapping leafMapping : rowValueMappings) {
				addMapping(leafMapping);
			}
		}
	}

	//the leaf mappings of the replaced values to the values of a row of the parameterized test, or null when the replacements match no row
	private List<LeafMapping> rowValueMappings(Collection<? extends AbstractCodeMapping> mappingSet) {
		if(container2.hasParameterizedTestAnnotation() && !container1.hasParameterizedTestAnnotation() && classDiff instanceof UMLClassBaseDiff) {
			List<String> parameterNames = parameterNameList2;
			List<List<String>> parameterValues = ((UMLClassBaseDiff)classDiff).getParameterValues((UMLOperation)container2);
			List<List<LeafExpression>> parameterValuesAsLeafExpressions = ((UMLClassBaseDiff)classDiff).getParameterValuesAsLeafExpressions((UMLOperation)container2);
			UMLAbstractClass originalClass = classDiff.getOriginalClass();
			Set<Replacement> replacements = new LinkedHashSet<Replacement>();
			List<LeafMapping> leafMappings = new ArrayList<LeafMapping>();
			for(AbstractCodeMapping mapping : mappingSet) {
				Map<Integer, Integer> matchingTestParameters = matchParamsWithReplacements(parameterValues, parameterNames, mapping.getReplacements(), this, originalClass);
				Integer index = null;
				int max = -1;
				for(Integer key : matchingTestParameters.keySet()) {
					if(matchingTestParameters.get(key) > max) {
						max = matchingTestParameters.get(key);
						index = key;
					}
				}
				if(index != null && max >= 1 && parameterValuesAsLeafExpressions.size() > index) {
					List<LeafExpression> parameterValueList = parameterValuesAsLeafExpressions.get(index);
					for(Replacement r : mapping.getReplacements()) {
						List<LeafExpression> matchingExpressions = mapping.getFragment1().findExpression(r.getBefore());
						for(LeafExpression matchingExpression : matchingExpressions) {
							for(LeafExpression parameterValue : parameterValueList) {
								if(matchingExpression.getString().equals(parameterValue.getString()) ||
										// handle comma-separated csv values
										sanitizeStringLiteral(parameterValue.getString()).contains(sanitizeStringLiteral(matchingExpression.getString()))) {
									LeafMapping leafMapping = new LeafMapping(matchingExpression, parameterValue, container1, container2);
									leafMappings.add(leafMapping);
									break;
								}
							}
						}
					}
				}
				replacements.addAll(mapping.getReplacements());
			}
			Map<Integer, Integer> matchingTestParameters = matchParamsWithReplacements(parameterValues, parameterNames, replacements, this, originalClass);
			int max = matchingTestParameters.isEmpty() ? 0 : Collections.max(matchingTestParameters.values());
			if(max >= 1) {
				return leafMappings;
			}
		}
		return null;
	}

	private boolean nestedDirectlyUnderMethodBody(AbstractCodeMapping mapping) {
		AbstractCodeFragment f1 = mapping.getFragment1();
		AbstractCodeFragment f2 = mapping.getFragment2();
		if(f1.getParent() != null && f1.getParent().getParent() == null &&
				f2.getParent() != null && f2.getParent().getParent() == null) {
			return true;
		}
		if(f1.getParent() == null && f2.getParent() == null) {
			return true;
		}
		if(mapping instanceof LeafMapping) {
			LeafMapping leafMapping = (LeafMapping)mapping;
			if(leafMapping.levelParentEditDistanceSum() == 0) {
				CompositeStatementObject parent1 = f1.getParent();
				while(parent1 != null) {
					if(!parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
							!parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
						return false;
					}
					parent1 = parent1.getParent();
				}
				return true;
			}
		}
		return false;
	}

	private boolean skipCurrentIteration(List<AbstractCodeFragment> matchingLeaves1) {
		if(mappings.size() == 1 && parentMapper != null && operationInvocation != null && this.callsToExtractedMethod > matchingLeaves1.size()) {
			//find previous and next mapping in parentMapper
			AbstractCodeMapping mappingBefore = null;
			AbstractCodeMapping mappingAfter = null;
			for(AbstractCodeMapping pMapping : parentMapper.mappings) {
				if(pMapping.getFragment1().getLocationInfo().getStartLine() <= mappings.iterator().next().getFragment1().getLocationInfo().getStartLine()) {
					mappingBefore = pMapping;
				}
				else if(pMapping.getFragment1().getLocationInfo().getStartLine() >= mappings.iterator().next().getFragment1().getLocationInfo().getStartLine()) {
					mappingAfter = pMapping;
					break;
				}
			}
			if(mappingBefore != null && mappingAfter != null) {
				int inBetween = 0;
				for(AbstractCodeFragment leaf1 : matchingLeaves1) {
					if(leaf1.getLocationInfo().getStartLine() >= mappingBefore.getFragment1().getLocationInfo().getStartLine() &&
							leaf1.getLocationInfo().getStartLine() <= mappingAfter.getFragment1().getLocationInfo().getStartLine()) {
						inBetween++;
					}
				}
				if(inBetween == 0) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean compatibleCatchClauses(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		return equalCatchClauseIndex(leaf1, leaf2) && equalCatchClauseExceptionTypes(leaf1, leaf2);
	}

	//statements of catch clauses of different exception types are not paired when the try of the first statement has a clause of the exception types of the second one,
	//i.e., parser.exit in except SchemaNotEmptyError and parser.exit in except DatabaseError as error, when the original try has an except DatabaseError
	private boolean equalCatchClauseExceptionTypes(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		CompositeStatementObject catch1 = leaf1.getParent();
		CompositeStatementObject catch2 = leaf2.getParent();
		if(catch1 == null || catch2 == null || !catch1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) ||
				!catch2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) || catch1.getTryContainer().isEmpty()) {
			return true;
		}
		Set<String> types1 = new HashSet<>(catch1.getCatchClauseExceptionTypes());
		Set<String> types2 = new HashSet<>(catch2.getCatchClauseExceptionTypes());
		if(types2.isEmpty() || types1.equals(types2)) {
			return true;
		}
		for(CompositeStatementObject other1 : catch1.getTryContainer().get().getCatchClauses()) {
			if(!other1.equals(catch1) && new HashSet<>(other1.getCatchClauseExceptionTypes()).equals(types2)) {
				return false;
			}
		}
		return true;
	}

	private boolean equalCatchClauseIndex(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		if(leaf1.getParent() != null && leaf1.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
				leaf2.getParent() != null && leaf2.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
			Optional<TryStatementObject> tryContainer1 = leaf1.getParent().getTryContainer();
			Optional<TryStatementObject> tryContainer2 = leaf2.getParent().getTryContainer();
			if(tryContainer1.isPresent() && tryContainer2.isPresent()) {
				TryStatementObject try1 = tryContainer1.get();
				TryStatementObject try2 = tryContainer2.get();
				int catchIndex1 = try1.getCatchClauses().indexOf(leaf1.getParent());
				int catchIndex2 = try2.getCatchClauses().indexOf(leaf2.getParent());
				if(try1.getCatchClauses().size() == try2.getCatchClauses().size() && catchIndex1 != catchIndex2) {
					return false;
				}
			}
		}
		return true;
	}

	private boolean debatableMapping(AbstractCodeMapping parentMapping, AbstractCodeMapping childMapping) {
		return parentContainsMultipleCallsToSameMethod(parentMapping) || inconsistentParentChildRelation(parentMapping, childMapping);
	}

	private boolean inconsistentParentChildRelation(AbstractCodeMapping parentMapping, AbstractCodeMapping childMapping) {
		if(parentMapping instanceof CompositeStatementObjectMapping && operationInvocation != null) {
			CompositeStatementObject comp1 = (CompositeStatementObject)parentMapping.getFragment1();
			CompositeStatementObject comp2 = (CompositeStatementObject)parentMapping.getFragment2();
			if(callsToExtractedMethod > 0 && !comp1.getLocationInfo().subsumes(childMapping.getFragment1().getLocationInfo()) && comp2.getLocationInfo().subsumes(operationInvocation.getLocationInfo())) {
				return true;
			}
			if(callsToInlinedMethod > 0 && !comp2.getLocationInfo().subsumes(childMapping.getFragment2().getLocationInfo()) && comp1.getLocationInfo().subsumes(operationInvocation.getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private boolean parentContainsMultipleCallsToSameMethod(AbstractCodeMapping parentMapping) {
		if(parentMapping instanceof CompositeStatementObjectMapping && operationInvocation != null) {
			List<AbstractCall> calls = ((CompositeStatementObject)parentMapping.getFragment2()).getAllMethodInvocations();
			int count = 0;
			for(AbstractCall call : calls) {
				if(call.equals(operationInvocation)) {
					count++;
				}
			}
			return count > 1;
		}
		return false;
	}

	private boolean multiMappingCondition(List<? extends AbstractCodeFragment> matchingLeaves1, List<? extends AbstractCodeFragment> matchingLeaves2) {
		if(matchingLeaves1.size() != matchingLeaves2.size()) {
			return true;
		}
		else {
			int sameDepth = 0;
			int depthDiffOfOne = 0;
			for(int i=0; i<matchingLeaves1.size(); i++) {
				AbstractCodeFragment fragment1 = matchingLeaves1.get(i);
				AbstractCodeFragment fragment2 = matchingLeaves2.get(i);
				if(fragment1.getDepth() == fragment2.getDepth()) {
					sameDepth++;
				}
				else if(Math.abs(fragment1.getDepth() - fragment2.getDepth()) == 1) {
					depthDiffOfOne++;
				}
			}
			if(sameDepth != matchingLeaves1.size() && depthDiffOfOne != matchingLeaves1.size()) {
				return true;
			}
		}
		return false;
	}

	private static boolean extractedVariable(AbstractCodeMapping mapping, String variableName) {
		for(Refactoring refactoring : mapping.getRefactorings()) {
			if(refactoring instanceof ExtractVariableRefactoring extract && extract.getVariableDeclaration().getVariableName().equals(variableName)) {
				return true;
			}
		}
		return false;
	}

	private void extractInlineVariableAnalysis(List<? extends AbstractCodeFragment> leaves1,
			List<? extends AbstractCodeFragment> leaves2, AbstractCodeFragment leaf1, AbstractCodeFragment leaf2,
			AbstractCodeMapping mapping, ReplacementInfo replacementInfo) throws RefactoringMinerTimedOutException {
		UMLAbstractClassDiff classDiff = this.classDiff != null ? this.classDiff : parentMapper != null ? parentMapper.classDiff : null;
		for(AbstractCodeFragment leaf : leaves2) {
			if(leaf.equals(leaf2)) {
				break;
			}
			mapping.temporaryVariableAssignment(leaf, leaves2, classDiff, parentMapper != null, mappings);
			if(mapping.isIdenticalWithExtractedVariable()) {
				List<LambdaExpressionObject> lambdas1 = mapping.getFragment1().getLambdas();
				List<LambdaExpressionObject> lambdas2 = leaf.getLambdas();
				if(lambdas1.size() == lambdas2.size()) {
					for(int i=0; i<lambdas1.size(); i++) {
						LambdaExpressionObject lambda1 = lambdas1.get(i);
						LambdaExpressionObject lambda2 = lambdas2.get(i);
						processLambdas(lambda1, lambda2, replacementInfo, this, true);
					}
				}
				break;
			}
		}
		if(parentMapper != null) {
			for(Replacement r : new LinkedHashSet<>(mapping.getReplacements())) {
				//the variable extracted in the container of the mapping hides a variable with the same name in the parent mapper,
				//i.e., textStyle declared both in renderStatusCard and in NextClassModal, from which renderStatusCard is extracted
				if(extractedVariable(mapping, r.getAfter())) {
					continue;
				}
				for(AbstractCodeFragment leaf : parentMapper.getNonMappedLeavesT2()) {
					if(leaf.getVariableDeclaration(r.getAfter()) != null && !mapping.getFragment2().equals(leaf)) {
						int refactoringCount = mapping.getRefactorings().size();
						mapping.temporaryVariableAssignment(leaf, leaves2, classDiff, parentMapper != null, mappings);
						if(refactoringCount < mapping.getRefactorings().size()) {
							for(Refactoring newRefactoring : mapping.getRefactorings()) {
								if(newRefactoring instanceof ExtractVariableRefactoring newExtractVariableRefactoring &&
										this.getOperationInvocation() != null && this.getOperationInvocation().arguments().contains(newExtractVariableRefactoring.getVariableDeclaration().getVariableName())) {
									newExtractVariableRefactoring.updateOperationAfter(parentMapper.getContainer2());
								}
							}
						}
						if(mapping.isIdenticalWithExtractedVariable()) {
							break;
						}
					}
				}
				for(AbstractCodeMapping leafMapping : parentMapper.getMappings()) {
					if(leafMapping instanceof LeafMapping && leafMapping.getFragment2().getVariableDeclaration(r.getAfter()) != null && !mapping.getFragment2().equals(leafMapping.getFragment2()) &&
							leafMapping.getFragment1().getVariableDeclaration(r.getAfter()) == null && leafMapping.getFragment2().getVariableDeclarations().size() == 1) {
						int refactoringCount = mapping.getRefactorings().size();
						mapping.temporaryVariableAssignment(leafMapping.getFragment2(), leaves2, classDiff, parentMapper != null, mappings);
						if(refactoringCount < mapping.getRefactorings().size()) {
							for(Refactoring newRefactoring : mapping.getRefactorings()) {
								if(newRefactoring instanceof ExtractVariableRefactoring newExtractVariableRefactoring &&
										this.getOperationInvocation() != null && this.getOperationInvocation().arguments().contains(newExtractVariableRefactoring.getVariableDeclaration().getVariableName())) {
									newExtractVariableRefactoring.updateOperationAfter(parentMapper.getContainer2());
								}
							}
						}
						if(mapping.isIdenticalWithExtractedVariable()) {
							break;
						}
					}
				}
			}
		}
		CompositeStatementObject parent2 = mapping.getFragment2().getParent();
		while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent2 = parent2.getParent();
		}
		if(parent2 != null && parent2.getExpressions().size() > 0) {
			for(AbstractExpression expression : parent2.getExpressions()) {
				if(expression.getPatternInstanceofExpressions().size() > 0) {
					mapping.temporaryVariableAssignment(expression, leaves2, classDiff, parentMapper != null, mappings);
				}
			}
		}
		for(AbstractCodeFragment leaf : leaves1) {
			if(leaf.equals(leaf1)) {
				break;
			}
			mapping.inlinedVariableAssignment(leaf, leaves2, classDiff, parentMapper != null);
			if(mapping.isIdenticalWithInlinedVariable()) {
				List<LambdaExpressionObject> lambdas1 = leaf.getLambdas();
				List<LambdaExpressionObject> lambdas2 = mapping.getFragment2().getLambdas();
				if(lambdas1.size() == lambdas2.size()) {
					for(int i=0; i<lambdas1.size(); i++) {
						LambdaExpressionObject lambda1 = lambdas1.get(i);
						LambdaExpressionObject lambda2 = lambdas2.get(i);
						processLambdas(lambda1, lambda2, replacementInfo, this, true);
					}
				}
				break;
			}
		}
		CompositeReplacement composite = mapping.containsCompositeReplacement();
		if(composite != null) {
			for(AbstractCodeFragment leaf : composite.getAdditionallyMatchedStatements1()) {
				mapping.inlinedVariableAssignment(leaf, leaves2, classDiff, parentMapper != null);
				if(mapping.isIdenticalWithInlinedVariable()) {
					List<LambdaExpressionObject> lambdas1 = leaf.getLambdas();
					List<LambdaExpressionObject> lambdas2 = mapping.getFragment2().getLambdas();
					if(lambdas1.size() == lambdas2.size()) {
						for(int i=0; i<lambdas1.size(); i++) {
							LambdaExpressionObject lambda1 = lambdas1.get(i);
							LambdaExpressionObject lambda2 = lambdas2.get(i);
							processLambdas(lambda1, lambda2, replacementInfo, this, true);
						}
					}
					break;
				}
			}
		}
	}
/*
	private void checkForOtherPossibleMatchesForFragment2(List<CompositeStatementObject> leaves1,
			List<CompositeStatementObject> leaves2, CompositeStatementObject leaf1, TreeSet<CompositeStatementObjectMapping> mappingSet,
			Map<String, String> parameterToArgumentMap, List<UMLOperation> removedOperations, List<UMLOperation> addedOperations, boolean tryWithResourceMigration) throws RefactoringMinerTimedOutException {
		CompositeStatementObjectMapping first = mappingSet.first();
		CompositeStatementObject leaf2 = (CompositeStatementObject) first.getFragment2();
		if(parentMapper != null && parentMapper.alreadyMatched2(leaf2)) {
			return;
		}
		for(CompositeStatementObject leaf : leaves1) {
			if(!leaf.equals(leaf1)) {
				int mappingsBefore = mappings.size();
				int refactoringsBefore = refactorings.size();
				ReplacementInfo replacementInfo = initializeReplacementInfo(leaf, leaf2, leaves1, leaves2);
				Set<Replacement> replacements = findReplacementsWithExactMatching(leaf, leaf2, parameterToArgumentMap, replacementInfo, true, this);
				if (replacements != null) {
					int matchingMappings = 0;
					for(CompositeStatementObjectMapping m : mappingSet) {
						int matchingReplacements = 0;
						int min = Math.min(replacements.size(), m.getReplacements().size());
						Iterator<Replacement> iterator1 = replacements.iterator();
						Iterator<Replacement> iterator2 = m.getReplacements().iterator();
						int counter = 0;
						while(iterator1.hasNext() && counter < min) {
							Replacement r1 = iterator1.next();
							Replacement r2 = iterator2.next();
							if(r1.getBefore().equals(r2.getBefore()) || r1.getAfter().equals(r2.getAfter())) {
								matchingReplacements++;
							}
							else if(r1 instanceof MethodInvocationReplacement && r2 instanceof MethodInvocationReplacement) {
								MethodInvocationReplacement mir1 = (MethodInvocationReplacement)r1;
								MethodInvocationReplacement mir2 = (MethodInvocationReplacement)r2;
								if((mir1.getInvokedOperationBefore().getName().equals(mir2.getInvokedOperationBefore().getName()) &&
										mir1.getInvokedOperationBefore().equalArguments(mir2.getInvokedOperationBefore())) ||
										(mir1.getInvokedOperationAfter().getName().equals(mir2.getInvokedOperationAfter().getName()) &&
											mir1.getInvokedOperationAfter().equalArguments(mir2.getInvokedOperationAfter()))) {
									matchingReplacements++;
								}
							}
							counter++;
						}
						if(matchingReplacements == replacements.size() || (matchingReplacements > 0 && matchingReplacements == min)) {
							matchingMappings++;
						}
					}
					boolean matchWithLessReplacements = mappingSet.size() == 1 && replacements.size() < mappingSet.first().getReplacements().size();
					boolean ownedByLambdaWithMultipleCallsToExtractedMethod = leaf.ownedByLambda() && callsToExtractedMethod > 1;
					boolean patternInstanceConversion = replacementInfo.containsOnlyReplacement(ReplacementType.PATTERN_INSTANCE);
					if(matchingMappings == mappingSet.size() || patternInstanceConversion || matchWithLessReplacements || ownedByLambdaWithMultipleCallsToExtractedMethod) {
						double score = computeScore(leaf, leaf2, Optional.of(replacementInfo), removedOperations, addedOperations, tryWithResourceMigration);
						CompositeStatementObjectMapping mapping = createCompositeMapping(leaf, leaf2, parameterToArgumentMap, score);
						mapping.addReplacements(replacements);
						mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
						mapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
						extractInlineVariableAnalysis(leaves1, leaves2, leaf, leaf2, mapping, replacementInfo);
						mappingSet.add(mapping);
					}
					else {
						List<AbstractCodeMapping> mappings = new ArrayList<>(this.mappings);
						for(int i = mappingsBefore; i < mappings.size(); i++) {
							this.removeMapping(mappings.get(i));
						}
					}
				}
				else {
					//removed any nested mappings
					List<AbstractCodeMapping> orderedMappings = new ArrayList<AbstractCodeMapping>(mappings);
					for(int i=orderedMappings.size()-1; i>=0 && i>=mappingsBefore; i--) {
						AbstractCodeMapping m = orderedMappings.get(i);
						if(leaf.getLocationInfo().subsumes(m.getFragment1().getLocationInfo()) && leaf2.getLocationInfo().subsumes(m.getFragment2().getLocationInfo()) &&
								replacementInfo.lambdaMapperContainsMapping(m)) {
							removeMapping(m);
						}
						else {
							break;
						}
					}
					List<Refactoring> orderedRefactorings = new ArrayList<>(refactorings);
					for(int i=orderedRefactorings.size()-1; i>=0 && i>=refactoringsBefore; i--) {
						Refactoring r = orderedRefactorings.get(i);
						refactorings.remove(r);
					}
				}
			}
		}
	}
*/
	private static boolean declareVariableWithIdenticalInitializer(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		if(leaf1.getVariableDeclarations().size() != 1 || leaf2.getVariableDeclarations().size() != 1) {
			return false;
		}
		AbstractExpression initializer1 = leaf1.getVariableDeclarations().get(0).getInitializer();
		AbstractExpression initializer2 = leaf2.getVariableDeclarations().get(0).getInitializer();
		return initializer1 != null && initializer2 != null && initializer1.getString().equals(initializer2.getString());
	}

	//the replacements refining a replacement of the other set, paired regardless of their order in the sets, each with at most one replacement of the other set
	private static int matchingReplacements(Set<Replacement> replacements1, Set<Replacement> replacements2) {
		int matchingReplacements = 0;
		Set<Replacement> matched2 = new LinkedHashSet<Replacement>();
		for(Replacement r1 : replacements1) {
			for(Replacement r2 : replacements2) {
				if(!matched2.contains(r2) && refinedReplacement(r1, r2)) {
					matched2.add(r2);
					matchingReplacements++;
					break;
				}
			}
		}
		return matchingReplacements;
	}

	//both mappings replace a JSX element of the shared statement, and a single JSX element replacement hides any number of differences,
	//so the number of replacements does not tell which one is closer, i.e., the loading-state <View><ActivityIndicator/></View> and the main card <View>...</View>
	//competing for the main card, so both are kept and the closer one wins
	private static boolean bothReplaceJsxElements(Set<Replacement> replacements1, Set<Replacement> replacements2) {
		return replacements1.stream().anyMatch(r -> r.getType().equals(ReplacementType.JSX_ELEMENT)) &&
				replacements2.stream().anyMatch(r -> r.getType().equals(ReplacementType.JSX_ELEMENT));
	}

	//the same replacement, or one replacing more or less of the same code with the same code, i.e., result.append(' ') -> append(' ') and result -> append(' '),
	//but not the replacement of other code with the same code, i.e., not -> want and id.copy() -> want
	private static boolean refinedReplacement(Replacement r1, Replacement r2) {
		if(r1.getBefore().equals(r2.getBefore()) && r1.getAfter().equals(r2.getAfter())) {
			return true;
		}
		if(r1.getAfter().equals(r2.getAfter())) {
			return r1.getBefore().contains(r2.getBefore()) || r2.getBefore().contains(r1.getBefore());
		}
		if(r1.getBefore().equals(r2.getBefore())) {
			return r1.getAfter().contains(r2.getAfter()) || r2.getAfter().contains(r1.getAfter());
		}
		return false;
	}

	private void checkForOtherPossibleMatchesForFragment2(List<? extends AbstractCodeFragment> leaves1,
			List<? extends AbstractCodeFragment> leaves2, AbstractCodeFragment leaf1, TreeSet<LeafMapping> mappingSet,
			Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic)
			throws RefactoringMinerTimedOutException {
		LeafMapping first = mappingSet.first();
		AbstractCodeFragment leaf2 = first.getFragment2();
		if(leaf2 instanceof AbstractExpression) {
			return;
		}
		//the competition of leaf1 decides the rule, not the competitors of leaf2 added below, i.e., L248 added with as many replacements as L247 does not stop L250 with fewer
		boolean singleMatchOfLeaf1 = mappingSet.size() == 1;
		if(parentMapper != null && parentMapper.alreadyMatched2(leaf2)) {
			return;
		}
		for(AbstractCodeFragment leaf : leaves1) {
			if(!leaf.equals(leaf1) && !mappingSet.first().containsMappingInLambdaMappersForFragment1(leaf)) {
				if(leaf.getVariables().size() == 2 && leaf.getString().equals(leaf.getVariables().get(0).getString() + LANG1.ASSIGNMENT + leaf.getVariables().get(1).getString() + LANG1.STATEMENT_TERMINATION)) {
					continue;
				}
				int mappingsBefore = mappings.size();
				int refactoringsBefore = refactorings.size();
				ReplacementInfo replacementInfo = initializeReplacementInfo(leaf, leaf2, leaves1, leaves2);
				Set<Replacement> replacements = findReplacementsWithExactMatching(leaf, leaf2, parameterToArgumentMap, replacementInfo, equalNumberOfAssertions, this, isomorphic);
				if (replacements != null) {
					int matchingMappings = 0;
					for(LeafMapping m : mappingSet) {
						int matchingReplacements = 0;
						int min = Math.min(replacements.size(), m.getReplacements().size());
						Iterator<Replacement> iterator1 = replacements.iterator();
						Iterator<Replacement> iterator2 = m.getReplacements().iterator();
						int counter = 0;
						while(iterator1.hasNext() && counter < min) {
							Replacement r1 = iterator1.next();
							Replacement r2 = iterator2.next();
							if(r1.getBefore().equals(r2.getBefore()) || r1.getAfter().equals(r2.getAfter())) {
								matchingReplacements++;
							}
							else if(r1 instanceof MethodInvocationReplacement && r2 instanceof MethodInvocationReplacement) {
								MethodInvocationReplacement mir1 = (MethodInvocationReplacement)r1;
								MethodInvocationReplacement mir2 = (MethodInvocationReplacement)r2;
								if((mir1.getInvokedOperationBefore().getName().equals(mir2.getInvokedOperationBefore().getName()) &&
										mir1.getInvokedOperationBefore().equalArguments(mir2.getInvokedOperationBefore())) ||
										(mir1.getInvokedOperationAfter().getName().equals(mir2.getInvokedOperationAfter().getName()) &&
											mir1.getInvokedOperationAfter().equalArguments(mir2.getInvokedOperationAfter()))) {
									matchingReplacements++;
								}
							}
							counter++;
						}
						if(matchingReplacements == replacements.size() || (matchingReplacements > 0 && matchingReplacements == min)) {
							matchingMappings++;
						}
					}
					boolean matchWithLessReplacements = singleMatchOfLeaf1 && replacements.size() <= first.getReplacements().size();
					if(!singleMatchOfLeaf1) {
						//each replacement refines a replacement of the best mapping, i.e., result.append(' ') -> append(' ') refines result -> append(' ')
						matchWithLessReplacements = matchingReplacements(replacements, mappingSet.first().getReplacements()) == replacements.size() && replacements.size() < mappingSet.first().getReplacements().size();
					}
					boolean differentVariableDeclarationNumber =
							mappingSet.last().getFragment1().getVariableDeclarations().size() != mappingSet.last().getFragment2().getVariableDeclarations().size() &&
							leaf.getVariableDeclarations().size() == leaf2.getVariableDeclarations().size();
					boolean ownedByLambdaWithMultipleCallsToExtractedMethod = leaf.ownedByLambda() && callsToExtractedMethod > 1;
					//the alternative creates the same type with a C++ function template the best mapping creates another type with, i.e., std::make_unique<TieredCache>(x)
					boolean sameTemplateArguments = LeafMapping.templateArgumentAgreement(replacements) > 0 && LeafMapping.templateArgumentAgreement(first.getReplacements()) < 0;
					boolean bothReplaceJsxElements = bothReplaceJsxElements(replacements, first.getReplacements());
					//the alternative declares a renamed variable with the same initializer, and the best mapping a variable with another initializer (elasticsearch 31c05e95)
					boolean identicalInitializer = declareVariableWithIdenticalInitializer(leaf, leaf2) && !declareVariableWithIdenticalInitializer(first.getFragment1(), leaf2);
					LeafMapping mapping = null;
					if(matchingMappings == mappingSet.size() || matchWithLessReplacements || differentVariableDeclarationNumber || ownedByLambdaWithMultipleCallsToExtractedMethod || sameTemplateArguments || bothReplaceJsxElements || identicalInitializer) {
						mapping = createLeafMapping(leaf, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
						mapping.addReplacements(replacements);
						mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
						mapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
						extractInlineVariableAnalysis(leaves1, leaves2, leaf, leaf2, mapping, replacementInfo);
						//the alternative does not take leaf2 from leaf1, when it matches better a different statement,
						//i.e., EXPECT_EQ(steps[1].dimensions, {8, 3}); matches EXPECT_EQ(steps[2].dimensions, {8, 3}); and not EXPECT_EQ(steps[0].dimensions, {6, 4}); (tensorflow 539757cb)
						if(mapping.compareTo(mappingSet.first()) < 0 && matchesBetterAnotherStatement(mapping, leaf1, leaves1, leaves2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic)) {
							mapping = null;
						}
					}
					if(mapping != null) {
						mappingSet.add(mapping);
					}
					else {
						List<AbstractCodeMapping> mappings = new ArrayList<>(this.mappings);
						for(int i = mappingsBefore; i < mappings.size(); i++) {
							this.removeMapping(mappings.get(i));
						}
					}
				}
				else {
					//removed any nested mappings
					List<AbstractCodeMapping> orderedMappings = new ArrayList<AbstractCodeMapping>(mappings);
					for(int i=orderedMappings.size()-1; i>=0 && i>=mappingsBefore; i--) {
						AbstractCodeMapping m = orderedMappings.get(i);
						if(leaf.getLocationInfo().subsumes(m.getFragment1().getLocationInfo()) && leaf2.getLocationInfo().subsumes(m.getFragment2().getLocationInfo()) &&
								replacementInfo.lambdaMapperContainsMapping(m)) {
							removeMapping(m);
						}
						else {
							break;
						}
					}
					List<Refactoring> orderedRefactorings = new ArrayList<>(refactorings);
					for(int i=orderedRefactorings.size()-1; i>=0 && i>=refactoringsBefore; i--) {
						Refactoring r = orderedRefactorings.get(i);
						refactorings.remove(r);
					}
				}
			}
		}
	}

	private boolean matchesBetterAnotherStatement(LeafMapping mapping, AbstractCodeFragment leaf1, List<? extends AbstractCodeFragment> leaves1, List<? extends AbstractCodeFragment> leaves2,
			Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic) throws RefactoringMinerTimedOutException {
		//an equal number of repeated statements match in the order they appear (commons-lang 5111ae7d)
		if(!alreadyMatched1(mapping.getFragment1()) && mapping.getFragment1().getString().equals(leaf1.getString()) &&
				leaves1.stream().filter(leaf -> !alreadyMatched1(leaf) && leaf.getString().equals(leaf1.getString())).count() ==
				leaves2.stream().filter(leaf -> !alreadyMatched2(leaf) && leaf.getString().equals(mapping.getFragment2().getString())).count()) {
			return true;
		}
		for(AbstractCodeFragment other : leaves2) {
			if(!other.equals(mapping.getFragment2()) && !alreadyMatched2(other)) {
				LeafMapping alternative = candidateMapping(mapping.getFragment1(), other, leaves1, leaves2, m -> true, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
				if(alternative != null && alternative.compareTo(mapping) < 0) {
					return true;
				}
			}
		}
		return false;
	}

	private void checkForOtherPossibleMatchesForFragment1(List<? extends AbstractCodeFragment> leaves1,
			List<? extends AbstractCodeFragment> leaves2, AbstractCodeFragment leaf2, TreeSet<LeafMapping> mappingSet,
			Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic)
			throws RefactoringMinerTimedOutException {
		LeafMapping first = mappingSet.first();
		AbstractCodeFragment leaf1 = first.getFragment1();
		if(leaf1 instanceof AbstractExpression) {
			return;
		}
		if(parentMapper != null && parentMapper.alreadyMatched1(leaf1)) {
			return;
		}
		//the competition of leaf2 decides the rule, not the competitors of leaf1 added below, like in checkForOtherPossibleMatchesForFragment2
		boolean singleMatchOfLeaf2 = mappingSet.size() == 1;
		CompositeStatementObject parent1 = leaf1.getParent();
		while(parent1 != null && parent1.getParent() != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent1 = parent1.getParent();
		}
		for(AbstractCodeFragment leaf : leaves2) {
			if(!leaf.equals(leaf2) && !mappingSet.first().containsMappingInLambdaMappersForFragment2(leaf)) {
				CompositeStatementObject parent2 = leaf.getParent();
				while(parent2 != null && parent2.getParent() != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
					parent2 = parent2.getParent();
				}
				boolean possibleExtractVariable = false;
				if(leaf2.getVariableDeclarations().size() > 0 && leaf.getString().equals(LANG2.RETURN_SPACE + leaf2.getVariableDeclarations().get(0).getVariableName() + LANG2.STATEMENT_TERMINATION)) {
					possibleExtractVariable = true;
				}
				if(leaf2.getVariableDeclarations().size() > 0 && leaf2.getVariableDeclarations().get(0).getInitializer() != null &&
						leaf1.getString().contains(leaf2.getVariableDeclarations().get(0).getInitializer().getString()) && leaf.getString().contains(leaf2.getVariableDeclarations().get(0).getVariableName())) {
					possibleExtractVariable = true;
				}
				boolean possibleInlineVariable = false;
				for(AbstractCodeFragment l1 : leaves1) {
					if(l1.getVariableDeclarations().size() > 0 && leaf1.getString().equals(LANG1.RETURN_SPACE + l1.getVariableDeclarations().get(0).getVariableName() + LANG1.STATEMENT_TERMINATION) &&
							l1.getVariableDeclarations().get(0).getInitializer() != null &&
							leaf.getString().equals(LANG2.RETURN_SPACE + l1.getVariableDeclarations().get(0).getInitializer().getString() + LANG2.STATEMENT_TERMINATION)) {
						possibleInlineVariable = true;
						break;
					}
				}
				if(parent1 != null && parent2 != null && (parent1.getString().equals(parent2.getString()) ||
						parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) ||
						parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) ||
						possibleExtractVariable || possibleInlineVariable)) {
					int mappingsBefore = mappings.size();
					int refactoringsBefore = refactorings.size();
					ReplacementInfo replacementInfo = initializeReplacementInfo(leaf1, leaf, leaves1, leaves2);
					Set<Replacement> replacements = findReplacementsWithExactMatching(leaf1, leaf, parameterToArgumentMap, replacementInfo, equalNumberOfAssertions, this, isomorphic);
					if (replacements != null) {
						LeafMapping mapping = createLeafMapping(leaf1, leaf, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
						mapping.addReplacements(replacements);
						mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
						mapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
						extractInlineVariableAnalysis(leaves1, leaves2, leaf1, leaf, mapping, replacementInfo);
						boolean allowAdd = false;
						for(LeafMapping m : mappingSet) {
							if(mapping.levelParentEditDistanceSum() < m.levelParentEditDistanceSum()) {
								allowAdd = true;
								break;
							}
							if(mapping.identicalCommentsInParent() && !m.identicalCommentsInParent()) {
								allowAdd = true;
								break;
							}
						}
						boolean matchWithLessReplacements = singleMatchOfLeaf2 && replacements.size() < first.getReplacements().size();
						if(!singleMatchOfLeaf2) {
							//each replacement refines a replacement of the best mapping, like in checkForOtherPossibleMatchesForFragment2
							matchWithLessReplacements = matchingReplacements(replacements, first.getReplacements()) == replacements.size() && replacements.size() < first.getReplacements().size();
						}
						boolean variableDeclarationNameMismatch = mapping.sameVariableDeclarationName() && !mappingSet.first().sameVariableDeclarationName();
						//the alternative assigns the same value to a renamed target, and the best mapping assigns another value, like variableDeclarationNameMismatch for declarations
						boolean identicalAssignedValue = mapping.identicalAssignedValue() == 1 && mappingSet.first().identicalAssignedValue() == 0;
						//the alternative creates the same type with a C++ function template, like in checkForOtherPossibleMatchesForFragment2
						boolean sameTemplateArguments = LeafMapping.templateArgumentAgreement(replacements) > 0 && LeafMapping.templateArgumentAgreement(first.getReplacements()) < 0;
						boolean bothReplaceJsxElements = bothReplaceJsxElements(replacements, first.getReplacements());
						if(allowAdd || nested || matchWithLessReplacements || variableDeclarationNameMismatch || identicalAssignedValue || sameTemplateArguments || bothReplaceJsxElements || mapping.isIdenticalWithExtractedVariable() || mapping.isIdenticalWithInlinedVariable()) {
							mappingSet.add(mapping);
						}
						else {
							removeRejectedLambdaMappers(replacementInfo, mappingsBefore, refactoringsBefore);
						}
					}
					else {
						//removed any nested mappings
						List<AbstractCodeMapping> orderedMappings = new ArrayList<AbstractCodeMapping>(mappings);
						for(int i=orderedMappings.size()-1; i>=0 && i>=mappingsBefore; i--) {
							AbstractCodeMapping m = orderedMappings.get(i);
							if(leaf1.getLocationInfo().subsumes(m.getFragment1().getLocationInfo()) && leaf.getLocationInfo().subsumes(m.getFragment2().getLocationInfo()) &&
									replacementInfo.lambdaMapperContainsMapping(m)) {
								removeMapping(m);
							}
							else {
								break;
							}
						}
						List<Refactoring> orderedRefactorings = new ArrayList<>(refactorings);
						for(int i=orderedRefactorings.size()-1; i>=0 && i>=refactoringsBefore; i--) {
							Refactoring r = orderedRefactorings.get(i);
							refactorings.remove(r);
						}
					}
				}
				else if(parent1 == null && (parent2 == null || parent2.getParent() == null) && (possibleExtractVariable || possibleInlineVariable ||
						(leaf1.getVariableDeclarations().toString().equals(leaf.getVariableDeclarations().toString()) && leaf1.getVariableDeclarations().size() > 0))) {
					int mappingsBefore = mappings.size();
					int refactoringsBefore = refactorings.size();
					ReplacementInfo replacementInfo = initializeReplacementInfo(leaf1, leaf, leaves1, leaves2);
					Set<Replacement> replacements = findReplacementsWithExactMatching(leaf1, leaf, parameterToArgumentMap, replacementInfo, equalNumberOfAssertions, this, isomorphic);
					if (replacements != null) {
						LeafMapping mapping = createLeafMapping(leaf1, leaf, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
						mapping.addReplacements(replacements);
						mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
						mapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
						extractInlineVariableAnalysis(leaves1, leaves2, leaf1, leaf, mapping, replacementInfo);
						mappingSet.add(mapping);
					}
					else {
						//removed any nested mappings
						List<AbstractCodeMapping> orderedMappings = new ArrayList<AbstractCodeMapping>(mappings);
						for(int i=orderedMappings.size()-1; i>=0 && i>=mappingsBefore; i--) {
							AbstractCodeMapping m = orderedMappings.get(i);
							if(leaf1.getLocationInfo().subsumes(m.getFragment1().getLocationInfo()) && leaf.getLocationInfo().subsumes(m.getFragment2().getLocationInfo()) &&
									replacementInfo.lambdaMapperContainsMapping(m)) {
								removeMapping(m);
							}
							else {
								break;
							}
						}
						List<Refactoring> orderedRefactorings = new ArrayList<>(refactorings);
						for(int i=orderedRefactorings.size()-1; i>=0 && i>=refactoringsBefore; i--) {
							Refactoring r = orderedRefactorings.get(i);
							refactorings.remove(r);
						}
					}
				}
			}
		}
	}

	private void checkForMatchingSplitVariableDeclaration(AbstractCodeFragment leaf1, List<? extends AbstractCodeFragment> leaves2,
			Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic) {
		if(leaf1.getVariableDeclarations().size() > 0) {
			VariableDeclaration declaration1 = leaf1.getVariableDeclarations().get(0);
			Set<AbstractCodeFragment> matchingVariableDeclarations2 = new LinkedHashSet<>();
			for(AbstractCodeFragment leaf2 : leaves2) {
				if(!alreadyMatched2(leaf2)) {
					if(leaf2.getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration2 = leaf2.getVariableDeclarations().get(0);
						if(declaration1.getVariableName().equals(declaration2.getVariableName()) &&
								declaration1.getType() != null &&
								declaration1.getType().equals(declaration2.getType())) {
							matchingVariableDeclarations2.add(leaf2);
						}
					}
				}
			}
			if(matchingVariableDeclarations2.size() == 1) {
				LeafMapping mapping = createLeafMapping(leaf1, matchingVariableDeclarations2.iterator().next(), parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
				addMapping(mapping);
				leaves2.remove(mapping.getFragment2());
			}
		}
	}

	private void checkForMatchingMergedVariableDeclaration(AbstractCodeFragment leaf2, List<? extends AbstractCodeFragment> leaves1,
			Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic) {
		if(leaf2.getVariableDeclarations().size() > 0) {
			VariableDeclaration declaration2 = leaf2.getVariableDeclarations().get(0);
			Set<AbstractCodeFragment> matchingVariableDeclarations1 = new LinkedHashSet<>();
			for(AbstractCodeFragment leaf1 : leaves1) {
				if(!alreadyMatched1(leaf1)) {
					if(leaf1.getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration1 = leaf1.getVariableDeclarations().get(0);
						if(declaration1.getVariableName().equals(declaration2.getVariableName()) &&
								declaration1.getType() != null &&
								declaration1.getType().equals(declaration2.getType())) {
							matchingVariableDeclarations1.add(leaf1);
						}
					}
				}
			}
			if(matchingVariableDeclarations1.size() == 1) {
				LeafMapping mapping = createLeafMapping(matchingVariableDeclarations1.iterator().next(), leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
				addMapping(mapping);
				leaves1.remove(mapping.getFragment1());
			}
		}
	}

	private void checkForMergedVariableDeclaration(AbstractCodeFragment leaf2, List<? extends AbstractCodeFragment> leaves1,
			AbstractCodeMapping mapping, Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic, Set<AbstractCodeFragment> leaves1ToBeRemoved) {
		if(leaf2.getVariableDeclarations().size() > 0 && mapping.getFragment1().getVariableDeclarations().size() == 0 && mapping.getFragment2().getVariableDeclarations().size() > 0) {
			VariableDeclaration declaration2 = leaf2.getVariableDeclarations().get(0);
			AbstractCall call = mapping.getFragment2().invocationCoveringEntireFragment();
			Set<AbstractCodeFragment> matchingVariableDeclarations1 = new LinkedHashSet<>();
			for(AbstractCodeFragment leaf1 : leaves1) {
				if(!alreadyMatched1(leaf1)) {
					if(leaf1.getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration1 = leaf1.getVariableDeclarations().get(0);
						boolean variableRenamed = false;
						for(Replacement r : mapping.getReplacements()) {
							if(r.getBefore().equals(declaration1.getVariableName()) &&
									r.getAfter().equals(declaration2.getVariableName())) {
								variableRenamed = true;
								break;
							}
						}
						boolean equalName = declaration1.getVariableName().equals(declaration2.getVariableName()) &&
								(mapping.getFragment1().getString().startsWith(declaration1.getVariableName() + LANG1.ASSIGNMENT) ||
								(call != null && isStreamOperation(call, StreamOperation.COLLECT)) ||
								mapping.getFragment1().getString().startsWith(declaration1.getVariableName() + ".addAll("));
						if((equalName || variableRenamed) && compatibleDeclarationTypes(declaration1, declaration2)) {
							matchingVariableDeclarations1.add(leaf1);
						}
					}
				}
			}
			if(matchingVariableDeclarations1.size() == 1) {
				AbstractCodeFragment matchingVariableDeclaration1 = matchingVariableDeclarations1.iterator().next();
				LeafMapping newMapping = createLeafMapping(matchingVariableDeclaration1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
				addMapping(newMapping);
				leaves1ToBeRemoved.add(matchingVariableDeclaration1);
				mapping.setMergedVariableDeclaration(true);
			}
			if(matchingVariableDeclarations1.size() == 0) {
				AbstractCodeMapping mappingToBeRemoved = null;
				for(AbstractCodeMapping m : mappings) {
					AbstractCodeFragment leaf1 = m.getFragment1();
					if(leaf1.getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration1 = leaf1.getVariableDeclarations().get(0);
						boolean variableRenamed = false;
						for(Replacement r : mapping.getReplacements()) {
							if(r.getBefore().equals(declaration1.getVariableName()) &&
									r.getAfter().equals(declaration2.getVariableName())) {
								variableRenamed = true;
								break;
							}
						}
						boolean equalName = declaration1.getVariableName().equals(declaration2.getVariableName()) && mapping.getFragment1().getString().startsWith(declaration1.getVariableName() + LANG1.ASSIGNMENT);
						if((equalName || variableRenamed) && sameOrInferredDeclarationTypes(declaration1, declaration2)) {
							matchingVariableDeclarations1.add(leaf1);
							mappingToBeRemoved = m;
						}
					}
				}
				if(matchingVariableDeclarations1.size() == 1) {
					boolean sameVariableName = 
							mappingToBeRemoved.getFragment2().getVariableDeclarations().size() > 0 &&
							mappingToBeRemoved.getFragment2().getVariableDeclarations().get(0).getVariableName().equals(declaration2.getVariableName());
					if(!sameVariableName)
						removeMapping(mappingToBeRemoved);
					AbstractCodeFragment matchingVariableDeclaration1 = matchingVariableDeclarations1.iterator().next();
					LeafMapping newMapping = createLeafMapping(matchingVariableDeclaration1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
					addMapping(newMapping);
					leaves1ToBeRemoved.add(matchingVariableDeclaration1);
				}
			}
		}
	}

	//the declared types of a declaration split into (or merged from) a declaration and an assignment, where an inferred type matches any type, i.e., Java var and C++ auto
	private boolean compatibleDeclarationTypes(VariableDeclaration declaration1, VariableDeclaration declaration2) {
		return sameOrInferredDeclarationTypes(declaration1, declaration2) ||
				(declaration1.getType() != null && declaration2.getType() != null && OperationInvocation.compatibleTypes(declaration1.getType(), declaration2.getType(), classDiff, modelDiff, false));
	}

	//the stricter check for a declaration taken from another mapping, i.e., std::unique_ptr<AutotunerCacheInterface> autotuner_cache; for auto autotuner_cache = ...;
	private static boolean sameOrInferredDeclarationTypes(VariableDeclaration declaration1, VariableDeclaration declaration2) {
		return declaration1.getType() != null && declaration2.getType() != null &&
				(declaration1.getType().equals(declaration2.getType()) || declaration1.getType().isInferred() || declaration2.getType().isInferred());
	}

	private boolean checkForSplitVariableDeclaration(AbstractCodeFragment leaf1, List<? extends AbstractCodeFragment> leaves1, List<? extends AbstractCodeFragment> leaves2,
			AbstractCodeMapping mapping, Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic, Set<AbstractCodeFragment> leaves2ToBeRemoved) {
		if(leaf1.getVariableDeclarations().size() > 0 && mapping.getFragment1().getVariableDeclarations().size() > 0 && mapping.getFragment2().getVariableDeclarations().size() == 0) {
			VariableDeclaration declaration1 = leaf1.getVariableDeclarations().get(0);
			Set<AbstractCodeFragment> matchingVariableDeclarations2 = new LinkedHashSet<>();
			for(AbstractCodeFragment leaf2 : leaves2) {
				if(!alreadyMatched1(leaf2)) {
					if(leaf2.getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration2 = leaf2.getVariableDeclarations().get(0);
						boolean variableRenamed = false;
						for(Replacement r : mapping.getReplacements()) {
							if(r.getBefore().equals(declaration1.getVariableName()) &&
									r.getAfter().equals(declaration2.getVariableName())) {
								variableRenamed = true;
								break;
							}
						}
						boolean equalName = declaration1.getVariableName().equals(declaration2.getVariableName()) &&
								(mapping.getFragment2().getString().startsWith(declaration1.getVariableName() + LANG2.ASSIGNMENT) ||
										mapping.getFragment2().getString().startsWith(declaration1.getVariableName() + ".addAll("));
						//the renamed variable is assigned or passed to the same call, i.e., g = initShortcutsGraph(createGraph()); -> initShortcutsGraph(lg); (graphhopper 7f80425b),
						//unlike isDisabled in ::FillRect(hdc, &rcInner, isDisabled ? ...); (notepad-plus-plus df74c192)
						AbstractCall initializer = declaration1.getInitializer() != null ? declaration1.getInitializer().invocationCoveringEntireFragment() : null;
						AbstractCall call = mapping.getFragment2().invocationCoveringEntireFragment();
						variableRenamed = variableRenamed && ((initializer != null && call != null && initializer.identicalName(call)) || mapping.getFragment2().getString().startsWith(declaration2.getVariableName() + LANG2.ASSIGNMENT) ||
								mapping.getFragment2().getString().startsWith(declaration2.getVariableName() + ".addAll("));
						if((equalName || variableRenamed) && compatibleDeclarationTypes(declaration1, declaration2)) {
							matchingVariableDeclarations2.add(leaf2);
						}
					}
				}
			}
			if(matchingVariableDeclarations2.isEmpty()) {
				//the declaration of the same variable is mapped to the declaration of another variable, i.e., l2_cache; -> autotuner_cache;
				//when auto autotuner_cache = std::make_unique<TieredCache>(...); is split into autotuner_cache; and autotuner_cache = std::make_unique<TieredCache>(...);
				for(AbstractCodeMapping m : new ArrayList<>(mappings)) {
					if(m instanceof LeafMapping && m.getFragment1().getVariableDeclarations().size() > 0 && m.getFragment2().getVariableDeclarations().size() > 0) {
						VariableDeclaration otherDeclaration1 = m.getFragment1().getVariableDeclarations().get(0);
						VariableDeclaration declaration2 = m.getFragment2().getVariableDeclarations().get(0);
						if(declaration2.getVariableName().equals(declaration1.getVariableName()) && !otherDeclaration1.getVariableName().equals(declaration2.getVariableName()) &&
								declaration2.getInitializer() == null && mapping.getFragment2().getString().startsWith(declaration1.getVariableName() + LANG2.ASSIGNMENT) &&
								sameOrInferredDeclarationTypes(declaration1, declaration2)) {
							removeMapping(m);
							//the released declaration can be matched in an extracted method, i.e., int flag; -> int flag = 0; of mca_search_char(c) (less 8a6b8185)
							updateNonMappedLeavesT1(List.of(m.getFragment1()));
							LeafMapping newMapping = createLeafMapping(leaf1, m.getFragment2(), parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
							addMapping(newMapping);
							mapping.setSplitVariableDeclaration(true);
							return true;
						}
					}
				}
				//the declaration released by a merged declaration that took the other declaration it was mapped to, i.e., l2_cache; merged into auto secondary = ...;
				if(container2.getBody() != null) {
					for(AbstractCodeFragment leaf2 : container2.getBody().getCompositeStatement().getLeaves()) {
						if(!leaves2.contains(leaf2) && !alreadyMatched2(leaf2) && leaf2.getVariableDeclarations().size() > 0) {
							VariableDeclaration declaration2 = leaf2.getVariableDeclarations().get(0);
							if(declaration2.getVariableName().equals(declaration1.getVariableName()) && declaration2.getInitializer() == null &&
									mapping.getFragment2().getString().startsWith(declaration1.getVariableName() + LANG2.ASSIGNMENT) &&
									sameOrInferredDeclarationTypes(declaration1, declaration2)) {
								LeafMapping newMapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
								addMapping(newMapping);
								mapping.setSplitVariableDeclaration(true);
								return true;
							}
						}
					}
				}
			}
			if(matchingVariableDeclarations2.size() == 1) {
				AbstractCodeFragment matchingVariableDeclaration2 = matchingVariableDeclarations2.iterator().next();
				LeafMapping newMapping = createLeafMapping(leaf1, matchingVariableDeclaration2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
				addMapping(newMapping);
				leaves2ToBeRemoved.add(matchingVariableDeclaration2);
				mapping.setSplitVariableDeclaration(true);
				return true;
			}
		}
		else if(leaf1.getVariableDeclarations().size() == 0 && mapping.getFragment1().getVariableDeclarations().size() == 0 && mapping.getFragment2().getVariableDeclarations().size() > 0) {
			VariableDeclaration declaration2 = mapping.getFragment2().getVariableDeclarations().get(0);
			AbstractCall call = mapping.getFragment2().invocationCoveringEntireFragment();
			boolean streamCollector = call != null && isStreamOperation(call, StreamOperation.COLLECT);
			List<LeafExpression> patternInstanceExpressions = mapping.getFragment2().getPatternInstanceofExpressions();
			Set<AbstractCodeFragment> matchingVariableDeclarations1 = new LinkedHashSet<>();
			for(AbstractCodeFragment l1 : leaves1) {
				if(!alreadyMatched1(l1)) {
					if(l1.getVariableDeclarations().size() > 0) {
						VariableDeclaration declaration1 = l1.getVariableDeclarations().get(0);
						boolean equalName = declaration1.getVariableName().equals(declaration2.getVariableName()) && !mapping.getFragment1().getString().startsWith(declaration2.getVariableName() + LANG1.ASSIGNMENT);
						if(equalName && declaration1.getType() != null && declaration1.getType().equals(declaration2.getType())) {
							boolean foundInPatternInstance = false;
							for(LeafExpression patternInstanceExpression : patternInstanceExpressions) {
								if(patternInstanceExpression.getString().endsWith(" " + declaration1.getVariableName())) {
									foundInPatternInstance = true;
									break;
								}
							}
							if(!foundInPatternInstance) {
								matchingVariableDeclarations1.add(l1);
							}
						}
					}
				}
			}
			if(matchingVariableDeclarations1.size() == 1 && !streamCollector && mapping.containsCompositeReplacement() == null) {
				return false;
			}
		}
		return true;
	}

	private boolean codeUnderIfMovedUnderElse(TreeSet<LeafMapping> mappingSet) {
		boolean codeUnderIfMovedUnderElse = false;
		for(AbstractCodeMapping m : mappingSet) {
			if(m.getFragment1().getDepth() == m.getFragment2().getDepth() && m.getFragment1().getIndex() == m.getFragment2().getIndex()) {
				break;
			}
			AbstractCodeFragment child1 = m.getFragment1();
			AbstractCodeFragment child2 = m.getFragment2();
			CompositeStatementObject parent1 = child1.getParent();
			CompositeStatementObject parent2 = child2.getParent();
			boolean isUnderIf1 = false;
			boolean isUnderElse1 = false;
			while(parent1 != null) {
				if(parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) ||
						parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) ||
						parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) ||
						parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.WHILE_STATEMENT) ||
						parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.DO_STATEMENT) ||
						parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) ||
						parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) ||
						parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT) ||
						parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.SYNCHRONIZED_STATEMENT)) {
					break;
				}
				if(isIfBranch(child1, parent1)) {
					isUnderIf1 = true;
					break;
				}
				if(isElseBranch(child1, parent1)) {
					isUnderElse1 = true;
					break;
				}
				child1 = parent1;
				parent1 = parent1.getParent();
			}
			boolean isUnderIf2 = false;
			boolean isUnderElse2 = false;
			while(parent2 != null) {
				if(parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) ||
						parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) ||
						parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) ||
						parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.WHILE_STATEMENT) ||
						parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.DO_STATEMENT) ||
						parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) ||
						parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) ||
						parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT) ||
						parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.SYNCHRONIZED_STATEMENT)) {
					break;
				}
				if(isIfBranch(child2, parent2)) {
					isUnderIf2 = true;
					break;
				}
				if(isElseBranch(child2, parent2)) {
					isUnderElse2 = true;
					break;
				}
				child2 = parent2;
				parent2 = parent2.getParent();
			}
			codeUnderIfMovedUnderElse = isUnderIf1 != isUnderIf2 && isUnderElse1 != isUnderElse2;
			if(isUnderElse1 && isUnderElse2) {
				boolean isParentUnderIf1 = false;
				boolean isParentUnderElse1 = false;
				if(parent1.getParent() != null && parent1.getParent().getParent() != null) {
					if(isIfBranch(parent1.getParent(), parent1.getParent().getParent())) {
						isParentUnderIf1 = true;
					}
					else if(isElseBranch(parent1.getParent(), parent1.getParent().getParent())) {
						isParentUnderElse1 = true;
					}
				}
				boolean isParentUnderIf2 = false;
				boolean isParentUnderElse2 = false;
				if(parent2.getParent() != null && parent2.getParent().getParent() != null) {
					if(isIfBranch(parent2.getParent(), parent2.getParent().getParent())) {
						isParentUnderIf2 = true;
					}
					else if(isElseBranch(parent2.getParent(), parent2.getParent().getParent())) {
						isParentUnderElse2 = true;
					}
				}
				codeUnderIfMovedUnderElse = isParentUnderIf1 != isParentUnderIf2 && isParentUnderElse1 != isParentUnderElse2;
			}
			if(codeUnderIfMovedUnderElse) {
				break;
			}
		}
		return codeUnderIfMovedUnderElse;
	}

	private AbstractCodeFragment statementContainingExtractedOperationInvocation() {
		if(operationInvocation == null) {
			return null;
		}
		//Extract Method scenario 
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
		}
		if(nested && parentMapper.getParentMapper() != null) {
			for(AbstractCodeFragment leaf : parentMapper.getParentMapper().getNonMappedLeavesT2()) { 
				AbstractCall call = leaf.invocationCoveringEntireFragment();
				if(call != null && call.matchesOperation(parentMapper.getContainer2(), parentMapper.getParentMapper().getContainer2(), classDiff, modelDiff)) {
					statementContainingOperationInvocation = leaf; 
					break; 
				}
			}
		}
		return statementContainingOperationInvocation;
	}

	private AbstractCodeFragment statementContainingInlinedOperationInvocation() {
		if(operationInvocation == null) {
			return null;
		}
		//Inline Method scenario 
		AbstractCodeFragment statementContainingOperationInvocation = null; 
		for(AbstractCodeFragment leaf : parentMapper.getNonMappedLeavesT1()) { 
			if(leaf.getLocationInfo().subsumes(operationInvocation.getLocationInfo())) { 
				statementContainingOperationInvocation = leaf; 
				break; 
			} 
		} 
		for(AbstractCodeMapping mapping : parentMapper.getMappings()) { 
			if(mapping instanceof LeafMapping) { 
				if(mapping.getFragment1().getLocationInfo().subsumes(operationInvocation.getLocationInfo())) { 
					statementContainingOperationInvocation = mapping.getFragment1(); 
				} 
			} 
		}
		return statementContainingOperationInvocation;
	}

	private AbstractCodeMapping findParentMappingContainingOperationInvocation() {
		if(operationInvocation == null) {
			return null;
		}
		//the call is in the target method of an extracted method (fragment2 side), and in the source method of an inlined method (fragment1 side),
		//and the location of a call on one side may be subsumed by an unrelated statement at the same offsets on the other side of the same file (apollo-client c3fceda8)
		boolean extractScenario = callSiteOperation == null || callSiteOperation == parentMapper.container2;
		boolean inlineScenario = callSiteOperation == null || callSiteOperation == parentMapper.container1;
		AbstractCodeFragment statementContainingOperationInvocation = null; 
		if(extractScenario) {
			//Extract Method scenario 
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
						boolean extractedStatement = parentMapper.extractedStatements.containsKey(this.container2) && parentMapper.extractedStatements.get(this.container2).contains(mapping.getFragment1());
						for(UMLOperationBodyMapper childMapper : parentMapper.getChildMappers()) {
							if(childMapper.mappedFragmentsT1.contains(mapping.getFragment1())) {
								extractedStatement = true;
							}
						}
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
			if(nested && parentMapper.getParentMapper() != null) {
				for(AbstractCodeFragment leaf : parentMapper.getParentMapper().getNonMappedLeavesT2()) { 
					AbstractCall call = leaf.invocationCoveringEntireFragment();
					if(call != null && call.matchesOperation(parentMapper.getContainer2(), parentMapper.getParentMapper().getContainer2(), classDiff, modelDiff)) {
						statementContainingOperationInvocation = leaf; 
						break; 
					}
				}
				for(AbstractCodeMapping mapping : parentMapper.getParentMapper().getMappings()) { 
					if(statementContainingOperationInvocation != null) { 
						if(mapping.getFragment2().equals(statementContainingOperationInvocation.getParent())) { 
							return mapping; 
						} 
						if(statementContainingOperationInvocation.getParent() != null && statementContainingOperationInvocation.getParent().getParent() != null && 
								statementContainingOperationInvocation.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && 
								mapping.getFragment2().equals(statementContainingOperationInvocation.getParent().getParent())) { 
							return mapping; 
						} 
					}
				}
			}
			//check if the parent statement is the body of parentMapper.container2
			if(statementContainingOperationInvocation != null && statementContainingOperationInvocation.getParent() != null && parentMapper.container2.getBody() != null &&
					statementContainingOperationInvocation.getParent().equals(parentMapper.container2.getBody().getCompositeStatement())) {
				return null;
			}
		}
		if(inlineScenario) {
			//Inline Method scenario 
			for(AbstractCodeFragment leaf : parentMapper.getNonMappedLeavesT1()) { 
				if(leaf.getLocationInfo().subsumes(operationInvocation.getLocationInfo())) { 
					statementContainingOperationInvocation = leaf; 
					break; 
				} 
			} 
			for(AbstractCodeMapping mapping : parentMapper.getMappings()) { 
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
		}
		return null; 
	} 

	private boolean duplicateMapping1(AbstractCodeMapping mapping) {
		AbstractCodeFragment fragment1 = null;
		for(AbstractCodeMapping parentMapping : this.getMappings()) {
			if(mapping.getFragment2().equals(parentMapping.getFragment2())) {
				fragment1 = parentMapping.getFragment1();
				break;
			}
		}
		if(fragment1 != null) {
			for(AbstractCodeMapping parentMapping : this.getMappings()) {
				if(parentMapping.getFragment1().equals(fragment1) && !mapping.getFragment2().equals(parentMapping.getFragment2())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean duplicateMapping2(AbstractCodeMapping mapping) {
		AbstractCodeFragment fragment2 = null;
		for(AbstractCodeMapping parentMapping : this.getMappings()) {
			if(mapping.getFragment1().equals(parentMapping.getFragment1())) {
				fragment2 = parentMapping.getFragment2();
				break;
			}
		}
		if(fragment2 != null) {
			for(AbstractCodeMapping parentMapping : this.getMappings()) {
				if(parentMapping.getFragment2().equals(fragment2) && !mapping.getFragment1().equals(parentMapping.getFragment1())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean duplicateMappingInParentMapper(TreeSet<? extends AbstractCodeMapping> mappingSet) {
		if(parentMapper != null) {
			if(mappingSet.size() > 1) {
				Set<AbstractCodeFragment> fragments2 = new LinkedHashSet<>();
				int matchedFragments1 = 0;
				for(AbstractCodeMapping mapping : mappingSet) {
					for(AbstractCodeMapping parentMapping : parentMapper.getMappings()) {
						if(mapping.getFragment1().equals(parentMapping.getFragment1())) {
							fragments2.add(parentMapping.getFragment2());
							matchedFragments1++;
							break;
						}
					}
				}
				if(matchedFragments1 > 1 && fragments2.size() == 1) {
					return true;
				}
				if(matchedFragments1 == 0) {
					Set<AbstractCodeFragment> parents1 = new LinkedHashSet<>();
					for(AbstractCodeMapping mapping : mappingSet) {
						CompositeStatementObject parent1 = mapping.getFragment1().getParent();
						while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
							parent1 = parent1.getParent();
						}
						if(parent1 != null) {
							parents1.add(parent1);
							for(AbstractCodeMapping parentMapping : parentMapper.getMappings()) {
								if(parent1.equals(parentMapping.getFragment1())) {
									fragments2.add(parentMapping.getFragment2());
									matchedFragments1++;
									break;
								}
							}
						}
					}
					if(parents1.size() > 1 && matchedFragments1 > 1 && fragments2.size() == 1) {
						return true;
					}
				}
			}
			else if(mappingSet.size() == 1) {
				AbstractCodeMapping mapping = mappingSet.first();
				if(mapping instanceof CompositeStatementObjectMapping && ((CompositeStatementObjectMapping)mapping).getCompositeChildMatchingScore() == 1.0) {
					return false;
				}
				AbstractCodeFragment fragment2 = null;
				for(AbstractCodeMapping parentMapping : parentMapper.getMappings()) {
					if(mapping.getFragment1().equals(parentMapping.getFragment1())) {
						fragment2 = parentMapping.getFragment2();
						break;
					}
				}
				if(fragment2 != null) {
					for(AbstractCodeMapping parentMapping : parentMapper.getMappings()) {
						if(parentMapping.getFragment2().equals(fragment2) && !mapping.getFragment1().equals(parentMapping.getFragment1()) &&
								!mapping.containsOnlyReplacement(ReplacementType.ARGUMENT_REPLACED_WITH_RETURN_EXPRESSION)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private Set<AbstractCodeMapping> splitToMultipleAssignments(TreeSet<? extends AbstractCodeMapping> mappingSet) {
		if(mappingSet.size() == 1) {
			return Set.of(mappingSet.first());
		}
		if(container1.equals(container2) || (parentMapper != null && !nested)) {
			Set<AbstractCodeMapping> included = new LinkedHashSet<AbstractCodeMapping>();
			VariableDeclaration declaration = null;
			int count = 0;
			for(AbstractCodeMapping mapping : mappingSet) {
				if(mapping.isIdenticalWithExtractedVariable()) {
					included.add(mapping);
					count++;
					for(Refactoring r : mapping.getRefactorings()) {
						if(r instanceof ExtractVariableRefactoring) {
							ExtractVariableRefactoring extract = (ExtractVariableRefactoring)r;
							declaration = extract.getVariableDeclaration();
							break;
						}
					}
				}
				if(declaration != null && mapping.getFragment2().getString().startsWith(declaration.getVariableName())) {
					for(Replacement r : mapping.getReplacements()) {
						if(r instanceof IntersectionReplacement) {
							IntersectionReplacement intersectionReplacement = (IntersectionReplacement)r;
							if(intersectionReplacement.getSubExpressionMappings().size() > 0) {
								included.add(mapping);
								break;
							}
						}
					}
				}
			}
			if(count == 1 && count < included.size()) {
				return included;
			}
		}
		return Set.of(mappingSet.first());
	}

	private Set<AbstractCodeMapping> movedInIfElseIfBranch(TreeSet<? extends AbstractCodeMapping> mappingSet) {
		if(mappingSet.size() == 1) {
			return Set.of(mappingSet.first());
		}
		if(identicalStatementsRemainInBranches(mappingSet, false)) {
			return Set.of(mappingSet.first());
		}
		if(container1.equals(container2) || (parentMapper != null && !nested)) {
			Map<CompositeStatementObject, AbstractCodeMapping> parentMap = new LinkedHashMap<>();
			Map<CompositeStatementObject, AbstractCodeMapping> grandParentMap = new LinkedHashMap<>();
			boolean ifFound = false, elseIfFound = false, elseFound = false, ifBecomingElseIf = false;
			for(AbstractCodeMapping mapping : mappingSet) {
				AbstractCodeFragment fragment = mapping.getFragment2();
				if(fragment.getParent() != null && fragment.getParent().getParent() != null) {
					boolean directlyNested = false;
					boolean isBlock = fragment.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK);
					boolean isWithinIfBranch = isBlock ? isIfBranch(fragment, fragment.getParent()) : isIfBranch(fragment.getParent(), fragment.getParent().getParent());
					if(!isBlock && fragment.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
							fragment.getParent().getStatements().indexOf(fragment) == 0) {
						isWithinIfBranch = true;
						directlyNested = true;
					}
					boolean isWithinElseBranch = isBlock ? isElseBranch(fragment, fragment.getParent()) : isElseBranch(fragment.getParent(), fragment.getParent().getParent());
					if(!isBlock && fragment.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
							fragment.getParent().getStatements().size() == 2 && fragment.getParent().getStatements().indexOf(fragment) == 1) {
						isWithinElseBranch = true;
						directlyNested = true;
					}
					boolean isWithinElseIfBranch = false;
					CompositeStatementObject grandGrandParent = fragment.getParent().getParent().getParent();
					if(grandGrandParent != null) {
						isWithinElseIfBranch = isBlock ? isElseIfBranch(fragment.getParent(), fragment.getParent().getParent()) : isElseIfBranch(fragment.getParent().getParent(), grandGrandParent);
						if(!isBlock && fragment.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
								fragment.getParent().getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
								fragment.getParent().getParent().getStatements().size() == 2 && fragment.getParent().getParent().getStatements().indexOf(fragment.getParent()) == 1) {
							isWithinElseIfBranch = true;
							directlyNested = true;
						}
						if(mapping.getFragment1().getParent() != null) {
							CompositeStatementObject grandParent1 = mapping.getFragment1().getParent().getParent();
							CompositeStatementObject grandParent2 = fragment.getParent().getParent();
							while(grandParent1 != null && grandParent2 != null && grandParent1.getString().equals(grandParent2.getString())) {
								if(ifBecomingElseIf(grandParent1, grandParent2)) {
									ifBecomingElseIf = true;
									isWithinElseIfBranch = true;
									break;
								}
								grandParent1 = grandParent1.getParent();
								grandParent2 = grandParent2.getParent();
							}
						}
					}
					int depthDifference = depthInBody(fragment) - depthInBody(mapping.getFragment1());
					if(isWithinIfBranch && !isWithinElseIfBranch && depthDifference >= 2 - (directlyNested ? 2 : 0)) {
						if(!parentMap.containsKey(fragment.getParent())) {
							parentMap.put(fragment.getParent(), mapping);
							if(!directlyNested) {
								if(grandGrandParent != null && grandGrandParent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
									grandParentMap.put(grandGrandParent, mapping);
								}
								else {
									grandParentMap.put(fragment.getParent().getParent(), mapping);
								}
							}
							ifFound = true;
						}
					}
					else if(isWithinElseIfBranch && depthDifference >= 3 - (directlyNested || ifBecomingElseIf ? 2 : 0)) {
						if(!parentMap.containsKey(fragment.getParent())) {
							parentMap.put(fragment.getParent(), mapping);
							if(!directlyNested) {
								if(grandGrandParent != null && grandGrandParent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
									grandParentMap.put(grandGrandParent, mapping);
								}
								else {
									grandParentMap.put(fragment.getParent().getParent(), mapping);
								}
							}
							elseIfFound = true;
						}
					}
					else if(isWithinElseBranch && depthDifference >= 2 - (directlyNested ? 2 : 0)) {
						if(!parentMap.containsKey(fragment.getParent())) {
							parentMap.put(fragment.getParent(), mapping);
							if(!directlyNested) {
								if(grandGrandParent != null && grandGrandParent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
									grandParentMap.put(grandGrandParent, mapping);
								}
								else {
									grandParentMap.put(fragment.getParent().getParent(), mapping);
								}
							}
							elseFound = true;
						}
					}
				}
			}
			boolean passDueToIfBecomingElseIf = ifBecomingElseIf && mappingSet.size() == parentMap.size();
			boolean elseCondition = false;
			if(!parentMap.values().contains(mappingSet.first())) {
				return Set.of(mappingSet.first());
			}
			if(parentMap.size() == grandParentMap.size()) {
				elseCondition = true;
			}
			else if(grandParentMap.size() == 1 && !(mappingSet.first().getFragment1() instanceof CompositeStatementObject)) {
				CompositeStatementObject grandParent = grandParentMap.keySet().iterator().next();
				if(grandParent.getParent() == null) {
					elseCondition = true;
				}
				else if(isElseBranch(grandParent, grandParent.getParent())) {
					elseCondition = true;
				}
				else if(isIfBranch(grandParent, grandParent.getParent()) && !hasElseBranch(grandParent.getParent()) && !hasElseIfBranch(grandParent.getParent())) {
					int identicalCount = 0;
					for(AbstractCodeMapping mapping : mappingSet) {
						if(mapping.getFragment2().getString().contains(mapping.getFragment1().getString()) || mapping.getFragment1().getString().contains(mapping.getFragment2().getString())) {
							identicalCount++;
						}
					}
					if(identicalCount == 0)
						elseCondition = true;
				}
				else {
					List<CompositeStatementObject> ifParents = extractIfParentsFromBlocks(parentMap.keySet());
					Set<CompositeStatementObject> grandParents = new LinkedHashSet<CompositeStatementObject>();
					for(CompositeStatementObject ifParent : ifParents) {
						CompositeStatementObject parent = ifParent.getParent();
						while(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
							parent = parent.getParent(); 
						}
						if(parent != null) {
							grandParents.add(parent);
						}
					}
					if(container1.getBody() != null && grandParents.size() == 1) {
						CompositeStatementObject grandParent2 = grandParents.iterator().next();
						List<CompositeStatementObject> innerNodes1 = container1.getBody().getCompositeStatement().getInnerNodes();
						for(CompositeStatementObject innerNode1 : innerNodes1) {
							if(innerNode1.getString().equals(grandParent2.getString())) {
								elseCondition = true;
								break;
							}
						}
					}
				}
			}
			if(ifFound && (elseIfFound || (elseFound && elseCondition)) && (ifElseIfChain(parentMap.keySet()) || passDueToIfBecomingElseIf)) {
				Set<String> variableDeclarationNames1 = new LinkedHashSet<>();
				Set<String> variableDeclarationNames2 = new LinkedHashSet<>();
				for(AbstractCodeMapping mapping : parentMap.values()) {
					AbstractCodeFragment fragment1 = mapping.getFragment1();
					AbstractCodeFragment fragment2 = mapping.getFragment2();
					for(VariableDeclaration variable : fragment1.getVariableDeclarations()) {
						variableDeclarationNames1.add(variable.getVariableName());
					}
					for(VariableDeclaration variable : fragment2.getVariableDeclarations()) {
						variableDeclarationNames2.add(variable.getVariableName());
					}
					if(fragment1.assignmentInvocationCoveringEntireStatement() != null || fragment1.assignmentCreationCoveringEntireStatement() != null) {
						if(fragment1.getString().contains(LANG1.ASSIGNMENT)) {
							String assignedVariable = fragment1.getString().substring(0, fragment1.getString().indexOf(LANG1.ASSIGNMENT));
							variableDeclarationNames1.add(assignedVariable);
						}
					}
					if(fragment2.assignmentInvocationCoveringEntireStatement() != null || fragment2.assignmentCreationCoveringEntireStatement() != null) {
						if(fragment2.getString().contains(LANG2.ASSIGNMENT)) {
							String assignedVariable = fragment2.getString().substring(0, fragment2.getString().indexOf(LANG2.ASSIGNMENT));
							variableDeclarationNames2.add(assignedVariable);
						}
					}
				}
				AbstractCodeFragment fragment1 = mappingSet.first().getFragment1();
				boolean ifElseIfChainNestedUnderLoop = nestedUnderLoop(parentMap.keySet());
				boolean fragment1NestedUnderLoop = false;
				AbstractCodeFragment f1 = fragment1;
				while(f1.getParent() != null && f1.getParent().getParent() != null) {
					if(f1.getParent().isLoop() || f1.getParent().getParent().isLoop()) {
						fragment1NestedUnderLoop = true;
						break;
					}
					f1 = f1.getParent();
				}
				if(!(fragment1 instanceof AbstractExpression) && ifElseIfChainNestedUnderLoop == fragment1NestedUnderLoop && variableDeclarationNames1.equals(variableDeclarationNames2)) {
					boolean fragment1IsInsideIfElseIf = false;
					if(fragment1.getParent() != null && fragment1.getParent().getParent() != null) {
						boolean directlyNested = false;
						boolean isBlock = fragment1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK);
						boolean isWithinIfBranch = isBlock ? isIfBranch(fragment1, fragment1.getParent()) : isIfBranch(fragment1.getParent(), fragment1.getParent().getParent());
						if(!isBlock && fragment1.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
								fragment1.getParent().getStatements().indexOf(fragment1) == 0) {
							isWithinIfBranch = true;
							directlyNested = true;
						}
						//boolean isWithinElseBranch = isElseBranch(fragment1.getParent(), fragment1.getParent().getParent());
						//boolean isWithinElseIfBranch = false;
						//if(fragment1.getParent().getParent().getParent() != null) {
						//	isWithinElseIfBranch = isElseIfBranch(fragment1.getParent().getParent(), fragment1.getParent().getParent().getParent());
						//}
						boolean hasElseIfOrElseBranch = false;
						if(!directlyNested)
							hasElseIfOrElseBranch = hasElseBranch(fragment1.getParent().getParent()) || hasElseIfBranch(fragment1.getParent().getParent());
						else
							hasElseIfOrElseBranch = hasElseBranch(fragment1.getParent()) || hasElseIfBranch(fragment1.getParent());
						if(isWithinIfBranch && hasElseIfOrElseBranch) {
							fragment1IsInsideIfElseIf = true;
						}
					}
					if(parentMapper != null && mappingSet.first().getFragment2().getParent() != null && mappingSet.first().getFragment2().getParent().getParent() != null && parentMapper.alreadyMatched2(mappingSet.first().getFragment2().getParent().getParent())) {
						AbstractCodeMapping parentMapping = findParentMappingContainingOperationInvocation();
						if(parentMapping != null && parentMapping.getFragment2().equals(mappingSet.first().getFragment2().getParent().getParent())) {
							fragment1IsInsideIfElseIf = true;
						}
					}
					if(!fragment1IsInsideIfElseIf) {
						return new LinkedHashSet<AbstractCodeMapping>(parentMap.values());
					}
				}
			}
		}
		return Set.of(mappingSet.first());
	}

	//the identical statements of the branches remain in the branches of the other container, i.e., the branches of the conditional are not merged into a single statement
	private boolean identicalStatementsRemainInBranches(TreeSet<? extends AbstractCodeMapping> mappingSet, boolean branchesInFirstContainer) {
		VariableDeclarationContainer otherContainer = branchesInFirstContainer ? container2 : container1;
		if(otherContainer.getBody() == null) {
			return false;
		}
		List<AbstractCodeFragment> otherLeaves = otherContainer.getBody().getCompositeStatement().getLeaves();
		for(AbstractCodeMapping mapping : mappingSet) {
			AbstractCodeFragment branchStatement = branchesInFirstContainer ? mapping.getFragment1() : mapping.getFragment2();
			AbstractCodeFragment statement = branchesInFirstContainer ? mapping.getFragment2() : mapping.getFragment1();
			CompositeStatementObject branchParent = nonBlockParent(branchStatement);
			if(branchParent == null || !branchParent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
				continue;
			}
			for(AbstractCodeFragment otherLeaf : otherLeaves) {
				if(otherLeaf != statement && otherLeaf.getString().equals(branchStatement.getString()) &&
						!(branchesInFirstContainer ? alreadyMatched2(otherLeaf) : alreadyMatched1(otherLeaf))) {
					CompositeStatementObject otherParent = nonBlockParent(otherLeaf);
					if(otherParent != null && otherParent.getString().equals(branchParent.getString())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static CompositeStatementObject nonBlockParent(AbstractCodeFragment fragment) {
		CompositeStatementObject parent = fragment.getParent();
		while(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent = parent.getParent();
		}
		return parent;
	}

	private Set<AbstractCodeMapping> movedOutOfIfElseIfBranch(TreeSet<? extends AbstractCodeMapping> mappingSet) {
		if(mappingSet.size() == 1) {
			return Set.of(mappingSet.first());
		}
		if(identicalStatementsRemainInBranches(mappingSet, true)) {
			return Set.of(mappingSet.first());
		}
		Set<String> commonParameters = container1.commonParameters(container2);
		boolean compatibleSignature = container1.getName().equals(container2.getName()) &&
				commonParameters.size() == Math.min(container1.getParametersWithoutReturnType().size(), container2.getParametersWithoutReturnType().size()) &&
				container1.equalReturnParameter(container2);
		if(container1.equals(container2) || compatibleSignature || (parentMapper != null && !nested)) {
			Map<CompositeStatementObject, AbstractCodeMapping> parentMap = new LinkedHashMap<>();
			Map<CompositeStatementObject, AbstractCodeMapping> grandParentMap = new LinkedHashMap<>();
			Map<AbstractCodeFragment, CompositeStatementObject> ifStatementConditionalExpressions = new LinkedHashMap<>();
			boolean ifFound = false, elseIfFound = false, elseFound = false;
			for(AbstractCodeMapping mapping : mappingSet) {
				AbstractCodeFragment fragment = mapping.getFragment1();
				if(fragment.getParent() != null && fragment.getParent().getParent() != null) {
					boolean directlyNested = false;
					boolean isBlock = fragment.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK);
					boolean isWithinIfBranch = isBlock ? isIfBranch(fragment, fragment.getParent()) : isIfBranch(fragment.getParent(), fragment.getParent().getParent());
					if(!isBlock && fragment.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
							fragment.getParent().getStatements().indexOf(fragment) == 0) {
						isWithinIfBranch = true;
						directlyNested = true;
					}
					boolean isWithinElseBranch = isBlock ? isElseBranch(fragment, fragment.getParent()) : isElseBranch(fragment.getParent(), fragment.getParent().getParent());
					if(!isBlock && fragment.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
							fragment.getParent().getStatements().size() == 2 && fragment.getParent().getStatements().indexOf(fragment) == 1) {
						isWithinElseBranch = true;
						directlyNested = true;
					}
					boolean isWithinElseIfBranch = false;
					CompositeStatementObject grandGrandParent = fragment.getParent().getParent().getParent();
					if(grandGrandParent != null) {
						isWithinElseIfBranch = isBlock ? isElseIfBranch(fragment.getParent(), fragment.getParent().getParent()) : isElseIfBranch(fragment.getParent().getParent(), grandGrandParent);
						if(!isBlock && fragment.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
								fragment.getParent().getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
								fragment.getParent().getParent().getStatements().size() == 2 && fragment.getParent().getParent().getStatements().indexOf(fragment.getParent()) == 1) {
							isWithinElseIfBranch = true;
							directlyNested = true;
						}
					}
					int depthDifference = depthInBody(fragment) - depthInBody(mapping.getFragment2());
					if(isWithinIfBranch && !isWithinElseIfBranch && depthDifference >= 2 - (directlyNested ? 2 : 0)) {
						if(!parentMap.containsKey(fragment.getParent())) {
							parentMap.put(fragment.getParent(), mapping);
							if(!directlyNested) {
								if(grandGrandParent != null && grandGrandParent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
									grandParentMap.put(grandGrandParent, mapping);
								}
								else {
									grandParentMap.put(fragment.getParent().getParent(), mapping);
								}
							}
							ifFound = true;
						}
					}
					else if(isWithinElseIfBranch && depthDifference >= 3 - (directlyNested ? 2 : 0)) {
						if(!parentMap.containsKey(fragment.getParent())) {
							parentMap.put(fragment.getParent(), mapping);
							if(!directlyNested) {
								if(grandGrandParent != null && grandGrandParent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
									grandParentMap.put(grandGrandParent, mapping);
								}
								else {
									grandParentMap.put(fragment.getParent().getParent(), mapping);
								}
							}
							elseIfFound = true;
						}
					}
					else if(isWithinElseBranch && depthDifference >= 2 - (directlyNested ? 2 : 0)) {
						if(!parentMap.containsKey(fragment.getParent())) {
							parentMap.put(fragment.getParent(), mapping);
							if(!directlyNested) {
								if(grandGrandParent != null && grandGrandParent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
									grandParentMap.put(grandGrandParent, mapping);
								}
								else {
									grandParentMap.put(fragment.getParent().getParent(), mapping);
								}
							}
							elseFound = true;
						}
					}
				}
				if(fragment instanceof AbstractExpression) {
					CompositeStatementObject owner = ((AbstractExpression) fragment).getOwner();
					if(owner != null && owner.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
						ifStatementConditionalExpressions.put(fragment, owner);
					}
				}
			}
			boolean parentIfElseIfChain = ifElseIfChain(parentMap.keySet());
			boolean grandParentIfElseIfChain = parentMapper == null && Math.abs(parentMap.size()-grandParentMap.size()) <= 1 && ifElseIfChain(grandParentMap.keySet()) && !parentIfElseIfChain;
			if(grandParentIfElseIfChain) {
				//check if any of the mappings has an identical parent
				Map<AbstractCodeMapping, Set<ReplacementType>> replacementTypes = new LinkedHashMap<>();
				for(AbstractCodeMapping mapping : mappingSet) {
					AbstractCodeFragment fragment1 = mapping.getFragment1();
					AbstractCodeFragment fragment2 = mapping.getFragment2();
					CompositeStatementObject parent1 = fragment1.getParent();
					CompositeStatementObject parent2 = fragment2.getParent();
					while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
						parent1 = parent1.getParent(); 
					}
					while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
						parent2 = parent2.getParent(); 
					}
					if(parent1 != null && parent2 != null && parent1.getString().equals(parent2.getString())) {
						grandParentIfElseIfChain = false;
						break;
					}
					if(parent1 != null && parent2 != null) {
						String s1 = parent1.getString();
						String s2 = parent2.getString();
						if(s1.endsWith(")") && s2.endsWith(")") && (s2.startsWith(s1.substring(0, s1.length()-1)) || s1.startsWith(s2.substring(0, s2.length()-1)))) {
							grandParentIfElseIfChain = false;
							break;
						}
					}
					if(!mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
						replacementTypes.put(mapping, mapping.getReplacementTypes());
					}
				}
				if(replacementTypes.size() == mappingSet.size()) {
					Set<ReplacementType> first = null;
					for(AbstractCodeMapping key : replacementTypes.keySet()) {
						Set<ReplacementType> keyReplacementTypes = replacementTypes.get(key);
						if(first == null) {
							first = keyReplacementTypes;
						}
						else if(!first.equals(keyReplacementTypes) && !first.containsAll(keyReplacementTypes) && !keyReplacementTypes.containsAll(first)) {
							grandParentIfElseIfChain = false;
							break;
						}
					}
				}
			}
			if(parentIfElseIfChain && ifFound && elseFound && mappingSet.first().getFragment2().getTernaryOperatorExpressions().size() > 0) {
				return new LinkedHashSet<AbstractCodeMapping>(mappingSet);
			}
			boolean nestedTernary = mappingSet.first().getFragment2().getTernaryOperatorExpressions().size() > 1;
			if(ifFound && (elseIfFound || (elseFound && parentMap.size() == grandParentMap.size()) || grandParentIfElseIfChain || nestedTernary) && (parentIfElseIfChain || grandParentIfElseIfChain)) {
				Set<String> variableDeclarationNames1 = new LinkedHashSet<>();
				Set<String> variableDeclarationNames2 = new LinkedHashSet<>();
				for(AbstractCodeMapping mapping : parentMap.values()) {
					AbstractCodeFragment fragment1 = mapping.getFragment1();
					AbstractCodeFragment fragment2 = mapping.getFragment2();
					for(VariableDeclaration variable : fragment1.getVariableDeclarations()) {
						variableDeclarationNames1.add(variable.getVariableName());
					}
					for(VariableDeclaration variable : fragment2.getVariableDeclarations()) {
						variableDeclarationNames2.add(variable.getVariableName());
					}
					if(fragment1.assignmentInvocationCoveringEntireStatement() != null || fragment1.assignmentCreationCoveringEntireStatement() != null ||
							fragment1.assignmentTernaryOperatorCoveringEntireStatement() != null) {
						if(fragment1.getString().contains(LANG1.ASSIGNMENT)) {
							String assignedVariable = fragment1.getString().substring(0, fragment1.getString().indexOf(LANG1.ASSIGNMENT));
							variableDeclarationNames1.add(assignedVariable);
						}
					}
					if(fragment2.assignmentInvocationCoveringEntireStatement() != null || fragment2.assignmentCreationCoveringEntireStatement() != null ||
							fragment2.assignmentTernaryOperatorCoveringEntireStatement() != null) {
						if(fragment2.getString().contains(LANG2.ASSIGNMENT)) {
							String assignedVariable = fragment2.getString().substring(0, fragment2.getString().indexOf(LANG2.ASSIGNMENT));
							variableDeclarationNames2.add(assignedVariable);
						}
					}
				}
				AbstractCodeFragment fragment2 = mappingSet.first().getFragment2();
				boolean ifElseIfChainNestedUnderLoop = nestedUnderLoop(parentMap.keySet());
				boolean fragment2NestedUnderLoop = false;
				AbstractCodeFragment f2 = fragment2;
				while(f2.getParent() != null && f2.getParent().getParent() != null) {
					if(f2.getParent().isLoop() || f2.getParent().getParent().isLoop()) {
						fragment2NestedUnderLoop = true;
						break;
					}
					f2 = f2.getParent();
				}
				if(!(fragment2 instanceof AbstractExpression) && ifElseIfChainNestedUnderLoop == fragment2NestedUnderLoop && variableDeclarationNames1.equals(variableDeclarationNames2)) {
					boolean fragment2IsInsideIfElseIf = false;
					if(fragment2.getParent() != null && fragment2.getParent().getParent() != null) {
						boolean directlyNested = false;
						boolean isBlock = fragment2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK);
						boolean isWithinIfBranch = isBlock ? isIfBranch(fragment2, fragment2.getParent()) : isIfBranch(fragment2.getParent(), fragment2.getParent().getParent());
						if(!isBlock && fragment2.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
								fragment2.getParent().getStatements().indexOf(fragment2) == 0) {
							isWithinIfBranch = true;
							directlyNested = true;
						}
						//boolean isWithinElseBranch = isElseBranch(fragment2.getParent(), fragment2.getParent().getParent());
						//boolean isWithinElseIfBranch = false;
						//if(fragment2.getParent().getParent().getParent() != null) {
						//	isWithinElseIfBranch = isElseIfBranch(fragment2.getParent().getParent(), fragment2.getParent().getParent().getParent());
						//}
						boolean hasElseIfOrElseBranch = false;
						if(!directlyNested)
							hasElseIfOrElseBranch = hasElseBranch(fragment2.getParent().getParent()) || hasElseIfBranch(fragment2.getParent().getParent());
						else
							hasElseIfOrElseBranch = hasElseBranch(fragment2.getParent()) || hasElseIfBranch(fragment2.getParent());
						if(isWithinIfBranch && hasElseIfOrElseBranch) {
							fragment2IsInsideIfElseIf = true;
						}
					}
					if(parentMapper != null && mappingSet.first().getFragment1().getParent() != null && mappingSet.first().getFragment1().getParent().getParent() != null && parentMapper.alreadyMatched1(mappingSet.first().getFragment1().getParent().getParent())) {
						AbstractCodeMapping parentMapping = findParentMappingContainingOperationInvocation();
						if(parentMapping != null && parentMapping.getFragment1().equals(mappingSet.first().getFragment1().getParent().getParent())) {
							fragment2IsInsideIfElseIf = true;
						}
					}
					if(!fragment2IsInsideIfElseIf || grandParentIfElseIfChain) {
						return new LinkedHashSet<AbstractCodeMapping>(parentMap.values());
					}
				}
			}
			if(initializersMergedToVariableDeclaration(mappingSet)) {
				return new LinkedHashSet<AbstractCodeMapping>(mappingSet);
			}
			if(ifStatementConditionalExpressions.size() == mappingSet.size()) {
				boolean invalid = false;
				for(Refactoring r : refactorings) {
					if(r instanceof ExtractVariableRefactoring) {
						ExtractVariableRefactoring extract = (ExtractVariableRefactoring)r;
						if(mappingSet.first().getFragment2().getVariableDeclarations().contains(extract.getVariableDeclaration())) {
							invalid = true;
							break;
						}
					}
				}
				if(!invalid) {
					return new LinkedHashSet<AbstractCodeMapping>(mappingSet);
				}
			}
		}
		return Set.of(mappingSet.first());
	}

	private boolean initializersMergedToVariableDeclaration(TreeSet<? extends AbstractCodeMapping> mappingSet) {
		if(mappingSet.size() > 1) {
			VariableDeclaration variableDeclaration = null;
			int matches = 0;
			for(AbstractCodeMapping mapping : mappingSet) {
				if(mapping.getFragment2().getVariableDeclarations().size() > 0) {
					if(variableDeclaration == null) {
						variableDeclaration = mapping.getFragment2().getVariableDeclarations().get(0);
						String fragment1 = mapping.getFragment1().getString();
						if(variableDeclaration.getInitializer() != null) {
							if(fragment1.equals(variableDeclaration.getVariableName() + LANG1.ASSIGNMENT + variableDeclaration.getInitializer().getString() + LANG1.STATEMENT_TERMINATION)) {
								matches++;
							}
						}
					}
					else if(variableDeclaration.equals(mapping.getFragment2().getVariableDeclarations().get(0))) {
						String fragment1 = mapping.getFragment1().getString();
						if(variableDeclaration.getInitializer() != null) {
							if(fragment1.equals(variableDeclaration.getVariableName() + LANG1.ASSIGNMENT + variableDeclaration.getInitializer().getString() + LANG1.STATEMENT_TERMINATION)) {
								matches++;
							}
						}
					}
				}
			}
			return matches == mappingSet.size();
		}
		return false;
	}

	private boolean nestedUnderLoop(Set<CompositeStatementObject> blocks) {
		List<CompositeStatementObject> ifParents = extractIfParentsFromBlocks(blocks);
		if(ifParents.size() > 0) {
			CompositeStatementObject firstParent = ifParents.get(0);
			while(firstParent.getParent() != null && firstParent.getParent().getParent() != null) {
				if(firstParent.getParent().isLoop() || firstParent.getParent().getParent().isLoop()) {
					return true;
				}
				firstParent = firstParent.getParent();
			}
		}
		return false;
	}

	private boolean ifElseIfChain(Set<CompositeStatementObject> blocks) {
		//sort by start offset
		List<CompositeStatementObject> ifParents = extractIfParentsFromBlocks(blocks);
		int chainMatches = 0;
		for(int i=0; i<ifParents.size()-1; i++) {
			CompositeStatementObject current = ifParents.get(i);
			CompositeStatementObject next = ifParents.get(i+1);
			if(current.getStatements().contains(next) || current.equals(next)) {
				chainMatches++;
			}
		}
		return chainMatches == ifParents.size()-1;
	}

	private List<CompositeStatementObject> extractIfParentsFromBlocks(Set<CompositeStatementObject> blocks) {
		List<CompositeStatementObject> ifParents = new ArrayList<>();
		for(CompositeStatementObject block : blocks) {
			CompositeStatementObject parent = block.getParent();
			if(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
				if(ifParents.isEmpty()) {
					ifParents.add(parent);
				}
				else {
					int index=0;
					for(CompositeStatementObject ifParent : ifParents) {
						if(parent.getLocationInfo().getStartOffset() < ifParent.getLocationInfo().getStartOffset()) {
							break;
						}
						index++;
					}
					ifParents.add(index, parent);
				}
			}
		}
		return ifParents;
	}

	private boolean isScopedMatch(AbstractCodeMapping startMapping, AbstractCodeMapping endMapping, AbstractCodeMapping parentMapping) {
		if(parentMapper != null && (multipleCallsToExtractedOrInlinedMethod() || nested || competesWithChildMapperOfParent())) {
			return (startMapping != null && endMapping != null && (mappings.size() > 1 || startMapping.equals(endMapping))) || parentMapping != null;
		}
		return false;
	}

	//another method was extracted from the same method, or inlined to the same method, and may match the same statements,
	//unlike TryGetAlbedoMap() extracted from FillProperties(), when ExportPBRMetallicRoughness() is inlined to FillProperties() (cvr-sdk-unity f0a0c3a1)
	private boolean competesWithChildMapperOfParent() {
		for(UMLOperationBodyMapper childMapper : parentMapper.getChildMappers()) {
			if(childMapper.container1.equals(container1) || childMapper.container2.equals(container2)) {
				return true;
			}
		}
		return false;
	}

	//the method is called again later, and the statement is outside the scope of this call, but directly in the scope of the later call,
	//i.e., const urlAfterAction = this.#page.url(); does not belong to the call in if(this.#dialogOpened), but to the call at the end of the method (chrome-devtools-mcp f6a12be0)
	private boolean withinScopeOfLaterCall(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2, AbstractCodeMapping parentMapping) {
		if(parentMapping == null || callSiteOperation == null || !multipleCallsToExtractedOrInlinedMethod()) {
			return false;
		}
		boolean extracted = callsToExtractedMethod > 1;
		Function<AbstractCodeMapping, AbstractCodeFragment> statementSide = extracted ? AbstractCodeMapping::getFragment1 : AbstractCodeMapping::getFragment2;
		Function<AbstractCodeMapping, AbstractCodeFragment> callSide = extracted ? AbstractCodeMapping::getFragment2 : AbstractCodeMapping::getFragment1;
		AbstractCodeFragment statement = extracted ? leaf1 : leaf2;
		if(statementSide.apply(parentMapping).getLocationInfo().subsumes(statement.getLocationInfo())) {
			return false;
		}
		VariableDeclarationContainer calledOperation = extracted ? container2 : container1;
		for(AbstractCall call : callSiteOperation.getAllOperationInvocations()) {
			if(call.getLocationInfo().getStartOffset() > operationInvocation.getLocationInfo().getStartOffset() &&
					call.matchesOperation(calledOperation, callSiteOperation, classDiff, modelDiff)) {
				AbstractCodeMapping scope = null;
				for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
					if(mapping instanceof CompositeStatementObjectMapping && callSide.apply(mapping).getLocationInfo().subsumes(call.getLocationInfo()) &&
							(scope == null || callSide.apply(scope).getLocationInfo().subsumes(callSide.apply(mapping).getLocationInfo()))) {
						scope = mapping;
					}
				}
				if(scope == null ? LeafMapping.directlyWithinMethodBody(statement) : directlyWithin(statement, statementSide.apply(scope))) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean directlyWithin(AbstractCodeFragment statement, AbstractCodeFragment composite) {
		CompositeStatementObject parent = statement.getParent();
		return parent != null && (parent.equals(composite) ||
				(parent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && composite.equals(parent.getParent())));
	}

	private boolean multipleCallsToExtractedOrInlinedMethod() {
		return callsToExtractedMethod > 1 || callsToInlinedMethod > 1;
	}

	//the extracted or inlined method returns the initializer of the variable replaced with, or replacing the call of the method,
	//i.e., Add(clothing1); -> Add(CreateSkirtsButton()); with return new ButtonViewModel { ... }; (3D-Virtual-Fitting-Room bda70cc8)
	private static boolean initializerReturned(AbstractCodeFragment declaration, String variableName, AbstractCodeFragment returnStatement, Constants LANG) {
		return declaration.getVariableDeclarations().size() == 1 && declaration.getVariableDeclarations().get(0).getVariableName().equals(variableName) &&
				returnStatement.getString().startsWith(LANG.RETURN_SPACE);
	}

	private static boolean containsNestedCode(AbstractCodeFragment statement, AbstractCodeFragment nested) {
		LocationInfo statementLocation = statement.getLocationInfo();
		LocationInfo nestedLocation = nested.getLocationInfo();
		return statementLocation.subsumes(nestedLocation) && !nestedLocation.subsumes(statementLocation);
	}

	private boolean isWithinScope(AbstractCodeMapping startMapping, AbstractCodeMapping endMapping, AbstractCodeMapping parentMapping, AbstractCodeMapping mappingToCheck,
			Set<VariableDeclaration> referencedVariableDeclarations1, Set<VariableDeclaration> referencedVariableDeclarations2) {
		if(parentMapper != null && (multipleCallsToExtractedOrInlinedMethod() || nested || competesWithChildMapperOfParent())) {
			if(startMapping != null && endMapping != null) {
				//the scope is defined by code nested in the statement, i.e., the lambda of method.getParameters().stream()\n.noneMatch(param -> typeNameEquals(param.asType(), HIB_KEYED_PAGE)),
				//which starts in the line after the statement (hibernate-orm 15a2d5cb)
				if(mappingToCheck instanceof LeafMapping && containsNestedCode(mappingToCheck.getFragment1(), startMapping.getFragment1()) &&
						containsNestedCode(mappingToCheck.getFragment2(), startMapping.getFragment2())) {
					return true;
				}
				List<VariableDeclaration> variableDeclarations1 = mappingToCheck.getFragment1().getVariableDeclarations();
				List<VariableDeclaration> variableDeclarations2 = mappingToCheck.getFragment2().getVariableDeclarations();
				if(variableDeclarations1.size() > 0 && referencedVariableDeclarations1.containsAll(variableDeclarations1) &&
						variableDeclarations2.size() > 0 && referencedVariableDeclarations2.containsAll(variableDeclarations2)) {
					return true;
				}
				if(startMapping.equals(endMapping)) {
					if(startMapping.getReplacements().stream().anyMatch(replacement ->
							initializerReturned(mappingToCheck.getFragment1(), replacement.getBefore(), mappingToCheck.getFragment2(), LANG2) ||
							initializerReturned(mappingToCheck.getFragment2(), replacement.getAfter(), mappingToCheck.getFragment1(), LANG1))) {
						return true;
					}
					if(callsToExtractedMethod > 0) {
						boolean isNextStatement = mappingToCheck.getFragment1().getLocationInfo().getStartLine() == startMapping.getFragment1().getLocationInfo().getEndLine() + 1 &&
								mappingToCheck.getFragment2().getLocationInfo().getStartLine() == startMapping.getFragment2().getLocationInfo().getEndLine() + 1;
						boolean isAfterNextStatement = mappingToCheck.getFragment1().getLocationInfo().getStartLine() == startMapping.getFragment1().getLocationInfo().getEndLine() + 2 &&
								mappingToCheck.getFragment2().getLocationInfo().getStartLine() == startMapping.getFragment2().getLocationInfo().getEndLine() + 1;
						if(isNextStatement || isAfterNextStatement) {
							return true;
						}
						if(parentMapping != null) {
							return mappingToCheck.getFragment1().getLocationInfo().getStartLine() >= parentMapping.getFragment1().getLocationInfo().getStartLine() &&
									mappingToCheck.getFragment1().getLocationInfo().getStartLine() <= parentMapping.getFragment1().getLocationInfo().getEndLine();
						}
						AbstractCodeFragment statementContainingOperationInvocation = statementContainingExtractedOperationInvocation();
						if(statementContainingOperationInvocation != null) {
							//this code assumes that the extracted statements should be before the call to the extracted method
							AbstractCodeMapping newEndMapping = null;
							for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
								if(mapping.getFragment2().equals(statementContainingOperationInvocation)) {
									break;
								}
								if(mapping.getFragment2().getLocationInfo().getStartLine() > statementContainingOperationInvocation.getLocationInfo().getStartLine()) {
									newEndMapping = mapping;
									break;
								}
							}
							if(newEndMapping != null) {
								return mappingToCheck.getFragment1().getLocationInfo().getStartLine() >= startMapping.getFragment1().getLocationInfo().getStartLine() &&
										mappingToCheck.getFragment1().getLocationInfo().getStartLine() <= newEndMapping.getFragment1().getLocationInfo().getStartLine();
							}
							if(parentMapper.getMappings().size() > callsToExtractedMethod) {
								//but the extracted statements could be after the call to the extracted method
								for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
									if(mapping.getFragment2().equals(statementContainingOperationInvocation)) {
										continue;//continue to the next mapping
									}
									if(mapping.getFragment2().getLocationInfo().getStartLine() > statementContainingOperationInvocation.getLocationInfo().getStartLine()) {
										newEndMapping = mapping;
										break;
									}
								}
								if(newEndMapping != null) {
									return mappingToCheck.getFragment1().getLocationInfo().getStartLine() >= startMapping.getFragment1().getLocationInfo().getStartLine() &&
											mappingToCheck.getFragment1().getLocationInfo().getStartLine() <= newEndMapping.getFragment1().getLocationInfo().getStartLine();
								}
							}
						}
						return mappingToCheck.getFragment1().getLocationInfo().getStartLine() >= startMapping.getFragment1().getLocationInfo().getStartLine() &&
								mappingToCheck.getFragment1().getLocationInfo().getStartLine() <= endMapping.getFragment1().getLocationInfo().getStartLine();
					}
					else {
						boolean isNextStatement = mappingToCheck.getFragment2().getLocationInfo().getStartLine() == startMapping.getFragment2().getLocationInfo().getEndLine() + 1;
						boolean isAfterNextStatement = mappingToCheck.getFragment2().getLocationInfo().getStartLine() == startMapping.getFragment2().getLocationInfo().getEndLine() + 2;
						if(isNextStatement || isAfterNextStatement) {
							return true;
						}
						if(parentMapping != null) {
							return mappingToCheck.getFragment2().getLocationInfo().getStartLine() >= parentMapping.getFragment2().getLocationInfo().getStartLine() &&
									mappingToCheck.getFragment2().getLocationInfo().getStartLine() <= parentMapping.getFragment2().getLocationInfo().getEndLine();
						}
						/*AbstractCodeFragment statementContainingOperationInvocation = statementContainingInlinedOperationInvocation();
						if(statementContainingOperationInvocation != null) {
							AbstractCodeMapping newEndMapping = null;
							for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
								if(mapping.getFragment1().getLocationInfo().getStartLine() > statementContainingOperationInvocation.getLocationInfo().getStartLine()) {
									newEndMapping = mapping;
									break;
								}
							}
							if(newEndMapping != null) {
								return mappingToCheck.getFragment2().getLocationInfo().getStartLine() >= startMapping.getFragment2().getLocationInfo().getStartLine() &&
										mappingToCheck.getFragment2().getLocationInfo().getStartLine() <= newEndMapping.getFragment2().getLocationInfo().getStartLine();
							}
						}*/
						return mappingToCheck.getFragment2().getLocationInfo().getStartLine() >= startMapping.getFragment2().getLocationInfo().getStartLine() &&
								mappingToCheck.getFragment2().getLocationInfo().getStartLine() <= endMapping.getFragment2().getLocationInfo().getStartLine();
					}
				}
				if(mappingToCheck.getFragment2().getLocationInfo().getStartLine() >= startMapping.getFragment2().getLocationInfo().getStartLine() &&
						mappingToCheck.getFragment2().getLocationInfo().getStartLine() <= endMapping.getFragment2().getLocationInfo().getStartLine()) {
					return mappingToCheck.getFragment1().getLocationInfo().getStartLine() >= startMapping.getFragment1().getLocationInfo().getStartLine() &&
							mappingToCheck.getFragment1().getLocationInfo().getStartLine() <= endMapping.getFragment1().getLocationInfo().getStartLine();
				}
				if(mappingToCheck instanceof CompositeStatementObjectMapping) {
					CompositeStatementObject comp1 = (CompositeStatementObject)mappingToCheck.getFragment1();
					CompositeStatementObject comp2 = (CompositeStatementObject)mappingToCheck.getFragment2();
					if(!comp1.getLocationInfo().subsumes(startMapping.getFragment1().getLocationInfo()) && comp2.getLocationInfo().subsumes(startMapping.getFragment2().getLocationInfo())) {
						return false;
					}
				}
			}
			else if(parentMapping != null) {
				if(mappingToCheck instanceof LeafMapping && mappingToCheck.getFragment1().getString().equals(mappingToCheck.getFragment2().getString()) &&
						withinScopeOfLaterCall(mappingToCheck.getFragment1(), mappingToCheck.getFragment2(), parentMapping)) {
					return false;
				}
				if(callsToInlinedMethod > 0) {
					//the mirror of the Extract Method scenario below, as the inlined statements are on the side of fragment2
					if(mappingToCheck.getFragment1().getLocationInfo().getStartLine() >= parentMapping.getFragment1().getLocationInfo().getStartLine() &&
							mappingToCheck.getFragment1().getLocationInfo().getStartLine() <= parentMapping.getFragment1().getLocationInfo().getEndLine()) {
						return mappingToCheck.getFragment2().getLocationInfo().getStartLine() >= parentMapping.getFragment2().getLocationInfo().getStartLine() &&
								mappingToCheck.getFragment2().getLocationInfo().getStartLine() <= parentMapping.getFragment2().getLocationInfo().getEndLine();
					}
				}
				else if(mappingToCheck.getFragment2().getLocationInfo().getStartLine() >= parentMapping.getFragment2().getLocationInfo().getStartLine() &&
						mappingToCheck.getFragment2().getLocationInfo().getStartLine() <= parentMapping.getFragment2().getLocationInfo().getEndLine()) {
					return mappingToCheck.getFragment1().getLocationInfo().getStartLine() >= parentMapping.getFragment1().getLocationInfo().getStartLine() &&
							mappingToCheck.getFragment1().getLocationInfo().getStartLine() <= parentMapping.getFragment1().getLocationInfo().getEndLine();
				}
			}
		}
		return true;
	}

	private boolean allUnderTheSameParent(Set<? extends AbstractCodeMapping> mappings) {
		CompositeStatementObject parent1 = null;
		CompositeStatementObject parent2 = null;
		CompositeStatementObject parentWithSkippedTryBlocks1 = null;
		CompositeStatementObject parentWithSkippedTryBlocks2 = null;
		Set<AbstractCodeMapping> commonParentMappings = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : mappings) {
			if(parent1 == null && parent2 == null) {
				parent1 = mapping.getFragment1().getParent();
				if(parent1 != null && parent1.getParent() != null && parent1.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT)) {
					parentWithSkippedTryBlocks1 = parent1.getParent().getParent();
				}
				else {
					parentWithSkippedTryBlocks1 = parent1;
				}
				parent2 = mapping.getFragment2().getParent();
				if(parent2 != null && parent2.getParent() != null && parent2.getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT)) {
					parentWithSkippedTryBlocks2 = parent2.getParent().getParent();
				}
				else {
					parentWithSkippedTryBlocks2 = parent2;
				}
				commonParentMappings.add(mapping);
			}
			else if(parent1 != null && parent2 != null && parent1.equals(mapping.getFragment1().getParent()) && parent2.equals(mapping.getFragment2().getParent())) {
				commonParentMappings.add(mapping);
			}
			else if(parentWithSkippedTryBlocks1 != null && parentWithSkippedTryBlocks2 != null &&
					parentWithSkippedTryBlocks1.equals(mapping.getFragment1().getParent()) && parentWithSkippedTryBlocks2.equals(mapping.getFragment2().getParent())) {
				commonParentMappings.add(mapping);
			}
			else if(parent1 != null && parent2 != null && (parent1.equals(mapping.getFragment1().getParent()) || parent2.equals(mapping.getFragment2().getParent()))) {
				if(mapping.getFragment1().getVariableDeclarations().size() != mapping.getFragment2().getVariableDeclarations().size()) {
					commonParentMappings.add(mapping);
				}
			}
		}
		return mappings.size() > 1 && mappings.equals(commonParentMappings);
	}

	private interface CandidateMapper {
		//null, when the statements do not match
		LeafMapping map(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) throws RefactoringMinerTimedOutException;
	}

	//the parents of a better match are closer, i.e., ioState &= ~READ_SCHEDULED; belongs to the unchanged else if (--numOutstandingReads == 0) and not to the added if ((flags & Native.IORING_CQE_F_MORE) == 0) (netty #1197),
	//and they are identical at all levels, when another old statement takes the new statement,
	//i.e., throw ue; remains in the first catch block, although throw ue; within the if of the second catch block has closer parents (jetty 9c168866),
	//unless the best mapping of the old statement is already reserved for another statement, i.e., nodeTextIndex++; does not fall back to the counterpart of another nodeTextIndex++; (javaparser 88279006)
	private static boolean closerParents(LeafMapping alternative, LeafMapping mapping, boolean sameFragment1) {
		return alternative.levelParentEditDistanceSum() < mapping.levelParentEditDistanceSum() && (!sameFragment1 || alternative.levelParentEditDistanceSum() == 0);
	}

	//the best mapping of identical statements, which is not reserved for another identical statement
	private LeafMapping firstWithoutBetterIdenticalMatch(TreeSet<LeafMapping> mappingSet, boolean sameFragment1, List<? extends AbstractCodeFragment> leaves1, List<? extends AbstractCodeFragment> leaves2,
			Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic) throws RefactoringMinerTimedOutException {
		return firstWithoutBetterMatch(mappingSet, sameFragment1, true, leaves1, leaves2,
				(l1, l2) -> l1.getString().equals(l2.getString()) ? createLeafMapping(l1, l2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic) :
					sameStatementInKotlin(l1, l2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic));
	}

	//the best mapping, whose repeated statement does not match better another statement, which is not matched yet and has no better match itself,
	//i.e., System.err.println("AVL Tree failed."); matches System.err.println(testable.getName() + " failed."); and not the added System.err.println(testable.getInput()); (java-algorithms-implementation ab98bcac)
	private LeafMapping firstWithoutBetterMatch(TreeSet<LeafMapping> mappingSet, boolean sameFragment1, boolean identicalStatements, List<? extends AbstractCodeFragment> leaves1, List<? extends AbstractCodeFragment> leaves2,
			CandidateMapper candidateMapper) throws RefactoringMinerTimedOutException {
		if(allUnderTheSameParent(mappingSet)) {
			return mappingSet.first();
		}
		for(LeafMapping mapping : mappingSet) {
			//an assignment, whose best mapping is reserved for another statement, does not fall back to an unrelated assignment,
			//i.e., self.observe_steps = hparams["observe_steps"] and self.trainer = opt.get_train_op(...) (texar f5a2b259)
			if((mapping == mappingSet.first() || !LeafMapping.unrelatedAssignments(mapping.getFragment1(), mapping.getFragment2())) &&
					!hasBetterMatch(mapping, mappingSet, sameFragment1, identicalStatements, sameFragment1 ? leaves1 : leaves2, candidateMapper)) {
				return mapping;
			}
		}
		return null;
	}

	private boolean hasBetterMatch(LeafMapping mapping, TreeSet<LeafMapping> mappingSet, boolean sameFragment1, boolean identicalStatements, List<? extends AbstractCodeFragment> leaves,
			CandidateMapper candidateMapper) throws RefactoringMinerTimedOutException {
		Comparator<? super LeafMapping> comparator = mappingSet.comparator() != null ? mappingSet.comparator() : Comparator.<LeafMapping>naturalOrder();
		for(AbstractCodeFragment other : leaves) {
			if(other.equals(sameFragment1 ? mapping.getFragment1() : mapping.getFragment2()) || (sameFragment1 ? alreadyMatched1(other) : alreadyMatched2(other))) {
				continue;
			}
			//a statement is not reserved for a match, in which everything is replaced, i.e., furthestLeftIndex = i; -> furthestLimits.r = hLimits.end; (Chart.js 7e5e29e3)
			if(!(sameFragment1 ? LeafMapping.commonNames(other, mapping.getFragment2()) : LeafMapping.commonNames(mapping.getFragment1(), other))) {
				continue;
			}
			LeafMapping alternative = sameFragment1 ? candidateMapper.map(other, mapping.getFragment2()) : candidateMapper.map(mapping.getFragment1(), other);
			if(alternative != null && (!identicalStatements || closerParents(alternative, mapping, sameFragment1 && mapping == mappingSet.first())) && comparator.compare(alternative, mapping) < 0) {
				boolean best = true;
				for(LeafMapping candidate : mappingSet) {
					if(candidate != mapping) {
						LeafMapping competitor = sameFragment1 ? candidateMapper.map(other, candidate.getFragment2()) : candidateMapper.map(candidate.getFragment1(), other);
						if(competitor != null && comparator.compare(competitor, alternative) < 0) {
							best = false;
							break;
						}
					}
				}
				if(best) {
					return true;
				}
			}
		}
		return false;
	}

	private LeafMapping candidateMapping(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2, List<? extends AbstractCodeFragment> leaves1, List<? extends AbstractCodeFragment> leaves2,
			Predicate<LeafMapping> withinScope, Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic) throws RefactoringMinerTimedOutException {
		if(!equalCatchClauseExceptionTypes(leaf1, leaf2) || matchedElsewhere(leaf1, leaf2)) {
			return null;
		}
		int mappingsBefore = mappings.size();
		int refactoringsBefore = refactorings.size();
		Set<AbstractCodeFragment> matchedBefore1 = new HashSet<>(mappedFragmentsT1);
		Set<AbstractCodeFragment> matchedBefore2 = new HashSet<>(mappedFragmentsT2);
		ReplacementInfo replacementInfo = initializeReplacementInfo(leaf1, leaf2, leaves1, leaves2);
		Set<Replacement> replacements = findReplacementsWithExactMatching(leaf1, leaf2, parameterToArgumentMap, replacementInfo, equalNumberOfAssertions, this, isomorphic);
		List<AbstractCodeMapping> orderedMappings = new ArrayList<>(mappings);
		for(int i=mappingsBefore; i<orderedMappings.size(); i++) {
			removeMapping(orderedMappings.get(i));
		}
		//the statements of the removed mappings may be also matched by the remaining mappings
		mappedFragmentsT1.addAll(matchedBefore1);
		mappedFragmentsT2.addAll(matchedBefore2);
		List<Refactoring> orderedRefactorings = new ArrayList<>(refactorings);
		for(int i=refactoringsBefore; i<orderedRefactorings.size(); i++) {
			refactorings.remove(orderedRefactorings.get(i));
		}
		if(replacements == null) {
			return null;
		}
		LeafMapping mapping = createLeafMapping(leaf1, leaf2, parameterToArgumentMap, equalNumberOfAssertions, isomorphic);
		mapping.addReplacements(replacements);
		mapping.addLambdaMappers(replacementInfo.getLambdaMappers());
		mapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
		return withinScope.test(mapping) ? mapping : null;
	}

	//in extracted or inlined code, the statements with unique text are matched first, and are then used for selecting among the candidates of the repeated ones
	private List<AbstractCodeFragment> statementsInMatchingOrder(List<? extends AbstractCodeFragment> leaves, List<? extends AbstractCodeFragment> otherLeaves) {
		if(parentMapper == null) {
			return new ArrayList<>(leaves);
		}
		Map<String, Integer> occurrences = occurrences(leaves);
		Map<String, Integer> otherOccurrences = occurrences(otherLeaves);
		List<AbstractCodeFragment> ordered = new ArrayList<>(leaves.size());
		List<AbstractCodeFragment> repeated = new ArrayList<>();
		for(AbstractCodeFragment leaf : leaves) {
			String text = leaf.getString();
			boolean unique = occurrences.get(text) == 1 && otherOccurrences.getOrDefault(text, 0) <= 1;
			(unique ? ordered : repeated).add(leaf);
		}
		ordered.addAll(repeated);
		return ordered;
	}

	private static Map<String, Integer> occurrences(List<? extends AbstractCodeFragment> leaves) {
		Map<String, Integer> occurrences = new HashMap<>();
		for(AbstractCodeFragment leaf : leaves) {
			occurrences.merge(leaf.getString(), 1, Integer::sum);
		}
		return occurrences;
	}

	private boolean existingMappingWithCommonParents(LeafMapping variableDeclarationMapping) {
		CompositeStatementObject parent1 = variableDeclarationMapping.getFragment1().getParent();
		CompositeStatementObject parent2 = variableDeclarationMapping.getFragment2().getParent();
		for(AbstractCodeMapping previousMapping : this.mappings) {
			CompositeStatementObject previousParent1 = previousMapping.getFragment1().getParent();
			CompositeStatementObject previousParent2 = previousMapping.getFragment2().getParent();
			if(previousParent1 != null && previousParent2 != null && previousParent1.equals(parent1) && previousParent2.equals(parent2)) {
				return true;
			}
		}
		return false;
	}

	//the anonymous class receiver of a Kotlin extension call moved to the argument of the static call, i.e., object : Source {...}.buffer() -> Okio.buffer(object : Source {...})
	private void processAnonymousClassDeclarationsInStaticCallArgument(LeafMapping mapping) throws RefactoringMinerTimedOutException {
		for(Replacement replacement : mapping.getReplacements()) {
			if(replacement.getType().equals(ReplacementType.METHOD_INVOCATION_EXPRESSION_MOVED_TO_STATIC_CALL_ARGUMENT)) {
				processAnonymousClassDeclarationsInIdenticalStatements(mapping);
				break;
			}
		}
	}

	private void processAnonymousClassDeclarationsInIdenticalStatements(LeafMapping minStatementMapping) throws RefactoringMinerTimedOutException {
		List<AnonymousClassDeclarationObject> anonymousClassDeclarations1 = minStatementMapping.getFragment1().getAnonymousClassDeclarations();
		List<AnonymousClassDeclarationObject> anonymousClassDeclarations2 = minStatementMapping.getFragment2().getAnonymousClassDeclarations();
		if(!anonymousClassDeclarations1.isEmpty() && !anonymousClassDeclarations2.isEmpty() && container1 != null && container2 != null &&
				anonymousClassDeclarations1.size() == anonymousClassDeclarations2.size()) {
			for(int i=0; i<anonymousClassDeclarations1.size(); i++) {
				AnonymousClassDeclarationObject anonymousClassDeclaration1 = anonymousClassDeclarations1.get(i);
				AnonymousClassDeclarationObject anonymousClassDeclaration2 = anonymousClassDeclarations2.get(i);
				UMLAnonymousClass anonymousClass1 = anonymousClassDeclaration1.getAnonymousClass();
				UMLAnonymousClass anonymousClass2 = anonymousClassDeclaration2.getAnonymousClass();
				UMLAnonymousClassDiff anonymousClassDiff = new UMLAnonymousClassDiff(anonymousClass1, anonymousClass2, classDiff, modelDiff);
				anonymousClassDiff.process();
				List<UMLOperationBodyMapper> matchedOperationMappers = anonymousClassDiff.getOperationBodyMapperList();
				if(matchedOperationMappers.size() > 0 || anonymousClassDiff.getCommonAtrributes().size() > 0) {
					this.refactorings.addAll(anonymousClassDiff.getRefactorings());
					this.anonymousClassDiffs.add(anonymousClassDiff);
					if(parentMapper != null && minStatementMapping.getFragment1() instanceof AbstractExpression && minStatementMapping.getFragment2() instanceof AbstractExpression) {
						parentMapper.anonymousClassDiffs.add(anonymousClassDiff);
					}
					if(classDiff != null) {
						classDiff.anonymousClassesMatched(anonymousClass1, anonymousClass2);
					}
					for(UMLOperationBodyMapper mapper : matchedOperationMappers) {
						addAllMappings(mapper.mappings);
					}
				}
			}
		}
		List<LambdaExpressionObject> lambdas1 = minStatementMapping.getFragment1().getLambdas();
		List<LambdaExpressionObject> lambdas2 = minStatementMapping.getFragment2().getLambdas();
		if(!lambdas1.isEmpty() && !lambdas2.isEmpty() && lambdas1.size() == lambdas2.size()) {
			for(int i=0; i<lambdas1.size(); i++) {
				LambdaExpressionObject lambda1 = lambdas1.get(i);
				LambdaExpressionObject lambda2 = lambdas2.get(i);
				if(withinMatchedAnonymousClasses(lambda1, lambda2)) {
					continue;
				}
				UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(lambda1, lambda2, this);
				int mappings = mapper.mappingsWithoutBlocks();
				if(mappings > 0) {
					int nonMappedElementsT1 = mapper.nonMappedElementsT1();
					int nonMappedElementsT2 = mapper.nonMappedElementsT2();
					if((mappings > nonMappedElementsT1 && mappings > nonMappedElementsT2) ||
							nonMappedElementsT1 == 0 || nonMappedElementsT2 == 0) {
						addAllMappings(mapper.mappings);
						this.nonMappedInnerNodesT1.addAll(mapper.nonMappedInnerNodesT1);
						this.nonMappedInnerNodesT2.addAll(mapper.nonMappedInnerNodesT2);
						this.nonMappedLeavesT1.addAll(mapper.nonMappedLeavesT1);
						this.nonMappedLeavesT2.addAll(mapper.nonMappedLeavesT2);
						if(this.commentListDiff != null) {
							this.commentListDiff.append(mapper.getCommentListDiff());
						}
						if(this.container1 != null && this.container2 != null && !mapper.identicalLambdaBodyMapper) {
							this.refactorings.addAll(mapper.getRefactorings());
						}
					}
				}
				else if(mapper.getMappings().size() == 1 && mapper.getMappings().iterator().next() instanceof CompositeStatementObjectMapping) {
					addAllMappings(mapper.mappings);
				}
			}
		}
	}

	//JavaScript: the extracted/inlined operation mapper does not match the anonymous classes already matched by the parent mapper
	protected boolean anonymousClassMatchedByParentMapper(AnonymousClassDeclarationObject anonymousClassDeclaration1, AnonymousClassDeclarationObject anonymousClassDeclaration2) {
		if(parentMapper == null || callSiteOperation == null || !LANG1.equals(Constants.TYPESCRIPT) || !LANG2.equals(Constants.TYPESCRIPT)) {
			return false;
		}
		UMLAnonymousClass anonymousClass1 = anonymousClassDeclaration1.getAnonymousClass();
		UMLAnonymousClass anonymousClass2 = anonymousClassDeclaration2.getAnonymousClass();
		for(UMLAnonymousClassDiff anonymousClassDiff : parentMapper.anonymousClassDiffs) {
			if(anonymousClassDiff.getOriginalClass().equals(anonymousClass1) || anonymousClassDiff.getNextClass().equals(anonymousClass2)) {
				return true;
			}
		}
		return false;
	}

	private static boolean withinMatchedAnonymousClassOperation1(UMLOperationBodyMapper mapper, AbstractCodeFragment fragment) {
		for(UMLAnonymousClassDiff anonymousClassDiff : mapper.anonymousClassDiffs) {
			for(UMLOperationBodyMapper operationMapper : anonymousClassDiff.getOperationBodyMapperList()) {
				if(operationMapper.getContainer1().getLocationInfo().subsumes(fragment.getLocationInfo())) {
					return true;
				}
			}
		}
		return false;
	}

	//JavaScript: the functions of object literals are both lambdas and operations of anonymous classes,
	//a lambda is not mapped, when the anonymous class operation it corresponds to is already matched by this mapper or its parent mapper
	protected boolean withinMatchedAnonymousClasses(LambdaExpressionObject lambda1, LambdaExpressionObject lambda2) {
		return matchedAnonymousClassOperation(lambda1, true) || matchedAnonymousClassOperation(lambda2, false);
	}

	private boolean matchedAnonymousClassOperation(LambdaExpressionObject lambda, boolean before) {
		for(UMLOperationBodyMapper mapper = this; mapper != null; mapper = mapper.parentMapper) {
			for(UMLAnonymousClassDiff anonymousClassDiff : mapper.anonymousClassDiffs) {
				UMLAbstractClass anonymousClass = before ? anonymousClassDiff.getOriginalClass() : anonymousClassDiff.getNextClass();
				if(anonymousClass.getLocationInfo().subsumes(lambda.getLocationInfo())) {
					for(UMLOperationBodyMapper operationMapper : anonymousClassDiff.getOperationBodyMapperList()) {
						VariableDeclarationContainer operation = before ? operationMapper.getContainer1() : operationMapper.getContainer2();
						if(operation.getLocationInfo().subsumes(lambda.getLocationInfo())) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	protected void addAllMappings(Set<AbstractCodeMapping> mappings) {
		this.mappings.addAll(mappings);
		for(AbstractCodeMapping mapping : mappings) {
			mappedFragmentsT1.add(mapping.getFragment1());
			mappedFragmentsT2.add(mapping.getFragment2());
		}
	}

	public void addMapping(AbstractCodeMapping mapping) {
		if(mapping.getArgumentization() == null) {
			mapping.setArgumentization(argumentization);
		}
		//the condition of the if replaced by a check macro is matched with the macro, like the returned error
		if(mapping instanceof LeafMapping leafMapping && mapping.containsReplacement(ReplacementType.CONDITIONAL_RETURN_REPLACED_WITH_CHECK_MACRO)) {
			AbstractExpression condition = CppStatusMacros.conditionOfReplacedIf(mapping.getFragment1());
			if(condition != null && !alreadyMatched1(condition)) {
				LeafMapping conditionMapping = new LeafMapping(condition, mapping.getFragment2(), leafMapping.getOperation1(), leafMapping.getOperation2());
				conditionMapping.addReplacements(mapping.getReplacements());
				leafMapping.addSubExpressionMapping(conditionMapping);
			}
		}
		//the check and the value of the StatusOr replaced by an assign-or-return macro are matched with the macro, like its declaration
		if(mapping instanceof LeafMapping leafMapping && mapping.containsReplacement(ReplacementType.STATUS_OR_DECLARATION_REPLACED_WITH_ASSIGN_OR_RETURN)) {
			for(AbstractCodeFragment replaced : CppStatusMacros.replacedByAssignOrReturn(mapping.getFragment1())) {
				if(!alreadyMatched1(replaced)) {
					LeafMapping replacedMapping = new LeafMapping(replaced, mapping.getFragment2(), leafMapping.getOperation1(), leafMapping.getOperation2());
					replacedMapping.addReplacements(mapping.getReplacements());
					leafMapping.addSubExpressionMapping(replacedMapping);
					if(!(replaced instanceof AbstractExpression)) {
						mappedFragmentsT1.add(replaced);
					}
				}
			}
		}
		this.mappings.add(mapping);
		if(mapping.getSubExpressionMappings().size() > 0) {
			this.mappings.addAll(mapping.getSubExpressionMappings());
		}
		mappedFragmentsT1.add(mapping.getFragment1());
		mappedFragmentsT2.add(mapping.getFragment2());
		addRefactorings(mapping);
	}

	private void addRefactorings(AbstractCodeMapping mapping) {
		for(Refactoring newRefactoring : mapping.getRefactorings()) {
			addRefactoring(newRefactoring);
		}
	}

	private void addRefactoring(Refactoring newRefactoring) {
		Refactoring refactoring = sameVariableRefactoring(newRefactoring);
		if(refactoring == null) {
			this.refactorings.add(newRefactoring);
		}
		else if(refactoring instanceof ExtractVariableRefactoring oldExtractVariableRefactoring) {
			ExtractVariableRefactoring newExtractVariableRefactoring = (ExtractVariableRefactoring)newRefactoring;
			oldExtractVariableRefactoring.addReferences(newExtractVariableRefactoring.getReferences());
			oldExtractVariableRefactoring.addUnmatchedStatementReferences(newExtractVariableRefactoring.getUnmatchedStatementReferences());
			for(LeafMapping newLeafMapping : newExtractVariableRefactoring.getSubExpressionMappings()) {
				oldExtractVariableRefactoring.addSubExpressionMapping(newLeafMapping);
			}
		}
		else if(refactoring instanceof InlineVariableRefactoring oldInlineVariableRefactoring) {
			InlineVariableRefactoring newInlineVariableRefactoring = (InlineVariableRefactoring)newRefactoring;
			oldInlineVariableRefactoring.addReferences(newInlineVariableRefactoring.getReferences());
			oldInlineVariableRefactoring.addUnmatchedStatementReferences(newInlineVariableRefactoring.getUnmatchedStatementReferences());
			for(LeafMapping newLeafMapping : newInlineVariableRefactoring.getSubExpressionMappings()) {
				oldInlineVariableRefactoring.addSubExpressionMapping(newLeafMapping);
			}
		}
	}

	//an equal refactoring, or in Python, the extraction or inlining of another definition of the same variable,
	//i.e., dim = ... in both branches of an if-else statement
	private Refactoring sameVariableRefactoring(Refactoring newRefactoring) {
		if(this.refactorings.contains(newRefactoring)) {
			for(Refactoring refactoring : this.refactorings) {
				if(refactoring.equals(newRefactoring)) {
					return refactoring;
				}
			}
		}
		if(!PathFileUtils.isPythonFile(container2.getLocationInfo().getFilePath())) {
			return null;
		}
		for(Refactoring refactoring : this.refactorings) {
			if(refactoring instanceof ExtractVariableRefactoring oldExtract && newRefactoring instanceof ExtractVariableRefactoring newExtract &&
					oldExtract.getOperationBefore().equals(newExtract.getOperationBefore()) && oldExtract.getOperationAfter().equals(newExtract.getOperationAfter()) &&
					VariableReplacementAnalysis.samePythonVariable(oldExtract.getVariableDeclaration(), newExtract.getVariableDeclaration(), newExtract.getOperationAfter())) {
				return refactoring;
			}
			if(refactoring instanceof InlineVariableRefactoring oldInline && newRefactoring instanceof InlineVariableRefactoring newInline &&
					oldInline.getOperationBefore().equals(newInline.getOperationBefore()) && oldInline.getOperationAfter().equals(newInline.getOperationAfter()) &&
					VariableReplacementAnalysis.samePythonVariable(oldInline.getVariableDeclaration(), newInline.getVariableDeclaration(), newInline.getOperationBefore())) {
				return refactoring;
			}
		}
		return null;
	}

	public void removeAllMappings(Set<AbstractCodeMapping> mappings) {
		this.mappings.removeAll(mappings);
		for(AbstractCodeMapping mapping : mappings) {
			mappedFragmentsT1.remove(mapping.getFragment1());
			mappedFragmentsT2.remove(mapping.getFragment2());
		}
	}

	public void removeMapping(AbstractCodeMapping mapping) {
		this.mappings.remove(mapping);
		mappedFragmentsT1.remove(mapping.getFragment1());
		mappedFragmentsT2.remove(mapping.getFragment2());
	}

	private boolean nestedUnderExistingMapping(AbstractExpression e1, AbstractExpression e2) {
		for(AbstractCodeMapping m : this.mappings) {
			if(m.getFragment1() instanceof AbstractStatement || m.getFragment2() instanceof AbstractStatement) {
				boolean subsumes1 = m.getFragment1().getLocationInfo().subsumes(e1.getLocationInfo());
				boolean subsumes2 = m.getFragment2().getLocationInfo().subsumes(e2.getLocationInfo());
				if(subsumes1 && subsumes2) {
					return true;
				}
			}
		}
		return false;
	}

	void addToMappings(LeafMapping mapping, TreeSet<LeafMapping> mappingSet) {
		addMapping(mapping);
		CompositeReplacement compositeReplacement = mapping.containsCompositeReplacement();
		for(LeafMapping leafMapping : mappingSet) {
			boolean nested = (leafMapping.getFragment1().getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) &&
					leafMapping.getFragment2().getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) ||
					(mapping.getFragment1().getLocationInfo().subsumes(leafMapping.getFragment1().getLocationInfo()) &&
					mapping.getFragment2().getLocationInfo().subsumes(leafMapping.getFragment2().getLocationInfo()));
			if(!leafMapping.equals(mapping) && !nested) {
				if(compositeReplacement != null) {
					if(compositeReplacement.getAdditionallyMatchedStatements1().contains(leafMapping.getFragment1()) ||
							compositeReplacement.getAdditionallyMatchedStatements2().contains(leafMapping.getFragment2())) {
						refactorings.addAll(leafMapping.getRefactorings());
					}
				}
				if(leafMapping.isIdenticalWithExtractedVariable() || leafMapping.isIdenticalWithInlinedVariable()) {
					refactorings.addAll(leafMapping.getRefactorings());
				}
				//remove from this.mappings nested mappings (inside anonymous or lambdas) corresponding to loser mappings
				Set<AbstractCodeMapping> mappingsToBeRemoved = new LinkedHashSet<AbstractCodeMapping>();
				int counter = 0;
				for(AbstractCodeMapping m : this.mappings) {
					boolean subsumes1 = leafMapping.getFragment1().getLocationInfo().subsumes(m.getFragment1().getLocationInfo());
					boolean subsumes2 = leafMapping.getFragment2().getLocationInfo().subsumes(m.getFragment2().getLocationInfo());
					boolean isLast = counter == this.mappings.size() - 1;		
					if(subsumes1 &&
							!leafMapping.getFragment1().equals(m.getFragment1()) &&
							subsumes2 &&
							!leafMapping.getFragment2().equals(m.getFragment2())) {
						mappingsToBeRemoved.add(m);
					}
					else if(!isLast && m.getFragment1() instanceof AbstractExpression && m.getFragment2() instanceof AbstractExpression &&
							!nestedUnderExistingMapping((AbstractExpression)m.getFragment1(), (AbstractExpression)m.getFragment2())) {
						mappingsToBeRemoved.add(m);
					}
					counter++;
				}
				//the lambdas without an arrow, i.e., C++ [](common_params & params) {...}, are found in the lambdas of the statements
				if(mapping.getFragment1().getString().contains(LANG1.LAMBDA_ARROW) || mapping.getFragment2().getString().contains(LANG2.LAMBDA_ARROW) ||
						mapping.getFragment1().getString().contains(LANG1.METHOD_REFERENCE) || mapping.getFragment2().getString().contains(LANG2.METHOD_REFERENCE) ||
						!mapping.getFragment1().getLambdas().isEmpty() || !mapping.getFragment2().getLambdas().isEmpty()) {
					removeAllMappings(mappingsToBeRemoved);
					restoreHashcodesOfRemainingMappings(mappingsToBeRemoved);
					removeLoserLambdaMappers(leafMapping, mapping);
				}
				//remove from this.refactorings nested refactorings (inside anonymous or lambdas) corresponding to loser mappings
				Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<Refactoring>();
				for(Refactoring r : this.refactorings) {
					if(r instanceof ReferenceBasedRefactoring) {
						ReferenceBasedRefactoring referenceBased = (ReferenceBasedRefactoring)r;
						Set<AbstractCodeMapping> references = referenceBased.getReferences();
						Set<AbstractCodeMapping> intersection = new LinkedHashSet<AbstractCodeMapping>();
						intersection.addAll(references);
						intersection.retainAll(mappingsToBeRemoved);
						if(!intersection.isEmpty()) {
							refactoringsToBeRemoved.add(r);
						}
					}
					else if(r instanceof ReplaceAnonymousWithLambdaRefactoring) {
						ReplaceAnonymousWithLambdaRefactoring lambdaRef = (ReplaceAnonymousWithLambdaRefactoring)r;
						LambdaExpressionObject lambda = lambdaRef.getLambda();
						if(lambda.getExpression() != null) {
							for(AbstractCodeMapping m : mappingsToBeRemoved) {
								if(m.getFragment2().equals(lambda.getExpression())) {
									refactoringsToBeRemoved.add(r);
									break;
								}
							}
						}
					}
				}
				this.refactorings.removeAll(refactoringsToBeRemoved);
			}
		}
	}

	//the candidate of leaf1 at the same position, which is the same kind of statement and is not matched with another statement,
	//i.e., return best(current, previous, isMinim); takes return best; when return best(best, best(current, previous, isMinim), isMinim); goes to the last return statement (Defects4J Math 23)
	private LeafMapping remainingMappingOfFragment1(TreeSet<LeafMapping> mappingSet, AbstractCodeFragment leaf1) {
		if(alreadyMatched1(leaf1)) {
			return null;
		}
		for(LeafMapping m : mappingSet) {
			if(m.getFragment1().equals(leaf1) && m.identicalDepthIndexAndParentType() && !alreadyMatched2(m.getFragment2()) &&
					m.getFragment1().getLocationInfo().getCodeElementType().equals(m.getFragment2().getLocationInfo().getCodeElementType())) {
				return m;
			}
		}
		return null;
	}

	//the best remaining candidate of leaf2 after the alternative of its best candidate won,
	//only when the winner assigns the same value to a renamed target, and the remaining candidate is an assignment too,
	//i.e., locking.setLocked = m_LockModule.SetLocked; takes locking.toggleLocked = m_LockModule.ToggleLocked;
	//when locking.getLocked = m_LockModule.IsLocked; goes to locking.isLocked = m_LockModule.IsLocked; (EditorXR b5376c87)
	private LeafMapping remainingMappingOfFragment2(TreeSet<LeafMapping> mappingSet, LeafMapping winner, AbstractCodeFragment leaf2) {
		if(winner.identicalAssignedValue() != 1) {
			return null;
		}
		//the winner was admitted for its identical assigned value, as the statement of the winner was mapped to leaf2 assigning another value
		boolean winnerAdmittedForIdenticalAssignedValue = false;
		for(LeafMapping m : mappingSet) {
			if(m.getFragment1().equals(winner.getFragment1()) && m.getFragment2().equals(leaf2) && m.identicalAssignedValue() == 0) {
				winnerAdmittedForIdenticalAssignedValue = true;
				break;
			}
		}
		if(!winnerAdmittedForIdenticalAssignedValue) {
			return null;
		}
		for(LeafMapping m : mappingSet) {
			if(m.identicalAssignedValue() < 0) {
				continue;
			}
			if(m.getFragment2().equals(leaf2) && !m.getFragment1().equals(winner.getFragment1()) && !alreadyMatched1(m.getFragment1())) {
				return m;
			}
		}
		return null;
	}

	//the lambdas of a rejected alternative mapping were matched to compute its replacements, and their mappings, non-mapped elements and refactorings were added to this mapper,
	//i.e., inviteRooms.forEach(function(inviteObj) {...}) matched against leaveRooms.forEach((leaveObj) => {...}), while it is mapped to inviteRooms.forEach((inviteObj) => {...}) (matrix-js-sdk 17dc1bda)
	private void removeRejectedLambdaMappers(ReplacementInfo replacementInfo, int mappingsBefore, int refactoringsBefore) {
		if(replacementInfo.getLambdaMappers().isEmpty())
			return;
		List<AbstractCodeMapping> orderedMappings = new ArrayList<AbstractCodeMapping>(mappings);
		Set<AbstractCodeMapping> mappingsToBeRemoved = new LinkedHashSet<AbstractCodeMapping>();
		for(int i=mappingsBefore; i<orderedMappings.size(); i++) {
			AbstractCodeMapping m = orderedMappings.get(i);
			if(replacementInfo.lambdaMapperContainsMapping(m)) {
				mappingsToBeRemoved.add(m);
			}
		}
		removeAllMappings(mappingsToBeRemoved);
		restoreHashcodesOfRemainingMappings(mappingsToBeRemoved);
		for(UMLOperationBodyMapper lambdaMapper : replacementInfo.getLambdaMappers()) {
			removeAnonymousClassDiffs(lambdaMapper);
			for(AbstractCodeFragment leaf1 : lambdaMapper.getNonMappedLeavesT1()) {
				nonMappedLeavesT1.remove(leaf1);
			}
			for(AbstractCodeFragment leaf2 : lambdaMapper.getNonMappedLeavesT2()) {
				nonMappedLeavesT2.remove(leaf2);
			}
			for(CompositeStatementObject innerNode1 : lambdaMapper.getNonMappedInnerNodesT1()) {
				nonMappedInnerNodesT1.remove(innerNode1);
			}
			for(CompositeStatementObject innerNode2 : lambdaMapper.getNonMappedInnerNodesT2()) {
				nonMappedInnerNodesT2.remove(innerNode2);
			}
		}
		List<Refactoring> orderedRefactorings = new ArrayList<>(refactorings);
		for(int i=refactoringsBefore; i<orderedRefactorings.size(); i++) {
			refactorings.remove(orderedRefactorings.get(i));
		}
	}

	//the fragments of the removed nested mappings of a loser mapping remain matched, when the lambda mappers of the winner mapping also map them
	private void restoreHashcodesOfRemainingMappings(Set<AbstractCodeMapping> removedMappings) {
		if(removedMappings.isEmpty())
			return;
		Set<AbstractCodeFragment> removedFragments1 = new HashSet<>();
		Set<AbstractCodeFragment> removedFragments2 = new HashSet<>();
		for(AbstractCodeMapping removed : removedMappings) {
			removedFragments1.add(removed.getFragment1());
			removedFragments2.add(removed.getFragment2());
		}
		for(AbstractCodeMapping remaining : this.mappings) {
			if(removedFragments1.contains(remaining.getFragment1()))
				mappedFragmentsT1.add(remaining.getFragment1());
			if(removedFragments2.contains(remaining.getFragment2()))
				mappedFragmentsT2.add(remaining.getFragment2());
		}
	}

	//the anonymous class diffs, which a lambda mapper that is not kept passed to this mapper, i.e., the object literal of const server = start("name", {...});
	//in the callback of a test compared with the callbacks of all other tests
	void removeAnonymousClassDiffs(UMLOperationBodyMapper lambdaMapper) {
		anonymousClassDiffs.removeAll(lambdaMapper.anonymousClassDiffs);
	}

	//the lambda mappers of a loser mapping added their non-mapped elements, anonymous class diffs and refactorings to this mapper, when the lambdas were matched to compute the replacements of the loser mapping
	private void removeLoserLambdaMappers(LeafMapping loserMapping, LeafMapping winnerMapping) {
		if(loserMapping.getLambdaMappers().isEmpty())
			return;
		Set<Refactoring> winnerRefactorings = new LinkedHashSet<>();
		for(UMLOperationBodyMapper lambdaMapper : winnerMapping.getLambdaMappers()) {
			winnerRefactorings.addAll(lambdaMapper.getRefactoringsAfterPostProcessing());
		}
		//the refactorings are compared by identity, because the equal refactorings of the winner mapping are kept
		Map<Refactoring, Boolean> loserRefactorings = new IdentityHashMap<>();
		for(UMLOperationBodyMapper lambdaMapper : loserMapping.getLambdaMappers()) {
			//the lambda mappers of the same container are equal, so the winner lambda mappers are compared by identity
			if(winnerMapping.getLambdaMappers().stream().anyMatch(winnerLambdaMapper -> winnerLambdaMapper == lambdaMapper)) {
				continue;
			}
			removeAnonymousClassDiffs(lambdaMapper);
			for(AbstractCodeFragment leaf1 : lambdaMapper.getNonMappedLeavesT1()) {
				nonMappedLeavesT1.remove(leaf1);
			}
			for(AbstractCodeFragment leaf2 : lambdaMapper.getNonMappedLeavesT2()) {
				nonMappedLeavesT2.remove(leaf2);
			}
			for(CompositeStatementObject innerNode1 : lambdaMapper.getNonMappedInnerNodesT1()) {
				nonMappedInnerNodesT1.remove(innerNode1);
			}
			for(CompositeStatementObject innerNode2 : lambdaMapper.getNonMappedInnerNodesT2()) {
				nonMappedInnerNodesT2.remove(innerNode2);
			}
			for(Refactoring r : lambdaMapper.getRefactoringsAfterPostProcessing()) {
				if(!winnerRefactorings.contains(r)) {
					loserRefactorings.put(r, Boolean.TRUE);
				}
			}
			//the anonymous class replaced with the lambda of a loser mapping, i.e., object : ForEachCallback {...} matched against { pathNode -> ... }
			for(Refactoring r : refactorings) {
				if(r instanceof ReplaceAnonymousWithLambdaRefactoring replaceAnonymous && replaceAnonymous.getBodyMapper() == lambdaMapper) {
					loserRefactorings.put(r, Boolean.TRUE);
				}
			}
		}
		if(!loserRefactorings.isEmpty()) {
			refactorings.removeIf(loserRefactorings::containsKey);
		}
	}

	private boolean canBeAdded(LeafMapping minStatementMapping, Map<String, String> parameterToArgumentMap) {
		int newMappingReplacents = validReplacements(minStatementMapping, parameterToArgumentMap);
		boolean intersectionReplacement = minStatementMapping.getReplacements().size() == 1 &&
				minStatementMapping.getReplacements().iterator().next() instanceof IntersectionReplacement &&
				minStatementMapping.getFragment2().getTernaryOperatorExpressions().size() > 0;
		AbstractCodeMapping mappingToBeRemoved = null;
		boolean conflictingMappingFound = false;
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment1().equals(minStatementMapping.getFragment1()) ||
					mapping.getFragment2().equals(minStatementMapping.getFragment2())) {
				if(newMappingReplacents > 0 && !intersectionReplacement)
					conflictingMappingFound = true;
				int oldMappingReplacements = validReplacements(mapping, parameterToArgumentMap);
				if(newMappingReplacents < oldMappingReplacements) {
					mappingToBeRemoved = mapping;
					break;
				}
			}
		}
		if(parentMapper != null && lambdaBodyMapper) {
			for(AbstractCodeMapping mapping : parentMapper.mappings) {
				if(mapping.getFragment1().equals(minStatementMapping.getFragment1()) ||
						mapping.getFragment2().equals(minStatementMapping.getFragment2())) {
					if(mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
						conflictingMappingFound = true;
						break;
					}
				}
			}
		}
		AbstractCodeFragment fragment1 = minStatementMapping.getFragment1();
		boolean ownedByLambda1 = fragment1.ownedByLambda();
		AbstractCodeFragment fragment2 = minStatementMapping.getFragment2();
		boolean ownedByLambda2 = fragment2.ownedByLambda();
		List<LambdaExpressionObject> lambdas1 = minStatementMapping.getFragment1().getLambdas();
		List<LambdaExpressionObject> lambdas2 = minStatementMapping.getFragment2().getLambdas();
		boolean isLambdaRoot = minStatementMapping.getLambdaMappers().size() > 0 &&
				lambdas1.size() > 1 &&
				lambdas2.size() > 1 &&
				minStatementMapping.getLambdaMappers().get(0).getContainer1().equals(lambdas1.get(0).getOwner()) &&
				minStatementMapping.getLambdaMappers().get(0).getContainer2().equals(lambdas2.get(0).getOwner());
		if(!isLambdaRoot) {
			for(Refactoring r : refactorings) {
				if(r instanceof ExtractVariableRefactoring) {
					ExtractVariableRefactoring extract = (ExtractVariableRefactoring)r;
					boolean extractedWithinLambda = false;
					for(UMLOperationBodyMapper lambdaMapper : minStatementMapping.getLambdaMappers()) {
						if(lambdaMapper.getMappings().containsAll(extract.getReferences())) {
							extractedWithinLambda = true;
							break;
						}
					}
					//the variable extracted in an operation of an anonymous class of the statement, i.e., in a method of the returned object literal, is not declared by the statement
					boolean extractedWithinAnonymous = false;
					for(AnonymousClassDeclarationObject anonymous : minStatementMapping.getFragment2().getAnonymousClassDeclarations()) {
						if(anonymous.getLocationInfo().subsumes(extract.getVariableDeclaration().getLocationInfo())) {
							extractedWithinAnonymous = true;
							break;
						}
					}
					if(!extractedWithinLambda && !extractedWithinAnonymous && minStatementMapping.getFragment2().getVariableDeclarations().contains(extract.getVariableDeclaration())) {
						if(ownedByLambda1 == ownedByLambda2) {
							conflictingMappingFound = true;
						}
						else {
							refactorings.remove(r);
						}
						break;
					}
				}
				else if(r instanceof SplitConditionalRefactoring) {
					SplitConditionalRefactoring split = (SplitConditionalRefactoring)r;
					if(split.getOriginalConditional() instanceof CompositeStatementObject) {
						CompositeStatementObject comp = (CompositeStatementObject)split.getOriginalConditional();
						if(comp.getExpressions().contains(minStatementMapping.getFragment1()) && minStatementMapping.getFragment2() instanceof StatementObject &&
								minStatementMapping.getFragment2().getVariableDeclarations().size() > 0) {
							conflictingMappingFound = true;
						}
					}
				}
			}
		}
		if(mappingToBeRemoved != null && !mappingToBeRemoved.containsReplacement(ReplacementType.COMPOSITE)) {
			removeMapping(mappingToBeRemoved);
		}
		else if(conflictingMappingFound) {
			return false;
		}
		return true;
	}

	private int validReplacements(AbstractCodeMapping mapping, Map<String, String> parameterToArgumentMap) {
		int validReplacements = 0;
		for(Replacement r : mapping.getReplacements()) {
			if(parameterToArgumentMap.containsKey(r.getAfter()) && parameterToArgumentMap.get(r.getAfter()).equals(r.getBefore())) {
				
			}
			else if(r.getType().equals(ReplacementType.INFIX_OPERATOR)) {
				
			}
			else {
				validReplacements++;
			}
		}
		return validReplacements;
	}

	//a declaration mapped to an identical declaration of deleted code is mapped instead to an unmatched assignment of the same variable and value,
	//whose previous and next statements are mapped to the previous and next statements of the declaration, i.e., threw = false; -> boolean threw = false;
	//when the first block declaring threw is deleted, and the identical boolean threw = false; of the deleted block was mapped
	private void repairDeclarationsReplacingAssignments(List<AbstractCodeFragment> leaves1, List<AbstractCodeFragment> leaves2, boolean isomorphic) throws RefactoringMinerTimedOutException {
		for(AbstractCodeMapping mapping : new ArrayList<>(mappings)) {
			if(!(mapping instanceof LeafMapping) || !mappings.contains(mapping)) {
				continue;
			}
			AbstractCodeFragment declaration1 = mapping.getFragment1();
			AbstractCodeFragment declaration2 = mapping.getFragment2();
			if(!declaration2.getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT) ||
					!declaration1.getString().equals(declaration2.getString())) {
				continue;
			}
			List<VariableDeclaration> declarations2 = declaration2.getVariableDeclarations();
			if(declarations2.size() != 1 || declarations2.get(0).getInitializer() == null) {
				continue;
			}
			//the identical declaration is not surrounded by the counterparts of the statements around the declaration
			if(containsMapping(sibling(declaration1, -1), sibling(declaration2, -1)) || containsMapping(sibling(declaration1, 1), sibling(declaration2, 1))) {
				continue;
			}
			VariableDeclaration declaration = declarations2.get(0);
			String assignment = declaration.getVariableName() + LANG1.ASSIGNMENT + declaration.getInitializer().getString() + LANG1.STATEMENT_TERMINATION;
			for(AbstractCodeFragment leaf1 : new ArrayList<>(leaves1)) {
				if(leaf1.getString().equals(assignment) &&
						containsMapping(sibling(leaf1, -1), sibling(declaration2, -1)) && containsMapping(sibling(leaf1, 1), sibling(declaration2, 1))) {
					ReplacementInfo replacementInfo = initializeReplacementInfo(leaf1, declaration2, leaves1, leaves2);
					Map<String, String> parameterToArgumentMap = new LinkedHashMap<String, String>();
					Set<Replacement> replacements = findReplacementsWithExactMatching(leaf1, declaration2, parameterToArgumentMap, replacementInfo, false, this, isomorphic);
					if(replacements != null) {
						LeafMapping repairedMapping = createLeafMapping(leaf1, declaration2, parameterToArgumentMap, false, isomorphic);
						repairedMapping.addReplacements(replacements);
						repairedMapping.addSubExpressionMappings(replacementInfo.getSubExpressionMappings());
						removeMapping(mapping);
						addMapping(repairedMapping);
						leaves1.remove(leaf1);
						leaves1.add(declaration1);
					}
					break;
				}
			}
		}
	}

	//the call site of an inlined (extracted) method is mapped to the statement taking its place, when the returned expression of the method is mapped to it,
	//i.e., val shallowSize = graph.computeShallowSize(x) -> val shallowSize = when (...) {...} for the inlined return when (...) {...},
	//as the statement matching leaves them unmatched when the whole initializer is replaced, and the accepted refactoring confirms the pair
	private void mapCallSite(UMLOperationBodyMapper childMapper) {
		AbstractCall invocation = childMapper.getOperationInvocation();
		boolean inlined = childMapper.getContainer2() == container2 && childMapper.getContainer1() != container1;
		boolean extracted = childMapper.getContainer1() == container1 && childMapper.getContainer2() != container2;
		if(invocation == null || (!inlined && !extracted)) {
			return;
		}
		//the single mapping of the return statement of the inlined (extracted) method
		AbstractCodeMapping returnMapping = null;
		for(AbstractCodeMapping mapping : childMapper.getMappings()) {
			AbstractCodeFragment returnStatement = inlined ? mapping.getFragment1() : mapping.getFragment2();
			if(returnStatement.getLocationInfo().getCodeElementType().equals(CodeElementType.RETURN_STATEMENT)) {
				if(returnMapping != null) {
					return;
				}
				returnMapping = mapping;
			}
		}
		if(returnMapping == null) {
			return;
		}
		AbstractCodeFragment replacingStatement = inlined ? returnMapping.getFragment2() : returnMapping.getFragment1();
		String[] replacingNameAndInitializer = declarationNameAndInitializer(replacingStatement);
		if(replacingNameAndInitializer == null || (inlined ? alreadyMatched2(replacingStatement) : alreadyMatched1(replacingStatement))) {
			return;
		}
		for(AbstractCodeFragment callSite : inlined ? nonMappedLeavesT1 : nonMappedLeavesT2) {
			if(callSite.getLocationInfo().subsumes(invocation.getLocationInfo())) {
				String[] callSiteNameAndInitializer = declarationNameAndInitializer(callSite);
				if(callSiteNameAndInitializer != null && callSiteNameAndInitializer[0].equals(replacingNameAndInitializer[0]) &&
						callSiteNameAndInitializer[1].equals(invocation.actualString()) && !(inlined ? alreadyMatched1(callSite) : alreadyMatched2(callSite))) {
					AbstractCodeFragment fragment1 = inlined ? callSite : replacingStatement;
					AbstractCodeFragment fragment2 = inlined ? replacingStatement : callSite;
					String before = inlined ? callSiteNameAndInitializer[1] : replacingNameAndInitializer[1];
					String after = inlined ? replacingNameAndInitializer[1] : callSiteNameAndInitializer[1];
					LeafMapping mapping = new LeafMapping(fragment1, fragment2, container1, container2);
					mapping.addReplacement(new Replacement(before, after, ReplacementType.CALL_REPLACED_WITH_RETURNED_EXPRESSION));
					addMapping(mapping);
					nonMappedLeavesT1.remove(fragment1);
					nonMappedLeavesT2.remove(fragment2);
				}
				return;
			}
		}
	}

	//a new variable storing the result of a call to an extracted method is not extracted from the argument of the call, i.e.,
	//import_paths.push(Ok(path)); -> let normalized = normalize_import(base_path, path); import_paths.push(Ok(normalized)); with normalize_import() extracted
	public void removeVariablesStoringResultOfExtractedMethods(UMLAbstractClassDiff classDiff) {
		List<UMLOperation> extractedOperations = new ArrayList<>();
		for(UMLOperationBodyMapper childMapper : childMappers) {
			if(childMapper.getContainer1() == container1 && childMapper.getContainer2() != container2 && childMapper.getOperation2() != null && !childMapper.getMappings().isEmpty()) {
				extractedOperations.add(childMapper.getOperation2());
			}
		}
		Predicate<Refactoring> storesResult = refactoring -> {
			if(refactoring instanceof ExtractVariableRefactoring extract && extract.getVariableDeclaration().getInitializer() != null) {
				AbstractCall call = extract.getVariableDeclaration().getInitializer().invocationCoveringEntireFragment();
				return call != null && extractedOperations.stream().anyMatch(operation -> call.matchesOperation(operation, container2, classDiff, modelDiff));
			}
			return false;
		};
		removeRefactorings(storesResult);
		//the statement using the variable can be in another extracted method
		for(UMLOperationBodyMapper childMapper : childMappers) {
			childMapper.removeRefactorings(storesResult);
		}
	}

	private void removeRefactorings(Predicate<Refactoring> condition) {
		refactorings.removeIf(condition);
		for(AbstractCodeMapping mapping : mappings) {
			mapping.getRefactorings().removeIf(condition);
		}
	}

	//the name and the initializer of a statement declaring a single variable with an initializer, i.e., [x, e] for val x = e, or null
	//a return statement is not considered, as the returned expression of the inlined (extracted) method has the same role,
	//i.e., return compute(x) -> return result is explained by the return result of the inlined compute(x)
	private static String[] declarationNameAndInitializer(AbstractCodeFragment statement) {
		if(statement.getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT)) {
			List<VariableDeclaration> declarations = statement.getVariableDeclarations();
			if(declarations.size() == 1 && declarations.get(0).getInitializer() != null) {
				return new String[] {declarations.get(0).getVariableName(), declarations.get(0).getInitializer().getString()};
			}
		}
		return null;
	}

	//the statement before (-1) or after (1) a statement in its parent, or null
	private static AbstractCodeFragment sibling(AbstractCodeFragment statement, int offset) {
		CompositeStatementObject parent = statement.getParent();
		if(parent == null) {
			return null;
		}
		List<? extends AbstractCodeFragment> children = parent.getChildren();
		int index = children.indexOf(statement) + offset;
		if(index < 0 || index >= children.size() || children.indexOf(statement) < 0) {
			return null;
		}
		return children.get(index);
	}

	private ReplacementInfo initializeReplacementInfo(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2,
			List<? extends AbstractCodeFragment> leaves1, List<? extends AbstractCodeFragment> leaves2) {
		int excludedIndex1 = leaves1.indexOf(leaf1);
		int excludedIndex2 = -1;
		for(int i=0; i<leaves2.size(); i++) {
			if(leaves2.get(i) == leaf2) {
				excludedIndex2 = i;
				break;
			}
		}
		//the changed type annotations of the declarations are compared as TYPE replacements
		ReplacementInfo replacementInfo = new ReplacementInfo(
				StringBasedHeuristics.withoutChangedTypeAnnotations(preprocessInput1(leaf1, leaf2), leaf1, leaf2),
				StringBasedHeuristics.withoutChangedTypeAnnotations(preprocessInput2(leaf1, leaf2), leaf2, leaf1),
				excludedIndex1 != -1 ? new OtherStatements(leaves1, excludedIndex1) : leaves1,
				excludedIndex2 != -1 ? new OtherStatements(leaves2, excludedIndex2) : leaves2,
				parameterNameList1,
				parameterNameList2);
		replacementInfo.setQueries2(() -> queries2(leaves2), excludedIndex2 != -1 ? leaf2 : null);
		return replacementInfo;
	}

	//the statements of a matching loop without the compared one, not copied for each pair of statements
	private static class OtherStatements extends AbstractList<AbstractCodeFragment> {
		private final List<? extends AbstractCodeFragment> statements;
		private final int excludedIndex;
		OtherStatements(List<? extends AbstractCodeFragment> statements, int excludedIndex) {
			this.statements = statements;
			this.excludedIndex = excludedIndex;
		}
		@Override
		public AbstractCodeFragment get(int index) {
			return statements.get(index < excludedIndex ? index : index + 1);
		}
		@Override
		public int size() {
			return statements.size() - 1;
		}
	}

	//the queries of the statements compared with each statement of the first list, shared by the pairs of a matching loop, which compare the same list
	private StatementListQueries queries2;

	private StatementListQueries queries2(List<? extends AbstractCodeFragment> statements2) {
		if(queries2 == null || !sameElements(statements2, queries2.statements)) {
			queries2 = new StatementListQueries(statements2, queries2);
		}
		return queries2;
	}

	private boolean mappingsWithSameReplacementTypes(Set<LeafMapping> mappingSet) {
		if(mappingSet.size() > 1) {
			Set<ReplacementType> replacementTypes = null;
			Set<LeafMapping> mappingsWithSameReplacementTypes = new LinkedHashSet<LeafMapping>();
			for(LeafMapping mapping : mappingSet) {
				if(replacementTypes == null) {
					replacementTypes = mapping.getReplacementTypes();
					mappingsWithSameReplacementTypes.add(mapping);
				}
				else if(mapping.getReplacementTypes().equals(replacementTypes)) {
					mappingsWithSameReplacementTypes.add(mapping);
				}
			}
			if(mappingsWithSameReplacementTypes.size() == mappingSet.size()) {
				return true;
			}
		}
		return false;
	}

	private boolean variableDeclarationMappingsWithSameReplacementTypes(Set<LeafMapping> mappingSet) {
		if(mappingSet.size() > 1) {
			Set<LeafMapping> variableDeclarationMappings = new LinkedHashSet<LeafMapping>();
			for(LeafMapping mapping : mappingSet) {
				if(mapping.getFragment1().getVariableDeclarations().size() > 0 &&
						mapping.getFragment2().getVariableDeclarations().size() > 0) {
					variableDeclarationMappings.add(mapping);
				}
			}
			if(variableDeclarationMappings.size() == mappingSet.size()) {
				LeafMapping topMapping = variableDeclarationMappings.iterator().next();
				boolean topMappingHasIdenticalTypeAndInitializer = 
						topMapping.getFragment1().getVariableDeclarations().get(0).getInitializer() != null &&
						topMapping.getFragment2().getVariableDeclarations().get(0).getInitializer() != null &&
						topMapping.getFragment1().getVariableDeclarations().get(0).getType() != null &&
						topMapping.getFragment2().getVariableDeclarations().get(0).getType() != null &&
						topMapping.getFragment1().getVariableDeclarations().get(0).getInitializer().getString().equals(topMapping.getFragment2().getVariableDeclarations().get(0).getInitializer().getString()) &&
						topMapping.getFragment1().getVariableDeclarations().get(0).getType().equals(topMapping.getFragment2().getVariableDeclarations().get(0).getType());
				Set<ReplacementType> replacementTypes = null;
				Set<LeafMapping> mappingsWithSameReplacementTypes = new LinkedHashSet<LeafMapping>();
				List<Boolean> equalNames = new ArrayList<>();
				for(LeafMapping mapping : variableDeclarationMappings) {
					equalNames.add(mapping.getFragment1().getVariableDeclarations().get(0).getVariableName().equals(mapping.getFragment2().getVariableDeclarations().get(0).getVariableName()));
					if(replacementTypes == null) {
						replacementTypes = mapping.getReplacementTypes();
						mappingsWithSameReplacementTypes.add(mapping);
					}
					else if(mapping.getReplacementTypes().equals(replacementTypes)) {
						if(!(replacementTypes.size() == 1 && replacementTypes.contains(ReplacementType.ANONYMOUS_CLASS_DECLARATION_REPLACED_WITH_LAMBDA)) &&
								!(replacementTypes.size() == 1 && replacementTypes.contains(ReplacementType.LAMBDA_REPLACED_WITH_ANONYMOUS_CLASS_DECLARATION)) &&
								!(replacementTypes.size() == 1 && replacementTypes.contains(ReplacementType.TYPE))) {
							mappingsWithSameReplacementTypes.add(mapping);
						}
					}
					else if(mapping.getReplacementTypes().containsAll(replacementTypes) || replacementTypes.containsAll(mapping.getReplacementTypes())) {
						AbstractCall invocation1 = mapping.getFragment1().invocationCoveringEntireFragment();
						AbstractCall invocation2 = mapping.getFragment2().invocationCoveringEntireFragment();
						if(invocation1 != null && invocation2 != null) {
							for(Replacement replacement : mapping.getReplacements()) {
								if(replacement.getType().equals(ReplacementType.VARIABLE_NAME) || replacement.getType().equals(ReplacementType.METHOD_INVOCATION_NAME)) {
									if(invocation1.getName().equals(replacement.getBefore()) && invocation2.getName().equals(replacement.getAfter())) {
										if(!topMappingHasIdenticalTypeAndInitializer || !mapping.containsReplacement(ReplacementType.TYPE)) {
											mappingsWithSameReplacementTypes.add(mapping);
											break;
										}
									}
								}
							}
						}
					}
				}
				if(equalNames.contains(false) && equalNames.contains(true)) {
					return false;
				}
				if(mappingsWithSameReplacementTypes.size() == mappingSet.size()) {
					List<VariableScope> scopes = new ArrayList<VariableScope>();
					for(LeafMapping m : mappingsWithSameReplacementTypes) {
						scopes.add(m.getFragment2().getVariableDeclarations().get(0).getScope());
					}
					int overlaps = 0;
					for(int i=0; i<scopes.size(); i++) {
						for(int j=i+1; j<scopes.size(); j++) {
							if(scopes.get(i).overlaps(scopes.get(j))) {
								overlaps++;
							}
						}
					}
					if(overlaps > 0)
						return true;
				}
			}
		}
		return false;
	}

	private LeafMapping findBestMappingBasedOnTryBlockMappings(Map<LeafMapping, Pair<CompositeStatementObject, CompositeStatementObject>> map, TreeSet<LeafMapping> mappingSet) {
		Map<LeafMapping, Boolean> existsMappingInParentTryBlocks = new LinkedHashMap<>();
		for(LeafMapping mapping : map.keySet()) {
			Pair<CompositeStatementObject, CompositeStatementObject> pair = map.get(mapping);
			TryStatementObject try1 = pair.getLeft().getTryContainer().isPresent() ? pair.getLeft().getTryContainer().get() : null;
			TryStatementObject try2 = pair.getRight().getTryContainer().isPresent() ? pair.getRight().getTryContainer().get() : null;
			if(try1 != null && try2 != null) {
				for(AbstractCodeMapping alreadyEstablishedMapping : mappings) {
					if(try1.getLocationInfo().subsumes(alreadyEstablishedMapping.getFragment1().getLocationInfo()) &&
							try2.getLocationInfo().subsumes(alreadyEstablishedMapping.getFragment2().getLocationInfo())) {
						existsMappingInParentTryBlocks.put(mapping, true);
						break;
					}
				}
				if(!existsMappingInParentTryBlocks.containsKey(mapping)) {
					existsMappingInParentTryBlocks.put(mapping, false);
				}
			}
		}
		Collection<Boolean> values = existsMappingInParentTryBlocks.values();
		if(values.contains(false) && values.contains(true)) {
			for(LeafMapping mapping : existsMappingInParentTryBlocks.keySet()) {
				if(existsMappingInParentTryBlocks.get(mapping)) {
					return mapping;
				}
			}
		}
		return mappingSet.first();
	}

	private Map<LeafMapping, Pair<CompositeStatementObject, CompositeStatementObject>> allMappingsNestedUnderCatchBlocks(Set<LeafMapping> mappingSet) {
		if(mappingSet.size() > 1) {
			Map<LeafMapping, Pair<CompositeStatementObject, CompositeStatementObject>> map = new LinkedHashMap<>();
			for(LeafMapping mapping : mappingSet) {
				Pair<CompositeStatementObject, CompositeStatementObject> pair = mapping.nestedUnderCatchBlock();
				if(pair != null) {
					map.put(mapping, pair);
				}
			}
			if(map.size() == mappingSet.size()) {
				return map;
			}
		}
		return null;
	}

	private LeafMapping findBestMappingBasedOnMappedSwitchCases(Pair<CompositeStatementObject, CompositeStatementObject> switchParentEntry, TreeSet<LeafMapping> mappingSet) {
		CompositeStatementObject switchParent1 = switchParentEntry.getKey();
		CompositeStatementObject switchParent2 = switchParentEntry.getValue();
		AbstractCodeMapping currentSwitchCase = null;
		for(AbstractCodeMapping mapping : this.mappings) {
			AbstractCodeFragment fragment1 = mapping.getFragment1();
			AbstractCodeFragment fragment2 = mapping.getFragment2();
			if(fragment1 instanceof AbstractStatement && fragment2 instanceof AbstractStatement) {
				AbstractStatement statement1 = (AbstractStatement)fragment1;
				AbstractStatement statement2 = (AbstractStatement)fragment2;
				CompositeStatementObject parent1 = statement1.getParent();
				CompositeStatementObject parent2 = statement2.getParent();
				if(parent1 == switchParent1 && parent2 == switchParent2 && mapping.isExact() &&
						statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_CASE) &&
						statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_CASE)) {
					currentSwitchCase = mapping;
				}
				else if(parent1 == switchParent1 && parent2 == switchParent2 &&
						statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.BREAK_STATEMENT) &&
						statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.BREAK_STATEMENT)) {
					if(currentSwitchCase != null) {
						for(LeafMapping leafMapping : mappingSet) {
							if(leafMapping.getFragment1().getIndex() > currentSwitchCase.getFragment1().getIndex() &&
									leafMapping.getFragment2().getIndex() > currentSwitchCase.getFragment2().getIndex() &&
									leafMapping.getFragment1().getIndex() < mapping.getFragment1().getIndex() &&
									leafMapping.getFragment2().getIndex() < mapping.getFragment2().getIndex()) {
								return leafMapping;
							}
						}
					}
				}
				else if(parent1 == switchParent1 && parent2 == switchParent2 &&
						statement1.getLocationInfo().getCodeElementType().equals(CodeElementType.RETURN_STATEMENT) &&
						statement2.getLocationInfo().getCodeElementType().equals(CodeElementType.RETURN_STATEMENT)) {
					if(currentSwitchCase != null) {
						for(LeafMapping leafMapping : mappingSet) {
							if(leafMapping.getFragment1().getIndex() > currentSwitchCase.getFragment1().getIndex() &&
									leafMapping.getFragment2().getIndex() > currentSwitchCase.getFragment2().getIndex() &&
									leafMapping.getFragment1().getIndex() < mapping.getFragment1().getIndex() &&
									leafMapping.getFragment2().getIndex() < mapping.getFragment2().getIndex()) {
								return leafMapping;
							}
						}
					}
				}
			}
		}
		if(currentSwitchCase != null) {
			for(LeafMapping leafMapping : mappingSet) {
				if(leafMapping.getFragment1().getIndex() > currentSwitchCase.getFragment1().getIndex() &&
						leafMapping.getFragment2().getIndex() > currentSwitchCase.getFragment2().getIndex()) {
					return leafMapping;
				}
			}
		}
		return mappingSet.first();
	}

	private Pair<CompositeStatementObject, CompositeStatementObject> multipleMappingsUnderTheSameSwitch(Set<LeafMapping> mappingSet) {
		CompositeStatementObject switchParent1 = null;
		CompositeStatementObject switchParent2 = null;
		if(mappingSet.size() > 1) {
			for(LeafMapping mapping : mappingSet) {
				AbstractCodeFragment fragment1 = mapping.getFragment1();
				AbstractCodeFragment fragment2 = mapping.getFragment2();
				if(fragment1 instanceof AbstractStatement && fragment2 instanceof AbstractStatement) {
					AbstractStatement statement1 = (AbstractStatement)fragment1;
					AbstractStatement statement2 = (AbstractStatement)fragment2;
					CompositeStatementObject parent1 = statement1.getParent();
					CompositeStatementObject parent2 = statement2.getParent();
					if(parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT) &&
							parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_STATEMENT)) {
						if(switchParent1 == null && switchParent2 == null) {
							switchParent1 = parent1;
							switchParent2 = parent2;
						}
						else if(switchParent1 != parent1 || switchParent2 != parent2) {
							return null;
						}
					}
					else {
						return null;
					}
				}
			}
		}
		if(switchParent1 != null && switchParent2 != null) {
			return Pair.of(switchParent1, switchParent2);
		}
		return null;
	}

	//the parameters renamed with very high confidence according to the signatures, before the statements are mapped:
	//the only removed and added parameters, preceded by the same common parameters, i.e., (pmf, outcomes, alphabet) -> (outcomes, pmf, sample_space),
	//or else the only removed and added parameters of a type, i.e., ExponentialRetryPolicy retryPolicy -> ExponentialRetryPolicy exponentialRetryPolicy
	private Map<String, String> renamedParameters() {
		if(renamedParameters == null) {
			renamedParameters = new LinkedHashMap<String, String>();
			List<VariableDeclaration> parameters1 = container1.getParameterDeclarationList();
			List<VariableDeclaration> parameters2 = container2.getParameterDeclarationList();
			List<String> names1 = parameters1.stream().map(VariableDeclaration::getVariableName).collect(Collectors.toList());
			List<String> names2 = parameters2.stream().map(VariableDeclaration::getVariableName).collect(Collectors.toList());
			List<VariableDeclaration> removed = new ArrayList<VariableDeclaration>();
			for(VariableDeclaration parameter1 : parameters1) {
				if(!names2.contains(parameter1.getVariableName())) {
					removed.add(parameter1);
				}
			}
			List<VariableDeclaration> added = new ArrayList<VariableDeclaration>();
			for(VariableDeclaration parameter2 : parameters2) {
				if(!names1.contains(parameter2.getVariableName())) {
					added.add(parameter2);
				}
			}
			if(removed.size() == 1 && added.size() == 1) {
				Set<String> commonBefore1 = new LinkedHashSet<String>(names1.subList(0, parameters1.indexOf(removed.get(0))));
				Set<String> commonBefore2 = new LinkedHashSet<String>(names2.subList(0, parameters2.indexOf(added.get(0))));
				if(commonBefore1.equals(commonBefore2)) {
					renamedParameters.put(removed.get(0).getVariableName(), added.get(0).getVariableName());
				}
			}
			else {
				for(VariableDeclaration parameter1 : removed) {
					if(parameter1.getType() == null) {
						continue;
					}
					List<VariableDeclaration> removedOfType = removed.stream().filter(p -> parameter1.getType().equals(p.getType())).collect(Collectors.toList());
					List<VariableDeclaration> addedOfType = added.stream().filter(p -> parameter1.getType().equals(p.getType())).collect(Collectors.toList());
					if(removedOfType.size() == 1 && addedOfType.size() == 1) {
						renamedParameters.put(parameter1.getVariableName(), addedOfType.get(0).getVariableName());
					}
				}
			}
		}
		return renamedParameters;
	}

	protected LeafMapping createLeafMapping(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2, Map<String, String> parameterToArgumentMap, boolean equalNumberOfAssertions, boolean isomorphic) {
		VariableDeclarationContainer container1 = codeFragmentOperationMap1.containsKey(leaf1) ? codeFragmentOperationMap1.get(leaf1) : this.container1;
		VariableDeclarationContainer container2 = codeFragmentOperationMap2.containsKey(leaf2) ? codeFragmentOperationMap2.get(leaf2) : this.container2;
		LeafMapping mapping = new LeafMapping(leaf1, leaf2, container1, container2);
		mapping.setMappings(mappings);
		mapping.setRenamedParameters(renamedParameters());
		mapping.setHasParentMapper(parentMapper != null);
		mapping.setArgumentization(argumentization);
		mapping.setEqualNumberOfAssertions(equalNumberOfAssertions);
		mapping.setIsomorphic(isomorphic);
		if(extractedStatements.size() > 0) {
			mapping.setExtractedStatements(extractedStatements);
		}
		int matchingArguments = 0;
		for(String key : parameterToArgumentMap.keySet()) {
			String value = parameterToArgumentMap.get(key);
			if(operationInvocation != null) {
				for(String argument : operationInvocation.arguments()) {
					if(argument.equals(value)) {
						List<LeafExpression> matchingExpressions = leaf1.findExpression(argument);
						if(matchingExpressions.size() > 0) {
							matchingArguments++;
						}
					}
				}
			}
			if(!ReplacementUtil.contains(leaf1.getString(), value)) {
				//the variable behind the reference, i.e., dequeued.push(x) -> dst.push(x) with the argument &mut dequeued
				value = LANG1.referencedValue(value);
			}
			if(!key.equals(value) && ReplacementUtil.contains(leaf2.getString(), key) && ReplacementUtil.contains(leaf1.getString(), value)) {
				mapping.addReplacement(new Replacement(value, key, ReplacementType.VARIABLE_NAME));
			}
		}
		mapping.setMatchingArgumentsWithOperationInvocation(matchingArguments);
		if(leaf1.getCreations().size() > 0 && leaf2.getCreations().size() > 0 &&
				leaf1.getCreations().get(0) instanceof ObjectCreation &&
				leaf2.getCreations().get(0) instanceof ObjectCreation) {
			ObjectCreation creation1 = (ObjectCreation) leaf1.getCreations().get(0);
			ObjectCreation creation2 = (ObjectCreation) leaf2.getCreations().get(0);
			if(creation1.isArray() && creation2.isArray() && creation1.getAnonymousClassDeclaration() != null && creation2.getAnonymousClassDeclaration() != null) {
				List<ObjectCreation> nestedCreations1 = new ArrayList<ObjectCreation>();
				for(int i=1; i<leaf1.getCreations().size(); i++) {
					if(creation1.getLocationInfo().subsumes(leaf1.getCreations().get(i).getLocationInfo()) && leaf1.getCreations().get(i) instanceof ObjectCreation) {
						nestedCreations1.add((ObjectCreation) leaf1.getCreations().get(i));
					}
				}
				List<ObjectCreation> nestedCreations2 = new ArrayList<ObjectCreation>();
				for(int i=1; i<leaf2.getCreations().size(); i++) {
					if(creation2.getLocationInfo().subsumes(leaf2.getCreations().get(i).getLocationInfo()) && leaf2.getCreations().get(i) instanceof ObjectCreation) {
						nestedCreations2.add((ObjectCreation) leaf2.getCreations().get(i));
					}
				}
				if(nestedCreations1.size() <= nestedCreations2.size()) {
					for(ObjectCreation nestedCreation1 : nestedCreations1) {
						int[] editDistance = new int[nestedCreations2.size()];
						int[] argumentIntersections = new int[nestedCreations2.size()];
						int index = 0;
						for(ObjectCreation nestedCreation2 : nestedCreations2) {
							int argumentIntersection = nestedCreation1.argumentIntersection(nestedCreation2).size();
							argumentIntersections[index] = argumentIntersection;
							int d = StringDistance.editDistance(nestedCreation1.actualString(), nestedCreation2.actualString());
							editDistance[index] = d;
							index++;
						}
						int minIndex = 0;
						int minValue = editDistance[0];
						int maxArgumentIntersection = argumentIntersections[0];
						for(int i=0; i<editDistance.length; i++) {
							if(editDistance[i] < minValue && argumentIntersections[i] > maxArgumentIntersection) {
								minValue = editDistance[i];
								maxArgumentIntersection = argumentIntersections[i];
								minIndex = i;
							}
						}
						LeafMapping newMapping = new LeafMapping(nestedCreation1.asLeafExpression(), nestedCreations2.get(minIndex).asLeafExpression(), container1, container2);
						mapping.addSubExpressionMapping(newMapping);
						nestedCreations2.remove(minIndex);
					}
				}
				else {
					for(ObjectCreation nestedCreation2 : nestedCreations2) {
						int[] editDistance = new int[nestedCreations1.size()];
						int[] argumentIntersections = new int[nestedCreations1.size()];
						int index = 0;
						for(ObjectCreation nestedCreation1 : nestedCreations1) {
							int argumentIntersection = nestedCreation1.argumentIntersection(nestedCreation2).size();
							argumentIntersections[index] = argumentIntersection;
							int d = StringDistance.editDistance(nestedCreation1.actualString(), nestedCreation2.actualString());
							editDistance[index] = d;
							index++;
						}
						int minIndex = 0;
						int minValue = editDistance[0];
						int maxArgumentIntersection = argumentIntersections[0];
						for(int i=0; i<editDistance.length; i++) {
							if(editDistance[i] < minValue && argumentIntersections[i] > maxArgumentIntersection) {
								minValue = editDistance[i];
								maxArgumentIntersection = argumentIntersections[i];
								minIndex = i;
							}
						}
						LeafMapping newMapping = new LeafMapping(nestedCreations1.get(minIndex).asLeafExpression(), nestedCreation2.asLeafExpression(), container1, container2);
						mapping.addSubExpressionMapping(newMapping);
						nestedCreations1.remove(minIndex);
					}
				}
			}
		}
		if(leaf1.getAnonymousClassDeclarations().size() > 0 && leaf2.getAnonymousClassDeclarations().size() == 0) {
			for(AnonymousClassDeclarationObject object : leaf1.getAnonymousClassDeclarations()) {
				UMLAnonymousClass anonymousClass = object.getAnonymousClass();
				if(anonymousClass != null && classDiff != null) {
					classDiff.anonymousClassUnmatched1(anonymousClass);
				}
			}
		}
		else if(leaf1.getAnonymousClassDeclarations().size() == 0 && leaf2.getAnonymousClassDeclarations().size() > 0) {
			for(AnonymousClassDeclarationObject object : leaf2.getAnonymousClassDeclarations()) {
				UMLAnonymousClass anonymousClass = object.getAnonymousClass();
				if(anonymousClass != null && classDiff != null) {
					classDiff.anonymousClassUnmatched2(anonymousClass);
				}
			}
		}
		return mapping;
	}

	protected String preprocessInput1(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		return preprocessInput(leaf1, leaf2);
	}

	protected String preprocessInput2(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		return preprocessInput(leaf2, leaf1);
	}

	private String preprocessInput(AbstractCodeFragment leaf1, AbstractCodeFragment leaf2) {
		String argumentizedString = new String(getArgumentizedString(leaf1));
		if (leaf1 instanceof StatementObject && leaf2 instanceof AbstractExpression && !leaf2.isBlockTailExpression()) {
			if (argumentizedString.startsWith(LANG1.RETURN_SPACE) && argumentizedString.endsWith(LANG1.STATEMENT_TERMINATION)) {
				argumentizedString = argumentizedString.substring(LANG1.RETURN_SPACE.length(),
						argumentizedString.lastIndexOf(LANG1.STATEMENT_TERMINATION));
			}
		}
		return argumentizedString;
	}

	//the statements of a list with a value of a function depending only on the statement and a key, i.e., the variables of a sub-condition replaced by the initializers
	//of the statements declaring them, computed once for the statement pairs of a matching loop, whose second statements are compared with the same list without one of them,
	//since the loop compares each statement of a function with each of the thousands of statements of another (webpack ac0c7db2 lib/javascript/syntax-printer.js createNodePrinter)
	static class StatementListQueries {
		private static final int MAX_DERIVATION_DEPTH = 16;
		private final AbstractCodeFragment[] statements;
		private final Set<AbstractCodeFragment> statementSet = Collections.newSetFromMap(new IdentityHashMap<>());
		private final Map<Object, List<Object[]>> queries = new HashMap<>();
		//the queries of the previous list of the loop, when it holds all these statements, i.e., the list without the statements mapped since, whose results are filtered
		private final StatementListQueries previous;
		private final int depth;
		StatementListQueries(List<? extends AbstractCodeFragment> statements, StatementListQueries previous) {
			this.statements = statements.toArray(new AbstractCodeFragment[0]);
			this.statementSet.addAll(statements);
			boolean derived = previous != null && previous.depth < MAX_DERIVATION_DEPTH && distinctStatements() && previous.statementSet.containsAll(statementSet);
			this.previous = derived ? previous : null;
			this.depth = derived ? previous.depth + 1 : 0;
		}
		boolean distinctStatements() {
			return statementSet.size() == statements.length;
		}
		//the statements with a non-null value of the function, and their values
		List<Object[]> query(Object key, java.util.function.Function<AbstractCodeFragment, Object> value) {
			List<Object[]> result = queries.get(key);
			if(result == null) {
				result = new ArrayList<>();
				if(previous != null) {
					for(Object[] entry : previous.query(key, value)) {
						if(statementSet.contains(entry[0])) {
							result.add(entry);
						}
					}
				}
				else {
					for(AbstractCodeFragment statement : statements) {
						Object v = value.apply(statement);
						if(v != null) {
							result.add(new Object[] {statement, v});
						}
					}
				}
				queries.put(key, result);
			}
			return result;
		}
	}

	protected static class ReplacementInfo {
		//statements2 are the statements of queries2 without excludedStatement2
		private StatementListQueries queries2;
		private Supplier<StatementListQueries> queries2Supplier;
		private AbstractCodeFragment excludedStatement2;
		void setQueries2(Supplier<StatementListQueries> queries2Supplier, AbstractCodeFragment excludedStatement2) {
			this.queries2Supplier = queries2Supplier;
			this.excludedStatement2 = excludedStatement2;
		}
		StatementListQueries getQueries2() {
			if(queries2Supplier != null) {
				StatementListQueries queries = queries2Supplier.get();
				//with a statement twice in the list, excluding it by identity would exclude both
				queries2 = queries.distinctStatements() ? queries : null;
				queries2Supplier = null;
			}
			return queries2;
		}
		AbstractCodeFragment getExcludedStatement2() {
			return excludedStatement2;
		}
		//the values of a query for statements2, or null without queries
		List<Object> query2(Object key, java.util.function.Function<AbstractCodeFragment, Object> value) {
			StatementListQueries queries2 = getQueries2();
			if(queries2 == null) {
				return null;
			}
			List<Object> result = new ArrayList<>();
			for(Object[] entry : queries2.query(key, value)) {
				if(entry[0] != excludedStatement2) {
					result.add(entry[1]);
				}
			}
			return result;
		}
		private String argumentizedString1;
		private String argumentizedString2;
		private int rawDistance;
		private Set<Replacement> replacements;
		private List<LeafMapping> subExpressionMappings;
		private List<? extends AbstractCodeFragment> statements1;
		private List<? extends AbstractCodeFragment> statements2;
		private List<UMLOperationBodyMapper> lambdaMappers;
		private List<String> parameterNameList1;
		private List<String> parameterNameList2;
		
		public ReplacementInfo(String argumentizedString1, String argumentizedString2,
				List<? extends AbstractCodeFragment> statements1, List<? extends AbstractCodeFragment> statements2,
				List<String> parameterNameList1, List<String> parameterNameList2) {
			this.argumentizedString1 = argumentizedString1;
			this.argumentizedString2 = argumentizedString2;
			this.statements1 = statements1;
			this.statements2 = statements2;
			this.parameterNameList1 = parameterNameList1;
			this.parameterNameList2 = parameterNameList2;
			this.rawDistance = StringDistance.editDistance(argumentizedString1, argumentizedString2);
			this.replacements = new LinkedHashSet<Replacement>();
			this.subExpressionMappings = new ArrayList<LeafMapping>();
			this.lambdaMappers = new ArrayList<UMLOperationBodyMapper>();
		}
		public String getArgumentizedString1() {
			return argumentizedString1;
		}
		public String getArgumentizedString2() {
			return argumentizedString2;
		}
		public List<? extends AbstractCodeFragment> getStatements1() {
			return statements1;
		}
		public List<? extends AbstractCodeFragment> getStatements2() {
			return statements2;
		}
		public List<String> getParameterNameList1() {
			return parameterNameList1;
		}
		public List<String> getParameterNameList2() {
			return parameterNameList2;
		}
		public void setArgumentizedString1(String string) {
			this.argumentizedString1 = string;
			this.rawDistance = StringDistance.editDistance(this.argumentizedString1, this.argumentizedString2);
		}
		public int getRawDistance() {
			return rawDistance;
		}
		public void moveLast(Replacement oldReplacement) {
			this.replacements.remove(oldReplacement);
			this.replacements.add(oldReplacement);
		}
		public void addReplacement(Replacement r) {
			this.replacements.add(r);
		}
		public void addReplacements(Set<Replacement> replacementsToBeAdded) {
			this.replacements.addAll(replacementsToBeAdded);
		}
		public void removeReplacements(Set<Replacement> replacementsToBeRemoved) {
			this.replacements.removeAll(replacementsToBeRemoved);
		}
		public Set<Replacement> getReplacements() {
			return replacements;
		}
		public List<UMLOperationBodyMapper> getLambdaMappers() {
			return lambdaMappers;
		}
		public List<Replacement> getReplacements(ReplacementType type) {
			List<Replacement> replacements = new ArrayList<Replacement>();
			for(Replacement replacement : this.replacements) {
				if(replacement.getType().equals(type)) {
					replacements.add(replacement);
				}
			}
			return replacements;
		}

		public boolean containsOnlyReplacement(ReplacementType type) {
			for(Replacement replacement : replacements) {
				if(!replacement.getType().equals(type)) {
					return false;
				}
			}
			return replacements.size() > 0;
		}

		public boolean containsReplacement(ReplacementType type) {
			for(Replacement replacement : replacements) {
				if(replacement.getType().equals(type)) {
					return true;
				}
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
		public List<LeafMapping> getSubExpressionMappings() {
			for(Replacement r : replacements) {
				if(r instanceof LeafMappingProvider) {
					LeafMappingProvider provider = (LeafMappingProvider)r;
					for(LeafMapping mapping : provider.getSubExpressionMappings()) {
						addSubExpressionMapping(mapping);
					}
				}
			}
			return subExpressionMappings;
		}
		public void addLambdaMapper(UMLOperationBodyMapper mapper) {
			lambdaMappers.add(mapper);
		}
		public boolean lambdaMapperContainsMapping(AbstractCodeMapping mapping) {
			for(UMLOperationBodyMapper mapper : lambdaMappers) {
				if(mapper.getMappings().contains(mapping)) {
					return true;
				}
			}
			return false;
		}
	}

	public void createMultiMappingsForDuplicatedStatements(Set<AbstractCodeFragment> mergedStatements,
			AbstractCodeFragment mergedToStatement, Map<String, String> parameterToArgumentMap) {
		for(AbstractCodeFragment mergedConditional : mergedStatements) {
			if(mergedConditional instanceof CompositeStatementObject) {
				CompositeStatementObject comp = (CompositeStatementObject)mergedConditional;
				Set<AbstractCodeMapping> newMappingsToBeAdded = new LinkedHashSet<>();
				for(AbstractCodeFragment leaf : comp.getLeaves()) {
					if(!alreadyMatched1(leaf) && !StringBasedHeuristics.contradictsEnclosingElseBranch(leaf, mergedToStatement)) {
						for(AbstractCodeMapping mapping : this.mappings) {
							if(mapping instanceof LeafMapping && mapping.getFragment1().getString().equals(leaf.getString()) && mergedToStatement.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
								LeafMapping newMapping = createLeafMapping(leaf, mapping.getFragment2(), parameterToArgumentMap, false, false);
								newMappingsToBeAdded.add(newMapping);
							}
						}
					}
				}
				for(CompositeStatementObject innerNode : comp.getInnerNodes()) {
					if(!alreadyMatched1(innerNode) && !StringBasedHeuristics.contradictsEnclosingElseBranch(innerNode, mergedToStatement)) {
						for(AbstractCodeMapping mapping : this.mappings) {
							if(mapping instanceof CompositeStatementObjectMapping && !mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
									mapping.getFragment1().getString().equals(innerNode.getString()) && mergedToStatement.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
								CompositeStatementObjectMapping oldMapping = (CompositeStatementObjectMapping)mapping;
								CompositeStatementObjectMapping newMapping = createCompositeMapping(innerNode, (CompositeStatementObject)mapping.getFragment2(), parameterToArgumentMap, oldMapping.getCompositeChildMatchingScore());
								newMappingsToBeAdded.add(newMapping);
								List<AbstractStatement> innerNode1Statements = innerNode.getStatements();
								List<AbstractStatement> innerNode2Statements = ((CompositeStatementObject)mapping.getFragment2()).getStatements();
								if(innerNode1Statements.size() == 1 && innerNode1Statements.get(0).getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
										innerNode2Statements.size() == 1 && innerNode2Statements.get(0).getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
									CompositeStatementObjectMapping newBlockMapping = createCompositeMapping((CompositeStatementObject)innerNode1Statements.get(0), (CompositeStatementObject)innerNode2Statements.get(0), parameterToArgumentMap, oldMapping.getCompositeChildMatchingScore());
									newMappingsToBeAdded.add(newBlockMapping);
								}
							}
						}
					}
				}
				for(AbstractCodeMapping mapping : newMappingsToBeAdded) {
					addMapping(mapping);
				}
			}
		}
	}

	public boolean isEmpty() {
		return getNonMappedLeavesT1().isEmpty() && getNonMappedInnerNodesT1().isEmpty() &&
				getNonMappedLeavesT2().isEmpty() && getNonMappedInnerNodesT2().isEmpty();
	}

	public boolean equals(Object o) {
		if(this == o) {
    		return true;
    	}
    	
    	if(o instanceof UMLOperationBodyMapper) {
    		UMLOperationBodyMapper other = (UMLOperationBodyMapper)o;
    		return this.container1.equals(other.container1) && this.container2.equals(other.container2);
    	}
    	return false;
	}

	public String toString() {
		return lambdaSignature(container1, LANG1) + " -> " + lambdaSignature(container2, LANG2);
	}

	//the parameters of a lambda container, i.e., the part of its string before the arrow of its language, or "()" for a lambda printed without arrow
	private static String lambdaSignature(VariableDeclarationContainer container, Constants LANG) {
		String s = container.toString();
		if(container instanceof LambdaExpressionObject) {
			int arrow = s.indexOf(LANG.LAMBDA_ARROW);
			return arrow >= 0 ? s.substring(0, arrow) : "()";
		}
		return s;
	}

	@Override
	public int compareTo(UMLOperationBodyMapper operationBodyMapper) {
		boolean identicalStringRepresentation1 = this.identicalBody();
		boolean identicalStringRepresentation2 = operationBodyMapper.identicalBody();
		if(identicalStringRepresentation1 != identicalStringRepresentation2) {
			if(identicalStringRepresentation1) {
				return -1;
			}
			else if(identicalStringRepresentation2) {
				return 1;
			}
		}
		int thisMappings = this.mappingsWithoutBlocks();
		for(AbstractCodeMapping mapping : this.getMappings()) {
			if(mapping.isIdenticalWithExtractedVariable() || mapping.isIdenticalWithInlinedVariable()) {
				thisMappings++;
			}
		}
		int otherMappings = operationBodyMapper.mappingsWithoutBlocks();
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			if(mapping.isIdenticalWithExtractedVariable() || mapping.isIdenticalWithInlinedVariable()) {
				otherMappings++;
			}
		}
		int thisExactMatches = this.exactMatches();
		int otherExactMatches = operationBodyMapper.exactMatches();
		if(this.involvesTestMethods() && operationBodyMapper.involvesTestMethods()) {
			List<String> intersection1 = this.stringLiteralIntersection();
			List<String> intersection2 = operationBodyMapper.stringLiteralIntersection();
			if(intersection1.size() > intersection2.size() && thisExactMatches >= otherExactMatches) {
				return -1;
			}
			else if(intersection1.size() < intersection2.size() && thisExactMatches <= otherExactMatches) {
				return 1;
			}
		}
		boolean thisEqualSignature = this.getOperation1().equalsIgnoringTypeParameters(this.getOperation2());
		boolean otherEqualSignature = operationBodyMapper.getOperation1().equalsIgnoringTypeParameters(operationBodyMapper.getOperation2());
		boolean thisConstructor = this.getOperation1().isConstructor() && this.getOperation2().isConstructor();
		boolean otherConstructor = operationBodyMapper.getOperation1().isConstructor() && operationBodyMapper.getOperation2().isConstructor();
		boolean dottedName1 = false;
		if(this.getOperation1() != null && this.getOperation2() != null && (this.getOperation1().getReceiver().isPresent() || this.getOperation2().getReceiver().isPresent())) {
			if(this.getOperation1().getReceiver().isPresent() && !this.getOperation2().getReceiver().isPresent()) {
				dottedName1 = this.getOperation2().getName().contains(this.getOperation1().getReceiver().get().getClassType());
			}
			else if(!this.getOperation1().getReceiver().isPresent() && this.getOperation2().getReceiver().isPresent()) {
				dottedName1 = this.getOperation1().getName().contains(this.getOperation2().getReceiver().get().getClassType());
			}
		}
		boolean dottedName2 = false;
		if(operationBodyMapper.getOperation1() != null && operationBodyMapper.getOperation2() != null && (operationBodyMapper.getOperation1().getReceiver().isPresent() || operationBodyMapper.getOperation2().getReceiver().isPresent())) {
			if(operationBodyMapper.getOperation1().getReceiver().isPresent() && !operationBodyMapper.getOperation2().getReceiver().isPresent()) {
				dottedName2 = operationBodyMapper.getOperation2().getName().contains(operationBodyMapper.getOperation1().getReceiver().get().getClassType());
			}
			else if(!operationBodyMapper.getOperation1().getReceiver().isPresent() && operationBodyMapper.getOperation2().getReceiver().isPresent()) {
				dottedName2 = operationBodyMapper.getOperation1().getName().contains(operationBodyMapper.getOperation2().getReceiver().get().getClassType());
			}
		}
		if(thisEqualSignature && !otherEqualSignature && !thisConstructor && !otherConstructor)
			return -1;
		else if(!thisEqualSignature && otherEqualSignature && !thisConstructor && !otherConstructor)
			return 1;
		if(thisMappings > otherMappings && thisExactMatches >= otherExactMatches) {
			return -1;
		}
		else if(thisMappings < otherMappings && thisExactMatches <= otherExactMatches) {
			return 1;
		}
		//if(thisMappings != otherMappings) {
		//	return -Integer.compare(thisMappings, otherMappings);
		//}
		else {
			if(dottedName1 && !dottedName2) {
				return -1;
			}
			else if(!dottedName1 && dottedName2) {
				return 1;
			}
			if(thisExactMatches != otherExactMatches) {
				return -Integer.compare(thisExactMatches, otherExactMatches);
			}
			else {
				int thisNonMapped = this.nonMappedElementsT2();
				int otherNonMapped = operationBodyMapper.nonMappedElementsT2();
				if(thisNonMapped != otherNonMapped) {
					return Integer.compare(thisNonMapped, otherNonMapped);
				}
				else {
					if(getOperation1() != null && getOperation2() != null && operationBodyMapper.getOperation1() != null && operationBodyMapper.getOperation2() != null) {
						if(thisEqualSignature && !otherEqualSignature) {
							return -1;
						}
						else if(!thisEqualSignature && otherEqualSignature) {
							return 1;
						}
					}
					if(this.getContainer1().getJavadoc() != null && this.getContainer2().getJavadoc() != null &&
							operationBodyMapper.getContainer1().getJavadoc() != null && operationBodyMapper.getContainer2().getJavadoc() != null) {
						boolean thisCommonJavadoc = 
								this.getContainer1().getJavadoc().getText().contains(this.getContainer2().getJavadoc().getText()) ||
								this.getContainer2().getJavadoc().getText().contains(this.getContainer1().getJavadoc().getText());
						boolean otherCommonJavadoc = 
								operationBodyMapper.getContainer1().getJavadoc().getText().contains(operationBodyMapper.getContainer2().getJavadoc().getText()) ||
								operationBodyMapper.getContainer2().getJavadoc().getText().contains(operationBodyMapper.getContainer1().getJavadoc().getText());
						if(thisCommonJavadoc && !otherCommonJavadoc) {
							return -1;
						}
						else if(!thisCommonJavadoc && otherCommonJavadoc) {
							return 1;
						}
					}
					int thisConsistentCallRenames = this.consistentCallRenames();
					int otherConsistentCallRenames = operationBodyMapper.consistentCallRenames();
					if(thisConsistentCallRenames != otherConsistentCallRenames) {
						return -Integer.compare(thisConsistentCallRenames, otherConsistentCallRenames);
					}
					int thisEditDistance = this.editDistance();
					int otherEditDistance = operationBodyMapper.editDistance();
					if(thisEditDistance != otherEditDistance) {
						return Integer.compare(thisEditDistance, otherEditDistance);
					}
					else {
						AbstractCall thisDelegate = this.getContainer2().singleStatementCallingMethod();
						AbstractCall otherDelegate = operationBodyMapper.getContainer2().singleStatementCallingMethod();
						boolean delegateArgumentInMethodName = false;
						if(thisDelegate != null && otherDelegate != null) {
							boolean thisMatch = false;
							for(String arg : thisDelegate.arguments()) {
								if(arg.startsWith("\"") && arg.endsWith("\""))
									arg = arg.substring(1, arg.length()-1);
								if(this.getContainer2().getName().toLowerCase().contains(arg)) {
									thisMatch = true;
									break;
								}
							}
							boolean otherMatch = false;
							for(String arg : otherDelegate.arguments()) {
								if(arg.startsWith("\"") && arg.endsWith("\""))
									arg = arg.substring(1, arg.length()-1);
								if(operationBodyMapper.getContainer2().getName().toLowerCase().contains(arg)) {
									otherMatch = true;
									break;
								}
							}
							delegateArgumentInMethodName = thisMatch && otherMatch;
						}
						int thisOperationNameEditDistance = this.operationNameEditDistance();
						int otherOperationNameEditDistance = operationBodyMapper.operationNameEditDistance();
						if(thisOperationNameEditDistance != otherOperationNameEditDistance && !delegateArgumentInMethodName) {
							return Integer.compare(thisOperationNameEditDistance, otherOperationNameEditDistance);
						}
						if(this.container1.getClassName().equals(this.container2.getClassName()) && operationBodyMapper.container1.getClassName().equals(operationBodyMapper.container2.getClassName())) {
							int locationSum1 = this.container1.getLocationInfo().getStartLine() + this.container2.getLocationInfo().getStartLine();
							int locationSum2 = operationBodyMapper.container1.getLocationInfo().getStartLine() + operationBodyMapper.container2.getLocationInfo().getStartLine();
							return Integer.valueOf(locationSum1).compareTo(Integer.valueOf(locationSum2));
						}
						else {
							//move method scenario
							return Integer.compare(this.packageNameEditDistance(), operationBodyMapper.packageNameEditDistance());
						}
					}
				}
			}
		}
	}

	//the renamed calls that agree with the call renames of the mappers already in the class diff, minus those that contradict them,
	//i.e., reachableInstance(x) -> notLeaking(x) agrees with reachableInstance -> notLeaking in other test methods, reachableInstance(x) -> leaking(x) contradicts it
	private int consistentCallRenames() {
		if(!(classDiff instanceof UMLClassBaseDiff baseDiff) || baseDiff.getConsistentMethodInvocationRenames() == null)
			return 0;
		return consistentCallRenames(baseDiff.getConsistentMethodInvocationRenames());
	}

	public int consistentCallRenames(Map<MethodInvocationReplacement, UMLOperationBodyMapper> establishedRenames) {
		int count = 0;
		for(MethodInvocationReplacement replacement : getMethodInvocationRenameReplacements()) {
			String nameBefore = replacement.getInvokedOperationBefore().getName();
			String nameAfter = replacement.getInvokedOperationAfter().getName();
			if(nameBefore.equals(nameAfter))
				continue;
			for(MethodInvocationReplacement established : establishedRenames.keySet()) {
				String establishedBefore = established.getInvokedOperationBefore().getName();
				String establishedAfter = established.getInvokedOperationAfter().getName();
				if(establishedBefore.equals(nameBefore) && !establishedBefore.equals(establishedAfter)) {
					count += establishedAfter.equals(nameAfter) ? 1 : -1;
					break;
				}
			}
		}
		return count;
	}

	private List<String> stringLiteralIntersection() {
		List<LeafExpression> stringLiterals1 = stringLiteralsWithAnnotations(this.getContainer1());
		List<LeafExpression> stringLiterals2 = stringLiteralsWithAnnotations(this.getContainer2());
		List<String> lit1 = StringBasedHeuristics.convertToStringList(stringLiterals1);
		List<String> lit2 = StringBasedHeuristics.convertToStringList(stringLiterals2);
		List<String> intersection1 = new ArrayList<>(lit1);
		intersection1.retainAll(lit2);
		List<String> intersection2 = new ArrayList<>(lit2);
		intersection2.retainAll(lit1);
		//return the smaller
		if(intersection1.size() < intersection2.size())
			return intersection1;
		return intersection2;
	}

	//the annotations of a parameterized test hold the values it is tested with, i.e., #[case("3ns", 3)]
	private static List<LeafExpression> stringLiteralsWithAnnotations(VariableDeclarationContainer container) {
		List<LeafExpression> stringLiterals = new ArrayList<>(container.getAllStringLiterals());
		for(UMLAnnotation annotation : container.getAnnotations()) {
			stringLiterals.addAll(annotation.getAllStringLiterals());
		}
		return stringLiterals;
	}

	private boolean identicalBody() {
		OperationBody body1 = container1.getBody();
		OperationBody body2 = container2.getBody();
		if(body1 != null && body2 != null) {
			return container1.getBodyHashCode() == container2.getBodyHashCode();
		}
		return false;
	}

	public boolean containsExtractOperationRefactoring(UMLOperation extractedOperation) {
		if(classDiff != null) {
			if(classDiff.containsExtractOperationRefactoring(container1, extractedOperation)) {
				return true;
			}
		}
		for(Refactoring ref : refactorings) {
			if(ref instanceof ExtractOperationRefactoring) {
				ExtractOperationRefactoring extractRef = (ExtractOperationRefactoring)ref;
				if(extractRef.getExtractedOperation().equals(extractedOperation)) {
					return true;
				}
			}
		}
		return false;
	}

	public boolean containsInlineOperationRefactoring(UMLOperation inlinedOperation) {
		if(classDiff != null) {
			if(classDiff.containsInlineOperationRefactoring(inlinedOperation, container2)) {
				return true;
			}
		}
		for(Refactoring ref : refactorings) {
			if(ref instanceof InlineOperationRefactoring) {
				InlineOperationRefactoring inlineRef = (InlineOperationRefactoring)ref;
				if(inlineRef.getInlinedOperation().equals(inlinedOperation)) {
					return true;
				}
			}
		}
		return false;
	}

	private List<CompositeStatementObject> getNestedTryCatch(List<? extends AbstractCodeFragment> compStatements) {
		List<CompositeStatementObject> nestedTryCatch = new ArrayList<CompositeStatementObject>();
		for(AbstractCodeFragment statement : compStatements) {
			if(statement.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) ||
					statement.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
				nestedTryCatch.add((CompositeStatementObject)statement);
			}
		}
		return nestedTryCatch;
	}

	private boolean findFragmentInLambdas(List<? extends AbstractCodeFragment> compStatements, AbstractCodeFragment fragment) {
		for(AbstractCodeFragment statement : compStatements) {
			if(statement.equals(fragment))
				return true;
			for(LambdaExpressionObject lambda : statement.getLambdas()) {
				if(lambda.getBody() != null) {
					boolean result = findFragmentInLambdas(lambda.getBody().getCompositeStatement().getStatements(), fragment);
					if(result) {
						return true;
					}
				}
			}
			if(statement instanceof TryStatementObject tryStatement && tryStatement.getParent() != null &&
					tryStatement.getParent().getOwner().isPresent() && tryStatement.getParent().getOwner().get() instanceof LambdaExpressionObject) {
				boolean result = findFragmentInLambdas(tryStatement.getChildren(), fragment);
				if(result) {
					return true;
				}
			}
		}
		return false;
	}

	private static Set<AbstractCodeFragment> leavesInLambdas(List<AbstractCodeFragment> leaves) {
		Set<AbstractCodeFragment> leavesInLambdas = new HashSet<>();
		for(AbstractCodeFragment leaf : leaves) {
			for(LambdaExpressionObject lambda : leaf.getLambdas()) {
				if(lambda.getBody() != null) {
					leavesInLambdas.addAll(lambda.getBody().getCompositeStatement().getLeaves());
				}
			}
		}
		return leavesInLambdas;
	}

	private double compositeChildMatchingScore(CompositeStatementObject comp1, CompositeStatementObject comp2, 
			Optional<ReplacementInfo> replacementInfo, Set<AbstractCodeMapping> mappings,
			List<UMLOperation> removedOperations, List<UMLOperation> addedOperations) {
		AbstractStatement ifBranch1 = ifBranchComparedWithWhenEntry(comp1, comp2);
		AbstractStatement ifBranch2 = ifBranchComparedWithWhenEntry(comp2, comp1);
		List<? extends AbstractCodeFragment> compStatements1 = ifBranch1 != null ? List.of(ifBranch1) : comp1.getChildren();
		List<? extends AbstractCodeFragment> compStatements2 = ifBranch2 != null ? List.of(ifBranch2) : comp2.getChildren();
		int childrenSize1 = compStatements1.size();
		int childrenSize2 = compStatements2.size();
		List<CompositeStatementObject> nestedTryCatch1 = getNestedTryCatch(compStatements1);
		List<CompositeStatementObject> nestedTryCatch2 = getNestedTryCatch(compStatements2);
		boolean equalIfElseIfChain = false;
		boolean reorderedIfElseIfChain = false;
		
		if(parentMapper != null && comp1.getLocationInfo().getCodeElementType().equals(comp2.getLocationInfo().getCodeElementType()) &&
				childrenSize1 == 1 && childrenSize2 == 1 && !comp1.getString().equals(LANG1.OPEN_BLOCK) && !comp2.getString().equals(LANG2.OPEN_BLOCK)) {
			if(compStatements1.get(0).getString().equals(LANG1.OPEN_BLOCK) && !compStatements2.get(0).getString().equals(LANG2.OPEN_BLOCK)) {
				CompositeStatementObject block = (CompositeStatementObject)compStatements1.get(0);
				compStatements1 = Stream.concat(comp1.getStatements().stream(), block.getChildren().stream()).toList();
			}
			if(!compStatements1.get(0).getString().equals(LANG1.OPEN_BLOCK) && compStatements2.get(0).getString().equals(LANG2.OPEN_BLOCK)) {
				CompositeStatementObject block = (CompositeStatementObject)compStatements2.get(0);
				compStatements2 = Stream.concat(comp2.getStatements().stream(), block.getChildren().stream()).toList();
			}
		}
		int mappedChildrenSize = 0;
		for(AbstractCodeMapping mapping : mappings) {
			boolean child1 = compStatements1.contains(mapping.getFragment1());
			boolean child2 = compStatements2.contains(mapping.getFragment2());
			if(child1 && child2) {
				mappedChildrenSize++;
			}
			else if(child2) {
				if(findFragmentInLambdas(compStatements1, mapping.getFragment1())) {
					mappedChildrenSize++;
				}
			}
			else if(child1) {
				if(findFragmentInLambdas(compStatements2, mapping.getFragment2())) {
					mappedChildrenSize++;
				}
			}
			else if(compStatements1.size() == compStatements2.size() && !comp1.hasLeaves() && !comp2.hasLeaves()) {
				for(int i=0; i<compStatements1.size(); i++) {
					if(compStatements1.get(i).getString().equals(LANG1.OPEN_BLOCK) && compStatements2.get(i).getString().equals(LANG2.OPEN_BLOCK) &&
							((CompositeStatementObject)compStatements1.get(i)).getChildren().contains(mapping.getFragment1()) &&
							((CompositeStatementObject)compStatements2.get(i)).getChildren().contains(mapping.getFragment2())) {
						mappedChildrenSize++;
						break;
					}
				}
			}
		}
		if(parentMapper != null && comp1.getLocationInfo().getCodeElementType().equals(comp2.getLocationInfo().getCodeElementType()) &&
				comp1.getParent() != null && comp2.getParent() != null && comp1.getParent().getLocationInfo().getCodeElementType().equals(comp2.getParent().getLocationInfo().getCodeElementType())) {
			for(AbstractCodeMapping mapping : parentMapper.mappings) {
				if(compStatements1.contains(mapping.getFragment1()) && !compStatements2.contains(mapping.getFragment2()) &&
						mapping.getFragment2().getParent() != null &&
						mapping.getFragment2().getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
						mapping.getFragment2().getParent().getParent() == null) {
					mappedChildrenSize++;
				}
				else if(compStatements2.contains(mapping.getFragment2()) && !compStatements1.contains(mapping.getFragment1()) &&
						mapping.getFragment1().getParent() != null &&
						mapping.getFragment1().getParent().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
						mapping.getFragment1().getParent().getParent() == null) {
					mappedChildrenSize++;
				}
			}
		}
		if(mappedChildrenSize == 0) {
			List<AbstractCodeFragment> leaves1 = ifBranch1 != null ? ifBranch1.getLeaves() : comp1.getLeaves();
			List<AbstractCodeFragment> leaves2 = ifBranch2 != null ? ifBranch2.getLeaves() : comp2.getLeaves();
			if(replacementInfo.isPresent()) {
				ReplacementInfo info = replacementInfo.get();
				List<Replacement> compositeReplacements = info.getReplacements(ReplacementType.COMPOSITE);
				for(Replacement r : compositeReplacements) {
					CompositeReplacement compositeReplacement = (CompositeReplacement)r;
					for(AbstractCodeFragment fragment : compositeReplacement.getAdditionallyMatchedStatements1()) {
						if(fragment instanceof CompositeStatementObject && !fragment.getLocationInfo().subsumes(comp1.getLocationInfo()) &&
								!comp1.getLocationInfo().subsumes(fragment.getLocationInfo())) {
							CompositeStatementObject additionalComposite = (CompositeStatementObject)fragment;
							List<AbstractCodeFragment> additionalLeaves = additionalComposite.getLeaves();
							if(!additionalLeaves.toString().equals(leaves2.toString())) {
								leaves1.addAll(additionalLeaves);
							}
						}
					}
					for(AbstractCodeFragment fragment : compositeReplacement.getAdditionallyMatchedStatements2()) {
						if(fragment instanceof CompositeStatementObject && !fragment.getLocationInfo().subsumes(comp2.getLocationInfo()) &&
								!comp2.getLocationInfo().subsumes(fragment.getLocationInfo())) {
							CompositeStatementObject additionalComposite = (CompositeStatementObject)fragment;
							List<AbstractCodeFragment> additionalLeaves = additionalComposite.getLeaves();
							if(!additionalLeaves.toString().equals(leaves1.toString())) {
								leaves2.addAll(additionalLeaves);
							}
						}
					}
				}
			}
			int leaveSize1 = leaves1.size();
			int leaveSize2 = leaves2.size();
			int mappedLeavesSize = 0;
			if(leaveSize1 == 0 && leaveSize2 == 0) {
				List<String> commentsWithinComp1 = extractCommentsWithinStatement(comp1, container1);
				List<String> commentsWithinComp2 = extractCommentsWithinStatement(comp2, container2);
				if(commentsWithinComp1.size() > 0 && commentsWithinComp1.equals(commentsWithinComp2)) {
					return 1.0;
				}
			}
			boolean blocksWithMappedTryContainer =
					(comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) || comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) &&
					(comp2.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) || comp2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) &&
					containsMapping(comp1.getTryContainer().get(), comp2.getTryContainer().get());
			Set<AbstractCodeFragment> leafSet1 = new HashSet<>(leaves1);
			Set<AbstractCodeFragment> leafSet2 = new HashSet<>(leaves2);
			//the statements in the lambdas of the leaves count as nested in the composite too, like the ones in the lambdas of its children, i.e., the loop in if(m_toggleToRelease) { for(...) { ... } }
			//replaced with if(toggleToRelease) { m_eventGrabberSet.RemoveAll((pair) => { ... }); } (ViveInputUtility-Unity 6ba68b49 StickyGrabbable.cs),
			//only for two composites of the same kind, as a loop corresponds to the statement with the lambda, and its block to the block of the lambda, and not to the composite and block holding that statement,
			//i.e., for(result in analysisResults) to heapAnalysis.retainedInstances.forEachIndexed { ... }, and not to is HeapAnalysisSuccess -> { ... } (leakcanary 7c149da7 HeapAnalyzerService.kt)
			CodeElementType type1 = comp1.getLocationInfo().getCodeElementType();
			boolean sameKind = type1.equals(comp2.getLocationInfo().getCodeElementType()) && !type1.equals(CodeElementType.BLOCK);
			Set<AbstractCodeFragment> lambdaLeafSet1 = sameKind ? leavesInLambdas(leaves1) : Collections.emptySet();
			Set<AbstractCodeFragment> lambdaLeafSet2 = sameKind ? leavesInLambdas(leaves2) : Collections.emptySet();
			boolean mappedInLambdas1 = false;
			boolean mappedInLambdas2 = false;
			for(AbstractCodeMapping mapping : mappings) {
				boolean leaf1 = leafSet1.contains(mapping.getFragment1());
				boolean leaf2 = leafSet2.contains(mapping.getFragment2());
				if((leaf1 && leaf2) || (leaf1 && lambdaLeafSet2.contains(mapping.getFragment2())) || (leaf2 && lambdaLeafSet1.contains(mapping.getFragment1()))) {
					boolean mappingNestedAtSameLevel = false;
					CompositeStatementObject parent1 = mapping.getFragment1().getParent();
					CompositeStatementObject parent2 = mapping.getFragment2().getParent();
					while(parent1 != null && parent2 != null) {
						if(parent1.equals(comp1) && parent2.equals(comp2)) {
							mappingNestedAtSameLevel = true;
							break;
						}
						parent1 = parent1.getParent();
						parent2 = parent2.getParent();
					}
					if(!mappingNestedAtSameLevel) {
						Set<CompositeStatementObject> ifElseIfChain1 = constructIfElseIfChain(mapping.getFragment1());
						Set<CompositeStatementObject> ifElseIfChain2 = constructIfElseIfChain(mapping.getFragment2());
						equalIfElseIfChain = ifElseIfChain1.size() == ifElseIfChain2.size() && ifElseIfChain1.size() > 1;
						if(equalIfElseIfChain) {
							List<String> list1 = new ArrayList<String>();
							for(CompositeStatementObject if1 : ifElseIfChain1) {
								list1.add(if1.getString());
							}
							List<String> list2 = new ArrayList<String>();
							for(CompositeStatementObject if2 : ifElseIfChain2) {
								list2.add(if2.getString());
							}
							if(list1.containsAll(list2) && list2.containsAll(list1) && !list1.equals(list2)) {
								reorderedIfElseIfChain = true;
							}
						}
					}
					boolean mappingUnderNestedTryCatch = false;
					if(nestedTryCatch1.isEmpty() && !nestedTryCatch2.isEmpty() && !blocksWithMappedTryContainer) {
						for(CompositeStatementObject statement : nestedTryCatch2) {
							List<? extends AbstractCodeFragment> directlyNestedStatements = statement.getChildren();
							if(directlyNestedStatements.contains(mapping.getFragment2())) {
								mappingUnderNestedTryCatch = true;
								break;
							}
							List<AbstractCodeFragment> leaves = statement.getLeaves();
							if(leaves.contains(mapping.getFragment2())) {
								mappingUnderNestedTryCatch = true;
								break;
							}
						}
					}
					else if(!nestedTryCatch1.isEmpty() && nestedTryCatch2.isEmpty() && !blocksWithMappedTryContainer) {
						for(CompositeStatementObject statement : nestedTryCatch1) {
							List<? extends AbstractCodeFragment> directlyNestedStatements = statement.getChildren();
							if(directlyNestedStatements.contains(mapping.getFragment1())) {
								mappingUnderNestedTryCatch = true;
								break;
							}
							List<AbstractCodeFragment> leaves = statement.getLeaves();
							if(leaves.contains(mapping.getFragment1())) {
								mappingUnderNestedTryCatch = true;
								break;
							}
						}
					}
					if(!mappingUnderNestedTryCatch && (!equalIfElseIfChain || reorderedIfElseIfChain)) {
						mappedLeavesSize++;
						mappedInLambdas1 = mappedInLambdas1 || !leaf1;
						mappedInLambdas2 = mappedInLambdas2 || !leaf2;
					}
				}
			}
			if(mappedInLambdas1) {
				leaveSize1 += lambdaLeafSet1.size();
			}
			if(mappedInLambdas2) {
				leaveSize2 += lambdaLeafSet2.size();
			}
			if(mappedLeavesSize == 0) {
				//check for possible extract or inline
				//a call to an added or removed method is no evidence for a block with a keyword, when no statement of the method matches a statement of the block, i.e., unsafe {
				//an empty block has no statement, which could have been extracted or inlined, i.e., the body of InitProjectKind::Bare => {} (uv 01959f80)
				int withoutMatchingLeaves = type1.isBlockWithKeyword() || comp2.getLocationInfo().getCodeElementType().isBlockWithKeyword() || leaves1.isEmpty() || leaves2.isEmpty() ? 0 : 1;
				if(leaveSize2 <= 2) {
					for(AbstractCodeFragment leaf2 : leaves2) {
						AbstractCall invocation = leaf2.invocationCoveringEntireFragment();
						if(invocation == null) {
							invocation = leaf2.assignmentInvocationCoveringEntireStatement();
						}
						UMLOperation matchingOperation = null;
						if(invocation != null && classDiff != null && (matchingOperation = classDiff.matchesOperation(invocation, addedOperations, container2)) != null && !matchingOperation.equals(container2) && !matchesRemovedOperationWithIdenticalBody(matchingOperation)) {
							int matchingLeaves = matchingLeaves(matchingOperation, leaves1);
							mappedLeavesSize += matchingLeaves > 0 ? matchingLeaves : withoutMatchingLeaves;
							leaveSize2 += matchingOperation.getBody() != null ? matchingOperation.getBody().getCompositeStatement().getLeaves().size() : 0;
						}
						if(invocation != null && classDiff != null && invocation.actualString().contains(LANG2.LAMBDA_ARROW)) {
							for(LambdaExpressionObject lambda : leaf2.getLambdas()) {
								for(AbstractCall inv : lambda.getAllOperationInvocations()) {
									if((matchingOperation = classDiff.matchesOperation(inv, addedOperations, container2)) != null && !matchingOperation.equals(container2) && !matchesRemovedOperationWithIdenticalBody(matchingOperation)) {
										int matchingLeaves = matchingLeaves(matchingOperation, leaves1);
										mappedLeavesSize += matchingLeaves > 0 ? matchingLeaves : withoutMatchingLeaves;
										leaveSize2 += matchingOperation.getBody() != null ? matchingOperation.getBody().getCompositeStatement().getLeaves().size() : 0;
									}
								}
							}
						}
						if(matchingOperation == null && classDiff != null) {
							for(AbstractCall call : leaf2.getMethodInvocations()) {
								if((matchingOperation = classDiff.matchesOperation(call, addedOperations, container2)) != null && !matchingOperation.equals(container2) && !matchesRemovedOperationWithIdenticalBody(matchingOperation) && matchingOperation.stringRepresentation().size() > 3) {
									int matchingLeaves = matchingLeaves(matchingOperation, leaves1);
									mappedLeavesSize += matchingLeaves > 0 ? matchingLeaves : withoutMatchingLeaves;
									leaveSize2 += matchingOperation.getBody() != null ? matchingOperation.getBody().getCompositeStatement().getLeaves().size() : 0;
								}
							}
						}
					}
				}
				else if(leaveSize1 <= 2) {
					for(AbstractCodeFragment leaf1 : leaves1) {
						AbstractCall invocation = leaf1.invocationCoveringEntireFragment();
						if(invocation == null) {
							invocation = leaf1.assignmentInvocationCoveringEntireStatement();
						}
						UMLOperation matchingOperation = null;
						if(invocation != null && classDiff != null && (matchingOperation = classDiff.matchesOperation(invocation, removedOperations, container1)) != null && !matchingOperation.equals(container1) && !matchesAddedOperationWithIdenticalBody(matchingOperation) && !callWithSameArguments(invocation, leaves2)) {
							int matchingLeaves = matchingLeaves(matchingOperation, leaves2);
							mappedLeavesSize += matchingLeaves > 0 ? matchingLeaves : withoutMatchingLeaves;
							leaveSize1 += matchingOperation.getBody() != null ? matchingOperation.getBody().getCompositeStatement().getLeaves().size() : 0;
						}
						if(invocation != null && classDiff != null && invocation.actualString().contains(LANG1.LAMBDA_ARROW)) {
							for(LambdaExpressionObject lambda : leaf1.getLambdas()) {
								for(AbstractCall inv : lambda.getAllOperationInvocations()) {
									if((matchingOperation = classDiff.matchesOperation(inv, removedOperations, container1)) != null && !matchingOperation.equals(container1) && !matchesAddedOperationWithIdenticalBody(matchingOperation) && !callWithSameArguments(inv, leaves2)) {
										int matchingLeaves = matchingLeaves(matchingOperation, leaves2);
										mappedLeavesSize += matchingLeaves > 0 ? matchingLeaves : withoutMatchingLeaves;
										leaveSize1 += matchingOperation.getBody() != null ? matchingOperation.getBody().getCompositeStatement().getLeaves().size() : 0;
									}
								}
							}
						}
						if(matchingOperation == null && classDiff != null) {
							for(AbstractCall call : leaf1.getMethodInvocations()) {
								if((matchingOperation = classDiff.matchesOperation(call, removedOperations, container1)) != null && !matchingOperation.equals(container1) && !matchesAddedOperationWithIdenticalBody(matchingOperation) && matchingOperation.stringRepresentation().size() > 3 && !callWithSameArguments(call, leaves2)) {
									int matchingLeaves = matchingLeaves(matchingOperation, leaves2);
									mappedLeavesSize += matchingLeaves > 0 ? matchingLeaves : withoutMatchingLeaves;
									leaveSize1 += matchingOperation.getBody() != null ? matchingOperation.getBody().getCompositeStatement().getLeaves().size() : 0;
								}
							}
						}
					}
				}
				if(leaveSize1 == 1 && leaveSize2 == 1 && leaves1.get(0).getString().equals(LANG1.CONTINUE_STATEMENT) && leaves2.get(0).getString().equals(LANG2.RETURN_NULL)) {
					mappedLeavesSize++;
				}
				if(leaveSize1 == 2 && leaveSize2 == 1 && !leaves1.get(0).getString().equals(LANG1.BREAK_STATEMENT) && leaves1.get(1).getString().equals(LANG1.BREAK_STATEMENT) && leaves2.get(0).getString().startsWith(LANG2.RETURN_SPACE)) {
					mappedLeavesSize++;
				}
			}
			int max = Math.max(leaveSize1, leaveSize2);
			if(max == 0) {
				return 0;
			}
			else {
				if(mappedLeavesSize > 0) {
					return (double)mappedLeavesSize/(double)max;
				}
				//the header of a block with braces is no evidence without any mapped statement in its body, i.e., { and unsafe {
				if((comp1.getString().equals(comp2.getString()) || sameLoopTraversal(comp1, comp2, container1, container2, LANG1, LANG2)) &&
						!comp1.getLocationInfo().getCodeElementType().isBlockWithBraces() &&
						(!comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) ||
								(comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) && blocksWithMappedTryContainer)) &&
						!comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) &&
						!comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
						!logGuard(comp1) && !nullCheck(comp1, comp2, replacementInfo) &&
						!parentMapperContainsExactMapping(comp1) && !equalIfElseIfChain && !childrenMappedInAnotherComposite(comp1, comp2) && !loopWithSiblingsMappedInAnotherBlock(comp1, comp2)) {
					return 0.01;
				}
			}
		}
		
		int max = Math.max(childrenSize1, childrenSize2);
		if(max == 0)
			return 0;
		else
			return (double)mappedChildrenSize/(double)max;
	}

	//the same header is no evidence that a loop moved to an extracted method, when no statement of its body is mapped, and the statements next to it are mapped to statements of another block,
	//i.e., state.has_field_error = true; before for err in line_errors { self.errors.push(lookup_path.apply_error_loc(...)); } in validate_field is not mapped next to
	//for err in line_errors { errors.push(err.with_outer_location(key)); } moved to validate_extra_key_value (pydantic 4c65dbda)
	private boolean loopWithSiblingsMappedInAnotherBlock(CompositeStatementObject comp1, CompositeStatementObject comp2) {
		if(parentMapper == null || !comp1.isLoop() || !comp2.isLoop()) {
			return false;
		}
		boolean siblingMappedInAnotherBlock = false;
		for(AbstractCodeMapping mapping : mappings) {
			boolean sibling1 = mapping.getFragment1().getParent() == comp1.getParent();
			boolean sibling2 = mapping.getFragment2().getParent() == comp2.getParent();
			if(sibling1 && sibling2) {
				return false;
			}
			if(sibling1 || sibling2) {
				siblingMappedInAnotherBlock = true;
			}
		}
		return siblingMappedInAnotherBlock;
	}

	//a when entry corresponds to a single branch of an if-else-if chain, so the else branch nested under the if is excluded
	private static AbstractStatement ifBranchComparedWithWhenEntry(CompositeStatementObject comp, CompositeStatementObject other) {
		if(comp.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) && comp.getStatements().size() == 2 &&
				other.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY)) {
			return comp.getStatements().get(0);
		}
		return null;
	}

	private Set<CompositeStatementObject> constructIfElseIfChain(AbstractCodeFragment fragment) {
		if(fragment.getParent() != null && fragment.getParent().getParent() != null) {
			boolean isWithinIfBranch = isIfBranch(fragment.getParent(), fragment.getParent().getParent());
			boolean isWithinElseBranch = isElseBranch(fragment.getParent(), fragment.getParent().getParent());
			boolean isWithinElseIfBranch = false;
			if(fragment.getParent().getParent().getParent() != null) {
				isWithinElseIfBranch = isElseIfBranch(fragment.getParent().getParent(), fragment.getParent().getParent().getParent());
			}
			Set<CompositeStatementObject> blocks = new LinkedHashSet<>();
			if(isWithinIfBranch && !isWithinElseIfBranch) {
				blocks.add(fragment.getParent());
				CompositeStatementObject currentIf = fragment.getParent().getParent();
				//collect child blocks
				while(currentIf != null && hasElseIfBranch(currentIf)) {
					currentIf = (CompositeStatementObject)currentIf.getStatements().get(1);
					if(currentIf.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
						if(currentIf.getStatements().get(0) instanceof CompositeStatementObject) {
							blocks.add((CompositeStatementObject)currentIf.getStatements().get(0));
						}
					}
				}
				if(hasElseBranch(currentIf)) {
					if(currentIf.getStatements().get(1) instanceof CompositeStatementObject) {
						blocks.add((CompositeStatementObject)currentIf.getStatements().get(1));
					}
				}
			}
			else if(isWithinElseIfBranch) {
				blocks.add(fragment.getParent());
				CompositeStatementObject currentIf = fragment.getParent().getParent();
				CompositeStatementObject lastIf = currentIf;
				//collect parent blocks
				while(currentIf != null && currentIf.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
					CompositeStatementObject parent = currentIf.getParent();
					if(parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
							parent.getStatements().contains(currentIf)) {
						if(parent.getStatements().get(0) instanceof CompositeStatementObject) {
							blocks.add((CompositeStatementObject)parent.getStatements().get(0));
						}
					}
					currentIf = parent;
				}
				//collect child blocks
				while(lastIf != null && hasElseIfBranch(lastIf)) {
					lastIf = (CompositeStatementObject)lastIf.getStatements().get(1);
					if(lastIf.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
						if(lastIf.getStatements().get(0) instanceof CompositeStatementObject) {
							blocks.add((CompositeStatementObject)lastIf.getStatements().get(0));
						}
					}
				}
				if(hasElseBranch(lastIf)) {
					if(lastIf.getStatements().get(1) instanceof CompositeStatementObject) {
						blocks.add((CompositeStatementObject)lastIf.getStatements().get(1));
					}
				}
			}
			else if(isWithinElseBranch) {
				blocks.add(fragment.getParent());
				CompositeStatementObject currentIf = fragment.getParent().getParent();
				//collect parent blocks
				while(currentIf != null && currentIf.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
					CompositeStatementObject parent = currentIf.getParent();
					if(parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
							parent.getStatements().contains(currentIf)) {
						if(parent.getStatements().get(0) instanceof CompositeStatementObject) {
							blocks.add((CompositeStatementObject)parent.getStatements().get(0));
						}
					}
					currentIf = parent;
				}
			}
			return new LinkedHashSet<>(extractIfParentsFromBlocks(blocks));
		}
		return Collections.emptySet();
	}

	private boolean nullCheck(CompositeStatementObject comp1, CompositeStatementObject comp2, Optional<ReplacementInfo> replacementInfo) {
		if(comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			for(AbstractExpression expression : comp1.getExpressions()) {
				if(expression.getString().endsWith(" == null")) {
					List<String> commentsWithinStatement1 = extractCommentsWithinStatement(comp1, container1);
					List<String> commentsWithinStatement2 = extractCommentsWithinStatement(comp2, container2);
					if(commentsWithinStatement1.size() > 0 || commentsWithinStatement2.size() > 0) {
						Set<String> intersection = new LinkedHashSet<>(commentsWithinStatement1);
						intersection.retainAll(commentsWithinStatement2);
						boolean onlyStatementsInMethod = false;
						if(replacementInfo.isPresent()) {
							ReplacementInfo info = replacementInfo.get();
							if(info.getStatements1().isEmpty() && info.getStatements2().isEmpty()) {
								onlyStatementsInMethod = true;
							}
						}
						if(intersection.isEmpty() && !onlyStatementsInMethod) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private boolean logGuard(CompositeStatementObject comp) {
		if(comp.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			for(AbstractExpression expression : comp.getExpressions()) {
				for(AbstractCall call : expression.getMethodInvocations()) {
					if(call.isLogGuard()) {
						return true;
					}
				}
			}
		}
		return false;
	}

	//a statement already mapped by the mapper of another extracted operation loses to an identical candidate no other extracted operation maps,
	//i.e., this.maybeReplace(result, obj, key, node) of the enter part, extracted to enterNode, and the same statement of the exit part, extracted to exitNode (babel f9480b52)
	//only the best candidate is checked, i.e., the extracted me.displayFormat = ...; is not the best candidate of var unitDefinition = interval[unit]; (Chart.js 35dcfe00)
	private LeafMapping statementExtractedInSiblingMapper(TreeSet<LeafMapping> mappings) {
		LeafMapping best = mappings.first();
		if(extractedInSiblingMapper(best.getFragment1())) {
			for(LeafMapping other : mappings) {
				if(identicalCandidateNotExtracted(other, best)) {
					return best;
				}
			}
		}
		return null;
	}

	private boolean identicalCandidateNotExtracted(AbstractCodeMapping candidate, AbstractCodeMapping extracted) {
		return candidate.getFragment2().equals(extracted.getFragment2()) && !candidate.getFragment1().equals(extracted.getFragment1()) &&
				candidate.getFragment1().getString().equals(extracted.getFragment1().getString()) && !extractedInSiblingMapper(candidate.getFragment1());
	}

	private boolean extractedInSiblingMapper(AbstractCodeFragment fragment1) {
		if(parentMapper != null) {
			for(UMLOperationBodyMapper childMapper : parentMapper.getChildMappers()) {
				if(!childMapper.getContainer2().equals(container2)) {
					for(AbstractCodeMapping mapping : childMapper.getMappings()) {
						if(mapping.getFragment1().equals(fragment1)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	//the siblings of a nested mapper include the child mappers of its ancestors, i.e., the duplicated code of buildLabel(...) extracted from one branch
	//of the original method, while the other branch is extracted into calculateLabel(...) calling buildLabel(...),
	//except the mappers of the same call, which reach the same extraction through another call tree
	private LeafMapping parentOrSiblingMapperContainsMapping(Set<LeafMapping> mappings) {
		if(parentMapper != null) {
			for(LeafMapping mapping : mappings) {
				if(parentMapper.mappings.contains(mapping)) {
					return mapping;
				}
				for(UMLOperationBodyMapper ancestor = parentMapper; ancestor != null; ancestor = ancestor.getParentMapper()) {
					for(UMLOperationBodyMapper childMapper : ancestor.getChildMappers()) {
						if(!sameCall(childMapper) && childMapper.mappings.contains(mapping)) {
							return mapping;
						}
					}
				}
			}
		}
		return null;
	}

	//calls with the same text are equal, so the calls are compared by their locations
	private boolean sameCall(UMLOperationBodyMapper mapper) {
		return operationInvocation != null && mapper.operationInvocation != null &&
				operationInvocation.getLocationInfo().equals(mapper.operationInvocation.getLocationInfo());
	}

	public boolean parentMapperContainsMapping(AbstractCodeFragment statement) {
		if(parentMapper != null) {
			for(AbstractCodeMapping mapping : parentMapper.mappings) {
				AbstractCodeFragment fragment1 = mapping.getFragment1();
				AbstractCodeFragment fragment2 = mapping.getFragment2();
				if(fragment1.equals(statement) || fragment2.equals(statement)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean parentMapperContainsExactMapping(AbstractCodeFragment statement) {
		if(parentMapper != null) {
			for(AbstractCodeMapping mapping : parentMapper.mappings) {
				AbstractCodeFragment fragment1 = mapping.getFragment1();
				AbstractCodeFragment fragment2 = mapping.getFragment2();
				if(fragment1.equals(statement) || fragment2.equals(statement)) {
					if(fragment1.getString().equals(fragment2.getString())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private double compositeChildMatchingScore(TryStatementObject try1, TryStatementObject try2, Optional<ReplacementInfo> replacementInfo, Set<AbstractCodeMapping> mappings,
			List<UMLOperation> removedOperations, List<UMLOperation> addedOperations, boolean tryWithResourceMigration) {
		double score = compositeChildMatchingScore((CompositeStatementObject)try1, (CompositeStatementObject)try2, replacementInfo, mappings, removedOperations, addedOperations);
		if(!tryWithResourceMigration) {
			List<CompositeStatementObject> catchClauses1 = try1.getCatchClauses();
			List<CompositeStatementObject> catchClauses2 = try2.getCatchClauses();
			if(catchClauses1.size() == catchClauses2.size()) {
				for(int i=0; i<catchClauses1.size(); i++) {
					double tmpScore = compositeChildMatchingScore(catchClauses1.get(i), catchClauses2.get(i), replacementInfo, mappings, removedOperations, addedOperations);
					if(tmpScore == 1) {
						score += tmpScore;
					}
				}
			}
			if(try1.getFinallyClause() != null && try2.getFinallyClause() != null) {
				double tmpScore = compositeChildMatchingScore(try1.getFinallyClause(), try2.getFinallyClause(), replacementInfo, mappings, removedOperations, addedOperations);
				if(tmpScore == 1) {
					score += tmpScore;
				}
			}
		}
		return score;
	}

	private int matchingLeaves(UMLOperation operation, List<AbstractCodeFragment> leaves) {
		int matchingLeaves = 0;
		if(operation.getBody() != null) {
			List<AbstractCodeFragment> operationLeaves = operation.getBody().getCompositeStatement().getLeaves();
			for(AbstractCodeFragment leaf : leaves) {
				for(AbstractCodeFragment operationLeaf : operationLeaves) {
					if(leaf.getString().equals(operationLeaf.getString())) {
						matchingLeaves++;
						break;
					}
				}
			}
		}
		return matchingLeaves;
	}

	//the call of a removed method is not inlined in a composite calling a method with the same arguments, but redirected to that method,
	//i.e., node = this.maybeReplace(result, obj, key, node) -> flatten = replaceNode(obj, key, node, result) (babel ddb1c718)
	private static boolean callWithSameArguments(AbstractCall call, List<AbstractCodeFragment> leaves) {
		if(call.arguments().isEmpty()) {
			return false;
		}
		List<String> arguments = new ArrayList<String>(call.arguments());
		Collections.sort(arguments);
		for(AbstractCodeFragment leaf : leaves) {
			for(AbstractCall leafCall : leaf.getMethodInvocations()) {
				if(leafCall.arguments().size() == arguments.size()) {
					List<String> leafArguments = new ArrayList<String>(leafCall.arguments());
					Collections.sort(leafArguments);
					if(leafArguments.equals(arguments)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private int callsToInlinedMethod(List<? extends AbstractCodeFragment> leaves1) {
		int counter = 0;
		for(AbstractCodeFragment leaf1 : leaves1) {
			AbstractCall invocation = leaf1.invocationCoveringEntireFragment();
			if(invocation == null) {
				invocation = leaf1.assignmentInvocationCoveringEntireStatement();
			}
			if(invocation != null && invocation.matchesOperation(container1, callSiteOperation, classDiff, modelDiff)) {
				counter++;
			}
			else {
				for(AbstractCall call : leaf1.getMethodInvocations()) {
					if(!call.equals(invocation) && call.matchesOperation(container1, callSiteOperation, classDiff, modelDiff)) {
						counter++;
						break;
					}
				}
			}
		}
		return counter;
	}

	private int callsToExtractedMethod(List<? extends AbstractCodeFragment> leaves2) {
		int counter = 0;
		List<AbstractCall> matchedCalls = new ArrayList<>();
		for(AbstractCodeFragment leaf2 : leaves2) {
			AbstractCall invocation = leaf2.invocationCoveringEntireFragment();
			if(invocation == null) {
				invocation = leaf2.assignmentInvocationCoveringEntireStatement();
			}
			if(invocation != null && invocation.matchesOperation(container2, callSiteOperation, classDiff, modelDiff)) {
				counter++;
			}
			else {
				for(AbstractCall call : leaf2.getMethodInvocations()) {
					if(!call.equals(invocation) && !identicalLocationCall(call, matchedCalls) && call.matchesOperation(container2, callSiteOperation, classDiff, modelDiff)) {
						matchedCalls.add(call);
						counter++;
						break;
					}
				}
			}
		}
		return counter;
	}

	private static boolean identicalLocationCall(AbstractCall call, List<AbstractCall> matchedCalls) {
		for(AbstractCall matchedCall : matchedCalls) {
			if(matchedCall.getLocationInfo().equals(call.getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private boolean matchesAddedOperationWithIdenticalBody(UMLOperation removedOperation) {
		if(classDiff != null) {
			List<String> stringRepresentation = removedOperation.stringRepresentation();
			for(UMLOperation addedOperation : classDiff.getAddedOperations()) {
				if(removedOperation.getBodyHashCode() == addedOperation.getBodyHashCode()) {
					return true;
				}
				List<String> commonStatements = new ArrayList<String>();
				List<String> addedOperationStringRepresentation = addedOperation.stringRepresentation();
				if(stringRepresentation.size() == addedOperationStringRepresentation.size()) {
					for(int i=0; i<stringRepresentation.size(); i++) {
						if(stringRepresentation.get(i).equals(addedOperationStringRepresentation.get(i))) {
							commonStatements.add(stringRepresentation.get(i));
						}
					}
				}
				if(commonStatements.size() >= stringRepresentation.size() - 1) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean matchesRemovedOperationWithIdenticalBody(UMLOperation addedOperation) {
		if(classDiff != null) {
			List<String> stringRepresentation = addedOperation.stringRepresentation();
			for(UMLOperation removedOperation : classDiff.getRemovedOperations()) {
				if(removedOperation.getBodyHashCode() == addedOperation.getBodyHashCode()) {
					return true;
				}
				List<String> commonStatements = new ArrayList<String>();
				List<String> removedOperationStringRepresentation = removedOperation.stringRepresentation();
				if(stringRepresentation.size() == removedOperationStringRepresentation.size()) {
					for(int i=0; i<stringRepresentation.size(); i++) {
						if(stringRepresentation.get(i).equals(removedOperationStringRepresentation.get(i))) {
							commonStatements.add(stringRepresentation.get(i));
						}
					}
				}
				if(commonStatements.size() >= stringRepresentation.size() - 1) {
					return true;
				}
			}
		}
		return false;
	}

	private UMLOperation callToExtractedMethod(AbstractCodeFragment leaf2) {
		if(classDiff != null) {
			List<UMLOperation> addedOperations = classDiff.getAddedOperations();
			if(addedOperations.size() > 0) {
				AbstractCall invocation = leaf2.invocationCoveringEntireFragment();
				if(invocation == null) {
					invocation = leaf2.assignmentInvocationCoveringEntireStatement();
				}
				UMLOperation matchingOperation = null;
				if(invocation != null && (matchingOperation = classDiff.matchesOperation(invocation, addedOperations, container2)) != null && matchingOperation.getBody() != null) {
					return matchingOperation;
				}
			}
		}
		return null;
	}

	private UMLOperation callToInlinedMethod(AbstractCodeFragment leaf1) {
		if(classDiff != null) {
			List<UMLOperation> removedOperations = classDiff.getRemovedOperations();
			if(removedOperations.size() > 0) {
				AbstractCall invocation = leaf1.invocationCoveringEntireFragment();
				if(invocation == null) {
					invocation = leaf1.assignmentInvocationCoveringEntireStatement();
				}
				UMLOperation matchingOperation = null;
				if(invocation != null && (matchingOperation = classDiff.matchesOperation(invocation, removedOperations, container1)) != null && matchingOperation.getBody() != null) {
					return matchingOperation;
				}
			}
		}
		return null;
	}

	private boolean containsCallToExtractedMethod(List<? extends AbstractCodeFragment> leaves2) {
		if(classDiff != null) {
			List<UMLOperation> addedOperations = classDiff.getAddedOperations();
			if(addedOperations.size() > 0) {
				for(AbstractCodeFragment leaf2 : leaves2) {
					AbstractCall invocation = leaf2.invocationCoveringEntireFragment();
					if(invocation == null) {
						invocation = leaf2.assignmentInvocationCoveringEntireStatement();
					}
					UMLOperation matchingOperation = null;
					if(invocation != null && (matchingOperation = classDiff.matchesOperation(invocation, addedOperations, container2)) != null && matchingOperation.getBody() != null) {
						boolean removedMethodWithIdenticalBodyFound = false;
						for(UMLOperation removedOperation : classDiff.getRemovedOperations()) {
							if(removedOperation.getBodyHashCode() == matchingOperation.getBodyHashCode()) {
								removedMethodWithIdenticalBodyFound = true;
								break;
							}
							//the Java method migrated to Kotlin is still unmatched, since its parameter types changed, i.e., int readInt(int firstByte, int prefixMask) -> fun readInt(firstByte: Int, prefixMask: Int): Int
							if(LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN) && removedOperation.getName().equals(matchingOperation.getName()) &&
									removedOperation.getParameterNameList().equals(matchingOperation.getParameterNameList())) {
								removedMethodWithIdenticalBodyFound = true;
								break;
							}
						}
						if(!removedMethodWithIdenticalBodyFound) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	//the statement does not occur in the called extracted methods and keeps its variables, so it stayed in the method under another parent;
	//used only for the two versions of a method, since in a candidate pair of different methods the kept mappings decide whether the pair is a rename or move,
	//i.e., the declarations of mappingExistsIdenticalInExtractedMethod nested in for(matchingOperation : calledOperations) instead of the if extracted to leavesCallingAddedOperations
	private static boolean stayedInMethod(AbstractCodeMapping mapping, Set<String> statementsOfCalledAddedOperations) {
		if(statementsOfCalledAddedOperations.contains(mapping.getFragment1().getString())) {
			return false;
		}
		for(Replacement replacement : mapping.getReplacements()) {
			if(replacement.getType().equals(ReplacementType.VARIABLE_NAME)) {
				return false;
			}
		}
		return true;
	}

	//the statements of the added operations with a body called by the leaves, collected once per cleanup
	private Set<String> statementsOfCalledAddedOperations(Set<String> statements, List<? extends AbstractCodeFragment> leaves2) {
		if(statements != null) {
			return statements;
		}
		statements = new HashSet<>();
		if(classDiff != null) {
			List<UMLOperation> addedOperations = classDiff.getAddedOperations();
			if(addedOperations.size() > 0) {
				for(AbstractCodeFragment leaf2 : leaves2) {
					AbstractCall invocation = leaf2.invocationCoveringEntireFragment();
					if(invocation == null) {
						invocation = leaf2.assignmentInvocationCoveringEntireStatement();
					}
					UMLOperation matchingOperation = null;
					if(invocation != null && (matchingOperation = classDiff.matchesOperation(invocation, addedOperations, container2)) != null && matchingOperation.getBody() != null) {
						for(AbstractStatement statement : matchingOperation.getBody().getCompositeStatement().getAllStatements()) {
							statements.add(statement.getString());
						}
					}
				}
			}
		}
		return statements;
	}

	//the body of the operation is not listed in the inner nodes
	private static boolean availableForExtraction(CompositeStatementObject statement, UMLOperationBodyMapper callerMapper, List<CompositeStatementObject> remainingInnerNodes) {
		return !callerMapper.alreadyMatched1(statement) && (statement.getParent() == null || remainingInnerNodes.contains(statement));
	}

	//the statement is mapped to a statement of the other parent, so it is not added, removed or moved to another parent
	private boolean mappedUnderParent(AbstractStatement statement, CompositeStatementObject otherParent, boolean firstSide) {
		for(AbstractCodeMapping mapping : mappings) {
			if((firstSide ? mapping.getFragment1() : mapping.getFragment2()) == statement) {
				return (firstSide ? mapping.getFragment2() : mapping.getFragment1()).getParent() == otherParent;
			}
		}
		return false;
	}

	public boolean containsCallToExtractedMethod() {
		Set<AbstractCodeFragment> statementsToBeIgnored = new HashSet<>();
		if(classDiff != null) {
			List<UMLOperation> addedOperations = classDiff.getAddedOperations();
			if(addedOperations.size() > 0) {
				for(AbstractCodeFragment leaf2 : getNonMappedLeavesT2()) {
					AbstractCall invocation = leaf2.invocationCoveringEntireFragment();
					if(invocation == null) {
						invocation = leaf2.assignmentInvocationCoveringEntireStatement();
					}
					UMLOperation matchingOperation = null;
					if(invocation != null && (matchingOperation = classDiff.matchesOperation(invocation, addedOperations, container2)) != null && matchingOperation.getBody() != null) {
						statementsToBeIgnored.addAll(matchingOperation.getBody().getCompositeStatement().getLeaves());
						statementsToBeIgnored.addAll(matchingOperation.getBody().getCompositeStatement().getInnerNodes());
					}
				}
			}
		}
		if(statementsToBeIgnored.size() > 0) {
			Set<String> statements = statementsToBeIgnored.stream().map(statement -> statement.getString()).collect(Collectors.toSet());
			int matchingStatements = 0;
			for(CompositeStatementObject composite : getNonMappedInnerNodesT1()) {
				if(composite.countableStatement() && statements.contains(composite.getString()))
					matchingStatements++;
			}
			for(AbstractCodeFragment statement : getNonMappedLeavesT1()) {
				if(statement.countableStatement() && statements.contains(statement.getString()))
					matchingStatements++;
			}
			return matchingStatements > 0;
		}
		return false;
	}

	public boolean containsCallToInlinedMethod() {
		Set<AbstractCodeFragment> statementsToBeIgnored = new HashSet<>();
		if(classDiff != null) {
			List<UMLOperation> removedOperations = classDiff.getRemovedOperations();
			if(removedOperations.size() > 0) {
				for(AbstractCodeFragment leaf1 : getNonMappedLeavesT1()) {
					AbstractCall invocation = leaf1.invocationCoveringEntireFragment();
					if(invocation == null) {
						invocation = leaf1.assignmentInvocationCoveringEntireStatement();
					}
					UMLOperation matchingOperation = null;
					if(invocation != null && (matchingOperation = classDiff.matchesOperation(invocation, removedOperations, container2)) != null && matchingOperation.getBody() != null) {
						statementsToBeIgnored.addAll(matchingOperation.getBody().getCompositeStatement().getLeaves());
						statementsToBeIgnored.addAll(matchingOperation.getBody().getCompositeStatement().getInnerNodes());
					}
				}
			}
		}
		if(statementsToBeIgnored.size() > 0) {
			Set<String> statements = statementsToBeIgnored.stream().map(statement -> statement.getString()).collect(Collectors.toSet());
			int matchingStatements = 0;
			for(CompositeStatementObject composite : getNonMappedInnerNodesT2()) {
				if(composite.countableStatement() && statements.contains(composite.getString()))
					matchingStatements++;
			}
			for(AbstractCodeFragment statement : getNonMappedLeavesT2()) {
				if(statement.countableStatement() && statements.contains(statement.getString()))
					matchingStatements++;
			}
			return matchingStatements > 0;
		}
		return false;
	}

	public boolean containsExtractedOrInlinedOperationInvocation(AbstractCodeMapping mapping) {
		if(containsExtractedOperationInvocation(mapping))
			return true;
		if(containsInlinedOperationInvocation(mapping))
			return true;
		return false;
	}

	public boolean containsInlinedOperationInvocation(AbstractCodeMapping mapping) {
		return containsOperationInvocation(mapping, mapping.getFragment1());
	}

	public boolean containsExtractedOperationInvocation(AbstractCodeMapping mapping) {
		return containsOperationInvocation(mapping, mapping.getFragment2());
	}

	private boolean containsOperationInvocation(AbstractCodeMapping mapping, AbstractCodeFragment fragment) {
		if(operationInvocation != null) {
			if(fragment.getLocationInfo().subsumes(operationInvocation.getLocationInfo())) {
				AbstractCall invocation = fragment.invocationCoveringEntireFragment();
				if(invocation == null) {
					invocation = fragment.assignmentInvocationCoveringEntireStatement();
				}
				if(invocation != null && invocation.equals(operationInvocation)) {
					return true;
				}
				//a component is called with an element, which is not among the method invocations, i.e., return <CollapsedSearchBar onOpen={() => setExpanded(true)} />;
				else if(operationInvocation instanceof JsxElement element && JsxElementPairs.isOutermostElement(element, fragment)) {
					return true;
				}
				else if(fragment instanceof StatementObject) {
					if(fragment.getMethodInvocations().contains(operationInvocation)) {
						return true;
					}
				}
				else if(fragment instanceof CompositeStatementObject) {
					CompositeStatementObject comp = (CompositeStatementObject)fragment;
					for(AbstractExpression exp : comp.getExpressions()) {
						if(exp.getMethodInvocations().contains(operationInvocation)) {
							return true;
						}
					}
				}
			}
			if(parentMapper != null) {
				for(UMLOperationBodyMapper childMapper : parentMapper.childMappers) {
					if(childMapper.operationInvocation != null && !this.operationInvocation.getName().equals(childMapper.operationInvocation.getName())) {
						for(AbstractCall call : fragment.getMethodInvocations()) {
							if(call.equals(childMapper.operationInvocation)) {
								return true;
							}
						}
					}
				}
			}
		}
		else if(childMappers.size() > 0) {
			for(UMLOperationBodyMapper childMapper : childMappers) {
				if(childMapper.containsExtractedOrInlinedOperationInvocation(mapping)) {
					return true;
				}
			}
		}
		return false;
	}

	public boolean containsMapping(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		if(fragment1 != null && fragment2 != null) {
			for(AbstractCodeMapping mapping : this.mappings) {
				if(mapping.getFragment1().equals(fragment1) && mapping.getFragment2().equals(fragment2)) {
					return true;
				}
			}
		}
		return false;
	}

	public boolean containsParentMapping(AbstractCodeMapping mapping) {
		CompositeStatementObject parent1 = mapping.getFragment1().getParent();
		CompositeStatementObject parent2 = mapping.getFragment2().getParent();
		if(parent1 != null && parent2 != null) {
			for(AbstractCodeMapping previousMapping : this.mappings) {
				if(previousMapping.getFragment1().equals(parent1) && previousMapping.getFragment2().equals(parent2)) {
					boolean isMethodBodyBlock1 = parent1.getParent() == null;
					boolean isMethodBodyBlock2 = parent2.getParent() == null;
					if(isMethodBodyBlock1 == isMethodBodyBlock2) {
						return true;
					}
				}
			}
			//a body with braces on one side only, i.e., if(cond) { return null; } -> if(cond) return null;
			if(parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) || parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
					parent1 = parent1.getParent(); 
				}
				while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
					parent2 = parent2.getParent(); 
				}
				for(AbstractCodeMapping previousMapping : this.mappings) {
					if(previousMapping.getFragment1().equals(parent1) && previousMapping.getFragment2().equals(parent2)) {
						return true;
					}
				}
			}
		}
		else if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			//check if mapping corresponds to the bodies of matched lambda expressions
			for(AbstractCodeMapping previousMapping : this.mappings) {
				if(previousMapping.getFragment1().getLambdas().size() > 0 && previousMapping.getFragment2().getLambdas().size() > 0) {
					LambdaExpressionObject lambda1 = previousMapping.getFragment1().getLambdas().get(0);
					LambdaExpressionObject lambda2 = previousMapping.getFragment2().getLambdas().get(0);
					if(lambda1.getBody() != null && lambda1.getBody().getCompositeStatement().equals(mapping.getFragment1()) &&
							lambda2.getBody() != null && lambda2.getBody().getCompositeStatement().equals(mapping.getFragment2())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public boolean parentIsContainerBody(AbstractCodeMapping mapping) {
		CompositeStatementObject parent1 = mapping.getFragment1().getParent();
		CompositeStatementObject parent2 = mapping.getFragment2().getParent();
		if(parent1 != null && parent2 != null && container1.getBody() != null && container2.getBody() != null) {
			if(parent1.equals(container1.getBody().getCompositeStatement()) || parent2.equals(container2.getBody().getCompositeStatement())) {
				return true;
			}
		}
		return false;
	}

	private boolean containsInvertCondition(CompositeStatementObject comp1, CompositeStatementObject comp2) {
		for(Refactoring refactoring : this.refactorings) {
			if(refactoring instanceof InvertConditionRefactoring) {
				InvertConditionRefactoring ref = (InvertConditionRefactoring)refactoring;
				if(ref.getOriginalConditional().equals(comp1) && ref.getInvertedConditional().equals(comp2)) {
					return true;
				}
			}
		}
		return false;
	}

	public Set<ReplacementType> getReplacementTypesExcludingParameterToArgumentMaps(AbstractCodeMapping mapping) {
		Set<ReplacementType> types = new LinkedHashSet<ReplacementType>();
		for(Replacement replacement : mapping.getReplacements()) {
			boolean skip = false;
			if(parameterToArgumentMap1 != null) {
				for(Entry<String, String> entry : parameterToArgumentMap1.entrySet()) {
					if(entry.getKey().equals(replacement.getBefore()) || entry.getValue().equals(replacement.getAfter())) {
						skip = true;
					}
				}
			}
			if(parameterToArgumentMap2 != null) {
				for(Entry<String, String> entry : parameterToArgumentMap2.entrySet()) {
					if(entry.getKey().equals(replacement.getBefore()) || entry.getValue().equals(replacement.getAfter())) {
						skip = true;
					}
				}
			}
			for(Refactoring r : this.refactorings) {
				if(r instanceof ExtractVariableRefactoring) {
					ExtractVariableRefactoring extract = (ExtractVariableRefactoring)r;
					AbstractExpression initializer = extract.getVariableDeclaration().getInitializer();
					if(initializer != null && initializer.getString().equals(replacement.getBefore())) {
						skip = true;
						break;
					}
				}
			}
			if(!skip) {
				types.add(replacement.getType());
			}
		}
		return types;
	}

	public int exactMappingsNestedUnderCompositeExcludingBlocks(CompositeStatementObjectMapping compositeMapping) {
		int count = 0;
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.equals(compositeMapping)) {
				break;
			}
			if(compositeMapping.getFragment1().getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) &&
					compositeMapping.getFragment2().getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo()) &&
					!mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && 
					!mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
					(mapping.getFragment1().getString().equals(mapping.getFragment2().getString()) ||
					mapping.editDistance() < 0.1)) {
				count++;
			}
		}
		return count;
	}

	public int mappingsNestedUnderCompositeExcludingBlocks(CompositeStatementObjectMapping compositeMapping) {
		int count = 0;
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.equals(compositeMapping)) {
				break;
			}
			if(compositeMapping.getFragment1().getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) &&
					compositeMapping.getFragment2().getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo()) &&
					!mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && 
					!mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				count++;
			}
		}
		return count;
	}

	public boolean identicalMappings(UMLOperationBodyMapper other) {
		if(this.mappings.size() == other.mappings.size()) {
			Iterator<AbstractCodeMapping> thisIt = this.mappings.iterator();
			Iterator<AbstractCodeMapping> otherIt = other.mappings.iterator();
			int matchCount = 0;
			while(thisIt.hasNext()) {
				AbstractCodeMapping thisMapping = thisIt.next();
				AbstractCodeMapping otherMapping = otherIt.next();
				if(thisMapping.getFragment1().getLocationInfo().equals(otherMapping.getFragment1().getLocationInfo()) &&
						thisMapping.getFragment2().getLocationInfo().equals(otherMapping.getFragment2().getLocationInfo())) {
					matchCount++;
				}
			}
			return matchCount == this.mappings.size();
		}
		return false;
	}

	public boolean equalMappedFragmentsT2(UMLOperationBodyMapper other) {
		return this.mappedFragmentsT2.equals(other.mappedFragmentsT2) && this.getRightSideReplacements().equals(other.getRightSideReplacements());
	}

	public Set<VariableDeclaration> getRemovedVariables() {
		return removedVariables;
	}

	public Set<VariableDeclaration> getAddedVariables() {
		return addedVariables;
	}

	public Set<Pair<VariableDeclaration, VariableDeclaration>> getMovedVariables() {
		return movedVariables;
	}

	public boolean hasAnonymousClassDiffNestedUnderLambda() {
		for(UMLAnonymousClassDiff diff : anonymousClassDiffs) {
			UMLAnonymousClass anonymous1 = (UMLAnonymousClass) diff.getOriginalClass();
			UMLAnonymousClass anonymous2 = (UMLAnonymousClass) diff.getNextClass();
			if(anonymous1.getParentContainers().size() > 0 && anonymous2.getParentContainers().size() > 0) {
				VariableDeclarationContainer container1 = anonymous1.getParentContainers().iterator().next();
				VariableDeclarationContainer container2 = anonymous2.getParentContainers().iterator().next();
				boolean nestedUnderLambda1 = false;
				for(LambdaExpressionObject lambda1 : container1.getAllLambdas()) {
					if(lambda1.getAnonymousClassList().contains(anonymous1)) {
						nestedUnderLambda1 = true;
					}
				}
				boolean nestedUnderLambda2 = false;
				for(LambdaExpressionObject lambda2 : container2.getAllLambdas()) {
					if(lambda2.getAnonymousClassList().contains(anonymous2)) {
						nestedUnderLambda2 = true;
					}
				}
				return nestedUnderLambda1 && nestedUnderLambda2;
			}
		}
		return false;
	}
}
