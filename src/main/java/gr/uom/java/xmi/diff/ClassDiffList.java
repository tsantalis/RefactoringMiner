package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

//a list of class diffs with a lookup by class name, which is renewed after the list changes
class ClassDiffList<T extends UMLClassBaseDiff> extends ArrayList<T> {
	private record Index<T>(int modCount, Map<String, T> classDiffsByName) {}
	//the move candidates are mapped in parallel
	private transient volatile Index<T> index;

	//the first class diff matching the name
	T find(String className) {
		Index<T> current = index;
		if(current == null || current.modCount() != modCount) {
			Map<String, T> classDiffsByName = new HashMap<>();
			for(T classDiff : this) {
				for(String name : classDiff.matchedNames()) {
					classDiffsByName.putIfAbsent(name, classDiff);
				}
			}
			current = new Index<>(modCount, classDiffsByName);
			index = current;
		}
		return current.classDiffsByName().get(className);
	}
}
