package org.refactoringminer.astDiff.tests;

import com.google.gson.Gson;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.opentest4j.AssertionFailedError;
import org.refactoringminer.astDiff.graph.cluster.traverse.ChapterPlanner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Guards the representation the narrator gives to a reviewing agent when a pull request is too large for one chapter:
 * the chapters {@link ChapterPlanner} makes of it within the budget of tokens of its case. The cases are the pull
 * requests of the dataset whose reviews took the most input once split, each read as one chapter and as several against
 * its raw diff. What the chapters of a case must show is what a reviewer of one chapter needs of the others: the changes
 * judged together read together, a change of another chapter reads by the part of it the chapter uses and names the diff
 * reviewing it, and the map tells what the other chapters hold.
 * <p>
 * As for {@link RepresentationTest}, an expectation with a {@code todo} states the ideal output and why it is not
 * reached: it is skipped while it fails, and fails once it holds. The output of each case is written to
 * build/narrator/chapters, and the files it reads are cached with those of the other oracle cases.
 */
public class ChapterRepresentationTest {

    private static final String ORACLE_DATA_PATH = "src/test/resources/narrator/chapters.json";

    static Stream<RepresentationTest.TestCase> testCases() throws IOException {
        String content = Files.readString(Path.of(ORACLE_DATA_PATH));
        List<RepresentationTest.TestCase> cases = new Gson().fromJson(content,
                new com.google.gson.reflect.TypeToken<List<RepresentationTest.TestCase>>(){}.getType());
        return cases.stream();
    }

    static Stream<Arguments> expectations() throws IOException {
        return testCases().flatMap(testCase -> testCase.expectations.stream().map(expectation -> Arguments.of(testCase, expectation)));
    }

    /**
     * What splitting must keep (see {@link RepresentationTest#checkChapterLinks}), and it loses nothing: the chapters
     * present every change the output as one chapter presents. What the output as one chapter itself gets wrong on a
     * case (a change no diff presents, diffs relying on each other) is an expectation of that case.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("testCases")
    public void testInvariants(RepresentationTest.TestCase testCase) throws Exception {
        RepresentationTest.Representation chapters = RepresentationTest.loadChapters(testCase);
        RepresentationTest.checkChapterLinks(chapters);
        Assertions.assertEquals(RepresentationTest.load(testCase, ChapterPlanner.UNLIMITED).unpresentedChanges(), chapters.unpresentedChanges(),
                "Changes the chapters present otherwise than the output as one chapter");
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("expectations")
    public void testExpectation(RepresentationTest.TestCase testCase, RepresentationTest.Expectation expectation) throws Throwable {
        RepresentationTest.Representation representation = RepresentationTest.loadChapters(testCase);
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
}
