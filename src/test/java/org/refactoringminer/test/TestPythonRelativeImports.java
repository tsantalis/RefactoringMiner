package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLImport;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;

//the names of Python relative imports are resolved against the package of the importing file, as the classes are named,
//and keep one dot per level when they go above the source folder or import the root package itself
public class TestPythonRelativeImports {

	@Test
	public void testNestedPackage() {
		String source = """
				from . import a
				from .. import b as c
				from ... import d
				from .... import e
				from . import *
				from .m import X
				from ..pkg.sub import g
				from absolute.pkg import h
				""";
		UMLModel model = model(Map.of("pkg/sub/inner/sample.py", source, "pkg/sub/inner/m.py", "class X:\n    pass\n"));
		assertEquals(List.of("sub.inner.a", "sub.b as c", "d", "....e", "sub.inner (on demand)", "sub.inner.m.X", "sub.pkg.sub.g", "absolute.pkg.h"),
				importNames(model, "sample"));
		//the import names the imported class
		assertTrue(model.getClassList().stream().anyMatch(umlClass -> umlClass.getName().equals("sub.inner.m.X")));
	}

	@Test
	public void testRootPackage() {
		String source = """
				from . import a
				from .. import b
				from . import *
				from .m import X
				""";
		UMLModel model = model(Map.of("pkg/sample.py", source));
		assertEquals(List.of("a", "..b", ". (on demand)", "m.X"), importNames(model, "sample"));
	}

	private static UMLModel model(Map<String, String> files) {
		return assertDoesNotThrow(() -> new UMLModelASTReader(files, Set.of("pkg"), false).getUmlModel());
	}

	private static List<String> importNames(UMLModel model, String moduleName) {
		UMLClass module = model.getClassList().stream()
				.filter(umlClass -> umlClass.getLocationInfo().getFilePath().endsWith("/" + moduleName + ".py") && !umlClass.getImportedTypes().isEmpty())
				.findFirst()
				.orElseThrow(() -> new AssertionError("The module must have the imports"));
		List<String> imports = new ArrayList<>();
		for(UMLImport imported : module.getImportedTypes()) {
			imports.add(imported.getName() + imported.getAlias().map(alias -> " as " + alias).orElse("") + (imported.isOnDemand() ? " (on demand)" : ""));
		}
		return imports;
	}
}
