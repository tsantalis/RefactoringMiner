package org.refactoringminer.astDiff.tests;

import com.google.gson.Gson;
import org.jgrapht.Graph;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.opentest4j.AssertionFailedError;
import org.refactoringminer.astDiff.graph.DiffNode;
import org.refactoringminer.astDiff.graph.Driver;
import org.refactoringminer.astDiff.graph.Edge;
import org.refactoringminer.astDiff.graph.Node;
import org.refactoringminer.astDiff.graph.ReviewNode;
import org.refactoringminer.astDiff.graph.cluster.Cluster;
import org.refactoringminer.astDiff.graph.cluster.Clusterer;
import org.refactoringminer.astDiff.graph.cluster.traverse.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Guards the representation the narrator gives to a reviewing agent (the chapters of {@link GrainLevel#SINGLE}) on
 * reviewed samples of the dataset. Each case is a pull request revision whose output was read against the raw diff
 * and the code of both revisions; its expectations pin what the output got right, in terms that survive unrelated
 * improvements (an exact hunk, a dependency, a link, an order), not the whole output.
 * <p>
 * The output is not ideal yet for every case. An expectation with a {@code todo} states the ideal output and why it
 * is not reached: it is reported as skipped while it fails, and fails once it holds, so that its {@code todo} and the
 * notes of its case are updated. The notes of a case describe what is still missing or noisy in its output.
 * <p>
 * Every case also checks the invariants of the representation (see {@link #testInvariants}). The output of each case
 * is written to {@value #ACTUAL_DIR}, to be compared with the expectations. A case is added by its dataset entry, its
 * repository, the base commit of its pull request and the commit its reviews were submitted on; its expectations are written from its output once that output was read against
 * the raw diff of the range and the code of both revisions. The files a case reads are cached in {@value #CACHE_PATH}:
 * a case already cached runs with no GitHub access, and a new one reads GitHub once, with the token of
 * github-oauth.properties.
 */
public class RepresentationTest {

    private static final String ORACLE_DATA_PATH = "src/test/resources/narrator/representations.json";
    private static final String ACTUAL_DIR = "build/narrator/representations";
    // The outputs of the cases as chapters of a budget of tokens (see ChapterPlanner), small enough to split most cases
    private static final String CHAPTERS_DIR = "build/narrator/chapters";
    private static final int CHAPTER_BUDGET = 2000;
    // The files read from GitHub, kept so that later runs need no GitHub access
    private static final String CACHE_PATH = "src/test/resources/oracle/commits";
    private static final Pattern ELEMENT = Pattern.compile("<(diff|dependency|usage)((?: [a-z_]+=\"[^\"]*\")*)>\\n(.*?)\\n</\\1>", Pattern.DOTALL);
    private static final Pattern ATTRIBUTE = Pattern.compile("([a-z_]+)=\"([^\"]*)\"");
    private static final Map<String, Representation> REPRESENTATIONS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String, List<Cluster>> CLUSTERS = new java.util.concurrent.ConcurrentHashMap<>();
    // The cases of the chapters oracle built at once: they are large, and three fit the heap of the test JVM (4 GB) with
    // room to spare (they pass within 3 GB), building them about twice as fast as one at a time
    private static final java.util.concurrent.Semaphore CHAPTER_BUILDS = new java.util.concurrent.Semaphore(3);
    // The expectations of a case run in parallel: the first builds its representation, the others wait for it
    private static final Map<String, Object> LOADING = new java.util.concurrent.ConcurrentHashMap<>();

    static {
        // The cases share one JVM, and the HTTP/2 connection of the default connector gets its streams reset while
        // downloading the recursive trees of large repositories one after the other
        System.setProperty("test.github.connector", "urlconnection");
        System.setProperty(Driver.CACHE_PROPERTY, CACHE_PATH);
    }

    static Stream<TestCase> testCases() throws IOException {
        String content = Files.readString(Path.of(ORACLE_DATA_PATH));
        List<TestCase> cases = new Gson().fromJson(content, new com.google.gson.reflect.TypeToken<List<TestCase>>(){}.getType());
        return cases.stream();
    }

    static Stream<Arguments> expectations() throws IOException {
        return testCases().flatMap(testCase -> testCase.expectations.stream().map(expectation -> Arguments.of(testCase, expectation)));
    }

    /**
     * The output reads in the order it claims and names each change once: an element serves only diffs printed after
     * it in its chapter, a diff relies_on only diffs printed after it in its chapter, a usage uses only diffs printed before it in its chapter (a dependency only diffs of its chapter),
     * diff ids are unique and no longer than needed, a dependency is printed once per chapter, every change of the graph
     * is presented by a diff, and the output holds nothing but elements (a location holding code breaks one).
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("testCases")
    public void testInvariants(TestCase testCase) throws Exception {
        Representation representation = load(testCase);

        Set<String> ids = new HashSet<>();
        for (Element element : representation.elements) {
            if (element.kind.equals("diff")) {
                String id = element.attributes.get("id");
                Assertions.assertTrue(ids.add(id), "Diff id printed twice: " + id);
                // A longer id only follows from two diffs presenting the same changes
                Assertions.assertEquals(Node.PROMPT_ID_PREFIX.length() + Node.PROMPT_ID_LENGTH, id.length(), "Diff id longer than needed: " + id);
            }
        }

        Set<String> dependencies = new HashSet<>();
        for (Element element : representation.elements) {
            for (String served : element.list("serves")) {
                Element servedElement = representation.diff(served);
                Assertions.assertNotNull(servedElement, "Serves a diff not printed: " + served + " in\n" + element);
                Assertions.assertEquals(element.chapter, servedElement.chapter, "Serves a diff of another chapter: " + served + " in\n" + element);
                Assertions.assertTrue(element.index < servedElement.index, "Serves a diff printed before it: " + served + " in\n" + element);
            }
            for (String relied : element.list("relies_on")) {
                Element reliedElement = representation.diff(relied);
                Assertions.assertNotNull(reliedElement, "Relies on a diff not printed: " + relied + " in\n" + element);
                Assertions.assertEquals(element.chapter, reliedElement.chapter, "Relies on a later diff of another chapter: " + relied + " in\n" + element);
                Assertions.assertTrue(element.index < reliedElement.index, "Relies on a later diff printed before it: " + relied + " in\n" + element);
            }
            for (String used : element.list("uses")) {
                Element usedElement = representation.diff(used);
                Assertions.assertNotNull(usedElement, "Uses a diff not printed: " + used + " in\n" + element);
                Assertions.assertEquals(element.chapter, usedElement.chapter, "Uses a diff of another chapter: " + used + " in\n" + element);
                // A dependency bridging diffs reads after the diffs it uses but those relying on it themselves
                if (element.kind.equals("usage")) {
                    Assertions.assertTrue(usedElement.index < element.index, "Uses a diff printed after it: " + used + " in\n" + element);
                }
            }
            for (String moved : element.list("moved_to", "moved_from")) {
                Assertions.assertNotNull(representation.diff(moved), "Moves to or from a diff not printed: " + moved + " in\n" + element);
            }
            if (element.kind.equals("dependency")) {
                Assertions.assertTrue(dependencies.add(element.chapter + "\n" + element.attributes.get("location") + "\n" + element.body),
                        "Dependency printed twice in a chapter:\n" + element);
            }
        }

        Assertions.assertEquals(List.of(), representation.unpresentedChanges, "Changes presented by no diff");
        Assertions.assertEquals(List.of(), representation.unparsed, "Text of the output that is no element");
    }

    /**
     * The output split into chapters of a budget (see {@link ChapterPlanner}) keeps those invariants in each chapter, and
     * loses nothing: every change is presented by a diff of one chapter, and a change a chapter prints as a dependency
     * names the diffs presenting it in the chapter reviewing it.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("testCases")
    public void testChapters(TestCase testCase) throws Exception {
        checkChapters(load(testCase, CHAPTER_BUDGET));
    }

    static void checkChapters(Representation representation) {
        checkChapterLinks(representation);
        Assertions.assertEquals(List.of(), representation.servingBackwards(), "Elements serving a diff printed before them");
        Assertions.assertEquals(List.of(), representation.unpresentedChanges, "Changes presented by no diff");
    }

    /**
     * What splitting an output into chapters must keep whatever the output is: diff ids are unique, an element serves
     * only diffs of its chapter and uses diffs of its chapter or of others it names with their chapter, a diff relies_on diffs printed after it in its chapter or diffs of later
     * chapters it names with their chapter, a change a chapter prints as a dependency names a diff of another chapter and
     * that chapter, and the output holds nothing but elements.
     */
    static void checkChapterLinks(Representation representation) {
        Set<String> ids = new HashSet<>();
        for (Element element : representation.elements) {
            if (element.kind.equals("diff")) {
                Assertions.assertTrue(ids.add(element.attributes.get("id")), "Diff id printed twice: " + element.attributes.get("id"));
            }
        }
        for (Element element : representation.elements) {
            for (String served : element.list("serves")) {
                Element servedElement = representation.diff(served);
                Assertions.assertNotNull(servedElement, "Serves a diff not printed: " + served + " in\n" + element);
                Assertions.assertEquals(element.chapter, servedElement.chapter, "Serves a diff of another chapter: " + served + " in\n" + element);
            }
            // An element uses diffs of its chapter, or diffs of other chapters it names with their chapter
            for (String used : element.list("uses")) {
                String id = used.replaceAll(" in chapter \\d+$", "");
                Element usedElement = representation.diff(id);
                Assertions.assertNotNull(usedElement, "Uses a diff not printed: " + used + " in\n" + element);
                if (used.equals(id)) {
                    Assertions.assertEquals(element.chapter, usedElement.chapter, "Uses a diff of another chapter without naming it: " + used + " in\n" + element);
                } else {
                    Assertions.assertEquals(id + " in chapter " + (usedElement.chapter + 1), used, "Names the chapter of a used diff wrong: " + used + " in\n" + element);
                    Assertions.assertNotEquals(element.chapter, usedElement.chapter, "Names the chapter of a used diff of its own chapter: " + used + " in\n" + element);
                }
            }
            // A link names a diff of its chapter alone and a diff of another chapter with that chapter; a dependency carries
            // the links of the diff presenting it in another chapter, which may name any chapter
            for (String kind : List.of("moved_to", "moved_from", "relies_on")) {
                for (String linked : element.list(kind)) {
                    String id = linked.replaceAll(" in chapter \\d+$", "");
                    Element linkedElement = representation.diff(id);
                    Assertions.assertNotNull(linkedElement, "Links a diff not printed: " + linked + " in\n" + element);
                    if (linked.equals(id)) {
                        Assertions.assertEquals(element.chapter, linkedElement.chapter, "Links a diff of another chapter without naming it: " + linked + " in\n" + element);
                    } else {
                        Assertions.assertEquals(id + " in chapter " + (linkedElement.chapter + 1), linked, "Names the chapter of a linked diff wrong: " + linked + " in\n" + element);
                        Assertions.assertNotEquals(element.chapter, linkedElement.chapter, "Names the chapter of a linked diff of its own chapter: " + linked + " in\n" + element);
                    }
                }
            }
            if (!element.list("relies_on").isEmpty()) {
                Assertions.assertTrue(element.kind.equals("diff") || !element.list("diff").isEmpty(),
                        "Relies on a diff, being neither a diff nor a change of another chapter: " + element);
            }
            // A diff relies on a diff printed after it in its chapter, or on a diff of a later chapter it names with that chapter
            for (String relied : element.kind.equals("diff") ? element.list("relies_on") : List.<String>of()) {
                String id = relied.replaceAll(" in chapter \\d+$", "");
                Element reliedElement = representation.diff(id);
                Assertions.assertNotNull(reliedElement, "Relies on a diff not printed: " + relied + " in\n" + element);
                if (relied.equals(id)) {
                    Assertions.assertEquals(element.chapter, reliedElement.chapter, "Relies on a diff of another chapter without naming it: " + relied + " in\n" + element);
                    Assertions.assertTrue(element.index < reliedElement.index, "Relies on a later diff printed before it: " + relied + " in\n" + element);
                } else {
                    Assertions.assertEquals(id + " in chapter " + (reliedElement.chapter + 1), relied, "Names the chapter of a relied diff wrong: " + relied + " in\n" + element);
                    Assertions.assertTrue(element.chapter < reliedElement.chapter, "Relies on a diff of an earlier chapter: " + relied + " in\n" + element);
                }
            }
            List<String> chapters = element.list("chapter");
            for (String presenting : element.list("diff")) {
                Element presentingElement = representation.diff(presenting);
                Assertions.assertNotNull(presentingElement, "Names a diff not printed: " + presenting + " in\n" + element);
                Assertions.assertNotEquals(element.chapter, presentingElement.chapter, "Names a diff of its own chapter: " + presenting + " in\n" + element);
                Assertions.assertTrue(chapters.contains(String.valueOf(presentingElement.chapter + 1)),
                        "Names a diff of a chapter it does not name: " + presenting + " in\n" + element);
            }
        }
        Assertions.assertEquals(List.of(), representation.unparsed, "Text of the output that is no element");
    }

    /**
     * The output of a case is the same however often it is built: a reviewer, and an expectation, must not get one of
     * two representations by chance.
     */
    @Test
    public void testDeterministic() throws Exception {
        TestCase testCase = testCases().filter(candidate -> candidate.dataset.equals("elastic_elasticsearch_110046")).findFirst().orElseThrow();
        Representation first = build(testCase, ChapterPlanner.UNLIMITED, false);
        for (int build = 0; build < 12; build++) {
            Assertions.assertEquals(first.elements, build(testCase, ChapterPlanner.UNLIMITED, false).elements,
                    "The output of " + testCase + " differs between two builds");
        }
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("expectations")
    public void testExpectation(TestCase testCase, Expectation expectation) throws Throwable {
        Representation representation = load(testCase);
        try {
            expectation.check(representation);
        } catch (AssertionFailedError failure) {
            if (expectation.todo == null) {
                throw failure;
            }
            Assumptions.abort("TODO, " + expectation.todo + ": " + failure.getMessage());
        }
        if (expectation.todo != null) {
            Assertions.fail("The ideal of this expectation is reached; remove its todo and update the notes of " + testCase + ": "
                    + expectation.todo);
        }
    }

    private static Representation load(TestCase testCase) throws Exception {
        return load(testCase, ChapterPlanner.UNLIMITED);
    }

    /**
     * The output of a case of the chapters oracle within its budget; its output as one chapter is built from the same
     * graph and written too, to read the chapters against. Such cases are large, so few of their graphs are built at once
     * (see {@link #CHAPTER_BUILDS}).
     */
    static Representation loadChapters(TestCase testCase) throws Exception {
        String key = testCase.dataset + "-" + testCase.commit;
        synchronized (LOADING.computeIfAbsent(key, k -> new Object())) {
            if (!REPRESENTATIONS.containsKey(key + "-" + testCase.budget)) {
                CHAPTER_BUILDS.acquire();
                try {
                    build(testCase, ChapterPlanner.UNLIMITED, true);
                    build(testCase, testCase.budget, false);
                } finally {
                    CHAPTER_BUILDS.release();
                }
            }
        }
        return REPRESENTATIONS.get(key + "-" + testCase.budget);
    }

    /**
     * The output of a case within the budget. The outputs this class reads, as one chapter and within
     * {@link #CHAPTER_BUDGET}, are built together from one graph.
     */
    static Representation load(TestCase testCase, int budget) throws Exception {
        String key = testCase.dataset + "-" + testCase.commit + "-" + budget;
        synchronized (LOADING.computeIfAbsent(testCase.dataset + "-" + testCase.commit, k -> new Object())) {
            Representation representation = REPRESENTATIONS.get(key);
            if (representation != null) {
                return representation;
            }
            if (budget != ChapterPlanner.UNLIMITED && budget != CHAPTER_BUDGET) {
                return build(testCase, budget, false);
            }
            build(testCase, ChapterPlanner.UNLIMITED, true);
            build(testCase, CHAPTER_BUDGET, false);
            return REPRESENTATIONS.get(key);
        }
    }

    private static Representation build(TestCase testCase, int budget, boolean keepGraph) throws Exception {
        Representation representation;

        String url = "https://github.com/" + testCase.repository + "/compare/" + testCase.base_commit + "..." + testCase.commit;

        // The graph of a case is built once for the budgets it is read with, and let go once they all are
        List<Cluster> clusters = CLUSTERS.get(testCase.dataset + "-" + testCase.commit);
        if (clusters == null) {
            Graph<Node, Edge> graph = Driver.getCompareGraph(url);
            clusters = new Clusterer(graph).getClusters();
        }
        if (keepGraph) {
            CLUSTERS.put(testCase.dataset + "-" + testCase.commit, clusters);
        } else {
            CLUSTERS.remove(testCase.dataset + "-" + testCase.commit);
        }
        List<Narrator.ChapterUnit> chapters = chapters(clusters, budget);

        List<Element> elements = new ArrayList<>();
        List<String> maps = new ArrayList<>();
        List<Integer> chapterTokens = new ArrayList<>();
        List<String> unparsed = new ArrayList<>();
        Set<Node> presented = new HashSet<>();
        StringBuilder output = new StringBuilder();
        for (int i = 0; i < chapters.size(); i++) {
            String chapter = chapters.get(i).getContent();
            output.append("===== CHAPTER ").append(i + 1).append("/").append(chapters.size()).append(" =====\n")
                    .append(chapters.get(i).getPromptContent()).append("\n");

            maps.add(chapters.get(i).getMap() == null ? "" : chapters.get(i).getMap());
            chapterTokens.add(ChapterPlanner.tokens(chapter));

            String outside = ELEMENT.matcher(chapter).replaceAll("").strip();
            if (!outside.isEmpty()) {
                unparsed.add("chapter " + (i + 1) + ": " + outside.substring(0, Math.min(300, outside.length())));
            }

            Matcher matcher = ELEMENT.matcher(chapter);
            while (matcher.find()) {
                Map<String, String> attributes = new LinkedHashMap<>();
                Matcher attribute = ATTRIBUTE.matcher(matcher.group(2));
                while (attribute.find()) {
                    attributes.put(attribute.group(1), attribute.group(2));
                }
                elements.add(new Element(i, elements.size(), matcher.group(1), attributes, matcher.group(3)));
            }

            for (ReviewNode node : chapters.get(i).getAnchoredNodes()) {
                if (node instanceof DiffNode diffNode) {
                    presented.addAll(diffNode.getSrcChanges());
                    presented.addAll(diffNode.getDstChanges());
                }
            }
        }
        // A change read as its parts in a chapter too small for it (see ChangeParts) is presented by the diffs of its parts
        boolean grew = true;
        while (grew) {
            grew = false;
            for (Node node : new ArrayList<>(presented)) {
                Node whole = node.getWhole();
                if (whole != null && !presented.contains(whole) && presented.containsAll(whole.getParts())) {
                    presented.add(whole);
                    grew = true;
                }
            }
        }

        List<String> unpresentedChanges = new ArrayList<>();
        for (Cluster cluster : clusters) {
            for (Node node : cluster.getGraph().vertexSet()) {
                if (node.isBase() && !presented.contains(node)) {
                    unpresentedChanges.add(node.getId());
                }
            }
        }

        String directory = budget == ChapterPlanner.UNLIMITED ? ACTUAL_DIR : CHAPTERS_DIR;
        Files.createDirectories(Path.of(directory));
        Files.writeString(Path.of(directory, testCase.dataset + "-" + testCase.commit + ".txt"), output.toString());

        representation = new Representation(elements, unpresentedChanges, maps, chapterTokens, unparsed);
        REPRESENTATIONS.put(testCase.dataset + "-" + testCase.commit + "-" + budget, representation);
        return representation;
    }

    /** The chapters of {@link GrainLevel#SINGLE} within the budget, with the shortest prompt ids that tell its diffs apart. */
    private static List<Narrator.ChapterUnit> chapters(List<Cluster> clusters, int budget) {
        List<TraversalPattern> patterns = new ArrayList<>();
        for (Cluster cluster : clusters) {
            patterns.add(new TraversalEngine(cluster).get());
        }
        TraversalPattern root = patterns.size() == 1 ? patterns.get(0) : new TraversalComponent(patterns, ReasonType.CONTEXT);

        List<Narrator.ChapterUnit> chapters = null;
        for (int length = Node.PROMPT_ID_LENGTH; length <= Node.MAX_PROMPT_ID_LENGTH; length++) {
            chapters = root.getNarrator().getFlatChapters(GrainLevel.SINGLE, length, true, budget);
            List<String> promptIds = chapters.stream().flatMap(chapter -> chapter.getAnchoredNodes().stream())
                    .map(ReviewNode::getPromptId).toList();
            if (promptIds.size() == new HashSet<>(promptIds).size()) {
                break;
            }
        }
        return chapters;
    }

    record Element(int chapter, int index, String kind, Map<String, String> attributes, String body) {
        List<String> list(String... attributeNames) {
            List<String> values = new ArrayList<>();
            for (String attributeName : attributeNames) {
                String value = attributes.get(attributeName);
                if (value != null) {
                    values.addAll(Arrays.asList(value.split(", ")));
                }
            }
            return values;
        }

        boolean changes(String file, String code) {
            if (!kind.equals("diff") || !attributes.getOrDefault("location", "").startsWith(file)) {
                return false;
            }
            return body.lines().anyMatch(line -> !line.isEmpty() && line.charAt(0) != ' ' && line.substring(1).trim().equals(code.trim()));
        }

        @Override
        public String toString() {
            StringBuilder element = new StringBuilder("<").append(kind);
            attributes.forEach((name, value) -> element.append(' ').append(name).append("=\"").append(value).append('"'));
            return element.append(">\n").append(body).append("\n</").append(kind).append('>').toString();
        }
    }

    record Representation(List<Element> elements, List<String> unpresentedChanges, List<String> maps, List<Integer> chapterTokens,
                          List<String> unparsed) {
        /** The elements serving a diff printed before them in their chapter, each with that diff. */
        List<String> servingBackwards() {
            List<String> backwards = new ArrayList<>();
            for (Element element : elements) {
                for (String served : element.list("serves")) {
                    Element servedElement = diff(served);
                    if (servedElement != null && servedElement.chapter == element.chapter && servedElement.index < element.index) {
                        backwards.add((element.kind.equals("diff") ? element.attributes.get("id") : element.kind + " at " + element.attributes.get("location"))
                                + " serves " + served);
                    }
                }
            }
            return backwards;
        }

        /** The chapters relying on a chapter that reads after them, as their maps tell, each with that chapter. */
        List<String> relyingForwards() {
            List<String> forwards = new ArrayList<>();
            // The chapters it relies on reading before it, and apart those reading after it
            Pattern relied = Pattern.compile("this chapter relies on:? chapters? ([0-9, ]+)");
            for (int i = 0; i < maps.size(); i++) {
                Matcher matcher = relied.matcher(maps.get(i));
                while (matcher.find()) {
                    for (String chapter : matcher.group(1).split(", ")) {
                        if (Integer.parseInt(chapter.trim()) > i + 1) {
                            forwards.add("chapter " + (i + 1) + " relies on chapter " + chapter.trim());
                        }
                    }
                }
            }
            return forwards;
        }

        Element diff(String id) {
            return elements.stream().filter(element -> element.kind.equals("diff") && id.equals(element.attributes.get("id")))
                    .findFirst().orElse(null);
        }

        List<Element> located(String kind, String location, String body) {
            return elements.stream().filter(element -> element.kind.equals(kind)
                    && (location == null || location.equals(element.attributes.get("location")))
                    && (body == null || body.equals(element.body))).toList();
        }

        /** The only element (of the kind, when given) whose code holds the snippet. */
        Element holding(String snippet, String kind) {
            List<Element> holding = elements.stream()
                    .filter(element -> (kind == null || element.kind.equals(kind)) && element.body.contains(snippet)).toList();
            Assertions.assertEquals(1, holding.size(), "Elements holding <" + snippet + ">: " + holding);
            return holding.get(0);
        }
    }

    public static class TestCase {
        public String dataset;
        public String repository;
        public String commit;
        public String base_commit;
        public String description;
        // The tokens of a chapter, for a case of the chapters oracle (see ChapterRepresentationTest)
        public Integer budget;
        public List<String> notes = List.of();
        public List<Expectation> expectations = List.of();

        @Override
        public String toString() {
            return dataset + " (" + commit.substring(0, 8) + ")";
        }
    }

    /**
     * What the output of a case must show, by its kind:
     * <ul>
     *   <li>{@code diff}: the diff at {@code location} printed exactly as {@code body}.</li>
     *   <li>{@code dependency}: {@code count} (1 unless given) dependencies at {@code location} printed exactly as
     *   {@code body}.</li>
     *   <li>{@code unchanged}: no diff of {@code file} marks {@code code} (a whole line, trimmed) as removed or added.</li>
     *   <li>{@code usage}: the usage at {@code location} printed exactly as {@code body}.</li>
     *   <li>{@code serves}: the element holding {@code from} serves the diff holding {@code to}.</li>
     *   <li>{@code relies}: the diff holding {@code from} relies on the diff holding {@code to}, printed after it
     *   (relies_on).</li>
     *   <li>{@code uses}: the usage or the dependency holding {@code from} uses the diff holding {@code to}.</li>
     *   <li>{@code order}: the element holding {@code before} is printed before the element holding {@code after}.</li>
     *   <li>{@code diffs}: {@code count} diffs at {@code location}.</li>
     *   <li>{@code contains} / {@code absent}: some element ({@code count} elements, when given) holds {@code text} / no
     *   element holds it; only elements of the kind {@code of} ({@code diff}, {@code dependency} or {@code usage}) count,
     *   when given.</li>
     * </ul>
     * And, for an output of several chapters (see ChapterRepresentationTest):
     * <ul>
     *   <li>{@code together}: the diff holding {@code from} and the diff holding {@code to} are printed in one chapter.</li>
     *   <li>{@code chapter_order}: the diff holding {@code before} reads before the diff holding {@code after}: in an
     *   earlier chapter, or earlier in the same chapter.</li>
     *   <li>{@code part}: some chapter prints a dependency at {@code location} exactly as {@code body}, carrying the id of
     *   the diff holding {@code to}, of another chapter: the part of that change the chapter uses.</li>
     *   <li>{@code names}: every dependency holding {@code from} (one at least) carries the id of the diff holding
     *   {@code to} and the number of its chapter.</li>
     *   <li>{@code map}: the map of the chapter of the diff holding {@code from} holds {@code text}.</li>
     *   <li>{@code budget}: no chapter is larger than {@code count} tokens.</li>
     *   <li>{@code chapters}: the output has {@code count} chapters at most.</li>
     *   <li>{@code reliance_order}: no chapter relies on a chapter reading after it.</li>
     *   <li>{@code serves_order}: no element serves a diff printed before it in its chapter.</li>
     *   <li>{@code presented}: every change is presented by a diff.</li>
     * </ul>
     */
    public static class Expectation {
        public String description;
        public String kind;
        public String location;
        public String body;
        public String file;
        public String code;
        public String from;
        public String to;
        public String before;
        public String after;
        public String text;
        public Integer count;
        public String of;
        public String todo;

        void check(Representation representation) {
            switch (kind) {
                case "diff" -> Assertions.assertEquals(1, representation.located("diff", location, body).size(),
                        "Diff not printed as expected; diffs at the location: " + representation.located("diff", location, null));
                case "dependency" -> Assertions.assertEquals(count == null ? 1 : count, representation.located("dependency", location, body).size(),
                        "Dependencies printed so at the location; dependencies at the location: " + representation.located("dependency", location, null));
                case "usage" -> Assertions.assertEquals(1, representation.located("usage", location, body).size(),
                        "Usage not printed as expected; usages at the location: " + representation.located("usage", location, null));
                case "uses" -> {
                    Element used = representation.holding(to, "diff");
                    Element using = representation.holding(from, null);
                    Assertions.assertTrue(using.list("uses").contains(used.attributes.get("id")),
                            "Does not use " + used.attributes.get("id") + ":\n" + using);
                }
                case "unchanged" -> Assertions.assertEquals(List.of(),
                        representation.elements.stream().filter(element -> element.changes(file, code)).toList(), "Diffs marking the line as changed");
                case "serves" -> {
                    Element served = representation.holding(to, "diff");
                    Element serving = representation.holding(from, null);
                    Assertions.assertTrue(serving.list("serves").contains(served.attributes.get("id")),
                            "Does not serve " + served.attributes.get("id") + ":\n" + serving);
                }
                case "built_on" -> {
                    // The diff of from names the change of the diff of to it builds upon, as the chapters allow: in one
                    // chapter by relies_on (to reads later) or by serves of to (to reads first); to of a later chapter by
                    // relies_on naming that chapter; to of an earlier chapter by a dependency of its chapter naming to
                    Element building = representation.holding(from, "diff");
                    Element built = representation.holding(to, "diff");
                    String buildingId = building.attributes.get("id");
                    String builtId = built.attributes.get("id");
                    boolean named;
                    if (building.chapter == built.chapter) {
                        named = building.list("relies_on").contains(builtId) || built.list("serves").contains(buildingId);
                    } else if (built.chapter > building.chapter) {
                        named = building.list("relies_on").contains(builtId + " in chapter " + (built.chapter + 1));
                    } else {
                        named = representation.elements.stream().anyMatch(element -> element.kind.equals("dependency")
                                && element.chapter == building.chapter && element.list("diff").contains(builtId)
                                && element.list("serves").contains(buildingId));
                    }
                    Assertions.assertTrue(named, "Does not name " + builtId + " of chapter " + (built.chapter + 1) + ":\n" + building);
                }
                case "relies" -> {
                    Element relied = representation.holding(to, "diff");
                    Element relying = representation.holding(from, "diff");
                    Assertions.assertTrue(relying.list("relies_on").stream().map(id -> id.replaceAll(" in chapter \\d+$", ""))
                                    .anyMatch(id -> id.equals(relied.attributes.get("id"))),
                            "Does not rely on " + relied.attributes.get("id") + ":\n" + relying);
                }
                case "order" -> {
                    Element first = representation.holding(before, null);
                    Element second = representation.holding(after, null);
                    Assertions.assertTrue(first.chapter == second.chapter && first.index < second.index,
                            "Printed in the other order:\n" + first + "\n" + second);
                }
                case "diffs" -> Assertions.assertEquals(count, representation.located("diff", location, null).size(), "Diffs at the location");
                case "contains" -> {
                    List<Element> holding = holding(representation);
                    if (count == null) {
                        Assertions.assertFalse(holding.isEmpty(), "No element holds the text");
                    } else {
                        Assertions.assertEquals(count, holding.size(), "Elements holding the text: " + holding);
                    }
                }
                case "absent" -> Assertions.assertEquals(List.of(), holding(representation), "Elements holding the text");
                case "together" -> {
                    Element first = representation.holding(from, "diff");
                    Element second = representation.holding(to, "diff");
                    Assertions.assertEquals(first.chapter + 1, second.chapter + 1, "Printed in two chapters:\n" + first + "\n" + second);
                }
                case "chapter_order" -> {
                    Element first = representation.holding(before, "diff");
                    Element second = representation.holding(after, "diff");
                    // Read together, in order, it reads before too
                    Assertions.assertTrue(first.chapter < second.chapter || first.chapter == second.chapter && first.index < second.index,
                            "Chapter " + (first.chapter + 1) + " does not read before chapter " + (second.chapter + 1));
                }
                case "part" -> {
                    Element presenting = representation.holding(to, "diff");
                    List<Element> parts = representation.located("dependency", location, body).stream()
                            .filter(element -> element.list("diff").contains(presenting.attributes.get("id"))).toList();
                    Assertions.assertFalse(parts.isEmpty(), "No chapter prints the part of " + presenting.attributes.get("id")
                            + " so; dependencies at the location: " + representation.located("dependency", location, null));
                    parts.forEach(part -> Assertions.assertNotEquals(presenting.chapter, part.chapter, "Printed in the chapter of the diff:\n" + part));
                }
                case "names" -> {
                    Element presenting = representation.holding(to, "diff");
                    List<Element> naming = representation.elements.stream()
                            .filter(element -> element.kind.equals("dependency") && element.body.contains(from)).toList();
                    Assertions.assertFalse(naming.isEmpty(), "No dependency holds <" + from + ">");
                    for (Element dependency : naming) {
                        Assertions.assertTrue(dependency.list("diff").contains(presenting.attributes.get("id"))
                                        && dependency.list("chapter").contains(String.valueOf(presenting.chapter + 1)),
                                "Does not name " + presenting.attributes.get("id") + " of chapter " + (presenting.chapter + 1) + ":\n" + dependency);
                    }
                }
                case "map" -> {
                    Element element = representation.holding(from, "diff");
                    Assertions.assertTrue(representation.maps.get(element.chapter).contains(text),
                            "The map of chapter " + (element.chapter + 1) + " does not hold the text:\n" + representation.maps.get(element.chapter));
                }
                case "budget" -> {
                    List<String> larger = new ArrayList<>();
                    for (int i = 0; i < representation.chapterTokens.size(); i++) {
                        if (representation.chapterTokens.get(i) > count) {
                            larger.add("chapter " + (i + 1) + ": " + representation.chapterTokens.get(i));
                        }
                    }
                    Assertions.assertEquals(List.of(), larger, "Chapters larger than " + count + " tokens");
                }
                case "chapters" -> Assertions.assertTrue(representation.chapterTokens.size() <= count,
                        "Chapters: " + representation.chapterTokens.size());
                case "reliance_order" -> Assertions.assertEquals(List.of(), representation.relyingForwards(), "Chapters relying on a later chapter");
                case "serves_order" -> Assertions.assertEquals(List.of(), representation.servingBackwards(), "Elements serving a diff printed before them");
                case "presented" -> Assertions.assertEquals(List.of(), representation.unpresentedChanges, "Changes presented by no diff");
                default -> throw new IllegalArgumentException("Unknown expectation kind: " + kind);
            }
        }

        private List<Element> holding(Representation representation) {
            return representation.elements.stream().filter(element -> (of == null || element.kind.equals(of)) && element.body.contains(text))
                    .toList();
        }

        @Override
        public String toString() {
            return description + (todo == null ? "" : " [todo]");
        }
    }
}
