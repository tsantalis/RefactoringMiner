package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import java.util.stream.Collectors;
import javax.annotation.Nullable;

/**
 * Value flow (the TODO on data and control flow in HunkNetwork): the changes the value of unchanged code comes from,
 * through unchanged code of any length, as RM gives the code of the new revision. A value depends on every name and call
 * within it, a creation on its arguments; a local on the definitions reaching it, the iterable of the for-each declaring
 * it, and the arguments of the calls on it to methods whose body the model does not hold, which may store them in it (a
 * map filled by put); a call of a method of the model on what the method returns (a getter on the field it returns of the
 * object it is called on), its arguments being parts of the call; a static field on its initializer and the values
 * assigned to it anywhere in the model, as it is one value for the whole program.
 *
 * <p>An instance field is a value of each object: a field read on an object whose creations the walk knows (a local
 * defined by `new IndicesModule(...)`, or by a call returning such a creation) holds what the constructors of those
 * creations store in it, their parameters standing for the arguments of each creation. A field the code the walk starts
 * in reads on an object it names but whose creations the walk does not know (`path.isOmitted()`) is followed one step
 * only, to the changes that write it (as the usages of a field the changes assign) and to the changed arguments of the
 * creations of its own class whose constructor stores a parameter in it (argument -> parameter): going further, through
 * every writer of every field on the way, relates code to values of objects it never reads (measured on the oracle: the
 * builders of other tests, the configurations other code creates, mappers built five calls away). Within a method the
 * walk follows the result of, the fields of the object the method runs on are of an object the walk does not follow,
 * so they add nothing; so are the fields a class's own code reads, on itself or on another instance (its equals, its
 * toString), for every instance alike, where the changes writing them already take effect (see
 * UsageRelations#processUsages). A creation in test code makes an object of that test, which production code never
 * reads.
 *
 * <p>A value comes from a change within it, or from the addition it is part of when it computes the value rather than
 * names a local or a parameter (new code passing a parameter on passes what its callers give); moved code gives what it
 * gave. So does the result of a call of a method whose changes alter what its callers get. A creation is made of its
 * arguments: what a changed constructor does to the object lies in the fields it writes. The walk binds the names and
 * the calls of the code it walks without attaching files (see ReceiverTypeResolver#bindInvocationTarget); the writes of
 * a field and the creations of a constructor are found over the whole model as MemberUsageFinder finds them, which
 * attaches the files declaring what it binds. A value reaching itself through a cycle adds nothing more.
 *
 * <h2>Not decided here</h2>
 * <ul>
 *   <li>The objects a parameter or a field holds: the creations of an object are known through locals and returns only
 *   (see PointsTo for class sets through every value), and a value a setter stores is kept only on a receiver that is a
 *   local or an own field (spring_40493).</li>
 *   <li>The implementations a call may run by dispatch: a call binds to the method it names.</li>
 *   <li>The bodies of lambdas a call runs later, and the values a library hands to the lambdas it is given.</li>
 *   <li>The elements of a field filled by calls on it: only locals filled by calls are followed (es_110603).</li>
 * </ul>
 */
final class ValueFlow {
  /** The changes of the new revision, as HunkNetwork tells them. */
  interface Changes {
    /**
     * The changes the code at the range of the file holds, of what it computes: the changes within it, and, for code
     * computing a value rather than naming one, the addition it is part of.
     */
    List<Node> at(String path, int start, int end, boolean computing);

    /** The changes of the method altering what its callers get. */
    List<Node> of(UMLOperation operation);

    /** Where the argument of the call at the index lies within the fragment holding it (see ArgumentLocations#argumentLocation). */
    @Nullable
    LocationInfo argument(AbstractCall call, AbstractCodeFragment fragment, int index);

    /**
     * Whether the write lies in a new constructor storing its parameter in a final field every constructor stores one in
     * (see ValueRelays#storesCreationArgument): the field holds what the creations pass, as it did.
     */
    boolean storesCreationArgument(MemberUsageFinder.Write write, UMLAttribute field);

    /**
     * Whether the write is an increment or a decrement its member keeps as it was (see BehaviorChanges#keepsStep): it
     * stores what it stored, so the value of the field comes from no change of it.
     */
    boolean keepsStep(MemberUsageFinder.Write write, UMLAttribute field);
  }

  private final RMIndex rmIndex;
  private final StatementFlow statementFlow;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final MemberUsageFinder memberUsageFinder;
  private final PointsTo pointsTo;
  private final ValueRelays valueRelays;
  private final Changes changes;
  private final UMLModel umlModel;

  ValueFlow(RMIndex rmIndex, StatementFlow statementFlow, ReceiverTypeResolver receiverTypeResolver, MemberUsageFinder memberUsageFinder, PointsTo pointsTo,
            ValueRelays valueRelays, Changes changes, UMLModel umlModel) {
    this.rmIndex = rmIndex;
    this.statementFlow = statementFlow;
    this.receiverTypeResolver = receiverTypeResolver;
    this.memberUsageFinder = memberUsageFinder;
    this.pointsTo = pointsTo;
    this.valueRelays = valueRelays;
    this.changes = changes;
    this.umlModel = umlModel;
  }

  // A value: a range of offsets of a fragment, in a class and a member; a value of the code of a constructor run by a
  // known creation reads the parameters as the arguments of that creation. A value of the code the walk starts in (its
  // own value) reads the fields of the objects that code names; a value of a method it calls reads the fields of the
  // object the call runs on, which the walk does not follow into the method
  private record Value(AbstractCodeFragment fragment, int start, int end, UMLAbstractClass context,
                       @Nullable VariableDeclarationContainer member, @Nullable MemberUsageFinder.Call creation, boolean own) {
    ValueKey key() {
      return new ValueKey(fragment.getLocationInfo().getFilePath(), start, end,
              creation == null ? null : creation.call().getLocationInfo(), own);
    }
  }

  // A value as the walk tells values apart: the range of offsets of its file, the creation it is read for, and whether
  // it is the walk's own
  private record ValueKey(String path, int start, int end, @Nullable LocationInfo creation, boolean own) {
  }

  private final Map<ValueKey, Set<Node>> valueChanges = new HashMap<>();
  private final Map<UMLAttribute, Set<Node>> staticChanges = new IdentityHashMap<>();
  private final Map<UMLAttribute, Set<Node>> fieldWriteChanges = new IdentityHashMap<>();
  private final Map<UMLOperation, Set<Node>> returnChanges = new IdentityHashMap<>();
  private final Map<UMLAttribute, List<MemberUsageFinder.Write>> fieldWrites = new IdentityHashMap<>();

  /** The changes the value of the code at the location within the fragment comes from (see the class comment). */
  Set<Node> changesReaching(AbstractCodeFragment fragment, LocationInfo location, UMLAbstractClass context) {
    return changesOf(new Value(fragment, location.getStartOffset(), location.getEndOffset(), context,
            RMCode.memberOf(context, location), null, true));
  }

  private Set<Node> changesOf(Value value) {
    ValueKey key = value.key();
    Set<Node> known = valueChanges.get(key);
    if (known != null) {
      return known;
    }
    valueChanges.put(key, Set.of());
    Set<Node> found = new LinkedHashSet<>();
    // A name of a local or a parameter holds what its definitions give, wherever it lies: new code passing a parameter
    // on (a new constructor storing it, its super call) passes what its callers give
    boolean naming = value.fragment().getVariables().stream().anyMatch(variable -> variable.getLocationInfo().getStartOffset() == value.start()
            && variable.getLocationInfo().getEndOffset() == value.end() && namesLocal(variable.getString(), value));
    List<Node> changed = changes.at(value.fragment().getLocationInfo().getFilePath(), value.start(), value.end(), !naming);
    if (!changed.isEmpty()) {
      found.addAll(changed);
    } else {
      AbstractCodeFragment fragment = value.fragment();
      for (AbstractCall call : fragment.getMethodInvocations()) {
        if (within(call, value)) {
          found.addAll(callChanges(call, value));
        }
      }
      for (LeafExpression variable : fragment.getVariables()) {
        if (within(variable, value)) {
          found.addAll(nameChanges(variable.getString(), variable, value));
        }
      }
      // A receiver RM gives only as the text of a call (see Slices, not represented by RM) is read as the name it is
      for (AbstractCall call : fragment.getMethodInvocations()) {
        String receiver = call.getExpression();
        if (within(call, value) && receiver != null && fragment.getVariables().stream()
                .noneMatch(variable -> variable.getString().equals(receiver) && within(variable, value))) {
          found.addAll(nameChanges(receiver, null, value));
        }
      }
    }
    valueChanges.put(key, found);
    return found;
  }

  private static boolean namesLocal(String text, Value value) {
    VariableDeclarationContainer member = value.member();
    return value.fragment().searchVariableDeclaration(text) != null || member != null
            && member.getParameterDeclarationList().stream().anyMatch(parameter -> parameter.getVariableName().equals(text));
  }

  private static boolean within(LeafExpression leaf, Value value) {
    LocationInfo location = leaf.getLocationInfo();
    return value.start() <= location.getStartOffset() && location.getEndOffset() <= value.end();
  }

  // The changes the result of a call of a method of the model comes from: the method's own changes when they alter what
  // its callers get; for a getter, what the field it returns holds in the object it is called on; else what it returns.
  // Its arguments and receiver are parts of the value holding the call
  private Set<Node> callChanges(AbstractCall call, Value value) {
    UMLOperation target = receiverTypeResolver.bindInvocationTarget(call, value.context(), umlModel);
    if (target == null) {
      return Set.of();
    }
    List<Node> changed = changes.of(target);
    if (!changed.isEmpty()) {
      return new LinkedHashSet<>(changed);
    }
    UMLAbstractClass declaring = rmIndex.ownerOf(SrcDst.DST, target.getLocationInfo());
    UMLAttribute returned = declaring == null ? null : valueRelays.returnedField(target, declaring, umlModel);
    if (returned != null && !returned.isStatic()) {
      String receiver = call.getExpression();
      boolean named = receiver != null && !receiver.equals(value.context().getLANG().THIS);
      return instanceFieldChanges(returned, named ? receiverCreations(receiver, value) : null, value, named);
    }
    return returned(target);
  }

  private Set<Node> returned(UMLOperation operation) {
    Set<Node> known = returnChanges.get(operation);
    if (known != null) {
      return known;
    }
    returnChanges.put(operation, Set.of());
    Set<Node> found = new LinkedHashSet<>();
    UMLAbstractClass declaring = rmIndex.ownerOf(SrcDst.DST, operation.getLocationInfo());
    if (operation.getBody() != null && declaring != null) {
      for (AbstractStatement statement : operation.getBody().getCompositeStatement().getAllStatements()) {
        if (statement.getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.RETURN_STATEMENT) {
          LocationInfo location = statement.getLocationInfo();
          found.addAll(changesOf(new Value(statement, location.getStartOffset(), location.getEndOffset(), declaring, operation, null, false)));
        }
      }
    }
    returnChanges.put(operation, found);
    return found;
  }

  // The changes the value a name holds comes from: a local's, a parameter's (the argument of the creation the code runs
  // for) or a field's (by the name RM gives, or, for a name RM gives only as the text of a call, a field of a class
  // enclosing the code)
  private Set<Node> nameChanges(String text, @Nullable LeafExpression name, Value value) {
    AbstractCodeFragment fragment = value.fragment();
    VariableDeclarationContainer member = value.member();
    VariableDeclaration local = fragment.searchVariableDeclaration(text);
    List<VariableDeclaration> parameters = member == null ? List.of() : member.getParameterDeclarationList();
    for (int i = 0; i < parameters.size(); i++) {
      if (parameters.get(i).getVariableName().equals(text) && (local == null || local == parameters.get(i))) {
        MemberUsageFinder.Call creation = value.creation();
        return creation == null ? Set.of() : argumentChanges(creation, i, true);
      }
    }
    if (local != null) {
      return localChanges(local, value);
    }
    UMLAttribute field = name != null ? receiverTypeResolver.bindAccessTarget(name, value.context(), umlModel)
            : RMCode.enclosingField(text, fragment.getLocationInfo(), umlModel);
    if (field == null) {
      return Set.of();
    }
    if (field.isStatic()) {
      return staticChanges(field);
    }
    String receiver = LanguageKnowledge.receiverOf(text, value.context().getLANG());
    boolean named = receiver != null && !receiver.equals(value.context().getLANG().THIS);
    return instanceFieldChanges(field, named ? receiverCreations(receiver, value) : null, value, named);
  }

  // The changes the argument of the call at the index comes from: followed further, or, for a creation the walk does not
  // know the object of, only where it is a change itself
  private Set<Node> argumentChanges(MemberUsageFinder.Call call, int index, boolean follow) {
    if (index >= call.call().arguments().size()) {
      return Set.of();
    }
    LocationInfo argument = changes.argument(call.call(), call.fragment(), index);
    if (argument == null) {
      return Set.of();
    }
    Value value = new Value(call.fragment(), argument.getStartOffset(), argument.getEndOffset(), call.context(),
            RMCode.memberOf(call.context(), call.call().getLocationInfo()), null, false);
    if (!follow) {
      boolean naming = call.fragment().getVariables().stream().anyMatch(variable -> variable.getLocationInfo().getStartOffset() == value.start()
              && variable.getLocationInfo().getEndOffset() == value.end() && namesLocal(variable.getString(), value));
      return new LinkedHashSet<>(changes.at(argument.getFilePath(), argument.getStartOffset(), argument.getEndOffset(), !naming));
    }
    return changesOf(value);
  }

  // The changes the value of a local comes from: the definitions reaching the code reading it, the iterable of the
  // for-each declaring it, and the arguments of the calls on it to a method whose body the model does not hold
  private Set<Node> localChanges(VariableDeclaration local, Value value) {
    AbstractCodeFragment fragment = value.fragment();
    AbstractStatement reader = fragment instanceof AbstractStatement statement ? statement
            : rmIndex.statementHolding(SrcDst.DST, fragment.getLocationInfo());
    if (reader == null) {
      return Set.of();
    }
    Set<Node> found = new LinkedHashSet<>();
    for (AbstractStatement definition : statementFlow.definitionsReaching(SrcDst.DST, reader, local)) {
      int[] defined = RMCode.valueOf(definition, local);
      UMLAbstractClass context = rmIndex.ownerOf(SrcDst.DST, definition.getLocationInfo());
      if (defined != null && context != null) {
        found.addAll(changesOf(new Value(definition, defined[0], defined[1], context,
                RMCode.memberOf(context, definition.getLocationInfo()), value.creation(), value.own())));
      }
    }
    AbstractExpression iterable = iterableOf(local, reader);
    if (iterable != null) {
      LocationInfo location = iterable.getLocationInfo();
      found.addAll(changesOf(new Value(iterable, location.getStartOffset(), location.getEndOffset(), value.context(),
              value.member(), value.creation(), value.own())));
    }
    if (value.member() instanceof UMLOperation operation && operation.getBody() != null) {
      List<AbstractCodeFragment> fragments = new ArrayList<>();
      for (AbstractStatement statement : operation.getBody().getCompositeStatement().getAllStatements()) {
        fragments.add(statement);
        if (statement instanceof CompositeStatementObject composite) {
          fragments.addAll(composite.getExpressions());
        }
      }
      for (AbstractCodeFragment filling : fragments) {
        for (AbstractCall call : filling.getMethodInvocations()) {
          String receiver = call.getExpression();
          if (receiver == null || !receiver.equals(local.getVariableName()) || call.arguments().isEmpty()
                  || filling.searchVariableDeclaration(local.getVariableName()) != local) {
            continue;
          }
          UMLOperation target = receiverTypeResolver.bindInvocationTarget(call, value.context(), umlModel);
          if (target != null && target.getBody() != null) {
            continue;
          }
          for (int i = 0; i < call.arguments().size(); i++) {
            LocationInfo argument = changes.argument(call, filling, i);
            if (argument != null) {
              found.addAll(changesOf(new Value(filling, argument.getStartOffset(), argument.getEndOffset(), value.context(),
                      value.member(), value.creation(), value.own())));
            }
          }
        }
      }
    }
    return found;
  }

  // The iterable of the for-each among the statements holding the reader that declares the local, as RM gives its header
  @Nullable
  private static AbstractExpression iterableOf(VariableDeclaration local, AbstractStatement reader) {
    for (CompositeStatementObject holder = reader instanceof CompositeStatementObject composite ? composite : reader.getParent();
         holder != null; holder = holder.getParent()) {
      if (holder.getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.ENHANCED_FOR_STATEMENT
              && holder.getVariableDeclarations().stream().anyMatch(declared -> declared == local
              || declared.getVariableName().equals(local.getVariableName()) && declared.getLocationInfo().equals(local.getLocationInfo()))) {
        // The header holds the variable and the iterable, the code not overlapping the variable
        LocationInfo declared = local.getLocationInfo();
        return holder.getExpressions().stream().filter(expression -> expression.getLocationInfo().getEndOffset() <= declared.getStartOffset()
                || declared.getEndOffset() <= expression.getLocationInfo().getStartOffset()).reduce((first, second) -> second).orElse(null);
      }
    }
    return null;
  }

  // The changes the value of a static field comes from: its initializer and the values assigned to it in the model
  private Set<Node> staticChanges(UMLAttribute field) {
    Set<Node> known = staticChanges.get(field);
    if (known != null) {
      return known;
    }
    staticChanges.put(field, Set.of());
    Set<Node> found = new LinkedHashSet<>();
    UMLAbstractClass declaring = rmIndex.ownerOf(SrcDst.DST, field.getLocationInfo());
    AbstractExpression initializer = field.getVariableDeclaration().getInitializer();
    if (initializer != null && declaring != null) {
      LocationInfo location = initializer.getLocationInfo();
      found.addAll(changesOf(new Value(initializer, location.getStartOffset(), location.getEndOffset(), declaring, field, null, false)));
    }
    for (MemberUsageFinder.Write write : writesOf(field)) {
      found.addAll(changesOf(new Value(write.fragment(), write.name().getLocationInfo().getEndOffset(), write.assignment().getEndOffset(),
              write.context(), RMCode.memberOf(write.context(), write.assignment()), null, false)));
    }
    staticChanges.put(field, found);
    return found;
  }

  // The changes the value of an instance field comes from in the objects the creations make (see the class comment): its
  // initializer and what the constructors of the creations store in it; with no creation known, the changes writing it
  // and the changed arguments of the creations of a constructor storing its parameter in it
  private Set<Node> instanceFieldChanges(UMLAttribute field, @Nullable List<MemberUsageFinder.Call> creations, Value reader,
                                         boolean named) {
    if (creations == null) {
      UMLAbstractClass declaring = rmIndex.ownerOf(SrcDst.DST, field.getLocationInfo());
      return reader.own() && named && declaring != reader.context() ? fieldWriteChanges(field) : Set.of();
    }
    Set<Node> found = new LinkedHashSet<>();
    UMLAbstractClass declaring = rmIndex.ownerOf(SrcDst.DST, field.getLocationInfo());
    AbstractExpression initializer = field.getVariableDeclaration().getInitializer();
    if (initializer != null && declaring != null) {
      LocationInfo location = initializer.getLocationInfo();
      found.addAll(changesOf(new Value(initializer, location.getStartOffset(), location.getEndOffset(), declaring, field, null, false)));
    }
    for (MemberUsageFinder.Call creation : creations) {
      UMLOperation constructor = receiverTypeResolver.bindInvocationTarget(creation.call(), creation.context(), umlModel);
      if (constructor == null) {
        continue;
      }
      for (MemberUsageFinder.Write write : writesOf(field)) {
        if (constructor.getLocationInfo().subsumes(write.assignment())) {
          found.addAll(changesOf(new Value(write.fragment(), write.name().getLocationInfo().getEndOffset(),
                  write.assignment().getEndOffset(), write.context(), constructor, creation, false)));
        }
      }
    }
    return found;
  }

  private Set<Node> fieldWriteChanges(UMLAttribute field) {
    Set<Node> known = fieldWriteChanges.get(field);
    if (known != null) {
      return known;
    }
    Set<Node> found = new LinkedHashSet<>();
    boolean production = !LanguageKnowledge.isTest(field.getLocationInfo().getFilePath());
    for (MemberUsageFinder.Write write : writesOf(field)) {
      LocationInfo assignment = write.assignment();
      int start = write.name().getLocationInfo().getEndOffset();
      if (!changes.storesCreationArgument(write, field)) {
        found.addAll(changes.at(assignment.getFilePath(), start, assignment.getEndOffset(), true));
      }
      VariableDeclarationContainer member = RMCode.memberOf(write.context(), assignment);
      if (!(member instanceof UMLOperation constructor) || !constructor.isConstructor()) {
        continue;
      }
      List<VariableDeclaration> parameters = constructor.getParameterDeclarationList();
      for (LeafExpression variable : write.fragment().getVariables()) {
        LocationInfo location = variable.getLocationInfo();
        if (location.getStartOffset() != start && !(start <= location.getStartOffset() && location.getEndOffset() == assignment.getEndOffset())) {
          continue;
        }
        for (int i = 0; i < parameters.size(); i++) {
          if (!parameters.get(i).getVariableName().equals(variable.getString())) {
            continue;
          }
          // The creations of the field's own class: a subclass passing its parameter on to super(...) passes what its
          // own creations give
          for (MemberUsageFinder.Call creation : pointsTo.callsOf(constructor, umlModel)) {
            if (creation.call() instanceof ObjectCreation
                    && (!production || !LanguageKnowledge.isTest(creation.call().getLocationInfo().getFilePath()))) {
              found.addAll(argumentChanges(creation, i, false));
            }
          }
        }
      }
    }
    fieldWriteChanges.put(field, found);
    return found;
  }

  private List<MemberUsageFinder.Write> writesOf(UMLAttribute field) {
    return fieldWrites.computeIfAbsent(field, key -> memberUsageFinder.findWrites(umlModel, List.of(key)).getOrDefault(key, List.of())
            .stream().filter(write -> !changes.keepsStep(write, key)).toList());
  }

  // The creations of the object the receiver of a call or a field holds, when the walk knows them: a local whose every
  // definition reaching the code is a creation, or a call of a method of the model whose every return is one; null when
  // they are not known
  @Nullable
  private List<MemberUsageFinder.Call> receiverCreations(@Nullable String receiver, Value value) {
    if (receiver == null) {
      return null;
    }
    VariableDeclaration local = value.fragment().searchVariableDeclaration(receiver);
    VariableDeclarationContainer member = value.member();
    if (local == null || local.isParameter() || member != null && member.getParameterDeclarationList().contains(local)) {
      return null;
    }
    AbstractStatement reader = value.fragment() instanceof AbstractStatement statement ? statement
            : rmIndex.statementHolding(SrcDst.DST, value.fragment().getLocationInfo());
    List<AbstractStatement> definitions = reader == null ? List.of() : statementFlow.definitionsReaching(SrcDst.DST, reader, local);
    if (definitions.isEmpty()) {
      return null;
    }
    List<MemberUsageFinder.Call> creations = new ArrayList<>();
    for (AbstractStatement definition : definitions) {
      int[] defined = RMCode.valueOf(definition, local);
      UMLAbstractClass context = rmIndex.ownerOf(SrcDst.DST, definition.getLocationInfo());
      List<MemberUsageFinder.Call> made = defined == null || context == null ? null : creationsAt(definition, defined, context);
      if (made == null) {
        return null;
      }
      creations.addAll(made);
    }
    return creations;
  }

  // The creations the code at the range is: a creation, or a call of a method of the model whose every return is a
  // creation (a factory, a test helper building the object); null for other code
  @Nullable
  private List<MemberUsageFinder.Call> creationsAt(AbstractCodeFragment fragment, int[] range, UMLAbstractClass context) {
    for (AbstractCall creation : fragment.getCreations()) {
      LocationInfo location = creation.getLocationInfo();
      if (location.getStartOffset() == range[0] && location.getEndOffset() == range[1]) {
        return List.of(new MemberUsageFinder.Call(creation, fragment, context));
      }
    }
    for (AbstractCall call : fragment.getMethodInvocations()) {
      LocationInfo location = call.getLocationInfo();
      if (location.getStartOffset() != range[0] || location.getEndOffset() != range[1]) {
        continue;
      }
      UMLOperation target = receiverTypeResolver.bindInvocationTarget(call, context, umlModel);
      UMLAbstractClass declaring = target == null || target.getBody() == null ? null : rmIndex.ownerOf(SrcDst.DST, target.getLocationInfo());
      if (declaring == null) {
        return null;
      }
      List<MemberUsageFinder.Call> creations = new ArrayList<>();
      for (AbstractStatement statement : target.getBody().getCompositeStatement().getAllStatements()) {
        if (statement.getLocationInfo().getCodeElementType() != LocationInfo.CodeElementType.RETURN_STATEMENT) {
          continue;
        }
        AbstractCall returned = statement.getCreations().stream().filter(creation -> RMCode.returnsWhole(statement, creation))
                .findFirst().orElse(null);
        if (returned == null) {
          return null;
        }
        creations.add(new MemberUsageFinder.Call(returned, statement, declaring));
      }
      return creations.isEmpty() ? null : creations;
    }
    return null;
  }

  // ---- Forward: the changed methods a value of a change runs into through unchanged code ----

  // What a parameter of an operation the walk enters becomes: the changed methods it runs into, whether the operation
  // returns a value holding it, and whether it stores it in a field of the instance (a fluent setter of a builder)
  private record Summary(Set<Node> reached, boolean returns, boolean stores) {
  }

  // A parameter of an operation, by the location RM gives the operation and the index of the parameter
  private record SummaryKey(LocationInfo operation, int parameter) {
  }

  private final Map<SummaryKey, Summary> summaries = new HashMap<>();

  /**
   * The changed methods the value of the code at the range of the statement runs into through unchanged code of the
   * model: an unchanged method a call passes it to runs a changed method on it (argument -> parameter), directly or
   * through further unchanged methods; the changed methods the change's own member calls are the diffs' to relate; a call on an object holding it, as a builder a fluent setter stored it in,
   * runs a changed method; the result of a call holding it (of a library method, of a method returning its parameter or
   * a fluent step returning the instance) and the locals assigned a value holding it carry it on to the code reading
   * them. Fields are not followed (see the class comment), but for the instance of a fluent step storing the value.
   */
  Set<Node> changesReached(AbstractStatement statement, int start, int end, UMLAbstractClass context) {
    Flow flow = new Flow(context, RMCode.memberOf(context, statement.getLocationInfo()), false);
    flow.statement(statement, List.of(new int[]{start, end}), Set.of());
    return flow.reached;
  }

  private Summary summary(UMLOperation operation, int parameter) {
    SummaryKey key = new SummaryKey(operation.getLocationInfo(), parameter);
    Summary known = summaries.get(key);
    if (known != null) {
      return known;
    }
    summaries.put(key, new Summary(Set.of(), false, false));
    UMLAbstractClass declaring = rmIndex.ownerOf(SrcDst.DST, operation.getLocationInfo());
    if (operation.getBody() == null || declaring == null || parameter >= operation.getParameterDeclarationList().size()) {
      return summaries.get(key);
    }
    VariableDeclaration read = operation.getParameterDeclarationList().get(parameter);
    Flow flow = new Flow(declaring, operation, true);
    for (AbstractStatement statement : operation.getBody().getCompositeStatement().getAllStatements()) {
      List<int[]> reads = new ArrayList<>();
      for (AbstractCodeFragment fragment : RMCode.ownCode(statement)) {
        for (LocationInfo at : DataFlow.readsAt(fragment, read)) {
          reads.add(new int[]{at.getStartOffset(), at.getEndOffset()});
        }
      }
      if (!reads.isEmpty()) {
        flow.statement(statement, reads, Set.of(read));
      }
    }
    Summary summary = new Summary(flow.reached, flow.returns, flow.stores);
    summaries.put(key, summary);
    return summary;
  }

  // Whether every return of the operation returns the instance itself, as a fluent step
  private static boolean returnsThis(UMLOperation operation) {
    if (operation.getBody() == null) {
      return false;
    }
    boolean returns = false;
    for (AbstractStatement statement : operation.getBody().getCompositeStatement().getAllStatements()) {
      if (statement.getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.RETURN_STATEMENT) {
        if (!statement.getString().equals(statement.getLANG().RETURN_THIS)) {
          return false;
        }
        returns = true;
      }
    }
    return returns;
  }

  // A statement the forward walk enters with the ranges of its code holding the value (RM's statements compare by
  // identity)
  private record Visit(AbstractStatement statement, Set<List<Integer>> ranges) {
  }

  // A walk forward within one member
  private final class Flow {
    private final UMLAbstractClass context;
    @Nullable
    private final VariableDeclarationContainer member;
    private final Set<Node> reached = new LinkedHashSet<>();
    private final Set<Visit> visited = new HashSet<>();
    // Whether the walk runs in an unchanged member the value entered, rather than in the member of the change, whose
    // own calls of changed methods the diffs relate already
    private final boolean entered;
    private boolean returns;
    private boolean stores;

    Flow(UMLAbstractClass context, @Nullable VariableDeclarationContainer member, boolean entered) {
      this.context = context;
      this.member = member;
      this.entered = entered;
    }

    // Whether the receiver is a field of the instance, by its name alone or through this (no local, no call), as RM
    // core composes a field through this from its Constants
    private boolean namesOwnField(@Nullable String receiver) {
      if (receiver == null) {
        return false;
      }
      String thisDot = context.getLANG().THIS_DOT;
      return context.getAttributes().stream().anyMatch(attribute -> receiver.equals(attribute.getName())
              || receiver.equals(thisDot + attribute.getName()));
    }

    private static boolean overlaps(int start, int end, List<int[]> ranges) {
      return ranges.stream().anyMatch(range -> range[0] < end && start < range[1]);
    }

    // Whether the code at the range holds the value: code within a range the walk starts from (the change), or code
    // the walk marks (a local read, the result of a call given the value) as it is; an enclosing expression holds it
    // only once marked, and the code within a marked call (its other arguments) does not
    private static boolean carries(int start, int end, List<int[]> seeds, List<int[]> marked) {
      return seeds.stream().anyMatch(range -> range[0] <= start && end <= range[1])
              || marked.stream().anyMatch(range -> range[0] == start && range[1] == end);
    }

    // The statement, with the ranges of its code holding the value and the locals holding it
    void statement(AbstractStatement statement, List<int[]> ranges, Set<VariableDeclaration> locals) {
      Visit key = new Visit(statement, ranges.stream().map(range -> List.of(range[0], range[1])).collect(Collectors.toSet()));
      if (!visited.add(key)) {
        return;
      }
      List<int[]> taint = new ArrayList<>(ranges);
      List<int[]> marked = new ArrayList<>();
      Set<VariableDeclaration> carrying = new LinkedHashSet<>();
      for (AbstractCodeFragment fragment : RMCode.ownCode(statement)) {
        for (LeafExpression variable : fragment.getVariables()) {
          VariableDeclaration local = fragment.searchVariableDeclaration(variable.getString());
          if (local != null && locals.contains(local)) {
            LocationInfo at = variable.getLocationInfo();
            marked.add(new int[]{at.getStartOffset(), at.getEndOffset()});
          }
        }
        List<AbstractCall> calls = RMCode.callsOf(fragment);
        Set<AbstractCall> done = Collections.newSetFromMap(new IdentityHashMap<>());
        boolean grew = true;
        while (grew) {
          grew = false;
          for (AbstractCall call : calls) {
            if (done.contains(call)) {
              continue;
            }
            List<Integer> arguments = new ArrayList<>();
            for (int i = 0; i < call.arguments().size(); i++) {
              LocationInfo argument = changes.argument(call, fragment, i);
              if (argument != null && carries(argument.getStartOffset(), argument.getEndOffset(), taint, marked)) {
                arguments.add(i);
              }
            }
            int[] receiver = receiverRange(call, fragment);
            String receiverName = call.getExpression() == null ? null : call.getExpression();
            VariableDeclaration receiverLocal = receiverName == null ? null : fragment.searchVariableDeclaration(receiverName);
            boolean onValue = receiver != null && carries(receiver[0], receiver[1], taint, marked)
                    || receiverLocal != null && locals.contains(receiverLocal);
            if (arguments.isEmpty() && !onValue) {
              continue;
            }
            done.add(call);
            // A call given the value is bound as the calls of the changes are, attaching the file declaring its target:
            // what it runs on the value is what the walk follows
            UMLOperation target = receiverTypeResolver.resolveInvocationTarget(call, context, umlModel);
            boolean result;
            if (target != null && !changes.of(target).isEmpty()) {
              if (entered) {
                reached.addAll(changes.of(target));
              }
              result = false;
            } else if (target != null && target.getBody() != null && rmIndex.ownerOf(SrcDst.DST, target.getLocationInfo()) != null) {
              boolean stored = false;
              result = false;
              for (int i : arguments) {
                Summary summary = summary(target, i);
                reached.addAll(summary.reached());
                result |= summary.returns();
                stored |= summary.stores();
              }
              // A method called on an object holding the value gives a value of it, as a builder's build() gives the object
              // made of what its steps stored; a fluent step storing the value returns the instance holding it
              result |= onValue || stored && returnsThis(target);
              if (stored && receiverLocal != null) {
                carrying.add(receiverLocal);
              } else if (stored && namesOwnField(receiverName)) {
                stores = true;
              }
            } else {
              // A method whose body the model does not hold gives a value of its arguments and receiver, and may keep
              // its arguments in its receiver (a map filled by put)
              result = true;
              if (!arguments.isEmpty() && receiverLocal != null) {
                carrying.add(receiverLocal);
              } else if (!arguments.isEmpty() && namesOwnField(receiverName)) {
                stores = true;
              }
            }
            if (result) {
              LocationInfo at = call.getLocationInfo();
              marked.add(new int[]{at.getStartOffset(), at.getEndOffset()});
              grew = true;
            }
          }
        }
        // The locals the statement gives a value holding it, and what it returns or stores in the instance
        if (statement instanceof AbstractStatement) {
          for (VariableDeclaration declared : statement.getVariableDeclarations()) {
            int[] value = RMCode.valueOf(statement, declared);
            if (value != null && (overlaps(value[0], value[1], taint)
                    || marked.stream().anyMatch(range -> value[0] <= range[0] && range[1] <= value[1]))) {
              carrying.add(declared);
            }
          }
          for (LeafExpression assignment : fragment.getAssignments()) {
            LocationInfo assigned = assignment.getLocationInfo();
            for (LeafExpression variable : fragment.getVariables()) {
              LocationInfo target = variable.getLocationInfo();
              int[] value = {target.getEndOffset(), assigned.getEndOffset()};
              if (target.getStartOffset() != assigned.getStartOffset() || !overlaps(value[0], value[1], taint)
                      && marked.stream().noneMatch(range -> value[0] <= range[0] && range[1] <= value[1])) {
                continue;
              }
              VariableDeclaration local = fragment.searchVariableDeclaration(variable.getString());
              if (local != null) {
                carrying.add(local);
              } else {
                stores = true;
              }
            }
          }
        }
        if (statement.getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.RETURN_STATEMENT
                && (overlaps(statement.getLocationInfo().getStartOffset(), statement.getLocationInfo().getEndOffset(), taint)
                || !marked.isEmpty())) {
          returns = true;
        }
      }
      for (VariableDeclaration local : carrying) {
        for (AbstractStatement reader : statementFlow.readersReached(statement, local)) {
          List<int[]> reads = new ArrayList<>();
          for (AbstractCodeFragment fragment : RMCode.ownCode(reader)) {
            for (LocationInfo at : DataFlow.readsAt(fragment, local)) {
              reads.add(new int[]{at.getStartOffset(), at.getEndOffset()});
            }
          }
          if (!reads.isEmpty()) {
            statement(reader, reads, Set.of(local));
          }
        }
      }
    }
  }

  // The range of the receiver of the call in the fragment, as RM gives it: a call, a creation or a name starting where
  // the call does (see PointsTo#receiverOf)
  @Nullable
  private static int[] receiverRange(AbstractCall call, AbstractCodeFragment fragment) {
    String receiver = call.getExpression();
    if (receiver == null) {
      return null;
    }
    LocationInfo location = call.getLocationInfo();
    List<LeafExpression> leaves = new ArrayList<>(fragment.getMethodInvocations());
    leaves.addAll(fragment.getCreations());
    leaves.addAll(fragment.getVariables());
    for (LeafExpression leaf : leaves) {
      LocationInfo at = leaf.getLocationInfo();
      if (leaf != call && at.getStartOffset() == location.getStartOffset() && at.getEndOffset() < location.getEndOffset()
              && leaf.getString().equals(receiver)) {
        return new int[]{at.getStartOffset(), at.getEndOffset()};
      }
    }
    return null;
  }
}
