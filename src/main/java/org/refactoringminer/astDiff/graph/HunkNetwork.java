package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.*;
import gr.uom.java.xmi.diff.UMLModelDiff;

import java.util.*;

import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.cluster.traverse.Util;
import org.refactoringminer.astDiff.models.ASTDiff;

// TODO: eliminate the ASTDiff layer, building the network and its representation from RM's model only (UMLModel,
//  UMLModelDiff, body mappers, refactorings, LocationInfo). RM's ASTDiff is derived from UMLModelDiff (its wrapper
//  matchers take member and statement correspondences from the body mappers; GumTree only runs inside statement
//  pairs RM mapped), so the code here converts back and forth: location -> tree (findByLocationInfo,
//  CodeTrees#declarationTree) and tree -> RM element (RMIndex, RMLinks#held).
//  - profile (JFR, one RepresentationTest run, 2026-10-31, shares of a run still rebuilding the mono mapping stores on
//    every call): ProjectASTDiffer 11.2%; matching trees to UML* (RMIndex, RMLinks, findByLocationInfo, Context) 5.6%;
//    binding (ReceiverTypeResolver, MemberUsageFinder) 15.1% and RM model + UMLModelDiff 10.5% stay either way
//  - nodes from RM elements (class, operation, attribute, statement, comment, doc, annotation): mapped statements
//    whose text differs are updates, getNonMappedLeavesT1/T2 and getNonMappedInnerNodesT1/T2 deletions/additions,
//    child mappers and class move/rename diffs moves; ids from file and offsets
//  - contexts from RM containment (class -> member -> composite -> statement), replacing Context's tree types and
//    Constants#isType/isRoot/isNamedBlock in one pass
//  - counterparts from RMLinks matches instead of mapping-store walks (Counterparts#counterpart, Counterparts#isMapped,
//    EditSemantics#isCarriedOver, EditSemantics#isRestated, EditSemantics#movesUse, Counterparts#movesAsIs,
//    ChangeLocator#counterpartChanges, StructuralRelations#processMapping, Node#getAlternative, Node#isOverloaded)
//  - RMIndex indexed by RM element, not looked up by tree (no more RMIndex#ranges trimming locations to meet trees)
//  - rendering (LineAnchors#buildAnchors and #leafLinePairs, DiffSide#tag/collectCarriedOver/keptLines/tagMoved,
//    SideMerger#closeChangedLines, DiffBuilder#partnerWindow, MovedOrigins#movedOrigin) from statement pairs plus a line
//    comparison inside each mapped pair (LanguageKnowledge#sameLineCode): rendering only needs which lines changed
//  - last, stop building ProjectASTDiffer (keep UMLModelDiff#getRefactorings)
//  - RM gaps to document, not work around: edits inside a statement have no location (Replacement holds strings),
//    so ChangeLocator#findReachedChanges, EditSemantics#editingNodes, EditSemantics#carriesOver and
//    EditSemantics#changesReceiverOnly become statement-granular (coarser def-use, not missing); TypeScript exports
//    and empty statements are not represented
//  Guard each step with RepresentationTest; justify every changed output.
/**
 * The network of the changes and the relations among them, built by passes over RM's model, each a class of its own (see
 * process); the passes share the queries over the changes of the graph (see NetworkContext).
 */
public class HunkNetwork {

  private final UMLModelDiff modelDiff;
  private final NetworkGraph network;
  private final MemberUsageFinder memberUsageFinder;
  private final ChangeImport changeImport;
  private final DeclarationUses declarationUses;
  private final TypeRelations typeRelations;
  private final OverrideRelations overrideRelations;
  private final DependencyRelations dependencyRelations;
  private final FieldRelations fieldRelations;
  private final DispatchRelations dispatchRelations;
  private final ValueFlowRelations valueFlowRelations;
  private final UsageRelations usageRelations;
  private final DerivedRelations derivedRelations;
  private final TestDependencies testDependencies;
  private final TestedMessages testedMessages;
  private final StructuralRelations structuralRelations;

  public HunkNetwork(UMLModelDiff modelDiff, Map<String, String> srcContents, Map<String, String> dstContents,
                     RepositoryStateFiles repositoryStateFiles) {
    this.modelDiff = modelDiff;
    // The files the change touches, in either revision
    Set<String> changedPaths = new HashSet<>();
    changedPaths.addAll(srcContents.keySet());
    changedPaths.addAll(dstContents.keySet());
    Map<String, String> networkSrcContents = new LinkedHashMap<>(srcContents);
    Map<String, String> networkDstContents = new LinkedHashMap<>(dstContents);
    ContentsContexts contentsContexts = new ContentsContexts(networkSrcContents, networkDstContents,
            modelDiff.getParentModel().getTreeContextMap(), modelDiff.getChildModel().getTreeContextMap());
    RMIndex rmIndex = new RMIndex(modelDiff, contentsContexts);
    StatementFlow statementFlow = new StatementFlow(rmIndex);
    RMLinks rmLinks = new RMLinks(modelDiff);
    // Names in the code before the change are resolved among the files of that revision, with the ones the change deletes;
    // a changed file is read from the change, which holds its contents in both revisions
    RepositoryStateFiles stateFiles = repositoryStateFiles == null ? null : repositoryStateFiles.withChangedFiles(dstContents);
    ReceiverTypeResolver receiverTypeResolver = new ReceiverTypeResolver(modelDiff, stateFiles,
            stateFiles == null ? null : stateFiles.revisionBefore(srcContents, dstContents),
            RepositoryStateFiles.differingPaths(srcContents, dstContents), contentsContexts);
    LogStatements logStatements = new LogStatements(modelDiff, rmIndex, receiverTypeResolver);
    ThrowingCalls throwingCalls = new ThrowingCalls(modelDiff, rmIndex, receiverTypeResolver);
    // A node reads the code around it through slices whose callbacks bind calls and names as the network does
    Slices slices = new Slices(rmIndex, statementFlow, throwingCalls::throwing, logStatements::isLogStatement,
            (srcDst, variable) -> {
              UMLAbstractClass context = rmIndex.ownerOf(srcDst, variable.getLocationInfo());
              UMLModel umlModel = srcDst.model(modelDiff);
              return context != null && receiverTypeResolver.bindAccessTarget(variable, context, umlModel) != null;
            });
    PrintedParts printedParts = new PrintedParts(rmIndex, contentsContexts);
    NetworkGraph network = new NetworkGraph(contentsContexts, new RMQueries(rmIndex, slices, printedParts));
    this.network = network;
    Graph<Node, Edge> graph = network.graph();
    Util util = network.util();
    CodeTrees codeTrees = new CodeTrees(contentsContexts);
    Counterparts counterparts = new Counterparts();
    ChangeLocator locator = new ChangeLocator(modelDiff, contentsContexts, rmIndex, util, codeTrees, counterparts);
    MemberUsageFinder memberUsageFinder = new MemberUsageFinder(receiverTypeResolver,
            (umlModel, location) -> locator.overlapsChange(umlModel == modelDiff.getParentModel() ? SrcDst.SRC : SrcDst.DST, location));
    this.memberUsageFinder = memberUsageFinder;
    TestSupport testSupport = new TestSupport(modelDiff, rmIndex, statementFlow, receiverTypeResolver, changedPaths);
    PointsTo pointsTo = new PointsTo(rmIndex, statementFlow, receiverTypeResolver, memberUsageFinder);
    FieldWrites fieldWrites = new FieldWrites(rmIndex, receiverTypeResolver, memberUsageFinder, pointsTo);
    ValueRelays valueRelays = new ValueRelays(modelDiff, rmIndex, rmLinks, receiverTypeResolver);

    BoundMembers boundMembers = new BoundMembers(modelDiff, rmIndex, receiverTypeResolver, memberUsageFinder);
    EditSemantics edits = new EditSemantics(rmIndex, rmLinks, logStatements, codeTrees, counterparts, locator,
            boundMembers);
    BehaviorChanges behavior = new BehaviorChanges(modelDiff, rmIndex, rmLinks, receiverTypeResolver,
            memberUsageFinder, logStatements, valueRelays, codeTrees, locator, edits);
    ArgumentLocations argumentLocations = new ArgumentLocations(modelDiff, rmIndex, statementFlow, receiverTypeResolver,
            memberUsageFinder);
    UseSites useSites = new UseSites(modelDiff, memberUsageFinder, locator, edits, argumentLocations);
    TypeHeaders typeHeaders = new TypeHeaders(contentsContexts, rmIndex, graph, network, codeTrees, locator);
    UsedNodes usedNodeRelations = new UsedNodes(contentsContexts, network, counterparts, locator, typeHeaders);
    TestDependencies testDependencies = new TestDependencies(rmIndex, receiverTypeResolver, testSupport, pointsTo,
            graph, network, locator);
    this.testDependencies = testDependencies;
    UsageNodes usageNodes = new UsageNodes(contentsContexts, rmIndex, statementFlow, receiverTypeResolver, network,
            codeTrees);
    DisplacedOverloads displacedOverloads = new DisplacedOverloads(modelDiff, contentsContexts, rmIndex,
            receiverTypeResolver, counterparts, locator);
    NetworkContext shared = new NetworkContext(modelDiff, contentsContexts, rmIndex, statementFlow, rmLinks,
            receiverTypeResolver, memberUsageFinder, testSupport, logStatements, pointsTo, fieldWrites, valueRelays, graph, util, network,
            codeTrees, counterparts, locator, boundMembers, edits, behavior, argumentLocations, useSites, typeHeaders,
            usedNodeRelations, throwingCalls, testDependencies, usageNodes, displacedOverloads);

    changeImport = new ChangeImport(shared);
    declarationUses = new DeclarationUses(shared);
    typeRelations = new TypeRelations(shared);
    overrideRelations = new OverrideRelations(shared);
    dependencyRelations = new DependencyRelations(shared);
    fieldRelations = new FieldRelations(shared);
    dispatchRelations = new DispatchRelations(shared);
    valueFlowRelations = new ValueFlowRelations(shared);
    usageRelations = new UsageRelations(shared);
    derivedRelations = new DerivedRelations(shared);
    testedMessages = new TestedMessages(shared);
    structuralRelations = new StructuralRelations(shared);
  }

  public void importFiles() {
    changeImport.importFiles();
  }

  public void importDiff(ASTDiff diff) {
    changeImport.importDiff(diff);
  }

  public void importDiff(ASTDiff diff, boolean authoritative) {
    changeImport.importDiff(diff, authoritative);
  }

  public Graph<Node, Edge> getGraph() {
    return network.graph();
  }

  // TODO: data and control flow around the changes. Dependencies, usages (UsageRelations#processUsages), bridges
  // (DerivedRelations#processBridges) and
  //  the local holding a field (UsageNodes#localUsers) are special cases of how values move and of what runs around a
  //  use; one graph of both would subsume them and reach the gaps of the oracle's "data/control flow" todos. The cases
  //  of each gap, with what a reviewer misses and what reaching it takes, are the todos and notes of
  //  representations.json and chapters.json naming this TODO:
  //  - value flow (ValueFlow): the changes a value of unchanged code comes from, through locals, the iterables of
  //    for-each loops, maps filled by library calls, returns of bound calls, static fields, the fields of objects whose
  //    creations a local or a factory gives (their constructors run with the creation's arguments) and, one step, the
  //    changed creations of a constructor storing a parameter in a field of another class read on a named object
  //    (backward, from usages: ValueFlowRelations#processValueSources); and forward from a change's value through
  //    arguments, parameters, fluent steps, library results and locals into a changed method run by an unchanged one
  //    (ValueFlowRelations#processChangeFlows). Open: the objects parameters and fields hold (a constructor or a setter
  //    called with a parameter, a receiver passed in), so instance fields read on unknown objects go one step only
  //    (bazel_25203, es_107987, spring_40493); a lambda passed to a call running later in the caller (as
  //    RMIndex.RunScope#later) and the values a library hands to the lambdas it is given
  //  - slices: effect slices forward from a changed value and argument slices backward from a call of changed code
  //    across members (Slices#effectParts and #definitionParts stay within a member: rocketmq_9087, es_116075). The
  //    forward slice follows a name through the receivers of calls and what they are handed and cannot tell a setter
  //    from a reader of an object (bazel_25203, es_109236, es_107224, es_112963), nor follows the effect past a
  //    statement window to the object holding what the change writes (rocketmq_9197); a check it reaches reads with the
  //    definitions of the locals it compares, not with the arguments of the call giving its value, as a statement it
  //    reaches reads without the definitions of the locals it combines with the changed value (es_106531, es_105994,
  //    es_116075); the backward slice misses the calls setting the state of an object a change reads (bazel_25203,
  //    rocketmq_8685), and neither gives the other checks on the value a removed check read (es_109386)
  //  - stopping rules, judged on the oracle: test code (es_112688), code a printed diff or dependency shows, and
  //    changes giving users nothing: values equal only through their creations (es_119580: keepsValue follows a
  //    constructor parameter through super(...) only, not the value flow through every creation of both revisions) or
  //    except for a null default (es_107947: telling that no creation passes null), an assignment storing the value it
  //    stored, the same expression on operands the change leaves as they were (es_113613; BehaviorChanges#keepsStep
  //    spares steps only), a rewrite running the same non-log statements on every path (rocketmq_8685;
  //    LogStatements#logsOnly cuts log edits only), and changes lying within throw statements only, which leave the
  //    value a call returns as it was (netty_14562, see UsageNodes#localUsers)
  //  - stages:
  //    1. control flow in a member: the alternatives of an edited case, the other exits of a member whose change alters
  //       the value an exit gives, a candidate rule for a change editing the condition of an if returning the member's
  //       result (es_104911, rocketmq_8593)
  //    2. data flow in a member: the parts of a value, the elements of a list (bazel_25203)
  //    3. data flow across members: argument -> parameter for the definitions a condition decides on, with callers
  //       outside the model (es_106413), the calls a callee makes on what the change hands it (spring_32034,
  //       netty_14187) and what it writes into it (es_114601), a changed value passed into an unchanged method and the
  //       field its result is stored in (es_103817), the callees of an unchanged dependency (es_116075), what a getter
  //       the change compares returns on each path (rocketmq_9214), a test value reaching changed code through
  //       deserialization and the fields a removed override compared (es_107947), the parts of a value a call reads
  //       (rocketmq_8593), a callback the changed code invokes rather than passes on, reached through a lambda
  //       parameter a library call binds and a listener wrapping the parameter, and the statements throwing a declared
  //       exception in the callees (es_123438), an unchanged check a new caller hits (rocketmq_8290), the calls of a
  //       method a check calls that throws on some path (ControlFlow, not followed), and which of the calls a callee
  //       makes on a value the change passes bear on what the change alters (es_120617, netty_14076, see
  //       DispatchRelations#pushPassedDispatch)
  //    4. points-to and type flow for dispatch: values held in collections, arrays and maps (netty_13903, bazel_23301,
  //       es_115312, es_115624; see UsageRelations#processUsages), calls bound to a library method a model method
  //       overrides (netty_13903), what a delegate holds when its class is not in the model or a field holds it
  //       (netty_14031, es_109236), the classes a factory creates when they are not in the model (es_111936), the
  //       values a constructor stores from its parameters (es_116964, see OverrideRelations#mayRun), the classes of
  //       values some of whose sources lie outside the model, which read as those of the sources known (netty_14076,
  //       es_119580, see OverrideRelations#mayRun), `this` read as the class of the code alone (es_104911), and a call
  //       on the implied this in the class declaring an overridden method (es_110118)
  //    5. lambdas and futures: chains of stages, a value through the result of a function, a lambda a test's setup
  //       passes which the changed code runs (es_116075)
  //    6. ordering by uses on unchanged lines of printed diffs: two members using each other's changes on unchanged
  //       lines read in one order, so one of the two uses points backwards; a usage a diff shows names the later diff
  //       by relies_on (Usages#usageBlocks), and so does code of a change reading a field whose writes
  //       another member's change alters (FieldRelations#processChangedFieldWrites). Open: a use on an unchanged line
  //       of a member the used change already relies on is dropped for the order (DerivedRelations#processShownUsages)
  //       and told by no link; no case of the oracle shows one the links do not already tell
  //  - values passed through files or other state, which no data flow over code follows (bazel_24714, rocketmq_9218,
  //    netty_14818)
  //  - out of its reach: users in files outside the model (es_114899, es_120617, rocketmq_9218), framework links
  //    (bazel_25259, es_110046, rocketmq_8130, rocketmq_8626, rocketmq_9153, rocketmq_9197; a class literal of an
  //    annotation member value is ours to read, see BehaviorChanges#changesValue), contracts between methods
  //    (netty_13903, es_107947, es_113613), configuration steering an engine rather than a value the changed code reads
  //    (es_118370, es_120097)
  //  Flow across members attaches more files (GitHub fetches into the test cache).
  // The passes run in this order: binding a use attaches the files declaring what it uses to the model, which the later
  // passes then scan
  public void process() {
    changeImport.importTrees();

    memberUsageFinder.bindChanges(modelDiff.getParentModel());
    memberUsageFinder.bindChanges(modelDiff.getChildModel());

    declarationUses.processDefUse();
    typeRelations.processClassLevelRelations();
    overrideRelations.processOverrides();

    dependencyRelations.processExtensions(SrcDst.SRC);
    dependencyRelations.processExtensions(SrcDst.DST);
    fieldRelations.processFieldDefinitions();
    fieldRelations.processChangedFieldWrites();
    dispatchRelations.processDispatchDependencies();
    valueFlowRelations.processPassedValues();
    overrideRelations.processRemovedOverrides();
    typeRelations.processTypeHeaders();
    overrideRelations.processOverrideCalls();
    usageRelations.processUsages();
    usageRelations.processGainedSupertypes();
    derivedRelations.processBridges();
    testDependencies.pruneBuiltInputs();
    derivedRelations.processShownUsages();
    valueFlowRelations.processValueSources();
    testedMessages.processTestedMessages();
    derivedRelations.pruneContextDefUses();

    structuralRelations.processDiffs();
    structuralRelations.processContextAlternative();
    structuralRelations.processMapping();
    structuralRelations.processHeaderSides();

    structuralRelations.processSuccession();

    structuralRelations.assignPromptIds();
  }
}
