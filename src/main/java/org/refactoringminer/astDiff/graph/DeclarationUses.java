package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import java.util.Map.Entry;
import javax.annotation.Nullable;
import org.jgrapht.Graph;

/**
 * The changes using the declarations other changes make: the calls of a changed operation, the reads of a changed field or
 * local, the arguments passed to a changed parameter.
 */
final class DeclarationUses {
  private final Graph<Node, Edge> graph;
  private final CodeTrees codeTrees;
  private final UseSites useSites;

  DeclarationUses(NetworkContext shared) {
    this.graph = shared.graph();
    this.codeTrees = shared.codeTrees();
    this.useSites = shared.useSites();
  }

  void processDefUse() {
    List<Node> nodes = graph.vertexSet().stream().filter(node -> !node.isExtension()).toList();
    for (Node node : nodes) {
      // This method is only for subclass relations (operations, attributes, and below), so the only LOCATION_CONTEXT
      // which could contribute to this method would be method which will be handled by the potential
      // SEMANTIC_CONTEXT with the same method tree. So no need to handle LOCATION_CONTEXT here
      if (node.getNodeType().equals(NodeType.LOCATION_CONTEXT)) {
        continue;
      }

      UMLs umls = node.getUMLs();
      if (umls == null) {
        continue;
      }

      // The changes using the node, each with the declarations of the node it uses: the method it calls, the field it
      // reads, the method it passes an argument to; none for a use of a local, which reads with the code around it
      Map<Node, Set<Tree>> defUseTargets = new LinkedHashMap<>();
      Set<Node> wholeTargets = new HashSet<>();

      for (UMLOperation operation : umls.umlOperations) {
        node.addIdentifier(operation.getName());
        pushTargets(defUseTargets, wholeTargets, useSites.getInvocationNodes(operation, node.getSrcDst(), false),
                codeTrees.declarationTree(node.getSrcDst(), operation.getLocationInfo()));
      }

      for (UMLAttribute attribute : umls.umlAttributes) {
        node.addIdentifier(attribute.getVariableDeclaration().getVariableName());
        // A field is declared by its field declaration, which holds its type (see RMCode#fieldDeclaration)
        Tree declaration = codeTrees.declarationTree(node.getSrcDst(), RMCode.fieldDeclaration(attribute));
        pushTargets(defUseTargets, wholeTargets, useSites.getAccessNodes(attribute, node.getSrcDst(), false), declaration);
      }

      for (VariableDeclaration variableDeclaration : umls.variableDeclarations) {
        node.addIdentifier(variableDeclaration.getVariableName());
        pushTargets(defUseTargets, wholeTargets, useSites.findAccessNodes(variableDeclaration.getVariableName(),
                variableDeclaration.getScope().getStatementsInScopeUsingVariable(), node.getSrcDst(), false, variableDeclaration.getLocationInfo()), null);
      }

      for (Entry<UMLOperation, Set<VariableDeclaration>> operationParameters : umls.operationParameters.entrySet()) {
        for (VariableDeclaration operationParameter : operationParameters.getValue()) {
          node.addIdentifier(operationParameter.getVariableName());
          pushTargets(defUseTargets, wholeTargets, useSites.getArgumentNodes(operationParameters.getKey(), operationParameter, node.getSrcDst()),
                  codeTrees.declarationTree(node.getSrcDst(), operationParameters.getKey().getLocationInfo()));
        }
      }

      for (Entry<Node, Set<Tree>> defUseTarget : defUseTargets.entrySet()) {
        if (!node.equals(defUseTarget.getKey())) {
          graph.addEdge(node, defUseTarget.getKey(),
                  new Edge(EdgeType.DEF_USE, wholeTargets.contains(defUseTarget.getKey()) ? null : defUseTarget.getValue()));
        }
      }
    }
  }

  private static void pushTargets(Map<Node, Set<Tree>> targets, Set<Node> wholeTargets, Set<Node> using, @Nullable Tree declaration) {
    for (Node target : using) {
      Set<Tree> declarations = targets.computeIfAbsent(target, key -> new LinkedHashSet<>());
      if (declaration == null) {
        wholeTargets.add(target);
      } else {
        declarations.add(declaration);
      }
    }
  }
}
