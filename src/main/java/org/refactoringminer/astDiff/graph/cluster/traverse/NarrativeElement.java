package org.refactoringminer.astDiff.graph.cluster.traverse;

import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.Edge;
import org.refactoringminer.astDiff.graph.Node;

import java.util.*;

public class NarrativeElement {
    Map<Node, Set<Node>> mainsToSides;
    private final List<TraversalPattern> leaves;
    private final Graph<Node, Edge> graph;
    // Whether the element holds the changes of some blocks of the body of a member changed in place, read apart from the
    // other blocks of that member as the member is too large for a chapter (see Narrator#split): its diff prints the
    // blocks within the frame of the member, the other changes of the member left out (see ContextWindow#contextSide)
    private boolean block;

    public NarrativeElement(Map<Node, Set<Node>> mainsToSides, List<TraversalPattern> leaves, Graph<Node, Edge> graph) {
        this.mainsToSides = mainsToSides;
        this.leaves = leaves;
        this.graph = graph;
    }

    public Map<Node, Set<Node>> getMainsToSides() {
        return mainsToSides;
    }

    public List<TraversalPattern> getLeaves() {
        return leaves;
    }

    public Graph<Node, Edge> getGraph() {
        return graph;
    }

    public boolean isBlock() {
        return block;
    }

    // The element with other changes, a block as this one is
    public NarrativeElement with(Map<Node, Set<Node>> mainsToSides, Graph<Node, Edge> graph) {
        NarrativeElement element = new NarrativeElement(mainsToSides, leaves, graph);
        element.block = block;
        return element;
    }

    NarrativeElement asBlock() {
        block = true;
        return this;
    }
}
