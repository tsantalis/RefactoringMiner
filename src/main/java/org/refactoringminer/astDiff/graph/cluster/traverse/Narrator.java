package org.refactoringminer.astDiff.graph.cluster.traverse;

import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.graph.DiffNode;
import org.refactoringminer.astDiff.graph.LanguageKnowledge;
import org.refactoringminer.astDiff.graph.Node;
import org.refactoringminer.astDiff.graph.NodeType;
import org.refactoringminer.astDiff.graph.ReviewNode;
import org.refactoringminer.astDiff.graph.cluster.representation.MergeGroup;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation;
import org.refactoringminer.astDiff.utils.Constants;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class Narrator {
    private final TraversalPattern rootPattern;
    private final Map<GrainLevel, List<TraversalPattern>> cache = new HashMap<>();
    private final Map<GrainLevel, List<ChapterUnit>> flatCache = new HashMap<>();
    private final Map<GrainLevel, Integer> progressMap = new HashMap<>();
    // The parts the changes too large for a chapter read as, by the budget of the chapters (see ChangeParts)
    private final Map<Integer, ChangeParts> changeParts = new HashMap<>();

    public Narrator(TraversalPattern rootPattern) {
        this.rootPattern = rootPattern;
    }

    public List<TraversalPattern> getNarrative(GrainLevel grainLevel) {
        return cache.computeIfAbsent(grainLevel, this::narrate);
    }

    private List<TraversalPattern> narrate(GrainLevel grainLevel) {
        if (rootPattern == null) {
            return Collections.emptyList();
        }

        List<TraversalPattern> result = new ArrayList<>();
        Set<TraversalPattern> visited = new HashSet<>();

        switch (grainLevel) {
            case SINGLE ->
                    traverse(rootPattern, visited, result, pp -> pp.clusterGraph != null, pp -> pp instanceof Leaf);
            case LEAF -> traverse(rootPattern, visited, result, pp -> false, pp -> pp instanceof Leaf);
            case USAGE_CHAIN_ROOT -> {
                Set<UsagePattern> roots = findUsageRoots(rootPattern);
                traverse(rootPattern, visited, result, pp -> pp instanceof UsagePattern u && roots.contains(u), pp -> pp instanceof Leaf && (!(pp instanceof UsagePattern) || roots.contains((UsagePattern) pp)));
            }
            case SEMANTIC_LEAF ->
                    traverse(rootPattern, visited, result, pp -> pp instanceof TraversalComponent tc && isSemanticLeaf(tc), pp -> pp instanceof Leaf);
            case SEMANTIC_ROOT ->
                    traverse(rootPattern, visited, result, pp -> pp instanceof TraversalComponent tc && isSemanticRoot(tc), pp -> pp instanceof Leaf);
            case METHOD, CLASS, FILE ->
                    traverse(rootPattern, visited, result, pp -> pp instanceof TraversalComponent tc && matchesGrain(tc, grainLevel), pp -> pp instanceof Leaf);
        }

        return sortPatterns(result);
    }

    private Set<UsagePattern> findUsageRoots(TraversalPattern root) {
        Set<UsagePattern> allUsages = new HashSet<>();
        collectUsages(root, allUsages);

        Set<UsagePattern> roots = new HashSet<>();
        for (UsagePattern usage : allUsages) {
            if (!isDescendantOfUsage(usage, allUsages)) {
                roots.add(usage);
            }
        }
        return roots;
    }

    private void collectUsages(TraversalPattern p, Set<UsagePattern> usages) {
        if (p instanceof UsagePattern usage) {
            usages.add(usage);
        }
        if (p instanceof AggregatorPattern agg) {
            for (TraversalPattern sub : agg.subs) {
                collectUsages(sub, usages);
            }
        }
    }

    private boolean isDescendantOfUsage(UsagePattern p, Set<UsagePattern> allUsages) {
        for (UsagePattern other : allUsages) {
            if (p == other) continue;
            if (p.dependsOn(other)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSemanticLeaf(TraversalComponent tc) {
        if (tc.getMergeContexts() == null || tc.getMergeContexts().isEmpty()) return false;

        boolean hasSemanticContext = false;
        for (Node node : tc.getMergeContexts()) {
            if (node.getNodeType() == NodeType.SEMANTIC_CONTEXT) {
                hasSemanticContext = true;
                break;
            }
        }

        if (!hasSemanticContext) return false;

        for (TraversalPattern sub : tc.subs) {
            if (!(sub instanceof Leaf)) return false;
        }

        return true;
    }

    private static boolean isSemanticRoot(TraversalComponent tc) {
        if (tc.getMergeContexts() == null || tc.getMergeContexts().isEmpty()) return false;

        for (Node node : tc.getMergeContexts()) {
            if (node.getNodeType() != NodeType.SEMANTIC_CONTEXT) {
                return false;
            }
        }

        return true;
    }

    private static boolean matchesGrain(TraversalComponent tc, GrainLevel grainLevel) {
        if (tc.getMergeContexts() == null) {
            return false;
        }

        for (Node contextNode : tc.getMergeContexts()) {
            if (matchesGrain(contextNode, grainLevel)) {
                return true;
            }
        }

        return false;
    }

    // Whether the context lies in the member or the class of the grain, as RM gives them (the operations and the classes
    // declaring or holding its tree), or in a file
    private static boolean matchesGrain(Node contextNode, GrainLevel grainLevel) {
        return switch (grainLevel) {
            case METHOD -> contextNode.getRM().declaredOperation() != null || contextNode.getRM().operation() != null;
            case CLASS -> contextNode.getRM().declaredClass() != null || contextNode.getRM().type() != null;
            case FILE -> {
                Constants constants = new Constants(contextNode.getPath());
                Tree tree = contextNode.getTree();
                yield constants.isRoot(tree.getType().name)
                        || tree.getParents().stream().anyMatch(parent -> constants.isRoot(parent.getType().name));
            }
            default -> false;
        };
    }

    private static void traverse(TraversalPattern p, Set<TraversalPattern> visited, List<TraversalPattern> result, Predicate<TraversalPattern> stopPredicate, Predicate<TraversalPattern> leafPredicate) {
        if (visited.contains(p)) return;
        visited.add(p);

        if (stopPredicate.test(p)) {
            result.add(p);
            return;
        }

        if (p instanceof AggregatorPattern agg) {
            List<TraversalPattern> sortedSubs = orderSubs(new ArrayList<>(agg.subs));
            for (TraversalPattern sub : sortedSubs) {
                traverse(sub, visited, result, stopPredicate, leafPredicate);
            }
        }

        if (leafPredicate.test(p)) {
            result.add(p);
        }
    }

    private static List<TraversalPattern> orderSubs(List<TraversalPattern> subs) {
        int n = subs.size();
        if (n <= 1) return subs;

        Map<TraversalPattern, List<TraversalPattern>> dependents = new HashMap<>();
        Map<TraversalPattern, Integer> inDegree = new HashMap<>();
        for (TraversalPattern s : subs) {
            dependents.put(s, new ArrayList<>());
            inDegree.put(s, 0);
        }
        for (TraversalPattern a : subs) {
            for (TraversalPattern b : subs) {
                if (a == b) continue;
                if (a.dependsOn(b) && !b.dependsOn(a)) {
                    dependents.get(b).add(a);
                    inDegree.merge(a, 1, Integer::sum);
                }
            }
        }

        // longest-path level; cycles are broken upstream by TraversalEngine
        Map<TraversalPattern, Integer> level = new HashMap<>();
        Deque<TraversalPattern> queue = new ArrayDeque<>();
        for (TraversalPattern s : subs) {
            if (inDegree.get(s) == 0) {
                level.put(s, 0);
                queue.add(s);
            }
        }
        while (!queue.isEmpty()) {
            TraversalPattern cur = queue.poll();
            for (TraversalPattern nxt : dependents.get(cur)) {
                level.merge(nxt, level.get(cur) + 1, Math::max);
                if (inDegree.merge(nxt, -1, Integer::sum) == 0) queue.add(nxt);
            }
        }

        List<TraversalPattern> unleveled = subs.stream().filter(s -> !level.containsKey(s)).toList();
        if (!unleveled.isEmpty()) {
            throw new IllegalStateException("Dependency cycle among siblings, unbroken by TraversalEngine: "
                    + String.join(", ", unleveled.stream().map(TraversalPattern::getId).toList()));
        }

        return subs.stream().sorted(
                Comparator.comparingInt((TraversalPattern p) -> level.get(p))
                        .thenComparing(TraversalPattern::sortKey)
        ).toList();
    }

    // The chapters of the narrative, each within the budget of tokens where its elements allow (see ChapterPlanner)
    // TODO: the chapters are planned on their content alone and the map of each (RawRepresentation#chapterMap) is set once
    //  they are, so the map can take a chapter over the budget (bazel_23374, es_113613)
    public List<ChapterUnit> getFlatChapters(GrainLevel level, int length, @Nullable Boolean force, int budget) {
        if (flatCache.containsKey(level) && (force == null || !force)) {
            return flatCache.get(level);
        }

        List<TraversalPattern> chapters = getNarrative(level);
        if (chapters == null) return Collections.emptyList();

        List<NarrativeElement> narrated = chapters.stream().map(TraversalPattern::getElements).flatMap(List::stream).toList();
        if (budget != ChapterPlanner.UNLIMITED) {
            narrated = byMember(narrated, budget, length);
        }
        List<NarrativeElement> elements = orderByReliance(narrated);

        Map<Node, DiffNode> changeDiffNodes = RawRepresentation.changeDiffNodes(elements, length);
        Map<Node, RawRepresentation.Presented> unlinked = anyPresented(changeDiffNodes, length);
        // The usages a chapter's changes have in the code of a diff of another chapter lie in the graphs of other elements
        RawRepresentation.UsageIndex usageIndex = new RawRepresentation.UsageIndex(graphsOf(elements), changeDiffNodes);
        // A dependency on a change of another chapter carries the links of the diff presenting it, measured with the
        // links the narrative as one chapter gives that diff (see RawRepresentation#withPlannedLinks)
        Map<Node, RawRepresentation.Presented> anyPresented = budget == ChapterPlanner.UNLIMITED ? unlinked
                : RawRepresentation.withPlannedLinks(unlinked, RawRepresentation.represent(elements, changeDiffNodes, length,
                        unlinked, usageIndex));
        Map<List<Integer>, RawRepresentation.RepresentedUnit> units = new HashMap<>();
        Map<Node, Integer> changeElements = new HashMap<>();
        for (int i = 0; i < elements.size(); i++) {
            for (Node change : RawRepresentation.changeDiffNodes(List.of(elements.get(i)), length).keySet()) {
                changeElements.putIfAbsent(change, i);
            }
        }
        List<List<Integer>> plan = ChapterPlanner.plan(elements, changeElements, budget, indices -> ChapterPlanner.tokens(units.computeIfAbsent(indices,
                unit -> RawRepresentation.represent(unit.stream().map(elements::get).toList(), changeDiffNodes, length, anyPresented,
                        usageIndex)).content()));

        // A change is reviewed in the chapter whose diff presents it; the chapters relying on it name that diff
        Map<Node, RawRepresentation.Presented> presented = new HashMap<>();
        if (plan.size() > 1) {
            for (int i = 0; i < plan.size(); i++) {
                List<NarrativeElement> unitElements = plan.get(i).stream().map(elements::get).toList();
                RawRepresentation.RepresentedUnit planned = units.computeIfAbsent(plan.get(i),
                        unit -> RawRepresentation.represent(unitElements, changeDiffNodes, length, anyPresented, usageIndex));
                for (ReviewNode anchored : planned.anchoredNodes()) {
                    DiffNode diffNode = (DiffNode) anchored;
                    RawRepresentation.Presented diff = RawRepresentation.presentedIn(i + 1, planned, diffNode);
                    diffNode.getSrcChanges().forEach(change -> presented.putIfAbsent(change, diff));
                    diffNode.getDstChanges().forEach(change -> presented.putIfAbsent(change, diff));
                }
            }
        }

        // A dependency presenting a change of another chapter carries the links of the diff presenting it there, which that
        // chapter sets as it prints: the chapters are printed once for the links, then with them
        List<RawRepresentation.RepresentedUnit> representedUnits = new ArrayList<>();
        for (List<Integer> split : plan) {
            representedUnits.add(RawRepresentation.represent(split.stream().map(elements::get).toList(), changeDiffNodes, length,
                    presented, usageIndex));
        }
        if (plan.size() > 1) {
            Map<Node, RawRepresentation.Presented> linked = RawRepresentation.withLinks(presented, representedUnits);
            representedUnits.clear();
            for (List<Integer> split : plan) {
                representedUnits.add(RawRepresentation.represent(split.stream().map(elements::get).toList(), changeDiffNodes, length,
                        linked, usageIndex));
            }
        }

        List<ChapterUnit> flatGroups = new ArrayList<>();
        for (int unit = 0; unit < plan.size(); unit++) {
            List<NarrativeElement> unitElements = plan.get(unit).stream().map(elements::get).toList();
            RawRepresentation.RepresentedUnit representedUnit = representedUnits.get(unit);

            ChapterUnit chu = new ChapterUnit();
            chu.append(representedUnit.content());
            chu.addAnchoredNodes(representedUnit.anchoredNodes());
            for (NarrativeElement element : unitElements) {
                chu.addMains(element.getMainsToSides().keySet());
            }

            flatGroups.add(chu);
        }
        if (flatGroups.size() > 1) {
            for (int i = 0; i < flatGroups.size(); i++) {
                flatGroups.get(i).setMap(RawRepresentation.chapterMap(representedUnits, i));
            }
        }

        flatCache.put(level, flatGroups);
        return flatGroups;
    }

    // The graphs of the elements, each once, in the order of the elements
    private static List<org.jgrapht.Graph<Node, org.refactoringminer.astDiff.graph.Edge>> graphsOf(List<NarrativeElement> elements) {
        List<org.jgrapht.Graph<Node, org.refactoringminer.astDiff.graph.Edge>> graphs = new ArrayList<>();
        Set<org.jgrapht.Graph<Node, org.refactoringminer.astDiff.graph.Edge>> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (NarrativeElement element : elements) {
            if (seen.add(element.getGraph())) {
                graphs.add(element.getGraph());
            }
        }
        return graphs;
    }

    // A chapter is measured as it will be printed: a change of another chapter names a diff and a chapter, which are
    // known only once the chapters are, so every change stands for one while they are planned, each diff of its own: the
    // diffs a chapter joins into one (see UnitPrinter#joinParts) read as one dependency elsewhere, which only makes
    // the chapters relying on them shorter than planned
    private static Map<Node, RawRepresentation.Presented> anyPresented(Map<Node, DiffNode> changeDiffNodes, int length) {
        Map<Node, RawRepresentation.Presented> anyPresented = new HashMap<>();
        Map<DiffNode, RawRepresentation.Presented> anyDiffs = new HashMap<>();
        changeDiffNodes.forEach((change, diffNode) -> anyPresented.put(change, anyDiffs.computeIfAbsent(diffNode, key -> {
            String number = "0".repeat(length) + Integer.toString(anyDiffs.size(), 36).toUpperCase();
            return new RawRepresentation.Presented(99, Node.PROMPT_ID_PREFIX + number.substring(number.length() - length), diffNode);
        })));
        return anyPresented;
    }

    // An element larger than the budget reads as its members, each an element of its own (see MergeGroup#memberUnits),
    // which the planner puts back together as far as the budget allows. Printed whole, such an element (the six tests
    // added to ProfileServiceTests in es_106531, 311 lines; the methods of SystemIndexMigrator its rewrite removes in
    // es_123926) is a chapter of several budgets: a reviewer reads a prompt of the size the stored reviews show to reach
    // fewer of the reviewers' comments, and a model of a small context loses its end. As members, each chapter holds the
    // members that rely on each other or share what they use, the ones of another chapter read by the parts they use
    // (their signatures and the lines they touch, naming the diff and the chapter presenting them), and a reviewer
    // judges each member with what it calls. An element within the budget is left as it is: its changes read best as the
    // one diff of their class
    //
    // An element still larger than the budget as one member reads deeper, as far as the budget asks: a class or an
    // operation added or removed whole is one change, which reads as its parts (see ChangeParts), a new file of 699 lines
    // (PopConsumerService of rocketmq_9048) as the header and the members of its class, and a member read as its parts as
    // the blocks of its body (see MergeGroup#blockUnits), a new test method of 140 lines (es_114990) as its signature and
    // the statements of its body
    private List<NarrativeElement> byMember(List<NarrativeElement> elements, int budget, int length) {
        ChangeParts parts = changeParts.computeIfAbsent(budget, key -> new ChangeParts());
        List<NarrativeElement> current = elements.stream().map(parts::rewrite).toList();
        // An element is measured with the changes of the others printed as it will print them, which splitting the others
        // changes: a member relying on the blocks of a member read apart reads their statements as dependencies, which
        // can take it over the budget (run of SystemIndexMigrator in es_123926, 5.7k tokens once the methods it calls
        // read as blocks), so the elements are split until none grows over the budget
        while (true) {
            Map<Node, DiffNode> changeDiffNodes = RawRepresentation.changeDiffNodes(current, length);
            Map<Node, RawRepresentation.Presented> anyPresented = anyPresented(changeDiffNodes, length);
            List<NarrativeElement> split = new ArrayList<>();
            for (NarrativeElement element : current) {
                split.addAll(split(element, parts, budget, length, changeDiffNodes, anyPresented, false));
            }
            // A change read as its parts is relied on by the elements around it through the parts they use
            split = split.stream().map(parts::rewrite).toList();
            split = groupsByMember(split, parts, budget, length, changeDiffNodes, anyPresented);
            if (split.size() <= current.size()) {
                return withPreambles(split);
            }
            current = split;
        }
    }

    // The license header of a file added or removed whole reads with the code of its file. Split by members (see
    // MergeGroup#memberUnits), it is a unit of its own, which printed as a diff of its own: the text every file of the
    // repository holds, 16 lines in each new file of an Apache project (four such diffs in rocketmq_9048, fifteen in
    // es_116964, placed by the planner wherever they packed, as the headers of StXMin and StYMin in the chapter after
    // their classes), which a reader of any size has to read past and a small model may take for a change to judge. As
    // one chapter, the file reads from the header of its type on (see ContextGroups#preambleEnd), and so it reads in
    // chapters: the comment joins the element holding the first code of its file after it, once the elements are split,
    // so that the split reaches as deep as before, and reads in the diff of that code, which prints from the header of the
    // type on (see ContextGroups#preambleEnd)
    private static List<NarrativeElement> withPreambles(List<NarrativeElement> elements) {
        List<NarrativeElement> joined = new ArrayList<>(elements);
        for (NarrativeElement element : elements) {
            Set<Node> mains = element.getMainsToSides().keySet();
            if (mains.isEmpty() || !mains.stream().allMatch(MergeGroup::isPreambleComment)) {
                continue;
            }
            Node comment = mains.iterator().next();
            int holder = -1;
            int first = Integer.MAX_VALUE;
            for (int i = 0; i < joined.size(); i++) {
                NarrativeElement other = joined.get(i);
                if (other == element || other.getGraph() != element.getGraph()) {
                    continue;
                }
                for (Node main : other.getMainsToSides().keySet()) {
                    if (main.getPath().equals(comment.getPath()) && main.getSrcDst().equals(comment.getSrcDst())
                            && !MergeGroup.isPreambleComment(main) && main.getTree().getPos() < first) {
                        first = main.getTree().getPos();
                        holder = i;
                    }
                }
            }
            if (holder < 0) {
                continue;
            }
            NarrativeElement holding = joined.get(holder);
            Map<Node, Set<Node>> mainsToSides = new HashMap<>(holding.getMainsToSides());
            element.getMainsToSides().forEach((main, sides) -> mainsToSides.computeIfAbsent(main, key -> new HashSet<>()).addAll(sides));
            joined.set(holder, holding.with(mainsToSides, holding.getGraph()));
            joined.remove(element);
        }
        return joined;
    }

    // Elements relying on each other, directly or through others, larger than the budget together though each fits it alone,
    // read as their members: a function class creating the factories of the evaluators generated from it, which call its
    // static fromWellKnownBinary back (StXMax of es_116964, 123 lines, and its two evaluators of 127 lines each). Whole,
    // the class is one chapter and the evaluators another, so one of them reads before what it relies on, each printing
    // the part of the other it uses, and a reviewer of the class does not see the code calling it back, nor a reviewer of
    // the evaluators the conversion they delegate to. As members, the planner puts the members relying on each other
    // together first (ChapterPlanner#mutualCoupling, see its TODO), and the chapters read after what they rely on. A group
    // within the budget is left whole, as its changes read best as the diffs of their classes, and the planner keeps it in
    // one chapter
    private static List<NarrativeElement> groupsByMember(List<NarrativeElement> elements, ChangeParts parts, int budget, int length,
                                                         Map<Node, DiffNode> changeDiffNodes,
                                                         Map<Node, RawRepresentation.Presented> anyPresented) {
        Set<Set<Node>> whole = new HashSet<>();
        while (true) {
            Set<Integer> splitting = new HashSet<>();
            List<NarrativeElement> current = elements;
            for (Set<Integer> group : relianceGroups(current, length)) {
                List<NarrativeElement> groupElements = group.stream().sorted().map(current::get).toList();
                if (group.size() > 1 && groupElements.stream().anyMatch(element -> !whole.contains(element.getMainsToSides().keySet()))
                        && ChapterPlanner.tokens(RawRepresentation.represent(groupElements, changeDiffNodes, length, anyPresented).content()) > budget) {
                    splitting.addAll(group);
                }
            }
            List<NarrativeElement> split = new ArrayList<>();
            boolean changed = false;
            for (int i = 0; i < elements.size(); i++) {
                NarrativeElement element = elements.get(i);
                if (!splitting.contains(i) || whole.contains(element.getMainsToSides().keySet())) {
                    split.add(element);
                    continue;
                }
                List<NarrativeElement> members = split(element, parts, budget, length, changeDiffNodes, anyPresented, true);
                if (members.size() <= 1) {
                    whole.add(element.getMainsToSides().keySet());
                } else {
                    changed = true;
                }
                split.addAll(members);
            }
            elements = split.stream().map(parts::rewrite).toList();
            if (!changed) {
                return elements;
            }
        }
    }

    // The groups of elements relying on each other, directly or through others; an element relying on none of the others
    // is a group alone
    private static List<Set<Integer>> relianceGroups(List<NarrativeElement> elements, int length) {
        Map<Node, Integer> presenting = new HashMap<>();
        for (int i = 0; i < elements.size(); i++) {
            for (Node change : RawRepresentation.changeDiffNodes(List.of(elements.get(i)), length).keySet()) {
                presenting.putIfAbsent(change, i);
            }
        }
        org.jgrapht.Graph<Integer, org.jgrapht.graph.DefaultEdge> reliance = new org.jgrapht.graph.DefaultDirectedGraph<>(
                org.jgrapht.graph.DefaultEdge.class);
        for (int i = 0; i < elements.size(); i++) {
            reliance.addVertex(i);
        }
        for (int i = 0; i < elements.size(); i++) {
            for (Set<Node> sides : elements.get(i).getMainsToSides().values()) {
                for (Node side : sides) {
                    Integer relied = presenting.get(side);
                    if (relied != null && relied != i) {
                        reliance.addEdge(i, relied);
                    }
                }
            }
        }
        return new org.jgrapht.alg.connectivity.KosarajuStrongConnectivityInspector<>(reliance).stronglyConnectedSets();
    }

    // The element as its members, its blocks or its parts, as far as the budget asks; with force, one step deeper even when
    // it fits the budget (see groupsByMember)
    private static List<NarrativeElement> split(NarrativeElement element, ChangeParts parts, int budget, int length,
                                                Map<Node, DiffNode> changeDiffNodes, Map<Node, RawRepresentation.Presented> anyPresented,
                                                boolean force) {
        List<Set<Node>> memberUnits = MergeGroup.memberUnits(element.getMainsToSides().keySet(), element.getGraph());
        if (!force && ChapterPlanner.tokens(RawRepresentation.represent(List.of(element), changeDiffNodes, length, anyPresented).content()) <= budget) {
            // Code moved from one member into another joins the two in one element (MergeGroup#getAllMergeGroups); in
            // chapters it reads with the member it arrives in, linked to the place it left by moved_to and moved_from
            // naming the chapter, so the planner puts each member with what it goes with: the create methods of
            // MergingDigest, which took the creation over from the TDigest factories, with the accounting of the class
            // (SHALLOW_SIZE, ramBytesUsed, close) whose invariant they keep, the factories with their callers (es_113613)
            // TODO: a member removed whole whose code all arrives in one member reads as a unit apart from that member,
            //  not with it (es_106531)
            if (memberUnits.size() <= 1 || !movesAcross(memberUnits, element.getGraph())) {
                return List.of(element);
            }
            return withoutCycles(units(element, memberUnits), element, length);
        }
        List<NarrativeElement> members = withoutCycles(units(element, memberUnits), element, length);
        if (members.size() > 1) {
            return members.stream().flatMap(member -> split(member, parts, budget, length, changeDiffNodes, anyPresented, false).stream()).toList();
        }
        // A member read as its parts (see ChangeParts) reads as the blocks of its body, each relying on the statements
        // declaring the locals it reads by them alone, and a member added, removed or moved whole with it reads apart
        // from them. A member changed in place reads as the blocks of its body too, each within the frame of the member
        // (see NarrativeElement#isBlock): processRequest of rocketmq_9048, 453 lines of which 192 change with 79
        // dependencies, is one diff of 22k tokens, more than four budgets, in which a small model loses the end, while
        // its blocks (the request checks, the subscription filters, the new branch to the pop service, the retry
        // topics) are each reviewed with what they use and read the declarations of the locals they share.
        // Blocks come before parts: a statement holding statements reads as its parts only when it alone is larger than
        // the budget, so the statements of the ifs within a new try read with the conditions they run under, rather than
        // each call apart from its if in the chapter of what it calls (rocketmq_9048 popAsync)
        // TODO: a block relies on the statements declaring the locals it reads, not on the later writes reaching its reads
        //  (es_106531), and a block of declarations alone may read in a chapter without the block reading them (es_105994)
        boolean ofParts = element.getMainsToSides().keySet().stream().allMatch(main -> main.getWhole() != null
                || main.getRM().declaredOperation() != null || main.getRM().declaredClass() != null);
        // A member changed in place within the budget reads as one diff also when a group of elements it relies on is split
        // by members (see groupsByMember): that split reads the elements as their members, and a member is the unit it
        // stops at. Read as blocks, finishResourceAndLoop of es_123926 (46 lines, one diff in one chapter at a budget of
        // 5000) read as seven diffs over six chapters, each block printing the frame of the member and the forty lines of
        // context around its own few changed lines, so a reviewer read the same method seven times in pieces and had to
        // put the edit together across chapters, which a small model does not do
        // TODO: a member added or removed whole within the budget reads as its blocks and parts when its group is split by
        //  members, the stop below covering a member changed in place alone (es_123926); and a member added whole whose own
        //  lines fit the budget reads so when what it relates to takes it over, which splitting does not shrink (es_109236)
        if (force && !ofParts && ChapterPlanner.tokens(RawRepresentation.represent(List.of(element), changeDiffNodes, length,
                anyPresented).content()) <= budget) {
            return List.of(element);
        }
        List<Set<Node>> separateBlocks = MergeGroup.blockUnits(element.getMainsToSides().keySet(), element.getGraph());
        List<Set<Node>> blockUnits = withBareFrames(withReplacements(separateBlocks, element, ofParts, budget, length), element,
                ofParts, budget, length, changeDiffNodes, anyPresented);
        List<NarrativeElement> blocks = withoutCycles(units(element, blockUnits), element, length);
        if (blocks.size() == 1 && separateBlocks.size() > 1) {
            // The blocks replace each other and read as one within the budget (see withReplacements)
            return List.of(ofParts ? blocks.get(0) : blocks.get(0).asBlock());
        }
        if (blocks.size() > 1) {
            // The blocks of a member changed in place read within the frame of the member, its other changes left out
            // (see NarrativeElement#isBlock)
            return blocks.stream().map(block -> ofParts ? block : block.asBlock())
                    .flatMap(block -> split(block, parts, budget, length, changeDiffNodes, anyPresented, false).stream()).toList();
        }
        // The largest change of the element added or removed whole reads as its parts
        List<Node> wholes = element.getMainsToSides().keySet().stream()
                .sorted(Comparator.comparingInt((Node main) -> main.getTree().getPos() - main.getTree().getEndPos()).thenComparing(Node.COMPARATOR))
                .toList();
        for (Node whole : wholes) {
            if (parts.expand(whole, element.getGraph())) {
                return split(parts.rewrite(element), parts, budget, length, changeDiffNodes, anyPresented, force);
            }
        }
        return List.of(element);
    }

    // TODO: a replacement read as one block takes the chapter holding it over the budget when what it relates to is large;
    //  leaving out relations that give a reviewer nothing (usages of a change keeping the values its users get, see the
    //  TODO on data and control flow in HunkNetwork; dependencies telling nothing beyond their names, see the TODO on noisy
    //  dependencies there) would shrink the chapter without parting the replacement (es_109236, es_112688, graal_10135,
    //  netty_14818)
    // TODO: blocks replacing each other read as one only between the same unchanged statements of the top level of the
    //  body (MergeGroup#replacedGaps): a replacement within a nested statement, or whose sides stand apart in the body,
    //  reads as its removed and its added side in different chapters (rocketmq_8403, es_107224, netty_14031)
    // The blocks of a member, those replacing each other where they stand read as one block within the budget: the
    // statements a change removes from the body, or moves out of the member, and the statements it adds in their place,
    // between the same unchanged statements (see MergeGroup#replacedGaps). Apart, a reviewer reads removed code with
    // nothing in its place and new code with no sign of what it replaced, in two chapters: the removed body of the
    // two-argument ForkingResponseHandlerRunnable constructor of es_109236 (its assert and two assignments, moved into the
    // new three-argument constructor) in one chapter and the this(handler, transportException, handler.executor())
    // replacing it in the next, behind `...`, as the three usages the constructor prints took it over the budget. To
    // judge a replacement, any reader, and a small model most of all, needs the old lines next to the new ones, as the
    // single-chapter output prints them. The budget bounds the lines of the replacement, not what it relates to: the
    // dependencies and usages of the blocks print with them however the blocks are cut, so reading the removed lines in
    // another chapter saves only those lines (183 tokens of the constructor, whose block with its usages is 2003 tokens
    // at a budget of 2000), at the cost of the reading. A replacement whose lines are larger than the budget still reads
    // as its blocks, as a rewritten member would be one chapter of several budgets again
    private static List<Set<Node>> withReplacements(List<Set<Node>> units, NarrativeElement element, boolean ofParts, int budget,
                                                    int length) {
        int count = units.size();
        int[] parents = new int[count];
        Map<String, Integer> gapUnits = new HashMap<>();
        for (int i = 0; i < count; i++) {
            parents[i] = i;
            for (String gap : MergeGroup.replacedGaps(units.get(i))) {
                Integer other = gapUnits.putIfAbsent(gap, i);
                if (other != null) {
                    parents[root(parents, i)] = root(parents, other);
                }
            }
        }
        Map<Integer, List<Integer>> groups = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            groups.computeIfAbsent(root(parents, i), key -> new ArrayList<>()).add(i);
        }
        Map<Integer, Set<Node>> merged = new HashMap<>();
        for (List<Integer> group : groups.values()) {
            Set<Node> nodes = new HashSet<>();
            group.forEach(i -> nodes.addAll(units.get(i)));
            if (group.size() < 2 || nodes.stream().allMatch(Node::isSrc) || nodes.stream().noneMatch(Node::isSrc)) {
                continue;
            }
            NarrativeElement block = units(element, List.of(nodes)).get(0);
            String lines = RawRepresentation.changeDiffNodes(List.of(ofParts ? block : block.asBlock()), length).values().stream()
                    .distinct().map(DiffNode::renderBody).collect(Collectors.joining("\n"));
            if (ChapterPlanner.tokens(lines) <= budget) {
                group.forEach(i -> merged.put(i, nodes));
            }
        }
        List<Set<Node>> paired = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Set<Node> unit = merged.getOrDefault(i, units.get(i));
            if (!paired.contains(unit)) {
                paired.add(unit);
            }
        }
        return paired;
    }

    // The frame of a statement read as its parts that holds no code of its own (see MergeGroup#bareFrames), its header
    // and its closing line, is no block of its own: the statements it holds run under its condition. As a block of its own
    // it read apart from its body: the seven-line if (rearm) added to readComplete0 of netty_14818 read its comments and
    // the two resets they explain in one chapter and, in another, `if (rearm) {`, `...` and `}` with the usages of
    // readComplete0, so a reviewer met a new if with an empty body, nothing telling where its body reads, and judged its
    // header twice; a small model reviews an empty if. A statement is read as its parts so that each of its statements
    // reads with what it relates to alone, which divides the relations of a large statement among chapters (the new
    // branch of processRequest in rocketmq_9048, 163 lines with about 70 dependencies, 9.4k tokens as one block). When
    // the frame already carries what the statement relates to, as the usages of the member the if (rearm) block carries
    // (1,999 of its 2,224 tokens), reading its statements apart divides nothing and parts the statement: it reads whole,
    // all that its block holds beyond the frame block being its own lines. Otherwise the frame reads with the first
    // statement it holds while the two fit the budget, the blocks of its other statements printing it as the structure
    // holding them
    // TODO: a frame whose relations the blocks of its statements print again (as the structure holding them) divides
    //  nothing as a block of its own, yet reads apart from its body when the body carries the relations and the two exceed
    //  the budget (es_123438)
    private static List<Set<Node>> withBareFrames(List<Set<Node>> units, NarrativeElement element, boolean ofParts, int budget,
                                                  int length, Map<Node, DiffNode> changeDiffNodes,
                                                  Map<Node, RawRepresentation.Presented> anyPresented) {
        List<Set<Node>> result = new ArrayList<>(units);
        Set<Node> changes = new HashSet<>();
        units.forEach(changes::addAll);
        for (Map.Entry<Node, Node> bare : MergeGroup.bareFrames(changes).entrySet()) {
            Node whole = bare.getKey();
            List<Set<Node>> holding = result.stream().filter(unit -> unit.stream().anyMatch(node -> node.getWhole() == whole)).toList();
            Set<Node> frame = result.stream().filter(unit -> unit.stream().anyMatch(node -> node.getWhole() == whole && node.isSpan()))
                    .findFirst().orElse(null);
            Set<Node> first = result.stream().filter(unit -> unit.contains(bare.getValue())).findFirst().orElse(null);
            if (holding.size() < 2 || frame == null || first == null || frame == first) {
                continue;
            }
            List<Set<Node>> joined = null;
            if (tokens(joinedUnits(holding), element, length, changeDiffNodes, anyPresented) - tokens(frame, element, length,
                    changeDiffNodes, anyPresented) <= ownTokens(joinedUnits(holding), element, ofParts, length)) {
                joined = holding;
            } else if (tokens(joinedUnits(List.of(frame, first)), element, length, changeDiffNodes, anyPresented) <= budget) {
                joined = List.of(frame, first);
            }
            if (joined == null) {
                continue;
            }
            Set<Node> merged = joinedUnits(joined);
            int at = result.indexOf(joined.get(0));
            result.removeAll(joined);
            result.add(Math.min(at, result.size()), merged);
        }
        return result;
    }

    private static Set<Node> joinedUnits(List<Set<Node>> units) {
        Set<Node> joined = new HashSet<>();
        units.forEach(joined::addAll);
        return joined;
    }

    // The tokens of the unit read as a block of its own, with what it relates to
    private static int tokens(Set<Node> unit, NarrativeElement element, int length, Map<Node, DiffNode> changeDiffNodes,
                              Map<Node, RawRepresentation.Presented> anyPresented) {
        return ChapterPlanner.tokens(RawRepresentation.represent(units(element, List.of(unit)), changeDiffNodes, length, anyPresented).content());
    }

    // The tokens of the lines of the unit's own diffs, without what it relates to
    private static int ownTokens(Set<Node> unit, NarrativeElement element, boolean ofParts, int length) {
        NarrativeElement block = units(element, List.of(unit)).get(0);
        return ChapterPlanner.tokens(RawRepresentation.changeDiffNodes(List.of(ofParts ? block : block.asBlock()), length).values().stream()
                .distinct().map(DiffNode::renderBody).collect(Collectors.joining("\n")));
    }

    private static int root(int[] parents, int i) {
        while (parents[i] != i) {
            parents[i] = parents[parents[i]];
            i = parents[i];
        }
        return i;
    }

    // Whether code of one unit is mapped to code of another: code moved across members (see MergeGroup#memberUnits)
    private static boolean movesAcross(List<Set<Node>> units, org.jgrapht.Graph<Node, org.refactoringminer.astDiff.graph.Edge> graph) {
        for (Set<Node> unit : units) {
            for (Node node : unit) {
                for (Node target : node.getMappingTargets(graph)) {
                    if (!unit.contains(target) && units.stream().anyMatch(other -> other.contains(target))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // The units of the element as elements of their own, each main with the sides it relies on
    private static List<NarrativeElement> units(NarrativeElement element, List<Set<Node>> units) {
        List<NarrativeElement> members = new ArrayList<>();
        for (Set<Node> unit : units) {
            Map<Node, Set<Node>> mainsToSides = new HashMap<>();
            unit.forEach(main -> mainsToSides.put(main, element.getMainsToSides().get(main)));
            members.add(element.with(mainsToSides, element.getGraph()));
        }
        return members;
    }

    // Members relying on each other, directly or through others, read as one element, as they did before the split: apart,
    // one of them reads before what it relies on whatever their order (es_113613: the AVLGroupTree constructor moved
    // into the nested tree class calls the new createIntAvlTree, which creates that class). Members out of such a cycle
    // read apart, each after what it relies on
    private static List<NarrativeElement> withoutCycles(List<NarrativeElement> members, NarrativeElement element, int length) {
        int count = members.size();
        Map<Node, Integer> presenting = new HashMap<>();
        for (int i = 0; i < count; i++) {
            for (Node change : RawRepresentation.changeDiffNodes(List.of(members.get(i)), length).keySet()) {
                presenting.putIfAbsent(change, i);
            }
        }
        boolean[][] reaches = new boolean[count][count];
        for (int i = 0; i < count; i++) {
            for (Set<Node> sides : members.get(i).getMainsToSides().values()) {
                for (Node side : sides) {
                    Integer relied = presenting.get(side);
                    if (relied != null && relied != i) {
                        reaches[i][relied] = true;
                    }
                }
            }
        }
        for (int k = 0; k < count; k++) {
            for (int i = 0; i < count; i++) {
                for (int j = 0; j < count && reaches[i][k]; j++) {
                    reaches[i][j] |= reaches[k][j];
                }
            }
        }
        Map<Integer, Map<Node, Set<Node>>> merged = new LinkedHashMap<>();
        int[] group = new int[count];
        for (int i = 0; i < count; i++) {
            group[i] = i;
            for (int j = 0; j < i; j++) {
                if (reaches[i][j] && reaches[j][i]) {
                    group[i] = group[j];
                    break;
                }
            }
            merged.computeIfAbsent(group[i], key -> new HashMap<>()).putAll(members.get(i).getMainsToSides());
        }
        if (merged.size() == 1) {
            return List.of(element);
        }
        return merged.values().stream().map(mainsToSides -> element.with(mainsToSides, element.getGraph()))
                .toList();
    }

    // An element is placed where its latest leaf is, so a change of it can come after another element relying on it;
    // the elements are kept in order but moved after every element whose changes they rely on. Test code reads after the
    // production code that does not rely on it, whatever component of related code holds them: a reviewer reads what the
    // change does before what checks it. Elements relying on each other in a cycle read from the element the rest relies
    // on most (see breakCycles)
    private static List<NarrativeElement> orderByReliance(List<NarrativeElement> elements) {
        Map<Node, Integer> mainElements = new HashMap<>();
        for (int i = 0; i < elements.size(); i++) {
            for (Node main : elements.get(i).getMainsToSides().keySet()) {
                mainElements.putIfAbsent(main, i);
            }
        }

        List<Set<Integer>> reliedElements = new ArrayList<>();
        // The tokens of the changes of each element an element relies on (see ChapterPlanner#reliance)
        List<Map<Integer, Integer>> relianceTokens = new ArrayList<>();
        for (int i = 0; i < elements.size(); i++) {
            Set<Integer> relied = new HashSet<>();
            Map<Integer, Integer> tokens = new HashMap<>();
            Set<Node> counted = new HashSet<>();
            for (Set<Node> sides : elements.get(i).getMainsToSides().values()) {
                for (Node side : sides) {
                    Integer element = mainElements.get(side);
                    if (element != null && element != i) {
                        relied.add(element);
                        if (counted.add(side)) {
                            tokens.merge(element, ChapterPlanner.tokensOf(side), Integer::sum);
                        }
                    }
                }
            }
            reliedElements.add(relied);
            relianceTokens.add(tokens);
        }
        breakCycles(reliedElements, relianceTokens);
        followShownReliance(elements, mainElements, reliedElements);

        List<Boolean> tests = elements.stream().map(element -> !element.getMainsToSides().isEmpty()
                && element.getMainsToSides().keySet().stream().allMatch(main -> LanguageKnowledge.isTest(main.getPath()))).toList();

        List<Integer> ordered = new ArrayList<>();
        Set<Integer> placed = new HashSet<>();
        while (placed.size() < elements.size()) {
            int next = -1;
            for (boolean test : List.of(false, true)) {
                for (int i = 0; i < elements.size() && next == -1; i++) {
                    if (!placed.contains(i) && tests.get(i) == test && placed.containsAll(reliedElements.get(i))) {
                        next = i;
                    }
                }
                if (next != -1) {
                    break;
                }
            }
            // Elements relying on each other keep their order (none are left once breakCycles has ordered each cycle)
            if (next == -1) {
                for (int i = 0; i < elements.size(); i++) {
                    if (!placed.contains(i)) {
                        next = i;
                        break;
                    }
                }
            }

            placed.add(next);
            ordered.add(next);
        }

        return closeBeforeReliants(ordered, reliedElements, tests).stream().map(elements::get).toList();
    }

    // A change relying on another by a relation told by links alone (see Node#getShownReliance: the code reads a field whose
    // writes the other change alters) reads after it where that makes no cycle with the reliances the order follows: what
    // close of AVLTreeDigest checks is that it releases the summary its constructor creates (es_113613), and read first it
    // releases what a reviewer has not seen reserved yet, which a small model, judging each diff as it comes, cannot pair
    // with the reserve read later; the writer read first, the reader names it by serves where it reads. Such a relation
    // closing a cycle is left to the links (relies_on names the writer read later): a changed write read by a changed member
    // relying on it in turn (netty_14818 readComplete and doBeginRead) reads in the order the reliances of the graph give
    private static void followShownReliance(List<NarrativeElement> elements, Map<Node, Integer> mainElements,
                                            List<Set<Integer>> reliedElements) {
        for (int i = 0; i < elements.size(); i++) {
            for (Node main : elements.get(i).getMainsToSides().keySet()) {
                for (Node writer : main.getShownReliance()) {
                    Integer element = mainElements.get(writer);
                    if (element != null && element != i && !reliedElements.get(i).contains(element)
                            && !reaches(reliedElements, element, i)) {
                        reliedElements.get(i).add(element);
                    }
                }
            }
        }
    }

    // Whether the element reaches the target through the elements it relies on
    private static boolean reaches(List<Set<Integer>> reliedElements, int from, int target) {
        Deque<Integer> pending = new ArrayDeque<>(List.of(from));
        Set<Integer> seen = new HashSet<>(List.of(from));
        while (!pending.isEmpty()) {
            for (int relied : reliedElements.get(pending.poll())) {
                if (relied == target) {
                    return true;
                }
                if (seen.add(relied)) {
                    pending.add(relied);
                }
            }
        }
        return false;
    }

    // Elements relying on each other, directly or through others, cannot all read after what they rely on: whatever their
    // order, one of them reads before code it relies on, which reads as a diff only later (relies_on names it) and is
    // judged without it. The least of such code reads ahead of its review when the group reads from the element the
    // others rely on most, as ChapterPlanner#cycleOrder reads a group of chapters relying on each other: each next element
    // is the one the elements left rely on most, by the tokens of the changes they rely on, less what it relies on of
    // them, ties by their order. The reliance of an element on one of its group read after it is dropped, so the placing
    // by reliance reads the group in that order. Read as it was left, the callback cycle of es_123926 read the method
    // starting a feature migration (startFeatureMigration, handing migrateResource to updateTaskState as its callback)
    // before the migration it runs, which the whole cycle relies on, and a reader in order judged the start without it.
    // The order is only as good as the reliance it weighs: a relation that is not one ties unrelated code into a group
    // (es_116964: OverrideRelations#processOverrideCalls relates the new field().dataType() of StXMax to the new dataType()
    // overrides of its sibling functions, which pulls StXMin and StYMin away from their evaluators)
    private static void breakCycles(List<Set<Integer>> reliedElements, List<Map<Integer, Integer>> relianceTokens) {
        org.jgrapht.Graph<Integer, org.jgrapht.graph.DefaultEdge> reliance = new org.jgrapht.graph.DefaultDirectedGraph<>(
                org.jgrapht.graph.DefaultEdge.class);
        for (int i = 0; i < reliedElements.size(); i++) {
            reliance.addVertex(i);
        }
        for (int i = 0; i < reliedElements.size(); i++) {
            for (int relied : reliedElements.get(i)) {
                reliance.addEdge(i, relied);
            }
        }
        for (Set<Integer> group : new org.jgrapht.alg.connectivity.KosarajuStrongConnectivityInspector<>(reliance).stronglyConnectedSets()) {
            if (group.size() < 2) {
                continue;
            }
            List<Integer> left = new ArrayList<>(new TreeSet<>(group));
            List<Integer> ordered = new ArrayList<>();
            while (!left.isEmpty()) {
                int best = left.get(0);
                int bestWeight = Integer.MIN_VALUE;
                for (int candidate : left) {
                    int weight = 0;
                    for (int other : left) {
                        if (other != candidate) {
                            weight += relianceTokens.get(other).getOrDefault(candidate, 0)
                                    - relianceTokens.get(candidate).getOrDefault(other, 0);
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
            for (int i = 0; i < ordered.size(); i++) {
                reliedElements.get(ordered.get(i)).removeAll(ordered.subList(i + 1, ordered.size()));
            }
        }
    }

    // An element others rely on sits as close as possible before the first of them, as the representation tells the reviewer
    // (see RawRepresentation): read at the top of a chapter, a new type or a constant only later diffs use is out of mind
    // when they come, and it splits code read together (a broker change and the client using what it returns, a field and
    // its accessors). The order is built from the end: an element is placed once every element relying on it is, and at
    // once, so it reads right before the first of them, the element placed last freeing it; elements
    // nothing relies on keep their order, as do the elements placed together. Elements relying on each other keep their
    // order as well, the latest first. Production code relied on by test code stays with the production code, which a
    // reviewer reads before what checks it (see orderByReliance)
    private static List<Integer> closeBeforeReliants(List<Integer> ordered, List<Set<Integer>> reliedElements,
                                                     List<Boolean> tests) {
        Map<Integer, Integer> position = new HashMap<>();
        for (int i = 0; i < ordered.size(); i++) {
            position.put(ordered.get(i), i);
        }
        Map<Integer, Integer> unplacedReliants = new HashMap<>();
        for (int element : ordered) {
            for (int relied : reliedElements.get(element)) {
                unplacedReliants.merge(relied, 1, Integer::sum);
            }
        }
        Comparator<Integer> latestFirst = Comparator.comparingInt((Integer element) -> position.get(element)).reversed();
        Deque<Integer> freed = new ArrayDeque<>();
        TreeSet<Integer> rest = new TreeSet<>(latestFirst);
        rest.addAll(ordered);
        Deque<Integer> result = new ArrayDeque<>();
        while (!rest.isEmpty()) {
            Integer next = freed.poll();
            if (next == null) {
                next = rest.stream().filter(element -> unplacedReliants.getOrDefault(element, 0) == 0).findFirst()
                        .orElse(rest.first());
            }
            if (!rest.remove(next)) {
                continue;
            }
            result.addFirst(next);
            // The elements the placed one frees read right before it, the latest of them closest
            List<Integer> freedByNext = new ArrayList<>();
            for (int relied : reliedElements.get(next)) {
                if (unplacedReliants.merge(relied, -1, Integer::sum) == 0 && rest.contains(relied)
                        && (tests.get(relied) || !tests.get(next))) {
                    freedByNext.add(relied);
                }
            }
            freedByNext.sort(latestFirst.reversed());
            freedByNext.forEach(freed::push);
        }
        return new ArrayList<>(result);
    }

    public int getProgress(GrainLevel grainLevel) {
        return progressMap.getOrDefault(grainLevel, 0);
    }

    public void incrementProgress(GrainLevel grainLevel) {
        progressMap.put(grainLevel, getProgress(grainLevel) + 1);
    }

    private List<TraversalPattern> sortPatterns(List<TraversalPattern> patterns) {
        int n = patterns.size();
        if (n == 0) return Collections.emptyList();

        Map<TraversalPattern, Integer> priority = new HashMap<>();
        Map<TraversalPattern, List<TraversalPattern>> adj = new HashMap<>();
        Map<TraversalPattern, Integer> inDegree = new HashMap<>();

        for (int i = 0; i < n; i++) {
            TraversalPattern p = patterns.get(i);
            priority.put(p, i);
            adj.put(p, new ArrayList<>());
            inDegree.put(p, 0);
        }

        for (TraversalPattern p1 : patterns) {
            for (TraversalPattern p2 : patterns) {
                if (p1 != p2 && p1.dependsOn(p2)) {
                    adj.get(p2).add(p1);
                    inDegree.put(p1, inDegree.get(p1) + 1);
                }
            }
        }

        PriorityQueue<TraversalPattern> pq = new PriorityQueue<>(Comparator.comparingInt(priority::get));
        for (TraversalPattern p : patterns) {
            if (inDegree.get(p) == 0) {
                pq.add(p);
            }
        }

        List<TraversalPattern> result = new ArrayList<>();
        while (!pq.isEmpty()) {
            TraversalPattern p = pq.poll();
            result.add(p);
            for (TraversalPattern neighbor : adj.get(p)) {
                inDegree.put(neighbor, inDegree.get(neighbor) - 1);
                if (inDegree.get(neighbor) == 0) {
                    pq.add(neighbor);
                }
            }
        }

        if (result.size() < n) {
            Set<TraversalPattern> resultSet = new HashSet<>(result);
            for (TraversalPattern p : patterns) {
                if (!resultSet.contains(p)) {
                    result.add(p);
                }
            }
        }

        return result;
    }

    public static class ChapterUnit {
        private List<String> contents = new ArrayList<>();
        private final Set<ReviewNode> anchoredNodes = new HashSet<>();
        private Set<ReviewNode> mains = new HashSet<>();
        // What the other chapters of the narrative change and how this one relates to them; none for a single chapter
        @Nullable
        private String map;

        @Nullable
        public String getMap() {
            return map;
        }

        void setMap(String map) {
            this.map = map;
        }

        // The chapter as a reviewer reads it: where it stands among the chapters, then its elements
        public String getPromptContent() {
            return map == null ? getContent() : map + "\n" + getContent();
        }

        public void append(String content) {
            contents.add(content);
        }

        void append(List<String> contents) {
            this.contents.addAll(contents);
        }

        public String getContent() {
            return String.join("\n", contents);
        }

        public Set<ReviewNode> getMains() {
            return mains;
        }

        public void addMains(Set<? extends ReviewNode> mains) {
            this.mains.addAll(mains);
        }

      public Set<ReviewNode> getAnchoredNodes() {
        return anchoredNodes;
      }

      public void addAnchoredNodes(Set<ReviewNode> anchoredNodes) {
          this.anchoredNodes.addAll(anchoredNodes);
        }

        public int lines() {
            return getContent().split("\n").length;
        }
    }
}
