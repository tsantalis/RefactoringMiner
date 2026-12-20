package gr.uom.java.xmi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;

//the declarations of the Rust model (step 2 of the Rust model spike) and the class-level refactorings they give
public class RustFileProcessorTest {
	private static final String FILE = "geo/src/shapes.rs";

	private static final String SHAPES = """
			//! Shapes.
			use std::fmt;
			use std::collections::{self, HashMap as Map};
			use crate::units::*;

			/// A point.
			#[derive(Debug, Clone)]
			pub struct Point<T: Copy> where T: Default {
			    pub x: T,
			    pub(crate) y: T,
			    tag: Map<String, u8>,
			}

			pub struct Meters(pub f64, f64);

			pub enum Shape {
			    Empty,
			    Circle(Point<f64>, f64),
			    Rect { min: Point<f64>, max: Point<f64> },
			    Big = 10,
			}

			pub trait Area: fmt::Debug {
			    const SIDES: usize;
			    type Unit;
			    fn area(&self) -> f64;
			    fn name(&self) -> String {
			        String::new()
			    }
			}

			impl<T: Copy> Point<T> {
			    pub fn new(x: T, y: T) -> Self {
			        Point { x, y, tag: Map::new() }
			    }
			    pub(super) fn swap(&mut self) {}
			    async fn load(self: Box<Self>, mut retries: u32) {}
			}

			impl fmt::Display for Point<f64> {
			    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
			        write!(f, "{}", self.x)
			    }
			}

			impl<T: fmt::Debug> Area for T {
			    const SIDES: usize = 0;
			    type Unit = f64;
			    fn area(&self) -> f64 {
			        0.0
			    }
			}

			pub const ORIGIN: f64 = 0.0;
			static mut COUNT: u32 = 0;
			pub type Points = Vec<Point<f64>>;

			pub fn origin() -> Point<f64> {
			    Point::new(0.0, 0.0)
			}

			#[cfg(test)]
			mod tests {
			    use super::*;

			    #[test]
			    fn origin_is_zero() {
			        assert_eq!(origin().x, 0.0);
			    }

			    #[tokio::test]
			    async fn loads() {}
			}
			""";

	private static UMLModel model(Map<String, String> files) {
		return new UMLModelASTReader(files, Set.of(), false).getUmlModel();
	}

	private static UMLClass classNamed(UMLModel model, String name) {
		for(UMLClass umlClass : model.getClassList()) {
			if(umlClass.getName().equals(name)) {
				return umlClass;
			}
		}
		return null;
	}

	private static UMLOperation operationNamed(UMLClass umlClass, String name) {
		for(UMLOperation operation : umlClass.getOperations()) {
			if(operation.getName().equals(name)) {
				return operation;
			}
		}
		return null;
	}

	private static List<String> modifiers(UMLOperation operation) {
		return operation.getModifiers().stream().map(UMLModifier::getKeyword).toList();
	}

	private static List<String> refactorings(Map<String, String> before, Map<String, String> after) throws Exception {
		return model(before).diff(model(after)).getRefactorings().stream().map(Refactoring::toString).sorted().toList();
	}

	@Test
	public void modulesAndTypes() {
		UMLModel model = model(Map.of(FILE, SHAPES));
		List<String> classes = model.getClassList().stream().map(UMLClass::getName).sorted().toList();
		assertEquals(List.of("geo.shapes.Area", "geo.shapes.Meters", "geo.shapes.Point", "geo.shapes.Shape", "geo.shapes.Shape.Rect",
				"geo.shapes.__module__", "geo.shapes.tests.__module__"), classes);
		UMLClass module = classNamed(model, "geo.shapes.__module__");
		assertTrue(module.isModule());
		assertTrue(module.getJavadoc().getText().contains("Shapes."));
		//one import per leaf of a use tree, with crate resolved, self of a group as the group's path and as as the alias
		List<String> imports = module.getImportedTypes().stream().map(i -> i.getName() + (i.isOnDemand() ? ".*" : "") + i.getAlias().map(a -> " as " + a).orElse("")).toList();
		assertEquals(List.of("std.fmt", "std.collections", "std.collections.HashMap as Map", "geo.units.*"), imports);
		assertEquals(List.of("ORIGIN", "COUNT", "<T as Area>::SIDES"), module.getAttributes().stream().map(UMLAttribute::getName).toList());
		assertTrue(module.getAttributes().get(0).isFinal());
		assertFalse(module.getAttributes().get(1).isFinal());
		assertEquals(Visibility.PRIVATE, module.getAttributes().get(1).getVisibility());
		assertEquals("Points", module.getTypeAliasList().get(0).getNonQualifiedName());
		assertEquals("Vec<Point<f64>>", module.getTypeAliasList().get(0).getRightType().toString());

		UMLClass point = classNamed(model, "geo.shapes.Point");
		assertTrue(point.isStruct());
		assertEquals(List.of("derive"), point.getAnnotations().stream().map(UMLAnnotation::getTypeName).toList());
		assertTrue(point.getJavadoc().getText().contains("A point."));
		//the bounds of the where clause are bounds of the type parameter
		assertEquals("[Copy, Default]", point.getTypeParameters().get(0).getTypeBounds().toString());
		assertEquals(List.of("x", "y", "tag"), point.getAttributes().stream().map(UMLAttribute::getName).toList());
		assertEquals(List.of(Visibility.PUBLIC, Visibility.INTERNAL, Visibility.PRIVATE), point.getAttributes().stream().map(UMLAttribute::getVisibility).toList());
		assertEquals("Map<String, u8>", point.getAttributes().get(2).getType().toString());
		assertNotNull(point.getAttributes().get(0).getVariableDeclaration());

		UMLClass meters = classNamed(model, "geo.shapes.Meters");
		assertEquals(List.of("0", "1"), meters.getAttributes().stream().map(UMLAttribute::getName).toList());

		//unit and tuple variants are enum constants, a record variant a nested class (D3)
		UMLClass shape = classNamed(model, "geo.shapes.Shape");
		assertTrue(shape.isEnum());
		assertEquals(List.of("Empty", "Circle", "Big"), shape.getEnumConstants().stream().map(UMLEnumConstant::getName).toList());
		assertEquals(List.of("Point<f64>", "f64"), shape.getEnumConstants().get(1).getArguments());
		assertEquals(List.of("10"), shape.getEnumConstants().get(2).getArguments());
		UMLClass rect = classNamed(model, "geo.shapes.Shape.Rect");
		assertFalse(rect.isTopLevel());
		assertEquals(List.of("min", "max"), rect.getAttributes().stream().map(UMLAttribute::getName).toList());

		UMLClass area = classNamed(model, "geo.shapes.Area");
		assertTrue(area.isInterface());
		assertEquals("[fmt.Debug]", area.getImplementedInterfaces().toString());
		assertTrue(operationNamed(area, "area").isAbstract());
		assertTrue(operationNamed(area, "name").isDefault());
		assertEquals("SIDES", area.getAttributes().get(0).getName());
		assertEquals("Unit", area.getTypeAliasList().get(0).getNonQualifiedName());
	}

	@Test
	public void implBlocksAreFoldedIntoTheirType() {
		UMLModel model = model(Map.of(FILE, SHAPES));
		UMLClass point = classNamed(model, "geo.shapes.Point");
		assertEquals(List.of("new", "swap", "load", "Display::fmt"), point.getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals("[fmt.Display]", point.getImplementedInterfaces().toString());
		//no self parameter is static, and the self parameter is a modifier (D2)
		UMLOperation constructor = operationNamed(point, "new");
		assertTrue(constructor.isStatic());
		assertFalse(constructor.isConstructor());
		assertEquals("Self", constructor.getReturnParameter().getType().toString());
		assertEquals(Visibility.PACKAGE, operationNamed(point, "swap").getVisibility());
		assertEquals(List.of("&mut self"), modifiers(operationNamed(point, "swap")));
		UMLOperation load = operationNamed(point, "load");
		assertFalse(load.isStatic());
		assertEquals(Visibility.PRIVATE, load.getVisibility());
		assertEquals(List.of("async", "self: Box<Self>"), modifiers(load));
		assertEquals("retries", load.getParameterNameList().get(0));
		assertFalse(load.getParameters().get(0).getVariableDeclaration().isFinal());
		UMLOperation fmt = operationNamed(point, "Display::fmt");
		assertEquals(Visibility.PUBLIC, fmt.getVisibility());
		assertEquals("[&mut fmt.Formatter<'_>]", fmt.getParameterTypeList().toString());
		//a blanket impl goes to the module class, its methods named as Rust qualifies them
		UMLClass module = classNamed(model, "geo.shapes.__module__");
		assertEquals(List.of("<T as Area>::area", "origin"), module.getOperations().stream().map(UMLOperation::getName).sorted().toList());
		assertEquals(List.of("Points", "<T as Area>::Unit"), module.getTypeAliasList().stream().map(UMLTypeAlias::getNonQualifiedName).toList());
	}

	@Test
	public void testsAndInlineModules() {
		UMLModel model = model(Map.of(FILE, SHAPES));
		UMLClass tests = classNamed(model, "geo.shapes.tests.__module__");
		assertEquals(List.of("cfg"), tests.getAnnotations().stream().map(UMLAnnotation::getTypeName).toList());
		assertEquals(List.of("geo.shapes.*"), tests.getImportedTypes().stream().map(i -> i.getName() + (i.isOnDemand() ? ".*" : "")).toList());
		assertTrue(operationNamed(tests, "origin_is_zero").isTest());
		assertTrue(operationNamed(tests, "loads").isTest());
		assertTrue(tests.isTestClass());
		assertFalse(operationNamed(classNamed(model, "geo.shapes.__module__"), "origin").isTest());
	}

	@Test
	public void implBlocksOfTypesOfOtherFilesAreParts() {
		String impl = """
				use crate::shapes::Point as P;

				impl P<f64> {
				    pub fn norm(&self) -> f64 {
				        self.x
				    }
				}

				impl super::super::shapes::Meters {
				    fn value(&self) -> f64 {
				        self.0
				    }
				}
				""";
		UMLModel model = model(Map.of("geo/src/ops/norm.rs", impl));
		Map<String, List<String>> parts = model.getClassList().stream().filter(c -> !c.isModule())
				.collect(Collectors.toMap(UMLClass::getName, c -> c.getOperations().stream().map(UMLOperation::getName).toList()));
		assertEquals(Map.of("geo.shapes.Point", List.of("norm"), "geo.shapes.Meters", List.of("value")), parts);
		UMLClass point = classNamed(model, "geo.shapes.Point");
		assertTrue(point.isPartial());
		assertEquals("geo/src/ops/norm.rs", point.getSourceFile());
		assertFalse(classNamed(model, "geo.ops.norm.__module__").isPartial());
	}

	@Test
	public void classLevelRefactorings() throws Exception {
		String shapes = """
				pub struct Point {
				    pub x: f64,
				    pub y: f64,
				}

				impl Point {
				    pub fn norm(&self) -> f64 {
				        self.x
				    }
				}

				pub fn origin() -> Point {
				    Point { x: 0.0, y: 0.0 }
				}
				""";
		assertEquals(List.of("Change Return Type\tPoint to Vec2 in method public origin() : Vec2 from class geo.shapes.__module__",
				"Rename Class\tgeo.shapes.Point renamed to geo.shapes.Vec2"),
				refactorings(Map.of(FILE, shapes), Map.of(FILE, shapes.replace("Point", "Vec2"))));
		assertEquals(List.of("Change Attribute Type\ty : f64 to y : f32 in class geo.shapes.Point"),
				refactorings(Map.of(FILE, shapes), Map.of(FILE, shapes.replace("pub y: f64", "pub y: f32"))));
		//a file renamed moves its module class and its types
		assertEquals(List.of("Move Class\tgeo.shapes.Point moved to geo.point.Point", "Move Class\tgeo.shapes.__module__ moved to geo.point.__module__"),
				refactorings(Map.of(FILE, shapes), Map.of("geo/src/point.rs", shapes)));
		String origin = "pub fn origin() -> Point {\n    Point { x: 0.0, y: 0.0 }\n}\n";
		String helper = "pub fn helper() {}\n";
		assertEquals(List.of("Move Method\tpublic origin() : Point from class geo.shapes.__module__ to public origin() : Point from class geo.util.__module__"),
				refactorings(Map.of(FILE, shapes, "geo/src/util.rs", helper), Map.of(FILE, shapes.replace(origin, ""), "geo/src/util.rs", helper + "\n" + origin)));
		//an impl block moved to another file is a part of its type, extracted with the moved methods (D1)
		String norm = "    pub fn norm(&self) -> f64 {\n        self.x\n    }\n";
		assertEquals(List.of("Extract Partial Class\tgeo/src/norm.rs from class geo.shapes.Point in geo/src/shapes.rs",
				"Move Method\tpublic norm() : f64 from class geo.shapes.Point to public norm() : f64 from class geo.shapes.Point"),
				refactorings(Map.of(FILE, shapes), Map.of(FILE, shapes.replace(norm, ""), "geo/src/norm.rs", "use crate::shapes::Point;\n\nimpl Point {\n" + norm + "}\n")));
	}
}
