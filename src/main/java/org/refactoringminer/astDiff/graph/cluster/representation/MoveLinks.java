package org.refactoringminer.astDiff.graph.cluster.representation;

import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import java.util.*;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation.Presented;

// The links of code moving between diffs (moved_to, moved_from), and the lines a place left reads where the code arrived
final class MoveLinks {
  // Code leaving a diff for another links the two by moved_to and moved_from, whichever elements and chapters present them:
  // a member too large for one chapter reads as its members (Narrator#byMember), and code moved from one member into
  // others reads with the members it arrives in (MergeGroup#memberUnits), so the place it left and the places it reached
  // may lie in other chapters, where the link names the chapter (es_123926: the old migrateSingleIndex, whose code the
  // rewrite moves into migrateResource and the new migrateSingleIndex). Without the link, the removed lines of the place
  // left read as code the change deletes, and the code arriving as code it adds
  static void linkMoves(List<DiffNode> diffNodes, Map<Node, DiffNode> changeDiffNodes, Map<Node, DiffNode> allChangeDiffNodes,
                                Map<Node, Presented> presented, Set<Graph<Node, Edge>> graphs) {
    for (DiffNode diffNode : diffNodes) {
      diffNode.setMovedTo(movedIds(diffNode, diffNode.getSrcChanges(), true, diffNodes, changeDiffNodes, allChangeDiffNodes, presented, graphs));
      diffNode.setMovedFrom(movedIds(diffNode, diffNode.getDstChanges(), false, diffNodes, changeDiffNodes, allChangeDiffNodes, presented,
              graphs));
    }
  }

  // Code that left for a place whose diff reads it against the lines it left (see MovedOrigins#movedOrigin, MovedOrigins#memberOrigins) reads
  // those lines once, there, against what they became: the diff of the place it left prints a removed line of ... for
  // them and names that diff by moved_to. Printed again in full, a reviewer read the same old code twice and compared
  // two copies of it to find that nothing differs, and a small model may take the removal for a second change of its
  // own: the methods es_107224 pulls up into AbstractHighlighterBuilder printed their 38 old lines once against their
  // new ones and again as removed from HighlightBuilder, the old body of HttpVersion#valueOf(String), which netty_14187
  // moves into the new valueOf(String, boolean), printed whole above the delegation replacing it. What the diff of
  // the place left then shows is what a reviewer judges there: what leaves (a member leaving whole by its signature and
  // its last line, as a member moved as it is reads, see ElementBlocks#movedAsIsBlocks), what stays and what replaces it, and the
  // lines the diff where the code arrived does not print, which are read here alone. A run of fewer than three such
  // lines stays, as a line of ... would stand for no less (see SideMerger#collapseHidden). The lines are those the diff where the
  // code arrived prints with their line of the revision before, as unchanged lines or removed on the way: lines it
  // leaves out as ... are read here
  static void elideReadWhereArrived(List<DiffNode> diffNodes, Map<Node, DiffNode> changeDiffNodes,
                                            Map<Node, DiffNode> allChangeDiffNodes, Set<Graph<Node, Edge>> graphs) {
    for (DiffNode diffNode : diffNodes) {
      if (diffNode.getSrcPath() == null) {
        continue;
      }
      // A diff reading code against the lines it left is one of code arriving alone: it removes nothing of its own, so
      // the lines of the revision before it prints are all of the place the code left
      Set<Integer> readThere = new HashSet<>();
      for (Node change : diffNode.getSrcChanges()) {
        for (Graph<Node, Edge> graph : graphs) {
          if (!graph.containsVertex(change)) {
            continue;
          }
          for (Node counterpart : change.getMappingTargets(graph)) {
            DiffNode arriving = changeDiffNodes.containsKey(counterpart) ? changeDiffNodes.get(counterpart) : allChangeDiffNodes.get(counterpart);
            if (arriving == null || arriving == diffNode || !arriving.getSrcChanges().isEmpty()) {
              continue;
            }
            for (DiffNode.DiffLine line : arriving.getDiffLines()) {
              if (line.prefix() != '+' && line.srcLine() > 0) {
                readThere.add(line.srcLine());
              }
            }
          }
        }
      }
      if (readThere.isEmpty()) {
        continue;
      }

      // A member leaving whole reads from its signature on, as a member moved as it is does: its doc comment and its
      // annotations read where it arrived, above the signature they belong to
      Set<Integer> kept = new HashSet<>();
      Set<Integer> dropped = new HashSet<>();
      for (Node change : diffNode.getSrcChanges()) {
        int[] header = ElementBlocks.headerLines(change);
        if (header == null) {
          continue;
        }
        TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(change.getTree(), change.getFileContent());
        for (int line = range.startLine(); line < header[0]; line++) {
          if (readThere.contains(line)) {
            dropped.add(line);
          }
        }
        for (int line = header[0]; line <= header[1]; line++) {
          kept.add(line);
        }
        if (Node.closesCode(change.getTree(), change.getFileContent())) {
          kept.add(range.endLine());
        }
      }

      List<DiffNode.DiffLine> lines = diffNode.getDiffLines();
      List<DiffNode.DiffLine> elided = new ArrayList<>();
      for (int i = 0; i < lines.size(); ) {
        if (lines.get(i).prefix() == '-' && dropped.contains(lines.get(i).srcLine())) {
          i++;
          continue;
        }
        if (!readWhereArrived(lines.get(i), readThere, kept)) {
          elided.add(lines.get(i++));
          continue;
        }
        int end = i;
        while (end < lines.size() && !dropped.contains(lines.get(end).srcLine()) && (readWhereArrived(lines.get(end), readThere, kept)
                || lines.get(end).prefix() == '-' && lines.get(end).text().isBlank())) {
          end++;
        }
        // Blank lines closing the run part it from what follows, as they did
        int last = end;
        while (last > i && lines.get(last - 1).text().isBlank()) {
          last--;
        }
        List<DiffNode.DiffLine> run = lines.subList(i, last);
        List<DiffNode.DiffLine> nonBlank = run.stream().filter(line -> !line.text().isBlank()).toList();
        if (nonBlank.size() < 3) {
          elided.addAll(run);
        } else {
          String first = nonBlank.get(0).text();
          elided.add(new DiffNode.DiffLine('-', FileLines.ellipsis(first)));
        }
        elided.addAll(lines.subList(last, end));
        i = end;
      }
      if (elided.size() < lines.size()) {
        diffNode.setDiffLines(elided);
      }
    }
  }

  private static boolean readWhereArrived(DiffNode.DiffLine line, Set<Integer> readThere, Set<Integer> kept) {
    return line.prefix() == '-' && line.srcLine() > 0 && readThere.contains(line.srcLine()) && !kept.contains(line.srcLine())
            && !line.text().isBlank();
  }

  // The diffs the code of the changes is mapped to on the other side, those of the unit in their order, then those of
  // other chapters, each naming its chapter
  // TODO: a tree of the revision after mapped from trees of two file diffs, as the header of a class merged from two
  //  classes, joins the diff of one of them alone, so the other reads without its side after (its location names the
  //  class before alone, DiffLocation#of) and links moved_to the first, though nothing moves between them (netty_14031)
  private static List<DiffLink> movedIds(DiffNode diffNode, Collection<Node> changes, boolean forward, List<DiffNode> diffNodes,
                                       Map<Node, DiffNode> changeDiffNodes, Map<Node, DiffNode> allChangeDiffNodes,
                                       Map<Node, Presented> presented, Set<Graph<Node, Edge>> graphs) {
    Set<DiffNode> local = new HashSet<>();
    TreeMap<Integer, Set<String>> elsewhere = new TreeMap<>();
    Set<String> unplaced = new TreeSet<>();
    for (Node change : changes) {
      for (Graph<Node, Edge> graph : graphs) {
        if (!graph.containsVertex(change)) {
          continue;
        }
        for (Node counterpart : forward ? change.getMappingTargets(graph) : change.getMappingSources(graph)) {
          DiffNode counterpartDiff = changeDiffNodes.get(counterpart);
          if (counterpartDiff != null) {
            if (counterpartDiff != diffNode) {
              local.add(counterpartDiff);
            }
            continue;
          }
          DiffNode otherDiff = allChangeDiffNodes.get(counterpart);
          if (otherDiff == null) {
            continue;
          }
          Presented other = presented.get(counterpart);
          if (other == null) {
            // the chapters are not known yet: the unit is being measured
            unplaced.add(otherDiff.getPromptId());
          } else {
            elsewhere.computeIfAbsent(other.chapter(), chapter -> new TreeSet<>()).add(other.id());
          }
        }
      }
    }
    List<DiffLink> ids = new ArrayList<>(Diffs.getOrderedIds(local, diffNodes).stream().map(DiffLink::local).toList());
    elsewhere.forEach((chapter, chapterIds) -> chapterIds.forEach(id -> ids.add(new DiffLink(id, chapter))));
    unplaced.forEach(id -> ids.add(DiffLink.local(id)));
    return ids.isEmpty() ? null : ids;
  }
}
