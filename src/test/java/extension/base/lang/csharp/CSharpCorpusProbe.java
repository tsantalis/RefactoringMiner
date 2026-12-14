package extension.base.lang.csharp;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.antlr.v4.runtime.BailErrorStrategy;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.DefaultErrorStrategy;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.atn.PredictionMode;
import org.antlr.v4.runtime.misc.ParseCancellationException;

import extension.base.Utf16CharStream;

/**
 * Parses the C# files of the pinned corpus (src/test/resources/csharp-corpus.txt) with the vendored C# grammar,
 * and reports per repository the files with syntax errors, the files that need the LL fallback, the parsing speed,
 * and the text in inactive #if branches. Not a unit test: it clones the repositories (shallow, at the pinned commits).
 * <p>
 * Run with {@code ./gradlew csharpCorpusProbe [-PcorpusDir=tmp/csharp-corpus] [-Prepos=jellyfin,ShareX]}.
 * The error details are written to {@code <corpusDir>/report.txt}.
 */
public class CSharpCorpusProbe {
	private static final Path CORPUS_LIST = Paths.get("src/test/resources/csharp-corpus.txt");

	record Repository(String name, String sha) {
		String directoryName() {
			return name.substring(name.indexOf('/') + 1);
		}
	}

	record FileResult(Path file, List<String> errors, boolean llFallback, int tokens, long nanos, long skippedChars, int chars) {}

	public static void main(String[] args) throws Exception {
		Path corpusDir = Paths.get(args.length > 0 && !args[0].isEmpty() ? args[0] : "tmp/csharp-corpus");
		List<String> selected = args.length > 1 && !args[1].isEmpty() ? List.of(args[1].split(",")) : List.of();
		Files.createDirectories(corpusDir);
		List<Repository> repositories = readCorpusList(CORPUS_LIST).stream()
				.filter(r -> selected.isEmpty() || selected.contains(r.directoryName()) || selected.contains(r.name()))
				.collect(Collectors.toList());
		StringBuilder report = new StringBuilder();
		System.out.println(String.format(Locale.ROOT, "%-24s %7s %7s %7s %10s %8s %9s %9s", "repository", "files", "errors", "LL", "tokens", "sec", "Mtok/s", "skipped"));
		for (Repository repository : repositories) {
			Path checkout = checkout(corpusDir, repository);
			List<Path> files = csharpFiles(checkout);
			//warm-up, so that the JIT does not count in the first repository
			for (int i = 0; i < Math.min(200, files.size()); i++) {
				parse(Files.readString(files.get(i), StandardCharsets.UTF_8));
			}
			int withErrors = 0, llFallbacks = 0;
			long tokens = 0, nanos = 0, skipped = 0, chars = 0;
			FileResult slowest = null;
			for (Path file : files) {
				FileResult result = parse(file, Files.readString(file, StandardCharsets.UTF_8));
				tokens += result.tokens();
				nanos += result.nanos();
				skipped += result.skippedChars();
				chars += result.chars();
				if (result.llFallback()) {
					llFallbacks++;
				}
				if (!result.errors().isEmpty()) {
					withErrors++;
					report.append(checkout.relativize(file)).append(" (").append(repository.name()).append(")\n");
					for (String error : result.errors()) {
						report.append("  ").append(error).append('\n');
					}
				}
				if (slowest == null || result.nanos() > slowest.nanos()) {
					slowest = result;
				}
			}
			double seconds = nanos / 1e9;
			System.out.println(String.format(Locale.ROOT, "%-24s %7d %7d %7d %10d %8.2f %9.2f %8.2f%%", repository.directoryName(), files.size(), withErrors,
					llFallbacks, tokens, seconds, tokens / seconds / 1e6, chars == 0 ? 0.0 : 100.0 * skipped / chars));
			if (slowest != null) {
				System.out.println(String.format(Locale.ROOT, "%-24s slowest file %d ms: %s", "", slowest.nanos() / 1_000_000, checkout.relativize(slowest.file())));
			}
		}
		Path reportFile = corpusDir.resolve("report.txt");
		Files.writeString(reportFile, report.toString(), StandardCharsets.UTF_8);
		System.out.println("Syntax errors written to " + reportFile);
	}

	static List<Repository> readCorpusList(Path list) throws IOException {
		List<Repository> repositories = new ArrayList<>();
		for (String line : Files.readAllLines(list, StandardCharsets.UTF_8)) {
			String trimmed = line.trim();
			if (trimmed.isEmpty() || trimmed.startsWith("#")) {
				continue;
			}
			String[] fields = trimmed.split("\\s+");
			repositories.add(new Repository(fields[0], fields[1]));
		}
		return repositories;
	}

	//a shallow checkout of the pinned commit, fetched only when the directory is not already at it
	private static Path checkout(Path corpusDir, Repository repository) throws IOException, InterruptedException {
		Path directory = corpusDir.resolve(repository.directoryName());
		if (Files.isDirectory(directory.resolve(".git")) && repository.sha().equals(git(directory, "rev-parse", "HEAD"))) {
			return directory;
		}
		Files.createDirectories(directory);
		if (!Files.isDirectory(directory.resolve(".git"))) {
			git(directory, "init", "-q");
			git(directory, "remote", "add", "origin", "https://github.com/" + repository.name() + ".git");
		}
		System.out.println("Fetching " + repository.name() + " at " + repository.sha());
		git(directory, "fetch", "-q", "--depth", "1", "origin", repository.sha());
		git(directory, "checkout", "-q", "--force", "FETCH_HEAD");
		return directory;
	}

	private static String git(Path directory, String... arguments) throws IOException, InterruptedException {
		List<String> command = new ArrayList<>();
		command.add("git");
		command.addAll(List.of(arguments));
		Process process = new ProcessBuilder(command).directory(directory.toFile()).redirectErrorStream(true).start();
		String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
		if (process.waitFor() != 0) {
			throw new IOException(String.join(" ", command) + " failed in " + directory + ": " + output);
		}
		return output;
	}

	private static List<Path> csharpFiles(Path checkout) throws IOException {
		try (Stream<Path> stream = Files.walk(checkout)) {
			return stream.filter(p -> p.toString().endsWith(".cs") && !p.toString().contains("/.git/") && Files.isRegularFile(p))
					.sorted().collect(Collectors.toList());
		}
	}

	private static void parse(String content) {
		parse(null, content);
	}

	//SLL prediction first, and LL only when SLL fails, as the grammar's benchmarks do
	static FileResult parse(Path file, String content) {
		long start = System.nanoTime();
		List<String> errors = new ArrayList<>();
		BaseErrorListener listener = new BaseErrorListener() {
			@Override
			public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
				errors.add(line + ":" + charPositionInLine + " " + msg);
			}
		};
		CSharpLexer lexer = new CSharpLexer(new Utf16CharStream(content));
		lexer.removeErrorListeners();
		lexer.addErrorListener(listener);
		CommonTokenStream tokens = new CommonTokenStream(lexer);
		CSharpParser parser = new CSharpParser(tokens);
		parser.removeErrorListeners();
		parser.getInterpreter().setPredictionMode(PredictionMode.SLL);
		parser.setErrorHandler(new BailErrorStrategy());
		boolean llFallback = false;
		try {
			parser.compilation_unit();
		}
		catch (ParseCancellationException e) {
			llFallback = true;
			tokens.seek(0);
			parser.reset();
			parser.addErrorListener(listener);
			parser.setErrorHandler(new DefaultErrorStrategy());
			parser.getInterpreter().setPredictionMode(PredictionMode.LL);
			parser.compilation_unit();
		}
		long nanos = System.nanoTime() - start;
		int defaultChannelTokens = 0;
		long skippedChars = 0;
		for (Token token : tokens.getTokens()) {
			if (token.getChannel() == Token.DEFAULT_CHANNEL && token.getType() != Token.EOF) {
				defaultChannelTokens++;
			}
			else if (token.getType() == CSharpLexer.SKIPPED_SECTION) {
				skippedChars += token.getStopIndex() - token.getStartIndex() + 1;
			}
		}
		return new FileResult(file, errors, llFallback, defaultChannelTokens, nanos, skippedChars, content.length());
	}
}
