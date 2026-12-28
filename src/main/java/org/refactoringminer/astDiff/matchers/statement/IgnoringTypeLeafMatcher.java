package org.refactoringminer.astDiff.matchers.statement;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;
import org.refactoringminer.astDiff.utils.Constants;

import java.util.Map;

//two declarations, whose types are already matched, i.e., the members of their object types by their names,
//so that a member is not matched again with a similar member having another name
public class IgnoringTypeLeafMatcher extends LeafMatcher {
    private final Tree srcType;
    private final Tree dstType;

    public IgnoringTypeLeafMatcher(Constants LANG1, Constants LANG2, Tree srcType, Tree dstType) {
        super(LANG1, LANG2);
        this.srcType = srcType;
        this.dstType = dstType;
    }

    @Override
    public Pair<Tree,Tree> pruneTrees(Tree src, Tree dst, Map<Tree,Tree> srcCopy, Map<Tree,Tree> dstCopy) {
        Pair<Tree,Tree> pruned = super.pruneTrees(src, dst, srcCopy, dstCopy);
        removeCopy(srcType, srcCopy);
        removeCopy(dstType, dstCopy);
        return pruned;
    }

    private static void removeCopy(Tree type, Map<Tree,Tree> copies) {
        for (Map.Entry<Tree,Tree> entry : copies.entrySet()) {
            Tree copy = entry.getKey();
            if (entry.getValue() == type && copy.getParent() != null) {
                copy.getParent().getChildren().remove(copy);
                return;
            }
        }
    }
}
