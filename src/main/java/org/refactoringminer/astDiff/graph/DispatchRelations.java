package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import javax.annotation.Nullable;

/**
 * The implementations a changed call runs: a call binding to a method with no body runs the implementations of the
 * classes reaching its receiver, and a value passed to a method runs what that method calls on it.
 */
final class DispatchRelations {
  private final UMLModelDiff modelDiff;
  private final RMIndex rmIndex;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final TestSupport testSupport;
  private final PointsTo pointsTo;
  private final ChangeLocator locator;
  private final EditSemantics edits;
  private final UsedNodes usedNodeRelations;
  private final TestDependencies testDependencies;

  DispatchRelations(NetworkContext shared) {
    this.modelDiff = shared.modelDiff();
    this.rmIndex = shared.rmIndex();
    this.receiverTypeResolver = shared.receiverTypeResolver();
    this.testSupport = shared.testSupport();
    this.pointsTo = shared.pointsTo();
    this.locator = shared.locator();
    this.edits = shared.edits();
    this.usedNodeRelations = shared.usedNodeRelations();
    this.testDependencies = shared.testDependencies();
  }

  // A call of the changes binding to a method with no body (an interface or an abstract method, or a method of a library
  // interface) shows no code it runs; the code it runs is the implementation each class reaching its receiver runs (see
  // classesOf), overriding or inherited, as the final release a derived buffer the changed duplicate returns inherits,
  // or the fake clock a test passes as the supplier of the time. The changes holding the call rely on those
  // implementations, besides the declaration they bind to. A class of test support the change does not touch is none of
  // them: a test double the tests hand the code under test (the array wrappers of MockBigArrays, whose get and set the
  // new sorts of es_109386 read beside the production BigArrays wrappers) is how the tests run it, which test support's
  // name tells (see TestSupport#tellsOfTest), not code the change runs in production
  // TODO: only a call binding to a method without a body is dispatched (here and in
  // TestDependencies#runsPrintedImplementations), so a
  //  concrete or default method the classes reaching the receiver override prints alone (es_111936, es_115624); and a
  //  call with no receiver or on this is skipped (netty_14291)
  void processDispatchDependencies() {
    SrcDst srcDst = SrcDst.DST;
    UMLModel umlModel = modelDiff.getChildModel();
    HashMap<Node, Set<Node>> usesUsedNodes = new HashMap<>();
    List<UMLAbstractClass> classes = new ArrayList<>();
    for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
      classes.add(umlClass);
      classes.addAll(umlClass.getAnonymousClassList());
    }
    for (UMLAbstractClass context : classes) {
      for (UMLOperation operation : context.getOperations()) {
        for (AbstractCall call : operation.getAllOperationInvocations()) {
          LocationInfo location = call.getLocationInfo();
          String receiver = call.getExpression();
          if (!locator.overlapsChange(srcDst, location)) {
            continue;
          }
          pushPassedDispatch(usesUsedNodes, call, context, umlModel);
          if (receiver == null || receiver.equals(context.getLANG().THIS)) {
            continue;
          }
          UMLOperation target = receiverTypeResolver.bindInvocationTarget(call, context, umlModel);
          if (target != null && (target.getBody() != null || target.isStatic() || target.isConstructor())) {
            continue;
          }
          Set<UMLAbstractClass> runtimes = pointsTo.receiverClasses(call, umlModel);
          if (runtimes.isEmpty()) {
            continue;
          }
          List<Node> changes = locator.changesAt(location.getFilePath(), srcDst, location.getStartOffset(), location.getEndOffset());
          Set<Node> calling = new HashSet<>(edits.editingNodes(changes, location, true));
          boolean setsUpTest = testSupport.setsUpTest(call, operation, context, srcDst);
          for (UMLAbstractClass runtime : runtimes) {
            UMLOperation runs = target != null ? receiverTypeResolver.findAttachedDispatchTarget(target, runtime, umlModel)
                    : receiverTypeResolver.findAttachedDispatchTarget(call.getName(), call.arguments().size(), runtime, umlModel);
            UMLAbstractClass runsClass = runs == null || !setsUpTest ? null : rmIndex.ownerOf(srcDst, runs.getLocationInfo());
            if (runsClass != null && testSupport.isFluentStep(runs, runsClass, umlModel) && !locator.holdsChanges(srcDst, runsClass)) {
              continue;
            }
            if (runs != null && !testSupport.isTestSupport(runs.getLocationInfo().getFilePath())) {
              usedNodeRelations.pushUsedNodes(usesUsedNodes, calling, calling, runs.getLocationInfo(), null, false, srcDst);
            }
          }
        }
      }
    }
    usedNodeRelations.addDefUses(usesUsedNodes);
  }

  // A call of the changes passing a value to a method relies on what that method runs on it (argument -> parameter
  // forward, stage 3 of the TODO on data and control flow): the calls the method makes on its parameter bound to a method
  // with no body run the implementations of the classes of the value passed (see PointsTo#classesOf), as a test passing the fake
  // clock it creates to the driver, which reads the time from it. A method passing its parameter on as it is hands the
  // value to the method it calls, which runs what it runs on it in turn; and a method taking values as the elements of an
  // array, as a variable arity parameter does, runs on each element what it runs on the variable of a for-each over the
  // array. What an owner releases is what its close runs on the values it passes Releasables.close(centroids, counts,
  // aggregatedCounts, tree) (es_113613): the variable arity close passes the array on to IOUtils.close(Closeable...),
  // which closes each element, so the close of AVLGroupTree runs the close of the IntAVLTree it owns, which a reviewer
  // judges by what it releases; followed only into the method called, it read as code no one calls and the close of the
  // owner as releasing nothing of the change. Each argument runs what the methods do with its own value: the element of
  // a variable arity call is the value it passes. Test support reads by its name (see TestSupport#tellsOfTest): what an
  // assertion runs on the value a test hands it (assertAcked executing a request builder, es_120097) is how it asserts,
  // and the code of a value test support builds for the test (the listener assertNoFailureListener wraps, es_103817) is
  // how it builds it, neither of which tells anything of the change; nor does the code of a test double a value may be
  // (the array wrappers MockBigArrays hands the tests, whose close the close of a new sort would read, es_109386)
  // Following a value into the methods it is passed to binds their calls, which reads the files declaring what they call:
  // about 470 unchanged files over the cases of the two oracles when it was added (2026-11-22), fetched once into the cache
  // of the tests and, for a run without a cache, from GitHub on every run
  // TODO: its relevance is not judged: every call a callee makes on the value is read, whatever guards it and whether
  //  or not it bears on what the change alters (es_120617, es_115624, netty_14076); and the dependency binds no use at
  //  the argument passing the value (see UseSites#bindUses: es_123290)
  private void pushPassedDispatch(HashMap<Node, Set<Node>> usesUsedNodes, AbstractCall call, UMLAbstractClass context, UMLModel umlModel) {
    SrcDst srcDst = SrcDst.DST;
    LocationInfo location = call.getLocationInfo();
    UMLOperation callee = call.arguments().isEmpty() ? null : receiverTypeResolver.bindInvocationTarget(call, context, umlModel);
    UMLAbstractClass calleeClass = callee == null || callee.getBody() == null ? null : rmIndex.ownerOf(srcDst, callee.getLocationInfo());
    AbstractStatement statement = calleeClass == null ? null : rmIndex.statementHolding(srcDst, location);
    if (statement == null) {
      return;
    }
    Set<Node> calling = null;
    for (int i = 0; i < call.arguments().size(); i++) {
      VariableDeclaration parameter = parameterTaking(callee, i);
      if (parameter == null) {
        continue;
      }
      List<CallOnValue> callsOnValue = new ArrayList<>();
      collectCallsOnPassed(callee, calleeClass, parameter.getVariableName(), parameter.isVarargsParameter(), umlModel,
              new HashSet<>(), callsOnValue);
      if (callsOnValue.isEmpty() || testDependencies.builtByTestSupport(call.arguments().get(i), statement, context, umlModel)) {
        continue;
      }
      PointsTo.Value argument = pointsTo.argumentValue(call, statement, i, context);
      Set<UMLAbstractClass> runtimes = argument == null ? Set.of() : pointsTo.classesOf(argument, umlModel);
      for (CallOnValue inner : runtimes.isEmpty() ? List.<CallOnValue>of() : callsOnValue) {
        UMLOperation bound = receiverTypeResolver.bindInvocationTarget(inner.call(), inner.context(), umlModel);
        if (bound != null && (bound.getBody() != null || bound.isStatic())) {
          continue;
        }
        for (UMLAbstractClass runtime : runtimes) {
          UMLOperation runs = bound != null ? receiverTypeResolver.findAttachedDispatchTarget(bound, runtime, umlModel)
                  : receiverTypeResolver.findAttachedDispatchTarget(inner.call().getName(), inner.call().arguments().size(), runtime, umlModel);
          if (runs == null || testSupport.isTestSupport(runs.getLocationInfo().getFilePath())) {
            continue;
          }
          if (calling == null) {
            List<Node> changes = locator.changesAt(location.getFilePath(), srcDst, location.getStartOffset(), location.getEndOffset());
            calling = new HashSet<>(edits.editingNodes(changes, location, true));
          }
          usedNodeRelations.pushUsedNodes(usesUsedNodes, calling, calling, runs.getLocationInfo(), null, false, srcDst);
        }
      }
    }
  }

  // A call the method makes on a value passed to it, with the class of that method, which binds the call
  private record CallOnValue(AbstractCall call, UMLAbstractClass context) {
  }

  // The parameter the argument at the index binds: a variable arity parameter takes every argument from its own on
  @Nullable
  private static VariableDeclaration parameterTaking(UMLOperation operation, int index) {
    List<VariableDeclaration> parameters = operation.getParameterDeclarationList();
    if (parameters.isEmpty()) {
      return null;
    }
    VariableDeclaration parameter = parameters.get(Math.min(index, parameters.size() - 1));
    return index < parameters.size() || parameter.isVarargsParameter() ? parameter : null;
  }

  // The calls the method makes on the value its variable holds, or on each element of it when the variable holds an array
  // of the values (inElements): directly, through the variable of a for-each over the array, and through the methods of
  // the model it passes the variable on to as it is, the parameter taking it holding the value, or the array of them when
  // it holds the array or takes a variable number of values
  private void collectCallsOnPassed(UMLOperation method, UMLAbstractClass methodClass, String variable, boolean inElements,
                                    UMLModel umlModel, Set<List<Object>> visited, List<CallOnValue> calls) {
    if (method.getBody() == null || testSupport.isTestSupport(method.getLocationInfo().getFilePath())
            || !visited.add(List.of(method, variable, inElements))) {
      return;
    }
    for (AbstractCall inner : method.getAllOperationInvocations()) {
      String receiver = inner.getExpression();
      if (!inElements && receiver != null && receiver.equals(variable)) {
        calls.add(new CallOnValue(inner, methodClass));
      }
      for (int j = 0; j < inner.arguments().size(); j++) {
        if (!inner.arguments().get(j).equals(variable)) {
          continue;
        }
        UMLOperation next = receiverTypeResolver.bindInvocationTarget(inner, methodClass, umlModel);
        UMLAbstractClass nextClass = next == null || next.getBody() == null ? null : receiverTypeResolver.declaringClassOf(next, umlModel);
        VariableDeclaration parameter = nextClass == null ? null : parameterTaking(next, j);
        if (parameter != null) {
          collectCallsOnPassed(next, nextClass, parameter.getVariableName(), inElements || parameter.isVarargsParameter(), umlModel,
                  visited, calls);
        }
      }
    }
    if (inElements) {
      for (CompositeStatementObject composite : method.getBody().getCompositeStatement().getInnerNodes()) {
        if (composite.getLocationInfo().getCodeElementType() != LocationInfo.CodeElementType.ENHANCED_FOR_STATEMENT
                || composite.getVariableDeclarations().isEmpty()) {
          continue;
        }
        VariableDeclaration element = composite.getVariableDeclarations().get(0);
        LocationInfo declared = element.getLocationInfo();
        AbstractExpression iterable = composite.getExpressions().stream().filter(expression -> expression.getLocationInfo().getEndOffset() <= declared.getStartOffset()
                || declared.getEndOffset() <= expression.getLocationInfo().getStartOffset()).reduce((first, second) -> second).orElse(null);
        if (iterable != null && iterable.getString().equals(variable)) {
          collectCallsOnPassed(method, methodClass, element.getVariableName(), false, umlModel, visited, calls);
        }
      }
    }
  }
}
