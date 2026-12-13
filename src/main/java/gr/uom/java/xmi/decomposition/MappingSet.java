package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

//the mappings of a mapper, indexed by their first fragment, so that a mapping of two given fragments is found without scanning the mappings,
//as LeafMapping.compareTo asks for the mapping of the previous or next statements in every comparison, i.e., for each of the 8,876 statements
//of the module body of material-ui df07ba51 packages/material-ui-icons/lib/index.js, with as many candidate mappings (issue #1269)
class MappingSet extends LinkedHashSet<AbstractCodeMapping> {
	private static final long serialVersionUID = 1L;
	private final Map<AbstractCodeFragment, List<AbstractCodeMapping>> mappingsByFragment1 = new IdentityHashMap<>();

	//whether a mapping maps exactly these fragments, as the same objects
	boolean containsMapping(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		List<AbstractCodeMapping> mappings = mappingsByFragment1.get(fragment1);
		if(mappings != null) {
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping.getFragment2() == fragment2) {
					return true;
				}
			}
		}
		return false;
	}

	@Override
	public boolean add(AbstractCodeMapping mapping) {
		boolean added = super.add(mapping);
		if(added) {
			mappingsByFragment1.computeIfAbsent(mapping.getFragment1(), fragment -> new ArrayList<>()).add(mapping);
		}
		return added;
	}

	@Override
	public boolean remove(Object o) {
		boolean removed = super.remove(o);
		if(removed) {
			unindex((AbstractCodeMapping)o);
		}
		return removed;
	}

	@Override
	public void clear() {
		super.clear();
		mappingsByFragment1.clear();
	}

	@Override
	public Iterator<AbstractCodeMapping> iterator() {
		Iterator<AbstractCodeMapping> iterator = super.iterator();
		return new Iterator<AbstractCodeMapping>() {
			private AbstractCodeMapping last;

			@Override
			public boolean hasNext() {
				return iterator.hasNext();
			}

			@Override
			public AbstractCodeMapping next() {
				last = iterator.next();
				return last;
			}

			@Override
			public void remove() {
				iterator.remove();
				unindex(last);
			}
		};
	}

	private void unindex(AbstractCodeMapping mapping) {
		List<AbstractCodeMapping> mappings = mappingsByFragment1.get(mapping.getFragment1());
		if(mappings != null) {
			mappings.remove(mapping);
			if(mappings.isEmpty()) {
				mappingsByFragment1.remove(mapping.getFragment1());
			}
		}
	}
}
