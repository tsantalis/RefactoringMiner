package org.refactoringminer.astDiff.tests;

import com.github.gumtreediff.tree.Tree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The leaves without a mapping in the AST diff of small files */
public class SmallFileDiffTest {

    //the function has the range of the file's root without a newline at the end of the file
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            a.cpp | void f() { A m = g(); h(m); }      | void f() { B m = g(); h(m); }
            a.ts  | function f() { let m: A = g(); }   | function f() { let m: B = g(); }
            a.kt  | fun f() { val m: A = g(); h(m) }   | fun f() { val m: B = g(); h(m) }
            a.py  | def f(m: A): return m              | def f(m: B): return m
            """)
    public void singleFunctionWithoutNewlineAtTheEndOfTheFile(String file, String before, String after) throws Exception {
        assertUnmapped(file, before, after, List.of(), List.of());
        assertUnmapped(file, before + "\n", after + "\n", List.of(), List.of());
    }

    //the type belongs to the whole parameter, also when the parameter is the rest element of the destructured one
    @Test
    public void typeOfDestructuredParameter() throws Exception {
        String before = "function f(p: Props, q: Q) {\n  return g(p, q);\n}\n";
        String after = "function f({ a, ...p }: Props, q: Q) {\n  return g(p, q);\n}\n";
        assertUnmapped("a.ts", before, after, List.of(), List.of("{", "a", ",", "...", "}"));
        assertUnmapped("a.ts", after, before, List.of("{", "a", ",", "...", "}"), List.of());
    }

    private static void assertUnmapped(String file, String before, String after, List<String> deleted, List<String> added) throws Exception {
        ASTDiff diff = new GitHistoryRefactoringMinerImpl().diffAtFileContents(Map.of(file, before), Map.of(file, after)).getDiffSet().iterator().next();
        List<String> unmapped1 = new ArrayList<>(), unmapped2 = new ArrayList<>();
        for (Tree tree : diff.src.getRoot().preOrder())
            if (tree.isLeaf() && !diff.getAllMappings().isSrcMapped(tree)) unmapped1.add(text(tree));
        for (Tree tree : diff.dst.getRoot().preOrder())
            if (tree.isLeaf() && !diff.getAllMappings().isDstMapped(tree)) unmapped2.add(text(tree));
        assertEquals(deleted, unmapped1);
        assertEquals(added, unmapped2);
    }

    private static String text(Tree tree) {
        return tree.getLabel().isEmpty() ? tree.getType().name : tree.getLabel();
    }
}
