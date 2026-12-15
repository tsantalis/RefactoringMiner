package org.refactoringminer.astDiff.utils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Compares the trees of {@link CSharpTreeGenerator} with the trees of tree-sitter-c-sharp 0.24 on a corpus.
 * The tree-sitter trees come from a dump made by src/test/resources/tree-sitter/csharp-dump.c, in the format of {@link CSharpTreeGenerator#dump(String)}.
 * <p>
 * The switch sections of the tree-sitter trees are changed to hold only their labels, as the trees of the generator (see labelOnlySwitchSections).
 * Each file is counted as identical, as differing only in known tree-sitter misparses (the subtrees are skipped on both sides),
 * as differing first in the placement of a #if group (a deliberate deviation, see isDirectivePlacement),
 * as having tree-sitter ERROR/MISSING nodes, or as different. The different files are grouped by their first difference, with a sample each.
 * Not a unit test: run with {@code ./gradlew csharpTreeSitterComparison -PtreeSitterDump=tree-sitter.txt [-Preport=report.txt]}.
 */
public class CSharpTreeSitterComparison {
	//tree-sitter misparses, as pairs of the tree-sitter node type and ours at the same depth:
	//a constant pattern takes the rest of an && or || chain, a * b is a pointer declaration,
	//postfix operators bind over prefix, binary, cast and await expressions, not binds looser than and/or,
	//positional patterns are tuple constants, ..a.b is a range
	private static final Set<String> MISPARSES = Set.of("is_pattern_expression|binary_expression", "is_pattern_expression|conditional_expression",
			"declaration_expression|binary_expression", "invocation_expression|prefix_unary_expression", "invocation_expression|binary_expression",
			"invocation_expression|cast_expression", "invocation_expression|await_expression",
			"conditional_access_expression|binary_expression", "conditional_access_expression|prefix_unary_expression",
			"conditional_access_expression|cast_expression", "conditional_access_expression|member_access_expression",
			"conditional_access_expression|identifier", "conditional_access_expression|await_expression",
			"member_access_expression|binary_expression", "member_access_expression|cast_expression", "member_access_expression|prefix_unary_expression",
			"element_access_expression|prefix_unary_expression", "element_access_expression|cast_expression",
			"negated_pattern|and_pattern", "negated_pattern|or_pattern", "constant_pattern|recursive_pattern", "expression_element|spread_element",
			//a deliberate deviation: a params parameter, which has no node in tree-sitter, is a parameter node, as the model has a parameter there
			"params|parameter", "attribute_list|parameter");

	public static void main(String[] args) throws IOException {
		Path dump = Paths.get(args[0]);
		Path report = Paths.get(args.length > 1 && !args[1].isEmpty() ? args[1] : "csharp-tree-comparison.txt");
		Map<String, Integer> buckets = new HashMap<>();
		Map<String, String> samples = new HashMap<>();
		List<String> exceptions = new ArrayList<>();
		List<String> uncovered = new ArrayList<>();
		int files = 0, same = 0, misparseOnly = 0, directivePlacement = 0, different = 0, treeSitterErrors = 0;
		try(BufferedReader reader = Files.newBufferedReader(dump, StandardCharsets.UTF_8)) {
			String line = reader.readLine();
			while(line != null) {
				String file = line.substring("FILE ".length());
				List<String> lines = new ArrayList<>();
				line = reader.readLine();
				while(line != null && !line.startsWith("FILE ")) {
					lines.add(line);
					line = reader.readLine();
				}
				files++;
				List<String> expected = labelOnlySwitchSections(lines);
				String[] actual;
				try {
					String content = Files.readString(Paths.get(file), StandardCharsets.UTF_8);
					actual = CSharpTreeGenerator.dump(content).split("\n");
					String gap = uncoveredText(content, actual);
					if(gap != null) {
						uncovered.add(file + ": " + gap);
					}
				}
				catch(Exception | StackOverflowError e) {
					exceptions.add(file + " " + e + "\n    " + String.join("\n    ", Arrays.stream(e.getStackTrace()).limit(6).map(String::valueOf).toList()));
					continue;
				}
				int[] difference = new int[2];
				boolean misparse = compare(expected, actual, difference);
				if(difference[0] < 0) {
					if(misparse) {
						misparseOnly++;
					}
					else {
						same++;
					}
				}
				else if(hasErrors(expected)) {
					treeSitterErrors++;
				}
				else if(isDirectivePlacement(expected, actual, difference[0], difference[1])) {
					directivePlacement++;
				}
				else {
					different++;
					int i = difference[0], j = difference[1];
					String key = "tree-sitter " + shape(i < expected.size() ? expected.get(i) : null) + "  |  ours " + shape(j < actual.length ? actual[j] : null);
					buckets.merge(key, 1, Integer::sum);
					samples.computeIfAbsent(key, k -> sample(file, expected, actual, i, j));
				}
			}
		}
		try(PrintWriter writer = new PrintWriter(report.toFile(), StandardCharsets.UTF_8)) {
			String summary = String.format("files %d identical %d misparse-only %d directive-placement %d different %d tree-sitter-errors %d exceptions %d text-not-in-leaves %d",
					files, same, misparseOnly, directivePlacement, different, treeSitterErrors, exceptions.size(), uncovered.size());
			System.out.println(summary);
			writer.println(summary);
			writer.println();
			exceptions.forEach(writer::println);
			if(!uncovered.isEmpty()) {
				writer.println("files whose leaves do not cover the text:");
				uncovered.forEach(writer::println);
				writer.println();
			}
			buckets.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue())
					.forEach(entry -> writer.printf("%d  %s%n%s%n", entry.getValue(), entry.getKey(), samples.get(entry.getKey())));
		}
		System.out.println("report: " + report.toAbsolutePath());
	}

	//walks both dumps in order and skips the subtrees of known misparses on both sides;
	//difference gets the indices of the first other difference, or -1, and the result says whether a misparse was skipped
	private static boolean compare(List<String> expected, String[] actual, int[] difference) {
		int i = 0, j = 0;
		boolean misparse = false;
		while(i < expected.size() && j < actual.length) {
			if(isFormatText(actual, j)) {
				//a deliberate deviation: tree-sitter has no node for the format text of an interpolation
				j++;
				continue;
			}
			if(isSemicolonAfterBody(actual, j) && !expected.get(i).equals(actual[j])) {
				//a deliberate deviation: the ; after a type body, i.e., enum E { A };, is a leaf of the declaration, tree-sitter hides it
				j++;
				continue;
			}
			if(expected.get(i).equals(actual[j])) {
				i++;
				j++;
				continue;
			}
			int docEnd = documentationComment(expected, i, actual[j]);
			if(docEnd > i) {
				//a deliberate deviation: the consecutive /// lines of a documentation comment are one comment, tree-sitter has one per line
				i = docEnd;
				j++;
				continue;
			}
			String[] e = expected.get(i).split(" ", 5), a = actual[j].split(" ", 5);
			if(!MISPARSES.contains(e[1] + "|" + a[1]) || !e[0].equals(a[0])) {
				break;
			}
			misparse = true;
			int depth = Integer.parseInt(e[0]);
			//when the misparsed node has another range, the rest of its parent differs too
			int skip = e[2].equals(a[2]) && e[3].equals(a[3]) ? depth : depth - 1;
			for(i++; i < expected.size() && depth(expected.get(i)) > skip; i++);
			for(j++; j < actual.length && depth(actual[j]) > skip; j++);
		}
		while(j < actual.length && (isFormatText(actual, j) || isSemicolonAfterBody(actual, j))) {
			j++;
		}
		boolean done = i == expected.size() && j == actual.length;
		difference[0] = done ? -1 : i;
		difference[1] = done ? -1 : j;
		return misparse;
	}

	//the first text outside whitespace that no leaf of our tree covers, or that two leaves cover
	private static String uncoveredText(String content, String[] lines) {
		int[] coverage = new int[content.length()];
		for(String line : lines) {
			String[] parts = line.split(" ", 5);
			if(parts.length == 5) {
				for(int k = Integer.parseInt(parts[2]); k < Integer.parseInt(parts[3]); k++) {
					coverage[k]++;
				}
			}
		}
		for(int k = 0; k < content.length(); k++) {
			char c = content.charAt(k);
			if(coverage[k] != 1 && !Character.isWhitespace(c) && !Character.isSpaceChar(c) && c != '\uFEFF') {
				return "offset " + k + " covered " + coverage[k] + " times: " + content.substring(Math.max(0, k - 20), Math.min(content.length(), k + 20)).replace("\n", "\\n").replace("\r", "\\r");
			}
		}
		return null;
	}

	//a deliberate deviation: the switch_section of CSharpTreeGenerator holds only its label, and its statements follow it in the switch_body,
	//as in the RefactoringMiner model; the tree-sitter dump is changed the same way, moving the nodes after the : of each section up a level
	static List<String> labelOnlySwitchSections(List<String> lines) {
		List<String> result = new ArrayList<>(lines.size());
		int i = 0;
		while(i < lines.size()) {
			String[] parts = lines.get(i).split(" ", 5);
			if(!parts[1].equals("switch_section")) {
				result.add(lines.get(i));
				i++;
				continue;
			}
			int depth = Integer.parseInt(parts[0]);
			int end = i + 1;
			while(end < lines.size() && depth(lines.get(end)) > depth) {
				end++;
			}
			//the : ending the label, a child of the section
			int colon = -1;
			for(int k = i + 1; k < end && colon < 0; k++) {
				String[] child = lines.get(k).split(" ", 5);
				if(Integer.parseInt(child[0]) == depth + 1 && child[1].equals(":")) {
					colon = k;
				}
			}
			if(colon < 0) {
				result.add(lines.get(i));
				i++;
				continue;
			}
			String colonEnd = lines.get(colon).split(" ", 5)[3];
			result.add(parts[0] + " " + parts[1] + " " + parts[2] + " " + colonEnd);
			for(int k = i + 1; k <= colon; k++) {
				result.add(lines.get(k));
			}
			//the statements, one level up, whose own sections are changed too
			List<String> statements = new ArrayList<>();
			for(int k = colon + 1; k < end; k++) {
				String line = lines.get(k);
				int space = line.indexOf(' ');
				statements.add((Integer.parseInt(line.substring(0, space)) - 1) + line.substring(space));
			}
			result.addAll(labelOnlySwitchSections(statements));
			i = end;
		}
		return result;
	}

	//the ; after the body of a declaration, i.e., the ; of enum E { A };, whose previous sibling is the body and which is the last child
	private static boolean isSemicolonAfterBody(String[] lines, int j) {
		String[] line = lines[j].split(" ", 3);
		if(!line[1].equals(";")) {
			return false;
		}
		int depth = Integer.parseInt(line[0]);
		if(j + 1 < lines.length && Integer.parseInt(lines[j + 1].split(" ", 2)[0]) >= depth) {
			return false;
		}
		for(int k = j - 1; k >= 0; k--) {
			String[] previous = lines[k].split(" ", 3);
			int previousDepth = Integer.parseInt(previous[0]);
			if(previousDepth < depth) {
				return false;
			}
			if(previousDepth == depth) {
				return previous[1].equals("declaration_list") || previous[1].equals("enum_member_declaration_list");
			}
		}
		return false;
	}

	private static boolean isFormatText(String[] lines, int j) {
		return j >= 2 && lines[j].split(" ", 3)[1].equals("string_content") && lines[j - 2].split(" ", 3)[1].equals("interpolation_format_clause");
	}

	private static boolean hasErrors(List<String> lines) {
		for(String line : lines) {
			String type = line.split(" ", 3)[1];
			if(type.equals("ERROR") || type.startsWith("MISSING:")) {
				return true;
			}
		}
		return false;
	}

	//a deliberate deviation: a #if group at the edge of a declaration, of its attribute lists or of an else clause is not a node of ours;
	//its code stays in the declaration or statement and its directives are preproc_call nodes, as in the C++ trees,
	//so the trees differ from the first directive on, where ours has a preproc_call or tree-sitter a node holding the group
	private static boolean isDirectivePlacement(List<String> expected, String[] actual, int i, int j) {
		if(j < actual.length && actual[j].split(" ", 3)[1].equals("preproc_call")) {
			return true;
		}
		if(i >= expected.size()) {
			return false;
		}
		int depth = depth(expected.get(i));
		for(int k = i; k < expected.size() && (k == i || depth(expected.get(k)) > depth); k++) {
			if(expected.get(k).split(" ", 3)[1].startsWith("preproc_if")) {
				return true;
			}
		}
		return false;
	}

	//the index after the tree-sitter /// comments, starting at i, that our documentation comment covers exactly, or -1
	private static int documentationComment(List<String> expected, int i, String actual) {
		String[] a = actual.split(" ", 5);
		if(!a[1].equals("comment") || a.length < 5 || !a[4].startsWith("///")) {
			return -1;
		}
		int k = i;
		for(; k < expected.size(); k++) {
			String[] e = expected.get(k).split(" ", 5);
			if(!e[0].equals(a[0]) || !e[1].equals("comment") || e.length < 5 || !e[4].startsWith("///") ||
					(k == i && !e[2].equals(a[2])) || Integer.parseInt(e[3]) > Integer.parseInt(a[3])) {
				break;
			}
		}
		return k > i + 1 && expected.get(k - 1).split(" ", 5)[3].equals(a[3]) ? k : -1;
	}

	private static int depth(String line) {
		return Integer.parseInt(line.substring(0, line.indexOf(' ')));
	}

	private static String shape(String line) {
		if(line == null) {
			return "<end>";
		}
		String[] parts = line.split(" ", 3);
		return parts[0] + " " + parts[1];
	}

	private static String sample(String file, List<String> expected, String[] actual, int i, int j) {
		StringBuilder sb = new StringBuilder(file + ":" + (i + 1) + "\n");
		for(int k = -4; k < 4; k++) {
			String e = i + k >= 0 && i + k < expected.size() ? expected.get(i + k) : "";
			String a = j + k >= 0 && j + k < actual.length ? actual[j + k] : "";
			sb.append(String.format("   %-60s %s%n", cut(e), cut(a)));
		}
		return sb.toString();
	}

	private static String cut(String s) {
		return s.length() > 58 ? s.substring(0, 58) : s;
	}
}
