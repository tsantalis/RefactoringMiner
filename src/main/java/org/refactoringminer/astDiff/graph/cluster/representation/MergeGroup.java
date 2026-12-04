package org.refactoringminer.astDiff.graph.cluster.representation;

import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.CodeLocation;
import org.refactoringminer.astDiff.graph.Context;
import org.refactoringminer.astDiff.graph.Edge;
import org.refactoringminer.astDiff.graph.EdgeType;
import org.refactoringminer.astDiff.graph.Node;
import org.refactoringminer.astDiff.graph.NodeType;
import org.refactoringminer.astDiff.graph.RMInfo;
import org.refactoringminer.astDiff.graph.SrcDst;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLOperation;
import org.refactoringminer.astDiff.graph.cluster.traverse.TraversalPattern;
import org.refactoringminer.astDiff.models.ASTDiff;

import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.Collectors;

public class MergeGroup {
  public Set<Node> nodes;

  public MergeGroup(Set<Node> nodes) {
    this.nodes = nodes;
  }

  public List<Node> sources() {
    return sortNodes(nodes.stream().filter(Node::isSrc).collect(Collectors.toSet()));
  }

  public List<Node> targets() {
    return sortNodes(nodes.stream().filter(Node::isDst).collect(Collectors.toSet()));
  }

  public static List<Node> sortNodes(Set<Node> nodes) {
    return nodes.stream().sorted(Node.COMPARATOR).toList();
  }

  public static Set<Map<Node, Set<Node>>> aggregateByContextMapping(List<Node> nodes, Graph<Node, Edge> graph) {
    Set<Node> contexts = new HashSet<>(statementContexts(nodes, graph).values());

    Set<Node> parentContexts = new HashSet<>();
    for (Node subject : contexts) {
      boolean isParent = true;

      List<Node> subjectAlternatives = subject.isSrc() ? subject.getMappingTargets(graph) : subject.getMappingSources(graph);
      Node subjectAlternative = subjectAlternatives.isEmpty() ? null : subjectAlternatives.get(0);
      for (Node object : contexts) {
        if (subject.equals(object)) {
          continue;
        }

        if (subject.isDescendantOf(object)) {
          isParent = false;
          break;
        }

        if (subject.getSrcDst().equals(object.getSrcDst())) {
          continue;
        }

        if (subjectAlternative == null) {
          continue;
        }

        if (subjectAlternative.isDescendantOf(object)) {
          isParent = false;
          break;
        }
      }

      if (isParent) {
        parentContexts.add(subject);
      }
    }

    Set<Map<Node, Set<Node>>> result = new HashSet<>();

    for (Node parentContext : parentContexts) {
      Map<Node, Set<Node>> parentContextResult = new HashMap<>();

      Set<Node> descendants = new HashSet<>();
      for (Node node : nodes) {
        if (node.isDescendantOf(parentContext)) {
          descendants.add(node);
        }

        for (Node source : node.getMappingSources(graph)) {
          if (nodes.contains(source) && source.isDescendantOf(parentContext)) {
            descendants.add(source);
          }
        }
        for (Node target : node.getMappingTargets(graph)) {
          if (nodes.contains(target) && target.isDescendantOf(parentContext)) {
            descendants.add(target);
          }
        }
      }
      if (!descendants.isEmpty()) {
        parentContextResult.put(parentContext, descendants);
      }

      List<Node> alternatives = parentContext.isSrc() ? parentContext.getMappingTargets(graph) : parentContext.getMappingSources(graph);
      Node alternative = alternatives.isEmpty() ? null : alternatives.get(0);
      if (alternative != null) {
        Set<Node> alternativeDescendants = new HashSet<>();
        for (Node node : nodes) {
          if (node.isDescendantOf(alternative)) {
            alternativeDescendants.add(node);
          }

          for (Node source : node.getMappingSources(graph)) {
            if (nodes.contains(source) && source.isDescendantOf(alternative)) {
              alternativeDescendants.add(source);
            }
          }
          for (Node target : node.getMappingTargets(graph)) {
            if (nodes.contains(target) && target.isDescendantOf(alternative)) {
              alternativeDescendants.add(target);
            }
          }
        }
        if (!alternativeDescendants.isEmpty()) {
          parentContextResult.put(alternative, alternativeDescendants);
        }
      }

      result.add(parentContextResult);
    }

    Set<Node> coveredNodes = result.stream().map(Map::values).flatMap(Collection::stream).flatMap(Collection::stream).collect(Collectors.toSet());
    List<Node> contextlessNodes = nodes.stream().filter(node -> !coveredNodes.contains(node)).toList();
    result.addAll(aggregateBySuccession(contextlessNodes, graph));

    return result;
  }

  // The nearest semantic context of each node, except that the changes of one statement whose nearest contexts are
  // apart meet at the nearest context they share within that statement, so the statement reads as one
  private static Map<Node, Node> statementContexts(List<Node> nodes, Graph<Node, Edge> graph) {
    Map<Node, List<Node>> chains = new LinkedHashMap<>();
    Map<Node, Node> contexts = new LinkedHashMap<>();
    for (Node node : nodes) {
      List<Node> nodeContexts = node.getSemanticContexts(graph);
      if (nodeContexts.isEmpty()) {
        continue;
      }

      chains.put(node, nodeContexts);
      contexts.put(node, nodeContexts.get(0));
    }

    Map<Tree, List<Node>> statementsNodes = new IdentityHashMap<>();
    for (Node node : contexts.keySet()) {
      Tree statement = node.getRM().statementTree();
      if (statement != null) {
        statementsNodes.computeIfAbsent(statement, tree -> new ArrayList<>()).add(node);
      }
    }

    for (Map.Entry<Tree, List<Node>> statementNodes : statementsNodes.entrySet()) {
      List<Node> located = statementNodes.getValue();
      boolean widened = true;
      while (widened) {
        widened = false;
        for (int i = 0; i < located.size(); i++) {
          for (int j = i + 1; j < located.size(); j++) {
            Node subject = located.get(i);
            Node object = located.get(j);
            Node subjectContext = contexts.get(subject);
            Node objectContext = contexts.get(object);
            if (subjectContext.equals(objectContext) || subjectContext.isDescendantOf(objectContext)
                    || objectContext.isDescendantOf(subjectContext)) {
              continue;
            }

            Node shared = sharedContext(chains.get(subject), subjectContext, chains.get(object), objectContext,
                    statementNodes.getKey());
            if (shared == null) {
              continue;
            }

            contexts.put(subject, shared);
            contexts.put(object, shared);
            widened = true;
          }
        }
      }
    }

    return contexts;
  }

  @Nullable
  private static Node sharedContext(List<Node> subjectChain, Node subjectContext, List<Node> objectChain, Node objectContext,
                                    Tree statement) {
    List<Node> objectCandidates = objectChain.subList(objectChain.indexOf(objectContext), objectChain.size());
    for (Node candidate : subjectChain.subList(subjectChain.indexOf(subjectContext), subjectChain.size())) {
      Tree tree = candidate.getTree();
      if (tree != statement && !tree.getParents().contains(statement)) {
        return null;
      }
      if (objectCandidates.contains(candidate)) {
        return candidate;
      }
    }

    return null;
  }

  public static Set<Map<Node, Set<Node>>> aggregateBySuccession(List<Node> nodes, Graph<Node, Edge> graph) {
    Set<Node> allowedNodes = new HashSet<>(nodes);

    Set<Map<Node, Set<Node>>> result = new HashSet<>();

    Set<Node> visited = new HashSet<>();
    for (Node node : nodes) {
      if (visited.contains(node)) continue;

      Set<Node> component = new HashSet<>();
      Queue<Node> queue = new LinkedList<>();
      queue.add(node);
      visited.add(node);

      while (!queue.isEmpty()) {
        Node curr = queue.poll();
        component.add(curr);

        for (Edge edge : graph.edgesOf(curr)) {
          if (!edge.getType().equals(EdgeType.SUCCESSION)) {
            continue;
          }

          Node neighbor = graph.getEdgeSource(edge).equals(curr) ? graph.getEdgeTarget(edge) : graph.getEdgeSource(edge);
          if (!allowedNodes.contains(neighbor) || visited.contains(neighbor)) {
            continue;
          }

          visited.add(neighbor);
          queue.add(neighbor);
        }
      }

      List<Node> groupNodes = sortNodes(component);
      Node context = Context.get(graph, groupNodes.get(0)).stream()
              .filter(contextNode -> contextNode.getNodeType().equals(NodeType.LOCATION_CONTEXT)).toList().get(0);

      Map<Node, Set<Node>> group = new HashMap<>();
      group.put(context, new HashSet<>(groupNodes));
      result.add(group);
    }

    return result;
  }

  public static Map<Set<Node>, Set<Node>> aggregateByMapping(List<Node> nodes, Graph<Node, Edge> graph) {
    Set<Node> allowedNodes = new HashSet<>(nodes);
    for (Node node : nodes) {
      allowedNodes.addAll(node.getMappingSources(graph));
      allowedNodes.addAll(node.getMappingTargets(graph));
    }

    Map<Set<Node>, Set<Node>> result = new HashMap<>();

    Set<Node> visited = new HashSet<>();
    for (Node node : nodes) {
      if (visited.contains(node)) continue;

      Set<Node> component = new HashSet<>();
      Queue<Node> queue = new LinkedList<>();
      queue.add(node);
      visited.add(node);

      while (!queue.isEmpty()) {
        Node curr = queue.poll();
        component.add(curr);

        for (Node src : curr.getMappingSources(graph)) {
          if (!visited.contains(src)) {
            visited.add(src);
            queue.add(src);
          }
        }
        for (Node dst : curr.getMappingTargets(graph)) {
          if (!visited.contains(dst)) {
            visited.add(dst);
            queue.add(dst);
          }
        }
      }

      Set<Node> srcNodes = new HashSet<>();
      Set<Node> dstNodes = new HashSet<>();
      for (Node n : component) {
        if (!allowedNodes.contains(n)) continue;
        if (n.isSrc()) srcNodes.add(n);
        else dstNodes.add(n);
      }

      if (!srcNodes.isEmpty() && !dstNodes.isEmpty()) {
        result.put(srcNodes, dstNodes);
      }
    }

    return result;
  }

  public static List<MergeGroup> mappingGroups(List<Node> nodes, Graph<Node, Edge> graph) {
    return aggregateByMapping(nodes, graph).entrySet().stream().map(e -> {
      Set<Node> mappedNodes = new HashSet<>();
      mappedNodes.addAll(e.getKey());
      mappedNodes.addAll(e.getValue());
      return new MergeGroup(mappedNodes);
    }).toList();
  }

  public static List<MergeGroup> getAllMergeGroups(List<Node> mains, Graph<Node, Edge> graph) {
    List<MergeGroup> groups = new ArrayList<>();

    List<MergeGroup> mappingGroups = mappingGroups(mains, graph);
    groups.addAll(mappingGroups);

    // A mapped source is not a main, but its context is printed with the changes of its group, so two groups
    // sharing that context would print it twice
    Set<Node> contextNodes = new LinkedHashSet<>(mains);
    for (MergeGroup mappingGroup : mappingGroups) {
      contextNodes.addAll(mappingGroup.nodes);
    }
    Set<Map<Node, Set<Node>>> contextMappingGroups = aggregateByContextMapping(new ArrayList<>(contextNodes), graph);
    groups.addAll(contextMappingGroups.stream()
            .map(contextAggregatedNodes ->
                    new MergeGroup(contextAggregatedNodes.values().stream().flatMap(Set::stream).collect(Collectors.toSet()))).toList());
    groups.addAll(memberGroups(new ArrayList<>(contextNodes)));
    groups.addAll(headerGroups(new ArrayList<>(contextNodes)));
    groups.addAll(lineGroups(new ArrayList<>(contextNodes)));

    List<Set<Node>> mergedGroups = new ArrayList<>();
    for (MergeGroup group : groups) {
      Set<Node> merged = new HashSet<>(group.nodes);
      boolean widened = true;
      while (widened) {
        widened = mergedGroups.removeIf(mergedGroup -> {
          if (Collections.disjoint(mergedGroup, merged)) {
            return false;
          }

          merged.addAll(mergedGroup);
          return true;
        });
      }
      mergedGroups.add(merged);
    }

    return mergedGroups.stream().map(MergeGroup::new).collect(Collectors.toCollection(ArrayList::new));
  }

  /**
   * The changes as units of the members of a class they lie in, for an element too large to read in one chapter: the
   * changes of one member (a method, a nested class, or the class itself, its header and fields), with the code each is
   * mapped to in its member (code updated in place reads with its counterpart, while code moved into another member
   * reads with the member it arrives in, see {@link #inPlace}) and the changes sharing a line with it (see
   * {@link #shareLine}). A member is told by its location, the class and the member it is printed at,
   * so the two revisions of a member make one unit. The units are in the order of their first changes.
   */
  public static List<Set<Node>> memberUnits(Collection<Node> changes, Graph<Node, Edge> graph) {
    List<Node> nodes = sortNodes(new HashSet<>(changes));
    Map<Node, Node> parents = new HashMap<>();
    nodes.forEach(node -> parents.put(node, node));
    Map<CodeLocation, Node> members = new HashMap<>();
    for (Node node : nodes) {
      Node first = members.putIfAbsent(memberKey(node), node);
      if (first != null) {
        union(parents, first, node);
      }
    }
    // Code updated in its member reads with its counterpart, while code moved into another member reads with the member
    // it arrives in, linked to the place it left by moved_to and moved_from: kept with the member it left, the move ties
    // the two members into one unit larger than the budget (the old migrateSingleIndex of es_123926 with the two methods
    // its code moved into, 7.4k tokens) and makes members relying on each other through it (the AVLGroupTree constructor
    // of es_113613, whose anonymous tree became a nested class its new createIntAvlTree creates)
    for (Node node : nodes) {
      if (!node.isSrc()) {
        continue;
      }
      for (Node target : node.getMappingTargets(graph)) {
        if (parents.containsKey(target) && (memberKey(node).equals(memberKey(target)) || inPlace(node, target, graph))) {
          union(parents, node, target);
        }
      }
    }
    List<MergeGroup> together = new ArrayList<>(lineGroups(nodes));
    together.addAll(headerGroups(nodes));
    together.addAll(leadingComments(nodes));
    for (MergeGroup group : together) {
      Node first = null;
      for (Node node : group.nodes) {
        if (!parents.containsKey(node)) {
          continue;
        }
        if (first == null) {
          first = node;
        } else {
          union(parents, first, node);
        }
      }
    }

    Map<Node, Set<Node>> units = new LinkedHashMap<>();
    for (Node node : nodes) {
      units.computeIfAbsent(find(parents, node), root -> new HashSet<>()).add(node);
    }
    return new ArrayList<>(units.values());
  }

  /**
   * The changes of one member as units of the blocks of its body they lie in, for a member too large to read in one
   * chapter (a new test method of 140 lines with its 38 dependencies in es_114990, read as its parts, see
   * Node#piece): the changes of one statement of the body, with all within it; and the changes of the frame of the member,
   * its header (doc comment, annotations, signature) and its closing line, in both revisions, as a signature reads. A
   * change and its counterpart read together where their statements are mapped to each other, as a statement updated in
   * place; code moved from one statement of the body into another reads with the statement it arrives in, linked to the
   * place it left by moved_to and moved_from, as code moved across members does (see memberUnits). The changes sharing a
   * line read together, and a comment of a part with the code it leads. The units are in the order of their first changes.
   * <p>
   * A reviewer of such a member reads it block by block, each block with the declarations its statements use and the
   * blocks it relies on by the lines they touch, rather than hundreds of lines of one diff with every dependency of all
   * of them in one prompt, where a small model loses the end of it.
   */
  public static List<Set<Node>> blockUnits(Collection<Node> changes, Graph<Node, Edge> graph) {
    List<Node> nodes = sortNodes(new HashSet<>(changes));
    Map<Node, Node> parents = new HashMap<>();
    nodes.forEach(node -> parents.put(node, node));
    Map<BlockKey, Node> blocks = new HashMap<>();
    Map<Node, Tree> statements = new HashMap<>();
    for (Node node : nodes) {
      Tree statement = bodyStatement(node);
      if (statement != null) {
        statements.put(node, statement);
      }
      BlockKey key = statement == null ? new BlockKey(memberKey(node), BlockKey.FRAME)
              : new BlockKey(new FileSpan(node.getSrcDst(), node.getPath(), statement.getPos(), statement.getEndPos()), BlockKey.WHOLE);
      // A part of a statement of the body read as its parts (see cluster.traverse.ChangeParts) is a block of its own, the
      // statements of a try of 79 lines each read with what they use; the code of the statement around its bodies (its
      // header, an else, its catch clauses and closing line) is the frame of that statement, as a signature is of a member
      Node whole = node.getWhole();
      if (whole != null && bodyStatement(whole) != null) {
        FileSpan statementSpan = new FileSpan(whole.getSrcDst(), whole.getPath(), whole.getTree().getPos(), whole.getTree().getEndPos());
        key = new BlockKey(statementSpan, node.isSpan() ? BlockKey.FRAME : node.getTree().getPos());
      }
      Node first = blocks.putIfAbsent(key, node);
      if (first != null) {
        union(parents, first, node);
      }
    }
    for (Node node : nodes) {
      if (!node.isSrc()) {
        continue;
      }
      for (Node target : node.getMappingTargets(graph)) {
        if (parents.containsKey(target) && sameStatement(node, statements.get(node), statements.get(target))) {
          union(parents, node, target);
        }
      }
    }
    List<MergeGroup> together = new ArrayList<>(lineGroups(nodes));
    together.addAll(leadingComments(nodes));
    for (MergeGroup group : together) {
      Node first = null;
      for (Node node : group.nodes) {
        if (first == null) {
          first = node;
        } else {
          union(parents, first, node);
        }
      }
    }

    Map<Node, Set<Node>> units = new LinkedHashMap<>();
    for (Node node : nodes) {
      units.computeIfAbsent(find(parents, node), root -> new HashSet<>()).add(node);
    }
    return new ArrayList<>(units.values());
  }

  /**
   * The first statement each statement read as its parts holds, by the statement, for a statement whose frame holds no
   * code of its own between or after its bodies: its frame (see {@link #blockUnits}) is its header and, in a language
   * closing its blocks, a closing line, as an if with no else or a loop, whose condition is what the statements it holds
   * run under. RM's composite of the statement tells it (see holdsNoCodeAfterBody). A frame holding code between
   * its bodies or after them (an else, a catch, a finally, a do-while condition) reads as the code of the statement it is.
   */
  public static Map<Node, Node> bareFrames(Collection<Node> changes) {
    List<Node> nodes = sortNodes(new HashSet<>(changes));
    Map<Node, List<Node>> frames = new HashMap<>();
    Map<Node, Node> firstHeld = new HashMap<>();
    for (Node node : nodes) {
      Node whole = node.getWhole();
      if (whole == null || bodyStatement(whole) == null) {
        continue;
      }
      if (node.isSpan()) {
        frames.computeIfAbsent(whole, key -> new ArrayList<>()).add(node);
      } else {
        firstHeld.merge(whole, node, (first, other) -> other.getTree().getPos() < first.getTree().getPos() ? other : first);
      }
    }
    Map<Node, Node> bare = new HashMap<>();
    for (Node whole : frames.keySet()) {
      Node held = firstHeld.get(whole);
      if (held != null && holdsNoCodeAfterBody(whole)) {
        bare.put(whole, held);
      }
    }
    return bare;
  }

  // Whether the statement is a composite RM gives with one body and no code of its own after the start of that body, as
  // RM gives its parts in every language: no second body (an else), no catch, finally or else clause of a try, whose
  // statements are its body, and no expression after the start of its body (a do-while condition)
  private static boolean holdsNoCodeAfterBody(Node whole) {
    RMInfo rm = whole.getRM();
    if (rm.statementTree() != whole.getTree() || !(rm.statement() instanceof gr.uom.java.xmi.decomposition.CompositeStatementObject composite)
            || composite.getStatements().isEmpty()) {
      return false;
    }
    if (composite instanceof gr.uom.java.xmi.decomposition.TryStatementObject tryStatement) {
      if (!tryStatement.getCatchClauses().isEmpty() || tryStatement.getFinallyClause() != null || tryStatement.getElseClause() != null) {
        return false;
      }
    } else if (composite.getStatements().size() > 1) {
      return false;
    }
    int bodyStart = composite.getStatements().get(0).getLocationInfo().getStartOffset();
    return composite.getExpressions().stream().allMatch(expression -> expression.getLocationInfo().getStartOffset() < bodyStart);
  }

  /**
   * The places of the body a block of a member (see {@link #blockUnits}) replaces code at: for each statement of the body
   * a change of the block lies in that the other revision does not hold in the body of the member (a statement removed,
   * added, or moved out of or into the member), the gap between the unchanged statements around it, told by the
   * statement of the new revision it follows (or the start of the body). Removed and added statements in one gap replace
   * each other where they stand: the assert and the two assignments of the two-argument ForkingResponseHandlerRunnable
   * constructor of es_109236, moved into the new three-argument constructor, and the this(...) delegation now standing in
   * their place. None for a change of the frame of the member, or of a member whose body has no counterpart.
   */
  // TODO: only the statements of the top level of the body are looked at, so a replacement nested in a statement of it
  //  pairs nothing (rocketmq_8403, netty_14031)
  public static Set<String> replacedGaps(Set<Node> block) {
    Set<String> gaps = new HashSet<>();
    for (Node node : block) {
      Tree statement = bodyStatement(node);
      if (statement == null || statement.getParent() == null) {
        continue;
      }
      Tree body = statement.getParent();
      for (ASTDiff diff : node.getDiffs()) {
        MappingStore mappings = monoMappings(diff);
        boolean src = node.isSrc();
        Tree counterpartBody = src ? mappings.getDstForSrc(body) : mappings.getSrcForDst(body);
        if (counterpartBody == null) {
          continue;
        }
        Tree counterpart = src ? mappings.getDstForSrc(statement) : mappings.getSrcForDst(statement);
        if (counterpart != null && counterpart.getParent() == counterpartBody) {
          // updated in place, it reads with its counterpart already (see blockUnits)
          break;
        }
        List<Tree> siblings = body.getChildren();
        Tree anchor = null;
        for (int i = siblings.indexOf(statement) - 1; i >= 0 && anchor == null; i--) {
          Tree sibling = siblings.get(i);
          Tree siblingCounterpart = src ? mappings.getDstForSrc(sibling) : mappings.getSrcForDst(sibling);
          if (siblingCounterpart != null && siblingCounterpart.getParent() == counterpartBody) {
            anchor = src ? siblingCounterpart : sibling;
          }
        }
        Tree newBody = src ? counterpartBody : body;
        gaps.add(diff.getDstPath() + "@" + newBody.getPos() + (anchor == null ? "^" : "@" + anchor.getPos()));
        break;
      }
    }
    return gaps;
  }

  // The statement of the body of the operation holding the tree of the change that holds it, as RM nests them; none for
  // a change of the header or the closing line of the operation, or of code out of an operation
  @Nullable
  private static Tree bodyStatement(Node node) {
    UMLOperation operation = node.getRM().operation();
    if (operation == null || operation.getBody() == null) {
      return null;
    }
    gr.uom.java.xmi.LocationInfo body = operation.getBody().getCompositeStatement().getLocationInfo();
    Tree tree = node.getTree();
    if (tree.getPos() < body.getStartOffset() || body.getEndOffset() < tree.getEndPos()) {
      return null;
    }
    for (Tree ancestor = tree; ancestor.getParent() != null; ancestor = ancestor.getParent()) {
      Tree parent = ancestor.getParent();
      if (parent.getPos() == body.getStartOffset() && parent.getEndPos() == body.getEndOffset()) {
        return ancestor;
      }
    }
    return null;
  }

  // Whether the statements of the body holding a change of the revision before and one of the revision after are mapped
  // to each other: the code stays in its block. Changes of the frame are together already
  private static boolean sameStatement(Node source, @Nullable Tree sourceStatement, @Nullable Tree targetStatement) {
    if (sourceStatement == null || targetStatement == null) {
      return false;
    }
    for (ASTDiff diff : source.getDiffs()) {
      if (monoMappings(diff).getDstForSrc(sourceStatement) == targetStatement) {
        return true;
      }
    }
    return false;
  }

  // A comment that is a part of a change too large for a chapter (see Node#piece) leads the code right after it, as the
  // comment explaining a statement or a member: apart, the comment reads in one chapter and what it explains in another
  private static List<MergeGroup> leadingComments(List<Node> nodes) {
    List<MergeGroup> groups = new ArrayList<>();
    for (int i = 0; i + 1 < nodes.size(); i++) {
      Node comment = nodes.get(i);
      Node next = nodes.get(i + 1);
      if (comment.getWhole() != null && comment.getWhole() == next.getWhole() && isComment(comment)) {
        groups.add(new MergeGroup(new HashSet<>(Set.of(comment, next))));
      }
    }
    return groups;
  }

  /**
   * Whether the change is a comment added or removed whole in the preamble of its file, before the package declaration and
   * the imports RM gives of it: the license header of a file added or removed whole, which reads with the header of the
   * class of the file and prints nothing (see ContextGroups#preambleEnd).
   */
  public static boolean isPreambleComment(Node node) {
    if (!node.getNodeType().equals(NodeType.ADDITION) && !node.getNodeType().equals(NodeType.DELETION) || !isComment(node)) {
      return false;
    }
    int preambleEnd = node.getRM().fileParts().stream().mapToInt(gr.uom.java.xmi.LocationInfo::getEndOffset).max().orElse(-1);
    return node.getTree().getEndPos() <= preambleEnd;
  }

  private static boolean isComment(Node node) {
    Tree tree = node.getTree();
    return node.getFileComments().stream().anyMatch(comment -> comment[0] == tree.getPos() && comment[1] == tree.getEndPos() - 1);
  }

  // The location of the member of its class a change lies in or declares: the class and the member right under it, as
  // the location of the change names them, without the directories of its file, which a moved file changes
  private static CodeLocation memberKey(Node node) {
    CodeLocation location = node.getInclusiveLocation();
    return new CodeLocation(location.fileName(), location.outermost(2).members());
  }

  // A block of a member: the frame of the member (memberKey) or of a statement of its body read as its parts, the
  // statement as a whole, or the part of it starting at the offset
  private record BlockKey(Object holder, int part) {
    static final int FRAME = -1;
    static final int WHOLE = -2;
  }

  // The code from one offset to another of a file of a revision
  private record FileSpan(SrcDst srcDst, String path, int start, int end) {
  }

  // Whether code mapped across the revisions stays in its member: the members holding its two sides (see memberOf) are
  // mapped to each other, as a method updated in place, renamed or given another signature. Where a side has no member
  // known in the graph, the code is taken to stay
  private static boolean inPlace(Node source, Node target, Graph<Node, Edge> graph) {
    Node sourceMember = memberOf(source, graph);
    Node targetMember = memberOf(target, graph);
    return sourceMember == null || targetMember == null || sourceMember.getMappingTargets(graph).contains(targetMember);
  }

  // The declaration of the member of its class the node lies in or declares, as memberKey names it: the declaration right
  // under the outermost one holding the node (the class itself for a field or its header), from the location contexts of
  // the node in the graph and the node itself when it declares a member
  @Nullable
  private static Node memberOf(Node node, Graph<Node, Edge> graph) {
    // The file root holds the outermost class, which memberKey names by itself
    Constants constants = new Constants(node.getPath());
    List<Node> declarations = new ArrayList<>();
    if (Context.isLocationContext(node.getPath(), node.getTree().getType().name) && !constants.isRoot(node.getTree().getType().name)) {
      declarations.add(node);
    }
    for (Node context : Context.get(graph, node)) {
      if (context.getNodeType().equals(NodeType.LOCATION_CONTEXT) && !constants.isRoot(context.getTree().getType().name)) {
        declarations.add(context);
      }
    }
    if (declarations.isEmpty()) {
      return null;
    }
    return declarations.get(Math.max(0, declarations.size() - 2));
  }

  private static Node find(Map<Node, Node> parents, Node node) {
    Node root = node;
    while (parents.get(root) != root) {
      root = parents.get(root);
    }
    parents.put(node, root);
    return root;
  }

  private static void union(Map<Node, Node> parents, Node node, Node other) {
    Node root = find(parents, node);
    Node otherRoot = find(parents, other);
    if (root != otherRoot) {
      parents.put(otherRoot, root);
    }
  }

  // The changes of one method read together, one after the other, rather than wherever what they rely on puts each
  private static List<MergeGroup> memberGroups(List<Node> nodes) {
    Map<String, Set<Node>> memberNodes = new LinkedHashMap<>();
    for (Node node : nodes) {
      UMLOperation member = node.getRM().operation();
      if (member != null) {
        memberNodes.computeIfAbsent(node.getSrcDst() + node.getPath() + "@" + member.getLocationInfo().getStartOffset(),
                key -> new HashSet<>()).add(node);
      }
    }

    return memberNodes.values().stream().filter(group -> group.size() > 1).map(MergeGroup::new).toList();
  }

  // Changes printed on one line read together, as a comment moved onto the line of the field it describes and the
  // changes of the field: apart, each would print the line. The nodes are the ones the element prints, the mains and the
  // counterparts printed with them (the new side of a comment updated in place is the counterpart of the old comment)
  private static List<MergeGroup> lineGroups(List<Node> nodes) {
    List<MergeGroup> groups = new ArrayList<>();
    for (int i = 0; i < nodes.size(); i++) {
      for (int j = i + 1; j < nodes.size(); j++) {
        if (shareLine(nodes.get(i), nodes.get(j))) {
          groups.add(new MergeGroup(new HashSet<>(Set.of(nodes.get(i), nodes.get(j)))));
        }
      }
    }
    return groups;
  }

  /**
   * Whether the two changes are printed on one line: they share a line of their revision, or one of them shares a line
   * with code of its revision whose counterpart lies on a line of the other. A field whose initializer is removed and
   * whose comment moves onto its new line (es_110046 tokenToParam) changes only its old line, and its diff prints the new
   * line as the partner of the old one; the comment's diff prints that new line too. Apart, the line reads twice, in two
   * diffs that each tell half of what happened to it, and a reviewer cannot tell from either that the other exists.
   */
  public static boolean shareLine(Node node, Node other) {
    if (node.getSrcDst().equals(other.getSrcDst())) {
      if (!node.getPath().equals(other.getPath())) {
        return false;
      }
      TreeUtilFunctions.LineRange range = lines(node);
      TreeUtilFunctions.LineRange otherRange = lines(other);
      return range.startLine() <= otherRange.endLine() && otherRange.startLine() <= range.endLine();
    }
    return partnerOn(node, other) || partnerOn(other, node);
  }

  private static TreeUtilFunctions.LineRange lines(Node node) {
    return TreeUtilFunctions.getLineRange(node.getTree(), node.getFileContent());
  }

  // Whether code sharing the lines of the change has its counterpart on the lines of the other change
  private static boolean partnerOn(Node change, Node other) {
    Partner partner = PARTNERS.computeIfAbsent(change, MergeGroup::partnerOf);
    if (partner.root() == null || partner.root() != TreeUtilFunctions.getFinalRoot(other.getTree())) {
      return false;
    }
    TreeUtilFunctions.LineRange otherRange = lines(other);
    return partner.counterparts().stream().map(counterpart -> TreeUtilFunctions.getLineRange(counterpart, other.getFileContent()).startLine())
            .anyMatch(line -> otherRange.startLine() <= line && line <= otherRange.endLine());
  }

  // The counterparts in the other revision of the code sharing the lines of the change, in the tree of one file there: the code of those lines is the outermost code holding the change within them, and its leaves
  // outside the change are mapped to the other revision
  private static Partner partnerOf(Node change) {
    TreeUtilFunctions.LineRange range = lines(change);
    Tree line = change.getTree();
    while (line.getParent() != null) {
      TreeUtilFunctions.LineRange parentRange = TreeUtilFunctions.getLineRange(line.getParent(), change.getFileContent());
      if (parentRange.startLine() < range.startLine() || range.endLine() < parentRange.endLine()) {
        break;
      }
      line = line.getParent();
    }
    Tree root = null;
    List<Tree> counterparts = new ArrayList<>();
    if (line == change.getTree()) {
      return new Partner(null, counterparts);
    }
    for (Tree leaf : line.getDescendants()) {
      if (!leaf.getChildren().isEmpty() || leaf == change.getTree() || leaf.getParents().contains(change.getTree())) {
        continue;
      }
      for (ASTDiff diff : change.getDiffs()) {
        MappingStore mappingStore = monoMappings(diff);
        Tree counterpart = change.isSrc() ? mappingStore.getDstForSrc(leaf) : mappingStore.getSrcForDst(leaf);
        if (counterpart == null) {
          continue;
        }
        Tree counterpartRoot = TreeUtilFunctions.getFinalRoot(counterpart);
        if (root == null) {
          root = counterpartRoot;
        }
        if (counterpartRoot == root) {
          counterparts.add(counterpart);
        }
        break;
      }
    }
    return new Partner(root, counterparts);
  }

  private record Partner(@Nullable Tree root, List<Tree> counterparts) {
  }

  private static final Map<Node, Partner> PARTNERS = Collections.synchronizedMap(new WeakHashMap<>());

  // The one-to-one mappings of each diff, which its mapping store rebuilds on every call. A diff equals any diff of the
  // same paths, also one of an earlier build not yet collected, whose mappings hold the trees of that build: an entry
  // serves only the diff it was built from
  private static final Map<ASTDiff, MonoMappings> MONO_MAPPINGS = new WeakHashMap<>();

  private record MonoMappings(java.lang.ref.WeakReference<ASTDiff> diff, MappingStore mappings) {
  }

  // The mono mappings of the diff, built once for it
  public static MappingStore mappingsOf(ASTDiff diff) {
    return monoMappings(diff);
  }

  private static MappingStore monoMappings(ASTDiff diff) {
    synchronized (MONO_MAPPINGS) {
      MonoMappings cached = MONO_MAPPINGS.get(diff);
      if (cached != null && cached.diff().get() == diff) {
        return cached.mappings();
      }
      MappingStore mappings = diff.getAllMappings().getMonoMappingStore();
      // A put over an equal key keeps that key, the other diff, whose collection would drop the entry
      MONO_MAPPINGS.remove(diff);
      MONO_MAPPINGS.put(diff, new MonoMappings(new java.lang.ref.WeakReference<>(diff), mappings));
      return mappings;
    }
  }

  // The changes of the header of one type read together too, as the changes of a signature do. A group is of one side:
  // the code one revision removes from the header and the code the other adds read in one element, as the two sides of
  // an update (see StructuralRelations#processHeaderSides), and the diff of the type header prints both revisions of its line
  // TODO: the header of a renamed class and a member removed from it read as diffs apart, the removal located at the
  //  class before, so the rename reads without what the class lost and the removal without what the class became; in
  //  chapters the two may part, the chapter of the rename relying on nothing (netty_14031: configure() of merged tests)
  private static List<MergeGroup> headerGroups(List<Node> nodes) {
    Map<String, Set<Node>> headerNodes = new LinkedHashMap<>();
    for (Node node : nodes) {
      UMLClass type = node.getRM().type();
      if (type != null && RMInfo.headerChild(node.getTree(), node.getRM().typeHeader()) != null) {
        headerNodes.computeIfAbsent(node.getSrcDst() + node.getPath() + "@" + type.getLocationInfo().getStartOffset(),
                key -> new HashSet<>()).add(node);
      }
    }

    return headerNodes.values().stream().filter(group -> group.size() > 1).map(MergeGroup::new).toList();
  }

  // The header of a declaration, which reads as one diff ending at the line declaring it: the header of a class, or all
  // of an operation but its body (its doc comment, annotations, modifiers and signature), as RM gives them
  public static List<Tree> declarationHeader(Node declaration) {
    return declaration.getRM().header();
  }

  // The part of the header of the declaration that the tree lies in
  @Nullable
  public static Tree headerChild(Tree tree, Node declaration) {
    return RMInfo.headerChild(tree, declaration.getRM().header());
  }

  public static List<Map<Node, Set<Node>>> orderContextGroups(Set<Map<Node, Set<Node>>> contextGroups,
                                                              Set<Node> mains, List<TraversalPattern> leaves) {
    Map<Node, Integer> leafIndex = leafIndex(leaves);
    Map<Node, Integer> changeIndex = changeIndex(mains);

    Comparator<Map<Node, Set<Node>>> byLatestLeaf =
            Comparator.comparingInt(group -> changesOf(group).stream()
                    .mapToInt(node -> leafIndex.getOrDefault(node, -1))
                    .max().orElse(-1));
    Comparator<Map<Node, Set<Node>>> byEarliestChange =
            Comparator.comparingInt(group -> changesOf(group).stream()
                    .mapToInt(node -> changeIndex.getOrDefault(node, Integer.MAX_VALUE))
                    .min().orElse(Integer.MAX_VALUE));
    Comparator<Map<Node, Set<Node>>> byContextPosition =
            Comparator.comparing((Map<Node, Set<Node>> group) -> MergeGroup.sortNodes(group.keySet()).get(0),
                    Node.COMPARATOR);

    return contextGroups.stream().sorted(byLatestLeaf.thenComparing(byEarliestChange).thenComparing(byContextPosition)).toList();
  }

  private static Map<Node, Integer> leafIndex(List<TraversalPattern> leaves) {
    Map<Node, Integer> leafIndex = new HashMap<>();
    for (int i = 0; i < leaves.size(); i++) {
      for (Node main : leaves.get(i).getMains()) {
        leafIndex.merge(main, i, Math::max);
      }
    }

    return leafIndex;
  }

  private static Map<Node, Integer> changeIndex(Set<Node> mains) {
    List<Node> printedChanges = new ArrayList<>();
    printedChanges.addAll(sortNodes(mains.stream().filter(Node::isSrc).collect(Collectors.toSet())));
    printedChanges.addAll(sortNodes(mains.stream().filter(Node::isDst).collect(Collectors.toSet())));

    Map<Node, Integer> changeIndex = new HashMap<>();
    for (int i = 0; i < printedChanges.size(); i++) {
      changeIndex.put(printedChanges.get(i), i);
    }
    return changeIndex;
  }

  public static Map<Integer, List<Node>> dependenciesIndex(List<Node> localSides, Map<Node, Set<Node>> mainsToSides,
                                                           List<Map<Node, Set<Node>>> contextGroups) {
    Map<Integer, List<Node>> placed = new HashMap<>();
    if (localSides.isEmpty()) {
      return placed;
    }

    Set<Node> dependencies = new HashSet<>(localSides);
    Map<Node, Set<Node>> relyingChanges = new HashMap<>();
    for (Map.Entry<Node, Set<Node>> mainToSides : mainsToSides.entrySet()) {
      for (Node side : mainToSides.getValue()) {
        if (dependencies.contains(side)) {
          relyingChanges.computeIfAbsent(side, s -> new HashSet<>()).add(mainToSides.getKey());
        }
      }
    }

    List<Set<Node>> changesPerGroup = contextGroups.stream().map(MergeGroup::changesOf).toList();
    for (Node dependency : localSides) {
      Set<Node> relying = relyingChanges.getOrDefault(dependency, Set.of());

      int index = 0;
      for (int i = 0; i < changesPerGroup.size(); i++) {
        if (!Collections.disjoint(changesPerGroup.get(i), relying)) {
          index = i;
          break;
        }
      }

      placed.computeIfAbsent(index, i -> new ArrayList<>()).add(dependency);
    }
    placed.replaceAll((index, deps) -> deps.stream().sorted(Node.DEPENDENCY_COMPARATOR).toList());

    return placed;
  }

  public static Set<Node> changesOf(Map<Node, Set<Node>> contextGroup) {
    return contextGroup.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
  }
}
