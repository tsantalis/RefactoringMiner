package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.tree.Tree;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.graph.cluster.traverse.NarrativeElement;
import javax.annotation.Nullable;
import java.util.*;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation.Presented;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation.UsageIndex;

// What a unit relies on of the changes other chapters present: by links the order of the narrative does not follow,
// by the usages its diffs show, and by unchanged code printed as a dependency bridging them
final class CrossChapterReliance {
  // The changes of earlier chapters the mains of the unit rely on by a relation the order of the narrative does not
  // follow (see Node#getShownReliance), by main: a change reads such a change of an earlier chapter as it reads any
  // change of an earlier chapter it relies on, as a dependency of its chapter naming the diff and the chapter presenting
  // it, which serves it (es_113613: AVLTreeDigest#close, releasing the summary its constructor creates, read in the
  // chapter after the constructor with no sign of it, so a reviewer of the close did not see that what it releases is
  // what the changed constructor reserves). A change of a later chapter is named by the diff, as relies_on in that
  // chapter (see represent); one of the unit, by the links of the diffs. While the chapters are being planned, every
  // change stands for a diff of one chapter number (see Narrator#anyPresented), and each such change outside the unit
  // counts, as it may read in an earlier chapter: the chapter is measured with the dependency it may print. One that
  // reads in a later chapter prints as a link only, so it makes the chapter shorter than planned, as the parts a chapter
  // joins do (see Narrator#anyPresented): the planner may part changes that would have fit one chapter, by the few lines
  // of a write
  static Map<Node, Set<Node>> shownSides(List<NarrativeElement> elements, Map<Node, DiffNode> allChangeDiffNodes,
                                                 Map<Node, Presented> presented, int length) {
    Set<Node> mains = Diffs.mainsOf(elements);
    if (mains.stream().allMatch(main -> main.getShownReliance().isEmpty())) {
      return Map.of();
    }
    Set<Node> own = RawRepresentation.changeDiffNodes(elements, length).keySet();
    int chapter = Diffs.chapterOf(own, presented);
    Map<Node, Set<Node>> shownSides = new HashMap<>();
    for (Node main : mains) {
      for (Node used : main.getShownReliance()) {
        Presented other = presented.get(used);
        if (own.contains(used) || mains.contains(used) || !allChangeDiffNodes.containsKey(used) || other == null || other.chapter() > chapter) {
          continue;
        }
        shownSides.computeIfAbsent(main, key -> new LinkedHashSet<>()).add(used);
      }
    }
    return shownSides;
  }

  // The usages of changes that a diff of another chapter shows, by the lines each diff shows in its chapter (see
  // Presented#shown): a diff of the unit showing a usage of a change of an earlier chapter relies on that change for the
  // declarations the usage uses (earlier: main of the showing diff -> change -> those declarations, none for the change as
  // a whole), one of a later chapter names it by relies_on (later: main -> chapter -> ids); and the diffs of other
  // chapters, whose shown usages the unit does not print as unchanged code (showing). In one chapter the diff showing a
  // usage is served by the diffs it uses (see Usages#usageBlocks); in chapters it may read in another chapter than the change it
  // uses, which printed the code of the diff, new lines and all, as an unchanged usage: the rewritten finally of
  // readComplete in netty_14818, its double doBeginReadNow() included, five times in the chapters of readComplete0 (3,930
  // of 24,202 tokens), a reviewer taking it for behaviour the change keeps or judging it again in each, while the diff of
  // readComplete named none of the readComplete0 changes its unchanged call runs. While the chapters are planned every
  // change outside the unit may read in an earlier chapter, so a usage of it a diff of the unit shows counts as the
  // dependency it may print, by the lines the diff shows alone (see ownShownLines), as the changes a main relies on by
  // links do (see shownSides); usages of the unit's changes other chapters show are not known then, and count as printed.
  // None in one chapter
  record UsageReliance(Map<Node, Map<Node, Set<Tree>>> earlier, Map<Node, Map<Integer, Set<String>>> later,
                               List<Presented> showing) {
  }

  // TODO: while the chapters are planned, the usage-shown changes of other elements count as dependencies the chapter
  //  prints, though those planned in a later chapter print as relies_on alone, so chapters are planned larger than they
  //  print and the planner parts or repacks what would fit (the callback cycle of es_123926 in two chapters; netty_14818 in
  //  16 chapters instead of 12, both in chapters.json)
  static UsageReliance usageReliance(List<NarrativeElement> elements, Map<Node, Presented> presented,
                                             @Nullable UsageIndex usageIndex, int length) {
    UsageReliance none = new UsageReliance(Map.of(), Map.of(), List.of());
    if (usageIndex == null || presented.isEmpty()) {
      return none;
    }
    Set<Node> mains = Diffs.mainsOf(elements);
    if (mains.stream().noneMatch(main -> usageIndex.byPath.containsKey(main.getPath()))) {
      return none;
    }
    Map<DiffNode, List<ShownLines>> ownLines = ownShownLines(elements, length);
    Set<Node> own = new HashSet<>();
    ownLines.keySet().forEach(diffNode -> own.addAll(Diffs.changesOf(diffNode)));
    int chapter = Diffs.chapterOf(own, presented);
    boolean planning = own.stream().map(presented::get).filter(Objects::nonNull).allMatch(diff -> diff.shown() == null);
    List<Presented> otherShowing = new ArrayList<>();
    if (!planning) {
      // The diffs of the unit by the lines they show as the chapters were planned, as the other chapters find them
      Map<String, Presented> ownDiffs = new LinkedHashMap<>();
      Map<String, Presented> otherDiffs = new LinkedHashMap<>();
      presented.values().stream().filter(diff -> diff.shown() != null && diff.diff() != null)
              .sorted(Comparator.comparingInt(Presented::chapter).thenComparing(Presented::id))
              .forEach(diff -> (diff.chapter() == chapter ? ownDiffs : otherDiffs).putIfAbsent(diff.id(), diff));
      ownLines = new LinkedHashMap<>();
      for (Presented diff : ownDiffs.values()) {
        ownLines.put(diff.diff(), diff.shown());
      }
      otherShowing.addAll(otherDiffs.values());
    }

    Map<Node, Map<Node, Set<Tree>>> earlier = new LinkedHashMap<>();
    Map<Node, Map<Integer, Set<String>>> later = new LinkedHashMap<>();
    for (Map.Entry<DiffNode, List<ShownLines>> showing : ownLines.entrySet()) {
      Node main = Diffs.changesOf(showing.getKey()).stream().filter(mains::contains).sorted(Node.COMPARATOR).findFirst().orElse(null);
      if (main == null) {
        continue;
      }
      Set<String> paths = new TreeSet<>();
      showing.getValue().forEach(lines -> paths.add(lines.path()));
      for (String path : paths) {
        for (UsageIndex.UsageEdge usageEdge : usageIndex.byPath.getOrDefault(path, List.of())) {
          Node used = usageEdge.used();
          if (own.contains(used) || !ShownLines.usageWithinLines(usageEdge.usage(), showing.getValue())) {
            continue;
          }
          Presented usedDiff = presented.get(used);
          if (usedDiff == null || !planning && usedDiff.chapter() == chapter) {
            continue;
          }
          if (!planning && usedDiff.chapter() > chapter) {
            later.computeIfAbsent(main, key -> new TreeMap<>()).computeIfAbsent(usedDiff.chapter(), key -> new TreeSet<>())
                    .add(usedDiff.id());
            continue;
          }
          // No code named stands for the change as a whole, which the dependency then prints as its diff
          Map<Node, Set<Tree>> sides = earlier.computeIfAbsent(main, key -> new LinkedHashMap<>());
          Set<Tree> parts = sides.get(used);
          Set<Tree> usedTrees = usedTrees(used, usageEdge.edge());
          if (usedTrees == null) {
            sides.put(used, Set.of());
          } else if (parts == null) {
            sides.put(used, new LinkedHashSet<>(usedTrees));
          } else if (!parts.isEmpty()) {
            parts.addAll(usedTrees);
          }
        }
      }
    }
    return new UsageReliance(earlier, later, otherShowing);
  }

  // The code of a change of an earlier chapter that a usage a diff shows uses, as the dependency naming it prints it: the
  // declarations the relation names; a name within a body read as the statement holding it, and code the relation names
  // apart from the change (the field a write of it writes) as the statement of the change, as the write of a
  // field a change reads by links is (see Node#getShownReliedParts), not as the bare name (`readId` alone printed for the
  // `readId = 0;` of netty_14818 that an unchanged assert reads); a type the relation names no declaration of read by its
  // header, as the types the edits rely on for what they are, not as the whole change (a new class of 986 tokens in
  // es_123926 for the two getters the diffs call). Null for the change as a whole
  @Nullable
  private static Set<Tree> usedTrees(Node used, Edge edge) {
    RMInfo usedRM = used.getRM();
    Tree ownStatement = usedRM.operation() != null && usedRM.declaredOperation() == null ? usedRM.statementTree() : null;
    if (edge.getUsedParts() == null) {
      return usedRM.declaredClass() != null ? Set.of(used.getTree()) : ownStatement != null ? Set.of(ownStatement) : null;
    }
    Tree tree = used.getTree();
    Set<Tree> trees = new LinkedHashSet<>();
    for (Tree part : edge.getUsedParts()) {
      // A declaration holding the change (the method of an edited statement) reads as it is, by its signature and the
      // lines the change touches; code lying apart from the change reads as the statement of the change
      if (part.getEndPos() <= tree.getPos() || tree.getEndPos() <= part.getPos()) {
        if (ownStatement == null) {
          return null;
        }
        trees.add(ownStatement);
        continue;
      }
      RMInfo partRM = used.part(part).getRM();
      trees.add(partRM.operation() != null && partRM.declaredOperation() == null && partRM.statementTree() != null
              ? partRM.statementTree() : part);
    }
    return trees;
  }

  // The lines each diff of the elements shows, read without the dependencies of the unit (as RawRepresentation#changeDiffNodes reads them)
  private static Map<DiffNode, List<ShownLines>> ownShownLines(List<NarrativeElement> elements, int length) {
    Map<DiffNode, List<ShownLines>> shown = new LinkedHashMap<>();
    ElementBlocks.ownDiffBlocks(elements, length).forEach(diffBlock -> shown.put(diffBlock.diffNode(), diffBlock.shownLines()));
    return shown;
  }

  // The diffs of the unit whose changes unchanged code printed as a dependency uses, making it a bridge between them and
  // the diffs it serves (see DerivedRelations#processBridges)
  static Set<DiffNode> bridgedDiffNodes(List<Node> dependencyNodes, Set<Graph<Node, Edge>> graphs,
                                                Map<Node, DiffNode> changeDiffNodes) {
    Set<DiffNode> bridged = new HashSet<>();
    for (Graph<Node, Edge> graph : graphs) {
      for (Node dependencyNode : dependencyNodes) {
        if (!graph.containsVertex(dependencyNode)) {
          continue;
        }
        for (Edge edge : graph.incomingEdgesOf(dependencyNode)) {
          DiffNode used = changeDiffNodes.get(graph.getEdgeSource(edge));
          if (edge.getType().equals(EdgeType.DEF_USE) && used != null) {
            bridged.add(used);
          }
        }
      }
    }
    return bridged;
  }

  // The diffs of other chapters whose changes unchanged code printed as a dependency uses, by chapter: the dependency
  // bridges them to the diffs it serves as it does the diffs of the unit (see bridgedDiffNodes), and names them by uses
  // with their chapter, as relies_on and moved_to do. Unnamed, tryClose of rocketmq_8685 read in chapter 4 at 2000 tokens
  // with no sign that the channelFuture it compares is the one reconnect, changed in chapter 2, now replaces, and the
  // getters of es_106531 returning the lists the changed constructors fill named none of those constructors
  static TreeMap<Integer, Set<String>> otherBridged(List<Node> dependencyNodes, Set<Graph<Node, Edge>> graphs,
                                                            Map<Node, DiffNode> changeDiffNodes, Map<Node, Presented> presented,
                                                            int chapter) {
    TreeMap<Integer, Set<String>> bridged = new TreeMap<>();
    for (Graph<Node, Edge> graph : graphs) {
      for (Node dependencyNode : dependencyNodes) {
        if (!graph.containsVertex(dependencyNode)) {
          continue;
        }
        for (Edge edge : graph.incomingEdgesOf(dependencyNode)) {
          Node source = graph.getEdgeSource(edge);
          Presented other = presented.get(source);
          // While the chapters are planned every change stands for a diff of a chapter of any number (see
          // Narrator#anyPresented), so a change outside the unit counts as one of another chapter, as a link of the diff
          // presenting it does (see DependencyRenderer#linksOf): measured without it, a chapter at the edge of the budget went over it once
          // printed (es_107987 chapter 1, 4998 tokens planned, 5005 printed by one `uses="#ZFBRB in chapter 2"`)
          boolean planned = other != null && other.links() != null && other.links().unplaced();
          if (edge.getType().equals(EdgeType.DEF_USE) && !changeDiffNodes.containsKey(source) && other != null
                  && (other.chapter() != chapter || planned) && chapter != -1) {
            bridged.computeIfAbsent(other.chapter(), key -> new TreeSet<>()).add(other.id());
          }
        }
      }
    }
    return bridged;
  }
}
