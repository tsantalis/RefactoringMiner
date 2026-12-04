package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.TryStatementObject;

import javax.annotation.Nullable;
import java.util.*;

/**
 * Where the code RM gives opens, closes and holds other code, read from the locations RM gives of it: a header ends
 * where code of the body's own opens it, or where the code RM gives of the header ends (see headEnd), and code ends with
 * a line closing it only when no statement within it ends where it ends (see closes), as a body indented under its
 * header (Python) ends with its last statement. A tree is related to the code RM gives by its offsets (the ASTDiff
 * layer, see the TODO atop HunkNetwork).
 */
final class RMGeometry {
  private RMGeometry() {
  }


  /**
   * The last offset of the header of the code a body is the body of, as the code before the body prints it, the end
   * included: the start of the body when code of the body's own opens it before its statements (the brace opening a
   * block); otherwise the end of the code RM gives of the header (the parameters and the return type of an operation,
   * the parameters of a lambda, the condition of a statement) or the start of the code. A body indented under its header
   * (Python) starts with its first statement, whose line is no line of the header.
   */
  static int headEnd(CompositeStatementObject body, int codeStart, List<LocationInfo> heading) {
    int bodyStart = body.getLocationInfo().getStartOffset();
    List<AbstractStatement> statements = body.getStatements();
    if (statements.isEmpty() || bodyStart < statements.get(0).getLocationInfo().getStartOffset()) {
      return bodyStart;
    }
    int end = codeStart;
    for (LocationInfo part : heading) {
      if (part != null && part.getEndOffset() <= bodyStart) {
        end = Math.max(end, part.getEndOffset() - 1);
      }
    }
    return end;
  }

  // The code RM gives of the header of the operation: its parameters and its return type
  static List<LocationInfo> heading(UMLOperation operation) {
    List<LocationInfo> heading = new ArrayList<>();
    operation.getParameterDeclarationList().forEach(parameter -> heading.add(parameter.getLocationInfo()));
    UMLParameter returned = operation.getReturnParameter();
    if (returned != null && returned.getType() != null) {
      heading.add(returned.getType().getLocationInfo());
      heading.add(returned.getType().getLocationInfo());
    }
    return heading;
  }

  // The code RM gives of the header of the composite statement: its conditions, resources, declarations
  static List<LocationInfo> heading(CompositeStatementObject composite) {
    return composite.getExpressions().stream().map(AbstractCodeFragment::getLocationInfo).toList();
  }

  // The last offset of the signature of the operation before its body (see headEnd); the whole operation when it has none
  static int signatureEnd(UMLOperation operation) {
    LocationInfo location = operation.getLocationInfo();
    return operation.getBody() == null ? location.getEndOffset() - 1
            : headEnd(operation.getBody().getCompositeStatement(), location.getStartOffset(), heading(operation));
  }

  /**
   * Whether the code ends with code of its own after the statements RM gives within it, as the brace closing a block,
   * whose line tells where the code ends: no simple statement within it ends where it ends. A body indented under its
   * header (Python), or the branch of an if without braces, ends with its last statement, whose own line is no line
   * closing the code.
   */
  static boolean closes(LocationInfo code, Collection<AbstractStatement> within) {
    return within.stream().noneMatch(statement -> !(statement instanceof CompositeStatementObject)
            && statement.getLocationInfo().getEndOffset() == code.getEndOffset());
  }

  // The line closing the code, as the range of its last offset (see closes); none when the code has no code closing it
  static List<int[]> closing(LocationInfo code, Collection<AbstractStatement> within) {
    return closes(code, within) ? List.of(new int[]{code.getEndOffset() - 1, code.getEndOffset() - 1}) : List.of();
  }

  // The line closing the composite statement (see closing)
  static List<int[]> closing(CompositeStatementObject composite) {
    return closing(composite.getLocationInfo(), statementsWithin(composite));
  }

  // The line closing the operation (see closing): an operation of no body, as an abstract one, ends its signature
  static List<int[]> closing(UMLOperation operation) {
    return closing(operation.getLocationInfo(), operation.getBody() == null ? List.of()
            : operation.getBody().getCompositeStatement().getAllStatements());
  }

  // The statements RM gives within the composite statement: its own, and those of the catch clauses and the finally block
  // of a try, which RM puts next to it
  static List<AbstractStatement> statementsWithin(CompositeStatementObject composite) {
    List<AbstractStatement> within = new ArrayList<>(composite.getAllStatements());
    if (composite instanceof TryStatementObject tryStatement) {
      List<CompositeStatementObject> handlers = new ArrayList<>(tryStatement.getCatchClauses());
      if (tryStatement.getFinallyClause() != null) {
        handlers.add(tryStatement.getFinallyClause());
      }
      for (CompositeStatementObject handler : handlers) {
        within.add(handler);
        within.addAll(handler.getAllStatements());
      }
    }
    return within;
  }

  // The body of the member or the lambda holding the statement
  @Nullable
  static CompositeStatementObject topBody(AbstractStatement statement) {
    CompositeStatementObject body = statement instanceof CompositeStatementObject composite ? composite : statement.getParent();
    while (body != null && body.getParent() != null) {
      body = body.getParent();
    }
    return body;
  }

  // The code of a composite statement before its body: its condition, its resource list, the declaration of a catch
  // clause, the start of a block. The condition of a do loop follows its body, which it ends with
  static int[] header(CompositeStatementObject composite) {
    int start = composite.getLocationInfo().getStartOffset();
    int bodyStart = composite.getStatements().isEmpty() ? Integer.MAX_VALUE
            : composite.getStatements().get(0).getLocationInfo().getStartOffset();
    int headerEnd = start;
    for (AbstractCodeFragment expression : composite.getExpressions()) {
      if (expression.getLocationInfo().getStartOffset() < bodyStart) {
        headerEnd = Math.max(headerEnd, expression.getLocationInfo().getEndOffset() - 1);
      }
    }
    return new int[]{start, headerEnd};
  }

  static boolean sameRange(LocationInfo location, LocationInfo other) {
    return location.getStartOffset() == other.getStartOffset() && location.getEndOffset() == other.getEndOffset();
  }

  static boolean holdsStrictly(LocationInfo location, int start, int end) {
    return location.getStartOffset() <= start && end <= location.getEndOffset()
            && (location.getStartOffset() != start || location.getEndOffset() != end);
  }


  // The part of the code a declaration starts at, after its doc comment and annotations; the code itself when it starts
  // with neither, as a statement, whose first child may start after it (the first argument of super(...))
  static Tree signatureStart(Tree tree, List<LocationInfo> leading) {
    for (int i = 0; i < tree.getChildren().size(); i++) {
      Tree child = tree.getChildren().get(i);
      if (leading.stream().noneMatch(part -> holds(part, child))) {
        return i == 0 ? tree : child;
      }
    }
    return tree;
  }

  static boolean holds(Tree tree, LocationInfo location) {
    return tree.getPos() <= location.getStartOffset() && location.getEndOffset() <= tree.getEndPos();
  }

  // The element whose location holds the tree most closely; when strict, one the tree is not the outermost code of
  @Nullable
  static <T> T innermost(List<T> elements, Tree tree, java.util.function.Function<T, LocationInfo> location,
                         boolean strict) {
    T innermost = null;
    for (T element : elements) {
      LocationInfo elementLocation = location.apply(element);
      if (holds(elementLocation, tree) && !(strict && isDeclaredBy(tree, elementLocation))
              && (innermost == null || location.apply(innermost).subsumes(elementLocation))) {
        innermost = element;
      }
    }
    return innermost;
  }

  static boolean holds(LocationInfo location, Tree tree) {
    return location.getStartOffset() <= tree.getPos() && tree.getEndPos() <= location.getEndOffset();
  }

  // Whether the tree is the outermost code within the location
  static boolean isDeclaredBy(Tree tree, LocationInfo location) {
    return holds(location, tree) && (tree.getParent() == null || !holds(location, tree.getParent()));
  }

  static Tree outermostWithin(Tree tree, LocationInfo location) {
    Tree outermost = tree;
    while (outermost.getParent() != null && holds(location, outermost.getParent())) {
      outermost = outermost.getParent();
    }
    return outermost;
  }
}
