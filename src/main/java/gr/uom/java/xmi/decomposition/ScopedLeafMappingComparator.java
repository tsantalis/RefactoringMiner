package gr.uom.java.xmi.decomposition;

import java.util.Comparator;
import java.util.Set;
import java.util.function.Function;

import gr.uom.java.xmi.LocationInfo.CodeElementType;

//compares the candidate mappings of the statements in an extracted or inlined method within the scope of its call,
//the calling method is on the side of fragment1 for an extracted method, and on the side of fragment2 for an inlined method
public class ScopedLeafMappingComparator implements Comparator<LeafMapping> {
	private final AbstractCodeMapping scope;
	private final Set<AbstractCodeMapping> callerMappings;
	private final Function<AbstractCodeMapping, AbstractCodeFragment> callerSide;
	private final Function<AbstractCodeMapping, AbstractCodeFragment> calledSide;

	public ScopedLeafMappingComparator(AbstractCodeMapping scope, Set<AbstractCodeMapping> callerMappings, boolean inlined) {
		this.scope = scope;
		this.callerMappings = callerMappings;
		this.callerSide = inlined ? AbstractCodeMapping::getFragment2 : AbstractCodeMapping::getFragment1;
		this.calledSide = inlined ? AbstractCodeMapping::getFragment1 : AbstractCodeMapping::getFragment2;
	}

	@Override
	public int compare(LeafMapping o1, LeafMapping o2) {
		int withinScope = Boolean.compare(withinScope(o2), withinScope(o1));
		if(withinScope != 0) {
			return withinScope;
		}
		//the block of an extracted or inlined statement may be extracted or inlined too, and thus only the statements directly in the body of the called method are comparable (HdrHistogram 0e65ac4d),
		//i.e., the call directly in the loop does not correspond to the statement in the nested if, which has its own call (deeplearning4j 91cdfa1f)
		if(!(o1.identicalFragments() && o2.identicalFragments()) && o1.compareCalls(o2) == 0 &&
				LeafMapping.directlyWithinMethodBody(calledSide.apply(o1)) && LeafMapping.directlyWithinMethodBody(calledSide.apply(o2))) {
			int nestedInMappedBlock = Boolean.compare(nestedInMappedBlock(o1), nestedInMappedBlock(o2));
			if(nestedInMappedBlock != 0) {
				return nestedInMappedBlock;
			}
		}
		return o1.compareTo(o2);
	}

	private boolean withinScope(LeafMapping mapping) {
		return callerSide.apply(scope).getLocationInfo().subsumes(callerSide.apply(mapping).getLocationInfo());
	}

	//the statement is in a block nested in the scope of the call, which is already mapped to another block in the scope of the call, and thus the block remains in the calling method
	private boolean nestedInMappedBlock(LeafMapping leafMapping) {
		for(CompositeStatementObject parent = callerSide.apply(leafMapping).getParent(); parent != null && parent != callerSide.apply(scope); parent = parent.getParent()) {
			if(!parent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				for(AbstractCodeMapping mapping : callerMappings) {
					if(callerSide.apply(mapping) == parent && scope.getFragment1().getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) &&
							scope.getFragment2().getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
						return true;
					}
				}
			}
		}
		return false;
	}
}
