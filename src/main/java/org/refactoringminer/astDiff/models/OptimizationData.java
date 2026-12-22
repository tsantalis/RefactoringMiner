package org.refactoringminer.astDiff.models;

import gr.uom.java.xmi.decomposition.AbstractCodeMapping;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public class OptimizationData {
    private final List<AbstractCodeMapping> lastStepMappings;
    private final ExtendedMultiMappingStore subtreeMappings;
    //the same leaf mapping may belong to more than one body mapper (e.g., a refactoring body mapper and the enclosing method body mapper)
    private final Set<AbstractCodeMapping> processedLeafMappings = Collections.newSetFromMap(new IdentityHashMap<>());
    //the last step mappings to the expression returned by an extracted method, which is shared by the expressions its calls replaced,
    //so they keep the other mappings of their nodes, i.e., the mappings of the other call sites and of the arguments of the call
    private final Set<AbstractCodeMapping> sharedExtractedReturnedExpressionMappings = Collections.newSetFromMap(new IdentityHashMap<>());
    //the last step mappings from the expression returned by an inlined method, which is shared by the expressions replacing its calls,
    //so they keep the other mappings of their nodes, i.e., the mappings to the other call sites
    private final Set<AbstractCodeMapping> sharedInlinedReturnedExpressionMappings = Collections.newSetFromMap(new IdentityHashMap<>());
    //the last step mappings of expressions whose lambdas have mappers, which match the statements within the lambdas,
    //so the last step only completes the unmapped nodes, i.e., the statements of the test fun getTask() = runTest { ... } keep their mappings (architecture-samples a3d0c076)
    private final Set<AbstractCodeMapping> lambdaMatchedExpressionMappings = Collections.newSetFromMap(new IdentityHashMap<>());
    //the flattenings of the source trees, shared by all OptimizationData of the project and applied after all diffs are matched
    private DeferredFlattenings deferredFlattenings;

    public List<AbstractCodeMapping> getLastStepMappings() {
        return lastStepMappings;
    }

    public ExtendedMultiMappingStore getSubtreeMappings() {
        return subtreeMappings;
    }

    public Set<AbstractCodeMapping> getProcessedLeafMappings() {
        return processedLeafMappings;
    }

    public Set<AbstractCodeMapping> getSharedExtractedReturnedExpressionMappings() {
        return sharedExtractedReturnedExpressionMappings;
    }

    public Set<AbstractCodeMapping> getSharedInlinedReturnedExpressionMappings() {
        return sharedInlinedReturnedExpressionMappings;
    }

    public Set<AbstractCodeMapping> getLambdaMatchedExpressionMappings() {
        return lambdaMatchedExpressionMappings;
    }

    public DeferredFlattenings getDeferredFlattenings() {
        return deferredFlattenings;
    }

    public void setDeferredFlattenings(DeferredFlattenings deferredFlattenings) {
        this.deferredFlattenings = deferredFlattenings;
    }

    public OptimizationData(List<AbstractCodeMapping> lastStepMappings, ExtendedMultiMappingStore subtreeMappings) {
        this.lastStepMappings = lastStepMappings;
        this.subtreeMappings = subtreeMappings;
    }

}
