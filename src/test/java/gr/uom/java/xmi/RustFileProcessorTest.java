package gr.uom.java.xmi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.diff.InlineOperationRefactoring;
import gr.uom.java.xmi.diff.UMLClassDiff;
import gr.uom.java.xmi.diff.UMLPreprocessorStatementListDiff;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.OperationBody;
import gr.uom.java.xmi.decomposition.CompositeStatementObjectMapping;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.diff.UMLImportListDiff;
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

	private static final String PARSER = """
			pub struct Parser {
			    tokens: Vec<String>,
			    pos: usize,
			}

			impl Parser {
			    pub fn new(tokens: Vec<String>) -> Self {
			        Parser { tokens, pos: 0 }
			    }

			    pub fn next_token(&mut self) -> Option<String> {
			        if self.pos < self.tokens.len() {
			            let token = self.tokens[self.pos].clone();
			            self.pos += 1;
			            Some(token)
			        } else {
			            None
			        }
			    }

			    pub fn parse_all(&mut self) -> Vec<String> {
			        let mut result = Vec::new();
			        while let Some(token) = self.next_token() {
			            let trimmed = token.trim().to_string();
			            if !trimmed.is_empty() {
			                result.push(trimmed);
			            }
			        }
			        result
			    }
			}
			""";

	@Test
	public void methodBodyRefactorings() throws Exception {
		Map<String, String> before = Map.of(FILE, PARSER);
		String parser = "geo.shapes.Parser";
		assertEquals(List.of("Rename Method\tpublic next_token() : Option<String> renamed to public advance() : Option<String> in class " + parser),
				refactorings(before, Map.of(FILE, PARSER.replace("next_token", "advance"))));
		assertEquals(List.of("Rename Variable\ttrimmed : Inferred to cleaned : Inferred in method public parse_all() : Vec<String> from class " + parser),
				refactorings(before, Map.of(FILE, PARSER.replace("trimmed", "cleaned"))));
		assertEquals(List.of("Rename Attribute\tpos : usize to index : usize in class " + parser),
				refactorings(before, Map.of(FILE, PARSER.replace("pos", "index"))));
		assertEquals(List.of("Add Parameter\tskip_empty : bool in method public parse_all(skip_empty bool) : Vec<String> from class " + parser),
				refactorings(before, Map.of(FILE, PARSER.replace("parse_all(&mut self)", "parse_all(&mut self, skip_empty: bool)")
						.replace("if !trimmed.is_empty() {", "if !skip_empty || !trimmed.is_empty() {"))));
		String extractedVariable = PARSER.replace("            let token = self.tokens[self.pos].clone();",
				"            let current = self.pos;\n            let token = self.tokens[current].clone();");
		assertEquals(List.of("Extract Variable\tcurrent : Inferred in method public next_token() : Option<String> from class " + parser),
				refactorings(before, Map.of(FILE, extractedVariable)));
		assertEquals(List.of("Inline Variable\tcurrent : Inferred in method public next_token() : Option<String> from class " + parser),
				refactorings(Map.of(FILE, extractedVariable), before));
		//an associated function called on Self, a free function of the module, and a method called on self
		String body = "            let trimmed = token.trim().to_string();\n            if !trimmed.is_empty() {\n                result.push(trimmed);\n            }\n";
		String extracted = "    fn push_trimmed(result: &mut Vec<String>, token: String) {\n        let trimmed = token.trim().to_string();\n" +
				"        if !trimmed.is_empty() {\n            result.push(trimmed);\n        }\n    }\n\n";
		assertEquals(List.of("Extract Method\tprivate push_trimmed(result &mut Vec<String>, token String) extracted from public parse_all() : Vec<String> in class " + parser),
				refactorings(before, Map.of(FILE, PARSER.replace(body, "            Self::push_trimmed(&mut result, token);\n")
						.replace("    pub fn parse_all", extracted + "    pub fn parse_all"))));
		assertEquals(List.of("Extract And Move Method\tprivate push_trimmed(result &mut Vec<String>, token String) extracted from public parse_all() : Vec<String> in class " +
				parser + " & moved to class geo.shapes.__module__"),
				refactorings(before, Map.of(FILE, PARSER.replace(body, "            push_trimmed(&mut result, token);\n")
						.replace("impl Parser {", extracted.replace("    ", "") + "impl Parser {"))));
		assertEquals(List.of("Extract Method\tprivate clean(token &str) : String extracted from public parse_all() : Vec<String> in class " + parser),
				refactorings(before, Map.of(FILE, PARSER.replace("let trimmed = token.trim().to_string();", "let trimmed = self.clean(&token);")
						.replace("    pub fn parse_all", "    fn clean(&self, token: &str) -> String {\n        return token.trim().to_string();\n    }\n\n    pub fn parse_all"))));
		//a function whose body is only an expression has it as its expression, as a Kotlin fun clean(token: String) = token.trim()
		String clean = "    fn clean(token: &str) -> String {\n        token.trim().to_string()\n    }\n\n";
		String extractedClean = PARSER.replace("let trimmed = token.trim().to_string();", "let trimmed = Self::clean(&token);")
				.replace("    pub fn parse_all", clean + "    pub fn parse_all");
		assertEquals(List.of("Extract Method\tprivate clean(token &str) : String extracted from public parse_all() : Vec<String> in class " + parser),
				refactorings(before, Map.of(FILE, extractedClean)));
		assertEquals(List.of("Extract Method\tprivate clean(token &str) : String extracted from public parse_all() : Vec<String> in class " + parser),
				refactorings(before, Map.of(FILE, PARSER.replace("let trimmed = token.trim().to_string();", "let trimmed = self.clean(&token);")
						.replace("    pub fn parse_all", clean.replace("clean(token", "clean(&self, token") + "    pub fn parse_all"))));
		assertEquals(List.of("Inline Method\tprivate clean(token &str) : String inlined to public parse_all() : Vec<String> in class " + parser),
				refactorings(Map.of(FILE, extractedClean), before));
		UMLOperation cleanOperation = operationNamed(classNamed(model(Map.of(FILE, extractedClean)), parser), "clean");
		assertEquals(null, cleanOperation.getBody());
		assertEquals("token.trim().to_string()", cleanOperation.getDefaultExpression().getString());
	}

	private static final String NESTED = """
			pub fn summarize(values: &[u32]) -> u32 {
			    fn double(x: u32) -> u32 {
			        let doubled = x * 2;
			        doubled
			    }

			    struct Acc {
			        total: u32,
			    }

			    impl Acc {
			        fn add(&mut self, v: u32) {
			            self.total += v;
			        }
			    }

			    enum Mode { Sum, Max }

			    let mut acc = Acc { total: 0 };
			    for v in values {
			        acc.add(double(*v));
			    }
			    acc.total
			}
			""";

	@Test
	public void nestedItems() throws Exception {
		UMLModel model = model(Map.of(FILE, NESTED));
		//the items of a body are nested in its function, not types of the module
		assertEquals(List.of("geo.shapes.__module__"), model.getClassList().stream().map(UMLClass::getName).toList());
		UMLOperation summarize = operationNamed(classNamed(model, "geo.shapes.__module__"), "summarize");
		UMLOperation nestedDouble = summarize.getNestedOperations().get(0);
		assertEquals(1, summarize.getNestedOperations().size());
		assertEquals("geo.shapes.__module__.summarize", nestedDouble.getClassName());
		assertEquals("double", nestedDouble.getName());
		assertTrue(nestedDouble.isStatic());
		List<UMLClass> nestedClasses = summarize.getNestedClasses();
		assertEquals(List.of("geo.shapes.Acc", "geo.shapes.Mode"), nestedClasses.stream().map(UMLClass::getName).toList());
		assertFalse(nestedClasses.get(0).isTopLevel());
		//the impl of a nested struct is folded into it
		assertEquals(List.of("add"), nestedClasses.get(0).getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals(2, nestedClasses.get(1).getEnumConstants().size());
		//the items are not statements: let and for, while the tail is the function's default expression, with its body
		assertEquals(2, summarize.getBody().getCompositeStatement().getStatements().size());
		assertEquals("acc.total", summarize.getDefaultExpression().getString());
		assertEquals(LocationInfo.CodeElementType.FUNCTION_INITIALIZER_EXPRESSION, summarize.getDefaultExpression().getLocationInfo().getCodeElementType());
		//the tail expression is in the scope of the let of its body
		assertEquals(List.of("values", "acc"), summarize.getVariableDeclarationsInScope(summarize.getDefaultExpression().getLocationInfo()).stream()
				.map(VariableDeclaration::getVariableName).toList());
		Map<String, String> before = Map.of(FILE, NESTED);
		//the replacement also renames doubled to twiced
		assertEquals(List.of("Rename Method\tprivate double(x u32) : u32 renamed to private twice(x u32) : u32 in class geo.shapes.__module__.summarize",
				"Rename Variable\tdoubled : Inferred to twiced : Inferred in method private twice(x u32) : u32 from class geo.shapes.__module__.summarize"),
				refactorings(before, Map.of(FILE, NESTED.replace("double", "twice"))));
		//the variable is the whole tail of the block: the renamed let and the tail are mapped
		assertEquals(List.of("Rename Variable\tdoubled : Inferred to result : Inferred in method private double(x u32) : u32 from class geo.shapes.__module__.summarize"),
				refactorings(before, Map.of(FILE, NESTED.replace("doubled", "result"))));
		assertEquals(List.of("Rename Method\tprivate add(v u32) renamed to private push(v u32) in class geo.shapes.Acc"),
				refactorings(before, Map.of(FILE, NESTED.replace("fn add(&mut self, v: u32)", "fn push(&mut self, v: u32)").replace("acc.add(", "acc.push("))));
		assertEquals(List.of("Rename Attribute\ttotal : u32 to sum : u32 in class geo.shapes.Acc"),
				refactorings(before, Map.of(FILE, NESTED.replace("total", "sum"))));
		assertEquals(List.of("Rename Class\tgeo.shapes.Acc renamed to geo.shapes.Accumulator"),
				refactorings(before, Map.of(FILE, NESTED.replace("Acc", "Accumulator"))));
		//a nested function moved out to the module
		String nestedFunction = "    fn double(x: u32) -> u32 {\n        let doubled = x * 2;\n        doubled\n    }\n\n";
		assertEquals(List.of("Move Method\tprivate double(x u32) : u32 from class geo.shapes.__module__.summarize to private double(x u32) : u32 from class geo.shapes.__module__"),
				refactorings(before, Map.of(FILE, NESTED.replace(nestedFunction, "") + "\nfn double(x: u32) -> u32 {\n    let doubled = x * 2;\n    doubled\n}\n")));
	}

	@Test
	public void statementsOfBodies() {
		String source = """
				fn total(items: &[u32], limit: Option<u32>) -> u32 {
				    let sum = items.iter().map(|v| v * 2).sum::<u32>();
				    let sum = sum + 1;
				    if let Some(max) = limit {
				        assert_eq!(max  >  0, true, "limit {}", max);
				    }
				    match limit {
				        Some(n) if n > sum => n,
				        _ => sum,
				    }
				}
				""";
		UMLModel model = model(Map.of(FILE, source));
		UMLOperation total = operationNamed(classNamed(model, "geo.shapes.__module__"), "total");
		CompositeStatementObject body = total.getBody().getCompositeStatement();
		List<String> statements = body.getStatements().stream().map(s -> s.getLocationInfo().getCodeElementType() + " " + s.getString()).toList();
		assertEquals(List.of("VARIABLE_DECLARATION_STATEMENT let sum = items.iter().map(|v| v * 2).sum::<u32>();\n",
				"VARIABLE_DECLARATION_STATEMENT let sum = sum + 1;\n",
				"IF_STATEMENT if(let Some(max) = limit)",
				"WHEN_STATEMENT when(limit)"), statements);
		//the scope of the first sum ends with the let that shadows it, which uses it (D6)
		VariableDeclaration first = body.getStatements().get(0).getVariableDeclarations().get(0);
		VariableDeclaration second = body.getStatements().get(1).getVariableDeclarations().get(0);
		assertEquals(body.getStatements().get(1).getLocationInfo().getEndOffset(), first.getScope().getEndOffset());
		assertTrue(first.getStatementsInScopeUsingVariable().contains(body.getStatements().get(1)));
		assertEquals(2, second.getStatementsInScopeUsingVariable().size());
		//the binding of if let is declared by the if, the macro arguments are expressions
		CompositeStatementObject ifLet = (CompositeStatementObject)body.getStatements().get(2);
		assertEquals("max", ifLet.getVariableDeclarations().get(0).getVariableName());
		AbstractCodeFragment assertion = ifLet.getLeaves().get(0);
		assertEquals("assert_eq!(max > 0, true, \"limit {}\", max);\n", assertion.getString());
		AbstractCall call = assertion.getMethodInvocations().get(0);
		assertEquals("assert_eq!", call.getName());
		assertEquals(List.of("max > 0", "true", "\"limit {}\"", "max"), call.arguments());
		//a match arm is an entry whose pattern and guard are its conditions, and n is declared by the arm
		CompositeStatementObject match = (CompositeStatementObject)body.getStatements().get(3);
		CompositeStatementObject arm = (CompositeStatementObject)match.getStatements().get(0);
		assertEquals(List.of("Some(n)", "n > sum", "n"), arm.getExpressions().stream().map(AbstractExpression::getString).toList());
		assertEquals("n", arm.getVariableDeclarations().get(0).getVariableName());
		assertEquals(1, total.getAllLambdas().size());
	}

	@Test
	public void tailExpressions() throws Exception {
		String before = """
				fn double(x: u32) -> u32 {
				    let doubled = x * 2;
				    doubled
				}

				fn area(w: u32, h: u32) -> u32 {
				    let product = w * h;
				    println!("{}", product);
				    product + 1
				}
				""";
		Map<String, String> files = Map.of(FILE, before);
		UMLModel model = model(files);
		UMLOperation area = model.getClassList().get(0).getOperations().get(1);
		//a body with statements has its tail expression as its default expression
		assertEquals(List.of("let product = w * h;", "println!(\"{}\", product);"), area.getBody().getCompositeStatement().getStatements().stream()
				.map(statement -> statement.getString().strip()).toList());
		assertEquals("product + 1", area.getDefaultExpression().getString());
		//the tail expression is mapped with the statements of the body
		assertEquals(List.of("Rename Variable\tdoubled : Inferred to result : Inferred in method private double(x u32) : u32 from class geo.shapes.__module__"),
				refactorings(files, Map.of(FILE, before.replace("doubled", "result"))));
		//a variable inlined to the tail expression
		assertEquals(List.of("Inline Variable\tproduct : Inferred in method private area(w u32, h u32) : u32 from class geo.shapes.__module__"),
				refactorings(files, Map.of(FILE, before.replace("    let product = w * h;\n    println!(\"{}\", product);\n    product + 1\n", "    println!(\"{}\", w * h);\n    w * h + 1\n"))));
		//a closure body with statements has its tail expression as the closure's expression, while a block that is only a tail is the closure's expression
		String closures = """
				fn total(values: &[u32]) -> u32 {
				    values.iter().map(|v| {
				        let doubled = v * 2;
				        doubled
				    }).map(|v| { v + 1 }).sum()
				}
				""";
		UMLOperation total = model(Map.of(FILE, closures)).getClassList().get(0).getOperations().get(0);
		List<LambdaExpressionObject> lambdas = total.getAllLambdas();
		assertEquals(2, lambdas.size());
		assertEquals(List.of("let doubled = v * 2;"), lambdas.get(0).getBody().getCompositeStatement().getStatements().stream()
				.map(statement -> statement.getString().strip()).toList());
		assertEquals("doubled", lambdas.get(0).getExpression().getString());
		assertEquals(null, lambdas.get(1).getBody());
		assertEquals("v + 1", lambdas.get(1).getExpression().getString());
		//the tail expressions of the closures are mapped with the statements of their bodies
		assertEquals(List.of("Rename Variable\tdoubled : Inferred to result : Inferred in method private total(values &[u32]) : u32 from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, closures), Map.of(FILE, closures.replace("doubled", "result"))));
		//the tail expression of an inner block is the tail expression of its block, which is not one of the block's statements
		String blocks = """
				fn price(ok: bool, x: u32, opt: Option<&str>) -> usize {
				    let total = if ok {
				        let doubled = x * 2;
				        doubled
				    } else {
				        0
				    };
				    let name = match opt {
				        Some(v) => {
				            let trimmed = v.trim();
				            trimmed
				        }
				        None => "",
				    };
				    total as usize + name.len()
				}
				""";
		UMLOperation price = model(Map.of(FILE, blocks)).getClassList().get(0).getOperations().get(0);
		List<CompositeStatementObject> tailBlocks = price.getBody().getCompositeStatement().getInnerNodes().stream()
				.filter(composite -> composite.getTailExpression() != null).toList();
		assertEquals(List.of("doubled", "0", "trimmed"), tailBlocks.stream().map(block -> block.getTailExpression().getString()).toList());
		assertEquals(List.of("{", "{", "{"), tailBlocks.stream().map(CompositeStatementObject::toString).toList());
		assertEquals(LocationInfo.CodeElementType.BLOCK_TAIL_EXPRESSION, tailBlocks.get(0).getTailExpression().getLocationInfo().getCodeElementType());
		assertEquals(List.of("let doubled = x * 2;", "doubled"), tailBlocks.get(0).getLeaves().stream().map(leaf -> leaf.getString().strip()).toList());
		//the tail expression of a labeled block is the tail expression of its block
		String labeled = """
				fn find(values: &[u32]) -> u32 {
				    'search: {
				        if values.is_empty() {
				            break 'search 0;
				        }
				        let doubled = values[0] * 2;
				        doubled
				    }
				}
				""";
		UMLOperation find = model(Map.of(FILE, labeled)).getClassList().get(0).getOperations().get(0);
		assertEquals(List.of("doubled"), find.getBody().getCompositeStatement().getInnerNodes().stream()
				.filter(composite -> composite.getTailExpression() != null).map(composite -> composite.getTailExpression().getString()).toList());
		assertEquals(List.of("Rename Variable\tdoubled : Inferred to result : Inferred in method private find(values &[u32]) : u32 from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, labeled), Map.of(FILE, labeled.replace("doubled", "result"))));
		//a labeled block or loop whose value initializes a let or is returned is a labeled statement before the statement, as in statement position
		String labeledValues = """
				fn first(values: &[u32]) -> u32 {
				    let found = 'search: {
				        if values.is_empty() {
				            break 'search 0;
				        }
				        values[0]
				    };
				    let index = 'scan: loop {
				        break 'scan found;
				    };
				    return 'end: {
				        index
				    };
				}
				""";
		UMLOperation firstValue = model(Map.of(FILE, labeledValues)).getClassList().get(0).getOperations().get(0);
		List<CompositeStatementObject> labeledStatements = firstValue.getBody().getCompositeStatement().getInnerNodes().stream()
				.filter(composite -> composite.getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.LABELED_STATEMENT).toList();
		assertEquals(List.of("'search", "'scan", "'end"), labeledStatements.stream().map(CompositeStatementObject::getLabel).toList());
		assertEquals(List.of(LocationInfo.CodeElementType.BLOCK, LocationInfo.CodeElementType.WHILE_STATEMENT, LocationInfo.CodeElementType.BLOCK),
				labeledStatements.stream().map(composite -> composite.getStatements().get(0).getLocationInfo().getCodeElementType()).toList());
		assertEquals(List.of("values[0]", "index"), firstValue.getBody().getCompositeStatement().getInnerNodes().stream()
				.filter(composite -> composite.getTailExpression() != null).map(composite -> composite.getTailExpression().getString()).toList());
		//the tails of unsafe, const and try blocks are tail expressions, while async and gen blocks are lambdas without parameters, and the async block of a closure is its expression
		String modifiers = """
				fn read(ptr: *const u32) -> u32 {
				    let value = unsafe {
				        let doubled = *ptr * 2;
				        doubled
				    };
				    let task = || async {
				        let fetched = load().await;
				        fetched
				    };
				    let quick = || async { load().await };
				    value
				}
				""";
		UMLOperation read = model(Map.of(FILE, modifiers)).getClassList().get(0).getOperations().get(0);
		assertEquals(List.of("doubled"), read.getBody().getCompositeStatement().getInnerNodes().stream()
				.filter(composite -> composite.getTailExpression() != null).map(composite -> composite.getTailExpression().getString()).toList());
		List<LambdaExpressionObject> asyncClosures = read.getAllLambdas();
		assertEquals(4, asyncClosures.size());
		assertEquals("async { let fetched = load().await; fetched }", asyncClosures.get(0).getExpression().getString());
		assertEquals(1, asyncClosures.get(0).getExpression().getLambdas().size());
		assertEquals("fetched", asyncClosures.get(1).getExpression().getString());
		assertEquals(1, asyncClosures.get(1).getBody().getCompositeStatement().getStatements().size());
		assertEquals("async { load().await }", asyncClosures.get(2).getExpression().getString());
		assertEquals("load().await", asyncClosures.get(3).getExpression().getString());
		assertNull(asyncClosures.get(3).getBody());
		assertEquals(List.of("Rename Variable\tdoubled : Inferred to result : Inferred in method private read(ptr *const u32) : u32 from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, modifiers), Map.of(FILE, modifiers.replace("doubled", "result"))));
		//a return, break or continue at the end of a block is its statement, not a tail expression
		String jumps = """
				fn first(values: &[u32]) -> u32 {
				    for v in values {
				        if *v > 10 {
				            return *v
				        }
				        if *v == 0 {
				            continue
				        }
				    }
				    0
				}
				""";
		UMLOperation first = model(Map.of(FILE, jumps)).getClassList().get(0).getOperations().get(0);
		assertEquals(List.of(LocationInfo.CodeElementType.RETURN_STATEMENT, LocationInfo.CodeElementType.CONTINUE_STATEMENT), first.getBody().getCompositeStatement().getLeaves().stream()
				.map(leaf -> leaf.getLocationInfo().getCodeElementType()).toList());
		assertEquals("0", first.getDefaultExpression().getString());
		//the tail expressions of mapped blocks are mapped with the statements of the blocks
		assertEquals(List.of("Rename Variable\tdoubled : Inferred to result : Inferred in method private price(ok bool, x u32, opt Option<&str>) : usize from class geo.shapes.__module__",
				"Rename Variable\ttrimmed : Inferred to clean : Inferred in method private price(ok bool, x u32, opt Option<&str>) : usize from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, blocks), Map.of(FILE, blocks.replace("doubled", "result").replace("trimmed", "clean"))));
		//a function extracted from a statement and the tail expression, whose call is the new tail expression, reported as for Kotlin
		assertEquals(List.of("Change Variable Type\tproduct : Inferred to v : u32 in method private report(v u32) : u32 from class geo.shapes.__module__",
				"Extract Method\tprivate report(v u32) : u32 extracted from private area(w u32, h u32) : u32 in class geo.shapes.__module__",
				"Parameterize Variable\tproduct : Inferred to v : u32 in method private report(v u32) : u32 from class geo.shapes.__module__"),
				refactorings(files, Map.of(FILE, before.replace("    println!(\"{}\", product);\n    product + 1\n}\n", "    report(product)\n}\n\nfn report(v: u32) -> u32 {\n    println!(\"{}\", v);\n    v + 1\n}\n"))));
	}

	@Test
	public void asyncAndGenBlocksAreLambdas() throws Exception {
		//an async or gen block is a lambda without parameters in every position, i.e., in a call argument, whose body was not in the model as a block
		String before = """
				fn serve(url: &str) -> usize {
				    spawn(async move {
				        let response = fetch(url).await;
				        response.len()
				    });
				    let task = async { work().await };
				    let numbers = gen { yield 1; };
				    0
				}
				""";
		UMLOperation serve = model(Map.of(FILE, before)).getClassList().get(0).getOperations().get(0);
		assertEquals(List.of(LocationInfo.CodeElementType.EXPRESSION_STATEMENT, LocationInfo.CodeElementType.VARIABLE_DECLARATION_STATEMENT,
				LocationInfo.CodeElementType.VARIABLE_DECLARATION_STATEMENT), serve.getBody().getCompositeStatement().getStatements().stream()
				.map(statement -> statement.getLocationInfo().getCodeElementType()).toList());
		List<LambdaExpressionObject> lambdas = serve.getAllLambdas();
		assertEquals(List.of("async move { let response = fetch(url).await; response.len() }", "async { work().await }", "gen { yield 1; }"),
				lambdas.stream().map(LambdaExpressionObject::getString).toList());
		assertEquals("response.len()", lambdas.get(0).getExpression().getString());
		assertEquals(List.of("let response = fetch(url).await;"), lambdas.get(0).getBody().getCompositeStatement().getLeaves().stream()
				.map(leaf -> leaf.getString().trim()).toList());
		assertEquals(List.of("Rename Variable\tresponse : Inferred to reply : Inferred in method private serve(url &str) : usize from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, before), Map.of(FILE, before.replace("response", "reply"))));
		//a function returning an async block has it as its expression
		UMLOperation make = model(Map.of(FILE, "fn make() -> impl Future<Output = u32> {\n    async move { compute().await }\n}\n")).getClassList().get(0).getOperations().get(0);
		assertEquals("async move { compute().await }", make.getDefaultExpression().getString());
		assertEquals(1, make.getAllLambdas().size());
	}

	@Test
	public void unsafeConstAndTryBlocksAreCompositesOfTheirOwnKind() throws Exception {
		//unsafe { … }, const { … } and try { … } are composites of their own kind, whose statements are their children and whose tails are their own
		String before = """
				fn read<T: Gc>(ptr: *mut u32) -> Option<u32> {
				    const { assert!(T::USE_GC) };
				    unsafe {
				        let doubled = *ptr * 2;
				        ptr.write(doubled);
				    }
				    let parsed: Option<u32> = try {
				        let a = first()?;
				        a + 1
				    };
				    parsed
				}
				""";
		UMLOperation read = model(Map.of(FILE, before)).getClassList().get(0).getOperations().get(0);
		CompositeStatementObject body = read.getBody().getCompositeStatement();
		assertEquals(List.of("const {", "unsafe {", "try"), body.getInnerNodes().stream().filter(composite -> composite != body).map(CompositeStatementObject::getString).toList());
		assertEquals(List.of(LocationInfo.CodeElementType.CONST_STATEMENT, LocationInfo.CodeElementType.UNSAFE_STATEMENT, LocationInfo.CodeElementType.TRY_STATEMENT),
				body.getInnerNodes().stream().filter(composite -> composite != body).map(composite -> composite.getLocationInfo().getCodeElementType()).toList());
		CompositeStatementObject tryBlock = (CompositeStatementObject)body.getStatements().get(2);
		assertTrue(tryBlock instanceof gr.uom.java.xmi.decomposition.TryStatementObject);
		assertEquals(List.of("let a = first()?;"), tryBlock.getStatements().stream().map(statement -> statement.getString().trim()).toList());
		assertEquals("a + 1", tryBlock.getTailExpression().getString());
		assertEquals("assert!(T::USE_GC)", ((CompositeStatementObject)body.getStatements().get(0)).getTailExpression().getString());
		assertEquals(List.of("Rename Variable\ta : Inferred to b : Inferred in method private read(ptr *mut u32) : Option<u32> from class geo.shapes.__module__",
				"Rename Variable\tdoubled : Inferred to twice : Inferred in method private read(ptr *mut u32) : Option<u32> from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, before), Map.of(FILE, before.replace("doubled", "twice").replace("let a =", "let b =").replace("a + 1", "b + 1"))));
	}

	@Test
	public void blocksGivenAsArgumentsAreCompositesBeforeTheirStatement() throws Exception {
		//the statements of a block given as an argument run before the call, while a block without statements stays an expression of its statement
		String before = """
				fn protect(state: &mut State, handlers: Handlers) {
				    handlers.register({
				        let jobs = state.jobs.clone();
				        Box::new(move |action| kill(jobs, action))
				    }).expect("failed");
				    let total = sum({ let first = one(); first + 1 }, { two() });
				    state.start(total);
				}
				""";
		UMLOperation protect = operationNamed(classNamed(model(Map.of(FILE, before)), "geo.shapes.__module__"), "protect");
		CompositeStatementObject body = protect.getBody().getCompositeStatement();
		List<CompositeStatementObject> blocks = body.getInnerNodes().stream().filter(composite -> composite != body).toList();
		assertEquals(List.of("{", "{"), blocks.stream().map(CompositeStatementObject::getString).toList());
		assertEquals(List.of("let jobs = state.jobs.clone();\n", "let first = one();\n"), blocks.stream().map(block -> block.getStatements().get(0).getString()).toList());
		assertEquals("first + 1", blocks.get(1).getTailExpression().getString());
		assertEquals(5, body.getStatements().size());
		//a variable moved out of the block is the same variable, and is not extracted from the text of the call
		String after = """
				fn protect(state: &mut State, handlers: Handlers) {
				    let jobs = state.jobs.clone();
				    install(move || stop(&handlers, &jobs));
				    let total = sum({ let first = one(); first + 1 }, { two() });
				    state.start(total);
				}
				""";
		assertEquals(List.of(), refactorings(Map.of(FILE, before), Map.of(FILE, after)));
	}

	@Test
	public void compositesFollowedByQuestionMarkAreCompositesBeforeTheirStatement() throws Exception {
		//the match of let output = match call { … }?; is the match that was the tail of the function, and its arms are in the same order
		String before = """
				fn run(call: Call, input: Data) -> Result<Data, Error> {
				    match call {
				        Call::Ast(call) => {
				            let external = convert(call)?;
				            command.run(&external, input)
				        }
				        Call::Boxed(call) => {
				            let external = convert(call)?;
				            command.run(&external, input)
				        }
				    }
				}
				""";
		String after = """
				fn run(call: Call, input: Data) -> Result<Data, Error> {
				    let output = match call {
				        Call::Ast(call) => {
				            let external = convert(call)?;
				            command.run(&external, input)
				        }
				        Call::Boxed(call) => {
				            let external = convert(call)?;
				            command.run(&external, input)
				        }
				    }?;
				    Ok(output.checked())
				}
				""";
		assertEquals(List.of(), refactorings(Map.of(FILE, before), Map.of(FILE, after)));
		//the ? is part of the statement, the returned value, the assigned value and the tail, while their composites are before them
		String source = """
				fn copy(pipe: Pipe, buffer: &mut Buffer) -> Result<u32, Error> {
				    match pipe { Pipe::Plain(pipe) => pipe.read(buffer), Pipe::Tee(tee) => tee.read(buffer) }?;
				    buffer.size = { let size = buffer.count(); size.checked() }?;
				    if buffer.size == 0 {
				        return if buffer.closed { fail() } else { retry(buffer) }?;
				    }
				    Ok(match pipe { Pipe::Plain(pipe) => pipe.len(), Pipe::Tee(tee) => tee.len() }?)
				}
				""";
		UMLOperation copy = operationNamed(classNamed(model(Map.of(FILE, source)), "geo.shapes.__module__"), "copy");
		CompositeStatementObject body = copy.getBody().getCompositeStatement();
		List<String> composites = body.getInnerNodes().stream().filter(composite -> composite != body).map(CompositeStatementObject::getString).toList();
		assertEquals(List.of("(Pipe::Plain(pipe); pipe.read(buffer))", "(Pipe::Tee(tee); tee.read(buffer))", "when(pipe)", "{", "{", "{", "if(buffer.closed)", "{", "if(buffer.size == 0)"), composites);
	}

	@Test
	public void variablesNotHoldingTheReplacedExpressionAreNotExtracted() throws Exception {
		//sliced holds line, and end is only the position where line is cut, while module is the link between name and module_name
		String before = """
				fn complete(line: &str, position: usize, name: &str) {
				    parse("completer", line.as_bytes(), false);
				    push(build_system(name, 1));
				}
				""";
		String after = """
				fn complete(line: &str, position: usize, name: &str) {
				    let end = line.floor_char_boundary(position);
				    let sliced = &line[..end];
				    parse("completer", sliced.as_bytes(), false);
				    let module = Module::from_package(name);
				    let module_name = module.as_str();
				    push(build_system(module_name, 1));
				}
				""";
		assertEquals(List.of("module", "module_name", "sliced"), extractedVariables(before, after));
		//the method is called on another object than the one having the replaced field
		before = """
				struct Display { rects: Vec<Rect>, tracker: Tracker }
				impl Display {
				    fn swap(&self, surface: Surface) {
				        surface.swap_with_damage(1, &self.rects);
				    }
				}
				""";
		assertEquals(List.of(), extractedVariables(before, before.replace("surface.swap_with_damage(1, &self.rects)",
				"let damage = self.tracker.shape_damage(self.size.into());\n        surface.swap_with_damage(1, &damage)")));
		assertEquals(List.of("damage"), extractedVariables(before, before.replace("surface.swap_with_damage(1, &self.rects)",
				"let damage = self.shape_damage(1);\n        surface.swap_with_damage(1, &damage)")));
		//the variable stores the result of the extracted method
		before = """
				fn imports(base: &Path, path: PathBuf, paths: &mut Vec<PathBuf>) {
				    let mut path = resolve(path);
				    if path.is_relative() {
				        log("relative import");
				        path = base.join(path);
				    }
				    paths.push(Ok(path));
				}
				""";
		after = """
				fn imports(base: &Path, path: PathBuf, paths: &mut Vec<PathBuf>) {
				    let path = resolve(path);
				    let normalized = normalize(base, path);
				    paths.push(Ok(normalized));
				}
				fn normalize(base: &Path, path: PathBuf) -> PathBuf {
				    let mut path = path;
				    if path.is_relative() {
				        log("relative import");
				        path = base.join(path);
				    }
				    path
				}
				""";
		assertEquals(List.of(), extractedVariables(before, after));
		assertTrue(refactorings(Map.of(FILE, before), Map.of(FILE, after)).stream().anyMatch(refactoring -> refactoring.startsWith("Extract Method")));
	}

	private static List<String> extractedVariables(String before, String after) throws Exception {
		return refactorings(Map.of(FILE, before), Map.of(FILE, after)).stream().filter(refactoring -> refactoring.startsWith("Extract Variable"))
				.map(refactoring -> refactoring.split("\\s")[2]).sorted().toList();
	}

	@Test
	public void closuresWithoutBracesAreModelledAsClosuresWithBraces() throws Exception {
		//the match of |v| match v { … } is a composite of the closure's body, as for |v| { match v { … } }
		String before = """
				fn lens(values: &[&str]) -> Vec<usize> {
				    values.iter().map(|v| match v.get(1..) {
				        Some(s) => {
				            let trimmed = s.trim();
				            log(trimmed);
				            trimmed.len()
				        }
				        None => 0,
				    }).collect()
				}
				""";
		String braces = before.replace("|v| match v.get(1..) {", "|v| { match v.get(1..) {").replace("    }).collect()", "    } }).collect()");
		for(String source : List.of(before, braces)) {
			LambdaExpressionObject closure = model(Map.of(FILE, source)).getClassList().get(0).getOperations().get(0).getAllLambdas().get(0);
			assertEquals(null, closure.getExpression());
			assertEquals(List.of("let trimmed = s.trim();", "log(trimmed);", "trimmed.len()"), closure.getBody().getCompositeStatement().getLeaves().stream()
					.map(leaf -> leaf.getString().trim()).toList());
			assertEquals(LocationInfo.CodeElementType.WHEN_STATEMENT, closure.getBody().getCompositeStatement().getStatements().get(0).getLocationInfo().getCodeElementType());
		}
		List<String> rename = List.of("Rename Variable\ttrimmed : Inferred to clean : Inferred in method private lens(values &[&str]) : Vec<usize> from class geo.shapes.__module__");
		assertEquals(rename, refactorings(Map.of(FILE, before), Map.of(FILE, before.replace("trimmed", "clean"))));
		assertEquals(rename, refactorings(Map.of(FILE, before), Map.of(FILE, braces.replace("trimmed", "clean"))));
		assertEquals(List.of(), refactorings(Map.of(FILE, before), Map.of(FILE, braces)));
		//an if, a loop, a labeled block and a return are statements of the body too, while any other body is the expression of the closure
		UMLOperation run = model(Map.of(FILE, """
				fn run() {
				    a(|x| if x { b() } else { c() });
				    a(|| loop { b(); });
				    a(|x| 'found: { if x { break 'found 0; } 1 });
				    a(|x| return x);
				    a(|x| x + 1);
				}
				""")).getClassList().get(0).getOperations().get(0);
		List<LambdaExpressionObject> closures = run.getAllLambdas();
		assertEquals(List.of(LocationInfo.CodeElementType.IF_STATEMENT, LocationInfo.CodeElementType.WHILE_STATEMENT, LocationInfo.CodeElementType.LABELED_STATEMENT,
				LocationInfo.CodeElementType.RETURN_STATEMENT), closures.subList(0, 4).stream()
				.map(closure -> closure.getBody().getCompositeStatement().getStatements().get(0).getLocationInfo().getCodeElementType()).toList());
		assertEquals(null, closures.get(4).getBody());
		assertEquals("x + 1", closures.get(4).getExpression().getString());
	}

	@Test
	public void loopsOfMatchArmsAreComposites() throws Exception {
		String before = """
				fn run(x: u32) {
				    match x {
				        1 => loop {
				            let item = next();
				            if item.done() { break; }
				        },
				        _ => for i in 0..x { let twice = i * 2; go(twice); },
				    }
				}
				""";
		assertEquals(List.of("Rename Variable\titem : Inferred to entry : Inferred in method private run(x u32) from class geo.shapes.__module__",
				"Rename Variable\ttwice : Inferred to double : Inferred in method private run(x u32) from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, before), Map.of(FILE, before.replace("item", "entry").replace("twice", "double"))));
	}

	//the tail of a block is part of its content, like a statement: two blocks are mapped when their tails are, and not as empty blocks (helix e42c1e7d write_impl),
	//and the tail of a block inside a mapped statement is matched, i.e., the else block of let ... else { ... }
	@Test
	public void tailsAreContentOfTheirBlocks() throws Exception {
		String before = """
				fn save(doc: &Doc, config: &Config) -> bool {
				    let Some(name) = doc.name() else {
				        unreachable!("no name")
				    };
				    let format = if config.auto_format {
				        doc.auto_format(name)
				    } else {
				        None
				    };
				    format.is_none()
				}
				""";
		String after = """
				fn save(doc: &Doc, config: &Config) -> bool {
				    let Some(name) = doc.name() else {
				        unreachable!("no name")
				    };
				    log(name);
				    let job = if config.actions {
				        code_actions(name, 1)
				    } else {
				        tail
				    };
				    job.send()
				}
				""";
		var diff = model(Map.of(FILE, before)).diff(model(Map.of(FILE, after)));
		List<String> mappings = diff.getCommonClassDiffList().get(0).getOperationBodyMapperList().get(0).getMappings().stream()
				.map(mapping -> mapping.getFragment1().getLocationInfo().getStartLine() + " " + mapping.getFragment1().getString().strip() + " -> " +
						mapping.getFragment2().getLocationInfo().getStartLine() + " " + mapping.getFragment2().getString().strip()).toList();
		assertTrue(mappings.contains("3 unreachable!(\"no name\") -> 3 unreachable!(\"no name\")"), mappings.toString());
		assertTrue(mappings.contains("2 { -> 2 {"), mappings.toString());
		assertFalse(mappings.contains("7 { -> 8 {"), mappings.toString());
		assertFalse(mappings.contains("8 None -> 9 tail"), mappings.toString());
	}

	//an unsafe or const block with only simple statements is mapped to a plain block, also when its statements change
	@Test
	public void unsafeBlockBecomingPlainBlockIsMapped() throws Exception {
		String before = """
				fn copy(p: *mut u32, x: u32) {
				    start(x);
				    unsafe {
				        read(p);
				        write(p, x + 1);
				    }
				    end(x);
				}
				""";
		String after = before.replace("unsafe {", "{");
		String changed = after.replace("x + 1", "x + 2");
		assertTrue(compositeMappings(before, after).contains("unsafe { -> {"));
		assertTrue(compositeMappings(after, before).contains("{ -> unsafe {"));
		assertTrue(compositeMappings(before, changed).contains("unsafe { -> {"));
		assertTrue(compositeMappings(before.replace("unsafe", "const"), after).contains("const { -> {"));
	}

	private static List<String> compositeMappings(String before, String after) throws Exception {
		return model(Map.of(FILE, before)).diff(model(Map.of(FILE, after))).getCommonClassDiffList().get(0).getOperationBodyMapperList().get(0).getMappings().stream()
				.filter(CompositeStatementObjectMapping.class::isInstance).map(m -> m.getFragment1().getString().strip() + " -> " + m.getFragment2().getString().strip()).toList();
	}

	//a const or static declared in a body is a local variable, final unless static mut
	@Test
	public void constantsInBodiesAreLocalVariables() throws Exception {
		String before = """
				fn area(x: usize) -> usize {
				    const MAX: usize = 10;
				    static mut COUNT: u32 = 0;
				    const _: () = check();
				    send(x, MAX);
				    x * 2
				}
				""";
		UMLOperation area = model(Map.of(FILE, before)).getClassList().get(0).getOperations().get(0);
		assertEquals(List.of("const MAX: usize = 10;", "static mut COUNT: u32 = 0;", "const _: () = check();", "send(x, MAX);"),
				area.getBody().getCompositeStatement().getStatements().stream().map(statement -> statement.getString().strip()).toList());
		assertEquals(List.of("MAX : usize final true", "COUNT : u32 final false"),
				area.getAllVariableDeclarations().stream().filter(v -> !v.isParameter()).map(v -> v + " final " + v.isFinal()).toList());
		String method = " in method private area(x usize) : usize from class geo.shapes.__module__";
		assertEquals(List.of("Rename Variable\tMAX : usize to LIMIT : usize" + method),
				refactorings(Map.of(FILE, before), Map.of(FILE, before.replace("MAX", "LIMIT"))));
		String inlined = before.replace("    const MAX: usize = 10;\n", "").replace("MAX", "10");
		assertEquals(List.of("Inline Variable\tMAX : usize" + method), refactorings(Map.of(FILE, before), Map.of(FILE, inlined)));
		assertEquals(List.of("Extract Variable\tMAX : usize" + method), refactorings(Map.of(FILE, inlined), Map.of(FILE, before)));
	}

	//the uses of a body are the nested imports of its function, also when they are in a closure, and shadow the imports of the module for the items of the block
	@Test
	public void usesInBodiesAreNestedImports() throws Exception {
		String before = """
				use a::Item;
				use std::fs;

				fn load(x: u32) {
				    use crate::units::{Item, Meter as M};
				    use fs::File;
				    struct Holder { item: Item }
				    run(|| {
				        use b::prelude::*;
				        open(x);
				    });
				}
				""";
		UMLClass module = classNamed(model(Map.of(FILE, before)), "geo.shapes.__module__");
		UMLOperation load = module.getOperations().get(0);
		assertEquals(List.of("geo.units.Item", "geo.units.Meter", "std.fs.File", "b.prelude"), load.getNestedImports().stream().map(UMLImport::getName).toList());
		assertEquals("M", load.getNestedImports().get(1).getAlias().get());
		assertTrue(load.getNestedImports().get(3).isOnDemand());
		assertEquals(List.of("a.Item", "std.fs"), module.getImportedTypes().stream().map(UMLImport::getName).toList());
		assertEquals("geo.units.Item", load.getNestedClasses().get(0).getImportedTypes().get(0).getName());
		UMLImportListDiff diff = model(Map.of(FILE, before)).diff(model(Map.of(FILE, before.replace("fs::File", "fs::Dir")))).getCommonClassDiffList().get(0)
				.getOperationBodyMapperList().get(0).getImportListDiff();
		assertEquals(List.of("std.fs.File"), diff.getRemovedImports().stream().map(UMLImport::getName).toList());
		assertEquals(List.of("std.fs.Dir"), diff.getAddedImports().stream().map(UMLImport::getName).toList());
	}

	//an impl in a body of a type declared outside it is an impl of that type, and a type alias in a body is an alias of its function
	@Test
	public void implsOfOtherTypesAndTypeAliasesInBodies() throws Exception {
		String before = """
				struct Point { x: u32 }

				impl Point {
				    fn show(&self) {
				        type Pair = (u32, u32);
				        struct Local { y: u32 }
				        impl Local { fn local(&self) {} }
				        impl Print for Point { fn print(&self) { log(self.x); } }
				        impl Print for Local { fn print(&self) {} }
				        self.print();
				    }
				}
				""";
		UMLModel model = model(Map.of(FILE, before));
		UMLClass point = classNamed(model, "geo.shapes.Point");
		assertEquals(List.of("show", "Print::print"), point.getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals(List.of("Print"), point.getImplementedInterfaces().stream().map(UMLType::toString).toList());
		UMLOperation show = point.getOperations().get(0);
		assertEquals(List.of("Pair"), show.getTypeAliases().stream().map(UMLTypeAlias::getNonQualifiedName).toList());
		assertEquals(List.of("local", "Print::print"), show.getNestedClasses().get(0).getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals(List.of("self.print();"), show.getBody().getCompositeStatement().getStatements().stream().map(statement -> statement.getString().strip()).toList());
	}

	//the pattern of matches!(…) with a guard is not an expression, and is an argument of the call with the condition of the guard
	@Test
	public void patternsAreMacroArguments() throws Exception {
		String before = """
				fn check(event: Event, limit: u32) {
				    let found = matches!(event.key(), Some(n) if n > limit && valid(n));
				    assert_matches!(
				        event,
				        Event::Resize { width, .. } if width == limit,
				    );
				    record!(a => first(), b => second());
				}
				""";
		UMLOperation check = model(Map.of(FILE, before)).getClassList().get(0).getOperations().get(0);
		List<AbstractCall> macros = check.getAllOperationInvocations().stream().filter(call -> call.getName().endsWith("!")).toList();
		assertEquals(List.of("matches!(event.key(), Some(n) if n > limit && valid(n))", "assert_matches!(event, Event::Resize { width, .. } if width == limit)",
				"record!(a => first(), b => second())"), macros.stream().map(AbstractCall::getString).toList());
		assertEquals(List.of(List.of("event.key()", "Some(n)", "n > limit && valid(n)"), List.of("event", "Event::Resize { width, .. }", "width == limit"), List.of()),
				macros.stream().map(AbstractCall::arguments).toList());
		//the calls within the condition of the guard are calls of the function
		assertTrue(check.getAllOperationInvocations().stream().anyMatch(call -> call.getString().equals("valid(n)")));
		assertEquals(List.of("Rename Parameter\tlimit : u32 to max : u32 in method private check(event Event, max u32) from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, before), Map.of(FILE, before.replace("limit", "max"))));
	}

	//the inline snapshot @"…" of insta's macros is a string argument, and the @ stays in the text of the call
	@Test
	public void inlineSnapshotsAreMacroArguments() throws Exception {
		String before = """
				fn check(context: Context) {
				    uv_snapshot!(context.filters(), context.lock()
				        .arg("--frozen"), @r#"exit "0""#);
				    insta::assert_snapshot!(context.name(), @"abc",);
				    assert_snapshot!(@"def");
				    bind!(name @ value);
				}
				""";
		UMLOperation check = model(Map.of(FILE, before)).getClassList().get(0).getOperations().get(0);
		List<AbstractCall> macros = check.getAllOperationInvocations().stream().filter(call -> call.getName().endsWith("!")).toList();
		assertEquals(List.of("uv_snapshot!(context.filters(), context.lock().arg(\"--frozen\"), @r#\"exit \"0\"\"#)", "insta::assert_snapshot!(context.name(), @\"abc\")",
				"assert_snapshot!(@\"def\")", "bind!(name @ value)"), macros.stream().map(AbstractCall::getString).toList());
		assertEquals(List.of(List.of("context.filters()", "context.lock().arg(\"--frozen\")", "r#\"exit \"0\"\"#"), List.of("context.name()", "\"abc\""), List.of("\"def\""), List.of()),
				macros.stream().map(AbstractCall::arguments).toList());
		//the calls within the arguments are calls of the function
		assertTrue(check.getAllOperationInvocations().stream().anyMatch(call -> call.getName().equals("filters")));
	}

	//a block with statements given to a macro is a lambda without parameters, whose statements are matched one by one
	@Test
	public void blocksGivenToMacrosAreLambdas() throws Exception {
		String before = """
				fn check(context: Context) {
				    insta::with_settings!({
				        filters => context.filters(),
				    }, {
				        let content = context.read("a");
				        assert_snapshot!(content, @"abc");
				    });
				    allow_duplicates! {
				        for name in context.names() {
				            verify(name, 1);
				        }
				    }
				    send(json!({"type": "process", "id": 1}));
				    empty!({});
				    unsafe_call!(unsafe { read(1) });
				}
				""";
		UMLOperation check = model(Map.of(FILE, before)).getClassList().get(0).getOperations().get(0);
		List<AbstractCall> macros = check.getAllOperationInvocations().stream().filter(call -> call.getName().endsWith("!") && !call.getName().equals("assert_snapshot!")).toList();
		assertEquals(List.of("insta::with_settings!({ filters => context.filters() }, { let content = context.read(\"a\"); assert_snapshot!(content, @\"abc\"); })",
				"allow_duplicates! { for name in context.names() { verify(name, 1); } }", "json!({\"type\": \"process\", \"id\": 1})", "empty!({})",
				"unsafe_call!(unsafe { read(1) })"), macros.stream().map(AbstractCall::getString).toList());
		assertEquals(List.of(2, 1, 0, 1, 1), macros.stream().map(call -> call.arguments().size()).toList());
		List<LambdaExpressionObject> lambdas = check.getAllLambdas();
		assertEquals(2, lambdas.size());
		assertEquals(List.of("let content = context.read(\"a\");", "assert_snapshot!(content, @\"abc\");"),
				lambdas.get(0).getBody().getCompositeStatement().getLeaves().stream().map(statement -> statement.getString().strip()).toList());
		assertEquals(List.of("verify(name, 1);"),
				lambdas.get(1).getBody().getCompositeStatement().getLeaves().stream().map(statement -> statement.getString().strip()).toList());
		String after = before.replace("content", "text").replace("verify(name, 1)", "verify(name, 2)");
		assertEquals(List.of("Rename Variable\tcontent : Inferred to text : Inferred in method private check(context Context) from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, before), Map.of(FILE, after)));
	}

	//the items written in a macro call outside a body are items of the module, impl or trait with the call, and a macro is not expanded
	@Test
	public void itemsInMacroCalls() throws Exception {
		String before = """
				cfg_unix! {
				    use std::fmt::Display;
				    cfg_net! {
				        /// A socket.
				        #[derive(Debug)]
				        pub struct Socket { id: u32 }
				    }
				    impl Socket {
				        cfg_metrics! {
				            pub fn depth(&self) -> u32 { self.id + 1 }
				        }
				    }
				    mod sys { pub fn open() {} }
				}
				thread_local! {
				    static CURRENT: Cell<u32> = const { Cell::new(0) };
				}
				bitflags! { pub struct Mode: u32 { const NONE = 0; } }
				assert_value!(Socket: Send & Sync);
				include_str!("a.md");
				""";
		UMLModel model = model(Map.of(FILE, before));
		assertEquals(List.of("geo.shapes.Socket", "geo.shapes.__module__", "geo.shapes.sys.__module__"), model.getClassList().stream().map(UMLClass::getName).sorted().toList());
		UMLClass socket = classNamed(model, "geo.shapes.Socket");
		assertEquals(List.of("depth"), socket.getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals(List.of("id"), socket.getAttributes().stream().map(UMLAttribute::getName).toList());
		assertEquals(1, socket.getAnnotations().size());
		assertNotNull(socket.getJavadoc());
		assertEquals(6, socket.getLocationInfo().getStartLine());
		UMLClass module = classNamed(model, "geo.shapes.__module__");
		assertEquals(List.of("CURRENT"), module.getAttributes().stream().map(UMLAttribute::getName).toList());
		assertEquals(List.of("std.fmt.Display"), module.getImportedTypes().stream().map(UMLImport::getName).toList());
		assertEquals(List.of("Rename Method\tpublic depth() : u32 renamed to public size() : u32 in class geo.shapes.Socket"),
				refactorings(Map.of(FILE, before), Map.of(FILE, before.replace("depth", "size"))));
		//a wrapped item is the same item without the call
		assertEquals(List.of(), refactorings(Map.of(FILE, before), Map.of(FILE, before.replace("cfg_net! {", "cfg_net_unix! {"))));
	}

	//a function moved from the impl of a type to the impl of another type, which is declared before the change too, is not a rename of the type
	@Test
	public void implOfAnExistingTypeIsNotARenamedType() throws Exception {
		String types = """
				pub struct Shared { len: u32 }
				pub struct Queue { shared: Shared }
				impl Queue { pub fn size(&self) -> u32 { 1 } }
				""";
		String push = """
				use crate::queue::{Queue, Shared};
				impl Shared {
				    pub fn push(&self, count: u32) { store(self.len + count); }
				}
				""";
		String trace = """
				use crate::queue::{Queue, Shared};
				pub fn trace(queue: &Shared, name: u32) { log(queue, name); }
				""";
		Map<String, String> before = Map.of("src/queue.rs", types, "src/push.rs", push, "src/trace.rs", trace);
		Map<String, String> after = Map.of("src/queue.rs", types.replace("{ 1 }", "{ 2 }"), "src/push.rs", push.replace("impl Shared", "impl Queue"),
				"src/trace.rs", trace.replace("&Shared", "&Queue"));
		//the result does not depend on the order of the files
		List<List<String>> orders = List.of(List.of("src/queue.rs", "src/push.rs", "src/trace.rs"), List.of("src/queue.rs", "src/trace.rs", "src/push.rs"),
				List.of("src/push.rs", "src/queue.rs", "src/trace.rs"), List.of("src/push.rs", "src/trace.rs", "src/queue.rs"),
				List.of("src/trace.rs", "src/queue.rs", "src/push.rs"), List.of("src/trace.rs", "src/push.rs", "src/queue.rs"));
		for(List<String> orderBefore : orders) {
			for(List<String> orderAfter : orders) {
				List<String> refactorings = refactorings(inOrder(before, orderBefore), inOrder(after, orderAfter));
				assertTrue(refactorings.stream().noneMatch(refactoring -> refactoring.startsWith("Rename Class") || refactoring.startsWith("Move Class")), refactorings.toString());
				assertTrue(refactorings.stream().anyMatch(refactoring -> refactoring.startsWith("Move Method")), refactorings.toString());
			}
		}
	}

	private static Map<String, String> inOrder(Map<String, String> files, List<String> order) {
		Map<String, String> ordered = new LinkedHashMap<>();
		for(String file : order) {
			ordered.put(file, files.get(file));
		}
		return ordered;
	}

	//the variants of a function, type or module under different conditions are paired by their conditions, and not by their order (D9): those of #[cfg], also of an
	//impl, and those of macro calls such as cfg_rt! { … }; a function without a condition is paired with the variant having its body
	@Test
	public void cfgVariantsArePairedByTheirConditions() throws Exception {
		String unix = "#[cfg(unix)]\nfn open(p: u32) -> u32 {\n    let fd = create(p);\n    check(fd)\n}\n";
		String windows = "#[cfg(windows)]\nfn open(p: u32) -> u32 {\n    let handle = make(p);\n    verify(handle)\n}\n";
		String macos = "#[cfg(target_os = \"macos\")]\nfn open(p: u32) -> u32 {\n    port(p)\n}\n";
		assertEquals(List.of("open 2->11", "open 7->6", "added 2"), pairs(unix + windows, macos + windows + unix));
		assertEquals(List.of("open 2->7", "added 2"), pairs(unix.replace("#[cfg(unix)]", "#[inline]"), windows + unix));
		String unixImpl = "#[cfg(unix)]\nimpl File {\n    fn id(&self) -> u32 { self.fd }\n}\n";
		String windowsImpl = "#[cfg(windows)]\nimpl File {\n    fn id(&self) -> u32 { self.raw }\n}\n";
		assertEquals(List.of("id 4->8", "id 8->4"), pairs("struct File;\n" + unixImpl + windowsImpl, "struct File;\n" + windowsImpl + unixImpl));
		String unixModule = "#[cfg(unix)]\nmod imp {\n    fn size() -> u32 { 10 }\n}\n";
		String windowsModule = "#[cfg(windows)]\nmod imp {\n    fn size() -> u32 { 20 }\n}\n";
		assertEquals(List.of("size 3->7", "size 7->3"), pairs(unixModule + windowsModule, windowsModule + unixModule));
		String with = "cfg_rt! {\n    fn get(p: u32) -> u32 { load(p) }\n}\n";
		String without = "cfg_not_rt! {\n    fn get(p: u32) -> u32 { panic(p) }\n}\n";
		assertEquals(List.of("get 2->5", "get 5->2"), pairs(with + without, without + with));
		//the functions nested in a body too, i.e., the one of unix is not paired with the one of windows, whose body is closer to it
		String nested = "fn hidden(p: u32) -> bool {\n    #[cfg(unix)]\n    fn imp(p: u32) -> bool {\n        if named(p) { first(p) } else { false }\n    }\n" +
				"    #[cfg(windows)]\n    fn imp(p: u32) -> bool {\n        if load(p) { return true; }\n        if named(p) { text(p) } else { false }\n    }\n    imp(p)\n}\n";
		String nestedAfter = "fn hidden(p: u32) -> bool {\n    #[cfg(not(windows))]\n    fn imp(p: u32) -> bool {\n        only(p)\n    }\n" +
				"    #[cfg(windows)]\n    fn imp(p: u32) -> bool {\n        if load(p) { return true; }\n        only(p)\n    }\n    imp(p)\n}\n";
		assertEquals(List.of("hidden 1->1", "imp 3->3", "imp 7->7"), pairs(nested, nestedAfter));
		//a function with only an expression is paired with one with statements too, i.e., the one of unix with the one of not(windows)
		String withStatements = nested.replace("        if named(p) { first(p) } else { false }\n", "        let named = named(p);\n        first(named)\n");
		assertEquals(List.of("hidden 1->1", "imp 3->3", "imp 8->7"), pairs(withStatements, nestedAfter));
		String types = "#[cfg(unix)]\nstruct Handle { fd: i32 }\n#[cfg(windows)]\nstruct Handle { raw: usize }\n#[cfg(unix)]\nimpl Handle { fn close(&self) {} }\n";
		List<UMLClass> variants = model(Map.of(FILE, types)).getClassList().stream().filter(umlClass -> umlClass.getName().endsWith("Handle")).toList();
		assertEquals(List.of("#[cfg(unix)]", "#[cfg(windows)]"), variants.stream().map(UMLClass::getPreprocessorBranch).toList());
		assertEquals(List.of(1, 0), variants.stream().map(umlClass -> umlClass.getOperations().size()).toList());
		assertEquals(null, classNamed(model(Map.of(FILE, unix)), "geo.shapes.__module__").getOperations().get(0).getPreprocessorBranch());
	}

	//the #[cfg] of the statements, blocks, match arms and arguments in a body are the preprocessor statements of the class, and not in the text of the statements,
	//so that a changed condition does not change the statement (D9); those of the items declared in the body are annotations
	@Test
	public void cfgOfStatementsAreDirectives() throws Exception {
		String source = """
				fn run(p: u32) {
				    #[cfg(unix)]
				    let size = 10;
				    #[cfg(unix)]
				    log(p, size);
				    #[cfg(windows)]
				    {
				        close(size);
				    }
				    match p {
				        #[cfg(any(unix, loom))]
				        1 => one(),
				        _ => call(p, #[cfg(loom)] size),
				    }
				    with_settings!({ a => b }, {
				        #[cfg(not(unix))]
				        inner(p);
				    });
				    #[cfg(test)]
				    fn helper() {}
				}
				""";
		UMLClass module = classNamed(model(Map.of(FILE, source)), "geo.shapes.__module__");
		assertEquals(List.of("2 unix", "4 unix", "6 windows", "11 any(unix, loom)", "13 loom", "16 not(unix)"), module.getPreprocessorStatements().stream()
				.map(statement -> statement.getLocationInfo().getStartLine() + " " + statement.getValue().get()).toList());
		String after = source.replace("#[cfg(unix)]\n    log", "#[cfg(windows)]\n    log");
		UMLClassDiff classDiff = model(Map.of(FILE, source)).diff(model(Map.of(FILE, after))).getCommonClassDiffList().get(0);
		UMLPreprocessorStatementListDiff directives = classDiff.getPreprocessorStatementListDiff().get();
		assertEquals(List.of("#[cfg] unix -> #[cfg] windows"), directives.getChangedStatements().stream().map(pair -> pair.getLeft() + " -> " + pair.getRight()).toList());
		assertEquals(List.of(5, 0, 0), List.of(directives.getCommonStatements().size(), directives.getAddedStatements().size(), directives.getRemovedStatements().size()));
		AbstractCodeMapping log = classDiff.getOperationBodyMapperList().get(0).getMappings().stream().filter(mapping -> mapping.getFragment1().getString().startsWith("log")).findFirst().get();
		assertEquals(List.of("log(p, size);\n", "log(p, size);\n"), List.of(log.getFragment1().getString(), log.getFragment2().getString()));
		assertEquals(List.of(5, 5), List.of(log.getFragment1().getLocationInfo().getStartLine(), log.getFragment2().getLocationInfo().getStartLine()));
	}

	//the arms of cfg_select!, also as the value of a let, are the entries of a when statement with their configurations as conditions (D9), while those in an argument
	//are in the text of its statement, as a match
	@Test
	public void armsOfCfgSelectAreWhenEntries() throws Exception {
		String source = """
				fn run(p: u32) -> u32 {
				    let size = cfg_select! {
				        all(unix, feature = "full") => 10,
				        _ => 20,
				    };
				    check(cfg_select! { unix => 1, _ => 2 });
				    std::cfg_select! {
				        feature = "full" => {
				            log(p);
				            size
				        }
				        windows => p,
				    }
				}
				""";
		OperationBody body = classNamed(model(Map.of(FILE, source)), "geo.shapes.__module__").getOperations().get(0).getBody();
		List<String> composites = body.getCompositeStatement().getInnerNodes().stream().map(CompositeStatementObject::getString).toList();
		assertTrue(composites.containsAll(List.of("when(cfg_select)", "(all(unix, feature = \"full\"); 10)", "(_; 20)", "when(std::cfg_select)", "(feature = \"full\")", "(windows; p)")),
				composites.toString());
		assertEquals(2, composites.stream().filter(composite -> composite.startsWith("when")).count());
		List<String> leaves = body.getCompositeStatement().getLeaves().stream().map(leaf -> leaf.getString().trim()).toList();
		assertTrue(leaves.containsAll(List.of("check(cfg_select! { unix => 1, _ => 2 });", "log(p);")), leaves.toString());
	}

	//the paired functions with their lines, and the lines of the added ones
	private static List<String> pairs(String before, String after) throws Exception {
		List<String> pairs = new ArrayList<>();
		List<String> added = new ArrayList<>();
		for(UMLClassDiff classDiff : model(Map.of(FILE, before)).diff(model(Map.of(FILE, after))).getCommonClassDiffList()) {
			classDiff.getOperationBodyMapperList().forEach(mapper -> pairs.add(mapper.getOperation1().getName() + " " +
					mapper.getOperation1().getLocationInfo().getStartLine() + "->" + mapper.getOperation2().getLocationInfo().getStartLine()));
			classDiff.getAddedOperations().forEach(operation -> added.add("added " + operation.getLocationInfo().getStartLine()));
		}
		Collections.sort(pairs);
		pairs.addAll(added);
		return pairs;
	}

	//the arms of tokio::select! and crossbeam_channel::select! are the entries of a when statement, as those of a match, also when the call is the value of a let
	@Test
	public void armsOfSelectAreWhenEntries() throws Exception {
		String source = """
				async fn run(queue: Queue, jobs: Jobs) {
				    tokio::select! {
				        biased;
				        Some(event) = queue.next(), if jobs.ready() => {
				            handle(event).await;
				        }
				        _ = sleep(10) => {}
				        else => stop(),
				    }
				    let count = crossbeam_channel::select! {
				        recv(queue) -> message => message.len(),
				        default(5) => 0,
				    };
				    record! {
				        level = "full" => { log(count); }
				        _ => {}
				    }
				}
				""";
		UMLOperation run = classNamed(model(Map.of(FILE, source)), "geo.shapes.__module__").getOperations().get(0);
		List<String> composites = run.getBody().getCompositeStatement().getInnerNodes().stream().map(CompositeStatementObject::getString).toList();
		assertTrue(composites.containsAll(List.of("when(tokio::select)", "(Some(event); queue.next(); jobs.ready())", "(_; sleep(10))", "(stop())",
				"when(crossbeam_channel::select)", "(recv(queue); message; message.len())", "(default(5); 0)")), composites.toString());
		assertEquals(2, composites.stream().filter(composite -> composite.startsWith("when")).count());
		LocationInfo arm = run.getBody().getCompositeStatement().getInnerNodes().stream().filter(composite -> composite.getString().startsWith("(Some(event)")).findFirst().get().getLocationInfo();
		assertEquals(List.of(4, 9, 6), List.of(arm.getStartLine(), arm.getStartColumn(), arm.getEndLine()));
		assertEquals(List.of("Rename Variable\tevent : Inferred to signal : Inferred in method private run(queue Queue, jobs Jobs) from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, source), Map.of(FILE, source.replace("event", "signal"))));
	}

	//a macro call with a name and a closure outside a body is a function with that name, i.e., the tests of ripgrep
	@Test
	public void nameAndClosureOfMacroCallAreAFunction() throws Exception {
		String source = """
				use crate::util::{Dir, TestCommand};

				// See: https://example.com/16
				#[cfg(unix)]
				rgtest!(r16, |dir: Dir, mut cmd: TestCommand| {
				    dir.create_dir("ghi");
				    cmd.arg("xyz").assert_err();
				});

				rgtest!(empty, |dir: Dir| {});
				other!(name, value);
				""";
		UMLClass module = classNamed(model(Map.of(FILE, source)), "geo.shapes.__module__");
		assertEquals(List.of("private r16(dir Dir, cmd TestCommand)", "private empty(dir Dir)"), module.getOperations().stream().map(UMLOperation::toString).toList());
		UMLOperation r16 = module.getOperations().get(0);
		assertEquals(1, r16.getAnnotations().size());
		assertEquals(8, r16.getLocationInfo().getEndLine());
		assertEquals(List.of("dir.create_dir(\"ghi\");\n", "cmd.arg(\"xyz\").assert_err();\n"),
				r16.getBody().getCompositeStatement().getStatements().stream().map(statement -> statement.getString()).toList());
		assertEquals(List.of("Rename Method\tprivate r16(dir Dir, cmd TestCommand) renamed to private ignored_directory(dir Dir, cmd TestCommand) in class geo.shapes.__module__"),
				refactorings(Map.of(FILE, source), Map.of(FILE, source.replace("r16", "ignored_directory"))));
	}

	//the variable that an argument is a reference to is the variable renamed to the parameter, i.e., dequeued -> dst with the argument &mut dequeued
	@Test
	public void referencedArgumentIsTheVariable() throws Exception {
		String loop = """
				        let lock = self.queue.lock();
				        while let Some(task) = self.queue.pop(lock) {
				            dequeued.push(task);
				        }
				""";
		String source = """
				impl Tasks {
				    fn trace(&self, local: &Local) -> Vec<Task> {
				        let mut dequeued = Vec::new();
				        while local.has() {
				            dequeued.push(local.next());
				        }
				%s        owned(dequeued)
				    }
				%s}
				""";
		for(String reference : List.of("", "&", "&mut ")) {
			String drain = "    fn drain(&self, dst: " + reference + "Vec<Task>) {\n" + loop.replace("dequeued", "dst") + "    }\n";
			List<String> refactorings = refactorings(Map.of(FILE, source.formatted(loop, "")),
					Map.of(FILE, source.formatted("        self.drain(" + reference + "dequeued);\n", drain)));
			assertTrue(refactorings.stream().anyMatch(refactoring -> refactoring.startsWith("Parameterize Variable\tdequeued : Inferred to dst : ")), refactorings.toString());
		}
	}

	//a body that becomes only its tail expression, i.e., { let doubled = x * 2; doubled } -> { x * 2 }
	@Test
	public void variableOfTheTailIsInlined() throws Exception {
		String before = """
				fn double(x: u32) -> u32 {
				    let doubled = x * 2;
				    doubled
				}
				""";
		String after = """
				fn double(x: u32) -> u32 {
				    x * 2
				}
				""";
		assertEquals(List.of("Inline Variable\tdoubled : Inferred in method private double(x u32) : u32 from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, before), Map.of(FILE, after)));
		assertEquals(List.of("Extract Variable\tdoubled : Inferred in method private double(x u32) : u32 from class geo.shapes.__module__"),
				refactorings(Map.of(FILE, after), Map.of(FILE, before)));
		//the value of a variable that is changed is not its initializer
		String changed = """
				fn values(x: &mut File) -> Vec<u8> {
				    let mut buffer = Vec::new();
				    x.read_to_end(&mut buffer);
				    buffer
				}
				""";
		String empty = """
				fn values(x: &mut File) -> Vec<u8> {
				    Vec::new()
				}
				""";
		assertEquals(List.of(), refactorings(Map.of(FILE, changed), Map.of(FILE, empty)));
	}

	//the arguments of an attribute are its value when it has one, its pairs when all have a name, and otherwise a list
	@Test
	public void attributeArguments() throws Exception {
		String before = """
				#[derive(Debug, Clone)]
				#[serde(rename_all = "kebab-case", default)]
				#[serde(rename = "a", skip_serializing_if = "Option::is_none")]
				#[serde(type = "b")]
				struct Shape;

				#[cfg(any(unix, windows))]
				#[cfg_attr(unix, derive(Hash), allow(dead_code))]
				#[doc = "text"]
				#[unsafe(export_name = "q")]
				#[test]
				#[case(1, "a")]
				#[case(2, "b")]
				fn f() {}
				""";
		UMLModel model = new UMLModelASTReader(Map.of(FILE, before), Set.of(), false).getUmlModel();
		List<String> annotations = new ArrayList<>();
		for(UMLClass umlClass : model.getClassList()) {
			umlClass.getAnnotations().forEach(annotation -> annotations.add(annotation.toString()));
			umlClass.getOperations().forEach(operation -> operation.getAnnotations().forEach(annotation -> annotations.add(annotation.toString())));
		}
		assertEquals(Set.of("@derive(Debug, Clone)", "@serde(rename_all = \"kebab-case\", default)", "@serde(rename = \"a\", skip_serializing_if = \"Option::is_none\")", "@serde((type = \"b\"))",
				"@cfg(any(unix, windows))", "@cfg_attr(unix, derive(Hash), allow(dead_code))", "@doc(\"text\")", "@export_name(\"q\")", "@test", "@case(1, \"a\")", "@case(2, \"b\")"), Set.copyOf(annotations));
		assertEquals(11, annotations.size());
		//the first case is removed, and the second one is not paired with it
		String after = before.replace("Debug, Clone", "Debug, Clone, Copy").replace("#[case(1, \"a\")]\n", "").replace("any(unix, windows)", "unix");
		assertEquals(Set.of("Modify Class Annotation\t@derive(Debug, Clone) to @derive(Debug, Clone, Copy) in class geo.shapes.Shape",
				"Modify Method Annotation\t@cfg(any(unix, windows)) to @cfg(unix) in method private f() from class geo.shapes.__module__",
				"Remove Method Annotation\t@case(1, \"a\") in method private f() from class geo.shapes.__module__"),
				Set.copyOf(refactorings(Map.of(FILE, before), Map.of(FILE, after))));
	}

	//every type inside a type has its own location, and the operators applied on a type are in its list of operators
	@Test
	public void typesAreBuiltFromTheirNodes() throws Exception {
		Map<String, String> types = new LinkedHashMap<>();
		types.put("&'a mut [Vec<u8>]", "LeafType[u8] operators [&'a mut , []]");
		types.put("&[Option<&str>; 4]", "LeafType[&str] operators [&, [; 4]]");
		types.put("*const u8", "LeafType[] operators [*const ]");
		types.put("(Arc<Self>, Map<K, V>)", "ListCompositeType[Arc<Self>, Map<K, V>] operators []");
		types.put("()", "LeafType[] operators []");
		types.put("&impl Fn(Vec<u8>) -> bool", "FunctionType[Vec<u8>, bool] operators [&, impl ]");
		types.put("unsafe extern \"C\" fn(x: u8, ...)", "FunctionType[x: u8, ...] operators []");
		types.put("&(dyn Error + 'a)", "ListCompositeType[Error, 'a] operators [&, dyn ]");
		types.put("impl Iterator<Item = &'a str>", "LeafType[Item = &'a str] operators [impl ]");
		types.put("Vec<T>::Item", "CompositeType[Vec<T>, Item] operators []");
		types.put("<T as Iterator>::Item", "LeafType[] operators []");
		types.put("dyn for<'a> Visitor<'a>", "LeafType['a] operators [dyn , for<'a> ]");
		types.put("Buffer<{ N + 1 }>", "LeafType[{ N + 1 }] operators []");
		for(String text : types.keySet()) {
			String source = "fn f(p: " + text + ") {}\n";
			UMLType type = new UMLModelASTReader(Map.of(FILE, source), Set.of(), false).getUmlModel().getClassList().get(0).getOperations().get(0).getParametersWithoutReturnType().get(0).getType();
			assertEquals(text.replace("::", "."), type.toString());
			assertEquals(types.get(text), type.getClass().getSimpleName() + type.components() + " operators " + type.getOperators().stream().map(TypeOperator::text).toList());
			assertLocations(type, source);
		}
	}

	//the doc comments belong to the item after them, and a // comment before a blank line to the module, with both line endings
	@Test
	public void commentsOfDeclarations() throws Exception {
		String source = """
				/// Doc of a.
				/// More doc.

				fn a() {}

				// before b
				fn b() {}

				// before a blank line

				fn c() {}

				struct S {
				    size: usize, // bytes
				}
				""";
		for(String code : List.of(source, source.replace("\n", "\r\n"))) {
			Map<String, List<String>> comments = new LinkedHashMap<>();
			for(UMLClass umlClass : new UMLModelASTReader(Map.of(FILE, code), Set.of(), false).getUmlModel().getClassList()) {
				comments.put(umlClass.getNonQualifiedName(), commentTexts(umlClass.getComments()));
				umlClass.getOperations().forEach(operation -> comments.put(operation.getName(), commentTexts(operation.getComments())));
				umlClass.getAttributes().forEach(attribute -> comments.put(attribute.getName(), commentTexts(attribute.getComments())));
			}
			assertEquals(Map.of("__module__", List.of("before a blank line"), "a", List.of("Doc of a.", "More doc."), "b", List.of("before b"), "c", List.of(),
					"S", List.of(), "size", List.of("bytes")), comments);
		}
	}

	//the parts of a module that are not declarations are preprocessor statements, as for C/C++, and each name of a use has its own location
	@Test
	public void directivesAndImportsOfModules() throws Exception {
		String source = """
				#[cfg(unix)]
				mod unix;
				pub mod walk;
				#[cfg(windows)]
				use std::{io, path::{Path, PathBuf as Buf}};
				macro_rules! ready { ($e:expr) => { $e } }

				fn f(x: Option<u8>) -> u8 {
				    match x {
				        #[cfg(unix)]
				        Some(n) => n,
				        _ => 0,
				    }
				}
				""";
		UMLClass module = new UMLModelASTReader(Map.of(FILE, source), Set.of(), false).getUmlModel().getClassList().get(0);
		String prefix = module.getPackageName();
		assertEquals(List.of("#[cfg] unix", "#include " + prefix + ".unix", "#include " + prefix + ".walk", "#[cfg] windows", "#define ready {($e: expr) = >{$e}}", "#[cfg] unix"),
				module.getPreprocessorStatements().stream().map(UMLPreprocessorStatement::toString).toList());
		assertEquals(List.of("io", "Path", "PathBuf as Buf"), module.getImportedTypes().stream().map(imported -> text(source, imported.getLocationInfo())).toList());
		assertEquals("#[cfg(unix)]\n        Some(n) => n,", text(source, module.getOperations().get(0).getBody().getCompositeStatement().getInnerNodes().stream()
				.filter(statement -> statement.getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.WHEN_ENTRY).findFirst().orElseThrow().getLocationInfo()));
	}

	//the variables destructured from the initializer of a variable, which were used as its members, split it, also when the call is renamed
	@Test
	public void variableReplacedWithDestructuredMembers() throws Exception {
		String before = """
				fn handle(stream: &mut Stream, token: &str) -> bool {
				    let envelope = read_frame(stream);
				    if envelope.id != token {
				        return false;
				    }
				    dispatch(envelope.request)
				}
				""";
		String after = """
				fn handle(stream: &mut Stream, token: &str) -> bool {
				    let (id, request) = read_envelope(stream);
				    if id != token {
				        return false;
				    }
				    dispatch(request)
				}
				""";
		assertEquals(List.of("Split Variable\tenvelope : Inferred to [id : Inferred, request : Inferred] in method private handle(stream &mut Stream, token &str) : bool from class geo.shapes.__module__"), refactorings(Map.of(FILE, before), Map.of(FILE, after)));
		assertEquals(List.of("Merge Variable\t[id : Inferred, request : Inferred] to envelope : Inferred in method private handle(stream &mut Stream, token &str) : bool from class geo.shapes.__module__"), refactorings(Map.of(FILE, after), Map.of(FILE, before)));
		//id is not a member of the variable
		assertEquals(List.of(), refactorings(Map.of(FILE, before.replace("envelope.id", "envelope.token")), Map.of(FILE, after)));
		//the renamed call has another argument
		assertEquals(List.of(), refactorings(Map.of(FILE, before), Map.of(FILE, after.replace("read_envelope(stream)", "read_envelope(token)"))));
	}

	//the type parameter of a removed parameter is removed with it, so the methods are moved, and the callers are not extracted
	@Test
	public void methodMovedWithoutParameterOfGenericType() throws Exception {
		String before = """
				pub struct Shared {
				    len: usize,
				}

				pub struct Inject {
				    shared: Shared,
				}

				impl Shared {
				    pub fn push_batch<L, I>(&self, shared: L, iter: I)
				    where
				        L: Lock,
				        I: Iterator<Item = u32>,
				    {
				        let first = match iter.next() {
				            Some(first) => first,
				            None => return,
				        };
				        let mut counter = 1;
				        iter.for_each(|next| {
				            link(first, next);
				            counter += 1;
				        });
				        self.push_batch_inner(shared, first, counter);
				    }
				}
				""";
		String after = """
				pub struct Shared {
				    len: usize,
				}

				pub struct Inject {
				    shared: Shared,
				}

				impl Inject {
				    pub fn push_batch<I>(&self, iter: I)
				    where
				        I: Iterator<Item = u32>,
				    {
				        let first = match iter.next() {
				            Some(first) => first,
				            None => return,
				        };
				        let mut counter = 1;
				        iter.for_each(|next| {
				            link(first, next);
				            counter += 1;
				        });
				        self.push_batch_inner(first, counter);
				    }
				}
				""";
		String move = "Move Method\tpublic push_batch(shared L, iter I) from class geo.shapes.Shared to public push_batch(iter I) from class geo.shapes.Inject";
		List<String> refactorings = refactorings(Map.of(FILE, before), Map.of(FILE, after));
		assertTrue(refactorings.contains(move), refactorings.toString());
		//a type parameter of a common parameter still has to be equal
		refactorings = refactorings(Map.of(FILE, before), Map.of(FILE, after.replace("Item = u32", "Item = u64")));
		assertTrue(refactorings.stream().noneMatch(refactoring -> refactoring.startsWith("Move Method")), refactorings.toString());
	}

	//the variable of a declaration replaced with the variables destructured from the same call is not renamed to one of them, also when the arguments are extracted
	@Test
	public void variableReplacedWithDestructuredVariables() throws Exception {
		String before = """
				fn build(item: &Value, cfg: &Cfg) -> Cell {
				    if is_limit_reached(cfg) {
				        let value = to_clean_string(item, cfg.opts.config);
				        return styled(wrap(value, cfg));
				    }
				    expand(item)
				}
				""";
		String after = """
				fn build(item: &Value, cfg: &Cfg) -> Cell {
				    let config = cfg.opts.config;
				    if is_limit_reached(cfg) {
				        let (text, style) = to_clean_string(item, config);
				        return Cell::Text(text, style);
				    }
				    expand(item)
				}
				""";
		String method = " in method private build(item &Value, cfg &Cfg) : Cell from class geo.shapes.__module__";
		assertEquals(List.of("Extract Variable\tconfig : Inferred" + method), refactorings(Map.of(FILE, before), Map.of(FILE, after)));
		assertEquals(List.of("Inline Variable\tconfig : Inferred" + method), refactorings(Map.of(FILE, after), Map.of(FILE, before)));
		//another call
		assertEquals(List.of(), refactorings(Map.of(FILE, before), Map.of(FILE, after.replace("to_clean_string", "split_style"))));
	}

	//the conditions of the old code are not extracted to a variable whose value is a match having the same conditions in its arms
	@Test
	public void conditionsAreNotExtractedToTheValueOfAMatch() throws Exception {
		String before = """
				fn build(value: &Value, cfg: &Cfg) -> Cell {
				    match value {
				        Value::List(vals) => {
				            if cfg.flatten && is_simple_list(vals) {
				                let text = list_to_string(vals);
				                return Cell::Text(text);
				            }
				            expand_list(vals)
				        }
				        _ => Cell::Empty,
				    }
				}
				""";
		String after = """
				fn build(value: &Value, cfg: &Cfg, kind: Kind) -> Cell {
				    let layout = match value {
				        Value::List(vals) => {
				            if kind == Kind::Item && cfg.flatten && is_simple_list(vals) {
				                let text = list_to_string(vals);
				                return Cell::Text(text);
				            }
				            list_layout(vals)
				        }
				        _ => None,
				    };
				    draw(layout)
				}
				""";
		List<String> refactorings = refactorings(Map.of(FILE, before), Map.of(FILE, after));
		assertTrue(refactorings.stream().noneMatch(refactoring -> refactoring.startsWith("Extract Variable")), refactorings.toString());
	}

	private static final String BRANCHES = """
			fn flat(out: &mut Map, kept: &Set, row: Row, column: &str) -> Table {
			    for (col, val) in row.into_iter() {
			        if out.contains_key(&col) || kept.contains(&col) {
			            out.insert(format!("{column}_{col}"), val);
			        } else {
			            out.insert(col, val);
			        }
			    }
			    finish(out)
			}
			""";

	private static String nameOfBranches(String use) {
		return """
				fn flat(out: &mut Map, kept: &Set, row: Row, column: &str) -> Table {
				    for (col, val) in row.into_iter() {
				        let name = if out.contains_key(&col) || kept.contains(&col) {
				            format!("{column}_{col}")
				        } else {
				            col
				        };
				        %s
				    }
				    finish(out)
				}
				""".formatted(use);
	}

	//the arguments of the calls of two branches are the values of the variable used by a single call, which is a statement or the value checked by a condition
	@Test
	public void valuesOfBranchesAreExtractedToVariable() throws Exception {
		List<String> expected = List.of("Extract Variable\tname : Inferred in method private flat(out &mut Map, kept &Set, row Row, column &str) : Table from class geo.shapes.__module__");
		assertEquals(expected, refactorings(Map.of(FILE, BRANCHES), Map.of(FILE, nameOfBranches("out.insert(name, val);"))));
		assertEquals(expected, refactorings(Map.of(FILE, BRANCHES), Map.of(FILE, nameOfBranches("out.insert(name.clone(), val);"))));
		assertEquals(expected, refactorings(Map.of(FILE, BRANCHES), Map.of(FILE, nameOfBranches("if let Some(previous) = out.insert(name.clone(), val) { return twice(name, previous); }"))));
		//the variable is not used
		assertEquals(List.of(), refactorings(Map.of(FILE, BRANCHES), Map.of(FILE, nameOfBranches("out.clear();"))));
	}

	//the closure uses its own parameter, and not the variable with the same name declared before the closure (uv 536f217c)
	@Test
	public void variableShadowedByClosureParameterIsNotInlined() throws Exception {
		String source = """
				impl Guard {
				    fn restrict(&mut self, i: NodeId, f: &F) -> NodeId {
				        let node = self.shared.node(i);
				        self.visit(node.var);
				        node.children.map(i, |node| self.restrict(node, f))
				    }
				}
				""";
		String changed = source.replace("self.restrict(node, f)", "self.restrict_cached(i, f, None)").replace("        let node = self.shared.node(i);\n        self.visit(node.var);\n", "").replace("node.children", "children");
		assertTrue(refactorings(Map.of(FILE, source), Map.of(FILE, changed)).stream().noneMatch(r -> r.startsWith("Inline Variable")));
	}

	//the variable is declared in the extracted method, whose call replaced the statement using the variable (alacritty 2f097dac)
	@Test
	public void variableDeclaredInExtractedMethodIsNotInlined() throws Exception {
		String options = """
				struct Options { items: Vec<Item> }
				impl Options {
				    fn len(&self) -> usize { self.items.len() }
				%s}
				""";
		String source = """
				struct Window { config: Rc<Config>, count: u32, options: Options }
				impl Window {
				    fn update(&mut self) {
				        self.count = 1;
				%s        self.done();
				    }
				}
				""";
		String before = source.formatted("""
				        log("start");
				        let mut config = (*self.config).clone();
				        config.apply(1);
				        config.check(2);
				        self.config = Rc::new(config);
				""".indent(8)) + options.formatted("");
		String after = source.formatted("""
				        self.config = self.options.override_with(self.config.clone());
				""".indent(8)) + options.formatted("""
				    fn override_with(&mut self, config: Rc<Config>) -> Rc<Config> {
				        log("start");
				        let mut config = (*config).clone();
				        config.apply(1);
				        config.check(2);
				        Rc::new(config)
				    }
				""".indent(4));
		List<String> refactorings = refactorings(Map.of(FILE, before), Map.of(FILE, after));
		assertTrue(refactorings.stream().anyMatch(r -> r.startsWith("Extract And Move Method")));
		assertTrue(refactorings.stream().noneMatch(r -> r.startsWith("Inline Variable")));
	}

	//the variable is initialized with a conditional value, and its previous value moved into a closure (nushell 356e7bc0)
	@Test
	public void variableWithNewValueIsNotInlined() throws Exception {
		String source = """
				fn run(command: Command, job: Option<Job>) -> Result<Child, Error> {
				%s    let mut child = child.map_err(|err| Error::new(err))?;
				    child.start();
				    Ok(child)
				}
				""";
		String before = source.formatted("""
				    let child = Foreground::spawn(command, true);
				""".indent(4));
		String after = source.formatted("""
				    let spawn = || {
				        log("spawning");
				        Foreground::spawn(command, true)
				    };
				    let child = if let Some(job) = job { job.try_spawn(spawn) } else { spawn().map(Some) };
				""".indent(4));
		List<String> refactorings = refactorings(Map.of(FILE, before), Map.of(FILE, after));
		assertTrue(refactorings.stream().noneMatch(r -> r.startsWith("Inline Variable\tchild")));
	}

	//the variable was declared with a tuple pattern, and its new value was assigned to another variable (pydantic 4c65dbda)
	@Test
	public void variableDeclaredWithTuplePatternIsNotExtracted() throws Exception {
		String source = """
				fn validate(&self, py: Python, state: State) -> Output {
				%s    self.finish(state)
				}
				""";
		String before = source.formatted("""
				    let (model_dict, mut extra_dict) = self.fields(state);
				    if self.allow_extra {
				        extra_dict = Some(PyDict::new(py));
				    }
				    self.store(model_dict, extra_dict);
				""".indent(4));
		String after = source.formatted("""
				    let model_dict = PyDict::new(py);
				    self.collect(state, &model_dict);
				""".indent(4));
		List<String> refactorings = refactorings(Map.of(FILE, before), Map.of(FILE, after));
		assertTrue(refactorings.stream().noneMatch(r -> r.startsWith("Extract Variable\tmodel_dict")));
	}

	//the variable is returned in both versions, only its value and the wrapping of the returned value changed (uv fcfdb197)
	@Test
	public void returnedVariableWithNewValueIsNotExtracted() throws Exception {
		String before = """
				fn convert(value: &DirectUrl) -> Result<Url, Error> {
				    let mut url = Url::parse(value)?;
				    url.set_fragment(None);
				    Ok(url)
				}
				""";
		String after = """
				fn convert(value: &DirectUrl) -> Url {
				    let mut url = value.as_url().clone();
				    url.set_fragment(None);
				    url
				}
				""";
		List<String> refactorings = refactorings(Map.of(FILE, before), Map.of(FILE, after));
		assertTrue(refactorings.stream().noneMatch(r -> r.startsWith("Extract Variable\turl")));
	}

	//0. is a default value like 0, passing it to an unrelated call does not inline the variable (alacritty f8d9f5f6)
	@Test
	public void variableWithDefaultFloatValueIsNotInlined() throws Exception {
		String source = """
				fn draw(canvas: &mut Canvas, end: f32) {
				    canvas.clear();
				%s    canvas.finish();
				}
				""";
		String before = source.formatted("""
				    let from_x = 0.;
				    canvas.draw_line_grid(from_x, end);
				""".indent(4));
		String after = source.formatted("""
				    for point in points(end) {
				        canvas.draw_rect(0., point.y, point.x + 2., COLOR_FILL);
				    }
				""".indent(4));
		List<String> refactorings = refactorings(Map.of(FILE, before), Map.of(FILE, after));
		assertTrue(refactorings.stream().noneMatch(r -> r.startsWith("Inline Variable\tfrom_x")));
	}

	private static final String UNSAFE_CALL = """
			fn new(context: &Context) -> Result<Renderer, Error> {
			    let (version, renderer) = unsafe {
			        let renderer = CStr::from_ptr(gl::GetString(gl::RENDERER) as *mut _).to_string_lossy();
			        let version = CStr::from_ptr(gl::GetString(gl::VERSION) as *mut _).to_string_lossy();
			        (version, renderer)
			    };
			    info!("Running on {renderer} {version}");
			    Renderer::create(renderer)
			}
			""";

	private static String withExtractedMethod(String body) {
		return """
				fn gl_string(id: GLenum, description: &str) -> Result<Cow<'static, str>, Error> {
				    unsafe {
				%s    }
				}

				fn new(context: &Context) -> Result<Renderer, Error> {
				    let renderer = gl_string(gl::RENDERER, "renderer version")?;
				    let version = gl_string(gl::VERSION, "OpenGL version")?;
				    info!("Running on {renderer} {version}");
				    Renderer::create(renderer)
				}
				""".formatted(body.indent(8));
	}

	//the assigned value became the value of a match arm wrapped in Ok(), with its argument extracted to a variable (alacritty 1a047d44)
	@Test
	public void assignedValueIsExtractedToTheValueOfABlock() throws Exception {
		String extracted = withExtractedMethod("""
				let string_ptr = gl::GetString(id);
				match gl::GetError() {
				    gl::NO_ERROR if !string_ptr.is_null() => {
				        Ok(CStr::from_ptr(string_ptr as *const _).to_string_lossy())
				    },
				    error_id => Err(format!("OpenGL error {} requesting {}", error_id, description).into()),
				}
				""");
		List<String> refactorings = refactorings(Map.of(FILE, UNSAFE_CALL), Map.of(FILE, extracted));
		assertTrue(refactorings.stream().anyMatch(r -> r.startsWith("Extract Method\tprivate gl_string(")), refactorings.toString());
	}

	//the returned value wrapped in Ok() became the assigned value
	@Test
	public void wrappedValueIsInlinedToTheAssignedValue() throws Exception {
		String before = """
				fn read(path: &Path) -> Result<u32, Error> {
				    log(path);
				    Ok(parse(path, 5).max(3))
				}
				fn show_first(path: &Path) {
				    let first = read(path)?;
				    show(first);
				}
				""";
		String after = """
				fn show_first(path: &Path) {
				    log(path);
				    let first = parse(path, 5).max(3);
				    show(first);
				}
				""";
		List<String> mappings = model(Map.of(FILE, before)).diff(model(Map.of(FILE, after))).getRefactorings().stream()
				.filter(InlineOperationRefactoring.class::isInstance).map(InlineOperationRefactoring.class::cast)
				.flatMap(inline -> inline.getBodyMapper().getMappings().stream())
				.map(mapping -> mapping.getFragment1().getString().strip() + " -> " + mapping.getFragment2().getString().strip()).sorted().toList();
		assertEquals(List.of("Ok(parse(path, 5).max(3)) -> let first = parse(path, 5).max(3);", "log(path); -> log(path);"), mappings);
	}

	//only unsafe { is common in the two blocks
	@Test
	public void unsafeBlockWithoutMatchedStatementsIsNotExtracted() throws Exception {
		String added = withExtractedMethod("""
				lookup(id, description)
				""");
		List<String> refactorings = refactorings(Map.of(FILE, UNSAFE_CALL), Map.of(FILE, added));
		assertTrue(refactorings.stream().noneMatch(r -> r.startsWith("Extract Method")), refactorings.toString());
		refactorings = refactorings(Map.of(FILE, added), Map.of(FILE, UNSAFE_CALL));
		assertTrue(refactorings.stream().noneMatch(r -> r.startsWith("Inline Method")), refactorings.toString());
	}

	//a new match was added within the last arm of the match, and the statement of that arm moved to it (nushell f196eaf8)
	@Test
	public void matchIsNotMatchedWithNewMatchWithinItsArm() throws Exception {
		String before = """
				fn expand(item: &Value, cfg: &Config) -> Cell {
				    match &item {
				        Value::List { vals, .. } => {
				            let table = layout(vals, cfg);
				            Cell::table(table)
				        }
				        Value::Record { val, .. } => {
				            if val.is_empty() {
				                return Cell::empty();
				            }
				            match record_table(val, cfg) {
				                Ok(Some(table)) => {
				                    Cell::record(table)
				                }
				                _ => {
				                    Cell::error(val)
				                }
				            }
				        }
				        _ => {
				            let text = clean_text(item, cfg);
				            log(text);
				            Cell::plain(text)
				        }
				    }
				}
				""";
		String after = """
				fn expand(value: &Value, kind: CellKind, cfg: &Config) -> Cell {
				    match value {
				        Value::List { vals, .. } => {
				            let table = layout(vals, cfg);
				            Cell::table(table)
				        }
				        Value::Record { .. } => {
				            None
				        }
				        _ => {
				            return match kind {
				                CellKind::ListItem => {
				                    Ok(clean_text(value, cfg))
				                }
				                CellKind::RecordValue => {
				                    colored(value)
				                }
				            };
				        }
				    }
				}
				""";
		assertEquals(List.of("when(&item) -> when(value)"), compositeMappings(before, after).stream().filter(m -> m.startsWith("when(")).toList());
		assertEquals(List.of("when(value) -> when(&item)"), compositeMappings(after, before).stream().filter(m -> m.startsWith("when(")).toList());
	}

	private static List<String> renames(String before, String after) throws Exception {
		return refactorings(Map.of(FILE, before), Map.of(FILE, after)).stream().filter(r -> r.startsWith("Rename Variable\t") || r.startsWith("Rename Parameter\t"))
				.map(r -> r.substring(0, r.indexOf(" in method"))).toList();
	}

	//the matched if let still declares value, and pty is a new variable for a part of it (opencode 9b860751)
	@Test
	public void variableStillDeclaredByTheMatchedStatementIsNotRenamed() throws Exception {
		String before = """
				fn resize(info: &Lock, cols: u16, rows: u16) {
				    if let Ok(mut value) = info.write() {
				        value.cols = cols;
				        value.rows = rows;
				    }
				    notify(info);
				}
				""";
		String after = """
				fn resize(info: &Lock, cols: u16, rows: u16) {
				    if let Ok(mut value) = info.write()
				        && let Some(pty) = value.pty.as_mut()
				    {
				        pty.cols = cols;
				        pty.rows = rows;
				    }
				    notify(info);
				}
				""";
		assertEquals(List.of(), renames(before, after));
		assertEquals(List.of(), renames(after, before));
	}

	//the closure still declares value, and pty is the parameter of a new closure within it (opencode 9b860751)
	@Test
	public void parameterStillDeclaredByTheEnclosingClosureIsNotRenamed() throws Exception {
		String before = """
				fn resize(info: &Lock, cols: u16, rows: u16) -> bool {
				    let changed = info
				        .read()
				        .map(|value| value.cols != cols || value.rows != rows)
				        .unwrap_or(true);
				    changed
				}
				""";
		String after = """
				fn resize(info: &Lock, cols: u16, rows: u16) -> bool {
				    let changed = info
				        .read()
				        .map(|value| {
				            value
				                .pty
				                .as_ref()
				                .is_none_or(|pty| pty.cols != cols || pty.rows != rows)
				        })
				        .unwrap_or(true);
				    changed
				}
				""";
		assertEquals(List.of(), renames(before, after));
		assertEquals(List.of(), renames(after, before));
	}

	//the parameter of the enclosing closure took the old name of the parameter of the nested closure (bhima 989d21dc)
	@Test
	public void parameterIsRenamedWhenTheEnclosingClosureTakesItsName() throws Exception {
		String source = """
				fn execute(promises: Promises, deferred: Deferred) {
				    promises.or_else(|%1$s| {
				        rollback(%1$s.code);
				        delay().or_else(|%2$s| deferred.reject(%2$s));
				        deferred.reject(%1$s)
				    });
				}
				""";
		String before = source.formatted("error", "err");
		String after = source.formatted("err", "sql_error");
		assertEquals(List.of("Rename Parameter\terr : Inferred to sql_error : Inferred", "Rename Parameter\terror : Inferred to err : Inferred"), renames(before, after).stream().sorted().toList());
		assertEquals(List.of("Rename Parameter\terr : Inferred to error : Inferred", "Rename Parameter\tsql_error : Inferred to err : Inferred"), renames(after, before).stream().sorted().toList());
	}

	private static String text(String source, LocationInfo location) {
		return source.substring(location.getStartOffset(), location.getEndOffset());
	}

	private static List<String> commentTexts(List<UMLComment> comments) {
		return comments.stream().map(comment -> comment.getText().trim()).toList();
	}

	private static void assertLocations(UMLType type, String source) {
		assertEquals(type.toQualifiedString(), source.substring(type.getLocationInfo().getStartOffset(), type.getLocationInfo().getEndOffset()).replace("::", "."));
		for(UMLType component : type.components()) {
			assertLocations(component, source);
		}
	}
}
