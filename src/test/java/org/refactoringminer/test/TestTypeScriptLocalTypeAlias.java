package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLOperation;

//the type aliases without an object type declared in a function are type aliases of the function, and not classes,
//like the type aliases declared in a module (B-075)
public class TestTypeScriptLocalTypeAlias {
	private static final String BEFORE = """
			export function visit(nodes: string[]) {
			  type Step = (node: string) => void;
			  const step: Step = (node) => console.log(node);
			  nodes.forEach(step);
			}
			""";
	private static final String AFTER = """
			export function visit(nodes: string[]) {
			  type Visitor = (node: string) => void;
			  const step: Visitor = (node) => console.log(node);
			  nodes.forEach(step);
			}
			""";

	@Test
	public void testLocalTypeAliasModel() throws Exception {
		UMLModel model = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/a.ts", BEFORE), Set.of("src"));
		UMLClass module = model.getClassList().stream().filter(UMLClass::isModule).findFirst().orElseThrow();
		UMLOperation visit = module.getOperations().stream().filter(operation -> operation.getName().equals("visit")).findFirst().orElseThrow();
		assertEquals(List.of("Step"), visit.getTypeAliases().stream().map(typeAlias -> typeAlias.getNonQualifiedName()).toList());
		assertTrue(visit.getNestedClasses().isEmpty());
		assertTrue(model.getClassList().stream().noneMatch(UMLClass::isTypeAlias));
	}

	@Test
	public void testLocalTypeAliasRenamed() throws Exception {
		List<String> refactorings = refactorings(Map.of("src/a.ts", BEFORE), Map.of("src/a.ts", AFTER));
		assertTrue(refactorings.contains("Rename Type Alias\ta.Step renamed to a.Visitor"), refactorings.toString());
	}

	private static List<String> refactorings(Map<String, String> before, Map<String, String> after) throws Exception {
		UMLModel parent = GitHistoryRefactoringMinerImpl.createModel(before, Set.of("src"));
		UMLModel child = GitHistoryRefactoringMinerImpl.createModel(after, Set.of("src"));
		return parent.diff(child).getRefactorings().stream().map(Refactoring::toString).toList();
	}
}
