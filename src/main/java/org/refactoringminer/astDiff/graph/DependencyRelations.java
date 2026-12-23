package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import javax.annotation.Nullable;

/**
 * The unchanged declarations the changes use (the dependencies, backward extensions): the fields, the operations, the
 * record headers, the locals and the definitions reaching what a change reads anew.
 */
  // TODO: noisy dependencies. Every declaration a change uses becomes a dependency printed whole, so the useful ones
  //  (e.g. the callee whose contract the change relies on) are buried among others which tell a reviewer nothing:
  //  - Fluent APIs: builder steps used by production code are dependencies (isFluentStep leaves them out of test code
  //    only, and TestDependencies#bordersFluentChain the ends of a chain within one statement: es_119134), and so are
  //    the ends of a chain kept in a local across statements (es_118370), steps returning a self type through a cast
  //    (netty_14031), and steps declared without a body called on a receiver whose class is not known, so no
  //    implementation stands for them (see TestDependencies#runsPrintedImplementations; spring_32034). Idea: print the
  //    overloads of one name once
  //  - Multi-paragraph javadoc (es_104911). Idea: keep the first javadoc sentence, unless the change touches it
  //  - Pure delegates: delegatedTo follows a delegate within its class only, and only for test support and the values a
  //    new condition compares, so a dependency delegating to a method of its class prints the delegate, not the method
  //    doing the work (rocketmq_8024, netty_14076, netty_14187)
  //  - Dependencies telling nothing beyond their names (constants, constructors, accessors, stream primitives, library
  //    and framework methods) take chapters over the budget (es_107224, es_109386, es_111779, es_115624, es_123926,
  //    graal_10135, rocketmq_8231)
  //  - Dependencies of deleted code only: a declaration the change leaves without users is not marked as such, and the
  //    callees deleted code shared with live code print whole (netty_14031, es_106682, es_117133)
  //  - Contracts of new overrides (OverrideRelations#processOverrides) telling nothing to judge the override against: a
  //    doc restating the declaration (Writeable#writeTo, the short Node#info, intermediateBlockCount,
  //    getWriteableName), a default that only delegates to another object, a base body an override returns unchanged, a
  //    test hook whose one-line implementation is all it does, and contracts of generated classes (es_106531,
  //    es_107947, es_107987, es_109386, es_116964, es_123926)
final class DependencyRelations {
  private final UMLModelDiff modelDiff;
  private final RMIndex rmIndex;
  private final StatementFlow statementFlow;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final MemberUsageFinder memberUsageFinder;
  private final TestSupport testSupport;
  private final ValueRelays valueRelays;
  private final CodeTrees codeTrees;
  private final ChangeLocator locator;
  private final EditSemantics edits;
  private final UseSites useSites;
  private final UsedNodes usedNodeRelations;
  private final TestDependencies testDependencies;

  DependencyRelations(NetworkContext shared) {
    this.modelDiff = shared.modelDiff();
    this.rmIndex = shared.rmIndex();
    this.statementFlow = shared.statementFlow();
    this.receiverTypeResolver = shared.receiverTypeResolver();
    this.memberUsageFinder = shared.memberUsageFinder();
    this.testSupport = shared.testSupport();
    this.valueRelays = shared.valueRelays();
    this.codeTrees = shared.codeTrees();
    this.locator = shared.locator();
    this.edits = shared.edits();
    this.useSites = shared.useSites();
    this.usedNodeRelations = shared.usedNodeRelations();
    this.testDependencies = shared.testDependencies();
  }

  // The constants of its class a constant is computed from, and those they are computed from in turn: what an unchanged
  // constant holds is told by them, as `HISTO_MAX_BUCKET_MASK = HISTO_BUCKET_COUNT - 1` of netty_14291, whose mask the
  // change moves in sizeBucket: read without HISTO_BUCKET_COUNT, the mask is a name, and a reviewer cannot tell which bits
  // the moved mask keeps. Only a value the language computes from its operands by operators: a constant holding what a
  // call or a creation gives holds the object that call makes, which its arguments configure as the arguments of any call
  // do, read by their names (`TYPE = new ActionType<>(NAME)`, a setting whose default is another setting the test sets
  // anyway in es_106531, `jsonXContent = provider.XContent()` of es_107224, whose provider tells nothing of the value). A
  // constant of another class is another declaration with its own name (a version, a unit of a library), which the
  // constant names as a use does
  private static List<UMLAttribute> constantOperands(UMLAttribute constant, UMLAbstractClass declaring) {
    List<UMLAttribute> operands = new ArrayList<>();
    Deque<UMLAttribute> pending = new ArrayDeque<>(List.of(constant));
    while (!pending.isEmpty()) {
      UMLAttribute next = pending.poll();
      VariableDeclaration declaration = next.getVariableDeclaration();
      AbstractExpression initializer = declaration == null || !next.isStatic() || !next.isFinal() ? null : declaration.getInitializer();
      if (initializer == null || !initializer.getMethodInvocations().isEmpty() || !initializer.getCreations().isEmpty()) {
        continue;
      }
      for (LeafExpression variable : initializer.getVariables()) {
        // a constant named through its class (Declaring.CONSTANT) or by itself
        String name = variable.getString();
        String receiver = LanguageKnowledge.receiverOf(name, declaring.getLANG());
        String simple = declaring.getNonQualifiedName().equals(receiver) ? LanguageKnowledge.trailingIdentifier(name, declaring.getLANG()) : name;
        for (UMLAttribute attribute : declaring.getAttributes()) {
          if (attribute.getName().equals(simple) && attribute != constant && !operands.contains(attribute)
                  && attribute.isStatic() && attribute.isFinal()) {
            operands.add(attribute);
            pending.add(attribute);
          }
        }
      }
    }
    return operands;
  }

  void processExtensions(SrcDst srcDst) {
    HashMap<Node, Set<Node>> usesUsedNodes = new HashMap<>();

    UMLModel umlModel = srcDst.model(modelDiff);
    // Binding what the definitions of the locals use attaches files to the model (see pushDefiningNodes)
    for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
      // An enum constant is a field of its enum, as a case label naming it shows
      List<UMLAttribute> fieldDeclarations = new ArrayList<>(umlClass.getAttributes());
      fieldDeclarations.addAll(umlClass.getEnumConstants());
      for (UMLAttribute fieldDeclaration : fieldDeclarations) {
        LocationInfo declarationLocation = fieldDeclaration.getLocationInfo();
        Set<Node> accessNodes = useSites.getAccessNodes(fieldDeclaration, srcDst, false);
        // Code of the revision before reading an unchanged field, as a constant or a logger, is code the change takes
        // away: what it read tells nothing of the revision after, while the field it wrote held a state other code read
        // A constant of production code holding what a call or a creation makes (a charset of `Charset.forName`) which test
        // code only passes on to build its input reads by its name, as the calls building it do (see
        // TestDependencies#buildsInput); one whose value the language computes (a bound, a size) is the value the test
        // exercises
        boolean madeByCall = !LanguageKnowledge.isTest(declarationLocation.getFilePath()) && !locator.holdsChanges(srcDst, umlClass)
                && holdsMade(fieldDeclaration);
        Set<Node> builtAccessNodes = new HashSet<>();
        Set<Node> editingAccessNodes = srcDst.equals(SrcDst.SRC) ? useSites.getWritingAccessNodes(fieldDeclaration)
                : useSites.getAccessNodes(fieldDeclaration, srcDst, true, testSupport.isTestSupport(declarationLocation.getFilePath())
                        ? access -> testSupport.tellsOfTest(access.getLocationInfo(), null, null, srcDst) : access -> true,
                madeByCall ? access -> testDependencies.buildsInput(access.getLocationInfo(), access.getString(), srcDst) : access -> false,
                builtAccessNodes);
        // A call of the accessor of a record component reads the component, as a name reading a field does: the fix of
        // es_115312 unwraps a filtered input by `((FilteredGroupingAggregatorFunction) input).next()`, and only the
        // record tells that next is the GroupingAggregatorFunction it wraps. Code of the revision before reading it tells
        // nothing of the revision after, as for a field. The accessor returns the component by the language, so the call
        // relies on what the record declares of it, its type, which a type variable of the record leaves to the use (`V1
        // v1` of the Tuple es_109386 calls v1() on tells nothing the call does not)
        if (fieldDeclaration instanceof UMLRecordComponent && !typedByTypeVariable(fieldDeclaration, umlClass)) {
          for (AbstractCall call : memberUsageFinder.findAccessorCalls(fieldDeclaration, umlModel)) {
            LocationInfo callLocation = call.getLocationInfo();
            List<Node> reached = locator.findReachedChanges(callLocation.getFilePath(), srcDst, callLocation.getStartOffset(), callLocation.getEndOffset());
            List<Node> reading = edits.editingNodes(reached, callLocation, false, BoundMembers.memberKey(fieldDeclaration));
            List<Node> editing = srcDst.equals(SrcDst.SRC) ? List.of() : edits.editingNodes(reached, callLocation, true, BoundMembers.memberKey(fieldDeclaration));
            UseSites.bindUses(reading, declarationLocation, srcDst, callLocation);
            accessNodes = new HashSet<>(accessNodes);
            accessNodes.addAll(reading);
            editingAccessNodes = new HashSet<>(editingAccessNodes);
            editingAccessNodes.addAll(editing);
          }
        }
        // A field is declared by its field declaration, which holds its type (see RMCode#fieldDeclaration); a record
        // component by the header of its record (see UsedNodes#pushRecordHeaderUsedNodes)
        if (fieldDeclaration instanceof UMLRecordComponent) {
          usedNodeRelations.pushRecordHeaderUsedNodes(usesUsedNodes, accessNodes, editingAccessNodes, umlClass, List.of(fieldDeclaration), srcDst);
        } else {
          Tree declared = usedNodeRelations.pushUsedNodes(usesUsedNodes, accessNodes, editingAccessNodes,
                  RMCode.fieldDeclaration(fieldDeclaration), null, false, srcDst);
          if (declared != null && !builtAccessNodes.isEmpty()) {
            testDependencies.addBuiltInput(declared, builtAccessNodes);
          }
          for (UMLAttribute operand : locator.memberChanges(srcDst, declarationLocation).isEmpty()
                  ? constantOperands(fieldDeclaration, umlClass) : List.<UMLAttribute>of()) {
            usedNodeRelations.pushUsedNodes(usesUsedNodes, accessNodes, editingAccessNodes, RMCode.fieldDeclaration(operand), null, false, srcDst);
          }
        }
      }

      // A creation running the canonical constructor a record declares implicitly passes each argument to the component
      // the header names at its position: `new Item(apiKeyIterator.next(), profileUidIterator.next())` of es_106531 pairs
      // each key with its owner's uid only because the header of Item declares ownerProfileUid second, and
      // `new ColumnLoadOperator.Factory(values, positionsChannel)` of es_107987 hands the channel of the positions to the
      // component the operator reads them from. The creation names no declaration RM gives (the constructor is implicit,
      // JLS 8.10.4), so without the header a reviewer, a small model above all, takes on trust what each argument
      // becomes. It reads the header, as code reading a component does; a record declaring the constructor binds the
      // creation to it, as any class does. Code of the revision before creating it tells nothing of the revision after.
      // A header whose components are all typed by type variables of the record (`Tuple<V1, V2>(V1 v1, V2 v2)` of
      // es_106531) tells nothing the arguments do not, as for its accessors (see typedByTypeVariable), and a record of no
      // component takes no argument to tell of
      List<UMLAttribute> components = umlClass.getAttributes().stream().filter(attribute -> attribute instanceof UMLRecordComponent).toList();
      if (umlClass.isRecord() && components.stream().anyMatch(component -> !typedByTypeVariable(component, umlClass))) {
        Set<Node> creatingNodes = new HashSet<>();
        Set<Node> editingCreatingNodes = new HashSet<>();
        BoundMembers.MemberKey member = BoundMembers.canonicalConstructor(umlClass);
        for (AbstractCall creation : memberUsageFinder.findCanonicalCreations(umlClass, umlModel)) {
          LocationInfo creationLocation = creation.getLocationInfo();
          List<Node> reached = locator.findReachedChanges(creationLocation.getFilePath(), srcDst, creationLocation.getStartOffset(),
                  creationLocation.getEndOffset());
          creatingNodes.addAll(reached);
          List<Node> editing = srcDst.equals(SrcDst.SRC) ? List.of() : edits.editingNodes(reached, creationLocation, true, member);
          UseSites.bindUses(editing, umlClass.getLocationInfo(), srcDst, creationLocation);
          editingCreatingNodes.addAll(editing);
        }
        usedNodeRelations.pushRecordHeaderUsedNodes(usesUsedNodes, creatingNodes, editingCreatingNodes, umlClass, components, srcDst);
      }

      for (UMLOperation operation : umlClass.getOperations()) {
        LocationInfo operationLocation = operation.getLocationInfo();
        Set<Node> invocationNodes = useSites.getInvocationNodes(operation, srcDst, false);
        // The return type of test support is looked into only for a call keeping its result, as resolving it may read the
        // repository's file names. Test support only filling in defaults for another of its methods (a pure delegate, see
        // delegatedTo) gives the test what that method gives: the call shows what the test passes, and the delegate's body
        // only the defaults it adds (a null filter), which tell a reviewer nothing of the object the test keeps
        boolean ofTestSupport = testSupport.isTestSupport(operationLocation.getFilePath());
        // Production code of a class the change leaves as it is which test code only calls to build its input reads by
        // its name, unless it reaches the changes (see TestDependencies#buildsInput and
        // TestDependencies#pruneBuiltInputs); so does production code giving a random source, as random test support
        // does (see TestSupport#givesRandomSource). A call of a method without a body runs the implementation of the
        // receiver's class, which may be the changed code the test exercises (the derived buffers of netty_14076 whose
        // release testRelease checks are made by the changed slice and duplicate)
        boolean ofProduction = !LanguageKnowledge.isTest(operationLocation.getFilePath());
        boolean builds = ofProduction && operation.getBody() != null && !locator.holdsChanges(srcDst, umlClass);
        Set<Node> builtInvocationNodes = new HashSet<>();
        Set<Node> editingInvocationNodes = useSites.getInvocationNodes(operation, srcDst, true, ofTestSupport
                ? call -> testSupport.tellsOfTest(call.getLocationInfo(), call, operation, srcDst)
                || statementFlow.keptInLocal(srcDst, call.getLocationInfo().getFilePath(), call.getLocationInfo()) && testSupport.givesCodeUnderTest(operation, umlClass)
                && delegatedTo(operation, srcDst, umlModel) == null
                : call -> (testSupport.tellsOfTest(call.getLocationInfo(), call, operation, srcDst) || !testSupport.isFluentStep(operation, umlClass, umlModel)
                && !testDependencies.bordersFluentChain(call, memberUsageFinder.fragmentOf(call), srcDst, umlModel)
                && !(ofProduction && LanguageKnowledge.isTest(call.getLocationInfo().getFilePath()) && testSupport.givesRandomSource(operation, umlClass, umlModel)))
                && !(srcDst.equals(SrcDst.DST) && testDependencies.runsPrintedImplementations(call, operation, umlModel)),
                builds ? call -> testDependencies.buildsInput(call.getLocationInfo(), call.getString(), srcDst) : call -> false, builtInvocationNodes);
        Tree declared = usedNodeRelations.pushUsedNodes(usesUsedNodes, invocationNodes, editingInvocationNodes, operationLocation, null, false, srcDst);
        if (declared != null && !builtInvocationNodes.isEmpty()) {
          testDependencies.addBuiltInput(declared, builtInvocationNodes);
        }

        pushLocalUsedNodes(usesUsedNodes, operation, umlModel, srcDst);
      }

      for (UMLInitializer initializer : umlClass.getInitializers()) {
        pushLocalUsedNodes(usesUsedNodes, initializer, umlModel, srcDst);
      }

      // The locals of the methods of anonymous classes, which the variables of the members declaring them leave out
      for (UMLAnonymousClass anonymousClass : umlClass.getAnonymousClassList()) {
        for (UMLOperation operation : anonymousClass.getOperations()) {
          pushLocalUsedNodes(usesUsedNodes, operation, umlModel, srcDst);
        }
      }
    }

    usedNodeRelations.addDefUses(usesUsedNodes);
  }

  // A local is used by the statements RM finds in its scope, and by the code of anonymous classes that refers to it
  // deeper than the anonymous classes those statements create. An implicitly typed lambda parameter is a bare name,
  // which tells nothing of what it holds
  private void pushLocalUsedNodes(HashMap<Node, Set<Node>> usesUsedNodes, VariableDeclarationContainer container,
                                  UMLModel umlModel, SrcDst srcDst) {
    for (VariableDeclaration local : container.getAllVariableDeclarations()) {
      LocationInfo declarationLocation = local.getLocationInfo();
      Set<AbstractCodeFragment> fragments = local.getScope().getStatementsInScopeUsingVariable();
      Set<Node> accessNodes = useSites.findAccessNodes(local.getVariableName(), fragments, srcDst, false, local.getLocationInfo());
      Set<Node> editingAccessNodes = useSites.findAccessNodes(local.getVariableName(), fragments, srcDst, true, local.getLocationInfo());
      for (LeafExpression access : memberUsageFinder.findAnonymousClassAccesses(local, umlModel)) {
        LocationInfo accessLocation = access.getLocationInfo();
        List<Node> overlappingNodes = locator.changesAt(accessLocation.getFilePath(), srcDst, accessLocation.getStartOffset(), accessLocation.getEndOffset());
        accessNodes.addAll(overlappingNodes);
        editingAccessNodes.addAll(edits.editingNodes(overlappingNodes, accessLocation, true));
      }
      String path = declarationLocation.getFilePath();
      usedNodeRelations.pushUsedNodes(usesUsedNodes, accessNodes, editingAccessNodes, declarationLocation,
              tree -> rmIndex.declaringTree(srcDst, path, tree),
              rmIndex.isLambdaParameter(srcDst, path, local) && !local.hasDeclaredType(), srcDst);
      pushDefiningNodes(usesUsedNodes, local, fragments, umlModel, srcDst);
    }
  }

  // A change of the new revision reading a local anew relies on the value it reads, which the definitions reaching it
  // give (see StatementFlow#definitionsReaching): the member a definition takes the value from is used by the change too,
  // the method whose result it is and the field or the local it calls that method on, as the semaphore a lock tries.
  // A change only restating the local (an extracted or inlined variable) reads nothing anew; what the method or its
  // arguments use in turn is not followed (stage 3)
  private void pushDefiningNodes(HashMap<Node, Set<Node>> usesUsedNodes, VariableDeclaration local, Set<AbstractCodeFragment> fragments,
                                 UMLModel umlModel, SrcDst srcDst) {
    if (srcDst.equals(SrcDst.SRC)) {
      return;
    }
    // The reads by each statement: its own, or those of an expression lambda it holds, which RM gives as code of its own
    Map<AbstractStatement, List<LocationInfo>> readsByReader = new IdentityHashMap<>();
    List<AbstractStatement> readers = new ArrayList<>();
    Set<LocationInfo> seenReads = new HashSet<>();
    for (AbstractCodeFragment fragment : fragments) {
      AbstractStatement holder = fragment instanceof AbstractStatement statement ? statement
              : rmIndex.statementHolding(srcDst, fragment.getLocationInfo());
      if (holder == null) {
        continue;
      }
      for (LocationInfo read : DataFlow.readsAt(fragment, local)) {
        if (seenReads.add(read)) {
          readsByReader.computeIfAbsent(holder, key -> {
            readers.add(key);
            return new ArrayList<>();
          }).add(read);
        }
      }
    }
    for (AbstractStatement reader : readers) {
      // A statement the other revision holds as it is, moved or in place, reads nothing anew
      Tree readerTree = codeTrees.declarationTree(srcDst, reader.getLocationInfo());
      Set<Node> reading = new HashSet<>();
      // A value of test support a condition reads decides which code of the test runs (see TestSupport#tellsOfTest)
      boolean readInCondition = false;
      for (LocationInfo read : readsByReader.get(reader)) {
        List<Node> readingChanges = edits.readingAnew(srcDst, read, readerTree);
        reading.addAll(readingChanges);
        readInCondition |= !readingChanges.isEmpty() && statementFlow.isInCondition(srcDst, read.getFilePath(), read);
      }
      if (reading.isEmpty()) {
        continue;
      }
      for (AbstractStatement definition : statementFlow.definitionsReaching(srcDst, reader, local)) {
        UMLAbstractClass context = rmIndex.ownerOf(srcDst, definition.getLocationInfo());
        if (context == null) {
          continue;
        }
        int[] value = RMCode.valueOf(definition, local);
        if (value == null) {
          continue;
        }
        List<LocationInfo> used = new ArrayList<>();
        // The methods of test support giving the test an object of the code under test, which the local keeps
        Set<LocationInfo> givingCodeUnderTest = new HashSet<>();
        // Fluent steps giving the value of test code (see TestSupport#isFluentStep)
        Set<LocationInfo> fluentSteps = new HashSet<>();
        LocationInfo readerLocation = reader.getLocationInfo();
        boolean takesCode = false;
        // Whether every call giving the value draws it at random (see TestSupport#drawsAtRandom)
        boolean drawnAtRandom = true;
        for (int[] branch : RMCode.valueBranches(definition, value)) {
          // The call whose result the value is: the outermost one ending where the value does
          AbstractCall producing = null;
          for (AbstractCall call : definition.getMethodInvocations()) {
            LocationInfo location = call.getLocationInfo();
            if (location.getEndOffset() == branch[1] && branch[0] <= location.getStartOffset()
                    && (producing == null || location.getStartOffset() < producing.getLocationInfo().getStartOffset())) {
              producing = call;
            }
          }
          if (producing == null) {
            continue;
          }
          UMLOperation target = receiverTypeResolver.resolveInvocationTarget(producing, context, umlModel);
          takesCode |= testSupport.runsTestCode(srcDst, readerLocation.getFilePath(), producing, target);
          drawnAtRandom &= target != null && testSupport.drawsAtRandom(target, srcDst, umlModel);
          // A new condition comparing the value with constants relies on the returns giving those constants, which a pure
          // delegate takes from the method it delegates to (see delegatedTo); the delegate itself is a dependency of the
          // call already
          UMLOperation delegated = target == null || !readInCondition ? null : delegatedTo(target, srcDst, umlModel);
          if (delegated != null && valueRelays.returnsConstantOf(delegated, reader, context, srcDst, umlModel)) {
            used.add(delegated.getLocationInfo());
          }
          if (target != null) {
            used.add(target.getLocationInfo());
            UMLAbstractClass declaring = LanguageKnowledge.isTest(readerLocation.getFilePath())
                    ? rmIndex.ownerOf(srcDst, target.getLocationInfo()) : null;
            if (declaring != null && testSupport.isTestSupport(target.getLocationInfo().getFilePath()) && testSupport.givesCodeUnderTest(target, declaring)) {
              givingCodeUnderTest.add(target.getLocationInfo());
            }
            if (declaring != null && (testSupport.isFluentStep(target, declaring, umlModel)
                    || testDependencies.bordersFluentChain(producing, definition, srcDst, umlModel))) {
              fluentSteps.add(target.getLocationInfo());
            }
          }
          // The field the method is called on, by the name the call starts with
          for (LeafExpression variable : definition.getVariables()) {
            LocationInfo location = variable.getLocationInfo();
            if (location.getStartOffset() == producing.getLocationInfo().getStartOffset() && producing.getExpression() != null
                    && producing.getExpression().equals(variable.getString())) {
              UMLAttribute field = receiverTypeResolver.resolveAccessTarget(variable, context, umlModel);
              // A field is declared by its field declaration, which holds its type (see RMCode#fieldDeclaration)
              if (field != null) {
                used.add(RMCode.fieldDeclaration(field));
              }
            }
          }
        }
        // Test support giving a value test code only reads on tells nothing beyond its name (see TestSupport#tellsOfTest), nor does
        // a fluent step building it; nor does one drawing at random a value a condition reads (see TestSupport#drawsAtRandom)
        boolean testCodeOnly = LanguageKnowledge.isTest(readerLocation.getFilePath()) && (!readInCondition || drawnAtRandom)
                && !takesCode;
        used.removeIf(member -> testCodeOnly && (testSupport.isTestSupport(member.getFilePath()) && !givingCodeUnderTest.contains(member)
                || fluentSteps.contains(member)));
        for (LocationInfo member : used) {
          usedNodeRelations.pushUsedNodes(usesUsedNodes, reading, reading, member, null, false, srcDst);
        }
      }
    }
  }

  // Whether the attribute is typed by a type variable the class declares, as a component V1 v1 of a record Tuple<V1, V2>
  private static boolean typedByTypeVariable(UMLAttribute attribute, UMLClass umlClass) {
    UMLType type = attribute.getType();
    return type != null && type.getTypeArguments().isEmpty() && type.getArrayDimension() == 0
            && umlClass.getTypeParameters().stream().anyMatch(parameter -> parameter.getName().equals(type.getClassType()));
  }

  // Whether the field holds what a call or a creation makes: its initializer is one call or creation
  private static boolean holdsMade(UMLAttribute field) {
    AbstractExpression initializer = field.getVariableDeclaration() == null ? null : field.getVariableDeclaration().getInitializer();
    if (initializer == null) {
      return false;
    }
    String made = initializer.getString();
    return initializer.getMethodInvocations().stream().anyMatch(call -> call.getString().equals(made))
            || initializer.getCreations().stream().anyMatch(creation -> creation.getString().equals(made));
  }

  // The method an unchanged pure delegate stands for (return -> call site, stage 3 of the TODO on data and control flow):
  // a method whose body only returns what a method of its class gives, called on the instance with its own parameters
  // as they are and literals, as an overload filling in defaults. What its callers get is what that method returns, so
  // the code they rely on is that method's; the delegate's body tells only the defaults it fills in. Delegates
  // delegating in turn are followed to the method doing the work; none for a method that is no such delegate
  @Nullable
  private UMLOperation delegatedTo(UMLOperation operation, SrcDst srcDst, UMLModel umlModel) {
    UMLOperation current = operation;
    Set<UMLOperation> visited = Collections.newSetFromMap(new IdentityHashMap<>());
    while (visited.add(current) && locator.memberChanges(srcDst, current.getLocationInfo()).isEmpty()) {
      UMLAbstractClass declaring = rmIndex.ownerOf(srcDst, current.getLocationInfo());
      UMLOperation next = declaring == null ? null : valueRelays.delegateOf(current, declaring, umlModel);
      if (next == null) {
        break;
      }
      current = next;
    }
    return current == operation ? null : current;
  }
}
