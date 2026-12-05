package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.diff.UMLModelDiff;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.graph.cluster.traverse.Util;

/**
 * What the passes building the relations of the network share: RM's model and the analyses of its code, the graph, and
 * the queries over the changes of the graph (see HunkNetwork).
 */
record NetworkContext(
                     UMLModelDiff modelDiff,
                     ContentsContexts contentsContexts,
                     RMIndex rmIndex,
                     StatementFlow statementFlow,
                     RMLinks rmLinks,
                     ReceiverTypeResolver receiverTypeResolver,
                     MemberUsageFinder memberUsageFinder,
                     TestSupport testSupport,
                     LogStatements logStatements,
                     PointsTo pointsTo,
                     FieldWrites fieldWrites,
                     ValueRelays valueRelays,
                     Graph<Node, Edge> graph,
                     Util util,
                     NetworkGraph network,
                     CodeTrees codeTrees,
                     Counterparts counterparts,
                     ChangeLocator locator,
                     BoundMembers boundMembers,
                     EditSemantics edits,
                     BehaviorChanges behavior,
                     ArgumentLocations argumentLocations,
                     UseSites useSites,
                     TypeHeaders typeHeaders,
                     UsedNodes usedNodeRelations,
                     ThrowingCalls throwingCalls,
                     TestDependencies testDependencies,
                     UsageNodes usageNodes,
                     DisplacedOverloads displacedOverloads) {
}
