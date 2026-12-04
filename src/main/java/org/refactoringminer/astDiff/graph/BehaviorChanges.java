package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import javax.annotation.Nullable;

/**
 * Whether a change alters what the users of the code get: the behavior of an operation, the value of a field, the steps of
 * a field a member keeps as they were, and whether an operation is new to its class.
 */
final class BehaviorChanges {
  private final UMLModelDiff modelDiff;
  private final RMIndex rmIndex;
  private final RMLinks rmLinks;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final MemberUsageFinder memberUsageFinder;
  private final LogStatements logStatements;
  private final ValueRelays valueRelays;
  private final CodeTrees codeTrees;
  private final ChangeLocator locator;
  private final EditSemantics edits;

  BehaviorChanges(UMLModelDiff modelDiff, RMIndex rmIndex, RMLinks rmLinks, ReceiverTypeResolver receiverTypeResolver,
          MemberUsageFinder memberUsageFinder, LogStatements logStatements, ValueRelays valueRelays,
          CodeTrees codeTrees, ChangeLocator locator, EditSemantics edits) {
    this.modelDiff = modelDiff;
    this.rmIndex = rmIndex;
    this.rmLinks = rmLinks;
    this.receiverTypeResolver = receiverTypeResolver;
    this.memberUsageFinder = memberUsageFinder;
    this.logStatements = logStatements;
    this.valueRelays = valueRelays;
    this.codeTrees = codeTrees;
    this.locator = locator;
    this.edits = edits;
  }

  // Whether the write of the field at the location, an increment or a decrement, is one its member keeps as it was
  // (stopping rules of the TODO on data and control flow, changes giving users nothing): the value it stores is the
  // field's own, one up or one down, whatever code holds it, so a member stepping the field the same way in both
  // revisions, as RM matches the member, stores what it stored. The same way is the same steps, each by its operator
  // (a prefix and a postfix step store the same value, JLS 15.14.2, 15.15.1) in a statement nested in composite
  // statements of the same kinds: the readers of the field get nothing new, though a change rewrites the statement
  // holding the step, as pop of es_113613 keeps `--size` in `int value = stack.get(--size);` where it read
  // `return stack[--size];` and push keeps the increment in `stack.resize(++size);` where it read
  // `stack[size++] = v;`. Taken for writes, they made IntStack#size() and every reader of the size a usage of both,
  // and tied pop and push to the readers' chapter, away from the rest of IntStack. An assignment stores the value of
  // its expression, which code of the same text may compute otherwise, so it is no step kept here
  // TODO: whether a step runs is told by the kinds of the composite statements holding it alone: their conditions and
  //  the exits before the step are not compared. A change rewriting the statement of a step and also the condition of
  //  the if holding it (`if (a) stack[size++] = v;` to `if (b) stack.set(size++, v);`), or adding a return or a throw
  //  before it, changes when the field is stepped, yet the step reads as kept, so the readers of the field are no usages
  //  of the change and no change reading the field names it (the edited condition writes nothing, so nothing else
  //  relates them); a reviewer then judges when the count grows without the code depending on it. No case of the
  //  oracle shows it. Ideal: a step reads as kept only where it runs as it did, the composite statements holding it
  //  mapped by RM with their conditions as they were and no exit before it changed (see ControlFlow#checkExitsOf)
  boolean keepsStep(LocationInfo write, UMLAttribute field) {
    UMLAbstractClass context = rmIndex.ownerOf(SrcDst.DST, write);
    VariableDeclarationContainer member = context == null ? null : RMCode.memberOf(context, write);
    VariableDeclarationContainer before = member == null ? null : rmLinks.matchedMember(member);
    UMLAttribute fieldBefore = rmLinks.matchedAttribute(field);
    UMLAbstractClass contextBefore = before == null ? null : rmIndex.ownerOf(SrcDst.SRC, before.getLocationInfo());
    if (contextBefore == null || fieldBefore == null) {
      return false;
    }
    Map<List<String>, Integer> steps = new HashMap<>();
    if (!stepsOf(member, field, context, modelDiff.getChildModel(), steps, write)) {
      return false;
    }
    Map<List<String>, Integer> stepsBefore = new HashMap<>();
    stepsOf(before, fieldBefore, contextBefore, modelDiff.getParentModel(), stepsBefore, null);
    return steps.equals(stepsBefore);
  }

  // Counts the increments and decrements of the field in the statements of the member's body, each by its operator and
  // the kinds of the composite statements holding it; whether one of them is the step at the location, when given
  private boolean stepsOf(VariableDeclarationContainer member, UMLAttribute field, UMLAbstractClass context, UMLModel umlModel,
                          Map<List<String>, Integer> steps, @Nullable LocationInfo sought) {
    if (!(member instanceof UMLOperation operation) || operation.getBody() == null) {
      return false;
    }
    CompositeStatementObject body = operation.getBody().getCompositeStatement();
    List<AbstractStatement> statements = new ArrayList<>(body.getInnerNodes());
    body.getLeaves().forEach(leaf -> {
      if (leaf instanceof AbstractStatement statement) {
        statements.add(statement);
      }
    });
    boolean found = false;
    for (AbstractStatement statement : statements) {
      for (AbstractCodeFragment fragment : RMCode.ownCode(statement)) {
        List<LeafExpression> stepExpressions = new ArrayList<>(fragment.getPostfixExpressions());
        stepExpressions.addAll(fragment.getPrefixExpressions());
        for (LeafExpression step : stepExpressions) {
          for (LeafExpression variable : fragment.getVariables()) {
            String operator = DataFlow.stepOperator(step, variable);
            if (operator == null || !RMCode.namesField(variable, fragment, field.getName())
                    || receiverTypeResolver.resolveAccessTarget(variable, context, umlModel) != field) {
              continue;
            }
            // A step in the header of a composite statement (a condition, an updater) runs as that statement does
            List<String> key = new ArrayList<>(List.of(operator));
            if (statement instanceof CompositeStatementObject composite) {
              key.add(composite.getLocationInfo().getCodeElementType().name());
            }
            for (CompositeStatementObject parent = statement.getParent(); parent != null && parent != body; parent = parent.getParent()) {
              key.add(parent.getLocationInfo().getCodeElementType().name());
            }
            steps.merge(key, 1, Integer::sum);
            found |= step.getLocationInfo().equals(sought);
          }
        }
      }
    }
    return found;
  }

  // Whether the change of an operation changes what its callers get: code of its signature or its body, not its doc
  // comment, annotations (its own or those of its parameters), modifiers (a visibility its callers already comply with)
  // or comments, nor code that computes the same as before: a variable renamed, inlined or extracted, or a value no
  // longer kept in a removed field
  // TODO: a delegation to the body moved as it is into another member counts as a change, but for a parameter the
  //  delegation passes the old expression for (es_109236)
  boolean changesBehavior(Node change, UMLOperation operation) {
    if (edits.renamesVariable(change) || edits.restatesVariable(change) || writesRemovedField(change) || logStatements.logsOnly(change)
            || valueRelays.keepsValue(change)) {
      return false;
    }
    // A change of the other revision lies in the counterpart of the operation
    UMLOperation changed = change.getSrcDst().equals(SrcDst.DST) ? operation : change.getRM().operation();
    if (changed == null) {
      return true;
    }
    List<LocationInfo> passive = new ArrayList<>();
    if (changed.getJavadoc() != null) {
      passive.add(changed.getJavadoc().getLocationInfo());
    }
    changed.getAnnotations().forEach(annotation -> passive.add(annotation.getLocationInfo()));
    changed.getParameterDeclarationList().forEach(parameter ->
            parameter.getAnnotations().forEach(annotation -> passive.add(annotation.getLocationInfo())));
    changed.getModifiers().forEach(modifier -> passive.add(modifier.getLocationInfo()));
    changed.getComments().forEach(comment -> passive.add(comment.getLocationInfo()));
    Tree tree = change.getTree();
    return passive.stream().noneMatch(location -> location.getStartOffset() <= tree.getPos() && tree.getEndPos() <= location.getEndOffset());
  }

  // Whether a member whose changes of this revision give its callers nothing but a log line (with its doc comment or
  // annotations) changes by the code it no longer has, which only the revision before holds
  // (ChangeLocator#memberChanges gives the changes of one revision): a body emptied into a log line, as a setter made a
  // no-op that logs it is not supported (netty_14031 setEpollMode), takes away what its callers relied on. Only a log
  // line stands for code in its place; the old side of other changes giving callers nothing, as the declaration of an
  // inlined local, is no removal of behavior (rocketmq_8290 string2SocketAddress)
  boolean removesBehavior(UMLOperation operation, List<Node> changes) {
    if (changes.stream().noneMatch(logStatements::logsOnly)) {
      return false;
    }
    LocationInfo location = operation.getLocationInfo();
    Tree declaration = codeTrees.declarationTree(SrcDst.DST, location);
    return declaration != null && locator.counterpartChanges(SrcDst.DST, location.getFilePath(), declaration).stream()
            .anyMatch(change -> changesBehavior(change, operation));
  }

  // Whether the change removes a statement only assigning a field RM gives as removed a value computed without calls or
  // creations: no code reads that field any more, and computing the value had no effect of its own
  private boolean writesRemovedField(Node change) {
    if (!change.getNodeType().equals(NodeType.DELETION)) {
      return false;
    }
    AbstractStatement statement = rmIndex.statementAt(SrcDst.SRC, change.getPath(), change.getTree());
    if (statement == null || statement.getAssignments().size() != 1 || !statement.getMethodInvocations().isEmpty()
            || !statement.getCreations().isEmpty()) {
      return false;
    }
    LocationInfo assignment = statement.getAssignments().get(0).getLocationInfo();
    for (UMLAttribute attribute : rmLinks.removedAttributes()) {
      for (LeafExpression access : memberUsageFinder.findAccesses(attribute, modelDiff.getParentModel())) {
        LocationInfo written = memberUsageFinder.isWrite(access) ? memberUsageFinder.assignmentOf(access) : null;
        if (written != null && written.getFilePath().equals(change.getPath())
                && written.getStartOffset() == assignment.getStartOffset() && written.getEndOffset() == assignment.getEndOffset()) {
          return true;
        }
      }
    }
    return false;
  }

  // Whether the field (or enum constant) holds another value than it did, or is new: RM gives no field of the old
  // revision as the same, or that field has another type or initializer
  // TODO: no rule reads the annotations of a declaration: a field whose annotation installs another converter is no
  //  change for its readers, and a class literal of an annotation member value (UMLAnnotation#getMemberValuePairs)
  //  relates the annotated declaration to nothing (bazel_25259)
  boolean changesValue(UMLAttribute attribute) {
    UMLAttribute matched = rmLinks.matchedAttribute(attribute);
    if (matched == null) {
      return true;
    }
    // a type RM gives as changed (UMLAttributeDiff#isTypeChanged)
    if (attribute.getType() != null && matched.getType() != null && !attribute.getType().equals(matched.getType())) {
      return true;
    }
    AbstractExpression initializer = attribute.getVariableDeclaration().getInitializer();
    AbstractExpression matchedInitializer = matched.getVariableDeclaration().getInitializer();
    if (initializer == null || matchedInitializer == null) {
      return initializer != matchedInitializer;
    }
    return !initializer.getString().equals(matchedInitializer.getString());
  }

  // Whether the operation is new in this revision: a change adds its whole declaration, or its class did not declare it
  // before (see RMLinks#isNewOperation), as when the AST diff maps its statements as moved from removed code. A new override is
  // judged against the contract it fulfills, which a reviewer needs to see (the hashCode it refines and the removed
  // overrides now fall back to), and it runs for no caller of the template methods calling the overridden method before:
  // they ran the overridden method itself, so no code of theirs reads differently. Taking such an override for an
  // existing one hides its contract and prints those callers as if their behavior changed (es_107947 Node#transformDown)
  boolean isNewOperation(UMLOperation operation, List<Node> changes) {
    return rmLinks.isNewOperation(operation) || changes.stream().anyMatch(change -> addsWhole(change, operation));
  }

  // Whether the change adds the declaration of the operation whole, as a type added whole holds its members
  static boolean addsWhole(Node change, UMLOperation operation) {
    LocationInfo location = operation.getLocationInfo();
    return change.getNodeType().equals(NodeType.ADDITION) && change.getTree().getPos() <= location.getStartOffset()
            && location.getEndOffset() <= change.getTree().getEndPos();
  }
}
