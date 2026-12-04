package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.CreationReference;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.MethodReference;
import gr.uom.java.xmi.decomposition.VariableDeclaration;

import java.util.*;
import org.refactoringminer.astDiff.graph.RMIndex.Unit;
import static org.refactoringminer.astDiff.graph.RMGeometry.*;

/**
 * How values move between the statements RM gives of a body: the readers a definition of a local reaches and the
 * definitions reaching a reader (see DataFlow), kept as they are asked again for each usage and diff printed; the
 * locals the code at a tree gives its value; whether code lies in a condition; and whether a call keeps its result in a
 * local or takes code as an argument.
 *
 * <h2>Not represented by RM</h2>
 * <ul>
 *   <li>The arguments of a call, which RM gives as text only: a lambda or a method reference is an argument of the
 *   innermost call or creation RM gives holding it (see takesCode).</li>
 * </ul>
 */
class StatementFlow {
  private final RMIndex index;

  StatementFlow(RMIndex index) {
    this.index = index;
  }


  // The readers each definition of a local reaches, and the definitions reaching each reader (see DataFlow), kept as
  // they are asked for each usage and diff printed
  private final Map<AbstractStatement, Map<VariableDeclaration, List<AbstractStatement>>> reachedReaders = new IdentityHashMap<>();
  private final Map<AbstractStatement, Map<VariableDeclaration, List<AbstractStatement>>> reachingDefinitions = new IdentityHashMap<>();

  List<AbstractStatement> readersReached(AbstractStatement definition, VariableDeclaration local) {
    return reachedReaders.computeIfAbsent(definition, key -> new IdentityHashMap<>())
            .computeIfAbsent(local, key -> DataFlow.readersReached(definition, local));
  }

  // The definitions of the local in the body holding the reader (its member, or its lambda) that reach it
  /**
   * The definitions of the local reaching the statement, which need not read it (see DataFlow#statementsReached): the
   * values the local may hold when the statement runs, as when a throw leaves to the catch clause reading it.
   */
  List<AbstractStatement> definitionsAt(AbstractStatement statement, VariableDeclaration local) {
    CompositeStatementObject body = statement instanceof CompositeStatementObject composite ? composite : statement.getParent();
    while (body != null && body.getParent() != null) {
      body = body.getParent();
    }
    List<AbstractStatement> definitions = new ArrayList<>();
    for (AbstractStatement candidate : body == null ? List.<AbstractStatement>of() : body.getAllStatements()) {
      if (candidate != statement && DataFlow.writes(candidate, local) && DataFlow.statementsReached(candidate, local).contains(statement)) {
        definitions.add(candidate);
      }
    }
    return definitions;
  }

  List<AbstractStatement> definitionsReaching(AbstractStatement reader, VariableDeclaration local) {
    return reachingDefinitions.computeIfAbsent(reader, key -> new IdentityHashMap<>()).computeIfAbsent(local, key -> {
      CompositeStatementObject body = reader instanceof CompositeStatementObject composite ? composite : reader.getParent();
      while (body != null && body.getParent() != null) {
        body = body.getParent();
      }
      List<AbstractStatement> definitions = new ArrayList<>();
      for (AbstractStatement statement : body == null ? List.<AbstractStatement>of() : body.getAllStatements()) {
        if (DataFlow.writes(statement, local) && readersReached(statement, local).stream().anyMatch(reached -> reached == reader)) {
          definitions.add(statement);
        }
      }
      return definitions;
    });
  }

  // TODO: a parameter of a lambda holding the reader has no definition in the member and is taken for a local captured
  //  from outside it, so every write of its name in the member reaches the read, a later one included (es_123438)
  /**
   * The definitions of the local reaching its read by the reader (see {@link #definitionsReaching}), or, for a local a
   * lambda or an anonymous class of the reader captures, its definitions in the body declaring it, those of its lambdas
   * and anonymous classes included: the code captured runs when it is called, not where it lies, so any of them may give
   * the value it reads, as the shard generations a failure handler passes on, computed before the listeners are built
   * (stage 5 of the TODO on data and control flow in HunkNetwork). A language requiring a captured local to be
   * effectively final (Java) has no write of it after its definition nor in the code capturing it; others (Kotlin,
   * TypeScript, Python) do. A parameter captured has no definition of its member.
   */
  List<AbstractStatement> definitionsReaching(SrcDst srcDst, AbstractStatement reader, VariableDeclaration local) {
    List<AbstractStatement> definitions = definitionsReaching(reader, local);
    if (!definitions.isEmpty()) {
      return definitions;
    }
    CompositeStatementObject body = topBody(reader);
    boolean declaredOutside = body != null && !body.getLocationInfo().subsumes(local.getLocationInfo());
    // A local read only within a lambda or an anonymous class of the reader, which its own code does not read
    if (!declaredOutside && DataFlow.reads(reader, local)) {
      return definitions;
    }
    AbstractStatement declaring = index.statementHolding(srcDst, local.getLocationInfo().getFilePath(), local.getLocationInfo());
    CompositeStatementObject declaringBody = declaring == null ? null : topBody(declaring);
    if (declaringBody == null) {
      return definitions;
    }
    List<AbstractStatement> captured = new ArrayList<>();
    String path = local.getLocationInfo().getFilePath();
    index.ensureIndexed(srcDst, path);
    LocationInfo declaringLocation = declaringBody.getLocationInfo();
    for (Unit unit : index.units(srcDst, path)) {
      AbstractStatement statement = unit.statement();
      // A local of a lambda or an anonymous class of the same name hides the local captured
      VariableDeclaration named = statement == null ? null : statement.searchVariableDeclaration(local.getVariableName());
      if (statement != null && declaringLocation.subsumes(unit.location()) && (named == null || named == local)
              && DataFlow.writes(statement, local)) {
        captured.add(statement);
      }
    }
    captured.sort(Comparator.comparingInt(statement -> statement.getLocationInfo().getStartOffset()));
    return captured;
  }

  /**
   * The locals the simple statement holding the tree declares with an initializer the tree lies in: the code of the tree
   * makes the value they hold, as a changed lambda mapping the stream a declaration collects.
   */
  List<VariableDeclaration> valueLocals(SrcDst srcDst, String path, Tree tree) {
    AbstractStatement holding = index.statementHolding(srcDst, path, tree);
    return holding == null ? List.of() : localsHolding(holding, tree.getPos(), tree.getEndPos());
  }

  static List<VariableDeclaration> localsHolding(AbstractStatement statement, int start, int end) {
    if (statement instanceof CompositeStatementObject) {
      return List.of();
    }
    List<VariableDeclaration> locals = new ArrayList<>();
    for (VariableDeclaration local : statement.getVariableDeclarations()) {
      LocationInfo value = local.getInitializer() == null ? null : local.getInitializer().getLocationInfo();
      if (value != null && value.getStartOffset() <= start && end <= value.getEndOffset()) {
        locals.add(local);
      }
    }
    return locals;
  }

  /**
   * Whether the code at the location lies in the condition of a statement deciding which code runs or how often: an
   * if, a switch, a loop, a catch clause.
   */
  boolean isInCondition(SrcDst srcDst, String path, LocationInfo location) {
    AbstractStatement statement = index.statementHolding(srcDst, path, location);
    return statement instanceof CompositeStatementObject composite && DECIDING.contains(composite.getLocationInfo().getCodeElementType())
            && composite.getExpressions().stream().anyMatch(expression -> expression.getLocationInfo().subsumes(location));
  }

  /**
   * Whether the call takes code as an argument, a lambda or a method or creation reference, which the method it calls
   * runs: code of the caller's own that it runs, as the assertions a retrying assertion runs until they hold. The code is
   * an argument of the call when it lies in the call and no other call or creation RM gives within the call holds it, as
   * RM gives the arguments of a call as text only.
   */
  boolean takesCode(SrcDst srcDst, String path, AbstractCall call) {
    LocationInfo location = call.getLocationInfo();
    AbstractStatement statement = index.statementHolding(srcDst, path, location);
    if (statement == null) {
      return false;
    }
    List<AbstractCodeFragment> fragments = statement instanceof CompositeStatementObject composite
            ? new ArrayList<>(composite.getExpressions()) : List.of(statement);
    for (AbstractCodeFragment fragment : fragments) {
      List<LocationInfo> code = new ArrayList<>();
      List<LocationInfo> calls = new ArrayList<>();
      fragment.getLambdas().forEach(lambda -> code.add(lambda.getLocationInfo()));
      for (AbstractCall invocation : fragment.getMethodInvocations()) {
        (invocation instanceof MethodReference || invocation instanceof CreationReference ? code : calls).add(invocation.getLocationInfo());
      }
      fragment.getCreations().forEach(creation -> calls.add(creation.getLocationInfo()));
      for (LocationInfo argument : code) {
        if (!location.subsumes(argument) || sameRange(location, argument)) {
          continue;
        }
        boolean nested = calls.stream().anyMatch(other -> location.subsumes(other) && !sameRange(location, other)
                && other.subsumes(argument) && !sameRange(other, argument));
        if (!nested) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * Whether the code keeps the result of the call in a local: the call is the initializer of a variable the statement
   * declares (a try resource included), or the value assigned to one.
   */
  boolean keptInLocal(SrcDst srcDst, String path, LocationInfo call) {
    AbstractStatement statement = index.statementHolding(srcDst, path, call);
    if (statement == null) {
      return false;
    }
    List<AbstractCodeFragment> fragments = new ArrayList<>(List.of(statement));
    if (statement instanceof CompositeStatementObject composite) {
      fragments.addAll(composite.getExpressions());
    }
    for (AbstractCodeFragment fragment : fragments) {
      for (VariableDeclaration declared : fragment.getVariableDeclarations()) {
        if (declared.getInitializer() != null && declared.getInitializer().getLocationInfo().getStartOffset() == call.getStartOffset()
                && declared.getInitializer().getLocationInfo().getEndOffset() == call.getEndOffset()) {
          return true;
        }
      }
      for (LeafExpression assignment : fragment.getAssignments()) {
        LocationInfo assigned = assignment.getLocationInfo();
        if (assigned.getEndOffset() == call.getEndOffset() && assigned.getStartOffset() < call.getStartOffset()) {
          return true;
        }
      }
    }
    return false;
  }

  static final Set<LocationInfo.CodeElementType> DECIDING = EnumSet.of(LocationInfo.CodeElementType.IF_STATEMENT,
          LocationInfo.CodeElementType.SWITCH_STATEMENT, LocationInfo.CodeElementType.WHEN_STATEMENT,
          LocationInfo.CodeElementType.CATCH_CLAUSE, LocationInfo.CodeElementType.FOR_STATEMENT,
          LocationInfo.CodeElementType.ENHANCED_FOR_STATEMENT, LocationInfo.CodeElementType.WHILE_STATEMENT,
          LocationInfo.CodeElementType.DO_STATEMENT);
}
