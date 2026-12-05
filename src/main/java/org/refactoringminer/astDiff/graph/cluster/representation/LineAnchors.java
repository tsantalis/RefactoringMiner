package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import java.util.*;

// The lines of the two sides of a diff paired by the mappings of the AST diff
final class LineAnchors {
  // The pairs of same lines that keep their order in both revisions: the heaviest increasing chain of them, so a line
  // moving across the others is not part of it. Of code moving across other code, the code of the changes is what moves:
  // a line holding none weighs more
  static Set<List<Integer>> inPlaceLines(DiffSide src, DiffSide dst, List<int[]> anchors) {
    List<int[]> same = anchors.stream().filter(anchor -> sameLine(src, anchor[0], dst, anchor[1])).toList();
    Set<Integer> srcChangeLines = src.changeLineSet();
    Set<Integer> dstChangeLines = dst.changeLineSet();
    int[] chainLength = new int[same.size()];
    int[] previous = new int[same.size()];
    int last = -1;
    for (int i = 0; i < same.size(); i++) {
      int weight = srcChangeLines.contains(same.get(i)[0]) || dstChangeLines.contains(same.get(i)[1]) ? 1 : 2;
      chainLength[i] = weight;
      previous[i] = -1;
      for (int j = 0; j < i; j++) {
        if (same.get(j)[1] < same.get(i)[1] && chainLength[j] + weight > chainLength[i]) {
          chainLength[i] = chainLength[j] + weight;
          previous[i] = j;
        }
      }
      if (last == -1 || chainLength[i] > chainLength[last]) {
        last = i;
      }
    }

    Set<List<Integer>> inPlace = new HashSet<>();
    for (int i = last; i != -1; i = previous[i]) {
      inPlace.add(List.of(same.get(i)[0], same.get(i)[1]));
    }
    return inPlace;
  }

  static List<MappingStore> mappingStores(Node srcContext, Node dstContext) {
    Set<ASTDiff> diffs = new LinkedHashSet<>();
    diffs.addAll(srcContext.getDiffs());
    diffs.addAll(dstContext.getDiffs());
    return diffs.stream().map(diff -> diff.getAllMappings().getMonoMappingStore()).toList();
  }

  static List<int[]> buildAnchors(DiffSide src, DiffSide dst, List<MappingStore> mappingStores) {
    if (mappingStores.isEmpty()) {
      return List.of();
    }

    List<Tree> trees = new ArrayList<>();
    trees.add(src.context.getTree());
    trees.addAll(src.context.getTree().getDescendants());

    Map<Integer, Map<Integer, Integer>> votes = new HashMap<>();
    for (Tree tree : trees) {
      Tree alternative = null;
      for (MappingStore mappingStore : mappingStores) {
        alternative = mappingStore.getDstForSrc(tree);
        if (alternative != null) {
          break;
        }
      }
      // The mappings of a diff may reach trees of other files, whose lines are not the ones of the other side
      if (alternative == null || (alternative != dst.context.getTree() && !alternative.getParents().contains(dst.context.getTree()))) {
        continue;
      }

      voteAnchor(votes, src, tree, dst, alternative);
      for (int[] linePair : leafLinePairs(src, tree, dst, alternative)) {
        voteLine(votes, src, linePair[0], dst, linePair[1]);
      }
    }

    List<int[]> anchors = new ArrayList<>();
    for (int srcLine : votes.keySet().stream().sorted().toList()) {
      int dstLine = -1;
      int dstLineVotes = -1;
      for (Map.Entry<Integer, Integer> candidate : votes.get(srcLine).entrySet()) {
        if (candidate.getValue() > dstLineVotes || (candidate.getValue() == dstLineVotes && candidate.getKey() < dstLine)) {
          dstLine = candidate.getKey();
          dstLineVotes = candidate.getValue();
        }
      }

      anchors.add(new int[]{srcLine, dstLine});
    }

    return anchors;
  }

  // The lines an updated leaf keeps: a label spanning lines, such as a comment, may change on some of them only
  static List<int[]> leafLinePairs(DiffSide src, Tree srcTree, DiffSide dst, Tree dstTree) {
    if (!srcTree.getChildren().isEmpty() || !dstTree.getChildren().isEmpty()) {
      return List.of();
    }

    TreeUtilFunctions.LineRange srcRange = TreeUtilFunctions.getLineRange(srcTree, src.context.getFileContent());
    TreeUtilFunctions.LineRange dstRange = TreeUtilFunctions.getLineRange(dstTree, dst.context.getFileContent());
    int srcCount = srcRange.endLine() - srcRange.startLine() + 1;
    int dstCount = dstRange.endLine() - dstRange.startLine() + 1;
    if (srcCount == 1 && dstCount == 1) {
      return List.of();
    }

    int[][] common = new int[srcCount + 1][dstCount + 1];
    for (int i = srcCount - 1; i >= 0; i--) {
      for (int j = dstCount - 1; j >= 0; j--) {
        common[i][j] = sameLine(src, srcRange.startLine() + i, dst, dstRange.startLine() + j)
                ? common[i + 1][j + 1] + 1 : Math.max(common[i + 1][j], common[i][j + 1]);
      }
    }

    List<int[]> linePairs = new ArrayList<>();
    int i = 0, j = 0;
    while (i < srcCount && j < dstCount) {
      if (sameLine(src, srcRange.startLine() + i, dst, dstRange.startLine() + j)) {
        linePairs.add(new int[]{srcRange.startLine() + i, dstRange.startLine() + j});
        i++;
        j++;
      } else if (common[i + 1][j] >= common[i][j + 1]) {
        i++;
      } else {
        j++;
      }
    }

    return linePairs;
  }

  // Whether the lines hold the same code, as the language of the file lays it out (see LanguageKnowledge#sameLineCode)
  static boolean sameLine(DiffSide src, int srcLine, DiffSide dst, int dstLine) {
    return LanguageKnowledge.sameLineCode(src.context.getPath(), src.line(srcLine), dst.line(dstLine));
  }

  static List<int[]> meetingPoints(DiffSide src, DiffSide dst, List<int[]> anchors) {
    List<int[]> meetingPoints = new ArrayList<>();

    int lastDstLine = -1;
    for (int[] anchor : anchors) {
      if (!SideMerger.pairs(src, anchor[0], dst, anchor[1])) {
        continue;
      }

      // A pair crossing the ones before it is a reordering; only an increasing chain keeps
      // the two walks in step
      if (anchor[1] <= lastDstLine) {
        continue;
      }

      meetingPoints.add(anchor);
      lastDstLine = anchor[1];
    }

    return meetingPoints;
  }

  private static void voteAnchor(Map<Integer, Map<Integer, Integer>> votes, DiffSide src, Tree srcTree, DiffSide dst, Tree dstTree) {
    TreeUtilFunctions.LineRange srcRange = TreeUtilFunctions.getLineRange(srcTree, src.context.getFileContent());
    TreeUtilFunctions.LineRange dstRange = TreeUtilFunctions.getLineRange(dstTree, dst.context.getFileContent());
    voteLine(votes, src, srcRange.startLine(), dst, dstRange.startLine());
    voteLine(votes, src, srcRange.endLine(), dst, dstRange.endLine());
  }

  private static void voteLine(Map<Integer, Map<Integer, Integer>> votes, DiffSide src, int srcLine, DiffSide dst, int dstLine) {
    if (!src.inWindow(srcLine) || !dst.inWindow(dstLine)) {
      return;
    }
    votes.computeIfAbsent(srcLine, line -> new HashMap<>()).merge(dstLine, 1, Integer::sum);
  }
}
