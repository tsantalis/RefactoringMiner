package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import java.util.*;
import java.util.stream.IntStream;

// The lines of edited comments and text blocks left out but those of the edits
final class EditedTextLines {
  // A comment the changes edit reads by the paragraphs holding the lines they change (see hideUnchangedLines), and by its
  // first and last lines, which tell it is a comment and where it ends; its other lines read as ... (see SideMerger#collapseHidden). A
  // copyright year bumped in a license header printed whole is fifteen lines of a text every file holds around one line
  // that changes, and a reviewer has to compare them line by line to find it. A comment is edited on a side when it holds
  // a changed line there, or when it shares a line in place with one edited on the other side (text added on one side
  // only). A comment the changes do not touch is kept as it is (see WindowMarks#keepLeadingComments), as it explains the code it is on
  static void hideUnchangedCommentLines(DiffSide src, DiffSide dst, Set<List<Integer>> inPlace) {
    List<int[]> srcComments = windowComments(src);
    List<int[]> dstComments = windowComments(dst);
    List<int[]> srcEdited = srcComments.stream().filter(lines -> holdsChangedLine(src, lines)).toList();
    List<int[]> dstEdited = dstComments.stream().filter(lines -> holdsChangedLine(dst, lines)).toList();
    hideUnchangedCommentLines(src, srcComments, srcEdited, dstEdited, inPlace);
    hideUnchangedCommentLines(dst, dstComments, dstEdited, srcEdited, inPlace);
  }

  // The comments of a side edited on it, or sharing a line in place with one edited on the other side
  private static void hideUnchangedCommentLines(DiffSide side, List<int[]> comments, List<int[]> edited, List<int[]> otherEdited,
                                                Set<List<Integer>> inPlace) {
    int own = side.context.isSrc() ? 0 : 1;
    for (int[] lines : comments) {
      if (edited.contains(lines) || inPlace.stream().anyMatch(pair -> lines[0] <= pair.get(own) && pair.get(own) <= lines[1]
              && otherEdited.stream().anyMatch(other -> other[0] <= pair.get(1 - own) && pair.get(1 - own) <= other[1]))) {
        hideUnchangedLines(side, lines);
      }
    }
  }

  // A text block the changes edit reads by the lines they change and by its first and last lines, which tell it is a
  // text block and what code takes it; its other lines read as ... (see SideMerger#collapseHidden). The expected document of a test
  // (testToXContent of es_106531, about 190 lines of JSON) gets a new entry on a few of its lines: printed whole, its lines
  // read alike on both sides and a reviewer, a small model above all, has to compare them all to find the entries, while
  // the lines the edit changes tell what the test now expects. Unlike a comment, a document has no paragraphs to read a
  // changed line with: a JSON or a plan has no blank lines, so its paragraph is all of it
  static void hideUnchangedTextBlockLines(DiffSide side) {
    for (Tree tree : side.context.getTree().preOrder()) {
      if (!tree.getChildren().isEmpty()) {
        continue;
      }
      TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(tree, side.context.getFileContent());
      if (range.endLine() - range.startLine() < 2 || range.endLine() < side.top || side.bottom < range.startLine()
              || !holdsChangedLine(side, new int[]{range.startLine(), range.endLine()}) || !side.context.isTextBlock(tree)) {
        continue;
      }
      IntStream.range(range.startLine() + 1, range.endLine()).filter(line -> !side.changed.contains(line)).forEach(side.hidden::add);
    }
  }

  // The comments of the file spanning lines within the window of the side, by their first and last lines. A doc comment
  // is none: it is the contract of its declaration, which an edit of it reads against whole, as a deprecation added
  // under a description it makes stale (netty_14031 getEpollMode, still saying the default is edge-triggered)
  private static List<int[]> windowComments(DiffSide side) {
    return FileLines.commentLines(side.context, false).stream()
            .filter(lines -> lines[0] < lines[1] && side.top <= lines[0] && lines[1] <= side.bottom).toList();
  }

  private static boolean holdsChangedLine(DiffSide side, int[] lines) {
    return side.changed.stream().anyMatch(line -> lines[0] <= line && line <= lines[1]);
  }

  // The lines of the comment out of the paragraphs holding its changed lines, but its first and last lines. A comment
  // reads in paragraphs, which a line holding nothing but the markers of the comment ends (as RM gives the text of the
  // comment without them), as a description, the block of its tags or a plan a test expects: a changed line reads with
  // the rest of its paragraph, which tells what it is part of (the parents of a changed node of a plan, the other
  // authors of a list one more joins), while another paragraph tells nothing of it
  private static void hideUnchangedLines(DiffSide side, int[] lines) {
    Set<Integer> kept = new HashSet<>();
    Set<Integer> blank = side.context.getBlankCommentLines();
    for (int line = lines[0] + 1; line < lines[1]; line++) {
      if (!side.changed.contains(line)) {
        continue;
      }
      kept.add(line);
      for (int above = line - 1; above > lines[0] && !blank.contains(above); above--) {
        kept.add(above);
      }
      for (int below = line + 1; below < lines[1] && !blank.contains(below); below++) {
        kept.add(below);
      }
    }
    IntStream.range(lines[0] + 1, lines[1]).filter(line -> !kept.contains(line)).forEach(side.hidden::add);
  }
}
