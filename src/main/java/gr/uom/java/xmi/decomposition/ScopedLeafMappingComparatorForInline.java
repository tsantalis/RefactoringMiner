package gr.uom.java.xmi.decomposition;

import java.util.Comparator;
import java.util.Set;

public class ScopedLeafMappingComparatorForInline implements Comparator<LeafMapping> {
	private AbstractCodeMapping parentMapping;
	private Set<AbstractCodeMapping> callerMappings;
	
	public ScopedLeafMappingComparatorForInline(AbstractCodeMapping parentMapping, Set<AbstractCodeMapping> callerMappings) {
		this.parentMapping = parentMapping;
		this.callerMappings = callerMappings;
	}

	@Override
	public int compare(LeafMapping o1, LeafMapping o2) {
		if(parentMapping != null) {
			if(parentMapping.getFragment2().getLocationInfo().subsumes(o1.getFragment2().getLocationInfo()) &&
					!parentMapping.getFragment2().getLocationInfo().subsumes(o2.getFragment2().getLocationInfo())) {
				return -1;
			}
			else if(!parentMapping.getFragment2().getLocationInfo().subsumes(o1.getFragment2().getLocationInfo()) &&
					parentMapping.getFragment2().getLocationInfo().subsumes(o2.getFragment2().getLocationInfo())) {
				return 1;
			}
			//the block of an inlined statement may be inlined too, and thus only the statements directly in the inlined method body are comparable (HdrHistogram 0e65ac4d),
			//i.e., the call directly in the loop does not correspond to the statement in the nested if, which has its own call (deeplearning4j 91cdfa1f)
			if(!(o1.identicalFragments() && o2.identicalFragments()) && o1.compareCalls(o2) == 0 &&
					LeafMapping.directlyWithinMethodBody(o1.getFragment1()) && LeafMapping.directlyWithinMethodBody(o2.getFragment1())) {
				int nestedInMappedBlock = Boolean.compare(LeafMapping.nestedInMappedBlock(o1.getFragment2(), parentMapping, callerMappings, AbstractCodeMapping::getFragment2),
						LeafMapping.nestedInMappedBlock(o2.getFragment2(), parentMapping, callerMappings, AbstractCodeMapping::getFragment2));
				if(nestedInMappedBlock != 0) {
					return nestedInMappedBlock;
				}
			}
		}
		return o1.compareTo(o2);
	}
}
