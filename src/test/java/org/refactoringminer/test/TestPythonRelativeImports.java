package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLImport;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;

//the names of Python relative imports without a module name start with one dot per level, like the specifiers of FilePathResolver
public class TestPythonRelativeImports {

	@Test
	public void testImportNames() {
		String source = """
				from . import a
				from .. import b as c
				from ... import d
				from .... import e
				from . import *
				from .pkg import f
				""";
		UMLModel model = assertDoesNotThrow(() ->
				new UMLModelASTReader(Map.of("pkg/sample.py", source), Set.of("pkg"), false).getUmlModel());
		UMLClass module = model.getClassList().stream()
				.filter(umlClass -> !umlClass.getImportedTypes().isEmpty())
				.findFirst()
				.orElseThrow(() -> new AssertionError("The module must have the imports"));

		List<String> imports = new ArrayList<>();
		for(UMLImport imported : module.getImportedTypes()) {
			imports.add(imported.getName() + imported.getAlias().map(alias -> " as " + alias).orElse("") + (imported.isOnDemand() ? " (on demand)" : ""));
		}
		assertEquals(List.of(".a", "..b as c", "...d", "....e", ". (on demand)", "pkg.f"), imports);
	}
}
