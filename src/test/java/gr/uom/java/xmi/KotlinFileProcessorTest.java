package gr.uom.java.xmi;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;

public class KotlinFileProcessorTest {
	private static final String FILE = "src/geo/Shapes.kt";

	//a block body that becomes only its returned expression, i.e., { val doubled = x * 2; return doubled } -> = x * 2
	@Test
	public void returnedVariableIsInlined() throws Exception {
		String block = """
				package geo
				class Shapes {
				    fun double(x: Int): Int {
				        val doubled = x * 2
				        return doubled
				    }
				}
				""";
		String expression = """
				package geo
				class Shapes {
				    fun double(x: Int): Int = x * 2
				}
				""";
		assertEquals(List.of("Inline Variable\tdoubled : Inferred in method public double(x Int) : Int from class geo.Shapes"), refactorings(block, expression));
		assertEquals(List.of("Extract Variable\tdoubled : Inferred in method public double(x Int) : Int from class geo.Shapes"), refactorings(expression, block));
	}

	@Test
	public void variableOfTheTailIsInlined() throws Exception {
		String before = """
				package geo
				class Shapes {
				    fun area(x: Shape): Int {
				        val total = if (x.ok) {
				            val doubled = x.side * 2
				            doubled
				        } else {
				            0
				        }
				        return total + 1
				    }
				}
				""";
		String after = before.replace("            val doubled = x.side * 2\n            doubled\n", "            x.side * 2\n");
		assertEquals(List.of("Inline Variable\tdoubled : Inferred in method public area(x Shape) : Int from class geo.Shapes"), refactorings(before, after));
		assertEquals(List.of("Extract Variable\tdoubled : Inferred in method public area(x Shape) : Int from class geo.Shapes"), refactorings(after, before));
	}

	//the value of a variable that is changed is not its initializer
	@Test
	public void changedVariableIsNotInlined() throws Exception {
		String before = """
				package geo
				class Shapes {
				    fun sides(x: Int): MutableList<Int> {
				        val sides = mutableListOf<Int>()
				        sides.add(x)
				        return sides
				    }
				}
				""";
		String after = """
				package geo
				class Shapes {
				    fun sides(x: Int): MutableList<Int> = mutableListOf<Int>()
				}
				""";
		assertEquals(List.of(), refactorings(before, after));
	}

	private static List<String> refactorings(String before, String after) throws Exception {
		return model(before).diff(model(after)).getRefactorings().stream().map(Refactoring::toString).toList();
	}

	private static UMLModel model(String content) {
		return new UMLModelASTReader(Map.of(FILE, content), Set.of("src/geo"), false).getUmlModel();
	}
}
