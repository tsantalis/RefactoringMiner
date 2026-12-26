package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;
import gr.uom.java.xmi.UMLOperation;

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
}
