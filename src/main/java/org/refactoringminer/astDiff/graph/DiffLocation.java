package org.refactoringminer.astDiff.graph;

/**
 * Where the code of a diff lies: its location before and after the change, the same location when the code stays where
 * it is or one revision alone holds it.
 */
public record DiffLocation(CodeLocation before, CodeLocation after) {
  public static final DiffLocation NONE = at(CodeLocation.NONE);

  public static DiffLocation at(CodeLocation location) {
    return new DiffLocation(location, location);
  }

  // The location of code of each revision; one of them when the other is none or the same
  public static DiffLocation of(CodeLocation before, CodeLocation after) {
    if (after.isEmpty() || before.equals(after)) {
      return at(before);
    }
    return before.isEmpty() ? at(after) : new DiffLocation(before, after);
  }

  // The location the code has after the change
  public CodeLocation current() {
    return after;
  }

  // The location as a diff prints it, "<before> -> <after>" when the change moves the code
  @Override
  public String toString() {
    return before.equals(after) ? after.toString() : before + " -> " + after;
  }
}
