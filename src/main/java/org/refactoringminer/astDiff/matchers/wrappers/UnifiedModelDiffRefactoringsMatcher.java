package org.refactoringminer.astDiff.matchers.wrappers;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.utils.Pair;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLImplBlock;
import gr.uom.java.xmi.UMLTypeAlias;
import gr.uom.java.xmi.diff.UMLTypeAliasDiff;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.diff.*;
import gr.uom.java.xmi.diff.MoveCodeRefactoring.Type;

import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringType;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.models.DeferredFlattenings;
import org.refactoringminer.astDiff.models.OptimizationData;
import org.refactoringminer.astDiff.utils.Constants;

import java.util.*;

import static org.refactoringminer.astDiff.utils.Helpers.findAppends;
import static org.refactoringminer.astDiff.utils.Helpers.findTreeContexts;

/* Created by pourya on 2024-06-04*/
public class UnifiedModelDiffRefactoringsMatcher {
    private final Set<ASTDiff> diffSet;
    private final Map<ASTDiff, OptimizationData> optimizationDataMap;
    private final DeferredFlattenings deferredFlattenings;
    private final UMLModelDiff modelDiff;
    private final List<Refactoring> modelDiffRefactorings;

    private final Map<ASTDiff, OptimizationData> newlyGeneratedDiffsOptimizationMap = new LinkedHashMap<>();

    public Map<ASTDiff, OptimizationData> getNewlyGeneratedDiffsOptimizationMap() {
        return newlyGeneratedDiffsOptimizationMap;
    }

    public UnifiedModelDiffRefactoringsMatcher(Set<ASTDiff> diffSet, Map<ASTDiff, OptimizationData> optimizationDataMap, UMLModelDiff modelDiff, List<Refactoring> modelDiffRefactorings, DeferredFlattenings deferredFlattenings) {
        this.deferredFlattenings = deferredFlattenings;
        this.diffSet = diffSet;
        this.optimizationDataMap = optimizationDataMap;
        this.modelDiff = modelDiff;
        this.modelDiffRefactorings = modelDiffRefactorings;
        process();
    }

    private void process() {
        processModelDiffClassTypeAliasDiffs();
        processModelDiffTypeAliasDiffs();
        processModelDiffCommentsMovedBetweenClasses();
        processModeldiffRefactorings();
        processModeldiffMovedAttributes();
        processModelDiffImplBlocksMovedBetweenTypes();
    }

    private void processModelDiffImplBlocksMovedBetweenTypes() {
        for (org.apache.commons.lang3.tuple.Pair<UMLImplBlock, UMLImplBlock> pair : modelDiff.getImplBlocksMovedBetweenTypes(modelDiffRefactorings)) {
            UMLImplBlock block1 = pair.getLeft();
            UMLImplBlock block2 = pair.getRight();
            String srcPath = block1.getLocationInfo().getFilePath();
            String dstPath = block2.getLocationInfo().getFilePath();
            Constants LANG1 = new Constants(srcPath);
            Constants LANG2 = new Constants(dstPath);
            findDiffsAndApplyMatcher(srcPath, dstPath, new OptimizationAwareMatcher() {
                @Override
                void matchAndUpdateOptimizationStore(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
                    new ClassDeclarationMatcher(optimizationData, null, LANG1, LANG2).processImplBlockPair(src, dst, block1, block2, mappingStore);
                }
            });
        }
    }

    private void processModelDiffCommentsMovedBetweenClasses() {
        // TODO: Its not the most optimized one.
        //  I am iterating through all the astDiffs, and then I am checking if the srcPath or dstPath is equal to the comment's path.
        //  However since this information comes from modelDiff, there is no other clear alternative.
        List<UMLCommentListDiff> movedComments = new ArrayList<>(modelDiff.getCommentsMovedBetweenClasses());
        //the comments whose program element changed within a pair of files, i.e., a section comment above reordered enum constants
        movedComments.addAll(modelDiff.getCommentsMovedBetweenElements());
        for (UMLCommentListDiff commentsMovedBetweenClass : movedComments) {
            for (org.apache.commons.lang3.tuple.Pair<UMLComment, UMLComment> commonComment : commentsMovedBetweenClass.getCommonComments()) {
                UMLComment left = commonComment.getLeft();
                UMLComment right = commonComment.getRight();
                String srcPath = left.getLocationInfo().getFilePath();
                String dstPath = right.getLocationInfo().getFilePath();
                Constants LANG1 = new Constants(srcPath);
                Constants LANG2 = new Constants(dstPath);
                findDiffsAndApplyMatcher(
                        srcPath,
                        dstPath,
                        new CommentMatcher(null, commentsMovedBetweenClass, LANG1, LANG2));
                break;
                //We break because the comments always belong to the same pair of files, and the CommentMatcher handles everything
                //Basically, need to take one pair to find the locations of the comments. The For loop is just overkill.

            }
        }
    }

    //the classes declared as type aliases in the same file, or the reverse, i.e., export interface Account extends User {} -> export type Account = User
    private void processModelDiffClassTypeAliasDiffs() {
        for (UMLClassTypeAliasDiff classTypeAliasDiff : modelDiff.getClassTypeAliasDiffList()) {
            String srcPath = classTypeAliasDiff.getOriginalDeclaration().getLocationInfo().getFilePath();
            String dstPath = classTypeAliasDiff.getNextDeclaration().getLocationInfo().getFilePath();
            Constants LANG1 = new Constants(srcPath);
            Constants LANG2 = new Constants(dstPath);
            findDiffsAndApplyMatcher(srcPath, dstPath, new OptimizationAwareMatcher() {
                @Override
                void matchAndUpdateOptimizationStore(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
                    new ClassDeclarationMatcher(optimizationData, null, LANG1, LANG2).processClassTypeAliasPair(src, dst, classTypeAliasDiff, mappingStore);
                }
            });
        }
    }

    //the type aliases that stay in their namespace, while their file is renamed or moved, i.e., private typealias Action in the package
    //mockwebserver3.internal.duplex, when MockDuplexResponseBody.kt is renamed to MockStreamHandler.kt (okhttp 34bb1253)
    private void processModelDiffTypeAliasDiffs() {
        for (UMLTypeAliasDiff typeAliasDiff : modelDiff.getTypeAliasDiffList()) {
            UMLTypeAlias typeAlias1 = typeAliasDiff.getRemovedTypeAlias();
            UMLTypeAlias typeAlias2 = typeAliasDiff.getAddedTypeAlias();
            String srcPath = typeAlias1.getLocationInfo().getFilePath();
            String dstPath = typeAlias2.getLocationInfo().getFilePath();
            Constants LANG1 = new Constants(srcPath);
            Constants LANG2 = new Constants(dstPath);
            findDiffsAndApplyMatcher(srcPath, dstPath, new OptimizationAwareMatcher() {
                @Override
                void matchAndUpdateOptimizationStore(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
                    new ClassDeclarationMatcher(optimizationData, null, LANG1, LANG2).processTypeAliasPair(src, dst, typeAlias1, typeAlias2, mappingStore);
                }
            });
        }
    }

    private void processModeldiffMovedAttributes() {
        for (UMLAttributeDiff umlAttributeDiff : modelDiff.getMovedAttributeDiffList()) {
            UMLAttribute srcAttr = umlAttributeDiff.getRemovedAttribute();
            UMLAttribute dstAttr = umlAttributeDiff.getAddedAttribute();
            String srcPath = srcAttr.getLocationInfo().getFilePath();
            String dstPath = dstAttr.getLocationInfo().getFilePath();
            Constants LANG1 = new Constants(srcPath);
            Constants LANG2 = new Constants(dstPath);
            findDiffsAndApplyMatcher(srcPath, dstPath, new FieldDeclarationByAttrDiffMatcher(umlAttributeDiff, LANG1, LANG2));
        }
    }

    private void processModeldiffRefactorings() {
        for(Refactoring refactoring : modelDiffRefactorings) {
            if (refactoring instanceof MoveOperationRefactoring)
            {
                MoveOperationRefactoring moveOperationRefactoring = (MoveOperationRefactoring) refactoring;
//                if (isExtractedMethodRef(moveOperationRefactoring.getBodyMapper().getOperation2())) continue;
                String srcPath = moveOperationRefactoring.getOriginalOperation().getLocationInfo().getFilePath();
                String dstPath = moveOperationRefactoring.getMovedOperation().getLocationInfo().getFilePath();
                Constants LANG1 = new Constants(srcPath);
                Constants LANG2 = new Constants(dstPath);
                findDiffsAndApplyMatcher(srcPath, dstPath, new MethodMatcher(moveOperationRefactoring.getBodyMapper(), true, true, LANG1, LANG2));
                for(UMLOperationBodyMapper nestedMapper : moveOperationRefactoring.getNestedMappers()) {
                    findDiffsAndApplyMatcher(srcPath, dstPath, new MethodMatcher(nestedMapper, true, true, LANG1, LANG2));
                }
                if (moveOperationRefactoring.getOriginalOperation().getJavadoc() == null && moveOperationRefactoring.getMovedOperation().getJavadoc() != null) {
                    UMLClass originalClass = modelDiff.getRemovedClass(moveOperationRefactoring.getOriginalOperation().getClassName());
                    if (originalClass != null && originalClass.getJavadoc() != null) {
                        findDiffsAndApplyMatcher(srcPath, dstPath, new JavaDocMatcher(originalClass.getJavadoc(), moveOperationRefactoring.getMovedOperation().getJavadoc(), moveOperationRefactoring.getBodyMapper().getJavadocDiff(), LANG1, LANG2));
                    }
                }
            }
            else if ((refactoring instanceof MoveTypeAliasRefactoring move && move.getOriginalTypeAlias() instanceof UMLTypeAlias && move.getMovedTypeAlias() instanceof UMLTypeAlias) ||
                    refactoring instanceof MoveAndRenameTypeAliasRefactoring)
            {
                //a type alias moved to another file, i.e., export type NotFoundCode = ... from contract.ts to http.ts (an object type alias moved as a type alias,
                //which is a class, is matched with its UMLClassTypeAliasDiff)
                UMLTypeAlias typeAlias1 = refactoring instanceof MoveTypeAliasRefactoring move ? (UMLTypeAlias) move.getOriginalTypeAlias() : ((MoveAndRenameTypeAliasRefactoring) refactoring).getOriginalTypeAlias();
                UMLTypeAlias typeAlias2 = refactoring instanceof MoveTypeAliasRefactoring move ? (UMLTypeAlias) move.getMovedTypeAlias() : ((MoveAndRenameTypeAliasRefactoring) refactoring).getRenamedTypeAlias();
                String srcPath = typeAlias1.getLocationInfo().getFilePath();
                String dstPath = typeAlias2.getLocationInfo().getFilePath();
                Constants LANG1 = new Constants(srcPath);
                Constants LANG2 = new Constants(dstPath);
                findDiffsAndApplyMatcher(srcPath, dstPath, new OptimizationAwareMatcher() {
                    @Override
                    void matchAndUpdateOptimizationStore(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
                        new ClassDeclarationMatcher(optimizationData, null, LANG1, LANG2).processTypeAliasPair(src, dst, typeAlias1, typeAlias2, mappingStore);
                    }
                });
            }
            else if (refactoring instanceof ExtractTypeAliasRefactoring extract && extract.getDeclarationBefore() != null)
            {
                //the members of a type declaration extracted to a type alias, i.e., interface SortProps ... { ... } -> type CustomProps = { ... } (start-ui-web e94236ec)
                String srcPath = extract.getDeclarationBefore().getLocationInfo().getFilePath();
                String dstPath = extract.getExtractedTypeAlias().getLocationInfo().getFilePath();
                Constants LANG1 = new Constants(srcPath);
                Constants LANG2 = new Constants(dstPath);
                findDiffsAndApplyMatcher(srcPath, dstPath, new OptimizationAwareMatcher() {
                    @Override
                    void matchAndUpdateOptimizationStore(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
                        new ClassDeclarationMatcher(optimizationData, null, LANG1, LANG2).processExtractedTypeAlias(src, dst, extract, mappingStore);
                    }
                });
            }
            else if (refactoring instanceof MoveAttributeRefactoring)
            {
                MoveAttributeRefactoring moveAttributeRefactoring = (MoveAttributeRefactoring) refactoring;
                String srcPath = moveAttributeRefactoring.getOriginalAttribute().getLocationInfo().getFilePath();
                String dstPath = moveAttributeRefactoring.getMovedAttribute().getLocationInfo().getFilePath();
                Constants LANG1 = new Constants(srcPath);
                Constants LANG2 = new Constants(dstPath);
                findDiffsAndApplyMatcher(srcPath, dstPath,
                new FieldDeclarationMatcher(moveAttributeRefactoring.getOriginalAttribute(), moveAttributeRefactoring.getMovedAttribute(),
                        (moveAttributeRefactoring.getOriginalAttribute().getJavadoc() != null && moveAttributeRefactoring.getMovedAttribute().getJavadoc() != null) ?
                                Optional.of(new UMLJavadocDiff(moveAttributeRefactoring.getOriginalAttribute().getJavadoc(), moveAttributeRefactoring.getMovedAttribute().getJavadoc()))
                                /* TODO : Replace with movedAttr.getJavaDocDiff() */
                                :
                                Optional.empty(),
                                new UMLCommentListDiff(moveAttributeRefactoring.getOriginalAttribute().getComments(), moveAttributeRefactoring.getMovedAttribute().getComments()), LANG1, LANG2));
            }
            else if (refactoring.getRefactoringType().equals(RefactoringType.EXTRACT_AND_MOVE_OPERATION) ||
                    refactoring.getRefactoringType().equals(RefactoringType.EXTRACT_OPERATION))
            {
                ExtractOperationRefactoring extractOperationRefactoring = (ExtractOperationRefactoring) refactoring;
                String srcPath = extractOperationRefactoring.getBodyMapper().getContainer1().getLocationInfo().getFilePath();
                String dstPath = extractOperationRefactoring.getBodyMapper().getContainer2().getLocationInfo().getFilePath();
                Constants LANG1 = new Constants(srcPath);
                Constants LANG2 = new Constants(dstPath);
                findDiffsAndApplyMatcher(srcPath, dstPath, new BodyMapperMatcher(extractOperationRefactoring.getBodyMapper(), true, LANG1, LANG2));
                processArgumentMappings(refactoring, extractOperationRefactoring.getArgumentMappings());
            }
            else if (refactoring.getRefactoringType().equals(RefactoringType.MOVE_AND_INLINE_OPERATION)) {
                InlineOperationRefactoring inlineOperationRefactoring = (InlineOperationRefactoring) refactoring;
                String srcPath = inlineOperationRefactoring.getBodyMapper().getContainer1().getLocationInfo().getFilePath();
                String dstPath = inlineOperationRefactoring.getBodyMapper().getContainer2().getLocationInfo().getFilePath();
                Constants LANG1 = new Constants(srcPath);
                Constants LANG2 = new Constants(dstPath);
                findDiffsAndApplyMatcher(srcPath, dstPath, new BodyMapperMatcher(inlineOperationRefactoring.getBodyMapper(), true, LANG1, LANG2));
                processArgumentMappings(refactoring, inlineOperationRefactoring.getArgumentMappings());
            }
            else if (refactoring.getRefactoringType().equals(RefactoringType.MOVE_CODE)) {
                MoveCodeRefactoring moveCodeRefactoring = (MoveCodeRefactoring) refactoring;
                String srcPath = moveCodeRefactoring.getBodyMapper().getContainer1().getLocationInfo().getFilePath();
                String dstPath = moveCodeRefactoring.getBodyMapper().getContainer2().getLocationInfo().getFilePath();
                //the code of a moved method left behind in an added method of another file calling it, i.e., closeOnFailure() of PojoIndexedTypeManagerBuilder
                //moved to doCloseOnFailure(closer) and the closer statements to the added closeOnFailure() of AbstractPojoTypeManager.Builder (hibernate-search 9a25c9dd)
                boolean movedToAddedInOtherFile = moveCodeRefactoring.getMoveType().equals(Type.MOVE_TO_ADDED) && !srcPath.equals(dstPath);
                if (moveCodeRefactoring.getMoveType().equals(Type.MOVE_BETWEEN_FILES) || moveCodeRefactoring.getMoveType().equals(Type.REACT_COMPONENT_MIGRATION) || movedToAddedInOtherFile) {
                    Constants LANG1 = new Constants(srcPath);
                    Constants LANG2 = new Constants(dstPath);
                    findDiffsAndApplyMatcher(srcPath, dstPath, new BodyMapperMatcher(moveCodeRefactoring.getBodyMapper(), true, LANG1, LANG2));
                }
            }
            else if (refactoring instanceof InlineVariableRefactoring) {
                //TODO: This else-if branch has been introduced as a fix for https://github.com/tsantalis/RefactoringMiner/issues/967
                // Later on we might need to introduce the same behavior for extract variable refactoring
                InlineVariableRefactoring inlineVariableRefactoring = (InlineVariableRefactoring) refactoring;
                String srcPath = inlineVariableRefactoring.getOperationBefore().getLocationInfo().getFilePath();
                String dstPath = inlineVariableRefactoring.getOperationAfter().getLocationInfo().getFilePath();
                findDiffsAndApplyMatcher(srcPath, dstPath, new OptimizationAwareMatcher() {
                            @Override
                            void matchAndUpdateOptimizationStore(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
                                optimizationData.getLastStepMappings().addAll(inlineVariableRefactoring.getSubExpressionMappings());
                            }
                    }
                );
            }
            else if (refactoring instanceof ExtractVariableRefactoring) {
                ExtractVariableRefactoring extractVariableRefactoring = (ExtractVariableRefactoring) refactoring;
                String srcPath = extractVariableRefactoring.getOperationBefore().getLocationInfo().getFilePath();
                String dstPath = extractVariableRefactoring.getOperationAfter().getLocationInfo().getFilePath();
                findDiffsAndApplyMatcher(srcPath, dstPath, new OptimizationAwareMatcher() {
                            @Override
                            void matchAndUpdateOptimizationStore(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
                                optimizationData.getLastStepMappings().addAll(extractVariableRefactoring.getSubExpressionMappings());
                            }
                    }
                );
            }
            else if (refactoring instanceof ParameterizeTestRefactoring) {
                //a subclass's own DataProvider override lives in a different file than the inherited
                //@ParameterizedTest method ParameterizeTestRefactoring is scoped to, we mirror the other cross-file refactorings above
                ParameterizeTestRefactoring parameterizeTestRefactoring = (ParameterizeTestRefactoring) refactoring;
                for (ParameterizeTestRefactoring.DataProviderOverride override : parameterizeTestRefactoring.getDataProviderOverrides()) {
                    UMLOperationBodyMapper overrideBodyMapper = override.getBodyMapper();
                    String srcPath = overrideBodyMapper.getContainer1().getLocationInfo().getFilePath();
                    String dstPath = overrideBodyMapper.getContainer2().getLocationInfo().getFilePath();
                    Constants LANG1 = new Constants(srcPath);
                    Constants LANG2 = new Constants(dstPath);
                    findDiffsAndApplyMatcher(srcPath, dstPath, new MethodMatcher(overrideBodyMapper, false, LANG1, LANG2));
                }
            }
        }
    }

    //the arguments of the call to a method extracted from or inlined to another class are in the diff of the caller, which the RefactoringMatcher of a class diff does not process
    private void processArgumentMappings(Refactoring refactoring, List<AbstractCodeMapping> argumentMappings) {
        if (argumentMappings.isEmpty() || !RefactoringMatcher.involvesMultipleClasses(refactoring) || RefactoringMatcher.ambiguousArgumentMappings(modelDiffRefactorings, refactoring))
            return;
        String srcPath = argumentMappings.get(0).getFragment1().getLocationInfo().getFilePath();
        String dstPath = argumentMappings.get(0).getFragment2().getLocationInfo().getFilePath();
        findDiffsAndApplyMatcher(srcPath, dstPath, new ArgumentMappingsMatcher(argumentMappings));
    }

    private void findDiffsAndApplyMatcher(String srcPath, String dstPath, OptimizationAwareMatcher matcher) {
        //a diff of the same file pair, i.e., of a class merged into another class, takes the mappings alone,
        //as the diffs of the other classes merged into the same class share only its destination file
        Collection<ASTDiff> diffs = findAppends(diffSet, srcPath, dstPath, true);
        if (diffs.isEmpty())
            diffs = findAppends(diffSet, srcPath, dstPath, false);
        if (diffs.isEmpty()) {
            //This means that the there is no astDiff associated with the refactoring,
            //It could be a case of move from a deleted file to an added file which neither of them have an equivalent file in the other side.
            //In this case, we should create a new ASTDiff and apply the matcher on it.
            Collection<ASTDiff> appends = findAppends(newlyGeneratedDiffsOptimizationMap.keySet(), srcPath, dstPath, true);
            if (appends.isEmpty()) {
                Pair<TreeContext, TreeContext> treeContextPair = findTreeContexts(modelDiff, srcPath, dstPath);
                Tree srcTree = treeContextPair.first.getRoot();
                Tree dstTree = treeContextPair.second.getRoot();
                Constants LANG1 = new Constants(srcPath);
                Constants LANG2 = new Constants(dstPath);
                ExtendedMultiMappingStore mappingStore = new ExtendedMultiMappingStore(srcTree, dstTree, LANG1, LANG2);
                ASTDiff diff = new ASTDiff(srcPath, dstPath,
                    treeContextPair.first, treeContextPair.second,
                    mappingStore);
                OptimizationData optimizationData = new OptimizationData(new ArrayList<>(), new ExtendedMultiMappingStore(srcTree,dstTree,LANG1,LANG2));
                optimizationData.setDeferredFlattenings(deferredFlattenings);
                newlyGeneratedDiffsOptimizationMap.putIfAbsent(diff, optimizationData);
                setOptimizationAndMatch(matcher, diff, newlyGeneratedDiffsOptimizationMap.get(diff), srcTree, dstTree);
                }
            else {
                for (ASTDiff append : appends) {
                    setOptimizationAndMatch(matcher, append, newlyGeneratedDiffsOptimizationMap.get(append), append.src.getRoot(),  append.dst.getRoot());
                }
            }
        }
        for (ASTDiff diff : diffs) {
            Tree srcTotalTree = modelDiff.getParentModel().getTreeContextMap().get(srcPath).getRoot();
            Tree dstTotalTree = modelDiff.getChildModel().getTreeContextMap().get(dstPath).getRoot();
            OptimizationData optimizationData = optimizationDataMap.get(diff);
            setOptimizationAndMatch(matcher, diff, optimizationData, srcTotalTree, dstTotalTree);
        }
    }

    private static void setOptimizationAndMatch(OptimizationAwareMatcher matcher, ASTDiff diff, OptimizationData optimizationData, Tree srcTotalTree, Tree dstTotalTree) {
        matcher.setOptimizationData(optimizationData);
        matcher.match(srcTotalTree, dstTotalTree, diff.getAllMappings());
    }


}
