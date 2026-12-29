package gr.uom.java.xmi;

import gr.uom.java.xmi.annotation.source.CaseAnnotation;
import gr.uom.java.xmi.annotation.source.MethodSourceAnnotation;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.AnonymousClassDeclarationObject;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.OperationBody;
import gr.uom.java.xmi.decomposition.StatementObject;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.diff.CodeRange;
import gr.uom.java.xmi.diff.StringDistance;
import gr.uom.java.xmi.diff.UMLClassBaseDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;
import gr.uom.java.xmi.diff.UMLTypeParameterDiff;
import gr.uom.java.xmi.diff.UMLTypeParameterListDiff;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.refactoringminer.util.AstUtils;
import org.refactoringminer.util.PathFileUtils;

public class UMLOperation implements Comparable<UMLOperation>, Serializable, VariableDeclarationContainer, TypeParameterProvider {
	private LocationInfo locationInfo;
	private String name;
	private Visibility visibility;
	private boolean isAbstract;
	//a function declared in the if or else block of a conditional, i.e., if typing.TYPE_CHECKING: def f(): ... else: def f(): ...
	private UMLClass.ConditionallyCreated conditionallyCreated = UMLClass.ConditionallyCreated.NO;
	//the preprocessor branches enclosing a C/C++ function defined in more than one branch of the same conditional group, i.e., #ifdef CONFIG_X[0] > #if A[1]
	private String preprocessorBranch;
	//the branches enclosing a C/C++ function in a conditional group, variant or not, used only to pair the variants by their closest branches,
	//i.e., f() of #ifdef X[1] with f() of #ifdef X[1] when f() of #ifdef X[0] is renamed and f() is no longer a variant
	private String enclosingPreprocessorBranch;
	private List<UMLParameter> parameters;
	private String className;
	private boolean isConstructor;
	private boolean isFinal;
	private boolean isStatic;
	private boolean isNative;
	private boolean isSynchronized;
	private boolean isDefault;
	private boolean isStrictfp;
	private boolean isInline;
	private boolean isConst;
	private boolean hasDefaultClause;
	private boolean hasDeleteClause;
	private boolean isPureVirtual;
	private boolean isExplicit;
	private Optional<UMLAnonymousClass> anonymousClassContainer;
	private OperationBody operationBody;
	private AbstractExpression defaultExpression;
	private List<UMLAnonymousClass> anonymousClassList;
	private List<UMLTypeParameter> typeParameters;
	private List<UMLType> thrownExceptionTypes;
	private UMLType receiverTypeReference;
	private UMLJavadoc javadoc;
	private Optional<UMLAttribute> propertyAccessor;
	private List<UMLAnnotation> annotations;
	private List<UMLModifier> modifiers;
	private List<UMLComment> comments;
	private volatile Map<String, Set<VariableDeclaration>> variableDeclarationMap;
	private String actualSignature;
	private List<UMLOperation> nestedOperations;
	private List<UMLImport> nestedImports;
	private List<UMLClass> nestedClasses;
	//the type aliases declared in the body, i.e., type Step = (node: Node) => void declared in a TypeScript function
	private List<UMLTypeAlias> typeAliases = List.of();
	private final Constants LANG;
	private boolean importsTestCase;
	private Optional<UMLType> receiver;
	private Optional<AbstractExpression> trailingReturnType;

	public UMLOperation(String name, LocationInfo locationInfo, String className) {
		this.locationInfo = locationInfo;
        this.name = name;
        this.className = className;
        this.parameters = new ArrayList<UMLParameter>();
        this.anonymousClassList = new ArrayList<UMLAnonymousClass>();
        this.typeParameters = new ArrayList<UMLTypeParameter>();
        this.thrownExceptionTypes = new ArrayList<UMLType>();
        this.annotations = new ArrayList<UMLAnnotation>();
        this.modifiers = new ArrayList<UMLModifier>();
        this.comments = new ArrayList<UMLComment>();
        this.nestedOperations = new ArrayList<UMLOperation>();
        this.nestedImports = new ArrayList<UMLImport>();
        this.nestedClasses = new ArrayList<UMLClass>();
        this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
        this.propertyAccessor = Optional.empty();
        this.receiver = Optional.empty();
        this.trailingReturnType = Optional.empty();
        this.anonymousClassContainer = Optional.empty();
    }

	public boolean isVoid() {
		UMLParameter returnParameter = getReturnParameter();
		if (Objects.isNull(returnParameter)) {
			return false;
		}
		return returnParameter.toQualifiedString().equals("void");
	}

	public boolean isForwardDeclaration() {
		return LANG.equals(Constants.CPP) && operationBody == null && !hasDefaultClause && !hasDeleteClause && !isPureVirtual;
	}

	public Constants getLANG() {
		return LANG;
	}

	public void addNestedOperation(UMLOperation operation) {
		nestedOperations.add(operation);
	}

	public List<UMLOperation> getNestedOperations() {
		return nestedOperations;
	}

	public void addNestedImport(UMLImport imp) {
		nestedImports.add(imp);
	}

	public List<UMLImport> getNestedImports() {
		return nestedImports;
	}

	public void addNestedClass(UMLClass umlClass) {
		nestedClasses.add(umlClass);
	}

	public List<UMLClass> getNestedClasses() {
		return nestedClasses;
	}

	public void addTypeAlias(UMLTypeAlias typeAlias) {
		if(typeAliases.isEmpty()) {
			typeAliases = new ArrayList<UMLTypeAlias>();
		}
		typeAliases.add(typeAlias);
	}

	public List<UMLTypeAlias> getTypeAliases() {
		return typeAliases;
	}

	public void setReceiver(UMLType type) {
		this.receiver = Optional.of(type);
	}

	public Optional<UMLType> getReceiver() {
		return receiver;
	}

	public void setTrailingReturnType(AbstractExpression type) {
		this.trailingReturnType = Optional.of(type);
	}

	public Optional<AbstractExpression> getTrailingReturnType() {
		return trailingReturnType;
	}

	private boolean equalTrailingReturnType(UMLOperation other) {
		if(this.trailingReturnType.isPresent() && other.trailingReturnType.isPresent()) {
			return this.trailingReturnType.get().getString().equals(other.trailingReturnType.get().getString());
		}
		else if(!this.trailingReturnType.isPresent() && !other.trailingReturnType.isPresent()) {
			return true;
		}
		return false;
	}

	//the variants of a C/C++ function in sibling preprocessor branches have the same signature, so a removed variant is paired only with the added variant
	//in the closest branches, i.e., free_thread_stack() of #if A[0] with the one of #if A[0] > #ifdef B[0], not with the ones of #ifdef B[1] or #if A[1]
	public static boolean closerPreprocessorVariantExists(UMLOperation removedOperation, UMLOperation addedOperation, List<UMLOperation> removedOperations, List<UMLOperation> addedOperations) {
		return PreprocessorBranch.closerVariantExists(removedOperation, addedOperation, removedOperations, addedOperations,
				UMLOperation::getEnclosingPreprocessorBranch, UMLOperation::sameSignatureIgnoringBranch,
				(operation1, operation2) -> operation1.stringRepresentation().equals(operation2.stringRepresentation()));
	}

	private static boolean sameSignatureIgnoringBranch(UMLOperation operation1, UMLOperation operation2) {
		return operation1.getName().equals(operation2.getName()) && operation1.getParameterTypeList().equals(operation2.getParameterTypeList());
	}

	//operations are the nested operations of the other version including the operation, whose variants can be closer to a nested operation of this one,
	//i.e., fn imp() with #[cfg(unix)] is not matched with fn imp() with #[cfg(windows)], when both versions have the one with #[cfg(windows)]
	public UMLOperation nestedOperationWithTheSameSignatureIgnoringChangedTypes(UMLOperation operation, List<UMLOperation> operations) {
		List<UMLOperation> matchingOperations = new ArrayList<UMLOperation>();
		for(UMLOperation originalOperation : nestedOperations) {
			boolean matchesOperation = originalOperation.isNative() ?
				originalOperation.equalSignatureIgnoringChangedTypes(operation) :
				originalOperation.equalSignatureWithIdenticalNameIgnoringChangedTypes(operation);
			if(matchesOperation && !closerPreprocessorVariantExists(operation, originalOperation, operations, nestedOperations)) {
				//a function with only an expression has no body, i.e., fn imp(dent: &DirEntry) -> bool { is_hidden_path_only(dent.path()) }, but it is not a declaration without a body
				boolean originalOperationEmptyBody = (originalOperation.getBody() == null && originalOperation.getDefaultExpression() == null) || originalOperation.hasEmptyBody();
				boolean operationEmptyBody = (operation.getBody() == null && operation.getDefaultExpression() == null) || operation.hasEmptyBody();
				if(originalOperationEmptyBody == operationEmptyBody)
					matchingOperations.add(originalOperation);
			}
		}
		if(matchingOperations.size() == 1) {
			return matchingOperations.get(0);
		}
		else if(matchingOperations.size() > 1) {
			int minDistance = StringDistance.editDistance(matchingOperations.get(0).toString(), operation.toString());
			int minBodyDistance = bodyDistance(matchingOperations.get(0), operation);
			UMLOperation matchingOperation = matchingOperations.get(0);
			for(int i=1; i<matchingOperations.size(); i++) {
				int distance = StringDistance.editDistance(matchingOperations.get(i).toString(), operation.toString());
				int bodyDistance = bodyDistance(matchingOperations.get(i), operation);
				//the nested operations with the same signature, i.e., the functions assigned to get in get = function () {...}, are told apart by their bodies
				if(distance < minDistance || (distance == minDistance && bodyDistance < minBodyDistance)) {
					minDistance = distance;
					minBodyDistance = bodyDistance;
					matchingOperation = matchingOperations.get(i);
				}
			}
			return matchingOperation;
		}
		return null;
	}

	private static int bodyDistance(UMLOperation operation1, UMLOperation operation2) {
		if(operation1.getBody() == null || operation2.getBody() == null) {
			return 0;
		}
		//the statements are compared by their text, which does not depend on the indentation, i.e., the functions wrapped in another function
		String body1 = bodyText(operation1);
		String body2 = bodyText(operation2);
		if(body1.equals(body2)) {
			return 0;
		}
		return 1 + StringDistance.editDistance(body1, body2);
	}

	private static String bodyText(UMLOperation operation) {
		StringBuilder sb = new StringBuilder();
		for(AbstractCodeFragment leaf : operation.getBody().getCompositeStatement().getLeaves()) {
			sb.append(leaf.getString());
		}
		return sb.toString();
	}

	public String getActualSignature() {
		return actualSignature;
	}

	public void setActualSignature(String actualSignature) {
		this.actualSignature = actualSignature;
	}

	public List<UMLTypeParameter> getTypeParameters() {
		return typeParameters;
	}

	public void addTypeParameter(UMLTypeParameter typeParameter) {
		typeParameters.add(typeParameter);
	}

	public List<UMLAnnotation> getAnnotations() {
		return annotations;
	}

	public void addAnnotation(UMLAnnotation annotation) {
		annotations.add(annotation);
	}

    public List<UMLModifier> getModifiers() {
		return modifiers;
	}

    public void addModifier(UMLModifier modifier) {
    	modifiers.add(modifier);
    }

	public List<UMLType> getThrownExceptionTypes() {
		return thrownExceptionTypes;
	}

	public void addThrownExceptionType(UMLType exceptionType) {
		thrownExceptionTypes.add(exceptionType);
	}

	public LocationInfo getLocationInfo() {
		return locationInfo;
	}

	public String getName() {
		return name;
	}

	public String getElementType() {
		return "method";
	}

	public Visibility getVisibility() {
		return visibility;
	}

	public void setVisibility(Visibility visibility) {
		this.visibility = visibility;
	}

	public boolean isAbstract() {
		return isAbstract;
	}

	public UMLClass.ConditionallyCreated getConditionallyCreated() {
		return conditionallyCreated;
	}

	public void setConditionallyCreated(UMLClass.ConditionallyCreated conditionallyCreated) {
		this.conditionallyCreated = conditionallyCreated;
	}

	public String getPreprocessorBranch() {
		return preprocessorBranch;
	}

	//whether the operations are in different branches of the same conditional group, so that one cannot call the other,
	//i.e., free_thread_stack() of #ifdef CONFIG_VMAP_STACK[0] and thread_stack_delayed_free() of #ifdef CONFIG_VMAP_STACK[1]
	public boolean inSiblingPreprocessorBranch(VariableDeclarationContainer other) {
		if(preprocessorBranch == null || !(other instanceof UMLOperation operation) || operation.preprocessorBranch == null) {
			return false;
		}
		String[] branches1 = preprocessorBranch.split(" > ");
		String[] branches2 = operation.preprocessorBranch.split(" > ");
		for(int i=0; i<Math.min(branches1.length, branches2.length); i++) {
			if(!branches1[i].equals(branches2[i])) {
				String group1 = branches1[i].substring(0, branches1[i].lastIndexOf('['));
				String group2 = branches2[i].substring(0, branches2[i].lastIndexOf('['));
				return group1.equals(group2);
			}
		}
		return false;
	}

	public void setPreprocessorBranch(String preprocessorBranch) {
		this.preprocessorBranch = preprocessorBranch;
	}

	public String getEnclosingPreprocessorBranch() {
		return enclosingPreprocessorBranch != null ? enclosingPreprocessorBranch : preprocessorBranch;
	}

	public void setEnclosingPreprocessorBranch(String enclosingPreprocessorBranch) {
		this.enclosingPreprocessorBranch = enclosingPreprocessorBranch;
	}

	public void setAbstract(boolean isAbstract) {
		this.isAbstract = isAbstract;
	}

	public boolean isConstructor() {
		return isConstructor;
	}

	public void setConstructor(boolean isConstructor) {
		this.isConstructor = isConstructor;
	}

	public boolean isFinal() {
		return isFinal;
	}

	public void setFinal(boolean isFinal) {
		this.isFinal = isFinal;
	}

	public boolean isStatic() {
		return isStatic;
	}

	public void setStatic(boolean isStatic) {
		this.isStatic = isStatic;
	}

	public boolean isSynchronized() {
		return isSynchronized;
	}

	public void setSynchronized(boolean isSynchronized) {
		this.isSynchronized = isSynchronized;
	}

	public boolean isNative() {
		return isNative;
	}

	public void setNative(boolean isNative) {
		this.isNative = isNative;
	}

	public boolean isDefault() {
		return isDefault;
	}

	public void setDefault(boolean isDefault) {
		this.isDefault = isDefault;
	}

	public boolean isStrictfp() {
		return isStrictfp;
	}

	public void setStrictfp(boolean isStrictfp) {
		this.isStrictfp = isStrictfp;
	}

	public boolean isInline() {
		return isInline;
	}

	public void setInline(boolean isInline) {
		this.isInline = isInline;
	}

	public boolean isConst() {
		return isConst;
	}

	public void setConst(boolean isConst) {
		this.isConst = isConst;
	}

	public boolean hasDefaultClause() {
		return hasDefaultClause;
	}

	public void setDefaultClause(boolean defaultClause) {
		this.hasDefaultClause = defaultClause;
	}

	public boolean hasDeleteClause() {
		return hasDeleteClause;
	}

	public void setDeleteClause(boolean deleteClause) {
		this.hasDeleteClause = deleteClause;
	}

	public boolean isPureVirtual() {
		return isPureVirtual;
	}

	public void setPureVirtual(boolean isPureVirtual) {
		this.isPureVirtual = isPureVirtual;
	}

	public boolean isExplicit() {
		return isExplicit;
	}

	public void setExplicit(boolean isExplicit) {
		this.isExplicit = isExplicit;
	}

	public boolean isDeclaredInAnonymousClass() {
		return anonymousClassContainer != null && anonymousClassContainer.isPresent();
	}

	public Optional<UMLAnonymousClass> getAnonymousClassContainer() {
		return anonymousClassContainer;
	}

	public void setAnonymousClassContainer(UMLAnonymousClass anonymousClass) {
		this.anonymousClassContainer = Optional.of(anonymousClass);
	}

	public Optional<UMLAttribute> getPropertyAccessor() {
		return propertyAccessor;
	}

	public void setProperyAccessor(UMLAttribute attribute) {
		this.propertyAccessor = Optional.of(attribute);
	}

	public OperationBody getBody() {
		return operationBody;
	}

	public void setImportsTestCase(boolean importsTestCase) {
		this.importsTestCase = importsTestCase;
	}

	public AbstractExpression getDefaultExpression() {
		return defaultExpression;
	}

	public boolean hasOverrideAnnotation() {
		for(UMLAnnotation annotation : annotations) {
			if(annotation.getTypeName().equals("Override")) {
				return true;
			}
		}
		return false;
	}

	public boolean hasTestAnnotation() {
		for(UMLAnnotation annotation : annotations) {
			if(annotation.getTypeName().equals("Test") || isRustTestAttribute(annotation)) {
				return true;
			}
		}
		return false;
	}

	//a test of JUnit or TestNG, or a JUnit 4 theory, or a Rust test
	public boolean isTest() {
		for(UMLAnnotation annotation : annotations) {
			if(annotation.getTypeName().equals("Test") || annotation.getTypeName().equals("Theory") || isRustTestAttribute(annotation)) {
				return true;
			}
		}
		return false;
	}

	//#[test] of Rust, or a test attribute of a test framework or async runtime, i.e., #[tokio::test] and #[rstest]
	private boolean isRustTestAttribute(UMLAnnotation annotation) {
		String typeName = annotation.getTypeName();
		return LANG == Constants.RUST && (typeName.equals("test") || typeName.endsWith("::test") || typeName.equals("rstest") || typeName.endsWith("::rstest"));
	}

	public boolean hasParameterizedTestAnnotation() {
		for(UMLAnnotation annotation : annotations) {
			if(UMLOperation.isParameterizedTestAnnotation(annotation)) {
				return true;
			}
		}
		return false;
	}

	//false when a Java file imports no test framework (JUnit 3, 4, 5 or TestNG), so its set-up and tear-down annotations belong to another framework,
	//i.e., the @Before and @After advice of an AspectJ aspect importing org.aspectj.lang.annotation.Before (MySpringBoot 770a22e2)
	private boolean testFrameworkImported = true;

	public void setTestFrameworkImported(boolean testFrameworkImported) {
		this.testFrameworkImported = testFrameworkImported;
	}

	public boolean hasSetUpAnnotation() {
		for(UMLAnnotation annotation : annotations) {
			//JUnit 4
			if((annotation.getTypeName().equals("Before") || annotation.getTypeName().equals("BeforeClass") ||
					//JUnit 5
					annotation.getTypeName().equals("BeforeEach") || annotation.getTypeName().equals("BeforeAll") ||
					//TestNG
					annotation.getTypeName().equals("BeforeMethod") || annotation.getTypeName().equals("BeforeTest") ||
					annotation.getTypeName().equals("BeforeSuite") || annotation.getTypeName().equals("BeforeGroups")) && testFrameworkImported) {
				return true;
			}
			if(LANG.equals(Constants.PYTHON) && isPytestFixture(annotation)) {
				return true;
			}
		}
		return false;
	}

	//a function decorated as a pytest fixture, which pytest calls for the tests and fixtures having a parameter with its name
	public boolean isPytestFixture() {
		if(LANG.equals(Constants.PYTHON)) {
			for(UMLAnnotation annotation : annotations) {
				if(isPytestFixture(annotation)) {
					return true;
				}
			}
		}
		return false;
	}

	//the pytest fixture decorators, i.e., @pytest.fixture, @pytest_asyncio.fixture, or @fixture imported from pytest, which set up (and after their yield tear down) the state of the tests using them
	private static boolean isPytestFixture(UMLAnnotation annotation) {
		String typeName = annotation.getTypeName();
		return typeName.equals("pytest.fixture") || typeName.equals("pytest_asyncio.fixture") || typeName.equals("fixture");
	}

	public boolean hasTearDownAnnotation() {
		for(UMLAnnotation annotation : annotations) {
			//JUnit 4
			if((annotation.getTypeName().equals("After") || annotation.getTypeName().equals("AfterClass") ||
					//JUnit 5
					annotation.getTypeName().equals("AfterEach") || annotation.getTypeName().equals("AfterAll") ||
					//TestNG
					annotation.getTypeName().equals("AfterMethod") || annotation.getTypeName().equals("AfterTest") ||
					annotation.getTypeName().equals("AfterSuite") || annotation.getTypeName().equals("AfterGroups")) && testFrameworkImported) {
				return true;
			}
			if(LANG.equals(Constants.PYTHON) && isPytestFixture(annotation)) {
				return true;
			}
		}
		return false;
	}

	//base.evaluate() inside a loop of the operation or of an anonymous class it creates, i.e., the Statement returned by TestRule.apply
	public boolean evaluatesInLoop() {
		if(getBody() != null) {
			for(CompositeStatementObject node : getBody().getCompositeStatement().getInnerNodes()) {
				LocationInfo.CodeElementType type = node.getLocationInfo().getCodeElementType();
				if(type.equals(LocationInfo.CodeElementType.ENHANCED_FOR_STATEMENT) || type.equals(LocationInfo.CodeElementType.FOR_STATEMENT) ||
						type.equals(LocationInfo.CodeElementType.WHILE_STATEMENT) || type.equals(LocationInfo.CodeElementType.DO_STATEMENT)) {
					for(AbstractCall call : node.getAllMethodInvocations()) {
						if(call.getName().equals("evaluate") && call.arguments().isEmpty()) {
							return true;
						}
					}
				}
			}
		}
		for(UMLAnonymousClass anonymous : getAnonymousClassList()) {
			for(UMLOperation anonymousOperation : anonymous.getOperations()) {
				if(anonymousOperation.evaluatesInLoop()) {
					return true;
				}
			}
		}
		return false;
	}

	//a set-up or tear-down method is not a test, even when it is also annotated as a parameterized test, i.e., @Before setUp() -> @BeforeEach @ParameterizedTest @EnumSource setUp(CoordinateSystem3D cs)
	public boolean isLifecycleMethod() {
		return hasSetUpAnnotation() || hasTearDownAnnotation();
	}

	//a method that is not a test and already had parameters is not a test parameterized, but a helper that became a parameterized test,
	//i.e., private Any2(IEnumerable<Integer> source, Predicate1<Integer> predicate, boolean expected) renamed to @ParameterizedTest Any(source, predicate, expected)
	public boolean isHelperWithParameters() {
		return !isTest() && !getParameterNameList().isEmpty();
	}

	public boolean hasDataProviderAnnotation() {
		for(UMLAnnotation annotation : annotations) {
			if(annotation.getTypeName().equals("DataProvider")) {
				return true;
			}
		}
		return false;
	}

	public boolean hasDataPointsAnnotation() {
		for(UMLAnnotation annotation : annotations) {
			if(annotation.getTypeName().equals("DataPoints")) {
				return true;
			}
		}
		return false;
	}

	public boolean hasParametersAnnotation() {
		for(UMLAnnotation annotation : annotations) {
			if(annotation.getTypeName().equals("Parameters") || annotation.getTypeName().equals("Parameterized.Parameters")) {
				return true;
			}
		}
		return false;
	}

	//a method of a Spring MVC controller that the framework invokes before each request handler of the controller,
	//i.e., @ModelAttribute("visit") loadPetWithVisit(petId), called before initNewVisitForm(petId, model) (spring-petclinic f0bf6927)
	public boolean isInvokedBeforeRequestHandlers() {
		for(UMLAnnotation annotation : annotations) {
			if(annotation.getTypeName().equals("ModelAttribute") || annotation.getTypeName().equals("InitBinder")) {
				return true;
			}
		}
		return false;
	}

	//a request handler of a Spring MVC controller
	public boolean isRequestHandler() {
		for(UMLAnnotation annotation : annotations) {
			switch(annotation.getTypeName()) {
				case "RequestMapping", "GetMapping", "PostMapping", "PutMapping", "DeleteMapping", "PatchMapping":
					return true;
			}
		}
		return false;
	}

	public boolean hasDeprecatedAnnotation() {
		for(UMLAnnotation annotation : annotations) {
			if(annotation.getTypeName().equals("Deprecated")) {
				return true;
			}
		}
		return false;
	}

	public UMLType getReceiverTypeReference() {
		return receiverTypeReference;
	}

	public void setReceiverTypeReference(UMLType receiverTypeReference) {
		this.receiverTypeReference = receiverTypeReference;
	}

	public UMLJavadoc getJavadoc() {
		return javadoc;
	}

	public void setJavadoc(UMLJavadoc javadoc) {
		this.javadoc = javadoc;
	}

	public List<UMLComment> getComments() {
		return comments;
	}

	//the elements of the body and of the default expression, which a Rust function has with its body as the tail expression of the body
	private static <T> List<T> combine(List<T> bodyElements, List<T> expressionElements) {
		if(expressionElements == null)
			return bodyElements != null ? bodyElements : Collections.emptyList();
		if(bodyElements == null)
			return expressionElements;
		List<T> elements = new ArrayList<>(bodyElements);
		elements.addAll(expressionElements);
		return elements;
	}

	public List<AbstractCall> getAllOperationInvocations() {
		return combine(operationBody != null ? operationBody.getAllOperationInvocations() : null, defaultExpression != null ? defaultExpression.getAllOperationInvocations() : null);
	}

	public List<AbstractCall> getAllCreations() {
		return combine(operationBody != null ? operationBody.getAllCreations() : null, defaultExpression != null ? defaultExpression.getAllCreations() : null);
	}

	public List<LeafExpression> getAllStringLiterals() {
		return combine(operationBody != null ? operationBody.getAllStringLiterals() : null, defaultExpression != null ? defaultExpression.getAllStringLiterals() : null);
	}

	public boolean containsAssertion() {
		if(operationBody != null)
			return operationBody.containsAssertion();
		return false;
	}

	public List<LambdaExpressionObject> getAllLambdas() {
		return combine(operationBody != null ? operationBody.getAllLambdas() : null, defaultExpression != null ? defaultExpression.getAllLambdas() : null);
	}

	public List<CompositeStatementObject> getSynchronizedStatements() {
		if(operationBody != null)
			return operationBody.getSynchronizedStatements();
		return Collections.emptyList();
	}

	public List<String> getAllVariables() {
		return combine(operationBody != null ? operationBody.getAllVariables() : null, defaultExpression != null ? defaultExpression.getAllVariables() : null);
	}

	public Map<String, Set<VariableDeclaration>> variableDeclarationMap() {
		//build the map before publishing it, because operations are shared between mappers constructed in parallel
		Map<String, Set<VariableDeclaration>> variableDeclarationMap = this.variableDeclarationMap;
		if(variableDeclarationMap == null) {
			variableDeclarationMap = new LinkedHashMap<String, Set<VariableDeclaration>>();
			for(VariableDeclaration declaration : getAllVariableDeclarations()) {
				if(variableDeclarationMap.containsKey(declaration.getVariableName())) {
					variableDeclarationMap.get(declaration.getVariableName()).add(declaration);
				}
				else {
					Set<VariableDeclaration> variableDeclarations = new LinkedHashSet<VariableDeclaration>();
					variableDeclarations.add(declaration);
					variableDeclarationMap.put(declaration.getVariableName(), variableDeclarations);
				}
			}
			this.variableDeclarationMap = variableDeclarationMap;
		}
		return variableDeclarationMap;
	}

	public int statementCount() {
		//the default expression of a Rust function with a body is the tail expression of its body
		if(operationBody != null)
			return operationBody.statementCount() + (defaultExpression != null ? 1 : 0);
		return 0;
	}

	public void setBody(OperationBody body) {
		this.operationBody = body;
	}

	public void setDefaultExpression(AbstractExpression defaultExpression) {
		this.defaultExpression = defaultExpression;
	}

	public String getNonQualifiedClassName() {
		return className.contains(".") ? className.substring(className.lastIndexOf(".")+1, className.length()) : className;
	}

	public String getClassName() {
		return className;
	}

	public void addParameter(UMLParameter parameter) {
		this.parameters.add(parameter);
	}

	public List<UMLParameter> getParameters() {
		return parameters;
	}

	public void addAnonymousClass(UMLAnonymousClass anonymous) {
		this.anonymousClassList.add(anonymous);
	}

	public List<UMLAnonymousClass> getAnonymousClassList() {
		return anonymousClassList;
	}

	public UMLParameter getReturnParameter() {
		for(UMLParameter parameter : parameters) {
			if(parameter.getKind().equals("return"))
				return parameter;
		}
		return null;
	}

	public boolean compatibleReturnParameter(UMLOperation operation) {
		UMLParameter thisReturnParameter = this.getReturnParameter();
		UMLParameter otherReturnParameter = operation.getReturnParameter();
		if(thisReturnParameter != null && otherReturnParameter != null &&
				thisReturnParameter.getType() != null && otherReturnParameter.getType() != null)
			return thisReturnParameter.getType().compatibleTypes(otherReturnParameter.getType());
		else if(thisReturnParameter == null && otherReturnParameter == null)
			return true;
		else
			return false;
	}

	//the type parameters are equal, ignoring the ones removed or added along with the parameters having them as type,
	//i.e., push_batch<L, I>(shared: L, iter: I) -> push_batch<I>(iter: I) (tokio 6b3c90cc)
	public boolean equalTypeParametersOfCommonParameters(UMLOperation operation) {
		return this.typeParametersOfCommonParameters(operation).equals(operation.typeParametersOfCommonParameters(this));
	}

	private List<UMLTypeParameter> typeParametersOfCommonParameters(UMLOperation operation) {
		List<String> otherParameterNames = operation.getParameterNameList();
		List<UMLTypeParameter> commonTypeParameters = new ArrayList<UMLTypeParameter>();
		for(UMLTypeParameter typeParameter : typeParameters) {
			boolean typeOfChangedParameter = false;
			boolean typeOfCommonParameter = false;
			for(UMLParameter parameter : parameters) {
				if(parameter.getType().consistsOf(typeParameter.getName())) {
					if(parameter.getKind().equals("return") || otherParameterNames.contains(parameter.getName()))
						typeOfCommonParameter = true;
					else
						typeOfChangedParameter = true;
				}
			}
			boolean inBothOperations = operation.typeParameters.stream().anyMatch(other -> other.getName().equals(typeParameter.getName()));
			if(inBothOperations || typeOfCommonParameter || !typeOfChangedParameter) {
				commonTypeParameters.add(typeParameter);
			}
		}
		return commonTypeParameters;
	}

	public boolean equalReturnParameter(UMLOperation operation) {
		UMLParameter thisReturnParameter = this.getReturnParameter();
		UMLParameter otherReturnParameter = operation.getReturnParameter();
		if(this.typeParameters.size() == operation.typeParameters.size() && this.typeParameters.size() > 0 && !this.typeParameters.equals(operation.typeParameters) && thisReturnParameter != null && otherReturnParameter != null) {
			//check for consistent type parameter rename
			Map<String, String> map = new LinkedHashMap<>();
			for(int i=0; i<this.typeParameters.size(); i++) {
				map.put(this.typeParameters.get(i).toString(), operation.typeParameters.get(i).toString());
			}
			if(map.containsKey(thisReturnParameter.getType().toString()) && map.get(thisReturnParameter.getType().toString()).equals(otherReturnParameter.getType().toString())) {
				return true;
			}
		}
		if(thisReturnParameter != null && otherReturnParameter != null)
			return thisReturnParameter.equals(otherReturnParameter);
		else if(thisReturnParameter == null && otherReturnParameter == null)
			return true;
		else if(!this.LANG.equals(operation.LANG) && (thisReturnParameter == null) != (otherReturnParameter == null))
			return true; // allow missing return type when language is different, e.g., Java to Kotlin
		else
			return false;
	}

	public boolean equalReturnParameterWithPluralClassType(UMLOperation operation) {
		UMLParameter thisReturnParameter = this.getReturnParameter();
		UMLParameter otherReturnParameter = operation.getReturnParameter();
		if(thisReturnParameter != null && otherReturnParameter != null)
			return thisReturnParameter.getType().pluralClassType(otherReturnParameter.getType());
		else if(thisReturnParameter == null && otherReturnParameter == null)
			return true;
		else
			return false;
	}

	public boolean equalReturnParameterClassType(UMLOperation operation) {
		UMLParameter thisReturnParameter = this.getReturnParameter();
		UMLParameter otherReturnParameter = operation.getReturnParameter();
		if(thisReturnParameter != null && otherReturnParameter != null)
			return thisReturnParameter.getType().equalClassType(otherReturnParameter.getType());
		else if(thisReturnParameter == null && otherReturnParameter == null)
			return true;
		else
			return false;
	}

	public boolean equalQualifiedReturnParameter(UMLOperation operation) {
		UMLParameter thisReturnParameter = this.getReturnParameter();
		UMLParameter otherReturnParameter = operation.getReturnParameter();
		if(thisReturnParameter != null && otherReturnParameter != null)
			return thisReturnParameter.equalsQualified(otherReturnParameter) && thisReturnParameter.getType().unchanged(otherReturnParameter.getType());
		else if(thisReturnParameter == null && otherReturnParameter == null)
			return true;
		else
			return false;
	}

	public boolean equalSignatureForAbstractMethods(UMLOperation operation) {
		return this.getBody() == null && operation.getBody() == null && this.name.equals(operation.name) &&
				equalTypeParameters(operation) && equalReturnParameter(operation) && this.getParameterTypeList().equals(operation.getParameterTypeList());
	}

	//whether the qualified name ends with the name after its last ::, i.e., A::f and f
	private static boolean qualifiedName(String qualifiedName, String name) {
		return qualifiedName.endsWith(name) && qualifiedName.length() >= name.length() + 2 &&
				qualifiedName.startsWith("::", qualifiedName.length() - name.length() - 2) && !name.startsWith(":") && !name.contains("::");
	}

	public boolean equalSignature(UMLOperation operation) {
		//the name is compared first, since most compared operations have different names, i.e., when an operation is searched among the mappers of all classes
		boolean equalName = this.name.equals(operation.name) || qualifiedName(this.name, operation.name) || qualifiedName(operation.name, this.name);
		if(!equalName) {
			return false;
		}
		List<UMLType> thisParameterTypeList = this.getParameterTypeList();
		List<UMLType> otherParameterTypeList = operation.getParameterTypeList();
		boolean equalParameterTypes = thisParameterTypeList.equals(otherParameterTypeList);
		boolean compatibleParameterTypes = false;
		if(!equalParameterTypes) {
			if(thisParameterTypeList.size() == otherParameterTypeList.size()) {
				int compatibleTypes = 0;
				int equalTypes = 0;
				for(int i=0; i<thisParameterTypeList.size(); i++) {
					UMLType thisParameterType = thisParameterTypeList.get(i);
					UMLType otherParameterType = otherParameterTypeList.get(i);
					if((thisParameterType.getClassType().endsWith("." + otherParameterType.getClassType()) ||
							otherParameterType.getClassType().endsWith("." + thisParameterType.getClassType())) &&
							thisParameterType.getArrayDimension() == otherParameterType.getArrayDimension()) {
						compatibleTypes++;
					}
					else if(thisParameterType.equals(otherParameterType)) {
						equalTypes++;
					}
				}
				if(equalTypes + compatibleTypes == thisParameterTypeList.size()) {
					compatibleParameterTypes = true;
				}
			}
		}
		boolean equalReturnParameter = equalReturnParameter(operation);
		if(!equalReturnParameter && LANG.equals(Constants.KOTLIN)) {
			UMLParameter thisReturnParameter = this.getReturnParameter();
			UMLParameter otherReturnParameter = operation.getReturnParameter();
			if(thisReturnParameter != null && otherReturnParameter == null) {
				equalReturnParameter = true;
			}
			else if(thisReturnParameter == null && otherReturnParameter != null) {
				equalReturnParameter = true;
			}
		}
		return equalTypeParameters(operation) && (equalParameterTypes || compatibleParameterTypes) && equalReturnParameter;
	}

	public boolean equalSignatureRelaxedReturnType(UMLOperation operation) {
		boolean equalParameterTypes = this.getParameterTypeList().equals(operation.getParameterTypeList());
		boolean compatibleParameterTypes = false;
		if(!equalParameterTypes) {
			List<UMLType> thisParameterTypeList = this.getParameterTypeList();
			List<UMLType> otherParameterTypeList = operation.getParameterTypeList();
			if(thisParameterTypeList.size() == otherParameterTypeList.size()) {
				int compatibleTypes = 0;
				int equalTypes = 0;
				for(int i=0; i<thisParameterTypeList.size(); i++) {
					UMLType thisParameterType = thisParameterTypeList.get(i);
					UMLType otherParameterType = otherParameterTypeList.get(i);
					if((thisParameterType.getClassType().endsWith("." + otherParameterType.getClassType()) ||
							otherParameterType.getClassType().endsWith("." + thisParameterType.getClassType())) &&
							thisParameterType.getArrayDimension() == otherParameterType.getArrayDimension()) {
						compatibleTypes++;
					}
					else if(thisParameterType.equals(otherParameterType)) {
						equalTypes++;
					}
				}
				if(equalTypes + compatibleTypes == thisParameterTypeList.size()) {
					compatibleParameterTypes = true;
				}
			}
		}
		return this.name.equals(operation.name) && equalTypeParameters(operation) && (equalParameterTypes || compatibleParameterTypes) &&
				(equalReturnParameterClassType(operation) || compatibleReturnParameter(operation));
	}

	public boolean equalSignatureIgnoringOperationName(UMLOperation operation) {
		return this.visibility.equals(operation.visibility) &&
				this.isAbstract == operation.isAbstract &&
				this.isConst == operation.isConst &&
				this.isExplicit == operation.isExplicit &&
				this.equalTrailingReturnType(operation) &&
				this.isForwardDeclaration() == operation.isForwardDeclaration() &&
				this.isFinal == operation.isFinal &&
				this.isStatic == operation.isStatic &&
				this.parameters.equals(operation.parameters) &&
				equalTypeParameters(operation);
	}

	public boolean equalSignatureIgnoringChangedTypes(UMLOperation operation) {
		if(!(this.isConstructor && operation.isConstructor || equivalentName(operation)))
			return false;
		if(this.isAbstract != operation.isAbstract)
			return false;
		if(this.isConst != operation.isConst)
			return false;
		if(this.isExplicit != operation.isExplicit)
			return false;
		if(!this.equalTrailingReturnType(operation))
			return false;
		if(this.isForwardDeclaration() != operation.isForwardDeclaration())
			return false;
		/*if(this.isStatic != operation.isStatic)
			return false;
		if(this.isFinal != operation.isFinal)
			return false;*/
		if(this.getReturnParameter() == null && operation.getReturnParameter() != null && this.getParametersWithoutReturnType().size() == operation.getParametersWithoutReturnType().size()) {
			int i=0;
			for(UMLParameter thisParameter : this.getParametersWithoutReturnType()) {
				UMLParameter otherParameter = operation.getParametersWithoutReturnType().get(i);
				if(!thisParameter.equals(otherParameter) && !thisParameter.equalsExcludingType(otherParameter))
					return false;
				i++;
			}
			return true;
		}
		else if(this.getReturnParameter() != null && operation.getReturnParameter() == null && this.getParametersWithoutReturnType().size() == operation.getParametersWithoutReturnType().size()) {
			int i=0;
			for(UMLParameter thisParameter : this.getParametersWithoutReturnType()) {
				UMLParameter otherParameter = operation.getParametersWithoutReturnType().get(i);
				if(!thisParameter.equals(otherParameter) && !thisParameter.equalsExcludingType(otherParameter))
					return false;
				i++;
			}
			return true;
		}
		else {
			if(this.parameters.size() != operation.parameters.size())
				return false;
		}
		if(!equalTypeParametersIgnoringChangedBounds(operation))
			return false;
		int i=0;
		for(UMLParameter thisParameter : this.parameters) {
			UMLParameter otherParameter = operation.parameters.get(i);
			if(!thisParameter.equals(otherParameter) && !thisParameter.equalsExcludingType(otherParameter))
				return false;
			i++;
		}
		return true;
	}

	public boolean equalSignatureWithIdenticalNameIgnoringChangedTypes(UMLOperation operation) {
		if(!(this.isConstructor && operation.isConstructor || this.name.equals(operation.name)))
			return false;
		if(this.isAbstract != operation.isAbstract)
			return false;
		if(this.isConst != operation.isConst)
			return false;
		if(this.isExplicit != operation.isExplicit)
			return false;
		if(!this.equalTrailingReturnType(operation))
			return false;
		if(this.isForwardDeclaration() != operation.isForwardDeclaration())
			return false;
		/*if(this.isStatic != operation.isStatic)
			return false;
		if(this.isFinal != operation.isFinal)
			return false;*/
		if(this.getReturnParameter() == null && operation.getReturnParameter() != null && this.getParametersWithoutReturnType().size() == operation.getParametersWithoutReturnType().size()) {
			int i=0;
			for(UMLParameter thisParameter : this.getParametersWithoutReturnType()) {
				UMLParameter otherParameter = operation.getParametersWithoutReturnType().get(i);
				if(!thisParameter.equals(otherParameter) && !thisParameter.equalsExcludingType(otherParameter))
					return false;
				i++;
			}
			return true;
		}
		else if(this.getReturnParameter() != null && operation.getReturnParameter() == null && this.getParametersWithoutReturnType().size() == operation.getParametersWithoutReturnType().size()) {
			int i=0;
			for(UMLParameter thisParameter : this.getParametersWithoutReturnType()) {
				UMLParameter otherParameter = operation.getParametersWithoutReturnType().get(i);
				if(!thisParameter.equals(otherParameter) && !thisParameter.equalsExcludingType(otherParameter))
					return false;
				i++;
			}
			return true;
		}
		else {
			if(this.parameters.size() != operation.parameters.size())
				return false;
		}
		if(!equalTypeParametersIgnoringChangedBounds(operation))
			return false;
		int i=0;
		for(UMLParameter thisParameter : this.parameters) {
			UMLParameter otherParameter = operation.parameters.get(i);
			if(!thisParameter.equals(otherParameter) && !thisParameter.equalsExcludingType(otherParameter))
				return false;
			i++;
		}
		return true;
	}

	public boolean equalSignatureWithIdenticalNameIgnoringChangedTypesToFromObject(UMLOperation operation) {
		if(!(this.isConstructor && operation.isConstructor || this.name.equals(operation.name)))
			return false;
		if(this.isAbstract != operation.isAbstract)
			return false;
		if(this.isConst != operation.isConst)
			return false;
		if(this.isExplicit != operation.isExplicit)
			return false;
		if(!this.equalTrailingReturnType(operation))
			return false;
		if(this.isForwardDeclaration() != operation.isForwardDeclaration())
			return false;
		/*if(this.isStatic != operation.isStatic)
			return false;
		if(this.isFinal != operation.isFinal)
			return false;*/
		if(this.parameters.size() != operation.parameters.size())
			return false;
		if(!equalTypeParameters(operation))
			return false;
		int i=0;
		for(UMLParameter thisParameter : this.parameters) {
			UMLParameter otherParameter = operation.parameters.get(i);
			if(!thisParameter.equals(otherParameter) && !thisParameter.equalsExcludingType(otherParameter))
				return false;
			if(thisParameter.getName().equals(otherParameter.getName()) && !thisParameter.getType().equals(otherParameter.getType()) &&
					!(thisParameter.getType().getClassType().equals("Object") || otherParameter.getType().getClassType().equals("Object")))
				return false;
			i++;
		}
		return true;
	}

	private boolean equivalentName(UMLOperation operation) {
		return this.name.equals(operation.name) || equivalentNames(this, operation) || equivalentNames(operation, this);
	}

	private static boolean equivalentNames(UMLOperation operation1, UMLOperation operation2) {
		boolean equalReturn = operation1.equalReturnParameter(operation2) && operation1.getParametersWithoutReturnType().size() > 0 && operation2.getParametersWithoutReturnType().size() > 0;
		if(operation1.name.startsWith(operation2.name) && !operation2.name.equals("get") && !operation2.name.equals("set") && !operation2.name.equals("print")) {
			String suffix1 = operation1.name.substring(operation2.name.length(), operation1.name.length());
			String className2 = operation2.className.contains(".") ? operation2.className.substring(operation2.className.lastIndexOf(".")+1, operation2.className.length()) : operation2.className;
			return operation2.name.length() > operation1.name.length() - operation2.name.length() || equalReturn || className2.contains(suffix1);
		}
		return false;
	}

	public List<UMLParameter> getParametersWithoutReturnType() {
		List<UMLParameter> params = new ArrayList<UMLParameter>();
		for(UMLParameter parameter : parameters) {
			if(!parameter.getKind().equals("return"))
				params.add(parameter);
		}
		return params;
	}

	//the parameters following the given number of arguments have default values, i.e., fun start(port: Int = 0) called as start()
	public boolean hasDefaultParameterValuesAfter(int numberOfArguments) {
		List<UMLParameter> params = getParametersWithoutReturnType();
		if(params.size() <= numberOfArguments) {
			return false;
		}
		for(int i=numberOfArguments; i<params.size(); i++) {
			VariableDeclaration declaration = params.get(i).getVariableDeclaration();
			if(declaration == null || declaration.getInitializer() == null) {
				return false;
			}
		}
		return true;
	}

	public List<UMLParameter> getParameterizedTypesInSignature() {
		List<UMLParameter> params = new ArrayList<UMLParameter>();
		for(UMLParameter parameter : parameters) {
			if(parameter.getType().isParameterized()) {
				params.add(parameter);
			}
			for(UMLTypeParameter typeParameter : this.typeParameters) {
				if(typeParameter.toString().equals(parameter.getType().toString())) {
					params.add(parameter);
					break;
				}
			}
		}
		return params;
	}

	public List<UMLType> getParameterTypeList() {
		List<UMLType> parameterTypeList = new ArrayList<UMLType>();
		for(UMLParameter parameter : parameters) {
			if(!parameter.getKind().equals("return"))
				parameterTypeList.add(parameter.getType());
		}
		return parameterTypeList;
	}

	//the kinds of the parameters, i.e., C# Foo(int x) and Foo(ref int x) are different overloads
	public List<String> getParameterKindList() {
		List<String> parameterKindList = new ArrayList<String>();
		for(UMLParameter parameter : parameters) {
			if(!parameter.getKind().equals("return"))
				parameterKindList.add(parameter.getKind());
		}
		return parameterKindList;
	}

	public List<String> getParameterNameList() {
		List<String> parameterNameList = new ArrayList<String>();
		for(UMLParameter parameter : parameters) {
			if(!parameter.getKind().equals("return"))
				parameterNameList.add(parameter.getName());
		}
		return parameterNameList;
	}

	public List<VariableDeclaration> getParameterDeclarationList() {
		List<VariableDeclaration> parameterDeclarationList = new ArrayList<VariableDeclaration>();
		for(UMLParameter parameter : parameters) {
			if(!parameter.getKind().equals("return"))
				parameterDeclarationList.add(parameter.getVariableDeclaration());
		}
		return parameterDeclarationList;
	}

	public int getNumberOfNonVarargsParameters() {
		int counter = 0;
		for(UMLParameter parameter : parameters) {
			if(!parameter.getKind().equals("return") && !parameter.isVarargs()) {
				counter++;
			}
		}
		return counter;
	}

	public boolean hasVarargsParameter() {
		for(UMLParameter parameter : parameters) {
			if(!parameter.getKind().equals("return") && parameter.isVarargs()) {
				return true;
			}
		}
		return false;
	}

	public AbstractCall singleStatementCallingMethod() {
		if(getBody() != null) {
			List<AbstractStatement> statements = getBody().getCompositeStatement().getStatements();
			if(statements.size() == 1 && statements.get(0) instanceof StatementObject) {
				StatementObject statement = (StatementObject)statements.get(0);
				return statement.invocationCoveringEntireFragment();
			}
		}
		return null;
	}

	public StatementObject singleReturnStatement() {
		if(getBody() != null) {
			List<AbstractStatement> statements = getBody().getCompositeStatement().getStatements();
			if(statements.size() == 1 && statements.get(0) instanceof StatementObject) {
				StatementObject statement = (StatementObject)statements.get(0);
				if(statement.getString().startsWith(LANG.RETURN_SPACE)) {
					return statement;
				}
			}
		}
		return null;
	}

	public StatementObject singleThrowStatement() {
		if(getBody() != null) {
			List<AbstractStatement> statements = getBody().getCompositeStatement().getStatements();
			if(statements.size() == 1 && statements.get(0) instanceof StatementObject) {
				StatementObject statement = (StatementObject)statements.get(0);
				if(statement.getString().startsWith(LANG.THROW_SPACE)) {
					return statement;
				}
			}
		}
		return null;
	}

	public AbstractCall isDelegate() {
		if(getBody() != null) {
			List<AbstractStatement> statements = getBody().getCompositeStatement().getStatements();
			if(statements.size() == 1 && statements.get(0) instanceof StatementObject) {
				StatementObject statement = (StatementObject)statements.get(0);
				for(AbstractCall operationInvocation : statement.getMethodInvocations()) {
					if(operationInvocation.matchesOperation(this, this, null, null) ||
							(operationInvocation.getName().equals(this.getName()) && (operationInvocation.getExpression() == null || operationInvocation.getExpression().endsWith(LANG.THIS)))) {
						return operationInvocation;
					}
				}
			}
		}
		return null;
	}

	public AbstractCall isDelegateToAnotherClass(UMLModelDiff modelDiff) {
		if(getBody() != null && modelDiff != null) {
			List<AbstractStatement> statements = getBody().getCompositeStatement().getStatements();
			if(statements.size() == 1 && statements.get(0) instanceof StatementObject) {
				StatementObject statement = (StatementObject)statements.get(0);
				for(AbstractCall operationInvocation : statement.getMethodInvocations()) {
					if(operationInvocation.getExpression() != null) {
						UMLClassBaseDiff classDiff = modelDiff.getUMLClassDiff(this.getClassName());
						if(classDiff != null) {
							for(UMLImport imp : classDiff.getNextClass().getImportedTypes()) {
								if(imp.getName().endsWith(operationInvocation.getExpression())) {
									return operationInvocation;
								}
							}
						}
					}
				}
			}
		}
		return null;
	}

	public boolean isGetter() {
		if(getBody() != null) {
			List<AbstractStatement> statements = getBody().getCompositeStatement().getStatements();
			List<UMLParameter> parameters = getParametersWithoutReturnType();
			if(statements.size() == 1 && statements.get(0) instanceof StatementObject) {
				StatementObject statement = (StatementObject)statements.get(0);
				if(statement.getString().startsWith(LANG.RETURN_SPACE)) {
					boolean parameterUsed = false;
					for(UMLParameter parameter : parameters) {
						for(LeafExpression variableExpression : statement.getVariables()) {
							if(variableExpression.getString().equals(parameter.getName())) {
								parameterUsed = true;
								break;
							}
						}
					}
					for(LeafExpression variableExpression : statement.getVariables()) {
						String variable = variableExpression.getString();
						if(statement.getString().equals(LANG.RETURN_SPACE + variable + LANG.STATEMENT_TERMINATION) && (parameters.size() == 0 || !parameterUsed)) {
							return true;
						}
						else if(statement.getString().equals(LANG.RETURN_SPACE + variable + ".keySet()" + LANG.STATEMENT_TERMINATION) && (parameters.size() == 0 || !parameterUsed)) {
							return true;
						}
						else if(statement.getString().equals(LANG.RETURN_SPACE + variable + ".values()" + LANG.STATEMENT_TERMINATION) && (parameters.size() == 0 || !parameterUsed)) {
							return true;
						}
					}
					UMLParameter returnParameter = getReturnParameter();
					if((name.startsWith("is") || name.startsWith("has")) && (parameters.size() == 0 || !parameterUsed) &&
							returnParameter != null && returnParameter.getType().getClassType().equals("boolean")) {
						return true;
					}
					if(parameterUsed && statement.getString().equals(LANG.RETURN_SPACE + parameters.get(0).getName() + LANG.STATEMENT_TERMINATION)) {
						return true;
					}
					if(statement.getString().equals(LANG.RETURN_NULL)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public boolean isSetter() {
		List<String> parameterNames = getParameterNameList();
		if(getBody() != null && parameterNames.size() == 1) {
			List<AbstractStatement> statements = getBody().getCompositeStatement().getStatements();
			if(statements.size() == 1 && statements.get(0) instanceof StatementObject) {
				StatementObject statement = (StatementObject)statements.get(0);
				for(LeafExpression variableExpression : statement.getVariables()) {
					String variable = variableExpression.getString();
					if(statement.getString().equals(variable + LANG.ASSIGNMENT + parameterNames.get(0) + LANG.STATEMENT_TERMINATION)) {
						return true;
					}
				}
			}
			else if(statements.size() == 2 && statements.get(0) instanceof StatementObject) {
				StatementObject statement = (StatementObject)statements.get(0);
				boolean setterAssignment = false;
				for(LeafExpression variableExpression : statement.getVariables()) {
					String variable = variableExpression.getString();
					if(statement.getString().equals(variable + LANG.ASSIGNMENT + parameterNames.get(0) + LANG.STATEMENT_TERMINATION)) {
						setterAssignment = true;
					}
				}
				if(setterAssignment && statements.get(1) instanceof StatementObject) {
					StatementObject statement2 = (StatementObject)statements.get(1);
					if(statement2.getString().equals(LANG.RETURN_THIS)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public boolean isMultiSetter() {
		List<String> parameterNames = getParameterNameList();
		int matchCount = 0;
		if(getBody() != null) {
			List<AbstractStatement> statements = getBody().getCompositeStatement().getStatements();
			for(AbstractStatement statement : statements) {
				if(statement instanceof StatementObject) {
					for(LeafExpression variableExpression : statement.getVariables()) {
						String variable = variableExpression.getString();
						if(statement.getString().startsWith(variable + LANG.ASSIGNMENT)) {
							for(String parameterName : parameterNames) {
								if(statement.getString().equals(variable + LANG.ASSIGNMENT + parameterName + LANG.STATEMENT_TERMINATION)) {
									matchCount++;
									break;
								}
							}
						}
					}
				}
			}
		}
		return matchCount > 0;
	}

	public boolean isRecursive() {
		if(hasVarargsParameter())
			return false;
		List<AbstractCall> calls = getAllOperationInvocations();
		for(AbstractCall call : calls) {
			if(call.getName().equals(this.getName()) && call.arguments().size() == this.getParametersWithoutReturnType().size()) {
				return true;
			}
		}
		return false;
	}

	public boolean equalsIgnoringParentClassTypeParameterChange(UMLOperation operation, UMLTypeParameterListDiff typeParameterListDiff) {
		if(this.name.equals(operation.name) &&
				this.isAbstract == operation.isAbstract &&
				this.isConst == operation.isConst &&
				this.isExplicit == operation.isExplicit &&
				this.equalTrailingReturnType(operation) &&
				this.isForwardDeclaration() == operation.isForwardDeclaration() &&
				equalTypeParameters(operation)) {
			Set<UMLTypeParameterDiff> set = typeParameterListDiff.getTypeParameterDiffs();
			UMLParameter thisReturnParameter = this.getReturnParameter();
			UMLParameter otherReturnParameter = operation.getReturnParameter();
			boolean returnTypeMatch = false;
			if(thisReturnParameter != null && otherReturnParameter != null) {
				UMLType thisReturnType = thisReturnParameter.getType();
				UMLType otherReturnType = otherReturnParameter.getType();
				returnTypeMatch = thisReturnType.matchWithParentClassTypeParameterChange(otherReturnType, set);
			}
			else if(thisReturnParameter == null && otherReturnParameter == null) {
				returnTypeMatch = true;
			}
			List<UMLType> thisParameterTypeList = this.getParameterTypeList();
			List<UMLType> otherParameterTypeList = operation.getParameterTypeList();
			if(thisParameterTypeList.size() != otherParameterTypeList.size()) {
				return false;
			}
			int matchingParameterTypes = 0;
			for(int i=0; i<thisParameterTypeList.size(); i++) {
				UMLType thisParameterType = thisParameterTypeList.get(i);
				UMLType otherParameterType = otherParameterTypeList.get(i);
				boolean parameterTypeMatch = thisParameterType.matchWithParentClassTypeParameterChange(otherParameterType, set);
				if(parameterTypeMatch) {
					matchingParameterTypes++;
				}
			}
			return returnTypeMatch && matchingParameterTypes == thisParameterTypeList.size();
		}
		return false;
	}

	public boolean equalsIgnoringAbstraction(UMLOperation operation) {
		return this.name.equals(operation.name) &&
				equalReturnParameter(operation) &&
				this.isConst == operation.isConst &&
				this.isExplicit == operation.isExplicit &&
				this.equalTrailingReturnType(operation) &&
				this.isForwardDeclaration() == operation.isForwardDeclaration() &&
				this.getParameterTypeList().equals(operation.getParameterTypeList()) &&
				equalTypeParameters(operation);
	}

	public boolean equalsIgnoringVisibility(UMLOperation operation) {
		boolean thisEmptyBody = emptyBodyOrNoBody();
		boolean otherEmptyBody = operation.emptyBodyOrNoBody();
		return this.name.equals(operation.name) &&
				this.isAbstract == operation.isAbstract &&
				this.isConst == operation.isConst &&
				this.isExplicit == operation.isExplicit &&
				this.equalTrailingReturnType(operation) &&
				this.isForwardDeclaration() == operation.isForwardDeclaration() &&
				thisEmptyBody == otherEmptyBody &&
				equalReturnParameter(operation) &&
				this.getParameterTypeList().equals(operation.getParameterTypeList()) &&
				equalTypeParameters(operation);
	}

	public boolean equalsIgnoringNameCase(UMLOperation operation) {
		boolean thisEmptyBody = emptyBodyOrNoBody();
		boolean otherEmptyBody = operation.emptyBodyOrNoBody();
		return this.name.equalsIgnoreCase(operation.name) &&
				this.visibility.equals(operation.visibility) &&
				this.isAbstract == operation.isAbstract &&
				this.isConst == operation.isConst &&
				this.isExplicit == operation.isExplicit &&
				this.equalTrailingReturnType(operation) &&
				this.isForwardDeclaration() == operation.isForwardDeclaration() &&
				thisEmptyBody == otherEmptyBody &&
				equalReturnParameter(operation) &&
				this.getParameterTypeList().equals(operation.getParameterTypeList()) &&
				equalTypeParameters(operation);
	}

	public boolean equals(Object o) {
		if(this == o) {
            return true;
        }

		if(o instanceof UMLOperation) {
			UMLOperation operation = (UMLOperation)o;
			boolean thisEmptyBody = emptyBodyOrNoBody();
			boolean otherEmptyBody = operation.emptyBodyOrNoBody();
			return this.className.equals(operation.className) &&
				this.name.equals(operation.name) &&
				this.visibility.equals(operation.visibility) &&
				this.isAbstract == operation.isAbstract &&
				this.isConst == operation.isConst &&
				this.isExplicit == operation.isExplicit &&
				this.equalTrailingReturnType(operation) &&
				this.isForwardDeclaration() == operation.isForwardDeclaration() &&
				thisEmptyBody == otherEmptyBody &&
				this.conditionallyCreated.equals(operation.conditionallyCreated) &&
				Objects.equals(this.preprocessorBranch, operation.preprocessorBranch) &&
				this.getParameterTypeList().equals(operation.getParameterTypeList()) &&
				this.getParameterKindList().equals(operation.getParameterKindList()) &&
				equalTypeParameters(operation);
		}
		return false;
	}

	public boolean equalsIgnoringTypeParameters(UMLOperation operation) {
		boolean thisEmptyBody = emptyBodyOrNoBody();
		boolean otherEmptyBody = operation.emptyBodyOrNoBody();
		return this.name.equals(operation.name) &&
			this.visibility.equals(operation.visibility) &&
			this.isAbstract == operation.isAbstract &&
			this.isConst == operation.isConst &&
			this.isExplicit == operation.isExplicit &&
			this.equalTrailingReturnType(operation) &&
			this.isForwardDeclaration() == operation.isForwardDeclaration() &&
			thisEmptyBody == otherEmptyBody &&
			this.getParameterTypeList().equals(operation.getParameterTypeList());
	}

	private boolean emptyBodyOrNoBody() {
		return (this.getBody() == null && this.defaultExpression == null) || this.hasEmptyBody();
	}

	public boolean equalsQualified(UMLOperation operation) {
		if(this.className.equals(operation.className) &&
				this.name.equals(operation.name) &&
				this.visibility.equals(operation.visibility) &&
				this.isAbstract == operation.isAbstract &&
				this.isConst == operation.isConst &&
				this.isExplicit == operation.isExplicit &&
				this.equalTrailingReturnType(operation) &&
				this.isForwardDeclaration() == operation.isForwardDeclaration() &&
				this.conditionallyCreated.equals(operation.conditionallyCreated) &&
				Objects.equals(this.preprocessorBranch, operation.preprocessorBranch) &&
				equalTypeParameters(operation)) {
			UMLParameter thisReturnParameter = this.getReturnParameter();
			UMLParameter otherReturnParameter = operation.getReturnParameter();
			if(thisReturnParameter != null && otherReturnParameter != null) {
				if(!thisReturnParameter.getType().equalsQualified(otherReturnParameter.getType())) {
					return false;
				}
			}
			List<UMLType> thisParameterTypeList = this.getParameterTypeList();
			List<UMLType> otherParameterTypeList = operation.getParameterTypeList();
			if(thisParameterTypeList.size() != otherParameterTypeList.size()) {
				return false;
			}
			for(int i=0; i<thisParameterTypeList.size(); i++) {
				UMLType thisParameterType = thisParameterTypeList.get(i);
				UMLType otherParameterType = otherParameterTypeList.get(i);
				if(!thisParameterType.equalsQualified(otherParameterType)) {
					return false;
				}
			}
			return true;
		}
		return false;
	}

	public int hashCode() {
		final int prime = 31;
		int result = 1;
		boolean thisEmptyBody = emptyBodyOrNoBody();
		result = prime * result + ((className == null) ? 0 : className.hashCode());
		result = prime * result + (isAbstract ? 1231 : 1237);
		result = prime * result + (isConst ? 1231 : 1237);
		result = prime * result + (isExplicit ? 1231 : 1237);
		result = prime * result + (trailingReturnType.isPresent() ? trailingReturnType.get().hashCode() : 0);
		result = prime * result + (isForwardDeclaration() ? 1231 : 1237);
		result = prime * result + (thisEmptyBody ? 1231 : 1237);
		result = prime * result + conditionallyCreated.ordinal();
		result = prime * result + ((preprocessorBranch == null) ? 0 : preprocessorBranch.hashCode());
		result = prime * result + ((name == null) ? 0 : name.hashCode());
		result = prime * result + ((getParameterTypeList() == null) ? 0 : getParameterTypeList().hashCode());
		result = prime * result + getParameterKindList().hashCode();
		result = prime * result + ((visibility == null) ? 0 : visibility.hashCode());
		result = prime * result + ((typeParameters == null) ? 0 : typeParameters.hashCode());
		return result;
	}

	public String toString() {
		StringBuilder sb = new StringBuilder();
		sb.append(visibility);
		sb.append(" ");
		if(isAbstract) {
			sb.append("abstract");
			sb.append(" ");
		}
		sb.append(name);
		UMLParameter returnParameter = getReturnParameter();
		List<UMLParameter> parameters = getParametersWithoutReturnType();
		sb.append("(");
		for(int i=0; i<parameters.size(); i++) {
			UMLParameter parameter = parameters.get(i);
			if(LANG.equals(Constants.PYTHON) || PathFileUtils.isJavaScriptFile(locationInfo.getFilePath()))
				sb.append(parameter.getName());
			else
				sb.append(parameter);
			if(i < parameters.size()-1)
				sb.append(", ");
		}
		sb.append(")");
		if(returnParameter != null && !LANG.equals(Constants.PYTHON)) {
			sb.append(" : ");
			sb.append(returnParameter.toString());
		}
		return sb.toString();
	}

	public String toQualifiedString() {
		StringBuilder sb = new StringBuilder();
		sb.append(visibility);
		sb.append(" ");
		if(isAbstract) {
			sb.append("abstract");
			sb.append(" ");
		}
		sb.append(name);
		UMLParameter returnParameter = getReturnParameter();
		List<UMLParameter> parameters = getParametersWithoutReturnType();
		sb.append("(");
		for(int i=0; i<parameters.size(); i++) {
			UMLParameter parameter = parameters.get(i);
			if(LANG.equals(Constants.PYTHON) || PathFileUtils.isJavaScriptFile(locationInfo.getFilePath()))
				sb.append(parameter.getName());
			else
				sb.append(parameter.toQualifiedString());
			if(i < parameters.size()-1)
				sb.append(", ");
		}
		sb.append(")");
		if(returnParameter != null && !LANG.equals(Constants.PYTHON)) {
			sb.append(" : ");
			sb.append(returnParameter.toQualifiedString());
		}
		return sb.toString();
	}

	public String getKey() {
		StringBuilder sb = new StringBuilder();
		sb.append(className);
		sb.append('#');
		sb.append(name);
		List<UMLParameter> parameters = getParametersWithoutReturnType();
		sb.append("(");
		for (int i = 0; i < parameters.size(); i++) {
			UMLParameter parameter = parameters.get(i);
			sb.append(AstUtils.stripTypeParamsFromTypeName(parameter.getType().toString()));
			if(i < parameters.size() - 1)
				sb.append(", ");
		}
		sb.append(")");
		return sb.toString();
	}

	public int compareTo(UMLOperation operation) {
		return this.toString().compareTo(operation.toString());
	}

	public double normalizedNameDistance(UMLOperation operation) {
		String s1 = getName().toLowerCase();
		String s2 = operation.getName().toLowerCase();
		int distance = StringDistance.editDistance(s1, s2);
		double normalized = (double)distance/(double)Math.max(s1.length(), s2.length());
		return normalized;
	}

	public boolean testMethodCheck(UMLOperation operation) {
		boolean thisIsTestCase = this.hasTestAnnotation() || (this.importsTestCase && this.name.startsWith("test"));
		boolean otherIsTestCase = operation.hasTestAnnotation() || (operation.importsTestCase && operation.getName().startsWith("test"));
		if(thisIsTestCase && !otherIsTestCase && !operation.hasParameterizedTestAnnotation() && !operation.containsAssertion())
			return false;
		if(!thisIsTestCase && !this.hasParameterizedTestAnnotation() && !this.containsAssertion() && otherIsTestCase)
			return false;
		return true;
	}

	public boolean equalParameters(UMLOperation operation) {
		return this.equalReturnParameter(operation) && this.getParameters().equals(operation.getParameters());
	}

	public boolean equalParameterTypes(UMLOperation operation) {
		List<UMLType> thisParameterTypeList = this.getParameterTypeList();
		List<UMLType> otherParameterTypeList = operation.getParameterTypeList();
		if(this.typeParameters.size() == operation.typeParameters.size() && this.typeParameters.size() > 0 && !this.typeParameters.equals(operation.typeParameters) &&
				thisParameterTypeList.size() == otherParameterTypeList.size()) {
			//check for consistent type parameter rename
			Map<String, String> map = new LinkedHashMap<>();
			for(int i=0; i<this.typeParameters.size(); i++) {
				map.put(this.typeParameters.get(i).toString(), operation.typeParameters.get(i).toString());
			}
			int matches = 0;
			for(int i=0; i<thisParameterTypeList.size(); i++) {
				UMLType type1 = thisParameterTypeList.get(i);
				UMLType type2 = otherParameterTypeList.get(i);
				if(map.containsKey(type1.toString()) && map.get(type1.toString()).equals(type2.toString())) {
					matches++;
				}
			}
			if((matches > 0 && matches == thisParameterTypeList.size()) || thisParameterTypeList.size() == 0) {
				return true;
			}
		}
		return thisParameterTypeList.equals(otherParameterTypeList) && (this.typeParameters.equals(operation.typeParameters) || pythonOperations(operation));
	}

	//the PEP 695 type parameters of Python functions are types, which Python signatures do not compare, as a module-level TypeVar can become a type parameter,
	//i.e., @overload def slotted(_cls: _ClsT, ...) -> _ClsT: ... -> @overload def slotted[ClsT: type](_cls: ClsT, ...) -> ClsT: ...
	private boolean pythonOperations(UMLOperation operation) {
		return PathFileUtils.isPythonFile(this.getLocationInfo().getFilePath()) && PathFileUtils.isPythonFile(operation.getLocationInfo().getFilePath());
	}

	private boolean typeParameterToTypeArgumentMatch(UMLOperation operation, Map<UMLTypeParameter, UMLType> typeParameterToTypeArgumentMap) {
		for(UMLTypeParameter key : typeParameterToTypeArgumentMap.keySet()) {
			UMLType value = typeParameterToTypeArgumentMap.get(key);
			UMLParameter thisReturnParameter = this.getReturnParameter();
			UMLParameter otherReturnParameter = operation.getReturnParameter();
			if(thisReturnParameter != null && otherReturnParameter != null) {
				UMLType thisReturnType = thisReturnParameter.getType();
				UMLType otherReturnType = otherReturnParameter.getType();
				if(thisReturnType.toString().equals(value.toString()) &&
						(otherReturnType.toString().equals(key.toString()) || otherReturnType.toString().equals(key.getName()))) {
					return true;
				}
				if(otherReturnType.toString().equals(value.toString()) &&
						(thisReturnType.toString().equals(key.toString()) || thisReturnType.toString().equals(key.getName()))) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean equalTypeParameters(UMLOperation operation) {
		if(pythonOperations(operation))
			return true;
		if(!this.typeParameters.equals(operation.typeParameters) && this.typeParameters.size() == operation.typeParameters.size()) {
			return this.equalReturnParameter(operation) && this.equalParameterTypes(operation) || renamedTypeParameters(operation);
		}
		return this.typeParameters.equals(operation.typeParameters);
	}

	//the bounds of type parameters are types, so the signatures ignoring changed types accept the same type parameters with changed bounds and renamed ones,
	//i.e., static registerSheet<TDocument extends ClientDocument | ClientDocument2>(documentClass: ConstructorOf<TDocument>, ...): void;
	//-> static registerSheet<T extends foundry.abstract.Document & { get sheet(): FormApplication<T> }>(documentClass: ConstructorOf<T>, ...): void; (pf2e 4a785a63)
	private boolean equalTypeParametersIgnoringChangedBounds(UMLOperation operation) {
		if(equalTypeParameters(operation))
			return true;
		if(this.typeParameters.size() != operation.typeParameters.size())
			return false;
		boolean sameNames = true;
		boolean renamed = true;
		for(int i=0; i<this.typeParameters.size(); i++) {
			if(this.typeParameters.get(i).getName().equals(operation.typeParameters.get(i).getName()))
				renamed = false;
			else
				sameNames = false;
		}
		return sameNames || renamed;
	}

	//the type parameters renamed with the same bounds, i.e., <T extends foundry.abstract.Document> -> <TDocument extends foundry.abstract.Document> (pf2e 4a785a63)
	private boolean renamedTypeParameters(UMLOperation operation) {
		for(int i=0; i<this.typeParameters.size(); i++) {
			UMLTypeParameter typeParameter1 = this.typeParameters.get(i);
			UMLTypeParameter typeParameter2 = operation.typeParameters.get(i);
			if(typeParameter1.getName().equals(typeParameter2.getName()) || !typeParameter1.getTypeBounds().equals(typeParameter2.getTypeBounds()))
				return false;
		}
		return true;
	}

	private boolean equalParameterNames(UMLOperation operation) {
		return this.getParameterNameList().equals(operation.getParameterNameList());
	}

	private boolean overloadedParameterTypes(UMLOperation operation) {
		return this.getParameterTypeList().containsAll(operation.getParameterTypeList()) || operation.getParameterTypeList().containsAll(this.getParameterTypeList());
	}

	public boolean replacedParameterTypes(UMLOperation operation) {
		List<UMLType> thisParameterTypes = this.getParameterTypeList();
		List<UMLType> otherParameterTypes = operation.getParameterTypeList();

		if(thisParameterTypes.size() == otherParameterTypes.size() && thisParameterTypes.size() > 0) {
			int commonParameterTypes = 0;
			int differentParameterTypes = 0;
			for(int i=0; i<thisParameterTypes.size(); i++) {
				UMLType thisParameterType = thisParameterTypes.get(i);
				UMLType otherParameterType = otherParameterTypes.get(i);
				if(thisParameterType.equals(otherParameterType) ||
						(thisParameterType.getClassType().equals(otherParameterType.getClassType()) && thisParameterType.getArrayDimension() == otherParameterType.getArrayDimension()) ||
						thisParameterType.equalsWithSubType(otherParameterType)) {
					commonParameterTypes++;
				}
				else {
					differentParameterTypes++;
				}
			}
			return commonParameterTypes >= differentParameterTypes && commonParameterTypes > 0;
		}
		else if(thisParameterTypes.size() > otherParameterTypes.size() && thisParameterTypes.size() > 0) {
			int commonParameterTypes = 0;
			int differentParameterTypes = 0;
			for(int i=0; i<otherParameterTypes.size(); i++) {
				UMLType thisParameterType = thisParameterTypes.get(i);
				UMLType otherParameterType = otherParameterTypes.get(i);
				if(thisParameterType.equals(otherParameterType) ||
						(thisParameterType.getClassType().equals(otherParameterType.getClassType()) && thisParameterType.getArrayDimension() == otherParameterType.getArrayDimension()) ||
						thisParameterType.equalsWithSubType(otherParameterType)) {
					commonParameterTypes++;
				}
				else {
					differentParameterTypes++;
				}
			}
			return commonParameterTypes >= differentParameterTypes && commonParameterTypes > 0;
		}
		else if(otherParameterTypes.size() > thisParameterTypes.size() && thisParameterTypes.size() > 0) {
			int commonParameterTypes = 0;
			int differentParameterTypes = 0;
			for(int i=0; i<thisParameterTypes.size(); i++) {
				UMLType thisParameterType = thisParameterTypes.get(i);
				UMLType otherParameterType = otherParameterTypes.get(i);
				if(thisParameterType.equals(otherParameterType) ||
						(thisParameterType.getClassType().equals(otherParameterType.getClassType()) && thisParameterType.getArrayDimension() == otherParameterType.getArrayDimension()) ||
						thisParameterType.equalsWithSubType(otherParameterType)) {
					commonParameterTypes++;
				}
				else {
					differentParameterTypes++;
				}
			}
			return commonParameterTypes >= differentParameterTypes && commonParameterTypes > 0;
		}
		return false;
	}

	public List<UMLOperation> getOperationsInsideAnonymousClass(List<UMLAnonymousClass> allAddedAnonymousClasses) {
		List<UMLOperation> operationsInsideAnonymousClass = new ArrayList<UMLOperation>();
		if(this.operationBody != null) {
			List<AnonymousClassDeclarationObject> anonymousClassDeclarations = this.operationBody.getAllAnonymousClassDeclarations();
			for(AnonymousClassDeclarationObject anonymousClassDeclaration : anonymousClassDeclarations) {
				for(UMLAnonymousClass anonymousClass : allAddedAnonymousClasses) {
					if(anonymousClass.getLocationInfo().equals(anonymousClassDeclaration.getLocationInfo())) {
						operationsInsideAnonymousClass.addAll(anonymousClass.getOperations());
					}
				}
			}
		}
		return operationsInsideAnonymousClass;
	}

	public CodeRange codeRange() {
		return locationInfo.codeRange();
	}

	public boolean overridesObject() {
		return isEquals() || isHashCode() || isToString() || isClone() || isCompareTo();
	}

	public boolean isMain() {
		List<UMLType> parameterTypeList = getParameterTypeList();
		return getName().equals("main") && returnsType("void") &&
				parameterTypeList.size() == 1 && parameterTypeList.get(0).getClassType().equals("String") &&
				parameterTypeList.get(0).getArrayDimension() == 1;
	}

	//the declared return type, or any type when it is inferred, i.e., override fun toString() = "..." in Kotlin
	public boolean returnsType(String classType) {
		UMLParameter returnParameter = getReturnParameter();
		return returnParameter == null || (returnParameter.getType() != null && returnParameter.getType().getClassType().equals(classType));
	}

	private boolean isEquals() {
		List<UMLType> parameterTypeList = getParameterTypeList();
		return getName().equals("equals") && returnsType("boolean") &&
				parameterTypeList.size() == 1 && parameterTypeList.get(0).getClassType().equals("Object");
	}

	private boolean isHashCode() {
		List<UMLType> parameterTypeList = getParameterTypeList();
		return getName().equals("hashCode") && returnsType("int") && parameterTypeList.size() == 0;
	}

	private boolean isToString() {
		List<UMLType> parameterTypeList = getParameterTypeList();
		return getName().equals("toString") && returnsType("String") && parameterTypeList.size() == 0;
	}

	private boolean isClone() {
		List<UMLType> parameterTypeList = getParameterTypeList();
		return getName().equals("clone") && returnsType("Object") && parameterTypeList.size() == 0;
	}

	private boolean isCompareTo() {
		List<UMLType> parameterTypeList = getParameterTypeList();
		return getName().equals("compareTo") && returnsType("int") && parameterTypeList.size() == 1;
	}

	public boolean compatibleSignature(UMLOperation removedOperation) {
		if(this.getName().contains(".") && removedOperation.getName().contains(".")) {
			String prefix1 = this.getName().substring(0, this.getName().indexOf("."));
			String prefix2 = removedOperation.getName().substring(0, removedOperation.getName().indexOf("."));
			if(prefix1.equals(prefix2) && this.equalReturnParameter(removedOperation)) {
				return true;
			}
		}
		List<VariableDeclaration> parameterDeclarationList1 = this.getParameterDeclarationList();
		List<VariableDeclaration> parameterDeclarationList2 = removedOperation.getParameterDeclarationList();
		if(parameterDeclarationList1.size() == parameterDeclarationList2.size()) {
			int matches = 0;
			for(int i=0; i<parameterDeclarationList1.size(); i++) {
				VariableDeclaration v1 = parameterDeclarationList1.get(i);
				VariableDeclaration v2 = parameterDeclarationList2.get(i);
				if(v1.getType() instanceof InferredType || v2.getType() instanceof InferredType) {
					if(v1.getVariableName().equals(v2.getVariableName()) || v1.getVariableName().contains(v2.getVariableName()) || v2.getVariableName().contains(v1.getVariableName())) {
						matches++;
					}
				}
			}
			if(matches > 0 && matches == parameterDeclarationList1.size()) {
				return true;
			}
		}
		return ((this.equalReturnParameter(removedOperation) || this.voidCompatibleReturnParameter(removedOperation)) && (equalParameterTypes(removedOperation) || overloadedParameterTypes(removedOperation) || equalParameterNames(removedOperation))) || replacedParameterTypes(removedOperation);
	}

	//void is compatible with a single Void type argument, e.g., CompletableFuture<Void>
	private boolean voidCompatibleReturnParameter(UMLOperation operation) {
		UMLParameter thisReturnParameter = this.getReturnParameter();
		UMLParameter otherReturnParameter = operation.getReturnParameter();
		if(thisReturnParameter != null && otherReturnParameter != null) {
			UMLType thisType = thisReturnParameter.getType();
			UMLType otherType = otherReturnParameter.getType();
			return (isVoid(thisType) && hasSingleVoidTypeArgument(otherType)) || (isVoid(otherType) && hasSingleVoidTypeArgument(thisType));
		}
		return false;
	}

	private static boolean isVoid(UMLType type) {
		return type.getArrayDimension() == 0 && type.toString().equals("void");
	}

	private static boolean hasSingleVoidTypeArgument(UMLType type) {
		return type.getArrayDimension() == 0 && type.getTypeArguments().size() == 1 && type.getTypeArguments().get(0).toString().equals("Void");
	}

	public boolean compatibleSignature(UMLOperation removedOperation, Map<UMLTypeParameter, UMLType> typeParameterToTypeArgumentMap) {
		if ((this.equalReturnParameter(removedOperation) || typeParameterToTypeArgumentMatch(removedOperation, typeParameterToTypeArgumentMap)) && (equalParameterTypes(removedOperation) || overloadedParameterTypes(removedOperation) || equalParameterNames(removedOperation)))
			return true;
		if(replacedParameterTypes(removedOperation))
			return true;
		List<String> parameterNames1 = this.getParameterNameList();
		List<String> parameterNames2 = removedOperation.getParameterNameList();
		List<UMLType> parameterTypes1 = this.getParameterTypeList();
		List<UMLType> parameterTypes2 = removedOperation.getParameterTypeList();
		if(parameterNames1.size() > 0 && parameterNames2.size() > 0) {
			if(parameterNames1.containsAll(parameterNames2) && parameterTypes1.containsAll(parameterTypes2))
				return true;
			if(parameterNames2.containsAll(parameterNames1) && parameterTypes2.containsAll(parameterTypes1))
				return true;
		}
		return false;
	}

	public List<String> getSignatureIdentifiers() {
		List<String> signature = new ArrayList<>();
		signature.add(name);
		signature.addAll(getParameterNameList());
		return signature;
	}

	public static boolean isParameterizedTestAnnotation(UMLAnnotation a) {
		return isJUnit5ParameterizedTest(a) || isTestNGParameterizedAnnotation(a) || CaseAnnotation.isCaseAnnotation(a);
	}

	private static boolean isJUnit5ParameterizedTest(UMLAnnotation a) {
		return a.getTypeName().equals("ParameterizedTest");
	}

	public static boolean isTestNGParameterizedAnnotation(UMLAnnotation a) {
		return a.getTypeName().equals("Test") &&
				a.isNormalAnnotation() &&
				a.getMemberValuePairs().containsKey("dataProvider");
	}

	public boolean commonNameTokensExceptForOne(UMLOperation other) {
		String[] tokens1 = LeafType.splitCamelCase(this.getName());
		String[] tokens2 = LeafType.splitCamelCase(other.getName());
		if(tokens1.length > tokens2.length && tokens2.length > 1) {
			int commonTokens = 0;
			for(int i=0; i<tokens1.length; i++) {
				String token1 = tokens1[i];
				for(int j=0; j<tokens2.length; j++) {
					String token2 = tokens2[j];
					if(token1.toLowerCase().equals(token2.toLowerCase())) {
						commonTokens++;
						break;
					}
					else if(token1.endsWith("es") && !token2.endsWith("es") &&
							token1.substring(0, token1.length()-2).toLowerCase().equals(token2.toLowerCase())) {
						commonTokens++;
						break;
					}
				}
			}
			return commonTokens > 0 && commonTokens + 1 >= Math.min(tokens1.length, tokens2.length);
		}
		return false;
	}

	public boolean hasMethodSourceAnnotation() {
		return annotations.stream().anyMatch(MethodSourceAnnotation::isMethodSourceAnnotation);
	}

	public Optional<UMLAnnotation> getMethodSourceAnnotation() {
		return annotations.stream().filter(MethodSourceAnnotation::isMethodSourceAnnotation).findFirst();
	}
}
