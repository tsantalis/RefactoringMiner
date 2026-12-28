package gui.webdiff;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.models.DiffMetaInfo;
import org.refactoringminer.astDiff.models.ProjectASTDiff;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import com.github.gumtreediff.utils.Pair;

import gui.webdiff.dir.DirComparator;
import gui.webdiff.dir.DirectoryDiffView;
import gui.webdiff.html.HtmlCanvas;
import gui.webdiff.html.Renderable;
import gui.webdiff.viewers.monaco.MonacoCore;
import gui.webdiff.viewers.monaco.MonacoView;
import gui.webdiff.viewers.monaco.SingleMonacoContent;
import gui.webdiff.viewers.spv.SinglePageView;
import gui.webdiff.viewers.vanilla.VanillaDiffView;

/**
 * The HTTP contract of the WebDiff server: routes, statuses, content types, redirects, error pages, static
 * resources and the server lifecycle. Each page must be what its view renders, so the tests hold for any web
 * framework behind WebDiff.
 */
public class WebDiffServerTest {
	static final String TOOL_NAME = "RefactoringMiner";
	static final String SAMPLE = "src/main/java/example/Sample.java";
	static final String DELETED = "src/main/java/my dir/Spaced.java";
	static final String ADDED = "src/main/java/example/Added.java";
	//non-ASCII characters and HTML-special characters, which the server must send unchanged in UTF-8
	static final String SAMPLE_COMMENT = "// caf\u00e9 \u03bb \uD83D\uDE80 <tag> & \"quotes\"";

	@TempDir
	static Path tempDir;
	static ProjectASTDiff projectASTDiff;
	static WebDiff webDiff;
	static int port;
	static HttpClient client;

	@BeforeAll
	static void startServer() throws Exception {
		projectASTDiff = directoryDiff(tempDir);
		port = freePort();
		webDiff = new WebDiff(projectASTDiff);
		webDiff.setPort(port);
		webDiff.setExitJvmOnQuit(false);
		webDiff.setQuitEnabled(false);
		assertEquals("Starting server: http://127.0.0.1:" + port, webDiff.start());
		client = HttpClient.newBuilder()
				.followRedirects(HttpClient.Redirect.NEVER)
				.connectTimeout(Duration.ofSeconds(30))
				.build();
	}

	@AfterAll
	static void stopServer() throws Exception {
		webDiff.terminate();
		awaitClosed(port);
	}

	@Test
	void rootRedirectsToTheFileList() throws Exception {
		HttpResponse<byte[]> response = get("/");
		assertEquals(302, response.statusCode());
		assertEquals("http://127.0.0.1:" + port + "/list", response.headers().firstValue("Location").orElse(null));
		assertEquals(0, response.body().length);
	}

	@Test
	void fileListIsTheDirectoryView() throws Exception {
		DirComparator comparator = webDiff.getComparator();
		String expected = render(new DirectoryDiffView(comparator, false, projectASTDiff.getMetaInfo(), true, false));
		assertHtml(expected, get("/list"));
		//a query string does not change the route
		assertHtml(expected, get("/list?x=1"));
	}

	@Test
	void singlePageViewFetchesItsDiffConfigs() throws Exception {
		DirComparator comparator = webDiff.getComparator();
		assertHtml(render(new SinglePageView(comparator, projectASTDiff.getMetaInfo(), true, true, true)), get("/singleView"));
	}

	@Test
	void everyDiffHasMonacoAndVanillaPagesWithAndWithoutTrailingSlash() throws Exception {
		DirComparator comparator = webDiff.getComparator();
		assertTrue(comparator.getNumOfDiffs() >= 3, "fixture must produce several diffs");
		for (int id = 0; id < comparator.getNumOfDiffs(); id++) {
			String monaco = render(new MonacoView(TOOL_NAME, comparator, "/monaco-page/", id));
			assertHtml(monaco, get("/monaco-page/" + id));
			assertHtml(monaco, get("/monaco-page/" + id + "/"));

			ASTDiff astDiff = comparator.getASTDiff(id);
			String vanilla = render(new VanillaDiffView(TOOL_NAME, projectASTDiff.getMetaInfo(), astDiff.getSrcPath(), astDiff.getDstPath(),
					astDiff, id, comparator.getNumOfDiffs(), "/vanilla-diff/", comparator.isMoveDiff(id),
					projectASTDiff.getFileContentsBefore().get(astDiff.getSrcPath()),
					projectASTDiff.getFileContentsAfter().get(astDiff.getDstPath()), false));
			assertHtml(vanilla, get("/vanilla-diff/" + id));
			assertHtml(vanilla, get("/vanilla-diff/" + id + "/"));
		}
	}

	@Test
	void minimalAndUndecoratedMonacoPages() throws Exception {
		DirComparator comparator = webDiff.getComparator();
		MonacoView minimal = new MonacoView(TOOL_NAME, comparator, "", 0);
		minimal.setButtons(false);
		assertHtml(render(minimal), get("/monaco-minimal/0"));

		MonacoView undecorated = new MonacoView(TOOL_NAME, comparator, "", 0);
		undecorated.setDecorate(false);
		assertHtml(render(undecorated), get("/monaco-diff/0"));
	}

	@Test
	void leftAndRightServeTheRawFileContentsInUtf8() throws Exception {
		DirComparator comparator = webDiff.getComparator();
		int sampleId = diffIdOf(SAMPLE);
		for (int id = 0; id < comparator.getNumOfDiffs(); id++) {
			Pair<String, String> pair = comparator.getFileContentsPair(id);
			assertHtml(pair.first, get("/left/" + id));
			assertHtml(pair.second, get("/right/" + id));
		}
		String left = new String(get("/left/" + sampleId).body(), StandardCharsets.UTF_8);
		assertTrue(left.contains(SAMPLE_COMMENT), left);
	}

	@Test
	void monacoConfigIsJavaScript() throws Exception {
		DirComparator comparator = webDiff.getComparator();
		for (int id = 0; id < comparator.getNumOfDiffs(); id++) {
			Pair<String, String> pair = comparator.getFileContentsPair(id);
			MonacoCore core = new MonacoCore(comparator, comparator.getASTDiff(id), id, comparator.isMoveDiff(id),
					pair.first, pair.second, comparator.getRefactorings(), projectASTDiff.getMetaInfo().getComments());
			core.setShowFilenames(false);
			HttpResponse<byte[]> response = get("/monaco-config/" + id);
			assertEquals(200, response.statusCode());
			assertTrue(contentType(response).startsWith("application/javascript"), contentType(response));
			assertEquals(core.makeDiffConfig(), new String(response.body(), StandardCharsets.UTF_8));
		}
	}

	@Test
	void contentServesDeletedAndAddedFilesBySide() throws Exception {
		String deletedPath = URLEncoder.encode(DELETED, StandardCharsets.UTF_8);
		String addedPath = URLEncoder.encode(ADDED, StandardCharsets.UTF_8);
		String deleted = renderContent(false, DELETED, projectASTDiff.getFileContentsBefore().get(DELETED));
		String added = renderContent(true, ADDED, projectASTDiff.getFileContentsAfter().get(ADDED));
		assertHtml(deleted, get("/content?side=deleted&path=" + deletedPath));
		assertHtml(deleted, get("/content?side=left&path=" + deletedPath));
		assertHtml(added, get("/content?side=added&path=" + addedPath));
		assertHtml(added, get("/content?side=right&path=" + addedPath));
		//an unknown side or file shows an empty file
		assertHtml(renderContent(false, ADDED, ""), get("/content?side=bogus&path=" + addedPath));
		assertHtml(renderContent(true, "Nope.java", ""), get("/content?side=added&path=Nope.java"));
	}

	@Test
	void onDemandDiffsTwoChosenFiles() throws Exception {
		String deletedPath = URLEncoder.encode(DELETED, StandardCharsets.UTF_8);
		String addedPath = URLEncoder.encode(ADDED, StandardCharsets.UTF_8);
		HttpResponse<byte[]> response = get("/onDemand?file1=" + deletedPath + "&file2=" + addedPath);
		assertEquals(200, response.statusCode());
		assertEquals(WebDiff.HTML_CONTENT_TYPE, contentType(response));
		String html = new String(response.body(), StandardCharsets.UTF_8);
		assertTrue(html.contains(DELETED), html);
		assertTrue(html.contains(ADDED), html);
		assertTrue(html.contains("mymonaco("), html);
	}

	@Test
	void unknownRoutesAndMethodsAreNotFound() throws Exception {
		for (String path : List.of("/nope", "/list/", "/monaco-minimal/0/", "/dist/missing.css", "/dist/", "/dist", "/web/dist/monaco.css")) {
			assertErrorPage(404, WebDiff.NOT_FOUND_PAGE, get(path), path);
		}
		assertErrorPage(404, WebDiff.NOT_FOUND_PAGE, send("POST", "/list"), "POST /list");
	}

	@Test
	void failingHandlersAnswerTheServerErrorPage() throws Exception {
		//not a number, no such diff, missing query parameters, no merge commit
		for (String path : List.of("/monaco-page/abc", "/monaco-page/99", "/vanilla-diff/-1", "/left/99", "/content", "/onDemand", "/switch-parent/1")) {
			assertErrorPage(500, WebDiff.SERVER_ERROR_PAGE, get(path), path);
		}
	}

	@Test
	void quitIsForbiddenWhenDisabled() throws Exception {
		HttpResponse<byte[]> response = get("/quit");
		assertEquals(403, response.statusCode());
		assertEquals(WebDiff.HTML_CONTENT_TYPE, contentType(response));
		assertEquals("WebDiff quit is disabled.", new String(response.body(), StandardCharsets.UTF_8));
	}

	@Test
	void headAnswersWithoutBody() throws Exception {
		HttpResponse<byte[]> response = send("HEAD", "/list");
		assertEquals(200, response.statusCode());
		assertEquals(WebDiff.HTML_CONTENT_TYPE, contentType(response));
		assertEquals(0, response.body().length);
	}

	@Test
	void staticResourcesAreServedFromTheClasspath() throws Exception {
		assertResource("/dist/monaco.css", "text/css");
		assertResource("/dist/monaco.js", "javascript");
		assertResource("/dist/connectors.js", "javascript");
		assertResource("/dist/icons8-file-edit.svg", "image/svg+xml");
		assertResource("/monaco/min/vs/loader.js", "javascript");
		assertResource("/favicon.ico", "icon");
		HttpResponse<byte[]> withQuery = get("/dist/monaco.css?v=1");
		assertArrayEquals(classpathResource("/web/dist/monaco.css"), withQuery.body());
	}

	@Test
	void pathTraversalOutsideTheResourceFolderIsRejected() throws Exception {
		for (String path : List.of("/dist/../../logback.xml", "/dist/%2e%2e/%2e%2e/logback.xml", "/../logback.xml")) {
			String response = rawGet(path);
			String statusLine = response.substring(0, response.indexOf("\r\n"));
			assertFalse(statusLine.contains(" 200 "), path + " -> " + statusLine);
			assertFalse(response.contains("<configuration>"), path + " served the file outside the resource folder");
		}
	}

	@Test
	void quitStopsTheServerWithoutExitingTheJvm() throws Exception {
		int quitPort = freePort();
		WebDiff quittable = new WebDiff(projectASTDiff);
		quittable.setPort(quitPort);
		quittable.setExitJvmOnQuit(false);
		quittable.setQuitEnabled(true);
		quittable.start();
		try {
			HttpResponse<byte[]> response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + quitPort + "/quit")).build(),
					HttpResponse.BodyHandlers.ofByteArray());
			assertEquals(200, response.statusCode());
			assertEquals("WebDiff server stopping.", new String(response.body(), StandardCharsets.UTF_8));
			awaitClosed(quitPort);
		} finally {
			quittable.terminate();
		}
	}

	@Test
	void aTerminatedServerFreesItsPortForTheNextServer() throws Exception {
		int restartPort = freePort();
		for (int round = 0; round < 2; round++) {
			WebDiff server = new WebDiff(projectASTDiff);
			server.setPort(restartPort);
			server.setExitJvmOnQuit(false);
			server.start();
			try {
				HttpResponse<byte[]> response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + restartPort + "/list")).build(),
						HttpResponse.BodyHandlers.ofByteArray());
				assertEquals(200, response.statusCode());
			} finally {
				server.terminate();
			}
			awaitClosed(restartPort);
		}
	}

	@Test
	void startupMessageNamesThePublicHost() throws Exception {
		int hostPort = freePort();
		WebDiff server = new WebDiff(projectASTDiff);
		server.setPort(hostPort);
		server.setBindHost("127.0.0.1");
		server.setPublicHost("localhost");
		server.setExitJvmOnQuit(false);
		try {
			assertEquals("Starting server: http://localhost:" + hostPort, server.start());
			assertEquals("http://localhost:" + hostPort, server.localUrl());
			HttpResponse<byte[]> response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + hostPort + "/list")).build(),
					HttpResponse.BodyHandlers.ofByteArray());
			assertEquals(200, response.statusCode());
		} finally {
			server.terminate();
		}
		awaitClosed(hostPort);
	}

	@Test
	void switchParentShowsTheDiffAgainstTheChosenMergeParent() throws Exception {
		ProjectASTDiff mergeDiff = mergeCommitDiff(tempDir.resolve("merge-repo"));
		DiffMetaInfo metaInfo = mergeDiff.getMetaInfo();
		assertTrue(metaInfo.supportsParentSelection());
		int mergePort = freePort();
		WebDiff server = new WebDiff(mergeDiff);
		server.setPort(mergePort);
		server.setExitJvmOnQuit(false);
		server.start();
		String base = "http://127.0.0.1:" + mergePort;
		try {
			//parent 0 is the branch that changed Alpha, so the merge brought the change of Beta
			assertEquals(List.of("src/main/java/example/Beta.java"), dstPaths(server));
			HttpResponse<byte[]> switched = client.send(HttpRequest.newBuilder(URI.create(base + "/switch-parent/1")).build(),
					HttpResponse.BodyHandlers.ofByteArray());
			assertEquals(302, switched.statusCode());
			assertEquals(base + "/list", switched.headers().firstValue("Location").orElse(null));
			assertEquals(List.of("src/main/java/example/Alpha.java"), dstPaths(server));
			String list = new String(client.send(HttpRequest.newBuilder(URI.create(base + "/list")).build(),
					HttpResponse.BodyHandlers.ofByteArray()).body(), StandardCharsets.UTF_8);
			assertTrue(list.contains("(parent 1 of 1)"), list);

			for (String invalid : List.of("/switch-parent/9", "/switch-parent/x")) {
				HttpResponse<byte[]> response = client.send(HttpRequest.newBuilder(URI.create(base + invalid)).build(),
						HttpResponse.BodyHandlers.ofByteArray());
				assertErrorPage(500, WebDiff.SERVER_ERROR_PAGE, response, invalid);
			}
			assertEquals(List.of("src/main/java/example/Alpha.java"), dstPaths(server));
		} finally {
			server.terminate();
		}
		awaitClosed(mergePort);
	}

	private static List<String> dstPaths(WebDiff server) {
		List<String> paths = new ArrayList<>();
		for (ASTDiff diff : server.getComparator().getDiffs())
			paths.add(diff.getDstPath());
		return paths;
	}

	private static String renderContent(boolean isAdded, String path, String content) throws IOException {
		DirComparator comparator = webDiff.getComparator();
		return render(new SingleMonacoContent(TOOL_NAME, "/content", comparator.getNumOfDiffs(), isAdded, path, content,
				projectASTDiff.getMetaInfo(), new ArrayList<>(comparator.getRemovedFilesName()), new ArrayList<>(comparator.getAddedFilesName())));
	}

	private static int diffIdOf(String dstPath) {
		List<ASTDiff> diffs = webDiff.getComparator().getDiffs();
		for (int i = 0; i < diffs.size(); i++) {
			if (diffs.get(i).getDstPath().equals(dstPath))
				return i;
		}
		throw new AssertionError("no diff for " + dstPath);
	}

	private static void assertHtml(String expected, HttpResponse<byte[]> response) {
		assertEquals(200, response.statusCode(), response.uri().toString());
		assertEquals(WebDiff.HTML_CONTENT_TYPE, contentType(response), response.uri().toString());
		assertEquals(expected, new String(response.body(), StandardCharsets.UTF_8), response.uri().toString());
	}

	private static void assertErrorPage(int status, String page, HttpResponse<byte[]> response, String request) {
		assertEquals(status, response.statusCode(), request);
		assertEquals(WebDiff.HTML_CONTENT_TYPE, contentType(response), request);
		assertEquals(page, new String(response.body(), StandardCharsets.UTF_8), request);
	}

	private static void assertResource(String path, String contentTypePart) throws Exception {
		HttpResponse<byte[]> response = get(path);
		assertEquals(200, response.statusCode(), path);
		assertTrue(contentType(response).contains(contentTypePart), path + " -> " + contentType(response));
		assertArrayEquals(classpathResource("/web" + path), response.body(), path);
	}

	private static byte[] classpathResource(String name) throws IOException {
		try (InputStream in = WebDiffServerTest.class.getResourceAsStream(name)) {
			assertNotNull(in, name);
			return in.readAllBytes();
		}
	}

	private static String contentType(HttpResponse<?> response) {
		return response.headers().firstValue("Content-Type").orElse("");
	}

	private static HttpResponse<byte[]> get(String path) throws Exception {
		return send("GET", path);
	}

	private static HttpResponse<byte[]> send(String method, String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
				.method(method, HttpRequest.BodyPublishers.noBody())
				.timeout(Duration.ofMinutes(2))
				.build();
		return client.send(request, HttpResponse.BodyHandlers.ofByteArray());
	}

	//sends the path as it is, without the normalization of URI
	private static String rawGet(String path) throws IOException {
		try (Socket socket = new Socket("127.0.0.1", port)) {
			socket.setSoTimeout(30000);
			OutputStream out = socket.getOutputStream();
			out.write(("GET " + path + " HTTP/1.1\r\nHost: 127.0.0.1:" + port + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
			out.flush();
			return new String(socket.getInputStream().readAllBytes(), StandardCharsets.ISO_8859_1);
		}
	}

	private static String render(Renderable view) throws IOException {
		HtmlCanvas canvas = new HtmlCanvas();
		view.renderOn(canvas);
		return canvas.toHtml();
	}

	public static int freePort() throws IOException {
		try (ServerSocket socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		}
	}

	public static void awaitClosed(int port) throws InterruptedException {
		long deadline = System.currentTimeMillis() + 10_000;
		while (System.currentTimeMillis() < deadline) {
			try (Socket ignored = new Socket("127.0.0.1", port)) {
				Thread.sleep(50);
			} catch (IOException closed) {
				return;
			}
		}
		throw new AssertionError("the server still listens on port " + port);
	}

	public static ProjectASTDiff directoryDiff(Path root) throws Exception {
		Path before = root.resolve("before");
		Path after = root.resolve("after");
		write(before, SAMPLE, """
				package example;
				%s
				class Sample {
					int value() { return 1; }
					int helper(int x) { int y = x * 2; return y + 1; }
				}
				""".formatted(SAMPLE_COMMENT));
		write(after, SAMPLE, """
				package example;
				%s
				class Sample {
					int value() { return 2; }
					int helper(int x) { int doubled = x * 2; return doubled + 1; }
				}
				""".formatted(SAMPLE_COMMENT));
		write(before, DELETED, """
				package mydir;
				class Spaced { int a; }
				""");
		write(after, ADDED, """
				package example;
				class Added { void run() { System.out.println("\u00e9"); } }
				""");
		write(before, "src/main/java/old/Moved.java", """
				package old;
				public class Moved {
					public int compute(int a, int b) {
						int sum = a + b;
						return sum * 3;
					}
				}
				""");
		write(after, "src/main/java/neu/Moved.java", """
				package neu;
				public class Moved {
					public int compute(int a, int b) {
						int sum = a + b;
						return sum * 3;
					}
				}
				""");
		write(before, "scripts/tool.py", """
				def greet(name):
				    return "hi " + name
				""");
		write(after, "scripts/tool.py", """
				def greet(person):
				    return "hello " + person
				""");
		ProjectASTDiff diff = new GitHistoryRefactoringMinerImpl().diffAtDirectories(before, after);
		diff.setMetaInfo(new DiffMetaInfo("Local diff", null));
		return diff;
	}

	private static void write(Path root, String relativePath, String content) throws IOException {
		Path file = root.resolve(relativePath);
		Files.createDirectories(file.getParent());
		Files.writeString(file, content);
	}

	//a merge of a branch that changes Beta into a branch that changes Alpha
	private static ProjectASTDiff mergeCommitDiff(Path repository) throws Exception {
		Files.createDirectories(repository);
		git(repository, "init", "-q");
		git(repository, "checkout", "-q", "-b", "main");
		write(repository, "src/main/java/example/Alpha.java", "package example;\nclass Alpha { int a() { return 1; } }\n");
		write(repository, "src/main/java/example/Beta.java", "package example;\nclass Beta { int b() { return 1; } }\n");
		git(repository, "add", ".");
		git(repository, "commit", "-q", "-m", "base");
		git(repository, "checkout", "-q", "-b", "feature");
		write(repository, "src/main/java/example/Beta.java", "package example;\nclass Beta { int b() { return 2; } }\n");
		git(repository, "commit", "-q", "-am", "feature");
		git(repository, "checkout", "-q", "main");
		write(repository, "src/main/java/example/Alpha.java", "package example;\nclass Alpha { int a() { return 2; } }\n");
		git(repository, "commit", "-q", "-am", "main");
		git(repository, "merge", "-q", "--no-ff", "-m", "merge", "feature");
		String mergeCommit = git(repository, "rev-parse", "HEAD").trim();
		try (org.eclipse.jgit.lib.Repository repo = new org.refactoringminer.util.GitServiceImpl().openRepository(repository.toString())) {
			return new GitHistoryRefactoringMinerImpl().diffAtCommit(repo, mergeCommit);
		}
	}

	private static String git(Path directory, String... args) throws Exception {
		List<String> command = new ArrayList<>();
		command.add("git");
		command.add("-c");
		command.add("user.name=WebDiff test");
		command.add("-c");
		command.add("user.email=webdiff@example.com");
		command.add("-c");
		command.add("commit.gpgsign=false");
		command.addAll(List.of(args));
		Process process = new ProcessBuilder(command).directory(directory.toFile()).redirectErrorStream(true).start();
		String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		if (process.waitFor() != 0)
			throw new IllegalStateException(String.join(" ", command) + " failed:\n" + output);
		return output;
	}
}
