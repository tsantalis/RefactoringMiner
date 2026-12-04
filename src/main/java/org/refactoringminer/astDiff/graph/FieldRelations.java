package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import java.util.Map.Entry;

/**
 * The relations by the values of fields: a new condition deciding on a field relies on the definitions of the field, and
 * code reading a field relies on the changes writing it in other members.
 */
final class FieldRelations {
  private final UMLModelDiff modelDiff;
  private final RMIndex rmIndex;
  private final StatementFlow statementFlow;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final MemberUsageFinder memberUsageFinder;
  private final PointsTo pointsTo;
  private final ValueRelays valueRelays;
  private final CodeTrees codeTrees;
  private final ChangeLocator locator;
  private final EditSemantics edits;
  private final BehaviorChanges behavior;
  private final UseSites useSites;
  private final UsedNodes usedNodeRelations;
  private final ThrowingCalls throwingCalls;

  FieldRelations(NetworkContext shared) {
    this.modelDiff = shared.modelDiff();
    this.rmIndex = shared.rmIndex();
    this.statementFlow = shared.statementFlow();
    this.receiverTypeResolver = shared.receiverTypeResolver();
    this.memberUsageFinder = shared.memberUsageFinder();
    this.pointsTo = shared.pointsTo();
    this.valueRelays = shared.valueRelays();
    this.codeTrees = shared.codeTrees();
    this.locator = shared.locator();
    this.edits = shared.edits();
    this.behavior = shared.behavior();
    this.useSites = shared.useSites();
    this.usedNodeRelations = shared.usedNodeRelations();
    this.throwingCalls = shared.throwingCalls();
  }

  // Code of a change reading a field whose writes other members change relies on those changes: the value it reads is
  // theirs, as an unchanged reader of such a field is a usage of them (see UsageRelations#processUsages). doBeginRead
  // of netty_14818 now sets readPending before every check rather than only while readComplete runs, and readComplete,
  // whose rewritten finally decides by that flag (`boolean pending = readPending;`, `if (readPending)`), reads first,
  // as doBeginRead relies on the inReadComplete it resets: unnamed, a reviewer of readComplete judges the checks on the
  // old meaning of the flag, and only one going back from doBeginRead to every diff reading readPending finds the
  // effect. The order follows such a relation only where it makes no cycle with the reliances the graph states
  // (Narrator#followShownReliance), which such a pair may run against (a changed write read by a changed member
  // of the same class relying on it in turn; taken as a reliance of the graph, a changed definition made a serves cycle in
  // netty_14480, see processFieldDefinitions), so the relation is told by the links of the diffs: the diff reading
  // first relies_on the one writing, or the one writing serves the reader after it (see Node#getShownReliance,
  // RawRepresentation#represent); a writer of an earlier chapter reads in the reader's chapter by its write, as a
  // dependency serving the reader (CrossChapterReliance#shownSides). A field the change declares anew or alters is left out: its own diff, which the
  // readers and the writers rely on, relates them already, and every method of a class reading a new field its
  // constructor stores would name the constructor (es_119580: 81 such links over four classes)
  // TODO: only direct accesses of the field are reads and writes here; a call of an accessor returning the field
  //  (ValueRelays#returnedField) or of a setter storing its parameter in it relates nothing (rocketmq_8130)
  void processChangedFieldWrites() {
    SrcDst srcDst = SrcDst.DST;
    UMLModel umlModel = modelDiff.getChildModel();
    for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
      for (UMLAttribute attribute : umlClass.getAttributes()) {
        if (!locator.memberChanges(srcDst, attribute.getLocationInfo()).isEmpty()) {
          continue;
        }
        BoundMembers.MemberKey member = BoundMembers.memberKey(attribute);
        List<Node> readers = new ArrayList<>();
        // The changes writing the field, each with the statement of its write
        Map<Node, Tree> writers = new LinkedHashMap<>();
        for (LeafExpression access : memberUsageFinder.findAccesses(attribute, umlModel)) {
          LocationInfo accessLocation = access.getLocationInfo();
          if (!memberUsageFinder.isWrite(access)) {
            readers.addAll(locator.changesAt(accessLocation.getFilePath(), srcDst, accessLocation.getStartOffset(), accessLocation.getEndOffset()));
            continue;
          }
          // The changes writing the field as UsageRelations#processUsages takes them: not carrying the assignment over
          // as it is, nor keeping a step of it
          LocationInfo assignment = memberUsageFinder.assignmentOf(access);
          if (assignment != null && !behavior.keepsStep(assignment, attribute)) {
            AbstractStatement statement = rmIndex.statementHolding(srcDst, assignment);
            Tree written = statement == null ? null : codeTrees.declarationTree(srcDst, statement.getLocationInfo());
            locator.changesAt(assignment.getFilePath(), srcDst, assignment.getStartOffset(), assignment.getEndOffset()).stream()
                    .filter(change -> !edits.carriesOver(change, assignment.getStartOffset(), assignment.getEndOffset())
                            && !edits.renamesVariable(change) && !edits.movesUse(change, accessLocation, member))
                    .forEach(change -> writers.putIfAbsent(change, written));
          }
        }
        for (Node reader : readers) {
          UMLOperation readerMember = reader.getRM() == null ? null : reader.getRM().operation();
          for (Entry<Node, Tree> writer : writers.entrySet()) {
            UMLOperation writerMember = writer.getKey().getRM() == null ? null : writer.getKey().getRM().operation();
            // A member's own writes read in its own diff
            if (readerMember != null && writerMember != null && readerMember != writerMember) {
              reader.addShownReliance(writer.getKey(), writer.getValue());
            }
          }
        }
      }
    }
  }

  // A new condition deciding on the value of a field, read by its name or through a getter returning it, relies on where
  // that value comes from (stage 3 of the TODO on data and control flow), as a condition reading a local relies on the
  // definitions of the local (see Slices#conditionDefinitions): a null check on a field a constructor always assigns
  // guards nothing in production code. The definitions of a field are its initializer, which its declaration shows, and
  // the unchanged assignments to it in other members (a constructor, a setter). A definition names the call or the creation it
  // assigns the result of; the body of that method lies a step further (its code took 20 to 80 lines in the oracle,
  // burying the definition), unlike the method a local takes its value from in the member a change reads it in. A
  // definition relaying the parameters of its member tells nothing of the value, which its callers give (see
  // relaysParameters); a field left with no definition of its own reads by the getter returning it. Judged on the
  // oracle against each PR (2026-11-03): the definitions kept give the value itself (a creation, a literal, a value of
  // the member's own state or locals), the ones left out relayed constructor arguments.
  // A field read only as the object a condition calls a method on (`in.getTransportVersion().onOrAfter(...)`,
  // `indexSettings.getMode().getDefaultMapping()`) decides by what that method gives for the object, not by where the
  // object comes from: its definitions (the default stream version, the MODE setting) tell a reviewer nothing of the
  // condition and only bury the method it calls. They bear on it when the changes alter what the method gives: the method
  // is changed, or it reads a field of its class the changes write, directly or through a method they call anew
  // (rocketmq_8130: the new getReserveTime reads the reserveTime the changes set on the TopicMetadata the flat file keeps,
  // so the assignment caching that object is where the value comes from; see bearsOnObject). Which object a write
  // reaches is judged by the class of the field, not by points-to.
  // A new assignment of a field under an unchanged check of its value decides on the field as well: the check tells what
  // the field must hold when the assignment replaces it, which the other definitions give (see addCheckedWrite). A local
  // a definition assigns as it is reads with its own definitions, as the value is theirs (see RMCode#assignedLocal)
  // TODO: a read of the field, by name or through a getter, decides a condition only where it lies in the condition
  //  (StatementFlow#isInCondition), not in a definition of a local the condition compares (Slices#conditionDefinitions)
  //  (rocketmq_8916)
  void processFieldDefinitions() {
    SrcDst srcDst = SrcDst.DST;
    UMLModel umlModel = modelDiff.getChildModel();
    Map<UMLAttribute, Set<Node>> deciding = new IdentityHashMap<>();
    Map<UMLAttribute, List<LocationInfo>> decidingReads = new IdentityHashMap<>();
    // For each read, the call the condition makes on the value read, if it does nothing else with it
    Map<UMLAttribute, List<AbstractCall>> calledOn = new IdentityHashMap<>();
    for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
      for (UMLAttribute attribute : umlClass.getAttributes()) {
        for (LeafExpression access : memberUsageFinder.findAccesses(attribute, umlModel)) {
          if (!memberUsageFinder.isWrite(access)) {
            addDecidingRead(deciding, decidingReads, calledOn, attribute, access.getLocationInfo(), access.getString(), srcDst);
          } else {
            addCheckedWrite(deciding, decidingReads, calledOn, attribute, access, srcDst, umlModel);
          }
        }
      }
      for (UMLOperation operation : umlClass.getOperations()) {
        UMLAttribute returned = null;
        for (AbstractCall call : memberUsageFinder.findInvocations(operation, umlModel)) {
          LocationInfo location = call.getLocationInfo();
          if (!statementFlow.isInCondition(srcDst, location.getFilePath(), location)) {
            continue;
          }
          returned = returned != null ? returned : valueRelays.returnedField(operation, umlClass, umlModel);
          if (returned == null) {
            break;
          }
          addDecidingRead(deciding, decidingReads, calledOn, returned, location, call.getString(), srcDst);
        }
      }
    }
    if (deciding.isEmpty()) {
      return;
    }

    HashMap<Node, Set<Node>> usesUsedNodes = new HashMap<>();
    Map<UMLAttribute, List<MemberUsageFinder.Write>> writes = memberUsageFinder.findWrites(umlModel, deciding.keySet());
    for (Entry<UMLAttribute, Set<Node>> decided : deciding.entrySet()) {
      UMLAttribute field = decided.getKey();
      Set<Node> readers = decided.getValue();
      if (calledOn.get(field).stream().allMatch(call -> call != null && !bearsOnObject(field, call, umlModel, srcDst))) {
        continue;
      }
      List<LocationInfo> definitions = new ArrayList<>();
      for (MemberUsageFinder.Write write : writes.getOrDefault(field, List.of())) {
        LocationInfo assignment = write.assignment();
        Tree assignmentTree = codeTrees.declarationTree(srcDst, assignment);
        AbstractStatement definition = assignmentTree == null ? null
                : rmIndex.statementHolding(srcDst, assignment.getFilePath(), assignmentTree);
        VariableDeclarationContainer member = RMCode.memberOf(write.context(), assignment);
        // A changed definition is a diff of its own, which shows where the value comes from
        if (definition == null || member == null || locator.overlapsChange(srcDst, assignment)
                || valueRelays.relaysParameters(write, member, umlModel)
                || decidingReads.get(field).stream().anyMatch(read -> read.getFilePath().equals(assignment.getFilePath())
                && member.getLocationInfo().subsumes(read))) {
          continue;
        }
        definitions.add(definition.getLocationInfo());
        // A local assigned as it is gives the value its definitions give: the assignment alone names a value whose
        // origin it does not show (initializeNewStream assigning the id of the stream it will create, netty_14803)
        VariableDeclaration local = RMCode.assignedLocal(write, member);
        if (local != null) {
          statementFlow.definitionsReaching(srcDst, definition, local).forEach(reaching -> definitions.add(reaching.getLocationInfo()));
        }
      }
      // The field is declared by its field declaration, which holds its type, whether it is final and its initializer;
      // with no definition giving a value of its own, it tells nothing a getter returning it does not
      if (field.getVariableDeclaration().getInitializer() == null && definitions.isEmpty()) {
        continue;
      }
      usedNodeRelations.pushUsedNodes(usesUsedNodes, readers, readers, RMCode.fieldDeclaration(field), null, false, srcDst);
      for (LocationInfo definition : definitions) {
        usedNodeRelations.pushUsedNodes(usesUsedNodes, readers, readers, definition, null, false, srcDst);
      }
    }
    usedNodeRelations.addDefUses(usesUsedNodes);
  }

  // Records the changes a new condition reading the field at the location (the code given) decides by its value with,
  // and the call the condition makes on the value read when that is all it does with it (null otherwise)
  private void addDecidingRead(Map<UMLAttribute, Set<Node>> deciding, Map<UMLAttribute, List<LocationInfo>> decidingReads,
                               Map<UMLAttribute, List<AbstractCall>> calledOn, UMLAttribute field, LocationInfo read, String code,
                               SrcDst srcDst) {
    String path = read.getFilePath();
    Tree readTree = codeTrees.declarationTree(srcDst, read);
    if (readTree == null || !statementFlow.isInCondition(srcDst, path, read)) {
      return;
    }
    AbstractStatement reader = rmIndex.statementHolding(srcDst, path, readTree);
    List<Node> readingChanges = edits.readingAnew(srcDst, read, reader == null ? null : codeTrees.declarationTree(srcDst, reader.getLocationInfo()));
    if (!readingChanges.isEmpty()) {
      deciding.computeIfAbsent(field, key -> new LinkedHashSet<>()).addAll(readingChanges);
      decidingReads.computeIfAbsent(field, key -> new ArrayList<>()).add(read);
      calledOn.computeIfAbsent(field, key -> new ArrayList<>()).add(reader == null ? null : RMCode.callOn(reader, read, code));
    }
  }

  // Records the changes assigning the field at the write when an unchanged check of the value the field holds runs before
  // the assignment (stage 3 of the TODO on data and control flow): an assert before it, the condition of the code holding
  // it, or an earlier check leaving before it (see ControlFlow#checkExitsOf). Such a check states what the field holds
  // when the new assignment replaces it, as `assert id == -1 || stream.id() == id;` above the new `this.id = stream.id();`
  // of netty_14803: whether the assignment keeps the check true, or overwrites a value other code relies on, depends on
  // the values the other members assign the field (initializeNewStream giving a frame stream the id of the stream it
  // will create before onStreamAdded sets that stream). Without them a reviewer sees a check on a value whose origin no
  // element shows, and must take the assignment on trust or search the class for the other writes. The changes then rely
  // on those definitions as a new condition deciding on the field does
  private void addCheckedWrite(Map<UMLAttribute, Set<Node>> deciding, Map<UMLAttribute, List<LocationInfo>> decidingReads,
                               Map<UMLAttribute, List<AbstractCall>> calledOn, UMLAttribute field, LeafExpression write,
                               SrcDst srcDst, UMLModel umlModel) {
    LocationInfo assignment = memberUsageFinder.assignmentOf(write);
    if (assignment == null) {
      return;
    }
    String path = assignment.getFilePath();
    List<Node> writing = locator.changesAt(path, srcDst, assignment.getStartOffset(), assignment.getEndOffset()).stream()
            .filter(change -> !edits.carriesOver(change, assignment.getStartOffset(), assignment.getEndOffset()) && !edits.renamesVariable(change))
            .toList();
    AbstractStatement statement = writing.isEmpty() ? null : rmIndex.statementHolding(srcDst, assignment);
    UMLAbstractClass context = statement == null ? null : rmIndex.ownerOf(srcDst, assignment);
    if (context == null) {
      return;
    }
    // The names of the field the checks read, bound as RM gives them; a check the changes edit is a change of its own
    for (AbstractStatement check : checksBefore(statement, srcDst)) {
      for (AbstractCodeFragment code : RMCode.ownCode(check)) {
        for (LeafExpression read : code.getVariables()) {
          LocationInfo location = read.getLocationInfo();
          if (!RMCode.namesField(read, code, field.getName()) || locator.overlapsChange(srcDst, location)
                  || receiverTypeResolver.resolveAccessTarget(read, context, umlModel) != field) {
            continue;
          }
          deciding.computeIfAbsent(field, key -> new LinkedHashSet<>()).addAll(writing);
          decidingReads.computeIfAbsent(field, key -> new ArrayList<>()).add(location);
          calledOn.computeIfAbsent(field, key -> new ArrayList<>()).add(RMCode.callOn(check, location, read.getString()));
        }
      }
    }
  }

  // The checks the statement runs after, within the body of its member or lambda: the asserts and the checks leaving
  // (see ControlFlow#checkExitsOf) before it in the bodies holding it, and the conditions of the statements holding it
  private List<AbstractStatement> checksBefore(AbstractStatement statement, SrcDst srcDst) {
    List<AbstractStatement> checks = new ArrayList<>();
    AbstractStatement current = statement;
    while (current.getParent() != null) {
      CompositeStatementObject parent = current.getParent();
      if (ControlFlow.decidesOnCondition(parent)) {
        checks.add(parent);
      }
      if (parent.isBlock()) {
        for (AbstractStatement earlier : parent.getStatements()) {
          if (earlier == current) {
            break;
          }
          if (earlier.getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.ASSERT_STATEMENT
                  || !ControlFlow.checkExitsOf(earlier, call -> throwingCalls.callsThrowing(srcDst, call)).isEmpty()) {
            checks.add(earlier);
          }
        }
      }
      current = parent;
    }
    return checks;
  }

  // Whether the definitions of the field bear on what the call made on its value gives: the object they give decides which
  // implementation runs (an interface method, an overridden one, which the classes the definitions create tell: the
  // lookup NestedLookup.build makes from the nested mappers, es_110251), or the changes alter what the call gives for the
  // object: the method it binds is changed, or reads a field of its class that the changes write, by a changed assignment
  // or in a method they call anew. A method of a library, which the model does not tell, may give anything, so it bears
  // on it too
  private boolean bearsOnObject(UMLAttribute field, AbstractCall call, UMLModel umlModel, SrcDst srcDst) {
    LocationInfo location = call.getLocationInfo();
    UMLAbstractClass context = rmIndex.ownerOf(srcDst, location);
    UMLOperation target = context == null ? null : receiverTypeResolver.bindInvocationTarget(call, context, umlModel);
    if (target == null) {
      return true;
    }
    if (!locator.memberChanges(srcDst, target.getLocationInfo()).isEmpty()) {
      return true;
    }
    for (UMLAbstractClass runtime : pointsTo.fieldClasses(field, umlModel)) {
      UMLOperation runs = receiverTypeResolver.findAttachedDispatchTarget(target, runtime, umlModel);
      if (runs != null && runs != target) {
        return true;
      }
    }
    UMLClass declaring = umlModel.getClassList().stream().filter(umlClass -> umlClass.getOperations().contains(target))
            .findFirst().orElse(null);
    // A class the model does not hold is one the changes neither write nor call into (binding them attaches it)
    if (declaring == null || target.getBody() == null) {
      return false;
    }
    Set<UMLAttribute> read = Collections.newSetFromMap(new IdentityHashMap<>());
    for (AbstractStatement statement : target.getBody().getCompositeStatement().getAllStatements()) {
      for (LeafExpression variable : statement.getVariables()) {
        UMLAttribute readField = receiverTypeResolver.resolveAccessTarget(variable, declaring, umlModel);
        if (readField != null && declaring.getAttributes().contains(readField)) {
          read.add(readField);
        }
      }
    }
    for (List<MemberUsageFinder.Write> writes : memberUsageFinder.findWrites(umlModel, read).values()) {
      for (MemberUsageFinder.Write write : writes) {
        if (locator.overlapsChange(srcDst, write.assignment())) {
          return true;
        }
        VariableDeclarationContainer member = RMCode.memberOf(write.context(), write.assignment());
        if (member instanceof UMLOperation writer && !useSites.getInvocationNodes(writer, srcDst, true).isEmpty()) {
          return true;
        }
      }
    }
    return false;
  }
}
