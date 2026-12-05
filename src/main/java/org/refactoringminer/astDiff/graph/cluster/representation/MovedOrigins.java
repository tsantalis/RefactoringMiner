package org.refactoringminer.astDiff.graph.cluster.representation;

import gr.uom.java.xmi.LocationInfo;
import com.github.gumtreediff.tree.Tree;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import gr.uom.java.xmi.UMLOperation;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import javax.annotation.Nullable;
import java.util.*;

// The lines of the old revision that code arriving in the new one came from, which it reads against
final class MovedOrigins {
  // Whether the changes are several members arriving together, as the methods a pull-up moves: each declares a method or
  // a type, as RM gives them
  static boolean arrivingMembers(Set<Node> changes) {
    return changes.size() > 1 && changes.stream().allMatch(change -> change.getRM().declaredOperation() != null
            || change.getRM().declaredClass() != null);
  }

  // The origin of each of the members arriving together, in the order they now stand (see MergeGroup#sortNodes): the
  // lines of the member each came from (see movedOrigin), none for a member coming from none, or none at all when no
  // member came from one. Read against one origin, members arriving in another order than they left (the encoder setter
  // and getter es_107224 pulls up above tagsSchema, which they followed in HighlightBuilder) could not be aligned with
  // the lines they left, as a diff reads both sides in one order, and new members beside moved ones (the nested classes
  // netty_14076 adds next to the asReadOnly override) were read against lines they took a few names from
  @Nullable
  static List<DiffSide> memberOrigins(Set<Node> changes, Graph<Node, Edge> graph) {
    List<DiffSide> origins = new ArrayList<>();
    for (Node member : MergeGroup.sortNodes(changes)) {
      origins.add(orderedOrigin(Set.of(member), graph));
    }
    return origins.stream().allMatch(Objects::isNull) ? null : origins;
  }

  // The origin of the changes (see movedOrigin) when the code they take keeps there the order it has here: a diff reads
  // both sides in one order, so code taken in another order, as the slice and the duplicate override the nested
  // ReadOnlySlicedByteBuf of netty_14076 holds in the reverse of the order they had, would read as removed amid the code
  // it arrived in rather than against its new place
  @Nullable
  static DiffSide orderedOrigin(Set<Node> changes, Graph<Node, Edge> graph) {
    DiffSide origin = movedOrigin(changes, graph);
    if (origin == null) {
      return null;
    }
    Node context = changes.iterator().next();
    Node dstContext = Context.get(graph, context).stream()
            .filter(holder -> changes.stream().allMatch(change -> change.isDescendantOf(holder))).findFirst().orElse(context);
    int[] window = DiffBuilder.changedLines(new DiffSide(dstContext, changes));
    List<int[]> anchors = LineAnchors.buildAnchors(origin, new DiffSide(dstContext, changes, window[0], window[1]),
            LineAnchors.mappingStores(origin.context, dstContext));
    for (int i = 1; i < anchors.size(); i++) {
      if (anchors.get(i)[1] < anchors.get(i - 1)[1]) {
        return null;
      }
    }
    return origin;
  }

  // The lines of the old revision that the code of the changes came from, when that code is all of the lines it spans
  // in one file there: nothing it is printed against there stays there
  @Nullable
  private static DiffSide movedOrigin(Set<Node> changes, Graph<Node, Edge> graph) {
    List<Node> origins = new ArrayList<>();
    for (Node change : changes) {
      for (Node counterpart : change.getMappingSources(graph)) {
        if (!origins.contains(counterpart)) {
          origins.add(counterpart);
        }
      }
    }
    if (origins.isEmpty() || origins.stream().anyMatch(counterpart -> !counterpart.getPath().equals(origins.get(0).getPath()))) {
      return null;
    }

    String content = origins.get(0).getFileContent();
    String[] lines = FileLines.lines(content);
    boolean[] covered = new boolean[lines.length + 1];
    int top = Integer.MAX_VALUE, bottom = Integer.MIN_VALUE;
    for (Node counterpart : origins) {
      TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(counterpart.getTree(), content);
      top = Math.min(top, range.startLine());
      bottom = Math.max(bottom, range.endLine());
      for (int line = range.startLine(); line <= range.endLine(); line++) {
        covered[line] = true;
      }
    }
    for (int line = top; line <= bottom; line++) {
      if (!covered[line] && !lines[line - 1].isBlank()) {
        return null;
      }
    }

    // Code of those lines going elsewhere, as when a body is split among several methods, is not printed against these
    // changes, nor a line all of whose code is removed outside the members bringing code here, as a method between two
    // moved ones that goes nowhere: each other line of code there brings some of its code here, or is an edit the move
    // makes on the way within a member it takes code from (see removedOnTheWay). Code staying
    // in the member it left is no code going elsewhere: a body moved into a new overload leaves a delegation to it in its
    // place, and an argument the old body passed (`Settings.EMPTY` of the TestNode(String) es_109236 moves into
    // TestNode(String, Settings), now passed by `this(nodeName, Settings.EMPTY)`) is what the move edits on the way, read
    // as removed here, where the new body takes the parameter in its place. Apart, the new member read as added whole
    // and its old body as removed whole, about 60 lines each, and a reviewer had to compare them line by line to find the
    // one argument that changed
    Tree leftMember = leftMember(origins);
    boolean[] holdsCode = new boolean[lines.length + 1];
    boolean[] brings = new boolean[lines.length + 1];
    boolean[] stays = new boolean[lines.length + 1];
    Set<Tree> arrivedLeaves = Collections.newSetFromMap(new IdentityHashMap<>());
    Set<UMLOperation> arrivingMembers = new HashSet<>();
    Map<Integer, Set<UMLOperation>> removedMembers = new HashMap<>();
    for (Node counterpart : origins) {
      List<Tree> trees = new ArrayList<>(counterpart.getTree().getDescendants());
      trees.add(counterpart.getTree());
      for (Tree leaf : trees) {
        if (!leaf.getChildren().isEmpty()) {
          continue;
        }

        boolean arrived = false;
        boolean stayed = false;
        for (ASTDiff diff : counterpart.getDiffs()) {
          Tree leafCounterpart = diff.getAllMappings().getMonoMappingStore().getDstForSrc(leaf);
          if (leafCounterpart == null) {
            continue;
          }
          if (changes.stream().noneMatch(change -> change.getTree() == leafCounterpart || leafCounterpart.getParents().contains(change.getTree()))) {
            Tree memberCounterpart = leftMember == null ? null : diff.getAllMappings().getMonoMappingStore().getDstForSrc(leftMember);
            if (memberCounterpart == null || !leafCounterpart.getParents().contains(memberCounterpart)) {
              return null;
            }
            stayed = true;
            continue;
          }
          arrived = true;
          arrivedLeaves.add(leaf);
        }

        TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(leaf, content);
        UMLOperation member = counterpart.part(leaf).getRM().operation();
        if (arrived && member != null) {
          arrivingMembers.add(member);
        }
        for (int line = range.startLine(); line <= range.endLine(); line++) {
          holdsCode[line] = true;
          brings[line] |= arrived;
          stays[line] |= stayed && !arrived;
          if (!arrived && !stayed) {
            removedMembers.computeIfAbsent(line, l -> new HashSet<>()).add(member);
          }
        }
      }
    }
    // The code around what arrives, which stays or goes elsewhere, as the header and the end of a try the moved call
    // leaves, is not printed against the changes either: its own diff shows it removed. The lines kept end with the
    // trees holding arriving code that start within them, as the call closing on lines of no code of their own
    while (top <= bottom && !brings[top]) {
      top++;
    }
    if (top > bottom) {
      return null;
    }
    int arrivingBottom = Integer.MIN_VALUE;
    for (Node counterpart : origins) {
      List<Tree> trees = new ArrayList<>(counterpart.getTree().getDescendants());
      trees.add(counterpart.getTree());
      for (Tree tree : trees) {
        TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(tree, content);
        if (range.startLine() >= top && range.endLine() > arrivingBottom
                && (tree.getChildren().isEmpty() ? arrivedLeaves.contains(tree) : tree.getDescendants().stream().anyMatch(arrivedLeaves::contains))) {
          arrivingBottom = range.endLine();
        }
      }
    }
    bottom = Math.min(bottom, arrivingBottom);
    for (int line = top; line <= bottom; line++) {
      if (holdsCode[line] && !brings[line] && !stays[line]
              && !arrivingMembers.containsAll(removedMembers.getOrDefault(line, Set.of()))) {
        return null;
      }
    }

    // The lines of a member bringing code here above its first line bringing some and below its last, which the move
    // removes on the way, read with it: the edit starts and ends there, as the old doc comment of the encoder setter
    // es_107224 rewrites, or the try stashing the enrich origin around the call es_120617 extracts into the
    // sendChildRequest hook, whose dropping is the fix
    for (int line = top - 1; line > 0 && removedOnTheWay(line, covered, lines, holdsCode, brings, stays, arrivingMembers, removedMembers); line--) {
      top = line;
    }
    for (int line = bottom + 1; line < covered.length && removedOnTheWay(line, covered, lines, holdsCode, brings, stays, arrivingMembers, removedMembers); line++) {
      bottom = line;
    }
    // A blank line the window reached past is no edit
    while (top < bottom && lines[top - 1].isBlank()) {
      top++;
    }
    while (bottom > top && lines[bottom - 1].isBlank()) {
      bottom--;
    }

    int originTop = top, originBottom = bottom;
    Optional<Node> holder = Context.get(graph, origins.get(0)).stream()
            .filter(context -> origins.stream().allMatch(counterpart -> counterpart.isDescendantOf(context))).findFirst();
    return holder.map(context -> new DiffSide(context, Set.of(), originTop, originBottom)).orElse(null);
  }

  // Whether the line, within the lines of the origin trees, is one the move removes on the way: it lies in a member
  // bringing code here, and the code it holds goes nowhere, nor stays where it was
  private static boolean removedOnTheWay(int line, boolean[] covered, String[] lines, boolean[] holdsCode, boolean[] brings,
                                         boolean[] stays, Set<UMLOperation> arrivingMembers, Map<Integer, Set<UMLOperation>> removedMembers) {
    if (!covered[line] && !lines[line - 1].isBlank() || stays[line] || brings[line]) {
      return false;
    }
    boolean inArrivingMember = arrivingMembers.stream().anyMatch(member -> member.getLocationInfo().getStartLine() <= line
            && line <= member.getLocationInfo().getEndLine());
    return inArrivingMember && (!holdsCode[line] || arrivingMembers.containsAll(removedMembers.getOrDefault(line, Set.of())));
  }

  // The member the moved code left: the innermost operation of the old revision holding all of it, as RM gives it
  @Nullable
  private static Tree leftMember(List<Node> origins) {
    UMLOperation operation = origins.get(0).getRM().operation();
    if (operation == null || origins.stream().anyMatch(origin -> origin.getRM().operation() != operation)) {
      return null;
    }
    LocationInfo location = operation.getLocationInfo();
    for (Tree tree = origins.get(0).getTree(); tree != null; tree = tree.getParent()) {
      if (tree.getPos() == location.getStartOffset() && tree.getEndPos() == location.getEndOffset()) {
        return tree;
      }
    }
    return null;
  }
}
