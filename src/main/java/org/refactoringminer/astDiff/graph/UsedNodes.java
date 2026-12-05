package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import java.util.Map.Entry;
import java.util.function.Function;
import javax.annotation.Nullable;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

/**
 * Pushes the declarations a change uses: a changed declaration by its changes, an unchanged one as an extension node, a
 * record component by the header of its record.
 */
final class UsedNodes {
  private final ContentsContexts contentsContexts;
  private final NetworkGraph network;
  private final Counterparts counterparts;
  private final ChangeLocator locator;
  private final TypeHeaders typeHeaders;

  UsedNodes(ContentsContexts contentsContexts, NetworkGraph network, Counterparts counterparts, ChangeLocator locator,
          TypeHeaders typeHeaders) {
    this.contentsContexts = contentsContexts;
    this.network = network;
    this.counterparts = counterparts;
    this.locator = locator;
    this.typeHeaders = typeHeaders;
  }

  // Relates each use to the nodes pushed for it (see pushUsedNodes)
  void addDefUses(HashMap<Node, Set<Node>> usesUsedNodes) {
    for (Entry<Node, Set<Node>> useUsedNodes : usesUsedNodes.entrySet()) {
      for (Node usedNode : useUsedNodes.getValue()) {
        network.addDefUse(usedNode, useUsedNodes.getKey());
      }
    }
  }

  // A change carrying code over as it is uses the declarations of that code anew only when the declaration is changed;
  // an unchanged declaration is an extension of the changes editing a use of it only, unless it is a bare name
  // The tree of the declaration its extension nodes stand for; null when no use is given
  @Nullable
  Tree pushUsedNodes(HashMap<Node, Set<Node>> usesUsedNodes, Set<Node> useNodes, Set<Node> editingUseNodes,
                             LocationInfo usedLocation, Function<Tree, Tree> treeTransformer, boolean bareName, SrcDst srcDst) {
    if (useNodes.isEmpty()) {
      return null;
    }

    Tree usedRootTree = contentsContexts.getRoot(srcDst, usedLocation.getFilePath());
    Tree usedTree = TreeUtilFunctions.findByLocationInfo(usedRootTree, usedLocation, new Constants(usedLocation.getFilePath()));
    if (usedTree != null && treeTransformer != null) {
      usedTree = treeTransformer.apply(usedTree);
    }
    int usedStart = usedTree == null ? usedLocation.getStartOffset() : usedTree.getPos();
    int usedEnd = usedTree == null ? usedLocation.getEndOffset() : usedTree.getEndPos();

    List<Node> usedNodes = locator.changesOverlapping(usedLocation.getFilePath(), srcDst, usedStart, usedEnd);
    // The changes of the declaration itself hold it; those of its counterpart are code of the other revision, which hold
    // the counterpart of the declaration: a use of the unchanged constructor of the revision before relies on the change
    // making it private by that constructor as it is after (es_113613 HybridDigest), not on all of the change
    Tree usedPart = usedTree;
    if (usedNodes.isEmpty() && usedTree != null) {
      Pair<String, Tree> counterpart = counterparts.counterpartDeclaration(srcDst, usedLocation.getFilePath(), usedTree);
      usedNodes = locator.counterpartChanges(srcDst, usedLocation.getFilePath(), usedTree);
      usedPart = counterpart == null ? null : counterpart.second;
    }
    if (!usedNodes.isEmpty()) {
      // A changed declaration is no extension, but its uses outside it rely on its changes as they would on it
      for (Node useNode : useNodes) {
        if (useNode.getPath().equals(usedLocation.getFilePath()) && usedStart <= useNode.getTree().getPos()
                && useNode.getTree().getEndPos() <= usedEnd) {
          continue;
        }

        usesUsedNodes.computeIfAbsent(useNode, node -> new HashSet<>()).addAll(usedNodes);
        if (usedPart != null) {
          for (Node usedNode : usedNodes) {
            network.pendUsedParts(useNode, usedNode, List.of(usedPart));
          }
        }
      }
      return null;
    }

    if (bareName) {
      return null;
    }

    for (Node useNode : editingUseNodes) {
      if (locator.isInRemovedClass(useNode)) {
        continue;
      }

      Node usedExtensionNode = network.addExtensionNode(usedTree, useNode);

      usesUsedNodes.putIfAbsent(useNode, new HashSet<>());
      usesUsedNodes.get(useNode).add(usedExtensionNode);
    }
    return usedTree;
  }

  // A record component is declared by the header of its record, which names every component it holds and its supertypes:
  // the code reading a component, by its name or by the accessor the record declares for it, relies on that header as
  // code reading a field relies on the field declaration (see pushUsedNodes). The component alone (`GroupingAggregatorFunction
  // next` at the location of the record, es_115312) reads like a field or a parameter, so a reviewer, a small model above
  // all, does not see that the call is an accessor returning what the record holds, nor what else it holds (the filter
  // the fix leaves behind); and the components of one record a change reads print as fragments of one declaration, one
  // dependency each (handler and action of Transport.ResponseContext, es_109236). The header reads them in one
  // dependency, the body as ..., as the header of an exception type a catch names does (see
  // TypeRelations#processTypeHeaders). A creation running the implicit canonical constructor reads all its components
  // (see DependencyRelations#processExtensions)
  // TODO: the parts of a changed header are its component trees, printed without the header's own line naming the
  //  record (es_106531)
  void pushRecordHeaderUsedNodes(HashMap<Node, Set<Node>> usesUsedNodes, Set<Node> useNodes, Set<Node> editingUseNodes,
                                         UMLAbstractClass record, List<UMLAttribute> components, SrcDst srcDst) {
    if (useNodes.isEmpty()) {
      return;
    }
    TypeHeaders.TypeHeader header = typeHeaders.typeHeader(record, srcDst);
    if (header == null) {
      for (UMLAttribute component : components) {
        pushUsedNodes(usesUsedNodes, useNodes, editingUseNodes, component.getLocationInfo(), null, false, srcDst);
      }
      return;
    }
    if (!header.changes().isEmpty()) {
      // A changed header is no extension, but the code reading its components relies on its changes as it would on it,
      // by the components it reads
      List<Tree> componentTrees = new ArrayList<>();
      for (UMLAttribute component : components) {
        LocationInfo location = component.getLocationInfo();
        Tree componentTree = TreeUtilFunctions.findByLocationInfo(contentsContexts.getRoot(srcDst, location.getFilePath()), location,
                new Constants(location.getFilePath()));
        if (componentTree != null) {
          componentTrees.add(componentTree);
        }
      }
      for (Node useNode : useNodes) {
        if (header.holds(useNode)) {
          continue;
        }
        usesUsedNodes.computeIfAbsent(useNode, node -> new HashSet<>()).addAll(header.changes());
        for (Node headerChange : header.changes()) {
          network.pendUsedParts(useNode, headerChange, componentTrees);
        }
      }
      return;
    }
    List<Node> relying = editingUseNodes.stream().filter(useNode -> !header.holds(useNode) && !locator.isInRemovedClass(useNode)).toList();
    if (relying.isEmpty()) {
      return;
    }
    Node headerNode = typeHeaders.typeHeaderExtension(header, srcDst);
    for (Node useNode : relying) {
      usesUsedNodes.computeIfAbsent(useNode, node -> new HashSet<>()).add(headerNode);
    }
  }
}
