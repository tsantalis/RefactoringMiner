package gr.uom.java.xmi.decomposition;

import java.util.Comparator;

public class ScopedLeafMappingComparatorForInline implements Comparator<LeafMapping> {
	private AbstractCodeMapping parentMapping;
	
	public ScopedLeafMappingComparatorForInline(AbstractCodeMapping parentMapping) {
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
			if(parentMapping.getFragment2().getLocationInfo().subsumes(o1.getFragment2().getLocationInfo()) &&
					!parentMapping.getFragment2().getLocationInfo().subsumes(o2.getFragment2().getLocationInfo())) {
				return -1;
			}
			else if(!parentMapping.getFragment2().getLocationInfo().subsumes(o1.getFragment2().getLocationInfo()) &&
					parentMapping.getFragment2().getLocationInfo().subsumes(o2.getFragment2().getLocationInfo())) {
				return 1;
			}
		}
		return o1.compareTo(o2);
	}
}
