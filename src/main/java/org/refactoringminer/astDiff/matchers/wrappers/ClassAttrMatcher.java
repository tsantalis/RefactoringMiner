package org.refactoringminer.astDiff.matchers.wrappers;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.diff.*;
import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.models.OptimizationData;
import org.refactoringminer.astDiff.utils.Constants;

import java.util.List;
import java.util.Optional;

/* Created by pourya on 2024-05-22*/
public class ClassAttrMatcher extends OptimizationAwareMatcher {
    private final UMLAbstractClassDiff classDiff;
    private final Constants LANG1;
    private final Constants LANG2;

    public ClassAttrMatcher(OptimizationData optimizationData, UMLAbstractClassDiff classDiff, Constants LANG1, Constants LANG2) {
        super(optimizationData);
        this.classDiff = classDiff;
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
    }
    @Override
    public void matchAndUpdateOptimizationStore(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore) {
        processClassAttributes(srcTree, dstTree, classDiff, mappingStore);
    }

    private void processClassAttributes(Tree srcTree, Tree dstTree, UMLAbstractClassDiff classDiff, ExtendedMultiMappingStore mappingStore) {
        List<Pair<UMLAttribute, UMLAttribute>> pairs = classDiff.getCommonAtrributes();
        for (org.apache.commons.lang3.tuple.Pair<UMLAttribute, UMLAttribute> pair : pairs) {
            FieldDeclarationMatcher fieldDeclarationMatcher = new FieldDeclarationMatcher(optimizationData, pair.getLeft(), pair.getRight(),
                    (pair.getLeft().getJavadoc() != null && pair.getRight().getJavadoc() != null) ?
                        Optional.of(new UMLJavadocDiff(pair.getLeft().getJavadoc(), pair.getRight().getJavadoc()))
                        //TODO: Replace the above line with the pair.getJavaDocDiff() or something along those lines
                        :
                        Optional.empty(),
                        new UMLCommentListDiff(pair.getLeft().getComments(), pair.getRight().getComments()), LANG1, LANG2); //Note: UMLJavaDocDiff throws exception if one side is null.
                    // So if one parameter is null, is better to handle it internally and allow the user to pass it
            fieldDeclarationMatcher.setDeclarationMappedAsStatement(declarationMappedAsStatement(classDiff, pair.getLeft(), pair.getRight()));
            fieldDeclarationMatcher.match(srcTree, dstTree, mappingStore);
            if (Constants.isCrossLanguage(LANG1, LANG2)) {
                JavaToKotlinMigration.alignFieldDeclaration(mappingStore, fieldDeclarationMatcher.getSrcFieldDeclaration(), fieldDeclarationMatcher.getDstFieldDeclaration(), LANG1, LANG2, optimizationData.getDeferredFlattenings());
            }
        }
        List<UMLAttributeDiff> attributeDiffList = classDiff.getAttributeDiffList();
        for (UMLAttributeDiff umlAttributeDiff : attributeDiffList) {
            new FieldDeclarationByAttrDiffMatcher(optimizationData, umlAttributeDiff, declarationMappedAsStatement(classDiff, umlAttributeDiff.getRemovedAttribute(), umlAttributeDiff.getAddedAttribute()), LANG1, LANG2).match(srcTree, dstTree, mappingStore);
        }
        List<UMLEnumConstantDiff> enumConstantDiffList = classDiff.getEnumConstantDiffList();
        for (UMLEnumConstantDiff enumConstantDiff : enumConstantDiffList) {
            processFieldDeclarationByEnumConstantDiff(srcTree,dstTree,enumConstantDiff,mappingStore);
        }
    }
    //the attribute declared by an assignment of a constructor, which is mapped to a statement of the other constructor, is not the field declaration of the other side,
    //i.e., this._txnId = event.txn_id || null; -> this.txnId = event.txn_id || null; and private txnId: string = null; (matrix-js-sdk 17dc1bda event.js),
    //while the attributes declared by mapped assignments on both sides are matched like before, i.e., self.x = x in the __init__ methods of Python
    static boolean declarationMappedAsStatement(UMLAbstractClassDiff classDiff, UMLAttribute attribute1, UMLAttribute attribute2) {
        return mappedAsStatement(classDiff, attribute1.getVariableDeclaration(), true) != mappedAsStatement(classDiff, attribute2.getVariableDeclaration(), false);
    }

    private static boolean mappedAsStatement(UMLAbstractClassDiff classDiff, VariableDeclaration declaration, boolean left) {
        if (declaration == null)
            return false;
        LocationInfo location = declaration.getLocationInfo();
        for (UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
            for (AbstractCodeMapping mapping : mapper.getMappings()) {
                AbstractCodeFragment fragment = left ? mapping.getFragment1() : mapping.getFragment2();
                LocationInfo fragmentLocation = fragment.getLocationInfo();
                if (fragmentLocation.getStartOffset() == location.getStartOffset() && fragmentLocation.getEndOffset() == location.getEndOffset() &&
                        fragmentLocation.getFilePath().equals(location.getFilePath()))
                    return true;
            }
        }
        return false;
    }

    private void processFieldDeclarationByEnumConstantDiff(Tree srcTree, Tree dstTree, UMLEnumConstantDiff umlEnumConstantDiff, ExtendedMultiMappingStore mappingStore) {
        new FieldDeclarationMatcher(optimizationData, umlEnumConstantDiff.getRemovedEnumConstant(), umlEnumConstantDiff.getAddedEnumConstant(), umlEnumConstantDiff.getJavadocDiff(), umlEnumConstantDiff.getCommentListDiff(), LANG1, LANG2).match(srcTree,dstTree,mappingStore);
        if(umlEnumConstantDiff.getAnonymousClassDiff().isPresent()) {
            UMLAnonymousClassDiff anonymousClassDiff = umlEnumConstantDiff.getAnonymousClassDiff().get();
            new AnonymousClassDiffMatcher(optimizationData, anonymousClassDiff, LANG1, LANG2).match(srcTree, dstTree, mappingStore);
        }
    }
}
