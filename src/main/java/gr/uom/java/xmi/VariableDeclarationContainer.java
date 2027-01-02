package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.AnonymousClassDeclarationObject;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.OperationBody;
import gr.uom.java.xmi.decomposition.StatementObject;
import gr.uom.java.xmi.decomposition.TernaryOperatorExpression;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;

public interface VariableDeclarationContainer extends CommentProvider, AnnotationProvider {

	default List<VariableDeclaration> getAllVariableDeclarations() {
		//a Rust function has both, its default expression being the tail expression of its body
		OperationBody operationBody = getBody();
		AbstractExpression expression = getDefaultExpression();
		if(operationBody != null || expression != null) {
			List<VariableDeclaration> allVariableDeclarations = new ArrayList<VariableDeclaration>();
			allVariableDeclarations.addAll(this.getParameterDeclarationList());
			if(operationBody != null)
				allVariableDeclarations.addAll(operationBody.getAllVariableDeclarations());
			if(expression != null)
				allVariableDeclarations.addAll(expression.getAllVariableDeclarations());
			return allVariableDeclarations;
		}
		return getParameterDeclarationList();
	}

	default List<VariableDeclaration> getVariableDeclarationsInScope(LocationInfo location) {
		List<VariableDeclaration> variableDeclarations = new ArrayList<VariableDeclaration>();
		for(VariableDeclaration parameterDeclaration : getParameterDeclarationList()) {
			if(parameterDeclaration.getScope().subsumes(location)) {
				variableDeclarations.add(parameterDeclaration);
			}
		}
		OperationBody operationBody = getBody();
		if(operationBody != null) {
			variableDeclarations.addAll(operationBody.getVariableDeclarationsInScope(location));
		}
		AbstractExpression expression = getDefaultExpression();
		if(expression != null) {
			variableDeclarations.addAll(expression.getVariableDeclarationsInScope(location));
		}
		return variableDeclarations;
	}

	default VariableDeclaration getVariableDeclaration(String variableName) {
		OperationBody operationBody = getBody();
		if(operationBody != null) {
			VariableDeclaration variableDeclatation = operationBody.getVariableDeclaration(variableName);
			if(variableDeclatation != null) {
				return variableDeclatation;
			}
		}
		AbstractExpression expression = getDefaultExpression();
		if(expression != null) {
			VariableDeclaration variableDeclatation = expression.getVariableDeclaration(variableName);
			if(variableDeclatation != null) {
				return variableDeclatation;
			}
		}
		for(VariableDeclaration parameterDeclaration : getParameterDeclarationList()) {
			if(parameterDeclaration.getVariableName().equals(variableName)) {
				return parameterDeclaration;
			}
		}
		return null;
	}

	default List<VariableDeclaration> getParameterDeclarationList() {
		return Collections.emptyList();
	}
	default List<UMLType> getParameterTypeList() {
		return Collections.emptyList();
	}
	default List<String> getParameterNameList() {
		return Collections.emptyList();
	}
	default List<UMLParameter> getParametersWithoutReturnType() {
		return Collections.emptyList();
	}

	default boolean equalReturnParameter(VariableDeclarationContainer operation) {
		if(this instanceof UMLOperation && operation instanceof UMLOperation) {
			return ((UMLOperation)this).equalReturnParameter((UMLOperation)operation);
		}
		return false;
	}

	default boolean hasTwoParametersWithTheSameType() {
		List<UMLType> parameterTypes = getParameterTypeList();
		if(parameterTypes.size() == 2) {
			if(parameterTypes.get(0).equals(parameterTypes.get(1))) {
				return true;
			}
		}
		return false;
	}

	default boolean identicalTextFixture(VariableDeclarationContainer operation) {
		if(this.getAnnotations().equals(operation.getAnnotations()) && this.getAnnotations().size() > 0) {
			UMLAnnotation annotation = this.getAnnotations().get(0);
			if(annotation.getTypeName().equals("Before") || annotation.getTypeName().equals("After") ||
					annotation.getTypeName().equals("BeforeClass") || annotation.getTypeName().equals("AfterClass") ||
					annotation.getTypeName().equals("BeforeEach") || annotation.getTypeName().equals("AfterEach") ||
					annotation.getTypeName().equals("BeforeAll") || annotation.getTypeName().equals("AfterAll")) {
				return true;
			}
		}
		return false;
	}

	default int getNumberOfNonVarargsParameters() {
		return 0;
	}
	default boolean hasVarargsParameter() {
		return false;
	}
	OperationBody getBody();
	AbstractExpression getDefaultExpression();
	List<UMLAnonymousClass> getAnonymousClassList();
	List<LambdaExpressionObject> getAllLambdas();
	List<AbstractCall> getAllOperationInvocations();
	List<AbstractCall> getAllCreations();
	List<LeafExpression> getAllStringLiterals();
	List<String> getAllVariables();
	List<UMLComment> getComments();
	default UMLJavadoc getJavadoc() {
		return null;
	}
	default List<UMLAnnotation> getAnnotations() {
		return Collections.emptyList();
	}
	default List<UMLTypeParameter> getTypeParameters() {
		return Collections.emptyList();
	}
	String getName();
	String getElementType();
	String getClassName();
	String getNonQualifiedClassName();
	String toQualifiedString();
	Map<String, Set<VariableDeclaration>> variableDeclarationMap();
	Constants getLANG();
	default Optional<UMLAttribute> getPropertyAccessor() {
		return Optional.empty();
	}
	default UMLAnonymousClass findAnonymousClass(AnonymousClassDeclarationObject anonymousClassDeclaration) {
		for(UMLAnonymousClass anonymousClass : this.getAnonymousClassList()) {
			if(anonymousClass.getLocationInfo().equals(anonymousClassDeclaration.getLocationInfo())) {
				return anonymousClass;
			}
		}
		if(this instanceof UMLOperation operation) {
			for(UMLOperation nestedOperation : operation.getNestedOperations()) {
				UMLAnonymousClass anonymousClass = nestedOperation.findAnonymousClass(anonymousClassDeclaration);
				if(anonymousClass != null)
					return anonymousClass;
			}
		}
		return null;
	}
	default boolean hasTestAnnotation() {
		return false;
	}
	default boolean hasParameterizedTestAnnotation() {
		return false;
	}
	default boolean hasSetUpAnnotation() {
		return false;
	}
	default boolean hasTearDownAnnotation() {
		return false;
	}
	//a test fixture setting up the state of the tests, by annotation or by the JUnit 3 (and Python unittest) convention
	default boolean isSetUpMethod() {
		return hasSetUpAnnotation() || getName().equals("setUp") || getName().equals("prepare");
	}
	//a test fixture tearing down the state of the tests, by annotation or by the JUnit 3 (and Python unittest) convention
	default boolean isTearDownMethod() {
		return hasTearDownAnnotation() || getName().equals("tearDown");
	}
	default boolean hasDeprecatedAnnotation() {
		return false;
	}
	default boolean isDeclaredInAnonymousClass() {
		return false;
	}
	default Optional<UMLAnonymousClass> getAnonymousClassContainer() {
		return Optional.empty();
	}
	default boolean isGetter() {
		return false;
	}
	default boolean isSetter() {
		return false;
	}
	default boolean isConstructor() {
		return false;
	}
	default boolean isSynchronized() {
		return false;
	}
	default AbstractCall isDelegate() {
		return null;
	}
	default AbstractCall singleStatementCallingMethod() {
		return null;
	}
	default StatementObject singleReturnStatement() {
		return null;
	}
	default boolean isRecursive() {
		return false;
	}
	default boolean isMain() {
		return false;
	}
	default boolean isStatic() {
		return false;
	}

	default boolean hasEmptyBody() {
		OperationBody operationBody = getBody();
		//the tail expression of a Rust body, its function's default expression, is not a statement of the body, i.e., fn f() -> u32 { fn g() -> u32 { 1 } g() }
		if(operationBody != null) {
			return operationBody.getCompositeStatement().getStatements().size() == 0 && getDefaultExpression() == null;
		}
		return false;
	}

	default boolean emptyBodiesWithIdenticalComments(VariableDeclarationContainer other) {
		if(this.hasEmptyBody() && other.hasEmptyBody()) {
			return identicalComments(other);
		}
		return false;
	}

	default boolean identicalComments(VariableDeclarationContainer other) {
		List<UMLComment> comments1 = this.getComments();
		List<UMLComment> comments2 = other.getComments();
		if(comments1.size() == comments2.size() && comments1.size() > 0) {
			int identicalComments = 0;
			for(int i=0; i<comments1.size(); i++) {
				if(comments1.get(i).getText().equals(comments2.get(i).getText())) {
					identicalComments++;
				}
			}
			return identicalComments == comments1.size();
		}
		return false;
	}

	//the single statement calls the operation, after the declarations of the variables it passes to the call,
	//i.e., struct rcu_head *rh = tsk->stack; call_rcu(rh, thread_stack_free_rcu); passing thread_stack_free_rcu by its name
	default AbstractCall delegatesTo(VariableDeclarationContainer operation, UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff) {
		if(getBody() != null) {
			List<AbstractStatement> statements = getBody().getCompositeStatement().getStatements();
			if(statements.size() >= 1 && statements.get(statements.size()-1) instanceof StatementObject) {
				StatementObject statement = (StatementObject)statements.get(statements.size()-1);
				for(AbstractCall operationInvocation : statement.getMethodInvocations()) {
					if(operationInvocation.matchesOperation(operation, this, classDiff, modelDiff) && declaresOnlyArgumentsOf(statements.subList(0, statements.size()-1), statement)) {
						return operationInvocation;
					}
				}
			}
		}
		return null;
	}

	private static boolean declaresOnlyArgumentsOf(List<AbstractStatement> statements, StatementObject call) {
		for(AbstractStatement statement : statements) {
			if(!(statement instanceof StatementObject) || statement.getVariableDeclarations().size() != 1) {
				return false;
			}
			String variableName = statement.getVariableDeclarations().get(0).getVariableName();
			if(call.getVariables().stream().noneMatch(variable -> variable.getString().equals(variableName))) {
				return false;
			}
		}
		return true;
	}

	default int getBodyHashCode() {
		OperationBody operationBody = getBody();
		//the default expression of a Rust function is the tail expression of its body, which is part of the hash code of the body
		if(operationBody != null)
			return operationBody.getBodyHashCode();
		//the expression is the body of the function, i.e., fun isEmpty() = size == 0, and not the default value of an annotation member
		AbstractExpression expression = getDefaultExpression();
		if(expression != null && expression.getLocationInfo().getCodeElementType().equals(CodeElementType.FUNCTION_INITIALIZER_EXPRESSION))
			return expression.getString().hashCode();
		return 0;
	}

	default List<String> stringRepresentation() {
		OperationBody operationBody = getBody();
		AbstractExpression expression = getDefaultExpression();
		//the tail expression of a Rust body is printed before the closing bracket of the body
		if(operationBody != null && expression != null) {
			List<String> stringRepresentation = new ArrayList<>(operationBody.stringRepresentation());
			stringRepresentation.add(stringRepresentation.size() > 0 ? stringRepresentation.size() - 1 : 0, expression.getString());
			return stringRepresentation;
		}
		if(operationBody != null)
			return operationBody.stringRepresentation();
		if(expression != null) {
			if(expression.getLambdas().size() > 0 && expression.getLambdas().get(0).getBody() != null) {
				return expression.getLambdas().get(0).getBody().stringRepresentation();
			}
		}
		return Collections.emptyList();
	}

	default List<AbstractCodeFragment> getLeaves() {
		OperationBody operationBody = getBody();
		AbstractExpression expression = getDefaultExpression();
		if(operationBody != null) {
			List<AbstractCodeFragment> leaves = operationBody.getCompositeStatement().getLeaves();
			//the tail expression of a Rust body
			if(expression != null) {
				leaves.add(expression);
			}
			return leaves;
		}
		if(expression != null) {
			List<LambdaExpressionObject> lambdas = expression.getLambdas();
			if(lambdas.size() > 0 && lambdas.get(0).getBody() != null) {
				return lambdas.get(0).getBody().getCompositeStatement().getLeaves();
			}
			//a function with only an expression, i.e., fun isHidden(path: Path) = isHiddenPathOnly(path)
			return new ArrayList<>(List.of(expression));
		}
		return Collections.emptyList();
	}

	default Set<String> commonParameters(VariableDeclarationContainer operation) {
		Set<String> commonParameters = new LinkedHashSet<String>();
		List<UMLParameter> parameters1 = this.getParametersWithoutReturnType();
		List<UMLParameter> parameters2 = operation.getParametersWithoutReturnType();
		for(UMLParameter parameter1 : parameters1) {
			for(UMLParameter parameter2 : parameters2) {
				if(parameter1.equalsIncludingName(parameter2)) {
					commonParameters.add(parameter1.getName());
				}
			}
		}
		return commonParameters;
	}

	default List<UMLType> commonParameterTypes(VariableDeclarationContainer operation) {
		List<UMLType> commonParameterTypes = new ArrayList<UMLType>();
		List<UMLType> thisParameterTypeList = this.getParameterTypeList();
		List<UMLType> otherParameterTypeList = operation.getParameterTypeList();
		int min = Math.min(thisParameterTypeList.size(), otherParameterTypeList.size());
		for(int i=0; i<min; i++) {
			UMLType thisParameterType = thisParameterTypeList.get(i);
			UMLType otherParameterType = otherParameterTypeList.get(i);
			if(thisParameterType.equals(otherParameterType)) {
				commonParameterTypes.add(thisParameterType);
			}
		}
		return commonParameterTypes;
	}

	default CompositeStatementObject loopWithVariables(String currentElementName, String collectionName) {
		OperationBody operationBody = getBody();
		if(operationBody != null) {
			return operationBody.loopWithVariables(currentElementName, collectionName);
		}
		return null;
	}

	default Map<String, Set<String>> aliasedVariables() {
		OperationBody operationBody = getBody();
		if(operationBody != null) {
			Map<String, Set<VariableDeclaration>> variableDeclarationMap = variableDeclarationMap();
			Map<String, Set<String>> map = operationBody.aliasedVariables();
			Map<String, Set<String>> toBeAdded = new LinkedHashMap<String, Set<String>>();
			Set<String> keysToBeRemoved = new LinkedHashSet<String>();
			for(String key : map.keySet()) {
				if(!variableDeclarationMap.containsKey(key)) {
					keysToBeRemoved.add(key);
				}
				else {
					//exclude variables aliased with fields
					boolean foundInLocalVariables = false;
					for(String value : map.get(key)) {
						if(variableDeclarationMap.containsKey(value)) {
							foundInLocalVariables = true;
							break;
						}
						else {
							String[] tokens = value.split("\\s");
							if(tokens.length >= 2) {
								String lastToken = tokens[tokens.length-1];
								String beforeLastToken = tokens[tokens.length-2];
								if(variableDeclarationMap.containsKey(lastToken)) {
									UMLType variableType = variableDeclarationMap.get(lastToken).iterator().next().getType();
									if(variableType != null && variableType.toString().equals(beforeLastToken)) {
										Set<String> values = new LinkedHashSet<>();
										values.add(lastToken);
										toBeAdded.put(key, values);
										break;
									}
								}
							}
						}
					}
					if(!foundInLocalVariables) {
						keysToBeRemoved.add(key);
					}
				}
			}
			for(String key : keysToBeRemoved) {
				map.remove(key);
			}
			map.putAll(toBeAdded);
			return map;
		}
		return new LinkedHashMap<String, Set<String>>();
	}

	default Map<String, Set<String>> aliasedAttributes() {
		OperationBody operationBody = getBody();
		if(operationBody != null && isConstructor()) {
			List<String> parameterNames = getParameterNameList();
			Map<String, Set<String>> map = operationBody.aliasedAttributes();
			Set<String> keysToBeRemoved = new LinkedHashSet<String>();
			for(String key : map.keySet()) {
				if(!parameterNames.contains(key)) {
					keysToBeRemoved.add(key);
				}
			}
			for(String key : keysToBeRemoved) {
				map.remove(key);
			}
			return map;
		}
		return new LinkedHashMap<String, Set<String>>();
	}

	//the statements whose execution or value depends on a parameter: the composite statements with a parameter in their conditions, i.e., if(shouldMatch) { … } else { … },
	//and the statements with a parameter in the condition of a conditional expression, i.e., assertEquals(shouldMatch ? 1 : 0, count);
	default Set<AbstractCodeFragment> statementsControlledByParameter() {
		Set<AbstractCodeFragment> statementsControlledByParameter = new LinkedHashSet<AbstractCodeFragment>();
		List<String> parameterNames = getParameterDeclarationList().stream().map(VariableDeclaration::getVariableName).toList();
		addStatementsControlledByParameter(getBody(), getDefaultExpression(), parameterNames, statementsControlledByParameter);
		return statementsControlledByParameter;
	}

	//expression: the expression of a function or lambda without a body, or the tail expression of its body
	private static void addStatementsControlledByParameter(OperationBody body, AbstractExpression expression, List<String> parameterNames, Set<AbstractCodeFragment> statementsControlledByParameter) {
		List<AbstractCodeFragment> leaves = new ArrayList<>();
		if(body != null) {
			for(CompositeStatementObject composite : body.getCompositeStatement().getInnerNodes()) {
				if(composite.getExpressions().stream().anyMatch(condition -> usesParameter(condition, parameterNames))) {
					statementsControlledByParameter.add(composite);
				}
			}
			leaves.addAll(body.getCompositeStatement().getLeaves());
		}
		if(expression != null) {
			leaves.add(expression);
		}
		for(AbstractCodeFragment leaf : leaves) {
			for(TernaryOperatorExpression ternary : leaf.getTernaryOperatorExpressions()) {
				//a conditional expression within a lambda belongs to a statement of the lambda
				if(usesParameter(ternary.getCondition(), parameterNames) && leaf.getLambdas().stream().noneMatch(lambda -> lambda.getLocationInfo().subsumes(ternary.getLocationInfo()))) {
					statementsControlledByParameter.add(leaf);
				}
			}
			for(LambdaExpressionObject lambda : leaf.getLambdas()) {
				addStatementsControlledByParameter(lambda.getBody(), lambda.getExpression(), parameterNames, statementsControlledByParameter);
			}
		}
	}

	private static boolean usesParameter(AbstractExpression condition, List<String> parameterNames) {
		return condition.getAllVariables().stream().anyMatch(parameterNames::contains);
	}
}
