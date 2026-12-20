package gui.webdiff.export;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import gui.webdiff.WebDiff;
import gui.webdiff.WebDiffServerTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.refactoringminer.astDiff.models.DiffMetaInfo;
import org.refactoringminer.astDiff.models.ProjectASTDiff;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

class WebExporterTest {

	// Nesting depth of a monaco-page/<id>/index.html page (two path segments
	// below the export root), so relativized links get a "../../" prefix.
	private static final int MONACO_PAGE_DEPTH = 2;

	@Test
	void rewritesInterPageLinksToTheIndexHtmlFile() {
		String html = new WebExporter(null).doProperReplacement(
				"<a href=\"/monaco-page/5\">m</a>"
						+ "<a href=\"/vanilla-diff/2\">v</a>"
						+ "<a href=\"/list\">l</a>",
				MONACO_PAGE_DEPTH);

		assertTrue(html.contains("href=\"../../monaco-page/5/index.html\""), html);
		assertTrue(html.contains("href=\"../../vanilla-diff/2/index.html\""), html);
		assertTrue(html.contains("href=\"../../list/index.html\""), html);
	}

	@Test
	void sendsResourceLinksToTheResourcesFolderUntouched() {
		String html = new WebExporter(null).doProperReplacement(
				"<link href=\"/dist/monaco.css\">"
						+ "<script src=\"/monaco/min/vs/loader.js\">",
				MONACO_PAGE_DEPTH);

		assertTrue(html.contains("href=\"../../resources/dist/monaco.css\""), html);
		assertTrue(html.contains("src=\"../../resources/monaco/min/vs/loader.js\""), html);
		// Resources must not get an index.html appended.
		assertFalse(html.contains("monaco.css/index.html"), html);
	}

	@Test
	void rewritesDeletedAndAddedLinksToTheirExportedContentFolders() {
		WebExporter exporter = new WebExporter(null);
		// Order here is the order the folders are numbered, mirroring the
		// comparator's getRemovedFilesName()/getAddedFilesName() ordering.
		exporter.setContentFiles(List.of("A.java", "src/main/B.java"), List.of("C.java"));

		String html = exporter.doProperReplacement(
				// HtmlAttributes escapes the "&" in attribute values to "&amp;",
				// and paths with slashes are URL-encoded (B.java below).
				"<a href=\"/content?side=deleted&amp;path=A.java\">a</a>"
						+ "<a href=\"/content?side=deleted&amp;path=src%2Fmain%2FB.java\">b</a>"
						+ "<a href=\"/content?side=added&amp;path=C.java\">c</a>",
				MONACO_PAGE_DEPTH);

		assertTrue(html.contains("href=\"../../content/deleted/0/index.html\""), html);
		assertTrue(html.contains("href=\"../../content/deleted/1/index.html\""), html);
		assertTrue(html.contains("href=\"../../content/added/0/index.html\""), html);
	}

	@Test
	void normalizesLeftRightSidesToDeletedAdded() {
		WebExporter exporter = new WebExporter(null);
		exporter.setContentFiles(List.of("A.java"), List.of("C.java"));

		String html = exporter.doProperReplacement(
				"<a href=\"/content?side=left&amp;path=A.java\">a</a>"
						+ "<a href=\"/content?side=right&amp;path=C.java\">c</a>",
				MONACO_PAGE_DEPTH);

		assertTrue(html.contains("href=\"../../content/deleted/0/index.html\""), html);
		assertTrue(html.contains("href=\"../../content/added/0/index.html\""), html);
	}

	@Test
	void leavesFragmentsAndJavaScriptLinksAlone() {
		String html = new WebExporter(null).doProperReplacement(
				"<a class=\"disabled\" href=\"#\">Prev</a>"
						+ "<a href=\"#collapseRefactorings\" data-bs-toggle=\"collapse\">r</a>"
						+ "<a href=\"javascript:history.back()\">Back</a>",
				MONACO_PAGE_DEPTH);

		assertTrue(html.contains("href=\"#\""), html);
		assertTrue(html.contains("href=\"#collapseRefactorings\""), html);
		assertTrue(html.contains("href=\"javascript:history.back()\""), html);
	}

	@Test
	void sendsTheFaviconToTheResourcesFolder() {
		String html = new WebExporter(null).doProperReplacement(
				"<link rel=\"icon\" type=\"image/x-icon\" href=\"/favicon.ico\"/>", 1);

		assertTrue(html.contains("href=\"../resources/favicon.ico\""), html);
	}

	@Test
	void leavesUnknownContentLinksAndServerOnlyEndpointsAlone() {
		// No content files registered, so a /content link names a file we did
		// not export: leave it as-is rather than pointing at a missing folder.
		String html = new WebExporter(null).doProperReplacement(
				"<a href=\"/content?side=deleted&path=A.java\">d</a>"
						+ "<a href=\"/quit\">q</a>",
				MONACO_PAGE_DEPTH);

		assertTrue(html.contains("content?side=deleted&path=A.java"), html);
		assertFalse(html.contains("A.java/index.html"), html);
		// quit is a server-only endpoint, not an exported page.
		assertFalse(html.contains("quit/index.html"), html);
	}

	@Test
	void exportsStaticPagesToMemoryZipWithoutWritingLocalFiles(@TempDir Path tempDir) throws Exception {
		Path beforeDir = Files.createDirectories(tempDir.resolve("before/src/main/java/example"));
		Path afterDir = Files.createDirectories(tempDir.resolve("after/src/main/java/example"));
		Files.writeString(beforeDir.resolve("Sample.java"), """
				package example;
				class Sample {
					int value() { return 1; }
				}
				""");
		Files.writeString(beforeDir.resolve("Removed.java"), """
				package example;
				class Removed {}
				""");
		Files.writeString(afterDir.resolve("Sample.java"), """
				package example;
				class Sample {
					int value() { return 2; }
				}
				""");
		Files.writeString(afterDir.resolve("Added.java"), """
				package example;
				class Added {}
				""");

		ProjectASTDiff projectASTDiff = new GitHistoryRefactoringMinerImpl()
				.diffAtDirectories(tempDir.resolve("before"), tempDir.resolve("after"));
		projectASTDiff.setMetaInfo(new DiffMetaInfo("Local diff", null));

		int port;
		try (ServerSocket socket = new ServerSocket(0)) {
			port = socket.getLocalPort();
		}

		WebDiff webDiff = new WebDiff(projectASTDiff);
		webDiff.setPort(port);
		webDiff.setStaticExport(true);
		webDiff.setExitJvmOnQuit(false);
		webDiff.setQuitEnabled(false);

		Path diskExportDir = tempDir.resolve("disk-export");
		byte[] zipBytes;
		try {
			webDiff.run();
			WebExporter exporter = new WebExporter(webDiff);
			zipBytes = exporter.exportToZip();
			assertFalse(Files.exists(diskExportDir));
			exporter.export(diskExportDir.toString());
		} finally {
			webDiff.terminate();
		}

		assertNotNull(zipBytes);
		assertTrue(zipBytes.length > 0);

		Map<String, byte[]> zipEntries = readZipEntries(zipBytes);
		for (String entryName : zipEntries.keySet()) {
			assertFalse(entryName.contains("\\"), "ZIP entry must use '/': " + entryName);
		}

		assertTrue(zipEntries.containsKey("web/list/index.html"));
		assertTrue(zipEntries.containsKey("web/singleView/index.html"));
		assertTrue(zipEntries.containsKey("web/monaco-page/0/index.html"));
		assertTrue(zipEntries.containsKey("web/vanilla-diff/0/index.html"));
		assertTrue(zipEntries.containsKey("web/content/deleted/0/index.html"));
		assertTrue(zipEntries.containsKey("web/content/added/0/index.html"));
		assertTrue(zipEntries.containsKey("web/resources/dist/monaco.css"));
		assertTrue(zipEntries.containsKey("web/info.json"));

		String listHtml = new String(zipEntries.get("web/list/index.html"), StandardCharsets.UTF_8);
		assertTrue(listHtml.contains("../monaco-page/0/index.html"), listHtml);
		assertTrue(listHtml.contains("../content/deleted/0/index.html"), listHtml);
		assertTrue(listHtml.contains("../content/added/0/index.html"), listHtml);
		assertFalse(listHtml.contains("..\\"), listHtml);

		String monacoHtml = new String(zipEntries.get("web/monaco-page/0/index.html"), StandardCharsets.UTF_8);
		assertTrue(monacoHtml.contains("../../resources/"), monacoHtml);
		assertFalse(monacoHtml.contains("..\\"), monacoHtml);

		JsonNode infoJson = new ObjectMapper().readTree(zipEntries.get("web/info.json"));
		JsonNode diffInfos = infoJson.get("diffInfos");
		assertNotNull(diffInfos);
		assertEquals(1, diffInfos.size());
		assertEquals(0, diffInfos.get(0).get("id").asInt());
		assertTrue(diffInfos.get(0).get("srcPath").asText().endsWith("Sample.java"));
		assertTrue(diffInfos.get(0).get("dstPath").asText().endsWith("Sample.java"));

		Map<String, byte[]> diskEntries = readDiskEntries(diskExportDir);
		assertEquals(diskEntries.keySet(), zipEntries.keySet());
		for (Map.Entry<String, byte[]> entry : diskEntries.entrySet()) {
			assertArrayEquals(entry.getValue(), zipEntries.get(entry.getKey()),
					"Mismatch for exported entry: " + entry.getKey());
		}
	}

	/**
	 * The static export is the served site: each page is the page the server answers with its links made
	 * relative, each resource is the classpath resource, and each relative link of a page names an exported file.
	 */
	@Test
	void exportedPagesAreTheServedPagesWithRelativeLinks(@TempDir Path tempDir) throws Exception {
		ProjectASTDiff projectASTDiff = WebDiffServerTest.directoryDiff(tempDir);
		int port = WebDiffServerTest.freePort();
		WebDiff webDiff = new WebDiff(projectASTDiff);
		webDiff.setPort(port);
		webDiff.setStaticExport(true);
		webDiff.setExitJvmOnQuit(false);
		webDiff.setQuitEnabled(false);
		Path exportRoot = tempDir.resolve("export");
		List<String> deleted;
		List<String> added;
		int numOfDiffs;
		Map<String, String> servedPages = new LinkedHashMap<>();
		try {
			webDiff.start();
			numOfDiffs = webDiff.getComparator().getNumOfDiffs();
			deleted = new ArrayList<>(webDiff.getComparator().getRemovedFilesName());
			added = new ArrayList<>(webDiff.getComparator().getAddedFilesName());
			servedPages.put("list", fetch(port, "/list"));
			servedPages.put("singleView", fetch(port, "/singleView"));
			for (int id = 0; id < numOfDiffs; id++) {
				servedPages.put("monaco-page/" + id, fetch(port, "/monaco-page/" + id));
				servedPages.put("vanilla-diff/" + id, fetch(port, "/vanilla-diff/" + id));
			}
			for (int i = 0; i < deleted.size(); i++)
				servedPages.put("content/deleted/" + i, fetch(port, "/content?side=deleted&path=" + URLEncoder.encode(deleted.get(i), StandardCharsets.UTF_8)));
			for (int i = 0; i < added.size(); i++)
				servedPages.put("content/added/" + i, fetch(port, "/content?side=added&path=" + URLEncoder.encode(added.get(i), StandardCharsets.UTF_8)));
			new WebExporter(webDiff).export(exportRoot.toString());
		} finally {
			webDiff.terminate();
		}
		WebDiffServerTest.awaitClosed(port);
		assertEquals(1, deleted.size());
		assertEquals(1, added.size());
		assertTrue(numOfDiffs >= 3, "fixture must produce several diffs");

		Map<String, byte[]> exported = readDiskEntries(exportRoot.resolve("web"));
		WebExporter rewriter = new WebExporter(null);
		rewriter.setContentFiles(deleted, added);
		Set<String> pages = new HashSet<>();
		for (Map.Entry<String, String> page : servedPages.entrySet()) {
			String file = page.getKey() + "/index.html";
			pages.add(file);
			assertTrue(exported.containsKey(file), "missing exported page " + file);
			int depth = page.getKey().split("/").length;
			assertEquals(rewriter.doProperReplacement(page.getValue(), depth), new String(exported.get(file), StandardCharsets.UTF_8), file);
		}
		for (Map.Entry<String, byte[]> entry : exported.entrySet()) {
			String file = entry.getKey();
			if (file.startsWith("resources/")) {
				String resourcePath = file.substring("resources/".length());
				//the exporter copies the resource folder of the sources when it runs in the repository, and the classpath otherwise
				Path sourceFolder = Path.of("src/main/resources/web");
				if (Files.isDirectory(sourceFolder)) {
					assertArrayEquals(Files.readAllBytes(sourceFolder.resolve(resourcePath)), entry.getValue(), file);
				}
				else {
					try (InputStream resource = WebExporterTest.class.getResourceAsStream("/web/" + resourcePath)) {
						assertNotNull(resource, file);
						assertArrayEquals(resource.readAllBytes(), entry.getValue(), file);
					}
				}
			}
			else {
				assertTrue(pages.contains(file) || file.equals("info.json"), "unexpected exported file " + file);
			}
		}

		Pattern link = Pattern.compile("\\b(?:href|src)=['\"]([^'\"]+)['\"]");
		for (String page : pages) {
			Path folder = Path.of(page).getParent();
			Matcher matcher = link.matcher(new String(exported.get(page), StandardCharsets.UTF_8));
			while (matcher.find()) {
				String target = matcher.group(1);
				if (target.startsWith("https:") || target.startsWith("#") || target.startsWith("javascript:"))
					continue;
				String file = folder.resolve(target.replaceAll("[?#].*", "")).normalize().toString().replace('\\', '/');
				assertTrue(exported.containsKey(file), page + " links to " + target + ", which is not exported");
			}
		}
	}

	private static String fetch(int port, String path) throws Exception {
		HttpResponse<String> response = HttpClient.newHttpClient().send(
				HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build(),
				HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
		assertEquals(200, response.statusCode(), path);
		return response.body();
	}

	private static Map<String, byte[]> readZipEntries(byte[] zipBytes) throws IOException {
		Map<String, byte[]> entries = new LinkedHashMap<>();
		try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
			ZipEntry entry;
			while ((entry = zis.getNextEntry()) != null) {
				if (!entry.isDirectory()) {
					entries.put(entry.getName(), zis.readAllBytes());
				}
				zis.closeEntry();
			}
		}
		return entries;
	}

	private static Map<String, byte[]> readDiskEntries(Path exportRoot) throws IOException {
		Map<String, byte[]> entries = new LinkedHashMap<>();
		try (Stream<Path> walk = Files.walk(exportRoot)) {
			for (Path path : walk.filter(Files::isRegularFile).toList()) {
				String relative = exportRoot.relativize(path).toString().replace('\\', '/');
				entries.put(relative, Files.readAllBytes(path));
			}
		}
		return entries;
	}
}
