package org.refactoringminer.astDiff.graph.cluster.representation;

import org.refactoringminer.astDiff.graph.*;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.cluster.traverse.NarrativeElement;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation.Presented;
import java.util.*;
import java.util.stream.Stream;

// The changes of the diffs of a unit and the ids of the diffs, as the parts of a unit read them
final class Diffs {
  static void putChanges(Map<Node, DiffNode> changeDiffNodes, DiffNode diffNode) {
    for (Node change : diffNode.getSrcChanges()) {
      changeDiffNodes.putIfAbsent(change, diffNode);
    }
    for (Node change : diffNode.getDstChanges()) {
      changeDiffNodes.putIfAbsent(change, diffNode);
    }
  }

  // The changes of the diff, those of the revision before first
  static List<Node> changesOf(DiffNode diffNode) {
    return changesOf(List.of(diffNode));
  }

  // The changes of the diffs, each diff's in turn
  static List<Node> changesOf(List<DiffNode> group) {
    List<Node> changes = new ArrayList<>();
    for (DiffNode member : group) {
      changes.addAll(member.getSrcChanges());
      changes.addAll(member.getDstChanges());
    }
    return changes;
  }

  static Set<DiffNode> servedDiffNodes(Collection<Node> dependencyNodes, UnitDependencies dependencies,
                                               Map<Node, DiffNode> changeDiffNodes) {
    Set<DiffNode> served = new HashSet<>();
    for (Node dependencyNode : dependencyNodes) {
      for (Node main : dependencies.relyingMains(dependencyNode)) {
        DiffNode diffNode = changeDiffNodes.get(main);
        if (diffNode != null) {
          served.add(diffNode);
        }
      }
    }

    return served;
  }

  static List<String> getOrderedIds(Set<DiffNode> served, List<DiffNode> diffNodes) {
    return diffNodes.stream().filter(served::contains).map(DiffNode::getPromptId).toList();
  }

  // The change of the graph a part is of (see Node#piece), the parts of its parts included
  static Node wholeOf(Node part) {
    Node whole = part;
    while (whole.getWhole() != null) {
      whole = whole.getWhole();
    }
    return whole;
  }

  // Whether the two nodes lie in the same file of the same revision
  static boolean sameFile(Node node, Node other) {
    return node.getSrcDst().equals(other.getSrcDst()) && node.getPath().equals(other.getPath());
  }

  // The nodes of the graph lying in the file of the node, in the order of the graph
  static Stream<Node> inFileOf(Graph<Node, Edge> graph, Node node) {
    return graph.vertexSet().stream().filter(other -> sameFile(other, node));
  }

  // One diff of the lines holding the changes of the diffs, at the paths and the location of the first
  static DiffNode joined(List<DiffNode> diffs, List<DiffNode.DiffLine> lines, int length) {
    List<Node> srcChanges = new ArrayList<>();
    List<Node> dstChanges = new ArrayList<>();
    for (DiffNode diff : diffs) {
      srcChanges.addAll(diff.getSrcChanges());
      dstChanges.addAll(diff.getDstChanges());
    }
    DiffNode first = diffs.get(0);
    return DiffNode.of(first.getSrcPath(), first.getDstPath(), srcChanges, dstChanges, first.getLocation(), lines, length);
  }

  // The graphs of the elements, each once
  static Set<Graph<Node, Edge>> graphsOf(List<NarrativeElement> elements) {
    Set<Graph<Node, Edge>> graphs = Collections.newSetFromMap(new IdentityHashMap<>());
    elements.forEach(element -> graphs.add(element.getGraph()));
    return graphs;
  }

  // The mains of the elements
  static Set<Node> mainsOf(List<NarrativeElement> elements) {
    Set<Node> mains = new HashSet<>();
    elements.forEach(element -> mains.addAll(element.getMainsToSides().keySet()));
    return mains;
  }

  // The chapter presenting the first of the changes presented, -1 for none: the changes of a unit read in one chapter
  static int chapterOf(Collection<Node> changes, Map<Node, Presented> presented) {
    return changes.stream().map(presented::get).filter(Objects::nonNull).mapToInt(Presented::chapter).findFirst().orElse(-1);
  }
}
