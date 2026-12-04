package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import javax.annotation.Nullable;
import java.util.*;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.Control;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.DiffBlock;

// The diff of a context group: the sides it prints and how their lines read against each other
final class DiffBuilder {
  static DiffBlock buildDiffBlock(Map<Node, Set<Node>> contextGroup, int length, Graph<Node, Edge> graph, boolean block) {
    DiffContexts contexts = resolveContexts(contextGroup, graph);
    Node srcContext = contexts.srcContext();
    Node dstContext = contexts.dstContext();
    Set<Node> srcChanges = contexts.srcChanges();
    Set<Node> dstChanges = contexts.dstChanges();

    DiffSide src = null, dst = null;
    if (srcContext != null) {
      src = ContextWindow.contextSide(srcContext, srcChanges, block);
      WindowMarks.revealRelated(src, graph);
      WindowMarks.keepLeadingComments(src);
    }
    if (dstContext != null) {
      dst = ContextWindow.contextSide(dstContext, dstChanges, block);
      WindowMarks.revealRelated(dst, graph);
      WindowMarks.keepLeadingComments(dst);
    }
    if (block) {
      WindowMarks.markOtherBlocks(src, graph);
      WindowMarks.markOtherBlocks(dst, graph);
    }
    if (src != null) {
      WindowMarks.keepStructure(src);
    }
    if (dst != null) {
      WindowMarks.keepStructure(dst);
    }

    List<DiffNode.DiffLine> diffLines;
    DiffLocation location;
    boolean printsContext = true;
    DiffSide controlled = null;
    DiffSide counterpart = null;
    int[] partnerWindow = contexts.locationContext() ? partnerWindow(contexts) : null;
    // Code that left is linked to where it went, which shows what it changed
    boolean arrives = contexts.locationContext() && partnerWindow == null && srcChanges.isEmpty() && !dstChanges.isEmpty();
    // Members arriving together, as the methods a pull-up moves, read each against the member it came from (see
    // MovedOrigins#memberOrigins)
    List<DiffSide> memberOrigins = arrives && MovedOrigins.arrivingMembers(dstChanges) ? MovedOrigins.memberOrigins(dstChanges, graph) : null;
    DiffSide origin = arrives && !MovedOrigins.arrivingMembers(dstChanges) ? MovedOrigins.orderedOrigin(dstChanges, graph) : null;
    if (contexts.locationContext() && srcContext != null && dstContext != null && isHeader(srcContext, srcChanges)
            && isHeader(dstContext, dstChanges)) {
      // The changes are of the header of a type or a method, which reads with the lines declaring it, as a signature
      // does: from the first part of the header they change on to the end of the declaration
      List<MappingStore> mappingStores = LineAnchors.mappingStores(srcContext, dstContext);
      src = new DiffSide(srcContext, srcChanges, headerTop(srcContext, srcChanges, dstContext, dstChanges, mappingStores),
              headerBottom(srcContext));
      dst = new DiffSide(dstContext, dstChanges, headerTop(dstContext, dstChanges, srcContext, srcChanges, mappingStores),
              headerBottom(dstContext));
      diffLines = SideMerger.mergedLines(src, dst, mappingStores, graph);
      location = changesLocation(srcChanges, dstChanges);
    } else if (contexts.locationContext() && srcChanges.size() == 1 && dstChanges.size() == 1
            && sharesLinesWithin(src, dst, srcContext, dstContext, graph)) {
      // A change updated in place reads against its counterpart, which nothing of the context is printed around
      Node srcChange = srcChanges.iterator().next();
      Node dstChange = dstChanges.iterator().next();
      src = new DiffSide(srcChange, srcChanges);
      dst = new DiffSide(dstChange, dstChanges);
      diffLines = SideMerger.mergedLines(src, dst, LineAnchors.mappingStores(srcChange, dstChange), graph);
      location = changesLocation(srcChanges, dstChanges);
    } else if (partnerWindow != null) {
      // The changes share their lines with code the other revision holds too, so those lines are printed against
      // the lines holding that code there
      boolean srcChanged = !srcChanges.isEmpty();
      DiffSide changedSide = srcChanged ? src : dst;
      int[] changedWindow = changedLines(changedSide);
      DiffSide partnerSide = new DiffSide(srcChanged ? dstContext : srcContext, Set.of(), partnerWindow[0], partnerWindow[1]);
      changedSide = new DiffSide(changedSide.context, srcChanged ? srcChanges : dstChanges, changedWindow[0], changedWindow[1]);
      src = srcChanged ? changedSide : partnerSide;
      dst = srcChanged ? partnerSide : changedSide;
      diffLines = SideMerger.mergedLines(src, dst, LineAnchors.mappingStores(srcContext, dstContext), graph);
      location = DiffLocation.at(MergeGroup.sortNodes(srcChanged ? srcChanges : dstChanges).get(0).getLocation());
    } else if (memberOrigins != null) {
      // Each member reads against the lines of the member it came from, in the order the members now stand; a member
      // coming from none reads added
      List<Node> members = MergeGroup.sortNodes(dstChanges);
      diffLines = new ArrayList<>();
      int previous = -1;
      for (int i = 0; i < members.size(); i++) {
        Node member = members.get(i);
        int[] window = changedLines(new DiffSide(dst.context, Set.of(member)));
        DiffSide memberOrigin = memberOrigins.get(i);
        // The lines between two members, as the blank line parting them, are new but between two members that both came
        // from somewhere
        char between = memberOrigin != null && i > 0 && memberOrigins.get(i - 1) != null ? ' ' : '+';
        for (int line = previous + 1; previous >= 0 && line < window[0]; line++) {
          diffLines.add(new DiffNode.DiffLine(between, dst.line(line), 0, line));
        }
        DiffSide memberSide = new DiffSide(dst.context, Set.of(member), window[0], window[1]);
        if (memberOrigin == null) {
          for (int line = window[0]; line <= window[1]; line++) {
            diffLines.add(new DiffNode.DiffLine('+', memberSide.line(line), 0, line));
          }
        } else {
          diffLines.addAll(SideMerger.mergedMovedLines(memberOrigin, memberSide, LineAnchors.mappingStores(memberOrigin.context, memberSide.context)));
        }
        previous = window[1];
      }
      int[] changedWindow = changedLines(dst);
      src = null;
      dst = new DiffSide(dst.context, dstChanges, changedWindow[0], changedWindow[1]);
      location = DiffLocation.at(members.get(0).getLocation());
    } else if (origin != null) {
      // The changes hold code moved from one place of the old revision, such as a body extracted to a new method, so
      // they read against the lines that code left there: what it keeps reads as unchanged, what it changes as edited
      int[] changedWindow = changedLines(dst);
      // A file added whole reads from the header of its type on, as it does read added (see ContextGroups#preambleEnd)
      if (ContextGroups.isWholeFile(dst.context, graph)) {
        int start = ContextGroups.preambleEnd(dst.context) + 1;
        while (start < changedWindow[1] && dst.line(start).isBlank()) {
          start++;
        }
        changedWindow[0] = Math.max(changedWindow[0], start);
      }
      src = origin;
      dst = new DiffSide(dst.context, dstChanges, changedWindow[0], changedWindow[1]);
      diffLines = SideMerger.mergedMovedLines(src, dst, LineAnchors.mappingStores(src.context, dst.context));
      location = DiffLocation.at(MergeGroup.sortNodes(dstChanges).get(0).getLocation());
    } else if (contexts.locationContext()) {
      // The context only says where these changes live, so nothing of it is printed but them
      printsContext = false;
      diffLines = new ArrayList<>();
      // A changed line holding code the other revision holds too, as a field whose initializer moves away, is printed
      // with the lines holding that code there, or it would read as removed (added) whole
      boolean bothChanged = !srcChanges.isEmpty() && !dstChanges.isEmpty();
      List<MappingStore> mappingStores = bothChanged ? LineAnchors.mappingStores(srcContext, dstContext) : List.of();
      if (src != null) {
        boolean wholeFile = ContextGroups.isWholeFile(srcContext, graph);
        diffLines.addAll(src.changeLines(wholeFile ? ContextGroups.unrepresentedLines(srcContext) : Set.of(), wholeFile ? ContextGroups.preambleEnd(srcContext) : 0,
                bothChanged ? partnerLines(dst, src, mappingStores, graph) : Set.of()));
      }
      if (dst != null) {
        boolean wholeFile = ContextGroups.isWholeFile(dstContext, graph);
        diffLines.addAll(dst.changeLines(wholeFile ? ContextGroups.unrepresentedLines(dstContext) : Set.of(), wholeFile ? ContextGroups.preambleEnd(dstContext) : 0,
                bothChanged ? partnerLines(src, dst, mappingStores, graph) : Set.of()));
      }

      Set<Node> located = srcChanges.isEmpty() ? dstChanges : srcChanges;
      // A part of a change read apart (see Node#piece) is located at the member it is, as a method of a new class
      Node first = located.isEmpty() ? null : MergeGroup.sortNodes(located).get(0);
      location = first == null ? DiffLocation.NONE
              : DiffLocation.at(first.getWhole() != null ? first.getInclusiveLocation() : first.getLocation());
    } else if (src != null && dst != null) {
      diffLines = SideMerger.mergedLines(src, dst, LineAnchors.mappingStores(srcContext, dstContext), graph);
      location = DiffLocation.of(srcContext.getInclusiveLocation(), dstContext.getInclusiveLocation());
      controlled = dst;
      counterpart = src;
    } else {
      // One revision alone holds this context, so there is no counterpart to merge it against:
      // it is printed whole, and what its changes cover carries the marker
      DiffSide side = src != null ? src : dst;
      side.tagChanges(null, List.of(), Set.of());
      diffLines = side.taggedLines();
      location = DiffLocation.at(side.context.getInclusiveLocation());
      controlled = side;
    }

    diffLines = SideMerger.collapseHidden(diffLines);
    if (diffLines.stream().noneMatch(diffLine -> diffLine.prefix() != ' ')) {
      return null;
    }

    DiffNode diffNode = DiffNode.of(srcContext == null ? null : srcContext.getPath(),
            dstContext == null ? null : dstContext.getPath(),
            src == null ? List.of() : src.changes,
            dst == null ? List.of() : dst.changes,
            location, diffLines, length);

    // A location context printed around its changes, as a header or the code around a change updated in place,
    // shows the lines of its window; one printing nothing of itself but the changes shows no other code within it
    List<ShownLines> shownLines = new ArrayList<>();
    // The lines of other blocks read as ... are not shown by this one: the statement of another block it relies on prints
    // as a dependency (see UsedParts#reliedStatements)
    for (DiffSide side : Arrays.asList(src, dst)) {
      if (side != null && side.block) {
        side.changed.stream().filter(line -> SideMerger.isOutOfBlock(side, line)).forEach(side.hidden::add);
      }
    }
    if (printsContext) {
      if (src != null) {
        shownLines.add(new ShownLines(src.context.getSrcDst(), src.context.getPath(), src.top, src.bottom, Set.copyOf(src.hidden)));
      }
      if (dst != null) {
        shownLines.add(new ShownLines(dst.context.getSrcDst(), dst.context.getPath(), dst.top, dst.bottom, Set.copyOf(dst.hidden)));
      }
    }

    return new DiffBlock(diffNode, shownLines,
            controlled == null ? List.of() : List.of(new Control(controlled.context, controlled.top, controlled.bottom)),
            counterpart == null ? List.of() : List.of(new Control(counterpart.context, counterpart.top, counterpart.bottom)));
  }

  private static boolean isHeader(Node context, Set<Node> changes) {
    return !MergeGroup.declarationHeader(context).isEmpty() && changes.stream()
            .allMatch(change -> MergeGroup.headerChild(change.getTree(), context) != null);
  }

  // The first line of the header that its changes or the changes of the other revision are on, unless the declaration
  // itself starts before
  private static int headerTop(Node context, Set<Node> changes, Node otherContext, Set<Node> otherChanges,
                               List<MappingStore> mappingStores) {
    String content = context.getFileContent();
    List<Tree> header = MergeGroup.declarationHeader(context);
    int top = ShownLines.declarationStartLine(context);
    for (Node change : changes) {
      Tree child = MergeGroup.headerChild(change.getTree(), context);
      top = Math.min(top, TreeUtilFunctions.getLineRange(child, content).startLine());
    }
    for (Node otherChange : otherChanges) {
      Tree otherChild = MergeGroup.headerChild(otherChange.getTree(), otherContext);
      for (MappingStore mappingStore : mappingStores) {
        Tree counterpart = context.isSrc() ? mappingStore.getSrcForDst(otherChild) : mappingStore.getDstForSrc(otherChild);
        if (counterpart != null && header.stream().anyMatch(child -> child == counterpart)) {
          top = Math.min(top, TreeUtilFunctions.getLineRange(counterpart, content).startLine());
          break;
        }
      }
    }
    return top;
  }

  // The last line of the header, where the body of the type or of the method opens, as RM gives the body, or where a
  // method without a body ends
  static int headerBottom(Node context) {
    String content = context.getFileContent();
    List<Tree> header = MergeGroup.declarationHeader(context);
    Integer bodyStart = ElementBlocks.bodyStart(context);
    if (context.getRM().declaredOperation() != null) {
      return bodyStart != null ? FileLines.lineAt(content, bodyStart) : TreeUtilFunctions.getLineRange(context.getTree(), content).endLine();
    }
    return TreeUtilFunctions.getLineRange(header.get(header.size() - 1), content).endLine();
  }

  static int[] changedLines(DiffSide side) {
    int top = Integer.MAX_VALUE, bottom = Integer.MIN_VALUE;
    for (Node change : side.changes) {
      TreeUtilFunctions.LineRange lineRange = TreeUtilFunctions.getLineRange(change.getTree(), change.getFileContent());
      top = Math.min(top, lineRange.startLine());
      bottom = Math.max(bottom, lineRange.endLine());
    }
    return new int[]{top, bottom};
  }

  // The lines of the other revision holding the code that shares its lines with the changes of one revision only,
  // unless that code is spread there over more lines than here
  @Nullable
  private static int[] partnerWindow(DiffContexts contexts) {
    if (contexts.srcContext() == null || contexts.dstContext() == null
            || contexts.srcChanges().isEmpty() == contexts.dstChanges().isEmpty()) {
      return null;
    }

    boolean srcChanged = !contexts.srcChanges().isEmpty();
    Node context = srcChanged ? contexts.srcContext() : contexts.dstContext();
    Set<Node> changes = srcChanged ? contexts.srcChanges() : contexts.dstChanges();
    DiffSide side = new DiffSide(context, changes);
    int[] lines = changedLines(side);

    List<MappingStore> mappingStores = LineAnchors.mappingStores(contexts.srcContext(), contexts.dstContext());
    Node partnerContext = srcChanged ? contexts.dstContext() : contexts.srcContext();
    List<Integer> partnerLines = new ArrayList<>();
    collectPartnerLines(context.getTree(), side, changes, lines, mappingStores, partnerContext, partnerLines);
    if (partnerLines.isEmpty() || Collections.max(partnerLines) - Collections.min(partnerLines) > lines[1] - lines[0]) {
      return null;
    }

    return new int[]{Collections.min(partnerLines), Collections.max(partnerLines)};
  }

  // Whether the code each change shares its lines with lies on the lines of the other change, as when a change is updated
  // in place, and not elsewhere, as a field declaration whose initializer moves away
  private static boolean sharesLinesWithin(DiffSide src, DiffSide dst, Node srcContext, Node dstContext, Graph<Node, Edge> graph) {
    List<MappingStore> mappingStores = LineAnchors.mappingStores(srcContext, dstContext);
    int[] srcLines = changedLines(src);
    int[] dstLines = changedLines(dst);
    return partnerLines(src, dst, mappingStores, graph).stream().allMatch(line -> dstLines[0] <= line && line <= dstLines[1])
            && partnerLines(dst, src, mappingStores, graph).stream().allMatch(line -> srcLines[0] <= line && line <= srcLines[1]);
  }

  // The lines of the partner holding the code the changes of the changed side share their lines with, but the ones
  // holding changes, which their own diffs print
  private static Set<Integer> partnerLines(DiffSide changed, DiffSide partner, List<MappingStore> mappingStores, Graph<Node, Edge> graph) {
    Set<Node> changes = new HashSet<>(changed.changes);
    List<Integer> partnerLines = new ArrayList<>();
    for (Node change : changed.changes) {
      TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(change.getTree(), change.getFileContent());
      collectPartnerLines(changed.context.getTree(), changed, changes, new int[]{range.startLine(), range.endLine()}, mappingStores,
              partner.context, partnerLines);
    }

    Set<Integer> lines = new HashSet<>(partnerLines);
    for (Node node : graph.vertexSet()) {
      if (node.isBase() && Diffs.sameFile(node, partner.context)) {
        TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(node.getTree(), node.getFileContent());
        lines.removeIf(line -> range.startLine() <= line && line <= range.endLine());
      }
    }
    return lines;
  }

  private static void collectPartnerLines(Tree tree, DiffSide side, Set<Node> changes, int[] lines, List<MappingStore> mappingStores,
                                          Node partnerContext, List<Integer> partnerLines) {
    TreeUtilFunctions.LineRange lineRange = TreeUtilFunctions.getLineRange(tree, side.context.getFileContent());
    if (lineRange.endLine() < lines[0] || lines[1] < lineRange.startLine()
            || changes.stream().anyMatch(change -> change.getTree() == tree || tree.getParents().contains(change.getTree()))) {
      return;
    }

    if (tree.getChildren().isEmpty()) {
      for (MappingStore mappingStore : mappingStores) {
        Tree counterpart = side.context.isSrc() ? mappingStore.getDstForSrc(tree) : mappingStore.getSrcForDst(tree);
        if (counterpart != null && counterpart.getParents().contains(partnerContext.getTree())) {
          partnerLines.add(TreeUtilFunctions.getLineRange(counterpart, partnerContext.getFileContent()).startLine());
          break;
        }
      }
      return;
    }

    for (Tree child : tree.getChildren()) {
      collectPartnerLines(child, side, changes, lines, mappingStores, partnerContext, partnerLines);
    }
  }

  static DiffContexts resolveContexts(Map<Node, Set<Node>> contextGroup, Graph<Node, Edge> graph) {
    Node srcContext = null;
    Node dstContext = null;
    Set<Node> srcChanges = Set.of();
    Set<Node> dstChanges = Set.of();
    for (Map.Entry<Node, Set<Node>> context : contextGroup.entrySet()) {
      if (context.getKey().isSrc()) {
        srcContext = context.getKey();
        srcChanges = context.getValue();
      } else {
        dstContext = context.getKey();
        dstChanges = context.getValue();
      }
    }

    if (srcContext != null && dstContext == null) {
      List<Node> mappingTargets = srcContext.getMappingTargets(graph);
      if (!mappingTargets.isEmpty()) {
        dstContext = mappingTargets.get(0);
      }
    }
    if (srcContext == null && dstContext != null) {
      List<Node> mappingSources = dstContext.getMappingSources(graph);
      if (!mappingSources.isEmpty()) {
        srcContext = mappingSources.get(0);
      }
    }

    boolean locationContext = false;
    if ((srcContext != null && srcContext.getNodeType().equals(NodeType.LOCATION_CONTEXT))
            || (dstContext != null && dstContext.getNodeType().equals(NodeType.LOCATION_CONTEXT))) {
      locationContext = true;
    }

    return new DiffContexts(srcContext, dstContext, srcChanges, dstChanges, locationContext);
  }

  // Where the first changes of each revision live, which reads "<before> -> <after>" when the code is elsewhere in the
  // new revision, as a field pulled up to a superclass
  private static DiffLocation changesLocation(Set<Node> srcChanges, Set<Node> dstChanges) {
    CodeLocation srcLocation = srcChanges.isEmpty() ? CodeLocation.NONE : MergeGroup.sortNodes(srcChanges).get(0).getLocation();
    CodeLocation dstLocation = dstChanges.isEmpty() ? CodeLocation.NONE : MergeGroup.sortNodes(dstChanges).get(0).getLocation();
    return DiffLocation.of(srcLocation, dstLocation);
  }

  record DiffContexts(Node srcContext, Node dstContext, Set<Node> srcChanges, Set<Node> dstChanges,
                              boolean locationContext) {
  }
}
