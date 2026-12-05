package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import javax.annotation.Nullable;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

/**
 * The trees of the code of the revisions at the locations RM gives, as the declaration a location is the code of.
 */
final class CodeTrees {
  private final ContentsContexts contentsContexts;

  CodeTrees(ContentsContexts contentsContexts) {
    this.contentsContexts = contentsContexts;
  }

  @Nullable
  Tree declarationTree(SrcDst srcDst, LocationInfo location) {
    // A file the model holds without its code, as one only its declarations are read from, declares no tree
    if (!(srcDst.equals(SrcDst.SRC) ? contentsContexts.getSrcContexts() : contentsContexts.getDstContexts()).containsKey(location.getFilePath())) {
      return null;
    }
    Tree root = contentsContexts.getRoot(srcDst, location.getFilePath());
    return TreeUtilFunctions.findByLocationInfo(root, location, new Constants(location.getFilePath()));
  }

  @Nullable
  static Tree sameRangeChild(Tree tree) {
    return tree.getChildren().stream().filter(child -> child.getPos() == tree.getPos() && child.getEndPos() == tree.getEndPos())
            .findFirst().orElse(null);
  }

  // The innermost tree holding all the trees, which lie in one file
  @Nullable
  static Tree innermostHolding(List<Tree> trees) {
    Tree holding = trees.get(0);
    while (holding != null) {
      Tree candidate = holding;
      if (trees.stream().allMatch(tree -> candidate.getPos() <= tree.getPos() && tree.getEndPos() <= candidate.getEndPos())) {
        return holding;
      }
      holding = holding.getParent();
    }
    return null;
  }
}
