package org.refactoringminer.astDiff.graph;

import java.util.Set;

/**
 * Code as the representation prints it, and the lines of it that are no code of the file but a line of ... standing for
 * code left out there.
 *
 * @param text     the printed code
 * @param gapLines the indexes of the lines of the text, from 0, that stand for code left out
 */
public record PrintedCode(String text, Set<Integer> gapLines) {
}
