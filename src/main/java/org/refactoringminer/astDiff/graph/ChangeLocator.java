package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import org.refactoringminer.astDiff.graph.cluster.traverse.Util;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

/**
 * The changes of the graph at the code of a revision: the ones code reaches, the changes of a member or of a declaration,
 * of its counterpart when only the other revision changes it, and whether code holds changes.
 */
final class ChangeLocator {
  private final UMLModelDiff modelDiff;
  private final ContentsContexts contentsContexts;
  private final RMIndex rmIndex;
  private final Util util;
  private final CodeTrees codeTrees;
  private final Counterparts counterparts;

  ChangeLocator(UMLModelDiff modelDiff, ContentsContexts contentsContexts, RMIndex rmIndex, Util util,
          CodeTrees codeTrees, Counterparts counterparts) {
    this.modelDiff = modelDiff;
    this.contentsContexts = contentsContexts;
    this.rmIndex = rmIndex;
    this.util = util;
    this.codeTrees = codeTrees;
    this.counterparts = counterparts;
  }

  // The changes of the revision overlapping the code at the offsets of the file
  List<Node> changesAt(String path, SrcDst srcDst, int start, int end) {
    return util.findOverlappingNodes(path, srcDst, start, end, n -> !n.isContext() && !n.isExtension());
  }

  // The changes of the revision overlapping the code at the offsets of the file, lying in part within them
  List<Node> changesOverlapping(String path, SrcDst srcDst, int start, int end) {
    return util.findOverlappingNodes(path, srcDst, start, end, n -> !n.isContext() && !n.isExtension()
            && n.getTree().getPos() < end && start < n.getTree().getEndPos());
  }

  boolean overlapsChange(SrcDst srcDst, LocationInfo location) {
    return !findReachedChanges(location.getFilePath(), srcDst, location.getStartOffset(), location.getEndOffset()).isEmpty();
  }

  // Code reaches the changes it overlaps, not only the one enclosing it: an argument changed in an unchanged call
  // relies on the parameter it is passed to. The body of a lambda or an anonymous class within the code is not used by
  // it, so the changes inside such a body are not reached
  List<Node> findReachedChanges(String path, SrcDst srcDst, int startOffset, int endOffset) {
    return util.findOverlappingNodes(path, srcDst, startOffset, endOffset, n -> !n.isContext() && !n.isExtension()
            && n.getTree().getPos() < endOffset && startOffset < n.getTree().getEndPos()
            && !isInBodyWithin(srcDst, path, n.getTree(), startOffset, endOffset));
  }

  // Whether the tree is in the body of a lambda or an anonymous class, as RM gives them, within the code at the range
  private boolean isInBodyWithin(SrcDst srcDst, String path, Tree tree, int startOffset, int endOffset) {
    for (RMIndex.RunScope scope : rmIndex.runScopes(srcDst, path)) {
      if (scope.later() && scope.holdsBelow(tree.getPos(), tree.getEndPos())
              && (startOffset < scope.start() || scope.end() < endOffset)) {
        return true;
      }
    }
    return false;
  }

  // The changes of a member, in its code or, when only the other revision changes it, in the code of its counterpart;
  // none when they only move the member as it is, as a member reordered in its class, which changes nothing for its users
  List<Node> memberChanges(SrcDst srcDst, LocationInfo location) {
    List<Node> changes = changesOverlapping(location.getFilePath(), srcDst, location.getStartOffset(), location.getEndOffset());
    if (!changes.isEmpty()) {
      return changes.stream().allMatch(change -> change.getTree().getPos() <= location.getStartOffset()
              && location.getEndOffset() <= change.getTree().getEndPos() && counterparts.movesAsIs(change)) ? List.of() : changes;
    }
    // A member moving as it is has changes in this revision too
    Tree declaration = codeTrees.declarationTree(srcDst, location);
    return declaration == null ? List.of() : counterpartChanges(srcDst, location.getFilePath(), declaration);
  }

  List<Node> declarationChanges(UMLOperation operation, SrcDst srcDst) {
    LocationInfo location = operation.getLocationInfo();
    return changesOverlapping(location.getFilePath(), srcDst, location.getStartOffset(), location.getEndOffset());
  }

  // The changes of the declaration in the other revision, when only that revision changes it, as a field whose private
  // modifier is removed: the declaration is changed all the same
  List<Node> counterpartChanges(SrcDst srcDst, String path, Tree declaration) {
    Pair<String, Tree> counterpart = counterparts.counterpartDeclaration(srcDst, path, declaration);
    if (counterpart == null) {
      return List.of();
    }
    int start = counterpart.second.getPos();
    int end = counterpart.second.getEndPos();
    return changesOverlapping(counterpart.first, srcDst.other(), start, end);
  }

  // The changes of the member holding the change, in both revisions
  List<Node> memberChangesOf(Node change) {
    Node.Enclosing enclosing = change.getEnclosing();
    int start = enclosing.memberStart();
    int end = enclosing.memberEnd();
    List<Node> changes = new ArrayList<>(util.findOverlappingNodes(change.getPath(), change.getSrcDst(), start, end,
            node -> !node.isContext() && !node.isExtension() && start <= node.getTree().getPos() && node.getTree().getEndPos() <= end));
    Tree root = contentsContexts.getRoot(change.getSrcDst(), change.getPath());
    Tree member = root == null ? null : TreeUtilFunctions.getTreeBetweenPositions(root, start, end);
    if (member != null) {
      changes.addAll(counterpartChanges(change.getSrcDst(), change.getPath(), member));
    }
    return changes;
  }

  // Whether the declaration of the class holds changes of the revision
  boolean holdsChanges(SrcDst srcDst, UMLAbstractClass umlClass) {
    LocationInfo location = umlClass.getLocationInfo();
    return !changesAt(location.getFilePath(), srcDst, location.getStartOffset(), location.getEndOffset()).isEmpty();
  }

  // Whether the change lies in a class RM gives as removed, not moved, renamed or merged: what such code used tells
  // nothing of the revision without it (what still uses it does), so it brings no unchanged declaration
  boolean isInRemovedClass(Node change) {
    if (!change.isSrc()) {
      return false;
    }

    for (UMLClass removedClass : modelDiff.getRemovedClasses()) {
      LocationInfo location = removedClass.getLocationInfo();
      if (location.getFilePath().equals(change.getPath()) && location.getStartOffset() <= change.getTree().getPos()
              && change.getTree().getEndPos() <= location.getEndOffset()) {
        return true;
      }
    }
    return false;
  }

  // Whether the change is a comment RM gives, which no code relies on: a note added among the arguments of a call edits
  // no use of it
  boolean isComment(Node change) {
    Tree tree = change.getTree();
    return rmIndex.comments(change.getSrcDst(), change.getPath()).stream()
            .anyMatch(comment -> comment[0] <= tree.getPos() && tree.getEndPos() - 1 <= comment[1]);
  }
}
