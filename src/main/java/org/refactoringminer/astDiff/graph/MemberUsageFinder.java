package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;

import java.util.*;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;

/**
 * Finds the invocations of the operations and the accesses of the attributes of a model, binding each call and each
 * name the way the compiler does, through {@link ReceiverTypeResolver}. It replaces, for the hunk network,
 * {@code UMLModelDiff.findInvocationsInParentModel/ChildModel} and {@code UMLModelDiff.findFieldAccessesInParentModel/ChildModel}.
 *
 * Only the calls and names reaching the changes are bound, overlapping them outside the bodies of the lambdas and
 * anonymous classes within them (the others reach no change node), and the names a changed value is assigned to. Binding one attaches the
 * file declaring its target to the model diff when it is not there yet, so the model gets exactly the unchanged files
 * declaring what the changes use. The searches for the uses of given members ({@link #bindUses}, {@link #findWrites},
 * {@link #findCalls}) bind without attaching: a target they find in a file the model does not hold is no member they
 * look for, which the model holds, so attaching its file would only grow the model the later searches scan.
 *
 * <h2>Not represented by RM, so not found or not decided here</h2>
 * <ul>
 *   <li>Java names: the Visitor never records a lowercase chain {@code a.b.c} as a whole. When the chain is a call
 *   receiver or an argument ({@code a.b.c.m()}, {@code foo(a.b.c)}, {@code new X(a.b.c)}) it records only {@code a.b},
 *   so the access of {@code c} is not represented; elsewhere (e.g., an assignment) it records {@code c} as a bare simple
 *   name, which reads as an unqualified name. It records the member name of a field access whose qualifier is not {@code this}
 *   ({@code foo().x}, {@code arr[0].x}) and of a super field access ({@code super.x}) as a bare simple name, which reads
 *   as an unqualified name. A FIELD_ACCESS (or QUALIFIED_NAME) node with its qualifier is needed for every member
 *   access.</li>
 *   <li>Enum constant arguments are kept as strings ({@code UMLEnumConstant.getArguments}), with no calls or
 *   variables.</li>
 *   <li>Kotlin callable references do not record their receiver ({@code Foo::bar} and {@code ::bar} both have no
 *   expression), so they are not bound.</li>
 *   <li>Kotlin named arguments are kept only as argument text, with no parameter name, so arguments are matched to
 *   parameters by position.</li>
 *   <li>A class declared inside a method does not link to the method's locals it can use, so a simple name in it is
 *   not checked against those locals.</li>
 *   <li>TypeScript super calls are recorded as plain method invocations named {@code super} ({@code super(...)}) or
 *   {@code super.m} ({@code super.m()}), not as a SUPER_CONSTRUCTOR_INVOCATION or a SUPER_METHOD_INVOCATION named
 *   {@code m}, so they are not bound.</li>
 *   <li>The qualifiers of a name chain, the type of a cast, the class a type literal names, the operator of a prefix or
 *   postfix expression ({@code x++}, Kotlin {@code x!!}) and {@code super} as a receiver are recorded only as text, so
 *   they are read from that text by the syntax of the language (see the RM gaps atop LanguageKnowledge); besides the
 *   names, call receivers, arguments and literals RM keeps as strings, compared as they are, this is the only text
 *   read.</li>
 * </ul>
 * Members of supertypes outside the repository and the platform library are not visible either.
 *
 * <h2>Derivable from RM, not derived here yet</h2>
 * <ul>
 *   <li>The types of expressions are not recorded by RM, but follow from what it records; they are inferred here for
 *   names, calls, creations, casts, literals, field and array accesses, infix expressions (from the operator RM records
 *   with each), conditional expressions and implicitly typed lambda parameters (from the functional interface of the
 *   call taking the lambda). Other arguments (e.g., switch expressions, lambdas themselves) have an unknown type, which
 *   can leave a call between overloads undecided.</li>
 *   <li>The functional type a method or creation reference is converted to gives the arity of the referenced method
 *   (less the receiver for an instance method referred to through a type). It is found for a reference passed as an
 *   argument, from the parameter of the call taking it, when that parameter has a written functional interface type or
 *   a type variable the receiver's type binds (the T of BiConsumer#accept); not yet for a reference given as an
 *   initializer, an assigned or a returned value, or passed to a parameter typed by a type variable of the called method,
 *   which only inference from the other arguments binds. Otherwise a reference is bound only when the receiver type has a single member method (constructor)
 *   with the name.</li>
 * </ul>
 * <p>
 * The usages of a model are indexed by {@link #bindChanges}, which attaches the files declaring them; it is called
 * before querying the model, and the model must not otherwise change afterwards.
 */
public class MemberUsageFinder {

  private final ReceiverTypeResolver resolver;
  private final BiPredicate<UMLModel, LocationInfo> inChange;
  private final Map<UMLModel, Index> indexes = new IdentityHashMap<>();
  private final Map<UMLModel, Index> useIndexes = new IdentityHashMap<>();
  // The bound names a value is assigned to, with the assignment
  private final Map<LocationInfo, LocationInfo> writes = new HashMap<>();
  // The code holding each bound call, as RM records it
  private final Map<AbstractCall, AbstractCodeFragment> callFragments = new IdentityHashMap<>();

  /**
   * @param inChange whether code of a model reaches a change, which limits the calls and names bound
   */
  public MemberUsageFinder(ReceiverTypeResolver resolver, BiPredicate<UMLModel, LocationInfo> inChange) {
    this.resolver = resolver;
    this.inChange = inChange;
  }

  public List<AbstractCall> findInvocations(UMLOperation operation, UMLModel umlModel) {
    return indexes.get(umlModel).invocations().getOrDefault(operation, List.of());
  }

  /**
   * The references to the operation outside the changes passed as they are to a call reaching a change, as the
   * EsStatsQueryExec::new a changed NodeInfo.create(this, EsStatsQueryExec::new, indexName, ...) passes the changed
   * indexName on to: what the call passes reaches the operation (see ArgumentLocations#forwardedArgument).
   */
  public List<AbstractCall> findPassedReferences(UMLOperation operation, UMLModel umlModel) {
    return indexes.get(umlModel).passedReferences().getOrDefault(operation, List.of());
  }

  /** The code holding a call {@link #findInvocations}, {@link #findPassedReferences} or {@link #findUnchangedInvocations} gives, as RM records it. */
  @Nullable
  public AbstractCodeFragment fragmentOf(AbstractCall call) {
    return callFragments.get(call);
  }

  // TODO: a call of an accessor returning or assigning a field (a one-line getter, a setter storing its parameter) is no
  //  access of the field, so changes reading and writing a field through its accessors relate by nothing (rocketmq_8130)
  public List<LeafExpression> findAccesses(UMLAttribute attribute, UMLModel umlModel) {
    return indexes.get(umlModel).accesses().getOrDefault(attribute, List.of());
  }

  /** The calls of the changes running the accessor a record class declares for the component (see ReceiverTypeResolver#recordAccessorOf). */
  public List<AbstractCall> findAccessorCalls(UMLAttribute component, UMLModel umlModel) {
    return indexes.get(umlModel).accessorCalls().getOrDefault(component, List.of());
  }

  /** The creations of the changes running the canonical constructor a record declares implicitly (see ReceiverTypeResolver#canonicalRecordOf). */
  public List<AbstractCall> findCanonicalCreations(UMLClass record, UMLModel umlModel) {
    return indexes.get(umlModel).canonicalCreations().getOrDefault(record, List.of());
  }

  /**
   * The names in anonymous classes referring to the local variable or parameter, which RM records as used in its scope
   * only by the statements of its container and of the anonymous classes these statements create directly.
   */
  public List<LeafExpression> findAnonymousClassAccesses(VariableDeclaration local, UMLModel umlModel) {
    return indexes.get(umlModel).anonymousClassAccesses().getOrDefault(local, List.of());
  }

  /**
   * Binds the calls and names of the changes in the model, attaching the files declaring their targets; called once
   * per model, before querying it or iterating over its classes, which this grows.
   */
  public void bindChanges(UMLModel umlModel) {
    indexes.computeIfAbsent(umlModel, this::buildIndex);
  }

  /**
   * Whether a value is assigned to the name, a bound access of an attribute: it is the target of an assignment RM
   * records in its code.
   */
  public boolean isWrite(LeafExpression access) {
    return writes.containsKey(access.getLocationInfo());
  }

  /**
   * The assignment of a value to the name, a bound access of an attribute {@link #isWrite} tells is written: the name
   * with the value assigned to it.
   */
  public LocationInfo assignmentOf(LeafExpression access) {
    return writes.get(access.getLocationInfo());
  }

  /**
   * The calls of the operation outside the changes, once {@link #bindUses} bound them.
   */
  public List<AbstractCall> findUnchangedInvocations(UMLOperation operation, UMLModel umlModel) {
    Index index = useIndexes.get(umlModel);
    return index == null ? List.of() : index.invocations().getOrDefault(operation, List.of());
  }

  /**
   * The names referring to the attribute outside the changes, once {@link #bindUses} bound them.
   */
  public List<LeafExpression> findUnchangedAccesses(UMLAttribute attribute, UMLModel umlModel) {
    Index index = useIndexes.get(umlModel);
    return index == null ? List.of() : index.accesses().getOrDefault(attribute, List.of());
  }

  /**
   * Binds the calls and names outside the changes that may refer to one of the given members, by their names, the way
   * {@link #bindChanges} binds the ones of the changes: the uses of changed members by unchanged code. Called once per
   * model, after {@link #bindChanges}.
   */
  public void bindUses(UMLModel umlModel, Collection<UMLOperation> operations, Collection<UMLAttribute> attributes) {
    Set<UMLOperation> targetOperations = Collections.newSetFromMap(new IdentityHashMap<>());
    targetOperations.addAll(operations);
    Set<UMLAttribute> targetAttributes = Collections.newSetFromMap(new IdentityHashMap<>());
    targetAttributes.addAll(attributes);
    CallCandidates callCandidates = CallCandidates.of(operations);
    Set<String> attributeNames = new HashSet<>();
    attributes.forEach(attribute -> attributeNames.add(attribute.getName()));

    Index index = new Index(new IdentityHashMap<>(), new IdentityHashMap<>(), new IdentityHashMap<>(), new IdentityHashMap<>(), new IdentityHashMap<>(),
            new IdentityHashMap<>());
    Set<LocationInfo> seenCalls = new HashSet<>();
    Set<LocationInfo> seenVariables = new HashSet<>();
    for (Site site : sitesOf(umlModel).named(callCandidates.keys(), attributeNames)) {
      AbstractCodeFragment fragment = site.fragment();
      UMLAbstractClass context = site.context();
      if (site.code() instanceof AbstractCall call) {
        if (!seenCalls.add(call.getLocationInfo()) || inChange.test(umlModel, call.getLocationInfo())
                || !callCandidates.mayBindTo(call, targetOperations)) {
          continue;
        }
        UMLOperation target = resolver.bindInvocationTargetAmong(call, context, umlModel, targetOperations).target();
        if (target != null && targetOperations.contains(target)) {
          index.invocations().computeIfAbsent(target, key -> new ArrayList<>()).add(call);
          callFragments.put(call, fragment);
        }
        continue;
      }
      LeafExpression variable = (LeafExpression) site.code();
      if (!seenVariables.add(variable.getLocationInfo()) || inChange.test(umlModel, variable.getLocationInfo())) {
        continue;
      }
      AbstractCodeFragment selector = switchSelectorOf(fragment);
      UMLAttribute target = selector != null && variable.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.SIMPLE_NAME)
              ? resolver.bindCaseLabelTarget(variable, selector, context, umlModel)
              : resolver.bindAccessTarget(variable, context, umlModel);
      if (target != null && targetAttributes.contains(target)) {
        index.accesses().computeIfAbsent(target, key -> new ArrayList<>()).add(variable);
        LocationInfo assignment = assignmentOf(variable, fragment);
        if (assignment != null) {
          writes.put(variable.getLocationInfo(), assignment);
        }
      }
    }
    useIndexes.put(umlModel, index);
  }

  /**
   * The assignments to the given attributes anywhere in the model, changed or not, by attribute: the name assigned with
   * the value assigned to it, and the fragment holding it. Binds the names the way {@link #bindUses} does, without
   * recording them as uses.
   */
  public Map<UMLAttribute, List<Write>> findWrites(UMLModel umlModel, Collection<UMLAttribute> attributes) {
    Set<UMLAttribute> targetAttributes = Collections.newSetFromMap(new IdentityHashMap<>());
    targetAttributes.addAll(attributes);
    Set<String> attributeNames = new HashSet<>();
    attributes.forEach(attribute -> attributeNames.add(attribute.getName()));
    Map<UMLAttribute, List<Write>> found = new IdentityHashMap<>();
    if (attributes.isEmpty()) {
      return found;
    }
    Set<LocationInfo> seenVariables = new HashSet<>();
    for (Site site : sitesOf(umlModel).named(Set.of(), attributeNames)) {
      LeafExpression variable = (LeafExpression) site.code();
      LocationInfo assignment = assignmentOf(variable, site.fragment());
      if (assignment == null || !seenVariables.add(variable.getLocationInfo())) {
        continue;
      }
      UMLAttribute target = resolver.bindAccessTarget(variable, site.context(), umlModel);
      if (target != null && targetAttributes.contains(target)) {
        found.computeIfAbsent(target, key -> new ArrayList<>()).add(new Write(variable, assignment, site.fragment(), site.context()));
      }
    }
    return found;
  }

  /**
   * The calls (and creations) of the given operations anywhere in the model, changed or not, by operation, with the
   * fragment holding them. Binds them the way {@link #bindUses} does, without recording them as uses.
   */
  public Map<UMLOperation, List<Call>> findCalls(UMLModel umlModel, Collection<UMLOperation> operations) {
    Set<UMLOperation> targetOperations = Collections.newSetFromMap(new IdentityHashMap<>());
    targetOperations.addAll(operations);
    CallCandidates callCandidates = CallCandidates.of(operations);
    Map<UMLOperation, List<Call>> found = new IdentityHashMap<>();
    if (operations.isEmpty()) {
      return found;
    }
    Set<LocationInfo> seenCalls = new HashSet<>();
    for (Site site : sitesOf(umlModel).named(callCandidates.keys(), Set.of())) {
      AbstractCall call = (AbstractCall) site.code();
      if (!seenCalls.add(call.getLocationInfo()) || !callCandidates.mayBindTo(call, targetOperations)) {
        continue;
      }
      UMLOperation target = boundTarget(call, site.context(), umlModel, targetOperations);
      if (target != null && targetOperations.contains(target)) {
        found.computeIfAbsent(target, key -> new ArrayList<>()).add(new Call(call, site.fragment(), site.context()));
      }
    }
    return found;
  }

  // The target each call findCalls bound was bound to, with the classes the model held then: a call is bound for every
  // operation of its name looked for, and binds the same way as long as the model holds the same classes (a file
  // attached since may bind it anew)
  private final Map<UMLModel, Map<AbstractCall, BoundTarget>> boundTargets = new IdentityHashMap<>();

  private record BoundTarget(int modelClasses, @Nullable UMLOperation target) {
  }

  // The target of the call when it may be one of the wanted operations: a call none of whose candidates is wanted binds
  // to none of them, which is told without choosing among its candidates (see ReceiverTypeResolver#bindInvocationTargetAmong)
  // and is not kept, as other operations may be wanted of it later
  @Nullable
  private UMLOperation boundTarget(AbstractCall call, UMLAbstractClass context, UMLModel umlModel, Set<UMLOperation> wanted) {
    Map<AbstractCall, BoundTarget> modelTargets = boundTargets.computeIfAbsent(umlModel, key -> new IdentityHashMap<>());
    BoundTarget bound = modelTargets.get(call);
    if (bound == null || bound.modelClasses() != umlModel.getClassList().size()) {
      ReceiverTypeResolver.WantedBinding binding = resolver.bindInvocationTargetAmong(call, context, umlModel, wanted);
      if (!binding.wantedCandidate()) {
        return null;
      }
      bound = new BoundTarget(umlModel.getClassList().size(), binding.target());
      modelTargets.put(call, bound);
    }
    return bound.target();
  }

  // The code of each class, made once: the scans over the model (bindUses, findWrites, findCalls) visit the same classes
  // again and again
  private final Map<UMLAbstractClass, List<FragmentCode>> classCode = new IdentityHashMap<>();

  /** A fragment of the code of a class, with its calls and the names that may access an attribute. */
  private record FragmentCode(AbstractCodeFragment fragment, List<AbstractCall> calls, List<LeafExpression> accessCandidates) {
  }

  private List<FragmentCode> codeOf(UMLAbstractClass umlClass) {
    return classCode.computeIfAbsent(umlClass, key -> fragmentsOf(key).stream()
            .map(fragment -> new FragmentCode(fragment, RMCode.callsOf(fragment), accessCandidatesOf(fragment))).toList());
  }

  // The calls and names of the classes of each model, in the order a scan over its classes visits them, by what they may
  // bind by (see CallKey, ReceiverTypeResolver#memberName)
  private final Map<UMLModel, Sites> sites = new IdentityHashMap<>();

  /** A call (or creation) or a name of a model, the fragment and the class holding it, and its place in the scan order. */
  private record Site(int order, Object code, AbstractCodeFragment fragment, UMLAbstractClass context) {
  }

  /**
   * The calls and names of a prefix of the class list of a model, which only grows (files are attached at its end): a
   * scan reads the classes the model holds when it starts, as the scans over a copy of the list did.
   */
  private static final class Sites {
    private int indexedClasses = 0;
    private int order = 0;
    private final Set<UMLAbstractClass> seenClasses = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<CallKey, List<Site>> calls = new HashMap<>();
    private final Map<String, List<Site>> accesses = new HashMap<>();

    // The calls with one of the keys and the names with one of the member names, in scan order (a fragment's calls
    // before its names)
    List<Site> named(Set<CallKey> callKeys, Set<String> memberNames) {
      List<Site> named = new ArrayList<>();
      callKeys.forEach(key -> named.addAll(calls.getOrDefault(key, List.of())));
      memberNames.forEach(name -> named.addAll(accesses.getOrDefault(name, List.of())));
      named.sort(Comparator.comparingInt(Site::order));
      return named;
    }
  }

  private Sites sitesOf(UMLModel umlModel) {
    Sites modelSites = sites.computeIfAbsent(umlModel, key -> new Sites());
    List<UMLClass> classList = umlModel.getClassList();
    for (; modelSites.indexedClasses < classList.size(); modelSites.indexedClasses++) {
      UMLClass umlClass = classList.get(modelSites.indexedClasses);
      List<UMLAbstractClass> classes = new ArrayList<>(List.of(umlClass));
      classes.addAll(umlClass.getAnonymousClassList());
      for (UMLAbstractClass context : classes) {
        if (!modelSites.seenClasses.add(context)) {
          continue;
        }
        for (FragmentCode code : codeOf(context)) {
          for (AbstractCall call : code.calls()) {
            CallKey key = CallKey.of(call);
            if (key != null) {
              modelSites.calls.computeIfAbsent(key, k -> new ArrayList<>()).add(new Site(modelSites.order++, call, code.fragment(), context));
            }
          }
          for (LeafExpression variable : code.accessCandidates()) {
            modelSites.accesses.computeIfAbsent(ReceiverTypeResolver.memberName(variable), k -> new ArrayList<>())
                    .add(new Site(modelSites.order++, variable, code.fragment(), context));
          }
        }
      }
    }
    return modelSites;
  }

  /** A call of an operation, the fragment holding it and its class. */
  public record Call(AbstractCall call, AbstractCodeFragment fragment, UMLAbstractClass context) {
  }

  /** An assignment to an attribute: the name assigned, the name with its value, the fragment holding it and its class. */
  public record Write(LeafExpression name, LocationInfo assignment, AbstractCodeFragment fragment, UMLAbstractClass context) {
  }

  // The assignment of the fragment the name is the target of, which starts with it, or the increment or the decrement of
  // it: a step assigns the variable too (JLS 15.14.2, 15.15.1), though RM records it as a postfix or a prefix expression
  // (AbstractCodeFragment#getPostfixExpressions, #getPrefixExpressions), not as an assignment, its operator told by its
  // text (see DataFlow#stepOperator). Taken for no write, `this.messageCount++` of GetMessageResult#addMessage read as no
  // definition of the count the new pop checks of rocketmq_9048 decide by, which then read as always 0, and the new
  // `numRead++` of read() of netty_14480 as no write of the count checkMaxBytesRead checks. A step a member keeps as it
  // was stores what it stored (see BehaviorChanges#keepsStep)
  @Nullable
  private static LocationInfo assignmentOf(LeafExpression variable, AbstractCodeFragment fragment) {
    LocationInfo location = variable.getLocationInfo();
    for (LeafExpression assignment : fragment.getAssignments()) {
      LocationInfo assigned = assignment.getLocationInfo();
      if (assigned.getStartOffset() == location.getStartOffset() && location.getEndOffset() < assigned.getEndOffset()) {
        return assigned;
      }
    }
    List<LeafExpression> steps = new ArrayList<>(fragment.getPostfixExpressions());
    steps.addAll(fragment.getPrefixExpressions());
    for (LeafExpression step : steps) {
      if (DataFlow.steps(step, variable)) {
        return step.getLocationInfo();
      }
    }
    return null;
  }

  /** The kinds of calls, told apart the way {@link ReceiverTypeResolver} binds them. */
  private enum CallKind {
    /** A call of a method, by its name. */
    METHOD,
    /** A creation of an object or a creation reference, by the class it creates. */
    CREATION,
    /** A call of a constructor of the same class or of the superclass, which RM records with no class. */
    CONSTRUCTOR_INVOCATION
  }

  /**
   * What a call may bind by, which it is indexed by among the sites of a model (see Sites): its kind, with the name of
   * the method or of the class created (by RM's non-qualified class name); none for a constructor invocation.
   */
  private record CallKey(CallKind kind, @Nullable String name) {
    private static final CallKey CONSTRUCTOR_INVOCATION = new CallKey(CallKind.CONSTRUCTOR_INVOCATION, null);

    @Nullable
    static CallKey of(AbstractCall call) {
      if (call instanceof ObjectCreation || call instanceof CreationReference) {
        UMLType created = call instanceof ObjectCreation creation ? (creation.isArray() ? null : creation.getType())
                : ((CreationReference) call).getType();
        return created == null ? null : new CallKey(CallKind.CREATION, ReceiverTypeResolver.nonQualifiedName(created.getClassType()));
      }
      LocationInfo.CodeElementType kind = call.getLocationInfo().getCodeElementType();
      if (kind.equals(LocationInfo.CodeElementType.CONSTRUCTOR_INVOCATION)
              || kind.equals(LocationInfo.CodeElementType.SUPER_CONSTRUCTOR_INVOCATION)) {
        return CONSTRUCTOR_INVOCATION;
      }
      return new CallKey(CallKind.METHOD, call.getName());
    }

    // The keys of the calls that may bind to the operation: a constructor is run by creations of its class and by
    // constructor invocations
    static List<CallKey> of(UMLOperation operation) {
      return operation.isConstructor()
              ? List.of(new CallKey(CallKind.CREATION, operation.getNonQualifiedClassName()), CONSTRUCTOR_INVOCATION)
              : List.of(new CallKey(CallKind.METHOD, operation.getName()));
    }
  }

  /** The calls that may bind to one of the operations, by their keys. */
  private record CallCandidates(Set<CallKey> keys) {

    static CallCandidates of(Collection<UMLOperation> operations) {
      Set<CallKey> keys = new HashSet<>();
      operations.forEach(operation -> keys.addAll(CallKey.of(operation)));
      return new CallCandidates(keys);
    }

    // Whether the call, one of the keys, passes as many arguments as one of the operations of its key may take
    // (see ReceiverTypeResolver#mayTake)
    boolean mayBindTo(AbstractCall call, Set<UMLOperation> operations) {
      CallKey key = CallKey.of(call);
      for (UMLOperation operation : operations) {
        if (CallKey.of(operation).contains(key) && ReceiverTypeResolver.mayTake(call, operation)) {
          return true;
        }
      }
      return false;
    }
  }

  private Index buildIndex(UMLModel umlModel) {
    Index index = new Index(new IdentityHashMap<>(), new IdentityHashMap<>(), new IdentityHashMap<>(), new IdentityHashMap<>(), new IdentityHashMap<>(),
            new IdentityHashMap<>());
    Set<LocationInfo> seenCalls = new HashSet<>();
    Set<LocationInfo> seenVariables = new HashSet<>();
    Set<UMLAbstractClass> seenClasses = Collections.newSetFromMap(new IdentityHashMap<>());
    for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
      List<UMLAbstractClass> classes = new ArrayList<>(List.of(umlClass));
      classes.addAll(umlClass.getAnonymousClassList());
      for (UMLAbstractClass context : classes) {
        if (!seenClasses.add(context)) {
          continue;
        }
        for (FragmentCode code : codeOf(context)) {
          AbstractCodeFragment fragment = code.fragment();
          for (AbstractCall call : code.calls()) {
            if (!seenCalls.add(call.getLocationInfo())) {
              continue;
            }
            boolean passed = !inChange.test(umlModel, call.getLocationInfo()) && passedToChangedCall(call, fragment, umlModel);
            if (!passed && !inChange.test(umlModel, call.getLocationInfo())) {
              continue;
            }
            UMLOperation target = resolver.resolveInvocationTarget(call, context, umlModel);
            if (target != null) {
              (passed ? index.passedReferences() : index.invocations()).computeIfAbsent(target, key -> new ArrayList<>()).add(call);
              callFragments.put(call, fragment);
            }
            // A call of the accessor a record class declares for a component reads the component (see
            // ReceiverTypeResolver#recordAccessorOf)
            UMLAttribute component = target == null && !passed ? resolver.recordAccessorOf(call, context, umlModel) : null;
            if (component != null) {
              index.accessorCalls().computeIfAbsent(component, key -> new ArrayList<>()).add(call);
              callFragments.put(call, fragment);
            }
            // A creation running the canonical constructor a record declares implicitly passes its arguments to the
            // components its header names (see ReceiverTypeResolver#canonicalRecordOf)
            UMLClass record = target == null && !passed ? resolver.canonicalRecordOf(call, context, umlModel) : null;
            if (record != null) {
              index.canonicalCreations().computeIfAbsent(record, key -> new ArrayList<>()).add(call);
              callFragments.put(call, fragment);
            }
          }
          for (LeafExpression variable : code.accessCandidates()) {
            // A name a changed value is assigned to reaches the change through its assignment
            LocationInfo assignment = assignmentOf(variable, fragment);
            if (!seenVariables.add(variable.getLocationInfo()) || !(inChange.test(umlModel, variable.getLocationInfo())
                    || assignment != null && inChange.test(umlModel, assignment))) {
              continue;
            }
            AbstractCodeFragment selector = switchSelectorOf(fragment);
            UMLAttribute target = selector != null && variable.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.SIMPLE_NAME)
                    ? resolver.resolveCaseLabelTarget(variable, selector, context, umlModel)
                    : resolver.resolveAccessTarget(variable, context, umlModel);
            if (target != null) {
              index.accesses().computeIfAbsent(target, key -> new ArrayList<>()).add(variable);
              if (assignment != null) {
                writes.put(variable.getLocationInfo(), assignment);
              }
            }
            VariableDeclaration local = context instanceof UMLAnonymousClass
                    && variable.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.SIMPLE_NAME)
                    ? resolver.resolveLocal(variable, context, umlModel) : null;
            if (local != null) {
              index.anonymousClassAccesses().computeIfAbsent(local, key -> new ArrayList<>()).add(variable);
            }
          }
        }
      }
    }
    return index;
  }

  /** The code of the members of a class (its anonymous classes have their own), with the code of their lambdas. */
  private static List<AbstractCodeFragment> fragmentsOf(UMLAbstractClass umlClass) {
    List<VariableDeclarationContainer> members = new ArrayList<>();
    members.addAll(umlClass.getOperations());
    members.addAll(umlClass.getInitializers());
    members.addAll(umlClass.getAttributes());
    members.addAll(umlClass.getEnumConstants());
    List<AbstractCodeFragment> fragments = new ArrayList<>();
    for (VariableDeclarationContainer member : members) {
      for (VariableDeclarationContainer container : ReceiverTypeResolver.containerAndLambdas(member)) {
        if (container instanceof UMLAttribute attribute) {
          // the code of an attribute is its initializer (its body is the one of a lambda initializing it)
          AbstractExpression initializer = attribute.getVariableDeclaration().getInitializer();
          if (initializer != null) {
            fragments.add(initializer);
          }
          continue;
        }
        if (container.getBody() != null) {
          for (AbstractCodeFragment statement : container.getBody().getCompositeStatement().getAllChildren()) {
            if (statement instanceof CompositeStatementObject composite) {
              fragments.addAll(composite.getExpressions());
            } else {
              fragments.add(statement);
            }
          }
        }
        if (container.getDefaultExpression() != null) {
          fragments.add(container.getDefaultExpression());
        }
      }
    }
    return fragments;
  }

  /** The expression a switch selects on, when the fragment is one of its case labels. */
  private static AbstractCodeFragment switchSelectorOf(AbstractCodeFragment fragment) {
    if (!(fragment instanceof StatementObject statement)
            || !statement.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.SWITCH_CASE)
            || statement.getParent() == null || statement.getParent().getExpressions().isEmpty()) {
      return null;
    }
    return statement.getParent().getExpressions().get(0);
  }


  /**
   * The simple names, qualified names and field accesses of a fragment, leaving out a simple name recorded for the member
   * name ending a qualified name or a field access (which stands for the access).
   */
  private static List<LeafExpression> accessCandidatesOf(AbstractCodeFragment fragment) {
    List<LeafExpression> variables = fragment.getVariables();
    List<LeafExpression> candidates = new ArrayList<>();
    for (LeafExpression variable : variables) {
      LocationInfo location = variable.getLocationInfo();
      LocationInfo.CodeElementType kind = location.getCodeElementType();
      if (kind.equals(LocationInfo.CodeElementType.QUALIFIED_NAME) || kind.equals(LocationInfo.CodeElementType.FIELD_ACCESS)) {
        candidates.add(variable);
      } else if (kind.equals(LocationInfo.CodeElementType.SIMPLE_NAME) && variables.stream().noneMatch(other -> isMemberNameOf(location, other))) {
        candidates.add(variable);
      }
    }
    return candidates;
  }

  private static boolean isMemberNameOf(LocationInfo name, LeafExpression memberAccess) {
    LocationInfo location = memberAccess.getLocationInfo();
    LocationInfo.CodeElementType kind = location.getCodeElementType();
    return (kind.equals(LocationInfo.CodeElementType.QUALIFIED_NAME) || kind.equals(LocationInfo.CodeElementType.FIELD_ACCESS))
            && location.getStartOffset() < name.getStartOffset() && location.getEndOffset() == name.getEndOffset();
  }

  private record Index(Map<UMLOperation, List<AbstractCall>> invocations, Map<UMLAttribute, List<LeafExpression>> accesses,
                       Map<VariableDeclaration, List<LeafExpression>> anonymousClassAccesses,
                       Map<UMLOperation, List<AbstractCall>> passedReferences, Map<UMLAttribute, List<AbstractCall>> accessorCalls,
                       Map<UMLClass, List<AbstractCall>> canonicalCreations) {
  }

  // Whether the call is a reference passed as it is to the innermost call holding it, a call reaching a change: the
  // arguments that call passes reach the referent through the function the reference stands for
  private boolean passedToChangedCall(AbstractCall call, AbstractCodeFragment fragment, UMLModel umlModel) {
    if (!(call instanceof MethodReference || call instanceof CreationReference)) {
      return false;
    }
    LocationInfo location = call.getLocationInfo();
    AbstractCall taking = null;
    for (AbstractCall other : RMCode.callsOf(fragment)) {
      LocationInfo otherLocation = other.getLocationInfo();
      if (other != call && otherLocation.subsumes(location) && !otherLocation.equals(location)
              && (taking == null || taking.getLocationInfo().subsumes(otherLocation))) {
        taking = other;
      }
    }
    String text = call.getString();
    return taking != null && taking.arguments().stream().anyMatch(argument -> argument.equals(text))
            && inChange.test(umlModel, taking.getLocationInfo());
  }
}
