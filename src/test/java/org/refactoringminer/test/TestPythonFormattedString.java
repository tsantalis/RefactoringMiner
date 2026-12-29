package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;
import gr.uom.java.xmi.UMLOperation;

public class TestPythonFormattedString {

	//the expressions in a formatted string belong to the code around it: the walrus declares a variable of the function, and self.total reads a property
	@Test
	public void testExpressionsInFormattedString() {
		String source = """
				f'{(top:=10)}'

				class Cart:
				    @property
				    def total(self):
				        return 1

				    def show(self):
				        return f"{(size:=10)} {self.total}"
				""";

		UMLModel model = assertDoesNotThrow(() ->
				new UMLModelASTReader(Map.of("sample.py", source), Set.of(""), false).getUmlModel());
		UMLOperation show = model.getClassList().stream()
				.flatMap(umlClass -> umlClass.getOperations().stream())
				.filter(operation -> operation.getName().equals("show"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("The file must not be skipped"));
		assertEquals(List.of("size"), show.getAllVariableDeclarations().stream().map(declaration -> declaration.getVariableName()).toList());
		assertEquals(List.of("total"), show.getAllOperationInvocations().stream().map(call -> call.getName()).toList());
	}
}
