package org.refactoringminer.astDiff.matchers.wrappers;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.*;
import gr.uom.java.xmi.diff.MoveCodeRefactoring.Type;

import org.apache.commons.lang3.tuple.ImmutablePair;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringType;
import org.refactoringminer.astDiff.matchers.statement.BasicTreeMatcher;
import org.refactoringminer.astDiff.matchers.statement.GeneralMatcher;
import org.refactoringminer.astDiff.matchers.statement.LeafMatcher;
import org.refactoringminer.astDiff.matchers.statement.ObjectTypeMatcher;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.models.OptimizationData;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.Helpers;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import org.refactoringminer.util.PathFileUtils;
import gr.uom.java.xmi.decomposition.replacement.Replacement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* Created by pourya on 2024-05-22*/
public class RefactoringMatcher extends OptimizationAwareMatcher {

    private final List<Refactoring> refactoringList;
    //the files of the matched trees
    private final String srcPath;
    private final String dstPath;

    public RefactoringMatcher(OptimizationData optimizationData, List<Refactoring> modelDiffRefactorings, UMLClassBaseDiff baseClassDiff) {
        super(optimizationData);
        this.refactoringList = getClassDiffRefactorings(baseClassDiff, modelDiffRefactorings);
        this.srcPath = baseClassDiff.getOriginalClass().getLocationInfo().getFilePath();
        this.dstPath = baseClassDiff.getNextClass().getLocationInfo().getFilePath();
    }

    public RefactoringMatcher(OptimizationData optimizationData, List<Refactoring> refactoringList, UMLOperationBodyMapper bodyMapper) {
        super(optimizationData);
        this.refactoringList = refactoringList;
        this.srcPath = bodyMapper.getContainer1().getLocationInfo().getFilePath();
        this.dstPath = bodyMapper.getContainer2().getLocationInfo().getFilePath();
    }

    @Override
    public void matchAndUpdateOptimizationStore(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore) {
        processRefactorings(srcTree,dstTree,refactoringList,mappingStore);
    }

    private void processRefactorings(Tree srcTree, Tree dstTree, List<Refactoring> refactoringList, ExtendedMultiMappingStore mappingStore){
        for (Refactoring refactoring : refactoringList) {
            if (refactoring instanceof ReplaceLoopWithPipelineRefactoring) {
                ReplaceLoopWithPipelineRefactoring replaceLoopWithPipelineRefactoring = (ReplaceLoopWithPipelineRefactoring) refactoring;
                if (replaceLoopWithPipelineRefactoring.getCodeFragmentsAfter().size() != 1) continue;
                AbstractCodeFragment next = replaceLoopWithPipelineRefactoring.getCodeFragmentsAfter().iterator().next();
                List<LambdaExpressionObject> lambdas = next.getLambdas();
                AbstractCodeFragment enhancedFor = null;
                for (AbstractCodeFragment abstractCodeFragment : replaceLoopWithPipelineRefactoring.getCodeFragmentsBefore()) {
                    if (abstractCodeFragment instanceof CompositeStatementObject && ((CompositeStatementObject)abstractCodeFragment).isLoop()) {
                        enhancedFor = abstractCodeFragment;
                        break;
                    }
                }
                if (enhancedFor == null) continue;
                Constants LANG1 = new Constants(enhancedFor.getLocationInfo().getFilePath());
                Constants LANG2 = new Constants(next.getLocationInfo().getFilePath());
                for (LambdaExpressionObject lambda : lambdas) {
                    for (VariableDeclaration parameter : lambda.getParameters()) {
                        String variableName = parameter.getVariableName();
                        VariableDeclaration variableDeclaration = enhancedFor.getVariableDeclaration(variableName);
                        if (variableDeclaration != null) {
                            Tree srcNode = TreeUtilFunctions.findByLocationInfo(srcTree,variableDeclaration.getLocationInfo(),LANG1);
                            Tree dstNode = TreeUtilFunctions.findByLocationInfo(dstTree,parameter.getLocationInfo(),LANG2);
                            if(Constants.isCrossLanguage(LANG1, LANG2)) {
                                JavaToKotlinMigration.handleParameterMapping(mappingStore, srcNode, dstNode, LANG1, LANG2, optimizationData.getDeferredFlattenings());
                            }
                            else {
                                new LeafMatcher(LANG1, LANG2).match(srcNode,dstNode,mappingStore);
                            }
                        }
                    }
                }
                Tree srcSt = TreeUtilFunctions.findByLocationInfo(srcTree,enhancedFor.getLocationInfo(),LANG1);
                Tree dstSt = TreeUtilFunctions.findByLocationInfo(dstTree,next.getLocationInfo(),LANG2);
                if (srcSt != null && dstSt != null)
                    if (srcSt.getType().name.equals(dstSt.getType().name))
                        mappingStore.addMapping(srcSt,dstSt);
            } else if (refactoring instanceof ReplacePipelineWithLoopRefactoring) {
                ReplacePipelineWithLoopRefactoring replacePipelineWithLoopRefactoring = (ReplacePipelineWithLoopRefactoring) refactoring;
                if (replacePipelineWithLoopRefactoring.getCodeFragmentsBefore().size() != 1) continue;
                AbstractCodeFragment next = replacePipelineWithLoopRefactoring.getCodeFragmentsBefore().iterator().next();
                List<LambdaExpressionObject> lambdas = next.getLambdas();
                AbstractCodeFragment enhancedFor = null;
                for (AbstractCodeFragment abstractCodeFragment : replacePipelineWithLoopRefactoring.getCodeFragmentsAfter()) {
                    if (abstractCodeFragment.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.ENHANCED_FOR_STATEMENT)) {
                        enhancedFor = abstractCodeFragment;
                        break;
                    }
                }
                if( enhancedFor == null) continue;
                Constants LANG1 = new Constants(next.getLocationInfo().getFilePath());
                Constants LANG2 = new Constants(enhancedFor.getLocationInfo().getFilePath());
                for (LambdaExpressionObject lambda : lambdas) {
                    for (VariableDeclaration parameter : lambda.getParameters()) {
                        String variableName = parameter.getVariableName();
                        VariableDeclaration variableDeclaration = enhancedFor.getVariableDeclaration(variableName);
                        if (variableDeclaration == null)
                            continue;
                        Tree srcNode = TreeUtilFunctions.findByLocationInfo(srcTree,parameter.getLocationInfo(),LANG1);
                        Tree dstNode = TreeUtilFunctions.findByLocationInfo(dstTree,variableDeclaration.getLocationInfo(),LANG2);
                        if(Constants.isCrossLanguage(LANG1, LANG2)) {
                            JavaToKotlinMigration.handleParameterMapping(mappingStore, srcNode, dstNode, LANG1, LANG2, optimizationData.getDeferredFlattenings());
                        }
                        else {
                            new LeafMatcher(LANG1, LANG2).match(srcNode,dstNode,mappingStore);
                        }
                    }
                }
                Tree srcSt = TreeUtilFunctions.findByLocationInfo(srcTree,next.getLocationInfo(),LANG1);
                Tree dstSt = TreeUtilFunctions.findByLocationInfo(dstTree,enhancedFor.getLocationInfo(),LANG2);
                if (dstSt != null && srcSt != null && srcSt.getType().name.equals(dstSt.getType().name))
                    mappingStore.addMapping(srcSt, dstSt);
            } else if (refactoring instanceof MergeOperationRefactoring) {
                MergeOperationRefactoring mergeOperationRefactoring = (MergeOperationRefactoring) refactoring;
                for(UMLOperationBodyMapper bodyMapper : mergeOperationRefactoring.getMappers()) {
                    Constants LANG1 = new Constants(bodyMapper.getContainer1().getLocationInfo().getFilePath());
                    Constants LANG2 = new Constants(bodyMapper.getContainer2().getLocationInfo().getFilePath());
                    new MethodMatcher(optimizationData, bodyMapper, LANG1, LANG2).match(srcTree,dstTree,mappingStore);
                }
            } else if (refactoring instanceof SplitOperationRefactoring) {
                SplitOperationRefactoring splitOperationRefactoring = (SplitOperationRefactoring) refactoring;
                for(UMLOperationBodyMapper bodyMapper : splitOperationRefactoring.getMappers()) {
                    Constants LANG1 = new Constants(bodyMapper.getContainer1().getLocationInfo().getFilePath());
                    Constants LANG2 = new Constants(bodyMapper.getContainer2().getLocationInfo().getFilePath());
                    new MethodMatcher(optimizationData, bodyMapper, LANG1, LANG2).match(srcTree,dstTree,mappingStore);
                }
            } else if (refactoring instanceof ExtractOperationRefactoring) {
                ExtractOperationRefactoring extractOperationRefactoring = (ExtractOperationRefactoring) refactoring;
                UMLOperationBodyMapper bodyMapper = extractOperationRefactoring.getBodyMapper();
                //the method extracted and moved to another file is matched with the trees of that file
                if (inOtherFiles(bodyMapper.getContainer1(), bodyMapper.getContainer2())) continue;
                Constants LANG1 = new Constants(bodyMapper.getContainer1().getLocationInfo().getFilePath());
                Constants LANG2 = new Constants(bodyMapper.getContainer2().getLocationInfo().getFilePath());
                new BodyMapperMatcher(optimizationData, bodyMapper, true, LANG1, LANG2).match(srcTree,dstTree,mappingStore);
                if(bodyMapper.getImportListDiff() != null) {
                    Tree srcOperationNode = TreeUtilFunctions.findByLocationInfo(srcTree, bodyMapper.getOperation1().getLocationInfo(), LANG1);
                    Tree dstOperationNode = TreeUtilFunctions.findByLocationInfo(dstTree, bodyMapper.getOperation2().getLocationInfo(), LANG2);
                    new ImportMatcher(bodyMapper.getImportListDiff(), LANG1, LANG2, optimizationData.getDeferredFlattenings()).match(srcOperationNode, dstOperationNode, mappingStore);
                }
                if(!ambiguousArgumentMappings(refactoringList, refactoring))
                    new ArgumentMappingsMatcher(optimizationData, extractOperationRefactoring.getArgumentMappings()).match(srcTree, dstTree, mappingStore);
                //never ambiguous, as the arguments are paired by their position, i.e., both copies of the code extracted to addIfEqual() call blockOf(statement, ...) (code-tracker 6969d61a)
                new ArgumentMappingsMatcher(optimizationData, extractOperationRefactoring.getReplacedCallArgumentMappings()).match(srcTree, dstTree, mappingStore);
            } else if (refactoring instanceof InlineOperationRefactoring) {
                InlineOperationRefactoring inlineOperationRefactoring = (InlineOperationRefactoring) refactoring;
                UMLOperationBodyMapper bodyMapper = inlineOperationRefactoring.getBodyMapper();
                Constants LANG1 = new Constants(bodyMapper.getContainer1().getLocationInfo().getFilePath());
                Constants LANG2 = new Constants(bodyMapper.getContainer2().getLocationInfo().getFilePath());
                new BodyMapperMatcher(optimizationData, bodyMapper, false, LANG1, LANG2).match(srcTree,dstTree,mappingStore);
                if(bodyMapper.getImportListDiff() != null) {
                    Tree srcOperationNode = TreeUtilFunctions.findByLocationInfo(srcTree, bodyMapper.getOperation1().getLocationInfo(), LANG1);
                    Tree dstOperationNode = TreeUtilFunctions.findByLocationInfo(dstTree, bodyMapper.getOperation2().getLocationInfo(), LANG2);
                    new ImportMatcher(bodyMapper.getImportListDiff(), LANG1, LANG2, optimizationData.getDeferredFlattenings()).match(srcOperationNode, dstOperationNode, mappingStore);
                }
                if(!ambiguousArgumentMappings(refactoringList, refactoring))
                    new ArgumentMappingsMatcher(optimizationData, inlineOperationRefactoring.getArgumentMappings()).match(srcTree, dstTree, mappingStore);
            } else if (refactoring instanceof MoveCodeRefactoring) {
                MoveCodeRefactoring moveCodeRefactoring = (MoveCodeRefactoring) refactoring;
                UMLOperationBodyMapper moveCodeMapper = moveCodeRefactoring.getBodyMapper();
                //a move to an added method of another file is matched with the model diff refactorings
                boolean movedToAddedInOtherFile = moveCodeRefactoring.getMoveType().equals(Type.MOVE_TO_ADDED) &&
                        !moveCodeMapper.getContainer1().getLocationInfo().getFilePath().equals(moveCodeMapper.getContainer2().getLocationInfo().getFilePath());
                if (!moveCodeRefactoring.getMoveType().equals(Type.MOVE_BETWEEN_FILES) && !movedToAddedInOtherFile) {
                    UMLOperationBodyMapper bodyMapper = moveCodeMapper;
                    Constants LANG1 = new Constants(bodyMapper.getContainer1().getLocationInfo().getFilePath());
                    Constants LANG2 = new Constants(bodyMapper.getContainer2().getLocationInfo().getFilePath());
                    new BodyMapperMatcher(optimizationData, bodyMapper, false, LANG1, LANG2).match(srcTree,dstTree,mappingStore);
                }
            } else if (refactoring instanceof ReplaceAnonymousWithLambdaRefactoring) {
                ReplaceAnonymousWithLambdaRefactoring replaceAnonymousWithLambdaRefactoring = (ReplaceAnonymousWithLambdaRefactoring) refactoring;
                UMLOperationBodyMapper bodyMapper = replaceAnonymousWithLambdaRefactoring.getBodyMapper();
                Constants LANG1 = new Constants(bodyMapper.getContainer1().getLocationInfo().getFilePath());
                Constants LANG2 = new Constants(bodyMapper.getContainer2().getLocationInfo().getFilePath());
                new BodyMapperMatcher(optimizationData, bodyMapper, false, LANG1, LANG2).match(srcTree,dstTree,mappingStore);
                if (Constants.isCrossLanguage(LANG1, LANG2)) {
                    Tree anonymousClass1 = TreeUtilFunctions.findByLocationInfo(srcTree, replaceAnonymousWithLambdaRefactoring.getAnonymousClass().getLocationInfo(), LANG1);
                    Tree anonymousMethod1 = TreeUtilFunctions.findByLocationInfo(srcTree, replaceAnonymousWithLambdaRefactoring.getAnonymousClassOperation().getLocationInfo(), LANG1);
                    //call_suffix, annotated_lambda, and lambda_literal have the same location
                    Tree lambda2 = TreeUtilFunctions.findByLocationInfo(dstTree, replaceAnonymousWithLambdaRefactoring.getLambda().getLocationInfo(), LANG2, LANG2.LAMBDA_LITERAL);
                    JavaToKotlinMigration.handleAnonymousToLambdaMapping(mappingStore, anonymousClass1, anonymousMethod1, lambda2, LANG1, LANG2, optimizationData.getDeferredFlattenings());
                }
            } else if (refactoring instanceof ParameterizeTestRefactoring) {
                ParameterizeTestRefactoring parameterizeTestRefactoring = (ParameterizeTestRefactoring) refactoring;
                UMLOperationBodyMapper bodyMapper = parameterizeTestRefactoring.getBodyMapper();
                Constants LANG1 = new Constants(bodyMapper.getContainer1().getLocationInfo().getFilePath());
                Constants LANG2 = new Constants(bodyMapper.getContainer2().getLocationInfo().getFilePath());
                new BodyMapperMatcher(optimizationData, bodyMapper, false, LANG1, LANG2).match(srcTree,dstTree,mappingStore);
            } else if (refactoring instanceof ExtractVariableRefactoring) {
                ExtractVariableRefactoring extractVariableRefactoring = (ExtractVariableRefactoring) refactoring;
                optimizationData.getLastStepMappings().addAll(extractVariableRefactoring.getSubExpressionMappings());
            } else if (refactoring instanceof InlineVariableRefactoring) {
                InlineVariableRefactoring inlineVariableRefactoring = (InlineVariableRefactoring) refactoring;
                optimizationData.getLastStepMappings().addAll(inlineVariableRefactoring.getSubExpressionMappings());
            } else if (refactoring instanceof AssertThrowsRefactoring) {
                AssertThrowsRefactoring assertThrowsRefactoring = (AssertThrowsRefactoring) refactoring;
                optimizationData.getLastStepMappings().addAll(assertThrowsRefactoring.getSubExpressionMappings());
            } else if (refactoring instanceof InlineAttributeRefactoring) {
                InlineAttributeRefactoring inlineAttributeRefactoring = (InlineAttributeRefactoring) refactoring;
                //Tree srcAttrDeclaration = TreeUtilFunctions.findByLocationInfo(srcTree, inlineAttributeRefactoring.getVariableDeclaration().getLocationInfo());
                //for (AbstractCodeMapping reference : inlineAttributeRefactoring.getReferences()) {
                //    Tree dstStatementTree = TreeUtilFunctions.findByLocationInfo(dstTree,reference.getFragment2().getLocationInfo());
                //    new LeafMatcher().match(srcAttrDeclaration,dstStatementTree,mappingStore);
                //}
                optimizationData.getLastStepMappings().addAll(inlineAttributeRefactoring.getSubExpressionMappings());
            } else if (refactoring instanceof ExtractAttributeRefactoring) {
                ExtractAttributeRefactoring extractAttributeRefactoring = (ExtractAttributeRefactoring) refactoring;
                //Tree dstAttrDeclaration = TreeUtilFunctions.findByLocationInfo(dstTree, extractAttributeRefactoring.getVariableDeclaration().getLocationInfo());
                //for (AbstractCodeMapping reference : extractAttributeRefactoring.getReferences()) {
                //    Tree srcStatementTree = TreeUtilFunctions.findByLocationInfo(srcTree,reference.getFragment1().getLocationInfo());
                //    new LeafMatcher().match(srcStatementTree,dstAttrDeclaration,mappingStore);
                //}
                optimizationData.getLastStepMappings().addAll(extractAttributeRefactoring.getSubExpressionMappings());
                for (UMLAnonymousClassDiff umlAnonymousClassDiff : extractAttributeRefactoring.getAnonymousClassDiffList()) {
                    Constants LANG1 = new Constants(umlAnonymousClassDiff.getOriginalClass().getLocationInfo().getFilePath());
                    Constants LANG2 = new Constants(umlAnonymousClassDiff.getNextClass().getLocationInfo().getFilePath());
                    new AnonymousClassDiffMatcher(optimizationData, umlAnonymousClassDiff, LANG1, LANG2).match(srcTree,dstTree,mappingStore);
                }
            } else if (refactoring instanceof MergeVariableRefactoring) {
                MergeVariableRefactoring mergeVariableRefactoring = (MergeVariableRefactoring) refactoring;
                Set<VariableDeclaration> mergedVariables = mergeVariableRefactoring.getMergedVariables();
                VariableDeclaration newVariable = mergeVariableRefactoring.getNewVariable();
                if (!newVariable.getLocationInfo().getFilePath().equals(dstPath)) continue;
                Constants LANG2 = new Constants(newVariable.getLocationInfo().getFilePath());
                Tree dstVariableDeclaration =TreeUtilFunctions.findByLocationInfo(dstTree,newVariable.getLocationInfo(),LANG2);

                if (dstVariableDeclaration != null) {
                    Tree dstVarName = variableName(dstVariableDeclaration, newVariable.getVariableName());
                    if (dstVarName == null) continue; //Might need to investigate what would be the better diff in these cases
                    for (VariableDeclaration variableDeclaration : mergedVariables) {
                        if (!variableDeclaration.getLocationInfo().getFilePath().equals(srcPath)) continue;
                        Constants LANG1 = new Constants(variableDeclaration.getLocationInfo().getFilePath());
                        Tree srcVariableDeclaration = TreeUtilFunctions.findByLocationInfo(srcTree, variableDeclaration.getLocationInfo(), LANG1);
                        if (srcVariableDeclaration != null) {
                            Tree srcVarName = variableName(srcVariableDeclaration, variableDeclaration.getVariableName());
                            if (srcVarName != null) {
                                mappingStore.addMapping(srcVarName, dstVarName);
                            }
                        }
                    }
                }
            } else if (refactoring instanceof SplitConditionalRefactoring) {
                SplitConditionalRefactoring splitConditionalRefactoring = (SplitConditionalRefactoring) refactoring;
                optimizationData.getLastStepMappings().addAll(splitConditionalRefactoring.getSubExpressionMappings());
            } else if (refactoring instanceof MergeConditionalRefactoring) {
                MergeConditionalRefactoring mergeConditionalRefactoring = (MergeConditionalRefactoring) refactoring;
                optimizationData.getLastStepMappings().addAll(mergeConditionalRefactoring.getSubExpressionMappings());
                matchOperatorsBetweenSubConditions(srcTree, dstTree, mergeConditionalRefactoring.getSubExpressionMappings(), mappingStore);
            } else if (refactoring instanceof ReplaceConditionalWithTernaryRefactoring) {
                ReplaceConditionalWithTernaryRefactoring replaceConditionalWithTernaryRefactoring = (ReplaceConditionalWithTernaryRefactoring) refactoring;
                optimizationData.getLastStepMappings().addAll(replaceConditionalWithTernaryRefactoring.getSubExpressionMappings());
            } else if (refactoring instanceof ReplaceGenericWithDiamondRefactoring) {
                ReplaceGenericWithDiamondRefactoring replaceGenericWithDiamondRefactoring = (ReplaceGenericWithDiamondRefactoring) refactoring;
                optimizationData.getLastStepMappings().addAll(replaceGenericWithDiamondRefactoring.getSubExpressionMappings());
            } else if (refactoring instanceof MergeCatchRefactoring) {
                MergeCatchRefactoring mergeCatchRefactoring = (MergeCatchRefactoring) refactoring;
                Constants LANG2 = new Constants(mergeCatchRefactoring.getNewCatchBlock().getLocationInfo().getFilePath());
                Tree dstSubTree = TreeUtilFunctions.findByLocationInfo(dstTree,mergeCatchRefactoring.getNewCatchBlock().getLocationInfo(),LANG2);
                for (AbstractCodeFragment eachMerged : mergeCatchRefactoring.getMergedCatchBlocks()) {
                    Constants LANG1 = new Constants(eachMerged.getLocationInfo().getFilePath());
                    Tree srcSubTree = TreeUtilFunctions.findByLocationInfo(srcTree,eachMerged.getLocationInfo(),LANG1);
                    new GeneralMatcher(eachMerged, mergeCatchRefactoring.getNewCatchBlock(), LANG1, LANG2)
                            .match(srcSubTree,dstSubTree,mappingStore);
                }
            }
            else if (refactoring instanceof RenameVariableRefactoring) {
                RenameVariableRefactoring renameVariableRefactoring = (RenameVariableRefactoring) refactoring;
                VariableDeclaration originalVariable = renameVariableRefactoring.getOriginalVariable();
                VariableDeclaration renamedVariable = renameVariableRefactoring.getRenamedVariable();
                if (inOtherFiles(originalVariable, renamedVariable)) continue;
                Constants LANG1 = new Constants(originalVariable.getLocationInfo().getFilePath());
                Constants LANG2 = new Constants(renamedVariable.getLocationInfo().getFilePath());
                Tree srcInput = TreeUtilFunctions.findByLocationInfo(srcTree, originalVariable.getLocationInfo(), LANG1);
                Tree dstInput = TreeUtilFunctions.findByLocationInfo(dstTree, renamedVariable.getLocationInfo(), LANG2);
                if (srcInput == null || dstInput == null) continue;
                boolean eligible = true;
                switch (renameVariableRefactoring.getRefactoringType()) {
                    case REPLACE_VARIABLE_WITH_ATTRIBUTE:
                        srcInput = TreeUtilFunctions.getParentUntilType(srcInput, LANG1.VARIABLE_DECLARATION_STATEMENT);
                        dstInput = TreeUtilFunctions.getParentUntilType(dstInput,LANG2.FIELD_DECLARATION);
                        if (mappingStore.isSrcMapped(srcInput) || mappingStore.isDstMapped(dstInput))
                            continue;
                        break;
                    case REPLACE_ATTRIBUTE_WITH_VARIABLE:
                        srcInput = TreeUtilFunctions.getParentUntilType(srcInput,LANG1.FIELD_DECLARATION);
                        dstInput = TreeUtilFunctions.getParentUntilType(dstInput,LANG2.VARIABLE_DECLARATION_STATEMENT);
                        if (mappingStore.isSrcMapped(srcInput) || mappingStore.isDstMapped(dstInput))
                            continue;
                        break;
                    case RENAME_PARAMETER:
                        eligible = !renameVariableRefactoring.isInsideExtractedOrInlinedMethod();
                        if (eligible)
                            for (AbstractCodeMapping abstractCodeMapping : renameVariableRefactoring.getReferences())
                                if (abstractCodeMapping instanceof LeafMapping && !inOtherFiles(abstractCodeMapping.getFragment1(), abstractCodeMapping.getFragment2()))
                                    findVariablesAndMatch(TreeUtilFunctions.findByLocationInfo(srcTree, abstractCodeMapping.getFragment1().getLocationInfo(), LANG1), TreeUtilFunctions.findByLocationInfo(dstTree, abstractCodeMapping.getFragment2().getLocationInfo(), LANG2), renameVariableRefactoring, mappingStore, LANG1, LANG2);
                        break;
                    case RENAME_VARIABLE:
                        Set<AbstractCodeMapping> references = renameVariableRefactoring.getReferences();
//                        findVariablesAndMatch(srcInput, dstInput, renameVariableRefactoring.getOriginalVariable().getVariableName(), renameVariableRefactoring.getRenamedVariable().getVariableName());

                        for (AbstractCodeMapping abstractCodeMapping : references) {
                            if (((RenameVariableRefactoring) refactoring).isInsideExtractedOrInlinedMethod() &&
                                    multipleInstancesWithSameDescription(refactoringList,((RenameVariableRefactoring) refactoring).getOperationBefore(),((RenameVariableRefactoring) refactoring).getOperationAfter())) {
                                eligible = false;
                            }
                            if (eligible) {
                                if (abstractCodeMapping instanceof LeafMapping && !inOtherFiles(abstractCodeMapping.getFragment1(), abstractCodeMapping.getFragment2())) {
                                    findVariablesAndMatch(TreeUtilFunctions.findByLocationInfo(srcTree, abstractCodeMapping.getFragment1().getLocationInfo(), LANG1), TreeUtilFunctions.findByLocationInfo(dstTree, abstractCodeMapping.getFragment2().getLocationInfo(), LANG2), renameVariableRefactoring, mappingStore, LANG1, LANG2);
                                }
                            }
                        }
                        eligible = false;
                        break;
                    case PARAMETERIZE_VARIABLE:
                        eligible = !renameVariableRefactoring.isInsideExtractedOrInlinedMethod();

                        if (!eligible)
                            break;
                        while (srcInput != null && !TreeUtilFunctions.isStatement(srcInput.getType().name, LANG1)) {
                            if (srcInput.getType() == null) break;
                            srcInput = srcInput.getParent();
                        }
                        if (srcInput == null) continue;
                        if (TreeUtilFunctions.isStatement(srcInput.getType().name, LANG1)){
                            new LeafMatcher(LANG1, LANG2).match(srcInput,dstInput,mappingStore);
                        }
                        eligible = false;
                        break;
                    case LOCALIZE_PARAMETER:
                        eligible = !renameVariableRefactoring.isInsideExtractedOrInlinedMethod();
                        if (!eligible)
                            break;
                        while (dstInput != null && !TreeUtilFunctions.isStatement(dstInput.getType().name, LANG2) ) {
                            if (dstInput.getType() == null) break;
                            dstInput = dstInput.getParent();
                        }
                        if (dstInput == null) continue;
                        if (TreeUtilFunctions.isStatement(dstInput.getType().name, LANG2)){
                            new LeafMatcher(LANG1, LANG2).match(srcInput,dstInput,mappingStore);
                        }
                        eligible = false;
                        break;
                    default:
                        eligible = false;
                }
                if (eligible) new LeafMatcher(LANG1, LANG2).match(
                        srcInput,
                        dstInput,
                        mappingStore);
            }
            else if (refactoring instanceof ModifyClassAnnotationRefactoring)
            {
                ModifyClassAnnotationRefactoring modifiedAnnotationRefactoring = (ModifyClassAnnotationRefactoring) refactoring;
                if (sameSimpleTypeName(modifiedAnnotationRefactoring.getAnnotationBefore(), modifiedAnnotationRefactoring.getAnnotationAfter()))
                    processModifiedAnnotation(srcTree, dstTree, mappingStore, modifiedAnnotationRefactoring.getAnnotationBefore(), modifiedAnnotationRefactoring.getAnnotationAfter());
            }
            else if (refactoring instanceof ModifyMethodAnnotationRefactoring)
            {
                ModifyMethodAnnotationRefactoring modifiedAnnotationRefactoring = (ModifyMethodAnnotationRefactoring) refactoring;
                if (sameSimpleTypeName(modifiedAnnotationRefactoring.getAnnotationBefore(), modifiedAnnotationRefactoring.getAnnotationAfter()))
                    processModifiedAnnotation(srcTree, dstTree, mappingStore, modifiedAnnotationRefactoring.getAnnotationBefore(), modifiedAnnotationRefactoring.getAnnotationAfter());
            }
            else if (refactoring instanceof ModifyAttributeAnnotationRefactoring)
            {
                ModifyAttributeAnnotationRefactoring modifiedAnnotationRefactoring = (ModifyAttributeAnnotationRefactoring) refactoring;
                if (sameSimpleTypeName(modifiedAnnotationRefactoring.getAnnotationBefore(), modifiedAnnotationRefactoring.getAnnotationAfter()))
                    processModifiedAnnotation(srcTree, dstTree, mappingStore, modifiedAnnotationRefactoring.getAnnotationBefore(), modifiedAnnotationRefactoring.getAnnotationAfter());
            }
            else if (refactoring instanceof ModifyVariableAnnotationRefactoring)
            {
                ModifyVariableAnnotationRefactoring modifiedAnnotationRefactoring = (ModifyVariableAnnotationRefactoring) refactoring;
                if (sameSimpleTypeName(modifiedAnnotationRefactoring.getAnnotationBefore(), modifiedAnnotationRefactoring.getAnnotationAfter()))
                    processModifiedAnnotation(srcTree, dstTree, mappingStore, modifiedAnnotationRefactoring.getAnnotationBefore(), modifiedAnnotationRefactoring.getAnnotationAfter());
            }
            else if (refactoring instanceof MoveAnnotationRefactoring moveAnnotationRefactoring)
            {
                processModifiedAnnotation(srcTree, dstTree, mappingStore, moveAnnotationRefactoring.getOriginalAnnotation(), moveAnnotationRefactoring.getMovedAnnotation());
            }
            else if (refactoring instanceof RenameAttributeRefactoring) {
                RenameAttributeRefactoring renameAttributeRefactoring = (RenameAttributeRefactoring) refactoring;
                String originalName = renameAttributeRefactoring.getOriginalAttribute().getName();
                String renamedName = renameAttributeRefactoring.getRenamedAttribute().getName();
                for (AbstractCodeMapping reference : renameAttributeRefactoring.getReferences()) {
                    List<LeafMapping> subExpressionMappings = reference.getSubExpressionMappings();
                    for (LeafMapping subExpressionMapping : subExpressionMappings) {
                        if (inOtherFiles(subExpressionMapping.getFragment1(), subExpressionMapping.getFragment2()))
                            continue;
                        //the names of the renamed attribute, while the other sub-expressions of the reference are matched with the reference,
                        //i.e., use_mmap -> load_mode, but not model == other.model, in return model == other.model && use_mmap == other.use_mmap;
                        if (!subExpressionMapping.getFragment1().getString().equals(originalName) || !subExpressionMapping.getFragment2().getString().equals(renamedName))
                            continue;
                        Constants LANG1 = new Constants(subExpressionMapping.getFragment1().getLocationInfo().getFilePath());
                        Constants LANG2 = new Constants(subExpressionMapping.getFragment2().getLocationInfo().getFilePath());
                        //the name of a member is a field identifier in C++, i.e., use_mmap in mparams.use_mmap
                        Tree srcSimpleName = TreeUtilFunctions.findByLocationInfo(srcTree, subExpressionMapping.getFragment1().getLocationInfo(), LANG1, LANG1.SIMPLE_NAME, LANG1.FIELD_IDENTIFIER);
                        Tree dstSimpleName = TreeUtilFunctions.findByLocationInfo(dstTree, subExpressionMapping.getFragment2().getLocationInfo(), LANG2, LANG2.SIMPLE_NAME, LANG2.FIELD_IDENTIFIER);
                        if (srcSimpleName != null && dstSimpleName != null)
                            optimizationData.getSubtreeMappings().addMapping(srcSimpleName,dstSimpleName);
                    }
                    matchRenamedAttributeAccesses(srcTree, dstTree, reference, originalName, renamedName, mappingStore);
                }
            }
            else if (refactoring instanceof ExtractTypeAliasRefactoring extractTypeAliasRefactoring) {
                processExtractTypeAlias(srcTree, dstTree, mappingStore, extractTypeAliasRefactoring);
            }
            else if (refactoring instanceof InvertConditionRefactoring) {
                InvertConditionRefactoring invertConditionRefactoring = (InvertConditionRefactoring) refactoring;
                if (inOtherFiles(invertConditionRefactoring.getOriginalConditional(), invertConditionRefactoring.getInvertedConditional())) continue;
                Constants LANG1 = new Constants(invertConditionRefactoring.getOriginalConditional().getLocationInfo().getFilePath());
                Constants LANG2 = new Constants(invertConditionRefactoring.getInvertedConditional().getLocationInfo().getFilePath());
                Tree srcSubTree = TreeUtilFunctions.findByLocationInfo(srcTree,invertConditionRefactoring.getOriginalConditional().getLocationInfo(),LANG1);
                Tree dstSubTree = TreeUtilFunctions.findByLocationInfo(dstTree,invertConditionRefactoring.getInvertedConditional().getLocationInfo(),LANG2);
//                new CompositeMatcher(invertConditionRefactoring.getOriginalConditional(), )
                new GeneralMatcher(
                        invertConditionRefactoring.getOriginalConditional(),
                        invertConditionRefactoring.getInvertedConditional(), LANG1, LANG2)
                        .match(srcSubTree,dstSubTree,mappingStore);
            }
        }

    }

    //the operator between two sub-conditions of a merged conditional, which are adjacent in the conditional they are merged into, and joined by the same operator,
    //i.e., the && of if(node.getNameDeclaration() != null && previousNameType == null) merged into
    //if(node.getNameDeclaration() != null && previousNameType == null && node.getNameDeclaration().getNode() instanceof TypeNode) (pmd 8cb053b7 ClassTypeResolver.java)
    private void matchOperatorsBetweenSubConditions(Tree srcTree, Tree dstTree, List<LeafMapping> subExpressionMappings, ExtendedMultiMappingStore mappingStore) {
        Constants LANG1 = new Constants(srcPath);
        Constants LANG2 = new Constants(dstPath);
        List<Tree[]> subConditions = new ArrayList<>();
        for (LeafMapping subExpressionMapping : subExpressionMappings) {
            if (!subExpressionMapping.getFragment1().getLocationInfo().getFilePath().equals(srcPath) || !subExpressionMapping.getFragment2().getLocationInfo().getFilePath().equals(dstPath))
                continue;
            Tree srcSubCondition = TreeUtilFunctions.findByLocationInfo(srcTree, subExpressionMapping.getFragment1().getLocationInfo(), LANG1);
            Tree dstSubCondition = TreeUtilFunctions.findByLocationInfo(dstTree, subExpressionMapping.getFragment2().getLocationInfo(), LANG2);
            if (srcSubCondition != null && dstSubCondition != null && srcSubCondition.getParent() != null && dstSubCondition.getParent() != null)
                subConditions.add(new Tree[] {srcSubCondition, dstSubCondition});
        }
        for (Tree[] first : subConditions) {
            for (Tree[] second : subConditions) {
                Tree srcOperator = operatorBetween(first[0], second[0], LANG1);
                Tree dstOperator = operatorBetween(first[1], second[1], LANG2);
                if (srcOperator != null && dstOperator != null && srcOperator.getLabel().equals(dstOperator.getLabel()) &&
                        !mappingStore.isSrcMapped(srcOperator) && !mappingStore.isDstMapped(dstOperator))
                    mappingStore.addMapping(srcOperator, dstOperator);
            }
        }
    }

    //the operator between two operands of the same infix expression, the second following the first, i.e., a && b, or a && b && c with the extended operands
    private static Tree operatorBetween(Tree operand, Tree nextOperand, Constants LANG) {
        Tree infixExpression = operand.getParent();
        if (nextOperand.getParent() != infixExpression)
            return null;
        int index = infixExpression.getChildPosition(operand);
        if (index + 2 >= infixExpression.getChildren().size() || infixExpression.getChild(index + 2) != nextOperand)
            return null;
        Tree operator = infixExpression.getChild(index + 1);
        return operator.getType().name.equals(LANG.INFIX_EXPRESSION_OPERATOR) ? operator : null;
    }

    //the accesses of a renamed attribute the model replaced in a reference, i.e., this._roomId -> this.roomId in
    //this._roomId = eventTimelineSet.room ? eventTimelineSet.room.roomId : null; -> this.roomId = eventTimelineSet.room?.roomId ?? null; (matrix-js-sdk 17dc1bda event-timeline.js),
    //where the statements are not isostructural and the tree matcher pairs the name roomId of eventTimelineSet.room.roomId with the renamed attribute,
    //so the names of the renamed attribute are mapped, and the member name they displaced is mapped with the same member of the mapped member access
    private void matchRenamedAttributeAccesses(Tree srcTree, Tree dstTree, AbstractCodeMapping reference, String originalName, String renamedName, ExtendedMultiMappingStore mappingStore) {
        if (!reference.getFragment1().getLocationInfo().getFilePath().equals(srcPath) || !reference.getFragment2().getLocationInfo().getFilePath().equals(dstPath))
            return;
        gr.uom.java.xmi.Constants MODEL_LANG1 = PathFileUtils.getLang(srcPath);
        gr.uom.java.xmi.Constants MODEL_LANG2 = PathFileUtils.getLang(dstPath);
        Constants LANG1 = new Constants(srcPath);
        Constants LANG2 = new Constants(dstPath);
        for (Replacement replacement : reference.getReplacements()) {
            if (!replacement.getBefore().equals(MODEL_LANG1.THIS_DOT + originalName) || !replacement.getAfter().equals(MODEL_LANG2.THIS_DOT + renamedName))
                continue;
            List<LeafExpression> expressions1 = reference.getFragment1().findExpression(replacement.getBefore());
            List<LeafExpression> expressions2 = reference.getFragment2().findExpression(replacement.getAfter());
            if (expressions1.size() != 1 || expressions2.size() != 1)
                continue;
            Tree access1 = TreeUtilFunctions.findByLocationInfo(srcTree, expressions1.get(0).getLocationInfo(), LANG1);
            Tree access2 = TreeUtilFunctions.findByLocationInfo(dstTree, expressions2.get(0).getLocationInfo(), LANG2);
            if (access1 == null || access2 == null || access1.isLeaf() || access2.isLeaf())
                continue;
            Tree name1 = access1.getChild(access1.getChildren().size() - 1);
            Tree name2 = access2.getChild(access2.getChildren().size() - 1);
            if (!name1.isLeaf() || !name2.isLeaf() || !name1.getLabel().equals(originalName) || !name2.getLabel().equals(renamedName))
                continue;
            Set<Tree> dsts1 = mappingStore.getDsts(name1);
            if (dsts1 != null && dsts1.contains(name2))
                continue;
            Set<Tree> srcs2 = mappingStore.getSrcs(name2);
            List<Tree> displaced = srcs2 == null ? List.of() : new ArrayList<>(srcs2);
            if (dsts1 != null)
                for (Tree dst : new ArrayList<>(dsts1))
                    mappingStore.removeMapping(name1, dst);
            for (Tree src : displaced)
                mappingStore.removeMapping(src, name2);
            mappingStore.addMapping(name1, name2);
            for (Tree src : displaced)
                matchMemberNameWithinMappedParent(src, mappingStore);
        }
    }

    //the member name with the same label and position in the member access its own member access is mapped with
    private static void matchMemberNameWithinMappedParent(Tree name1, ExtendedMultiMappingStore mappingStore) {
        Tree parent1 = name1.getParent();
        if (parent1 == null || mappingStore.isSrcMapped(name1) || !mappingStore.isSrcMapped(parent1))
            return;
        for (Tree parent2 : mappingStore.getDsts(parent1)) {
            if (!parent2.getType().name.equals(parent1.getType().name) || parent2.getChildren().size() != parent1.getChildren().size())
                continue;
            Tree name2 = parent2.getChild(parent1.getChildPosition(name1));
            if (name2.isLeaf() && name2.getType().name.equals(name1.getType().name) && name2.getLabel().equals(name1.getLabel()) && !mappingStore.isDstMapped(name2)) {
                mappingStore.addMapping(name1, name2);
                return;
            }
        }
    }

    //the name of a declared variable, the first node labeled with it, i.e., the last child of a Java VariableDeclarationFragment,
    //but the first child of a Python typed parameter kind: AnalysisKind, whose last child is the type
    private static Tree variableName(Tree declaration, String name) {
        for (Tree t : declaration.preOrder()) {
            if (t.getLabel().equals(name)) {
                return t;
            }
        }
        return null;
    }

    //the refactoring elements are in other files than the matched trees, i.e., a variable renamed in a method of another file
    private boolean inOtherFiles(LocationInfoProvider before, LocationInfoProvider after) {
        return !before.getLocationInfo().getFilePath().equals(srcPath) || !after.getLocationInfo().getFilePath().equals(dstPath);
    }

    //the same method extracted (inlined) more than once from (to) the same method has an instance per call site, whose argument mappings are ambiguous
    //when an expression is mapped to the arguments of more than one call, or the arguments of a call are mapped by more than one instance,
    //i.e., the identical calls of the extracted method, but distinct, i.e., _problem_page(GITHUB_FAILED, ...) and _problem_page(STATE_EXPIRED, ...)
    static boolean ambiguousArgumentMappings(List<Refactoring> refactoringList, Refactoring refactoring) {
        if(!multipleInstancesWithSameDescription(refactoringList, refactoring))
            return false;
        Map<LocationInfo, Set<LocationInfo>> targets = new HashMap<>();
        for(AbstractCodeMapping mapping : argumentMappings(refactoring)) {
            targets.computeIfAbsent(mapping.getFragment1().getLocationInfo(), k -> new HashSet<>()).add(mapping.getFragment2().getLocationInfo());
        }
        Set<LocationInfo> ownTargets = new HashSet<>();
        for(Set<LocationInfo> set : targets.values()) {
            if(set.size() > 1)
                return true;
            ownTargets.addAll(set);
        }
        for(Refactoring r : refactoringList) {
            if(r != refactoring && r.toString().equals(refactoring.toString())) {
                for(AbstractCodeMapping mapping : argumentMappings(r)) {
                    if(ownTargets.contains(mapping.getFragment2().getLocationInfo()))
                        return true;
                }
            }
        }
        return false;
    }

    private static List<AbstractCodeMapping> argumentMappings(Refactoring refactoring) {
        if(refactoring instanceof ExtractOperationRefactoring extract)
            return extract.getArgumentMappings();
        if(refactoring instanceof InlineOperationRefactoring inline)
            return inline.getArgumentMappings();
        return List.of();
    }

    private static boolean multipleInstancesWithSameDescription(List<Refactoring> refactoringList, Refactoring refactoring) {
        int count = 0;
        for (Refactoring r : refactoringList) {
            if(r.toString().equals(refactoring.toString()))
                count++;
        }
        return count > 1;
    }
    private boolean multipleInstancesWithSameDescription(List<Refactoring> refactoringList, VariableDeclarationContainer operationBefore, VariableDeclarationContainer operationAfter) {
        int counter1 = 0;
        int counter2 = 0;
        for (Refactoring r : refactoringList) {
            if (r.getRefactoringType().equals(RefactoringType.EXTRACT_OPERATION))
            {
                if (((ExtractOperationRefactoring)r).getExtractedOperation().equals(operationAfter))
                    counter1++;
            }
            else if (r.getRefactoringType().equals(RefactoringType.INLINE_OPERATION))
            {
                if (((InlineOperationRefactoring)r).getInlinedOperation().equals(operationBefore))
                    counter2++;
            }
        }
        return (counter1 > 1 || counter2 > 1);
    }

    //the same annotation, or the same annotation with a changed qualifier, i.e., the Python decorators @app.get("/") -> @application.get("/")
    private static boolean sameSimpleTypeName(UMLAnnotation annotationBefore, UMLAnnotation annotationAfter) {
        String typeName1 = annotationBefore.getTypeName();
        String typeName2 = annotationAfter.getTypeName();
        return typeName1.substring(typeName1.lastIndexOf('.') + 1).equals(typeName2.substring(typeName2.lastIndexOf('.') + 1));
    }

    private static void processModifiedAnnotation(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore, UMLAnnotation annotationBefore, UMLAnnotation annotationAfter) {
        Constants LANG1 = new Constants(annotationBefore.getLocationInfo().getFilePath());
        Constants LANG2 = new Constants(annotationAfter.getLocationInfo().getFilePath());
        Tree srcAnnotationTree = TreeUtilFunctions.findByLocationInfo(srcTree, annotationBefore.getLocationInfo(),LANG1);
        Tree dstAnnotationTree = TreeUtilFunctions.findByLocationInfo(dstTree, annotationAfter.getLocationInfo(),LANG2);
        if (srcAnnotationTree != null && dstAnnotationTree != null) {
            new BasicTreeMatcher(LANG1, LANG2).match(srcAnnotationTree,dstAnnotationTree, mappingStore);
            Helpers.matchAttributeLists(srcAnnotationTree, dstAnnotationTree, LANG1, LANG2, mappingStore);
            //the annotation that is the only modifier, found by its location as the modifiers, i.e., @Test -> @Test(expected = Exception::class) in Kotlin
            if (srcAnnotationTree.getType().name.equals(LANG1.MODIFIERS) && dstAnnotationTree.getType().name.equals(LANG2.MODIFIERS) &&
                    srcAnnotationTree.getChildren().size() == 1 && dstAnnotationTree.getChildren().size() == 1 && srcAnnotationTree.getChild(0).hasSameType(dstAnnotationTree.getChild(0)))
                mappingStore.addMapping(srcAnnotationTree.getChild(0), dstAnnotationTree.getChild(0));
        }
        mappingStore.addMapping(srcAnnotationTree,dstAnnotationTree);
    }

    private static boolean mappedNestedStatements(Tree srcRef, Tree dstRef, Tree srcStatement, Tree dstStatement, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        Tree nested1 = nestedStatement(srcRef, srcStatement, LANG1);
        Tree nested2 = nestedStatement(dstRef, dstStatement, LANG2);
        if (nested1 == null && nested2 == null)
            return true;
        if (nested1 == null || nested2 == null)
            return false;
        Set<Tree> dsts = mappingStore.getDsts(nested1);
        return dsts != null && dsts.contains(nested2);
    }

    //the innermost statement nested in the given statement that contains the reference, i.e., val task = result.data in the lambda body of
    //tasksRepository.getTask(taskId).let { result -> if (result is Success) { val task = result.data ... } }
    private static Tree nestedStatement(Tree ref, Tree statement, Constants LANG) {
        for (Tree current = ref; current != null && current != statement; current = current.getParent()) {
            Tree parent = current.getParent();
            if (parent != null && (parent.getType().name.equals(LANG.STATEMENTS) || parent.getType().name.equals(LANG.BLOCK))) {
                return current;
            }
        }
        return null;
    }

    private void findVariablesAndMatch(Tree srcStatement, Tree dstStatement, RenameVariableRefactoring refactoring, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        String originalVariableName = refactoring.getOriginalVariable().getVariableName();
        String renamedVariableName = refactoring.getRenamedVariable().getVariableName();
        List<Tree> srcRefs = TreeUtilFunctions.findVariable(srcStatement,originalVariableName,LANG1);
        List<Tree> dstRefs = TreeUtilFunctions.findVariable(dstStatement,renamedVariableName,LANG2);
        if (srcRefs == null || dstRefs == null) return;
        //the new name that is matched with the same name of the old statement is not a renamed reference, i.e., leakTrace of
        //DisplayLeakAdapter(context, leak.leakTrace, title) -> DisplayLeakAdapter(context, leakTrace, title), where leak is renamed to leakTrace
        dstRefs.removeIf(dstRef -> matchedWithUseOfSameName(srcStatement, dstRef, refactoring.getOperationBefore(), mappingStore, LANG1));
        if (srcRefs.size() == 1 && dstRefs.size() == 1)
            addVariableMapping(srcRefs.get(0), dstRefs.get(0), originalVariableName, renamedVariableName, LANG1, LANG2);
        else{
            if (srcRefs.size() == dstRefs.size())
            {
                for (int i = 0; i < srcRefs.size(); i++) {
                    addVariableMapping(srcRefs.get(i), dstRefs.get(i), originalVariableName, renamedVariableName, LANG1, LANG2);
                }
            }
            else {
                //TODO: Begin with the one with fewer occurrences, find the match with the exact same parent type
                //each reference is matched once, and only with a reference of the same nested statement mapping, i.e., the references inside the statements
                //of detectedLeaks.forEach { detectedLeak -> ... } -> applicationLeaks.forEach { applicationLeak -> ... } are matched only if their statements are mapped
                Set<Tree> matchedDstRefs = new HashSet<>();
                for (Tree srcRef : srcRefs) {
                    for (Tree dstRef : dstRefs) {
                        if (!matchedDstRefs.contains(dstRef) && srcRef.getParent() != null && dstRef.getParent() != null &&
                                srcRef.getParent().getType().name.equals(dstRef.getParent().getType().name) &&
                                mappedNestedStatements(srcRef, dstRef, srcStatement, dstStatement, mappingStore, LANG1, LANG2)) {
                            addVariableMapping(srcRef, dstRef, originalVariableName, renamedVariableName, LANG1, LANG2);
                            matchedDstRefs.add(dstRef);
                            break;
                        }
                    }
                }

            }
        }

    }

    //the declaration of another variable with the new name is not a use, i.e., deferredElements = deferredElementsBuilder.build(); -> return deferredElements.build();
    private static boolean matchedWithUseOfSameName(Tree srcStatement, Tree dstRef, VariableDeclarationContainer operationBefore, ExtendedMultiMappingStore mappingStore, Constants LANG1) {
        Set<Tree> srcs = mappingStore.getSrcs(dstRef);
        if (srcs == null) return false;
        for (Tree src : srcs) {
            if (src.getLabel().equals(dstRef.getLabel()) && src.getPos() >= srcStatement.getPos() && src.getEndPos() <= srcStatement.getEndPos() &&
                    !isDeclaredName(src, operationBefore, LANG1)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isDeclaredName(Tree name, VariableDeclarationContainer operation, Constants LANG) {
        for (VariableDeclaration declaration : operation.getAllVariableDeclarations()) {
            if (declaration.getVariableName().equals(name.getLabel())) {
                Tree declarationTree = TreeUtilFunctions.findByLocationInfo(name, declaration.getLocationInfo(), LANG);
                if (declarationTree != null && variableName(declarationTree, name.getLabel()) == name) {
                    return true;
                }
            }
        }
        return false;
    }

    //the keyword of a keyword argument named after the renamed variable is renamed too, i.e., alphabet=alphabet -> sample_space=sample_space
    private void addVariableMapping(Tree srcRef, Tree dstRef, String originalVariableName, String renamedVariableName, Constants LANG1, Constants LANG2) {
        optimizationData.getSubtreeMappings().addMapping(srcRef, dstRef);
        Tree argument1 = srcRef.getParent();
        Tree argument2 = dstRef.getParent();
        if (argument1 != null && argument2 != null && argument1.getType().name.equals(LANG1.KEYWORD_ARGUMENT) && argument2.getType().name.equals(LANG2.KEYWORD_ARGUMENT)) {
            Tree keyword1 = argument1.getChild(0);
            Tree keyword2 = argument2.getChild(0);
            if (keyword1 != srcRef && keyword2 != dstRef && keyword1.getType().name.equals(LANG1.KEYWORD_IDENTIFIER) && keyword2.getType().name.equals(LANG2.KEYWORD_IDENTIFIER) &&
                    keyword1.getLabel().equals(originalVariableName) && keyword2.getLabel().equals(renamedVariableName)) {
                optimizationData.getSubtreeMappings().addMapping(keyword1, keyword2);
            }
        }
    }

    //the inline type is matched with the type of the type alias it is extracted to, instead of the name of the type alias replacing it: an inline object type
    //member by member with the object type of the type alias, i.e., { options: PlanningSessionOptions; canPlan: boolean; ... } -> type OptionsListProps =
    //{ options: PlanningSessionOptions; canPlan: boolean; viewerId: string; ... }, where OptionsListProps is the new type of the parameter (NikolAI pull request 271
    //PlanningSessionOptions.tsx L23 -> R23), and any other type with the same aliased type, i.e., -> Tuple[np.ndarray, Dict[str, float], Dict[str, Any]] ->
    //DataSourceAssignerResult: TypeAlias = Tuple[np.ndarray, Dict[str, float], Dict[str, Any]] (PyReactSim 449cdee0 source_utils.py L30 -> R17);
    //the aliased type is matched once, with the first type replaced by the type alias
    private void processExtractTypeAlias(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore, ExtractTypeAliasRefactoring refactoring) {
        UMLTypeDeclaration typeAlias = refactoring.getExtractedTypeAlias();
        if (!typeAlias.getLocationInfo().getFilePath().equals(dstPath) || refactoring.getTypeChanges().isEmpty()) return;
        UMLType inlineType = ExtractTypeAliasRefactoring.originalType(refactoring.getTypeChanges().iterator().next());
        if (inlineType == null || inlineType.getLocationInfo() == null || !inlineType.getLocationInfo().getFilePath().equals(srcPath)) return;
        Constants LANG1 = new Constants(srcPath);
        Constants LANG2 = new Constants(dstPath);
        if (typeAlias instanceof UMLClass) {
            Tree srcType = TreeUtilFunctions.findByLocationInfo(srcTree, inlineType.getLocationInfo(), LANG1, LANG1.OBJECT_TYPE);
            Tree dstDeclaration = TreeUtilFunctions.findByLocationInfo(dstTree, typeAlias.getLocationInfo(), LANG2, LANG2.TYPE_ALIAS_DECLARATION);
            if (srcType == null || dstDeclaration == null) return;
            Tree dstType = TreeUtilFunctions.findFirstByType(dstDeclaration, LANG2.OBJECT_TYPE);
            if (dstType == null) return;
            for (Tree mappedType : new ArrayList<>(mappingStore.getDsts(srcType) != null ? mappingStore.getDsts(srcType) : Set.of())) {
                mappingStore.removeMapping(srcType, mappedType);
            }
            new ObjectTypeMatcher(LANG1, LANG2).match(srcType, dstType, mappingStore);
            return;
        }
        Tree srcType = TreeUtilFunctions.findByLocationInfo(srcTree, inlineType.getLocationInfo(), LANG1);
        Tree dstDeclaration = TreeUtilFunctions.findByLocationInfo(dstTree, typeAlias.getLocationInfo(), LANG2);
        if (srcType == null || dstDeclaration == null) return;
        Tree dstType = null;
        for (Tree descendant : dstDeclaration.getDescendants()) {
            if (descendant.isIsomorphicTo(srcType)) {
                dstType = descendant;
                break;
            }
        }
        if (dstType == null || mappingStore.isDstMapped(dstType)) return;
        for (Tree srcNode : srcType.preOrder()) {
            for (Tree mappedNode : new ArrayList<>(mappingStore.getDsts(srcNode) != null ? mappingStore.getDsts(srcNode) : Set.of())) {
                mappingStore.removeMapping(srcNode, mappedNode);
            }
        }
        mappingStore.addMappingRecursively(srcType, dstType);
    }

    static boolean involvesMultipleClasses(Refactoring refactoring) {
        return refactoring.getInvolvedClassesBeforeRefactoring().size() > 1 || refactoring.getInvolvedClassesAfterRefactoring().size() > 1;
    }

    private List<Refactoring> getClassDiffRefactorings(UMLClassBaseDiff classDiff, List<Refactoring> modelDiffRefactorings) {
        List<Refactoring> classDiffRefactorings = new ArrayList<>();
        for (Refactoring modelDiffRefactoring : modelDiffRefactorings) {
            Set<ImmutablePair<String, String>> involvedClassesBeforeRefactoring = modelDiffRefactoring.getInvolvedClassesBeforeRefactoring();
            Set<ImmutablePair<String, String>> involvedClassesAfterRefactoring = modelDiffRefactoring.getInvolvedClassesAfterRefactoring();
            if (involvesMultipleClasses(modelDiffRefactoring)) continue; //Must extend the logic to work for cases with more than one involving classes such as ExtractAndMoveMethodRefactoring
            UMLClass umlClassBefore = classDiff.getOriginalClass();
            UMLClass umlClassAfter = classDiff.getNextClass();
            ImmutablePair<String, String> refactoringClassBefore = involvedClassesBeforeRefactoring.iterator().next();
            ImmutablePair<String, String> refactoringClassAfter = involvedClassesAfterRefactoring.iterator().next();
            if (umlClassBefore.getLocationInfo().getFilePath().equals(refactoringClassBefore.getLeft())
                    || umlClassAfter.getLocationInfo().getFilePath().equals(refactoringClassAfter.getLeft())) {
                String refactoringClassNameBefore = refactoringClassBefore.getRight();
                String refactoringClassNameAfter = refactoringClassAfter.getRight();
                // Relied on || in order to ascertain at least one class involves (handling move to anonymous and vice versa)
                boolean isNameMatching = refactoringClassNameBefore.equals(umlClassBefore.getName()) || refactoringClassNameAfter.equals(umlClassAfter.getName());
                //the code moved between module-level statements and functions, and a nested function inlined to the function declaring it, have the module name as class name,
                //i.e., mockGlobal() inlined to createSchemaFetch in module createSchemaFetch.__module__, and so do the functions whose type is extracted to a type alias,
                //i.e., PlanningSessionOptionsList in module PlanningSessionOptions.__module__
                if ((modelDiffRefactoring instanceof MoveCodeRefactoring || modelDiffRefactoring instanceof ExtractTypeAliasRefactoring ||
                        (modelDiffRefactoring instanceof InlineOperationRefactoring inline && inline.isInlinedToDeclaringOperation())) && umlClassBefore.isModule() && umlClassAfter.isModule()) {
                    isNameMatching = isNameMatching || refactoringClassNameBefore.equals(umlClassBefore.getPackageName()) || refactoringClassNameAfter.equals(umlClassAfter.getPackageName());
                }
                boolean bothInAnonymous = refactoringClassNameBefore.contains(umlClassBefore.getName()) && refactoringClassNameAfter.contains(umlClassAfter.getName());
                if (isNameMatching || bothInAnonymous)
                    classDiffRefactorings.add(modelDiffRefactoring);
            }

        }
        return classDiffRefactorings;
    }
}
