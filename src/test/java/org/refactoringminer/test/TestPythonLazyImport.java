package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.refactoringminer.astDiff.utils.PythonTreeGenerator;

import com.github.gumtreediff.tree.Tree;

import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLImport;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;
import gr.uom.java.xmi.UMLOperation;

//lazy imports of Python 3.15 (PEP 810), and lazy as an identifier, since it is a soft keyword
public class TestPythonLazyImport {
	private static final String SOURCE = """
			lazy import json
			lazy import os.path as osp, re
			lazy from collections import OrderedDict as OD
			lazy from .pkg import sibling
			import sys
			lazy = 1

			def f(lazy):
			    return lazy.value + g(lazy=lazy)
			""";

	@Test
	public void testModel() {
		UMLModel model = assertDoesNotThrow(() ->
				new UMLModelASTReader(Map.of("sample.py", SOURCE), Set.of(""), false).getUmlModel());
		UMLClass module = model.getClassList().stream()
				.filter(umlClass -> !umlClass.getImportedTypes().isEmpty())
				.findFirst()
				.orElseThrow(() -> new AssertionError("The module must have the imports"));

		List<String> imports = new ArrayList<>();
		for(UMLImport imported : module.getImportedTypes()) {
			imports.add(imported.getName() + imported.getAlias().map(alias -> " as " + alias).orElse(""));
		}
		assertEquals(List.of("json", "os.path as osp", "re", "collections.OrderedDict as OD", "pkg.sibling", "sys"), imports);

		assertEquals(List.of("lazy"), module.getAttributes().stream().map(UMLAttribute::getName).toList());
		UMLOperation f = module.getOperations().stream()
				.filter(operation -> operation.getName().equals("f"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("The function f must be included in the model"));
		assertEquals(List.of("lazy"), f.getParameterNameList());
		assertEquals(List.of("lazy.value", "lazy"), f.getBody().getAllVariables().stream().distinct().toList());
	}

	@Test
	public void testAstDiffTree() {
		Tree root = PythonTreeGenerator.generate(SOURCE).getRoot();
		List<String> statements = new ArrayList<>();
		for(Tree statement : root.getChildren()) {
			statements.add(statement.getType() + " " + statement.getChildren().stream().map(child -> child.getType().toString()).toList());
		}
		assertEquals(List.of(
				"import_statement [lazy, import, dotted_name]",
				"import_statement [lazy, import, aliased_import, dotted_name]",
				"import_from_statement [lazy, from, dotted_name, import, aliased_import]",
				"import_from_statement [lazy, from, relative_import, import, dotted_name]",
				"import_statement [import, dotted_name]",
				"expression_statement [assignment]",
				"function_definition [identifier, parameters, block]"), statements);

		//lazy outside an import is an identifier: the variable, the parameter, the receiver, the keyword argument name and its value
		List<String> lazyLeaves = new ArrayList<>();
		for(Tree node : root.preOrder()) {
			if(node.getLabel().equals("lazy")) {
				lazyLeaves.add(node.getType().toString());
			}
		}
		assertEquals(List.of("lazy", "lazy", "lazy", "lazy", "identifier", "identifier", "identifier", "keyword_identifier", "identifier"), lazyLeaves);
	}
}
