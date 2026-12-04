package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import org.jgrapht.Graph;

/**
 * The relations of overrides: a changed or new override relies on the contract of the method it overrides, the changed
 * calls of an overridden method on the overrides they may run, and a removed override serves the method its class now
 * inherits.
 */
final class OverrideRelations {
  private final UMLModelDiff modelDiff;
  private final RMIndex rmIndex;
  private final RMLinks rmLinks;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final PointsTo pointsTo;
  private final Graph<Node, Edge> graph;
  private final NetworkGraph network;
  private final CodeTrees codeTrees;
  private final Counterparts counterparts;
  private final ChangeLocator locator;
  private final BehaviorChanges behavior;
  private final UseSites useSites;
  private final TypeHeaders typeHeaders;

  OverrideRelations(NetworkContext shared) {
    this.modelDiff = shared.modelDiff();
    this.rmIndex = shared.rmIndex();
    this.rmLinks = shared.rmLinks();
    this.receiverTypeResolver = shared.receiverTypeResolver();
    this.pointsTo = shared.pointsTo();
    this.graph = shared.graph();
    this.network = shared.network();
    this.codeTrees = shared.codeTrees();
    this.counterparts = shared.counterparts();
    this.locator = shared.locator();
    this.behavior = shared.behavior();
    this.useSites = shared.useSites();
    this.typeHeaders = shared.typeHeaders();
  }

  // A changed method of the new revision overriding or implementing a changed method relies on it as a caller does: it
  // fulfills the contract the overridden method declares. An old override relies on nothing the change needs. A new
  // method overriding unchanged ones relies on the nearest of them, whose contract (an interface method and its javadoc,
  // a hook and its default) is what a reviewer judges it against.
  // The same holds for a method of a type added whole, which one change declares with its other members: the change
  // relies on the contract of each override it adds, as a new method of an existing class does. Without it a reviewer of
  // a new class judges every hook it implements against nothing (the preShutdown of the new RocksDB store of
  // rocketmq_9048 closing the handle the template shutdown closes after it, the round-trip check the new test of
  // es_112963 switches off). A contract is what the overridden method documents or does: a declaration with neither a
  // doc comment nor a body is its signature alone, which the override repeats, so it tells a reviewer nothing and only
  // buries the contracts that do (the ten undocumented GeometryVisitor#visit of the new visitor of es_116964, the
  // signatures of AggregatorFunction the new aggregators of es_109386 implement). An override whose declaration the
  // change moves as it is (the methods of an anonymous class becoming a named one, es_113613) is no new code: as code a
  // change carries over uses nothing anew (see EditSemantics#isCarriedOver), its contract was met before and is not
  // under review
  // TODO: a new override relates to its contract, not to the template calls of the class declaring the hook, which
  //  tell when it runs (the call of preShutdown in AbstractRocksDBStorage#shutdown, rocketmq_9048; Expression#typeResolved
  //  caching resolveType, es_116964; OptimizerRule#apply running rule, es_117133; roundTripSyntheticSource calling
  //  validateRoundTripReader, es_112963); UsageRelations#processUsages leaves them out for any new override, as they
  //  ran the overridden method before and read the same (BehaviorChanges#isNewOperation, es_107947)
  // TODO: the calls of an overridden method relate to a changed override they may run (processOverrideCalls) only when
  //  the overridden method is unchanged; a call of one changed too, as an interface added with its implementation,
  //  relates to the override by nothing (graal_10135)
  void processOverrides() {
    SrcDst srcDst = SrcDst.DST;
    UMLModel umlModel = modelDiff.getChildModel();
    // Finding what a method overrides attaches the files declaring it to the model
    for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
      for (UMLOperation operation : umlClass.getOperations()) {
        List<Node> overridingChanges = locator.declarationChanges(operation, srcDst);
        if (overridingChanges.isEmpty()) {
          continue;
        }

        List<UMLOperation> allOverridden = receiverTypeResolver.findAttachedOverridden(operation, umlClass, umlModel);
        List<Node> newDeclarations = !behavior.isNewOperation(operation, overridingChanges) || counterparts.movesDeclarationAsIs(operation, overridingChanges)
                ? List.of() : overridingChanges.stream()
                .filter(change -> change.getRM().declaredOperation() == operation || BehaviorChanges.addsWhole(change, operation)).toList();
        for (UMLOperation overridden : nearestOverridden(allOverridden, umlModel)) {
          if (locator.declarationChanges(overridden, srcDst).isEmpty() && (overridden.getJavadoc() != null || overridden.getBody() != null)) {
            Tree overriddenTree = codeTrees.declarationTree(srcDst, overridden.getLocationInfo());
            for (Node newDeclaration : overriddenTree == null ? List.<Node>of() : newDeclarations) {
              network.addDefUse(network.addExtensionNode(overriddenTree, newDeclaration), newDeclaration);
              // A change adding a type whole relies on the contract by the override it declares, which tells the part
              // of it that relies on the contract once the change reads as parts (see ChangeParts)
              if (newDeclaration.getRM().declaredOperation() != operation) {
                UseSites.bindUses(List.of(newDeclaration), overridden.getLocationInfo(), srcDst, operation.getLocationInfo());
              }
            }
          }
        }

        for (UMLOperation overridden : allOverridden) {
          List<Node> overriddenChanges = locator.declarationChanges(overridden, srcDst);
          for (Node overriddenChange : overriddenChanges) {
            for (Node overridingChange : overridingChanges) {
              network.addDefUse(overriddenChange, overridingChange, codeTrees.declarationTree(srcDst, overridden.getLocationInfo()));
            }
          }

          // A call of the overridden method may run the changed override, as a test calling it through the interface
          // its subject implements does; but a call the override relies on, as a template method of the class declaring
          // the hook it implements, reads before it. Only the changes of what the override does for its callers run so,
          // not a comment or a doc comment. A changed overridden method is what its calls rely on, and the overrides are
          // its alternatives, which it serves: they read after it and the calls of it, as the enrich override of an
          // extracted hook after the hook and the call site it moved from (es_120617), not between them. A call relies on
          // the override only where it may run it, which the classes reaching its receiver tell once the model holds the
          // files the graph attaches (see processOverrideCalls)
          if (overriddenChanges.isEmpty()) {
            List<Node> behaviorChanges = overridingChanges.stream().filter(change -> behavior.changesBehavior(change, operation)).toList();
            if (!behaviorChanges.isEmpty()) {
              overrideCalls.add(new OverrideCalls(overridden, operation, umlClass, behaviorChanges));
            }
          }
        }
      }
    }
  }

  // A changed method overriding an unchanged one, the class declaring it and its changes of what it does for its callers,
  // which the changed calls of the overridden method rely on where they may run it
  private record OverrideCalls(UMLOperation overridden, UMLOperation override, UMLAbstractClass overriding, List<Node> changes) {
  }

  // The signature of an operation: its name and parameter types, as RM compares signatures (UMLOperation#equalSignature)
  private record Signature(String name, List<UMLType> parameterTypes) {
  }

  private final List<OverrideCalls> overrideCalls = new ArrayList<>();

  // The changed calls of an overridden method rely on the changed overrides they may run (see processOverrides, mayRun).
  // The classes reaching a receiver are read once the graph has attached the files declaring what the code uses, as for
  // the unchanged calls (UsageRelations#processDispatch): read earlier, the creation `new UnifiedCpu(...)` of a test
  // binds to no constructor yet, and the test calling getCpus() through the Cpu interface would not read the changed
  // override (bazel_24714)
  void processOverrideCalls() {
    SrcDst srcDst = SrcDst.DST;
    UMLModel umlModel = modelDiff.getChildModel();
    for (OverrideCalls calls : overrideCalls) {
      Set<Node> invocationChanges = useSites.getInvocationNodes(calls.overridden(), srcDst, false,
              call -> mayRun(call, calls.overridden(), calls.override(), calls.overriding(), umlModel));
      for (Node invocationChange : invocationChanges) {
        for (Node overridingChange : calls.changes()) {
          if (graph.getAllEdges(invocationChange, overridingChange).stream().noneMatch(edge -> edge.getType().equals(EdgeType.DEF_USE))) {
            network.addDefUse(overridingChange, invocationChange, codeTrees.declarationTree(srcDst, calls.override().getLocationInfo()));
          }
        }
      }
    }
  }

  // Whether the call of the overridden method may run the override (stage 4 of the TODO on data and control flow). The
  // classes the creation sites reaching its receiver tell (see PointsTo#receiverClasses), as
  // UsageRelations#processDispatch reads the unchanged calls, run the overrides of those classes only: a test calling
  // close() on the int array it created runs the close of that array, not those of the digests and trees the change
  // gives a close each (es_113613). Failing those, the receiver is an instance of a subtype of its type, `this` of the
  // class of the code (an implied receiver of the class whose method it is, as the class enclosing an inner one): the
  // override runs only when its class is a subtype of that type or the type inherits it, so the right().output() of the
  // new logical Join runs no output() of the physical HashJoinExec (es_107987). A receiver of no known type may run any
  // of them: a test calling the changed method on a value taken out of a library container (bazel_23150
  // firstConnection.call), built by a factory (es_115312) or held as a supertype (es_107947 expr.equals) runs the very
  // override it tests, and taking such calls as running nothing cut those tests off from the code they exercise
  // TODO: a call on a receiver whose classes points-to does not know relies on every changed override of a subtype of
  //  its type, as for a value a constructor stores from its parameter, which points-to does not follow to its creations
  //  (es_116964); telling it takes the classes of such values. And points-to gives the classes of the sources it knows
  //  as all of them, though other sources lie outside the model (netty_14076; UsageRelations#processDispatch reads the
  //  same classes)
  private boolean mayRun(AbstractCall call, UMLOperation overridden, UMLOperation override, UMLAbstractClass overriding,
                         UMLModel umlModel) {
    String receiver = call.getExpression();
    UMLAbstractClass context = rmIndex.ownerOf(SrcDst.DST, call.getLocationInfo());
    if (context == null) {
      return true;
    }
    if (receiver != null && !receiver.equals(context.getLANG().THIS)) {
      Set<UMLAbstractClass> runtimes = pointsTo.receiverClasses(call, umlModel);
      if (!runtimes.isEmpty()) {
        return runtimes.stream().anyMatch(runtime -> receiverTypeResolver.findAttachedDispatchTarget(overridden, runtime, umlModel) == override);
      }
    }
    ReceiverTypeResolver.ReceiverType type = receiverTypeResolver.resolveInvocationReceiver(call, context, umlModel);
    UMLAbstractClass typeClass = type == null ? null : receiverTypeResolver.modelClassOf(type, umlModel);
    if (typeClass == null) {
      return true;
    }
    return receiverTypeResolver.isSubtypeOf(overriding, typeClass, umlModel)
            || receiverTypeResolver.findAttachedDispatchTarget(overridden, typeClass, umlModel) == override;
  }

  // The overridden methods no other of them overrides, as the method of a class rather than the interface method the
  // class implements
  private List<UMLOperation> nearestOverridden(List<UMLOperation> overridden, UMLModel umlModel) {
    List<UMLOperation> nearest = new ArrayList<>(overridden);
    for (UMLOperation operation : overridden) {
      for (UMLClass declaring : umlModel.getClassList()) {
        if (declaring.getOperations().contains(operation)) {
          nearest.removeAll(receiverTypeResolver.findOverridden(operation, declaring, umlModel));
        }
      }
    }
    return nearest;
  }

  // An override a class that stays no longer declares leaves its calls to the method the class now inherits (stage 4 of
  // the TODO on data and control flow, dispatch): an instance of the class runs that method instead, as the read-only
  // unsafe buffer now runs the changed duplicate and slice of the read-only buffer it extends. An unchanged inherited
  // method is code the removal relies on; a
  // changed one is a diff of its own, which the removal serves: it hands the calls of its class to that method, which
  // reads after it, as the call site a body moves from reads before the method it moves to (es_120617)
  void processRemovedOverrides() {
    UMLModel parentModel = modelDiff.getParentModel();
    UMLModel childModel = modelDiff.getChildModel();
    List<UMLAbstractClassDiff> classDiffs = rmLinks.classDiffs();
    for (UMLAbstractClassDiff classDiff : classDiffs) {
      UMLAbstractClass srcClass = classDiff.getOriginalClass();
      UMLAbstractClass dstClass = classDiff.getNextClass();
      // Whether RM gives the code as removed or as moved elsewhere, the class no longer declares the method; a method RM
      // matches to one of the class (renamed in place) is still the class's own, related to what calls it
      Set<Signature> declared = new HashSet<>();
      dstClass.getOperations().forEach(operation -> declared.add(new Signature(operation.getName(), operation.getParameterTypeList())));
      Set<VariableDeclarationContainer> matched = Collections.newSetFromMap(new IdentityHashMap<>());
      classDiff.getOperationBodyMapperList().forEach(mapper -> matched.add(mapper.getContainer1()));
      for (UMLOperation removed : srcClass.getOperations()) {
        if (declared.contains(new Signature(removed.getName(), removed.getParameterTypeList())) || matched.contains(removed)
                || removed.isStatic() || removed.isConstructor() || removed.getBody() == null
                || receiverTypeResolver.findOverridden(removed, srcClass, parentModel).isEmpty()) {
          continue;
        }
        UMLOperation inherited = receiverTypeResolver.findAttachedDispatchTarget(removed.getName(),
                removed.getParameterDeclarationList().size(), dstClass, childModel);
        UMLAbstractClass inheritedClass = inherited == null ? null : rmIndex.ownerOf(SrcDst.DST, inherited.getLocationInfo());
        List<Node> removal = locator.memberChanges(SrcDst.SRC, removed.getLocationInfo());
        if (inheritedClass == null || inheritedClass == dstClass || removal.isEmpty()) {
          continue;
        }
        List<Node> inheritedChanges = locator.memberChanges(SrcDst.DST, inherited.getLocationInfo()).stream()
                .filter(change -> behavior.changesBehavior(change, inherited)).toList();
        Node inheritedNode = inheritedChanges.isEmpty() ? network.newRevisionExtension(inherited.getLocationInfo()) : null;
        // The class falls back to the method of the supertype its header names, which tells why that method takes over
        for (Node header : typeHeaders.typeHeaderNodes(dstClass, SrcDst.DST)) {
          removal.forEach(removing -> network.addDefUse(header, removing));
        }
        // The changed method taking over relies on the removal by the override removed, which a chapter not presenting
        // the removal reads by its signature (see Edge#getUsedParts): that the class no longer declares it is all of the
        // removal the method taking over builds upon, not the body it replaces (netty_14076 ReadOnlyUnsafeDirectByteBuf)
        Tree removedTree = codeTrees.declarationTree(SrcDst.SRC, removed.getLocationInfo());
        for (Node removing : removal) {
          if (inheritedNode != null) {
            network.addDefUse(inheritedNode, removing);
          }
          for (Node inheritedChange : inheritedChanges) {
            network.addDefUse(removing, inheritedChange, removedTree);
          }
        }
      }
    }
  }
}
