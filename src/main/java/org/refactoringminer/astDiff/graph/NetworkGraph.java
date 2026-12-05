package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import javax.annotation.Nullable;
import org.jgrapht.Graph;
import org.jgrapht.graph.builder.GraphTypeBuilder;
import org.refactoringminer.astDiff.graph.cluster.traverse.Util;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

/**
 * The graph of the network and its bookkeeping: the nodes by id, each added with the contexts holding it, the edges, and
 * the declarations a use binds to within a used change until the relation of the two is added (see addDefUse).
 */
final class NetworkGraph {
  private final ContentsContexts contentsContexts;
  private final RMQueries queries;

  NetworkGraph(ContentsContexts contentsContexts, RMQueries queries) {
    graph = GraphTypeBuilder.<Node, Edge>directed().allowingMultipleEdges(true)
            .allowingSelfLoops(true).edgeClass(Edge.class).weighted(true).buildGraph();
    this.util = new Util(graph);
    this.contentsContexts = contentsContexts;
    this.queries = queries;
  }
  // The queries the nodes of the network make of RM's model (see Node)
  RMQueries queries() {
    return queries;
  }


  Graph<Node, Edge> graph() {
    return graph;
  }

  Util util() {
    return util;
  }

  // The node of the graph with the id of the node, which is added as it is when the graph holds none
  Node registered(Node node) {
    if (!idNodeMap.containsKey(node.getId())) {
      util.addVertex(node);
      idNodeMap.put(node.getId(), node);
    }
    return idNodeMap.get(node.getId());
  }

  // Keeps the declarations of the used change the use binds to, until the relation of the two is added (see addDefUse)
  void pendUsedParts(Node using, Node used, Collection<Tree> parts) {
    pendingUsedParts.computeIfAbsent(using, node -> new HashMap<>()).computeIfAbsent(used, node -> new LinkedHashSet<>()).addAll(parts);
  }

  private final Graph<Node, Edge> graph;

  private final Util util;

  private final Map<String, Node> idNodeMap = new HashMap<>();

  // The declarations a use binds to within each change it uses, until the relation of the two is added (see addDefUse)
  private final Map<Node, Map<Node, Set<Tree>>> pendingUsedParts = new HashMap<>();

  Node addExtensionNode(Tree extensionTree, Node extendedNode) {
    String path = contentsContexts.getPath(extendedNode.getSrcDst(), extensionTree);
    Node node = new Node(contentsContexts, queries, path, extendedNode.getSrcDst(), extensionTree, null, NodeType.EXTENSION);
    return addNode(node);
  }

  Node addNode(Node node) {
    if (idNodeMap.containsKey(node.getId())) {
      Node existingNode = idNodeMap.get(node.getId());

      if (existingNode.getSubs() != null && node.getSubs() != null) {
        for (Node sub : node.getSubs()) {
          Optional<Node> foundSub = existingNode.getSubs().stream().filter(existingSub -> existingSub.getId().equals(sub.getId())).findFirst();
          if (foundSub.isEmpty()) {
            existingNode.getSubs().add(sub);
          }
        }
      }

      return existingNode;
    }

    util.addVertex(node);
    idNodeMap.put(node.getId(), node);
    node.setUMLs(queries.index().umls(node.getSrcDst(), node.getPath(), node.getTree(), false));

    addNodeContexts(node);

    return node;
  }

  private void addNodeContexts(Node node) {
    String path = node.getPath();
    SrcDst srcDst = node.getSrcDst();

    List<Pair<Tree, NodeType>> contexts = Context.get(node.getPath(), node.getTree(), node.isBase(), node.getFileContent());
    for (Pair<Tree, NodeType> context : contexts) {
      String potentialContextId = Node.formatId(path, srcDst, context.second, context.first);

      if (!idNodeMap.containsKey(potentialContextId)) {
        Node contextNode = new Node(contentsContexts, queries, path, srcDst, context.first, null, context.second);
        util.addVertex(contextNode);
        idNodeMap.put(contextNode.getId(), contextNode);
      }

      Node contextNode = idNodeMap.get(potentialContextId);
      contextNode.setUMLs(queries.index().umls(contextNode.getSrcDst(), contextNode.getPath(), contextNode.getTree(),
              true));
      injectContextNode(contextNode);
    }

    injectContextNode(node);
  }

  void injectContextNode(Node contextNode) {
    List<Node> descendantNodes = graph.vertexSet().stream().filter(node -> node.isDescendantOf(contextNode)).toList();
    List<Node> immediateDescendants = descendantNodes.stream().filter(
            subject -> descendantNodes.stream().noneMatch(subject::isDescendantOf)).toList();
    for (Node immediateDescendant : immediateDescendants) {
      Optional<Edge> contextEdge = graph.outgoingEdgesOf(immediateDescendant).stream()
              .filter(edge -> edge.getType().equals(EdgeType.CONTEXT)).findFirst();
      contextEdge.ifPresent(graph::removeEdge);

      Optional<Edge> existingEdge = graph.getAllEdges(immediateDescendant, contextNode).stream()
              .filter(edge -> edge.getType().equals(EdgeType.CONTEXT)).findFirst();
      if (existingEdge.isEmpty()) {
        addEdge(immediateDescendant, contextNode, EdgeType.CONTEXT);
      }
    }

    List<Node> predecessors = graph.vertexSet().stream().filter(contextNode::isDescendantOf).toList();
    Optional<Node> immediatePredecessor = predecessors.stream().filter(
            subject -> predecessors.stream().noneMatch(object -> object.isDescendantOf(subject))).findFirst();
    if (immediatePredecessor.isPresent()) {
      Optional<Edge> existingEdge = graph.getAllEdges(contextNode, immediatePredecessor.get())
              .stream()
              .filter(edge -> edge.getType().equals(EdgeType.CONTEXT)).findFirst();
      if (existingEdge.isEmpty()) {
        addEdge(contextNode, immediatePredecessor.get(), EdgeType.CONTEXT);
      }
    }
  }

  void addEdge(Node node1, Node node2, EdgeType edgeType) {
    if (node1.equals(node2)) {
      return;
    }

    graph.addEdge(node1, node2, new Edge(edgeType));
  }

  // Removes a node nothing relates to any more, and the contexts it alone was held by, which would read as code of nothing
  void removeUnrelated(Node node) {
    List<Node> holding = graph.outgoingEdgesOf(node).stream().filter(edge -> edge.getType().equals(EdgeType.CONTEXT))
            .map(graph::getEdgeTarget).toList();
    util.removeVertex(node);
    idNodeMap.remove(node.getId());
    for (Node context : holding) {
      if (graph.containsVertex(context) && graph.incomingEdgesOf(context).isEmpty()
              && graph.outgoingEdgesOf(context).stream().allMatch(edge -> edge.getType().equals(EdgeType.CONTEXT))) {
        removeUnrelated(context);
      }
    }
  }

  // The relation keeps the declarations the using code binds to within the used change (see UsedNodes#pushUsedNodes),
  // which a chapter not holding that change prints instead of all of it; a relation given with none relies on the whole
  // change A relation by a declaration of the used change the using code relies on, as the method it overrides
  void addDefUse(Node used, Node using, @Nullable Tree usedPart) {
    addDefUse(used, using, usedPart == null ? Set.of() : Set.of(usedPart));
  }

  // A relation by several declarations of the used change, as the overrides a call may run
  void addDefUse(Node used, Node using, Collection<Tree> usedParts) {
    if (!usedParts.isEmpty()) {
      pendingUsedParts.computeIfAbsent(using, node -> new HashMap<>()).computeIfAbsent(used, node -> new LinkedHashSet<>()).addAll(usedParts);
    }
    addDefUse(used, using);
  }

  void addDefUse(Node used, Node using) {
    if (used.equals(using)) {
      return;
    }
    Map<Node, Set<Tree>> usingParts = pendingUsedParts.get(using);
    Set<Tree> pendingParts = usingParts == null ? null : usingParts.remove(used);
    // A declaration of another file or revision than the used change, as the member a change of its counterpart is
    // used through, is no part of it
    Set<Tree> usedParts = pendingParts != null && pendingParts.stream().allMatch(part -> isWithinFile(used, part)) ? pendingParts : null;
    List<Edge> related = graph.getAllEdges(used, using).stream().filter(edge -> edge.getType().equals(EdgeType.DEF_USE)).toList();
    if (related.isEmpty()) {
      graph.addEdge(used, using, new Edge(EdgeType.DEF_USE, usedParts));
    } else {
      related.forEach(edge -> edge.addUsedParts(usedParts));
    }
  }

  private boolean isWithinFile(Node node, Tree tree) {
    Tree root = tree;
    while (root.getParent() != null) {
      root = root.getParent();
    }
    return root == contentsContexts.getRoot(node.getSrcDst(), node.getPath());
  }

  // An unchanged declaration of the new revision at the location, as a dependency
  @Nullable
  Node newRevisionExtension(LocationInfo location) {
    String path = location.getFilePath();
    Tree root = contentsContexts.getRoot(SrcDst.DST, path);
    Tree tree = root == null ? null : TreeUtilFunctions.findByLocationInfo(root, location, new Constants(path));
    return tree == null ? null : addNode(new Node(contentsContexts, queries, path, SrcDst.DST, tree, null, NodeType.EXTENSION));
  }
}
