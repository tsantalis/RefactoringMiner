package org.refactoringminer.astDiff.matchers.wrappers;

import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.QualifiedNameAlignment;
import org.refactoringminer.astDiff.models.DeferredFlattenings;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.matchers.TreeMatcher;

import java.util.List;

/* Created by pourya on 2024-05-22*/
public class PackageDeclarationMatcher implements TreeMatcher {
    private final Constants LANG1;
    private final Constants LANG2;
    private final DeferredFlattenings deferredFlattenings;
    public PackageDeclarationMatcher(Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
        this.deferredFlattenings = deferredFlattenings;
    }
    @Override
    public void match(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore) {
        Tree srcPackageDeclaration = findPackageDeclaration(srcTree, LANG1);
        Tree dstPackageDeclaration = findPackageDeclaration(dstTree, LANG2);
        if (srcPackageDeclaration != null && dstPackageDeclaration != null) {
            mappingStore.addMappingRecursively(srcPackageDeclaration,dstPackageDeclaration);
            mapNamesOfPackageWithRemovedOrAddedNames(srcPackageDeclaration, dstPackageDeclaration, mappingStore);
            if(Constants.isCrossLanguage(LANG1, LANG2)) {
                JavaToKotlinMigration.handlePackageDeclarationMapping(mappingStore, srcPackageDeclaration, dstPackageDeclaration, LANG1, LANG2, deferredFlattenings);
            }
        }
    }

    private Tree findPackageDeclaration(Tree inputTree, Constants LANG) {
        String searchingType = LANG.PACKAGE_DECLARATION;
        if (!inputTree.getChildren().isEmpty()) {
            List<Tree> children = inputTree.getChildren();
            for(Tree child: children) {
                if (child.getType().name.equals(searchingType))
                    return child;
            }
        }
        return null;
    }

    //the names of a Kotlin package with a name removed or added are mapped in label order, like the ones of the imports, as the recursive mapping maps
    //only the children of equally many, i.e., com.squareup.leakcanary -> leakcanary, or baserecyclerviewadapterhelper.activity -> baserecyclerviewadapterhelper.activity.home
    private void mapNamesOfPackageWithRemovedOrAddedNames(Tree srcPackageDeclaration, Tree dstPackageDeclaration, ExtendedMultiMappingStore mappingStore) {
        if (srcPackageDeclaration.getChildren().size() != dstPackageDeclaration.getChildren().size())
            return;
        for (int i = 0; i < srcPackageDeclaration.getChildren().size(); i++) {
            Tree src = srcPackageDeclaration.getChild(i);
            Tree dst = dstPackageDeclaration.getChild(i);
            if (src.getType().equals(dst.getType()) && !src.isLeaf() && !dst.isLeaf() && src.getChildren().size() != dst.getChildren().size())
                QualifiedNameAlignment.mapNamesInLabelOrder(mappingStore, src.getChildren(), dst.getChildren());
        }
    }
}
