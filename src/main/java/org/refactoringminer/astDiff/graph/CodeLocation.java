package org.refactoringminer.astDiff.graph;

import java.nio.file.Path;
import java.util.List;

/**
 * Where code lies: the file holding it, as RM names it by its path, and the members of the file holding it, outermost
 * first, as RM names them (a type by its name, an operation by its name and, when it shares the name with another
 * operation of its type, the types of its parameters). None when the code lies in no named context.
 *
 * @param file    the path of the file; empty for no location
 * @param members the types and operations holding the code, outermost first
 */
public record CodeLocation(String file, List<Member> members) {
  public static final CodeLocation NONE = new CodeLocation("", List.of());

  /**
   * A type or an operation holding code.
   *
   * @param name       its name
   * @param operation  whether it is an operation
   * @param parameters the types of its parameters when its name alone does not tell it from another operation of its
   *                   type, as printed after its name; empty otherwise
   */
  public record Member(String name, boolean operation, String parameters) {
  }

  public boolean isEmpty() {
    return file.isEmpty() && members.isEmpty();
  }

  // The name of the file, without the directories holding it
  public String fileName() {
    return file.isEmpty() ? file : Path.of(file).getFileName().toString();
  }

  // The location with the outermost members only, as many as given
  public CodeLocation outermost(int count) {
    return new CodeLocation(file, members.subList(0, Math.min(count, members.size())));
  }

  // The members as a location prints them after the file: a type nested in another after a dot, an operation after #
  public String memberPath() {
    StringBuilder path = new StringBuilder();
    for (int i = 0; i < members.size(); i++) {
      Member member = members.get(i);
      if (i > 0) {
        path.append(member.operation() ? "#" : ".");
      }
      path.append(member.name()).append(member.parameters());
    }
    return path.toString();
  }

  // The location as the representation prints it: <file>::<Type>#<member>
  @Override
  public String toString() {
    return members.isEmpty() ? file : file + "::" + memberPath();
  }
}
