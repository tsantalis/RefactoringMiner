package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.TypeSet;
import gr.uom.java.xmi.InferredType;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import static org.refactoringminer.astDiff.graph.NodeType.ADDITION;
import static org.refactoringminer.astDiff.graph.NodeType.DELETION;
import static org.refactoringminer.astDiff.graph.NodeType.EXTENSION;

import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import javax.annotation.Nullable;
import org.refactoringminer.astDiff.graph.cluster.traverse.Util;
import org.jgrapht.Graph;
import org.refactoringminer.astDiff.models.ASTDiff;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

public class Node implements ReviewNode {

  public static final Comparator<Node> COMPARATOR = Comparator.comparing(Node::getSrcDst)
      .thenComparing(Node::getPath)
      .thenComparingInt(node -> node.getTree().getPos());

  // Dependencies read as the code declaring them, whichever revision each is taken from
  public static final Comparator<Node> DEPENDENCY_COMPARATOR = Comparator.comparing(Node::getPath)
      .thenComparingInt(node -> node.getTree().getPos())
      .thenComparing(Node::getSrcDst);

  private static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
  public static final int PROMPT_ID_LENGTH = 5;
  public static final int MAX_PROMPT_ID_LENGTH = 12;
  public static final String PROMPT_ID_PREFIX = "#";
  public static final String PROMPT_ID_BODY_REGEX = "[0-9A-HJKMNP-TV-Z]{" + PROMPT_ID_LENGTH + ",}(?![0-9A-Z])";
  // The type of a span of a change no tree holds alone (see piece)
  private static final String PART_SPAN = "ChangePartSpan";

  private final String id;
  private String promptId;
  private final String path;
  private final SrcDst srcDst;
  private final ContentsContexts contentsContexts;
  private final RMQueries queries;
  private final Tree tree;
  @Nullable
  private final Set<Node> subs;
  private final Set<String> identifiers = new HashSet<>();
  // What the rendering derives from the node and others of its graph, kept as long as the graph (see #rendered)
  private final Map<Object, Object> rendered = new java.util.concurrent.ConcurrentHashMap<>();
  private final NodeType nodeType;
  private final Set<ASTDiff> diffs = new HashSet<>();
  @Nullable
  private UMLs umls = null;
  @Nullable
  private RMInfo rm;
  private final List<Tree> uses = new ArrayList<>();
  // The changes of other members the change relies on by a relation the order of the narrative is not bound by, as the
  // changed writes of a field it reads (see FieldRelations#processChangedFieldWrites), each with the code it relies on
  // (the statement of the write): told by the links of the diffs, and in chapters by a dependency on a change of an
  // earlier chapter (see CrossChapterReliance#shownSides); the order follows it where it makes no cycle
  // (Narrator#followShownReliance)
  private final Map<Node, Set<Tree>> shownReliance = new LinkedHashMap<>();
  // Whether the node stands for the header of a type alone, its tree spanning the header only (see
  // TypeHeaders#typeHeaderNodes)
  private boolean typeHeader = false;
  // The change this one is a part of, and the parts this one reads as (see piece)
  @Nullable
  private Node whole;
  private final List<Node> parts = new ArrayList<>();
  // Where the code of the node uses the declarations the graph binds its calls and names to (see bindUse)
  private final List<BoundUse> boundUses = new ArrayList<>();

  /**
   * A use within the code of the node of a declaration the graph binds it to: the file, the revision and the offsets of
   * the declaration, as RM locates it, and the offsets of the use.
   */
  public record BoundUse(String path, SrcDst srcDst, int start, int end, int useStart, int useEnd) {
  }

  // The use of the declaration lies in the code of the node, as a call of the operation, a read of the field or the local
  void bindUse(LocationInfo declaration, SrcDst declarationSide, LocationInfo use) {
    boundUses.add(new BoundUse(declaration.getFilePath(), declarationSide, declaration.getStartOffset(), declaration.getEndOffset(),
            use.getStartOffset(), use.getEndOffset()));
  }

  public List<BoundUse> getBoundUses() {
    return boundUses;
  }

  public Node(ContentsContexts contentsContexts, RMQueries queries, String path, SrcDst srcDst, Tree tree,
      @Nullable Set<Node> subs, NodeType nodeType) {
    this.id = formatId(path, srcDst, nodeType, tree);
    this.path = path;
    this.contentsContexts = contentsContexts;
    this.queries = queries;
    this.srcDst = srcDst;
    this.tree = tree;
    this.subs = subs;
    this.nodeType = nodeType;
    this.promptId = PROMPT_ID_PREFIX + shortId(this.id, PROMPT_ID_LENGTH);
  }

  /**
   * Whether the last line of the code of the tree closes code begun above it: code of the tree, or of a tree within it,
   * starting on an earlier line lies on that line, and not as code of a part of that tree, as the brace closing a block
   * or the parenthesis closing a call. A block a language tells by its indentation ends with its last statement, which
   * closes nothing: its last line holds code of that statement only. A diff keeps the first and the last lines of a
   * construct around what it prints of it, so the nesting of the printed lines reads; a last line closing nothing is
   * code of a part of the construct, kept or left out as that part is.
   */
  public static boolean closesCode(Tree tree, String content) {
    int end = Math.max(tree.getPos(), tree.getEndPos() - 1);
    int lineStart = content.lastIndexOf('\n', end - 1) + 1;
    int lineBreak = content.indexOf('\n', lineStart);
    return closesOn(tree, content, lineStart, lineBreak < 0 ? content.length() : lineBreak);
  }

  private static boolean closesOn(Tree tree, String content, int lineStart, int lineEnd) {
    if (tree.getPos() >= lineStart) {
      return false;
    }
    List<Tree> children = tree.getChildren();
    for (int offset = Math.max(lineStart, tree.getPos()); offset < Math.min(lineEnd, tree.getEndPos()); offset++) {
      int at = offset;
      if (!Character.isWhitespace(content.charAt(offset))
              && children.stream().noneMatch(child -> child.getPos() <= at && at < child.getEndPos())) {
        return true;
      }
    }
    return children.stream().anyMatch(child -> child.getPos() < lineEnd && lineStart < child.getEndPos()
            && closesOn(child, content, lineStart, lineEnd));
  }

  public static String formatId(String path, SrcDst srcDst, NodeType nodeType, Tree tree) {
    return String.format("%s-%s-%s-%s-%s-%s", path, srcDst, nodeType, tree.getPos(),
        tree.getEndPos(), tree.getType().name);
  }

  void assignPromptId(int length) {
    this.promptId = PROMPT_ID_PREFIX + shortId(this.id, length);
  }

  static String shortId(String formatId, int length) {
    if (length < 1 || length > MAX_PROMPT_ID_LENGTH) {
      throw new IllegalArgumentException("Unsupported prompt id length: " + length);
    }

    byte[] digest;
    try {
      digest = MessageDigest.getInstance("SHA-256")
          .digest(formatId.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is not available", e);
    }

    long value = 0;
    for (int i = 0; i < 8; i++) {
      value = (value << 8) | (digest[i] & 0xFFL);
    }

    StringBuilder sb = new StringBuilder(length);
    for (int i = 0; i < length; i++) {
      sb.append(ALPHABET.charAt((int) (value & 31)));
      value >>>= 5;
    }
    return sb.toString();
  }

  public void addDiffs(Set<ASTDiff> diffs) {
    this.diffs.addAll(diffs.stream().filter(Objects::nonNull).toList());
  }

  public void addDiff(ASTDiff diff) {
    if (diff == null) {
      return;
    }
    this.diffs.add(diff);
  }

  public UMLs getUMLs() {
    return umls;
  }

  // Where the tree lies in what RM gives of its revision
  public RMInfo getRM() {
    if (rm == null) {
      rm = queries.index().locate(srcDst, path, tree);
    }
    return rm;
  }

  // The member the tree lies in and the code of it holding the tree (see Slices#enclosing); for a statement using
  // changes (a usage), the code of it holding the uses too (see Slices#usageEnclosing)
  public Enclosing getEnclosing() {
    if (enclosing == null || enclosingUses != uses.size()) {
      enclosing = uses.isEmpty() ? queries.slices().enclosing(srcDst, path, tree) : queries.slices().usageEnclosing(srcDst, path, tree, uses);
      enclosingUses = uses.size();
    }
    return enclosing;
  }

  // The enclosing code, kept for the uses it was computed with, and the control code, kept for its targets
  private Enclosing enclosing;
  private int enclosingUses = -1;
  private final Map<String, Enclosing> controls = new HashMap<>();

  // The code deciding whether and how often the tree runs within its body, as ranges of offsets (see
  // Slices#controlParts)
  // The targets are the trees the control is of (changes, uses), which tell the cases of a dispatch whose condition they
  // edit (see ControlFlow#guardsOf)
  public Enclosing getControlParts(List<Tree> targets) {
    List<int[]> ranges = targets.stream().map(target -> new int[]{target.getPos(), target.getEndPos()}).toList();
    String key = String.join(",", ranges.stream().map(range -> range[0] + ":" + range[1]).toList());
    return controls.computeIfAbsent(key, k -> queries.slices().controlParts(srcDst, path, tree, ranges));
  }

  // The code defining the parameters the code of the tree reads: the signature of their member (see
  // Slices#parameterParts)
  public List<int[]> getParameterParts() {
    return queries.slices().parameterParts(srcDst, path, tree);
  }

  // The signature of the member holding the tree and its end (see Slices#memberSignature)
  public List<int[]> getMemberSignature() {
    return queries.slices().memberSignature(srcDst, path, tree);
  }

  // The end offset of the code the if the tree is runs instead of its branch, which leaves on every path; -1 when the
  // tree is no such if (see PrintedParts#implicitElseEnd)
  public int getImplicitElseEnd() {
    return queries.printed().implicitElseEnd(srcDst, path, tree);
  }

  // The cases of the chain of ifs the tree opens, null when it opens none (see PrintedParts#chainAt)
  @Nullable
  public Chain getChain() {
    return queries.printed().chainAt(srcDst, path, tree);
  }

  /**
   * A chain of ifs: the own code of each case (its if, condition and branch), the header of each (its if and condition),
   * and the first statement of the code the values no case takes run, null when there is none, with the else holding it,
   * null when it lies after the chain, each as offsets.
   */
  public record Chain(List<int[]> cases, List<int[]> headers, @Nullable int[] fallthrough, @Nullable int[] fallthroughHolder) {
  }

  // The bodies of the block lambdas and anonymous classes of the simple statement at the tree, which run apart from it
  // (see PrintedParts#apartBodies)
  // The control parts of the statement holding the tree, for the tree as the target (see Slices#controlParts): the
  // readers of what the statement defines, the guards bearing on what it reads and the code holding it, as a change of
  // part of a declaration (its initializer) relies on them as the whole declaration does
  public Enclosing getStatementControlParts() {
    Tree statement = getRM().statementTree();
    Tree window = statement != null && statement.getPos() <= tree.getPos() && tree.getEndPos() <= statement.getEndPos() ? statement : tree;
    List<int[]> targets = List.of(new int[]{tree.getPos(), tree.getEndPos()});
    return controls.computeIfAbsent("statement:" + window.getPos() + ":" + window.getEndPos() + ":" + tree.getPos() + ":" + tree.getEndPos(),
            k -> queries.slices().controlParts(srcDst, path, window, targets));
  }

  // The code of the body the tree is that what the targets write reaches by name (see Slices#effectParts)
  public List<int[]> getEffectParts(List<Tree> targets) {
    return queries.slices().effectParts(srcDst, path, tree, targets.stream().map(target -> new int[]{target.getPos(), target.getEndPos()}).toList());
  }

  // The comments of the file of the tree (see RMIndex#comments)
  public List<int[]> getFileComments() {
    return queries.index().comments(srcDst, path);
  }

  // The lines of the comments of the file holding nothing but the markers of a comment, as RM gives their text
  public Set<Integer> getBlankCommentLines() {
    return queries.index().blankCommentLines(srcDst, path);
  }

  // The definitions within the body the tree is of the locals the targets read, followed back (see
  // Slices#definitionParts) The definitions of the locals the checks among the code at the offsets read, followed back
  // within the member (see Slices#checkDefinitionParts)
  public List<int[]> getCheckDefinitionParts(List<int[]> ranges) {
    return queries.slices().checkDefinitionParts(srcDst, path, tree, ranges.stream().map(range -> new int[]{range[0], range[1] + 1}).toList());
  }

  public List<int[]> getDefinitionParts(List<Tree> targets) {
    return queries.slices().definitionParts(srcDst, path, tree, targets.stream().map(target -> new int[]{target.getPos(), target.getEndPos()}).toList());
  }

  // Whether the given tree of the file of this node lies in the doc comment or the annotations of a declaration
  public boolean isInLeadingPart(Tree other) {
    return queries.index().isInLeadingPart(srcDst, path, other);
  }

  // Whether RM gives the given tree of the file of this node as a statement
  public boolean isStatement(Tree other) {
    return queries.index().statementAt(srcDst, path, other) != null;
  }

  // Whether the given tree of the file of this node is a text block, as RM gives the text blocks of the statement holding it
  public boolean isTextBlock(Tree other) {
    AbstractStatement statement = queries.index().statementHolding(srcDst, path, other);
    return statement != null && statement.getTextBlocks().stream().anyMatch(textBlock -> textBlock.getLocationInfo().getStartOffset() == other.getPos()
            && textBlock.getLocationInfo().getEndOffset() == other.getEndPos());
  }

  // Whether RM gives the given tree of the file of this node as a composite statement
  public boolean isCompositeStatement(Tree other) {
    return queries.index().isCompositeStatement(srcDst, path, other);
  }

  // Whether the tree is the body of a member: an operation or an initializer (see RMIndex#isMemberBody)
  public boolean isMemberBody() {
    return queries.index().isMemberBody(srcDst, path, tree);
  }

  public List<int[]> getApartBodies(Tree statement) {
    return queries.printed().apartBodies(srcDst, path, statement);
  }

  // The conditions of the composite statement the tree is, if it is one
  public List<LocationInfo> getConditions() {
    return queries.printed().conditionsAt(srcDst, path, tree);
  }

  // A use of changes the tree holds, as a call of a changed method in the statement holding it
  // The trees of the code using the changes, for a usage (see addUse)
  public List<Tree> getUses() {
    return List.copyOf(uses);
  }

  public void addUse(Tree use) {
    if (!uses.contains(use)) {
      uses.add(use);
    }
  }

  public Set<Node> getShownReliance() {
    return Collections.unmodifiableSet(shownReliance.keySet());
  }

  /** The code of the change relied on by such a relation that this change relies on, as the write of a field it reads. */
  public Set<Tree> getShownReliedParts(Node used) {
    return Collections.unmodifiableSet(shownReliance.getOrDefault(used, Set.of()));
  }

  public void addShownReliance(Node used, @Nullable Tree part) {
    Set<Tree> parts = shownReliance.computeIfAbsent(used, node -> new LinkedHashSet<>());
    if (part != null) {
      parts.add(part);
    }
  }

  // Whether the uses of changes the tree holds are known, so that it reads by the code holding them (see getEnclosing)
  public boolean hasUses() {
    return !uses.isEmpty();
  }

  /**
   * @param memberStart the start offset of the member
   * @param memberEnd   the end offset of the member
   * @param parts       the ranges of offsets of the code holding the tree, both ends included, whose lines tell where it runs
   * @param hidden      the ranges of offsets of the bodies of lambdas and anonymous classes within those parts which do
   *                    not hold the tree, whose lines but the first and the last are left out
   */
  public record Enclosing(int memberStart, int memberEnd, List<int[]> parts, List<int[]> hidden) {
  }

  public void setUMLs(UMLs umls) {
    this.umls = umls;
  }

  public Set<ASTDiff> getDiffs() {
    return diffs;
  }

  public SrcDst getSrcDst() {
    return srcDst;
  }

  public boolean isSrc() {
    return srcDst.equals(SrcDst.SRC);
  }

  public boolean isDst() {
    return srcDst.equals(SrcDst.DST);
  }

  public boolean isDescendantOf(Node node) {
    if (this.srcDst.equals(node.getSrcDst()) && this.path.equals(node.getPath()) && this.getTree().equals(node.getTree())
            && this.nodeType.equals(NodeType.SEMANTIC_CONTEXT) && node.getNodeType().equals(NodeType.LOCATION_CONTEXT)) {
      return true;
    }

    return Node.isDescendantOf(this.srcDst, this.path, this.tree, node.srcDst, node.path, node.tree);
  }

  public static boolean isDescendantOf(SrcDst examineeSrcDst, String examineePath, Tree examineeTree,
                                       SrcDst ofSrcDst, String ofPath, Tree ofTree) {
    if (!examineeSrcDst.equals(ofSrcDst) || !examineePath.equals(ofPath)) {
      return false;
    }

    if ((ofTree.getPos() < examineeTree.getPos() && examineeTree.getEndPos() <= ofTree.getEndPos()) ||
            (ofTree.getPos() <= examineeTree.getPos() && examineeTree.getEndPos() < ofTree.getEndPos())) {
      return true;
    }

    return ofTree.getPos() == examineeTree.getPos() && examineeTree.getEndPos() == ofTree.getEndPos() && examineeTree.getParents().contains(ofTree);
  }

  public void addIdentifier(String identifier) {
    this.identifiers.add(identifier);
  }

  public Set<String> getIdentifiers() {
    return this.identifiers;
  }

  public String getId() {
    return id;
  }

  // Nodes are told apart by identity, but hashed by what they are, so that the sets and maps of nodes, and all that is
  // built by iterating them, come out in the same order on every run
  @Override
  public int hashCode() {
    return id.hashCode();
  }

  public String getPromptId() {
    return promptId;
  }

  public boolean isExtension() {
    return nodeType.equals(EXTENSION);
  }

  public boolean isBase() {
    return nodeType.equals(DELETION) || nodeType.equals(NodeType.SRC_MOVE) || nodeType.equals(NodeType.SRC_UPDATE)
        || nodeType.equals(ADDITION) || nodeType.equals(NodeType.DST_MOVE) || nodeType.equals(NodeType.DST_UPDATE);
  }

  public boolean isContext() {
    return nodeType.equals(NodeType.LOCATION_CONTEXT) || nodeType.equals(NodeType.SEMANTIC_CONTEXT);
  }

  public Tree getTree() {
    return tree;
  }

  @Nullable
  public Set<Node> getSubs() {
    return this.subs;
  }

  public NodeType getNodeType() {
    return nodeType;
  }

  // A location context reads as the name of the class or the operation it declares, or as the path of its file
  public String getContent() {
    if (nodeType.equals(NodeType.LOCATION_CONTEXT)) {
      RMInfo rm = getRM();
      if (rm.declaredOperation() != null) {
        return rm.declaredOperation().getName();
      }
      if (rm.declaredClass() != null) {
        return rm.declaredClass().getNonQualifiedName();
      }
      if (new Constants(path).isRoot(tree.getType().name)) {
        return path;
      }
    }

    return getFileContent().substring(tree.getPos(), tree.getEndPos());
  }

  // A local not holding its type, as a variable of a declaration statement, is printed as the code declaring it
  public Node getDeclaration() {
    Tree declaration = getRM().declaration();
    return declaration == null ? this : new Node(contentsContexts, queries, path, srcDst, declaration, null, nodeType);
  }

  // Code of the file of the node as unchanged code is read: a declaration within a change, printed for the code using
  // it where the change itself is not (see DependencyRenderer#render)
  public Node part(Tree part) {
    return new Node(contentsContexts, queries, path, srcDst, part, null, NodeType.EXTENSION);
  }

  /**
   * A part of this change, as a change of its own: code within it that a chapter reads apart from the rest of it, when
   * the change is too large for one chapter (see cluster.traverse.ChangeParts). The tree is a tree of the change, or a
   * span of it no tree holds alone (the header of a class up to its body, its closing line), made with the tree of the
   * change as its parent, so it lies where that code does.
   */
  public Node piece(Tree part) {
    Node piece = new Node(contentsContexts, queries, path, srcDst, part, null, nodeType);
    piece.setUMLs(queries.index().umls(srcDst, path, part, false));
    piece.diffs.addAll(diffs);
    piece.whole = this;
    boundUses.stream().filter(use -> part.getPos() <= use.useStart() && use.useEnd() <= part.getEndPos()).forEach(piece.boundUses::add);
    return piece;
  }

  public Node piece(int start, int end) {
    DefaultTree span = new DefaultTree(TypeSet.type(PART_SPAN));
    span.setPos(start);
    span.setLength(end - start);
    span.setParent(tree);
    return piece(span);
  }

  // The change this one is a part of (see piece), null for a change of the graph
  @Nullable
  public Node getWhole() {
    return whole;
  }

  // The parts this change reads as within a chapter, empty while it reads whole (see piece)
  public List<Node> getParts() {
    return parts;
  }

  public boolean isSpan() {
    return tree.getType().name.equals(PART_SPAN);
  }

  /**
   * The names the code of the node declares for code outside it, as RM gives them: the class, the operation or the
   * fields it declares, and the locals it declares that code after it reads (whose scope reaches past it). A span of
   * the header of a declaration declares what the declaration does, and the parameters lying in it, which the body reads.
   */
  public Set<String> declaredNames() {
    Set<String> names = new HashSet<>();
    int start = tree.getPos();
    int end = tree.getEndPos();
    Tree declaring = isSpan() ? tree.getParent() : tree;
    UMLs exact = queries.index().umls(srcDst, path, declaring, true);
    if (!isSpan() || start == declaring.getPos()) {
      exact.umlClasses.forEach(umlClass -> names.add(umlClass.getNonQualifiedName()));
      exact.umlOperations.forEach(operation -> names.add(operation.getName()));
      exact.umlAttributes.forEach(attribute -> names.add(attribute.getName()));
      exact.variableDeclarations.forEach(variable -> names.add(variable.getVariableName()));
    }
    UMLs within = queries.index().umls(srcDst, path, declaring, false);
    for (VariableDeclaration variable : within.variableDeclarations) {
      if (lies(variable.getLocationInfo(), start, end) && variable.getScope() != null && variable.getScope().getEndOffset() > end) {
        names.add(variable.getVariableName());
      }
    }
    // The parameters of an operation are read by its body alone, which reads them from the span of its header
    if (isSpan()) {
      for (Set<VariableDeclaration> parameters : within.operationParameters.values()) {
        for (VariableDeclaration parameter : parameters) {
          if (lies(parameter.getLocationInfo(), start, end)) {
            names.add(parameter.getVariableName());
          }
        }
      }
    }
    return names;
  }

  private static boolean lies(LocationInfo location, int start, int end) {
    return start <= location.getStartOffset() && location.getEndOffset() <= end;
  }

  /**
   * The names the code of the node reads, as RM gives them in it (see PrintedParts#codeNames): the variables, calls and
   * types of its code and the types and annotations of the signatures within it. A span reads the code of the change it
   * is a part of lying within it, the calls its code is part of included (the call whose lambda bodies the frame of a
   * statement lies around).
   */
  public Set<String> readNames() {
    return queries.printed().codeNames(srcDst, path, tree.getPos(), tree.getEndPos(), isSpan());
  }

  // The code RM gives in the body of the class or operation the node is (see PrintedParts#bodyCode)
  public List<LocationInfo> getBodyCode() {
    return queries.printed().bodyCode(srcDst, path, tree);
  }

  // The header of a type of the file of the node, as unchanged code is read (see markTypeHeader); null for a type whose
  // header RM does not give
  @Nullable
  public Node typeHeaderPart(Tree type) {
    RMInfo typeRM = part(type).getRM();
    if (typeRM.declaredClass() == null || typeRM.header().isEmpty()) {
      return null;
    }
    int start = queries.index().typeCodeStart(srcDst, path, type);
    DefaultTree header = new DefaultTree(type.getType());
    header.setPos(start);
    header.setLength(typeRM.header().get(typeRM.header().size() - 1).getEndPos() - start);
    header.setParent(type);
    Node headerNode = part(header);
    headerNode.markTypeHeader();
    return headerNode;
  }


  // A type read by its header alone: what it is (a class, an interface, a record), its type parameters and the types
  // it extends and implements, which tell what the code relying on it runs (the method a class falls back to, whether an
  // exception is checked), without its members, which tell nothing of that
  void markTypeHeader() {
    this.typeHeader = true;
  }

  public boolean isTypeHeader() {
    return typeHeader;
  }

  // The code of the node as a dependency prints it, in brief where RM tells parts of it say nothing more (see
  // PrintedParts#briefs); a type header with ... for the body it leaves out
  public String dependencyContent() {
    return dependencyCode().text();
  }

  // The code of the node as a dependency prints it (see dependencyContent), with the lines standing for code left out
  public PrintedCode dependencyCode() {
    String content = getContent();
    if (content == null || nodeType.equals(NodeType.LOCATION_CONTEXT)) {
      return new PrintedCode(dedent(content), Set.of());
    }
    if (typeHeader) {
      PrintedCode body = queries.printed().elidedTypeBody(srcDst, path, tree.getPos(), tree.getEndPos());
      int headerLines = (int) content.chars().filter(character -> character == '\n').count();
      Set<Integer> gaps = new TreeSet<>();
      body.gapLines().forEach(gap -> gaps.add(headerLines + gap));
      return new PrintedCode(dedent(content + body.text()), gaps);
    }
    return contentWith(List.of());
  }

  // The briefs RM tells of within the code of the node (see PrintedParts#briefs) and the given ones, which take the
  // place of any of those they overlap, in the order of the code
  private List<PrintedParts.Brief> briefs(List<PrintedParts.Brief> extra) {
    List<PrintedParts.Brief> briefs = new ArrayList<>(extra);
    for (PrintedParts.Brief known : queries.printed().briefs(srcDst, path, tree)) {
      if (extra.stream().noneMatch(other -> known.start() < other.end() && other.start() < known.end())) {
        briefs.add(known);
      }
    }
    briefs.removeIf(part -> part.start() < tree.getPos() || tree.getEndPos() < part.end());
    briefs.sort(Comparator.comparingInt(PrintedParts.Brief::start));
    return briefs;
  }

  // The code of the node with its briefs (see briefs) in place of the code they stand for
  private PrintedCode contentWith(List<PrintedParts.Brief> extra) {
    String content = getContent();
    StringBuilder brief = new StringBuilder();
    Set<Integer> gaps = new TreeSet<>();
    int at = tree.getPos();
    for (PrintedParts.Brief part : briefs(extra)) {
      // A brief overlapping one printed before has its code printed in brief already
      if (part.start() < at) {
        continue;
      }
      brief.append(content, at - tree.getPos(), part.start() - tree.getPos());
      if (part.gap()) {
        gaps.add((int) brief.chars().filter(character -> character == '\n').count());
      }
      brief.append(part.text());
      at = part.end();
    }
    brief.append(content, at - tree.getPos(), content.length());
    return new PrintedCode(dedent(brief.toString()), gaps);
  }

  /**
   * Whether the code the other node prints as a dependency is part of what this node prints, line for line (see
   * dependencyCode): the other lies within the code of this one, in its file and revision, and the code over it that this
   * one prints in brief is what the other prints in brief. A node printing a name (a location context) prints no code of
   * another within its own, nor is the code of a type printed by its header, its members left out, part of another's.
   */
  public boolean printsCodeOf(Node other) {
    if (nodeType.equals(NodeType.LOCATION_CONTEXT) || other.nodeType.equals(NodeType.LOCATION_CONTEXT) || other.typeHeader
            || !srcDst.equals(other.srcDst) || !path.equals(other.path)
            || tree.getPos() > other.tree.getPos() || other.tree.getEndPos() > tree.getEndPos()) {
      return false;
    }
    Tree within = other.tree;
    List<PrintedParts.Brief> over = briefs(List.of()).stream()
            .filter(part -> part.start() < within.getEndPos() && within.getPos() < part.end()).toList();
    return over.equals(other.briefs(List.of()));
  }

  /**
   * The declaration of an operation by its signature, its body printed as {@code { ... }}: what a dependency prints of
   * code of the revision before that the pull request removes, for the removed code of another chapter calling it. A
   * reviewer judges a removed call by what replaces it, and needs of the removed callee what the call did, which its
   * signature (and doc comment) tells; its body is reviewed in the chapter removing it, and printed whole it buries the
   * diffs relying on it (the 142 lines of the old migrateSingleIndex of es_123926 for two changed lines). The code as a
   * dependency prints it, for other code.
   */
  public String signatureContent() {
    return signatureCode().text();
  }

  // The code of the node by its signature (see signatureContent), with the lines standing for code left out
  public PrintedCode signatureCode() {
    UMLOperation operation = getRM().declaredOperation();
    if (operation == null || operation.getBody() == null) {
      return dependencyCode();
    }
    CompositeStatementObject body = operation.getBody().getCompositeStatement();
    LocationInfo location = body.getLocationInfo();
    return contentWith(List.of(new PrintedParts.Brief(location.getStartOffset(), location.getEndOffset(),
            body.getLANG().OPEN_BLOCK + " ... " + body.getLANG().CLOSE_BLOCK)));
  }

  /**
   * The declaration of an operation by its header, the lines the given trees (its changes) lie on and its last line, a
   * line of ... standing for each run of three lines or more of other code: what a dependency prints of a member another
   * chapter changes, for the code of a chapter calling it. A caller is judged against the signature it calls and what the
   * change does to it; the code of the member the change leaves as it is tells nothing of that, and printed whole it
   * buries the caller (the 93 lines of the IndexSettings constructor of es_112963, seven of which change, before the ten
   * lines of each test creating one). The code as a dependency prints it when nothing would be left out.
   */
  public String touchedContent(Collection<Tree> touched) {
    return touchedCode(touched).text();
  }

  // The code of the node by its header and the touched lines (see touchedContent), with the lines standing for code left out
  public PrintedCode touchedCode(Collection<Tree> touched) {
    RMInfo rm = getRM();
    if (rm.declaredOperation() == null || rm.header().isEmpty()) {
      return dependencyCode();
    }
    String content = getFileContent();
    List<Integer> lineStarts = new ArrayList<>(List.of(0));
    for (int i = 0; i < content.length(); i++) {
      if (content.charAt(i) == '\n') {
        lineStarts.add(i + 1);
      }
    }
    int firstLine = lineOf(lineStarts, tree.getPos());
    int lastLine = lineOf(lineStarts, tree.getEndPos() - 1);
    Set<Integer> kept = new HashSet<>();
    int headerEnd = lineOf(lineStarts, rm.header().get(rm.header().size() - 1).getEndPos() - 1);
    for (int line = firstLine; line <= headerEnd; line++) {
      kept.add(line);
    }
    if (closesCode(tree, content)) {
      kept.add(lastLine);
    }
    for (Tree change : touched) {
      int from = Math.max(change.getPos(), tree.getPos());
      int to = Math.min(change.getEndPos(), tree.getEndPos());
      for (int line = lineOf(lineStarts, from); from < to && line <= lineOf(lineStarts, to - 1); line++) {
        kept.add(line);
      }
    }

    List<PrintedParts.Brief> left = new ArrayList<>();
    for (int line = firstLine; line <= lastLine; ) {
      if (kept.contains(line)) {
        line++;
        continue;
      }
      int end = line;
      while (end <= lastLine && !kept.contains(end)) {
        end++;
      }
      List<Integer> nonBlank = new ArrayList<>();
      for (int run = line; run < end; run++) {
        if (!lineText(content, lineStarts, run).isBlank()) {
          nonBlank.add(run);
        }
      }
      if (nonBlank.size() >= 3) {
        String first = lineText(content, lineStarts, nonBlank.get(0));
        int runEnd = lineStarts.get(end - 1) + lineText(content, lineStarts, end - 1).length();
        left.add(new PrintedParts.Brief(lineStarts.get(line), runEnd, first.substring(0, first.length() - first.stripLeading().length()) + "...", true));
      }
      line = end;
    }
    return left.isEmpty() ? dependencyCode() : contentWith(left);
  }

  private static int lineOf(List<Integer> lineStarts, int offset) {
    int index = Collections.binarySearch(lineStarts, offset);
    return index >= 0 ? index : -index - 2;
  }

  private static String lineText(String content, List<Integer> lineStarts, int line) {
    int start = lineStarts.get(line);
    int end = line + 1 < lineStarts.size() ? lineStarts.get(line + 1) - 1 : content.length();
    return content.substring(start, end).replace("\r", "");
  }

  private String dedent(String content) {
    if (content == null || nodeType.equals(NodeType.LOCATION_CONTEXT)) {
      return content;
    }

    TreeUtilFunctions.LineRange lineRange = TreeUtilFunctions.getLineRange(tree, getFileContent());
    String baseIndent = leadingWhitespace(lineAt(lineRange.startLine()));

    // The first line begins at the node, so it carries no indentation of its own to take off
    String[] lines = content.split("\n", -1);
    StringBuilder block = new StringBuilder(lines[0]);
    for (int i = 1; i < lines.length; i++) {
      block.append("\n").append(dedent(lines[i], baseIndent));
    }

    return block.toString();
  }

  // The line of the file at the number (from 1), found by its line breaks rather than by splitting the whole file
  private String lineAt(int line) {
    String content = getFileContent();
    if (line < 1) {
      return "";
    }
    int start = 0;
    for (int i = 1; i < line; i++) {
      int lineBreak = content.indexOf('\n', start);
      if (lineBreak < 0) {
        return "";
      }
      start = lineBreak + 1;
    }
    int end = content.indexOf('\n', start);
    return content.substring(start, end < 0 ? content.length() : end);
  }

  private static String leadingWhitespace(String line) {
    int end = 0;
    while (end < line.length() && Character.isWhitespace(line.charAt(end))) {
      end++;
    }

    return line.substring(0, end);
  }

  private static String dedent(String line, String baseIndent) {
    if (line.startsWith(baseIndent)) {
      return line.substring(baseIndent.length());
    }

    return line.substring(Math.min(leadingWhitespace(line).length(), baseIndent.length()));
  }

  public String getFileContent() {
    return this.contentsContexts.getContent(this.getSrcDst(), this.getPath());
  }

  /**
   * The lines, in the file of the other revision, holding the code RM maps the leaves of this node lying on the given line
   * of its file to in one of the given diffs.
   */
  /**
   * What the rendering derives, under the key, from this node and others of its graph, computed once: kept on the node so
   * that it lives as long as the graph does, as a key holding the graph or its nodes would keep a static cache from ever
   * letting them go. The key must hold all the computation reads.
   */
  public Object rendered(Object key, java.util.function.Supplier<Object> compute) {
    Object value = rendered.get(key);
    if (value == null) {
      value = compute.get();
      Object kept = rendered.putIfAbsent(key, value);
      if (kept != null) {
        value = kept;
      }
    }
    return value;
  }

  public Set<Integer> counterpartLinesOf(int line, Collection<ASTDiff> diffs) {
    Set<Integer> lines = new HashSet<>();
    String content = getFileContent();
    SrcDst other = this.getSrcDst().other();
    List<Tree> trees = new ArrayList<>(tree.getDescendants());
    trees.add(tree);
    for (Tree leaf : trees) {
      if (!leaf.getChildren().isEmpty() || TreeUtilFunctions.getLineRange(leaf, content).startLine() != line) {
        continue;
      }
      for (ASTDiff diff : diffs) {
        MappingStore mappingStore = diff.getAllMappings().getMonoMappingStore();
        Tree counterpart = this.isSrc() ? mappingStore.getDstForSrc(leaf) : mappingStore.getSrcForDst(leaf);
        if (counterpart == null) {
          continue;
        }
        String otherContent = contentsContexts.getContent(other, contentsContexts.getPath(other, counterpart));
        if (otherContent != null) {
          lines.add(TreeUtilFunctions.getLineRange(counterpart, otherContent).startLine());
          break;
        }
      }
    }
    return lines;
  }

  public Node getAlternative() {
    for (ASTDiff diff : getDiffs()) {
      MappingStore mappingStore = diff.getAllMappings().getMonoMappingStore();
      Tree alternativeTree = this.isSrc() ? mappingStore.getDstForSrc(this.getTree()) : mappingStore.getSrcForDst(this.getTree());
      if (alternativeTree == null) {
        continue;
      }

      SrcDst dstSrc = this.getSrcDst().other();
      NodeType alternativeNodeType = NodeType.alternativeNodeType(this.nodeType);
      if (alternativeNodeType == null) {
        continue;
      }

      Node alternativeNode =  new Node(contentsContexts, queries, contentsContexts.getPath(dstSrc, alternativeTree), dstSrc,
              alternativeTree, null, alternativeNodeType);
      alternativeNode.addDiff(diff);
      return alternativeNode;
    }

    return null;
  }

  public String getPath() {
    return path;
  }

  public Tree getRight() {
    // The end of a doc comment stands between no two changes either: the last of its tags is followed by what follows
    // the comment, such as the annotations of the declaration it documents
    for (Tree current = tree; current.getParent() != null; current = current.getParent()) {
      Tree right = rightSibling(current);
      if (right != null || !withinDocComment(current.getParent())) {
        return right;
      }
    }
    return null;
  }

  private Tree rightSibling(Tree tree) {
    List<Tree> parentChildren = tree.getParent().getChildren();

    int nodeIndex = -1;
    for (int i = 0; i < parentChildren.size(); i++) {
      if (parentChildren.get(i) == tree) {
        nodeIndex = i;
        break;
      }
    }

    // Code not represented, such as the package and the imports between the header comment of a file and its type,
    // stands between no two changes
    for (int i = nodeIndex + 1; i < parentChildren.size(); i++) {
      Tree sibling = parentChildren.get(i);
      if (getRM().fileParts().stream().noneMatch(part -> part.getStartOffset() <= sibling.getPos() && sibling.getEndPos() <= part.getEndOffset())) {
        return sibling;
      }
    }
    return null;
  }

  private boolean withinDocComment(Tree tree) {
    return queries.index().isInDocComment(srcDst, path, tree);
  }

  // A hunk may be smaller than a line, so it is overlap in such cases
  @Override
  public boolean overlapLine(String path, String side, int line, @Nullable Integer startLine) {
    if (!this.getPath().equals(path)) {
      return false;
    }

    if (("LEFT".equals(side) && !this.isSrc()) || ("RIGHT".equals(side) && !this.isDst())) {
      return false;
    }

    TreeUtilFunctions.LineRange lineRange = TreeUtilFunctions.getLineRange(this.getTree(), this.getFileContent());
    return startLine == null ? line >= lineRange.startLine() && line <= lineRange.endLine() :
            startLine <= lineRange.endLine() && lineRange.startLine() <= line;
  }

  @Override
  public JsonObject stringify() {
    JsonObject nodeObj = new JsonObject();

    nodeObj.addProperty("id", this.getId());
    nodeObj.addProperty("path", this.getPath());
    nodeObj.addProperty("srcDst", this.getSrcDst().name());
    nodeObj.addProperty("content", this.getContent());
    nodeObj.addProperty("nodeType", this.getNodeType().name());
    nodeObj.addProperty("treeType", this.getTree().getType().name);

    if (!this.getIdentifiers().isEmpty()) {
      JsonArray identifiersArr = new JsonArray();
      for (String identifier : this.getIdentifiers()) {
        identifiersArr.add(identifier);
      }

      nodeObj.add("identifiers", identifiersArr);
    }

    TreeUtilFunctions.LineRange lineRange = TreeUtilFunctions.getLineRange(this.getTree(), this.getFileContent());
    nodeObj.addProperty("startLine", lineRange.startLine());
    nodeObj.addProperty("startLineOffset", lineRange.startLineOffset());
    nodeObj.addProperty("endLine", lineRange.endLine());
    nodeObj.addProperty("endLineOffset", lineRange.endLineOffset());
    nodeObj.addProperty("length", this.getTree().getEndPos() - this.getTree().getPos() + 1);

    if (this.getSubs() != null) {
      JsonArray subsArr = new JsonArray();
      for (Node sub : this.getSubs()) {
        JsonObject exceptionObj = new JsonObject();

        Tree subTree = sub.getTree();
        TreeUtilFunctions.LineRange exceptionLineRange = TreeUtilFunctions.getLineRange(subTree, this.getFileContent());
        exceptionObj.addProperty("startLine", exceptionLineRange.startLine());
        exceptionObj.addProperty("startLineOffset", exceptionLineRange.startLineOffset());
        exceptionObj.addProperty("endLine", exceptionLineRange.endLine());
        exceptionObj.addProperty("endLineOffset", exceptionLineRange.endLineOffset());
        exceptionObj.addProperty("length", subTree.getEndPos() - subTree.getPos() + 1);

        subsArr.add(exceptionObj);
      }
      nodeObj.add("subs", subsArr);
    }

    return nodeObj;
  }

  public List<Node> getSemanticContexts(Graph<Node, Edge> graph) {
    List<Node> contexts = Context.get(graph, this);
    List<Node> semanticContexts = new ArrayList<>();
    for (Node contextNode : contexts) {
      if (contextNode.getNodeType().equals(NodeType.SEMANTIC_CONTEXT)) {
        semanticContexts.add(contextNode);
      }
    }
    return semanticContexts;
  }

  public String getContextString() {
    return getLocation().toString();
  }

  // The context string naming this node too when it is a named block (a type or a method) itself, as when its code
  // is printed whole
  public String getInclusiveContextString() {
    return getInclusiveLocation().toString();
  }

  // The location of the code of the node: its file and the members holding it (see CodeLocation)
  public CodeLocation getLocation() {
    if (location == null || locationDiffs != diffs.size()) {
      location = location(false);
      locationDiffs = diffs.size();
    }
    return location;
  }

  // The location naming this node too when it is a named block (a type or a method) itself, as when its code is printed
  // whole
  public CodeLocation getInclusiveLocation() {
    if (inclusiveLocation == null || inclusiveLocationDiffs != diffs.size()) {
      inclusiveLocation = location(Context.isLocationContext(this.getPath(), this.getTree().getType().name));
      inclusiveLocationDiffs = diffs.size();
    }
    return inclusiveLocation;
  }

  // The locations, read on every render of the node: they follow from its tree and file, and from its diffs as far as an
  // overloaded method is told apart by them, so they are made again only when it gained diffs since
  private CodeLocation location = null;
  private int locationDiffs = 0;
  private CodeLocation inclusiveLocation = null;
  private int inclusiveLocationDiffs = 0;

  private CodeLocation location(boolean inclusive) {
    List<Pair<Tree, NodeType>> contexts = Context.get(this.getPath(), this.getTree());
    List<Pair<Tree, NodeType>> locationContexts = new ArrayList<>();
    if (inclusive) {
      locationContexts.add(new Pair<>(this.getTree(), NodeType.LOCATION_CONTEXT));
    }
    for (Pair<Tree, NodeType> context : contexts) {
      if (context.second.equals(NodeType.LOCATION_CONTEXT)) {
        locationContexts.add(context);
      }
    }
    Collections.reverse(locationContexts);

    List<Node> locationContextNodes = locationContexts.stream()
            .map(locationContext ->
                    new Node(contentsContexts, queries, this.getPath(), this.getSrcDst(), locationContext.first, null, locationContext.second))
            .toList();
    if (locationContextNodes.isEmpty()) {
      return CodeLocation.NONE;
    }
    List<CodeLocation.Member> members = new ArrayList<>();
    for (int i = 1; i < locationContextNodes.size(); i++) {
      Node n = locationContextNodes.get(i);
      boolean method = n.getRM().declaredOperation() != null;
      // The outermost member is named by its name alone
      String parameters = i > 1 && method && isOverloaded(n.getTree(), n.getContent()) ? parameterTypes(n) : "";
      members.add(new CodeLocation.Member(n.getContent(), method, parameters));
    }
    return new CodeLocation(locationContextNodes.get(0).getContent(), members);
  }

  // A method sharing its name with another method of its type, in either revision, is told apart by the types of its
  // parameters: a method gaining an overload keeps one location in both revisions
  private boolean isOverloaded(Tree method, String name) {
    Tree owner = method.getParent();
    if (owner == null) {
      return false;
    }
    if (queries.index().operationsNamed(srcDst, path, owner, name) > 1) {
      return true;
    }

    for (ASTDiff diff : diffs) {
      MappingStore mappingStore = diff.getAllMappings().getMonoMappingStore();
      Tree counterpart = isSrc() ? mappingStore.getDstForSrc(owner) : mappingStore.getSrcForDst(owner);
      if (counterpart != null) {
        SrcDst otherSide = isSrc() ? SrcDst.DST : SrcDst.SRC;
        return queries.index().operationsNamed(otherSide, contentsContexts.getPath(otherSide, counterpart), counterpart, name) > 1;
      }
    }
    return false;
  }

  // The types of the parameters of the operation the node declares, as RM renders the types written for them (the class
  // as written, its type arguments and array dimensions; a variable arity parameter is an array); a parameter of no
  // written type names none
  private String parameterTypes(Node operation) {
    List<String> types = new ArrayList<>();
    for (UMLType type : operation.getRM().declaredOperation().getParameterTypeList()) {
      if (type != null && !(type instanceof InferredType)) {
        types.add(type.toString());
      }
    }
    return "(" + String.join(", ", types) + ")";
  }

  public List<Node> getMappingSources(Graph<Node, Edge> graph) {
    return new Util(graph).getMappingSources(this);
  }

  public List<Node> getMappingTargets(Graph<Node, Edge> graph) {
    return new Util(graph).getMappingTargets(this);
  }
}
