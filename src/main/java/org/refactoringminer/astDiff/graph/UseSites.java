package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import java.util.function.Predicate;
import javax.annotation.Nullable;

/**
 * The changes holding the uses of a declaration (the calls of an operation, the names of a field or a local, the arguments
 * passed to a parameter), each change binding the use it holds (see Node#bindUse).
 */
final class UseSites {
  private final UMLModelDiff modelDiff;
  private final MemberUsageFinder memberUsageFinder;
  private final ChangeLocator locator;
  private final EditSemantics edits;
  private final ArgumentLocations argumentLocations;

  UseSites(UMLModelDiff modelDiff, MemberUsageFinder memberUsageFinder, ChangeLocator locator, EditSemantics edits,
          ArgumentLocations argumentLocations) {
    this.modelDiff = modelDiff;
    this.memberUsageFinder = memberUsageFinder;
    this.locator = locator;
    this.edits = edits;
    this.argumentLocations = argumentLocations;
  }

  // The changes reached by the invocations of the operation; when editing, only those whose own code holds an invocation
  // (see EditSemantics#isCarriedOver)
  Set<Node> getInvocationNodes(UMLOperation operation, SrcDst srcDst, boolean editing) {
    return getInvocationNodes(operation, srcDst, editing, call -> true);
  }

  // The changes holding the calls of the operation the predicate keeps
  Set<Node> getInvocationNodes(UMLOperation operation, SrcDst srcDst, boolean editing, Predicate<AbstractCall> kept) {
    return getInvocationNodes(operation, srcDst, editing, kept, call -> false, new HashSet<>());
  }

  // So with the changes only holding calls building an input of a test (see TestSupport#buildsInput), added to built
  Set<Node> getInvocationNodes(UMLOperation operation, SrcDst srcDst, boolean editing, Predicate<AbstractCall> kept,
                                       Predicate<AbstractCall> input, Set<Node> built) {
    Set<Node> result = new HashSet<>();
    Set<Node> other = new HashSet<>();

    for (AbstractCall invocation : findInvocations(operation, srcDst)) {
      if (!kept.test(invocation)) {
        continue;
      }
      LocationInfo invocationLocationInfo = invocation.getLocationInfo();
      List<Node> reached = edits.editingNodes(locator.findReachedChanges(invocationLocationInfo.getFilePath(), srcDst,
              invocationLocationInfo.getStartOffset(), invocationLocationInfo.getEndOffset()), invocationLocationInfo, editing,
              BoundMembers.memberKey(operation));
      bindUses(reached, operation.getLocationInfo(), srcDst, invocationLocationInfo);
      result.addAll(reached);
      if (!input.test(invocation)) {
        other.addAll(reached);
      }
    }
    result.stream().filter(node -> !other.contains(node)).forEach(built::add);

    return result;
  }

  private List<AbstractCall> findInvocations(UMLOperation operation, SrcDst srcDst) {
    return memberUsageFinder.findInvocations(operation, srcDst.model(modelDiff));
  }

  Set<Node> getAccessNodes(UMLAttribute attribute, SrcDst srcDst, boolean editing) {
    return getAccessNodes(attribute, srcDst, editing, access -> true);
  }

  // The changes holding the names referring to the attribute the predicate keeps
  Set<Node> getAccessNodes(UMLAttribute attribute, SrcDst srcDst, boolean editing, Predicate<LeafExpression> kept) {
    return getAccessNodes(attribute, srcDst, editing, kept, access -> false, new HashSet<>());
  }

  // So with the changes only holding names building an input of a test (see TestSupport#buildsInput), added to built
  Set<Node> getAccessNodes(UMLAttribute attribute, SrcDst srcDst, boolean editing, Predicate<LeafExpression> kept,
                                   Predicate<LeafExpression> input, Set<Node> built) {
    Set<Node> result = new HashSet<>();
    Set<Node> other = new HashSet<>();
    UMLModel umlModel = srcDst.model(modelDiff);
    for (LeafExpression access : memberUsageFinder.findAccesses(attribute, umlModel)) {
      if (!kept.test(access)) {
        continue;
      }
      LocationInfo accessLocation = access.getLocationInfo();
      List<Node> reached = edits.editingNodes(locator.changesAt(accessLocation.getFilePath(), srcDst, accessLocation.getStartOffset(), accessLocation.getEndOffset()), accessLocation, editing, BoundMembers.memberKey(attribute));
      bindUses(reached, attribute.getLocationInfo(), srcDst, accessLocation);
      result.addAll(reached);
      if (!input.test(access)) {
        other.addAll(reached);
      }
    }
    result.stream().filter(node -> !other.contains(node)).forEach(built::add);
    return result;
  }

  // The changes of the revision before editing a write of the field
  Set<Node> getWritingAccessNodes(UMLAttribute attribute) {
    Set<Node> result = new HashSet<>();
    for (LeafExpression access : memberUsageFinder.findAccesses(attribute, modelDiff.getParentModel())) {
      if (!memberUsageFinder.isWrite(access)) {
        continue;
      }
      LocationInfo accessLocation = access.getLocationInfo();
      result.addAll(edits.editingNodes(locator.changesAt(accessLocation.getFilePath(), SrcDst.SRC, accessLocation.getStartOffset(), accessLocation.getEndOffset()), accessLocation, true, BoundMembers.memberKey(attribute)));
    }
    return result;
  }

  // Whether the name RM gives in the fragment refers to the local: the local itself, or a chain of names the local
  // starts (local.field), as RM finds the statements using a variable (VariableDeclaration#addStatementInScope) and the
  // language separates the names of a chain (an RM gap, see LanguageKnowledge#nameParts); or a cast of the local, which
  // RM gives as a name of its own, the whole cast (one of the casts of the fragment,
  // AbstractCodeFragment#getCastExpressions), with its operand as a name ending where the cast ends. A cast added on a
  // local carried over reads the local anew, as the type it is cast to, which the declaration of the local tells
  // whether it may hold (es_115312)
  private static boolean namesLocal(LeafExpression variable, String local, AbstractCodeFragment fragment) {
    LocationInfo location = variable.getLocationInfo();
    if (isCast(location, fragment)) {
      return fragment.getVariables().stream().anyMatch(operand -> !isCast(operand.getLocationInfo(), fragment)
              && location.subsumes(operand.getLocationInfo())
              && operand.getLocationInfo().getEndOffset() == location.getEndOffset()
              && namesLocal(operand, local, fragment));
    }
    List<String> parts = LanguageKnowledge.nameParts(variable.getString(), variable.getLANG());
    return !parts.isEmpty() && parts.get(0).equals(local);
  }

  // Whether the code at the location is one of the casts RM gives in the fragment
  private static boolean isCast(LocationInfo location, AbstractCodeFragment fragment) {
    return fragment.getCastExpressions().stream().anyMatch(cast -> cast.getLocationInfo().getStartOffset()
            == location.getStartOffset() && cast.getLocationInfo().getEndOffset() == location.getEndOffset());
  }

  Set<Node> findAccessNodes(String name, Set<AbstractCodeFragment> accessFragments, SrcDst srcDst, boolean editing,
                                    @Nullable LocationInfo declaration) {
    Set<Node> result = new HashSet<>();

    for (AbstractCodeFragment accessFragment : accessFragments) {
      List<LeafExpression> useVariables = accessFragment.getVariables().stream()
              .filter(variable -> namesLocal(variable, name, accessFragment)).toList();

      for (LeafExpression useVariable : useVariables) {
        LocationInfo useVariableLocation = useVariable.getLocationInfo();
        List<Node> overlappingNodes = locator.changesAt(useVariableLocation.getFilePath(), srcDst, useVariableLocation.getStartOffset(), useVariableLocation.getEndOffset());
        List<Node> reached = edits.editingNodes(overlappingNodes, useVariableLocation, editing);
        if (declaration != null) {
          bindUses(reached, declaration, srcDst, useVariableLocation);
        }
        result.addAll(reached);
      }
    }

    return result;
  }

  Set<Node> getArgumentNodes(UMLOperation umlOperation, VariableDeclaration parameterDeclaration, SrcDst srcDst) {
    Set<Node> result = new HashSet<>();

    int parameterIndex = umlOperation.getParameterDeclarationList().indexOf(parameterDeclaration);

    UMLModel umlModel = srcDst.model(modelDiff);
    List<AbstractCall> invocations = new ArrayList<>(findInvocations(umlOperation, srcDst));
    invocations.addAll(memberUsageFinder.findPassedReferences(umlOperation, umlModel));
    for (AbstractCall invocation : invocations) {
      if (invocation instanceof MethodReference || invocation instanceof CreationReference) {
        LocationInfo argument = argumentLocations.forwardedArgument(invocation, umlOperation, parameterIndex, srcDst);
        if (argument != null) {
          List<Node> reached = locator.findReachedChanges(argument.getFilePath(), srcDst, argument.getStartOffset(), argument.getEndOffset());
          bindUses(reached, parameterDeclaration.getLocationInfo(), srcDst, argument);
          result.addAll(reached);
        }
        continue;
      }
      if (parameterIndex >= invocation.arguments().size()) {
        continue;
      }

      LocationInfo argument = argumentLocations.argumentLocation(invocation, parameterIndex);
      if (argument != null) {
        List<Node> reached = locator.findReachedChanges(argument.getFilePath(), srcDst, argument.getStartOffset(), argument.getEndOffset());
        bindUses(reached, parameterDeclaration.getLocationInfo(), srcDst, argument);
        result.addAll(reached);
      }
    }

    return result;
  }

  // The changes holding a use of the declaration keep where it lies in them (see Node#bindUse), which tells the part of a
  // change too large for a chapter relying on the declaration (see ChangeParts)
  // TODO: a dependency reached from a use other than a name of it (an accessor returning a field, a definition of a
  //  field, a value passed into a method by DispatchRelations#pushPassedDispatch) binds no use at the code it was
  //  reached from, so ChangeParts#using gives it to the header part of a parted change (rocketmq_9048, es_123290)
  static void bindUses(Collection<Node> changes, LocationInfo declaration, SrcDst srcDst, LocationInfo use) {
    for (Node change : changes) {
      change.bindUse(declaration, srcDst, use);
    }
  }
}
