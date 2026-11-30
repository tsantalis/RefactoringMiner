package org.refactoringminer.test;

import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.diff.MoveCodeRefactoring;

import org.apache.commons.io.FileUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringType;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.refactoringminer.utils.Assertions.assertHasSameElementsAs;

/**
 * The fixture refactorings (Extract Fixture, Split Fixture, and Move Code into a set-up or tear-down method) of commits
 * from the Test Fixture study, each chosen for a root cause of a false positive or a false negative of the detection,
 * with the refactorings and statement mappings the code before and after the commit supports (checked against the
 * study's gold). The commits are cached in oracle/commits; the expected output of a commit is in
 * fixture-refactorings/&lt;repository&gt;-&lt;commit&gt;.txt (an empty file: no fixture refactoring). A missing expected file
 * is written from the actual output and the test fails, so that every expected file is reviewed before it counts.
 */
public class TestFixtureRefactoringsTest {
    private static final String REPOS = System.getProperty("user.dir") + "/src/test/resources/oracle/commits";
    private static final String EXPECTED_PATH = System.getProperty("user.dir") + "/src/test/resources/fixture-refactorings/";

    @ParameterizedTest
    @CsvSource({
            // FP3 split: part of a fixture moved into a new fixture: Split Fixture, not Extract Fixture
            "https://github.com/o19s/elasticsearch-learning-to-rank.git, 919feb4c77c2414264c02ae6433b57677b7d222c",
            // FP3 split: part of a fixture moved into a new fixture: Split Fixture, not Extract Fixture
            "https://github.com/dialex/JColor.git, 9e35f9de6d4517faa1937794840df1bc17c2fecb",
            // FP4 rename: a fixture renamed: no Extract Fixture
            "https://github.com/jenkinsci/durable-task-plugin.git, dcc5241198a70205706746105c531b6f4973c1d2",
            // FP5 not a fixture: a method that is not a test fixture
            "https://github.com/zhuzhengping911/MySpringBoot.git, 770a22e2b33b8cdb2d040d939b847f43bdd43a7c",
            // FP5 not a fixture: a method that is not a test fixture
            "https://github.com/corningsun/springboot-girl.git, 9d2d117321739100de6809d4e95bbb11c4dfb8ac",
            // FP5+FN extract: not-a-fixture dropped, the real extraction kept
            "https://github.com/sgroschupf/zkclient.git, ece5ae61507c94e873b30bb4b51e45d172869696",
    })
    public void testFixtureRefactoringFalsePositives(String url, String commit) throws IOException {
        testFixtureRefactorings(url, commit);
    }

    @ParameterizedTest
    @CsvSource({
            // FN extract: code of a test extracted into a new fixture
            "https://github.com/fge/json-schema-validator-demo.git, ad96a7d5fc633633f65e1161e489563080b8e39b",
            // FN6 TestNG: code moved between TestNG fixtures
            "https://github.com/kpelykh/docker-java.git, ed7985dac43943094f5207939d1700118fdc740c",
            // FN move: code of a fixture moved into another existing fixture
            "https://github.com/leonlee/flume-ng-mongodb-sink.git, 7a713724f08c696200ca31905588508f2f66bf2b",
    })
    public void testFixtureRefactoringFalseNegatives(String url, String commit) throws IOException {
        testFixtureRefactorings(url, commit);
    }

    private static boolean isFixtureRefactoring(Refactoring r) {
        if (r.getRefactoringType().equals(RefactoringType.EXTRACT_FIXTURE) || r.getRefactoringType().equals(RefactoringType.SPLIT_FIXTURE))
            return true;
        return r instanceof MoveCodeRefactoring move &&
                (move.getTargetContainer().isSetUpMethod() || move.getTargetContainer().isTearDownMethod());
    }

    private void testFixtureRefactorings(String url, String commit) throws IOException {
        List<String> actual = new ArrayList<>();
        new GitHistoryRefactoringMinerImpl().detectAtCommitWithGitHubAPI(url, commit, new File(REPOS), (String commitId, List<Refactoring> refactorings) -> {
            for (Refactoring r : refactorings) {
                if (isFixtureRefactoring(r)) {
                    MoveCodeRefactoring move = (MoveCodeRefactoring) r;
                    actual.add(r.toString());
                    for (AbstractCodeMapping mapping : move.getMappings()) {
                        if (!(mapping.getFragment1() instanceof LeafExpression && mapping.getFragment2() instanceof LeafExpression))
                            actual.add(mapping.getFragment1().getLocationInfo() + "==" + mapping.getFragment2().getLocationInfo());
                    }
                }
            }
        });
        String repository = url.substring(url.lastIndexOf('/') + 1, url.lastIndexOf(".git"));
        File expectedFile = new File(EXPECTED_PATH + repository + "-" + commit + ".txt");
        Supplier<String> lazyErrorMessage = () -> String.join(System.lineSeparator(), actual);
        if (!expectedFile.exists()) {
            FileUtils.writeLines(expectedFile, StandardCharsets.UTF_8.name(), actual);
            Assertions.fail("No expected output for " + expectedFile.getName() + ": the actual output was written there, review it");
        }
        List<String> expected = FileUtils.readLines(expectedFile, StandardCharsets.UTF_8).stream()
                .filter(line -> !line.isBlank()).collect(Collectors.toList());
        assertHasSameElementsAs(expected, actual, lazyErrorMessage);
    }
}
