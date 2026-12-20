# Spike: WebDiff from Spark to Javalin

Date: 2026-12-20. Status: migration done.

Spark (`com.sparkjava:spark-core:2.9.4`, July 2022) is no longer maintained, and it runs on Jetty 9.4, which no longer gets security fixes. Javalin started as a fork of Spark, is maintained, and runs on Jetty 12. WebDiff now runs on Javalin 7.3.0 (Jetty 12.1.15, Java 17 class files).

## Changes

- `build.gradle`, `publishToMavenCentral.gradle`: `io.javalin:javalin:7.3.0` replaces `spark-core`.
- `WebDiff`:
  - The server is a `Javalin` instance that each `WebDiff` owns. Spark was a JVM-wide singleton, so callers had to wait for `Spark.awaitStop()` before starting another server. `terminate()` now stops the server synchronously, and several servers can run side by side.
  - The routes keep their paths, with `{id}` for `:id`. Handlers write `ctx.result(...)` instead of returning the page.
  - Javalin is configured to answer like Spark did:
    - trailing slashes are not ignored (`/list/` is not found, while `/monaco-page/{id}/` is its own route);
    - `text/html;charset=utf-8` is the default content type;
    - unknown routes get Spark's 404 page, and failed handlers get Spark's 500 page (`NOT_FOUND_PAGE`, `SERVER_ERROR_PAGE`), with the exception logged;
    - redirects go through the servlet `sendRedirect`, which gives an absolute `Location` and an empty body (`ctx.redirect` would send a relative `Location` with a "Redirected" body);
    - compression is off, as in Spark (the static export reads the pages uncompressed);
    - the banner and the old-version warning are off;
    - static files are served from the classpath folder `/web/`.
- `WebDiffBrowserLauncher`: no `Spark.awaitStop()` after `terminate()`.
- `PerforceUtils`: Spark's `IOUtils.toString` is replaced with `readAllBytes` decoded with the default charset, which is what `IOUtils` did.
- `logback.xml`: `io.javalin` at WARN replaces the Spark loggers.

## Behavior check

**Probe.** A probe (scratchpad, not committed) starts WebDiff on a fixture and records each response's status, headers and decoded body. It runs the same 67 requests on the Spark build and on the Javalin build. The fixture has:
- a modified Java file with non-ASCII and HTML-special characters;
- a file moved to another package;
- a deleted file with a space in its path;
- an added file;
- a Python file;
- a merge commit with two parents.

The requests cover:
- every route, with and without a trailing slash;
- bad ids, missing parameters and unknown routes;
- HEAD, POST and OPTIONS requests;
- static files, including missing ones, directories and path traversal;
- quit, both enabled and disabled;
- a restart on the same port;
- merge-parent switching;
- static export, to disk and to zip.

**Same in both builds:**
- every status;
- every body, including the 404 and 500 pages, the redirects and the UTF-8 bytes of the file contents;
- the whole static export, byte for byte;
- the logged exceptions.

**Different (headers only):**
- `Server` is gone.
- Dynamic pages have a `Content-Length` instead of chunked encoding.
- Static files:
  - They get an `ETag` and `Cache-Control: max-age=0`.
  - `;charset=utf-8` is added to their content types.
  - `.js` is `text/javascript` (Spark: `application/javascript`), and `.ico` is `image/vnd.microsoft.icon` (Spark: `image/x-icon`).
  - The extensionless `monaco/LICENSE` is `text/html` (Spark: `application/octet-stream`); no page requests it.
- `/monaco-config/{id}` is `application/javascript;charset=utf-8` (Spark: no charset).
- Redirects have a content type (their body stays empty).
- Path traversal is still rejected with 400, but by Jetty 12's error page.

**Docker MCP setup** (`scripts/mcp-wrapper-template.sh`): needs no change. The check used the installed distribution with `REFACTORINGMINER_WEBDIFF_BIND_HOST=0.0.0.0` and three stdio MCP sessions as separate processes:
- Two sessions served their own diffs on ports 6785 and 6786 at the same time, listening on all interfaces.
- A session that asked for a port another session held got an "already in use" error and kept running; it then served on 6787.
- A second diff in the same session replaced the first on its port.
- No port stayed open after the sessions closed.
- The jar is still `RefactoringMiner-DockerBuild.jar`, which the script's orphan cleanup matches.

`docker/native/` (GraalVM native image, not built by the Docker workflow) names Jetty 9 classes and would need new configuration files to be used.

**Fat jar.** The shadow jar gives the same responses, served from inside the jar. Only the `ETag` values change, because they depend on file times. The colliding service files of the shadow jar are Jetty's `ee10.webapp.Configuration` services, which are only used to deploy web applications, not by Javalin.

## Tests

- `WebDiffServerTest` (new, 19 tests) checks the HTTP contract:
  - Each page must equal what its view renders.
  - Statuses, content types, redirects, error pages and HEAD responses.
  - Static files must equal the classpath resources, and path traversal must be rejected.
  - Quit, disabled and enabled; a restart on the same port; the public host.
  - Merge-parent switching over HTTP.

  The 15 tests that need only one server also pass on the Spark build, with the constants written out. The other 4 start a second server, which Spark's singleton cannot do.
- `WebExporterTest.exportedPagesAreTheServedPagesWithRelativeLinks` (new) checks the static export:
  - Each exported page must be the served page with its links made relative.
  - Each exported resource must be its source.
  - Each relative link must name an exported file.
- The existing tests pass: `WebDiffTest`, `WebExporterTest`, `DirectoryDiffViewTest`, `SinglePageViewViewedFilesTest`, `WebDiffBrowserLauncherTest`, `GitHistoryRefactoringMinerImplMergeCommitTest`.

## Leftovers

Exporter issues that were there with Spark too, fixed after the migration:
- The exporter prefixed fragments and `javascript:` links like file paths, i.e., `../../#` on the disabled Prev and Next buttons, `../#collapseRefactorings` on the list page and `../../../javascript:history.back()` on the Back button of deleted and added files, a broken link in the export. They now stay as they are, as on the live pages.
- `favicon.ico` was not routed to `resources/`, so the exported list and single-page view linked to a missing favicon.

The link check of `WebExporterTest` has no exceptions since.

Other changes:
- A port in use now throws `JavalinBindException` from `start()`. Spark logged the error and exited the JVM.
