package org.refactoringminer.astDiff.graph;

/**
 * The queries a node makes of RM's model of the code it holds: where the code lies in it (see RMIndex), the code around
 * it a reader needs (see Slices) and how its code prints (see PrintedParts).
 */
record RMQueries(RMIndex index, Slices slices, PrintedParts printed) {
}
