package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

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
}
