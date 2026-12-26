package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;
import gr.uom.java.xmi.UMLOperation;

public class TestPythonSyntaxErrorRepair {

	private static List<UMLOperation> operations(String source) {
		UMLModel model = new UMLModelASTReader(Map.of("sample.py", source), Set.of(""), false).getUmlModel();
		return model.getClassList().stream().flatMap(umlClass -> umlClass.getOperations().stream()).toList();
	}

	private static List<String> names(List<UMLOperation> operations) {
		return operations.stream().map(UMLOperation::getName).toList();
	}

	//Issue #1281: the code between the comma of the for statement and the comma of the last assignment was blanked,
	//leaving a for statement without an iterable (lucene-solr c2305ff9 UTF32ToUTF8.py)
	@Test
	public void testPrintStatementsAfterForStatementWithTwoVariables() {
		List<UMLOperation> operations = operations("""
				def dump(edges):
				  for start, end in edges:
				    write(start)

				def swap(b):
				  return b

				print 'a'
				print 'b'
				print 'c'
				print 'd'
				print 'e'
				first, second = 1, 2
				""");
		assertEquals(List.of("dump", "swap"), names(operations));
		//the body is the same as without the print statements
		assertEquals(operations("""
				def dump(edges):
				  for start, end in edges:
				    write(start)
				""").get(0).stringRepresentation(), operations.get(0).stringRepresentation());
	}

	//Issue #1281: the functions between the commas of the two assignments were blanked
	@Test
	public void testPrintStatementsBetweenAssignmentsWithTwoVariables() {
		assertEquals(List.of("dump", "swap"), names(operations("""
				first, second = 1, 2

				def dump(items):
				  return items

				def swap(b):
				  return b

				print 'a'
				print 'b'
				third, fourth = 3, 4
				""")));
	}

	//the argument with the syntax error is still blanked, so that the call stays the value of its statement
	@Test
	public void testSyntaxErrorInArgument() {
		List<UMLOperation> operations = operations("""
				def run(sess, tx):
				  a = sess.run([input_tensors], tx.global_mode(): EVAL)
				  return a
				""");
		assertEquals(List.of("run"), names(operations));
		//the body is the same as without the argument
		assertEquals(operations("""
				def run(sess, tx):
				  a = sess.run([input_tensors])
				  return a
				""").get(0).stringRepresentation(), operations.get(0).stringRepresentation());
	}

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
}
