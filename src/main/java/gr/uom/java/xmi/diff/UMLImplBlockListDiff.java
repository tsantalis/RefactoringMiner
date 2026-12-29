package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BiPredicate;

import org.apache.commons.lang3.tuple.Pair;

import gr.uom.java.xmi.UMLImplBlock;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;

//the impl blocks of two versions of a Rust type, or the blocks whose functions moved between two types
public class UMLImplBlockListDiff {
	private final List<UMLImplBlock> removedBlocks;
	private final List<UMLImplBlock> addedBlocks;
	private final List<Pair<UMLImplBlock, UMLImplBlock>> commonBlocks = new ArrayList<>();
	private final List<UMLOperationBodyMapper> mappers;

	public UMLImplBlockListDiff(Collection<UMLImplBlock> oldBlocks, Collection<UMLImplBlock> newBlocks, List<UMLOperationBodyMapper> mappers) {
		this.removedBlocks = new ArrayList<>(oldBlocks);
		this.addedBlocks = new ArrayList<>(newBlocks);
		this.mappers = mappers;
		//the blocks having the most matched functions, since a type can have many blocks with the same header, i.e., impl Path {...}
		pairBlocksWithMatchedFunctions();
	}

	//the blocks of the same type without matched functions, i.e., impl Error for ParseError {}
	public void pairBlocksWithSameHeader() {
		pairBlocks((block1, block2) -> block1.toString().equals(block2.toString()));
		pairBlocks((block1, block2) -> sameName(block1.getTraitType(), block2.getTraitType()) && sameName(block1.getSelfType(), block2.getSelfType()));
	}

	private void pairBlocksWithMatchedFunctions() {
		while(true) {
			Pair<UMLImplBlock, UMLImplBlock> best = null;
			int bestCount = 0;
			for(UMLImplBlock block1 : removedBlocks) {
				for(UMLImplBlock block2 : addedBlocks) {
					int count = matchedFunctions(block1, block2);
					if(count > bestCount || count > 0 && count == bestCount && !best.getLeft().toString().equals(best.getRight().toString()) && block1.toString().equals(block2.toString())) {
						best = Pair.of(block1, block2);
						bestCount = count;
					}
				}
			}
			if(best == null) {
				return;
			}
			pair(best.getLeft(), best.getRight());
		}
	}

	private int matchedFunctions(UMLImplBlock block1, UMLImplBlock block2) {
		int count = 0;
		for(UMLOperationBodyMapper mapper : mappers) {
			if(block1.getLocationInfo().subsumes(mapper.getContainer1().getLocationInfo()) && block2.getLocationInfo().subsumes(mapper.getContainer2().getLocationInfo())) {
				count++;
			}
		}
		return count;
	}

	private void pairBlocks(BiPredicate<UMLImplBlock, UMLImplBlock> corresponding) {
		for(UMLImplBlock block1 : new ArrayList<>(removedBlocks)) {
			for(UMLImplBlock block2 : addedBlocks) {
				if(corresponding.test(block1, block2)) {
					pair(block1, block2);
					break;
				}
			}
		}
	}

	private void pair(UMLImplBlock block1, UMLImplBlock block2) {
		commonBlocks.add(Pair.of(block1, block2));
		removedBlocks.remove(block1);
		addedBlocks.remove(block2);
	}

	private static boolean sameName(UMLType type1, UMLType type2) {
		return type1 == null || type2 == null ? type1 == type2 : type1.getClassType().equals(type2.getClassType());
	}

	public List<UMLImplBlock> getRemovedBlocks() {
		return removedBlocks;
	}

	public List<UMLImplBlock> getAddedBlocks() {
		return addedBlocks;
	}

	public List<Pair<UMLImplBlock, UMLImplBlock>> getCommonBlocks() {
		return commonBlocks;
	}
}
