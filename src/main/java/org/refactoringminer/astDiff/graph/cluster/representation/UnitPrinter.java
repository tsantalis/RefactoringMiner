package org.refactoringminer.astDiff.graph.cluster.representation;

import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.graph.cluster.traverse.NarrativeElement;
import javax.annotation.Nullable;
import java.util.*;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.Block;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.DependencyBlock;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.DiffBlock;
import org.refactoringminer.astDiff.graph.cluster.representation.Blocks.UsageBlock;
import org.refactoringminer.astDiff.graph.cluster.representation.CrossChapterReliance.UsageReliance;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation.Presented;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation.RepresentedUnit;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation.UsageIndex;

// The elements of one chapter printed as one unit: diffs, dependencies and usages in reading order, with their links
final class UnitPrinter {
  private final Map<Node, DiffNode> allChangeDiffNodes;
  private final Map<Node, Presented> presented;
  private final int length;
  // The elements, the parts of one change and the blocks of one member joined (see joinParts), and their graphs
  private final List<NarrativeElement> elements;
  private final Set<Graph<Node, Edge>> graphs;
  private final UsageReliance usageReliance;
  private final UnitDependencies dependencies;
  // The blocks of each element, the diffs of the unit in printing order with their blocks, the diff presenting each change
  // of the unit, and the lines each diff shows
  private final List<List<Block>> elementsBlocks = new ArrayList<>();
  private final List<DiffNode> diffNodes = new ArrayList<>();
  private final List<DiffBlock> diffBlocks = new ArrayList<>();
  private final Map<Node, DiffNode> changeDiffNodes = new HashMap<>();
  private final Map<DiffNode, List<ShownLines>> shownContexts = new HashMap<>();
  // The chapter of the unit, -1 while the chapters are not known
  private final int chapter;
  // The nodes printed as one dependency (see SameCode#sameCodeNodes), and the diffs a diff serves in the place of a
  // dependency or a usage whose code it shows
  private Map<Node, List<Node>> sameCodeNodes;
  private final Map<DiffNode, Set<DiffNode>> showingServes = new HashMap<>();

  // The elements as one chapter, with the usages of the changes of the narrative, which the diffs of other chapters may
  // show (see CrossChapterReliance#usageReliance)
  static RepresentedUnit represent(List<NarrativeElement> elements, Map<Node, DiffNode> allChangeDiffNodes, int length,
                                   Map<Node, Presented> presented, @Nullable UsageIndex usageIndex) {
    return new UnitPrinter(elements, allChangeDiffNodes, length, presented, usageIndex).print();
  }

  private UnitPrinter(List<NarrativeElement> elements, Map<Node, DiffNode> allChangeDiffNodes, int length,
                      Map<Node, Presented> presented, @Nullable UsageIndex usageIndex) {
    this.allChangeDiffNodes = allChangeDiffNodes;
    this.presented = presented;
    this.length = length;
    this.elements = joinParts(elements);
    this.usageReliance = CrossChapterReliance.usageReliance(this.elements, presented, usageIndex, length);
    Map<Node, Set<Node>> unitShownSides = new HashMap<>();
    CrossChapterReliance.shownSides(this.elements, allChangeDiffNodes, presented, length)
            .forEach((main, sides) -> unitShownSides.computeIfAbsent(main, key -> new LinkedHashSet<>()).addAll(sides));
    usageReliance.earlier()
            .forEach((main, sides) -> unitShownSides.computeIfAbsent(main, key -> new LinkedHashSet<>()).addAll(sides.keySet()));
    this.dependencies = new UnitDependencies(this.elements, unitShownSides, usageReliance.earlier());

    this.graphs = Diffs.graphsOf(this.elements);
    for (int i = 0; i < this.elements.size(); i++) {
      elementsBlocks.add(ElementBlocks.elementBlocks(this.elements.get(i), dependencies.localSidesOf(i), length, graphs));
    }

    // Dependencies name the diffs they serve, so every diff of the unit is known before printing
    for (List<Block> elementBlocks : elementsBlocks) {
      for (Block block : elementBlocks) {
        if (block instanceof DiffBlock diffBlock) {
          DiffNode diffNode = diffBlock.diffNode();
          diffNodes.add(diffNode);
          diffBlocks.add(diffBlock);
          Diffs.putChanges(changeDiffNodes, diffNode);
          shownContexts.put(diffNode, diffBlock.shownLines());
        }
      }
    }
    this.chapter = Diffs.chapterOf(Diffs.changesOf(diffNodes), presented);
  }

  private RepresentedUnit print() {
    // The blocks in printing order, global sides before the first element they exist in
    List<Block> ordered = new ArrayList<>();
    for (int i = 0; i < elements.size(); i++) {
      for (Node globalSide : dependencies.globalSidesBefore(i)) {
        ordered.add(new DependencyBlock(globalSide));
      }
      ordered.addAll(elementsBlocks.get(i));
    }

    // A dependency of several nodes, such as one both revisions hold as it is and changes of each rely on, is printed
    // once, where the first of its nodes is
    sameCodeNodes = SameCode.sameCodeNodes(ordered, allChangeDiffNodes);
    List<Block> printed = printedBlocks(ordered);
    Map<DiffNode, List<UsageBlock>> usagesAfter = Usages.usageBlocks(graphs, diffNodes, changeDiffNodes, diffBlocks, printed,
            sameCodeNodes, showingServes, usageReliance.showing());

    MoveLinks.linkMoves(diffNodes, changeDiffNodes, allChangeDiffNodes, presented, graphs);
    MoveLinks.elideReadWhereArrived(diffNodes, changeDiffNodes, allChangeDiffNodes, graphs);
    Map<DiffNode, TreeMap<Integer, Set<String>>> shownLater = linkReliance();

    List<String> rendered = new ArrayList<>();
    Set<Integer> reliedChapters = new TreeSet<>();
    // The later chapters the unit names by relies_on, or by uses (see CrossChapterReliance#otherBridged): they rely on
    // nothing printed here, but the map of each tells that this chapter relies on it (see ChapterMap#chapterMap)
    Set<Integer> namedLater = new TreeSet<>();
    shownLater.values().forEach(laterIds -> namedLater.addAll(laterIds.keySet()));
    // The changes of other chapters the unit prints as dependencies
    List<DiffNode> printedChangeDependencies = printed.stream().filter(block -> block instanceof DependencyBlock)
            .map(block -> allChangeDiffNodes.get(((DependencyBlock) block).dependency())).filter(Objects::nonNull).distinct().toList();
    DependencyRenderer dependencyRenderer = new DependencyRenderer(allChangeDiffNodes, presented, dependencies, diffNodes,
            changeDiffNodes, graphs, chapter, printedChangeDependencies, reliedChapters);
    for (Block block : printed) {
      if (block instanceof DependencyBlock dependencyBlock) {
        Node dependency = dependencyBlock.dependency();
        List<Node> dependencyNodes = sameCodeNodes.getOrDefault(dependency, List.of(dependency));
        List<DiffLink> usedIds = new ArrayList<>(Diffs.getOrderedIds(CrossChapterReliance.bridgedDiffNodes(dependencyNodes, graphs, changeDiffNodes), diffNodes)
                .stream().map(DiffLink::local).toList());
        if (!allChangeDiffNodes.containsKey(dependency)) {
          CrossChapterReliance.otherBridged(dependencyNodes, graphs, changeDiffNodes, presented, chapter).forEach((other, ids) -> {
            ids.forEach(id -> usedIds.add(new DiffLink(id, other)));
            (other < chapter ? reliedChapters : namedLater).add(other);
          });
        }
        dependencyRenderer.render(rendered, dependency, dependencyNodes, usedIds);
      } else if (block instanceof DiffBlock diffBlock) {
        rendered.add(diffBlock.diffNode().render());
        for (UsageBlock usageBlock : usagesAfter.getOrDefault(diffBlock.diffNode(), List.of())) {
          rendered.add(Usages.usage(usageBlock.usages().get(0).getContextString(), Diffs.getOrderedIds(usageBlock.used(), diffNodes),
                  Usages.usageBody(usageBlock.usages())));
        }
      }
    }

    // TODO: show group by indenting in a <sub_chapter>?
    Map<DiffNode, List<ShownLines>> shownLines = new HashMap<>();
    diffBlocks.forEach(diffBlock -> shownLines.put(diffBlock.diffNode(), diffBlock.shownLines()));
    return new RepresentedUnit(String.join("\n", rendered), new LinkedHashSet<>(diffNodes), reliedChapters, namedLater, shownLines);
  }

  // The blocks printed of the ordered ones: every diff, and the dependencies no diff shows and no dependency printed
  // before prints
  private List<Block> printedBlocks(List<Block> ordered) {
    // A dependency whose code a diff printed before already shows is not printed again; that diff serves the
    // diffs relying on it instead
    List<DiffBlock> printedDiffBlocks = new ArrayList<>();
    Set<Node> handledDependencies = new HashSet<>();
    Map<PrintedCode, Node> printedCodes = new HashMap<>();
    List<Block> printed = new ArrayList<>();
    for (Block block : ordered) {
      if (block instanceof DiffBlock diffBlock) {
        printedDiffBlocks.add(diffBlock);
        printed.add(diffBlock);
        continue;
      }

      Node dependency = ((DependencyBlock) block).dependency();
      List<Node> dependencyNodes = sameCodeNodes.getOrDefault(dependency, List.of(dependency));
      if (!handledDependencies.add(dependencyNodes.get(0))) {
        continue;
      }

      if (dependencyNodes.stream().allMatch(this::isApparent)) {
        continue;
      }

      // So is one a diff printed later shows, when that diff still reads before every diff relying on the dependency
      int firstServed = Diffs.servedDiffNodes(dependencyNodes, dependencies, changeDiffNodes).stream().mapToInt(diffNodes::indexOf)
              .min().orElse(-1);
      Optional<DiffBlock> showing = diffBlocks.stream()
              .filter(diffBlock -> printedDiffBlocks.contains(diffBlock) || diffNodes.indexOf(diffBlock.diffNode()) < firstServed)
              .filter(diffBlock -> dependencyNodes.stream().filter(node -> !SameCode.printsWithin(dependencyNodes.get(0), node))
                      .anyMatch(node -> ShownLines.withinLines(node, diffBlock.shownLines())))
              .findFirst();
      if (showing.isPresent()) {
        showingServes.computeIfAbsent(showing.get().diffNode(), diffNode -> new HashSet<>())
                .addAll(Diffs.servedDiffNodes(dependencyNodes, dependencies, changeDiffNodes));
        continue;
      }

      // Unchanged code printed the same at the same location reads as one dependency, such as the variables of one name
      // and type that two loops of a method declare
      if (!allChangeDiffNodes.containsKey(dependencyNodes.get(0))) {
        Node printedSame = printedCodes.putIfAbsent(printedCode(dependencyNodes.get(0)), dependencyNodes.get(0));
        if (printedSame != null) {
          List<Node> printedSameNodes = new ArrayList<>(sameCodeNodes.getOrDefault(printedSame, List.of(printedSame)));
          printedSameNodes.addAll(dependencyNodes);
          sameCodeNodes.put(printedSame, printedSameNodes);
          continue;
        }
      }

      printed.add(new DependencyBlock(dependencyNodes.get(0)));
    }
    return printed;
  }

  // Sets the serves and the relies_on of the diffs of the unit, and gives the ids of the diffs of later chapters each
  // relies on, by chapter. Diffs relying on each other, as the two ends of code moved between methods, cannot each read
  // after the other (see Narrator#orderByReliance): a diff serving one printed before it would send a reviewer following
  // the links backwards against what the specification tells, so the diff printed first says instead that it relies on
  // the later one (relies_on), where a reviewer reading in order needs to know that what it builds upon comes next
  // A change relying on another by a relation the order does not follow (see Node#getShownReliance) is told so by the
  // links alone: the diff using it relies on it as a diff using it anew does, by serves when it reads after it and by
  // relies_on when it reads first
  // A change of a later chapter reads there, so the diff names it by its id and that chapter, as moved_to names where
  // code went. A change of an earlier chapter reads as a dependency serving the diff (see CrossChapterReliance#shownSides)
  private Map<DiffNode, TreeMap<Integer, Set<String>>> linkReliance() {
    Map<DiffNode, Set<DiffNode>> shownServes = new HashMap<>();
    Map<DiffNode, TreeMap<Integer, Set<String>>> shownLater = new HashMap<>();
    Map<DiffNode, Set<String>> shownUnplaced = new HashMap<>();
    for (DiffNode diffNode : diffNodes) {
      for (Node change : Diffs.changesOf(diffNode)) {
        for (Node used : change.getShownReliance()) {
          DiffNode usedDiff = changeDiffNodes.get(used);
          if (usedDiff != null) {
            if (usedDiff != diffNode) {
              shownServes.computeIfAbsent(usedDiff, key -> new HashSet<>()).add(diffNode);
            }
            continue;
          }
          DiffNode otherDiff = allChangeDiffNodes.get(used);
          if (otherDiff == null) {
            continue;
          }
          Presented other = presented.get(used);
          if (other == null) {
            // the chapters are not known yet: the unit is being measured
            shownUnplaced.computeIfAbsent(diffNode, key -> new TreeSet<>()).add(otherDiff.getPromptId());
          } else if (other.chapter() > chapter) {
            shownLater.computeIfAbsent(diffNode, key -> new TreeMap<>()).computeIfAbsent(other.chapter(), key -> new TreeSet<>())
                    .add(other.id());
          }
        }
        // A usage of a change of a later chapter the diff shows (see CrossChapterReliance#usageReliance)
        usageReliance.later().getOrDefault(change, Map.of()).forEach((later, laterIds) -> shownLater
                .computeIfAbsent(diffNode, key -> new TreeMap<>()).computeIfAbsent(later, key -> new TreeSet<>()).addAll(laterIds));
      }
    }
    Map<DiffNode, Set<DiffNode>> reliedLater = new HashMap<>();
    for (DiffNode diffNode : diffNodes) {
      Set<DiffNode> served = Diffs.servedDiffNodes(Diffs.changesOf(diffNode), dependencies, changeDiffNodes);
      served.addAll(showingServes.getOrDefault(diffNode, Set.of()));
      served.addAll(shownServes.getOrDefault(diffNode, Set.of()));
      served.remove(diffNode);
      int index = diffNodes.indexOf(diffNode);
      for (DiffNode earlier : served.stream().filter(other -> diffNodes.indexOf(other) < index).toList()) {
        served.remove(earlier);
        reliedLater.computeIfAbsent(earlier, key -> new HashSet<>()).add(diffNode);
      }
      diffNode.setServes(Diffs.getOrderedIds(served, diffNodes));
    }
    for (DiffNode diffNode : diffNodes) {
      List<DiffLink> reliedIds = new ArrayList<>(Diffs.getOrderedIds(reliedLater.getOrDefault(diffNode, Set.of()), diffNodes)
              .stream().map(DiffLink::local).toList());
      shownLater.getOrDefault(diffNode, new TreeMap<>()).forEach((later, laterIds) -> laterIds.forEach(id -> reliedIds.add(new DiffLink(id, later))));
      shownUnplaced.getOrDefault(diffNode, Set.of()).forEach(id -> reliedIds.add(DiffLink.local(id)));
      if (!reliedIds.isEmpty()) {
        diffNode.setReliesOn(reliedIds);
      }
    }
    return shownLater;
  }

  // Elements of parts of one change read one after the other in a chapter (see Node#piece), as the members of a new
  // class the planner put back together, read as one element, so their parts print as one diff of the change, the parts
  // of other chapters as ... (see DiffSide#changeLines), rather than as a diff per member each naming the class
  private static List<NarrativeElement> joinParts(List<NarrativeElement> elements) {
    List<NarrativeElement> joined = new ArrayList<>();
    Node previousWhole = null;
    // The blocks of a member changed in place read apart (see NarrativeElement#isBlock) print as one diff of the member in a
    // chapter, where the first of them reads, rather than a diff per block each repeating the frame of the member
    Map<CodeLocation, Integer> memberBlocks = new HashMap<>();
    for (NarrativeElement element : elements) {
      Node whole = partsWhole(element);
      CodeLocation member = element.isBlock() ? blockMember(element) : null;
      Integer memberBlock = member == null ? null : memberBlocks.get(member);
      boolean sameGraph = !joined.isEmpty() && joined.get(joined.size() - 1).getGraph() == element.getGraph();
      if (memberBlock != null && joined.get(memberBlock).getGraph() == element.getGraph()) {
        joined.set(memberBlock, joinedWith(joined.get(memberBlock), element));
      } else if (sameGraph && whole != null && whole == previousWhole) {
        joined.add(joinedWith(joined.remove(joined.size() - 1), element));
      } else {
        if (member != null) {
          memberBlocks.put(member, joined.size());
        }
        joined.add(element);
      }
      previousWhole = whole;
    }
    return joined;
  }

  private static NarrativeElement joinedWith(NarrativeElement previous, NarrativeElement element) {
    Map<Node, Set<Node>> mainsToSides = new HashMap<>(previous.getMainsToSides());
    element.getMainsToSides().forEach((main, sides) -> mainsToSides.computeIfAbsent(main, key -> new HashSet<>()).addAll(sides));
    return previous.with(mainsToSides, previous.getGraph());
  }

  // The member all changes of a block element lie in, if one
  @Nullable
  private static CodeLocation blockMember(NarrativeElement element) {
    Set<CodeLocation> members = new HashSet<>();
    for (Node main : element.getMainsToSides().keySet()) {
      members.add(Diffs.wholeOf(main).getLocation());
    }
    return members.size() == 1 ? members.iterator().next() : null;
  }

  // The change all mains of the element are parts of, if any
  @Nullable
  private static Node partsWhole(NarrativeElement element) {
    Node whole = null;
    for (Node main : element.getMainsToSides().keySet()) {
      // The license header of the file, read with its code (see Narrator#withPreambles), is no change of the parts
      if (MergeGroup.isPreambleComment(main)) {
        continue;
      }
      if (main.getWhole() == null || whole != null && Diffs.wholeOf(main) != whole) {
        return null;
      }
      whole = Diffs.wholeOf(main);
    }
    return whole;
  }

  // The code a dependency prints at the location it prints it at
  private record PrintedCode(CodeLocation location, String code) {
  }

  private static PrintedCode printedCode(Node dependency) {
    return new PrintedCode(dependency.getLocation(), dependency.getDeclaration().dependencyContent());
  }

  // Whether every diff relying on the dependency shows its code
  private boolean isApparent(Node dependency) {
    Set<Node> relyingMains = dependencies.relyingMains(dependency);
    if (relyingMains.isEmpty()) {
      return false;
    }

    for (Node main : relyingMains) {
      DiffNode diffNode = changeDiffNodes.get(main);
      if (diffNode == null || !ShownLines.withinLines(dependency, shownContexts.get(diffNode))) {
        return false;
      }
    }

    return true;
  }
}
