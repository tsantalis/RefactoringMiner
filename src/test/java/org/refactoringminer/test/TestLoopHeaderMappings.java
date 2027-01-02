package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.diff.UMLClassDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;

//the headers of the classic for loops are matched based on their start, step and bound
public class TestLoopHeaderMappings {
	private static final String TYPESCRIPT = """
			export function missing(first: number, last: number, known: Set<string>): string[] {
			  const result: string[] = [];
			%s
			  return result;
			}
			""";
	private static final String JAVA = """
			class Units {
				int scale;
				void update(Unit unit, int size, int max) {
			%s
				}
			}
			""";

	//the initializer is a part of the header, and not only the declared variable as in for(const i of items)
	@Test
	public void testInitializerInTypeScriptModel() throws Exception {
		List<String> headers = loops("src/a.ts", TYPESCRIPT.formatted("  for (let i = first, n = last; i < n; i += 1) {\n    result.push(String(i));\n  }"));
		assertEquals(List.of("for(let i = first, n = last; i < n; i += 1)"), headers);
	}

	@Test
	public void testRenamedIndexWithInlinedVariableInBody() throws Exception {
		String before = TYPESCRIPT.formatted("""
				  for (let dayIndex = first + 1; dayIndex < last; dayIndex += 1) {
				    const date = new Date(dayIndex).toISOString();
				    if (!known.has(date)) result.push(date);
				  }""");
		String after = TYPESCRIPT.formatted("""
				  for (let day = first + 1; day < last; day += 1) {
				    if (!known.has(dateOf(day))) result.push(dateOf(day));
				  }""");
		assertEquals(List.of("for(let dayIndex = first + 1; dayIndex < last; dayIndex += 1) -> for(let day = first + 1; day < last; day += 1)"),
				loopMappings("src/a.ts", before, after));
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"		for(int i = 0; i < unit.steps.length; i++) {",
			"		int numSteps = unit.steps.length;\n		for(int i = 0; i < numSteps; i++) {",
			"		int numSteps = unit.steps.length;\n		for(int i = 0; i < numSteps && size > max; i++) {"
	})
	public void testSameTraversalWithDifferentBody(String header) throws Exception {
		String before = JAVA.formatted("		for(int idx = 0; idx < unit.steps.length; ++idx) {\n			scale = defaultValue(unit.steps[idx]);\n		}");
		String after = JAVA.formatted(header + "\n			print(size);\n		}");
		assertEquals(1, loopMappings("src/Units.java", before, after).size());
		//and the inlined bound
		assertEquals(1, loopMappings("src/Units.java", after, before).size());
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"		for(int i = 1; i < unit.steps.length; i++) {",
			"		for(int i = 0; i < unit.names.length; i++) {",
			"		for(int i = 0; i < unit.steps.length; i += 2) {",
			"		int numSteps = unit.names.length;\n		for(int i = 0; i < numSteps; i++) {"
	})
	public void testDifferentTraversalWithDifferentBody(String header) throws Exception {
		String before = JAVA.formatted("		for(int idx = 0; idx < unit.steps.length; ++idx) {\n			scale = defaultValue(unit.steps[idx]);\n		}");
		String after = JAVA.formatted(header + "\n			print(size);\n		}");
		assertTrue(loopMappings("src/Units.java", before, after).isEmpty());
	}

	private static List<String> loops(String path, String code) throws Exception {
		List<String> loops = new ArrayList<>();
		for(AbstractCodeMapping mapping : mappings(path, code, code + "\n")) {
			if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT)) {
				loops.add(mapping.getFragment1().getString());
			}
		}
		return loops;
	}

	private static List<String> loopMappings(String path, String before, String after) throws Exception {
		List<String> loops = new ArrayList<>();
		for(AbstractCodeMapping mapping : mappings(path, before, after)) {
			if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT)) {
				loops.add(mapping.getFragment1().getString() + " -> " + mapping.getFragment2().getString());
			}
		}
		return loops;
	}

	private static List<AbstractCodeMapping> mappings(String path, String before, String after) throws Exception {
		UMLModel parent = GitHistoryRefactoringMinerImpl.createModel(Map.of(path, before), Set.of("src"));
		UMLModel child = GitHistoryRefactoringMinerImpl.createModel(Map.of(path, after), Set.of("src"));
		UMLModelDiff modelDiff = parent.diff(child);
		modelDiff.getRefactorings();
		List<AbstractCodeMapping> mappings = new ArrayList<>();
		for(UMLClassDiff classDiff : modelDiff.getCommonClassDiffList()) {
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				mappings.addAll(mapper.getMappings());
			}
		}
		return mappings;
	}
}
