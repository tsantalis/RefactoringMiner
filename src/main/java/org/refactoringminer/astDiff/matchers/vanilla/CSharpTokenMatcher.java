package org.refactoringminer.astDiff.matchers.vanilla;

import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The keywords and punctuation of the C# trees, which have the raw tree-sitter shape: a keyword or punctuation token is an anonymous leaf whose type is its text.
 * The model gives the declarations, statements and expressions, which the other matchers map; this matcher maps what follows from their mappings:
 * <ul>
 * <li>the tokens of two mapped nodes of the same type are mapped in order, i.e., the ( ) and else of mapped if statements, the { } of mapped blocks</li>
 * <li>a node without a model element of its own (a parameter list, an attribute list, a block, a modifier) is mapped to the node of the same type in the partner of its parent,
 * which holds the partners of its mapped descendants, or which is the same when it has no mapped descendants, i.e., public in public void f() -> public void g()</li>
 * </ul>
 */
public class CSharpTokenMatcher {
	//the nodes without a model element, which are mapped through their parents
	private static final Set<String> CONTAINERS = Set.of("parameter_list", "bracketed_parameter_list", "attribute_list", "attribute_argument_list", "block",
			"base_list", "modifier", "arrow_expression_clause", "catch_declaration", "type_parameter_list", "type_argument_list", "accessor_list",
			"declaration_list", "enum_member_declaration_list", "argument_list", "bracketed_argument_list", "implicit_type", "switch_body", "initializer_expression",
			"finally_clause", "else_clause", "type_parameter_constraints_clause",
			//the type and declarators of a field or local, i.e., IStartupLogger<RefreshCleanNames> _logger of a field whose type argument changed
			"variable_declaration",
			//the wrapper of an argument expression, i.e., F(x) in G(a, F(x)) -> H(F(x))
			"argument",
			//the directives without a model element, i.e., #pragma warning disable CA1062, #region Helpers, #nullable enable
			"preproc_pragma", "preproc_region", "preproc_endregion", "preproc_nullable", "preproc_define", "preproc_undef", "preproc_line", "preproc_warning", "preproc_error",
			//the #if groups around code, whose branches the model has as variants, i.e., #if NET20 void M() {...} #else void M() {...} #endif
			"preproc_if", "preproc_elif", "preproc_else",
			//the directives of a group at the edge of a statement or declaration, or of a group that does not hold whole nodes, i.e., #if HAVE_X before else if (...)
			"preproc_call");
	//the conditions of #if and #elif
	private static final Set<String> CONDITIONS = Set.of("identifier", "boolean_literal", "integer_literal", "unary_expression", "binary_expression", "parenthesized_expression");

	public void match(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
		boolean changed = true;
		while (changed) {
			changed = false;
			for (Tree container : src.postOrder()) {
				if (container.isLeaf() || !CONTAINERS.contains(container.getType().name) || container.getParent() == null ||
						mappingStore.isSrcMapped(container) || !mappingStore.isSrcMapped(container.getParent())) {
					continue;
				}
				Tree partner = partner(container, mappingStore);
				if (partner != null) {
					//an unchanged container is mapped whole, i.e., RS0030 in #pragma warning disable RS0030
					if (container.isIsomorphicTo(partner) && unmapped(container.getDescendants(), mappingStore, true) && unmapped(partner.getDescendants(), mappingStore, false)) {
						mappingStore.addMappingRecursively(container, partner);
					}
					else {
						mappingStore.addMapping(container, partner);
					}
					changed = true;
				}
			}
			changed |= matchArgumentWrappers(src, mappingStore);
			for (Tree node : src.preOrder()) {
				if (node.isLeaf() || !mappingStore.isSrcMapped(node)) {
					continue;
				}
				for (Tree mapped : new ArrayList<>(mappingStore.getDsts(node))) {
					if (mapped.getType().equals(node.getType())) {
						changed |= matchTokens(node, mapped, mappingStore);
						changed |= matchCondition(node, mapped, mappingStore);
						//an unchanged container mapped by another matcher, i.e., the directive of a mapped comment in #pragma warning disable RS0030 // banned APIs
						if (CONTAINERS.contains(node.getType().name) && node.isIsomorphicTo(mapped)) {
							changed |= matchUnchanged(node, mapped, mappingStore);
						}
					}
				}
			}
		}
	}

	//an argument holding only an expression goes with it, even when the calls are not mapped,
	//i.e., TmdbUtils.GetImageLanguagesParam(string.Empty) moved from GetMovieRecommendationsPageAsync(tmdbId, page, …) to GetMovieRecommendationsAsync(tmdbId, …)
	private static boolean matchArgumentWrappers(Tree src, ExtendedMultiMappingStore mappingStore) {
		boolean changed = false;
		for (Tree argument1 : src.preOrder()) {
			if (!argument1.getType().name.equals("argument") || argument1.getChildren().size() != 1 || mappingStore.isSrcMapped(argument1) || !mappingStore.isSrcMapped(argument1.getChild(0))) {
				continue;
			}
			for (Tree expression2 : mappingStore.getDsts(argument1.getChild(0))) {
				Tree argument2 = expression2.getParent();
				if (argument2 != null && argument2.getType().name.equals("argument") && argument2.getChildren().size() == 1 && !mappingStore.isDstMapped(argument2)) {
					mappingStore.addMapping(argument1, argument2);
					changed = true;
					break;
				}
			}
		}
		return changed;
	}

	//the conditions of mapped #if or #elif branches: an unchanged one is mapped whole, and a changed name is updated, i.e., NET20 -> NET35
	private static boolean matchCondition(Tree node1, Tree node2, ExtendedMultiMappingStore mappingStore) {
		Tree condition1 = condition(node1);
		Tree condition2 = condition(node2);
		if (condition1 == null || condition2 == null || mappingStore.isSrcMapped(condition1) || mappingStore.isDstMapped(condition2)) {
			return false;
		}
		if (condition1.isIsomorphicTo(condition2)) {
			if (unmapped(condition1.getDescendants(), mappingStore, true) && unmapped(condition2.getDescendants(), mappingStore, false)) {
				mappingStore.addMappingRecursively(condition1, condition2);
				return true;
			}
			return false;
		}
		if (condition1.isLeaf() && condition2.isLeaf() && condition1.getType().equals(condition2.getType())) {
			mappingStore.addMapping(condition1, condition2);
			return true;
		}
		return false;
	}

	//the condition after the directive of an #if or #elif branch
	private static Tree condition(Tree node) {
		String type = node.getType().name;
		if ((!type.equals("preproc_if") && !type.equals("preproc_elif")) || node.getChildren().size() < 2) {
			return null;
		}
		Tree condition = node.getChild(1);
		return CONDITIONS.contains(condition.getType().name) ? condition : null;
	}

	private static boolean unmapped(List<Tree> trees, ExtendedMultiMappingStore mappingStore, boolean src) {
		for (Tree tree : trees) {
			if (src ? mappingStore.isSrcMapped(tree) : mappingStore.isDstMapped(tree)) {
				return false;
			}
		}
		return true;
	}

	//the node of the same type in the partner of the parent, when it is the only one in both parents, i.e., the bodies of mapped methods, whose statements may have been extracted;
	//otherwise, the unmapped node of the same type in the partners of the parent: the one holding the partners of the mapped descendants,
	//or, without mapped descendants, the one that is the same at the same position among the nodes that are the same
	private static Tree partner(Tree container, ExtendedMultiMappingStore mappingStore) {
		if (mappingStore.getDsts(container.getParent()).size() == 1) {
			Tree parent2 = mappingStore.getDsts(container.getParent()).iterator().next();
			Tree only1 = onlyChildOfType(container.getParent(), container);
			Tree only2 = onlyChildOfType(parent2, container);
			if (only1 == container && only2 != null) {
				return mappingStore.isDstMapped(only2) ? null : only2;
			}
		}
		Set<Tree> mappedDescendants = new HashSet<>();
		for (Tree descendant : container.getDescendants()) {
			if (mappingStore.isSrcMapped(descendant)) {
				mappedDescendants.addAll(mappingStore.getDsts(descendant));
			}
		}
		List<Tree> candidates = new ArrayList<>();
		for (Tree parent : mappingStore.getDsts(container.getParent())) {
			for (Tree child : parent.getChildren()) {
				if (child.getType().equals(container.getType()) && !mappingStore.isDstMapped(child)) {
					candidates.add(child);
				}
			}
		}
		if (!mappedDescendants.isEmpty()) {
			Tree best = null;
			int bestCount = 0;
			boolean tie = false;
			for (Tree candidate : candidates) {
				int count = 0;
				for (Tree descendant : candidate.getDescendants()) {
					if (mappedDescendants.contains(descendant)) {
						count++;
					}
				}
				if (count > bestCount) {
					best = candidate;
					bestCount = count;
					tie = false;
				}
				else if (count == bestCount && count > 0) {
					tie = true;
				}
			}
			return tie ? null : best;
		}
		List<Tree> same1 = new ArrayList<>();
		for (Tree sibling : container.getParent().getChildren()) {
			if (sibling.getType().equals(container.getType()) && !mappingStore.isSrcMapped(sibling) && sibling.isIsomorphicTo(container)) {
				same1.add(sibling);
			}
		}
		List<Tree> same2 = new ArrayList<>();
		for (Tree candidate : candidates) {
			if (candidate.isIsomorphicTo(container)) {
				same2.add(candidate);
			}
		}
		if (same1.size() != same2.size()) {
			return null;
		}
		return same2.get(same1.indexOf(container));
	}

	private static boolean matchUnchanged(Tree node1, Tree node2, ExtendedMultiMappingStore mappingStore) {
		List<Tree> descendants1 = node1.getDescendants();
		List<Tree> descendants2 = node2.getDescendants();
		boolean changed = false;
		for (int i = 0; i < descendants1.size(); i++) {
			if (!mappingStore.isSrcMapped(descendants1.get(i)) && !mappingStore.isDstMapped(descendants2.get(i))) {
				mappingStore.addMapping(descendants1.get(i), descendants2.get(i));
				changed = true;
			}
		}
		return changed;
	}

	private static Tree onlyChildOfType(Tree parent, Tree container) {
		Tree only = null;
		for (Tree child : parent.getChildren()) {
			if (child.getType().equals(container.getType())) {
				if (only != null) {
					return null;
				}
				only = child;
			}
		}
		return only;
	}

	//the tokens that are children of the two nodes, mapped in the order of their longest common subsequence
	private static boolean matchTokens(Tree node1, Tree node2, ExtendedMultiMappingStore mappingStore) {
		List<Tree> tokens1 = tokens(node1);
		List<Tree> tokens2 = tokens(node2);
		if (tokens1.isEmpty() || tokens2.isEmpty()) {
			return false;
		}
		int[][] lengths = new int[tokens1.size() + 1][tokens2.size() + 1];
		for (int i = tokens1.size() - 1; i >= 0; i--) {
			for (int j = tokens2.size() - 1; j >= 0; j--) {
				lengths[i][j] = tokens1.get(i).getLabel().equals(tokens2.get(j).getLabel()) ? lengths[i + 1][j + 1] + 1 : Math.max(lengths[i + 1][j], lengths[i][j + 1]);
			}
		}
		boolean changed = false;
		int i = 0, j = 0;
		while (i < tokens1.size() && j < tokens2.size()) {
			Tree token1 = tokens1.get(i);
			Tree token2 = tokens2.get(j);
			if (token1.getLabel().equals(token2.getLabel())) {
				if (!mappingStore.isSrcMapped(token1) && !mappingStore.isDstMapped(token2)) {
					mappingStore.addMapping(token1, token2);
					changed = true;
				}
				i++;
				j++;
			}
			else if (lengths[i + 1][j] >= lengths[i][j + 1]) {
				i++;
			}
			else {
				j++;
			}
		}
		return changed;
	}

	//a keyword or punctuation token: an anonymous leaf, whose type is its text
	private static List<Tree> tokens(Tree node) {
		List<Tree> tokens = new ArrayList<>();
		for (Tree child : node.getChildren()) {
			if (child.isLeaf() && child.getType().name.equals(child.getLabel())) {
				tokens.add(child);
			}
		}
		return tokens;
	}
}
