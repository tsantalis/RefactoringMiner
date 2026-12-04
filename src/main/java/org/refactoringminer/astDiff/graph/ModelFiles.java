package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The classes of a model by the file declaring them, in the order of its class list. A model only grows, files being
 * attached at the end of its class list, so the index of a model is extended to the classes added since it was last
 * read, rather than the whole list being searched on every lookup.
 */
final class ModelFiles {
  private final Map<UMLModel, Index> indexes = new IdentityHashMap<>();

  private static final class Index {
    private int indexedClasses = 0;
    private final Map<String, List<UMLClass>> classesByPath = new HashMap<>();
  }

  /** The classes the model holds of the file, as a list of their own, which the model growing later leaves as it is. */
  List<UMLClass> classesOf(UMLModel umlModel, String path) {
    List<UMLClass> classes = indexOf(umlModel).classesByPath.get(path);
    return classes == null ? List.of() : List.copyOf(classes);
  }

  boolean holds(UMLModel umlModel, String path) {
    return indexOf(umlModel).classesByPath.containsKey(path);
  }

  private Index indexOf(UMLModel umlModel) {
    Index index = indexes.computeIfAbsent(umlModel, key -> new Index());
    List<UMLClass> classList = umlModel.getClassList();
    for (; index.indexedClasses < classList.size(); index.indexedClasses++) {
      UMLClass umlClass = classList.get(index.indexedClasses);
      index.classesByPath.computeIfAbsent(umlClass.getSourceFile(), key -> new ArrayList<>()).add(umlClass);
    }
    return index;
  }
}
