package org.refactoringminer.astDiff.models;

import java.util.*;

import com.github.gumtreediff.matchers.Mapping;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.matchers.MultiMappingStore;
import com.github.gumtreediff.tree.FakeTree;
import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

/**
 * @author  Pourya Alikhani Fard pouryafard75@gmail.com
 * @since   2022-12-26 12:19 a.m.
 */
public class ExtendedMultiMappingStore extends MultiMappingStore implements Iterable<Mapping> {
	private final Tree src;
	private final Tree dst;
	public final Constants LANG1;
	public final Constants LANG2;
	//the one-to-one mappings, rebuilt only when the mappings changed since they were built (their users only read them)
	private MappingStore monoMappingStore;
	private int changes;
	private int monoMappingStoreChanges;
	//the mappings of the leaf matching of a statement inside the bodies of the functions nested in it, i.e., the function* () {...} passed to
	//regeneratorRuntime().mark(...) of babel 859daa3c yield-sparse-array/output.js, which are matched before the mappers of these functions map their statements
	private final Map<Tree, Set<Tree>> nestedFunctionBodyMappings = new HashMap<>();

	public ExtendedMultiMappingStore(Tree srcTree, Tree dstTree, Constants LANG1, Constants LANG2) {
		super();
		this.src = srcTree;
		this.dst = dstTree;
		this.LANG1 = LANG1;
		this.LANG2 = LANG2;
	}

	public boolean isEmpty() {
		return src.isIsomorphicTo(dst);
	}

	public boolean isDstMultiMapped(Tree dstTree) {
		if (!hasDst(dstTree))
			return false;
		if (getSrcs(dstTree) == null)
			return false;
		if (getSrcs(dstTree).size() > 1)
			return true;
		if (getSrcs(dstTree).size() == 0)
			return false;
		Tree mappedSrc = getSrcs(dstTree).iterator().next();
		if (!hasSrc(mappedSrc))
			return false;
		return getDsts(mappedSrc).size() > 1;
	}

	public boolean isSrcMultiMapped(Tree srcTree) {
		if (!hasSrc(srcTree))
			return false;
		if (getDsts(srcTree) == null)
			return false;
		if (getDsts(srcTree).size() > 1)
			return true;
		if (getDsts(srcTree).size() == 0)
			return false;
		Tree mappedSrc = getDsts(srcTree).iterator().next();
		if (!hasDst(mappedSrc))
			return false;
		return getSrcs(mappedSrc).size() > 1;
	}

	private Map<Tree,Tree> getSrcToDstMono() {
		Map<Tree,Tree> monos = new HashMap<>();
		for (Tree _src : allMappedSrcs())
		{
			Set<Tree> dsts = getDsts(_src);
			if (dsts.size() > 1)
				continue;
			if (dsts.size() == 0)
				continue;
			Tree _dst = dsts.iterator().next();
			if (getSrcs(_dst).size() > 1)
				continue;
			monos.put(_src,_dst);
		}
		return monos;
	}

	//keeps the leaf mappings inside nested function bodies of the addon marked, unless this store maps them with another matcher,
	//so that removeNestedFunctionBodyMappingsWithOtherPartners also removes them from a file diff merging several class diffs
	public void mergeMappings(MultiMappingStore addon) {
		if (addon == null) return;
		for (Mapping m : addon.getMappings())
		{
			boolean nested = addon instanceof ExtendedMultiMappingStore extended && extended.isNestedFunctionBodyMapping(m.first, m.second);
			boolean mappedByOtherMatcher = getDsts(m.first) != null && getDsts(m.first).contains(m.second) && !isNestedFunctionBodyMapping(m.first, m.second);
			this.addMapping(m.first,m.second);
			if (nested && !mappedByOtherMatcher)
				nestedFunctionBodyMappings.computeIfAbsent(m.first, k -> new HashSet<>()).add(m.second);
		}
	}

	public MappingStore getMonoMappingStore() {
		if (monoMappingStore == null || monoMappingStoreChanges != changes) {
			MappingStore monoStore = new MappingStore(src,dst);
			for (Map.Entry<Tree,Tree> entry : getSrcToDstMono().entrySet())
				monoStore.addMapping(entry.getKey(),entry.getValue());
			monoMappingStore = monoStore;
			monoMappingStoreChanges = changes;
		}
		return monoMappingStore;
	}

	public Map<Tree,Set<Tree>> dstToSrcMultis() {
		Map<Tree,Set<Tree>> multis = new HashMap<>();
		for (Tree _dst : allMappedDsts())
		{
			if (getSrcs(_dst).size() > 1 && !(_dst instanceof FakeTree))
				multis.put(_dst,getSrcs(_dst));
			else
			{
				if (getSrcs(_dst).size() > 0) {
					Tree mappedSrc = getSrcs(_dst).iterator().next();
					if (getDsts(mappedSrc).size() > 1  && !(_dst instanceof FakeTree))
						multis.put(_dst,getSrcs(_dst));
				}
			}
		}
		return multis;
	}

	public boolean isSrcMapped(Tree src) {
		return hasSrc(src) && getDsts(src) != null && getDsts(src).size() > 0;
	}

	public boolean isSrcMappedConsideringSubTrees(Tree src)
	{
		for (Tree tree : src.preOrder()) {
			if (isSrcMapped(tree))
				return true;
		}
		return false;
	}
	public boolean isDstMappedConsideringSubTrees(Tree dst)
	{
		for (Tree tree : dst.preOrder()) {
			if (isDstMapped(tree))
				return true;
		}
		return false;
	}

	public boolean isDstMapped(Tree dst) {
		return hasDst(dst) && getSrcs(dst) != null && getSrcs(dst).size() > 0;
	}
	public void addMappingRecursively(Tree src, Tree dst) {
		if (!src.getType().equals(dst.getType()) && !src.isLeaf() && !dst.isLeaf())
			return;
		//a leaf wrapped by the node of the other side is matched with the wrapped child, i.e., the type_identifier
		//EncounterTrackerPF2e with the type_identifier of the generic_type EncounterTrackerPF2e<EncounterPF2e | null> (pf2e 9f1447ab)
		if (!src.getType().equals(dst.getType())) {
			Tree wrapped = src.isLeaf() ? identicalChild(dst, src) : identicalChild(src, dst);
			if (wrapped != null) {
				if (src.isLeaf())
					addMapping(src, wrapped);
				else
					addMapping(wrapped, dst);
				return;
			}
		}
		addMapping(src, dst);
		if (src.getChildren() != null)
			for (int i = 0; i < src.getChildren().size(); i++)
				if (dst.getChildren().size() == src.getChildren().size())
					//TODO: Must investigate why the problem happens related to java docs:
					//https://github.com/Graylog2/graylog2-server/commit/2ef067fc70055fc4d55c75937303414ddcf07e0e
					addMappingRecursively(src.getChild(i), dst.getChild(i));
	}

	//the child of the node with the type and label of the leaf
	private static Tree identicalChild(Tree node, Tree leaf) {
		for (Tree child : node.getChildren())
			if (child.isLeaf() && child.getType().equals(leaf.getType()) && child.getLabel().equals(leaf.getLabel()))
				return child;
		return null;
	}

	public void add(MappingStore match) {
		for (Mapping mapping : match) {
			addMapping(mapping.first,mapping.second);
		}
	}

	@Override
	public void addMapping(Tree src, Tree dst) {
		if (src == null || dst == null)
			return;
		super.addMapping(src, dst);
		changes++;
		//a mapping added by another matcher is no longer only a leaf mapping inside a nested function body
		unmarkNestedFunctionBodyMapping(src, dst);
	}

	@Override
	public void removeMapping(Tree src, Tree dst) {
		super.removeMapping(src, dst);
		changes++;
		unmarkNestedFunctionBodyMapping(src, dst);
	}

	//adds a mapping of the leaf matching of a statement inside the body of a function nested in the statement, unless it is already mapped
	public void addNestedFunctionBodyMapping(Tree src, Tree dst) {
		if (src == null || dst == null)
			return;
		boolean mapped = getDsts(src) != null && getDsts(src).contains(dst);
		addMapping(src, dst);
		if (!mapped)
			nestedFunctionBodyMappings.computeIfAbsent(src, k -> new HashSet<>()).add(dst);
	}

	public boolean isNestedFunctionBodyMapping(Tree src, Tree dst) {
		Set<Tree> dsts = nestedFunctionBodyMappings.get(src);
		return dsts != null && dsts.contains(dst);
	}

	private void unmarkNestedFunctionBodyMapping(Tree src, Tree dst) {
		Set<Tree> dsts = nestedFunctionBodyMappings.get(src);
		if (dsts != null && dsts.remove(dst) && dsts.isEmpty())
			nestedFunctionBodyMappings.remove(src);
	}

	//removes the leaf mappings inside nested function bodies whose source or destination has another partner mapped by another matcher,
	//i.e., the body of _callee$ in wrap(function _callee$(_context) {...}) also matched with the body of the enclosing arrow function
	public void removeNestedFunctionBodyMappingsWithOtherPartners() {
		List<Mapping> toBeRemoved = new ArrayList<>();
		for (Map.Entry<Tree, Set<Tree>> entry : nestedFunctionBodyMappings.entrySet()) {
			Tree src = entry.getKey();
			for (Tree dst : entry.getValue()) {
				//the other partner is a node of the same type in another place, and not an enclosing node, i.e., not the optional parameter info?: T of the name info
				if (hasOtherPartner(getDsts(src), dst, d -> !isNestedFunctionBodyMapping(src, d) && d.getType().equals(dst.getType())) ||
						hasOtherPartner(getSrcs(dst), src, s -> !isNestedFunctionBodyMapping(s, dst) && s.getType().equals(src.getType())))
					toBeRemoved.add(new Mapping(src, dst));
			}
		}
		for (Mapping mapping : toBeRemoved)
			removeMapping(mapping.first, mapping.second);
	}

	private static boolean hasOtherPartner(Set<Tree> partners, Tree partner, java.util.function.Predicate<Tree> condition) {
		if (partners == null)
			return false;
		for (Tree other : partners) {
			if (other != partner && condition.test(other))
				return true;
		}
		return false;
	}

	public void addWithMaps(MappingStore match, Map<Tree,Tree> srcCopy, Map<Tree,Tree> dstCopy) {
		for (Mapping mapping : match) {
			Tree realSrc = srcCopy.get(mapping.first);
			Tree realDst = dstCopy.get(mapping.second);
			if (realSrc != null && realDst != null)
				this.addMapping(realSrc,realDst);
		}
	}

	public void replaceWithOptimizedMappings(ExtendedMultiMappingStore optimizationMappings) {
		for (Mapping optimizationMapping : optimizationMappings) {
			Tree srcMapped = optimizationMapping.first;
			Tree dstMapped = optimizationMapping.second;
			if (this.getDsts(srcMapped) != null)
			{
				Set<Tree> dstForSrcList = new LinkedHashSet<>(this.getDsts(srcMapped));
				for (Tree dstForSrc : dstForSrcList) {
                    if (sameFile(dstMapped, dstForSrc))
                        removeMapping(srcMapped, dstForSrc);
                }
			}
			if (this.getSrcs(dstMapped) != null)
			{
				Set<Tree> srcForDstList = new LinkedHashSet<>(this.getSrcs(dstMapped));
				for (Tree srcForDst : srcForDstList)
                    if (sameFile(srcMapped, srcForDst))
					    removeMapping(srcForDst,dstMapped);
			}
		}
		for (Mapping optimizationMapping : optimizationMappings) {
			this.addMapping(optimizationMapping.first,optimizationMapping.second);
		}
	}

	//like replaceWithOptimizedMappings, with the mappings of shared destinations, which keep their other sources, as each destination is shared by several sources,
	//i.e., the expression returned by an extracted method, which is mapped with the expression replaced by each call of the method,
	//and the mappings of shared sources, which keep their other destinations, i.e., the expression returned by an inlined method, which is mapped with the expression replacing each call
	public void replaceWithOptimizedMappings(ExtendedMultiMappingStore optimizationMappings, ExtendedMultiMappingStore sharedDestinationMappings, ExtendedMultiMappingStore sharedSourceMappings) {
		for (Mapping optimizationMapping : sharedDestinationMappings) {
			Tree srcMapped = optimizationMapping.first;
			Tree dstMapped = optimizationMapping.second;
			if (this.getDsts(srcMapped) != null) {
				for (Tree dstForSrc : new LinkedHashSet<>(this.getDsts(srcMapped))) {
					if (sameFile(dstMapped, dstForSrc))
						removeMapping(srcMapped, dstForSrc);
				}
			}
		}
		for (Mapping optimizationMapping : sharedSourceMappings) {
			Tree srcMapped = optimizationMapping.first;
			Tree dstMapped = optimizationMapping.second;
			if (this.getSrcs(dstMapped) != null) {
				for (Tree srcForDst : new LinkedHashSet<>(this.getSrcs(dstMapped))) {
					if (sameFile(srcMapped, srcForDst))
						removeMapping(srcForDst, dstMapped);
				}
			}
		}
		replaceWithOptimizedMappings(optimizationMappings);
		for (Mapping optimizationMapping : sharedDestinationMappings) {
			this.addMapping(optimizationMapping.first, optimizationMapping.second);
		}
		for (Mapping optimizationMapping : sharedSourceMappings) {
			this.addMapping(optimizationMapping.first, optimizationMapping.second);
		}
	}

    private boolean sameFile(Tree t1, Tree t2) {
        // find the most parent of both, and compare
        Tree t1_p = TreeUtilFunctions.getParentUntilType(t1, LANG1.COMPILATION_UNIT);
        Tree t2_p = TreeUtilFunctions.getParentUntilType(t2, LANG2.COMPILATION_UNIT);
        if(t1_p == null && t2_p == null) {
            t1_p = TreeUtilFunctions.getParentUntilType(t1, LANG1.MODULE);
            t2_p = TreeUtilFunctions.getParentUntilType(t2, LANG2.MODULE);
        }
        if(t1_p == null && t2_p == null) {
            t1_p = TreeUtilFunctions.getParentUntilType(t1, LANG1.SOURCE_FILE);
            t2_p = TreeUtilFunctions.getParentUntilType(t2, LANG2.SOURCE_FILE);
        }
        if(t1_p == null && t2_p == null) {
            t1_p = TreeUtilFunctions.getParentUntilType(t1, LANG1.PROGRAM);
            t2_p = TreeUtilFunctions.getParentUntilType(t2, LANG2.PROGRAM);
        }
        if(t1_p == null && t2_p == null) {
            t1_p = TreeUtilFunctions.getParentUntilType(t1, LANG1.TRANSLATION_UNIT);
            t2_p = TreeUtilFunctions.getParentUntilType(t2, LANG2.TRANSLATION_UNIT);
        }
        return Objects.equals(t1_p, t2_p);
    }
}
