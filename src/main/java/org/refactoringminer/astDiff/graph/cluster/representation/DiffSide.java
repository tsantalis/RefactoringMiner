package org.refactoringminer.astDiff.graph.cluster.representation;

import org.refactoringminer.util.PathFileUtils;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.IntStream;

final class DiffSide {
  final Node context;
  final int top;
  final int bottom;
  private final String[] lines;
  private final List<Integer> lineStarts;
  final List<Node> changes = new ArrayList<>();
  final Set<Integer> changed = new HashSet<>();
  // The lines of the window left out, as they bear on no change (see ContextWindow#contextSide); a line both revisions hold is left
  // out only when both sides leave it out, and a changed line never is but in a block of a member read apart from its
  // other blocks, which leaves their lines out (see SideMerger#isOutOfBlock)
  final Set<Integer> hidden = new HashSet<>();
  final char prefix;
  // Whether the side prints a block of a member apart from its other blocks (see ContextWindow#contextSide)
  boolean block;
  // The lines of the window the changes of other blocks of the member lie on, which the block does not mark (see
  // WindowMarks#markOtherBlocks), and the first and last lines of the constructs holding its printed lines (see WindowMarks#keepStructure)
  final Set<Integer> otherBlocks = new HashSet<>();
  final Set<Integer> structure = new HashSet<>();
  // The lines of the cases of a chain of ifs the changes do not lie in (see ContextWindow#chainSide): RM nests each else if in the
  // case before, so each such case holds the printed lines after it, but it is no construct they read within
  final Set<Integer> otherCases = new HashSet<>();
  // The lines of code both revisions hold as it is in another layout or place (see SideMerger#pairCarriedOver): on the side of the
  // new revision each with the lines holding that code in the revision before, on the side before with none
  final Map<Integer, List<Integer>> carriedOver = new HashMap<>();

  DiffSide(Node context, Set<Node> changeNodes) {
    this(context, changeNodes, TreeUtilFunctions.getLineRange(context.getTree(), context.getFileContent()).startLine(),
            TreeUtilFunctions.getLineRange(context.getTree(), context.getFileContent()).endLine());
  }

  // A window of the lines of the context only
  DiffSide(Node context, Set<Node> changeNodes, int top, int bottom) {
    this.context = context;
    this.top = top;
    this.bottom = bottom;
    this.prefix = context.isSrc() ? '-' : '+';
    this.lines = FileLines.lines(context.getFileContent());
    this.lineStarts = FileLines.lineStarts(context.getFileContent());
    changes.addAll(MergeGroup.sortNodes(changeNodes));
  }

  void tagChanges(@Nullable DiffSide other, List<MappingStore> mappingStores, Set<List<Integer>> inPlace) {
    for (Node change : changes) {
      tag(change.getTree(), other, mappingStores, inPlace);
    }
  }

  // A line is changed by the tree when it holds code of the tree that is not carried over as it is to the other
  // side: a change may enclose code that only got a new parent, which stays in place in both revisions
  void tag(Tree tree, @Nullable DiffSide other, List<MappingStore> mappingStores, Set<List<Integer>> inPlace) {
    List<Tree> carriedOver = new ArrayList<>();
    List<int[]> keptCode = new ArrayList<>();
    Set<Integer> keptLines = new HashSet<>();
    if (other != null) {
      collectCarriedOver(tree, other, mappingStores, inPlace, carriedOver, keptCode);
      keptLines.addAll(keptLines(tree, other, mappingStores));
    }

    Set<Integer> inPlaceLines = new HashSet<>();
    // A line both revisions hold as it is, in place, holds no code of its own: the code of a new or a removed parent
    // on it, as the else of an if a new else-if branch now holds, is the same code in both
    Set<Integer> sameLines = new HashSet<>();
    for (List<Integer> linePair : inPlace) {
      int line = context.isSrc() ? linePair.get(0) : linePair.get(1);
      inPlaceLines.add(line);
      if (other != null && LanguageKnowledge.sameLineCode(context.getPath(), line(line),
              other.line(context.isSrc() ? linePair.get(1) : linePair.get(0)))) {
        sameLines.add(line);
      }
    }

    String content = context.getFileContent();
    TreeUtilFunctions.LineRange lineRange = TreeUtilFunctions.getLineRange(tree, content);
    for (int line = Math.max(lineRange.startLine(), top); line <= Math.min(lineRange.endLine(), bottom); line++) {
      if (keptLines.contains(line) || sameLines.contains(line)) {
        continue;
      }

      int from = Math.max(lineStarts.get(line - 1), tree.getPos());
      int to = Math.min(lineStarts.get(line - 1) + lines[line - 1].length(), tree.getEndPos());
      for (int offset = from; offset < to; offset++) {
        if (!Character.isWhitespace(content.charAt(offset)) && !within(offset, carriedOver) && !withinRanges(offset, keptCode)
                && !(inPlaceLines.contains(line) && isTerminator(tree, offset))) {
          changed.add(line);
          break;
        }
      }
    }
  }

  // Whether the offset is the terminator ending a statement within the tree, the statement termination of the language
  // as RM's constants give it (none where a line ends a statement). On a line both revisions hold as it is, it is no
  // code of its own: a statement re-wrapped around code it carries over, as a creation returned before and assigned
  // now, ends on the same `);`
  boolean isTerminator(Tree tree, int offset) {
    String terminator = PathFileUtils.getLang(context.getPath()).STATEMENT_TERMINATION.trim();
    if (terminator.isEmpty() || !context.getFileContent().startsWith(terminator, offset)) {
      return false;
    }

    Tree holding = tree;
    for (boolean deeper = true; deeper; ) {
      deeper = false;
      for (Tree child : holding.getChildren()) {
        if (child.getPos() <= offset && offset < child.getEndPos()) {
          holding = child;
          deeper = true;
          break;
        }
      }
    }
    return holding.getEndPos() == offset + 1;
  }

  // A line is changed by moved code when it holds a leaf the other side holds with another label or not at all, or
  // the code of a tree the other side does not hold around the children of that tree
  void tagMoved(Tree tree, DiffSide other, List<MappingStore> mappingStores) {
    TreeUtilFunctions.LineRange lineRange = TreeUtilFunctions.getLineRange(tree, context.getFileContent());
    if (lineRange.endLine() < top || bottom < lineRange.startLine()) {
      return;
    }

    Tree counterpart = counterpartWithin(tree, other, mappingStores);
    if (tree.getChildren().isEmpty()) {
      if (counterpart == null || !counterpart.getLabel().equals(tree.getLabel())) {
        tagCode(tree.getPos(), tree.getEndPos());
      }
      return;
    }

    if (counterpart == null) {
      int from = tree.getPos();
      for (Tree child : tree.getChildren()) {
        tagCode(from, child.getPos());
        from = child.getEndPos();
      }
      tagCode(from, tree.getEndPos());
    }
    for (Tree child : tree.getChildren()) {
      tagMoved(child, other, mappingStores);
    }
  }

  private void tagCode(int from, int to) {
    String content = context.getFileContent();
    for (int offset = from; offset < to; offset++) {
      if (!Character.isWhitespace(content.charAt(offset))) {
        int line = lineOf(offset);
        if (inWindow(line)) {
          changed.add(line);
        }
      }
    }
  }

  private int lineOf(int offset) {
    return FileLines.lineOf(lineStarts, offset) + 1;
  }

  private Set<Integer> keptLines(Tree tree, DiffSide other, List<MappingStore> mappingStores) {
    Tree counterpart = counterpartWithin(tree, other, mappingStores);
    if (counterpart == null) {
      return Set.of();
    }

    Set<Integer> keptLines = new HashSet<>();
    List<int[]> linePairs = context.isSrc() ? LineAnchors.leafLinePairs(this, tree, other, counterpart) : LineAnchors.leafLinePairs(other, counterpart, this, tree);
    for (int[] linePair : linePairs) {
      keptLines.add(context.isSrc() ? linePair[0] : linePair[1]);
    }
    return keptLines;
  }

  @Nullable
  private Tree counterpartWithin(Tree tree, DiffSide other, List<MappingStore> mappingStores) {
    for (MappingStore mappingStore : mappingStores) {
      Tree counterpart = context.isSrc() ? mappingStore.getDstForSrc(tree) : mappingStore.getSrcForDst(tree);
      if (counterpart == null) {
        continue;
      }

      Tree otherTree = other.context.getTree();
      return counterpart == otherTree || counterpart.getParents().contains(otherTree) ? counterpart : null;
    }

    return null;
  }

  // The code of a tree the other side holds too, between its children, is kept on the lines that stay in place within
  // it there, such as the commas of the arguments of a call that moves into a new statement
  private void collectCarriedOver(Tree tree, DiffSide other, List<MappingStore> mappingStores, Set<List<Integer>> inPlace,
                                  List<Tree> carriedOver, List<int[]> keptCode) {
    if (isCarriedOver(tree, other, mappingStores, inPlace)) {
      carriedOver.add(tree);
      return;
    }

    Tree counterpart = tree.getChildren().isEmpty() ? null : counterpartWithin(tree, other, mappingStores);
    if (counterpart != null) {
      TreeUtilFunctions.LineRange counterpartRange = TreeUtilFunctions.getLineRange(counterpart, other.context.getFileContent());
      int from = tree.getPos();
      for (Tree child : tree.getChildren()) {
        keepInPlace(from, child.getPos(), counterpartRange, inPlace, keptCode);
        from = child.getEndPos();
      }
      keepInPlace(from, tree.getEndPos(), counterpartRange, inPlace, keptCode);
    }

    for (Tree child : tree.getChildren()) {
      collectCarriedOver(child, other, mappingStores, inPlace, carriedOver, keptCode);
    }
  }

  private void keepInPlace(int from, int to, TreeUtilFunctions.LineRange counterpartRange, Set<List<Integer>> inPlace,
                           List<int[]> keptCode) {
    for (int offset = from; offset < to; offset++) {
      int line = lineOf(offset);
      boolean stays = false;
      for (int counterpartLine = counterpartRange.startLine(); counterpartLine <= counterpartRange.endLine() && !stays; counterpartLine++) {
        stays = inPlace.contains(linePair(line, counterpartLine));
      }
      if (stays) {
        keptCode.add(new int[]{offset, offset + 1});
      }
    }
  }

  private static boolean withinRanges(int offset, List<int[]> ranges) {
    for (int[] range : ranges) {
      if (range[0] <= offset && offset < range[1]) {
        return true;
      }
    }

    return false;
  }

  boolean isCarriedOver(Tree tree, DiffSide other, List<MappingStore> mappingStores, Set<List<Integer>> inPlace) {
    Tree counterpart = counterpartWithin(tree, other, mappingStores);
    if (counterpart == null) {
      return false;
    }

    String text = context.getFileContent().substring(tree.getPos(), tree.getEndPos());
    if (!LanguageKnowledge.sameCode(context.getPath(), text, other.context.getFileContent().substring(counterpart.getPos(), counterpart.getEndPos()))) {
      return false;
    }

    TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(tree, context.getFileContent());
    TreeUtilFunctions.LineRange counterpartRange = TreeUtilFunctions.getLineRange(counterpart, other.context.getFileContent());
    return inPlace.contains(linePair(range.startLine(), counterpartRange.startLine()))
            && inPlace.contains(linePair(range.endLine(), counterpartRange.endLine()));
  }

  private List<Integer> linePair(int line, int counterpartLine) {
    return context.isSrc() ? List.of(line, counterpartLine) : List.of(counterpartLine, line);
  }

  private static boolean within(int offset, List<Tree> trees) {
    for (Tree tree : trees) {
      if (tree.getPos() <= offset && offset < tree.getEndPos()) {
        return true;
      }
    }

    return false;
  }

  Set<Integer> changeLineSet() {
    Set<Integer> changeLines = new HashSet<>();
    for (Node change : changes) {
      FileLines.addLines(changeLines, TreeUtilFunctions.getLineRange(change.getTree(), context.getFileContent()));
    }
    return changeLines;
  }

  // The changes of a file added or removed whole lying in its preamble (its license header, see ContextGroups#preambleEnd) are not
  // printed, unless they are all the side holds
  private List<int[]> changeRanges(Set<Integer> bridged, int preambleEnd, Set<Integer> partnerLines) {
    List<int[]> changeRanges = new ArrayList<>();
    List<int[]> preamble = new ArrayList<>();
    for (Node change : changes) {
      TreeUtilFunctions.LineRange lineRange = TreeUtilFunctions.getLineRange(change.getTree(), context.getFileContent());
      (lineRange.endLine() <= preambleEnd ? preamble : changeRanges).add(new int[]{lineRange.startLine(), lineRange.endLine()});
    }
    if (changeRanges.isEmpty()) {
      changeRanges.addAll(preamble);
    }
    for (int partnerLine : partnerLines) {
      changeRanges.add(new int[]{partnerLine, partnerLine});
    }
    changeRanges.sort(Comparator.comparingInt(range -> range[0]));

    List<int[]> ranges = new ArrayList<>();
    for (int[] changeRange : changeRanges) {
      int startLine = changeRange[0];
      int endLine = changeRange[1];

      // Changes apart only by blank lines are printed with those lines, as they lie in the file, and so are the lines
      // bridged, which hold code not represented that changes with them
      if (!ranges.isEmpty() && blankBetween(ranges.get(ranges.size() - 1)[1], startLine, bridged)) {
        ranges.get(ranges.size() - 1)[1] = Math.max(ranges.get(ranges.size() - 1)[1], endLine);
        continue;
      }

      ranges.add(new int[]{startLine, endLine});
    }

    return ranges;
  }

  boolean blankBetween(int endLine, int startLine, Set<Integer> bridged) {
    for (int line = endLine + 1; line < startLine; line++) {
      if (!line(line).isBlank() && !bridged.contains(line)) {
        return false;
      }
    }
    return true;
  }

  // The context exists in one revision only, so every line of it is printed and the lines its
  // changes cover are the ones marked
  public List<DiffNode.DiffLine> taggedLines() {
    List<DiffNode.DiffLine> diffLines = new ArrayList<>();
    for (int line = top; line <= bottom; line++) {
      diffLines.add(diffLine(changed.contains(line) ? (SideMerger.isOutOfBlock(this, line) ? SideMerger.OUT_OF_BLOCK : prefix)
              : hidden.contains(line) ? SideMerger.HIDDEN : ' ', line));
    }

    return diffLines;
  }

  // Parts of one change too large for a chapter (see Node#piece) print as one diff, the code of the parts other chapters
  // read as a line of ... (the members of a new class, the statements of a new method), so a chapter reading some
  // members of a class reads them within its declaration and its closing line, and sees where the others lie
  public List<DiffNode.DiffLine> changeLines(Set<Integer> bridged, int preambleEnd, Set<Integer> partnerLines) {
    List<DiffNode.DiffLine> diffLines = new ArrayList<>();
    Integer previous = null;
    for (int[] range : this.changeRanges(bridged, preambleEnd, partnerLines)) {
      if (previous != null && partsOfOneChange()) {
        addGap(diffLines, lines, previous, range[0]);
      }
      previous = range[1];
      for (int line = range[0]; line <= range[1]; line++) {
        diffLines.add(diffLine(prefix, line));
      }
    }

    return diffLines;
  }

  boolean partsOfOneChange() {
    return !changes.isEmpty() && changes.stream().allMatch(change -> change.getWhole() != null)
            && changes.stream().map(Diffs::wholeOf).distinct().count() == 1;
  }

  String line(int line) {
    return lines[line - 1];
  }

  boolean inWindow(int line) {
    return line >= top && line <= bottom;
  }

  // The lines of the window
  IntStream window() {
    return IntStream.rangeClosed(top, bottom);
  }

  // The lines of the window but the kept ones are left out
  void hideExcept(Set<Integer> kept) {
    window().filter(line -> !kept.contains(line)).forEach(hidden::add);
  }

  // A line of the file of the side, as a diff prints it with the given marker
  DiffNode.DiffLine diffLine(char marker, int line) {
    return sideLine(marker, line(line), context.isSrc(), line);
  }

  // A line of a file of one revision, as a diff prints it with the given marker
  static DiffNode.DiffLine sideLine(char marker, String text, boolean src, int line) {
    return new DiffNode.DiffLine(marker, text, src ? line : 0, src ? 0 : line);
  }

  // A line of ... standing for the lines from one line to another, both excluded, where they hold code
  static void addGap(List<DiffNode.DiffLine> diffLines, String[] fileLines, int previous, int next) {
    FileLines.firstCodeLine(fileLines, previous + 1, next)
            .ifPresent(skipped -> diffLines.add(new DiffNode.DiffLine(' ', FileLines.ellipsis(fileLines[skipped - 1]))));
  }

  // Whether the lines of the tree hold nothing but its code
  boolean ownsLines(Tree tree) {
    String content = context.getFileContent();
    TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(tree, content);
    int start = lineStarts.get(range.startLine() - 1);
    int end = lineStarts.get(range.endLine() - 1) + lines[range.endLine() - 1].length();
    return content.substring(start, tree.getPos()).isBlank() && content.substring(Math.min(tree.getEndPos(), end), end).isBlank();
  }
}
