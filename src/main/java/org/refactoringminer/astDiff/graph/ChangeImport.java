package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.actions.TreeClassifier;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import org.refactoringminer.astDiff.actions.classifier.ExtendedTreeClassifier;
import org.refactoringminer.astDiff.models.ASTDiff;

/**
 * Imports the changes of the AST diffs and of the files no diff pairs as nodes: the trees each diff classifies as moved,
 * updated, deleted or inserted, aggregated under the outermost of them.
 */
final class ChangeImport {
  private final ContentsContexts contentsContexts;
  private final RMIndex rmIndex;
  private final NetworkGraph network;
  private final Counterparts counterparts;

  ChangeImport(NetworkContext shared) {
    this.contentsContexts = shared.contentsContexts();
    this.rmIndex = shared.rmIndex();
    this.network = shared.network();
    this.counterparts = shared.counterparts();
  }

  // Imports the trees of each revision (see importTrees)
  void importTrees() {
    importTrees(aggregateTrees(distinctTrees(srcTrees)));
    importTrees(aggregateTrees(distinctTrees(dstTrees)));
  }

  private final Set<ImportTree> srcTrees = new HashSet<>();

  private final Set<ImportTree> dstTrees = new HashSet<>();

  private final Set<String> pairedSrcPaths = new HashSet<>();

  private final Set<String> pairedDstPaths = new HashSet<>();

  public void importFiles() {
    for (Entry<String, TreeContext> srcContext : contentsContexts.getSrcContexts().entrySet()) {
      String path = srcContext.getKey();
      if (pairedSrcPaths.contains(path)) {
        continue;
      }

      srcTrees.addAll(getValidTrees(path, SrcDst.SRC, srcContext.getValue().getRoot().getChildren()).stream()
              .map(tree -> new ImportTree(tree, NodeType.DELETION, path, SrcDst.SRC)).toList());
    }
    for (Entry<String, TreeContext> dstContext : contentsContexts.getDstContexts().entrySet()) {
      String path = dstContext.getKey();
      if (pairedDstPaths.contains(path)) {
        continue;
      }

      dstTrees.addAll(getValidTrees(path, SrcDst.DST, dstContext.getValue().getRoot().getChildren()).stream()
              .map(tree -> new ImportTree(tree, NodeType.ADDITION, path, SrcDst.DST)).toList());
    }
  }

  public void importDiff(ASTDiff diff) {
    importDiff(diff, true);
  }

  public void importDiff(ASTDiff diff, boolean authoritative) {
    counterparts.addDiff(diff);

    TreeClassifier classifier = diff.createRootNodesClassifier();
    String srcPath = diff.getSrcPath();
    String dstPath = diff.getDstPath();
    boolean complete = authoritative && mapsWholeFilePair(diff);
    if (complete) {
      pairedSrcPaths.add(srcPath);
      pairedDstPaths.add(dstPath);
    }

    srcTrees.addAll(getValidTrees(srcPath, SrcDst.SRC, classifier.getMovedSrcs()).stream()
            .map(tree -> new ImportTree(tree, NodeType.SRC_MOVE, srcPath, SrcDst.SRC)).toList());
    srcTrees.addAll(getValidTrees(srcPath, SrcDst.SRC, multiMovedTrees(diff, SrcDst.SRC)).stream()
            .map(tree -> new ImportTree(tree, NodeType.SRC_MOVE, srcPath, SrcDst.SRC)).toList());
    if (complete) {
      srcTrees.addAll(getValidTrees(srcPath, SrcDst.SRC, classifier.getDeletedSrcs()).stream()
              .map(tree -> new ImportTree(tree, NodeType.DELETION, srcPath, SrcDst.SRC)).toList());
      srcTrees.addAll(getValidTrees(srcPath, SrcDst.SRC, classifier.getUpdatedSrcs()).stream()
              .map(tree -> new ImportTree(tree, NodeType.SRC_UPDATE, srcPath, SrcDst.SRC)).toList());
    }

    dstTrees.addAll(getValidTrees(dstPath, SrcDst.DST, classifier.getMovedDsts()).stream()
            .map(tree -> new ImportTree(tree, NodeType.DST_MOVE, dstPath, SrcDst.DST)).toList());
    dstTrees.addAll(getValidTrees(dstPath, SrcDst.DST, multiMovedTrees(diff, SrcDst.DST)).stream()
            .map(tree -> new ImportTree(tree, NodeType.DST_MOVE, dstPath, SrcDst.DST)).toList());
    if (complete) {
      dstTrees.addAll(getValidTrees(dstPath, SrcDst.DST, classifier.getInsertedDsts()).stream()
              .map(tree -> new ImportTree(tree, NodeType.ADDITION, dstPath, SrcDst.DST)).toList());
      dstTrees.addAll(getValidTrees(dstPath, SrcDst.DST, classifier.getUpdatedDsts()).stream()
              .map(tree -> new ImportTree(tree, NodeType.DST_UPDATE, dstPath, SrcDst.DST)).toList());
    }
  }

  private static Set<Tree> multiMovedTrees(ASTDiff diff, SrcDst srcDst) {
    Set<Tree> trees = new HashSet<>();

    boolean src = srcDst.equals(SrcDst.SRC);
    ExtendedTreeClassifier classifier = (ExtendedTreeClassifier) diff.createRootNodesClassifier();
    MappingStore mappingStore = diff.getAllMappings().getMonoMappingStore();
    Tree root = src ? diff.src.getRoot() : diff.dst.getRoot();
    for (Tree tree : (src ? classifier.getMultiMapSrc() : classifier.getMultiMapDst()).keySet()) {
      Tree counterpart = src ? mappingStore.getDstForSrc(tree) : mappingStore.getSrcForDst(tree);
      if (counterpart == null && (tree == root || tree.getParents().contains(root))) {
        trees.add(tree);
      }
    }

    return trees;
  }

  private static boolean mapsWholeFilePair(ASTDiff diff) {
    Tree mappedRoot = diff.getAllMappings().getMonoMappingStore().getDstForSrc(diff.src.getRoot());
    return mappedRoot != null && mappedRoot.equals(diff.dst.getRoot());
  }

  // The trees of code the network holds: all but those within the package declaration or an import of the file, as RM
  // gives them with its classes, which serve only as links to what they name. RM gap: the empty statements and the
  // TypeScript exports are not represented, so they are code like any other here (see the TODO above the class)
  private Set<Tree> getValidTrees(String path, SrcDst srcDst, Collection<Tree> trees) {
    List<LocationInfo> fileParts = rmIndex.fileParts(srcDst, path);
    return trees.stream().filter(tree -> fileParts.stream()
                    .noneMatch(part -> part.getStartOffset() <= tree.getPos() && tree.getEndPos() <= part.getEndOffset()))
            .collect(Collectors.toSet());
  }

  // A tree both moved and updated is classified as both, but it is one change, of which the update is the content
  private static Set<ImportTree> distinctTrees(Set<ImportTree> importTrees) {
    Map<Tree, ImportTree> distinct = new IdentityHashMap<>();
    for (ImportTree importTree : importTrees) {
      distinct.merge(importTree.tree(), importTree, (existing, other) -> isUpdate(other.type()) ? other : existing);
    }

    return new HashSet<>(distinct.values());
  }

  private static boolean isUpdate(NodeType nodeType) {
    return nodeType.equals(NodeType.SRC_UPDATE) || nodeType.equals(NodeType.DST_UPDATE);
  }

  private HashMap<ImportTree, Set<ImportTree>> aggregateTrees(Set<ImportTree> importTrees) {
    HashMap<ImportTree, Set<ImportTree>> result = new HashMap<>();

    for (ImportTree subject : importTrees) {
      boolean isParent = true;

      for (ImportTree object : importTrees) {
        if (subject.equals(object)) {
          continue;
        }

        if (Node.isDescendantOf(subject.srcDst, subject.path, subject.tree, object.srcDst, object.path, object.tree)) {
          isParent = false;
          break;
        }
      }

      if (isParent) {
        result.put(subject, new HashSet<>());
      }
    }

    for (ImportTree parent : result.keySet()) {
      for (ImportTree importTree : importTrees) {
        if (parent.equals(importTree)) {
          continue;
        }

        if (Node.isDescendantOf(importTree.srcDst, importTree.path, importTree.tree, parent.srcDst, parent.path, parent.tree)) {
          result.get(parent).add(importTree);
        }
      }
    }

    return result;
  }

  // The trees are imported in the order of their files and positions, which the order of the nodes of the graph follows
  void importTrees(HashMap<ImportTree, Set<ImportTree>> trees) {
    trees.entrySet().stream().sorted(Comparator.comparing((Entry<ImportTree, Set<ImportTree>> entry) -> entry.getKey().srcDst())
            .thenComparing(entry -> entry.getKey().path()).thenComparingInt(entry -> entry.getKey().tree().getPos())
            .thenComparingInt(entry -> -entry.getKey().tree().getEndPos())).map(entry -> {
      ImportTree parent = entry.getKey();
      Set<ImportTree> subs = entry.getValue();
      Set<Node> subsNode = subs.stream()
              .map(sub -> new Node(contentsContexts, network.queries(), sub.path, parent.srcDst, sub.tree, null, sub.type)).collect(Collectors.toSet());

      return new Node(contentsContexts, network.queries(), parent.path, parent.srcDst, parent.tree, subsNode,
              parent.type);
    }).forEach(network::addNode);
  }

  private record ImportTree(Tree tree, NodeType type, String path, SrcDst srcDst) {
  }
}
