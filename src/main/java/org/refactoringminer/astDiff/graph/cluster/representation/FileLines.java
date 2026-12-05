package org.refactoringminer.astDiff.graph.cluster.representation;

import org.refactoringminer.astDiff.graph.Node;
import org.refactoringminer.astDiff.utils.IdentityWeakCache;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import java.util.*;
import java.util.stream.IntStream;

// The lines of the content of a file, numbered from 1 as the lines of a diff are, by the offsets they start at
final class FileLines {
  // For each content, the offsets its lines start at, and its lines: the files of a unit are read again for every unit
  // printed, as the many a chapter is measured as while it is planned (see ChapterPlanner)
  private static final IdentityWeakCache<String, List<Integer>> LINE_STARTS = new IdentityWeakCache<>();
  private static final IdentityWeakCache<String, String[]> LINES = new IdentityWeakCache<>();

  // The offsets the lines of the content start at, the first line's first
  static List<Integer> lineStarts(String content) {
    return LINE_STARTS.get(content, FileLines::computeLineStarts);
  }

  private static List<Integer> computeLineStarts(String content) {
    List<Integer> lineStarts = new ArrayList<>(List.of(0));
    for (int i = 0; i < content.length(); i++) {
      if (content.charAt(i) == '\n') {
        lineStarts.add(i + 1);
      }
    }
    return List.copyOf(lineStarts);
  }

  // The lines of the content, the line numbered n at index n - 1; shared, so never changed
  static String[] lines(String content) {
    return LINES.get(content, key -> key.split("\n", -1));
  }

  // The index of the line holding the offset, among the lines starting at the given offsets
  static int lineOf(List<Integer> lineStarts, int offset) {
    int index = Collections.binarySearch(lineStarts, offset);
    return index >= 0 ? index : -index - 2;
  }

  // The number of the line of the content holding the offset
  static int lineAt(String content, int offset) {
    return lineOf(lineStarts(content), offset) + 1;
  }

  // The lines from the one holding the first offset to the one holding the second
  static IntStream span(String content, int from, int to) {
    return IntStream.rangeClosed(lineAt(content, from), lineAt(content, to));
  }

  // The lines of a body of code from one offset to another but its first and last: a lambda or an anonymous class read by
  // them
  static IntStream interior(String content, int from, int to) {
    return IntStream.range(lineAt(content, from) + 1, lineAt(content, to));
  }

  // The lines of parts of the content, as ranges of offsets, without the lines within the hidden bodies but their first
  // and last: a lambda or an anonymous class within that code reads by them, as in a usage
  static TreeSet<Integer> partLines(String content, List<int[]> parts, List<int[]> hidden) {
    TreeSet<Integer> lines = new TreeSet<>();
    for (int[] part : parts) {
      span(content, part[0], Math.max(part[0], part[1])).forEach(lines::add);
    }
    for (int[] body : hidden) {
      interior(content, body[0], body[1]).forEach(lines::remove);
    }
    return lines;
  }

  // The comments of the file of the node by their first and last lines; with owning, only those holding all of their
  // lines (see ownsItsLines)
  static List<int[]> commentLines(Node node, boolean owning) {
    String content = node.getFileContent();
    return node.getFileComments().stream().filter(comment -> !owning || ownsItsLines(content, comment))
            .map(comment -> lineSpan(content, comment[0], comment[1])).toList();
  }

  // Whether the comment (its first and last offsets) is all its lines hold
  private static boolean ownsItsLines(String content, int[] comment) {
    List<Integer> lineStarts = lineStarts(content);
    int firstLine = lineOf(lineStarts, comment[0]);
    int lastLine = lineOf(lineStarts, comment[1]);
    int lineEnd = lastLine + 1 < lineStarts.size() ? lineStarts.get(lastLine + 1) - 1 : content.length();
    return content.substring(lineStarts.get(firstLine), comment[0]).isBlank()
            && content.substring(Math.min(comment[1] + 1, lineEnd), lineEnd).isBlank();
  }

  // The first and last lines of the code from one offset to another
  static int[] lineSpan(String content, int from, int to) {
    return new int[]{lineAt(content, from), lineAt(content, to)};
  }

  static void addLines(Set<Integer> lines, TreeUtilFunctions.LineRange range) {
    addLines(lines, range.startLine(), range.endLine());
  }

  static void addLines(Set<Integer> lines, int from, int to) {
    for (int line = from; line <= to; line++) {
      lines.add(line);
    }
  }

  // The first line holding code from one line to another, the last excluded
  static OptionalInt firstCodeLine(String[] lines, int from, int to) {
    return IntStream.range(from, to).filter(line -> !lines[line - 1].isBlank()).findFirst();
  }

  // The whitespace a line starts with
  static String indentation(String line) {
    return line.substring(0, line.length() - line.stripLeading().length());
  }

  // A line of ... standing for code left out, at the indentation of the first line of that code
  static String ellipsis(String firstLine) {
    return indentation(firstLine) + "...";
  }
}
