package org.refactoringminer.astDiff.graph.cluster.traverse;

import org.refactoringminer.astDiff.graph.cluster.representation.MergeGroup;

import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.Edge;
import org.refactoringminer.astDiff.graph.EdgeType;
import org.refactoringminer.astDiff.graph.LanguageKnowledge;
import org.refactoringminer.astDiff.graph.Node;
import org.refactoringminer.astDiff.graph.RMInfo;
import gr.uom.java.xmi.UMLOperation;

import java.nio.file.Path;
import java.util.*;
import java.util.function.ToIntFunction;

/**
 * Groups the elements of a narrative into chapters a reviewer reads one at a time. A chapter is self-contained however
 * the elements are grouped (a change of another chapter it relies on is printed in it as a dependency, see
 * RawRepresentation), so the grouping loses nothing; what it decides is how much a chapter repeats of the others and
 * whether the code that has to be judged together is read together.
 * <p>
 * Two elements are coupled by the code a chapter holding only one of them would have to print anyway: the changes of the
 * one that the other relies on, the unchanged code both rely on and the unchanged code using the changes of both. The
 * lines of that code weigh the coupling. Chapters start as single elements and are merged pair by pair, as long as the
 * chapter a pair gives stays within the budget of tokens, measured on the chapter as it is printed, in stages, each
 * merging its most coupled pair first, relative to the smaller of the two:
 * <ul>
 *   <li>the pairs relying on each other, as neither can read after the other (mutualCoupling);</li>
 *   <li>the parts of one change too large for a chapter (see ChangeParts), which go back together as far as the budget
 *   allows (partsCoupling);</li>
 *   <li>the changes of one class applying the same changed constant of it, which state one invariant (stateCoupling), and
 *   the changes reading one changed constant of another class, as the two ends of a wire format gating on one transport
 *   version (gateCoupling);</li>
 *   <li>a test of one change with that change (testCoupling);</li>
 *   <li>any pair: a call site adapted to a new signature goes with that signature before two large changes sharing a
 *   helper go together (coupling).</li>
 * </ul>
 * Chapters left uncoupled are then put together when they change the same file, and then by the nearest directory they
 * share, since the review of each carries the same instructions and code of one class or package reads with less context
 * together.
 * <p>
 * The budget is a ceiling, not a target: chapters are as uneven as the changes are, and an element larger than the budget
 * that cannot be split (see Narrator#split) is a chapter of its own.
 */
// TODO: the two sides of a move (the diff code leaves and the diff it arrives in, linked by moved_from and moved_to) are
//  neither kept in one chapter nor ordered: chapters follow coupling and reliance only, so the old side may read chapters
//  after the new one, which matters where the arriving diff does not read against its origin (MovedOrigins#movedOrigin)
//  (rocketmq_9153, es_119580, netty_14076), and the sides of a refactoring held together only by coupling part when a
//  repack shifts the measures (es_107987 in chapters.json)
public class ChapterPlanner {
    public static final int UNLIMITED = Integer.MAX_VALUE;
    // The tokens of the prompt reviewing a chapter; UNLIMITED for one chapter holding everything. The value keeps the v
    // prompt where the reviews of the benchmark still held up: the share of the reviewers' comments a review reached
    // fell by about half from prompts of up to 7.6k tokens to those of 7.6k to 15k (results/gemma4-leaked-inf-cnFlow)
    public static final int BUDGET = UNLIMITED;
    // The characters a token of a prompt holds, the fewest among the models of the benchmark: the tokens they counted
    // for the prompts of the oracle's cases grow by one per 3.5 (gemma4) and 4.1 (qwen2.5-coder) characters of the
    // chapter, within 4% for half of the cases and 11% for nine in ten. A budget is a ceiling a chapter may reach, so an
    // estimate any model reads the same way serves it, and no tokenizer of one model is needed
    private static final double CHARACTERS_PER_TOKEN = 3.5;

    // The tokens left for what a prompt presents, once the text every such prompt carries around it is counted
    public static int budget(String promptFrame) {
        return BUDGET == UNLIMITED ? UNLIMITED : Math.max(1, BUDGET - tokens(promptFrame));
    }

    public static int tokens(String text) {
        return (int) Math.ceil(text.length() / CHARACTERS_PER_TOKEN);
    }

    /**
     * The texts in their order as the fewest groups of successive texts within the budget, each as the indices of its
     * texts: what has no relations to group it by, as the hunks of a raw diff or the findings of the chapters. A text
     * larger than the budget is a group of its own.
     */
    public static List<List<Integer>> sequence(List<String> texts, int budget) {
        List<List<Integer>> groups = new ArrayList<>();
        List<Integer> group = new ArrayList<>();
        long groupTokens = 0;
        for (int i = 0; i < texts.size(); i++) {
            int textTokens = tokens(texts.get(i));
            if (!group.isEmpty() && groupTokens + textTokens > budget) {
                groups.add(group);
                group = new ArrayList<>();
                groupTokens = 0;
            }
            group.add(i);
            groupTokens += textTokens;
        }
        if (!group.isEmpty()) {
            groups.add(group);
        }
        return groups;
    }

    private final List<NarrativeElement> elements;
    private final int budget;
    // The tokens of the chapter the elements at the indices, in order, are printed as
    private final ToIntFunction<List<Integer>> size;
    private final Map<List<Integer>, Integer> sizeCache = new HashMap<>();
    // A chapter is never changed once made (merging two makes a new one, see merge), so what is computed of a chapter, or
    // of a pair of chapters, holds while they last, whatever the other chapters are. The chapters are told apart by
    // identity, as no two of them hold the same elements
    private final Map<Set<Integer>, Integer> ids = new IdentityHashMap<>();
    private final Map<Set<Integer>, Optional<Node>> partsWholes = new IdentityHashMap<>();
    private final Map<Set<Integer>, Set<String>> chapterPaths = new IdentityHashMap<>();
    private final Map<Set<Integer>, boolean[]> chapterTests = new IdentityHashMap<>();
    private final Map<Long, Double> sharedCouplings = new HashMap<>();
    private final Map<Long, Boolean> sharedStates = new HashMap<>();
    private final Map<Long, Boolean> sharedGates = new HashMap<>();
    private final Map<Long, Integer> pairDirectories = new HashMap<>();
    // The chapters while they are merged, and the chapters each reaches by reliance among them (see liesBetween)
    private List<TreeSet<Integer>> current = List.of();
    private final Map<Set<Integer>, Set<Integer>> reached = new IdentityHashMap<>();
    // The chapters each reaches through another one, by their indices (see passesThrough)
    private final Map<Set<Integer>, Set<Integer>> reachedThrough = new IdentityHashMap<>();
    private final Map<Integer, Integer> chapterOf = new HashMap<>();
    // The elements presenting the changes each element relies on
    private final List<Set<Integer>> reliedElements = new ArrayList<>();

    private final List<Set<Node>> mains = new ArrayList<>();
    private final List<Set<Node>> sides = new ArrayList<>();
    private final List<Set<Node>> usages = new ArrayList<>();
    // The changed constants of its own classes each element uses or changes (see stateCoupling)
    private final List<Set<Node>> classStates = new ArrayList<>();
    // The changed constants of other classes than its own each element relies on (see gateCoupling)
    private final List<Set<Node>> gates = new ArrayList<>();
    // The element presenting each change: its own changes and the code of the other revision its diffs print with them,
    // which a chapter of another element relying on any of them prints as that element's change
    private final Map<Node, Integer> changeElements;

    private ChapterPlanner(List<NarrativeElement> elements, Map<Node, Integer> changeElements, int budget, ToIntFunction<List<Integer>> size) {
        this.elements = elements;
        this.budget = budget;
        this.size = size;
        this.changeElements = changeElements;

        for (int i = 0; i < elements.size(); i++) {
            NarrativeElement element = elements.get(i);
            Set<Node> elementMains = element.getMainsToSides().keySet();
            mains.add(elementMains);
        }
        for (int i = 0; i < elements.size(); i++) {
            NarrativeElement element = elements.get(i);
            Set<Node> elementSides = new LinkedHashSet<>();
            element.getMainsToSides().values().forEach(elementSides::addAll);
            elementSides.removeAll(mains.get(i));
            sides.add(elementSides);
            usages.add(usagesOf(mains.get(i), element.getGraph()));
            classStates.add(classStateOf(mains.get(i), elementSides));
            gates.add(gatesOf(mains.get(i), elementSides));
        }
        // TODO: chapters are ordered by the reliances of their elements alone: a reliance told by links alone
        //  (Node#getShownReliance) orders the elements within a chapter (Narrator#followShownReliance) but not the
        //  chapters, so a change may read chapters before the change it relies on so (es_113613)
        for (int i = 0; i < elements.size(); i++) {
            Set<Integer> relied = new HashSet<>();
            for (Node side : sides.get(i)) {
                Integer sideElement = changeElements.get(side);
                if (sideElement != null && sideElement != i) {
                    relied.add(sideElement);
                }
            }
            reliedElements.add(relied);
        }
    }

    // TODO: changes at the edge of the budget: merges are never undone, so changes read together in a chapter part when
    //  the measures of their relations change, and the merges filling a chapter first keep out what reads best with it
    //  (the parts of one class split by the budget, an overridden method and its overrides changed alike, the members of a
    //  new class larger than the budget by its dependencies alone) (es_107987, es_109386, es_116388, rocketmq_9048; the
    //  callback cycle of es_123926, which a measure counting the dependencies a chapter may print parts, and netty_14818,
    //  repacked into more chapters by the same measure)
    // TODO: changes relating only through a small shared change weigh almost nothing in coupling (shared tokens over the
    //  smaller chapter), so they read together only by accident (rocketmq_9048)
    /**
     * The chapters of the elements, each as the indices of its elements in their order, in the order they read: a
     * chapter after the chapters whose changes it relies on.
     */
    public static List<List<Integer>> plan(List<NarrativeElement> elements, Map<Node, Integer> changeElements, int budget,
                                           ToIntFunction<List<Integer>> size) {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < elements.size(); i++) {
            all.add(i);
        }
        if (elements.size() <= 1 || budget == UNLIMITED) {
            return elements.isEmpty() ? List.of() : List.of(all);
        }

        ChapterPlanner planner = new ChapterPlanner(elements, changeElements, budget, size);
        if (planner.sizeOf(all) <= budget) {
            return List.of(all);
        }
        List<TreeSet<Integer>> chapters = new ArrayList<>();
        for (int i = 0; i < elements.size(); i++) {
            chapters.add(new TreeSet<>(List.of(i)));
        }
        planner.merge(chapters, planner::mutualCoupling);
        planner.merge(chapters, planner::partsCoupling);
        planner.merge(chapters, planner::stateCoupling);
        planner.merge(chapters, planner::gateCoupling);
        planner.merge(chapters, planner::testCoupling);
        planner.merge(chapters, planner::coupling);
        planner.merge(chapters, planner::proximity);
        return planner.order(chapters);
    }

    private interface Affinity {
        double of(Set<Integer> chapter, Set<Integer> other);
    }

    // Merges the pair of chapters of the highest affinity that fits the budget, until none does. A pair that does not
    // fit is not tried again: the chapters only grow
    private void merge(List<TreeSet<Integer>> chapters, Affinity affinity) {
        Set<Long> unfit = new HashSet<>();
        while (true) {
            current = chapters;
            reached.clear();
            reachedThrough.clear();
            chapterOf.clear();
            TreeSet<Integer> first = null;
            TreeSet<Integer> second = null;
            double best = 0;
            for (int i = 0; i < chapters.size(); i++) {
                for (int j = i + 1; j < chapters.size(); j++) {
                    if (!unfit.isEmpty() && unfit.contains(pair(chapters.get(i), chapters.get(j)))) {
                        continue;
                    }
                    double pairAffinity = affinity.of(chapters.get(i), chapters.get(j));
                    if (pairAffinity > best) {
                        best = pairAffinity;
                        first = chapters.get(i);
                        second = chapters.get(j);
                    }
                }
            }
            if (first == null) {
                return;
            }
            merge(chapters, first, second, unfit);
        }
    }

    private void merge(List<TreeSet<Integer>> chapters, TreeSet<Integer> first, TreeSet<Integer> second, Set<Long> unfit) {
        {
            TreeSet<Integer> merged = new TreeSet<>(first);
            merged.addAll(second);
            if (sizeOf(first) > budget || sizeOf(second) > budget || sizeOf(merged) > budget) {
                unfit.add(pair(first, second));
                return;
            }
            // The merged chapter fits with no chapter either of the two did not fit with
            int firstId = id(first);
            int secondId = id(second);
            int mergedId = id(merged);
            Set<Long> mergedUnfit = new HashSet<>();
            for (long pair : unfit) {
                int one = (int) (pair >>> 32);
                int other = (int) pair;
                if (one == firstId || one == secondId || other == firstId || other == secondId) {
                    for (int member : new int[]{one, other}) {
                        if (member != firstId && member != secondId) {
                            mergedUnfit.add(pair(mergedId, member));
                        }
                    }
                }
            }
            unfit.removeIf(pair -> {
                int one = (int) (pair >>> 32);
                int other = (int) pair.longValue();
                return one == firstId || one == secondId || other == firstId || other == secondId;
            });
            unfit.addAll(mergedUnfit);
            chapters.set(chapters.indexOf(first), merged);
            chapters.remove(second);
        }
    }

    private int id(Set<Integer> chapter) {
        Integer id = ids.get(chapter);
        if (id == null) {
            id = ids.size();
            ids.put(chapter, id);
        }
        return id;
    }

    // The pair of chapters, whichever comes first
    private long pair(Set<Integer> chapter, Set<Integer> other) {
        return pair(id(chapter), id(other));
    }

    private static long pair(int id, int otherId) {
        return ((long) Math.min(id, otherId) << 32) | Math.max(id, otherId);
    }

    // The pair as the key of the caches of pair facts: a Long hashes to the xor of its halves, which the two ids of most
    // pairs share with many others, so the pair is first mixed by an odd multiplier, which tells pairs apart as the pair does
    private long pairKey(Set<Integer> chapter, Set<Integer> other) {
        return pair(chapter, other) * 0x9E3779B97F4A7C15L;
    }

    // The code a chapter of one of the two would repeat of the other, relative to the smaller of them. Two chapters a third
    // one lies between (see liesBetween), one relying on it and it on the other, are not put together: the chapter they
    // give and the third would rely on each other, and one of them would read before what it relies on (es_112963: SearchExecutionContext#lookup, relying on
    // SourceProvider#fromSyntheticSource, put with the Synthetic constructor SourceProvider relies on). The code they share
    // is printed in both, which costs tokens; the order costs the reviewer what it reads a change against
    private double coupling(Set<Integer> chapter, Set<Integer> other) {
        return liesBetween(chapter, other) ? 0 : sharedCoupling(chapter, other);
    }

    private double sharedCoupling(Set<Integer> chapter, Set<Integer> other) {
        long pair = pairKey(chapter, other);
        Double coupling = sharedCouplings.get(pair);
        if (coupling == null) {
            coupling = computeSharedCoupling(chapter, other);
            sharedCouplings.put(pair, coupling);
        }
        return coupling;
    }

    private double computeSharedCoupling(Set<Integer> chapter, Set<Integer> other) {
        Set<Node> shared = new HashSet<>();
        for (int i : chapter) {
            for (int j : other) {
                addShared(shared, i, j);
                addShared(shared, j, i);
            }
        }
        if (shared.isEmpty()) {
            return 0;
        }
        int sharedTokens = shared.stream().mapToInt(ChapterPlanner::tokensOf).sum();
        return (double) sharedTokens / Math.min(sizeOf(chapter), sizeOf(other));
    }

    private void addShared(Set<Node> shared, int element, int other) {
        for (Node side : sides.get(element)) {
            // A change of the other element, or code both rely on: unchanged code, or a change of a third element,
            // which a chapter of each would print (the constructor ten call sites pass a new argument to)
            Integer sideElement = changeElements.get(side);
            if ((sideElement != null && sideElement == other) || sides.get(other).contains(side)) {
                shared.add(side);
            }
        }
        for (Node usage : usages.get(element)) {
            if (usages.get(other).contains(usage)) {
                shared.add(usage);
            }
        }
    }

    // Changes relying on each other, as a class creating the helper that calls it back, cannot read one after the other
    // without one of them reading before what it relies on: they go together first, the most coupled first
    // TODO: the members of classes relying on each other merge by the code they share alone, so the chapter of a method
    //  called back fills with the members relating to it by a creation before the members calling it (es_116964)
    private double mutualCoupling(Set<Integer> chapter, Set<Integer> other) {
        return reliesOn(chapter, other) && reliesOn(other, chapter) ? sharedCoupling(chapter, other) : 0;
    }

    // The parts of one change too large for a chapter (see ChangeParts) go back together as far as the budget allows,
    // the most coupled first, before the changes around them do: the members of a new class, the statements of a new
    // method, read best with each other, as they read in the change. Apart from them, the parts take the chapters of
    // the code they rely on first, a few blocks of a new test method that create a new record taking the record away
    // from its own test (rocketmq_9048). Parts sharing nothing go together after the coupled ones
    // TODO: parts merge by the code they share, not by where they stand in the change: the statements of a method sharing
    //  their kind or their dependencies with other parts fill chapters before its consecutive statements come together,
    //  and the members of a new class defining one setup read apart (es_116388, rocketmq_9048, es_106531)
    private double partsCoupling(Set<Integer> chapter, Set<Integer> other) {
        Node whole = partsWhole(chapter);
        if (whole == null || whole != partsWhole(other) || liesBetween(chapter, other)) {
            return 0;
        }
        return Math.max(sharedCoupling(chapter, other), Double.MIN_VALUE);
    }

    // The change all changes of the chapter are parts of, if any
    private Node partsWhole(Set<Integer> chapter) {
        return partsWholes.computeIfAbsent(chapter, key -> Optional.ofNullable(computePartsWhole(key))).orElse(null);
    }

    private Node computePartsWhole(Set<Integer> chapter) {
        Node whole = null;
        for (int element : chapter) {
            for (Node main : mains.get(element)) {
                // The license header of the file, read with its code (see Narrator#withPreambles), is no change of the parts
                if (MergeGroup.isPreambleComment(main)) {
                    continue;
                }
                Node root = main;
                while (root.getWhole() != null) {
                    root = root.getWhole();
                }
                if (root == main || whole != null && whole != root) {
                    return null;
                }
                whole = root;
            }
        }
        return whole;
    }

    // Changes of one class applying the same changed constant of that class state one invariant together, as the create
    // of SortingDigest reserving SHALLOW_SIZE bytes and the close releasing them (es_113613): a reviewer of either checks
    // it only with the other. What a chapter of one would repeat of the other is the constant alone, a line, less than a
    // caller repeats of the method it calls, so by coupling the create would read with the factory calling it and the
    // close apart. Such changes go together before callers and callees do, the most coupled first; a caller then reads the
    // method it calls as a part of it.
    // A constant (a static final field) is a value the class defines once for its members; an instance field is the data
    // of an object, which every member of a value class reads (getters, equals, hashCode, writeTo): pairing those first
    // would take writeTo away from the constructor reading what it writes (es_116388, es_107987). A constructor storing a
    // value is where a field is wired, not where state is kept (ProfileService's helper reading realmRefLookup reads with
    // the method calling it, es_106531)
    private double stateCoupling(Set<Integer> chapter, Set<Integer> other) {
        if (liesBetween(chapter, other)) {
            return 0;
        }
        return sharedStates.computeIfAbsent(pairKey(chapter, other), pair -> sharesAny(chapter, other, classStates))
                ? sharedCoupling(chapter, other) : 0;
    }

    // Whether an element of the chapter and one of the other have a node of the lists in common
    private static boolean sharesAny(Set<Integer> chapter, Set<Integer> other, List<Set<Node>> nodes) {
        Set<Node> chapterNodes = new HashSet<>();
        chapter.forEach(element -> chapterNodes.addAll(nodes.get(element)));
        for (int element : other) {
            if (!Collections.disjoint(chapterNodes, nodes.get(element))) {
                return true;
            }
        }
        return false;
    }

    // Changes reading one new constant of another class, as a transport version both ends of a wire format check before
    // writing and reading a new field (es_116388, es_107987), or a setting key, state together what it gates: a reviewer
    // checks the ends against each other, that they gate on the same version and write and read the same fields in the
    // same order. Such changes go together before the code around them does, the most coupled first, constructors
    // reading a stream included; coupled only by the line of the constant they print, the reading constructor would
    // read with the classes it creates and writeTo with the code around it
    private double gateCoupling(Set<Integer> chapter, Set<Integer> other) {
        if (liesBetween(chapter, other)) {
            return 0;
        }
        return sharedGates.computeIfAbsent(pairKey(chapter, other), pair -> sharesAny(chapter, other, gates))
                ? sharedCoupling(chapter, other) : 0;
    }

    // A test of one change reads with it, before that change goes with the code around it: a reviewer of a test asks
    // whether it covers what the code does, its branches and its failures, which takes the code in the same prompt. By
    // coupling alone, a new class goes with the larger new class using it (the record of rocketmq_9048 with the cache
    // storing records), and its own test reads elsewhere, printing it as a dependency. A test relying on several
    // changes reads by coupling: put first with one of them, it takes that change away from the code it reads with
    // (es_112963, es_106531)
    // TODO: tests relying on several changes read by coupling, which puts them together by the test support they share
    //  rather than each with the change it exercises (es_114990)
    private double testCoupling(Set<Integer> chapter, Set<Integer> other) {
        boolean chapterTests = allTests(chapter);
        if (chapterTests == allTests(other) || !chapterTests && !noTests(chapter) || chapterTests && !noTests(other)
                || liesBetween(chapter, other)) {
            return 0;
        }
        Set<Integer> tests = chapterTests ? chapter : other;
        Set<Integer> tested = chapterTests ? other : chapter;
        int testedIndex = chapterIndex(tested);
        Set<Integer> relied = new HashSet<>();
        for (int element : tests) {
            for (int reliedElement : reliedElements.get(element)) {
                if (!tests.contains(reliedElement)) {
                    relied.add(chapterOf(reliedElement));
                }
            }
        }
        return relied.equals(Set.of(testedIndex)) ? sharedCoupling(chapter, other) : 0;
    }

    private int chapterOf(int element) {
        chapterIndex(current.get(0));
        return chapterOf.get(element);
    }

    private boolean allTests(Set<Integer> chapter) {
        return tests(chapter)[0];
    }

    private boolean noTests(Set<Integer> chapter) {
        return tests(chapter)[1];
    }

    // Whether all elements of the chapter are tests, and whether none is
    private boolean[] tests(Set<Integer> chapter) {
        return chapterTests.computeIfAbsent(chapter, key -> new boolean[]{computeAllTests(key), computeNoTests(key)});
    }

    private boolean computeAllTests(Set<Integer> chapter) {
        return chapter.stream().allMatch(element -> mains.get(element).stream().allMatch(main -> LanguageKnowledge.isTest(main.getPath())));
    }

    private boolean computeNoTests(Set<Integer> chapter) {
        return chapter.stream().noneMatch(element -> mains.get(element).stream().anyMatch(main -> LanguageKnowledge.isTest(main.getPath())));
    }

    // The changed constants the element relies on that a class other than the ones it changes declares
    private static Set<Node> gatesOf(Set<Node> elementMains, Set<Node> elementSides) {
        Set<Object> classes = Collections.newSetFromMap(new IdentityHashMap<>());
        elementMains.stream().map(main -> main.getRM().type()).filter(Objects::nonNull).forEach(classes::add);
        Set<Node> gates = new HashSet<>();
        for (Node side : elementSides) {
            if (side.isBase() && isConstant(side) && side.getRM().type() != null && !classes.contains(side.getRM().type())) {
                gates.add(side);
            }
        }
        return gates;
    }

    // The changed constants of a class the element changes or uses in a method of that class other than a constructor
    private static Set<Node> classStateOf(Set<Node> elementMains, Set<Node> elementSides) {
        Set<Object> classes = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Node main : elementMains) {
            RMInfo rm = main.getRM();
            // the method holding the change, or the method the change declares whole
            UMLOperation operation = rm.operation() != null ? rm.operation() : rm.declaredOperation();
            if (rm.type() != null && operation != null && !operation.isConstructor()) {
                classes.add(rm.type());
            }
        }
        Set<Node> states = new HashSet<>();
        for (Set<Node> nodes : List.of(elementMains, elementSides)) {
            for (Node node : nodes) {
                if (node.isBase() && isConstant(node) && node.getRM().type() != null && classes.contains(node.getRM().type())) {
                    states.add(node);
                }
            }
        }
        return states;
    }

    // A change of the declaration of constants: static final fields, as RM gives them, and no method or class
    private static boolean isConstant(Node node) {
        return node.getUMLs() != null && !node.getUMLs().umlAttributes.isEmpty() && node.getUMLs().umlOperations.isEmpty()
                && node.getUMLs().umlClasses.isEmpty()
                && node.getUMLs().umlAttributes.stream().allMatch(attribute -> attribute.isStatic() && attribute.isFinal());
    }

    // Chapters changing one file read together first, then chapters by the nearest directory their files share, the
    // deepest first, while the chapter they give fits the budget; chapters sharing no directory do not. Changes the graph
    // relates to nothing are mostly the small ones registering or announcing a feature (a capability constant, a
    // registry entry, a module export): each a chapter of its own of 77 to 360 tokens under the instructions of a whole
    // review, telling its reviewer nothing of what it registers (es_116964 ST_ENVELOPE, es_114990 module-info,
    // XPackPlugin, IndicesModuleTests). Read together, those of one module say what the feature adds to it, and the
    // prompt frame each chapter repeats is paid once
    // Two chapters a third one lies between are not put together either (see coupling)
    // TODO: a small chapter related to nothing goes first with the chapter of the deepest directory it shares, so the small
    //  changes registering or announcing one feature read apart (es_116964)
    private double proximity(Set<Integer> chapter, Set<Integer> other) {
        if (liesBetween(chapter, other)) {
            return 0;
        }
        int shared = pairDirectories.computeIfAbsent(pairKey(chapter, other), pair -> directoriesShared(pathsOf(chapter), pathsOf(other)));
        return shared == Integer.MAX_VALUE ? Double.MAX_VALUE : shared;
    }

    // The directories the paths of two chapters share at most, the most there is when they share a file
    private static int directoriesShared(Set<String> paths, Set<String> otherPaths) {
        if (!Collections.disjoint(paths, otherPaths)) {
            return Integer.MAX_VALUE;
        }
        int shared = 0;
        for (String path : paths) {
            for (String otherPath : otherPaths) {
                shared = Math.max(shared, sharedDirectories(path, otherPath));
            }
        }
        return shared;
    }

    // Whether a chapter of the current ones but the two is reached from one of them and reaches the other, by reliance
    // Two chapters relying on each other already, directly or through others, are one cycle whatever lies between them:
    // putting them together makes it smaller, as the three methods of SemanticTextFieldMapper calling each other in turn
    // (es_112963), which would otherwise each be a chapter of their own relying on the others
    private boolean liesBetween(Set<Integer> chapter, Set<Integer> other) {
        int chapterIndex = chapterIndex(chapter);
        int otherIndex = chapterIndex(other);
        if (reachable(chapter).contains(otherIndex) && reachable(other).contains(chapterIndex)) {
            return false;
        }
        return passesThrough(chapter, other) || passesThrough(other, chapter);
    }

    // Whether the chapter reaches the other through a third chapter
    private boolean passesThrough(Set<Integer> chapter, Set<Integer> other) {
        return reachableThrough(chapter).contains(chapterIndex(other));
    }

    // The chapters reached from a chapter the given one reaches: a chapter reaches no chapter through itself, as it is not
    // among the ones it reaches (see reachable)
    private Set<Integer> reachableThrough(Set<Integer> chapter) {
        Set<Integer> known = reachedThrough.get(chapter);
        if (known != null) {
            return known;
        }
        Set<Integer> through = new HashSet<>();
        for (int third : reachable(chapter)) {
            through.addAll(reachable(current.get(third)));
        }
        reachedThrough.put(chapter, through);
        return through;
    }

    private int chapterIndex(Set<Integer> chapter) {
        if (chapterOf.isEmpty()) {
            for (int i = 0; i < current.size(); i++) {
                for (int element : current.get(i)) {
                    chapterOf.put(element, i);
                }
            }
        }
        return chapterOf.get(chapter instanceof SortedSet<Integer> sorted ? sorted.first() : chapter.iterator().next());
    }

    // The current chapters the chapter relies on, directly or through others, by their indices
    private Set<Integer> reachable(Set<Integer> chapter) {
        Set<Integer> known = reached.get(chapter);
        if (known != null) {
            return known;
        }
        int startIndex = chapterIndex(chapter);
        return reached.computeIfAbsent(chapter, start -> {
            Set<Integer> found = new HashSet<>();
            Deque<Integer> pending = new ArrayDeque<>(List.of(startIndex));
            while (!pending.isEmpty()) {
                for (int element : current.get(pending.poll())) {
                    for (int relied : reliedElements.get(element)) {
                        Integer reliedChapter = chapterOf.get(relied);
                        if (reliedChapter != null && reliedChapter != startIndex && found.add(reliedChapter)) {
                            pending.add(reliedChapter);
                        }
                    }
                }
            }
            return found;
        });
    }

    // The directories two paths share from their root
    private static int sharedDirectories(String path, String otherPath) {
        Path directory = Path.of(path).getParent();
        Path otherDirectory = Path.of(otherPath).getParent();
        if (directory == null || otherDirectory == null) {
            return 0;
        }
        int shared = 0;
        while (shared < directory.getNameCount() && shared < otherDirectory.getNameCount()
                && directory.getName(shared).equals(otherDirectory.getName(shared))) {
            shared++;
        }
        return shared;
    }

    private Set<String> pathsOf(Set<Integer> chapter) {
        return chapterPaths.computeIfAbsent(chapter, this::computePathsOf);
    }

    private Set<String> computePathsOf(Set<Integer> chapter) {
        Set<String> paths = new HashSet<>();
        for (int element : chapter) {
            for (Node main : mains.get(element)) {
                paths.add(main.getPath());
            }
        }
        return paths;
    }

    // A chapter reads after the chapters whose changes it relies on. Chapters relying on each other, directly or
    // through others, cannot all do so: they read one after the other (see cycleOrder), after the chapters any of them
    // relies on, so that a chapter outside such a group never reads before what it relies on. Chapters relying on none
    // keep the order of their first elements
    private List<List<Integer>> order(List<TreeSet<Integer>> chapters) {
        List<TreeSet<Integer>> sorted = new ArrayList<>(chapters);
        sorted.sort(Comparator.comparingInt(TreeSet::first));
        int count = sorted.size();
        List<List<Integer>> relied = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            List<Integer> reliedChapters = new ArrayList<>();
            for (int j = 0; j < count; j++) {
                if (i != j && reliesOn(sorted.get(i), sorted.get(j))) {
                    reliedChapters.add(j);
                }
            }
            relied.add(reliedChapters);
        }

        // The groups of chapters relying on each other: a chapter reaches the chapters it relies on, and two chapters
        // reaching each other are of one group
        boolean[][] reaches = new boolean[count][count];
        for (int i = 0; i < count; i++) {
            Deque<Integer> pending = new ArrayDeque<>(relied.get(i));
            while (!pending.isEmpty()) {
                int next = pending.poll();
                if (!reaches[i][next]) {
                    reaches[i][next] = true;
                    pending.addAll(relied.get(next));
                }
            }
        }
        int[] group = new int[count];
        for (int i = 0; i < count; i++) {
            group[i] = i;
            for (int j = 0; j < i; j++) {
                if (reaches[i][j] && reaches[j][i]) {
                    group[i] = group[j];
                    break;
                }
            }
        }

        List<List<Integer>> ordered = new ArrayList<>();
        boolean[] placed = new boolean[count];
        for (int placedCount = 0; placedCount < count; ) {
            for (int i = 0; i < count; i++) {
                if (placed[i]) {
                    continue;
                }
                // The group of the chapter is next when its chapters rely on no chapter of a group still to read
                boolean free = true;
                for (int member = 0; member < count && free; member++) {
                    if (group[member] == group[i]) {
                        for (int reliedChapter : relied.get(member)) {
                            free &= placed[reliedChapter] || group[reliedChapter] == group[i];
                        }
                    }
                }
                if (free) {
                    List<Integer> members = new ArrayList<>();
                    for (int member = 0; member < count; member++) {
                        if (group[member] == group[i]) {
                            members.add(member);
                        }
                    }
                    for (int member : cycleOrder(members, sorted)) {
                        placed[member] = true;
                        placedCount++;
                        ordered.add(new ArrayList<>(sorted.get(member)));
                    }
                    break;
                }
            }
        }
        return ordered;
    }

    // The order of a group of chapters relying on each other, as methods passing each other as callbacks in a cycle larger
    // than the budget (startFeatureMigration, migrateResource and finishIndexAndLoop of es_123926): whatever the order,
    // a chapter of the group relies on code a later one reviews, and reads it only as a dependency (the map says so, see
    // RawRepresentation#chapterMap). The least of that code reads ahead of its review when the group reads from the
    // chapter the others rely on most: each next chapter is the one the chapters left rely on most, by the tokens of the
    // changes they rely on, less what it relies on of them, ties by the order of their first elements
    private List<Integer> cycleOrder(List<Integer> members, List<TreeSet<Integer>> sorted) {
        if (members.size() < 2) {
            return members;
        }
        List<Integer> left = new ArrayList<>(members);
        List<Integer> ordered = new ArrayList<>();
        while (!left.isEmpty()) {
            int best = left.get(0);
            int bestWeight = Integer.MIN_VALUE;
            for (int candidate : left) {
                int weight = 0;
                for (int other : left) {
                    if (other != candidate) {
                        weight += reliance(sorted.get(other), sorted.get(candidate)) - reliance(sorted.get(candidate), sorted.get(other));
                    }
                }
                if (weight > bestWeight) {
                    best = candidate;
                    bestWeight = weight;
                }
            }
            ordered.add(best);
            left.remove(Integer.valueOf(best));
        }
        return ordered;
    }

    // The tokens of the changes of the other chapter the chapter relies on
    private int reliance(Set<Integer> chapter, Set<Integer> other) {
        int tokens = 0;
        Set<Node> counted = new HashSet<>();
        for (int element : chapter) {
            for (Node side : sides.get(element)) {
                Integer sideElement = changeElements.get(side);
                if (sideElement != null && other.contains(sideElement) && counted.add(side)) {
                    tokens += tokensOf(side);
                }
            }
        }
        return tokens;
    }

    private boolean reliesOn(Set<Integer> chapter, Set<Integer> other) {
        for (int element : chapter) {
            for (Node side : sides.get(element)) {
                Integer sideElement = changeElements.get(side);
                if (sideElement != null && other.contains(sideElement)) {
                    return true;
                }
            }
        }
        return false;
    }

    private int sizeOf(Collection<Integer> chapter) {
        List<Integer> indices = chapter.stream().sorted().toList();
        Integer cached = sizeCache.get(indices);
        if (cached == null) {
            cached = size.applyAsInt(indices);
            sizeCache.put(indices, cached);
        }
        return cached;
    }

    // The unchanged code using the changes, where they take effect (see UsageRelations#processUsages)
    private static Set<Node> usagesOf(Set<Node> changes, Graph<Node, Edge> graph) {
        Set<Node> usages = new HashSet<>();
        for (Node change : changes) {
            if (!graph.containsVertex(change)) {
                continue;
            }
            for (Edge edge : graph.outgoingEdgesOf(change)) {
                Node target = graph.getEdgeTarget(edge);
                if (edge.getType().equals(EdgeType.DEF_USE) && target.isExtension()) {
                    usages.add(target);
                }
            }
        }
        return usages;
    }

    // The tokens of the code of the node, as a dependency or a change prints at least
    static int tokensOf(Node node) {
        return tokens(node.isBase() ? node.getContent() : node.getDeclaration().dependencyContent());
    }
}
