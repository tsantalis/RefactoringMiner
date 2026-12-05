package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.utils.Pair;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import java.util.Map.Entry;
import javax.annotation.Nullable;

/**
 * Where the arguments of a call lie, as RM records the code of the fragment holding the call, and the argument a call
 * taking a method reference passes on to the referent's parameter.
 */
final class ArgumentLocations {
  private final UMLModelDiff modelDiff;
  private final RMIndex rmIndex;
  private final StatementFlow statementFlow;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final MemberUsageFinder memberUsageFinder;

  ArgumentLocations(UMLModelDiff modelDiff, RMIndex rmIndex, StatementFlow statementFlow,
          ReceiverTypeResolver receiverTypeResolver, MemberUsageFinder memberUsageFinder) {
    this.modelDiff = modelDiff;
    this.rmIndex = rmIndex;
    this.statementFlow = statementFlow;
    this.receiverTypeResolver = receiverTypeResolver;
    this.memberUsageFinder = memberUsageFinder;
  }

  // A reference passes no argument of its own: the call it is given to passes them, through the function the reference
  // stands for (argument -> parameter through a reference, stage 3 of the TODO on data and control flow). info() of
  // es_119580 returns NodeInfo.create(this, EsStatsQueryExec::new, indexName, query, limit, attrs, stats), and create
  // calls ctor.apply(node.source(), newP1, ..., newP5), newP1 being what a rule makes of p1: indexName reaches the first
  // parameter of the constructor, which the change turns from an EsIndex into a String. A reviewer of a NodeInfo checks
  // that its properties are the parameters of the constructor, in their order and of their types, which takes reading
  // the changed constructor first; without this, info() reads before it, related to nothing it passes.
  // The argument reaching the parameter of the referent is the one the call passes for the parameter of the callee whose
  // value a call of the function hands on there: that parameter itself, or a local whose one definition reaching the
  // call reads that parameter alone (newP1). The calls of the function are the calls of the one abstract method of its
  // interface the callee, its anonymous classes and lambdas make on the parameter taking the reference. Not followed: a
  // function of an interface of the JDK, a callee passing the function on to another method, a value passed through
  // more than one local, and variable arity
  @Nullable
  LocationInfo forwardedArgument(AbstractCall reference, UMLOperation referent, int parameterIndex, SrcDst srcDst) {
    AbstractCodeFragment fragment = memberUsageFinder.fragmentOf(reference);
    if (fragment == null || referent.hasVarargsParameter()) {
      return null;
    }
    UMLModel umlModel = srcDst.model(modelDiff);
    LocationInfo referenceLocation = reference.getLocationInfo();
    // The innermost call taking the reference as one of its arguments
    AbstractCall taking = null;
    int referenceIndex = -1;
    List<AbstractCall> calls = RMCode.callsOf(fragment);
    for (AbstractCall call : calls) {
      LocationInfo callLocation = call.getLocationInfo();
      if (call == reference || !callLocation.subsumes(referenceLocation) || callLocation.equals(referenceLocation)
              || taking != null && !taking.getLocationInfo().subsumes(callLocation)) {
        continue;
      }
      for (int i = 0; i < call.arguments().size(); i++) {
        LocationInfo argument = argumentLocation(call, i);
        if (argument != null && argument.getStartOffset() == referenceLocation.getStartOffset()
                && argument.getEndOffset() == referenceLocation.getEndOffset()) {
          taking = call;
          referenceIndex = i;
        }
      }
    }
    UMLAbstractClass context = taking == null ? null : rmIndex.ownerOf(srcDst, taking.getLocationInfo());
    UMLOperation callee = context == null ? null : receiverTypeResolver.bindInvocationTarget(taking, context, umlModel);
    if (callee == null || callee.getBody() == null || callee.hasVarargsParameter()
            || referenceIndex >= callee.getParameterDeclarationList().size()) {
      return null;
    }
    UMLAbstractClass calleeClass = rmIndex.ownerOf(srcDst, callee.getLocationInfo());
    VariableDeclaration functionParameter = callee.getParameterDeclarationList().get(referenceIndex);
    UMLOperation function = calleeClass == null ? null : receiverTypeResolver.functionOf(functionParameter, callee, calleeClass, umlModel);
    if (function == null) {
      return null;
    }
    // The calls of the function, each in the innermost statement holding it, with the bodies around that statement
    Map<LocationInfo, Pair<AbstractStatement, List<VariableDeclarationContainer>>> functionCalls = new HashMap<>();
    collectFunctionCalls(callee, new ArrayList<>(List.of(callee)), function, functionCalls);
    Integer passed = null;
    for (Entry<LocationInfo, Pair<AbstractStatement, List<VariableDeclarationContainer>>> functionCall : functionCalls.entrySet()) {
      AbstractStatement statement = functionCall.getValue().first;
      List<VariableDeclarationContainer> bodies = functionCall.getValue().second;
      AbstractCall call = statement.getMethodInvocations().stream().filter(other -> other.getLocationInfo().equals(functionCall.getKey()))
              .findFirst().orElse(null);
      if (call == null || call.getExpression() == null || nameDeclaration(call.getExpression(), statement, bodies) != functionParameter) {
        continue;
      }
      // A function referring to an instance method through its type takes the receiver first
      int receivers = call.arguments().size() - referent.getParameterDeclarationList().size();
      if (receivers < 0 || receivers > 1 || receivers == 1 && (referent.isConstructor() || reference instanceof CreationReference)) {
        continue;
      }
      Integer calleeParameter = passedParameter(call.arguments().get(parameterIndex + receivers), statement, bodies, callee);
      if (calleeParameter == null || passed != null && !passed.equals(calleeParameter)) {
        return null;
      }
      passed = calleeParameter;
    }
    return passed == null || passed == referenceIndex ? null : argumentLocation(taking, passed);
  }

  // The calls of the function made on any parameter in the body, those of its anonymous classes and lambdas included,
  // each with the innermost statement holding it (RM also gives the code of an anonymous class to the statement creating
  // it) and the bodies from the callee to that statement
  private static void collectFunctionCalls(VariableDeclarationContainer body, List<VariableDeclarationContainer> bodies, UMLOperation function,
                                           Map<LocationInfo, Pair<AbstractStatement, List<VariableDeclarationContainer>>> functionCalls) {
    if (body.getBody() != null) {
      CompositeStatementObject composite = body.getBody().getCompositeStatement();
      List<AbstractStatement> statements = new ArrayList<>(composite.getAllStatements());
      statements.add(composite);
      for (AbstractStatement statement : statements) {
        for (AbstractCall call : statement.getMethodInvocations()) {
          if (!call.getName().equals(function.getName()) || call.arguments().size() != function.getParameterDeclarationList().size()) {
            continue;
          }
          Pair<AbstractStatement, List<VariableDeclarationContainer>> known = functionCalls.get(call.getLocationInfo());
          if (known == null || known.first.getLocationInfo().subsumes(statement.getLocationInfo())) {
            functionCalls.put(call.getLocationInfo(), new Pair<>(statement, List.copyOf(bodies)));
          }
        }
      }
    }
    for (UMLAnonymousClass anonymousClass : body.getAnonymousClassList()) {
      for (UMLOperation operation : anonymousClass.getOperations()) {
        bodies.add(operation);
        collectFunctionCalls(operation, bodies, function, functionCalls);
        bodies.remove(bodies.size() - 1);
      }
    }
    for (LambdaExpressionObject lambda : body.getAllLambdas()) {
      if (lambda != body && lambda.getBody() != null) {
        bodies.add(lambda);
        collectFunctionCalls(lambda, bodies, function, functionCalls);
        bodies.remove(bodies.size() - 1);
      }
    }
  }

  // The declaration the name refers to in the statement: a local of its body, else a parameter of the innermost of the
  // bodies around it declaring one so named (a parameter of the callee its anonymous classes and lambdas capture)
  @Nullable
  private static VariableDeclaration nameDeclaration(String name, AbstractStatement statement, List<VariableDeclarationContainer> bodies) {
    VariableDeclaration local = statement.searchVariableDeclaration(name);
    if (local != null) {
      return local;
    }
    for (int i = bodies.size() - 1; i >= 0; i--) {
      for (VariableDeclaration parameter : bodies.get(i).getParameterDeclarationList()) {
        if (parameter.getVariableName().equals(name)) {
          return parameter;
        }
      }
    }
    return null;
  }

  // The index of the parameter of the callee whose value the argument passes on: the parameter itself, or a local whose
  // one definition reaching the statement reads that parameter and no other of the callee (a property a rule turns the
  // parameter into)
  @Nullable
  private Integer passedParameter(String argument, AbstractStatement statement, List<VariableDeclarationContainer> bodies, UMLOperation callee) {
    List<VariableDeclaration> parameters = callee.getParameterDeclarationList();
    VariableDeclaration declaration = nameDeclaration(argument, statement, bodies);
    if (declaration == null) {
      return null;
    }
    if (parameters.contains(declaration)) {
      return parameters.indexOf(declaration);
    }
    if (declaration.isParameter()) {
      return null;
    }
    List<AbstractStatement> definitions = statementFlow.definitionsReaching(statement, declaration);
    if (definitions.size() != 1) {
      return null;
    }
    AbstractStatement definition = definitions.get(0);
    Set<String> names = new LinkedHashSet<>();
    definition.getVariables().forEach(variable -> names.add(DataFlow.referredName(variable.getString(), definition.getLANG())));
    definition.getMethodInvocations().stream().filter(call -> call.getExpression() != null)
            .forEach(call -> names.add(DataFlow.referredName(call.getExpression(), definition.getLANG())));
    Set<Integer> read = new HashSet<>();
    for (String name : names) {
      VariableDeclaration readDeclaration = name == null ? null : nameDeclaration(name, definition, bodies);
      if (readDeclaration != null && parameters.contains(readDeclaration)) {
        read.add(parameters.indexOf(readDeclaration));
      }
    }
    return read.size() == 1 ? read.iterator().next() : null;
  }

  // Where the argument of the call at the index lies, as RM records the code of the fragment holding the call: the code
  // whose text is the argument, lying in the call after its start (where its receiver lies) and within no other call,
  // creation or lambda in it; arguments of the same text take those codes in order. RM gives the arguments of a call as
  // text only, and leaves a name or a literal out of the arguments it records with their locations, so the code is
  // looked for among all the code RM records
  @Nullable
  LocationInfo argumentLocation(AbstractCall call, int index) {
    AbstractCodeFragment fragment = memberUsageFinder.fragmentOf(call);
    return fragment == null ? null : argumentLocation(call, fragment, index);
  }

  // Where the argument of the call at the index lies within the fragment holding the call (see argumentLocation)
  @Nullable
  LocationInfo argumentLocation(AbstractCall call, AbstractCodeFragment fragment, int index) {
    LocationInfo callLocation = call.getLocationInfo();
    List<LocationInfo> nested = new ArrayList<>();
    fragment.getMethodInvocations().forEach(other -> nested.add(other.getLocationInfo()));
    fragment.getCreations().forEach(other -> nested.add(other.getLocationInfo()));
    fragment.getLambdas().forEach(lambda -> nested.add(lambda.getLocationInfo()));
    nested.removeIf(other -> !callLocation.subsumes(other) || other.subsumes(callLocation));
    List<LeafExpression> codes = new ArrayList<>();
    for (List<? extends LeafExpression> kind : List.of(fragment.getArguments(), fragment.getVariables(), fragment.getStringLiterals(),
            fragment.getTextBlocks(), fragment.getCharLiterals(), fragment.getNumberLiterals(), fragment.getNullLiterals(),
            fragment.getBooleanLiterals(), fragment.getTypeLiterals(), fragment.getThisExpressions(), fragment.getInfixExpressions(),
            fragment.getArrayAccesses(), fragment.getCastExpressions(), fragment.getPrefixExpressions(), fragment.getPostfixExpressions(),
            fragment.getParenthesizedExpressions(), fragment.getMethodInvocations(), fragment.getCreations())) {
      codes.addAll(kind);
    }
    String text = call.arguments().get(index);
    TreeMap<Integer, LocationInfo> candidates = new TreeMap<>();
    for (LeafExpression code : codes) {
      LocationInfo location = code.getLocationInfo();
      if (code.getString().equals(text) && callLocation.subsumes(location) && location.getStartOffset() > callLocation.getStartOffset()
              && nested.stream().noneMatch(other -> other.subsumes(location) && !location.subsumes(other))) {
        candidates.putIfAbsent(location.getStartOffset(), location);
      }
    }
    int occurrence = (int) call.arguments().subList(0, index).stream().filter(text::equals).count();
    return occurrence < candidates.size() ? new ArrayList<>(candidates.values()).get(occurrence) : null;
  }
}
