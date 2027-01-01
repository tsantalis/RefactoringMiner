package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;

//two statements may have the same identity hash code, which must not make an unmatched statement count as already matched (#1290);
//the test starts a JVM in which all objects have the same identity hash code, since such a collision is rare and cannot be forced otherwise
public class TestEqualIdentityHashCodes {
	private static final String BEFORE = """
			class A {
				void m(int x) {
					int y = x + 1;
					if(y > 2) {
						foo(y);
					}
					bar(x);
					for(int i=0; i<y; i++) {
						baz(i);
					}
				}
			}
			""";
	private static final String AFTER = BEFORE.replace("bar(x);", "bar(x, y);");

	@Test
	public void testAllStatementsAreMatched() throws Exception {
		Process process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
				"-XX:+UnlockExperimentalVMOptions", "-XX:hashCode=2",
				"-cp", System.getProperty("java.class.path"), TestEqualIdentityHashCodes.class.getName())
				.redirectErrorStream(true).start();
		String output = new String(process.getInputStream().readAllBytes());
		assertEquals(0, process.waitFor(), output);
	}

	public static void main(String[] args) throws Exception {
		UMLOperationBodyMapper mapper = model(BEFORE).diff(model(AFTER)).getCommonClassDiffList().get(0).getOperationBodyMapperList().get(0);
		Set<Integer> matchedLines = new TreeSet<>();
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			assertEquals(mapping.getFragment1().getLocationInfo().getStartLine(), mapping.getFragment2().getLocationInfo().getStartLine());
			matchedLines.add(mapping.getFragment1().getLocationInfo().getStartLine());
		}
		assertEquals(Set.of(3, 4, 5, 7, 8, 9), matchedLines);
	}

	private static UMLModel model(String content) throws Exception {
		return new UMLModelASTReader(Map.of("A.java", content), Set.of(), false).getUmlModel();
	}
}
