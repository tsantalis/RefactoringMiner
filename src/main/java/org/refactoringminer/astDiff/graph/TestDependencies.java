package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import javax.annotation.Nullable;
import org.jgrapht.Graph;

/**
 * The declarations test code reads by their names rather than as dependencies: production code a test only builds its
 * input with, unless it reaches the changes, the ends of fluent chains, and declarations whose implementations are
 * printed instead.
 */
final class TestDependencies {
  private final RMIndex rmIndex;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final TestSupport testSupport;
  private final PointsTo pointsTo;
  private final Graph<Node, Edge> graph;
  private final NetworkGraph network;
  private final ChangeLocator locator;

  TestDependencies(RMIndex rmIndex, ReceiverTypeResolver receiverTypeResolver, TestSupport testSupport,
          PointsTo pointsTo, Graph<Node, Edge> graph, NetworkGraph network, ChangeLocator locator) {
    this.rmIndex = rmIndex;
    this.receiverTypeResolver = receiverTypeResolver;
    this.testSupport = testSupport;
    this.pointsTo = pointsTo;
    this.graph = graph;
    this.network = network;
    this.locator = locator;
  }

  void addBuiltInput(Tree declaration, Set<Node> uses) {
    builtInputs.add(new BuiltInput(declaration, uses));
  }

  private record BuiltInput(Tree declaration, Set<Node> uses) {
  }

  // The changes of test code using an unchanged production declaration only to build a value they pass on, with the tree
  // of that declaration, until the bridges tell whether it reaches the changes (see pruneBuiltInputs)
  private final List<BuiltInput> builtInputs = new ArrayList<>();

  // Whether test code only builds a value it passes on with the use (see TestSupport#buildsInput)
  boolean buildsInput(LocationInfo use, String text, SrcDst srcDst) {
    UMLAbstractClass context = rmIndex.ownerOf(srcDst, use);
    return context != null && testSupport.buildsInput(use, text, context, srcDst);
  }

  // A test builds its input with production code of a class the change leaves as it is (Unpooled#copiedBuffer encoding the
  // response line of netty_14187 with CharsetUtil.US_ASCII): the code making the value tells nothing of what the test
  // checks, which the names of the calls and the arguments the test passes show, and printed whole it buried the test
  // and the code it exercises among the encoders of its input (328 of the 862 tokens of the chapter of the two tests at
  // 2000), where a small model reads every printed line as something to check. Such a declaration reads by its name,
  // unless it reaches the changes: a dependency holding a usage of them bridges the test to the changes (see
  // DerivedRelations#processBridges), and the test exercises the changes through it
  void pruneBuiltInputs() {
    for (BuiltInput built : builtInputs) {
      for (Node use : built.uses()) {
        if (!graph.containsVertex(use)) {
          continue;
        }
        for (Edge edge : new ArrayList<>(graph.incomingEdgesOf(use))) {
          Node declaration = graph.getEdgeSource(edge);
          if (!edge.getType().equals(EdgeType.DEF_USE) || !declaration.isExtension() || declaration.getTree() != built.declaration()
                  || graph.incomingEdgesOf(declaration).stream().anyMatch(in -> in.getType().equals(EdgeType.DEF_USE)
                  && !graph.getEdgeSource(in).isExtension())) {
            continue;
          }
          graph.removeEdge(edge);
          if (graph.edgesOf(declaration).stream().allMatch(left -> left.getType().equals(EdgeType.CONTEXT))) {
            network.removeUnrelated(declaration);
          }
        }
      }
    }
  }

  // Whether the call opens or closes a chain of fluent steps (see TestSupport#isFluentStep) of a class the change does not
  // edit: the call whose result the first step is made on (Settings.builder(), the client call creating a request
  // builder), or a call of the class of the steps made on the result of the last one (build()). Test code building its
  // input through such a chain (`Settings.builder().put(...).build()`) reads by the names of all its calls: the steps
  // are left out of its dependencies, so its ends printed whole (a factory returning a new builder, the build turning the
  // builder's map into settings) are the only part of the chain a reviewer meets, as trivial declarations among the ones
  // that tell of the change. A chain on a local (`builder.put(...)` in later statements) is no chain of one fragment and
  // keeps its ends
  boolean bordersFluentChain(AbstractCall call, @Nullable AbstractCodeFragment fragment, SrcDst srcDst, UMLModel umlModel) {
    UMLAbstractClass context = fragment == null ? null : rmIndex.ownerOf(srcDst, call.getLocationInfo());
    if (context == null) {
      return false;
    }
    String text = call.getString();
    for (AbstractCall other : fragment.getMethodInvocations()) {
      boolean opens = text.equals(other.getExpression());
      boolean closes = !call.expressionIsNullOrThis() && other.getString().equals(call.getExpression());
      if (other == call || !opens && !closes) {
        continue;
      }
      UMLOperation step = receiverTypeResolver.bindInvocationTarget(other, context, umlModel);
      UMLAbstractClass stepClass = step == null ? null : rmIndex.ownerOf(srcDst, step.getLocationInfo());
      if (stepClass == null || locator.holdsChanges(srcDst, stepClass) || !testSupport.isFluentStep(step, stepClass, umlModel)) {
        continue;
      }
      UMLOperation target = receiverTypeResolver.bindInvocationTarget(call, context, umlModel);
      UMLAbstractClass targetClass = target == null ? null : rmIndex.ownerOf(srcDst, target.getLocationInfo());
      if (targetClass != null && !locator.holdsChanges(srcDst, targetClass) && (opens || targetClass == stepClass)) {
        return true;
      }
    }
    return false;
  }

  // Whether a call of test code binding to a method with no body (an interface or an abstract method) runs, on every class
  // its receiver may be an instance of, an implementation with a body that is printed as a dependency of the call (see
  // DispatchRelations#processDispatchDependencies). The implementation then stands for the declaration: it repeats its
  // signature and shows the code the test runs, while the declaration adds a doc comment naming what the call does
  // (`Start building an HTTP GET request.` for `get()`), which a reviewer of a test reads from the call itself. Printed
  // too, a chain of steps in a test brings each of them twice (spring_32034: get, mutate, build, defaultRequest, uri
  // and header of the RestClient interfaces next to the implementations they run), and the code that bears on the
  // change is buried among them. Production code keeps the declaration: the contract its doc comment states is what a
  // changed caller relies on
  boolean runsPrintedImplementations(AbstractCall call, UMLOperation operation, UMLModel umlModel) {
    LocationInfo location = call.getLocationInfo();
    if (!LanguageKnowledge.isTest(location.getFilePath()) || operation.getBody() != null || operation.isStatic()
            || operation.isConstructor()) {
      return false;
    }
    UMLAbstractClass context = rmIndex.ownerOf(SrcDst.DST, location);
    String receiver = call.getExpression();
    if (context == null || receiver == null || receiver.equals(context.getLANG().THIS)) {
      return false;
    }
    Set<UMLAbstractClass> runtimes = pointsTo.receiverClasses(call, umlModel);
    if (runtimes.isEmpty()) {
      return false;
    }
    for (UMLAbstractClass runtime : runtimes) {
      UMLOperation runs = receiverTypeResolver.findAttachedDispatchTarget(operation, runtime, umlModel);
      UMLAbstractClass runsClass = runs == null || runs.getBody() == null ? null : rmIndex.ownerOf(SrcDst.DST, runs.getLocationInfo());
      // A fluent step of a class the change does not edit is left out when it sets up the test (see TestSupport#setsUpTest)
      if (runsClass == null || testSupport.isFluentStep(runs, runsClass, umlModel) && !locator.holdsChanges(SrcDst.DST, runsClass)) {
        return false;
      }
    }
    return true;
  }

  // Whether the argument is the value a call of test support gives
  boolean builtByTestSupport(String argument, AbstractStatement statement, UMLAbstractClass context, UMLModel umlModel) {
    for (AbstractCall given : statement.getMethodInvocations()) {
      if (given.getString().equals(argument)) {
        UMLOperation target = receiverTypeResolver.bindInvocationTarget(given, context, umlModel);
        return target != null && testSupport.isTestSupport(target.getLocationInfo().getFilePath());
      }
    }
    return false;
  }
}
