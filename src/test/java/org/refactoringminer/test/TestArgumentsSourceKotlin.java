package org.refactoringminer.test;

import gr.uom.java.xmi.SourceAnnotation;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLAnnotation;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.annotation.source.ArgumentsSourceAnnotation;
import gr.uom.java.xmi.diff.UMLModelDiff;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TestArgumentsSourceKotlin {

    private static ArgumentsSourceAnnotation extractArgumentsSource(UMLModel model, String classNameSuffix, String methodName) {
        UMLAbstractClass testClass = model.getClassList().stream()
                .filter(c -> c.getName().endsWith(classNameSuffix))
                .findFirst().orElseThrow();
        UMLOperation operation = testClass.getOperations().stream()
                .filter(op -> op.getName().equals(methodName))
                .findFirst().orElseThrow();
        UMLAnnotation annotation = operation.getAnnotations().stream()
                .filter(a -> a.getTypeName().equals(ArgumentsSourceAnnotation.ANNOTATION_TYPENAME))
                .findFirst().orElseThrow();
        return new ArgumentsSourceAnnotation(annotation, operation, new ArrayList<>(model.getClassList()));
    }

    @Test
    void testKotlinArgumentsSourcePositionalAndDiff() throws Exception {
        String before = """
                package okhttp3
                import org.junit.jupiter.api.Test
                class AllMainsTest {
                  @Test
                  fun runMain() {
                    run("okhttp3.guide.GetExample")
                  }
                }
                """;
        String afterTest = """
                package okhttp3
                import org.junit.jupiter.params.ParameterizedTest
                import org.junit.jupiter.params.provider.ArgumentsSource

                class AllMainsTest {
                  @ParameterizedTest
                  @ArgumentsSource(MainTestProvider::class)
                  fun runMain(className: String) {
                    run(className)
                  }
                }
                """;
        String afterProvider = """
                package okhttp3
                import org.junit.jupiter.params.provider.Arguments
                import org.junit.jupiter.params.provider.ArgumentsProvider
                import java.util.stream.Stream

                class MainTestProvider : ArgumentsProvider {
                  override fun provideArguments(context: Any?): Stream<Arguments> {
                    return Stream.of(Arguments.of("okhttp3.guide.GetExample"))
                  }
                }
                """;

        UMLModel beforeModel = new UMLModelASTReader(Map.of("AllMainsTest.kt", before), Set.of(""), false).getUmlModel();
        UMLModel afterModel = new UMLModelASTReader(Map.of(
                "AllMainsTest.kt", afterTest,
                "MainTestProvider.kt", afterProvider), Set.of(""), false).getUmlModel();
        UMLModelDiff diff = assertDoesNotThrow(() -> beforeModel.diff(afterModel));
        assertNotNull(diff);

        ArgumentsSourceAnnotation sourceAnnotation = extractArgumentsSource(afterModel, "AllMainsTest", "runMain");
        assertEquals(List.of("MainTestProvider::class"), sourceAnnotation.getValue());
        assertNotNull(sourceAnnotation.getResolvedProviderClass());
        assertEquals("okhttp3.MainTestProvider", sourceAnnotation.getResolvedProviderClass().getName());
        assertEquals("MainTestProvider", SourceAnnotation.sanitizeLiteral("MainTestProvider::class"));
    }

    @Test
    void testKotlinArgumentsSourceNamedArgument() throws Exception {
        String source = """
                package okhttp3
                import org.junit.jupiter.params.ParameterizedTest
                import org.junit.jupiter.params.provider.ArgumentsSource

                class MainTestProvider

                class AllMainsTest {
                  @ParameterizedTest
                  @ArgumentsSource(value = MainTestProvider::class)
                  fun runMain(className: String) {
                    run(className)
                  }
                }
                """;

        UMLModel model = new UMLModelASTReader(Map.of("AllMainsTest.kt", source), Set.of(""), false).getUmlModel();
        ArgumentsSourceAnnotation sourceAnnotation = extractArgumentsSource(model, "AllMainsTest", "runMain");
        assertEquals(List.of("MainTestProvider::class"), sourceAnnotation.getValue());
        assertNotNull(sourceAnnotation.getResolvedProviderClass());
        assertEquals("okhttp3.MainTestProvider", sourceAnnotation.getResolvedProviderClass().getName());
    }

    @Test
    void testJavaArgumentsSourceNormalAndSingleMemberAnnotation() throws Exception {
        String before = """
                package sample;
                import org.junit.jupiter.api.Test;
                class SampleTest {
                    @Test
                    void runSample() {
                        check("a");
                    }
                }
                """;
        String after = """
                package sample;
                import org.junit.jupiter.params.ParameterizedTest;
                import org.junit.jupiter.params.provider.Arguments;
                import org.junit.jupiter.params.provider.ArgumentsProvider;
                import org.junit.jupiter.params.provider.ArgumentsSource;
                import java.util.stream.Stream;

                class SampleProvider implements ArgumentsProvider {
                    public Stream<Arguments> provideArguments() {
                        return Stream.of(Arguments.of("a"), Arguments.of("b"));
                    }
                }

                class SampleTest {
                    @ParameterizedTest
                    @ArgumentsSource(value = SampleProvider.class)
                    void runNamed(String value) {
                        check(value);
                    }

                    @ParameterizedTest
                    @ArgumentsSource(SampleProvider.class)
                    void runSingle(String value) {
                        check(value);
                    }

                    @ParameterizedTest
                    @ArgumentsSource(other = SampleProvider.class)
                    void runUnknownMember(String value) {
                        check(value);
                    }

                    @ParameterizedTest
                    @ArgumentsSource(value = "notATypeLiteral")
                    void runNonTypeLiteral(String value) {
                        check(value);
                    }
                }
                """;

        UMLModel beforeModel = new UMLModelASTReader(Map.of("SampleTest.java", before), Set.of(""), false).getUmlModel();
        UMLModel afterModel = new UMLModelASTReader(Map.of("SampleTest.java", after), Set.of(""), false).getUmlModel();
        UMLModelDiff diff = assertDoesNotThrow(() -> beforeModel.diff(afterModel));
        assertNotNull(diff);

        ArgumentsSourceAnnotation named = extractArgumentsSource(afterModel, "SampleTest", "runNamed");
        assertEquals(List.of("SampleProvider.class"), named.getValue());
        assertNotNull(named.getResolvedProviderClass());
        assertEquals(List.of(List.of("\"a\""), List.of("\"b\"")), named.getTestParameters());

        ArgumentsSourceAnnotation single = extractArgumentsSource(afterModel, "SampleTest", "runSingle");
        assertEquals(List.of("SampleProvider.class"), single.getValue());
        assertNotNull(single.getResolvedProviderClass());

        ArgumentsSourceAnnotation unknownMember = extractArgumentsSource(afterModel, "SampleTest", "runUnknownMember");
        assertTrue(unknownMember.getValue().isEmpty());
        assertNull(unknownMember.getResolvedProviderClass());

        ArgumentsSourceAnnotation nonTypeLiteral = extractArgumentsSource(afterModel, "SampleTest", "runNonTypeLiteral");
        assertTrue(nonTypeLiteral.getValue().isEmpty());
        assertNull(nonTypeLiteral.getResolvedProviderClass());
    }

    @Test
    void testKotlinArgumentsSourceIncompleteArgumentDoesNotThrow() {
        String source = """
                package okhttp3
                import org.junit.jupiter.params.ParameterizedTest
                import org.junit.jupiter.params.provider.ArgumentsSource

                class AllMainsTest {
                  @ParameterizedTest
                  @ArgumentsSource(value = )
                  fun runMain(className: String) {
                    run(className)
                  }
                }
                """;

        UMLModel model = new UMLModelASTReader(Map.of("AllMainsTest.kt", source), Set.of(""), false).getUmlModel();
        ArgumentsSourceAnnotation sourceAnnotation = extractArgumentsSource(model, "AllMainsTest", "runMain");
        assertTrue(sourceAnnotation.getValue().isEmpty());
        assertNull(sourceAnnotation.getResolvedProviderClass());
    }
}
