package org.refactoringminer.astDiff.graph.cluster.representation;

import gr.uom.java.xmi.LocationInfo;
import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.graph.*;
import org.refactoringminer.astDiff.graph.cluster.traverse.NarrativeElement;
import gr.uom.java.xmi.UMLModifier;
import gr.uom.java.xmi.UMLOperation;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.IntStream;
import java.util.stream.Stream;

// The window of a side of a diff: where it starts and ends in the code holding the changes, and its lines bearing on
// no change, read as ...
final class ContextWindow {
  // Whether the changes of the method the context declares lie only in its modifiers, as RM gives them, which change who
  // may call or override it, not what its body runs (see BehaviorChanges#changesBehavior): its body then bears on none of
  // them and reads as ..., its header and closing line around it. Printed whole, a body reads as part of the change, and
  // a reviewer, a small model above all, searches the 22 lines of the deallocate netty_14291 makes private for an edit
  // that is not there. A method the revision makes or keeps synchronized keeps its body, which is what runs under the lock.
  // A side holding no change, as the revision before of a method made static, leaves the body to the side holding them:
  // a line both revisions hold is left out only when both sides leave it out
  private static boolean changesModifiersOnly(Node context, Set<Node> changes) {
    UMLOperation operation = context.getRM().declaredOperation();
    if (operation == null || operation.isSynchronized()) {
      return false;
    }
    return changes.stream().allMatch(change -> operation.getModifiers().stream().map(UMLModifier::getLocationInfo)
            .anyMatch(location -> location.getStartOffset() <= change.getTree().getPos()
                    && change.getTree().getEndPos() <= location.getEndOffset()));
  }

  // A body is printed from the start of the code it is the body of, as its header (a signature, a condition, a resource
  // list) cut at the line of its brace reads as broken code, unless it is printed as it is (see RMInfo#bodyFrom). An
  // expression is printed with the rest of the simple statement it is in, as a chain cut at its lines reads as broken
  // code too. Within that window the lines bearing on no change are left out, as in a usage (see hideApartBodies,
  // hideOtherItems, hideUnrelatedCode): an agent reads the change with what it relies on and what relies on it, and is
  // not handed the rest of a long member or list to tell from it
  // The blocks of a member changed in place read apart from its other blocks (see NarrativeElement#isBlock) keep the frame
  // of the member and the definitions of what they read, but not the code their writes reach, which the other blocks
  // print: a write of the response early in processRequest of rocketmq_9048 reaches nearly every later statement, so
  // each block would print the 450 lines of the member around its few changes
  static DiffSide contextSide(Node context, Set<Node> changes, boolean block) {
    DiffSide side = contextSide(context, changes, block ? Stream.<int[]>empty() : null);
    side.block = block;
    return side;
  }

  static DiffSide contextSide(Node context, Set<Node> changes, @Nullable Stream<int[]> effectParts) {
    String content = context.getFileContent();
    TreeUtilFunctions.LineRange range = TreeUtilFunctions.getLineRange(context.getTree(), content);
    RMInfo rm = context.getRM();
    if (!rm.body()) {
      Tree statement = rm.simpleStatement();
      if (statement == null) {
        // A changed condition of an if whose branch leaves on every path decides the code after it too, which runs
        // instead of the branch as an else would
        int elseEnd = context.getImplicitElseEnd();
        if (elseEnd >= 0 && changes.stream().anyMatch(change -> context.getConditions().stream()
                .anyMatch(condition -> change.getTree().getPos() < condition.getEndOffset()
                        && condition.getStartOffset() < change.getTree().getEndPos()))) {
          return new DiffSide(context, changes, range.startLine(), Math.max(range.endLine(), FileLines.lineAt(content, elseEnd)));
        }
        Node.Chain chain = context.getChain();
        if (chain != null) {
          DiffSide side = chainSide(context, changes, chain, range);
          if (side != null) {
            return side;
          }
        }
        DiffSide side = new DiffSide(context, changes);
        if (changesModifiersOnly(context, changes)) {
          hideUnrelated(side, context.getTree(), DiffBuilder.headerBottom(context), closingLine(context.getTree(), content), changes);
        }
        hideOtherItems(side, context.getTree(), changes);
        return side;
      }

      TreeUtilFunctions.LineRange statementRange = TreeUtilFunctions.getLineRange(statement, content);
      DiffSide side = new DiffSide(context, changes, Math.min(statementRange.startLine(), range.startLine()),
              Math.max(statementRange.endLine(), range.endLine()));
      // Within a statement, what runs apart is what bears on no change: the bodies of its lambdas and anonymous classes
      if (!context.getApartBodies(statement).isEmpty()) {
        hideUnrelated(side, statement, side.top, side.bottom, changes);
      }
      hideOtherItems(side, statement, changes);
      return side;
    }
    if (rm.bodyFrom() == null) {
      return new DiffSide(context, changes);
    }

    int headerStart = TreeUtilFunctions.getLineRange(rm.bodyFrom(), content).startLine();
    DiffSide side = new DiffSide(context, changes, Math.min(headerStart, range.startLine()), range.endLine());
    // TODO: the effect slice runs for a member-body window only; a statement window leaves out the later statements of
    //  its member reading what its changes write, and the object holding what they write (rocketmq_9197)
    if (context.isMemberBody()) {
      // The body keeps the signature and the lines down to its brace, and its end, the code the changes affect and the
      // definitions of what they read
      hideUnrelated(side, context.getTree(), range.startLine(), closingLine(context.getTree(), content), changes);
      List<Tree> targets = changes.stream().map(Node::getTree).toList();
      List<int[]> effects = effectParts != null ? effectParts.toList() : context.getEffectParts(targets);
      List<int[]> definitions = new ArrayList<>(context.getDefinitionParts(targets));
      // The checks of a test the changes affect read with what they compare (see Slices#checkDefinitionParts)
      // TODO: outside a test, a statement the changes reach reads without the definitions of the other locals it
      //  combines with the changed value (the argument slices of the TODO on data and control flow in HunkNetwork,
      //  es_105994)
      if (!effects.isEmpty() && LanguageKnowledge.isTest(context.getPath())) {
        definitions.addAll(context.getCheckDefinitionParts(effects));
      }
      for (int[] part : Stream.concat(effects.stream(), definitions.stream()).toList()) {
        FileLines.span(content, part[0], part[1]).forEach(side.hidden::remove);
      }
    }
    return side;
  }

  // A chain of ifs reads by the cases its changes lie in (see PrintedParts#chainAt): each such case whole, from its if
  // to the else holding the next case, the headers of the cases next to it, which tell where it stands among the
  // others, and the first and last lines of the chain; the other cases read as `...`. A case added, removed or decided
  // anew (a change of its header) also reads with where the code the values no case takes run starts, the first
  // statement of the else ending the chain or, with none and every case leaving, of the code after the chain, as that
  // is where the values of a removed case now go and where those of an added or widened case went before: the RowExec
  // case removed from the 25 cases of LocalExecutionPlanner#plan (es_117133) read with every other case and without the
  // throw a RowExec now reaches, which read as `...`; the VERSION added to the BytesRef case of dataTypeToString
  // (es_104911) reads with the throw of an illegal type VERSION reached before. RM nests each else if in the else of
  // the case before, so a removed case is a tree holding every case after it, which a window of the changes' trees
  // prints whole. Null when a change lies in no case
  // TODO: the fallthrough of a chain of checks each leaving by a throw is the rest of the member, which tells nothing of an
  //  edited check, yet its first statement prints (es_123926 in chapters.json)
  // TODO: the fallthrough reads only for a change of a case header (`decided`); a case whose branch now leaves on every
  //  path where it fell out of the chain before, or the reverse (ControlFlow#alwaysExits), moves values between the case
  //  and the fallthrough as well (rocketmq_8290)
  @Nullable
  private static DiffSide chainSide(Node context, Set<Node> changes, Node.Chain chain, TreeUtilFunctions.LineRange range) {
    String content = context.getFileContent();
    List<int[]> cases = chain.cases();
    Set<Integer> changedCases = new TreeSet<>();
    boolean decided = false;
    for (Node change : changes) {
      int position = change.getTree().getPos();
      int index = -1;
      for (int i = 0; i < cases.size(); i++) {
        if (cases.get(i)[0] <= position && position < cases.get(i)[1]) {
          index = i;
          break;
        }
      }
      if (index < 0) {
        return null;
      }
      changedCases.add(index);
      decided |= position <= chain.headers().get(index)[1];
    }
    if (changedCases.isEmpty()) {
      return null;
    }
    Set<Integer> kept = new HashSet<>(List.of(range.startLine()));
    keepClosingLine(kept, context.getTree(), content);
    for (int index : changedCases) {
      int[] own = cases.get(index);
      FileLines.span(content, own[0], own[1]).forEach(kept::add);
      for (int neighbour : new int[]{index - 1, index + 1}) {
        if (neighbour >= 0 && neighbour < cases.size()) {
          int[] header = chain.headers().get(neighbour);
          FileLines.span(content, header[0], header[1]).forEach(kept::add);
        }
      }
    }
    int bottom = range.endLine();
    if (decided && chain.fallthrough() != null) {
      int[] fallthrough = chain.fallthrough();
      int last = FileLines.lineAt(content, Math.max(fallthrough[0], fallthrough[1] - 1));
      FileLines.addLines(kept, FileLines.lineAt(content, fallthrough[0]), last);
      int[] holder = chain.fallthroughHolder();
      if (holder != null) {
        kept.add(FileLines.lineAt(content, holder[0]));
        kept.add(FileLines.lineAt(content, Math.max(holder[0], holder[1] - 1)));
      }
      bottom = Math.max(bottom, last);
    }
    DiffSide side = new DiffSide(context, changes, range.startLine(), bottom);
    side.window().filter(line -> !kept.contains(line)).forEach(line -> {
      side.hidden.add(line);
      side.otherCases.add(line);
    });
    return side;
  }

  // The code of the window (a member's body, a statement) bearing on none of its changes, read as ...: the window keeps
  // its first lines down to the given one and its last lines from the given one, and for each change:
  // - the statement holding it, but the bodies running apart within that statement (block lambdas, anonymous classes),
  //   when the change lies in a lambda or an anonymous class of the statement itself: they are other callbacks than the
  //   changed one, as the success listener beside a changed failure handler (es_103817), and a body holding another
  //   change keeps what that change keeps of it; a change of the call itself, as the period a task is scheduled at
  //   (rocketmq_8626), bears on the bodies the call runs with it
  // - the first and last lines of the code holding it within the window, as the call and the lambda a statement lies in,
  //   or the anonymous class and the method, which tell where the change runs
  // - the statements next to the one holding it, which tell where it is in its block, as the check a new statement is
  //   placed before (bazel_25203 setExitCode before the cache hit check): a simple statement whole, as the arguments of
  //   the calls new assertions count (es_116075), a composite one by its first and last lines
  // - the control parts of its statement (see Node#getStatementControlParts): the conditionals, loops and catch clauses
  //   holding it, the guards bearing on what it reads and the readers of the values it gives
  // - in a member's body, the code what the changes write reaches through names, the state of objects included (see
  //   Node#getEffectParts), and the definitions of the locals they read, followed back (see Node#getDefinitionParts)
  // A statement of the window related to no change by place, control or data flow tells nothing of it, and printing a
  // member whole for one statement (onStart of 170 lines, a static block of 100) buries the change. The code a usage
  // prints of an unchanged member is chosen the same way. The dependencies and the usages within the window are shown in
  // place too (see WindowMarks#revealRelated)
  private static void hideUnrelated(DiffSide side, Tree window, int keptTop, int keptBottom, Set<Node> changes) {
    String content = side.context.getFileContent();
    Set<Integer> kept = new HashSet<>();
    FileLines.addLines(kept, side.top, keptTop);
    FileLines.addLines(kept, keptBottom, side.bottom);
    for (Node change : changes) {
      Tree tree = change.getTree();
      FileLines.addLines(kept, TreeUtilFunctions.getLineRange(tree, content));
      RMInfo rm = change.getRM();
      Tree statement = rm.statementTree();
      if (statement != null && window.getPos() <= statement.getPos() && statement.getEndPos() <= window.getEndPos()
              && statement.getPos() <= tree.getPos() && tree.getEndPos() <= statement.getEndPos()) {
        Set<Integer> statementLines = new HashSet<>();
        FileLines.addLines(statementLines, TreeUtilFunctions.getLineRange(statement, content));
        // A body holding another change keeps what that change keeps of it, as any body does
        if (inCallback(rm.statement(), tree)) {
          for (int[] body : change.getApartBodies(statement)) {
            if (body[0] <= tree.getPos() && tree.getEndPos() <= body[1] + 1) {
              continue;
            }
            FileLines.interior(content, body[0], body[1]).forEach(statementLines::remove);
          }
        }
        kept.addAll(statementLines);
        Tree parent = statement.getParent();
        if (parent != null && statement != window) {
          List<Tree> siblings = parent.getChildren();
          int index = siblings.indexOf(statement);
          for (int neighbour : new int[]{index - 1, index + 1}) {
            if (neighbour >= 0 && neighbour < siblings.size()) {
              Tree sibling = siblings.get(neighbour);
              TreeUtilFunctions.LineRange lines = TreeUtilFunctions.getLineRange(sibling, content);
              if (change.isCompositeStatement(sibling)) {
                kept.add(lines.startLine());
                keepClosingLine(kept, sibling, content);
              } else {
                FileLines.addLines(kept, lines);
              }
            }
          }
        }
      }
      for (Tree holder = tree.getParent(); holder != null && holder != window.getParent(); holder = holder.getParent()) {
        kept.add(TreeUtilFunctions.getLineRange(holder, content).startLine());
        keepClosingLine(kept, holder, content);
      }
      // A lambda or an anonymous class within that code reads by its first and last lines, as in a usage
      Node.Enclosing control = change.getStatementControlParts();
      kept.addAll(FileLines.partLines(content, control.parts(), control.hidden()));
    }
    side.hideExcept(kept);
  }

  // The last line of the code of the tree when it closes that code (see Node#closesCode), as the brace closing a block;
  // the line after it otherwise, so a window kept down to its last lines from that one keeps none of them
  static int closingLine(Tree tree, String content) {
    int last = TreeUtilFunctions.getLineRange(tree, content).endLine();
    return Node.closesCode(tree, content) ? last : last + 1;
  }

  private static void keepClosingLine(Set<Integer> kept, Tree tree, String content) {
    if (Node.closesCode(tree, content)) {
      kept.add(TreeUtilFunctions.getLineRange(tree, content).endLine());
    }
  }

  // Whether the tree lies in a lambda or an anonymous class of the statement, as RM gives them
  private static boolean inCallback(@Nullable gr.uom.java.xmi.decomposition.AbstractStatement statement, Tree tree) {
    if (statement == null) {
      return false;
    }
    List<LocationInfo> callbacks = new ArrayList<>();
    statement.getLambdas().forEach(lambda -> callbacks.add(lambda.getLocationInfo()));
    statement.getAnonymousClassDeclarations().forEach(anonymous -> callbacks.add(anonymous.getLocationInfo()));
    return callbacks.stream().anyMatch(callback -> callback.getStartOffset() < tree.getPos() && tree.getEndPos() <= callback.getEndOffset());
  }

  // The items of a list of the code the changes do not touch, as the other settings of a list of 390 a change registers
  // one more in (es_109236), read as ...: a changed item reads with the code holding the list, which tells what it is (see
  // WindowMarks#keepStructure), and with the items next to it, which tell where it is; the others are items of their own. A list is
  // the children of one tree of the same kind, each on lines of its own, but the members of an annotation
  // Whether the tree is a list of items: two expressions or more of one kind; the statements of a block run in order, and
  // the members of an annotation each have a role of their own, as the name of an option beside its converter, so they
  // are none
  static boolean isItemList(Tree tree, Node context) {
    List<Tree> items = tree.getChildren();
    return items.size() >= 2 && items.stream().map(Tree::getType).distinct().count() == 1
            && !context.isInLeadingPart(tree) && items.stream().noneMatch(context::isStatement);
  }

  private static void hideOtherItems(DiffSide side, Tree statement, Set<Node> changes) {
    String content = side.context.getFileContent();
    // A side with no change of its own leaves to its counterpart what is printed of the lines both hold (see
    // SideMerger#unchangedLine): it keeps the first and the last lines of its window only
    if (changes.isEmpty()) {
      for (int line = side.top + 1; line < side.bottom; line++) {
        side.hidden.add(line);
      }
      return;
    }
    for (Node change : changes) {
      for (Tree list = change.getTree().getParent(); list != null && list != statement.getParent(); list = list.getParent()) {
        List<Tree> items = list.getChildren();
        if (!isItemList(list, side.context)) {
          continue;
        }
        Set<Integer> touched = new HashSet<>();
        for (int i = 0; i < items.size(); i++) {
          Tree item = items.get(i);
          if (changes.stream().anyMatch(other -> item.getPos() < other.getTree().getEndPos() && other.getTree().getPos() < item.getEndPos())) {
            touched.add(i);
          }
        }
        if (touched.isEmpty()) {
          continue;
        }
        Set<Integer> keptLines = new HashSet<>();
        List<TreeUtilFunctions.LineRange> others = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
          TreeUtilFunctions.LineRange lines = TreeUtilFunctions.getLineRange(items.get(i), content);
          int index = i;
          if (touched.stream().anyMatch(j -> Math.abs(j - index) <= 1)) {
            FileLines.addLines(keptLines, lines);
          } else {
            others.add(lines);
          }
        }
        for (TreeUtilFunctions.LineRange lines : others) {
          IntStream.rangeClosed(lines.startLine(), lines.endLine()).filter(line -> !keptLines.contains(line)).forEach(side.hidden::add);
        }
      }
    }
  }
}
