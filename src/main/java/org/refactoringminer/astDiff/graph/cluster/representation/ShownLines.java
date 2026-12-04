package org.refactoringminer.astDiff.graph.cluster.representation;

import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import java.util.*;

// The lines of a revision of a file that a diff prints: its window but the lines it leaves out within it (see
// DiffSide#hidden)
record ShownLines(SrcDst srcDst, String path, int top, int bottom, Set<Integer> hidden) {
  ShownLines(SrcDst srcDst, String path, int top, int bottom) {
    this(srcDst, path, top, bottom, Set.of());
  }

  // Whether the lines are of the file of the node, in its revision
  boolean isOf(Node node) {
    return node.getSrcDst().equals(srcDst) && node.getPath().equals(path);
  }

  // Whether the lines are printed: within the window and none left out
  boolean shows(int from, int to) {
    if (from < top || bottom < to) {
      return false;
    }
    for (int line = from; line <= to; line++) {
      if (hidden.contains(line)) {
        return false;
      }
    }
    return true;
  }

  // A usage a diff shows: its statement within the window and the code of it using the changes printed (see
  // WindowMarks#revealRelated)
  static boolean usageWithinLines(Node usage, ShownLines shown) {
    if (usage.getUses().isEmpty() || shown.hidden().isEmpty()) {
      return withinLines(usage, shown);
    }
    if (!shown.isOf(usage)) {
      return false;
    }
    TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(usage.getTree(), usage.getFileContent());
    return shown.top() <= range.startLine() && range.endLine() <= shown.bottom() && usage.getUses().stream().allMatch(use -> {
      TreeUtilFunctions.LineRange useRange = TreeUtilFunctions.getLineRange(use, usage.getFileContent());
      return shown.shows(useRange.startLine(), useRange.endLine());
    });
  }

  // Whether a diff shows the code, by one of its windows or by the lines of several of them together, as a statement
  // whose first lines are control lines printed above the window and whose last lie in it (see ControlLines#relatedLines)
  static boolean withinLines(Node node, List<ShownLines> shown) {
    if (shown.stream().anyMatch(lines -> withinLines(node, lines))) {
      return true;
    }
    TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(node.getTree(), node.getFileContent());
    return showsAll(shown, node, declarationStartLine(node), range.endLine());
  }

  static boolean usageWithinLines(Node usage, List<ShownLines> shown) {
    if (shown.stream().anyMatch(lines -> usageWithinLines(usage, lines))) {
      return true;
    }
    if (usage.getUses().isEmpty()) {
      return withinLines(usage, shown);
    }
    // A usage reads by its first line and the code of it using the changes (see Usages#usageBody)
    TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(usage.getTree(), usage.getFileContent());
    return showsAll(shown, usage, range.startLine(), range.startLine()) && usage.getUses().stream().allMatch(use -> {
      TreeUtilFunctions.LineRange useRange = TreeUtilFunctions.getLineRange(use, usage.getFileContent());
      return showsAll(shown, usage, useRange.startLine(), useRange.endLine());
    });
  }

  // Whether every line of code from one line to another of the file of the node is shown by some of the windows
  private static boolean showsAll(List<ShownLines> shown, Node node, int from, int to) {
    String[] lines = FileLines.lines(node.getFileContent());
    for (int line = from; line <= to; line++) {
      int current = line;
      if (current - 1 < lines.length && lines[current - 1].isBlank()) {
        continue;
      }
      if (shown.stream().noneMatch(window -> window.isOf(node)
              && window.shows(current, current))) {
        return false;
      }
    }
    return true;
  }

  static boolean withinLines(Node node, ShownLines shown) {
    if (!shown.isOf(node)) {
      return false;
    }

    TreeUtilFunctions.LineRange nodeRange = TreeUtilFunctions.getLineRange(node.getTree(), node.getFileContent());
    return shown.shows(declarationStartLine(node), nodeRange.endLine());
  }

  // The doc comment and the annotations leading a declaration are not what a diff shows it by: a diff of a method body
  // shows the method from its signature on
  static int declarationStartLine(Node node) {
    return TreeUtilFunctions.getLineRange(node.getRM().signatureStart(), node.getFileContent()).startLine();
  }

  static boolean changeWithinLines(Node change, ShownLines shown) {
    if (!shown.isOf(change)) {
      return false;
    }

    TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(change.getTree(), change.getFileContent());
    return shown.top() <= range.startLine() && range.endLine() <= shown.bottom();
  }
}
