package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import java.util.function.Function;
import javax.annotation.Nullable;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

/**
 * The overload an unchanged call ran before a new overload took it over, and the declarations giving the arguments the
 * types that select the new one.
 */
final class DisplacedOverloads {
  private final UMLModelDiff modelDiff;
  private final ContentsContexts contentsContexts;
  private final RMIndex rmIndex;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final Counterparts counterparts;
  private final ChangeLocator locator;

  DisplacedOverloads(UMLModelDiff modelDiff, ContentsContexts contentsContexts, RMIndex rmIndex,
          ReceiverTypeResolver receiverTypeResolver, Counterparts counterparts, ChangeLocator locator) {
    this.modelDiff = modelDiff;
    this.contentsContexts = contentsContexts;
    this.rmIndex = rmIndex;
    this.receiverTypeResolver = receiverTypeResolver;
    this.counterparts = counterparts;
    this.locator = locator;
  }

  // An unchanged call binding to a new overload ran another overload of the same name before, which the new one takes the
  // call over from: `new Wrapper(root(), this)` of createCopyToContext (es_121109) now runs the new Wrapper(RootObjectMapper,
  // DocumentParserContext), resetting dynamic from the root mapping, as root() returns a RootObjectMapper, where it ran
  // Wrapper(ObjectMapper, DocumentParserContext), which keeps the dynamic of the context it wraps. The call reads the same in
  // both revisions, so what changes for it is only told by the overload it ran: without it a reviewer sees a usage of the
  // new constructor and has to know, or guess, that the call compiled before and to what, which a small model does not
  // ask. The new overload relies on the one it takes calls over from as a new override relies on the method it overrides
  // (see OverrideRelations#processOverrides): its behaviour is judged against it. The overload the call bound to before
  // is told by binding the call as the revision before holds it (RM's mapping of the unchanged code), and read as it is
  // now. As for an override, only an unchanged overload: a changed one reads as its own diff with the code it ran
  // before, as the old MvExpand constructor of es_115624 now delegating to the new one, which it relates to already,
  // and relying on it too would tie the two in a cycle
  // The declarations giving the arguments of an unchanged call the types that make it bind to the new overload rather than
  // the one it ran before (see displacedOverload): at each position where the two overloads take different types, the
  // method a call passed there returns its value, or the field passed there holds it. `new Wrapper(root(), this)` of
  // es_121109 binds to the new Wrapper(RootObjectMapper, DocumentParserContext) because root() returns a RootObjectMapper,
  // which only the call binding to it told: a reviewer judging that the copy_to context now resets dynamic from the root
  // mapping had to take on trust that the call takes the new constructor. The new overload relies on them as it relies on
  // the overload it takes the call over from. Bound without attaching files; a local or a parameter passed there is
  // declared in the member of the call, which the usage prints by its use
  List<Pair<LocationInfo, Function<Tree, Tree>>> selectingArguments(AbstractCall invocation, UMLOperation added,
                                                                          UMLOperation displaced, UMLModel umlModel) {
    List<UMLType> addedTypes = added.getParameterTypeList();
    List<UMLType> displacedTypes = displaced.getParameterTypeList();
    List<String> arguments = invocation.arguments();
    LocationInfo location = invocation.getLocationInfo();
    AbstractStatement statement = rmIndex.statementHolding(SrcDst.DST, location);
    UMLAbstractClass context = rmIndex.ownerOf(SrcDst.DST, location);
    if (addedTypes.size() != displacedTypes.size() || arguments.size() != addedTypes.size() || statement == null || context == null) {
      return List.of();
    }
    List<Pair<LocationInfo, Function<Tree, Tree>>> selecting = new ArrayList<>();
    for (int i = 0; i < arguments.size(); i++) {
      if (addedTypes.get(i).equals(displacedTypes.get(i))) {
        continue;
      }
      String argument = arguments.get(i);
      for (AbstractCall call : statement.getMethodInvocations()) {
        if (call.actualString().equals(argument) && location.subsumes(call.getLocationInfo())) {
          UMLOperation bound = receiverTypeResolver.bindInvocationTarget(call, context, umlModel);
          if (bound != null) {
            selecting.add(new Pair<>(bound.getLocationInfo(), null));
          }
        }
      }
      for (LeafExpression variable : statement.getVariables()) {
        if (variable.getString().equals(argument) && location.subsumes(variable.getLocationInfo())) {
          UMLAttribute field = receiverTypeResolver.bindAccessTarget(variable, context, umlModel);
          if (field != null) {
            selecting.add(new Pair<>(RMCode.fieldDeclaration(field), null));
          }
        }
      }
    }
    return selecting;
  }

  @Nullable
  UMLOperation displacedOverload(AbstractCall invocation, UMLOperation added, UMLModel umlModel) {
    LocationInfo location = invocation.getLocationInfo();
    String path = location.getFilePath();
    Tree root = contentsContexts.getRoot(SrcDst.DST, path);
    Tree tree = root == null ? null : TreeUtilFunctions.findByLocationInfo(root, location, new Constants(path));
    if (tree == null) {
      return null;
    }
    UMLModel parentModel = modelDiff.getParentModel();
    for (ASTDiff diff : counterparts.diffs()) {
      if (!diff.getDstPath().equals(path)) {
        continue;
      }
      Tree before = counterparts.monoMappings(diff).getSrcForDst(tree);
      if (before == null || before != diff.src.getRoot() && !before.getParents().contains(diff.src.getRoot())) {
        continue;
      }
      String beforePath = diff.getSrcPath();
      AbstractStatement statement = rmIndex.statementHolding(SrcDst.SRC, beforePath, before);
      if (statement == null) {
        return null;
      }
      List<AbstractCall> calls = RMCode.callsOf(statement);
      for (AbstractCall call : calls) {
        LocationInfo callLocation = call.getLocationInfo();
        if (callLocation.getStartOffset() != before.getPos() || callLocation.getEndOffset() != before.getEndPos()) {
          continue;
        }
        UMLAbstractClass context = rmIndex.ownerOf(SrcDst.SRC, callLocation);
        UMLOperation bound = context == null ? null : receiverTypeResolver.bindInvocationTarget(call, context, parentModel);
        if (bound == null || !bound.getName().equals(added.getName())) {
          return null;
        }
        for (UMLClass umlClass : umlModel.getClassList()) {
          if (!umlClass.getName().equals(bound.getClassName())) {
            continue;
          }
          for (UMLOperation operation : umlClass.getOperations()) {
            if (operation != added && operation.getName().equals(bound.getName())
                    && operation.getParameterTypeList().equals(bound.getParameterTypeList())) {
              return locator.declarationChanges(operation, SrcDst.DST).isEmpty() ? operation : null;
            }
          }
        }
        return null;
      }
    }
    return null;
  }
}
