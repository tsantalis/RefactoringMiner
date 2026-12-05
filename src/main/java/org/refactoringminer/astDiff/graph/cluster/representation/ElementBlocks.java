package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.tree.Tree;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.graph.cluster.traverse.NarrativeElement;
import org.refactoringminer.astDiff.graph.cluster.traverse.TraversalPattern;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import javax.annotation.Nullable;
import java.util.*;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.Block;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.Control;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.DependencyBlock;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.DiffBlock;
import org.refactoringminer.astDiff.graph.cluster.representation.DiffBuilder.DiffContexts;

// The blocks of a narrative element: its context groups, the diff each prints, and the diffs read as one
final class ElementBlocks {
  static List<Block> elementBlocks(NarrativeElement element, List<Node> localSides, int length,
                                           Set<Graph<Node, Edge>> graphs) {
    Graph<Node, Edge> graph = element.getGraph();
    ElementDiffs diffs = elementDiffs(element, length);
    List<Map<Node, Set<Node>>> contextGroups = diffs.contextGroups();

    Map<Integer, List<Node>> indexDependencies = MergeGroup.dependenciesIndex(localSides, element.getMainsToSides(), contextGroups);

    List<Block> blocks = new ArrayList<>();
    for (int i = 0; i <= contextGroups.size(); i++) {
      for (Node dependency : indexDependencies.getOrDefault(i, List.of())) {
        blocks.add(new DependencyBlock(dependency));
      }

      if (i == contextGroups.size()) {
        break;
      }

      DiffBlock diffBlock = diffs.diffBlocks().get(i);
      if (diffBlock == null) {
        blocks.addAll(movedAsIsBlocks(contextGroups.get(i), length));
        continue;
      }

      // The unit sets the links of the diff it prints
      blocks.add(new DiffBlock(diffBlock.diffNode().copy(), diffBlock.shownLines(), diffBlock.controls(), diffBlock.counterparts()));
    }
    blocks = ControlLines.addControlLines(mergeOverlappingDiffs(blocks, length), graph, graphs, length);

    return blocks;
  }

  // The context groups of an element and the diff each prints, null for a group printing none (see movedAsIsBlocks): what
  // the changes of the element give whatever unit prints it, so built once for the many units a chapter is measured as
  // while it is planned (see ChapterPlanner) and printed by afterwards
  private record ElementDiffs(List<Map<Node, Set<Node>>> contextGroups, List<DiffBlock> diffBlocks) {
  }

  // By element, as an element changes only by becoming a block (see NarrativeElement#asBlock), and by the length of the
  // prompt ids and whether it is a block
  private static final Map<NarrativeElement, Map<List<Object>, ElementDiffs>> ELEMENT_DIFFS =
          Collections.synchronizedMap(new WeakHashMap<>());

  private static ElementDiffs elementDiffs(NarrativeElement element, int length) {
    boolean block = element.isBlock();
    List<Object> key = List.of(length, block);
    Map<List<Object>, ElementDiffs> elementDiffs = ELEMENT_DIFFS.get(element);
    ElementDiffs diffs = elementDiffs == null ? null : elementDiffs.get(key);
    if (diffs != null) {
      return diffs;
    }

    // The units a chapter is measured as while it is planned rebuild their elements (see NarrativeElement#with), so the
    // diffs are kept by what they are computed from as well: the mains in their order, the leaves, the graph, the length
    // and whether the element is a block. Kept on the first main, to live as long as the graph
    Graph<Node, Edge> graph = element.getGraph();
    List<Node> mains = element.getMainsToSides().keySet().stream().toList();
    List<TraversalPattern> leaves = List.copyOf(element.getLeaves());
    diffs = mains.isEmpty() ? computeElementDiffs(mains, leaves, graph, length, block)
            : (ElementDiffs) mains.get(0).rendered(new ElementDiffsKey(mains, leaves, graph, length, block),
                    () -> computeElementDiffs(mains, leaves, graph, length, block));
    ELEMENT_DIFFS.computeIfAbsent(element, cached -> new java.util.concurrent.ConcurrentHashMap<>()).put(key, diffs);
    return diffs;
  }

  private static ElementDiffs computeElementDiffs(List<Node> mains, List<TraversalPattern> leaves, Graph<Node, Edge> graph,
                                                  int length, boolean block) {
    Set<Map<Node, Set<Node>>> groups = ContextGroups.isolateLocationContexts(MergeGroup.aggregateByContextMapping(mains, graph), graph);
    List<Map<Node, Set<Node>>> contextGroups = absorbShownChanges(MergeGroup.orderContextGroups(groups, new LinkedHashSet<>(mains), leaves),
            length, graph, block);
    List<DiffBlock> diffBlocks = new ArrayList<>();
    for (Map<Node, Set<Node>> contextGroup : contextGroups) {
      diffBlocks.add(DiffBuilder.buildDiffBlock(contextGroup, length, graph, block));
    }
    return new ElementDiffs(contextGroups, diffBlocks);
  }


  // The inputs of the diffs of an element: the graph by identity, the mains and the leaves in their order
  private record ElementDiffsKey(List<Node> mains, List<TraversalPattern> leaves, Graph<Node, Edge> graph, int length, boolean block) {
    @Override
    public boolean equals(Object other) {
      return other instanceof ElementDiffsKey key && graph == key.graph && length == key.length && block == key.block
              && mains.equals(key.mains) && leaves.equals(key.leaves);
    }

    @Override
    public int hashCode() {
      return Objects.hash(mains, System.identityHashCode(graph), length, block);
    }
  }

  // Code moved as it is, as a member reordered within its class, changes no line, so the diff of its two places has no
  // line to mark and is not printed: the reviewer is not told the member moved while the raw diff shows it removed at one
  // place and added at another, and the changes of the graph are not all accounted for (es_106531 ApiKey,
  // rocketmq_9048 PopMessageProcessor field). Each place prints as a short diff instead, linked by moved_to and
  // moved_from: the place it left by its removed signature, the place it arrived at by its signature as unchanged lines,
  // as the specification reads code that arrived as it was, a line of ... standing for its body. A group holding other
  // changes than moves prints nothing, as before
  private static List<Block> movedAsIsBlocks(Map<Node, Set<Node>> contextGroup, int length) {
    Set<Node> changes = MergeGroup.changesOf(contextGroup);
    if (changes.isEmpty() || changes.stream().anyMatch(change -> !change.getNodeType().equals(NodeType.SRC_MOVE)
            && !change.getNodeType().equals(NodeType.DST_MOVE))) {
      return List.of();
    }
    List<Block> blocks = new ArrayList<>();
    for (SrcDst srcDst : List.of(SrcDst.SRC, SrcDst.DST)) {
      List<Node> sideChanges = MergeGroup.sortNodes(new HashSet<>(changes.stream().filter(change -> change.getSrcDst().equals(srcDst)).toList()));
      if (sideChanges.isEmpty()) {
        continue;
      }
      List<DiffNode.DiffLine> lines = new ArrayList<>();
      for (Node change : sideChanges) {
        lines.addAll(movedAsIsLines(change, srcDst.equals(SrcDst.SRC) ? '-' : ' '));
      }
      Node first = sideChanges.get(0);
      boolean src = srcDst.equals(SrcDst.SRC);
      DiffNode diffNode = DiffNode.of(src ? first.getPath() : null, src ? null : first.getPath(), src ? sideChanges : List.of(),
              src ? List.of() : sideChanges, DiffLocation.at(first.getInclusiveLocation()), SideMerger.collapseHidden(lines), length);
      blocks.add(new DiffBlock(diffNode, List.of(), List.of(), List.of()));
    }
    return blocks;
  }

  // The lines of code moved as it is: a declaration by its header (see RMInfo#header), from its signature on, and its
  // last line, other code whole; the lines left out are hidden
  private static List<DiffNode.DiffLine> movedAsIsLines(Node change, char prefix) {
    String content = change.getFileContent();
    String[] fileLines = FileLines.lines(content);
    RMInfo rm = change.getRM();
    TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(change.getTree(), content);
    int[] header = headerLines(change);
    int top = header != null ? header[0] : range.startLine();
    int headerEnd = header != null ? header[1] : range.endLine();
    List<DiffNode.DiffLine> lines = new ArrayList<>();
    boolean closes = Node.closesCode(change.getTree(), content);
    for (int line = top; line <= range.endLine(); line++) {
      boolean shown = line <= headerEnd || closes && line == range.endLine();
      lines.add(DiffSide.sideLine(shown ? prefix : SideMerger.HIDDEN, fileLines[line - 1], change.isSrc(), line));
    }
    return lines;
  }

  // The lines a declaration reads by as a header, from its signature on (see RMInfo#signatureStart) to the end of its
  // header, and for an operation to the line its body opens on: a signature whose parameters break over lines ends with
  // the line closing them and opening the body (`) {`), which cut before it reads as broken code. None when the code
  // declares nothing
  @Nullable
  static int[] headerLines(Node change) {
    RMInfo rm = change.getRM();
    if ((rm.declaredOperation() == null && rm.declaredClass() == null) || rm.header().isEmpty()) {
      return null;
    }
    String content = change.getFileContent();
    int top = TreeUtilFunctions.getLineRange(rm.signatureStart(), content).startLine();
    int end = TreeUtilFunctions.getLineRange(rm.header().get(rm.header().size() - 1), content).endLine();
    Integer bodyStart = bodyStart(change);
    if (bodyStart != null) {
      end = Math.max(end, FileLines.lineAt(content, bodyStart));
    }
    return new int[] {top, end};
  }

  // The offset the body of the operation the node declares starts at, as RM gives the body; null for a node declaring
  // no operation, or one without a body
  @Nullable
  static Integer bodyStart(Node node) {
    gr.uom.java.xmi.UMLOperation operation = node.getRM().declaredOperation();
    return operation == null || operation.getBody() == null ? null
            : operation.getBody().getCompositeStatement().getLocationInfo().getStartOffset();
  }

  // Two diffs printed one after the other at one location, the end of the first sharing its lines with the start of the
  // second, such as the edits of two branches of an if/else-if chain meeting on the line of the else, read as one diff
  // printing those lines once; what the second relies on is printed before both
  // TODO: a diff rendered from several blocks (here and in render) is located at the first, not at the members it holds
  //  (es_116964 in chapters.json)
  private static List<Block> mergeOverlappingDiffs(List<Block> blocks, int length) {
    List<Block> merged = new ArrayList<>(blocks);
    for (int i = 0; i < merged.size(); i++) {
      if (!(merged.get(i) instanceof DiffBlock first)) {
        continue;
      }

      int next = i + 1;
      while (next < merged.size() && merged.get(next) instanceof DependencyBlock) {
        next++;
      }
      if (next == merged.size() || !(merged.get(next) instanceof DiffBlock second)) {
        continue;
      }

      int shared = sharedLines(first, second);
      if (shared == 0) {
        continue;
      }

      DiffNode firstNode = first.diffNode();
      DiffNode secondNode = second.diffNode();
      List<DiffNode.DiffLine> lines = new ArrayList<>(firstNode.getDiffLines());
      lines.addAll(secondNode.getDiffLines().subList(shared, secondNode.getDiffLines().size()));
      List<ShownLines> shownLines = new ArrayList<>();
      for (ShownLines shown : first.shownLines()) {
        ShownLines other = second.shownLines().stream().filter(side -> side.srcDst().equals(shown.srcDst())).findFirst().orElseThrow();
        Set<Integer> hidden = new HashSet<>(shown.hidden());
        hidden.addAll(other.hidden());
        shownLines.add(new ShownLines(shown.srcDst(), shown.path(), shown.top(), other.bottom(), hidden));
      }
      List<Control> controls = new ArrayList<>(first.controls());
      controls.addAll(second.controls());
      List<Control> counterparts = new ArrayList<>(first.counterparts());
      counterparts.addAll(second.counterparts());
      DiffBlock mergedBlock = new DiffBlock(Diffs.joined(List.of(firstNode, secondNode), lines, length), shownLines, controls,
              counterparts);

      List<Block> dependencies = new ArrayList<>(merged.subList(i + 1, next));
      merged.subList(i, next + 1).clear();
      merged.addAll(i, dependencies);
      merged.add(i + dependencies.size(), mergedBlock);
      i = i + dependencies.size() - 1;
    }

    return merged;
  }

  // The number of lines ending the first diff that start the second one, printed unchanged by both: the two diffs show
  // the same file at the same location in both revisions, and their windows overlap by those lines on each side
  private static int sharedLines(DiffBlock first, DiffBlock second) {
    if (!first.diffNode().getLocation().equals(second.diffNode().getLocation()) || first.shownLines().size() != 2
            || second.shownLines().size() != 2) {
      return 0;
    }
    // A diff leaving out lines its windows share prints them on neither side alike
    for (ShownLines shown : first.shownLines()) {
      ShownLines other = second.shownLines().stream()
              .filter(side -> side.srcDst().equals(shown.srcDst()) && side.path().equals(shown.path())).findFirst().orElse(null);
      if (other != null && !(shown.shows(other.top(), shown.bottom()) && other.shows(other.top(), shown.bottom()))) {
        return 0;
      }
    }

    int shared = -1;
    for (ShownLines shown : first.shownLines()) {
      ShownLines other = second.shownLines().stream()
              .filter(side -> side.srcDst().equals(shown.srcDst()) && side.path().equals(shown.path())).findFirst().orElse(null);
      if (other == null || other.top() <= shown.top() || shown.bottom() < other.top() || shown.bottom() >= other.bottom()) {
        return 0;
      }
      int sideShared = shown.bottom() - other.top() + 1;
      if (shared != -1 && shared != sideShared) {
        return 0;
      }
      shared = sideShared;
    }

    List<DiffNode.DiffLine> firstLines = first.diffNode().getDiffLines();
    List<DiffNode.DiffLine> secondLines = second.diffNode().getDiffLines();
    if (shared > firstLines.size() || shared > secondLines.size()) {
      return 0;
    }
    for (int k = 0; k < shared; k++) {
      DiffNode.DiffLine ending = firstLines.get(firstLines.size() - shared + k);
      DiffNode.DiffLine starting = secondLines.get(k);
      if (ending.prefix() != ' ' || starting.prefix() != ' ' || !ending.text().equals(starting.text())) {
        return 0;
      }
    }
    return shared;
  }

  // A diff prints as changed every change of its element within its lines, so the changes of a group within the lines
  // another diff shows, such as a parameter renamed in the signature a diff of the body starts with, are presented by
  // that diff rather than printed again by one of their own. A diff with no context in the revision of a change, as a
  // new file printed against the lines its moved code left, does not take that change: it reads on its own, linked to
  // the diff as where the code went
  private static List<Map<Node, Set<Node>>> absorbShownChanges(List<Map<Node, Set<Node>>> contextGroups, int length,
                                                              Graph<Node, Edge> graph, boolean block) {
    List<Map<Node, Set<Node>>> groups = new ArrayList<>(contextGroups);
    boolean absorbed = true;
    while (absorbed) {
      absorbed = false;
      List<DiffBlock> blocks = groups.stream().map(group -> DiffBuilder.buildDiffBlock(group, length, graph, block)).toList();
      for (int i = 0; i < groups.size() && !absorbed; i++) {
        DiffBlock showing = blocks.get(i);
        if (showing == null || showing.shownLines().isEmpty()) {
          continue;
        }

        DiffContexts contexts = DiffBuilder.resolveContexts(groups.get(i), graph);
        for (int j = 0; j < groups.size(); j++) {
          Set<Node> changes = MergeGroup.changesOf(groups.get(j));
          if (i == j || changes.isEmpty() || !changes.stream().allMatch(change -> showing.shownLines().stream()
                  .anyMatch(shown -> ShownLines.changeWithinLines(change, shown)))
                  || changes.stream().anyMatch(change -> (change.isSrc() ? contexts.srcContext() : contexts.dstContext()) == null)) {
            continue;
          }

          groups.set(i, absorb(groups.get(i), changes, graph));
          groups.remove(j);
          absorbed = true;
          break;
        }
      }
    }

    return groups;
  }

  private static Map<Node, Set<Node>> absorb(Map<Node, Set<Node>> contextGroup, Set<Node> changes, Graph<Node, Edge> graph) {
    Map<Node, Set<Node>> absorbing = new HashMap<>();
    contextGroup.forEach((context, contextChanges) -> absorbing.put(context, new HashSet<>(contextChanges)));

    DiffContexts contexts = DiffBuilder.resolveContexts(contextGroup, graph);
    for (Node change : changes) {
      absorbing.computeIfAbsent(change.isSrc() ? contexts.srcContext() : contexts.dstContext(), context -> new HashSet<>()).add(change);
    }

    return absorbing;
  }

  // The diff blocks of the elements read without the dependencies of a unit, as each unit reads its own changes
  static List<DiffBlock> ownDiffBlocks(List<NarrativeElement> elements, int length) {
    Set<Graph<Node, Edge>> graphs = Diffs.graphsOf(elements);
    List<DiffBlock> diffBlocks = new ArrayList<>();
    for (NarrativeElement element : elements) {
      for (Block block : elementBlocks(element, List.of(), length, graphs)) {
        if (block instanceof DiffBlock diffBlock) {
          diffBlocks.add(diffBlock);
        }
      }
    }
    return diffBlocks;
  }
}
