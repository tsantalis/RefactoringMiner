package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLClassBaseDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import java.util.Map.Entry;
import java.util.function.Function;
import javax.annotation.Nullable;
import org.refactoringminer.util.PathFileUtils;

/**
 * The unchanged code where the changes take effect (the usages, forward extensions): the calls of a changed method, the
 * reads of a changed or written field, the calls an override runs, and the types extending a type that gains a supertype.
 */
  // TODO: forward extensions (being used, see processUsages) reach only the files of the model (the changed files and
  //  the unchanged files declaring what the changes use); unchanged users in other files of the repository are not found
  //  (netty_13903, netty_14031, netty_14141, netty_14188, es_110603, es_113613, es_113768, es_114899, es_115624,
  //  es_116388, es_117133, es_119580, rocketmq_8231, rocketmq_8290, rocketmq_8663, rocketmq_8916). Searching the files
  //  a changed file imports, or every file read to resolve names, was measured on es_119580 and es_109236 (see the todo
  //  of es_119580): wider reach waits for stopping rules on which users a change gives something
final class UsageRelations {
  private final UMLModelDiff modelDiff;
  private final RMIndex rmIndex;
  private final RMLinks rmLinks;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final MemberUsageFinder memberUsageFinder;
  private final PointsTo pointsTo;
  private final FieldWrites fieldWrites;
  private final ValueRelays valueRelays;
  private final NetworkGraph network;
  private final CodeTrees codeTrees;
  private final ChangeLocator locator;
  private final EditSemantics edits;
  private final BehaviorChanges behavior;
  private final UsedNodes usedNodeRelations;
  private final UsageNodes usageNodes;
  private final DisplacedOverloads displacedOverloads;

  UsageRelations(NetworkContext shared) {
    this.modelDiff = shared.modelDiff();
    this.rmIndex = shared.rmIndex();
    this.rmLinks = shared.rmLinks();
    this.receiverTypeResolver = shared.receiverTypeResolver();
    this.memberUsageFinder = shared.memberUsageFinder();
    this.pointsTo = shared.pointsTo();
    this.fieldWrites = shared.fieldWrites();
    this.valueRelays = shared.valueRelays();
    this.network = shared.network();
    this.codeTrees = shared.codeTrees();
    this.locator = shared.locator();
    this.edits = shared.edits();
    this.behavior = shared.behavior();
    this.usedNodeRelations = shared.usedNodeRelations();
    this.usageNodes = shared.usageNodes();
    this.displacedOverloads = shared.displacedOverloads();
  }

  // Unchanged code of the new revision using a changed member is where its change takes effect, as a caller of a method
  // whose body changed or the code reading a field whose value changed: the statement holding the use is an extension
  // the changes of the member are used by. So is the code reading a field the changes assign a value to, which reads
  // what they assign, and a call a class makes on itself of a method a changed method overrides, as a template method
  // calling the hook a subclass implements: it runs the changed body of an override
  // A call of an overridden method on a receiver that may hold an instance of a class running a changed override may run
  // it too (see processDispatch)
  // TODO: a receiver holding values out of a collection or a map has no creation site reaching it (netty_13903; see the
  //  TODO on data and control flow, stage 4)
  void processUsages() {
    SrcDst srcDst = SrcDst.DST;
    UMLModel umlModel = modelDiff.getChildModel();
    Map<UMLOperation, List<Node>> changedOperations = new IdentityHashMap<>();
    Map<UMLOperation, UMLAbstractClass> changedDeclaring = new IdentityHashMap<>();
    Map<UMLAttribute, List<Node>> changedAttributes = new IdentityHashMap<>();
    Map<UMLAttribute, List<Node>> writtenAttributes = new IdentityHashMap<>();
    // The flags the changes set or clear in a field holding a set of them, unless a change writes it otherwise
    Map<UMLAttribute, Set<UMLAttribute>> writtenFlags = new IdentityHashMap<>();
    Set<UMLAttribute> wholeWrites = Collections.newSetFromMap(new IdentityHashMap<>());
    Map<UMLOperation, List<Node>> overriddenChanges = new IdentityHashMap<>();
    // The overrides of each overridden method each change lies in, which a call of the overridden method runs: the usage
    // relies on the change by them, as a chapter not presenting the change reads it (see Edge#getUsedParts), the
    // overridden method lying in another class (the abstract factory() of TDigestTests that the factory of each digest's
    // tests implements, es_113613); all of them in the order of the code, a change holding several overrides of it
    Map<UMLOperation, Map<Node, Set<Tree>>> overrideParts = new IdentityHashMap<>();
    // The changes of the overrides of each overridden method, by the class declaring the override
    Map<UMLOperation, Map<UMLAbstractClass, List<Node>>> overridingChanges = new IdentityHashMap<>();
    for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
      List<UMLAbstractClass> declaringClasses = new ArrayList<>(List.of(umlClass));
      declaringClasses.addAll(umlClass.getAnonymousClassList());
      for (UMLAbstractClass declaring : declaringClasses) {
        for (UMLOperation operation : declaring.getOperations()) {
          List<Node> changes = locator.memberChanges(srcDst, operation.getLocationInfo());
          if (changes.stream().noneMatch(change -> behavior.changesBehavior(change, operation)) && !behavior.removesBehavior(operation, changes)) {
            continue;
          }
          if (declaring == umlClass) {
            changedOperations.put(operation, changes);
            changedDeclaring.put(operation, declaring);
          }
          // A new override brings the contract it fulfills instead (see OverrideRelations#processOverrides)
          boolean added = behavior.isNewOperation(operation, changes);
          // A call on a receiver holding an instance of the overriding class runs it, new or not (see processDispatch)
          for (UMLOperation overridden : receiverTypeResolver.findAttachedOverridden(operation, declaring, umlModel)) {
            if (!added) {
              overriddenChanges.computeIfAbsent(overridden, key -> new ArrayList<>()).addAll(changes);
              Tree overrideTree = codeTrees.declarationTree(srcDst, operation.getLocationInfo());
              if (overrideTree != null) {
                changes.forEach(change -> overrideParts.computeIfAbsent(overridden, key -> new HashMap<>())
                        .computeIfAbsent(change, key -> new TreeSet<>(Comparator.comparingInt(Tree::getPos).thenComparingInt(Tree::getEndPos)))
                        .add(overrideTree));
              }
            }
            overridingChanges.computeIfAbsent(overridden, key -> new IdentityHashMap<>())
                    .computeIfAbsent(declaring, key -> new ArrayList<>()).addAll(changes);
          }
        }
      }
      List<UMLAttribute> attributes = new ArrayList<>(umlClass.getAttributes());
      attributes.addAll(umlClass.getEnumConstants());
      for (UMLAttribute attribute : attributes) {
        LocationInfo location = RMCode.fieldDeclaration(attribute);
        List<Node> changes = locator.memberChanges(srcDst, location);
        if (!changes.isEmpty() && behavior.changesValue(attribute)) {
          changedAttributes.put(attribute, changes);
        }
        // A field the changes assign a value to holds it for the code reading it, whether they change the target of the
        // assignment or only the value assigned; so does an atomic field the changes update (see FieldWrites#atomicUpdate)
        for (LeafExpression access : memberUsageFinder.findAccesses(attribute, umlModel)) {
          LocationInfo accessLocation = access.getLocationInfo();
          LocationInfo assignment = memberUsageFinder.isWrite(access) ? memberUsageFinder.assignmentOf(access)
                  : fieldWrites.atomicUpdate(access, attribute);
          // A step its member keeps as it was stores what it stored (see BehaviorChanges#keepsStep)
          if (assignment != null && !(srcDst.equals(SrcDst.DST) && behavior.keepsStep(assignment, attribute))) {
            BoundMembers.MemberKey member = BoundMembers.memberKey(attribute);
            List<Node> writing = locator.changesAt(assignment.getFilePath(), srcDst, assignment.getStartOffset(), assignment.getEndOffset()).stream()
                    .filter(change -> !edits.carriesOver(change, assignment.getStartOffset(), assignment.getEndOffset())
                            && !edits.renamesVariable(change) && !edits.movesUse(change, accessLocation, member)).toList();
            if (!writing.isEmpty() && !valueRelays.storesCreationArgument(accessLocation, attribute, umlClass, umlModel)) {
              writtenAttributes.computeIfAbsent(attribute, key -> new ArrayList<>()).addAll(writing);
              Set<UMLAttribute> flags = fieldWrites.flagsAssigned(access, umlModel);
              if (flags == null) {
                wholeWrites.add(attribute);
              } else {
                writtenFlags.computeIfAbsent(attribute, key -> Collections.newSetFromMap(new IdentityHashMap<>())).addAll(flags);
              }
            }
          }
        }
      }
    }
    Map<UMLAttribute, List<Node>> copyingAttributes = copyingFields(changedAttributes, umlModel);
    if (changedOperations.isEmpty() && changedAttributes.isEmpty() && writtenAttributes.isEmpty() && overridingChanges.isEmpty()) {
      return;
    }

    Set<UMLOperation> usedOperations = Collections.newSetFromMap(new IdentityHashMap<>());
    usedOperations.addAll(changedOperations.keySet());
    usedOperations.addAll(overriddenChanges.keySet());
    usedOperations.addAll(overridingChanges.keySet());
    Set<UMLAttribute> usedAttributes = Collections.newSetFromMap(new IdentityHashMap<>());
    usedAttributes.addAll(changedAttributes.keySet());
    usedAttributes.addAll(writtenAttributes.keySet());
    usedAttributes.addAll(copyingAttributes.keySet());
    memberUsageFinder.bindUses(umlModel, usedOperations, usedAttributes);
    HashMap<Node, Set<Node>> displacingUses = new HashMap<>();
    for (Entry<UMLOperation, List<Node>> changedOperation : changedOperations.entrySet()) {
      UMLOperation changed = changedOperation.getKey();
      boolean added = behavior.isNewOperation(changed, changedOperation.getValue());
      for (AbstractCall invocation : memberUsageFinder.findUnchangedInvocations(changed, umlModel)) {
        if (recursesThrough(changed, changedDeclaring.get(changed), invocation.getLocationInfo(), umlModel)) {
          continue;
        }
        usageNodes.addUsage(srcDst, invocation.getLocationInfo(), changed.getLocationInfo(), changedOperation.getValue());
        UMLOperation displaced = added ? displacedOverloads.displacedOverload(invocation, changed, umlModel) : null;
        if (displaced != null) {
          Set<Node> changes = new HashSet<>(changedOperation.getValue());
          usedNodeRelations.pushUsedNodes(displacingUses, changes, changes, displaced.getLocationInfo(), null, false, srcDst);
          for (Pair<LocationInfo, Function<Tree, Tree>> selecting : displacedOverloads.selectingArguments(invocation, changed, displaced, umlModel)) {
            usedNodeRelations.pushUsedNodes(displacingUses, changes, changes, selecting.first, selecting.second, false, srcDst);
          }
        }
      }
    }
    usedNodeRelations.addDefUses(displacingUses);
    for (Entry<UMLOperation, List<Node>> overridden : overriddenChanges.entrySet()) {
      LocationInfo declaring = declaringClassLocation(overridden.getKey(), umlModel);
      for (AbstractCall invocation : memberUsageFinder.findUnchangedInvocations(overridden.getKey(), umlModel)) {
        String receiver = invocation.getExpression();
        String self = PathFileUtils.getLang(invocation.getLocationInfo().getFilePath()).THIS;
        if (declaring != null && declaring.subsumes(invocation.getLocationInfo()) && (receiver == null || self.equals(receiver))) {
          usageNodes.addUsage(srcDst, invocation.getLocationInfo(), overridden.getKey().getLocationInfo(), overridden.getValue(),
                  overrideParts.getOrDefault(overridden.getKey(), Map.of()));
        }
      }
    }
    processDispatch(overridingChanges, umlModel);
    for (Entry<UMLAttribute, List<Node>> changedAttribute : changedAttributes.entrySet()) {
      for (LeafExpression access : memberUsageFinder.findUnchangedAccesses(changedAttribute.getKey(), umlModel)) {
        usageNodes.addUsage(srcDst, access.getLocationInfo(), changedAttribute.getKey().getLocationInfo(), changedAttribute.getValue());
      }
    }
    // A field holding a value the changes give is read by the code reading it; code assigning it replaces that value
    List<Map<UMLAttribute, List<Node>>> holdingAttributes = List.of(writtenAttributes, copyingAttributes);
    for (Map<UMLAttribute, List<Node>> holding : holdingAttributes) {
      for (Entry<UMLAttribute, List<Node>> holdingAttribute : holding.entrySet()) {
        Set<UMLAttribute> flags = holding == writtenAttributes && !wholeWrites.contains(holdingAttribute.getKey())
                ? writtenFlags.get(holdingAttribute.getKey()) : null;
        for (LeafExpression access : memberUsageFinder.findUnchangedAccesses(holdingAttribute.getKey(), umlModel)) {
          if (!memberUsageFinder.isWrite(access) && fieldWrites.atomicUpdate(access, holdingAttribute.getKey()) == null
                  && !(flags != null && fieldWrites.testsOtherFlags(access, flags, umlModel))) {
            usageNodes.addUsage(srcDst, access.getLocationInfo(), holdingAttribute.getKey().getLocationInfo(), holdingAttribute.getValue());
          }
        }
      }
    }
  }

  // A type gaining a supertype (TDigestDoubleArray now extending Accountable, es_113613) hands every class extending or
  // implementing it the members of that supertype to provide, which is what a reviewer of the clause checks: whether each
  // subtype has them, and has them right. A subtype the changes edit at its clause reads with the change already (see
  // TypeRelations#processTypeHeaders); an unchanged one is a usage of the change, by the clause of its header naming
  // the type (the four arrays implemented by the nested classes of MemoryTrackingTDigestArrays). A supertype outside
  // the repository (Lucene's Accountable) does not tell which members it asks for, so the usage is the header alone
  // TODO: the members a class adds to implement a supertype its changed clause gains (the ramBytesUsed of IntAVLTree,
  //  now an Accountable) relate to nothing of the clause, so the clause reads apart from them (es_113613 in chapters.json)
  void processGainedSupertypes() {
    SrcDst srcDst = SrcDst.DST;
    UMLModel umlModel = modelDiff.getChildModel();
    Map<UMLAbstractClass, List<Node>> gaining = new IdentityHashMap<>();
    List<UMLAbstractClassDiff> classDiffs = rmLinks.classDiffs();
    for (UMLAbstractClassDiff classDiff : classDiffs) {
      if (!(classDiff instanceof UMLClassBaseDiff baseDiff)) {
        continue;
      }
      List<UMLType> gained = new ArrayList<>(baseDiff.getAddedImplementedInterfaces());
      if (baseDiff.getNewSuperclass() != null) {
        gained.add(baseDiff.getNewSuperclass());
      }
      List<Node> changes = new ArrayList<>();
      for (UMLType supertype : gained) {
        LocationInfo location = supertype.getLocationInfo();
        if (location != null) {
          locator.findReachedChanges(location.getFilePath(), srcDst, location.getStartOffset(), location.getEndOffset()).stream()
                  .filter(change -> !changes.contains(change)).forEach(changes::add);
        }
      }
      if (!changes.isEmpty()) {
        gaining.put(baseDiff.getNextClass(), changes);
      }
    }
    if (gaining.isEmpty()) {
      return;
    }
    // A clause names its type by the simple name of the type (or a name ending with it)
    Set<String> gainingNames = new HashSet<>();
    gaining.keySet().forEach(type -> gainingNames.add(ReceiverTypeResolver.nonQualifiedName(type.getNonQualifiedName())));
    for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
      List<UMLType> supertypes = new ArrayList<>();
      if (umlClass.getSuperclass() != null) {
        supertypes.add(umlClass.getSuperclass());
      }
      supertypes.addAll(umlClass.getImplementedInterfaces());
      for (UMLType supertype : supertypes) {
        LocationInfo reference = supertype.getLocationInfo();
        if (reference == null || !gainingNames.contains(ReceiverTypeResolver.nonQualifiedName(supertype.getClassType()))
                || !locator.findReachedChanges(reference.getFilePath(), srcDst, reference.getStartOffset(), reference.getEndOffset()).isEmpty()) {
          continue;
        }
        UMLAbstractClass superClass = receiverTypeResolver.resolveAttachedClass(supertype, umlClass, umlModel);
        List<Node> changes = superClass == null || superClass == umlClass ? null : gaining.get(superClass);
        if (changes != null) {
          usageNodes.addUsage(srcDst, reference, superClass.getLocationInfo(), changes);
        }
      }
    }
  }

  // Whether the call lies in a method that only the changed method calls, as the planner of a node type that a
  // dispatcher calls and that calls the dispatcher back for the child of the node: the call is the recursion of the
  // changed method, which the change reaches only through that method. Its own callers are where the change takes
  // effect. A method called from elsewhere too, as the dispatcher a changed planner calls back, is an entry of its own
  private boolean recursesThrough(UMLOperation changed, UMLAbstractClass declaring, LocationInfo call, UMLModel umlModel) {
    UMLAbstractClass owner = rmIndex.ownerOf(SrcDst.DST, call);
    UMLOperation caller = null;
    for (UMLOperation operation : owner == null ? List.<UMLOperation>of() : owner.getOperations()) {
      if (operation.getLocationInfo().subsumes(call) && (caller == null || caller.getLocationInfo().subsumes(operation.getLocationInfo()))) {
        caller = operation;
      }
    }
    if (caller == null || caller == changed) {
      return false;
    }
    boolean called = false;
    for (AbstractCall callee : changed.getAllOperationInvocations()) {
      if (callee.getName().equals(caller.getName()) && receiverTypeResolver.bindInvocationTarget(callee, declaring, umlModel) == caller) {
        called = true;
        break;
      }
    }
    return called && !calledOutside(caller, changed, umlModel);
  }

  // A call of an overridden method may run a changed override when its receiver may be an instance of a class running
  // that override (stage 4 of the TODO on data and control flow, the creation sites reaching a receiver, see PointsTo#classesOf):
  // the call binds to the method the override implements, as a store calling the fetcher its constructor creates
  // through the fetcher's interface, but the classes of the receiver decide which body runs, so the call is a usage of
  // the changed override
  // TODO: a call of an unchanged method reaching a changed method that calls a new hook runs the overrides of that hook
  //  for the classes of its receiver, which is not followed; relating a test to them needs a grouping putting each test
  //  with the override it runs (es_114990)
  private void processDispatch(Map<UMLOperation, Map<UMLAbstractClass, List<Node>>> overridingChanges, UMLModel umlModel) {
    SrcDst srcDst = SrcDst.DST;
    for (Entry<UMLOperation, Map<UMLAbstractClass, List<Node>>> overridden : overridingChanges.entrySet()) {
      for (AbstractCall invocation : memberUsageFinder.findUnchangedInvocations(overridden.getKey(), umlModel)) {
        List<Node> changes = new ArrayList<>();
        // The call relies on each change by the overrides it may run, which a chapter not presenting the change reads in
        // place of the whole change (see Edge#getUsedParts): the overridden method lies in another class than the changes.
        // A change holding several of them (the four anonymous RestartCallback classes a new test of es_106531 passes to
        // fullRestart, whose callback.onNodeStopped may run any) is relied on by each, in the order of the code, not by the
        // one the classes of the receiver happened to give first
        Map<Node, Set<Tree>> runParts = new HashMap<>();
        for (UMLAbstractClass runtime : pointsTo.receiverClasses(invocation, umlModel)) {
          UMLOperation runs = receiverTypeResolver.findAttachedDispatchTarget(overridden.getKey(), runtime, umlModel);
          UMLAbstractClass declaring = runs == null ? null : rmIndex.ownerOf(srcDst, runs.getLocationInfo());
          List<Node> overriding = declaring == null ? null : overridden.getValue().get(declaring);
          if (overriding != null) {
            Tree runsTree = codeTrees.declarationTree(srcDst, runs.getLocationInfo());
            for (Node change : overriding) {
              if (!changes.contains(change)) {
                changes.add(change);
              }
              if (runsTree != null) {
                runParts.computeIfAbsent(change, key -> new TreeSet<>(Comparator.comparingInt(Tree::getPos).thenComparingInt(Tree::getEndPos)))
                        .add(runsTree);
              }
            }
          }
        }
        if (changes.isEmpty()) {
          continue;
        }
        // Changes of the statement holding the call work on what it gives, as a new step chained on its result: they
        // rely on the override as the changes holding a call of it do (see OverrideRelations#processOverrides)
        LocationInfo call = invocation.getLocationInfo();
        Tree callTree = codeTrees.declarationTree(srcDst, call);
        Tree statementTree = callTree == null ? null : rmIndex.innermostStatement(srcDst, call.getFilePath(), callTree);
        List<Node> statementChanges = statementTree == null ? List.of() : locator.changesOverlapping(call.getFilePath(), srcDst, statementTree.getPos(), statementTree.getEndPos());
        if (statementChanges.isEmpty()) {
          usageNodes.addUsage(srcDst, call, overridden.getKey().getLocationInfo(), changes, runParts);
          continue;
        }
        for (Node statementChange : statementChanges) {
          for (Node change : changes) {
            if (change != statementChange) {
              network.addDefUse(change, statementChange, runParts.getOrDefault(change, Set.of()));
            }
          }
        }
      }
    }
  }

  // The fields initialized with a changed field as it is, with the changes of that field: such a field holds the changed
  // value under another name, as a local a field is read into does (see UsageNodes#addUsage), so the code reading it
  // reads the value the changes give, as the field it starts from (an initial target that later rounds adapt). A field
  // initialized with a value computed from a changed field holds something else, as a queue sized by a changed
  // capacity, whose readers take from the queue
  private Map<UMLAttribute, List<Node>> copyingFields(Map<UMLAttribute, List<Node>> changedAttributes, UMLModel umlModel) {
    Map<UMLAttribute, List<Node>> copying = new IdentityHashMap<>();
    Deque<UMLAttribute> pending = new ArrayDeque<>(changedAttributes.keySet());
    while (!pending.isEmpty()) {
      UMLAttribute changed = pending.pop();
      List<Node> changes = changedAttributes.containsKey(changed) ? changedAttributes.get(changed) : copying.get(changed);
      for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
        for (UMLAttribute attribute : umlClass.getAttributes()) {
          AbstractExpression initializer = attribute.getVariableDeclaration().getInitializer();
          if (initializer == null || changedAttributes.containsKey(attribute) || copying.containsKey(attribute)) {
            continue;
          }
          for (LeafExpression name : initializer.getVariables()) {
            if (name.getString().equals(initializer.getString()) && RMCode.namesField(name, initializer, changed.getName())
                    && receiverTypeResolver.resolveAccessTarget(name, umlClass, umlModel) == changed) {
              copying.put(attribute, changes);
              pending.push(attribute);
              break;
            }
          }
        }
      }
    }
    return copying;
  }

  // Whether code of the model outside the member calls the operation
  private boolean calledOutside(UMLOperation operation, UMLOperation member, UMLModel umlModel) {
    LocationInfo memberLocation = member.getLocationInfo();
    for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
      List<UMLAbstractClass> classes = new ArrayList<>(List.of(umlClass));
      classes.addAll(umlClass.getAnonymousClassList());
      for (UMLAbstractClass context : classes) {
        List<VariableDeclarationContainer> containers = new ArrayList<>(context.getOperations());
        containers.addAll(context.getAttributes());
        for (VariableDeclarationContainer container : containers) {
          for (AbstractCall call : container.getAllOperationInvocations()) {
            LocationInfo location = call.getLocationInfo();
            if (call.getName().equals(operation.getName())
                    && !(location.getFilePath().equals(memberLocation.getFilePath()) && memberLocation.subsumes(location))
                    && receiverTypeResolver.bindInvocationTarget(call, context, umlModel) == operation) {
              return true;
            }
          }
        }
      }
    }
    return false;
  }

  @Nullable
  private static LocationInfo declaringClassLocation(UMLOperation operation, UMLModel umlModel) {
    for (UMLClass umlClass : umlModel.getClassList()) {
      if (umlClass.getOperations().contains(operation)) {
        return umlClass.getLocationInfo();
      }
    }
    return null;
  }
}
