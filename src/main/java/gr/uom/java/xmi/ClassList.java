package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

//the classes of a model with a lookup by name, which is renewed after the list changes, as the callers of UMLModel.getClassList() may remove classes
class ClassList extends ArrayList<UMLClass> {
	private record Index(int modCount, Map<String, List<UMLClass>> classesByName) {}
	private transient volatile Index index;

	//the classes with the name, in the order of the list
	List<UMLClass> withName(String name) {
		Index current = index;
		if(current == null || current.modCount() != modCount) {
			Map<String, List<UMLClass>> classesByName = new HashMap<>();
			for(UMLClass umlClass : this) {
				classesByName.computeIfAbsent(umlClass.getName(), key -> new ArrayList<>()).add(umlClass);
			}
			current = new Index(modCount, classesByName);
			index = current;
		}
		return current.classesByName().getOrDefault(name, List.of());
	}
}
