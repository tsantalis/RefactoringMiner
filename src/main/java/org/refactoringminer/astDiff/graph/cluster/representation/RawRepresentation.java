package org.refactoringminer.astDiff.graph.cluster.representation;

import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.graph.cluster.traverse.NarrativeElement;
import javax.annotation.Nullable;
import java.util.*;

// The representation of the changes of a pull request read in chapters: the specification a reviewer reads them by, the
// chapters printed from narrative elements, and what the chapters tell of each other
public class RawRepresentation {
  public static String specification() {
    StringBuilder spec = new StringBuilder();

    spec.append("### CHANGE REPRESENTATION\n")
            .append("- The chapter is a set of <diff>, <dependency> and <usage> elements.\n")
            .append("- A <diff> reads as a unified diff, but it is produced from an accurate AST differentiation between two revisions, ")
            .append("which finds edits at expression and statement granularity and reports them at line granularity.\n")
            .append("- Each <diff> presents the construct the edits sit in, not only a fixed number of lines around them, so it begins and ends where that construct does.\n")
            .append("- A <diff> within the body of a member also shows, around that construct, the code deciding whether and how often it runs: ")
            .append("the headers and the ends of the conditionals, loops and catch clauses holding it (an else branch with the condition of its if), the case labels it runs on, ")
            .append("the signature of the member (or the header of the lambda) declaring a parameter it reads, ")
            .append("the start of the try and its catch and finally clauses when it adds a throw within the body of that try, ")
            .append("and the checks before it that leave the member (or the loop) when their condition holds, each by its condition and the first line of its return, throw, break or continue, ")
            .append("or by a call of a method that throws, when the check reads a value the construct reads; a line of ... stands for the lines left out. ")
            .append("A changed condition of an if whose branch always leaves reads with the code after that if, which runs when the condition does not hold. ")
            .append("The code after the construct reading the values it gives its locals is shown too, where those values go. ")
            .append("Diffs of one member sharing those lines read as one diff.\n")
            .append("- A comment a <diff> edits, but a doc comment, shows the paragraphs holding the lines it changes, and the first and last lines of the comment; ")
            .append("a line of ... stands for its other lines.\n")
            .append("- Each <diff> carries id=\"#XXXXX\", which identifies it uniquely within the pull request, and location=\"<file>::<Type>#<member>\", ")
            .append("which reads \"<before> -> <after>\" when the location is changed.\n")
            .append("- For code leaving some blocks and arriving in some others, the corresponding diffs are mutually linked by carrying moved_to and moved_from, ")
            .append("each having a comma-separated list of the ids of the diffs its code moved to or came from; ")
            .append("the id of a diff reviewed in another chapter is followed by \"in chapter N\", the number of that chapter.\n")
            .append("- A <diff> carrying moved_from whose code all came from one place shows it against the lines it left there: ")
            .append("code that arrived as it was reads as unchanged lines, and what changed on the way as removed and added lines. ")
            .append("Code moved as it is, as a member reordered in its class, reads as a diff of the place it left, its signature removed, carrying moved_to, ")
            .append("and a diff of the place it arrived at, its signature as unchanged lines, carrying moved_from; a line of ... stands for its body. ")
            .append("The lines a diff carrying moved_from shows against the lines they left are not shown again in the diff of the place they left: ")
            .append("there a removed line of ... stands for them, a member leaving whole keeping its signature and its last line.\n")
            .append("- A <diff> whose code is relied by other diffs in the chapter carries serves, a comma-separated list of the ids of those relying diffs, which read after it.\n")
            .append("- Diffs relying on each other, as the two ends of code moved between members, cannot each read after the other: ")
            .append("the one printed first carries relies_on, a comma-separated list of the ids of the diffs printed after it that it relies on, ")
            .append("such as a diff reading a field whose writes a later diff changes; the id of a diff of a later chapter is followed by \"in chapter N\".\n")
            .append("- Each <dependency> element provides code outside the chapter's own <diff> elements to resolve references to identifiers in edits, ")
            .append("and the methods and fields giving the values of the locals the edits read anew, ")
            .append("and the types the edits rely on for what they are (the class whose supertype a removed override falls back to, an exception a catch or a throws clause names, with its superclasses), ")
            .append("which read by their header alone, a line of ... standing for their body, ")
            .append("and carries location=\"<file>::<Type>#<member>\" and serves, a comma-separated list of the ids of the diffs in the chapter which rely on it.\n")
            .append("- A <dependency> whose code is changed by the pull request in another chapter carries diff, the ids of the diffs presenting that change, ")
            .append("and chapter, the number of the chapter reviewing them. It shows the declarations of that code the diffs it serves use, as the revision using them holds them (after the change for added lines, before it for removed ones): ")
            .append("a type by its header, a method the change removes by its signature with { ... } for its body, ")
            .append("and a method the change edits by its signature and the lines the change touches, a line of ... standing for the lines left out. ")
            .append("Where they rely on all of it, it shows the change exactly as a <diff> does. ")
            .append("It is reviewed there: here it is the code the diffs it serves build upon. ")
            .append("It also carries the links of the diffs presenting that change, as they read there: moved_to where it shows code the change removes, ")
            .append("moved_from where it shows code the change adds, and relies_on, so code shown as removed tells where it went or what takes its place; ")
            .append("the id of a diff of this chapter reads alone, the id of a diff of any other chapter is followed by \"in chapter N\".\n")
            .append("- A <dependency> whose unchanged code uses code that diffs of the chapter change bridges them to the diffs it serves, which rely on those changes through it, ")
            .append("and carries uses, a comma-separated list of the ids of those diffs. They read before it unless they rely on it themselves; ")
            .append("the id of a diff of another chapter is followed by \"in chapter N\".\n")
            .append("- Each <usage> element shows unchanged code using code that diffs of the chapter change, where those changes take effect, ")
            .append("and carries location=\"<file>::<Type>#<member>\" and uses, a comma-separated list of the ids of those diffs. ")
            .append("It shows the statements of the member using the changed code, with the lines of the code holding them (the signature of the member, ")
            .append("the headers and the ends of the enclosing statements), of the checks before them that leave when their condition holds and bear on what they read, ")
            .append("of the definitions of the values the enclosing conditions read, and of the statements reading the value they keep in a local, a line of ... standing for the lines left out. ")
            .append("Unchanged code a <diff> or a <dependency> already shows is not repeated in a <usage>, but where the <usage> needs it to read. ")
            .append("Code a <diff> of another chapter shows is no <usage>: that diff names the changes it uses, by a <dependency> or by relies_on.\n")
            .append("- The elements are ordered by dependency in which a <diff> appears after all <diff> elements which it builds upon but those its relies_on names, and all the <dependency> elements which it relies on. ")
            .append("A <dependency> element sits as close as possible before the <diff> elements that rely on it. A <diff> element sits as close as possible before the <diff> elements that build upon it. ")
            .append("A <usage> element sits right after the last <diff> element it uses.\n\n");

    return spec.toString();
  }

  // Every change of the given elements mapped to the diff presenting it, so a unit can show a change of another unit it relies on
  public static Map<Node, DiffNode> changeDiffNodes(List<NarrativeElement> elements, int length) {
    Map<Node, DiffNode> changeDiffNodes = new HashMap<>();
    ElementBlocks.ownDiffBlocks(elements, length).forEach(diffBlock -> Diffs.putChanges(changeDiffNodes, diffBlock.diffNode()));
    return changeDiffNodes;
  }

  // The usages of the changes of a narrative, by the file holding them: each DEF_USE relation from a change to the unchanged
  // code using it (see CrossChapterReliance#usageReliance), built once for the chapters of a narrative
  public static final class UsageIndex {
    final Map<String, List<UsageEdge>> byPath = new HashMap<>();

    record UsageEdge(Node used, Node usage, Edge edge) {
    }

    public UsageIndex(Collection<Graph<Node, Edge>> graphs, Map<Node, DiffNode> allChangeDiffNodes) {
      for (Graph<Node, Edge> graph : graphs) {
        for (Node used : graph.vertexSet()) {
          if (!allChangeDiffNodes.containsKey(used)) {
            continue;
          }
          for (Edge edge : graph.outgoingEdgesOf(used)) {
            Node usage = graph.getEdgeTarget(edge);
            if (edge.getType().equals(EdgeType.DEF_USE) && usage.isExtension()) {
              byPath.computeIfAbsent(usage.getPath(), key -> new ArrayList<>()).add(new UsageEdge(used, usage, edge));
            }
          }
        }
      }
    }
  }

  // The elements as one chapter. A change of another chapter the chapter relies on names the diff presenting it there,
  // as the chapters presenting the changes give it (none when the chapters are not known yet)
  public static RepresentedUnit represent(List<NarrativeElement> elements, Map<Node, DiffNode> allChangeDiffNodes, int length,
                                          Map<Node, Presented> presented) {
    return represent(elements, allChangeDiffNodes, length, presented, null);
  }

  // So with the usages of the changes of the narrative, which the diffs of other chapters may show (see
  // CrossChapterReliance#usageReliance)
  public static RepresentedUnit represent(List<NarrativeElement> elements, Map<Node, DiffNode> allChangeDiffNodes, int length,
                                          Map<Node, Presented> presented, @Nullable UsageIndex usageIndex) {
    return UnitPrinter.represent(elements, allChangeDiffNodes, length, presented, usageIndex);
  }

  // Where a chapter stands among the chapters of the narrative (see ChapterMap#chapterMap)
  public static String chapterMap(List<RepresentedUnit> chapters, int current) {
    return ChapterMap.chapterMap(chapters, current);
  }

  // A chapter as printed, the diffs it reviews, the chapters reviewing the changes it prints as dependencies, the later
  // chapters whose diffs it names alone (by relies_on or uses), and the lines each of its diffs shows
  public record RepresentedUnit(String content, Set<ReviewNode> anchoredNodes, Set<Integer> reliedChapters,
                                Set<Integer> namedLater, Map<DiffNode, List<ShownLines>> shownLines) {
  }

  // The diff presenting a change, by its id, and the number of the chapter it is reviewed in, with the diff as that chapter
  // prints it, of which a dependency on a part of the change prints a window (see PartWindows#partWindow), and the lines it shows
  // there, in which the other chapters find the usages it shows (see CrossChapterReliance#usageReliance); none while the chapters are planned.
  // The links the diff carries in its chapter, which a dependency presenting it elsewhere carries too (see DependencyRenderer#linksOf), are
  // known once every chapter is printed (see withLinks)
  public record Presented(int chapter, String id, @Nullable DiffNode diff, @Nullable List<ShownLines> shown,
                          @Nullable DiffLinks links) {
    public Presented(int chapter, String id, @Nullable DiffNode diff) {
      this(chapter, id, diff, null, null);
    }
  }

  // The moved_to, moved_from and relies_on of a diff as its chapter prints them, a link to a diff of another chapter
  // naming that chapter; unplaced while the chapters are planned, when each link stands for one naming another chapter
  public record DiffLinks(List<DiffLink> movedTo, List<DiffLink> movedFrom, List<DiffLink> reliesOn, boolean unplaced) {
  }

  // The diff presenting a change in the chapter, as the chapter prints it
  public static Presented presentedIn(int chapter, RepresentedUnit unit, DiffNode diffNode) {
    return new Presented(chapter, diffNode.getPromptId(), diffNode, unit.shownLines().get(diffNode), null);
  }

  // The presented diffs with the links their chapters, as printed, give them
  public static Map<Node, Presented> withLinks(Map<Node, Presented> presented, List<RepresentedUnit> units) {
    Map<String, DiffLinks> links = new HashMap<>();
    for (RepresentedUnit unit : units) {
      for (ReviewNode anchored : unit.anchoredNodes()) {
        if (anchored instanceof DiffNode diffNode) {
          links.putIfAbsent(diffNode.getPromptId(),
                  new DiffLinks(diffNode.getMovedTo(), diffNode.getMovedFrom(), diffNode.getReliesOn(), false));
        }
      }
    }
    Map<Node, Presented> linked = new HashMap<>();
    presented.forEach((change, diff) -> linked.put(change,
            new Presented(diff.chapter(), diff.id(), diff.diff(), diff.shown(), links.get(diff.id()))));
    return linked;
  }

  // The changes standing for diffs while the chapters are planned (see Narrator#anyPresented), with the links the diffs
  // presenting them carry in the narrative printed as one chapter: a chapter is measured as it will be printed, and a
  // dependency on a change of another chapter carries the links of its diff (see DependencyRenderer#linksOf), which the chapters are not
  // known to give yet. Each link counts as naming another chapter
  public static Map<Node, Presented> withPlannedLinks(Map<Node, Presented> presented, RepresentedUnit whole) {
    Map<Node, DiffLinks> links = new HashMap<>();
    for (ReviewNode anchored : whole.anchoredNodes()) {
      if (anchored instanceof DiffNode diffNode) {
        DiffLinks diffLinks = new DiffLinks(diffNode.getMovedTo(), diffNode.getMovedFrom(), diffNode.getReliesOn(), true);
        Diffs.changesOf(diffNode).forEach(change -> links.putIfAbsent(change, diffLinks));
      }
    }
    Map<Node, Presented> linked = new HashMap<>();
    presented.forEach((change, diff) -> linked.put(change,
            new Presented(diff.chapter(), diff.id(), diff.diff(), diff.shown(), links.get(change))));
    return linked;
  }
}
