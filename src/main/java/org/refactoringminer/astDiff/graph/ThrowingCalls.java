package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;

/**
 * Whether a call binds to a method that throws on some path (see ControlFlow#throwsOnSomePath), as a check does.
 */
final class ThrowingCalls {
  private final UMLModelDiff modelDiff;
  private final RMIndex rmIndex;
  private final ReceiverTypeResolver receiverTypeResolver;

  ThrowingCalls(UMLModelDiff modelDiff, RMIndex rmIndex, ReceiverTypeResolver receiverTypeResolver) {
    this.modelDiff = modelDiff;
    this.rmIndex = rmIndex;
    this.receiverTypeResolver = receiverTypeResolver;
  }

  private final Map<AbstractCall, Boolean> throwing = new IdentityHashMap<>();

  // Whether the call throws on some path (see callsThrowing), once for each call
  boolean throwing(SrcDst srcDst, AbstractCall call) {
    return throwing.computeIfAbsent(call, key -> callsThrowing(srcDst, key));
  }

  // Whether the call binds to a method that throws on some path (see ControlFlow#throwsOnSomePath), as a check does. The
  // call is bound without attaching the file of its target, and the method is looked into wherever the binding found
  // it: a method of a file read only to bind the call (AbstractByteBuf#checkNewCapacity, a check of
  // AdaptiveByteBuf#capacity(int) in netty_14516) is the same check as when another use attached its file
  boolean callsThrowing(SrcDst srcDst, AbstractCall call) {
    UMLModel umlModel = srcDst.model(modelDiff);
    UMLAbstractClass context = rmIndex.ownerOf(srcDst, call.getLocationInfo());
    if (context == null) {
      return false;
    }
    UMLOperation target = receiverTypeResolver.bindInvocationTarget(call, context, umlModel);
    return target != null && ControlFlow.throwsOnSomePath(target);
  }
}
