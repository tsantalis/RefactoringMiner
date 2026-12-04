package org.refactoringminer.astDiff.graph.cluster.traverse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.graph.Edge;
import org.refactoringminer.astDiff.graph.EdgeType;
import org.refactoringminer.astDiff.graph.Node;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.SrcDst;

public class Util {

    Graph<Node, Edge> graph;

    public Util(Graph<Node, Edge> graph) {
        this.graph = graph;
    }

    public Set<Node> getUsedNodes(Node node) {
        return graph.incomingEdgesOf(node).stream()
                .filter(edge -> edge.getType().equals(EdgeType.DEF_USE))
                .map(edge -> graph.getEdgeSource(edge)).collect(Collectors.toSet());
    }

    // The changes the node relies on through unchanged code it uses which uses them, a bridge (see DerivedRelations#processBridges)
    public Set<Node> getBridgedNodes(Node node) {
        Set<Node> bridged = new HashSet<>();
        for (Node used : getUsedNodes(node)) {
            if (!used.isExtension()) {
                continue;
            }
            for (Node bridgedNode : getUsedNodes(used)) {
                if (!bridgedNode.isExtension() && !bridgedNode.equals(node)) {
                    bridged.add(bridgedNode);
                }
            }
        }
        return bridged;
    }

    public boolean doesUse(Node node) {
        return graph.incomingEdgesOf(node).stream()
                .anyMatch(edge -> edge.getType().equals(EdgeType.DEF_USE));
    }

    public List<Node> getMappingSources(Node node) {
        return graph.incomingEdgesOf(node).stream()
                .filter(edge -> edge.getType().equals(EdgeType.MAPPING)).map(graph::getEdgeSource)
                .toList();
    }

    public List<Node> getMappingTargets(Node node) {
        return graph.outgoingEdgesOf(node).stream()
                .filter(edge -> edge.getType().equals(EdgeType.MAPPING)).map(graph::getEdgeTarget)
                .toList();
    }

    public List<Node> findOverlappingNodes(String path, SrcDst srcDst, int pos, int endPos, Predicate<Node> filter) {
        List<Node> result = new ArrayList<>();

        for (Node node : nodesByFile().getOrDefault(fileKey(path, srcDst), List.of())) {
            Tree tree = node.getTree();
            if (tree.getPos() <= endPos && pos <= tree.getEndPos() && (filter == null || filter.test(node))) {
                result.add(node);
            }
        }

        return result;
    }

    // The nodes of each file of each side, in the order of the vertex set, as findOverlappingNodes reads them on every
    // lookup of the code at a location; kept up to date by addVertex and removeVertex, and made again when the graph was
    // changed otherwise
    private Map<String, List<Node>> nodesByFile = null;
    private int indexedVertices = 0;

    public boolean addVertex(Node node) {
        boolean added = graph.addVertex(node);
        if (added && nodesByFile != null) {
            nodesByFile.computeIfAbsent(fileKey(node.getPath(), node.getSrcDst()), key -> new ArrayList<>()).add(node);
            indexedVertices++;
        }
        return added;
    }

    public boolean removeVertex(Node node) {
        boolean removed = graph.removeVertex(node);
        if (removed && nodesByFile != null) {
            nodesByFile.getOrDefault(fileKey(node.getPath(), node.getSrcDst()), new ArrayList<>()).remove(node);
            indexedVertices--;
        }
        return removed;
    }

    private Map<String, List<Node>> nodesByFile() {
        if (nodesByFile == null || indexedVertices != graph.vertexSet().size()) {
            nodesByFile = new HashMap<>();
            for (Node node : graph.vertexSet()) {
                nodesByFile.computeIfAbsent(fileKey(node.getPath(), node.getSrcDst()), key -> new ArrayList<>()).add(node);
            }
            indexedVertices = graph.vertexSet().size();
        }
        return nodesByFile;
    }

    private static String fileKey(String path, SrcDst srcDst) {
        return srcDst + ":" + path;
    }
}
