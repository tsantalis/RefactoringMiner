package org.refactoringminer.astDiff.matchers.statement;

import com.github.gumtreediff.matchers.CompositeMatchers;
import com.github.gumtreediff.matchers.Mapping;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.matchers.optimizations.*;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;
import org.refactoringminer.astDiff.matchers.vanilla.FixedLeafMoveMatcherThetaE;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.matchers.TreeMatcher;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

import static org.refactoringminer.astDiff.matchers.statement.LRAUtils.LRAify;

/**
 * @author  Pourya Alikhani Fard pouryafard75@gmail.com
 */
public class LeafMatcher extends BasicTreeMatcher implements TreeMatcher {
	public LeafMatcher(Constants LANG1, Constants LANG2) {
		super(LANG1, LANG2);
	}

	@Override
	public void match(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
		if (src == null || dst == null) return;
		Map<Tree,Tree> srcCopy = new HashMap<>();
		Map<Tree,Tree> dstCopy = new HashMap<>();
		Pair<Tree, Tree> prunedPair = pruneTrees(src, dst, srcCopy, dstCopy);
		MappingStore match;
		try
        {
			if (prunedPair.first.isIsoStructuralTo(prunedPair.second))
			{
				if (!TreeUtilFunctions.isIsomorphicTo(prunedPair.first,prunedPair.second))
				{
					match = new LRAMoveOptimizedIsomorphic().match(prunedPair.first, prunedPair.second);
				}
				else{
					match = new MappingStore(src, dst);
					match.addMappingRecursively(prunedPair.first, prunedPair.second);
				}
			}
			else {
				match = process(prunedPair.first, prunedPair.second);
			}
			Set<Tree> matched = new HashSet<>();
			boolean skippedBraces = false;
			for (Mapping mapping : match) {
				Tree realSrc = srcCopy.get(mapping.first);
				Tree realDst = dstCopy.get(mapping.second);
				if (realSrc == null || realDst == null)
					continue;
				if (bracesOfBlockAndObjectLiteral(realSrc, realDst)) {
					skippedBraces = true;
					continue;
				}
				if (semicolonsOfDifferentNestedStatements(realSrc, realDst, src, dst) &&
						!returnedExpression(mapping, match))
					continue;
				matched.add(realSrc);
				matched.add(realDst);
				if (nestedFunctionBodies(realSrc, src, LANG1) != nestedFunctionBodies(realDst, dst, LANG2))
					mappingStore.addNestedFunctionBodyMapping(realSrc, realDst);
				else
					mappingStore.addMapping(realSrc, realDst);
				matchPrivateMemberName(realSrc, realDst, mappingStore);
			}
			if (skippedBraces)
				matchBracesOfRemainingObjectLiterals(srcCopy, dstCopy, matched, mappingStore);
		}
		catch (Exception exception)
		{
//			TODO: ADD ERR LOGGING
            System.out.println(exception.getMessage());
        }
	}
	//the braces of a JavaScript or TypeScript statement block do not correspond to the braces of an object literal,
	//i.e., while (1) { ... } and { [Symbol.iterator]: x => [] } (babel 859daa3c)
	private boolean bracesOfBlockAndObjectLiteral(Tree src, Tree dst) {
		return isBrace(src, LANG1) && isBrace(dst, LANG2) && src.getParent() != null && dst.getParent() != null &&
				((isStatementBlock(src.getParent(), LANG1) && isObjectLiteral(dst.getParent(), LANG2)) || (isObjectLiteral(src.getParent(), LANG1) && isStatementBlock(dst.getParent(), LANG2)));
	}

	//a semicolon belongs to the statement it ends, so the semicolons of two different kinds of statements within the compared trees do not correspond,
	//i.e., const ds = manager.getDataService(id); return ds; -> return manager.getDataService(id); (compass 00209272)
	private boolean semicolonsOfDifferentNestedStatements(Tree semicolon1, Tree semicolon2, Tree src, Tree dst) {
		if (!semicolon1.isLeaf() || !semicolon2.isLeaf() || !semicolon1.getType().name.equals(LANG1.SEMICOLON) || !semicolon2.getType().name.equals(LANG2.SEMICOLON))
			return false;
		Tree statement1 = semicolon1.getParent();
		Tree statement2 = semicolon2.getParent();
		return statement1 != null && statement2 != null && statement1 != src && statement2 != dst &&
				!statement1.getType().name.equals(statement2.getType().name);
	}

	//the expression of an expression statement is returned after the change, or the reverse, i.e.,
	//useHadronPluginActivate(config, services, props); -> return useHadronPluginActivate(config, services, props) as A; (compass 00209272)
	private boolean returnedExpression(Mapping semicolons, Iterable<Mapping> match) {
		Tree statement1 = semicolons.first.getParent();
		Tree statement2 = semicolons.second.getParent();
		boolean returned = statement1.getType().name.equals(LANG1.EXPRESSION_STATEMENT) && statement2.getType().name.equals(LANG2.RETURN_STATEMENT);
		boolean noLongerReturned = statement1.getType().name.equals(LANG1.RETURN_STATEMENT) && statement2.getType().name.equals(LANG2.EXPRESSION_STATEMENT);
		if (!returned && !noLongerReturned)
			return false;
		for (Mapping mapping : match) {
			if (returned && mapping.first == statement1.getChild(0) && mapping.second.getParents().contains(statement2))
				return true;
			if (noLongerReturned && mapping.second == statement2.getChild(0) && mapping.first.getParents().contains(statement1))
				return true;
		}
		return false;
	}

	private static boolean isBrace(Tree tree, Constants LANG) {
		return tree.isLeaf() && (tree.getType().name.equals(LANG.OPENING_CURLY_BRACE) || tree.getType().name.equals(LANG.CLOSING_CURLY_BRACE));
	}

	private static boolean isStatementBlock(Tree tree, Constants LANG) {
		return tree.getType().name.equals(LANG.STATEMENT_BLOCK);
	}

	private static boolean isObjectLiteral(Tree tree, Constants LANG) {
		return tree.getType().name.equals(LANG.OBJECT);
	}

	//the object literal whose braces were matched with a statement block corresponds to the only other object literal left without a match,
	//i.e., defineProperty({}, Symbol.iterator, ...) -> { [Symbol.iterator]: ... } (babel 859daa3c)
	private void matchBracesOfRemainingObjectLiterals(Map<Tree, Tree> srcCopy, Map<Tree, Tree> dstCopy, Set<Tree> matched, ExtendedMultiMappingStore mappingStore) {
		List<Tree> remaining1 = objectLiteralsWithoutMatchedBraces(srcCopy, matched, LANG1);
		List<Tree> remaining2 = objectLiteralsWithoutMatchedBraces(dstCopy, matched, LANG2);
		if (remaining1.size() != 1 || remaining2.size() != 1)
			return;
		List<Tree> children1 = remaining1.get(0).getChildren();
		List<Tree> children2 = remaining2.get(0).getChildren();
		mappingStore.addMapping(children1.get(0), children2.get(0));
		mappingStore.addMapping(children1.get(children1.size() - 1), children2.get(children2.size() - 1));
	}

	private static List<Tree> objectLiteralsWithoutMatchedBraces(Map<Tree, Tree> copies, Set<Tree> matched, Constants LANG) {
		return copies.values().stream().filter(tree -> isObjectLiteral(tree, LANG) && tree.getChildren().size() > 1 &&
				tree.getChildren().stream().noneMatch(child -> isBrace(child, LANG) && matched.contains(child))).toList();
	}

	//the number of bodies of JavaScript or TypeScript functions nested in the matched statement that contain the node, i.e., 1 for return ... in
	//asyncToGenerator(regeneratorRuntime().mark(function* () { return ...; })), where a node matched with a node of another nesting is matched
	//before the mappers of the nested functions map their statements, and may be mapped elsewhere by them
	private static int nestedFunctionBodies(Tree node, Tree root, Constants LANG) {
		int bodies = 0;
		for (Tree current = node.getParent(); current != null && current != root; current = current.getParent()) {
			if (current.getType().name.equals(LANG.STATEMENT_BLOCK) && current.getParent() != null && current.getParent() != root &&
					(LANG.isFunctionExpression(current.getParent().getType().name) || current.getParent().getType().name.equals(LANG.ARROW_FUNCTION) ||
					LANG.isNamedMethod(current.getParent().getType().name)))
				bodies++;
		}
		return bodies;
	}

	public Pair<Tree,Tree> pruneTrees(Tree src, Tree dst, Map<Tree,Tree> srcCopy, Map<Tree,Tree> dstCopy) {
		Tree prunedSrc = TreeUtilFunctions.deepCopyWithMapPruning(src,srcCopy,LANG1);
		Tree prunedDst = TreeUtilFunctions.deepCopyWithMapPruning(dst,dstCopy,LANG2);
		return new Pair<>(prunedSrc,prunedDst);
	}

	static class MoveOptimizedIsomorphic extends CompositeMatchers.CompositeMatcher {
		public MoveOptimizedIsomorphic() {
			super(
					(src, dst, mappings) -> {
						if (TreeUtilFunctions.isIsomorphicTo(src,dst))
							mappings.addMappingRecursively(src,dst);
						return mappings;
					}
					, new IdenticalSubtreeMatcherThetaA()
					, new LcsOptMatcherThetaB()
					, new UnmappedLeavesMatcherThetaC()
					, new InnerNodesMatcherThetaD()
					, new FixedLeafMoveMatcherThetaE()
					, new SafeCrossMoveMatcherThetaF()
			);
		}
	}

    //LeftRightAware (LRA) matcher version of MTD
    class LRAMoveOptimizedIsomorphic extends MoveOptimizedIsomorphic {
        @Override
        public MappingStore match(Tree src, Tree dst) {
            return match(src, dst, new MappingStore(src, dst));
        }

        @Override
        public MappingStore match(Tree src, Tree dst, MappingStore mappings) {
            List<Pair<Tree, Tree>> pairs = LRAify(src, dst, mappings, LANG1, LANG2);
            for (Pair<Tree, Tree> pair : pairs) {
                //the fake roots of the segments have no metrics, and computing them lazily recomputes the metrics of their descendants,
                //so the first call within the comparator of a sort, i.e., by the parent position in InnerNodesMatcherThetaD,
                //changes the positions of the elements being sorted and breaks the contract of the comparator
                pair.first.getMetrics();
                pair.second.getMetrics();
                super.match(pair.first, pair.second, mappings);
            }
            return mappings;
        }
    }
    static class SafeCrossMoveMatcherThetaF extends CrossMoveMatcherThetaF {
        @Override
        public MappingStore match(Tree src, Tree dst, MappingStore mappings) {
            try {
                return super.match(src, dst, mappings);
            }
            catch (Exception e) {
                // Handle the exception gracefully, e.g., log it or ignore it
                return mappings;
            }
        }
    }

}

