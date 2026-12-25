package gr.uom.java.xmi.decomposition;

import java.util.Comparator;
import java.util.Set;

public class ScopedLeafMappingComparatorForExtract implements Comparator<LeafMapping> {
	private AbstractCodeMapping parentMapping;
	private Set<AbstractCodeMapping> callerMappings;
	
	public ScopedLeafMappingComparatorForExtract(AbstractCodeMapping parentMapping, Set<AbstractCodeMapping> callerMappings) {
		this.parentMapping = parentMapping;
		this.callerMappings = callerMappings;
	}

	@Override
	public int compare(LeafMapping o1, LeafMapping o2) {
		if(parentMapping != null) {
			if(parentMapping.getFragment1().getLocationInfo().subsumes(o1.getFragment1().getLocationInfo()) &&
					!parentMapping.getFragment1().getLocationInfo().subsumes(o2.getFragment1().getLocationInfo())) {
				return -1;
			}
			else if(!parentMapping.getFragment1().getLocationInfo().subsumes(o1.getFragment1().getLocationInfo()) &&
					parentMapping.getFragment1().getLocationInfo().subsumes(o2.getFragment1().getLocationInfo())) {
				return 1;
			}
			//the block of an extracted statement may be extracted too, and thus only the statements directly in the extracted method body are comparable (HdrHistogram 0e65ac4d),
			//i.e., the call directly in the loop does not correspond to the statement in the nested if, which has its own call (deeplearning4j 91cdfa1f)
			if(!(o1.identicalFragments() && o2.identicalFragments()) && o1.compareCalls(o2) == 0 &&
					LeafMapping.directlyWithinMethodBody(o1.getFragment2()) && LeafMapping.directlyWithinMethodBody(o2.getFragment2())) {
				int nestedInMappedBlock = Boolean.compare(LeafMapping.nestedInMappedBlock(o1.getFragment1(), parentMapping, callerMappings, AbstractCodeMapping::getFragment1),
						LeafMapping.nestedInMappedBlock(o2.getFragment1(), parentMapping, callerMappings, AbstractCodeMapping::getFragment1));
				if(nestedInMappedBlock != 0) {
					return nestedInMappedBlock;
				}
			}
		}
		/*
		AbstractCodeMapping previousMapping = scopedMappingData.getPreviousMapping();
		AbstractCodeMapping nextMapping = scopedMappingData.getNextMapping();
		if(previousMapping != null && nextMapping != null) {
			boolean o1IsWithinRange = o1.getFragment1().getLocationInfo().getStartLine() > previousMapping.getFragment1().getLocationInfo().getStartLine() &&
					o1.getFragment1().getLocationInfo().getStartLine() < nextMapping.getFragment1().getLocationInfo().getStartLine();
			boolean o2IsWithinRange = o2.getFragment1().getLocationInfo().getStartLine() > previousMapping.getFragment1().getLocationInfo().getStartLine() &&
					o2.getFragment1().getLocationInfo().getStartLine() < nextMapping.getFragment1().getLocationInfo().getStartLine();
			if(o1IsWithinRange && !o2IsWithinRange) {
				return -1;
			}
			else if(!o1IsWithinRange && o2IsWithinRange) {
				return 1;
			}
		}
		*/
		return o1.compareTo(o2);
	}
}
