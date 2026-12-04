package org.refactoringminer.astDiff.graph.cluster.representation;

import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import java.util.*;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.Block;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.DependencyBlock;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.DiffBlock;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.UsageBlock;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation.Presented;

// The unchanged code using the changes of a unit, read after the last diff it uses
final class Usages {
  // The unchanged code using the changes of the unit, read right after the last diff it uses, one element per member using
  // them. Code a diff of the unit already shows is not printed again: that diff is served by the diffs it uses, when it
  // reads after them. Nor is a member whose usages a dependency all shows (the dependency uses the changes instead, see
  // CrossChapterReliance#bridgedDiffNodes), or test code, which exercises the changes rather than takes them into effect. Nor is code a diff of
  // another chapter shows (otherShowing, see CrossChapterReliance#usageReliance): that diff presents it, and names the changes it uses
  static Map<DiffNode, List<UsageBlock>> usageBlocks(Set<Graph<Node, Edge>> graphs, List<DiffNode> diffNodes,
                                                             Map<Node, DiffNode> changeDiffNodes, List<DiffBlock> diffBlocks,
                                                             List<Block> printed, Map<Node, List<Node>> sameCodeNodes,
                                                             Map<DiffNode, Set<DiffNode>> showingServes, List<Presented> otherShowing) {
    Map<Node, Set<DiffNode>> usedDiffs = new HashMap<>();
    for (Graph<Node, Edge> graph : graphs) {
      for (Map.Entry<Node, DiffNode> changeDiffNode : changeDiffNodes.entrySet()) {
        if (!graph.containsVertex(changeDiffNode.getKey())) {
          continue;
        }
        for (Edge edge : graph.outgoingEdgesOf(changeDiffNode.getKey())) {
          Node target = graph.getEdgeTarget(edge);
          if (edge.getType().equals(EdgeType.DEF_USE) && target.isExtension()) {
            usedDiffs.computeIfAbsent(target, usage -> new HashSet<>()).add(changeDiffNode.getValue());
          }
        }
      }
    }

    // A dependency stands for the unchanged code of both revisions printed as one (see SameCode#sameCodeNodes), which a usage of
    // the new revision lies in whichever of them is printed
    List<Node> printedDependencies = new ArrayList<>();
    for (Block block : printed) {
      if (block instanceof DependencyBlock dependencyBlock) {
        for (Node node : sameCodeNodes.getOrDefault(dependencyBlock.dependency(), List.of(dependencyBlock.dependency()))) {
          printedDependencies.add(node.getDeclaration());
          Node alternative = node.getAlternative();
          if (alternative != null) {
            printedDependencies.add(alternative.getDeclaration());
          }
        }
      }
    }
    Map<String, UsageBlock> memberUsages = new LinkedHashMap<>();
    for (Node usage : usedDiffs.keySet().stream().sorted(Node.COMPARATOR).toList()) {
      Set<DiffNode> used = usedDiffs.get(usage);
      Optional<DiffBlock> showing = diffBlocks.stream()
              .filter(diffBlock -> ShownLines.usageWithinLines(usage, diffBlock.shownLines())).findFirst();
      // A usage a diff shows is told by that diff: the diffs it uses serve it, or, printed after it, the diff relies on
      // them (relies_on), as the call of endSnapshot shown in its own diff relies on the changed finalizeSnapshotEntry
      // printed later (es_103817), which a reviewer reading in order would otherwise not know the call runs
      if (showing.isPresent()) {
        for (DiffNode usedDiff : used) {
          if (usedDiff != showing.get().diffNode()) {
            showingServes.computeIfAbsent(usedDiff, diffNode -> new HashSet<>()).add(showing.get().diffNode());
          }
        }
        continue;
      }
      if (otherShowing.stream().anyMatch(other -> ShownLines.usageWithinLines(usage, other.shown()))) {
        continue;
      }
      if (LanguageKnowledge.isTest(usage.getPath())) {
        continue;
      }

      Node.Enclosing enclosing = usage.getEnclosing();
      String member = usage.getPath() + ":" + enclosing.memberStart() + ":" + enclosing.memberEnd();
      UsageBlock usageBlock = memberUsages.computeIfAbsent(member, key -> new UsageBlock(new ArrayList<>(), new HashSet<>()));
      usageBlock.usages().add(usage);
      usageBlock.used().addAll(used);
    }
    // Code a dependency shows is not repeated, but a usage of the member it is read with keeps it, as the declaration of
    // the local holding a field whose uses the usage shows
    memberUsages.values().removeIf(usageBlock -> usageBlock.usages().stream()
            .allMatch(usage -> printedDependencies.stream().anyMatch(dependency -> holds(dependency, usage))));

    Map<DiffNode, List<UsageBlock>> usagesAfter = new HashMap<>();
    for (UsageBlock usageBlock : memberUsages.values()) {
      DiffNode last = usageBlock.used().stream().max(Comparator.comparingInt(diffNodes::indexOf)).orElseThrow();
      usagesAfter.computeIfAbsent(last, diffNode -> new ArrayList<>()).add(usageBlock);
    }
    return usagesAfter;
  }

  private static boolean holds(Node holder, Node node) {
    return Diffs.sameFile(holder, node)
            && holder.getTree().getPos() <= node.getTree().getPos() && node.getTree().getEndPos() <= holder.getTree().getEndPos();
  }

  // The code of the usages with the code of their member holding them (see Node#getEnclosing), a line of ... standing for
  // the lines left out
  static String usageBody(List<Node> usages) {
    String content = usages.get(0).getFileContent();
    String[] lines = FileLines.lines(content);

    TreeSet<Integer> shown = new TreeSet<>();
    Set<Integer> hidden = new HashSet<>();
    for (Node usage : usages) {
      Node.Enclosing enclosing = usage.getEnclosing();
      for (int[] part : enclosing.parts()) {
        FileLines.span(content, part[0], Math.max(part[0], part[1])).forEach(shown::add);
      }
      for (int[] body : enclosing.hidden()) {
        // A body holding another usage of the member is shown for that usage
        if (usages.stream().anyMatch(other -> body[0] <= other.getTree().getPos() && other.getTree().getEndPos() - 1 <= body[1])) {
          continue;
        }
        FileLines.interior(content, body[0], body[1]).forEach(hidden::add);
      }
    }
    shown.removeAll(hidden);
    // A usage whose uses are known reads by the code holding them (see Node#getEnclosing), others whole
    for (Node usage : usages) {
      if (!usage.hasUses()) {
        int start = usage.getRM().signatureStart().getPos();
        FileLines.span(content, start, Math.max(start, usage.getTree().getEndPos() - 1)).forEach(shown::add);
      }
    }

    int indentation = shown.stream().filter(line -> !lines[line - 1].isBlank())
            .mapToInt(line -> FileLines.indentation(lines[line - 1]).length()).min().orElse(0);
    List<String> body = new ArrayList<>();
    Integer previous = null;
    for (int line : shown) {
      if (previous != null) {
        FileLines.firstCodeLine(lines, previous + 1, line).ifPresent(skipped -> body.add(
                " ".repeat(Math.max(0, FileLines.indentation(lines[skipped - 1]).length() - indentation)) + "..."));
      }
      String text = lines[line - 1];
      body.add(text.length() < indentation ? text.strip() : text.substring(indentation).stripTrailing());
      previous = line;
    }
    return String.join("\n", body);
  }

  static String usage(String location, List<String> usedIds, String body) {
    return "<usage location=\"" + location + "\" uses=\"" + String.join(", ", usedIds) + "\">\n" + body + "\n</usage>";
  }
}
