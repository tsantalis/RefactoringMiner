package org.codetracker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.codetracker.api.History;
import org.codetracker.element.BaseCodeElement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Every line of a new statement is credited to the commit that added the statement. */
public class AddedStatementBlameTest {
	private static final String PATH = "src/p/A.java";

	@TempDir
	Path dir;
	private MethodTrackerSkipTest.TestRepository r;

	@BeforeEach
	public void create() throws Exception {
		r = new MethodTrackerSkipTest.TestRepository(dir);
	}

	@AfterEach
	public void close() {
		r.close();
	}

	/**
	 * Commits the versions of the class body, the first one as commit 0, and checks the last one. Each of its lines starts
	 * with the number of the commit that it is credited to, or with ? if it is not checked.
	 */
	private void assertBlame(String expected, String... versions) throws Exception {
		List<String> commits = new ArrayList<>();
		for (int i = 0; i < versions.length; i++)
			commits.add(r.commit(PATH, "class A {\n" + versions[i] + "}\n", "commit " + i));
		commits.add(r.commit(PATH, "class A {\n" + expected.replaceAll("(?m)^[\\d?] ", "") + "}\n", "commit " + versions.length));
		FileTrackerImpl tracker = new FileTrackerImpl(r.git.getRepository(), commits.get(versions.length), PATH);
		tracker.blame();
		StringBuilder blame = new StringBuilder();
		String[] lines = expected.split("\n");
		for (int i = 0; i < lines.length; i++) {
			History.HistoryInfo<? extends BaseCodeElement> info = tracker.getBlameInfo().get(2 + i);
			blame.append(lines[i].startsWith("?") ? "?" : info == null ? "-" : commits.indexOf(info.getCommitId())).append(lines[i].substring(1)).append('\n');
		}
		assertEquals(expected, blame.toString());
	}

	@Test
	public void statementsMovedIntoTheAnonymousClassOfANewStatement() throws Exception {
		assertBlame(
				"0 	void open(java.util.List<String> list) {\n" +
				"2 		executor.execute(() -> {\n" +
				"1 			try {\n" +
				"1 				logger.info(\"Connecting to \" + getUri());\n" +
				"1 				Object target = (endpoint != null) ? endpoint : provider.getHandler();\n" +
				"1 				session = container.connect(target, getUri());\n" +
				"? 			}\n" +
				"1 			catch (Throwable ex) {\n" +
				"1 				logger.error(\"Failed to connect\", ex);\n" +
				"1 			}\n" +
				"1 		});\n" +
				"0 	}\n",
				"	void open(java.util.List<String> list) {\n" +
				"		Object endpoint = (this.endpoint != null) ? this.endpoint : this.provider.getHandler();\n" +
				"		this.session = this.container.connect(endpoint, getUri());\n" +
				"	}\n",
				"	void open(java.util.List<String> list) {\n" +
				"		executor.execute(new Runnable() {\n" +
				"			@Override\n" +
				"			public void run() {\n" +
				"				try {\n" +
				"					logger.info(\"Connecting to \" + getUri());\n" +
				"					Object target = (endpoint != null) ? endpoint : provider.getHandler();\n" +
				"					session = container.connect(target, getUri());\n" +
				"				}\n" +
				"				catch (Throwable ex) {\n" +
				"					logger.error(\"Failed to connect\", ex);\n" +
				"				}\n" +
				"			}\n" +
				"		});\n" +
				"	}\n");
	}

	@Test
	public void extractedVariable() throws Exception {
		assertBlame(
				"0 	public boolean equals(Object other) {\n" +
				"1 		if (this == other) {\n" +
				"1 			return true;\n" +
				"1 		}\n" +
				"1 		if (!(other instanceof A)) {\n" +
				"1 			return false;\n" +
				"1 		}\n" +
				"1 		A otherA = (A) other;\n" +
				"1 		return name.equals(otherA.name) && size == otherA.size;\n" +
				"0 	}\n",
				"	public boolean equals(Object other) {\n" +
				"		return (other instanceof A && name.equals(((A) other).name));\n" +
				"	}\n");
	}

	@Test
	public void conditionOfANewDoWhileLoop() throws Exception {
		assertBlame(
				"0 	void m(java.util.Iterator<String> i) {\n" +
				"0 		System.out.println(\"m\");\n" +
				"1 		do {\n" +
				"1 			System.out.println(i.next());\n" +
				"1 		}\n" +
				"1 		while (i.hasNext());\n" +
				"0 	}\n",
				"	void m(java.util.Iterator<String> i) {\n" +
				"		System.out.println(\"m\");\n" +
				"	}\n");
	}

	@Test
	public void changedConditionOfADoWhileLoop() throws Exception {
		assertBlame(
				"0 	void m(java.util.Iterator<String> i) {\n" +
				"0 		System.out.println(\"m\");\n" +
				"0 		do {\n" +
				"0 			System.out.println(i.next());\n" +
				"0 		}\n" +
				"1 		while (i.hasNext() && i != null);\n" +
				"0 	}\n",
				"	void m(java.util.Iterator<String> i) {\n" +
				"		System.out.println(\"m\");\n" +
				"		do {\n" +
				"			System.out.println(i.next());\n" +
				"		}\n" +
				"		while (i.hasNext());\n" +
				"	}\n");
	}

	/** RefactoringMiner reports that the assignment in the setter became an assignment in the other method. */
	@Test
	public void blocksOfAMethodThatIsAlsoMatchedWithAMethodAddedLater() throws Exception {
		assertBlame(
				"2 	void process(Object result, Request request) {\n" +
				"0 		logger.info(\"processing the request\");\n" +
				"0 		if (request.isEmpty()) {\n" +
				"0 			request.prepare(\"first\");\n" +
				"0 		}\n" +
				"2 		result = request.result();\n" +
				"0 		request.connect(8080);\n" +
				"? 	}\n",
				"	void process(Object result, Request request) throws Exception {\n" +
				"		logger.info(\"processing the request\");\n" +
				"		if (request.isEmpty()) {\n" +
				"			request.prepare(\"first\");\n" +
				"		}\n" +
				"		setHandler(result);\n" +
				"		request.connect(8080);\n" +
				"	}\n",
				"	void process(Object result, Request request) throws Exception {\n" +
				"		logger.info(\"processing the request\");\n" +
				"		if (request.isEmpty()) {\n" +
				"			request.prepare(\"first\");\n" +
				"		}\n" +
				"		setHandler(result);\n" +
				"		request.connect(8080);\n" +
				"	}\n" +
				"\n" +
				"	private Object handler;\n" +
				"\n" +
				"	void setHandler(Object handler) {\n" +
				"		this.handler = handler;\n" +
				"	}\n");
	}
}
