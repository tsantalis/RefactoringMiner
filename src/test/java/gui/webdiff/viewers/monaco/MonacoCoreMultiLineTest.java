package gui.webdiff.viewers.monaco;

import gui.webdiff.dir.DirComparator;
import org.junit.jupiter.api.Test;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.models.ProjectASTDiff;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Only the changed lines of an updated string, comment or macro with multiple lines are colored.
 */
class MonacoCoreMultiLineTest {
    private static final Pattern RANGE = Pattern.compile("from: (\\d+),to: (\\d+),index: \\d+,kind: \"([^\"]+)\"");

    @Test
    void deletedLineOfRustRawString() throws Exception {
        String before = rust("one", "two", "three", "four");
        String after = rust("one", "two", "four");
        MonacoCore core = core("src/lib.rs", before, after);
        assertEquals(List.of("deleted three"), marks(core.getLeftJsConfig(), before));
        assertEquals(List.of(), marks(core.getRightJsConfig(), after));
    }

    @Test
    void insertedAndUpdatedLinesOfRustRawString() throws Exception {
        String before = rust("one", "two", "three", "four");
        String after = rust("zero", "one", "two", "3", "four");
        MonacoCore core = core("src/lib.rs", before, after);
        assertEquals(List.of("updated three"), marks(core.getLeftJsConfig(), before));
        assertEquals(List.of("inserted zero", "updated 3"), marks(core.getRightJsConfig(), after));
    }

    @Test
    void updatedLineWithDifferentLineBreaks() throws Exception {
        String before = rust("one", "two", "three").replace("\n", "\r\n");
        String after = rust("one", "2", "three");
        MonacoCore core = core("src/lib.rs", before, after);
        assertEquals(List.of("updated two"), marks(core.getLeftJsConfig(), before));
        assertEquals(List.of("updated 2"), marks(core.getRightJsConfig(), after));
    }

    @Test
    void updatedLineOfJavaTextBlock() throws Exception {
        String before = java("one", "two", "three");
        String after = java("one", "2", "three");
        MonacoCore core = core("src/A.java", before, after);
        assertEquals(List.of("updated two"), marks(core.getLeftJsConfig(), before));
        assertEquals(List.of("updated 2"), marks(core.getRightJsConfig(), after));
    }

    @Test
    void updatedLineOfBlockComment() throws Exception {
        String before = "class A {\n    /*\n     * Prints the number of the given files,\n     * except the two hidden files,\n     * in the same order as they are given\n     */\n    void m() {\n        print(1);\n    }\n}\n";
        String after = before.replace("two", "2");
        MonacoCore core = core("src/A.java", before, after);
        assertEquals(List.of("updated      * except the two hidden files,"), marks(core.getLeftJsConfig(), before));
        assertEquals(List.of("updated      * except the 2 hidden files,"), marks(core.getRightJsConfig(), after));
    }

    @Test
    void insertedLineOfMacro() throws Exception {
        String before = "#define SWAP(a, b) do { \\\n    int t = a; \\\n    a = b; \\\n    b = t; \\\n} while(0)\n\nint main() {\n    return 0;\n}\n";
        String after = before.replace("    a = b; \\\n", "    log(a); \\\n    a = b; \\\n");
        MonacoCore core = core("src/a.c", before, after);
        assertEquals(List.of(), marks(core.getLeftJsConfig(), before));
        assertEquals(List.of("inserted     log(a); \\"), marks(core.getRightJsConfig(), after));
    }

    @Test
    void stringWithOneLineIsColoredEntirely() throws Exception {
        String before = "class A {\n    void m() {\n        print(\"one two\");\n    }\n}\n";
        String after = before.replace("two", "2");
        MonacoCore core = core("src/A.java", before, after);
        assertEquals(List.of("updated \"one two\""), marks(core.getLeftJsConfig(), before));
        assertEquals(List.of("updated \"one 2\""), marks(core.getRightJsConfig(), after));
    }

    private static String rust(String... lines) {
        return "fn expected() {\n    check(r#\"\n" + String.join("\n", lines) + "\n\"#);\n}\n";
    }

    private static String java(String... lines) {
        return "class A {\n    void m() {\n        print(\"\"\"\n" + String.join("\n", lines) + "\n\"\"\");\n    }\n}\n";
    }

    private static MonacoCore core(String path, String before, String after) throws Exception {
        ProjectASTDiff projectDiff = new GitHistoryRefactoringMinerImpl().diffAtFileContents(Map.of(path, before), Map.of(path, after));
        ASTDiff diff = projectDiff.getDiffSet().iterator().next();
        return new MonacoCore(new DirComparator(projectDiff, diffs -> diffs), diff, 0, false, before, after, projectDiff.getRefactorings(), null);
    }

    //the kind and the text of each range
    private static List<String> marks(String config, String content) {
        List<String> marks = new ArrayList<>();
        Matcher matcher = RANGE.matcher(config.substring(config.lastIndexOf("ranges: [")));
        while (matcher.find()) {
            marks.add(matcher.group(3) + " " + content.substring(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))));
        }
        return marks;
    }
}
