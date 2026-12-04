package org.refactoringminer.astDiff.actions.editscript;

import com.github.gumtreediff.actions.EditScript;
import com.github.gumtreediff.actions.model.Action;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import org.refactoringminer.astDiff.actions.model.MultiMove;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;

import java.util.*;

/**
 * @author  Pourya Alikhani Fard pouryafard75@gmail.com
 */
public class MultiMoveActionGenerator implements ExtendedEditScriptGenerator {
	protected Map<Tree, List<MultiMove>> actionMapSrc = new HashMap<>();
	protected Map<Tree, List<MultiMove>> actionMapDst = new HashMap<>();
	private final List<Action> actions = new ArrayList<>();
	//the multi-mapping store keeps its nodes in hash sets of identity-hashed trees, whose order differs between runs, so the
	//nodes are visited in source order and the actions (and the group ids the WebDiff marks show) do not depend on that order
	private static final Comparator<Tree> SOURCE_ORDER = Comparator.<Tree>comparingInt(Tree::getPos)
			.thenComparingInt(Tree::getEndPos)
			.thenComparingInt(t -> t.getParents().size())
			.thenComparing(t -> t.getType().name)
			.thenComparing(Tree::getLabel);

	@Override
	public EditScript computeActions(ExtendedMultiMappingStore mappings, Map<String, TreeContext> parentContextMap, Map<String, TreeContext> childContextMap) {
		addMultiMappings(mappings);
		return toEditScript(actions);
	}

	/**
	 * One action per multi-mapping; the multi-mappings connected through a shared node form a group,
	 * i.e., a source mapped to two destinations, one of which is also mapped to another source.
	 */
	private void addMultiMappings(ExtendedMultiMappingStore mappings) {
		List<Tree> dsts = new ArrayList<>(mappings.dstToSrcMultis().keySet());
		dsts.sort(SOURCE_ORDER);
		Map<Tree, Tree> groupRoots = new IdentityHashMap<>();
		for (Tree dst : dsts)
			for (Tree src : mappings.getSrcs(dst))
				union(groupRoots, src, dst);
		Map<Tree, Integer> groupIds = new IdentityHashMap<>();
		for (Tree dst : dsts) {
			int groupId = groupIds.computeIfAbsent(find(groupRoots, dst), root -> groupIds.size() + 1);
			List<Tree> srcs = new ArrayList<>(mappings.getSrcs(dst));
			srcs.sort(SOURCE_ORDER);
			for (Tree src : srcs)
				addAction(src, dst, groupId);
		}
	}

	private static Tree find(Map<Tree, Tree> roots, Tree node) {
		Tree root = node;
		while (roots.containsKey(root) && roots.get(root) != root)
			root = roots.get(root);
		roots.put(node, root);
		return root;
	}

	private static void union(Map<Tree, Tree> roots, Tree a, Tree b) {
		Tree rootA = find(roots, a);
		Tree rootB = find(roots, b);
		roots.putIfAbsent(rootA, rootA);
		if (rootA != rootB)
			roots.put(rootB, rootA);
	}

	private void addAction(Tree srcTree, Tree dstTree, int groupId) {
		boolean updated = false;
		//compare the labels and not the hashes, as the hashes include the types, which differ in cross-language mappings (e.g., Java SimpleName and Kotlin simple_identifier)
		if (srcTree.isLeaf() && dstTree.isLeaf())
			updated = !srcTree.getLabel().equals(dstTree.getLabel());
		MultiMove action = new MultiMove(srcTree, dstTree, -1, groupId, updated);
		if (!actions.contains(action)) {
			actions.add(action);
			actionMapSrc.computeIfAbsent(srcTree, k -> new ArrayList<>()).add(action);
			actionMapDst.computeIfAbsent(dstTree, k -> new ArrayList<>()).add(action);
		}
	}

	protected static EditScript toEditScript(List<Action> actions) {
		EditScript result = new EditScript();
		for (Action action : actions) {
			result.add(action);
		}
		return result;
	}
}
