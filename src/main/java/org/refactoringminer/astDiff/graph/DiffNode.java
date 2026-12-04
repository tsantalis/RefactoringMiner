package org.refactoringminer.astDiff.graph;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

public class DiffNode implements ReviewNode {
  private final String id;
  private final String promptId;
  @Nullable
  private final String srcPath;
  @Nullable
  private final String dstPath;
  private final List<Node> srcChanges;
  private final List<Node> dstChanges;
  private DiffLocation location;
  private List<DiffNode.DiffLine> diffLines;
  private List<DiffLink> movedTo = null;
  private List<DiffLink> movedFrom = null;
  private List<String> serves = null;
  private List<DiffLink> reliesOn = null;

  private DiffNode(String id, String promptId, @Nullable String srcPath, @Nullable String dstPath,
                   List<Node> srcChanges, List<Node> dstChanges, DiffLocation location, List<DiffNode.DiffLine> diffLines) {
    this.id = id;
    this.promptId = promptId;
    this.srcPath = srcPath;
    this.dstPath = dstPath;
    this.srcChanges = srcChanges;
    this.dstChanges = dstChanges;
    this.location = location;
    this.diffLines = diffLines;
  }

  public void setMovedTo(List<DiffLink> movedTo) {
    this.movedTo = movedTo;
  }

  public void setMovedFrom(List<DiffLink> movedFrom) {
    this.movedFrom = movedFrom;
  }

  public void setServes(List<String> serves) {
    this.serves = serves;
  }

  public void setReliesOn(List<DiffLink> reliesOn) {
    this.reliesOn = reliesOn;
  }

  public List<DiffLink> getMovedTo() {
    return movedTo == null ? List.of() : movedTo;
  }

  public List<DiffLink> getMovedFrom() {
    return movedFrom == null ? List.of() : movedFrom;
  }

  public List<DiffLink> getReliesOn() {
    return reliesOn == null ? List.of() : reliesOn;
  }

  // The diff as it is, apart from this one: a unit printing it sets its links (see ElementBlocks#elementBlocks)
  public DiffNode copy() {
    DiffNode copy = new DiffNode(id, promptId, srcPath, dstPath, srcChanges, dstChanges, location, diffLines);
    copy.movedTo = movedTo;
    copy.movedFrom = movedFrom;
    copy.serves = serves;
    copy.reliesOn = reliesOn;
    return copy;
  }

  public static DiffNode of(@Nullable String srcPath, @Nullable String dstPath, List<Node> srcChanges, List<Node> dstChanges,
                            DiffLocation location, List<DiffNode.DiffLine> diffLines, int length) {
    List<Node> sortedSrcChanges = srcChanges.stream().sorted(Node.COMPARATOR).toList();
    List<Node> sortedDstChanges = dstChanges.stream().sorted(Node.COMPARATOR).toList();
    String id = formatId(srcPath, dstPath, sortedSrcChanges, sortedDstChanges);

    return new DiffNode(id, Node.PROMPT_ID_PREFIX + Node.shortId(id, length), srcPath, dstPath, sortedSrcChanges, sortedDstChanges, location, diffLines);
  }

  public static String formatId(@Nullable String srcPath, @Nullable String dstPath, List<Node> srcChanges, List<Node> dstChanges) {
    return String.format("%s-%s-%s-%s", srcPath == null ? "" : srcPath, dstPath == null ? "" : dstPath, join(srcChanges), join(dstChanges));
  }

  private static String join(List<Node> changes) {
    List<String> parts = new ArrayList<>();
    for (Node change : changes) {
      parts.add(change.getTree().getPos() + ":" + change.getTree().getEndPos());
    }

    return String.join(",", parts);
  }

  public String getId() {
    return id;
  }

  @Override
  public String getPromptId() {
    return promptId;
  }

  @Nullable
  public String getSrcPath() {
    return srcPath;
  }

  @Nullable
  public String getDstPath() {
    return dstPath;
  }

  public List<Node> getSrcChanges() {
    return srcChanges;
  }

  public List<Node> getDstChanges() {
    return dstChanges;
  }

  @Override
  public boolean overlapLine(String path, String side, int line, @Nullable Integer startLine) {
    List<Node> changes;
    if ("LEFT".equals(side)) {
      if (srcPath == null || !srcPath.equals(path)) {
        return false;
      }
      changes = srcChanges;
    } else if ("RIGHT".equals(side)) {
      if (dstPath == null || !dstPath.equals(path)) {
        return false;
      }
      changes = dstChanges;
    } else {
      return false;
    }

    for (Node change : changes) {
      TreeUtilFunctions.LineRange lineRange = TreeUtilFunctions.getLineRange(change.getTree(), change.getFileContent());
      boolean overlaps = startLine == null
              ? line >= lineRange.startLine() && line <= lineRange.endLine()
              : startLine <= lineRange.endLine() && lineRange.startLine() <= line;
      if (overlaps) {
        return true;
      }
    }

    return false;
  }

  public DiffLocation getLocation() {
    return location;
  }

  public List<DiffNode.DiffLine> getDiffLines() {
    return diffLines;
  }

  public void setDiffLines(List<DiffNode.DiffLine> diffLines) {
    this.diffLines = diffLines;
  }

  public String renderBody() {
    StringBuilder body = new StringBuilder();
    for (DiffNode.DiffLine diffLine : this.diffLines) {
      if (!body.isEmpty()) {
        body.append("\n");
      }

      body.append(diffLine.prefix()).append(diffLine.text());
    }

    return body.toString();
  }

  public String render() {
    String body = renderBody();

    StringBuilder sb = new StringBuilder("<diff id=\"").append(this.getPromptId()).append("\"");
    String location = this.location.toString();
    if (!location.isEmpty()) {
      sb.append(" location=\"").append(location).append("\"");
    }
    if (movedFrom != null && !movedFrom.isEmpty()) {
      sb.append(" moved_from=\"").append(joined(movedFrom)).append("\"");
    }
    if (movedTo != null && !movedTo.isEmpty()) {
      sb.append(" moved_to=\"").append(joined(movedTo)).append("\"");
    }
    if (serves != null && !serves.isEmpty()) {
      sb.append(" serves=\"").append(String.join(", ", serves)).append("\"");
    }
    if (reliesOn != null && !reliesOn.isEmpty()) {
      sb.append(" relies_on=\"").append(joined(reliesOn)).append("\"");
    }
    sb.append(">\n").append(body).append("\n</diff>");

    return sb.toString();
  }

  // The links as a list of the ids they name, as an attribute of a diff prints them
  public static String joined(List<DiffLink> links) {
    return String.join(", ", links.stream().map(DiffLink::toString).toList());
  }

  @Override
  public JsonObject stringify() {
    JsonObject nodeObj = new JsonObject();

    nodeObj.addProperty("id", this.id);
    nodeObj.addProperty("promptId", this.promptId);
    if (srcPath != null) {
      nodeObj.addProperty("srcPath", this.srcPath);
    }
    if (dstPath != null) {
      nodeObj.addProperty("dstPath", this.dstPath);
    }
    nodeObj.add("srcChanges", stringify(srcChanges));
    nodeObj.add("dstChanges", stringify(dstChanges));

    return nodeObj;
  }

  private static JsonArray stringify(List<Node> changes) {
    JsonArray changesArr = new JsonArray();
    for (Node change : changes) {
      JsonObject changeObj = new JsonObject();
      changeObj.addProperty("pos", change.getTree().getPos());
      changeObj.addProperty("endPos", change.getTree().getEndPos());

      TreeUtilFunctions.LineRange lineRange = TreeUtilFunctions.getLineRange(change.getTree(), change.getFileContent());
      changeObj.addProperty("startLine", lineRange.startLine());
      changeObj.addProperty("startLineOffset", lineRange.startLineOffset());
      changeObj.addProperty("endLine", lineRange.endLine());
      changeObj.addProperty("endLineOffset", lineRange.endLineOffset());
      changeObj.addProperty("length", change.getTree().getEndPos() - change.getTree().getPos() + 1);

      changesArr.add(changeObj);
    }

    return changesArr;
  }

  /**
   * A line of a diff: its marker, its text and the lines of the file of each revision it prints, 0 where it prints none
   * (the other revision of a removed or added line, a line of ... standing for lines left out), so that a dependency on
   * a part of the diff can print the lines of the diff lying in that part (see PartWindows#partWindow).
   */
  public record DiffLine(char prefix, String text, int srcLine, int dstLine) {
    public DiffLine(char prefix, String text) {
      this(prefix, text, 0, 0);
    }

    public DiffLine withPrefix(char other) {
      return new DiffLine(other, text, srcLine, dstLine);
    }

    // The line of the file of the given revision it prints, 0 if none
    public int line(boolean src) {
      return src ? srcLine : dstLine;
    }
  }
}
