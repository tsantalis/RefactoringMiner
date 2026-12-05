package org.refactoringminer.astDiff.graph.cluster.traverse;

import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import org.jgrapht.Graph;
import org.jgrapht.graph.builder.GraphTypeBuilder;
import org.refactoringminer.astDiff.graph.Edge;
import org.refactoringminer.astDiff.graph.EdgeType;
import org.refactoringminer.astDiff.graph.Node;
import org.refactoringminer.astDiff.graph.NodeType;
import org.refactoringminer.astDiff.graph.RMInfo;
import org.refactoringminer.astDiff.graph.cluster.representation.MergeGroup;
import org.refactoringminer.astDiff.models.ASTDiff;

import java.util.*;

/**
 * The parts a change too large for a chapter reads as: a class added or removed whole reads as its header (its doc
 * comment, annotations and declaration up to its body), each of its members and its closing line; an operation added or
 * removed whole as its header (up to its body), each statement of its body and its closing line. Each part is a change
 * of its own (see Node#piece), related to what the code within it uses and to the code using what it declares, as the
 * relations of the whole name them, and to the other parts by the names they declare and read, so a chapter reads a
 * member with what it calls and the fields it reads, and a chapter relying on one member of a new class reads that
 * member rather than the class.
 * <p>
 * Printed whole, such a change is one chapter of several budgets: the new PopConsumerService of rocketmq_9048, 699 lines
 * with 136 dependencies, is a prompt of 29.6k tokens; its reviewer reads more than the stored reviews show to reach the
 * reviewers' comments, a model of a small context loses its end, and every chapter relying on one of its methods prints
 * all of it. As parts, the planner puts the members back together as far as the budget allows, the members relying on
 * each other first; parts all in one chapter print as the one diff the change prints whole.
 * <p>
 * The parts live in a copy of the graph holding them in place of the change, so the narrative as one chapter, and any
 * other budget, keep reading the graph as it is built.
 * <p>
 * The parts and the names relating them are what RM gives of the code (PrintedParts#bodyCode, bodyStatements,
 * PrintedParts#codeNames, Node#declaredNames), the same for every language RM parses; what a language writes only as
 * text comes from its parts in LanguageKnowledge (nameParts, docReferenceNames). A part is the tree at the location RM
 * gives, as every node of the graph is (see the ASTDiff TODO of HunkNetwork); a change with no tree at one of them
 * reads whole.
 */
class ChangeParts {
    // The copy of each graph of the narrative holding the parts, by the graph and by itself
    private final Map<Graph<Node, Edge>, Graph<Node, Edge>> derived = new IdentityHashMap<>();
    private final Set<Node> expanded = new HashSet<>();

    /**
     * Reads the change as its parts in the copy of its graph, relating each to what the change was related to through
     * it. False when the change has no parts: it is no class or operation added or removed whole, or its code lies on too
     * few lines to part.
     */
    boolean expand(Node whole, Graph<Node, Edge> graph) {
        if (expanded.contains(whole)) {
            return false;
        }
        List<Node> parts = parts(whole);
        if (parts.size() < 2) {
            return false;
        }
        Graph<Node, Edge> partsGraph = derived.computeIfAbsent(graph, ChangeParts::copy);
        derived.put(partsGraph, partsGraph);
        if (!partsGraph.containsVertex(whole)) {
            return false;
        }
        parts.forEach(partsGraph::addVertex);

        // A part may read a name it declares itself (a method calling itself, a class creating its own instances), which
        // relates it to nothing
        Map<Node, Set<String>> declared = new HashMap<>();
        Map<Node, Set<String>> read = new HashMap<>();
        for (Node part : parts) {
            declared.put(part, part.declaredNames());
            Set<String> names = new HashSet<>(part.readNames());
            names.removeAll(declared.get(part));
            read.put(part, names);
        }

        for (Edge edge : new ArrayList<>(partsGraph.outgoingEdgesOf(whole))) {
            Node target = partsGraph.getEdgeTarget(edge);
            switch (edge.getType()) {
                // Every part lies where the change does
                case CONTEXT -> parts.forEach(part -> partsGraph.addEdge(part, target, new Edge(EdgeType.CONTEXT)));
                // Code using the change uses the parts declaring what it binds to, or all of them when it relies on the change
                // as a whole
                case DEF_USE -> {
                    if (edge.getUsedParts() == null) {
                        parts.forEach(part -> partsGraph.addEdge(part, target, new Edge(EdgeType.DEF_USE)));
                        break;
                    }
                    Map<Node, List<Tree>> byPart = new LinkedHashMap<>();
                    for (Tree used : edge.getUsedParts()) {
                        byPart.computeIfAbsent(holding(parts, used), part -> new ArrayList<>()).add(used);
                    }
                    byPart.forEach((part, used) -> partsGraph.addEdge(part, target, new Edge(EdgeType.DEF_USE, used)));
                }
                case MAPPING -> partsGraph.addEdge(mapped(whole, parts, target), target, new Edge(EdgeType.MAPPING));
                default -> partsGraph.addEdge(parts.get(0), target, new Edge(edge.getType(), edge.getUsedParts()));
            }
        }
        // TODO: code relying on the result of a member whose change reads as parts relates to the header part alone when
        //  its relation names no part, not to the statements producing the result (es_116075)
        for (Edge edge : new ArrayList<>(partsGraph.incomingEdgesOf(whole))) {
            Node source = partsGraph.getEdgeSource(edge);
            switch (edge.getType()) {
                // What the change uses is used by the parts holding the uses the graph binds to it (see Node#bindUse);
                // failing those, as for a type it names, by the parts reading a name it declares; failing those, by the
                // header, which stands for the change
                // Each part relies on the declarations of the relation it uses itself, not on all the change used: a
                // statement of a new try calling unlock on the lock service reads unlock, not its tryLock and constructor,
                // which other statements of the method use (rocketmq_9048, 55 dependencies for a statement of 37 lines)
                case DEF_USE -> {
                    if (edge.getUsedParts() == null) {
                        for (Node part : using(whole, source, edge.getUsedParts(), parts, read)) {
                            partsGraph.addEdge(source, part, new Edge(EdgeType.DEF_USE, null));
                        }
                        break;
                    }
                    Map<Node, List<Tree>> byPart = new LinkedHashMap<>();
                    for (Tree declaration : edge.getUsedParts()) {
                        for (Node part : using(whole, source, List.of(declaration), parts, read)) {
                            byPart.computeIfAbsent(part, key -> new ArrayList<>()).add(declaration);
                        }
                    }
                    parts.stream().filter(byPart::containsKey)
                            .forEach(part -> partsGraph.addEdge(source, part, new Edge(EdgeType.DEF_USE, byPart.get(part))));
                }
                case MAPPING -> partsGraph.addEdge(source, mapped(whole, parts, source), new Edge(EdgeType.MAPPING));
                default -> partsGraph.addEdge(source, parts.get(0), new Edge(edge.getType(), edge.getUsedParts()));
            }
        }
        // A part reading a name another declares relies on it, as a method on the fields it reads and the methods it calls,
        // and a statement on the locals earlier ones declare
        // TODO: parts relate by names alone: a statement reading a reassigned local relies on the part declaring it, not on
        //  the assignment reaching it (es_116388); a statement of a method reading no parameter relies on nothing of its
        //  header (rocketmq_9048); a check of what an earlier statement ran relies on nothing of that statement (es_123290)
        for (Node user : parts) {
            for (Node declaring : parts) {
                if (user != declaring && intersects(read.get(user), declared.get(declaring))) {
                    partsGraph.addEdge(declaring, user, new Edge(EdgeType.DEF_USE, List.of(declaring.getTree())));
                }
            }
        }

        partsGraph.removeVertex(whole);
        expanded.add(whole);
        return true;
    }

    /**
     * The element as it reads once the changes of its graph read as their parts: each change of it read as its parts, each
     * relying on what the parts of it use of what the change relied on and on the other parts it uses; a change relying on
     * a change read as its parts relies on the parts it uses.
     */
    NarrativeElement rewrite(NarrativeElement element) {
        Graph<Node, Edge> graph = derived.get(element.getGraph());
        if (graph == null) {
            return element;
        }
        Map<Node, Set<Node>> mainsToSides = new LinkedHashMap<>();
        for (Map.Entry<Node, Set<Node>> mainToSides : element.getMainsToSides().entrySet()) {
            Node main = mainToSides.getKey();
            Set<Node> allowed = new HashSet<>();
            mainToSides.getValue().forEach(side -> allowed.addAll(leaves(side)));
            allowed.addAll(leaves(root(main)));
            for (Node part : leaves(main)) {
                Set<Node> sides = new HashSet<>();
                if (graph.containsVertex(part)) {
                    for (Edge edge : graph.incomingEdgesOf(part)) {
                        Node side = graph.getEdgeSource(edge);
                        if (edge.getType().equals(EdgeType.DEF_USE) && side != part && allowed.contains(side)
                                && (!side.isContext() || side.getNodeType().equals(NodeType.SEMANTIC_CONTEXT))) {
                            sides.add(side);
                        }
                    }
                }
                mainsToSides.computeIfAbsent(part, key -> new HashSet<>()).addAll(sides);
            }
        }
        return element.with(mainsToSides, graph);
    }

    // The parts the node reads as, the parts of its parts read as theirs; the node itself while it reads whole
    private List<Node> leaves(Node node) {
        if (!expanded.contains(node)) {
            return List.of(node);
        }
        List<Node> leaves = new ArrayList<>();
        node.getParts().forEach(part -> leaves.addAll(leaves(part)));
        return leaves;
    }

    private static Node root(Node node) {
        Node root = node;
        while (root.getWhole() != null) {
            root = root.getWhole();
        }
        return root;
    }

    // The parts of the change, made once for it (see Node#piece)
    private static List<Node> parts(Node whole) {
        if (whole.getParts().isEmpty()) {
            whole.getParts().addAll(makeParts(whole));
        }
        return whole.getParts();
    }

    // The header of the change up to the line its first part starts on, its parts and the lines after its last part, if any
    // code lies there; none when the change is no class, operation or composite statement added or removed whole, when
    // its header and its first part share a line, or when its last part and the code after it do.
    // The parts are the code RM gives in the body: the members of a class and the statements of the body of an operation,
    // with the comments among them (see PrintedParts#bodyCode), the statements of the bodies of a statement (see
    // bodyStatements); the header ends where RM's header of the declaration does (see RMInfo#header), so whatever opens
    // and closes a body in the language (braces, indentation) lies in the header and the lines after the last part. Each
    // part is the tree at the location RM gives; the change reads whole when one has no tree there.
    // A statement holding statements (a try, an if, a loop), added or removed whole, reads as its parts as an operation
    // does: printed whole, the new try of popAsync in rocketmq_9048 (79 lines over the retry and normal topics, with the
    // 71 declarations they use) is a chapter of 9.3k tokens on its own, in which a small model loses the end; as its parts,
    // each statement of its body reads with what it uses, the code a statement runs between its bodies (an else, a catch
    // and the end of the try) reading as the code of the statement it is.
    // A comment leading a statement of such a body (see leadingComments) is a part of its own, which the block of the
    // statement it leads takes (see MergeGroup#leadingComments), as the comments of a member body are parts of the body;
    // in a span of the frame it read in the frame block, apart from the code it explains: the comments of the new
    // if (rearm) of netty_14818, telling why readId and lastUsedBufferRing are reset only on a re-arm, read in one chapter
    // around ..., the resets they explain in another without their reason
    private static List<Node> makeParts(Node whole) {
        if (!whole.getNodeType().equals(NodeType.ADDITION) && !whole.getNodeType().equals(NodeType.DELETION) || whole.isSpan()) {
            return List.of();
        }
        RMInfo rm = whole.getRM();
        Tree tree = whole.getTree();
        List<Tree> inner;
        int headerEnd;
        boolean statement = false;
        if (rm.statement() != null && rm.statementTree() == tree) {
            inner = bodyStatements(rm.statement(), tree);
            headerEnd = tree.getPos() + 1;
            statement = true;
        } else if ((rm.declaredClass() != null || rm.declaredOperation() != null) && !rm.header().isEmpty()) {
            inner = trees(tree, whole.getBodyCode());
            headerEnd = rm.header().stream().mapToInt(Tree::getEndPos).max().orElseThrow();
        } else {
            return List.of();
        }
        if (inner.isEmpty()) {
            return List.of();
        }

        String content = whole.getFileContent();
        if (statement) {
            inner = withLeadingComments(whole, inner, headerEnd, content);
        }
        // The header ends on a line before the first part, which opens its line (what opens the body, as a brace, lies on
        // the lines of the header)
        int firstLine = content.lastIndexOf('\n', inner.get(0).getPos());
        if (firstLine < headerEnd || !content.substring(firstLine + 1, inner.get(0).getPos()).isBlank()) {
            return List.of();
        }
        // The lines after the last part, as a closing brace, are a part of their own; a body closed by its last part, as
        // an indented block, has none
        int lastEnd = inner.get(inner.size() - 1).getEndPos();
        boolean closing = !content.substring(lastEnd, tree.getEndPos()).isBlank();
        int lastLine = content.indexOf('\n', lastEnd - 1);
        if (closing && (lastLine < 0 || lastLine + 1 >= tree.getEndPos())) {
            return List.of();
        }
        List<Node> parts = new ArrayList<>();
        parts.add(whole.piece(tree.getPos(), firstLine));
        for (int i = 0; i < inner.size(); i++) {
            if (statement && i > 0) {
                // The code between two bodies of the statement (the closing line of the then branch and the else) is a part
                // of its own
                int previousEnd = content.indexOf('\n', inner.get(i - 1).getEndPos() - 1);
                int nextStart = content.lastIndexOf('\n', inner.get(i).getPos());
                if (previousEnd < 0 || nextStart < previousEnd) {
                    return List.of();
                }
                if (nextStart > previousEnd && !content.substring(previousEnd + 1, nextStart).isBlank()) {
                    parts.add(whole.piece(previousEnd + 1, nextStart));
                }
            }
            parts.add(whole.piece(inner.get(i)));
        }
        if (closing) {
            parts.add(whole.piece(lastLine + 1, tree.getEndPos()));
        }
        return parts;
    }

    // The trees of the code at the locations RM gives, in their order; none when one has no tree of its own within the tree
    private static List<Tree> trees(Tree tree, List<LocationInfo> locations) {
        List<Tree> trees = new ArrayList<>();
        for (LocationInfo location : locations) {
            Tree located = treeAt(tree, location);
            if (located == null) {
                return List.of();
            }
            trees.add(located);
        }
        trees.sort(Comparator.comparingInt(Tree::getPos));
        return trees;
    }

    // The statements with the comments leading them, in their order: the comments each opening its line that run, with
    // nothing but line breaks and indentation between them, to the line right before a statement, after the code before
    // it (the header of the statement or the statement before). A comment closing a block, trailing code on its line or
    // parted from the next statement by a blank line leads no statement and stays in the frame
    private static List<Tree> withLeadingComments(Node whole, List<Tree> statements, int headerEnd, String content) {
        List<Tree> comments = new ArrayList<>();
        Tree tree = whole.getTree();
        for (int[] comment : whole.getFileComments()) {
            if (comment[0] < tree.getPos() || tree.getEndPos() <= comment[1]) {
                continue;
            }
            for (Tree descendant : tree.preOrder()) {
                if (descendant.getPos() == comment[0] && descendant.getEndPos() == comment[1] + 1) {
                    comments.add(descendant);
                    break;
                }
            }
        }
        if (comments.isEmpty()) {
            return statements;
        }
        comments.sort(Comparator.comparingInt(Tree::getPos));

        List<Tree> result = new ArrayList<>();
        int previousEnd = headerEnd;
        for (Tree statement : statements) {
            LinkedList<Tree> leading = new LinkedList<>();
            int next = statement.getPos();
            for (int i = comments.size() - 1; i >= 0; i--) {
                Tree comment = comments.get(i);
                if (comment.getEndPos() > next) {
                    continue;
                }
                if (comment.getPos() < previousEnd || !leadsOn(content, comment, next)) {
                    break;
                }
                leading.addFirst(comment);
                next = comment.getPos();
            }
            result.addAll(leading);
            result.add(statement);
            previousEnd = statement.getEndPos();
        }
        return result;
    }

    // Whether the comment opens its line and is followed by the code at the offset on the next line
    private static boolean leadsOn(String content, Tree comment, int next) {
        int lineStart = content.lastIndexOf('\n', comment.getPos() - 1) + 1;
        if (!content.substring(lineStart, comment.getPos()).isBlank()) {
            return false;
        }
        String between = content.substring(comment.getEndPos(), next);
        return between.isBlank() && between.chars().filter(c -> c == '\n').count() == 1;
    }

    // The trees of the statements RM gives in the bodies of the statement, in their order: the statements of each block a
    // composite statement runs (the then and else branches of an if), or the statements it holds itself (a try, whose
    // catch clauses and finally block RM gives apart from it, so they read as the end of the statement); for another
    // statement, the statements of the block bodies of its outermost lambdas, as the callbacks a chain of futures runs
    // (popAsyncFuture.thenApply(result -> { ... }) of rocketmq_9048, a statement of 100 lines), the code of the chain
    // between them reading as the frame of the statement. None when a statement has no tree of its own within the
    // statement
    private static List<Tree> bodyStatements(AbstractStatement statement, Tree tree) {
        List<AbstractStatement> statements = new ArrayList<>();
        if (statement instanceof CompositeStatementObject composite) {
            for (AbstractStatement child : composite.getStatements()) {
                if (child instanceof CompositeStatementObject block && child.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.BLOCK)) {
                    statements.addAll(block.getStatements());
                } else {
                    statements.add(child);
                }
            }
        } else {
            List<LambdaExpressionObject> lambdas = statement.getLambdas().stream().filter(lambda -> lambda.getBody() != null).toList();
            for (LambdaExpressionObject lambda : lambdas) {
                if (lambdas.stream().noneMatch(other -> other != lambda && other.getLocationInfo().subsumes(lambda.getLocationInfo()))) {
                    statements.addAll(lambda.getBody().getCompositeStatement().getStatements());
                }
            }
        }
        List<Tree> trees = new ArrayList<>();
        for (AbstractStatement child : statements) {
            Tree childTree = treeAt(tree, child.getLocationInfo());
            if (childTree == null) {
                return List.of();
            }
            trees.add(childTree);
        }
        trees.sort(Comparator.comparingInt(Tree::getPos));
        return trees;
    }

    @javax.annotation.Nullable
    private static Tree treeAt(Tree tree, LocationInfo location) {
        for (Tree descendant : tree.preOrder()) {
            if (descendant.getPos() == location.getStartOffset() && descendant.getEndPos() == location.getEndOffset()) {
                return descendant;
            }
        }
        return null;
    }

    // The part holding the tree, the header for the change itself or what holds it
    private static Node holding(List<Node> parts, Tree tree) {
        for (Node part : parts) {
            Tree partTree = part.getTree();
            if (partTree.getPos() <= tree.getPos() && tree.getEndPos() <= partTree.getEndPos()) {
                return part;
            }
        }
        return parts.get(0);
    }

    // The part holding the code of the change mapped to the counterpart, the header when the mappings tell none
    private static Node mapped(Node whole, List<Node> parts, Node counterpart) {
        for (ASTDiff diff : whole.getDiffs()) {
            MappingStore mappings = MergeGroup.mappingsOf(diff);
            Tree tree = whole.isSrc() ? mappings.getSrcForDst(counterpart.getTree()) : mappings.getDstForSrc(counterpart.getTree());
            if (tree != null) {
                return holding(parts, tree);
            }
        }
        return parts.get(0);
    }

    // The parts using the declarations of the node the change relies on (all it holds when none is named): the parts holding
    // the uses the graph binds to them (see Node#bindUse); failing those, as for a type it names, the parts reading a name
    // they declare; failing those, the header, which stands for the change
    // TODO: a dependency the graph binds to no use in a part and whose names no part reads (a field reached through its
    //  accessor, its definitions and defaults, a method run on a value passed on) falls to the header instead of the
    //  parts holding the reads it was reached from (rocketmq_9048, es_123290)
    private static List<Node> using(Node whole, Node used, @javax.annotation.Nullable Collection<Tree> declarations, List<Node> parts,
                                    Map<Node, Set<String>> read) {
        List<Node> using = boundUsing(whole, used, declarations, parts);
        if (using.isEmpty()) {
            Set<String> names = usedNames(used, declarations);
            using = parts.stream().filter(part -> intersects(read.get(part), names)).toList();
        }
        return using.isEmpty() ? List.of(parts.get(0)) : using;
    }

    // The parts holding a use of a declaration of the node the change relies on, as the graph bound it: of a declaration the
    // relation names, or of any the node holds
    private static List<Node> boundUsing(Node whole, Node used, @javax.annotation.Nullable Collection<Tree> usedParts, List<Node> parts) {
        Collection<Tree> declarations = usedParts != null ? usedParts : List.of(used.getTree());
        Set<Node> using = new LinkedHashSet<>();
        for (Node.BoundUse use : whole.getBoundUses()) {
            if (!use.path().equals(used.getPath()) || !use.srcDst().equals(used.getSrcDst())) {
                continue;
            }
            boolean declared = declarations.stream().anyMatch(declaration -> declaration.getPos() < use.end() && use.start() < declaration.getEndPos());
            if (declared) {
                for (Node part : parts) {
                    if (part.getTree().getPos() <= use.useStart() && use.useEnd() <= part.getTree().getEndPos()) {
                        using.add(part);
                    }
                }
            }
        }
        return parts.stream().filter(using::contains).toList();
    }

    // The names of the declarations the change uses of the node: those of the relation, or all the node declares
    private static Set<String> usedNames(Node used, @javax.annotation.Nullable Collection<Tree> usedParts) {
        if (usedParts == null) {
            return used.declaredNames();
        }
        Set<String> names = new HashSet<>();
        usedParts.forEach(part -> names.addAll(used.part(part).declaredNames()));
        return names;
    }

    private static boolean intersects(Set<String> names, Set<String> others) {
        return names.stream().anyMatch(others::contains);
    }

    // A copy of the graph, its vertices and edges in the order they were added, which the narrative reads them in
    private static Graph<Node, Edge> copy(Graph<Node, Edge> graph) {
        Graph<Node, Edge> copy = GraphTypeBuilder.<Node, Edge>directed().allowingMultipleEdges(true)
                .allowingSelfLoops(true).edgeClass(Edge.class).weighted(true).buildGraph();
        graph.vertexSet().forEach(copy::addVertex);
        for (Edge edge : graph.edgeSet()) {
            copy.addEdge(graph.getEdgeSource(edge), graph.getEdgeTarget(edge), edge);
        }
        return copy;
    }
}
