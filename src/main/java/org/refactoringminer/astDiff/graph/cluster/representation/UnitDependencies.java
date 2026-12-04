package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.graph.Node;
import org.refactoringminer.astDiff.graph.cluster.traverse.NarrativeElement;

import java.util.*;

class UnitDependencies {
  private final Set<Node> mains = new HashSet<>();
  private final Map<Node, Set<Node>> sidesToMains = new HashMap<>();
  private final List<List<Node>> globalSides = new ArrayList<>();
  private final List<List<Node>> localSides = new ArrayList<>();

  private final Map<Node, Map<Node, Set<Tree>>> usageParts;

  // The mains rely on their sides, and on the shown sides given for them: changes of other chapters a main relies on by
  // a relation the order of the narrative does not follow (see Node#getShownReliance), or by a usage of them its diff
  // shows, for the declarations that usage uses (see CrossChapterReliance#usageReliance)
  UnitDependencies(List<NarrativeElement> elements, Map<Node, Set<Node>> shownSides, Map<Node, Map<Node, Set<Tree>>> usageParts) {
    this.usageParts = usageParts;
    Map<Node, Integer> sideElementsCount = new HashMap<>();
    List<Set<Node>> elementsSides = new ArrayList<>();
    for (NarrativeElement element : elements) {
      Set<Node> elementSides = new HashSet<>();
      for (Map.Entry<Node, Set<Node>> mainToSides : element.getMainsToSides().entrySet()) {
        Node main = mainToSides.getKey();
        mains.add(main);
        Set<Node> sides = new LinkedHashSet<>(mainToSides.getValue());
        sides.addAll(shownSides.getOrDefault(main, Set.of()));
        for (Node side : sides) {
          sidesToMains.computeIfAbsent(side, s -> new HashSet<>()).add(main);
          elementSides.add(side);
        }
      }

      for (Node side : elementSides) {
        sideElementsCount.merge(side, 1, Integer::sum);
      }
      elementsSides.add(elementSides);
    }

    // A side of multiple elements is global and printed once, before the first element it exists in
    Set<Node> printedGlobalSides = new HashSet<>();
    for (Set<Node> elementSides : elementsSides) {
      List<Node> elementGlobalSides = new ArrayList<>();
      List<Node> elementLocalSides = new ArrayList<>();
      for (Node side : elementSides) {
        if (!isDependency(side)) {
          continue;
        }

        if (sideElementsCount.get(side) == 1) {
          elementLocalSides.add(side);
        } else if (printedGlobalSides.add(side)) {
          elementGlobalSides.add(side);
        }
      }

      globalSides.add(elementGlobalSides.stream().sorted(Node.DEPENDENCY_COMPARATOR).toList());
      localSides.add(elementLocalSides.stream().sorted(Node.DEPENDENCY_COMPARATOR).toList());
    }
  }

  // A changed side is already printed as a change when it is a main within the unit
  private boolean isDependency(Node side) {
    return !(side.isBase() && mains.contains(side));
  }

  List<Node> globalSidesBefore(int elementIndex) {
    return globalSides.get(elementIndex);
  }

  List<Node> localSidesOf(int elementIndex) {
    return localSides.get(elementIndex);
  }

  Set<Node> sides() {
    return sidesToMains.keySet();
  }

  // The declarations of a change of an earlier chapter the main relies on by a usage of it its diff shows, none for the
  // change as a whole; null when the main does not rely on it so
  Set<Tree> usageParts(Node main, Node side) {
    return usageParts.getOrDefault(main, Map.of()).get(side);
  }

  Set<Node> relyingMains(Node dependency) {
    return sidesToMains.getOrDefault(dependency, Set.of());
  }
}
