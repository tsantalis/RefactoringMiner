package gr.uom.java.xmi.diff;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.function.BiPredicate;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringMinerTimedOutException;

import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.FunctionType;
import gr.uom.java.xmi.ListCompositeType;
import gr.uom.java.xmi.PreprocessorBranch;
import gr.uom.java.xmi.ModuleContainer;
import gr.uom.java.xmi.UMLAnnotation;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.LocationInfoProvider;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import org.refactoringminer.util.PathFileUtils;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLPreprocessorStatement;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLEnumConstant;
import gr.uom.java.xmi.UMLInitializer;
import gr.uom.java.xmi.UMLJavadoc;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.InferredType;
import gr.uom.java.xmi.UMLTypeAlias;
import gr.uom.java.xmi.Visibility;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.decomposition.VariableReplacementAnalysis;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;
import gr.uom.java.xmi.diff.MoveCodeRefactoring.Type;

import static gr.uom.java.xmi.UMLAbstractClass.reactFunctionComponentNames;

public abstract class UMLClassBaseDiff extends UMLAbstractClassDiff implements Comparable<UMLClassBaseDiff> {
	//the replacements of a literal with another literal
	private static final Set<ReplacementType> LITERAL_REPLACEMENTS = Set.of(ReplacementType.STRING_LITERAL, ReplacementType.CHAR_LITERAL, ReplacementType.NUMBER_LITERAL, ReplacementType.BOOLEAN_LITERAL, ReplacementType.STRING_LITERAL_REPLACED_WITH_CHAR_LITERAL);

	private boolean visibilityChanged;
	private Visibility oldVisibility;
	private Visibility newVisibility;
	private boolean abstractionChanged;
	private boolean oldAbstraction;
	private boolean newAbstraction;
	private boolean staticChanged;
	private boolean finalChanged;
	private boolean superclassChanged;
	private UMLType oldSuperclass;
	private UMLType newSuperclass;
	private List<UMLType> addedImplementedInterfaces;
	private List<UMLType> removedImplementedInterfaces;
	private UMLImportListDiff importDiffList;
	private UMLTypeParameterListDiff typeParameterDiffList;
	private Optional<Pair<UMLType, UMLType>> implementedInterfaceBecomesSuperclass;
	private Optional<Pair<UMLType, UMLType>> superclassBecomesImplementedInterface;
	private Optional<Pair<UMLType, UMLType>> commonFunctionType;
	private Optional<UMLJavadocDiff> javadocDiff;
	private Optional<UMLJavadocDiff> packageDeclarationJavadocDiff;
	private Optional<UMLParameterListDiff> primaryConstructorParameterListDiff;
	private Optional<UMLTypeAliasListDiff> typeAliasListDiff;
	//the type aliases replaced with attributes of the same name, and the attributes replaced with type aliases, in the original and the next class,
	//i.e., ForwardRef: typing.TypeAlias = typing.ForwardRef -> ForwardRef = typing.ForwardRef
	private List<Pair<LocationInfoProvider, LocationInfoProvider>> typeAliasesReplacedWithAttributes = new ArrayList<>();
	private Optional<UMLNamedExportListDiff> namedExportListDiff;
	private Optional<UMLPreprocessorStatementListDiff> preprocessorStatementListDiff;
	private Optional<UMLForwardDeclarationListDiff> forwardDeclarationListDiff;
	private Optional<UMLProblemDeclarationListDiff> problemDeclarationListDiff;
	private Optional<UMLStaticAssertionDeclarationListDiff> staticAssertionDeclarationListDiff;
	private UMLCommentListDiff packageDeclarationCommentListDiff;

	//a field replaced by a same-named property whose getter returns a new field is not paired with the property: the attribute renames
	//pair it with the backing field it became, i.e., public float followingDuration; -> private float m_followingDuration;
	//public float followingDuration { get { return m_followingDuration; } set { m_followingDuration = value; } }
	protected boolean replacedByBackedProperty(UMLAttribute originalAttribute, UMLAttribute nextAttribute) {
		return backingField(originalAttribute, nextAttribute) != null;
	}

	//the added attributes, except the properties that replaced a same-named field of the class, which are not new members another class can move to,
	//i.e., the beatLength property of TargetData whose field beatLength became _beatLength, when the beatLength of Target is merged into a TargetData attribute
	public List<UMLAttribute> getAddedAttributesExceptFieldReplacements() {
		List<UMLAttribute> attributes = new ArrayList<>();
		for(UMLAttribute addedAttribute : addedAttributes) {
			UMLAttribute field = originalClass.attributeWithName(addedAttribute.getName());
			if(field == null || backingField(field, addedAttribute) == null) {
				attributes.add(addedAttribute);
			}
		}
		return attributes;
	}

	//whether an attribute diff pairs a field with the backing field of the same-named property that replaced it
	public boolean pairsFieldWithBackingField(UMLAttributeDiff attributeDiff) {
		UMLAttribute property = nextClass.attributeWithName(attributeDiff.getRemovedAttribute().getName());
		return property != null && backingField(attributeDiff.getRemovedAttribute(), property) == attributeDiff.getAddedAttribute();
	}

	//the new field returned by the getter of the property that replaced a same-named field, which the field became
	private UMLAttribute backingField(UMLAttribute originalAttribute, UMLAttribute nextAttribute) {
		if(!originalAttribute.getName().equals(nextAttribute.getName()) || originalAttribute.isProperty() || nextAttribute.getCustomGetter().isEmpty()) {
			return null;
		}
		String backingName = returnedAttributeName(nextAttribute.getCustomGetter().get());
		if(backingName == null || backingName.equals(nextAttribute.getName()) || originalClass.containsAttributeWithName(backingName)) {
			return null;
		}
		UMLAttribute backingField = nextClass.attributeWithName(backingName);
		return backingField != null && !backingField.isProperty() ? backingField : null;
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

	//a container whose body is only its default expression, i.e., the Kotlin function fun f() = e, while a Rust function has a default expression with its body
	private static boolean expressionBodied(VariableDeclarationContainer container) {
		return container.getDefaultExpression() != null && container.getBody() == null;
	}

	public UMLClassBaseDiff(UMLClass originalClass, UMLClass nextClass, UMLModelDiff modelDiff) {
		super(originalClass, nextClass, modelDiff);
		this.visibilityChanged = false;
		this.abstractionChanged = false;
		this.superclassChanged = false;
		this.addedImplementedInterfaces = new ArrayList<UMLType>();
		this.removedImplementedInterfaces = new ArrayList<UMLType>();
		this.implementedInterfaceBecomesSuperclass = Optional.empty();
		this.superclassBecomesImplementedInterface = Optional.empty();
		this.commonFunctionType = Optional.empty();
		this.namedExportListDiff = Optional.empty();
		if(originalClass.getJavadoc() != null && nextClass.getJavadoc() != null) {
			UMLJavadocDiff diff = new UMLJavadocDiff(originalClass.getJavadoc(), nextClass.getJavadoc());
			this.javadocDiff = Optional.of(diff);
		}
		else {
			this.javadocDiff = Optional.empty();
		}
		if(originalClass.getPackageDeclarationJavadoc() != null && nextClass.getPackageDeclarationJavadoc() != null) {
			UMLJavadocDiff diff = new UMLJavadocDiff(originalClass.getPackageDeclarationJavadoc(), nextClass.getPackageDeclarationJavadoc());
			this.packageDeclarationJavadocDiff = Optional.of(diff);
		}
		else {
			this.packageDeclarationJavadocDiff = Optional.empty();
		}
		this.typeAliasListDiff = Optional.empty();
		this.primaryConstructorParameterListDiff = Optional.empty();
		this.preprocessorStatementListDiff = Optional.empty();
		this.forwardDeclarationListDiff = Optional.empty();
		this.problemDeclarationListDiff = Optional.empty();
		this.staticAssertionDeclarationListDiff = Optional.empty();
		processImports();
	}

	public UMLClass getOriginalClass() {
		return (UMLClass) originalClass;
	}

	public UMLClass getNextClass() {
		return (UMLClass) nextClass;
	}

	public Optional<UMLJavadocDiff> getJavadocDiff() {
		return javadocDiff;
	}

	public Optional<UMLJavadocDiff> getPackageDeclarationJavadocDiff() {
		return packageDeclarationJavadocDiff;
	}

	public Optional<UMLParameterListDiff> getPrimaryConstructorParameterListDiff() {
		return primaryConstructorParameterListDiff;
	}

	public Optional<UMLTypeAliasListDiff> getTypeAliasListDiff() {
		return typeAliasListDiff;
	}

	public List<Pair<LocationInfoProvider, LocationInfoProvider>> getTypeAliasesReplacedWithAttributes() {
		return typeAliasesReplacedWithAttributes;
	}

	//a type alias of a class, whose name is not a type alias of the other class but an attribute that is not in the class of the type alias, and the reverse,
	//i.e., the explicit ForwardRef: typing.TypeAlias = typing.ForwardRef replaced with the assignment ForwardRef = typing.ForwardRef
	private void processTypeAliasesReplacedWithAttributes() {
		for(UMLTypeAlias typeAlias : getOriginalClass().getTypeAliasList()) {
			UMLAttribute attribute = attributeReplacingTypeAlias(typeAlias, getNextClass(), getOriginalClass());
			if(attribute != null) {
				typeAliasesReplacedWithAttributes.add(Pair.of(typeAlias, attribute));
			}
		}
		for(UMLTypeAlias typeAlias : getNextClass().getTypeAliasList()) {
			UMLAttribute attribute = attributeReplacingTypeAlias(typeAlias, getOriginalClass(), getNextClass());
			if(attribute != null) {
				typeAliasesReplacedWithAttributes.add(Pair.of(attribute, typeAlias));
			}
		}
	}

	private static UMLAttribute attributeReplacingTypeAlias(UMLTypeAlias typeAlias, UMLClass otherClass, UMLClass aliasClass) {
		for(UMLTypeAlias otherTypeAlias : otherClass.getTypeAliasList()) {
			if(otherTypeAlias.getNonQualifiedName().equals(typeAlias.getNonQualifiedName())) {
				return null;
			}
		}
		for(UMLAttribute attribute : aliasClass.getAttributes()) {
			if(attribute.getName().equals(typeAlias.getNonQualifiedName())) {
				return null;
			}
		}
		for(UMLAttribute attribute : otherClass.getAttributes()) {
			if(attribute.getName().equals(typeAlias.getNonQualifiedName())) {
				return attribute;
			}
		}
		return null;
	}

	public Optional<UMLNamedExportListDiff> getNamedExportListDiff() {
		return namedExportListDiff;
	}

	public UMLCommentListDiff getPackageDeclarationCommentListDiff() {
		if(packageDeclarationCommentListDiff == null)
			packageDeclarationCommentListDiff = new UMLCommentListDiff(getOriginalClass().getPackageDeclarationComments(), getNextClass().getPackageDeclarationComments());
		return packageDeclarationCommentListDiff;
	}

	public Map<MethodInvocationReplacement, UMLOperationBodyMapper> getConsistentMethodInvocationRenames() {
		return consistentMethodInvocationRenames;
	}

	protected void reportAddedOperation(UMLOperation umlOperation) {
		this.addedOperations.add(umlOperation);
	}

	protected void reportRemovedOperation(UMLOperation umlOperation) {
		this.removedOperations.add(umlOperation);
	}

	protected void reportAddedAttribute(UMLAttribute umlAttribute) {
		this.addedAttributes.add(umlAttribute);
	}

	protected void reportRemovedAttribute(UMLAttribute umlAttribute) {
		this.removedAttributes.add(umlAttribute);
	}

	//the operations of the class diff are processed before the other class diffs map their bodies, so that their calls can use the removed and added operations of this class
	private boolean operationsProcessed;

	public void processOperationsBeforeBodies() throws RefactoringMinerTimedOutException {
		processOperations();
		operationsProcessed = true;
	}

	//the operations paired by the body mappers, and the accessors of the paired properties, in both directions
	private Map<UMLOperation, UMLOperation> pairedOperations() {
		Map<UMLOperation, UMLOperation> pairs = new IdentityHashMap<>();
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			if(mapper.getContainer1() instanceof UMLOperation operation1 && mapper.getContainer2() instanceof UMLOperation operation2) {
				pairs.put(operation1, operation2);
				pairs.put(operation2, operation1);
			}
		}
		List<Pair<UMLAttribute, UMLAttribute>> attributePairs = new ArrayList<>(commonAtrributes);
		for(UMLAttributeDiff attributeDiff : attributeDiffList) {
			attributePairs.add(Pair.of(attributeDiff.getRemovedAttribute(), attributeDiff.getAddedAttribute()));
		}
		for(Pair<UMLAttribute, UMLAttribute> pair : attributePairs) {
			pairAccessors(pair.getLeft().getCustomGetter(), pair.getRight().getCustomGetter(), pairs);
			pairAccessors(pair.getLeft().getCustomSetter(), pair.getRight().getCustomSetter(), pairs);
		}
		return pairs;
	}

	//the methods replaced with the accessors of a property, i.e., GetLastVersion() and SetLastVersion(string version) -> LastVersion { get; set; } of C#,
	//fun getName(): String -> val name: String get() = ... of Kotlin, and String getName() of Java -> val name: String get() = ... of Kotlin,
	//and the reverse, the accessors of a property replaced with methods. A method fits the accessor by its signature (a getter takes no parameter and returns
	//the type of the property, a setter takes one parameter of that type), and its body is in the accessor: every statement of the method and of the accessor
	//is mapped, or is in a method extracted from the accessor, i.e., GetBooleanConfigValue(Keys.DONT_SHOW_ON_LOAD, false) for IsDontShowOnLoadEnabled().
	//Each method and each accessor is paired once, and a method that fits two accessors equally well, or the reverse, is not paired
	private List<UMLOperationBodyMapper> checkForMethodsReplacedWithProperties() throws RefactoringMinerTimedOutException {
		List<UMLOperationBodyMapper> mappers = new ArrayList<>();
		if(!propertyLanguage(LANG1) && !propertyLanguage(LANG2)) {
			return mappers;
		}
		List<PropertyCandidate> candidates = new ArrayList<>();
		if(propertyLanguage(LANG2) && !removedOperations.isEmpty()) {
			for(UMLAttribute property : nextClass.getAttributes()) {
				UMLAttribute originalProperty = findAttributeInOriginalClass(property.getName());
				addPropertyCandidates(property, originalProperty, property.getCustomGetter(), originalProperty != null ? originalProperty.getCustomGetter() : Optional.empty(), true, removedOperations, true, candidates);
				addPropertyCandidates(property, originalProperty, property.getCustomSetter(), originalProperty != null ? originalProperty.getCustomSetter() : Optional.empty(), false, removedOperations, true, candidates);
			}
		}
		if(propertyLanguage(LANG1) && !addedOperations.isEmpty()) {
			for(UMLAttribute property : originalClass.getAttributes()) {
				UMLAttribute nextProperty = findAttributeInNextClass(property.getName());
				addPropertyCandidates(property, nextProperty, property.getCustomGetter(), nextProperty != null ? nextProperty.getCustomGetter() : Optional.empty(), true, addedOperations, false, candidates);
				addPropertyCandidates(property, nextProperty, property.getCustomSetter(), nextProperty != null ? nextProperty.getCustomSetter() : Optional.empty(), false, addedOperations, false, candidates);
			}
		}
		candidates.sort((c1, c2) -> Integer.compare(c2.score, c1.score));
		Set<UMLOperation> paired = new HashSet<>();
		for(PropertyCandidate candidate : candidates) {
			if(paired.contains(candidate.method) || paired.contains(candidate.accessor)) {
				continue;
			}
			boolean tie = false;
			for(PropertyCandidate other : candidates) {
				if(other != candidate && other.score == candidate.score && (other.method.equals(candidate.method) || other.accessor.equals(candidate.accessor)) &&
						!paired.contains(other.method) && !paired.contains(other.accessor)) {
					tie = true;
					break;
				}
			}
			if(tie) {
				continue;
			}
			paired.add(candidate.method);
			paired.add(candidate.accessor);
			UMLOperationBodyMapper mapper = candidate.methodToProperty ?
					new UMLOperationBodyMapper(candidate.method, candidate.accessor, this) :
					new UMLOperationBodyMapper(candidate.accessor, candidate.method, this);
			mapper.processMovedComments();
			if(candidate.methodToProperty) {
				removedOperations.remove(candidate.method);
			}
			else {
				addedOperations.remove(candidate.method);
			}
			refactorings.add(new ReplaceMethodWithPropertyRefactoring(candidate.method, candidate.accessor, candidate.property, mapper, candidate.methodToProperty));
			mappers.add(mapper);
		}
		return mappers;
	}

	private static boolean propertyLanguage(Constants LANG) {
		return LANG.equals(Constants.CSHARP) || LANG.equals(Constants.KOTLIN);
	}

	private record PropertyCandidate(UMLOperation method, UMLOperation accessor, UMLAttribute property, boolean methodToProperty, int score) {}

	//the accessor of the property that the other version of the property does not have, paired with the methods that fit it
	private void addPropertyCandidates(UMLAttribute property, UMLAttribute otherProperty, Optional<UMLOperation> accessor, Optional<UMLOperation> otherAccessor, boolean getter,
			List<UMLOperation> methods, boolean methodToProperty, List<PropertyCandidate> candidates) throws RefactoringMinerTimedOutException {
		if(accessor.isEmpty() || otherAccessor.isPresent() || (otherProperty != null && otherProperty.isProperty() && (getter ? otherProperty.getCustomGetter() : otherProperty.getCustomSetter()).isPresent())) {
			return;
		}
		for(UMLOperation method : methods) {
			if(method.isConstructor() || method.getBody() == null || !fitsAccessor(method, property, getter)) {
				continue;
			}
			UMLOperationBodyMapper mapper = methodToProperty ? new UMLOperationBodyMapper(method, accessor.get(), this) : new UMLOperationBodyMapper(accessor.get(), method, this);
			int score = statementsInOtherContainer(mapper);
			if(score > 0) {
				candidates.add(new PropertyCandidate(method, accessor.get(), property, methodToProperty, score));
			}
		}
	}

	//the expressions of the extracted code replaced with parameters are the arguments of the call, i.e., Keys.DONT_SHOW_ON_LOAD replaced with name in
	//GetBooleanConfigValue(string name, bool defaultValue) is the argument of GetBooleanConfigValue(Keys.DONT_SHOW_ON_LOAD, false), and not an expression replaced with
	//the argument of the call, i.e., Keys.AUTO_REMOVE_VERTEX_COLORS -> Keys.DONT_SHOW_ON_LOAD for GetBooleanConfigValue(Keys.DONT_SHOW_ON_LOAD, false)
	private static boolean argumentsOfReplacedExpressions(ExtractOperationRefactoring extract) {
		Map<String, String> parameterToArgument = extract.getParameterToArgumentMap();
		for(Replacement replacement : extract.getReplacements()) {
			String argument = parameterToArgument.get(replacement.getAfter());
			if(argument != null && !argument.equals(replacement.getBefore())) {
				return false;
			}
			for(Map.Entry<String, String> entry : parameterToArgument.entrySet()) {
				if(!entry.getKey().equals(entry.getValue()) && entry.getValue().equals(replacement.getAfter())) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean declaresVariableOfMappedStatement(AbstractCodeFragment fragment, Set<AbstractCodeFragment> mappedFragments) {
		if(fragment.getVariableDeclarations().size() != 1) {
			return false;
		}
		String name = fragment.getVariableDeclarations().get(0).getVariableName();
		for(AbstractCodeFragment mapped : mappedFragments) {
			for(LeafExpression variable : mapped.getVariables()) {
				if(variable.getString().equals(name)) {
					return true;
				}
			}
		}
		return false;
	}

	//a getter takes no parameter and returns the type of the property, a setter takes one parameter of that type and returns nothing
	private static boolean fitsAccessor(UMLOperation method, UMLAttribute property, boolean getter) {
		List<UMLType> parameterTypes = method.getParameterTypeList();
		if(getter) {
			return parameterTypes.isEmpty() && !method.isVoid() && method.getReturnParameter() != null && sameType(method.getReturnParameter().getType(), property.getType());
		}
		return parameterTypes.size() == 1 && (method.isVoid() || method.getReturnParameter() == null) && sameType(parameterTypes.get(0), property.getType());
	}

	//the same type, also in Java and Kotlin, i.e., int and Int, or an inferred type of the property
	private static boolean sameType(UMLType type1, UMLType type2) {
		if(type1 == null || type2 == null || type1 instanceof InferredType || type2 instanceof InferredType) {
			return true;
		}
		return type1.equals(type2) || type1.equalClassType(type2) || type1.toString().equalsIgnoreCase(type2.toString());
	}

	//the statements of the first container in the second, mapped or in the methods extracted from the second, or 0 when a statement of either is in neither
	private int statementsInOtherContainer(UMLOperationBodyMapper mapper) throws RefactoringMinerTimedOutException {
		List<AbstractCodeFragment> unmapped1 = new ArrayList<>(mapper.getNonMappedLeavesT1());
		for(CompositeStatementObject composite : mapper.getNonMappedInnerNodesT1()) {
			if(!composite.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				unmapped1.add(composite);
			}
		}
		List<AbstractCodeFragment> unmapped2 = new ArrayList<>(mapper.getNonMappedLeavesT2());
		for(CompositeStatementObject composite : mapper.getNonMappedInnerNodesT2()) {
			if(!composite.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				unmapped2.add(composite);
			}
		}
		int mapped = mapper.mappingsWithoutBlocks();
		if(unmapped1.isEmpty() && unmapped2.isEmpty()) {
			return mapped;
		}
		if(unmapped1.isEmpty() || addedOperations.isEmpty()) {
			return 0;
		}
		Set<AbstractCodeFragment> extracted = new HashSet<>();
		Set<String> extractedNames = new HashSet<>();
		ExtractOperationDetection detection = new ExtractOperationDetection(mapper, new ArrayList<>(addedOperations), this, modelDiff);
		for(UMLOperation addedOperation : detection.getAddedOperationsSortedByCalls()) {
			for(ExtractOperationRefactoring extract : detection.check(addedOperation)) {
				if(!argumentsOfReplacedExpressions(extract)) {
					continue;
				}
				for(AbstractCodeMapping mapping : extract.getBodyMapper().getMappings()) {
					extracted.add(mapping.getFragment1());
				}
				extractedNames.add(addedOperation.getName());
			}
		}
		//a statement of the first container left out declares a variable of a mapped statement, i.e., var value = GetStringValue(enabled); of
		//EditorUserSettings.SetConfigValue(Keys.DONT_SHOW_ON_LOAD, value); whose value the extracted SetBooleanConfigValue(string name, bool value) computes
		Set<AbstractCodeFragment> mappedFragments = new HashSet<>(extracted);
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			mappedFragments.add(mapping.getFragment1());
		}
		if(mappedFragments.isEmpty()) {
			return 0;
		}
		int declarations = 0;
		for(AbstractCodeFragment fragment : unmapped1) {
			if(!extracted.contains(fragment)) {
				if(!declaresVariableOfMappedStatement(fragment, mappedFragments)) {
					return 0;
				}
				declarations++;
			}
		}
		if(declarations == unmapped1.size()) {
			return 0;
		}
		for(AbstractCodeFragment fragment : unmapped2) {
			boolean callsExtracted = false;
			for(AbstractCall call : fragment.getMethodInvocations()) {
				if(extractedNames.contains(call.getName())) {
					callsExtracted = true;
					break;
				}
			}
			if(!callsExtracted) {
				return 0;
			}
		}
		return mapped + unmapped1.size() - declarations;
	}

	private static void pairAccessors(Optional<UMLOperation> accessor1, Optional<UMLOperation> accessor2, Map<UMLOperation, UMLOperation> pairs) {
		if(accessor1.isPresent() && accessor2.isPresent()) {
			pairs.put(accessor1.get(), accessor2.get());
			pairs.put(accessor2.get(), accessor1.get());
		}
	}

	public void process() throws RefactoringMinerTimedOutException {
		processPrimaryConstructors();
		if(getOriginalClass().getFunctionType().isPresent() && getNextClass().getFunctionType().isPresent()) {
			UMLType type1 = getOriginalClass().getFunctionType().get();
			UMLType type2 = getNextClass().getFunctionType().get();
			if(type1.equals(type2)) {
				this.commonFunctionType = Optional.of(Pair.of(type1, type2));
			}
			else if(type1 instanceof FunctionType functionType1 && type2 instanceof FunctionType functionType2) {
				this.commonFunctionType = Optional.of(Pair.of(functionType1, functionType2));
			}
			else if(type1 instanceof ListCompositeType listType1 && type2 instanceof ListCompositeType listType2) {
				List<UMLType> types1 = listType1.getTypes();
				List<UMLType> types2 = listType2.getTypes();
				if(types1.containsAll(types2) || types2.containsAll(types1)) {
					this.commonFunctionType = Optional.of(Pair.of(type1, type2));
				}
			}
		}
		if(getOriginalClass().getTypeAliasList().size() > 0 && getNextClass().getTypeAliasList().size() > 0) {
			UMLTypeAliasListDiff typeAliasListDiff = new UMLTypeAliasListDiff(getOriginalClass().getTypeAliasList(), getNextClass().getTypeAliasList());
			this.typeAliasListDiff = Optional.of(typeAliasListDiff);
		}
		processTypeAliasesReplacedWithAttributes();
		processInitializers();
		processModifiers();
		processTypeParameters();
		processEnumConstants();
		processInheritance();
		if(!operationsProcessed)
			processOperations();
		createBodyMappers();
		processAnonymousClasses();
		processAnonymousClassesReplacedWithLambdas();
		List<UMLOperationBodyMapper> propertyMappers = checkForMethodsReplacedWithProperties();
		checkForOperationSignatureChanges(this.removedOperations, this.addedOperations);
		checkForNestedOperationsMovedToContainer();
		checkForNestedOperationSignatureChanges();
		processAttributes();
		checkForAttributeChanges();
		checkForInlinedOperations();
		checkForOperationsSplitByConfiguration();
		List<UMLOperationBodyMapper> extractedbodyMappers = checkForExtractedOperations();
		//the helpers extracted from the accessors that replaced methods, i.e., GetBooleanConfigValue(name, defaultValue) called by the getter of IsAutoRemoveVertexColorsEnabled
		if(!propertyMappers.isEmpty()) {
			extractedbodyMappers.addAll(checkForExtractedOperations(propertyMappers));
		}
		checkForOperationsMovedToNestedOperations(extractedbodyMappers);
		checkForExtractedOperationsWithCallsInOtherMappers();
		checkForInlinedOperationsToExtractedOperations(extractedbodyMappers);
		checkForMovedCodeBetweenOperations();
		checkForMovedAnnotations();
		if(originalClass.getContainer().isPresent() && nextClass.getContainer().isPresent()) {
			ModuleContainer container1 = originalClass.getContainer().get();
			ModuleContainer container2 = nextClass.getContainer().get();
			UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(container1, container2, this);
			addOperationBodyMapper(mapper);
			//the functions extracted from the module statements, i.e., the helpers extracted from the tests in describe('...', () => {...})
			mapper.matchTestsCallingAddedOperations(addedOperations);
			checkForExtractedOperations(List.of(mapper));
			checkForMovedCodeBetweenModuleAndOperations(mapper);
			if(container1.getNamedExports().size() > 0 || container2.getNamedExports().size() > 0) {
				UMLNamedExportListDiff diff = new UMLNamedExportListDiff(container1.getNamedExports(), container2.getNamedExports());
				this.namedExportListDiff = Optional.of(diff);
			}
			List<UMLOperation> nestedOperations1 = new ArrayList<>();
			for(UMLOperation removedOp : getRemovedOperations()) {
				nestedOperations1.addAll(removedOp.getNestedOperations());
			}
			if(nestedOperations1.size() > 0 && addedOperations.size() > 0) {
				List<UMLOperation> addedOperationsToBeRemoved = new ArrayList<UMLOperation>();
				for(UMLOperation removedOperation : nestedOperations1) {
					for(UMLOperation addedOperation : addedOperations) {
						if(removedOperation.equalSignature(addedOperation)) {
							UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
							this.addOperationBodyMapper(operationBodyMapper);
							addedOperationsToBeRemoved.add(addedOperation);
							break;
						}
					}
				}
				addedOperations.removeAll(addedOperationsToBeRemoved);
			}
			for(UMLClass nestedClass1 : container1.getNestedClasses()) {
				for(UMLOperation nestedOperation2 : container2.getNestedOperations()) {
					if(nestedClass1.getNonQualifiedName().equals(nestedOperation2.getName()) && nestedOperation2.getReturnParameter() != null
							&& nestedOperation2.getReturnParameter().getType() != null) {
						if(reactFunctionComponentNames.contains(nestedOperation2.getReturnParameter().getType().getClassType())) {
							checkForOperationSignatureChanges(new ArrayList<>(nestedClass1.getOperations()), new ArrayList<>(nestedOperation2.getNestedOperations()));
							Set<UMLOperation> movedLifecycleMethods = mapLifecycleMethodsToEffects(nestedClass1, nestedOperation2);
							for(UMLOperation nestedOperation1 : nestedClass1.getOperations()) {
								if(!containsMapperForOperation1(nestedOperation1)) {
									//the body of a lifecycle method moved to the callbacks of the effects of the React Function Component
									if(movedLifecycleMethods.contains(nestedOperation1)) {
										continue;
									}
									//check for moved code within the body of React Function Component
									UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(nestedOperation1, nestedOperation2, this);
									//the statements of the function component already matched with a method of the class, i.e., the handleStop callback, are not moved code
									int invalidMappings = 0;
									for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
										if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
											continue;
										}
										for(UMLOperationBodyMapper otherMapper : operationBodyMapperList) {
											if(otherMapper.alreadyMatched2(mapping.getFragment2())) {
												invalidMappings++;
												break;
											}
										}
									}
									if(moveCodeMapper.mappingsWithoutBlocks() > 0 && moveCodeMapper.allMappingsAreExactMatches() && moveCodeMapper.mappingsWithoutBlocks() > invalidMappings) {
										MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.REACT_COMPONENT_MIGRATION);
										refactorings.add(ref);
									}
								}
							}
						}
					}
				}
			}
		}
		if(getOriginalClass().getPreprocessorStatements().size() > 0 && getNextClass().getPreprocessorStatements().size() > 0) {
			UMLPreprocessorStatementListDiff diff = new UMLPreprocessorStatementListDiff(getOriginalClass().getPreprocessorStatements(), getNextClass().getPreprocessorStatements(), pairedOperations());
			this.preprocessorStatementListDiff = Optional.of(diff);
		}
		if(getOriginalClass().getForwardDeclarations().size() > 0 && getNextClass().getForwardDeclarations().size() > 0) {
			UMLForwardDeclarationListDiff diff = new UMLForwardDeclarationListDiff(getOriginalClass().getForwardDeclarations(), getNextClass().getForwardDeclarations(), this);
			this.forwardDeclarationListDiff = Optional.of(diff);
		}
		if(getOriginalClass().getProblemDeclarations().size() > 0 && getNextClass().getProblemDeclarations().size() > 0) {
			UMLProblemDeclarationListDiff diff = new UMLProblemDeclarationListDiff(getOriginalClass().getProblemDeclarations(), getNextClass().getProblemDeclarations());
			this.problemDeclarationListDiff = Optional.of(diff);
		}
		if(getOriginalClass().getStaticAssertionDeclarations().size() > 0 && getNextClass().getStaticAssertionDeclarations().size() > 0) {
			UMLStaticAssertionDeclarationListDiff diff = new UMLStaticAssertionDeclarationListDiff(getOriginalClass().getStaticAssertionDeclarations(), getNextClass().getStaticAssertionDeclarations());
			this.staticAssertionDeclarationListDiff = Optional.of(diff);
		}
		if(originalClass.getCompanionObjects().size() == 0 && nextClass.getCompanionObjects().size() > 0) {
			for(UMLOperation removedOperation : removedOperations) {
				for(UMLClass companion : nextClass.getCompanionObjects()) {
					for(UMLOperation addedOperation : companion.getOperations()) {
						if(removedOperation.equalSignature(addedOperation)) {
							UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
							MoveOperationRefactoring move = new MoveOperationRefactoring(operationBodyMapper);
							refactorings.add(move);
							break;
						}
					}
				}
			}
		}
	}

	public void checkForMovedAnnotations() {
		if(this.getAnnotationListDiff().getAddedAnnotations().size() > 0) {
			List<UMLAnnotation> addedAnnotationsToBeRemoved = new ArrayList<>();
			for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
				if(mapper.getOperationSignatureDiff().isPresent()) {
					UMLAnnotationListDiff annotationListDiff = mapper.getOperationSignatureDiff().get().getAnnotationListDiff();
					if(annotationListDiff.getRemovedAnnotations().size() > 0) {
						for(UMLAnnotation removedAnnotation : annotationListDiff.getRemovedAnnotations()) {
							for(UMLAnnotation addedAnnotation : this.getAnnotationListDiff().getAddedAnnotations()) {
								if(removedAnnotation.equals(addedAnnotation)) {
									MoveAnnotationRefactoring moveAnnotation = new MoveAnnotationRefactoring(removedAnnotation, addedAnnotation, mapper.getOperation1(), nextClass);
									refactorings.add(moveAnnotation);
									addedAnnotationsToBeRemoved.add(addedAnnotation);
									break;
								}
							}
						}
					}
				}
			}
			this.getAnnotationListDiff().getAddedAnnotations().removeAll(addedAnnotationsToBeRemoved);
			Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<>();
			for(Refactoring r : refactorings) {
				if(r instanceof AddClassAnnotationRefactoring addClassAnnotation && addedAnnotationsToBeRemoved.contains(addClassAnnotation.getAnnotation())) {
					refactoringsToBeRemoved.add(addClassAnnotation);
				}
			}
			this.refactorings.removeAll(refactoringsToBeRemoved);
		}
		else if(this.getAnnotationListDiff().getRemovedAnnotations().size() > 0) {
			List<UMLAnnotation> removedAnnotationsToBeRemoved = new ArrayList<>();
			for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
				if(mapper.getOperationSignatureDiff().isPresent()) {
					UMLAnnotationListDiff annotationListDiff = mapper.getOperationSignatureDiff().get().getAnnotationListDiff();
					if(annotationListDiff.getAddedAnnotations().size() > 0) {
						for(UMLAnnotation addedAnnotation : annotationListDiff.getAddedAnnotations()) {
							for(UMLAnnotation removedAnnotation : this.getAnnotationListDiff().getRemovedAnnotations()) {
								if(removedAnnotation.equals(addedAnnotation)) {
									MoveAnnotationRefactoring moveAnnotation = new MoveAnnotationRefactoring(removedAnnotation, addedAnnotation, originalClass, mapper.getOperation2());
									refactorings.add(moveAnnotation);
									removedAnnotationsToBeRemoved.add(removedAnnotation);
									break;
								}
							}
						}
					}
				}
			}
			this.getAnnotationListDiff().getRemovedAnnotations().removeAll(removedAnnotationsToBeRemoved);
			Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<>();
			for(Refactoring r : refactorings) {
				if(r instanceof RemoveClassAnnotationRefactoring removeClassAnnotation && removedAnnotationsToBeRemoved.contains(removeClassAnnotation.getAnnotation())) {
					refactoringsToBeRemoved.add(removeClassAnnotation);
				}
			}
			this.refactorings.removeAll(refactoringsToBeRemoved);
		}
	}

	private void processPrimaryConstructors() throws RefactoringMinerTimedOutException {
		if(getOriginalClass().getPrimaryConstructor().isPresent() && getNextClass().getPrimaryConstructor().isPresent()) {
			List<AbstractExpression> superCallEntries1 = getOriginalClass().getSuperTypeCallEntries();
			List<AbstractExpression> superCallEntries2 = getNextClass().getSuperTypeCallEntries();
			if(superCallEntries1.size() == superCallEntries2.size()) {
				for(int i=0; i<superCallEntries1.size(); i++) {
					AbstractExpression expr1 = superCallEntries1.get(i);
					AbstractExpression expr2 = superCallEntries2.get(i);
					UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(expr1, expr2, getOriginalClass().getPrimaryConstructor().get(), getNextClass().getPrimaryConstructor().get(), this, modelDiff);
					Set<Refactoring> refactorings2 = new LinkedHashSet<>();
					VariableReplacementAnalysis analysis = new VariableReplacementAnalysis(mapper, refactorings2, this, modelDiff, new LinkedHashSet<>());
					refactorings.addAll(analysis.getVariableRenames());
					refactorings.addAll(refactorings2);
				}
			}
			UMLParameterListDiff parameterListDiff = new UMLParameterListDiff(getOriginalClass().getPrimaryConstructor().get(), getNextClass().getPrimaryConstructor().get(), Collections.emptySet(), Collections.emptySet(), this);
			this.primaryConstructorParameterListDiff = Optional.of(parameterListDiff);
			for(VariableDeclaration addedParameter : parameterListDiff.getAddedParameters()) {
				if(addedParameter.isAttribute() && getOriginalClass().getPrimaryConstructor().get().getParameters().size() == getNextClass().getPrimaryConstructor().get().getParameters().size()) {
					continue;
				}
				Refactoring r = new AddParameterRefactoring(addedParameter, getOriginalClass().getPrimaryConstructor().get(), getNextClass().getPrimaryConstructor().get());
				this.refactorings.add(r);
			}
			for(VariableDeclaration removedParameter : parameterListDiff.getRemovedParameters()) {
				if(removedParameter.isAttribute() && getOriginalClass().getPrimaryConstructor().get().getParameters().size() == getNextClass().getPrimaryConstructor().get().getParameters().size()) {
					continue;
				}
				Refactoring r = new RemoveParameterRefactoring(removedParameter, getOriginalClass().getPrimaryConstructor().get(), getNextClass().getPrimaryConstructor().get());
				this.refactorings.add(r);
			}
		}
	}

	//code moved from an operation of the module to the module level, or the opposite,
	//i.e., Chart.defaults.bar = {...} moved out of module.exports = function(Chart) {...} to the module level
	private void checkForMovedCodeBetweenModuleAndOperations(UMLOperationBodyMapper moduleMapper) throws RefactoringMinerTimedOutException {
		List<UMLOperationBodyMapper> moveCodeMappers = new ArrayList<>();
		for(UMLOperationBodyMapper mapper : new ArrayList<>(operationBodyMapperList)) {
			if(mapper.getContainer1() instanceof ModuleContainer || mapper.getContainer2() instanceof ModuleContainer) {
				continue;
			}
			if(mapper.nonMappedElementsT1() > 0 && moduleMapper.nonMappedElementsT2() > 0) {
				UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapper, moduleMapper, this);
				if(movedCode(moveCodeMapper, mapper, moduleMapper)) {
					moveCodeMappers.add(moveCodeMapper);
					refactorings.add(new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING));
				}
			}
			if(moduleMapper.nonMappedElementsT1() > 0 && mapper.nonMappedElementsT2() > 0) {
				UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(moduleMapper, mapper, this);
				if(movedCode(moveCodeMapper, moduleMapper, mapper)) {
					moveCodeMappers.add(moveCodeMapper);
					refactorings.add(new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING));
				}
			}
		}
		if(moveCodeMappers.size() > 0) {
			MappingOptimizer optimizer = new MappingOptimizer(this);
			optimizer.optimizeDuplicateMappingsForMoveCode(moveCodeMappers, refactorings);
		}
	}

	//the move code mapper maps statements that are not mapped in the source and target mappers
	private static boolean movedCode(UMLOperationBodyMapper moveCodeMapper, UMLOperationBodyMapper sourceMapper, UMLOperationBodyMapper targetMapper) {
		int validMappings = 0;
		for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
			if(mapping.getFragment1() instanceof LeafExpression || mapping.getFragment1() instanceof AbstractExpression ||
					mapping.getFragment2() instanceof LeafExpression || mapping.getFragment2() instanceof AbstractExpression) {
				continue;
			}
			if((sourceMapper.getNonMappedLeavesT1().contains(mapping.getFragment1()) || sourceMapper.getNonMappedInnerNodesT1().contains(mapping.getFragment1())) &&
					(targetMapper.getNonMappedLeavesT2().contains(mapping.getFragment2()) || targetMapper.getNonMappedInnerNodesT2().contains(mapping.getFragment2())) &&
					!differentVariableDeclarations(mapping)) {
				validMappings++;
			}
		}
		return validMappings > 0;
	}

	//both the name and the initializer of the declared variable are different
	private static boolean differentVariableDeclarations(AbstractCodeMapping mapping) {
		List<VariableDeclaration> declarations1 = mapping.getFragment1().getVariableDeclarations();
		List<VariableDeclaration> declarations2 = mapping.getFragment2().getVariableDeclarations();
		if(declarations1.size() == 1 && declarations2.size() == 1) {
			VariableDeclaration declaration1 = declarations1.get(0);
			VariableDeclaration declaration2 = declarations2.get(0);
			if(!declaration1.getVariableName().equals(declaration2.getVariableName())) {
				AbstractExpression initializer1 = declaration1.getInitializer();
				AbstractExpression initializer2 = declaration2.getInitializer();
				return initializer1 == null || initializer2 == null || !initializer1.getString().equals(initializer2.getString());
			}
		}
		return false;
	}

	//the moved statements that are extracted by an Extract Method refactoring
	private int extractedStatements(UMLOperationBodyMapper moveCodeMapper) {
		int extractedStatementCount = 0;
		for(Refactoring r : refactorings) {
			if(r instanceof ExtractOperationRefactoring extract) {
				for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
					for(AbstractCodeMapping m : extract.getBodyMapper().getMappings()) {
						if(m.getFragment1().equals(mapping.getFragment1())) {
							extractedStatementCount++;
							break;
						}
					}
				}
			}
		}
		return extractedStatementCount;
	}

	//the call of an extracted operation, which is explained by the Extract Method refactoring
	private boolean callsExtractedOperation(AbstractCodeFragment fragment) {
		for(Refactoring r : refactorings) {
			if(r instanceof ExtractOperationRefactoring extract) {
				for(AbstractCall invocation : extract.getExtractedOperationInvocations()) {
					if(fragment.getLocationInfo().subsumes(invocation.getLocationInfo())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private void checkForMovedCodeBetweenOperations() throws RefactoringMinerTimedOutException {
		//find setUp and tearDown methods
		Set<UMLOperationBodyMapper> setUpMappers = new LinkedHashSet<>();
		Set<UMLOperationBodyMapper> tearDownMappers = new LinkedHashSet<>();
		Set<UMLOperationBodyMapper> constructorMappers = new LinkedHashSet<>();
		List<UMLOperationBodyMapper> moveCodeMappers = new ArrayList<>();
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			if(mapper.getContainer1() instanceof ModuleContainer && mapper.getContainer2() instanceof ModuleContainer) {
				continue;
			}
			if(mapper.involvesSetUpMethods()) {
				setUpMappers.add(mapper);
			}
			if(mapper.involvesTearDownMethods()) {
				tearDownMappers.add(mapper);
			}
			if(mapper.getContainer1().isConstructor() && mapper.getContainer2().isConstructor()) {
				constructorMappers.add(mapper);
			}
			if(mapper.getContainer1().getName().equals("main") && mapper.getContainer2().getName().equals("main")) {
				constructorMappers.add(mapper);
			}
			if(mapper.getAnonymousClassDiffs().size() > 0 && mapper.nonMappedElementsT1() > 0) {
				for(UMLAnonymousClassDiff anonymousClassDiff : mapper.getAnonymousClassDiffs()) {
					for(UMLOperationBodyMapper anonymousMapper : anonymousClassDiff.getOperationBodyMapperList()) {
						if(anonymousMapper.nonMappedElementsT2() > 0) {
							UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapper, anonymousMapper, this);
							int invalidMappings = 0;
							for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
								if(mapper.alreadyMatched1(mapping.getFragment1()) || anonymousMapper.getNonMappedLeavesT1().contains(mapping.getFragment1()) ||
										anonymousMapper.getNonMappedInnerNodesT1().contains(mapping.getFragment1())) {
									invalidMappings++;
								}
							}
							if(moveCodeMapper.getMappings().size() > invalidMappings) {
								MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
								if(!moveCodeMappers.contains(moveCodeMapper))
									moveCodeMappers.add(moveCodeMapper);
								refactorings.add(ref);
							}
						}
					}
				}
			}
			if(mapper.getLambdaMappers().size() > 0 && mapper.nonMappedElementsT2() > 0 && !expressionBodied(mapper.getContainer1()) && !expressionBodied(mapper.getContainer2())) {
				for(UMLOperationBodyMapper lambdaMapper : mapper.getLambdaMappers()) {
					if(lambdaMapper.nonMappedElementsT1() > 0) {
						UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(lambdaMapper, mapper, this);
						int invalidMappings = 0;
						for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
							if(mapper.alreadyMatched2(mapping.getFragment2()) || lambdaMapper.getNonMappedLeavesT2().contains(mapping.getFragment2()) ||
									lambdaMapper.getNonMappedInnerNodesT2().contains(mapping.getFragment2())) {
								invalidMappings++;
							}
							else if(mapping.getFragment1() instanceof LeafExpression || mapping.getFragment1() instanceof AbstractExpression ||
									mapping.getFragment2() instanceof LeafExpression || mapping.getFragment2() instanceof AbstractExpression) {
								invalidMappings++;
							}
							//the call of an extracted operation is explained by the Extract Method refactoring, i.e., scheduleTick() calling the extracted backgroundHandler.post(...)
							else if(callsExtractedOperation(mapping.getFragment2())) {
								invalidMappings++;
							}
						}
						if(moveCodeMapper.getMappings().size() > invalidMappings) {
							MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
							int extractedStatementCount = extractedStatements(moveCodeMapper);
							boolean skip = false;
							if(extractedStatementCount == moveCodeMapper.getMappings().size() && extractedStatementCount > 0) {
								skip = true;
							}
							if(!skip) {
								if(!moveCodeMappers.contains(moveCodeMapper))
									moveCodeMappers.add(moveCodeMapper);
								refactorings.add(ref);
							}
						}
					}
					//support move code from deleted lambda to LambdaMapper
					if(lambdaMapper.nonMappedElementsT2() > 0) {
						for(AbstractCodeFragment fragment1 : mapper.getNonMappedLeavesT1()) {
							if(fragment1.getLambdas().size() > 0) {
								for(LambdaExpressionObject lambda : fragment1.getLambdas()) {
									if(lambda.getBody() != null) {
										UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(lambda, lambdaMapper, this);
										int invalidMappings = 0;
										for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
											if(lambdaMapper.alreadyMatched1(mapping.getFragment1()) || lambdaMapper.alreadyMatched2(mapping.getFragment2())) {
												invalidMappings++;
											}
											else if(mapping.getFragment1() instanceof LeafExpression || mapping.getFragment1() instanceof AbstractExpression ||
													mapping.getFragment2() instanceof LeafExpression || mapping.getFragment2() instanceof AbstractExpression) {
												invalidMappings++;
											}
											//the call of an extracted operation is explained by the Extract Method refactoring, i.e., scheduleTick() calling the extracted backgroundHandler.post(...)
											else if(callsExtractedOperation(mapping.getFragment2())) {
												invalidMappings++;
											}
										}
										if(moveCodeMapper.getMappings().size() > invalidMappings) {
											MoveCodeRefactoring ref = new MoveCodeRefactoring(lambdaMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
											ref.setLambdaMapper(lambdaMapper);
											if(!moveCodeMappers.contains(moveCodeMapper))
												moveCodeMappers.add(moveCodeMapper);
											refactorings.add(ref);
											refactorings.addAll(moveCodeMapper.getRefactoringsAfterPostProcessing());
										}
									}
								}
							}
						}
					}
					//support move code from LambdaMapper to added lambda
					if(lambdaMapper.nonMappedElementsT1() > 0) {
						for(AbstractCodeFragment fragment2 : mapper.getNonMappedLeavesT2()) {
							if(fragment2.getLambdas().size() > 0) {
								for(LambdaExpressionObject lambda : fragment2.getLambdas()) {
									if(lambda.getBody() != null) {
										UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(lambdaMapper, lambda, this);
										int invalidMappings = 0;
										for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
											if(lambdaMapper.alreadyMatched1(mapping.getFragment1()) || lambdaMapper.alreadyMatched2(mapping.getFragment2())) {
												invalidMappings++;
											}
											else if(mapping.getFragment1() instanceof LeafExpression || mapping.getFragment1() instanceof AbstractExpression ||
													mapping.getFragment2() instanceof LeafExpression || mapping.getFragment2() instanceof AbstractExpression) {
												invalidMappings++;
											}
											//the call of an extracted operation is explained by the Extract Method refactoring, i.e., scheduleTick() calling the extracted backgroundHandler.post(...)
											else if(callsExtractedOperation(mapping.getFragment2())) {
												invalidMappings++;
											}
										}
										if(moveCodeMapper.getMappings().size() > invalidMappings) {
											MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), lambdaMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
											ref.setLambdaMapper(lambdaMapper);
											if(!moveCodeMappers.contains(moveCodeMapper))
												moveCodeMappers.add(moveCodeMapper);
											refactorings.add(ref);
											refactorings.addAll(moveCodeMapper.getRefactoringsAfterPostProcessing());
										}
									}
								}
							}
						}
					}
				}
			}
		}
		for(UMLOperationBodyMapper setUpMapper : setUpMappers) {
			if(setUpMapper.nonMappedElementsT2() > 0 || setUpMapper.nonMappedElementsT1() > 0) {
				for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
					if(!mapper.equals(setUpMapper)) {
						UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapper, setUpMapper, this);
						moveCodeMapper.removeMappingsToPreexistingStatements();
						if(moveCodeMapper.containsMovedCode()) {
							MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
							if(!moveCodeMappers.contains(moveCodeMapper))
								moveCodeMappers.add(moveCodeMapper);
							if(!moveCodeMappers.contains(mapper)) {
								moveCodeMappers.add(mapper);
							}
							refactorings.add(ref);
						}
					}
				}
			}
		}
		for(UMLOperationBodyMapper tearDownMapper : tearDownMappers) {
			if(tearDownMapper.nonMappedElementsT2() > 0 || tearDownMapper.nonMappedElementsT1() > 0) {
				for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
					if(!mapper.equals(tearDownMapper)) {
						UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapper, tearDownMapper, this);
						moveCodeMapper.removeMappingsToPreexistingStatements();
						if(moveCodeMapper.containsMovedCode()) {
							MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
							if(!moveCodeMappers.contains(moveCodeMapper))
								moveCodeMappers.add(moveCodeMapper);
							if(!moveCodeMappers.contains(mapper)) {
								moveCodeMappers.add(mapper);
							}
							refactorings.add(ref);
						}
					}
				}
			}
		}
		for(UMLOperationBodyMapper constructorMapper : constructorMappers) {
			if(constructorMapper.nonMappedElementsT2() > 0 || constructorMapper.nonMappedElementsT1() > 0) {
				for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
					if(!mapper.equals(constructorMapper)) {
						if(mapper.nonMappedElementsT1() > 0) {
							UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapper, constructorMapper, this);
							if(moveCodeMapper.getExactMatchesWithoutLoggingStatements().size() > 0 && !mappingFoundInExtractedMethod(moveCodeMapper.getMappings())) {
								MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
								if(!moveCodeMappers.contains(moveCodeMapper))
									moveCodeMappers.add(moveCodeMapper);
								moveCodeMapper.computeRefactoringsWithinBody();
								constructorMapper.addChildMapper(moveCodeMapper);
								refactorings.add(ref);
							}
						}
						if(mapper.nonMappedElementsT2() > 0) {
							UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(constructorMapper, mapper, this);
							if(moveCodeMapper.getExactMatchesWithoutLoggingStatements().size() > 0 && !mappingFoundInExtractedMethod(moveCodeMapper.getMappings())) {
								MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
								if(!moveCodeMappers.contains(moveCodeMapper))
									moveCodeMappers.add(moveCodeMapper);
								refactorings.add(ref);
							}
						}
					}
				}
				Set<Refactoring> refactoringsToBeAdded = new LinkedHashSet<Refactoring>();
				for(Refactoring r : refactorings) {
					if(r instanceof MergeOperationRefactoring) {
						MergeOperationRefactoring merge = (MergeOperationRefactoring)r;
						for(UMLOperationBodyMapper mapper : merge.getMappers()) {
							if(!mapper.equals(constructorMapper)) {
								if(mapper.nonMappedElementsT1() > 0) {
									UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapper, constructorMapper, this);
									if(moveCodeMapper.getExactMatchesWithoutLoggingStatements().size() > 0 && !mappingFoundInExtractedMethod(moveCodeMapper.getMappings())) {
										MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
										if(!moveCodeMappers.contains(moveCodeMapper))
											moveCodeMappers.add(moveCodeMapper);
										refactoringsToBeAdded.add(ref);
									}
								}
								if(mapper.nonMappedElementsT2() > 0) {
									UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(constructorMapper, mapper, this);
									if(moveCodeMapper.getExactMatchesWithoutLoggingStatements().size() > 0 && !mappingFoundInExtractedMethod(moveCodeMapper.getMappings())) {
										MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
										if(!moveCodeMappers.contains(moveCodeMapper))
											moveCodeMappers.add(moveCodeMapper);
										refactoringsToBeAdded.add(ref);
									}
								}
							}
						}
					}
				}
				refactorings.addAll(refactoringsToBeAdded);
			}
		}
		for(UMLOperation removedOperation : removedOperations) {
			if(removedOperation.isSetUpMethod() || removedOperation.isTearDownMethod()) {
				for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
					if(mapper.nonMappedElementsT2() > 0) {
						UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(removedOperation, mapper, this);
						moveCodeMapper.removeMappingsToPreexistingStatements();
						if(moveCodeMapper.containsMovedCode()) {
							MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_FROM_REMOVED);
							if(!moveCodeMappers.contains(moveCodeMapper))
								moveCodeMappers.add(moveCodeMapper);
							moveCodeMapper.computeRefactoringsWithinBody();
							refactorings.add(ref);
							refactorings.addAll(moveCodeMapper.getRefactoringsAfterPostProcessing());
						}
					}
				}
			}
			else if(removedOperation.isConstructor()) {
				for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
					if(mapper.nonMappedElementsT2() > 0) {
						UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(removedOperation, mapper, this);
						boolean removedParameterizedAnnotation = moveCodeMapper.mappingsWithoutBlocks() > 0 && this.annotationListDiff.getRemovedAnnotations().size() > 0 && this.annotationListDiff.getRemovedAnnotations().toString().contains("@RunWith(Parameterized.class)");
						if(moveCodeMapper.mappingsWithoutBlocks() > 2 || removedParameterizedAnnotation) {
							MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_FROM_REMOVED);
							if(!moveCodeMappers.contains(moveCodeMapper))
								moveCodeMappers.add(moveCodeMapper);
							refactorings.add(ref);
						}
					}
				}
			}
		}
		for(UMLOperation addedOperation : addedOperations) {
			boolean invokedBeforeRequestHandlers = addedOperation.isInvokedBeforeRequestHandlers();
			if(addedOperation.isSetUpMethod() || addedOperation.isTearDownMethod() || invokedBeforeRequestHandlers) {
				for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
					//the code of the request handlers moved to a method Spring invokes before them, like the code of tests moved to a set-up method
					boolean requestHandler = mapper.getOperation1() != null && mapper.getOperation1().isRequestHandler();
					if(mapper.nonMappedElementsT1() > 0 && (!invokedBeforeRequestHandlers || requestHandler)) {
						UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapper, addedOperation, this);
						moveCodeMapper.removeMappingsToPreexistingStatements();
						if(moveCodeMapper.containsMovedCode()) {
							MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_TO_ADDED);
							if(!moveCodeMappers.contains(moveCodeMapper))
								moveCodeMappers.add(moveCodeMapper);
							moveCodeMapper.computeRefactoringsWithinBody();
							refactorings.add(ref);
							refactorings.addAll(moveCodeMapper.getRefactoringsAfterPostProcessing());
						}
					}
				}
			}
			else {
				for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
					UMLOperationBodyMapper moveCodeMapper = codeMovedToAddedCaller(mapper, addedOperation, this);
					if(moveCodeMapper != null) {
						if(!moveCodeMappers.contains(moveCodeMapper))
							moveCodeMappers.add(moveCodeMapper);
						refactorings.add(new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_TO_ADDED));
					}
				}
			}
		}
		//move from deprecated method to new one
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			if(mapper.nonMappedElementsT1() > 0 && mapper.getContainer2().hasDeprecatedAnnotation() && !mapper.getContainer1().hasDeprecatedAnnotation()) {
				for(UMLOperation addedOperation : addedOperations) {
					if(addedOperation.getName().equals(mapper.getContainer2().getName())) {
						UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapper, addedOperation, this);
						if(moveCodeMapper.getMappings().size() > 0 && !mappingFoundInExtractedMethod(moveCodeMapper.getMappings())) {
							MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_TO_ADDED);
							if(!moveCodeMappers.contains(moveCodeMapper))
								moveCodeMappers.add(moveCodeMapper);
							refactorings.add(ref);
						}
					}
				}
			}
		}
		for(UMLOperationBodyMapper moveCodeMapper : potentialCodeMoveBetweenSetUpTearDownMethods) {
			if(moveCodeMapper.containsMovedCode()) {
				MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
				if(!moveCodeMappers.contains(moveCodeMapper))
					moveCodeMappers.add(moveCodeMapper);
				refactorings.add(ref);
			}
		}
		for(Pair<UMLOperationBodyMapper, UMLOperationBodyMapper> pair : calledBy) {
			UMLOperationBodyMapper called = pair.getLeft();
			UMLOperationBodyMapper caller = pair.getRight();
			if(!called.getContainer1().getParameterTypeList().equals(called.getContainer2().getParameterTypeList())) {
				UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(caller, called, this);
				if(moveCodeMapper.mappingsWithoutBlocks() > 1 || moveCodeMapper.exactMatches() > 0) {
					MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
					if(!moveCodeMappers.contains(moveCodeMapper))
						moveCodeMappers.add(moveCodeMapper);
					if(!moveCodeMappers.contains(caller))
						moveCodeMappers.add(caller);
					refactorings.add(ref);
				}
			}
		}
		//the statements moved from a caller to a called operation with the same parameters, i.e., tsk->stack = NULL; moved from release_task_stack() to free_thread_stack(),
		//which are removed from the caller and added to the called operation
		List<UMLOperationBodyMapper> mappers = new ArrayList<>(operationBodyMapperList);
		for(UMLOperationBodyMapper caller : mappers) {
			if(caller.nonMappedElementsT1() == 0) {
				continue;
			}
			for(UMLOperationBodyMapper called : mappers) {
				if(called == caller || called.nonMappedElementsT2() == 0 || called.getOperation1() == null || called.getOperation2() == null ||
						!called.getContainer1().getParameterTypeList().equals(called.getContainer2().getParameterTypeList()) ||
						calledBy.contains(Pair.of(called, caller)) ||
						!containCallToOperation(called.getContainer1(), caller.getContainer1()) || !containCallToOperation(called.getContainer2(), caller.getContainer2())) {
					continue;
				}
				UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(caller, called, this);
				int movedStatements = 0;
				for(AbstractCodeMapping mapping : moveCodeMapper.getExactMatchesWithoutLoggingStatements()) {
					if(movedStatement(mapping, caller, called)) {
						movedStatements++;
					}
				}
				if(movedStatements > 0) {
					MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
					if(!moveCodeMappers.contains(moveCodeMapper))
						moveCodeMappers.add(moveCodeMapper);
					if(!moveCodeMappers.contains(caller))
						moveCodeMappers.add(caller);
					refactorings.add(ref);
				}
			}
		}
		//the opposite direction, i.e., the statements of htmlTitle(), which is renamed to asHtmlString(), moved to its caller bindConnectorRow(),
		//when the statement calling the operation is removed from the caller, i.e., titleView.text = htmlTitle(element, mayBeLeakCause, view.context) (leakcanary 50b3d175)
		for(UMLOperationBodyMapper called : mappers) {
			if(called.nonMappedElementsT1() == 0 || called.getOperation1() == null || called.getOperation2() == null) {
				continue;
			}
			for(UMLOperationBodyMapper caller : mappers) {
				if(called == caller || caller.nonMappedElementsT2() == 0 || caller.getOperation1() == null || caller.getOperation2() == null ||
						!containCallToOperation(called.getContainer1(), caller.getContainer1()) || !containCallToOperation(called.getContainer2(), caller.getContainer2()) ||
						!removedCall(called, caller) || codeMovedBetween(called, caller, moveCodeMappers)) {
					continue;
				}
				UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(called, caller, this);
				int movedStatements = 0;
				for(AbstractCodeMapping mapping : moveCodeMapper.getExactMatchesWithoutLoggingStatements()) {
					if(movedStatement(mapping, called, caller)) {
						movedStatements++;
					}
				}
				if(movedStatements > 0) {
					MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
					if(!moveCodeMappers.contains(moveCodeMapper))
						moveCodeMappers.add(moveCodeMapper);
					if(!moveCodeMappers.contains(called))
						moveCodeMappers.add(called);
					refactorings.add(ref);
				}
			}
		}
		//the statements moved from a C/C++ function to an added function called by the added variant of the function in a sibling preprocessor branch,
		//with the moved expressions replaced by the parameters of the added function, i.e., __free_pages(virt_to_page(tsk->stack), THREAD_SIZE_ORDER); moved from
		//free_thread_stack() of #ifdef CONFIG_VMAP_STACK to thread_stack_free_rcu(struct rcu_head *rh) passed to call_rcu() by thread_stack_delayed_free(), which
		//the free_thread_stack() of #else /* !CONFIG_VMAP_STACK */ calls
		for(UMLOperation addedOperation : addedOperations) {
			if(addedOperation.getBody() == null || extractedOperation(addedOperation)) {
				continue;
			}
			for(UMLOperationBodyMapper source : mappers) {
				if(source.nonMappedElementsT1() == 0 || source.getOperation1() == null || source.getOperation2() == null || containCallToOperation(addedOperation, source.getContainer2()) ||
						!calledByAddedVariant(addedOperation, source.getOperation2())) {
					continue;
				}
				UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(source, addedOperation, this);
				int movedStatements = 0;
				for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
					if(movedStatementToAddedOperation(mapping, source, addedOperation)) {
						movedStatements++;
					}
				}
				if(movedStatements > 0) {
					MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_TO_ADDED);
					if(!moveCodeMappers.contains(moveCodeMapper))
						moveCodeMappers.add(moveCodeMapper);
					refactorings.add(ref);
				}
			}
		}
		//the statements of a removed C++ destructor moved to an added operation releasing the same resources, like a removed Java constructor moved to an added Kotlin initializer,
		//i.e., if (hMemDC) { ::DeleteDC(hMemDC); hMemDC = {}; } of DIBSection::~DIBSection() moved to GDIBitMap::Release() (notepad-plus-plus 5c181318)
		if(LANG1.equals(Constants.CPP) && LANG2.equals(Constants.CPP)) {
			for(UMLOperation removedOperation : removedOperations) {
				if(!isDestructor(removedOperation) || removedOperation.getBody() == null) {
					continue;
				}
				UMLOperationBodyMapper bestMapper = null;
				for(UMLOperation addedOperation : addedOperations) {
					if(addedOperation.getBody() == null || isDestructor(addedOperation) || extractedOperation(addedOperation)) {
						continue;
					}
					UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
					if((moveCodeMapper.mappingsWithoutBlocks() > 1 || moveCodeMapper.exactMatches() > 0) &&
							(bestMapper == null || moveCodeMapper.mappingsWithoutBlocks() > bestMapper.mappingsWithoutBlocks())) {
						bestMapper = moveCodeMapper;
					}
				}
				if(bestMapper != null) {
					bestMapper.processMovedComments();
					MoveCodeRefactoring ref = new MoveCodeRefactoring(bestMapper.getContainer1(), bestMapper.getContainer2(), bestMapper, Type.MOVE_FROM_REMOVED_TO_ADDED);
					if(!moveCodeMappers.contains(bestMapper))
						moveCodeMappers.add(bestMapper);
					refactorings.add(ref);
				}
			}
		}
		if(LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN)) {
			for(UMLOperation removedOperation : removedOperations) {
				if(removedOperation.isConstructor()) {
					for(UMLInitializer addedInitializer : addedInitializers) {
						UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(removedOperation, addedInitializer, this);
						if(moveCodeMapper.mappingsWithoutBlocks() > 1 || moveCodeMapper.exactMatches() > 0) {
							moveCodeMapper.processMovedComments();
							MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_FROM_REMOVED_TO_ADDED);
							if(!moveCodeMappers.contains(moveCodeMapper))
								moveCodeMappers.add(moveCodeMapper);
							refactorings.add(ref);
						}
					}
					for(UMLAttributeDiff attributeDiff : attributeDiffList) {
						if(attributeDiff.getContainer1().getAllLambdas().size() == 0 && attributeDiff.getContainer2().getAllLambdas().size() > 0) {
							UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(removedOperation, attributeDiff.getContainer2().getAllLambdas().get(0), this);
							if(moveCodeMapper.mappingsWithoutBlocks() > 1 || moveCodeMapper.exactMatches() > 0) {
								for(AbstractCodeMapping m : new ArrayList<>(moveCodeMapper.getMappings())) {
									if(m.getFragment1().equals(removedOperation.getBody().getCompositeStatement()) && m.getFragment2().equals(attributeDiff.getContainer2().getAllLambdas().get(0).getBody().getCompositeStatement())) {
										moveCodeMapper.removeMapping(m);
									}
								}
								moveCodeMapper.processMovedComments();
								MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_FROM_REMOVED_TO_ADDED);
								if(!moveCodeMappers.contains(moveCodeMapper))
									moveCodeMappers.add(moveCodeMapper);
								refactorings.add(ref);
							}
						}
						else if(attributeDiff.getRemovedAttribute().getVariableDeclaration().getInitializer() == null && attributeDiff.getAddedAttribute().getVariableDeclaration().getInitializer() != null) {
							UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(attributeDiff.getAddedAttribute().getVariableDeclaration().getInitializer(), removedOperation, attributeDiff.getAddedAttribute(), this, modelDiff);
							if(moveCodeMapper.mappingsWithoutBlocks() > 0) {
								moveCodeMapper.processMovedComments();
								MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_FROM_REMOVED_TO_ADDED);
								if(!moveCodeMappers.contains(moveCodeMapper))
									moveCodeMappers.add(moveCodeMapper);
								refactorings.add(ref);
							}
						}
					}
				}
				else {
					for(UMLAttribute addedAttribute : addedAttributes) {
						if(addedAttribute.getCustomGetter().isPresent()) {
							UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(removedOperation, addedAttribute.getCustomGetter().get(), this);
							if(moveCodeMapper.mappingsWithoutBlocks() > 1 || moveCodeMapper.exactMatches() > 0) {
								moveCodeMapper.processMovedComments();
								//the Java getter replaced with the getter of a Kotlin property
								MoveCodeRefactoring ref = new ReplaceMethodWithPropertyRefactoring(removedOperation, addedAttribute.getCustomGetter().get(), addedAttribute, moveCodeMapper, true);
								if(!moveCodeMappers.contains(moveCodeMapper))
									moveCodeMappers.add(moveCodeMapper);
								refactorings.add(ref);
							}
						}
					}
				}
			}
		}
		MappingOptimizer optimizer = new MappingOptimizer(this);
		optimizer.optimizeDuplicateMappingsForMoveCode(moveCodeMappers, refactorings);
	}

	private boolean mappingFoundInExtractedMethod(Set<AbstractCodeMapping> mappings) {
		for(Refactoring r : this.refactorings) {
			if(r instanceof ExtractOperationRefactoring) {
				ExtractOperationRefactoring extract = (ExtractOperationRefactoring)r;
				for(AbstractCodeMapping newMapping : mappings) {
					for(AbstractCodeMapping oldMapping : extract.getBodyMapper().getMappings()) {
						if(newMapping.getFragment1().equals(oldMapping.getFragment1())) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private void processTypeParameters() {
		this.typeParameterDiffList = new UMLTypeParameterListDiff(getOriginalClass().getTypeParameters(), getNextClass().getTypeParameters());
	}

	private void processImports() {
		if(originalClass.isTopLevel() && nextClass.isTopLevel()) {
			this.importDiffList = new UMLImportListDiff(originalClass.getImportedTypes(), nextClass.getImportedTypes());
		}
	}

	public boolean hasBothAddedAndRemovedImports() {
		if(importDiffList != null) {
			return importDiffList.getAddedImports().size() > 0 && importDiffList.getRemovedImports().size() > 0;
		}
		return false;
	}

	public void findImportChanges(String nameBefore, String nameAfter) {
		if(importDiffList != null) {
			importDiffList.findImportChanges(nameBefore, nameAfter);
		}
	}

	public void findImportChanges(UMLType typeBefore, UMLType typeAfter) {
		if(importDiffList != null) {
			importDiffList.findImportChanges(typeBefore, typeAfter);
		}
	}

	public UMLImportListDiff getImportDiffList() {
		return importDiffList;
	}

	public UMLTypeParameterListDiff getTypeParameterDiffList() {
		return typeParameterDiffList;
	}

	protected void processInitializers() throws RefactoringMinerTimedOutException {
		List<UMLInitializer> initializers1 = originalClass.getInitializers();
		this.removedInitializers.addAll(initializers1);
		List<UMLInitializer> initializers2 = nextClass.getInitializers();
		this.addedInitializers.addAll(initializers2);
		if(initializers1.size() == initializers2.size()) {
			for(int i=0; i<initializers1.size(); i++) {
				UMLInitializer initializer1 = initializers1.get(i);
				UMLInitializer initializer2 = initializers2.get(i);
				UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(initializer1, initializer2, this);
				int mappings = mapper.mappingsWithoutBlocks();
				if(mappings > 0) {
					int nonMappedElementsT1 = mapper.nonMappedElementsT1();
					int nonMappedElementsT2 = mapper.nonMappedElementsT2();
					if((mappings >= nonMappedElementsT1 && mappings >= nonMappedElementsT2) ||
							isPartOfMethodExtracted(initializer1, initializer2) || isPartOfMethodInlined(initializer1, initializer2)) {
						addOperationBodyMapper(mapper);
						this.removedInitializers.remove(initializer1);
						this.addedInitializers.remove(initializer2);
					}
				}
			}
		}
		else if(initializers1.size() < initializers2.size()) {
			for(UMLInitializer initializer1 : initializers1) {
				for(UMLInitializer initializer2 : initializers2) {
					if(initializer1.isStatic() == initializer2.isStatic()) {
						UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(initializer1, initializer2, this);
						int mappings = mapper.mappingsWithoutBlocks();
						if(mappings > 0) {
							int nonMappedElementsT1 = mapper.nonMappedElementsT1();
							int nonMappedElementsT2 = mapper.nonMappedElementsT2();
							if((mappings > nonMappedElementsT1 && mappings > nonMappedElementsT2) ||
									isPartOfMethodExtracted(initializer1, initializer2) || isPartOfMethodInlined(initializer1, initializer2)) {
								addOperationBodyMapper(mapper);
								this.removedInitializers.remove(initializer1);
								this.addedInitializers.remove(initializer2);
							}
						}
					}
				}
			}
		}
		else if(initializers1.size() > initializers2.size()) {
			for(UMLInitializer initializer2 : initializers2) {
				for(UMLInitializer initializer1 : initializers1) {
					if(initializer1.isStatic() == initializer2.isStatic()) {
						UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(initializer1, initializer2, this);
						int mappings = mapper.mappingsWithoutBlocks();
						if(mappings > 0) {
							int nonMappedElementsT1 = mapper.nonMappedElementsT1();
							int nonMappedElementsT2 = mapper.nonMappedElementsT2();
							if((mappings > nonMappedElementsT1 && mappings > nonMappedElementsT2) ||
									isPartOfMethodExtracted(initializer1, initializer2) || isPartOfMethodInlined(initializer1, initializer2)) {
								addOperationBodyMapper(mapper);
								this.removedInitializers.remove(initializer1);
								this.addedInitializers.remove(initializer2);
							}
						}
					}
				}
			}
		}
	}

	private void processModifiers() {
		if(!originalClass.getVisibility().equals(nextClass.getVisibility())) {
			setVisibilityChanged(true);
			setOldVisibility(originalClass.getVisibility());
			setNewVisibility(nextClass.getVisibility());
			ChangeClassAccessModifierRefactoring refactoring = new ChangeClassAccessModifierRefactoring(oldVisibility, newVisibility, originalClass, nextClass);
			refactorings.add(refactoring);
		}
		if(!originalClass.isInterface() && !nextClass.isInterface()) {
			if(originalClass.isAbstract() != nextClass.isAbstract()) {
				setAbstractionChanged(true);
				setOldAbstraction(originalClass.isAbstract());
				setNewAbstraction(nextClass.isAbstract());
				if(nextClass.isAbstract()) {
					AddClassModifierRefactoring refactoring = new AddClassModifierRefactoring("abstract", originalClass, nextClass);
					refactorings.add(refactoring);
				}
				else if(originalClass.isAbstract()) {
					RemoveClassModifierRefactoring refactoring = new RemoveClassModifierRefactoring("abstract", originalClass, nextClass);
					refactorings.add(refactoring);
				}
			}
		}
		if(originalClass.isFinal() != nextClass.isFinal()) {
			finalChanged = true;
			if(nextClass.isFinal()) {
				AddClassModifierRefactoring refactoring = new AddClassModifierRefactoring("final", originalClass, nextClass);
				refactorings.add(refactoring);
			}
			else if(originalClass.isFinal()) {
				RemoveClassModifierRefactoring refactoring = new RemoveClassModifierRefactoring("final", originalClass, nextClass);
				refactorings.add(refactoring);
			}
		}
		if(originalClass.isStatic() != nextClass.isStatic()) {
			staticChanged = true;
			if(nextClass.isStatic()) {
				AddClassModifierRefactoring refactoring = new AddClassModifierRefactoring("static", originalClass, nextClass);
				refactorings.add(refactoring);
			}
			else if(originalClass.isStatic()) {
				RemoveClassModifierRefactoring refactoring = new RemoveClassModifierRefactoring("static", originalClass, nextClass);
				refactorings.add(refactoring);
			}
		}
	}

	public UMLOperationBodyMapper findMapperWithMatchingSignatures(UMLOperation operation1, UMLOperation operation2) {
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			if(mapper.getOperation1() != null && mapper.getOperation1().equalSignature(operation1) && mapper.getOperation2() != null && mapper.getOperation2().equalSignature(operation2)) {
				return mapper;
			}
		}
		return null;
	}

	//the calls that differ between the statements of a non-exact mapping, when there are as many on each side
	public record DifferingCalls(List<AbstractCall> calls1, List<AbstractCall> calls2) {
		private static final DifferingCalls NONE = new DifferingCalls(List.of(), List.of());
	}

	private static DifferingCalls differingCalls(AbstractCodeMapping mapping) {
		if(mapping.isExact()) {
			return DifferingCalls.NONE;
		}
		List<AbstractCall> methodInvocations1 = new ArrayList<>(mapping.getFragment1().getMethodInvocations());
		List<AbstractCall> methodInvocations2 = new ArrayList<>(mapping.getFragment2().getMethodInvocations());
		Set<AbstractCall> intersection = new LinkedHashSet<>(methodInvocations1);
		intersection.retainAll(methodInvocations2);
		methodInvocations1.removeAll(intersection);
		methodInvocations2.removeAll(intersection);
		if(methodInvocations1.size() != methodInvocations2.size()) {
			return DifferingCalls.NONE;
		}
		return new DifferingCalls(methodInvocations1, methodInvocations2);
	}

	//the differing calls of each mapping do not depend on the operations, so a caller checking many pairs of operations
	//passes the same map to compute them once per mapping
	public Set<MethodInvocationReplacement> findMethodInvocationReplacementWithMatchingSignatures(UMLOperation operation1, UMLOperation operation2,
			Map<AbstractCodeMapping, DifferingCalls> differingCallsPerMapping) {
		Set<MethodInvocationReplacement> replacements = new LinkedHashSet<MethodInvocationReplacement>();
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				DifferingCalls differingCalls = differingCallsPerMapping.computeIfAbsent(mapping, UMLClassBaseDiff::differingCalls);
				if(differingCalls != DifferingCalls.NONE) {
					addMethodInvocationReplacement(operation1, operation2, mapper, differingCalls, replacements);
				}
			}
		}
		return replacements;
	}

	//the mappings of the mappers of this class diff with differing calls, which are the only ones that can give method invocation replacements,
	//so a caller checking many pairs of operations collects them once
	public void collectMappingsWithDifferingCalls(List<MappingWithDifferingCalls> mappingsWithDifferingCalls) {
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				DifferingCalls differingCalls = differingCalls(mapping);
				if(differingCalls != DifferingCalls.NONE) {
					mappingsWithDifferingCalls.add(new MappingWithDifferingCalls(this, mapper, differingCalls));
				}
			}
		}
	}

	public record MappingWithDifferingCalls(UMLClassBaseDiff classDiff, UMLOperationBodyMapper mapper, DifferingCalls differingCalls) {
		public void addMethodInvocationReplacement(UMLOperation operation1, UMLOperation operation2, Set<MethodInvocationReplacement> replacements) {
			classDiff.addMethodInvocationReplacement(operation1, operation2, mapper, differingCalls, replacements);
		}
	}

	private void addMethodInvocationReplacement(UMLOperation operation1, UMLOperation operation2, UMLOperationBodyMapper mapper, DifferingCalls differingCalls,
			Set<MethodInvocationReplacement> replacements) {
		List<AbstractCall> methodInvocations1 = differingCalls.calls1();
		List<AbstractCall> methodInvocations2 = differingCalls.calls2();
		AbstractCall matchedCallToOperation1 = null;
		for(AbstractCall call : methodInvocations1) {
			if(call.matchesOperation(operation1, mapper.getContainer1(), this, modelDiff)) {
				matchedCallToOperation1 = call;
				break;
			}
		}
		AbstractCall matchedCallToOperation2 = null;
		if(matchedCallToOperation1 != null) {
			for(AbstractCall call : methodInvocations2) {
				if(call.matchesOperation(operation2, mapper.getContainer2(), this, modelDiff)) {
					matchedCallToOperation2 = call;
					break;
				}
			}
		}
		if(matchedCallToOperation1 != null && matchedCallToOperation2 != null) {
			replacements.add(new MethodInvocationReplacement(matchedCallToOperation1.actualString(), matchedCallToOperation2.actualString(), matchedCallToOperation1, matchedCallToOperation2, ReplacementType.METHOD_INVOCATION));
		}
		else if(matchedCallToOperation1 != null || matchedCallToOperation2 != null) {
			int index = 0;
			if(matchedCallToOperation1 != null) {
				index = methodInvocations1.indexOf(matchedCallToOperation1);
			}
			else if(matchedCallToOperation2 != null) {
				index = methodInvocations2.indexOf(matchedCallToOperation2);
			}
			replacements.add(new MethodInvocationReplacement(methodInvocations1.get(index).actualString(), methodInvocations2.get(index).actualString(), methodInvocations1.get(index), methodInvocations2.get(index), ReplacementType.METHOD_INVOCATION));
		}
	}

	public UMLOperationBodyMapper findMapperWithMatchingSignature2(UMLOperation operation2) {
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			if(mapper.getOperation2() != null && mapper.getOperation2().equalSignature(operation2)) {
				return mapper;
			}
		}
		return null;
	}

	public Set<UMLType> nextClassCommonInterfaces(UMLClassBaseDiff other) {
		Set<UMLType> common = new LinkedHashSet<UMLType>(nextClass.getImplementedInterfaces());
		common.retainAll(other.nextClass.getImplementedInterfaces());
		return common;
	}

	protected void checkForAttributeChanges() throws RefactoringMinerTimedOutException {
		//a field replaced by a same-named property is paired with the backing field it became, and the property is added
		for(Iterator<UMLAttribute> removedAttributeIterator = removedAttributes.iterator(); removedAttributeIterator.hasNext();) {
			UMLAttribute removedAttribute = removedAttributeIterator.next();
			for(UMLAttribute addedAttribute : addedAttributes) {
				UMLAttribute backingField = backingField(removedAttribute, addedAttribute);
				if(backingField != null && addedAttributes.contains(backingField)) {
					UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, backingField, this, modelDiff);
					refactorings.addAll(attributeDiff.getRefactorings(Collections.emptySet()));
					addedAttributes.remove(backingField);
					removedAttributeIterator.remove();
					if(!attributeDiffList.contains(attributeDiff)) {
						attributeDiffList.add(attributeDiff);
					}
					break;
				}
			}
		}
		for(Iterator<UMLAttribute> removedAttributeIterator = removedAttributes.iterator(); removedAttributeIterator.hasNext();) {
			UMLAttribute removedAttribute = removedAttributeIterator.next();
			for(Iterator<UMLAttribute> addedAttributeIterator = addedAttributes.iterator(); addedAttributeIterator.hasNext();) {
				UMLAttribute addedAttribute = addedAttributeIterator.next();
				//the attributes of union members are paired only within the paired members, i.e., not type of { type: 'set-connection-string-error'; errorMessage }
				//with type of { type: 'set-enable-editing-connection-string'; enableEditing } (compass 199d4255)
				if(removedAttribute.getName().equals(addedAttribute.getName()) && !(inUnionMembers(removedAttribute) && inUnionMembers(addedAttribute)) &&
						!replacedByBackedProperty(removedAttribute, addedAttribute) &&
						!PreprocessorBranch.closerVariantExists(removedAttribute, addedAttribute, removedAttributes, addedAttributes,
								UMLAttribute::getEnclosingPreprocessorBranch, (attribute1, attribute2) -> attribute1.getName().equals(attribute2.getName()))) {
					UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, addedAttribute, this, modelDiff);
					refactorings.addAll(attributeDiff.getRefactorings());
					addedAttributeIterator.remove();
					removedAttributeIterator.remove();
					if(!attributeDiffList.contains(attributeDiff)) {
						attributeDiffList.add(attributeDiff);
					}
					break;
				}
			}
		}
		for(Iterator<UMLAttribute> removedAttributeIterator = removedAttributes.iterator(); removedAttributeIterator.hasNext();) {
			UMLAttribute removedAttribute = removedAttributeIterator.next();
			if(removedAttribute.getVariableDeclaration().getInitializer() != null && this.getOriginalClass().uniqueInitializer(removedAttribute)) {
				for(Iterator<UMLAttribute> addedAttributeIterator = addedAttributes.iterator(); addedAttributeIterator.hasNext();) {
					UMLAttribute addedAttribute = addedAttributeIterator.next();
					if(addedAttribute.getVariableDeclaration().getInitializer() != null && this.getNextClass().uniqueInitializer(addedAttribute)) {
						if(removedAttribute.getVariableDeclaration().getInitializer().getString().equals(addedAttribute.getVariableDeclaration().getInitializer().getString())) {
							UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, addedAttribute, this, modelDiff);
							refactorings.addAll(attributeDiff.getRefactorings(Collections.emptySet()));
							addedAttributeIterator.remove();
							removedAttributeIterator.remove();
							if(!attributeDiffList.contains(attributeDiff)) {
								attributeDiffList.add(attributeDiff);
							}
							break;
						}
					}
				}
			}
		}
		//a renamed enum constant keeping its value, which no other enum constant has, i.e., REQUEST_NOT_ALLOW = 2 -> REQUEST_NOT_ALLOWED = 2
		for(Iterator<UMLEnumConstant> removedEnumConstantIterator = removedEnumConstants.iterator(); removedEnumConstantIterator.hasNext();) {
			UMLEnumConstant removedEnumConstant = removedEnumConstantIterator.next();
			if(this.getOriginalClass().uniqueInitializer(removedEnumConstant)) {
				for(Iterator<UMLEnumConstant> addedEnumConstantIterator = addedEnumConstants.iterator(); addedEnumConstantIterator.hasNext();) {
					UMLEnumConstant addedEnumConstant = addedEnumConstantIterator.next();
					if(this.getNextClass().uniqueInitializer(addedEnumConstant) &&
							removedEnumConstant.getVariableDeclaration().getInitializer().getString().equals(addedEnumConstant.getVariableDeclaration().getInitializer().getString())) {
						UMLEnumConstantDiff enumConstantDiff = new UMLEnumConstantDiff(removedEnumConstant, addedEnumConstant, this, modelDiff);
						refactorings.addAll(enumConstantDiff.getRefactorings(Collections.emptySet()));
						addedEnumConstantIterator.remove();
						removedEnumConstantIterator.remove();
						if(!enumConstantDiffList.contains(enumConstantDiff)) {
							enumConstantDiffList.add(enumConstantDiff);
						}
						break;
					}
				}
			}
		}
		for(Iterator<UMLAttribute> removedAttributeIterator = removedAttributes.iterator(); removedAttributeIterator.hasNext();) {
			UMLAttribute removedAttribute = removedAttributeIterator.next();
			if(removedAttribute.getJavadoc() != null && this.getOriginalClass().uniqueJavadoc(removedAttribute)) {
				for(Iterator<UMLAttribute> addedAttributeIterator = addedAttributes.iterator(); addedAttributeIterator.hasNext();) {
					UMLAttribute addedAttribute = addedAttributeIterator.next();
					if(addedAttribute.getJavadoc() != null && this.getNextClass().uniqueJavadoc(addedAttribute)) {
						if(removedAttribute.getJavadoc().equalText(addedAttribute.getJavadoc())) {
							UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, addedAttribute, this, modelDiff);
							refactorings.addAll(attributeDiff.getRefactorings(Collections.emptySet()));
							addedAttributeIterator.remove();
							removedAttributeIterator.remove();
							if(!attributeDiffList.contains(attributeDiff)) {
								attributeDiffList.add(attributeDiff);
							}
							break;
						}
					}
				}
			}
		}
	}

	protected void processAnonymousClasses() {
		for(UMLAnonymousClass umlAnonymousClass : originalClass.getAnonymousClassList()) {
    		if(!nextClass.containsAnonymousWithSameAttributesAndOperations(umlAnonymousClass))
    			this.removedAnonymousClasses.add(umlAnonymousClass);
    	}
    	for(UMLAnonymousClass umlAnonymousClass : nextClass.getAnonymousClassList()) {
    		if(!originalClass.containsAnonymousWithSameAttributesAndOperations(umlAnonymousClass))
    			this.addedAnonymousClasses.add(umlAnonymousClass);
    	}
	}

	protected void processEnumConstants() throws RefactoringMinerTimedOutException {
		for(UMLEnumConstant enumConstant : originalClass.getEnumConstants()) {
			UMLEnumConstant matchingEnumConstant = nextClass.containsEnumConstant(enumConstant);
    		if(matchingEnumConstant == null) {
    			this.removedEnumConstants.add(enumConstant);
    		}
    		else {
    			UMLEnumConstantDiff enumConstantDiff = new UMLEnumConstantDiff(enumConstant, matchingEnumConstant, this, modelDiff);
    			if(!enumConstantDiff.isEmpty()) {
	    			refactorings.addAll(enumConstantDiff.getRefactorings());
	    			this.enumConstantDiffList.add(enumConstantDiff);
    			}
    			else {
    				Pair<UMLEnumConstant, UMLEnumConstant> pair = Pair.of(enumConstant, matchingEnumConstant);
    				if(!this.commonEnumConstants.contains(pair)) {
    					this.commonEnumConstants.add(pair);
    					if(enumConstantDiff.getAnonymousClassDiff().isPresent()) {
        					this.enumConstantDiffList.add(enumConstantDiff);
        				}
    					refactorings.addAll(enumConstantDiff.getRefactorings());
    				}
    			}
    		}
    	}
    	for(UMLEnumConstant enumConstant : nextClass.getEnumConstants()) {
    		UMLEnumConstant matchingEnumConstant = originalClass.containsEnumConstant(enumConstant);
    		if(matchingEnumConstant == null) {
    			this.addedEnumConstants.add(enumConstant);
    		}
    		else {
    			UMLEnumConstantDiff enumConstantDiff = new UMLEnumConstantDiff(matchingEnumConstant, enumConstant, this, modelDiff);
    			if(!enumConstantDiff.isEmpty()) {
	    			refactorings.addAll(enumConstantDiff.getRefactorings());
					this.enumConstantDiffList.add(enumConstantDiff);
    			}
    			else {
    				Pair<UMLEnumConstant, UMLEnumConstant> pair = Pair.of(matchingEnumConstant, enumConstant);
    				if(!this.commonEnumConstants.contains(pair)) {
    					this.commonEnumConstants.add(pair);
    					if(enumConstantDiff.getAnonymousClassDiff().isPresent()) {
        					this.enumConstantDiffList.add(enumConstantDiff);
        				}
    					refactorings.addAll(enumConstantDiff.getRefactorings());
    				}
    			}
    		}
    	}
	}

	protected void processAttributes() throws RefactoringMinerTimedOutException {
		processUnnamedAttributes();
		for(UMLAttribute attribute : originalClass.getAttributes()) {
			if(attribute.getName().isEmpty()) {
				continue;
			}
    		UMLAttribute attributeWithTheSameName = attributeWithTheSameNameInPairedUnionMember(attribute, nextClass, true);
			if(attributeWithTheSameName == null || closerPreprocessorVariantExists(attribute, attributeWithTheSameName, UMLAttribute::equalsIgnoringChangedType)) {
    			this.removedAttributes.add(attribute);
    		}
			else if(!attributeDiffListContainsAttribute(attribute, attributeWithTheSameName)) {
				UMLAttributeDiff attributeDiff = new UMLAttributeDiff(attribute, attributeWithTheSameName, this, modelDiff);
				if(!attributeDiff.isEmpty()) {
					refactorings.addAll(attributeDiff.getRefactorings());
					if(!attributeDiffList.contains(attributeDiff)) {
						attributeDiffList.add(attributeDiff);
					}
				}
				else {
    				addCommonAttributes(attribute, attributeWithTheSameName);
    				if(attributeDiff.encapsulated()) {
    					refactorings.addAll(attributeDiff.getRefactorings());
    				}
    			}
			}
    	}
    	for(UMLAttribute attribute : nextClass.getAttributes()) {
			if(attribute.getName().isEmpty()) {
				continue;
			}
    		UMLAttribute attributeWithTheSameName = attributeWithTheSameNameInPairedUnionMember(attribute, originalClass, false);
			if(attributeWithTheSameName == null || closerPreprocessorVariantExists(attributeWithTheSameName, attribute, UMLAttribute::equalsIgnoringChangedType)) {
    			this.addedAttributes.add(attribute);
    		}
			else if(!attributeDiffListContainsAttribute(attributeWithTheSameName, attribute)) {
				UMLAttributeDiff attributeDiff = new UMLAttributeDiff(attributeWithTheSameName, attribute, this, modelDiff);
				if(!attributeDiff.isEmpty()) {
					refactorings.addAll(attributeDiff.getRefactorings());
					if(!attributeDiffList.contains(attributeDiff)) {
						attributeDiffList.add(attributeDiff);
					}
				}
				else {
    				addCommonAttributes(attributeWithTheSameName, attribute);
    				if(attributeDiff.encapsulated()) {
    					refactorings.addAll(attributeDiff.getRefactorings());
    				}
    			}
			}
    	}
	}

	//the variants of a C/C++ or C# field in sibling preprocessor branches have the same name, so a field is paired only with the variant in the closest branches,
	//i.e., long size of #ifdef X[1] with long size of #ifdef X[1], and a variant without a counterpart is removed or added;
	//the other candidates are the attributes matching with the same relation as the pair, i.e., an equal type when the pair is found by equality,
	//so that typedef uint32_t ctx_option_t is paired with typedef uint32_t ctx_option_t of a reordered branch (curl 6163566461)
	protected boolean closerPreprocessorVariantExists(UMLAttribute originalAttribute, UMLAttribute nextAttribute, BiPredicate<UMLAttribute, UMLAttribute> sameIdentity) {
		if(originalAttribute instanceof UMLEnumConstant || nextAttribute instanceof UMLEnumConstant) {
			return PreprocessorBranch.closerVariantExists(originalAttribute, nextAttribute, originalClass.getEnumConstants(), nextClass.getEnumConstants(),
					UMLAttribute::getEnclosingPreprocessorBranch, sameIdentity);
		}
		return PreprocessorBranch.closerVariantExists(originalAttribute, nextAttribute, originalClass.getAttributes(), nextClass.getAttributes(),
				UMLAttribute::getEnclosingPreprocessorBranch, sameIdentity);
	}

	//the members of the two unions paired in processAttributes, computed once
	private UnionMemberPairs unionMemberPairs;

	//the attribute with the same name of the other class, or, when both classes are unions with object type members, of the paired member of the other union,
	//since several members declare attributes with the same name, i.e., type in each member of type Action = { type: 'set-connection-string-error'; errorMessage } | ...
	private UMLAttribute attributeWithTheSameNameInPairedUnionMember(UMLAttribute attribute, UMLAbstractClass otherClass, boolean original) {
		if(!inUnionMembers(attribute)) {
			return otherClass.attributeWithTheSameNameIgnoringChangedType(attribute);
		}
		return attributeInPairedUnionMember(attribute, original);
	}

	//the attribute is declared by a member of a union, and the other class is also a union
	protected boolean inUnionMembers(UMLAttribute attribute) {
		return attribute.getUnionMember() >= 0 && hasUnionMembers(originalClass) && hasUnionMembers(nextClass);
	}

	//the attribute with the same name in the member of the other union paired with the member of the attribute, or null when the member is not paired
	protected UMLAttribute attributeInPairedUnionMember(UMLAttribute attribute, boolean original) {
		UMLAbstractClass otherClass = original ? nextClass : originalClass;
		if(unionMemberPairs == null) {
			unionMemberPairs = pairUnionMembers(unionMembers(originalClass), unionMembers(nextClass));
		}
		Integer otherMember = original ? unionMemberPairs.get(attribute.getUnionMember()) : unionMemberPairs.inverse(attribute.getUnionMember());
		if(otherMember == null) {
			return null;
		}
		for(UMLAttribute otherAttribute : otherClass.getAttributes()) {
			if(otherAttribute.getUnionMember() == otherMember && otherAttribute.getName().equals(attribute.getName())) {
				return otherAttribute;
			}
		}
		return null;
	}

	private static boolean hasUnionMembers(UMLAbstractClass umlClass) {
		return umlClass.getAttributes().stream().anyMatch(attribute -> attribute.getUnionMember() >= 0);
	}

	private static Map<Integer, List<UMLAttribute>> unionMembers(UMLAbstractClass umlClass) {
		Map<Integer, List<UMLAttribute>> members = new LinkedHashMap<>();
		for(UMLAttribute attribute : umlClass.getAttributes()) {
			if(attribute.getUnionMember() >= 0) {
				members.computeIfAbsent(attribute.getUnionMember(), k -> new ArrayList<>()).add(attribute);
			}
		}
		return members;
	}

	private record UnionMemberPairs(Map<Integer, Integer> pairs) {
		Integer get(int member1) {
			return pairs.get(member1);
		}
		Integer inverse(int member2) {
			for(Map.Entry<Integer, Integer> entry : pairs.entrySet()) {
				if(entry.getValue() == member2) {
					return entry.getKey();
				}
			}
			return null;
		}
	}

	//the members of two unions paired by their identical attributes, when each one is the only best match of the other, i.e., { type: 'set-form-errors'; errors } with itself
	//and { type: 'set-connection-string-state'; newState } with { type: 'set-connection-form-state'; newState }, but not { type: 'set-connection-string-error'; errorMessage }
	//with { type: 'set-enable-editing-connection-string'; enableEditing }, which share no identical attribute (compass 199d4255), then the remaining members with the same
	//attribute names, when no other remaining member has them
	private static UnionMemberPairs pairUnionMembers(Map<Integer, List<UMLAttribute>> members1, Map<Integer, List<UMLAttribute>> members2) {
		Map<Integer, Integer> pairs = new LinkedHashMap<>();
		for(Map.Entry<Integer, List<UMLAttribute>> member1 : members1.entrySet()) {
			Integer best2 = bestUnionMember(member1.getValue(), members2);
			if(best2 != null && member1.getKey().equals(bestUnionMember(members2.get(best2), members1))) {
				pairs.put(member1.getKey(), best2);
			}
		}
		Map<Set<String>, List<Integer>> remaining1 = new LinkedHashMap<>();
		for(Map.Entry<Integer, List<UMLAttribute>> member1 : members1.entrySet()) {
			if(!pairs.containsKey(member1.getKey())) {
				remaining1.computeIfAbsent(attributeNames(member1.getValue()), k -> new ArrayList<>()).add(member1.getKey());
			}
		}
		Map<Set<String>, List<Integer>> remaining2 = new LinkedHashMap<>();
		for(Map.Entry<Integer, List<UMLAttribute>> member2 : members2.entrySet()) {
			if(!pairs.containsValue(member2.getKey())) {
				remaining2.computeIfAbsent(attributeNames(member2.getValue()), k -> new ArrayList<>()).add(member2.getKey());
			}
		}
		for(Map.Entry<Set<String>, List<Integer>> names : remaining1.entrySet()) {
			List<Integer> others = remaining2.get(names.getKey());
			if(names.getValue().size() == 1 && others != null && others.size() == 1) {
				pairs.put(names.getValue().get(0), others.get(0));
			}
		}
		return new UnionMemberPairs(pairs);
	}

	//the only member of the other union with the most identical attributes, or null when none has any or several have as many
	private static Integer bestUnionMember(List<UMLAttribute> member, Map<Integer, List<UMLAttribute>> otherMembers) {
		Integer best = null;
		int max = 0;
		boolean unique = false;
		for(Map.Entry<Integer, List<UMLAttribute>> otherMember : otherMembers.entrySet()) {
			int identical = 0;
			for(UMLAttribute attribute : member) {
				for(UMLAttribute otherAttribute : otherMember.getValue()) {
					if(attribute.getName().equals(otherAttribute.getName()) && attribute.getType() != null && attribute.getType().equals(otherAttribute.getType())) {
						identical++;
						break;
					}
				}
			}
			if(identical > max) {
				max = identical;
				best = otherMember.getKey();
				unique = true;
			}
			else if(identical == max && identical > 0) {
				unique = false;
			}
		}
		return unique ? best : null;
	}

	private static Set<String> attributeNames(List<UMLAttribute> member) {
		Set<String> names = new TreeSet<>();
		for(UMLAttribute attribute : member) {
			names.add(attribute.getName());
		}
		return names;
	}

	//a C/C++ function defined in a branch of a conditional group, whose counterpart in a sibling branch is matched with a function of the same name
	//containing the same conditional group in its body, is extracted from the statements of the corresponding branch of that body,
	//i.e., alloc_thread_stack_node() { #ifdef CONFIG_VMAP_STACK ... #else ... #endif } split into one alloc_thread_stack_node() per branch of #ifdef CONFIG_VMAP_STACK
	private void checkForOperationsSplitByConfiguration() throws RefactoringMinerTimedOutException {
		for(UMLOperation addedOperation : new ArrayList<>(addedOperations)) {
			String preprocessorBranch = addedOperation.getPreprocessorBranch();
			if(preprocessorBranch == null) {
				continue;
			}
			String innermost = preprocessorBranch.contains(" > ") ? preprocessorBranch.substring(preprocessorBranch.lastIndexOf(" > ") + " > ".length()) : preprocessorBranch;
			String group = normalizedDirective(innermost.substring(0, innermost.lastIndexOf('[')));
			int branch = Integer.parseInt(innermost.substring(innermost.lastIndexOf('[') + 1, innermost.length() - 1));
			for(UMLOperationBodyMapper mapper : new ArrayList<>(operationBodyMapperList)) {
				UMLOperation operation1 = mapper.getOperation1();
				UMLOperation operation2 = mapper.getOperation2();
				if(operation1 == null || operation2 == null || !operation1.getName().equals(addedOperation.getName()) || !operation2.inSiblingPreprocessorBranch(addedOperation) ||
						mapper.getNonMappedLeavesT1().isEmpty() && mapper.getNonMappedInnerNodesT1().isEmpty()) {
					continue;
				}
				int[] range = conditionalBranchRange(operation1, group, branch);
				AbstractCall invocation = range != null ? callTo(addedOperation) : null;
				if(invocation == null) {
					continue;
				}
				Map<String, String> parameterToArgumentMap = new LinkedHashMap<>();
				for(String parameterName : addedOperation.getParameterNameList()) {
					parameterToArgumentMap.put(parameterName, parameterName);
				}
				UMLOperationBodyMapper splitMapper = new UMLOperationBodyMapper(mapper, addedOperation, new LinkedHashMap<>(), parameterToArgumentMap, this, invocation, false, Optional.empty(), Optional.empty());
				if(splitMapper.getMappings().isEmpty() || splitMapper.getExactMatches().isEmpty() || !splitMapper.getMappings().stream().allMatch(mapping ->
						mapping.getFragment1().getLocationInfo().getStartOffset() >= range[0] && mapping.getFragment1().getLocationInfo().getEndOffset() <= range[1])) {
					continue;
				}
				ExtractOperationRefactoring refactoring = new ExtractOperationRefactoring(splitMapper, operation2, List.of(invocation));
				refactorings.add(refactoring);
				mapper.addChildMapper(splitMapper);
				processMapperRefactorings(splitMapper, refactorings);
				addedOperations.remove(addedOperation);
				break;
			}
		}
	}

	//the directive of a conditional group without the spaces and its #, i.e., ifdef CONFIG_VMAP_STACK for #  ifdef CONFIG_VMAP_STACK
	private static String normalizedDirective(String directive) {
		return directive.replace("#", " ").trim().replaceAll("\\s+", " ");
	}

	//the [start, end) of the branch of the conditional group with the directive in the body of the operation
	private int[] conditionalBranchRange(UMLOperation operation, String group, int branch) {
		if(!(originalClass instanceof UMLClass umlClass)) {
			return null;
		}
		LocationInfo location = operation.getLocationInfo();
		for(UMLPreprocessorStatement statement : umlClass.getPreprocessorStatements()) {
			LocationInfo statementLocation = statement.getLocationInfo();
			if(statement.isOpeningConditional() && statementLocation.getStartOffset() > location.getStartOffset() && statementLocation.getEndOffset() <= location.getEndOffset() &&
					normalizedDirective(statement.toString()).equals(group)) {
				List<Integer> starts = new ArrayList<>();
				starts.add(statementLocation.getStartOffset());
				for(UMLPreprocessorStatement alternative : umlClass.getPreprocessorStatements()) {
					if(alternative.getPrevious().isPresent() && alternative.getPrevious().get() == statement && alternative.isConditional()) {
						starts.add(alternative.getLocationInfo().getStartOffset());
					}
				}
				Collections.sort(starts);
				if(branch < starts.size()) {
					return new int[] {starts.get(branch), branch + 1 < starts.size() ? starts.get(branch + 1) : statementLocation.getEndOffset()};
				}
			}
		}
		return null;
	}

	//a call to the operation in the next class, from a compatible preprocessor branch
	private AbstractCall callTo(UMLOperation operation) {
		for(UMLOperation caller : nextClass.getOperations()) {
			for(AbstractCall call : caller.getAllOperationInvocations()) {
				if(call.getName().equals(operation.getName()) && call.matchesOperation(operation, caller, this, modelDiff)) {
					return call;
				}
			}
		}
		return null;
	}

	//the attributes without name, i.e., the unnamed bit-fields unsigned :0; of C/C++, are paired in order,
	//and the others are neither removed nor added, since they cannot be renamed or moved
	private void processUnnamedAttributes() throws RefactoringMinerTimedOutException {
		List<UMLAttribute> unnamed1 = new ArrayList<>();
		for(UMLAttribute attribute : originalClass.getAttributes()) {
			if(attribute.getName().isEmpty()) {
				unnamed1.add(attribute);
			}
		}
		List<UMLAttribute> unnamed2 = new ArrayList<>();
		for(UMLAttribute attribute : nextClass.getAttributes()) {
			if(attribute.getName().isEmpty()) {
				unnamed2.add(attribute);
			}
		}
		for(int i=0; i<Math.min(unnamed1.size(), unnamed2.size()); i++) {
			UMLAttributeDiff attributeDiff = new UMLAttributeDiff(unnamed1.get(i), unnamed2.get(i), this, modelDiff);
			if(!attributeDiff.isEmpty()) {
				attributeDiffList.add(attributeDiff);
			}
			else {
				addCommonAttributes(unnamed1.get(i), unnamed2.get(i));
			}
		}
	}

	//the operation shares its name with another operation of the class, i.e., the overload signatures of a TypeScript method and its implementation
	//the parameter types that changed are unions with a member of the other type, i.e., the declaration
	//getSpeakerActor(speaker: foundry.data.ChatSpeakerSource | foundry.data.ChatSpeakerData) -> getSpeakerActor(speaker: foundry.documents.ChatSpeakerData) (pf2e 4a785a63)
	private static boolean sharedUnionMembers(UMLOperation operation1, UMLOperation operation2) {
		List<UMLParameter> parameters1 = operation1.getParametersWithoutReturnType();
		List<UMLParameter> parameters2 = operation2.getParametersWithoutReturnType();
		if(parameters1.size() != parameters2.size())
			return false;
		boolean union = false;
		for(int i=0; i<parameters1.size(); i++) {
			UMLType type1 = parameters1.get(i).getType();
			UMLType type2 = parameters2.get(i).getType();
			if(type1 == null || type2 == null || type1.equals(type2))
				continue;
			if(!(type1 instanceof ListCompositeType || type2 instanceof ListCompositeType))
				return false;
			if(!unionMembers(type1).stream().anyMatch(member -> unionMembers(type2).contains(member)))
				return false;
			union = true;
		}
		return union;
	}

	//the members of a union type without their qualifiers, i.e., ChatSpeakerSource and ChatSpeakerData of foundry.data.ChatSpeakerSource | foundry.data.ChatSpeakerData
	private static List<String> unionMembers(UMLType type) {
		List<String> members = new ArrayList<>();
		if(type instanceof ListCompositeType composite && composite.getKind().equals(ListCompositeType.Kind.UNION)) {
			for(UMLType member : composite.getTypes())
				members.add(simpleName(member));
		}
		else {
			members.add(simpleName(type));
		}
		return members;
	}

	private static String simpleName(UMLType type) {
		String classType = type.getClassType();
		return classType.substring(classType.lastIndexOf('.') + 1) + type.typeArgumentsToString();
	}

	private static int equalOperations(UMLAbstractClass umlClass, UMLOperation operation) {
		int count = 0;
		for(UMLOperation o : umlClass.getOperations()) {
			if(o.equals(operation)) {
				count++;
			}
		}
		return count;
	}

	//the overloads with the same number of parameters and an identical parameter whose type no other overload with the same name has at that position in each class
	private boolean distinguishingParameter(UMLOperation removedOperation, UMLOperation addedOperation) {
		List<UMLParameter> parameters1 = removedOperation.getParametersWithoutReturnType();
		List<UMLParameter> parameters2 = addedOperation.getParametersWithoutReturnType();
		if(parameters1.size() != parameters2.size()) {
			return false;
		}
		for(int i=0; i<parameters1.size(); i++) {
			UMLParameter parameter1 = parameters1.get(i);
			UMLParameter parameter2 = parameters2.get(i);
			if(parameter1.getName().equals(parameter2.getName()) && parameter1.getType().equals(parameter2.getType()) &&
					uniqueParameterType(originalClass, removedOperation, i) && uniqueParameterType(nextClass, addedOperation, i)) {
				return true;
			}
		}
		return false;
	}

	private static boolean uniqueParameterType(UMLAbstractClass umlClass, UMLOperation operation, int index) {
		UMLType type = operation.getParametersWithoutReturnType().get(index).getType();
		for(UMLOperation other : umlClass.getOperations()) {
			if(other != operation && other.getName().equals(operation.getName())) {
				List<UMLParameter> parameters = other.getParametersWithoutReturnType();
				if(parameters.size() > index && parameters.get(index).getType().equals(type)) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean overloaded(UMLAbstractClass umlClass, UMLOperation operation) {
		for(UMLOperation other : umlClass.getOperations()) {
			if(other != operation && other.getName().equals(operation.getName()))
				return true;
		}
		return false;
	}

	protected void processOperations() throws RefactoringMinerTimedOutException {
		for(UMLOperation operation : originalClass.getOperations()) {
			UMLOperation operationWithTheSameSignature = nextClass.operationWithTheSameSignatureIgnoringChangedTypes(operation);
			boolean skip = false;
			if(operationWithTheSameSignature != null && originalClass.isInterface() && !operation.getName().equals(operationWithTheSameSignature.getName()) ) {
				for(UMLOperation operation1 : originalClass.getOperations()) {
					if(operation1.equalSignatureRelaxedReturnType(operationWithTheSameSignature)) {
						skip = true;
						break;
					}
				}
			}
			if(operationWithTheSameSignature == null) {
				this.removedOperations.add(operation);
			}
			else if(!mapperListContainsOperation(operation, operationWithTheSameSignature) && !skip) {
				UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(operation, operationWithTheSameSignature, this);
				this.addOperationBodyMapper(mapper);
			}
		}
		for(UMLOperation operation : nextClass.getOperations()) {
			UMLOperation operationWithTheSameSignature = originalClass.operationWithTheSameSignatureIgnoringChangedTypes(operation);
			boolean skip = false;
			if(operationWithTheSameSignature != null && nextClass.isInterface() && !operation.getName().equals(operationWithTheSameSignature.getName()) ) {
				for(UMLOperation operation2 : nextClass.getOperations()) {
					if(operation2.equalSignatureRelaxedReturnType(operationWithTheSameSignature)) {
						skip = true;
						break;
					}
				}
			}
			if(operationWithTheSameSignature == null) {
				this.addedOperations.add(operation);
			}
			else if(!mapperListContainsOperation(operationWithTheSameSignature, operation) && !skip) {
				UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(operationWithTheSameSignature, operation, this);
				this.addOperationBodyMapper(mapper);
			}
		}
	}

	private boolean attributeDiffListContainsAttribute(UMLAttribute attribute1, UMLAttribute attribute2) {
		for(UMLAttributeDiff diff : attributeDiffList) {
			if(diff.getRemovedAttribute().equals(attribute1) || diff.getAddedAttribute().equals(attribute2))
				return true;
		}
		return false;
	}

	public boolean matches(String className) {
		return this.originalClass.getName().equals(className) ||
				this.nextClass.getName().equals(className);
	}

	public boolean matches(UMLType type) {
		return this.originalClass.getName().endsWith("." + type.getClassType()) ||
				this.nextClass.getName().endsWith("." + type.getClassType());
	}

	//return true if "classMoveDiff" represents the move of a class that is inner to this.originalClass
	public boolean isInnerClassMove(UMLClassBaseDiff classDiff) {
		if(this.originalClass.isInnerClass(classDiff.originalClass) && this.nextClass.isInnerClass(classDiff.nextClass))
			return true;
		return false;
	}

	public boolean nextClassImportsType(String targetClass) {
		return nextClass.importsType(targetClass);
	}

	public boolean originalClassImportsType(String targetClass) {
		return originalClass.importsType(targetClass);
	}

	public List<UMLAttribute> nextClassAttributesOfType(String targetClass) {
		return nextClass.attributesOfType(targetClass);
	}

	public List<UMLAttribute> originalClassAttributesOfType(String targetClass) {
		return originalClass.attributesOfType(targetClass);
	}

	private void reportAddedImplementedInterface(UMLType implementedInterface) {
		this.addedImplementedInterfaces.add(implementedInterface);
	}

	private void reportRemovedImplementedInterface(UMLType implementedInterface) {
		this.removedImplementedInterfaces.add(implementedInterface);
	}

	private void setVisibilityChanged(boolean visibilityChanged) {
		this.visibilityChanged = visibilityChanged;
	}

	private void setOldVisibility(Visibility oldVisibility) {
		this.oldVisibility = oldVisibility;
	}

	private void setNewVisibility(Visibility newVisibility) {
		this.newVisibility = newVisibility;
	}

	private void setAbstractionChanged(boolean abstractionChanged) {
		this.abstractionChanged = abstractionChanged;
	}

	private void setOldAbstraction(boolean oldAbstraction) {
		this.oldAbstraction = oldAbstraction;
	}

	private void setNewAbstraction(boolean newAbstraction) {
		this.newAbstraction = newAbstraction;
	}

	private void setSuperclassChanged(boolean superclassChanged) {
		this.superclassChanged = superclassChanged;
	}

	private void setOldSuperclass(UMLType oldSuperclass) {
		this.oldSuperclass = oldSuperclass;
	}

	private void setNewSuperclass(UMLType newSuperclass) {
		this.newSuperclass = newSuperclass;
	}

	public UMLType getSuperclass() {
		if(!superclassChanged && oldSuperclass != null && newSuperclass != null)
			return oldSuperclass;
		return null;
	}

	public UMLType getOldSuperclass() {
		return oldSuperclass;
	}

	public UMLType getNewSuperclass() {
		return newSuperclass;
	}

	public List<UMLType> getAddedImplementedInterfaces() {
		return addedImplementedInterfaces;
	}

	public List<UMLType> getRemovedImplementedInterfaces() {
		return removedImplementedInterfaces;
	}

	public Optional<Pair<UMLType, UMLType>> getImplementedInterfaceBecomesSuperclass() {
		return implementedInterfaceBecomesSuperclass;
	}

	public Optional<Pair<UMLType, UMLType>> getSuperclassBecomesImplementedInterface() {
		return superclassBecomesImplementedInterface;
	}

	public Optional<Pair<UMLType, UMLType>> getCommonFunctionType() {
		return commonFunctionType;
	}

	public Optional<UMLForwardDeclarationListDiff> getForwardDeclarationListDiff() {
		return forwardDeclarationListDiff;
	}

	public Optional<UMLProblemDeclarationListDiff> getProblemDeclarationListDiff() {
		return problemDeclarationListDiff;
	}

	public Optional<UMLStaticAssertionDeclarationListDiff> getStaticAssertionDeclarationListDiff() {
		return staticAssertionDeclarationListDiff;
	}

	public Optional<UMLPreprocessorStatementListDiff> getPreprocessorStatementListDiff() {
		return preprocessorStatementListDiff;
	}

	public boolean hasBothAddedAndRemovedPreprocessorStatements() {
		if(preprocessorStatementListDiff.isPresent()) {
			return preprocessorStatementListDiff.get().getAddedStatements().size() > 0 && preprocessorStatementListDiff.get().getRemovedStatements().size() > 0;
		}
		return false;
	}

	public void findPreprocessorStatementChanges(String nameBefore, String nameAfter) {
		if(preprocessorStatementListDiff.isPresent()) {
			preprocessorStatementListDiff.get().findPreprocessorStatementChanges(nameBefore, nameAfter);
		}
	}

	public boolean containsOperationWithTheSameSignatureInOriginalClass(UMLOperation operation) {
		for(UMLOperation originalOperation : originalClass.getOperations()) {
			if(originalOperation.equalSignatureWithIdenticalNameIgnoringChangedTypes(operation))
				return true;
		}
		return false;
	}

	public boolean containsOperationWithTheSameSignatureInNextClass(UMLOperation operation) {
		for(UMLOperation originalOperation : nextClass.getOperations()) {
			if(originalOperation.equalSignatureWithIdenticalNameIgnoringChangedTypes(operation))
				return true;
		}
		return false;
	}

	public boolean containsConcreteOperationWithTheSameSignatureInNextClass(UMLOperation operation) {
		for(UMLOperation originalOperation : nextClass.getOperations()) {
			if(originalOperation.getBody() != null && originalOperation.equalSignatureWithIdenticalNameIgnoringChangedTypes(operation))
				return true;
		}
		return false;
	}

	public UMLOperation containsAddedOperationWithTheSameSignature(UMLOperation operation) {
		for(UMLOperation addedOperation : addedOperations) {
			if(addedOperation.equalSignature(operation))
				return addedOperation;
		}
		return null;
	}

	public UMLOperation containsRemovedOperationWithTheSameSignature(UMLOperation operation) {
		for(UMLOperation removedOperation : removedOperations) {
			if(removedOperation.equalSignature(operation))
				return removedOperation;
		}
		return null;
	}

	public List<UMLOperation> removedOperationWithTheSameName(UMLOperation operation) {
		List<UMLOperation> matchingOperations = new ArrayList<>();
		for(UMLOperation removedOperation : removedOperations) {
			if(removedOperation.getName().equals(operation.getName()))
				matchingOperations.add(removedOperation);
		}
		return matchingOperations;
	}

	public UMLAttribute containsAddedAttributeWithTheSameSignature(UMLAttribute attribute) {
		for(UMLAttribute addedAttribute : addedAttributes) {
			if(addedAttribute.equalsIgnoringChangedVisibility(attribute))
				return addedAttribute;
		}
		return null;
	}

	public UMLAttribute containsRemovedAttributeWithTheSameSignature(UMLAttribute attribute) {
		for(UMLAttribute removedAttribute : removedAttributes) {
			if(removedAttribute.equalsIgnoringChangedVisibility(attribute))
				return removedAttribute;
		}
		return null;
	}

	public UMLAttribute containsRemovedAttributeWithTheSameNameIgnoringChangedType(UMLAttribute attribute) {
		for(UMLAttribute removedAttribute : removedAttributes) {
			if(removedAttribute.equalsIgnoringChangedType(attribute))
				return removedAttribute;
		}
		return null;
	}

	private static final Set<String> REACT_LIFECYCLE_METHODS = Set.of("componentDidMount", "componentDidUpdate", "componentWillUnmount",
			"componentWillReceiveProps", "UNSAFE_componentWillReceiveProps", "componentWillMount", "UNSAFE_componentWillMount",
			"componentWillUpdate", "UNSAFE_componentWillUpdate");

	//the statements of the lifecycle methods of a React class component moved to the callbacks of the effects of the function component replacing it,
	//i.e., componentDidMount() { this.fetchGeniusSong(); } -> useEffect(() => { fetchGeniusSong(); }, []);
	//a lifecycle method can be split into several effects, so each statement goes to the effect with the most mappings,
	//with at least one exact mapping and at least as many exact mappings as the others, i.e., window.addEventListener('resize', this.resizeHandler, false);
	//and this.resize(); moved together to useEffect(() => { window.addEventListener('resize', onResize, false); resize(); ... }, [resize, onResize]);
	//componentWillUnmount moves to the cleanup function returned by an effect that received the statements of another lifecycle method,
	//i.e., window.removeEventListener('resize', this.resizeHandler, false); -> return () => { window.removeEventListener('resize', onResize, false); };
	private Set<UMLOperation> mapLifecycleMethodsToEffects(UMLClass classComponent, UMLOperation functionComponent) throws RefactoringMinerTimedOutException {
		Set<UMLOperation> movedLifecycleMethods = new LinkedHashSet<>();
		Map<LambdaExpressionObject, LambdaExpressionObject> cleanupEffects = new LinkedHashMap<>();
		List<LambdaExpressionObject> effectCallbacks = effectCallbacks(functionComponent, cleanupEffects);
		if(effectCallbacks.isEmpty()) {
			return movedLifecycleMethods;
		}
		List<UMLOperationBodyMapper> candidates = new ArrayList<>();
		List<UMLOperationBodyMapper> cleanupCandidates = new ArrayList<>();
		for(UMLOperation lifecycleMethod : classComponent.getOperations()) {
			if(REACT_LIFECYCLE_METHODS.contains(lifecycleMethod.getName()) && !containsMapperForOperation1(lifecycleMethod)) {
				Map<String, String> classToFunctionComponent = classToFunctionComponentReplacements(lifecycleMethod, functionComponent);
				boolean unmount = lifecycleMethod.getName().equals("componentWillUnmount");
				for(LambdaExpressionObject callback : unmount ? cleanupEffects.keySet() : effectCallbacks) {
					UMLOperationBodyMapper effectMapper = new UMLOperationBodyMapper(lifecycleMethod, callback, this, classToFunctionComponent);
					if(effectMapper.mappingsWithoutBlocks() > 0) {
						(unmount ? cleanupCandidates : candidates).add(effectMapper);
					}
				}
			}
		}
		candidates.sort((m1, m2) -> Integer.compare(m2.mappingsWithoutBlocks(), m1.mappingsWithoutBlocks()));
		cleanupCandidates.sort((m1, m2) -> Integer.compare(m2.mappingsWithoutBlocks(), m1.mappingsWithoutBlocks()));
		Set<AbstractCodeFragment> movedStatements1 = new LinkedHashSet<>();
		Set<AbstractCodeFragment> movedStatements2 = new LinkedHashSet<>();
		List<UMLOperationBodyMapper> accepted = new ArrayList<>();
		for(UMLOperationBodyMapper candidate : candidates) {
			int mappings = candidate.mappingsWithoutBlocks();
			int exactMatches = candidate.exactMatches();
			if(exactMatches > 0 && exactMatches >= mappings - exactMatches && !overlaps(candidate, movedStatements1, movedStatements2)) {
				accepted.add(candidate);
				addMovedStatements(candidate, movedStatements1, movedStatements2);
			}
		}
		Set<VariableDeclarationContainer> effectsWithMovedCode = new LinkedHashSet<>();
		for(UMLOperationBodyMapper mapper : accepted) {
			effectsWithMovedCode.add(mapper.getContainer2());
		}
		for(UMLOperationBodyMapper candidate : cleanupCandidates) {
			if(effectsWithMovedCode.contains(cleanupEffects.get(candidate.getContainer2())) && !overlaps(candidate, movedStatements1, movedStatements2)) {
				accepted.add(candidate);
				addMovedStatements(candidate, movedStatements1, movedStatements2);
			}
		}
		for(UMLOperationBodyMapper effectMapper : accepted) {
			MoveCodeRefactoring ref = new MoveCodeRefactoring(effectMapper.getContainer1(), functionComponent, effectMapper, Type.REACT_COMPONENT_MIGRATION);
			refactorings.add(ref);
			movedLifecycleMethods.add((UMLOperation)effectMapper.getContainer1());
		}
		return movedLifecycleMethods;
	}

	//the blocks are mapped with each effect, i.e., the body of the lifecycle method with the body of the callback
	private static boolean overlaps(UMLOperationBodyMapper mapper, Set<AbstractCodeFragment> movedStatements1, Set<AbstractCodeFragment> movedStatements2) {
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(!mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
					(movedStatements1.contains(mapping.getFragment1()) || movedStatements2.contains(mapping.getFragment2()))) {
				return true;
			}
		}
		return false;
	}

	private static void addMovedStatements(UMLOperationBodyMapper mapper, Set<AbstractCodeFragment> movedStatements1, Set<AbstractCodeFragment> movedStatements2) {
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			movedStatements1.add(mapping.getFragment1());
			movedStatements2.add(mapping.getFragment2());
		}
	}

	private static final Pattern SINGLE_PROPERTY_OBJECT = Pattern.compile("\\{\\s*(\\w+)\\s*:\\s*(.+?)\\s*\\}");

	//the state, props and members of a class component become the state variables, props and functions of a function component,
	//i.e., this.state.showCopied -> showCopied, nextProps.copied -> copied, this.resize() -> resize(),
	//and this.setState({ showCopied: true }) -> setShowCopied(true) when the function component calls the setter of a useState
	private static Map<String, String> classToFunctionComponentReplacements(UMLOperation lifecycleMethod, UMLOperation functionComponent) {
		Map<String, String> replacements = new LinkedHashMap<>();
		Set<String> functionComponentCalls = new LinkedHashSet<>();
		for(AbstractCall call : functionComponent.getAllOperationInvocations()) {
			functionComponentCalls.add(call.getName());
		}
		for(AbstractCall call : lifecycleMethod.getAllOperationInvocations()) {
			if(call.getName().equals("setState") && call.arguments().size() == 1) {
				Matcher matcher = SINGLE_PROPERTY_OBJECT.matcher(call.arguments().get(0));
				if(matcher.matches()) {
					String state = matcher.group(1);
					String setter = "set" + Character.toUpperCase(state.charAt(0)) + state.substring(1);
					if(functionComponentCalls.contains(setter)) {
						replacements.put(call.getString(), setter + "(" + matcher.group(2) + ")");
					}
				}
			}
		}
		for(String prefix : List.of("this.state.", "this.props.", "nextProps.", "prevProps.", "prevState.", "this.")) {
			replacements.put(prefix, "");
		}
		return replacements;
	}

	//the callbacks of useEffect(() => {...}, [dependencies]) and useLayoutEffect in the body of a React Function Component,
	//and the cleanup functions they return with the callback returning them, i.e., return () => { window.removeEventListener('resize', onResize, false); };
	private static List<LambdaExpressionObject> effectCallbacks(UMLOperation component, Map<LambdaExpressionObject, LambdaExpressionObject> cleanupEffects) {
		List<LambdaExpressionObject> callbacks = new ArrayList<>();
		if(component.getBody() == null) {
			return callbacks;
		}
		for(AbstractCodeFragment statement : component.getBody().getCompositeStatement().getLeaves()) {
			AbstractCall call = statement.invocationCoveringEntireFragment();
			if(call != null && (call.getName().equals("useEffect") || call.getName().equals("useLayoutEffect")) && call.arguments().size() > 0) {
				for(LambdaExpressionObject lambda : statement.getLambdas()) {
					if(lambda.getBody() != null && call.arguments().get(0).equals(lambda.getString())) {
						callbacks.add(lambda);
						for(AbstractCodeFragment effectStatement : lambda.getBody().getCompositeStatement().getLeaves()) {
							if(effectStatement.getLocationInfo().getCodeElementType().equals(CodeElementType.RETURN_STATEMENT)) {
								for(LambdaExpressionObject cleanup : effectStatement.getLambdas()) {
									if(cleanup.getBody() != null) {
										cleanupEffects.put(cleanup, lambda);
									}
								}
							}
						}
					}
				}
			}
		}
		return callbacks;
	}

	private void processInheritance() {
		if(originalClass.getSuperclass() != null && nextClass.getSuperclass() != null) {
			if(!originalClass.getSuperclass().equals(nextClass.getSuperclass())) {
				setSuperclassChanged(true);
			}
			else if(!originalClass.getSuperclass().equalsQualified(nextClass.getSuperclass())) {
				setSuperclassChanged(true);
			}
			if(!originalClass.getSuperclass().toString().equals(nextClass.getSuperclass().toString())) {
				setSuperclassChanged(true);
			}
			setOldSuperclass(originalClass.getSuperclass());
			setNewSuperclass(nextClass.getSuperclass());
		}
		else if(originalClass.getSuperclass() != null && nextClass.getSuperclass() == null) {
			setSuperclassChanged(true);
			setOldSuperclass(originalClass.getSuperclass());
			setNewSuperclass(nextClass.getSuperclass());
			if(nextClass.getImplementedInterfaces().contains(originalClass.getSuperclass())) {
				int index = nextClass.getImplementedInterfaces().indexOf(originalClass.getSuperclass());
				Pair<UMLType, UMLType> pair = Pair.of(originalClass.getSuperclass(), nextClass.getImplementedInterfaces().get(index));
				superclassBecomesImplementedInterface = Optional.of(pair);
			}
		}
		else if(originalClass.getSuperclass() == null && nextClass.getSuperclass() != null) {
			setSuperclassChanged(true);
			setOldSuperclass(originalClass.getSuperclass());
			setNewSuperclass(nextClass.getSuperclass());
			if(originalClass.getImplementedInterfaces().contains(nextClass.getSuperclass())) {
				int index = originalClass.getImplementedInterfaces().indexOf(nextClass.getSuperclass());
				Pair<UMLType, UMLType> pair = Pair.of(originalClass.getImplementedInterfaces().get(index), nextClass.getSuperclass());
				implementedInterfaceBecomesSuperclass = Optional.of(pair);
			}
		}
		for(UMLType implementedInterface : originalClass.getImplementedInterfaces()) {
			if(!nextClass.getImplementedInterfaces().contains(implementedInterface)) {
				boolean skip = false;
				if(implementedInterfaceBecomesSuperclass.isPresent()) {
					Pair<UMLType, UMLType> pair = implementedInterfaceBecomesSuperclass.get();
					if(pair.getLeft().equals(implementedInterface)) {
						skip = true;
					}
				}
				if(!skip) {
					reportRemovedImplementedInterface(implementedInterface);
				}
			}
		}
		for(UMLType implementedInterface : nextClass.getImplementedInterfaces()) {
			if(!originalClass.getImplementedInterfaces().contains(implementedInterface)) {
				boolean skip = false;
				if(superclassBecomesImplementedInterface.isPresent()) {
					Pair<UMLType, UMLType> pair = superclassBecomesImplementedInterface.get();
					if(pair.getRight().equals(implementedInterface)) {
						skip = true;
					}
				}
				if(!skip) {
					reportAddedImplementedInterface(implementedInterface);
				}
			}
		}
	}

	private void extractParametersFromCsvFile(List<List<String>> testParameters, String csvFile) {
		try {
			List<String> tests = readCsvFile(csvFile);
			for (String test : tests) {
				List<String> parameters = extractParametersFromCsv(test);
				testParameters.add(parameters);
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	private List<String> readCsvFile(String csvFile) throws IOException {
		List<String> parameters = new ArrayList<>();
		BufferedReader br = new BufferedReader(new FileReader(csvFile));
		String line = br.readLine();
		while(line != null) {
			parameters.add(line);
			line = br.readLine();
		}
		br.close();
		return parameters;
	}

	private static List<String> extractParametersFromCsv(String s) {
		List<String> parameters = new ArrayList<>();
		String[] tokens = s.split(",");
		for(String token : tokens) {
			String trimmed = token.trim();
			if(trimmed.startsWith("\"")) {
				trimmed = trimmed.substring(1, trimmed.length());
			}
			if(trimmed.endsWith("\"")) {
				trimmed = trimmed.substring(0, trimmed.length()-1);
			}
			parameters.add(trimmed);
		}
		return parameters;
	}

	private void checkForInlinedOperationsToExtractedOperations(List<UMLOperationBodyMapper> extractedBodyMappers) throws RefactoringMinerTimedOutException {
		List<UMLOperation> operationsToBeRemoved = new ArrayList<UMLOperation>();
		List<UMLOperationBodyMapper> inlinedOperationMappers = new ArrayList<UMLOperationBodyMapper>();
		boolean inlinedToExtracted = false;
		for(UMLOperationBodyMapper mapper : extractedBodyMappers) {
			InlineOperationDetection detection = new InlineOperationDetection(mapper, removedOperations, this, modelDiff);
			List<UMLOperation> sortedRemovedOperations = detection.getRemovedOperationsSortedByCalls();
			for(UMLOperation removedOperation : sortedRemovedOperations) {
				List<InlineOperationRefactoring> refs = detection.check(removedOperation);
				for(InlineOperationRefactoring refactoring : refs) {
					refactorings.add(refactoring);
					UMLOperationBodyMapper operationBodyMapper = refactoring.getBodyMapper();
					inlinedOperationMappers.add(operationBodyMapper);
					mapper.addChildMapper(operationBodyMapper);
					operationsToBeRemoved.add(removedOperation);
					inlinedToExtracted = true;
					//check if the Javadoc of the inlined method matches the Javadoc of the method calling the extracted one
					if(removedOperation.getJavadoc() != null && mapper.getParentMapper().getOperation2() != null && mapper.getParentMapper().getOperation2().getJavadoc() != null &&
							removedOperation.getJavadoc().getText().equals(mapper.getParentMapper().getOperation2().getJavadoc().getText())) {
						UMLJavadocDiff diff = new UMLJavadocDiff(removedOperation.getJavadoc(), mapper.getParentMapper().getOperation2().getJavadoc());
						mapper.getParentMapper().updateJavadocDiff(diff);
					}
					//check if the Javadoc of the method from which the extracted method was extracted matches the Javadoc of the extracted method
					if(mapper.getParentMapper().getOperation1() != null && mapper.getParentMapper().getOperation1().getJavadoc() != null &&
							mapper.getOperation2() != null && mapper.getOperation2().getJavadoc() != null &&
							mapper.getParentMapper().getOperation1().getJavadoc().getText().equals(mapper.getOperation2().getJavadoc().getText())) {
						UMLJavadocDiff diff = new UMLJavadocDiff(mapper.getParentMapper().getOperation1().getJavadoc(), mapper.getOperation2().getJavadoc());
						mapper.updateJavadocDiff(diff);
					}
				}
			}
		}
		if(inlinedToExtracted) {
			MappingOptimizer optimizer = new MappingOptimizer(this);
			for(UMLOperationBodyMapper mapper : extractedBodyMappers) {
				int size = refactorings.size();
				optimizer.optimizeDuplicateMappingsForInline(mapper, refactorings);
				if(refactorings.size() < size) {
					//refactoring has been removed
					for(UMLOperationBodyMapper operationBodyMapper : inlinedOperationMappers) {
						operationsToBeRemoved.remove(operationBodyMapper.getContainer1());
					}
				}
			}
		}
		for(UMLOperationBodyMapper operationBodyMapper : inlinedOperationMappers) {
			processMapperRefactorings(operationBodyMapper, refactorings);
		}
		removedOperations.removeAll(operationsToBeRemoved);
	}

	private void checkForInlinedOperations() throws RefactoringMinerTimedOutException {
		List<UMLOperation> operationsToBeRemoved = new ArrayList<UMLOperation>();
		List<UMLOperationBodyMapper> inlinedOperationMappers = new ArrayList<UMLOperationBodyMapper>();
		//the removed nested operations can be inlined to their parent operations, like the added nested operations are extracted,
		//i.e., function mockGlobal() nested in the arrow function createSchemaFetch, passed by its name { mockGlobal }
		List<UMLOperation> allRemovedOperations = new ArrayList<>(removedOperations);
		allRemovedOperations.addAll(removedNestedOperations);
		for(UMLOperationBodyMapper mapper : getOperationBodyMapperList()) {
			InlineOperationDetection detection = new InlineOperationDetection(mapper, allRemovedOperations, this, modelDiff);
			List<UMLOperation> sortedRemovedOperations = detection.getRemovedOperationsSortedByCalls();
			for(UMLOperation removedOperation : sortedRemovedOperations) {
				List<InlineOperationRefactoring> refs = detection.check(removedOperation);
				//like checkForExtractedOperations, a refactoring with the same mappings as an earlier one is a duplicate, and one including all mappings of an earlier one
				//with the same description replaces it, i.e., updateLastDiff() inlined as nested call of getDiff() and as removed operation (apollo-client c3fceda8)
				List<InlineOperationRefactoring> duplicates = new ArrayList<>();
				List<InlineOperationRefactoring> superSets = new ArrayList<>();
				List<InlineOperationRefactoring> subSets = new ArrayList<>();
				for(InlineOperationRefactoring refactoring : refs) {
					for(Refactoring r : refactorings) {
						if(r instanceof InlineOperationRefactoring inline) {
							if(inline.getBodyMapper().getMappings().equals(refactoring.getBodyMapper().getMappings())) {
								duplicates.add(refactoring);
							}
							else if(inline.toString().equals(refactoring.toString()) &&
									refactoring.getBodyMapper().getMappings().containsAll(inline.getBodyMapper().getMappings())) {
								superSets.add(refactoring);
								subSets.add(inline);
							}
						}
					}
				}
				for(InlineOperationRefactoring refactoring : refs) {
					if(!duplicates.contains(refactoring)) {
						if(superSets.contains(refactoring)) {
							refactorings.removeAll(subSets);
						}
						refactorings.add(refactoring);
						UMLOperationBodyMapper operationBodyMapper = refactoring.getBodyMapper();
						inlinedOperationMappers.add(operationBodyMapper);
						mapper.addChildMapper(operationBodyMapper);
						operationsToBeRemoved.add(removedOperation);
					}
				}
			}
		}
		Set<Refactoring> refactoringsToBeAdded = new LinkedHashSet<Refactoring>();
		for(Refactoring r : refactorings) {
			if(r instanceof MergeOperationRefactoring) {
				MergeOperationRefactoring merge = (MergeOperationRefactoring)r;
				for(UMLOperationBodyMapper mapper : merge.getMappers()) {
					InlineOperationDetection detection = new InlineOperationDetection(mapper, removedOperations, this, modelDiff);
					List<UMLOperation> sortedRemovedOperations = detection.getRemovedOperationsSortedByCalls();
					for(UMLOperation removedOperation : sortedRemovedOperations) {
						List<InlineOperationRefactoring> refs = detection.check(removedOperation);
						for(InlineOperationRefactoring refactoring : refs) {
							refactoringsToBeAdded.add(refactoring);
							UMLOperationBodyMapper operationBodyMapper = refactoring.getBodyMapper();
							inlinedOperationMappers.add(operationBodyMapper);
							mapper.addChildMapper(operationBodyMapper);
							operationsToBeRemoved.add(removedOperation);
						}
					}
				}
			}
		}
		refactorings.addAll(refactoringsToBeAdded);
		MappingOptimizer optimizer = new MappingOptimizer(this);
		for(UMLOperationBodyMapper mapper : getOperationBodyMapperList()) {
			optimizer.optimizeDuplicateMappingsForInline(mapper, refactorings);
		}
		for(UMLOperationBodyMapper operationBodyMapper : inlinedOperationMappers) {
			processMapperRefactorings(operationBodyMapper, refactorings);
		}
		removedOperations.removeAll(operationsToBeRemoved);
		removedNestedOperations.removeAll(operationsToBeRemoved);
	}

	//an added method with the body of a removed function of the same file is moved, not extracted,
	//i.e., module function findAutoIncrementField() -> static _findAutoIncrementField() of class Model (sequelize d2545644)
	private boolean removedOperationWithIdenticalBodyInAnotherClassOfTheFile(UMLOperation addedOperation) {
		if(modelDiff == null || addedOperation.getBody() == null) {
			return false;
		}
		for(UMLOperation removedOperation : modelDiff.getRemovedOperationsInFile(addedOperation.getLocationInfo().getFilePath())) {
			if(!removedOperation.getClassName().equals(addedOperation.getClassName()) && removedOperation.getBody() != null &&
					removedOperation.stringRepresentation().equals(addedOperation.stringRepresentation())) {
				return true;
			}
		}
		return false;
	}

	private List<UMLOperationBodyMapper> checkForExtractedOperationsWithCallsInOtherMappers() throws RefactoringMinerTimedOutException {
		List<UMLOperation> operationsToBeRemoved = new ArrayList<UMLOperation>();
		List<UMLOperationBodyMapper> extractedOperationMappers = new ArrayList<UMLOperationBodyMapper>();
		Set<UMLOperationBodyMapper> parentMappersToBeOptimized = new LinkedHashSet<UMLOperationBodyMapper>();
		List<UMLOperation> allAddedOperations = new ArrayList<>(addedOperations);
		allAddedOperations.addAll(getAddedNestedOperations());
		for(UMLOperationBodyMapper mapper : getOperationBodyMapperList()) {
			if(!mapper.getNonMappedLeavesT1().isEmpty() || !mapper.getNonMappedInnerNodesT1().isEmpty()) {
				ExtractOperationDetection detection = new ExtractOperationDetection(mapper, allAddedOperations, this, modelDiff, true);
				List<UMLOperation> sortedAddedOperations = detection.getAddedOperationsSortedByCalls();
				for(UMLOperation addedOperation : sortedAddedOperations) {
					if(removedOperationWithIdenticalBodyInAnotherClassOfTheFile(addedOperation)) {
						continue;
					}
					List<ExtractOperationRefactoring> refs = detection.check(addedOperation);
					for(ExtractOperationRefactoring refactoring : refs) {
						UMLOperationBodyMapper operationBodyMapper = refactoring.getBodyMapper();
						boolean objectCreation = false;
						for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
							AbstractCall call1 = mapping.getFragment1().creationCoveringEntireFragment();
							AbstractCall call2 = mapping.getFragment2().creationCoveringEntireFragment();
							if(call1 != null && call2 != null && call1.identicalName(call2)) {
								objectCreation = true;
								break;
							}
						}
						boolean duplicate = false;
						for(Refactoring r : refactorings) {
							if(r instanceof ExtractOperationRefactoring) {
								ExtractOperationRefactoring ex = (ExtractOperationRefactoring)r;
								if(ex.getBodyMapper().getMappings().equals(refactoring.getBodyMapper().getMappings())) {
									duplicate = true;
								}
							}
						}
						if(!duplicate && (operationBodyMapper.exactMatches() > 1 || objectCreation)) {
							refactorings.add(refactoring);
							extractedOperationMappers.add(operationBodyMapper);
							mapper.addChildMapper(operationBodyMapper);
							parentMappersToBeOptimized.add(mapper);
							operationsToBeRemoved.add(addedOperation);
						}
					}
				}
				//check if container2 calls another mapper
				if(mapper.getMappings().size() == 0) {
					for(UMLOperationBodyMapper mapper2 : getOperationBodyMapperList()) {
						if(!mapper.equals(mapper2) && containCallToOperation(mapper2.getContainer2(), mapper.getContainer2()) && mapper.getChildMappers().size() == 0) {
							ExtractOperationDetection detection2 = new ExtractOperationDetection(mapper, List.of(mapper2.getOperation2()), this, modelDiff, false);
							List<ExtractOperationRefactoring> refs = detection2.check(mapper2.getOperation2());
							for(ExtractOperationRefactoring refactoring : refs) {
								UMLOperationBodyMapper operationBodyMapper = refactoring.getBodyMapper();
								if(operationBodyMapper.exactMatches() > 1) {
									refactorings.add(refactoring);
									extractedOperationMappers.add(operationBodyMapper);
									mapper.addChildMapper(operationBodyMapper);
									parentMappersToBeOptimized.add(mapper);
									//operationsToBeRemoved.add(addedOperation);
								}
							}
						}
					}
				}
			}
		}
		MappingOptimizer optimizer = new MappingOptimizer(this);
		for(UMLOperationBodyMapper mapper : parentMappersToBeOptimized) {
			optimizer.optimizeDuplicateMappingsForExtract(mapper, refactorings);
		}
		for(UMLOperationBodyMapper operationBodyMapper : extractedOperationMappers) {
			processMapperRefactorings(operationBodyMapper, refactorings);
		}
		addedOperations.removeAll(operationsToBeRemoved);
		return extractedOperationMappers;
	}

	public boolean isEmpty() {
		return addedOperations.isEmpty() && removedOperations.isEmpty() &&
			addedAttributes.isEmpty() && removedAttributes.isEmpty() &&
			addedEnumConstants.isEmpty() && removedEnumConstants.isEmpty() &&
			attributeDiffList.isEmpty() &&
			operationBodyMapperList.isEmpty() && enumConstantDiffList.isEmpty() && annotationListDiff.isEmpty() && typeParameterDiffList.isEmpty() &&
			!visibilityChanged && !abstractionChanged && !finalChanged && !staticChanged && !superclassChanged;
	}

	public String toString() {
		StringBuilder sb = new StringBuilder();
		sb.append(originalClass.getName()).append(":").append("\n");
		if(visibilityChanged) {
			sb.append("\t").append("visibility changed from " + oldVisibility + " to " + newVisibility).append("\n");
		}
		if(abstractionChanged) {
			sb.append("\t").append("abstraction changed from " + (oldAbstraction ? "abstract" : "concrete") + " to " +
					(newAbstraction ? "abstract" : "concrete")).append("\n");
		}
		Collections.sort(removedOperations);
		for(UMLOperation umlOperation : removedOperations) {
			sb.append("operation " + umlOperation + " removed").append("\n");
		}
		Collections.sort(addedOperations);
		for(UMLOperation umlOperation : addedOperations) {
			sb.append("operation " + umlOperation + " added").append("\n");
		}
		Collections.sort(removedAttributes);
		for(UMLAttribute umlAttribute : removedAttributes) {
			sb.append("attribute " + umlAttribute + " removed").append("\n");
		}
		Collections.sort(addedAttributes);
		for(UMLAttribute umlAttribute : addedAttributes) {
			sb.append("attribute " + umlAttribute + " added").append("\n");
		}
		for(UMLAttributeDiff attributeDiff : attributeDiffList) {
			sb.append(attributeDiff);
		}
		Collections.sort(operationBodyMapperList);
		for(UMLOperationBodyMapper operationBodyMapper : operationBodyMapperList) {
			sb.append(operationBodyMapper).append("\n");
		}
		return sb.toString();
	}

	public int compareTo(UMLClassBaseDiff other) {
		if(!this.originalClass.getName().equals(other.originalClass.getName()))
			return this.originalClass.getName().compareTo(other.originalClass.getName());
		else
			return this.nextClass.getName().compareTo(other.nextClass.getName());
	}

	public boolean samePackage() {
		if(!originalClass.getPackageName().equals(nextClass.getPackageName()))
			return false;
		//the package of a TypeScript or JavaScript class is the name of its file, so the classes of same-named files in different directories, i.e., output.js, are in different modules,
		//unless the file itself moved, i.e., with its folder (Move Source Folder)
		String file1 = originalClass.getSourceFile();
		String file2 = nextClass.getSourceFile();
		if(modelDiff != null && PathFileUtils.isTypeScriptFile(file1) && PathFileUtils.isTypeScriptFile(file2) && !directory(file1).equals(directory(file2))) {
			return !containsFile(modelDiff.getChildModel(), file1) && !containsFile(modelDiff.getParentModel(), file2);
		}
		return true;
	}

	private static String directory(String filePath) {
		return filePath.contains("/") ? filePath.substring(0, filePath.lastIndexOf('/')) : "";
	}

	private static boolean containsFile(UMLModel model, String filePath) {
		if(model == null)
			return false;
		for(UMLClass umlClass : model.getClassList()) {
			if(umlClass.getSourceFile().equals(filePath))
				return true;
		}
		return false;
	}

	protected boolean differentParameterNames(UMLOperation operation1, UMLOperation operation2) {
		if(operation1 != null && operation2 != null && !operation1.getParameterNameList().equals(operation2.getParameterNameList())) {
			int methodsWithIdenticalName1 = 0;
			for(UMLOperation operation : originalClass.getOperations()) {
				if(operation != operation1 && operation.getName().equals(operation1.getName()) && !operation.hasVarargsParameter()) {
					methodsWithIdenticalName1++;
				}
			}
			int methodsWithIdenticalName2 = 0;
			for(UMLOperation operation : nextClass.getOperations()) {
				if(operation != operation2 && operation.getName().equals(operation2.getName()) && !operation.hasVarargsParameter()) {
					methodsWithIdenticalName2++;
				}
			}
			if(methodsWithIdenticalName1 > 0 && methodsWithIdenticalName2 > 0) {
				return true;
			}
		}
		return false;
	}

	private List<UMLJavadoc> findUnmatchedJavadocsInMethodBodiesBefore() {
		List<UMLJavadoc> list = new ArrayList<UMLJavadoc>();
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			if(mapper.getCommentListDiff() != null) {
				for(UMLComment comment : mapper.getCommentListDiff().getDeletedComments()) {
					if(comment.getJavaDoc().isPresent()) {
						list.add(comment.getJavaDoc().get());
					}
				}
			}
		}
		return list;
	}

	protected boolean testAnnotationMismatch(UMLOperation op1, UMLOperation op2) {
		if(op1.hasTestAnnotation() && !op2.hasTestAnnotation() && !op2.hasParameterizedTestAnnotation()) {
			for(UMLOperation operation : nextClass.getOperations()) {
				if(!operation.equals(op2) && operation.getName().equals(op1.getName()) && (operation.hasTestAnnotation() || operation.hasParameterizedTestAnnotation())) {
					return true;
				}
			}
		}
		return false;
	}

	//the statements of a method left behind in an added method calling it, the mirror of an extracted method, whose call site is in the added method,
	//i.e., var relativePosition = helpers.getRelativePosition(e, chart); of createEvent(e, chart) -> var pos = helpers.getRelativePosition(event, chart);
	//of the added fromNativeEvent(event, chart), which calls createEvent(type, chart, pos.x, pos.y, event) (Chart.js 312773ba)
	static UMLOperationBodyMapper codeMovedToAddedCaller(UMLOperationBodyMapper mapper, UMLOperation addedOperation, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		if(mapper.nonMappedElementsT1() == 0 || addedOperation.equals(mapper.getContainer2()) || addedOperation.getBody() == null) {
			return null;
		}
		List<String> argumentsOfTargetCalls = new ArrayList<String>();
		for(AbstractCall invocation : addedOperation.getAllOperationInvocations()) {
			if(invocation.getName().equals(mapper.getContainer2().getName()) &&
					invocation.matchesOperation(mapper.getContainer2(), addedOperation, classDiff, classDiff != null ? classDiff.getModelDiff() : null)) {
				argumentsOfTargetCalls.addAll(invocation.arguments());
			}
		}
		if(argumentsOfTargetCalls.isEmpty()) {
			return null;
		}
		UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapper, addedOperation, classDiff);
		if(moveCodeMapper.getMappings().isEmpty()) {
			return null;
		}
		List<String> parameters1 = mapper.getContainer1().getParameterNameList();
		List<String> parameters2 = addedOperation.getParameterNameList();
		//the value computed by the moved code is passed to the method, i.e., pos in createEvent(type, chart, pos.x, pos.y, event)
		boolean passedToTarget = false;
		for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
			for(VariableDeclaration declaration : mapping.getFragment2().getVariableDeclarations()) {
				Pattern name = Pattern.compile("(?<![\\w$.])" + Pattern.quote(declaration.getVariableName()) + "(?![\\w$])");
				for(String argument : argumentsOfTargetCalls) {
					if(name.matcher(argument).find()) {
						passedToTarget = true;
					}
				}
			}
		}
		if(!passedToTarget) {
			return null;
		}
		for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
			for(Replacement replacement : mapping.getReplacements()) {
				//a parameter of the method passed to the parameter of the added method at the same position, or the variable declared by the moved statement renamed
				boolean parameter = parameters1.indexOf(replacement.getBefore()) != -1 && parameters1.indexOf(replacement.getBefore()) == parameters2.indexOf(replacement.getAfter());
				boolean declaredVariable = mapping.getFragment1().getVariableDeclaration(replacement.getBefore()) != null &&
						mapping.getFragment2().getVariableDeclaration(replacement.getAfter()) != null;
				if(!replacement.getType().equals(ReplacementType.VARIABLE_NAME) || !(parameter || declaredVariable)) {
					return null;
				}
			}
		}
		return moveCodeMapper;
	}

	//a function of the class (module) moved into a function of the same class as a nested function, the opposite of checkForNestedOperationsMovedToContainer,
	//i.e., the functions wrapped in the extracted function applyDecs2203Factory() { function memberDec(...) {...} ... }, before they are checked as inlined to the extracted function
	private void checkForOperationsMovedToNestedOperations(List<UMLOperationBodyMapper> extractedBodyMappers) throws RefactoringMinerTimedOutException {
		if(modelDiff == null || removedOperations.isEmpty()) {
			return;
		}
		List<UMLOperation> containers = new ArrayList<>(addedOperations);
		for(UMLOperationBodyMapper mapper : extractedBodyMappers) {
			if(mapper.getOperation2() != null && !containers.contains(mapper.getOperation2())) {
				containers.add(mapper.getOperation2());
			}
		}
		for(UMLOperation removedOperation : new ArrayList<>(removedOperations)) {
			for(UMLOperation container : containers) {
				MoveOperationRefactoring refactoring = null;
				for(UMLOperation nestedOperation : container.getNestedOperations()) {
					if(nestedOperation.equalSignature(removedOperation)) {
						refactoring = modelDiff.operationMovedToNestedOperation(removedOperation, nestedOperation, this);
						if(refactoring != null) {
							break;
						}
					}
				}
				if(refactoring != null) {
					refactorings.add(refactoring);
					refactorings.addAll(refactoring.getBodyMapper().getRefactorings());
					removedOperations.remove(removedOperation);
					break;
				}
			}
		}
	}

	//a nested function moved out of the function nesting it to the class (module), with the same Move Method logic as for a nested function of a moved method,
	//before the removed nested functions are matched with the added functions as renamed
	private void checkForNestedOperationsMovedToContainer() throws RefactoringMinerTimedOutException {
		if(modelDiff == null) {
			return;
		}
		for(UMLOperation nestedOperation : new ArrayList<>(removedNestedOperations)) {
			for(UMLOperationBodyMapper mapper : new ArrayList<>(operationBodyMapperList)) {
				if(mapper.getOperation1() == null || mapper.getOperation2() == null || !mapper.getOperation1().getNestedOperations().contains(nestedOperation)) {
					continue;
				}
				for(UMLOperation addedOperation : new ArrayList<>(addedOperations)) {
					MoveOperationRefactoring refactoring = modelDiff.nestedOperationMovedToContainer(nestedOperation, mapper.getOperation1(), mapper.getOperation2(), addedOperation, this);
					if(refactoring != null) {
						refactorings.add(refactoring);
						refactorings.addAll(refactoring.getBodyMapper().getRefactorings());
						removedNestedOperations.remove(nestedOperation);
						addedOperations.remove(addedOperation);
						break;
					}
				}
				break;
			}
		}
	}

	//the operations of the anonymous classes replaced with lambdas, which are not matched with the lambdas, are removed nested operations of the container,
	//i.e., acceptConnections() of new NamedRunnable("MockWebServer %s", port) {...} replaced with the lambda of executor.execute("MockWebServer $port") {...}
	private void processAnonymousClassesReplacedWithLambdas() {
		Map<UMLAnonymousClass, Set<UMLOperation>> lambdaMatchedOperations = new LinkedHashMap<>();
		for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
			for(Refactoring r : mapper.getRefactoringsAfterPostProcessing()) {
				if(r instanceof ReplaceAnonymousWithLambdaRefactoring replaceAnonymous) {
					lambdaMatchedOperations.computeIfAbsent(replaceAnonymous.getAnonymousClass(), k -> new LinkedHashSet<>()).add(replaceAnonymous.getAnonymousClassOperation());
				}
			}
		}
		for(Map.Entry<UMLAnonymousClass, Set<UMLOperation>> entry : lambdaMatchedOperations.entrySet()) {
			for(UMLOperation operation : entry.getKey().getOperations()) {
				if(!entry.getValue().contains(operation) && !removedNestedOperations.contains(operation)) {
					removedNestedOperations.add(operation);
				}
			}
		}
	}

	protected void createBodyMappers() throws RefactoringMinerTimedOutException {
		List<UMLOperation> removedOperationsToBeRemoved = new ArrayList<UMLOperation>();
		List<UMLOperation> addedOperationsToBeRemoved = new ArrayList<UMLOperation>();
		Map<UMLOperation, UMLOperation> renamedWithIdenticalBody = operationsRenamedWithIdenticalBody();
		Set<UMLOperation> originalOperationsToSkip = Collections.newSetFromMap(new IdentityHashMap<>());
		Set<UMLOperation> nextOperationsToSkip = Collections.newSetFromMap(new IdentityHashMap<>());
		for(Map.Entry<UMLOperation, UMLOperation> entry : renamedWithIdenticalBody.entrySet()) {
			UMLOperation originalOperation = entry.getKey();
			UMLOperation nextOperation = entry.getValue();
			UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(originalOperation, nextOperation, this);
			this.addOperationBodyMapper(operationBodyMapper);
			refactorings.add(new RenameOperationRefactoring(operationBodyMapper, new HashSet<MethodInvocationReplacement>()));
			removedOperations.remove(originalOperation);
			addedOperations.remove(nextOperation);
			originalOperationsToSkip.add(originalOperation);
			nextOperationsToSkip.add(nextOperation);
		}
		//a method that loses its same-signature partner to a renamed method is removed or added, unless another method with its signature is left to pair with it,
		//i.e., the first of two test_to_string4 in the old file is still paired with the new test_to_string4 when the second is renamed to test_to_string5
		for(UMLOperation nextOperation : nextClass.getOperations()) {
			if(!nextOperationsToSkip.contains(nextOperation) && partnersRenamedWithIdenticalBody(nextOperation, originalClass.getOperations(), originalOperationsToSkip)) {
				nextOperationsToSkip.add(nextOperation);
				if(!addedOperations.contains(nextOperation)) {
					addedOperations.add(nextOperation);
				}
			}
		}
		for(UMLOperation originalOperation : originalClass.getOperations()) {
			if(!originalOperationsToSkip.contains(originalOperation) && partnersRenamedWithIdenticalBody(originalOperation, nextClass.getOperations(), nextOperationsToSkip)) {
				originalOperationsToSkip.add(originalOperation);
				if(!removedOperations.contains(originalOperation)) {
					removedOperations.add(originalOperation);
				}
			}
		}
		//the operations with identical signatures in both classes, i.e., a TypeScript overload signature and its implementation, are paired in order
		Set<UMLOperation> nextOperationsWithMapper = Collections.newSetFromMap(new IdentityHashMap<>());
		for(UMLOperation originalOperation : originalClass.getOperations()) {
			if(originalOperationsToSkip.contains(originalOperation)) {
				continue;
			}
			boolean pairInOrder = originalClass.operationsWithTheSameQualifiedSignature(originalOperation).size() > 1 && nextClass.operationsWithTheSameQualifiedSignature(originalOperation).size() > 1;
			//an operation with several partners of its signature is paired with the most similar one, and the others are added,
			//i.e., Model.prototype.update -> static update and not update of the Instance class merged into Model (sequelize d2545644)
			List<UMLOperationBodyMapper> candidateMappers = new ArrayList<>();
			for(UMLOperation nextOperation : nextClass.getOperations()) {
				//a next operation is paired with one original operation, i.e., the overload signature fromUUIDs(uuids: string[]): Promise<ClientDocument[]>;
				//and not its implementation with the same signature, whose return type changes (pf2e 4a785a63 uuid-utils.ts)
				if(nextOperationsWithMapper.contains(nextOperation) || nextOperationsToSkip.contains(nextOperation)) {
					continue;
				}
				if(originalOperation.equalsQualified(nextOperation) && !differentParameterNames(originalOperation, nextOperation)) {
					if(getModelDiff() != null) {
						List<UMLOperationBodyMapper> mappers = getModelDiff().findMappersWithMatchingSignature2(nextOperation);
						if(mappers.size() > 0) {
							UMLOperation operation1 = mappers.get(0).getOperation1();
							if(!operation1.equalSignature(originalOperation) &&
									getModelDiff().commonlyImplementedOperations(operation1, nextOperation, this)) {
								if(!removedOperations.contains(originalOperation)) {
									removedOperations.add(originalOperation);
								}
								break;
							}
						}
					}
					boolean matchFound = removedOrAddedOperationWithIdenticalBody(originalOperation, nextOperation, removedOperationsToBeRemoved, addedOperationsToBeRemoved);
					if(!matchFound) {
						UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(originalOperation, nextOperation, this);
						if(originalOperation.getJavadoc() == null && nextOperation.getJavadoc() != null) {
							List<UMLJavadoc> list = findUnmatchedJavadocsInMethodBodiesBefore();
							for(UMLJavadoc doc : list) {
								if(doc.getText().equals(nextOperation.getJavadoc().getText())) {
									UMLJavadocDiff diff = new UMLJavadocDiff(doc, nextOperation.getJavadoc());
									operationBodyMapper.updateJavadocDiff(diff);
									break;
								}
							}
						}
						if(pairInOrder) {
							this.addOperationBodyMapper(operationBodyMapper);
							nextOperationsWithMapper.add(nextOperation);
							break;
						}
						candidateMappers.add(operationBodyMapper);
					}
				}
			}
			if(!candidateMappers.isEmpty()) {
				UMLOperationBodyMapper bestMapper = Collections.min(candidateMappers);
				this.addOperationBodyMapper(bestMapper);
				nextOperationsWithMapper.add(bestMapper.getOperation2());
				for(UMLOperationBodyMapper mapper : candidateMappers) {
					if(mapper != bestMapper && !addedOperations.contains(mapper.getOperation2())) {
						addedOperations.add(mapper.getOperation2());
					}
				}
			}
		}
		//the mappers of the operations themselves, as an overload signature equals its implementation when their return types change together,
		//i.e., getCondition(slug: string, ...): ConditionPF2e | null; and getCondition(slug: string, ...): ConditionPF2e | null {...} -> ConditionPF2e<null> | null (pf2e 4a785a63)
		for(UMLOperation operation : originalClass.getOperations()) {
			int index = nextClass.getOperations().indexOf(operation);
			if(!containsMapperForSameOperation1(operation) && index != -1 && !removedOperations.contains(operation) && !originalOperationsToSkip.contains(operation) &&
					!nextOperationsToSkip.contains(nextClass.getOperations().get(index)) && !differentParameterNames(operation, nextClass.getOperations().get(index))) {
				int lastIndex = nextClass.getOperations().lastIndexOf(operation);
				int finalIndex = index;
				if(index != lastIndex) {
					//the equal operations without a mapper, i.e., the overloads of a Python method differing only in their return type
					List<Integer> candidates = new ArrayList<>();
					for(int i=index; i<=lastIndex; i++) {
						UMLOperation candidate = nextClass.getOperations().get(i);
						if(candidate.equals(operation) && !containsMapperForSameOperation2(candidate)) {
							candidates.add(i);
						}
					}
					if(candidates.isEmpty()) {
						finalIndex = lastIndex;
					}
					else {
						finalIndex = candidates.get(0);
						if(!operation.isConstructor()) {
							double minDistance = operation.getReturnParameter().getType().normalizedNameDistance(nextClass.getOperations().get(finalIndex).getReturnParameter().getType());
							for(int i=1; i<candidates.size(); i++) {
								double distance = operation.getReturnParameter().getType().normalizedNameDistance(nextClass.getOperations().get(candidates.get(i)).getReturnParameter().getType());
								if(distance < minDistance) {
									minDistance = distance;
									finalIndex = candidates.get(i);
								}
							}
						}
					}
				}
				UMLOperation nextOperation = nextClass.getOperations().get(finalIndex);
				//the equal operations of the next class are all paired with fewer equal operations, i.e., the overloads
				//function duplicate<T extends foundry.abstract.Document>(original: T): T["data"]; and function duplicate<T extends foundry.abstract.DocumentData>(original: T): RawObject<T>;
				//removed, as function duplicate<T>(original: T): T; is kept (pf2e 4a785a63 helpers.d.ts)
				if(containsMapperForSameOperation2(nextOperation) && equalOperations(originalClass, operation) > equalOperations(nextClass, operation)) {
					continue;
				}
				boolean matchFound = removedOrAddedOperationWithIdenticalBody(operation, nextOperation, removedOperationsToBeRemoved, addedOperationsToBeRemoved);
				if(!matchFound) {
					UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(operation, nextOperation, this);
					this.addOperationBodyMapper(operationBodyMapper);
				}
			}
		}
		for(UMLOperation removedOperation : removedOperations) {
			for(UMLOperation addedOperation : addedOperations) {
				if(closerPreprocessorVariantExists(removedOperation, addedOperation, removedOperations, addedOperations)) {
					continue;
				}
				if(removedOperation.equalsIgnoringVisibility(addedOperation) && !differentParameterNames(removedOperation, addedOperation)) {
					UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
					this.addOperationBodyMapper(operationBodyMapper);
					removedOperationsToBeRemoved.add(removedOperation);
					addedOperationsToBeRemoved.add(addedOperation);
				}
				else if(removedOperation.equalsIgnoringAbstraction(addedOperation) && !differentParameterNames(removedOperation, addedOperation) && !containsMapperForOperation1(removedOperation)) {
					UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
					this.addOperationBodyMapper(operationBodyMapper);
				}
				else if(!typeParameterDiffList.isEmpty() && removedOperation.equalsIgnoringParentClassTypeParameterChange(addedOperation, typeParameterDiffList) &&
						!differentParameterNames(removedOperation, addedOperation)) {
					UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
					this.addOperationBodyMapper(operationBodyMapper);
					removedOperationsToBeRemoved.add(removedOperation);
					addedOperationsToBeRemoved.add(addedOperation);
				}
				else if(removedOperation.equalsIgnoringNameCase(addedOperation) && !differentParameterNames(removedOperation, addedOperation)) {
					UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
					if(!removedOperation.getName().equals(addedOperation.getName()) &&
							!(removedOperation.isConstructor() && addedOperation.isConstructor())) {
						RenameOperationRefactoring rename = new RenameOperationRefactoring(operationBodyMapper, new HashSet<MethodInvocationReplacement>());
						refactorings.add(rename);
					}
					this.addOperationBodyMapper(operationBodyMapper);
					removedOperationsToBeRemoved.add(removedOperation);
					addedOperationsToBeRemoved.add(addedOperation);
				}
				//the overloads differing only in the bounds of their type parameters are paired once,
				//i.e., diffCollection<T extends foundry.data.ActiveEffectSource>(...) -> diffCollection<T extends foundry.documents.ActiveEffectSource>(...) (pf2e 4a785a63)
				else if(removedOperation.equalsIgnoringTypeParameters(addedOperation) && !differentParameterNames(removedOperation, addedOperation) &&
						Math.abs(removedOperations.size() - addedOperations.size()) <= 1 && !testAnnotationMismatch(removedOperation, addedOperation) &&
						!removedOperationsToBeRemoved.contains(removedOperation) && !addedOperationsToBeRemoved.contains(addedOperation)) {
					UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
					this.addOperationBodyMapper(operationBodyMapper);
					removedOperationsToBeRemoved.add(removedOperation);
					addedOperationsToBeRemoved.add(addedOperation);
				}
				else if(removedOperation.equalSignatureWithIdenticalNameIgnoringChangedTypesToFromObject(addedOperation) && !differentParameterNames(removedOperation, addedOperation) &&
						removedOperations.size() == addedOperations.size() && !mapperListContainsOperation(removedOperation, addedOperation)) {
					UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
					this.addOperationBodyMapper(operationBodyMapper);
					removedOperationsToBeRemoved.add(removedOperation);
					addedOperationsToBeRemoved.add(addedOperation);
				}
				//the overload declarations without bodies with changed types, which are the closest declarations of each other with the same name and parameter names,
				//and the declarations with a name unique in both classes, i.e., static registerSheet<TDocument ...>(documentClass: ConstructorOf<TDocument>, ...): void;
				//-> static registerSheet<T ...>(documentClass: ConstructorOf<T>, ...): void; next to unregisterSheet (pf2e 4a785a63 document-sheet-config.d.ts),
				//i.e., the overload createEmbeddedDocuments(embeddedName: "Item", data: PreCreate<ItemSourcePF2e>[], context?: DocumentModificationContext): Promise<ItemPF2e[]>;
				//-> createEmbeddedDocuments(embeddedName: "Item", data: PreCreate<ItemSourcePF2e>[], context?: DocumentModificationContext<this>): Promise<ItemPF2e<this>[]>; (pf2e 4a785a63)
				else if(removedOperation.getBody() == null && addedOperation.getBody() == null && removedOperation.getDefaultExpression() == null && addedOperation.getDefaultExpression() == null && removedOperation.getName().equals(addedOperation.getName()) &&
						(overloaded(originalClass, removedOperation) == overloaded(nextClass, addedOperation) || sharedUnionMembers(removedOperation, addedOperation)) &&
						!removedOperationsToBeRemoved.contains(removedOperation) && !addedOperationsToBeRemoved.contains(addedOperation) &&
						!differentParameterNames(removedOperation, addedOperation) &&
						nextClass.operationWithTheSameSignatureIgnoringChangedTypes(removedOperation) == addedOperation &&
						originalClass.operationWithTheSameSignatureIgnoringChangedTypes(addedOperation) == removedOperation &&
						!mapperListContainsOperation(removedOperation, addedOperation)) {
					UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
					this.addOperationBodyMapper(operationBodyMapper);
					removedOperationsToBeRemoved.add(removedOperation);
					addedOperationsToBeRemoved.add(addedOperation);
				}
				//the overload declarations without bodies with renamed parameters and changed types, which are told apart by an identical parameter,
				//i.e., deleteEmbeddedDocuments(embeddedName: "Item", dataId: string[], context?: DocumentModificationContext): Promise<Item[]>;
				//-> deleteEmbeddedDocuments(embeddedName: "Item", ids: string[], context?: DocumentModificationContext<this>): Promise<CollectionValue<this["items"]>[]>; (pf2e 4a785a63 actor.d.ts)
				else if(removedOperation.getBody() == null && addedOperation.getBody() == null && removedOperation.getName().equals(addedOperation.getName()) &&
						overloaded(originalClass, removedOperation) && overloaded(nextClass, addedOperation) &&
						!removedOperationsToBeRemoved.contains(removedOperation) && !addedOperationsToBeRemoved.contains(addedOperation) &&
						distinguishingParameter(removedOperation, addedOperation) && !mapperListContainsOperation(removedOperation, addedOperation)) {
					UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
					this.addOperationBodyMapper(operationBodyMapper);
					removedOperationsToBeRemoved.add(removedOperation);
					addedOperationsToBeRemoved.add(addedOperation);
				}
			}
		}
		removedOperations.removeAll(removedOperationsToBeRemoved);
		addedOperations.removeAll(addedOperationsToBeRemoved);
		for(UMLOperation removedOperation : removedOperations) {
			if(!removedOperation.getAnnotations().isEmpty() && this.getOriginalClass().uniqueAnnotation(removedOperation)) {
				for(UMLOperation addedOperation : addedOperations) {
					if(!addedOperation.getAnnotations().isEmpty() && this.getNextClass().uniqueAnnotation(addedOperation)) {
						//the unique identical annotations pair renamed operations with empty bodies, i.e., @Theory allIntsOk(int) -> @Theory theory(int),
						//and operations with the same name whose bodies are rewritten, when an annotation has arguments identifying the operation,
						//i.e., @router.get("/api/me") me(user) -> me(user, settings), but not a marker annotation, i.e., @Override or @Inject
						if(removedOperation.getAnnotations().equals(addedOperation.getAnnotations()) &&
								((removedOperation.hasEmptyBody() && addedOperation.hasEmptyBody()) ||
								(removedOperation.getName().equals(addedOperation.getName()) && removedOperation.getAnnotations().stream().anyMatch(a -> !a.isMarkerAnnotation())))) {
							UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, this);
							this.addOperationBodyMapper(operationBodyMapper);
							UMLOperationDiff operationSignatureDiff = operationBodyMapper.getOperationSignatureDiff().get();
							refactorings.addAll(operationSignatureDiff.getRefactorings());
							if(!removedOperation.getName().equals(addedOperation.getName()) &&
									!(removedOperation.isConstructor() && addedOperation.isConstructor())) {
								RenameOperationRefactoring rename = new RenameOperationRefactoring(removedOperation, addedOperation);
								refactorings.add(rename);
							}
							removedOperationsToBeRemoved.add(removedOperation);
							addedOperationsToBeRemoved.add(addedOperation);
						}
					}
				}
			}
		}
		removedOperations.removeAll(removedOperationsToBeRemoved);
		addedOperations.removeAll(addedOperationsToBeRemoved);
	}

	//the code moved between the operations is already reported, i.e., from processCommandLine() to main() (checkstyle 1a2c318e)
	private static boolean codeMovedBetween(UMLOperationBodyMapper source, UMLOperationBodyMapper target, List<UMLOperationBodyMapper> moveCodeMappers) {
		for(UMLOperationBodyMapper moveCodeMapper : moveCodeMappers) {
			if(moveCodeMapper.getContainer1() == source.getContainer1() && moveCodeMapper.getContainer2() == target.getContainer2()) {
				return true;
			}
		}
		return false;
	}

	//a statement of the caller calling the operation is not mapped
	private boolean removedCall(UMLOperationBodyMapper called, UMLOperationBodyMapper caller) {
		for(AbstractCodeFragment leaf : caller.getNonMappedLeavesT1()) {
			for(AbstractCall call : leaf.getMethodInvocations()) {
				if(call.matchesOperation(called.getContainer1(), caller.getContainer1(), this, modelDiff)) {
					return true;
				}
			}
		}
		return false;
	}

	//a statement removed from the caller and added to the called operation, which is not trivial, i.e., return; return null; break; continue; int i; or throw e;
	private static final java.util.regex.Pattern RETURN_WITHOUT_VALUE_OR_LITERAL = java.util.regex.Pattern.compile("return\\s*(null|nullptr|NULL|None|true|false|-?[0-9.]+[a-zA-Z]*|\"[^\"]*\"|'[^']*')?\\s*;?");

	private static boolean movedStatement(AbstractCodeMapping mapping, UMLOperationBodyMapper caller, UMLOperationBodyMapper called) {
		AbstractCodeFragment fragment1 = mapping.getFragment1();
		AbstractCodeFragment fragment2 = mapping.getFragment2();
		boolean removed = caller.getNonMappedLeavesT1().contains(fragment1) || caller.getNonMappedInnerNodesT1().contains(fragment1);
		boolean added = called.getNonMappedLeavesT2().contains(fragment2) || called.getNonMappedInnerNodesT2().contains(fragment2);
		if(!removed || !added) {
			return false;
		}
		CodeElementType type = fragment1.getLocationInfo().getCodeElementType();
		if(type == CodeElementType.BLOCK || type == CodeElementType.BREAK_STATEMENT || type == CodeElementType.CONTINUE_STATEMENT || type == CodeElementType.THROW_STATEMENT) {
			return false;
		}
		if(type == CodeElementType.RETURN_STATEMENT && RETURN_WITHOUT_VALUE_OR_LITERAL.matcher(fragment1.getString().strip()).matches()) {
			return false;
		}
		List<VariableDeclaration> declarations = fragment1.getVariableDeclarations();
		if(declarations.size() > 0 && declarations.stream().allMatch(declaration -> declaration.getInitializer() == null)) {
			return false;
		}
		return true;
	}

	//the added operation is called, directly or through other added operations, by an added variant of the operation in a sibling preprocessor branch
	private boolean calledByAddedVariant(UMLOperation addedOperation, UMLOperation operation) {
		List<UMLOperation> reached = new ArrayList<>();
		for(UMLOperation variant : addedOperations) {
			if(variant != addedOperation && variant.getName().equals(operation.getName()) && operation.inSiblingPreprocessorBranch(variant)) {
				reached.add(variant);
			}
		}
		for(int i = 0; i < reached.size(); i++) {
			UMLOperation caller = reached.get(i);
			if(containCallToOperation(addedOperation, caller)) {
				return true;
			}
			for(UMLOperation called : addedOperations) {
				if(!reached.contains(called) && containCallToOperation(called, caller)) {
					reached.add(called);
				}
			}
		}
		return false;
	}

	//the destructor of a class, i.e., ~DIBSection() declared in the class or DIBSection::~DIBSection() defined outside it
	private static boolean isDestructor(UMLOperation operation) {
		String name = operation.getName();
		int index = name.lastIndexOf("::");
		return (index != -1 ? name.substring(index + 2) : name).startsWith("~");
	}

	//the added operation is the extracted operation of an Extract Method refactoring, which explains its statements
	private boolean extractedOperation(UMLOperation addedOperation) {
		for(Refactoring r : refactorings) {
			if(r instanceof ExtractOperationRefactoring extract && extract.getExtractedOperation() == addedOperation) {
				return true;
			}
		}
		return false;
	}

	//a statement removed from the operation and found in the added operation, either unchanged or with expressions replaced by the parameters of the added operation,
	//i.e., tsk->stack replaced by rh in __free_pages(virt_to_page(rh), THREAD_SIZE_ORDER); of thread_stack_free_rcu(struct rcu_head *rh)
	private static boolean movedStatementToAddedOperation(AbstractCodeMapping mapping, UMLOperationBodyMapper source, UMLOperation addedOperation) {
		AbstractCodeFragment fragment1 = mapping.getFragment1();
		if(!source.getNonMappedLeavesT1().contains(fragment1) && !source.getNonMappedInnerNodesT1().contains(fragment1)) {
			return false;
		}
		CodeElementType type = fragment1.getLocationInfo().getCodeElementType();
		if(type == CodeElementType.BLOCK || type == CodeElementType.BREAK_STATEMENT || type == CodeElementType.CONTINUE_STATEMENT || type == CodeElementType.THROW_STATEMENT) {
			return false;
		}
		if(type == CodeElementType.RETURN_STATEMENT && RETURN_WITHOUT_VALUE_OR_LITERAL.matcher(fragment1.getString().strip()).matches()) {
			return false;
		}
		List<VariableDeclaration> declarations = fragment1.getVariableDeclarations();
		if(declarations.size() > 0 && declarations.stream().allMatch(declaration -> declaration.getInitializer() == null)) {
			return false;
		}
		if(mapping.isExact()) {
			return true;
		}
		List<String> parameterNames = addedOperation.getParameterNameList();
		return !mapping.getReplacements().isEmpty() && mapping.getReplacements().stream().allMatch(replacement -> parameterNames.contains(replacedPart(replacement)));
	}

	//the part of the replacement after the change, without the code it shares with the part before, i.e., rh in virt_to_page(tsk->stack) -> virt_to_page(rh)
	private static String replacedPart(Replacement replacement) {
		String before = replacement.getBefore();
		String after = replacement.getAfter();
		int prefix = 0;
		while(prefix < before.length() && prefix < after.length() && before.charAt(prefix) == after.charAt(prefix)) {
			prefix++;
		}
		int suffix = 0;
		while(suffix < before.length() - prefix && suffix < after.length() - prefix && before.charAt(before.length() - 1 - suffix) == after.charAt(after.length() - 1 - suffix)) {
			suffix++;
		}
		return after.substring(prefix, after.length() - suffix);
	}

	//the variants of a C/C++ function in sibling preprocessor branches have the same signature, so a removed variant is paired only with the added variant
	//in the closest branches, i.e., free_thread_stack() of #if A[0] with the one of #if A[0] > #ifdef B[0], not with the ones of #ifdef B[1] or #if A[1]
	private static boolean closerPreprocessorVariantExists(UMLOperation removedOperation, UMLOperation addedOperation, List<UMLOperation> removedOperations, List<UMLOperation> addedOperations) {
		return PreprocessorBranch.closerVariantExists(removedOperation, addedOperation, removedOperations, addedOperations,
				UMLOperation::getEnclosingPreprocessorBranch, UMLClassBaseDiff::sameSignatureIgnoringBranch);
	}

	private static boolean sameSignatureIgnoringBranch(UMLOperation operation1, UMLOperation operation2) {
		return operation1.getName().equals(operation2.getName()) && operation1.getParameterTypeList().equals(operation2.getParameterTypeList());
	}

	//the methods renamed with an identical body while another method takes their old name or they take the name of another method, which pairing by signature misses,
	//i.e., the tests renumbered by one after the second of two test_to_string4 is renamed to test_to_string5, test_to_string5 to test_to_string6, ... (dit cb2f63f0);
	//a body counts only when no other method of either class has it, since methods sharing a body cannot be told apart, and when it has more than two statements
	private Map<UMLOperation, UMLOperation> operationsRenamedWithIdenticalBody() {
		Map<UMLOperation, UMLOperation> renamed = new LinkedHashMap<UMLOperation, UMLOperation>();
		Map<Integer, List<UMLOperation>> originalOperationsByBody = operationsByBodyHashCode(originalClass.getOperations());
		Map<Integer, List<UMLOperation>> nextOperationsByBody = operationsByBodyHashCode(nextClass.getOperations());
		for(Map.Entry<Integer, List<UMLOperation>> entry : originalOperationsByBody.entrySet()) {
			List<UMLOperation> nextOperations = nextOperationsByBody.get(entry.getKey());
			if(entry.getValue().size() == 1 && nextOperations != null && nextOperations.size() == 1) {
				UMLOperation originalOperation = entry.getValue().get(0);
				UMLOperation nextOperation = nextOperations.get(0);
				if(!originalOperation.getName().equals(nextOperation.getName()) && !originalOperation.isConstructor() && !nextOperation.isConstructor() &&
						(nextClass.getOperations().contains(originalOperation) || originalClass.getOperations().contains(nextOperation))) {
					List<String> originalStatements = originalOperation.stringRepresentation();
					if(originalStatements.size() > 2 && originalStatements.equals(nextOperation.stringRepresentation()) &&
							!callsBetweenSameSignatureOperations(originalOperation, nextOperation)) {
						renamed.put(originalOperation, nextOperation);
					}
				}
			}
		}
		//a renamed method displaces the methods with the same signature, which must be renamed too, as in a chain of renumbered tests,
		//i.e., getFlushedLSN() is not renamed to log(OWALRecord) when the old log(OWALRecord) is not renamed (orientdb f50f234b, a coincidentally identical stub body)
		boolean changed = true;
		while(changed) {
			changed = false;
			Set<UMLOperation> renamedOriginalOperations = Collections.newSetFromMap(new IdentityHashMap<>());
			renamedOriginalOperations.addAll(renamed.keySet());
			Set<UMLOperation> renamedNextOperations = Collections.newSetFromMap(new IdentityHashMap<>());
			renamedNextOperations.addAll(renamed.values());
			for(Iterator<Map.Entry<UMLOperation, UMLOperation>> iterator = renamed.entrySet().iterator(); iterator.hasNext();) {
				Map.Entry<UMLOperation, UMLOperation> entry = iterator.next();
				if(!displacedOperationsRenamed(entry.getValue(), originalClass.getOperations(), renamedOriginalOperations, nextClass.getOperations(), renamedNextOperations) ||
						!displacedOperationsRenamed(entry.getKey(), nextClass.getOperations(), renamedNextOperations, originalClass.getOperations(), renamedOriginalOperations)) {
					iterator.remove();
					changed = true;
				}
			}
		}
		return renamed;
	}

	//the operations with the signature of the given operation on the other side are renamed, or a duplicate of the given operation on its own side is left to pair with them,
	//i.e., the first of two test_to_string4 in the old file pairs with the new test_to_string4 when the second is renamed to test_to_string5
	private static boolean displacedOperationsRenamed(UMLOperation operation, List<UMLOperation> otherOperations, Set<UMLOperation> renamedOtherOperations,
			List<UMLOperation> ownOperations, Set<UMLOperation> renamedOwnOperations) {
		boolean displaced = false;
		for(UMLOperation otherOperation : otherOperations) {
			if(otherOperation.equals(operation) && !renamedOtherOperations.contains(otherOperation)) {
				displaced = true;
				break;
			}
		}
		if(!displaced) {
			return true;
		}
		for(UMLOperation ownOperation : ownOperations) {
			if(ownOperation != operation && ownOperation.equals(operation) && !renamedOwnOperations.contains(ownOperation)) {
				return true;
			}
		}
		return false;
	}

	//the body moved to a method that the method keeping the old name now calls is extracted, not renamed, i.e., close() { clear(); } with the old body of close() in clear(),
	//and the body of a method that the method with its new name called before is inlined, i.e., runSketch() calling runSketchEDT() before and having its body after
	private boolean callsBetweenSameSignatureOperations(UMLOperation originalOperation, UMLOperation nextOperation) {
		for(UMLOperation operation : nextClass.getOperations()) {
			if(operation.equals(originalOperation) && containCallToOperation(nextOperation, operation)) {
				return true;
			}
		}
		for(UMLOperation operation : originalClass.getOperations()) {
			if(operation.equals(nextOperation) && containCallToOperation(originalOperation, operation)) {
				return true;
			}
		}
		return false;
	}

	private static Map<Integer, List<UMLOperation>> operationsByBodyHashCode(List<UMLOperation> operations) {
		Map<Integer, List<UMLOperation>> map = new LinkedHashMap<Integer, List<UMLOperation>>();
		for(UMLOperation operation : operations) {
			if(operation.getBody() != null) {
				map.computeIfAbsent(operation.getBodyHashCode(), k -> new ArrayList<UMLOperation>()).add(operation);
			}
		}
		return map;
	}

	//all the methods with the signature of the given method on the other side are paired with renamed methods
	private static boolean partnersRenamedWithIdenticalBody(UMLOperation operation, List<UMLOperation> otherOperations, Set<UMLOperation> renamedOtherOperations) {
		boolean partnerFound = false;
		for(UMLOperation otherOperation : otherOperations) {
			if(otherOperation.equals(operation)) {
				if(!renamedOtherOperations.contains(otherOperation)) {
					return false;
				}
				partnerFound = true;
			}
		}
		return partnerFound;
	}

	private boolean removedOrAddedOperationWithIdenticalBody(UMLOperation originalOperation, UMLOperation nextOperation, List<UMLOperation> removedOperationsToBeRemoved, List<UMLOperation> addedOperationsToBeRemoved) throws RefactoringMinerTimedOutException {
		List<String> nextOperationStringRepresentation = nextOperation.stringRepresentation();
		List<String> originalOperationStringRepresentation = originalOperation.stringRepresentation();
		//the operations with the same name are kept when all their statements correspond with different literals at most,
		//i.e., generated accessors whose bit masks shift after a field is inserted, return (_has_bits_[0] & 0x04u) != 0; -> return (_has_bits_[0] & 0x08u) != 0;
		Boolean sameNameOperationsCompletelyMapped = null;
		if(!nextOperationStringRepresentation.equals(originalOperationStringRepresentation) && nextOperationStringRepresentation.size() > 2) {
			for(UMLOperation removedOperation : removedOperations) {
				if(removedOperation.stringRepresentation().equals(nextOperationStringRepresentation) && !containCallToOperation(removedOperation, originalOperation)) {
					if(sameNameOperationsCompletelyMapped == null) {
						sameNameOperationsCompletelyMapped = differOnlyInLiterals(originalOperation, nextOperation);
					}
					if(sameNameOperationsCompletelyMapped) {
						break;
					}
					UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, nextOperation, this);
					List<AbstractCodeMapping> exactMatchListWithoutMatchesInNestedContainers = operationBodyMapper.getExactMatchesWithoutMatchesInNestedContainers();
					int exactMatchesWithoutMatchesInNestedContainers = exactMatchListWithoutMatchesInNestedContainers.size();
					boolean skip = operationBodyMapper.getMappings().size() == 1 && exactMatchesWithoutMatchesInNestedContainers == 1 && exactMatchListWithoutMatchesInNestedContainers.get(0).getFragment1().throwsNewException();
					if(!skip) {
						this.addOperationBodyMapper(operationBodyMapper);
						if(!removedOperation.getName().equals(nextOperation.getName()) &&
								!(removedOperation.isConstructor() && nextOperation.isConstructor())) {
							RenameOperationRefactoring rename = new RenameOperationRefactoring(operationBodyMapper, new HashSet<MethodInvocationReplacement>());
							refactorings.add(rename);
						}
						removedOperationsToBeRemoved.add(removedOperation);
						if(!removedOperations.contains(originalOperation)) {
							removedOperations.add(originalOperation);
						}
						return true;
					}
				}
			}
		}
		if(!originalOperationStringRepresentation.equals(nextOperationStringRepresentation) && originalOperationStringRepresentation.size() > 2) {
			for(UMLOperation addedOperation : addedOperations) {
				if(addedOperation.stringRepresentation().equals(originalOperationStringRepresentation) && !containCallToOperation(addedOperation, nextOperation)) {
					if(sameNameOperationsCompletelyMapped == null) {
						sameNameOperationsCompletelyMapped = differOnlyInLiterals(originalOperation, nextOperation);
					}
					if(sameNameOperationsCompletelyMapped) {
						break;
					}
					UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(originalOperation, addedOperation, this);
					List<AbstractCodeMapping> exactMatchListWithoutMatchesInNestedContainers = operationBodyMapper.getExactMatchesWithoutMatchesInNestedContainers();
					int exactMatchesWithoutMatchesInNestedContainers = exactMatchListWithoutMatchesInNestedContainers.size();
					boolean skip = operationBodyMapper.getMappings().size() == 1 && exactMatchesWithoutMatchesInNestedContainers == 1 && exactMatchListWithoutMatchesInNestedContainers.get(0).getFragment1().throwsNewException();
					if(!skip) {
						this.addOperationBodyMapper(operationBodyMapper);
						if(!originalOperation.getName().equals(addedOperation.getName()) &&
								!(originalOperation.isConstructor() && addedOperation.isConstructor())) {
							RenameOperationRefactoring rename = new RenameOperationRefactoring(operationBodyMapper, new HashSet<MethodInvocationReplacement>());
							refactorings.add(rename);
						}
						addedOperationsToBeRemoved.add(addedOperation);
						if(!addedOperations.contains(nextOperation)) {
							addedOperations.add(nextOperation);
						}
						return true;
					}
				}
			}
		}
		return false;
	}

	//all statements of the two operations are mapped, identical or with a different literal
	private boolean differOnlyInLiterals(UMLOperation operation1, UMLOperation operation2) throws RefactoringMinerTimedOutException {
		UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(operation1, operation2, this);
		if(mapper.getMappings().isEmpty() ||
				!mapper.getNonMappedLeavesT1().isEmpty() || !mapper.getNonMappedLeavesT2().isEmpty() ||
				!mapper.getNonMappedInnerNodesT1().isEmpty() || !mapper.getNonMappedInnerNodesT2().isEmpty()) {
			return false;
		}
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			for(Replacement replacement : mapping.getReplacements()) {
				if(!LITERAL_REPLACEMENTS.contains(replacement.getType())) {
					return false;
				}
			}
		}
		return true;
	}

	protected boolean containsMapperForOperation1(UMLOperation operation) {
		for(UMLOperationBodyMapper mapper : getOperationBodyMapperList()) {
			if(mapper.getOperation1() != null && mapper.getOperation1().equalsQualified(operation)) {
				return true;
			}
		}
		return false;
	}

	protected boolean containsMapperForOperation2(UMLOperation operation) {
		for(UMLOperationBodyMapper mapper : getOperationBodyMapperList()) {
			if(mapper.getOperation2() != null && mapper.getOperation2().equalsQualified(operation)) {
				return true;
			}
		}
		return false;
	}
}
