package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import javax.annotation.Nullable;

/**
 * The members the uses of each revision bind to, by the location of the use, the same in both revisions when the class
 * and the signature of the member are.
 */
final class BoundMembers {
  private final UMLModelDiff modelDiff;
  private final RMIndex rmIndex;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final MemberUsageFinder memberUsageFinder;

  BoundMembers(UMLModelDiff modelDiff, RMIndex rmIndex, ReceiverTypeResolver receiverTypeResolver,
          MemberUsageFinder memberUsageFinder) {
    this.modelDiff = modelDiff;
    this.rmIndex = rmIndex;
    this.receiverTypeResolver = receiverTypeResolver;
    this.memberUsageFinder = memberUsageFinder;
  }

  private final Map<SrcDst, Map<UseLocation, Set<MemberKey>>> memberUses = new EnumMap<>(SrcDst.class);

  // The members each use of a revision binds to, by the location of the use
  Map<UseLocation, Set<MemberKey>> memberUses(SrcDst srcDst) {
    return memberUses.computeIfAbsent(srcDst, side -> {
      Map<UseLocation, Set<MemberKey>> uses = new HashMap<>();
      UMLModel umlModel = side.model(modelDiff);
      for (UMLClass umlClass : umlModel.getClassList()) {
        for (UMLOperation operation : umlClass.getOperations()) {
          for (AbstractCall invocation : memberUsageFinder.findInvocations(operation, umlModel)) {
            LocationInfo location = invocation.getLocationInfo();
            uses.computeIfAbsent(new UseLocation(location.getFilePath(), location.getStartOffset(), location.getEndOffset()),
                    key -> new HashSet<>()).add(memberKey(operation));
          }
        }
        List<UMLAttribute> attributes = new ArrayList<>(umlClass.getAttributes());
        attributes.addAll(umlClass.getEnumConstants());
        for (UMLAttribute attribute : attributes) {
          for (LeafExpression access : memberUsageFinder.findAccesses(attribute, umlModel)) {
            LocationInfo location = access.getLocationInfo();
            uses.computeIfAbsent(new UseLocation(location.getFilePath(), location.getStartOffset(), location.getEndOffset()),
                    key -> new HashSet<>()).add(memberKey(attribute));
          }
        }
      }
      return uses;
    });
  }

  // The member the call at the tree binds to: as the uses of the changes give it, or bound anew for code no change holds
  @Nullable
  MemberKey boundMember(SrcDst srcDst, String path, Tree tree) {
    Set<MemberKey> members = memberUses(srcDst).getOrDefault(new UseLocation(path, tree.getPos(), tree.getEndPos()), Set.of());
    if (!members.isEmpty()) {
      return members.size() == 1 ? members.iterator().next() : null;
    }
    AbstractStatement statement = rmIndex.statementHolding(srcDst, path, tree);
    UMLModel umlModel = srcDst.model(modelDiff);
    if (statement == null) {
      return null;
    }
    List<AbstractCodeFragment> fragments = RMCode.ownCode(statement);
    for (AbstractCodeFragment fragment : fragments) {
      List<AbstractCall> calls = RMCode.callsOf(fragment);
      for (AbstractCall call : calls) {
        LocationInfo location = call.getLocationInfo();
        if (location.getStartOffset() == tree.getPos() && location.getEndOffset() == tree.getEndPos()) {
          UMLAbstractClass context = rmIndex.ownerOf(srcDst, location);
          UMLOperation bound = context == null ? null : receiverTypeResolver.bindInvocationTarget(call, context, umlModel);
          return bound == null ? null : memberKey(bound);
        }
      }
    }
    return null;
  }

  // A use, by the file and the offsets of its code
  record UseLocation(String path, int start, int end) {
  }

  // A member a use binds to, the same in both revisions when its class and its signature are: an operation by RM's key of
  // it (UMLOperation#getKey: its class, name and parameter types), a field by its class and name, and the canonical
  // constructor a record declares implicitly (JLS 8.10.4), which RM gives no operation of, by its record
  record MemberKey(Kind kind, String owner, @Nullable String signature) {

    enum Kind {
      OPERATION, FIELD, CANONICAL_CONSTRUCTOR
    }
  }

  static MemberKey memberKey(UMLOperation operation) {
    return new MemberKey(MemberKey.Kind.OPERATION, operation.getClassName(), operation.getKey());
  }

  static MemberKey memberKey(UMLAttribute attribute) {
    return new MemberKey(MemberKey.Kind.FIELD, attribute.getClassName(), attribute.getName());
  }

  static MemberKey canonicalConstructor(UMLAbstractClass record) {
    return new MemberKey(MemberKey.Kind.CANONICAL_CONSTRUCTOR, record.getName(), null);
  }
}
