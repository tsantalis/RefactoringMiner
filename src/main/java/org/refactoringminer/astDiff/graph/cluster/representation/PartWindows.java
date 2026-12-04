package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.graph.*;
import gr.uom.java.xmi.UMLOperation;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import javax.annotation.Nullable;
import java.util.*;

// The parts of a change of another chapter that a dependency prints, each as the window of the diff presenting it
final class PartWindows {
  // The lines of a diff presenting a part of the change another chapter reviews, as a dependency prints them for the part
  // (see renderWindow): the lines of the part that partCode prints, each as the diff prints it, with its marker, and
  // the lines of the other revision the diff pairs with them, those within the part and those of the code RM maps the
  // part to.
  // A chapter relying on a change of another chapter reads it mostly for what changed in it: a parameter it now passes,
  // a declaration that is gone, a value assigned otherwise. As plain code of one revision (partCode) the part read as
  // code in force: the renamed counter of es_123290 as two declarations both in force (`int iter = 0;` and
  // `int currentIteration = 0;`), the TestNode(String, Settings) of es_109236 neither as a new constructor nor with
  // `settings,` as the one edit of the body it takes over (`Settings.EMPTY` before), the old finishIndexAndLoop of
  // es_123926 as a method in force though the rewrite removes it; a large model may rebuild that by turning to the
  // named chapter, while a small model reading in order judges the code relying on it against a wrong premise. Read as
  // the window of its diff, the part tells what the change does to it in the format of the diffs of the chapters.
  // Null when no diff of the group prints every line the part prints, as a statement added whole whose parts several
  // diffs present (see markedContent), or when the part holds no change of its revision
  // Kept lines the diff's window leaves out read from the file around it, the header of a member before a window
  // starting within its body, its closing line after a window ending before it, with the code between marked as a gap
  // within the window is (see outsideLines)
  @Nullable
  static PartWindow partWindow(Node part, List<DiffNode> group, List<DiffNode> presenting) {
    boolean src = part.isSrc();
    List<Node> sideChanges = sideChanges(part, group);
    Set<Integer> kept = keptLines(part, sideChanges);
    if (kept == null) {
      return null;
    }
    String[] fileLines = FileLines.lines(part.getFileContent());
    // The lines of the file of the part its changes lie on
    Set<Integer> changedLines = new HashSet<>();
    for (Node change : sideChanges) {
      FileLines.addLines(changedLines, TreeUtilFunctions.getLineRange(change.getTree(), part.getFileContent()));
    }
    for (DiffNode member : presenting) {
      if (!part.getPath().equals(src ? member.getSrcPath() : member.getDstPath())) {
        continue;
      }
      List<DiffNode.DiffLine> lines = member.getDiffLines();
      Map<Integer, Integer> index = new HashMap<>();
      for (int i = 0; i < lines.size(); i++) {
        int line = lines.get(i).line(src);
        if (line > 0) {
          index.putIfAbsent(line, i);
        }
      }
      // The lines the part prints that the diff leaves out are unchanged code before its window, as the doc comment of a
      // member whose diff starts at its signature, which read as unchanged lines ahead of it; a changed line the diff
      // does not print leaves the part to another diff
      List<Integer> printedKept = kept.stream().filter(index::containsKey).toList();
      if (printedKept.isEmpty()) {
        continue;
      }
      TreeMap<Integer, String> leading = new TreeMap<>();
      TreeMap<Integer, String> trailing = new TreeMap<>();
      boolean complete = true;
      for (int line : kept) {
        if (index.containsKey(line) || fileLines[line - 1].isBlank()) {
          continue;
        }
        if (changedLines.contains(line)) {
          complete = false;
          break;
        }
        if (line < printedKept.get(0)) {
          leading.put(line, fileLines[line - 1].replace("\r", ""));
        } else if (line > printedKept.get(printedKept.size() - 1)) {
          trailing.put(line, fileLines[line - 1].replace("\r", ""));
        }
      }
      if (!complete) {
        continue;
      }
      TreeSet<Integer> selected = new TreeSet<>();
      printedKept.stream().map(index::get).forEach(selected::add);
      int first = selected.first(), last = selected.last();
      // The lines of the other revision a changed line of the part reads against, as the diff pairs them: the lines
      // holding the code RM maps the code of a selected line to, as the new signature of a renamed method, and, within the
      // window of the part, the lines of the other revision in a run of removed and added lines holding a selected line,
      // as `-        Settings.EMPTY,` before `+        settings,` of es_109236. Not the removed or added code running on
      // from there outside the part: the 142 removed lines of the old migrateSingleIndex of es_123926, before the new
      // migrateResource RM maps it to, are no lines of migrateResource read against the old ones
      Set<Integer> partners = new TreeSet<>();
      for (int i : selected) {
        if (!isChanged(lines.get(i))) {
          continue;
        }
        int start = i, end = i;
        while (start > 0 && isChanged(lines.get(start - 1))) {
          start--;
        }
        while (end + 1 < lines.size() && isChanged(lines.get(end + 1))) {
          end++;
        }
        Set<Integer> mapped = new HashSet<>();
        if (lines.get(i).line(src) > 0) {
          for (Node change : sideChanges) {
            mapped.addAll(part.counterpartLinesOf(lines.get(i).line(src), change.getDiffs()));
          }
        }
        for (int j = start; j <= end; j++) {
          int other = lines.get(j).line(!src);
          if (lines.get(j).line(src) == 0 && other > 0 && (first <= j && j <= last || mapped.contains(other))) {
            partners.add(j);
          }
        }
      }
      selected.addAll(partners);
      // A part the change adds or removes whole pairs with nothing: where its code in brief is shorter than its lines,
      // it prints so, as a dependency printing it whole would (an accessor on one line, the class body of an enum
      // constant as { ... })
      Map<Integer, Brief> briefs = new HashMap<>();
      if (heldWhole(part, group) && partners.isEmpty() && leading.isEmpty() && trailing.isEmpty()) {
        List<String> brief = Arrays.asList(marked(partCode(part, group), src ? '-' : '+').split("\n", -1));
        int startLine = TreeUtilFunctions.getLineRange(part.getTree(), part.getFileContent()).startLine();
        String startText = fileLines[startLine - 1];
        if (brief.size() < last - first + 1 && index.containsKey(startLine) && index.get(startLine) == first) {
          briefs.put(first, new Brief(last, brief, FileLines.indentation(startText)));
        }
      }
      return new PartWindow(member, part.getLocation(), selected,
              outsideLines(leading, printedKept.get(0), true, fileLines, changedLines),
              outsideLines(trailing, printedKept.get(printedKept.size() - 1), false, fileLines, changedLines), briefs);
    }
    return null;
  }

  // The lines of the file of its revision a part prints as a dependency (see partCode): the header of a type and its
  // closing line; the signature of an operation of the revision before and its closing line; the header of an operation
  // the change edits, the statements the change touches and its closing line; other code whole. Null for a part the change
  // holds no code of, which reads as it is
  @Nullable
  private static Set<Integer> keptLines(Node part, List<Node> sideChanges) {
    Tree tree = part.getTree();
    String content = part.getFileContent();
    TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(tree, content);
    Set<Integer> kept = new TreeSet<>();
    if (part.isTypeHeader()) {
      if (sideChanges.isEmpty()) {
        return null;
      }
      FileLines.addLines(kept, range);
      if (tree.getParent() != null && Node.closesCode(tree.getParent(), content)) {
        kept.add(TreeUtilFunctions.getLineRange(tree.getParent(), content).endLine());
      }
      return kept;
    }
    List<Node> touching = touching(part, sideChanges);
    if (touching.isEmpty()) {
      return null;
    }
    RMInfo rm = part.getRM();
    UMLOperation operation = rm.declaredOperation();
    if (part.isSrc() && operation != null && operation.getBody() != null) {
      int bodyStart = FileLines.lineAt(content, operation.getBody().getCompositeStatement().getLocationInfo().getStartOffset());
      FileLines.addLines(kept, range.startLine(), bodyStart);
      keepClosingLine(kept, tree, content);
      return kept;
    }
    if (operation == null || rm.header().isEmpty()) {
      FileLines.addLines(kept, range);
      return kept;
    }
    List<Tree> touched = touchedTrees(part, touching);
    int headerEnd = TreeUtilFunctions.getLineRange(rm.header().get(rm.header().size() - 1), content).endLine();
    FileLines.addLines(kept, range.startLine(), headerEnd);
    keepClosingLine(kept, tree, content);
    for (Tree touchedTree : touched) {
      int from = Math.max(touchedTree.getPos(), tree.getPos());
      int to = Math.min(touchedTree.getEndPos(), tree.getEndPos());
      if (from < to) {
        FileLines.span(content, from, to - 1).forEach(kept::add);
      }
      // A change within a statement reads with the first and the last line of the statement, which tell what the changed
      // code is passed to and where the statement ends, the code between them left out as a gap (see renderWindow): the
      // added argument `indexSettings` of es_112963 read alone after the signature of build(), as a lone name, and a
      // changed call stopped at its second argument, unclosed: code that does not compile, which a small model reports as
      // a defect of the change. Whole, a statement buries the edit in what it leaves as it is (the 22-line return of the
      // equals of es_107224 for one added comparison)
      Tree statement = part.part(touchedTree).getRM().simpleStatement();
      if (statement != null && tree.getPos() <= statement.getPos() && statement.getEndPos() <= tree.getEndPos()) {
        kept.add(FileLines.lineAt(content, statement.getPos()));
        kept.add(FileLines.lineAt(content, statement.getEndPos() - 1));
      }
    }
    return kept;
  }

  // The last line of the code of the tree, when it closes that code (see Node#closesCode)
  private static void keepClosingLine(Set<Integer> kept, Tree tree, String content) {
    if (Node.closesCode(tree, content)) {
      kept.add(TreeUtilFunctions.getLineRange(tree, content).endLine());
    }
  }

  // The window of a part (see partWindow): the kept lines of the part before the window of its diff (the header of a
  // member whose diff starts within its body), the lines the window selects, and the kept lines after it (the closing
  // line of the member), the code between them left out as within the window. Without a mark of the code left out,
  // the build() of es_112963 read as its signature followed by `+        indexSettings`, and a changed call of
  // syntheticSource stopped at its second argument with no closing line: code that does not compile, which a small
  // model reports as a defect of the change
  static String renderWindow(PartWindow window) {
    return renderWindow(window.diff().getDiffLines(), window.lines(), window.leading().values(), window.trailing().values(),
            window.briefs());
  }

  // The kept lines of a part on one side of the window of its diff, from the file, by their lines, with the code between
  // them and the window: none where it is blank, the lines themselves where they are fewer than three lines of code and
  // no changed line, a line of ... otherwise (at the first line of the code it stands for), as renderWindow reads a gap
  // within the window
  private static TreeMap<Integer, String> outsideLines(TreeMap<Integer, String> kept, int windowLine, boolean before,
                                                       String[] fileLines, Set<Integer> changedLines) {
    TreeMap<Integer, String> printed = new TreeMap<>();
    if (kept.isEmpty()) {
      return printed;
    }
    List<Integer> bounds = new ArrayList<>(kept.keySet());
    if (before) {
      bounds.add(windowLine);
    } else {
      bounds.add(0, windowLine);
    }
    for (int i = 0; i < bounds.size(); i++) {
      int line = bounds.get(i);
      if (kept.containsKey(line)) {
        printed.put(line, kept.get(line));
      }
      if (i + 1 == bounds.size()) {
        break;
      }
      List<Integer> gap = new ArrayList<>();
      for (int between = line + 1; between < bounds.get(i + 1); between++) {
        if (!fileLines[between - 1].isBlank()) {
          gap.add(between);
        }
      }
      if (gap.isEmpty()) {
        continue;
      }
      if (gap.size() >= 3 || gap.stream().anyMatch(changedLines::contains)) {
        String text = fileLines[gap.get(0) - 1].replace("\r", "");
        printed.put(gap.get(0), FileLines.ellipsis(text));
      } else {
        gap.forEach(between -> printed.put(between, fileLines[between - 1].replace("\r", "")));
      }
    }
    return printed;
  }

  // The lines of the diff a window selects, in the order of the diff, the lines between them left out as one line of ...
  // where they hold three lines of code or more, or a line the diff itself leaves out, the code dedented by the
  // indentation of its first line, as dependencies are
  static String renderWindow(List<DiffNode.DiffLine> lines, SortedSet<Integer> selected, Collection<String> leading,
                                     Collection<String> trailing, Map<Integer, Brief> briefs) {
    String first = leading.isEmpty() ? lines.get(selected.first()).text() : leading.iterator().next();
    String indent = FileLines.indentation(first);
    List<String> printed = new ArrayList<>();
    leading.forEach(line -> printed.add(" " + dedent(line, indent)));
    for (int i = selected.first(); i <= selected.last(); ) {
      Brief brief = briefs.get(i);
      if (brief != null && selected.subSet(i, brief.end() + 1).size() == brief.end() + 1 - i) {
        String extra = dedent(brief.indent(), indent);
        brief.lines().forEach(line -> printed.add(line.charAt(0) + extra + line.substring(1)));
        i = brief.end() + 1;
        continue;
      }
      if (selected.contains(i)) {
        printed.add(lines.get(i).prefix() + dedent(lines.get(i).text(), indent));
        i++;
        continue;
      }
      int end = i;
      while (end <= selected.last() && !selected.contains(end)) {
        end++;
      }
      List<DiffNode.DiffLine> gap = lines.subList(i, end);
      boolean leftOut = gap.stream().anyMatch(line -> line.srcLine() == 0 && line.dstLine() == 0);
      List<DiffNode.DiffLine> code = gap.stream().filter(line -> !line.text().isBlank()).toList();
      if (leftOut || code.size() >= 3) {
        String text = code.isEmpty() ? indent + "..." : code.get(0).text();
        printed.add(" " + dedent(FileLines.indentation(text), indent) + "...");
      } else {
        gap.forEach(line -> printed.add(line.prefix() + dedent(line.text(), indent)));
      }
      i = end;
    }
    trailing.forEach(line -> printed.add(" " + dedent(line, indent)));
    return String.join("\n", printed);
  }

  // Every line of the diff, as a dependency prints the whole diff of a change it relies on as a whole
  static SortedSet<Integer> allLines(DiffNode diff) {
    SortedSet<Integer> lines = new TreeSet<>();
    for (int i = 0; i < diff.getDiffLines().size(); i++) {
      lines.add(i);
    }
    return lines;
  }

  private static boolean isChanged(DiffNode.DiffLine line) {
    return line.prefix() == '-' || line.prefix() == '+';
  }

  private static String dedent(String text, String indent) {
    if (text.startsWith(indent)) {
      return text.substring(indent.length());
    }
    return text.stripLeading();
  }

  // The code of a part no diff of the group prints whole (see partWindow), each line marked removed or added when the
  // change removes or adds all of it, as a statement added whole whose frame and statements read in diffs of several
  // chapters (the new if of es_116075 newIndexHasSyntheticSourceUsage, read by the tests relying on its early return,
  // until it read whole, see Narrator#withBareFrames):
  // unmarked, it read as code in force; otherwise its code as it is (see partCode)
  static String markedContent(Node part, List<DiffNode> group) {
    PrintedCode code = partCode(part, group);
    return heldWhole(part, group) ? marked(code, part.isSrc() ? '-' : '+') : code.text();
  }

  // Whether the change adds or removes all of the part, nothing of it taken over from the other revision
  private static boolean heldWhole(Node part, List<DiffNode> group) {
    Tree tree = part.getTree();
    for (DiffNode member : group) {
      for (Node change : part.isSrc() ? member.getSrcChanges() : member.getDstChanges()) {
        for (Node holder = change; holder != null; holder = holder.getWhole()) {
          boolean whole = holder.getNodeType().equals(NodeType.ADDITION) || holder.getNodeType().equals(NodeType.DELETION);
          if (whole && holder.getPath().equals(part.getPath()) && holder.getTree().getPos() <= tree.getPos()
                  && tree.getEndPos() <= holder.getTree().getEndPos()
                  && (part.getRM().declaredOperation() == null || editedLeaves(tree, holder) == null)) {
            return true;
          }
        }
      }
    }
    return false;
  }

  // The code with each line marked, but the lines standing for code left out
  private static String marked(PrintedCode code, char marker) {
    String[] lines = code.text().split("\n", -1);
    List<String> marked = new ArrayList<>();
    for (int i = 0; i < lines.length; i++) {
      marked.add((code.gapLines().contains(i) ? ' ' : marker) + lines[i]);
    }
    return String.join("\n", marked);
  }

  // A part as a dependency reads it (see partWindow): a part of one diff at one location, the lines of the diff it selects
  // The lines a window prints before and after the lines of its diff, by their lines in the file of the part (see
  // outsideLines)
  record PartWindow(DiffNode diff, CodeLocation location, SortedSet<Integer> lines, TreeMap<Integer, String> leading,
                            TreeMap<Integer, String> trailing, Map<Integer, Brief> briefs) {
  }

  // The lines a part the change adds or removes whole prints in place of the lines of the diff from start to end, its code
  // in brief (see PrintedParts#briefs), each line marked, as an accessor on one line
  private record Brief(int end, List<String> lines, String indent) {
  }

  // What a dependency prints of a declaration within the change of another chapter (see UsedParts#usedParts), which is reviewed in
  // that chapter: here it is the code the diffs relying on it build upon, which should tell them what they rely on and
  // no more.
  // - A type reads by its header.
  // - An operation of the revision before reads by its signature (see Node#signatureContent): the code of the revision
  //   before relying on it is removed or replaced, judged by what replaces it, and needs of the callee only what it took
  //   and gave; what the change does to the callee is reviewed in its own chapter, and the code of the revision after
  //   reads it through the part of that revision. Printed by the lines the change touches, the old finishIndexAndLoop of
  //   es_123926, renamed in place to finishResourceAndLoop, read 20 lines of the code the rename edits to the removed call
  //   passing it as a callback by its name.
  // - An operation the change edits reads by its header and the lines the change touches in the revision of the part (see
  //   Node#touchedContent): its caller is judged against the signature it calls and what the change does to it. A member
  //   the change adds whole with code it takes over from another (a body moved into a new overload, see MovedOrigins#movedOrigin) is
  //   edited by the code it does not take over as it is: TestNode(String, Settings) of es_109236, which takes the body of
  //   TestNode(String) over with the settings in place of Settings.EMPTY, reads to the delegation calling it by its header
  //   and that line, where it read whole (62 lines), the body its own diff reviews.
  // - Other code (a field, a member the change adds or rewrites whole) reads whole, as the change holds all of it.
  private static PrintedCode partCode(Node part, List<DiffNode> group) {
    if (part.isTypeHeader()) {
      return part.dependencyCode();
    }
    List<Node> sideChanges = sideChanges(part, group);
    if (part.isSrc() && part.getRM().declaredOperation() != null && !sideChanges.isEmpty()) {
      return part.signatureCode();
    }
    List<Node> touching = touching(part, sideChanges);
    if (touching.isEmpty()) {
      return part.dependencyCode();
    }
    return part.touchedCode(touchedTrees(part, touching));
  }

  // The changes of the group in the revision and the file of the part
  private static List<Node> sideChanges(Node part, List<DiffNode> group) {
    return group.stream().flatMap(member -> (part.isSrc() ? member.getSrcChanges() : member.getDstChanges()).stream())
            .filter(change -> change.getPath().equals(part.getPath())).toList();
  }

  // The changes sharing code with the part
  private static List<Node> touching(Node part, List<Node> sideChanges) {
    Tree tree = part.getTree();
    return sideChanges.stream()
            .filter(change -> change.getTree().getPos() < tree.getEndPos() && tree.getPos() < change.getTree().getEndPos()).toList();
  }

  // The code of the part the changes touching it edit: their trees, or, for an operation a change holds whole, the code
  // it does not take over as it is (see editedLeaves)
  private static List<Tree> touchedTrees(Node part, List<Node> touching) {
    Tree tree = part.getTree();
    Node holding = touching.stream().filter(change -> change.getTree().getPos() <= tree.getPos() && tree.getEndPos() <= change.getTree().getEndPos())
            .findFirst().orElse(null);
    if (holding != null && part.getRM().declaredOperation() != null) {
      List<Tree> edited = editedLeaves(tree, holding);
      if (edited != null) {
        return edited;
      }
    }
    return touching.stream().map(Node::getTree).toList();
  }

  // The code of a declaration of the revision after, within a change holding all of it, that the declaration does not take
  // over as it is from the revision before: the leaves no code of the revision before is mapped to, or mapped to code of
  // another label; null when none of its code is taken over, as for a member written anew
  @Nullable
  private static List<Tree> editedLeaves(Tree tree, Node holding) {
    List<Tree> edited = new ArrayList<>();
    boolean takenOver = false;
    List<Tree> trees = new ArrayList<>(tree.getDescendants());
    trees.add(tree);
    for (Tree leaf : trees) {
      if (!leaf.getChildren().isEmpty()) {
        continue;
      }
      Tree counterpart = null;
      for (ASTDiff diff : holding.getDiffs()) {
        counterpart = diff.getAllMappings().getMonoMappingStore().getSrcForDst(leaf);
        if (counterpart != null) {
          break;
        }
      }
      if (counterpart != null && counterpart.getType().equals(leaf.getType()) && counterpart.getLabel().equals(leaf.getLabel())) {
        takenOver = true;
      } else {
        edited.add(leaf);
      }
    }
    return takenOver ? edited : null;
  }
}
