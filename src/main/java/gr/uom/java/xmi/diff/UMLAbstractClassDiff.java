package gr.uom.java.xmi.diff;


import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import gr.uom.java.xmi.annotation.source.ArgumentsSourceAnnotation;
import gr.uom.java.xmi.annotation.source.MethodSourceAnnotation;
import com.github.difflib.DiffUtils;
import com.github.difflib.patch.AbstractDelta;
import com.github.difflib.patch.Patch;
import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringMinerTimedOutException;
import org.refactoringminer.api.RefactoringType;
import org.refactoringminer.util.PathFileUtils;
import org.refactoringminer.util.PrefixSuffixUtils;

import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.InferredType;
import gr.uom.java.xmi.PreprocessorBranch;
import gr.uom.java.xmi.LeafType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.ModuleContainer;
import gr.uom.java.xmi.SourceAnnotation;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLAnnotation;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLClassMatcher;
import gr.uom.java.xmi.UMLClassMatcher.MatchResult;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLEnumConstant;
import gr.uom.java.xmi.UMLInitializer;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.Visibility;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.ReplacementAlgorithm;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.LeafMapping;
import gr.uom.java.xmi.decomposition.MethodReference;
import gr.uom.java.xmi.decomposition.ObjectCreation;
import gr.uom.java.xmi.decomposition.OperationBody;
import gr.uom.java.xmi.decomposition.OperationInvocation;
import gr.uom.java.xmi.decomposition.ReplacementUtil;
import gr.uom.java.xmi.decomposition.StatementObject;
import gr.uom.java.xmi.decomposition.StringBasedHeuristics;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.decomposition.replacement.CompositeReplacement;
import gr.uom.java.xmi.decomposition.replacement.ConsistentReplacementDetector;
import gr.uom.java.xmi.decomposition.replacement.MergeVariableReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;
import gr.uom.java.xmi.decomposition.replacement.SplitVariableReplacement;

public abstract class UMLAbstractClassDiff {
	protected List<UMLOperation> addedOperations;
	protected List<UMLOperation> removedOperations;
	protected List<UMLOperation> addedNestedOperations;
	protected List<UMLOperation> removedNestedOperations;
	protected List<UMLClass> removedNestedClasses;
	protected List<UMLClass> addedNestedClasses;
	protected List<UMLInitializer> addedInitializers;
	protected List<UMLInitializer> removedInitializers;
	protected List<UMLAttribute> addedAttributes;
	protected List<UMLAttribute> removedAttributes;
	protected List<UMLOperationBodyMapper> operationBodyMapperList;
	protected List<UMLAttributeDiff> attributeDiffList;
	protected List<UMLEnumConstantDiff> enumConstantDiffList;
	protected List<Pair<UMLAttribute, UMLAttribute>> commonAtrributes;
	private Set<AttributeIdentityPair> commonAttributeIdentities = new HashSet<AttributeIdentityPair>();
	protected Set<Pair<UMLEnumConstant, UMLEnumConstant>> commonEnumConstants;
	protected UMLAbstractClass originalClass;
	protected UMLAbstractClass nextClass;
	protected List<UMLEnumConstant> addedEnumConstants;
	protected List<UMLEnumConstant> removedEnumConstants;
	protected List<UMLAnonymousClass> addedAnonymousClasses;
	protected List<UMLAnonymousClass> removedAnonymousClasses;
	private static final ThreadLocal<List<Runnable>> recordedAnonymousClassChanges = new ThreadLocal<List<Runnable>>();
	protected Set<CandidateMergeMethodRefactoring> candidateMethodMerges = new LinkedHashSet<CandidateMergeMethodRefactoring>();
	private List<SplitOperationRefactoring> testSplits = new ArrayList<>();
	protected Set<CandidateSplitMethodRefactoring> candidateMethodSplits = new LinkedHashSet<CandidateSplitMethodRefactoring>();
	private Set<CandidateAttributeRefactoring> candidateAttributeRenames = new LinkedHashSet<CandidateAttributeRefactoring>();
	private Set<CandidateMergeVariableRefactoring> candidateAttributeMerges = new LinkedHashSet<CandidateMergeVariableRefactoring>();
	private Set<CandidateSplitVariableRefactoring> candidateAttributeSplits = new LinkedHashSet<CandidateSplitVariableRefactoring>();
	private Map<UMLOperationBodyMapper, List<ParameterizeTestRefactoring>> testsParameterizedThroughHelper = new HashMap<>();
	private Map<Replacement, Set<CandidateAttributeRefactoring>> renameMap = new LinkedHashMap<Replacement, Set<CandidateAttributeRefactoring>>();
	private Map<MergeVariableReplacement, Set<CandidateMergeVariableRefactoring>> mergeMap = new LinkedHashMap<MergeVariableReplacement, Set<CandidateMergeVariableRefactoring>>();
	private Map<SplitVariableReplacement, Set<CandidateSplitVariableRefactoring>> splitMap = new LinkedHashMap<SplitVariableReplacement, Set<CandidateSplitVariableRefactoring>>();
	protected List<Refactoring> refactorings;
	protected UMLModelDiff modelDiff;
	protected UMLAnnotationListDiff annotationListDiff;
	private UMLTypeListDiff interfaceListDiff;
	private UMLTypeListDiff permittedTypeListDiff;
	private UMLCommentListDiff commentListDiff;
	private List<UMLClassDiff> nestedClassDiffList;
	private static final List<String> collectionAPINames = List.of("get", "add", "contains", "put", "putAll", "addAll", "equals");
	private static final int MAXIMUM_NUMBER_OF_COMPARED_METHODS = 20;
	public static final double MAX_OPERATION_NAME_DISTANCE = 0.4;
	public final Constants LANG1;
	public final Constants LANG2;
	private Map<MethodInvocationReplacement, UMLOperationBodyMapper> consistentMethodInvocationRenamesInModel;
	protected Map<MethodInvocationReplacement, UMLOperationBodyMapper> consistentMethodInvocationRenames;
	protected Set<UMLOperationBodyMapper> potentialCodeMoveBetweenSetUpTearDownMethods = new LinkedHashSet<>();
	private Set<UMLOperationBodyMapper> movedMethodsInDifferentPositionWithinFile = new LinkedHashSet<>();
	protected Set<Pair<UMLOperationBodyMapper, UMLOperationBodyMapper>> calledBy = new LinkedHashSet<>();
	private Set<UMLOperationBodyMapper> extractMethodCandidates = new LinkedHashSet<>();
	private int removedOperationDelegates;
	
	public UMLAbstractClassDiff(UMLAbstractClass originalClass, UMLAbstractClass nextClass, UMLModelDiff modelDiff) {
		this.LANG1 = PathFileUtils.getLang(originalClass.getLocationInfo().getFilePath());
		this.LANG2 = PathFileUtils.getLang(nextClass.getLocationInfo().getFilePath());
		this.addedOperations = new ArrayList<UMLOperation>();
		this.removedOperations = new ArrayList<UMLOperation>();
		this.addedNestedOperations = new ArrayList<UMLOperation>();
		this.removedNestedOperations = new ArrayList<UMLOperation>();
		this.addedNestedClasses = new ArrayList<UMLClass>();
		this.removedNestedClasses = new ArrayList<UMLClass>();
		this.addedInitializers = new ArrayList<UMLInitializer>();
		this.removedInitializers = new ArrayList<UMLInitializer>();
		this.addedAttributes = new ArrayList<UMLAttribute>();
		this.removedAttributes = new ArrayList<UMLAttribute>();
		this.addedEnumConstants = new ArrayList<UMLEnumConstant>();
		this.removedEnumConstants = new ArrayList<UMLEnumConstant>();
		this.addedAnonymousClasses = new ArrayList<UMLAnonymousClass>();
		this.removedAnonymousClasses = new ArrayList<UMLAnonymousClass>();
		this.operationBodyMapperList = new ArrayList<UMLOperationBodyMapper>();
		this.attributeDiffList = new ArrayList<UMLAttributeDiff>();
		this.enumConstantDiffList = new ArrayList<UMLEnumConstantDiff>();
		this.commonAtrributes = new ArrayList<Pair<UMLAttribute, UMLAttribute>>();
		this.commonEnumConstants = new LinkedHashSet<Pair<UMLEnumConstant, UMLEnumConstant>>();
		this.nestedClassDiffList = new ArrayList<UMLClassDiff>();
		this.refactorings = new ArrayList<Refactoring>();
		this.originalClass = originalClass;
		this.nextClass = nextClass;
		this.modelDiff = modelDiff;
		this.interfaceListDiff = new UMLTypeListDiff(originalClass.getImplementedInterfaces(), nextClass.getImplementedInterfaces());
		this.permittedTypeListDiff = new UMLTypeListDiff(originalClass.getPermittedTypes(), nextClass.getPermittedTypes());
		processAnnotations();
	}

	//computed when the operations are paired, from the class diffs processed before this class diff
	private Map<MethodInvocationReplacement, UMLOperationBodyMapper> getConsistentMethodInvocationRenamesInModel() {
		if(consistentMethodInvocationRenamesInModel == null) {
			consistentMethodInvocationRenamesInModel = findConsistentMethodInvocationRenamesInModelDiff();
		}
		return consistentMethodInvocationRenamesInModel;
	}

	public List<UMLOperation> getAddedNestedOperations() {
		return addedNestedOperations;
	}

	public List<UMLOperation> getAddedNestedOperationsRecursively() {
		List<UMLOperation> all = new ArrayList<>(addedNestedOperations);
		for(UMLOperation op : addedNestedOperations) {
			all.addAll(op.getNestedOperations());
		}
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			for(UMLAnonymousClassDiff anonymousDiff : mapper.getAnonymousClassDiffs()) {
				all.addAll(anonymousDiff.getAddedNestedOperations());
			}
		}
		return all;
	}

	public List<UMLOperation> getRemovedNestedOperations() {
		return removedNestedOperations;
	}

	public List<UMLOperation> getRemovedNestedOperationsRecursively() {
		List<UMLOperation> all = new ArrayList<>(removedNestedOperations);
		for(UMLOperation op : removedNestedOperations) {
			all.addAll(op.getNestedOperations());
		}
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			for(UMLAnonymousClassDiff anonymousDiff : mapper.getAnonymousClassDiffs()) {
				all.addAll(anonymousDiff.getRemovedNestedOperations());
			}
		}
		return all;
	}

	public List<UMLOperation> getAddedOperations() {
		return addedOperations;
	}

	public List<UMLClass> getRemovedNestedClasses() {
		return removedNestedClasses;
	}

	public List<UMLClass> getAddedNestedClasses() {
		return addedNestedClasses;
	}

	public List<UMLOperation> getAddedAndExtractedOperations() {
		List<UMLOperation> operations = new ArrayList<UMLOperation>(addedOperations);
		for(Refactoring r : refactorings) {
			if(r instanceof ExtractOperationRefactoring) {
				ExtractOperationRefactoring extract = (ExtractOperationRefactoring)r;
				VariableDeclarationContainer extractedOperation = extract.getExtractedOperation();
				if(!operations.contains(extractedOperation) && extractedOperation instanceof UMLOperation op) {
					operations.add(op);
				}
			}
		}
		return operations;
	}

	public List<UMLOperation> getRemovedOperations() {
		return removedOperations;
	}

	public List<UMLInitializer> getAddedInitializers() {
		return addedInitializers;
	}

	public List<UMLInitializer> getRemovedInitializers() {
		return removedInitializers;
	}

	public List<UMLEnumConstant> getAddedEnumConstants() {
		return addedEnumConstants;
	}

	public List<UMLEnumConstant> getRemovedEnumConstants() {
		return removedEnumConstants;
	}

	public List<UMLAttribute> getAddedAttributes() {
		return addedAttributes;
	}

	public List<UMLAttribute> getRemovedAttributes() {
		return removedAttributes;
	}

	//the added field returned by the getter of an added property, which a field moved to this class becomes, i.e., private Dictionary<TSetting, bool> values;
	//of public Dictionary<TSetting, bool> Values { get { return values; } }, when the settings of a subclass are pulled up as values
	public UMLAttribute addedBackingField(UMLAttribute property) {
		if(!addedAttributes.contains(property) || property.getCustomGetter().isEmpty()) {
			return null;
		}
		String backingName = returnedAttributeName(property.getCustomGetter().get());
		if(backingName == null || backingName.equals(property.getName())) {
			return null;
		}
		UMLAttribute backingField = nextClass.attributeWithName(backingName);
		return backingField != null && !backingField.isProperty() && addedAttributes.contains(backingField) ? backingField : null;
	}

	//the attribute returned by the last return statement of a getter, i.e., return m_x; of get { return m_x; } and of => m_x,
	//or return cache; of a getter that creates the cached value first
	static String returnedAttributeName(UMLOperation getter) {
		if(getter.getBody() == null) {
			return null;
		}
		String returned = null;
		for(AbstractCodeFragment leaf : getter.getBody().getCompositeStatement().getLeaves()) {
			if(leaf.getLocationInfo().getCodeElementType().equals(CodeElementType.RETURN_STATEMENT)) {
				returned = leaf.getString();
			}
		}
		if(returned == null || !returned.startsWith(getter.getLANG().RETURN_SPACE)) {
			return null;
		}
		String expression = returned.substring(getter.getLANG().RETURN_SPACE.length()).trim();
		if(expression.endsWith(";")) {
			expression = expression.substring(0, expression.length() - 1).trim();
		}
		if(expression.startsWith(getter.getLANG().THIS_DOT)) {
			expression = expression.substring(getter.getLANG().THIS_DOT.length());
		}
		return expression.matches("[A-Za-z_][A-Za-z0-9_]*") ? expression : null;
	}

	//the backing fields of a renamed property, renamed with it, i.e., m_HandleFlags -> m_SelectionFlags of
	//public HandleFlags handleFlags { get { return m_HandleFlags; } } -> public SelectionFlags selectionFlags { get { return m_SelectionFlags; } }
	protected Set<Refactoring> renamedBackingField(UMLAttribute originalProperty, UMLAttribute nextProperty) throws RefactoringMinerTimedOutException {
		UMLAttribute nextField = addedBackingField(nextProperty);
		if(nextField == null || !originalProperty.isProperty() || originalProperty.getCustomGetter().isEmpty()) {
			return Collections.emptySet();
		}
		String originalName = returnedAttributeName(originalProperty.getCustomGetter().get());
		UMLAttribute originalField = originalName != null ? originalClass.attributeWithName(originalName) : null;
		if(originalField == null || originalField.isProperty() || !removedAttributes.contains(originalField)) {
			return Collections.emptySet();
		}
		UMLAttributeDiff attributeDiff = new UMLAttributeDiff(originalField, nextField, this, modelDiff);
		if(attributeDiffList.contains(attributeDiff)) {
			return Collections.emptySet();
		}
		attributeDiffList.add(attributeDiff);
		return attributeDiff.getRefactorings(Collections.emptySet());
	}

	//the removed and added definitions of a renamed member, outside the class declaring it, as one renamed attribute,
	//i.e., const int PlanFragment::kEndpointUUIDFieldNumber; -> const int PlanFragment::kAssignedEndpointUUIDFieldNumber; of BitControl.pb.cc,
	//like the definitions of the renamed member functions, i.e., OperatorProfile::has_optimal_mem_allocation() -> OperatorProfile::has_max_allocation() (drill a3f8b366)
	public List<Refactoring> renameAttributeDefinition(UMLAttribute removedAttribute, UMLAttribute addedAttribute) throws RefactoringMinerTimedOutException {
		UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, addedAttribute, this, modelDiff);
		removedAttributes.remove(removedAttribute);
		addedAttributes.remove(addedAttribute);
		attributeDiffList.add(attributeDiff);
		List<Refactoring> definitionRefactorings = new ArrayList<>();
		definitionRefactorings.add(new RenameAttributeRefactoring(removedAttribute, addedAttribute, new LinkedHashSet<>(), new LinkedHashSet<>()));
		definitionRefactorings.addAll(attributeDiff.getRefactorings());
		refactorings.addAll(definitionRefactorings);
		return definitionRefactorings;
	}

	public List<UMLAnonymousClass> getAddedAnonymousClasses() {
		return addedAnonymousClasses;
	}

	public List<UMLAnonymousClass> getRemovedAnonymousClasses() {
		return removedAnonymousClasses;
	}

	public List<UMLOperationBodyMapper> getOperationBodyMapperList() {
		return operationBodyMapperList;
	}

	//the mappers by the offsets of the expressions of the original class they replaced in their statement mappings, computed when first needed
	private Map<Long, UMLOperationBodyMapper> mappersByReplacedExpressionOffsets;
	//the mappers by the offsets of the statements of the original class they left unmatched, computed when first needed
	private Map<Long, UMLOperationBodyMapper> mappersByUnmatchedStatementOffsets;
	//the offsets of the operations of the next class calling each mapper's operation or called by it, computed when first needed
	private Map<UMLOperationBodyMapper, Set<Long>> callRelatedOperationOffsets;
	//the offsets of the operations of the next class, computed when first needed
	private Set<Long> nextOperationOffsets;

	private static long offsets(int startOffset, int endOffset) {
		return ((long) startOffset << 32) | endOffset;
	}

	//the mapper that replaced the expression of the original class at the given offsets in one of its statement mappings, or null
	public UMLOperationBodyMapper getMapperReplacingExpression(int startOffset, int endOffset) {
		if(mappersByReplacedExpressionOffsets == null) {
			mappersByReplacedExpressionOffsets = new HashMap<>();
			for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
				for(AbstractCodeMapping mapping : mapper.getMappings()) {
					for(Replacement replacement : mapping.getReplacements()) {
						for(LeafExpression expression : mapping.getFragment1().findExpression(replacement.getBefore())) {
							LocationInfo location = expression.getLocationInfo();
							mappersByReplacedExpressionOffsets.put(offsets(location.getStartOffset(), location.getEndOffset()), mapper);
						}
					}
				}
			}
		}
		return mappersByReplacedExpressionOffsets.get(offsets(startOffset, endOffset));
	}

	//the mapper that left the statement of the original class at the given offsets unmatched, i.e., a deleted statement, or null
	public UMLOperationBodyMapper getMapperLeavingStatementUnmatched(int startOffset, int endOffset) {
		if(mappersByUnmatchedStatementOffsets == null) {
			mappersByUnmatchedStatementOffsets = new HashMap<>();
			for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
				for(AbstractCodeFragment statement : mapper.getNonMappedLeavesT1()) {
					LocationInfo location = statement.getLocationInfo();
					mappersByUnmatchedStatementOffsets.put(offsets(location.getStartOffset(), location.getEndOffset()), mapper);
				}
			}
		}
		return mappersByUnmatchedStatementOffsets.get(offsets(startOffset, endOffset));
	}

	//whether the code at the given offsets of the next class is an operation
	public boolean isNextOperation(int startOffset, int endOffset) {
		if(nextOperationOffsets == null) {
			nextOperationOffsets = new HashSet<>();
			for(UMLOperation operation : nextClass.getOperations()) {
				nextOperationOffsets.add(offsets(operation.getLocationInfo().getStartOffset(), operation.getLocationInfo().getEndOffset()));
			}
		}
		return nextOperationOffsets.contains(offsets(startOffset, endOffset));
	}

	//whether the code at the given offsets of the next class is the mapper's operation, or an operation calling it or called by it,
	//to which an expression replaced in the mapper may have moved, i.e., to the callers as the argument of a new parameter
	public boolean isCallRelatedOperation(UMLOperationBodyMapper mapper, int startOffset, int endOffset) {
		if(callRelatedOperationOffsets == null) {
			callRelatedOperationOffsets = new HashMap<>();
		}
		Set<Long> related = callRelatedOperationOffsets.get(mapper);
		if(related == null) {
			related = new HashSet<>();
			VariableDeclarationContainer container = mapper.getContainer2();
			Set<String> calledNames = new HashSet<>();
			for(AbstractCall invocation : container.getAllOperationInvocations()) {
				calledNames.add(invocation.getName());
			}
			related.add(offsets(container.getLocationInfo().getStartOffset(), container.getLocationInfo().getEndOffset()));
			for(UMLOperation operation : nextClass.getOperations()) {
				boolean calls = calledNames.contains(operation.getName());
				for(AbstractCall invocation : operation.getAllOperationInvocations()) {
					if(invocation.getName().equals(container.getName())) {
						calls = true;
					}
				}
				if(calls) {
					related.add(offsets(operation.getLocationInfo().getStartOffset(), operation.getLocationInfo().getEndOffset()));
				}
			}
			callRelatedOperationOffsets.put(mapper, related);
		}
		return related.contains(offsets(startOffset, endOffset));
	}

	public List<UMLOperationBodyMapper> getOperationBodyMapperListIncludingNestedMappersInAnonymousClassDiffs() {
		ArrayList<UMLOperationBodyMapper> mappers = new ArrayList<>(operationBodyMapperList);
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			for(UMLAnonymousClassDiff anonymousDiff : mapper.getAnonymousClassDiffs()) {
				for(UMLOperationBodyMapper nestedMapper : anonymousDiff.getOperationBodyMapperList()) {
					if(nestedMapper.nonMappedElementsT1() > 0) {
						mappers.add(nestedMapper);
					}
				}
			}
		}
		return mappers;
	}

	public List<UMLAttributeDiff> getAttributeDiffList() {
		return attributeDiffList;
	}

	public List<Pair<UMLAttribute, UMLAttribute>> getCommonAtrributes() {
		return commonAtrributes;
	}

	//the attributes are compared by identity, since a module can assign the same name more than once, i.e., tool = known_args.tool and later tool = bench_data.tool
	protected void addCommonAttributes(UMLAttribute attribute1, UMLAttribute attribute2) {
		if(commonAttributeIdentities.add(new AttributeIdentityPair(attribute1, attribute2))) {
			commonAtrributes.add(Pair.of(attribute1, attribute2));
		}
	}

	private record AttributeIdentityPair(UMLAttribute left, UMLAttribute right) {
		@Override
		public boolean equals(Object o) {
			return o instanceof AttributeIdentityPair other && left == other.left && right == other.right;
		}

		@Override
		public int hashCode() {
			return 31 * System.identityHashCode(left) + System.identityHashCode(right);
		}
	}

	public List<UMLEnumConstantDiff> getEnumConstantDiffList() {
		return enumConstantDiffList;
	}

	public Set<Pair<UMLEnumConstant, UMLEnumConstant>> getCommonEnumConstants() {
		return commonEnumConstants;
	}

	public List<UMLClassDiff> getNestedClassDiffList() {
		return nestedClassDiffList;
	}

	/**
	 * Mappers constructed in parallel must not change the added/removed anonymous class lists, which are shared.
	 * While recording is active on the current thread, the changes are collected so that they can be applied later in a deterministic order.
	 */
	public static List<Runnable> startRecordingAnonymousClassChanges() {
		List<Runnable> changes = new ArrayList<Runnable>();
		recordedAnonymousClassChanges.set(changes);
		return changes;
	}

	public static void stopRecordingAnonymousClassChanges() {
		recordedAnonymousClassChanges.remove();
	}

	private static void changeAnonymousClasses(Runnable change) {
		List<Runnable> changes = recordedAnonymousClassChanges.get();
		if(changes != null) {
			changes.add(change);
		}
		else {
			change.run();
		}
	}

	public void anonymousClassesMatched(UMLAnonymousClass anonymousClass1, UMLAnonymousClass anonymousClass2) {
		changeAnonymousClasses(() -> {
			removedAnonymousClasses.remove(anonymousClass1);
			addedAnonymousClasses.remove(anonymousClass2);
		});
	}

	public void anonymousClassUnmatched1(UMLAnonymousClass anonymousClass) {
		changeAnonymousClasses(() -> {
			if(!removedAnonymousClasses.contains(anonymousClass)) {
				removedAnonymousClasses.add(anonymousClass);
			}
		});
	}

	public void anonymousClassUnmatched2(UMLAnonymousClass anonymousClass) {
		changeAnonymousClasses(() -> {
			if(!addedAnonymousClasses.contains(anonymousClass)) {
				addedAnonymousClasses.add(anonymousClass);
			}
		});
	}

	public void reportAddedAnonymousClass(UMLAnonymousClass umlClass) {
		this.addedAnonymousClasses.add(umlClass);
	}

	public void reportRemovedAnonymousClass(UMLAnonymousClass umlClass) {
		this.removedAnonymousClasses.add(umlClass);
	}

	public void addOperationBodyMapper(UMLOperationBodyMapper operationBodyMapper) throws RefactoringMinerTimedOutException {
		this.operationBodyMapperList.add(operationBodyMapper);
		if(operationBodyMapper.getOperation1() != null && operationBodyMapper.getOperation2() != null) {
			if(operationBodyMapper.getOperation1().getNestedOperations().size() > 0 || operationBodyMapper.getOperation2().getNestedOperations().size() > 0) {
				processNestedOperations(operationBodyMapper.getOperation1(), operationBodyMapper.getOperation2());
			}
			if(operationBodyMapper.getOperation1().getNestedClasses().size() > 0 || operationBodyMapper.getOperation2().getNestedClasses().size() > 0) {
				processNestedClasses(operationBodyMapper.getOperation1(), operationBodyMapper.getOperation2());
			}
			operationBodyMapper.diffTypeAliases(operationBodyMapper.getOperation1().getTypeAliases(), operationBodyMapper.getOperation2().getTypeAliases());
		}
	}

	private void processNestedClasses(UMLOperation operation1, UMLOperation operation2) throws RefactoringMinerTimedOutException {
		String name1 = operation1.getNestedClasses().toString();
		String name2 = operation2.getNestedClasses().toString();
		boolean condition = name1.equals(name2);
		if(!condition && name1.contains("module.exports.")) {
			String updated = name1.replace("module.exports.", ".");
			if(updated.equals(name2)) {
				condition = true;
			}
			String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(updated, name2);
			String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(updated, name2);
			if(!commonPrefix.isEmpty() || !commonSuffix.isEmpty()) {
				int beginIndexS1 = updated.indexOf(commonPrefix) + commonPrefix.length();
				int endIndexS1 = updated.lastIndexOf(commonSuffix);
				String diff1 = beginIndexS1 > endIndexS1 ? "" :	updated.substring(beginIndexS1, endIndexS1);
				int beginIndexS2 = name2.indexOf(commonPrefix) + commonPrefix.length();
				int endIndexS2 = name2.lastIndexOf(commonSuffix);
				String diff2 = beginIndexS2 > endIndexS2 ? "" :	name2.substring(beginIndexS2, endIndexS2);
				if(diff1.isEmpty() && diff2.isEmpty()) {
					condition = true;
				}
			}
		}
		if(operation1.getNestedClasses().size() == operation2.getNestedClasses().size() && condition) {
			for(int i=0; i<operation1.getNestedClasses().size(); i++) {
				UMLClass class1 = operation1.getNestedClasses().get(i);
				UMLClass class2 = operation2.getNestedClasses().get(i);
				UMLClassDiff classDiff = new UMLClassDiff(class1, class2, modelDiff);
				classDiff.process();
				this.nestedClassDiffList.add(classDiff);
			}
		}
		else if(operation1.getNestedClasses().size() <= operation2.getNestedClasses().size()) {
			this.removedNestedClasses.addAll(operation1.getNestedClasses());
			this.addedNestedClasses.addAll(operation2.getNestedClasses());
			for(UMLClass class1 : operation1.getNestedClasses()) {
				List<UMLClassDiff> nestedClassDiffs = new ArrayList<>();
				for(UMLClass class2 : operation2.getNestedClasses()) {
					if(class1.getName().equals(class2.getName()) || class1.getNonQualifiedName().equals(class2.getNonQualifiedName())) {
						UMLClassDiff classDiff = new UMLClassDiff(class1, class2, modelDiff);
						nestedClassDiffs.add(classDiff);
					}
				}
				if(nestedClassDiffs.size() == 1) {
					nestedClassDiffs.get(0).process();
					this.nestedClassDiffList.add(nestedClassDiffs.get(0));
					this.removedNestedClasses.remove(class1);
					this.addedNestedClasses.remove(nestedClassDiffs.get(0).getNextClass());
				}
				else {
					for(UMLClassDiff nested : nestedClassDiffs) {
						processNested(nested);
					}
				}
			}
		}
		else if(operation1.getNestedClasses().size() > operation2.getNestedClasses().size()) {
			this.removedNestedClasses.addAll(operation1.getNestedClasses());
			this.addedNestedClasses.addAll(operation2.getNestedClasses());
			for(UMLClass class2 : operation2.getNestedClasses()) {
				List<UMLClassDiff> nestedClassDiffs = new ArrayList<>();
				for(UMLClass class1 : operation1.getNestedClasses()) {
					if(class1.getName().equals(class2.getName()) || class1.getNonQualifiedName().equals(class2.getNonQualifiedName())) {
						UMLClassDiff classDiff = new UMLClassDiff(class1, class2, modelDiff);
						nestedClassDiffs.add(classDiff);
					}
				}
				if(nestedClassDiffs.size() == 1) {
					nestedClassDiffs.get(0).process();
					this.nestedClassDiffList.add(nestedClassDiffs.get(0));
					this.removedNestedClasses.remove(nestedClassDiffs.get(0).getOriginalClass());
					this.addedNestedClasses.remove(class2);
				}
				else {
					for(UMLClassDiff nested : nestedClassDiffs) {
						processNested(nested);
					}
				}
			}
		}
	}

	private void processNested(UMLClassDiff nested) throws RefactoringMinerTimedOutException {
		if(nested.getOriginalClass().getParentStatement().isPresent() && nested.getNextClass().getParentStatement().isPresent()) {
			AbstractStatement statement1 = nested.getOriginalClass().getParentStatement().get();
			AbstractStatement statement2 = nested.getNextClass().getParentStatement().get();
			for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
				for(AbstractCodeMapping mapping : mapper.getMappings()) {
					if(mapping.getFragment1().equals(statement1) && mapping.getFragment2().equals(statement2)) {
						nested.process();
						this.nestedClassDiffList.add(nested);
						this.removedNestedClasses.remove(nested.getOriginalClass());
						this.addedNestedClasses.remove(nested.getNextClass());
						return;
					}
				}
			}
		}
	}

	//matching two nested operations adds their unmatched nested operations to removedNestedOperations and addedNestedOperations (processNestedOperations),
	//so the signature changes are checked on copies of the lists, and the nested operations found meanwhile are checked in the next round,
	//i.e., function restore() nested in function mockGlobal() nested in the arrow function createSchemaFetch
	protected void checkForNestedOperationSignatureChanges() throws RefactoringMinerTimedOutException {
		if(removedNestedOperations.isEmpty() && addedNestedOperations.isEmpty()) {
			return;
		}
		checkForNestedOperationsMovedUpLevel();
		List<List<UMLOperation>> foundNestedOperations = checkForNestedOperationSignatureChanges(new ArrayList<>(removedNestedOperations), new ArrayList<>(addedNestedOperations));
		if(removedNestedOperations.size() == addedOperations.size() && addedNestedOperations.size() == 0) {
			checkForNestedOperationSignatureChanges(new ArrayList<>(removedNestedOperations), addedOperations);
		}
		while(foundNestedOperations.get(0).size() > 0 && foundNestedOperations.get(1).size() > 0) {
			foundNestedOperations = checkForNestedOperationSignatureChanges(foundNestedOperations.get(0), foundNestedOperations.get(1));
		}
	}

	//an added nested operation with the same signature as a nested operation of a removed nested operation of the same parent operation moved up a level,
	//i.e., function restore() nested in function mockGlobal() nested in the arrow function createSchemaFetch is nested in createSchemaFetch after mockGlobal() is removed,
	//so it is matched before the removed nested operation is matched with the added one as renamed
	private void checkForNestedOperationsMovedUpLevel() throws RefactoringMinerTimedOutException {
		for(UMLOperation removedNestedOperation : new ArrayList<>(removedNestedOperations)) {
			if(removedNestedOperation.getNestedOperations().isEmpty()) {
				continue;
			}
			for(UMLOperationBodyMapper mapper : new ArrayList<>(operationBodyMapperList)) {
				if(mapper.getOperation1() == null || mapper.getOperation2() == null || !mapper.getOperation1().getNestedOperations().contains(removedNestedOperation)) {
					continue;
				}
				for(UMLOperation addedNestedOperation : new ArrayList<>(addedNestedOperations)) {
					if(mapper.getOperation2().getNestedOperations().contains(addedNestedOperation)) {
						UMLOperation operationWithTheSameSignature = removedNestedOperation.nestedOperationWithTheSameSignatureIgnoringChangedTypes(addedNestedOperation, mapper.getOperation2().getNestedOperations());
						if(operationWithTheSameSignature != null && !mapperListContainsOperation(operationWithTheSameSignature, addedNestedOperation)) {
							UMLOperationBodyMapper nestedMapper = new UMLOperationBodyMapper(operationWithTheSameSignature, addedNestedOperation, this);
							this.addOperationBodyMapper(nestedMapper);
							addedNestedOperations.remove(addedNestedOperation);
						}
					}
				}
				break;
			}
		}
	}

	//removedOperations is a copy of (some of) removedNestedOperations, addedOperations a copy of (some of) addedNestedOperations or the addedOperations of the class,
	//returns the removed and added nested operations found while matching
	private List<List<UMLOperation>> checkForNestedOperationSignatureChanges(List<UMLOperation> removedOperations, List<UMLOperation> addedOperations) throws RefactoringMinerTimedOutException {
		Set<UMLOperation> removedBefore = identitySet(removedOperations);
		Set<UMLOperation> addedBefore = identitySet(addedOperations);
		int removedNestedSize = removedNestedOperations.size();
		int addedNestedSize = addedNestedOperations.size();
		checkForOperationSignatureChanges(removedOperations, addedOperations);
		List<UMLOperation> foundRemoved = new ArrayList<>(removedNestedOperations.subList(removedNestedSize, removedNestedOperations.size()));
		List<UMLOperation> foundAdded = new ArrayList<>(addedNestedOperations.subList(addedNestedSize, addedNestedOperations.size()));
		Set<UMLOperation> removedAfter = identitySet(removedOperations);
		Set<UMLOperation> addedAfter = identitySet(addedOperations);
		removedNestedOperations.removeIf(operation -> removedBefore.contains(operation) && !removedAfter.contains(operation));
		addedNestedOperations.removeIf(operation -> addedBefore.contains(operation) && !addedAfter.contains(operation));
		return List.of(foundRemoved, foundAdded);
	}

	private static Set<UMLOperation> identitySet(List<UMLOperation> operations) {
		Set<UMLOperation> set = Collections.newSetFromMap(new IdentityHashMap<>());
		set.addAll(operations);
		return set;
	}

	private void processNestedOperations(UMLOperation operation1, UMLOperation operation2) throws RefactoringMinerTimedOutException {
		for(UMLOperation operation : operation1.getNestedOperations()) {
			UMLOperation operationWithTheSameSignature = operation2.nestedOperationWithTheSameSignatureIgnoringChangedTypes(operation, operation1.getNestedOperations());
			if(operationWithTheSameSignature == null) {
				this.removedNestedOperations.add(operation);
			}
			else if(!mapperListContainsOperation(operation, operationWithTheSameSignature)) {
				UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(operation, operationWithTheSameSignature, this);
				this.addOperationBodyMapper(mapper);
			}
		}
		for(UMLOperation operation : operation2.getNestedOperations()) {
			UMLOperation operationWithTheSameSignature = operation1.nestedOperationWithTheSameSignatureIgnoringChangedTypes(operation, operation2.getNestedOperations());
			if(operationWithTheSameSignature == null) {
				this.addedNestedOperations.add(operation);
			}
			else if(!mapperListContainsOperation(operationWithTheSameSignature, operation)) {
				UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(operationWithTheSameSignature, operation, this);
				this.addOperationBodyMapper(mapper);
			}
		}
	}

	public UMLModelDiff getModelDiff() {
		return modelDiff;
	}

	public Set<String> commonPackagesInQualifiedName() {
		List<String> packages1 = Arrays.asList(originalClass.getName().split("\\."));
		List<String> packages2 = Arrays.asList(nextClass.getName().split("\\."));
		Set<String> intersection = new LinkedHashSet<>(packages1);
		intersection.retainAll(packages2);
		return intersection;
	}

	protected void processAnnotations() {
		this.annotationListDiff = new UMLAnnotationListDiff(originalClass.getAnnotations(), nextClass.getAnnotations());
		for(UMLAnnotation annotation : annotationListDiff.getAddedAnnotations()) {
			AddClassAnnotationRefactoring refactoring = new AddClassAnnotationRefactoring(annotation, originalClass, nextClass);
			refactorings.add(refactoring);
		}
		for(UMLAnnotation annotation : annotationListDiff.getRemovedAnnotations()) {
			RemoveClassAnnotationRefactoring refactoring = new RemoveClassAnnotationRefactoring(annotation, originalClass, nextClass);
			refactorings.add(refactoring);
		}
		for(UMLAnnotationDiff annotationDiff : annotationListDiff.getAnnotationDiffs()) {
			ModifyClassAnnotationRefactoring refactoring = new ModifyClassAnnotationRefactoring(annotationDiff.getRemovedAnnotation(), annotationDiff.getAddedAnnotation(), originalClass, nextClass);
			refactorings.add(refactoring);
		}
	}

	public UMLAnnotationListDiff getAnnotationListDiff() {
		return annotationListDiff;
	}

	public UMLCommentListDiff getCommentListDiff() {
		if(commentListDiff == null)
			commentListDiff = new UMLCommentListDiff(originalClass.getComments(), nextClass.getComments(), this);
		return commentListDiff;
	}

	public UMLTypeListDiff getInterfaceListDiff() {
		return interfaceListDiff;
	}

	public void findInterfaceChanges(String nameBefore, String nameAfter) {
		interfaceListDiff.findTypeChanges(nameBefore, nameAfter);
	}

	public void findInterfaceChanges(UMLType typeBefore, UMLType typeAfter) {
		interfaceListDiff.findTypeChanges(typeBefore, typeAfter);
	}

	public boolean hasBothAddedAndRemovedInterfaces() {
		if(interfaceListDiff != null) {
			return interfaceListDiff.getAddedTypes().size() > 0 && interfaceListDiff.getRemovedTypes().size() > 0;
		}
		return false;
	}

	public UMLTypeListDiff getPermittedTypeListDiff() {
		return permittedTypeListDiff;
	}

	public void findPermittedTypeChanges(String nameBefore, String nameAfter) {
		permittedTypeListDiff.findTypeChanges(nameBefore, nameAfter);
	}

	public void findPermittedTypeChanges(UMLType typeBefore, UMLType typeAfter) {
		permittedTypeListDiff.findTypeChanges(typeBefore, typeAfter);
	}

	public boolean hasBothAddedAndRemovedPermittedTypes() {
		if(permittedTypeListDiff != null) {
			return permittedTypeListDiff.getAddedTypes().size() > 0 && permittedTypeListDiff.getRemovedTypes().size() > 0;
		}
		return false;
	}

	protected boolean mapperListContainsMapper(UMLOperation operation1, UMLOperation operation2) {
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			if(mapper.getContainer1().equals(operation1) && mapper.getContainer2().equals(operation2))
				return true;
		}
		return false;
	}

	protected boolean mapperListContainsOperation(VariableDeclarationContainer operation1, VariableDeclarationContainer operation2) {
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			if(mapper.getContainer1().equals(operation1) || mapper.getContainer2().equals(operation2))
				return true;
		}
		return false;
	}

	protected boolean containsMapperForOperation1(UMLOperation operation) {
		for(UMLOperationBodyMapper mapper : getOperationBodyMapperList()) {
			if(mapper.getContainer1().equals(operation)) {
				return true;
			}
		}
		return false;
	}

	protected boolean containsMapperForSameOperation1(UMLOperation operation) {
		for(UMLOperationBodyMapper mapper : getOperationBodyMapperList()) {
			if(mapper.getContainer1() == operation) {
				return true;
			}
		}
		return false;
	}

	protected boolean containsMapperForSameOperation2(UMLOperation operation) {
		for(UMLOperationBodyMapper mapper : getOperationBodyMapperList()) {
			if(mapper.getContainer2() == operation) {
				return true;
			}
		}
		return false;
	}

	protected boolean containsMapperForOperation2(UMLOperation operation) {
		for(UMLOperationBodyMapper mapper : getOperationBodyMapperList()) {
			if(mapper.getContainer2().equals(operation)) {
				return true;
			}
		}
		return false;
	}

	public UMLOperation matchesOperation(AbstractCall invocation, List<UMLOperation> operations, VariableDeclarationContainer callerOperation) {
		for(UMLOperation operation : operations) {
			if(invocation.matchesOperation(operation, callerOperation, this, modelDiff))
				return operation;
			for(UMLOperation nestedOperation : operation.getNestedOperations()) {
				if(invocation.matchesOperation(nestedOperation, callerOperation, this, modelDiff))
					return nestedOperation;
			}
		}
		return null;
	}

	public List<UMLOperation> matchesAllOperation(AbstractCall invocation, List<UMLOperation> operations, VariableDeclarationContainer callerOperation) {
		List<UMLOperation> matches = new ArrayList<>();
		for(UMLOperation operation : operations) {
			if(invocation.matchesOperation(operation, callerOperation, this, modelDiff))
				matches.add(operation);
			for(UMLOperation nestedOperation : operation.getNestedOperations()) {
				if(invocation.matchesOperation(nestedOperation, callerOperation, this, modelDiff))
					matches.add(nestedOperation);
			}
		}
		return matches;
	}

	public Set<Replacement> getReplacementsOfType(ReplacementType type) {
		Set<Replacement> replacements = new LinkedHashSet<Replacement>();
		for(UMLOperationBodyMapper mapper : getOperationBodyMapperList()) {
			replacements.addAll(mapper.getReplacementsOfType(type));
		}
		for(UMLAttributeDiff diff : getAttributeDiffList()) {
			if(diff.getInitializerMapper().isPresent()) {
				UMLOperationBodyMapper initializerMapper = diff.getInitializerMapper().get();
				replacements.addAll(initializerMapper.getReplacementsOfType(type));
			}
		}
		return replacements;
	}

	public abstract Optional<UMLJavadocDiff> getJavadocDiff();

	public abstract Optional<UMLJavadocDiff> getPackageDeclarationJavadocDiff();

	public abstract UMLCommentListDiff getPackageDeclarationCommentListDiff();

	public abstract void process() throws RefactoringMinerTimedOutException;
	
	protected abstract void checkForAttributeChanges() throws RefactoringMinerTimedOutException;

	protected abstract void createBodyMappers() throws RefactoringMinerTimedOutException;

	//the next class has a test or a parameterized test with the name of the removed test, other than the given operation
	private boolean testStillExistsWithItsName(VariableDeclarationContainer removedTest, VariableDeclarationContainer except) {
		return nextClass.getOperations().stream().anyMatch(op -> !op.equals(except) && op.getName().equals(removedTest.getName()) && (op.isTest() || op.hasParameterizedTestAnnotation()));
	}

	protected boolean isPartOfMethodMovedToAddedMethod(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation, UMLOperationBodyMapper operationBodyMapper) {
		if(removedOperations.size() != addedOperations.size()) {
			//a removed test that still exists as a test with its own name became that test, so it is not split into other tests, i.e., testSerializer_registerSchemaVersion_withoutMetadataConfig_succeeds()
			//-> testSerializer_registerSchemaVersion_withoutMetadataConfig_succeeds(DataFormat dataFormat, Object record), not split into testBuildGSRSerializationFacade_withCompression_succeeds(COMPRESSION compressionType)
			//and testSerializer_registerSchemaVersion_withMetadataConfig_succeeds(DataFormat dataFormat, Object record), all with Javadoc about the renamed serializer (aws-glue-schema-registry a7017fb7)
			boolean testStillExists = removedOperation.hasTestAnnotation() && testStillExistsWithItsName(removedOperation, addedOperation);
			if(!testStillExists && ((removedOperation.hasTestAnnotation() && addedOperation.hasTestAnnotation() && addedOperation.getName().contains(removedOperation.getName())) ||
					(removedOperation.getJavadoc() != null && removedOperation.getJavadoc().refersToModifiedClass(modelDiff) && addedOperation.getJavadoc() != null && addedOperation.getJavadoc().refersToModifiedClass(modelDiff)))) {
				List<AbstractCall> removedOperationInvocations = removedOperation.getAllOperationInvocations();
				List<AbstractCall> addedOperationInvocations = addedOperation.getAllOperationInvocations();
				Set<AbstractCall> movedInvocations = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
				movedInvocations.removeAll(addedOperationInvocations);
				if(movedInvocations.size() > 0) {
					for(UMLOperation insertedOperation : addedOperations) {
						if(!insertedOperation.equals(addedOperation)) {
							Set<AbstractCall> intersection = new LinkedHashSet<AbstractCall>(movedInvocations);
							intersection.retainAll(insertedOperation.getAllOperationInvocations());
							for(Iterator<AbstractCall> operationInvocationIterator = intersection.iterator(); operationInvocationIterator.hasNext();) {
								AbstractCall invocation = operationInvocationIterator.next();
								boolean lambdaGet = invocation.getName().equals("get") && invocation.arguments().size() == 0;
								boolean collectionGet = invocation.getName().startsWith("get") && invocation.arguments().size() == 1;
								if(!lambdaGet && (collectionAPINames.contains(invocation.getName()) || collectionGet)) {
									operationInvocationIterator.remove();
								}
							}
							List<AbstractCall> unmatchedCalls = new ArrayList<AbstractCall>(movedInvocations);
							unmatchedCalls.removeAll(insertedOperation.getAllOperationInvocations());
							if(movedInvocations.containsAll(intersection) && intersection.size() > 0 && intersection.size() >= unmatchedCalls.size()) {
								for(CompositeStatementObject composite : operationBodyMapper.getNonMappedInnerNodesT1()) {
									unmatchedCalls.removeAll(composite.getMethodInvocations());
								}
								for(AbstractCodeFragment fragment : operationBodyMapper.getNonMappedLeavesT1()) {
									unmatchedCalls.removeAll(fragment.getMethodInvocations());
								}
								if(unmatchedCalls.isEmpty()) {
									CandidateSplitMethodRefactoring newCandidate = new CandidateSplitMethodRefactoring();
									newCandidate.addSplitMethod(addedOperation);
									newCandidate.addSplitMethod(insertedOperation);
									newCandidate.setOriginalMethodBeforeSplit(removedOperation);
									boolean alreadyInCandidates = false;
									for(CandidateSplitMethodRefactoring oldCandidate : candidateMethodSplits) {
										if(newCandidate.equals(oldCandidate)) {
											alreadyInCandidates = true;
											break;
										}
									}
									if(!alreadyInCandidates) {
										candidateMethodSplits.add(newCandidate);
									}
									return true;
								}
							}
						}
					}
				}
			}
			for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
				List<AbstractCall> invocationsCalledInOperation1 = mapper.getContainer1().getAllOperationInvocations();
				List<AbstractCall> invocationsCalledInOperation2 = mapper.getContainer2().getAllOperationInvocations();
				Set<AbstractCall> invocationsCalledOnlyInOperation1 = new LinkedHashSet<AbstractCall>(invocationsCalledInOperation1);
				Set<AbstractCall> invocationsCalledOnlyInOperation2 = new LinkedHashSet<AbstractCall>(invocationsCalledInOperation2);
				invocationsCalledOnlyInOperation1.removeAll(invocationsCalledInOperation2);
				invocationsCalledOnlyInOperation2.removeAll(invocationsCalledInOperation1);
				boolean removedOperationCalledInContainer1 = false;
				for(AbstractCall invocation : invocationsCalledOnlyInOperation1) {
					if(invocation.matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff)) {
						removedOperationCalledInContainer1 = true;
						break;
					}
				}
				boolean addedOperationCalledInContainer2 = false;
				for(AbstractCall invocation : invocationsCalledOnlyInOperation2) {
					if(invocation.matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff)) {
						addedOperationCalledInContainer2 = true;
						break;
					}
				}
				if(removedOperationCalledInContainer1 && addedOperationCalledInContainer2) {
					List<AbstractCall> removedOperationInvocations = removedOperation.getAllOperationInvocations();
					List<AbstractCall> addedOperationInvocations = addedOperation.getAllOperationInvocations();
					Set<AbstractCall> movedInvocations = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
					movedInvocations.removeAll(addedOperationInvocations);
					if(movedInvocations.size() > 1) {
						for(UMLOperation insertedOperation : addedOperations) {
							if(!insertedOperation.equals(addedOperation)) {
								Set<AbstractCall> intersection = new LinkedHashSet<AbstractCall>(movedInvocations);
								intersection.retainAll(insertedOperation.getAllOperationInvocations());
								for(Iterator<AbstractCall> operationInvocationIterator = intersection.iterator(); operationInvocationIterator.hasNext();) {
									AbstractCall invocation = operationInvocationIterator.next();
									boolean lambdaGet = invocation.getName().equals("get") && invocation.arguments().size() == 0;
									boolean collectionGet = invocation.getName().startsWith("get") && invocation.arguments().size() == 1;
									if(!lambdaGet && (collectionAPINames.contains(invocation.getName()) || collectionGet)) {
										operationInvocationIterator.remove();
									}
								}
								List<AbstractCall> unmatchedCalls = new ArrayList<AbstractCall>(movedInvocations);
								unmatchedCalls.removeAll(insertedOperation.getAllOperationInvocations());
								if(movedInvocations.containsAll(intersection) && intersection.size() > 1 && intersection.size() >= unmatchedCalls.size()) {
									for(CompositeStatementObject composite : operationBodyMapper.getNonMappedInnerNodesT1()) {
										unmatchedCalls.removeAll(composite.getMethodInvocations());
									}
									for(AbstractCodeFragment fragment : operationBodyMapper.getNonMappedLeavesT1()) {
										unmatchedCalls.removeAll(fragment.getMethodInvocations());
									}
									boolean callsInsertedOperation = false;
									for(AbstractCodeFragment fragment : operationBodyMapper.getNonMappedLeavesT2()) {
										for(AbstractCall call : fragment.getMethodInvocations()) {
											if(call.matchesOperation(insertedOperation, operationBodyMapper.getContainer2(), this, modelDiff)) {
												callsInsertedOperation = true;
												break;
											}
										}
										if(callsInsertedOperation) {
											break;
										}
									}
									if(!callsInsertedOperation) {
										for(CompositeStatementObject composite : operationBodyMapper.getNonMappedInnerNodesT2()) {
											for(AbstractCall call : composite.getMethodInvocations()) {
												if(call.matchesOperation(insertedOperation, operationBodyMapper.getContainer2(), this, modelDiff)) {
													callsInsertedOperation = true;
													break;
												}
											}
											if(callsInsertedOperation) {
												break;
											}
										}
									}
									if(unmatchedCalls.isEmpty() && !callsInsertedOperation) {
										CandidateSplitMethodRefactoring newCandidate = new CandidateSplitMethodRefactoring();
										newCandidate.addSplitMethod(addedOperation);
										newCandidate.addSplitMethod(insertedOperation);
										newCandidate.setOriginalMethodBeforeSplit(removedOperation);
										boolean alreadyInCandidates = false;
										for(CandidateSplitMethodRefactoring oldCandidate : candidateMethodSplits) {
											if(newCandidate.equals(oldCandidate)) {
												alreadyInCandidates = true;
												break;
											}
										}
										if(!alreadyInCandidates) {
											candidateMethodSplits.add(newCandidate);
										}
										return true;
									}
								}
							}
						}
					}
				}
				else if(mapper.getContainer1().isConstructor() && mapper.getContainer2().isConstructor()) {
					for(AbstractCall invocation : invocationsCalledOnlyInOperation2) {
						for(UMLOperation insertedOperation : addedOperations) {
							if(!insertedOperation.equals(addedOperation)) {
								if(invocation.matchesOperation(insertedOperation, mapper.getContainer2(), this, modelDiff)) {
									List<String> insertedOperationRepresentation = insertedOperation.stringRepresentation();
									List<String> removedOperationRepresentation = removedOperation.stringRepresentation();
									Set<String> set2 = new LinkedHashSet<String>(insertedOperationRepresentation);
									set2.remove("{");
									set2.remove("}");
									Set<String> set1 = new LinkedHashSet<String>(removedOperationRepresentation);
									set1.remove("{");
									set1.remove("}");
									Set<String> intersection = new LinkedHashSet<String>(set1);
									intersection.retainAll(set2);
									if(intersection.size() > 1) {
										return true;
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

	protected boolean isPartOfMethodMovedFromDeletedMethod(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation, UMLOperationBodyMapper operationBodyMapper, Set<UMLOperationBodyMapper> mapperSet) {
		if(removedOperations.size() != addedOperations.size()) {
			if((addedOperation.getName().contains(removedOperation.getName()) || removedOperation.getName().contains(addedOperation.getName())) && !addedOperation.hasParameterizedTestAnnotation()) {
				//check if a mapper in the mapperSet calls removedOperation
				boolean callsRemovedOperation = false;
				for(UMLOperationBodyMapper mapper : mapperSet) {
					for(AbstractCodeFragment fragment : mapper.getNonMappedLeavesT1()) {
						for(AbstractCall call : fragment.getMethodInvocations()) {
							if(call.matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff)) {
								callsRemovedOperation = true;
								break;
							}
						}
						if(callsRemovedOperation) {
							break;
						}
					}
					if(!callsRemovedOperation) {
						for(CompositeStatementObject composite : mapper.getNonMappedInnerNodesT1()) {
							for(AbstractCall call : composite.getMethodInvocations()) {
								if(call.matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff)) {
									callsRemovedOperation = true;
									break;
								}
							}
							if(callsRemovedOperation) {
								break;
							}
						}
					}
				}
				List<AbstractCall> removedOperationInvocations = removedOperation.getAllOperationInvocations();
				List<AbstractCall> addedOperationInvocations = addedOperation.getAllOperationInvocations();
				Set<AbstractCall> movedInvocations = new LinkedHashSet<AbstractCall>(addedOperationInvocations);
				movedInvocations.removeAll(removedOperationInvocations);
				if(movedInvocations.size() > 0) {
					for(UMLOperation deletedOperation : removedOperations) {
						if(!deletedOperation.equals(removedOperation)) {
							Set<AbstractCall> intersection = new LinkedHashSet<AbstractCall>(movedInvocations);
							intersection.retainAll(deletedOperation.getAllOperationInvocations());
							for(Iterator<AbstractCall> operationInvocationIterator = intersection.iterator(); operationInvocationIterator.hasNext();) {
								AbstractCall invocation = operationInvocationIterator.next();
								boolean lambdaGet = invocation.getName().equals("get") && invocation.arguments().size() == 0;
								boolean collectionGet = invocation.getName().startsWith("get") && invocation.arguments().size() == 1;
								if(!lambdaGet && (collectionAPINames.contains(invocation.getName()) || collectionGet)) {
									operationInvocationIterator.remove();
								}
							}
							List<AbstractCall> unmatchedCalls = new ArrayList<AbstractCall>(movedInvocations);
							unmatchedCalls.removeAll(deletedOperation.getAllOperationInvocations());
							if(movedInvocations.containsAll(intersection) && intersection.size() > 0 && intersection.size() >= unmatchedCalls.size()) {
								for(CompositeStatementObject composite : operationBodyMapper.getNonMappedInnerNodesT2()) {
									unmatchedCalls.removeAll(composite.getMethodInvocations());
								}
								for(AbstractCodeFragment fragment : operationBodyMapper.getNonMappedLeavesT2()) {
									unmatchedCalls.removeAll(fragment.getMethodInvocations());
								}
								boolean callsDeletedOperation = false;
								for(AbstractCodeFragment fragment : operationBodyMapper.getNonMappedLeavesT1()) {
									for(AbstractCall call : fragment.getMethodInvocations()) {
										if(call.matchesOperation(deletedOperation, operationBodyMapper.getContainer1(), this, modelDiff)) {
											callsDeletedOperation = true;
											break;
										}
									}
									if(callsDeletedOperation) {
										break;
									}
								}
								if(!callsDeletedOperation) {
									for(CompositeStatementObject composite : operationBodyMapper.getNonMappedInnerNodesT1()) {
										for(AbstractCall call : composite.getMethodInvocations()) {
											if(call.matchesOperation(deletedOperation, operationBodyMapper.getContainer1(), this, modelDiff)) {
												callsDeletedOperation = true;
												break;
											}
										}
										if(callsDeletedOperation) {
											break;
										}
									}
								}
								if(unmatchedCalls.isEmpty() && !callsDeletedOperation && !callsRemovedOperation) {
									CandidateMergeMethodRefactoring newCandidate = new CandidateMergeMethodRefactoring();
									newCandidate.addMergedMethod(removedOperation);
									newCandidate.addMergedMethod(deletedOperation);
									newCandidate.setNewMethodAfterMerge(addedOperation);
									boolean alreadyInCandidates = false;
									for(CandidateMergeMethodRefactoring oldCandidate : candidateMethodMerges) {
										if(newCandidate.equals(oldCandidate)) {
											alreadyInCandidates = true;
											break;
										}
									}
									if(!alreadyInCandidates) {
										candidateMethodMerges.add(newCandidate);
									}
									return true;
								}
							}
						}
					}
				}
			}
			for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
				List<AbstractCall> invocationsCalledInOperation1 = mapper.getContainer1().getAllOperationInvocations();
				List<AbstractCall> invocationsCalledInOperation2 = mapper.getContainer2().getAllOperationInvocations();
				Set<AbstractCall> invocationsCalledOnlyInOperation1 = new LinkedHashSet<AbstractCall>(invocationsCalledInOperation1);
				Set<AbstractCall> invocationsCalledOnlyInOperation2 = new LinkedHashSet<AbstractCall>(invocationsCalledInOperation2);
				invocationsCalledOnlyInOperation1.removeAll(invocationsCalledInOperation2);
				invocationsCalledOnlyInOperation2.removeAll(invocationsCalledInOperation1);
				boolean removedOperationCalledInContainer1 = false;
				for(AbstractCall invocation : invocationsCalledOnlyInOperation1) {
					if(invocation.matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff)) {
						removedOperationCalledInContainer1 = true;
						break;
					}
				}
				boolean addedOperationCalledInContainer2 = false;
				for(AbstractCall invocation : invocationsCalledOnlyInOperation2) {
					if(invocation.matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff)) {
						addedOperationCalledInContainer2 = true;
						break;
					}
				}
				if(removedOperationCalledInContainer1 && addedOperationCalledInContainer2) {
					List<AbstractCall> removedOperationInvocations = removedOperation.getAllOperationInvocations();
					List<AbstractCall> addedOperationInvocations = addedOperation.getAllOperationInvocations();
					Set<AbstractCall> movedInvocations = new LinkedHashSet<AbstractCall>(addedOperationInvocations);
					boolean identicalOperationInvocations = removedOperationInvocations.equals(addedOperationInvocations);
					if(!identicalOperationInvocations) {
						movedInvocations.removeAll(removedOperationInvocations);
					}
					if(movedInvocations.size() > 1) {
						for(UMLOperation deletedOperation : removedOperations) {
							if(!deletedOperation.equals(removedOperation)) {
								Set<AbstractCall> intersection = new LinkedHashSet<AbstractCall>(movedInvocations);
								intersection.retainAll(deletedOperation.getAllOperationInvocations());
								for(Iterator<AbstractCall> operationInvocationIterator = intersection.iterator(); operationInvocationIterator.hasNext();) {
									AbstractCall invocation = operationInvocationIterator.next();
									boolean lambdaGet = invocation.getName().equals("get") && invocation.arguments().size() == 0;
									boolean collectionGet = invocation.getName().startsWith("get") && invocation.arguments().size() == 1;
									if(!lambdaGet && (collectionAPINames.contains(invocation.getName()) || collectionGet)) {
										operationInvocationIterator.remove();
									}
								}
								List<AbstractCall> unmatchedCalls = new ArrayList<AbstractCall>(movedInvocations);
								unmatchedCalls.removeAll(deletedOperation.getAllOperationInvocations());
								if(movedInvocations.containsAll(intersection) && intersection.size() > 1 && intersection.size() >= unmatchedCalls.size()) {
									for(CompositeStatementObject composite : operationBodyMapper.getNonMappedInnerNodesT2()) {
										unmatchedCalls.removeAll(composite.getMethodInvocations());
									}
									for(AbstractCodeFragment fragment : operationBodyMapper.getNonMappedLeavesT2()) {
										unmatchedCalls.removeAll(fragment.getMethodInvocations());
									}
									boolean callsDeletedOperation = false;
									for(AbstractCodeFragment fragment : operationBodyMapper.getNonMappedLeavesT1()) {
										for(AbstractCall call : fragment.getMethodInvocations()) {
											if(call.matchesOperation(deletedOperation, operationBodyMapper.getContainer1(), this, modelDiff)) {
												callsDeletedOperation = true;
												break;
											}
										}
										if(callsDeletedOperation) {
											break;
										}
									}
									if(!callsDeletedOperation) {
										for(CompositeStatementObject composite : operationBodyMapper.getNonMappedInnerNodesT1()) {
											for(AbstractCall call : composite.getMethodInvocations()) {
												if(call.matchesOperation(deletedOperation, operationBodyMapper.getContainer1(), this, modelDiff)) {
													callsDeletedOperation = true;
													break;
												}
											}
											if(callsDeletedOperation) {
												break;
											}
										}
									}
									if(unmatchedCalls.isEmpty() && !callsDeletedOperation) {
										boolean addedOperationHasAdditionalParameters = false;
										if(identicalOperationInvocations) {
											//check if addedOperation has additional parameters
											List<UMLType> addedOperationParameterTypes = addedOperation.getParameterTypeList();
											List<UMLType> removedOperationParameterTypes = removedOperation.getParameterTypeList();
											List<UMLType> deletedOperationParameterTypes = deletedOperation.getParameterTypeList();
											if(addedOperationParameterTypes.containsAll(removedOperationParameterTypes) &&
													addedOperationParameterTypes.containsAll(deletedOperationParameterTypes) &&
													addedOperationParameterTypes.size() > removedOperationParameterTypes.size() &&
													addedOperationParameterTypes.size() > deletedOperationParameterTypes.size()) {
												addedOperationHasAdditionalParameters = true;
											}
										}
										if(!identicalOperationInvocations || addedOperationHasAdditionalParameters) {
											CandidateMergeMethodRefactoring newCandidate = new CandidateMergeMethodRefactoring();
											newCandidate.addMergedMethod(removedOperation);
											newCandidate.addMergedMethod(deletedOperation);
											newCandidate.setNewMethodAfterMerge(addedOperation);
											boolean alreadyInCandidates = false;
											for(CandidateMergeMethodRefactoring oldCandidate : candidateMethodMerges) {
												if(newCandidate.equals(oldCandidate)) {
													alreadyInCandidates = true;
													break;
												}
											}
											if(!alreadyInCandidates) {
												candidateMethodMerges.add(newCandidate);
											}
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

	protected boolean isPartOfMethodMovedFromExistingMethod(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation) {
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			List<AbstractCall> invocationsCalledInOperation1 = mapper.getContainer1().getAllOperationInvocations();
			List<AbstractCall> invocationsCalledInOperation2 = mapper.getContainer2().getAllOperationInvocations();
			Set<AbstractCall> invocationsCalledOnlyInOperation1 = new LinkedHashSet<AbstractCall>(invocationsCalledInOperation1);
			Set<AbstractCall> invocationsCalledOnlyInOperation2 = new LinkedHashSet<AbstractCall>(invocationsCalledInOperation2);
			invocationsCalledOnlyInOperation1.removeAll(invocationsCalledInOperation2);
			invocationsCalledOnlyInOperation2.removeAll(invocationsCalledInOperation1);
			for(AbstractCall invocation : invocationsCalledOnlyInOperation2) {
				if(invocation.matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff)) {
					List<AbstractCall> removedOperationInvocations = removedOperation.getAllOperationInvocations();
					List<AbstractCall> addedOperationInvocations = addedOperation.getAllOperationInvocations();
					Set<AbstractCall> movedInvocations = new LinkedHashSet<AbstractCall>(addedOperationInvocations);
					movedInvocations.removeAll(removedOperationInvocations);
					movedInvocations.retainAll(invocationsCalledOnlyInOperation1);
					Set<AbstractCall> intersection = new LinkedHashSet<AbstractCall>(addedOperationInvocations);
					intersection.retainAll(removedOperationInvocations);
					int chainedCalls = 0;
					AbstractCall previous = null;
					for(AbstractCall inv : intersection) {
						if(previous != null && previous.getExpression() != null && previous.getExpression().equals(inv.actualString())) {
							chainedCalls++;
						}
						previous = inv;
					}
					if(movedInvocations.size() > 1 && intersection.size() - chainedCalls > 1) {
						return true;
					}
				}
			}
		}
		return false;
	}

	protected boolean isPartOfMethodMovedToExistingMethod(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation) {
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			if(mapper.getMappings().isEmpty()) {
				continue;
			}
			List<AbstractCall> invocationsCalledInOperation1 = mapper.getContainer1().getAllOperationInvocations();
			List<AbstractCall> invocationsCalledInOperation2 = mapper.getContainer2().getAllOperationInvocations();
			Set<AbstractCall> invocationsCalledOnlyInOperation1 = new LinkedHashSet<AbstractCall>(invocationsCalledInOperation1);
			Set<AbstractCall> invocationsCalledOnlyInOperation2 = new LinkedHashSet<AbstractCall>(invocationsCalledInOperation2);
			invocationsCalledOnlyInOperation1.removeAll(invocationsCalledInOperation2);
			invocationsCalledOnlyInOperation2.removeAll(invocationsCalledInOperation1);
			for(AbstractCall invocation : invocationsCalledOnlyInOperation1) {
				if(invocation.matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff)) {
					boolean sameCallInFragment2 = false;
					for(AbstractCodeMapping mapping : mapper.getMappings()) {
						if(mapping.getFragment1().getLocationInfo().subsumes(invocation.getLocationInfo())) {
							for(AbstractCall call : mapping.getFragment2().getMethodInvocations()) {
								if(call.identicalName(invocation) && call.identicalExpression(invocation)) {
									sameCallInFragment2 = true;
									break;
								}
							}
							if(sameCallInFragment2) {
								break;
							}
						}
					}
					if(sameCallInFragment2) {
						continue;
					}
					List<AbstractCall> removedOperationInvocations = removedOperation.getAllOperationInvocations();
					List<AbstractCall> addedOperationInvocations = addedOperation.getAllOperationInvocations();
					Set<AbstractCall> movedInvocations = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
					movedInvocations.removeAll(addedOperationInvocations);
					movedInvocations.retainAll(invocationsCalledOnlyInOperation2);
					Set<AbstractCall> intersection = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
					intersection.retainAll(addedOperationInvocations);
					int chainedCalls = 0;
					AbstractCall previous = null;
					for(AbstractCall inv : intersection) {
						if(previous != null && previous.getExpression() != null && previous.getExpression().equals(inv.actualString())) {
							chainedCalls++;
						}
						previous = inv;
					}
					int renamedCalls = 0;
					for(AbstractCall inv : addedOperationInvocations) {
						if(!intersection.contains(inv)) {
							for(Refactoring ref : refactorings) {
								if(ref instanceof RenameOperationRefactoring) {
									RenameOperationRefactoring rename = (RenameOperationRefactoring)ref;
									if(inv.matchesOperation(rename.getRenamedOperation(), addedOperation, this, modelDiff)) {
										renamedCalls++;
										break;
									}
								}
							}
						}
					}
					if(movedInvocations.size() > 1 && intersection.size() + renamedCalls - chainedCalls > 1) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public boolean isPartOfMethodExtracted(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation) {
		List<AbstractCall> removedOperationInvocations = removedOperation.getAllOperationInvocations();
		removedOperationInvocations.addAll(removedOperation.getAllCreations());
		List<AbstractCall> addedOperationInvocations = addedOperation.getAllOperationInvocations();
		addedOperationInvocations.addAll(addedOperation.getAllCreations());
		Set<AbstractCall> intersection = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
		intersection.retainAll(addedOperationInvocations);
		int numberOfInvocationsMissingFromRemovedOperation = new LinkedHashSet<AbstractCall>(removedOperationInvocations).size() - intersection.size();
		
		Set<String> removedOperationVariableDeclarationNames = getVariableDeclarationNamesInMethodBody(removedOperation);
		Set<String> addedOperationVariableDeclarationNames = getVariableDeclarationNamesInMethodBody(addedOperation);
		Set<String> variableDeclarationIntersection = new LinkedHashSet<String>(removedOperationVariableDeclarationNames);
		variableDeclarationIntersection.retainAll(addedOperationVariableDeclarationNames);
		int numberOfVariableDeclarationsMissingFromRemovedOperation = removedOperationVariableDeclarationNames.size() - variableDeclarationIntersection.size();
		
		Set<AbstractCall> operationInvocationsInMethodsCalledByAddedOperation = new LinkedHashSet<AbstractCall>();
		Set<String> variableDeclarationsInMethodsCalledByAddedOperation = new LinkedHashSet<String>();
		Set<AbstractCall> matchedOperationInvocations = new LinkedHashSet<AbstractCall>();
		for(AbstractCall addedOperationInvocation : addedOperationInvocations) {
			if(!intersection.contains(addedOperationInvocation)) {
				for(UMLOperation operation : addedOperations) {
					if(!operation.equals(addedOperation) && operation.getBody() != null) {
						if(addedOperationInvocation.matchesOperation(operation, addedOperation, this, modelDiff)) {
							//addedOperation calls another added method
							operationInvocationsInMethodsCalledByAddedOperation.addAll(operation.getAllOperationInvocations());
							operationInvocationsInMethodsCalledByAddedOperation.addAll(operation.getAllCreations());
							variableDeclarationsInMethodsCalledByAddedOperation.addAll(getVariableDeclarationNamesInMethodBody(operation));
							matchedOperationInvocations.add(addedOperationInvocation);
						}
					}
				}
				if(addedOperation instanceof LambdaExpressionObject lambda2 && lambda2.getOwner() instanceof UMLOperation op2 && op2.getNestedOperations().size() > 0 &&
						removedOperation instanceof LambdaExpressionObject lambda1 && lambda1.getOwner() instanceof UMLOperation op1 && op1.getNestedOperations().size() < op2.getNestedOperations().size()) {
					for(UMLOperation operation : op2.getNestedOperations()) {
						if(!operation.equals(addedOperation) && operation.getBody() != null) {
							if(addedOperationInvocation.matchesOperation(operation, addedOperation, this, modelDiff)) {
								//addedOperation calls another added method
								operationInvocationsInMethodsCalledByAddedOperation.addAll(operation.getAllOperationInvocations());
								operationInvocationsInMethodsCalledByAddedOperation.addAll(operation.getAllCreations());
								variableDeclarationsInMethodsCalledByAddedOperation.addAll(getVariableDeclarationNamesInMethodBody(operation));
								matchedOperationInvocations.add(addedOperationInvocation);
							}
						}
					}
				}
			}
		}
		//this is to support the Extract & Move Method scenario
		Set<UMLOperation> matchingAddedOperations = new LinkedHashSet<>();
		if(modelDiff != null) {
			for(AbstractCall addedOperationInvocation : addedOperationInvocations) {
				String expression = addedOperationInvocation.getExpression();
				if(expression != null && !expression.equals(LANG2.THIS) &&
						!intersection.contains(addedOperationInvocation) && !matchedOperationInvocations.contains(addedOperationInvocation)) {
					UMLOperation operation = modelDiff.findOperationInAddedClasses(addedOperationInvocation, addedOperation, this);
					if(operation != null) {
						operationInvocationsInMethodsCalledByAddedOperation.addAll(operation.getAllOperationInvocations());
						operationInvocationsInMethodsCalledByAddedOperation.addAll(operation.getAllCreations());
						variableDeclarationsInMethodsCalledByAddedOperation.addAll(getVariableDeclarationNamesInMethodBody(operation));
					}
				}
				if(addedOperation.getAnonymousClassContainer().isPresent()) {
					//the extraction might be in the class containing the anonymous class
					UMLAnonymousClass anonymous = addedOperation.getAnonymousClassContainer().get();
					String outerClassName = anonymous.getPackageName();
					UMLClassBaseDiff baseDiff = modelDiff.getUMLClassDiff(outerClassName);
					UMLAbstractClass outerClass = modelDiff.findClassInChildModel(outerClassName);
					if(baseDiff != null) {
						for(UMLOperation operation : baseDiff.getAddedOperations()) {
							if(addedOperationInvocation.matchesOperation(operation, addedOperation, this, modelDiff)) {
								operationInvocationsInMethodsCalledByAddedOperation.addAll(operation.getAllOperationInvocations());
								operationInvocationsInMethodsCalledByAddedOperation.addAll(operation.getAllCreations());
								variableDeclarationsInMethodsCalledByAddedOperation.addAll(getVariableDeclarationNamesInMethodBody(operation));
								matchingAddedOperations.add(operation);
								break;
							}
						}
					}
					else if(outerClass != null) {
						for(UMLOperation operation : outerClass.getOperations()) {
							if(addedOperationInvocation.matchesOperation(operation, addedOperation, this, modelDiff)) {
								operationInvocationsInMethodsCalledByAddedOperation.addAll(operation.getAllOperationInvocations());
								operationInvocationsInMethodsCalledByAddedOperation.addAll(operation.getAllCreations());
								variableDeclarationsInMethodsCalledByAddedOperation.addAll(getVariableDeclarationNamesInMethodBody(operation));
								matchingAddedOperations.add(operation);
								break;
							}
							for(UMLOperation nestedOperation : operation.getNestedOperations()) {
								if(addedOperationInvocation.matchesOperation(nestedOperation, addedOperation, this, modelDiff)) {
									operationInvocationsInMethodsCalledByAddedOperation.addAll(nestedOperation.getAllOperationInvocations());
									operationInvocationsInMethodsCalledByAddedOperation.addAll(nestedOperation.getAllCreations());
									variableDeclarationsInMethodsCalledByAddedOperation.addAll(getVariableDeclarationNamesInMethodBody(nestedOperation));
									matchingAddedOperations.add(nestedOperation);
									break;
								}
							}
						}
					}
				}
			}
		}
		//the extraction to a function added in the module of the class, i.e., handleIncrementalResult(result, lastDiff) called in QueryInfo.markResult
		if(modelDiff != null && LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT)) {
			String moduleName = nextClass.getPackageName() + ".__module__";
			UMLAbstractClass module2 = modelDiff.findClassInChildModel(moduleName);
			UMLAbstractClass module1 = modelDiff.findClassInParentModel(originalClass.getPackageName() + ".__module__");
			if(module2 != null && !module2.equals(nextClass)) {
				for(AbstractCall addedOperationInvocation : addedOperationInvocations) {
					if(addedOperationInvocation.getExpression() == null && !intersection.contains(addedOperationInvocation) && !matchedOperationInvocations.contains(addedOperationInvocation)) {
						for(UMLOperation operation : module2.getOperations()) {
							boolean existsInParentModule = module1 != null && module1.getOperations().stream().anyMatch(o -> o.getName().equals(operation.getName()));
							if(!existsInParentModule && operation.getBody() != null && addedOperationInvocation.matchesOperation(operation, addedOperation, this, modelDiff)) {
								matchingAddedOperations.add(operation);
								break;
							}
						}
					}
				}
			}
		}
		if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT) && matchingAddedOperations.size() > 0) {
			return true;
		}
		Set<AbstractCall> newIntersection = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
		newIntersection.retainAll(operationInvocationsInMethodsCalledByAddedOperation);
		
		Set<String> newVariableDeclarationIntersection = new LinkedHashSet<String>(removedOperationVariableDeclarationNames);
		newVariableDeclarationIntersection.retainAll(variableDeclarationsInMethodsCalledByAddedOperation);
		
		Set<AbstractCall> removedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
		removedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.removeAll(intersection);
		removedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.removeAll(newIntersection);
		for(Iterator<AbstractCall> operationInvocationIterator = removedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.iterator(); operationInvocationIterator.hasNext();) {
			AbstractCall invocation = operationInvocationIterator.next();
			if(invocation.getName().startsWith("get") || invocation.getName().equals("add") || invocation.getName().equals("contains") || invocation instanceof ObjectCreation) {
				operationInvocationIterator.remove();
			}
		}
		int numberOfInvocationsOriginallyCalledByRemovedOperationFoundInOtherAddedOperations = newIntersection.size();
		int numberOfInvocationsMissingFromRemovedOperationWithoutThoseFoundInOtherAddedOperations = numberOfInvocationsMissingFromRemovedOperation - numberOfInvocationsOriginallyCalledByRemovedOperationFoundInOtherAddedOperations;
		
		int numberOfVariableDeclarationsInRemovedOperationFoundInOtherAddedOperations = newVariableDeclarationIntersection.size();
		int numberOfVariableDeclarationsMissingFromRemovedOperationWithoutThoseFoundInOtherAddedOperations = numberOfVariableDeclarationsMissingFromRemovedOperation - numberOfVariableDeclarationsInRemovedOperationFoundInOtherAddedOperations;
		
		//check for indirect method invocations
		List<String> variableReferences = addedOperation.getAllVariables();
		for(UMLAttribute attribute : nextClass.getAttributes()) {
			if(variableReferences.contains(attribute.getName()) && attribute.getVariableDeclaration().getInitializer() != null) {
				List<AbstractCall> invocations = attribute.getVariableDeclaration().getInitializer().getAllOperationInvocations();
				int matches = 0;
				for(AbstractCall invocation : invocations) {
					for(UMLOperation op : addedOperations) {
						if(op.getName().equals(invocation.getName())) {
							matches++;
							break;
						}
					}
				}
				if(matches > 0 && invocations.size() == matches) {
					return true;
				}
			}
		}
		return numberOfInvocationsOriginallyCalledByRemovedOperationFoundInOtherAddedOperations > numberOfInvocationsMissingFromRemovedOperationWithoutThoseFoundInOtherAddedOperations ||
				numberOfInvocationsOriginallyCalledByRemovedOperationFoundInOtherAddedOperations > removedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.size() ||
				numberOfVariableDeclarationsInRemovedOperationFoundInOtherAddedOperations > numberOfVariableDeclarationsMissingFromRemovedOperationWithoutThoseFoundInOtherAddedOperations;
	}

	public String getOriginalClassName() {
		return originalClass.getName();
	}

	public String getNextClassName() {
		return nextClass.getName();
	}

	public UMLAbstractClass getOriginalClass() {
		return originalClass;
	}

	public UMLAbstractClass getNextClass() {
		return nextClass;
	}

	//a Python attribute without a declaration in the model, first assigned in the method replacing the variable, i.e., self._dataset in _make_data()
	private static VariableDeclaration attributeAssignedInMethod(String attributeAccess, String attributeName, CandidateAttributeRefactoring candidate) {
		VariableDeclarationContainer container2 = candidate.getOperationAfter();
		if(container2.getBody() == null) {
			return null;
		}
		for(AbstractCodeFragment leaf2 : container2.getBody().getCompositeStatement().getLeaves()) {
			for(LeafExpression variable : leaf2.getVariables()) {
				if(variable.getString().equals(attributeAccess)) {
					return new VariableDeclaration(variable, attributeName, candidate.getOriginalVariableDeclaration().getType(), container2);
				}
			}
		}
		return null;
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

	//the removed attributes whose values are arguments of the initializer of the new attribute, like those of the merged attributes found from the replacements,
	//i.e., TOOL_NAME = "RefactoringMiner" and SCHEMA_VERSION = "1" with OUTPUT_KEY and OUTPUT_TYPE merged to REFACTORING_RUNS = AnalysisKind(tool_name="RefactoringMiner", ..., schema_version="1"),
	//used only by the code moved to another file
	private Set<UMLAttribute> addRemovedAttributesPassedToInitializer(Set<UMLAttribute> mergedAttributes, UMLAttribute newAttribute) {
		if(newAttribute.getVariableDeclaration() == null || newAttribute.getVariableDeclaration().getInitializer() == null) {
			return mergedAttributes;
		}
		AbstractExpression initializer = newAttribute.getVariableDeclaration().getInitializer();
		AbstractCall call = initializer.creationCoveringEntireFragment() != null ? initializer.creationCoveringEntireFragment() : initializer.invocationCoveringEntireFragment();
		if(call == null) {
			return mergedAttributes;
		}
		List<String> arguments = call.arguments();
		for(UMLAttribute mergedAttribute : mergedAttributes) {
			if(!passedToInitializer(mergedAttribute, arguments)) {
				return mergedAttributes;
			}
		}
		Set<UMLAttribute> extended = new LinkedHashSet<UMLAttribute>();
		for(UMLAttribute attribute : originalClass.getAttributes()) {
			if(mergedAttributes.contains(attribute) ||
					(findAttributeInNextClass(attribute.getName()) == null && passedToInitializer(attribute, arguments))) {
				extended.add(attribute);
			}
		}
		return extended.containsAll(mergedAttributes) ? extended : mergedAttributes;
	}

	private static boolean passedToInitializer(UMLAttribute attribute, List<String> arguments) {
		VariableDeclaration declaration = attribute.getVariableDeclaration();
		return declaration != null && declaration.getInitializer() != null && arguments.contains(declaration.getInitializer().getString());
	}

	public List<Refactoring> getRefactorings() throws RefactoringMinerTimedOutException {
		List<Refactoring> originalRefactorings = new ArrayList<Refactoring>(this.refactorings);
		List<Refactoring> refactorings = new ArrayList<Refactoring>(this.refactorings);
		if(!originalClass.getTypeDeclarationKind().equals(nextClass.getTypeDeclarationKind())) {
			//an object literal replaced with a module-level object, i.e., traverse(node, { enter: function (node) {...} }) and var traverser = { enter: function (node) {...} };
			boolean anonymousToClass = originalClass.getTypeDeclarationKind().endsWith("class") && (nextClass.getTypeDeclarationKind().endsWith("class") ||
					(originalClass instanceof UMLAnonymousClass && nextClass.getTypeDeclarationKind().equals("object") && PathFileUtils.isTypeScriptFile(nextClass.getSourceFile())));
			if(!anonymousToClass) {
				ChangeTypeDeclarationKindRefactoring ref = new ChangeTypeDeclarationKindRefactoring(originalClass.getTypeDeclarationKind(), nextClass.getTypeDeclarationKind(), originalClass, nextClass);
				refactorings.add(ref);
			}
		}
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			processMapperRefactorings(mapper, refactorings);
		}
		processMapperRefactoringsOfSplitTests(refactorings);
		//the classes declared in the bodies of the matched operations, whose mappers are processed by their own class diffs,
		//i.e., class CountingObserver(chargefw.CalculationObserver) declared in def test_observer_receives_parallel_target_progress()
		for(UMLClassDiff nestedClassDiff : nestedClassDiffList) {
			refactorings.addAll(nestedClassDiff.getRefactorings());
		}
		//the attributes of this class referenced in the initializers of other attributes, i.e., in an anonymous class or lambda assigned to an attribute
		for(UMLAttributeDiff attributeDiff : attributeDiffList) {
			if(attributeDiff.getInitializerMapper().isPresent()) {
				Set<CandidateAttributeRefactoring> candidates = new LinkedHashSet<CandidateAttributeRefactoring>();
				for(CandidateAttributeRefactoring candidate : attributeDiff.getInitializerMapper().get().getCandidateAttributeRenames()) {
					if(findAttributeInOriginalClass(candidate.getOriginalVariableName()) != null && findAttributeInNextClass(candidate.getRenamedVariableName()) != null) {
						candidates.add(candidate);
					}
				}
				processCandidateAttributeRenames(candidates, refactorings);
			}
		}
		refactorings.addAll(inferAttributeMergesAndSplits(renameMap, refactorings));
		for(MergeVariableReplacement merge : mergeMap.keySet()) {
			Set<UMLAttribute> mergedAttributes = new LinkedHashSet<UMLAttribute>();
			Set<VariableDeclaration> mergedVariables = new LinkedHashSet<VariableDeclaration>();
			for(String mergedVariable : merge.getMergedVariables()) {
				UMLAttribute a1 = findAttributeInOriginalClass(mergedVariable);
				if(a1 == null) {
					a1 = findAttributeInOriginalClass(PrefixSuffixUtils.normalize(mergedVariable, LANG1));
				}
				if(a1 != null) {
					mergedAttributes.add(a1);
					mergedVariables.add(a1.getVariableDeclaration());
				}
			}
			String after = merge.getAfter();
			if(merge.getAfter().contains("[")) {
				after = merge.getAfter().substring(0, merge.getAfter().indexOf("["));
			}
			UMLAttribute a2 = findAttributeInNextClass(after);
			if(a2 == null) {
				a2 = findAttributeInNextClass(PrefixSuffixUtils.normalize(after, LANG2));
			}
			Set<CandidateMergeVariableRefactoring> set = mergeMap.get(merge);
			for(CandidateMergeVariableRefactoring candidate : set) {
				if(mergedVariables.size() > 1 && mergedVariables.size() == merge.getMergedVariables().size() && a2 != null &&
						mergedAttributes.size() > 0 && mergedAttributes.iterator().next().getClassName().equals(a2.getClassName())) {
					mergedAttributes = addRemovedAttributesPassedToInitializer(mergedAttributes, a2);
					MergeAttributeRefactoring ref = new MergeAttributeRefactoring(mergedAttributes, a2, getOriginalClassName(), getNextClassName(), set);
					if(!refactorings.contains(ref)) {
						refactorings.add(ref);
						//the declarations of all merged attributes are matched with the declaration of the new attribute, i.e., mergeInPlaceResults and mergeNotInPlaceResults with mergeResults in SortsTiming
						for(UMLAttribute mergedAttribute : mergedAttributes) {
							UMLAttributeDiff attributeDiff = new UMLAttributeDiff(mergedAttribute, a2, this, modelDiff);
							if(!attributeDiffList.contains(attributeDiff)) {
								attributeDiffList.add(attributeDiff);
							}
						}
						break;//it's not necessary to repeat the same process for all candidates in the set
					}
				}
				else {
					candidate.setMergedAttributes(mergedAttributes);
					candidate.setNewAttribute(a2);
					candidateAttributeMerges.add(candidate);
				}
			}
		}
		for(SplitVariableReplacement split : splitMap.keySet()) {
			Set<UMLAttribute> splitAttributes = new LinkedHashSet<UMLAttribute>();
			Set<VariableDeclaration> splitVariables = new LinkedHashSet<VariableDeclaration>();
			int renamedVariables = 0;
			for(String splitVariable : split.getSplitVariables()) {
				UMLAttribute a2 = findAttributeInNextClass(splitVariable);
				if(a2 != null) {
					splitAttributes.add(a2);
					splitVariables.add(a2.getVariableDeclaration());
				}
				for(Replacement r : renameMap.keySet()) {
					if(r.getAfter().equals(splitVariable)) {
						renamedVariables++;
						break;
					}
				}
			}
			if(renamedVariables == splitVariables.size()) {
				continue;
			}
			UMLAttribute a1 = findAttributeInOriginalClass(split.getBefore());
			Set<CandidateSplitVariableRefactoring> set = splitMap.get(split);
			for(CandidateSplitVariableRefactoring candidate : set) {
				if(splitVariables.size() > 1 && splitVariables.size() == split.getSplitVariables().size() && a1 != null && findAttributeInNextClass(split.getBefore()) == null) {
					SplitAttributeRefactoring ref = new SplitAttributeRefactoring(a1, splitAttributes, getOriginalClassName(), getNextClassName(), set);
					if(!refactorings.contains(ref)) {
						refactorings.add(ref);
						break;//it's not necessary to repeat the same process for all candidates in the set
					}
				}
				else {
					candidate.setSplitAttributes(splitAttributes);
					candidate.setOldAttribute(a1);
					candidateAttributeSplits.add(candidate);
				}
			}
		}
		Set<Replacement> renames = renameMap.keySet();
		Set<Replacement> allConsistentRenames = new LinkedHashSet<Replacement>();
		Set<Replacement> allInconsistentRenames = new LinkedHashSet<Replacement>();
		Map<String, Set<String>> aliasedAttributesInOriginalClass = originalClass.aliasedAttributes();
		Map<String, Set<String>> aliasedAttributesInNextClass = nextClass.aliasedAttributes();
		ConsistentReplacementDetector.updateRenames(allConsistentRenames, allInconsistentRenames, renames,
				aliasedAttributesInOriginalClass, aliasedAttributesInNextClass, renameMap);
		allConsistentRenames.removeAll(allInconsistentRenames);
		for(Replacement pattern : allConsistentRenames) {
			String before = pattern.getBefore();
			String after = pattern.getAfter();
			if(after.contains(".") && after.startsWith(LANG2.THIS_DOT)) {
				after = after.substring(after.lastIndexOf(".") + 1, after.length());
			}
			if(before.contains(".") && before.startsWith(LANG1.THIS_DOT)) {
				before = before.substring(before.lastIndexOf(".") + 1, before.length());
			}
			UMLAttribute a1 = findAttributeInOriginalClass(before);
			UMLAttribute a2 = findAttributeInNextClass(after);
			List<UMLAttribute[]> variantPairs = renamedAttributeVariants(a1, a2);
			if(!variantPairs.isEmpty()) {
				a1 = variantPairs.get(0)[0];
				a2 = variantPairs.get(0)[1];
			}
			Set<CandidateAttributeRefactoring> set = renameMap.get(pattern);
			int refactoringCount = refactorings.size();
			for(CandidateAttributeRefactoring candidate : set) {
				if(candidate.getOriginalVariableDeclaration() == null && candidate.getRenamedVariableDeclaration() == null) {
					if(a1 != null && a2 != null) {
						if((!originalClass.containsAttributeWithName(after) || cyclicRename(renameMap, pattern)) &&
								(!nextClass.containsAttributeWithName(before) || cyclicRename(renameMap, pattern)) &&
								!inconsistentAttributeRename(pattern, aliasedAttributesInOriginalClass, aliasedAttributesInNextClass) &&
								!attributeMerged(a1, a2, refactorings) && !attributeSplit(a1, a2, refactorings) && !attributeWithConflictingRename(a1, a2, originalRefactorings)) {
							if(a1 instanceof UMLEnumConstant && a2 instanceof UMLEnumConstant) {
								UMLEnumConstantDiff enumConstantDiff = new UMLEnumConstantDiff((UMLEnumConstant)a1, (UMLEnumConstant)a2, this, modelDiff);
								if(!enumConstantDiffList.contains(enumConstantDiff)) {
									enumConstantDiffList.add(enumConstantDiff);
								}
								Set<Refactoring> enumConstantDiffRefactorings = enumConstantDiff.getRefactorings(set);
								if(!refactorings.containsAll(enumConstantDiffRefactorings)) {
									refactorings.addAll(enumConstantDiffRefactorings);
									break;//it's not necessary to repeat the same process for all candidates in the set
								}
							}
							else {
								//avoid infinite loop if the attributes are referenced within their own initializers
								boolean a1ReferencedInItsOwnInitializer = false;
								if(a1.getVariableDeclaration().getInitializer() != null && a1.getVariableDeclaration().getInitializer().getAnonymousClassDeclarations().size() > 0) {
									int subsumeCount = 0;
									for(AbstractCodeMapping reference : candidate.getReferences()) {
										if(a1.getVariableDeclaration().getInitializer().getLocationInfo().subsumes(reference.getFragment1().getLocationInfo())) {
											subsumeCount++;
										}
									}
									if(subsumeCount == candidate.getReferences().size()) {
										a1ReferencedInItsOwnInitializer = true;
									}
								}
								boolean a2ReferencedInItsOwnInitializer = false;
								if(a2.getVariableDeclaration().getInitializer() != null && a2.getVariableDeclaration().getInitializer().getAnonymousClassDeclarations().size() > 0) {
									int subsumeCount = 0;
									for(AbstractCodeMapping reference : candidate.getReferences()) {
										if(a2.getVariableDeclaration().getInitializer().getLocationInfo().subsumes(reference.getFragment2().getLocationInfo())) {
											subsumeCount++;
										}
									}
									if(subsumeCount == candidate.getReferences().size()) {
										a2ReferencedInItsOwnInitializer = true;
									}
								}
								if(!a1ReferencedInItsOwnInitializer && !a2ReferencedInItsOwnInitializer) {
									//a field accessed through the property replacing it becomes the backing field of the property, i.e., facade -> _facade of
									//public Facade facade; -> public Facade Facade { get { return _facade; } }
									UMLAttribute backingField = !a1.isProperty() ? addedBackingField(a2) : null;
									if(backingField != null) {
										a2 = backingField;
									}
									refactorings.addAll(renamedBackingField(a1, a2));
									UMLAttributeDiff attributeDiff = new UMLAttributeDiff(a1, a2, this, modelDiff);
									if(!attributeDiffList.contains(attributeDiff)) {
										attributeDiffList.add(attributeDiff);
									}
									Set<Refactoring> attributeDiffRefactorings = attributeDiff.getRefactorings(set);
									RemoveParameterRefactoring remove = null;
									AddParameterRefactoring add = null;
									for(Refactoring r : originalRefactorings) {
										if(r instanceof RemoveParameterRefactoring ref && ref.getParameter().equals(a1.getVariableDeclaration())) {
											remove = ref;
										}
										else if(r instanceof AddParameterRefactoring ref && ref.getParameter().equals(a2.getVariableDeclaration())) {
											add = ref;
										}
									}
									if(remove != null && add != null) {
										refactorings.remove(remove);
										refactorings.remove(add);
										RenameVariableRefactoring rename = new RenameVariableRefactoring(remove.getParameter(), add.getParameter(), remove.getOperationBefore(), remove.getOperationAfter(), candidate.getReferences(), false);
										refactorings.add(rename);
									}
									if(!refactorings.containsAll(attributeDiffRefactorings)) {
										refactorings.addAll(attributeDiffRefactorings);
										break;//it's not necessary to repeat the same process for all candidates in the set
									}
								}
							}
						}
					}
					else {
						candidate.setOriginalAttribute(a1);
						candidate.setRenamedAttribute(a2);
						if(a1 != null)
							candidate.setOriginalVariableDeclaration(a1.getVariableDeclaration());
						if(a2 != null)
							candidate.setRenamedVariableDeclaration(a2.getVariableDeclaration());
						candidateAttributeRenames.add(candidate);
					}
				}
				else if(candidate.getOriginalVariableDeclaration() != null) {
					if(a2 != null) {
						RenameVariableRefactoring ref = new RenameVariableRefactoring(
								candidate.getOriginalVariableDeclaration(), a2.getVariableDeclaration(),
								candidate.getOperationBefore(), candidate.getOperationAfter(), candidate.getReferences(), false);
						if(!refactorings.contains(ref)) {
							refactorings.add(ref);
							boolean variableRemainsWithTheSameType = false;
							if(ref.getRefactoringType().equals(RefactoringType.REPLACE_VARIABLE_WITH_ATTRIBUTE)) {
								VariableDeclaration declaration = candidate.getOperationAfter().getVariableDeclaration(candidate.getOriginalVariableDeclaration().getVariableName());
								if(declaration != null && declaration.getType().equals(candidate.getOriginalVariableDeclaration().getType())) {
									variableRemainsWithTheSameType = true;
								}
							}
							if(!variableRemainsWithTheSameType) {
								if(!candidate.getOriginalVariableDeclaration().equalType(a2.getVariableDeclaration()) ||
										!candidate.getOriginalVariableDeclaration().equalQualifiedType(a2.getVariableDeclaration())) {
									ChangeVariableTypeRefactoring refactoring = new ChangeVariableTypeRefactoring(candidate.getOriginalVariableDeclaration(), a2.getVariableDeclaration(),
											candidate.getOperationBefore(), candidate.getOperationAfter(), candidate.getReferences(), false);
									refactoring.addRelatedRefactoring(ref);
									refactorings.add(refactoring);
								}
							}
						}
					}
					else {
						String renamedVariableName = candidate.getRenamedVariableName();
						VariableDeclaration assignedAttribute = candidate.isVariableAssignedToAttribute() && renamedVariableName.startsWith(LANG2.THIS_DOT) ?
								attributeAssignedInMethod(renamedVariableName, after, candidate) : null;
						if(assignedAttribute != null) {
							RenameVariableRefactoring ref = new RenameVariableRefactoring(
									candidate.getOriginalVariableDeclaration(), assignedAttribute,
									candidate.getOperationBefore(), candidate.getOperationAfter(), candidate.getReferences(), false);
							if(!refactorings.contains(ref)) {
								refactorings.add(ref);
							}
						}
						else {
							//field is declared in a superclass or outer class
							candidateAttributeRenames.add(candidate);
						}
					}
				}
				else if(candidate.getRenamedVariableDeclaration() != null) {
					if(a1 != null) {
						boolean betterParameterMatchFound = false;
						if(modelDiff != null) {
							for(Refactoring r : modelDiff.getDetectedRefactorings()) {
								if(r instanceof ReplaceAnonymousWithClassRefactoring anonymous) {
									for(VariableDeclarationContainer container : anonymous.getAnonymousClass().getParentContainers()) {
										if(container.equals(a1) && candidate.getRenamedVariableDeclaration().isParameter()) {
											for(VariableDeclaration parameter : candidate.getOperationAfter().getParameterDeclarationList()) {
												if(!parameter.equals(candidate.getRenamedVariableDeclaration()) && parameter.getType().getClassType().equals(anonymous.getAddedClass().getNonQualifiedName())) {
													betterParameterMatchFound = true;
													break;
												}
											}
										}
										if(container.equals(a1)) {
											for(AbstractCodeMapping mapping : candidate.getReferences()) {
												AbstractCall call = mapping.getFragment2().invocationCoveringEntireFragment();
												if(call != null) {
													for(String arg : call.arguments()) {
														if(!arg.equals(candidate.getRenamedVariableDeclaration().getVariableName()) &&
																arg.contains(anonymous.getAddedClass().getNonQualifiedName())) {
															betterParameterMatchFound = true;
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
						RenameVariableRefactoring ref = new RenameVariableRefactoring(
								a1.getVariableDeclaration(), candidate.getRenamedVariableDeclaration(),
								candidate.getOperationBefore(), candidate.getOperationAfter(), candidate.getReferences(), false);
						if(!refactorings.contains(ref) && !betterParameterMatchFound) {
							refactorings.add(ref);
							List<Refactoring> refactoringsToBeRemoved = new ArrayList<>();
							for(Refactoring r : refactorings) {
								if(r instanceof InlineAttributeRefactoring) {
									InlineAttributeRefactoring inline = (InlineAttributeRefactoring)r;
									if(inline.getVariableDeclaration().equals(a1)) {
										for(LeafMapping leafMapping : inline.getSubExpressionMappings()) {
											if(candidate.getRenamedVariableDeclaration().getVariableName().equals(leafMapping.getFragment2().getString())) {
												refactoringsToBeRemoved.add(r);
												break;
											}
										}
									}
								}
							}
							refactorings.removeAll(refactoringsToBeRemoved);
						}
					}
					else {
						//field is declared in a superclass or outer class
						candidateAttributeRenames.add(candidate);
					}
				}
			}
			//the other variants of the renamed attribute, renamed with the same references
			if(variantPairs.size() > 1 && refactorings.size() > refactoringCount && refactorings.stream().anyMatch(r -> r instanceof RenameAttributeRefactoring rename && rename.getOriginalAttribute() == variantPairs.get(0)[0])) {
				for(UMLAttribute[] pair : variantPairs.subList(1, variantPairs.size())) {
					UMLAttributeDiff attributeDiff = new UMLAttributeDiff(pair[0], pair[1], this, modelDiff);
					if(!attributeDiffList.contains(attributeDiff)) {
						attributeDiffList.add(attributeDiff);
					}
					refactorings.addAll(attributeDiff.getRefactorings(set));
				}
			}
		}
		return refactorings;
	}

	public List<Refactoring> getRefactoringsBeforePostProcessing() {
		return refactorings;
	}

	protected void processMapperRefactorings(UMLOperationBodyMapper mapper, List<Refactoring> refactorings) throws RefactoringMinerTimedOutException {
		Set<Refactoring> refactorings2 = new LinkedHashSet<>();
		refactorings2.addAll(mapper.getRefactoringsAfterPostProcessing());
		refactorings2.addAll(mapper.getRefactorings());
		for(Refactoring newRefactoring : refactorings2) {
			if(refactorings.contains(newRefactoring)) {
				boolean inlineExtractAttributeFound = false;
				for(Refactoring refactoring : refactorings) {
					if(refactoring.equals(newRefactoring) && refactoring instanceof ExtractAttributeRefactoring) {
						ExtractAttributeRefactoring newExtractVariableRefactoring = (ExtractAttributeRefactoring)newRefactoring;
						Set<AbstractCodeMapping> newReferences = newExtractVariableRefactoring.getReferences();
						ExtractAttributeRefactoring oldExtractVariableRefactoring = (ExtractAttributeRefactoring)refactoring;
						oldExtractVariableRefactoring.addReferences(newReferences);
						for(LeafMapping newLeafMapping : newExtractVariableRefactoring.getSubExpressionMappings()) {
							oldExtractVariableRefactoring.addSubExpressionMapping(newLeafMapping);
						}
						inlineExtractAttributeFound = true;
						break;
					}
					if(refactoring.equals(newRefactoring) && refactoring instanceof ExtractVariableRefactoring) {
						ExtractVariableRefactoring newExtractVariableRefactoring = (ExtractVariableRefactoring)newRefactoring;
						Set<AbstractCodeMapping> newReferences = newExtractVariableRefactoring.getReferences();
						Set<AbstractCodeFragment> newUnmatchedStatementReferences = newExtractVariableRefactoring.getUnmatchedStatementReferences();
						ExtractVariableRefactoring oldExtractVariableRefactoring = (ExtractVariableRefactoring)refactoring;
						oldExtractVariableRefactoring.addReferences(newReferences);
						oldExtractVariableRefactoring.addUnmatchedStatementReferences(newUnmatchedStatementReferences);
						for(LeafMapping newLeafMapping : newExtractVariableRefactoring.getSubExpressionMappings()) {
							oldExtractVariableRefactoring.addSubExpressionMapping(newLeafMapping);
						}
						inlineExtractAttributeFound = true;
						break;
					}
					if(refactoring.equals(newRefactoring) && refactoring instanceof InlineAttributeRefactoring) {
						InlineAttributeRefactoring newInlineVariableRefactoring = (InlineAttributeRefactoring)newRefactoring;
						Set<AbstractCodeMapping> newReferences = newInlineVariableRefactoring.getReferences();
						InlineAttributeRefactoring oldInlineVariableRefactoring = (InlineAttributeRefactoring)refactoring;
						oldInlineVariableRefactoring.addReferences(newReferences);
						for(LeafMapping newLeafMapping : newInlineVariableRefactoring.getSubExpressionMappings()) {
							oldInlineVariableRefactoring.addSubExpressionMapping(newLeafMapping);
						}
						inlineExtractAttributeFound = true;
						break;
					}
					if(refactoring.equals(newRefactoring) && refactoring instanceof InlineVariableRefactoring) {
						InlineVariableRefactoring newInlineVariableRefactoring = (InlineVariableRefactoring)newRefactoring;
						Set<AbstractCodeMapping> newReferences = newInlineVariableRefactoring.getReferences();
						Set<AbstractCodeFragment> newUnmatchedStatementReferences = newInlineVariableRefactoring.getUnmatchedStatementReferences();
						InlineVariableRefactoring oldInlineVariableRefactoring = (InlineVariableRefactoring)refactoring;
						oldInlineVariableRefactoring.addReferences(newReferences);
						oldInlineVariableRefactoring.addUnmatchedStatementReferences(newUnmatchedStatementReferences);
						for(LeafMapping newLeafMapping : newInlineVariableRefactoring.getSubExpressionMappings()) {
							oldInlineVariableRefactoring.addSubExpressionMapping(newLeafMapping);
						}
						inlineExtractAttributeFound = true;
						break;
					}
				}
				//special handling for replacing rename variable refactorings having statement mapping information
				if(!inlineExtractAttributeFound) {
					int index = refactorings.indexOf(newRefactoring);
					refactorings.remove(index);
					refactorings.add(index, newRefactoring);
				}
			}
			else {
				refactorings.add(newRefactoring);
			}
		}
		//the mapper of a tentative move handed to this class diff has no class diff, so its own refactorings cannot report the parameterized test,
		//i.e., test3ThatErasureOfSingleExperimentsWorks() -> testThatErasureOfSingleExperimentsWorks(dbConfig, config, experimentRunnerMethod) of ExperimentRunnerBasicTest (AILibs e0b602a5)
		UMLOperation test = mapper.getOperation1(), parameterizedTest = mapper.getOperation2();
		if(mapper.getClassDiff() == null && test != null && parameterizedTest != null && parameterizedByPairing(test, parameterizedTest) &&
				refactorings.stream().noneMatch(r -> r instanceof ParameterizeTestRefactoring parameterize && parameterize.getParameterizedTestOperation().equals(parameterizedTest))) {
			refactorings.add(new ParameterizeTestRefactoring(mapper, migratedTest(test)));
		}
		processCandidateAttributeRenames(mapper.getCandidateAttributeRenames(), refactorings);
		for(CandidateMergeVariableRefactoring candidate : mapper.getCandidateAttributeMerges()) {
			int movedAttributes = movedAttributeCount(candidate);
			if(movedAttributes != candidate.getMergedVariables().size()) {
				Set<String> before = new LinkedHashSet<String>();
				for(String mergedVariable : candidate.getMergedVariables()) {
					before.add(PrefixSuffixUtils.normalize(mergedVariable, LANG1));
				}
				String after = PrefixSuffixUtils.normalize(candidate.getNewVariable(), LANG2);
				MergeVariableReplacement merge = new MergeVariableReplacement(before, after);
				processMerge(mergeMap, merge, candidate);
			}
		}
		for(CandidateSplitVariableRefactoring candidate : mapper.getCandidateAttributeSplits()) {
			Set<String> after = new LinkedHashSet<String>();
			for(String splitVariable : candidate.getSplitVariables()) {
				after.add(PrefixSuffixUtils.normalize(splitVariable, LANG2));
			}
			String before = PrefixSuffixUtils.normalize(candidate.getOldVariable(), LANG1);
			SplitVariableReplacement split = new SplitVariableReplacement(before, after);
			processSplit(splitMap, split, candidate);
		}
	}

	private void processCandidateAttributeRenames(Set<CandidateAttributeRefactoring> candidates, List<Refactoring> refactorings) {
		for(CandidateAttributeRefactoring candidate : candidates) {
			if(!multipleExtractedMethodInvocationsWithDifferentAttributesAsArguments(candidate, refactorings)) {
				String before = PrefixSuffixUtils.normalize(candidate.getOriginalVariableName(), LANG1);
				String after = PrefixSuffixUtils.normalize(candidate.getRenamedVariableName(), LANG2);
				if(before.contains(".") && after.contains(".")) {
					String prefix1 = before.substring(0, before.lastIndexOf(".") + 1);
					String prefix2 = after.substring(0, after.lastIndexOf(".") + 1);
					if(prefix1.equals(prefix2)) {
						before = before.substring(prefix1.length(), before.length());
						after = after.substring(prefix2.length(), after.length());
					}
				}
				Replacement renamePattern = new Replacement(before, after, ReplacementType.VARIABLE_NAME);
				if(renameMap.containsKey(renamePattern)) {
					renameMap.get(renamePattern).add(candidate);
				}
				else {
					Set<CandidateAttributeRefactoring> set = new LinkedHashSet<CandidateAttributeRefactoring>();
					set.add(candidate);
					renameMap.put(renamePattern, set);
				}
			}
		}
	}

	public int movedAttributeCount(CandidateMergeVariableRefactoring candidate) {
		UMLAttribute addedAttribute = null;
		for(UMLAttribute attribute : addedAttributes) {
			if(attribute.getName().equals(PrefixSuffixUtils.normalize(candidate.getNewVariable(), LANG2))) {
				addedAttribute = attribute;
				break;
			}
		}
		int movedAttributes = 0;
		if(addedAttribute != null) {
			UMLClassBaseDiff classDiff = modelDiff.getUMLClassDiff(addedAttribute.getType());
			if(classDiff != null) {
				for(String mergedVariable : candidate.getMergedVariables()) {
					UMLAttribute removedAttribute = null;
					for(UMLAttribute attribute : removedAttributes) {
						if(attribute.getName().equals(PrefixSuffixUtils.normalize(mergedVariable, LANG1))) {
							removedAttribute = attribute;
							break;
						}
					}
					if(removedAttribute != null) {
						for(UMLAttribute attribute : classDiff.getAddedAttributesExceptFieldReplacements()) {
							if(attribute.getName().equals(removedAttribute.getName()) && attribute.getType().equals(removedAttribute.getType())) {
								movedAttributes++;
								break;
							}
						}
					}
				}
			}
		}
		return movedAttributes;
	}

	private boolean multipleExtractedMethodInvocationsWithDifferentAttributesAsArguments(CandidateAttributeRefactoring candidate, List<Refactoring> refactorings) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof ExtractOperationRefactoring) {
				ExtractOperationRefactoring extractRefactoring = (ExtractOperationRefactoring)refactoring;
				if(extractRefactoring.getExtractedOperation().equals(candidate.getOperationAfter())) {
					List<AbstractCall> extractedInvocations = extractRefactoring.getExtractedOperationInvocations();
					if(extractedInvocations.size() > 1) {
						Set<VariableDeclaration> attributesMatchedWithArguments = new LinkedHashSet<VariableDeclaration>();
						Set<String> attributeNamesMatchedWithArguments = new LinkedHashSet<String>();
						for(AbstractCall extractedInvocation : extractedInvocations) {
							for(String argument : extractedInvocation.arguments()) {
								for(UMLAttribute attribute : originalClass.getAttributes()) {
									if(attribute.getName().equals(argument)) {
										attributesMatchedWithArguments.add(attribute.getVariableDeclaration());
										attributeNamesMatchedWithArguments.add(attribute.getName());
										break;
									}
								}
							}
						}
						if((attributeNamesMatchedWithArguments.contains(candidate.getOriginalVariableName()) ||
								attributeNamesMatchedWithArguments.contains(candidate.getRenamedVariableName())) &&
								attributesMatchedWithArguments.size() > 1) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private Set<Refactoring> inferAttributeMergesAndSplits(Map<Replacement, Set<CandidateAttributeRefactoring>> map, List<Refactoring> refactorings) {
		Set<Refactoring> newRefactorings = new LinkedHashSet<Refactoring>();
		for(Replacement replacement : map.keySet()) {
			Set<CandidateAttributeRefactoring> candidates = map.get(replacement);
			for(CandidateAttributeRefactoring candidate : candidates) {
				String originalAttributeName = PrefixSuffixUtils.normalize(candidate.getOriginalVariableName(), LANG1);
				String renamedAttributeName = PrefixSuffixUtils.normalize(candidate.getRenamedVariableName(), LANG2);
				UMLOperationBodyMapper candidateMapper = null;
				for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
					if(mapper.getMappings().containsAll(candidate.getReferences())) {
						candidateMapper = mapper;
						break;
					}
					for(UMLOperationBodyMapper nestedMapper : mapper.getChildMappers()) {
						if(nestedMapper.getMappings().containsAll(candidate.getReferences())) {
							candidateMapper = nestedMapper;
							break;
						}
					}
				}
				if(candidateMapper != null) {
					for(Refactoring refactoring : refactorings) {
						if(refactoring instanceof MergeVariableRefactoring) {
							MergeVariableRefactoring merge = (MergeVariableRefactoring)refactoring;
							Set<String> nonMatchingVariableNames = new LinkedHashSet<String>();
							String matchingVariableName = null;
							for(VariableDeclaration variableDeclaration : merge.getMergedVariables()) {
								if(originalAttributeName.equals(variableDeclaration.getVariableName())) {
									matchingVariableName = variableDeclaration.getVariableName();
								}
								else {
									for(AbstractCodeFragment statement : candidateMapper.getNonMappedLeavesT1()) {
										if(statement.getString().startsWith(variableDeclaration.getVariableName() + LANG1.ASSIGNMENT) ||
												statement.getString().startsWith(LANG1.THIS_DOT + variableDeclaration.getVariableName() + LANG1.ASSIGNMENT)) {
											nonMatchingVariableNames.add(variableDeclaration.getVariableName());
											break;
										}
									}
								}
							}
							if(matchingVariableName != null && renamedAttributeName.equals(merge.getNewVariable().getVariableName()) && nonMatchingVariableNames.size() > 0) {
								Set<UMLAttribute> mergedAttributes = new LinkedHashSet<UMLAttribute>();
								Set<VariableDeclaration> mergedVariables = new LinkedHashSet<VariableDeclaration>();
								Set<String> allMatchingVariables = new LinkedHashSet<String>();
								if(merge.getMergedVariables().iterator().next().getVariableName().equals(matchingVariableName)) {
									allMatchingVariables.add(matchingVariableName);
									allMatchingVariables.addAll(nonMatchingVariableNames);
								}
								else {
									allMatchingVariables.addAll(nonMatchingVariableNames);
									allMatchingVariables.add(matchingVariableName);
								}
								for(String mergedVariable : allMatchingVariables) {
									UMLAttribute a1 = findAttributeInOriginalClass(mergedVariable);
									if(a1 != null) {
										mergedAttributes.add(a1);
										mergedVariables.add(a1.getVariableDeclaration());
									}
								}
								UMLAttribute a2 = findAttributeInNextClass(renamedAttributeName);
								if(mergedVariables.size() > 1 && mergedVariables.size() == merge.getMergedVariables().size() && a2 != null) {
									MergeAttributeRefactoring ref = new MergeAttributeRefactoring(mergedAttributes, a2, getOriginalClassName(), getNextClassName(), new LinkedHashSet<CandidateMergeVariableRefactoring>());
									if(!refactorings.contains(ref)) {
										newRefactorings.add(ref);
									}
								}
							}
						}
						else if(refactoring instanceof SplitVariableRefactoring) {
							SplitVariableRefactoring split = (SplitVariableRefactoring)refactoring;
							Set<String> nonMatchingVariableNames = new LinkedHashSet<String>();
							String matchingVariableName = null;
							for(VariableDeclaration variableDeclaration : split.getSplitVariables()) {
								if(renamedAttributeName.equals(variableDeclaration.getVariableName())) {
									matchingVariableName = variableDeclaration.getVariableName();
								}
								else {
									for(AbstractCodeFragment statement : candidateMapper.getNonMappedLeavesT2()) {
										if(statement.getString().startsWith(variableDeclaration.getVariableName() + LANG2.ASSIGNMENT) ||
												statement.getString().startsWith(LANG2.THIS_DOT + variableDeclaration.getVariableName() + LANG2.ASSIGNMENT)) {
											nonMatchingVariableNames.add(variableDeclaration.getVariableName());
											break;
										}
									}
								}
							}
							if(matchingVariableName != null && originalAttributeName.equals(split.getOldVariable().getVariableName()) && nonMatchingVariableNames.size() > 0) {
								Set<UMLAttribute> splitAttributes = new LinkedHashSet<UMLAttribute>();
								Set<VariableDeclaration> splitVariables = new LinkedHashSet<VariableDeclaration>();
								Set<String> allMatchingVariables = new LinkedHashSet<String>();
								if(split.getSplitVariables().iterator().next().getVariableName().equals(matchingVariableName)) {
									allMatchingVariables.add(matchingVariableName);
									allMatchingVariables.addAll(nonMatchingVariableNames);
								}
								else {
									allMatchingVariables.addAll(nonMatchingVariableNames);
									allMatchingVariables.add(matchingVariableName);
								}
								for(String splitVariable : allMatchingVariables) {
									UMLAttribute a2 = findAttributeInNextClass(splitVariable);
									if(a2 != null) {
										splitAttributes.add(a2);
										splitVariables.add(a2.getVariableDeclaration());
									}
								}
								UMLAttribute a1 = findAttributeInOriginalClass(originalAttributeName);
								if(splitVariables.size() > 1 && splitVariables.size() == split.getSplitVariables().size() && a1 != null && findAttributeInNextClass(originalAttributeName) == null) {
									SplitAttributeRefactoring ref = new SplitAttributeRefactoring(a1, splitAttributes, getOriginalClassName(), getNextClassName(), new LinkedHashSet<CandidateSplitVariableRefactoring>());
									if(!refactorings.contains(ref)) {
										newRefactorings.add(ref);
									}
								}
							}
						}
					}
				}
			}
		}
		return newRefactorings;
	}

	private boolean attributeWithConflictingRename(UMLAttribute a1, UMLAttribute a2, List<Refactoring> refactorings) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof RenameAttributeRefactoring) {
				RenameAttributeRefactoring rename = (RenameAttributeRefactoring)refactoring;
				if(rename.getOriginalAttribute().equals(a1) && !rename.getRenamedAttribute().equals(a2)) {
					return true;
				}
				else if(!rename.getOriginalAttribute().equals(a1) && rename.getRenamedAttribute().equals(a2)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean attributeMerged(UMLAttribute a1, UMLAttribute a2, List<Refactoring> refactorings) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof MergeAttributeRefactoring) {
				MergeAttributeRefactoring merge = (MergeAttributeRefactoring)refactoring;
				if(merge.getMergedVariables().contains(a1.getVariableDeclaration()) && merge.getNewAttribute().getVariableDeclaration().equals(a2.getVariableDeclaration())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean attributeSplit(UMLAttribute a1, UMLAttribute a2, List<Refactoring> refactorings) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof SplitAttributeRefactoring) {
				SplitAttributeRefactoring split = (SplitAttributeRefactoring)refactoring;
				if(split.getSplitVariables().contains(a2.getVariableDeclaration()) && split.getOldAttribute().getVariableDeclaration().equals(a1.getVariableDeclaration())) {
					return true;
				}
			}
		}
		return false;
	}

	private void processMerge(Map<MergeVariableReplacement, Set<CandidateMergeVariableRefactoring>> mergeMap, MergeVariableReplacement newMerge, CandidateMergeVariableRefactoring candidate) {
		MergeVariableReplacement mergeToBeRemoved = null;
		for(MergeVariableReplacement merge : mergeMap.keySet()) {
			if(merge.subsumes(newMerge)) {
				mergeMap.get(merge).add(candidate);
				return;
			}
			else if(merge.equal(newMerge)) {
				mergeMap.get(merge).add(candidate);
				return;
			}
			else if(merge.commonAfter(newMerge)) {
				mergeToBeRemoved = merge;
				Set<String> mergedVariables = new LinkedHashSet<String>();
				mergedVariables.addAll(merge.getMergedVariables());
				mergedVariables.addAll(newMerge.getMergedVariables());
				MergeVariableReplacement replacement = new MergeVariableReplacement(mergedVariables, merge.getAfter());
				Set<CandidateMergeVariableRefactoring> candidates = mergeMap.get(mergeToBeRemoved);
				candidates.add(candidate);
				mergeMap.put(replacement, candidates);
				break;
			}
			else if(newMerge.subsumes(merge)) {
				mergeToBeRemoved = merge;
				Set<CandidateMergeVariableRefactoring> candidates = mergeMap.get(mergeToBeRemoved);
				candidates.add(candidate);
				mergeMap.put(newMerge, candidates);
				break;
			}
		}
		if(mergeToBeRemoved != null) {
			mergeMap.remove(mergeToBeRemoved);
			return;
		}
		Set<CandidateMergeVariableRefactoring> set = new LinkedHashSet<CandidateMergeVariableRefactoring>();
		set.add(candidate);
		mergeMap.put(newMerge, set);
	}

	private void processSplit(Map<SplitVariableReplacement, Set<CandidateSplitVariableRefactoring>> splitMap, SplitVariableReplacement newSplit, CandidateSplitVariableRefactoring candidate) {
		SplitVariableReplacement splitToBeRemoved = null;
		for(SplitVariableReplacement split : splitMap.keySet()) {
			if(split.subsumes(newSplit)) {
				splitMap.get(split).add(candidate);
				return;
			}
			else if(split.equal(newSplit)) {
				splitMap.get(split).add(candidate);
				return;
			}
			else if(split.commonBefore(newSplit)) {
				splitToBeRemoved = split;
				Set<String> splitVariables = new LinkedHashSet<String>();
				splitVariables.addAll(split.getSplitVariables());
				splitVariables.addAll(newSplit.getSplitVariables());
				SplitVariableReplacement replacement = new SplitVariableReplacement(split.getBefore(), splitVariables);
				Set<CandidateSplitVariableRefactoring> candidates = splitMap.get(splitToBeRemoved);
				candidates.add(candidate);
				splitMap.put(replacement, candidates);
				break;
			}
			else if(newSplit.subsumes(split)) {
				splitToBeRemoved = split;
				Set<CandidateSplitVariableRefactoring> candidates = splitMap.get(splitToBeRemoved);
				candidates.add(candidate);
				splitMap.put(newSplit, candidates);
				break;
			}
		}
		if(splitToBeRemoved != null) {
			splitMap.remove(splitToBeRemoved);
			return;
		}
		Set<CandidateSplitVariableRefactoring> set = new LinkedHashSet<CandidateSplitVariableRefactoring>();
		set.add(candidate);
		splitMap.put(newSplit, set);
	}

	//the C/C++ and C# variants of a renamed attribute in sibling preprocessor branches, each paired with the variant of the new name in its closest branches,
	//i.e., int size of #ifdef X[0] with int length of #ifdef X[0] and long size of #ifdef X[1] with long length of #ifdef X[1]; empty without variants
	public List<UMLAttribute[]> renamedAttributeVariants(UMLAttribute a1, UMLAttribute a2) {
		List<UMLAttribute[]> pairs = new ArrayList<>();
		if(a1 == null || a2 == null || a1 instanceof UMLEnumConstant || a2 instanceof UMLEnumConstant) {
			return pairs;
		}
		List<UMLAttribute> variants1 = originalClass.getAttributes().stream().filter(attribute -> attribute.getName().equals(a1.getName())).toList();
		List<UMLAttribute> variants2 = nextClass.getAttributes().stream().filter(attribute -> attribute.getName().equals(a2.getName())).toList();
		//only the variants of a preprocessor branch, and not the attributes assigned more than once by a Python module, i.e., tool = known_args.tool and tool = bench_data.tool
		if(variants1.size() < 2 && variants2.size() < 2 || !variants1.contains(a1) || !variants2.contains(a2) ||
				variants1.stream().allMatch(attribute -> attribute.getPreprocessorBranch() == null) && variants2.stream().allMatch(attribute -> attribute.getPreprocessorBranch() == null)) {
			return pairs;
		}
		for(UMLAttribute variant1 : variants1) {
			for(UMLAttribute variant2 : variants2) {
				if(!PreprocessorBranch.closerVariantExists(variant1, variant2, variants1, variants2, UMLAttribute::getEnclosingPreprocessorBranch, (attribute1, attribute2) -> true)) {
					pairs.add(new UMLAttribute[] {variant1, variant2});
					break;
				}
			}
		}
		return pairs;
	}

	public UMLAttribute findAttributeInOriginalClass(String attributeName) {
		for(UMLAttribute attribute : originalClass.getAttributes()) {
			if(attribute.getName().equals(attributeName)) {
				return attribute;
			}
		}
		for(UMLEnumConstant enumConstant : originalClass.getEnumConstants()) {
			if(enumConstant.getName().equals(attributeName) && removedEnumConstants.contains(enumConstant)) {
				return enumConstant;
			}
		}
		if(modelDiff != null && !originalClass.isTopLevel()) {
			//search attribute declaration in parent class
			for(UMLClassDiff diff : modelDiff.getCommonClassDiffList()) {
				if(originalClass.getName().startsWith(diff.getOriginalClassName()) && !originalClass.getName().equals(diff.getOriginalClassName())) {
					UMLAttribute attribute = diff.findAttributeInOriginalClass(attributeName);
					if(attribute != null) {
						return attribute;
					}
					break;
				}
			}
		}
		return null;
	}

	public UMLAttribute findAttributeInNextClass(String attributeName) {
		for(UMLAttribute attribute : nextClass.getAttributes()) {
			if(attribute.getName().equals(attributeName)) {
				return attribute;
			}
		}
		for(UMLEnumConstant enumConstant : nextClass.getEnumConstants()) {
			if(enumConstant.getName().equals(attributeName) && addedEnumConstants.contains(enumConstant)) {
				return enumConstant;
			}
		}
		if(modelDiff != null && !nextClass.isTopLevel()) {
			//search attribute declaration in parent class
			for(UMLClassDiff diff : modelDiff.getCommonClassDiffList()) {
				if(nextClass.getName().startsWith(diff.getNextClassName()) && !nextClass.getName().equals(diff.getNextClassName())) {
					UMLAttribute attribute = diff.findAttributeInNextClass(attributeName);
					if(attribute != null) {
						return attribute;
					}
					break;
				}
			}
		}
		return null;
	}

	private boolean inconsistentAttributeRename(Replacement pattern, Map<String, Set<String>> aliasedAttributesInOriginalClass, Map<String, Set<String>> aliasedAttributesInNextClass) {
		for(String key : aliasedAttributesInOriginalClass.keySet()) {
			if(aliasedAttributesInOriginalClass.get(key).contains(pattern.getBefore())) {
				return false;
			}
		}
		for(String key : aliasedAttributesInNextClass.keySet()) {
			if(aliasedAttributesInNextClass.get(key).contains(pattern.getAfter())) {
				return false;
			}
		}
		int counter = 0;
		int allCases = 0;
		String topLevelClassName = null;
		if(!originalClass.isTopLevel() && !nextClass.isTopLevel()) {
			String originalTopLevelClass = originalClass.getPackageName();
			String nextTopLevelClass = nextClass.getPackageName();
			if(originalTopLevelClass.equals(nextTopLevelClass) && originalTopLevelClass.contains(".")) {
				topLevelClassName = originalTopLevelClass.substring(originalTopLevelClass.lastIndexOf(".") + 1, originalTopLevelClass.length());
			}
		}
		for(UMLOperationBodyMapper mapper : this.operationBodyMapperList) {
			List<String> allVariables1 = mapper.getContainer1().getAllVariables();
			List<String> allVariables2 = mapper.getContainer2().getAllVariables();
			for(UMLOperationBodyMapper nestedMapper : mapper.getChildMappers()) {
				allVariables1.addAll(nestedMapper.getContainer1().getAllVariables());
				allVariables2.addAll(nestedMapper.getContainer2().getAllVariables());
			}
			boolean variables1contains = (allVariables1.contains(pattern.getBefore()) &&
					!mapper.getParameterNameList1().contains(pattern.getBefore())) ||
					allVariables1.contains(LANG1.THIS_DOT+pattern.getBefore());
			if(!variables1contains && topLevelClassName != null) {
				variables1contains = allVariables1.contains(topLevelClassName + "." + LANG1.THIS_DOT+pattern.getBefore());
			}
			boolean variables2Contains = (allVariables2.contains(pattern.getAfter()) &&
					!mapper.getParameterNameList2().contains(pattern.getAfter())) ||
					allVariables2.contains(LANG2.THIS_DOT+pattern.getAfter());
			if(!variables2Contains && topLevelClassName != null) {
				variables2Contains = allVariables2.contains(topLevelClassName + "." + LANG2.THIS_DOT+pattern.getAfter());
			}
			if(variables1contains && !variables2Contains) {
				boolean skip = false;
				for(AbstractCodeMapping mapping : mapper.getMappings()) {
					for(AbstractCall call : mapping.getFragment2().getMethodInvocations()) {
						for(UMLOperation addedOperation : addedOperations) {
							if(call.matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff)) {
								List<String> addedOperationVariables = addedOperation.getAllVariables();
								if(addedOperationVariables.contains(pattern.getAfter()) || addedOperationVariables.contains(LANG2.THIS_DOT + pattern.getAfter())) {
									skip = true;
									break;
								}
							}
						}
						for(UMLOperationBodyMapper mapper2 : operationBodyMapperList) {
							if(!mapper.equals(mapper2)) {
								if(call.matchesOperation(mapper2.getContainer2(), mapper.getContainer2(), this, modelDiff)) {
									List<String> addedOperationVariables = mapper2.getContainer2().getAllVariables();
									if(addedOperationVariables.contains(pattern.getAfter()) || addedOperationVariables.contains(LANG2.THIS_DOT + pattern.getAfter())) {
										skip = true;
										break;
									}
								}
							}
						}
						if(skip)
							break;
					}
					if(skip)
						break;
				}
				if(!skip) {
					counter++;
				}
			}
			if(variables2Contains && !variables1contains) {
				boolean skip = false;
				for(AbstractCodeMapping mapping : mapper.getMappings()) {
					for(AbstractCall call : mapping.getFragment1().getMethodInvocations()) {
						for(UMLOperation removedOperation : removedOperations) {
							if(call.matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff)) {
								List<String> removedOperationVariables = removedOperation.getAllVariables();
								if(removedOperationVariables.contains(pattern.getBefore()) || removedOperationVariables.contains(LANG1.THIS_DOT + pattern.getBefore())) {
									skip = true;
									break;
								}
							}
						}
						for(UMLOperationBodyMapper mapper2 : operationBodyMapperList) {
							if(!mapper.equals(mapper2)) {
								if(call.matchesOperation(mapper2.getContainer1(), mapper.getContainer1(), this, modelDiff)) {
									List<String> removedOperationVariables = mapper2.getContainer1().getAllVariables();
									if(removedOperationVariables.contains(pattern.getBefore()) || removedOperationVariables.contains(LANG1.THIS_DOT + pattern.getBefore())) {
										skip = true;
										break;
									}
								}
							}
						}
						if(skip)
							break;
					}
					if(skip)
						break;
				}
				if(!skip) {
					counter++;
				}
			}
			if(variables1contains || variables2Contains) {
				allCases++;
			}
		}
		double percentage = (double)counter/(double)allCases;
		if(percentage > 0.5)
			return true;
		return false;
	}

	private static boolean cyclicRename(Map<Replacement, Set<CandidateAttributeRefactoring>> renames, Replacement rename) {
		for(Replacement r : renames.keySet()) {
			if((rename.getAfter().equals(r.getBefore()) || rename.getBefore().equals(r.getAfter())) &&
					(totalOccurrences(renames.get(rename)) > 1 || totalOccurrences(renames.get(r)) > 1))
			return true;
		}
		return false;
	}

	private static int totalOccurrences(Set<CandidateAttributeRefactoring> candidates) {
		int totalCount = 0;
		for(CandidateAttributeRefactoring candidate : candidates) {
			totalCount += candidate.getOccurrences();
		}
		return totalCount;
	}

	private static UMLClass findEnumDeclaration(UMLModel model, String enumClassLiteral) {
		UMLClass enumClassDeclaration = null;
		for (UMLClass aClass : model.getClassList()) {
			if (aClass.getName().contains(enumClassLiteral)) {
				enumClassDeclaration = aClass;
			}
		}
		return enumClassDeclaration;
	}

	private static String getFirstParameterType(UMLOperation operation) {
		return operation.getParametersWithoutReturnType().get(0).getType().getClassType();
	}

	private Map<Integer, Integer> matchParamsWithRemovedStatements(List<List<String>> parameterValues, List<String> parameterNames, List<AbstractCodeFragment> nonMappedLeavesT1) {
		Map<Integer, Integer> matchingTestParameters = new LinkedHashMap<>();
		for(AbstractCodeFragment fragment : nonMappedLeavesT1) {
			if(fragment instanceof StatementObject && fragment.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.VARIABLE_DECLARATION_STATEMENT)) {
				StatementObject statement = (StatementObject)fragment;
				List<VariableDeclaration> declarations = statement.getVariableDeclarations();
				if(declarations.size() > 0 && declarations.get(0).getInitializer() != null) {
					String variableInitialValue = declarations.get(0).getInitializer().getString();
					for(int parameterIndex=0; parameterIndex<parameterValues.size(); parameterIndex++) {
						for(String value : parameterValues.get(parameterIndex)) {
							String sanitizedValue = sanitizeStringLiteral(value);
							//every string contains the empty value, i.e., #[case::plain_completer("", false)]
							if(!sanitizedValue.isEmpty() && variableInitialValue.contains(sanitizedValue)) {
								int previousValue = matchingTestParameters.getOrDefault(parameterIndex, 0);
								matchingTestParameters.put(parameterIndex, previousValue + 1);
							}
						}
					}
				}
			}
		}
		return matchingTestParameters;
	}

	public static Map<Integer, Integer> matchParamsWithReplacements(List<List<String>> testParameters, List<String> parameterNames, Set<Replacement> replacements, UMLOperationBodyMapper mapper, UMLAbstractClass originalClass) {
		Map<Integer, Integer> matchingTestParameters = new LinkedHashMap<>();
		for(Replacement r : replacements) {
			if(parameterNames.contains(r.getAfter())) {
				String before = r.getBefore();
				matchParamsWithReplacement(before, testParameters, matchingTestParameters, originalClass, parameterNames.indexOf(r.getAfter()));
			}
			if(r instanceof MethodInvocationReplacement) {
				MethodInvocationReplacement m = (MethodInvocationReplacement)r;
				AbstractCall invocationBefore = m.getInvokedOperationBefore();
				AbstractCall invocationAfter = m.getInvokedOperationAfter();
				if(invocationBefore.arguments().size() == invocationAfter.arguments().size()) {
					for(int i=0; i<invocationBefore.arguments().size(); i++) {
						String argumentBefore = invocationBefore.arguments().get(i);
						String argumentAfter = invocationAfter.arguments().get(i);
						if(parameterNames.contains(argumentAfter)) {
							matchParamsWithReplacement(argumentBefore, testParameters, matchingTestParameters, originalClass, parameterNames.indexOf(argumentAfter));
						}
					}
				}
				else if(invocationBefore.identicalName(invocationAfter)) {
					int min = Math.min(invocationBefore.arguments().size(), invocationAfter.arguments().size());
					for(int i=0; i<min; i++) {
						String argumentBefore = invocationBefore.arguments().get(i);
						String argumentAfter = invocationAfter.arguments().get(i);
						if(parameterNames.contains(argumentAfter)) {
							matchParamsWithReplacement(argumentBefore, testParameters, matchingTestParameters, originalClass, parameterNames.indexOf(argumentAfter));
						}
					}
				}
			}
			List<UMLAttribute> originalClassAttributes = new ArrayList<>();
			if(mapper.getClassDiff() != null) {
				originalClassAttributes.addAll(mapper.getClassDiff().getOriginalClass().getAttributes());
			}
			for(AbstractCodeFragment fragment : mapper.getNonMappedLeavesT2()) {
				for(VariableDeclaration variableDecl : fragment.getVariableDeclarations()) {
					if(ReplacementUtil.contains(r.getAfter(), variableDecl.getVariableName()) && variableDecl.getInitializer() != null) {
						List<String> referencedVariables = variableDecl.getInitializer().getAllVariables();
						for(String variable : referencedVariables) {
							if(parameterNames.contains(variable)) {
								//check if r.getBefore() contains any of the testParameters
								for (int parameterRow = 0; parameterRow < testParameters.size(); parameterRow++) {
									List<String> list = testParameters.get(parameterRow);
									int index = parameterNames.indexOf(variable);
									//a row may have fewer values than parameters, i.e., a single-value row of a test with several parameters
									if(index < list.size() && ReplacementUtil.contains(r.getBefore(), list.get(index))) {
										Integer previousValue = matchingTestParameters.getOrDefault(parameterRow, 0);
										matchingTestParameters.put(parameterRow, previousValue + 1);
									}
								}
								for(UMLAttribute attr : originalClassAttributes) {
									if(ReplacementUtil.contains(r.getBefore(), attr.getName()) && attr.getVariableDeclaration().getInitializer() != null) {
										String initializer = attr.getVariableDeclaration().getInitializer().getString();
										for (int parameterRow = 0; parameterRow < testParameters.size(); parameterRow++) {
											List<String> list = testParameters.get(parameterRow);
											int index = parameterNames.indexOf(variable);
											if(index >= list.size()) {
												continue;
											}
											if(list.get(index).equals(initializer)) {
												Integer previousValue = matchingTestParameters.getOrDefault(parameterRow, 0);
												matchingTestParameters.put(parameterRow, previousValue + 1);
											}
											else {
												//find match with the longest commit prefix
												String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(list.get(index), initializer);
												if(!commonPrefix.isEmpty()) {
													Integer previousValue = matchingTestParameters.getOrDefault(parameterRow, 0);
													matchingTestParameters.put(parameterRow, previousValue + 1);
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
		}
		return matchingTestParameters;
	}

	private void detectDataProviderRowLinks(UMLOperationBodyMapper mapper, ParameterizeTestRefactoring refactoring, UMLOperation addedOperation,
			List<List<String>> parameterValues, List<String> parameterNames) {
		UMLAbstractClass originalClass = getOriginalClass();
		List<List<LeafExpression>> parameterValuesAsLeafExpressions = getParameterValuesAsLeafExpressions(addedOperation);
		//snapshot the mappings before iterating, since refactoring.addDataMapping() below mutates mapper's underlying mapping set
		for(AbstractCodeMapping mapping : new ArrayList<AbstractCodeMapping>(mapper.getMappings())) {
			Map<Integer, Integer> matchingTestParameters = matchParamsWithReplacements(parameterValues, parameterNames, mapping.getReplacements(), mapper, originalClass);
			Integer index = null;
			int max = -1;
			for(Integer key : matchingTestParameters.keySet()) {
				if(matchingTestParameters.get(key) > max) {
					max = matchingTestParameters.get(key);
					index = key;
				}
			}
			if(index == null || max < 1 || parameterValuesAsLeafExpressions.size() <= index) {
				continue;
			}
			List<LeafExpression> rowValues = parameterValuesAsLeafExpressions.get(index);
			for(Replacement r : mapping.getReplacements()) {
				List<String> candidateConstantNames = new ArrayList<String>();
				if(parameterNames.contains(r.getAfter())) {
					candidateConstantNames.add(r.getBefore());
				}
				else if(parameterNames.contains(r.getBefore())) {
					candidateConstantNames.add(r.getAfter());
				}
				if(r instanceof MethodInvocationReplacement) {
					MethodInvocationReplacement m = (MethodInvocationReplacement)r;
					AbstractCall invocationBefore = m.getInvokedOperationBefore();
					AbstractCall invocationAfter = m.getInvokedOperationAfter();
					int size = Math.min(invocationBefore.arguments().size(), invocationAfter.arguments().size());
					if(invocationBefore.arguments().size() == invocationAfter.arguments().size() || invocationBefore.identicalName(invocationAfter)) {
						for(int i=0; i<size; i++) {
							String argumentBefore = invocationBefore.arguments().get(i);
							String argumentAfter = invocationAfter.arguments().get(i);
							if(parameterNames.contains(argumentAfter)) {
								candidateConstantNames.add(argumentBefore);
							}
							else if(parameterNames.contains(argumentBefore)) {
								candidateConstantNames.add(argumentAfter);
							}
						}
					}
				}
				for(String candidate : candidateConstantNames) {
					UMLAttribute removedAttribute = findConstantAttribute(candidate, originalClass);
					if(removedAttribute != null) {
						AbstractExpression initializer = removedAttribute.getVariableDeclaration().getInitializer();
						String resolvedValue = initializer.getString();
						for(LeafExpression rowValue : rowValues) {
							if(!rowValue.getString().equals(resolvedValue)) {
								continue;
							}
							List<LeafExpression> attributeLiterals = new ArrayList<LeafExpression>();
							attributeLiterals.addAll(initializer.getStringLiterals());
							attributeLiterals.addAll(initializer.getNumberLiterals());
							attributeLiterals.addAll(initializer.getBooleanLiterals());
							attributeLiterals.addAll(initializer.getNullLiterals());
							if(attributeLiterals.isEmpty()) {
								continue;
							}
							InlineAttributeRefactoring inlineAttributeRefactoring = new InlineAttributeRefactoring(removedAttribute, originalClass, getNextClass(), false);
							if(refactorings.contains(inlineAttributeRefactoring)) {
								for(Refactoring ref : refactorings) {
									if(ref.equals(inlineAttributeRefactoring)) {
										InlineAttributeRefactoring existing = (InlineAttributeRefactoring)ref;
										existing.addReference(mapping);
										existing.addSubExpressionMapping(new LeafMapping(attributeLiterals.get(0), rowValue, mapper.getOperation1(), addedOperation));
										break;
									}
								}
							}
							else {
								inlineAttributeRefactoring.addReference(mapping);
								inlineAttributeRefactoring.addSubExpressionMapping(new LeafMapping(attributeLiterals.get(0), rowValue, mapper.getOperation1(), addedOperation));
								refactorings.add(inlineAttributeRefactoring);
							}
							break;
						}
					}
					else {
						String sanitizedCandidate = sanitizeStringLiteral(candidate);
						for(LeafExpression rowValue : rowValues) {
							if(!rowValue.getString().equals(candidate) && !rowValue.getString().equals(sanitizedCandidate)
									&& !expressionsMatchIgnoringCallPrefix(candidate, rowValue.getString())
									&& !SourceAnnotation.stripNumericSuffix(rowValue.getString()).equals(sanitizedCandidate)) {
								continue;
							}
							List<LeafExpression> oldLiteralMatches = mapping.getFragment1().findExpression(candidate);
							if(oldLiteralMatches.isEmpty()) {
								continue;
							}
							refactoring.addDataMapping(new LeafMapping(oldLiteralMatches.get(0), rowValue, mapper.getOperation1(), addedOperation));
							break;
						}
					}
				}
			}
		}
		//an old local variable whose initializer got manually inlined into a provider row (e.g. "List<Import> expected
		//= ImmutableList.of(...)" replaced by a same-named parameter "expected") leaves the old declaration statement
		//entirely unmapped - it has no counterpart on the new side to reach via mapper.getMappings() above - so look
		//for such declarations directly and link them via an exact (call-prefix-normalized) match against whichever
		//row's column value they correspond to, requiring the match to be unique across rows
		for(AbstractCodeFragment fragment : mapper.getNonMappedLeavesT1()) {
			for(VariableDeclaration variableDecl : fragment.getVariableDeclarations()) {
				String name = variableDecl.getVariableName();
				AbstractExpression initializer = variableDecl.getInitializer();
				if(!parameterNames.contains(name) || initializer == null) {
					continue;
				}
				int column = parameterNames.indexOf(name);
				String initializerText = initializer.getString();
				List<LeafExpression> matchingRowValues = new ArrayList<LeafExpression>();
				for(List<LeafExpression> row : parameterValuesAsLeafExpressions) {
					if(column < row.size() && expressionsMatchIgnoringCallPrefix(initializerText, row.get(column).getString())) {
						matchingRowValues.add(row.get(column));
					}
				}
				if(matchingRowValues.size() != 1) {
					continue;
				}
				List<LeafExpression> oldLiteralMatches = fragment.findExpression(initializerText);
				if(oldLiteralMatches.isEmpty()) {
					continue;
				}
				refactoring.addDataMapping(new LeafMapping(oldLiteralMatches.get(0), matchingRowValues.get(0), mapper.getOperation1(), addedOperation));
			}
		}
	}

	private static boolean hasParameterFieldAnnotation(UMLAbstractClass originalClass) {
		if(originalClass == null) {
			return false;
		}
		for(UMLAttribute attribute : originalClass.getAttributes()) {
			for(UMLAnnotation annotation : attribute.getAnnotations()) {
				if(annotation.getTypeName().equals("Parameter") || annotation.getTypeName().equals("Parameterized.Parameter")) {
					return true;
				}
			}
		}
		return false;
	}

	private static UMLAttribute findConstantAttribute(String name, UMLAbstractClass originalClass) {
		if(originalClass == null) {
			return null;
		}
		for(UMLAttribute attribute : originalClass.getAttributes()) {
			if(attribute.getName().equals(name) && attribute.isFinal() && attribute.isStatic() &&
					attribute.getVariableDeclaration().getInitializer() != null) {
				return attribute;
			}
		}
		return null;
	}

	private static String resolveConstantLiteralValue(String name, UMLAbstractClass originalClass) {
		UMLAttribute attribute = findConstantAttribute(name, originalClass);
		return attribute != null ? attribute.getVariableDeclaration().getInitializer().getString() : null;
	}

	private static void matchParamsWithReplacement(String before, List<List<String>> testParameters, Map<Integer, Integer> matchingTestParameters, UMLAbstractClass originalClass) {
		matchParamsWithReplacement(before, testParameters, matchingTestParameters, originalClass, -1);
	}

	private static void matchParamsWithReplacement(String before, List<List<String>> testParameters, Map<Integer, Integer> matchingTestParameters, UMLAbstractClass originalClass, int parameterIndex) {
		String paramsWithoutDoubleQuotes = sanitizeStringLiteral(before);
		String resolvedConstantValue = resolveConstantLiteralValue(before, originalClass);
		String resolvedConstantValueWithoutDoubleQuotes = resolvedConstantValue != null ? sanitizeStringLiteral(resolvedConstantValue) : null;
		for (int parameterRow = 0; parameterRow < testParameters.size(); parameterRow++) {
			List<String> row = testParameters.get(parameterRow);
			if (parameterIndex >= 0 && parameterIndex < row.size()) {
				String value = row.get(parameterIndex);
				if (value.equals(paramsWithoutDoubleQuotes) || value.equals(before) ||
						(resolvedConstantValue != null &&
								(value.equals(resolvedConstantValue) || value.equals(resolvedConstantValueWithoutDoubleQuotes))) ||
						expressionsMatchIgnoringCallPrefix(before, value)) {
					Integer previousValue = matchingTestParameters.getOrDefault(parameterRow, 0);
					matchingTestParameters.put(parameterRow, previousValue + 1);
					continue;
				}
			}
			else if (row.contains(paramsWithoutDoubleQuotes) ||
					row.contains(before) ||
					(resolvedConstantValue != null &&
							(row.contains(resolvedConstantValue) ||
							row.contains(resolvedConstantValueWithoutDoubleQuotes)))) {
				Integer previousValue = matchingTestParameters.getOrDefault(parameterRow, 0);
				matchingTestParameters.put(parameterRow, previousValue + 1);
				continue;
			}
			if (paramsWithoutDoubleQuotes.contains(".")) {
				for(String s : row) {
					if(paramsWithoutDoubleQuotes.endsWith("." + s)) {
						Integer previousValue = matchingTestParameters.getOrDefault(parameterRow, 0);
						matchingTestParameters.put(parameterRow, previousValue + 1);
					}
				}
			}
		}
	}

	public static String sanitizeStringLiteral(String expression) {
		if (expression.startsWith("\"") && expression.endsWith("\"")) {
			return expression.substring(1, expression.length() - 1);
		} else if (expression.endsWith(".class")) {
			return expression.substring(0, expression.lastIndexOf(".class"));
		} else if (expression.contains(".")) {
			//return expression.substring(expression.lastIndexOf('.') + 1);
		}
		return expression;
	}

	private static final Pattern CALL_PREFIX_PATTERN = Pattern.compile("^[A-Za-z_$][A-Za-z0-9_$.]*(\\(.*\\))$", Pattern.DOTALL);

	//strips a leading "qualifier.methodName" call prefix, keeping only the parenthesized argument list -
	//e.g. "ImmutableList.of(A, B, C)" and "List.of(A, B, C)" both reduce to "(A, B, C)". Returns null when
	//the text isn't a single top-level call (no argument list to compare)
	private static String stripCallPrefix(String text) {
		Matcher matcher = CALL_PREFIX_PATTERN.matcher(text);
		return matcher.matches() ? matcher.group(1) : null;
	}

	//two differently-named factory/wrapper calls (e.g. List.of(...) vs ImmutableList.of(...), introduced when a
	//local variable's initializer is manually inlined into a provider row) are treated as the same value when their
	//argument lists are verbatim identical - this only ignores the call's own qualifier/method name, never the
	//arguments themselves, so it stays exact-match in spirit rather than a fuzzy/partial correspondence
	private static boolean expressionsMatchIgnoringCallPrefix(String a, String b) {
		if(a.equals(b)) {
			return true;
		}
		String argsA = stripCallPrefix(a);
		String argsB = stripCallPrefix(b);
		return argsA != null && argsA.equals(argsB);
	}

	public boolean containsExtractOperationRefactoring(VariableDeclarationContainer sourceOperationBeforeExtraction, UMLOperation extractedOperation) {
		for(Refactoring ref : refactorings) {
			if(ref instanceof ExtractOperationRefactoring) {
				ExtractOperationRefactoring extractRef = (ExtractOperationRefactoring)ref;
				if(extractRef.getSourceOperationBeforeExtraction().equals(sourceOperationBeforeExtraction) &&
						extractRef.getExtractedOperation() instanceof UMLOperation op && op.equalSignature(extractedOperation)) {
					return true;
				}
			}
		}
		return false;
	}

	public boolean containsInlineOperationRefactoring(UMLOperation inlinedOperation, VariableDeclarationContainer targetOperationAfterInline) {
		for(Refactoring ref : refactorings) {
			if(ref instanceof InlineOperationRefactoring) {
				InlineOperationRefactoring inlineRef = (InlineOperationRefactoring)ref;
				if(inlineRef.getTargetOperationAfterInline().equals(targetOperationAfterInline) &&
						inlineRef.getInlinedOperation().equalSignature(inlinedOperation)) {
					return true;
				}
			}
		}
		return false;
	}

	private Set<String> getVariableDeclarationNamesInMethodBody(VariableDeclarationContainer operation) {
		if(operation.getBody() != null) {
			Set<String> keySet = new LinkedHashSet<>(operation.variableDeclarationMap().keySet());
			keySet.removeAll(operation.getParameterNameList());
			return keySet;
		}
		return Collections.emptySet();
	}

	public boolean isPartOfMethodInlined(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation) {
		List<AbstractCall> removedOperationInvocations = removedOperation.getAllOperationInvocations();
		List<AbstractCall> addedOperationInvocations = addedOperation.getAllOperationInvocations();
		Set<AbstractCall> intersection = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
		intersection.retainAll(addedOperationInvocations);
		int numberOfInvocationsMissingFromAddedOperation = new LinkedHashSet<AbstractCall>(addedOperationInvocations).size() - intersection.size();
		
		Set<AbstractCall> operationInvocationsInMethodsCalledByRemovedOperation = new LinkedHashSet<AbstractCall>();
		for(AbstractCall removedOperationInvocation : removedOperationInvocations) {
			if(!intersection.contains(removedOperationInvocation)) {
				for(UMLOperation operation : removedOperations) {
					if(!operation.equals(removedOperation) && operation.getBody() != null) {
						if(removedOperationInvocation.matchesOperation(operation, removedOperation, this, modelDiff)) {
							//removedOperation calls another removed method
							operationInvocationsInMethodsCalledByRemovedOperation.addAll(operation.getAllOperationInvocations());
						}
					}
				}
			}
		}
		Set<AbstractCall> newIntersection = new LinkedHashSet<AbstractCall>(addedOperationInvocations);
		newIntersection.retainAll(operationInvocationsInMethodsCalledByRemovedOperation);
		
		Set<AbstractCall> addedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted = new LinkedHashSet<AbstractCall>(addedOperationInvocations);
		addedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.removeAll(intersection);
		addedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.removeAll(newIntersection);
		for(Iterator<AbstractCall> operationInvocationIterator = addedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.iterator(); operationInvocationIterator.hasNext();) {
			AbstractCall invocation = operationInvocationIterator.next();
			if(invocation.getName().startsWith("get") || invocation.getName().equals("add") || invocation.getName().equals("contains")) {
				operationInvocationIterator.remove();
			}
		}
		
		int numberOfInvocationsCalledByAddedOperationFoundInOtherRemovedOperations = newIntersection.size();
		int numberOfInvocationsMissingFromAddedOperationWithoutThoseFoundInOtherRemovedOperations = numberOfInvocationsMissingFromAddedOperation - numberOfInvocationsCalledByAddedOperationFoundInOtherRemovedOperations;
		return numberOfInvocationsCalledByAddedOperationFoundInOtherRemovedOperations > numberOfInvocationsMissingFromAddedOperationWithoutThoseFoundInOtherRemovedOperations ||
				numberOfInvocationsCalledByAddedOperationFoundInOtherRemovedOperations > addedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.size();
	}

	private int computeAbsoluteDifferenceInPositionWithinClass(UMLOperation removedOperation, UMLOperation addedOperation) {
		int index1 = originalClass.getOperations().indexOf(removedOperation);
		int index2 = nextClass.getOperations().indexOf(addedOperation);
		for(CandidateSplitMethodRefactoring candidate : candidateMethodSplits) {
			int splitMethodsBefore = 0;
			for(VariableDeclarationContainer splitMethod : candidate.getSplitMethods()) {
				int index = nextClass.getOperations().indexOf(splitMethod);
				if(index != -1 && index < index2) {
					splitMethodsBefore++;
				}
			}
			if(splitMethodsBefore == candidate.getSplitMethods().size()) {
				index2 -= (splitMethodsBefore-1);
			}
		}
		return Math.abs(index1-index2);
	}

	private boolean parameterTypeChanges(List<UMLOperation> removedOperations, List<UMLOperation> addedOperations) {
		if(removedOperations.size() == addedOperations.size()) {
			int count = 0;
			for(int i=0; i<removedOperations.size(); i++) {
				UMLOperation removedOperation = removedOperations.get(i);
				UMLOperation addedOperation = addedOperations.get(i);
				boolean migration = removedOperation.getName().toLowerCase().equals("test" + addedOperation.getName().toLowerCase());
				if((removedOperation.getName().equals(addedOperation.getName()) || migration) &&
						removedOperation.getParameters().size() == addedOperation.getParameters().size() &&
						removedOperation.isAbstract() == addedOperation.isAbstract()) {
					count++;
				}
			}
			return count == removedOperations.size();
		}
		return false;
	}

	private List<Pair<UMLOperation, UMLOperation>> operationAlignment(List<UMLOperation> removedOperations, List<UMLOperation> addedOperations, Set<UMLOperation> commentedOutOperations) {
		List<Pair<UMLOperation, UMLOperation>> pairs = new ArrayList<Pair<UMLOperation,UMLOperation>>();
		if(originalClass.isTestClass() || nextClass.isTestClass()) {
			return pairs;
		}
		if(removedOperations.size() <= addedOperations.size()) {
			for(UMLOperation removedOperation : removedOperations) {
				List<UMLOperation> matchingOperations = new ArrayList<UMLOperation>();
				for(UMLOperation addedOperation : addedOperations) {
					if(commentedOutOperation(removedOperation, addedOperation, commentedOutOperations) || implementationAndOverloadSignature(removedOperation, addedOperation)) {
						continue;
					}
					if(matchCondition(removedOperation, addedOperation)) {
						if(removedOperation.isConstructor() && addedOperation.isConstructor()) {
							if(removedOperation.equalParameterTypes(addedOperation))
								matchingOperations.add(addedOperation);
						}
						else {
							matchingOperations.add(addedOperation);
						}
					}
				}
				if(matchingOperations.size() == 0) {
					for(UMLOperation addedOperation : addedOperations) {
						if(!commentedOutOperation(removedOperation, addedOperation, commentedOutOperations) && matchConditionDifferentNumberOfParameters(removedOperation, addedOperation)) {
							matchingOperations.add(addedOperation);
						}
					}
				}
				if(matchingOperations.size() == 1) {
					pairs.add(Pair.of(removedOperation, matchingOperations.get(0)));
				}
			}
		}
		else {
			for(UMLOperation addedOperation : addedOperations) {
				List<UMLOperation> matchingOperations = new ArrayList<UMLOperation>();
				for(UMLOperation removedOperation : removedOperations) {
					if(commentedOutOperation(removedOperation, addedOperation, commentedOutOperations) || implementationAndOverloadSignature(removedOperation, addedOperation)) {
						continue;
					}
					if(matchCondition(removedOperation, addedOperation)) {
						if(removedOperation.getBodyHashCode() == addedOperation.getBodyHashCode() && matchingOperations.size() > 0 && matchingOperations.get(0).delegatesTo(removedOperation, this, modelDiff) != null)
							continue;
						if(removedOperation.isConstructor() && addedOperation.isConstructor()) {
							if(removedOperation.equalParameterTypes(addedOperation))
								matchingOperations.add(removedOperation);
						}
						else {
							matchingOperations.add(removedOperation);
						}
					}
				}
				if(matchingOperations.size() == 0) {
					for(UMLOperation removedOperation : removedOperations) {
						if(!commentedOutOperation(removedOperation, addedOperation, commentedOutOperations) && matchConditionDifferentNumberOfParameters(removedOperation, addedOperation)) {
							matchingOperations.add(removedOperation);
						}
					}
				}
				if(matchingOperations.size() == 1) {
					pairs.add(Pair.of(matchingOperations.get(0), addedOperation));
				}
			}
		}
		return pairs;
	}

	//a method with a body and an overload signature of the other version of its class, which has an implementation with the same name,
	//i.e., deleteDocuments<T extends ConstructorOf<ItemPF2e>>(this: T, ids, context) {...} and the overload signature
	//deleteDocuments<TDocument extends Document>(this: ConstructorOf<TDocument>, ids?, context?): Promise<TDocument[]>; of deleteDocuments(ids, context) {...} (pf2e 4a785a63)
	private boolean implementationAndOverloadSignature(UMLOperation removedOperation, UMLOperation addedOperation) {
		return (removedOperation.getBody() != null && overloadSignature(nextClass, addedOperation)) ||
				(addedOperation.getBody() != null && overloadSignature(originalClass, removedOperation));
	}

	private static boolean overloadSignature(UMLAbstractClass umlClass, UMLOperation operation) {
		if(operation.getBody() != null || operation.isAbstract()) {
			return false;
		}
		for(UMLOperation other : umlClass.getOperations()) {
			if(other != operation && other.getName().equals(operation.getName()) && other.getBody() != null) {
				return true;
			}
		}
		return false;
	}

	private boolean matchCondition(UMLOperation removedOperation, UMLOperation addedOperation) {
		List<String> removedOperationParameterNameList = removedOperation.getParameterNameList();
		List<String> addedOperationParameterNameList = addedOperation.getParameterNameList();
		if((removedOperation.getName().equals(addedOperation.getName()) &&
				removedOperation.getParameters().size() == addedOperation.getParameters().size() &&
				removedOperation.isAbstract() == addedOperation.isAbstract()) ||
				(removedOperation.getBodyHashCode() == addedOperation.getBodyHashCode() && removedOperation.getBodyHashCode() != 0)) {
			if(removedOperation.getParameterTypeList().equals(addedOperation.getParameterTypeList()) &&
					removedOperationParameterNameList.equals(addedOperationParameterNameList)) {
				return true;
			}
			int found = 0;
			if(removedOperationParameterNameList.size() == addedOperationParameterNameList.size()) {
				for(int i=0; i<removedOperationParameterNameList.size(); i++) {
					String removedOperationParameterName = removedOperationParameterNameList.get(i);
					int index = addedOperationParameterNameList.indexOf(removedOperationParameterName);
					if(index != -1) {
						found++;
					}
				}
			}
			return found >= removedOperationParameterNameList.size()-1;
		}
		if((removedOperation.getName().contains(addedOperation.getName()) || addedOperation.getName().contains(removedOperation.getName())) &&
				removedOperationParameterNameList.size() == addedOperationParameterNameList.size() &&
				removedOperation.isAbstract() == addedOperation.isAbstract()) {
			int count = 0;
			for(int i=0; i<removedOperationParameterNameList.size(); i++) {
				String removedOperationParameterName = removedOperationParameterNameList.get(i);
				String addedOperationParameterName = addedOperationParameterNameList.get(i);
				if(removedOperationParameterName.equals(addedOperationParameterName)) {
					count++;
				}
			}
			return count >= removedOperationParameterNameList.size()-1;
		}
		return false;
	}

	private boolean matchConditionDifferentNumberOfParameters(UMLOperation removedOperation, UMLOperation addedOperation) {
		if((removedOperation.getName().contains(addedOperation.getName()) || addedOperation.getName().contains(removedOperation.getName())) &&
				!removedOperation.isConstructor() && !addedOperation.isConstructor() &&
				removedOperation.getParameters().size() != addedOperation.getParameters().size() &&
				removedOperation.isAbstract() == addedOperation.isAbstract()) {
			List<String> removedOperationParameterNameList = removedOperation.getParameterNameList();
			List<String> addedOperationParameterNameList = addedOperation.getParameterNameList();
			int notFound = 0;
			int found = 0;
			int maxDifference = 0;
			if(removedOperationParameterNameList.size() < addedOperationParameterNameList.size()) {
				for(int i=0; i<removedOperationParameterNameList.size(); i++) {
					String removedOperationParameterName = removedOperationParameterNameList.get(i);
					int index = addedOperationParameterNameList.indexOf(removedOperationParameterName);
					if(index != -1) {
						found++;
						int difference = Math.abs(i-index);
						if(difference > maxDifference) {
							maxDifference = difference;
						}
					}
					else {
						notFound++;
					}
				}
			}
			else if(removedOperationParameterNameList.size() > addedOperationParameterNameList.size()) {
				for(int i=0; i<addedOperationParameterNameList.size(); i++) {
					String addedOperationParameterName = addedOperationParameterNameList.get(i);
					int index = removedOperationParameterNameList.indexOf(addedOperationParameterName);
					if(index != -1) {
						found++;
						int difference = Math.abs(i-index);
						if(difference > maxDifference) {
							maxDifference = difference;
						}
					}
					else {
						notFound++;
					}
				}
			}
			return notFound == 0 &&
					found == Math.max(removedOperationParameterNameList.size(), addedOperationParameterNameList.size()) - maxDifference &&
					maxDifference == Math.abs(removedOperationParameterNameList.size() - addedOperationParameterNameList.size());
		}
		return false;
	}

	private boolean conflictingPairs(List<Pair<UMLOperation, UMLOperation>> pairs) {
		Map<UMLOperation, Integer> removedOperationCountMap = new LinkedHashMap<>();
		Map<UMLOperation, Integer> addedOperationCountMap = new LinkedHashMap<>();
		for(Pair<UMLOperation, UMLOperation> p : pairs) {
			if(p.getLeft().getName().equals(p.getRight().getName())) {
				continue;
			}
			UMLOperation removedOperation = p.getLeft();
			if(removedOperationCountMap.containsKey(removedOperation)) {
				removedOperationCountMap.put(removedOperation, removedOperationCountMap.get(removedOperation) + 1);
			}
			else {
				removedOperationCountMap.put(removedOperation, 1);
			}
			UMLOperation addedOperation = p.getRight();
			if(addedOperationCountMap.containsKey(addedOperation)) {
				addedOperationCountMap.put(addedOperation, addedOperationCountMap.get(addedOperation) + 1);
			}
			else {
				addedOperationCountMap.put(addedOperation, 1);
			}
		}
		for(Integer count : removedOperationCountMap.values()) {
			if(count > 1) {
				return true;
			}
		}
		for(Integer count : addedOperationCountMap.values()) {
			if(count > 1) {
				return true;
			}
		}
		return false;
	}

	//whether another removed operation sharing statements with the added operation of the mapper has a closer name to it than the split operation,
	//i.e., two similar test methods renamed together are not split methods of one of them
	private boolean betterMatchedByOtherRemovedOperation(UMLOperationBodyMapper mapper, List<UMLOperation> removedOperations) {
		if(!(mapper.getContainer2() instanceof UMLOperation addedOperation) || addedOperation.getBody() == null) {
			return false;
		}
		double nameDistance = mapper.getOperation1().normalizedNameDistance(addedOperation);
		Set<String> addedStatements = null;
		for(UMLOperation otherRemovedOperation : removedOperations) {
			if(!otherRemovedOperation.equals(mapper.getContainer1()) && otherRemovedOperation.getBody() != null && !containsMapperForOperation1(otherRemovedOperation) &&
					otherRemovedOperation.normalizedNameDistance(addedOperation) < nameDistance) {
				if(addedStatements == null) {
					addedStatements = new HashSet<>();
					for(AbstractCodeFragment leaf : addedOperation.getBody().getCompositeStatement().getLeaves()) {
						addedStatements.add(leaf.getString());
					}
				}
				for(AbstractCodeFragment leaf : otherRemovedOperation.getBody().getCompositeStatement().getLeaves()) {
					if(addedStatements.contains(leaf.getString())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	//a removed test is split, when its assertions are found in different added tests, i.e., the statements about Request::List of pipe_fields_keep_the_wire_compatible_with_older_peers()
	//in process_requests() and those about Request::Create in create_requests_take_only_their_own_fields() (opencode 9b860751)
	private void checkForTestsSplitIntoParts(List<UMLOperation> removedOperations, List<UMLOperation> addedOperations) throws RefactoringMinerTimedOutException {
		List<UMLOperation> removedTests = removedOperations.stream().filter(op -> op.hasTestAnnotation() && op.getBody() != null).toList();
		long addedTests = addedOperations.stream().filter(op -> op.hasTestAnnotation() && op.getBody() != null).count();
		if(removedTests.isEmpty() || addedTests <= removedTests.size()) {
			return;
		}
		//the best match of each statement among all added operations, as a statement may be moved to a method extracted from the tests
		Map<AbstractCodeFragment, LeafMapping> bestMappings1 = new LinkedHashMap<>();
		Map<AbstractCodeFragment, LeafMapping> bestMappings2 = new LinkedHashMap<>();
		Map<UMLOperation, List<UMLOperationBodyMapper>> mappers = new LinkedHashMap<>();
		for(UMLOperation removedTest : removedTests) {
			for(UMLOperation addedOperation : addedOperations) {
				if(addedOperation.getBody() != null) {
					UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(removedTest, addedOperation, this);
					mappers.computeIfAbsent(removedTest, k -> new ArrayList<>()).add(mapper);
					for(AbstractCodeMapping mapping : mapper.getMappings()) {
						if(mapping instanceof LeafMapping leafMapping) {
							bestMappings1.merge(mapping.getFragment1(), leafMapping, UMLAbstractClassDiff::bestMapping);
							bestMappings2.merge(mapping.getFragment2(), leafMapping, UMLAbstractClassDiff::bestMapping);
						}
					}
				}
			}
		}
		for(UMLOperation removedTest : removedTests) {
			//a test whose statements are all found in a single added test is renamed
			if(testStillExistsWithItsName(removedTest, removedTest) || mappers.get(removedTest).stream().anyMatch(mapper -> mapper.getNonMappedLeavesT1().isEmpty())) {
				continue;
			}
			List<UMLOperationBodyMapper> candidates = new ArrayList<>();
			for(UMLOperationBodyMapper mapper : mappers.get(removedTest)) {
				if(mapper.getOperation2().hasTestAnnotation() && bestMappings(mapper, bestMappings1, bestMappings2).size() > 1) {
					candidates.add(mapper);
				}
			}
			Collections.sort(candidates);
			Set<UMLOperationBodyMapper> splitMappers = new LinkedHashSet<>();
			Set<VariableDeclarationContainer> splitTests = new LinkedHashSet<>();
			for(UMLOperationBodyMapper mapper : candidates) {
				if(bestMappings(mapper, bestMappings1, bestMappings2).stream().anyMatch(mapping -> isAssertion(mapping.getFragment1()) && matchedOnlyBy(mapping, mapper, candidates))) {
					splitMappers.add(mapper);
					splitTests.add(mapper.getContainer2());
				}
			}
			if(splitTests.size() > 1) {
				removeMappingsBetterInOtherSplitTest(splitMappers, bestMappings1, bestMappings2);
				SplitOperationRefactoring split = new SplitOperationRefactoring(removedTest, splitTests, getOriginalClassName(), getNextClassName(), splitMappers);
				refactorings.add(split);
				testSplits.add(split);
				removedOperations.remove(removedTest);
				addedOperations.removeAll(splitTests);
			}
		}
	}

	//the statements of different operations are compared, thus an identical statement is always the best match
	private static LeafMapping bestMapping(LeafMapping mapping1, LeafMapping mapping2) {
		boolean identical1 = mapping1.getFragment1().getString().equals(mapping1.getFragment2().getString());
		boolean identical2 = mapping2.getFragment1().getString().equals(mapping2.getFragment2().getString());
		if(identical1 != identical2) {
			return identical1 ? mapping1 : mapping2;
		}
		return mapping2.compareTo(mapping1) < 0 ? mapping2 : mapping1;
	}

	//called after the attributes of the class are matched, i.e., the variable sext replaced with an attribute in both split tests (spring-framework d5ee787e)
	private void processMapperRefactoringsOfSplitTests(List<Refactoring> refactorings) throws RefactoringMinerTimedOutException {
		for(SplitOperationRefactoring split : testSplits) {
			for(UMLOperationBodyMapper mapper : split.getMappers()) {
				mapper.computeRefactoringsWithinBody();
				for(Refactoring r : mapper.getRefactoringsAfterPostProcessing()) {
					//a variable declared in one of the split tests is not inlined
					if(!refactorings.contains(r) && !(r instanceof InlineVariableRefactoring inline && declarationMatched(inline.getVariableDeclaration(), split.getMappers()))) {
						refactorings.add(r);
					}
				}
				getCandidateAttributeRenames().addAll(mapper.getCandidateAttributeRenames());
			}
		}
	}

	private static boolean declarationMatched(VariableDeclaration declaration, Set<UMLOperationBodyMapper> mappers) {
		return mappers.stream().flatMap(mapper -> mapper.getMappings().stream()).anyMatch(mapping -> mapping.getFragment1().getVariableDeclarations().contains(declaration));
	}

	//a statement remains matched only in the split test having its best match, and in those having an equally similar statement, i.e., the common setup,
	//unless that statement has a better match in the same mapper, i.e., result=readRangeFrom(...) reassigned for the second part of the test (hadoop ba7faf90)
	private static void removeMappingsBetterInOtherSplitTest(Set<UMLOperationBodyMapper> splitMappers, Map<AbstractCodeFragment, LeafMapping> bestMappings1, Map<AbstractCodeFragment, LeafMapping> bestMappings2) {
		for(UMLOperationBodyMapper mapper : splitMappers) {
			List<AbstractCodeMapping> mappings = new ArrayList<>(mapper.getMappings());
			for(AbstractCodeMapping mapping : mappings) {
				LeafMapping best = bestMappings1.get(mapping.getFragment1());
				if(mapping instanceof LeafMapping leafMapping && best != mapping && splitMappers.stream().anyMatch(other -> other.getContainer2().equals(best.getOperation2())) &&
						(best.editDistance() != leafMapping.editDistance() || (bestMappings2.get(mapping.getFragment2()) != mapping && mappings.contains(bestMappings2.get(mapping.getFragment2()))))) {
					mapper.removeLeafMapping(mapping);
				}
			}
		}
	}

	//the mappings of the mapper that are the best match of both their statements
	private static List<LeafMapping> bestMappings(UMLOperationBodyMapper mapper, Map<AbstractCodeFragment, LeafMapping> bestMappings1, Map<AbstractCodeFragment, LeafMapping> bestMappings2) {
		List<LeafMapping> mappings = new ArrayList<>();
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(mapping instanceof LeafMapping leafMapping && bestMappings1.get(mapping.getFragment1()) == mapping && bestMappings2.get(mapping.getFragment2()) == mapping) {
				mappings.add(leafMapping);
			}
		}
		return mappings;
	}

	private static boolean isAssertion(AbstractCodeFragment fragment) {
		return fragment.getMethodInvocations().stream().anyMatch(AbstractCall::isAssertion);
	}

	//no other candidate has an equally similar statement
	private static boolean matchedOnlyBy(LeafMapping mapping, UMLOperationBodyMapper mapper, List<UMLOperationBodyMapper> candidates) {
		for(UMLOperationBodyMapper candidate : candidates) {
			if(candidate != mapper) {
				for(AbstractCodeMapping other : candidate.getMappings()) {
					if(other instanceof LeafMapping leafMapping && other.getFragment1() == mapping.getFragment1() && leafMapping.editDistance() <= mapping.editDistance()) {
						return false;
					}
				}
			}
		}
		return true;
	}

	protected void checkForOperationSignatureChanges(List<UMLOperation> removedOperations, List<UMLOperation> addedOperations) throws RefactoringMinerTimedOutException {
		for(UMLOperation op1 : removedOperations) {
			for(UMLOperation op2 : removedOperations) {
				if(!op1.equals(op2) && op1.delegatesTo(op2, this, modelDiff) != null) {
					removedOperationDelegates++;
					break;
				}
			}
		}
		boolean junit3Migration = nextClass.importsType("org.junit.Test") != originalClass.importsType("org.junit.Test");
		if(parameterTypeChanges(removedOperations, addedOperations)) {
			this.consistentMethodInvocationRenames = new HashMap<MethodInvocationReplacement, UMLOperationBodyMapper>();
			Set<VariableDeclarationContainer> removedOperationsToBeRemoved = new LinkedHashSet<>();
			Set<VariableDeclarationContainer> addedOperationsToBeRemoved = new LinkedHashSet<>();
			for(int i=0; i<removedOperations.size(); i++) {
				UMLOperation removedOperation = removedOperations.get(i);
				UMLOperation addedOperation = addedOperations.get(i);
				TreeSet<UMLOperationBodyMapper> mapperSet = new TreeSet<UMLOperationBodyMapper>();
				updateMapperSet(mapperSet, removedOperation, addedOperation, 0);
				if(!mapperSet.isEmpty()) {
					UMLOperationBodyMapper bestMapper = mapperSet.first();
					removedOperationsToBeRemoved.add(removedOperation);
					addedOperationsToBeRemoved.add(addedOperation);
					if(!removedOperation.getName().equals(addedOperation.getName())) {
						Set<MethodInvocationReplacement> callReferences = getCallReferences(removedOperation, addedOperation);
						RenameOperationRefactoring rename = new RenameOperationRefactoring(bestMapper, callReferences);
						refactorings.add(rename);
					}
					for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
						if(containCallToOperation(bestMapper.getContainer1(), mapper.getContainer1()) && containCallToOperation(bestMapper.getContainer2(), mapper.getContainer2())) {
							Pair<UMLOperationBodyMapper, UMLOperationBodyMapper> pair = Pair.of(bestMapper, mapper);
							calledBy.add(pair);
						}
					}
					this.addOperationBodyMapper(bestMapper);
				}
			}
			removedOperations.removeAll(removedOperationsToBeRemoved);
			addedOperations.removeAll(addedOperationsToBeRemoved);
		}
		checkForTestsSplitIntoParts(removedOperations, addedOperations);
		//the removed operations commented out in the next class are matched in any phase only with an added operation with the same name, written next to the old version
		Set<UMLOperation> commentedOutOperations = new LinkedHashSet<>();
		List<UMLOperation> removedOperationsToAlign = new ArrayList<>();
		for(UMLOperation removedOperation : removedOperations) {
			if(isCommentedOut(removedOperation)) {
				commentedOutOperations.add(removedOperation);
				if(!sameNameOperation(removedOperation, addedOperations)) {
					continue;
				}
			}
			removedOperationsToAlign.add(removedOperation);
		}
		List<Pair<UMLOperation, UMLOperation>> pairs = operationAlignment(removedOperationsToAlign, addedOperations, commentedOutOperations);
		if(pairs.size() == Math.min(removedOperationsToAlign.size(), addedOperations.size()) && !conflictingPairs(pairs)) {
			consistentMethodInvocationRenames = findConsistentMethodInvocationRenames();
			Set<VariableDeclarationContainer> removedOperationsToBeRemoved = new LinkedHashSet<>();
			Set<VariableDeclarationContainer> addedOperationsToBeRemoved = new LinkedHashSet<>();
			for(Pair<UMLOperation, UMLOperation> p : pairs) {
				UMLOperation removedOperation = p.getLeft();
				UMLOperation addedOperation = p.getRight();
				TreeSet<UMLOperationBodyMapper> mapperSet = new TreeSet<UMLOperationBodyMapper>();
				int maxDifferenceInPosition;
				if(removedOperation.hasTestAnnotation() && addedOperation.hasTestAnnotation()) {
					maxDifferenceInPosition = Math.abs(removedOperations.size() - addedOperations.size());
				}
				else {
					maxDifferenceInPosition = Math.max(removedOperations.size(), addedOperations.size());
				}
				updateMapperSet(mapperSet, removedOperation, addedOperation, maxDifferenceInPosition);
				if(!mapperSet.isEmpty()) {
					UMLOperationBodyMapper bestMapper = mapperSet.first();
					if(bestMapper.getOperation1().equalSignature(bestMapper.getOperation2()) || (!containsMapperForOperation1(bestMapper.getOperation1()) && !containsMapperForOperation2(bestMapper.getOperation2()))) {
						removedOperationsToBeRemoved.add(removedOperation);
						addedOperationsToBeRemoved.add(addedOperation);
						if(!removedOperation.getName().equals(addedOperation.getName()) &&
								!(removedOperation.isConstructor() && addedOperation.isConstructor())) {
							Set<MethodInvocationReplacement> callReferences = getCallReferences(removedOperation, addedOperation);
							RenameOperationRefactoring rename = new RenameOperationRefactoring(bestMapper, callReferences);
							refactorings.add(rename);
						}
						for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
							if(containCallToOperation(bestMapper.getContainer1(), mapper.getContainer1()) && containCallToOperation(bestMapper.getContainer2(), mapper.getContainer2())) {
								Pair<UMLOperationBodyMapper, UMLOperationBodyMapper> pair = Pair.of(bestMapper, mapper);
								calledBy.add(pair);
							}
						}
						this.addOperationBodyMapper(bestMapper);
						consistentMethodInvocationRenames = findConsistentMethodInvocationRenames();
					}
					else {
						removedOperationsToBeRemoved.add(removedOperation);
						addedOperationsToBeRemoved.add(addedOperation);
						ExtractOperationRefactoring extract = new ExtractOperationRefactoring(bestMapper, bestMapper.getContainer2(), Collections.emptyList());
						this.refactorings.add(extract);
					}
				}
				//the aligned declarations without bodies with the same name and parameter names, whose types changed,
				//i.e., static registerSheet<TDocument extends ClientDocument | ClientDocument2>(documentClass: ConstructorOf<TDocument>, ...): void;
				//-> static registerSheet<T extends foundry.abstract.Document & { get sheet(): FormApplication<T> }>(documentClass: ConstructorOf<T>, ...): void; (pf2e 4a785a63)
				else if((removedOperation.equalSignature(addedOperation) && originalClass.isInterface() == nextClass.isInterface() &&
						removedOperation.hasEmptyBody() == addedOperation.hasEmptyBody()) ||
						(removedOperation.getBody() == null && addedOperation.getBody() == null && removedOperation.getName().equals(addedOperation.getName()) &&
						removedOperation.getParameterNameList().equals(addedOperation.getParameterNameList()))) {
					UMLOperationBodyMapper bestMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
					removedOperationsToBeRemoved.add(removedOperation);
					addedOperationsToBeRemoved.add(addedOperation);
					for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
						if(containCallToOperation(bestMapper.getContainer1(), mapper.getContainer1()) && containCallToOperation(bestMapper.getContainer2(), mapper.getContainer2())) {
							Pair<UMLOperationBodyMapper, UMLOperationBodyMapper> pair = Pair.of(bestMapper, mapper);
							calledBy.add(pair);
						}
					}
					this.addOperationBodyMapper(bestMapper);
					consistentMethodInvocationRenames = findConsistentMethodInvocationRenames();
				}
				else if(removedOperation.getComments().size() > 0 && addedOperation.getComments().size() > 0 && removedOperation.identicalComments(addedOperation)) {
					UMLOperationBodyMapper bestMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
					removedOperationsToBeRemoved.add(removedOperation);
					addedOperationsToBeRemoved.add(addedOperation);
					if(!removedOperation.getName().equals(addedOperation.getName()) &&
							!(removedOperation.isConstructor() && addedOperation.isConstructor())) {
						Set<MethodInvocationReplacement> callReferences = getCallReferences(removedOperation, addedOperation);
						RenameOperationRefactoring rename = new RenameOperationRefactoring(bestMapper, callReferences);
						refactorings.add(rename);
					}
					for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
						if(containCallToOperation(bestMapper.getContainer1(), mapper.getContainer1()) && containCallToOperation(bestMapper.getContainer2(), mapper.getContainer2())) {
							Pair<UMLOperationBodyMapper, UMLOperationBodyMapper> pair = Pair.of(bestMapper, mapper);
							calledBy.add(pair);
						}
					}
					this.addOperationBodyMapper(bestMapper);
					consistentMethodInvocationRenames = findConsistentMethodInvocationRenames();
				}
			}
			removedOperations.removeAll(removedOperationsToBeRemoved);
			addedOperations.removeAll(addedOperationsToBeRemoved);
			return;
		}
		consistentMethodInvocationRenames = findConsistentMethodInvocationRenames();
		int initialNumberOfRemovedOperations = removedOperations.size();
		int initialNumberOfAddedOperations = addedOperations.size();
		if(removedOperations.size() <= addedOperations.size()) {
			Set<VariableDeclarationContainer> removedOperationsToBeRemoved = new LinkedHashSet<>();
			//the parameterized tests already paired with a removed test, with statements controlled by a parameter: they may merge more removed tests, so they stay in the comparison
			Set<UMLOperation> conditionalParameterizedTests = new LinkedHashSet<>();
			for(Iterator<UMLOperation> removedOperationIterator = removedOperations.iterator(); removedOperationIterator.hasNext();) {
				UMLOperation removedOperation = removedOperationIterator.next();
				TreeSet<UMLOperationBodyMapper> mapperSet = new TreeSet<UMLOperationBodyMapper>();
				for(Iterator<UMLOperation> addedOperationIterator = addedOperations.iterator(); addedOperationIterator.hasNext();) {
					UMLOperation addedOperation = addedOperationIterator.next();
					if(commentedOutOperation(removedOperation, addedOperation, commentedOutOperations)) {
						continue;
					}
					if((removedOperation.hasTestAnnotation() && addedOperation.getAnnotations().isEmpty()) ||
							(addedOperation.hasTestAnnotation() && removedOperation.getAnnotations().isEmpty())) {
						// exclude case of JUnit 3 to JUnit 4 migration
						if(!junit3Migration)
							continue;
					}
					if(!containsMapperForOperation1(removedOperation) && (conditionalParameterizedTests.contains(addedOperation) ? removedOperation.isTest() : !containsMapperForOperation2(addedOperation)) && !existingMapperDelegatesToAddedOperation(addedOperation)) {
						int maxDifferenceInPosition;
						if(removedOperation.hasTestAnnotation() && addedOperation.hasTestAnnotation()) {
							maxDifferenceInPosition = Math.abs(removedOperations.size() - addedOperations.size());
						}
						else if(removedOperation.hasTestAnnotation() && addedOperation.hasParameterizedTestAnnotation()) {
							maxDifferenceInPosition = initialNumberOfRemovedOperations + initialNumberOfAddedOperations;
						}
						else {
							maxDifferenceInPosition = Math.max(removedOperations.size(), addedOperations.size());
						}
						updateMapperSet(mapperSet, removedOperation, addedOperation, maxDifferenceInPosition);
						List<UMLOperation> operationsInsideAnonymousClass = addedOperation.getOperationsInsideAnonymousClass(this.addedAnonymousClasses);
						for(UMLOperation operationInsideAnonymousClass : operationsInsideAnonymousClass) {
							updateMapperSet(mapperSet, removedOperation, operationInsideAnonymousClass, addedOperation, maxDifferenceInPosition);
						}
						if(initialNumberOfRemovedOperations >= MAXIMUM_NUMBER_OF_COMPARED_METHODS && initialNumberOfAddedOperations >= MAXIMUM_NUMBER_OF_COMPARED_METHODS && mapperSet.size() > 0 &&
								removedOperation.getName().equals(addedOperation.getName())) {
							break;
						}
					}
				}
				//a removed test is merged into a parameterized test already paired with another one, only if it has no other candidate,
				//i.e., the tests parameterized separately in ethsigner 989241dd, and it has a statement that the parameterized test controls with a parameter
				boolean unpairedCandidate = mapperSet.stream().anyMatch(mapper -> !conditionalParameterizedTests.contains(mapper.getOperation2()));
				mapperSet.removeIf(mapper -> conditionalParameterizedTests.contains(mapper.getOperation2()) &&
						(unpairedCandidate || mappedStatements2(mapper, mapper.getOperation2().statementsControlledByParameter()).isEmpty()));
				if(!mapperSet.isEmpty()) {
					boolean firstMapperWithIdenticalMethodName = false;
					UMLOperationBodyMapper firstMapper = mapperSet.first();
					if(firstMapper.getContainer1().getName().equals(firstMapper.getContainer2().getName())) {
						firstMapperWithIdenticalMethodName = true;
					}
					boolean matchingMergeCandidateFound = false;
					boolean matchingSplitCandidateFound = false;
					//infer split method
					Set<UMLOperationBodyMapper> exactMappers = new LinkedHashSet<>();
					CandidateSplitMethodRefactoring newCandidate = new CandidateSplitMethodRefactoring();
					newCandidate.setOriginalMethodBeforeSplit(removedOperation);
					for(UMLOperationBodyMapper mapper : mapperSet) {
						if(mapper.allMappingsAreIdentical() && !mapper.getContainer2().isGetter() && !mapper.getContainer2().isSetter() &&
								!betterMatchedByOtherRemovedOperation(mapper, removedOperations)) {
							exactMappers.add(mapper);
							newCandidate.addSplitMethod(mapper.getContainer2());
						}
					}
					if(exactMappers.size() < mapperSet.size() && exactMappers.size() > 1) {
						candidateMethodSplits.add(newCandidate);
					}
					Map<AbstractCodeFragment, Set<UMLOperationBodyMapper>> uniqueAndCommonMappings = new LinkedHashMap<>();
					Map<Integer, Set<UMLOperationBodyMapper>> mappingCounter = new LinkedHashMap<>();
					Set<UMLOperationBodyMapper> mappersWithZeroAddedStatements = new LinkedHashSet<>();
					Set<UMLOperationBodyMapper> mappersWithParameterizedTest = new LinkedHashSet<>();
					for(UMLOperationBodyMapper mapper : mapperSet) {
						if(!mapper.getContainer1().hasParameterizedTestAnnotation() && mapper.getContainer2().hasParameterizedTestAnnotation()) {
							mappersWithParameterizedTest.add(mapper);
						}
						for(AbstractCodeMapping mapping : mapper.getMappings()) {
							if(uniqueAndCommonMappings.containsKey(mapping.getFragment1())) {
								uniqueAndCommonMappings.get(mapping.getFragment1()).add(mapper);
							}
							else {
								Set<UMLOperationBodyMapper> mappers = new LinkedHashSet<>();
								mappers.add(mapper);
								uniqueAndCommonMappings.put(mapping.getFragment1(), mappers);
							}
						}
						if(mapper.getNonMappedInnerNodesT2().size() == 0 && mapper.getNonMappedLeavesT2().size() == 0) {
							mappersWithZeroAddedStatements.add(mapper);
						}
						int mappingCount = mapper.getMappings().size();
						if(mappingCounter.containsKey(mappingCount)) {
							mappingCounter.get(mappingCount).add(mapper);
						}
						else {
							Set<UMLOperationBodyMapper> mappers = new LinkedHashSet<>();
							mappers.add(mapper);
							mappingCounter.put(mappingCount, mappers);
						}
					}
					int commonMappingCount = 0;
					int uniqueMappingCount = 0;
					for(AbstractCodeFragment fragment : uniqueAndCommonMappings.keySet()) {
						if(uniqueAndCommonMappings.get(fragment).size() == mapperSet.size()) {
							commonMappingCount++;
						}
						else if(uniqueAndCommonMappings.get(fragment).size() == 1) {
							uniqueMappingCount++;
						}
					}
					boolean splitBySpecializedParameter = splitBySpecializedParameter(removedOperation, mapperSet);
					if((initialNumberOfAddedOperations <= 2 || initialNumberOfRemovedOperations <= 2 || mappersWithParameterizedTest.size() == mapperSet.size()) && commonMappingCount > 0 && (uniqueMappingCount > 0 || splitBySpecializedParameter) && (mappingCounter.size() == 1 || mappersWithZeroAddedStatements.size() == mapperSet.size())) {
						for(UMLOperationBodyMapper mapper : mapperSet) {
							if((splitBySpecializedParameter || !mapper.getContainer1().getName().equals(mapper.getContainer2().getName())) && !mapper.getContainer2().isGetter() && !mapper.getContainer2().isSetter() &&
									!betterMatchedByOtherRemovedOperation(mapper, removedOperations)) {
								newCandidate.addSplitMethod(mapper.getContainer2());
							}
						}
						boolean oneMapperCallsTheOther = false;
						for(VariableDeclarationContainer containerI : newCandidate.getSplitMethods()) {
							for(VariableDeclarationContainer containerJ : newCandidate.getSplitMethods()) {
								if(!containerI.equals(containerJ)) {
									for(AbstractCall call : containerI.getAllOperationInvocations()) {
										if(call.matchesOperation(containerJ, containerI, this, modelDiff)) {
											oneMapperCallsTheOther = true;
											break;
										}
									}
								}
								if(oneMapperCallsTheOther) {
									break;
								}
							}
							if(oneMapperCallsTheOther) {
								break;
							}
						}
						if(newCandidate.getSplitMethods().size() > 1 && !oneMapperCallsTheOther) {
							candidateMethodSplits.add(newCandidate);
						}
					}
					if(!firstMapperWithIdenticalMethodName) {
						for(CandidateMergeMethodRefactoring candidate : candidateMethodMerges) {
							Set<VariableDeclarationContainer> methodsWithMapper = new LinkedHashSet<>();
							int perfectMappers = 0;
							for(UMLOperationBodyMapper mapper : mapperSet) {
								if(candidate.getMergedMethods().contains(mapper.getContainer1()) && candidate.getNewMethodAfterMerge().equals(mapper.getContainer2())) {
									candidate.addMapper(mapper);
									if(isPerfectMapper(mapper)) {
										perfectMappers++;
									}
									methodsWithMapper.add(mapper.getContainer1());
									matchingMergeCandidateFound = true;
								}
							}
							if(perfectMappers > 0 && perfectMappers < mapperSet.size()) {
								matchingMergeCandidateFound = false;
							}
							if(matchingMergeCandidateFound && candidate.getMappers().size() < candidate.getMergedMethods().size()) {
								for(VariableDeclarationContainer deletedOperation : candidate.getMergedMethods()) {
									if(!methodsWithMapper.contains(deletedOperation)) {
										UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper((UMLOperation)deletedOperation, (UMLOperation)candidate.getNewMethodAfterMerge(), this);
										candidate.addMapper(operationBodyMapper);
									}
								}
							}
						}
						for(CandidateSplitMethodRefactoring candidate : candidateMethodSplits) {
							Set<VariableDeclarationContainer> methodsWithMapper = new LinkedHashSet<>();
							int perfectMappers = 0;
							for(UMLOperationBodyMapper mapper : mapperSet) {
								if(candidate.getSplitMethods().contains(mapper.getContainer2()) && candidate.getOriginalMethodBeforeSplit().equals(mapper.getContainer1())) {
									candidate.addMapper(mapper);
									if(isPerfectMapper(mapper)) {
										perfectMappers++;
									}
									methodsWithMapper.add(mapper.getContainer2());
									matchingSplitCandidateFound = true;
								}
							}
							if(perfectMappers > 0 && perfectMappers < mapperSet.size()) {
								matchingSplitCandidateFound = false;
							}
							if(matchingSplitCandidateFound && candidate.getMappers().size() < candidate.getSplitMethods().size()) {
								for(VariableDeclarationContainer addedOperation : candidate.getSplitMethods()) {
									if(!methodsWithMapper.contains(addedOperation)) {
										UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, (UMLOperation)addedOperation, this);
										candidate.addMapper(operationBodyMapper);
									}
								}
							}
						}
					}
					if(!matchingMergeCandidateFound && !matchingSplitCandidateFound) {
						List<List<String>> parameterValues = getParameterValues(firstMapper.getOperation2());
						UMLOperationBodyMapper unreadableValuesMapper = parameterValues.isEmpty() ? parameterizedWithUnreadableValues(mapperSet) : null;
						if(firstMapper.getOperation2().hasParameterizedTestAnnotation() && !parameterValues.isEmpty() && !firstMapper.getContainer1().hasParameterizedTestAnnotation() && !firstMapper.getOperation1().isHelperWithParameters() &&
								!firstMapper.getOperation1().isLifecycleMethod() && !firstMapper.getOperation2().isLifecycleMethod()) {
							checkForParameterizedTest(removedOperations, addedOperations, firstMapper.getOperation2(), mapperSet,
									firstMapperWithIdenticalMethodName, parameterValues,
									(UMLOperationBodyMapper mapper) -> {
										removedOperationIterator.remove();
									},
									() -> {
										if(firstMapper.getOperation2().statementsControlledByParameter().isEmpty()) {
											addedOperations.remove(firstMapper.getOperation2());
										}
										else {
											conditionalParameterizedTests.add(firstMapper.getOperation2());
										}
									});
						}
						else if(unreadableValuesMapper != null) {
							checkForParameterizedTest(removedOperations, addedOperations, unreadableValuesMapper.getOperation2(), new TreeSet<>(List.of(unreadableValuesMapper)),
									firstMapperWithIdenticalMethodName, parameterValues,
									(UMLOperationBodyMapper mapper) -> {
										removedOperationIterator.remove();
									},
									() -> addedOperations.remove(unreadableValuesMapper.getOperation2()));
						}
						else {
							//a test parameterized with values that cannot be read belongs to the removed test with its name,
							//i.e., subVector2D_ifi(CoordinateSystem2D cs) to subVector2D_ifi(), not to subVector2DVector2D_ifi()
							mapperSet.removeIf(mapper -> parameterizedFromOtherRemovedTest(mapper, removedOperations));
							UMLOperationBodyMapper bestMapper = mapperSet.isEmpty() ? null : findBestMapper(mapperSet);
							int size = mapperSet.size();
							betterMatchForAddedOperation(mapperSet, bestMapper);
							if(mapperSet.size() > size) {
								bestMapper = findBestMapper(mapperSet);
							}
							if(bestMapper != null && !modelDiffContainsConflictingMoveOperationRefactoring(bestMapper) && !potentialExtractFixture(bestMapper) && !conflictWithExtractMethodCandidate(bestMapper) &&
									!movedKeepingUniqueName(bestMapper)) {
								removedOperation = bestMapper.getOperation1();
								UMLOperation addedOperation = bestMapper.getOperation2();
								addedOperations.remove(addedOperation);
								removedOperationIterator.remove();
								if(!removedOperation.getName().equals(addedOperation.getName()) &&
										!(removedOperation.isConstructor() && addedOperation.isConstructor())) {
									Set<MethodInvocationReplacement> callReferences = getCallReferences(removedOperation, addedOperation);
									RenameOperationRefactoring rename = new RenameOperationRefactoring(bestMapper, callReferences);
									refactorings.add(rename);
								}
								for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
									if(containCallToOperation(bestMapper.getContainer1(), mapper.getContainer1()) && containCallToOperation(bestMapper.getContainer2(), mapper.getContainer2())) {
										Pair<UMLOperationBodyMapper, UMLOperationBodyMapper> pair = Pair.of(bestMapper, mapper);
										calledBy.add(pair);
									}
								}
								this.addOperationBodyMapper(bestMapper);
								consistentMethodInvocationRenames = findConsistentMethodInvocationRenames();
								processNestedTypeDeclarationStatements(removedOperation, addedOperation);
							}
						}
					}
					else {
						Set<VariableDeclarationContainer> addedOperationsToBeRemoved = new LinkedHashSet<>();
						for(CandidateMergeMethodRefactoring candidate : candidateMethodMerges) {
							addedOperationsToBeRemoved.add(candidate.getNewMethodAfterMerge());
							removedOperationsToBeRemoved.addAll(candidate.getMergedMethods());
							MergeOperationRefactoring merge = new MergeOperationRefactoring(candidate.getMergedMethods(), candidate.getNewMethodAfterMerge(), getOriginalClassName(), getNextClassName(), candidate.getMappers());
							refactorings.add(merge);
							for(UMLOperationBodyMapper mapper : merge.getMappers()) {
								mapper.computeRefactoringsWithinBody();
								refactorings.addAll(mapper.getRefactoringsAfterPostProcessing());
								getCandidateAttributeRenames().addAll(mapper.getCandidateAttributeRenames());
							}
						}
						//group split based on original method
						Map<VariableDeclarationContainer, List<CandidateSplitMethodRefactoring>> map = new HashMap<>();
						for(CandidateSplitMethodRefactoring candidate : candidateMethodSplits) {
							if(map.containsKey(candidate.getOriginalMethodBeforeSplit())) {
								map.get(candidate.getOriginalMethodBeforeSplit()).add(candidate);
							}
							else {
								List<CandidateSplitMethodRefactoring> list = new ArrayList<>();
								list.add(candidate);
								map.put(candidate.getOriginalMethodBeforeSplit(), list);
							}
						}
						for(VariableDeclarationContainer key : map.keySet()) {
							Set<VariableDeclarationContainer> splitMethods = new LinkedHashSet<>();
							Set<UMLOperationBodyMapper> splitMappers = new LinkedHashSet<>();
							for(CandidateSplitMethodRefactoring candidate : map.get(key)) {
								addedOperationsToBeRemoved.addAll(candidate.getSplitMethods());
								removedOperationsToBeRemoved.add(candidate.getOriginalMethodBeforeSplit());
								splitMethods.addAll(candidate.getSplitMethods());
								splitMappers.addAll(candidate.getMappers());
							}
							SplitOperationRefactoring split = new SplitOperationRefactoring(key, splitMethods, getOriginalClassName(), getNextClassName(), splitMappers);
							refactorings.add(split);
							for(UMLOperationBodyMapper mapper : split.getMappers()) {
								mapper.computeRefactoringsWithinBody();
								refactorings.addAll(mapper.getRefactoringsAfterPostProcessing());
								getCandidateAttributeRenames().addAll(mapper.getCandidateAttributeRenames());
							}
						}
						if(candidateMethodMerges.size() > 0 || candidateMethodSplits.size() > 0) {
							removedOperationIterator.remove();
						}
						addedOperations.removeAll(addedOperationsToBeRemoved);
					}
				}
			}
			removedOperations.removeAll(removedOperationsToBeRemoved);
			addedOperations.removeAll(conditionalParameterizedTests);
		}
		else {
			Set<VariableDeclarationContainer> addedOperationsToBeRemoved = new LinkedHashSet<>();
			for(Iterator<UMLOperation> addedOperationIterator = addedOperations.iterator(); addedOperationIterator.hasNext();) {
				UMLOperation addedOperation = addedOperationIterator.next();
				TreeSet<UMLOperationBodyMapper> mapperSet = new TreeSet<UMLOperationBodyMapper>();
				for(Iterator<UMLOperation> removedOperationIterator = removedOperations.iterator(); removedOperationIterator.hasNext();) {
					UMLOperation removedOperation = removedOperationIterator.next();
					if(commentedOutOperation(removedOperation, addedOperation, commentedOutOperations)) {
						continue;
					}
					if((removedOperation.hasTestAnnotation() && addedOperation.getAnnotations().isEmpty()) ||
							(addedOperation.hasTestAnnotation() && removedOperation.getAnnotations().isEmpty())) {
						// exclude case of JUnit 3 to JUnit 4 migration
						if(!junit3Migration)
							continue;
					}
					if(!containsMapperForOperation1(removedOperation) && !containsMapperForOperation2(addedOperation)) {
						int maxDifferenceInPosition;
						if(removedOperation.hasTestAnnotation() && addedOperation.hasTestAnnotation()) {
							maxDifferenceInPosition = Math.abs(removedOperations.size() - addedOperations.size());
						}
						else if(removedOperation.hasTestAnnotation() && addedOperation.hasParameterizedTestAnnotation()) {
							maxDifferenceInPosition = initialNumberOfRemovedOperations + initialNumberOfAddedOperations;
						}
						else {
							maxDifferenceInPosition = Math.max(removedOperations.size(), addedOperations.size());
						}
						updateMapperSet(mapperSet, removedOperation, addedOperation, maxDifferenceInPosition);
						List<UMLOperation> operationsInsideAnonymousClass = addedOperation.getOperationsInsideAnonymousClass(this.addedAnonymousClasses);
						for(UMLOperation operationInsideAnonymousClass : operationsInsideAnonymousClass) {
							updateMapperSet(mapperSet, removedOperation, operationInsideAnonymousClass, addedOperation, maxDifferenceInPosition);
						}
						if(initialNumberOfRemovedOperations >= MAXIMUM_NUMBER_OF_COMPARED_METHODS && initialNumberOfAddedOperations >= MAXIMUM_NUMBER_OF_COMPARED_METHODS && mapperSet.size() > 0 &&
								removedOperation.getName().equals(addedOperation.getName())) {
							break;
						}
					}
				}
				if(!mapperSet.isEmpty()) {
					boolean firstMapperWithIdenticalMethodName = false;
					UMLOperationBodyMapper firstMapper = mapperSet.first();
					if(firstMapper.getContainer1().getName().equals(firstMapper.getContainer2().getName())) {
						firstMapperWithIdenticalMethodName = true;
					}
					boolean matchingMergeCandidateFound = false;
					boolean matchingSplitCandidateFound = false;
					if(!firstMapperWithIdenticalMethodName) {
						for(CandidateMergeMethodRefactoring candidate : candidateMethodMerges) {
							Set<VariableDeclarationContainer> methodsWithMapper = new LinkedHashSet<>();
							int perfectMappers = 0;
							for(UMLOperationBodyMapper mapper : mapperSet) {
								if(candidate.getMergedMethods().contains(mapper.getContainer1()) && candidate.getNewMethodAfterMerge().equals(mapper.getContainer2())) {
									candidate.addMapper(mapper);
									if(isPerfectMapper(mapper)) {
										perfectMappers++;
									}
									methodsWithMapper.add(mapper.getContainer1());
									matchingMergeCandidateFound = true;
								}
							}
							if(perfectMappers > 0 && perfectMappers < mapperSet.size()) {
								matchingMergeCandidateFound = false;
							}
							if(matchingMergeCandidateFound && candidate.getMappers().size() < candidate.getMergedMethods().size()) {
								for(VariableDeclarationContainer removedOperation : candidate.getMergedMethods()) {
									if(!methodsWithMapper.contains(removedOperation)) {
										UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper((UMLOperation)removedOperation, addedOperation, this);
										candidate.addMapper(operationBodyMapper);
									}
								}
							}
						}
						for(CandidateSplitMethodRefactoring candidate : candidateMethodSplits) {
							Set<VariableDeclarationContainer> methodsWithMapper = new LinkedHashSet<>();
							int perfectMappers = 0;
							for(UMLOperationBodyMapper mapper : mapperSet) {
								if(candidate.getSplitMethods().contains(mapper.getContainer2()) && candidate.getOriginalMethodBeforeSplit().equals(mapper.getContainer1())) {
									candidate.addMapper(mapper);
									if(isPerfectMapper(mapper)) {
										perfectMappers++;
									}
									methodsWithMapper.add(mapper.getContainer2());
									matchingSplitCandidateFound = true;
								}
							}
							if(perfectMappers > 0 && perfectMappers < mapperSet.size()) {
								matchingSplitCandidateFound = false;
							}
							if(matchingSplitCandidateFound && candidate.getMappers().size() < candidate.getSplitMethods().size()) {
								for(VariableDeclarationContainer insertedOperation : candidate.getSplitMethods()) {
									if(!methodsWithMapper.contains(insertedOperation)) {
										UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper((UMLOperation)candidate.getOriginalMethodBeforeSplit(), (UMLOperation)insertedOperation, this);
										candidate.addMapper(operationBodyMapper);
									}
								}
							}
						}
					}
					if(!matchingMergeCandidateFound && !matchingSplitCandidateFound) {
						List<List<String>> parameterValues = getParameterValues(addedOperation);
						UMLOperationBodyMapper unreadableValuesMapper = parameterValues.isEmpty() ? parameterizedWithUnreadableValues(mapperSet) : null;
						if(addedOperation.hasParameterizedTestAnnotation() && !parameterValues.isEmpty() && !firstMapper.getContainer1().hasParameterizedTestAnnotation() && !firstMapper.getOperation1().isHelperWithParameters() &&
								!firstMapper.getOperation1().isLifecycleMethod() && !addedOperation.isLifecycleMethod()) {
							checkForParameterizedTest(removedOperations, addedOperations, addedOperation, mapperSet,
									firstMapperWithIdenticalMethodName, parameterValues,
									(UMLOperationBodyMapper mapper) -> {
										UMLOperation removedOperation = mapper.getOperation1();
										removedOperations.remove(removedOperation);
									},
									() -> addedOperationIterator.remove());
						}
						else if(unreadableValuesMapper != null) {
							checkForParameterizedTest(removedOperations, addedOperations, addedOperation, new TreeSet<>(List.of(unreadableValuesMapper)),
									firstMapperWithIdenticalMethodName, parameterValues,
									(UMLOperationBodyMapper mapper) -> {
										UMLOperation removedOperation = mapper.getOperation1();
										removedOperations.remove(removedOperation);
									},
									() -> addedOperationIterator.remove());
						}
						else {
							UMLOperationBodyMapper bestMapper = findBestMapper(mapperSet);
							int mapperSetSize = mapperSet.size();
							if(bestMapper != null) {
								//check for consistent method renames in modelDiff
								for(MethodInvocationReplacement replacement : getConsistentMethodInvocationRenamesInModel().keySet()) {
									UMLOperationBodyMapper mapper = getConsistentMethodInvocationRenamesInModel().get(replacement);
									if(replacement.getInvokedOperationBefore().matchesOperation(bestMapper.getContainer1(), mapper.getContainer1(), mapper.getClassDiff(), modelDiff)) {
										for(Iterator<UMLOperation> addedOperationIterator2 = addedOperations.iterator(); addedOperationIterator2.hasNext();) {
											UMLOperation addedOperation2 = addedOperationIterator2.next();
											if(replacement.getInvokedOperationAfter().matchesOperation(addedOperation2, mapper.getContainer2(), mapper.getClassDiff(), modelDiff)) {
												int maxDifferenceInPosition;
												if(bestMapper.getContainer1().hasTestAnnotation() && addedOperation2.hasTestAnnotation()) {
													maxDifferenceInPosition = Math.abs(removedOperations.size() - addedOperations.size());
												}
												else if(bestMapper.getContainer1().hasTestAnnotation() && addedOperation2.hasParameterizedTestAnnotation()) {
													maxDifferenceInPosition = initialNumberOfRemovedOperations + initialNumberOfAddedOperations;
												}
												else {
													maxDifferenceInPosition = Math.max(removedOperations.size(), addedOperations.size());
												}
												updateMapperSet(mapperSet, bestMapper.getOperation1(), addedOperation2, maxDifferenceInPosition);
												break;
											}
										}
										break;
									}
								}
							}
							if(mapperSet.size() > mapperSetSize) {
								bestMapper = findBestMapper(mapperSet);
							}
							if(bestMapper != null && !modelDiffContainsConflictingMoveOperationRefactoring(bestMapper) && !potentialExtractFixture(bestMapper) && !conflictWithExtractMethodCandidate(bestMapper) &&
									!movedKeepingUniqueName(bestMapper)) {
								UMLOperation removedOperation = bestMapper.getOperation1();
								addedOperation = bestMapper.getOperation2();
								if(mapperSet.size() > mapperSetSize) {
									addedOperationsToBeRemoved.add(addedOperation);
								}
								else {
									addedOperationIterator.remove();
								}
								removedOperations.remove(removedOperation);
								if(!removedOperation.getName().equals(addedOperation.getName()) &&
										!(removedOperation.isConstructor() && addedOperation.isConstructor())) {
									Set<MethodInvocationReplacement> callReferences = getCallReferences(removedOperation, addedOperation);
									RenameOperationRefactoring rename = new RenameOperationRefactoring(bestMapper, callReferences);
									refactorings.add(rename);
								}
								this.addOperationBodyMapper(bestMapper);
								consistentMethodInvocationRenames = findConsistentMethodInvocationRenames();
								processNestedTypeDeclarationStatements(removedOperation, addedOperation);
							}
						}
					}
					else {
						Set<VariableDeclarationContainer> removedOperationsToBeRemoved = new LinkedHashSet<>();
						for(CandidateMergeMethodRefactoring candidate : candidateMethodMerges) {
							addedOperationsToBeRemoved.add(candidate.getNewMethodAfterMerge());
							removedOperationsToBeRemoved.addAll(candidate.getMergedMethods());
							MergeOperationRefactoring merge = new MergeOperationRefactoring(candidate.getMergedMethods(), candidate.getNewMethodAfterMerge(), getOriginalClassName(), getNextClassName(), candidate.getMappers());
							refactorings.add(merge);
							for(UMLOperationBodyMapper mapper : merge.getMappers()) {
								mapper.computeRefactoringsWithinBody();
								refactorings.addAll(mapper.getRefactoringsAfterPostProcessing());
							}
						}
						for(CandidateSplitMethodRefactoring candidate : candidateMethodSplits) {
							addedOperationsToBeRemoved.addAll(candidate.getSplitMethods());
							removedOperationsToBeRemoved.add(candidate.getOriginalMethodBeforeSplit());
							SplitOperationRefactoring split = new SplitOperationRefactoring(candidate.getOriginalMethodBeforeSplit(), candidate.getSplitMethods(), getOriginalClassName(), getNextClassName(), candidate.getMappers());
							refactorings.add(split);
							for(UMLOperationBodyMapper mapper : split.getMappers()) {
								mapper.computeRefactoringsWithinBody();
								refactorings.addAll(mapper.getRefactoringsAfterPostProcessing());
							}
						}
						if(candidateMethodMerges.size() > 0 || candidateMethodSplits.size() > 0) {
							addedOperationIterator.remove();
						}
						removedOperations.removeAll(removedOperationsToBeRemoved);
					}
				}
			}
			addedOperations.removeAll(addedOperationsToBeRemoved);
		}
		//infer signature changes for delegate methods calling methods in the operationDiffList
		for(Iterator<UMLOperation> removedOperationIterator = removedOperations.iterator(); removedOperationIterator.hasNext();) {
			UMLOperation removedOperation = removedOperationIterator.next();
			AbstractCall removedOperationInvocation = removedOperation.isDelegate();
			if(removedOperationInvocation != null) {
				for(Iterator<UMLOperation> addedOperationIterator = addedOperations.iterator(); addedOperationIterator.hasNext();) {
					UMLOperation addedOperation = addedOperationIterator.next();
					AbstractCall addedOperationInvocation = addedOperation.isDelegate();
					if(addedOperationInvocation != null) {
						for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
							if(removedOperationInvocation.matchesOperation(mapper.getContainer1(), removedOperation, this, modelDiff) &&
									addedOperationInvocation.matchesOperation(mapper.getContainer2(), addedOperation, this, modelDiff) &&
									removedOperation.getParameterTypeList().equals(addedOperation.getParameterTypeList())) {
								addedOperationIterator.remove();
								removedOperationIterator.remove();

								UMLOperationDiff operationSignatureDiff = new UMLOperationDiff(removedOperation, addedOperation, this);
								refactorings.addAll(operationSignatureDiff.getRefactorings());
								if(!removedOperation.getName().equals(addedOperation.getName()) &&
										!(removedOperation.isConstructor() && addedOperation.isConstructor())) {
									RenameOperationRefactoring rename = new RenameOperationRefactoring(removedOperation, addedOperation);
									refactorings.add(rename);
								}
								break;
							}
						}
					}
				}
			}
		}
	}

	//a removed test paired with several parameterized tests leaves a target when another target is closer to it on both sides: it keeps every method call of the removed test
	//the target keeps, it adds no method call the target does not add, and it is closer on one side, i.e., greaterThan() calling constraint.greaterThan(100) and isTrue()
	//leaves invalidLessThan(int value) calling lessThan instead of greaterThan for invalidGreaterThan(int value), while it stays with validGreaterThan(int value) (yavi 44199198),
	//and testBasicMovement() stays with testBasicMove(...), although testCollidingMoveBlock(...) also keeps the calls testBasicMove(...) loses, since it adds collision calls (litiengine 5c20ffa6);
	//a target with a value of the removed test in its rows is not left for a target without one;
	//the parameterized test with the name of the removed test always stays, and a test that is not parameterized is not a candidate next to a parameterized one
	private void keepTargetsWithClosestCalls(Set<UMLOperationBodyMapper> mappers) {
		//per removed test, the method calls of the removed test each target loses and the method calls each target adds
		Map<VariableDeclarationContainer, Map<UMLOperationBodyMapper, List<Set<String>>>> callDifferencesByRemovedTest = new LinkedHashMap<>();
		for(UMLOperationBodyMapper mapper : mappers) {
			if(!(mapper.getContainer2() instanceof UMLOperation operation2) || !operation2.hasParameterizedTestAnnotation()) {
				continue;
			}
			Set<String> calls1 = new HashSet<>();
			for(AbstractCall call : mapper.getContainer1().getAllOperationInvocations()) {
				calls1.add(call.getName());
			}
			Set<String> calls2 = new HashSet<>();
			for(AbstractCall call : mapper.getContainer2().getAllOperationInvocations()) {
				calls2.add(call.getName());
			}
			Set<String> lostCalls = new HashSet<>(calls1);
			lostCalls.removeAll(calls2);
			Set<String> addedCalls = new HashSet<>(calls2);
			addedCalls.removeAll(calls1);
			callDifferencesByRemovedTest.computeIfAbsent(mapper.getContainer1(), k -> new LinkedHashMap<>()).put(mapper, List.of(lostCalls, addedCalls));
		}
		for(Map.Entry<VariableDeclarationContainer, Map<UMLOperationBodyMapper, List<Set<String>>>> removedTest : callDifferencesByRemovedTest.entrySet()) {
			Map<UMLOperationBodyMapper, List<Set<String>>> differences = removedTest.getValue();
			mappers.removeIf(mapper -> mapper.getContainer1().equals(removedTest.getKey()) && !mapper.getContainer1().getName().equals(mapper.getContainer2().getName()) &&
					(!differences.containsKey(mapper) || differences.entrySet().stream().anyMatch(other -> closerOnBothSides(other.getValue(), differences.get(mapper)) &&
							(!matchesValueOfTarget(mapper) || matchesValueOfTarget(other.getKey())))));
		}
	}

	//the removed test has a value of the rows of the parameterized test, i.e., 123 in def comp [] { 123 } and #[case::int("123")] (nushell b2637148)
	boolean matchesValueOfTarget(UMLOperationBodyMapper mapper) {
		List<List<String>> parameterValues = getParameterValues(mapper.getOperation2());
		List<String> parameterNames = mapper.getOperation2().getParameterNameList();
		return !matchParamsWithReplacements(parameterValues, parameterNames, mapper.getReplacements(), mapper, getOriginalClass()).isEmpty() ||
				!matchParamsWithRemovedStatements(parameterValues, parameterNames, mapper.getNonMappedLeavesT1()).isEmpty();
	}

	private static boolean closerOnBothSides(List<Set<String>> differences, List<Set<String>> otherDifferences) {
		Set<String> lostCalls = differences.get(0), addedCalls = differences.get(1);
		Set<String> otherLostCalls = otherDifferences.get(0), otherAddedCalls = otherDifferences.get(1);
		return otherLostCalls.containsAll(lostCalls) && otherAddedCalls.containsAll(addedCalls) &&
				(otherLostCalls.size() > lostCalls.size() || otherAddedCalls.size() > addedCalls.size());
	}

	private void checkForParameterizedTest(List<UMLOperation> removedOperations, List<UMLOperation> addedOperations,
			UMLOperation addedOperation, TreeSet<UMLOperationBodyMapper> mapperSet,
			boolean firstMapperWithIdenticalMethodName, List<List<String>> parameterValues,
			Consumer<UMLOperationBodyMapper> removedOperationHandler,
			Runnable addedOperationHandler)
			throws RefactoringMinerTimedOutException {
		//the number of candidates before the pruning tells whether the removed test had a single candidate
		int candidates = mapperSet.size();
		mapperSet = new TreeSet<>(mapperSet);
		keepTargetsWithClosestCalls(mapperSet);
		Set<UMLOperationBodyMapper> filteredMapperSet = new LinkedHashSet<UMLOperationBodyMapper>();
		int mappersWithIdenticalRightSide = 0;
		for(UMLOperationBodyMapper mapper : mapperSet) {
			if(mapper.equalMappedFragmentsT2(mapperSet.first())) {
				mappersWithIdenticalRightSide++;
			}
		}
		List<String> parameterNames = addedOperation.getParameterNameList();
		int overallMaxMatchingTestParameters = -1;
		Map<Integer, Integer> overallMatchingTestParameters = new LinkedHashMap<Integer, Integer>();
		boolean internalParameterizeTest = false;
		Set<String> commonTokensInName = null;
		//the best mapper, if the name of its removed test is contained in the name of the parameterized test, i.e., test2() -> testEdt(ArgumentsAccessor) with 2 replacements (mdclasses c8025cb5),
		//which is accepted along with the next mapper having the same common name tokens, i.e., test() -> testEdt(ArgumentsAccessor) with 9 replacements,
		//unless the parameterized test already has a removed test, i.e., test() -> testDesigner(ArgumentsAccessor), which is not a target of test2()
		UMLOperationBodyMapper bestMapperWithContainedName = null;
		//the value rows best matched by the removed test with the name of the parameterized test, which a removed test with another name must extend to be merged into it
		Set<Integer> rowsOfIdenticalNameTest = null;
		VariableDeclarationContainer identicalNameTest = null;
		for(UMLOperationBodyMapper mapper : mapperSet) {
			if(mapper.getContainer1().getName().equals(mapper.getContainer2().getName())) {
				identicalNameTest = mapper.getContainer2();
				Map<Integer, Integer> rows = matchParamsWithReplacements(parameterValues, parameterNames, mapper.getReplacements(), mapper, getOriginalClass());
				rowsOfIdenticalNameTest = bestMatchingRows(rows.isEmpty() ? matchParamsWithRemovedStatements(parameterValues, parameterNames, mapper.getNonMappedLeavesT1()) : rows);
				break;
			}
		}
		for(UMLOperationBodyMapper mapper : mapperSet) {
			//a removed test that still exists as a test with its own name became that test, not a test merged into a parameterized test with another name,
			//i.e., testReadCharArray() is parameterized as testReadCharArray(Class<Throwable> clazz), not merged into testReady(Class<Throwable> clazz),
			//while the removed testTestFileRelativePath_1() is merged into testTestFileRelativePath(String s), and the test quants() into quantsNearBlack(int yCode)
			//next to the helper quants(String name, int yCode)
			if(!mapper.getContainer1().getName().equals(mapper.getContainer2().getName()) && testStillExistsWithItsName(mapper.getContainer1(), mapper.getContainer2())) {
				continue;
			}
			Set<String> commonTokens = new LinkedHashSet<>();
			String[] tokens1 = LeafType.splitCamelCase(mapper.getContainer1().getName());
			String[] tokens2 = LeafType.splitCamelCase(mapper.getContainer2().getName());
			if(tokens1.length >= 1 && tokens2.length >= 1 && tokens1[0].contains("_") && tokens2[0].contains("_")) {
				tokens1 = mapper.getContainer1().getName().split("_");
				tokens2 = mapper.getContainer2().getName().split("_");
			}
			boolean commonTokenCheck = false;
			for(String token1 : tokens1) {
				for(String token2 : tokens2) {
					//case-insensitive startsWith, since testOneArgument splits into One, while oneArgument splits into one
					if(token1.regionMatches(true, 0, token2, 0, token2.length())) {
						commonTokens.add(token2);
					}
				}
			}
			if(commonTokensInName == null) {
				commonTokensInName = commonTokens;
				if(Arrays.equals(tokens1, tokens2) || Arrays.equals(commonTokens.toArray(), tokens2) || mappersWithIdenticalRightSide == mapperSet.size() || (tokens1.length == tokens2.length && tokens1.length == commonTokens.size()+1)) {
					commonTokenCheck = true;
				}
				else if(commonTokens.size() == tokens1.length && !parameterizedTestReported(mapper.getOperation2())) {
					bestMapperWithContainedName = mapper;
				}
			}
			else if(commonTokens.size() > commonTokensInName.size()) {
				if(commonTokens.containsAll(commonTokensInName)) {
					commonTokenCheck = true;
				}
				else {
					commonTokensInName = commonTokens;
					filteredMapperSet.clear();
				}
			}
			else if(commonTokensInName.equals(commonTokens)) {
				commonTokenCheck = true;
				if(bestMapperWithContainedName != null && !filteredMapperSet.contains(bestMapperWithContainedName)) {
					List<UMLOperationBodyMapper> acceptedMappers = new ArrayList<UMLOperationBodyMapper>(filteredMapperSet);
					filteredMapperSet.clear();
					filteredMapperSet.add(bestMapperWithContainedName);
					filteredMapperSet.addAll(acceptedMappers);
				}
			}
			if(mapper.getInternalParameterizeTestMultiMappings().size() > 0) {
				internalParameterizeTest = true;
			}
			Map<Integer, Integer> matchingTestParameters = matchParamsWithReplacements(parameterValues, parameterNames, mapper.getReplacements(), mapper, getOriginalClass());
			if (matchingTestParameters.isEmpty()) {
				matchingTestParameters = matchParamsWithRemovedStatements(parameterValues, parameterNames, mapper.getNonMappedLeavesT1());
			}
			//a removed test with another name merged into the parameterized test contributes a value row of its own,
			//i.e., testAppendCharSequence() and the deleted testHashCode() throw the IOException of the only row matched by testAppendChar() and testClose() in their parameterized tests,
			//while the theory testParamShadow(Tuple<String,String> cmd, boolean shadow) split into testParamShadow(cmd) and testParamNoShadow(cmd) is paired with both
			if(rowsOfIdenticalNameTest != null && mapper.getContainer2().equals(identicalNameTest) && !mapper.getContainer1().getName().equals(mapper.getContainer2().getName()) &&
					rowsOfIdenticalNameTest.containsAll(bestMatchingRows(matchingTestParameters))) {
				continue;
			}
			int max = matchingTestParameters.isEmpty() ? 0 : Collections.max(matchingTestParameters.values());
			if(max >= 1 && (overallMaxMatchingTestParameters == -1 || max >= overallMaxMatchingTestParameters)) {
				if(max > overallMaxMatchingTestParameters) {
					overallMaxMatchingTestParameters = max;
				}
				int exactMatchCount = 0;
				for(Map.Entry<Integer, Integer> entry  : matchingTestParameters.entrySet()) {
					if(overallMatchingTestParameters.containsKey(entry.getKey()) &&
							overallMatchingTestParameters.get(entry.getKey()).equals(entry.getValue())) {
						exactMatchCount++;
					}
				}
				boolean containsAll = exactMatchCount == matchingTestParameters.size() && exactMatchCount > 0;
				int sizeBefore = overallMatchingTestParameters.size();
				overallMatchingTestParameters.putAll(matchingTestParameters);
				if(internalParameterizeTest) {
					if(overallMatchingTestParameters.size() > sizeBefore) {
						filteredMapperSet.add(mapper);
					}
					else if(overallMatchingTestParameters.size() == sizeBefore && !containsAll) {
						filteredMapperSet.add(mapper);
					}
				}
				else {
					filteredMapperSet.add(mapper);
				}
			}
			else if(commonTokenCheck) {
				filteredMapperSet.add(mapper);
			}
			else if(mapper.getContainer1().getName().equals(mapper.getContainer2().getName())) {
				filteredMapperSet.add(mapper);
			}
		}
		//cluster mappers based on number of mappings and number of total replacements
		Set<UMLOperationBodyMapper> filteredMapperSet2 = new LinkedHashSet<UMLOperationBodyMapper>();
		int maxMappings = -1;
		int minReplacements = Integer.MAX_VALUE;
		for(UMLOperationBodyMapper mapper : filteredMapperSet) {
			boolean addedOpetationWithTheSameName = false;
			for(UMLOperation addedOperation2 : addedOperations) {
				if(!mapper.getContainer2().equals(addedOperation2) && mapper.getContainer1().getName().equals(addedOperation2.getName())) {
					addedOpetationWithTheSameName = true;
					break;
				}
			}
			int mappings = mapper.countMappingsForInternalParameterizedTest();
			if(mappings > maxMappings) {
				maxMappings = mappings;
			}
			int replacements = mapper.countReplacementsForInternalParameterizedTest();
			if(replacements < minReplacements) {
				minReplacements = replacements;
			}
			boolean skip = firstMapperWithIdenticalMethodName && !mapper.containsLeafExpressionMapping() && !mapper.getContainer1().getName().equals(mapper.getContainer2().getName());
			if(mappings == maxMappings && replacements == minReplacements && !skip) {
				filteredMapperSet2.add(mapper);
			}
			else if(mappings <= maxMappings && replacements == minReplacements && addedOperations.size() == 1) {
				filteredMapperSet2.add(mapper);
			}
			else if(mappings <= maxMappings && replacements >= minReplacements && mapper.getOperation1().getName().contains(mapper.getOperation2().getName()) && !addedOpetationWithTheSameName) {
				filteredMapperSet2.add(mapper);
			}
			else if(mappings == maxMappings && replacements <= 2*minReplacements && mapper.getOperation1().commonNameTokensExceptForOne(mapper.getOperation2())) {
				filteredMapperSet2.add(mapper);
			}
		}
		UMLOperation previouslyRemovedOperation = null;
		for(UMLOperationBodyMapper mapper : filteredMapperSet2) {
			//a private method is never a test of JUnit or TestNG, i.e., the helper prepareExistingServiceBindings() is not parameterized as testHandleApplicationEnv(...) (multiapps-controller 3f729b51),
			//unlike the private functions with a test attribute in Rust
			if(mapper.getOperation1().isLifecycleMethod() || mapper.getOperation2().isLifecycleMethod() || (mapper.getOperation1().getVisibility() == Visibility.PRIVATE && !mapper.getOperation1().isTest())) {
				continue;
			}
			//a removed test with parameters was already data-driven, i.e., the JUnit 4 theory testParamGradlines(Tuple<String,String> cmd, int gradlines) -> testParamGradlines(Tuple<String,String> cmd),
			//unlike a helper with parameters called by the removed tests, i.e., private reentrySubscriberRequestCountIsCorrect(boolean firstIsReentry)
			boolean migrated = alreadyDataDriven(mapper.getOperation1()) || (mapper.getOperation1().isTest() && !mapper.getOperation1().getParameterNameList().isEmpty() && !junit5Test(mapper.getOperation1()));
			ParameterizeTestRefactoring refactoring = new ParameterizeTestRefactoring(mapper, migrated);
			refactorings.add(refactoring);
			mapper.computeRefactoringsWithinBody();
			refactorings.addAll(mapper.getRefactoringsAfterPostProcessing());
			detectDataProviderRowLinks(mapper, refactoring, addedOperation, parameterValues, parameterNames);
			if(!mapper.getOperation1().equals(previouslyRemovedOperation)) {
				removedOperationHandler.accept(mapper);
				previouslyRemovedOperation = mapper.getOperation1();
			}
			//check for JUnit migration from @Parameterized.Parameters to @ParameterizedTest
			mapDataProviderValues(refactoring, addedOperation, removedOperations);
			if(candidates == 1 || (firstMapperWithIdenticalMethodName && filteredMapperSet2.size() == 1)) {
				this.addOperationBodyMapper(mapper);
			}
		}
		//the parameterized test is taken only when it is paired, since another removed test may become it, i.e., testValueTargetValueToUpValueConversion() is not paired with
		//the first parameterized test testKeyConversion() was compared with, but with testValueTargetValueToUpValueConversion(String key, String value) (beacon-chain-java 9a4aac2a)
		if((overallMaxMatchingTestParameters > -1 || candidates == 1 || (firstMapperWithIdenticalMethodName && filteredMapperSet2.size() == 1)) &&
				filteredMapperSet2.stream().anyMatch(mapper -> mapper.getContainer2().equals(addedOperation))) {
			addedOperationHandler.run();
		}
	}

	//a JUnit 4 test under the Parameterized runner, declared on its class or on a superclass, already runs once per parameter set,
	//i.e., @RunWith(Parameterized.class) class UserTypeWithTimeZoneTest with the parameters injected through its constructor or @Parameter fields,
	//or a class declaring a static @Parameters provider of the Parameterized runner or of a runner extending it, i.e., abstract class BaseContentCodingTest with the runner on its subclasses,
	//@Parameterized.Parameters, @Parameters with @RunWith(ParallelParameterized.class) or @CustomParameterizedRunner.Parameters with @RunWith(CustomParameterizedRunner.class),
	//or a JUnit 4 test class with a constructor taking parameters, since the default runner needs a constructor without parameters, i.e., the runner on a superclass
	//the commit did not change, as class BayeuxClientTest extends AbstractClientServerTest { public BayeuxClientTest(Transport transport) },
	//or a class declaring a JUnit 4 rule re-running every test once per value, i.e., @Rule CoordinateSystem2DTestRule replaced with @ParameterizedTest @EnumSource(CoordinateSystem2D.class),
	//so its port to a JUnit 5 @ParameterizedTest migrates the parameterized test instead of introducing one
	private boolean alreadyDataDriven(UMLOperation operation) {
		return alreadyDataDriven(operation, modelDiff, originalClass);
	}

	//the model diff, or the original class when there is no model diff, resolves the class of the test
	private static boolean alreadyDataDriven(UMLOperation operation, UMLModelDiff modelDiff, UMLAbstractClass originalClass) {
		UMLAbstractClass umlClass = modelDiff != null ? modelDiff.findClassInParentModel(operation.getClassName()) : null;
		if(umlClass == null && originalClass != null && originalClass.getName().equals(operation.getClassName())) {
			umlClass = originalClass;
		}
		//the constructor of an abstract base test may take the values its subclasses pass with super(...), so only the class declaring the test is checked
		if(umlClass instanceof UMLClass testClass && !testClass.isAbstract() && testClass.imports("org.junit.Test") &&
				testClass.getOperations().stream().anyMatch(o -> o.isConstructor() && !o.getParameterNameList().isEmpty())) {
			return true;
		}
		Set<UMLAbstractClass> visited = new HashSet<UMLAbstractClass>();
		while(umlClass != null && visited.add(umlClass)) {
			for(UMLAnnotation annotation : umlClass.getAnnotations()) {
				if(annotation.isParameterizedRunner()) {
					return true;
				}
			}
			//an abstract base test with the @Parameters provider, while the runner is declared on its subclasses
			for(UMLOperation provider : umlClass.getOperations()) {
				for(UMLAnnotation annotation : provider.getAnnotations()) {
					String name = annotation.getTypeName();
					//a static provider, unlike the @Parameters of a JUnitParams or TestNG test method
					if(name.equals("Parameterized.Parameters") || name.endsWith(".Parameterized.Parameters") ||
							(provider.isStatic() && (name.equals("Parameters") || name.endsWith(".Parameters")))) {
						return true;
					}
				}
			}
			if(modelDiff != null && rerunsTestsWithRule(umlClass, modelDiff)) {
				return true;
			}
			UMLType superclass = umlClass.getSuperclass();
			umlClass = superclass != null && modelDiff != null ? modelDiff.findClassInParentModel(superclass.getClassType()) : null;
		}
		//an abstract base test with the parameters injected through its constructor, while the runner is declared on its subclasses,
		//i.e., abstract class ExpressionTest extended by @RunWith(Parameterized.class) class AdditionExpressionTest
		UMLAbstractClass testClass = modelDiff != null ? modelDiff.findClassInParentModel(operation.getClassName()) : originalClass;
		if(testClass != null && modelDiff != null) {
			for(UMLClass subclass : modelDiff.getParentModel().getClassList()) {
				UMLType superclass = subclass.getSuperclass();
				if(superclass != null && superclass.getClassType().equals(testClass.getNonQualifiedName()) &&
						subclass.getAnnotations().stream().anyMatch(UMLAnnotation::isParameterizedRunner)) {
					return true;
				}
			}
		}
		return false;
	}

	//a JUnit 5 @Test cannot receive test data: its parameters are resolved by extensions, i.e., @TempDir Path tempDir or VertxTestContext testContext,
	//unlike the parameters of a JUnit 4 theory or of a test run by JUnitParams or junit-dataprovider
	private boolean junit5Test(UMLOperation operation) {
		return junit5Test(operation, modelDiff, originalClass);
	}

	private static boolean junit5Test(UMLOperation operation, UMLModelDiff modelDiff, UMLAbstractClass originalClass) {
		for(UMLAnnotation annotation : operation.getAnnotations()) {
			if(annotation.getTypeName().equals("org.junit.jupiter.api.Test")) {
				return true;
			}
		}
		UMLAbstractClass umlClass = modelDiff != null ? modelDiff.findClassInParentModel(operation.getClassName()) : null;
		if(umlClass == null && originalClass != null && originalClass.getName().equals(operation.getClassName())) {
			umlClass = originalClass;
		}
		return umlClass != null && umlClass.imports("org.junit.jupiter.api.Test");
	}

	//a @Rule or @ClassRule field whose rule class (in the old code) evaluates the wrapped statement in a loop, so the tests run once per value
	private static boolean rerunsTestsWithRule(UMLAbstractClass umlClass, UMLModelDiff modelDiff) {
		for(UMLAttribute attribute : umlClass.getAttributes()) {
			boolean rule = false;
			for(UMLAnnotation annotation : attribute.getAnnotations()) {
				String name = annotation.getTypeName();
				if(name.equals("Rule") || name.endsWith(".Rule") || name.equals("ClassRule") || name.endsWith(".ClassRule")) {
					rule = true;
					break;
				}
			}
			if(rule && attribute.getType() != null) {
				UMLAbstractClass ruleClass = modelDiff.findClassInParentModel(attribute.getType().getClassType());
				if(ruleClass != null) {
					for(UMLOperation operation : ruleClass.getOperations()) {
						if(operation.evaluatesInLoop()) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	//resolves the JUnit4 @Parameters DataProvider and JUnit5 @MethodSource DataProvider methods for
	//a migrated parameterized test, and maps their literal values onto the ParameterizeTestRefactoring.
	private void mapDataProviderValues(ParameterizeTestRefactoring refactoring, UMLOperation addedOperation, List<UMLOperation> removedOperations) throws RefactoringMinerTimedOutException {
		ParameterizeTestRefactoring.DataProviderOverride resolved = resolveDataProviderMapping(addedOperation, removedOperations);
		if(resolved == null) {
			return;
		}
		refactoring.setDataProvider(resolved.getDataProviderBefore(), resolved.getDataProviderAfter());
		for(LeafMapping leafMapping : resolved.getData()) {
			refactoring.addDataMapping(leafMapping);
		}
	}

	public ParameterizeTestRefactoring.DataProviderOverride resolveDataProviderMapping(UMLOperation addedOperation, List<UMLOperation> removedOperations) throws RefactoringMinerTimedOutException {
		UMLOperation junit5DataProvider = null;
		if(addedOperation.hasMethodSourceAnnotation()) {
			Optional<UMLAnnotation> maybeAnnotation = addedOperation.getMethodSourceAnnotation();
			if(maybeAnnotation.isPresent()) {
				SourceAnnotation sourceAnnotation = generateSourceAnnotation(maybeAnnotation.get(), addedOperation);
				if(sourceAnnotation instanceof MethodSourceAnnotation methodSourceAnnotation) {
					junit5DataProvider = methodSourceAnnotation.getResolvedProviderMethod();
					if(junit5DataProvider == null) {
						return null;
					}
				}
			}
		}
		else {
			junit5DataProvider = addedOperation;
		}
		//look provider method up through operationBodyMapperList and only fall back to removedOperations
		//if no such pairing exists yet
		UMLOperation junit4DataProvider = null;
		for(UMLOperationBodyMapper mapper : this.operationBodyMapperList) {
			//the mappers of initializers and attributes have no operations
			if(mapper.getOperation1() != null && mapper.getOperation1().hasParametersAnnotation()) {
				junit4DataProvider = mapper.getOperation1();
				break;
			}
		}
		if(junit4DataProvider == null) {
			for(UMLOperation removed : removedOperations) {
				if(removed.hasParametersAnnotation()) {
					junit4DataProvider = removed;
					break;
				}
			}
		}
		if(junit4DataProvider == null) {
			return null;
		}

		List<List<LeafExpression>> junit4Rows = null;
		OperationBody body = junit4DataProvider.getBody();
		if(body != null) {
			List<ObjectCreation> arrayCreations = new ArrayList<ObjectCreation>();
			for(AbstractCall creation : body.getAllCreations()) {
				if(creation instanceof ObjectCreation && ((ObjectCreation)creation).isArray()) {
					arrayCreations.add((ObjectCreation)creation);
				}
			}
			for(ObjectCreation creation : arrayCreations) {
				boolean nestedInAnotherArrayCreation = arrayCreations.stream().anyMatch(other -> other != creation && other.getLocationInfo().subsumes(creation.getLocationInfo()));
				if(!nestedInAnotherArrayCreation) {
					if(junit4Rows == null) {
						junit4Rows = new ArrayList<List<LeafExpression>>();
					}
					junit4Rows.addAll(creation.getArrayInitializerRows());
				}
			}
		}
		if(junit4Rows == null) {
			junit4Rows = getParameterValuesAsLeafExpressions(junit4DataProvider);
		}
		if(junit4Rows.size() == 1 && junit4Rows.get(0).size() > 1 && hasParameterFieldAnnotation(getOriginalClass())) {
			List<LeafExpression> flattened = junit4Rows.get(0);
			List<List<LeafExpression>> resplit = new ArrayList<List<LeafExpression>>();
			for(LeafExpression element : flattened) {
				resplit.add(Collections.singletonList(element));
			}
			junit4Rows = resplit;
		}
		List<List<LeafExpression>> junit5Rows = getParameterValuesAsLeafExpressions(addedOperation);
		if(junit5Rows.isEmpty()) {
			//Optimize when there is no embedded data to align against
			return null;
		}

		UMLOperationBodyMapper dataProviderMapper = new UMLOperationBodyMapper(junit4DataProvider, junit5DataProvider, this);

		List<LeafMapping> data = new ArrayList<LeafMapping>();
		//match literals row-by-row (each row is one test case) rather than through one global value pool
		for(int[] rowPair : alignDataProviderRows(junit4Rows, junit5Rows)) {
			List<LeafExpression> row1 = junit4Rows.get(rowPair[0]);
			List<LeafExpression> row2 = junit5Rows.get(rowPair[1]);
			Map<String, List<LeafExpression>> row1ByValue = new LinkedHashMap<String, List<LeafExpression>>();
			for(LeafExpression literal : row1) {
				row1ByValue.computeIfAbsent(literal.getString(), key -> new ArrayList<LeafExpression>()).add(literal);
			}
			for(LeafExpression expression2 : row2) {
				List<LeafExpression> matches = row1ByValue.get(expression2.getString());
				if(matches != null && !matches.isEmpty()) {
					LeafExpression expression1 = matches.remove(0);
					LeafMapping leafMapping = new LeafMapping(expression1, expression2, junit4DataProvider, addedOperation);
					dataProviderMapper.addMapping(leafMapping);
					data.add(leafMapping);
				}
			}
		}
		return new ParameterizeTestRefactoring.DataProviderOverride(junit4DataProvider, junit5DataProvider, data, dataProviderMapper);
	}

	private List<int[]> alignDataProviderRows(List<List<LeafExpression>> rows1, List<List<LeafExpression>> rows2) {
		List<String> signatures1 = new ArrayList<String>();
		for(List<LeafExpression> row : rows1) {
			signatures1.add(rowSignature(row));
		}
		List<String> signatures2 = new ArrayList<String>();
		for(List<LeafExpression> row : rows2) {
			signatures2.add(rowSignature(row));
		}
		List<int[]> pairs = new ArrayList<int[]>();
		Patch<String> patch = DiffUtils.diff(signatures1, signatures2);
		int i = 0, j = 0;
		for(AbstractDelta<String> delta : patch.getDeltas()) {
			while(i < delta.getSource().getPosition()) {
				pairs.add(new int[]{i, j});
				i++; j++;
			}
			int sourceSize = delta.getSource().size();
			int targetSize = delta.getTarget().size();
			if(sourceSize == targetSize) {
				for(int k = 0; k < sourceSize; k++) {
					pairs.add(new int[]{i + k, j + k});
				}
			}
			i += sourceSize;
			j += targetSize;
		}
		while(i < rows1.size() && j < rows2.size()) {
			pairs.add(new int[]{i, j});
			i++; j++;
		}
		return pairs;
	}

	private static String rowSignature(List<LeafExpression> row) {
		StringBuilder sb = new StringBuilder();
		for(LeafExpression literal : row) {
			sb.append(literal.getString()).append('\u0001');
		}
		return sb.toString();
	}

	private void processNestedTypeDeclarationStatements(UMLOperation removedOperation, UMLOperation addedOperation) {
		if(modelDiff != null) {
			List<UMLClass> nestedRemovedTypeDeclarations = new ArrayList<>();
			for(UMLClass removedClass : modelDiff.getRemovedClasses()) {
				if(declaredIn(removedClass, removedOperation)) {
					nestedRemovedTypeDeclarations.add(removedClass);
				}
			}
			List<UMLClass> nestedAddedTypeDeclarations = new ArrayList<>();
			for(UMLClass addedClass : modelDiff.getAddedClasses()) {
				if(declaredIn(addedClass, addedOperation)) {
					nestedAddedTypeDeclarations.add(addedClass);
				}
			}
			List<UMLClassMoveDiff> possiblyIncorrect = new ArrayList<>();
			for(UMLClassMoveDiff moveDiff : modelDiff.getClassMoveDiffList()) {
				UMLClass removedClass = moveDiff.getOriginalClass();
				UMLClass addedClass = moveDiff.getNextClass();
				if(declaredIn(removedClass, removedOperation) && !declaredIn(addedClass, addedOperation)) {
					nestedRemovedTypeDeclarations.add(removedClass);
					possiblyIncorrect.add(moveDiff);
				}
				if(declaredIn(addedClass, addedOperation) && !declaredIn(removedClass, removedOperation)) {
					nestedAddedTypeDeclarations.add(addedClass);
					possiblyIncorrect.add(moveDiff);
				}
			}
			if(nestedRemovedTypeDeclarations.size() == nestedAddedTypeDeclarations.size()) {
				for(int i=0; i<nestedRemovedTypeDeclarations.size(); i++) {
					UMLClass removedClass = nestedRemovedTypeDeclarations.get(i);
					UMLClass addedClass = nestedAddedTypeDeclarations.get(i);
					if(removedClass.getNonQualifiedName().equals(addedClass.getNonQualifiedName())) {
						MatchResult matchResult = new UMLClassMatcher.Move().match(removedClass, addedClass);
						UMLClassMoveDiff newMoveDiff = new UMLClassMoveDiff(removedClass, addedClass, modelDiff, matchResult);
						for(UMLClassMoveDiff oldMoveDiff : possiblyIncorrect) {
							if(oldMoveDiff.getOriginalClass().equals(removedClass) || oldMoveDiff.getNextClass().equals(addedClass)) {
								modelDiff.getClassMoveDiffList().remove(oldMoveDiff);
							}
						}
						modelDiff.getClassMoveDiffList().add(newMoveDiff);
					}
				}
			}
		}
	}

	//a type declared in the operation, but not the class of the operation, i.e., the ES5 class TraversalContext whose location is its constructor
	//function TraversalContext(...) {...} is not declared in the constructor (issue #1266, babel beb5ccab lib/6to5/traversal/index.js)
	private static boolean declaredIn(UMLClass umlClass, UMLOperation operation) {
		return operation.getLocationInfo().subsumes(umlClass.getLocationInfo()) && !umlClass.getName().equals(operation.getClassName());
	}

	private boolean conflictWithExtractMethodCandidate(UMLOperationBodyMapper mapper) {
		for(UMLOperationBodyMapper candidate : extractMethodCandidates) {
			if(candidate.getContainer2().equals(mapper.getContainer2())) {
				return true;
			}
		}
		return false;
	}

	//another removed operation whose name and body contain those of the added operation, or are contained in them, competes for it,
	//i.e., SetGlobal() -> SetGlobalTargetValue() with the same body and a null guard added, against IncrementGlobal() (Zinnia.Unity cea6537b)
	private void betterMatchForAddedOperation(TreeSet<UMLOperationBodyMapper> mapperSet, UMLOperationBodyMapper mapper) throws RefactoringMinerTimedOutException {
		if(mapper != null) {
			String name1 = mapper.getContainer1().getName().toLowerCase();
			String name2 = mapper.getContainer2().getName().toLowerCase();
			if(name1.contains(name2) || name2.contains(name1)) {
				return;
			}
			List<String> representation2 = mapper.getContainer2().stringRepresentation();
			for(UMLOperation removedOperation : removedOperations) {
				if(!removedOperation.equals(mapper.getContainer1())) {
					String removedName = removedOperation.getName().toLowerCase();
					List<String> representation1 = removedOperation.stringRepresentation();
					if((removedName.contains(name2) && representation1.containsAll(representation2)) ||
							(name2.contains(removedName) && representation2.containsAll(representation1))) {
						UMLOperationBodyMapper newMapper = new UMLOperationBodyMapper(removedOperation, mapper.getOperation2(), this);
						mapperSet.add(newMapper);
					}
				}
			}
		}
	}

	private boolean potentialExtractFixture(UMLOperationBodyMapper mapper) {
		if(mapper.getContainer2().hasTearDownAnnotation() || mapper.getContainer2().hasSetUpAnnotation()) {
			if(!mapper.getContainer1().hasTearDownAnnotation() && !mapper.getContainer1().hasSetUpAnnotation()) {
				for(UMLOperationBodyMapper bodyMapper : operationBodyMapperList) {
					for(AbstractCall call : bodyMapper.getContainer1().getAllOperationInvocations()) {
						if(call.matchesOperation(mapper.getContainer1(), bodyMapper.getContainer1(), this, modelDiff)) {
							if(isPartOfMethodInlined(bodyMapper.getContainer1(), bodyMapper.getContainer2())) {
								return true;
							}
						}
					}
				}
			}
		}
		return false;
	}

	private boolean modelDiffContainsConflictingMoveOperationRefactoring(UMLOperationBodyMapper mapper) {
		if(modelDiff != null) {
			MoveOperationRefactoring move = modelDiff.anotherMoveRefactoringWithTheSameRemovedOperation(mapper);
			if(move == null)
				return false;
			//a move between the classes of this class diff was found before the classes were matched, without the renames of the calls in this class diff,
			//so the mapper renaming the calls more consistently with them wins, i.e., reachableInstance(x) -> notLeaking(x) as in the other test methods
			if(move.getOriginalOperation().getClassName().equals(getOriginalClassName()) && move.getMovedOperation().getClassName().equals(getNextClassName()) &&
					consistentMethodInvocationRenames != null &&
					mapper.consistentCallRenames(consistentMethodInvocationRenames) > move.getBodyMapper().consistentCallRenames(consistentMethodInvocationRenames))
				return false;
			return true;
		}
		return false;
	}

	//a removed operation renamed in its class is left to the move detection, when another class gains an operation with its name, which no other class of the
	//next model gains, and that operation keeps more of its statements, i.e., HandleSrErrors moved from UnifiedLibManager to SRanipalTrackingInterface keeping its
	//FOXIP_SO loop, not renamed to the new FindAndInitRuntimes of UnifiedLibManager, which only shares its logging (VRCFaceTracking 1cc6dae2)
	protected boolean movedKeepingUniqueName(UMLOperationBodyMapper mapper) throws RefactoringMinerTimedOutException {
		if(modelDiff == null || mapper.getOperation1() == null || mapper.getOperation2() == null) {
			return false;
		}
		UMLOperation removedOperation = mapper.getOperation1();
		if(removedOperation.getName().equals(mapper.getOperation2().getName()) || removedOperation.isConstructor()) {
			return false;
		}
		if(operationWithUniqueNameInAnotherClass(removedOperation.getName(), modelDiff.getParentModel(), null, modelDiff.getChildModel()) != removedOperation) {
			return false;
		}
		UMLOperation target = operationWithUniqueNameInAnotherClass(removedOperation.getName(), modelDiff.getChildModel(), getNextClassName(), modelDiff.getParentModel());
		return target != null && new UMLOperationBodyMapper(removedOperation, target, this).exactMatches() > mapper.exactMatches();
	}

	//the single operation with the given name in a class of the model other than the excluded class (if any), whose class in the other model has no operation with this name
	private static UMLOperation operationWithUniqueNameInAnotherClass(String name, UMLModel model, String excludedClassName, UMLModel otherModel) {
		UMLOperation found = null;
		for(UMLClass umlClass : model.getClassList()) {
			if(umlClass.getName().equals(excludedClassName)) {
				continue;
			}
			for(UMLOperation operation : umlClass.getOperations()) {
				if(operation.getName().equals(name)) {
					if(otherModel.getClassList().stream().anyMatch(c -> c.getName().equals(umlClass.getName()) && c.getOperations().stream().anyMatch(o -> o.getName().equals(name)))) {
						continue;
					}
					if(found != null) {
						return null;
					}
					found = operation;
				}
			}
		}
		return found;
	}

	private boolean isPerfectMapper(UMLOperationBodyMapper mapper) {
		int nonMappedLeavesT1 = mapper.getNonMappedLeavesT1().size();
		int nonMappedLeavesT2 = mapper.getNonMappedLeavesT2().size();
		int nonMappedInnerNodesT1 = mapper.getNonMappedInnerNodesT1().size();
		int nonMappedInnerNodesT2 = mapper.getNonMappedInnerNodesT2().size();
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(mapping.isIdenticalWithInlinedVariable() || mapping.isIdenticalWithExtractedVariable()) {
				for(Refactoring r : mapping.getRefactorings()) {
					if(r instanceof InlineVariableRefactoring) {
						InlineVariableRefactoring inline = (InlineVariableRefactoring)r;
						for(AbstractCodeFragment fragment : mapper.getNonMappedLeavesT1()) {
							if(fragment.getLocationInfo().subsumes(inline.getVariableDeclaration().getLocationInfo())) {
								nonMappedLeavesT1--;
								break;
							}
						}
					}
					if(r instanceof ExtractVariableRefactoring) {
						ExtractVariableRefactoring extract = (ExtractVariableRefactoring)r;
						for(AbstractCodeFragment fragment : mapper.getNonMappedLeavesT2()) {
							if(fragment.getLocationInfo().subsumes(extract.getVariableDeclaration().getLocationInfo())) {
								nonMappedLeavesT2--;
								break;
							}
						}
					}
				}
			}
		}
		return mapper.getMappings().size() > 0 && nonMappedLeavesT1 <= 0 && nonMappedLeavesT2 <= 0 && nonMappedInnerNodesT1 == 0 && nonMappedInnerNodesT2 == 0;
	}

	public List<List<LeafExpression>> getParameterValuesAsLeafExpressions(UMLOperation addedOperation) {
		List<List<LeafExpression>> parameterValues = new ArrayList<>();
		for(UMLAnnotation annotation : addedOperation.getAnnotations()) {
			try {
				SourceAnnotation sourceAnnotation = generateSourceAnnotation(annotation, addedOperation);
				List<List<LeafExpression>> testParameters = sourceAnnotation.getTestParameterLeafExpressions();
				parameterValues.addAll(testParameters);
			} catch (IllegalArgumentException ignored) {/* Do nothing */}
		}
		return parameterValues;
	}

	//a removed test split into tests that each fix one value of a parameter none of them declares, i.e., the theory testParamShadow(Tuple<String,String> cmd, boolean shadow)
	//split into testParamShadow(cmd) with "[shadow =true]" and testParamNoShadow(cmd) with "[shadow = false]", while copies of a test keep the same values
	private static boolean splitBySpecializedParameter(UMLOperation removedOperation, Set<UMLOperationBodyMapper> mapperSet) {
		if(mapperSet.size() < 2 || !removedOperation.isTest()) {
			return false;
		}
		for(String parameterName : removedOperation.getParameterNameList()) {
			Set<List<String>> specializations = new LinkedHashSet<>();
			for(UMLOperationBodyMapper mapper : mapperSet) {
				if(!(mapper.getContainer2() instanceof UMLOperation operation2) || (!operation2.isTest() && !operation2.hasParameterizedTestAnnotation()) ||
						operation2.getParameterNameList().contains(parameterName)) {
					break;
				}
				List<String> specialization = new ArrayList<>();
				for(AbstractCodeMapping mapping : mapper.getMappings()) {
					if(usesVariable(mapping.getFragment1(), parameterName) && !usesVariable(mapping.getFragment2(), parameterName)) {
						specialization.add(mapping.getFragment2().getString());
					}
				}
				if(specialization.isEmpty()) {
					break;
				}
				specializations.add(specialization);
			}
			if(specializations.size() == mapperSet.size()) {
				return true;
			}
		}
		return false;
	}

	private static boolean usesVariable(AbstractCodeFragment fragment, String variableName) {
		return fragment.getVariables().stream().anyMatch(v -> v.getString().equals(variableName));
	}

	//the rows with the most values found in a removed test, as values shared by all rows, i.e., the folder name of each @CsvSource row, match every row
	private static Set<Integer> bestMatchingRows(Map<Integer, Integer> matchingTestParameters) {
		int max = matchingTestParameters.isEmpty() ? 0 : Collections.max(matchingTestParameters.values());
		Set<Integer> rows = new LinkedHashSet<>();
		for(Map.Entry<Integer, Integer> entry : matchingTestParameters.entrySet()) {
			if(entry.getValue() == max) {
				rows.add(entry.getKey());
			}
		}
		return rows;
	}

	//the pair of tests with the same name, when the removed test became a test parameterized with values that cannot be read, or null,
	//as without the values only the identity of the test tells which removed test was parameterized, i.e., testAppendChar() -> testAppendChar(Class<Exception> clazz),
	//but not testAppendCharSequence() -> testAppendChar(Class<Exception> clazz)
	private UMLOperationBodyMapper parameterizedWithUnreadableValues(TreeSet<UMLOperationBodyMapper> mapperSet) {
		for(UMLOperationBodyMapper mapper : mapperSet) {
			UMLOperation removedOperation = mapper.getOperation1();
			UMLOperation addedOperation = mapper.getOperation2();
			if(removedOperation != null && addedOperation != null && removedOperation.getName().equals(addedOperation.getName()) &&
					parameterizedWithUnreadableValues(removedOperation, addedOperation)) {
				return mapper;
			}
		}
		return null;
	}


	//a removed test calling a helper with the values of each case, when the helper became the parameterized test and the calls the rows of its provider,
	//i.e., All() { this.All(Linq.singleton(0), isEvenFunc, true); ... } with the helper All(source, predicate, expected) -> @ParameterizedTest @MethodSource("All_TestData") All(source, predicate, expected),
	//where All_TestData() { argsList.add(Linq.singleton(0), isEvenFunc, true); ... }, so the statements of the removed test are mapped to the provider, not to the parameterized test mapped from the helper
	//the tests parameterized through the helper of a mapper, computed once per mapper, as the refactorings of a mapper can be derived more than once
	public List<ParameterizeTestRefactoring> testsParameterizedThroughHelper(UMLOperationBodyMapper helperMapper) throws RefactoringMinerTimedOutException {
		List<ParameterizeTestRefactoring> found = testsParameterizedThroughHelper.get(helperMapper);
		if(found == null) {
			found = findTestsParameterizedThroughHelper(helperMapper);
			testsParameterizedThroughHelper.put(helperMapper, found);
		}
		return found;
	}

	private List<ParameterizeTestRefactoring> findTestsParameterizedThroughHelper(UMLOperationBodyMapper helperMapper) throws RefactoringMinerTimedOutException {
		List<ParameterizeTestRefactoring> found = new ArrayList<>();
		UMLOperation helper = helperMapper.getOperation1();
		UMLOperation parameterizedTest = helperMapper.getOperation2();
		if(helper == null || parameterizedTest == null || !parameterizedTest.hasParameterizedTestAnnotation() ||
				helper.isTest() || helper.hasParameterizedTestAnnotation() || parameterizedTest.getParameterNameList().isEmpty()) {
			return found;
		}
		List<UMLOperation> parameterizedTests = new ArrayList<>();
		List<List<String>> rows = null;
		for(UMLOperation removedOperation : removedOperations) {
			if(!removedOperation.isTest() || !removedOperation.getParameterNameList().isEmpty()) {
				continue;
			}
			List<AbstractCall> helperCalls = new ArrayList<>();
			for(AbstractCall call : removedOperation.getAllOperationInvocations()) {
				if(call.matchesOperation(helper, removedOperation, this, modelDiff)) {
					helperCalls.add(call);
				}
			}
			if(helperCalls.isEmpty()) {
				continue;
			}
			if(rows == null) {
				rows = getParameterValues(parameterizedTest);
			}
			UMLOperation provider = providerOf(parameterizedTest);
			//the removed test iterated the provider itself, i.e., for(Object[] data : TestData()) this.Any((IEnumerable<Integer>) data[0], (boolean) data[1])
			boolean iteratesProvider = provider != null && removedOperation.getAllOperationInvocations().stream().anyMatch(call -> call.getName().equals(provider.getName()));
			if(!iteratesProvider && !rows.isEmpty() && !callsWithRowValues(helperCalls, rows, removedOperation, originalClass)) {
				continue;
			}
			UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(removedOperation, parameterizedTest, this);
			//the body of the parameterized test is mapped from the helper
			mapper.removeAllMappings(new LinkedHashSet<>(mapper.getMappings()));
			ParameterizeTestRefactoring refactoring = new ParameterizeTestRefactoring(mapper, alreadyDataDriven(removedOperation));
			if(provider != null && !iteratesProvider) {
				UMLOperationBodyMapper providerMapper = new UMLOperationBodyMapper(removedOperation, provider, this);
				//the provider merges the values of the removed tests calling their helpers with the same rows, i.e., All() and AllRunOnce() into All_TestData()
				for(AbstractCodeMapping mapping : providerMapper.getMappings()) {
					mapper.addMapping(mapping);
				}
				mapHelperCallsToRows(mapper, helperCalls, provider);
				refactoring.setDataProvider(removedOperation, provider);
			}
			found.add(refactoring);
			parameterizedTests.add(removedOperation);
		}
		removedOperations.removeAll(parameterizedTests);
		return found;
	}

	//a parameterize test refactoring of the class already reports the parameterized test
	public boolean parameterizedTestReported(UMLOperation parameterizedTest) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof ParameterizeTestRefactoring parameterize && parameterize.getParameterizedTestOperation().equals(parameterizedTest)) {
				return true;
			}
		}
		return false;
	}

	//a test becoming a parameterized test with the same name, or in another class with a name sharing a token, whichever step paired them, i.e., @Test emptyArgCases() of the @Nested class
	//ArgCheckerTest.CheckNotEmptyTest -> @ParameterizedTest @ValueSource(...) emptyArgCases(String emptyArg) of ArgCheckerTest (triplea 1066672f), testNewImage() -> createNewComposition(FillType) of NewImageTest (Pixelitor 1e253f71),
	//or singleChannelStorage_itemInSpoke_item() of SingleItemStorageTest -> bothChannelStorage_itemInSpoke_item(ChannelType) of StorageTest, merging SingleItemStorageTest, BatchItemStorageTest and BothItemStorageTest (flightstats/hub 31582e2d)
	public static boolean parameterizedByPairing(UMLOperation test, UMLOperation parameterizedTest) {
		boolean otherClass = !test.getClassName().equals(parameterizedTest.getClassName()) || !test.getLocationInfo().getFilePath().equals(parameterizedTest.getLocationInfo().getFilePath());
		return testParameterizedInto(test, parameterizedTest) && (test.getName().equals(parameterizedTest.getName()) || (otherClass && commonNameToken(test, parameterizedTest)));
	}

	//a test becoming a test parameterized by a source annotation, i.e., @Test emptyArgCases() -> @ParameterizedTest @ValueSource(...) emptyArgCases(String emptyArg)
	public static boolean testParameterizedInto(UMLOperation test, UMLOperation parameterizedTest) {
		return test.hasTestAnnotation() && !test.hasParameterizedTestAnnotation() && parameterizedTest.hasParameterizedTestAnnotation() &&
				!test.isLifecycleMethod() && !parameterizedTest.isLifecycleMethod() &&
				parameterizedTest.getAnnotations().stream().anyMatch(a -> SourceAnnotation.isSourceAnnotation(a) || SourceAnnotation.isCustomSourceAnnotation(a));
	}

	//the names of the tests share a token, as the tests merged into a parameterized test of the same class, i.e., testNewImage() -> createNewComposition(FillType) (Pixelitor 1e253f71),
	//unlike parsingShouldFailIfTlsDisableClientAuthenticationHasAValue() -> missingRequiredParamShowsAppropriateError(String) (ethsigner 989241dd)
	public static boolean commonNameToken(UMLOperation test, UMLOperation parameterizedTest) {
		String[] tokens1 = LeafType.splitCamelCase(test.getName());
		String[] tokens2 = LeafType.splitCamelCase(parameterizedTest.getName());
		for(String token1 : tokens1) {
			for(String token2 : tokens2) {
				//case-insensitive startsWith, since testNewImage splits into New, while newImage splits into new
				if(token1.regionMatches(true, 0, token2, 0, token2.length())) {
					return true;
				}
			}
		}
		return false;
	}

	//a test with parameters or in a data-driven class was already parameterized, so its port to a @ParameterizedTest migrates it
	public boolean migratedTest(UMLOperation test) {
		return migratedTest(test, modelDiff, originalClass);
	}

	public static boolean migratedTest(UMLOperation test, UMLModelDiff modelDiff, UMLAbstractClass originalClass) {
		return alreadyDataDriven(test, modelDiff, originalClass) || (!test.getParameterNameList().isEmpty() && !junit5Test(test, modelDiff, originalClass));
	}

	//each call to the helper is mapped to the statement adding a row with the same values, as the call and the row differ in the name and the expression of the call,
	//i.e., this.All(Linq.singleton(0), isEvenFunc, true) -> argsList.add(Linq.singleton(0), isEvenFunc, true)
	private static void mapHelperCallsToRows(UMLOperationBodyMapper mapper, List<AbstractCall> helperCalls, UMLOperation provider) {
		Set<AbstractCodeFragment> mapped1 = new LinkedHashSet<>(), mapped2 = new LinkedHashSet<>();
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			mapped1.add(mapping.getFragment1());
			mapped2.add(mapping.getFragment2());
		}
		List<AbstractCodeFragment> rowStatements = provider.getBody().getCompositeStatement().getLeaves();
		for(AbstractCodeFragment statement1 : mapper.getOperation1().getBody().getCompositeStatement().getLeaves()) {
			AbstractCall call1 = statement1.invocationCoveringEntireFragment();
			if(mapped1.contains(statement1) || call1 == null || !helperCalls.contains(call1)) {
				continue;
			}
			List<String> values1 = call1.arguments().stream().map(v -> v.replaceAll("\\s", "")).toList();
			for(AbstractCodeFragment statement2 : rowStatements) {
				AbstractCall call2 = statement2.invocationCoveringEntireFragment();
				if(!mapped2.contains(statement2) && call2 != null && values1.equals(call2.arguments().stream().map(v -> v.replaceAll("\\s", "")).toList())) {
					LeafMapping mapping = new LeafMapping(statement1, statement2, mapper.getOperation1(), provider);
					mapping.addReplacement(new MethodInvocationReplacement(call1.actualString(), call2.actualString(), call1, call2, ReplacementType.METHOD_INVOCATION_NAME_AND_EXPRESSION));
					mapper.addMapping(mapping);
					mapped1.add(statement1);
					mapped2.add(statement2);
					break;
				}
			}
		}
	}

	//at least one call passes the values of a row, i.e., this.All(Linq.singleton(0), isEvenFunc, true) and the row [Linq.singleton(0), isEvenFunc, true]
	//the arguments of a call of the removed test to the helper are the values of a row of the parameterized test, i.e., checkArray(String[].class) for @ValueSource(classes = String[].class),
	//invokeHandler("create.request.json", Action.CREATE) for @CsvSource("create.request.json,CREATE"), or testFileExists(givenFile, expectedFile) with the local variables
	//File givenFile = new File("target/testFolder/ex1") and File expectedFile = new File("target/testFolder/ex1.png") for @CsvSource("target/testFolder/ex1, target/testFolder/ex1.png")
	private static boolean callsWithRowValues(List<AbstractCall> calls, List<List<String>> rows, UMLOperation removedOperation, UMLAbstractClass originalClass) {
		for(AbstractCall call : calls) {
			List<String> arguments = call.arguments();
			for(List<String> row : rows) {
				if(row.size() == arguments.size()) {
					boolean rowValues = true;
					for(int i=0; i<row.size() && rowValues; i++) {
						rowValues = argumentWithValue(arguments.get(i), row.get(i), removedOperation, originalClass, new HashSet<>());
					}
					if(rowValues) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static final Pattern SINGLE_ARGUMENT_CONSTRUCTOR = Pattern.compile("^new[\\w.<>]+\\((.+)\\)$");
	private static final Pattern QUALIFIED_CONSTANT = Pattern.compile("^[A-Z][\\w$]*(?:\\.[\\w$]+)*\\.([A-Za-z_$][\\w$]*)$");

	//an argument with the value of the parameterized test, after resolving the local variables of the removed test and the constants of the class to their initializers,
	//and with the implicit conversions of JUnit from a string: to an enum constant by its name, i.e., Action.CREATE for CREATE,
	//and with the constructor of the parameter type, i.e., new File("target/testFolder/ex1.png") for target/testFolder/ex1.png
	private static boolean argumentWithValue(String argument, String value, UMLOperation removedOperation, UMLAbstractClass originalClass, Set<String> resolved) {
		String a = argument.replaceAll("\\s", "");
		String v = value.replaceAll("\\s", "");
		if(a.equals(v) || sanitizeStringLiteral(a).equals(sanitizeStringLiteral(v))) {
			return true;
		}
		if(resolved.add(a)) {
			VariableDeclaration declaration = removedOperation.getVariableDeclaration(argument.strip());
			String initializer = declaration != null && declaration.getInitializer() != null ? declaration.getInitializer().getString() : resolveConstantLiteralValue(argument.strip(), originalClass);
			if(initializer != null && argumentWithValue(initializer, value, removedOperation, originalClass, resolved)) {
				return true;
			}
		}
		String name = sanitizeStringLiteral(v);
		Matcher constant = QUALIFIED_CONSTANT.matcher(a);
		if(constant.matches() && constant.group(1).equals(name)) {
			return true;
		}
		Matcher constructor = SINGLE_ARGUMENT_CONSTRUCTOR.matcher(a);
		if(constructor.matches() && !constructor.group(1).contains(",")) {
			return argumentWithValue(constructor.group(1), value, removedOperation, originalClass, resolved);
		}
		return false;
	}

	//the method referenced by the @MethodSource of the parameterized test, or null
	private UMLOperation providerOf(UMLOperation parameterizedTest) {
		for(UMLAnnotation annotation : parameterizedTest.getAnnotations()) {
			if(MethodSourceAnnotation.isMethodSourceAnnotation(annotation)) {
				try {
					SourceAnnotation sourceAnnotation = generateSourceAnnotation(annotation, parameterizedTest);
					if(sourceAnnotation instanceof MethodSourceAnnotation methodSourceAnnotation && methodSourceAnnotation.getResolvedProviderMethod() != null) {
						return methodSourceAnnotation.getResolvedProviderMethod();
					}
				} catch (IllegalArgumentException ignored) {/* Do nothing */}
			}
		}
		return null;
	}

	//the added test of the mapper is parameterized with values that cannot be read from another removed test with its name
	private boolean parameterizedFromOtherRemovedTest(UMLOperationBodyMapper mapper, List<UMLOperation> removedOperations) {
		UMLOperation addedOperation = mapper.getOperation2();
		if(addedOperation == null || mapper.getOperation1() == null || mapper.getOperation1().getName().equals(addedOperation.getName())) {
			return false;
		}
		for(UMLOperation removedOperation : removedOperations) {
			if(!removedOperation.equals(mapper.getOperation1()) && removedOperation.getName().equals(addedOperation.getName()) &&
					parameterizedWithUnreadableValues(removedOperation, addedOperation)) {
				return true;
			}
		}
		return false;
	}

	//a test parameterized with values that cannot be read, i.e., the objects created by its provider in @MethodSource("encodingProviders") test(EncodingProvider encodingProvider),
	//when it has a source annotation, so the parameterization is reported without the links to the values, even if its body does not use every new parameter,
	//i.e., the port of a JUnit 4 Parameterized test receiving every value of the former @Parameter fields, testValidateDiskWithSnapshots(disk, sd, isValidForCloned, isValidForNew, isValidForSnapshots)
	//using only disk, sd and isValidForSnapshots (ovirt-engine 6dfe2277), the backend of testCsv(Nd4jBackend backend) only selecting the runtime (deeplearning4j ad4f4709),
	//or the testCaseName of @ParameterizedTest(name = "{0}") only naming the run (cloudbreak f1b65767),
	//but not a test that already had these parameters, i.e., the JUnit 4 theory quotaDependencyTest(ActionType actionType) -> quotaDependency(ActionType actionType)
	private boolean parameterizedWithUnreadableValues(UMLOperation removedOperation, UMLOperation addedOperation) {
		if(!addedOperation.hasParameterizedTestAnnotation() || removedOperation.hasParameterizedTestAnnotation() || removedOperation.isLifecycleMethod() || addedOperation.isLifecycleMethod()) {
			return false;
		}
		List<String> parameterNames = addedOperation.getParameterNameList();
		if(parameterNames.isEmpty() || addedOperation.getAnnotations().stream().noneMatch(a -> SourceAnnotation.isSourceAnnotation(a) || SourceAnnotation.isCustomSourceAnnotation(a))) {
			return false;
		}
		List<String> removedParameterNames = removedOperation.getParameterNameList();
		if(parameterNames.stream().anyMatch(removedParameterNames::contains)) {
			return false;
		}
		return getParameterValues(addedOperation).isEmpty();
	}

	public List<List<String>> getParameterValues(UMLOperation addedOperation) {
		List<List<String>> parameterValues = new ArrayList<>();
		for(UMLAnnotation annotation : addedOperation.getAnnotations()) {
			try {
				SourceAnnotation sourceAnnotation = generateSourceAnnotation(annotation, addedOperation);
				List<List<String>> testParameters = sourceAnnotation.getTestParameters();
				parameterValues.addAll(testParameters);
			} catch (IllegalArgumentException ignored) {/* Do nothing */}
		}
		return parameterValues;
	}

	private SourceAnnotation generateSourceAnnotation(UMLAnnotation annotation, UMLOperation addedOperation) {
		List<UMLAbstractClass> inputDeclarations = new ArrayList<>();
		inputDeclarations.add(nextClass);
		if(annotation.getTypeName().equals("EnumSource") && modelDiff != null) {
			String enumClassLiteral = null;
			if (annotation.isMarkerAnnotation() || (Objects.isNull(annotation.getValue()) && Objects.isNull(annotation.getMemberValuePairs().get("value")))) {
				enumClassLiteral = SourceAnnotation.sanitizeLiteral(getFirstParameterType(addedOperation));
			} else {
				AbstractExpression value = annotation.isSingleMemberAnnotation() ? annotation.getValue() : annotation.getMemberValuePairs().get("value");
				List<LeafExpression> typeLiterals = value.getTypeLiterals();
				if(typeLiterals.size() > 0)
					enumClassLiteral = SourceAnnotation.sanitizeLiteral(typeLiterals.get(0).getString());
			}
			if(enumClassLiteral != null) {
				UMLClass enumClassDeclaration = findEnumDeclaration(modelDiff.getChildModel(), enumClassLiteral);
				if(enumClassDeclaration != null) {
					inputDeclarations.add(enumClassDeclaration);
				}
			}
		}
		if(annotation.getTypeName().equals("ArgumentsSource") && modelDiff != null) {
			AbstractExpression value = ArgumentsSourceAnnotation.valueExpression(annotation);
			if(value != null) {
				List<LeafExpression> typeLiterals = value.getTypeLiterals();
				if(typeLiterals.size() > 0) {
					String providerClassLiteral = SourceAnnotation.sanitizeLiteral(typeLiterals.get(0).getString());
					UMLAbstractClass providerClass = modelDiff.findClassInChildModel(providerClassLiteral);
					if(providerClass != null) {
						inputDeclarations.add(providerClass);
					}
				}
			}
		}
		if(annotation.getTypeName().equals(MethodSourceAnnotation.ANNOTATION_TYPENAME) && modelDiff != null) {
			for(String providerClassName : MethodSourceAnnotation.providerClassNames(annotation)) {
				UMLAbstractClass providerClass = modelDiff.findClassInChildModel(providerClassName);
				if(providerClass != null && !inputDeclarations.contains(providerClass)) {
					inputDeclarations.add(providerClass);
				}
			}
		}
		if(modelDiff != null && nextClass.getSuperclass() != null) {
			UMLClassBaseDiff superclassDiff = modelDiff.getUMLClassDiff(nextClass.getSuperclass());
			if(superclassDiff != null) {
				inputDeclarations.add(superclassDiff.getNextClass());
			}
			else {
				UMLAbstractClass superclass = modelDiff.findClassInChildModel(nextClass.getSuperclass().getClassType());
				if(superclass != null) {
					inputDeclarations.add(superclass);
				}
			}
		}
		SourceAnnotation sourceAnnotation = SourceAnnotation.create(annotation, addedOperation, inputDeclarations);
		return sourceAnnotation;
	}

	public boolean matchesCandidateAttributeRename(UMLOperation addedOperation) {
		String setPrefix = "set";
		String getPrefix = "get";
		for(Replacement r : renameMap.keySet()) {
			if(addedOperation.isGetter()) {
				if(addedOperation.getName().equals(r.getAfter()) || addedOperation.getName().toLowerCase().equals(getPrefix + r.getAfter().toLowerCase())) {
					return true;
				}
			}
			else if(addedOperation.isSetter()) {
				if(addedOperation.getName().toLowerCase().equals(setPrefix + r.getAfter().toLowerCase()) || addedOperation.getParameterNameList().get(0).equals(r.getAfter())) {
					return true;
				}
			}
		}
		if(addedOperation.isGetter()) {
			for(UMLAttribute attr : addedAttributes) {
				if(addedOperation.getName().equals(attr.getName()) || addedOperation.getName().toLowerCase().equals(getPrefix + attr.getName().toLowerCase())) {
					return true;
				}
			}
		}
		else if(addedOperation.isSetter()) {
			for(UMLAttribute attr : addedAttributes) {
				if(addedOperation.getName().toLowerCase().equals(setPrefix + attr.getName().toLowerCase()) || addedOperation.getParameterNameList().get(0).equals(attr.getName())) {
					return true;
				}
			}
		}
		return false;
	}

	public boolean matchesPairOfRemovedAddedOperations(AbstractCall call1, AbstractCall call2, VariableDeclarationContainer container1, VariableDeclarationContainer container2) {
		boolean foundInRemoved = false;
		if(call1 instanceof OperationInvocation) {
			OperationInvocation inv1 = (OperationInvocation)call1;
			for(UMLOperation removedOperation : removedOperations) {
				if(inv1.matchesOperation(removedOperation, container1, this, modelDiff)) {
					foundInRemoved = true;
					break;
				}
			}
		}
		boolean foundInAdded = false;
		if(call2 instanceof OperationInvocation) {
			OperationInvocation inv2 = (OperationInvocation)call2;
			for(UMLOperation addedOperation : addedOperations) {
				if(inv2.matchesOperation(addedOperation, container2, this, modelDiff)) {
					foundInAdded = true;
					break;
				}
			}
		}
		return foundInRemoved && foundInAdded;
	}

	//a removed operation commented out in the next class, which is not paired with an added operation with another name,
	//but it is still paired with an added operation with the same name, written next to the old version, i.e., /*private void sendBatch(final Map<String, String> latestOffsets, ...) {...}*/
	//above private void sendBatch(final String partition, final String offset, ...) (nakadi 25d26f5f EventStream)
	private static boolean commentedOutOperation(UMLOperation removedOperation, UMLOperation addedOperation, Set<UMLOperation> commentedOutOperations) {
		return commentedOutOperations.contains(removedOperation) && !removedOperation.getName().equals(addedOperation.getName());
	}

	private static boolean sameNameOperation(UMLOperation removedOperation, List<UMLOperation> addedOperations) {
		for(UMLOperation addedOperation : addedOperations) {
			if(removedOperation.getName().equals(addedOperation.getName())) {
				return true;
			}
		}
		return false;
	}

	//the removed operation is commented out in the next class, when the code of a comment declares it with the same name and body,
	//which is parsed by UMLComment.commentedOperations with the parser of the language
	private boolean isCommentedOut(UMLOperation removedOperation) {
		String filePath = removedOperation.getLocationInfo().getFilePath();
		List<UMLComment> comments = new ArrayList<>(nextClass.getComments());
		//the comments directly above a declaration are attached to it
		for(UMLOperation operation : nextClass.getOperations()) {
			comments.addAll(operation.getComments());
		}
		for(String code : commentedCode(comments)) {
			if(!code.contains(removedOperation.getName())) {
				continue;
			}
			for(UMLOperation operation : UMLComment.commentedOperations(filePath, code)) {
				if(operation.getName().equals(removedOperation.getName()) && operation.getBody() != null && removedOperation.getBody() != null &&
						operation.getBody().getCompositeStatement().stringRepresentation().equals(removedOperation.getBody().getCompositeStatement().stringRepresentation())) {
					return true;
				}
			}
		}
		return false;
	}

	//the text of each block comment and of each run of consecutive line comments without the comment markers and their common indentation,
	//i.e., #def build(self, *args, **kwargs): ... #    raise NotImplementedError (texar fde48c93 texar/models/model_base.py);
	//a run is also continued across the empty lines between its comments, like the empty lines of a commented docstring, as long as no member of the class is declared between them
	private List<String> commentedCode(List<UMLComment> comments) {
		List<UMLComment> sorted = new ArrayList<>(comments);
		sorted.sort(Comparator.comparingInt(c -> c.getLocationInfo().getStartOffset()));
		Set<String> code = new LinkedHashSet<>();
		List<String> run = new ArrayList<>();
		List<String> runAcrossEmptyLines = new ArrayList<>();
		int previousEndLine = -1;
		for(UMLComment comment : sorted) {
			if(!comment.getLocationInfo().getCodeElementType().equals(CodeElementType.LINE_COMMENT)) {
				code.add(comment.getText());
				continue;
			}
			int startLine = comment.getLocationInfo().getStartLine();
			if(!run.isEmpty() && startLine != previousEndLine + 1) {
				code.add(joinCommentLines(run));
				run.clear();
				if(memberDeclaredBetween(previousEndLine, startLine)) {
					code.add(joinCommentLines(runAcrossEmptyLines));
					runAcrossEmptyLines.clear();
				}
				else {
					for(int line = previousEndLine + 1; line < startLine; line++) {
						runAcrossEmptyLines.add("");
					}
				}
			}
			run.add(comment.getFullText());
			runAcrossEmptyLines.add(comment.getFullText());
			previousEndLine = comment.getLocationInfo().getEndLine();
		}
		if(!run.isEmpty()) {
			code.add(joinCommentLines(run));
			code.add(joinCommentLines(runAcrossEmptyLines));
		}
		return new ArrayList<>(code);
	}

	private boolean memberDeclaredBetween(int endLine, int startLine) {
		for(UMLOperation operation : nextClass.getOperations()) {
			int line = operation.getLocationInfo().getStartLine();
			if(line > endLine && line < startLine) {
				return true;
			}
		}
		for(UMLAttribute attribute : nextClass.getAttributes()) {
			int line = attribute.getLocationInfo().getStartLine();
			if(line > endLine && line < startLine) {
				return true;
			}
		}
		return false;
	}

	//one line comment marker is removed from each line, i.e., # or //
	private static String joinCommentLines(List<String> lines) {
		List<String> uncommented = new ArrayList<>();
		for(String line : lines) {
			String text = line.strip();
			if(text.startsWith("//")) {
				text = line.substring(line.indexOf("//") + 2);
			}
			else if(text.startsWith("#")) {
				text = line.substring(line.indexOf('#') + 1);
			}
			uncommented.add(text.stripTrailing());
		}
		int indentation = Integer.MAX_VALUE;
		for(String text : uncommented) {
			if(!text.isBlank()) {
				indentation = Math.min(indentation, text.length() - text.stripLeading().length());
			}
		}
		StringBuilder sb = new StringBuilder();
		for(String text : uncommented) {
			sb.append(text.isBlank() ? "" : text.substring(indentation)).append("\n");
		}
		return sb.toString();
	}

	private Set<MethodInvocationReplacement> getCallReferences(UMLOperation removedOperation, UMLOperation addedOperation) {
		Set<MethodInvocationReplacement> callReferences = new LinkedHashSet<MethodInvocationReplacement>();
		for(MethodInvocationReplacement replacement : consistentMethodInvocationRenames.keySet()) {
			UMLOperationBodyMapper mapper = consistentMethodInvocationRenames.get(replacement);
			if(replacement.getInvokedOperationBefore().matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff) &&
					replacement.getInvokedOperationAfter().matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff)) {
				callReferences.add(replacement);
			}
		}
		return callReferences;
	}

	private Map<MethodInvocationReplacement, UMLOperationBodyMapper> findConsistentMethodInvocationRenamesInModelDiff() {
		Map<MethodInvocationReplacement, UMLOperationBodyMapper> map = new HashMap<MethodInvocationReplacement, UMLOperationBodyMapper>();
		if(modelDiff != null) {
			Set<MethodInvocationReplacement> allConsistentMethodInvocationRenames = new LinkedHashSet<MethodInvocationReplacement>();
			Set<MethodInvocationReplacement> allInconsistentMethodInvocationRenames = new LinkedHashSet<MethodInvocationReplacement>();
			for(UMLClassDiff classDiff : modelDiff.getCommonClassDiffList()) {
				for(UMLOperationBodyMapper bodyMapper : classDiff.getOperationBodyMapperList()) {
					Set<MethodInvocationReplacement> methodInvocationRenames = bodyMapper.getMethodInvocationRenameReplacements();
					for(MethodInvocationReplacement replacement : methodInvocationRenames) {
						map.put(replacement, bodyMapper);
					}
					ConsistentReplacementDetector.updateRenames(allConsistentMethodInvocationRenames, allInconsistentMethodInvocationRenames,
							methodInvocationRenames);
				}
			}
			//allConsistentMethodInvocationRenames.removeAll(allInconsistentMethodInvocationRenames);
			map.keySet().removeAll(allInconsistentMethodInvocationRenames);
		}
		return map;
	}

	private Map<MethodInvocationReplacement, UMLOperationBodyMapper> findConsistentMethodInvocationRenames() {
		Map<MethodInvocationReplacement, UMLOperationBodyMapper> map = new HashMap<MethodInvocationReplacement, UMLOperationBodyMapper>();
		Set<MethodInvocationReplacement> allConsistentMethodInvocationRenames = new LinkedHashSet<MethodInvocationReplacement>();
		Set<MethodInvocationReplacement> allInconsistentMethodInvocationRenames = new LinkedHashSet<MethodInvocationReplacement>();
		for(UMLOperationBodyMapper bodyMapper : operationBodyMapperList) {
			Set<MethodInvocationReplacement> methodInvocationRenames = bodyMapper.getMethodInvocationRenameReplacements();
			for(MethodInvocationReplacement replacement : methodInvocationRenames) {
				map.put(replacement, bodyMapper);
				//check for nested method calls
				AbstractCall invokedOperationBefore = replacement.getInvokedOperationBefore();
				AbstractCall invokedOperationAfter = replacement.getInvokedOperationAfter();
				if(invokedOperationBefore.arguments().size() == invokedOperationAfter.arguments().size() && invokedOperationBefore.arguments().size() > 0) {
					for(AbstractCodeMapping mapping : bodyMapper.getMappings()) {
						if(mapping.getFragment1().getLocationInfo().subsumes(invokedOperationBefore.getLocationInfo()) &&
								mapping.getFragment2().getLocationInfo().subsumes(invokedOperationAfter.getLocationInfo())) {
							List<AbstractCall> invocationsBefore = mapping.getFragment1().getMethodInvocations();
							List<AbstractCall> invocationsAfter = mapping.getFragment2().getMethodInvocations();
							for(int i=0; i<invokedOperationBefore.arguments().size(); i++) {
								String argumentBefore = invokedOperationBefore.arguments().get(i);
								String argumentAfter = invokedOperationAfter.arguments().get(i);
								AbstractCall invocationBefore = null;
								for(AbstractCall inv : invocationsBefore) {
									if(inv.actualString().equals(argumentBefore)) {
										invocationBefore = inv;
										break;
									}
								}
								AbstractCall invocationAfter = null;
								for(AbstractCall inv : invocationsAfter) {
									if(inv.actualString().equals(argumentAfter)) {
										invocationAfter = inv;
										break;
									}
								}
								if(invocationBefore != null && invocationAfter != null) {
									MethodInvocationReplacement nested = new MethodInvocationReplacement(argumentBefore, argumentAfter, invocationBefore, invocationAfter, ReplacementType.METHOD_INVOCATION);
									map.put(nested, bodyMapper);
								}
							}
						}
					}
				}
			}
			ConsistentReplacementDetector.updateRenames(allConsistentMethodInvocationRenames, allInconsistentMethodInvocationRenames,
					methodInvocationRenames);
		}
		//allConsistentMethodInvocationRenames.removeAll(allInconsistentMethodInvocationRenames);
		map.keySet().removeAll(allInconsistentMethodInvocationRenames);
		return map;
	}

	private boolean delegatesToAnotherRemovedOperation(UMLOperation removedOperation) {
		for(UMLOperation removedOperation2 : removedOperations) {
			if(!removedOperation.equals(removedOperation2)) {
				AbstractCall call = removedOperation.delegatesTo(removedOperation2, this, modelDiff);
				if(call != null) {
					return true;
				}
			}
		}
		return false;
	}

	//the counterpart of delegatesToAnotherRemovedOperation: the operation delegates to an operation of another class with the same name, which the previous model does not have, i.e., imc.SetCandidateWindowPos(...) in ScintillaWin::SetCandidateWindowPos(const IMContext &imc)
	private boolean delegatesToAnotherAddedOperation(UMLOperation addedOperation) {
		if(modelDiff == null || addedOperation.getBody() == null) {
			return false;
		}
		String name = addedOperation.getName().contains("::") ? addedOperation.getName().substring(addedOperation.getName().lastIndexOf("::") + 2) : addedOperation.getName();
		for(UMLClass nextModelClass : modelDiff.getChildModel().getClassList()) {
			if(nextModelClass.getName().equals(addedOperation.getClassName())) {
				continue;
			}
			for(UMLOperation operation : nextModelClass.getOperations()) {
				if(operation.getName().equals(name) && addedOperation.delegatesTo(operation, this, modelDiff) != null) {
					UMLAbstractClass previousModelClass = modelDiff.findClassInParentModel(nextModelClass.getName());
					if(previousModelClass == null || !previousModelClass.containsOperationWithTheSameSignature(operation)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean literalIntersectionOrFormatting(List<LeafExpression> literals1, List<LeafExpression> literals2) {
		Set<String> strippedLiterals1 = StringBasedHeuristics.convertToStringSet(literals1);
		Set<String> intersection = new LinkedHashSet<>(strippedLiterals1);
		Set<String> strippedLiterals2 = StringBasedHeuristics.convertToStringSet(literals2);
		intersection.retainAll(strippedLiterals2);
		if(literals1.size() == literals2.size() && literals1.size() > 0 && intersection.size() == literals1.size()) {
			return true;
		}
		else {
			StringBuilder sb1 = new StringBuilder();
			for(LeafExpression expression : literals1) {
				String withoutQuotes = expression.getString();
				if(withoutQuotes.startsWith("\""))
					withoutQuotes = withoutQuotes.substring(1);
				if(withoutQuotes.endsWith("\""))
					withoutQuotes = withoutQuotes.substring(0, withoutQuotes.length()-1);
				sb1.append(withoutQuotes);
			}
			StringBuilder sb2 = new StringBuilder();
			for(LeafExpression expression : literals2) {
				String withoutQuotes = expression.getString();
				if(withoutQuotes.startsWith("\""))
					withoutQuotes = withoutQuotes.substring(1);
				if(withoutQuotes.endsWith("\""))
					withoutQuotes = withoutQuotes.substring(0, withoutQuotes.length()-1);
				sb2.append(withoutQuotes);
			}
			if(sb1.toString().equals(sb2.toString())) {
				return true;
			}
		}
		return false;
	}

	//a method with another name that only returns its parameter, mapped to the return of something else, is new,
	//i.e., return globalScale; of IncrementGlobal(input) and return input; of GetNewSetValue(input) (Zinnia.Unity cea6537b TransformScaleMutator)
	private static boolean onlyReturnsItsParameter(UMLOperationBodyMapper mapper) {
		if(mapper.getContainer1().getName().equals(mapper.getContainer2().getName()) || !ExtractOperationDetection.onlyReturnedParameterExtracted(mapper)) {
			return false;
		}
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(UMLModelDiff.returnsVariable(mapping.getFragment1(), mapper.LANG1) &&
					mapper.getContainer1().getParameterNameList().contains(mapping.getFragment1().getVariables().get(0).getString())) {
				return false;
			}
		}
		return true;
	}

	private void updateMapperSet(TreeSet<UMLOperationBodyMapper> mapperSet, UMLOperation removedOperation, UMLOperation addedOperation, int differenceInPosition) throws RefactoringMinerTimedOutException {
		boolean mapperWithZeroNonMappedStatementsOrIdenticalMethodName = false;
		for(UMLOperationBodyMapper mapper : mapperSet) {
			if(mapper.getContainer1().getBody() != null && mapper.getContainer2().getBody() != null &&
					mapper.getContainer1().getBodyHashCode() == mapper.getContainer2().getBodyHashCode()) {
				return;
			}
			if(mapper.getContainer1().getName().equals(mapper.getContainer2().getName())) {
				mapperWithZeroNonMappedStatementsOrIdenticalMethodName = true;
			}
			int sum = mapper.getNonMappedLeavesT1().size() + mapper.getNonMappedLeavesT2().size() + mapper.getNonMappedInnerNodesT1().size() + mapper.getNonMappedInnerNodesT2().size();
			if(sum == 0) {
				mapperWithZeroNonMappedStatementsOrIdenticalMethodName = true;
			}
		}
		UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
		if(onlyReturnsItsParameter(operationBodyMapper)) {
			return;
		}
		List<AbstractCodeMapping> totalMappings = new ArrayList<AbstractCodeMapping>(operationBodyMapper.getMappings());
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			Set<Replacement> replacements = mapping.getReplacements();
			for(UMLAttribute attribute : originalClass.getAttributes()) {
				if(attribute.getVariableDeclaration().getInitializer() != null) {
					for(Replacement r : replacements) {
						if(r.getBefore().equals(attribute.getName()) && attribute.getVariableDeclaration().getInitializer().getString().contains(r.getAfter())) {
							mapping.setIdenticalWithInlinedVariable(true);
							break;
						}
					}
				}
			}
		}
		int mappings = operationBodyMapper.mappingsWithoutBlocks();
		if(mappings > 0 || (delegatesToAnotherRemovedOperation(removedOperation) && addedOperation.getBody() != null && (addedOperation.stringRepresentation().size() > 3 || addedOperation.getAllLambdas().size() > 0)) || (removedOperation.getName().equals(addedOperation.getName()) && removedOperation.getBody() != null && addedOperation.getBody() != null) ||
				removedOperation.equalSignatureForAbstractMethods(addedOperation)) {
			boolean zeroNonMapped = operationBodyMapper.getNonMappedLeavesT1().size() == 0 && operationBodyMapper.getNonMappedLeavesT2().size() == 0 &&
					operationBodyMapper.getNonMappedInnerNodesT1().size() == 0 && operationBodyMapper.getNonMappedInnerNodesT2().size() == 0 &&
					removedOperation.hasTestAnnotation() && (addedOperation.hasTestAnnotation() || addedOperation.hasParameterizedTestAnnotation());
			boolean containsAnonymousClassDiff = operationBodyMapper.getAnonymousClassDiffs().size() > 0 &&
					!removedOperation.hasTestAnnotation() && !addedOperation.hasTestAnnotation();
			int absoluteDifferenceInPosition = computeAbsoluteDifferenceInPositionWithinClass(removedOperation, addedOperation);
			List<LeafExpression> literals1 = removedOperation.getAllStringLiterals();
			List<LeafExpression> literals2 = addedOperation.getAllStringLiterals();
			if(exactMappings(operationBodyMapper) || (operationBodyMapper.allMappingsHaveSameDepthAndIndex() && !removedOperation.hasTestAnnotation() && !addedOperation.hasTestAnnotation())) {
				mapperSet.add(operationBodyMapper);
			}
			else if((mappedElementsMoreThanNonMappedT1AndT2(mappings, operationBodyMapper) || bodyGrewAroundEntireRemovedBody(removedOperation, addedOperation, operationBodyMapper)) &&
					(relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) || zeroNonMapped || containsAnonymousClassDiff || operationsBeforeOrAfterMatch(removedOperation, addedOperation)) &&
					(compatibleSignatures(removedOperation, addedOperation, absoluteDifferenceInPosition) || operationsBeforeAndAfterMatch(removedOperation, addedOperation) ||
							bodyChangedOnlyByRenames(removedOperation, addedOperation, operationBodyMapper, absoluteDifferenceInPosition)) &&
					removedOperation.testMethodCheck(addedOperation)) {
				isPartOfMethodMovedFromDeletedMethod(removedOperation, addedOperation, operationBodyMapper, mapperSet);
				isPartOfMethodMovedToAddedMethod(removedOperation, addedOperation, operationBodyMapper);
				mapperSet.add(operationBodyMapper);
			}
			else if(removedOperation.isConstructor() == addedOperation.isConstructor() &&
					mappedElementsMoreThanNonMappedT2(mappings, operationBodyMapper) &&
					relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) &&
					(isPartOfMethodExtracted(removedOperation, addedOperation) || isPartOfMethodMovedToExistingMethod(removedOperation, addedOperation) ||
							(operationBodyMapper.exactMatches() > 0 && !mapperWithZeroNonMappedStatementsOrIdenticalMethodName && isPartOfMethodMovedToAddedMethod(removedOperation, addedOperation, operationBodyMapper))) &&
					removedOperation.testMethodCheck(addedOperation)) {
				mapperSet.add(operationBodyMapper);
			}
			//the same name and parameter names with changed parameter types, and most of the body extracted, i.e., the remaining body is too small to have more mapped than non-mapped statements
			else if(removedOperation.isConstructor() == addedOperation.isConstructor() && mappings > 0 &&
					removedOperation.getName().equals(addedOperation.getName()) &&
					removedOperation.getParameterNameList().equals(addedOperation.getParameterNameList()) &&
					relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) &&
					isPartOfMethodExtracted(removedOperation, addedOperation) &&
					removedOperation.testMethodCheck(addedOperation)) {
				mapperSet.add(operationBodyMapper);
			}
			else if(removedOperation.isConstructor() == addedOperation.isConstructor() &&
					mappedElementsMoreThanNonMappedT1(mappings, operationBodyMapper) &&
					relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) &&
					(isPartOfMethodInlined(removedOperation, addedOperation) || isPartOfMethodMovedFromExistingMethod(removedOperation, addedOperation) ||
							(operationBodyMapper.exactMatches() > 0 && !mapperWithZeroNonMappedStatementsOrIdenticalMethodName && isPartOfMethodMovedFromDeletedMethod(removedOperation, addedOperation, operationBodyMapper, mapperSet))) &&
					removedOperation.testMethodCheck(addedOperation)) {
				mapperSet.add(operationBodyMapper);
			}
			else if(!removedOperation.isConstructor() && !addedOperation.isConstructor() &&
					removedOperation.getName().equals(addedOperation.getName()) && operationBodyMapper.exactMatches() > 0 &&
					(absoluteDifferenceInPosition == 0 ||
					//the only operation with this name before and after, whose parameters changed and whose body grew around most of its identical statements
					(uniqueOperationName(removedOperation, addedOperation) && mappedElementsMoreThanNonMappedT1(mappings, operationBodyMapper) &&
							relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) &&
							compatibleSignatures(removedOperation, addedOperation, absoluteDifferenceInPosition)) ||
					uniqueModuleFunctionName(removedOperation, addedOperation))) {
				mapperSet.add(operationBodyMapper);
			}
			//the only operation with this name before and after, with the same declared return type, whose parameters changed and which delegated to another removed operation,
			//whose logic replaced the delegation, i.e., getCurrentResult(saveAsLastResult) { return this.maskResult(this.getCurrentFullResult(saveAsLastResult)); } -> getCurrentResult() {...}
			else if(mappings == 0 && !removedOperation.isConstructor() && !addedOperation.isConstructor() &&
					removedOperation.getName().equals(addedOperation.getName()) && uniqueOperationName(removedOperation, addedOperation) &&
					delegatesToAnotherRemovedOperation(removedOperation) &&
					sameDeclaredReturnType(removedOperation, addedOperation) &&
					!removedOperation.hasTestAnnotation() && !addedOperation.hasTestAnnotation()) {
				mapperSet.add(operationBodyMapper);
			}
			//the only operation with this name before and after, with the same declared return type, whose parameters changed and which delegates to an operation with the same name
			//added in another class, where its logic moved, whatever the single call statement mapped to, i.e., SetCandidateWindowPos() {...} -> SetCandidateWindowPos(const IMContext &imc) { imc.SetCandidateWindowPos(PointMainCaret(), GetTextRectangle(), vs.lineHeight); }
			//of ScintillaWin calling the method added in IMContext (notepad-plus-plus e85c3541)
			else if(!removedOperation.isConstructor() && !addedOperation.isConstructor() &&
					removedOperation.getName().equals(addedOperation.getName()) && uniqueOperationName(removedOperation, addedOperation) &&
					delegatesToAnotherAddedOperation(addedOperation) &&
					sameDeclaredReturnType(removedOperation, addedOperation) &&
					!removedOperation.hasTestAnnotation() && !addedOperation.hasTestAnnotation()) {
				mapperSet.add(operationBodyMapper);
			}
			//the only operation with this name before and after, with the same declared return type, whose empty body was filled in, while its parameters changed,
			//i.e., the empty Load() of GestureRecognizer -> Load(string filename) loading the neural network that LineCapture.Start() created (VR-Infinite-Gesture bb0bfdbf)
			else if(!removedOperation.isConstructor() && !addedOperation.isConstructor() &&
					removedOperation.getName().equals(addedOperation.getName()) && uniqueOperationName(removedOperation, addedOperation) &&
					removedOperation.hasEmptyBody() &&
					sameDeclaredReturnType(removedOperation, addedOperation) &&
					!removedOperation.hasTestAnnotation() && !addedOperation.hasTestAnnotation()) {
				mapperSet.add(operationBodyMapper);
			}
			else if(mappings > 0 && removedOperation.hasTestAnnotation() && addedOperation.hasParameterizedTestAnnotation() &&
					mappedElementsMoreThanNonMappedT1(mappings, operationBodyMapper) &&
					(relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) || operationsBeforeOrAfterMatch(removedOperation, addedOperation))) {
				mapperSet.add(operationBodyMapper);
			}
			else if(mappings == 0 && removedOperation.hasTestAnnotation() && addedOperation.hasParameterizedTestAnnotation() && literalIntersectionOrFormatting(literals1, literals2)) {
				Set<AbstractCodeFragment> nonMappedLeavesT1ToBeRemoved = new LinkedHashSet<>();
				Set<AbstractCodeFragment> nonMappedLeavesT2ToBeRemoved = new LinkedHashSet<>();
				for(AbstractCodeFragment fragment1 : operationBodyMapper.getNonMappedLeavesT1()) {
					List<LeafExpression> stringLiterals1 = fragment1.getStringLiterals();
					Set<String> lit1 = StringBasedHeuristics.convertToStringSet(stringLiterals1);
					for(AbstractCodeFragment fragment2 : operationBodyMapper.getNonMappedLeavesT2()) {
						List<LeafExpression> stringLiterals2 = fragment2.getStringLiterals();
						Set<String> lit2 = StringBasedHeuristics.convertToStringSet(stringLiterals2);
						Set<String> intersection = new LinkedHashSet<>(lit1);
						intersection.retainAll(lit2);
						if(intersection.size() > 0) {
							LeafMapping mapping = new LeafMapping(fragment1, fragment2,
									operationBodyMapper.getContainer1(),
									operationBodyMapper.getContainer2());
							operationBodyMapper.addMapping(mapping);
							nonMappedLeavesT1ToBeRemoved.add(fragment1);
							nonMappedLeavesT2ToBeRemoved.add(fragment2);
							if(stringLiterals1.size() > stringLiterals2.size()) {
								for(int i=0; i<stringLiterals2.size(); i++) {
									List<LeafExpression> leafExpressions1 = fragment1.findExpression(stringLiterals2.get(i).getString());
									if(leafExpressions1.size() == 1) {
										LeafMapping leafMapping = new LeafMapping(leafExpressions1.get(0), stringLiterals2.get(i),
												operationBodyMapper.getContainer1(),
												operationBodyMapper.getContainer2());
										operationBodyMapper.addMapping(leafMapping);
									}
									else if(leafExpressions1.size() == 0) {
										String stripped2 = stringLiterals2.get(i).getString();
										if(stripped2.startsWith("\""))
											stripped2 = stripped2.substring(1);
										if(stripped2.endsWith("\""))
											stripped2 = stripped2.substring(0, stripped2.length()-1);
										stripped2 = stripped2.strip();
										for(int j=0; j<stringLiterals1.size(); j++) {
											String stripped1 = stringLiterals1.get(j).getString();
											if(stripped1.startsWith("\""))
												stripped1 = stripped1.substring(1);
											if(stripped1.endsWith("\""))
												stripped1 = stripped1.substring(0, stripped1.length()-1);
											stripped1 = stripped1.strip();
											if(stripped1.equals(stripped2)) {
												LeafMapping leafMapping = new LeafMapping(stringLiterals1.get(j), stringLiterals2.get(i),
														operationBodyMapper.getContainer1(),
														operationBodyMapper.getContainer2());
												operationBodyMapper.addMapping(leafMapping);
											}
										}
									}
								}
							}
						}
						else if(intersection.size() == 0) {
							StringBuilder sb1 = new StringBuilder();
							for(LeafExpression expression : stringLiterals1) {
								boolean alreadyMapped = false;
								for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
									if(mapping.getFragment1().equals(expression)) {
										alreadyMapped = true;
										break;
									}
								}
								if(!alreadyMapped) {
									String withoutQuotes = expression.getString();
									if(withoutQuotes.startsWith("\""))
										withoutQuotes = withoutQuotes.substring(1);
									if(withoutQuotes.endsWith("\""))
										withoutQuotes = withoutQuotes.substring(0, withoutQuotes.length()-1);
									sb1.append(withoutQuotes);
								}
							}
							StringBuilder sb2 = new StringBuilder();
							for(LeafExpression expression : stringLiterals2) {
								String withoutQuotes = expression.getString();
								if(withoutQuotes.startsWith("\""))
									withoutQuotes = withoutQuotes.substring(1);
								if(withoutQuotes.endsWith("\""))
									withoutQuotes = withoutQuotes.substring(0, withoutQuotes.length()-1);
								sb2.append(withoutQuotes);
							}
							if(sb1.toString().equals(sb2.toString())) {
								//make all combinations, formatting change
								for(LeafExpression expression1 : stringLiterals1) {
									boolean alreadyMapped = false;
									for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
										if(mapping.getFragment1().equals(expression1)) {
											alreadyMapped = true;
											break;
										}
									}
									if(!alreadyMapped) {
										for(LeafExpression expression2 : stringLiterals2) {
											LeafMapping leafMapping = new LeafMapping(expression1, expression2,
													operationBodyMapper.getContainer1(),
													operationBodyMapper.getContainer2());
											operationBodyMapper.addMapping(leafMapping);
										}
									}
								}
							}
						}
					}
				}
				if(operationBodyMapper.getMappings().size() > 0) {
					operationBodyMapper.getNonMappedLeavesT1().removeAll(nonMappedLeavesT1ToBeRemoved);
					operationBodyMapper.getNonMappedLeavesT2().removeAll(nonMappedLeavesT2ToBeRemoved);
					mapperSet.add(operationBodyMapper);
				}
			}
			//in Python, TypeScript and JavaScript only one constructor is allowed, i.e., constructor(ipcRenderer, getInitialAutoConnectPreferences) { super(); }
			//-> constructor(ipcRenderer) {} of CompassRendererConnectionStorage, which no longer extends a class (compass 00209272)
			else if((LANG1.equals(Constants.PYTHON) || LANG2.equals(Constants.PYTHON) || (LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT))) &&
					removedOperation.isConstructor() && addedOperation.isConstructor()) {
				mapperSet.add(operationBodyMapper);
			}
			else {
				String originalClassName = getOriginalClassName();
				String nextClassName = getNextClassName();
				if(modelDiff != null && originalClassName.contains(".") && nextClassName.contains(".")) {
					UMLAbstractClass originalOuterClass = modelDiff.findClassInParentModel(getOriginalClass().getSourceFolder(), originalClassName.substring(0, originalClassName.lastIndexOf(".")));
					UMLAbstractClass nextOuterClass = modelDiff.findClassInChildModel(getNextClass().getSourceFolder(), nextClassName.substring(0, nextClassName.lastIndexOf(".")));
					if(originalOuterClass != null && nextOuterClass != null && !originalOuterClass.equals(this.originalClass) && !nextOuterClass.equals(this.nextClass)) {
						UMLOperation op1 = originalOuterClass.operationWithTheSameSignature(removedOperation);
						UMLOperation op2 = nextOuterClass.operationWithTheSameSignature(addedOperation);
						if(op1 != null && op2 != null) {
							mapperSet.add(operationBodyMapper);
						}
					}
				}
				if(removedOperation.isSetUpMethod() && addedOperation.isSetUpMethod()) {
					potentialCodeMoveBetweenSetUpTearDownMethods.add(operationBodyMapper);
				}
				else if(removedOperation.isTearDownMethod() && addedOperation.isTearDownMethod()) {
					potentialCodeMoveBetweenSetUpTearDownMethods.add(operationBodyMapper);
				}
				else if(allStatementsMappedOrParameterized(operationBodyMapper)) {
					movedMethodsInDifferentPositionWithinFile.add(operationBodyMapper);
				}
				boolean found = false;
				for(MethodInvocationReplacement replacement : consistentMethodInvocationRenames.keySet()) {
					UMLOperationBodyMapper mapper = consistentMethodInvocationRenames.get(replacement);
					if(replacement.getInvokedOperationBefore().matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff) &&
							replacement.getInvokedOperationAfter().matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff)) {
						mapperSet.add(operationBodyMapper);
						found = true;
						break;
					}
				}
				if(!found) {
					for(MethodInvocationReplacement replacement : getConsistentMethodInvocationRenamesInModel().keySet()) {
						UMLOperationBodyMapper mapper = getConsistentMethodInvocationRenamesInModel().get(replacement);
						if(mapper.nonMappedElementsT1() <= 1 && mapper.nonMappedElementsT2() <= 1 &&
								replacement.getInvokedOperationBefore().matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff) &&
								replacement.getInvokedOperationAfter().matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff)) {
							boolean skip = false;
							if(mapper.getContainer1() instanceof UMLOperation op1 && mapper.getContainer2() instanceof UMLOperation op2 &&
									op1.equalSignature(removedOperation) && op2.equalSignature(addedOperation)) {
								skip = true;
							}
							if(!skip) {
								mapperSet.add(operationBodyMapper);
								break;
							}
						}
					}
				}
			}
		}
		else {
			boolean found = false;
			for(MethodInvocationReplacement replacement : consistentMethodInvocationRenames.keySet()) {
				UMLOperationBodyMapper mapper = consistentMethodInvocationRenames.get(replacement);
				if(replacement.getInvokedOperationBefore().matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff) &&
						replacement.getInvokedOperationAfter().matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff)) {
					mapperSet.add(operationBodyMapper);
					found = true;
					break;
				}
			}
			if(!found) {
				for(MethodInvocationReplacement replacement : getConsistentMethodInvocationRenamesInModel().keySet()) {
					UMLOperationBodyMapper mapper = getConsistentMethodInvocationRenamesInModel().get(replacement);
					if(mapper.nonMappedElementsT1() == 0 && mapper.nonMappedElementsT2() == 0 &&
							replacement.getInvokedOperationBefore().matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff) &&
							replacement.getInvokedOperationAfter().matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff)) {
						mapperSet.add(operationBodyMapper);
						break;
					}
				}
			}
			if(matchingGetterSetterWithSameRenamePattern(removedOperation, addedOperation) && computeAbsoluteDifferenceInPositionWithinClass(removedOperation, addedOperation) <= differenceInPosition) {
				mapperSet.add(operationBodyMapper);
			}
			for(UMLOperationBodyMapper m : movedMethodsInDifferentPositionWithinFile) {
				int nonMappedElementsT2CallingAddedOperation = operationBodyMapper.nonMappedElementsT2CallingAddedOperation(List.of(m.getContainer2()));
				if(nonMappedElementsT2CallingAddedOperation > 0) {
					mapperSet.add(operationBodyMapper);
				}
			}
			for(UMLOperation operation : addedOperations) {
				int nonMappedElementsT2CallingAddedOperation = operationBodyMapper.nonMappedElementsT2CallingAddedOperation(List.of(operation));
				boolean nameMatch = operationBodyMapper.getContainer1().getName().contains(operationBodyMapper.getContainer2().getName()) ||
						operationBodyMapper.getContainer2().getName().contains(operationBodyMapper.getContainer1().getName());
				if(nameMatch && operationBodyMapper.nonMappedElementsT2() == 1 && nonMappedElementsT2CallingAddedOperation == 1 &&
						operationBodyMapper.getContainer2().stringRepresentation().size() == 3) {
					boolean callToNewClass = false;
					List<AbstractCodeFragment> nonMappedLeavesT2 = operationBodyMapper.getNonMappedLeavesT2();
					if(nonMappedLeavesT2.size() > 0) {
						AbstractCodeFragment nonMappedLeafT2 = nonMappedLeavesT2.get(0);
						AbstractCall call = nonMappedLeafT2.invocationCoveringEntireFragment();
						if(call == null) {
							call = nonMappedLeafT2.assignmentInvocationCoveringEntireStatement();
						}
						if(call != null && call.getExpression() != null) {
							String expression = call.getExpression();
							for(UMLAttribute attribute : nextClass.getAttributes()) {
								if(attribute.getName().equals(expression) && !originalClass.containsAttributeWithName(expression)) {
									if(modelDiff != null && (modelDiff.findClassInChildModel(attribute.getType().getClassType()) != null || modelDiff.partialModel())) {
										callToNewClass = true;
										break;
									}
								}
							}
						}
					}
					if(!callToNewClass) {
						mapperSet.add(operationBodyMapper);
					}
				}
			}
		}
		if(totalMappings.size() > 0) {
			int absoluteDifferenceInPosition = computeAbsoluteDifferenceInPositionWithinClass(removedOperation, addedOperation);
			if(singleUnmatchedStatementCallsAddedOperation(operationBodyMapper) &&
					relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) &&
					compatibleSignatures(removedOperation, addedOperation, absoluteDifferenceInPosition)) {
				mapperSet.add(operationBodyMapper);
			}
		}
		if (mappings == 0 && isPartOfMethodExtracted(removedOperation, addedOperation) && removedOperation.hasTestAnnotation() && addedOperation.hasTestAnnotation()) {
			int absoluteDifferenceInPosition = computeAbsoluteDifferenceInPositionWithinClass(removedOperation, addedOperation);
			if(removedOperation.isConstructor() == addedOperation.isConstructor() &&
					mappedElementsMoreThanNonMappedT2(mappings, operationBodyMapper) &&
					relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) &&
					removedOperation.testMethodCheck(addedOperation)) {
				mapperSet.add(operationBodyMapper);
			}
		}
		if (mappings == 0 && isPartOfMethodExtracted(removedOperation, addedOperation) && removedOperation.isConstructor() && addedOperation.isConstructor() && removedOperation.getName().equals(addedOperation.getName())) {
			int absoluteDifferenceInPosition = computeAbsoluteDifferenceInPositionWithinClass(removedOperation, addedOperation);
			if(relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) &&
					removedOperation.testMethodCheck(addedOperation)) {
				mapperSet.add(operationBodyMapper);
			}
		}
	}

	//a function of a TypeScript or JavaScript module is identified by its name, as the name is unique in the module,
	//i.e., ConnectStringInput({ connectionString, setConnectionStringError, setConnectionStringUrl }) -> ConnectStringInput({ connectionString, enableEditingConnectionString, ... })
	//with its useReducer state replaced by useState, leaving fewer mapped than non-mapped statements (compass 199d4255)
	//a function of a Rust module should also keep the parameters of the one version in the other, as the function may have moved to another module, while a new one took its name,
	//i.e., extract_decimal_digits_info(decimal, normalized) -> extract_decimal_digits_info(decimal) with most of its body extracted to count_digits (pydantic 5283870c),
	//but not migrate_imports(options, config, base_path, recursion_limit) -> migrate_imports(options, path, document, recursion_limit), as the former moved to yaml.rs (alacritty 3db09595)
	private boolean uniqueModuleFunctionName(UMLOperation removedOperation, UMLOperation addedOperation) {
		return originalClass instanceof UMLClass class1 && class1.isModule() && nextClass instanceof UMLClass class2 && class2.isModule() &&
				uniqueOperationName(removedOperation, addedOperation) &&
				((PathFileUtils.isTypeScriptFile(class1.getSourceFile()) && PathFileUtils.isTypeScriptFile(class2.getSourceFile())) ||
				(PathFileUtils.getLang(class1.getSourceFile()).equals(Constants.RUST) && PathFileUtils.getLang(class2.getSourceFile()).equals(Constants.RUST) &&
				(keptParameters(removedOperation, addedOperation) || keptParameters(addedOperation, removedOperation))));
	}

	private static boolean keptParameters(UMLOperation operation, UMLOperation otherOperation) {
		List<UMLParameter> parameters = operation.getParametersWithoutReturnType();
		List<UMLParameter> otherParameters = otherOperation.getParametersWithoutReturnType();
		return !parameters.isEmpty() && parameters.stream().allMatch(p -> otherParameters.stream().anyMatch(p::equalsIncludingName));
	}

	private boolean uniqueOperationName(UMLOperation removedOperation, UMLOperation addedOperation) {
		return originalClass.getOperations().stream().filter(o -> o.getName().equals(removedOperation.getName())).count() == 1 &&
				nextClass.getOperations().stream().filter(o -> o.getName().equals(addedOperation.getName())).count() == 1;
	}

	private static boolean sameDeclaredReturnType(UMLOperation removedOperation, UMLOperation addedOperation) {
		UMLParameter returnParameter1 = removedOperation.getReturnParameter();
		UMLParameter returnParameter2 = addedOperation.getReturnParameter();
		return returnParameter1 != null && returnParameter2 != null &&
				returnParameter1.getType() != null && !(returnParameter1.getType() instanceof InferredType) &&
				removedOperation.equalReturnParameter(addedOperation);
	}

	private boolean relativePositionCheck(int differenceInPosition, int absoluteDifferenceInPosition) {
		return absoluteDifferenceInPosition <= differenceInPosition || (removedOperations.size() == addedOperations.size() && removedOperations.size() == 1 && !originalClass.isTestClass() && !nextClass.isTestClass()) ||
				(removedOperations.size() - removedOperationDelegates == addedOperations.size() && removedOperations.size() - removedOperationDelegates == 1 && !originalClass.isTestClass() && !nextClass.isTestClass());
	}

	private void updateMapperSet(TreeSet<UMLOperationBodyMapper> mapperSet, UMLOperation removedOperation, UMLOperation operationInsideAnonymousClass, UMLOperation addedOperation, int differenceInPosition) throws RefactoringMinerTimedOutException {
		UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, operationInsideAnonymousClass, this);
		int mappings = operationBodyMapper.mappingsWithoutBlocks();
		if(mappings > 0) {
			int absoluteDifferenceInPosition = computeAbsoluteDifferenceInPositionWithinClass(removedOperation, addedOperation);
			if(exactMappings(operationBodyMapper)) {
				mapperSet.add(operationBodyMapper);
			}
			else if(mappedElementsMoreThanNonMappedT1AndT2(mappings, operationBodyMapper) &&
					relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) &&
					compatibleSignatures(removedOperation, addedOperation, absoluteDifferenceInPosition)) {
				mapperSet.add(operationBodyMapper);
			}
			else if(removedOperation.isConstructor() == addedOperation.isConstructor() &&
					mappedElementsMoreThanNonMappedT2(mappings, operationBodyMapper) &&
					relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) &&
					(isPartOfMethodExtracted(removedOperation, addedOperation) || isPartOfMethodMovedToExistingMethod(removedOperation, addedOperation))) {
				mapperSet.add(operationBodyMapper);
			}
			else if(removedOperation.isConstructor() == addedOperation.isConstructor() &&
					mappedElementsMoreThanNonMappedT1(mappings, operationBodyMapper) &&
					relativePositionCheck(differenceInPosition, absoluteDifferenceInPosition) &&
					(isPartOfMethodInlined(removedOperation, addedOperation) || isPartOfMethodMovedFromExistingMethod(removedOperation, addedOperation))) {
				mapperSet.add(operationBodyMapper);
			}
			else {
				for(MethodInvocationReplacement replacement : consistentMethodInvocationRenames.keySet()) {
					UMLOperationBodyMapper mapper = consistentMethodInvocationRenames.get(replacement);
					if(replacement.getInvokedOperationBefore().matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff) &&
							replacement.getInvokedOperationAfter().matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff)) {
						mapperSet.add(operationBodyMapper);
						break;
					}
				}
			}
		}
	}

	private boolean allStatementsMappedOrParameterized(UMLOperationBodyMapper operationBodyMapper) {
		int mappings = operationBodyMapper.mappingsWithoutBlocks();
		if(mappings > 0 && operationBodyMapper.nonMappedElementsT1() == 0 && operationBodyMapper.nonMappedElementsT2() == 0) {
			return true;
		}
		int nonMappedStatements1ThatCanBeIgnored = 0;
		int nonMappedStatements1 = 0;
		for(AbstractCodeFragment fragment1 : operationBodyMapper.getNonMappedLeavesT1()) {
			if(fragment1.countableStatement()) {
				for(String parameterName : operationBodyMapper.getParameterNameList2()) {
					if(fragment1.getVariableDeclaration(parameterName) != null) {
						nonMappedStatements1ThatCanBeIgnored++;
						break;
					}
				}
				nonMappedStatements1++;
			}
		}
		int nonMappedStatements2ThatCanBeIgnored = 0;
		int nonMappedStatements2 = 0;
		for(CompositeStatementObject composite2 : operationBodyMapper.getNonMappedInnerNodesT2()) {
			if(composite2.countableStatement()) {
				for(String parameterName : operationBodyMapper.getParameterNameList2()) {
					boolean matchFound = false;
					for(LeafExpression leafExpression : composite2.getVariables()) {
						if(leafExpression.getString().equals(parameterName)) {
							nonMappedStatements2ThatCanBeIgnored++;
							matchFound = true;
							break;
						}
					}
					if(matchFound) {
						break;
					}
				}
				nonMappedStatements2++;
			}
		}
		for(AbstractCodeFragment fragment2 : operationBodyMapper.getNonMappedLeavesT2()) {
			if(fragment2.countableStatement()) {
				for(String parameterName : operationBodyMapper.getParameterNameList2()) {
					boolean matchFound = false;
					for(LeafExpression leafExpression : fragment2.getVariables()) {
						if(leafExpression.getString().equals(parameterName)) {
							nonMappedStatements2ThatCanBeIgnored++;
							matchFound = true;
							break;
						}
					}
					if(matchFound) {
						break;
					}
				}
				nonMappedStatements2++;
			}
		}
		if(operationBodyMapper.exactMatches() > 0 && nonMappedStatements1 == nonMappedStatements1ThatCanBeIgnored && nonMappedStatements2 == nonMappedStatements2ThatCanBeIgnored) {
			return true;
		}
		return false;
	}

	private boolean matchingGetterSetterWithSameRenamePattern(UMLOperation removedOperation, UMLOperation addedOperation) {
		String setPrefix = "set";
		String getPrefix = "get";
		if(removedOperation.getName().startsWith(setPrefix) && addedOperation.getName().startsWith(setPrefix)) {
			String removedOperationSuffix = removedOperation.getName().substring(setPrefix.length());
			String addedOperationSuffix = addedOperation.getName().substring(setPrefix.length());
			for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
				if(mapper.getContainer1().getName().startsWith(getPrefix) && mapper.getContainer2().getName().startsWith(getPrefix)) {
					String container1Suffix = mapper.getContainer1().getName().substring(getPrefix.length());
					String container2Suffix = mapper.getContainer2().getName().substring(getPrefix.length());
					if(container1Suffix.equals(removedOperationSuffix) && container2Suffix.equals(addedOperationSuffix)) {
						return true;
					}
				}
			}
		}
		else if(removedOperation.getName().startsWith(getPrefix) && addedOperation.getName().startsWith(getPrefix)) {
			String removedOperationSuffix = removedOperation.getName().substring(getPrefix.length());
			String addedOperationSuffix = addedOperation.getName().substring(getPrefix.length());
			for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
				if(mapper.getContainer1().getName().startsWith(setPrefix) && mapper.getContainer2().getName().startsWith(setPrefix)) {
					String container1Suffix = mapper.getContainer1().getName().substring(setPrefix.length());
					String container2Suffix = mapper.getContainer2().getName().substring(setPrefix.length());
					if(container1Suffix.equals(removedOperationSuffix) && container2Suffix.equals(addedOperationSuffix)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean exactMappings(UMLOperationBodyMapper operationBodyMapper) {
		if(operationBodyMapper.allMappingsAreExactMatches()) {
			if(operationBodyMapper.nonMappedElementsT1() == 0 && operationBodyMapper.nonMappedElementsT2() == 0)
				return true;
			else if(operationBodyMapper.nonMappedElementsT1() > 0 && operationBodyMapper.getNonMappedInnerNodesT1().size() == 0 && operationBodyMapper.nonMappedElementsT2() == 0) {
				int countableStatements = 0;
				int parameterizedVariableDeclarationStatements = 0;
				VariableDeclarationContainer addedOperation = operationBodyMapper.getContainer2();
				List<String> nonMappedLeavesT1 = new ArrayList<String>();
				for(AbstractCodeFragment statement : operationBodyMapper.getNonMappedLeavesT1()) {
					if(statement.countableStatement()) {
						nonMappedLeavesT1.add(statement.getString());
						for(String parameterName : addedOperation.getParameterNameList()) {
							if(statement.getVariableDeclaration(parameterName) != null) {
								parameterizedVariableDeclarationStatements++;
								break;
							}
						}
						countableStatements++;
					}
				}
				int nonMappedLeavesExactlyMatchedInTheBodyOfAddedOperation = 0;
				for(UMLOperation operation : addedOperations) {
					if(!operation.equals(addedOperation) && operation.getBody() != null) {
						for(AbstractCodeFragment statement : operation.getBody().getCompositeStatement().getLeaves()) {
							if(nonMappedLeavesT1.contains(statement.getString())) {
								nonMappedLeavesExactlyMatchedInTheBodyOfAddedOperation++;
							}
						}
					}
				}
				return (countableStatements == parameterizedVariableDeclarationStatements || countableStatements == nonMappedLeavesExactlyMatchedInTheBodyOfAddedOperation + parameterizedVariableDeclarationStatements) && countableStatements > 0;
			}
			else if(operationBodyMapper.nonMappedElementsT1() == 0 && operationBodyMapper.nonMappedElementsT2() > 0 && operationBodyMapper.getNonMappedInnerNodesT2().size() == 0) {
				int countableStatements = 0;
				int parameterizedVariableDeclarationStatements = 0;
				VariableDeclarationContainer removedOperation = operationBodyMapper.getContainer1();
				for(AbstractCodeFragment statement : operationBodyMapper.getNonMappedLeavesT2()) {
					if(statement.countableStatement()) {
						for(String parameterName : removedOperation.getParameterNameList()) {
							if(statement.getVariableDeclaration(parameterName) != null) {
								parameterizedVariableDeclarationStatements++;
								break;
							}
						}
						countableStatements++;
					}
				}
				return countableStatements == parameterizedVariableDeclarationStatements && countableStatements > 0;
			}
			else if((operationBodyMapper.nonMappedElementsT1() == 1 || operationBodyMapper.nonMappedElementsT2() == 1) &&
					operationBodyMapper.getNonMappedInnerNodesT1().size() == 0 && operationBodyMapper.getNonMappedInnerNodesT2().size() == 0) {
				AbstractCodeFragment statementUsingParameterAsInvoker1 = null;
				VariableDeclarationContainer removedOperation = operationBodyMapper.getContainer1();
				for(AbstractCodeFragment statement : operationBodyMapper.getNonMappedLeavesT1()) {
					if(statement.countableStatement()) {
						for(String parameterName : removedOperation.getParameterNameList()) {
							AbstractCall invocation = statement.invocationCoveringEntireFragment();
							if(invocation != null && invocation.getExpression() != null && invocation.getExpression().equals(parameterName)) {
								statementUsingParameterAsInvoker1 = statement;
								break;
							}
						}
					}
				}
				AbstractCodeFragment statementUsingParameterAsInvoker2 = null;
				VariableDeclarationContainer addedOperation = operationBodyMapper.getContainer2();
				for(AbstractCodeFragment statement : operationBodyMapper.getNonMappedLeavesT2()) {
					if(statement.countableStatement()) {
						for(String parameterName : addedOperation.getParameterNameList()) {
							AbstractCall invocation = statement.invocationCoveringEntireFragment();
							if(invocation != null && invocation.getExpression() != null && invocation.getExpression().equals(parameterName)) {
								statementUsingParameterAsInvoker2 = statement;
								break;
							}
						}
					}
				}
				if(statementUsingParameterAsInvoker1 != null && statementUsingParameterAsInvoker2 != null) {
					for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
						if(mapping.getFragment1() instanceof CompositeStatementObject && mapping.getFragment2() instanceof CompositeStatementObject) {
							CompositeStatementObject parent1 = (CompositeStatementObject)mapping.getFragment1();
							CompositeStatementObject parent2 = (CompositeStatementObject)mapping.getFragment2();
							if(parent1.getLeaves().contains(statementUsingParameterAsInvoker1) && parent2.getLeaves().contains(statementUsingParameterAsInvoker2)) {
								return true;
							}
						}
					}
				}
			}
		}
		return false;
	}

	//the removed operation's entire body is reproduced exactly in the added operation, which took its place between the same operations and grew around it
	private boolean bodyGrewAroundEntireRemovedBody(UMLOperation removedOperation, UMLOperation addedOperation, UMLOperationBodyMapper operationBodyMapper) {
		if(operationBodyMapper.nonMappedElementsT1() > 0 || operationBodyMapper.getMappings().isEmpty()) {
			return false;
		}
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			if(!mapping.isExact()) {
				return false;
			}
			//the body moved into an operation nested in the added operation
			for(UMLOperation nestedOperation : addedOperation.getNestedOperations()) {
				if(nestedOperation.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
					return false;
				}
			}
		}
		return operationsBeforeAndAfterMatch(removedOperation, addedOperation);
	}

	//the Kotlin when, if or try that is the value of a statement is modeled as a composite placed before the statement, so when neither is mapped
	//its elements are already counted with the statement, i.e., leakStatuses[0] = when (leakStatuses[0].status) { UNKNOWN -> ... } (leakcanary 01210bbb),
	//while the composites within the lambdas of the statement are not part of its value
	private static int compositesWithinValues(List<? extends AbstractCodeFragment> nonMappedLeaves, List<? extends AbstractCodeFragment> nonMappedInnerNodes, Constants LANG) {
		if(!LANG.equals(Constants.KOTLIN)) {
			return 0;
		}
		int count = 0;
		for(AbstractCodeFragment composite : nonMappedInnerNodes) {
			if(composite.countableStatement()) {
				for(AbstractCodeFragment leaf : nonMappedLeaves) {
					if(leaf.getLocationInfo().subsumes(composite.getLocationInfo()) &&
							leaf.getLambdas().stream().noneMatch(lambda -> lambda.getLocationInfo().subsumes(composite.getLocationInfo()))) {
						count++;
						break;
					}
				}
			}
		}
		return count;
	}

	//the mapped statements of the second operation that are, or are within, the given statements
	private static Set<AbstractCodeFragment> mappedStatements2(UMLOperationBodyMapper operationBodyMapper, Set<AbstractCodeFragment> statements) {
		Set<AbstractCodeFragment> mappedStatements = new LinkedHashSet<>();
		for(AbstractCodeFragment statement : statements) {
			for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
				if(statement.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
					mappedStatements.add(mapping.getFragment2());
				}
			}
		}
		return mappedStatements;
	}

	private boolean mappedElementsMoreThanNonMappedT1AndT2(int mappings, UMLOperationBodyMapper operationBodyMapper) {
		List<CompositeReplacement> composites = operationBodyMapper.getCompositeReplacements();
		int additionallyMatchedStatements1 = 0;
		int additionallyMatchedStatements2 = 0;
		for(CompositeReplacement composite : composites) {
			additionallyMatchedStatements1 += composite.getAdditionallyMatchedStatements1().size();
			additionallyMatchedStatements2 += composite.getAdditionallyMatchedStatements2().size();
		}
		Set<AbstractCodeFragment> nonMappedStatementToBeTolerated2 = new LinkedHashSet<>();
		Set<AbstractCodeFragment> mappedStatementsControlledByParameter2 = new LinkedHashSet<>();
		if(operationBodyMapper.getContainer2().hasParameterizedTestAnnotation()) {
			//only the statements within a composite are not executed by every row, while a statement with a conditional expression always is
			Set<AbstractCodeFragment> statementsControlledByParameter = operationBodyMapper.getContainer2().statementsControlledByParameter();
			statementsControlledByParameter.removeIf(statement -> !(statement instanceof CompositeStatementObject));
			for(AbstractCodeFragment statement : statementsControlledByParameter) {
				for(AbstractCodeFragment fragment2 : operationBodyMapper.getNonMappedLeavesT2()) {
					if(statement.getLocationInfo().subsumes(fragment2.getLocationInfo())) {
						nonMappedStatementToBeTolerated2.add(fragment2);
					}
				}
			}
			mappedStatementsControlledByParameter2.addAll(mappedStatements2(operationBodyMapper, statementsControlledByParameter));
		}
		if(mappedStatementsControlledByParameter2.size() > 0 && nonMappedStatementToBeTolerated2.size() > 0) {
			return true;
		}
		mappings += additionallyMatchedStatements1 + additionallyMatchedStatements2;
		int nonMappedElementsT1 = operationBodyMapper.nonMappedElementsT1() - additionallyMatchedStatements1 -
				compositesWithinValues(operationBodyMapper.getNonMappedLeavesT1(), operationBodyMapper.getNonMappedInnerNodesT1(), LANG1);
		int nonMappedElementsT2 = operationBodyMapper.nonMappedElementsT2() - additionallyMatchedStatements2 -
				compositesWithinValues(operationBodyMapper.getNonMappedLeavesT2(), operationBodyMapper.getNonMappedInnerNodesT2(), LANG2);
		int exactMappings = operationBodyMapper.exactMatches();
		if(operationBodyMapper.getContainer1() instanceof UMLOperation && operationBodyMapper.getContainer2() instanceof UMLOperation) {
			UMLParameter returnParameter1 = ((UMLOperation)operationBodyMapper.getContainer1()).getReturnParameter();
			UMLParameter returnParameter2 = ((UMLOperation)operationBodyMapper.getContainer2()).getReturnParameter();
			if(returnParameter1 != null && returnParameter2 != null) {
				UMLType returnType1 = returnParameter1.getType();
				UMLType returnType2 = returnParameter2.getType();
				boolean returnFound = false;
				if(returnType1.getClassType().equals("void") && !returnType2.getClassType().equals("void")) {
					for(AbstractCodeFragment fragment1 : operationBodyMapper.getNonMappedLeavesT1()) {
						if(fragment1.getString().equals(LANG1.RETURN_STATEMENT)) {
							returnFound = true;
							break;
						}
					}
				}
				if(!returnFound) {
					for(AbstractCodeFragment statement2 : operationBodyMapper.getNonMappedLeavesT2()) {
						if(statement2.getVariables().size() > 0 && statement2.getString().equals(LANG2.RETURN_SPACE + statement2.getVariables().get(0).getString() + LANG2.STATEMENT_TERMINATION)) {
							VariableDeclaration variableDeclaration2 = operationBodyMapper.getContainer2().getVariableDeclaration(statement2.getVariables().get(0).getString());
							if(variableDeclaration2 != null && variableDeclaration2.getType() != null && variableDeclaration2.getType().equals(returnType2)) {
								nonMappedElementsT2--;
							}
						}
					}
				}
			}
		}
		boolean operationsWithSameName = operationBodyMapper.getContainer1().getName().equals(operationBodyMapper.getContainer2().getName()) &&
				!operationBodyMapper.getContainer1().isConstructor() && !operationBodyMapper.getContainer2().isConstructor();
		int inExactWhenEntries = 0;
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			if((mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY) ||
					mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_STATEMENT)) &&
					!mapping.getFragment1().getString().replace("\s", "").equals(mapping.getFragment2().getString().replace("\s", ""))) {
				inExactWhenEntries++;
			}
			if(mapping.isIdenticalWithInlinedVariable() || mapping.isIdenticalWithExtractedVariable()) {
				for(Refactoring r : mapping.getRefactorings()) {
					if(r instanceof InlineVariableRefactoring) {
						nonMappedElementsT1--;
						if(operationsWithSameName)
							mappings++;
					}
					else if(r instanceof ExtractVariableRefactoring) {
						nonMappedElementsT2--;
						if(operationsWithSameName)
							mappings++;
					}
				}
			}
		}
		if(inExactWhenEntries > 0 && inExactWhenEntries == operationBodyMapper.getMappings().size()) {
			return false;
		}
		boolean identicalFixtureAnnotation = operationBodyMapper.getContainer1().identicalTextFixture(operationBodyMapper.getContainer2());
		boolean migrateToExpected = false;
		if(!operationBodyMapper.getContainer1().hasTestAnnotation() && operationBodyMapper.getContainer2().hasTestAnnotation()) {
			AbstractCodeFragment expectedException = null;
			for(UMLAnnotation annotation : operationBodyMapper.getContainer2().getAnnotations()) {
				if(annotation.getTypeName().equals("Test")) {
					for(String key : annotation.getMemberValuePairs().keySet()) {
						if(key.equals("expected")) {
							expectedException = annotation.getMemberValuePairs().get(key);
						}
					}
				}
			}
			if(expectedException == null) {
				for(AbstractCodeFragment fragment2 : operationBodyMapper.getNonMappedLeavesT2()) {
					AbstractCall call = fragment2.invocationCoveringEntireFragment();
					if(call != null && call.getName().equals("expect") && call.arguments().size() == 1) {
						List<LeafExpression> leafExpressions = fragment2.findExpression(call.arguments().get(0));
						if(leafExpressions.size() == 1) {
							expectedException = leafExpressions.get(0);
						}
					}
				}
			}
			if(expectedException != null) {
				for(CompositeStatementObject composite1 : operationBodyMapper.getNonMappedInnerNodesT1()) {
					if(composite1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
						for(VariableDeclaration declaration : composite1.getVariableDeclarations()) {
							if(declaration.getType() != null && expectedException.getString().equals(declaration.getType() + ".class")) {
								migrateToExpected = true;
							}
						}
					}
				}
			}
		}
		return operationBodyMapper.getMappings().size() > 100 ||
				(mappings > nonMappedElementsT1 && mappings > nonMappedElementsT2) ||
				(mappings > 0 && identicalFixtureAnnotation) ||
				(mappings > 0 && migrateToExpected) ||
				((operationsWithSameName || mappings > 10) && mappings >= nonMappedElementsT1 && mappings >= nonMappedElementsT2) ||
				(nonMappedElementsT1 == 0 && mappings > Math.floor(nonMappedElementsT2/2.0) && (!operationBodyMapper.involvesTestMethods() || removedOperations.size() == 1 || addedOperations.size() == 1)) ||
				(nonMappedElementsT2 == 0 && mappings > Math.floor(nonMappedElementsT1/2.0) && (!operationBodyMapper.involvesTestMethods() || removedOperations.size() == 1 || addedOperations.size() == 1) && !(this instanceof UMLClassMoveDiff)) ||
				(nonMappedElementsT1 == 0 && exactMappings >= Math.floor(nonMappedElementsT2/2.0) && operationBodyMapper.getContainer1().isConstructor() == operationBodyMapper.getContainer2().isConstructor()) ||
				(nonMappedElementsT1 <= 1 && exactMappings > 1 && exactMappings >= Math.floor(nonMappedElementsT2/2.0)) ||
				(nonMappedElementsT2 <= 1 && exactMappings > 1 && exactMappings >= Math.floor(nonMappedElementsT1/2.0)) ||
				(nonMappedElementsT2 == 0 && exactMappings > 0 && exactMappings >= Math.floor(nonMappedElementsT1/2.0) && operationBodyMapper.getNonMappedInnerNodesT1().size() == 0 && operationBodyMapper.getContainer1().isConstructor() == operationBodyMapper.getContainer2().isConstructor()) ||
				(nonMappedElementsT2 == 0 && exactMappings > 0 && operationBodyMapper.getParameterNameList1().size() > 0 &&
				operationBodyMapper.getParameterNameList1().equals(operationBodyMapper.getParameterNameList2()) &&
				operationBodyMapper.getContainer1().getParameterTypeList().equals(operationBodyMapper.getContainer2().getParameterTypeList()) &&
				operationBodyMapper.getContainer1().isConstructor() == operationBodyMapper.getContainer2().isConstructor()) ||
				(mappings == 1 && nonMappedElementsT1 + nonMappedElementsT2 == 1 && operationBodyMapper.getContainer1().getName().equals(operationBodyMapper.getContainer2().getName()));
	}

	private boolean mappedElementsMoreThanNonMappedT2(int mappings, UMLOperationBodyMapper operationBodyMapper) {
		int nonMappedElementsT2 = operationBodyMapper.nonMappedElementsT2();
		int nonMappedElementsT2CallingAddedOperation = operationBodyMapper.nonMappedElementsT2CallingAddedOperation(addedOperations);
		List<VariableDeclarationContainer> addedOperationsCalledByMappedElementsT2 = operationBodyMapper.addedOperationsCalledByMappedElementsT2(addedOperations);
		int mappedElementsT2CallingAddedOperation = addedOperationsCalledByMappedElementsT2.size();
		int nonMappedElementsT2WithoutThoseCallingAddedOperation = nonMappedElementsT2 - nonMappedElementsT2CallingAddedOperation;
		boolean matchFound = false;
		for(AbstractCodeFragment nonMappedLeafT1 : operationBodyMapper.getNonMappedLeavesT1()) {
			if(nonMappedLeafT1.getVariableDeclarations().size() > 0) {
				for(AbstractCodeFragment nonMappedLeafT2 : operationBodyMapper.getNonMappedLeavesT2()) {
					if(nonMappedLeafT1.getVariableDeclarations().toString().equals(nonMappedLeafT2.getVariableDeclarations().toString())) {
						mappings++;
						nonMappedElementsT2--;
						matchFound = true;
						break;
					}
				}
				if(matchFound) {
					break;
				}
			}
		}
		boolean extractedCodeFound = false;
		for(VariableDeclarationContainer addedOperation : addedOperationsCalledByMappedElementsT2) {
			if(addedOperation instanceof UMLOperation) {
				StatementObject returnedStatement = ((UMLOperation)addedOperation).singleReturnStatement();
				if(returnedStatement != null) {
					List<AbstractCall> callsT2 = returnedStatement.getMethodInvocations();
					for(AbstractCodeFragment nonMappedLeafT1 : operationBodyMapper.getNonMappedLeavesT1()) {
						List<AbstractCall> callsT1 = nonMappedLeafT1.getMethodInvocations();
						if(callsT2.size() > 0 && callsT1.containsAll(callsT2)) {
							extractedCodeFound = true;
							break;
						}
					}
				}
			}
		}
		return mappings > nonMappedElementsT2 || (mappings >= nonMappedElementsT2WithoutThoseCallingAddedOperation &&
				nonMappedElementsT2CallingAddedOperation + mappedElementsT2CallingAddedOperation >= nonMappedElementsT2WithoutThoseCallingAddedOperation && !operationBodyMapper.isAnonymousCollapse()) ||
				(operationBodyMapper.getMappings().size() > nonMappedElementsT2 && nonMappedElementsT2CallingAddedOperation > 0 &&
				operationBodyMapper.getContainer1().getClassName().equals(operationBodyMapper.getContainer2().getClassName())) ||
				(mappings > 0 && extractedCodeFound);
	}

	private boolean mappedElementsMoreThanNonMappedT1(int mappings, UMLOperationBodyMapper operationBodyMapper) {
		int nonMappedElementsT1 = operationBodyMapper.nonMappedElementsT1();
		int nonMappedElementsT1CallingRemovedOperation = operationBodyMapper.nonMappedElementsT1CallingRemovedOperation(removedOperations);
		int nonMappedElementsT1WithoutThoseCallingRemovedOperation = nonMappedElementsT1 - nonMappedElementsT1CallingRemovedOperation;
		boolean matchFound = false;
		for(AbstractCodeFragment nonMappedLeafT1 : operationBodyMapper.getNonMappedLeavesT1()) {
			if(nonMappedLeafT1.getVariableDeclarations().size() > 0) {
				for(AbstractCodeFragment nonMappedLeafT2 : operationBodyMapper.getNonMappedLeavesT2()) {
					if(nonMappedLeafT1.getVariableDeclarations().toString().equals(nonMappedLeafT2.getVariableDeclarations().toString())) {
						mappings++;
						nonMappedElementsT1--;
						matchFound = true;
						break;
					}
				}
				if(matchFound) {
					break;
				}
			}
		}
		return mappings > nonMappedElementsT1 || (mappings >= nonMappedElementsT1WithoutThoseCallingRemovedOperation &&
				nonMappedElementsT1CallingRemovedOperation >= nonMappedElementsT1WithoutThoseCallingRemovedOperation);
	}

	//the test renamed in place, right after the counterpart of the test before it, when the best mapper pairs it with another test
	//and the test in place has as many identical statements and leaves less of the added test unmatched,
	//i.e., TotalMissStat -> TotalMissIncrementsMissStat after PropagationOnLookupMiss -> PromotesToHotterTierOnColdHit,
	//not HashesOnceAndSharesTargetKeyAcrossTiers added further down, which reuses more of the old setup but leaves more of its own code unmatched
	private UMLOperationBodyMapper renamedTestInPlace(UMLOperationBodyMapper bestMapper, List<UMLOperationBodyMapper> mapperList) {
		if(!(bestMapper.getContainer1() instanceof UMLOperation removedTest) || !(bestMapper.getContainer2() instanceof UMLOperation bestAddedTest) ||
				!removedTest.hasTestAnnotation() || !bestAddedTest.hasTestAnnotation()) {
			return null;
		}
		UMLOperation testBefore1 = adjacentTest(removedTest, originalClass.getOperations(), -1);
		if(testBefore1 == null) {
			return null;
		}
		UMLOperation testBefore2 = null;
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			if(mapper.getContainer1() == testBefore1 && mapper.getContainer2() instanceof UMLOperation operation2) {
				testBefore2 = operation2;
				break;
			}
		}
		UMLOperation inPlace = testBefore2 != null ? adjacentTest(testBefore2, nextClass.getOperations(), 1) : null;
		if(inPlace == null || inPlace == bestAddedTest) {
			return null;
		}
		for(int i=1; i<mapperList.size(); i++) {
			UMLOperationBodyMapper mapper = mapperList.get(i);
			if(mapper.getContainer1() == removedTest && mapper.getContainer2() == inPlace && mapper.mappingsWithoutBlocks() > 0 &&
					mapper.exactMatches() >= bestMapper.exactMatches() && mapper.nonMappedElementsT2() < bestMapper.nonMappedElementsT2()) {
				return mapper;
			}
		}
		return null;
	}

	//the test before (-1) or after (1) the test among the tests of the operations, or null
	private static UMLOperation adjacentTest(UMLOperation test, List<UMLOperation> operations, int direction) {
		int index = operations.indexOf(test);
		if(index < 0) {
			return null;
		}
		for(int i = index + direction; i >= 0 && i < operations.size(); i += direction) {
			if(operations.get(i).hasTestAnnotation()) {
				return operations.get(i);
			}
		}
		return null;
	}

	private UMLOperationBodyMapper findBestMapper(TreeSet<UMLOperationBodyMapper> mapperSet) {
		List<UMLOperationBodyMapper> mapperList = new ArrayList<UMLOperationBodyMapper>(mapperSet);
		UMLOperationBodyMapper bestMapper = mapperSet.first();
		UMLOperationBodyMapper renamedInPlace = renamedTestInPlace(bestMapper, mapperList);
		if(renamedInPlace != null) {
			return renamedInPlace;
		}
		VariableDeclarationContainer bestMapperOperation1 = bestMapper.getContainer1();
		VariableDeclarationContainer bestMapperOperation2 = bestMapper.getContainer2();
		int bestCommonParameterTypes = bestMapperOperation1.commonParameterTypes(bestMapperOperation2).size();
		VariableDeclarationContainer secondBestMapperOperation1 = mapperList.size() > 1 ?  mapperList.get(1).getContainer1() : null;
		VariableDeclarationContainer secondBestMapperOperation2 = mapperList.size() > 1 ?  mapperList.get(1).getContainer2() : null;
		boolean secondBestMapperEqualSignatureWithCommonParameterTypes = secondBestMapperOperation1 != null && secondBestMapperOperation2 != null ?
				equalSignatureWithCommonParameterTypes(secondBestMapperOperation1, secondBestMapperOperation2) && !secondBestMapperOperation1.isConstructor() && !secondBestMapperOperation2.isConstructor() : false;
		int secondBestCommontParameterTypes = secondBestMapperOperation1 != null && secondBestMapperOperation2 != null ?
				secondBestMapperOperation1.commonParameterTypes(secondBestMapperOperation2).size() : 0;
		boolean identicalBodyWithOperation1OfTheBestMapper = identicalBodyWithAnotherAddedMethod(bestMapper);
		boolean identicalBodyWithOperation2OfTheBestMapper = identicalBodyWithAnotherRemovedMethod(bestMapper);
		boolean secondBestMapperHasIdenticalParameterTypes = secondBestMapperOperation1 != null && secondBestMapperOperation2 != null &&
				secondBestMapperOperation1.getParameterTypeList().equals(secondBestMapperOperation2.getParameterTypeList()) &&
				secondBestMapperOperation1.getParameterTypeList().size() > 0 && secondBestMapperOperation1.getName().equals(secondBestMapperOperation2.getName());
		//unless the best mapper has identical parameter types too, i.e., the variants of a C function in sibling preprocessor branches
		boolean bestMapperHasIdenticalParameterTypes = bestMapperOperation1.getParameterTypeList().equals(bestMapperOperation2.getParameterTypeList()) &&
				bestMapperOperation1.getParameterTypeList().size() > 0 && bestMapperOperation1.getName().equals(bestMapperOperation2.getName());
		if(secondBestMapperHasIdenticalParameterTypes && !bestMapperHasIdenticalParameterTypes) {
			return mapperList.get(1);
		}
		if(equalSignatureWithCommonParameterTypes(bestMapperOperation1, bestMapperOperation2) &&
				!(secondBestMapperEqualSignatureWithCommonParameterTypes && secondBestCommontParameterTypes > bestCommonParameterTypes) &&
				!identicalBodyWithOperation1OfTheBestMapper && !identicalBodyWithOperation2OfTheBestMapper) {
			return bestMapper;
		}
		for(int i=1; i<mapperList.size(); i++) {
			UMLOperationBodyMapper mapper = mapperList.get(i);
			boolean equalSignatureWithCommonParameterTypes = equalSignatureWithCommonParameterTypes(mapper.getContainer1(), mapper.getContainer2());
			if(checkForCalls(mapper) || equalSignatureWithCommonParameterTypes) {
				int commonParameterTypes = mapper.getContainer1().commonParameterTypes(mapper.getContainer2()).size();
				VariableDeclarationContainer operation2 = mapper.getContainer2();
				List<AbstractCall> operationInvocations2 = operation2.getAllOperationInvocations();
				boolean anotherMapperCallsOperation2OfTheBestMapper = false;
				for(AbstractCall invocation : operationInvocations2) {
					if(!(invocation instanceof MethodReference) && invocation.matchesOperation(bestMapper.getContainer2(), operation2, this, modelDiff) && !invocation.matchesOperation(bestMapper.getContainer1(), operation2, this, modelDiff) &&
							(!operationContainsMethodInvocationWithTheSameNameAndCommonArguments(invocation, removedOperations) || commonParameterTypes > bestCommonParameterTypes) &&
							(invocation.getExpression() == null || invocation.getExpression().equals(LANG2.THIS))) {
						boolean skip = false;
						for(UMLOperationBodyMapper m : operationBodyMapperList) {
							if(m.getContainer1().getName().equals(operation2.getName()) && !m.getContainer1().stringRepresentation().equals(m.getContainer2().stringRepresentation())) {
								List<AbstractCall> invocations1 = m.getContainer1().getAllOperationInvocations();
								for(AbstractCall inv : invocations1) {
									if(inv.matchesOperation(bestMapper.getContainer1(), m.getContainer1(), this, modelDiff)) {
										skip = true;
									}
								}
							}
						}
						if(!skip) {
							anotherMapperCallsOperation2OfTheBestMapper = true;
							extractMethodCandidates.add(bestMapper);
							break;
						}
					}
				}
				VariableDeclarationContainer operation1 = mapper.getContainer1();
				List<AbstractCall> operationInvocations1 = operation1.getAllOperationInvocations();
				boolean anotherMapperCallsOperation1OfTheBestMapper = false;
				for(AbstractCall invocation : operationInvocations1) {
					if(!(invocation instanceof MethodReference) && invocation.matchesOperation(bestMapper.getContainer1(), operation1, this, modelDiff) && !invocation.matchesOperation(bestMapper.getContainer2(), operation1, this, modelDiff) &&
							!operationContainsMethodInvocationWithTheSameNameAndCommonArguments(invocation, addedOperations) &&
							(invocation.getExpression() == null || invocation.getExpression().equals(LANG1.THIS))) {
						boolean skip = false;
						for(UMLOperationBodyMapper m : operationBodyMapperList) {
							if(m.getContainer2().getName().equals(operation1.getName()) && !m.getContainer1().stringRepresentation().equals(m.getContainer2().stringRepresentation())) {
								List<AbstractCall> invocations2 = m.getContainer2().getAllOperationInvocations();
								for(AbstractCall inv : invocations2) {
									if(inv.matchesOperation(bestMapper.getContainer2(), m.getContainer2(), this, modelDiff)) {
										skip = true;
									}
								}
							}
						}
						if(!skip) {
							anotherMapperCallsOperation1OfTheBestMapper = true;
							break;
						}
					}
				}
				if(anotherMapperCallsOperation2OfTheBestMapper || anotherMapperCallsOperation1OfTheBestMapper) {
					return mapper;
				}
			}
		}
		int consistentMethodInvocationRenameMismatchesForBestMapper = mismatchesConsistentMethodInvocationRename(bestMapper, consistentMethodInvocationRenames);
		if(consistentMethodInvocationRenameMismatchesForBestMapper > 0 && !exactMappings(bestMapper)) {
			boolean debatable = false;
			for(int i=1; i<mapperList.size(); i++) {
				UMLOperationBodyMapper mapper = mapperList.get(i);
				int consistentMethodInvocationRenameMismatchesForCurrentMapper = mismatchesConsistentMethodInvocationRename(mapper, consistentMethodInvocationRenames);
				if(consistentMethodInvocationRenameMismatchesForCurrentMapper < consistentMethodInvocationRenameMismatchesForBestMapper &&
						mapper.getContainer1().isConstructor() == mapper.getContainer2().isConstructor() &&
						mapper.getContainer1().isGetter() == mapper.getContainer2().isGetter()) {
					return mapper;
				}
				if(consistentMethodInvocationRenameMismatchesForCurrentMapper == consistentMethodInvocationRenameMismatchesForBestMapper) {
					debatable = true;
				}
			}
			if(debatable || mapperSet.size() == 1) {
				return null;
			}
		}
		consistentMethodInvocationRenameMismatchesForBestMapper = mismatchesConsistentMethodInvocationRename(bestMapper, getConsistentMethodInvocationRenamesInModel());
		if(mapperSet.size() > 1 && consistentMethodInvocationRenameMismatchesForBestMapper > 0 && !exactMappings(bestMapper)) {
			for(int i=1; i<mapperList.size(); i++) {
				UMLOperationBodyMapper mapper = mapperList.get(i);
				int consistentMethodInvocationRenameMismatchesForCurrentMapper = mismatchesConsistentMethodInvocationRename(mapper, getConsistentMethodInvocationRenamesInModel());
				if(consistentMethodInvocationRenameMismatchesForCurrentMapper < consistentMethodInvocationRenameMismatchesForBestMapper &&
						mapper.getContainer1().isConstructor() == mapper.getContainer2().isConstructor() &&
						mapper.getContainer1().isGetter() == mapper.getContainer2().isGetter() &&
						bestMapper.exactMatches() <= mapper.exactMatches()) {
					return mapper;
				}
			}
		}
		if(identicalBodyWithOperation2OfTheBestMapper || identicalBodyWithOperation1OfTheBestMapper) {
			for(MethodInvocationReplacement replacement : consistentMethodInvocationRenames.keySet()) {
				if(replacement.getInvokedOperationBefore().getName().equals(bestMapper.getContainer1().getName()) &&
						replacement.getInvokedOperationAfter().getName().equals(bestMapper.getContainer2().getName())) {
					return bestMapper;
				}
			}
			return null;
		}
		return bestMapper;
	}

	private boolean checkForCalls(UMLOperationBodyMapper mapper) {
		if(mapper.getMappings().size() > 1) {
			return true;
		}
		if(mapper.getMappings().size() == 1) {
			AbstractCodeMapping mapping = mapper.getMappings().iterator().next();
			AbstractCodeFragment fragment1 = mapping.getFragment1();
			AbstractCodeFragment fragment2 = mapping.getFragment2();
			AbstractCall call1 = fragment1.invocationCoveringEntireFragment();
			AbstractCall call2 = fragment2.invocationCoveringEntireFragment();
			if(call1 != null && call2 != null && call1.identicalExpression(call2) && call1.identicalName(call2)) {
				return true;
			}
			call1 = fragment1.creationCoveringEntireFragment();
			call2 = fragment2.creationCoveringEntireFragment();
			if(call1 != null && call2 != null && call1.identicalExpression(call2) && call1.identicalName(call2)) {
				return true;
			}
		}
		return false;
	}

	private boolean equalSignatureWithCommonParameterTypes(VariableDeclarationContainer operation1, VariableDeclarationContainer operation2) {
		return operation1.equalReturnParameter(operation2) &&
				operation1.getName().equals(operation2.getName()) &&
				operation1.commonParameterTypes(operation2).size() > 0;
	}

	private boolean identicalBodyWithAnotherAddedMethod(UMLOperationBodyMapper mapper) {
		VariableDeclarationContainer operation1 = mapper.getContainer1();
		List<String> stringRepresentation = operation1.stringRepresentation();
		// 3 corresponds to the opening and closing bracket of a method + a single statement
		if(stringRepresentation.size() > 3) {
			for(UMLOperation addedOperation : addedOperations) {
				if(!mapper.getContainer2().equals(addedOperation)) {
					OperationBody body = addedOperation.getBody();
					if(body != null && body.getBodyHashCode() == operation1.getBodyHashCode()) {
						return true;
					}
					else if(equalSignatureWithCommonParameterTypes(operation1, addedOperation)) {
						List<String> commonStatements = new ArrayList<String>();
						List<String> addedOperationStringRepresentation = addedOperation.stringRepresentation();
						for(String statement : addedOperationStringRepresentation) {
							if(!statement.equals(LANG2.OPEN_BLOCK) && !statement.equals(LANG2.CLOSE_BLOCK) && !statement.equals(LANG2.TRY) && !statement.startsWith("catch(") && !statement.startsWith(LANG2.CASE_SPACE) && !statement.startsWith("default :") &&
									!statement.equals(LANG2.RETURN_TRUE) && !statement.equals(LANG2.RETURN_FALSE) && !statement.equals(LANG2.RETURN_THIS) && !statement.equals(LANG2.RETURN_NULL) && !statement.equals(LANG2.RETURN_STATEMENT)) {
								if(stringRepresentation.contains(statement)) {
									commonStatements.add(statement);
								}
							}
						}
						if(commonStatements.size() > mapper.exactMatches()*2) {
							return true;
						}
					}
				}
			}
			if(nextClass.hasDeprecatedAnnotation() != originalClass.hasDeprecatedAnnotation()) {
				for(UMLClass addedClass : modelDiff.getAddedClasses()) {
					for(UMLOperation addedOperation : addedClass.getOperations()) {
						OperationBody body = addedOperation.getBody();
						List<String> parameterNameList = addedOperation.getParameterNameList();
						if(body != null && body.getBodyHashCode() == operation1.getBodyHashCode() &&
								parameterNameList.size() > 0 && parameterNameList.equals(mapper.getParameterNameList1())) {
							return true;
						}
					}
				}
			}
		}
		else if(stringRepresentation.size() == 3) {
			int counter = 0;
			for(UMLOperation addedOperation : addedOperations) {
				if(!mapper.getContainer2().equals(addedOperation)) {
					OperationBody body = addedOperation.getBody();
					List<String> parameterNameList = addedOperation.getParameterNameList();
					if(body != null && body.getBodyHashCode() == operation1.getBodyHashCode() &&
							parameterNameList.size() > 0 && parameterNameList.equals(mapper.getParameterNameList1())) {
						counter++;
					}
				}
			}
			if(nextClass.hasDeprecatedAnnotation() != originalClass.hasDeprecatedAnnotation()) {
				for(UMLClass addedClass : modelDiff.getAddedClasses()) {
					for(UMLOperation addedOperation : addedClass.getOperations()) {
						OperationBody body = addedOperation.getBody();
						List<String> parameterNameList = addedOperation.getParameterNameList();
						if(body != null && body.getBodyHashCode() == operation1.getBodyHashCode() &&
								parameterNameList.size() > 0 && parameterNameList.equals(mapper.getParameterNameList1())) {
							counter++;
						}
					}
				}
			}
			if(counter == 1 && !existingMapperWithIdenticalMapping(stringRepresentation.get(1))) {
				return true;
			}
		}
		return false;
	}

	private boolean identicalBodyWithAnotherRemovedMethod(UMLOperationBodyMapper mapper) {
		VariableDeclarationContainer operation2 = mapper.getContainer2();
		List<String> stringRepresentation = operation2.stringRepresentation();
		// 3 corresponds to the opening and closing bracket of a method + a single statement
		if(stringRepresentation.size() > 3) {
			for(UMLOperation removedOperation : removedOperations) {
				if(!mapper.getContainer1().equals(removedOperation)) {
					OperationBody body = removedOperation.getBody();
					if(body != null && body.getBodyHashCode() == operation2.getBodyHashCode()) {
						return true;
					}
					else if(equalSignatureWithCommonParameterTypes(removedOperation, operation2)) {
						List<String> commonStatements = new ArrayList<String>();
						List<String> removedOperationStringRepresentation = removedOperation.stringRepresentation();
						for(String statement : removedOperationStringRepresentation) {
							if(!statement.equals(LANG1.OPEN_BLOCK) && !statement.equals(LANG1.CLOSE_BLOCK) && !statement.equals(LANG1.TRY) && !statement.startsWith("catch(") && !statement.startsWith(LANG1.CASE_SPACE) && !statement.startsWith("default :") &&
									!statement.equals(LANG1.RETURN_TRUE) && !statement.equals(LANG1.RETURN_FALSE) && !statement.equals(LANG1.RETURN_THIS) && !statement.equals(LANG1.RETURN_NULL) && !statement.equals(LANG1.RETURN_STATEMENT)) {
								if(stringRepresentation.contains(statement)) {
									commonStatements.add(statement);
								}
							}
						}
						if(commonStatements.size() > mapper.exactMatches()*2) {
							return true;
						}
					}
				}
			}
			if(nextClass.hasDeprecatedAnnotation() != originalClass.hasDeprecatedAnnotation()) {
				for(UMLClass removedClass : modelDiff.getRemovedClasses()) {
					for(UMLOperation removedOperation : removedClass.getOperations()) {
						OperationBody body = removedOperation.getBody();
						List<String> parameterNameList = removedOperation.getParameterNameList();
						if(body != null && body.getBodyHashCode() == operation2.getBodyHashCode() &&
								parameterNameList.size() > 0 && parameterNameList.equals(mapper.getParameterNameList2())) {
							return true;
						}
					}
				}
			}
		}
		else if(stringRepresentation.size() == 3) {
			int counter = 0;
			for(UMLOperation removedOperation : removedOperations) {
				if(!mapper.getContainer1().equals(removedOperation)) {
					OperationBody body = removedOperation.getBody();
					List<String> parameterNameList = removedOperation.getParameterNameList();
					if(body != null && body.getBodyHashCode() == operation2.getBodyHashCode() &&
							parameterNameList.size() > 0 && parameterNameList.equals(mapper.getParameterNameList2())) {
						counter++;
					}
				}
			}
			if(nextClass.hasDeprecatedAnnotation() != originalClass.hasDeprecatedAnnotation()) {
				for(UMLClass removedClass : modelDiff.getRemovedClasses()) {
					for(UMLOperation removedOperation : removedClass.getOperations()) {
						OperationBody body = removedOperation.getBody();
						List<String> parameterNameList = removedOperation.getParameterNameList();
						if(body != null && body.getBodyHashCode() == operation2.getBodyHashCode() &&
								parameterNameList.size() > 0 && parameterNameList.equals(mapper.getParameterNameList2())) {
							counter++;
						}
					}
				}
			}
			if(counter == 1 && !existingMapperWithIdenticalMapping(stringRepresentation.get(1))) {
				return true;
			}
		}
		return false;
	}

	private boolean existingMapperWithIdenticalMapping(String stringRepresentation) {
		for(int i=operationBodyMapperList.size()-1; i>=0; i--) {
			UMLOperationBodyMapper mapper = operationBodyMapperList.get(i);
			for(AbstractCodeMapping mapping : mapper.getExactMatches()) {
				if(mapping.getFragment1().getString().equals(stringRepresentation) ||
						mapping.getFragment2().getString().equals(stringRepresentation)) {
					return true;
				}
			}
		}
		return false;
	}

	private int mismatchesConsistentMethodInvocationRename(UMLOperationBodyMapper mapper, Map<MethodInvocationReplacement, UMLOperationBodyMapper> map) {
		int mismatchCount = 0;
		List<UMLType> parameterTypeList1 = mapper.getContainer1().getParameterTypeList();
		List<UMLType> parameterTypeList2 = mapper.getContainer2().getParameterTypeList();
		boolean equalParameterTypes = parameterTypeList1.equals(parameterTypeList2) && parameterTypeList1.size() > 0;
		for(MethodInvocationReplacement rename : map.keySet()) {
			UMLOperationBodyMapper referringMapper = map.get(rename);
			AbstractCall callBefore = rename.getInvokedOperationBefore();
			AbstractCall callAfter = rename.getInvokedOperationAfter();
			if(equalParameterTypes && callBefore.arguments().size() != callAfter.arguments().size()) {
				continue;
			}
			if(callBefore.matchesOperation(mapper.getContainer1(), referringMapper.getContainer1(), this, modelDiff) &&
					!callAfter.matchesOperation(mapper.getContainer2(), referringMapper.getContainer2(), this, modelDiff)) {
				mismatchCount++;
			}
			else if(!callBefore.matchesOperation(mapper.getContainer1(), referringMapper.getContainer1(), this, modelDiff) &&
					callAfter.matchesOperation(mapper.getContainer2(), referringMapper.getContainer2(), this, modelDiff)) {
				mismatchCount++;
			}
		}
		return mismatchCount;
	}

	private boolean operationContainsMethodInvocationWithTheSameNameAndCommonArguments(AbstractCall invocation, List<UMLOperation> operations) {
		for(UMLOperation operation : operations) {
			List<AbstractCall> operationInvocations = operation.getAllOperationInvocations();
			for(AbstractCall operationInvocation : operationInvocations) {
				Set<String> argumentIntersection = new LinkedHashSet<String>(operationInvocation.arguments());
				argumentIntersection.retainAll(invocation.arguments());
				if(operationInvocation.getName().equals(invocation.getName()) && !argumentIntersection.isEmpty()) {
					return true;
				}
				else if(argumentIntersection.size() > 0 && argumentIntersection.size() == invocation.arguments().size() &&
						!operationInvocation.getName().contains(invocation.getName()) && !invocation.getName().contains(operationInvocation.getName())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean singleUnmatchedStatementCallsAddedOperation(UMLOperationBodyMapper operationBodyMapper) {
		List<AbstractCodeFragment> nonMappedLeavesT1 = operationBodyMapper.getNonMappedLeavesT1();
		List<AbstractCodeFragment> nonMappedLeavesT2 = operationBodyMapper.getNonMappedLeavesT2();
		if(nonMappedLeavesT1.size() == 1 && nonMappedLeavesT2.size() == 1) {
			AbstractCodeFragment statementT2 = nonMappedLeavesT2.get(0);
			AbstractCall invocationT2 = statementT2.invocationCoveringEntireFragment();
			if(invocationT2 != null) {
				for(UMLOperation addedOperation : addedOperations) {
					if(invocationT2.matchesOperation(addedOperation, operationBodyMapper.getContainer2(), this, modelDiff)) {
						AbstractCodeFragment statementT1 = nonMappedLeavesT1.get(0);
						AbstractCall invocationT1 = statementT1.invocationCoveringEntireFragment();
						if(invocationT1 != null && addedOperation.getAllOperationInvocations().contains(invocationT1)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private boolean compatibleSignatures(UMLOperation removedOperation, UMLOperation addedOperation, int absoluteDifferenceInPosition) {
		if(addedOperation.compatibleSignature(removedOperation)) {
			return true;
		}
		//the only operations with their name in both classes, i.e., memcg_charge_kernel_stack(struct task_struct *tsk) -> memcg_charge_kernel_stack(struct vm_struct *vm)
		if(removedOperation.getName().equals(addedOperation.getName()) && !removedOperation.isConstructor() &&
				uniqueName(removedOperation, originalClass.getOperations()) && uniqueName(addedOperation, nextClass.getOperations())) {
			return true;
		}
		if(absoluteDifferenceInPosition == 0 || operationsBeforeOrAfterMatch(removedOperation, addedOperation)) {
			if(!gettersWithDifferentReturnType(removedOperation, addedOperation)) {
				if(addedOperation.getParameterTypeList().equals(removedOperation.getParameterTypeList()) || addedOperation.normalizedNameDistance(removedOperation) <= MAX_OPERATION_NAME_DISTANCE) {
					return true;
				}
				else if(addedOperation.isSetter() && removedOperation.isSetter() && sameAttributeIndex(removedOperation, addedOperation)) {
					return true;
				}
				else if(addedOperation.hasTestAnnotation() && removedOperation.hasTestAnnotation()) {
					return true;
				}
			}
		}
		return false;
	}

	//the operation in the same position, whose statements are all mapped and differ only in the renamed parameters and attributes,
	//i.e., static void free_thread_info(struct thread_info *ti) { kmem_cache_free(thread_info_cache, ti); }
	//-> static void free_stack(unsigned long *stack) { kmem_cache_free(thread_stack_cache, stack); } (linux b235beea)
	private boolean bodyChangedOnlyByRenames(UMLOperation removedOperation, UMLOperation addedOperation, UMLOperationBodyMapper mapper, int absoluteDifferenceInPosition) {
		List<String> parameterNames1 = removedOperation.getParameterNameList();
		List<String> parameterNames2 = addedOperation.getParameterNameList();
		//the body of a getter or setter is its attribute, so a replaced attribute is another getter or setter,
		//i.e., downstreamNodes() { return downstreamNodes; } pulled up and leftMergeNode() { return leftMergeNode; } moved in (crate 72b53483)
		if(removedOperation.isGetter() || addedOperation.isGetter() || removedOperation.isSetter() || addedOperation.isSetter()) {
			return false;
		}
		if(absoluteDifferenceInPosition != 0 || parameterNames1.size() != parameterNames2.size() || mapper.getMappings().isEmpty() ||
				mapper.nonMappedElementsT1() > 0 || mapper.nonMappedElementsT2() > 0) {
			return false;
		}
		Set<Replacement> replacements = mapper.getReplacements();
		if(replacements.isEmpty()) {
			return false;
		}
		for(Replacement replacement : replacements) {
			int index = parameterNames1.indexOf(replacement.getBefore());
			boolean renamedParameter = index != -1 && parameterNames2.indexOf(replacement.getAfter()) == index;
			boolean renamedAttribute = originalClass.containsAttributeWithName(replacement.getBefore()) && !nextClass.containsAttributeWithName(replacement.getBefore()) &&
					nextClass.containsAttributeWithName(replacement.getAfter()) && !originalClass.containsAttributeWithName(replacement.getAfter());
			if(!renamedParameter && !renamedAttribute) {
				return false;
			}
		}
		return true;
	}

	private static boolean uniqueName(UMLOperation operation, List<UMLOperation> operations) {
		for(UMLOperation other : operations) {
			if(other != operation && other.getName().equals(operation.getName())) {
				return false;
			}
		}
		return true;
	}

	private boolean gettersWithDifferentReturnType(UMLOperation removedOperation, UMLOperation addedOperation) {
		//a getter without a declared return type has no type to compare, i.e., getRoomTimelineFilterComponent() in JavaScript (matrix-js-sdk 17dc1bda)
		if(removedOperation.isGetter() && addedOperation.isGetter() && removedOperation.getReturnParameter() != null && addedOperation.getReturnParameter() != null) {
			UMLType type1 = removedOperation.getReturnParameter().getType();
			UMLType type2 = addedOperation.getReturnParameter().getType();
			if(!removedOperation.equalReturnParameter(addedOperation) && !type1.compatibleTypes(type2) && !sameAttributeIndex(removedOperation, addedOperation)) {
				return true;
			}
		}
		return false;
	}

	private boolean sameAttributeIndex(UMLOperation removedOperation, UMLOperation addedOperation) {
		List<String> variables1 = removedOperation.getAllVariables();
		int index1 = -1;
		if(variables1.size() > 0) {
			int count = 0;
			for(UMLAttribute attribute : originalClass.getAttributes()) {
				if(attribute.getName().equals(variables1.get(0)) || variables1.get(0).equals(LANG1.THIS_DOT + attribute.getName())) {
					index1 = count;
					break;
				}
				count++;
			}
		}
		List<String> variables2 = addedOperation.getAllVariables();
		int index2 = -1;
		if(variables2.size() > 0) {
			int count = 0;
			for(UMLAttribute attribute : nextClass.getAttributes()) {
				if(attribute.getName().equals(variables2.get(0)) || variables2.get(0).equals(LANG2.THIS_DOT + attribute.getName())) {
					index2 = count;
					break;
				}
				count++;
			}
		}
		boolean sameAttributeIndex = index1 == index2 && index1 != -1;
		return sameAttributeIndex;
	}

	private boolean operationsBeforeAndAfterMatch(UMLOperation removedOperation, UMLOperation addedOperation) {
		UMLOperation operationBefore1 = null;
		UMLOperation operationAfter1 = null;
		List<UMLOperation> originalClassOperations = originalClass.getOperations();
		for(int i=0; i<originalClassOperations.size(); i++) {
			UMLOperation current = originalClassOperations.get(i);
			if(current.equals(removedOperation)) {
				if(i>0) {
					operationBefore1 = originalClassOperations.get(i-1);
				}
				if(i<originalClassOperations.size()-1) {
					operationAfter1 = originalClassOperations.get(i+1);
				}
			}
		}
		
		UMLOperation operationBefore2 = null;
		UMLOperation operationAfter2 = null;
		List<UMLOperation> nextClassOperations = nextClass.getOperations();
		for(int i=0; i<nextClassOperations.size(); i++) {
			UMLOperation current = nextClassOperations.get(i);
			if(current.equals(addedOperation)) {
				if(i>0) {
					operationBefore2 = nextClassOperations.get(i-1);
				}
				if(i<nextClassOperations.size()-1) {
					operationAfter2 = nextClassOperations.get(i+1);
				}
			}
		}
		
		boolean operationsBeforeMatch = false;
		if(operationBefore1 != null && operationBefore2 != null) {
			operationsBeforeMatch = (operationBefore1.equalReturnParameter(operationBefore2) && operationBefore1.getName().equals(operationBefore2.getName()))
					|| (matchingDataProviderAnnotation(removedOperation, operationBefore1) && matchingDataProviderAnnotation(addedOperation, operationBefore2))
					|| mapperListContainsMapper(operationBefore1, operationBefore2);
		}
		else if(operationBefore1 == null && operationBefore2 == null) {
			//both operations are in the first position
			operationsBeforeMatch = true;
		}
		
		boolean operationsAfterMatch = false;
		if(operationAfter1 != null && operationAfter2 != null) {
			operationsAfterMatch = (operationAfter1.equalReturnParameter(operationAfter2) && operationAfter1.getName().equals(operationAfter2.getName()))
					|| (matchingDataProviderAnnotation(removedOperation, operationAfter1) && matchingDataProviderAnnotation(addedOperation, operationAfter2));
		}
		else if(operationAfter1 == null && operationAfter2 == null) {
			//both operations are in the last position
			operationsAfterMatch = true;
		}
		
		return operationsBeforeMatch && operationsAfterMatch;
	}

	private boolean operationsBeforeOrAfterMatch(UMLOperation removedOperation, UMLOperation addedOperation) {
		UMLOperation operationBefore1 = null;
		UMLOperation operationAfter1 = null;
		List<UMLOperation> originalClassOperations = originalClass.getOperations();
		for(int i=0; i<originalClassOperations.size(); i++) {
			UMLOperation current = originalClassOperations.get(i);
			if(current.equals(removedOperation)) {
				if(i>0) {
					operationBefore1 = originalClassOperations.get(i-1);
				}
				if(i<originalClassOperations.size()-1) {
					operationAfter1 = originalClassOperations.get(i+1);
				}
			}
		}
		
		UMLOperation operationBefore2 = null;
		UMLOperation operationAfter2 = null;
		List<UMLOperation> nextClassOperations = nextClass.getOperations();
		for(int i=0; i<nextClassOperations.size(); i++) {
			UMLOperation current = nextClassOperations.get(i);
			if(current.equals(addedOperation)) {
				if(i>0) {
					operationBefore2 = nextClassOperations.get(i-1);
				}
				if(i<nextClassOperations.size()-1) {
					operationAfter2 = nextClassOperations.get(i+1);
				}
			}
		}
		
		boolean operationsBeforeMatch = false;
		if(operationBefore1 != null && operationBefore2 != null) {
			operationsBeforeMatch = (operationBefore1.equalReturnParameter(operationBefore2) && operationBefore1.getName().equals(operationBefore2.getName()))
					|| (matchingDataProviderAnnotation(removedOperation, operationBefore1) && matchingDataProviderAnnotation(addedOperation, operationBefore2));
		}
		else if(operationBefore1 == null && operationBefore2 == null && !removedOperation.isConstructor() && !addedOperation.isConstructor()) {
			//both operations are in the first position
			operationsBeforeMatch = true;
		}
		
		boolean operationsAfterMatch = false;
		if(operationAfter1 != null && operationAfter2 != null) {
			operationsAfterMatch = (operationAfter1.equalReturnParameter(operationAfter2) && operationAfter1.getName().equals(operationAfter2.getName()))
					|| (matchingDataProviderAnnotation(removedOperation, operationAfter1) && matchingDataProviderAnnotation(addedOperation, operationAfter2));
		}
		else if(operationAfter1 == null && operationAfter2 == null) {
			//both operations are in the last position
			operationsAfterMatch = true;
		}
		
		return operationsBeforeMatch || operationsAfterMatch;
	}

	private boolean matchingDataProviderAnnotation(UMLOperation operation1, UMLOperation operation2) {
		UMLAnnotation testAnnotation = null;
		UMLAnnotation dataProviderAnnotation = null;
		if(operation1.hasTestAnnotation() && operation2.hasDataProviderAnnotation()) {
			List<UMLAnnotation> annotations1 = operation1.getAnnotations();
			for(UMLAnnotation annotation1 : annotations1) {
				if(annotation1.getTypeName().equals("Test")) {
					testAnnotation = annotation1;
					break;
				}
			}
			List<UMLAnnotation> annotations2 = operation2.getAnnotations();
			for(UMLAnnotation annotation2 : annotations2) {
				if(annotation2.getTypeName().equals("DataProvider")) {
					dataProviderAnnotation = annotation2;
					break;
				}
			}
		}
		else if(operation2.hasTestAnnotation() && operation1.hasDataProviderAnnotation()) {
			List<UMLAnnotation> annotations2 = operation2.getAnnotations();
			for(UMLAnnotation annotation2 : annotations2) {
				if(annotation2.getTypeName().equals("Test")) {
					testAnnotation = annotation2;
					break;
				}
			}
			List<UMLAnnotation> annotations1 = operation1.getAnnotations();
			for(UMLAnnotation annotation1 : annotations1) {
				if(annotation1.getTypeName().equals("DataProvider")) {
					dataProviderAnnotation = annotation1;
					break;
				}
			}
		}
		if(testAnnotation != null && dataProviderAnnotation != null) {
			Map<String, AbstractExpression> testMemberValuePairs = testAnnotation.getMemberValuePairs();
			if(testMemberValuePairs.containsKey("dataProvider")) {
				Map<String, AbstractExpression> dataProviderMemberValuePairs = dataProviderAnnotation.getMemberValuePairs();
				if(dataProviderMemberValuePairs.containsKey("name")) {
					return testMemberValuePairs.get("dataProvider").getExpression().equals(dataProviderMemberValuePairs.get("name").getExpression());
				}
			}
		}
		return false;
	}

	protected boolean containCallToOperation(VariableDeclarationContainer calledOperation, VariableDeclarationContainer callerOperation) {
		for(AbstractCall invocation : callerOperation.getAllOperationInvocations()) {
			if(invocation.matchesOperation(calledOperation, callerOperation, this, modelDiff)) {
				return true;
			}
		}
		return false;
	}

	private boolean existingMapperDelegatesToAddedOperation(UMLOperation addedOperation) {
		for(UMLOperationBodyMapper mapper : this.operationBodyMapperList) {
			AbstractCall call = mapper.getContainer2().isDelegate();
			if(call != null && call.matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff) &&
					mapper.getContainer1().isDelegate() == null && mapper.getContainer1().stringRepresentation().size() > 4) {
				return true;
			}
		}
		return false;
	}

	protected List<UMLOperationBodyMapper> checkForExtractedOperations() throws RefactoringMinerTimedOutException {
		List<UMLOperationBodyMapper> allMappers = new ArrayList<>(getOperationBodyMapperListIncludingNestedMappersInAnonymousClassDiffs());
		//the helpers extracted from a split method, i.e., mockStreamWithReadFully() called by the tests split from testReadRangeFromByteBufferPositionedReadable() (hadoop ba7faf90)
		for(Refactoring r : refactorings) {
			if(r instanceof SplitOperationRefactoring split) {
				allMappers.addAll(split.getMappers());
			}
		}
		return checkForExtractedOperations(allMappers);
	}

	//an added method called by a mapped statement instead of a removed function of the same file with an equivalent body is the moved function, not an extracted method,
	//i.e., expandIncludeAll.call(this, options) -> this._expandIncludeAll.call(this, options) for var expandIncludeAll = Model.$expandIncludeAll = function(options) {...} (sequelize d2545644)
	private boolean calledInsteadOfEquivalentRemovedFunction(UMLOperationBodyMapper mapper, UMLOperation addedOperation) {
		if(modelDiff == null) {
			return false;
		}
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			AbstractCall call1 = mapping.getFragment1().invocationCoveringEntireFragment();
			AbstractCall call2 = mapping.getFragment2().invocationCoveringEntireFragment();
			if(call1 != null && call2 != null && !call1.getName().equals(call2.getName()) && call2.matchesOperation(addedOperation, mapper.getContainer2(), this, modelDiff)) {
				for(UMLOperation removedOperation : modelDiff.getRemovedOperationsInFile(addedOperation.getLocationInfo().getFilePath())) {
					if(!removedOperation.getClassName().equals(addedOperation.getClassName()) && call1.matchesOperation(removedOperation, mapper.getContainer1(), this, modelDiff) &&
							ReplacementAlgorithm.equivalentBodies(removedOperation, addedOperation)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	protected List<UMLOperationBodyMapper> checkForExtractedOperations(List<UMLOperationBodyMapper> allMappers) throws RefactoringMinerTimedOutException {
		List<UMLOperation> operationsToBeRemoved = new ArrayList<UMLOperation>();
		List<UMLOperationBodyMapper> extractedOperationMappers = new ArrayList<UMLOperationBodyMapper>();
		Set<UMLOperationBodyMapper> nestedFunctionMappers = new LinkedHashSet<>();
		List<UMLOperation> outerClassAddedOperations = new ArrayList<>();
		if(modelDiff != null && getNextClassName().contains(".")) {
			String outerClassName = getNextClassName().substring(0, getNextClassName().lastIndexOf("."));
			UMLClassBaseDiff outerClassDiff = modelDiff.getUMLClassDiff(outerClassName);
			if(outerClassDiff != null) {
				outerClassAddedOperations.addAll(outerClassDiff.getAddedOperations());
			}
		}
		List<UMLOperation> allAddedOperations = new ArrayList<>(addedOperations);
		allAddedOperations.addAll(addedNestedOperations);
		for(UMLOperation addedOp : addedOperations) {
			allAddedOperations.addAll(addedOp.getNestedOperations());
		}
		allAddedOperations.addAll(outerClassAddedOperations);
		//the custom getter of an added Kotlin property, whose reads call it, i.e., private val DatabaseDialect.isH2Oracle: Boolean get() = ... (Exposed deb65b96)
		for(UMLAttribute addedAttribute : addedAttributes) {
			if(addedAttribute.getCustomGetter().isPresent()) {
				allAddedOperations.add(addedAttribute.getCustomGetter().get());
			}
		}
		for(UMLOperationBodyMapper mapper : allMappers) {
			ExtractOperationDetection detection = new ExtractOperationDetection(mapper, allAddedOperations, this, modelDiff);
			List<UMLOperation> sortedAddedOperations = detection.getAddedOperationsSortedByCalls();
			for(UMLOperation addedOperation : sortedAddedOperations) {
				if(calledInsteadOfEquivalentRemovedFunction(mapper, addedOperation)) {
					continue;
				}
				List<ExtractOperationRefactoring> refs = detection.check(addedOperation);
				List<ExtractOperationRefactoring> discarded = new ArrayList<>();
				List<ExtractOperationRefactoring> duplicates = new ArrayList<>();
				List<ExtractOperationRefactoring> superSets = new ArrayList<>();
				List<ExtractOperationRefactoring> subSets = new ArrayList<>();
				if(refs.size() > 1) {
					for(ExtractOperationRefactoring refactoring : refs) {
						Set<AbstractCodeMapping> mappings = refactoring.getBodyMapper().getMappings();
						if(mappings.size() == 1) {
							AbstractCodeMapping mapping = mappings.iterator().next();
							if(!mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
								AbstractCall call1 = mapping.getFragment1().invocationCoveringEntireFragment();
								AbstractCall call2 = mapping.getFragment2().invocationCoveringEntireFragment();
								if(call1 != null && call2 != null && call1.getName().equals(refactoring.getExtractedOperation().getName()) &&
										call2.getName().equals(refactoring.getExtractedOperation().getName())) {
									discarded.add(refactoring);
								}
							}
						}
					}
				}
				for(ExtractOperationRefactoring refactoring : refs) {
					for(Refactoring r : refactorings) {
						if(r instanceof ExtractOperationRefactoring) {
							ExtractOperationRefactoring ex = (ExtractOperationRefactoring)r;
							if(ex.getBodyMapper().getMappings().equals(refactoring.getBodyMapper().getMappings())) {
								duplicates.add(refactoring);
							}
							else if(ex.toString().equals(refactoring.toString()) &&
									refactoring.getBodyMapper().getMappings().containsAll(ex.getBodyMapper().getMappings())) {
								superSets.add(refactoring);
								subSets.add(ex);
							}
						}
					}
				}
				if(discarded.equals(refs)) {
					discarded.clear();
				}
				for(ExtractOperationRefactoring refactoring : refs) {
					if(!discarded.contains(refactoring) && !duplicates.contains(refactoring)) {
						if(superSets.contains(refactoring)) {
							this.refactorings.removeAll(subSets);
						}
						CompositeStatementObject synchronizedBlock = refactoring.extractedFromSynchronizedBlock();
						if(synchronizedBlock != null) {
							refactoring.getBodyMapper().getParentMapper().getNonMappedInnerNodesT1().remove(synchronizedBlock);
						}
						refactorings.add(refactoring);
						UMLOperationBodyMapper operationBodyMapper = refactoring.getBodyMapper();
						if(operationBodyMapper.getOperation1() != null &&
								operationBodyMapper.getOperation1().getNestedOperations().size() > 0 &&
								operationBodyMapper.getOperation2() != null &&
								mapper.getOperation2().getNestedOperations().size() < operationBodyMapper.getOperation1().getNestedOperations().size() &&
								addedOperation.getNestedOperations().size() > 0) {
							nestedFunctionMappers.addAll(processNestedOperationsForExtractedMethod(operationBodyMapper.getOperation1().getNestedOperations(), addedOperation));
						}
						//the functions of a module are its nested functions, i.e., root() nested in create_app() extracted from the module statements
						else if(operationBodyMapper.getContainer1() instanceof ModuleContainer && addedOperation.getNestedOperations().size() > 0) {
							nestedFunctionMappers.addAll(processNestedOperationsForExtractedMethod(new ArrayList<>(removedOperations), addedOperation));
						}
						extractedOperationMappers.add(operationBodyMapper);
						mapper.addChildMapper(operationBodyMapper);
						if(mapper.getChildMappers().size() == 1 && mapper.getContainer1().getJavadoc() != null && mapper.getContainer2().getJavadoc() != null) {
							UMLOperationDiff signatureDiff = new UMLOperationDiff(operationBodyMapper);
							mapper.updateJavadocDiff(new UMLJavadocDiff(mapper.getContainer1().getJavadoc(), mapper.getContainer2().getJavadoc(), signatureDiff));
						}
						operationsToBeRemoved.add(addedOperation);
					}
				}
			}
		}
		operationBodyMapperList.addAll(nestedFunctionMappers);
		if(extractedOperationMappers.size() > 0) {
			MappingOptimizer optimizer = new MappingOptimizer(this);
			for(UMLOperationBodyMapper mapper : allMappers) {
				optimizer.optimizeDuplicateMappingsForExtract(mapper, refactorings);
				mapper.removeVariablesStoringResultOfExtractedMethods(this);
			}
		}
		Set<UMLOperationBodyMapper> zeroMappingMappers = new LinkedHashSet<UMLOperationBodyMapper>();
		for(UMLOperationBodyMapper operationBodyMapper : extractedOperationMappers) {
			if(operationBodyMapper.getMappings().size() == 0) {
				operationsToBeRemoved.remove(operationBodyMapper.getContainer2());
				zeroMappingMappers.add(operationBodyMapper);
			}
			else {
				processMapperRefactorings(operationBodyMapper, refactorings);
			}
		}
		addedOperations.removeAll(operationsToBeRemoved);
		extractedOperationMappers.removeAll(zeroMappingMappers);
		return extractedOperationMappers;
	}

	private Set<UMLOperationBodyMapper> processNestedOperationsForExtractedMethod(List<UMLOperation> operations1, UMLOperation operation2) throws RefactoringMinerTimedOutException {
		Set<UMLOperationBodyMapper> nestedMappers = new LinkedHashSet<>();
		for(UMLOperation operation : operations1) {
			UMLOperation operationWithTheSameSignature = operation2.nestedOperationWithTheSameSignatureIgnoringChangedTypes(operation, operations1);
			if(removedOperations.contains(operation) && operationWithTheSameSignature != null && !mapperListContainsOperation(operation, operationWithTheSameSignature)) {
				UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(operation, operationWithTheSameSignature, this);
				nestedMappers.add(mapper);
			}
		}
		return nestedMappers;
	}
}
