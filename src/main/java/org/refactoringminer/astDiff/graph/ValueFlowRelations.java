package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import java.util.Map.Entry;
import org.jgrapht.Graph;

/**
 * The relations along value flow: a usage reading a value another change gives through unchanged code, a change whose
 * value runs into a changed method, and a changed value passed to a method of its class.
 */
final class ValueFlowRelations {
  private final UMLModelDiff modelDiff;
  private final RMIndex rmIndex;
  private final StatementFlow statementFlow;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final MemberUsageFinder memberUsageFinder;
  private final PointsTo pointsTo;
  private final ValueRelays valueRelays;
  private final Graph<Node, Edge> graph;
  private final NetworkGraph network;
  private final CodeTrees codeTrees;
  private final ChangeLocator locator;
  private final EditSemantics edits;
  private final BehaviorChanges behavior;
  private final ArgumentLocations argumentLocations;
  private final UsedNodes usedNodeRelations;

  ValueFlowRelations(NetworkContext shared) {
    this.modelDiff = shared.modelDiff();
    this.rmIndex = shared.rmIndex();
    this.statementFlow = shared.statementFlow();
    this.receiverTypeResolver = shared.receiverTypeResolver();
    this.memberUsageFinder = shared.memberUsageFinder();
    this.pointsTo = shared.pointsTo();
    this.valueRelays = shared.valueRelays();
    this.graph = shared.graph();
    this.network = shared.network();
    this.codeTrees = shared.codeTrees();
    this.locator = shared.locator();
    this.edits = shared.edits();
    this.behavior = shared.behavior();
    this.argumentLocations = shared.argumentLocations();
    this.usedNodeRelations = shared.usedNodeRelations();
  }

  // A value the changes make, kept in a local, goes where the local is read: a method of the model the code passes the
  // local to as it is runs on it (argument -> parameter, stage 3 of the TODO on data and control flow), as the graph walk
  // reading the node of each lookup key a changed lambda now builds, which is where a key naming no node fails. The
  // changes rely on what that method does with their value, as a changed call relies on what its callee does with the
  // value it passes (see DispatchRelations#pushPassedDispatch). Only a method of the class of the code goes on with its
  // work on the value; a method of another class is a service the code calls, read by its name as the other unchanged
  // calls are (an accessor reading a part of a changed state); a changed method is a diff of its own. A test handing
  // its value on to its own helpers builds its input, which the helpers' names tell, as for the other test support (see
  // TestSupport#tellsOfTest)
  void processPassedValues() {
    SrcDst srcDst = SrcDst.DST;
    UMLModel umlModel = modelDiff.getChildModel();
    HashMap<Node, Set<Node>> usesUsedNodes = new HashMap<>();
    Map<AbstractStatement, Set<Node>> definingChanges = new LinkedHashMap<>();
    Map<AbstractStatement, Set<VariableDeclaration>> definedLocals = new IdentityHashMap<>();
    for (Node change : graph.vertexSet()) {
      if (change.isContext() || change.isExtension() || !change.getSrcDst().equals(srcDst)) {
        continue;
      }
      List<VariableDeclaration> locals = statementFlow.valueLocals(srcDst, change.getPath(), change.getTree());
      AbstractStatement statement = locals.isEmpty() ? null : rmIndex.statementHolding(srcDst, change.getPath(), change.getTree());
      if (statement != null) {
        definingChanges.computeIfAbsent(statement, key -> new HashSet<>()).add(change);
        definedLocals.computeIfAbsent(statement, key -> Collections.newSetFromMap(new IdentityHashMap<>())).addAll(locals);
      }
    }
    for (Entry<AbstractStatement, Set<Node>> defining : definingChanges.entrySet()) {
      AbstractStatement definition = defining.getKey();
      for (VariableDeclaration local : definedLocals.get(definition)) {
        for (AbstractStatement reader : statementFlow.readersReached(definition, local)) {
          List<AbstractCodeFragment> fragments = RMCode.ownCode(reader);
          for (AbstractCodeFragment fragment : fragments) {
            for (AbstractCall call : fragment.getMethodInvocations()) {
              if (call.arguments().stream().noneMatch(argument -> argument.equals(local.getVariableName()))) {
                continue;
              }
              UMLAbstractClass context = rmIndex.ownerOf(srcDst, call.getLocationInfo());
              if (context == null || context.getOperations().stream().noneMatch(operation -> operation.getName().equals(call.getName()))) {
                continue;
              }
              UMLOperation callee = receiverTypeResolver.bindInvocationTarget(call, context, umlModel);
              if (callee == null || callee.getBody() == null || rmIndex.ownerOf(srcDst, callee.getLocationInfo()) != context
                      || LanguageKnowledge.isTest(callee.getLocationInfo().getFilePath())
                      || !locator.memberChanges(srcDst, callee.getLocationInfo()).isEmpty()) {
                continue;
              }
              usedNodeRelations.pushUsedNodes(usesUsedNodes, defining.getValue(), defining.getValue(), callee.getLocationInfo(), null, false, srcDst);
            }
          }
        }
      }
    }
    usedNodeRelations.addDefUses(usesUsedNodes);
  }

  // Unchanged code where a change takes effect (a usage) may read, beside the change it uses, a value another change gives
  // through unchanged code of any length (paths of value flow, see the TODO on data and control flow and ValueFlow): a
  // test comparing a changed constant with what an unchanged constructor builds from a changed registration, a reader of
  // a field an unchanged constructor stores from the argument a changed creation passes. The usage is where the two
  // changes meet, so it relies on both: without the relation a reviewer reads it with one of them only, and must find
  // the other by searching the code its values come from, which a small model does not do. The usage reads by the code
  // of it holding the value (a use), and relies on the change by the member holding it. A change of the usage's own
  // member is its diff's to show. A value of test code reaches production code only when a test runs it, so production
  // code relies on no change of test code through the values it reads
  void processValueSources() {
    SrcDst srcDst = SrcDst.DST;
    UMLModel umlModel = modelDiff.getChildModel();
    ValueFlow valueFlow = new ValueFlow(rmIndex, statementFlow, receiverTypeResolver, memberUsageFinder, pointsTo, valueRelays, new ValueFlow.Changes() {
      @Override
      // A value comes from the changes within it, or from the addition it is part of: code a change holding it edits
      // around it (a call given a new argument) leaves the value as it was, and moved code gives what it gave (see
      // ValueFlow.Changes#at)
      public List<Node> at(String path, int start, int end, boolean computing) {
        return locator.changesAt(path, srcDst, start, end).stream()
                .filter(change -> !change.getNodeType().equals(NodeType.DST_MOVE) && !change.getNodeType().equals(NodeType.SRC_MOVE))
                .filter(change -> start <= change.getTree().getPos() && change.getTree().getEndPos() <= end
                        || computing && change.getNodeType().equals(NodeType.ADDITION))
                .filter(change -> !edits.carriesOver(change, start, end) && !edits.renamesVariable(change) && !edits.restatesVariable(change))
                .toList();
      }

      @Override
      public List<Node> of(UMLOperation operation) {
        List<Node> changes = locator.memberChanges(srcDst, operation.getLocationInfo());
        return changes.stream().anyMatch(change -> behavior.changesBehavior(change, operation)) || behavior.removesBehavior(operation, changes)
                ? changes : List.of();
      }

      @Override
      public LocationInfo argument(AbstractCall call, AbstractCodeFragment fragment, int index) {
        return argumentLocations.argumentLocation(call, fragment, index);
      }

      @Override
      public boolean storesCreationArgument(MemberUsageFinder.Write write, UMLAttribute field) {
        UMLClass declaring = umlModel.getClassList().stream().filter(umlClass -> umlClass.getAttributes().contains(field))
                .findFirst().orElse(null);
        return declaring != null && valueRelays.storesCreationArgument(write.name().getLocationInfo(), field, declaring, umlModel);
      }

      @Override
      public boolean keepsStep(MemberUsageFinder.Write write, UMLAttribute field) {
        return behavior.keepsStep(write.assignment(), field);
      }
    }, umlModel);
    processChangeFlows(valueFlow, umlModel);
    List<Node> usages = graph.vertexSet().stream().filter(node -> node.isExtension() && node.isDst() && node.hasUses()).toList();
    for (Node usage : usages) {
      AbstractStatement statement = rmIndex.statementAt(srcDst, usage.getPath(), usage.getTree());
      UMLAbstractClass context = statement == null ? null : rmIndex.ownerOf(srcDst, statement.getLocationInfo());
      VariableDeclarationContainer member = context == null ? null : RMCode.memberOf(context, statement.getLocationInfo());
      if (member == null) {
        continue;
      }
      LocationInfo memberLocation = member.getLocationInfo();
      // The usage relies on a change by the member holding it: a change of a member it relies on already adds nothing
      Set<Node> related = new HashSet<>();
      Set<UMLOperation> relatedMembers = Collections.newSetFromMap(new IdentityHashMap<>());
      graph.incomingEdgesOf(usage).stream().filter(edge -> edge.getType().equals(EdgeType.DEF_USE)).forEach(edge -> {
        Node used = graph.getEdgeSource(edge);
        related.add(used);
        if (used.getRM() != null && used.getRM().operation() != null) {
          relatedMembers.add(used.getRM().operation());
        }
      });
      // The members the statement calls itself are its uses, which the usages of changed members decide on (see
      // UsageRelations#processUsages); what their values pass through is the value flow's
      Set<UMLOperation> called = Collections.newSetFromMap(new IdentityHashMap<>());
      for (AbstractCodeFragment fragment : RMCode.ownCode(statement)) {
        for (AbstractCall call : fragment.getMethodInvocations()) {
          UMLOperation target = receiverTypeResolver.bindInvocationTarget(call, context, umlModel);
          if (target != null) {
            called.add(target);
          }
        }
      }
      // For each change reached, the outermost code of the statement holding a value that comes from it
      Map<Node, LeafExpression> reaching = new LinkedHashMap<>();
      for (AbstractCodeFragment fragment : RMCode.ownCode(statement)) {
        List<LeafExpression> leaves = new ArrayList<>(fragment.getMethodInvocations());
        leaves.addAll(fragment.getCreations());
        leaves.addAll(fragment.getVariables());
        for (LeafExpression leaf : leaves) {
          for (Node change : valueFlow.changesReaching(fragment, leaf.getLocationInfo(), context)) {
            Tree changeTree = change.getTree();
            UMLOperation changedMember = change.getRM() == null ? null : change.getRM().operation();
            if (related.contains(change) || changedMember != null && (called.contains(changedMember) || relatedMembers.contains(changedMember))
                    || change.getPath().equals(usage.getPath()) && memberLocation.getStartOffset() <= changeTree.getPos()
                    && changeTree.getEndPos() <= memberLocation.getEndOffset()
                    || LanguageKnowledge.isTest(change.getPath()) && !LanguageKnowledge.isTest(usage.getPath())) {
              continue;
            }
            LeafExpression known = reaching.get(change);
            if (known == null || leaf.getLocationInfo().subsumes(known.getLocationInfo())) {
              reaching.put(change, leaf);
            }
          }
        }
      }
      for (Entry<Node, LeafExpression> reached : reaching.entrySet()) {
        Node change = reached.getKey();
        Tree use = codeTrees.declarationTree(srcDst, reached.getValue().getLocationInfo());
        if (use != null) {
          usage.addUse(use);
        }
        UMLOperation changedMember = change.getRM() == null ? null : change.getRM().operation();
        network.addDefUse(change, usage, changedMember == null ? null : codeTrees.declarationTree(change.getSrcDst(), changedMember.getLocationInfo()));
      }
    }
  }

  // A change whose value runs, through unchanged code, into a changed method relies on that method, as a change calling it
  // directly does (forward value flow, see ValueFlow#changesReached): a test widening the end time of the settings it
  // passes to unchanged test support relies on the changed builder that support ends in, which now validates the
  // timestamps against those settings (es_110603). Without the relation the change reads before, or apart from, what it
  // adapts to, and a reviewer judges a new literal with no reason in sight; a small model takes it as arbitrary. The
  // change reads after the method and, in another chapter, prints it by its declaration. Code a change only moves or
  // renames gives no new value; test code reaches production code only when a test runs it, so production code relies
  // on no change of test code this way
  private void processChangeFlows(ValueFlow valueFlow, UMLModel umlModel) {
    SrcDst srcDst = SrcDst.DST;
    List<Node> changes = graph.vertexSet().stream().filter(node -> !node.isContext() && !node.isExtension() && node.isDst()
            && (node.getNodeType().equals(NodeType.ADDITION) || node.getNodeType().equals(NodeType.DST_UPDATE))).toList();
    for (Node change : changes) {
      Tree tree = change.getTree();
      AbstractStatement statement = rmIndex.statementHolding(srcDst, change.getPath(), tree);
      UMLAbstractClass context = statement == null ? null : rmIndex.ownerOf(srcDst, statement.getLocationInfo());
      if (context == null || edits.renamesVariable(change) || edits.restatesVariable(change) || edits.isCarriedOver(change, tree)) {
        continue;
      }
      UMLOperation changeMember = change.getRM() == null ? null : change.getRM().operation();
      for (Node reached : valueFlow.changesReached(statement, tree.getPos(), tree.getEndPos(), context)) {
        UMLOperation reachedMember = reached.getRM() == null ? null : reached.getRM().operation();
        if (reached == change || reachedMember != null && reachedMember == changeMember
                || LanguageKnowledge.isTest(reached.getPath()) && !LanguageKnowledge.isTest(change.getPath())
                || graph.getAllEdges(reached, change).stream().anyMatch(edge -> edge.getType().equals(EdgeType.DEF_USE))) {
          continue;
        }
        network.addDefUse(reached, change, reachedMember == null ? null : codeTrees.declarationTree(reached.getSrcDst(), reachedMember.getLocationInfo()));
      }
    }
  }
}
