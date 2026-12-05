package org.refactoringminer.astDiff.graph.cluster.traverse;

import com.google.gson.JsonObject;
import org.refactoringminer.astDiff.graph.*;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.cluster.representation.MergeGroup;

import java.util.*;

public class SuccessivePattern extends TraversalPattern implements Leaf {

    Node cachedHead;

    SuccessivePattern() {
        nodeType = NodeType.SUCCESSIVE;
    }

    private Node getHead() {
        if (cachedHead == null) {
            Graph<Node, Edge> graph = getGraph();
            for (Node node : graph.vertexSet()) {
                List<Edge> outSuccession = graph.outgoingEdgesOf(node).stream()
                        .filter(edge -> edge.getType().equals(EdgeType.SUCCESSION)).toList();
                List<Edge> inSuccession = graph.incomingEdgesOf(node).stream()
                        .filter(edge -> edge.getType().equals(EdgeType.SUCCESSION)).toList();
                if (inSuccession.isEmpty() && !outSuccession.isEmpty()) {
                    cachedHead = node;
                    break;
                }
            }
        }

        return cachedHead;
    }

    @Override
    public Node getLead() {
        return getHead();
    }

    public List<Node> getSequence() {
        List<Node> sequence = new ArrayList<>();
        Node current = getHead();
        if (current == null) {
            return sequence;
        }

        while (current != null) {
            sequence.add(current);
            Node next = null;
            for (Edge edge : this.getGraph().outgoingEdgesOf(current)) {
                if (edge.getType().equals(EdgeType.SUCCESSION)) {
                    next = this.getGraph().getEdgeTarget(edge);
                    break;
                }
            }
            current = next;
        }
        return sequence;
    }

    @Override
    public List<Node> getMains() {
        return getSequence();
    }

    @Override
    public JsonObject stringify() {
        JsonObject result = super.stringify();

        result.addProperty("headId", getHead().getId());

        return result;
    }
}
