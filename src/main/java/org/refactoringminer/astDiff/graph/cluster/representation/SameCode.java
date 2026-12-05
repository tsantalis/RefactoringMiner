package org.refactoringminer.astDiff.graph.cluster.representation;

import org.refactoringminer.astDiff.graph.*;
import java.util.*;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.Block;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.DependencyBlock;

// The dependencies of a unit printing the same code, which read as one
final class SameCode {
  // Code the AST diff maps to the other revision is the same code there when the two trees are the same AST: code whose
  // lines only break or indent differently (the parameters of popMsgFromQueue wrapped anew in rocketmq_9048) is no change,
  // and printed for each revision it reads as two declarations a reviewer has to compare line by line to find that
  // nothing differs, twice the lines (100 for the callee of a one-line change) in which a small model loses the change.
  // A file both revisions hold as it is has no diff to map its code with, so the same code is at the same place in both
  private static boolean isRevisionTwin(Node srcDependency, Node alternative, Node dstDependency) {
    if (alternative != null) {
      return dstDependency.getTree() == alternative.getTree()
              && srcDependency.getTree().isIsomorphicTo(dstDependency.getTree());
    }

    if (!dstDependency.getContent().equals(srcDependency.getContent())) {
      return false;
    }

    return srcDependency.getPath().equals(dstDependency.getPath())
            && srcDependency.getFileContent().equals(dstDependency.getFileContent())
            && srcDependency.getTree().getPos() == dstDependency.getTree().getPos()
            && srcDependency.getTree().getEndPos() == dstDependency.getTree().getEndPos();
  }

  // The nodes printed as one dependency, the first in printing order first: the nodes of one code (as a context and
  // as an extension of it), and the nodes of both revisions of code unchanged between them
  static Map<Node, List<Node>> sameCodeNodes(List<Block> ordered, Map<Node, DiffNode> allChangeDiffNodes) {
    List<Node> unchangedDependencies = ordered.stream()
            .filter(block -> block instanceof DependencyBlock)
            .map(block -> ((DependencyBlock) block).dependency())
            .filter(dependency -> !allChangeDiffNodes.containsKey(dependency))
            .distinct().toList();

    Map<Node, Node> alternatives = new HashMap<>();
    for (Node dependency : unchangedDependencies) {
      if (dependency.isSrc()) {
        alternatives.put(dependency, dependency.getAlternative());
      }
    }

    Map<Node, List<Node>> sameCodeNodes = new HashMap<>();
    for (Node dependency : unchangedDependencies) {
      if (sameCodeNodes.containsKey(dependency)) {
        continue;
      }

      List<Node> nodes = new ArrayList<>(List.of(dependency));
      for (int i = 0; i < nodes.size(); i++) {
        Node node = nodes.get(i);
        for (Node other : unchangedDependencies) {
          if (!nodes.contains(other) && isSameCode(node, other, alternatives)) {
            nodes.add(other);
          }
        }
      }
      if (nodes.size() == 1) {
        continue;
      }

      List<Node> printingOrder = new ArrayList<>(nodes.stream().sorted(Comparator.comparingInt(unchangedDependencies::indexOf)).toList());
      // Code of both revisions laid out differently prints as the new revision, the code the reviewer judges the change in
      Node first = printingOrder.get(0);
      if (first.isSrc() && printingOrder.stream().anyMatch(node -> !node.getContent().equals(first.getContent()))) {
        printingOrder.stream().filter(node -> !node.isSrc()).findFirst().ifPresent(dst -> {
          printingOrder.remove(dst);
          printingOrder.add(0, dst);
        });
      }
      for (Node node : printingOrder) {
        sameCodeNodes.put(node, printingOrder);
      }
    }

    // A dependency whose code another dependency of the unit prints within its own reads as part of that one, serving what
    // it serves. Printed again on its own it read as a second declaration: the close() of the anonymous Releasable that
    // Releasables#wrap returns, printed within wrap and then alone (es_115312), sent a reviewer of the leak fix looking for
    // a second close, and a small model took the two for two methods
    for (Node nested : unchangedDependencies) {
      for (Node container : unchangedDependencies) {
        List<Node> containerNodes = sameCodeNodes.getOrDefault(container, List.of(container));
        if (containerNodes.contains(nested) || !printsWithin(container, nested)) {
          continue;
        }
        List<Node> merged = new ArrayList<>(containerNodes);
        sameCodeNodes.getOrDefault(nested, List.of(nested)).stream().filter(node -> !merged.contains(node)).forEach(merged::add);
        for (Node node : merged) {
          sameCodeNodes.put(node, merged);
        }
        break;
      }
    }

    return sameCodeNodes;
  }

  // Whether the dependency prints the code of the other within its own: the other lies within it in the same revision,
  // and what the other prints is part of what it prints (see Node#printsCodeOf)
  static boolean printsWithin(Node container, Node nested) {
    if (container == nested || !Diffs.sameFile(container, nested)
            || container.getTree() == nested.getTree() || container.getTree().getPos() > nested.getTree().getPos()
            || nested.getTree().getEndPos() > container.getTree().getEndPos()) {
      return false;
    }
    return container.getDeclaration().printsCodeOf(nested.getDeclaration());
  }

  private static boolean isSameCode(Node subject, Node object, Map<Node, Node> alternatives) {
    if (subject.getSrcDst().equals(object.getSrcDst())) {
      return subject.getTree() == object.getTree();
    }

    Node srcDependency = subject.isSrc() ? subject : object;
    Node dstDependency = subject.isSrc() ? object : subject;
    return isRevisionTwin(srcDependency, alternatives.get(srcDependency), dstDependency);
  }
}
