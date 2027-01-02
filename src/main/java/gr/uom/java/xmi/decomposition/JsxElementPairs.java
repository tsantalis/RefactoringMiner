package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.api.RefactoringMinerTimedOutException;

import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper.ReplacementInfo;
import gr.uom.java.xmi.decomposition.replacement.JsxElementReplacement;
import gr.uom.java.xmi.diff.CallTreeNode;
import gr.uom.java.xmi.diff.JsxElementDiff;

/**
 * The elements of the caller replaced with the elements of an extracted component, i.e.,
 * {@code <View style={card}><Text>{item.name}</Text></View>} replaced with {@code <ClassCard item={item} />}
 * calling {@code function ClassCard({ item })}, which returns the element.
 * The elements of all calls are paired together, so that each call of a component replacing duplicated code gets its own original element.
 */
public class JsxElementPairs {
	private final List<JsxElementPair> pairs = new ArrayList<>();

	private record StatementElement(AbstractCodeFragment statement, JsxElement element) {
	}

	//the pair with more parts in common is better, then the pair with fewer added and removed parts, and then the pair first in the source code
	private record JsxElementPair(JsxElement call, StatementElement original, StatementElement returned, JsxElementDiff diff) implements Comparable<JsxElementPair> {
		private static final Comparator<JsxElementPair> ORDER = Comparator.comparingInt((JsxElementPair pair) -> -pair.diff.commonParts())
				.thenComparingInt(pair -> pair.diff.addedParts())
				.thenComparingInt(pair -> pair.diff.removedParts())
				.thenComparingInt(pair -> pair.call.getLocationInfo().getStartOffset())
				.thenComparingInt(pair -> pair.returned.element.getLocationInfo().getStartOffset())
				.thenComparingInt(pair -> pair.original.element.getLocationInfo().getStartOffset());

		public int compareTo(JsxElementPair other) {
			return ORDER.compare(this, other);
		}

		//the same original element is in both pairs, unless one pair leaves the element of the other without a counterpart,
		//i.e., the nested element in <View style={backdrop}><Pressable style={card}>...</Pressable></View> replaced with {card} in <View style={backdrop}>{card}</View>,
		//where const card = (<Pressable style={card}>...</Pressable>)
		private boolean conflictsWith(JsxElementPair other) {
			LocationInfo location = original.element.getLocationInfo();
			LocationInfo otherLocation = other.original.element.getLocationInfo();
			if(location.equals(otherLocation)) {
				return true;
			}
			return location.subsumes(otherLocation) ? !diff.isRemoved(otherLocation) : otherLocation.subsumes(location) && !other.diff.isRemoved(location);
		}

		private void map(UMLOperationBodyMapper operationBodyMapper, VariableDeclarationContainer caller1, UMLOperation component) throws RefactoringMinerTimedOutException {
			//the statements are mapped, when the component returns the entire element returned by the caller
			boolean entireStatements = textAround(original).equals(textAround(returned));
			AbstractCodeFragment fragment1 = entireStatements ? original.statement : original.element.asLeafExpression();
			AbstractCodeFragment fragment2 = entireStatements ? returned.statement : returned.element.asLeafExpression();
			LocationInfo location1 = original.element.getLocationInfo();
			LocationInfo location2 = returned.element.getLocationInfo();
			for(AbstractCodeMapping mapping : new ArrayList<>(operationBodyMapper.getMappings())) {
				//the nested element without a counterpart in the returned element may be mapped to another element of the component, i.e., the element stored in const card
				boolean within1 = location1.subsumes(mapping.getFragment1().getLocationInfo()) && !diff.isRemoved(mapping.getFragment1().getLocationInfo());
				boolean within2 = location2.subsumes(mapping.getFragment2().getLocationInfo());
				if(mapping.getFragment2() == returned.statement || within1 != within2) {
					operationBodyMapper.removeMapping(mapping);
				}
			}
			LeafMapping mapping = new LeafMapping(fragment1, fragment2, caller1, component);
			if(!diff.isEmpty()) {
				mapping.addReplacement(new JsxElementReplacement(diff));
			}
			mapping.addLambdaMappers(lambdaMappers(operationBodyMapper));
			operationBodyMapper.getParameterToArgumentMap2().ifPresent(map -> operationBodyMapper.getArgumentization().argumentize(fragment2, map));
			operationBodyMapper.addMapping(mapping);
			operationBodyMapper.getNonMappedLeavesT2().remove(returned.statement);
		}

		private static String textAround(StatementElement element) {
			return element.statement.getString().replace(element.element.getString(), "");
		}

		//the functions in the corresponding attributes and children, i.e., onPress={() => {...}}
		private List<UMLOperationBodyMapper> lambdaMappers(UMLOperationBodyMapper operationBodyMapper) throws RefactoringMinerTimedOutException {
			ReplacementInfo info = new ReplacementInfo("", "", List.of(), List.of(), List.of(), List.of());
			for(Pair<LocationInfo, LocationInfo> expressions : diff.pairedExpressions()) {
				List<LambdaExpressionObject> lambdas1 = lambdasWithin(original.statement, expressions.getLeft());
				List<LambdaExpressionObject> lambdas2 = lambdasWithin(returned.statement, expressions.getRight());
				if(lambdas1.size() == lambdas2.size()) {
					for(int i=0; i<lambdas1.size(); i++) {
						//the statements of the functions may be mapped already without mapping the functions
						LocationInfo lambda2 = lambdas2.get(i).getLocationInfo();
						List<AbstractCodeMapping> mapped = operationBodyMapper.getMappings().stream().filter(mapping -> lambda2.subsumes(mapping.getFragment2().getLocationInfo())).toList();
						mapped.forEach(operationBodyMapper::removeMapping);
						int lambdaMappers = info.getLambdaMappers().size();
						ReplacementAlgorithm.processLambdas(lambdas1.get(i), lambdas2.get(i), info, operationBodyMapper, true);
						if(info.getLambdaMappers().size() == lambdaMappers) {
							mapped.forEach(operationBodyMapper::addMapping);
						}
					}
				}
			}
			return info.getLambdaMappers();
		}

		private static List<LambdaExpressionObject> lambdasWithin(AbstractCodeFragment statement, LocationInfo location) {
			return statement.getLambdas().stream().filter(lambda -> location.subsumes(lambda.getLocationInfo())).toList();
		}
	}

	//caller calls the component, and it is the changed caller, or another component extracted from it, to which the arguments of the caller are passed
	private JsxElementPairs(VariableDeclarationContainer caller1, VariableDeclarationContainer caller2, VariableDeclarationContainer caller, UMLOperation component, Map<String, String> argumentsOfCaller) {
		//the elements in a nested function of the caller belong to that function, i.e., renderRoomCard in IndoorMapModal renamed to RoomCard (soen390-commit-and-pray 8ff0c40e)
		List<StatementElement> originals = replacedElements(caller1, caller2).stream().filter(original -> nestedOperations(caller1).stream()
				.noneMatch(nested -> nested.getLocationInfo().subsumes(original.element.getLocationInfo()))).toList();
		List<StatementElement> returnedElements = returnedElements(component);
		List<JsxElementPair> candidates = new ArrayList<>();
		for(StatementElement calling : elements(caller).values()) {
			JsxElement call = calling.element;
			if(!call.calls(component)) {
				continue;
			}
			Map<String, String> parameterToArgumentMap = call.parameterToArgumentMap(component);
			parameterToArgumentMap.replaceAll((parameter, argument) -> JsxElement.replaceNames(argument, argumentsOfCaller));
			addExtractedVariables(parameterToArgumentMap, component, caller1);
			for(StatementElement returned : returnedElements) {
				JsxElement element2 = returned.element.withArguments(parameterToArgumentMap, component.getParameterNameList());
				for(StatementElement original : originals) {
					if(original.element.getTag().equals(element2.getTag())) {
						JsxElementDiff diff = new JsxElementDiff(original.element, element2);
						if(diff.hasMoreCommonThanAddedParts()) {
							candidates.add(new JsxElementPair(call, original, returned, diff));
						}
					}
				}
			}
		}
		Collections.sort(candidates);
		for(JsxElementPair candidate : candidates) {
			if(pairs.stream().noneMatch(pair -> pair.conflictsWith(candidate) || (pair.call == candidate.call && pair.returned == candidate.returned))) {
				pairs.add(candidate);
			}
		}
	}

	//maps the elements returned by the called component with the elements the call replaces in the original caller
	public static void map(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper callerMapper, CallTreeNode node) throws RefactoringMinerTimedOutException {
		if(!(node.getInvocation() instanceof JsxElement element)) {
			return;
		}
		UMLOperation component = node.getInvokedOperation();
		VariableDeclarationContainer caller = node.getParent() != null ? node.getOriginalOperation() : callerMapper.getContainer2();
		JsxElementPairs elementPairs = new JsxElementPairs(callerMapper.getContainer1(), callerMapper.getContainer2(), caller, component, argumentsPassedTo(node.getParent()));
		for(JsxElementPair pair : elementPairs.pairs) {
			if(pair.call.getLocationInfo().equals(element.getLocationInfo())) {
				pair.map(operationBodyMapper, callerMapper.getContainer1(), component);
			}
		}
	}

	//the variables of the component, whose value is an expression of the original caller, i.e., const textColor = isDark ? '#ffffff' : '#000000' extracted from
	//<Text style={{ color: isDark ? '#ffffff' : '#000000' }}>
	private static void addExtractedVariables(Map<String, String> parameterToArgumentMap, UMLOperation component, VariableDeclarationContainer caller1) {
		for(AbstractCodeFragment statement : statements(component)) {
			for(VariableDeclaration declaration : statement.getVariableDeclarations()) {
				if(declaration.getInitializer() != null && !declaration.getInitializer().getVariables().isEmpty()) {
					String value = JsxElement.replaceNames(declaration.getInitializer().getString(), parameterToArgumentMap);
					if(statements(caller1).stream().anyMatch(statement1 -> statement1.getVariableDeclarations().isEmpty() && statement1.getString().contains(value))) {
						parameterToArgumentMap.putIfAbsent(declaration.getVariableName(), value);
					}
				}
			}
		}
	}

	//the component variables with an unmapped declaration, which hold no added code, as their value is an expression of the original caller,
	//or they stand for the values in which the elements replaced with the same component differ,
	//i.e., dotColor = isStart ? '#4CAF50' : '#2196F3' for the two copies of <View style={[styles.roomBtnDot, { backgroundColor: '#4CAF50' }]} /> (hotfixinprod e512fb92)
	public static int variablesWithoutAddedCode(UMLOperationBodyMapper operationBodyMapper, JsxElementDiff diff) {
		Set<String> names = new HashSet<>();
		for(String value : diff.changedValues()) {
			names.addAll(JsxElement.names(value));
		}
		Map<String, String> extractedVariables = new LinkedHashMap<>(operationBodyMapper.getParameterToArgumentMap2().orElse(Map.of()));
		extractedVariables.keySet().removeIf(name -> !operationBodyMapper.getContainer2().getParameterNameList().contains(name));
		addExtractedVariables(extractedVariables, operationBodyMapper.getOperation2(), operationBodyMapper.getContainer1());
		names.addAll(extractedVariables.keySet());
		int variables = 0;
		for(AbstractCodeFragment leaf2 : operationBodyMapper.getNonMappedLeavesT2()) {
			if(leaf2.countableStatement() && leaf2.getVariableDeclarations().stream().anyMatch(declaration -> names.contains(declaration.getVariableName()))) {
				variables++;
			}
		}
		return variables;
	}

	//the parameters of a component mapped to the arguments in terms of the variables of the original caller
	private static Map<String, String> argumentsPassedTo(CallTreeNode node) {
		if(node == null) {
			return Map.of();
		}
		Map<String, String> arguments = node.getInvocation().parameterToArgumentMap(node.getInvokedOperation());
		Map<String, String> argumentsOfCaller = argumentsPassedTo(node.getParent());
		arguments.replaceAll((parameter, argument) -> JsxElement.replaceNames(argument, argumentsOfCaller));
		return arguments;
	}

	//the element replaces everything the statement returned, i.e., return <CollapsedSearchBar onOpen={() => setExpanded(true)} />;
	//and not a part of an element which stays in the caller, i.e., return (<Card title="Sessions"><SessionBody session={session} /></Card>);
	static boolean isOutermostElement(JsxElement element, AbstractCodeFragment statement) {
		Map<LocationInfo, StatementElement> elements = new LinkedHashMap<>();
		addElements(statement, elements);
		return elements.containsKey(element.getLocationInfo()) &&
				elements.keySet().stream().noneMatch(location -> !location.equals(element.getLocationInfo()) && location.subsumes(element.getLocationInfo()));
	}

	//the elements calling a component, i.e., <ClassCard item={item} />, in the statement and the functions in it, i.e., renderItem={({ item }) => (<ClassCard item={item} />)}
	public static List<JsxElement> componentCalls(AbstractCodeFragment statement) {
		Map<LocationInfo, StatementElement> elements = new LinkedHashMap<>();
		addElements(statement, elements);
		return componentCalls(elements);
	}

	public static List<JsxElement> componentCalls(VariableDeclarationContainer container) {
		return componentCalls(elements(container));
	}

	private static List<JsxElement> componentCalls(Map<LocationInfo, StatementElement> elements) {
		return elements.values().stream().map(StatementElement::element).filter(JsxElement::isComponent).toList();
	}

	private static Map<LocationInfo, StatementElement> elements(VariableDeclarationContainer container) {
		Map<LocationInfo, StatementElement> elements = new LinkedHashMap<>();
		for(AbstractCodeFragment statement : statements(container)) {
			addElements(statement, elements);
		}
		return elements;
	}

	private static void addElements(AbstractCodeFragment statement, Map<LocationInfo, StatementElement> elements) {
		for(JsxElement element : statement.getJsxElements()) {
			elements.putIfAbsent(element.getLocationInfo(), new StatementElement(statement, element));
		}
		for(LambdaExpressionObject lambda : statement.getLambdas()) {
			for(AbstractCodeFragment lambdaStatement : statements(lambda)) {
				addElements(lambdaStatement, elements);
			}
		}
	}

	private static List<UMLOperation> nestedOperations(VariableDeclarationContainer container) {
		return container instanceof UMLOperation operation ? operation.getNestedOperations() : List.of();
	}

	private static List<AbstractCodeFragment> statements(VariableDeclarationContainer container) {
		List<AbstractCodeFragment> statements = new ArrayList<>();
		if(container.getBody() != null) {
			CompositeStatementObject body = container.getBody().getCompositeStatement();
			statements.addAll(body.getLeaves());
			for(CompositeStatementObject innerNode : body.getInnerNodes()) {
				statements.addAll(innerNode.getExpressions());
			}
		}
		else if(container instanceof UMLOperation operation && operation.getDefaultExpression() != null) {
			statements.add(operation.getDefaultExpression());
		}
		else if(container instanceof LambdaExpressionObject lambda && lambda.getExpression() != null) {
			statements.add(lambda.getExpression());
		}
		return statements;
	}

	//the elements of the caller, which it does not have anymore, i.e., of two identical elements in the original caller and one after the change, both may be the replaced one
	private static List<StatementElement> replacedElements(VariableDeclarationContainer caller1, VariableDeclarationContainer caller2) {
		Map<String, Integer> occurrences = new LinkedHashMap<>();
		Collection<StatementElement> elements1 = elements(caller1).values();
		for(StatementElement element : elements1) {
			occurrences.merge(element.element.getString(), 1, Integer::sum);
		}
		for(StatementElement element : elements(caller2).values()) {
			occurrences.merge(element.element.getString(), -1, Integer::sum);
		}
		return elements1.stream().filter(element -> occurrences.get(element.element.getString()) > 0).toList();
	}

	//the outermost elements of the component, where a fragment <>...</> stands for the elements in it
	private static List<StatementElement> returnedElements(UMLOperation component) {
		List<StatementElement> elements = elements(component).values().stream().filter(element -> !element.element.isFragment()).toList();
		return elements.stream().filter(element -> elements.stream().noneMatch(other -> other != element &&
				other.element.getLocationInfo().subsumes(element.element.getLocationInfo()))).toList();
	}
}
