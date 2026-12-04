package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.tree.Tree;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.graph.cluster.traverse.NarrativeElement;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.IntStream;

// The lines of a window kept or marked after it is cut: related code, other blocks, structure and leading comments
final class WindowMarks {
  // The dependencies and the usages of the changes lying within the window of the side are shown in place, as the local
  // a change reads declared above it or an unchanged statement of the member reading a field a change writes (netty_14803
  // the assert on the id the new assignment sets), or calling a changed method (netty_14031 the read loops calling
  // shouldStopReading): within the member they read where they run, rather than apart. A usage shows by the code of it
  // using the changes and its first line, as its statement may be a whole loop
  static void revealRelated(DiffSide side, Graph<Node, Edge> graph) {
    if (side.hidden.isEmpty()) {
      return;
    }
    String content = side.context.getFileContent();
    for (Node node : Diffs.inFileOf(graph, side.context).filter(Node::isExtension).toList()) {
      TreeUtilFunctions.LineRange lines = TreeUtilFunctions.getLineRange(node.getTree(), content);
      if (lines.startLine() < side.top || side.bottom < lines.endLine()) {
        continue;
      }
      boolean related = graph.edgesOf(node).stream().anyMatch(edge -> edge.getType().equals(EdgeType.DEF_USE)
              && !(graph.getEdgeSource(edge) == node ? graph.getEdgeTarget(edge) : graph.getEdgeSource(edge)).isExtension());
      if (!related) {
        continue;
      }
      List<TreeUtilFunctions.LineRange> revealed = new ArrayList<>();
      if (node.getUses().isEmpty()) {
        revealed.add(lines);
      } else {
        revealed.add(new TreeUtilFunctions.LineRange(lines.startLine(), 0, lines.startLine(), 0));
        node.getUses().forEach(use -> revealed.add(TreeUtilFunctions.getLineRange(use, content)));
      }
      for (TreeUtilFunctions.LineRange range : revealed) {
        IntStream.rangeClosed(range.startLine(), range.endLine()).forEach(side.hidden::remove);
      }
    }
  }

  // A block of a member read apart from its other blocks (see NarrativeElement#isBlock) marks its own changes only. The
  // definitions it reads and the comments leading the lines it prints may lie on lines another block changes (the
  // renamed counter `int iter = 0;` -> `int currentIteration = 0;` of Driver#run in es_123290, which the block reporting
  // the unreported iterations reads; the comments added above the locals it reads): printed with their markers, the
  // block reads as making that change too, so a reviewer judges the same edit once in each block holding it and cannot
  // tell which block it belongs to, and a small model counts it twice. The lines the changes of the other blocks lie on
  // are noted here: those printed with a marker read as ... (see SideMerger#isOutOfBlock), the change being reviewed in its own
  // block, and the statement this block relies on prints as a dependency naming that block's diff and chapter (see
  // UsedParts#reliedStatements), or reads in the one diff of the member when both blocks share a chapter (see UnitPrinter#joinParts). A line
  // both revisions hold reads as it is, though a change of another block holds it: the createGroupTask call a new try
  // wraps in sendRequest of es_123438 is unchanged code, which the block reading the task it creates prints. The first
  // and last lines of a construct another block adds around lines of this one (`if (rearm) {` of readComplete0 in
  // netty_14818, around the resets moved into it) keep their markers (see keepStructure): they tell under which
  // condition the block's own lines now run, and printed unmarked they would read as code the revision before held
  // TODO: only a block marks its own changes alone (here and in SideMerger#isOutOfBlock): a diff of an element of its own whose
  //  window holds the changes of another element, as the PARSER field holding two unrelated lambdas, marks those too,
  //  so they read as a change of both diffs (es_112963 in chapters.json)
  static void markOtherBlocks(@Nullable DiffSide side, Graph<Node, Edge> graph) {
    if (side == null) {
      return;
    }
    String content = side.context.getFileContent();
    Set<Integer> own = new HashSet<>();
    for (Node change : side.changes) {
      FileLines.addLines(own, TreeUtilFunctions.getLineRange(change.getTree(), content));
    }
    for (Node node : Diffs.inFileOf(graph, side.context).toList()) {
      if (!node.isBase() || side.changes.contains(node)) {
        continue;
      }
      Tree tree = node.getTree();
      if (side.changes.stream().anyMatch(change -> tree.getPos() <= change.getTree().getPos() && change.getTree().getEndPos() <= tree.getEndPos())) {
        continue;
      }
      TreeUtilFunctions.LineRange lines = TreeUtilFunctions.getLineRange(tree, content);
      for (int line = Math.max(lines.startLine(), side.top); line <= Math.min(lines.endLine(), side.bottom); line++) {
        if (!own.contains(line)) {
          side.otherBlocks.add(line);
        }
      }
    }
  }

  // Every line the diff prints reads within the code holding it: a construct of the window holding a printed line keeps its
  // first and last lines, as the loop and the else branch a kept statement lies in (bazel_23374), so that what is left out
  // never breaks the nesting the printed lines read by
  static void keepStructure(DiffSide side) {
    if (side.hidden.isEmpty() && side.otherBlocks.isEmpty()) {
      return;
    }
    String content = side.context.getFileContent();
    Tree root = side.context.getTree();
    while (root.getParent() != null) {
      TreeUtilFunctions.LineRange parent = TreeUtilFunctions.getLineRange(root.getParent(), content);
      if (parent.startLine() < side.top || side.bottom < parent.endLine()) {
        break;
      }
      root = root.getParent();
    }
    Set<Integer> printed = new HashSet<>();
    side.window().filter(line -> !side.hidden.contains(line) && !side.otherBlocks.contains(line)).forEach(printed::add);
    Set<Integer> structure = new HashSet<>();
    Deque<Tree> pending = new ArrayDeque<>(List.of(root));
    while (!pending.isEmpty()) {
      Tree tree = pending.pop();
      TreeUtilFunctions.LineRange lines = TreeUtilFunctions.getLineRange(tree, content);
      if (lines.endLine() - lines.startLine() < 2) {
        continue;
      }
      boolean holdsPrinted = false;
      for (int line = lines.startLine() + 1; line < lines.endLine() && !holdsPrinted; line++) {
        holdsPrinted = printed.contains(line) && !side.hidden.contains(line);
      }
      if (holdsPrinted) {
        // A list of items is no construct of its own: its lines are those of its items (see ContextWindow#hideOtherItems)
        if (!ContextWindow.isItemList(tree, side.context)) {
          structure.add(lines.startLine());
          if (Node.closesCode(tree, content)) {
            structure.add(lines.endLine());
          }
        }
        tree.getChildren().forEach(pending::push);
      }
    }
    structure.removeAll(side.otherCases);
    side.hidden.removeAll(structure);
    side.structure.addAll(structure);
  }

  // A comment right above a line the diff prints reads with it, as the comment explaining a statement kept next to a
  // change (netty_14031: why doBeginRead sets the read flag, next to the forced read it no longer makes)
  static void keepLeadingComments(DiffSide side) {
    if (side.hidden.isEmpty()) {
      return;
    }
    // A comment sharing its lines with code leads no line (see ControlLines#leadingCommentLines)
    List<int[]> comments = FileLines.commentLines(side.context, true).stream()
            .filter(lines -> side.top <= lines[0] && lines[1] <= side.bottom).sorted(Comparator.comparingInt(lines -> -lines[0])).toList();
    boolean kept = true;
    while (kept) {
      kept = false;
      for (int[] lines : comments) {
        int next = lines[1] + 1;
        if (side.hidden.contains(lines[0]) && next <= side.bottom && !side.hidden.contains(next)) {
          for (int line = lines[0]; line <= lines[1]; line++) {
            kept |= side.hidden.remove(line);
          }
        }
      }
    }
  }
}
