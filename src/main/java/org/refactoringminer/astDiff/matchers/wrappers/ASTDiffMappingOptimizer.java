package org.refactoringminer.astDiff.matchers.wrappers;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.matchers.Mapping;
import com.github.gumtreediff.tree.TreeContext;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.diff.StringDistance;
import org.refactoringminer.astDiff.matchers.statement.IgnoringCommentsLeafMatcher;
import org.refactoringminer.astDiff.matchers.statement.LeafMatcher;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.models.OptimizationData;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

import java.util.Map;
import java.util.Set;

/* Created by pourya on 2024-06-06*/
public class ASTDiffMappingOptimizer extends OptimizationAwareMatcher{
    final ASTDiff astDiff;
    final Map<String, TreeContext> parentContextMap;
    final Map<String, TreeContext> childContextMap;

    public ASTDiffMappingOptimizer(OptimizationData optimizationData, ASTDiff astDiff, Map<String, TreeContext> parentContextMap, Map<String, TreeContext> childContextMap) {
        super(optimizationData);
        this.astDiff = astDiff;
        this.parentContextMap = parentContextMap;
        this.childContextMap = childContextMap;
    }

    @Override
    void matchAndUpdateOptimizationStore(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
        processOptimization(astDiff, optimizationData, parentContextMap, childContextMap);

    }
    //adjacent string literals are a single string literal in the model, so a plain string is paired with the most similar part, i.e., 'a={}' -> 'a={}, ' 'b={}'
    private static Tree closestPart(Tree concatenated, Tree string) {
        Tree closest = null;
        int minDistance = Integer.MAX_VALUE;
        for (Tree part : concatenated.getChildren()) {
            int distance = StringDistance.editDistance(part.getLabel(), string.getLabel());
            if (distance < minDistance) {
                minDistance = distance;
                closest = part;
            }
        }
        return closest;
    }

    //the model maps a keyword argument by its value, i.e., vocab_size=vocab_size moved into the initializer of an extracted variable,
    //so the keyword arguments of mapped values with the same keyword are mapped too, unless the arguments are already mapped
    private void matchKeywordArguments(Tree srcValue, Tree dstValue, ExtendedMultiMappingStore store, ExtendedMultiMappingStore allMappings) {
        Tree srcArgument = keywordArgumentOfValue(srcValue, astDiff.LANG1);
        Tree dstArgument = keywordArgumentOfValue(dstValue, astDiff.LANG2);
        if (srcArgument != null && dstArgument != null && srcArgument.getChild(0).getLabel().equals(dstArgument.getChild(0).getLabel()) &&
                !allMappings.isSrcMapped(srcArgument) && !allMappings.isDstMapped(dstArgument)) {
            store.addMapping(srcArgument, dstArgument);
            store.addMapping(srcArgument.getChild(0), dstArgument.getChild(0));
            store.addMapping(srcArgument.getChild(1), dstArgument.getChild(1));
        }
    }

    private static Tree keywordArgumentOfValue(Tree value, Constants lang) {
        Tree argument = value.getParent();
        if (argument != null && argument.getType().name.equals(lang.KEYWORD_ARGUMENT) && argument.getChildren().size() == 3 &&
                argument.getChild(2) == value && argument.getChild(0).getType().name.equals(lang.KEYWORD_IDENTIFIER))
            return argument;
        return null;
    }

    private void processOptimization(ASTDiff input, OptimizationData optimizationData, Map<String, TreeContext> parentContextMap, Map<String, TreeContext> childContextMap) {
        Tree srcTree = input.src.getRoot();
        Tree dstTree = input.dst.getRoot();
        ExtendedMultiMappingStore lastStepMappingStore = new ExtendedMultiMappingStore(srcTree,dstTree,astDiff.LANG1,astDiff.LANG2);
        ExtendedMultiMappingStore sharedExtractedReturnedExpressionStore = new ExtendedMultiMappingStore(srcTree,dstTree,astDiff.LANG1,astDiff.LANG2);
        ExtendedMultiMappingStore sharedInlinedReturnedExpressionStore = new ExtendedMultiMappingStore(srcTree,dstTree,astDiff.LANG1,astDiff.LANG2);
        for (AbstractCodeMapping lastStepMapping : optimizationData.getLastStepMappings()) {
            if (lastStepMapping.getFragment1().getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.STRING_LITERAL)
                    && lastStepMapping.getFragment2().getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.STRING_LITERAL))
            {
                //Handles all string-literal cases (intra and inter file)
                Tree srcTotal = parentContextMap.get(lastStepMapping.getFragment1().getLocationInfo().getFilePath()).getRoot();
                Tree dstTotal = childContextMap.get(lastStepMapping.getFragment2().getLocationInfo().getFilePath()).getRoot();
                Tree srcStringLiteral = TreeUtilFunctions.findByLocationInfo(srcTotal, lastStepMapping.getFragment1().getLocationInfo(), astDiff.LANG1, astDiff.LANG1.STRING_LITERAL, astDiff.LANG1.RAW_STRING_LITERAL, astDiff.LANG1.CONCATENATED_STRING);
                Tree dstStringLiteral = TreeUtilFunctions.findByLocationInfo(dstTotal, lastStepMapping.getFragment2().getLocationInfo(), astDiff.LANG2, astDiff.LANG2.STRING_LITERAL, astDiff.LANG2.RAW_STRING_LITERAL, astDiff.LANG2.CONCATENATED_STRING);
                if (srcStringLiteral != null && dstStringLiteral != null) {
                    boolean concatenated1 = srcStringLiteral.getType().name.equals(astDiff.LANG1.CONCATENATED_STRING);
                    boolean concatenated2 = dstStringLiteral.getType().name.equals(astDiff.LANG2.CONCATENATED_STRING);
                    if (concatenated1 && concatenated2) {
                        if (TreeUtilFunctions.isIsomorphicTo(srcStringLiteral, dstStringLiteral))
                            input.getAllMappings().addMappingRecursively(srcStringLiteral, dstStringLiteral);
                        else {
                            new LeafMatcher(astDiff.LANG1, astDiff.LANG2).match(srcStringLiteral, dstStringLiteral, input.getAllMappings());
                            input.getAllMappings().addMapping(srcStringLiteral, dstStringLiteral);
                        }
                    }
                    else if (concatenated1)
                        input.getAllMappings().addMapping(closestPart(srcStringLiteral, dstStringLiteral), dstStringLiteral);
                    else if (concatenated2)
                        input.getAllMappings().addMapping(srcStringLiteral, closestPart(dstStringLiteral, srcStringLiteral));
                    //the content of a raw string is a child of it, i.e., r#"def foo [] {}"# of a test moved to the row #[case(r#"def foo [] {}"#)] of a parameterized test (nushell 6112446c)
                    else if (TreeUtilFunctions.isIsomorphicTo(srcStringLiteral, dstStringLiteral))
                        input.getAllMappings().addMappingRecursively(srcStringLiteral, dstStringLiteral);
                    else
                        input.getAllMappings().addMapping(srcStringLiteral, dstStringLiteral);
                }
                continue;
            }
            if (lastStepMapping.getFragment1().getLocationInfo().getFilePath().equals(input.getSrcPath()) && lastStepMapping.getFragment2().getLocationInfo().getFilePath().equals(input.getDstPath())) {
                Tree srcExp = TreeUtilFunctions.findByLocationInfo(srcTree, lastStepMapping.getFragment1().getLocationInfo(), astDiff.LANG1);
                Tree dstExp = TreeUtilFunctions.findByLocationInfo(dstTree, lastStepMapping.getFragment2().getLocationInfo(), astDiff.LANG2);
                if (srcExp == null || dstExp == null) continue;
                if (optimizationData.getLambdaMatchedExpressionMappings().contains(lastStepMapping)) {
                    completeUnmappedNodes(srcExp, dstExp, input.getAllMappings());
                    matchCalleesOfSwappedCalls(srcExp, input.getAllMappings());
                    continue;
                }
                if(Constants.isCrossLanguage(astDiff.LANG1, astDiff.LANG2)) {
                    JavaToKotlinMigration.handleLeafMapping(lastStepMappingStore, srcExp, dstExp, astDiff.LANG1, astDiff.LANG2, lastStepMapping.getRefactorings(), optimizationData.getDeferredFlattenings());
                }
                //the expression returned by an extracted method is shared by all its call sites, so its sources do not replace each other,
                //i.e., start == Character.MIN_VALUE in isStartMin() mapped with start == Character.MIN_VALUE for isStartMin()
                //and range.start == Character.MIN_VALUE for range.isStartMin() (commons-lang e66ad3dd)
                //and likewise, the expression returned by an inlined method is shared by all the expressions replacing its calls (commons-lang 13e38e1f)
                ExtendedMultiMappingStore overrideStore = optimizationData.getSharedExtractedReturnedExpressionMappings().contains(lastStepMapping) ? sharedExtractedReturnedExpressionStore :
                        optimizationData.getSharedInlinedReturnedExpressionMappings().contains(lastStepMapping) ? sharedInlinedReturnedExpressionStore : lastStepMappingStore;
                ExtendedMultiMappingStore store = needToOverride(input, srcExp, dstExp) ? overrideStore : input.getAllMappings();
                if (store == overrideStore)
                    new IgnoringCommentsLeafMatcher(astDiff.LANG1, astDiff.LANG2).match(srcExp, dstExp, overrideStore);
                else
                    new LeafMatcher(astDiff.LANG1, astDiff.LANG2).match(srcExp,dstExp,input.getAllMappings());
                //the value is the model's fragment on the source side for an extracted variable and on the destination side for an inlined one
                if (store.isSrcMapped(srcExp))
                    for (Tree dst : Set.copyOf(store.getDsts(srcExp)))
                        matchKeywordArguments(srcExp, dst, store, input.getAllMappings());
                if (store.isDstMapped(dstExp))
                    for (Tree src : Set.copyOf(store.getSrcs(dstExp)))
                        matchKeywordArguments(src, dstExp, store, input.getAllMappings());
            }
            else {
                //Inter-file optimizations
                TreeContext tc1 = parentContextMap.get(lastStepMapping.getFragment1().getLocationInfo().getFilePath());
                Tree t1 = TreeUtilFunctions.findByLocationInfo(tc1.getRoot(), lastStepMapping.getFragment1().getLocationInfo(), astDiff.LANG1);
                TreeContext tc2 = childContextMap.get(lastStepMapping.getFragment2().getLocationInfo().getFilePath());
                Tree t2 = TreeUtilFunctions.findByLocationInfo(tc2.getRoot(), lastStepMapping.getFragment2().getLocationInfo(), astDiff.LANG2);
                if (t1 == null || t2 == null) continue;
                new LeafMatcher(astDiff.LANG1, astDiff.LANG2).match(t1, t2, input.getAllMappings());
            }
        }
        ExtendedMultiMappingStore allMappings = input.getAllMappings();
        allMappings.replaceWithOptimizedMappings(lastStepMappingStore, sharedExtractedReturnedExpressionStore, sharedInlinedReturnedExpressionStore);
        allMappings.replaceWithOptimizedMappings(optimizationData.getSubtreeMappings());
    }

    //two nested calls that swapped places are matched by their nesting, so their callees are matched crosswise,
    //i.e., taskId?.let { viewModelScope.launch {...} } -> viewModelScope.launch { taskId?.let {...} }
    private void matchCalleesOfSwappedCalls(Tree srcExp, ExtendedMultiMappingStore allMappings) {
        for (Tree outer1 : srcExp.preOrder()) {
            Tree outer2 = matchedCall(outer1, allMappings, astDiff.LANG1, astDiff.LANG2);
            if (outer2 == null || outer1.getChild(0).isIsomorphicTo(outer2.getChild(0)))
                continue;
            for (Tree inner1 : outer1.getDescendants()) {
                Tree inner2 = matchedCall(inner1, allMappings, astDiff.LANG1, astDiff.LANG2);
                if (inner2 != null && outer2.getDescendants().contains(inner2) &&
                        outer1.getChild(0).isIsomorphicTo(inner2.getChild(0)) && inner1.getChild(0).isIsomorphicTo(outer2.getChild(0))) {
                    replaceMappings(outer1.getChild(0), inner2.getChild(0), allMappings);
                    replaceMappings(inner1.getChild(0), outer2.getChild(0), allMappings);
                    break;
                }
            }
        }
    }

    private static Tree matchedCall(Tree call1, ExtendedMultiMappingStore allMappings, Constants LANG1, Constants LANG2) {
        if (!call1.getType().name.equals(LANG1.METHOD_INVOCATION) || call1.getChildren().isEmpty() || allMappings.getDsts(call1) == null)
            return null;
        for (Tree call2 : allMappings.getDsts(call1))
            if (call2.getType().name.equals(LANG2.METHOD_INVOCATION) && !call2.getChildren().isEmpty())
                return call2;
        return null;
    }

    private static void replaceMappings(Tree src, Tree dst, ExtendedMultiMappingStore allMappings) {
        for (Tree node : src.preOrder())
            if (allMappings.getDsts(node) != null)
                for (Tree mapped : Set.copyOf(allMappings.getDsts(node)))
                    allMappings.removeMapping(node, mapped);
        for (Tree node : dst.preOrder())
            if (allMappings.getSrcs(node) != null)
                for (Tree mapped : Set.copyOf(allMappings.getSrcs(node)))
                    allMappings.removeMapping(mapped, node);
        allMappings.addMappingRecursively(src, dst);
    }

    //matches the nodes of the expressions as leaves, keeping only the mappings of nodes without a mapping
    private void completeUnmappedNodes(Tree srcExp, Tree dstExp, ExtendedMultiMappingStore allMappings) {
        ExtendedMultiMappingStore leafMappings = new ExtendedMultiMappingStore(astDiff.src.getRoot(), astDiff.dst.getRoot(), astDiff.LANG1, astDiff.LANG2);
        new IgnoringCommentsLeafMatcher(astDiff.LANG1, astDiff.LANG2).match(srcExp, dstExp, leafMappings);
        for (Mapping mapping : leafMappings) {
            if (!allMappings.isSrcMapped(mapping.first) && !allMappings.isDstMapped(mapping.second))
                allMappings.addMapping(mapping.first, mapping.second);
        }
    }

    private static boolean needToOverride(ASTDiff input, Tree srcExp, Tree dstExp) {
        if (!srcExp.isIsomorphicTo(dstExp)) return true;
        ExtendedMultiMappingStore allMappings = input.getAllMappings();
        Set<Tree> dsts = allMappings.getDsts(srcExp);
        if (dsts != null)
        {
            for (Tree dst : dsts)
                if (!srcExp.isIsomorphicTo(dst))
                    return true;
            return false;
        }
        Set<Tree> srcs = allMappings.getSrcs(dstExp);
        if (srcs != null) {
            for (Tree src : srcs) {
                if (!src.isIsomorphicTo(dstExp)) {
                    return true;
                }
                return false;
            }
        }
        return true;
    }
}
