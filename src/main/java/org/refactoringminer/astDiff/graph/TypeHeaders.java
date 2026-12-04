package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import javax.annotation.Nullable;
import org.jgrapht.Graph;

/**
 * The header of a type, from its signature to its body, by which code relying on what the type is reads: the changes of
 * the header, or a dependency of the header alone, and the node of a class.
 */
final class TypeHeaders {
  private final ContentsContexts contentsContexts;
  private final RMIndex rmIndex;
  private final Graph<Node, Edge> graph;
  private final NetworkGraph network;
  private final CodeTrees codeTrees;
  private final ChangeLocator locator;

  TypeHeaders(ContentsContexts contentsContexts, RMIndex rmIndex, Graph<Node, Edge> graph, NetworkGraph network,
          CodeTrees codeTrees, ChangeLocator locator) {
    this.contentsContexts = contentsContexts;
    this.rmIndex = rmIndex;
    this.graph = graph;
    this.network = network;
    this.codeTrees = codeTrees;
    this.locator = locator;
  }

  // The header of a type in a revision: its declaration, the offsets from its signature to the end of its header, and
  // the changes overlapping them
  record TypeHeader(String path, Tree declaration, int start, int end, List<Node> changes) {

    boolean holds(Node node) {
      return node.getPath().equals(path) && start <= node.getTree().getPos() && node.getTree().getEndPos() <= end;
    }
  }

  @Nullable
  TypeHeader typeHeader(UMLAbstractClass umlClass, SrcDst srcDst) {
    Tree declaration = codeTrees.declarationTree(srcDst, umlClass.getLocationInfo());
    if (declaration == null) {
      return null;
    }
    String path = umlClass.getLocationInfo().getFilePath();
    RMInfo rm = new Node(contentsContexts, network.queries(), path, srcDst, declaration, null, NodeType.EXTENSION)
            .getRM();
    if (rm.declaredClass() == null || rm.header().isEmpty()) {
      return null;
    }
    int start = rmIndex.typeCodeStart(srcDst, path, declaration);
    int end = rm.header().get(rm.header().size() - 1).getEndPos();
    List<Node> headerChanges = locator.changesOverlapping(path, srcDst, start, end);
    return new TypeHeader(path, declaration, start, end, headerChanges);
  }

  // The header of the type, by which code relying on what the type is reads: the changes of the header where the changes
  // edit it (a new class, a changed extends clause), whose diff shows it, else a dependency of the header alone, from its
  // signature to its body, which a node of its own spans: a node of the whole type would count as showing its members
  // too, swallowing the usages and the dependencies within them (netty_14332)
  List<Node> typeHeaderNodes(UMLAbstractClass umlClass, SrcDst srcDst) {
    TypeHeader header = typeHeader(umlClass, srcDst);
    if (header == null) {
      return List.of();
    }
    return !header.changes().isEmpty() ? header.changes() : List.of(typeHeaderExtension(header, srcDst));
  }

  // A dependency of the header alone, which reads by its lines and ... for its body (see Node#isTypeHeader)
  Node typeHeaderExtension(TypeHeader typeHeader, SrcDst srcDst) {
    com.github.gumtreediff.tree.DefaultTree header = new com.github.gumtreediff.tree.DefaultTree(typeHeader.declaration().getType());
    header.setPos(typeHeader.start());
    header.setLength(typeHeader.end() - typeHeader.start());
    header.setParent(typeHeader.declaration());
    Node headerNode = new Node(contentsContexts, network.queries(), typeHeader.path(), srcDst, header, null,
            NodeType.EXTENSION);
    headerNode.markTypeHeader();
    Node added = network.addNode(headerNode);
    added.markTypeHeader();
    return added;
  }

  static boolean isTypeHeaderPart(Node node) {
    return node.getRM().type() != null && RMInfo.headerChild(node.getTree(), node.getRM().typeHeader()) != null;
  }

  @Nullable
  Node getClassNode(UMLAbstractClass umlClass, SrcDst srcDst) {
    Optional<Node> optionalClassNode = graph.vertexSet().stream().filter(node -> !node.isExtension()
            && node.getSrcDst().equals(srcDst) && node.getUMLs() != null && node.getUMLs().umlClasses.contains(umlClass)).findFirst();
    if (optionalClassNode.isEmpty()) {
      return null;
    }

    Node classNode = optionalClassNode.get();
    classNode.addIdentifier(umlClass.getNonQualifiedName());

    return classNode;
  }
}
