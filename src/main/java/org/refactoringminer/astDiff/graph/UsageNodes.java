package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import java.util.Map.Entry;
import javax.annotation.Nullable;

/**
 * The usages of changed code: the unchanged statement holding a use of a changed member, and the statements reading the
 * local the use is kept in.
 */
final class UsageNodes {
  private final ContentsContexts contentsContexts;
  private final RMIndex rmIndex;
  private final StatementFlow statementFlow;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final NetworkGraph network;
  private final CodeTrees codeTrees;

  UsageNodes(ContentsContexts contentsContexts, RMIndex rmIndex, StatementFlow statementFlow,
          ReceiverTypeResolver receiverTypeResolver, NetworkGraph network, CodeTrees codeTrees) {
    this.contentsContexts = contentsContexts;
    this.rmIndex = rmIndex;
    this.statementFlow = statementFlow;
    this.receiverTypeResolver = receiverTypeResolver;
    this.network = network;
    this.codeTrees = codeTrees;
  }

  // The statement holding the use, or the field declaration when it is no statement of a body. A field read into a local
  // is the field under another name, so the statements reading the local use it too; the result of a call kept in a local
  // is a value derived from it, which the code reading the local works on further (see localUsers)
  void addUsage(SrcDst srcDst, LocationInfo use, LocationInfo member, List<Node> changes) {
    addUsage(srcDst, use, member, changes, Map.of());
  }

  // The usage relies on each change by the member it uses, or by the declaration given for the change, as the override
  // a call of the overridden member runs (see UsageRelations#processDispatch)
  void addUsage(SrcDst srcDst, LocationInfo use, LocationInfo member, List<Node> changes, Map<Node, Set<Tree>> changeParts) {
    if (member.getFilePath().equals(use.getFilePath()) && member.subsumes(use)) {
      return;
    }
    Tree useTree = codeTrees.declarationTree(srcDst, use);
    if (useTree == null) {
      return;
    }
    Tree usingTree = rmIndex.innermostStatement(srcDst, use.getFilePath(), useTree);
    if (usingTree == null) {
      RMInfo rm = rmIndex.locate(srcDst, use.getFilePath(), useTree);
      usingTree = rm.simpleStatement() != null ? rm.simpleStatement() : useTree;
    }

    Map<Tree, List<Tree>> usingTrees = new LinkedHashMap<>();
    usingTrees.put(usingTree, List.of(useTree));
    localUsers(srcDst, use.getFilePath(), usingTree, use).forEach(usingTrees::putIfAbsent);
    for (Entry<Tree, List<Tree>> using : usingTrees.entrySet()) {
      Node usage = network.addNode(new Node(contentsContexts, network.queries(), use.getFilePath(), srcDst, using.getKey(), null, NodeType.EXTENSION));
      // The statement holding the use reads by the code of it holding the use, a statement reading the local the use is
      // kept in by the code of it holding the reads
      using.getValue().forEach(usage::addUse);
      // The usage uses the member of the changes, which a change calling it from the member of the usage relies on by
      // (see DerivedRelations#processShownUsages)
      Tree memberTree = codeTrees.declarationTree(srcDst, member);
      for (Node change : changes) {
        Set<Tree> parts = changeParts.get(change);
        if (parts != null) {
          network.addDefUse(change, usage, parts);
        } else {
          network.addDefUse(change, usage, memberTree);
        }
      }
    }
  }

  // The qualified name of the class of the platform library the type the local declares names, in the class owning it
  @Nullable
  private String libraryTypeName(SrcDst srcDst, VariableDeclaration local) {
    UMLAbstractClass owner = local.getType() == null ? null : rmIndex.ownerOf(srcDst, local.getLocationInfo());
    return owner == null ? null : receiverTypeResolver.libraryClassName(local.getType().getClassType(), owner);
  }

  // The value a statement keeps in a local takes effect where the local is read: the readers that definition reaches
  // (see DataFlow#readersReached), a composite statement by the parts of its header reading it, as its body is not where
  // the value is read. The local is one the statement declares with a value holding the use, or assigns such a value to
  // Each reader is given with the names of it reading the local, its uses
  // TODO: the readers are usages of every change of the called member (BehaviorChanges#changesBehavior), also of
  // changes lying within
  //  throw statements only, which leave the value kept as it was (netty_14562)
  private Map<Tree, List<Tree>> localUsers(SrcDst srcDst, String path, Tree statementTree, LocationInfo use) {
    AbstractStatement statement = rmIndex.statementAt(srcDst, path, statementTree);
    if (statement == null || statement instanceof CompositeStatementObject) {
      return Map.of();
    }

    Map<Tree, List<Tree>> users = new LinkedHashMap<>();
    for (VariableDeclaration local : RMCode.keepingLocals(statement, use)) {
      for (AbstractStatement reader : statementFlow.readersReached(statement, local)) {
        List<AbstractCodeFragment> reading = reader instanceof CompositeStatementObject composite
                ? composite.getExpressions().stream().filter(expression -> DataFlow.readsIn(expression, local))
                .map(expression -> (AbstractCodeFragment) expression).toList()
                : List.of(reader);
        for (AbstractCodeFragment user : reading) {
          Tree userTree = codeTrees.declarationTree(srcDst, user.getLocationInfo());
          if (userTree == null || userTree == statementTree) {
            continue;
          }
          List<Tree> reads = users.computeIfAbsent(userTree, key -> new ArrayList<>());
          List<LocationInfo> readLocations = new ArrayList<>(DataFlow.readsAt(user, local));
          readLocations.addAll(RMCode.stageValueReads(user, local, libraryTypeName(srcDst, local)));
          for (LocationInfo read : readLocations) {
            Tree readTree = codeTrees.declarationTree(srcDst, read);
            if (readTree != null && !reads.contains(readTree)) {
              reads.add(readTree);
            }
          }
        }
      }
    }
    return users;
  }
}
