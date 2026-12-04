package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.TryStatementObject;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import org.refactoringminer.util.PathFileUtils;

import java.util.*;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import org.refactoringminer.astDiff.graph.RMIndex.Body;
import org.refactoringminer.astDiff.graph.RMIndex.RunScope;
import org.refactoringminer.astDiff.graph.RMIndex.Unit;
import static org.refactoringminer.astDiff.graph.RMGeometry.*;

/**
 * The code around a tree a reader of it needs, as ranges of offsets of its file: the member and the code holding it
 * (see enclosing and usageEnclosing), what decides whether and how often it runs (see controlParts and guardParts), the
 * signature defining the parameters it reads (see parameterParts and memberSignature), and the statements its changes
 * reach forward (see effectParts) and back (see definitionParts). Names RM gives as text are related to the local or
 * the field they refer to by RM's rule (see DataFlow#referredName), a name chain by the qualifier before the first
 * member separator of the language (an RM gap, see LanguageKnowledge#leadingPart). Which calls throw, which statements
 * only log and which names are fields is told as the network binds them (the callbacks given).
 *
 * <h2>Not represented by RM</h2>
 * <ul>
 *   <li>The receiver of a call, which RM gives as text only: it is related to a name by RM's rule, and is a name the
 *   call may change only when RM gives that name in the code too (see writtenNames), so a call on the result of another
 *   call changes no name.</li>
 * </ul>
 */
class Slices {
  private final RMIndex index;
  private final StatementFlow flow;
  // Whether a call of a revision binds to a method throwing on some path (see ControlFlow), as ThrowingCalls binds it
  private final BiPredicate<SrcDst, AbstractCall> throwingCall;
  // Whether a statement only logs (see LogStatements#isLogStatement): a log line reading a value gives no one anything
  private final BiPredicate<SrcDst, AbstractStatement> logStatement;
  // Whether a name of a revision binds to a field, bound without attaching files
  private final BiPredicate<SrcDst, LeafExpression> fieldAccess;

  Slices(RMIndex index, StatementFlow flow, BiPredicate<SrcDst, AbstractCall> throwingCall,
         BiPredicate<SrcDst, AbstractStatement> logStatement, BiPredicate<SrcDst, LeafExpression> fieldAccess) {
    this.index = index;
    this.flow = flow;
    this.throwingCall = throwingCall;
    this.logStatement = logStatement;
    this.fieldAccess = fieldAccess;
  }


  // TODO: a call on a followed object, or handed one, is taken as writing it, so the later statements calling on that
  //  object read as affected though the call only read it (es_107224, es_109236, es_112963, bazel_25203); a value handed
  //  to a callee writing into it seeds nothing (es_114601); an object read out of another (a header of a response) is not
  //  followed to the object holding it (rocketmq_9197)
  /**
   * The code of the body after the changes that what they write reaches by name, as offsets of its statements (a composite
   * by its header): a statement reading a name a change declares, assigns or calls a method on (a forward effect slice,
   * see the TODO on data and control flow in HunkNetwork), and in turn one reading a name such a statement declares,
   * assigns or calls on. It follows values through the state of the objects the code calls on, which the reaching
   * definitions of locals do not: the decRef of the refs a moved incRef takes (es_110118), the call of the code under
   * test with the properties a changed parameter map was set on (spring_40493). Names are compared by the local or the
   * field each refers to by RM's rule (see DataFlow#referredName); what the changes only read seeds nothing, as code
   * reading the same value is not affected by the change.
   * <p>
   * The state followed is that of objects: a call on a type (a static call, `Native.isIOUringRecvMultishotSupported()`)
   * has no receiver whose state it changes, and RM gives the name of the type as it gives a variable, so a receiver is
   * followed only when it names a local, a parameter or a field (see #namesObject). A log statement writes nothing a
   * later statement reads and is affected by nothing a reviewer judges (see LogStatements#isLogStatement): it neither
   * seeds the slice nor reads in it. A check (see #isCheck) reads in the slice but neither seeds it nor passes it on, as
   * it writes nothing: a new assertion on the result a test strategy posts (`postedResult.getData().getExitCode()`,
   * bazel_25203) took its getData() for a call changing the result, so the later runs of the test and their inputs read
   * as affected by it. In the static
   * block of IoUring (netty_14818) a new probe calling a static method of
   * Native, and an argument added to a debug line, made every probe of Native and every line logging read as affected,
   * and with them the flags they set: the whole block (about 100 lines) for four changed lines. What a call on a followed
   * object is handed is followed too (see #handedNames).
   */
  List<int[]> effectParts(SrcDst srcDst, String path, Tree body, List<int[]> changes) {
    index.ensureIndexed(srcDst, path);
    List<AbstractStatement> statements = new ArrayList<>();
    for (Unit unit : index.units(srcDst, path)) {
      if (unit.statement() != null && body.getPos() <= unit.location().getStartOffset() && unit.location().getEndOffset() <= body.getEndPos()
              && !unit.location().getCodeElementType().equals(LocationInfo.CodeElementType.BLOCK)) {
        statements.add(unit.statement());
      }
    }
    statements.sort(Comparator.comparingInt(statement -> statement.getLocationInfo().getStartOffset()));
    Set<String> tracked = new HashSet<>();
    int first = Integer.MAX_VALUE;
    for (int[] change : changes) {
      first = Math.min(first, change[0]);
      for (AbstractStatement statement : statements) {
        for (AbstractCodeFragment fragment : RMCode.ownCode(statement)) {
          LocationInfo location = fragment.getLocationInfo();
          if (location.getStartOffset() < change[1] && change[0] < location.getEndOffset() && !logStatement.test(srcDst, statement)
                  && !isCheck(statement)) {
            tracked.addAll(writtenNames(srcDst, fragment, change[0], change[1]));
          }
        }
      }
    }
    List<int[]> parts = new ArrayList<>();
    if (tracked.isEmpty()) {
      return parts;
    }
    for (AbstractStatement statement : statements) {
      if (statement.getLocationInfo().getStartOffset() < first) {
        continue;
      }
      for (AbstractCodeFragment fragment : RMCode.ownCode(statement)) {
        if (readNames(fragment).stream().noneMatch(tracked::contains) || logStatement.test(srcDst, statement)) {
          continue;
        }
        LocationInfo location = fragment.getLocationInfo();
        parts.add(new int[]{Math.min(statement.getLocationInfo().getStartOffset(), location.getStartOffset()), location.getEndOffset() - 1});
        if (isCheck(statement)) {
          continue;
        }
        tracked.addAll(handedNames(fragment, tracked));
        tracked.addAll(writtenNames(srcDst, fragment, location.getStartOffset(), location.getEndOffset()));
      }
    }
    return parts;
  }

  // TODO: the backward slice follows the reaching definitions of the locals a statement reads, not the state of the
  //  objects they hold: not the calls setting that state before a check (bazel_25203) or handed the object before a
  //  change (rocketmq_8685), nor the arguments of the calls whose result or failure a check reads (es_106531, es_116075);
  //  the definitions of the other locals a reached statement reads are followed for checks only (es_105994), and checks
  //  reading the same value are not related (es_109386)
  /**
   * The definitions of the locals the changes read, and in turn of the locals those definitions read, within the body, as
   * offsets of their statements (a composite by its header): a backward slice over the reaching definitions (see
   * {@link StatementFlow#definitionsReaching}). A changed assertion of a test reads with the input it checks, as the
   * query an expected plan is the plan of (es_115624), and a changed statement of a member with how the values it takes
   * are computed there. A changed log statement takes nothing back: the values it formats are reports, each on its own,
   * which change no state (see LogStatements#isLogStatement), so how they are computed tells nothing of the change. A
   * debug line of netty_14818 listing eleven support flags, one of them new, brought back the probe of each flag and in
   * turn the ring buffer and the failure they read, the whole static block of IoUring (about 100 lines) for four
   * changed lines; the new flag reads with its probe all the same, through the assignment storing it.
   */
  List<int[]> definitionParts(SrcDst srcDst, String path, Tree body, List<int[]> changes) {
    return definitionParts(srcDst, path, body, changes, false);
  }

  /**
   * The definitions of the locals the checks among the code at the offsets read, followed back as for a change (see
   * #definitionParts): the assertions of a test the effect of a change reaches (see #effectParts) read with the values
   * they compare. The changed setup of ProfileServiceTests#testActivateProfileWithDifferentUidFormats (es_106531) reaches
   * the assertions on the uid of each activated profile through the future the service completes, and the expected
   * `u_<hash>_0` and `u_<name>_suffix` are judged by the realm each authentication is built on (a domain with a hashed or
   * a literal username), which read as `...` without them. Only checks: the other statements the effect reaches, as the
   * later runs of the strategy under test in StandaloneTestStrategyTest (bazel_25203), take inputs telling nothing of
   * what the changed code gives. A check is a statement making a call RM takes as an assertion (AbstractCall#isAssertion)
   */
  List<int[]> checkDefinitionParts(SrcDst srcDst, String path, Tree body, List<int[]> reached) {
    return definitionParts(srcDst, path, body, reached, true);
  }

  private List<int[]> definitionParts(SrcDst srcDst, String path, Tree body, List<int[]> changes, boolean checksOnly) {
    index.ensureIndexed(srcDst, path);
    Deque<AbstractStatement> pending = new ArrayDeque<>();
    for (Unit unit : index.units(srcDst, path)) {
      if (unit.statement() != null && body.getPos() <= unit.location().getStartOffset() && unit.location().getEndOffset() <= body.getEndPos()
              && !unit.location().getCodeElementType().equals(LocationInfo.CodeElementType.BLOCK)
              && RMCode.ownCode(unit.statement()).stream().anyMatch(fragment -> changes.stream().anyMatch(change ->
              fragment.getLocationInfo().getStartOffset() < change[1] && change[0] < fragment.getLocationInfo().getEndOffset()))
              && (!checksOnly || isCheck(unit.statement()))
              && !logStatement.test(srcDst, unit.statement())) {
        pending.add(unit.statement());
      }
    }
    Set<AbstractStatement> visited = Collections.newSetFromMap(new IdentityHashMap<>());
    visited.addAll(pending);
    List<int[]> parts = new ArrayList<>();
    while (!pending.isEmpty()) {
      AbstractStatement reader = pending.poll();
      for (AbstractCodeFragment fragment : RMCode.ownCode(reader)) {
        for (String name : localNames(fragment)) {
          VariableDeclaration local = fragment.searchVariableDeclaration(name);
          if (local == null) {
            continue;
          }
          for (AbstractStatement definition : flow.definitionsReaching(srcDst, reader, local)) {
            LocationInfo location = definition.getLocationInfo();
            if (location.getStartOffset() < body.getPos() || body.getEndPos() < location.getEndOffset() || !visited.add(definition)) {
              continue;
            }
            for (AbstractCodeFragment own : RMCode.ownCode(definition)) {
              parts.add(new int[]{Math.min(location.getStartOffset(), own.getLocationInfo().getStartOffset()), own.getLocationInfo().getEndOffset() - 1});
            }
            pending.add(definition);
          }
        }
      }
    }
    return parts;
  }

  // The names RM gives in the fragment, by the local or the field each refers to (see DataFlow#referredName), with the
  // object itself (this, self) when RM gives it as the receiver of a call
  private static Set<String> givenNames(AbstractCodeFragment fragment) {
    Set<String> names = new HashSet<>();
    fragment.getVariables().forEach(variable -> names.add(DataFlow.referredName(variable.getString(), fragment.getLANG())));
    for (AbstractCall call : fragment.getMethodInvocations()) {
      if (call.getExpression() != null && call.getExpression().equals(fragment.getLANG().THIS)) {
        names.add(fragment.getLANG().THIS);
      }
    }
    return names;
  }

  // The names the fragment reads: the names RM gives in it (see givenNames)
  private static Set<String> readNames(AbstractCodeFragment fragment) {
    return givenNames(fragment);
  }

  // The locals the names RM gives in the fragment (its variables and the receivers of its calls) may refer to (see
  // DataFlow#referredLocal)
  private static Set<String> localNames(AbstractCodeFragment fragment) {
    Set<String> names = new LinkedHashSet<>();
    fragment.getVariables().forEach(variable -> names.add(DataFlow.referredLocal(variable.getString(), fragment.getLANG())));
    fragment.getMethodInvocations().stream().map(AbstractCall::getExpression).filter(Objects::nonNull)
            .forEach(receiver -> names.add(DataFlow.referredLocal(receiver, fragment.getLANG())));
    return names;
  }

  // The names the code of the fragment overlapping the offsets writes: the variables it declares (a changed initializer
  // gives the variable a new value), the targets of its assignments and the receivers of its calls naming an object, whose
  // state a call may change (see namesObject), each by the name RM gives of it (see givenNames)
  private Set<String> writtenNames(SrcDst srcDst, AbstractCodeFragment fragment, int start, int end) {
    Set<String> names = new HashSet<>();
    Set<String> given = givenNames(fragment);
    Predicate<LocationInfo> within = location -> location.getStartOffset() < end && start < location.getEndOffset();
    for (VariableDeclaration declaration : fragment.getVariableDeclarations()) {
      if (within.test(declaration.getLocationInfo())) {
        names.add(declaration.getVariableName());
      }
    }
    for (LeafExpression assignment : fragment.getAssignments()) {
      if (!within.test(assignment.getLocationInfo())) {
        continue;
      }
      for (LeafExpression variable : fragment.getVariables()) {
        if (variable.getLocationInfo().getStartOffset() == assignment.getLocationInfo().getStartOffset()) {
          names.add(DataFlow.referredName(variable.getString(), fragment.getLANG()));
        }
      }
    }
    for (AbstractCall call : fragment.getMethodInvocations()) {
      if (within.test(call.getLocationInfo()) && call.getExpression() != null) {
        String receiver = DataFlow.referredName(call.getExpression(), fragment.getLANG());
        if (given.contains(receiver) && namesObject(srcDst, fragment, call, receiver)) {
          names.add(receiver);
        }
      }
    }
    return names;
  }

  // Whether the statement is a check: it makes a call RM takes as an assertion (AbstractCall#isAssertion), which passes or
  // fails on the values it reads, and keeps no value, so it gives no later statement anything; a check keeping what it
  // returns, as the exception expectThrows catches (`final ElasticsearchException e3 = expectThrows(...)`, es_106531),
  // gives it to the assertions reading it
  private static boolean isCheck(AbstractStatement statement) {
    return RMCode.ownCode(statement).stream().anyMatch(fragment -> fragment.getMethodInvocations().stream().anyMatch(AbstractCall::isAssertion))
            && RMCode.ownCode(statement).stream().allMatch(fragment -> fragment.getVariableDeclarations().isEmpty() && fragment.getAssignments().isEmpty());
  }

  // The names the fragment hands, as arguments, to a call on an object the slice follows: the code of that object, whose
  // state the changes reach, may write what it is handed, as the service a test now builds completing the future it is
  // given (`service.activateProfile(authentication1, future1)` before `future1.actionGet()` and the assertions on the
  // profile it holds, es_106531), or the parser the changes declare fields of filling the builder it parses into, whose
  // pre and post tags the checks after `parser.parse(p, hb, null)` read (es_107224). As for a receiver, which calls write
  // is not told: a call only reading what it is handed, as a setting constant reading the settings
  // (`ENABLE_STACK_OVERFLOW_AVOIDANCE.get(settings)`, es_109236), makes the later readers of those settings read as
  // affected
  private static Set<String> handedNames(AbstractCodeFragment fragment, Set<String> tracked) {
    Set<String> names = new HashSet<>();
    Set<String> given = givenNames(fragment);
    for (AbstractCall call : fragment.getMethodInvocations()) {
      if (call.getExpression() == null || !tracked.contains(DataFlow.referredName(call.getExpression(), fragment.getLANG()))) {
        continue;
      }
      for (String argument : call.arguments()) {
        String name = DataFlow.referredName(argument, fragment.getLANG());
        if (given.contains(name)) {
          names.add(name);
        }
      }
    }
    return names;
  }

  // Whether the receiver of the call names an object: the object itself, a local or a parameter in scope, or a field the
  // name binds to (bound without attaching files). RM gives the name of a type a static call is made on (`Native.x()`)
  // as it gives a variable, and only the binding tells them apart
  private boolean namesObject(SrcDst srcDst, AbstractCodeFragment fragment, AbstractCall call, String receiver) {
    if (receiver.equals(fragment.getLANG().THIS) || fragment.searchVariableDeclaration(receiver) != null) {
      return true;
    }
    LocationInfo location = fragment.getLocationInfo();
    UMLOperation operation = null;
    for (UMLOperation candidate : index.operations(srcDst, location.getFilePath())) {
      if (candidate.getLocationInfo().subsumes(location)
              && (operation == null || operation.getLocationInfo().subsumes(candidate.getLocationInfo()))) {
        operation = candidate;
      }
    }
    if (operation != null && operation.getParameterDeclarationList().stream().anyMatch(parameter -> parameter.getVariableName().equals(receiver))) {
      return true;
    }
    if (index.lambdaParameters(srcDst).stream().anyMatch(parameter -> parameter.getVariableName().equals(receiver)
            && parameter.getLocationInfo().getFilePath().equals(location.getFilePath())
            && (parameter.getScope() == null || parameter.getScope().subsumes(location)))) {
      return true;
    }
    for (LeafExpression variable : fragment.getVariables()) {
      if (variable.getLocationInfo().getStartOffset() == call.getLocationInfo().getStartOffset()
              && DataFlow.referredName(variable.getString(), fragment.getLANG()).equals(receiver)) {
        return fieldAccess.test(srcDst, variable);
      }
    }
    return false;
  }

  /**
   * The code holding the tree in the member it lies in, as RM nests it, telling where and when the tree runs: for each
   * statement holding it, its header (its code before its body: a condition, a resource list, the declaration of a catch
   * clause) or, for a simple statement holding a lambda or an anonymous class, its start; for each body holding it, the
   * code it is the body of up to the body (the signature of an operation, the parameters of a lambda, an initializer);
   * and the end of each of them. The member is the outermost operation, initializer or field declaration holding the
   * tree, or the tree itself when it is a field declaration. The catch clauses and the finally block of a try holding the
   * tree are part of that code too, as they handle what it throws. The bodies of the lambdas and anonymous classes of that
   * code which do not hold the tree are left out, but their first and last lines.
   *
   * @return the member, the ranges of offsets of that code, both ends included, and the bodies left out
   */
  Node.Enclosing enclosing(SrcDst srcDst, String path, Tree tree) {
    index.ensureIndexed(srcDst, path);
    int start = tree.getPos();
    int end = tree.getEndPos();
    List<int[]> parts = new ArrayList<>();
    int[] member = {start, end};
    for (Unit unit : index.units(srcDst, path)) {
      LocationInfo location = unit.location();
      if (unit.statement() == null || !holdsStrictly(location, start, end)) {
        continue;
      }
      if (unit.statement() instanceof CompositeStatementObject composite) {
        parts.add(header(composite));
        parts.addAll(closing(composite));
      }
      else {
        parts.add(new int[]{location.getStartOffset(), location.getStartOffset()});
        parts.add(new int[]{location.getEndOffset() - 1, location.getEndOffset() - 1});
      }
      // What the code holding the tree throws is handled by the catch clauses of the try, and the finally block runs after it
      if (unit.statement() instanceof TryStatementObject tryStatement) {
        List<AbstractStatement> handlers = new ArrayList<>(tryStatement.getCatchClauses());
        if (tryStatement.getFinallyClause() != null) {
          handlers.add(tryStatement.getFinallyClause());
        }
        for (AbstractStatement handler : handlers) {
          parts.add(new int[]{handler.getLocationInfo().getStartOffset(), handler.getLocationInfo().getEndOffset() - 1});
        }
      }
    }
    // A statement of a switch runs on the case labels before it
    for (Unit unit : index.units(srcDst, path)) {
      CompositeStatementObject parent = unit.parent();
      if (unit.statement() == null || parent == null || start < unit.location().getStartOffset() || unit.location().getEndOffset() < end
              || parent.getLocationInfo().getCodeElementType() != LocationInfo.CodeElementType.SWITCH_STATEMENT) {
        continue;
      }
      List<AbstractStatement> siblings = parent.getStatements();
      int index = siblings.indexOf(unit.statement());
      while (index > 0 && siblings.get(index).getLocationInfo().getCodeElementType() != LocationInfo.CodeElementType.SWITCH_CASE) {
        index--;
      }
      while (index >= 0 && siblings.get(index).getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.SWITCH_CASE) {
        LocationInfo label = siblings.get(index).getLocationInfo();
        parts.add(new int[]{label.getStartOffset(), label.getEndOffset() - 1});
        index--;
      }
    }
    List<LocationInfo> leading = index.leadingParts(srcDst, path);
    for (UMLOperation operation : index.operations(srcDst, path)) {
      LocationInfo location = operation.getLocationInfo();
      if (!holdsStrictly(location, start, end)) {
        continue;
      }
      int signature = signatureStart(outermostWithin(tree, location), leading).getPos();
      parts.add(new int[]{signature, signatureEnd(operation)});
      parts.addAll(closing(operation));
      if (location.getStartOffset() <= member[0] && member[1] <= location.getEndOffset()) {
        member = new int[]{location.getStartOffset(), location.getEndOffset()};
      }
    }
    for (Body body : index.bodies(srcDst, path)) {
      LocationInfo owner = body.owner();
      if (owner == null || body.declaration() || !holdsStrictly(owner, start, end)) {
        continue;
      }
      parts.add(new int[]{owner.getStartOffset(), body.headEnd()});
      if (body.closed()) {
        parts.add(new int[]{owner.getEndOffset() - 1, owner.getEndOffset() - 1});
      }
      if (owner.getStartOffset() <= member[0] && member[1] <= owner.getEndOffset()
              && index.initializers(srcDst, path).contains(owner)) {
        member = new int[]{owner.getStartOffset(), owner.getEndOffset()};
      }
    }
    for (UMLAbstractClass owner : index.owners(srcDst, path)) {
      LocationInfo location = owner.getLocationInfo();
      if (owner instanceof UMLAnonymousClass && holdsStrictly(location, start, end)) {
        parts.add(new int[]{location.getStartOffset(), location.getStartOffset()});
        List<AbstractStatement> within = new ArrayList<>();
        owner.getOperations().stream().filter(operation -> operation.getBody() != null)
                .forEach(operation -> within.addAll(operation.getBody().getCompositeStatement().getAllStatements()));
        parts.addAll(closing(location, within));
      }
    }
    for (LocationInfo field : index.fieldDeclarations(srcDst, path)) {
      if (field.getStartOffset() <= start && end <= field.getEndOffset()
              && field.getStartOffset() <= member[0] && member[1] <= field.getEndOffset()) {
        member = new int[]{field.getStartOffset(), field.getEndOffset()};
      }
    }
    // The bodies of the lambdas and anonymous classes of that code, but the one holding the tree, run apart from it
    List<int[]> hidden = new ArrayList<>();
    for (RunScope scope : index.runScopes(srcDst, path)) {
      if (scope.later() && !(scope.start() <= start && end <= scope.end())
              && parts.stream().anyMatch(part -> part[0] <= scope.start() && scope.end() - 1 <= part[1])) {
        hidden.add(new int[]{scope.start(), scope.end() - 1});
      }
    }
    return new Node.Enclosing(member[0], member[1], parts, hidden);
  }

  // TODO: a use reads with the guards on any value its call reads, not only on the values the changed code reads through
  //  the call (rocketmq_8593)
  /**
   * The code of the statement holding uses (a usage) that tells how they run and what they decide, as {@link #enclosing}
   * gives it for each use: a simple statement (or a field declaration) holding them reads whole, but for the bodies of its
   * lambdas and anonymous classes holding none of them (the class body of an object a use creates is that object); so
   * does a composite statement running its body on a condition or in a loop, which the uses in its header decide. Another
   * composite statement holding them in its header (the resource list of a try) reads by its header and its end, its body
   * running apart from them.
   */
  Node.Enclosing usageEnclosing(SrcDst srcDst, String path, Tree statement, List<Tree> uses) {
    index.ensureIndexed(srcDst, path);
    List<int[]> parts = new ArrayList<>();
    List<int[]> hidden = new ArrayList<>();
    int[] member = {statement.getPos(), statement.getEndPos()};
    for (Tree use : uses) {
      Node.Enclosing enclosing = enclosing(srcDst, path, use);
      parts.addAll(enclosing.parts());
      hidden.addAll(enclosing.hidden());
      if (enclosing.memberStart() <= member[0] && member[1] <= enclosing.memberEnd()) {
        member = new int[]{enclosing.memberStart(), enclosing.memberEnd()};
      }
    }
    // A use runs only when no guard before it leaves (see ControlFlow#guardsOf), and on the values of the conditions
    // holding it, which their definitions tell (see conditionDefinitionParts)
    for (Tree use : uses) {
      AbstractStatement holding = index.statementHolding(srcDst, path, use);
      if (holding != null) {
        // A check bears on the use when it bears on the code the usage shows of it: its statement, the conditions holding
        // it, and the definitions of what those conditions read
        List<AbstractStatement> deciding = new ArrayList<>(List.of(holding));
        List<int[]> definitionParts = new ArrayList<>();
        for (AbstractStatement definition : conditionDefinitions(srcDst, path, holding)) {
          deciding.add(definition);
          definitionParts.addAll(pathParts(definition));
        }
        for (CompositeStatementObject holder = holding.getParent(); holder != null; holder = holder.getParent()) {
          if (StatementFlow.DECIDING.contains(holder.getLocationInfo().getCodeElementType())) {
            deciding.add(holder);
          }
        }
        List<int[]> flowParts = new ArrayList<>(guardParts(srcDst, path, holding, List.of(new int[]{use.getPos(), use.getEndPos()}),
                valuesRead(srcDst, path, deciding), fieldsUsed(srcDst, path, deciding)));
        flowParts.addAll(definitionParts);
        // A use whose statement adds its value into a local (a compound assignment) reads with what else goes into it:
        // the readers that total reaches and the other definitions reaching them, as the capacities of the queued chunks
        // summed with the counts of the magazines into the memory in use
        if (!(holding instanceof CompositeStatementObject)) {
          for (VariableDeclaration local : accumulated(holding)) {
            for (AbstractStatement reader : flow.readersReached(holding, local)) {
              if (logStatement.test(srcDst, reader)) {
                continue;
              }
              flowParts.addAll(pathParts(reader));
              for (AbstractStatement definition : flow.definitionsReaching(reader, local)) {
                flowParts.addAll(pathParts(definition));
              }
            }
          }
        }
        parts.addAll(flowParts);
        hidden.addAll(laterBodiesWithin(srcDst, path, flowParts));
      }
    }
    boolean decides = index.runScopes(srcDst, path).stream().anyMatch(scope -> !scope.later() && scope.start() == statement.getPos()
            && scope.end() == statement.getEndPos());
    if (decides || !(index.statementAt(srcDst, path, statement) instanceof CompositeStatementObject)) {
      List<LocationInfo> leading = index.leadingParts(srcDst, path);
      // A body run later holding uses, as the function a future runs on the value it completes with, reads by the code
      // of it holding them, as a member body does (see enclosing): the statement reads whole around it
      List<int[]> usingBodies = new ArrayList<>();
      for (RunScope scope : index.runScopes(srcDst, path)) {
        if (!scope.later() || scope.start() < statement.getPos() || statement.getEndPos() < scope.end()) {
          continue;
        }
        boolean holdsUse = uses.stream().anyMatch(use -> scope.start() <= use.getPos() && use.getEndPos() <= scope.end()
                && !(use.getPos() <= scope.start() && scope.end() == use.getEndPos()));
        boolean isUse = uses.stream().anyMatch(use -> use.getPos() <= scope.start() && scope.end() == use.getEndPos());
        if (holdsUse && !isUse && isBlockLambda(srcDst, path, statement, scope)) {
          usingBodies.add(new int[]{scope.start(), scope.end()});
          // A use in the condition of a statement in that body decides what the statement runs, which reads with it, as
          // the notification a positive count triggers
          for (Tree use : uses) {
            AbstractStatement holding = index.statementHolding(srcDst, path, use);
            if (holding instanceof CompositeStatementObject composite && scope.start() <= use.getPos() && use.getEndPos() <= scope.end()
                    && StatementFlow.DECIDING.contains(composite.getLocationInfo().getCodeElementType())
                    && composite.getExpressions().stream().anyMatch(expression -> expression.getLocationInfo().getStartOffset() <= use.getPos()
                    && use.getEndPos() <= expression.getLocationInfo().getEndOffset())) {
              parts.add(new int[]{composite.getLocationInfo().getStartOffset(), composite.getLocationInfo().getEndOffset() - 1});
            }
          }
        } else if (!holdsUse && !isUse) {
          hidden.add(new int[]{scope.start(), scope.end() - 1});
        }
      }
      int from = signatureStart(statement, leading).getPos();
      usingBodies.sort(Comparator.comparingInt(body -> body[0]));
      for (int[] body : usingBodies) {
        if (body[0] < from) {
          continue;
        }
        // The line opening the body and the one closing it (when code of the lambda's own closes it, see
        // RMGeometry#closes) stay with the statement
        parts.add(new int[]{from, body[0]});
        boolean closed = index.bodies(srcDst, path).stream().noneMatch(lambda -> lambda.owner() != null
                && lambda.owner().getStartOffset() == body[0] && lambda.owner().getEndOffset() == body[1] && !lambda.closed());
        from = closed ? body[1] - 1 : body[1];
      }
      parts.add(new int[]{from, statement.getEndPos() - 1});
    }
    return new Node.Enclosing(member[0], member[1], parts, hidden);
  }

  // The locals the statement adds a value into by a compound assignment (`sum += ...`, see DataFlow#accumulates): the
  // local holds a total of several contributions, which read together
  private static List<VariableDeclaration> accumulated(AbstractStatement statement) {
    List<VariableDeclaration> locals = new ArrayList<>();
    for (LeafExpression assignment : statement.getAssignments()) {
      for (LeafExpression variable : statement.getVariables()) {
        if (variable.getLocationInfo().getStartOffset() != assignment.getLocationInfo().getStartOffset()) {
          continue;
        }
        VariableDeclaration local = statement.searchVariableDeclaration(variable.getString());
        if (local != null && !local.isParameter() && !locals.contains(local) && DataFlow.accumulates(statement, local)) {
          locals.add(local);
        }
      }
    }
    return locals;
  }

  // Whether the scope is a lambda of the statement with a block body, whose statements read as a member body's do; an
  // expression lambda reads with its statement
  private boolean isBlockLambda(SrcDst srcDst, String path, Tree statement, RunScope scope) {
    AbstractStatement holding = index.statementAt(srcDst, path, statement);
    if (holding == null) {
      return false;
    }
    List<AbstractCodeFragment> fragments = new ArrayList<>(List.of(holding));
    if (holding instanceof CompositeStatementObject composite) {
      fragments.addAll(composite.getExpressions());
    }
    return fragments.stream().flatMap(fragment -> fragment.getLambdas().stream())
            .anyMatch(lambda -> lambda.getLocationInfo().getStartOffset() == scope.start()
                    && lambda.getLocationInfo().getEndOffset() == scope.end() && lambda.getBody() != null);
  }

  // TODO: a guard reads by its header and its exit alone, not by its statements writing what the changed statement
  //  writes, as the value another exit completes the same result with (rocketmq_8593)
  /**
   * The code telling the guards of the statement (see ControlFlow#guardsOf), as ranges of offsets, both ends included:
   * each guard by the paths to its exits, the headers and the ends of the statements between it and an exit, and the
   * exit itself. A catch clause reads with the start of its try.
   */
  List<int[]> guardParts(SrcDst srcDst, String path, AbstractStatement statement, List<int[]> targets, Set<VariableDeclaration> read,
                         Set<String> fields) {
    List<int[]> parts = new ArrayList<>();
    Predicate<CompositeStatementObject> decidesCase = composite -> composite.getExpressions().stream()
            .anyMatch(condition -> targets.stream().anyMatch(target -> target[0] < condition.getLocationInfo().getEndOffset()
                    && condition.getLocationInfo().getStartOffset() < target[1]));
    for (ControlFlow.Guard guard : ControlFlow.guardsOf(statement, call -> throwingCall.test(srcDst, call), decidesCase,
            (check, exits) -> bearsOn(check, exits, read, fields))) {
      for (AbstractStatement exit : guard.exits()) {
        // An exit reads by its first line, which tells how it leaves (a return, a throw, a check), not by what it returns
        LocationInfo exitLocation = exit.getLocationInfo();
        parts.add(exit instanceof CompositeStatementObject composite ? header(composite)
                : new int[]{exitLocation.getStartOffset(), exitLocation.getStartOffset()});
        for (AbstractStatement holder = exit; holder != null; holder = holder.getParent()) {
          if (holder instanceof CompositeStatementObject composite) {
            parts.add(header(composite));
            parts.addAll(closing(composite));
            if (composite.getTryContainer() != null && composite.getTryContainer().isPresent()) {
              int tryStart = composite.getTryContainer().get().getLocationInfo().getStartOffset();
              parts.add(new int[]{tryStart, tryStart});
            }
          }
          if (holder == guard.statement()) {
            break;
          }
        }
      }
    }
    return parts;
  }

  // The bodies of the lambdas and anonymous classes within the parts, which run apart from the code holding them
  private List<int[]> laterBodiesWithin(SrcDst srcDst, String path, List<int[]> parts) {
    List<int[]> bodies = new ArrayList<>();
    for (RunScope scope : index.runScopes(srcDst, path)) {
      if (scope.later() && parts.stream().anyMatch(part -> part[0] <= scope.start() && scope.end() - 1 <= part[1])) {
        bodies.add(new int[]{scope.start(), scope.end() - 1});
      }
    }
    return bodies;
  }

  /**
   * Whether the check, leaving at the exits, bears on code reading the locals (stage 2 of the TODO on data and control
   * flow in HunkNetwork): a condition on the way to an exit reads one of them or tests the value of one of the fields the
   * code passes on or calls on (see testsFieldValue), the check gives one of them a value, or it is a check of a state (a
   * call of a method that throws, as ensureOpen()), which reads none. A check on other values
   * only tells when the member goes on at all, as the steps of a long member checking their own inputs.
   */
  private static boolean bearsOn(AbstractStatement check, List<AbstractStatement> exits, Set<VariableDeclaration> read,
                                 Set<String> fields) {
    for (AbstractStatement exit : exits) {
      if (!ControlFlow.isJump(exit)) {
        return true;
      }
      for (AbstractStatement holder = exit.getParent(); holder != null; holder = holder.getParent()) {
        AbstractStatement condition = holder;
        if (read.stream().anyMatch(local -> DataFlow.reads(condition, local))
                || condition instanceof CompositeStatementObject composite && testsFieldValue(composite, fields)) {
          return true;
        }
        if (holder == check) {
          break;
        }
      }
    }
    List<AbstractStatement> statements = new ArrayList<>(List.of(check));
    if (check instanceof CompositeStatementObject composite) {
      statements.addAll(composite.getAllStatements());
    }
    return statements.stream().anyMatch(statement -> read.stream().anyMatch(local -> DataFlow.writes(statement, local)));
  }

  /**
   * The locals and the parameters the code of the statements reads, with the code of their lambdas: the names it holds
   * referring to the declarations RM gives in the statements holding them, or to the parameters of the operation holding
   * them.
   */
  Set<VariableDeclaration> localsRead(SrcDst srcDst, String path, List<AbstractStatement> statements) {
    Set<VariableDeclaration> locals = Collections.newSetFromMap(new IdentityHashMap<>());
    for (AbstractStatement statement : statements) {
      LocationInfo location = statement.getLocationInfo();
      UMLOperation operation = null;
      for (UMLOperation candidate : index.operations(srcDst, path)) {
        if (candidate.getLocationInfo().subsumes(location)
                && (operation == null || operation.getLocationInfo().subsumes(candidate.getLocationInfo()))) {
          operation = candidate;
        }
      }
      List<AbstractCodeFragment> fragments = statement instanceof CompositeStatementObject composite
              ? new ArrayList<>(composite.getExpressions()) : List.of(statement);
      for (AbstractCodeFragment fragment : fragments) {
        // The names RM gives, and the receivers of calls, which it gives as text only, by the local each may refer to
        for (String name : localNames(fragment)) {
          VariableDeclaration local = statement.searchVariableDeclaration(name);
          if (local == null && operation != null) {
            local = operation.getParameterDeclarationList().stream().filter(parameter -> parameter.getVariableName().equals(name))
                    .findFirst().orElse(null);
          }
          if (local != null && DataFlow.readsIn(fragment, local)) {
            locals.add(local);
          }
        }
      }
    }
    return locals;
  }

  /**
   * The fields the code of the statements passes on or calls on, by name: the names it holds (or calls on, which RM gives
   * as the text of a call only) that are no local or parameter of their member but a field of a class enclosing the
   * code, in its file (lexical scope), as the registration of a channel an inner unsafe class passes to a cancel.
   */
  Set<String> fieldsUsed(SrcDst srcDst, String path, List<AbstractStatement> statements) {
    Set<String> fields = new HashSet<>();
    for (AbstractStatement statement : statements) {
      LocationInfo location = statement.getLocationInfo();
      UMLOperation operation = null;
      for (UMLOperation candidate : index.operations(srcDst, path)) {
        if (candidate.getLocationInfo().subsumes(location)
                && (operation == null || operation.getLocationInfo().subsumes(candidate.getLocationInfo()))) {
          operation = candidate;
        }
      }
      Set<String> enclosingFields = new HashSet<>();
      for (UMLAbstractClass owner : index.owners(srcDst, path)) {
        if (owner.getLocationInfo().subsumes(location)) {
          owner.getAttributes().forEach(attribute -> enclosingFields.add(attribute.getName()));
        }
      }
      List<AbstractCodeFragment> fragments = statement instanceof CompositeStatementObject composite
              ? new ArrayList<>(composite.getExpressions()) : List.of(statement);
      for (AbstractCodeFragment fragment : fragments) {
        List<String> names = new ArrayList<>();
        fragment.getVariables().forEach(variable -> names.add(variable.getString()));
        fragment.getMethodInvocations().stream().map(AbstractCall::getExpression).filter(Objects::nonNull).forEach(names::add);
        String thisDot = PathFileUtils.getLang(path).THIS_DOT;
        for (String text : names) {
          String name = text.startsWith(thisDot) ? text.substring(thisDot.length()) : text;
          UMLOperation member = operation;
          if (!enclosingFields.contains(name) || statement.searchVariableDeclaration(name) != null
                  || member != null && member.getParameterDeclarationList().stream().anyMatch(parameter -> parameter.getVariableName().equals(name))) {
            continue;
          }
          fields.add(name);
        }
      }
    }
    return fields;
  }

  /**
   * Whether the conditions of the composite statement test the value of one of the fields itself: compare it (as a null
   * check) or call a predicate on it, rather than read another object through it, as a check of the role in the config a
   * controller field gives, which tells nothing of the controller the code passes on.
   */
  private static boolean testsFieldValue(CompositeStatementObject composite, Set<String> fields) {
    if (fields.isEmpty()) {
      return false;
    }
    for (AbstractCodeFragment condition : composite.getExpressions()) {
      List<AbstractCall> calls = condition.getMethodInvocations();
      for (String field : fields) {
        // The field by its name, or by the reference of the language to the object itself (this., self.)
        Set<String> texts = Set.of(field, condition.getLANG().THIS_DOT + field);
        // A call on the field whose result no other call is made on: a predicate of the field's own object
        for (AbstractCall call : calls) {
          if (call.getExpression() != null && texts.contains(call.getExpression())
                  && calls.stream().noneMatch(other -> other.getExpression() != null && other.getExpression().equals(call.getString()))) {
            return true;
          }
        }
        // The field compared as it is, no call made on it in the condition (RM may give the name a call is made on as a
        // name too)
        for (LeafExpression variable : condition.getVariables()) {
          if (texts.contains(variable.getString())
                  && calls.stream().noneMatch(call -> call.getExpression() != null && texts.contains(call.getExpression()))) {
            return true;
          }
        }
      }
    }
    return false;
  }

  /**
   * The locals the statements read (see {@link #localsRead}), and the ones the definitions reaching those reads read: the
   * values the code works on, as the object a local is cast from
   */
  private Set<VariableDeclaration> valuesRead(SrcDst srcDst, String path, List<AbstractStatement> statements) {
    Set<VariableDeclaration> values = Collections.newSetFromMap(new IdentityHashMap<>());
    for (AbstractStatement statement : statements) {
      for (VariableDeclaration local : localsRead(srcDst, path, List.of(statement))) {
        values.add(local);
        for (AbstractStatement definition : flow.definitionsReaching(srcDst, statement, local)) {
          values.addAll(localsRead(srcDst, path, List.of(definition)));
        }
      }
    }
    return values;
  }

  /**
   * The definitions of the locals the conditions holding the statement read (see StatementFlow#definitionsReaching), printed
   * whole with the headers and the ends of the statements holding them: where the values deciding whether the statement
   * runs come from.
   */
  List<AbstractStatement> conditionDefinitions(SrcDst srcDst, String path, AbstractStatement statement) {
    List<AbstractStatement> definitions = new ArrayList<>();
    for (CompositeStatementObject holder = statement.getParent(); holder != null; holder = holder.getParent()) {
      if (!StatementFlow.DECIDING.contains(holder.getLocationInfo().getCodeElementType())) {
        continue;
      }
      for (VariableDeclaration local : localsRead(srcDst, path, List.of(holder))) {
        for (AbstractStatement definition : flow.definitionsReaching(srcDst, holder, local)) {
          if (definitions.stream().noneMatch(known -> known == definition)) {
            definitions.add(definition);
          }
        }
      }
    }
    return definitions;
  }

  // The statement whole, with the headers and the ends of the statements holding it (a catch clause with the start of its
  // try), up to the body of its member or lambda, which the code around them shows
  private static List<int[]> pathParts(AbstractStatement statement) {
    List<int[]> parts = new ArrayList<>();
    LocationInfo location = statement.getLocationInfo();
    parts.add(statement instanceof CompositeStatementObject composite ? header(composite)
            : new int[]{location.getStartOffset(), location.getEndOffset() - 1});
    for (AbstractStatement holder = statement; holder != null && holder.getParent() != null; holder = holder.getParent()) {
      if (holder instanceof CompositeStatementObject composite) {
        parts.add(header(composite));
        parts.addAll(closing(composite));
        if (composite.getTryContainer() != null && composite.getTryContainer().isPresent()) {
          int tryStart = composite.getTryContainer().get().getLocationInfo().getStartOffset();
          parts.add(new int[]{tryStart, tryStart});
        }
      }
    }
    return parts;
  }

  /**
   * The readers outside the window the definitions within it reach (see DataFlow#readersReached): where the values the
   * window gives its locals go. A leaf reader reads whole; a composite one by its header, its end and the statements of
   * it giving the local another value, as the fallback of an if.
   */
  private List<int[]> readerParts(SrcDst srcDst, String path, Tree window) {
    List<int[]> parts = new ArrayList<>();
    int start = window.getPos();
    int end = window.getEndPos();
    for (Unit unit : index.units(srcDst, path)) {
      AbstractStatement definition = unit.statement();
      if (definition == null || unit.location().getStartOffset() < start || end < unit.location().getEndOffset()) {
        continue;
      }
      for (VariableDeclaration local : localsWritten(definition)) {
        parts.addAll(readerParts(definition, local, start, end));
      }
    }
    // The statement holding the window gives a local the value the window lies in, as a stream mapped by a changed lambda
    // into the keys a later call walks: the readers of that local are where the window's code goes too
    AbstractStatement holding = index.statementHolding(srcDst, path, window);
    if (holding != null && (holding.getLocationInfo().getStartOffset() < start || end < holding.getLocationInfo().getEndOffset())) {
      for (VariableDeclaration local : StatementFlow.localsHolding(holding, start, end)) {
        parts.addAll(readerParts(holding, local, start, end));
      }
    }
    return parts;
  }

  // The readers outside the window that the definition of the local reaches, a composite one by its header, its end and
  // the statements of it giving the local another value
  private List<int[]> readerParts(AbstractStatement definition, VariableDeclaration local, int start, int end) {
    List<int[]> parts = new ArrayList<>();
    for (AbstractStatement reader : flow.readersReached(definition, local)) {
      LocationInfo location = reader.getLocationInfo();
      if (start <= location.getStartOffset() && location.getEndOffset() <= end) {
        continue;
      }
      parts.addAll(pathParts(reader));
      if (reader instanceof CompositeStatementObject composite) {
        parts.addAll(closing(composite));
        for (AbstractStatement within : composite.getAllStatements()) {
          if (!(within instanceof CompositeStatementObject) && DataFlow.writes(within, local)) {
            parts.addAll(pathParts(within));
          }
        }
      }
    }
    return parts;
  }

  // The locals the code of the statement itself gives a value: the ones it declares with an initializer or assigns
  private static List<VariableDeclaration> localsWritten(AbstractStatement statement) {
    List<VariableDeclaration> locals = new ArrayList<>();
    List<AbstractCodeFragment> fragments = statement instanceof CompositeStatementObject composite
            ? new ArrayList<>(composite.getExpressions()) : List.of(statement);
    for (AbstractCodeFragment fragment : fragments) {
      for (VariableDeclaration declared : fragment.getVariableDeclarations()) {
        if (!locals.contains(declared) && DataFlow.writes(statement, declared)) {
          locals.add(declared);
        }
      }
      for (LeafExpression assignment : fragment.getAssignments()) {
        for (LeafExpression variable : fragment.getVariables()) {
          if (variable.getLocationInfo().getStartOffset() != assignment.getLocationInfo().getStartOffset()) {
            continue;
          }
          VariableDeclaration local = statement.searchVariableDeclaration(variable.getString());
          if (local != null && !locals.contains(local) && DataFlow.writes(statement, local)) {
            locals.add(local);
          }
        }
      }
    }
    return locals;
  }

  /**
   * The code deciding whether and how often the code at the tree runs within the body it lies in (its member, or the
   * lambda it lies in), as ranges of offsets, both ends included: the headers and the ends of the conditionals, the
   * loops and the catch clauses holding it (a catch clause with the start of its try, a branch of an if by the lines its
   * block starts and ends on, which tell the other branch, an else-if branch by its own condition), the case labels it
   * runs on, and its guards (see {@link #guardParts}); the condition of the if whose branch the tree is (or lies in); the
   * start of the try and its catch and finally clauses, whole, when the tree holds a throw the targets add within its
   * body; and the signature of the member (or the header of the lambda) declaring a parameter the tree reads (see
   * {@link #parameterHeaders}). None for code of no body, nor for a member, whose class the code around it does not run.
   * The bodies of the lambdas and anonymous classes within that code are left out but their first and last lines, as they
   * run apart from it.
   */
  Node.Enclosing controlParts(SrcDst srcDst, String path, Tree tree, List<int[]> targets) {
    AbstractStatement statement = index.statementHolding(srcDst, path, tree);
    // A member (of an anonymous or a local class) is a body of its own, which the code around its class does not run
    UMLOperation member = innermost(index.operations(srcDst, path), tree, UMLOperation::getLocationInfo, false);
    if (statement == null || member != null && !member.getLocationInfo().subsumes(statement.getLocationInfo())
            || index.owners(srcDst, path).stream().anyMatch(owner -> isDeclaredBy(tree, owner.getLocationInfo()))) {
      return new Node.Enclosing(-1, -1, List.of(), List.of());
    }
    List<AbstractStatement> windowStatements = windowStatements(srcDst, path, tree, statement);
    List<int[]> parts = new ArrayList<>(guardParts(srcDst, path, statement, targets, valuesRead(srcDst, path, windowStatements),
            fieldsUsed(srcDst, path, windowStatements)));
    parts.addAll(readerParts(srcDst, path, tree));
    parts.addAll(parameterHeaders(srcDst, path, tree, localsRead(srcDst, path, windowStatements)));
    // A throw the changes add leaves to the catch clauses of the innermost try holding it, which tell what becomes of it
    // (logged, wrapped, retried, swallowed) where a reviewer would otherwise take it to leave the member
    List<AbstractStatement> addedThrows = windowStatements.stream()
            .filter(windowStatement -> windowStatement.getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.THROW_STATEMENT
                    && targets.stream().anyMatch(target -> target[0] < windowStatement.getLocationInfo().getEndOffset()
                    && windowStatement.getLocationInfo().getStartOffset() < target[1]))
            .toList();
    boolean handled = false;
    // A window within the body of the statement holding it, as the else branch of an if, runs under that statement as the
    // code of any other statement holding it does: the condition choosing the branch reads with it, not only its
    // `} else {` line, which tells only that some other condition did not hold
    boolean inBody = statement instanceof CompositeStatementObject composite && composite.getLocationInfo().getStartOffset() < tree.getPos()
            && header(composite)[1] < tree.getPos();
    AbstractStatement child = inBody ? ((CompositeStatementObject) statement).getStatements().stream()
            .filter(inner -> inner.getLocationInfo().getStartOffset() <= tree.getPos() && tree.getEndPos() <= inner.getLocationInfo().getEndOffset())
            .findFirst().orElse(null) : statement;
    for (CompositeStatementObject holder = inBody ? (CompositeStatementObject) statement : statement.getParent(); holder != null;
         child = holder, holder = holder.getParent()) {
      LocationInfo location = holder.getLocationInfo();
      LocationInfo.CodeElementType type = location.getCodeElementType();
      if (!handled && holder instanceof TryStatementObject tryStatement && !tryStatement.getCatchClauses().isEmpty()
              && addedThrows.stream().anyMatch(thrown -> location.subsumes(thrown.getLocationInfo()))) {
        handled = true;
        parts.add(new int[]{location.getStartOffset(), location.getStartOffset()});
        List<AbstractStatement> handlers = new ArrayList<>(tryStatement.getCatchClauses());
        if (tryStatement.getFinallyClause() != null) {
          handlers.add(tryStatement.getFinallyClause());
        }
        for (AbstractStatement handler : handlers) {
          parts.add(new int[]{handler.getLocationInfo().getStartOffset(), handler.getLocationInfo().getEndOffset() - 1});
        }
        // The handlers decide what becomes of the throw by their conditions, on what the locals they read hold when the
        // throw leaves: the definitions reaching the throw (see StatementFlow#definitionsAt), not those of the other
        // paths of the try. A catch falling back to another send `if (needRetry)` reads with `boolean needRetry =
        // true;`, which the new throw of the else branch leaves with, and not with the `needRetry = false;` of the
        // branch it does not run (rocketmq_8964); a reviewer would otherwise see the fallback without knowing whether
        // the new failure takes it
        List<AbstractStatement> deciding = new ArrayList<>();
        for (AbstractStatement handler : handlers) {
          if (handler instanceof CompositeStatementObject composite) {
            composite.getInnerNodes().stream().filter(inner -> StatementFlow.DECIDING.contains(inner.getLocationInfo().getCodeElementType()))
                    .forEach(deciding::add);
          }
        }
        Set<VariableDeclaration> read = deciding.isEmpty() ? Set.of() : localsRead(srcDst, path, deciding);
        for (AbstractStatement thrown : addedThrows) {
          if (!location.subsumes(thrown.getLocationInfo())) {
            continue;
          }
          for (VariableDeclaration local : read) {
            for (AbstractStatement definition : flow.definitionsAt(thrown, local)) {
              parts.addAll(pathParts(definition));
            }
          }
        }
      }
      boolean branch = type == LocationInfo.CodeElementType.BLOCK && holder.getParent() != null
              && holder.getParent().getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.IF_STATEMENT;
      // An else-if branch reads by its own condition, which its line shows to be one of a chain: the conditions of the
      // branches before it only tell they did not hold
      boolean elseIf = type == LocationInfo.CodeElementType.IF_STATEMENT && holder.getStatements().size() == 2
              && child != null && holder.getStatements().get(1) == child
              && child.getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.IF_STATEMENT;
      if (elseIf) {
        continue;
      }
      if (StatementFlow.DECIDING.contains(type) || branch) {
        parts.add(header(holder));
        parts.addAll(closing(holder));
      }
      if (holder.getTryContainer() != null && holder.getTryContainer().isPresent()) {
        int tryStart = holder.getTryContainer().get().getLocationInfo().getStartOffset();
        parts.add(new int[]{tryStart, tryStart});
      }
      if (type == LocationInfo.CodeElementType.SWITCH_STATEMENT) {
        List<AbstractStatement> siblings = holder.getStatements();
        int index = siblings.indexOf(child);
        while (index > 0 && siblings.get(index).getLocationInfo().getCodeElementType() != LocationInfo.CodeElementType.SWITCH_CASE) {
          index--;
        }
        while (index >= 0 && siblings.get(index).getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.SWITCH_CASE) {
          LocationInfo label = siblings.get(index).getLocationInfo();
          parts.add(new int[]{label.getStartOffset(), label.getEndOffset() - 1});
          index--;
        }
      }
    }
    return new Node.Enclosing(-1, -1, parts, laterBodiesWithin(srcDst, path, parts));
  }

  // The statements within the window, and the statement holding it, which runs it, as the call taking a lambda the window
  // lies in
  private List<AbstractStatement> windowStatements(SrcDst srcDst, String path, Tree tree, AbstractStatement statement) {
    List<AbstractStatement> windowStatements = new ArrayList<>();
    for (Unit unit : index.units(srcDst, path)) {
      if (unit.statement() != null && tree.getPos() <= unit.location().getStartOffset() && unit.location().getEndOffset() <= tree.getEndPos()) {
        windowStatements.add(unit.statement());
      }
    }
    if (windowStatements.stream().noneMatch(windowStatement -> windowStatement == statement)) {
      windowStatements.add(statement);
    }
    return windowStatements;
  }

  /**
   * The code defining the parameters the code at the tree reads (see {@link #parameterHeaders}); none for code of no
   * body. A diff prints the control lines of one revision, so the parameters the code of the other one reads, as removed
   * code, are told by it (see ControlLines#controlled).
   */
  List<int[]> parameterParts(SrcDst srcDst, String path, Tree tree) {
    AbstractStatement statement = index.statementHolding(srcDst, path, tree);
    if (statement == null) {
      return List.of();
    }
    return parameterHeaders(srcDst, path, tree, localsRead(srcDst, path, windowStatements(srcDst, path, tree, statement)));
  }

  /**
   * The signature of the member holding the code at the tree, down to the brace of its body, and its end, with the first
   * and last lines of the lambdas between it and the code (see {@link #signatureParts}); none outside a member.
   */
  List<int[]> memberSignature(SrcDst srcDst, String path, Tree tree) {
    index.ensureIndexed(srcDst, path);
    UMLOperation operation = innermost(index.operations(srcDst, path), tree, UMLOperation::getLocationInfo, false);
    return operation == null ? List.of() : signatureParts(srcDst, path, tree, operation);
  }

  // The signature of the operation down to its body (see RMGeometry#signatureEnd), and its end (see
  // RMGeometry#closing), with the first and last lines of the lambdas within it holding the tree, which tell the code
  // there runs apart from the member, as two callbacks of one registration do
  private List<int[]> signatureParts(SrcDst srcDst, String path, Tree tree, UMLOperation operation) {
    List<int[]> parts = new ArrayList<>();
    LocationInfo location = operation.getLocationInfo();
    int signature = signatureStart(outermostWithin(tree, location), index.leadingParts(srcDst, path)).getPos();
    parts.add(new int[]{signature, signatureEnd(operation)});
    parts.addAll(closing(operation));
    for (Body lambda : index.bodies(srcDst, path)) {
      if (lambda.owner() != null && !lambda.declaration() && holds(lambda.location(), tree) && location.subsumes(lambda.owner())) {
        parts.addAll(lambdaHeader(srcDst, lambda));
      }
    }
    return parts;
  }

  // A lambda by the code before its body (see RMGeometry#headEnd), from the start of the statement holding it, which
  // tells what runs it (the gauge a callback measures, the listener a write completes), and by the line closing it (see
  // RMGeometry#closes)
  private List<int[]> lambdaHeader(SrcDst srcDst, Body lambda) {
    LocationInfo owner = lambda.owner();
    AbstractStatement holding = index.statementHolding(srcDst, owner);
    int start = holding == null ? owner.getStartOffset() : Math.min(holding.getLocationInfo().getStartOffset(), owner.getStartOffset());
    List<int[]> parts = new ArrayList<>(List.of(new int[]{start, lambda.headEnd()}));
    if (lambda.closed()) {
      parts.add(new int[]{owner.getEndOffset() - 1, owner.getEndOffset() - 1});
    }
    return parts;
  }

  /**
   * The code defining the parameters the window reads: the signature of the member declaring one, down to the brace of
   * its body, with the end of the member and the first lines of the lambdas between it and the window, or the header of
   * the lambda declaring one, with its end. A parameter is defined by the call of its member, which its signature stands
   * for: it tells the type of the parameter, that the caller gives its value, and where the window lies. Printed apart
   * from its member, as a declaration of its own (`QueryParams params`), it tells none of that and reads as one more
   * element to place.
   */
  private List<int[]> parameterHeaders(SrcDst srcDst, String path, Tree tree, Set<VariableDeclaration> read) {
    List<int[]> parts = new ArrayList<>();
    List<Body> lambdas = index.bodies(srcDst, path).stream()
            .filter(body -> body.owner() != null && !body.declaration() && holds(body.location(), tree)).toList();
    for (VariableDeclaration parameter : read) {
      LocationInfo declared = parameter.getLocationInfo();
      for (UMLOperation operation : index.operations(srcDst, path)) {
        LocationInfo location = operation.getLocationInfo();
        if (!holds(location, tree) || operation.getParameterDeclarationList().stream().noneMatch(declaration -> declaration == parameter)) {
          continue;
        }
        parts.addAll(signatureParts(srcDst, path, tree, operation));
      }
      for (Body lambda : lambdas) {
        LocationInfo owner = lambda.owner();
        if (owner.subsumes(declared) && !lambda.location().subsumes(declared)) {
          parts.addAll(lambdaHeader(srcDst, lambda));
        }
      }
    }
    return parts;
  }
}
