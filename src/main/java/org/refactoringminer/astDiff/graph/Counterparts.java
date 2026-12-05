package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import javax.annotation.Nullable;
import org.refactoringminer.astDiff.models.ASTDiff;

/**
 * The code of the other revision the AST diffs map code to, as the counterpart of a tree, the declaration a declaration is
 * mapped to, and whether a change moves its code as it is. The mappings of a diff may reach trees of other files, whose
 * content is not the one of its other path, so a counterpart is one within the file the diff pairs with.
 */
final class Counterparts {

  Counterparts() {
  }

  void addDiff(ASTDiff diff) {
    diffs.add(diff);
  }

  Set<ASTDiff> diffs() {
    return diffs;
  }

  private final Set<ASTDiff> diffs = new HashSet<>();

  // The mono mappings of each diff, which the store of a diff builds anew on each request
  private final Map<ASTDiff, MappingStore> monoMappings = new IdentityHashMap<>();

  MappingStore monoMappings(ASTDiff diff) {
    return monoMappings.computeIfAbsent(diff, key -> key.getAllMappings().getMonoMappingStore());
  }

  // The tree of the other revision the AST diff of the change's file maps the tree to, within the file it pairs with
  @Nullable
  Counterpart counterpart(Node change, Tree tree) {
    boolean src = change.isSrc();
    for (ASTDiff diff : diffs) {
      if (!(src ? diff.getSrcPath() : diff.getDstPath()).equals(change.getPath())) {
        continue;
      }
      MappingStore mappingStore = monoMappings(diff);
      Tree counterpart = src ? mappingStore.getDstForSrc(tree) : mappingStore.getSrcForDst(tree);
      Tree counterpartRoot = src ? diff.dst.getRoot() : diff.src.getRoot();
      if (counterpart == null || (counterpart != counterpartRoot && !counterpart.getParents().contains(counterpartRoot))) {
        continue;
      }
      return new Counterpart(src ? diff.getDstPath() : diff.getSrcPath(), counterpart);
    }
    return null;
  }

  record Counterpart(String path, Tree tree) {
  }

  // Whether an AST diff of the file maps the tree to code of the file it pairs with
  boolean isMapped(SrcDst srcDst, String path, Tree tree) {
    boolean src = srcDst.equals(SrcDst.SRC);
    for (ASTDiff diff : diffs) {
      if (!(src ? diff.getSrcPath() : diff.getDstPath()).equals(path)) {
        continue;
      }
      MappingStore mappingStore = monoMappings(diff);
      Tree counterpart = src ? mappingStore.getDstForSrc(tree) : mappingStore.getSrcForDst(tree);
      Tree counterpartRoot = src ? diff.dst.getRoot() : diff.src.getRoot();
      if (counterpart != null && (counterpart == counterpartRoot || counterpart.getParents().contains(counterpartRoot))) {
        return true;
      }
    }
    return false;
  }

  // The declaration of the other revision the declaration is mapped to, with the path of its file
  @Nullable
  Pair<String, Tree> counterpartDeclaration(SrcDst srcDst, String path, Tree declaration) {
    boolean src = srcDst.equals(SrcDst.SRC);
    for (ASTDiff diff : diffs) {
      if (!(src ? diff.getSrcPath() : diff.getDstPath()).equals(path)) {
        continue;
      }

      MappingStore mappingStore = monoMappings(diff);
      Tree counterpart = src ? mappingStore.getDstForSrc(declaration) : mappingStore.getSrcForDst(declaration);
      // The mappings of a diff may reach trees of other files, whose content is not the one of its other path
      Tree counterpartRoot = src ? diff.dst.getRoot() : diff.src.getRoot();
      if (counterpart == null || (counterpart != counterpartRoot && !counterpart.getParents().contains(counterpartRoot))) {
        continue;
      }
      return new Pair<>(src ? diff.getDstPath() : diff.getSrcPath(), counterpart);
    }
    return null;
  }

  // Whether the change moves its code to the other revision as it is
  boolean movesAsIs(Node change) {
    List<Node> moves = new ArrayList<>(List.of(change));
    if (change.getSubs() != null) {
      moves.addAll(change.getSubs());
    }
    if (moves.stream().anyMatch(move -> !move.getNodeType().equals(NodeType.SRC_MOVE) && !move.getNodeType().equals(NodeType.DST_MOVE))) {
      return false;
    }

    boolean src = change.isSrc();
    for (ASTDiff diff : diffs) {
      if (!(src ? diff.getSrcPath() : diff.getDstPath()).equals(change.getPath())) {
        continue;
      }
      MappingStore mappingStore = monoMappings(diff);
      Tree counterpart = src ? mappingStore.getDstForSrc(change.getTree()) : mappingStore.getSrcForDst(change.getTree());
      if (counterpart != null) {
        return change.getTree().isIsomorphicTo(counterpart);
      }
    }
    return false;
  }

  // Whether one of the changes, or of the code they hold, moves the whole declaration of the operation as it is
  boolean movesDeclarationAsIs(UMLOperation operation, List<Node> changes) {
    LocationInfo location = operation.getLocationInfo();
    for (Node change : changes) {
      List<Node> candidates = new ArrayList<>(List.of(change));
      if (change.getSubs() != null) {
        candidates.addAll(change.getSubs());
      }
      for (Node candidate : candidates) {
        if (candidate.getTree().getPos() <= location.getStartOffset() && location.getEndOffset() <= candidate.getTree().getEndPos()
                && movesAsIs(candidate)) {
          return true;
        }
      }
    }
    return false;
  }

  // Whether the AST diff of the file of the change maps the tree to code of the other revision as it is
  boolean holdsAsBefore(Node change, @Nullable Tree tree) {
    if (tree == null) {
      return false;
    }
    Counterpart counterpart = counterpart(change, tree);
    return counterpart != null && tree.isIsomorphicTo(counterpart.tree());
  }

  // The code of the new revision a change of the old revision lies in: the innermost code holding it that the mappings
  // give a counterpart of, which lies in the file of the new revision at the path; none when that counterpart lies
  // elsewhere, as for code moved to another file
  @Nullable
  Tree newCodeHolding(Node oldChange, String path) {
    for (Tree tree = oldChange.getTree(); tree != null; tree = tree.getParent()) {
      Counterpart counterpart = counterpart(oldChange, tree);
      if (counterpart != null) {
        return counterpart.path().equals(path) ? counterpart.tree() : null;
      }
    }
    return null;
  }
}
