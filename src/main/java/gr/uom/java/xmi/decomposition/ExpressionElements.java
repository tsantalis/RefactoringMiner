package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The elements a visitor collects from an expression, so that an expression can be modeled from what a visitor collected for a part of the visited tree.
 * The parts of a ternary operator are modeled from what the visitor of the statement collected while visiting them,
 * since modeling them with their own visitors while the visitor of the statement also visits them doubles the work at each nesting level,
 * i.e., a ? (b) : c => a ? (b) : c => ... with 25 levels (issue #1267, babel b7a56836 and c630a141).
 */
public interface ExpressionElements {
	List<LeafExpression> getVariables();
	List<String> getTypes();
	List<VariableDeclaration> getVariableDeclarations();
	List<AbstractCall> getMethodInvocations();
	List<AnonymousClassDeclarationObject> getAnonymousClassDeclarations();
	List<LeafExpression> getTextBlocks();
	List<LeafExpression> getStringLiterals();
	List<LeafExpression> getCharLiterals();
	List<LeafExpression> getNumberLiterals();
	List<LeafExpression> getNullLiterals();
	List<LeafExpression> getBooleanLiterals();
	List<LeafExpression> getTypeLiterals();
	List<AbstractCall> getCreations();
	default List<JsxElement> getJsxElements() {
		return Collections.emptyList();
	}
	List<LeafExpression> getInfixExpressions();
	List<LeafExpression> getAssignments();
	List<String> getInfixOperators();
	List<LeafExpression> getArrayAccesses();
	List<LeafExpression> getPrefixExpressions();
	List<LeafExpression> getPostfixExpressions();
	List<LeafExpression> getThisExpressions();
	List<LeafExpression> getArguments();
	List<LeafExpression> getParenthesizedExpressions();
	List<LeafExpression> getCastExpressions();
	List<LeafExpression> getInstanceofExpressions();
	List<LeafExpression> getPatternInstanceofExpressions();
	List<CollectionLiteral> getCollectionLiterals();
	List<TernaryOperatorExpression> getTernaryOperatorExpressions();
	List<LambdaExpressionObject> getLambdas();
	List<ComprehensionExpression> getComprehensions();

	private static List<List<?>> lists(ExpressionElements elements) {
		return List.of(elements.getVariables(), elements.getTypes(), elements.getVariableDeclarations(), elements.getMethodInvocations(),
				elements.getAnonymousClassDeclarations(), elements.getTextBlocks(), elements.getStringLiterals(), elements.getCharLiterals(),
				elements.getNumberLiterals(), elements.getNullLiterals(), elements.getBooleanLiterals(), elements.getTypeLiterals(),
				elements.getCreations(), elements.getJsxElements(), elements.getInfixExpressions(), elements.getAssignments(),
				elements.getInfixOperators(), elements.getArrayAccesses(), elements.getPrefixExpressions(), elements.getPostfixExpressions(),
				elements.getThisExpressions(), elements.getArguments(), elements.getParenthesizedExpressions(), elements.getCastExpressions(),
				elements.getInstanceofExpressions(), elements.getPatternInstanceofExpressions(), elements.getCollectionLiterals(),
				elements.getTernaryOperatorExpressions(), elements.getLambdas(), elements.getComprehensions());
	}

	//the number of elements collected so far, a mark for slice
	static int[] sizes(ExpressionElements elements) {
		List<List<?>> lists = lists(elements);
		int[] sizes = new int[lists.size()];
		for(int i=0; i<sizes.length; i++) {
			sizes[i] = lists.get(i).size();
		}
		return sizes;
	}

	//the elements collected between two marks of sizes
	static ExpressionElements slice(ExpressionElements elements, int[] from, int[] to) {
		return new Slice(lists(elements), from, to);
	}

	@SuppressWarnings("unchecked")
	final class Slice implements ExpressionElements {
		private final List<List<?>> lists;

		private Slice(List<List<?>> source, int[] from, int[] to) {
			this.lists = new ArrayList<>(source.size());
			for(int i=0; i<source.size(); i++) {
				lists.add(new ArrayList<>(source.get(i).subList(from[i], to[i])));
			}
		}

		private <T> List<T> get(int index) {
			return (List<T>) lists.get(index);
		}

		public List<LeafExpression> getVariables() { return get(0); }
		public List<String> getTypes() { return get(1); }
		public List<VariableDeclaration> getVariableDeclarations() { return get(2); }
		public List<AbstractCall> getMethodInvocations() { return get(3); }
		public List<AnonymousClassDeclarationObject> getAnonymousClassDeclarations() { return get(4); }
		public List<LeafExpression> getTextBlocks() { return get(5); }
		public List<LeafExpression> getStringLiterals() { return get(6); }
		public List<LeafExpression> getCharLiterals() { return get(7); }
		public List<LeafExpression> getNumberLiterals() { return get(8); }
		public List<LeafExpression> getNullLiterals() { return get(9); }
		public List<LeafExpression> getBooleanLiterals() { return get(10); }
		public List<LeafExpression> getTypeLiterals() { return get(11); }
		public List<AbstractCall> getCreations() { return get(12); }
		public List<JsxElement> getJsxElements() { return get(13); }
		public List<LeafExpression> getInfixExpressions() { return get(14); }
		public List<LeafExpression> getAssignments() { return get(15); }
		public List<String> getInfixOperators() { return get(16); }
		public List<LeafExpression> getArrayAccesses() { return get(17); }
		public List<LeafExpression> getPrefixExpressions() { return get(18); }
		public List<LeafExpression> getPostfixExpressions() { return get(19); }
		public List<LeafExpression> getThisExpressions() { return get(20); }
		public List<LeafExpression> getArguments() { return get(21); }
		public List<LeafExpression> getParenthesizedExpressions() { return get(22); }
		public List<LeafExpression> getCastExpressions() { return get(23); }
		public List<LeafExpression> getInstanceofExpressions() { return get(24); }
		public List<LeafExpression> getPatternInstanceofExpressions() { return get(25); }
		public List<CollectionLiteral> getCollectionLiterals() { return get(26); }
		public List<TernaryOperatorExpression> getTernaryOperatorExpressions() { return get(27); }
		public List<LambdaExpressionObject> getLambdas() { return get(28); }
		public List<ComprehensionExpression> getComprehensions() { return get(29); }
	}

	//the index of the ternary operators in sizes, where a ternary operator is inserted before the elements of its parts, like a visitor adds it before visiting them
	static final int TERNARY_OPERATOR_EXPRESSIONS = 27;
}
