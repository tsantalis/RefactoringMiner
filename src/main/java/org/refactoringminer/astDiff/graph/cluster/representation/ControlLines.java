package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.tree.Tree;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLOperation;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import javax.annotation.Nullable;
import java.util.*;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.Block;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.Control;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.DependencyBlock;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.DiffBlock;

// The code deciding whether and how often the code of a diff runs, printed around its window
final class ControlLines {
  // Each diff printed with the code deciding whether and how often the code of its window runs, above and below that
  // window (see controlLines). Applied once diffs sharing lines are merged, as one window then reads with it once. Diffs
  // of one member printed one after the other whose control lines hold the window of another, or which print the same
  // control lines, as two edits of one loop, read as one diff, printing that code once; what the later ones rely on is
  // printed before it
  static List<Block> addControlLines(List<Block> blocks, Graph<Node, Edge> graph, Set<Graph<Node, Edge>> graphs, int length) {
    List<Block> result = new ArrayList<>();
    List<Controlled> group = new ArrayList<>();
    List<Block> held = new ArrayList<>();
    for (Block block : blocks) {
      Controlled controlled = block instanceof DiffBlock diffBlock ? controlled(diffBlock, graph, graphs) : null;
      if (block instanceof DependencyBlock) {
        (group.isEmpty() ? result : held).add(block);
        continue;
      }
      if (!group.isEmpty() && (controlled == null || group.stream().noneMatch(member -> member.readsWith(controlled)))) {
        result.add(render(group, length));
        result.addAll(held);
        group.clear();
        held.clear();
      }
      if (controlled == null) {
        result.add(block);
        continue;
      }
      result.addAll(held);
      held.clear();
      group.add(controlled);
    }
    if (!group.isEmpty()) {
      result.add(render(group, length));
    }
    result.addAll(held);
    return result;
  }

  // A diff with the window of the side its control lines are of, and those lines
  private record Controlled(DiffBlock block, Node context, int top, int bottom, Set<Integer> lines,
                            Map<Node, Set<Integer>> counterpartLines) {
    // Whether the two diffs read as one: they show one member of one revision, and the control lines of one hold lines
    // of the window of the other, or both print the same control lines, as two edits of one loop
    boolean readsWith(Controlled other) {
      return Diffs.sameFile(context, other.context)
              && block.diffNode().getLocation().equals(other.block.diffNode().getLocation())
              && (lines.stream().anyMatch(line -> other.top <= line && line <= other.bottom)
              || other.lines.stream().anyMatch(line -> top <= line && line <= bottom)
              || lines.stream().anyMatch(other.lines::contains));
    }
  }

  @Nullable
  // The control lines of a diff, as controlled gives them for the block: the same for every copy of the block the many
  // units a chapter is measured as print (see ChapterPlanner), so computed once, kept on the context of the first control
  // to live as long as the graph
  private static Controlled controlled(DiffBlock diffBlock, Graph<Node, Edge> graph, Set<Graph<Node, Edge>> graphs) {
    if (diffBlock.controls().isEmpty()) {
      return null;
    }
    Set<Identity> graphIdentities = new HashSet<>();
    graphs.forEach(other -> graphIdentities.add(new Identity(other)));
    ControlledKey key = new ControlledKey(List.copyOf(diffBlock.controls()), List.copyOf(diffBlock.counterparts()),
            List.copyOf(diffBlock.diffNode().getSrcChanges()), List.copyOf(diffBlock.diffNode().getDstChanges()),
            new Identity(graph), graphIdentities);
    Controlled lines = (Controlled) diffBlock.controls().get(0).context().rendered(key, () -> {
      Controlled computed = computeControlled(diffBlock, graph, graphs);
      Map<Node, Set<Integer>> counterpartLines = new LinkedHashMap<>();
      computed.counterpartLines().forEach((context, contextLines) -> counterpartLines.put(context, Collections.unmodifiableSet(contextLines)));
      return new Controlled(null, computed.context(), computed.top(), computed.bottom(), Collections.unmodifiableSet(computed.lines()),
              Collections.unmodifiableMap(counterpartLines));
    });
    return new Controlled(diffBlock, lines.context(), lines.top(), lines.bottom(), lines.lines(), lines.counterpartLines());
  }

  // What controlled reads: the controls, counterparts and changes of the block, the graph and the graphs of the unit by identity
  private record ControlledKey(List<Control> controls, List<Control> counterparts, List<Node> srcChanges, List<Node> dstChanges,
                               Identity graph, Set<Identity> graphs) {
  }

  private record Identity(Object object) {
    @Override
    public boolean equals(Object other) {
      return other instanceof Identity identity && identity.object == object;
    }

    @Override
    public int hashCode() {
      return System.identityHashCode(object);
    }
  }

  private static Controlled computeControlled(DiffBlock diffBlock, Graph<Node, Edge> graph, Set<Graph<Node, Edge>> graphs) {
    Control first = diffBlock.controls().get(0);
    int top = diffBlock.controls().stream().mapToInt(Control::top).min().orElseThrow();
    int bottom = diffBlock.controls().stream().mapToInt(Control::bottom).max().orElseThrow();
    // The changes of the diff in that revision, which tell the cases whose condition they edit
    DiffNode diffNode = diffBlock.diffNode();
    List<Tree> targets = (first.context().isSrc() ? diffNode.getSrcChanges() : diffNode.getDstChanges()).stream()
            .map(Node::getTree).toList();
    Set<Integer> lines = new TreeSet<>();
    for (Control control : diffBlock.controls()) {
      if (Diffs.sameFile(control.context(), first.context())) {
        lines.addAll(controlLines(control.context(), top, bottom, graph, targets));
        lines.addAll(relatedLines(control.context(), top, bottom, graph, graphs));
      }
    }
    // A signature the changes edit is printed by the diff of its own, which shows the parameters it declares: printed
    // again above the body, with ... for its changed lines, it would repeat that diff and hide what it changes
    Set<Integer> changed = changeLines(first.context(), graph);
    Set<Integer> signature = partLines(first.context(), first.context().getMemberSignature(), List.of());
    if (signature.stream().anyMatch(changed::contains)) {
      lines.removeAll(signature);
    }
    // The code of the other revision reading a parameter, as a removed statement, reads with the signature of the member
    // too, which the lines of this revision print: a signature both revisions hold as it is, printed once, shows the
    // parameters of both (see render)
    Map<Node, Set<Integer>> counterpartLines = new LinkedHashMap<>();
    for (Control counterpart : diffBlock.counterparts()) {
      List<int[]> parameterParts = counterpart.context().getParameterParts();
      if (parameterParts.isEmpty() || signature.stream().anyMatch(changed::contains)) {
        continue;
      }
      counterpartLines.computeIfAbsent(counterpart.context(), context -> new TreeSet<>())
              .addAll(partLines(counterpart.context(), parameterParts, List.of()));
      Set<Integer> shownSignature = new TreeSet<>(signature);
      shownSignature.removeIf(line -> top <= line && line <= bottom);
      lines.addAll(shownSignature);
    }
    // The code of the other revision a removed statement relies on, as the declaration of a local it reads, which this
    // revision holds as it is (popMsgFromQueue of rocketmq_8593: `boolean isOrder` and `long offset` the removed
    // accumulation read), reads where this revision holds it, printed once for both
    Set<Integer> revealed = new TreeSet<>();
    for (Control counterpart : diffBlock.counterparts()) {
      for (Node node : relatedNodes(counterpart.context(), counterpart.top(), counterpart.bottom(), graphs)) {
        Node alternative = node.getAlternative();
        if (alternative == null || !Diffs.sameFile(alternative, first.context())) {
          continue;
        }
        revealed.addAll(revealedLines(first.context(), alternative));
        counterpartLines.computeIfAbsent(counterpart.context(), context -> new TreeSet<>())
                .addAll(revealedLines(counterpart.context(), node));
      }
    }
    revealed.removeIf(line -> top <= line && line <= bottom);
    revealed.removeAll(changed);
    lines.addAll(revealed);
    lines.addAll(leadingCommentLines(first.context(), lines, top, bottom, changed));
    return new Controlled(diffBlock, first.context(), top, bottom, lines, counterpartLines);
  }

  // A comment right above a line printed around the window, or above the window itself, reads with it, as within the
  // window (see WindowMarks#keepLeadingComments): it explains the code it is on, which the diff prints because the changes read it,
  // rely on it or run under it. Left out, the declaration a change reads prints without the reason it is there: retryCopy
  // of es_113768 printed `Releasable snapshotFileDownloadsPermitCopy = snapshotFileDownloadsPermit;` and the new
  // placeholder assignment without "If we're retrying we should remove the reference from this instance as the
  // underlying resources get released after the retry copy is created", which is why the field must not keep the
  // permit, and a reviewer, a small model the more, judged the placeholder without the intent it serves. Only comments
  // of the body of the member count: its doc comment is no line of the code the diff prints (see ShownLines#declarationStartLine),
  // and a comment a change edits is printed by the diff of that change. A comment sharing its lines with code, as one
  // ending a statement (`assertEquals(0, breaker.getUsed()); // the memory should be clear`) or naming an argument
  // (`/* artifact= */ null,`), leads no line: printing its lines would print code the diff leaves out
  private static Set<Integer> leadingCommentLines(Node context, Set<Integer> printed, int top, int bottom, Set<Integer> changed) {
    UMLOperation operation = memberOf(context);
    if (operation == null || operation.getBody() == null) {
      return Set.of();
    }
    String content = context.getFileContent();
    LocationInfo body = operation.getBody().getCompositeStatement().getLocationInfo();
    int bodyStart = FileLines.lineAt(content, body.getStartOffset());
    int bodyEnd = FileLines.lineAt(content, body.getEndOffset() - 1);
    List<int[]> comments = FileLines.commentLines(context, true).stream()
            .filter(lines -> bodyStart < lines[0] && lines[1] < bodyEnd && (lines[1] < top || bottom < lines[0]))
            .filter(lines -> java.util.stream.IntStream.rangeClosed(lines[0], lines[1]).noneMatch(changed::contains))
            .sorted(Comparator.comparingInt(lines -> -lines[0])).toList();
    Set<Integer> kept = new TreeSet<>();
    boolean added = true;
    while (added) {
      added = false;
      for (int[] lines : comments) {
        int next = lines[1] + 1;
        if (!kept.contains(lines[0]) && !printed.contains(lines[0]) && (next == top || printed.contains(next) || kept.contains(next))) {
          for (int line = lines[0]; line <= lines[1]; line++) {
            added |= kept.add(line);
          }
        }
      }
    }
    return kept;
  }

  // The diffs as one, their windows in the order of their lines with the control lines above, between and below them, a
  // line of ... standing for the lines left out
  private static DiffBlock render(List<Controlled> group, int length) {
    if (group.size() == 1 && group.get(0).lines().isEmpty()) {
      return group.get(0).block();
    }
    List<Controlled> windows = group.stream().sorted(Comparator.comparingInt(Controlled::top)).toList();
    TreeSet<Integer> control = new TreeSet<>();
    windows.forEach(window -> control.addAll(window.lines()));
    control.removeIf(line -> windows.stream().anyMatch(window -> window.top() <= line && line <= window.bottom()));

    Node context = windows.get(0).context();
    String[] fileLines = FileLines.lines(context.getFileContent());
    List<DiffNode.DiffLine> lines = new ArrayList<>();
    Integer previous = null;
    for (Controlled window : windows) {
      for (int line : previous == null ? control.headSet(window.top()) : control.subSet(previous, false, window.top(), false)) {
        addGap(lines, fileLines, previous, line);
        lines.add(DiffSide.sideLine(' ', fileLines[line - 1], context.isSrc(), line));
        previous = line;
      }
      addGap(lines, fileLines, previous, window.top());
      lines.addAll(window.block().diffNode().getDiffLines());
      previous = window.bottom();
    }
    for (int line : control.tailSet(previous, false)) {
      addGap(lines, fileLines, previous, line);
      lines.add(DiffSide.sideLine(' ', fileLines[line - 1], context.isSrc(), line));
      previous = line;
    }

    List<ShownLines> shownLines = new ArrayList<>();
    List<Control> controls = new ArrayList<>();
    for (Controlled window : windows) {
      shownLines.addAll(window.block().shownLines());
      controls.addAll(window.block().controls());
    }
    // Consecutive control lines are shown as one run, so that code spanning several of them, as a declaration over two
    // lines, reads as shown
    shownLines.addAll(runs(context, control));
    // A line of the other revision holding the code of a printed control line, as the signature both revisions hold, is
    // shown by it
    List<Control> counterparts = new ArrayList<>();
    for (Controlled window : windows) {
      counterparts.addAll(window.block().counterparts());
      for (Map.Entry<Node, Set<Integer>> counterpart : window.counterpartLines().entrySet()) {
        shownLines.addAll(runs(counterpart.getKey(), pairedLines(context, control, counterpart.getKey(), counterpart.getValue())));
      }
    }
    return new DiffBlock(Diffs.joined(windows.stream().map(window -> window.block().diffNode()).toList(), lines, length),
            shownLines, controls, counterparts);
  }

  // The lines among the given ones of the file of the other revision that the mappings of the AST diff pair with printed
  // lines of the file of the context (see LineAnchors#buildAnchors), each holding the same code, within the members
  // holding the two
  private static TreeSet<Integer> pairedLines(Node context, Set<Integer> printed, Node other, Set<Integer> lines) {
    Node src = context.isSrc() ? context : other;
    Node dst = context.isSrc() ? other : context;
    DiffSide srcSide = new DiffSide(src.part(memberTree(src)), Set.of());
    DiffSide dstSide = new DiffSide(dst.part(memberTree(dst)), Set.of());
    TreeSet<Integer> paired = new TreeSet<>();
    for (int[] anchor : LineAnchors.buildAnchors(srcSide, dstSide, LineAnchors.mappingStores(src, dst))) {
      int own = context.isSrc() ? anchor[0] : anchor[1];
      int otherLine = context.isSrc() ? anchor[1] : anchor[0];
      if (printed.contains(own) && lines.contains(otherLine) && LineAnchors.sameLine(srcSide, anchor[0], dstSide, anchor[1])) {
        paired.add(otherLine);
      }
    }
    return paired;
  }

  // The tree of the innermost member holding the node, as RM gives it; the root of its file when none does
  private static Tree memberTree(Node node) {
    UMLOperation operation = memberOf(node);
    Tree root = node.getTree();
    for (Tree tree = node.getTree(); tree != null; tree = tree.getParent()) {
      if (operation != null && tree.getPos() == operation.getLocationInfo().getStartOffset()
              && tree.getEndPos() == operation.getLocationInfo().getEndOffset()) {
        return tree;
      }
      root = tree;
    }
    return root;
  }

  // The lines of the file of the context as runs of consecutive lines
  private static List<ShownLines> runs(Node context, SortedSet<Integer> lines) {
    List<ShownLines> runs = new ArrayList<>();
    Integer runStart = null, runEnd = null;
    for (int line : lines) {
      if (runEnd != null && line == runEnd + 1) {
        runEnd = line;
        continue;
      }
      if (runStart != null) {
        runs.add(new ShownLines(context.getSrcDst(), context.getPath(), runStart, runEnd));
      }
      runStart = line;
      runEnd = line;
    }
    if (runStart != null) {
      runs.add(new ShownLines(context.getSrcDst(), context.getPath(), runStart, runEnd));
    }
    return runs;
  }

  // The lines outside the window holding the code that decides whether and how often the code of the context runs (see
  // Node#getControlParts), but the lines holding changes, which their own diffs show
  private static Set<Integer> controlLines(Node context, int top, int bottom, Graph<Node, Edge> graph, List<Tree> targets) {
    Node.Enclosing control = context.getControlParts(targets);
    Set<Integer> lines = partLines(context, control.parts(), control.hidden());
    lines.removeIf(line -> top <= line && line <= bottom);
    lines.removeAll(changeLines(context, graph));
    return lines;
  }

  // The lines outside the window, within the member holding it, of the code the changes rely on or that relies on them:
  // the dependencies and the usages lying in that member, as the local a change reads declared above the statement the
  // window is (`EsRelation other = (EsRelation) obj;` of es_119580, the locals of popMsgFromQueue rocketmq_8593 reads),
  // or an unchanged statement of the member calling a changed method (paramByNameOrPosition of es_110046). Printed apart,
  // each read as an element of its own next to the diff of its member, which showed `...` where it lies: a reviewer read
  // one member in two or three places, a declaration cut off from the code reading it. As in a window of the whole body
  // (see WindowMarks#revealRelated), they read where they run; a usage by its first line and the code of it using the changes
  private static Set<Integer> relatedLines(Node context, int top, int bottom, Graph<Node, Edge> graph, Set<Graph<Node, Edge>> graphs) {
    Set<Integer> lines = new TreeSet<>();
    for (Node node : relatedNodes(context, top, bottom, graphs)) {
      lines.addAll(revealedLines(context, node));
    }
    lines.removeIf(line -> top <= line && line <= bottom);
    lines.removeAll(changeLines(context, graph));
    return lines;
  }

  // The dependencies and the usages of the changes of the graph lying in the member holding the window of the context,
  // outside that window (see relatedLines). The member is the innermost one: a member of an anonymous or a local class is
  // a body of its own, which the code around its class does not run. A usage of test code is left out, as it is not
  // printed as an element either
  private static List<Node> relatedNodes(Node context, int top, int bottom, Set<Graph<Node, Edge>> graphs) {
    int[] member = memberLines(context);
    if (member == null) {
      return List.of();
    }
    String content = context.getFileContent();
    Set<Node> related = new LinkedHashSet<>();
    // The graphs of the unit: a usage of a change of another element of the unit lies in the graph of that change
    for (Graph<Node, Edge> graph : graphs) {
      for (Node node : graph.vertexSet()) {
        if (!node.isExtension() || !Diffs.sameFile(node, context)) {
          continue;
        }
        TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(node.getTree(), content);
        if (range.startLine() < member[0] || member[1] < range.endLine() || top <= range.startLine() && range.endLine() <= bottom) {
          continue;
        }
        boolean relied = false, relying = false;
        for (Edge edge : graph.edgesOf(node)) {
          if (!edge.getType().equals(EdgeType.DEF_USE)) {
            continue;
          }
          if (graph.getEdgeSource(edge) == node && !graph.getEdgeTarget(edge).isExtension()) {
            relied = true;
          }
          if (graph.getEdgeTarget(edge) == node && !graph.getEdgeSource(edge).isExtension()) {
            relying = true;
          }
        }
        if (relied || relying && !LanguageKnowledge.isTest(node.getPath())) {
          related.add(node);
        }
      }
    }
    return new ArrayList<>(related);
  }

  // The first and the last line of the innermost member holding the context
  @Nullable
  private static int[] memberLines(Node context) {
    UMLOperation operation = memberOf(context);
    if (operation == null) {
      return null;
    }
    LocationInfo location = operation.getLocationInfo();
    return FileLines.lineSpan(context.getFileContent(), location.getStartOffset(),
            Math.max(location.getStartOffset(), location.getEndOffset() - 1));
  }

  // The innermost member holding the context, the context itself when it declares one, as RM gives them
  @Nullable
  private static UMLOperation memberOf(Node context) {
    return context.getRM().declaredOperation() != null ? context.getRM().declaredOperation() : context.getRM().operation();
  }

  // The lines a dependency or a usage printed as an element of its own, in the file of the context: the code holding it (a
  // usage by the code holding its uses, the conditions it runs under), and a dependency, or a usage whose uses are not
  // known, whole
  private static Set<Integer> revealedLines(Node context, Node node) {
    int[] member = memberLines(context);
    Set<Integer> lines = new TreeSet<>();
    // The code holding both it and the window, as the member and the branch of an else-if chain they lie in, prints as the
    // window's control lines tell (an else-if branch by its own condition, see Slices#controlParts)
    List<int[]> shared = context.getEnclosing().parts();
    List<int[]> parts = node.getEnclosing().parts().stream()
            .filter(part -> shared.stream().noneMatch(other -> other[0] == part[0] && other[1] == part[1])).toList();
    lines.addAll(partLines(context, parts, node.getEnclosing().hidden()));
    if (!node.hasUses()) {
      FileLines.addLines(lines, TreeUtilFunctions.getLineRange(node.getTree(), context.getFileContent()));
    }
    // The code around the member, as the class and the method an anonymous class lies in, is not the member's
    if (member != null) {
      lines.removeIf(line -> line < member[0] || member[1] < line);
    }
    return lines;
  }

  // The lines of the parts in the file of the context (see FileLines#partLines)
  private static Set<Integer> partLines(Node context, List<int[]> parts, List<int[]> hidden) {
    return FileLines.partLines(context.getFileContent(), parts, hidden);
  }

  // The lines the changes of the revision of the context lie on in its file, which their own diffs show
  private static Set<Integer> changeLines(Node context, Graph<Node, Edge> graph) {
    String content = context.getFileContent();
    Set<Integer> lines = new HashSet<>();
    for (Node node : graph.vertexSet()) {
      if (node.isContext() || node.isExtension() || !Diffs.sameFile(node, context)) {
        continue;
      }
      FileLines.addLines(lines, TreeUtilFunctions.getLineRange(node.getTree(), content));
    }
    return lines;
  }

  private static void addGap(List<DiffNode.DiffLine> lines, String[] fileLines, @Nullable Integer previous, int next) {
    if (previous != null) {
      DiffSide.addGap(lines, fileLines, previous, next);
    }
  }
}
