package org.refactoringminer.astDiff.graph;

import javax.annotation.Nullable;

// A link of a diff to another diff (moved_to, moved_from, relies_on, uses): the id of that diff, and the chapter
// reviewing it when that is another chapter than the one printing the link; none for a diff of that chapter, or while the
// chapters are not known yet
public record DiffLink(String id, @Nullable Integer chapter) {
  public static DiffLink local(String id) {
    return new DiffLink(id, null);
  }

  // The link as a chapter prints it, the id of a diff of another chapter followed by that chapter
  @Override
  public String toString() {
    return chapter == null ? id : id + " in chapter " + chapter;
  }
}
