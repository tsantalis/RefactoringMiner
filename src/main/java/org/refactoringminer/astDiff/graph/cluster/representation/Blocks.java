package org.refactoringminer.astDiff.graph.cluster.representation;

import org.refactoringminer.astDiff.graph.*;
import java.util.*;

// The blocks a unit prints, in order: diffs, the dependencies read before them, and the usages read after them
final class Blocks {
  interface Block {
  }

  record DependencyBlock(Node dependency) implements Block {
  }

  // The window of a side of a diff whose code the code deciding whether it runs is printed around (see ControlLines#addControlLines)
  record Control(Node context, int top, int bottom) {
  }

  // A diff with the windows its control lines are printed around (see ControlLines#addControlLines), of one revision, and the windows
  // of the other revision, whose code reads with those lines
  record DiffBlock(DiffNode diffNode, List<ShownLines> shownLines, List<Control> controls, List<Control> counterparts)
          implements Block {
  }

  // The usages of the changes in one member, with the diffs of the changes they use
  record UsageBlock(List<Node> usages, Set<DiffNode> used) {
  }
}
