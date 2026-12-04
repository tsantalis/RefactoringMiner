package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import java.util.function.Function;
import javax.annotation.Nullable;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

/**
 * What a change does to the code a use lies in: whether it edits the use or only carries it over as it is, renames a
 * variable, restates an inlined or extracted one, moves the use to another member, or changes only the receiver of the
 * use or a call nested in its arguments, which then relies on nothing anew.
 */
final class EditSemantics {
  private final RMIndex rmIndex;
  private final RMLinks rmLinks;
  private final LogStatements logStatements;
  private final CodeTrees codeTrees;
  private final Counterparts counterparts;
  private final ChangeLocator locator;
  private final BoundMembers boundMembers;

  EditSemantics(RMIndex rmIndex, RMLinks rmLinks, LogStatements logStatements, CodeTrees codeTrees,
          Counterparts counterparts, ChangeLocator locator, BoundMembers boundMembers) {
    this.rmIndex = rmIndex;
    this.rmLinks = rmLinks;
    this.logStatements = logStatements;
    this.codeTrees = codeTrees;
    this.counterparts = counterparts;
    this.locator = locator;
    this.boundMembers = boundMembers;
  }

  // The statements whose cases are their own statements, each running under the case labels before it
  private static final Set<LocationInfo.CodeElementType> SWITCHES = EnumSet.of(LocationInfo.CodeElementType.SWITCH_STATEMENT,
          LocationInfo.CodeElementType.WHEN_STATEMENT);

  List<Node> editingNodes(List<Node> changes, LocationInfo use, boolean editing) {
    return editingNodes(changes, use, editing, null);
  }

  // The changes editing the use of the member (a local when none): the ones whose own code holds it, not carrying it over,
  // only renaming a variable in it, only restating an inlined or an extracted variable in it (an argument naming the local
  // a removed copy held, as orderCountInfo for finalOrderCountInfo in rocketmq_9048, passes the same value, so the
  // callee is no code the change relies on anew: printed, it is 100 lines a reviewer of a one-line change reads for
  // nothing), only changing the receiver the use is made on or a call nested in its arguments, nor being a comment
  // A use in a statement only logging relies on nothing for the behavior of the change (see LogStatements#isLogStatement)
  List<Node> editingNodes(List<Node> changes, LocationInfo use, boolean editing, @Nullable BoundMembers.MemberKey member) {
    if (!editing) {
      return changes;
    }
    if (!changes.isEmpty() && logStatements.isLogStatement(changes.get(0).getSrcDst(), rmIndex.statementHolding(changes.get(0).getSrcDst(), use))) {
      return List.of();
    }
    return changes.stream().filter(change -> !carriesOver(change, use.getStartOffset(), use.getEndOffset())
            && !renamesVariable(change) && !restatesVariable(change) && !locator.isComment(change)
            && (member == null || !movesUse(change, use, member) && !changesReceiverOnly(change, use, member)
            && !changesNestedCallOnly(change, use, member))).toList();
  }

  // Whether the change lies within a call nested in an argument of the use, which binds the member as it did: that call
  // receives the change and the use only gets its result, as the constructor of a request gets the version a stricter
  // valueOf now parses. The use relies on nothing anew; the nested call relies on what it calls. A change replacing the
  // whole argument hands the use's parameter another value, which still relies on the parameter
  private boolean changesNestedCallOnly(Node change, LocationInfo use, BoundMembers.MemberKey member) {
    AbstractStatement statement = rmIndex.statementHolding(change.getSrcDst(), use);
    if (statement == null) {
      return false;
    }
    List<AbstractCodeFragment> fragments = RMCode.ownCode(statement);
    Tree tree = change.getTree();
    boolean nested = false;
    for (AbstractCodeFragment fragment : fragments) {
      List<AbstractCall> calls = RMCode.callsOf(fragment);
      for (AbstractCall call : calls) {
        LocationInfo location = call.getLocationInfo();
        // A call starting where the use starts is its receiver (see changesReceiverOnly)
        if (use.subsumes(location) && location.getStartOffset() > use.getStartOffset()
                && location.getStartOffset() <= tree.getPos() && tree.getEndPos() <= location.getEndOffset()
                && (location.getStartOffset() != tree.getPos() || location.getEndOffset() != tree.getEndPos())) {
          nested = true;
        }
      }
    }
    if (!nested) {
      return false;
    }
    Tree useTree = codeTrees.declarationTree(change.getSrcDst(), use);
    for (Tree child = useTree == null ? null : CodeTrees.sameRangeChild(useTree); child != null; child = CodeTrees.sameRangeChild(useTree)) {
      useTree = child;
    }
    Counterparts.Counterpart counterpart = useTree == null ? null : counterparts.counterpart(change, useTree);
    SrcDst counterpartSrcDst = change.getSrcDst().other();
    return counterpart != null && member.equals(boundMembers.boundMember(counterpartSrcDst, counterpart.path(), counterpart.tree()));
  }

  // Whether the change lies in the receiver of the use, a call or a field access binding the member in both revisions,
  // as a step inserted in a chain before the call: the use itself stays as it was, so it relies on nothing anew. The
  // receiver is the code of the use starting where the use starts, before its name and its arguments
  private boolean changesReceiverOnly(Node change, LocationInfo use, BoundMembers.MemberKey member) {
    Tree useTree = codeTrees.declarationTree(change.getSrcDst(), use);
    // The use is the innermost of the trees at its range, not a wrapper of it, as the receiver of an enclosing call
    for (Tree child = useTree == null ? null : CodeTrees.sameRangeChild(useTree); child != null; child = CodeTrees.sameRangeChild(useTree)) {
      useTree = child;
    }
    Tree tree = change.getTree();
    if (useTree == null || !tree.getParents().contains(useTree)) {
      return false;
    }
    Tree part = tree;
    while (part.getParent() != useTree) {
      part = part.getParent();
    }
    if (part.getPos() != useTree.getPos()) {
      return false;
    }

    Counterparts.Counterpart counterpart = counterparts.counterpart(change, useTree);
    SrcDst counterpartSrcDst = change.getSrcDst().other();
    return counterpart != null && boundMembers.memberUses(counterpartSrcDst).getOrDefault(new BoundMembers.UseLocation(counterpart.path(),
            counterpart.tree().getPos(), counterpart.tree().getEndPos()), Set.of()).contains(member);
  }

  // Whether the change only renames a variable RM gives as renamed (Rename Variable, Rename Parameter), at its declaration
  // or at a reference to it: the code holding it reads the same value as before, so it uses nothing anew and gives its
  // users nothing new
  boolean renamesVariable(Node change) {
    if (!change.getNodeType().equals(NodeType.SRC_UPDATE) && !change.getNodeType().equals(NodeType.DST_UPDATE)) {
      return false;
    }
    Counterparts.Counterpart counterpart = counterparts.counterpart(change, change.getTree());
    if (counterpart == null) {
      return false;
    }
    return change.isSrc() ? rmLinks.isRename(change.getPath(), change.getTree(), counterpart.path(), counterpart.tree())
            : rmLinks.isRename(counterpart.path(), counterpart.tree(), change.getPath(), change.getTree());
  }

  // Whether the change is code RM gives as computing what an inlined (extracted) variable held where it was, only kept or
  // handed on differently (see RMLinks#restatesVariable)
  boolean restatesVariable(Node change) {
    Counterparts.Counterpart counterpart = counterparts.counterpart(change, change.getTree());
    return rmLinks.restatesVariable(change.getSrcDst(), change.getPath(), change.getTree(),
            counterpart == null || !counterpart.tree().isIsomorphicTo(change.getTree()) ? null : counterpart.tree());
  }

  // Whether the use lies in code the change moves as it is to another member, such as a body extracted to a new method,
  // where it uses the member it used there: it relies on nothing anew. What it uses of the member it arrives in (a
  // parameter for a local it read) is code of the change, or binds it anew.
  // So does a member moved as it is within its class, as toString of ApiKey in es_106531: it reads by its signatures,
  // its body as `...`, and the fields its body reads printed as dependencies served fourteen declarations to that line
  // of `...`, sending a reviewer, a small model above all, looking for a change they relate to
  boolean movesUse(Node change, LocationInfo use, BoundMembers.MemberKey member) {
    // The moved code is the change, or code of it, as the statements a new method receives
    List<Node> moves = new ArrayList<>(List.of(change));
    if (change.getSubs() != null) {
      moves.addAll(change.getSubs());
    }
    // The innermost moved code holding the use, as a call moved into a new conditional within a moved statement
    Tree useTree = null;
    Node usingMove = null;
    for (Node move : moves) {
      if (!move.getNodeType().equals(NodeType.SRC_MOVE) && !move.getNodeType().equals(NodeType.DST_MOVE)
              || usingMove != null && !move.getTree().getParents().contains(usingMove.getTree())) {
        continue;
      }
      for (Tree tree : move.getTree().preOrder()) {
        if (tree.getPos() == use.getStartOffset() && tree.getEndPos() == use.getEndOffset()) {
          useTree = tree;
          usingMove = move;
          break;
        }
      }
    }
    // Code moved under a new (removed) condition, loop or lambda runs differently where it arrived (left), which the
    // change relies on as it does on code a new parent wraps in place. Code a new jump skips brings no dependencies: it
    // is mostly not printed, so they would serve code no element shows (es_123438)
    if (useTree == null || runsUnderNewScope(usingMove)) {
      return false;
    }

    boolean src = change.isSrc();
    SrcDst counterpartSrcDst = src ? SrcDst.DST : SrcDst.SRC;
    for (ASTDiff diff : counterparts.diffs()) {
      if (!(src ? diff.getSrcPath() : diff.getDstPath()).equals(change.getPath())) {
        continue;
      }

      MappingStore mappingStore = counterparts.monoMappings(diff);
      Tree counterpart = src ? mappingStore.getDstForSrc(useTree) : mappingStore.getSrcForDst(useTree);
      Tree counterpartRoot = src ? diff.dst.getRoot() : diff.src.getRoot();
      if (counterpart == null || (counterpart != counterpartRoot && !counterpart.getParents().contains(counterpartRoot))
              || !useTree.isIsomorphicTo(counterpart)) {
        continue;
      }

      String counterpartPath = src ? diff.getDstPath() : diff.getSrcPath();
      UMLOperation operation = rmIndex.locate(change.getSrcDst(), change.getPath(), useTree).operation();
      UMLOperation counterpartOperation = rmIndex.locate(counterpartSrcDst, counterpartPath, counterpart).operation();
      // Code moved within its member runs at another point of it, so it may rely anew on what it uses; a member whose
      // whole declaration moves as it is runs as it did (see Counterparts#movesDeclarationAsIs)
      if (operation == null || counterpartOperation == null
              || rmLinks.isSameMember(src ? operation : counterpartOperation, src ? counterpartOperation : operation)
              && !counterparts.movesDeclarationAsIs(operation, List.of(change))) {
        return false;
      }

      return boundMembers.memberUses(counterpartSrcDst).getOrDefault(new BoundMembers.UseLocation(counterpartPath, counterpart.getPos(), counterpart.getEndPos()), Set.of())
              .contains(member);
    }
    return false;
  }

  // Whether code of the revision of the move runs the moved code on a condition, in a loop or later where the other
  // revision has no such code, or the other revision runs it so where this one has none
  // TODO: only scopes the AST diff maps to nothing count (holdsInUnmappedScope); code moved into a scope running later
  //  that exists in both revisions, as an anonymous class, reads as running as it did (es_110118)
  private boolean runsUnderNewScope(Node move) {
    Counterparts.Counterpart counterpart = counterparts.counterpart(move, move.getTree());
    if (counterpart == null) {
      return false;
    }
    SrcDst counterpartSrcDst = move.getSrcDst().other();
    return holdsInUnmappedScope(move.getSrcDst(), move.getPath(), move.getTree())
            || holdsInUnmappedScope(counterpartSrcDst, counterpart.path(), counterpart.tree());
  }

  // Whether a scope of the file holding the tree below itself, as RM gives it, is code the AST diff maps to nothing
  private boolean holdsInUnmappedScope(SrcDst srcDst, String path, Tree tree) {
    Tree root = tree;
    while (root.getParent() != null) {
      root = root.getParent();
    }
    for (RMIndex.RunScope scope : rmIndex.runScopes(srcDst, path)) {
      if (!scope.holdsBelow(tree.getPos(), tree.getEndPos())) {
        continue;
      }
      Tree scopeTree = TreeUtilFunctions.getTreeBetweenPositions(root, scope.start(), scope.end());
      for (Tree child = scopeTree == null ? null : CodeTrees.sameRangeChild(scopeTree); child != null; child = CodeTrees.sameRangeChild(scopeTree)) {
        scopeTree = child;
      }
      if (scopeTree != null && !counterparts.isMapped(srcDst, path, scopeTree)) {
        return true;
      }
    }
    return false;
  }

  // Whether the use lies in code the change carries over as it is, such as a statement out of a removed try, a chain
  // extended by a new call or an expression passed to a new call: that code is unchanged where it is, so it uses
  // nothing anew. The code that is the whole change carries over every use overlapping it.
  boolean carriesOver(Node change, int startOffset, int endOffset) {
    Tree tree = change.getTree();
    if (isCarriedOver(change, tree)) {
      return true;
    }

    while (tree.getPos() <= startOffset && endOffset <= tree.getEndPos()) {
      Tree holding = null;
      for (Tree child : tree.getChildren()) {
        if (child.getPos() <= startOffset && endOffset <= child.getEndPos()) {
          holding = child;
          break;
        }
      }
      if (holding == null) {
        return false;
      }
      if (isCarriedOver(change, holding)) {
        return true;
      }
      tree = holding;
    }

    return false;
  }

  // Code is carried over when the other revision holds it as it is (but its layout) under another parent, within the
  // code that holds it in both revisions below the member it is in: it got a new parent in place. It is either whole
  // statements, code staying in its statement, or code RM gives as staying in its statement in place (see isRestated);
  // code moved to another member or taken out to a new statement is not, as what it uses then works with other code.
  // Nor is code a new or a removed parent runs on a condition, in a loop or later (a lambda, an anonymous class): what
  // it uses then runs differently, which the change relies on.
  // TODO: code keeping its parent within a tree the change moves and edits elsewhere is not carried over: the condition
  //  of a conditional moved into an initializer while its branches change keeps the conditional as its parent, which is
  //  carried over only as a whole reordered statement, and the conditional is no copy of its counterpart (es_116583)
  boolean isCarriedOver(Node change, Tree tree) {
    for (ASTDiff diff : counterparts.diffs()) {
      boolean src = change.isSrc();
      if (!(src ? diff.getSrcPath() : diff.getDstPath()).equals(change.getPath())) {
        continue;
      }

      MappingStore mappingStore = counterparts.monoMappings(diff);
      Function<Tree, Tree> counterpartOf = src ? mappingStore::getDstForSrc : mappingStore::getSrcForDst;
      Tree counterpart = counterpartOf.apply(tree);
      // The mappings of a diff may reach trees of other files, whose content is not the one of its other path
      Tree counterpartRoot = src ? diff.dst.getRoot() : diff.src.getRoot();
      if (counterpart == null || (counterpart != counterpartRoot && !counterpart.getParents().contains(counterpartRoot))) {
        continue;
      }

      // Code re-wrapped over other lines, as a chain a new step is appended to, is the same code
      if (!tree.isIsomorphicTo(counterpart)) {
        return false;
      }

      Constants constants = new Constants(change.getPath());
      SrcDst srcDst = src ? SrcDst.SRC : SrcDst.DST;
      SrcDst counterpartSrcDst = src ? SrcDst.DST : SrcDst.SRC;
      String counterpartPath = src ? diff.getDstPath() : diff.getSrcPath();
      if (isRestated(tree, counterpart, counterpartOf, srcDst, change.getPath(), counterpartSrcDst, counterpartPath)) {
        return true;
      }

      Tree holder = tree.getParent();
      Tree holderCounterpart = holder == null ? null : counterpartOf.apply(holder);
      // Code staying under its parent is carried over only as a whole statement the change reorders in its block: it
      // runs as it did, among other statements. Code within a moved block runs as the block does, code reordered
      // within a statement, as swapped arguments, hands its value on differently, and a statement reordered among the
      // cases of a switch runs under the case labels it now follows
      if (holderCounterpart == counterpart.getParent()) {
        AbstractStatement statement = rmIndex.statementAt(src ? SrcDst.SRC : SrcDst.DST, change.getPath(), tree);
        return tree == change.getTree() && holder != null && statement != null
                && (statement.getParent() == null || !SWITCHES.contains(statement.getParent().getLocationInfo().getCodeElementType()));
      }
      while (holder != null && holderCounterpart == null) {
        holder = holder.getParent();
        holderCounterpart = holder == null ? null : counterpartOf.apply(holder);
      }
      // Code leaving a holder that stays in the other revision, as a statement moved out of a try that stays, is held
      // there by the code the other revision gives as holding it, when that code holds the tree too
      if (holder != null && !counterpart.getParents().contains(holderCounterpart)) {
        Function<Tree, Tree> treeOf = src ? mappingStore::getSrcForDst : mappingStore::getDstForSrc;
        Tree counterpartHolder = counterpart.getParent();
        Tree counterpartHolderTree = counterpartHolder == null ? null : treeOf.apply(counterpartHolder);
        while (counterpartHolder != null && counterpartHolderTree == null) {
          counterpartHolder = counterpartHolder.getParent();
          counterpartHolderTree = counterpartHolder == null ? null : treeOf.apply(counterpartHolder);
        }
        if (counterpartHolderTree != null && tree.getParents().contains(counterpartHolderTree)) {
          holder = counterpartHolderTree;
          holderCounterpart = counterpartHolder;
        }
      }

      if (holder == null || rmIndex.declaresClass(srcDst, change.getPath(), holder) || constants.isRoot(holder.getType().name)
              || !counterpart.getParents().contains(holderCounterpart)
              || runsDifferently(srcDst, change.getPath(), tree, holder)
              || runsDifferently(counterpartSrcDst, counterpartPath, counterpart, holderCounterpart)) {
        return false;
      }

      // A whole statement, or code staying in the statement RM gives as the same in both revisions
      RMLinks.Statement statement = rmLinks.held(srcDst, change.getPath(), tree);
      return statement != null && (statement.isWhole(tree)
              || statement.isSameAs(rmLinks.held(counterpartSrcDst, counterpartPath, counterpart)));
    }

    return false;
  }

  // Whether RM gives the statements holding the tree and its counterpart as the same statement although the AST diff
  // does not map them, at the same place: a statement mapped to one of another kind, as a returned creation assigned to a
  // variable instead or the expression body of a lambda becoming the returned value of its block body, or the value of
  // an extracted (inlined) variable and a statement it is replaced in. The value is computed where it was, only kept or
  // handed on differently
  private boolean isRestated(Tree tree, Tree counterpart, Function<Tree, Tree> counterpartOf, SrcDst srcDst, String path,
                             SrcDst counterpartSrcDst, String counterpartPath) {
    RMLinks.Statement statement = rmLinks.held(srcDst, path, tree);
    RMLinks.Statement counterpartStatement = rmLinks.held(counterpartSrcDst, counterpartPath, counterpart);
    if (statement == null || counterpartStatement == null || !statement.isSameAs(counterpartStatement)) {
      return false;
    }

    Tree statementTree = statement.outermostWithin(tree);
    Tree counterpartStatementTree = counterpartStatement.outermostWithin(counterpart);
    if (counterpartOf.apply(statementTree) == counterpartStatementTree) {
      return false;
    }

    Tree holder = statementTree.getParent();
    Tree holderCounterpart = holder == null ? null : counterpartOf.apply(holder);
    while (holder != null && holderCounterpart == null) {
      holder = holder.getParent();
      holderCounterpart = holder == null ? null : counterpartOf.apply(holder);
    }
    return holder != null && counterpartStatementTree.getParents().contains(holderCounterpart)
            && !runsDifferently(srcDst, path, tree, holder)
            && !runsDifferently(counterpartSrcDst, counterpartPath, counterpart, holderCounterpart);
  }

  // Whether code below the holder, as RM gives it, runs the tree on a condition, in a loop or later
  private boolean runsDifferently(SrcDst srcDst, String path, Tree tree, Tree holder) {
    for (RMIndex.RunScope scope : rmIndex.runScopes(srcDst, path)) {
      if (scope.holdsBelow(tree.getPos(), tree.getEndPos()) && holder.getPos() <= scope.start() && scope.end() <= holder.getEndPos()
              && (holder.getPos() != scope.start() || holder.getEndPos() != scope.end())) {
        return true;
      }
    }
    return false;
  }

  // The changes reading the code at the location (a name, a call) anew: it is new code, which the other revision holds
  // no counterpart of (a renamed or a moved name has one), of a change neither restating a variable nor holding the
  // statement reading it as before, moved or in place
  List<Node> readingAnew(SrcDst srcDst, LocationInfo read, @Nullable Tree readerTree) {
    List<Node> changes = locator.changesAt(read.getFilePath(), srcDst, read.getStartOffset(), read.getEndOffset());
    Tree readTree = codeTrees.declarationTree(srcDst, read);
    if (changes.isEmpty() || readTree == null || counterparts.counterpart(changes.get(0), readTree) != null) {
      return List.of();
    }
    return editingNodes(changes, read, true).stream().filter(change -> !restatesVariable(change)
            && !counterparts.holdsAsBefore(change, readerTree)).toList();
  }
}
