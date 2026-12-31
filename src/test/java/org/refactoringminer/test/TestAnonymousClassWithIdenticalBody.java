package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.diff.UMLClassDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;

//anonymous classes with identical bodies are compared, even if the called method, the type and the method name change together (issue #1286)
public class TestAnonymousClassWithIdenticalBody {
	private static final String FILE = "p/A.java";
	private static final String REGISTER = """
			Def ppc = new Def(Configurer.class);
			ppc.values().add("properties", "myKey=foo");
			wac.register("ppc", ppc);
			""";
	private static final String BEFORE = call("initDispatcherServlet(Foo.class, new Registrar() {", "register", REGISTER, "});");

	private static String call(String start, String methodName, String body, String end) {
		return start + "\npublic Object " + methodName + "(Ctx wac) {\n" + body + "}\n" + end + "\n";
	}

	private static UMLModel model(String statements) throws Exception {
		return new UMLModelASTReader(Map.of(FILE, "package p;\nclass A {\nvoid test() {\n" + statements + "}\n}\n"), Set.of("p"), false).getUmlModel();
	}

	//the first lines of the mapped statements
	private static List<String> mappings(String before, String after) throws Exception {
		UMLModelDiff modelDiff = model(before).diff(model(after));
		modelDiff.getRefactorings();
		return modelDiff.getCommonClassDiffList().stream().map(UMLClassDiff::getOperationBodyMapperList).flatMap(List::stream)
				.map(UMLOperationBodyMapper::getMappings).flatMap(Set::stream)
				.sorted((m1, m2) -> Integer.compare(line(m1), line(m2)))
				.map(m -> line(m) + " -> " + m.getFragment2().getLocationInfo().getStartLine()).toList();
	}

	private static int line(AbstractCodeMapping mapping) {
		return mapping.getFragment1().getLocationInfo().getStartLine();
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"initServlet(Foo.class, new Registrar() {           | register   | });",
			"initDispatcherServlet(new Registrar() {            | register   | }, Foo.class);",
			"initDispatcherServlet(Foo.class, new Initializer() { | register   | });",
			"initDispatcherServlet(Foo.class, new Initializer() { | initialize | });",
			"initServlet(new Registrar() {                      | register   | }, Foo.class);",
			"initServlet(Foo.class, new Initializer() {         | initialize | });",
			"initDispatcherServlet(new Initializer() {          | initialize | }, Foo.class);",
			"initServlet(new Initializer() {                    | initialize | }, Foo.class);"
	})
	public void callWithIdenticalAnonymousClassIsMatched(String start, String methodName, String end) throws Exception {
		String after = call(start, methodName, REGISTER, end);
		List<String> expected = List.of("4 -> 4", "6 -> 6", "7 -> 7", "8 -> 8");
		assertEquals(expected, mappings(BEFORE, after));
		assertEquals(expected, mappings(after, BEFORE));
	}

	//return null; is common in unrelated anonymous classes
	@Test
	public void unrelatedCallsWithBodyWithoutCallsAreNotMatched() throws Exception {
		String before = call("register(new Callable() {", "call", "return null;\n", "});");
		String after = call("schedule(new Supplier() {", "get", "return null;\n", "}, 5);");
		assertEquals(List.of(), mappings(before, after));
		assertEquals(List.of(), mappings(after, before));
	}
}
