package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.tree.Tree;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.graph.cluster.traverse.NarrativeElement;
import org.refactoringminer.astDiff.utils.Constants;
import javax.annotation.Nullable;
import java.util.*;

// The declarations of a change of another chapter that the changes of a unit rely on
final class UsedParts {
  // The statements holding the changes of another unit that the changes of the unit rely on within the body of the member
  // holding both, as a block of a member changed in place reading a local another block declares or assigns (see
  // NarrativeElement#isBlock): the block relies on that statement, not on the whole diff of the other block, which its
  // own chapter reviews (processRequest of rocketmq_9048: the declarations of the request header and the filters, read by
  // every later block, would print a block of 150 lines in each of them); null when a change is relied on from outside
  // the member holding it, or lies out of a statement of its body
  @Nullable
  static List<Node> reliedStatements(List<DiffNode> group, Map<Node, DiffNode> allChangeDiffNodes,
                                             UnitDependencies dependencies) {
    Map<Tree, Node> statements = new LinkedHashMap<>();
    for (Node side : dependencies.sides()) {
      DiffNode owner = allChangeDiffNodes.get(side);
      if (owner == null || !group.contains(owner)) {
        continue;
      }
      Tree statement = side.getRM().statementTree();
      if (side.getRM().operation() == null || statement == null) {
        return null;
      }
      for (Node main : dependencies.relyingMains(side)) {
        if (main.getRM().operation() != side.getRM().operation() || !main.getPath().equals(side.getPath())) {
          return null;
        }
      }
      statements.putIfAbsent(statement, side.part(statement));
    }
    return statements.isEmpty() ? null : new ArrayList<>(statements.values());
  }

  // The declarations that the changes of the unit use within the change another unit presents, each of the revision of
  // the code using it, as the relations of the graph give them (see Edge#getUsedParts); null when one of them relies on
  // the change as a whole
  static List<Node> usedParts(List<DiffNode> group, Map<Node, DiffNode> allChangeDiffNodes, UnitDependencies dependencies,
                                      Set<Graph<Node, Edge>> graphs) {
    Map<Tree, Node> parts = new LinkedHashMap<>();
    for (Node side : dependencies.sides()) {
      DiffNode owner = allChangeDiffNodes.get(side);
      if (owner == null || !group.contains(owner)) {
        continue;
      }
      Constants constants = new Constants(side.getPath());
      for (Node main : dependencies.relyingMains(side)) {
        boolean related = false;
        for (Graph<Node, Edge> graph : graphsHolding(graphs, side, main)) {
          for (Edge edge : graph.getAllEdges(side, main)) {
            if (!edge.getType().equals(EdgeType.DEF_USE)) {
              continue;
            }
            if (edge.getUsedParts() == null || !addParts(parts, side, constants, edge.getUsedParts())) {
              return null;
            }
            related = true;
          }
        }
        // A change relied on by a relation the order does not follow is relied on for the code it names, as the write of
        // a field the main reads (see Node#getShownReliedParts)
        if (!related && main.getShownReliance().contains(side)) {
          if (main.getShownReliedParts(side).isEmpty()) {
            return null;
          }
          related = true;
          for (Tree part : main.getShownReliedParts(side)) {
            parts.putIfAbsent(part, side.part(part));
          }
        }
        // A change of an earlier chapter a usage the main's diff shows uses is relied on for the declarations that usage
        // uses (see CrossChapterReliance#usageReliance)
        Set<Tree> usageParts = related ? null : dependencies.usageParts(main, side);
        if (usageParts != null) {
          if (usageParts.isEmpty()) {
            return null;
          }
          related = true;
          if (!addParts(parts, side, constants, usageParts)) {
            return null;
          }
        }
        // A change relied on through unchanged code (a bridge, see DerivedRelations#processBridges) is relied on for what that
        // code uses of it, as a test creating an IndexSettings by the unchanged constructor delegating to the changed one
        // (es_112963) relies on the changed constructor, which the delegating call names
        if (!related) {
          for (Graph<Node, Edge> graph : graphsHolding(graphs, side, main)) {
            for (Edge edge : graph.outgoingEdgesOf(side)) {
              Node bridge = graph.getEdgeTarget(edge);
              if (!edge.getType().equals(EdgeType.DEF_USE) || !bridge.isExtension() || graph.getAllEdges(bridge, main).stream()
                      .noneMatch(bridgeEdge -> bridgeEdge.getType().equals(EdgeType.DEF_USE))) {
                continue;
              }
              if (edge.getUsedParts() == null || !addParts(parts, side, constants, edge.getUsedParts())) {
                return null;
              }
              related = true;
            }
          }
        }
        if (!related) {
          return null;
        }
      }
    }
    if (parts.isEmpty()) {
      return null;
    }
    // A declaration within another is printed with it
    List<Node> outer = new ArrayList<>();
    for (Node part : parts.values()) {
      boolean within = parts.values().stream().map(Node::getTree).anyMatch(other -> other != part.getTree()
              && other.getPos() <= part.getTree().getPos() && part.getTree().getEndPos() <= other.getEndPos());
      if (!within) {
        outer.add(part);
      }
    }
    outer.sort(Comparator.comparingInt(part -> part.getTree().getPos()));
    return outer;
  }

  // The declarations of the change the code using it names, each as the part of the change holding it: a type the diffs
  // create or hand on by its header, as the types they rely on for what they are. False when the change holds one of them
  // as no part
  private static boolean addParts(Map<Tree, Node> parts, Node side, Constants constants, Collection<Tree> used) {
    for (Tree part : used) {
      Node partNode = constants.isType(part.getType().name) ? side.typeHeaderPart(part) : side.part(part);
      if (partNode == null) {
        return false;
      }
      parts.putIfAbsent(part, partNode);
    }
    return true;
  }

  // The graphs of the unit holding both nodes
  private static List<Graph<Node, Edge>> graphsHolding(Set<Graph<Node, Edge>> graphs, Node side, Node main) {
    return graphs.stream().filter(graph -> graph.containsVertex(side) && graph.containsVertex(main)).toList();
  }
}
