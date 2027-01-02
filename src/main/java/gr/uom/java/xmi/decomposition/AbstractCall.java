package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import java.util.Map;
import java.util.Set;

import org.eclipse.cdt.core.dom.ast.IASTFunctionCallExpression;
import org.eclipse.cdt.core.dom.ast.IASTInitializer;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTNewExpression;
import org.eclipse.jdt.core.dom.ASTNode;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.jetbrains.kotlin.psi.KtExpression;
import org.jetbrains.kotlin.psi.KtFile;
import org.jetbrains.kotlin.psi.KtSuperTypeCallEntry;
import org.jetbrains.kotlin.psi.KtSuperTypeListEntry;
import org.refactoringminer.util.PathFileUtils;
import org.refactoringminer.util.PrefixSuffixUtils;

import com.caoccao.javet.swc4j.ast.expr.Swc4jAstCallExpr;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstIdent;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAst;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstNewExpr;

import extension.ast.node.LangASTNode;
import extension.ast.node.unit.LangCompilationUnit;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.LeafType;
import gr.uom.java.xmi.ListCompositeType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.VariableDeclarationContainer;
import static gr.uom.java.xmi.decomposition.StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN;

import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper.ReplacementInfo;
import gr.uom.java.xmi.decomposition.replacement.CompositeReplacement;
import gr.uom.java.xmi.decomposition.replacement.MergeVariableReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation.Direction;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;

public abstract class AbstractCall extends LeafExpression {
	protected int numberOfArguments;
	protected String expression;
	protected List<String> arguments;
	//most calls have no type arguments, the list is created on the first one (Issue #1220)
	protected List<UMLType> typeArguments = Collections.emptyList();
	protected StatementCoverageType coverage = StatementCoverageType.NONE;
	private static final List<String> logNames = List.of("trace", "debug", "info", "warn", "error", "fatal", "log");
	private static final List<String> logGuardNames = List.of("isDebugEnabled", "isEnabled", "isErrorEnabled", "isFatalEnabled", "isInfoEnabled", "isTraceEnabled", "isWarnEnabled");

	public AbstractCall(LangCompilationUnit cu, String sourceFolder, String filePath, LangASTNode expression, CodeElementType codeElementType, VariableDeclarationContainer container) {
		super(cu, sourceFolder, filePath, expression, codeElementType, container);
	}

	public AbstractCall(CompilationUnit cu, String sourceFolder, String filePath, ASTNode expression, CodeElementType codeElementType, VariableDeclarationContainer container) {
		super(cu, sourceFolder, filePath, expression, codeElementType, container);
	}

	public AbstractCall(KtFile cu, String sourceFolder, String filePath, KtExpression expression, CodeElementType codeElementType, VariableDeclarationContainer container) {
		super(cu, sourceFolder, filePath, expression, codeElementType, container);
	}

	public AbstractCall(KtFile cu, String sourceFolder, String filePath, KtSuperTypeCallEntry expression, CodeElementType codeElementType, VariableDeclarationContainer container) {
		super(cu, sourceFolder, filePath, expression, codeElementType, container);
	}

	public AbstractCall(KtFile cu, String sourceFolder, String filePath, KtSuperTypeListEntry expression, CodeElementType codeElementType, VariableDeclarationContainer container) {
		super(cu, sourceFolder, filePath, expression, codeElementType, container);
	}

	public AbstractCall(String sourceFolder, String filePath, Swc4jAstCallExpr expression, CodeElementType codeElementType, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, expression, codeElementType, container, fileContent);
	}

	public AbstractCall(String sourceFolder, String filePath, Swc4jAstNewExpr expression, CodeElementType codeElementType, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, expression, codeElementType, container, fileContent);
	}

	public AbstractCall(String sourceFolder, String filePath, ISwc4jAst expression, CodeElementType codeElementType, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, expression, codeElementType, container, fileContent);
	}

	public AbstractCall(String sourceFolder, String filePath, Swc4jAstIdent expression, CodeElementType codeElementType, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, expression, codeElementType, container, fileContent);
	}

	public AbstractCall(String sourceFolder, String filePath, IASTFunctionCallExpression expression, CodeElementType codeElementType, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, expression, codeElementType, container, fileContent);
	}

	public AbstractCall(String sourceFolder, String filePath, ICPPASTNewExpression expression, CodeElementType codeElementType, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, expression, codeElementType, container, fileContent);
	}

	public AbstractCall(String sourceFolder, String filePath, IASTInitializer initializer, CodeElementType codeElementType, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, initializer, codeElementType, container, fileContent);
	}

	protected AbstractCall(LocationInfo locationInfo) {
		super(locationInfo);
	}

	protected AbstractCall(String string, LocationInfo locationInfo) {
		super(string, locationInfo);
	}

	boolean isAssumeCall() {
		return getName().startsWith("assume");
	}

	//the calls in the operation, which are the same as this call, but pass the parameters of the operation in the same order,
	//i.e., Block.of((StatementObject)statement, operation, version) in blockOf(statement, operation, version) for Block.of(fragment, container, currentVersion) (code-tracker 6969d61a)
	public List<AbstractCall> sameCallsPassingParametersOf(VariableDeclarationContainer operation) {
		List<AbstractCall> calls = new ArrayList<>();
		List<String> parameterNames = operation.getParameterNameList();
		if(!parameterNames.isEmpty() && getExpression() != null) {
			for(AbstractCall call : operation.getAllOperationInvocations()) {
				if(call.identicalName(this) && getExpression().equals(call.getExpression()) && call.passesParameters(parameterNames)) {
					calls.add(call);
				}
			}
		}
		return calls;
	}

	//a parameter might be cast to another type
	private boolean passesParameters(List<String> parameterNames) {
		if(arguments().size() != parameterNames.size()) {
			return false;
		}
		for(int i=0; i<parameterNames.size(); i++) {
			String argument = arguments().get(i);
			if(!argument.equals(parameterNames.get(i)) && !(argument.startsWith("(") && argument.endsWith(")" + parameterNames.get(i)))) {
				return false;
			}
		}
		return true;
	}

	public LeafExpression asLeafExpression() {
		return new LeafExpression(getString(), getLocationInfo());
	}

	public String getExpression() {
		return expression;
	}

	protected void addTypeArgument(UMLType typeArgument) {
		if(typeArguments.isEmpty()) {
			typeArguments = new ArrayList<>();
		}
		typeArguments.add(typeArgument);
	}

	public List<String> arguments() {
		return arguments;
	}

	public List<UMLType> getTypeArguments() {
		return typeArguments;
	}

	public StatementCoverageType getCoverage() {
		return coverage;
	}

	public boolean isSuperCall() {
		if(expression != null && expression.equals("super")) {
			return true;
		}
		if(LANG.equals(Constants.PYTHON) && expression != null &&  expression.startsWith("super(")) {
			return true;
		}
		if(getName().equals("super")) {
			return true;
		}
		return false;
	}

	public abstract boolean identicalName(AbstractCall call);
	public abstract String getName();
	public abstract double normalizedNameDistance(AbstractCall call);
	public abstract AbstractCall update(String oldExpression, String newExpression);
	
	//the parameters, which receive the arguments in order, with the parameters destructured from the same object pattern receiving a single argument
	public static List<UMLParameter> positionalParameters(List<UMLParameter> parameters) {
		List<UMLParameter> positionalParameters = new ArrayList<UMLParameter>();
		VariableDeclaration previous = null;
		for(UMLParameter parameter : parameters) {
			VariableDeclaration declaration = parameter.getVariableDeclaration();
			if(declaration == null || previous == null || !declaration.sameObjectPattern(previous)) {
				positionalParameters.add(parameter);
			}
			previous = declaration;
		}
		return positionalParameters;
	}

	//the receiver of a call is passed to the first parameter of a C# extension method, i.e., memberMap.ApplyTransformers(source, configuration) calling
	//ApplyTransformers(this MemberMap memberMap, Expression source, IGlobalConfiguration configuration), unless it is called on its class (AutoMapper 402651e7)
	protected boolean passesReceiverAsArgument(VariableDeclarationContainer operation) {
		if(expression == null || !LANG.equals(Constants.CSHARP)) {
			return false;
		}
		List<UMLParameter> parameters = operation.getParametersWithoutReturnType();
		String className = operation.getClassName();
		return !parameters.isEmpty() && parameters.get(0).getVariableDeclaration().isExtensionReceiver() &&
				!className.equals(expression) && !className.endsWith("." + expression);
	}

	protected List<String> passedArguments(VariableDeclarationContainer operation) {
		if(!passesReceiverAsArgument(operation)) {
			return arguments;
		}
		List<String> passedArguments = new ArrayList<String>();
		passedArguments.add(expression);
		passedArguments.addAll(arguments);
		return passedArguments;
	}

	//the argument passed to each parameter, null if none, where the parameters destructured from an object pattern receive the properties of the argument,
	//i.e., a -> x and c -> y for f({ a: x, b: y }) calling f({a, b: c}), a -> a for f({ a }), and a -> props.a for f(props)
	public List<String> argumentsOfParameters(VariableDeclarationContainer operation) {
		List<UMLParameter> parameters = operation.getParametersWithoutReturnType();
		List<String> arguments = passedArguments(operation);
		List<String> argumentsOfParameters = new ArrayList<String>();
		int position = -1;
		VariableDeclaration previous = null;
		Map<String, String> objectLiteralProperties = null;
		for(UMLParameter parameter : parameters) {
			VariableDeclaration declaration = parameter.getVariableDeclaration();
			boolean samePosition = declaration != null && previous != null && declaration.sameObjectPattern(previous);
			if(!samePosition) {
				position++;
				objectLiteralProperties = null;
			}
			previous = declaration;
			String argument = position < arguments.size() ? arguments.get(position) : null;
			if(argument == null || declaration == null || !declaration.isDestructuredFromObjectPattern()) {
				argumentsOfParameters.add(argument);
				continue;
			}
			String property = declaration.getObjectPatternProperty();
			if(property == null) {
				argumentsOfParameters.add(null);
			}
			else if(argument.startsWith("{") && argument.endsWith("}")) {
				if(objectLiteralProperties == null) {
					objectLiteralProperties = objectLiteralProperties(argument);
				}
				argumentsOfParameters.add(objectLiteralProperties.get(property));
			}
			else if(IDENTIFIER_PATTERN.matcher(argument).matches()) {
				argumentsOfParameters.add(argument + "." + property);
			}
			else {
				argumentsOfParameters.add(null);
			}
		}
		return argumentsOfParameters;
	}

	//the parameter names mapped to the arguments passed to them
	public Map<String, String> parameterToArgumentMap(VariableDeclarationContainer operation) {
		List<UMLParameter> parameters = operation.getParametersWithoutReturnType();
		Map<String, String> parameterToArgumentMap = new LinkedHashMap<String, String>();
		List<String> argumentsOfParameters = argumentsOfParameters(operation);
		for(int i=0; i<parameters.size(); i++) {
			if(argumentsOfParameters.get(i) != null) {
				parameterToArgumentMap.put(parameters.get(i).getName(), argumentsOfParameters.get(i));
			}
		}
		return parameterToArgumentMap;
	}

	protected static final Pattern IDENTIFIER_PATTERN = Pattern.compile("[A-Za-z_$][\\w$]*(\\.[A-Za-z_$][\\w$]*)*");

	//the values of the properties of the object literal, i.e., a -> a and b -> x for { a, b: x }, without spread and computed properties
	private static Map<String, String> objectLiteralProperties(String objectLiteral) {
		Map<String, String> properties = new LinkedHashMap<String, String>();
		for(String property : AdvancedAssertionMigrationMatcher.splitTopLevelArguments(objectLiteral.substring(1, objectLiteral.length() - 1))) {
			int colon = topLevelColon(property);
			if(colon == -1) {
				if(IDENTIFIER_PATTERN.matcher(property).matches() && !property.contains(".")) {
					properties.put(property, property);
				}
			}
			else {
				String key = property.substring(0, colon).trim();
				if(key.length() > 1 && (key.startsWith("\"") && key.endsWith("\"") || key.startsWith("'") && key.endsWith("'"))) {
					key = key.substring(1, key.length() - 1);
				}
				else if(!IDENTIFIER_PATTERN.matcher(key).matches() || key.contains(".")) {
					continue;
				}
				properties.put(key, property.substring(colon + 1).trim());
			}
		}
		return properties;
	}

	private static int topLevelColon(String property) {
		int depth = 0;
		for(int i=0; i<property.length(); i++) {
			char c = property.charAt(i);
			if(c == '(' || c == '[' || c == '{') {
				depth++;
			}
			else if(c == ')' || c == ']' || c == '}') {
				depth--;
			}
			else if(c == '"' || c == '\'' || c == '`') {
				int end = property.indexOf(c, i + 1);
				if(end == -1) {
					return -1;
				}
				i = end;
			}
			else if(c == ':' && depth == 0) {
				return i;
			}
		}
		return -1;
	}

	public boolean matchesOperation(VariableDeclarationContainer operation, VariableDeclarationContainer callerOperation,
			UMLAbstractClassDiff classDiff, UMLModelDiff modelDiff) {
		if(this instanceof OperationInvocation) {
			return ((OperationInvocation)this).matchesOperation(operation, callerOperation, classDiff, modelDiff);
		}
		else if(this instanceof MethodReference) {
			MethodReference methodReference = (MethodReference)this;
			return methodReference.getName().equals(operation.getName()) &&
					!(operation instanceof UMLOperation umlOperation && umlOperation.inSiblingPreprocessorBranch(callerOperation));
		}
		return false;
	}

	public boolean compatibleExpression(AbstractCall other) {
		if(this instanceof OperationInvocation && other instanceof OperationInvocation) {
			return ((OperationInvocation)this).compatibleExpression((OperationInvocation)other);
		}
		else {
			if(this.expression != null && other.expression != null) {
				return this.expression.equals(other.expression);
			}
			return false;
		}
	}

	public boolean differentExpressionNameAndArguments(AbstractCall other) {
		boolean differentExpression = false;
		if(this.expression == null && other.expression != null)
			differentExpression = true;
		if(this.expression != null && other.expression == null)
			differentExpression = true;
		if(this.expression != null && other.expression != null)
			differentExpression = !this.expression.equals(other.expression) &&
			!this.expression.startsWith(other.expression) && !other.expression.startsWith(this.expression);
		boolean differentName = !this.getName().equals(other.getName());
		Set<String> argumentIntersection = new LinkedHashSet<String>(this.arguments);
		argumentIntersection.retainAll(other.arguments);
		boolean argumentFoundInExpression = false;
		if(this.expression != null) {
			for(String argument : other.arguments) {
				if(this.expression.contains(argument)) {
					argumentFoundInExpression = true;
				}
			}
		}
		if(other.expression != null) {
			for(String argument : this.arguments) {
				if(other.expression.contains(argument)) {
					argumentFoundInExpression = true;
				}
			}
		}
		boolean differentArguments = !this.arguments.equals(other.arguments) &&
				argumentIntersection.isEmpty() && !argumentFoundInExpression;
		return differentExpression && differentName && differentArguments;
	}

	public String actualString() {
		StringBuilder sb = new StringBuilder();
		if(expression != null) {
			sb.append(expression).append(".");
		}
		sb.append(getName());
		sb.append("(");
		int size = arguments.size();
		if(size > 0) {
			for(int i=0; i<size-1; i++)
				sb.append(arguments.get(i)).append(",");
			sb.append(arguments.get(size-1));
		}
		sb.append(")");
		return sb.toString();
	}

	public boolean isLogGuard() {
		return loggerExpression() && logGuardNames.contains(this.getName());
	}

	public boolean isLog() {
		return loggerExpression() && matchesLogName();
	}

	public boolean loggerExpression() {
		if(expression != null) {
			if(expression.equals("log") || expression.equals("LOG") || expression.equals("logger") || expression.equals("LOGGER") || expression.equals("Log")) {
				return true;
			}
		}
		return false;
	}

	public boolean matchesLogName() {
		//special handling for Android Log.e()
		return logNames.contains(this.getName()) || (expression != null && expression.equals("Log") && this.getName().equals("e"));
	}

	public boolean expressionIsNullOrThis() {
		if(expression == null) {
			return true;
		}
		else if(expression.equals(LANG.THIS)) {
			return true;
		}
		return false;
	}

	//i.e., Keys.this.entryIterator(), or this@Keys.entryIterator() in Kotlin
	public boolean expressionIsEnclosingObject() {
		return expression != null && (expression.endsWith("." + LANG.THIS) || expression.startsWith(LANG.THIS + "@"));
	}

	public boolean identicalExpression(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap) {
		return identicalExpression(call) ||
		identicalExpressionAfterTypeReplacements(call, replacementInfo, parameterToArgumentMap) ||
		identicalExpressionAfterArgumentAddition(call, replacementInfo) ||
		calleeBoundToParameter(call, parameterToArgumentMap);
	}

	//a function called through a parameter is the function passed as its argument, i.e., exit(node, parent, scope, this, state) in
	//exitNode(obj, key, node, exit, parent, scope, state) called with opts.exit is opts.exit(node, parent, ourScope) (babel f9480b52)
	private boolean calleeBoundToParameter(AbstractCall call, Map<String, String> parameterToArgumentMap) {
		return (getExpression() != null && call.getExpression() == null && (getExpression() + "." + getName()).equals(parameterToArgumentMap.get(call.getName()))) ||
				(getExpression() == null && call.getExpression() != null && (call.getExpression() + "." + call.getName()).equals(parameterToArgumentMap.get(getName())));
	}

	public boolean identicalExpression(AbstractCall call) {
		return (getExpression() != null && call.getExpression() != null &&
				getExpression().equals(call.getExpression())) ||
				(getExpression() == null && call.getExpression() == null);
	}

	private boolean identicalExpressionAfterArgumentAddition(AbstractCall call, ReplacementInfo replacementInfo) {
		if(getExpression() != null && call.getExpression() != null) {
			int methodInvocationReplacements = 0;
			int argumentAdditionReplacements = 0;
			for(Replacement replacement : replacementInfo.getReplacements()) {
				if(replacement instanceof MethodInvocationReplacement) {
					if(getExpression().contains(replacement.getBefore()) && call.getExpression().contains(replacement.getAfter())) {
						methodInvocationReplacements++;
						MethodInvocationReplacement r = (MethodInvocationReplacement)replacement;
						AbstractCall callBefore = r.getInvokedOperationBefore();
						AbstractCall callAfter = r.getInvokedOperationAfter();
						Set<String> argumentIntersection = callBefore.argumentIntersection(callAfter);
						if(argumentIntersection.size() > 0 &&
								argumentIntersection.size() == Math.min(new LinkedHashSet<>(callBefore.arguments()).size(), new LinkedHashSet<>(callAfter.arguments()).size()) &&
								callBefore.arguments().size() != callAfter.arguments().size()) {
							argumentAdditionReplacements++;
						}
					}
				}
			}
			if(methodInvocationReplacements == argumentAdditionReplacements && methodInvocationReplacements > 0) {
				return true;
			}
		}
		return false;
	}

	private boolean identicalExpressionAfterTypeReplacements(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap) {
		if(getExpression() != null && call.getExpression() != null) {
			String expression1 = getExpression();
			String expression2 = call.getExpression();
			String expression1AfterReplacements = new String(expression1);
			Constants LANG1 = PathFileUtils.getLang(this.getLocationInfo().getFilePath());
			Constants LANG2 = PathFileUtils.getLang(call.getLocationInfo().getFilePath());
			for(Replacement replacement : replacementInfo.getReplacements()) {
				if(replacement.getType().equals(ReplacementType.TYPE) ||
						//allow only class names corresponding to static calls
						(replacement.getType().equals(ReplacementType.VARIABLE_NAME) && expressionCondition(expression1, expression2, replacementInfo, parameterToArgumentMap))) {
					if(replacement.getBefore().equals(expression1) && (replacement.getAfter().equals(expression2) ||
							(parameterToArgumentMap.containsKey(expression2) && replacement.getAfter().equals(parameterToArgumentMap.get(expression2))))) {
						return true;
					}
					expression1AfterReplacements = ReplacementUtil.performReplacement(expression1AfterReplacements, expression2, replacement.getBefore(), replacement.getAfter(), LANG1, LANG2);
				}
				else if(replacement instanceof MethodInvocationReplacement) {
					MethodInvocationReplacement methodInvocationReplacement = (MethodInvocationReplacement)replacement;
					AbstractCall before = methodInvocationReplacement.getInvokedOperationBefore();
					AbstractCall after = methodInvocationReplacement.getInvokedOperationAfter();
					if(before.identicalExpression(after) && before.equalArguments(after) && before.arguments.size() > 0) {
						if(expression1.equals(replacement.getBefore()) && expression2.equals(replacement.getAfter())) {
							return true;
						}
					}
					//a call with changed arguments nested within the expressions of calls with the same name, i.e., expect(await tabThrough(user, 9)).toEqual(...) ->
					//expect(await tabThrough(user, 10)).toEqual(...), but not $(picker).pickadate("picker").stop() -> $(pickatizedDateInput).pickadate("picker").start()
					if(identicalName(call) && before.identicalName(after) && before.identicalExpression(after) && !before.equalArguments(after) &&
							!expression1.equals(replacement.getBefore()) && expression1.contains(replacement.getBefore()) && expression2.contains(replacement.getAfter())) {
						expression1AfterReplacements = ReplacementUtil.performReplacement(expression1AfterReplacements, expression2, replacement.getBefore(), replacement.getAfter(), LANG1, LANG2);
					}
				}
				else if(replacement instanceof VariableReplacementWithMethodInvocation) {
					VariableReplacementWithMethodInvocation methodInvocationReplacement = (VariableReplacementWithMethodInvocation)replacement;
					AbstractCall invokedOperation = methodInvocationReplacement.getInvokedOperation();
					if(invokedOperation.actualString().contains("(")) {
						String subString = invokedOperation.actualString().substring(0, invokedOperation.actualString().indexOf("("));
						if(replacement.getBefore().startsWith(subString) && replacement.getAfter().startsWith(subString)) {
							if(replacement.getBefore().equals(expression1) && (replacement.getAfter().equals(expression2) ||
									(parameterToArgumentMap.containsKey(expression2) && replacement.getAfter().equals(parameterToArgumentMap.get(expression2))))) {
								return true;
							}
						}
					}
				}
			}
			if(expression1AfterReplacements.equals(expression2)) {
				return true;
			}
		}
		return false;
	}

	private boolean expressionCondition(String expression1, String expression2, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap) {
		if(Character.isUpperCase(expression1.charAt(0)) && Character.isUpperCase(expression2.charAt(0))) {
			return true;
		}
		else if(Character.isUpperCase(expression1.charAt(0)) && !Character.isUpperCase(expression2.charAt(0)) && parameterToArgumentMap.containsKey(expression2)) {
			return true;
		}
		int index1 = replacementInfo.getParameterNameList1().indexOf(expression1);
		int index2 = replacementInfo.getParameterNameList2().indexOf(expression2);
		if(index1 == index2 && index1 != -1) {
			return true;
		}
		return false;
	}

	public boolean staticInvokerExpressionReplaced(AbstractCall call, Set<Replacement> replacements) {
		if(getExpression() != null && call.getExpression() != null) {
			String expression1 = getExpression();
			String expression2 = call.getExpression();
			for(Replacement replacement : replacements) {
				if(replacement.getBefore().equals(expression1) && replacement.getAfter().equals(expression2)) {
					if(Character.isUpperCase(expression1.charAt(0)) && Character.isUpperCase(expression2.charAt(0))) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public boolean equalArgumentsExceptForAnonymousClassArguments(AbstractCall call) {
		List<String> arguments1 = arguments();
		List<String> arguments2 = call.arguments();
		if(arguments1.size() != arguments2.size())
			return false;
		int anonymousClassArguments1 = 0;
		int anonymousClassArguments2 = 0; 
		for(int i=0; i<arguments1.size(); i++) {
			String argument1 = arguments1.get(i);
			String argument2 = arguments2.get(i);
			boolean anonymousClassArgument1 = containsAnonymousClassDeclaration(argument1, LANG);
			if(anonymousClassArgument1) {
				anonymousClassArguments1++;
			}
			boolean anonymousClassArgument2 = containsAnonymousClassDeclaration(argument2, LANG);
			if(anonymousClassArgument2) {
				anonymousClassArguments2++;
			}
			if(!anonymousClassArgument1 || !anonymousClassArgument2) {
				if(!argument1.equals(argument2)) {
					return false;
				}
			}
		}
		return anonymousClassArguments1 == anonymousClassArguments2 && anonymousClassArguments1 > 0;
	}

	//a Java anonymous class prints its body on the next lines, while a TypeScript object literal without function bodies is printed on one line
	public static boolean containsAnonymousClassDeclaration(String s, Constants LANG) {
		return s.contains("{\n") || (LANG.equals(Constants.TYPESCRIPT) && s.contains("{ "));
	}

	public boolean equalArgumentsExceptForStringLiterals(AbstractCall call) {
		List<String> arguments1 = arguments();
		List<String> arguments2 = call.arguments();
		if(arguments1.size() != arguments2.size())
			return false;
		int stringLiterals1 = 0;
		int stringLiterals2 = 0;
		for(int i=0; i<arguments1.size(); i++) {
			String argument1 = arguments1.get(i);
			String argument2 = arguments2.get(i);
			boolean stringLiteral1 = isStringLiteral(argument1);
			if(stringLiteral1) {
				stringLiterals1++;
			}
			boolean stringLiteral2 = isStringLiteral(argument2);
			if(stringLiteral2) {
				stringLiterals2++;
			}
			if(!stringLiteral1 || !stringLiteral2) {
				if(!argument1.equals(argument2)) {
					return false;
				}
			}
		}
		return stringLiterals1 == stringLiterals2 && stringLiterals1 > 0;
	}

	public boolean isStringLiteral(String argument) {
		return (argument.startsWith("\"") && argument.endsWith("\"")) ||
				(argument.contains("(\"") && argument.endsWith("\")"));
	}

	public boolean equalArguments(AbstractCall call) {
		if(this instanceof MethodReference && call instanceof MethodReference) {
			if(!this.identicalName(call)) {
				return false;
			}
		}
		return equalArgumentsIgnoringWhitespace(call);
	}

	private boolean equalArgumentsIgnoringWhitespace(AbstractCall call) {
		if(arguments().equals(call.arguments())) {
			return true;
		}
		if(arguments().size() == call.arguments().size()) {
			int count = 0;
			for(int i=0; i<arguments().size(); i++) {
				String arg1 = arguments().get(i);
				String arg2 = call.arguments().get(i);
				String removeWhitespace1 = arg1.replace("\s", "").replace("\n", "").replace(",", "");
				String removeWhitespace2 = arg2.replace("\s", "").replace("\n", "").replace(",", "");
				if(removeWhitespace1.equals(removeWhitespace2)) {
					count++;
				}
			}
			return count == arguments().size() && count > 0;
		}
		return false;
	}

	public boolean reorderedArguments(AbstractCall call) {
		return arguments().size() > 1 && arguments().size() == call.arguments().size() &&
				!equalArgumentsIgnoringWhitespace(call) && arguments().containsAll(call.arguments());
	}

	public boolean identicalOrReplacedArguments(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap) {
		Set<Replacement> replacements = replacementInfo.getReplacements();
		List<UMLOperationBodyMapper> lambdaMappers = replacementInfo.getLambdaMappers();
		return identicalOrReplacedArguments(call, replacements, lambdaMappers, replacementInfo.getStatements1(), parameterToArgumentMap);
	}

	public boolean identicalOrReplacedArguments(AbstractCall call, Set<Replacement> replacements,
			List<UMLOperationBodyMapper> lambdaMappers, List<? extends AbstractCodeFragment> statements1, Map<String, String> parameterToArgumentMap) {
		List<String> arguments1 = arguments();
		List<String> arguments2 = call.arguments();
		if(arguments1.size() != arguments2.size())
			return false;
		if(this instanceof MethodReference && call instanceof MethodReference) {
			if(!this.identicalName(call)) {
				return false;
			}
		}
		for(int i=0; i<arguments1.size(); i++) {
			String argument1 = arguments1.get(i);
			String argument2 = arguments2.get(i);
			boolean argumentReplacement = false;
			for(Replacement replacement : replacements) {
				String before = replacement.getBefore();
				String after = replacement.getAfter();
				if(before.equals(argument1) &&	after.equals(argument2)) {
					argumentReplacement = true;
					break;
				}
				else if(argument1.contains(before) && argument2.contains(after)) {
					String before1 = argument1.substring(0, argument1.indexOf(before));
					String before2 = argument2.substring(0, argument2.indexOf(after));
					String after1 = argument1.substring(argument1.indexOf(before) + before.length(), argument1.length());
					String after2 = argument2.substring(argument2.indexOf(after) + after.length(), argument2.length());
					if(before1.equals(before2) && after1.equals(after2)) {
						argumentReplacement = true;
						break;
					}
				}
			}
			boolean lambdaReplacement = false;
			if(argument1.contains(LANG.LAMBDA_ARROW) && argument2.contains(LANG.LAMBDA_ARROW)) {
				for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
					if(lambdaMapper.nonMappedElementsT1() == 0 && lambdaMapper.nonMappedElementsT2() == 0) {
						lambdaReplacement = true;
						break;
					}
				}
			}
			boolean inline = false;
			for(AbstractCodeFragment statement1 : statements1) {
				VariableDeclaration vd = statement1.getVariableDeclaration(argument2);
				if(vd != null && vd.getInitializer() != null) {
					if(vd.getInitializer().getString().contains(argument1)) {
						inline = true;
						break;
					}
				}
			}
			boolean paramToArg = false;
			if(parameterToArgumentMap.containsKey(argument2) && parameterToArgumentMap.get(argument2).equals(argument1)) {
				paramToArg = true;
			}
			else if(parameterToArgumentMap.containsKey(argument1) && parameterToArgumentMap.get(argument1).equals(argument2)) {
				paramToArg = true;
			}
			if(!argument1.equals(argument2) && !argumentReplacement && !lambdaReplacement && !inline && !paramToArg)
				return false;
		}
		return true;
	}

	public boolean identicalOrConcatenatedArguments(AbstractCall call, Map<String, String> parameterToArgumentMap) {
		List<String> arguments1 = arguments();
		List<String> arguments2 = call.arguments();
		if(arguments1.size() != arguments2.size())
			return false;
		for(int i=0; i<arguments1.size(); i++) {
			String argument1 = arguments1.get(i);
			String argument2 = arguments2.get(i);
			boolean argumentConcatenated = false;
			if(argument1.contains(LANG.STRING_CONCATENATION) || argument2.contains(LANG.STRING_CONCATENATION)) {
				Set<String> tokens1 = new LinkedHashSet<String>(Arrays.asList(SPLIT_CONCAT_STRING_PATTERN.split(argument1)));
				Set<String> tokens2 = new LinkedHashSet<String>(Arrays.asList(SPLIT_CONCAT_STRING_PATTERN.split(argument2)));
				Set<String> intersection = new LinkedHashSet<String>(tokens1);
				intersection.retainAll(tokens2);
				int size = intersection.size();
				int threshold = Math.max(tokens1.size(), tokens2.size()) - size;
				if(size > 0 && size >= threshold) {
					argumentConcatenated = true;
				}
				if(concatenatedArgument(argument1, argument2, parameterToArgumentMap)) {
					argumentConcatenated = true;
				}
			}
			if(!argument1.equals(argument2) && !argumentConcatenated)
				return false;
		}
		return true;
	}

	private boolean concatenatedArgument(String s1, String s2, Map<String, String> parameterToArgumentMap) {
		if(s1.contains(LANG.STRING_CONCATENATION) && s2.contains(LANG.STRING_CONCATENATION)) {
			Set<String> tokens1 = new LinkedHashSet<String>(Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(s1)));
			Set<String> tokens2 = new LinkedHashSet<String>(Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(s2)));
			Set<String> intersection = new LinkedHashSet<String>(tokens1);
			intersection.retainAll(tokens2);
			return intersection.size() == Math.min(tokens1.size(), tokens2.size());
		}
		else if(s1.contains(LANG.STRING_CONCATENATION) && !s2.contains(LANG.STRING_CONCATENATION)) {
			List<String> tokens1 = Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(s1));
			StringBuilder concatenated = new StringBuilder();
			for(int i=0; i<tokens1.size(); i++) {
				String token = tokens1.get(i);
				if(token.startsWith("\"") && token.endsWith("\"") && token.length() >= 2) {
					concatenated.append(token.substring(1, token.length()-1));
				}
				else if(parameterToArgumentMap.containsKey(token)) {
					String value = parameterToArgumentMap.get(token);
					if(value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
						concatenated.append(value.substring(1, value.length()-1));
					}
				}
				else {
					concatenated.append(token);
				}
			}
			if(s2.contains(concatenated)) {
				return true;
			}
		}
		else if(!s1.contains(LANG.STRING_CONCATENATION) && s2.contains(LANG.STRING_CONCATENATION)) {
			List<String> tokens2 = Arrays.asList(StringBasedHeuristics.SPLIT_CONCAT_STRING_PATTERN.split(s2));
			StringBuilder concatenated = new StringBuilder();
			for(int i=0; i<tokens2.size(); i++) {
				String token = tokens2.get(i);
				if(token.startsWith("\"") && token.endsWith("\"") && token.length() >= 2) {
					concatenated.append(token.substring(1, token.length()-1));
				}
				else if(parameterToArgumentMap.containsKey(token)) {
					String value = parameterToArgumentMap.get(token);
					if(value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
						concatenated.append(value.substring(1, value.length()-1));
					}
				}
				else {
					concatenated.append(token);
				}
			}
			if(s1.contains(concatenated)) {
				return true;
			}
		}
		return false;
	}

	public boolean identicalOrWrappedArguments(AbstractCall call) {
		List<String> arguments1 = arguments();
		List<String> arguments2 = call.arguments();
		if(arguments1.size() != arguments2.size())
			return false;
		for(int i=0; i<arguments1.size(); i++) {
			String argument1 = arguments1.get(i);
			String argument2 = arguments2.get(i);
			boolean argumentWrapped = false;
			if(argument1.contains("(" + argument2 + ")") ||
					argument2.contains("(" + argument1 + ")")) {
				argumentWrapped = true;
			}
			if(!argument1.equals(argument2) && !argumentWrapped)
				return false;
		}
		return true;
	}

	public boolean allArgumentsReplaced(AbstractCall call, Set<Replacement> replacements) {
		int replacedArguments = 0;
		List<String> arguments1 = arguments();
		List<String> arguments2 = call.arguments();
		if(arguments1.size() == arguments2.size()) {
			for(int i=0; i<arguments1.size(); i++) {
				String argument1 = arguments1.get(i);
				String argument2 = arguments2.get(i);
				for(Replacement replacement : replacements) {
					if( (replacement.getBefore().equals(argument1) || argument1.contains(replacement.getBefore())) &&
							(replacement.getAfter().equals(argument2) || argument2.contains(replacement.getAfter())) ) {
						replacedArguments++;
						break;
					}
				}
			}
		}
		return replacedArguments > 0 && replacedArguments == arguments1.size();
	}

	public boolean allArgumentsReplaced(AbstractCall call, Set<Replacement> replacements, Map<String, String> parameterToArgumentMap) {
		int replacedArguments = 0;
		List<String> arguments1 = arguments();
		List<String> arguments2 = call.arguments();
		if(arguments1.size() == arguments2.size()) {
			for(int i=0; i<arguments1.size(); i++) {
				String argument1 = arguments1.get(i);
				String argument2 = arguments2.get(i);
				for(Replacement replacement : replacements) {
					if( (replacement.getBefore().equals(argument1) || replacement.getBefore().equals(parameterToArgumentMap.get(argument1))) &&
							(replacement.getAfter().equals(argument2) || replacement.getAfter().equals(parameterToArgumentMap.get(argument2))) ) {
						replacedArguments++;
						break;
					}
				}
			}
		}
		return replacedArguments > 0 && replacedArguments == arguments1.size();
	}

	public boolean renamedWithIdenticalExpressionAndArguments(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap, double distance,
			java.util.function.BooleanSupplier matchPairOfRemovedAddedOperationsWithIdenticalBodySupplier, boolean argumentsWithVariableDeclarationMapping) {
		//the operations with identical bodies are searched only when the receivers do not decide, evaluated once
		Boolean[] matchPairOfRemovedAddedOperationsWithIdenticalBodyValue = new Boolean[1];
		java.util.function.BooleanSupplier matchPairOfRemovedAddedOperationsWithIdenticalBody = () -> {
			if(matchPairOfRemovedAddedOperationsWithIdenticalBodyValue[0] == null) {
				matchPairOfRemovedAddedOperationsWithIdenticalBodyValue[0] = matchPairOfRemovedAddedOperationsWithIdenticalBodySupplier.getAsBoolean();
			}
			return matchPairOfRemovedAddedOperationsWithIdenticalBodyValue[0];
		};
		boolean identicalOrReplacedArguments = identicalOrReplacedArguments(call, replacementInfo, Collections.emptyMap());
		Set<Replacement> replacements = replacementInfo.getReplacements();
		boolean allArgumentsReplaced = allArgumentsReplaced(call, replacements);
		boolean nameMatch = false;
		if(this.arguments.size() > call.arguments.size()) {
			for(String arg : this.arguments) {
				String argWithoutQuotes = arg;
				if(arg.startsWith("\"") && arg.endsWith("\"")) {
					argWithoutQuotes = arg.substring(1, arg.length()-1);
				}
				if(call.getName().equals(this.getName() + argWithoutQuotes)) {
					nameMatch = true;
					break;
				}
			}
		}
		else {
			for(String arg : call.arguments) {
				String argWithoutQuotes = arg;
				if(arg.startsWith("\"") && arg.endsWith("\"")) {
					argWithoutQuotes = arg.substring(1, arg.length()-1);
				}
				if(this.getName().equals(call.getName() + argWithoutQuotes)) {
					nameMatch = true;
					break;
				}
			}
		}
		//the search of the operations with identical bodies is the most expensive condition, so it is evaluated last
		return !identicalName(call) &&
				(equalArguments(call) || reorderedArguments(call) || (allArgumentsReplaced && compatibleName(call, distance)) || (identicalOrReplacedArguments && !allArgumentsReplaced) || argumentsWithVariableDeclarationMapping ||
				(nameMatch && argumentIntersection(call).size() > 0) ||
				//an argument needs several replacements, i.e., this._updateSyncState(this._failedSyncCount >= T ? "ERROR" : "RECONNECTING", {...}) -> this.updateSyncState(this.failedSyncCount >= T ? SyncState.Error : SyncState.Reconnecting, {...}) (matrix-js-sdk 17dc1bda)
				(!allArgumentsReplaced && equalArgumentsAfterReplacements(call, replacements))) &&
				(identicalExpression(call, replacementInfo, parameterToArgumentMap) || (thisReceiverDropped(call) && matchPairOfRemovedAddedOperationsWithIdenticalBody.getAsBoolean())) &&
				((getExpression() != null && call.getExpression() != null) || matchPairOfRemovedAddedOperationsWithIdenticalBody.getAsBoolean());
	}

	//a method called on this replaced by a function called without a receiver, or the reverse, i.e., this.maybeReplace(...) -> replaceNode(...) (babel f9480b52)
	private boolean thisReceiverDropped(AbstractCall call) {
		return (LANG.THIS.equals(getExpression()) && call.getExpression() == null) ||
				(getExpression() == null && call.LANG.THIS.equals(call.getExpression()));
	}

	public boolean variableDeclarationInitializersRenamedWithIdenticalArguments(AbstractCall call) {
		return this.coverage.equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL) &&
				call.coverage.equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL) &&
				getExpression() != null && call.getExpression() != null &&
				!identicalName(call) && (equalArguments(call) || reorderedArguments(call) || this.arguments().size() == 0 || call.arguments().size() == 0);
	}

	//the arguments become identical after the replacements found within them, i.e., x ? A::IN : A::OUT -> x ? B::C::IN : B::C::OUT
	private boolean equalArgumentsAfterReplacements(AbstractCall call, Set<Replacement> replacements) {
		if(this.arguments.size() != call.arguments.size() || replacements.isEmpty()) {
			return false;
		}
		for(int i=0; i<this.arguments.size(); i++) {
			String argument1 = this.arguments.get(i);
			for(Replacement replacement : replacements) {
				argument1 = ReplacementUtil.performReplacement(argument1, replacement.getBefore(), replacement.getAfter());
			}
			if(!argument1.equals(call.arguments.get(i))) {
				return false;
			}
		}
		return true;
	}

	public boolean renamedWithDifferentExpressionAndIdenticalArguments(AbstractCall call, Set<Replacement> replacements, Map<String, String> parameterToArgumentMap) {
		boolean expressionBecomesArgument = false;
		int commonTokens = 0;
		if(this.getExpression() != null && call.getExpression() == null && call.arguments().contains(this.getExpression())) {
			expressionBecomesArgument = true;
			String[] tokens1 = LeafType.splitCamelCase(this.getName());
			String[] tokens2 = LeafType.splitCamelCase(call.getName());
			for(String token1 : tokens1) {
				for(String token2 : tokens2) {
					if(token1.equals(token2)) {
						commonTokens++;
					}
				}
			}
		}
		else if(this.getExpression() == null && call.getExpression() != null && this.arguments().contains(call.getExpression())) {
			expressionBecomesArgument = true;
			String[] tokens1 = LeafType.splitCamelCase(this.getName());
			String[] tokens2 = LeafType.splitCamelCase(call.getName());
			for(String token1 : tokens1) {
				for(String token2 : tokens2) {
					if(token1.equals(token2)) {
						commonTokens++;
					}
				}
			}
		}
		return (oneNameContainsTheOther(call) || (expressionBecomesArgument && commonTokens > 1)) &&
				this.arguments.size() > 0 && call.arguments.size() > 0 && (equalArguments(call) || reorderedArguments(call) ||
				argumentIntersectionSize(call, replacements, parameterToArgumentMap) == Math.min(this.arguments.size(), call.arguments.size()) ||
				equalArgumentsAfterReplacements(call, replacements)) &&
				((this.getExpression() == null && call.getExpression() != null) || (call.getExpression() == null && this.getExpression() != null));
	}

	public boolean renamedWithNoExpressionAndArgumentIntersection(AbstractCall call, Set<Replacement> replacements, Map<String, String> parameterToArgumentMap, boolean possiblyRenamedBasedOnClassDiff) {
		int argumentIntersectionSize = argumentIntersection(call).size();
		return (oneNameContainsTheOther(call) || (possiblyRenamedBasedOnClassDiff && (equalArguments(call) || commonTokens(call, false)))) &&
				(this.getExpression() == null && call.getExpression() == null) &&
				this.arguments.size() > 0 && call.arguments.size() > 0 &&
				(argumentIntersectionSize >= Math.floor(Math.min(this.arguments.size(), call.arguments.size())/2) ||
				(argumentIntersectionSize > 0 && this.getName().equals("super") && call.getName().equals("super")) ||
				argumentIntersectionSize(call, replacements, parameterToArgumentMap) == Math.min(this.arguments.size(), call.arguments.size()));
	}

	private boolean oneNameContainsTheOther(AbstractCall call) {
		return this.getName().contains(call.getName()) || call.getName().contains(this.getName());
	}

	private boolean oneNameContainsTheOtherLowerCase(AbstractCall call) {
		return this.getName().contains(call.getName()) || call.getName().contains(this.getName()) ||
				this.getName().toLowerCase().contains(call.getName().toLowerCase()) ||
				call.getName().toLowerCase().contains(this.getName().toLowerCase());
	}

	public boolean renamedWithIdenticalArgumentsAndNoExpression(AbstractCall call, double distance, List<UMLOperationBodyMapper> lambdaMappers) {
		boolean allExactLambdaMappers = lambdaMappers.size() > 0;
		for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
			if(!lambdaMapper.allMappingsAreExactMatches()) {
				allExactLambdaMappers = false;
				break;
			}
		}
		return getExpression() == null && call.getExpression() == null &&
				!identicalName(call) &&
				(compatibleName(call, distance) || allExactLambdaMappers) &&
				(equalArguments(call) || reorderedArguments(call));
	}

	public boolean renamedWithIdenticalExpressionAndDifferentArguments(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap, double distance, List<UMLOperationBodyMapper> lambdaMappers) {
		return renamedWithIdenticalExpressionAndDifferentArguments(call, replacementInfo, parameterToArgumentMap, distance, lambdaMappers, () -> false);
	}

	//matchingRemovedAddedOperations: the calls are of an operation removed and of an operation added in the same class, evaluated last as it searches the model
	public boolean renamedWithIdenticalExpressionAndDifferentArguments(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap, double distance, List<UMLOperationBodyMapper> lambdaMappers, BooleanSupplier matchingRemovedAddedOperations) {
		boolean allExactLambdaMappers = lambdaMappers.size() > 0;
		for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
			if(!lambdaMapper.allMappingsAreExactMatches()) {
				allExactLambdaMappers = false;
				break;
			}
		}
		if(LANG.equals(Constants.PYTHON)) distance = 0;
		return getExpression() != null && call.getExpression() != null &&
				identicalExpression(call, replacementInfo, parameterToArgumentMap) &&
				!equalArguments(call) &&
				!this.argumentContainsAnonymousClassDeclaration() && !call.argumentContainsAnonymousClassDeclaration() &&
				(this.argumentContainsLambda() == call.argumentContainsLambda() || this.identicalName(call)) &&
				(normalizedNameDistance(call) <= distance || commonNameTokensExceptForOne(call) || allExactLambdaMappers || (this.methodNameContainsArgumentName() && call.methodNameContainsArgumentName()) || argumentIntersectionContainsClassInstanceCreation(call) ||
						matchingRemovedAddedOperations.getAsBoolean());
	}

	private boolean commonNameTokensExceptForOne(AbstractCall call) {
		if(this.getName().equals("assertFalse") && call.getName().equals("assertEquals"))
			return true;
		if(this.getName().equals("assertTrue") && call.getName().equals("assertEquals"))
			return true;
		String[] tokens1 = LeafType.splitCamelCase(this.getName());
		String[] tokens2 = LeafType.splitCamelCase(call.getName());
		if(tokens1.length == tokens2.length) {
			int commonTokens = 0;
			int indexOfUnmatched = -1;
			for(int i=0; i<tokens1.length; i++) {
				if(tokens1[i].equals(tokens2[i])) {
					commonTokens++;
				}
				else {
					indexOfUnmatched = i;
				}
			}
			return commonTokens > 0 && commonTokens + 1 == tokens1.length && indexOfUnmatched == 0 && this.arguments.size() == call.arguments.size();
		}
		if(tokens1.length > tokens2.length) {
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
			return commonTokens > 0 && commonTokens + 1 == tokens1.length;
		}
		return false;
	}

	private boolean compatibleName(AbstractCall call, double distance) {
		if(normalizedNameDistance(call) <= distance) {
			return true;
		}
		return compatibleName(call, false);
	}

	private boolean commonTokens(AbstractCall call, boolean strict) {
		String[] tokens1 = LeafType.splitCamelCase(this.getName());
		String[] tokens2 = LeafType.splitCamelCase(call.getName());
		if(tokens1.length == 1 && tokens2.length == 1 && tokens1[0].contains("_") && tokens2[0].contains("_")) {
			tokens1 = this.getName().split("_");
			tokens2 = call.getName().split("_");
		}
		int commonTokens = 0;
		for(String token1 : tokens1) {
			for(String token2 : tokens2) {
				if(token1.equals(token2)) {
					commonTokens++;
				}
			}
		}
		if(commonTokens == Math.min(tokens1.length, tokens2.length)) {
			return true;
		}
		if(!strict) {
			int commonTokensInSamePosition = 0;
			if(tokens1.length == tokens2.length) {
				for(int i=0; i<tokens1.length; i++) {
					String token1 = tokens1[i];
					String token2 = tokens2[i];
					if(token1.equals("set") && token2.equals("get"))
						return false;
					else if(token1.equals("get") && token2.equals("set"))
						return false;
					if(token1.equals(token2) && !token1.equals("set") && !token1.equals("get") && !token1.equals("add"))
						commonTokensInSamePosition++;
				}
			}
			if(commonTokensInSamePosition > 1 && commonTokensInSamePosition >= tokens1.length - 1) {
				return true;
			}
		}
		return false;
	}

	public boolean compatibleName(AbstractCall call, boolean strict) {
		if(commonTokens(call, strict)) {
			return true;
		}
		if(this.loggerExpression() && call.loggerExpression() && this.getExpression().equals(call.getExpression())) {
			if(this.matchesLogName() && call.matchesLogName()) {
				if(this.arguments().size() == call.arguments().size() && this.arguments().size() == 1) {
					String argument1 = this.arguments().get(0);
					String argument2 = call.arguments().get(0);
					List<String> words1 = extractWords(argument1);
					List<String> words2 = extractWords(argument2);
					int commonWords = 0;
					if(words1.size() <= words2.size()) {
						int index = 0;
						for(String word1 : words1) {
							if(words2.contains(word1)) {
								commonWords++;
							}
							if(word1.equals(words2.get(index) + "ing") || words2.get(index).equals(word1 + "ing")) {
								commonWords++;
							}
							index++;
						}
					}
					else {
						int index = 0;
						for(String word2 : words2) {
							if(words1.contains(word2)) {
								commonWords++;
							}
							if(word2.equals(words1.get(index) + "ing") || words1.get(index).equals(word2 + "ing")) {
								commonWords++;
							}
							index++;
						}
					}
					if(commonWords >= Math.max(words1.size(), words2.size())/2) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static List<String> extractWords(String argument) {
		String[] initialWords = argument.split("\\s");
		List<String> finalWords = new ArrayList<>();
		for(String word : initialWords) {
			//remove " : . , from the beginning and end of the string
			String w = word.replaceAll("^\"|\"$", "").replaceAll("^\\.|\\.$", "").replaceAll("^\\:|\\:$", "").replaceAll("^\\,|\\,$", "");
			if(!w.equals("+") && !w.equals("")) {
				finalWords.add(w);
			}
		}
		return finalWords;
	}

	private boolean argumentIntersectionContainsClassInstanceCreation(AbstractCall call) {
		for(String argument : argumentIntersection(call)) {
			if(argument.startsWith("new ")) {
				return true;
			}
		}
		return false;
	}

	private boolean argumentContainsAnonymousClassDeclaration() {
		for(String argument : arguments) {
			if(containsAnonymousClassDeclaration(argument, LANG)) {
				return true;
			}
		}
		return false;
	}

	private boolean argumentContainsLambda() {
		for(String argument : arguments) {
			if(argument.contains(LANG.LAMBDA_ARROW)) {
				return true;
			}
		}
		return false;
	}

	public boolean methodNameContainsArgumentName() {
		for(String argument : arguments) {
			if(getName().toLowerCase().endsWith(argument.toLowerCase())) {
				return true;
			}
		}
		return false;
	}

	private boolean onlyArgumentsChanged(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap, boolean varArgsParameter) {
		return identicalExpression(call, replacementInfo, parameterToArgumentMap) &&
				identicalName(call) &&
				!equalArguments(call) &&
				(arguments().size() != call.arguments().size() || varArgsParameter);
	}

	public boolean identicalWithOnlyChangesInAnonymousClassArguments(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap) {
		return identicalExpression(call, replacementInfo, parameterToArgumentMap) &&
				identicalName(call) && !equalArguments(call) &&
				arguments().size() == call.arguments().size() &&
				equalArgumentsExceptForAnonymousClassArguments(call);
	}

	public boolean identicalWithMergedArguments(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap, boolean varArgsParameter) {
		if(onlyArgumentsChanged(call, replacementInfo, parameterToArgumentMap, varArgsParameter)) {
			List<String> updatedArguments1 = new ArrayList<String>(this.arguments);
			Map<String, Set<Replacement>> commonVariableReplacementMap = new LinkedHashMap<String, Set<Replacement>>();
			for(Replacement replacement : replacementInfo.getReplacements()) {
				if(replacement.getType().equals(ReplacementType.VARIABLE_NAME)) {
					String key = replacement.getAfter();
					if(commonVariableReplacementMap.containsKey(key)) {
						commonVariableReplacementMap.get(key).add(replacement);
						int index = updatedArguments1.indexOf(replacement.getBefore());
						if(index != -1) {
							updatedArguments1.remove(index);
						}
					}
					else {
						Set<Replacement> r = new LinkedHashSet<Replacement>();
						r.add(replacement);
						commonVariableReplacementMap.put(key, r);
						int index = updatedArguments1.indexOf(replacement.getBefore());
						if(index != -1) {
							updatedArguments1.remove(index);
							updatedArguments1.add(index, key);
						}
					}
				}
			}
			if(updatedArguments1.equals(call.arguments)) {
				for(String key : commonVariableReplacementMap.keySet()) {
					Set<Replacement> r = commonVariableReplacementMap.get(key);
					if(r.size() > 1) {
						replacementInfo.removeReplacements(r);
						Set<String> mergedVariables = new LinkedHashSet<String>();
						for(Replacement replacement : r) {
							mergedVariables.add(replacement.getBefore());
						}
						MergeVariableReplacement merge = new MergeVariableReplacement(mergedVariables, key);
						replacementInfo.addReplacement(merge);
					}
				}
				return true;
			}
		}
		return false;
	}

	public boolean identicalWithDifferentNumberOfArguments(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap, boolean varArgsParameter) {
		if(onlyArgumentsChanged(call, replacementInfo, parameterToArgumentMap, varArgsParameter)) {
			int argumentIntersectionSize = argumentIntersectionSize(call, replacementInfo.getReplacements(), parameterToArgumentMap);
			if(argumentIntersectionSize > 0 || arguments().size() == 0 || call.arguments().size() == 0) {
				return true;
			}
		}
		return false;
	}

	public boolean identicalWithDifferentNumberOfArguments(AbstractCall call) {
		if(identicalExpression(call) &&
				identicalName(call) &&
				!equalArguments(call) &&
				arguments().size() != call.arguments().size()) {
			int argumentIntersectionSize = argumentIntersection(call).size();
			if(argumentIntersectionSize > 0 || arguments().size() == 0 || call.arguments().size() == 0) {
				return true;
			}
		}
		return false;
	}

	public boolean inlinedStatementBecomesAdditionalArgument(AbstractCall call, Set<Replacement> replacements, AbstractCodeFragment statement1, List<? extends AbstractCodeFragment> statements) {
		boolean argumentCondition = false;
		if(this.arguments.size() < call.arguments.size()) {
			argumentCondition = true;
		}
		else if(this.arguments.size() <= call.arguments.size() && this.getCoverage().equals(call.getCoverage())) {
			argumentCondition = true;
		}
		else if(this.arguments.size() <= call.arguments.size() && statement1.expressionIsWrappedInTheInitializerOfVariableDeclaration(this.getString()) &&
				call.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL)) {
			boolean matchFound = false;
			for(AbstractCodeFragment statement : statements) {
				AbstractCall parentCall = statement.invocationCoveringEntireFragment();
				AbstractCall parentCall1 = statement1.invocationCoveringEntireFragment();
				if(parentCall != null && parentCall1 != null && statement.getVariableDeclarations().size() > 0 && statement1.getVariableDeclarations().size() > 0) {
					VariableDeclaration v = statement.getVariableDeclarations().get(0);
					VariableDeclaration v1 = statement1.getVariableDeclarations().get(0);
					if(v.getVariableName().equals(v1.getVariableName())) {
						break;
					}
					if(parentCall.identicalName(parentCall1) && parentCall.identicalExpression(parentCall1) && v.getScope().overlaps(v1.getScope())) {
						matchFound = true;
						break;
					}
				}
			}
			if(!matchFound) {
				argumentCondition = true;
			}
		}
		if(identicalName(call) && argumentCondition && this.argumentIntersection(call).size() > 0) {
			int matchedArguments = 0;
			Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<>();
			Replacement initializerReplacement = null;
			for(String arg : call.arguments) {
				if(this.arguments.contains(arg)) {
					matchedArguments++;
				}
				else {
					for(AbstractCodeFragment statement : statements) {
						if(statement.getVariableDeclarations().size() > 0) {
							VariableDeclaration variableDeclaration = statement.getVariableDeclarations().get(0);
							if(variableDeclaration.getInitializer() != null) {
								if(arg.equals(variableDeclaration.getInitializer().getExpression()) || arg.endsWith(LANG.LAMBDA_ARROW + variableDeclaration.getInitializer().getExpression()) ||
										classInstanceCreationToCreationReference(variableDeclaration.getInitializer(), arg)) {
									matchedArguments++;
									additionallyMatchedStatements1.add(statement);
									initializerReplacement = new CompositeReplacement(variableDeclaration.getInitializer().getExpression(), arg, additionallyMatchedStatements1, Collections.emptySet());
									break;
								}
							}
						}
					}
				}
			}
			if(matchedArguments == call.arguments.size()) {
				if(additionallyMatchedStatements1.size() > 0) {
					if(initializerReplacement != null) {
						replacements.add(initializerReplacement);
					}
					else {
						CompositeReplacement r = new CompositeReplacement(this.actualString(), call.actualString(), additionallyMatchedStatements1, Collections.emptySet());
						replacements.add(r);
					}
				}
				return true;
			}
		}
		return false;
	}

	private boolean classInstanceCreationToCreationReference(AbstractExpression initializer, String replacedExpression) {
		AbstractCall creation = initializer.creationCoveringEntireFragment();
		if(creation instanceof ObjectCreation) {
			UMLType type = ((ObjectCreation)creation).getType();
			if(replacedExpression.startsWith(type + LANG.METHOD_REFERENCE + "new")) {
				return true;
			}
		}
		return false;
	}

	public boolean identicalWithInlinedStatements(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap, List<AbstractCodeFragment> statements) {
		if(identicalExpression(call, replacementInfo, parameterToArgumentMap) && identicalName(call)) {
			if(this.arguments.size() == call.arguments.size()) {
				Set<Replacement> newReplacements = new LinkedHashSet<Replacement>();
				Set<AbstractCodeFragment> additionallyMatchedStatements1 = new LinkedHashSet<>();
				for(int i=0; i<this.arguments.size(); i++) {
					String arg1 = this.arguments.get(i);
					String arg2 = call.arguments.get(i);
					if(!arg1.equals(arg2)) {
						boolean matchingInlineFound = false;
						for(AbstractCodeFragment statement : statements) {
							if(statement.getVariableDeclarations().size() > 0) {
								VariableDeclaration variableDeclaration = statement.getVariableDeclarations().get(0);
								if(variableDeclaration.getVariableName().equals(arg1) && variableDeclaration.getInitializer() != null) {
									AbstractCall statementCall = variableDeclaration.getInitializer().invocationCoveringEntireFragment();
									if(variableDeclaration.getInitializer().getExpression().equals(arg2)) {
										matchingInlineFound = true;
										if(statementCall != null) {
											Replacement r = new VariableReplacementWithMethodInvocation(arg1, variableDeclaration.getInitializer().getExpression(), statementCall, Direction.VARIABLE_TO_INVOCATION);
											newReplacements.add(r);
										}
										else {
											Replacement r = new Replacement(arg1, variableDeclaration.getInitializer().getExpression(), ReplacementType.VARIABLE_NAME);
											newReplacements.add(r);
										}
										additionallyMatchedStatements1.add(statement);
										break;
									}
									if(statementCall != null) {
										String actualString = statementCall.actualString();
										if(arg2.contains(actualString) || actualString.contains(arg2)) {
											matchingInlineFound = true;
											Replacement r = new VariableReplacementWithMethodInvocation(arg1, variableDeclaration.getInitializer().getExpression(), statementCall, Direction.VARIABLE_TO_INVOCATION);
											newReplacements.add(r);
											additionallyMatchedStatements1.add(statement);
											break;
										}
										if(actualString.contains(".") && arg2.contains(".") &&
												actualString.substring(actualString.indexOf(".")).equals(arg2.substring(arg2.indexOf(".")))) {
											matchingInlineFound = true;
											Replacement r = new VariableReplacementWithMethodInvocation(arg1, variableDeclaration.getInitializer().getExpression(), statementCall, Direction.VARIABLE_TO_INVOCATION);
											newReplacements.add(r);
											additionallyMatchedStatements1.add(statement);
											String invoker = actualString.substring(0, actualString.indexOf("."));
											if(invoker.equals(statementCall.getExpression())) {
												String arg2Invoker = arg2.substring(0, arg2.indexOf("."));
												Replacement rename = new Replacement(invoker, arg2Invoker, ReplacementType.VARIABLE_NAME);
												newReplacements.add(rename);
											}
											break;
										}
									}
								}
							}
						}
						if(!matchingInlineFound) {
							return false;
						}
					}
				}
				for(Replacement r : newReplacements) {
					if(!replacementInfo.getReplacements().contains(r)) {
						replacementInfo.addReplacement(r);
					}
				}
				if(additionallyMatchedStatements1.size() > 0) {
					CompositeReplacement r = new CompositeReplacement(this.actualString(), call.actualString(), additionallyMatchedStatements1, Collections.emptySet());
					replacementInfo.addReplacement(r);
				}
				return true;
			}
		}
		return false;
	}

	//a Kotlin extension call and the static call having the receiver as first argument, i.e., source.buffer() -> Okio.buffer(source)
	//the static call can be in a Java file, i.e., Java to Kotlin migration
	public boolean identicalWithExpressionMovedToStaticCallArgument(AbstractCall call, List<AbstractCall> invocations1, List<AbstractCall> invocations2) {
		if(!identicalName(call))
			return false;
		return expressionMovedToStaticCallArgument(this, call, invocations1, invocations2) || expressionMovedToStaticCallArgument(call, this, invocations2, invocations1);
	}

	private static boolean expressionMovedToStaticCallArgument(AbstractCall extensionCall, AbstractCall staticCall, List<AbstractCall> extensionInvocations, List<AbstractCall> staticInvocations) {
		if(!PathFileUtils.isKotlinFile(extensionCall.getLocationInfo().getFilePath()))
			return false;
		String receiver = extensionCall.getExpression();
		String type = staticCall.getExpression();
		if(receiver == null || type == null || staticCall.arguments().size() != extensionCall.arguments().size() + 1)
			return false;
		//the static call is invoked on a type name, i.e., Okio or okio.Okio, and not on the result of a call
		int simpleNameStart = type.lastIndexOf('.') + 1;
		if(simpleNameStart >= type.length() || !Character.isUpperCase(type.charAt(simpleNameStart)) || type.indexOf('(') != -1)
			return false;
		String argument = staticCall.arguments().get(0);
		//anonymous objects with the same declaration header are compared separately, as anonymous class diffs
		boolean sameReceiver = argument.equals(receiver) ||
				(argument.contains("{\n") && receiver.contains("{\n") && argument.substring(0, argument.indexOf("{\n")).equals(receiver.substring(0, receiver.indexOf("{\n")))) ||
				nestedExpressionMovedToStaticCallArgument(receiver, argument, extensionInvocations, staticInvocations);
		return sameReceiver && staticCall.arguments().subList(1, staticCall.arguments().size()).equals(extensionCall.arguments());
	}

	//the receiver is also an extension call replacing a static call, i.e., socket.source().buffer() -> Okio.buffer(Okio.source(socket))
	private static boolean nestedExpressionMovedToStaticCallArgument(String receiver, String argument, List<AbstractCall> extensionInvocations, List<AbstractCall> staticInvocations) {
		for(AbstractCall extensionCall : extensionInvocations) {
			if(extensionCall.actualString().equals(receiver)) {
				for(AbstractCall staticCall : staticInvocations) {
					if(staticCall.actualString().equals(argument) && extensionCall.identicalName(staticCall) &&
							expressionMovedToStaticCallArgument(extensionCall, staticCall, extensionInvocations, staticInvocations)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	//JavaScript str.match(regex) and regex.exec(str) return the same result for a regex without the g flag, so the receiver and the argument swap,
	//and the regex may be extracted, i.e., location.match(/\b([A-Z]{1,5})\d{1,4}[A-Z]?\b/) -> ROOM_CODE_COMPACT_PATTERN.exec(location)
	public boolean regexMatchSwappedWithExec(AbstractCall call) {
		if(!LANG.equals(Constants.TYPESCRIPT) || getExpression() == null || call.getExpression() == null || arguments().size() != 1 || call.arguments().size() != 1) {
			return false;
		}
		boolean matchToExec = getName().equals("match") && call.getName().equals("exec");
		boolean execToMatch = getName().equals("exec") && call.getName().equals("match");
		if(!matchToExec && !execToMatch) {
			return false;
		}
		String string1 = matchToExec ? getExpression() : arguments().get(0);
		String regex1 = matchToExec ? arguments().get(0) : getExpression();
		String string2 = matchToExec ? call.arguments().get(0) : call.getExpression();
		String regex2 = matchToExec ? call.getExpression() : call.arguments().get(0);
		return string1.equals(string2) && (regex1.equals(regex2) || regex1.startsWith("/") || regex2.startsWith("/"));
	}

	public boolean identicalWithExpressionArgumentSwap(AbstractCall call) {
		if(getExpression() != null && call.getExpression() != null && (identicalName(call) || oneNameContainsTheOtherLowerCase(call))) {
			int argumentIndex1 = arguments().indexOf(call.getExpression());
			int argumentIndex2 = call.arguments().indexOf(getExpression());
			if(argumentIndex1 != -1 && argumentIndex2 != -1 && argumentIndex1 == argumentIndex2) {
				Set<String> argumentIntersection = argumentIntersection(call);
				if(argumentIntersection.size() == arguments().size()-1 && argumentIntersection.size() == call.arguments().size()-1) {
					return true;
				}
			}
		}
		else if(getExpression() == null && call.getExpression() != null && (identicalName(call) || oneNameContainsTheOtherLowerCase(call))) {
			int argumentIndex1 = arguments().indexOf(call.getExpression());
			if(argumentIndex1 != -1) {
				Set<String> argumentIntersection = argumentIntersection(call);
				if(argumentIntersection.size() == arguments().size()-1 && argumentIntersection.size() == call.arguments().size()) {
					return true;
				}
			}
		}
		else if(getExpression() != null && call.getExpression() == null && (identicalName(call) || oneNameContainsTheOtherLowerCase(call))) {
			int argumentIndex2 = call.arguments().indexOf(getExpression());
			if(argumentIndex2 != -1) {
				Set<String> argumentIntersection = argumentIntersection(call);
				if(argumentIntersection.size() == arguments().size() && argumentIntersection.size() == call.arguments().size()-1) {
					return true;
				}
			}
		}
		return false;
	}

	public boolean identical(AbstractCall call, ReplacementInfo replacementInfo, Map<String, String> parameterToArgumentMap, List<UMLOperationBodyMapper> lambdaMappers) {
		return identicalExpression(call, replacementInfo, parameterToArgumentMap) &&
				identicalName(call) &&
				(equalArguments(call) || onlyLambdaArgumentsDiffer(call, lambdaMappers));
	}

	private boolean onlyLambdaArgumentsDiffer(AbstractCall call, List<UMLOperationBodyMapper> lambdaMappers) {
		if(lambdaMappers.size() > 0) {
			List<String> arguments1 = arguments();
			List<String> arguments2 = call.arguments();
			if(arguments1.size() == arguments2.size()) {
				for(int i=0; i<arguments1.size(); i++) {
					String argument1 = arguments1.get(i);
					String argument2 = arguments2.get(i);
					if(argument1.contains(LANG.LAMBDA_ARROW) && argument2.contains(LANG.LAMBDA_ARROW)) {
						for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
							if(lambdaMapper.nonMappedElementsT1() > 0 && lambdaMapper.nonMappedElementsT2() > 0 &&
									!lambdaMapper.containsCallToExtractedMethod() && !lambdaMapper.containsCallToInlinedMethod()) {
								return false;
							}
						}
					}
					else if(!argument1.equals(argument2)) {
						return false;
					}
				}
				return true;
			}
		}
		return false;
	}

	public Set<String> argumentIntersection(AbstractCall call) {
		List<String> args1 = preprocessArguments(arguments());
		List<String> args2 = preprocessArguments(call.arguments());
		Set<String> argumentIntersection = new LinkedHashSet<String>(args1);
		argumentIntersection.retainAll(args2);
		return argumentIntersection;
	}

	private List<String> preprocessArguments(List<String> arguments) {
		List<String> args = new ArrayList<String>();
		for(String arg : arguments) {
			if(arg.contains("\n")) {
				args.add(arg.substring(0, arg.indexOf("\n")));
			}
			else {
				if(LANG.equals(Constants.KOTLIN) && arg.contains(LANG.ASSIGNMENT)) {
					String afterAssignment = arg.substring(arg.indexOf(LANG.ASSIGNMENT) + LANG.ASSIGNMENT.length(), arg.length());
					args.add(afterAssignment);
				}
				else {
					args.add(arg);
				}
			}
		}
		return args;
	}

	protected int argumentIntersectionSize(AbstractCall call, Set<Replacement> replacements, Map<String, String> parameterToArgumentMap) {
		Set<String> argumentIntersection = argumentIntersection(call);
		int argumentIntersectionSize = argumentIntersection.size();
		for(String parameter : parameterToArgumentMap.keySet()) {
			String argument = parameterToArgumentMap.get(parameter);
			if(arguments().contains(argument) &&
					call.arguments().contains(parameter)) {
				argumentIntersectionSize++;
			}
		}
		for(Replacement r : replacements) {
			int index1 = arguments().indexOf(r.getBefore());
			int index2 = call.arguments().indexOf(r.getAfter());
			if(index1 == -1 && arguments().contains(r.getBefore() + ".length")) {
				index1 = arguments().indexOf(r.getBefore() + ".length");
			}
			if(index2 == -1 && call.arguments().contains(r.getAfter() + ".length")) {
				index2 = call.arguments().indexOf(r.getAfter() + ".length");
			}
			if(index2 == -1) {
				String argumentized = new String(r.getAfter());
				for(String key : parameterToArgumentMap.keySet()) {
					String value = parameterToArgumentMap.get(key);
					if(argumentized.contains(value) && !argumentized.equals(value) && !value.isEmpty()) {
						argumentized = ReplacementUtil.performReplacement(argumentized, value, key);
					}
				}
				index2 = call.arguments().indexOf(argumentized);
			}
			if(index1 != -1 && index2 != -1) {
				if(arguments().size() == call.arguments().size()) {
					if(index1 == index2) {
						argumentIntersectionSize++;
					}
				}
				else {
					argumentIntersectionSize++;
				}
			}
		}
		if(call.arguments().size() < this.arguments().size()) {
			for(String s2 : call.arguments()) {
				if(s2.startsWith("\"") && s2.endsWith("\"") && s2.length() > 2) {
					String value2 = s2.substring(1, s2.length()-1);
					for(String s1 : arguments()) {
						if(s1.startsWith("\"") && s1.endsWith("\"") && s1.length() > 2) {
							String value1 = s1.substring(1, s1.length()-1);
							if(value2.contains(value1)) {
								argumentIntersectionSize++;
								break;
							}
						}
					}
				}
			}
		}
		return argumentIntersectionSize;
	}

	private int argumentIsStatement(String statement) {
		if(statement.endsWith(LANG.STATEMENT_TERMINATION)) {
			int index = 0;
			for(String argument : arguments()) {
				if(argument.equals(LANG.TRUE) || argument.equals(LANG.FALSE) || argument.equals(LANG.NULL)) {
					return -1;
				}
				if(equalsIgnoringExtraParenthesis(argument, statement.substring(0, statement.length()-LANG.STATEMENT_TERMINATION.length()))) {
					return index;
				}
				index++;
			}
		}
		return -1;
	}

	private int argumentIsExpression(String expression) {
		if(!expression.endsWith(LANG.STATEMENT_TERMINATION)) {
			//statement is actually an expression
			int index = 0;
			for(String argument : arguments()) {
				if(argument.equals(LANG.TRUE) || argument.equals(LANG.FALSE) || argument.equals(LANG.NULL)) {
					return -1;
				}
				if(equalsIgnoringExtraParenthesis(argument, expression)) {
					return index;
				}
				index++;
			}
		}
		return -1;
	}

	private int argumentIsReturned(String statement) {
		if(statement.startsWith(LANG.RETURN_SPACE)) {
			int index = 0;
			for(String argument : arguments()) {
				if(argument.equals(LANG.TRUE) || argument.equals(LANG.FALSE) || argument.equals(LANG.NULL)) {
					return -1;
				}
				if(statement.endsWith(LANG.STATEMENT_TERMINATION) && equalsIgnoringExtraParenthesis(argument, statement.substring(LANG.RETURN_SPACE.length(), statement.length()-LANG.STATEMENT_TERMINATION.length()))) {
					return index;
				}
				index++;
			}
		}
		return -1;
	}

	private int argumentIsThrown(String statement) {
		if(statement.startsWith(LANG.THROW_SPACE)) {
			int index = 0;
			for(String argument : arguments()) {
				if(argument.equals(LANG.TRUE) || argument.equals(LANG.FALSE) || argument.equals(LANG.NULL)) {
					return -1;
				}
				if(equalsIgnoringExtraParenthesis(argument, statement.substring(LANG.THROW_SPACE.length(), statement.length()-LANG.STATEMENT_TERMINATION.length()))) {
					return index;
				}
				index++;
			}
		}
		return -1;
	}

	private int argumentIsWrappedInExceptionAndThrown(String statement) {
		if(statement.startsWith(LANG.THROW_SPACE)) {
			String removeThrowFromStatement = statement.substring(LANG.THROW_SPACE.length(), statement.length()-LANG.STATEMENT_TERMINATION.length());
			int index = 0;
			for(String argument : arguments()) {
				if(argument.equals(LANG.TRUE) || argument.equals(LANG.FALSE) || argument.equals(LANG.NULL)) {
					return -1;
				}
				if(argument.startsWith("()" + LANG.LAMBDA_ARROW))
					argument = argument.substring(("()" + LANG.LAMBDA_ARROW).length());
				if(removeThrowFromStatement.contains("(" + argument + ")")) {
					removeThrowFromStatement = removeThrowFromStatement.replace("(" + argument + ")", "");
					if(removeThrowFromStatement.startsWith("new ") && removeThrowFromStatement.endsWith("Exception")) {
						return index;
					}
				}
				index++;
			}
		}
		return -1;
	}

	private boolean indexCondition(String statement, int index) {
		return (arguments().size() <= 2 && (index == 0 || this.getName().equals(LANG.ASSERT_THROWS) || this.getName().startsWith("assume") || "Assert".equals(this.getExpression()))) || (statement.contains(LANG.TERNARY_CONDITION) && statement.contains(LANG.TERNARY_ELSE));
	}

	public Replacement makeReplacementForAllArgumentsReturned(String statement, VariableDeclarationContainer containerWithReturnStatement) {
		if(LANG.equals(Constants.TYPESCRIPT) && statement.startsWith(LANG.RETURN_SPACE) && containerWithReturnStatement instanceof UMLOperation operation) {
			String s2 = statement.substring(LANG.RETURN_SPACE.length(), statement.length()-LANG.STATEMENT_TERMINATION.length());
			//the printed object literal has no trailing comma, i.e., f(id, { a, b }) -> return { id, metadata: { a, b } };
			String s1 = "{" + String.join(",", arguments) + "}";
			String removeWhitespace1 = s1.replaceAll("\\s", "");
			String removeWhitespace2 = s2.replaceAll("\\s", "");
			if(removeWhitespace1.equals(removeWhitespace2)) {
				return new Replacement(arguments().toString(), s2,
						ReplacementType.ARGUMENT_REPLACED_WITH_RETURN_EXPRESSION);
			}
			String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(removeWhitespace1, removeWhitespace2);
			String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(removeWhitespace1, removeWhitespace2);
			if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty() && operation.getReturnParameter() != null) {
				int beginIndexS1 = removeWhitespace1.indexOf(commonPrefix) + commonPrefix.length();
				int endIndexS1 = removeWhitespace1.lastIndexOf(commonSuffix);
				String diff1 = beginIndexS1 > endIndexS1 ? "" :	removeWhitespace1.substring(beginIndexS1, endIndexS1);
				int beginIndexS2 = removeWhitespace2.indexOf(commonPrefix) + commonPrefix.length();
				int endIndexS2 = removeWhitespace2.lastIndexOf(commonSuffix);
				String diff2 = beginIndexS2 > endIndexS2 ? "" :	removeWhitespace2.substring(beginIndexS2, endIndexS2);
				UMLType returnType = operation.getReturnParameter().getType();
				if(diff1.isEmpty()) {
					if(match(returnType, diff2)) {
						return new Replacement(arguments().toString(), s2,
								ReplacementType.ARGUMENT_REPLACED_WITH_RETURN_EXPRESSION);
					}
				}
				else if(diff2.isEmpty()) {
					if(match(returnType, diff1)) {
						return new Replacement(arguments().toString(), s2,
								ReplacementType.ARGUMENT_REPLACED_WITH_RETURN_EXPRESSION);
					}
				}
			}
			
		}
		return null;
	}

	private static boolean match(UMLType returnType, String diff) {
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
		return false;
	}

	public Replacement makeReplacementForReturnedArgument(String statement) {
		int index = -1;
		if((index = argumentIsReturned(statement)) != -1 && indexCondition(statement, index)) {
			String arg = statement.substring(LANG.RETURN_SPACE.length(), statement.length()-LANG.STATEMENT_TERMINATION.length());
			return new Replacement(arguments().get(index), arg,
					ReplacementType.ARGUMENT_REPLACED_WITH_RETURN_EXPRESSION);
		}
		else if((index = argumentIsThrown(statement)) != -1 && indexCondition(statement, index)) {
			String arg = statement.substring(LANG.THROW_SPACE.length(), statement.length()-LANG.STATEMENT_TERMINATION.length());
			return new Replacement(arguments().get(index), arg,
					ReplacementType.ARGUMENT_REPLACED_WITH_THROW_EXPRESSION);
		}
		else if((index = argumentIsWrappedInExceptionAndThrown(statement)) != -1 && indexCondition(statement, index)) {
			String arg = statement.substring(LANG.THROW_SPACE.length(), statement.length()-LANG.STATEMENT_TERMINATION.length());
			return new Replacement(arguments().get(index), arg,
					ReplacementType.ARGUMENT_REPLACED_WITH_THROW_EXPRESSION);
		}
		else if((index = argumentIsStatement(statement)) != -1 && indexCondition(statement, index)) {
			String arg = statement.substring(0, statement.length()-LANG.STATEMENT_TERMINATION.length());
			return new Replacement(arguments().get(index), arg,
					ReplacementType.ARGUMENT_REPLACED_WITH_STATEMENT);
		}
		else if((index = argumentIsExpression(statement)) != -1 && indexCondition(statement, index) && !statement.contains(LANG.METHOD_REFERENCE)) {
			return new Replacement(arguments().get(index), statement,
					ReplacementType.ARGUMENT_REPLACED_WITH_EXPRESSION);
		}
		return null;
	}

	public Replacement makeReplacementForWrappedCall(String statement, ReplacementInfo info) {
		int index = -1;
		if((index = argumentIsReturned(statement)) != -1 && indexCondition(statement, index)) {
			String arg = statement.substring(LANG.RETURN_SPACE.length(), statement.length()-LANG.STATEMENT_TERMINATION.length());
			for(Replacement r : info.getReplacements()) {
				if(r.getType().equals(ReplacementType.VARIABLE_REPLACED_WITH_LAMBDA) && r.getAfter().equals(arg)) {
					return null;
				}
			}
			return new Replacement(arg, arguments().get(index),
					ReplacementType.ARGUMENT_REPLACED_WITH_RETURN_EXPRESSION);
		}
		else if((index = argumentIsThrown(statement)) != -1 && indexCondition(statement, index)) {
			String arg = statement.substring(LANG.THROW_SPACE.length(), statement.length()-LANG.STATEMENT_TERMINATION.length());
			return new Replacement(arg, arguments().get(index),
					ReplacementType.ARGUMENT_REPLACED_WITH_THROW_EXPRESSION);
		}
		else if((index = argumentIsStatement(statement)) != -1 && indexCondition(statement, index)) {
			String arg = statement.substring(0, statement.length()-LANG.STATEMENT_TERMINATION.length());
			return new Replacement(arg, arguments().get(index),
					ReplacementType.ARGUMENT_REPLACED_WITH_STATEMENT);
		}
		else if((index = argumentIsExpression(statement)) != -1 && indexCondition(statement, index)) {
			return new Replacement(statement, arguments().get(index),
					ReplacementType.ARGUMENT_REPLACED_WITH_EXPRESSION);
		}
		return null;
	}

	public Replacement makeReplacementForWrappedLambda(String statement) {
		if(argumentIsLambdaStatement(statement) && (arguments().size() == 1 || (statement.contains(LANG.TERNARY_CONDITION) && statement.contains(LANG.TERNARY_ELSE)))) {
			return new Replacement(statement.substring(0, statement.length()-LANG.STATEMENT_TERMINATION.length()), arguments().get(0),
					ReplacementType.ARGUMENT_REPLACED_WITH_EXPRESSION);
		}
		return null;
	}

	private boolean argumentIsLambdaStatement(String statement) {
		if(statement.endsWith(LANG.STATEMENT_TERMINATION)) {
			for(String argument : arguments()) {
				if(equalsIgnoringLambdaArrow(argument, statement.substring(0, statement.length()-LANG.STATEMENT_TERMINATION.length()))) {
					return true;
				}
			}
		}
		return false;
	}

	private int argumentIsAssigned(String statement) {
		if(statement.contains(LANG.ASSIGNMENT) && statement.endsWith(LANG.STATEMENT_TERMINATION)) {
			int index = 0;
			for(String argument : arguments()) {
				if(equalsIgnoringExtraParenthesis(argument, statement.substring(statement.indexOf(LANG.ASSIGNMENT) + LANG.ASSIGNMENT.length(), statement.length()-LANG.STATEMENT_TERMINATION.length()))) {
					return index;
				}
				index++;
			}
		}
		return -1;
	}

	private boolean expressionIsAssigned(String statement) {
		if(statement.contains(LANG.ASSIGNMENT) && statement.endsWith(LANG.STATEMENT_TERMINATION) && expression != null) {
			if(equalsIgnoringExtraParenthesis(expression, statement.substring(statement.indexOf(LANG.ASSIGNMENT) + LANG.ASSIGNMENT.length(), statement.length()-LANG.STATEMENT_TERMINATION.length()))) {
				return true;
			}
		}
		return false;
	}

	//JavaScript: object.name = value; replaced with object._set('name', value);
	private boolean assignedPropertyPassedAsArgument(String statement, int index) {
		if(LANG.equals(Constants.TYPESCRIPT) && arguments().size() == 2 && index == 1) {
			String leftHandSide = statement.substring(0, statement.indexOf(LANG.ASSIGNMENT)).trim();
			if(leftHandSide.contains(".")) {
				String name = leftHandSide.substring(leftHandSide.lastIndexOf(".") + 1);
				String firstArgument = arguments().get(0).trim();
				return firstArgument.equals("'" + name + "'") || firstArgument.equals("\"" + name + "\"") || firstArgument.equals("`" + name + "`");
			}
		}
		return false;
	}

	public Replacement makeReplacementForAssignedArgument(String statement) {
		int index = argumentIsAssigned(statement);
		if(index >= 0 && (arguments().size() == 1 || (statement.contains(LANG.TERNARY_CONDITION) && statement.contains(LANG.TERNARY_ELSE)) || assignedPropertyPassedAsArgument(statement, index))) {
			return new Replacement(statement.substring(statement.indexOf(LANG.ASSIGNMENT) + LANG.ASSIGNMENT.length(), statement.length()-LANG.STATEMENT_TERMINATION.length()),
					arguments().get(index), ReplacementType.ARGUMENT_REPLACED_WITH_RIGHT_HAND_SIDE_OF_ASSIGNMENT_EXPRESSION);
		}
		return null;
	}

	public Replacement makeReplacementForAssignedExpression(String statement) {
		if(expressionIsAssigned(statement)) {
			return new Replacement(statement.substring(statement.indexOf(LANG.ASSIGNMENT) + LANG.ASSIGNMENT.length(), statement.length()-LANG.STATEMENT_TERMINATION.length()),
					expression, ReplacementType.EXPRESSION_REPLACED_WITH_RIGHT_HAND_SIDE_OF_ASSIGNMENT_EXPRESSION);
		}
		return null;
	}

	//the second string is the first one within parentheses
	private static boolean isParenthesized(String s, String parenthesized) {
		return parenthesized.length() == s.length() + 2 && parenthesized.charAt(0) == '(' && parenthesized.endsWith(")") && parenthesized.startsWith(s, 1);
	}

	private boolean equalsIgnoringExtraParenthesis(String s1, String s2) {
		if(s1.equals(s2))
			return true;
		if(isParenthesized(s1, s2) || isParenthesized(s2, s1))
			return true;
		if(s1.contains(".<") && !s2.contains(".<")) {
			String s1WithoutGenerics = s1.substring(0, s1.indexOf(".<") + 1) + s1.substring(s1.indexOf(">") + 1, s1.length());
			if(s1WithoutGenerics.equals(s2))
				return true;
		}
		if(s2.contains(".<") && !s1.contains(".<")) {
			String s2WithoutGenerics = s2.substring(0, s2.indexOf(".<") + 1) + s2.substring(s2.indexOf(">") + 1, s2.length());
			if(s2WithoutGenerics.equals(s1))
				return true;
		}
		if(s1.contains(LANG.METHOD_REFERENCE) && !s2.contains(LANG.METHOD_REFERENCE)) {
			String methodReferenceName = s1.substring(s1.indexOf(LANG.METHOD_REFERENCE) + 2, s1.length());
			if(s2.endsWith(methodReferenceName + "()")) {
				return true;
			}
			if(methodReferenceName.equals("new")) {
				String type = s1.substring(0, s1.indexOf(LANG.METHOD_REFERENCE));
				if(s2.startsWith("new " + type)) {
					return true;
				}
			}
		}
		if(s2.contains(LANG.METHOD_REFERENCE) && !s1.contains(LANG.METHOD_REFERENCE)) {
			String methodReferenceName = s2.substring(s2.indexOf(LANG.METHOD_REFERENCE) + 2, s2.length());
			if(s1.endsWith(methodReferenceName + "()")) {
				return true;
			}
			if(methodReferenceName.equals("new")) {
				String type = s2.substring(0, s2.indexOf(LANG.METHOD_REFERENCE));
				if(s1.startsWith("new " + type)) {
					return true;
				}
			}
		}
		if(LANG.equals(Constants.TYPESCRIPT)) {
			String removeWhitespace1 = s1.replace("\s", "").replace("\n", "").replace(",", "");
			String removeWhitespace2 = s2.replace("\s", "").replace("\n", "").replace(",", "");
			if(removeWhitespace1.equals(removeWhitespace2)) {
				return true;
			}
			String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(removeWhitespace1, removeWhitespace2);
			String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(removeWhitespace1, removeWhitespace2);
			if(!commonPrefix.isEmpty() && !commonSuffix.isEmpty()) {
				int beginIndexS1 = removeWhitespace1.indexOf(commonPrefix) + commonPrefix.length();
				int endIndexS1 = removeWhitespace1.lastIndexOf(commonSuffix);
				String diff1 = beginIndexS1 > endIndexS1 ? "" :	removeWhitespace1.substring(beginIndexS1, endIndexS1);
				int beginIndexS2 = removeWhitespace2.indexOf(commonPrefix) + commonPrefix.length();
				int endIndexS2 = removeWhitespace2.lastIndexOf(commonSuffix);
				String diff2 = beginIndexS2 > endIndexS2 ? "" :	removeWhitespace2.substring(beginIndexS2, endIndexS2);
				if(diff1.startsWith(LANG.THIS_DOT) || diff2.startsWith(LANG.THIS_DOT)) {
					return true;
				}
			}
		}
		//the strings with the same reserved tokens are compared token by token
		if(!ReplacementUtil.sameReservedTokens(s1, s2)) {
			return false;
		}
		String[] tokens1 = LeafType.splitCamelCase(s1);
		String[] tokens2 = LeafType.splitCamelCase(s2);
		List<String> tokenList1 = new ArrayList<String>();
		for(String token : tokens1) {
			if(token.contains("(") && !token.contains("()")) {
				String prefix = token.substring(0, token.indexOf("("));
				String suffix = token.substring(token.indexOf("(")+1, token.length());
				tokenList1.add(prefix);
				tokenList1.add(suffix);
			}
			else {
				tokenList1.add(token);
			}
		}
		List<String> tokenList2 = new ArrayList<String>();
		for(String token : tokens2) {
			if(token.contains("(") && !token.contains("()")) {
				String prefix = token.substring(0, token.indexOf("("));
				String suffix = token.substring(token.indexOf("(")+1, token.length());
				tokenList2.add(prefix);
				tokenList2.add(suffix);
			}
			else {
				tokenList2.add(token);
			}
		}
		int commonTokens = 0;
		for(int i=0; i<tokenList1.size(); i++) {
			String tokenI = tokenList1.get(i);
			for(int j=i; j<tokenList2.size(); j++) {
				String tokenJ = tokenList2.get(j);
				if(tokenI.equals(tokenJ) || tokenI.toLowerCase().equals(tokenJ.toLowerCase())) {
					commonTokens++;
					break;
				}
			}
		}
		return commonTokens >= Math.min(tokenList1.size(), tokenList2.size());
	}

	private static boolean equalsIgnoringLambdaArrow(String s1, String s2) {
		if(s1.equals(s2))
			return true;
		String arrowS1 = "() -> " + s1;
		if(arrowS1.equals(s2))
			return true;
		String arrowS2 = "() -> " + s2;
		if(arrowS2.equals(s1))
			return true;
		return false;
	}

	protected void update(AbstractCall newCall, String oldExpression, String newExpression) {
		newCall.numberOfArguments = this.numberOfArguments;
		if(this.expression != null && this.expression.equals(oldExpression)) {
			newCall.expression = LANG.referencedValue(newExpression);
		}
		else {
			newCall.expression = this.expression;
		}
		newCall.arguments = new ArrayList<String>();
		for(String argument : this.arguments) {
			newCall.arguments.add(
				ReplacementUtil.performReplacement(argument, oldExpression, newExpression));
		}
	}
	public Set<String> callChainIntersection(AbstractCall call) {
		if(this instanceof OperationInvocation && call instanceof OperationInvocation) {
			return ((OperationInvocation)this).callChainIntersection((OperationInvocation)call);
		}
		return Collections.emptySet();
	}

	public boolean isAssertion() {
		return getName().startsWith("assert") || getName().equals("fail") || getName().startsWith("expect");
	}

	public enum StatementCoverageType {
		NONE, ONLY_CALL, RETURN_CALL, THROW_CALL, CAST_CALL, VARIABLE_DECLARATION_INITIALIZER_CALL;
	}
}
