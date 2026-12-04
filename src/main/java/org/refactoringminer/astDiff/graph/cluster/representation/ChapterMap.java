package org.refactoringminer.astDiff.graph.cluster.representation;

import org.refactoringminer.astDiff.graph.*;
import java.util.*;
import org.refactoringminer.astDiff.graph.cluster.representation.RawRepresentation.RepresentedUnit;

// Where a chapter stands among the chapters of the narrative
final class ChapterMap {
  // Where a chapter stands among the chapters of the narrative: the chapters it relies on, by their numbers, as its
  // dependencies carrying them already show what it uses of them; what the chapters relying on it change, by the
  // locations of their diffs, where its changes take effect or are tested; and the files the other chapters change. A
  // reviewer of one chapter otherwise takes what the others hold (a test, the other callers) as missing from the pull
  // request. Files read by their names, which the locations of the elements end with: listing the full locations of
  // every chapter in each of them grows with the square of their number, to more than the changes themselves (109k
  // tokens of maps for the 79k of the 32 chapters of es_123926)
  public static String chapterMap(List<RepresentedUnit> chapters, int current) {
    StringBuilder map = new StringBuilder("<chapters count=\"").append(chapters.size()).append("\" current=\"")
            .append(current + 1).append("\">\n");
    Set<Integer> relied = chapters.get(current).reliedChapters();
    List<String> reliedBefore = relied.stream().filter(chapter -> chapter <= current + 1).sorted().map(String::valueOf).toList();
    List<String> reliedAfter = relied.stream().filter(chapter -> chapter > current + 1).sorted().map(String::valueOf).toList();
    if (!reliedBefore.isEmpty()) {
      map.append("this chapter relies on: chapter ").append(String.join(", ", reliedBefore)).append("\n");
    }
    // Chapters relying on each other cannot all read after what they rely on (see ChapterPlanner#cycleOrder): a chapter
    // relying on a later one reads the code it uses of it as a dependency only. Unmarked, a reviewer takes that code as
    // reviewed already, or as code to judge here, and a small model reports it as missing from the pull request
    if (!reliedAfter.isEmpty()) {
      map.append("this chapter relies on ").append(reliedAfter.size() == 1 ? "chapter " : "chapters ")
              .append(String.join(", ", reliedAfter)).append(reliedAfter.size() == 1 ? ", which reads" : ", which read")
              .append(" after it: what this chapter uses of ").append(reliedAfter.size() == 1 ? "it" : "them")
              .append(" is printed here as a dependency and reviewed there\n");
    }
    Set<String> otherFiles = new TreeSet<>();
    for (int i = 0; i < chapters.size(); i++) {
      if (i == current || relied.contains(i + 1)) {
        continue;
      }
      if (chapters.get(i).reliedChapters().contains(current + 1) || chapters.get(i).namedLater().contains(current + 1)) {
        map.append("chapter ").append(i + 1).append(" (relies on this chapter): ").append(locations(chapters.get(i))).append("\n");
        continue;
      }
      for (ReviewNode anchored : chapters.get(i).anchoredNodes()) {
        otherFiles.add(((DiffNode) anchored).getLocation().current().fileName());
      }
    }
    if (!otherFiles.isEmpty()) {
      map.append("other chapters: ").append(String.join(", ", otherFiles)).append("\n");
    }
    return map.append("</chapters>").toString();
  }

  // The locations of the diffs of a chapter, those of one file after its name
  // TODO: a diff of a file as a whole adds no location, so the file reads by the members of its other diffs in the
  //  chapter, hiding the whole-file diff (es_116964 in chapters.json)
  private static String locations(RepresentedUnit chapter) {
    Map<String, Set<String>> fileLocations = new LinkedHashMap<>();
    for (ReviewNode anchored : chapter.anchoredNodes()) {
      CodeLocation location = ((DiffNode) anchored).getLocation().current();
      Set<String> locations = fileLocations.computeIfAbsent(location.fileName(), key -> new LinkedHashSet<>());
      if (!location.members().isEmpty()) {
        locations.add(location.memberPath());
      }
    }
    List<String> files = new ArrayList<>();
    fileLocations.forEach((file, locations) -> files.add(locations.isEmpty() ? file : file + "::" + String.join(", ", locations)));
    return String.join("; ", files);
  }
}
