package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import java.util.*;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

/**
 * The relations of the nodes as code: the diffs of their files, the alternatives of contexts, the mappings between the
 * revisions, the two sides of a type header, the succession of changes, and the prompt ids of the nodes.
 */
final class StructuralRelations {
  private final RMLinks rmLinks;
  private final Graph<Node, Edge> graph;
  private final NetworkGraph network;
  private final Counterparts counterparts;
  private final ChangeLocator locator;

  StructuralRelations(NetworkContext shared) {
    this.rmLinks = shared.rmLinks();
    this.graph = shared.graph();
    this.network = shared.network();
    this.counterparts = shared.counterparts();
    this.locator = shared.locator();
  }

  void assignPromptIds() {
    for (int length = Node.PROMPT_ID_LENGTH; length <= Node.MAX_PROMPT_ID_LENGTH; length++) {
      Set<String> promptIds = new HashSet<>();
      boolean collision = false;

      for (Node node : graph.vertexSet()) {
        node.assignPromptId(length);
        if (!promptIds.add(node.getPromptId())) {
          collision = true;
          break;
        }
      }

      if (!collision) {
        return;
      }
    }

    throw new IllegalStateException("Failed to assign unique prompt ids");
  }

  void processDiffs() {
    for (Node node : graph.vertexSet()) {
      for (ASTDiff diff : counterparts.diffs()) {
        if (node.isSrc() ? diff.getSrcPath().equals(node.getPath()) : diff.getDstPath().equals(node.getPath())) {
          node.addDiff(diff);

          if (node.getSubs() != null) {
            for (Node sub : node.getSubs()) {
              sub.addDiff(diff);
            }
          }
        }
      }
    }
  }

  void processContextAlternative() {
    List<Node> contexts = graph.vertexSet().stream().filter(Node::isContext).toList();
    for (Node context : contexts) {
      Node alternative = context.getAlternative();
      if (alternative == null) {
        continue;
      }

      Node alternativeContextNode = network.registered(alternative);
      for (ASTDiff diff : counterparts.diffs()) {
        if (alternativeContextNode.isSrc() ?
                diff.getSrcPath().equals(alternativeContextNode.getPath()) : diff.getDstPath().equals(alternativeContextNode.getPath())) {
          alternativeContextNode.addDiff(diff);
        }
      }

      network.injectContextNode(alternativeContextNode);
    }
  }

  void processMapping() {
    List<Node> nodes = graph.vertexSet().stream().toList().stream().filter(node -> !node.isExtension()).toList();
    List<Node> srcNodes = nodes.stream().filter(Node::isSrc).toList();
    List<NodeTrees> dstNodes = nodes.stream().filter(Node::isDst).map(dstNode -> {
      Set<Tree> allTrees = new HashSet<>();
      allTrees.add(dstNode.getTree());
      if (dstNode.getSubs() != null) {
        allTrees.addAll(dstNode.getSubs().stream().map(Node::getTree).toList());
      }
      return new NodeTrees(dstNode, allTrees);
    }).toList();

    for (Node srcNode : srcNodes) {
      List<Node> srcOrSubs = new ArrayList<>();
      srcOrSubs.add(srcNode);
      if (srcNode.getSubs() != null) {
        srcOrSubs.addAll(srcNode.getSubs());
      }

      Set<Node> mappedDstNodes = new HashSet<>();
      for (Node srcOrSub : srcOrSubs) {
        // A tree no tree is mapped to alone may be mapped to several (see ChangeImport#multiMovedTrees)
        List<Tree> dstTrees = new ArrayList<>();
        for (ASTDiff diff : srcOrSub.getDiffs()) {
          Tree dstTree = counterparts.monoMappings(diff).getDstForSrc(srcOrSub.getTree());
          if (dstTree != null) {
            dstTrees.add(dstTree);
          } else if (diff.getAllMappings().getDsts(srcOrSub.getTree()) != null) {
            dstTrees.addAll(diff.getAllMappings().getDsts(srcOrSub.getTree()));
          }
        }
        List<Node> srcOrSubMappedDstNodes = dstNodes.stream().filter(dstNode -> dstNode.trees.stream().anyMatch(dstTrees::contains))
                .map(dstNode -> dstNode.node).toList();
        if (srcNode.isContext()) {
          srcOrSubMappedDstNodes = srcOrSubMappedDstNodes.stream().filter(dstNode -> {
            if (!dstNode.isContext()) {
              return true;
            }
            return srcNode.getNodeType().equals(dstNode.getNodeType());
          }).toList();
        }

        mappedDstNodes.addAll(srcOrSubMappedDstNodes);
      }

      for (Node mappedDstNode : mappedDstNodes) {
        network.addEdge(srcNode, mappedDstNode, EdgeType.MAPPING);
      }
    }
  }

  private record NodeTrees(Node node, Set<Tree> trees) {
  }

  // Changes of successive code read together. A comment on lines of its own leads the code after it, which it documents,
  // and does not succeed the code before it: the removed `EMPTY` constant of es_110046 and the comment of the params
  // field below it are two changes of two declarations, and reading them as one put the constant's removal with the
  // field the comment moved onto, ahead of the constructor the constant relied on
  // The header of a type ends at its declaration line (see MergeGroup#typeHeader): its last part and the first member
  // of its body, siblings in the tree, are two declarations, not one run of code. Succeeding each other, the removed
  // supertype of SystemIndexMigrationInfo in es_123926 took the removed logger field along, which belongs with the
  // removed log calls reading it
  void processSuccession() {
    List<Node> nodes = graph.vertexSet().stream()
            .filter(node -> !node.isContext() && !node.isExtension()).toList();
    for (Node subject : nodes) {
      Tree rightSibling = subject.getRight();
      if (rightSibling == null) {
        continue;
      }

      for (Node object : nodes) {
        if (object.getTree().equals(rightSibling) && !leadsNextCode(subject, object)
                && TypeHeaders.isTypeHeaderPart(subject) == TypeHeaders.isTypeHeaderPart(object)) {
          network.addEdge(subject, object, EdgeType.SUCCESSION);
        }
      }
    }
  }

  // The changes of the header of one type in the two revisions are one edit of its declaration line, which reads as one
  // diff with both revisions of the line (see MergeGroup#typeHeader). A supertype the AST diff cannot map to the one
  // replacing it (a SimpleType replaced by a ParameterizedType: the superclass of Analyzer.ResolveRefs in es_107987;
  // an implemented interface replaced by a superclass, SystemIndexMigrationInfo in es_123926) is a deletion in one
  // revision and an addition in the other, which nothing related: each read as an element of its own printing the whole
  // line pair, two identical diffs of one change, which a reviewer judges twice and a compiled review reports twice. RM
  // matches the two declarations (its class diffs), so the header code one revision removes and the code the other adds
  // relate as the two sides of an update do
  void processHeaderSides() {
    Map<ClassAt, List<Node>> removed = new HashMap<>();
    Map<ClassAt, List<Node>> added = new HashMap<>();
    for (Node node : graph.vertexSet()) {
      if (node.isContext() || node.isExtension() || !TypeHeaders.isTypeHeaderPart(node)) {
        continue;
      }
      if (node.isSrc() && node.getNodeType().equals(NodeType.DELETION)) {
        removed.computeIfAbsent(classKey(node.getRM().type()), key -> new ArrayList<>()).add(node);
      } else if (node.isDst() && node.getNodeType().equals(NodeType.ADDITION)) {
        added.computeIfAbsent(classKey(node.getRM().type()), key -> new ArrayList<>()).add(node);
      }
    }
    if (removed.isEmpty() || added.isEmpty()) {
      return;
    }
    List<UMLAbstractClassDiff> classDiffs = rmLinks.classDiffs();
    for (UMLAbstractClassDiff classDiff : classDiffs) {
      List<Node> removedParts = removed.getOrDefault(classKey(classDiff.getOriginalClass()), List.of());
      List<Node> addedParts = added.getOrDefault(classKey(classDiff.getNextClass()), List.of());
      for (Node removedPart : removedParts) {
        for (Node addedPart : addedParts) {
          network.addEdge(removedPart, addedPart, EdgeType.MAPPING);
        }
      }
    }
  }

  // A class declaration, by its file and where it starts
  private record ClassAt(String path, int start) {
  }

  private static ClassAt classKey(UMLAbstractClass umlClass) {
    return new ClassAt(umlClass.getLocationInfo().getFilePath(), umlClass.getLocationInfo().getStartOffset());
  }

  // Whether the object is a comment starting on a line after the end of the subject, which it then does not describe;
  // a comment after a comment goes on with it, as the lines of one explanation
  private boolean leadsNextCode(Node subject, Node object) {
    if (!locator.isComment(object) || locator.isComment(subject)) {
      return false;
    }
    String content = subject.getFileContent();
    return TreeUtilFunctions.getLineRange(subject.getTree(), content).endLine()
            < TreeUtilFunctions.getLineRange(object.getTree(), content).startLine();
  }
}
