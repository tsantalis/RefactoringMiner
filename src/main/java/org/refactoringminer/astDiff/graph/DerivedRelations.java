package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.cluster.traverse.Util;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

/**
 * The relations derived from the relations already in the graph: a dependency holding a usage bridges the changes, a
 * changed member calling a changed member on a shown line relies on it, and a semantic context's own repeated relations
 * are pruned.
 */
final class DerivedRelations {
  private final ContentsContexts contentsContexts;
  private final Graph<Node, Edge> graph;
  private final Util util;
  private final NetworkGraph network;
  private final Counterparts counterparts;
  private final ChangeLocator locator;

  DerivedRelations(NetworkContext shared) {
    this.contentsContexts = shared.contentsContexts();
    this.graph = shared.graph();
    this.util = shared.util();
    this.network = shared.network();
    this.counterparts = shared.counterparts();
    this.locator = shared.locator();
  }

  // Unchanged code a change uses (a dependency) which holds a usage of other changes bridges them: the change relies on
  // those changes through it, as a caller relies on the state a changed method sets that the callee it calls reads. The
  // dependency uses the changes its usages use. A dependency which is a usage itself, as a field initialized by calling
  // a changed constructor, has these edges already
  // A bridge of several unchanged members is a path of value flow rather than a chain of calls (a constructor calling a
  // method reading a static field a changed method initializes): ValueFlowRelations#processValueSources relates the
  // usage at its end
  void processBridges() {
    List<Node> extensions = graph.vertexSet().stream().filter(node -> node.isExtension() && node.isDst()).toList();
    for (Node dependency : extensions) {
      if (graph.outgoingEdgesOf(dependency).stream().noneMatch(edge -> edge.getType().equals(EdgeType.DEF_USE)
              && !graph.getEdgeTarget(edge).isExtension())) {
        continue;
      }
      // A local is printed as the code declaring it
      Tree dependencyTree = dependency.getDeclaration().getTree();
      for (Node usage : extensions) {
        Tree usageTree = usage.getTree();
        if (usage == dependency || !usage.getPath().equals(dependency.getPath())
                || usageTree.getPos() < dependencyTree.getPos() || dependencyTree.getEndPos() < usageTree.getEndPos()) {
          continue;
        }
        for (Edge edge : new ArrayList<>(graph.incomingEdgesOf(usage))) {
          Node used = graph.getEdgeSource(edge);
          if (edge.getType().equals(EdgeType.DEF_USE) && !used.isExtension()) {
            // The dependency uses of the changes what its usage does, as the delegating call of a constructor names the
            // constructor it calls, which the code relying on the changes through the dependency reads of them
            if (edge.getUsedParts() != null) {
              network.pendUsedParts(dependency, used, edge.getUsedParts());
            }
            network.addDefUse(used, dependency);
          }
        }
      }
    }
  }

  // A changed member calling a changed member on one of its unchanged lines relies on that change where its diff shows the
  // call (stage 6 of the TODO on data and control flow, ordering by uses on unchanged lines of printed diffs), as the
  // datagram read loop of netty_14031 does on the changed continueReading its `while` calls. The diff shows that line
  // (the representation reveals a usage lying within the window of a diff, see WindowMarks#revealRelated), and a
  // diff showing a usage is served by the diffs it uses only when it reads after them; with no relation between the two
  // changes the callee's diff may read after the caller's, which then shows a call whose new behaviour it never explains:
  // a reviewer reads the loop on the old meaning of the call, and only an agent going back from the callee to every diff
  // calling it on lines nothing marks catches the effect. The caller relies on the callee as a change calling it anew
  // does, so the callee reads first and serves it. The window of a diff holds every change of the member, so the usage
  // is taken to be shown when it lies within the innermost code of the new revision holding all of them (a change of the
  // old revision by the code of the new revision it lies in); a usage outside it, which the diff may leave out, reads as a
  // usage element of its own instead. A member with no change in the new revision prints no new code a call could be on
  void processShownUsages() {
    SrcDst srcDst = SrcDst.DST;
    List<Node> usages = graph.vertexSet().stream().filter(node -> node.isExtension() && node.isDst() && node.hasUses()).toList();
    for (Node usage : usages) {
      List<Node> used = graph.incomingEdgesOf(usage).stream().filter(edge -> edge.getType().equals(EdgeType.DEF_USE))
              .map(graph::getEdgeSource).filter(node -> !node.isExtension() && !node.isContext()).toList();
      if (used.isEmpty()) {
        continue;
      }
      Node.Enclosing enclosing = usage.getEnclosing();
      int memberStart = enclosing.memberStart();
      int memberEnd = enclosing.memberEnd();
      String path = usage.getPath();
      List<Node> holding = util.findOverlappingNodes(path, srcDst, memberStart, memberEnd,
              node -> !node.isContext() && !node.isExtension() && memberStart <= node.getTree().getPos()
                      && node.getTree().getEndPos() <= memberEnd && !used.contains(node));
      if (holding.isEmpty()) {
        continue;
      }
      Tree root = contentsContexts.getRoot(srcDst, path);
      Tree member = root == null ? null : TreeUtilFunctions.getTreeBetweenPositions(root, memberStart, memberEnd);
      if (member == null) {
        continue;
      }
      List<Tree> changed = new ArrayList<>(holding.stream().map(Node::getTree).toList());
      for (Node oldChange : locator.counterpartChanges(srcDst, path, member)) {
        Tree inNew = counterparts.newCodeHolding(oldChange, path);
        if (inNew == null) {
          changed = null;
          break;
        }
        changed.add(inNew);
      }
      Tree window = changed == null ? null : CodeTrees.innermostHolding(changed);
      Tree usageTree = usage.getTree();
      if (window == null || usageTree.getPos() < window.getPos() || window.getEndPos() < usageTree.getEndPos()) {
        continue;
      }
      // A member the callee already relies on, directly or through other code, reads before it: the order cannot
      // follow both, and the reliance of the callee on the caller is the one its own changes state. The changes of a
      // member read as one diff, so the reliance is judged between the changes of the two members
      List<Node> callerChanges = new ArrayList<>(holding);
      callerChanges.addAll(locator.counterpartChanges(srcDst, path, member));
      for (Node callee : used) {
        if (reliesOn(locator.memberChangesOf(callee), callerChanges)) {
          continue;
        }
        // The caller relies on the callee by the members of it the usage uses
        Set<Tree> usedParts = new LinkedHashSet<>();
        boolean whole = false;
        for (Edge edge : graph.getAllEdges(callee, usage)) {
          if (edge.getType().equals(EdgeType.DEF_USE)) {
            if (edge.getUsedParts() == null) {
              whole = true;
            } else {
              usedParts.addAll(edge.getUsedParts());
            }
          }
        }
        for (Node caller : holding) {
          if (whole || usedParts.isEmpty()) {
            network.addDefUse(callee, caller);
          } else {
            network.pendUsedParts(caller, callee, usedParts);
            network.addDefUse(callee, caller);
          }
        }
      }
    }
  }

  // Whether one of the nodes relies on one of the others, through the code it uses (the uses of what it uses, and so on)
  private boolean reliesOn(Collection<Node> nodes, Collection<Node> others) {
    Set<Node> targets = Collections.newSetFromMap(new IdentityHashMap<>());
    targets.addAll(others);
    Set<Node> visited = new HashSet<>();
    Deque<Node> pending = new ArrayDeque<>(nodes);
    while (!pending.isEmpty()) {
      Node current = pending.pop();
      if (!visited.add(current)) {
        continue;
      }
      for (Edge edge : graph.incomingEdgesOf(current)) {
        if (edge.getType().equals(EdgeType.DEF_USE)) {
          Node used = graph.getEdgeSource(edge);
          if (targets.contains(used)) {
            return true;
          }
          pending.push(used);
        }
      }
    }
    return false;
  }

  // A semantic context (a changed declaration) is relied on as the changes it holds are: an edge of its own to code the
  // changes it holds already relate to repeats theirs, and would print the changed declaration again whole, as if
  // unchanged, as a dependency of that code
  void pruneContextDefUses() {
    List<Node> contexts = graph.vertexSet().stream().filter(node -> node.getNodeType().equals(NodeType.SEMANTIC_CONTEXT)).toList();
    for (Node context : contexts) {
      List<Node> held = graph.vertexSet().stream().filter(node -> !node.isContext() && !node.isExtension() && node.isDescendantOf(context))
              .toList();
      for (Edge edge : new ArrayList<>(graph.outgoingEdgesOf(context))) {
        Node target = graph.getEdgeTarget(edge);
        if (edge.getType().equals(EdgeType.DEF_USE) && held.stream().anyMatch(change -> graph.getAllEdges(change, target).stream()
                .anyMatch(changeEdge -> changeEdge.getType().equals(EdgeType.DEF_USE)))) {
          graph.removeEdge(edge);
        }
      }
    }
  }
}
