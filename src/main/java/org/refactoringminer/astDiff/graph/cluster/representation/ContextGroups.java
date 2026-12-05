package org.refactoringminer.astDiff.graph.cluster.representation;

import gr.uom.java.xmi.LocationInfo;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import javax.annotation.Nullable;
import java.util.*;

// The changes of an element grouped by the context printing them
final class ContextGroups {
  // The changes of a location context are printed with nothing around them, so each is printed apart from the others
  // unless no code lies between them, and a change updated in place is printed with its counterpart. Changes sharing a
  // line are printed together, as each would print that line
  static Set<Map<Node, Set<Node>>> isolateLocationContexts(Set<Map<Node, Set<Node>>> groups, Graph<Node, Edge> graph) {
    Set<Map<Node, Set<Node>>> isolated = new HashSet<>();
    List<Map<Node, Set<Node>>> located = new ArrayList<>();
    Map<Node, Node> changesContexts = new LinkedHashMap<>();
    for (Map<Node, Set<Node>> group : groups) {
      if (group.keySet().stream().noneMatch(context -> context.getNodeType().equals(NodeType.LOCATION_CONTEXT))) {
        Map<Node, Set<Node>> header = headerDeclarations(group, graph);
        if (header == null) {
          isolated.add(group);
          continue;
        }
        group = header;
      }

      for (Map.Entry<Node, Set<Node>> context : group.entrySet()) {
        for (Node change : context.getValue()) {
          changesContexts.put(change, context.getKey());
        }
      }
    }

    Set<Node> grouped = new HashSet<>();
    // The changes of the header of a declaration print together, with the lines declaring it
    Map<Node, Map<Node, Set<Node>>> headers = new LinkedHashMap<>();
    for (Map.Entry<Node, Node> changeContext : changesContexts.entrySet()) {
      Node context = changeContext.getValue();
      if (MergeGroup.headerChild(changeContext.getKey().getTree(), context) == null) {
        continue;
      }

      List<Node> sources = context.isSrc() ? List.of() : context.getMappingSources(graph);
      Node type = sources.isEmpty() ? context : sources.get(0);
      headers.computeIfAbsent(type, header -> new HashMap<>()).computeIfAbsent(context, side -> new HashSet<>())
              .add(changeContext.getKey());
      grouped.add(changeContext.getKey());
    }
    located.addAll(headers.values());

    List<Node> alone = new ArrayList<>();
    for (Map.Entry<Node, Node> changeContext : changesContexts.entrySet()) {
      Node change = changeContext.getKey();
      if (!grouped.add(change)) {
        continue;
      }

      Node counterpart = updatedCounterpart(change, changesContexts.keySet(), graph);
      if (counterpart == null || !grouped.add(counterpart)) {
        alone.add(change);
        continue;
      }

      Map<Node, Set<Node>> changeGroup = new HashMap<>();
      changeGroup.put(changeContext.getValue(), new HashSet<>(Set.of(change)));
      changeGroup.computeIfAbsent(changesContexts.get(counterpart), context -> new HashSet<>()).add(counterpart);
      located.add(changeGroup);
    }

    List<Node> sorted = MergeGroup.sortNodes(new HashSet<>(alone));
    List<Node> run = new ArrayList<>();
    for (Node change : sorted) {
      if (!run.isEmpty() && !isAdjacent(run.get(run.size() - 1), change, changesContexts, graph)) {
        located.add(new HashMap<>(Map.of(changesContexts.get(run.get(0)), new HashSet<>(run))));
        run = new ArrayList<>();
      }
      run.add(change);
    }
    if (!run.isEmpty()) {
      located.add(new HashMap<>(Map.of(changesContexts.get(run.get(0)), new HashSet<>(run))));
    }

    // The changes of a declaration sharing a line with changes printed at a location, as a field whose comment moved onto
    // its line, are printed there with them: the line reads once, with every change of it
    List<Map<Node, Set<Node>>> merged = mergeMovesWithin(mergeSharingLines(located), graph);
    for (Map<Node, Set<Node>> group : new ArrayList<>(isolated)) {
      Map<Node, Set<Node>> sharing = merged.stream().filter(other -> shareLine(group, other)).findFirst().orElse(null);
      Map<Node, Set<Node>> relocated = sharing == null ? null : relocate(group, sharing);
      if (relocated != null) {
        isolated.remove(group);
        located.add(relocated);
        merged = mergeSharingLines(located);
      }
    }
    isolated.addAll(merged);
    return isolated;
  }

  // Code moved within one location, as fields reordered in their class, reads as one diff with the code it left: apart,
  // the diff of the old lines and the one of the new lines each print the lines of the other, so a line reads as removed
  // twice, or as removed and unchanged
  private static List<Map<Node, Set<Node>>> mergeMovesWithin(List<Map<Node, Set<Node>>> groups, Graph<Node, Edge> graph) {
    List<Map<Node, Set<Node>>> merged = new ArrayList<>(groups);
    boolean widened = true;
    while (widened) {
      widened = false;
      search:
      for (Map<Node, Set<Node>> group : merged) {
        for (Map<Node, Set<Node>> other : merged) {
          if (group != other && sameLocation(group, other) && MergeGroup.changesOf(group).stream()
                  .anyMatch(change -> change.getMappingTargets(graph).stream().anyMatch(MergeGroup.changesOf(other)::contains))) {
            merged.remove(other);
            merged.remove(group);
            merged.add(joined(group, other));
            widened = true;
            break search;
          }
        }
      }
    }
    return merged;
  }

  // Whether the location contexts of both groups declare the same type, in either revision
  private static boolean sameLocation(Map<Node, Set<Node>> group, Map<Node, Set<Node>> other) {
    Set<String> types = new HashSet<>();
    for (Node context : group.keySet()) {
      if (!context.getNodeType().equals(NodeType.LOCATION_CONTEXT) || context.getRM().declaredClass() == null) {
        return false;
      }
      types.add(context.getRM().declaredClass().getName());
    }
    for (Node context : other.keySet()) {
      if (!context.getNodeType().equals(NodeType.LOCATION_CONTEXT) || context.getRM().declaredClass() == null
              || !types.contains(context.getRM().declaredClass().getName())) {
        return false;
      }
    }
    return true;
  }

  // The changes of the group by the location contexts of the other group on their sides; none when the other group has
  // no location context on a side the group changes
  @Nullable
  private static Map<Node, Set<Node>> relocate(Map<Node, Set<Node>> group, Map<Node, Set<Node>> other) {
    Map<Node, Set<Node>> relocated = new HashMap<>();
    for (Map.Entry<Node, Set<Node>> context : group.entrySet()) {
      Node location = other.keySet().stream().filter(candidate -> candidate.getNodeType().equals(NodeType.LOCATION_CONTEXT)
              && candidate.getSrcDst().equals(context.getKey().getSrcDst())).findFirst().orElse(null);
      if (location == null) {
        return null;
      }
      relocated.computeIfAbsent(location, key -> new HashSet<>()).addAll(context.getValue());
    }
    return relocated;
  }

  // The changes of a part of the header of a type or a method, as its doc comment or an annotation, are changes of its
  // header, so they are located at the declaration
  @Nullable
  private static Map<Node, Set<Node>> headerDeclarations(Map<Node, Set<Node>> group, Graph<Node, Edge> graph) {
    Map<Node, Set<Node>> declarations = new HashMap<>();
    for (Map.Entry<Node, Set<Node>> context : group.entrySet()) {
      Node part = context.getKey();
      Node declaration = Context.get(graph, part).stream()
              .filter(contextNode -> contextNode.getNodeType().equals(NodeType.LOCATION_CONTEXT)).findFirst().orElse(null);
      if (declaration == null || MergeGroup.headerChild(part.getTree(), declaration) == null) {
        return null;
      }
      declarations.put(declaration, context.getValue());
    }
    return declarations;
  }

  // The changes of the group joined to those of the other, each at the context of its revision in the other, or at its own
  // where the other has none of that revision
  private static Map<Node, Set<Node>> joined(Map<Node, Set<Node>> into, Map<Node, Set<Node>> group) {
    Map<Node, Set<Node>> joined = new HashMap<>(into);
    for (Map.Entry<Node, Set<Node>> context : group.entrySet()) {
      Node sameSide = joined.keySet().stream().filter(candidate -> candidate.getSrcDst().equals(context.getKey().getSrcDst()))
              .findFirst().orElse(context.getKey());
      Set<Node> changes = new HashSet<>(joined.getOrDefault(sameSide, Set.of()));
      changes.addAll(context.getValue());
      joined.put(sameSide, changes);
    }
    return joined;
  }

  private static List<Map<Node, Set<Node>>> mergeSharingLines(List<Map<Node, Set<Node>>> groups) {
    List<Map<Node, Set<Node>>> merged = new ArrayList<>();
    for (Map<Node, Set<Node>> group : groups) {
      Map<Node, Set<Node>> merging = group;
      boolean widened = true;
      while (widened) {
        Map<Node, Set<Node>> current = merging;
        Optional<Map<Node, Set<Node>>> sharing = merged.stream().filter(other -> shareLine(current, other)).findFirst();
        widened = sharing.isPresent();
        if (widened) {
          merged.remove(sharing.get());
          merging = joined(sharing.get(), current);
        }
      }
      merged.add(merging);
    }

    return merged;
  }

  // Whether a change of the group and one of the other are printed on one line (see MergeGroup#shareLine)
  private static boolean shareLine(Map<Node, Set<Node>> group, Map<Node, Set<Node>> other) {
    for (Node change : MergeGroup.changesOf(group)) {
      for (Node otherChange : MergeGroup.changesOf(other)) {
        if (MergeGroup.shareLine(change, otherChange)) {
          return true;
        }
      }
    }

    return false;
  }

  // In a file one revision alone holds, the code that is not represented between the changes (the package and the
  // imports) is new or gone with them, so it does not part them. Parts of one change read as one diff whatever lies
  // between them (see DiffSide#changeLines)
  private static boolean isAdjacent(Node previous, Node next, Map<Node, Node> changesContexts, Graph<Node, Edge> graph) {
    Node context = changesContexts.get(previous);
    if (!Diffs.sameFile(previous, next)
            || !context.equals(changesContexts.get(next))) {
      return false;
    }
    if (previous.getWhole() != null && next.getWhole() != null && Diffs.wholeOf(previous) == Diffs.wholeOf(next)) {
      return true;
    }

    String content = previous.getFileContent();
    TreeUtilFunctions.LineRange previousRange = TreeUtilFunctions.getLineRange(previous.getTree(), content);
    TreeUtilFunctions.LineRange nextRange = TreeUtilFunctions.getLineRange(next.getTree(), content);
    if (nextRange.startLine() <= previousRange.endLine()) {
      return true;
    }

    String[] lines = FileLines.lines(content);
    Set<Integer> unrepresented = isWholeFile(context, graph) ? unrepresentedLines(context) : Set.of();
    for (int line = previousRange.endLine() + 1; line < nextRange.startLine(); line++) {
      if (!lines[line - 1].isBlank() && !unrepresented.contains(line)) {
        return false;
      }
    }
    return true;
  }

  // The root of a file only one revision holds
  static boolean isWholeFile(Node context, Graph<Node, Edge> graph) {
    Constants constants = new Constants(context.getPath());
    return constants.isRoot(context.getTree().getType().name)
            && (context.isSrc() ? context.getMappingTargets(graph) : context.getMappingSources(graph)).isEmpty();
  }

  // The last line of the preamble of the file: its license header and the package declaration and the imports RM gives
  // with its classes (see unrepresentedLines), up to the last of them; none for a file RM gives neither in
  //
  // A file added or removed whole reads from the header of its type on. Its preamble tells a reviewer nothing about the
  // code: the license header is the same text in every file of the repository (16 lines in each new file of Apache
  // projects), the package is the path the location names, and the imports are not represented for any other file, as
  // they only link the names of the code to what they name (the class a name binds to is resolved and printed as a
  // dependency where the code relies on it). Printed, the preamble took 1,029 license lines and 1,279 import lines over
  // the 133 whole-file diffs of the 77 oracle cases (rocketmq_8663: each new lock class reads 20 lines before its first
  // member), lines a model of any size has to read past to reach the declaration, and a new file read by other rules
  // than a changed one
  static int preambleEnd(Node root) {
    int end = 0;
    for (LocationInfo part : root.getRM().fileParts()) {
      end = Math.max(end, part.getEndLine());
    }
    return end;
  }

  // The package declaration and the imports of the file. RM gap: RM gives no export statement (TypeScript) and no empty
  // statement of a file, so they do not count as unrepresented
  static Set<Integer> unrepresentedLines(Node root) {
    Set<Integer> lines = new HashSet<>();
    for (LocationInfo part : root.getRM().fileParts()) {
      for (int line = part.getStartLine(); line <= part.getEndLine(); line++) {
        lines.add(line);
      }
    }
    return lines;
  }

  // The only counterpart of a change, when the change stays where it is and its code is updated there
  @Nullable
  private static Node updatedCounterpart(Node change, Set<Node> changes, Graph<Node, Edge> graph) {
    List<Node> counterparts = change.isSrc() ? change.getMappingTargets(graph) : change.getMappingSources(graph);
    if (counterparts.size() != 1) {
      return null;
    }

    Node counterpart = counterparts.get(0);
    List<Node> changeCounterparts = counterpart.isSrc() ? counterpart.getMappingTargets(graph) : counterpart.getMappingSources(graph);
    if (!changes.contains(counterpart) || changeCounterparts.size() != 1
            || !change.getLocation().equals(counterpart.getLocation())
            || change.getTree().isIsomorphicTo(counterpart.getTree())) {
      return null;
    }

    return counterpart;
  }
}
