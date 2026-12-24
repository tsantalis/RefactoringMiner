package gr.uom.java.xmi.decomposition;

import java.util.Comparator;

public class ScopedLeafMappingComparatorForExtract implements Comparator<LeafMapping> {
	private AbstractCodeMapping parentMapping;
	
	public ScopedLeafMappingComparatorForExtract(AbstractCodeMapping parentMapping) {
		this.parentMapping = parentMapping;
	}

	@Override
	public int compare(LeafMapping o1, LeafMapping o2) {
		//the already mapped statements are stronger evidence than the scope of the call, i.e., when the call moved into another block (htsjdk 210045f0)
		int mappedSurroundingStatements = o1.compareMappedSurroundingStatements(o2);
		if(mappedSurroundingStatements != 0) {
			return mappedSurroundingStatements;
		}
		if(parentMapping != null) {
			if(parentMapping.getFragment1().getLocationInfo().subsumes(o1.getFragment1().getLocationInfo()) &&
					!parentMapping.getFragment1().getLocationInfo().subsumes(o2.getFragment1().getLocationInfo())) {
				return -1;
			}
			else if(!parentMapping.getFragment1().getLocationInfo().subsumes(o1.getFragment1().getLocationInfo()) &&
					parentMapping.getFragment1().getLocationInfo().subsumes(o2.getFragment1().getLocationInfo())) {
				return 1;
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
