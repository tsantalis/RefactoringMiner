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
			for (Mapping mapping : match) {
				Tree realSrc = srcCopy.get(mapping.first);
				Tree realDst = dstCopy.get(mapping.second);
				if (realSrc == null || realDst == null)
					continue;
				if (nestedFunctionBodies(realSrc, src, LANG1) != nestedFunctionBodies(realDst, dst, LANG2))
					mappingStore.addNestedFunctionBodyMapping(realSrc, realDst);
				else
					mappingStore.addMapping(realSrc, realDst);
				matchPrivateMemberName(realSrc, realDst, mappingStore);
			}
		}
		catch (Exception exception)
		{
//			TODO: ADD ERR LOGGING
            System.out.println(exception.getMessage());
        }
	}
	//the names of the members of matched member expressions, one of which is private, i.e., prepareFeats in this.prepareFeats() -> this.#prepareFeats() (pf2e 4a785a63)
	private void matchPrivateMemberName(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
		if (!src.getType().name.equals(LANG1.MEMBER_EXPRESSION) || !dst.getType().name.equals(LANG2.MEMBER_EXPRESSION) || src.getChildren().isEmpty() || dst.getChildren().isEmpty())
			return;
		Tree name1 = src.getChild(src.getChildren().size()-1);
		Tree name2 = dst.getChild(dst.getChildren().size()-1);
		boolean privateName1 = name1.getType().name.equals(LANG1.PRIVATE_PROPERTY_IDENTIFIER);
		boolean privateName2 = name2.getType().name.equals(LANG2.PRIVATE_PROPERTY_IDENTIFIER);
		if (privateName1 != privateName2 && (privateName1 || name1.getType().name.equals(LANG1.PROPERTY_IDENTIFIER)) && (privateName2 || name2.getType().name.equals(LANG2.PROPERTY_IDENTIFIER)) &&
				withoutHash(name1.getLabel()).equals(withoutHash(name2.getLabel())) && !mappingStore.isSrcMapped(name1) && !mappingStore.isDstMapped(name2))
			mappingStore.addMapping(name1, name2);
	}

	private static String withoutHash(String name) {
		return name.startsWith("#") ? name.substring(1) : name;
	}

	//the number of bodies of JavaScript or TypeScript functions nested in the matched statement that contain the node, i.e., 1 for return ... in
	//asyncToGenerator(regeneratorRuntime().mark(function* () { return ...; })), where a node matched with a node of another nesting is matched
	//before the mappers of the nested functions map their statements, and may be mapped elsewhere by them
	private static int nestedFunctionBodies(Tree node, Tree root, Constants LANG) {
		int bodies = 0;
		for (Tree current = node.getParent(); current != null && current != root; current = current.getParent()) {
			if (current.getType().name.equals(LANG.STATEMENT_BLOCK) && current.getParent() != null && current.getParent() != root &&
					(LANG.isFunctionExpression(current.getParent().getType().name) || current.getParent().getType().name.equals("arrow_function") ||
					LANG.isNamedMethod(current.getParent().getType().name) || current.getParent().getType().name.equals("function_declaration")))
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

