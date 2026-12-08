package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import gr.uom.java.xmi.ConstructorType;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.diff.ChangeReturnTypeRefactoring;

//the constructor types are declared types with a location, not inferred types, i.e., static get schema(): new (...args: any[]) => DocumentData
//changed to ConstructorOf<DocumentData>, whose Change Return Type had no code range for the original return type (pf2e 9f1447ab, PR #1243)
public class TestTypeScriptConstructorType {
	private static final String BEFORE = """
			export class Document {
			  static get schema(): new (...args: any[]) => DocumentData {
			    return DocumentData;
			  }
			  static get factory(): (...args: any[]) => DocumentData {
			    return create;
			  }
			}
			""";
	private static final String AFTER = """
			export class Document {
			  static get schema(): ConstructorOf<DocumentData> {
			    return DocumentData;
			  }
			  static get factory(): (...args: any[]) => DocumentData {
			    return create;
			  }
			}
			""";

	@Test
	public void testConstructorTypeModel() throws Exception {
		UMLModel model = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/document.ts", BEFORE), Set.of("src"));
		UMLClass document = model.getClassList().stream().filter(umlClass -> umlClass.getNonQualifiedName().equals("Document")).findFirst().orElseThrow();
		UMLType schema = returnType(document, "schema");
		UMLType factory = returnType(document, "factory");
		assertEquals(ConstructorType.class, schema.getClass());
		assertEquals("new (any[]) -> DocumentData", schema.toString());
		assertNotNull(schema.getLocationInfo());
		//not equal to the function type with the same parameter and return types
		assertNotEquals(factory, schema);
	}

	@Test
	public void testConstructorTypeChangedReturnType() throws Exception {
		UMLModel parent = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/document.ts", BEFORE), Set.of("src"));
		UMLModel child = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/document.ts", AFTER), Set.of("src"));
		List<Refactoring> refactorings = parent.diff(child).getRefactorings();
		ChangeReturnTypeRefactoring changeReturnType = refactorings.stream().filter(ChangeReturnTypeRefactoring.class::isInstance)
				.map(ChangeReturnTypeRefactoring.class::cast).findFirst().orElseThrow(() -> new AssertionError(refactorings.toString()));
		assertEquals("new (any[]) -> DocumentData", changeReturnType.getOriginalType().toString());
		assertEquals("ConstructorOf<DocumentData>", changeReturnType.getChangedType().toString());
		assertEquals("original return type", changeReturnType.leftSide().get(0).getDescription());
		assertEquals("changed return type", changeReturnType.rightSide().get(0).getDescription());
	}

	private static UMLType returnType(UMLClass umlClass, String name) {
		UMLOperation operation = umlClass.getOperations().stream().filter(op -> op.getName().equals(name)).findFirst().orElseThrow();
		return operation.getReturnParameter().getType();
	}
}
