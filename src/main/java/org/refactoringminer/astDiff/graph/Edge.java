package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

public class Edge {
    private EdgeType type;
    // The declarations within the used change that the using code binds to (a method it calls, a field it reads), for a
    // use of a change holding more than it uses, as a new class one method of which is called, the override a dispatched
    // call runs, the override a removal leaves the calls of its class to, or the counterpart of an unchanged declaration
    // whose other revision changes; null when the use relies on the change as a whole
    @Nullable
    private Set<Tree> usedParts;

    public Edge(EdgeType type) {
        this.type = type;
    }

    public Edge(EdgeType type, @Nullable Collection<Tree> usedParts) {
        this.type = type;
        this.usedParts = usedParts == null ? null : new LinkedHashSet<>(usedParts);
    }

    public EdgeType getType() {
        return type;
    }

    @Nullable
    public Set<Tree> getUsedParts() {
        return usedParts;
    }

    // Another relation of the same two nodes: the parts it uses too, or the whole change when it names none
    public void addUsedParts(@Nullable Collection<Tree> parts) {
        if (parts == null || usedParts == null) {
            usedParts = null;
        } else {
            usedParts.addAll(parts);
        }
    }
}
