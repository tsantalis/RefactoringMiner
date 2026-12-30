package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.decomposition.OperationBody;
import gr.uom.java.xmi.decomposition.VariableDeclaration;

public class TestSkippedFiles {

	//Issue #1281: a file with an incomplete statement is skipped, and the other files of the commit are still in the model
	@Test
	public void testFileWithIncompleteStatementIsSkipped() {
		String incomplete = """
				class Reader:
				  def read(self):
				    return 1

				for i in :
				  pass
				""";
		String valid = """
				def dump(items):
				  return items
				""";
		UMLModel model = new UMLModelASTReader(Map.of("incomplete.py", incomplete, "valid.py", valid, "A.java", "class A { void m() {} }"), Set.of(""), true).getUmlModel();
		assertEquals(Set.of("valid.py", "A.java"), model.getClassList().stream().map(UMLClass::getSourceFile).collect(Collectors.toSet()));
		assertEquals(Set.of("valid.py", "A.java"), model.getTreeContextMap().keySet());
		assertEquals(Set.of("dump", "m"), model.getClassList().stream().flatMap(umlClass -> umlClass.getOperations().stream()).map(UMLOperation::getName).collect(Collectors.toSet()));
	}

	//Issue #1281: a file that cannot be processed is skipped in every language, and the other files of the commit are still in the model
	@ParameterizedTest
	@ValueSource(strings = {"java", "py", "kt", "ts", "cpp", "cs", "rs"})
	public void testFileWithErrorIsSkipped(String extension) {
		Map<String, String> fileContents = new LinkedHashMap<>();
		//a file without content throws an exception in every language
		fileContents.put("error." + extension, null);
		fileContents.put("A.java", "class A { void m() {} }");
		UMLModel model = new UMLModelASTReader(fileContents, Set.of(""), true).getUmlModel();
		assertEquals(List.of("A.java"), model.getClassList().stream().map(UMLClass::getSourceFile).toList());
		assertEquals(Set.of("A.java"), model.getTreeContextMap().keySet());
		assertEquals(Set.of("A.java"), model.getCommentMap().keySet());
	}

	//the initializer of an attribute is created after the anonymous classes in it, so that they are linked and their statements are in the scope of the variables of the lambda
	//(armeria 5a2651ea HttpServerAbortingInfiniteStreamTest)
	@ParameterizedTest
	@ValueSource(strings = {
			"Supplier<Runnable> s = () -> { final int x = 1; return new Runnable() { public void run() { print(x); } }; };",
			"Function<String, Runnable> s = x -> { return new Runnable() { public void run() { print(x); } }; };",
			"Object s = new Object() { Function<String, Runnable> f = x -> { return new Runnable() { public void run() { print(x); } }; }; };"
	})
	public void testAnonymousClassInLambdaOfAttribute(String field) {
		UMLModel model = new UMLModelASTReader(Map.of("A.java", "class A { " + field + " }"), Set.of(""), true).getUmlModel();
		assertEquals(1, model.getClassList().size());
		UMLClass umlClass = model.getClassList().get(0);
		UMLAttribute attribute = umlClass.getAttributes().get(0);
		if(attribute.getVariableDeclaration().getInitializer().getLambdas().isEmpty()) {
			attribute = umlClass.getAnonymousClassList().stream().flatMap(anonymous -> anonymous.getAttributes().stream()).findFirst().get();
		}
		OperationBody lambda = attribute.getVariableDeclaration().getInitializer().getLambdas().get(0).getBody();
		assertEquals("run", lambda.getAllAnonymousClassDeclarations().get(0).getAnonymousClass().getOperations().get(0).getName());
		VariableDeclaration variable = attribute.getAllVariableDeclarations().stream().filter(declaration -> declaration.getVariableName().equals("x")).findFirst().get();
		assertTrue(variable.getStatementsInScopeUsingVariable().stream().anyMatch(statement -> statement.getString().startsWith("print(x)")));
	}
}
