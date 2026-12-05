package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.graph.cluster.traverse.NarrativeElement;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import java.util.*;

// The lines of the two sides of a diff tagged as changed and merged into the lines of one diff
final class SideMerger {
  static List<DiffNode.DiffLine> mergedLines(DiffSide src, DiffSide dst, List<MappingStore> mappingStores,
                                                    Graph<Node, Edge> graph) {
    List<int[]> anchors = LineAnchors.buildAnchors(src, dst, mappingStores);
    Set<List<Integer>> inPlace = LineAnchors.inPlaceLines(src, dst, anchors);
    src.tagChanges(dst, mappingStores, inPlace);
    dst.tagChanges(src, mappingStores, inPlace);
    tagChanges(src, dst, mappingStores, inPlace, graph);
    tagChanges(dst, src, mappingStores, inPlace, graph);

    closeChangedLines(src, dst, mappingStores, inPlace);
    propagateChanges(src, dst, anchors, inPlace);
    EditedTextLines.hideUnchangedCommentLines(src, dst, inPlace);
    EditedTextLines.hideUnchangedTextBlockLines(src);
    EditedTextLines.hideUnchangedTextBlockLines(dst);
    pairCarriedOver(src.context.getTree(), src, dst, mappingStores);
    return mergeSides(src, dst, LineAnchors.meetingPoints(src, dst, anchors));
  }

  // Code RM maps as it is (isomorphic, holding no change of either revision) is code both revisions hold, whatever its
  // layout: a statement only re-wrapped (`return CompletableFuture.completedFuture(processChangeInvisibleTimeForOrder(...));`
  // broken over two lines in rocketmq_9048) or moved within its block as it is (the declaration of requestHeader now above
  // the one of responseHeader in PopMessageProcessor#processRequest) is not the same text on its lines, so lines paired by
  // their text printed it as removed and added. A reviewer reads lines marked removed and added as an edit and looks for
  // what it changes, and a small model reviews the added side as new code: the re-wrapped declaration read as a new local.
  // Its lines of the new revision read as unchanged where they now stand, and its lines of the revision before print
  // nothing (see flushUnpaired). Only a statement whose lines hold nothing but its code on both sides is paired so, as
  // leaving out a line of the revision before would leave out the other code it holds; and only one staying in its block
  // (its parent and the counterpart's mapped to each other): a statement moved into another block runs elsewhere, under
  // other conditions or on other values, as the asserts of testParsingTagsSchema of es_107224 moved out of a try into a
  // new one parsing another document, and reads as removed there and added here
  private static void pairCarriedOver(Tree tree, DiffSide src, DiffSide dst, List<MappingStore> mappingStores) {
    TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(tree, src.context.getFileContent());
    if (range.endLine() < src.top || src.bottom < range.startLine()) {
      return;
    }
    if (src.inWindow(range.startLine()) && src.inWindow(range.endLine()) && src.context.isStatement(tree) && src.ownsLines(tree)) {
      for (MappingStore mappingStore : mappingStores) {
        Tree counterpart = mappingStore.getDstForSrc(tree);
        if (counterpart == null || !counterpart.getParents().contains(dst.context.getTree()) && counterpart != dst.context.getTree()) {
          continue;
        }
        TreeUtilFunctions.LineRange counterpartRange = TreeUtilFunctions.getLineRange(counterpart, dst.context.getFileContent());
        if (tree.isIsomorphicTo(counterpart) && dst.inWindow(counterpartRange.startLine()) && dst.inWindow(counterpartRange.endLine())
                && dst.ownsLines(counterpart) && noneChanged(src, range) && noneChanged(dst, counterpartRange)
                && tree.getParent() != null && mappingStore.getDstForSrc(tree.getParent()) == counterpart.getParent()) {
          List<Integer> srcLines = new ArrayList<>();
          for (int line = range.startLine(); line <= range.endLine(); line++) {
            srcLines.add(line);
            src.carriedOver.put(line, List.of());
          }
          for (int line = counterpartRange.startLine(); line <= counterpartRange.endLine(); line++) {
            dst.carriedOver.put(line, srcLines);
          }
          return;
        }
      }
    }
    for (Tree child : tree.getChildren()) {
      pairCarriedOver(child, src, dst, mappingStores);
    }
  }

  private static boolean noneChanged(DiffSide side, TreeUtilFunctions.LineRange range) {
    for (int line = range.startLine(); line <= range.endLine(); line++) {
      if (side.changed.contains(line)) {
        return false;
      }
    }
    return true;
  }

  // Moved code is changed where it holds code the other side does not hold as it is; the statement holding an edit is
  // not changed but by the edit
  static List<DiffNode.DiffLine> mergedMovedLines(DiffSide src, DiffSide dst, List<MappingStore> mappingStores) {
    List<int[]> anchors = LineAnchors.buildAnchors(src, dst, mappingStores);
    src.tagMoved(src.context.getTree(), dst, mappingStores);
    dst.tagMoved(dst.context.getTree(), src, mappingStores);

    closeChangedLines(src, dst, mappingStores, Set.of());
    propagateChanges(src, dst, anchors, Set.of());
    // The code arrives in a member: the lines the member adds above the first line holding arriving code, as the header
    // of a new overload, read first, so that an edited line of the code it left reads within the member, next to its new
    // version, rather than above the new signature (the assert of the ForkingResponseHandlerRunnable constructor of
    // es_109236, which the three-argument constructor takes over with the executor used in place of the handler's)
    int firstArriving = anchors.stream().mapToInt(anchor -> anchor[1]).min().orElse(dst.top);
    List<DiffNode.DiffLine> merged = new ArrayList<>();
    int dstStart = dst.top;
    while (dstStart < firstArriving && (dst.changed.contains(dstStart) || dst.line(dstStart).isBlank())) {
      char marker = !dst.changed.contains(dstStart) ? ' ' : isOutOfBlock(dst, dstStart) ? OUT_OF_BLOCK : '+';
      merged.add(new DiffNode.DiffLine(marker, dst.line(dstStart), 0, dstStart));
      dstStart++;
    }
    merged.addAll(mergeSides(src, src.top, dst, dstStart, LineAnchors.meetingPoints(src, dst, anchors)));
    return merged;
  }

  // A changed line printed without the lines holding the counterparts of its code would read as adding that code:
  // the lines of the other side holding code of a changed line are changed too, but a line both revisions hold as it is
  // in place, which reads the same in both (see DiffSide#tag)
  private static void closeChangedLines(DiffSide src, DiffSide dst, List<MappingStore> mappingStores, Set<List<Integer>> inPlace) {
    List<int[]> leafLines = new ArrayList<>();
    collectLeafLines(src.context.getTree(), src, dst, mappingStores, leafLines);
    Set<Integer> srcSameLines = sameLines(src, dst, inPlace, true);
    Set<Integer> dstSameLines = sameLines(src, dst, inPlace, false);

    boolean closed = false;
    while (!closed) {
      closed = true;
      for (int[] leafLine : leafLines) {
        if (src.changed.contains(leafLine[0]) && !dstSameLines.contains(leafLine[1]) && dst.changed.add(leafLine[1])) {
          closed = false;
        }
        if (dst.changed.contains(leafLine[1]) && !srcSameLines.contains(leafLine[0]) && src.changed.add(leafLine[0])) {
          closed = false;
        }
      }
    }
  }

  private static void collectLeafLines(Tree tree, DiffSide src, DiffSide dst, List<MappingStore> mappingStores, List<int[]> leafLines) {
    TreeUtilFunctions.LineRange lineRange = TreeUtilFunctions.getLineRange(tree, src.context.getFileContent());
    if (lineRange.endLine() < src.top || src.bottom < lineRange.startLine()) {
      return;
    }

    if (!tree.getChildren().isEmpty()) {
      for (Tree child : tree.getChildren()) {
        collectLeafLines(child, src, dst, mappingStores, leafLines);
      }
      return;
    }

    for (MappingStore mappingStore : mappingStores) {
      Tree counterpart = mappingStore.getDstForSrc(tree);
      if (counterpart == null) {
        continue;
      }

      int dstLine = TreeUtilFunctions.getLineRange(counterpart, dst.context.getFileContent()).startLine();
      if (src.inWindow(lineRange.startLine()) && dst.inWindow(dstLine)
              && (counterpart == dst.context.getTree() || counterpart.getParents().contains(dst.context.getTree()))) {
        leafLines.add(new int[]{lineRange.startLine(), dstLine});
      }
      return;
    }
  }

  private static void tagChanges(DiffSide side, DiffSide other, List<MappingStore> mappingStores, Set<List<Integer>> inPlace,
                                 Graph<Node, Edge> graph) {
    for (Node node : graph.vertexSet()) {
      if (!node.isBase() || !Diffs.sameFile(node, side.context)) {
        continue;
      }
      side.tag(node.getTree(), other, mappingStores, inPlace);
    }
  }

  // The line holding the code of a changed line on the other side is changed too, but a line both revisions hold as it is
  // in place, as the line of an else-if branch now following the closing brace of the branch before the removed one
  private static void propagateChanges(DiffSide src, DiffSide dst, List<int[]> anchors, Set<List<Integer>> inPlace) {
    Set<Integer> srcSameLines = sameLines(src, dst, inPlace, true);
    Set<Integer> dstSameLines = sameLines(src, dst, inPlace, false);
    for (int[] anchor : anchors) {
      if (src.changed.contains(anchor[0]) && !dstSameLines.contains(anchor[1])) {
        dst.changed.add(anchor[1]);
      }
      if (dst.changed.contains(anchor[1]) && !srcSameLines.contains(anchor[0])) {
        src.changed.add(anchor[0]);
      }
    }
  }

  // The lines of one side that the in-place chain pairs with a line of the same code on the other side
  private static Set<Integer> sameLines(DiffSide src, DiffSide dst, Set<List<Integer>> inPlace, boolean srcSide) {
    Set<Integer> sameLines = new HashSet<>();
    for (List<Integer> linePair : inPlace) {
      if (LineAnchors.sameLine(src, linePair.get(0), dst, linePair.get(1))) {
        sameLines.add(srcSide ? linePair.get(0) : linePair.get(1));
      }
    }
    return sameLines;
  }

  private static List<DiffNode.DiffLine> mergeSides(DiffSide src, DiffSide dst, List<int[]> anchors) {
    return mergeSides(src, src.top, dst, dst.top, anchors);
  }

  private static List<DiffNode.DiffLine> mergeSides(DiffSide src, int srcStart, DiffSide dst, int dstStart, List<int[]> anchors) {
    List<DiffNode.DiffLine> merged = new ArrayList<>();

    int srcLine = srcStart;
    int dstLine = dstStart;
    for (int[] anchor : anchors) {
      if (anchor[0] < srcLine || anchor[1] < dstLine) {
        continue;
      }

      mergeSegment(merged, src, anchor[0] - 1, dst, anchor[1] - 1, srcLine, dstLine);
      merged.add(unchangedLine(src, anchor[0], dst, anchor[1]));

      srcLine = anchor[0] + 1;
      dstLine = anchor[1] + 1;
    }
    mergeSegment(merged, src, src.bottom, dst, dst.bottom, srcLine, dstLine);

    return merged;
  }

  private static void mergeSegment(List<DiffNode.DiffLine> merged, DiffSide src, int srcTo, DiffSide dst, int dstTo,
                                   int srcFrom, int dstFrom) {
    while (srcFrom <= srcTo && dstFrom <= dstTo && pairs(src, srcFrom, dst, dstFrom)) {
      merged.add(unchangedLine(src, srcFrom, dst, dstFrom));
      srcFrom++;
      dstFrom++;
    }

    List<DiffNode.DiffLine> tail = new ArrayList<>();
    while (srcTo >= srcFrom && dstTo >= dstFrom && pairs(src, srcTo, dst, dstTo)) {
      tail.add(0, unchangedLine(src, srcTo, dst, dstTo));
      srcTo--;
      dstTo--;
    }

    // Within the rest, a line neither side changes that both hold alike is code in place between changed lines, as an
    // unchanged callback between two edited arguments: it pairs with its counterpart, in order (a longest common
    // subsequence), rather than reading as removed and added
    int srcCount = Math.max(0, srcTo - srcFrom + 1);
    int dstCount = Math.max(0, dstTo - dstFrom + 1);
    int[][] common = new int[srcCount + 1][dstCount + 1];
    for (int i = srcCount - 1; i >= 0; i--) {
      for (int j = dstCount - 1; j >= 0; j--) {
        common[i][j] = pairs(src, srcFrom + i, dst, dstFrom + j) && !src.line(srcFrom + i).isBlank()
                ? common[i + 1][j + 1] + 1 : Math.max(common[i + 1][j], common[i][j + 1]);
      }
    }
    int i = 0;
    int j = 0;
    List<Integer> removed = new ArrayList<>();
    List<Integer> added = new ArrayList<>();
    while (i < srcCount || j < dstCount) {
      if (i < srcCount && j < dstCount && pairs(src, srcFrom + i, dst, dstFrom + j) && !src.line(srcFrom + i).isBlank()
              && common[i][j] == common[i + 1][j + 1] + 1) {
        flushUnpaired(merged, src, removed, dst, added);
        merged.add(unchangedLine(src, srcFrom + i, dst, dstFrom + j));
        i++;
        j++;
      } else if (j >= dstCount || i < srcCount && common[i + 1][j] >= common[i][j + 1]) {
        removed.add(srcFrom + i);
        i++;
      } else {
        added.add(dstFrom + j);
        j++;
      }
    }
    flushUnpaired(merged, src, removed, dst, added);
    merged.addAll(tail);
  }

  // The lines between two paired lines: a blank line on each side alone is the same blank line in place
  private static void flushUnpaired(List<DiffNode.DiffLine> merged, DiffSide src, List<Integer> removed, DiffSide dst,
                                    List<Integer> added) {
    if (removed.size() == 1 && added.size() == 1 && pairs(src, removed.get(0), dst, added.get(0))
            && src.line(removed.get(0)).isBlank()) {
      merged.add(unchangedLine(src, removed.get(0), dst, added.get(0)));
    } else {
      // A block of a member read apart (see NarrativeElement#isBlock) leaves out the lines of the other blocks, which it
      // neither marks nor prints
      // Code both revisions hold in another layout or place reads once, where it now stands (see pairCarriedOver)
      removed.stream().filter(line -> !src.carriedOver.containsKey(line))
              .forEach(line -> merged.add(new DiffNode.DiffLine(isOutOfBlock(src, line) ? OUT_OF_BLOCK : '-', src.line(line), line, 0)));
      for (int line : added) {
        List<Integer> srcLines = dst.carriedOver.get(line);
        if (srcLines == null) {
          merged.add(new DiffNode.DiffLine(isOutOfBlock(dst, line) ? OUT_OF_BLOCK : '+', dst.line(line), 0, line));
        } else {
          boolean hidden = dst.hidden.contains(line) && srcLines.stream().allMatch(src.hidden::contains);
          merged.add(new DiffNode.DiffLine(isOutOfBlock(dst, line) ? OUT_OF_BLOCK : hidden ? HIDDEN : ' ', dst.line(line), 0, line));
        }
      }
    }
    removed.clear();
    added.clear();
  }

  // The lines of the other blocks are left out whether they change or not: the window of the block keeps its own changes,
  // the definitions of what they read and the code holding them (see ContextWindow#contextSide), but not the lines another block marks
  // (see WindowMarks#markOtherBlocks), save the first and last lines of a construct holding its own lines (see WindowMarks#keepStructure)
  // TODO: a structure line of a construct no change adds keeps the marker of an edit of another block sharing the line
  //  (the brace opening an if body on the last line of a condition another block edits), so the block reads half of
  //  that edit as its own (es_103817)
  static boolean isOutOfBlock(DiffSide side, int line) {
    return side.block && (side.hidden.contains(line) || side.otherBlocks.contains(line) && !side.structure.contains(line));
  }

  // A line both revisions hold, left out when both sides leave it out (see DiffSide#hidden)
  private static DiffNode.DiffLine unchangedLine(DiffSide src, int srcLine, DiffSide dst, int dstLine) {
    return new DiffNode.DiffLine(src.hidden.contains(srcLine) && dst.hidden.contains(dstLine) ? HIDDEN : ' ', dst.line(dstLine), srcLine, dstLine);
  }

  // The prefix marking a line left out, until the lines left out are collapsed (see collapseHidden)
  static final char HIDDEN = '\0';

  // The prefix marking a line of another block of the member a block element prints (see isOutOfBlock): a line one
  // revision alone holds, which reads as ... however few they are, as printed it would read as code both revisions hold
  static final char OUT_OF_BLOCK = '\1';

  // The lines left out of a diff read as one line of ... at the indentation of the first of them, as the gaps of a usage
  // and of the control lines do. The line of ... takes a line of its own, so fewer than three lines left out are printed:
  // leaving out two lines would save one and hide code a reviewer reads in passing, as the body of a check next to a
  // change
  static List<DiffNode.DiffLine> collapseHidden(List<DiffNode.DiffLine> lines) {
    List<DiffNode.DiffLine> collapsed = new ArrayList<>();
    for (int i = 0; i < lines.size(); ) {
      if (lines.get(i).prefix() != HIDDEN && lines.get(i).prefix() != OUT_OF_BLOCK) {
        collapsed.add(lines.get(i++));
        continue;
      }
      int end = i;
      while (end < lines.size() && (lines.get(end).prefix() == HIDDEN || lines.get(end).prefix() == OUT_OF_BLOCK)) {
        end++;
      }
      List<DiffNode.DiffLine> run = lines.subList(i, end);
      List<DiffNode.DiffLine> nonBlank = run.stream().filter(line -> !line.text().isBlank()).toList();
      boolean outOfBlock = run.stream().anyMatch(line -> line.prefix() == OUT_OF_BLOCK);
      if (nonBlank.isEmpty() && outOfBlock) {
        // Blank lines of another block, which one revision alone holds, print nothing
        i = end;
        continue;
      }
      if (nonBlank.size() < 3 && !outOfBlock) {
        run.forEach(line -> collapsed.add(line.withPrefix(' ')));
      } else {
        String first = nonBlank.get(0).text();
        collapsed.add(new DiffNode.DiffLine(' ', FileLines.ellipsis(first)));
      }
      i = end;
    }
    return collapsed;
  }

  // Lines neither side changes pair by the code they hold (see LineAnchors#sameLine); code RM keeps as it is in another
  // layout or place pairs by its statement (see pairCarriedOver)
  static boolean pairs(DiffSide src, int srcLine, DiffSide dst, int dstLine) {
    return !src.changed.contains(srcLine) && !dst.changed.contains(dstLine) && LineAnchors.sameLine(src, srcLine, dst, dstLine);
  }
}
