package org.refactoringminer.astDiff.matchers.vanilla;

import com.github.gumtreediff.matchers.*;
import com.github.gumtreediff.matchers.heuristic.gt.DefaultPriorityTreeQueue;
import com.github.gumtreediff.matchers.heuristic.gt.GreedySubtreeMatcher;
import com.github.gumtreediff.matchers.heuristic.gt.PriorityTreeQueue;
import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.matchers.TreeMatcher;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

import java.util.*;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;

/* Created by pourya on 2023-06-14 2:10 p.m. */
public class MissingIdenticalNonAmbiguousSubtrees extends GreedySubtreeMatcher implements TreeMatcher {

    private final static boolean ONLY_JAVA_DOCS = false;
    private static final int DEFAULT_MIN_PRIORITY = 1;
    protected int minPriority = DEFAULT_MIN_PRIORITY;
    protected final Predicate<Mapping> acceptance;
    public final int tooAmbiguousThreshold = 5;
    private final Constants LANG1;
    private final Constants LANG2;
    //whether the model replaced the source subtree in a statement mapping, and the target subtree is outside the operations related to it,
    //i.e., calling or called by it, in which case it is not mapped to one of several identical subtrees
    private final BiPredicate<Tree, Tree> replacedElsewhere;

    public MissingIdenticalNonAmbiguousSubtrees(Constants LANG1, Constants LANG2, BiPredicate<Tree, Tree> replacedElsewhere) {
        this.acceptance = (m) -> isAcceptable(m.first, m.second);
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
        this.replacedElsewhere = replacedElsewhere;
    }

    private static final String DEFAULT_PRIORITY_CALCULATOR = "height";
    protected Function<Tree, Integer> priorityCalculator = PriorityTreeQueue
            .getPriorityCalculator(DEFAULT_PRIORITY_CALCULATOR);

    protected Tree src;
    protected Tree dst;
    protected ExtendedMultiMappingStore mappings;
    //the source subtrees containing a comment, the only subtrees in which onlyCommentsMappedWithin can hold
    private Set<Tree> srcTreesWithComments;

    @Override
    public void match(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
        this.src = src;
        this.dst = dst;
        this.mappings = mappingStore;
        this.srcTreesWithComments = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Tree tree : src.preOrder()) {
            if (isComment(tree)) {
                for (Tree ancestor = tree; ancestor != null && srcTreesWithComments.add(ancestor); ancestor = ancestor.getParent());
            }
        }

        var multiMappings = new MultiMappingStore();
        PriorityTreeQueue srcTrees = new DefaultPriorityTreeQueue(src, this.minPriority, this.priorityCalculator);
        PriorityTreeQueue dstTrees = new DefaultPriorityTreeQueue(dst, this.minPriority, this.priorityCalculator);

        while (!(srcTrees.isEmpty() || dstTrees.isEmpty())) {
            PriorityTreeQueue.synchronize(srcTrees, dstTrees);
            if (srcTrees.isEmpty() || dstTrees.isEmpty())
                break;

            var currentPrioritySrcTrees = srcTrees.pop();
            var currentPriorityDstTrees = dstTrees.pop();

            //only the subtrees with the same hash can be isomorphic, which are visited in the order of the subtrees of the same priority
            Map<Integer, List<Tree>> dstsByHash = new HashMap<>();
            for (var currentDst : currentPriorityDstTrees)
                dstsByHash.computeIfAbsent(currentDst.getMetrics().hash, k -> new ArrayList<>()).add(currentDst);
            Map<Tree, Boolean> dstMapped = new HashMap<>();
            for (var currentSrc : currentPrioritySrcTrees) {
                Boolean srcMapped = null;
                for (var currentDst : dstsByHash.getOrDefault(currentSrc.getMetrics().hash, List.of()))
                    if (TreeUtilFunctions.isIsomorphicTo(currentSrc, currentDst)) {
                        if (srcMapped == null)
                            srcMapped = mappingStore.isSrcMappedConsideringSubTrees(currentSrc);
                        boolean free = !srcMapped && !dstMapped.computeIfAbsent(currentDst, mappingStore::isDstMappedConsideringSubTrees);
                        if (free || onlyCommentsMappedWithin(currentSrc, currentDst))
                            multiMappings.addMapping(currentSrc, currentDst);
                    }
            }

            for (var t : currentPrioritySrcTrees)
                if (!multiMappings.hasSrc(t))
                    srcTrees.open(t);
            for (var t : currentPriorityDstTrees)
                if (!multiMappings.hasDst(t))
                    dstTrees.open(t);
        }

        filterMappings(multiMappings);
    }
    //the subtrees whose only mapped nodes are comments mapped to the comments at the same place in the other subtree,
    //i.e., the comment of if (x) { /* gzip header */ ... } mapped by the comment pairing, while the rest of the statement is identical and unmapped
    private boolean onlyCommentsMappedWithin(Tree src, Tree dst) {
        if (!srcTreesWithComments.contains(src))
            return false;
        //the subtrees are isomorphic, so their nodes are visited in pairs, and the walk stops at the first mapped node that is not a comment, usually the root
        Iterator<Tree> srcNodes = src.preOrder().iterator();
        Iterator<Tree> dstNodes = dst.preOrder().iterator();
        boolean comment = false;
        while (srcNodes.hasNext() && dstNodes.hasNext()) {
            Tree srcNode = srcNodes.next(), dstNode = dstNodes.next();
            boolean srcNodeMapped = mappings.isSrcMapped(srcNode), dstNodeMapped = mappings.isDstMapped(dstNode);
            if (!srcNodeMapped && !dstNodeMapped)
                continue;
            if (!isComment(srcNode) || !srcNodeMapped || !dstNodeMapped || !mappings.getDsts(srcNode).equals(Set.of(dstNode)) || !mappings.getSrcs(dstNode).equals(Set.of(srcNode)))
                return false;
            comment = true;
        }
        return comment;
    }

    private boolean isComment(Tree tree) {
        String type = tree.getType().name;
        return type.equals(LANG1.LINE_COMMENT) || type.equals(LANG1.BLOCK_COMMENT) || type.equals(LANG1.JAVA_DOC);
    }

    public void filterMappings(MultiMappingStore multiMappings) {
        List<Mapping> allAmbiguous = new ArrayList<>();
        Set<Tree> ignored = new HashSet<>();
        //the rank of each ambiguous subtree among the identical subtrees of its group in textual order
        Map<Tree, Integer> srcRanks = new HashMap<>();
        Map<Tree, Integer> dstRanks = new HashMap<>();
        Set<Tree> trees = new TreeSet<>(Comparator.comparingInt(Tree::getPos));
        trees.addAll(multiMappings.allMappedSrcs());
        for (var src : trees) {
            var isMappingUnique = false;
            if (tinyTrees(src,multiMappings,minPriority,LANG1))
                continue;
            if (multiMappings.isSrcUnique(src)) {
                var dst = multiMappings.getDsts(src).stream().findAny().get();
                if (multiMappings.isDstUnique(dst)) {
                    if (acceptance.test(new Mapping(src,dst)))
                        mappings.addMappingRecursively(src,dst);
                    else
                        addAcceptableDescendants(src, dst);
                    isMappingUnique = true;
                }
            }
            if (!isMappingUnique){
                Set<Tree> dsts = multiMappings.getDsts(src);
                boolean tooAmbiguous = false;
                if (dsts.size() > tooAmbiguousThreshold) {
                    Tree anyDst = dsts.stream().findAny().get();
                    Set<Tree> srcs = multiMappings.getSrcs(anyDst);
                    if (srcs.size() > tooAmbiguousThreshold) {
                        tooAmbiguous = true;
                    }
                }
                if (tooAmbiguous) continue;
            }
            if (!tinyTrees(src,multiMappings,minPriority,LANG1) && !(ignored.contains(src) || isMappingUnique))
            {
                //the pairs of one group of identical subtrees, which is handled once
                List<Mapping> ambiguousList = new ArrayList<>();
                var adsts = multiMappings.getDsts(src);
                var asrcs = multiMappings.getSrcs(multiMappings.getDsts(src).iterator().next());
                for (Tree asrc : asrcs)
                    for (Tree adst : adsts) {
                        ambiguousList.add(new Mapping(asrc, adst));
                    }
                ignored.addAll(asrcs);
                if (asrcs.size() == adsts.size()) {
                    //the order of the identical subtrees is preserved, when there are as many in the src as in the dst
                    rankInTextualOrder(asrcs, srcRanks);
                    rankInTextualOrder(adsts, dstRanks);
                }
                sortAndRetainBestMappings(ambiguousList, srcRanks, dstRanks);
                allAmbiguous.addAll(ambiguousList);
            }
        }
        //the parents of the ambiguous subtrees may be matched by the subtrees after them, which gives a subtree another match,
        //i.e., the same statements of two tests merged into one (InputSystem c1c9328f)
        sortAndRetainBestMappings(allAmbiguous, srcRanks, dstRanks);
    }

    private void sortAndRetainBestMappings(List<Mapping> ambiguousList, Map<Tree, Integer> srcRanks, Map<Tree, Integer> dstRanks) {
        //a list of fewer than two mappings is never compared, so the one-to-one mappings are not needed
        if (ambiguousList.size() > 1)
            ambiguousList.sort(new CustomTopDownMatcher.ExtendedFullMappingComparator(mappings.getMonoMappingStore(), srcRanks, dstRanks));
        // Select the best ambiguous mappings
        retainBestMapping(ambiguousList, new HashSet<>(), new HashSet<>());
    }

    //an identical subtree of a type that is not acceptable, i.e., an await expression, may contain identical subtrees of acceptable types, i.e., a method invocation
    private void addAcceptableDescendants(Tree src, Tree dst) {
        if (TreeUtilFunctions.isStatement(src.getType().name, LANG1) || src.getChildren().size() != dst.getChildren().size())
            return;
        //an invocation is only rejected in a different context (an argument vs. a receiver), which its parts share
        if (src.getType().name.equals(LANG1.METHOD_INVOCATION))
            return;
        if (!notBelongingToMethodWithTestAnnotation(src, LANG1) || !notBelongingToMethodWithTestAnnotation(dst, LANG2))
            return;
        for (int i = 0; i < src.getChildren().size(); i++) {
            Tree srcChild = src.getChild(i);
            Tree dstChild = dst.getChild(i);
            if (acceptance.test(new Mapping(srcChild, dstChild)))
                mappings.addMappingRecursively(srcChild, dstChild);
            else
                addAcceptableDescendants(srcChild, dstChild);
        }
    }

    private static void rankInTextualOrder(Set<Tree> trees, Map<Tree, Integer> ranks) {
        List<Tree> sorted = new ArrayList<>(trees);
        sorted.sort(Comparator.comparingInt(Tree::getPos));
        for (int i = 0; i < sorted.size(); i++)
            ranks.put(sorted.get(i), i);
    }

    private boolean isAcceptable(Tree src, Tree dst) {
        if (ONLY_JAVA_DOCS)
        {
            if (src.getType().name.equals(LANG1.JAVA_DOC))
                return true;
            return false;
        }
        boolean ret;
        if (src.getType().name.equals(LANG1.JAVA_DOC))
            return true;
        else {
            if (TreeUtilFunctions.isStatement(src.getType().name, LANG1) && !src.getType().name.equals(LANG1.BLOCK))
                if (src.getType().name.equals(LANG1.RETURN_STATEMENT) && src.getMetrics().height <= 2)
                    ret =  false;
                //the initializer of a for statement in C and C++, i.e., size_t i = 0;
                else if (src.getType().name.equals(LANG1.DECLARATION_STATEMENT) && src.getParent() != null && src.getParent().getType().name.equals(LANG1.FOR_STATEMENT))
                    ret =  false;
                else
                    ret =  true;
            else if (src.getType().name.equals(LANG1.METHOD_INVOCATION)) {
                if (!src.getParent().getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER) &&
                        dst.getParent().getType().name.equals(LANG2.METHOD_INVOCATION_RECEIVER)) ret = false;
                else if (src.getParent().getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER) &&
                        !dst.getParent().getType().name.equals(LANG2.METHOD_INVOCATION_RECEIVER)) ret = true;
                else{
                    ret = true;
                }
            } else if (src.getType().name.equals(LANG1.METHOD_INVOCATION_ARGUMENTS))
                ret = true;
            else if (src.getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER))
                ret =  true;
            else if (src.getType().name.equals(LANG1.INFIX_EXPRESSION))
                ret =  true;
            else if (src.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION))
                ret =  true;
            else if (src.getType().name.equals(LANG1.IMPORT_DECLARATION))
                ret = true;
            else if (TreeUtilFunctions.isPartOf(src, LANG1.JAVA_DOC))
                ret = true;
            else if(src.getType().name.equals(LANG1.LINE_COMMENT) || src.getType().name.equals(LANG1.BLOCK_COMMENT))
                ret = true;
            else {
                ret = false;
            }
        }
        if (!ret) return false;
        if (notBelongingToMethodWithTestAnnotation(src, LANG1) && notBelongingToMethodWithTestAnnotation(dst, LANG2))
            return ret;
        else return false;

    }

    private boolean notBelongingToMethodWithTestAnnotation(Tree src, Constants LANG) {
        Tree methodDecl = TreeUtilFunctions.getParentUntilType(src, LANG.METHOD_DECLARATION);
        if (methodDecl == null) return true;
        for (Tree child : methodDecl.getChildren()) {
            if (child.getType().name.equals(LANG.MARKER_ANNOTATION))
            {
                if (!child.getChildren().isEmpty() &&
                        child.getChild(0).getType().name.equals(LANG.SIMPLE_NAME) &&
                        child.getChild(0).getLabel().equals("Test"))
                {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean tinyTrees(Tree src, MultiMappingStore multiMappings, int minP, Constants LANG) {
        if (src.getMetrics().height <= minP){
            if (src.getType().name.equals(LANG.METHOD_INVOCATION_RECEIVER))
                return true;
            if (src.getType().name.equals(LANG.METHOD_INVOCATION_ARGUMENTS))
                return true;
            if (src.getType().name.equals(LANG.SIMPLE_TYPE ))
                return true;
        }
        if (src.getType().name.equals(LANG.METHOD_INVOCATION_RECEIVER)) {
            return true;
        }
        return false;
    }

    protected void retainBestMapping(List<Mapping> mappingList, Set<Tree> srcIgnored, Set<Tree> dstIgnored) {
        List<Mapping> verifiedList = new ArrayList<>();
        for (Mapping mapping : mappingList) {
            if (replacedElsewhere.test(mapping.first, mapping.second))
                continue;
            if (isAcceptable(mapping.first, mapping.second))
                verifiedList.add(mapping);
        }
        while (!verifiedList.isEmpty()) {
            var mapping = verifiedList.remove(0);
            if (!(srcIgnored.contains(mapping.first) || dstIgnored.contains(mapping.second)))
            {
                mappings.addMappingRecursively(mapping.first, mapping.second);
                srcIgnored.add(mapping.first);
                srcIgnored.addAll(mapping.first.getDescendants());
                dstIgnored.add(mapping.second);
                dstIgnored.addAll(mapping.second.getDescendants());
            }
        }
    }
}
