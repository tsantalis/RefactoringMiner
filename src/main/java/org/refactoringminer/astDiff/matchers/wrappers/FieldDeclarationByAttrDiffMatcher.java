package org.refactoringminer.astDiff.matchers.wrappers;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.diff.UMLAnonymousClassDiff;
import gr.uom.java.xmi.diff.UMLAttributeDiff;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.models.OptimizationData;
import org.refactoringminer.astDiff.utils.Constants;

/* Created by pourya on 2024-05-22*/
public class FieldDeclarationByAttrDiffMatcher extends OptimizationAwareMatcher {
    private final UMLAttributeDiff umlAttrDiff;
    //the declaration of one attribute is an assignment mapped to a statement of the other class
    private final boolean declarationMappedAsStatement;
    private final Constants LANG1;
    private final Constants LANG2;

    public FieldDeclarationByAttrDiffMatcher(UMLAttributeDiff umlAttrDiff, Constants LANG1, Constants LANG2) {
        this.umlAttrDiff = umlAttrDiff;
        this.declarationMappedAsStatement = false;
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
    }

    public FieldDeclarationByAttrDiffMatcher(OptimizationData optimizationData, UMLAttributeDiff umlAttrDiff, boolean declarationMappedAsStatement, Constants LANG1, Constants LANG2) {
        super(optimizationData);
        this.umlAttrDiff = umlAttrDiff;
        this.declarationMappedAsStatement = declarationMappedAsStatement;
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
    }

    @Override
    public void matchAndUpdateOptimizationStore(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore) {
        processFieldDeclarationByAttrDiff(srcTree, dstTree, umlAttrDiff, mappingStore);
    }
    private static boolean initializerMapped(UMLAttributeDiff umlAttributeDiff) {
        if (umlAttributeDiff.getInitializerMapper().isEmpty())
            return false;
        AbstractExpression initializer1 = umlAttributeDiff.getRemovedAttribute().getVariableDeclaration().getInitializer();
        AbstractExpression initializer2 = umlAttributeDiff.getAddedAttribute().getVariableDeclaration().getInitializer();
        if (initializer1 == null || initializer2 == null)
            return false;
        UMLOperationBodyMapper mapper = umlAttributeDiff.getInitializerMapper().get();
        boolean mapped = false;
        for (AbstractCodeMapping mapping : mapper.getMappings()) {
            if (mapping.getFragment1() == initializer1 && mapping.getFragment2() == initializer2)
                mapped = true;
        }
        if (!mapped)
            return false;
        //the initializers contain anonymous classes matched through their attributes, i.e., the object literal of StyleSheet.create({...})
        for (UMLAnonymousClassDiff anonymousClassDiff : mapper.getAnonymousClassDiffs()) {
            if (mapper.matchedThroughAttributes(anonymousClassDiff) &&
                    initializer1.getLocationInfo().subsumes(anonymousClassDiff.getOriginalClass().getLocationInfo()) &&
                    initializer2.getLocationInfo().subsumes(anonymousClassDiff.getNextClass().getLocationInfo()))
                return true;
        }
        return false;
    }

    private void processFieldDeclarationByAttrDiff(Tree srcTree, Tree dstTree, UMLAttributeDiff umlAttributeDiff, ExtendedMultiMappingStore mappingStore) {
        FieldDeclarationMatcher fieldDeclarationMatcher = new FieldDeclarationMatcher(optimizationData, umlAttributeDiff.getRemovedAttribute(), umlAttributeDiff.getAddedAttribute(), umlAttributeDiff.getJavadocDiff(), umlAttributeDiff.getCommentListDiff(), LANG1, LANG2);
        fieldDeclarationMatcher.setInitializerMapped(initializerMapped(umlAttributeDiff));
        fieldDeclarationMatcher.setDeclarationMappedAsStatement(declarationMappedAsStatement);
        fieldDeclarationMatcher.match(srcTree,dstTree,mappingStore);
        if (umlAttributeDiff.getInitializerMapper().isPresent()) {
            UMLOperationBodyMapper umlOperationBodyMapper = umlAttributeDiff.getInitializerMapper().get();
            new MethodMatcher(optimizationData, umlOperationBodyMapper, LANG1, LANG2).match(srcTree, dstTree, mappingStore);
            //TODO: if its a moved process its refactoring
        }
        if (Constants.isCrossLanguage(LANG1, LANG2)) {
            JavaToKotlinMigration.alignFieldDeclaration(mappingStore, fieldDeclarationMatcher.getSrcFieldDeclaration(), fieldDeclarationMatcher.getDstFieldDeclaration(), LANG1, LANG2, optimizationData.getDeferredFlattenings());
        }
    }
}
