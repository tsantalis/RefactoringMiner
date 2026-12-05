package org.refactoringminer.astDiff.graph.cluster.representation;

import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import javax.annotation.Nullable;
import java.util.*;
import org.refactoringminer.astDiff.graph.cluster.representation.PartWindows.PartWindow;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation.DiffLinks;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation.Presented;

// A dependency printed for code of the unit or for a change another chapter presents, with the links of the diffs
// presenting it
final class DependencyRenderer {
  private final Map<Node, DiffNode> allChangeDiffNodes;
  private final Map<Node, Presented> presented;
  private final UnitDependencies dependencies;
  // The diffs of the unit in printing order, and the diff of the unit presenting each of its changes
  private final List<DiffNode> diffNodes;
  private final Map<Node, DiffNode> changeDiffNodes;
  private final Set<Graph<Node, Edge>> graphs;
  // The chapter printing the dependencies, and the diffs presenting the changes of other chapters by id, whose links the
  // dependencies presenting their changes carry (see linksOf)
  private final int chapter;
  private final Map<String, Presented> presentedById = new HashMap<>();
  // The changes of other chapters the unit prints as dependencies, those printed so far, and the chapters presenting them
  private final List<DiffNode> printedChangeDependencies;
  private final Set<DiffNode> renderedChangeDependencies = new HashSet<>();
  private final Set<Integer> reliedChapters;

  DependencyRenderer(Map<Node, DiffNode> allChangeDiffNodes, Map<Node, Presented> presented, UnitDependencies dependencies,
                     List<DiffNode> diffNodes, Map<Node, DiffNode> changeDiffNodes, Set<Graph<Node, Edge>> graphs, int chapter,
                     List<DiffNode> printedChangeDependencies, Set<Integer> reliedChapters) {
    this.allChangeDiffNodes = allChangeDiffNodes;
    this.presented = presented;
    this.dependencies = dependencies;
    this.diffNodes = diffNodes;
    this.changeDiffNodes = changeDiffNodes;
    this.graphs = graphs;
    this.chapter = chapter;
    presented.values().forEach(diff -> presentedById.putIfAbsent(diff.id(), diff));
    this.printedChangeDependencies = printedChangeDependencies;
    this.reliedChapters = reliedChapters;
  }

  // A dependency changed by another unit is shown as the diff presenting that change there, once for all
  // of its changes the unit relies on, with the links of the diffs presenting it (see linksOf)
  void render(List<String> rendered, Node dependency, List<Node> dependencyNodes, List<DiffLink> usedIds) {
    DiffNode changeDependency = allChangeDiffNodes.get(dependency);
    if (changeDependency == null) {
      rendered.add(dependency(dependency.getContextString(), servedIds(dependencyNodes), usedIds,
              dependency.getDeclaration().dependencyContent()));
      return;
    }

    if (!renderedChangeDependencies.add(changeDependency)) {
      return;
    }

    // The diffs presenting those changes in their chapters, which a comment on how this chapter works with them names
    Set<String> presentingIds = presentingIds(changeDependency);
    // The changes of another chapter its diff presents together read as one dependency: the blocks of a member read in
    // one diff of their chapter (see UnitPrinter#joinParts), but each is a change of its own here, and apart each printed
    // the frame of the member again around its few lines (four dependencies on run of es_123290, each with its doc
    // comment and signature, for the four lines of the test's chapter relying on the diff of chapter 1)
    List<DiffNode> group = new ArrayList<>(List.of(changeDependency));
    if (!presentingIds.isEmpty()) {
      for (DiffNode other : printedChangeDependencies) {
        if (!group.contains(other) && !renderedChangeDependencies.contains(other) && presentingIds(other).equals(presentingIds)) {
          group.add(other);
        }
      }
    }
    renderedChangeDependencies.addAll(group);

    if (group.size() > 1 && renderParts(rendered, group, presentingIds)) {
      return;
    }
    // A change relied on as a whole reads by its diff: the pieces read each as they would alone
    for (DiffNode member : group) {
      Set<String> memberIds = presentingIds(member);
      if (!renderParts(rendered, List.of(member), memberIds)) {
        SortedSet<Integer> all = PartWindows.allLines(member);
        rendered.add(dependency(memberIds, presentingChapters(List.of(member)), member.getLocation().toString(),
                servedIds(Diffs.changesOf(member)), List.of(),
                PartWindows.renderWindow(member.getDiffLines(), all, List.of(), List.of(), Map.of()),
                linksOf(memberIds, printsSide(member.getDiffLines(), all, '-'), printsSide(member.getDiffLines(), all, '+'))));
        reliedChapters.addAll(presentingChapters(List.of(member)));
      }
    }
  }

  // The chapter reads the declarations its diffs use of the change, as they are after it, where it uses no more of it:
  // the whole change is reviewed in its own chapter, and printed here it buries the diffs relying on a part of it (a
  // new class of 190 lines before the 25-line diff creating an instance of it). False when the diffs rely on the change
  // as a whole, or its parts would print no less than its diffs
  private boolean renderParts(List<String> rendered, List<DiffNode> group, Set<String> presentingIds) {
    List<Node> usedParts = UsedParts.usedParts(group, allChangeDiffNodes, dependencies, graphs);
    if (usedParts == null) {
      usedParts = UsedParts.reliedStatements(group, allChangeDiffNodes, dependencies);
    }
    if (usedParts == null) {
      return false;
    }
    Set<Integer> presentingChapters = presentingChapters(group);
    List<String> servedIds = servedIds(Diffs.changesOf(group));
    // Each part reads as the window of the diff presenting it (see PartWindows#partWindow), the parts of one diff at one
    // location in one window, so the declarations of a rename read as the removed and the added line of one dependency; a
    // part no diff of the group prints reads as its code (see PartWindows#partCode)
    Map<WindowKey, PartWindow> windows = new LinkedHashMap<>();
    List<Object> entries = new ArrayList<>();
    // The diffs as the chapters reviewing the changes print them, the blocks of a member joined into one (see
    // UnitPrinter#joinParts)
    List<DiffNode> printed = new ArrayList<>();
    for (Node change : Diffs.changesOf(group)) {
      Presented diff = presented.get(change);
      if (diff != null && diff.diff() != null && !printed.contains(diff.diff())) {
        printed.add(diff.diff());
      }
    }
    for (Node part : usedParts) {
      PartWindow window = PartWindows.partWindow(part, group, printed.isEmpty() ? group : printed);
      if (window == null) {
        entries.add(part);
        continue;
      }
      WindowKey key = new WindowKey(window.diff().getId(), window.location());
      PartWindow existing = windows.get(key);
      if (existing == null) {
        windows.put(key, window);
        entries.add(key);
      } else {
        existing.lines().addAll(window.lines());
        existing.leading().putAll(window.leading());
        existing.trailing().putAll(window.trailing());
        existing.briefs().putAll(window.briefs());
      }
    }
    List<String> parts = new ArrayList<>();
    int partsLines = 0;
    for (Object entry : entries) {
      String body;
      if (entry instanceof Node part) {
        body = PartWindows.markedContent(part, group);
        parts.add(dependency(presentingIds, presentingChapters, part.getContextString(), servedIds, List.of(), body,
                linksOf(presentingIds, part.isSrc(), !part.isSrc())));
      } else {
        PartWindow window = windows.get((WindowKey) entry);
        body = PartWindows.renderWindow(window);
        Set<String> windowIds = presentingIds(window.diff());
        parts.add(dependency(windowIds, presentingChapters(List.of(window.diff())), window.location().toString(), servedIds, List.of(), body,
                linksOf(windowIds, printsSide(window.diff().getDiffLines(), window.lines(), '-'),
                        printsSide(window.diff().getDiffLines(), window.lines(), '+'))));
      }
      partsLines += body.split("\n").length;
    }
    if (partsLines >= group.stream().mapToInt(member -> member.getDiffLines().size()).sum()) {
      return false;
    }
    rendered.addAll(parts);
    reliedChapters.addAll(presentingChapters);
    return true;
  }

  // The window of a diff at a location, which the parts of one diff at one location share
  private record WindowKey(String diffId, CodeLocation location) {
  }

  // The ids of the diffs of the unit relying on the nodes, in printing order
  private List<String> servedIds(Collection<Node> nodes) {
    return Diffs.getOrderedIds(Diffs.servedDiffNodes(nodes, dependencies, changeDiffNodes), diffNodes);
  }

  // The links of the diffs presenting a change of another chapter, as their chapters print them, for the lines a
  // dependency prints of that change: moved_to where it prints lines of the old revision, moved_from where it prints lines
  // of the new one, relies_on whatever it prints. Without them a removed half of a move or of a replacement read as code
  // taken out (es_107224: `-globalOptionsBuilder.encoder(this.encoder);` of build, whose diff relies on transferOptions now
  // setting the encoder, and the removed randomization of the encoder in randomHighlighterBuilder, moved to
  // setRandomCommonOptions, both read by the chapter of the new check comparing the encoders as if build no longer set
  // the encoder and no test randomized it); a small model takes such a removal at its word, a large one has to turn to
  // the chapter named to rebuild what the diff there says in one attribute. An id of the chapter itself reads bare, one of
  // any other chapter with that chapter. None when the chapters are printed for the first time (see
  // RawRepresentation#withLinks); while they are planned, the links of the narrative printed as one chapter, each naming
  // another chapter (see RawRepresentation#withPlannedLinks), so a chapter is measured with them
  @Nullable
  private DiffLinks linksOf(Set<String> presentingIds, boolean oldLines, boolean newLines) {
    List<DiffLink> movedTo = new ArrayList<>();
    List<DiffLink> movedFrom = new ArrayList<>();
    List<DiffLink> reliesOn = new ArrayList<>();
    for (String id : presentingIds) {
      Presented diff = presentedById.get(id);
      if (diff == null || diff.links() == null) {
        continue;
      }
      // While the chapters are planned every chapter number stands for any: a link counts as naming another chapter
      int reading = diff.links().unplaced() ? -1 : chapter;
      if (oldLines) {
        diff.links().movedTo().forEach(link -> addLink(movedTo, link, diff.chapter(), reading));
      }
      if (newLines) {
        diff.links().movedFrom().forEach(link -> addLink(movedFrom, link, diff.chapter(), reading));
      }
      diff.links().reliesOn().forEach(link -> addLink(reliesOn, link, diff.chapter(), reading));
    }
    return movedTo.isEmpty() && movedFrom.isEmpty() && reliesOn.isEmpty() ? null : new DiffLinks(movedTo, movedFrom, reliesOn, false);
  }

  // A link of a diff of chapter `of` as the given chapter reads it
  private static void addLink(List<DiffLink> links, DiffLink link, int of, int chapter) {
    int linked = link.chapter() != null ? link.chapter() : of;
    DiffLink read = new DiffLink(link.id(), linked == chapter ? null : linked);
    if (!links.contains(read)) {
      links.add(read);
    }
  }

  // Whether the selected lines of a diff hold a line of the given marker
  private static boolean printsSide(List<DiffNode.DiffLine> lines, SortedSet<Integer> selected, char marker) {
    return selected.stream().anyMatch(line -> lines.get(line).prefix() == marker);
  }

  // The chapters of the diffs presenting the changes of the diffs
  private Set<Integer> presentingChapters(List<DiffNode> group) {
    Set<Integer> chapters = new TreeSet<>();
    for (Node change : Diffs.changesOf(group)) {
      Presented diff = presented.get(change);
      if (diff != null) {
        chapters.add(diff.chapter());
      }
    }
    return chapters;
  }

  // The ids of the diffs presenting the changes of a diff in their chapters
  private Set<String> presentingIds(DiffNode diffNode) {
    Set<String> ids = new LinkedHashSet<>();
    for (Node change : Diffs.changesOf(diffNode)) {
      Presented diff = presented.get(change);
      if (diff != null) {
        ids.add(diff.id());
      }
    }
    return ids;
  }

  private static String dependency(String location, List<String> servedIds, List<DiffLink> usedIds, String body) {
    return dependency(Set.of(), Set.of(), location, servedIds, usedIds, body, null);
  }

  private static String dependency(Set<String> diffIds, Set<Integer> chapters, String location, List<String> servedIds,
                                   List<DiffLink> usedIds, String body, @Nullable DiffLinks links) {
    StringBuilder sb = new StringBuilder("<dependency");

    if (!diffIds.isEmpty()) {
      sb.append(" diff=\"").append(String.join(", ", diffIds)).append("\"");
      sb.append(" chapter=\"").append(String.join(", ", chapters.stream().map(String::valueOf).toList())).append("\"");
    }

    if (!location.isEmpty()) {
      sb.append(" location=\"").append(location).append("\"");
    }
    if (links != null && !links.movedFrom().isEmpty()) {
      sb.append(" moved_from=\"").append(DiffNode.joined(links.movedFrom())).append("\"");
    }
    if (links != null && !links.movedTo().isEmpty()) {
      sb.append(" moved_to=\"").append(DiffNode.joined(links.movedTo())).append("\"");
    }
    if (!servedIds.isEmpty()) {
      sb.append(" serves=\"").append(String.join(", ", servedIds)).append("\"");
    }
    if (links != null && !links.reliesOn().isEmpty()) {
      sb.append(" relies_on=\"").append(DiffNode.joined(links.reliesOn())).append("\"");
    }
    if (!usedIds.isEmpty()) {
      sb.append(" uses=\"").append(DiffNode.joined(usedIds)).append("\"");
    }
    sb.append(">\n").append(body).append("\n</dependency>");

    return sb.toString();
  }
}
